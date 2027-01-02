"""Validate the checked-in server coverage and derive CI and publication metadata."""

import hashlib
import json
from pathlib import Path
import re


BACKENDS = {"paper": "Paper", "folia": "Folia", "purpur": "Purpur"}
MOD_SYNC_MINECRAFT = "26.1.2"
MOD_LOADERS = {"fabric": "Fabric", "neoforge": "NeoForge"}
MOD_GRADLE_GAMES = {MOD_SYNC_MINECRAFT, "26.2", "26.3", "26.4"}


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def version_key(value):
    require(isinstance(value, str) and re.fullmatch(r"[0-9]+(?:\.[0-9]+){1,2}", value),
            f"Invalid Minecraft version: {value!r}")
    return tuple(map(int, value.split(".")))


def valid_build(entry):
    return isinstance(entry, dict) and type(entry.get("build")) is int and entry["build"] > 0


def valid_sha256(entry):
    return isinstance(entry.get("sha256"), str) and re.fullmatch(r"[a-f0-9]{64}", entry["sha256"])


def plugin_compatibility(root: Path):
    data = json.loads((root / "paper/compatibility.json").read_text(encoding="utf-8"))
    paper = data["versions"]
    require(data["java"] == 25 and paper, "Paper compatibility requires Java 25 and version pins")
    names = [entry["minecraft"] for entry in paper]
    require(names == sorted(set(names), key=version_key), "Paper versions must be unique and ordered")
    require((names[0], names[-1]) == (data["minimum"], data["maximum"]),
            "Compatibility bounds differ from Paper version pins")
    descriptor = (root / "paper/src/main/resources/plugin.yml").read_text(encoding="utf-8")
    declared = re.search(r"(?m)^api-version:\s*['\"]?([^'\"\s]+)", descriptor)
    require(declared and declared.group(1) == data["minimum"], "Plugin api-version differs from the tested minimum")
    for entry in paper:
        require(valid_build(entry), "Invalid Paper build")
        require(entry["channel"] in {"STABLE", "ALPHA", "BETA"}, "Unapproved Paper channel")
        require(valid_sha256(entry), "Invalid Paper SHA-256")

    fixtures = json.loads((root / ".github/velocity-sync-fixtures.json").read_text(encoding="utf-8"))
    games = fixtures["games"]
    require(games and games == sorted(set(games), key=version_key),
            "Minecraft release versions must be nonempty, unique and ordered")
    require((games[0], games[-1]) == (data["minimum"], data["maximum"]),
            "Minecraft release range differs from compatibility bounds")
    all_games = set(games)
    unavailable = fixtures["unavailable"]
    require(isinstance(unavailable, dict) and set(unavailable) <= set(BACKENDS), "Invalid unavailable backends")
    defaults = fixtures["defaults"]
    require(all(defaults.get(loader) == MOD_SYNC_MINECRAFT for loader in ("fabric", "neoforge")),
            "Fabric and NeoForge sync fixtures must match the packaged release baseline")

    routes, scoped_publications = [], {}
    tested_games = set()
    paper_by_game = {entry["minecraft"]: entry for entry in paper}
    for backend, label in BACKENDS.items():
        pins = fixtures[backend]
        missing = unavailable.get(backend, {})
        require(isinstance(pins, dict) and pins, f"No pinned {backend} sync routes")
        require(isinstance(missing, dict) and all(isinstance(reason, str) and reason.strip() for reason in missing.values()),
                f"Invalid {backend} unavailable-version reasons")
        require(not (pins.keys() & missing.keys()), f"A version is both pinned and unavailable for {backend}")
        require((pins.keys() | missing.keys()) == all_games,
                f"Every Minecraft release must be pinned or explicitly unavailable for {backend}")
        require(defaults.get(backend) in pins, f"Default {backend} sync version is not pinned")
        if backend == "paper":
            require(pins.keys() == paper_by_game.keys(), "Paper compatibility and sync pins cover different games")
        for game, pin in pins.items():
            require(valid_build(pin) and valid_sha256(pin), f"Invalid build or SHA-256 for {backend} {game}")
            if backend == "paper":
                require(all(pin[key] == paper_by_game[game][key] for key in ("build", "sha256")),
                        f"Paper compatibility and sync pin differ for {game}")
        supported = [game for game in games if game in pins]
        tested_games.update(supported)
        for game in supported:
            route = {"backend": backend, "minecraft": game}
            if backend == "paper":
                route.update({key: paper_by_game[game][key] for key in ("build", "channel", "sha256")})
            routes.append(route)
        scoped_publications[backend] = {"label": label, "game-versions": supported}

    protocols = fixtures["minecraft-protocols"]
    require(isinstance(protocols, dict) and protocols.keys() <= all_games and
            all(type(protocol) is int and protocol > 0 for protocol in protocols.values()),
            "Invalid native Velocity Minecraft protocol pins")
    require(tested_games <= protocols.keys(), "A pinned backend lacks its native Velocity Minecraft protocol")
    velocity_games = [game for game in games if game in tested_games]
    require(velocity_games, "Velocity has no tested native Minecraft routes")
    scoped_publications["velocity"] = {"label": "Velocity", "game-versions": velocity_games}

    return {
        "paper": {"include": paper}, "sync": {"include": routes},
        # Per-loader coverage remains authoritative for legacy scoped listings.
        # The single Universal listing uses aggregate tags, not a loader/game cross product.
        "scoped-publications": scoped_publications,
        "universal-publication": {"loaders": [*BACKENDS, "velocity"], "game-versions": games},
        "mod-sync-minecraft": MOD_SYNC_MINECRAFT,
        "game-range": f"{games[0]}–{games[-1]}",
    }


def mod_compatibility(root: Path):
    """Derive the exact smoke jobs and the two Modrinth entries from the same list."""
    fixtures = json.loads((root / ".github/mod-compatibility.json").read_text(encoding="utf-8"))
    versions = fixtures.get("cross-version")
    require(isinstance(versions, dict) and versions.keys() == MOD_LOADERS.keys(),
            "Cross-version mod coverage must name exactly Fabric and NeoForge")
    smoke, publication = [], []
    for loader, label in MOD_LOADERS.items():
        games = versions[loader]
        require(isinstance(games, list) and games and all(
            isinstance(game, str) and re.fullmatch(r"[1-9][0-9]*\.(?:0|[1-9][0-9]*)(?:\.[1-9][0-9]*)?", game)
            for game in games), f"Invalid cross-version {label} game versions")
        require(games == sorted(set(games), key=version_key),
                f"Cross-version {label} games must be unique and ordered")
        require(MOD_SYNC_MINECRAFT in games and "26.2" in games,
                f"Cross-version {label} must retain the baseline and Moonrise test routes")
        smoke.extend({"loader": loader, "minecraft": game, "gradle-runtime": game in MOD_GRADLE_GAMES}
                     for game in games)
        publication.append({
            "loader": loader,
            "label": label,
            # Some supported Minecraft versions require a NeoForge beta build.
            "version-type": "release" if loader == "fabric" else "beta",
            "dependencies": "fabric-api(required)" if loader == "fabric" else "",
            "game-versions": "\n".join(games),
        })
    return {"games": versions, "smoke": {"include": smoke}, "publication": {"include": publication}}


def packaged_assets(root: Path, version: str):
    """Identify and hash exactly the three releasable JARs; ignore stale, dev or per-version outputs."""
    require(re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-beta\.[0-9]+)?", version), "Invalid package version")
    base = f"EClean-Modern-{version}"
    universal = f"{base}-universal.jar"
    mod_paths = {loader: f"{loader}/build/{MOD_SYNC_MINECRAFT}/libs/{base}-{loader}.jar" for loader in MOD_LOADERS}
    files = [f"universal/build/libs/{universal}", *mod_paths.values()]
    missing = [path for path in files if (root / path).is_symlink() or not (root / path).is_file()
               or not (root / path).stat().st_size]
    require(not missing, "Missing or empty release packages:\n" + "\n".join(missing))

    def digest(path, algorithm):
        with (root / path).open("rb") as source:
            return hashlib.file_digest(source, algorithm).hexdigest()

    return {
        "files": files,
        "universal-file": universal,
        "universal-sha512": digest(files[0], "sha512"),
        "mods": {loader: {"path": path, "filename": Path(path).name, "sha256": digest(path, "sha256")}
                 for loader, path in mod_paths.items()},
    }
