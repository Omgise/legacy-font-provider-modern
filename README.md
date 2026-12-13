> **Private fork note**: besides the upstream source, this repository contains
> [`modern-fonts/`](modern-fonts/README.md), which replaces 1.7.10's old bitmap font with
> 1.13-style sheets + Unifont 17 data. No Minecraft assets are shipped: on first launch an
> embedded copy of MCLib's AssetDirector downloads them from Mojang and generates the font
> cache locally.

(English version of README are [here](https://github.com/Yukkuritaku/Legacy-Font-Provider/blob/master/README-EN.md))

# Legacy Font Provider

Minecraft 1.13にあるFont Providerを1.7.10で使えるようにするModです。

(TTFはまだ未実装です、やる気が出たら実装します)

### 前提mod

- [Unicode Fix](https://modrinth.com/mod/unicode-fix)
- [UniMixins](https://modrinth.com/mod/unimixins)

### 導入方法

1. [Minecraft Forge](https://files.minecraftforge.net/net/minecraftforge/forge)を導入する
2. [ここ](https://github.com/Yukkuritaku/Legacy-Font-Provider/releases/latest)から自分の使いたいバージョンをダウンロードする
3. modsフォルダにこのModのJarを入れる
4. 完了！

## Special Thanks
アイディアをくれたrete2さん

## License

This repository is released under the **GNU Lesser General Public License v3.0 (LGPL-3.0)**,
see [LICENSE](LICENSE).

- Upstream [Legacy-Font-Provider](https://github.com/Yukkuritaku/Legacy-Font-Provider) is **MIT**;
  its notice is preserved in [LICENSE-MIT](LICENSE-MIT). MIT permits sublicensing, so the
  combined work is distributed under LGPL-3.0 with that notice kept.
- `modern-fonts/` documentation is covered by the same LGPL-3.0.
- The embedded [MCLib](https://github.com/makamys/MCLib) is **Unlicense** (public domain).
- No Minecraft assets are redistributed here. The 1.13 font sheets and the Minecraft 26.3
  client jar are downloaded at runtime from Mojang's servers by MCLib's AssetDirector; the
  generated cache stays on the user's machine.
- The unicode data generated at runtime derives from GNU Unifont 17.0.01
  (GPL-2.0-or-later with font embedding exception).
