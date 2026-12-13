import zipfile, io, os, hashlib, unicodedata
from PIL import Image

OUT = r"D:\mcdev\tmp\lfp\build"
os.makedirs(OUT, exist_ok=True)

# assigned codepoints per Unicode 17.0
assigned = set()
prev = None
for line in open(r"D:\mcdev\tmp\lfp\UnicodeData-17.0.0.txt", encoding="utf-8"):
    f = line.split(";")
    cp = int(f[0], 16)
    if f[1].endswith("First>"):
        prev = cp
    elif f[1].endswith("Last>"):
        assigned.update(range(prev, cp + 1))
        prev = None
    else:
        assigned.add(cp)
print("unicode17 assigned BMP:", sum(1 for c in assigned if c <= 0xFFFF))

client = zipfile.ZipFile(r"D:\mcdev\tmp\lfp\client1710.jar")
uni = zipfile.ZipFile(r"D:\mcdev\tmp\lfp\unifont263.zip")
PAGES = {n.split("/")[-1] for n in client.namelist() if "textures/font/unicode_page_" in n}

hexdata = {}
for line in uni.read("unifont_all_no_pua-17.0.01.hex").decode("ascii", "replace").splitlines():
    if not line.strip():
        continue
    cp_s, bm = line.strip().split(":")
    cp = int(cp_s, 16)
    if cp <= 0xFFFF:
        hexdata[cp] = bm

gs = client.read("assets/minecraft/font/glyph_sizes.bin")
_pages = {}


def page_pixels(p):
    if p not in _pages:
        img = Image.open(io.BytesIO(client.read("assets/minecraft/textures/font/unicode_page_%02x.png" % p))).convert("RGBA")
        _pages[p] = img.load()
    return _pages[p]


def rows_of(bm):
    w = len(bm) // 4
    return [[(int(bm[y * (w // 4):(y + 1) * (w // 4)], 16) >> (w - 1 - x)) & 1 for x in range(w)] for y in range(16)], w


pages = [Image.new("RGBA", (256, 256), (0, 0, 0, 0)) for _ in range(256)]
pxs = [p.load() for p in pages]
sizes = bytearray(65536)
stats = {"vanilla": 0, "full": 0, "tight": 0, "blank_vanilla": 0, "blank": 0, "unassigned": 0, "changed": 0}

for cp, bm in hexdata.items():
    if cp not in assigned:
        stats["unassigned"] += 1
        continue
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
        if gs[cp] != 0:
            sizes[cp] = gs[cp]
            stats["blank_vanilla"] += 1
        else:
            stats["blank"] += 1
    elif same and gs[cp] != 0:
        sizes[cp] = gs[cp]
        stats["vanilla"] += 1
    elif w == 16 and unicodedata.east_asian_width(chr(cp)) in ("W", "F"):
        sizes[cp] = 0x0F
        stats["full"] += 1
    else:
        sizes[cp] = (left << 4) | (right - 1)
        stats["tight"] += 1

print(stats)
print("nonzero:", sum(1 for b in sizes if b))

# keep anything 1.7.10 had and unifont 17 dropped (noncharacters, a few marks)
filled = 0
for cp in range(65536):
    if gs[cp] != 0 and sizes[cp] == 0:
        pix = page_pixels(cp >> 8) if ("unicode_page_%02x.png" % (cp >> 8)) in PAGES else None
        if pix is None:
            continue
        col, row = cp % 16, (cp >> 4) % 16
        ink = False
        for y in range(16):
            for x in range(16):
                if pix[col * 16 + x, row * 16 + y][3] > 0:
                    pxs[cp >> 8][col * 16 + x, row * 16 + y] = (255, 255, 255, 255)
                    ink = True
        sizes[cp] = gs[cp]
        filled += 1
print("filled from 1.7.10:", filled, "nonzero now:", sum(1 for b in sizes if b))

texdir = os.path.join(OUT, "textures", "font")
os.makedirs(texdir, exist_ok=True)
total = 0
for i, p in enumerate(pages):
    path = os.path.join(texdir, "unicode_page_%02x.png" % i)
    p.save(path, optimize=True)
    total += os.path.getsize(path)
print("pages:", len(pages), "bytes:", total)
open(os.path.join(OUT, "glyph_sizes.bin"), "wb").write(bytes(sizes))
print("glyph_sizes sha256:", hashlib.sha256(bytes(sizes)).hexdigest()[:16])
