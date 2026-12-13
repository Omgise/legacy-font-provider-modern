"""Offline check of the repacked jar: mimics LFP's UnicodeBitmapGlyphProvider.

Reports: page count/size, glyphs kept, entries LFP would zero (page missing / not 256x256),
invalid (left > right) entries, and the codepoint delta against the base jar.
"""
import os
import zipfile
import io
from pathlib import Path

from PIL import Image

ROOT = Path(os.environ.get("LFP_MODERN_ROOT", Path(__file__).resolve().parent.parent))
BASE = Path(os.environ.get("BASE_JAR", ROOT / "base" / "legacyfontprovider-1.1.2-modern-font-sheets.jar"))
NEW = Path(os.environ.get("OUT_JAR", ROOT / "dist" / "legacyfontprovider-1.1.2-modern-font-sheets-unifont17.jar"))

zn = zipfile.ZipFile(NEW)
sizes = zn.read("assets/legacyfontprovider/font/glyph_sizes.bin")

kept = dropped_pages = invalid = 0
for page in range(256):
    name = "assets/legacyfontprovider/textures/font/unicode_page_%02x.png" % page
    try:
        im = Image.open(io.BytesIO(zn.read(name)))
    except KeyError:
        dropped_pages += 1
        continue
    if im.size != (256, 256):
        dropped_pages += 1
        continue
    for a in range(256):
        b = sizes[page * 256 + a]
        if not b:
            continue
        if ((b >> 4) & 15) > ((b & 15) + 1):
            invalid += 1
            continue
        kept += 1

old = zipfile.ZipFile(BASE).read("assets/minecraft/font/glyph_sizes.bin")
old_nz = {i for i, b in enumerate(old) if b}
new_nz = {i for i, b in enumerate(sizes) if b}
print("pages dropped:", dropped_pages, "| glyphs kept:", kept, "| invalid:", invalid)
print("base nonzero:", len(old_nz), "new nonzero:", len(new_nz),
      "| added:", len(new_nz - old_nz), "removed:", len(old_nz - new_nz))
