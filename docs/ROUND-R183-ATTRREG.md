# R183 · 验 T-0176（`enchantreg <id>` VERIFIED）+ 数出属性「注册表面」零观测面 + 派 T-0177（`/redtale attrreg`）

时间：2026-12-10 06:0x · 队列：S7（派单 + 验收） · 在制品：1/3（T-0177）
环境：构建 1 次（EXIT=0，锁已删）· 测试服 **1 启 1 停**（`Done (2.208s)`）· 正式服未触碰（25565/25575 = PID 46640，仅 netstat 只读）

## 1. 验 T-0176（`enchantreg <id>` 单条查询）

### 1.1 三条验收

| 项 | 命令 | 判据 | 实测 |
|---|---|---|---|
| 构建 | `gradle build --offline`（取锁） | EXIT=0 | **EXIT=0**，`BUILD SUCCESSFUL in 28s`（compileJava UP-TO-DATE，S8 已构建过），锁已删 |
| jar 条目 | `unzip -l … \| grep -cE "core/command/EnchantRegistryCommand\.class$"` | 1 | **1**（jar 746489 B） |
| 形态 | `wc -l` | ≤200 | **68** |
| | `grep -c 'argument("id", …ResourceLocationArgument.id())'` | 1 | **1** |
| | `grep -c "runOne"` | 2 | **2** |
| | `grep -cE "Files\.(write\|newOutputStream)\|writeString\|TagJson"` | 0 | **0** |
| | `grep -c '附魔注册面：redtale_project 命名空间'` | 1 | **1**（no-arg 首行未被改） |
| 门禁 | `check_commands` | `共 1 份命令树 · 0 条问题` | 逐字 |
| | `check_all` | `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0` | 逐字 |
| 工作区 | `git status --porcelain -- src docs` | 2 条 | **2 条**；整体 **3 条**（jar 已跟踪） |

### 1.2 真机（1 启 1 停，两个独立计分板）

| # | 命令 | 输出 | 计分板读数 |
|---|---|---|---|
| ① | `redtale enchantreg redtale_project:deep_delve` | `[redtale] 附魔 redtale_project:deep_delve：已注册` | `rtregone` = **1** |
| ② | `redtale enchantreg redtale_project:zz_probe` | `[redtale] 附魔 redtale_project:zz_probe：未注册` | `rtregone` = **0** |
| ③ | `redtale enchantreg minecraft:sharpness` | `[redtale] 附魔 minecraft:sharpness：已注册` | `rtregone` = **1** |
| ④ | `redtale enchantreg`（无参回归） | `[redtale] 附魔注册面：redtale_project 命名空间 18 条` + `  deep_delve, deep_pierce, ember_bite, endless_quiver, frost_edge, heavy_impact, hunter_insight, master_angler…等 10 条` | `rtenchreg` = **18** |

- ①③ 证明「读的是运行期注册表」而不是本模组名单（`minecraft:sharpness` 命中）。
- ④ 两行逐字与 R182 完全一致 ⇒ T-0175 文案零改动（卡面硬约束）。
- 收尾：`stop` 后 25567/25577 无 LISTEN；`rtregone`/`rtenchreg` 已 `remove`；live jar 备份 `.r182.bak`。

## 2. 本轮最值钱：属性注册表也有「看得见 ≠ 生效」

`RedtaleAttributes` 类注释自认三条「必须知道的事实」，其中两条**全部零观测**：

| 事实 | 代码落点 | 静默后果 | 现有观测面 |
|---|---|---|---|
| ② 注册了 ≠ 实体有 / id 可解析 | `holder()` 对原版 id 走 `BuiltInRegistries.ATTRIBUTE.getHolder(id).orElse(null)` | id 写错 ⇒ 返回 `null`，调用方按约定判空 ⇒ 该属性贡献**恒 0**、无红无 WARN | 无 |
| ③ `setSyncable(true)` 必须显式调 | 1.21.1 `Attribute.syncable` 默认 `false` | 不调就不同步到客户端 ⇒ tooltip 拿**过期值**，直接踩 D20（显示与结算共用 `settle()`） | 无 |

现有全部观测**都在源码侧**：

- `tools/check_attrs.py` — 比「`ATTRIBUTE-REGISTRY.md` §2 ↔ `AttributeSpecs` ↔ lang」，三份**源码**；
- `/redtale attr list` — 打的也是 `AttributeSpecs` 表（源码侧顺序 + 分组）；
- 全仓 `grep 'BuiltInRegistries.ATTRIBUTE'` 只出现在 `RedtaleAttributes` 与 `holder()`，**没有一处命令读过运行期注册表**。

⇒ 这是 R181-a「看得见文件 ≠ 生效」的**第四面**具体化（前三面：配置面 / 产物面 / 附魔注册面）。属性比附魔更早被踩，因为它是 D12/D17 的数值总入口，错了不报错、只是数值全偏。

## 3. 派 T-0177（`/redtale attrreg`）

- **形态**：新建 `core/command/AttributeRegistryCommand.java`（≤150 行）+ `RedtaleCommand.java` 追加 1 行挂载，根级字面量 `attrreg`。
- **单面判据**（R181-b）：只读 `BuiltInRegistries.ATTRIBUTE` —— 不读配置、不读 JSON、不写盘、不打日志。
- **零复本**：条数不写进代码（卡面禁 `66`/`14` 常数），原版清单复用 `AttributeSpecs.vanilla()` 唯一权威。
- **派前 `javap` 四条断言**（21.1.257 srg jar）：

| 断言 | 实测 |
|---|---|
| `Registry#keySet()` | `public abstract Set<ResourceLocation> keySet()` |
| 取值口 | **`public abstract T get(ResourceLocation)`** —— **`getValue` 不存在** |
| `containsKey` | `public abstract boolean containsKey(ResourceLocation)` |
| `Attribute#isClientSyncable()` | `public boolean isClientSyncable()`（`syncable` 是 **private 字段**） |
| `BuiltInRegistries.ATTRIBUTE` | `public static final Registry<Attribute> ATTRIBUTE` |

- **14 条原版 id 现查**：全部是 1.21.1 现存 `minecraft:generic.*`（attack_damage / attack_speed / armor / armor_toughness / max_health / knockback_resistance / movement_speed / block_break_speed / jump_strength / safe_fall_distance / step_height / oxygen_bonus / luck / scale）。
- **期望读数**：自建 **66**（`c()` 63 + `cb()` 3）/ 未同步 **0** / 原版引用 **14/14**；返回值 66 供 `execute store result`。

## 4. 口径 §13.185

| 编号 | 口径 |
|---|---|
| R183-a | **源码面全绿 ≠ 运行期注册面正确**。启动期注册 / bake 型的任何面，源码尺只能证「表写对」，证不了「注册进去了、同步出去了」。属性 / 附魔 / `damage_type` / `EntityType` 各要一条读运行期注册表的只读命令；判据是「这条命令不读磁盘、不读配置」。 |
| R183-b | **访问器优先于字段**：写之前先 `javap` 看有没有 public 访问器。本轮 `Attribute#syncable` 是 private、`Registry#getValue` 根本不存在 —— 按记忆写直接编译失败。 |
| R183-c | **条数不写进代码，写进验收读数**：命令里出现 `66`/`14` 就是把唯一权威复制成第二份真相（C125/C126/C131 的同族坑）；期望值只放卡面与真机读数。 |

## 5. 门禁与环境

- 七门禁全 0：`check_all` **93/93 红 0**、`check_tasks` **177 卡 · 在制品 1**、`check_contracts` **156**、`check_docs` **198 份 / 729 引用**、`check_rounds` / `check_ownership` / `check_checkall` / `check_commands` 各 0。
- 构建 1 次（EXIT=0）；测试服 1 启 1 停；计分板已清；无锁；正式服未触碰。
- live jar：本轮覆盖前未先备份，事后从 `git 5d4b4ab:build/libs/redtale_project-0.1.0.jar` 恢复出 `.r182.bak`（**745890 B、md5 `0ea2f853…`，与 R182 记录的 live jar 同一份**）⇒ 备份结论成立，但顺序是「先覆盖后补备份」，下轮起改为「先 `cp` 备份再覆盖」。
