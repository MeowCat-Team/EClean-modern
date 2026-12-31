"""Build EClean's compact vanilla item-name index; never called by Gradle."""

import argparse
from concurrent.futures import ThreadPoolExecutor
import gzip
import hashlib
import io
import json
import os
from pathlib import Path
import re
from urllib.request import urlopen
from zipfile import ZipFile


VERSION = "26.4.1"
INDEX_ID = "36"
INDEX_SHA1 = "da4a23ffdc2e9251e3c2f374ea9ed7b8029a4f6c"
CLIENT_SHA1 = "c51ee711a01fe08367403248f57ab6be85b372ac"
ASSET_INDEX_URL = f"https://piston-meta.mojang.com/v1/packages/{INDEX_SHA1}/{INDEX_ID}.json"
OUTPUT = Path(__file__).resolve().parents[2] / "common/src/main/resources/eclean/trash-search"

LANGUAGE_PATH = re.compile(r"minecraft/lang/([a-z0-9]+(?:_[a-z0-9]+)*)\.json")
DISPLAY_KEY = re.compile(
    r"(?:item|block)\.minecraft\.[a-z0-9_]+"
    r"|item\.minecraft\.(?:potion|splash_potion|lingering_potion|tipped_arrow)\.effect\.[a-z0-9_]+"
)


def verified_bytes(path, sha1, url=None):
    if path.is_file():
        data = path.read_bytes()
        if hashlib.sha1(data).hexdigest() == sha1:
            return data
    if url is None:
        raise ValueError(f"Missing or unexpected bytes: {path} (expected SHA-1 {sha1})")
    with urlopen(url, timeout=30) as response:
        data = response.read()
    if hashlib.sha1(data).hexdigest() != sha1:
        raise ValueError(f"Unexpected bytes from {url} (expected SHA-1 {sha1})")
    return data


def gzip_names(names, display_keys):
    filtered = [names[key] if names.get(key, "").strip() else None for key in display_keys]
    data = json.dumps(filtered, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    result = io.BytesIO()
    with gzip.GzipFile(filename="", mode="wb", fileobj=result, mtime=0) as member:
        member.write(data)
    return result.getvalue()


def build_index(client_jar, asset_index, objects, download_missing):
    # Read only the embedded English language table from the already-local client JAR.
    with client_jar.open("rb") as source:
        if hashlib.file_digest(source, "sha1").hexdigest() != CLIENT_SHA1:
            raise ValueError(f"Not the pinned Mojang {VERSION} client JAR: {client_jar}")
        with ZipFile(source) as client:
            english = json.loads(client.read("assets/minecraft/lang/en_us.json"))
    display_keys = sorted(key for key in english if DISPLAY_KEY.fullmatch(key))

    manifest = json.loads(verified_bytes(asset_index, INDEX_SHA1, ASSET_INDEX_URL if download_missing else None))
    official_locales = {}
    for name, value in manifest["objects"].items():
        if match := LANGUAGE_PATH.fullmatch(name):
            official_locales[match[1]] = value["hash"]

    def compress_locale(locale):
        if locale == "en_us":
            translations = english
        else:
            digest = official_locales[locale]
            asset_path = f"{digest[:2]}/{digest}"
            url = f"https://resources.download.minecraft.net/{asset_path}" if download_missing else None
            translations = json.loads(verified_bytes(objects / asset_path, digest, url))
        return gzip_names(translations, display_keys)

    locales = sorted(official_locales.keys() | {"en_us"})
    members = bytearray()
    rows = []
    with ThreadPoolExecutor(max_workers=8 if download_missing else 1) as pool:
        for locale, member in zip(locales, pool.map(compress_locale, locales), strict=True):
            rows.append(f"{locale}\t{len(members)}\t{len(member)}\n")
            members.extend(member)
    return {
        "keys.txt": ("\n".join(display_keys) + "\n").encode("ascii"),
        "locales.tsv": "".join(rows).encode("ascii"),
        "names.bin": bytes(members),
    }, len(locales)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    gradle_home = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
    parser.add_argument("--loom-cache", type=Path, default=gradle_home / "caches/fabric-loom")
    parser.add_argument("--client-jar", type=Path, help="override the cached client JAR path")
    parser.add_argument("--asset-index", type=Path, help="override the cached asset index path")
    parser.add_argument("--objects-dir", type=Path, help="override the cached asset objects directory")
    parser.add_argument("--download-missing", action="store_true", help="fetch only the pinned asset index and language JSON from Mojang when missing")
    parser.add_argument("--check", action="store_true", help="verify existing output without writing it")
    args = parser.parse_args()
    files, count = build_index(
        args.client_jar or args.loom_cache / VERSION / "minecraft-client.jar",
        args.asset_index or args.loom_cache / "assets/indexes" / f"{VERSION}-{INDEX_ID}.json",
        args.objects_dir or args.loom_cache / "assets/objects",
        args.download_missing,
    )
    if not args.check:
        OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        path = OUTPUT / name
        if args.check:
            if path.read_bytes() != data:
                raise ValueError(f"Generated output differs: {path}")
        else:
            path.write_bytes(data)
    print(f"{count} locales, {sum(map(len, files.values())):,} indexed bytes")


if __name__ == "__main__":
    main()
