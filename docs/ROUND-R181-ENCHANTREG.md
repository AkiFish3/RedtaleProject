# R181 · 2026-12-09 · 补 R180 台账（T-0174 复验）+ 派 T-0175（附魔**注册表面** `/redtale enchantreg`，第三张网）

工作目录 `E:/RedtaleProject`。全离线本轮（无 Java 改动 ⇒ 未构建、未启测试服；正式服未触碰，25565 无监听）。

> **台账补记**：R180（2026-12-08 11:2x，提交 `1aadaa8` + `bed86ed`）把 T-0174 验成了 `[VERIFIED]` 并交付了 jar，但**只留了卡面证据**，`docs/ROUND-R180-*.md`、`PLAN.md` §13、`docs/ROUNDS.md` 行都没落 —— 那轮在提交后中断。本轮把卡里三条验收**全部原样重跑**（读数与 R180 一致），台账补在这里，不再单开 R180 文档（`check_rounds` 只做索引↔文件 1:1，不要求轮次连续）。

## 1. 补验 T-0174（`check_enchant_product_content.py` 的 id 层回填）→ VERIFIED 维持

| 项 | 实测（R181 重跑） |
|---|---|
| ① 真机基线（我跑） | `--config E:/server-test/config/redtale_project/enchantments --datapack E:/server-test/world/datapacks/redtale_project` → 逐字 `共 17 条配置 · 17 份对账 · 0 条问题` EXIT=0 |
| ① 无参 | `共 17 条配置 · 0 份对账 · 0 条问题` EXIT=0 |
| ② 夹具基线 | `1 条配置 · 1 份对账 · 0 条问题` EXIT=0 |
| ② A 同 id 两份（带 `--datapack`） | `shared: 重复定义（a.json5 / b.json5），跳过内容比对` / `2·0·1` / EXIT 1 |
| ② A′ 同 id 且**不带** `--datapack` | 同一条 / `2·0·1` / EXIT 1（重复定义与产物面无关，R178-b 落点正确） |
| ② B trim | `id: " redtale_project:shared "` → `1·1·0` EXIT=0（T-0172 的假红 `shared : 产物缺` 已消除） |
| ② C `id: 5` | `n.json5: id 类型不符（已跳过）` / `0·0·1` / EXIT 1 |
| ② D `Bad/Path` | `u.json5: id 不是合法 id（已跳过）` / `0·0·1` / EXIT 1 |
| ③ 形态 | `check_all` 逐字 `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`；`wc` **174** ≤200；`def main`=1；禁词 0；`py_compile` 静默；`git status` 0 条（R180 已提交） |
| ④-D1 `--config <不存在>` | `配置目录读不到` + `0·0·1` EXIT=1，无栈 |
| ④-D2 坏档 | `z.json5: 解析失败：Expecting property name enclosed in double quotes: line 2 column 1 (char 29)` + `0·0·1` |
| ④-D3 产物坏 JSON | `产物 bad 不是合法 JSON：… (char 16)` + `1·0·1` |
| ④-D4 `id: "   "` | trim 空 ⇒ 回落文件名 → `e: 产物缺（配置有、datapack 没有）` + `1·0·1`（**未**误报类型不符） |
| ④-D5 `id: " shared "` | 补默认 ns 后正常比对 → `1·1·0` EXIT=0 |
| ④-D6 同 id + datapack 不存在 | **只** 1 条 `datapack 读不到` + `2·0·1`（缺 datapack 时早退，不叠加重复定义） |
| ④-D7 T-0172 旧反事实 A | `shared: max_level 不一致（配置 2 · 产物 3）` 恰 1 条 / `1·1·1`（`compare()` 三规则未被 id 层改动波及） |

结论：**S8 零偏差，VERIFIED 维持**。D6 的实测口径（早退时不叠加重复定义）为本轮新记录，写入 §13.183。

## 2. 本轮最值钱：附魔有**三张网**，第三张（注册表）至今没人看得见

R171-b 立的口径是「配置面与产物面是**两张网**」——一条卡在 `E:/server-test/config/redtale_project/enchantments/*.json5`，一条卡在 `world/datapacks/redtale_project/data/redtale_project/enchantment/*.json`。两条网都有尺 / 都有命令：

| 面 | 载体 | 现有观测面 |
|---|---|---|
| 配置面 | live 的 17 份 `*.json5` | `/redtale config drift`（jar↔live）、`config drift` 返回码 |
| 产物面 | datapack 的 18 份 `*.json`（含 `frost_edge` 残留） | `/redtale datapack enchant`（集合）、`/redtale enchant list`（清单）、`check_enchant_product_content.py`（内容） |
| **注册面** | **`registryAccess().registryOrThrow(Registries.ENCHANTMENT)` 里真正生效的 18 条** | **无。零。** |

注册面是**唯一一面真正影响玩法**的：附魔的 `effects` 由注册表里的 `Enchantment` 实例挂到物品上，产物文件只是它的来源。而这一面**只在服务端启动时 bake 一次**——`/redtale reload` 重生成的是文件，不是注册表。R154-c 的「新增附魔必须重启」四度复现（R154 → R155 → R156 → R158），每次都是靠原版 `/enchant` 报 `Can't find element` 才发现，**没有任何一条本模组的观测面能把它变成一句话**。

顺线核过三处，确认「没人读注册表」不是错觉：

- `EnchantListCommand:26` 的类注释原文：「读**生成结果**而非配置……**不写盘、不打日志、不碰附魔注册表**」——运营最常用的那条命令，明确不覆盖这一面；
- `DatapackDriftCommand` 只比文件名 stem；`WeaponAttrDriftCommand` 是另一条管线；`ConfigDriftCommand` 只比 jar 默认↔live 文件；
- 93 把离线尺**全部**跑在磁盘文件上（`check_all` 不可移植到运行期），一条也摸不到注册表。

后果是可量化的：`reload` 后产物 18→19、注册表仍 18，`enchant list` 会列 19 条、`datapack enchant` 报「仅产物有 1」，运营据此以为新附魔上线了 —— 而游戏里那一条根本不生效。**这条缝正好卡在「看得见」与「生效」之间，且现有的两张网都只能看到「文件变了」。**

## 3. 派 T-0175（池 C132，在制品 1/3）

`core/command/EnchantRegistryCommand.java`（新建 ≤200 行，纯只读）+ `RedtaleCommand.java` **只加 1 行**（`WeaponAttrDriftCommand.node()` 之后）。`/redtale enchantreg`：只列 `redtale_project` 命名空间的注册表路径，**返回值 = 条数**（供 `execute store result` 断言）。

**为什么判据可以零复本**（这是本卡能交给 S8 的前提）：它**只读一面**——注册表。不读配置（不需要复写 `resolveId` 的三分支，R179-a 的坑不可能重演）、不读产物文件（不需要复写 `convert()` 的三规则，R178-a 的坑也不可能重演）。判据就是一次 `keySet()` 过滤，唯一可写错的地方是「命名空间过滤写歪」，而这由返回值自证：条数是 18 还是 0，真机一跑就知道。

**派前现查（`javap`，21.1.257）**——不猜 API：

| 断言 | 证据 |
|---|---|
| `MinecraftServer#registryAccess()` 存在且返回 `RegistryAccess$Frozen` | `javap net.minecraft.server.MinecraftServer` → `public net.minecraft.core.RegistryAccess$Frozen registryAccess();` |
| `registryOrThrow` 是 default 方法 | `javap net.minecraft.core.RegistryAccess` → `public default <E> Registry<E> registryOrThrow(ResourceKey<? extends Registry<? extends E>>)` |
| `Registries.ENCHANTMENT` 是 `ResourceKey<Registry<Enchantment>>` | `javap net.minecraft.core.registries.Registries` → `public static final ResourceKey<Registry<Enchantment>> ENCHANTMENT;` |
| `Registry#keySet()` 返回 `Set<ResourceLocation>` | `javap net.minecraft.core.Registry` → `public abstract Set<ResourceLocation> keySet();` |
| 本仓已有同族写法（不引入新范式） | `DamageEffect:147` `registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)`、`ContentItem:199` `MOB_EFFECT` |

挂载口选**根级字面量** `enchantreg`，不往 `enchant` 下挂 `registry`：`EnchantListCommand.node()` 是 VERIFIED 文件，R172-b 明令「不往别人 VERIFIED 的 `node()` 里塞分支」。名字刻意不用 `enchant registry` 的简写冲突（`enchant` 已有 `list` / `obtain` 两个子命令）。

**真机验收设计（我跑，S8 不跑）——这才是本卡的重点**：

1. 新 jar 首启：`/redtale enchantreg` 条数 **== 同一时刻 `/redtale enchant list` 的条数**（当前两侧均 18；R179 实测产物 18 / 配置 17，`frost_edge` 是产物侧残留）。两侧同源的正常态必须相等，否则说明注册面读错了。
2. **核心反事实（「必须重启」的第一次可断言证据）**：live 加一份 `enchantments/zz_probe.json5` + `/redtale reload` ⇒ 产物面 19、`enchant list` 19 条，而 `enchantreg` **仍 18**。这就是 R154-c 四度复现那句话的数字形态。
3. 删探针 + 重启 ⇒ 回到 18（产物侧 `zz_probe` 残留由 `datapack enchant` 的 orphan 面报，不归本卡）。

预期真机读数我会在验收时逐字记录；若与「两侧相等」不符，先按 R179-b 查夹具（探针是否真被生成 / 是否被 `resolveId` 拒），再判卡。

## 4. 口径（§13.183）

| 编号 | 口径 |
|---|---|
| R181-a | **「看得见文件」和「生效」之间要单独一张网**。配置面 / 产物面都是磁盘，磁盘变了不等于注册表变了；只读磁盘的观测面在「bake 型注册表」（附魔、`damage_type`、任何 datapack 驱动的 registry）上**系统性偏乐观**。凡「改了配置得重启」的语义，都必须有一条读**运行期注册表**的观测面，否则每次只能用靶场（原版 `/enchant` 报错）反推。 |
| R181-b | **只读一面的卡才是可以交给 S8 的卡**。本卡把「配置↔产物」的复本风险整段绕开：不读配置、不读产物 ⇒ 两个已知假红来源（R179-a 的 id 三分支、R178-a 的 `convert()` 三规则）**结构上不可能发生**。派单时优先找这种「单面读 + 自证返回值」的形态，而不是把双面比对交给没有设计上下文的执行队列。 |
| R181-c | **早退分支的读数要真跑一遍再写口径**。T-0174 卡面写「同 id + datapack 不存在 → 只 1 条 `datapack 读不到`（不叠加）」，实测是 `2·0·1`（`条配置` 仍计 2）——「只 1 条问题」是对的，「不叠加」指的是**不叠加键级差异**，重复定义在早退路径上根本不执行。凡「不叠加」「不重复」这类否定式措辞，验收时必须实测并写成「哪些分支在早退前不会执行」。 |

## 5. 门禁与环境

七门禁全 0：`check_all` **93/93 红 0**、`check_tasks` **175 卡 · 在制品 1**、`check_contracts` **154**、`check_docs` **196 份/725 引用**、`check_rounds` / `check_ownership` / `check_checkall` / `check_commands` 各 0。

环境：**未构建**（无 Java 改动，本轮只派单不写码）、**未启测试服**（全离线）、**正式服未触碰**（25565 无监听）、夹具 `E:/tmp/r181fx` + `E:/tmp/r181fx_nope` 已删、`tools/__pycache__` 已清、无锁。

## 6. 收尾与下轮

- 收尾：`docs/ROUND-R181-ENCHANTREG.md`、PLAN §13 R181 + §13.183、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0174 追记复验行 + T-0175 OPEN + 池 C132）、CONTRACTS §4.155、协作板 §3 三行。
- 下轮：**构建 + 测试服两启两停**验 T-0175（首启 `enchantreg` == `enchant list`；加 `zz_probe` + reload 后 `enchant list` +1 而 `enchantreg` 不变；删探针重启回原值）。M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120（`config sync` 可写出口）/ C124 / C108（二档附魔，卡 D-02）待拍板。
