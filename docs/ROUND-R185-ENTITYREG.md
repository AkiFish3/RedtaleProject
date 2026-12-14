# R185 · 验 T-0178（`/redtale entityreg` VERIFIED，1 启 1 停 `8·8·8` / 读数 8）+ 裁 S8 折行上限（R185-a）+ 数出第四面 `damage_type` 注册表零观测面 + 派 T-0179（`/redtale damagereg`）

时间：2026-12-15 01:5x~02:0x · 队列：S7（派单 + 验收） · 在制品：1/3 → **0** → 1/3（T-0179）
环境：构建 **1 次**（UP-TO-DATE 26s，取锁/删锁）· 测试服 **1 启 1 停**（`Done (2.399s)`）· **正式服未触碰**（25565/25575 = PID 46640，仅 netstat）

## 1. 验 T-0178（`/redtale entityreg` 实体注册面）

### 1.1 三条验收

| 项 | 命令 | 判据 | 实测 |
|---|---|---|---|
| 构建 | `gradle build --offline`（取锁） | EXIT=0 | **EXIT=0**，`BUILD SUCCESSFUL in 26s`（UP-TO-DATE，S8 已构建过），锁已删 |
| jar 条目 | `unzip -l … \| grep -cE "core/command/EntityRegCommand\.class$"` | 1 | **1**（jar **752464 B**，md5 `fcc06893e77e7711b216c1a94ae51788`） |
| 形态 | `wc -l` | ≤150 | **90** |
| | `grep -c 'literal("entityreg")'` | 1 | **1** |
| | `grep -c "BuiltInRegistries.ENTITY_TYPE"` | 1 | **1** |
| | `grep -c "DefaultAttributes.hasSupplier"` | 1 | **1** |
| | `grep -c "RedtaleEntities.ALL"` | 1 | **1** |
| | `grep -cE '\b8\b'` | 0（禁抄条数常数） | **0** |
| | `grep -cE "Files\.(write\|newOutputStream)\|writeString\|TagJson\|fromNamespaceAndPath"` | 0 | **0** |
| 门禁 | `check_commands` | `共 1 份命令树 · 0 条问题` | 逐字 |
| | `check_all` | `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` | 逐字 |
| 工作区 | `git status --porcelain -- src docs` | 3 条 | **3 条**；整体 **4 条**（jar 已跟踪，同 R182~R184） |
| 接线 | `git diff -- RedtaleCommand.java` | 只多 1 行 | **+1 行**（`.then(EntityRegCommand.node())`，在 `AttributeRegistryCommand.node()` 之后） |

### 1.2 真机（1 启 1 停）

| 轮次 | 命令 | 输出 | 读数 |
|---|---|---|---|
| 首启（`Done (2.399s)`） | `redtale entityreg` | `[redtale] 实体注册面：注册表 8 条 · 原型名单 8 条 · 有默认属性 8 条`（**单行，第二行不出现**） | `rtentityreg` = **8** |

- `execute store result score #rt rtentityreg run redtale entityreg` 读数 **8**（返回值 = 注册表条数成立）。
- 职责边界：挂载面（实体身上是否真有 66 条自建属性）不在本卡（池 C135，S7 面）。
- 收尾：`scoreboard objectives remove rtentityreg` 已执行；`stop` 后 25567/25577 已释放；live jar 先备份 `.r184.bak`（749263 B）再覆盖（752464 B）。

### 1.3 S8 复核项裁定（R185-a）

S8 报卡面内部冲突：输出规范写「前 **8** 个标识」，禁止项写「**禁写 `8` 常数**」（唯一权威是 `RedtaleEntities.ALL`）。S8 实现取 `Math.min(issues.size(), listSize)`（`listSize = ALL.size()`，当前同为 8）。

**裁定：认可 S8 实现，卡面文案事故归 S7（零责任在 S8）**。原则：「数字不得写进代码」优先于展示文案里的「前 N 个」；折行上限取权威集合 `.size()`，具体数字只出现在验收读数（§13.185 R183-c 同源）。后续卡面凡出现「前 N 个」都要配一句「上限取权威集合 size」，不再留冲突。

## 2. 本轮发现：注册面第四面 `damage_type` 零观测面（C137）

R183-a 立的规矩是「属性 / 附魔 / `damage_type` / `EntityType` 各要一条读运行期注册表的只读命令」。R182~R185 收口了三个（`enchantreg` / `attrreg` / `entityreg`），**`damage_type` 这一面仍零运行期观测**：

| 项 | 现查事实 |
|---|---|
| 注册表性质 | **启动期 datapack registry**；jar 内 `data/redtale_project/damage_type/*.json` 实发 **3** 份：`skill_magical` / `skill_physical` / `verification_strike`（`unzip -l` 已核） |
| 现有覆盖位置 | 全在磁盘侧：`tools/check_damage_types.py` 读 `data/.../damage_type/*.json` 文件集合与配置引用；`tools/check_damage_whitelist.py` 读 `damage.json5` 白名单 |
| 唯一运行期读取点 | `DamageEffect.holder():147`：`level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(...).orElse(null)`，**只在施法时**查，失败 `warnOnce` + 回缺省类型 |
| 静默路径① | jar 数据包没加载 / 某份 json 坏掉 ⇒ 类型没 bake，离线尺照绿、磁盘文件照在，技能施放时才静默回落（不吃属性乘区） |
| 静默路径② | 数据包覆盖 / 多出 `redtale_project:` 伤害类型（历史残留）⇒ 源码与配置全绿、运行期多一条 |
| 文档第二份真相 | `docs/CONTRACTS.md:316` 写「冻结的伤害类型 skill_physical / skill_magical，**只有这两个**」，而 jar 实发 3 份（`:42` 另注 `verification_strike` 仅验收用）⇒ 运行期真实条数从未被机器读过 |

## 3. 派 T-0179（`/redtale damagereg`）

- 新建 `core/command/DamageTypeRegistryCommand.java`（≤150 行）+ `RedtaleCommand.java` **追加 1 行**挂载。
- 单面只读 `srv.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).keySet()`，过滤 `namespace == "redtale_project"` 收 `TreeSet<String>`（dict 序），输出首行 + 前 8 个裸 path（超出 `…等 k 条`，照 `EnchantRegistryCommand`），**返回值 = 自建条数**。
- 卡面禁抄条目名（`skill_physical` / `skill_magical` / `verification_strike`）与常数 `3`；不读配置、不读磁盘 ⇒ 复本假红结构性不可能（R181-b）。
- 派前 `javap`（21.1.257 srg jar）：`Registries.DAMAGE_TYPE` 是 `ResourceKey<Registry<DamageType>>`；`RegistryAccess#registryOrThrow(ResourceKey)` 是 default；`Registry#keySet()` → `Set<ResourceLocation>`；`MinecraftServer#registryAccess()` → `RegistryAccess$Frozen`（T-0175 同链真机已证）。
- 真机期望（下轮我跑）：`[redtale] 伤害类型注册面：redtale_project 命名空间 3 条` + `  skill_magical, skill_physical, verification_strike`，`rtdamagereg` 读数 **3**。

## 4. 口径 §13.187（本轮三条）

| 编号 | 口径 |
|---|---|
| R185-a | **卡面内数字冲突时以「禁第二份真相」优先**：展示文案「前 N 个」若与「禁止写死 N」冲突，实现取权威集合 `.size()` 作上限，N 只出现在验收读数；派单时两处必须引用同一权威，不许留给执行队列裁。 |
| R185-b | **文档里的「冻结集合 / 只有这几个」是第二份真相**：实测与制品不一致时（`CONTRACTS.md` 写「只有两个」而 jar 实发 3 份），以运行期注册表为准，文档应指向只读命令读数而不是继续列举；离线尺只读磁盘文件集合，证不了「注册成功」。 |
| R185-c | **干净首跑只证正常态，否定式分支（「第二行不出现」）是空真**：T-0178 问题行分支本轮真机未执行，不宣称已验证；要验问题行必须造出真问题夹具（本轮未造，属范围外欠测，如实记账）。 |

## 5. 门禁与环境

- 七门禁全 0：`check_all` **93/93**、`check_tasks` **179 卡 · 在制品 1**、`check_contracts` **158**、`check_docs` **200 份/…引用**、`check_rounds` / `check_ownership` / `check_checkall` / `check_commands` 各 0。
- 环境：构建 **1 次**（取锁/删锁）、测试服 **1 启 1 停**（`Done (2.399s)`，25567/25577 已释放）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar 备份 `.r184.bak`（749263 B）、计分板 `rtentityreg` 已 remove、夹具 `E:/tmp/r185`（`rcon.py` + server 日志）已清、无锁。

## 6. 收尾

`docs/ROUND-R185-ENTITYREG.md`（本文）、PLAN §13 R185 + §13.187、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0178 VERIFIED 追记 + T-0179 OPEN + 池 C136 收口 / C137）、CONTRACTS §4.159、协作板 §3 三行。
