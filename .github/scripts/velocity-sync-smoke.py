"""Exercise packaged EClean policy synchronization on real loopback-only servers."""

from __future__ import annotations

import argparse
from contextlib import ExitStack, contextmanager
from http.client import HTTPException
import importlib.util
import json
import os
from pathlib import Path, PurePosixPath
import re
import secrets
import shutil
import signal
import socket
import subprocess
import sys
import tempfile
import threading
import time
import tomllib
from urllib.error import HTTPError
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[2]
WORK = ROOT / ".local/velocity-sync-e2e"
PLATFORMS = {"paper": "Paper", "folia": "Folia", "purpur": "Purpur", "fabric": "Fabric", "neoforge": "NeoForge"}
MODS = ("fabric", "neoforge")
TOKEN_ENV = "ECLEAN_VELOCITY_SMOKE_TOKEN"
ROLLOUT_TOKEN_ENV = "ECLEAN_VELOCITY_SMOKE_ROLLOUT_TOKEN"
INITIAL_LOCAL, EDITED_LOCAL, FIRST_POLICY, SECOND_POLICY = 777, 888, 432, 543
POLL_SECONDS = 5
BACKEND_MOTD = "EClean test backend (loopback only)"
PROXY_MOTD = "EClean test proxy (loopback only)"
FLAGS = "drop: {enabled: false}\nliving: {enabled: false}\nchunkDensity: {enabled: false}\ntrashcan: {enabled: false}\n"
ALLOW = "mode: allowlist\nservers: [lobby]\n"
DENY = "mode: denylist\nservers: [lobby]\n"
ANSI = re.compile(r"\x1b\[[0-?]*[ -/]*[@-~]")
REVIEW_TOKEN = re.compile(r"(/?eclnetwork config (?:publish|rollback \d+|rollout (?:start [a-z0-9_,.\-]+|promote|rollback)) )[0-9a-f]{64}\b")
FATAL = re.compile(
    r"Error occurred while (?:enabling|disabling) EClean|Could not load .*EClean|InvalidPluginException|"
    r"EClean network configuration was not started|Exception executing command|"
    r"An unexpected error occurred (?:while )?trying to execute that command|"
    r"Mixin apply (?:failed|for mod .* failed)|Scheduled EClean task failed|"
    r"NoSuch(?:Method|Field)Error|AbstractMethodError|NoClassDefFoundError|IncompatibleClassChangeError|"
    r"VerifyError|UnsupportedClassVersionError|Failed to bind|FAILED TO BIND"
)

def load_script(name: str):
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), Path(__file__).with_name(f"{name}.py"))
    assert spec is not None and spec.loader is not None
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


# Reuse the release compatibility smokes' artifact selection and production mod verifier.
paper_smoke = load_script("paper-smoke")
mod_smoke = load_script("mod-smoke")
minecraft_status = load_script("minecraft-status")


def write(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def read_json(path: Path) -> dict:
    return json.loads(path.read_text(encoding="utf-8"))


def require(condition: bool, message: str) -> None:
    if not condition:
        raise RuntimeError(message)


def reserve_ports(count: int = 3) -> tuple[int, ...]:
    # Reserve all simultaneously so separate requests cannot return the same port.
    # Servers cannot inherit these sockets; an intervening bind is treated as a test failure.
    with ExitStack() as stack:
        sockets = [stack.enter_context(socket.socket(socket.AF_INET, socket.SOCK_STREAM)) for _ in range(count)]
        for sock in sockets:
            sock.bind(("127.0.0.1", 0))
        return tuple(sock.getsockname()[1] for sock in sockets)


class NoServerRedirects(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        try:
            fp.close()
        finally:
            raise RuntimeError("Unexpected redirect from pinned server download")


PURPUR_RANGE_BYTES = 8 * 1024 * 1024
PURPUR_DOWNLOAD_SECONDS = 270


def download_purpur(opener, url: str, headers: dict, download, size: int) -> None:
    """Resume interrupted Purpur transfers within this invocation's unique partial file."""
    deadline = time.monotonic() + PURPUR_DOWNLOAD_SECONDS
    stalled = 0
    # Allow the expected number of chunks plus a bounded number of interrupted requests.
    for _ in range((size + PURPUR_RANGE_BYTES - 1) // PURPUR_RANGE_BYTES + 12):
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            break
        start = download.tell()
        stop = min(start + PURPUR_RANGE_BYTES, size)
        request = Request(url, headers={**headers, "Accept-Encoding": "identity", "Range": f"bytes={start}-{stop - 1}"})
        try:
            source = opener.open(request, timeout=min(20, remaining))
        except HTTPError as error:
            error.close()
            if error.code not in (408, 429) and not 500 <= error.code <= 599:
                raise
        except (OSError, HTTPException):
            pass
        else:
            with source:
                ranges = source.headers.get_all("Content-Range", [])
                if start == 0 and source.status == 200:
                    require(not ranges, "Unexpected Purpur Content-Range on full response")
                    stop = size
                else:
                    require(source.status == 206 and ranges == [f"bytes {start}-{stop - 1}/{size}"],
                            f"Unexpected Purpur download range at byte {start}")
                lengths = source.headers.get_all("Content-Length", [])
                require(not lengths or lengths == [str(stop - start)], "Unexpected Purpur download Content-Length")
                encodings = source.headers.get_all("Content-Encoding", [])
                require(not encodings or [value.lower() for value in encodings] == ["identity"],
                        "Unexpected Purpur download Content-Encoding")
                # read1 returns buffered partial progress instead of waiting for the whole block.
                while time.monotonic() < deadline:
                    offset = download.tell()
                    try:
                        piece = source.read1(min(256 * 1024, stop - offset + 1))
                    except (OSError, HTTPException):
                        require(offset < stop, f"Purpur download failed while finishing its response at byte {offset}")
                        break
                    if not piece:
                        if offset == size and time.monotonic() < deadline:
                            return
                        break
                    require(offset + len(piece) <= stop, "Purpur response body exceeded its expected size")
                    download.write(piece)
        if download.tell() == start:
            stalled += 1
            require(stalled < 3, f"Purpur download made no progress after three requests at byte {start}")
            time.sleep(min(stalled, max(0, deadline - time.monotonic())))
        else:
            stalled = 0
    raise RuntimeError(f"Purpur download exceeded its time or retry budget at byte {download.tell()}/{size}")


def pinned_server(pin: dict, local_fallback: Path, offline: bool, *, platform: str, version: str) -> Path:
    name, sha, url = pin["filename"], pin["sha256"], pin["url"]
    build = pin["build"]
    require(platform in {"paper", "folia", "purpur", "velocity"} and
            re.fullmatch(r"[0-9]+(?:\.[0-9]+){1,2}", version) is not None and type(build) is int and build > 0 and
            re.fullmatch(r"[a-f0-9]{64}", sha) is not None and
            name == f"{platform}-{version}-{build}.jar", "Invalid official server pin")
    if platform == "purpur":
        # Purpur serves its numbered release directly, not via PaperMC's content-addressed Fill CDN.
        expected_url = f"https://api.purpurmc.org/v2/purpur/{version}/{build}/download"
        require(type(pin.get("size")) is int and pin["size"] > 0, "Invalid Purpur server size pin")
    else:
        expected_url = f"https://fill-data.papermc.io/v1/objects/{sha}/{name}"
    require(url == expected_url, "Invalid official server pin URL")
    primary = WORK / "servers" / name
    candidates = (primary, WORK / "fixtures" / name, local_fallback / name)
    target = next((path for path in candidates if path.is_file()), None)

    def verify(path: Path) -> None:
        require(mod_smoke.digest(path) == sha and ("size" not in pin or path.stat().st_size == pin["size"]),
                f"Official server pin mismatch: {name}")

    if target is not None:
        verify(target)
        return target
    if offline:
        raise FileNotFoundError(f"Missing pinned {name}; seed {primary} or omit --offline")
    primary.parent.mkdir(parents=True, exist_ok=True)
    headers = {"User-Agent": "EClean-velocity-sync-smoke (https://github.com/MeowCat-Team/EClean-modern)"}
    opener = build_opener(NoServerRedirects())
    # Unique partial files also permit independent platforms to prime the same cache.
    with tempfile.NamedTemporaryFile(dir=primary.parent, suffix=".part", delete=False) as download:
        partial = Path(download.name)
        try:
            with download:
                if platform == "purpur":
                    download_purpur(opener, url, headers, download, pin["size"])
                else:
                    with opener.open(Request(url, headers=headers), timeout=120) as source:
                        shutil.copyfileobj(source, download)
            verify(partial)
            partial.replace(primary)
        finally:
            partial.unlink(missing_ok=True)
    return primary


def packaged_artifact(platform: str, game: str, version: str) -> Path:
    if platform in MODS:
        jar = ROOT / f"{platform}/build/{game}/libs/EClean-Modern-{version}-{platform}-mc{game}.jar"
    else:
        jar = paper_smoke.universal_artifact(ROOT, version)
    require(jar.is_file() and jar.stat().st_size > 0, f"Build the exact release artifact before running this smoke test: {jar}")
    return jar


def gradle_home(args: argparse.Namespace) -> Path:
    return (args.gradle_user_home or Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))).resolve()


def paperclip_bundle(server: Path, backend: Path, game: str, gradle_cache: Path, offline: bool) -> None:
    """Seed only the Mojang input, validated by the pinned Paperclip JAR. Let Paperclip produce its own runtime."""
    with ZipFile(server) as archive:
        sha, url, name = archive.read("META-INF/download-context").decode("utf-8").strip().split("\t")
    require(re.fullmatch(r"[a-f0-9]{64}", sha) is not None and
            PurePosixPath(name).name == name and re.fullmatch(r"mojang_[\d.]+\.jar", name) is not None and
            urlsplit(url).scheme == "https", "Invalid Paperclip Mojang bundle metadata")
    candidates = [ROOT / f".local/{platform}-smoke/{game}/cache" / name for platform in ("paper", "folia", "purpur")]
    candidates.append(gradle_cache / f"caches/fabric-loom/{game}/minecraft-server.jar")
    for path in candidates:
        if path.is_file() and mod_smoke.digest(path) == sha:
            target = backend / "cache" / name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(path, target)
            return
    require(not offline, f"No Paperclip-verified cached Mojang bundle {name}; run without --offline to allow Paperclip to fetch it")


def mod_launch(args: argparse.Namespace, backend: Path, game: str, *, staged: Path | None = None,
               runtime: dict | None = None) -> tuple[list[str], Path]:
    loader = args.platform
    runtime = runtime or mod_smoke.runtime_inputs(ROOT, gradle_home(args), loader, game, args.offline)
    bundle = runtime["bundle"]
    mod_smoke.stage_server_bundle(backend, loader, game, bundle)
    # Offline NeoForge uses an already verified generated runtime rather than running its installer.
    if loader == "neoforge" and not args.offline and "dependency" in runtime:
        count = mod_smoke.preseed_neoforge_runtime(ROOT, backend, gradle_home(args), game, runtime, offline=False)
        print(f"Verified {count} pinned NeoForge installer libraries for Minecraft {game}", flush=True)
    cmd = mod_smoke.production_command(ROOT, loader, game, backend, launcher=args.gradle,
                                      custom_home=args.gradle_user_home, offline=args.offline, staged=staged, runtime=runtime)
    return cmd, bundle


def seed_offline_neoforge(backend: Path, game: str) -> dict:
    """Copy a successful prior production install's libraries, never its mods, configs or world."""
    source = ROOT.resolve() / f".local/neoforge-smoke/{game}"
    previous_path = source / "smoke-report.json"
    require(previous_path.is_file(), f"Offline NeoForge needs a previous successful mod smoke: {previous_path}")
    previous = read_json(previous_path)
    require(previous.get("passed") is True and previous.get("loader") == "neoforge" and
            previous.get("minecraft") == game and "packaged_artifact_and_pinned_dependencies" in previous.get("checks", ()),
            f"Previous NeoForge mod smoke did not verify the requested runtime: {previous_path}")
    libraries = source / "libraries"
    require(libraries.is_dir() and libraries.resolve() == libraries, f"Offline NeoForge runtime is missing or linked: {libraries}")
    for path in libraries.rglob("*"):
        if path.suffix != ".jar" and path.name not in {"win_args.txt", "unix_args.txt"}:
            continue
        require(path.is_file() and path.resolve() == path, f"Offline NeoForge runtime contains a linked input: {path}")
        target = backend / "libraries" / path.relative_to(libraries)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, target)
    return previous["production"]


def verify_neoforge_seed(previous: dict, current: dict) -> None:
    for key in ("installer_sha256", "generated_server_sha256", "libraries_checked"):
        require(current[key] and current[key] == previous.get(key),
                f"Offline NeoForge runtime differs from the previously verified production install ({key})")


def versioned_java() -> str:
    if home := os.environ.get("JAVA_HOME"):
        java = Path(home) / "bin" / ("java.exe" if os.name == "nt" else "java")
        require(java.is_file(), "JAVA_HOME does not locate a Java executable; use Java 25")
        return str(java)
    java = shutil.which("java")
    require(java is not None, "Java 25 was not found; set JAVA_HOME")
    return java


def jar_command(jar: Path, heap: str, *options: str) -> list[str]:
    return [versioned_java(), "-Xms256M", f"-Xmx{heap}", "-Dfile.encoding=UTF-8", "-Duser.language=en",
            "-Duser.country=US", "-Dterminal.jline=false", "-Dterminal.ansi=false", *options, "-jar", str(jar)]


def native_neoforge_command(version: str) -> list[str]:
    require(re.fullmatch(r"\d+(?:\.\d+)+(?:-[a-z][a-z0-9.-]*)?", version) is not None,
            "Invalid pinned NeoForge production version")
    name = "win_args.txt" if os.name == "nt" else "unix_args.txt"
    return [versioned_java(), "-Xms512M", "-Xmx2G", "-Dfile.encoding=UTF-8", "-Duser.language=en", "-Duser.country=US",
            f"@libraries/net/neoforged/neoforge/{version}/{name}", "nogui"]


class Console:
    def __init__(self, cmd: list[str], cwd: Path, log: Path, credential: str | dict[str, str] | None, stop: str | None):
        credentials = credential if isinstance(credential, dict) else ({TOKEN_ENV: credential} if credential else {})
        self.log, self.stop, self.credentials = log, stop, tuple(credentials.values())
        self.changed = threading.Condition()
        self.lines: list[str] = []
        self.ended = False
        self.reader_error: Exception | None = None
        self.leaked = False
        flags = {"creationflags": subprocess.CREATE_NEW_PROCESS_GROUP} if os.name == "nt" else {"start_new_session": True}
        env = {name: value for name, value in os.environ.items()
               if name.upper() not in (TOKEN_ENV, ROLLOUT_TOKEN_ENV)}
        env.update(credentials)
        self.process = subprocess.Popen(cmd, cwd=cwd, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                        stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace",
                                        env=env, **flags)
        self.thread = threading.Thread(target=self._read, daemon=True)
        self.thread.start()

    def _read(self) -> None:
        try:
            assert self.process.stdout is not None
            with self.process.stdout, self.log.open("w", encoding="utf-8", buffering=1) as output:
                for raw in self.process.stdout:
                    line = ANSI.sub("", raw)
                    for credential in self.credentials:
                        if credential in line:
                            self.leaked = True
                            line = line.replace(credential, "[redacted]")
                    output.write(REVIEW_TOKEN.sub(r"\1[redacted]", line))
                    with self.changed:
                        self.lines.append(line)
                        self.changed.notify_all()
        except Exception as error:
            self.reader_error = error
        finally:
            with self.changed:
                self.ended = True
                self.changed.notify_all()

    def offset(self) -> int:
        with self.changed:
            return len(self.lines)

    def wait(self, pattern: str, timeout: float = 30, start: int = 0) -> re.Match[str]:
        matcher = re.compile(pattern)
        until = time.monotonic() + timeout
        with self.changed:
            while True:
                for line in self.lines[start:]:
                    require(not self.leaked, f"A fixture credential appeared in {self.log.name} and was redacted")
                    require(not FATAL.search(line), f"A fatal server error was logged in {self.log.name}")
                    if match := matcher.search(line):
                        return match
                start = len(self.lines)
                remaining = until - time.monotonic()
                if self.ended or remaining <= 0:
                    outcome = f"Server exited (code {self.process.poll()})" if self.ended else "Timed out"
                    raise RuntimeError(f"{outcome} waiting for {pattern!r}; see {self.log}")
                self.changed.wait(remaining)

    def send(self, command: str) -> None:
        assert self.process.stdin is not None
        self.process.stdin.write(command + "\n")
        self.process.stdin.flush()

    def command(self, text: str, expected: str, timeout: float = 30) -> re.Match[str]:
        start = self.offset()
        self.send(text)
        return self.wait(expected, timeout, start)

    def _force_stop(self) -> None:
        if os.name == "nt":
            if self.process.poll() is None:
                subprocess.run(["taskkill", "/PID", str(self.process.pid), "/T", "/F"], check=False,
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=15)
                if self.process.poll() is None:
                    self.process.kill()
        else:
            try:
                os.killpg(self.process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
        self.process.wait(timeout=15)

    def finish(self, check_exit: bool) -> None:
        graceful = False
        try:
            if self.stop is None:
                # An offline Gradle preparation task exits without a server console.
                self.process.wait(timeout=480)
                graceful = True
            elif self.process.poll() is None:
                self.send(self.stop)
                self.process.wait(timeout=75 if check_exit else 20)
                graceful = True
        except (OSError, subprocess.TimeoutExpired):
            pass
        finally:
            if not graceful:
                self._force_stop()
            if self.process.stdin is not None:
                try:
                    self.process.stdin.close()
                except OSError:
                    pass
            self.thread.join(timeout=5)
        if check_exit:
            outcome = "Preparation did not complete" if self.stop is None else "Server did not shut down cleanly"
            require(graceful and self.process.returncode == 0 and self.ended and self.reader_error is None,
                    f"{outcome} (exit {self.process.returncode}); see {self.log}")
            require(not self.leaked, f"A fixture credential appeared in {self.log.name} and was redacted")
            require(not any(FATAL.search(line) for line in self.lines), f"A fatal server error was logged in {self.log.name}")


@contextmanager
def running(cmd: list[str], cwd: Path, log: Path, credential: str | dict[str, str], stop: str):
    console = Console(cmd, cwd, log, credential, stop)
    try:
        yield console
    except BaseException:
        try:
            console.finish(check_exit=False)
        except Exception as error:
            print(f"Failed to terminate server process; see {log} ({type(error).__name__})", file=sys.stderr)
        raise
    else:
        console.finish(check_exit=True)


def setup_proxy(directory: Path, server: Path, artifact: Path, proxy_port: int, backend_port: int, sync_port: int,
                *, secondary_port: int | None = None) -> Path:
    with ZipFile(server) as jar:
        config_version = tomllib.loads(jar.read("default-velocity.toml").decode("utf-8"))["config-version"]
    write(directory / "velocity.toml", (
        f'config-version = "{config_version}"\nbind = "127.0.0.1:{proxy_port}"\n'
        f'motd = "{PROXY_MOTD}"\n'
        'online-mode = false\nplayer-info-forwarding-mode = "NONE"\nforwarding-secret-file = "forwarding.secret"\n'
        '[ping-passthrough]\nversion = false\ndescription = false\n'
        f'[servers]\nlobby = "127.0.0.1:{backend_port}"\ntry = ["lobby"]\n'
        + (f'survival = "127.0.0.1:{secondary_port}"\n' if secondary_port is not None else "") +
        '[forced-hosts]\n[advanced]\nlog-command-executions = false\n[query]\nenabled = false\n'
    ))
    # Keep only our redacted stdout log, not an extra native log with preview confirmation tokens.
    write(directory / "console-log4j2.xml", (
        '<Configuration status="ERROR"><Appenders><Console name="Console" target="SYSTEM_OUT">'
        '<PatternLayout pattern="[%d{HH:mm:ss} %level]: %msg%n%throwable"/>'
        '</Console></Appenders><Loggers><Root level="info"><AppenderRef ref="Console"/></Root></Loggers></Configuration>\n'
    ))
    write(directory / "plugins/bStats/config.txt", "enabled=false\n")
    sync = directory / "plugins/eclean/config-sync"
    secondary = f", survival: {ROLLOUT_TOKEN_ENV}" if secondary_port is not None else ""
    write(sync / "settings.yml", (f"enabled: true\nbind: 127.0.0.1\nport: {sync_port}\n"
                                  f"backends: {{lobby: {TOKEN_ENV}{secondary}}}\n"))
    write(sync / "draft/scope.yml", ALLOW if secondary_port is None else "mode: allowlist\nservers: [lobby, survival]\n")
    write(sync / "draft/default.yml", policy(FIRST_POLICY))
    shutil.copyfile(artifact, directory / "plugins" / artifact.name)
    return sync


def policy(interval: int) -> str:
    return FLAGS + f"cleanup: {{intervalSeconds: {interval}}}\n"


def local_policy(interval: int) -> str:
    return ("global: {language: en_us}\n" + policy(interval) +
            "advanced: {update: {enabled: false}, bStats: {enabled: false}, papi: {enabled: false}}\n")


def setup_backend(directory: Path, platform: str, backend_port: int, sync_port: int,
                  *, server_id: str = "lobby", token_env: str = TOKEN_ENV) -> Path:
    write(directory / "eula.txt", "eula=true\n")
    write(directory / "server.properties", (
        f"online-mode=false\nserver-ip=127.0.0.1\nserver-port={backend_port}\n"
        f"motd={BACKEND_MOTD}\n"
        "enable-query=false\nenable-rcon=false\nuse-native-transport=false\n"
        "level-name=smoke-world\nlevel-type=minecraft:flat\n"
        'generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},'
        '{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],'
        '"lakes":false,"features":false}\n'
        "generate-structures=false\nallow-nether=false\nview-distance=2\nsimulation-distance=2\n"
        "max-players=1\npause-when-empty-seconds=1\nsync-chunk-writes=false\n"
    ))
    if platform not in MODS:
        write(directory / "bukkit.yml", "settings:\n  allow-end: false\n")
        write(directory / "config/paper-global.yml", "spark:\n  enabled: false\n")
    data = directory / ("config/eclean" if platform in MODS else "plugins/EClean-Modern")
    write(data / "config.yml", "profile: normal\n")
    write(data / "config/normal/config.yml", local_policy(INITIAL_LOCAL))
    write(data / "sync.yml", (f"enabled: true\nendpoint: http://127.0.0.1:{sync_port}\nserver-id: {server_id}\n"
                               f"token-env: {token_env}\npoll-seconds: {POLL_SECONDS}\n"))
    return data


def proxy_ready(console: Console, proxy_port: int, sync_port: int) -> None:
    console.wait(rf"EClean backend pull is listening via HTTP at /?127\.0\.0\.1:{sync_port}\b", 90)
    console.wait(rf"Listening on /?127\.0\.0\.1:{proxy_port}\b", 90)


def enable_status_forwarding(directory: Path) -> None:
    path = directory / "velocity.toml"
    config = path.read_text(encoding="utf-8")
    disabled = "[ping-passthrough]\nversion = false\ndescription = false\n"
    require(config.count(disabled) == 1, "Missing disabled proxy status fixture settings")
    write(path, config.replace(disabled, "[ping-passthrough]\nversion = true\ndescription = true\n", 1))


def verify_status(port: int, protocol: int, motd: str) -> dict:
    # Readiness logs can precede the first status response by a tick. Bound retries;
    # a version mismatch is not retried or accepted as a successful negotiation.
    deadline = time.monotonic() + 15
    while True:
        try:
            reply = minecraft_status.probe_status(port, protocol, description=motd)
            break
        except minecraft_status.StatusError:
            if time.monotonic() >= deadline:
                raise
            time.sleep(0.5)
    require(reply["version"]["protocol"] == protocol,
            f"Minecraft status advertises protocol {reply['version']['protocol']}, expected {protocol}")
    return reply["version"]


def backend_ready(console: Console, platform: str, game: str, backend_port: int) -> None:
    if platform in MODS:
        loader = PLATFORMS[platform]
        console.wait(rf"EClean Modern enabled\. loader={loader}\b", 480)
        console.wait(rf"Starting minecraft server version {re.escape(game)}\s*$", 60)
    else:
        console.wait(rf"(?:Loading|running) {PLATFORMS[platform]} (?:version )?(?:\w+-)?{re.escape(game)}[-\s]", 240)
        console.wait(r"EClean Modern enabled\.", 240)
    console.wait(rf"Starting Minecraft server on /?127\.0\.0\.1:{backend_port}\b", 60)
    console.wait(r"Done \([\d.,]+s\)! For help", 120)


def publish(proxy: Console, revision: int, *, rollback: int | None = None, review: tuple[str, ...] = ()) -> None:
    instruction = "publish" if rollback is None else f"rollback {rollback}"
    before = proxy.offset()
    proxy.send("eclnetwork config preview" if rollback is None else f"eclnetwork config {instruction}")
    for expected in review:
        proxy.wait(expected, start=before)
    token = proxy.wait(rf"/eclnetwork config {instruction} ([0-9a-f]{{64}})\b", start=before).group(1)
    suffix = "" if rollback is None else rf".*\brollback of {rollback}\b"
    proxy.command(f"eclnetwork config {instruction} {token}", rf"Published revision {revision}\b{suffix}")


def await_status(proxy: Console, expected: str, timeout: float = 55, *, server_id: str = "lobby") -> None:
    until = time.monotonic() + timeout
    pattern = re.compile(expected)
    while time.monotonic() < until:
        status = proxy.command("eclnetwork config status", rf"{re.escape(server_id)}:[^\r\n]*").group(0)
        if pattern.search(status):
            return
        time.sleep(0.7)
    raise RuntimeError(f"Backend status did not match {expected!r}; see {proxy.log}")


def verify_applied(proxy: Console, backend: Console, cache: Path, revision: int, interval: int,
                   *, server_id: str = "lobby") -> None:
    await_status(proxy, rf"{re.escape(server_id)}: current, target {revision}, applied {revision}\b.*applied \(reported revision {revision}\)",
                 server_id=server_id)
    verify_cache(cache, revision, interval)
    verify_effective(backend, interval)


def verify_effective(backend: Console, interval: int) -> None:
    observed = backend.command("eclean config effective", r"\bintervalSeconds: (\d+)\s*$").group(1)
    require(int(observed) == interval, f"Effective interval was {observed}, expected {interval}; see {backend.log}")


def verify_cache(cache: Path, revision: int, interval: int) -> None:
    snapshot = read_json(cache)
    require(snapshot["revision"] == revision and snapshot["config"]["cleanup"]["intervalSeconds"] == interval,
            f"Managed snapshot does not contain revision {revision} with interval {interval}")


def exercise(args: argparse.Namespace, pins: dict, game: str, scratch: Path, report: dict) -> None:
    platform = args.platform
    proxy_dir, backend_dir = scratch / "proxy", scratch / platform
    credential = secrets.token_urlsafe(40)
    proxy_port, backend_port, sync_port = reserve_ports()
    version = paper_smoke.project_version(ROOT)
    proxy_artifact = packaged_artifact("velocity", game, version)
    explicit_sha = getattr(args, "artifact_sha256", None)
    staged = mod_smoke.staged_artifact(ROOT, platform, version, getattr(args, "artifact", None), explicit_sha)
    if platform in MODS and game not in mod_smoke.BASELINE_GAMES and staged is None:
        raise RuntimeError("A runtime-only Minecraft fixture requires the staged cross-version JAR")
    backend_artifact = staged or packaged_artifact(platform, game, version)
    hashes = {path: mod_smoke.digest(path) for path in {proxy_artifact, backend_artifact}}
    if staged is not None:
        require(hashes[staged] == explicit_sha, "The staged artifact changed after smoke preflight")
    report["artifacts"] = {path.relative_to(ROOT).as_posix(): sha for path, sha in hashes.items()}
    velocity_pin = pins["velocity"]
    proxy_jar = pinned_server(velocity_pin, ROOT / ".local/velocity-sync-smoke", args.offline,
                              platform="velocity", version=velocity_pin["version"])
    report["servers"] = {"velocity": {key: velocity_pin[key] for key in ("version", "build", "sha256")}}
    sync = setup_proxy(proxy_dir, proxy_jar, proxy_artifact, proxy_port, backend_port, sync_port)
    proxy_sha = mod_smoke.digest(proxy_dir / "plugins" / proxy_artifact.name)
    require(proxy_sha == hashes[proxy_artifact], "Installed proxy plugin differs from release artifact")
    report["installed_plugin_sha256"] = {"velocity": proxy_sha}
    data = setup_backend(backend_dir, platform, backend_port, sync_port)
    editable, cache = data / "config/normal/config.yml", data / "sync-cache.json"
    checks = report["checks"]
    protocol = pins["minecraft-protocols"][game] if platform not in MODS else None
    proxy_cmd = jar_command(proxy_jar, "512M", f"-Dlog4j.configurationFile={(proxy_dir / 'console-log4j2.xml').as_uri()}")
    if platform in MODS:
        runtime = mod_smoke.runtime_inputs(ROOT, gradle_home(args), platform, game, args.offline)
        backend_cmd, bundle = mod_launch(args, backend_dir, game, staged=staged, runtime=runtime)
        versions = tomllib.loads((ROOT / "gradle/libs.versions.toml").read_text(encoding="utf-8"))["versions"]
    else:
        pin = pins[platform][game]
        backend_jar = pinned_server(pin, ROOT / f".local/{platform}-compatibility/servers", args.offline,
                                    platform=platform, version=game)
        report["servers"][platform] = {key: pin[key] for key in ("build", "sha256")}
        paperclip_bundle(backend_jar, backend_dir, game, gradle_home(args), args.offline)
        installed = backend_dir / "plugins" / backend_artifact.name
        shutil.copyfile(backend_artifact, installed)
        backend_sha = mod_smoke.digest(installed)
        require(backend_sha == hashes[backend_artifact], "Installed backend plugin differs from release artifact")
        require(proxy_sha == backend_sha, "Proxy and backend must use byte-for-byte identical universal plugins")
        report["installed_plugin_sha256"][platform] = backend_sha
        backend_cmd = jar_command(backend_jar, "1024M", "-XX:ActiveProcessorCount=4") + ["--nogui"]

    def proxy_run(name: str):
        return running(proxy_cmd, proxy_dir, scratch / name, credential, "shutdown")

    offline_seed = None
    backend_workdir = ROOT if platform in MODS else backend_dir

    def backend_run(name: str):
        if offline_seed is not None:
            preflight = verify_mods()
            verify_neoforge_seed(offline_seed, preflight)
            if name == "backend.log":
                checks.append("offline_neoforge_seed_verified_before_launch")
                report["production"] = preflight
        return running(backend_cmd, backend_workdir, scratch / name, credential, "stop")

    def verify_mods(transcript: list[str] | None = None) -> dict:
        return mod_smoke.verify_production(
            ROOT, backend_dir, gradle_home(args), platform, game, backend_artifact, bundle, versions,
            loaded_mods=mod_smoke.fabric_mod_paths(transcript) if transcript is not None and platform == "fabric" else None,
            expected_artifact_sha256=hashes[backend_artifact], runtime=runtime,
        )

    if platform == "neoforge" and args.offline:
        offline_seed = seed_offline_neoforge(backend_dir, game)
        target = backend_dir / "mods" / backend_artifact.name
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(backend_artifact, target)
        # The copied launcher is from the official installer. Each run re-verifies its bytes,
        # required libraries, generated runtime and staged EClean JAR before invoking it directly.
        version = runtime["version"] if "dependency" in runtime else versions[f"neoforge-{mod_smoke.GAME_KEYS[game]}"]
        backend_cmd = native_neoforge_command(version)
        backend_workdir = backend_dir

    with backend_run("backend.log") as backend:
        backend_ready(backend, platform, game, backend_port)
        if platform in MODS:
            report["production"] = verify_mods(backend.lines)
            if staged is not None:
                checks.append("staged_artifact_and_exact_minecraft_version")
        checks.append("packaged_artifact_and_verified_runtime")
        if protocol is not None:
            report["minecraft_status"] = {"backend": verify_status(backend_port, protocol, BACKEND_MOTD)}
            checks.append("native_backend_java_status_and_pong")
        verify_effective(backend, INITIAL_LOCAL)
        require(not cache.exists(), "A fresh backend already had a managed snapshot")
        checks.append("local_policy_before_first_publication")
        with proxy_run("proxy.log") as proxy:
            proxy_ready(proxy, proxy_port, sync_port)
            if protocol is not None:
                report["minecraft_status"]["velocity"] = verify_status(proxy_port, protocol, PROXY_MOTD)
                checks.append("native_velocity_java_status_and_pong")
            publish(proxy, 1, review=(r"Targets: lobby\b",))
            verify_applied(proxy, backend, cache, 1, FIRST_POLICY)
            checks.append("authenticated_publication_and_applied_report_without_players")
            write(editable, local_policy(EDITED_LOCAL))
            backend.command("eclean reload", r"Configuration and language files reloaded")
            verify_effective(backend, FIRST_POLICY)
            verify_cache(cache, 1, FIRST_POLICY)
            checks.append("local_reload_preserves_managed_policy")
            write(sync / "draft/default.yml", policy(SECOND_POLICY))
            publish(proxy, 2, review=(rf"cleanup\.intervalSeconds: {FIRST_POLICY} → {SECOND_POLICY}\b",))
            verify_applied(proxy, backend, cache, 2, SECOND_POLICY)
            checks.append("reviewed_diff_and_second_applied_report")
            publish(proxy, 3, rollback=1, review=(rf"cleanup\.intervalSeconds: {SECOND_POLICY} → {FIRST_POLICY}\b",))
            verify_applied(proxy, backend, cache, 3, FIRST_POLICY)
            checks.append("rollback_publishes_new_revision")
            write(sync / "draft/scope.yml", DENY)
            publish(proxy, 4, review=(r"Excluded enrolled backends: lobby\b",))
            await_status(proxy, r"lobby: excluded, target none, applied 3\b")
        # Reopen the original archive. Observations reset on restart, so seeing applied 3
        # under exclusion proves the stopped/started proxy actually heard another backend poll.
        if protocol is not None:
            enable_status_forwarding(proxy_dir)
        with proxy_run("proxy-restart.log") as proxy:
            proxy_ready(proxy, proxy_port, sync_port)
            if protocol is not None:
                routed = verify_status(proxy_port, protocol, BACKEND_MOTD)
                require(routed == report["minecraft_status"]["backend"], "Forwarded status did not come from the tested backend")
                report["minecraft_status"]["routed"] = routed
                checks.append("velocity_forwarded_backend_motd_and_version")
            await_status(proxy, r"lobby: excluded, target none, applied 3\b.*last check")
            verify_cache(cache, 3, FIRST_POLICY)
            verify_effective(backend, FIRST_POLICY)
            checks.append("denylist_exclusion_preserves_last_applied_policy")
        if platform == "paper":
            # Replace the publication archive, not the listener address, token, or enrolled ID.
            previous_snapshot = cache.read_bytes()
            (sync / "state.json").rename(scratch / "original-publication.json")
            write(sync / "draft/scope.yml", ALLOW)
            started = backend.offset()
            with proxy_run("proxy-replacement.log") as proxy:
                proxy_ready(proxy, proxy_port, sync_port)
                for number in range(1, 5):
                    write(sync / "draft/default.yml", policy(600 + number))
                    publish(proxy, number)
                await_status(proxy, r"lobby: update, target 4, applied none\b.*rejected \(reported revision 4\) \[publisher_changed\]")
                backend.wait(r"EClean config sync: publisher_changed\b", 45, started)
                verify_effective(backend, FIRST_POLICY)
                verify_cache(cache, 3, FIRST_POLICY)
                require(cache.read_bytes() == previous_snapshot, "Replacing the authority modified the cached policy")
                checks.append("replacement_authority_at_same_endpoint_rejected_even_at_higher_revision")
        require(editable.read_text(encoding="utf-8") == local_policy(EDITED_LOCAL),
                "A network publication rewrote the editable backend YAML")

    with backend_run("backend-restart.log") as backend:
        backend_ready(backend, platform, game, backend_port)
        verify_effective(backend, FIRST_POLICY)
        verify_cache(cache, 3, FIRST_POLICY)
        backend.wait(r"EClean config sync: pull_failed\b", 45)
        checks.append("cached_policy_survives_restart_without_proxy")

    write(data / "sync.yml", "enabled: false\nuse-local-on-start: true\n")
    with backend_run("backend-takeover.log") as backend:
        backend_ready(backend, platform, game, backend_port)
        verify_effective(backend, EDITED_LOCAL)
        require(not cache.exists(), "Explicit local takeover did not remove the managed snapshot")
        checks.append("disabled_sync_and_explicit_takeover_restore_edited_local_policy")
    for path, original in hashes.items():
        require(mod_smoke.digest(path) == original, f"Release artifact changed during smoke test: {path.name}")
    checks.append("clean_shutdown_and_unmodified_release_artifacts")


def exercise_rollout(args: argparse.Namespace, pins: dict, game: str, scratch: Path, report: dict) -> None:
    """Run two genuine Paper backends with distinct credentials through the staging operations."""
    platform = "paper"
    port, lobby_port, sync_port, survival_port = reserve_ports(4)
    proxy_dir = scratch / "proxy"
    credentials = {TOKEN_ENV: secrets.token_urlsafe(40), ROLLOUT_TOKEN_ENV: secrets.token_urlsafe(40)}
    artifact = packaged_artifact("velocity", game, paper_smoke.project_version(ROOT))
    sha = mod_smoke.digest(artifact)
    report["artifacts"] = {artifact.relative_to(ROOT).as_posix(): sha}
    v = pins["velocity"]
    proxy_jar = pinned_server(v, ROOT / ".local/velocity-sync-smoke", args.offline,
                              platform="velocity", version=v["version"])
    paper = pinned_server(pins[platform][game], ROOT / ".local/paper-compatibility/servers", args.offline,
                          platform=platform, version=game)
    draft = setup_proxy(proxy_dir, proxy_jar, artifact, port, lobby_port, sync_port, secondary_port=survival_port) / "draft"
    initial_scope = (draft / "scope.yml").read_bytes()
    proxy_cmd = jar_command(proxy_jar, "512M", f"-Dlog4j.configurationFile={(proxy_dir / 'console-log4j2.xml').as_uri()}")
    paper_cmd = jar_command(paper, "1024M", "-XX:ActiveProcessorCount=3") + ["--nogui"]
    config = {}
    for name, server_port, variable in (("lobby", lobby_port, TOKEN_ENV), ("survival", survival_port, ROLLOUT_TOKEN_ENV)):
        directory = scratch / name
        data = setup_backend(directory, platform, server_port, sync_port, server_id=name, token_env=variable)
        installed = directory / "plugins" / artifact.name
        shutil.copyfile(artifact, installed)
        require(mod_smoke.digest(installed) == sha, f"{name} does not have the tested JAR")
        paperclip_bundle(paper, directory, game, gradle_home(args), args.offline)
        config[name] = (directory, data / "sync-cache.json", server_port, {variable: credentials[variable]})
    require(mod_smoke.digest(proxy_dir / "plugins" / artifact.name) == sha, "Proxy does not have the tested JAR")

    @contextmanager
    def backend(name, log):
        directory, _, server_port, env = config[name]
        with running(paper_cmd, directory, scratch / log, env, "stop") as server:
            backend_ready(server, platform, game, server_port)
            yield server

    @contextmanager
    def proxy_process(log):
        with running(proxy_cmd, proxy_dir, scratch / log, credentials, "shutdown") as proxy:
            proxy_ready(proxy, port, sync_port)
            yield proxy

    def check(proxy, name, server, revision, interval):
        verify_applied(proxy, server, config[name][1], revision, interval, server_id=name)

    def review(proxy, preview, operation):
        return proxy.command(f"eclnetwork config rollout {preview}",
                             rf"/eclnetwork config rollout {re.escape(operation)} ([0-9a-f]{{64}})\b").group(1)

    def approve(proxy, preview, operation, revision):
        token = review(proxy, preview, operation)
        proxy.command(f"eclnetwork config rollout {operation} {token}", rf"Published revision {revision}\b")

    def reject_promotion(proxy):
        token = review(proxy, "promote", "promote")
        proxy.command(f"eclnetwork config rollout promote {token}", r"EClean: .*(?:[Cc]anar|acknowledg|report)", 20)

    checks = report["checks"]
    with backend("survival", "survival.log") as survival:
        with proxy_process("proxy.log") as proxy:
            with backend("lobby", "lobby.log") as lobby:
                publish(proxy, 1)
                check(proxy, "lobby", lobby, 1, FIRST_POLICY)
                check(proxy, "survival", survival, 1, FIRST_POLICY)
            write(draft / "default.yml", policy(SECOND_POLICY))
            approve(proxy, "preview lobby", "start lobby", 2)
            # A reviewed plan still cannot be confirmed while a canary is offline.
            reject_promotion(proxy)
            verify_effective(survival, FIRST_POLICY)
            verify_cache(config["survival"][1], 1, FIRST_POLICY)
            checks.append("offline_canary_blocks_promotion_without_touching_survival")
        with proxy_process("proxy-restart.log") as proxy:
            reject_promotion(proxy)
            with backend("lobby", "lobby-restart.log") as lobby:
                check(proxy, "lobby", lobby, 2, SECOND_POLICY)
                verify_cache(config["survival"][1], 1, FIRST_POLICY)
                # Promotion uses the candidate frozen at start, not subsequently edited draft files.
                write(draft / "default.yml", policy(888))
                approve(proxy, "promote", "promote", 3)
                check(proxy, "survival", survival, 3, SECOND_POLICY)
                verify_cache(config["lobby"][1], 2, SECOND_POLICY)
                checks.append("proxy_restart_retains_candidate_and_promotion_changes_only_remaining_backends")
                approve(proxy, "rollback", "rollback", 4)
                check(proxy, "lobby", lobby, 4, FIRST_POLICY)
                check(proxy, "survival", survival, 4, FIRST_POLICY)
                approve(proxy, "preview lobby", "start lobby", 5)
                check(proxy, "lobby", lobby, 5, 888)
                approve(proxy, "rollback", "rollback", 6)
                check(proxy, "lobby", lobby, 6, FIRST_POLICY)
                verify_effective(survival, FIRST_POLICY)
                verify_cache(config["survival"][1], 4, FIRST_POLICY)
                audit_start = proxy.offset()
                proxy.send("eclnetwork config history 6")
                proxy.wait(r"revision 6 at .*; operator: proxy console; rollout stage: aborted .*; targets: lobby\s*$",
                           start=audit_start)
                proxy.wait(r"^.*\bcleanup\.intervalSeconds\s*$", start=audit_start)
                checks.append("promotion_can_be_reverted_and_abort_restores_only_canaries_with_operator_audit")
    require((draft / "scope.yml").read_bytes() == initial_scope, "Rollout changed the administrator's server scope")
    require(mod_smoke.digest(artifact) == sha, "The tested universal JAR changed during the rollout")
    checks.append("scope_unchanged_and_all_three_real_processes_stopped_cleanly")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("platform", choices=tuple(PLATFORMS))
    parser.add_argument("--minecraft", help="Exact fixture Minecraft version (default: the checked-in platform pin)")
    parser.add_argument("--gradle", type=Path, help="Gradle launcher for Fabric and NeoForge, default: the wrapper")
    parser.add_argument("--gradle-user-home", type=Path, help="Gradle user home and optional already-cached Mojang bundle")
    parser.add_argument("--offline", action="store_true", help="Use pinned cached server JARs and run Gradle offline; NeoForge requires a previous successful mod smoke for its runtime")
    parser.add_argument("--rollout", action="store_true", help="Run two Paper backends through an isolated staged rollout instead")
    mod_smoke.add_artifact_arguments(parser)
    args = parser.parse_args()
    if args.rollout and args.platform != "paper":
        parser.error("The staged rollout scenario uses two Paper backends")
    if args.platform not in MODS and (args.artifact is not None or args.artifact_sha256 is not None):
        parser.error("A staged mod artifact requires a Fabric or NeoForge compatibility fixture")
    pins = read_json(ROOT / ".github/velocity-sync-fixtures.json")
    game = args.minecraft or pins["defaults"][args.platform]
    allowed = mod_smoke.smoke_games(ROOT, args.platform) if args.platform in MODS else pins[args.platform]
    if game not in allowed:
        reason = pins.get("unavailable", {}).get(args.platform, {}).get(game)
        if reason == "no_official_build":
            parser.error(f"No official {args.platform} build is published for Minecraft {game}; cannot run this combination.")
        parser.error(f"No {args.platform} fixture for Minecraft {game}; use one of: {', '.join(allowed)}")
    WORK.mkdir(parents=True, exist_ok=True)
    label = f"{args.platform}-rollout" if args.rollout else args.platform
    scratch = Path(tempfile.mkdtemp(prefix=f"{label}-{game}-", dir=WORK))
    report = {"platform": args.platform, "minecraft": game, "passed": False, "checks": []}
    print(f"Running Velocity + {PLATFORMS[args.platform]} {game} smoke: {scratch}", flush=True)
    try:
        (exercise_rollout if args.rollout else exercise)(args, pins, game, scratch, report)
        report["passed"] = True
    except BaseException as failure:
        report["failure"] = f"{type(failure).__name__}: {failure}"
        raise
    finally:
        write(scratch / "smoke-report.json", json.dumps(report, indent=2) + "\n")
    print(f"PASS: real Velocity + {PLATFORMS[args.platform]} {game}, {len(report['checks'])} checks ({scratch})", flush=True)


def handle_termination(signum, _frame) -> None:
    # Let CI cancellation unwind the server contexts before the harness exits.
    raise SystemExit(128 + signum)


if __name__ == "__main__":
    signal.signal(signal.SIGTERM, handle_termination)
    main()
