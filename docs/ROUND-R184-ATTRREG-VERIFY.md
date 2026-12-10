# R184 · 验 T-0177（`/redtale attrreg` VERIFIED）+ **新观测面上线首跑即抓出真 bug**（原版 id 写错：`generic.block_break_speed` → `player.block_break_speed`）+ 派 T-0178（`/redtale entityreg`）

时间：2026-12-10 18:1x~18:5x · 队列：S7（派单 + 验收） · 在制品：1/3 → **0** → 1/3（T-0178）
环境：构建 **2 次**（首跑 UP-TO-DATE 33s；改数据后 6s，均取锁/删锁）· 测试服 **2 启 2 停**（`Done (2.080s)` ×2）· **正式服未触碰**（25565/25575 只 netstat）

## 1. 验 T-0177（`/redtale attrreg` 属性注册面）

### 1.1 三条验收

| 项 | 命令 | 判据 | 实测 |
|---|---|---|---|
| 构建 | `gradle build --offline`（取锁） | EXIT=0 | **EXIT=0**，`BUILD SUCCESSFUL in 33s`（UP-TO-DATE，S8 已构建过），锁已删 |
| jar 条目 | `unzip -l … \| grep -cE "core/command/AttributeRegistryCommand\.class$"` | 1 | **1**（jar **749257 B**，md5 `1715268784442ca4dd11ba185b482048`） |
| 形态 | `wc -l` | ≤150 | **67** |
| | `grep -c 'literal("attrreg")'` | 1 | **1** |
| | `grep -c "BuiltInRegistries.ATTRIBUTE"` | 1 | **1** |
| | `grep -c "AttributeSpecs.vanilla()"` | 1 | **1** |
| | `grep -c "isClientSyncable"` | 1 | **1** |
| | `grep -cE '\b66\b\|\b14\b'` | 0（禁抄条数常数） | **0** |
| | `grep -cE "Files\.(write\|newOutputStream)\|writeString\|TagJson"` | 0 | **0** |
| 门禁 | `check_commands` | `共 1 份命令树 · 0 条问题` | 逐字 |
| | `check_all` | `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` | 逐字 |
| 工作区 | `git status --porcelain -- src docs` | 3 条 | **3 条**；整体 **4 条**（jar 已跟踪，同 R182/R183 裁定） |
| 接线 | `git diff -- RedtaleCommand.java` | 只多 1 行 | **+1 行**（`.then(AttributeRegistryCommand.node())`，在 `EnchantRegistryCommand.node()` 之后） |

### 1.2 真机（2 启 2 停）

| # | 轮次 | 命令 | 输出 | 读数 |
|---|---|---|---|---|
| ① | 首启（改数据前） | `redtale attrreg` | `[redtale] 属性注册面：自建 66 条 · 未同步 0 条 · 原版引用 13/14 可解析` + `  问题：minecraft:generic.block_break_speed` | `rtattrreg` = **66** |
| ② | 第二启（改数据后） | `redtale attrreg` | `[redtale] 属性注册面：自建 66 条 · 未同步 0 条 · 原版引用 **14/14** 可解析`（**只打首行**） | `rtattrreg` = **66** |

- ①②对比：返回值恒 66（返回值 = 自建条数，与问题数解耦，卡面设计成立）；首行 `13/14` → `14/14`；问题行从「有」到「无」（只打首行的否定式分支**真跑到了**，R181-c）。
- 收尾：`stop` 后 25567/25577 无 LISTEN；`rtattrreg` 已 `remove`；live jar 先备份 `.r183.bak`（746489 B）再覆盖（R183 事后补备份的教训）。

### 1.3 卡面预期 `14/14` vs 实测 `13/14` 的裁定

**S8 零责任，卡面数值是我写错的**：T-0177 卡面的 `14/14` 来自 R183 的一条推断 ——「14 条原版 id 现查全为 1.21.1 现有 `generic.*`」。那句话是**在源码侧对 `AttributeSpecs` 复读了一遍**，不是对原版注册表取证。实测证明第 14 条写错。

## 2. 本轮最值钱：新观测面**上线首跑**就抓出一条真 bug

| 项 | 内容 |
|---|---|
| 症状 | `minecraft:generic.block_break_speed` 在 1.21.1 **不存在** |
| 取证方式（第三方裁决） | `unzip` 服务端 `server-1.21.1-20240808.144430-srg.jar` 的 `net/minecraft/world/entity/ai/attributes/Attributes.class` → 常量池里是 **`player.block_break_speed`**（同批 `player.block_interaction_range` / `player.entity_interaction_range` / `player.mining_efficiency` 全是 `player.*`，`generic.*` 那批里没有 break_speed） |
| 受害落点 | `src/main/java/com/redtale/project/core/attr/AttributeSpecs.java:108`（`v("minecraft:generic.block_break_speed", …)`）+ `docs/ATTRIBUTE-REGISTRY.md:121`（§2 第 50 行） |
| 静默机制 | `RedtaleAttributes.holder(spec)` 走 `BuiltInRegistries.ATTRIBUTE.getHolder(id).orElse(null)` ⇒ **返回 null**，调用方按约定判空 ⇒ 该属性贡献恒 0，**无红、无 WARN**（C134 缺口正文，本轮被自己的尺抓个正着） |
| 影响面（诚实版） | **不是启动炸点**：`onEntityAttributes` 只遍历 `CUSTOM`（66 条自建），原版引用不进挂载循环 ⇒ 服务照起。当前仓内**无任何内容引用**这条 spec（`grep block_break_speed` 只命中文档与注释）⇒ 「将来谁写挖掘速度词条，谁的贡献恒 0」，属**潜伏**而非现症 |
| 反讽点（值得记） | `docs/ENCHANT-API.md:24` 与 `docs/DAMAGE-PIPELINE.md:103` **早就写对了** `minecraft:player.block_break_speed` —— 是代码抄错了文档，不是文档跟不上代码 |

### 2.1 修正（S7 自有面，`core/attr/` 不派 S8）

| 文件 | 改动 |
|---|---|
| `AttributeSpecs.java:108` | `minecraft:generic.block_break_speed` → `minecraft:player.block_break_speed`（1 处） |
| `docs/ATTRIBUTE-REGISTRY.md:121` | 同 id 同步（§2 表第 50 行；`check_attrs.py` 三向对账必须两边一起改） |
| 校验 | `check_attrs.py` → `共 3 份来源 · 0 条问题`；`check_all` → `93/93 红 0`；重建（6s）后真机 `14/14` |

- **`docs/ROUND-R183-ATTRREG.md:68` 的「全为 `generic.*`」一句不删**（历史轮次文档只记录当时状态），更正写在本轮 §1.3 与 §2。

## 3. 派 T-0178（`/redtale entityreg`，R183-a 的下一面）

`EntityType` 是本项目唯一还没运行期观测面的启动期注册表。现有覆盖全在源码侧：`check_mobs.py` / `check_mob_bases.py`（8 原型三份名单）、`MobSpec.BASES`（换 jar 的权威）、`RedtaleEntities.PROTOS`。运行期**零观测**：

| 静默路径 | 后果 |
|---|---|
| `TYPES.register(p.id(), …)` 若 id 与 `BASES` 漂移 | `MobSpawner` 返失败而 `Result` 无人读（C124 同族）⇒ 怪物永不出生、零 ERROR |
| `EntityType` 无 `AttributeSupplier`（`build` 未接属性） | 生成即抛/无属性（血量 0 之类），只在真机才炸 |
| 注册表里多出 `redtale_project:` 条目（历史遗留 / 改名未清） | 三份源码名单都绿，运行期多一条幽灵类型 |

### 3.1 派前 `javap` 证据（21.1.257 srg jar）

| 断言 | 结果 |
|---|---|
| `BuiltInRegistries.ENTITY_TYPE` | `public static final DefaultedRegistry<EntityType<?>>`（`DefaultedRegistry extends Registry`） |
| `Registry#containsKey(ResourceLocation)` / `keySet()` | 均存在（`keySet() → Set<ResourceLocation>`） |
| `DefaultAttributes.hasSupplier(EntityType<?>)` | 存在（另有 `getSupplier(EntityType<? extends LivingEntity>)`，本卡不用它 —— 见 §3.2） |
| `RedtaleEntities.ALL` | `Map<String, DeferredHolder<EntityType<?>, EntityType<RedtaleMob>>>`，8 条，本仓唯一注册权威 ⇒ 卡面禁抄 `8` |
| `EntityType#getKey()` | 走 `DeferredHolder#getKey().location()` 取 id，**不自己拼字符串** |

### 3.2 刻意划掉的一面（诚实标注）

「实体**身上**到底挂没挂这 66 条自建属性」需要**活的实体实例**（`living.getAttribute(holder)`），命令面拿不到；`DefaultAttributes.getSupplier(type).hasAttribute(...)` 是否已包含 `EntityAttributeModificationEvent` 的增量，`javap` 只能看到事件持有 `Map<EntityType, AttributeSupplier.Builder>`，**不能证明 bake 顺序**。⇒ 本卡只做「注册表 + `hasSupplier`」两面，挂载面另开池 **C135**（要在 `MobSpawner` 生成路径埋点，S7 面）。

## 4. 口径 §13.186（本轮三条）

| 编号 | 口径 |
|---|---|
| R184-a | **新观测面首跑读数与卡面预期不符时，先判「表错」还是「尺错」，裁决必须用独立第三方**。本轮两条候选病因（`AttributeSpecs` 抄错 / 命令比错），裁决证据来自**原版 jar 常量池**，不是拿我们自己的两份抄本互比 —— 互比只能得出「两份不一致」，指不出哪份对。 |
| R184-b | **「外部 id 存在性」的断言不许落在我方源码上**。R183 写「14 条全为 1.21.1 现有 `generic.*`」，实际是在 `AttributeSpecs` 里复读自己；凡断言 X 存在于**外部制品**（原版 / NeoForge / 前置模组），取证必须在那个制品上（jar 字节码、registry dump、真机读数）。 |
| R184-c | **数据修正后必须同机同命令复跑取证**，跨轮次比会混进其它改动。本轮 `13/14 → 14/14` 是同一台测试服、同一条命令、只差一个 id 字符；若跨轮次比，无法排除「别的东西也改了」。 |

## 5. 门禁与环境

- 七门禁全 0：`check_all` **93/93**、`check_tasks` **178 卡 · 在制品 1**、`check_contracts` **157**、`check_docs` **199 份/…引用**、`check_rounds` / `check_ownership` / `check_checkall` / `check_commands` 各 0。
- 环境：构建 2 次（锁取删）、测试服 **2 启 2 停**（`Done (2.080s)` ×2，25567/25577 已释放）、**正式服未触碰**（25565/25575 仅 netstat）、live jar `.r183.bak`（746489 B）、计分板 `rtattrreg` 已 remove、夹具 `E:/tmp/r184`（`rcon.py` + 两份 server log）已清、无锁。

## 6. 收尾

`docs/ROUND-R184-ATTRREG-VERIFY.md`（本文）、PLAN §13 R184 + §13.186、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0177 VERIFIED 追记 + T-0178 OPEN + 池 C134 收口 / C135）、CONTRACTS §4.158、协作板 §3 三行。
