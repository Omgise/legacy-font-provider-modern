# 输入文件

`build_pages.py` 需要下面三份文件，放在本目录（或通过环境变量指向别处）：

| 文件 | 说明 | SHA256 |
|---|---|---|
| `client263.jar` | Minecraft **26.3** 客户端（41,483,720 bytes），里面只有类和三张 PNG 字表；页面数据不在这里 | `4508d006323f24fa02876310c192d739af56516eb259000ac50f0909a68c9a2d` |
| `unifont263.zip` | 26.3 资源索引里的 `minecraft/font/unifont.zip`（1,559,654 bytes），内含 `unifont_all_no_pua-17.0.01.hex` | `aea3e9918b0d31de6f94623080f04c31c8c16a5b1a2e8d99ab39f1acdddd30f7` |
| `UnicodeData-17.0.0.txt` | Unicode 17.0 的 `UnicodeData.txt`（2,198,209 bytes），用于判定「已分配」码位 | — |

获取方式：

- 26.3 客户端：`https://piston-meta.mojang.com/v1/packages/a49f7d618fe9028d0a983d6dc24c8194b0e5dfb7/26.3.json` → `downloads.client.url`
- unifont.zip：26.3 的 asset index（`assets` 字段）里 key 为 `minecraft/font/unifont.zip` 的对象，从 `https://resources.download.minecraft.net/<hash 前两位>/<hash>` 下载
- UnicodeData：`https://www.unicode.org/Public/17.0.0/ucd/UnicodeData.txt`

`build_pages.py` 只使用 unifont 里的 BMP 部分（U+0000–FFFF）以及已分配码位；未分配码位（Unifont 会画成带十六进制码的占位框）会被跳过，1.7.10 原有而 Unifont 17 删掉的字形会从原版页面回填。
