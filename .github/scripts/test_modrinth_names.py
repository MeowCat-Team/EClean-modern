"""Offline checks for the metadata-only Modrinth naming plan."""

from pathlib import Path
import runpy
import unittest


names = runpy.run_path(str(Path(__file__).with_name("modrinth-names.py")))
build_plan = names["build_plan"]
RenameError = names["RenameError"]


class ModrinthNamingTest(unittest.TestCase):
    def listing(self, version_id, version_number, loaders, game_versions, *, name="Legacy title"):
        return {
            "project_id": names["PROJECT_ID"], "id": version_id, "name": name,
            "version_number": version_number, "loaders": loaders, "game_versions": game_versions,
        }

    def test_standalone_purpur_canonical_listing_is_idempotent(self):
        base = "0.4.0-beta.2"
        number = f"{base}+purpur.26.1.2"
        name = f"{base} (Purpur, MC 26.1.2)"
        listing = self.listing("purpur", number, ["purpur"], ["26.1.2"], name=name)
        [rename] = build_plan([listing], base)
        self.assertEqual(rename.payload(), {"name": name, "version_number": number})
        self.assertFalse(rename.changed)

    def test_purpur_requires_one_verified_game_exclusively_on_purpur(self):
        base = "0.4.0-beta.2"
        for loaders, games, reason in (
            (["purpur"], ["26.2"], "one verified game version"),
            (["purpur"], ["26.1.2", "26.2"], "one verified game version"),
            (["paper", "folia", "purpur"], ["26.1.2"], "not exclusively"),
            (["paper", "folia"], ["26.1.2"], "platform suffix does not match"),
        ):
            with self.subTest(loaders=loaders, games=games):
                listing = self.listing("purpur", f"{base}+purpur.26.1.2", loaders, games)
                with self.assertRaisesRegex(RenameError, reason):
                    build_plan([listing], base)

    def test_legacy_names_remain_the_same_and_velocity_stays_untouched(self):
        base = "0.3.4"
        listings = [
            self.listing("paper", base, ["folia", "paper"], ["26.1.2"]),
            self.listing("fabric", base, ["fabric"], ["26.2"]),
            self.listing("neoforge", base, ["neoforge"], ["26.3"]),
            self.listing("velocity", f"{base}+velocity", ["velocity"], ["26.1.2"], name=f"{base} (Velocity)"),
        ]
        self.assertEqual({rename.id: rename.payload() for rename in build_plan(listings, base)}, {
            "paper": {"name": f"{base} (Paper / Folia, MC 26.1.2)", "version_number": f"{base}+paper.26.1.2"},
            "fabric": {"name": f"{base} (Fabric, MC 26.2)", "version_number": f"{base}+fabric.26.2"},
            "neoforge": {"name": f"{base} (NeoForge, MC 26.3)", "version_number": f"{base}+neoforge.26.3"},
        })


if __name__ == "__main__":
    unittest.main()
