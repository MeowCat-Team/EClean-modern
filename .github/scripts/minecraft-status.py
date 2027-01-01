"""Bounded Minecraft Java status/pong probe for local test fixtures, not a login test."""

from __future__ import annotations

from collections.abc import Callable
import io
import json
import secrets
import socket
import struct
import time


_HOST = "127.0.0.1"
_TIMEOUT = 3.0
_MAX_JAVA_CHARS = 32_767
_MAX_JSON_BYTES = 3 * _MAX_JAVA_CHARS
_MAX_FRAME = 1 + 3 + _MAX_JSON_BYTES  # Packet ID, embedded string length VarInt, string.
_MAX_INT = 2**31 - 1


class StatusError(RuntimeError):
    """The local fixture did not complete a valid Minecraft status exchange."""


def _varint(value: int) -> bytes:
    out = bytearray()
    while value >= 0x80:
        out.append((value & 0x7f) | 0x80)
        value >>= 7
    out.append(value)
    return bytes(out)


def _read_varint(read: Callable[[int], bytes]) -> int:
    value = 0
    for shift in range(0, 32, 7):
        raw = read(1)
        if not raw:
            raise StatusError("Truncated VarInt")
        byte = raw[0]
        if shift == 28 and byte > 7:
            raise StatusError("Out-of-range VarInt")
        value |= (byte & 0x7f) << shift
        if not byte & 0x80:
            if shift and byte == 0:
                raise StatusError("Non-canonical VarInt")
            return value
    raise StatusError("Out-of-range VarInt")


def _frame(payload: bytes) -> bytes:
    return _varint(len(payload)) + payload


def _receive(read: Callable[[int], bytes], maximum: int, packet_id: int) -> io.BytesIO:
    size = _read_varint(read)
    if not 1 <= size <= maximum:
        raise StatusError("Invalid Minecraft status packet length")
    packet = io.BytesIO(read(size))
    if _read_varint(packet.read) != packet_id:
        raise StatusError("Unexpected Minecraft status packet ID")
    return packet


def _unique_fields(pairs: list[tuple[str, object]]) -> dict:
    fields: dict = {}
    for key, value in pairs:
        if key in fields:
            raise ValueError("Duplicate JSON field")
        fields[key] = value
    return fields


def _reject_constant(value: str) -> None:
    raise ValueError(f"Non-JSON constant {value}")


def _text(component: object, depth: int = 0) -> str | None:
    if depth > 32:
        raise StatusError("Minecraft status description is nested too deeply")
    if isinstance(component, str):
        return component
    if isinstance(component, list) and component:
        parts = [_text(child, depth + 1) for child in component]
    elif isinstance(component, dict):
        extra = component.get("extra", [])
        if not isinstance(extra, list):
            raise StatusError("Invalid Minecraft status description extra field")
        if "text" in component:
            text = component["text"]
            if not isinstance(text, str):
                raise StatusError("Invalid Minecraft status description text field")
        elif any(key in component for key in ("translate", "keybind", "score", "selector", "nbt")):
            # The rendered text of a non-literal component depends on the client.
            text = None
        else:
            raise StatusError("Invalid Minecraft status description component")
        parts = [text, *(_text(child, depth + 1) for child in extra)]
    else:
        raise StatusError("Invalid Minecraft status description")
    return None if None in parts else "".join(part for part in parts if part is not None)


def _status_json(packet: io.BytesIO, description: str | None) -> dict:
    size = _read_varint(packet.read)
    if not 1 <= size <= _MAX_JSON_BYTES or size != len(packet.getbuffer()) - packet.tell():
        raise StatusError("Invalid Minecraft status JSON length")
    try:
        raw = packet.read(size).decode("utf-8")
        if len(raw.encode("utf-16-le")) // 2 > _MAX_JAVA_CHARS:
            raise StatusError("Minecraft status JSON exceeds the Java string length limit")
        status = json.loads(raw, object_pairs_hook=_unique_fields, parse_constant=_reject_constant)
    except (ValueError, RecursionError) as error:
        raise StatusError("Invalid Minecraft status JSON") from error
    if not isinstance(status, dict):
        raise StatusError("Minecraft status JSON must be an object")
    version = status.get("version")
    if (not isinstance(version, dict) or not isinstance(version.get("name"), str) or not version["name"]
            or type(version.get("protocol")) is not int or not -_MAX_INT - 1 <= version["protocol"] <= _MAX_INT):
        raise StatusError("Invalid Minecraft status version field")
    if "players" in status:
        players = status["players"]
        if not isinstance(players, dict) or any(
            type(players.get(key)) is not int or not 0 <= players[key] <= _MAX_INT for key in ("online", "max")
        ):
            raise StatusError("Invalid Minecraft status players field")
    actual = _text(status.get("description"))
    if description is not None and actual != description:
        raise StatusError("Unexpected Minecraft status description")
    return status


def probe_status(port: int, protocol: int, *, description: str | None = None) -> dict:
    """Return the fixture's status after a matching pong, or raise StatusError.

    Uses one time budget for the entire exchange, targeting only IPv4 loopback.
    When given, ``description`` must match the status description's plain text.
    The server's advertised protocol need not equal the requested protocol.
    """
    if type(port) is not int or not 1 <= port <= 65535:
        raise ValueError("port must be an integer in [1, 65535]")
    if type(protocol) is not int or not 0 <= protocol <= _MAX_INT:
        raise ValueError("protocol must be a non-negative Java int")
    if description is not None and not isinstance(description, str):
        raise ValueError("description must be a string or None")

    host = _HOST.encode("ascii")
    handshake = b"\x00" + _varint(protocol) + _varint(len(host)) + host + struct.pack(">H", port) + b"\x01"
    deadline = time.monotonic() + _TIMEOUT
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as client:
            def with_budget() -> None:
                left = deadline - time.monotonic()
                if left <= 0:
                    raise TimeoutError("status deadline exceeded")
                client.settimeout(left)

            def read(size: int) -> bytes:
                data = bytearray()
                while len(data) < size:
                    with_budget()
                    chunk = client.recv(size - len(data))
                    if not chunk:
                        raise StatusError("Unexpected EOF during Minecraft status exchange")
                    data.extend(chunk)
                return bytes(data)

            with_budget()
            client.connect((_HOST, port))
            with_budget()
            client.sendall(_frame(handshake) + b"\x01\x00")  # Empty status request (packet ID 0).
            status = _status_json(_receive(read, _MAX_FRAME, 0), description)
            nonce = secrets.token_bytes(8)
            with_budget()
            client.sendall(_frame(b"\x01" + nonce))
            if _receive(read, 9, 1).read() != nonce:
                raise StatusError("Minecraft status pong did not echo the ping payload")
            return status
    except OSError as error:
        raise StatusError(f"Minecraft status exchange failed at {_HOST}:{port}: {error}") from error
