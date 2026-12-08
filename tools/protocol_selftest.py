#!/usr/bin/env python3
"""Offline protocol framing checks for cyberDEX; Android runtime remains Java."""
import io
import struct
import unittest

MAGIC = 0x43584458
PING = 0x50494E47
PONG = 0x504F4E47
MAX_PACKET = 8_100_000

def frame_packet(counter: int, encrypted: bytes) -> bytes:
    if counter < 0 or not 16 <= len(encrypted) <= MAX_PACKET:
        raise ValueError("invalid encrypted packet")
    return struct.pack(">Iq", len(encrypted), counter) + encrypted

def parse_packet(stream: io.BytesIO, expected_counter: int) -> bytes:
    size = struct.unpack(">I", stream.read(4))[0]
    if not 16 <= size <= MAX_PACKET:
        raise ValueError("invalid packet size")
    counter = struct.unpack(">q", stream.read(8))[0]
    if counter != expected_counter:
        raise ValueError("sequence mismatch")
    payload = stream.read(size)
    if len(payload) != size:
        raise EOFError("truncated packet")
    return payload

class ProtocolTests(unittest.TestCase):
    def test_packet_round_trip(self):
        payload = bytes(range(64))
        self.assertEqual(parse_packet(io.BytesIO(frame_packet(7, payload)), 7), payload)

    def test_sequence_replay_rejected(self):
        packet = io.BytesIO(frame_packet(4, b"x" * 16))
        with self.assertRaisesRegex(ValueError, "sequence"):
            parse_packet(packet, 5)

    def test_truncated_packet_rejected(self):
        with self.assertRaises(EOFError):
            parse_packet(io.BytesIO(struct.pack(">Iq", 32, 0) + b"short"), 0)

    def test_oversize_rejected(self):
        with self.assertRaises(ValueError):
            frame_packet(0, b"x" * (MAX_PACKET + 1))

if __name__ == "__main__":
    unittest.main(verbosity=2)
