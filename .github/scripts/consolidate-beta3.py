"""One-time consolidation of the four listed EClean beta.3 plugin versions."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
from urllib.error import HTTPError, URLError
from urllib.request import HTTPRedirectHandler, Request, build_opener
from uuid import uuid4


PROJECT = "VW7EmMIj"
API = "https://api.modrinth.com/v2"
CDN = f"https://cdn.modrinth.com/data/{PROJECT}/versions"
USER_AGENT = "EClean-Modern/consolidate-beta3 (https://github.com/MeowCat-Team/EClean-modern)"
CONFIRM = "CONSOLIDATE-BETA-3"
BASE = "0.4.0-beta.3"
SURVIVOR = "cTsCjL1I"
REDUNDANT = {"Tw9T3Zdu": "folia", "H07swH16": "purpur", "NjwqtGyy": "velocity"}
TARGETS = {SURVIVOR: "paper", **REDUNDANT}
FILENAME = "EClean-Modern-0.4.0-beta.3-universal.jar"
FILE_SIZE = 7129711
SHA512 = "50e58ad775c5fb854dea6a178462b4012bf1487944e477a540fc7ccc64a76c059159dbeee7d8c744d7663f2b251aa0d3fd27c888d1e933e0c01c6a59efd9ec94"
PAYLOAD = {
    "version_number": f"{BASE}+universal",
    "name": f"{BASE} Universal · Minecraft 1.21.5–26.4",
    "loaders": list(TARGETS.values()),
    "game_versions": "1.21.5 1.21.6 1.21.7 1.21.8 1.21.9 1.21.10 1.21.11 26.1 26.1.1 26.1.2 26.2 26.3 26.4".split(),
    "changelog": (
        "**Universal JAR · Minecraft 1.21.5–26.4**\n\n"
        "- Use the same Java 25 plugin JAR on Paper, Folia, and Purpur backends and on Velocity 4.4.2. "
        "All 30 available official server combinations passed live status forwarding and configuration sync checks.\n"
        "- This Modrinth row combines Minecraft filters across platforms; it does not certify every loader/version pair. "
        "Official builds are unavailable for Paper `26.1`; Folia `1.21.7`, `1.21.9`, `1.21.10`, `26.1`, `26.1.1`, "
        "and `26.4`; and Purpur `26.1` and `26.1.1`.\n"
        "- **Minecraft `26.1` is proxy status forwarding only** (from a vanilla server via Velocity). "
        "There is no exact official Minecraft `26.1` Paper, Folia, or Purpur backend build that can load EClean.\n"
        "- Fabric and NeoForge remain separate downloads for their exact Minecraft versions."
    ),
}


class Stop(Exception):
    """A safe-to-log failure, without headers, raw response content, or credentials."""


class NoRedirects(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def cdn_url(version_id: str) -> str:
    return f"{CDN}/{version_id}/{FILENAME}"


class Modrinth:
    def __init__(self, token: str | None = None):
        self.token = token
        self.opener = build_opener(NoRedirects())

    def _api(self, method, path, *, public=False, payload=None, missing_ok=False):
        headers = {"User-Agent": USER_AGENT, "Accept": "application/json", "Cache-Control": "no-cache"}
        if self.token and not public:
            headers["Authorization"] = self.token
        if method != "GET" and "Authorization" not in headers:
            raise Stop("An authenticated Modrinth token is required to apply changes")
        body = None
        if payload is not None:
            headers["Content-Type"] = "application/json"
            body = json.dumps(payload).encode("utf-8")
        label = f"Modrinth {method} {path.split('?')[0]}"
        try:
            request = Request(API + path, data=body, headers=headers, method=method)
            with self.opener.open(request, timeout=25) as response:
                if response.status != (200 if method == "GET" else 204):
                    raise Stop(f"{label}: unexpected HTTP {response.status}")
                if method != "GET":
                    return True
                data = json.load(response)
                if data is None:
                    raise Stop(f"{label}: unexpected JSON null")
                return data
        except HTTPError as exc:
            exc.close()
            if exc.code == 404 and missing_ok:
                return None
            raise Stop(f"{label}: HTTP {exc.code}") from None
        except (URLError, TimeoutError, OSError):
            raise Stop(f"{label}: network failure") from None
        except (ValueError, UnicodeError):
            raise Stop(f"{label}: invalid response") from None

    def versions(self, *, public=False):
        # Project-list GETs can be cached at the edge. The extra query key does not filter the list.
        return self._api("GET", f"/project/{PROJECT}/version?include_changelog=false&_eclean_check={uuid4().hex}", public=public)

    def version(self, version_id, *, public=False, missing_ok=False):
        if version_id not in TARGETS:
            raise Stop("Refusing to fetch a non-target version by ID")
        return self._api(
            "GET", f"/version/{version_id}?_eclean_check={uuid4().hex}",
            public=public, missing_ok=missing_ok and version_id in REDUNDANT,
        )

    def patch_survivor(self):
        self._api("PATCH", f"/version/{SURVIVOR}", payload=PAYLOAD)

    def delete_redundant(self, version_id):
        if version_id not in REDUNDANT:
            raise Stop("Refusing to delete a non-redundant version")
        self._api("DELETE", f"/version/{version_id}", missing_ok=True)

    def check_survivor_download(self):
        # Only the pinned public URL is used; neither API response URLs nor credentials are forwarded.
        request = Request(cdn_url(SURVIVOR), headers={"User-Agent": USER_AGENT})
        try:
            sha = hashlib.sha512()
            size = 0
            with self.opener.open(request, timeout=25) as response:
                if response.status != 200:
                    raise Stop(f"Survivor download: unexpected HTTP {response.status}")
                while chunk := response.read(128 * 1024):
                    size += len(chunk)
                    if size > FILE_SIZE:
                        raise Stop("Survivor download exceeds its pinned size")
                    sha.update(chunk)
            if size != FILE_SIZE or sha.hexdigest() != SHA512:
                raise Stop("Survivor download does not match the pinned size and SHA-512")
        except HTTPError as exc:
            exc.close()
            raise Stop(f"Survivor download: HTTP {exc.code}") from None
        except (URLError, TimeoutError, OSError):
            raise Stop("Survivor download: network failure") from None


def same_items(value, expected):
    return (
        isinstance(value, list)
        and len(value) == len(expected)
        and all(isinstance(item, str) for item in value)
        and set(value) == set(expected)
    )


def verify_version(row, version_id, *, universal=False, full=True):
    loader = TARGETS[version_id]
    number = PAYLOAD["version_number"] if universal else f"{BASE}+{loader}"
    loaders = PAYLOAD["loaders"] if universal else [loader]
    if (
        not isinstance(row, dict)
        or row.get("id") != version_id
        or row.get("project_id") != PROJECT
        or row.get("version_number") != number
        or row.get("version_type") != "beta"
        or row.get("status") != "listed"
        or not same_items(row.get("loaders"), loaders)
    ):
        raise Stop(f"Version {version_id} did not match its expected project, version number, channel, status, or loaders")

    files = row.get("files")
    if not isinstance(files, list) or len(files) != 1 or not isinstance(files[0], dict):
        raise Stop(f"Version {version_id} did not have exactly one file")
    file = files[0]
    hashes = file.get("hashes")
    if (
        file.get("filename") != FILENAME
        or file.get("url") != cdn_url(version_id)
        or file.get("size") != FILE_SIZE
        or file.get("primary") is not True
        or not isinstance(hashes, dict)
        or hashes.get("sha512") != SHA512
    ):
        raise Stop(f"Version {version_id} did not match its pinned file")

    if universal and (
        row.get("name") != PAYLOAD["name"]
        or not same_items(row.get("game_versions"), PAYLOAD["game_versions"])
        or (full and row.get("changelog") != PAYLOAD["changelog"])
    ):
        raise Stop(f"Survivor {version_id} does not have the full expected Universal metadata")


def check_list(rows):
    if not isinstance(rows, list):
        raise Stop("The project version list is not an array")
    indexed = {}
    for row in rows:
        if not isinstance(row, dict) or row.get("project_id") != PROJECT:
            raise Stop("The project version list contains an unexpected response shape or project")
        version_id, number, loaders = row.get("id"), row.get("version_number"), row.get("loaders")
        if (
            not isinstance(version_id, str) or not re.fullmatch(r"[A-Za-z0-9]{8}", version_id) or version_id in indexed
            or not isinstance(number, str) or not isinstance(loaders, list) or any(not isinstance(item, str) for item in loaders)
        ):
            raise Stop("The project version list contains an invalid or duplicate entry")
        if version_id != SURVIVOR and number == PAYLOAD["version_number"]:
            raise Stop(f"Another version ({version_id}) already has the intended Universal version number")
        if version_id not in TARGETS and (number == BASE or number.startswith(f"{BASE}+")) and set(loaders) & set(TARGETS.values()):
            raise Stop(f"Unexpected beta.3 plugin row {version_id}; refusing consolidation")
        indexed[version_id] = row
    return indexed


def verify_public_survivor(api):
    verify_version(api.version(SURVIVOR, public=True), SURVIVOR, universal=True)
    api.check_survivor_download()


def consolidate(api, *, apply=False):
    rows = check_list(api.versions())
    original = api.version(SURVIVOR)
    universal = isinstance(original, dict) and original.get("version_number") == PAYLOAD["version_number"]
    verify_version(original, SURVIVOR, universal=universal)
    verify_version(rows.get(SURVIVOR), SURVIVOR, universal=universal, full=False)
    if universal:
        verify_public_survivor(api)

    existing = []
    for version_id in REDUNDANT:
        current = api.version(version_id, missing_ok=universal)
        if current is None and universal and version_id not in rows:
            continue
        verify_version(current, version_id)
        verify_version(rows.get(version_id), version_id)
        existing.append(version_id)

    if not apply:
        print(f"Read-only plan. {'Keep' if universal else 'Patch'} {SURVIVOR}; redundant rows: {', '.join(existing) or 'none'}.")
        return

    if not universal:
        api.patch_survivor()
        print(f"Patched {SURVIVOR}; verifying its public metadata and download before any deletion.")
        verify_public_survivor(api)

    published = check_list(api.versions(public=True))
    verify_version(published.get(SURVIVOR), SURVIVOR, universal=True, full=False)
    for version_id in existing:
        # Read the target again directly immediately before deleting. Never infer a DELETE target from a list or hash.
        current = api.version(version_id, missing_ok=True)
        if current is not None:
            verify_version(current, version_id)
            api.delete_redundant(version_id)
        if api.version(version_id, missing_ok=True) is not None or api.version(version_id, public=True, missing_ok=True) is not None:
            raise Stop(f"Redundant version {version_id} is still accessible; no further versions were deleted")
        verify_public_survivor(api)
        print(f"Verified {version_id} is absent and {SURVIVOR} remains publicly downloadable.")

    final = check_list(api.versions(public=True))
    verify_version(final.get(SURVIVOR), SURVIVOR, universal=True, full=False)
    if set(REDUNDANT) & final.keys():
        raise Stop("The public project version list still contains redundant IDs; recheck before rerunning")
    print(f"Verified exactly one beta.3 plugin row: {SURVIVOR}, {PAYLOAD['version_number']}.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="Apply only with the exact workflow confirmation and a Modrinth token")
    args = parser.parse_args()
    token = None
    try:
        if args.apply:
            if os.environ.get("CONFIRMATION") != CONFIRM:
                raise Stop(f"Apply requires the exact confirmation phrase {CONFIRM}")
            token = os.environ.get("MODRINTH_TOKEN")
            if not token or not re.fullmatch(r"[\x21-\x7e]+", token):
                raise Stop("A valid non-empty MODRINTH_TOKEN environment variable is required")
        consolidate(Modrinth(token), apply=args.apply)
    except Stop as exc:
        print(f"Consolidation stopped: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
