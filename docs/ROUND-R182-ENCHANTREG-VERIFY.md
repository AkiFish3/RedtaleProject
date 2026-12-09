# R182 · 2026-12-10 · 验 T-0175（附魔**注册表面** `/redtale enchantreg` VERIFIED）+ 数出「删配置 ≠ 下架」（孤儿产物重启后照样 bake）+ 派 T-0176（单条查询）

工作目录 `E:/RedtaleProject`。测试服 **3 启 3 停**（`E:/server-test`，25567/25577，每轮 `stop` 后无 LISTEN）。正式服未触碰（25565/25575 = PID 46640，仅 netstat 只读）。

## 1. 验收 T-0175 → VERIFIED（S8 零偏差）

S8 于 2026-12-09 20:03 交卡并自跑构建（jar 745890 B）。本轮**不重跑 gradle**（无 Java 改动、jar 已是最新），复跑全部门禁 + 三条真机读数。

| 项 | 实测 |
|---|---|
| ① jar 主类 | `unzip -l build/libs/redtale_project-0.1.0.jar` → `core/command/EnchantRegistryCommand.class` 精确 **1**；jar **745890 B** |
| ② 形态 | `wc -l` **55**≤200；`registryOrThrow(Registries.ENCHANTMENT)` **1**；写盘禁词 **0**；`literal("enchantreg")` **1**；`check_commands` 逐字 `共 1 份命令树 · 0 条问题`；`check_all` 逐字 `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` |
| ③ 工作区 | `git status --porcelain` **4 条** = 新类 + `RedtaleCommand.java`（diff 只多 1 行 `.then(EnchantRegistryCommand.node())`）+ `docs/TASKS.md` + `build/libs/…jar`。**卡面写 3 条是笔误**（R180 起 jar 已纳入跟踪，S8 已在进度行报备），按 R43-a 口径裁定实现正确 |
| ④ 接线 | `git diff` 逐行核对：只在 `WeaponAttrDriftCommand.node()` 之后插 1 行，`ExpCommand` 等既有行未动 |

### 真机三段（同 jar，三个进程）

| 段 | 启动 | 读数 |
|---|---|---|
| ① 首启（正常态） | `Done (2.151s)` | `enchantreg` → `[redtale] 附魔注册面：redtale_project 命名空间 18 条` + `  deep_delve, deep_pierce, ember_bite, endless_quiver, frost_edge, heavy_impact, hunter_insight, master_angler…等 10 条`；`enchant list` → `已生成附魔 18 条`；`execute store result score #rt rtenchreg run redtale enchantreg` → `#rt has 18 [rtenchreg]`（**返回值 = 条数，成立**） |
| ② 同进程反事实（加 `zz_probe.json5` + `reload`） | （同进程） | `enchant list` → **19 条**；`enchantreg` → **18 条**；score → **18**；`datapack enchant` → `产物 19 · 配置 18 · 仅产物有 1 · 仅配置有 0` / `仅产物有：frost_edge` |
| ③ 删配置、留产物、重启 | `Done (2.124s)` | `enchantreg` → **19 条**；`enchant list` → 19 条；`datapack enchant` → `产物 19 · 配置 17 · 仅产物有 2` / `仅产物有：frost_edge, zz_probe` |
| ④ 删产物、重启 | `Done (2.517s)` | 三面回到 **18 / 18 / 18**，score 18；计分板 `rtenchreg` 已 `remove` |

第②段正是 R154-c「新增附魔必须重启」四度复现那句话的**数字形态**：同一进程里 `enchant list` 18→19 而 `enchantreg` 恒 18。此前四次都只能靠原版 `/enchant` 报 `Can't find element` 反推，现在一条只用 `execute store result` 就能断言。

## 2. 本轮最值钱：删配置 ≠ 下架（第③段，原计划没写）

T-0175 卡面的真机验收第 3 步只写「删探针 + 重启后回到 18」。实际按 ②→③ 的顺序做，第一次删**只有配置**，产物 `zz_probe.json` 还在磁盘 ⇒ 重启后注册表 **19 条**。

也就是说：**产物文件是注册表唯一的来源，而 `reload` / 启动都不 prune**。运营「下架一条附魔」的正确动作是三步 —— 删配置、删产物、重启 —— 少任何一步都会出现下面两种静默：

| 只做了 | 三面读数 | 玩家侧 |
|---|---|---|
| 删配置 + reload（不删产物、不重启） | 配置 17 / 产物 19 / 注册 **18** | 删的那条仍生效（旧注册表），加的那条不生效 |
| 删配置 + 删产物 + **不重启** | 配置 17 / 产物 18 / 注册 **18** | 删的那条仍生效（进程内注册表不会缩） |
| 删配置（不删产物）+ 重启 | 配置 17 / 产物 19 / 注册 **19** | 已被删的那条**照样生效**（本轮实测） |

这三行是 R181-a「看得见 ≠ 生效」的第三次具体化：**「删掉了」在磁盘上成立、在注册表上不成立**。而 `datapack enchant` 的「仅产物有」本来是可见的（`frost_edge` 自 R24 起一直挂在那里），但它**只报警不拦**，且没人规定「仅产物有」意味着「这条在游戏里活着」。

## 3. 派 T-0176（在制品 1/3，C133）

`EnchantRegistryCommand` 加一个可选 `id` 参数：`enchantreg <id>` → `已注册` 返 **1** / `未注册` 返 **0**。

**为什么是这一步**：T-0175 给出条数之后，运营要判断「我加的那条生效了吗」仍得在 `enchant list`（19 条，含孤儿）与 `enchantreg`（18 条）两张名单之间手工求差 —— 而孤儿在两张名单里都可能"有"（`enchant list` 有 `zz_probe`、`enchantreg` 有 `frost_edge`），肉眼极易读反（第 2 节的三行表就是证据）。单条布尔查询把这件事降成一条可 `execute store result` 的读数。

**判据仍然只有注册表一面**（R181-b）：不读配置、不读产物 ⇒ R179-a / R178-a 两个已知假红来源结构上不可能发生。`ResourceLocationArgument.id()` 的 `parse()` 自己处理非法 id（brigadier 报红），所以**连 id 解析都不许自己写** —— 又一个复本被结构性地绕开。`minecraft:sharpness` 必须返 1，这条反证「读的是真注册表而不是本模组名单」。

## 4. 口径（§13.184）

| 编号 | 口径 |
|---|---|
| R182-a | **「删配置」不是「下架」**。产物文件是 bake 型注册表（附魔 / `damage_type` / 任何 datapack 驱动 registry）的唯一来源，而生成器只写不删、`reload` 与启动均不 prune ⇒ 下架 = 删配置 + 删产物 + 重启，三步缺一即「磁盘上删了、游戏里还活着」。凡内容删除语义，都要在文档里写全这三步。 |
| R182-b | **三面读数必须一起看**：配置 17 / 产物 19 / 注册 19 才叫「有一条孤儿在生效」。单看 `enchant list`（19）会读成"上线了"、单看 `config drift`（17）会读成"删掉了"、单看 `datapack enchant`（仅产物有 1）会当成提示。任一面单独都不能定性。 |
| R182-c | **「必须重启」的证据要用同一进程内的前后差**，不能跨进程对比：`reload` 前后 `enchant list` 18→19 而 `enchantreg` 恒 18 是 bake 语义；若拿「重启前 18 / 重启后 19」比，会把「已经 bake 到了」误判成「reload 生效了」。 |

## 5. 环境与收尾

- 测试服：3 启 3 停，末段 `stop` 后 25567/25577 无 LISTEN；`console-r182{,b,c}.log` 留在 `E:/server-test`。
- live jar：`.r181.bak`（743309 B）已备份，现装 **745890 B**（md5 `0ea2f85365a72dbbaca28b4beea2d2e5`，与 `build/libs` 一致）。
- 探针：`config/…/enchantments/zz_probe.json5` 与 `world/datapacks/…/enchantment/zz_probe.json` **均已删**；`datapack enchant` 仅剩既有的 `frost_edge`（R24 演练残留，非本轮引入）。
- 计分板 `rtenchreg` 已 `remove`；`.queue/` 无锁；**本轮未构建**（无 Java 改动，吃 S8 的 jar）。
- 七门禁终读数见 `PLAN.md` §13 R182 行。
