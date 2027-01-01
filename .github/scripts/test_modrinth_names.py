"""Offline checks for the metadata-only Modrinth naming plan."""

from contextlib import redirect_stdout
from copy import deepcopy
from io import StringIO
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
            (["purpur"], ["26.1.1"], "one verified game version"),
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

    def test_historic_combined_release_is_unchanged_with_velocity_outside_current_scope(self):
        base = "0.4.0-beta.2"
        paper_range = "1.21.5-26.4"
        paper_games = ["1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11",
                       "26.1.1", "26.1.2", "26.2", "26.3", "26.4"]
        backend_listings = [
            self.listing("paper", f"{base}+paper.{paper_range}", ["paper", "folia"], paper_games,
                         name=f"{base} (Paper / Folia, MC {paper_range})"),
            self.listing("purpur", f"{base}+purpur.26.1.2", ["purpur"], ["26.1.2"],
                         name=f"{base} (Purpur, MC 26.1.2)"),
        ]
        for velocity_games in (["26.1.2"], ["26.1", "26.1.2"]):
            with self.subTest(velocity_games=velocity_games):
                velocity = self.listing("velocity", f"{base}+velocity", ["velocity"], velocity_games,
                                        name=f"{base} (Velocity)")
                plan = build_plan(backend_listings + [velocity], base)
                self.assertEqual([rename.id for rename in plan], ["paper", "purpur"])
                self.assertTrue(all(not rename.changed for rename in plan))

    def test_exact_suffixes_preserve_scoped_game_subsets_in_read_only_plan(self):
        base = "0.4.0-beta.3"
        cases = {
            "paper": ("Paper", ["26.4", "1.21.5", "26.1.1"]),
            "folia": ("Folia", ["1.21.11", "26.3"]),
            "purpur": ("Purpur", ["1.21.10", "26.2", "26.4"]),
            "velocity": ("Velocity", ["1.21.7", "26.1.1", "26.4"]),
        }
        listings = [self.listing(suffix, f"{base}+{suffix}", [suffix], games)
                    for suffix, (_, games) in cases.items()]
        # Lookalikes are not scoped publications, even if they have matching loaders.
        listings.append(self.listing("unrelated", f"{base}+folia.26.3", ["folia"], ["26.3"]))
        for listing in listings:
            listing["files"] = [{"filename": "eclean-universal.jar"}]
        snapshot = deepcopy(listings)

        class ReadOnlyClient:
            def versions(self):
                return listings

        with redirect_stdout(StringIO()) as output:
            plan = names["execute"](ReadOnlyClient(), base)
        self.assertIn("Read-only plan complete", output.getvalue())
        self.assertEqual(listings, snapshot)
        self.assertEqual({rename.id: rename.payload() for rename in plan}, {
            suffix: {"name": f"{base} ({label})", "version_number": f"{base}+{suffix}"}
            for suffix, (label, _) in cases.items()
        })
        self.assertTrue(all(rename.changed for rename in plan))
        canonical = [{**rename.before, **rename.payload()} for rename in plan]
        self.assertTrue(all(not rename.changed for rename in build_plan(canonical, base)))

    def test_scoped_suffix_requires_a_single_matching_loader(self):
        base = "0.4.0-beta.3"
        for suffix, loaders, reason in (
            ("paper", ["paper", "folia"], "platform suffix does not match"),
            ("folia", ["paper"], "platform suffix does not match"),
            ("purpur", ["purpur", "purpur"], "duplicate loaders"),
            ("velocity", ["paper"], "platform suffix does not match"),
        ):
            with self.subTest(suffix=suffix, loaders=loaders):
                listing = self.listing(suffix, f"{base}+{suffix}", loaders, ["26.1.2"])
                with self.assertRaisesRegex(RenameError, reason):
                    build_plan([listing], base)

    def test_scoped_suffix_rejects_games_outside_its_route_set(self):
        base = "0.4.0-beta.3"
        for suffix, games, reason in (
            ("paper", ["26.1"], "unverified game versions"),
            ("folia", ["26.1.2", "1.21.7"], "unverified game versions"),
            ("purpur", ["26.1.1"], "unverified game versions"),
            # 26.1 has a Velocity protocol pin, but no tested backend.
            ("velocity", ["26.1.2", "26.1"], "unverified game versions"),
            ("velocity", [], "invalid or duplicate game versions"),
            ("velocity", ["26.1.2", "26.1.2"], "invalid or duplicate game versions"),
        ):
            with self.subTest(suffix=suffix, games=games):
                listing = self.listing(suffix, f"{base}+{suffix}", [suffix], games)
                with self.assertRaisesRegex(RenameError, reason):
                    build_plan([listing], base)

    def test_scoped_version_number_collision_is_rejected(self):
        base = "0.4.0-beta.3"
        listings = [self.listing(version_id, f"{base}+velocity", ["velocity"], ["26.1.2"])
                    for version_id in ("one", "two")]
        with self.assertRaisesRegex(RenameError, "collides"):
            build_plan(listings, base)

    def test_legacy_paper_range_gaps_are_still_rejected(self):
        base = "0.4.0-beta.2"
        listing = self.listing("paper", f"{base}+paper.1.21.5-1.21.7", ["paper", "folia"], ["1.21.5", "1.21.7"])
        with self.assertRaisesRegex(RenameError, "gaps in its declared compatibility range"):
            build_plan([listing], base)


if __name__ == "__main__":
    unittest.main()
