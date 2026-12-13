"""Repack the modern-sheets jar with the regenerated unicode pages + glyph_sizes.

  BASE_JAR  jar to start from (official 1.1.2 classes + 1.13 font sheets)
            default: ../base/legacyfontprovider-1.1.2-modern-font-sheets.jar
  BUILD     output of build_pages.py (../work)
  OUT       resulting jar (../dist/legacyfontprovider-1.1.2-modern-font-sheets-unifont17.jar)
"""
import os
import zipfile
import json
import hashlib
from pathlib import Path

ROOT = Path(os.environ.get("LFP_MODERN_ROOT", Path(__file__).resolve().parent.parent))
BASE = Path(os.environ.get("BASE_JAR", ROOT / "base" / "legacyfontprovider-1.1.2-modern-font-sheets.jar"))
BUILD = Path(os.environ.get("BUILD", ROOT / "work"))
OUT = Path(os.environ.get("OUT_JAR", ROOT / "dist" / "legacyfontprovider-1.1.2-modern-font-sheets-unifont17.jar"))
OUT.parent.mkdir(parents=True, exist_ok=True)

src = zipfile.ZipFile(BASE)
dj = json.loads(src.read("assets/minecraft/font/default.json"))
lu = [p for p in dj["providers"] if p.get("type") == "legacy_unicode"]
assert len(lu) == 1, "expected exactly one legacy_unicode provider"
lu[0]["sizes"] = "legacyfontprovider:font/glyph_sizes.bin"
lu[0]["template"] = "legacyfontprovider:font/unicode_page_%s.png"
new_default = json.dumps(dj, ensure_ascii=False, indent=2).encode("utf-8")

with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zout:
    for item in src.infolist():
        if item.filename == "assets/minecraft/font/default.json":
            zout.writestr(item.filename, new_default)
        else:
            zout.writestr(item, src.read(item.filename))
    zout.writestr("assets/legacyfontprovider/font/glyph_sizes.bin", (BUILD / "glyph_sizes.bin").read_bytes())
    for i in range(256):
        name = "assets/legacyfontprovider/textures/font/unicode_page_%02x.png" % i
        zout.writestr(name, (BUILD / "textures" / "font" / ("unicode_page_%02x.png" % i)).read_bytes())

print("wrote", OUT, OUT.stat().st_size, "bytes")
print("sha256", hashlib.sha256(OUT.read_bytes()).hexdigest())
