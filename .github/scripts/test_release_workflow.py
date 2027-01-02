"""Exercise the validation and publication contracts of the manual Release workflow."""

import hashlib
import json
import os
from pathlib import Path
from runpy import run_path
import shutil
import subprocess
import sys
import tempfile
import textwrap
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / "workflows" / "release.yml"
BUILD = WORKFLOW.with_name("build.yml")
FIXTURES = WORKFLOW.parents[1] / "velocity-sync-fixtures.json"
SCRIPTS = FIXTURES.with_name("scripts")


def python_step(step_id, path=WORKFLOW):
    workflow = path.read_text(encoding="utf-8")
    step = workflow.split(f"\n        id: {step_id}\n", 1)[1]
    heredoc = step.split("python3 - <<'PY'\n", 1)[1]
    return textwrap.dedent(heredoc.split("\n          PY\n", 1)[0])


def workflow_job(workflow, name):
    job = workflow.read_text(encoding="utf-8").split(f"\n  {name}:\n", 1)[1]
    for line in job.splitlines(keepends=True):
        if line.startswith("  ") and not line.startswith("   "):
            break
        yield line


class ReleaseVersionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.validator = python_step("version")

    def setUp(self):
        workspace = tempfile.TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.root = Path(workspace.name)
        self.output = self.root / "github-output"

        resources = self.root / "paper/src/main/resources"
        resources.mkdir(parents=True)
        (resources / "plugin.yml").write_text("api-version: '1.21.5'\n", encoding="utf-8")
        games = ("1.21.5", "1.21.6", "26.1", "26.1.2", "26.2", "26.4")
        supported = {
            "paper": ("1.21.5", "1.21.6", "26.1.2", "26.4"),
            "folia": ("1.21.6", "26.1.2"),
            "purpur": ("26.1.2", "26.2", "26.4"),
        }
        paper = []
        self.pins = {
            "games": games,
            "minecraft-protocols": {game: number for number, game in enumerate(games, 100)},
            "defaults": dict.fromkeys((*supported, "fabric", "neoforge"), "26.1.2"),
            "unavailable": {},
        }
        for backend, versions in supported.items():
            self.pins[backend] = {}
            for build, game in enumerate(versions, 1):
                pin = {"build": build, "sha256": hashlib.sha256(f"test-only {backend} {game}".encode()).hexdigest()}
                self.pins[backend][game] = pin
                if backend == "paper":
                    paper.append({"minecraft": game, "channel": "ALPHA" if build == 1 else "STABLE", **pin})
            self.pins["unavailable"][backend] = dict.fromkeys(set(games) - set(versions), "no_official_build")
        (self.root / "paper/compatibility.json").write_text(json.dumps({
            "java": 25,
            "minimum": "1.21.5",
            "maximum": "26.4",
            "versions": paper,
        }), encoding="utf-8")
        self.fixtures = self.root / ".github" / FIXTURES.name
        self.mod_fixtures = self.fixtures.with_name("mod-compatibility.json")
        self.mod_games = {
            "fabric": ["26.1", "26.1.2", "26.2", "26.4.1"],
            "neoforge": ["26.1.2", "26.2", "26.4"],
        }
        scripts = self.fixtures.parent / "scripts"
        scripts.mkdir(parents=True)
        for filename in ("plugin-compatibility.py", "paper-smoke.py"):
            shutil.copyfile(SCRIPTS / filename, scripts / filename)
        self.write_pins()

    def write_pins(self):
        self.fixtures.write_text(json.dumps(self.pins), encoding="utf-8")
        self.mod_fixtures.write_text(json.dumps({"cross-version": self.mod_games}), encoding="utf-8")

    def validate(self, declaration='version = "0.4.0-beta.2"\n', *, validator=None):
        (self.root / "build.gradle.kts").write_text(declaration, encoding="utf-8")
        return subprocess.run(
            [sys.executable, "-c", validator or self.validator],
            cwd=self.root,
            env={**os.environ, "GITHUB_OUTPUT": str(self.output)},
            capture_output=True,
            text=True,
            timeout=10,
        )

    def outputs(self):
        return dict(line.split("=", 1) for line in self.output.read_text(encoding="utf-8").splitlines())

    def test_beta_is_prerelease_and_not_latest(self):
        result = self.validate('allprojects {\n    version = "0.4.0-beta.2"\n}\n')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.output.read_text(encoding="utf-8").splitlines()[:4], [
            "version=0.4.0-beta.2", "prerelease=true", "make-latest=false", "modrinth-version-type=beta",
        ])

    def test_stable_keeps_default_latest_behavior(self):
        result = self.validate('  version = "0.4.0" // stable\n')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.output.read_text(encoding="utf-8").splitlines()[:4], [
            "version=0.4.0", "prerelease=false", "make-latest=", "modrinth-version-type=release",
        ])

    def test_rejects_invalid_version_before_writing_outputs(self):
        for version in ("0.4", "v0.4.0", "00.4.0", "0.4.0-beta", "0.4.0-beta.01",
                        "0.4.0-rc.1", "0.4.0+local", "0.4.0-beta.1;exit 0", "0.4.0-beta.１"):
            with self.subTest(version=version):
                result = self.validate(f'  version = "{version}"\n')
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("Expected a literal version", result.stderr)
                self.assertFalse(self.output.exists())

    def test_rejects_missing_or_duplicate_assignments(self):
        for declaration in ('// version = "0.4.0"\n', 'version = "0.4.0"\nversion = value\n'):
            with self.subTest(declaration=declaration):
                result = self.validate(declaration)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("Expected exactly one version assignment", result.stderr)
                self.assertFalse(self.output.exists())

    def assert_invalid_pins(self, error):
        self.write_pins()
        result = self.validate()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(error, result.stderr)
        self.assertFalse(self.output.exists())

    def test_rejects_a_backend_game_that_silently_disappears(self):
        del self.pins["purpur"]["26.2"]
        self.assert_invalid_pins("Every Minecraft release must be pinned or explicitly unavailable for purpur")

    def test_rejects_a_game_that_is_both_pinned_and_unavailable(self):
        self.pins["unavailable"]["folia"]["1.21.6"] = "no_official_build"
        self.assert_invalid_pins("A version is both pinned and unavailable for folia")

    def test_rejects_different_server_bytes_for_the_two_paper_checks(self):
        self.pins["paper"]["26.1.2"]["sha256"] = "f" * 64
        self.assert_invalid_pins("Paper compatibility and sync pin differ for 26.1.2")

    def test_rejects_release_mod_baseline_drift(self):
        self.pins["defaults"]["fabric"] = "26.2"
        self.assert_invalid_pins("Fabric and NeoForge sync fixtures must match the packaged release baseline")

    def test_rejects_unknown_velocity_protocol_version(self):
        self.pins["minecraft-protocols"]["26.9"] = 999
        self.assert_invalid_pins("Invalid native Velocity Minecraft protocol pins")

    def test_rejects_a_backend_pin_without_a_velocity_protocol(self):
        del self.pins["minecraft-protocols"]["1.21.6"]
        self.assert_invalid_pins("A pinned backend lacks its native Velocity Minecraft protocol")

    def test_build_and_release_gate_every_exact_route(self):
        result = self.validate()
        self.assertEqual(result.returncode, 0, result.stderr)
        release = self.outputs()
        rows = json.loads(release["sync-matrix"])["include"]
        self.assertEqual([(row["backend"], row["minecraft"]) for row in rows], [
            (backend, game)
            for backend in ("paper", "folia", "purpur")
            for game in self.pins["games"]
            if game in self.pins[backend]
        ])
        self.assertEqual(rows[0]["channel"], "ALPHA")
        self.assertEqual(rows[0]["sha256"], self.pins["paper"]["1.21.5"]["sha256"])
        self.assertEqual(release["game-range"], "1.21.5–26.4")

        self.output.unlink()
        result = self.validate(validator=python_step("compatibility", BUILD))
        self.assertEqual(result.returncode, 0, result.stderr)
        build = self.outputs()
        self.assertEqual(build["sync-matrix"], release["sync-matrix"])
        self.assertEqual(build["mod-smoke-matrix"], release["mod-smoke-matrix"])
        self.assertEqual(build["plugin-path"], "universal/build/libs/EClean-Modern-0.4.0-beta.2-universal.jar")
        self.assertEqual([row["minecraft"] for row in json.loads(build["paper-matrix"])["include"]],
                         list(self.pins["paper"]))

    def test_mod_publication_tags_are_exactly_the_separate_smoke_matrices(self):
        result = self.validate()
        self.assertEqual(result.returncode, 0, result.stderr)
        outputs = self.outputs()
        smoke = json.loads(outputs["mod-smoke-matrix"])["include"]
        publication = json.loads(outputs["mod-publication"])["include"]
        for entry in publication:
            loader = entry["loader"]
            self.assertEqual(entry["game-versions"].splitlines(), self.mod_games[loader])
            self.assertEqual(entry["game-versions"].splitlines(), [
                row["minecraft"] for row in smoke if row["loader"] == loader
            ])
        self.assertEqual(publication, [
            {"loader": "fabric", "label": "Fabric", "version-type": "release",
             "game-versions": "26.1\n26.1.2\n26.2\n26.4.1", "dependencies": "fabric-api(required)"},
            {"loader": "neoforge", "label": "NeoForge", "version-type": "beta",
             "game-versions": "26.1.2\n26.2\n26.4", "dependencies": ""},
        ])
        self.assertEqual([row["minecraft"] for row in smoke if not row["gradle-runtime"]], ["26.1", "26.4.1"])

    def test_rejects_unknown_cross_version_loader(self):
        self.mod_games["quilt"] = ["26.2"]
        self.assert_invalid_pins("must name exactly Fabric and NeoForge")

    def test_rejects_duplicate_or_unordered_mod_game_versions(self):
        for versions in (["26.1.2", "26.2", "26.2"], ["26.2", "26.1.2"]):
            with self.subTest(versions=versions):
                self.mod_games["fabric"] = versions
                self.assert_invalid_pins("must be unique and ordered")

    def test_rejects_mod_wildcards_and_missing_baseline(self):
        for versions, reason in ((["26.1.x", "26.2"], "Invalid cross-version NeoForge game versions"),
                                 (["26.2", "26.3"], "must retain the baseline")):
            with self.subTest(versions=versions):
                self.mod_games["neoforge"] = versions
                self.assert_invalid_pins(reason)

    def test_single_publication_uses_newline_lists_of_all_loaders_and_ordered_aggregate_games(self):
        result = self.validate()
        self.assertEqual(result.returncode, 0, result.stderr)
        outputs = self.outputs()
        self.assertNotIn("publication-matrix", outputs)
        self.assertEqual(json.loads(outputs["universal-publication"]), {
            "loaders": "paper\nfolia\npurpur\nvelocity",
            "game-versions": "1.21.5\n1.21.6\n26.1\n26.1.2\n26.2\n26.4",
        })
        self.assertNotIn("26.1", {row["minecraft"] for row in json.loads(outputs["sync-matrix"])["include"]})

    def test_legacy_scoped_coverage_still_uses_exact_loader_routes_and_tested_velocity_union(self):
        metadata = run_path(str(SCRIPTS / "plugin-compatibility.py"))["plugin_compatibility"](self.root)
        self.assertEqual(metadata["scoped-publications"], {
            "paper": {"label": "Paper", "game-versions": ["1.21.5", "1.21.6", "26.1.2", "26.4"]},
            "folia": {"label": "Folia", "game-versions": ["1.21.6", "26.1.2"]},
            "purpur": {"label": "Purpur", "game-versions": ["26.1.2", "26.2", "26.4"]},
            "velocity": {"label": "Velocity", "game-versions": ["1.21.5", "1.21.6", "26.1.2", "26.2", "26.4"]},
        })


class ReleaseAssetsTest(unittest.TestCase):
    version = "0.4.0-beta.2"
    universal_name = "EClean-Modern-0.4.0-beta.2-universal.jar"
    universal = f"universal/build/libs/{universal_name}"
    payload = b"packaged universal release bytes"

    def setUp(self):
        workspace = tempfile.TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.root = Path(workspace.name)
        self.output = self.root / "github-output"
        scripts = self.root / ".github/scripts"
        scripts.mkdir(parents=True)
        shutil.copyfile(SCRIPTS / "plugin-compatibility.py", scripts / "plugin-compatibility.py")
        self.mods = [
            f"{loader}/build/26.1.2/libs/EClean-Modern-{self.version}-{loader}.jar"
            for loader in ("fabric", "neoforge")
        ]
        for loader, path in zip(("fabric", "neoforge"), self.mods):
            self.write_jar(path, loader.encode())
            self.write_jar(path.replace(".jar", "-mc26.1.2.jar"))
        # Neither previous releases nor separate platform JARs count as release assets.
        self.write_jar(self.universal.replace("beta.2", "beta.1"))
        self.write_jar(f"paper/build/libs/EClean-Modern-abc0123-{self.version}-paper.jar")
        self.write_jar(f"velocity/build/libs/EClean-Modern-{self.version}-velocity.jar")

    def write_jar(self, relative_path, payload=b"mock jar"):
        path = self.root / relative_path
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(payload)

    def validate(self):
        return subprocess.run(
            [sys.executable, "-c", python_step("assets")], cwd=self.root,
            env={**os.environ, "GITHUB_OUTPUT": str(self.output), "RELEASE_VERSION": self.version},
            capture_output=True, text=True, timeout=10,
        )

    def test_rejects_missing_exact_universal_even_with_stale_jars(self):
        result = self.validate()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(self.universal, result.stderr)
        self.assertFalse(self.output.exists())

    def test_rejects_empty_universal_and_missing_mod(self):
        self.write_jar(self.universal, b"")
        (self.root / self.mods[-1]).unlink()
        result = self.validate()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(self.universal, result.stderr)
        self.assertIn(self.mods[-1], result.stderr)
        self.assertFalse(self.output.exists())

    def test_outputs_only_three_exact_assets_and_all_checksums(self):
        self.write_jar(self.universal, self.payload)
        result = self.validate()
        self.assertEqual(result.returncode, 0, result.stderr)
        lines = self.output.read_text(encoding="utf-8").splitlines()
        self.assertEqual(lines[:2], [
            f"universal-file={self.universal_name}", f"universal-sha512={hashlib.sha512(self.payload).hexdigest()}"
        ])
        self.assertEqual(json.loads(lines[2].removeprefix("mod-assets=")), {
            loader: {"path": path, "filename": Path(path).name, "sha256": hashlib.sha256(loader.encode()).hexdigest()}
            for loader, path in zip(("fabric", "neoforge"), self.mods)
        })
        self.assertEqual(lines[3:], [
            "files<<RELEASE_ASSETS", self.universal, *self.mods, "RELEASE_ASSETS",
        ])

    def test_staged_release_rejects_mod_bytes_changed_after_the_smoke_matrix(self):
        self.write_jar(self.universal, self.payload)
        result = self.validate()
        self.assertEqual(result.returncode, 0, result.stderr)
        lines = self.output.read_text(encoding="utf-8").splitlines()
        script = "".join(workflow_job(WORKFLOW, "release")).split("python3 - <<'PY'\n", 1)[1]
        check = textwrap.dedent(script.split("\n          PY\n", 1)[0])
        env = {**os.environ, "RELEASE_VERSION": self.version, "RELEASE_FILES": "\n".join(lines[4:-1]),
               "MOD_ASSETS": lines[2].removeprefix("mod-assets=")}

        def verify():
            return subprocess.run([sys.executable, "-c", check], cwd=self.root, env=env,
                                  capture_output=True, text=True, timeout=10)

        result = verify()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.write_jar(self.mods[-1], b"same filename but untested bytes")
        result = verify()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("checksums differ", result.stderr)


class ReleasePublicationTest(unittest.TestCase):
    def test_build_consumes_full_sync_matrix_without_replacing_independent_checks(self):
        build = "".join(workflow_job(BUILD, "build"))
        smoke = "".join(workflow_job(BUILD, "universal-sync-smoke"))
        paper = "".join(workflow_job(BUILD, "paper-smoke"))
        mods = "".join(workflow_job(BUILD, "mod-smoke"))
        self.assertIn("needs: build", smoke)
        self.assertIn("matrix: ${{ fromJSON(needs.build.outputs.sync-matrix) }}", smoke)
        self.assertIn('velocity-sync-smoke.py "$BACKEND" --minecraft "$MINECRAFT_VERSION"', smoke)
        self.assertIn("name: EClean-Universal-sync-${{ matrix.backend }}-${{ matrix.minecraft }}", smoke)
        self.assertIn('paper-smoke.py "$@"', paper)
        self.assertIn(":mod-common:check -PminecraftVersion=26.4", build)
        self.assertEqual(build.count(":fabric:build :neoforge:build -PminecraftVersion=26.1.2 -PcrossVersionMod=true"), 1)
        self.assertIn("matrix: ${{ fromJSON(needs.build.outputs.mod-smoke-matrix) }}", mods)
        self.assertIn("fromJSON(needs.build.outputs.mod-assets)[matrix.loader].sha256", mods)
        self.assertEqual(build.count("name: EClean-Modern-Mods"), 1)
        self.assertEqual(mods.count("name: EClean-Modern-Mods"), 1)
        self.assertNotIn(":build", mods)
        self.assertIn("--moonrise", mods)

    def test_tag_depends_on_full_release_matrix_testing_the_exact_staged_bytes(self):
        prepare = "".join(workflow_job(WORKFLOW, "prepare"))
        smoke = "".join(workflow_job(WORKFLOW, "universal-sync-smoke"))
        mods = "".join(workflow_job(WORKFLOW, "mod-smoke"))
        release = "".join(workflow_job(WORKFLOW, "release"))
        self.assertIn("ref: ${{ github.sha }}", prepare)
        self.assertIn("ref: ${{ github.sha }}", smoke)
        self.assertIn("ref: ${{ github.sha }}", mods)
        self.assertIn("ref: ${{ github.sha }}", release)
        self.assertNotIn("contents: write", prepare + smoke + mods)
        self.assertNotIn("git push", prepare + smoke + mods)
        self.assertEqual(prepare.count(":fabric:build :neoforge:build -PminecraftVersion=26.1.2 -PcrossVersionMod=true"), 1)
        self.assertIn("needs: prepare", smoke)
        self.assertIn("matrix: ${{ fromJSON(needs.prepare.outputs.sync-matrix) }}", smoke)
        self.assertIn('velocity-sync-smoke.py "$BACKEND" --minecraft "$MINECRAFT_VERSION"', smoke)
        self.assertIn("matrix: ${{ fromJSON(needs.prepare.outputs.mod-smoke-matrix) }}", mods)
        self.assertIn("fromJSON(needs.prepare.outputs.mod-assets)[matrix.loader].sha256", mods)
        self.assertIn("needs: [prepare, universal-sync-smoke, mod-smoke]", release)
        self.assertNotIn("if: always()", release)
        self.assertNotIn("continue-on-error", smoke + mods + release)
        self.assertNotIn(":build", mods)
        for workflow in (WORKFLOW, BUILD):
            mod_smoke = "".join(workflow_job(workflow, "mod-smoke"))
            self.assertIn('mod-smoke.py "$MOD_LOADER" "$MINECRAFT_VERSION" --artifact "$MOD_ARTIFACT" --artifact-sha256 "$MOD_SHA256"', mod_smoke)
            self.assertIn('velocity-sync-smoke.py "$MOD_LOADER" --minecraft "$MINECRAFT_VERSION" --artifact "$MOD_ARTIFACT" --artifact-sha256 "$MOD_SHA256"', mod_smoke)
            self.assertIn("if: matrix.minecraft == '26.2'", mod_smoke)
            self.assertIn("--moonrise", mod_smoke)
        self.assertIn("name: EClean-release-universal-${{ github.run_attempt }}", prepare)
        self.assertIn("name: EClean-release-universal-${{ needs.prepare.outputs.artifact-attempt }}", smoke)
        self.assertIn("name: EClean-release-bundle-${{ github.run_attempt }}", prepare)
        self.assertIn("name: EClean-release-bundle-${{ needs.prepare.outputs.artifact-attempt }}", release)
        self.assertIn("name: EClean-release-bundle-${{ needs.prepare.outputs.artifact-attempt }}", mods)
        for job in (smoke, mods, release):
            self.assertIn("UNIVERSAL_SHA512: ${{ needs.prepare.outputs.universal-sha512 }}", job)
            self.assertIn('"$UNIVERSAL_SHA512" "universal/build/libs/$UNIVERSAL_FILE" | sha512sum --check --strict', job)
        self.assertLess(release.index("sha512sum --check --strict"), release.index("git push origin"))
        self.assertLess(release.index('assets["mods"]'), release.index("git push origin"))
        self.assertIn("files: ${{ needs.prepare.outputs.files }}", release)

    def test_plugin_publication_has_one_universal_upload_and_verified_github_asset(self):
        prepare = "".join(workflow_job(WORKFLOW, "prepare"))
        release = "".join(workflow_job(WORKFLOW, "release"))
        job = "".join(workflow_job(WORKFLOW, "publish-modrinth-plugins"))
        self.assertIn("universal-publication: ${{ steps.version.outputs.universal-publication }}", prepare)
        self.assertIn("universal-publication: ${{ needs.prepare.outputs.universal-publication }}", release)
        self.assertIn("game-range: ${{ needs.prepare.outputs.game-range }}", release)
        self.assertIn("needs: release", job)
        self.assertNotIn("matrix:", job)
        self.assertEqual(job.count("uses: Kira-NT/mc-publish@"), 1)
        self.assertIn('gh release download "v$RELEASE_VERSION"', job)
        self.assertIn('"$UNIVERSAL_SHA512" "release/$UNIVERSAL_FILE" | sha512sum --check --strict', job)
        self.assertLess(job.index("sha512sum --check --strict"), job.index("uses: Kira-NT/mc-publish@"))
        self.assertIn("files: release/${{ needs.release.outputs.universal-file }}", job)
        self.assertIn("modrinth-name: ${{ needs.release.outputs.version }} Universal · Minecraft ${{ needs.release.outputs.game-range }}", job)
        self.assertIn("modrinth-version: ${{ needs.release.outputs.version }}+universal", job)
        self.assertIn("version-type: ${{ needs.release.outputs.modrinth-version-type }}", job)
        self.assertIn("modrinth-unfeature-mode: none", job)
        self.assertIn("loaders: ${{ fromJSON(needs.release.outputs.universal-publication).loaders }}", job)
        self.assertIn("game-versions: ${{ fromJSON(needs.release.outputs.universal-publication).game-versions }}", job)

    def test_production_manifest_keeps_all_30_official_routes_and_13_aggregate_tags(self):
        metadata = run_path(str(SCRIPTS / "plugin-compatibility.py"))["plugin_compatibility"](WORKFLOW.parents[2])
        fixtures = json.loads(FIXTURES.read_text(encoding="utf-8"))
        routes = metadata["sync"]["include"]
        self.assertEqual(len(routes), 30)
        self.assertEqual({(row["backend"], row["minecraft"]) for row in routes}, {
            (backend, game) for backend in ("paper", "folia", "purpur") for game in fixtures[backend]
        })
        self.assertEqual(len(metadata["universal-publication"]["game-versions"]), 13)
        self.assertEqual(metadata["universal-publication"]["game-versions"], fixtures["games"])

    def test_mod_publication_has_two_loader_only_outputs_with_checked_bytes_and_tags(self):
        prepare = "".join(workflow_job(WORKFLOW, "prepare"))
        release = "".join(workflow_job(WORKFLOW, "release"))
        job = "".join(workflow_job(WORKFLOW, "publish-modrinth-mods"))
        self.assertIn("mod-publication: ${{ steps.version.outputs.mod-publication }}", prepare)
        self.assertIn("mod-publication: ${{ needs.prepare.outputs.mod-publication }}", release)
        self.assertIn("mod-assets: ${{ needs.prepare.outputs.mod-assets }}", release)
        self.assertIn("matrix: ${{ fromJSON(needs.release.outputs.mod-publication) }}", job)
        self.assertNotIn("matrix.minecraft", job)
        self.assertIn("modrinth-version: ${{ needs.release.outputs.version }}+${{ matrix.loader }}", job)
        self.assertIn("game-versions: ${{ matrix.game-versions }}", job)
        self.assertIn("modrinth-dependencies: ${{ matrix.dependencies }}", job)
        self.assertIn("modrinth-unfeature-mode: none", job)
        self.assertIn('"$MOD_SHA256" "release/$MOD_FILE" | sha256sum --check --strict', job)
        self.assertLess(job.index("sha256sum --check --strict"), job.index("uses: Kira-NT/mc-publish@"))


if __name__ == "__main__":
    unittest.main()
