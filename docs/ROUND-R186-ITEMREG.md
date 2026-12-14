# R186 · 验 T-0179（`/redtale damagereg` VERIFIED，1 启 1 停两行逐字 / 读数 3）+ 数出物品与数据组件注册面零观测面 + 派 T-0180（`/redtale itemreg`）

时间：2026-12-15 06:0x~06:4x · 队列：S7（派单 + 验收） · 在制品：1/3 → **0** → 1/3（T-0180）
环境：构建 **1 次**（UP-TO-DATE 23s，取锁/删锁）· 测试服 **1 启 1 停**（`Done (2.148s)`）· **正式服未触碰**（25565/25575 = PID 46640，仅 netstat）

## 1. 验 T-0179（`/redtale damagereg` 伤害类型注册面）

### 1.1 三条验收

| 项 | 命令 | 判据 | 实测 |
|---|---|---|---|
| 构建 | `gradle build --offline`（取锁） | EXIT=0 | **EXIT=0**，`BUILD SUCCESSFUL in 23s`（UP-TO-DATE），锁已删 |
| jar 条目 | `unzip -l … \| grep -cE "core/command/DamageTypeRegistryCommand\.class$"` | 1 | **1**（jar **755068 B**，md5 `3db16cd1ab85cdc805e337f545aad7e7`） |
| 形态 | `wc -l` | ≤150 | **54** |
| | `grep -c 'literal("damagereg")'` | 1 | **1** |
| | `grep -c "registryOrThrow(Registries.DAMAGE_TYPE)"` | 1 | **1** |
| | `grep -c "keySet()"` | 1 | **1** |
| | `grep -cE "\b3\b"` | 0（禁抄条数常数） | **0** |
| | `grep -cE "skill_physical\|skill_magical\|verification_strike"` | 0（禁抄条目名） | **0** |
| | `grep -cE "Files\.(write\|newOutputStream)\|writeString\|TagJson\|fromNamespaceAndPath"` | 0 | **0** |
| 门禁 | `check_commands` | `共 1 份命令树 · 0 条问题` | 逐字 |
| | `check_all` | `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` | 逐字 |
| 工作区 | `git status --porcelain -- src docs` | 3 条 | **3 条**；整体 **4 条**（jar 已跟踪） |
| 接线 | `RedtaleCommand.java:148` `.then(DamageTypeRegistryCommand.node())` | 只多 1 行 | **+1 行** |

### 1.2 真机（1 启 1 停）

| 轮次 | 命令 | 输出 | 读数 |
|---|---|---|---|
| 首启（`Done (2.148s)`） | `redtale damagereg` | `[redtale] 伤害类型注册面：redtale_project 命名空间 3 条` + `  skill_magical, skill_physical, verification_strike` | — |
| | `execute store result score #rt rtdamagereg run redtale damagereg` | 同上两行 | `#rt` = **3**（`scoreboard players get #rt rtdamagereg` → `#rt has 3 [rtdamagereg]`） |

- 计分板 `rtdamagereg` 已 remove；`stop` 后 25567/25577 已释放（仅正式服 25565/25575 仍在 Listen，PID 46640 未触碰）。
- live jar 备份 `.r185.bak`（752464 B，= T-0178 构建），新 jar 覆盖为 755068 B。

## 2. 本轮发现：物品 + 数据组件注册面零观测面（C138）

R183-a 起的四条注册表面链（附魔 / 属性 / 实体 / 伤害类型）已收口，但本模组另外两个**启动期冻结**注册表仍零运行期观测：

| 项 | 现查事实 |
|---|---|
| `Registries.ITEM` | `RedtaleItems` 按 `ItemBase.values()` 注册 **14** 个基底物品；运行期唯一消费点 `items/ItemFactory.java:111` `Item item = RedtaleItems.item(content.base())` |
| `Registries.DATA_COMPONENT_TYPE` | 本模组唯一自定义组件 `ContentComponents.CONTENT`（`redtale_project:content`） |
| `/redtale status` 的假象 | 打出的「N 个基底物品」取 `RedtaleItems.count()` = `BY_BASE.size()` **源码侧计数器**，不读注册表；即使某基底没注册进 `ITEM`，status 照样报 14 |
| 离线尺覆盖位置 | `check_items` / `check_equipment_slots` / `check_base_tables` 全在源码/配置侧，不读运行期 `BuiltInRegistries.ITEM` |
| 静默路径① | 某基底没注册进 `ITEM` ⇒ `ItemFactory` 建栈失败，status 照样 14、尺全绿 |
| 静默路径② | `ITEM` 注册表多出 `redtale_project:` 幽灵物品（残留/他人注册）⇒ 源码全绿运行期多一条 |
| 静默路径③ | `content` 组件类型没注册 ⇒ 全部内容物品 `ContentData` 取不到，无红无 WARN |

## 3. 派 T-0180（`/redtale itemreg`）

- 新建 `core/command/ItemRegistryCommand.java`（≤150 行）+ `RedtaleCommand.java` **追加 1 行**挂载。
- 两面只读（`BuiltInRegistries.ITEM.keySet()` + `BuiltInRegistries.DATA_COMPONENT_TYPE.keySet()`）：基底比对走「ns 过滤裸 path ↔ `ItemBase#id()`」，不拼 `ResourceLocation`；组件在位检查走 `ContentComponents.CONTENT.getKey().location()`。
- 输出首行 `[redtale] 物品注册面：注册表 <r> 条 · 基底名单 <b> 条 · 数据组件 <c> 条`；问题行折行上限取基底名单 `b`（R185-a），无问题只打首行。返回值 = `r`（ITEM 注册表自建条数）。
- 卡面禁抄：基底名、常数 `14`、字面量 `"content"`、`fromNamespaceAndPath`。
- 派前 `javap`（21.1.257 srg + neoforge-universal）：`BuiltInRegistries.ITEM` → `DefaultedRegistry<Item>`；`BuiltInRegistries.DATA_COMPONENT_TYPE` → `Registry<DataComponentType<?>>`；`Registry#keySet()` → `Set<ResourceLocation>` / `containsKey(ResourceLocation)`；`DeferredHolder#getKey()` → `ResourceKey`。
- 真机期望（下轮我跑）：`[redtale] 物品注册面：注册表 14 条 · 基底名单 14 条 · 数据组件 1 条` 单行，`rtitemreg` 读数 **14**。

## 4. 口径 §13.188（本轮三条）

| 编号 | 口径 |
|---|---|
| R186-a | **`/status` 里的源码侧计数器不等于注册表在位**：`RedtaleItems.count()` 这类 `MAP.size()` 报数只证明「声明了几条」，不能替代对运行期注册表的只读观测。凡启动期冻结注册表（ITEM / DATA_COMPONENT_TYPE 及其余），有一个算一个都要有独立读注册表的只读命令。 |
| R186-b | **一条命令只读多面时每面必须有独立负路径**：`ITEM` 缺基底 / 多出物品、组件缺失三条分支要各自可点名；只报一个合集条数等于没有观测。 |
| R186-c | **正常态单行输出只证正常态**：本轮 `itemreg` 问题行未真机执行（属欠测），不改退出码、不宣称已验证问题行。 |

## 5. 门禁与环境

- 七门禁全 0（见收尾实测：`check_all` 93/93、`check_tasks` 180 卡 · 在制品 1、`check_contracts` 159、`check_docs` 201 份、rounds/ownership/checkall/commands 各 0）。
- 环境：构建 1 次（取锁/删锁）、测试服 1 启 1 停（`Done (2.148s)`，25567/25577 已释放）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar 备份 `.r185.bak`（752464 B）、计分板 `rtdamagereg` 已清、夹具 `E:/tmp/r186`（`rcon.py` + server 日志）已清、无锁。

## 6. 收尾

`docs/ROUND-R186-ITEMREG.md`（本文）、PLAN §13 R186 + §13.188、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0179 VERIFIED + T-0180 OPEN + 池 C137 收口 / C138）、CONTRACTS §4.160、协作板 §3 三行。
