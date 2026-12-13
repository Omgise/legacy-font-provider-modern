# modern-fonts — 运行时生成，仓库不含任何 Minecraft 资源

这是 [Legacy Font Provider](https://github.com/Yukkuritaku/Legacy-Font-Provider) 的私有改版：
把 1.7.10 的 unicode 字体换成现代版本，但**不在 jar / 仓库里打包 Mojang 的资源**。

## 怎么做的

1. 启动时通过 **[MCLib](https://github.com/makamys/MCLib) 的 AssetDirector**（已内嵌，Unlicense）向 Mojang 服务器请求：
   - Minecraft **26.3** 的客户端 jar（三张 1.13 手绘字表在 jar 里）；
   - 26.3 资源索引里的 `minecraft/font/unifont.zip`（GNU Unifont 17.0.01）。
2. `FMLLoadCompleteEvent`（或首次加载字体时懒触发）把数据生成到
   `config/legacyfontprovider/modern/`：
   - `assets/legacyfontprovider/textures/font/{ascii,accented,nonlatin_european}.png`
   - `assets/legacyfontprovider/textures/font/unicode_page_XX.png`（256 张，从 unifont 生成）
   - `assets/legacyfontprovider/font/glyph_sizes.bin`
3. `BitmapGlyphProvider` / `UnicodeBitmapGlyphProvider` 读资源时优先走这个缓存目录
   （`ModernFonts.open`），缓存不存在则回退到普通资源包。
4. 缓存带 `stamp.txt`（unifont 的 SHA-1），换版本或删缓存后会重新生成。

## 覆盖

| 项目 | 原版 1.7.10 数据 | 本改版（运行时生成） |
|---|---|---|
| 非零字形 | 53,429 | **55,751**（+2,322，0 丢失） |
| unicode 页 | 222 张（缺 `0x08`、`0xD8–0xF8`） | **256 张，全部 256×256** |
| 宽度 | — | 未变字形沿用 1.7.10 的 byte，变化的/新字重算 |

非 BMP（U+10000 以上）仍不支持——LFP 的 `char` 接口与 1.7.10 的渲染都只到 U+FFFF。

## 依赖与安装

- 必需：Forge 1.7.10、[UnicodeFix](https://modrinth.com/mod/unicode-fix)、[UniMixins](https://modrinth.com/mod/unimixins)
- MCLib 已内嵌进 jar，**不需要**单独安装
- 首次启动需要能访问 `launchermeta.mojang.com` 和 `resources.download.minecraft.net`
  （默认下载 26.3 客户端 jar ≈ 41 MB + unifont ≈ 1.5 MB；国内可用
  `-DassetDirector.downloadRedirectBaseUrl=https://bmclapi2.bangbang93.com` 走镜像）
- 生成的文件在 `config/legacyfontprovider/modern/`，可随时删除以强制重建

## 已知边界

- 首次启动联网失败时字体退化为“没有 unicode 兜底”（拉丁仍走内置 1.13 字表？不——字表也是下载的，
  所以会退化成只有原版 ascii），日志会打印 `Could not generate modern font assets`。
- 泰文/高棉/阿拉伯文等仍只显示孤立字形（1.7.10 无整形与 BiDi）。
- 字号 ×2 的 HD 字体包如果替换 `unicode_page_*.png`，会被本缓存覆盖（缓存优先）。

## 许可

- 本仓库整体 **LGPL-3.0**（见根目录 `LICENSE`），上游 Legacy-Font-Provider 的 MIT 声明保留在 `LICENSE-MIT`。
- 内嵌的 MCLib 为 **Unlicense**（公有领域）。
- 运行时下载的 Minecraft 资源与 GNU Unifont 数据不随仓库分发，遵循各自许可。
