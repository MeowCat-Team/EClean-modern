"""Wire-level tests for the loopback Minecraft status probe."""

from contextlib import contextmanager
import importlib.util
import json
from pathlib import Path
import socket
import struct
import threading
import unittest
from unittest.mock import patch


SPEC = importlib.util.spec_from_file_location("minecraft_status", Path(__file__).with_name("minecraft-status.py"))
assert SPEC is not None and SPEC.loader is not None
status = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(status)


def length(size: int) -> bytes:
    # A separate fixture-side encoder, sufficient for the test messages below.
    digits = []
    while size > 127:
        size, digit = divmod(size, 128)
        digits.append(128 + digit)
    return bytes([*digits, size])


def packet(raw_json: bytes) -> bytes:
    data = b"\x00" + length(len(raw_json)) + raw_json
    return length(len(data)) + data


def good_status(text="fixture") -> dict:
    return {"version": {"name": "Velocity fixture", "protocol": 779},
            "players": {"online": 0, "max": 10}, "description": text}


def read_exact(conn, size: int) -> bytes:
    with conn.makefile("rb", buffering=0) as stream:
        result = bytearray()
        while len(result) < size:
            chunk = stream.read(size - len(result))
            if not chunk:
                raise AssertionError("Probe unexpectedly closed its connection")
            result.extend(chunk)
        return bytes(result)


class StatusProbeTests(unittest.TestCase):
    @contextmanager
    def server(self, reply):
        failures = []
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as listener:
            listener.bind(("127.0.0.1", 0))
            listener.listen(1)
            listener.settimeout(2)
            port = listener.getsockname()[1]

            def run():
                try:
                    conn, peer = listener.accept()
                    with conn:
                        self.assertEqual(peer[0], "127.0.0.1")
                        conn.settimeout(2)
                        # Protocol 778 (26.4), the IPv4 literal, then next state 1 and request 0.
                        expected = b"\x10\x00\x8a\x06\x09127.0.0.1" + struct.pack(">H", port) + b"\x01\x01\x00"
                        self.assertEqual(read_exact(conn, len(expected)), expected)
                        reply(conn)
                except Exception as error:
                    failures.append(error)

            worker = threading.Thread(target=run, daemon=True)
            worker.start()
            try:
                yield port
            finally:
                worker.join(3)
                self.assertFalse(worker.is_alive(), "The local status server did not stop")
                if failures:
                    raise failures[0]

    def test_wire_exchange_with_fragmented_response_and_different_advertised_protocol(self):
        rest = "EClean 测试 " * 13
        text = "EClean 测试 " + rest
        payload = good_status({"text": "EClean ", "extra": ["测试 ", {"text": rest}]})
        raw = packet(json.dumps(payload, ensure_ascii=False).encode("utf-8"))

        def reply(conn):
            for index in range(0, len(raw), 11):
                conn.sendall(raw[index:index + 11])
            ping = read_exact(conn, 10)
            self.assertEqual(ping[:2], b"\x09\x01")
            conn.sendall(ping)

        with self.server(reply) as port:
            self.assertEqual(status.probe_status(port, 778, description=text), payload)

    def test_rejects_invalid_lengths_packet_ids_and_varints(self):
        fixtures = {
            "zero frame size": (b"\x00", "packet length"),
            "oversize frame": (b"\x81\x80\x08", "packet length"),
            "varint exceeds positive signed range": (b"\xff\xff\xff\xff\x08", "VarInt"),
            "overlong varint": (b"\x81\x80\x80\x80\x80\x00", "VarInt"),
            "noncanonical varint": (b"\x81\x00", "VarInt"),
            "wrong packet id": (b"\x01\x01", "packet ID"),
            "short payload": (b"\x03\x00\x02", "EOF"),
            "trailing bytes after JSON": (b"\x05\x00\x02{}\x00", "JSON length"),
            "missing JSON length": (b"\x01\x00", "Truncated VarInt"),
        }
        for name, (raw, error) in fixtures.items():
            with self.subTest(name=name), self.server(lambda conn: conn.sendall(raw)) as port:
                with self.assertRaisesRegex(status.StatusError, error):
                    status.probe_status(port, 778)

    def test_rejects_invalid_json_fields(self):
        fixtures = (
            (b"\xff", "status JSON"),
            (b"[]", "must be an object"),
            (b'{"x":0,"x":1}', "status JSON"),
            (b'{"x":NaN}', "status JSON"),
            (json.dumps(good_status("🎮" * 16_384), ensure_ascii=False).encode(), "Java string length limit"),
            (json.dumps(good_status() | {"version": {"name": "fixture", "protocol": True}}).encode(), "version field"),
            (json.dumps(good_status() | {"players": {"max": 1, "online": -1}}).encode(), "players field"),
            (json.dumps(good_status({"text": "fixture", "extra": "no"})).encode(), "description extra"),
            (json.dumps(good_status(42)).encode(), "status description"),
            (json.dumps(good_status("other")).encode(), "Unexpected Minecraft status description"),
        )
        for raw, error in fixtures:
            with self.subTest(raw=raw), self.server(lambda conn: conn.sendall(packet(raw))) as port:
                with self.assertRaisesRegex(status.StatusError, error):
                    status.probe_status(port, 778, description="fixture")

    def test_rejects_wrong_extra_and_truncated_pongs(self):
        for mode, error in (("mismatch", "did not echo"), ("extra", "packet length"),
                            ("short", "did not echo"), ("wrong-id", "packet ID")):
            def reply(conn):
                conn.sendall(packet(json.dumps(good_status()).encode()))
                ping = read_exact(conn, 10)
                match mode:
                    case "mismatch":
                        conn.sendall(ping[:-1] + bytes([ping[-1] ^ 1]))
                    case "extra":
                        conn.sendall(b"\x0a" + ping[1:] + b"\x00")
                    case "short":
                        conn.sendall(b"\x08" + ping[1:-1])
                    case "wrong-id":
                        conn.sendall(b"\x09\x00" + ping[2:])

            with self.subTest(mode=mode), self.server(reply) as port:
                with self.assertRaisesRegex(status.StatusError, error):
                    status.probe_status(port, 778)

    def test_incomplete_response_has_a_deadline(self):
        def reply(conn):
            conn.sendall(b"\x80")
            self.assertEqual(conn.recv(1), b"")

        with patch.object(status, "_TIMEOUT", 0.25), self.server(reply) as port:
            with self.assertRaisesRegex(status.StatusError, "timed out|deadline exceeded"):
                status.probe_status(port, 778)

    def test_validates_arguments_before_opening_socket(self):
        for port, protocol, description in ((0, 778, None), (65536, 778, None), (True, 778, None),
                                            (25565, -1, None), (25565, 2**31, None), (25565, False, None),
                                            (25565, 778, 12)):
            with self.subTest(port=port, protocol=protocol, description=description):
                with patch.object(status.socket, "socket", side_effect=AssertionError("Socket opened")):
                    with self.assertRaises(ValueError):
                        status.probe_status(port, protocol, description=description)


if __name__ == "__main__":
    unittest.main()
