"""Rename existing EClean Modrinth versions; defaults to a read-only plan.

Only project VW7EmMIj and the name/version_number fields are writable.
API: https://docs.modrinth.com/api/operations/modifyversion/
"""

from __future__ import annotations

import argparse
from dataclasses import dataclass
import json
import os
from pathlib import Path
import re
from runpy import run_path
import sys
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


PROJECT_ID = "VW7EmMIj"
API = "https://api.modrinth.com/v2"
MOD_GAMES = {"26.1.2", "26.2", "26.3", "26.4"}
CROSS_MODS = {"fabric", "neoforge"}
SCOPED_PLATFORMS = {"paper", "folia", "purpur", "velocity"}
LEGACY_SUFFIXES = {"paper", "purpur", "fabric", "neoforge"}
USER_AGENT = "EClean-Modern/version-names (https://github.com/MeowCat-Team/EClean-modern)"
GUARDED_FIELDS = (
    "id", "project_id", "files", "dependencies", "loaders", "game_versions", "changelog",
    "version_type", "featured", "status", "requested_status", "environment", "date_published", "author_id",
)


class RenameError(Exception):
    """An error safe to print without credentials or response bodies."""


@dataclass(frozen=True)
class Rename:
    before: dict[str, Any]
    name: str
    number: str

    @property
    def id(self) -> str:
        return self.before["id"]

    @property
    def changed(self) -> bool:
        return self.before["name"] != self.name or self.before["version_number"] != self.number

    def payload(self) -> dict[str, str]:
        return {"name": self.name, "version_number": self.number}


class Modrinth:
    def __init__(self, token: str | None = None):
        self.token = token

    def request(self, method: str, path: str, payload: dict[str, str] | None = None) -> Any:
        # URLs and payload fields cannot be supplied by workflow inputs or API responses.
        if path != f"/project/{PROJECT_ID}/version" and not re.fullmatch(r"/version/[A-Za-z0-9]{1,32}", path):
            raise RenameError("Refusing an unexpected Modrinth API path")
        if method not in {"GET", "PATCH"} or (method == "GET" and payload is not None) or (
            method == "PATCH" and (not path.startswith("/version/") or not self.token or set(payload or {}) != {"name", "version_number"})
        ):
            raise RenameError("Refusing an unexpected Modrinth operation")
        headers = {"User-Agent": USER_AGENT, "Accept": "application/json"}
        if self.token:
            headers["Authorization"] = self.token
        data = None
        if payload is not None:
            headers["Content-Type"] = "application/json"
            data = json.dumps(payload).encode("utf-8")
        try:
            with urlopen(Request(API + path, data=data, headers=headers, method=method), timeout=30) as response:
                content = response.read()
                return json.loads(content) if content else None
        except HTTPError as failure:
            # Never print response bodies, request headers, tokens, or raw network errors.
            raise RenameError(f"Modrinth {method} failed with HTTP {failure.code}") from None
        except (URLError, TimeoutError, OSError):
            raise RenameError(f"Modrinth {method} could not complete; check connectivity and retry") from None
        except (ValueError, UnicodeError):
            raise RenameError(f"Modrinth {method} returned invalid JSON") from None

    def versions(self) -> Any:
        return self.request("GET", f"/project/{PROJECT_ID}/version")

    def version(self, version_id: str) -> Any:
        return self.request("GET", f"/version/{version_id}")

    def patch(self, rename: Rename) -> None:
        self.request("PATCH", f"/version/{rename.id}", rename.payload())


def validate_base(base: str) -> None:
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?", base):
        raise RenameError("base_version must be a release number such as 0.3.4, without platform metadata")


def paper_games() -> list[str]:
    """Use the same ordered compatibility list as the build and release workflows."""
    try:
        compatibility = json.loads((Path(__file__).resolve().parents[2] / "paper/compatibility.json").read_text(encoding="utf-8"))
        games = [entry["minecraft"] for entry in compatibility["versions"]]
        if (not games or any(not isinstance(game, str) or not re.fullmatch(r"[0-9]+(?:\.[0-9]+){1,2}", game) for game in games)
                or len(set(games)) != len(games)
                or games != sorted(games, key=lambda game: tuple(map(int, game.split("."))))
                or compatibility["minimum"] != games[0] or compatibility["maximum"] != games[-1]):
            raise ValueError("Invalid compatibility order or bounds")
        return games
    except (OSError, ValueError, KeyError, TypeError):
        raise RenameError("Paper compatibility manifest is missing or invalid") from None


def purpur_games() -> set[str]:
    """Purpur uses only the games with pinned real-server sync fixtures, not the Paper range."""
    try:
        fixtures = json.loads((Path(__file__).resolve().parents[1] / "velocity-sync-fixtures.json").read_text(encoding="utf-8"))
        games = fixtures["purpur"]
        if not isinstance(games, dict) or not games or any(not re.fullmatch(r"[0-9]+(?:\.[0-9]+){1,2}", game) for game in games):
            raise ValueError("Invalid Purpur fixture versions")
        return set(games)
    except (OSError, ValueError, KeyError, TypeError):
        raise RenameError("Purpur fixture manifest is missing or invalid") from None


def plugin_publications() -> dict[str, Any]:
    """Use the shared aggregate tags and independent scoped route coverage."""
    script = Path(__file__).resolve().with_name("plugin-compatibility.py")
    try:
        return run_path(str(script))["plugin_compatibility"](script.parents[2])
    except (OSError, ValueError, KeyError, TypeError, SystemExit):
        raise RenameError("Plugin publication compatibility manifests are missing or invalid") from None


def mod_publications() -> dict[str, Any]:
    script = Path(__file__).resolve().with_name("plugin-compatibility.py")
    try:
        metadata = run_path(str(script))["mod_compatibility"](script.parents[2])
        return {row["loader"]: row for row in metadata["publication"]["include"]}
    except (OSError, ValueError, KeyError, TypeError, SystemExit):
        raise RenameError("Cross-version mod compatibility manifest is missing or invalid") from None


def build_plan(versions: Any, base: str) -> list[Rename]:
    validate_base(base)
    supported_paper = paper_games()
    if not isinstance(versions, list):
        raise RenameError("Modrinth did not return a complete project version list")
    ids: set[str] = set()
    numbers: dict[str, set[str]] = {}
    selected: list[tuple[dict[str, Any], str | None, bool]] = []
    for version in versions:
        if not isinstance(version, dict) or version.get("project_id") != PROJECT_ID:
            raise RenameError("Project version list contains an unexpected project or response shape")
        version_id, number = version.get("id"), version.get("version_number")
        if not isinstance(version_id, str) or not re.fullmatch(r"[A-Za-z0-9]{1,32}", version_id) or version_id in ids:
            raise RenameError("Project version list contains an invalid or duplicate version ID")
        if not isinstance(number, str):
            raise RenameError("Project version list contains an invalid version number")
        ids.add(version_id)
        numbers.setdefault(number, set()).add(version_id)
        if number == base:
            selected.append((version, None, False))
        elif number.startswith(base + "+"):
            suffix, dotted, _ = number[len(base) + 1:].partition(".")
            if not dotted and suffix in SCOPED_PLATFORMS:
                selected.append((version, suffix, True))
            elif not dotted and (suffix == "universal" or suffix in CROSS_MODS):
                selected.append((version, suffix, False))
            elif dotted and suffix in LEGACY_SUFFIXES:
                selected.append((version, suffix, False))

    has_universal = any(suffix == "universal" for _, suffix, _ in selected)
    if has_universal and (base in numbers or any(
        number.startswith(base + "+") and number[len(base) + 1:].partition(".")[0] in SCOPED_PLATFORMS
        for number in numbers
    )):
        raise RenameError("Universal and legacy plugin versions coexist for this release; resolve that explicitly first")
    cross_loaders = {suffix for version, suffix, _ in selected
                     if suffix in CROSS_MODS and version["version_number"] == f"{base}+{suffix}"}
    if any(number.startswith(f"{base}+{loader}.") for loader in cross_loaders for number in numbers) or any(
        suffix is None and version.get("loaders") in ([loader] for loader in cross_loaders)
        for version, suffix, _ in selected
    ):
        raise RenameError("Cross-version and legacy mod listings coexist for the same release and loader")

    # +velocity predates the scoped publication scheme. Leave it untouched when
    # its release group uses the historical backend format, even if its games
    # were not all pinned by today's matrix.
    if (any(not scoped and suffix in {None, "paper", "purpur"} for _, suffix, scoped in selected)
            and not any(scoped and suffix != "velocity" for _, suffix, scoped in selected)):
        selected = [item for item in selected if item[1] != "velocity"]
    if not selected:
        raise RenameError(f"No existing versions match base_version {base}; nothing was modified")

    metadata = plugin_publications() if has_universal or any(scoped for _, _, scoped in selected) else {}
    publications = metadata.get("scoped-publications", {})
    mod_metadata = mod_publications() if cross_loaders else {}
    plan: list[Rename] = []
    destinations: set[str] = set()
    for version, suffix, scoped in selected:
        version_id = version["id"]
        if not isinstance(version.get("name"), str):
            raise RenameError(f"Version {version_id} has an invalid display name")
        games, loaders = version.get("game_versions"), version.get("loaders")
        if (not isinstance(games, list) or not games or any(not isinstance(game, str) for game in games)
                or len(set(games)) != len(games)):
            raise RenameError(f"Version {version_id} has invalid or duplicate game versions")
        if not isinstance(loaders, list) or not loaders or any(not isinstance(loader, str) for loader in loaders):
            raise RenameError(f"Version {version_id} has invalid loaders")
        loader_set = set(loaders)
        if len(loader_set) != len(loaders):
            raise RenameError(f"Version {version_id} has duplicate loaders")
        if suffix == "universal":
            universal = metadata["universal-publication"]
            if loader_set != set(universal["loaders"]):
                raise RenameError(f"Universal version {version_id} must have exactly the Paper, Folia, Purpur, and Velocity loaders")
            aggregate = universal["game-versions"]
            game_set = set(games)
            ordered = [game for game in aggregate if game in game_set]
            if len(ordered) != len(games):
                raise RenameError(f"Universal version {version_id} contains unsupported aggregate game versions")
            first, last = aggregate.index(ordered[0]), aggregate.index(ordered[-1])
            if ordered != aggregate[first:last + 1]:
                raise RenameError(f"Universal version {version_id} has gaps in its aggregate game range")
            # Older Universal ranges remain canonical if the aggregate expands later.
            game_range = ordered[0] if first == last else f"{ordered[0]}–{ordered[-1]}"
            target_name, target_number = f"{base} Universal · Minecraft {game_range}", version["version_number"]
        elif suffix in cross_loaders:
            if loader_set != {suffix}:
                raise RenameError(f"Version {version_id} platform suffix does not match its loaders")
            publication = mod_metadata[suffix]
            if not set(games) <= set(publication["game-versions"].splitlines()):
                raise RenameError(f"Version {version_id} contains unverified game versions for {suffix}")
            target_name, target_number = f"{base} ({publication['label']})", version["version_number"]
        elif scoped:
            if suffix is None or loader_set != {suffix}:
                raise RenameError(f"Version {version_id} platform suffix does not match its loaders")
            if suffix not in publications:
                raise RenameError(f"Version {version_id} platform is missing from the publication compatibility manifests")
            label = publications[suffix]["label"]
            if not set(games) <= set(publications[suffix]["game-versions"]):
                raise RenameError(f"{label} version {version_id} contains unverified game versions")
            target_name, target_number = f"{base} ({label})", version["version_number"]
        else:
            if loader_set in ({"fabric"}, {"neoforge"}):
                platform = next(iter(loader_set))
                label = "Fabric" if platform == "fabric" else "NeoForge"
                if len(games) != 1 or games[0] not in MOD_GAMES:
                    raise RenameError(f"{label} version {version_id} must have one supported game version ({', '.join(sorted(MOD_GAMES))})")
                game = games[0]
            elif loader_set <= {"paper", "folia"}:
                platform, label = "paper", "Paper / Folia"
                if not set(games) <= set(supported_paper):
                    raise RenameError(f"Paper version {version_id} contains unverified game versions")
                ordered = [game for game in supported_paper if game in games]
                first, last = supported_paper.index(ordered[0]), supported_paper.index(ordered[-1])
                if ordered != supported_paper[first:last + 1]:
                    raise RenameError(f"Paper version {version_id} has gaps in its declared compatibility range")
                game = ordered[0] if len(ordered) == 1 else f"{ordered[0]}-{ordered[-1]}"
            elif loader_set == {"purpur"}:
                platform, label = "purpur", "Purpur"
                if len(games) != 1 or games[0] not in purpur_games():
                    raise RenameError(f"Purpur version {version_id} must have one verified game version")
                game = games[0]
            else:
                raise RenameError(f"Version {version_id} is not exclusively Paper/Folia, Purpur, Fabric, or NeoForge")
            target_name, target_number = f"{base} ({label}, MC {game})", f"{base}+{platform}.{game}"
            if suffix is not None and (suffix != platform or version["version_number"] != target_number):
                raise RenameError(f"Version {version_id} platform suffix does not match its loaders and game version")
        if target_number in destinations or numbers.get(target_number, set()) - {version_id}:
            raise RenameError(f"Target version_number {target_number} collides with another existing or planned version")
        destinations.add(target_number)
        plan.append(Rename(version, target_name, target_number))
    return sorted(plan, key=lambda rename: rename.number)


def guard_snapshot(current: Any, rename: Rename, *, renamed: bool) -> None:
    if not isinstance(current, dict) or any(current.get(field) != rename.before.get(field) for field in GUARDED_FIELDS):
        raise RenameError(f"Version {rename.id} changed protected metadata; stop and inspect before retrying")
    expected = rename.payload() if renamed else {field: rename.before[field] for field in ("name", "version_number")}
    if any(current.get(field) != value for field, value in expected.items()):
        raise RenameError(f"Version {rename.id} did not match the expected names; stop and inspect before retrying")


def execute(client: Modrinth, base: str, apply: bool = False) -> list[Rename]:
    # Validate every target and every collision before the first PATCH.
    plan = build_plan(client.versions(), base)
    print(json.dumps({"project_id": PROJECT_ID, "base_version": base, "mode": "apply" if apply else "check", "plan": [
        {"id": rename.id, "before": {field: rename.before[field] for field in ("name", "version_number")},
         "after": rename.payload(), "changed": rename.changed} for rename in plan
    ]}, indent=2))
    if not apply:
        print("Read-only plan complete. Pass --apply with MODRINTH_TOKEN to update these two fields.")
        return plan
    # Re-read the whole project, then every selected version, before making any mutation.
    fresh = build_plan(client.versions(), base)
    if [(item.id, item.payload()) for item in fresh] != [(item.id, item.payload()) for item in plan]:
        raise RenameError("Project version targets changed after planning; retry from a new plan")
    for rename in plan:
        guard_snapshot(client.version(rename.id), rename, renamed=False)
    for rename in plan:
        if rename.changed:
            client.patch(rename)
        guard_snapshot(client.version(rename.id), rename, renamed=True)
        print(f"Verified {rename.id}: {rename.number}" + (" (already correct)" if not rename.changed else ""))
    return plan


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-version", required=True, help="Existing release number, for example 0.3.4")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--check", "--dry-run", action="store_true", help="Print a read-only plan (the default)")
    mode.add_argument("--apply", action="store_true", help="Apply only name and version_number, then verify")
    args = parser.parse_args()
    try:
        validate_base(args.base_version)
        token = os.environ.get("MODRINTH_TOKEN") if args.apply else None
        if args.apply and not token:
            raise RenameError("MODRINTH_TOKEN is required for --apply")
        execute(Modrinth(token), args.base_version, args.apply)
        return 0
    except RenameError as failure:
        print(f"Error: {failure}", file=sys.stderr)
        return 1
    except Exception:
        print("Error: unexpected failure; request details and credentials are suppressed", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
