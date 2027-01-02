"""Exercise a packaged Fabric or NeoForge mod through its real production server."""

from __future__ import annotations

import argparse
import hashlib
from http.client import IncompleteRead
import json
import os
from pathlib import Path
import queue
import re
import signal
import shutil
import subprocess
import sys
import tempfile
import threading
import time
import tomllib
import urllib.request
from urllib.error import HTTPError, URLError
import xml.etree.ElementTree as ET
import zipfile


LABELS = {"fabric": "Fabric", "neoforge": "NeoForge"}
BASELINE_GAMES = ("26.1.2", "26.2", "26.3", "26.4")
GAME_KEYS = {"26.1.2": "mc2612", "26.2": "mc262", "26.3": "mc263", "26.4": "mc264"}
MAX_PINNED_BYTES = 256 * 1024 * 1024
FATAL = re.compile(r"Exception executing command|An unexpected error occurred (?:while )?trying to execute that command|Mixin apply (?:failed|for mod .* failed)|Scheduled EClean task failed|NoSuch(?:Method|Field)Error|AbstractMethodError|NoClassDefFoundError|IncompatibleClassChangeError|VerifyError")


def digest(path: Path, algorithm: str = "sha256") -> str:
    with path.open("rb") as source:
        return hashlib.file_digest(source, algorithm).hexdigest()


def add_artifact_arguments(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("--artifact", type=Path, help="Exact staged cross-version EClean mod JAR in this checkout")
    parser.add_argument("--artifact-sha256", help="Independently supplied SHA-256 of the staged JAR; required with --artifact")


def staged_artifact(root: Path, loader: str, project_version: str, path: Path | None, expected_sha256: str | None) -> Path | None:
    """Handle an explicit candidate without ever falling back to a per-game build."""
    if path is None and expected_sha256 is None:
        return None
    if loader not in LABELS:
        raise RuntimeError("A staged mod artifact requires Fabric or NeoForge")
    if path is None or not re.fullmatch(r"[a-f0-9]{64}", expected_sha256 or ""):
        raise RuntimeError("Supply both --artifact and its lowercase --artifact-sha256")
    original_root = root.absolute()
    root = original_root.resolve()
    if path.is_absolute() and path.is_relative_to(original_root):
        path = path.relative_to(original_root)
    path = root / path
    if ".." in path.parts or not path.is_relative_to(root) or path.resolve() != path:
        raise RuntimeError("The staged artifact must be an unlinked file in this checkout")
    if path.name != f"EClean-Modern-{project_version}-{loader}.jar":
        raise RuntimeError("The staged artifact filename must identify the exact EClean version and loader")
    if not path.is_file() or not path.stat().st_size:
        raise RuntimeError(f"The staged artifact is missing or empty: {path}")
    if digest(path) != expected_sha256:
        raise RuntimeError("The staged artifact does not match its expected SHA-256")
    return path


def staged_artifact_option(loader: str, artifact: Path) -> str:
    return f"-P{loader}SmokeArtifact={artifact.as_posix()}"


def mojang_server_bundle(gradle_home: Path, minecraft: str) -> Path:
    """Reuse the exact Mojang server input already verified/downloaded for Gradle."""
    cache = gradle_home / "caches" / "fabric-loom" / minecraft
    bundle, manifest = cache / "minecraft-server.jar", cache / "mojang_minecraft_info.json"
    if not bundle.is_file() or not manifest.is_file():
        raise RuntimeError("The build's Mojang server bundle and version manifest are missing")
    wanted = json.loads(manifest.read_text(encoding="utf-8"))["downloads"]["server"]["sha1"]
    if digest(bundle, "sha1") != wanted:
        raise RuntimeError("Mojang server bundle checksum mismatch")
    return bundle


def stage_server_bundle(run_dir: Path, loader: str, minecraft: str, bundle: Path) -> None:
    if loader == "fabric":
        seed = run_dir / ".fabric" / "server" / f"{minecraft}-server.jar"
    else:
        seed = run_dir / "libraries" / "net" / "minecraft" / "server" / minecraft / f"server-{minecraft}.jar"
    seed.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(bundle, seed)


def runtime_manifest(root: Path) -> dict:
    return json.loads((root / ".github/mod-compatibility.json").read_text(encoding="utf-8")).get("runtime", {})


def smoke_games(root: Path, loader: str) -> tuple[str, ...]:
    games = set(BASELINE_GAMES) | {game for game, pin in runtime_manifest(root).items() if loader in pin}
    return tuple(sorted(games, key=lambda game: tuple(map(int, game.split(".")))))


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def fetch_pinned(target: Path, url: str, algorithm: str, wanted: str, offline: bool) -> Path:
    if target.resolve() != target:
        raise RuntimeError("A runtime cache artifact is linked outside its expected path")
    if target.is_file():
        if digest(target, algorithm) != wanted:
            raise RuntimeError(f"Cached runtime file differs from its {algorithm} pin: {target.name}")
        return target
    if offline:
        raise RuntimeError(f"Offline runtime requires a pinned cached artifact: {target.name}")
    target.parent.mkdir(parents=True, exist_ok=True)
    request = urllib.request.Request(url, headers={"User-Agent": "EClean-compatibility-smoke"})
    opener = urllib.request.build_opener(NoRedirect())
    for attempt in range(3):
        tmp = None
        try:
            with opener.open(request, timeout=60) as source, tempfile.NamedTemporaryFile(dir=target.parent, delete=False) as dest:
                tmp = Path(dest.name)
                received = 0
                while block := source.read(1024 * 1024):
                    received += len(block)
                    if received > MAX_PINNED_BYTES:
                        raise RuntimeError(f"Pinned runtime download exceeded its byte limit: {target.name}")
                    dest.write(block)
            if digest(tmp, algorithm) != wanted:
                raise RuntimeError(f"Downloaded runtime file differs from its {algorithm} pin: {target.name}")
            tmp.replace(target)
            return target
        except HTTPError as error:
            with error:
                if attempt == 2 or error.code not in (408, 429, 500, 502, 503, 504):
                    raise
        except (URLError, TimeoutError, ConnectionError, IncompleteRead):
            if attempt == 2:
                raise
        finally:
            if tmp is not None:
                tmp.unlink(missing_ok=True)
        time.sleep(2 ** attempt)
    raise AssertionError("Unreachable download retry state")


def runtime_inputs(root: Path, gradle_home: Path, loader: str, minecraft: str, offline: bool) -> dict:
    """Distinguish a locked Gradle build from a runtime-only patch of that build."""
    if minecraft in BASELINE_GAMES:
        return {"bundle": mojang_server_bundle(gradle_home, minecraft), "compile": minecraft}
    game = runtime_manifest(root).get(minecraft, {})
    pin = game.get(loader)
    if (not re.fullmatch(r"26\.[1-4](?:\.\d+)?", minecraft) or not pin or game.get("compile") not in BASELINE_GAMES
            or game["compile"].split(".")[:2] != minecraft.split(".")[:2]):
        raise RuntimeError(f"No supported {loader} runtime-only fixture for Minecraft {minecraft}")
    server = game.get("server", {})
    server_sha1 = server.get("sha1", "")
    server_url = f"https://piston-data.mojang.com/v1/objects/{server_sha1}/server.jar"
    if not re.fullmatch(r"[a-f0-9]{40}", server_sha1) or server.get("url") != server_url:
        raise RuntimeError("Invalid Mojang server identity or checksum in runtime fixture")
    version, sha256 = pin.get("version", ""), pin.get("sha256", "")
    if not re.fullmatch(r"[0-9][a-zA-Z0-9.+-]{0,79}", version) or not re.fullmatch(r"[a-f0-9]{64}", sha256):
        raise RuntimeError("Invalid loader artifact version or checksum in runtime fixture")
    cache = root.resolve() / ".local/mod-runtime" / minecraft
    if loader == "fabric":
        name = f"fabric-api-{version}.jar"
        url = f"https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{version}/{name}"
    elif loader == "neoforge":
        name = f"neoforge-{version}-installer.jar"
        url = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{version}/{name}"
    else:
        raise RuntimeError("Only Fabric and NeoForge have mod runtime fixtures")
    bundle = fetch_pinned(cache / "minecraft-server.jar", server_url, "sha1", server_sha1, offline)
    dependency = fetch_pinned(cache / name, url, "sha256", sha256, offline)
    return {"bundle": bundle, "compile": game["compile"], "dependency": dependency,
            "version": version, "sha256": sha256}


def production_command(root: Path, loader: str, minecraft: str, run_dir: Path, *, launcher: Path | None,
                       custom_home: Path | None, offline: bool, staged: Path | None, runtime: dict | None = None) -> list[str]:
    gradle = launcher.resolve() if launcher else root / ("gradlew.bat" if os.name == "nt" else "gradlew")
    command = [str(gradle), f":{loader}:prodServer"]
    if loader == "fabric":
        # Loom may otherwise mark prodServer up to date when relaunching a fixture.
        command.append("--rerun")
    compile_version = runtime["compile"] if runtime else minecraft
    command.extend((f"-PminecraftVersion={compile_version}", f"-P{loader}RunDirectory={run_dir.as_posix()}",
                    "--console=plain", "--no-daemon"))
    if loader == "fabric":
        command.append("--info")  # Capture the actual -Dfabric.addMods paths passed by Loom.
    if custom_home:
        command.extend(("-g", str(custom_home.resolve())))
    if offline:
        command.append("--offline")
    if staged is not None:
        command.append(staged_artifact_option(loader, staged))
    if runtime and "dependency" in runtime:
        if staged is None:
            raise RuntimeError("A runtime-only Minecraft fixture requires the staged cross-version JAR")
        command.append(f"-PmodSmokeMinecraft={minecraft}")
        if loader == "fabric":
            command.append(f"-PfabricSmokeApi={runtime['dependency'].as_posix()}")
        else:
            command.extend((f"-PneoforgeSmokeInstaller={runtime['dependency'].as_posix()}",
                            f"-PneoforgeSmokeVersion={runtime['version']}"))
    return command


def moonrise_mod(root: Path, loader: str, minecraft: str) -> tuple[Path, dict]:
    manifest = json.loads((root / ".github/mod-compatibility.json").read_text(encoding="utf-8"))
    pin = manifest["moonrise"][minecraft][loader]
    if Path(pin["filename"]).name != pin["filename"] or not re.fullmatch(r"[a-f0-9]{64}", pin["sha256"]):
        raise RuntimeError("Invalid Moonrise compatibility pin")
    path = root / ".local/compatibility-mods" / pin["filename"]
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.is_file():
        request = urllib.request.Request(pin["url"], headers={"User-Agent": "EClean-compatibility-smoke"})
        with urllib.request.urlopen(request, timeout=90) as response:
            payload = response.read()
        if hashlib.sha256(payload).hexdigest() != pin["sha256"]:
            raise RuntimeError("Downloaded Moonrise differs from its compatibility pin")
        path.write_bytes(payload)
    if digest(path) != pin["sha256"]:
        raise RuntimeError("Moonrise compatibility artifact checksum mismatch")
    return path, pin


def gradle_checksums(root: Path) -> dict[tuple[str, str, str, str], set[str]]:
    metadata = ET.parse(root / "gradle/verification-metadata.xml").getroot()
    namespace = {"v": "https://schema.gradle.org/dependency-verification"}
    checksums = {}
    for component in metadata.findall("v:components/v:component", namespace):
        coordinates = tuple(component.attrib[name] for name in ("group", "name", "version"))
        for artifact in component.findall("v:artifact", namespace):
            checksums[(*coordinates, artifact.attrib["name"])] = {
                checksum.attrib["value"] for checksum in artifact.findall("v:sha256", namespace)
            }
    return checksums


def require_pinned(path: Path, coordinate: tuple[str, str, str, str], checksums: dict) -> str:
    actual = digest(path)
    if actual not in checksums.get(coordinate, set()):
        raise RuntimeError(f"Production artifact lacks a matching pinned SHA-256: {path}")
    return actual


def library_coordinate(path: Path) -> tuple[str, str, str, str]:
    if len(path.parts) < 4:
        raise RuntimeError(f"Invalid Maven library path: {path}")
    return (".".join(path.parts[:-3]), *path.parts[-3:])


def maven_path(coordinate: str) -> str:
    parts = coordinate.split(":")
    if len(parts) not in (3, 4):
        raise RuntimeError(f"Unsupported installer coordinate: {coordinate}")
    group, name, version = parts[:3]
    classifier = "-" + parts[3] if len(parts) == 4 else ""
    return f"{group.replace('.', '/')}/{name}/{version}/{name}-{version}{classifier}.jar"


def manifest_path(value: str) -> str:
    path = Path(value)
    if any(character in value for character in ("\\", ":")) or value.startswith("/") or path.is_absolute() or ".." in path.parts or not value.endswith(".jar"):
        raise RuntimeError(f"Invalid installer library path: {value}")
    return path.as_posix()


def fabric_mod_paths(transcript: list[str], separator: str = os.pathsep) -> list[Path]:
    commands = [line for line in transcript if "Command:" in line and "-Dfabric.addMods=" in line]
    if len(commands) != 1:
        raise RuntimeError("Expected one actual Fabric production launch command")
    match = re.search(r"-Dfabric\.addMods=(.*?) -cp ", commands[0])
    if not match or not match.group(1):
        raise RuntimeError("Fabric production command did not expose its packaged mod paths")
    paths = [Path(value.strip('"')).resolve() for value in match.group(1).strip('"').split(separator)]
    if len(paths) != len(set(paths)):
        raise RuntimeError("Fabric production command contains duplicate mod paths")
    return paths


def installer_manifest(archive: zipfile.ZipFile, minecraft: str, neoforge: str) -> tuple[dict, dict[str, tuple[str, str]]]:
    profile = json.loads(archive.read("install_profile.json"))
    version = json.loads(archive.read("version.json"))
    if profile["minecraft"] != minecraft or version["id"] != f"neoforge-{neoforge}":
        raise RuntimeError("NeoForge installer does not match the requested game and loader")
    downloads = {}
    for library in profile["libraries"] + version["libraries"]:
        artifact = library.get("downloads", {}).get("artifact", {})
        if not artifact.get("url"):
            continue
        path = manifest_path(artifact["path"])
        sha1 = artifact["sha1"]
        if not re.fullmatch(r"[0-9a-f]{40}", sha1):
            raise RuntimeError(f"Invalid installer SHA-1: {path}")
        pin = (sha1, artifact["url"])
        if path in downloads and downloads[path] != pin:
            raise RuntimeError(f"Installer has conflicting library pins: {path}")
        downloads[path] = pin
    return profile, downloads


def installer_libraries(installer: Path, minecraft: str, neoforge: str) -> tuple[dict, set[str], dict[str, bytes]]:
    with zipfile.ZipFile(installer) as archive:
        profile, downloads = installer_manifest(archive, minecraft, neoforge)
        # PROCESS_MINECRAFT_JAR generates this exact output from verified inputs.
        # Downloaded libraries must retain their official pins; generated output is recorded separately.
        patched = profile["data"]["PATCHED"]["server"]
        if not (patched.startswith("[") and patched.endswith("]")):
            raise RuntimeError("NeoForge installer has an unexpected patched-server output")
        generated = {manifest_path(maven_path(patched[1:-1]))}
        launch_files = {name: archive.read(f"data/{name}") for name in ("win_args.txt", "unix_args.txt")}
    return {path: ("sha1", sha1) for path, (sha1, _) in downloads.items()}, generated, launch_files


NEOFORGE_LIBRARY_ORIGINS = ("https://maven.neoforged.net/releases/", "https://libraries.minecraft.net/")


def copy_pinned_library(source: Path, target: Path, sha1: str) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=target.parent, delete=False) as dest:
        temporary = Path(dest.name)
    try:
        shutil.copyfile(source, temporary)
        if digest(temporary, "sha1") != sha1:
            raise RuntimeError(f"NeoForge library changed while copying: {target.name}")
        temporary.replace(target)
    finally:
        temporary.unlink(missing_ok=True)


def preseed_neoforge_runtime(root: Path, run_dir: Path, gradle_home: Path, minecraft: str,
                            runtime: dict, offline: bool) -> int:
    """Prefill only external libraries so NeoForge's pinned installer runs its own processors."""
    if "dependency" not in runtime:
        return 0
    installer = runtime["dependency"]
    if not re.fullmatch(r"[a-f0-9]{64}", runtime["sha256"]) or digest(installer) != runtime["sha256"]:
        raise RuntimeError("The NeoForge installer differs from its runtime SHA-256 pin")
    with zipfile.ZipFile(installer) as archive:
        _, manifest = installer_manifest(archive, minecraft, runtime["version"])
        downloads = {path: pin for path, pin in manifest.items() if f"maven/{path}" not in archive.NameToInfo}
    for path, (_, url) in downloads.items():
        if (not re.fullmatch(r"(?:[A-Za-z0-9_.+-]+/){3,}[A-Za-z0-9_.+-]+\.jar", path)
                or url not in {origin + path for origin in NEOFORGE_LIBRARY_ORIGINS}):
            raise RuntimeError(f"NeoForge installer lists a library outside the pinned Maven origins: {path}")

    local = root.resolve() / ".local"
    run_libraries = run_dir.resolve() / "libraries"
    shared_cache = local / "mod-runtime" / "neoforge-libraries"
    previous = sorted(local.glob("neoforge*-smoke/*/libraries"))
    module_caches = [gradle_home.resolve() / "caches/modules-2/files-2.1"]
    if readonly := os.environ.get("GRADLE_RO_DEP_CACHE"):
        module_caches.append(Path(readonly).resolve() / "modules-2/files-2.1")

    for path, (sha1, url) in downloads.items():
        target, cached = run_libraries / path, shared_cache / path
        if target.resolve() != target or cached.resolve() != cached:
            raise RuntimeError(f"NeoForge runtime library destination is linked: {path}")
        if target.is_file() and digest(target, "sha1") == sha1:
            continue
        group, name, version, filename = library_coordinate(Path(path))
        candidates = [cached, *(directory / path for directory in previous)]
        for module_cache in module_caches:
            module_dir = module_cache / group / name / version
            candidates.extend(sorted(module_dir.glob(f"*/{filename}")))
        source = next((candidate for candidate in candidates if candidate.is_file() and candidate.resolve() == candidate
                       and digest(candidate, "sha1") == sha1), None)
        if source is None:
            source = fetch_pinned(cached, url, "sha1", sha1, offline)
        copy_pinned_library(source, target, sha1)
    return len(downloads)


def verify_production(root: Path, run_dir: Path, gradle_home: Path, loader: str,
                      minecraft: str, artifact: Path, bundle: Path, versions: dict,
                      *, loaded_mods: list[Path] | None = None, expected_artifact_sha256: str | None = None,
                      compatibility_mods: dict[str, str] | None = None, runtime: dict | None = None) -> dict:
    checksums = gradle_checksums(root)
    actual_artifact_sha256 = digest(artifact)
    if expected_artifact_sha256 is not None and actual_artifact_sha256 != expected_artifact_sha256:
        raise RuntimeError("The packaged EClean artifact changed after smoke preflight")
    if loader == "fabric":
        if loaded_mods is None:
            raise RuntimeError("Fabric requires actual injected mod paths from its production command")
        if any((run_dir / "mods").glob("*.jar")):
            raise RuntimeError("Unexpected mod JARs in the isolated Fabric production fixture")
        mod_paths = {path.name: path.resolve() for path in loaded_mods}
        if len(mod_paths) != len(loaded_mods) or mod_paths.get(artifact.name) != artifact.resolve():
            raise RuntimeError("Fabric did not inject the exact final packaged EClean path")
    else:
        mod_paths = {path.name: path for path in (run_dir / "mods").glob("*.jar")}
    if artifact.name not in mod_paths or digest(mod_paths[artifact.name]) != actual_artifact_sha256:
        raise RuntimeError("Production mods directory does not contain the exact packaged EClean artifact")
    override = runtime if runtime and "dependency" in runtime else None
    game_key = GAME_KEYS[override["compile"] if override else minecraft]
    dependencies = []
    if loader == "fabric":
        dependencies.append(("net.fabricmc.fabric-api", "fabric-api",
                             override["version"] if override else versions[f"fabric-api-{game_key}"]))
    verified_mods = {artifact.name: actual_artifact_sha256}
    for group, name, version in dependencies:
        filename = f"{name}-{version}.jar"
        if filename not in mod_paths:
            raise RuntimeError(f"Production mod dependency is missing: {filename}")
        if override:
            actual = digest(mod_paths[filename])
            if mod_paths[filename].resolve() != override["dependency"].resolve() or actual != override["sha256"]:
                raise RuntimeError("The launched Fabric API differs from the pinned runtime fixture")
            verified_mods[filename] = actual
        else:
            verified_mods[filename] = require_pinned(mod_paths[filename], (group, name, version, filename), checksums)
    for filename, wanted in (compatibility_mods or {}).items():
        if filename in verified_mods or filename not in mod_paths or digest(mod_paths[filename]) != wanted:
            raise RuntimeError("Production compatibility mod differs from its pinned artifact")
        verified_mods[filename] = wanted
    if set(mod_paths) != set(verified_mods):
        raise RuntimeError("Unexpected mod JARs in the isolated production fixture")
    libraries = run_dir / "libraries"
    expected: dict[str, tuple[str, str]] = {}
    generated: set[str] = set()
    required: set[str] = set()
    installer_sha256 = None
    if loader == "neoforge":
        neoforge = override["version"] if override else versions[f"neoforge-{game_key}"]
        filename = f"neoforge-{neoforge}-installer.jar"
        if override:
            installer = override["dependency"]
            installer_sha256 = digest(installer)
            if installer.name != filename or installer_sha256 != override["sha256"]:
                raise RuntimeError("The NeoForge production installer differs from the pinned runtime fixture")
        else:
            cache = gradle_home / "caches/modules-2/files-2.1/net.neoforged/neoforge" / neoforge
            candidates = list(cache.glob(f"*/{filename}"))
            readonly_cache = os.environ.get("GRADLE_RO_DEP_CACHE")
            if not candidates and readonly_cache:
                cache = Path(readonly_cache) / "modules-2/files-2.1/net.neoforged/neoforge" / neoforge
                candidates = list(cache.glob(f"*/{filename}"))
            if not candidates:
                raise RuntimeError("Verified NeoForge production installer is missing from the Gradle cache")
            installer = candidates[0]
            installer_sha256 = require_pinned(installer, ("net.neoforged", "neoforge", neoforge, filename), checksums)
        expected, generated, launch_files = installer_libraries(installer, minecraft, neoforge)
        for name, content in launch_files.items():
            installed = libraries / f"net/neoforged/neoforge/{neoforge}/{name}"
            if installed.read_bytes() != content:
                raise RuntimeError(f"Production launcher differs from the pinned installer: {name}")
            required.update(manifest_path(path) for path in re.findall(r"libraries/([^\s:;]+\.jar)", content.decode("utf-8")))
        with zipfile.ZipFile(bundle) as archive:
            for line in archive.read("META-INF/libraries.list").decode("utf-8").splitlines():
                sha256, _, path = line.split("\t")
                path = manifest_path(path)
                # NeoForge may replace a vanilla library; its installer pin takes precedence.
                expected.setdefault(path, ("sha256", sha256))
        original = libraries / f"net/minecraft/server/{minecraft}/server-{minecraft}.jar"
        if digest(original) != digest(bundle):
            raise RuntimeError("NeoForge installed a different Mojang server bundle")
        expected[original.relative_to(libraries).as_posix()] = ("sha256", digest(bundle))
    checked = 0
    generated_hashes = {}
    found: set[str] = set()
    for library in libraries.rglob("*.jar"):
        relative = library.relative_to(libraries)
        path = relative.as_posix()
        found.add(path)
        if path in generated:
            with zipfile.ZipFile(library) as archive:
                if "net/minecraft/server/MinecraftServer.class" not in archive.namelist() or archive.testzip():
                    raise RuntimeError(f"Invalid generated Minecraft server JAR: {library}")
            generated_hashes[path] = digest(library)
        elif path in expected:
            algorithm, wanted = expected[path]
            if digest(library, algorithm) != wanted:
                raise RuntimeError(f"Production library differs from the installer/Mojang pin: {library}")
        else:
            require_pinned(library, library_coordinate(relative), checksums)
        checked += 1
    if checked == 0 or not generated.issubset(found):
        raise RuntimeError("Production runtime libraries or generated server are missing")
    if not required.issubset(found):
        raise RuntimeError("Production launcher references missing runtime libraries")
    return {"mods_sha256": verified_mods, "mod_paths": {name: str(path) for name, path in mod_paths.items()}, "libraries_checked": checked,
            "installer_sha256": installer_sha256, "generated_server_sha256": generated_hashes}


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    sys.stderr.reconfigure(encoding="utf-8", errors="replace")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("loader", choices=tuple(LABELS))
    parser.add_argument("minecraft")
    parser.add_argument("--gradle", type=Path)
    parser.add_argument("--gradle-user-home", type=Path)
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--moonrise", action="store_true", help="Add the pinned Moonrise 26.2 compatibility fixture")
    add_artifact_arguments(parser)
    args = parser.parse_args()
    if args.moonrise and args.minecraft != "26.2":
        parser.error("The pinned Moonrise compatibility fixture targets Minecraft 26.2")
    root = Path(__file__).resolve().parents[2]
    allowed = smoke_games(root, args.loader)
    if args.minecraft not in allowed:
        parser.error(f"No {args.loader} fixture for Minecraft {args.minecraft}; use one of {', '.join(allowed)}")
    suffix = "-moonrise" if args.moonrise else ""
    run_dir = root / ".local" / f"{args.loader}{suffix}-smoke" / args.minecraft
    run_dir.mkdir(parents=True, exist_ok=True)
    (run_dir / "smoke-console.log").write_text("", encoding="utf-8")
    report = {"loader": args.loader, "minecraft": args.minecraft, "passed": False,
              "checks": [], "error": None}
    try:
        exercise(args, root, run_dir, report)
        report["passed"] = True
    except BaseException as failure:
        report["error"] = f"{type(failure).__name__}: {failure}"
        raise
    finally:
        (run_dir / "smoke-report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")


def exercise(args: argparse.Namespace, root: Path, run_dir: Path, report: dict) -> None:
    label = LABELS[args.loader]
    project_version = re.search(r'(?m)^\s*version = "([^"]+)"',
                                (root / "build.gradle.kts").read_text(encoding="utf-8")).group(1)
    requested = staged_artifact(root, args.loader, project_version, args.artifact, args.artifact_sha256)
    if args.minecraft not in BASELINE_GAMES and requested is None:
        raise RuntimeError("A runtime-only Minecraft fixture requires the staged cross-version JAR")
    artifact = requested or root / args.loader / "build" / args.minecraft / "libs" / f"EClean-Modern-{project_version}-{args.loader}-mc{args.minecraft}.jar"
    if not artifact.is_file():
        raise RuntimeError(f"Build the final packaged artifact before running the smoke test: {artifact}")
    report["artifact"] = artifact.relative_to(root).as_posix()
    report["artifact_sha256"] = args.artifact_sha256 if requested is not None else digest(artifact)
    versions = tomllib.loads((root / "gradle/libs.versions.toml").read_text(encoding="utf-8"))["versions"]
    compatibility_mods = {}
    if args.moonrise:
        moonrise, pin = moonrise_mod(root, args.loader, args.minecraft)
        compatibility_mods[moonrise.name] = pin["sha256"]
        report["compatibility"] = {"mod": "moonrise", **pin}
    # Keep downloaded libraries between runs, but each assertion needs a fresh disposable world.
    for name in ("smoke-world", "mods"):
        disposable = (run_dir / name).resolve()
        if disposable.parent != run_dir.resolve():
            raise RuntimeError("Disposable smoke directory resolved outside the fixture directory")
        if disposable.exists():
            shutil.rmtree(disposable)
    (run_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    # Native transports are irrelevant to these loopback console-only checks. NIO
    # also avoids Log4j probing unavailable Linux/BSD Netty classes on Windows.
    (run_dir / "server.properties").write_text(
        "online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\n"
        "use-native-transport=false\n"
        "level-name=smoke-world\nlevel-type=minecraft:flat\n"
        'generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"lakes":false,"features":false}\n'
        "generate-structures=false\nspawn-monsters=true\ndifficulty=normal\n"
        "view-distance=2\nsimulation-distance=2\nmax-players=1\n"
        "pause-when-empty-seconds=1\n"
        "sync-chunk-writes=false\n",
        encoding="utf-8",
    )
    config_dir = run_dir / "config" / "eclean"
    normal_dir = config_dir / "config" / "normal"
    normal_dir.mkdir(parents=True, exist_ok=True)
    (config_dir / "config.yml").write_text("profile: normal\n", encoding="utf-8")
    normal = (root / "common/src/main/resources/config/normal/config.yml").read_text(encoding="utf-8")
    normal = normal.replace("language: zh_cn", "language: en_us")
    normal = normal.replace("update:\n    enabled: true", "update:\n    enabled: false")
    normal = normal.replace("protectLore: false", "protectLore: true")
    normal = normal.replace("trashcan:\n  enabled: true", "trashcan:\n  enabled: true\n  despawnRecovery:\n    enabled: true\n    matchers: [DIAMOND]")
    normal = re.sub(r"(living:.*?  matchers:) \[\]", r'\1 ["ZOMBIE", "WOLF"]', normal, count=1, flags=re.DOTALL)
    normal = normal.replace("  entityLimits: {}", '  entityLimits:\n    "ZOMBIE": 1')
    (normal_dir / "config.yml").write_text(normal, encoding="utf-8")
    gradle_home = args.gradle_user_home or Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
    runtime = runtime_inputs(root, gradle_home, args.loader, args.minecraft, args.offline)
    server_bundle = runtime["bundle"]
    stage_server_bundle(run_dir, args.loader, args.minecraft, server_bundle)
    if args.loader == "neoforge" and "dependency" in runtime:
        count = preseed_neoforge_runtime(root, run_dir, gradle_home, args.minecraft, runtime, args.offline)
        print(f"Verified {count} pinned NeoForge installer libraries for Minecraft {args.minecraft}", flush=True)

    command = production_command(root, args.loader, args.minecraft, run_dir, launcher=args.gradle,
                                 custom_home=args.gradle_user_home, offline=args.offline, staged=requested, runtime=runtime)
    if args.moonrise:
        command.append(f"-PcompatibilityMod={moonrise.resolve().as_posix()}")
    creation = {"creationflags": subprocess.CREATE_NEW_PROCESS_GROUP} if os.name == "nt" else {"start_new_session": True}
    process = subprocess.Popen(command, cwd=root, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                               stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace", **creation)
    lines: queue.Queue[str | None] = queue.Queue()
    transcript: list[str] = []

    def reader() -> None:
        assert process.stdout
        try:
            for line in process.stdout:
                transcript.append(line)
                print(line, end="", flush=True)
                lines.put(line)
        finally:
            lines.put(None)

    reader_thread = threading.Thread(target=reader, daemon=True)
    reader_thread.start()

    def wait_for(pattern: str, timeout: int = 45) -> re.Match[str]:
        matcher = re.compile(pattern)
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            try:
                line = lines.get(timeout=min(1, max(0.01, deadline - time.monotonic())))
            except queue.Empty:
                continue
            if line is None:
                raise RuntimeError(f"Server exited before matching {pattern!r}")
            if FATAL.search(line):
                raise RuntimeError(line.strip())
            match = matcher.search(line)
            if match:
                return match
        raise TimeoutError(f"Server output did not match {pattern!r} within {timeout} seconds")

    def send(command_text: str) -> None:
        assert process.stdin
        process.stdin.write(command_text + "\n")
        process.stdin.flush()

    def wait_cleanup(count: int, *, preview: bool = False) -> None:
        if preview:
            wait_for(rf"Cleanup preview .*Would remove {count} entities")
        else:
            wait_for(rf"Cleanup results .*Removed {count} entities")
        wait_for(r"(?:Failures|Failed removals): 0; skipped 0 chunk scans; status: Complete")

    try:
        wait_for(rf"EClean Modern enabled\. loader={label}", 360 if args.loader == "neoforge" else 240)
        exact_server = re.compile(rf"Starting minecraft server version {re.escape(args.minecraft)}\s*$")
        if not any(exact_server.search(line) for line in transcript):
            raise RuntimeError("The production server did not start the requested Minecraft version")
        report["production"] = verify_production(root, run_dir, gradle_home, args.loader,
                                                  args.minecraft, artifact, server_bundle, versions,
                                                  loaded_mods=fabric_mod_paths(transcript) if args.loader == "fabric" else None,
                                                  expected_artifact_sha256=report["artifact_sha256"],
                                                  compatibility_mods=compatibility_mods, runtime=runtime)
        report["checks"].append("packaged_artifact_and_pinned_dependencies")
        if requested is not None:
            report["checks"].append("staged_artifact_and_exact_minecraft_version")
        # No clients connect. Automatic cleanup must keep the native game ticking after the
        # configured one-second empty-server pause threshold has elapsed.
        send("time query gametime")
        first_tick = int(wait_for(r"The (?:game )?time is (\d+)").group(1))
        time.sleep(2)
        send("time query gametime")
        second_tick = int(wait_for(r"The (?:game )?time is (\d+)").group(1))
        assert second_tick > first_tick, "Configured cleanup stopped ticking on the empty server"
        report["checks"].append("empty_server_keeps_ticking")
        send("gamerule minecraft:spawn_mobs false")
        wait_for(r"spawn_mobs.*false")
        send("eclean config validate")
        wait_for(r"Configuration normal and language files passed validation")
        send("eclean status all")
        wait_for(r"The server has .* entities in total")
        report["checks"].append("commands_and_config_validation")
        send("eclean clean trash")
        wait_for(r"Trash can cleared")
        send("forceload add 0 0")
        wait_for(r"Marked chunk|already marked|No chunks were marked")
        # A force-load ticket is asynchronous on a fresh world. Check the actual chunk without
        # loading it through EClean, then begin entity assertions only after vanilla exposes it.
        for _ in range(30):
            send("execute if loaded 0 80 0 run say ECLEAN_SMOKE_CHUNK_LOADED")
            try:
                wait_for(r"ECLEAN_SMOKE_CHUNK_LOADED", 2)
                break
            except TimeoutError:
                continue
        else:
            raise RuntimeError("Vanilla force-loaded fixture chunk never became available")
        send("kill @e[tag=eclean_smoke]")
        send("kill @e[tag=eclean_protected]")
        send("kill @e[tag=eclean_natural_expiry]")
        send("kill @e[tag=eclean_named]")
        send("kill @e[tag=eclean_ordinary]")
        send("kill @e[tag=eclean_tamed]")
        send('summon minecraft:item 0 80 0 {Item:{id:"minecraft:gold_ingot",count:1,components:{"minecraft:lore":[{text:"Protected"}]}},Tags:["eclean_protected"],NoGravity:1b}')
        wait_for(r"Summoned new")
        send('summon minecraft:item 0 80 0 {Item:{id:"minecraft:stone",count:3,components:{"minecraft:custom_name":{text:"EClean smoke"}}},Tags:["eclean_smoke"],NoGravity:1b}')
        wait_for(r"Summoned new")
        send("execute if entity @e[tag=eclean_smoke] run say ECLEAN_SMOKE_DROP_EXISTS")
        wait_for(r"ECLEAN_SMOKE_DROP_EXISTS")
        send("eclean entity minecraft:item minecraft:overworld 0 0")
        wait_for(r"Locations of .* in this chunk:")
        wait_for(r"(?:ITEM|Item|minecraft:item).* at X:")
        send("eclean top entity 5 minecraft:overworld")
        wait_for(r"Ranked by Count")
        send("eclean clean drop minecraft:overworld --preview")
        wait_cleanup(1, preview=True)
        send("execute if entity @e[tag=eclean_smoke] run say ECLEAN_SMOKE_PREVIEW_PRESERVED")
        wait_for(r"ECLEAN_SMOKE_PREVIEW_PRESERVED")
        send("eclean clean drop minecraft:overworld")
        wait_cleanup(1)
        send("execute unless entity @e[tag=eclean_smoke] run say ECLEAN_SMOKE_DROP_REMOVED")
        wait_for(r"ECLEAN_SMOKE_DROP_REMOVED")
        send("execute if entity @e[tag=eclean_protected] run say ECLEAN_SMOKE_LORE_PROTECTED")
        wait_for(r"ECLEAN_SMOKE_LORE_PROTECTED")
        send("eclean clean trash --preview")
        wait_for(r"The trash can contains 3 items")
        send("eclean reload")
        wait_for(r"Configuration and language files reloaded")
        send("eclean clean trash --preview")
        wait_for(r"The trash can contains 3 items")
        send('summon minecraft:item 0 80 0 {Item:{id:"minecraft:diamond",count:2},Tags:["eclean_natural_expiry"],Age:5999s,NoGravity:1b}')
        report["checks"].append("preview_cleanup_lore_protection_metadata_and_reload_storage")
        wait_for(r"Summoned new")
        send("tick sprint 40t")
        wait_for(r"Sprint completed")
        send("execute unless entity @e[tag=eclean_natural_expiry] run say ECLEAN_SMOKE_DEFAULT_EXPIRY_RECOVERED")
        wait_for(r"ECLEAN_SMOKE_DEFAULT_EXPIRY_RECOVERED")
        send("eclean clean trash --preview")
        wait_for(r"The trash can contains 5 items")
        clear_count = 5
        if args.loader == "neoforge":
            # Freeze before summoning so the three-tick fixture can be asserted before expiry.
            send("tick freeze")
            wait_for(r"(?i)frozen")
            send('summon minecraft:item 0 80 0 {Item:{id:"minecraft:diamond",count:2},Tags:["eclean_short_expiry"],Age:1s,Lifespan:3,NoGravity:1b}')
            wait_for(r"Summoned new")
            send("execute if entity @e[tag=eclean_short_expiry] run say ECLEAN_SMOKE_SHORT_LIFESPAN_EXISTS")
            wait_for(r"ECLEAN_SMOKE_SHORT_LIFESPAN_EXISTS")
            send("tick unfreeze")
            wait_for(r"(?i)running normally")
            send("tick sprint 40t")
            wait_for(r"Sprint completed")
            send("execute unless entity @e[tag=eclean_short_expiry] run say ECLEAN_SMOKE_SHORT_LIFESPAN_RECOVERED")
            wait_for(r"ECLEAN_SMOKE_SHORT_LIFESPAN_RECOVERED")
            send("eclean clean trash --preview")
            wait_for(r"The trash can contains 7 items")
            send('summon minecraft:item 0 80 0 {Item:{id:"minecraft:diamond",count:2},Tags:["eclean_long_expiry"],Age:5999s,Lifespan:7000,NoGravity:1b}')
            wait_for(r"Summoned new")
            send("tick sprint 40t")
            wait_for(r"Sprint completed")
            send("execute if entity @e[tag=eclean_long_expiry] run say ECLEAN_SMOKE_EXTENDED_LIFESPAN_PRESERVED")
            wait_for(r"ECLEAN_SMOKE_EXTENDED_LIFESPAN_PRESERVED")
            send("eclean clean trash --preview")
            wait_for(r"The trash can contains 7 items")
            send("tick sprint 1200t")
            wait_for(r"Sprint completed")
            send("execute unless entity @e[tag=eclean_long_expiry] run say ECLEAN_SMOKE_EXTENDED_LIFESPAN_RECOVERED")
            wait_for(r"ECLEAN_SMOKE_EXTENDED_LIFESPAN_RECOVERED")
            send("eclean clean trash --preview")
            wait_for(r"The trash can contains 9 items")
            report["checks"].append("custom_lifespan_and_delayed_expiry")
            clear_count = 9
        send("eclean clean trash")
        wait_for(rf"Trash can cleared\. Removed {clear_count} items")
        report["checks"].append("natural_expiry_recovery_and_stack_counts")
        send('summon minecraft:zombie 1 80 1 {Tags:["eclean_named"],NoAI:1b,Invulnerable:1b,CustomName:{text:"Protected zombie"}}')
        wait_for(r"Summoned new")
        send("eclean entity minecraft:zombie minecraft:overworld")
        wait_for(r"x: 0\.\.15, z: 0\.\.15")
        send('summon minecraft:zombie 1 80 1 {Tags:["eclean_ordinary"],NoAI:1b,Invulnerable:1b}')
        wait_for(r"Summoned new")
        send('summon minecraft:wolf 1 80 1 {Tags:["eclean_tamed"],Owner:[I;0,0,0,1],NoAI:1b,Invulnerable:1b}')
        wait_for(r"Summoned new")
        send("execute if entity @e[tag=eclean_ordinary] if entity @e[tag=eclean_named] if entity @e[tag=eclean_tamed] run say ECLEAN_SMOKE_LIVING_FIXTURE_EXISTS")
        wait_for(r"ECLEAN_SMOKE_LIVING_FIXTURE_EXISTS")
        send("eclean clean entity minecraft:overworld --preview")
        wait_cleanup(1, preview=True)
        send("execute if entity @e[tag=eclean_ordinary] run say ECLEAN_SMOKE_LIVING_PREVIEW_PRESERVED")
        wait_for(r"ECLEAN_SMOKE_LIVING_PREVIEW_PRESERVED")
        send("eclean clean entity minecraft:overworld")
        wait_cleanup(1)
        send("execute unless entity @e[tag=eclean_ordinary] run say ECLEAN_SMOKE_LIVING_REMOVED")
        wait_for(r"ECLEAN_SMOKE_LIVING_REMOVED")
        send("execute if entity @e[tag=eclean_named] run say ECLEAN_SMOKE_NAMED_PROTECTED")
        wait_for(r"ECLEAN_SMOKE_NAMED_PROTECTED")
        send("execute if entity @e[tag=eclean_tamed] run say ECLEAN_SMOKE_TAMED_PROTECTED")
        wait_for(r"ECLEAN_SMOKE_TAMED_PROTECTED")
        report["checks"].append("living_preview_cleanup_named_and_tamed_protection")
        for _ in range(3):
            send('summon minecraft:zombie 1 80 1 {Tags:["eclean_ordinary"],NoAI:1b,Invulnerable:1b}')
            wait_for(r"Summoned new")
        send("scoreboard objectives add ecleanSmoke dummy")
        send("execute store result score fixture ecleanSmoke run execute if entity @e[tag=eclean_ordinary]")
        send("execute if score fixture ecleanSmoke matches 3 run say ECLEAN_SMOKE_DENSE_FIXTURE_EXISTS")
        wait_for(r"ECLEAN_SMOKE_DENSE_FIXTURE_EXISTS")
        send("eclean clean chunk minecraft:overworld --preview")
        wait_cleanup(2, preview=True)
        send("eclean clean chunk minecraft:overworld")
        wait_cleanup(2)
        send("execute store result score remaining ecleanSmoke run execute if entity @e[tag=eclean_ordinary]")
        send("execute if score remaining ecleanSmoke matches 1 run say ECLEAN_SMOKE_DENSE_LIMIT_RETAINED")
        wait_for(r"ECLEAN_SMOKE_DENSE_LIMIT_RETAINED")
        send("execute if entity @e[tag=eclean_named] run say ECLEAN_SMOKE_DENSE_NAMED_PROTECTED")
        wait_for(r"ECLEAN_SMOKE_DENSE_NAMED_PROTECTED")
        report["checks"].append("density_preview_limit_and_named_protection")
        send("eclean config effective")
        before_revision = wait_for(r"Active configuration: profile normal, revision (\d+)").group(1)
        (normal_dir / "config.yml").write_text("global: [broken YAML\n", encoding="utf-8")
        send("eclean reload")
        wait_for(r"The previous configuration remains active")
        send("eclean config effective")
        after_revision = wait_for(r"Active configuration: profile normal, revision (\d+)").group(1)
        assert after_revision == before_revision, "A rejected reload changed the active configuration revision"
        (normal_dir / "config.yml").write_text(normal, encoding="utf-8")
        send("eclean reload")
        wait_for(r"Configuration and language files reloaded")
        report["checks"].append("rejected_reload_preserves_active_revision")
        # Frozen game ticks keep below-world entities alive while console work still runs.
        # The public spatial query must include all heights and zero-size boundary markers,
        # and must attribute boxes overlapping adjacent chunks exactly once.
        send("tick freeze")
        wait_for(r"(?i)frozen")
        for y in (900, -900):
            send(f'summon minecraft:item 0.0 {y} 0.0 {{Item:{{id:"minecraft:stone",count:1}},Tags:["eclean_height"],NoGravity:1b}}')
            wait_for(r"Summoned new")
        send('summon minecraft:armor_stand 0.0 900 0.0 {Tags:["eclean_boundary"],Marker:1b,NoGravity:1b}')
        wait_for(r"Summoned new")
        send("eclean entity minecraft:armor_stand minecraft:overworld 0 0")
        wait_for(r"(?:ARMOR_STAND|minecraft:armor_stand)\).* at X:")
        send("eclean entity minecraft:item minecraft:overworld 0 0")
        wait_for(r"(?:ITEM|minecraft:item)\) at X: 0\.0, Y: -900\.0, Z: 0\.0")
        send("eclean clean drop minecraft:overworld --preview")
        wait_cleanup(2, preview=True)
        send("eclean clean drop minecraft:overworld")
        wait_cleanup(2)
        send("execute unless entity @e[tag=eclean_height] run say ECLEAN_SMOKE_HEIGHT_REMOVED")
        wait_for(r"ECLEAN_SMOKE_HEIGHT_REMOVED")
        send("eclean clean trash --preview")
        wait_for(r"The trash can contains 2 items")
        send("tick unfreeze")
        wait_for(r"(?i)running normally")
        report["checks"].append("outside_build_height_boundary_markers_and_unique_chunk_ownership")
        send("stop")
        wait_for(rf"EClean Modern disabled\. loader={label}")
        process.wait(timeout=90)
        report["exit_code"] = process.returncode
        if process.returncode != 0:
            raise RuntimeError(f"{label} production run exited with code {process.returncode}")
        reader_thread.join(timeout=2)
        report["artifact_sha256_after"] = digest(artifact)
        if report["artifact_sha256_after"] != report["artifact_sha256"]:
            raise RuntimeError("The final packaged artifact changed during the production smoke")
        failures = [line.strip() for line in transcript if FATAL.search(line)]
        if failures:
            raise RuntimeError(f"Production console reported a fatal error: {failures[0]}")
        report["checks"].append("clean_shutdown")
        print(f"{label} {args.minecraft} packaged-mod smoke test passed.")
    finally:
        if process.poll() is None:
            try:
                send("stop")
                process.wait(timeout=20)
            except (OSError, subprocess.TimeoutExpired):
                if os.name == "nt":
                    subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"], check=False,
                                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
                else:
                    os.killpg(process.pid, signal.SIGTERM)
                process.wait(timeout=10)
        report["exit_code"] = process.returncode
        reader_thread.join(timeout=2)
        (run_dir / "smoke-console.log").write_text("".join(transcript), encoding="utf-8")


if __name__ == "__main__":
    main()
