# modern-fonts — LFP 1.1.2 私有改版：把 1.7.10 的 unicode 字体数据换成现代版

这是 [Yukkuritaku/Legacy-Font-Provider](https://github.com/Yukkuritaku/Legacy-Font-Provider)（1.7.10 分支）的**私有改版存档**。
只动资源层，不改任何 Java 代码（jar 里的 `.class` 与官方 1.1.2 逐字节一致）。

## 做了什么

| 层 | 内容 |
|---|---|
| 1.13 手绘字表 | `ascii.png` / `accented.png` / `nonlatin_european.png`（来自 GTNH/Angelica PR #2225），已经以「透明像素 RGB 归一化」形式内置 |
| unicode 兜底 | 用 **Minecraft 26.3** 客户端里的 `unifont.zip`（GNU Unifont **17.0.01**）重新生成 **256 张 `unicode_page_XX.png` + `glyph_sizes.bin`**，替换 2013 年那份 |
| 加载方式 | `default.json` 的 `legacy_unicode` 指向 `legacyfontprovider:` 命名空间，不依赖资源包覆盖优先级 |

## 效果

| 项目 | 原版 1.7.10 数据 | 本改版 |
|---|---|---|
| 非零字形 | 53,429 | **55,751**（+2,322，0 丢失） |
| unicode 页 | 222 张（缺 `0x08`、`0xD8–0xF8`） | **256 张，全部 256×256** |
| LFP 构造器清零 | — | 0 页 / 0 条 |
| `left > right` 非法条目 | — | 0 条 |
| 宽度 | — | 3.6 万个未变字形沿用旧 byte；只有变化的 1.9 万个和新字重算 |

新增的是 1.7.10 的 unifont 没有、现代 unifont 才有的码位：希腊 Yot（U+037F）、西里尔扩展（U+0524–052F）、亚美尼亚、格鲁吉亚、卢恩（U+16F1–F8）、货币符号（含 ₿ U+20BF）等。

## 目录

```
modern-fonts/
├── assets/glyph_sizes.bin              生成物：65536 字节宽度表
├── assets/textures/font/unicode_page_XX.png   生成物：256 张页面
├── base/legacyfontprovider-1.1.2-modern-font-sheets.jar   基线（官方 1.1.2 类 + 1.13 字表）
├── dist/legacyfontprovider-1.1.2-modern-font-sheets-unifont17.jar   成品
├── scripts/build_pages.py              从 unifont.zip 生成页面 + glyph_sizes
├── scripts/repack.py                   把生成物打进基线 jar
├── scripts/verify.py                   按 LFP 的逻辑离线校验成品
└── data/README.md                      需要下载的输入文件
```

SHA256：

```
dist/legacyfontprovider-1.1.2-modern-font-sheets-unifont17.jar
  c9dcdb5698b891a0fe1ef3296fb94276e0a2618d7e4ecd6812e60dc5b1c5121c   (3,622,302 bytes)

base/legacyfontprovider-1.1.2-modern-font-sheets.jar
  19864029416b96e6a09885475f50f390e4e0a6357d7b1cc620fa376ae63bc0b9   (1,743,004 bytes)
```

## 重建

```powershell
$py = 'D:\video-watch\venv\Scripts\python.exe'   # 需要 Pillow
& $py scripts\build_pages.py
& $py scripts\repack.py
& $py scripts\verify.py
```

输入文件与校验值见 `data/README.md`；脚本默认从 `modern-fonts/data/` 读，可用环境变量
`MC263_CLIENT` / `UNIFONT_ZIP` / `UNICODE_DATA` 覆盖。

## 安装

把 `dist/legacyfontprovider-1.1.2-modern-font-sheets-unifont17.jar` 丢进 `mods/`，替换旧 jar 即可，无配置。

## 已知边界

- **非 BMP（U+10000 以上）不支持**：1.7.10 的渲染与 LFP 的 `char` 接口都只到 U+FFFF，要支持得改渲染层（本存档刻意不做）。
- **PUA（U+E000–F8FF）不含**：与 1.7.10 原版一致（unifont 用的是 `no_pua` 文件）。
- 泰文/高棉/阿拉伯文等复杂文字只显示孤立字形（1.7.10 没有整形与 BiDi，原版同样）。
- 若将来有资源包提供 `assets/legacyfontprovider/font/*`，会覆盖这里的数据。

## 来源与许可

- 本仓库（含本目录的脚本与生成物）整体以 **LGPL-3.0** 发布，见仓库根目录 `LICENSE`；上游 Legacy-Font-Provider 的 MIT 声明保留在 `LICENSE-MIT`。
- 代码：Legacy Font Provider，MIT（见上游仓库）。
- 1.13 字表：取自 GTNH/Angelica PR #2225（Angelica 为 LGPL-3.0；字表图像本身来自 Minecraft 1.13 资源）。
- unicode 数据：GNU Unifont 17.0.01（GPL-2.0-or-later + font embedding exception），经 Minecraft 26.3 资源索引取得。
- ⚠️ 与 Et Futurum Requiem 相同的提醒：1.13 字表与 Minecraft 资源源自 Mojang，**不在 LGPL 授权范围内**；公开分发前请自行确认合规（例如改用 MCLib AssetDirector 在运行时下载）。
