"""Offline tests for the one-time Modrinth beta.3 consolidation."""

from contextlib import redirect_stderr, redirect_stdout
from copy import deepcopy
from hashlib import sha512
from io import BytesIO, StringIO
import json
from pathlib import Path
import runpy
import sys
import unittest
from unittest.mock import patch
from urllib.error import HTTPError


code = runpy.run_path(str(Path(__file__).with_name("consolidate-beta3.py")))
ops = code["consolidate"].__globals__
Modrinth = code["Modrinth"]
Stop = code["Stop"]
SURVIVOR = code["SURVIVOR"]
REDUNDANT = code["REDUNDANT"]
TARGETS = code["TARGETS"]
PROJECT = code["PROJECT"]
BASE = code["BASE"]
PAYLOAD = code["PAYLOAD"]


def original(version_id, loader):
    return {
        "id": version_id, "project_id": PROJECT, "version_number": f"{BASE}+{loader}",
        "loaders": [loader], "status": "listed", "version_type": "beta", "game_versions": ["26.4"],
        "files": [{
            "filename": code["FILENAME"], "url": code["cdn_url"](version_id), "primary": True,
            "size": code["FILE_SIZE"], "hashes": {"sha512": code["SHA512"]},
        }],
    }


class FakeModrinth:
    def __init__(self):
        self.rows = {version_id: original(version_id, loader) for version_id, loader in TARGETS.items()}
        self.rows["FabriC26"] = original("FabriC26", "fabric")
        self.rows["NeoFor26"] = original("NeoFor26", "neoforge")
        self.rows["OldPaper"] = {**original("OldPaper", "paper"), "version_number": "0.3.4+paper"}
        self.calls = []
        self.patch_updates = PAYLOAD
        self.cdn_fails_on = None
        self.downloads = 0
        self.delete_fails_on = None
        self.delete_ignored = False

    def versions(self, *, public=False):
        self.calls.append(("list", public))
        return list(deepcopy(self.rows).values())

    def version(self, version_id, *, public=False, missing_ok=False):
        self.calls.append(("get", version_id, public, missing_ok))
        if version_id not in self.rows and not missing_ok:
            raise Stop("HTTP 404 (fake)")
        return deepcopy(self.rows.get(version_id))

    def patch_survivor(self):
        self.calls.append(("patch", SURVIVOR))
        self.rows[SURVIVOR].update(deepcopy(self.patch_updates))

    def check_survivor_download(self):
        self.calls.append(("cdn", SURVIVOR))
        self.downloads += 1
        if self.downloads == self.cdn_fails_on:
            raise Stop("Bad hash (fake)")

    def delete_redundant(self, version_id):
        self.calls.append(("delete", version_id))
        if version_id == self.delete_fails_on:
            raise Stop("HTTP 401 (fake)")
        if not self.delete_ignored:
            del self.rows[version_id]

    def writes(self):
        return [call for call in self.calls if call[0] in {"patch", "delete"}]


class ConsolidationTests(unittest.TestCase):
    def execute(self, api, *, apply=True):
        with redirect_stdout(StringIO()):
            code["consolidate"](api, apply=apply)

    def test_only_fixed_duplicates_deleted_after_public_metadata_list_and_download(self):
        api = FakeModrinth()
        untouched = {key: deepcopy(value) for key, value in api.rows.items() if key not in TARGETS}
        self.execute(api)
        self.assertEqual(api.writes(), [("patch", SURVIVOR), *(("delete", key) for key in REDUNDANT)])
        self.assertEqual({key: value for key, value in api.rows.items() if key != SURVIVOR}, untouched)
        first_delete = api.calls.index(("delete", next(iter(REDUNDANT))))
        for verification in [("get", SURVIVOR, True, False), ("cdn", SURVIVOR), ("list", True)]:
            self.assertLess(api.calls.index(verification), first_delete)
        self.assertEqual(api.downloads, 4)
        self.assertEqual(PAYLOAD["game_versions"], "1.21.5 1.21.6 1.21.7 1.21.8 1.21.9 1.21.10 1.21.11 26.1 26.1.1 26.1.2 26.2 26.3 26.4".split())
        self.assertIn("`26.1` is proxy status forwarding only", PAYLOAD["changelog"])

    def test_plan_never_writes_and_rerun_is_idempotent(self):
        api = FakeModrinth()
        self.execute(api, apply=False)
        self.assertEqual(api.writes(), [])
        self.execute(api)
        api.calls.clear()
        self.execute(api)
        self.assertEqual(api.writes(), [])
        self.assertLess(api.calls.index(("cdn", SURVIVOR)), api.calls.index(("get", next(iter(REDUNDANT)), False, True)))

    def test_missing_duplicate_is_fatal_before_survivor_is_established(self):
        api = FakeModrinth()
        del api.rows[next(iter(REDUNDANT))]
        with self.assertRaisesRegex(Stop, "404"):
            self.execute(api)
        self.assertEqual(api.writes(), [])

    def test_wrong_identity_and_payload_collisions_stop_before_any_write(self):
        for change in ({"project_id": "WrongPrj"}, {"status": "unlisted"}, {"version_type": "release"},
                       {"loaders": ["fabric"]}, {"version_number": "0.3.0+folia"}, {"files": []}):
            with self.subTest(change=change):
                api = FakeModrinth()
                api.rows[next(iter(REDUNDANT))].update(change)
                with self.assertRaises(Stop):
                    self.execute(api)
                self.assertEqual(api.writes(), [])
        api = FakeModrinth()
        api.rows["FabriC26"]["version_number"] = PAYLOAD["version_number"]
        with self.assertRaisesRegex(Stop, "already has"):
            self.execute(api)
        self.assertEqual(api.writes(), [])

    def test_failed_public_verification_prevents_next_delete(self):
        for failed_download, expected in [(1, []), (2, [("delete", next(iter(REDUNDANT)))])]:
            api = FakeModrinth()
            api.cdn_fails_on = failed_download
            with self.assertRaisesRegex(Stop, "Bad hash"):
                self.execute(api)
            self.assertEqual(api.writes(), [("patch", SURVIVOR), *expected])
        api = FakeModrinth()
        api.patch_updates = {**PAYLOAD, "game_versions": ["26.4"]}
        with self.assertRaisesRegex(Stop, "full expected Universal metadata"):
            self.execute(api)
        self.assertEqual(api.writes(), [("patch", SURVIVOR)])

    def test_delete_fails_closed_and_resumes_only_fixed_ids(self):
        api = FakeModrinth()
        first, second, third = REDUNDANT
        api.delete_fails_on = second
        with self.assertRaisesRegex(Stop, "401"):
            self.execute(api)
        self.assertEqual(api.writes(), [("patch", SURVIVOR), ("delete", first), ("delete", second)])
        api.delete_fails_on = None
        api.calls.clear()
        self.execute(api)
        self.assertEqual(api.writes(), [("delete", second), ("delete", third)])
        api = FakeModrinth()
        api.delete_ignored = True
        with self.assertRaisesRegex(Stop, "still accessible"):
            self.execute(api)
        self.assertEqual(api.writes(), [("patch", SURVIVOR), ("delete", first)])


class Response(BytesIO):
    def __init__(self, status, data=b""):
        super().__init__(data)
        self.status = status


class TransportTests(unittest.TestCase):
    def test_pinned_writes_and_cdn_never_has_authorization(self):
        client = Modrinth("offline-token")
        blob = b"offline jar"
        requests = []

        def open_request(request, timeout):
            requests.append(request)
            if request.full_url == code["cdn_url"](SURVIVOR):
                return Response(200, blob)
            return Response(204) if request.method != "GET" else Response(200, b"{}")

        with patch.object(client.opener, "open", side_effect=open_request), patch.dict(ops, FILE_SIZE=len(blob), SHA512=sha512(blob).hexdigest()):
            client.patch_survivor()
            client.version(SURVIVOR, public=True)
            client.check_survivor_download()
            with self.assertRaisesRegex(Stop, "non-redundant"):
                client.delete_redundant(SURVIVOR)
        self.assertEqual(len(requests), 3)
        self.assertEqual(requests[0].full_url, f"{code['API']}/version/{SURVIVOR}")
        self.assertEqual(requests[0].get_header("Authorization"), "offline-token")
        self.assertEqual(json.loads(requests[0].data), PAYLOAD)
        self.assertFalse(requests[1].has_header("Authorization"))
        self.assertFalse(requests[2].has_header("Authorization"))

    def test_404_is_not_allowed_for_survivor_and_other_codes_are_not_suppressed(self):
        client = Modrinth("offline-token")
        for status in (302, 401, 500):
            with patch.object(client.opener, "open", side_effect=HTTPError("unused", status, "offline-token", {}, None)):
                with self.assertRaisesRegex(Stop, f"HTTP {status}$"):
                    client.version(next(iter(REDUNDANT)), missing_ok=True)
        with patch.object(client.opener, "open", side_effect=HTTPError("unused", 404, "offline-token", {}, None)):
            self.assertIsNone(client.version(next(iter(REDUNDANT)), missing_ok=True))
            with self.assertRaisesRegex(Stop, "HTTP 404$"):
                client.version(SURVIVOR, missing_ok=True)
        self.assertIsNone(code["NoRedirects"]().redirect_request())

    def test_direct_and_list_gets_bypass_edge_cache_without_rewriting_targets(self):
        client = Modrinth("offline-token")
        with patch.object(client.opener, "open", side_effect=lambda *args, **kwargs: Response(200, b"{}")) as opener:
            client.version(SURVIVOR)
            client.version(SURVIVOR, public=True)
            client.versions()
            client.versions(public=True)
        urls = [call.args[0].full_url for call in opener.call_args_list]
        self.assertEqual(len(set(urls)), 4)
        for url in urls[:2]:
            self.assertRegex(url, rf"/version/{SURVIVOR}\?_eclean_check=[a-f0-9]{{32}}$")
        for url in urls[2:]:
            self.assertRegex(url, rf"/project/{PROJECT}/version\?include_changelog=false&_eclean_check=[a-f0-9]{{32}}$")

    def test_confirmation_is_exact_and_checked_before_network(self):
        with patch.object(sys, "argv", ["consolidate-beta3.py", "--apply"]), patch.dict(ops, Modrinth=None):
            with patch.dict("os.environ", {"CONFIRMATION": "consolidate-beta-3", "MODRINTH_TOKEN": "offline-token"}, clear=True):
                with redirect_stderr(StringIO()) as output:
                    self.assertEqual(code["main"](), 1)
                self.assertIn("exact confirmation phrase", output.getvalue())
                self.assertNotIn("offline-token", output.getvalue())


if __name__ == "__main__":
    unittest.main()
