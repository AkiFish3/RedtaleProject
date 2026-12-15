# R187 · 验 T-0180（`/redtale itemreg` VERIFIED，1 启 1 停单行逐字 / 读数 14）+ 数出最后一张自负注册表 `ENCHANTMENT_ENTITY_EFFECT_TYPE` 无命令面 + 派 T-0181（`/redtale fxreg`）

时间：2026-12-15 16:4x~17:0x · 队列：S7（派单 + 验收） · 在制品：1/3 → **0** → 1/3（T-0181）
环境：构建 **1 次**（UP-TO-DATE 20s，取锁/删锁）· 测试服 **1 启 1 停**（`Done (2.034s)`）· **正式服未触碰**（25565/25575 = PID 46640，仅 netstat）

## 1. 验 T-0180（`/redtale itemreg` 物品 + 数据组件注册面）

### 1.1 三条验收

| 项 | 命令 | 判据 | 实测 |
|---|---|---|---|
| 构建 | `gradle build --offline`（取锁） | EXIT=0 | **EXIT=0**，`BUILD SUCCESSFUL in 20s`（UP-TO-DATE），锁已删 |
| jar 条目 | `unzip -l … \| grep -cE "core/command/ItemRegistryCommand\.class$"` | 1 | **1**（jar **758197 B**，md5 `03b8adf819f286a8c2af57e223d836e4`） |
| 形态 | `wc -l` | ≤150 | **88** |
| | `grep -c 'literal("itemreg")'` | 1 | **1** |
| | `grep -c "BuiltInRegistries.ITEM"` | 1 | **1** |
| | `grep -c "BuiltInRegistries.DATA_COMPONENT_TYPE"` | 1 | **1** |
| | `grep -c "ItemBase.values()"` | 1 | **1** |
| | `grep -c "ContentComponents.CONTENT.getKey()"` | 1 | **1** |
| | `grep -cE "\b14\b"` | 0（禁抄条数常数） | **0** |
| | `grep -cE "sword\|dagger\|axe\|hammer\|spear\|staff\|bow\|shield\|helmet\|chestplate\|leggings\|boots\|ring\|amulet"` | 0（禁抄基底名） | **0** |
| | `grep -c '"content"'` | 0（禁抄组件名字面量） | **0** |
| | `grep -cE "Files\.(write\|newOutputStream)\|writeString\|TagJson\|fromNamespaceAndPath"` | 0 | **0** |
| 门禁 | `check_commands` | `共 1 份命令树 · 0 条问题` | 逐字 |
| | `check_all` | `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` | 逐字 |
| 工作区 | `git status --porcelain -- src docs` | 3 条 | **3 条**；整体 **4 条**（jar 已跟踪） |
| 接线 | `RedtaleCommand.java:149` `.then(ItemRegistryCommand.node())` | 只多 1 行 | **+1 行** |

### 1.2 S8 复核项裁定（R187-a）

卡面禁基底名正则写的是裸子串 `ring`，会命中 Java 的 `String` / `StringBuilder` / `toString`（S8 实测 3 行）。S8 用 `var` + `Object` 类型 + 字面量 `+` 拼接规避，函数行为与类型完全等价（`TreeSet<Object>` 里装的仍是 `String`——`base.id()` 返 `String`）。**裁定：认可，零责任**；后续卡面的标识符禁词一律写 `\b(...)\b` 词边界，不写裸子串。

### 1.3 真机（1 启 1 停）

| 轮次 | 命令 | 输出 | 读数 |
|---|---|---|---|
| 首启（`Done (2.034s)`） | `redtale itemreg` | `[redtale] 物品注册面：注册表 14 条 · 基底名单 14 条 · 数据组件 1 条`（**单行**，第二行不出现） | — |
| | `execute store result score #rt rtitemreg run redtale itemreg` | 同上单行 | `#rt` = **14**（`scoreboard players get #rt rtitemreg` → `#rt has 14 [rtitemreg]`） |

- 计分板 `rtitemreg` 已 remove；`stop` 后 25567/25577 已释放（仅正式服 25565/25575 在 Listen，PID 46640 未触碰）。
- 启动日志同启交叉证据：`附魔实体效果注册：redtale_project:scripted 存在=true（表内共 14 条）`、`进度存档就绪：1 名玩家`（`latest.log:253-254`），本模组 WARN/ERROR 0。
- live jar 覆盖前已备份 `.r186.bak`（755068 B，= T-0179 构建），新 jar 758197 B。
- 问题行分支正常态不触发，仍属欠测（R186-c）。

## 2. 本轮发现：注册表面链最后一张表 `ENCHANTMENT_ENTITY_EFFECT_TYPE` 无命令面（C139）

| 项 | 现查事实 |
|---|---|
| 注册点 | `ScriptedEnchantmentEffect.java:134` `event.register(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, ID, () -> CODEC)`，唯一自定义条目 `redtale_project:scripted`（D32 四层附魔接口的**唯一**真实 `EnchantmentEntityEffect` 类型） |
| 现观测面 | 只有 `GameHooks.onServerStarted:66-71` 一行启动日志（存在 + 表内条数），不进 `/redtale` 命令树、不可 `execute store result` 断言 |
| 注册表面清单 | `ATTRIBUTE`（attrreg）/ `ENCHANTMENT`（enchantreg ×2）/ `ENTITY_TYPE`（entityreg）/ `DAMAGE_TYPE`（damagereg）/ `ITEM`+`DATA_COMPONENT_TYPE`（itemreg）/ `ENCHANTMENT_ENTITY_EFFECT_TYPE`（**本轮缺口**） |
| 静默路径① | `RegisterEvent` 晚于注册表冻结 ⇒ `scripted` 缺席，附魔 JSON5 的所有 `redtale_project:scripted` 效果加载失败，而源码/离线尺全绿 |
| 静默路径② | 本 ns 多出幽灵效果类型（残留 / 他人注册）无人看见 |
| 静默路径③ | `keySet()` 读不到本 ns 时无法与启动日志交叉核对 |

## 3. 派 T-0181（`/redtale fxreg`）

- 新建 `core/command/EnchantEffectRegCommand.java`（≤150 行）+ `RedtaleCommand.java` **追加 1 行**挂载（`ItemRegistryCommand.node()` 后）。
- 单面只读 `BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE`：本 ns 裸 path 收 `TreeSet`（`r`）；`containsKey(ScriptedEnchantmentEffect.ID)` 判定 `present`；反向路径 ≠ `ID.getPath()` 记多出；`issues` 空只打首行。
- 首行逐字 `[redtale] 附魔效果注册面：redtale_project 命名空间 <r> 条 · 脚本类型` +（`在位` / `缺失`）；有问题追加 `  问题：` + 全部 issues（≤ `r + 1`，不折行）；返回值 = `r`。
- 卡面禁抄：字面量 `"scripted"`、条数常数 `1`、`fromNamespaceAndPath`。
- 派前 `javap`（21.1.257 srg jar）：`BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE` = `public static final Registry<MapCodec<? extends EnchantmentEntityEffect>>`；`Registry#keySet()` → `Set<ResourceLocation>` / `containsKey(ResourceLocation)`；`ScriptedEnchantmentEffect.ID` = `public static final ResourceLocation`（本仓 `:53`）。
- 真机期望（下轮我跑）：首行逐字单行 + `rtfxreg` 读数 **1**，并与启动日志 `存在=true` 交叉核对。

## 4. 口径 §13.189（本轮三条）

| 编号 | 口径 |
|---|---|
| R187-a | **卡面禁词用词边界不写裸子串**：裸 `ring` 会命中 `String` / `toString` 等 Java 常用词，逼执行队列绕开正常类型名（`Object` / `var`）换零收益；标识符白/黑名单一律 `\b(...)\b`，提交卡面之前先在 `src/` 上实跑一遍 grep。 |
| R187-b | **已有日志行不等于有观测面**：启动日志只能人眼看，不能 `execute store result` 读数、不进命令树、离线尺不读；`R183-a` / `R186-a` 的判据是「一条只读注册表的命令」，日志行只是交叉证据。 |
| R187-c | **单条权威 ID 也能做对称负路径**：`ScriptedEnchantmentEffect.ID` 是唯一期望路径 ⇒ 前向 `containsKey` 报缺失、反向本 ns 裸 path ≠ `ID.getPath()` 报多出；`issues` 上界 `r + 1` 直接全打不折行，不引入折行上限常数。 |

## 5. 门禁与环境

- 七门禁全 0（`check_all` 93/93、`check_tasks` 181 卡 · 在制品 1、`check_contracts` 160、`check_docs` 202 份、rounds/ownership/checkall/commands 各 0）。
- 环境：构建 1 次（取锁/删锁）、测试服 1 启 1 停（`Done (2.034s)`，25567/25577 已释放）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar 备份 `.r186.bak`（755068 B）、计分板 `rtitemreg` 已清、夹具 `E:/tmp/r187` 已清、无锁。

## 6. 收尾

`docs/ROUND-R187-FXREG.md`（本文）、PLAN §13 R187 + §13.189、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0180 VERIFIED + T-0181 OPEN + 池 C138 收口 / C139）、CONTRACTS §4.161、协作板 §3 三行。
