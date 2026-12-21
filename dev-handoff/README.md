# dev 机迁移包（R198 / 2026-12-21）

结论：**只传文本与小配置，大目录靠在线重建**。GitHub 已含 `dev-handoff/` 全量；libraries / mods / ops 历史 / redtale-work 不上传。

## 优先级处理结果

| 优先级 | 目录/内容 | 处理 | dev 机动作 |
|---|---|---|---|
| ★高 | `E:\server-test\libraries` (177M) | **不传**（GitHub 大文件不合适） | 跑 `bootstrap.ps1` 第 2 步，用 NeoForge installer 生成；`gradle.properties` 的 `neoforge_libraries` 指本地 `libraries/` |
| ★高 | `E:\server-test\config` (522K) + `world` (14M) | **已传**：`server-config/` + `dev-world.zip` | bootstrap 第 4 步展开；`server.properties` 需自设 `rcon.password` |
| ★高 | `E:\server-test\mods` (53M, 19 jar) | **不传 jar**，传 `mods-server.txt` 清单 | 按 `02-downloads.md` 下载同名 jar 放入 `mods/`；本模组 jar 用 `gradle build` 自己产 |
| 中 | `E:\client\rt-test` (72M) | **已传脚本**：`scripts/launch.py`（支持 `RETTALE_MC/GAME/JAVA` 环境变量）、`shot.py`；`mods-client.txt` 清单 | 官方启动器装原版 1.21.1 assets/libraries/versions；Junction 复用；按清单下 mods |
| 中 | `D:\redtale-ops` (1.2G) | **已传精选**：`ops/` 六个 md + `scripts/wiki_inbox.py`、`mail_sync_docs.py` | 放 `D:\redtale-ops`；历史快照不传，`wiki_inbox.py` 不依赖它们 |
| 低 | `D:\redtale-work` (324M) | **不传** | Gradle 8.8 在线下载；upstream Bukkit jar 按 `02-downloads.md` 末尾清单自取 |

## dev 机最短路径

1. `git clone git@github.com:AkiFish3/RedtaleProject.git`（或 pull 到最新，本包在 `dev-handoff/`）。
2. 下载 JDK 21 + Gradle 8.8 + NeoForge 21.1.257 installer，放到工作目录。
3. 用官方启动器装一份原版 1.21.1，建立 rt-test 的 `assets/libraries/versions` Junction（cmd：`mklink /J`）。
4. 跑 `powershell -ExecutionPolicy Bypass -File .\bootstrap.ps1`，按提示设 `rcon.password`。
5. 按 `02-downloads.md` 下 19 个 mod（server 与 client 同名同版本）；`gradle build --offline` 生成 `redtale_project-0.1.0.jar` 放进 `mods/`。
6. 测试服：`java -Xmx12G @user_jvm_args.txt -jar neoforge-21.1.257.jar nogui`；RCON `python tools/rcon.py --server E:/server-test "redtale status"`。
7. 客户端：`python scripts/launch.py 127.0.0.1:25567`；F2 截图用 `scripts/shot.py`。

## 验收 / 门禁（包落库前后都跑）

`python tools/check_all.py` 必须 `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`；`check_tasks / check_ownership / check_contracts / check_docs / check_rounds / check_commands / check_checkall` 全 0。

## 卡点（如 dev 机缺件）

- 网络不可达时 `gradle build --offline` 会失败 → 记卡点，继续做纯离线卡（JSON5 / 文档 / 尺子），不硬拉依赖。
- RCON 密码不随包传；测试服启动前必须本地设置，否则 RCON 验收跳过。
- `wiki_inbox.py` 的 `resolve` 本机会 hang，改用 `resolve_inbox.py`；本包未含后者，需从 ops 工作区另取。
