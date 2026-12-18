# R189 · 回收 T-0182 自做自验（`/redtale attrattach` VERIFIED，1 启 1 停单行逐字 / 读数 528）+ 数出 T-0182 残口（玩家类型不在原型名单）+ 派 T-0183（`/redtale playerattach`）

时间：2026-12-19 00:5x~01:1x · 队列：S7（派单 + 验收） · 在制品：1/3（T-0182 OPEN）→ 0 → 1/3（T-0183）
环境：构建 **1 次**（取锁/删锁，`BUILD SUCCESSFUL in 1m 24s`）· 测试服 **1 启 1 停**（`Done (2.097s)`）· **正式服未触碰**（25565/25575 = PID 46640，仅 netstat）

## 1. S8 静默裁定（回收自做）

| 证据 | 读数 |
|---|---|
| S8 自动化记忆末条 | `2026-12-15 16:4x · T-0181 → DONE`（`automations/ba77…/memory.md` 大小 292138 B，mtime 12-15 16:53） |
| 之后 S8 轮次 | 无（`git log` 末条 = R188 `fbfec0d` 12-15 18:06；`src/` 自 12-15 16:51 无写入） |
| T-0182 卡面 | 12-15 18:0x 派出，至 12-19 00:5x 停 `[OPEN]`、进度行空约 4 天 |
| 裁定 | 按 B-01·执行 先例（R124/R125）由 S7 回收自做并自验，**不重派同内容卡** |

## 2. T-0182 验收（S7 自做，逐项对照卡面）

### 2.1 三条验收

| 项 | 命令 | 判据 | 实测 |
|---|---|---|---|
| 构建 | `gradle build --offline`（取锁） | EXIT=0 | **EXIT=0**，`BUILD SUCCESSFUL in 1m 24s`，锁已删 |
| jar 条目 | `unzip -l … \| grep -cE "core/command/AttributeAttachCommand\.class$"` | 1 | **1**（jar **763851 B**，md5 `df72e3b393103120caf046cfca029cb8`） |
| 形态 | `wc -l` | ≤150 | **87** |
| | `grep -c 'literal("attrattach")'` | 1 | **1** |
| | `grep -c "DefaultAttributes.getSupplier"` | 1 | **1** |
| | `grep -c "RedtaleAttributes.customIds"` | 1 | **1** |
| | `grep -c "RedtaleAttributes.custom("` | 1 | **1** |
| | `grep -c "RedtaleEntities.ALL"` | 1 | **1** |
| | `grep -c "hasAttribute"` | 1 | **1** |
| | `grep -cE '\b(66\|8\|528)\b'` | 0 | **0** |
| | `grep -cE '\b(melee\|ranged\|caster\|summoner\|charger\|flyer\|elite\|ambient)\b'` | 0 | **0** |
| | `grep -cE "Files\.(write\|newOutputStream)\|writeString\|TagJson\|fromNamespaceAndPath"` | 0 | **0** |
| 门禁 | `check_commands` | `共 1 份命令树 · 0 条问题` | 逐字 |
| | `check_all` | `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` | 逐字 |
| 工作区 | `git status --porcelain -- src docs` | 3 条 | **3 条**；整体 **4 条**（jar 已跟踪） |
| 接线 | `RedtaleCommand.java:151` `.then(AttributeAttachCommand.node())` | 只多 1 行 | **+1 行** |

### 2.2 真机（1 启 1 停）

| 轮次 | 命令 | 输出 | 读数 |
|---|---|---|---|
| 首启（`Done (2.097s)`） | `redtale attrattach` | `[redtale] 属性挂载面：原型 8 条 · 自建属性 66 条 · 已挂 528/528 处`（**单行**，第二行不出现） | — |
| | `execute store result score #rt rtattattach run redtale attrattach` | 同上单行 | `#rt has 528 [rtattattach]` |

- 启动日志交叉：`属性挂载完成：107 个实体类型 × 66 条自建属性（实际新增 7062 处）`（107 × 66 = 7062）。
- 本模组 WARN/ERROR **0 条**；计分板 `rtattattach` 已 remove；`stop` 后 25567/25577 已释放（仅正式服 25565/25575 在 Listen，PID 46640 未触碰）。
- live jar 覆盖前备份 `.r188.bak`（760769 B / md5 `2f53cbb3…` = T-0181 构建），新 jar 763851 B / md5 `df72e3b3…`；日志 `console-r189.log`。
- 问题行分支正常态不触发，仍属欠测（R186-c）。

### 2.3 实现偏差（S7 自做口径）

- 卡面判据 `grep -c "RedtaleEntities.ALL"` = 1 与伪代码 `ALL.size()` + `ALL.values()` 两处引用冲突 → 走 `var prototypes = RedtaleEntities.ALL.values()` 单次引用（`Collection#size()`），与 T-0178 同法，计数 **1**。S8 卡 T-0183 卡面已提示同法但不再强迫。

## 3. 本轮发现：T-0182 观测范围残口 —— 玩家类型不在 `RedtaleEntities.ALL`

| 项 | 现查事实 |
|---|---|
| 判据覆盖 | `AttributeAttachCommand` 只遍历 `RedtaleEntities.ALL`（8 个模组原型） |
| 盲区 | `EntityType.PLAYER` 是原版类型，**不在 `ALL` 里**；`RedtaleAttributes.onEntityAttributes` 给 `event.getTypes()` 挂 66 条，玩家是否在内只能靠启动日志 `107 个实体类型` 推断，命令面不验 |
| 静默路径 | 若 `EntityAttributeModificationEvent` 的 `getTypes()` 不含玩家 / 玩家 supplier 被覆盖 ⇒ 玩家缺整批自建属性（M1 面板、装备 `stats`、技能贡献全落空），而 `attrreg`（66 条在表）、`entityreg`（8/8 有 supplier）、`attrattach`（528/528）**三面全绿** |
| `javap` 证据 | `DefaultAttributes` 静态块 bytecode 行 273 调 `Player.createAttributes()`（玩家 supplier 在表内）；`hasSupplier(EntityType<?>)` / `getSupplier(EntityType<? extends LivingEntity>)` / `AttributeSupplier#hasAttribute(Holder<Attribute>)` 均 public（21.1.257 srg） |

## 4. 派 T-0183（`/redtale playerattach`，C141）

- 新建 `core/command/PlayerAttachCommand.java`（≤150 行）+ `RedtaleCommand.java` **追加 1 行**挂载（禁止改 `AttributeAttachCommand.java`）。
- 单类型 `EntityType.PLAYER` × 逐条 `RedtaleAttributes.customIds()`（`RedtaleAttributes.custom(path)`）：`DefaultAttributes.hasSupplier` → `getSupplier(EntityType.PLAYER).hasAttribute(holder)` 计 `attached`，缺失记 `issues`。
- 首行逐字 `[redtale] 玩家属性挂载面：自建属性 <per> 条 · 已挂 <attached>/<per> 处`；`issues` 非空追加 `  问题：` 行（最多 2 条、不折行）；返回 `attached`。
- 卡面禁抄 `66`/`8`/`528` 与原型名，禁 `fromNamespaceAndPath`；`total = per` 由 `customIds().size()` 算出。
- 真机期望（下轮我跑）：单行逐字 `[redtale] 玩家属性挂载面：自建属性 66 条 · 已挂 66/66 处`，`rtplayerattach` 读数 **66**；若报缺口即真 bug，不得改口径粉饰。

## 5. 口径 §13.191（本轮三条）

| 编号 | 口径 |
|---|---|
| R189-a | **命令观测面与判断范围的残口**：给 8 个模组原型验挂载不等于玩家也挂了；`EntityType.PLAYER` 是另一个 `EntityType`，不在 `RedtaleEntities.ALL` 名单里，必须单列判据。 |
| R189-b | **S8 静默的卡走 B-01·执行回收自做，不另派重复卡**：卡停 `[OPEN]` 且进度行空、S8 记忆与 `git` 均无新产出时，S7 回收自做自验并记账。 |
| R189-c | **自做卡同样按 S8 卡面逐项验收**：形态 / 门禁 / 工作区 / 真机逐条对齐，偏差写进进度行与轮次文档（不因为自己写就放宽）。 |

## 6. 门禁与环境

- 七门禁全 0（`check_all` 93/93、`check_tasks` 183 卡 · 在制品 1、`check_contracts` 162、`check_docs` 204 份、rounds/ownership/checkall/commands 各 0）。
- 环境：构建 1 次（锁取删）、测试服 1 启 1 停（`Done (2.097s)`，25567/25577 已释放）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar 备份 `.r188.bak`（760769 B）、计分板 `rtattattach` 已清、无锁。

## 7. 收尾

`docs/ROUND-R189-ATTACHVERIFY.md`（本文）、PLAN §13 R189 + §13.191、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0182 VERIFIED + T-0183 OPEN + 池 C140 收口 / C141）、CONTRACTS §4.163、协作板 §3 三行。
