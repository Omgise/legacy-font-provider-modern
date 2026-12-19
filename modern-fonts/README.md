# modern-fonts — generated at runtime, no Minecraft assets in the repo

Fork of [Legacy Font Provider](https://github.com/Yukkuritaku/Legacy-Font-Provider) that
swaps 1.7.10's bitmap/unicode font for the modern one, **without shipping any Mojang assets** in
the jar or in git.

## How it works

1. On startup the mod asks **[MCLib](https://github.com/makamys/MCLib) AssetDirector** (embedded,
   Unlicense) for `minecraft/font/unifont.zip` from the 26.3 asset index (GNU Unifont 17.0.01).
   The three 1.13 font sheets are read out of the **26.3 client jar with HTTP Range requests**:
   the 64 KB tail, the ~3.5 MB ZIP central directory and the three small PNG entries — about
   **3.6 MB instead of the 41 MB jar**. If the server ignores `Range`, it falls back to a full
   download transparently.
2. `FMLLoadCompleteEvent` (or the first font load, lazily) generates into
   `config/legacyfontprovider/modern/`:
   - `assets/legacyfontprovider/textures/font/{ascii,accented,nonlatin_european}.png`
   - `assets/legacyfontprovider/textures/font/unicode_page_XX.png` (256 pages, built from unifont)
   - `assets/legacyfontprovider/font/glyph_sizes.bin`
3. The two glyph providers read through `ModernFonts.open()`, which prefers that cache and falls
   back to the regular resource manager.
4. The cache carries a `stamp.txt` (generator version + SHA-1 of unifont); delete the folder or
   bump the version to force regeneration.
5. No 41 MB client jar is kept (a leftover one from older versions is deleted). On later launches a
   valid cache skips the download entirely (no AssetDirector request at all); only the small
   `<game>/config/legacyfontprovider/modern` folder is kept.

The downloaded bitmap sheets are **normalized** while copying: fully transparent pixels are
rewritten to black. LFP's width scan treats luminance-1 pixels as ink, and Mojang's sheets store
transparent pixels as white, which would otherwise make every glyph a full cell wide.

## Coverage

| item | vanilla 1.7.10 data | this build |
|---|---|---|
| non-zero glyphs | 53,429 | **55,751** (+2,322, none lost) |
| unicode pages | 222 (0x08, 0xD8–0xF8 missing) | **256, all 256×256** |
| widths | — | unchanged glyphs keep the 1.7.10 byte; changed/new ones are recomputed |

Non-BMP (U+10000+) is still unsupported: LFP's `char` API and 1.7.10 rendering only go up to U+FFFF.

## Requirements

- Minecraft Forge 1.7.10, [UnicodeFix](https://modrinth.com/mod/unicode-fix),
  [UniMixins](https://modrinth.com/mod/unimixins)
- MCLib is embedded — do not install it separately
- First launch needs access to `launchermeta.mojang.com`, `piston-meta.mojang.com`,
  `piston-data.mojang.com` and `resources.download.minecraft.net` (about 5 MB: unifont + the
  Range-fetched jar directory and sheets). In mainland China use
  `-DassetDirector.downloadRedirectBaseUrl=https://bmclapi2.bangbang93.com`.

## Known limits

- If the first launch is offline, generation fails and unicode glyphs are missing (only the
  vanilla ASCII provider remains).
- Thai/Khmer/Arabic show isolated glyphs only: 1.7.10 has no shaping or BiDi.
- A resource pack that replaces `unicode_page_*.png` is shadowed by the generated cache.

## License

- This repository: **LGPL-3.0** (see `LICENSE`), with the upstream MIT notice kept in `LICENSE-MIT`.
- Embedded MCLib: **Unlicense**.
- Minecraft assets and GNU Unifont data are never redistributed here; they are fetched at runtime
  by the end user.
