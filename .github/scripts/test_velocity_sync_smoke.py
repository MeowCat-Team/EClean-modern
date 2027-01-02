"""Fast offline tests for the real Velocity synchronization smoke harness."""

from argparse import Namespace
from contextlib import ExitStack, contextmanager
from email.message import Message
import hashlib
import importlib.util
from io import BytesIO
import json
from pathlib import Path
import sys
import tempfile
import tomllib
import unittest
from unittest.mock import patch
from urllib.request import HTTPSHandler
from urllib.response import addinfourl
from zipfile import ZipFile


spec = importlib.util.spec_from_file_location("velocity_sync_smoke", Path(__file__).with_name("velocity-sync-smoke.py"))
smoke = importlib.util.module_from_spec(spec)
spec.loader.exec_module(smoke)
FIXTURES = Path(__file__).resolve().parents[1] / "velocity-sync-fixtures.json"


class VelocitySyncSmokeTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)

    def test_cached_server_must_match_official_pin(self):
        name = "velocity-4.4.2-1.jar"
        payload = b"example pinned server"
        sha = hashlib.sha256(payload).hexdigest()
        pin = {"build": 1, "filename": name, "sha256": sha, "size": len(payload),
               "url": f"https://fill-data.papermc.io/v1/objects/{sha}/{name}"}
        server = self.root / name
        server.write_bytes(payload)
        fixture = {"offline": True, "platform": "velocity", "version": "4.4.2"}
        with patch.object(smoke, "WORK", self.root / "unused"):
            self.assertEqual(smoke.pinned_server(pin, self.root, **fixture), server)
            with self.assertRaisesRegex(RuntimeError, "Invalid official server pin"):
                smoke.pinned_server(dict(pin, url="https://example.invalid/server.jar"), self.root, **fixture)
            server.write_bytes(b"mismatching server")
            with self.assertRaisesRegex(RuntimeError, "Official server pin mismatch"):
                smoke.pinned_server(pin, self.root, **fixture)

    def purpur_pin(self, payload):
        return {
            **smoke.read_json(FIXTURES)["purpur"]["26.1.2"],
            "sha256": hashlib.sha256(payload).hexdigest(), "size": len(payload),
        }

    def test_manifest_pins_verified_purpur_build(self):
        fixtures = smoke.read_json(FIXTURES)
        self.assertEqual(fixtures["defaults"]["purpur"], "26.1.2")
        self.assertEqual(fixtures["purpur"]["26.1.2"], {
            "build": 2592,
            "filename": "purpur-26.1.2-2592.jar",
            "url": "https://api.purpurmc.org/v2/purpur/26.1.2/2592/download",
            "sha256": "d88e3826a7f3ad3cb4b07be02fc732ba732bf1a1b113d96b605e9f8d1d119608",
            "size": 55769351,
        })

    def test_purpur_pin_requires_exact_origin_and_numbered_path(self):
        payload = b"example pinned Purpur fixture"
        pin = self.purpur_pin(payload)
        server = self.root / pin["filename"]
        server.write_bytes(payload)
        fixture = {"offline": True, "platform": "purpur", "version": "26.1.2"}
        with patch.object(smoke, "WORK", self.root / "unused"):
            self.assertEqual(smoke.pinned_server(pin, self.root, **fixture), server)
            for variant in (
                pin["url"].replace("https:", "http:"),
                pin["url"].replace("api.purpurmc.org", "api.purpurmc.org.invalid"),
                pin["url"].replace("/2592/", "/latest/"), pin["url"] + "?force=true",
            ):
                with self.subTest(url=variant), self.assertRaisesRegex(RuntimeError, "Invalid official server pin URL"):
                    smoke.pinned_server(dict(pin, url=variant), self.root, **fixture)
            with self.assertRaisesRegex(RuntimeError, "Invalid Purpur server size pin"):
                smoke.pinned_server(dict(pin, size=True), self.root, **fixture)
            with self.assertRaisesRegex(RuntimeError, "Official server pin mismatch"):
                smoke.pinned_server(dict(pin, size=len(payload) + 1), self.root, **fixture)
            server.write_bytes(b"x" * len(payload))
            with self.assertRaisesRegex(RuntimeError, "Official server pin mismatch"):
                smoke.pinned_server(pin, self.root, **fixture)

    @contextmanager
    def fake_server_https(self, *replies):
        requests = []
        responses = iter(replies)
        with ExitStack() as resources:
            def respond(_handler, request):
                requests.append(request)
                status, fields, body = next(responses)
                headers = Message()
                for key, value in fields.items():
                    headers[key] = value
                stream = BytesIO(body) if isinstance(body, bytes) else body
                response = addinfourl(stream, headers, request.full_url, status)
                response.msg = "Fixture response"
                return resources.enter_context(response)

            # Stub HTTPS transport, not the opener: urllib still processes redirect responses.
            resources.enter_context(patch.object(HTTPSHandler, "https_open", respond))
            resources.enter_context(patch.object(smoke, "WORK", self.root / "work"))
            try:
                yield requests
            finally:
                self.assertEqual(list((self.root / "work/servers").glob("*.part")), [])

    def fetch_purpur(self, pin):
        return smoke.pinned_server(pin, self.root, offline=False, platform="purpur", version="26.1.2")

    def test_purpur_download_accepts_a_full_first_response(self):
        payload = b"example pinned Purpur fixture"
        pin = self.purpur_pin(payload)
        with patch.object(smoke, "PURPUR_RANGE_BYTES", 8), self.fake_server_https((200, {}, payload)) as requests:
            self.assertEqual(self.fetch_purpur(pin).read_bytes(), payload)
            self.assertEqual([(req.full_url, req.get_header("Range")) for req in requests], [(pin["url"], "bytes=0-7")])
            self.assertEqual(requests[0].get_header("Accept-encoding"), "identity")

    def test_purpur_download_accepts_a_full_response_when_retrying_from_zero(self):
        payload = b"abcdefghij"
        pin = self.purpur_pin(payload)
        with patch.object(smoke.time, "sleep"), self.fake_server_https((503, {}, b""), (200, {}, payload)) as requests:
            self.assertEqual(self.fetch_purpur(pin).read_bytes(), payload)
            self.assertEqual([(req.full_url, req.get_header("Range")) for req in requests], [(pin["url"], "bytes=0-9")] * 2)

    def test_purpur_download_resumes_after_partial_range(self):
        class Interrupted(BytesIO):
            def read1(self, length=-1):
                if not (piece := super().read1(length)):
                    raise TimeoutError("simulated socket stall")
                return piece

        payload = b"abcdefghijklmn"
        pin = self.purpur_pin(payload)
        replies = (
            (206, {"Content-Range": "bytes 0-7/14", "Content-Length": "8"}, Interrupted(payload[:3])),
            (206, {"Content-Range": "bytes 3-10/14", "Content-Length": "8"}, payload[3:11]),
            (206, {"Content-Range": "bytes 11-13/14"}, payload[11:]),
        )
        with patch.object(smoke, "PURPUR_RANGE_BYTES", 8), self.fake_server_https(*replies) as requests:
            self.assertEqual(self.fetch_purpur(pin).read_bytes(), payload)
            self.assertEqual([req.full_url for req in requests], [pin["url"]] * 3)
            self.assertEqual([req.get_header("Range") for req in requests], ["bytes=0-7", "bytes=3-10", "bytes=11-13"])

    def test_purpur_download_rejects_unexpected_or_unverified_bytes(self):
        payload = b"abcdefghij"
        pin = self.purpur_pin(payload)
        for status, fields, body, reason in (
            (206, {"Content-Range": "bytes 1-9/10"}, payload, "download range"),
            (206, {"Content-Range": "bytes 0-8/10"}, payload, "download range"),
            (206, {"Content-Range": "bytes 0-9/11"}, payload, "download range"),
            (206, {"Content-Range": "bytes 0-9/10", "Content-Length": "11"}, payload, "Content-Length"),
            (200, {"Content-Encoding": "gzip"}, payload, "Content-Encoding"),
            (200, {}, payload + b"!", "exceeded its expected size"),
            (200, {}, b"x" * len(payload), "Official server pin mismatch"),
        ):
            with self.subTest(status=status, fields=fields, reason=reason):
                with self.fake_server_https((status, fields, body)) as requests:
                    with self.assertRaisesRegex(RuntimeError, reason):
                        self.fetch_purpur(pin)
                    self.assertEqual(len(requests), 1)
                    self.assertFalse((smoke.WORK / "servers" / pin["filename"]).exists())

    def test_purpur_download_refuses_full_or_redirected_responses_on_resume(self):
        payload = b"abcdefghij"
        pin = self.purpur_pin(payload)
        for resumed in (False, True):
            for location in ("https://api.purpurmc.org/different-path", "https://other.invalid/release.jar", None):
                if location is None and not resumed:
                    continue
                with self.subTest(resumed=resumed, redirect=location):
                    replies = [(206, {"Content-Range": "bytes 0-9/10"}, payload[:3])] if resumed else []
                    replies.append((302, {"Location": location}, b"") if location else (200, {}, payload))
                    with self.fake_server_https(*replies) as requests:
                        with self.assertRaisesRegex(RuntimeError, "Unexpected redirect" if location else "download range"):
                            self.fetch_purpur(pin)
                        self.assertFalse((smoke.WORK / "servers" / pin["filename"]).exists())
                        self.assertEqual([req.full_url for req in requests], [pin["url"]] * len(replies))
                        if resumed:
                            self.assertEqual(requests[-1].get_header("Range"), "bytes=3-9")

    def test_purpur_download_bounds_no_progress(self):
        pin = self.purpur_pin(b"abcdefghij")
        replies = ((503, {}, b""), (206, {"Content-Range": "bytes 0-9/10"}, b""), (503, {}, b""))
        with patch.object(smoke.time, "sleep") as sleep, self.fake_server_https(*replies) as requests:
            with self.assertRaisesRegex(RuntimeError, "no progress after three requests at byte 0"):
                self.fetch_purpur(pin)
            self.assertEqual([req.get_header("Range") for req in requests], ["bytes=0-9"] * 3)
            self.assertEqual(sleep.call_count, 2)

    def test_purpur_download_bounds_total_retry_count_despite_progress(self):
        pin = self.purpur_pin(b"abcdefghijklmnopqrstuvwxyz012345")
        replies = [(206, {"Content-Range": f"bytes {start}-{start + 7}/32"}, b"x") for start in range(16)]
        with patch.object(smoke, "PURPUR_RANGE_BYTES", 8), self.fake_server_https(*replies) as requests:
            with self.assertRaisesRegex(RuntimeError, "time or retry budget at byte 16/32"):
                self.fetch_purpur(pin)
            self.assertEqual(len(requests), 16)  # Four planned chunks plus twelve extra requests.

    def test_purpur_download_reuses_the_original_deadline_on_resume(self):
        now = 0

        class Delayed(BytesIO):
            def __init__(self, payload, arrival):
                super().__init__(payload)
                self.arrival = arrival

            def read1(self, length=-1):
                nonlocal now
                now = self.arrival
                return super().read1(length)

        payload = b"abcdefghij"
        deadline = smoke.PURPUR_DOWNLOAD_SECONDS
        replies = (
            (206, {"Content-Range": "bytes 0-9/10"}, Delayed(payload[:3], deadline - 3)),
            (206, {"Content-Range": "bytes 3-9/10"}, Delayed(payload[3:], deadline + 1)),
        )
        with patch.object(smoke.time, "monotonic", lambda: now), self.fake_server_https(*replies) as requests:
            with self.assertRaisesRegex(RuntimeError, "time or retry budget at byte 10/10"):
                self.fetch_purpur(self.purpur_pin(payload))
            self.assertEqual([req.timeout for req in requests], [20, 3])

    def test_fill_download_keeps_the_direct_request(self):
        payload = b"example pinned Fill fixture"
        sha = hashlib.sha256(payload).hexdigest()
        name = "velocity-4.4.2-1.jar"
        url = f"https://fill-data.papermc.io/v1/objects/{sha}/{name}"
        pin = {"build": 1, "filename": name, "sha256": sha, "url": url}
        with self.fake_server_https((200, {}, payload)) as requests:
            jar = smoke.pinned_server(pin, self.root, offline=False, platform="velocity", version="4.4.2")
            self.assertEqual(jar.read_bytes(), payload)
            self.assertEqual([(req.full_url, req.get_header("Range")) for req in requests], [(url, None)])

    def test_plugin_backends_stage_the_exact_same_release_bytes_as_the_proxy(self):
        jar = self.root / "universal/build/libs/EClean-Modern-0.4.0-beta.2-universal.jar"
        jar.parent.mkdir(parents=True)
        with ZipFile(jar, "w") as archive:
            archive.writestr("plugin.yml", "api-version: '26.1.2'\n")
            archive.writestr("velocity-plugin.json", '{"id": "eclean"}')
        expected = jar.read_bytes()
        sha256 = hashlib.sha256(expected).hexdigest()
        smoke.write(self.root / "build.gradle.kts", 'version = "0.4.0-beta.2"\n')
        pinned_proxy = self.root / "velocity.jar"
        with ZipFile(pinned_proxy, "w") as archive:
            archive.writestr("default-velocity.toml", 'config-version = "2.9"')

        class BeforeLaunch(Exception):
            pass

        for platform in ("paper", "folia", "purpur"):
            with self.subTest(platform=platform):
                pins = smoke.read_json(FIXTURES)
                game = "26.1.2"
                scratch = self.root / platform
                args = Namespace(platform=platform, offline=True, gradle_user_home=self.root / "gradle")
                report = {"checks": []}
                with (
                    patch.object(smoke, "ROOT", self.root),
                    patch.object(smoke, "pinned_server", side_effect=[pinned_proxy, self.root / f"{platform}.jar"]),
                    patch.object(smoke, "paperclip_bundle"),
                    patch.object(smoke, "jar_command", return_value=["java"]),
                    patch.object(smoke, "reserve_ports", return_value=(30001, 30002, 30003)),
                    patch.object(smoke, "running", side_effect=BeforeLaunch) as launch,
                ):
                    with self.assertRaises(BeforeLaunch):
                        smoke.exercise(args, pins, game, scratch, report)
                launch.assert_called_once()
                self.assertEqual(report["artifacts"], {jar.relative_to(self.root).as_posix(): sha256})
                self.assertEqual(report["installed_plugin_sha256"], {"velocity": sha256, platform: sha256})
                for role in ("proxy", platform):
                    self.assertEqual((scratch / role / "plugins" / jar.name).read_bytes(), expected)
                self.assertEqual(jar.read_bytes(), expected)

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
        self.assertEqual(cfg["motd"], smoke.PROXY_MOTD)
        self.assertEqual(cfg["ping-passthrough"], {"version": False, "description": False})
        self.assertIn("bind: 127.0.0.1\nport: 30003", (sync / "settings.yml").read_text(encoding="utf-8"))
        smoke.enable_status_forwarding(proxy)
        after = tomllib.loads((proxy / "velocity.toml").read_text(encoding="utf-8"))
        cfg["ping-passthrough"] = {"version": True, "description": True}
        self.assertEqual(after, cfg)

    def test_rollout_fixture_registers_distinct_backends_and_credentials(self):
        pinned = self.root / "velocity.jar"
        artifact = self.root / "eclean.jar"
        artifact.touch()
        with ZipFile(pinned, "w") as jar:
            jar.writestr("default-velocity.toml", 'config-version = "2.9"')
        proxy = self.root / "proxy"
        sync = smoke.setup_proxy(proxy, pinned, artifact, 30001, 30002, 30003, secondary_port=30004)
        cfg = tomllib.loads((proxy / "velocity.toml").read_text(encoding="utf-8"))
        self.assertEqual(cfg["servers"], {"lobby": "127.0.0.1:30002", "survival": "127.0.0.1:30004", "try": ["lobby"]})
        self.assertIn(f"lobby: {smoke.TOKEN_ENV}, survival: {smoke.ROLLOUT_TOKEN_ENV}",
                      (sync / "settings.yml").read_text(encoding="utf-8"))
        self.assertIn("servers: [lobby, survival]", (sync / "draft/scope.yml").read_text(encoding="utf-8"))
        backend = smoke.setup_backend(self.root / "survival", "paper", 30004, 30003,
                                     server_id="survival", token_env=smoke.ROLLOUT_TOKEN_ENV)
        self.assertIn(f"server-id: survival\ntoken-env: {smoke.ROLLOUT_TOKEN_ENV}",
                      (backend / "sync.yml").read_text(encoding="utf-8"))

    def test_exact_backend_protocol_is_required_even_with_a_valid_pong(self):
        response = {"version": {"name": "Velocity", "protocol": 779}}
        with patch.object(smoke.minecraft_status, "probe_status", return_value=response) as probe:
            with self.assertRaisesRegex(RuntimeError, "advertises protocol 779, expected 778"):
                smoke.verify_status(30001, 778, smoke.PROXY_MOTD)
        probe.assert_called_once_with(30001, 778, description=smoke.PROXY_MOTD)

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

    def test_both_mod_launchers_pass_the_exact_staged_path_without_building_it(self):
        cache = self.root / "gradle/caches/fabric-loom/26.1.2"
        bundle = b"example Minecraft bundle"
        sha1 = hashlib.sha1(bundle).hexdigest()
        smoke.write(cache / "mojang_minecraft_info.json", f'{{"downloads": {{"server": {{"sha1": "{sha1}"}}}}}}')
        (cache / "minecraft-server.jar").write_bytes(bundle)
        for loader in ("fabric", "neoforge"):
            with self.subTest(loader=loader):
                staged = self.root / "release artifacts" / f"EClean-Modern-0.4.0-{loader}.jar"
                args = Namespace(platform=loader, gradle=self.root / "gradlew",
                                 gradle_user_home=self.root / "gradle", offline=False)
                cmd, _ = smoke.mod_launch(args, self.root / loader, "26.1.2", staged=staged)
                option = f"-P{loader}SmokeArtifact={staged.as_posix()}"
                self.assertEqual(cmd.count(option), 1)
                self.assertNotIn(f":{loader}:build", cmd)
                self.assertNotIn(f":{loader}:shadowJar", cmd)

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

    def test_offline_neoforge_invokes_the_exact_pinned_official_args_file(self):
        with patch.object(smoke, "versioned_java", return_value="test-java"):
            cmd = smoke.native_neoforge_command("26.4.1.13-beta")
            with self.assertRaisesRegex(RuntimeError, "Invalid pinned NeoForge"):
                smoke.native_neoforge_command("../../unexpected")
        name = "win_args.txt" if smoke.os.name == "nt" else "unix_args.txt"
        self.assertEqual(cmd[0], "test-java")
        self.assertEqual(cmd[-2:], [f"@libraries/net/neoforged/neoforge/26.4.1.13-beta/{name}", "nogui"])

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

    def test_rollout_confirmation_tokens_are_redacted_in_console_logs(self):
        review = "a" * 64
        log = self.root / "console.log"
        commands = ["start test-1,test-2", "promote", "rollback"]
        messages = [f"/eclnetwork config rollout {command} {review}" for command in commands]
        child = f"import sys; print({chr(10).join(messages)!r}, flush=True); sys.stdin.readline()"
        with smoke.running([sys.executable, "-u", "-c", child], self.root, log, "bearer-secret", "stop") as server:
            server.wait(r"/eclnetwork config rollout rollback ([a-f0-9]{64})", timeout=5)
        text = log.read_text(encoding="utf-8")
        for command in commands:
            self.assertIn(f"/eclnetwork config rollout {command} [redacted]", text)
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
