# R188 · 验 T-0181（`/redtale fxreg` VERIFIED，1 启 1 停单行逐字 / 读数 1）+ 数出自建属性「挂到实体没有」零命令观测（C135 转正）+ 派 T-0182（`/redtale attrattach`，C140）

时间：2026-12-15 18:0x · 队列：S7（派单 + 验收） · 在制品：1/3（T-0181）→ **0** → 1/3（T-0182）
环境：构建 **1 次**（UP-TO-DATE 0.8s，取锁/删锁）· 测试服 **1 启 1 停**（`Done (2.342s)`）· **正式服未触碰**（25565/25575 = PID 46640，仅 netstat）

## 1. 验 T-0181（`/redtale fxreg` 附魔实体效果类型注册面）

### 1.1 三条验收

| 项 | 命令 | 判据 | 实测 |
|---|---|---|---|
| 构建 | `gradle build --offline`（取锁） | EXIT=0 | **EXIT=0**，`BUILD SUCCESSFUL in 819ms`（UP-TO-DATE），锁已删 |
| jar 条目 | `unzip -l … \| grep -cE "core/command/EnchantEffectRegCommand\.class$"` | 1 | **1**（jar **760769 B**，md5 `2f53cbb3c0b8e26a64d46d5a352d43a1`） |
| 形态 | `wc -l` | ≤150 | **67** |
| | `grep -c 'literal("fxreg")'` | 1 | **1** |
| | `grep -c "BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE"` | 1 | **1** |
| | `grep -c "ScriptedEnchantmentEffect.ID"` | 1 | **1** |
| | `grep -c '"scripted"'` | 0（禁抄类型名字面量） | **0** |
| | `grep -cE '\b1\b'` | 0（禁抄条数常数） | **0** |
| | `grep -cE "Files\.(write\|newOutputStream)\|writeString\|TagJson\|fromNamespaceAndPath"` | 0 | **0** |
| 门禁 | `check_commands` | `共 1 份命令树 · 0 条问题` | 逐字 |
| | `check_all` | `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` | 逐字 |
| 工作区 | `git status --porcelain -- src docs` | 3 条 | **3 条**；整体 **4 条**（jar 已跟踪） |
| 接线 | `RedtaleCommand.java:150` `.then(EnchantEffectRegCommand.node())` | 只多 1 行 | **+1 行** |

### 1.2 真机（1 启 1 停）

| 轮次 | 命令 | 输出 | 读数 |
|---|---|---|---|
| 首启（`Done (2.342s)`） | `redtale fxreg` | `[redtale] 附魔效果注册面：redtale_project 命名空间 1 条 · 脚本类型在位`（**单行**，第二行不出现） | — |
| | `execute store result score #rt rtfxreg run redtale fxreg` | 同上单行 | `#rt` = **1**（`scoreboard players get #rt rtfxreg` → `#rt has 1 [rtfxreg]`） |

- 计分板 `rtfxreg` 已 remove；`stop` 后 25567/25577 已释放（仅正式服 25565/25575 在 Listen，PID 46640 未触碰）。
- 启动日志同启交叉证据：`附魔实体效果注册：redtale_project:scripted 存在=true（表内共 14 条）`、`配置重载完成：…`、`进度存档就绪：1 名玩家`，本模组 WARN/ERROR 0。
- live jar 覆盖前已备份 `.r187.bak`（758197 B，= T-0180 构建），新 jar 760769 B。
- 问题行分支正常态不触发，仍属欠测（R186-c）。

## 2. 本轮发现：自建属性「挂到实体没有」只有一行启动日志（C135 转正为 C140）

| 项 | 现查事实 |
|---|---|
| 注册 vs 挂载 | `RedtaleAttributes` 类注释第 2 条：注册进 `ATTRIBUTE` 只是有类型；实体身上出现 `AttributeInstance` 必须走 `EntityAttributeModificationEvent`（`RedtaleProject.onEntityAttributes` → `RedtaleAttributes.onEntityAttributes:86-97`） |
| 现观测面 | 仅 `RedtaleAttributes.java:97` 一行启动日志（`属性挂载完成：N 个实体类型 × 66 条自建属性（实际新增 M 处）`），不可 `execute store result`、不进命令树 |
| 已有注册面命令的盲区 | `attrreg` 只读 `BuiltInRegistries.ATTRIBUTE`（66 条在表）；`entityreg` 只读 `DefaultAttributes.hasSupplier`（8/8 有 supplier）——**都不看 supplier 里有没有那 66 条** |
| 静默路径① | `EntityAttributeModificationEvent` 没挂上/晚于 bake ⇒ 8 原型 + 玩家缺整批自建属性，`MobSpec.attributes` 的 `ADD_VALUE` 落空、技能贡献恒 0，而 `attrreg`/`entityreg` 照绿 |
| 静默路径② | `RedtaleEntities.onAttributes`（`EntityAttributeCreationEvent#put`）给出的 supplier 若覆盖修补表 ⇒ 该原型整批缺，无人看见 |
| 静默路径③ | 逐条缺口（某个原型缺某几条）只报「有 supplier」「N×M」看不出来 |
| `javap` 取证 | `DefaultAttributes.getSupplier(EntityType)` 方法体先调 `CommonHooks.getAttributesView().get(type)`（NeoForge 改过的视图）；`AttributeSupplier#hasAttribute(Holder<Attribute>)` 为 `public`；`EntityAttributeCreationEvent#put` 同走该视图 ⇒ 命令读到的即实体创建时拿到的 supplier |

## 3. 派 T-0182（`/redtale attrattach`，C140）

- 新建 `core/command/AttributeAttachCommand.java`（≤150 行）+ `RedtaleCommand.java` **追加 1 行**挂载。
- 逐原型 `RedtaleEntities.ALL.values()` × 逐条 `RedtaleAttributes.customIds()`（`RedtaleAttributes.custom(path)` 取 holder）：`DefaultAttributes.hasSupplier` → `getSupplier(type).hasAttribute(holder)` 计数 `attached`；缺失记 `missing`，按原型汇总 `issues`（上限 `types`，不折行全列）。
- 首行逐字 `[redtale] 属性挂载面：原型 <types> 条 · 自建属性 <per> 条 · 已挂 <attached>/<total> 处`；`issues` 非空追加 `  问题：` 行；返回 `attached`。
- 卡面禁抄条数常数 `66`/`8`/`528` 与原型名，禁 `fromNamespaceAndPath`；`total = types * per` 由两份权威名单算出。
- 真机期望（下轮我跑）：单行逐字 `[redtale] 属性挂载面：原型 8 条 · 自建属性 66 条 · 已挂 528/528 处`，`rtattattach` 读数 **528**；与启动日志 `属性挂载完成：` 交叉核对。

## 4. 口径 §13.190（本轮三条）

| 编号 | 口径 |
|---|---|
| R188-a | **「注册表有」与「实体身上有」是两张表**：`BuiltInRegistries.*` 读的是注册表本身，`DefaultAttributes.getSupplier(type)` 读的是 NeoForge 的 `CommonHooks.getAttributesView()`；类注释写了「注册了不等于实体有」就必须有对应命令面，别拿「有 supplier」冒充「有属性」。 |
| R188-b | **覆盖型事件要按元素验、不能只验容器**：`EntityAttributeCreationEvent#put` 按类型整份替换 supplier ⇒ 只查 `hasSupplier(type)` 会被覆盖掩盖；判据要逐类型 × 逐条属性核 `hasAttribute`。 |
| R188-c | **启动日志里的「实际新增 M 处」不是机器判据**：它是事件当时的一次快照，事后任何覆盖/顺序变化都看不出来；只读命令必须从最终 `getSupplier` 视图重算。 |

## 5. 门禁与环境

- 七门禁全 0（`check_all` 93/93、`check_tasks` 182 卡 · 在制品 1、`check_contracts` 161、`check_docs` 203 份、rounds/ownership/checkall/commands 各 0）。
- 环境：构建 1 次（取锁/删锁）、测试服 1 启 1 停（`Done (2.342s)`，25567/25577 已释放）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar 备份 `.r187.bak`（758197 B）、计分板 `rtfxreg` 已清、无锁。

## 6. 收尾

`docs/ROUND-R188-ATTRATTACH.md`（本文）、PLAN §13 R188 + §13.190、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0181 VERIFIED + T-0182 OPEN + 池 C139 收口 / C140）、CONTRACTS §4.162、协作板 §3 三行。
