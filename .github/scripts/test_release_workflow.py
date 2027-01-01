"""Exercise the validation and publication contracts of the manual Release workflow."""

import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import textwrap
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / "workflows" / "release.yml"
FIXTURES = WORKFLOW.parents[1] / "velocity-sync-fixtures.json"


def python_step(step_id):
    workflow = WORKFLOW.read_text(encoding="utf-8")
    step = workflow.split(f"\n        id: {step_id}\n", 1)[1]
    heredoc = step.split("python3 - <<'PY'\n", 1)[1]
    return textwrap.dedent(heredoc.split("\n          PY\n", 1)[0])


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
        (resources / "plugin.yml").write_text("api-version: '26.1.2'\n", encoding="utf-8")
        (self.root / "paper/compatibility.json").write_text(json.dumps({
            "java": 25,
            "minimum": "26.1.2",
            "maximum": "26.2",
            "versions": [
                {"minecraft": version, "build": 1, "channel": "STABLE", "sha256": "a" * 64}
                for version in ("26.1.2", "26.2")
            ],
        }), encoding="utf-8")
        self.fixtures = self.root / ".github" / FIXTURES.name
        self.fixtures.parent.mkdir()
        self.fixtures.write_bytes(FIXTURES.read_bytes())

    def validate(self, declaration, minecraft="26.1.2"):
        (self.root / "build.gradle.kts").write_text(declaration, encoding="utf-8")
        return subprocess.run(
            [sys.executable, "-c", self.validator],
            cwd=self.root,
            env={**os.environ, "GITHUB_OUTPUT": str(self.output), "VELOCITY_SMOKE_MINECRAFT": minecraft},
            capture_output=True,
            text=True,
            timeout=10,
        )

    def test_beta_is_prerelease_and_not_latest(self):
        result = self.validate('allprojects {\n    version = "0.4.0-beta.2"\n}\n')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.output.read_text(encoding="utf-8").splitlines(), [
            "version=0.4.0-beta.2", "prerelease=true", "make-latest=false", "modrinth-version-type=beta",
            "game-version=26.1.2-26.2", "game-versions<<PAPER_GAME_VERSIONS", "26.1.2", "26.2",
            "PAPER_GAME_VERSIONS", "velocity-game-version=26.1.2",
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

    def test_rejects_unpinned_velocity_minecraft(self):
        result = self.validate('version = "0.4.0"\n', minecraft="26.3")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Velocity sync must use a pinned Minecraft version", result.stderr)
        self.assertFalse(self.output.exists())

    def test_rejects_purpur_fixture_that_does_not_verify_the_listed_game(self):
        for default, error in (
            ("26.2", "purpur sync fixture and release versions differ"),
            (None, "Missing purpur sync fixture"),
        ):
            with self.subTest(default=default):
                fixtures = json.loads(FIXTURES.read_text(encoding="utf-8"))
                if default is None:
                    del fixtures["purpur"]["26.1.2"]
                else:
                    fixtures["defaults"]["purpur"] = default
                self.fixtures.write_text(json.dumps(fixtures), encoding="utf-8")
                result = self.validate('version = "0.4.0-beta.2"\n')
                self.assertNotEqual(result.returncode, 0)
                self.assertIn(error, result.stderr)
                self.assertFalse(self.output.exists())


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
        self.mods = [
            f"{loader}/build/{minecraft}/libs/EClean-Modern-{self.version}-{loader}-mc{minecraft}.jar"
            for loader in ("fabric", "neoforge")
            for minecraft in ("26.1.2", "26.2", "26.3", "26.4")
        ]
        for path in self.mods:
            self.write_jar(path)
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

    def test_outputs_only_nine_exact_assets_and_universal_checksum(self):
        self.write_jar(self.universal, self.payload)
        result = self.validate()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.output.read_text(encoding="utf-8").splitlines(), [
            f"universal-file={self.universal_name}", f"universal-sha512={hashlib.sha512(self.payload).hexdigest()}",
            "files<<RELEASE_ASSETS", self.universal, *self.mods, "RELEASE_ASSETS",
        ])


class ReleasePublicationTest(unittest.TestCase):
    def test_plugin_publications_share_verified_asset_but_not_loader_metadata(self):
        workflow = WORKFLOW.read_text(encoding="utf-8")
        job = workflow.split("\n  publish-modrinth-plugins:\n", 1)[1].split("\n  publish-modrinth-mods:\n", 1)[0]
        rows = re.findall(r"(?m)^          - label: (.+)\n((?: {12}[^\n]+\n)+)", job)
        game = "${{ needs.release.outputs.game-version }}"
        games = "${{ needs.release.outputs.game-versions }}"
        sync_game = "${{ needs.release.outputs.velocity-game-version }}"
        self.assertEqual([(label, textwrap.dedent(fields).splitlines()) for label, fields in rows], [
            (f"Paper / Folia, MC {game}", [f"suffix: paper.{game}", "loaders: |", "  paper", "  folia", f"game-versions: {games}"]),
            (f"Purpur, MC {sync_game}", [f"suffix: purpur.{sync_game}", "loaders: purpur", f"game-versions: {sync_game}"]),
            ("Velocity", ["suffix: velocity", "loaders: velocity", f"game-versions: {sync_game}"]),
        ])
        self.assertIn('gh release download "v$RELEASE_VERSION"', job)
        self.assertIn('"$UNIVERSAL_SHA512" "release/$UNIVERSAL_FILE" | sha512sum --check --strict', job)
        self.assertIn("files: release/${{ needs.release.outputs.universal-file }}", job)
        self.assertIn("modrinth-name: ${{ needs.release.outputs.version }} (${{ matrix.label }})", job)
        self.assertIn("modrinth-version: ${{ needs.release.outputs.version }}+${{ matrix.suffix }}", job)
        self.assertIn("version-type: ${{ needs.release.outputs.modrinth-version-type }}", job)
        self.assertIn("loaders: ${{ matrix.loaders }}", job)
        self.assertIn("game-versions: ${{ matrix.game-versions }}", job)


if __name__ == "__main__":
    unittest.main()
