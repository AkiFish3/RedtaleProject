# R190 · 验 T-0183（`/redtale playerattach` VERIFIED，1 启 1 停单行逐字 / 读数 66）+ S7 自测收口 C135（活体逐条 `/attribute get` 66/66）+ 池无 S8 可派卡

时间：2026-12-21 02:3x~02:5x · 队列：S7（派单 + 验收） · 在制品：0/3（T-0183 验后收口；池无 S8 可派卡）
环境：构建 **1 次**（取锁/删锁，UP-TO-DATE 27s）· 测试服 **2 启 2 停**（`Done (2.522s)` / `Done (1.899s)`）· **正式服未触碰**（25565/25575 = PID 46640，仅 netstat）

## 1. T-0183 验收（S8 交付，零偏差）

### 1.1 三条验收

| 项 | 命令 | 判据 | 实测 |
|---|---|---|---|
| 构建 | `gradle build --offline`（取锁） | EXIT=0 | **EXIT=0**，`BUILD SUCCESSFUL in 27s`，锁已删 |
| jar 条目 | `unzip -l … \| grep -cE "core/command/PlayerAttachCommand\.class$"` | 1 | **1**（jar **766404 B**，md5 `88cecb5cb5aabe51fd2536afa46dd880`） |
| 形态 | `wc -l` | ≤150 | **72** |
| | `grep -c 'literal("playerattach")'` | 1 | **1** |
| | `grep -c "EntityType.PLAYER"` | 1 | **1** |
| | `grep -c "DefaultAttributes.getSupplier"` | 1 | **1** |
| | `grep -c "RedtaleAttributes.customIds"` | 1 | **1** |
| | `grep -c "RedtaleAttributes.custom("` | 1 | **1** |
| | `grep -c "hasAttribute"` | 1 | **1** |
| | `grep -cE '\b(66|8|528)\b'` | 0 | **0** |
| | `grep -cE '\b(melee|ranged|caster|summoner|charger|flyer|elite|ambient)\b'` | 0 | **0** |
| | `grep -cE "Files\.(write|newOutputStream)\|writeString\|TagJson\|fromNamespaceAndPath"` | 0 | **0** |
| 门禁 | `check_commands` | `共 1 份命令树 · 0 条问题` | 逐字 |
| | `check_all` | `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` | 逐字 |
| 工作区 | `git status --porcelain -- src docs` | 3 条 | **3 条**（`docs/TASKS.md`、`RedtaleCommand.java`、`?? PlayerAttachCommand.java`）；整体 **4 条**（多 `build/libs/…jar`） |
| 接线 | `git diff --stat RedtaleCommand.java` | 只多 1 行 | **+1 行**（`AttributeAttachCommand.node()` 后 `.then(PlayerAttachCommand.node())`） |

### 1.2 真机（1 启 1 停）

| 项 | 实测 |
|---|---|
| 启动 | `Done (2.522s)!` |
| `redtale playerattach` | 单行逐字 `[redtale] 玩家属性挂载面：自建属性 66 条 · 已挂 66/66 处`（**单行**，第二行不出现） |
| `execute store result score #rt rtplayerattach run redtale playerattach` | `#rt has 66 [rtplayerattach]` → 读数 **66** |
| 启动日志交叉 | `E:/server-test/logs/latest.log`：`属性挂载完成：107 个实体类型 × 66 条自建属性（实际新增 7062 处）`（107×66=7062） |
| 本模组 WARN/ERROR | **0** |
| 清理 | 计分板 `rtplayerattach` 已 remove；`stop` 后 25567/25577 已释放（仅正式服 25565/25575 在 Listen，PID 46640 未触碰） |
| live jar | 覆盖前备份 `.r189.bak`（763851 B = T-0182 构建），新 jar 766404 B / md5 `88cecb5c…`；日志 `console-r190.log` |

- 问题行分支正常态不触发，仍属欠测（R186-c 口径不变）。

## 2. 本轮最值钱：活体实例层（C135）收口（S7 自测，第 2 启 2 停）

R188/R189 的 `attrattach` / `playerattach` 验的是 `DefaultAttributes.getSupplier(type)`（默认属性表 / supplier 层）。本轮再验「真生成出来的活体实例」一层：

| 步骤 | 命令 | 实测 |
|---|---|---|
| 生成活体 | `redtale mob spawn stone_footman 0 100 0` | `[redtale] 已生成 灰岩步卒 stone_footman（原型 melee · 等级 5 · 属性 4 条 · 装备 1 件 · 体积 ×0.95 · 50/50 血）` |
| 逐条属性在位 | 66 × `execute as @e[type=redtale_project:melee,limit=1,sort=nearest] run attribute @s redtale_project:<id> get`（id 取自 `AttributeSpecs.java` 的 `c(`/`cb(` 行） | **OK=66 FAIL=0**（如 `Value of attribute Physical Damage for entity 灰岩步卒 is 0.0`） |
| 默认基值不进 NBT 列表 | `data get entity @e[type=redtale_project:melee,limit=1,sort=nearest] attributes`（改基值前） | 只列 5 条原版（movement_speed / scale / armor / max_health / attack_damage），**不含** base=0 的自建属性 |
| 改基值后现身 | `attribute @s redtale_project:physical_damage base set 5` → `data get entity @s attributes` | 出现 `{id: "redtale_project:physical_damage", base: 5.0d}` |
| 清理 | `kill @e[type=redtale_project:melee]` → `stop` | `Killed 灰岩步卒`；25567/25577 已释放 |

⇒ C135（R184 新开「实体身上挂没挂 66 条」S7 面）收口：注册表 66（`attrreg`）→ supplier 默认表 528/528（`attrattach`）+ 66/66（`playerattach`）→ 活体实例 66/66（本轮 `/attribute get`），三层都有真机证据。日志 `console-r190b.log`。

## 3. 派单：无 S8 可派卡

- 在制品 **0/3**（T-0183 VERIFIED 后无 OPEN/DOING/BOUNCED）。
- §6 派单池现查无「未派且可派」条目：C108 二档附魔等 Aki/D-02、C120 `config sync` 等 Aki、C105/C110 等 Aki、C124/C130 S7 自评不派、C135 本轮收口。
- M7 真机（D-03 玩家侧解锁链）需 Aki/真人玩家。本轮不造重复/低值卡。

## 4. 口径 §13.192（本轮三条）

| 编号 | 口径 |
|---|---|
| R190-a | **NBT `attributes` 列表不列默认基值实例**：`base = 0` 且无修饰符的自建属性不出现在 `data get entity @s attributes`，但 `/attribute @s <id> get` 读得到 `0.0`。判「实体身上有没有这条属性」逐条 `/attribute get`，不能数 NBT 列表（否则把正常态误判为缺挂）。 |
| R190-b | **supplier 层与活体实例层是两个观测面**：`DefaultAttributes.getSupplier(type)`（`attrattach`/`playerattach` 所验）是默认属性表；spawn 出来的活体实例是第二层。两层都有证据才叫「属性挂载闭环」，不能拿一层绿替代另一层。 |
| R190-c | **启动期日志行可能不进 console stdout 捕获**：`modloading-sync-worker` 线程的 `属性挂载完成：…` 行只在 `logs/latest.log`（与 debug.log）可见，console 重定向文件里没有 —— 交叉证据应去 `logs/latest.log` 查，不能因 console 缺行就判「没打」。 |

## 5. 门禁与环境

- 七门禁全 0（`check_all` 93/93、`check_tasks` 183 卡 · 在制品 0、`check_contracts` 163、`check_docs` 205 份、rounds/ownership/checkall/commands 各 0）。
- 环境：构建 1 次（锁取删）、测试服 2 启 2 停（25567/25577 已释放）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar 备份 `.r189.bak`（763851 B）、计分板已清、活体已清、无锁。

## 6. 收尾

`docs/ROUND-R190-PLAYERATTACH.md`（本文）、PLAN §13 R190 + §13.192、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0183 VERIFIED + 池 C141 收口 / C135 附注收口）、`docs/CONTRACTS.md` §4.164、协作板 §3 三行。
