"""Fast offline tests for the real Velocity synchronization smoke harness."""

from argparse import Namespace
import hashlib
import importlib.util
import json
from pathlib import Path
import sys
import tempfile
import tomllib
import unittest
from unittest.mock import patch
from zipfile import ZipFile


spec = importlib.util.spec_from_file_location("velocity_sync_smoke", Path(__file__).with_name("velocity-sync-smoke.py"))
smoke = importlib.util.module_from_spec(spec)
spec.loader.exec_module(smoke)


class VelocitySyncSmokeTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)

    def test_cached_server_must_match_official_pin(self):
        name = "velocity-4.4.2-1.jar"
        payload = b"example pinned server"
        sha = hashlib.sha256(payload).hexdigest()
        pin = {"filename": name, "sha256": sha, "size": len(payload),
               "url": f"https://fill-data.papermc.io/v1/objects/{sha}/{name}"}
        server = self.root / name
        server.write_bytes(payload)
        with patch.object(smoke, "WORK", self.root / "unused"):
            self.assertEqual(smoke.pinned_server(pin, self.root, offline=True), server)
            with self.assertRaisesRegex(RuntimeError, "Invalid official server pin"):
                smoke.pinned_server(dict(pin, url="https://example.invalid/server.jar"), self.root, offline=True)
            server.write_bytes(b"mismatching server")
            with self.assertRaisesRegex(RuntimeError, "Official server pin mismatch"):
                smoke.pinned_server(pin, self.root, offline=True)

    def test_paperclip_reuses_only_verified_mojang_input(self):
        bundle = b"example Mojang bundle"
        sha = hashlib.sha256(bundle).hexdigest()
        launcher = self.root / "paperclip.jar"
        with ZipFile(launcher, "w") as jar:
            jar.writestr("META-INF/download-context", f"{sha}\thttps://example.invalid/server.jar\tmojang_26.1.2.jar")
        gradle = self.root / "gradle"
        seed = gradle / "caches/fabric-loom/26.1.2/minecraft-server.jar"
        seed.parent.mkdir(parents=True)
        seed.write_bytes(b"wrong bundle")
        backend = self.root / "backend"
        with patch.object(smoke, "ROOT", self.root):
            with self.assertRaisesRegex(RuntimeError, "No Paperclip-verified cached Mojang bundle"):
                smoke.paperclip_bundle(launcher, backend, "26.1.2", gradle, offline=True)
            seed.write_bytes(bundle)
            smoke.paperclip_bundle(launcher, backend, "26.1.2", gradle, offline=True)
        installed = backend / "cache/mojang_26.1.2.jar"
        self.assertEqual(installed.read_bytes(), bundle)
        installed.write_bytes(b"processed or altered by the disposable run")
        self.assertEqual(seed.read_bytes(), bundle)

    def test_proxy_fixture_defines_empty_forced_hosts_and_loopback_only_endpoints(self):
        pinned = self.root / "velocity.jar"
        artifact = self.root / "eclean.jar"
        artifact.touch()
        with ZipFile(pinned, "w") as jar:
            jar.writestr("default-velocity.toml", 'config-version = "2.9"')
        proxy = self.root / "proxy"
        sync = smoke.setup_proxy(proxy, pinned, artifact, 30001, 30002, 30003)
        cfg = tomllib.loads((proxy / "velocity.toml").read_text(encoding="utf-8"))
        self.assertEqual(cfg["config-version"], "2.9")
        self.assertEqual(cfg["bind"], "127.0.0.1:30001")
        self.assertEqual(cfg["servers"], {"lobby": "127.0.0.1:30002", "try": ["lobby"]})
        self.assertEqual(cfg["forced-hosts"], {})
        self.assertEqual(cfg["forwarding-secret-file"], "forwarding.secret")
        self.assertIn("bind: 127.0.0.1\nport: 30003", (sync / "settings.yml").read_text(encoding="utf-8"))

    def test_fabric_restarts_force_only_the_production_task(self):
        cache = self.root / "gradle/caches/fabric-loom/26.1.2"
        bundle = b"example Minecraft bundle"
        sha1 = hashlib.sha1(bundle).hexdigest()
        smoke.write(cache / "mojang_minecraft_info.json", f'{{"downloads": {{"server": {{"sha1": "{sha1}"}}}}}}')
        (cache / "minecraft-server.jar").write_bytes(bundle)
        backend = self.root / "backend"
        args = Namespace(platform="fabric", gradle=self.root / "gradlew", gradle_user_home=self.root / "gradle", offline=True)
        cmd, _ = smoke.mod_launch(args, backend, "26.1.2")
        self.assertEqual(cmd[1:3], [":fabric:prodServer", "--rerun"])
        self.assertNotIn("--rerun-tasks", cmd)
        self.assertIn("--offline", cmd)
        self.assertEqual((backend / ".fabric/server/26.1.2-server.jar").read_bytes(), bundle)

    def test_offline_neoforge_seeds_only_previous_verified_libraries(self):
        prior = self.root / ".local/neoforge-smoke/26.1.2"
        backend = self.root / "backend"
        smoke.write(prior / "libraries/runtime/demo.jar", "bytes of production runtime library")
        smoke.write(prior / "libraries/runtime/unix_args.txt", "official argument file")
        smoke.write(prior / "mods/old.jar", "not the release candidate")
        smoke.write(prior / "world/session.lock", "not a smoke world to reuse")
        smoke.write(prior / "libraries/ignored.properties", "arbitrary configuration")
        production = {"installer_sha256": "a" * 64, "generated_server_sha256": {"patched.jar": "b" * 64}, "libraries_checked": 1}
        report = {"loader": "neoforge", "minecraft": "26.1.2", "checks": ["packaged_artifact_and_pinned_dependencies"],
                  "production": production, "passed": False}
        with patch.object(smoke, "ROOT", self.root):
            smoke.write(prior / "smoke-report.json", json.dumps(report))
            with self.assertRaisesRegex(RuntimeError, "did not verify"):
                smoke.seed_offline_neoforge(backend, "26.1.2")
            report["passed"] = True
            smoke.write(prior / "smoke-report.json", json.dumps(report))
            self.assertEqual(smoke.seed_offline_neoforge(backend, "26.1.2"), production)
        self.assertFalse((backend / "mods").exists())
        self.assertFalse((backend / "world").exists())
        self.assertEqual({path.name for path in (backend / "libraries/runtime").iterdir()}, {"demo.jar", "unix_args.txt"})
        self.assertFalse((backend / "libraries/ignored.properties").exists())
        smoke.write(backend / "libraries/runtime/demo.jar", "not the same copy anymore")
        self.assertEqual((prior / "libraries/runtime/demo.jar").read_text(encoding="utf-8"), "bytes of production runtime library")
        smoke.verify_neoforge_seed(production, production)
        with self.assertRaisesRegex(RuntimeError, "generated_server_sha256"):
            smoke.verify_neoforge_seed(production, dict(production, generated_server_sha256={"patched.jar": "c" * 64}))

    def test_console_discards_stale_response_and_redacts_review_confirmation(self):
        review = "a" * 64
        log = self.root / "console.log"
        child = (
            "import sys\nprint('old response', flush=True)\n"
            "for line in sys.stdin:\n"
            " if line.strip() == 'stop': break\n"
            f" print('new response /eclnetwork config publish {review}', flush=True)\n"
        )
        with smoke.running([sys.executable, "-u", "-c", child], self.root, log, "bearer-secret", "stop") as server:
            server.wait(r"old response", timeout=5)
            match = server.command("suggest", r"new response /eclnetwork config publish ([0-9a-f]{64})", timeout=5)
            self.assertEqual(match.group(1), review)
        text = log.read_text(encoding="utf-8")
        self.assertIn("/eclnetwork config publish [redacted]", text)
        self.assertNotIn(review, text)

    def test_console_fails_without_writing_leaked_bearer(self):
        log = self.root / "console.log"
        child = "import os, sys; print(os.environ['ECLEAN_VELOCITY_SMOKE_TOKEN'], flush=True); sys.stdin.readline()"
        with self.assertRaisesRegex(RuntimeError, "fixture credential appeared"):
            with smoke.running([sys.executable, "-u", "-c", child], self.root, log, "bearer-secret", "stop") as server:
                server.wait(r"redacted", timeout=5)
        self.assertEqual(log.read_text(encoding="utf-8"), "[redacted]\n")


if __name__ == "__main__":
    unittest.main()
