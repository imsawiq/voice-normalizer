"""Draws Voice Normalizer's pixel icons with nothing but the standard library.

    python tools/make_icons.py

The 16 px button sits in Simple Voice Chat's menu next to its own buttons and
the voice changer's, so it uses the same pixel microphone and palette. The
mod icon (assets/voice-normalizer/icon.png) is exported from the Figma file:
frame "Voice Normalizer E (SVC + Plasmo)", 256 px.
"""
import struct
import sys
import zlib
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/voice-normalizer"

PALETTE = {
    ".": (0, 0, 0, 0),
    "W": (255, 255, 255, 255),  # outline
    "D": (66, 66, 72, 255),  # capsule mesh, dark
    "E": (81, 81, 81, 255),  # capsule mesh, light
    "G": (36, 36, 39, 255),  # holder
    "H": (28, 25, 32, 255),  # holder shadow
    "O": (241, 156, 18, 255),  # "=": voices brought to one level
    "P": (220, 62, 125, 255),  # uneven bars: loudness coming in
    "B": (52, 114, 211, 255),  # even bars: loudness going out
}

# The same drawing on a light background, where the outline turns dark.
LIGHT_PALETTE = dict(PALETTE, W=(28, 25, 32, 255), G=(255, 255, 255, 255), H=(255, 255, 255, 255))

BUTTON = [
    "..P...WWWW......",
    "..P..WDEDEW..B.B",
    "..P.WDEDEDDW.B.B",
    "P.P.WEOOOODW.B.B",
    "P.P.WDEDEDDW.B.B",
    "....WEOOOODW....",
    "..WWWDEDEDDWWW..",
    "..WGWEDEDEDWGW..",
    "..WGWDEDEDDWGW..",
    "..WGGWDDDDWGHW..",
    "...WHGWWWWGHW...",
    "....WHGGGHHW....",
    ".....WWGHWW.....",
    ".....WWGHWW.....",
    "....WGGGHHHW....",
    "....WWWWWWWW....",
]


def write_png(path, pixels):
    """pixels: rows of (r, g, b, a) tuples."""
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for rgba in row:
            raw += bytes(rgba)

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    width, height = len(pixels[0]), len(pixels)
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def paint(grid, palette, scale=1, margin=0, background=(0, 0, 0, 0)):
    size = len(grid) * scale + 2 * margin
    pixels = [[background] * size for _ in range(size)]
    for row_index, row in enumerate(grid):
        for column_index, symbol in enumerate(row):
            if symbol == ".":
                continue
            for dy in range(scale):
                for dx in range(scale):
                    pixels[margin + row_index * scale + dy][margin + column_index * scale + dx] = palette[symbol]
    return pixels


if __name__ == "__main__":
    assert len(BUTTON) == 16 and all(len(row) == 16 for row in BUTTON)
    write_png(ASSETS / "textures/icons/normalizer.png", paint(BUTTON, PALETTE))
    print("button icon written to", ASSETS / "textures/icons/normalizer.png")
    if len(sys.argv) > 1:
        # A big pixel-art version for trying as the mod icon.
        out = Path(sys.argv[1])
        write_png(out, paint(BUTTON, LIGHT_PALETTE, scale=13, margin=24, background=(255, 255, 255, 255)))
        print("pixel avatar written to", out)
