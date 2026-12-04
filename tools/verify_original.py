#!/usr/bin/env python3
"""Check the exact reference resource structure, without rewriting the files."""
from pathlib import Path
import struct
from collections import Counter

root = Path(__file__).resolve().parents[1] / ".upstream/res/Nokia3510i_ref/jar"
ids = set()
for i, expected in enumerate((2,9,16,5), 1):
    b = (root / f"0{i}.data").read_bytes()
    count, = struct.unpack_from("<H", b)
    assert count == expected
    end = 2 + count * 12
    for j in range(count):
        name, offset, size = struct.unpack_from("<4sII", b, 2+j*12)
        assert name not in ids and offset == end and size > 0
        end = offset + size
        assert end <= len(b)
        ids.add(name)
    assert end == len(b)
assert len(ids) == 32
assert {b"PLAY",b"SHOO",b"FONT",b"APLA",b"ASHO",b"ASLA",b"DROB",b"DTIT",b"MNIN",b"CURS",b"TILE",b"ANI1",b"ANI2"} <= ids
tiles = (root / "tid4.dat16").read_bytes()
offset = 1 + 2 * tiles[0]
count, colors = tiles[offset:offset+2]
assert (count, colors) == (104, 15)
assert len(tiles) == offset + 2 + 3*colors + 128*count
assert all(index < count for index in tiles[1:offset:2])
assert all((v & 15) < colors and (v >> 4) < colors for v in tiles[offset+2+3*colors:])
m = (root / "map1.map").read_bytes()
w,h = m[:2]
assert (w,h) == (25,25)
pos = 2 + w*h
assert max(m[2:pos]) < count
n = m[pos]; pos += 1
assert n == 27
params = {0:5,1:1,4:1,5:8,6:7,7:1,8:0,10:1,11:3,12:5,14:3,15:1}
types = Counter()
for _ in range(n):
    assert pos+5 <= len(m)
    typ = m[pos]
    pos += 5
    types[typ] += 1
    length = 1 + m[pos] if typ == 9 else params[typ]
    pos += length
    assert pos <= len(m)
assert pos == len(m)
assert types == {0:1,1:3,4:3,5:3,6:2,7:1,8:1,9:2,10:4,11:4,15:3}
print(f"PASS: {len(ids)} resource entries; {count} tiles; {w}x{h} map; {n} objects; complete consumption")

# The authors' WAV is an alternate rendering of the identical Nokia ringtone.
import wave
sounds = root.parents[2] / 'data/Nokia3510i/sounds'
# root = upstream/res/Nokia3510i_ref/jar; parents[2] is upstream.
assert (root / 'sound.nokia').read_bytes() == (sounds / 'theme1.nokia').read_bytes()
assert bytes.fromhex((sounds / 'theme1.noktxt').read_text().strip()) == (root / 'sound.nokia').read_bytes()
with wave.open(str(sounds / 'theme1.wav'), 'rb') as audio:
    assert audio.getnchannels() == 2 and audio.getsampwidth() == 2
    assert audio.getframerate() == 11025
    assert 1.94 <= audio.getnframes() / audio.getframerate() <= 1.96
    pcm = audio.readframes(audio.getnframes())
    assert len(pcm) == audio.getnframes() * 4 and any(pcm)
print('PASS: identical Nokia ringtone, author WAV format and duration')
