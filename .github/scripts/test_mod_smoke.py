"""Offline checks for the packaged-mod compatibility fixture's integrity guards."""
import hashlib
import importlib.util
from io import BytesIO
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import Mock, patch
from urllib.error import HTTPError, URLError
import xml.etree.ElementTree as ET
import zipfile

spec = importlib.util.spec_from_file_location("mod_smoke", Path(__file__).with_name("mod-smoke.py"))
smoke = importlib.util.module_from_spec(spec)
spec.loader.exec_module(smoke)


class CompatibilityVerificationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.run = self.root / "fixture"
        self.home = self.root / "gradle-home"
        self.artifact = self.write("packaged/final.jar", b"final EClean artifact")
        self.api = self.write("packaged/fabric-api-0.161.0+26.2.jar", b"pinned Fabric API")
        self.library = self.write("fixture/libraries/com/example/runtime/1/runtime-1.jar", b"pinned library")
        self.loaded = [self.artifact, self.api]
        namespace = "https://schema.gradle.org/dependency-verification"
        metadata = ET.Element("dependency-verification", xmlns=namespace)
        components = ET.SubElement(metadata, "components")
        for path, group, name, version in [
            (self.api, "net.fabricmc.fabric-api", "fabric-api", "0.161.0+26.2"),
            (self.library, "com.example", "runtime", "1"),
        ]:
            component = ET.SubElement(components, "component", group=group, name=name, version=version)
            artifact = ET.SubElement(component, "artifact", name=path.name)
            ET.SubElement(artifact, "sha256", value=smoke.digest(path))
        path = self.root / "gradle/verification-metadata.xml"
        path.parent.mkdir(parents=True)
        ET.ElementTree(metadata).write(path)

    def write(self, name, payload):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(payload)
        return path

    def verify(self, compatibility=None):
        return smoke.verify_production(
            self.root, self.run, self.home, "fabric", "26.2", self.artifact,
            self.root / "unused-bundle.jar", {"fabric-api-mc262": "0.161.0+26.2"},
            loaded_mods=self.loaded, compatibility_mods=compatibility,
        )

    def test_normal_fixture_has_no_architectury_dependency(self):
        self.assertEqual(set(self.verify()["mods_sha256"]), {self.artifact.name, self.api.name})

    def test_compatibility_fixture_requires_exact_moonrise_pin(self):
        moonrise = self.write("packaged/Moonrise.jar", b"verified Moonrise")
        self.loaded.append(moonrise)
        pin = {moonrise.name: smoke.digest(moonrise)}
        self.assertEqual(len(self.verify(pin)["mods_sha256"]), 3)
        moonrise.write_bytes(b"modified Moonrise")
        with self.assertRaisesRegex(RuntimeError, "compatibility mod differs"):
            self.verify(pin)

    def test_normal_fixture_rejects_extra_moonrise_or_architectury(self):
        for filename in ("Moonrise.jar", "architectury-fabric.jar"):
            with self.subTest(filename=filename):
                path = self.write("packaged/" + filename, b"extra mod")
                self.loaded.append(path)
                with self.assertRaisesRegex(RuntimeError, "Unexpected mod"):
                    self.verify()
                self.loaded.pop()

    def test_missing_compatibility_mod_is_rejected(self):
        with self.assertRaisesRegex(RuntimeError, "compatibility mod differs"):
            self.verify({"Moonrise.jar": hashlib.sha256(b"missing").hexdigest()})

    def test_fabric_api_still_requires_gradle_pin(self):
        self.api.write_bytes(b"modified API")
        with self.assertRaisesRegex(RuntimeError, "pinned SHA-256"):
            self.verify()

    def test_explicit_staged_jar_requires_the_same_exact_bytes_for_each_run(self):
        candidate = self.write("staged/EClean-Modern-0.4.0-fabric.jar", b"one artifact for every game")
        relative = candidate.relative_to(self.root)
        wanted = smoke.digest(candidate)
        self.assertEqual(smoke.staged_artifact(self.root, "fabric", "0.4.0", relative, wanted), candidate.resolve())
        self.assertEqual(smoke.staged_artifact(self.root, "fabric", "0.4.0", candidate.resolve(), wanted), candidate.resolve())
        candidate.write_bytes(b"rebuilt but has the same filename")
        with self.assertRaisesRegex(RuntimeError, "does not match its expected SHA-256"):
            smoke.staged_artifact(self.root, "fabric", "0.4.0", relative, wanted)

    def test_staged_jar_cannot_fall_back_to_a_different_loader_or_local_build(self):
        candidate = self.write("staged/EClean-Modern-0.4.0-neoforge.jar", b"staged jar")
        wanted = smoke.digest(candidate)
        for artifact, sha in ((candidate, None), (None, wanted), (candidate, "not-a-sha")):
            with self.subTest(artifact=artifact, sha=sha), self.assertRaisesRegex(RuntimeError, "Supply both"):
                smoke.staged_artifact(self.root, "neoforge", "0.4.0", artifact, sha)
        with self.assertRaisesRegex(RuntimeError, "exact EClean version and loader"):
            smoke.staged_artifact(self.root, "fabric", "0.4.0", candidate, wanted)
        with self.assertRaisesRegex(RuntimeError, "unlinked file in this checkout"):
            smoke.staged_artifact(self.root / "nested", "neoforge", "0.4.0", candidate, wanted)
        with self.assertRaisesRegex(RuntimeError, "unlinked file in this checkout"):
            smoke.staged_artifact(self.root, "neoforge", "0.4.0", Path("staged/../staged") / candidate.name, wanted)

    def test_runtime_only_fixture_pins_official_sources_and_keeps_compile_alias_separate(self):
        server_sha1, loader_sha256 = "a" * 40, "b" * 64
        server_url = f"https://piston-data.mojang.com/v1/objects/{server_sha1}/server.jar"
        fixtures = {"runtime": {"26.1.1": {"compile": "26.1.2", "server": {"sha1": server_sha1, "url": server_url},
                                          "fabric": {"version": "0.1.0+26.1.2", "sha256": loader_sha256},
                                          "neoforge": {"version": "26.1.1.10-beta", "sha256": loader_sha256}}}}
        manifest = self.write(".github/mod-compatibility.json", json.dumps(fixtures).encode())
        installed = self.root / "release" / "EClean-Modern-0.4.0-fabric.jar"
        for loader, filename, ancestor in (("fabric", "fabric-api-0.1.0+26.1.2.jar", "https://maven.fabricmc.net/"),
                                            ("neoforge", "neoforge-26.1.1.10-beta-installer.jar", "https://maven.neoforged.net/")):
            with self.subTest(loader=loader), patch.object(smoke, "fetch_pinned", side_effect=lambda target, *args: target) as download:
                self.assertIn("26.1.1", smoke.smoke_games(self.root, loader))
                runtime = smoke.runtime_inputs(self.root, self.home, loader, "26.1.1", offline=True)
                self.assertEqual(download.call_count, 2)
                self.assertEqual(download.call_args_list[0].args[1:], (server_url, "sha1", server_sha1, True))
                dependency, url, algorithm, expected, offline = download.call_args_list[1].args
                self.assertEqual((dependency.name, algorithm, expected, offline), (filename, "sha256", loader_sha256, True))
                self.assertTrue(url.startswith(ancestor) and url.endswith("/" + filename))
                cmd = smoke.production_command(self.root, loader, "26.1.1", self.run, launcher=None,
                                               custom_home=self.home, offline=True, staged=installed, runtime=runtime)
                self.assertIn("-PminecraftVersion=26.1.2", cmd)
                self.assertIn("-PmodSmokeMinecraft=26.1.1", cmd)
                option = "fabricSmokeApi" if loader == "fabric" else "neoforgeSmokeInstaller"
                self.assertIn(f"-P{option}={dependency.as_posix()}", cmd)
                with self.assertRaisesRegex(RuntimeError, "requires the staged"):
                    smoke.production_command(self.root, loader, "26.1.1", self.run, launcher=None,
                                             custom_home=self.home, offline=True, staged=None, runtime=runtime)
        fixtures["runtime"]["26.1.1"]["server"]["url"] = "https://example.invalid/server.jar"
        manifest.write_text(json.dumps(fixtures), encoding="utf-8")
        with self.assertRaisesRegex(RuntimeError, "Invalid Mojang server identity"):
            smoke.runtime_inputs(self.root, self.home, "fabric", "26.1.1", offline=False)

    def test_runtime_only_fabric_verifies_loaded_path_and_pinned_api_bytes(self):
        override = {"compile": "26.2", "version": "0.161.0+26.2", "dependency": self.api, "sha256": smoke.digest(self.api)}

        def verify():
            return smoke.verify_production(self.root, self.run, self.home, "fabric", "26.2.1", self.artifact,
                                           self.root / "unused-bundle.jar", {}, loaded_mods=self.loaded, runtime=override)

        self.assertEqual(verify()["mods_sha256"][self.api.name], override["sha256"])
        self.loaded[1] = self.write(f"substituted/{self.api.name}", self.api.read_bytes())
        with self.assertRaisesRegex(RuntimeError, "launched Fabric API differs"):
            verify()
        self.loaded[1] = self.api
        self.api.write_bytes(b"incorrect contents")
        with self.assertRaisesRegex(RuntimeError, "launched Fabric API differs"):
            verify()

    def test_pinned_runtime_download_retries_transport_only_and_never_keeps_wrong_bytes(self):
        directory = self.root.resolve() / "runtime-cache"
        target = directory / "example.jar"
        url = "https://example.invalid/example.jar"
        good = b"official bytes"
        wanted = hashlib.sha256(good).hexdigest()
        with patch.object(smoke.urllib.request, "build_opener") as create, patch.object(smoke.time, "sleep") as pause:
            open_request = Mock(side_effect=[URLError("temporary"), BytesIO(good)])
            create.return_value.open = open_request
            self.assertEqual(smoke.fetch_pinned(target, url, "sha256", wanted, offline=False), target)
            self.assertEqual(open_request.call_count, 2)
            pause.assert_called_once_with(1)
            self.assertEqual(target.read_bytes(), good)
            self.assertEqual(set(directory.iterdir()), {target})
            target.unlink()
            open_request.reset_mock(side_effect=True)
            open_request.return_value = BytesIO(b"incorrect bytes")
            with self.assertRaisesRegex(RuntimeError, "differs from its sha256 pin"):
                smoke.fetch_pinned(target, url, "sha256", wanted, offline=False)
            open_request.assert_called_once()
            self.assertFalse(any(directory.iterdir()))
            open_request.reset_mock(side_effect=True)
            open_request.side_effect = HTTPError(url, 302, "redirect", {"Location": "https://example.invalid/other"}, None)
            with self.assertRaises(HTTPError):
                smoke.fetch_pinned(target, url, "sha256", wanted, offline=False)
            open_request.assert_called_once()

    def neoforge_installer(self, downloaded, embedded):
        artifact = self.root.resolve() / "neoforge-26.1.1.10-beta-installer.jar"
        version = "26.1.1.10-beta"
        with zipfile.ZipFile(artifact, "w") as archive:
            archive.writestr("install_profile.json", json.dumps({"minecraft": "26.1.1", "libraries": downloaded + embedded}))
            archive.writestr("version.json", json.dumps({"id": f"neoforge-{version}", "libraries": downloaded}))
            for library in embedded:
                archive.writestr("maven/" + library["downloads"]["artifact"]["path"], b"installer-embedded runtime")
        return {"dependency": artifact, "version": version, "sha256": smoke.digest(artifact)}

    def test_runtime_neoforge_prefills_only_verified_external_dependencies(self):
        cached_path = "org/example/cached/1/cached-1.jar"
        pinned_path = "org/example/pinned/1/pinned-1.jar"
        embedded_path = "net/neoforged/embedded/1/embedded-1.jar"
        cached, pinned, embedded = b"cached bytes", b"pinned bytes", b"installer-embedded runtime"
        self.write(".local/neoforge-smoke/other/libraries/" + cached_path, b"stale candidate")
        self.write("gradle-home/caches/modules-2/files-2.1/org.example/cached/1/example/cached-1.jar", cached)

        def entry(path, payload, base):
            return {"downloads": {"artifact": {"url": base + path, "path": path, "sha1": hashlib.sha1(payload).hexdigest()}}}

        origin = "https://maven.neoforged.net/releases/"
        runtime = self.neoforge_installer([entry(cached_path, cached, origin), entry(pinned_path, pinned, "https://libraries.minecraft.net/")],
                                          [entry(embedded_path, embedded, origin)])

        def download(target, url, algorithm, wanted, offline):
            self.assertEqual((url, algorithm, wanted, offline),
                             ("https://libraries.minecraft.net/" + pinned_path, "sha1", hashlib.sha1(pinned).hexdigest(), False))
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(pinned)
            return target

        with patch.object(smoke, "fetch_pinned", side_effect=download) as fetch:
            self.assertEqual(smoke.preseed_neoforge_runtime(self.root, self.run, self.home, "26.1.1", runtime, False), 2)
            self.assertEqual(smoke.preseed_neoforge_runtime(self.root, self.run, self.home, "26.1.1", runtime, True), 2)
            fetch.assert_called_once()
        staged = self.run / "libraries"
        self.assertEqual((staged / cached_path).read_bytes(), cached)
        self.assertEqual((staged / pinned_path).read_bytes(), pinned)
        self.assertFalse((staged / embedded_path).exists())

    def test_runtime_neoforge_rejects_external_url_before_fetching(self):
        path = "org/example/forged/1/forged-1.jar"
        artifact = {"url": "https://maven.neoforged.net.evil.invalid/releases/" + path, "path": path, "sha1": "a" * 40}
        runtime = self.neoforge_installer([{"downloads": {"artifact": artifact}}], [])
        with patch.object(smoke, "fetch_pinned") as fetch:
            with self.assertRaisesRegex(RuntimeError, "outside the pinned Maven origins"):
                smoke.preseed_neoforge_runtime(self.root, self.run, self.home, "26.1.1", runtime, False)
            fetch.assert_not_called()
            runtime["sha256"] = "b" * 64
            with self.assertRaisesRegex(RuntimeError, "differs from its runtime SHA-256 pin"):
                smoke.preseed_neoforge_runtime(self.root, self.run, self.home, "26.1.1", runtime, False)

    def test_mixin_conflict_and_scheduled_failure_are_fatal(self):
        for message in (
            "Mixin apply for mod architectury failed architectury.mixins.json:MixinChunkMap",
            "Scheduled EClean task failedjava.lang.NullPointerException",
        ):
            self.assertIsNotNone(smoke.FATAL.search(message))


if __name__ == "__main__":
    unittest.main()
