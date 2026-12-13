"""Regenerate the 256 unicode pages + glyph_sizes.bin from GNU Unifont 17 (the data shipped by MC 26.3).

Inputs (override with env vars):
  MC263_CLIENT   Minecraft 26.3 client.jar      default: ../data/client263.jar
  UNIFONT_ZIP    unifont.zip from the 26.3 asset index (1.5 MB)
                                                default: ../data/unifont263.zip
  UNICODE_DATA   UnicodeData.txt 17.0.0         default: ../data/UnicodeData-17.0.0.txt
Outputs (default ../work):
  textures/font/unicode_page_XX.png  (256 x 256, 16x16 cells)
  glyph_sizes.bin                    (65536 bytes)

Sizing rules, chosen so 1.7.10 / LFP render the glyphs the same way the vanilla data did:
  * glyph pixels unchanged vs 1.7.10  -> keep 1.7.10's byte
  * 16 px wide, East Asian Width W/F  -> 0x0F (full cell, advance 9)
  * otherwise                         -> tight ink box
  * glyph has no ink but 1.7.10 had a byte (spaces) -> keep it
  * codepoints 1.7.10 had but Unifont 17 dropped    -> copied back from the vanilla page
"""
import os
import zipfile
import io
import hashlib
import unicodedata
from pathlib import Path

from PIL import Image

ROOT = Path(os.environ.get("LFP_MODERN_ROOT", Path(__file__).resolve().parent.parent))
CLIENT = Path(os.environ.get("MC263_CLIENT", ROOT / "data" / "client263.jar"))
UNIFONT = Path(os.environ.get("UNIFONT_ZIP", ROOT / "data" / "unifont263.zip"))
UNICODE_DATA = Path(os.environ.get("UNICODE_DATA", ROOT / "data" / "UnicodeData-17.0.0.txt"))
OUT = Path(os.environ.get("OUT", ROOT / "work"))
OUT.mkdir(parents=True, exist_ok=True)

# ---- assigned codepoints (Unicode 17.0) -------------------------------------
assigned = set()
prev = None
for line in UNICODE_DATA.read_text(encoding="utf-8").splitlines():
    f = line.split(";")
    cp = int(f[0], 16)
    if f[1].endswith("First>"):
        prev = cp
    elif f[1].endswith("Last>"):
        assigned.update(range(prev, cp + 1))
        prev = None
    else:
        assigned.add(cp)
assigned = {c for c in assigned if c <= 0xFFFF}
print("assigned BMP:", len(assigned))

client = zipfile.ZipFile(CLIENT)
uni = zipfile.ZipFile(UNIFONT)
PAGES = {n.split("/")[-1] for n in client.namelist() if "textures/font/unicode_page_" in n}

hexdata = {}
for line in uni.read("unifont_all_no_pua-17.0.01.hex").decode("ascii", "replace").splitlines():
    if not line.strip():
        continue
    cp_s, bm = line.strip().split(":")
    cp = int(cp_s, 16)
    if cp <= 0xFFFF and cp in assigned:
        hexdata[cp] = bm
print("unifont BMP (assigned):", len(hexdata))

gs = client.read("assets/minecraft/font/glyph_sizes.bin")
_pages = {}


def page_pixels(p):
    if p not in _pages:
        img = Image.open(io.BytesIO(
            client.read("assets/minecraft/textures/font/unicode_page_%02x.png" % p))).convert("RGBA")
        _pages[p] = img.load()
    return _pages[p]


def rows_of(bm):
    w = len(bm) // 4
    return [[(int(bm[y * (w // 4):(y + 1) * (w // 4)], 16) >> (w - 1 - x)) & 1 for x in range(w)]
            for y in range(16)], w


pages = [Image.new("RGBA", (256, 256), (0, 0, 0, 0)) for _ in range(256)]
pxs = [p.load() for p in pages]
sizes = bytearray(65536)
stats = {"keep": 0, "full": 0, "tight": 0, "blank": 0, "changed": 0}

for cp, bm in hexdata.items():
    rows, w = rows_of(bm)
    col, row = cp % 16, (cp >> 4) % 16
    left = right = None
    for y in range(16):
        for x in range(w):
            if rows[y][x]:
                pxs[cp >> 8][col * 16 + x, row * 16 + y] = (255, 255, 255, 255)
                if left is None or x < left:
                    left = x
                if right is None or x + 1 > right:
                    right = x + 1

    same = ("unicode_page_%02x.png" % (cp >> 8)) in PAGES
    if same:
        pix = page_pixels(cp >> 8)
        for y in range(16):
            for x in range(w):
                if (pix[col * 16 + x, row * 16 + y][3] > 0) != bool(rows[y][x]):
                    same = False
                    break
            if not same:
                break
    if not same:
        stats["changed"] += 1

    if left is None:
        sizes[cp] = gs[cp] if gs[cp] != 0 else 0
        stats["blank"] += 1
    elif same and gs[cp] != 0:
        sizes[cp] = gs[cp]
        stats["keep"] += 1
    elif w == 16 and unicodedata.east_asian_width(chr(cp)) in ("W", "F"):
        sizes[cp] = 0x0F
        stats["full"] += 1
    else:
        sizes[cp] = (left << 4) | (right - 1)
        stats["tight"] += 1

# 1.7.10 had glyphs that Unifont 17 no longer carries (noncharacters, a few marks)
filled = 0
for cp in range(65536):
    if gs[cp] != 0 and sizes[cp] == 0 and ("unicode_page_%02x.png" % (cp >> 8)) in PAGES:
        pix = page_pixels(cp >> 8)
        col, row = cp % 16, (cp >> 4) % 16
        for y in range(16):
            for x in range(16):
                if pix[col * 16 + x, row * 16 + y][3] > 0:
                    pxs[cp >> 8][col * 16 + x, row * 16 + y] = (255, 255, 255, 255)
        sizes[cp] = gs[cp]
        filled += 1

print(stats, "filled:", filled, "nonzero:", sum(1 for b in sizes if b))

texdir = OUT / "textures" / "font"
texdir.mkdir(parents=True, exist_ok=True)
total = 0
for i, p in enumerate(pages):
    path = texdir / ("unicode_page_%02x.png" % i)
    p.save(path, optimize=True)
    total += path.stat().st_size
print("pages:", len(pages), "bytes:", total)
(OUT / "glyph_sizes.bin").write_bytes(bytes(sizes))
print("glyph_sizes sha256:", hashlib.sha256(bytes(sizes)).hexdigest())
