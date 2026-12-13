> **私有改版存档**：本仓库除了上游源码，还包含 [`modern-fonts/`](modern-fonts/README.md)——
> 用 1.13 现代字表 + Minecraft 26.3 的 Unifont 17 数据替换 1.7.10 旧字体。
> 这些资源**不随仓库/jar 分发**：首次启动由内嵌的 MCLib AssetDirector 从 Mojang 服务器下载并生成。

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

本仓库整体以 **GNU Lesser General Public License v3.0（LGPL-3.0）** 发布，全文见 [`LICENSE`](LICENSE)。

- 上游 [Legacy-Font-Provider](https://github.com/Yukkuritaku/Legacy-Font-Provider) 的代码原为 **MIT**，其授权声明保留在 [`LICENSE-MIT`](LICENSE-MIT)。MIT 允许再许可，因此本仓库在保留该声明的前提下整体按 LGPL-3.0 分发。
- `modern-fonts/` 下的脚本与生成的 unicode 页数据同样按 LGPL-3.0 发布；生成数据源自 GNU Unifont 17.0.01（GPL-2.0-or-later，带字体嵌入例外）。
- ⚠️ 与 [Et Futurum Requiem](https://github.com/Roadhog360/Et-Futurum-Requiem) 相同的提醒：本仓库包含源自 Mojang 的内容（1.13 字体表、Minecraft 资源），这些**不在 LGPL 的授权范围内**，公开分发前请自行确认合规（可行的做法是改用 MCLib AssetDirector 在运行时从 Mojang 服务器下载）。
