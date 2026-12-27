# CONTRACTS · 冻结接口面（S8 只读）

> 改动这份文件 = 改契约，**只能 S7 在 S 轮里改，或者开 `Q-` 让 Aki 拍**。S8 读到不一致就停下写 `NEED-S7:`。
> 为什么冻结：这些 id / 字段名一旦进存档或进其它 mod 的解析，改名就是坏档。加一条要换 jar（`D17`）。

## 1. 三条铁律

1. **注册表项启动期冻结**：`Attribute` / `DataComponentType` / `EntityType` / 脚本原语类型，加一个就是一次发版。
2. **id 只增不减不改名**：属性 `redtale_project:<snake_case>`；内容 id 由配置给，不进注册表。
3. **内容不进注册表**：装备身份在 `ContentData` 里，物品注册 id 只有 14 个基底（`ItemBase`）。加一件新装备 = 加一份 JSON5。

## 2. 模块与包

| 包 | 职责 | 状态 |
|---|---|---|
| `com.redtale.project.core.attr` | 属性注册、spec、来源拆解、攻速 applier | 有 |
| `com.redtale.project.core.math` | `StatValue` / `Settle` / `Caps` / `Sanity` / 曲线 | 有 |
| `com.redtale.project.core.damage` | L2 乘区、白名单、trace、暴击入口（R9） | 有 |
| `com.redtale.project.core.command` | `/redtale` 子命令 | 有 |
| `com.redtale.project.core.config` | JSON5 解析、配置目录 | 有 |
| `com.redtale.project.core.datapack` | 运行期生成数据包的启用（R8）+ **`TagJson`（tag / JSON 写手，幂等，R39）** | 有 |
| `com.redtale.project.core.hook` | 事件接线（脚本 trigger / 攻速 / 乘区 / tooltip / 暴击 / 物品更新刷新点 ①②③ + `UpgradeSweep` ④） | 有 |
| `com.redtale.project.core.script` | 脚本层三张注册表 + builtin | 有 |
| `com.redtale.project.items` | `ContentData` / 基底 / 解析 / 建栈 / tooltip / `ContentItem`（唯一物品行为类，R15）/ `Repairer`（修理唯一结算点，R16） | 有 |
| `com.redtale.project.enchants` | 附魔 schema → datapack（`EnchantmentGenerator`，R21 起接进 reload）+ 唯一自定义效果 `ScriptedEnchantmentEffect`（R21） | 有 |
| `com.redtale.project.core.skill` | `SkillSpec` 纯解析（T-0021）+ `SkillRegistry` 不可变快照（R28）+ `SkillCooldowns` 冷却表（T-0022）+ 技能引擎 `SkillEngine`（R29，M5-A 主体） | 有：`RedtaleCore.skills()` / `skillEngine()`（引擎**跨 reload 存活**） |
| `com.redtale.project.mobs` | `MobSpec` 纯解析（T-0030）+ `MobRegistry` 不可变快照（R36）+ `RedtaleMob`（实体类骨架，8 原型共用）+ `RedtaleEntities`（8 个 `EntityType` 注册，R37）+ **`MobSpawner`（配置 → 实体：属性 / 体积 / 六槽装备 / 名称标签，R38）** + **`MobEntityTags`（`undead:true` 的原型追加进 `#minecraft:undead`，R39）** + **`MobSkillCaster`（怪物技能释放，R40）** + **`SpawnReplacer`（自然刷怪替换执行层，L3，R48）**。M6 四条链路齐全（生成 / 技能 / 掉落 / 刷怪替换） | 有：`RedtaleCore.mobs()`（`mobs/*.json5`，`describe()` 进 reload 日志）；`RedtaleEntities.byBase(base)` / `baseIds()`（实体 id = `MobSpec.BASES` 的八个字符串，R37-b）；`MobSpawner.spawn(level,x,y,z,def)` → `Result`（§4.22） |
| `com.redtale.project.core.progression` | 等级/经验/职业（M7）：`ExpCurve` 曲线纯函数（T-0038，L1）+ `ProgressSpec` 定义解析（T-0039，L2）+ **`ProgressRegistry` 快照（R44，L2，属性键过 80 条表并归一）+ `ProgressRules`（`progression.json5`）** + `ProgressStore` 存档 `SavedData`（R43，L3）+ **`ProgressService` 服务层（R45，L4：经验分配 / 等级派生 / 按级属性下发）**；技能树（D25）：`SkillTreeSpec` 解析（T-0045，L1）+ **`SkillTreeRegistry` 快照（R50，L2：classes 对齐 jobs/ 按 path 比、unlock_skill 对齐 skills/、属性键归一）** | 有：`RedtaleCore.progress()`（`ProgressRegistry`）/ `progressRules()` / **`skillTrees()`（`SkillTreeRegistry`，R50）**；`ProgressStore.get(server)` / `factory()`、`ProgressService.award/applyAttributes/mainLevel` 直接可用；契约见 `docs/PROGRESSION.md` / `docs/SKILL-TREE.md` |

S8 只在卡指定的包内新建文件；新建包需卡上写明。

## 3. 注册 id 清单

| 类别 | id | 说明 |
|---|---|---|
| 组件 | `redtale_project:content` | 唯一内容组件（`ContentData`） |
| 自建属性 | `redtale_project:<snake>` × 66 | 见 `docs/ATTRIBUTE-REGISTRY.md` §2，**不得增删改名** |
| 原版属性引用 | `minecraft:<...>` × 14 | 同上表「落点 = 原版」行 |
| 脚本 effect | `message` / `console_log` / `heal`（R24）/ `damage`（R27）/ `buff`·`damage_aoe`·`debuff`（R32）/ `knockback`·`pull`（R33）/ `stun`（R34）/ `dash`（R37）/ `projectile`（R39）/ `grant_exp`（R46） | `ScriptRegistries` 注册 |
| 脚本 condition | `always` / `health_below` / `chance` | 同上 |
| 脚本 trigger | `manual` / `player_join` | 同上 |
| 伤害类型 | `redtale_project:verification_strike` | 仅验收用（`scaling: never`） |
| 附魔实体效果类型 | `redtale_project:scripted` | **M4 唯一**自定义 `EnchantmentEntityEffect`（D32）；字段 `script`（ResourceLocation）+ `args`（CompoundTag，缺省空） |
| 附魔（L0） | `redtale_project:<配置文件名的 path>` | 由 `enchantments/*.json5` 生成，**不是手写 datapack**；加一个 = 写一份 JSON5 + 重启 |

命令根：`/redtale`，现有子命令 `attr` / `speed` / `damage` / `crit` / `items` / `content list` / `item scan` / `item upgrade` / `item sweep` / `use probe` / `repair` / `repair probe` / `socket` / `socket list` / `socket insert <index> <gem>` / `socket extract <index>` / `socket probe` / `give` / `tooltip` / `whitening` / `reload` / `status` / `list` / `fire`。

`use probe [内容id]` = D23 消耗品端到端：`FakePlayer` 真调一次 `ItemStack#use`，回显效果 / 饱食 / 扣件 / 冷却 / 第二遍拦截（`only_when_hungry` 另跑一组饱食 20/20 看门槛）。不带 id 时取第一个带 `use` 段的内容。

`item sweep` = D33 第 ④ 个刷新点的手动重排（`/redtale reload` 成功后会自动排一次；启动期不排）。分帧执行，命令只负责排队并把区块数回显给执行者。

`item upgrade` = D33 的写回入口：给**执行者自己**的背包 + 末影箱逐格跑 `ItemUpgrader.ensure`，回显 `扫描 / 升级 / 已最新 / 孤儿`。必须玩家上下文（控制台报 `A player is required`）。

`repair <slot>` = 修理管理员入口：用背包里第一件带 `repair` 段的内容物品修指定槽位；`repair probe [内容id]` = 磨刀石端到端三组（受损 / 满耐久 / 不可损坏），FakePlayer 真调 `ItemStack#use`。

## 4. 数据字段（改字段 = 改契约）

`ItemContent`（配置侧，**16 字段**）：`id` / `base` / `name` / `durability` / `rarity` / `weaponAttributes` / `stats` / `stripVanillaEffects` / `rev` / `source` / `consumable`（R15，`ConsumableSpec.Spec`，`null` = 不是消耗品）/ `repair`（R16，`RepairSpec.Spec`，`null` = 不是修理物品）/ `sockets`（R19，`SocketSpec.Layout`，缺省 `Layout.EMPTY`）/ `gem`（R19，`SocketSpec.Gem`，`null` = 不是宝石）/ `setId`（R20，`set_id`，空串 = 不属于任何套装；**定义型字段**，改它要 `rev`+1） / `abilities`（R30，`abilities[]`，每条带命名空间的技能 id，**定义型字段**，改它要 `rev`+1；右键施放**第一条**，空列表 = 不是技能载体）

`ContentData`（运行时组件，**12 字段**）：`content_id` / `content_rev` / `schema` / `set_id` / `upgrade_level` / `rolled_stats` / `rolled_keys` / `affixes` / `abilities` / `weapon_attributes` / `sockets`（R18，`List<String>`，`""` = 空孔）/ `gem_stats`（R18，`Map<String,Double>`）

- 新字段一律 `optionalFieldOf(..., 默认值)`，旧物品缺字段取默认。
- `rolled_stats` 是**这一件实例**的最终值，tooltip / 结算 / `/redtale attr` 三处读同一份（`D22`）。
- `stats` 一律 `ADD_VALUE`（自建属性基值 0，乘算恒 0，见 R5-a）。
- **`rev` 是发布纪律**（D33）：改任何定义型字段（`name` / `rarity` / `durability` / `weapon_attributes` / `stats` / `strip_vanilla_effects`）
  都必须把该 json5 的 `rev` +1，否则存量物品不会更新，而且**不报错**。
- `schema` 是**组件结构版本**（当前 `ContentData.CURRENT_SCHEMA = 2`，R18 从 1 升上来加了 `sockets` / `gem_stats`），改字段名/语义时 +1，并在 `ItemUpgrader` 里加迁移分支。`ItemUpgrader.SCHEMA` **引用** `ContentData.CURRENT_SCHEMA`，不得写第二份字面量。
  > **codec 事实**：`optionalFieldOf("schema", CURRENT_SCHEMA)` 在值等于默认值时不写字段 → 组件里**没有** `schema` 键 = 当前版本，显式写着 `schema:1` 的才是旧版。验迁移看「字段消失」。
- `sockets` / `gem_stats` 是**玩家资产**（M3）：`ensure` 迁移时原样带出，**不重算、不清空**。孔数变化引起的截断/补空孔由镶嵌结算负责（R18-a）。
- 迁移只重建**定义型字段**；`rolled_stats` / `affixes` / `abilities` / `upgrade_level` 是玩家资产，**任何情况下不得自动重算**（D33 / `docs/ITEM-UPDATE.md` §4.3）。
- **`rolled_keys` 语义（D33）**：只有真 roll 出来的键才写进去。迁移时——
  键在 `rolled_keys` → 保留旧值；键不在 → 取**新定义**的值；键在新定义里没了 → 丢弃并记日志；
  遍历旧键集，所以新定义新增的键不会自动出现在老物品上。**M2 词条系统落地前该列表恒空。**
- 迁移重算面板的**唯一入口**是 `ItemFactory.applyDefinition(stack, content, effectiveStats, warnings)`；
  不要另写第二份「按属性建 modifiers」的逻辑（会与白板化规则漂移）。

### 4.1 武器动作命名空间（D33，2026-11-16 放开）

| 配置文件名 | 生成到 |
|---|---|
| `weapon_attributes/<path>.json5` | `data/redtale_project/weapon_attributes/<path>.json` |
| `weapon_attributes/<ns>__<path>.json5` | `data/<ns>/weapon_attributes/<path>.json`（覆盖外部，必 WARN） |

- 内容侧 `weapon_attributes: "x"` 等价于 `"redtale_project:x"`（`WeaponAttributesGenerator.normalizeRef`）。
- **没有**对应配置文件的外部 id 一律跳过、不告警（用它 jar 内的内置项是常态）。
- 校验：ns `[a-z0-9_.-]+`、path `[a-z0-9_./-]+`、禁 `..`。

### 4.2 物品更新 API（D33，R12 定稿）

```java
ItemUpgrader.plan(ContentData current, ItemContent definition) -> Diff   // 纯函数，无 MC 依赖（R11 起归 S7）
ItemUpgrader.ensure(ItemStack stack) -> Result                           // 唯一写回点
enum Status { NOT_CONTENT, UNCHANGED, UPGRADED, ORPHAN }
```

- `ORPHAN`（定义已删）**一个数值都不改**，只让调用方去标红（§4.4）。
- 重建时取值分派在 `ensure`：`rolled_keys` 里的留旧值，其余跟**新**定义；定义里删掉的键丢弃并逐个 `LOG.info` 记账。
- 词条只删「定义里已不存在」的 id，**且词条表为空时原样保留**。
- 手写 `redtale_project:content` 组件时，`rolled_stats` 的键必须是**归一后的全名**（`minecraft:generic.attack_damage`）。
- **五个刷新点**（R17 补第 ⑤）：①登录 ②开容器 ③区块加载 ④`/redtale reload` 后分帧全扫（`UpgradeSweep`）⑤**结算路径惰性兜底**——`DamageLayer#ensureAttackerMainHand` 在 L2 乘区里对攻击者主手调一次 `ensure`（只主手；**不放 tooltip**，客户端也触发；异常按旧版结算；`UPGRADED` 且是 `ServerPlayer` 时 `broadcastChanges()` 一次）。

### 4.3 消耗品 `use` 段（D23，R15 定稿）

```java
ItemContent.consumable() -> ConsumableSpec.Spec        // 解析期落地，null = 不是消耗品
ContentItem#use(Level, Player, InteractionHand)        // 非护甲基底唯一行为入口（10 件）
ScriptEngine.runCalls(List<ScriptCall>, ScriptContext) // 跑「物品自带脚本」，不经 trigger/condition
```

- **不落进 `ContentData`**：右键时按 `contentId` 现查定义 → 改 `use` 段 + `/redtale reload` 对存量物品生效，**不必 rev+1**。
- **只能挂非护甲基底**（`sword`…`shield` / `ring` / `amulet`）。护甲基底是 `ArmorItem`，`use()` 语义为穿戴 → 解析期告警并丢弃 `use` 段。
- 客户端 `use()` 返回 `CONSUME` 不动任何状态；服务端负责效果 / 饱食 / `ItemCooldowns` / 扣件 / `use.script`。
- `consume: only_when_hungry` 在 `FoodData#needsFood()` 为假时返回 `FAIL`（不扣件、不进冷却）。
- 14 基底里**没有食物基底**：先复用 `amulet` 顶外观（Q-016 待拍板：加第 15 基底要换 jar）。

### 4.4 修理段 `repair`（D23 第二半，R16 定稿）

```java
ItemContent.repair() -> RepairSpec.Spec               // 解析期落地，null = 不是修理物品
Repairer.apply(Spec, ItemStack) -> Result            // 唯一结算点（命令与右键同一段代码）
Repairer.matches(Spec, ItemStack) -> boolean         // targets: #tag / ns:path / 裸串=内容 id
Repairer.pickTarget(Player, Spec, ItemStack tool)    // 副手优先 → 背包里损伤最重的一件
ContentItem#useRepair(...)                           // 非护甲基底唯一右键入口
```

- 与 `use` 段同口径：**不进 `ContentData`**，右键按 `contentId` 现查 → 改配置 + `/redtale reload` 对存量物品生效，不必 `rev`+1。
- `targets` 为空 = 不限制（任意可损坏物品）。三种写法：`#ns:tag`（原版物品标签）/ `ns:path`（物品注册 id）/ 裸串（内容 id）。
- `mode: amount` 修固定点数，`percent` 按**最大耐久**比例；`wanted <= 0` 按「已满」处理（不静默成功）。
- **失败不收钱**：只有 `APPLIED` 且 `consume_item` 才扣工具；创造模式不扣。
- 护甲基底一并丢弃 `use` 与 `repair`（右键语义是穿戴）。

### 4.5 孔位段 `sockets` 与宝石段 `gem`（M3，R17 定稿）

schema 全文见 `docs/ITEM-MODEL.md` §5，这里只冻结接口名：

```java
SocketSpec.parseLayout(JsonObject root, String source, List<String> warnings) -> SocketSpec.Layout
SocketSpec.parseGem(JsonObject root, String source, List<String> warnings)    -> SocketSpec.Gem | null
//   Layout(int count, List<String> types)  —— types 长度恒等于 count；count ∈ [0,6]
//   Gem(String type, int tier, String exclusiveGroup, Map<String, StatValue> stats)

AffixPools.parseStats(JsonObject root, String path, List<String> warnings) -> Map<String, StatValue>
AffixPools.normalizeKey(String raw) -> String | null
//   R17 由 private 升 public（**包装方法，零行为变更**）：宝石 / 套装的 stats 必须走同一条
//   解析与归一规则，否则同一属性两种写法会往同一个 modifier id 加两条（面板翻倍，R11-b）
```

- 孔位在**物品定义**里（`sockets.count` / `sockets.types`），宝石是**另一件内容物品**（`gem` 段）。
- 镶嵌结果落 `ContentData.sockets[]`（`""` = 空孔）+ `ContentData.gem_stats{}`（codec 键 snake_case；Java 字段名 `gemStats`）；**宝石数值不并进 `rolled_stats`**（拆宝石要能扣准，见 `ITEM-MODEL.md` §5.1）。
- 套装是独立文件 `sets/*.json5`，物品只写 `set_id`；件数加成是派生值，写固定 modifier id `redtale_project:set/<setId>/<count>`。
- `SocketSpec.Gem` 的 `stats` 由 `AffixPools.parseStats(gemObj, …)` 产出（把 `gem` 对象当 root 传），**不许另写一份 stats 解析**。
- **R19 状态（第 4 步已落地）**：`ItemContent.sockets()` / `ItemContent.gem()` 已接；`ItemFactory.build` 按布局**填空孔**；
  镶嵌 / 取出的唯一结算点是 `Socketer`（见 §4.6）；`ensure` 迁移时按新定义**补空孔**并**重算 `gem_stats`**。
- 孔数**只补不截**：定义把孔数改小不自动截断（截断 = 销毁玩家资产），`ensure` 只逐条记账要求管理员先 `socket extract`。
- 套装解析器（T-0014，R20 `VERIFIED`）：`SetSpec.parseAll(List<ConfigFile>, List<String>) -> Map<String, Definition>` / `SetSpec.activeBonuses(Definition, int wornPieces) -> List<Bonus>`；`activeBonuses` 返回**所有** `count <= wornPieces` 的档（不是只取最高档）。件数下发见 §4.7。

### 4.6 镶嵌结算 `Socketer`（M3 第 4 步，R19 定稿）

```java
Socketer.insert(ItemStack stack, int index, String gemContentId) -> Result   // 唯一镶嵌入口
Socketer.extract(ItemStack stack, int index) -> Result                       // 唯一取出入口
Socketer.solve(List<String> sockets) -> Map<String,Double>                   // gemStats 的唯一算法
Socketer.aligned(List<String> sockets, int count) -> List<String>            // 只补空孔、不截断
Socketer.accepts(String socketType, String gemType) -> boolean               // 任一侧 any 即可镶
enum Status { APPLIED, NOT_CONTENT, NO_SOCKETS, INDEX_OUT_OF_RANGE, NOT_A_GEM,
              TYPE_MISMATCH, EXCLUSIVE_CONFLICT, EMPTY_SLOT }
record Result(Status status, String affectedGemId, Map<String,Double> gemStats, String message)
//   affectedGemId：镶嵌 = 被替换下来的旧宝石（没有则空串）；取出 = 取下的宝石
```

- **面板 id 必须分开**：内容数值用 `redtale_project:content/<属性>`，宝石数值用 `redtale_project:gem/<属性>`。
  同一个 id 在 `AttributeMap` 里是「后加覆盖先加」，同属性既有词条又有宝石时会凭空少一块（R19 实测 7 + 2.1 = 9.1）。
- **取宝石 = 重算整张表**（`solve`），不是「减去那颗宝石的数」；`StatValue` 按 `ItemFactory.ITEM_LEVEL` 取当前等级值。
- 互斥组在 `insert` 拦一次、`solve` 再挡一次（先出现的生效）——后者防手写组件的数据。
- 被替换 / 被取出的宝石由**调用方**退回（`/redtale socket` 造一件新宝石塞背包，满了丢脚下）；结算层不碰背包。
- 失败一律**物品逐字未变**：所有校验都在写之前。

### 4.7 套装件数下发 `SetBonus`（M3 第 6 步，R20 定稿）

```java
SetBonus.worn(Player) -> List<ItemStack>                       // 固定 6 格：护甲 4 + 主手 + 副手
SetBonus.counts(List<ItemStack>) -> Map<String,Integer>         // 纯函数，按**内容 id** 去重（同一件戴两份只算一件）
SetBonus.countOf(Player, String setId) -> int                   // 命令 / tooltip / 结算共用的唯一口径
SetBonus.apply(Player) -> int                                   // 唯一写属性的地方；返回改写的 modifier 个数
SetBonus.clear(Player)                                          // 移除该玩家全部套装 modifier（登出 / reload）
SetBonus.applyAll(MinecraftServer) -> int
SetBonus.activeOf(Player, String setId) -> List<SetSpec.Bonus>   // 生效档（升序）
SetBonus.declaredCounts(SetSpec.Definition) -> List<Integer>     // 定义里声明过的档位数（「先整段移除」用）
SetBonus.modifierId(String setId, int count) -> ResourceLocation // redtale_project:set/<setId>/<count>
SetBonus.amount(Player, String setId, int count, AttributeSpec) -> double
SetBonus.slotOf(ItemBase) -> EquipmentSlot                      // EquipmentSlotGroup → 实际槽位（无公开反查）
```

- 数值一律 `ADD_VALUE`、**固定 modifier id**、**先按声明档位整段移除再加**（R20-c）。件数签名没变时 `apply` 直接返回 0，不碰属性（R20-e）。
- 装备变化**不是单点事件**（背包点击 / 快捷栏 / 被打掉 / 死亡掉落都改装备）→ `GameHooks` 每 20 tick 复核一次。
- 套装数值**永不进 `ContentData`**（R20-b）；`ContentData.set_id` 只是「归属」，由 `ItemFactory.build` 写、`ItemUpgrader.ensure` 取**新定义**的值（R20-a）。
- 命令：`/redtale set`（我的件数）/ `set list` / `set info <id>` / `set sync`（立刻重算）/ `set probe`（FakePlayer 0→1→2→1→0 端到端）。


### 4.8 附魔动作层 `ScriptedEnchantmentEffect`（M4 / D32，R21 定稿）

```java
package com.redtale.project.enchants;

public record ScriptedEnchantmentEffect(String script, CompoundTag args)   // R22：纯字符串 id，不是 ResourceLocation
        implements EnchantmentEntityEffect {
    public static final ResourceLocation ID;      // redtale_project:scripted，固定
    public static final MapCodec<ScriptedEnchantmentEffect> CODEC;
    public static void register(IEventBus modBus); // 走 RegisterEvent，不是 DeferredRegister
}
```

L0 JSON 里的形态（`data/<ns>/enchantment/<path>.json` 的 `effects` 内）：

```json
{ "type": "redtale_project:scripted", "script": "enchants/soul_reap", "args": { "heal_ratio": 0.08 } }
```

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 组件 id | `redtale_project:scripted` | 已进注册表，**改名 = 所有引用它的 L0 附魔失效** |
| 字段名 | `script` / `args`（`args` 可省） | 改字段名 = 已生成的 datapack 全部解析失败 |
| `script` 的语义 | L3 脚本的 **action id**（`scripts/*.json5` 里的 `id`），按字符串全等查找 | 找不到只 WARN 一次，附魔仍生效、只是没有执行体（V10） |
| 传给脚本的变量 | `args` 的每个标量键 + `enchant_level`（int）+ `enchant_item`（ItemStack）+ `enchant_pos`（Vec3）+ `attacker`（LivingEntity，R24）+ `affected`（Entity，R24，同时是 `ctx.target()`） | 脚本读 `vars` 拿参数；复合/列表类型的 args 原样放 NBT 标签，脚本自己认 |
| 失败策略 | 一切异常在 `apply` 内吃掉 | 外抛会打断原版伤害/事件链（`post_attack` 一次可达 5 个目标） |
| `script` 的**类型** | `Codec.STRING`（R22 改） | 曾用 `ResourceLocation.CODEC`：裸 id `enchants/soul_reap` 被补成 `minecraft:enchants/soul_reap`，与脚本 id 永不相等 → **附魔生效、执行体静默不跑、零日志** |
| `apply` 的第 4 参 | `affected` 实体（`post_attack` 下是**受害者**，不是攻击者）；攻击者武器在 `EnchantedItemInUse.itemStack()` | 当成攻击者会写出「自己打自己」的执行体（R22-c） |
| 占位符 | `%player%` / `%var.<key>%`；未定义的键**原样保留** | 附魔 `args` → `vars` → effect 文本；保留原样才能看出写错的键（R22-b） |

### 4.9 伤害观测 API `DamageTrace`（M1 / R22 扩）

```java
package com.redtale.project.core.damage;

public final class DamageTrace {
    public static void skip(String damageType, double base);   // R22：白名单外也留进场值
    public static List<Double> recentPassthrough();            // 最近 8 次「原样通过」的进场值，新的在后
    public record Entry(String damageType, double base, double percent, double factor,
                        double value, boolean overflow) {}
    public static List<Entry> recent();   // 只含白名单内（redtale_project:*）的结算
}
```

`/redtale damage` 现在多打一行 `  最近放行进场值（旧→新）：[8.0, 10.0, ...]`。
**这是没有客户端时唯一的数值对账手段**：同怪同武器换一级附魔，看这串数字的差（R22-d）。

### 4.10 基底附魔归属 `EnchantableTags`（M4，R23 定稿）

```java
package com.redtale.project.enchants;

public final class EnchantableTags {
    // datapackRoot / reload 的全量配置 / 告警出口；返回「新建或内容变化」的文件数
    public static int generateAll(Path datapackRoot, List<ConfigFile> configs, List<String> warnings);
    static Map<String, List<String>> vanillaTags();   // tag 名 → 本方块 id（已排序）
    static List<String> tagsFor(ItemBase base);       // 单一基底的归属
}
```

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 写在哪 | `data/minecraft/tags/item/enchantable/<名>.json`，`"replace": false` | 改成 `true` = **覆盖**原版与其它 mod 的同名 tag，等于改别人的数据（R22-e 的红线只针对 replace；追加是标准做法，SimplySwords / Farmer's Delight 都这么做） |
| 哪 7 个 tag | `sharp_weapon` / `weapon` / `fire_aspect` / `bow` / `armor` / `equippable` / `durability` | 少一个 = 对应那批附魔对我们的基底报 `cannot support` |
| 归属映射 | 剑=4；匕首/斧/锤/矛/法杖=3（sharp_weapon+weapon+durability）；弓=bow+durability；盾=durability；四件甲=armor+equippable+durability；饰品=durability | 映射跟着 `ItemBase` 走（基底是代码不是内容）；加第 15 种基底要改这张表并换 jar |
| 空互斥 tag | 配置里 `exclusive_set: "#redtale_project:..."` 而文件不存在 → 生成 `values: []` | 不生成就每局刷 `Not all defined tags ... are present in data pack`；生成空 = 暂无互斥，要互斥请手填 |
| 幂等 | 内容与磁盘一致就**不写**（mtime 不动） | 每次 reload 都重写会让整包反复重载，且 `git diff`/备份全是噪点 |
| 生效时机 | tag 是**资源**：`/reload` 即生效；只有附魔注册表要重启 | 与 R21-c 的「附魔要重启」不同层，别混 |

### 4.11 脚本上下文与 `heal` 原语（M4，R24 定稿）

```java
package com.redtale.project.core.script;

public final class ScriptContext {
    public static ScriptContext ofServer(MinecraftServer server);
    public static ScriptContext ofPlayer(ServerPlayer player);
    public static ScriptContext ofEntity(Entity caster, Entity target);   // R24：施法者 + 受害者
    public Entity target();          // 本次触发的作用对象，可为 null
    public boolean hasTarget();
    public ScriptContext target(Entity target);
}
```

```java
package com.redtale.project.core.script.builtin;

public final class HealEffect implements EffectType {   // id = "heal"
    // args.target: caster(缺省) | target
    // args.ratio: 按目标最大生命的比例  args.per_level: 每级追加比例  args.flat: 固定点数
}
```

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 原语 id | `heal`（进 `ScriptRegistries`，启动期冻结） | 加/改名 = 换 jar；已有 `scripts/*.json5` 引用的 id 一旦消失，脚本加载期报「未知 effect」→ 该条脚本整体不生效 |
| `target` 取值 | `caster` 缺省：玩家走 `player()`，生物施法者走 `vars.attacker`；`target`：走 `ctx.target()`（`post_attack` 下是受害者） | 语义写反 = 给被打的人回血（实测两根分支都跑通，见 R24 日志） |
| 回血口径 | `flat + 目标最大生命 × (ratio + per_level × (等级-1))` | 等级取 `vars.enchant_level`，缺失当 1。**不是**「按打出伤害的比例」——`post_attack` 的组件签名不带伤害值（R24-a） |
| 异常保护 | 负数归零、`1e9` 硬顶、目标死亡只跳过、目标缺失 WARN 一次 | D16 口径：只留异常保护，不做平衡钳制 |
| 日志 | `[script] heal · <名> <前> → <后>（+<delta>，等级 N，目标 caster|target）` | 验 V9 的唯一证据；没有这行 = 链路某一段断了 |

### 4.12 伤害类别池 `MultiplierRules.Category`（M5 / Q-018，R26 定稿）

```java
public record MultiplierRules(List<String> damageTypes, boolean passthroughExternal,
                              List<String> percentAttributes,
                              Map<String, List<String>> conditionalAttributes,
                              List<Category> categories) {
    public record Category(String match, List<String> attributes) {}
    public List<String> attributesFor(String damageTypeId);   // first-match → 命中类别的池；未命中 → percentAttributes
    public boolean appliesTo(String damageTypeId);            // 白名单，语义不变
}
```

| 项 | 值 | 理由 |
|---|---|---|
| 冻结的伤害类型 | `redtale_project:skill_physical` / `redtale_project:skill_magical`（`data/redtale_project/damage_type/*.json`） | 启动期 datapack registry。**技能分轴只用这两个**，加技能不新增类型（D17 / R26-a）。jar 另发 `verification_strike`（仅验收用，见 §冻结表上方「伤害类型」行）；运行期真实条数以 `/redtale damagereg` 读数为准（R185-b：文档列举不算权威） |
| 类别表顺序 | 声明顺序 **first-match** | 允许「先给 `redtale_project:*` 一刀，再给具体类型例外」，不用写排除语法 |
| 未命中 | 回落 `percent_attributes` | 非技能伤害（`verification_strike` 等）原有行为不变（R26-c） |
| 条件乘区 | **不跟着分轴**，两类共用 `conditional_attributes` | 一个池相加、一次 `Settle.settle`；复制两份必漏改（R26-b） |
| 关掉分轴 | `category_attributes: []` | 配置可退，不改代码 |
| 显示 | `ContentTooltip` 仍读 `percentAttributes`（未命中池）；分轴后的 tooltip 待 M5-B 接 `abilities` 时按技能类型取 | 免得白板武器在 tooltip 上显示法术池 |

### 4.13 技能冷却表 `SkillCooldowns`（M5-A，R26 派单 T-0022）

```java
package com.redtale.project.core.skill;

public final class SkillCooldowns {
    public static int effectiveTicks(int cooldownTicks, double reduction);  // reduction 夹 [0,0.9]，结果 ≥1（cd>0 时）
    public boolean ready(UUID player, String skillId, long nowTick);
    public long remaining(UUID player, String skillId, long nowTick);       // 到期顺手清理
    public void start(UUID player, String skillId, int cooldownTicks, double reduction, long nowTick);
    public boolean tryStart(UUID player, String skillId, int cooldownTicks, double reduction, long nowTick);
    public int prune(long nowTick);
    public void clear(UUID player);
    public void clearAll();
    public int size();
}
```

**纯类**：零 `net.minecraft.*` / `net.neoforged.*` import，时间由调用方传 tick，可在 `selftest` 里直接测。
键必须是 `(UUID, 技能 id)`——按玩家名记账会让改名成为清冷却的手段（R25-b）。

### 4.14 `damage` 原语（M5-A，R27 定稿）

```java
package com.redtale.project.core.script.builtin;

public final class DamageEffect implements EffectType {   // id = "damage"
    public static final String DEFAULT_TYPE = "redtale_project:skill_physical";
    // args.amount: 白值（必填，>0）  args.damage_type: 缺省 DEFAULT_TYPE  args.radius: 不支持（>0 → WARN 忽略）
}
```

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 原语 id | `damage`（进 `ScriptRegistries`，启动期冻结） | 加原语 = 换 jar（D17）；已有 `skills/*.json5` / `scripts/*.json5` 引用会加载期报未知 effect |
| 数值口径 | **只 `hurt(src, amount)`，绝不 `setAmount`** | 写绝对值等于绕过属性池：`physical_damage` / 条件乘区对技能全失效，且有无属性时数值不可对账（SKILLS §5 红线 1） |
| 伤害类型 | 缺省 `skill_physical`；法术技能**必须显式写** `skill_magical` | 忘写不报错，但法术会去吃物理百分比池 → 「堆法伤没反应」且日志无提示（SKILLS §5 第 4 条）。类型不在注册表 → 回缺省 + WARN 一次；连缺省都没有（数据包没加载）→ 退 `level.damageSources().generic()` + WARN，**本次不吃乘区** |
| 打谁 | `ctx.target()`（技能释放的被命中实体 / `post_attack` 的受害者）；没有就跳过 + WARN 一次 | 本原语**不**退回打自己（退回 `player()` 只会误伤施法者） |
| 施法者 | `player()` 优先，其次 `vars.attacker`（生物施法者） | 只影响记账与死亡文案，不影响数值 |
| `radius` | **不支持**，>0 → WARN 一次并忽略 | 范围伤害是 `damage_aoe`（第 2 条）的语义；两原语共用一个参数必然有人写错（R27-a） |
| 异常保护 | 缺省/非数字/负数 → 跳过 + WARN 一次；`1e9` 硬顶 | D16：只留异常保护，不做平衡钳制 |
| 观测 | `[script] damage · <名> <前> → <后>（白值 N，类型 msgId，已结算|被原版拦下）` | 端到端验收入口：`/redtale damage hit probe [amount]` 一次跑五组（零属性 / +25% 物理 / 法术只堆物理 / +50% 法术 / 未知类型回缺省） |

### 4.15 附魔可获取性 tag `EnchantObtainTags`（M4 / V4，R27 定稿）

```java
package com.redtale.project.enchants;

public final class EnchantObtainTags {
    public static int generateAll(Path datapackRoot, List<ConfigFile> configs, List<String> warnings);
}
```

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 三条 tag（**写死**，不从配置读） | `minecraft:in_enchanting_table` / `tradeable` / `on_random_loot` | 缺一条 = 附魔台刷不出 / 村民不卖 / 战利品不掉（V4 过不了）。从配置读等于允许内容侧静默关掉获取途径 |
| 写法 | `data/minecraft/tags/enchantment/<tag>.json`，`replace: false` **追加** | `replace: true` 会抹掉原版与其它 mod 的同名 tag（R23-a 红线） |
| 取值来源 | `enchantments/*.json5` 的 `id` 字段；不含 `:` 或非字符串 → WARN 跳过 | **不按文件名猜命名空间**：文件名→id 的映射是 `EnchantmentGenerator` 的语义，复制一份必然漂 |
| 空集行为 | 仍写三份空 `values` | 语义 = 「清场」。删光附魔时不清 tag 会留下指向不存在 id 的条目，数据包加载报 Unknown entry |
| 幂等 | 文本逐字相等 → 不写、不改 mtime | reload 每次都改写 mtime 会触发整包重载 |
| 时机 | 只在 `RedtaleCore.reload()` 里跑；tag 是**资源**层，`/reload` 即生效（不用重启） | 与 `enchantment`（启动期 registry）不同层：加附魔要重启，改 tag 不用（R23 两条时机） |

### 4.16 技能引擎 `SkillEngine`（M5-A，R29 定稿）

```java
package com.redtale.project.core.skill;

public final class SkillEngine {
    public enum Status { CAST, NO_SKILL, NO_PLAYER, CONDITION, COOLDOWN, NO_MANA }   // NO_MANA = R35
    public record Result(Status status, String skillId, int remainingTicks, int effects, String failedCondition) {
        public boolean cast();
    }
    public static final double AIM_RANGE = 8.0D;

    public SkillCooldowns cooldowns();
    public ManaPool mana();                                                  // R35：跨 reload 存活
    public Result cast(net.minecraft.server.level.ServerPlayer player, String skillId);
    public static double maxManaOf(net.minecraft.server.level.ServerPlayer player);      // R35
    public static double manaRegenOf(net.minecraft.server.level.ServerPlayer player);    // R35
    public static double manaCostReduction(net.minecraft.server.level.ServerPlayer player); // R35
    public void syncMax(net.minecraft.server.level.ServerPlayer player);     // R35：属性上限变了才写
    public double tickMana(net.minecraft.server.level.ServerPlayer player);  // R35：每 tick，ticks=1
    public String manaText(net.minecraft.server.level.ServerPlayer player);  // "法力 42.0/100.0"
    public String noManaText(net.minecraft.server.level.ServerPlayer player, double rawCost);
    public static String cooldownText(String skillId, int remainingTicks);   // "技能 <id> 冷却中：<N> tick"
    public static net.minecraft.world.entity.Entity aimedTarget(net.minecraft.server.level.ServerPlayer player);
}
```

**顺序是硬约束**（R29-a + R35-c）：③ conditions 全 true → ④a `cooldowns().remaining(...)`（**只查不记**）
→ ④b `mana.spend(...)`（`NO_MANA` 在这里返回，冷却**未记**）→ ④c `cooldowns().start(...)` → ⑤ `runCalls`。
条件不过**不记冷却**、冷却不过**不跑 effects**。未知 condition type 跳过（与 `ScriptEngine#passConditions` 同口径，
解析层按 R28-d 不校验原语）。目标来自视线 raycast `AIM_RANGE` 格（只认活体、排除自己），打不中就是 null，
由 `damage` 原语自己跳过 + WARN（R29-c）。

命令：`/redtale skill list` · `cast <id>`（要玩家，取 UUID）· `probe <id>`（FakePlayer + 木桩牛，A/B 两组数值对照，
会 `cooldowns().clear()`，**验收工具不进玩法路径**，R29-e）· `cd <id>`（只读剩余冷却）· `info <id>`（只读全貌：条件/效果
逐条标注册状态 + 被哪些内容绑定，R31 补）· `mana`（自己那管蓝：当前/上限/回蓝/减免/在册人数，R35）·
`mana set <current> [max]`（运维写回，R35）· `mana probe <id>`（FakePlayer 六组：扣蓝 / 累减 / 蓝不够不扣且不记冷却 /
消耗降低 50% / 回蓝 20 tick / 上限跟属性且不补蓝，R35）。

`ScriptEngine.runCalls` 另有 `(calls, ctx, String owner)` 重载（R29-d）：技能传 `"技能 <id>"`，日志不再是「物品脚本的 effect」；
旧的两参版委托并传 `"物品脚本"`，行为零变更。

### 4.17 物品绑定技能 `abilities` + 冷却减免（M5-B，R30 定稿）

```java
// 配置（items/*.json5）—— 定义型字段，改它要 rev+1
abilities: ["redtale_project:gale_slash"]       // 数组；坏项只跳过自己并告警

// 解析（ItemContent.parse → parseAbilities）
ItemContent.abilities() -> List<String>         // 不可变；不校验技能是否存在（R28-d）

// 写入 / 迁移
ItemFactory.build(content, random)              // ContentData.abilities = content.abilities()
ItemUpgrader.ensure(stack)                      // 重建时取**新定义**的 abilities（与 set_id 同口径）

// 右键（ContentItem#use，分支优先级固定）
use 段 → repair 段 → abilities.get(0) → 什么都不做
    CAST      → CONSUME
    COOLDOWN  → FAIL + 「技能 <id> 冷却中：<n> tick」
    CONDITION → FAIL + 「技能 <id> 条件不满足（<type>）」
    NO_SKILL  → PASS + 一条 WARN（配置漂移不吞物品）

// 冷却减免（M5-B 后半）
SkillEngine.cooldownReduction(ServerPlayer) -> double   // 读 redtale_project:cooldown_reduction，异常归零
SkillCooldowns.effectiveTicks(cd, reduction)            // 夹 [0, 0.9]，结果地板 1 tick（唯一换算点）
```

- **只放第一条**：一键全放等于「按一下掏空家底」；多技能选择是键位绑定（M5-C）。
- `ContentData.abilities` 字段**早就在**（M0 起），本卡之前恒空 —— 所以 schema **不变**（仍 2），不需要迁移。
- 探针：`/redtale skill use "<内容id>"`（FakePlayer 真调 `ItemStack#use`，四组：A 施放 / B 冷却拦截 / C 无 abilities 不放 / D 减免 50%）。

### 4.18 M5-C 原语批次一：`buff` / `damage_aoe` / `debuff`（R32 定稿）

三个原语都只吃 `com.redtale.project.core.script` 包 + 原版类，**不 import `RedtaleCore`**；参数非法一律 WARN 后 return，绝不抛。

| 原语 | 参数（缺省见括号） | 打谁 / 圈心 | 硬约束 |
|---|---|---|---|
| `buff` | `target`(`caster`) · `effect`（**必填**）· `amplifier`(0，0~255) · `duration_ticks`(200，1~72000) | `target:target` → `ctx.target()`；否则 `ctx.player()`；再否则 `vars.attacker` | 只挂**时长型**效果。瞬时效果（`minecraft:instant_damage` / `instant_health`）走 `addEffect` **不结算**（R32-c） |
| `damage_aoe` | `amount`（**必填**）· `radius`(4，上限 32) · `falloff`(0.5，夹 0~1) · `max_targets`(0=不限) · `damage_type`(`skill_physical`) | **圈心 = 有 `ctx.target()` 在受害者脚下，否则施法者脚下**；施法者自身不进命中集合 | 只 `hurt(白值×衰减)`，**绝不 `setAmount`**；衰减只乘白值，倍率仍归 `DamageLayer`。命中按距离升序，`max_targets>0` 取前 N |
| `debuff` | `target`(`target`) · `effect`（**必填**）· `amplifier`(0) · `duration_ticks`(200) | 缺省**受害者**；写 `caster` 才打施法者 | 只收 `MobEffectCategory.HARMFUL`，正面效果 WARN 跳过（R32-b） |

共用约定：

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 伤害类型回退 | `DamageEffect.source/holder/caster/num` 是**包内可见**（R32-d），三个伤害原语共用同一份回退 | 各自复制一份 → 以后改第三条必漏一份，现象是「同一技能换个原语就不吃乘区」 |
| 告警去重 | 按**文案**去重（`Set<String>`），不按脚本名 | 按脚本名去重 = 每个技能每次释放刷一行 |
| 数值保护 | 负数/非数字回缺省、`1e9` 硬顶（D16）。**这不是平衡钳制** | 加 `percentCap` 之类的上限 = 推翻 D16 |
| 验证手法 | `skill probe` 的木桩会被 `discard()` → 效果类原语要验「真挂上了」必须走附魔 `post_attack` 打真实体，再 `data get entity … active_effects` | 只验日志 = 验日志；`FakePlayer` 不在实体表里，查不到 `active_effects` |

### 4.19 M5-C 原语批次二：`knockback` / `pull`（R33 定稿）

两条位移原语**共用一份实现**：`KnockbackEffect.shove(ctx, args, defaultRadius, towards)`（包内可见），`PullEffect` 只传 `towards = true` 与缺省半径。

| 原语 | 参数（缺省见括号） | 打谁 | 硬约束 |
|---|---|---|---|
| `knockback` | `strength`(0.4) · `radius`(**0** = 只推受害者，上限 32) | `radius 0` → `ctx.target()`；`>0` → 圈心内所有活体（圈心 = 有受害者在受害者脚下，否则施法者脚下），**施法者永不被自己推** | `strength <= 0` → 一条 WARN 后**真的不位移**（R33-c）；位移只走原版 `LivingEntity#knockback`，吃 `KNOCKBACK_RESISTANCE` |
| `pull` | `strength`(0.4) · `radius`(**6**) | 同上（半径内一圈） | 方向取反；其余同 `knockback` |

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 位移实现 | `LivingEntity#knockback(strength, x, z)` + `hurtMarked = true`。**不许** `setDeltaMovement` | 自己拼速度 = 绕过 `KNOCKBACK_RESISTANCE`（抗性 1.0 的目标会被推飞），且日志看不出是谁给的 |
| 方向符号 | 原版内部算 `-normalize(x, z)` → 推离传 `-normalize(目标−施法者)`，拉向传 `+normalize(...)` | 传反 = 击退把人吸过来，无任何日志可查 |
| 水平重合 | 退化为 `+X` + 一条 WARN | 零向量归一化 → NaN 速度（实体瞬移/消失） |
| 数值保护 | 自己写 `raw()` 读参：缺键/非数字/`NaN`/`Inf` → 缺省，**非正数原样返回**交调用方判跳过；`1e9` 硬顶 | 用 `DamageEffect.num` 会把 `strength: 0` 静默换成 0.4（实测踩过，R33-c） |
| 验收手法 | 在**旁观者**的 `Motion` 上对账（`NoAI` 旁观者不动、不吃原版平砍击退、不吃实体碰撞），不看受害者 `Pos` | 受害者同时吃三份力，`Pos` 读不出归因（R33-d）。注意 `Motion` 会收敛到 0.8 不动点，此时本轮 `Δ` 显示 `0.00` 但仍在推 |

### 4.20 M5-C 原语批次三：`stun`（R34 定稿）

「定住」在 1.21.1 没有现成接口，本原语的做法与理由全部写在这里，改之前先读。

| 原语 | 参数（缺省见括号） | 打谁 | 硬约束 |
|---|---|---|---|
| `stun` | `target`(`target`) · `radius`(**0** = 只定住目标，上限 32) · `duration_ticks`(60，`<=0` 跳过，上限 1200) | `radius 0` → `ctx.target()`；`>0` → 圈心内所有活体（圈心 = 受害者脚下），**施法者永不被自己定住** | `Mob#setNoAi(true)` + `Navigation#stop()` + 水平 `setDeltaMovement(0,·,0)`；非 `Mob`（玩家）退路 = `slowness` 7 级，**不是等价替代** |

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 定住手段 | 只对 `Mob` 用 `setNoAi(true)`。**不**用 `slowness 255` | `slowness` 是移动速度乘数，会被任何速度修正（装备 / 药水 / 第三方 modifier）抵消成「慢慢挪」，而且怪照样能打人 |
| 在册标记 | 实体 scoreboard tag `redtale_stunned`（1.21.1 **已无** `Entity#getPersistentData()`），随 NBT 保存、`/data get entity @e[…] Tags` 可读 | 换回持久化 NBT 写法会编译不过；不写标记则重启后留下永久 `NoAI` 的怪，且没有任何日志能看出是谁干的 |
| 恢复驱动 | `GameHooks#onServerTickPost` → `StunEffect.tick()`，按「截止时刻」轮询在册表（空闲时一次 `isEmpty`） | 用延时任务（`TickTask`）在关服/`/reload` 时会丢，怪就永久定住 |
| 续定语义 | 同一实体被重复命中时**沿用首次记录的 `wasNoAi`**，只把截止时刻往后推（R34-b） | 每次重读当前状态 → 第二次读到的是「已被我们置 true」，解除时把怪**永久定住**（实测踩过） |
| 重启残留 | `EntityJoinLevelEvent` → 带标记的实体入世即 `setNoAi(false)` + 清标记，恢复值取 `false` | 原 `wasNoAi` 已随重启丢失，「能动」比「永久定住」安全；不清则关服时正在挨打的怪下次上线就成木桩 |
| 验收手法 | 看 `Tags` 是否有 `redtale_stunned` + `data get entity … NoAI`（1b）+ 日志 `[script] stun · <名> <n>t` / `stun 解除 · <名>（到点）` | 只看日志 = 验日志；`Tags` 是唯一能区分「本来就没 AI」与「被我们定住」的凭据 |


### 4.21 法力 `ManaPool` 接线（M5 收口，R35 定稿）

```java
// 定义层：SkillSpec.Definition 7 → 8 字段（位置固定，构造点只有 SkillSpec.parse 一处）
public record Definition(String id, String name, String icon, int cooldownTicks, double manaCost,
                         List<ScriptCall> conditions, List<ScriptCall> effects, String source) {}
```

| 契约点 | 值 | 改了会怎样 |
|---|---|---|
| 上限口径 | `max_mana` **绝对值**；`<=0` / 非有限 → `ManaPool.DEFAULT_MAX`（100），即「0 = 没配」（R35-a） | 按「加成」解释会让一件 +20 的戒指把上限从 100 降到 20（本轮 F 组就是这么红过一次）。备选口径见 Q-019 |
| 回复口径 | `mana_regeneration`/秒；`<=0` = **不回蓝**，不给缺省值（R35-b） | 给一个隐式缺省 = 第二份真相（D18），且「没配」与「配了」在面板上无法区分 |
| 门槛顺序 | 条件 → `cooldowns().remaining()`（只查）→ `mana.spend()` → `cooldowns().start()` → effects（R35-c） | 直接用 `tryStart` 会让「蓝不够」那次吃冷却 → 空蓝连按两下，回蓝后还要等满冷却 |
| 扣蓝公式 | `ManaPool.effectiveCost(raw, reduction)`：`reduction` 夹 `[0, 0.9]`、结果 `round` + **地板 1 点**（`raw>0` 时） | 满减免变免费；在引擎里另写一份换算 = 第二个公式（与 `SkillCooldowns.effectiveTicks` 的同一条纪律） |
| 状态隔离 | `ManaPool` 挂在 `SkillEngine` 上，随 reload 存活；`cooldowns` 与 `mana` 是两张独立的表 | 放进 `RedtaleCore` 的 reload 重建链会「reload 即回满蓝」 |
| 持久化 | **本轮不做**：重登 = 满蓝（R35-e）；`restore`/`clear` 两个口子已就位，等 `PlayerData` | 现在落盘要在「什么时候写 / 丢多少 / 多世界」三件事上先拍板，格式定错会连带改结算 |
| 观测面 | `/redtale skill list` 与 `info` 每行带 `法力 <n>`；`/redtale skill mana probe` A~F 六组；`mana` 只读当前/上限/回蓝/减免 | 没有观测面时「蓝不扣」只能靠人肉感觉，六组探针是唯一能定位到「哪一段断」的东西 |

### 4.22 怪物生成 `MobSpawner`（M6 第三步第 2 小步，R38 定稿）

```java
package com.redtale.project.mobs;

public final class MobSpawner {
    public record Result(boolean ok, String message, net.minecraft.world.entity.Mob mob, java.util.List<String> skips) {}
    public static final String TAG_PREFIX = "redtale_mob/";
    /** 失败不抛异常：ok=false + message 说明原因。 */
    public static Result spawn(net.minecraft.server.level.ServerLevel level,
                               double x, double y, double z, MobSpec.Definition def);
}
```

| 项 | 契约 |
|---|---|
| 落地顺序 | `RedtaleEntities.byBase(base)` → `EntityType#create(Level)`（**单参**，1.21.1 没有 `EntitySpawnReason`）→ `moveTo` → 属性 → 体积 → 六槽 → 名称/标签/持久化 → `addFreshEntity` → `setHealth(getMaxHealth())` |
| 属性写法 | `ADD_VALUE` **临时** modifier，id = `redtale_project:mob/<怪id>/<属性path>`；`addOrUpdateTransientModifier`，重生成是覆盖不是叠加（R38-a） |
| 数值语义 | **加法**：出厂基值（`MAX_HEALTH 20` / `ATTACK_DAMAGE 2` / `MOVEMENT_SPEED 0.25` / `ARMOR 0`）+ 配置值 × 公式 `base + per_item_level × level`。与 `max_mana` 的**绝对值**口径不同（R35-a），别互相套用 |
| 体积 | `minecraft:generic.scale` 的**基值**，`1.0` 不写（唯一走基值的字段，R38-b）；夹取在 `MobSpec` 解析期（`[0.25,4.0]`） |
| 装备 | 六槽 `mainhand/offhand/head/chest/legs/feet` → `BuiltInRegistries.ITEM`；**必须写物品 id**（`redtale_project:sword`），内容 id（`demo_longsword`）→ `skips` 一条，不纠正（纠正属运营决定） |
| 标签 | scoreboard tag `redtale_mob/<怪id>`；`setPersistenceRequired()` 防自然消失；`CustomName` = `name` 且始终可见 |
| `skips` 可达面 | 只有「装备 id 未知」「实体没有该属性」两类；**未知属性键在解析层就被 `AffixPools` 丢掉**，查 reload 告警才是正解（R38-c） |
| 不做 | 技能释放（M6 第 4 步）、刷怪替换、AI 差异、落盘等级字段 |

命令面：`/redtale mob list`（id / 原型 / 等级 / 装备件数 / 技能条数 / 体积）、`/redtale mob spawn <id> [x y z]`（坐标缺省取命令源位置，返回 1/0）。**验收前先 `forceload`**（R38-d）。
刷怪替换观测面（R48）：`/redtale spawn replace`（开关 + 已命中规则数）、`replace on|off`、`replace probe <实体> <x> <y> <z>`（只读决策树）、`replace fire <实体> <x> <y> <z>`（造真事件 POST 到总线，返回 DEFAULT/FAIL/SUCCEED）。


## 5. 路径约定

| 用途 | 路径 |
|---|---|
| 运行配置（玩家/管理员可改） | `config/redtale_project/`（`items/`、`sets/`、`scripts/`、`affixes/`、`affix_pools/`、`weapon_attributes/`、`enchantments/`、`skills/`（M5 起）、`mobs/`、`drops/`、`levels/`、`jobs/`（M7 R44 起）、`skill_trees/`（M7 R50 起）、`attack_speed.json5`、`damage.json5`、`crit.json5`、`progression.json5`（M7 R44 起）） |
| 内置默认配置（首次启动落地） | `src/main/resources/redtale/defaults/` |
| 静态数据包（随 jar） | `src/main/resources/data/redtale_project/` |
| 运行期生成的数据包 | `<world>/datapacks/redtale_project/data/<ns>/...`（`weapon_attributes/` 与 `enchantment/` 共用同一个包根） |
| 附魔 L0 生成物 | `<world>/datapacks/redtale_project/data/redtale_project/enchantment/<path>.json` —— **`/reload` 加不进注册表，要重启**（R21-c） |
| 基底附魔归属（R23） | `<world>/datapacks/redtale_project/data/minecraft/tags/item/enchantable/<7 个名>.json`（追加型）+ `data/redtale_project/tags/enchantment/exclusive_set/<名>.json`（缺失时补空）；都是 `/reload` 即生效 |
| 附魔脚本（L3，随默认配置落地） | `config/redtale_project/scripts/*.json5`（默认 `greeting.json5` + `enchants_soul_reap.json5`） |
| 技能定义（M5，R25 定稿） | `config/redtale_project/skills/<id>.json5`（一个文件一条技能，schema 见 `docs/SKILLS.md` §3）；默认两份 `gale_slash` / `ember_burst` 属 `DEFAULT_FILES`，**删文件会被 reload 重建**（想停用就改文件内容，别删） |
| 怪物定义（M6，R36） | `config/redtale_project/mobs/<id>.json5`（一个文件一只怪，schema 见 `MobSpec` 卡 T-0030）；默认 `ember_guard` / `ash_caster` 属 `DEFAULT_FILES`，**删文件会被 reload 重建** |
| 怪物实体（M6，R38） | 不落盘：`/redtale mob spawn` 现生成；识别靠 scoreboard tag `redtale_mob/<怪id>`（1.21.1 无 `getPersistentData`，R34 事实） |
| 掉落表（M6，R41） | `config/redtale_project/drops/<文件名>.json5`（`id` 是**裸名**，一个文件一张表）；默认 `ember_guard.json5` 属 `DEFAULT_FILES`。**注意**：`DEFAULT_FILES` 只在文件缺失时落地，老配置里的 `mobs/*.json5` 不会自动长出 `drops:` 键（R41 实测：测试服 R38 的 ember_guard 副本没有该键 → 死怪零产出） |
| 刷怪规则（D26 / M6，R47 起进 `DEFAULT_FILES`） | `config/redtale_project/spawn_rules/<文件名>.json5`（`id` 是**身份**、文件名随意；schema 见 `docs/SPAWN-RULES.md`）；默认 `overworld_night_elite.json5` 属 `DEFAULT_FILES`，**删文件会被 reload 重建** |
| 刷怪替换开关（D26 / M6 收口，R52 起进 `DEFAULT_FILES`） | `config/redtale_project/spawn.json5`：v1 只有 `replace_enabled`（缺省 `true`；非布尔的坏值 → 回落缺省 + 一条 WARN）。**运行期可写**：`/redtale spawn replace on|off` 会立刻回写这份文件（R52-a），`/redtale reload` 按文件重设内存；删文件会被 reload 重建为「开」 |
| 等级曲线（M7，R42 定稿；R44 起进 `DEFAULT_FILES`） | `config/redtale_project/levels/<文件名>.json5`（一个文件一条曲线，schema 见 `docs/PROGRESSION.md` §3）；默认 `main.json5` 会**在文件缺失时被重建** |
| 职业定义（M7，R44 起进 `DEFAULT_FILES`） | `config/redtale_project/jobs/<id>.json5`（一个文件一个职业，schema 见 `docs/PROGRESSION.md` §4）；默认 `miner.json5` |
| 专业定义（D24，R64 定契约；R65 已落默认件 `mining` / `smelting`） | `config/redtale_project/professions/<id>.json5`（一个文件一个专业，schema 见 `docs/PROFESSION.md` §3）；与 `jobs/` 同构 + 一张 `grants`（`mine`/`craft`/`smelt` 三源）。**v1 只发经验、不改掉落**（§1） |
| 经验面全局旋钮（M7，R44） | `config/redtale_project/progression.json5`：v1 只有 `mob_exp_multiplier`（缺省 1.0，负数 → 0 + WARN，>1e9 截断）；曲线不在这里 |
| 技能树（D25 / M7，R50 起进 `DEFAULT_FILES`） | `config/redtale_project/skill_trees/<文件名>.json5`（一个文件一棵树，schema 见 `docs/SKILL-TREE.md` §3；`id` 缺省不补命名空间）。默认 `warrior_vanguard.json5` **删文件会被 reload 重建**；它依赖 `jobs/warrior.json5` 与 `skills/quake_slam.json5` 同时存在（否则 reload 会打两条交叉校验告警） |
| 技能树里的 `classes` | 写**职业裸名**（`warrior`），与 `jobs/*.json5` 的全名 id（`redtale_project:warrior`）**按 path 比较**（R50-a）；空数组 = 所有职业可用 |
| 显示口径（D20 / Q-023 默认 A，R68 定契约；R69 已落默认件，R70 收口） | `config/redtale_project/display.json5`：三键 `show_dps`（缺省 `false`）/ `show_attribute_breakdown`（缺省 `false`）/ `assume_target`（缺省 `minecraft:zombie`，合法 = 含 `:`、无空白、无大写；空串/纯空白/`null` **静默回落**不告警，R69-a）。**服务端全服生效**，`/redtale reload` 即可，不需要客户端 `client.json5`。`assume_target` v1 **只用于 DPS 行标注**，不做目标护甲推算 |
| 等级存档（M7） | `world/data/redtale_project_progress.dat`（`SavedData`，**不落** `playerdata`，也不进 config） |
| 构建锁 | `.queue/build.lock`（见 `docs/TASKS.md` §3） |

运行期生成物**不进 jar、不进 config**；jar 内的 `data/` 只放不会变的东西（如 `damage_type`）。

## 6. S8 绝对不碰

- `build.gradle` / `gradle.properties` / `src/main/resources/META-INF/neoforge.mods.toml` / `redtale_project.mixins.json`
- `PLAN.md` / `docs/CONTRACTS.md` / `docs/TASKS.md` 的规则区与别人的卡
- `core/attr/`、`core/math/Settle.java`、`core/damage/`（数值主线，S7 独占）
- `E:\server-test`（启停归 S7）、`E:\server-1.21.1`（正式服，任何人不动）

## 7. 发现契约不够用怎么办

在卡里写：

```
NEED-S7: <一句话问题> · <为什么现在的契约做不到> · <建议的最小改动>
```

然后停手，状态保持 `DOING`。**不要自己加字段、不要自己造接口名。**

### 4.23 亡灵归属 `MobSpec.undead` + `MobEntityTags`（M6 第三步配套，R39 定稿）

`MobSpec.Definition` **9 → 10 字段**：`(id, name, base, scale, level, undead, attributes, equipment, skills, source)`。
`undead` 只参与一个判断 —— 这只怪所在的**原型**要不要进 `#minecraft:undead`。它不进任何数值结算。

| 配置键 | 类型 | 缺省 | 坏值处理 |
|---|---|---|---|
| `undead` | 布尔 | `false` | 非布尔 → `false` + 1 条 WARN（**不**整条跳过，R39-b） |

```java
// com.redtale.project.mobs.MobEntityTags
public static List<String> undeadTypes(Map<String, MobSpec.Definition> defs);   // 纯函数，已排序
public static int generateAll(Path datapackRoot, Map<String, MobSpec.Definition> defs, List<String> warnings);
```

写出物：`<world>/datapacks/redtale_project/data/minecraft/tags/entity_type/undead.json`，
`{"replace": false, "values": ["redtale_project:<base>", …]}`。

**三条口径**：

1. **粒度 = 原型**（R39-a）：EntityType 按 `MobSpec.BASES` 注册，tag 只能按 EntityType 打 →
   同一 `base` 下**任一只**怪写 `undead: true`，整个原型都算亡灵。要按怪区分得等拆子类。
2. **空集也写**（`values: []`）：删光配置后旧值不能留在磁盘上。写盘走 `TagJson.write`，`replace: false` 保证原版值不丢。
3. **幂等**：内容逐字相同就不动文件、不计入 `written`（R39-d）。

**验法**（磁盘与内存是两层，要分别取证，R39-e）：文件 → `cat` / `md5sum`；内存 → `execute if entity @e[type=#minecraft:undead,type=redtale_project:<base>]`。

### 4.24 `PackEnabler` 资源级重载 + `TagJson`（D14 补漏，R39 定稿）

```java
// 旧签名保留，等价于 resourcesChanged = false
public static PackEnabler.Outcome ensureEnabled(MinecraftServer server, String packId, List<String> warnings);
public static PackEnabler.Outcome ensureEnabled(MinecraftServer server, String packId, List<String> warnings,
                                                boolean resourcesChanged);

// com.redtale.project.core.datapack.TagJson
public static boolean write(Path out, List<String> values, String label, List<String> log);      // tag 专用
public static boolean writeIfChanged(Path out, String text, String label, List<String> log);     // 任意文本

// com.redtale.project.core.RedtaleCore
public ReloadResult reload();                    // 启动期用，不重载资源
public ReloadResult reload(boolean allowResourceReload);   // /redtale reload 传 true
```

`Outcome` 新增 `ALREADY_SELECTED_AND_RELOADED`：包已选中、本次**真的写了文件**、2s 去重窗通过 → 顺手 `reloadResources`。
返回值语义：`true` = 文件被新建或内容变化；`false` = 幂等未动 **或** IO 失败（失败会记告警）。

**调用方义务**：任何往 `<world>/datapacks/redtale_project/` 写文件的生成器，①必须走 `TagJson`（拿到幂等 + 统一失败文案）；
②必须把 `true` 的条数累加进 `written`，否则 `/redtale reload` 不知道自己要不要重载资源。

### 4.25 怪物技能释放 `MobSkillCaster` + `SkillEngine.castMob`（M6 第三步第 3 小步，R40 定稿）

```java
// com.redtale.project.mobs.MobSkillCaster（零成员状态：冷却在 SkillCooldowns、随机数用 mob.getRandom()）
public static final int INTERVAL_TICKS = 10;
public record Result(boolean cast, String skillId, SkillEngine.Status status, int effects, String detail) {}
public static int tick(MinecraftServer server);                          // GameHooks 每 tick 调，内部判节拍
public static Result tryCast(Mob mob, MobSpec.Definition def, LivingEntity target);    // 真掷骰（与周期入口同方法）
public static Result forceCast(Mob mob, MobSpec.Definition def, LivingEntity target);  // 忽略 chance，验执行链

// com.redtale.project.core.skill.SkillEngine
public Result castMob(LivingEntity caster, Entity target, String skillId, int cooldownTicks);
```

`castMob` 与 `cast(player,…)` **同序同源**：条件 → 冷却**只查** → 记冷却 → effects。差异只有两处：

| 差异 | 规则 | 理由 |
|---|---|---|
| 法力 | **不扣、不判** | `max_mana` / `mana_regeneration` 是玩家面板属性，自建怪基值 0（R35-a）→ 套上去恒「蓝不够」 |
| 冷却时长 | `cooldownTicks > 0` 用调用方给的；`<= 0` 回落 `SkillSpec.Definition.cooldownTicks()` | 同一个技能玩家 120 tick、精英怪 100 tick 是合法内容 |

生物施法者（非 `ServerPlayer`）会写 `vars.attacker`，`damage` / `heal` 原语靠它认攻击者（R24/R27 既有约定）。

**`tick` 的三条门禁**：① `server.getTickCount() % 10 != 0` → 直接返回；② 实体必须带 scoreboard tag `redtale_mob/<内容id>`（手动 `/summon` 的怪不参与）；
③ `mob.getTarget()` 为空/已死 → **不掷骰**（否则冷却被「空放」吃掉）。

命令行（`core/command/MobSpawnCommand`，验收入口）：

```
/redtale mob cast <id>                  # FORCE：忽略 chance，按配置顺序试到放出去
/redtale mob cast <id> roll             # ROLL：走 tryCast（真掷骰）
/redtale mob cast <id> "<ns:skill>"     # EXPLICIT：只放点名的那条（arg 是 string()，word() 不吃冒号）
```

**复用语义（R40-c，别改回去）**：先找 16 格内带同一 tag 的同类怪，没有才 `MobSpawner.spawn`；输出带 `（复用）` / `（新生）`。
每次现生成会拿新 UUID → 冷却表干净 → 「连放第二次被拦」这条断言恒假通过。

失败输出**必须带状态**（R40-d）：`COOLDOWN 112t` / `(chance 0)` / `(未掷中)` / `没配 skills`；`detail` 为 null 属缺陷。

### 4.26 怪物掉落 `MobSpec.drops` + `MobDrops` + `DropRoll`（M6 第四层，R41 定稿）

```java
// com.redtale.project.mobs.MobSpec.Definition —— 10 → 11 字段，drops 在 skills 之后、source 之前
public record Definition(String id, String name, String base, double scale, int level, boolean undead,
                         Map<String, StatValue> attributes, Equipment equipment,
                         List<SkillRef> skills, String drops, String source) {}

// com.redtale.project.mobs.MobDrops —— GameHooks 构造期注册到 EVENT_BUS
@SubscribeEvent public void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event);

// com.redtale.project.core.RedtaleCore
public java.util.Map<String, com.redtale.project.mobs.DropSpec.Definition> drops();   // 键 = 裸 id

// com.redtale.project.mobs.DropRoll（纯函数，零 MC import）
public static Result roll(DropSpec.Definition def, java.util.Random random);
```

四条口径（改之前先读 `PLAN.md` §13.44）：

| # | 口径 | 理由 |
|---|---|---|
| R41-a | `MobSpec.drops` 是**裸 id**，不补 `redtale_project:` | `DropSpec` 的 `id` 本来就是裸名；补前缀 = R22 的 `script` 字段那个坑（永远对不上） |
| R41-b | 掉落表的 `item` 两种写法：**内容 id 用裸名**（`gem_ruby`）、**物品 id 带命名空间**（`minecraft:gold_nugget`）；写 `redtale_project:gem_ruby` 也会被容错认成内容 id | 内容栈 = 基底 id + `redtale_project:content` 组件（R5/R23），`BuiltInRegistries.ITEM` 里没有 `redtale_project:gem_ruby` |
| R41-c | xp 走 `ExperienceOrb.award`（挂在 `LivingDropsEvent`），**不挂** `LivingExperienceDropEvent` | 后者只在「原版要发经验」时触发 = 有玩家击杀；`/kill` 一只原版牛 → 0 个经验球（实测对照）→ 无客户端验收永远看不见 |
| R41-d | 掉落是**加项**：不 `clear()` 原版战利品、不重设经验 | 与 D15「只乘不覆盖」同一条纪律；自建怪的装备照掉 |

`/redtale mob check` 的头行也变了（多了「掉落表 N 张」）：
`[redtale] 怪物检查：<只数> 只 / 技能引用 <k> 条 / 掉落表 <t> 张[ · 引用完整 ✓ | / 问题 <n> 个]`，
问题行格式：`  <名称> <id>: 掉落表 <ref> 不存在（现有 <t> 张：a, b…）`。

### 4.24 进度存档 `ProgressStore`（M7 第三层，R43 定稿；v2 加技能树，R51）

```java
package com.redtale.project.core.progression;

public final class ProgressStore extends net.minecraft.world.level.saveddata.SavedData {
    public static final String FILE_NAME = "redtale_project_progress"; // world/data/<FILE_NAME>.dat
    public static final int VERSION = 2;   // v2 = 加 trees（R51）；v1 档可直接读
    public static final long MAX_TOTAL_EXP = 1_000_000_000_000_000L;

    public static SavedData.Factory<ProgressStore> factory();     // 三参构造 + DataFixTypes.LEVEL（R43-c）
    public static ProgressStore get(MinecraftServer server);      // null → 内存态空存档
    public static ProgressStore load(CompoundTag tag, HolderLookup.Provider provider);

    public long mainExp(UUID id);
    public long jobExp(UUID id, String jobId);
    public java.util.Map<String, Long> jobExps(UUID id);  // 保序不可变视图（R43-b）
    public int size();
    public java.util.Set<UUID> ids();

    public long addMainExp(UUID id, long delta);          // delta <= 0 忽略；返回加完后的值
    public long addJobExp(UUID id, String jobId, long delta);
    public void setMainExp(UUID id, long value);          // <= 0 → 0
    public boolean clear(UUID id);

    // ---- v2：技能树已点节点（按树分桶，存档层零语义，R51-a/b） ----
    public java.util.Map<String, java.util.Set<String>> trees(UUID id);          // 树 id → 节点，保序不可变
    public java.util.Set<String> nodes(UUID id, String treeId);                  // 保序不可变视图
    public boolean hasNode(UUID id, String treeId, String nodeId);
    public boolean addNode(UUID id, String treeId, String nodeId);               // 已存在 / 空 id → false，不脏
    public boolean removeNode(UUID id, String treeId, String nodeId);            // 空桶保留（保树插入序）
    public void setNodes(UUID id, String treeId, java.util.Collection<String> nodeIds); // null / 空集合 = 清空该树
    public boolean clearTree(UUID id, String treeId);                            // 洗点用

    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider);
}
```

- 存档格式 **v2**：`{ version: 2, players: [ { id: "<uuid-string>", main: <long>, jobs: { "<jobId>": <long> }, trees: { "<treeId>": ["<nodeId>", …] } } ] }`。
  **v1 档（无 `trees` / `version:1`）可直接读**，`trees` 视为空；旧扁平 `nodes` 键（只在 R51 自测档里出现过）读时忽略、写时丢弃（R51-c）。
  节点 id 只在**树内唯一**（每棵树都有 `root`），所以必须分桶存（R51-a）。
  UUID 存**字符串**；坏行（缺 `id` / 解析失败）整条跳过；负值归零；超 `MAX_TOTAL_EXP` 截断。**不存等级**（R42-b）。
- 写操作自动 `setDirty()`；落盘时机由原版 `save-all` / 自动保存决定，本类不主动写文件。
- 命令面：`/redtale progress [status|add <amount>|probe]`（`core/command/ProgressCommand`）。`probe` 用固定 UUID `00000000-0000-0000-0000-0000000000ff` 加 1000 并读回，**控制台可跑**（`add` 需要真玩家）。
- L4（`ProgressService`，R44）只允许调本类的 `add*` / `setMainExp` 与读方法，**不许自己写 NBT**。
- `trees` 一组方法**零语义**：不校验节点是否存在、前置是否满足、点数够不够、树是否存在（R51-b）。这些判定只在 `TreePoints`（L3 纯函数）与将来的 `TreeService` 里做；存档层再判一遍就是第二份真相。
- 实测（R51，测试服）：R50 留下的 126 B `version:1` 真档读起零告警 → `exp primitive` 弄脏 → `save-all` → `version:2` + `trees` 键出现、`main` 逐字保留。

### 4.27 进度服务 `ProgressService`（M7 第四层，R45 定稿）

```java
package com.redtale.project.core.progression;

public final class ProgressService {
    public static final String SRC_KILL = "kill";        // MobDrops 的 xp（唯一吃 mob_exp_multiplier）
    public static final String SRC_COMMAND = "command";   // /redtale exp add
    public static final String SRC_PRIMITIVE = "primitive";// 脚本原语 grant_exp（R46 落地）

    public record Award(long requested, long granted,
                        int mainLevelBefore, int mainLevelAfter,
                        java.util.Map<String,Integer> jobLevelsBefore,
                        java.util.Map<String,Integer> jobLevelsAfter,
                        int modifiers) {
        public boolean levelUp();
        public java.util.List<String> levelUpJobs();
        public String describe();
    }

    public static ProgressSpec.Definition mainDef();                       // 优先 id path = main，否则升序第一条
    public static int levelOf(ProgressSpec.Definition def, long totalExp); // 派生等级（到顶夹住，<=0 → 1）
    public static int mainLevel(MinecraftServer server, UUID id);

    public static Award award(MinecraftServer server, ServerPlayer player, long amount, String source);
    public static int applyAttributes(ServerPlayer player);   // 先按声明 id 全移除，再加本级 plan
    public static void onLogin(ServerPlayer player);
    public static int applyAll(MinecraftServer server);       // reload 后的在线全量重算

    public record Planned(String id, String attribute, double amount) {}   // id 无命名空间
    public static String idOf(ProgressSpec.Definition def, String attribute);
    public static java.util.List<String> declaredIds(ProgressSpec.Definition def);
    public static java.util.List<Planned> plan(ProgressSpec.Definition def, int level);
}
```

- **id 拼法**（`PROGRESSION.md` §6）：主等级 `level/<属性 path>`、职业 `job/<职业 path>/<属性 path>`；写进 `AttributeMap` 时统一加本模组命名空间 → `redtale_project:level/generic.max_health`。
- **属性键两种形态**（R45-a）：原版 `minecraft:generic.max_health`（带命名空间）、自建**裸 path** `mining_efficiency`。查属性一律 `AttributeSpecs.resolve` → `RedtaleAttributes.holder`，**禁止 `ResourceLocation.parse`**（裸 path 会被补成 `minecraft:x` → 静默不下发）。
  R46-a 补：`resolve` 现在也认**省略命名空间的 `generic.xxx`**（`generic.attack_damage` → `minecraft:generic.attack_damage`），因为 `tools/check_progress.py` 按这条宽松口径判「在不在 80 条表内」——对账工具比运行期宽松就是「放行 + 静默丢」，两边必须同一个口径。
- **数值**：`amount = per_level × (level - 1)`，四舍五入 6 位；`ADD_VALUE`；`level < 2` 只移除不加；到顶保留顶级值。
- **经验入口**：只有 `MobDrops`（`kill`，同一处记 `total_exp`）/ `/redtale exp add`（`command`）/ `grant_exp` 原语（`primitive`）。`kill` 是唯一吃 `mob_exp_multiplier` 的来源；经验球金额保持原版口径。
- **命令面**：`/redtale exp [add <amount>|sync|primitive <amount>|probe]`（`core/command/ExpCommand`）。`add` / `sync` 需真人；`primitive`（R46 新增）与 `probe` 走 `FakePlayerFactory`，**控制台可跑**。
  `probe` 7 组断言（A 首次加 / E 双累加器 / F kill 倍率 / G Σplan 对账 / B 到顶 / C 到顶不加 / D 归零清场）；
  `primitive` 把 `grant_exp` 当**真实原语调用**跑（`ScriptEngine.runCalls` → 注册表 → 原语 → `award`），打印「累计前→后 / Δ / 期望 / 主等级前→后 / 职业合计 Δ」并返回 1=通过、0=不符。
- **`grant_exp` 原语**（R46，`core/script/builtin/GrantExpEffect`，id = `grant_exp`）：`args.amount`（必填，`<=0` WARN 跳过、`>1e9` 按硬顶 `GrantExpEffect.HARD_CAP` 发并记日志）、`args.target`（`caster` 缺省 / `target`）；**只对玩家生效**（怪物没有累加器 → WARN 跳过）。来源固定 `primitive`，**不吃** `mob_exp_multiplier`（那个只给 `kill`）。加原语 = 换 jar（D17）；`SKILLS.md` §4 预算 24 → **25**。
- **重算点三处**：登入（`GameHooks.onPlayerJoin`）、`/redtale reload`（`RedtaleCore.reload` 在线全量）、等级变化（`award` 内部）。死亡 / 换维度**不重算**（modifier 随实体存活）。

### 4.28 刷怪规则 `SpawnRuleSpec` + `SpawnRegistry`（D26 / M6，R47 定稿）

```java
package com.redtale.project.mobs;

// L1 解析（S8 写的，T-0042 VERIFIED）—— 零 net.minecraft import
public final class SpawnRuleSpec {
    public record Conditions(List<String> worlds, List<String> biomes, Integer lightMin, Integer lightMax,
                             String time, Integer yMin, Integer yMax, Boolean outside, List<String> difficulties) {}
    public record Definition(String id, String name, List<String> match, String action, String mob,
                             double chance, int priority, int perChunkCap, Conditions conditions, String source) {}
    public static Map<String, Definition> parse(List<ConfigFile> configs, List<String> warnings); // LinkedHashMap，保序
}

// L2 快照（S7，R47）
public final class SpawnRegistry {
    public static final SpawnRegistry EMPTY;
    public static SpawnRegistry load(List<ConfigFile> all, MobRegistry mobs, List<String> warnings);
    public List<SpawnRuleSpec.Definition> ordered();    // priority 降序 → id 升序（执行层只认这个）
    public List<SpawnRuleSpec.Definition> declared();   // 配置文件顺序
    public SpawnRuleSpec.Definition get(String id);
    public boolean has(String id);
    public int size();
    public List<String> sortedIds();
    public List<String> warnings();
    public Map<String, Integer> countByAction();
    public int danglingCount(MobRegistry mobs);
    public String describe();                           // "1 条刷怪规则（replace 1）"
}

// com.redtale.project.core.RedtaleCore
public com.redtale.project.mobs.SpawnRegistry spawnRules();
```

四条口径（改之前先读 `PLAN.md` §13.50）：

| # | 口径 | 理由 |
|---|---|---|
| R47-a | `SpawnRegistry.load(all, mobs, warnings)` **必须排在 `MobRegistry.load` 之后**（`RedtaleCore.reload()` 已按此顺序硬排） | 交叉校验要查 `mob` 是否存在；`mobs` 还是 `EMPTY` 时每条规则都会报悬空，且**不报错**，只表现为「一改配置就满屏告警」 |
| R47-b | 悬空 `mob` → **1 条 WARN + 规则保留**；L3 见悬空**不拦**（回落原版照生成） | 「先写规则、后补怪物定义」是正常运营动作；执行层不拦是 SPAWN-RULES §8 红线 5：宁可少替换，不可把刷怪量改小 |
| R47-c | 排序 = `priority` 降序 → `id` 升序（全序，结果唯一） | 只按 `priority` 排时同优先级顺序取决于配置加载顺序，换机器就漂 |
| R47-d | L1 保持配置顺序、**排序只在 L2**；`declared()` / `ordered()` 两个视图并存 | 一个视图两用会逼调用方自己再排一次 = 第二份真相（R36-a） |

### 4.29 刷怪替换 `SpawnReplacer`（D26 / M6 第三层，R48 定稿）

```java
package com.redtale.project.mobs;

// com.redtale.project.mobs.SpawnReplacer —— 单例；GameHooks 构造期 install()，tick 尾 drain
public static void install();                                   // 注册到 NeoForge.EVENT_BUS，幂等之外无副作用
public static com.redtale.project.mobs.SpawnReplacer get();
public boolean enabled();
public boolean setEnabled(boolean value);                       // 只影响后续刷怪；已入队的补生成照跑
public int hitRules();                                          // 已命中过的规则数（观测用）

// 唯一判定点：match → conditions → 可行性 → 每区块上限 → 掷骰
public Verdict decide(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.EntityType<?> type,
                      double x, double y, double z, java.util.function.DoubleSupplier roll);
public String explain(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.EntityType<?> type,
                      double x, double y, double z);             // 决策树逐条文字化，只读
public void tick(net.minecraft.server.MinecraftServer server);   // 每 tick ≤8 只排空队列

// record Verdict(boolean replace, boolean add, String ruleId, String mobId, String reason)
```

事件钩子：`net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck`（**唯一**钩子，`FinalizeSpawn` 在 21.1.257 只覆盖刷怪笼，见 R42-c）。

六条口径（改之前先读 `PLAN.md` §13.51）：

| # | 口径 | 理由 |
|---|---|---|
| R48-a | 事件里**只**决策 + 入队 + `setResult(FAIL)`；生成一律 `ServerTickEvent.Post` 排空（每 tick ≤8） | 事件在 `NaturalSpawner` 循环里，同步生成撞并发修改；限量防一批命中多只时同 tick 堆实体 |
| R48-b | `decide()` 是唯一判定点（事件与命令共用），判定顺序固定；`explain()` 只读 | 命令自己再判一遍 = 第二份真相（R36-a）；顺序固定保证 RNG 消耗不依赖实体数 |
| R48-c | 可行性（`mobs().get(rule.mob()) == null`）必须在 `setResult(FAIL)` **之前**判；不可行 → 不拦 | `FAIL` 之后无法回滚（SPAWN-RULES §8 红线 5）。代价：`FAIL` 了但 spawn 失败 = 少一只，只留一条 WARN |
| R48-d | `action`：`replace` = 拦 + 生成；`add` = 不拦 + 额外生成 | `add` 是加量，不是「换成两只」 |
| R48-e | 无玩家在线 → 自然刷怪不跑 ⇒ 验收用 `spawn replace fire` 造真事件；真人验收挂账 | `fire` 走同一根总线、同一批监听器、同一条决策链 |
| R48-f | 生成沿用事件坐标（不做落地校正）；高空 `fire` 会落地吃摔伤 | 验「有没有生成」看 `Tags` / `type`，不看血量绝对值（R40-c 同源） |

**新坑（R48 实测）**：`BuiltInRegistries.ENTITY_TYPE.get(未知 id)` 返回 **`pig`**（注册表默认值），必须 `containsKey` 先判；
srg 编译面 `Entity` **没有** `entityTags()`（用 `getTags()`）；`BlockPosArgument.getLoadedBlockPos` 声明受检异常而 `getBlockPos` 不声明；
实体 id 参数用 `ResourceLocationArgument.id()`（`StringArgumentType.string()` 不吃冒号，R40 老坑第三次复发）。

### 4.30 等级观测面「当前」段 `LevelCommand.currentLine`（M7，R49 定稿）

```java
package com.redtale.project.core.command;

// com.redtale.project.core.command.LevelCommand —— 只读观测面；本段只在**玩家上下文**下出现
public static String currentLine(com.redtale.project.core.progression.ExpCurve curve, long totalExp);
// 满级（level >= maxLevel）→ "Lv100 · 本级已满 · 累计 <total>"
// 未满级          → "Lv3 · 本级 21/44 · 累计 65"（cur = total - totalExpForLevel(level)）
```

绑定方式（`/redtale level info <id>`）：`src.getPlayer() != null` 时追加一行 `"\n  当前 " + currentLine(def.curve(), total)`；
`total` 取 `ProgressStore.mainExp(uuid)`（主等级）或 `ProgressStore.jobExp(uuid, id)`（职业）。

| # | 口径 | 理由 |
|---|---|---|
| R49-a | 文案生成是**纯函数**（零 MC 依赖），上下文绑定单独 5 行 | 纯函数可离线探针直测（16/16）；控制台执行输出**逐字不变**，既有 `[VERIFIED]` 卡的文案断言零回归 |
| R49-b | 等级一律 `ExpCurve.levelFor()` 现算，不读缓存；`level >= maxLevel` 优先判，`expForLevel(maxLevel)` 返回 0 故**绝不出 `/0`** | 等级是派生值（R42-b）；`/0` 会在 tooltip 与观测面同时炸 |
| R49-c | `ExpCurve` 构造为 `maxLevel = Math.max(2, n)` → 「上限 1」实际是 2 级曲线；写探针期望时按 `maxLevel()` 取值，别按入参假设 | 实测踩到（期望错、代码对，同 R43-a） |

### 4.31 技能树快照 `SkillTreeRegistry`（D25 / M7 L2，R50 定稿）

```java
package com.redtale.project.core.progression;

// com.redtale.project.core.progression.SkillTreeRegistry —— 不可变快照，跨 reload 整份替换
public static final SkillTreeRegistry EMPTY;                       // 0 棵树
public static SkillTreeRegistry load(List<ConfigFile> all,         // 全部已加载配置，只挑 skill_trees/ 前缀
                                     ProgressRegistry progress,    // 校验 classes；null = 跳过该条校验
                                     SkillRegistry skills,         // 校验 unlock_skill；null = 跳过该条校验
                                     List<String> warnings);       // 告警汇聚点；null 时内部自建
public Map<String, SkillTreeSpec.Definition> all();                // 不可变、保配置文件顺序
public SkillTreeSpec.Definition get(String id);                    // 不存在 / null → null
public boolean has(String id);
public int size();                                                 // 棵数
public int nodeCount();                                            // 节点数合计
public int pointTotal();                                           // max_points 合计（仅摘要，不参与判定）
public List<String> sortedIds();                                   // 升序
public List<String> treesForJob(String job);                       // classes 空 = 全职业可用；按 path 比；null → 空表
public List<String> warnings();
public String describe();                                          // "1 棵技能树（10 个节点，21 点上限）"
```

三条交叉校验（文案逐字，S7 按行 grep）：

```
<source>: 树 <id> 的职业 <job> 不在 jobs/ 里（树仍保留，职业过滤时不会命中）
<source>: 树 <id> 的节点 <node> 引用的技能 <skill> 不存在（该节点点了也不给技能）
<source>: 树 <id> 的节点 <node> 的属性 <attr> 不在 80 条属性表里，已丢弃（该条不会下发）
```

| # | 口径 | 理由 |
|---|---|---|
| R50-a | `classes` 与 `jobs/` id **按 path 比**（`redtale_project:warrior` ≡ `warrior`） | §3 schema 写裸名、`jobs/` 写全名；直接 `containsKey` 会让默认树一上线就告警（本轮实测） |
| R50-b | 属性效果键在 L2 归一成 `AttributeSpec.id()`（原版 = `minecraft:generic.*`，自建 = **裸 path**）；不在表 → 丢弃该条 + 告警；**L1 产物不改** | 与 R44-b 同构；L1 保持原文才能让探针证明归一发生过，也保住 L1 零 `core.attr` 依赖 |
| R50-c | 悬空 classes / 悬空 skill **告警但保留**，执行层自然点不了 | 同 R47-b：先写树后补职业是正常顺序，丢弃会静默失败 |
| R50-d | 调用顺序：**必须排在 `progress` 与 `skills` 之后** | 交叉校验查「另一边有没有」，任一侧 EMPTY 时满屏告警且不抛异常（R47-a 第三次复现） |
| R50-e | 默认件三件套（树 + `jobs/warrior` + `skills/quake_slam`）必须同时进 `DEFAULT_FILES`；§3 示例里三个不在 80 表的键按表改写并在文件头记偏差 | 少一件 = 一启动三条告警；表是 D17 冻结的，改示例不改表 |

### 4.32 刷怪替换开关 `SpawnSettings`（D26 / M6 收口，R52 定稿）

```java
package com.redtale.project.mobs;

// com.redtale.project.mobs.SpawnSettings —— 纯解析，零 MC import（R55：record 加 perTickCap 一字段）
public record SpawnSettings(boolean replaceEnabled, int perTickCap) {
    public static final boolean DEFAULT_REPLACE_ENABLED = true;
    public static final int DEFAULT_PER_TICK_CAP = 8;
    public static final SpawnSettings DEFAULT;
    public static SpawnSettings parse(com.google.gson.JsonObject root, java.util.List<String> warnings);
    public String describe();                                   // "刷怪替换开关 开|关 · 每 tick 上限 8"
}

// com.redtale.project.mobs.SpawnReplacer —— 新增两个方法（R52）+ 上限读写（R55），判定与事件钩子不变
public void applySettings(SpawnSettings settings);              // reload 调；开关与上限一起设（变了才留日志）
public boolean persist();                                       // replace on|off|cap 调；两字段一起写
public int perTickCap();                                        // 当前每 tick 补生成上限
public int setPerTickCap(int value);                            // 夹到 [1,4096]，变了留一行日志
```

| # | 口径 | 理由 |
|---|---|---|
| R52-a | 开关**落盘**且与配置同源：`spawn.json5` 是唯一真相，`reload` 读它重设内存，`on\|off` 写完立刻回写 | 只改内存时 `replace off` 一重启就回「开」，运营以为关了其实没关 —— 静默回滚比缺功能更难查 |
| R52-b | 全局开关放配置根 `spawn.json5`，**不**混进 `spawn_rules/*.json5`（一文件一规则）、**不**塞进 `progression.json5`（经验面） | 目录结构即语义；混进去会让 `SpawnRuleSpec` 对每份规则文件都报「未知键」 |
| R52-c | `persist()` 失败只 WARN 不抛，命令文案里如实写「落盘失败（内存已生效，重启会回缺省）」 | 开关已经在内存生效，落盘失败不该让运营命令报错；但也不能假装成功 |
| R55-a | `per_tick_cap` **是防洪阀不是玩法旋钮**：合法区间 `1~4096`，`0` / 负数 / 小数 / 超界一律回落 `8` 并告警 —— **`0` 不表示「关闭/不限」** | D16 的 `0 = 关闭` 若套到这里会变成「每 tick 无限生成」，正好是这道阀要防的事故；语义反着写比缺配置更危险 |
| R55-b | `persist()` **两字段一起写**（`replace_enabled` + `per_tick_cap`） | 只写一个会把另一个手改值静默抹掉 —— 与 R52-a 同一条纪律：配置文件是唯一真相 |

R55 已闭合挂账：`per_tick_cap` 不再硬编 `DRAIN_PER_TICK = 8`，改由 `spawn.json5` 提供 + `/redtale spawn replace cap <n>` 运行期改写并落盘。

### 4.33 技能树服务层 `TreeService` + `/redtale tree` 写面（D25 / M7 L5，R53 定稿）

```java
package com.redtale.project.core.progression;

// com.redtale.project.core.progression.TreeService —— 服务层，只在服务端主线程调用
public enum Status { OK, UNKNOWN_TREE, UNKNOWN_NODE, ALREADY_TAKEN, MISSING_PREREQ,
                     NO_POINTS, NOT_TAKEN, HAS_DEPENDENTS, NO_PLAYER }
public record Result(Status status, String treeId, String nodeId, List<String> detail,
                     int removed, int added) {
    public boolean ok();                    // status == OK
    public String detailText();             // "," 连接；空 → ""
}

public static SkillTreeSpec.Definition resolve(String rawId);       // 裸名/全名都认；找不到 → null
public static List<String> selected(ServerPlayer player, SkillTreeSpec.Definition def);
public static TreePoints.State state(ServerPlayer player, SkillTreeSpec.Definition def);
public static Result take(ServerPlayer player, String rawTree, String rawNode);
public static Result untake(ServerPlayer player, String rawTree, String rawNode);
public static Result respec(ServerPlayer player, String rawTree);   // clearTree + 前缀批清；扣费挂 Q-021
public static int applyTree(ServerPlayer player, SkillTreeSpec.Definition def);  // 前缀清场 → 按已点集合重加
public static int applyAll(ServerPlayer player);                    // 全部树重下发（登录 / reload）
public static int removeAll(ServerPlayer player);                   // 只清不加（探针清场用）
public static String prefixOf(String treeId);                       // "redtale_project:tree/<path>/"
public static AttributeModifier.Operation operationOf(String raw);  // TreePlan 的字符串 → 原版枚举
public static Map<String, Double> snapshot(ServerPlayer player, SkillTreeSpec.Definition def); // id → amount，观测用
public static UUID idOf(ServerPlayer player);                       // null → 全 0 UUID
```

```text
/redtale tree state <tree>                    玩家上下文：点数/已用/剩余/已点；控制台只看上限
/redtale tree take <tree> <node>              只能由玩家执行
/redtale tree untake <tree> <node>            有已点节点依赖它 → HAS_DEPENDENTS（不级联）
/redtale tree respec <tree>                   清空 + 前缀批清，回「退回 N 个节点」
/redtale tree probe                           控制台可跑，FakePlayer 14 条断言（A~M + R54 的 N）
```

| # | 口径 | 理由 |
|---|---|---|
| R53-a | 存档键用 `def.id()`（快照全名），不用命令传参原文；`resolve()` 先精确、再按 `pathOf` 兜底 | 同一棵树两种写法会在 `ProgressStore.trees` 长出两个桶，症状「点了一半退另一半」 |
| R53-b | 清场一律 `redtale_project:tree/<path>/` **前缀扫描**，不按当前声明清单逐条清 | 改配置换了属性键后旧 modifier 挂在旧属性上，按声明清不到 → 属性残留（SKILL-TREE §5 第 4 条） |
| R53-c | `untake` 有依赖者即拒（带依赖者名单），**不级联**；批量清走 `respec` | 级联会丢玩家没打算丢的节点；点数是从已点集合现算，级联也「扣不回」 |
| R53-d | 点数上限暂取 `def.maxPoints()`，等级换点数未接（M7 剩余项） | `TreePoints` 契约已 VERIFIED；等级换点是取舍题，不在服务层发明 |
| R53-e | `TreeCommand` 由观测面扩为观测+写面（改已 VERIFIED 文件，PLAN §13 R53 记原因）；`list\|info` 输出逐字不变 | R52-c：先观测面（能看见）→ 再写面（能改），顺序不能反 |
| R53-f | `ProgressService.onLogin` / `applyAll` 各补一行 `TreeService.applyAll`，与等级属性同一次重算 | 两套 modifier 同源（都从存档派生），分两次重算就会出现「等级涨了、技能树属性还是旧的」的中间态 |

### 4.34 等级 → 技能点（D25 / M7 出口，R54 定稿）

```java
package com.redtale.project.core.progression;

// 纯函数，零 MC 依赖。capFor 是「点数上限」的唯一派生点。
public static int TreePoints.capFor(int maxPoints, int pointsPerLevel, int level);
//   pointsPerLevel <= 0            → maxPoints（0 则不限）  【关掉等级门槛，D16 风格】
//   level <= 0                     → 0
//   否则                           → maxPoints > 0 ? min(maxPoints, pointsPerLevel*level) : pointsPerLevel*level

public static TreePoints.State TreePoints.state(def, Collection<String> selected, int level);   // 上限走 capFor
public static TreePoints.Status TreePoints.canTake(def, Collection<String> selected,
                                                   String nodeId, int level);                   // NO_POINTS 走 capFor

// 旧入口语义不变（= max_points），探针 / 离线断言仍走它们：
public static TreePoints.State  TreePoints.state(def, selected);
public static TreePoints.Status TreePoints.canTake(def, selected, nodeId);

public static int TreeService.levelOf(ServerPlayer player);   // 主等级；player==null 或没定义 → 0
```

```text
/redtale tree state <tree>   玩家上下文行尾多一段：· 等级 L（P 点/级，上限 M）
                             控制台分支**逐字不变**：· 上限 M 点 · 节点 N 个（控制台不读玩家存档）
/redtale tree probe          A~M（R53 基线，主等级先顶到 max_points 之上）+ N（等级 1 → 上限 1 → cost2 NO_POINTS）
```

| # | 口径 | 理由 |
|---|---|---|
| R54-a | 上限 = `min(max_points, points_per_level × level)`；`points_per_level <= 0` = 关门槛 | 与 `SKILL-TREE.md` §3 的注释一致；`0 = 关闭` 与 D16 同语义，运营可零改码退回 R53 行为 |
| R54-b | 等级只改上限；回档后 `available` 可为负，**不自动退点、不拦已点**，只让新 `canTake` 报 `NO_POINTS` | 点数派生自已点集合；自动退点会静默丢节点且顺序不可预期 |
| R54-c | 旧两参 `state` / 三参 `canTake` 语义**一行不改**（T-0046 已 VERIFIED 文件，本次只加重载） | 探针 L 组与离线断言全走旧入口，改旧语义 = R53 的 13/13 假红 |
| R54-d | 探针先写 `1e9` 经验把主等级顶到上限之上，再跑 A~M；门槛由 N 组单独验 | L1 只有 1 点，否则整套被 `NO_POINTS` 拦成假红 |
| R54-e | 探针收尾 `store.clear(uuid)`，不用「再写大经验值」 | FakePlayer UUID 固定，残留的 `1e9` 会污染 `exp probe` 基线 |


### 4.35 `tree info` 的「当前等级能拿多少点」段 `TreeCommand.levelLine`（D25 / M7，R56 定稿）

```java
package com.redtale.project.core.command;

// 纯函数，零 MC 依赖；上限一律走 TreePoints.capFor（R54-a 的唯一派生点），不在此处重算。
public static String TreeCommand.levelLine(SkillTreeSpec.Definition def, int level);
//   → "\n  当前等级 " + level + " · 可拿 " + capFor(def.maxPoints(), def.pointsPerLevel(), level) + " 点"
//   例：max_points=21 / points_per_level=1 / level=5   → "\n  当前等级 5 · 可拿 5 点"
//       max_points=21 / points_per_level=0 / level=99  → "\n  当前等级 99 · 可拿 21 点"（关门槛）
//       max_points=0  / points_per_level=1 / level=7   → "\n  当前等级 7 · 可拿 7 点"（不限）
//       level<=0                                        → 可拿 0 点（capFor 已夹 0，不抛）
```

```text
/redtale tree info <tree>   控制台（无玩家）：11 行，**逐字不变**（T-0047 基线）
                            玩家上下文：在「职业…· 来源 …」之后、节点行之前**多一行**
                            「  当前等级 L · 可拿 N 点」
```

| # | 口径 | 理由 |
|---|---|---|
| R56-a | 追加行**只在玩家上下文**出现，控制台分支一个字节不改 | `tree info` 的 11 行是 T-0047 的验收基线；同类做法见 R49（`level info` 的「当前」段）——观测面加信息不能打破既有基线 |
| R56-b | 这一段**只报上限**（可拿多少点），不报已用/剩余 | 已用/剩余是 `tree state` 的职责（R53/R54 已定），两处都报会让「同一条信息两个来源」漂移 |
| R56-c | `levelLine` 是**纯函数**且上线（public），探针直接断言字符串 | 玩家分支没有真人在线，只能靠纯函数段离线验；玩家胶水只有「取 level → 拼串」两行 |
| R56-d | 该行**不写「已触顶」之类判断**，`可拿 N 点` 的 N 本身就是真话 | `points_per_level = 0`（关门槛）与 `max_points = 0`（不限）两种语义下，「5 点」不等于「等级 5」，多写一句注释反而会与 `capFor` 打架 |

---

### 4.36 技能解锁派生 `TreeService`（`unlock_skill` 的唯一消费方，D25 / M7 出口，R57 定稿）

**性质**：`TreeService` 的**只读派生**扩展，零存档变更（`ProgressStore` 不加表）、零注册表变更。上一版见 §4.33。

```java
public static java.util.Set<String>  gatedSkillPaths();                       // 归一到 path、保定义序、不可变
public static boolean                gated(String rawSkillId);                // 该技能是否被某棵树声明过
public static java.util.List<String> unlockedSkills(ServerPlayer player);     // 全名、跨树合并、path 去重保首次、不可变
public static boolean                isUnlocked(ServerPlayer player, String rawSkillId);
public static String                 unlockedText(ServerPlayer player);       // 每行 "  " + 全名；空 → "  （无）"
```

- **语义**
  - `gatedSkillPaths` = 把每棵树的**全部节点**当「已点」喂给 `TreeUnlocks.unlocked` 的结果（声明全集），按 path 归一后保定义序。
  - `gated(raw)` = `pathOf(raw)` 属于 `gatedSkillPaths()`；**空串/ null → false**（不设门槛）。
  - `unlockedSkills(player)` = 逐棵树 `TreeUnlocks.unlocked(def, selected(player, def))` 合并，**返回配置里的原写法（全名）**，去重按 path 保首次；`player == null` → 空列表。
  - `isUnlocked` 全名 / 裸名都认（比对走 path）。
  - `unlockedText` 空态固定 `"  （无）"`，非空每行 `"  " + 全名`，行间 `\n`，无首尾换行。
- **存放**：不落存档 —— 解锁集是「已点节点 + 树配置」的派生值（R57-b）。
- **谁消费**：`SkillCommand.cast` —— `gated(id) && !isUnlocked(player, id)` → 拒绝并回 `[redtale] 技能 <id> 未解锁（需要技能树节点，/redtale tree state 看已点）`。`SkillEngine.cast` 本身**不判**（R57-c）。
- **探针**：`/redtale tree probe` O / P / Q 三组（`TreeCommand.probe`，17/17）。

### 4.37 `/redtale tree skills <tree>` 声明/解锁观测面 `TreeCommand.skillsText`（D25 / M7，R58 定稿）

**性质**：只读观测面，零存档变更、零注册表变更、零新配置键。`list` / `info` / `state` / `take` / `untake` / `respec` 的文案与本版**无关**（T-0047 基线逐字不变）。

```java
public static String       skillsText(SkillTreeSpec.Definition def, ServerPlayer viewer);  // viewer 可空
public static java.util.List<String> declaredSkills(SkillTreeSpec.Definition def);
```

- **`declaredSkills(def)`** = `TreeUnlocks.unlocked(def, def.nodes().keySet())`（假装全点 → 声明集），`def == null` → 空列表。顺序 = `def.nodes()` 迭代序（`TreeUnlocks` 契约）。
- **`skillsText(def, null)`**（控制台）→ 严格 `声明技能 N 条（控制台不读玩家存档）` 一行标题 + 每条 `"\n  " + 技能原写法`；声明集为空 → 标题下一行 `"\n  （该树没有 unlock_skill 声明）"`。**不猜玩家状态**（R58-a）。
- **`skillsText(def, player)`** → 标题 `声明技能 N 条 · 已解锁 M 条`（M = `TreeUnlocks.unlocked(def, selected(player, def)).size()`）+ 每条 `"\n  " + 技能 + (" · 已解锁" | " · 未解锁")`；标注走 `TreeService.isUnlocked`（全名/裸名同一条，R58-c）。
- **命令**：`/redtale tree skills <tree>` —— 树不存在 → `[redtale] 没有技能树 <id>（现有 N 棵：<逗号分隔>）`（与 `state` 同一文案），返回 0；否则发送全文，返回声明集条数。
- **谁消费**：运营 / 玩家自查「这棵树管着哪些技能、我拿到了哪些」；`skill cast` 的门槛拒绝文案指向 `tree state`，本条是它的补充观测面。
- **探针**：`/redtale tree probe` **R 组**（`TreeCommand.probe`，18/18）。

### 4.38 内部实现类登记（**非契约面**，只做存在性对账，R63 定稿）
**性质**：本节不是接口约定，**不给 S8 当设计依据**。它存在的唯一理由是 `tools/check_contracts.py` 的
「未登记的实现类」提示通道：那 17 条提示长期常驻会把真信号埋掉。登记之后提示归零，**新写一个
`core/` 类而没登记就会立刻刺眼**。所以本节只保证「名字还在、文件还在」，不保证任何行为。

改动本节不需要同步任何代码（反过来：**改了类名必须同步本节**，这正是 `check_contracts` 会红的地方）。

| 类 | 路径（相对 `src/main/java/`） | 角色一句话 |
|---|---|---|
| `Json5` | `com/redtale/project/core/config/Json5.java` | 最小 JSON5 解析器，输出 Gson 树，零第三方依赖（D3） |
| `Json5Exception` | `com/redtale/project/core/config/Json5Exception.java` | 解析失败，带行列号，便于定位配置手误 |
| `ConfigStore` | `com/redtale/project/core/config/ConfigStore.java` | `config/redtale_project/` 全量载入与热重载（D14） |
| `AttributeGroup` | `com/redtale/project/core/attr/AttributeGroup.java` | 属性分类，只影响展示顺序与分组标题 |
| `AttributeNumbers` | `com/redtale/project/core/math/AttributeNumbers.java` | 数字格式化：最多 3 位小数、去尾零（纯 Java） |
| `AttributeBreakdown` | `com/redtale/project/core/attr/AttributeBreakdown.java` | 单属性按 modifier id 分组拆来源（D18 的 `/redtale attr`） |
| `AttackSpeedRules` | `com/redtale/project/core/attr/AttackSpeedRules.java` | `attack_speed.json5` 的解析结果（D18 声明式来源表） |
| `AttackSpeedCurve` | `com/redtale/project/core/math/AttackSpeedCurve.java` | 攻速换算纯函数（D19），三处共用的唯一实现 |
| `AttackSpeedApplier` | `com/redtale/project/core/attr/AttackSpeedApplier.java` | 把声明的东西真正写进 `ATTACK_SPEED`（固定 modifier id，先移除再加） |
| `DamageRules` | `com/redtale/project/core/math/DamageRules.java` | `damage.json5` 的解析结果：闸门 + 异常保护（D16） |
| `CritRules` | `com/redtale/project/core/damage/CritRules.java` | `crit.json5` 的解析结果：暴击开关与属性映射 |
| `CritLayer` | `com/redtale/project/core/damage/CritLayer.java` | `CriticalHitEvent` 上把暴击率/倍率落到倍率（只乘不覆盖） |
| `TargetClass` | `com/redtale/project/core/damage/TargetClass.java` | 目标分类，条件乘区的输入（pvp / pve / undead） |
| `ScriptAction` | `com/redtale/project/core/script/ScriptAction.java` | 一条已解析并校验通过的脚本 |
| `ConditionType` | `com/redtale/project/core/script/ConditionType.java` | condition 原语契约：脚本执行的守门员 |
| `TriggerType` | `com/redtale/project/core/script/TriggerType.java` | trigger 原语契约：只描述时机，事件钩子在 `GameHooks` |
| `ItemUpgradeHooks` | `com/redtale/project/core/hook/ItemUpgradeHooks.java` | D33 物品更新的被动刷新点（登录 / 换维 / 复活 / 开容器 / 区块） |

**为什么不做成 `4.x` 契约**：这些类的成员签名会随实现反复调整（`AttributeBreakdown` 的构造取过三次形态），
写进契约等于给自己上锁，而 S8 按契约写码会写死在实现细节上。契约段只留**跨模块接口**（24 个类，§2/§4.1~§4.37）。

### 4.39 专业解析与快照 `ProfessionSpec` / `ProfessionRegistry`（D24 L1+L2，R65 定稿）

**性质**：纯数据面，零命令、零事件、零存档变更。`professions/*.json5` 的**唯一**解析入口与**唯一**快照来源；L3（存档/事件）、L4（属性下发）、L5（`/redtale profession` 观测面）都只读 `ProfessionRegistry`，**不得自己再解析一遍**（R36-a / R47-b 同一条）。

```java
// L1（S8 实现，R65 验收）：只解析，不校验属性表、不读注册表
public final class ProfessionSpec {
    public static final String DIR = "professions/";
    public record Grant(String token, boolean tag, long amount) {}
    public record Definition(String id, String name, int maxLevel, ExpCurve curve,
                             java.util.Map<String, Double> attributes,
                             java.util.Map<String, java.util.List<Grant>> grants,
                             String source) {}
    public static java.util.Map<String, Definition> parse(java.util.List<ConfigFile> configs,
                                                          java.util.List<String> warnings);
    public static java.util.List<Grant> grantsOf(Definition def, String source);
    public static long resolve(java.util.List<Grant> grants, String id, java.util.Set<String> tags);
}

// L2（S7 实现）：交叉校验 + 属性键归一 + 快照
public final class ProfessionRegistry {
    public static final ProfessionRegistry EMPTY;
    public static ProfessionRegistry load(java.util.List<ConfigFile> all, ProgressRegistry progress,
                                          java.util.List<String> warnings);   // progress 可 null = 跳过重叠检查
    public java.util.Map<String, ProfessionSpec.Definition> all();            // 不可变，保文件顺序
    public ProfessionSpec.Definition get(String id);                          // 按 id 全名，精确
    public ProfessionSpec.Definition find(String idOrPath);                   // id 或裸 path 同一条
    public boolean has(String idOrPath);
    public int size();
    public java.util.List<String> sortedIds();
    public int attributeTotal();
    public java.util.List<String> warnings();
    public String describe();                                                 // "N 个专业（M 条属性）"
}
```

- **顺序契约**：`load` 必须排在 `ProgressRegistry.load` **之后**（重叠检查要 `jobs()` 的现成事实），与 `SkillTreeRegistry.load` 同一条纪律（R65-d）。
- **属性键规范形态** = `AttributeSpec.id()`：自建属性裸 path（`mining_efficiency`）、原版带命名空间（`minecraft:generic.luck`）。`professions/` 里三种写法（裸名 / `redtale_project:` / `minecraft:` / 点号形态）都由 `AttributeSpecs.resolve` 归一；**表外属性丢弃并告警**，不静默（R65-c）。
- **id 重叠**：`professions` 与 `jobs/` 按 path 比（`mining` ↔ `redtale_project:mining`）→ 告警但**保留定义**（PROFESSION §2，R64-d）；告警文案含 `与 jobs/ 里的职业 <path> 重叠`。
- **曲线正性不在本层判**：`ExpCurve` 构造函数已把 `base ≤ 0 / growth ≤ 1 / exponent ≤ 0` 回落默认，且 `expForLevel` 有 1e9 硬顶 —— 本层重复判就是永不可测的死分支（R65-a）。
- **不做**：tag 是否存在（datapack 数据，离线无答案，PROFESSION §4.3）、掉落、事件、存档、命令、UI。
- **探针**：`build/probe/ProfessionSpecProbe`（69/69，L1）/ `build/probe/ProfessionRegistryProbe`（38/38，L2）。`build/` 不入库。

### 4.40 专业服务层与三个经验源 `ProfessionService` / `ProfessionHooks`（D24 L3+L4，R66 定稿）

```java
// L3+L4（S7 实现）：发经验 + 属性下发。纯函数零 MC 依赖，写路径只在服务端主线程。
public final class ProfessionService {
    public static final String SRC_MINE  = "mine";
    public static final String SRC_CRAFT = "craft";
    public static final String SRC_SMELT = "smelt";
    public static final String ID_ROOT   = "profession/";

    // 纯：一次动作给多少
    public static long amountFor(ProfessionSpec.Definition def, String source, String id, Set<String> tags);
    public static java.util.Map<String, Long> plan(java.util.Map<String, ProfessionSpec.Definition> all,
                                                   String source, String id, Set<String> tags);

    // 写：发放（返回「专业 id → 实发经验」，没命中的不在表里）
    public static java.util.Map<String, Long> award(MinecraftServer server, UUID playerId, String source,
                                                    String id, Set<String> tags);

    // 读：等级 / 累计
    public static int levelOf(ProfessionSpec.Definition def, long total);
    public static long expOf(MinecraftServer server, UUID id, String profId);

    // 下发
    public record Planned(String id, String attribute, double amount) {}
    public static String idOf(ProfessionSpec.Definition def, String attribute);   // profession/<专业>/<属性>
    public static String prefixOf(String profId);                                 // redtale_project:profession/<专业>/
    public static java.util.List<String> declaredIds(ProfessionSpec.Definition def);
    public static java.util.List<Planned> planGrants(ProfessionSpec.Definition def, int level);
    public static int applyAttributes(ServerPlayer player);
    public static int removeAll(ServerPlayer player);
    public static java.util.Map<String, Double> snapshot(ServerPlayer player);    // modifier id → 数值
    public static int onLogin(ServerPlayer player);
    public static int applyAll(MinecraftServer server);
}

// 事件层：只做「MC 对象 → (id, tag 集)」翻译，判定与写入全在上面的服务层。
public final class ProfessionHooks {
    @SubscribeEvent public void onBlockBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event);
    @SubscribeEvent public void onCraft(net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent event);
    @SubscribeEvent public void onSmelt(net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemSmeltedEvent event);
}
```

- **`tags` 形态**：`ns:path`，**不带** `#`（与 `ProfessionSpec.resolve` 的入参一致）；`amountFor` / `plan` 内部会把传进来的 `#xxx` 去掉，两种写法都收。
- **一次动作只发一条**（PROFESSION §4.2）：精确 id 命中即止 → 否则命中 tag 里取**最大** → 否则 `default` → 都没有 = 0（不发、不告警）。判定复用 `ProfessionSpec.resolve`，**仓库里只有这一份匹配器**。
- **`craft` 不乘件数**（§4.4）：按结果物品 id 查一次，`stack.getCount()` 不参与。
- **modifier id**：`redtale_project:profession/<专业 path>/<属性 path>`，`ADD_VALUE`；值 = `per_level × (level-1)`，`level < 2` 只清不加。
- **清场按前缀**：`redtale_project:profession/<专业>/` 扫 `AttributeMap`（`getSyncableAttributes`），**不按当前声明清单**（R53-b 的幽灵 modifier）。`removeAll` 用 `redtale_project:profession/` 全清。
- **重算点**：`ProgressService.onLogin` / `applyAll` 里与等级、职业、技能树**同一次**做完（PROFESSION §5），不做第二次遍历。
- **只在真发出时重下发**：`ProfessionHooks` 只在 `award` 返回非空时调 `applyAttributes`（R66-e）。
- **存档**：`ProgressStore` **v3**，`professions: { "<profId>": <long> }`；**升版早于写入路径**（R64/R66）。v1/v2 档读起零告警、缺键即空桶。
- **不做**：tag 是否存在、掉落、方块再生、技能树 `classes`、GUI/HUD。
- **验收入口**：`/redtale exp profession`（控制台列定义 / 玩家列进度）、`/redtale exp profession <id> <amount>`、`<id> set <value>`、`/redtale exp profession probe`（6 组，控制台可跑）。

### 4.41 显示口径生效快照观测面 `DisplayCommand` / `/redtale display`（D20 / Q-023 收口，R70 定稿）

```java
// S8 交付（T-0065，R69 派 / R70 验）：单类 + RedtaleCommand 一行挂载。
public final class DisplayCommand {
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
    public static String text(com.redtale.project.core.config.DisplaySpec.Settings settings, int warningCount);
}
```

- **唯一口径来源**：`text()` 只吃 `RedtaleCore.get().display()` 的**生效快照**，不读文件（R69-b：`config/.../display.json5` 删了会重建、写歪会回落，文件 ≠ 生效值）。`warningCount = RedtaleCore.get().configWarnings().size()`。
- **文案逐字**（全角冒号/间隔号）：首行 `[redtale] 显示口径：DPS <开|关> · 属性明细 <开|关> · 假想目标 <id> · 来源 <source>`；`source` 空串写 `未载入（默认值）`。仅当 `warningCount > 0` 追加次行 `  本次 reload 告警 N 条（/redtale reload 看详情）`（**行首两个空格，空格后直接是「本次」，没有间隔号**，N 为数字 —— 实测见 T-0065 验收行）。
- **返回值**：`settings.showDps() ? 1 : 0` —— 命令执行成功即返回，不返回 Brigadier 失败码。
- **不做**：不加子命令/参数/别名、不读写文件、不 import `net.minecraft.*` 之外的新依赖、不改 `DisplaySpec`（R69 已验）/ `ContentTooltip` / `RedtaleCore` / `ConfigStore`。
- **验收**：离线 `DisplayCommandProbe` 13/13（四组文案 + node 结构 + 反射签名）；测试服 RCON 四组逐字（默认值 / 两开关开+自定义目标 / 语义坏配置回落+告警行 / 还原零告警），`validate 0`、redtale 零 ERROR。第三组 `source="" → 未载入（默认值）` 由离线探针覆盖（测试服删文件会重建，走不到空串分支，R68-b 记「未验+原因」）。

### 4.42 刷怪预算数值收口 `SpawnBudget`（M6，R71 定稿）

```java
// S8 交付（T-0066，R70 派 / R71 验）：纯静态工具类，零接线、零 MC import。
public final class SpawnBudget {
    public static final int DEFAULT_CAP = 8;   // 缺省 / 非法回落值
    public static final int MIN_CAP = 1;
    public static final int MAX_CAP = 4096;
    public static int clamp(int value);                 // [1,4096]，比较不用算术（MIN/MAX 不溢出）
    public static int fromConfig(double raw);           // 非有限/非整数/越界 → 8
    public static int takePerTick(int cap, int queueSize);
    public static int ticksToDrain(int cap, int queueSize);
    public static String describe(int cap, int queueSize);  // "每 tick 上限 N · 队列 Q 件 · 预计 T tick 排空"
}
```

- **唯一口径**：`per_tick_cap` 数值规则只此一处实现，两处委托 —— `SpawnSettings` 配置面走 `fromConfig`、`SpawnReplacer` 运行期走 `clamp`（R71 接线，javap 已确认调用点）。改规则只改本类，不许在委托方复制第二份。
- **两条路径的前置守卫不同**（R71-b）：命令 `/redtale spawn replace cap <n>` 在 Brigadier `integer(1,4096)` 层就拒绝越界（到不了 `clamp`）；配置 `spawn.json5` 无此守卫，非法值经 `fromConfig` 回落 8 并告警。**不是「命令 clamp 到边界」vs「配置回落 8」**，别按旧台账记。
- **`0` 不表示关闭**（R55-a 延续）：写 0 → 回落 8 + 告警，与 D16 的 `0 = 关闭` 刻意相反（关闭是防洪阀事故）。
- **验收**：离线探针 `SpawnBudgetProbe` 53/53；测试服两路径分别实测（命令越界被拒 / 配置三种非法回落 8 + 1 告警 / 合法边界生效）；javap 确认两处委托已编译进 jar。
- **配置面对账**：`spawn.json5` 的起飞前离线对账由 T-0067（`check_spawn.py`，R71 派 / **R72 VERIFIED**）提供，已接进 `tools/check_all.py`（`共 17 个脚本`）；`spawn_rules/` 仍归 `check_mobs.py`。工具侧数值口径与 `SpawnBudget.fromConfig` 同构但 Python 独立实现（卡面钉死 7 检查项，不 import Java）。

### 4.43 reload 变更摘要 `ConfigDiff` / `ConfigStore.mtimes()`（D14 观测面，R73 定稿）

```java
// S8 交付（T-0068，R72 派 / R73 VERIFIED）：纯静态差分，零接线、零 IO、零 MC import。
public final class ConfigDiff {
    public record Report(List<String> added, List<String> removed, List<String> changed) {}
    public static Report between(Map<String, Long> before, Map<String, Long> after);
    public static String describe(Report report);   // "新增 A · 删除 B · 变更 C"（三段恒写，含 0）
}
// S7 接线（R73）：配置目录扫描，与 loadAll 同一文件集合（仅 *.json5、跳过 "_" 开头）
public Map<String, Long> ConfigStore.mtimes();      // 相对路径 → mtime(ms)
```

- **跨 reload 差分，不是单次 reload 内**：`RedtaleCore.lastConfigMtimes`（上次**成功** reload 时快照）↔ 本次 `config.mtimes()`。台账 R73 初稿写「ensureDefaults 后取一次、解析完成再取一次」是笔误——同一次 reload 内两次扫描恒等，永远 `新增 0 · 删除 0 · 变更 0`，验不出任何形态；实测按 R71-a 口径推翻，改为跨 reload 存字段。
- **只在显式 reload 打印**：`reload(boolean allowResourceReload)` 中仅 `true`（管理员敲 `/redtale reload`）走 `LOG.info("配置变更：{}", ...)`；启动期 `reload(false)` 取快照推进字段但不打日志——否则启动首快照为空会得到全 added 噪声（配置文件数那么多）。文案 `配置变更：新增 A · 删除 B · 变更 C`，S7 定，非卡面钉死。
- **快照推进只在 `outcome.clean()` 分支**：脚本层有错误时保留上一份干净快照，避免脏 reload 把基准冲掉。
- **删默认件不算「删除」**：`reload` 开头 `ensureDefaults()` 会重建缺失的默认件 → mtime 变 → 计入「变更」。要验「删除」形态必须用**非默认件**（R73 实测：删 `crit.json5` 得 `新增 1 · 删除 0 · 变更 2`；删自建 `probe_add.json5` 才得 `新增 0 · 删除 1 · 变更 0`）。
- **验收**：离线探针 `ConfigDiffProbe` 37/37 + S7 独立边界 6/6；测试服 1 启停（`Done 2.089s`）四形态逐字：基线全 0 / 增+改+删默认件 `新增 1 · 删除 0 · 变更 2` / 零改动再 reload 全 0 / 删非默认件 `新增 0 · 删除 1 · 变更 0`；下划线文件 `_probe.json5` 跳过（全 0）；`validate 0`、redtale ERROR 0。

### 4.44 伤害类型引用对账 `check_damage_types.py`（T-0079，R83 派 / R84 VERIFIED，对账网第十例）

- 只读扫 `skills/*.json5`、`scripts/*.json5` 的 `damage`/`damage_aoe` 原语 `args.damage_type` + `damage.json5` 的 `multiplier.category_attributes[].type`，核裸 id 是否真在 `data/redtale_project/damage_type/*.json` 注册（外加内建 `generic`）。带命名空间只认 `redtale_project:`，其它命名空间跳过。
- 已接进 `tools/check_all.py`（`共 28 个脚本`，R84 接线）。绿 = `共 1 份伤害类型表 · 0 条问题`，当前基线 4 处引用 / 4 注册类型。
- 覆盖的是 `check_scripts`（只验 type 是原语）与 `check_numeric`（只验属性 id）之间的缝：`DamageEffect.source()` 对未知类型只 `warnOnce` 后回退、`DamageLayer` 白名单只认 `redtale_project:*`，写歪 = 属性乘区静默失效（R83-a/b）。

### 4.45 刷怪条件值域对账 `check_spawn_conditions.py`（T-0080，R84 派，对账网第十一例）

- 只读扫 `spawn_rules/*.json5` 的 `conditions{}` 七维（world/biome/light/time/y/outside/difficulty）形态与值域，按 `docs/SPAWN-RULES.md` §5：time∈{day,night,any}、difficulty 四档、light 0~15、y/light 的 min<=max、outside 必须 bool、world/biome/difficulty 是非空字符串数组。
- 填补 `check_mobs.check_rule` 的盲区：该函数只核 spawn_rules 顶层 id/action/mob/chance/per_chunk_cap/priority，从不进 `conditions`。写歪运行期按 §5「求值失败=该维度不通过且不告警刷屏」，编译绿、全 check 绿、刷怪替换静默失效（R84-c）。
- 已接进 `tools/check_all.py`（`共 29 个脚本`，R85 接线）。T-0080 `[VERIFIED]`（R85）：基线 `共 1 份刷怪规则条件表 · 0 条问题`、六夹具 A~F 逐字 EXIT=1、wc=145。

### 4.46 技能条件值域对账 `check_skill_args.py`（T-0081，R85 派，对账网第十二例）

- 只读扫 `skills/*.json5` 的 `conditions[]`，只核三类已知条件的 args 值域：`health_below.args.ratio` / `chance.args.chance` 必须是 [0,1] 数字（bool 不算），`always` 的 args 任意。未知 type 跳过（合法性归 `check_skills`）。
- 填补 `check_skills.check_skill` 的盲区：该函数只核 `conditions[i].type` 合法、`args` 只看是不是对象，从不核取值；而 `HealthBelowCondition`/`ChanceCondition` 里 `getAsDouble()` 直接用无值域夹，写 `ratio:1.5` 静默恒真、`chance:-0.2` 静默恒假——编译绿、全 check 绿、技能触发条件永久失效（R85-d）。
- 同口径已在 `check_mobs.check_drop` 对 drop 的 chance 核 [0,1]；effects 的 amount/radius 有运行期 `clamp01`/`Math.min` 夹、非静默洞，明确不核。
- 已接进 `tools/check_all.py`（`共 30 个脚本`，R86 接线）。T-0081 `[VERIFIED]`（R86）：基线 `共 1 份技能条件值域表 · 0 条问题`、六夹具 A~F 逐字 EXIT=1、wc=129。

### 4.47 脚本条件值域对账 `check_script_args.py`（T-0082，R86 派，对账网第十三例）

- 只读扫 `scripts/*.json5` 的 `conditions[]`，只核两类已知条件的 args 值域：`health_below.args.ratio` / `chance.args.chance` 必须是 [0,1] 数字（bool 不算），`always` 与未知 type 跳过（合法性归 `check_scripts`）。
- 填补 `check_scripts.check_script` 的盲区：该函数只核 `conditions[i].type` 合法、`args` 只看是不是对象，从不核取值；而 `HealthBelowCondition`/`ChanceCondition` 里 `getAsDouble()` 直接用无值域夹，写 `ratio:1.5` 静默恒真、`chance:-0.2` 静默恒假、非数字抛异常——编译绿、全 check 绿、脚本触发条件永久失效。
- 与 §4.46（技能层）同源不同对象：`scripts/` 与 `skills/` 两套独立配置 + 两个独立 check，改一个不带动另一个（R86-a）。
- 已接进 `tools/check_all.py`（`共 31 个脚本`，R87 接线）。T-0082 `[VERIFIED]`（R87）：基线 `共 1 份脚本条件值域表 · 0 条问题`、六夹具 A~F 逐字 EXIT=1、wc=129。

### 4.48 怪物装备物品 id 对账 `check_mob_equipment.py`（T-0084，R88 派，对账网第十五例）

- 只读扫 `mobs/*.json5` 的 `equipment{}`，核红tale 命名空间下 slot → 物品 id 的 path 是否 ∈ 14 基底（`ItemBase` enum 写死 `BASE_IDS`）；外部命名空间跳过（离线无注册表）。缺失/空 equipment 合法。
- 填补 `check_mobs.check_mob` 的盲区：该函数只核 `equipment[slot]` 是带冒号的 id，从不核 id 真能解析成物品；而 `MobSpawner.applyEquipment` 对未知 id 只 `skips.add`、`Result.skips()` 全仓无人读 → 怪物光着手出生、无红无 WARN（R88-b）。
- 形态是跨配置引用（同 §4.44 damage_type），非数值/字符串枚举值域。当前基线 2 份怪 / 4 处引用 / 0 问题。已接进 `tools/check_all.py`（`共 33 个脚本`，R89 接线）。T-0084 `[VERIFIED]`（R89）：基线 0 问题 / 六夹具 A~F 逐字 EXIT=1 / wc=137、边界 15/15。

### 4.49 消耗品脚本原语 id 对账 `check_use_script.py`（T-0085，R89 派，对账网第十六例）

- 只读扫 `items/*.json5` 的 `use.script[]`，核每项 effect 原语 id（`effect` 键优先、`type` 键回落）是否 ∈ VALID（`check_scripts.planned()` ∪ `EFFECTS`，27 个）；外部命名空间（带冒号）跳过。缺失/空 use / script 合法。不核 `use.effects[]`（原版 MobEffect id，离线无注册表）与 args 值域。
- 填补三处盲区：`check_items.check_item` 从不读 `use` 段、`check_scripts.collect` 只扫 `scripts/`、`check_skills.collect` 只扫 `skills/`、`check_effect_target` 只扫脚本/技能 effects——items 内嵌的 `use.script[].effect` 无人核；运行期 `ContentItem` 交 `ScriptEngine.runCalls`，未知原语只 `log.warn` + 跳过、`done` 不增且返回值被丢弃 → 喝汤脚本静默不跑、全 check 绿（同 R88-b「收集/告警没人读」，对账网第十六例）。
- 形态是跨配置原语 id 引用（同 T-0079 damage_type / T-0084 装备 id），非数值/字符串枚举值域。当前基线 7 份物品 / 2 条引用（`message`/`console_log`）/ 0 问题。已接进 `tools/check_all.py`（`共 34 个脚本`，R90 接线）。T-0085 `[VERIFIED]`（R90）：基线 0 问题 / 六夹具 A~F 逐字 EXIT=1/0/1/1/0/1 / wc=123、边界 18/18。

### 4.50 伤害乘区白名单对账 `check_damage_whitelist.py`（T-0086，R90 派，对账网第十七例）

- 只读扫 `damage.json5` 的 `multiplier.damage_types[]`，核白名单模式：`*` 跳过（归 `check_numeric`）、`ns:*` 只许 `redtale_project` / `minecraft` 两个命名空间、`redtale_project:<path>` 必须 ∈ 已注册伤害类型（`check_damage_types.read_registered` 复用，含内建 `generic`）、外部精确 id 跳过（离线无注册表）。接口 `NS` / `read_entries` / `check_whitelist` / `main` 由 S7 定死；T-0086 派单时未实现、未接线，基线 1 条白名单 / 4 注册类型 / 0 问题。
- 填补 `check_numeric.check_damage` 与 `check_damage_types.read_refs` 之间的缝：前者只核元素是「非空字符串且非 `*`」，后者只扫 skills/scripts 的 damage 原语与 `category_attributes[].type`，都不进 `damage_types[]`；运行期 `MultiplierRules.appliesTo()` 逐条走 `matches()` 精确字符串匹配，无 WARN 无夹，写歪命名空间 = 全服自定义伤害静默不吃属性乘区（R90-a）。
- 与 §4.44（具体 damage_type 引用）同源不同对象：一个核「某条伤害写什么类型」，一个核「哪些类型进乘区」，配置键与运行期入口都不同（R86-a 判据）。
- 已接进 `tools/check_all.py`（`共 35 个脚本`，R91 接线）。T-0086 `[VERIFIED]`（R91）：基线 0 问题 / 六夹具 A~F 逐字 EXIT=1/0/0/1/1/0 / wc=129。

### 4.51 技能树前置可达性对账 `check_tree_reach.py`（T-0087，R91 派，对账网第十八例）

- 只读扫 `skill_trees/*.json5` 的 `nodes[*].requires`，建「节点 → 合法前置」图（自环 / 不存在节点 / 非数组前置过滤，归 `check_trees` 不重复报），固定点迭代求可达集；不在可达集的节点（环上或依赖环）报「节点 <id> 永远不可达（requires 成环或依赖不可达节点）」。接口 `read_nodes` / `unreachable` / `read_trees` / `main` 由 S7 定死；T-0087 派单时未实现、未接线，基线 1 棵树 / 10 节点 / 0 不可达。
- 填补 `check_trees.check_tree` 的盲区：它只核 requires 是数组、元素存在且 `!=name`，二元/三元环全绿；运行期 `TreePoints.missingPrereqs/canTakeWithCap` 要求前置全在 `selected`，环上节点永远 `MISSING_PREREQ`，其上 `unlock_skill` 技能永久锁死，`SkillCommand` 只回「技能未解锁」、零 WARN（R91-a 图结构静默死锁）。
- 形态从「值域/引用」扩到**图结构**：离线可判、不依赖注册表/JAR；不核 id/name/cost/effects（归 `check_trees`）。已接进 `tools/check_all.py`（`共 36 个脚本`，R92 接线）。T-0087 `[VERIFIED]`（R92）：基线 0 问题、六夹具 A~F 逐字、wc=165、S7 边界 18/18、默认根 `defaults/` 回落生效。

### 4.52 附魔 exclusive_set 引用形态对账 `check_enchant_exclusive.py`（T-0088，R92 派，对账网第十九例）

- 只读扫 `enchantments/*.json5` 的 `exclusive_set`，核引用形态：`#<ns>:<path>` tag 引用只许 `minecraft` / `redtale_project` 两个命名空间、path 非空且不含 `..`；单条附魔 id 只许 `<ns>:<path>` 或裸 id（`[a-z0-9_/.-]+`）；字段可省略（`None` 跳过）。接口 `VALID_NS` / `read_configs` / `check_ref` / `main` 由 S7 定死；T-0088 派单时未实现、未接线，基线 2 引用 / 0 问题（`soul_reap`=#redtale_project:...、`super_sharpness`=#minecraft:...）。
- 填补 `check_enchants.check_file` 的盲区：它只核 id/max_level/supported_items/description/effects 脚本引用，不进 `exclusive_set`；运行期 `EnchantmentGenerator.java:40` 把该字段列进 PASS_THROUGH 原样透传、`numericKey()` 只验数值键，`EnchantableTags.java:154-155` 对非自家 ns 直接 continue（写歪命名空间时连补空 tag 的 WARN 都不触发），原版加载时按不存在 tag 当空集 → 本该互斥的附魔可共存、无红无 ERROR（R92-a 透传字段引用型）。
- 只核「写了的形态」，不判 tag/附魔 id 是否真存在（离线无注册表），不读 datapack、不核 id/max_level/description/supported_items/effects（归 `check_enchants`）。已接进 `tools/check_all.py`（`共 37 个脚本`，R93 接线）。T-0088 `[VERIFIED]`（R93）：基线 `共 2 份附魔互斥引用表 · 0 条问题` / `-v` 2 引用·2 配置 / 六夹具 A~F 逐字 EXIT=1/0/0/1/1/0 / wc=143、S7 边界 18/18。

### 4.53 宝石孔位类型可达性对账 `check_gem_types.py`（T-0089，R93 派，对账网第二十例）

- 只读扫 `items/*.json5` 的 `gem.type` 与 `sockets.types[]`，按运行期口径 `trim + toLowerCase()` 归一：宝石类型必须至少被某个孔类型接受（`any` 通配或同值）；`sockets.count > 0` 但无 `types` 时按运行期补位语义视作 `any`；非字符串 / 空串跳过（归 `check_items`）。接口 `ANY` / `read_items` / `gem_types` / `socket_types` / `unreachable` / `main` 由 S7 定死；T-0089 派单时未实现、未接线，基线 7 份物品 / 2 种宝石类型 / 2 种孔类型 / 0 不可达。
- 填补 `check_items.check_item` 的盲区：该函数只核 `sockets.types` 元素是字符串、gem 段只核 stats/tier，从不看类型值；`SocketSpec.Layout` 明写「孔类型词汇开放（不做枚举校验）」，`types()`/`type()` 只做小写归一，拼错无 WARN；`Socketer.accepts()` 严格字符串相等 → 永远 `TYPE_MISMATCH`、宝石镶不上，reload 零告警（R93-a/b/c）。
- 只核开放词汇的**跨字段可达性**，不引入固定枚举白名单（否则尺子违反 `SocketSpec` 设计）；不核 `count`/`tier`/`stats`/`id`/`base`（归 `check_items`）、不要求每个孔都有宝石能填、不读存档里的已镶宝石。已接进 `tools/check_all.py`（`共 38 个脚本`，R94 接线）。T-0089 `[VERIFIED]`（R94）：基线 0 问题 / 六夹具 A~F 逐字 EXIT=1/0/0/1/0/1 / wc=174、S7 边界 9/9。

### 4.54 附魔脚本参数同步对账 `check_enchant_args_sync.py`（T-0090，R94 派，对账网第二十一例）

- 只读扫 `enchantments/*.json5` 中 `type == redtale_project:scripted` 的 `effect.args` 数值参数，与被引用 `scripts/*.json5` 的 `effects[].args` 数值逐键比对：新参数必须两处同名；历史别名冻结在 `ALIASES = {"heal_ratio": "ratio"}`，不推断、不模糊匹配；脚本自有常量不报。bool/非数字跳过，差值容差 `1e-9`。接口 `SCRIPTED` / `ALIASES` / `read_enchants` / `read_scripts` / `calls` / `numbers` / `diffs` / `main` 由 S7 定死；T-0090 派单时未实现、未接线，基线 1 调用 / 2 参数 / 1 脚本 / 0 问题。
- 填补两份已有检查之间的缝：`check_enchants._script_refs` 只核 script id 存在、`check_script_args.check_args` 只核 conditions args 值域，都不读 `scripted.args` 的数值。运行期 `ScriptedEnchantmentEffect.java:90` 把附魔 args 灌进 `ctx.vars()`，`ScriptContext.expand()` 只在字符串模板里展开 `%var.*%`；`HealEffect.run()` 的 `ratio`/`per_level` 由 `num(args,key)` 读脚本字面值（只有非数字才 WARN）→ 改附魔 `heal_ratio` 后日志显示新值、实际回血仍按脚本旧值，零红零 ERROR（R94-a/b）。
- 只核「两处写着同一份数值是否相等」，不核参数值域（归 `check_script_args`）、不核 id/weight/anvil_cost/exclusive_set（归 `check_enchants` / `check_enchant_exclusive`）、不核原版附魔组件数值、不引入 `%var%` 运行时解析、不改 Java。已接进 `tools/check_all.py`（`共 39 个脚本`，R95 接线）。T-0090 `[VERIFIED]`（R95）：基线 0 问题 / 六夹具 A~F 逐字 EXIT=1/0/1/1/0/1 / wc=174、S7 边界 18/18。

### 4.55 词条等级 / 类型可达性对账 `check_affix_reach.py`（T-0091，R95 派，对账网第二十二例）

- 只读扫 `affixes/*.json5` 与 `affix_pools/*.json5`：对每个池，凡 `slots[kind]` 是 >0 整数的段，要求至少一条被该段引用的词条同时满足 `kind` 相同、`item_level.min <= ITEM_LEVEL <= max`；否则报该段不可达。`ITEM_LEVEL = 1` 由 S7 从物品工厂源码冻结写死（S8 不读源码、不推断）；M3 接入等级系统后由 S7 改卡常量。`ident()` 按 `:` 取 id 最后一段；bool/NaN/Inf 不算数字。接口 `ITEM_LEVEL` / `KINDS` / `ident` / `read_defs` / `read_pools` / `covers` / `unreachable` / `main` 由 S7 定死；T-0091 派单时未实现、未接线，基线 3 词条 / 1 池 / 2 有效槽位段 / 0 问题。
- 填补两份已有检查之间的缝：`check_items.check_affix` 只核 `item_level` min/max 为数字且 `min<=max`，`check_pool` 只核段内引用 id 存在与权重>0，都不进等级与 kind。运行期 `AffixRoller.pick()` 对越界等级与 kind 不符只 `continue`，候选空则 `break` 留空槽，无 WARN / ERROR；`check_all` 39 把尺子全绿（R95-a）。
- 只核「固定物品等级下能否摇出至少一条」，不核 id/weight/kind 合法性、stats 属性 id、applies_to 基底（归 `check_items`）；不核互斥组与槽位数的联合可填满性（是否故意留空槽属取舍，留池，R92-b）；不核怪物技能 chance / cooldown（运行期有 clamp，R86-b）。已接进 `tools/check_all.py`（`共 40 个脚本`，R96 接线）。T-0091 `[VERIFIED]`（R96）：基线 0 问题 / `-v` 3 词条·1 池·2 有效段·物品等级 1 / 六夹具 A~F 逐字 EXIT=1/0/1/1/0/1 / wc=158、S7 边界 21/21。

### 4.56 套装档位装备槽可达性对账 `check_set_reach.py`（T-0092，R96 派，对账网第二十三例）

- 只读扫 `sets/*.json5` 的 `pieces[]` 与 `bonuses[].count`，经 `items/*.json5` 的 `base` JOIN S7 冻结的 `SLOT_OF`（14 基底 → 6 装备槽；`ring`/`amulet` 当前归 MAINHAND，M3 接 Curios 后由 S7 改表）。有效档数上界 = pieces 覆盖的不同槽位数；`count` 大于上界即报「档永远不可达」。`ident()` 按 `:` 取 id 最后一段；bool 不算整数；坏文件/缺字段归 `check_items` 跳过。接口 `SLOT_OF` / `ident` / `read_items` / `read_sets` / `reachable_slots` / `unreachable` / `main` 由 S7 定死；T-0092 派单时未实现、未接线，基线 1 套 / 2 件 / 2 档 / 2 可达槽 / 0 问题。
- 填补两份已有检查之间的缝：`check_items.check_set` 只核 `count ≤ len(pieces)` 与 pieces id 存在，`check_items.check_item` 只核 `base ∈ 14 基底`，都不看「同一内容戴两件只算一件、同一槽只能放一件」。运行期 `SetBonus.counts()` 只统计 6 个装备槽里带 `ContentData.setId()` 的不同内容 id，`SetSpec.activeBonuses()` 只返回 `count <= wornPieces` 的档、不可达档零 WARN / ERROR → 写进 3 件同槽的档位静默永不触发（R96-a）。
- 形态是跨三份配置的 JOIN（sets → items → 冻结槽位表），不同于前 22 例的两份对账；首次核「档位能否被玩家穿出来」。只核可达性，不核 id/name/pieces 存在/count 合法性/stats（归 `check_items`）；不核互斥组导致空槽（取舍留池）；不读存档 / 原版装备（运行期只认自家 `ContentData.setId()`）。已接进 `tools/check_all.py`（`共 41 个脚本`，R97 接线）。T-0092 `[VERIFIED]`（R97）：基线 0 问题 / `-v` 1 套·2 件·2 档·2 槽 / 六夹具 A~F 逐字 EXIT=1/0/1/0/0/1 / wc=173、S7 边界 7/7。

### 4.57 物品绑定技能完整 id 引用对账 `check_ability_refs.py`（T-0093，R97 派，对账网第二十四例）

- 只读扫 `items/*.json5` 的 `abilities[]` 字符串元素，按**完整字符串**（含命名空间全名）比对 `skills/*.json5` 的 `id`，未命中即报。**绝不归一命名空间**（禁止 `path_of` / `split(":")` 取后段）——这是本尺子存在的全部意义。`read_ids(root,sub)` 收完整字符串 id；`read_items(root)` 返 `(rel,data)`；`unmatched(items,skill_ids)` 按文案升序；`main()` CLI `--dir` / `-v`。接口由 S7 定死；T-0093 派单时未实现、未接线，基线 7 物品 / 4 技能 id / 1 条 abilities 引用 / 0 问题（S7 已离线核判定逻辑 7/4/1/0）。
- 填补两份已有检查之间的缝：`check_items.check_item:71-74` 唯一核 abilities，但 `path_of()` 去命名空间比对、`ids_of()` 也去命名空间收 id → 写歪 ns（`redtale_projectX:gale_slash` / `minecraft:gale_slash`）归一后照样命中、全绿。运行期 `ItemContent.parseAbilities` 只查「含冒号/不重复」不校验存在，`SkillRegistry.get()` 按完整字符串 key 取 → `SkillEngine` 返 `NO_SKILL`，`ContentItem.useAbility:99-101` 打一次性 WARN 后 `pass`（物品还能丢能存）→ 右键永远放不出技能、零红零崩（R83-b，对账网第二十四例，首次核命名空间段本身）。
- 只核「abilities 字符串元素能否按完整 id 命中技能表」，不核 id/base/rarity/stats/sockets/set_id/gem（归 `check_items`）、不核技能定义自身合法性（归 `check_skills`）、不读源码/存档、不改运行期。当前未接 `check_all`，T-0093 VERIFIED 后 R98 接 → 应 `跑成 42`。
- T-0093 `[VERIFIED]`（R98）：基线 0 问题 / `-v` 7 物品·4 技能 id·1 引用 / 六夹具 A~F 逐字 EXIT=1/0/1/0/0/1 / wc=110、禁用 grep=0、`--dir NO_SUCH` 1 条读失败；已接进 `tools/check_all.py`（`共 42 个脚本`，R98 接线）。

### 4.58 怪物绑定技能完整 id 引用对账 `check_mob_skills.py`（T-0094，R98 派，对账网第二十五例）

- 只读扫 `mobs/*.json5` 的 `skills[].skill`，按**完整字符串**（含命名空间全名）比对 `skills/*.json5` 的 `id`，未命中即报。**绝不归一**（禁 `path_of` / `split(":")` 取后段）——与 §4.57 同源但消费者不同。`read_ids(root,sub)` 收完整字符串 id；`read_mobs(root)` 返 `(rel,data)`；`unmatched(mobs,skill_ids)` 只取 dict 元素的字符串 `skill` 字段、按文案升序；`main()` CLI `--dir` / `-v`（k = dict 元素且 skill 是字符串的字段数之和，非数组长度）。接口由 S7 定死；T-0094 派单时未实现、未接线，基线 2 怪 / 4 技能 id / 3 引用 / 0 问题（S7 已离线核 2/4/3/0）。
- 填补 `check_mobs.py:88-95` 的缝：它对 mob skills 与技能表 id 两边都过 `path_of`（`:10-14` 去 ns、`ids_of:34` 收表 id 时已抹 ns），写歪 ns 甚至裸名全绿。运行期 `MobSpec.skill:198-207` 只收非空字符串（连冒号都不查），`SkillRegistry.get()` 完整 key 取不到 → `SkillEngine.castMob:158-166` 返 `NO_SKILL` **零日志**，`MobSkillCaster.tick` 每 10 tick 静默重试、`MobSpawner.spawn` 不读 skills 照常出生；唯一发现手段是手工 `/redtale mob check`。静默形态强于 §4.57（那边至少一次性 WARN），R98-b 同源按静默强弱定序（R97-c 落地）。
- 只核 `skills[].skill` 能否按完整 id 命中技能表，不核 cooldown_ticks/chance/drops/equipment/attributes（归 `check_mobs` / `check_mob_equipment`）、不核技能定义合法性（归 `check_skills`）、不读源码/存档、不改运行期。drops 离线同源但运行期 `warnOnce`+原版兜底 → 留池；spawn_rules.match 比对原版 registry → 不同源排除（R98-c）。T-0094 `[VERIFIED]`（R99）：基线 0 问题 / `-v` 2 怪·4 技能 id·3 引用 / 六夹具 A~F 逐字 EXIT=1/0/1/0/0/1 / wc=114、禁用 grep=0、`--dir NO_SUCH` 1 条读失败；已接进 `tools/check_all.py`（`共 43 个脚本`，R99 接线）。

### 4.59 词条池词条 id 完整字符串引用对账 `check_affix_pool_refs.py`（T-0095，R99 派，对账网第二十六例）

- 只读扫 `affix_pools/*.json5` 的 `prefix`/`suffix`/`core` 三段键，按**完整字符串**比对 `affixes/*.json5` 的 `id`，未命中即报。**绝不归一**（禁 `path_of` / `split(":")` / `rsplit` / `ident(`）——与 §4.57/§4.58 同源但对象是词条池，且首次是「裸名定义 vs 加 ns 引用」的不对称。`read_defs(root)` 收完整字符串 id；`read_pools(root)` 返 `(rel,data)`；`unmatched(pools,def_ids)` 只取段 dict 的字符串键、按文案升序；`main()` CLI `--dir` / `-v`（k = 各池三段 dict 字符串键数之和）。接口由 S7 定死；T-0095 派单时未实现、未接线，基线 3 词条定义 / 1 池 / 3 引用 / 0 问题（S7 已离线核 3/1/3/0）。
- 填补两份已有检查之间的缝：`check_items.py:119` 用 `path_of(k)`、`check_affix_reach.py:104` 用 `ident(ref)`（`rsplit(":",1)[-1]`）两边归一，词条定义裸名 `sharp` 被引用成 `redtale_project:sharp` 或 `redtale_projectX:sharp` 时归一后全绿。运行期 `AffixPools.resolveId:139-146` 保留 id 原文、`parseDefs:78` 按完整 id 入表、`parsePools:109` 段键原文入 entries，`AffixRoller:133` `defs.get()` 完整 key 取不到 → `:134-138` deadEntries → `:119-121` `Result.warnings()`，而 `ItemFactory:148` 传 `warnings=null`（局部 list）、`:117` 不读 warnings，全仓无 `.warnings()` 读取点 → 装备悄悄少词条、零红零 ERROR 零 WARN（R83-b + R88-b，对账网第二十六例，静默形态强于 §4.57/§4.58）。
- 只核段键能否按完整 id 命中词条定义表，不核权重/item_level/kind/slots/applies_to（归 `check_items`/`check_affix_reach`）、不核词条定义自身合法性（归 `check_items`）、不读源码/存档、不改运行期。drops/set_id 经 R99 核实出口明确 → 继续留池；spawn_rules.match（不同源）/ repair.targets（空基线）继续排除。当前未接 `check_all`，T-0095 VERIFIED 后 R100 接 → 应 `跑成 44`。
- T-0095 `[VERIFIED]`（R100）：基线 0 问题 / `-v` 1 池·3 定义·3 引用 / 六夹具 A~F 逐字 EXIT=1/0/1/0/0/1 / wc=121、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败；已接进 `tools/check_all.py`（`共 44 个脚本`，R100 接线）。

### 4.60 修理模式激活字段有效性对账 `check_repair_active.py`（T-0096，R100 派，对账网第二十七例）

- 只读扫 `items/*.json5` 的 `repair` 段：按 `mode`（`amount`/`percent`，缺省 amount）核被选中的数值字段存在且为 >0 的数；非法 mode / percent>1 / 负数运行期有 WARN，跳过不报；amount 要求整数（Java `getAsInt()` 把 0.5 截成 0）；`repair` 缺失/非 dict、`targets`/`cost`/`consume_item` 不读。`read_items(root)` / `check_repair(items)` / `main()` 接口由 S7 定死；语义从 `RepairSpec.java:73-105` / `Repairer.java:72-77` 冻结进卡面，S8 不读源码。T-0096 派单时未实现、未接线，基线 7 物品 / 1 条 repair 段 / 0 问题（S7 实测 `grep -lE '"repair"|repair\.' tools/check_*.py` = 0）。
- 填补全仓 43 个 check 的共同盲区：`check_items.py:57-88` 只读 id/base/rarity/stats/gem/set_id/abilities/sockets/weapon_attributes/rev，从不读 repair；运行期把 `mode` 改成 `percent` 却只留 `amount:120`（或写 `percent:0`）→ `Repairer.java:72-77` `wanted<=0` → `ALREADY_FULL` 零 WARN 零异常，`ContentItem:142-169` 只发泛化玩家提示，磨刀石永远修不动且全 check 绿（R100-a/b）。
- 只核「合法 mode 选中的字段是否 >0」，不核 mode 枚举 / percent 越界 / 负数（有 WARN，不造永远绿红线）、不核 targets/cost/consume_item/durability/base/rev、不读源码/存档、不改运行期。T-0096 VERIFIED（R101）：基线 `共 1 份修理有效性表 · 0 条问题` / `-v` 7 物品·1 repair 段 / 六夹具 A~F 逐字 EXIT=0/1/1/0/1/1 / wc=99、禁用 grep=0、`--dir NO_SUCH` 1 条读失败；已接进 `tools/check_all.py`（`共 45 个脚本`，R101 接线）。

### 4.61 伤害类别 type 完整形态对账 `check_category_types.py`（T-0097，R101 派，对账网第二十八例）

- 只读扫 `damage.json5` 的 `multiplier.category_attributes[].type`：合法集由 S7 从 `MultiplierRules.java:43,45` 冻结为完整串 `redtale_project:skill_magical` / `redtale_project:skill_physical`；裸名、跨 ns、写歪、通配一律报。**禁止任何归一或前缀匹配**（`path_of` / `split(":")` / `startswith` / `endswith` / `normalise`），因为洞就是两端归一规则不对称。`CATEGORY_TYPES` / `read_config` / `read_types` / `unmatched` / `main` 接口由 S7 定死；T-0097 派单时未实现、未接线，基线 1 配置 / 2 type / 0 问题（S7 离线核 1/2/0 + 裸名与跨 ns 反事实旧尺全绿）。
- 填补两份已有检查之间的缝：`check_numeric.py:121-129` 只判 `type` 是非空字符串；`check_damage_types.py:81-88,125-132` 对 `minecraft:` 前缀直接跳过、裸名查注册集又确实注册。运行期 `MultiplierRules.attributesFor:143-154` 类别 first-match 不命中**静默回落** `percentAttributes`（零 WARN）；`:157-168` 对入参补 `minecraft:`、`:171-184` 对 pattern 只 trim/lowercase 后精确相等 → 把法术类别写成裸名或 `minecraft:` 后，法术伤害吃物理属性池、日志全静（R101-a/b）。
- 只核类别表里 pattern 的完整形态，不核 `multiplier.damage_types[]`（归 `check_damage_whitelist`）、不核 `type` 非空字符串 / `attributes` 属性 id（归 `check_numeric`）、不核其它文件；显式 `category_attributes: []` 关分轴合法（0 引用 0 问题）；通配 `*` / `redtale_project:*` 也报（first-match 遮蔽）。T-0097 VERIFIED 后 R102 接 `check_all` → 跑成 46。
- T-0097 `[VERIFIED]`（R102）：基线 `共 1 份伤害类别类型表 · 0 条问题` / `-v` 1 配置·2 type / 六夹具 A~F 逐字 EXIT=0/1/1/1/1/1 / wc=83、`def unmatched`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败；S7 独立六夹具 6/6 + 函数边界 4 形态通过，S8 零偏差不打回。

### 4.62 怪物装备槽位 ↔ 基底槽位对账 `check_equipment_slots.py`（T-0098，R102 派，对账网第二十九例）

- 只读扫 `mobs/*.json5` 的 `equipment[slot]`：只核自家 ns（`redtale_project:`）且 path ∈ 14 基底的引用，`SLOT_OF[base]` 必须等于配置槽名（大写）。`SLOT_OF` 由 S7 从 `ItemBase` 冻结（剑/匕首/斧/锤/矛/法杖/弓/戒指/护符→MAINHAND、盾→OFFHAND、护甲四件→HEAD/CHEST/LEGS/FEET），S8 不读源码；未知槽名 / 未知基底 / 外部 ns / 非字符串一律跳过（归 `check_mob_equipment`）。接口 `NS` / `SLOT_OF` / `SLOTS` / `read_mobs` / `mismatches` / `main` 由 S7 定死。T-0098 派单时未实现、未接线，基线 2 怪 / 4 自家基底引用 / 0 问题（S7 离线反事实：`chest: chestplate` 改 `ring` 后两把旧尺仍全绿）。
- 填补两把已有尺子的缝：`check_mobs.check_mob` 只看 equipment 值带冒号、`check_mob_equipment.check_equipment` 只核槽名与 14 基底 id，对「剑塞头槽」「戒指挂胸槽」全绿。运行期 `MobSpawner.applyEquipment` 按槽名 `setItemSlot`、只核物品 id 能否解析，`worn++` 与生成消息照记、零 WARN；而 `ItemFactory` 的属性 modifier 按 `ItemBase.slot()` 的槽位组生效 → 装备穿上却不给属性/护甲，玩家无从追因（对账网第 29 例，首次核物品基底 ↔ 目标槽位）。
- 只核「配置槽位与基底声明槽位一致」，不核槽名合法性 / id 命中 14 基底 / 外部 ns 物品（归 `check_mob_equipment`）、不核 skills/drops/attributes/level/undead（各自有尺）、不读原版注册表、不改运行期。当前未接 `check_all`，T-0098 VERIFIED 后 R103 接 → 应 `跑成 47`。

### 4.63 原语 args 键名签名对账 `check_arg_keys.py`（T-0099，R103 派，对账网第三十例）

- 只读扫 `skills/*.json5` 与 `scripts/*.json5` 的 `conditions[]` / `effects[]`：每个 `type → args` 调用，args 的所有字符串键必须 ∈ 该原语合法键集，出现即报。**这是具名 JsonObject 键（无位置参数）**。`ARG_KEYS` 16 原语由 S7 从 `core/script/builtin/*.java` 逐字冻结（message/console_log={text}、heal={target,ratio,per_level,flat}、damage={amount,damage_type,radius}、damage_aoe={amount,radius,falloff,max_targets,damage_type}、buff/debuff={target,effect,amplifier,duration_ticks}、knockback/pull={strength,radius}、stun={target,radius,duration_ticks}、dash={power,up,direction}、projectile={entity,speed,on_hit}、grant_exp={amount,target}、always={}、health_below={ratio}、chance={chance}）；S8 不读源码、不推断。`ARG_KEYS` / `_loads` / `read_configs` / `check_calls` / `main` 接口由 S7 定死。T-0099 派单时未实现、未接线，基线 13 处带 args 调用 / 6 文件 / 6 原语 / 0 问题。
- 填补两把已有尺子的缝：`check_skill_args.py:81-99` / `check_script_args.py:81-99` 只核 `conditions` 里 `health_below.ratio` / `chance.chance` 的 [0,1] 值域，键名写歪时 `key in args` 为假直接跳过；`check_skills`/`check_scripts` 只核 type ∈ 原语表、args 是对象；`check_effect_target` 只在 target 键存在时核枚举。运行期工具全用 `args.has("K")` 具名读参：`MessageEffect.java:30` 缺 text 静默 return（欢迎消息永不出现）、`HealthBelowCondition.java:25` 缺 ratio 默认 0.5（阈值悄悄从 0.9 变 0.5）、`HealEffect.java:64` 缺 per_level 默认 0（每级加成静默消失）、`DamageAoeEffect.java:94` 缺 falloff 默认 0.5（边缘伤害静默翻倍），全零 WARN（对账网第 30 例，首次核具名参数键 ↔ 原语签名）。
- 只核 args 键名属于合法集，不核值域（归 `check_skill_args`/`check_script_args`）、不核 target 枚举值（归 `check_effect_target`）、不核 type 存在性（归 `check_skills`/`check_scripts`）、不核缺键（多数有合法缺省，不造永远绿红线）、不核数值类型、不读源码/存档、不改运行期。当前未接 `check_all`，T-0099 VERIFIED 后 R104 接 → 应 `跑成 48`。
- T-0099 `[VERIFIED]`（R104）：基线 `共 1 份原语参数键对账表 · 0 条问题` EXIT=0 / `-v` 6 配置·13 调用·16 原语 / 六夹具 A~F 逐字 EXIT=1/0/1/1/0/1 / wc=170、`def check_calls`=1、禁用 grep=0、py_compile OK、双 NO_SUCH 2 条读失败；S7 独立六夹具 6/6（首轮探针自错自修，不打回）、S8 两处口径请裁均采纳（R104-a/b）。已接进 `tools/check_all.py`（`共 48 个脚本`，R104 接线）。

### 4.64 R104 本轮不派卡的留证口径（WIP 0 但无四满足候选）

- 在制品 0 < 3 时仍可能**不派**：本轮 Explore 全量扫 49 个 check / 36 份默认配置 / 全部 Java，四候选逐条排除——professions `grants` 键是原版物品/方块 id 与 tag，离线无真值（与 `spawn_rules.match` 同因）；`exclusive_with` 基线 0 引用；`exclusive_group` 有显式运行期状态、属设计行为；`set_id` 旧留池出口明确。按 §13.107 R104-c/d 不造永远绿的尺子，对账网仍第 30 例。
- 内容面盘点存档：`ItemBase.java:16-37` 14 基底 / `AttributeSpecs.java:46` 80 条 / `MobSpec.java:19-20` 8 原型，默认配置 7 物品 / 2 怪 / 4 技能 / 2 脚本；6 个原型无默认怪属内容缺口（非代码缺口），补齐需 S7 先定死字段，不在本轮派卡。详见 `docs/ROUND-R104-ARGKEYS.md`。

### 4.65 消耗品脚本 args 键名对账 `check_use_args.py`（T-0100，R105 派，对账网第三十一例）

- 只读扫 `items/*.json5` 的 `use.script[]`：先取非空字符串 `effect`、否则 `type`，`type ∈ ARG_KEYS` 且 `args` 是 dict 时，args 的每个字符串键必须属于该原语合法键集。**带冒号的名字与未知原语跳过**（归 `check_use_script`），不归一、不猜命名空间。`ARG_KEYS` 16 原语逐字继承 T-0099 冻结表（S8 不读源码、不推断）；`ARG_KEYS` / `_loads` / `read_items` / `check_calls` / `main` 接口由 S7 定死。T-0100 派单时未实现、未接线，基线 7 物品 / 2 条带 args 调用 / 0 问题（S7 离线核逐字）。
- 填补第二处已有检查之间的缝：`check_arg_keys.py:78-93,144-155` 只覆盖 skills/scripts 两条 ScriptCall 路径；`check_use_script.py:60-85` 只核 `use.script[].effect` 是否注册（`:81-82` 带冒号直接跳过）。运行期 `ConsumableSpec.java:123-155` 把 args 原样入 `ScriptCall`，`ScriptEngine.runCalls:210-215` 直接交 `EffectType.run`，`MessageEffect.java:30` 缺 `text` 静默 return、`ConsoleEffect.java:26` 缺 `text` 用「(空)」，零 WARN：浓汤提示键写歪后玩家看不到消息、日志退化为「(空)」，48 把尺子仍全绿（R105-a，第三处调用点）。
- 只核 args 键名，不核 `use.effects` / `restore_food` / `saturation` / `cooldown_ticks` / `consume`（归 `ConsumableSpec` 与 `check_items`）、不核原语 id（归 `check_use_script`）、不核值域与缺键（多数有合法缺省，不造永远绿红线）、不核数值类型、不读源码/存档、不改运行期。当前未接 `check_all`，T-0100 VERIFIED 后 R106 接 → 应 `跑成 49`。
- 6 只缺失原型的完整字段由 S7 在 PLAN §13.108 冻结（ranged/summoner/charger/flyer/elite/ambient），属内容面，与 T-0100 独占文件不重叠；详见 `docs/ROUND-R105-USEARGS.md`。
- T-0100 `[VERIFIED]`（R106）：基线 `共 1 份消耗品脚本参数键对账表 · 0 条问题` EXIT=0 / `-v` 7 物品·2 调用·16 原语 / 六夹具 A~F 逐字 EXIT=1/0/1/1/0/1 / wc=163、`def check_calls`=1、禁用 grep=0、py_compile OK、`--items NO_SUCH` 1 条读失败；S7 独立六夹具 6/6，探针已清，S8 零偏差不打回。已接进 `tools/check_all.py`（`共 49 个脚本`，R106 接线）。

### 4.66 怪物 level 整数口径对账 `check_mob_levels.py`（T-0101，R106 派，对账网第三十二例）

- 只读扫 `mobs/*.json5` 显式写出的 `level`：合法当且仅当 `isinstance(int) and not isinstance(bool)` 且 `1 ≤ v ≤ 1000`；缺键合法（运行期缺省 1）；非法产 `<文件名>: level 值 <repr(v)> 非 1..1000 整数`。`LEVEL_MIN=1` / `LEVEL_MAX=1000` 由 S7 从 `MobSpec.java:58,122-127` 逐字冻结，S8 不读源码、不推断。`LEVEL_MIN` / `LEVEL_MAX` / `_loads` / `read_mobs` / `check_levels` / `main` 接口由 S7 定死。T-0101 派单时未实现、未接线，基线 2 怪 / 2 处 level 引用（12、8）/ 0 问题（S7 离线核逐字）。
- 填补全仓 49 把尺的共同盲区：`check_mobs.py:65-99` 的 `check_mob()` 只读 id/base/scale/attributes/equipment/skills/drops，全仓 grep `level` 零命中；反事实 `level=0/1001/12.7/"12"/-5` 传 `check_mob()` 全部返回 `[]`。运行期 `MobSpec.java:122-127` 仅对非数字 WARN，越界/负数/小数静默 `max(1,min(1000,floor(v)))`；该值进 `MobSpawner.applyAttributes` 的 `base + per_item_level × level` → 怪物血量/攻击静默算错（对账网第 32 例，首次核静默夹取整前的配置形态）。
- 只核显式 `level` 的整数性与区间，不核缺键 / `scale` / `undead` / `attributes` / `equipment` / `skills` / `drops`（归 `check_mobs` 等）、不核 `level × per_item_level` 乘积（内容取舍）、不读源码/存档、不改运行期。当前未接 `check_all`，T-0101 VERIFIED 后 R107 接 → 应 `跑成 50`。

### 4.67 R106 的验收与派单留证

- T-0100 VERIFIED 证据：S7 独立六夹具写在独立目录（与 S8 卡内 `build/useargsfix/` 不冲突）逐字 6/6，基线/静态/边界全过；S8 零偏差不打回。接线后 `check_all` 49/49 EXIT=0。
- T-0101 派单证据：`check_mob()` 对五种非法 level 全绿（内存直接调用），运行期静默路径有 Java 行号，冻结表来自源码而非旧尺，默认基线 2/2/0 非空；六夹具能覆盖上下越界、小数、字符串、bool 与合法边界。详见 `docs/ROUND-R106-MOBLEVEL.md`。
- T-0101 `[VERIFIED]`（R107）：基线 0 问题 / `-v` 2·2 / 六夹具 A~F 逐字 EXIT=0/1/1/1/1/0 / wc=163、`def check_levels`=1、禁用 grep=0、py_compile OK、NO_SUCH 1 条读失败；S7 独立六夹具 6/6，探针已清，S8 零偏差不打回。已接进 `tools/check_all.py`（`共 50 个脚本`，R107 接线）。

### 4.68 怪物 scale 下界口径对账 `check_mob_scales.py`（T-0102，R107 派，对账网第三十三例）

- 只读扫 `mobs/*.json5` 显式写出的 `scale`：合法当且仅当有限数字（bool 不算）且 `0.25 ≤ v ≤ 4.0`；缺键合法（运行期缺省 1.0）；非法产 `<文件名>: scale 值 <repr(v)> 不在 [0.25,4.0]`。`SCALE_MIN=0.25` / `SCALE_MAX=4.0` 由 S7 从 `MobSpec.java:57` 逐字冻结，S8 不读源码。`SCALE_MIN` / `SCALE_MAX` / `_loads` / `read_mobs` / `check_scales` / `main` 接口由 S7 定死。派单时未实现、未接线，基线 2 怪 / 2 处 scale 引用（1.15、1.0）/ 0 问题。
- 填补旧尺 `check_mobs.py:72-73` 的 `(0,0.25)` 下界缝：旧尺只判 `0 < scale <= 4`，反事实 `0.1 / 0.24 / 0.25` 全绿；运行期 `MobSpec.java:113-121` 把合法区间外的值静默夹进 `[0.25,4.0]` 且零 WARN，`MobSpawner.java:73,124-135` 将结果写进 `minecraft:generic.scale` 基值 → 配置写 `0.1` 的怪实际只有 ×0.25 体积，日志全静（R107-a/b）。
- 只核显式 `scale` 的数值形态与区间，不核缺键 / `level`（归 `check_mob_levels.py`）/ id·base·undead·attributes·equipment·skills·drops（归 `check_mobs` 等）/ 与属性的乘积（内容取舍）；不读源码/存档、不改运行期。当前未接 `check_all`，T-0102 VERIFIED 后 R108 接 → 应 `跑成 51`。
- `skill_trees[].points_per_level` 五形态旧尺全绿但多出口、无具名常量、基线薄，按 R107-c/d 留池（C53）；`mobs[].skills[].cooldown_ticks`（clamp 先例）与 `skill_trees.nodes[].effects[].value`（无可冻结区间）继续留池。
- T-0102 `[VERIFIED]`（R108）：基线 0 问题 / `-v` 2·2 / 六夹具 A~F 逐字 EXIT=0/1/1/0/1/0 / wc=166、`def check_scales`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；S7 独立六夹具 6/6，探针已清，S8 零偏差不打回。已接进 `tools/check_all.py`（`共 51 个脚本`，R108 接线）。

### 4.69 掉落表 rolls 上界口径对账 `check_drop_rolls.py`（T-0103，R108 派，对账网第三十四例）

- 只读扫 `drops/*.json5` 的 `drops[].rolls`：缺键 / 非 int / bool 跳过（旧尺已报或运行期有 WARN），显式 int 必须满足 `ROLLS_MIN=1 ≤ v ≤ ROLLS_MAX=16`，超上界产 `<文件名>: drops[<i>].rolls 值 <repr(v)> 不在 [1,16]`。常量由 S7 从 `DropSpec.java:22,91` 冻结，S8 不读源码。`ROLLS_MIN` / `ROLLS_MAX` / `_loads` / `read_drops` / `check_rolls` / `main` 接口由 S7 定死。派单时未实现、未接线，基线 1 张掉落表 / 3 处 rolls 引用（2/1/1）/ 0 问题。
- 填补旧尺 `check_mobs.check_drop:126-128` 的上界缝：旧尺只判 `rolls>=1` 整数，反事实 `17`/`100` 全绿；运行期 `DropSpec.java:91` `Math.max(1, Math.min(MAX_ROLLS, integer(...)))` 静默夹到 16、零 WARN（`:60`/`:89`/`:107` 的 WARN 路径反证夹取出口有意不告警）→ 内容写 100 次掷骰实际只掷 16 次（R106-b 落地）。
- 只核显式 `rolls` 的整数上界，不核缺键 / 非整数 / `<1`（归 `check_mobs.check_drop`）、不核 `xp`/`min`/`max`/`chance`/`item`/`id`/drops 引用（同族留池或归 `check_mobs`）、不核期望掉落量（内容取舍）；不读源码/存档、不改运行期。当前未接 `check_all`，T-0103 VERIFIED 后 R109 接 → 应 `跑成 52`。
- 同族 `xp` 上界 `MAX_XP=1_000_000`、件数 `MAX_COUNT=64`、`min` 负值夹零同样是静默改写，按 R107-a「同父异尺不合并」与 R107-d「分支多的字段不派」留池，待本卡落地后按四满足判据逐条复评。
- T-0103 `[VERIFIED]`（R109）：基线 `共 1 份掉落掷骰次数口径对账表 · 0 条问题` EXIT=0 / `-v` 1 表·3 引用 / 六夹具 A~F 逐字 EXIT=0/1/1/0/1/0 / wc=165、`def check_rolls`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；S7 独立六夹具 6/6（首轮探针 E 期望自错改正，不打回），探针已清，S8 零偏差不打回。已接进 `tools/check_all.py`（`共 52 个脚本`，R109 接线）。

### 4.70 怪物技能 chance 值域口径对账 `check_mob_skill_chance.py`（T-0104，R109 派，对账网第三十五例）

- 只读扫 `mobs/*.json5` 的 `skills[].chance`：缺键 / 非数字 / bool 跳过（`MobSpec.java:220-222` 缺省 1.0、非数字有 WARN），显式数字必须满足 `CHANCE_MIN=0.0 ≤ v ≤ CHANCE_MAX=1.0`，越界或 `nan`/`inf` 产 `<文件名>: skills[<i>].chance 值 <repr(v)> 不在 [0,1]`。常量由 S7 从 `MobSpec.java:220,224` 逐字冻结，S8 不读源码。`CHANCE_MIN` / `CHANCE_MAX` / `_loads` / `read_mobs` / `check_chances` / `main` 接口由 S7 定死。派单时未实现、未接线，基线 2 怪 / 3 处 chance 引用（0.35 / 0.5 / 0.25）/ 0 问题（S7 离线核逐字）。
- 填补 52 把尺的共同盲区：`check_mobs.py:88-95` 的 `check_mob` 只查 `skills[].skill` 引用命中，不进 `chance`；S7 内存反事实把 `chance` 换成 `2.5 / -0.5 / inf / true / "2.5" / 0`，`check_mob()` 报错集合逐字相同（技能 id 命中时全 `[]`）。运行期 `MobSpec.java:224` `Math.max(0.0D, Math.min(1.0D, value))` 静默夹取零 WARN；`:221` 非数字 WARN 是反证出口形态差异 → 配置写 2.5 实际 100% 释放，运营看不见（R106-b「夹之前的配置值」第三次落地）。
- 只核显式 `chance` 的数字形态与区间，不核缺键 / 非数字 / bool（有合法缺省或 WARN）、不核 `skills[].skill`（归 `check_mob_skills.py`）、不核 `cooldown_ticks`（同源留池 C56）、不核 level/scale/drops/spawn_rules、不核释放概率的内容平衡；不读源码/存档、不改运行期。当前未接 `check_all`，T-0104 VERIFIED 后 R110 接 → 应 `跑成 53`。
- T-0104 `[VERIFIED]`（R110）：基线 `共 1 份怪物技能概率口径对账表 · 0 条问题` EXIT=0 / `-v` 2 怪·3 引用 / 六夹具 A~F 逐字 EXIT=0/1/1/0/1/0 / wc=139、`def check_chances`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；S7 独立六夹具 6/6（首轮探针 B/C 期望漏写 `[问题] ` 前缀自错改正，不打回），探针已清，S8 零偏差不打回。已接进 `tools/check_all.py`（`共 53 个脚本`，R110 接线）。

### 4.71 怪物技能 cooldown_ticks 值域口径对账 `check_mob_skill_cooldowns.py`（T-0105，R110 派，对账网第三十六例）

- 只读扫 `mobs/*.json5` 的 `skills[].cooldown_ticks`：缺键 / 非数字 / bool 跳过（缺省 100、非数字有 WARN），显式数字必须是整数形态且 `COOLDOWN_MIN=1 ≤ v ≤ COOLDOWN_MAX=1_000_000`，否则产 `<文件名>: skills[<i>].cooldown_ticks 值 <repr(v)> 不在 [1,1000000] 整数`。常量由 S7 从 `MobSpec.java:58,208-215` 逐字冻结，S8 不读源码。`COOLDOWN_MIN` / `COOLDOWN_MAX` / `_loads` / `read_mobs` / `check_cooldowns` / `main` 接口由 S7 定死。派单时未实现、未接线，基线 2 怪 / 3 处引用（200 / 80 / 120）/ 0 问题（S7 离线核逐字）。
- 填补 53 把尺的共同盲区：`check_mobs.py:88-95` 的 `check_mob()` 只查 `skills[].skill` 引用，`check_mob_skill_chance.py:88-103` 只查 `chance`；技能定义顶层 `check_skills.py:94-97` 核的是另一对象（常量 1e9，不可混用）。S7 内存反事实把 `cooldown_ticks` 换成 `-5 / 0 / 1000001 / 2000000 / 0.5 / "abc" / true / 缺键`，`check_mob()` + `check_chances()` 报错集合逐字相同。运行期 `MobSpec.java:212` 仅非数字 WARN，`:214-215` 对 `<=0` / 非有限 / 超上界 / 小数静默归零或截断零 WARN，`SkillEngine.java:158,196` 再把 `ticks<=0` 改走技能自身冷却（R106-b「夹之前的配置值」第四次落地）。
- 只核显式 `cooldown_ticks` 的整数形态与区间，不核缺键 / 非数字 / bool（有合法缺省或 WARN）、不核小数截断结果、不核 skill id / chance（归各自尺）、不核技能定义顶层同名字段（归 `check_skills.py`）、不核 level/scale/drops/spawn_rules、不核冷却平衡（内容取舍）；不读源码/存档、不改运行期。当前未接 `check_all`，T-0105 VERIFIED 后 R111 接 → 应 `跑成 54`。
- T-0105 `[VERIFIED]`（R111）：从仓库根基线 0 问题 / `-v` 2 怪·3 引用 / S7 独立六夹具 6/6 逐字 EXIT=0/1/1/0/1/0 / wc=144、`def check_cooldowns`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；函数边界 1.5/0.5/0/inf/nan 报、True/字符串/缺键跳过、重复值不合并、下标正确。已接进 `tools/check_all.py`（`共 54 个脚本`，R111 接线）。

### 4.72 R110 的验收与派单留证

- T-0104 VERIFIED 证据：S7 独立六夹具写在独立目录（与 S8 卡内 `build/mobskillchancefix/` 不冲突）逐字 6/6，基线/静态/边界全过；S8 零偏差不打回。
- T-0105 派单证据：`MobSpec.java:58,208-215` 具名常量与静默出口逐字取证；旧尺八形态反事实报错集合逐字相同；默认基线 2 怪 / 3 处 / 0 问题非空；六夹具覆盖上下越界、小数、合法边界、字符串、bool 与缺键。对账网第 36 例。详见 `docs/ROUND-R110-MOBCOOLDOWN.md`。
- 留池复评：C57 `xp` 上界 / `min` 负值 / `max` 上界同族静默改写本轮按 R107-a/d 仍不派——`xp` 基线仅 1 处、`min` 负值受旧尺 `lo>hi` 部分间接覆盖、`min/max` 同时抬高时旧尺全绿但分支多（非负整数 + `[0,64]` + 相互大小），待逐出口取证后再定；`points_per_level` 等四老留池项不变。

### 4.73 掉落表 xp/min/max 边界口径对账 `check_drop_values.py`（T-0106，R111 派，对账网第三十七例）

- 只读扫 `drops/*.json5` 的顶层 `xp` 与 `drops[].min` / `drops[].max`：缺键 / 非数字 / bool / 非整数形态跳过（运行期 `DropSpec.java:104-110` 有 WARN，`xp` 负值 `:60` 有 WARN），显式整数必须在 `XP_MIN=0 ≤ xp ≤ XP_MAX=1_000_000` 与 `COUNT_MIN=0 ≤ min,max ≤ COUNT_MAX=64` 内，越界产 `<文件名>: xp 值 <repr(v)> 不在 [0,1000000]` / `<文件名>: drops[<i>].min|max 值 <repr(v)> 不在 [0,64]`。常量由 S7 从 `DropSpec.java:22,57-62,86-89` 冻结，S8 不读源码。四个常量 / `_loads` / `read_drops` / `check_values` / `main` 接口由 S7 定死。派单时未实现、未接线，基线 1 张掉落表 / 1 处 xp / 3 处 min / 3 处 max / 0 问题（S7 离线核逐字）。
- 填补 54 把尺的共同盲区：`check_drop_rolls.py:117-133` 只核 `rolls`，`check_mobs.check_drop:126-128` 只核引用形态。S7 反事实 `xp:1000001` / `min:-5` / `max:65` 写进 drops 配置，`check_drop_rolls.py` 与 `check_mobs.py` 报错集合逐字相同（全绿），`check_all --only drop` 亦绿。运行期 `DropSpec.java:61` / `:86` / `:87-88` 三处 `Math.min/Math.max` 静默夹取零 WARN；`:60` / `:89` / `:107` 的 WARN 反证夹取出口有意不告警（R106-b「夹之前的配置值」第五次落地）。
- 只核三个字段的绝对边界与整数形态，不核 xp 负值 / 非整数 / bool / 缺键（有 WARN 或合法缺省）、不核 `max<min` 相对关系（`:89` 有 WARN）、不核 rolls/chance/item/id/drops 引用（归各自尺）、不核掉落量平衡（内容取舍）；不读源码/存档、不改运行期。当前未接 `check_all`，T-0106 VERIFIED 后 R112 接 → 应 `跑成 55`。
- 同族 `drops[].chance` 越界静默夹 `[0,1]`（`DropSpec.java:94-101`）留池 C58，与 T-0104 怪物技能 chance 同形态不同对象；`points_per_level` 等四老留池项不变。

### 4.74 R111 的验收与派单留证

- T-0105 VERIFIED 证据：从仓库根跑基线（在 `tools/` 下跑会因相对默认路径误判读失败，卡面验收按仓库根），S7 独立六夹具写在独立目录（与 S8 卡内 fixture 目录不冲突）逐字 6/6，函数边界用直接 import 独立断言；S8 零偏差不打回。
- T-0106 派单证据：`DropSpec.java:22,57-62,86-89` 具名常量与三处静默夹取逐字取证；旧尺反事实全绿；默认基线 1 表 / xp 1 / min 3 / max 3 非空；六夹具覆盖上下越界、浮点整数形态、合法边界、字符串、bool 与缺键。同族三字段同出口一次收口（与 R107-a 的 mobs level/scale 不同：那条是不同常量不同出口）。对账网第 37 例。详见 `docs/ROUND-R111-DROPVALUES.md`。

### 4.75 掉落表 xp/min/max 边界对账落地 `check_drop_values.py`（T-0106，R112 验收，对账网第三十七例结项）

- 契约维持 §4.73：四个冻结常量（XP_MIN/XP_MAX/COUNT_MIN/COUNT_MAX）、`_loads` / `read_drops` / `check_values` / `main` 接口与「跳过有 WARN 形态」语义未变，S8 逐字实现。
- T-0106 `[VERIFIED]`（R112）：基线 0 问题 / `-v` 1 表·1 xp·3 min·3 max / S7 独立六夹具 6/6 逐字 EXIT=0/1/1/1/1/0 / wc=156、`def check_values`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界 6/6；S8 零偏差不打回。已接进 `tools/check_all.py`（`共 55 个脚本`，R112 接线）。

### 4.76 技能树 points_per_level 整数形态对账 `check_tree_ppl.py`（T-0107，R112 派，对账网第三十八例）

- 只读扫 `skill_trees/*.json5` 顶层 `points_per_level`：缺键跳过（合法缺省 1）、非负整数形态跳过、负整数形态跳过（运行期 `SkillTreeSpec.java:71-72` 有 WARN）；其余显式形态（小数、字符串、bool、None、`nan`/`inf`、容器）产 `<文件名>: points_per_level 值 <repr(v)> 非整数形态（静默回落 1）`，按文案升序、保稳定、不去重。`PPL_DEFAULT = 1` 与接口 `_loads` / `read_trees` / `check_ppl` / `main` 由 S7 定死，S8 不读源码、不推断。
- 填补全仓 55 把尺的共同盲区：`grep -rn points_per_level tools/*.py` 零命中，`check_trees.check_tree:45-125` 不读该字段；S7 内存反事实九形态（缺键 / `1.5` / `-0.5` / `2.0` / `0` / `1` / `"2"` / `true` / `nan`）报错集合逐字相同。运行期 `SkillTreeSpec.java:70,160-162` 对非整数静默回落 1，`:71-72` 只对负数整数告警；`TreePoints.java:28-29` 用 `ppl × level` 算点数上限 → 配 `1.5` 实按 1 发点、日志全静。
- 只核顶层 `points_per_level` 的显式整数形态，不核缺键 / 负数整数（有 WARN 或合法缺省）、不核 `max_points` / `cost` / `nodes` / `classes` / `requires` / `effects`（归 `check_trees.py`）、不核发点平衡（内容取舍）；不读源码/存档、不改运行期。派单时未实现、未接线，基线 1 棵树 / 1 处引用（1）/ 0 问题（S7 离线核逐字）；T-0107 VERIFIED 后 R113 接 → 应 `跑成 56`。
- C58 `drops[].chance` 不派的反证：`check_mobs.py:123-125` 已在役尺核 `[0,1]`，八形态反事实全红；`DropSpec.java:101` 的静默夹虽在，但不满足 R111-d 第③判据。详见 `docs/ROUND-R112-TREEPOINT.md`。
- T-0107 `[VERIFIED]`（R113）：基线 0 问题 / `-v` 1 树·1 引用 / S7 独立六夹具 6/6 逐字 EXIT=0/1/0/1/1/0 / wc=164、`def check_ppl`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界逐字；S8 零偏差不打回。已接进 `tools/check_all.py`（`共 56 个脚本`，R113 接线）。

### 4.77 专业曲线起点 base 静默改写/夹顶对账 `check_profession_base.py`（T-0108，R113 派，对账网第三十九例）

- 只读扫 `professions/*.json5` 的 `curve.base`：缺键跳过（合法缺省 100.0）；bool / 非数字 / 非有限数 / 负值跳过（`ProfessionSpec.java:112-114` 有 WARN）；显式 `0` 产 `<文件名>: curve.base 值 0 静默回落 100.0（解析零 WARN）`，显式 `> MAX_STEP_EXP` 产 `<文件名>: curve.base 值 <repr(v)> 超过 MAX_STEP_EXP=1000000000 静默夹顶（解析零 WARN）`，按文案升序、保稳定、不去重。`BASE_DEFAULT = 100.0`（`:93,102`）与 `MAX_STEP_EXP = 1_000_000_000`（`ExpCurve.java:8,43-45`）由 S7 冻结；接口 `_loads` / `read_professions` / `check_base` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 56 把尺的共同盲区：`check_professions.py:56-72` 的 curve 段只核 `mode`/`growth`/`exponent`，`check_progress.py:137-167` 只扫 `levels/`/`jobs/`，`check_numeric.py:6` 只扫四份数值文件，tools 零读 `curve.base`。S7 干净探针目录逐形态反事实（`0` / `1.5` / `-5` / `"x"` / `1e300`）全部 `共 1 个文件 · 0 条问题` EXIT=0。根因是边界符号差异：`:114` 用 `v < min` 让 0 零 WARN，`ExpCurve.java:19` 随即静默改回 100；`ProgressSpec.java:130` 的 `v <= min` 对 0 会告警。
- 只核 `curve.base` 的零值与超硬顶显式形态，不核缺键 / 负值 / 非数字 / bool / 非有限数（有 WARN 或合法缺省）、不核 `mode`/`growth`/`exponent` 等（归 `check_professions.py`）、不核 `levels/`/`jobs/` 曲线（归 `check_progress.py`）、不核经验平衡（内容取舍）；不读源码/存档、不改运行期。派单时未实现、未接线，基线 2 专业 / 2 处引用 / 0 问题（S7 离线核逐字）；T-0108 VERIFIED 后 R114 接 → 应 `跑成 57`。

### 4.78 R113 的验收与派单留证

- T-0107 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具写在独立目录（与 S8 卡内 fixture 目录不冲突）逐字 6/6，函数边界直接 import 独立断言；S8 零偏差不打回。
- T-0108 派单证据：`ProfessionSpec.java:102,109-116` 与 `ExpCurve.java:8,19,43-45` 逐字取证；旧尺五形态反事实在每形态独立干净目录全绿（首轮共用目录被 id 重复误报盖过，R113-c）；默认基线 2/2/0 非空；六夹具覆盖缺省/零/硬顶/负值/字符串/缺键。对账网第 39 例。详见 `docs/ROUND-R113-PROFBASE.md`。
- T-0108 `[VERIFIED]`（R114）：基线 0 问题 / `-v` 2 专业·2 引用 / S7 独立六夹具 6/6 逐字 EXIT=0/1/1/0/1/0（S7 首轮夹具漏外层花括号，自改后全过，不算 S8 偏差）/ wc=127、`def check_base`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界逐字；已接进 `tools/check_all.py`（`共 57 个脚本`，R114 接线）。

### 4.79 物品耐久 `(int)` 静默截断/夹顶对账 `check_item_durability.py`（T-0109，R114 派，对账网第四十例）

- 只读扫 `items/*.json5` 的 `durability`：缺键跳过（合法缺省 = 基底默认耐久）；bool / 非数字 / 非有限数 / 负值跳过（`ItemContent.java:102-105,257-266` 有 WARN）；显式 `> MAX_DURABILITY` 产 `<文件名>: durability 值 <repr(v)> 超过 Integer.MAX_VALUE=2147483647 静默夹顶（解析零 WARN）`，显式小数产 `<文件名>: durability 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`，按文案升序、保稳定、不去重。`MAX_DURABILITY = 2147483647` 由 S7 从 Java `(int)` 收敛语义冻结；接口 `_loads` / `read_items` / `check_durability` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 57 把尺的共同盲区：`check_items.py:57-88` 不读该字段，tools 目录 `grep durability` = 0；S7 内存反事实九形态（缺键 / `1200.9` / `200.5` / `2147483648` / `0.0` / `1200` / `-5` / `"1200.9"` / `true`）报错集合逐字相同。根因是 `num()` 对任意数字零告警放行、`:101` 的 `(int)` 在小数处截断、在超 int 处静默夹顶，只有 `:102-105` 的负数分支会告警。
- 只核显式耐久的小数与超硬顶形态，不核缺键 / 负值 / 非数字 / bool / 非有限数（有 WARN 或合法缺省）、不核 `base`/`rarity`/`stats`/`gem`/`set_id`/`abilities`/`sockets`/`weapon_attributes`/`rev`（归 `check_items.py`）、不核耐久平衡（内容取舍）；不读源码/存档、不改运行期。派单时未实现、未接线，基线 7 物品 / 5 处引用 / 0 问题（S7 离线核逐字）；T-0109 VERIFIED 后 R115 接 → 应 `跑成 58`。
- 同族留池 C62 `skill_trees[].icon` 四判据齐但落显示面，R114 不派（`SkillTreeSpec.java:73-74,145-147` 零 WARN、`check_trees.py:45-125` 不读、基线 1 处）；不把数值洞与显示洞合进一卡（R113-d）。详见 `docs/ROUND-R114-DURABILITY.md`。

### 4.80 R114 的验收与派单留证

- T-0108 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具写独立目录逐字 6/6，函数边界直接 import 独立断言；S8 零偏差不打回。
- T-0109 派单证据：`ItemContent.java:101-105,257-266` 逐字取证；旧尺九形态反事实在役尺报错集合逐字相同；默认基线 7/5/0 非空；六夹具覆盖缺省/小数/超顶/负值/字符串/整数。对账网第 40 例。详见 `docs/ROUND-R114-DURABILITY.md`。
- T-0109 `[VERIFIED]`（R115）：基线 0 问题 / `-v` 7 物品·5 引用 / S7 独立六夹具 6/6 逐字 EXIT=0/1/1/0/1/0 / wc=128、`def check_durability`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界 13 形态 + 重复不合并；已接进 `tools/check_all.py`（`共 58 个脚本`，R115 接线）。

### 4.81 消耗品 use 整数字段 `(int)` 静默截断对账 `check_use_ints.py`（T-0110，R115 派，对账网第四十一例）

- 只读扫 `items/*.json5` 的 `use` 段四处具名字段：`use.restore_food`、`use.cooldown_ticks`、`use.effects[i].duration`、`use.effects[i].amplifier`：缺键跳过（合法缺省 duration=200 / 其余=0）；bool / 非数字 / 非有限数 / `>2147483647` 跳过；按字段合法域（`duration >= 1`、`amplifier >= 0`、`restore_food ∈ [0,20]`、`cooldown_ticks >= 0`）截断后落域外者跳过（运行期有 WARN）；其余显式小数产 `<文件名>: <path> 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`，按文案升序、保稳定、不去重。`MAX_RESTORE_FOOD = 20` 由 S7 从 `ConsumableSpec.java:25-26,75-118` 冻结；接口 `_loads` / `read_items` / `check_ints` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 58 把尺的共同盲区：`ConsumableSpec.java:184-190` 的 `integer()` 对所有 `isNumber(e)` 直接 `e.getAsInt()`（仅非数字才 WARN），四个调用点 `:76/:81/:96/:115`；`check_items.py` 不读 `use` 段，`check_use_args.py` / `check_use_script.py` 只走 `use.script[]`，`check_item_durability.py` 只读顶层 `durability`。S7 在干净目录复制默认配置并把六处整数全改小数，四条在役尺退出码与末行逐字不变（全绿）。
- 只核四处显式小数的截断，不核缺键 / 截断后越域 / 非数字 / bool / 非有限数 / 超 int 值（有 WARN 或收敛语义不同）、不核 `use.script`/`use.consume`/`saturation`/`effect` id（归各自尺）、不核消耗品平衡（内容取舍）；不读源码/存档、不改运行期。派单时未实现、未接线，基线 7 物品 / 1 带 use / 6 处引用 / 0 问题（S7 离线核逐字）；T-0110 VERIFIED 后 R116 接 → 应 `跑成 59`。详见 `docs/ROUND-R115-USEINTS.md`。

### 4.82 R115 的验收与派单留证

- T-0109 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具写在独立目录（与 S8 卡内夹具目录不冲突）逐字 6/6，函数边界直接 import 独立断言；S8 零偏差不打回。
- T-0110 派单证据：`ConsumableSpec.java:25-26,75-118,184-190` 逐字取证；旧尺四把在干净目录反事实报错集合逐字不变；默认基线 7/1/6/0 非空；六夹具覆盖缺省/四处路径/域外 WARN 形态/多文件。对账网第 41 例。
- T-0110 `[VERIFIED]`（R116）：基线 0 问题 / `-v` 7 物品·6 引用 / S7 独立六夹具 6/6 逐字 EXIT=0/1/1/0/1/0 / wc=171、`def check_ints`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界 22 形态 + 重复不合并；S8 零偏差不打回。已接进 `tools/check_all.py`（`共 59 个脚本`，R116 接线）。

### 4.83 词条权重 `(int)` 静默截断对账 `check_affix_weights.py`（T-0111，R116 派，对账网第四十二例）

- 只读扫 `affixes/*.json5` 顶层 `weight` 与 `affix_pools/*.json5` 的 `prefix`/`suffix`/`core` 三段权重：缺键跳过（合法缺省顶层 100）；bool / 非数字 / 非有限数 / `v > MAX_WEIGHT` / `v <= 0` 跳过（截断语义不同或在役尺 `check_items.py` 已报）；其余显式小数（`v != int(v)` 或 `int(v) <= 0`）产 `<文件名>: <path> 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`，`<path>` 逐字为 `weight` 或 `<kind>.<键>`，按文案升序、保稳定、不去重。`KINDS = ("prefix","suffix","core")`、`MAX_WEIGHT = 2147483647` 由 S7 从 `AffixPools.java:44,72,106-110,162-168` 冻结；接口 `_loads` / `read_rows` / `check_weights` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 59 把尺的共同盲区：`AffixPools.java:72,162-168` 顶层 `integer()` 与 `:106-110` 池段直接 `getAsInt()` 都零 WARN；`AffixRoller.java:140` 的 `entry.weight() <= 0` 把 `0.4` 截断后的 0 静默丢词条。`check_items.py:94-95/:118-120` 读 weight 却只核 `_num>0`；`check_affix_reach.py` 只读 item_level；`check_affix_pool_refs.py` 只读键名。S7 干净目录反事实把 `100→100.7`、`sharp:100→2.5` 后三把尺 EXIT/末行逐字不变（全绿）。
- 只核两处权重显式小数的截断，不核缺键 / `v <= 0` / 非数字 / bool / 非有限数 / 超 int（已有 WARN 或在役尺已报）、不核词条 id/kind/level/stats/applies_to/slots（归 `check_items.py`、`check_affix_reach.py`、`check_affix_pool_refs.py`）、不核附魔 weight（原版透传无离线真值）、不核权重平衡（内容取舍）；不读源码/存档、不改运行期。派单时未实现、未接线，基线 3 定义 / 1 池 / 6 处引用 / 0 问题（S7 离线核逐字）；T-0111 VERIFIED 后 R117 接 → 应 `跑成 60`。

### 4.84 R116 的验收与派单留证

- T-0110 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具写在独立目录逐字 6/6，函数边界直接 import 独立断言；S8 零偏差不打回。
- T-0111 派单证据：源码两处 `getAsInt()` 与 `weight<=0` 下游逐字取证；三把旧尺对 `100.7` / `2.5` 干净目录反事实逐字全绿；默认基线 3/1/6/0 非空；六夹具覆盖顶层/池段/截断归零/域外 WARN 形态/多文件。对账网第 42 例。详见 `docs/ROUND-R116-AFFIXWEIGHT.md`。

### 4.85 词条 `item_level` 整数形态对账 `check_affix_levels.py`（T-0112，R117 派，对账网第四十三例）

- 只读扫 `affixes/*.json5` 的 `item_level.min` / `item_level.max`：缺段 / 非 dict / 缺键跳过（合法缺省 min=1 / max=60，或 `object()` 已有 WARN）；bool / 非数字 / 非有限数 / `v > MAX_LEVEL` / `v == int(v)` 跳过（有 WARN、收敛语义不同或无损）；整段 `min > max` 两段都跳过（`check_items.py` 已报）；其余显式小数产 `<文件名>: item_level.<min|max> 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`，按文案升序、保稳定、不去重。`MIN_DEFAULT=1` / `MAX_DEFAULT=60` / `MAX_LEVEL=2147483647` 由 S7 从 `AffixPools.java:69-71,162-168` 冻结；接口 `_loads` / `read_rows` / `check_levels` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 60 把尺的共同盲区：`AffixPools.java:69-71` 的 `integer(level,"min"/"max",…)` 经 `:162-168` 的 `getAsInt()` 零 WARN 截断；`check_items.py:96-99` 只核 `_num()` + `lo<=hi`，`check_affix_reach.py:78-86` 用 float 直接比大小，`check_affix_weights.py` 只读 weight、`check_affix_pool_refs.py` 只读键名。S7 干净目录反事实把三份默认词条改 `min:0.9/0.5/0.25`、`max:60.9/60.5/60.75` 后四把尺 EXIT/末行逐字不变（全绿）。
- 只核两处显式小数的截断，不核缺段 / `lo>hi` / 数学整数 / 非数字 / bool / 非有限数 / 超 int（合法缺省、已有 WARN 或在役尺已报）、不核 weight / id / kind / stats / applies_to / slots（归 `check_affix_weights.py`、`check_items.py`、`check_affix_reach.py`、`check_affix_pool_refs.py`）、不核等级平衡（内容取舍）；不读源码/存档、不改运行期。派单时未实现、未接线，基线 3 定义 / 6 处引用 / 0 问题（S7 离线核逐字）；T-0112 VERIFIED 后 R118 接 → 应 `跑成 61`。

### 4.86 R117 的验收与派单留证

- T-0111 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具写在独立目录（与 S8 卡内夹具目录不冲突）逐字 6/6 + 两个 E 变体，函数边界直接 import 独立断言 15 形态；S8 零偏差不打回。已接进 `tools/check_all.py`（`共 60 个脚本`，R117 接线）。
- T-0112 派单证据：`AffixPools.java:69-71,162-168` 逐字取证；四把旧尺对 `0.9`/`60.9` 干净目录反事实逐字全绿（剥掉 `min:1.7` 的下游可达性症状后）；默认基线 3/6/0 非空；六夹具覆盖顶层 min/max / 截断归零 / 数学整数 / `lo>hi` / 域外 WARN 形态 / 多文件。对账网第 43 例。详见 `docs/ROUND-R117-AFFIXLEVEL.md`。

### 4.87 技能树 icon 静默回落对账 `check_tree_icons.py`（T-0113，R118 派，对账网第四十四例）

- 只读扫 `skill_trees/*.json5` 顶层 `icon`：缺键跳过（合法缺省 `minecraft:stone`）；非空字符串跳过；显式 `null` / bool / 数字 / 空白字符串（含纯空白、制表换行）/ 列表 / 对象产 `<文件名>: icon 值 <repr(v)> 静默回落 minecraft:stone（解析零 WARN）`，按文案升序、保稳定、不去重。`DEFAULT_ICON = "minecraft:stone"` 由 S7 从 `SkillTreeSpec.java:73-74,145-147` 冻结；接口 `_loads` / `read_rows` / `check_icons` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 61 把尺的共同盲区：`SkillTreeSpec.java:73` 的 `stringOf()` 对非字符串 JSON 一律返 `null`（`:145-147` 无告警出口），`:74` 的 `trim().isEmpty()` 对空白串静默换默认值；`check_trees.py:45-125` 逐节点只核 `requires`/`cost`/`effects`/`classes`/`max_points`，`check_tree_reach.py` 只读 `requires`，`check_tree_ppl.py` 只读 `points_per_level`，全 tools 零读 `icon`。默认基线 1 树 / 1 处显式引用 / 0 问题（S7 离线核逐字）；T-0113 VERIFIED 后 R119 接 → 应 `跑成 62`。
- 只核顶层 `icon` 的非字符串/空白静默回落，不核缺键与合法非空串、不核 `id`/`name`/`classes`/`max_points`/`points_per_level`/`nodes`/`requires`/`cost`/`pos`/`effects`（归 `check_trees.py`、`check_tree_reach.py`、`check_tree_ppl.py`）、不核 lang 与资源包路径存在性（无离线真值）、不核图标美术取舍（内容取舍）；不读源码/存档、不改运行期。同族显示面候选 `items[].name` / 树 `name` / 节点 `name` 入池 C66，不与本卡合并。详见 `docs/ROUND-R118-TREEICON.md`。

### 4.88 R118 的验收与派单留证

- T-0112 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立夹具写在自建目录（与 S8 卡内 `build/affixlevelfix/` 不冲突）逐字 6/6 EXIT=0/1/1/1/0/1，函数边界直接 import 断言 27 形态；首轮探针自错（1.7 用例 max 也写小数）按 R118-c 修正，S8 零偏差不打回。已接进 `tools/check_all.py`（`共 61 个脚本`，R118 接线）。
- T-0113 派单证据：`SkillTreeSpec.java:73-74,145-147` 逐字取证；`check_trees.py` / `check_tree_reach.py` / `check_tree_ppl.py` 零读 `icon`；默认基线 1/1/0 非空；六夹具覆盖缺省/数字/空白串/多文件/null/对象，空白串用 Python `repr` 逐字断言。R118 全类扫描确认数值出口已收口、余候选均显示面 —— 连续四轮留池的 C62 按 R117 下一步转派。对账网第 44 例。
- T-0113 `[VERIFIED]`（R119）：基线 0 问题 / `-v` 1 树·1 引用 / S7 独立六夹具 6/6 逐字 EXIT=0/1/1/1/0/1 / wc=153、`def check_icons`=1、禁用 grep=0、`py_compile` OK、NO_SUCH 1 条读失败 / 函数边界 8 坏值 + 4 跳过 + 重复不合并；已接进 `tools/check_all.py`（`共 62 个脚本`，R119 接线）。

### 4.89 范围伤害原语 args 静默改写对账 `check_damage_aoe_args.py`（T-0114，R119 派，对账网第四十五例）

- 只读扫 `skills/*.json5` 与 `scripts/*.json5` 的 `effects[]` 中 `type == "damage_aoe"` 的 `args`：五形态产具名文案——`radius > MAX_RADIUS(32.0)` 静默夹、`falloff <= 0` 静默回落 `0.5`（文档明写 `0 = 不衰减`）、`falloff > 1` 静默夹、`max_targets` 正数小数被 `(int)` 截断、`max_targets < 0` 静默回落 0（不限）。常量由 S7 从 `DamageAoeEffect.java:55,93-95,140-144` 与 `DamageEffect.java:168-170` 冻结；接口 `_loads` / `read_rows` / `check_calls` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 62 把尺的共同盲区：`check_arg_keys.py` 只核键名，`check_skill_args.py` / `check_script_args.py` 只核 conditions 的 `ratio`/`chance`，`check_skills.py` / `check_numeric.py` 不读 effects args。S7 干净目录两组反事实（`40/1.5/6.9` 与 `0/-2`）在五把尺上末行逐字全绿 EXIT=0（`check_arg_keys` 需两目录都存在）。
- 只核五形态的静默改写，不核缺键 / `amount` / `damage_type` / `radius` 非正（D16 异常保护） / `max_targets == 0` / 非数字 / bool / 非有限数、不核 conditions args（归 `check_skill_args.py` / `check_script_args.py`）、不核键名（归 `check_arg_keys.py`）、不核原语平衡（内容取舍）；不读源码/存档、不改运行期。派单时未实现、未接线，基线 4 技能 / 2 脚本 / 1 调用 / 3 args / 0 问题（S7 离线核逐字）。

### 4.90 R119 的验收与派单留证

- T-0112 VERIFIED 后接线 `check_all` 61 个脚本（R118）；T-0113 VERIFIED 后接 62（R119），`check_checkall` 清单对账 0 问题。
- T-0114 派单证据：五处 Java 出口逐字取证；五把旧尺两组反事实逐字全绿；默认基线 4/2/1/3/0 非空；六夹具覆盖缺省/数值/文档语义冲突/跨目录排序/非目标原语/负值回落。C66 三处 `name` 与 C68 ANY 同族留池——R118「数值洞收口」前提被本轮新证据推翻，按 R119-a 数值优先。详见 `docs/ROUND-R119-AOEARGS.md`。

### 4.91 宝石/孔位解析静默回落对账 `check_socket_fallbacks.py`（T-0115，R120 派，对账网第四十六例）

- 只读扫 `items/*.json5` 的 `sockets` 与 `gem` 段三落点：`sockets.types` 是 list 且 `count` 有效且 `len(types) < count` → 报「末位静默补 any」（对照 `SocketSpec.java:116-118` 超长有 WARN，`:120` 短补零 WARN）；`gem.type` 空白串 → 报「静默回落 any」（`:132-133` 零 WARN，对照 `:128-130` 非字符串有 WARN）；`gem.exclusive_group` 空白串 → 报「静默回落空串，互斥失效」（`:159` 零 WARN，对照 `:156` 有 WARN，下游 `Socketer.java:192` 空串跳过互斥）。常量 `ANY="any"`（`:39`）/ `MAX_COUNT=6`（`:37`）由 S7 从源码冻结；接口 `_loads` / `read_items` / `check_fallbacks` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 63 把尺的共同盲区：`check_items.py:75-82` 只核 count 整数与 types 元素字符串、不比长度、不读 gem.type/exclusive_group；`check_gem_types.py:91-94` 对空白串 `_nonblank()` 跳过、`:106-115` 只收现有元素；全 tools grep `exclusive_group` 零命中。S7 干净目录三坏值反事实在两把旧尺上报错集合逐字 SAME（0→0）。默认基线 7 物品 / 1 sockets / 2 gem / 0 问题（S7 离线核逐字）。
- 只核三处静默回落，不核 count 范围 / gem.tier（归 `check_items.py`）、不核 gem.type 集合可达性（归 `check_gem_types.py`）、不核非字符串回落与 types 超长截断（源码已有 WARN）、不核 id/base/rarity/rev/stats（归 `check_items.py`）；不读源码/存档、不改运行期。派单时未实现、未接线，T-0115 VERIFIED 后 R121 接 → 应 `跑成 64`。

### 4.92 R120 的验收与派单留证

- T-0113 VERIFIED 后接线 `check_all` 62（R119）；T-0114 VERIFIED 后接 63（R120），`check_checkall` 清单对账 0 问题。
- T-0114 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具写在独立目录逐字 6/6 EXIT=0/1/1/1/0/1，函数边界 22 形态；S8 卡进度报文案前缀歧义，按 R120-d（R104-a 延伸）接口优先裁定不打回；S7 探针 1 处自错自改。已接 `tools/check_all.py`。
- T-0115 派单证据：`SocketSpec.java:39,116-120,128-133,156-159` 与 `Socketer.java:192` 逐字取证；两把旧尺三坏值反事实逐字全绿；默认基线 7/1/2/0 非空；六夹具覆盖短补/空白串/互斥失效/合法写法/缺键与非字符串跳过。C68 从留池升级派单（数值面无新洞、玩法面优先于 C66 显示面）。对账网第 46 例。详见 `docs/ROUND-R120-SOCKETFALLBACK.md`。

### 4.93 名称字段静默改写对账 `check_name_coercions.py`（T-0116，R121 派，对账网第四十七例）

- 只读扫 `items/*.json5` 顶层 `name` 与 `skill_trees/*.json5` 顶层 + `nodes[].name` 三落点，非字符串值（数字/bool/`None`/list/dict）全报具名文案：`items.name 非字符串静默改写`（`ItemContent.java:162,240-246` primitive 走 `getAsString()` 静默成串，null/数组/对象回落 id）、`skill_trees.name 非字符串静默 null`（`SkillTreeSpec.java:76,145-147`）、`nodes.<nid>.name 非字符串静默回落 tree.node.<nid>`（`:54-55`）。三路零 WARN（对照 sets name 有 WARN 的同族出口）。接口 `_loads` / `read_items` / `read_trees` / `check_names` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 64 把尺的共同盲区：`check_items.py:126` 的 name 校验在 `check_set()` 内（只管 sets/）、`check_trees.py:45-125` / `check_tree_icons.py` / `check_professions.py:47` 均不覆盖此三处。S7 干净副本三处 name 全改 `123`，四把旧尺末行逐字全绿 EXIT=0。默认基线 7 物品/7 name、1 树/1 顶层+10 节点 name/0 问题（S7 离线核逐字）。
- 只核三处非字符串静默改写，不核 name 空白串（T-0113 覆盖范围，本卡留池）/ 长度 / 内容 / 重复 / sets·professions·skills 的 name / items 其它字段（归 `check_items.py`）/ 树其它字段（归 `check_trees.py` 等）；不读源码/存档、不改运行期。派单时未实现、未接线，T-0116 VERIFIED 后 R122 接 → 应 `跑成 65`。

### 4.94 R121 的验收与派单留证

- T-0114 VERIFIED 后接线 `check_all` 63（R120）；T-0115 VERIFIED 后接 64（R121），`check_checkall` 清单对账 0 问题。
- T-0115 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具逐字 6/6 EXIT=0/1/1/1/0/0，函数边界 30 形态，静态全过；S8 零偏差不打回，探针已清。已接 `tools/check_all.py`。
- T-0116 派单证据：`ItemContent.java:162,240-246` 与 `SkillTreeSpec.java:54-55,76,145-147` 逐字取证；四把旧尺干净副本反事实逐字全绿；默认基线 7/7/1/1/10/0 非空；六夹具覆盖 items 数字/树 bool/节点数字/混合 list·dict·bool/合法与跳过/非 dict。C66 从留池升级派单（显示面单卡，不与 C62 icon 合并）。对账网第 47 例。详见 `docs/ROUND-R121-NAMECOERCION.md`。

### 4.95 孔位整段丢弃静默早退对账 `check_socket_discards.py`（T-0117，R122 派，对账网第四十八例）

- 只读扫 `items/*.json5` 的 `sockets` 段：`sockets` 是 dict、`types` 是非空 list、`count` 缺键或显式整数 0（非 bool）→ 报 `<前缀>: sockets.count=0 但显式写了 <len> 项 types，整段被静默丢弃（Layout.EMPTY，解析零 WARN）`，按文案升序、保稳定、不去重。常量 `EMPTY_COUNT = 0` 由 S7 从 `SocketSpec.java:30,56,80` 冻结；接口 `_loads` / `read_items` / `check_discards` / `main` 逐字定死，S8 不读源码、不推断。
- 填补全仓 65 把尺的共同盲区：`SocketSpec.java:54-57` 在 `types(...)` 之前 `if (count == 0) return Layout.EMPTY;`，显式 `types` 整段被吞；`:78-95` 缺键直接返 0、显式 0 避开两处 WARN 分支；同文件 `:82/:87/:91/:104/:109/:117` 六处 WARN 反证该出口故意静默。玩法后果：无孔位但 `gem` 段仍进 `ContentData.gemStats`，日志无痕。`check_items.py:77-82` 把 0 当合法下界、`check_socket_fallbacks.py:103-105` 判据写死 `0 < count`、`check_gem_types.py:103-112` 收 types 进可达集合后 `continue`；S7 干净副本 `count:2→0` 反事实三把旧尺末行逐字全绿（0 条问题）。
- 只核「count 为 0/缺键 + 显式 types 非空」这一落点，不核 count 整数范围 / types 元素字符串（归 `check_items.py`）、type 短补与 gem 空白串（归 `check_socket_fallbacks.py`）、types 可达性（归 `check_gem_types.py`）、其它字段或运行期；不读源码/存档。派单时未实现、未接线，默认基线 7 物品 / 1 sockets / 2 项 types / 0 坏形态（S7 离线核逐字）；T-0117 VERIFIED 后 R123 接 → 应 `跑成 66`。

### 4.96 R122 的验收与派单留证

- T-0115 VERIFIED 后接线 `check_all` 64（R121）；T-0116 VERIFIED 后接 65（R122），`check_checkall` 清单对账 0 问题。
- T-0116 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具逐字 6/6 EXIT=0/1/1/1/1/0，函数边界 24 坏值 + 10 跳过形态 + 重复不合并；静态全过；S7 探针两处自错自改（夹具漏逗号、空白串误列坏值），S8 零偏差不打回。已接 `tools/check_all.py`。
- T-0117 派单证据：全类只读扫描 142 Java / 约 60 尺 / 36 默认 JSON5 后，`SocketSpec.java:30,54-57,78-95` 逐字取证；三把旧尺在干净副本反事实逐字全绿；默认基线 7/1/2/0 非空；六夹具覆盖显式 0 / 缺键 / 合法 2 / 短补 / 空 types / 多文件排序。与 T-0115 同解析器不同出口，按 R122-a 分卡。对账网第 48 例。详见 `docs/ROUND-R122-SOCKETDISCARD.md`。

### 4.97 刷怪规则整数超界静默饱和对账 `check_spawn_int_saturation.py`（T-0118，R123 派，对账网第四十九例）

- 只读扫 `spawn_rules/*.json5` 的 `priority` 与 `per_chunk_cap`：值为有限整数（含科学计数法解析出的 float）但超出 Java `int` 范围时产具名文案 `<前缀>: <字段> 值 <v> 超 int 范围，运行期静默饱和（解析零 WARN）`，按文案 `sorted`、保稳定、不去重。常量 `INT_MIN=-2147483648` / `INT_MAX=2147483647` 由 S7 从 `SpawnRuleSpec.java` 冻结；接口 `_loads` / `read_rules` / `_saturates` / `check_rules` / `main` 逐字定死，S8 不读源码、不推断。
- 与 T-0109~T-0112 的「小数 `getAsInt()` 截断」是不同出口：`SpawnRuleSpec.java:116` 只对非有限/非整数告警，合法大整数走 `:117` `(int) Math.max(MIN, Math.min(MAX, v))` 静默饱和；落 `:47 priority`、`:48 per_chunk_cap`。玩法后果：`SpawnRegistry.java:29-31` 优先级排序退化、`SpawnReplacer.java:210` 每区块限量永不触发。两把旧尺盲区：`check_mobs.py:143-148` 用 Python int 无上界判据，`check_spawn_conditions.py:70-86` 只核数值类型；S7 干净副本 `priority:2147483648` / `per_chunk_cap:1e12` 反事实末行逐字全绿（4 文件/0 问题、1 条件表/0 问题），副本已清。
- 只核两字段的超 int 饱和，不核 `conditions.light/y.min/y.max`（light 已有值域尺、y 无默认基线）/ 非整数 / bool / 字符串 / 非有限数（源码已有 WARN）/ 负数界内归零（D16）/ `chance`·`match`·`mob`·`id`·`action`（归 `check_mobs.py`）/ `spawn.json5` 的 `per_tick_cap`（归 `check_spawn.py`）；不读源码/存档、不改运行期。派单时未实现、未接线，默认基线 1 规则 / 2 落点 / 0 坏形态（S7 离线核逐字）；T-0118 VERIFIED 后 R124 接 → 应 `跑成 67`。

### 4.98 R123 的验收与派单留证

- T-0116 VERIFIED 后接线 `check_all` 65（R122）；T-0117 VERIFIED 后接 66（R123），`check_checkall` 清单对账 0 问题。
- T-0117 VERIFIED 证据：从仓库根跑基线 + `-v`，S7 独立六夹具逐字 6/6 EXIT=0/1/1/0/0/1，函数边界 12 形态 + 重复不合并 + `sorted`，静态全过；S7 探针两处自错自改（`--dir` 传成 items 子目录、期望值误写 `[False]`），S8 零偏差不打回。已接 `tools/check_all.py`。
- T-0118 派单证据：全类只读扫 13 个 `*Spec.java` / 65 把尺 / 36 份默认 JSON5，逐条排除有 WARN、已覆盖、空基线、S7 独占；`SpawnRuleSpec.java:113-118,47-48` 逐字取证；两把旧尺干净副本反事实逐字全绿；默认基线 1/2/0 非空；六夹具覆盖上界/下界/科学计数/边界合法/小数跳过/多文件排序。对账网第 49 例。详见 `docs/ROUND-R123-SPAWNINTSAT.md`。

### 4.99 默认怪内容卡 `mobs/stone_footman.json5` + `mobs/frost_archer.json5`（T-0119，R124 派，内容面）

- 本卡没有 Java 接口，冻结的是**文件内容**：两只怪的 JSON5 全文逐字写进卡面，S8 只许照抄（缩进两空格、JSON5 裸键、注释保留），不许改造字段。独占文件仅这两个路径，零 Java、零注册表变更（D17：内容更新只写配置）。
- 取值依据：`MobSpec.BASES` = `melee` / `ranged` / `caster` / `summoner` / `charger` / `flyer` / `elite` / `ambient`，默认内容此前只覆盖 `caster`（`ash_caster`）与 `elite`（`ember_guard`）；本卡补 `melee`（`stone_footman`，前排杂兵，`sword` 基底 + `gale_slash`）与 `ranged`（`frost_archer`，远程，`bow` + `chestplate` 基底 + `arc_bolt`，靠 `projectile_damage` 吃远程加成）。
- 属性键白名单（`AttributeSpecs` 已注册，写歪会被 `MobSpec` 整条跳过）：`max_health` / `attack_damage` / `armor` / `movement_speed` / `projectile_damage`；不写 `undead`（Q-020：`undead: true` 会按 `base` 给整个原型的 `EntityType` 打 `#minecraft:undead`），不写 `drops`（默认掉落表只有 `ember_guard`，引用不存在的表会被 `check_mobs` 判红）。
- 派前预验（离线副本，跑完即删）：`check_mobs.py` → `共 6 个文件 · 0 条问题`；`check_equipment_slots.py --mobs … -v` → `已检查 4 份怪物 · 7 处自家基底装备引用 · 14 个基底` + 0 问题；`check_mob_skills.py -v` → `已检查 4 份怪物 · 4 条技能 id · 5 条 skills 引用` + 0 问题。值域边界（`scale [0.25,4.0]` / `level [1,1000]` / `chance [0,1]` / `cooldown_ticks [1,1000000]`）全部落在界内。
- 只核这两个文件的内容与计数；不核模板实体注册（M6 第三步）、不核刷怪替换接入、不改既有两只怪、不动运行期。T-0119 VERIFIED 后剩余 4 个原型（`summoner` / `charger` / `flyer` / `ambient`）续在池 C71。

### 4.100 R124 的验收与派单留证

- T-0117 VERIFIED 后接线 `check_all` 66（R123）；T-0118 VERIFIED 后接 67（R124），`check_checkall` 清单对账 0 问题。
- T-0118 **由 S7 自做自验**（S8 自 08:4x 起静默 7.5 小时，三条证据：工具目录最后写入 08:52 为本队自己、协作板 §3 末条 S8 记录停在 07:2x、`git log` 末条仍 R123）。自验证据：基线 0 问题 + `-v` 逐字 1/2/0；六夹具 A~F 逐字 EXIT=0/1/1/1/0/1；wc=150、`def check_rules`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败；`_saturates` 13 形态 + `check_rules` 缺键/重复不合并/`sorted`。已接 `tools/check_all.py`。
- T-0119 派单证据：8 原型 vs 默认内容覆盖盘点（2/8）+ `MobSpec.BASES` 逐字取证 + S7 离线副本预验三把尺全绿（6 文件 / 4 怪 7 引用 / 4 怪 4 id 5 引用）；卡面逐字给出两份 JSON5 全文与三条机器验收；明令禁 gradle、禁改其它 `src/`、禁加 `undead`/`drops`。详见 `docs/ROUND-R124-SPAWNINTSAT-SELFDO.md`。

### 4.101 默认怪内容卡 `mobs/stone_footman.json5` + `mobs/frost_archer.json5` 验收（T-0119，R124 派，R125 S7 自做并验收）

- 冻结对象仍是**文件内容**：两只怪的 JSON5 全文逐字写在卡面，缩进两空格、JSON5 裸键、注释保留。T-0119 由 S7 自做（S8 连续两轮静默），文件字节 691 B / 621 B，与卡面逐字一致。
- **本卡撤销原「禁改任何 Java」**：`ConfigStore.DEFAULT_FILES` 是默认配置落地的唯一清单，新默认文件不登记则 `config/` 里永远没有它、`check_defaults.py` 判 `清单 36 · 磁盘 38 · 问题 2`。S7 补 3 行（注释 + `mobs/stone_footman.json5` + `mobs/frost_archer.json5`）后清单 38/38、`check_all` 67/67。此偏差已记入卡面「S7 补记」与 §13.128 R125-a。
- 验收证据：`check_mobs.py` `共 6 个文件 · 0 条问题`；`check_mob_skills.py -v` `已检查 4 份怪物 · 4 条技能 id · 5 条 skills 引用` + 0 问题；`check_equipment_slots.py --mobs … -v` `已检查 4 份怪物 · 7 处自家基底装备引用 · 14 个基底` + 0 问题；`check_mob_levels` / `check_mob_scales` / `check_mob_skill_chance` / `check_mob_skill_cooldowns` 四把末行 `· 0 条问题`；两文件各恰好一行 `  id:`（`stone_footman` / `frost_archer`）。
- 真机证据（测试服 1 启 1 停，jar 687441 B）：启动日志 `4 只怪物（5 条技能引用）`；`config/redtale_project/mobs/` 自动落地两份新文件、旧两份 mtime 未变（17 日 / 18 日）；`redtale mob list` → `怪物定义 4 只（原型 4 种）`；`redtale mob check` → `4 只 / 技能引用 5 条 / 掉落表 1 张 · 引用完整 ✓`；`redtale reload` → `4 只怪物 … 42 份配置文件` 零 ERROR。
- 不核：模板实体注册（M6 第三步）、刷怪替换接入、既有四只怪的任何字段、运行期数值。剩余 `summoner` / `charger` / `flyer` / `ambient` 四个原型在池 C71；T-0120 取前两个。

### 4.102 R125 的验收与派单留证

- T-0119 **由 S7 自做自验**：S8 自 16:3x 起连续第二轮静默（工具目录最后写入 16:21 为本队接线、协作板 §3 末条 S8 记录停 07:2x、`git log` 末条仍 R124），卡停 `[OPEN]` 6 小时、进度行空 → 按 B-01·执行 先例收回，未重派同内容卡。
- 构建证据：取锁 `gradle build --offline` EXIT=0（37s），jar 687441 B（上轮 686121 B），`unzip -l` 内 `redtale/defaults/mobs/` 四份，`ConfigStore.class` 常量池四条 `mobs/*.json5`；锁已删。
- T-0120 派单证据：8 原型覆盖 4/8 盘点；离线副本预验 `check_mobs` 8 文件 0 问题、`check_mob_skills -v` 6 怪 / 4 条技能 id / 9 引用 0 问题、`check_equipment_slots --mobs -v` 6 怪 / 10 引用 / 14 基底 0 问题、四把值域尺 0 问题，副本已删。卡面独占文件含 `ConfigStore.java` 的 3 行插入（R125-a），构建列为可选步并保留「不删别人的锁」（R125-d）。详见 `docs/ROUND-R125-MOBPAIR.md`。

### 4.103 默认怪内容卡 `mobs/bone_summoner.json5` + `mobs/iron_horn_charger.json5` 验收（T-0120，R125 派，R126 S7 验收）

- 冻结对象是**文件内容**：两只怪 JSON5 全文逐字写在卡面（缩进两空格、裸键、注释保留），S8 交付字节 829 B / 785 B，与卡面逐字一致。
- **卡面自相矛盾已裁定（R126-a）**：正文写「插 3 行（1 注释 + 2 路径）」，代码块给了 5 行；S8 按正文执行并主动标注，S7 判其正确、不打回。后续卡面代码块行数必须与正文一致。
- 验收证据：`check_mobs.py` `共 8 个文件 · 0 条问题`；`check_mob_skills.py -v` `已检查 6 份怪物 · 4 条技能 id · 9 条 skills 引用` + 0 问题；`check_equipment_slots.py --mobs … -v` `已检查 6 份怪物 · 10 处自家基底装备引用 · 14 个基底` + 0 问题；四把值域尺 0 问题；`check_defaults.py` `清单 40 条 · 磁盘 40 个 · 问题 0 条`；`check_all.py` `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0`；`check_ownership.py` 0 问题。
- 真机证据（测试服 1 启 1 停，jar 688855 B，`unzip -l` 内 `defaults/mobs/` 六份）：启动 `6 只怪物（9 条技能引用）、原型 6 种`；`config/redtale_project/mobs/` 落地两份新文件且旧四份 mtime 未变；`redtale mob list` → `6 只（原型 6 种）`，`bone_summoner · summoner · 等级 10 · 装备 2 件 · ×1.05` / `iron_horn_charger · charger · 等级 9 · 装备 1 件 · ×1.20`；`redtale mob check` → `6 只 / 技能引用 9 条 / 掉落表 1 张 · 引用完整 ✓`；`redtale reload` → `44 份配置文件` 零 ERROR。
- 不核：模板实体注册（M6 第三步）、刷怪替换接入、既有四只怪的任何字段、运行期数值。剩余 `flyer` / `ambient` 在池 C71，T-0121 取 `flyer`。

### 4.104 默认怪内容卡 `mobs/gale_harrier.json5`（T-0121，R126 派，内容面）

- 冻结对象仍是**文件内容**：JSON5 全文逐字入卡面；独占文件 = 新文件 + `ConfigStore.java` 的 **恰好 2 行**（1 注释 + 1 路径，插在 `"mobs/iron_horn_charger.json5",` 之后）。R126-a 后新增自检：卡面正文行数与代码块行数必须相等。
- 取值依据：`flyer` 是 8 原型最后一个战斗向原型（`ambient` 无战斗语义另定）；`bow` 主手 + `projectile_damage: 0.25` 让远程加成真正有落点，`movement_speed: 0.025` 体现「掠袭」而非站桩；技能只用既有 `arc_bolt`（`cooldown_ticks: 110` / `chance: 0.35`），不新增技能、不写 `drops`（默认表只有 `ember_guard`）、不写 `undead`（Q-020）。
- 属性键白名单：`max_health` / `projectile_damage` / `movement_speed`（均在 `AttributeSpecs` 已注册）；`scale 1.0` ∈ `[0.25,4.0]`、`level 6` ∈ `[1,1000]`、`chance 0.35` ∈ `[0,1]`、`cooldown_ticks 110` ∈ `[1,1000000]`。
- 派前预验（离线副本，跑完即删）：`check_mobs` `共 9 个文件 · 0 条问题`；`check_mob_skills -v` `已检查 7 份怪物 · 4 条技能 id · 10 条 skills 引用` + 0 问题；`check_equipment_slots --mobs … -v` `已检查 7 份怪物 · 11 处自家基底装备引用 · 14 个基底` + 0 问题；四把值域尺 0 问题。
- 明令**不取构建锁、不 build**（R126-d）：内容 JSON5 不进编译路径，构建由 S7 验收后一次做。只核该文件内容与计数；不核模板实体注册、不核飞行行为（Q-022 未实现）、不动运行期。VERIFIED 后 8 原型覆盖 7/8，`ambient` 为最后一格。

### 4.105 默认怪内容卡 `mobs/gloom_moth.json5`（T-0122，R127 派，内容面）

- 冻结对象仍是**文件内容**：JSON5 全文逐字入卡面；独占文件 = 新文件 + `ConfigStore.java` 的 **恰好 2 行**（1 注释 + 1 路径，插在 `"mobs/gale_harrier.json5",` 之后）。R126-a 自检照做：正文行数 = 代码块行数 = 2。
- 取值依据：`ambient` 是 8 原型最后一个（R126 自定口径：纯氛围生物，无战斗语义）—— 零 `skills`、零 `equipment`、零 `drops`、零 `undead`；`max_health { base: 6, per_item_level: 1 }` + `movement_speed: 0.02` 只保证「活着且会飘」，不参与战斗数值。
- 属性键白名单：`max_health` / `movement_speed`（均在 `AttributeSpecs` 已注册）；`scale 0.5` ∈ `[0.25,4.0]`、`level 2` ∈ `[1,1000]`。无 `chance` / `cooldown_ticks` 字段可越界。
- 零引用条数冻结（R127-d）：验收写死 `10 条 skills 引用` 与 `11 处装备引用` **不变** —— S8 若顺手给氛围怪加技能/装备，即使 `check_all` 全绿也算越界。
- 派前预验（完整 `defaults/` 副本，跑完即删）：`check_mobs` `共 10 个文件 · 0 条问题`；`check_mob_skills -v` `已检查 8 份怪物 · 4 条技能 id · 10 条 skills 引用` + 0 问题；`check_equipment_slots --mobs … -v` `已检查 8 份怪物 · 11 处自家基底装备引用 · 14 个基底` + 0 问题；四把值域尺 0 问题。
- 明令**不取构建锁、不 build**（R126-d）。只核该文件内容与计数；不核模板实体注册、不核刷怪接入、不动运行期。VERIFIED 后 8 原型覆盖 **8/8**，M6 内容面收口。

### 4.106 默认怪 `mobs/gloom_moth.json5` 验收（T-0122，R127 派，R128 验）+ 进度曲线 `curve.base` 尺接口冻结（T-0123）

- **T-0122 → VERIFIED（3/3）**：`check_mobs.py` `共 10 个文件 · 0 条问题`；`check_mob_skills.py -v` `已检查 8 份怪物 · 4 条技能 id · 10 条 skills 引用` + 0 问题（零技能：条数冻结 10 未变）；`check_equipment_slots.py --mobs … -v` `8 份 · 11 处 · 14 个基底` + 0 问题（11 未变）；四把值域尺 0 问题；`check_defaults.py` `42/42/0`；`check_all.py` `67/67/0/0`；`check_ownership.py` 0 问题；`grep '^  id:'` 恰 1 行 = `gloom_moth`。逐字 diff：`ConfigStore.java` 恰 `+2` 行、JSON5 508 B。
- **卡面缺陷已裁定（R128-a）**：代码块缩进 16 空格 vs 正文「12 空格」，S8 照代码块执行不算偏差；S7 合流时按正文改回 12 空格。**后续内容卡代码块改为「从邻居行复制粘贴改值」，不再手打缩进。**
- **真机（jar 690121 B，`unzip -l` 内 `defaults/mobs/` 8 份）**：启动 `8 只怪物（10 条技能引用，原型 8 种）`；`gloom_moth.json5` 508 B @ 17:11 落地、旧七份 mtime 未变；`mob list` `8 只（原型 8 种）`，新增 `gloom_moth · ambient · 等级 2 · 装备 0 件 · 技能 0 条 · ×0.50`；`mob check` `8 只 / 10 条 / 1 张 · 引用完整 ✓`；`reload` `46 份配置` 零 ERROR；`stop` 后 25567/25577 无 LISTEN。M6 内容面 8/8 收口。
- **T-0123 接口冻结（新，S7 定死，S8 不推断）**：新文件 `check_progress_base.py`；常量 `BASE_DEFAULT = 100.0`、`MAX_STEP_EXP = 1000000000`、`SUBDIRS = ("levels", "jobs")`；函数 `_loads(text) -> dict|None` / `read_files(root, subdir) -> (rows, ok)`（行前缀 `<subdir>/<文件名>`）/ `check_base(rows) -> list[str]`（只收 `0 < v` 且 `v > MAX_STEP_EXP` 的显式数字，`repr(v)` 入文案）/ `main() -> int`（`--dir` 默认 `src/main/resources/redtale/defaults`、`-v`；多子目录读失败逐目录各计 1 条）。文案 `<前缀>: curve.base 值 <v> 超过 MAX_STEP_EXP=1000000000 静默夹顶（解析零 WARN）`；末行 `共 1 份进度曲线起点经验口径对账表 · N 条问题`；`-v` `已检查 <n> 份进度曲线 · <k> 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`。
- **判据边界（R128-b）**：`curve.base` 在 `professions/` 与在 `levels/`+`jobs/` 是两个洞 —— 前者 `v < min` 放行 0（T-0108 收），后者 `v <= min` 已 WARN、只有 `> 1e9` 静默（T-0123 收）。**同一字段名不得跨解析器套用已排除结论。**
- **不派（R128-c）**：`curve.growth` / `exponent` 的超硬顶形态需离线复算运行期曲线数学 → 留池 C72。不核 `professions/`（归 `check_profession_base.py`）、不核 `max_level` 缺键回落与 `> 1000`（前者有意默认、后者有 WARN）。

### 4.107 进度曲线 `curve.base` 尺验收（T-0123，R128 派，R129 验）+ 附魔定义整数字段尺接口冻结（T-0124）

- **T-0123 → VERIFIED（3/3）**：基线 `共 1 份进度曲线起点经验口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 3 份进度曲线 · 3 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`；六夹具 A~F 干净 `levels/`+`jobs/` 副本逐字 EXIT=0/1/1/0/0/1（B `1000000001`、C `2000000000`、D `base: 0` 静默不收、E 恰好等于硬顶 0 条、F 三条 sorted）；`wc=191`、`def check_base`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 2 条（`levels` 在前 `jobs` 在后）EXIT=1；函数边界 3 坏值 / 9 形态 0 条 / `repr(1e12)`=`1000000000000.0` / 重复不合并 / `sorted`。接线 `check_all` 67→**68**（`68 个脚本 · 跑成 68 · 跳过 0 · 红 0`）。S8 零偏差不打回。
- **T-0124 接口冻结（新，S7 定死，S8 不推断）**：新文件 `check_enchant_definition_ints.py`；常量 `INT_KEYS = ("weight", "anvil_cost")`、`SUBDIR = "enchantments"`；函数 `_loads(text) -> dict|None` / `read_files(root) -> (rows, ok)`（行前缀 `enchantments/<文件名>`）/ `check_ints(rows) -> list[str]`（**只收 `isinstance(v, float)`** 这一形态，`repr(v)` 入文案）/ `main() -> int`（`--dir` 默认 `src/main/resources/redtale/defaults`、`-v`；目录不可读打 1 条并计 1）。文案 `<前缀>: <键> 值 <v> 不是整数形态（解析零 WARN，原样透传进 datapack）`；末行 `共 1 份附魔定义整数字段口径对账表 · N 条问题`；`-v` `已检查 <n> 份附魔 · <k> 处整数字段引用 · 字段 weight/anvil_cost · 非整数形态 float 计`。
- **判据边界（R129-a/b）**：本卡收的是「**静默放行**」而非「静默夹取」——`EnchantmentGenerator.java:151,155` 对 `weight` / `anvil_cost` 只判 `isNumber` 就原样写进 datapack，出口是原版 `EnchantmentDefinition` 的 int 字段。只冻结**形态**判据（离线可判），值域交原版 codec，`min_cost` / `max_cost`（`Cost` 对象）不进本卡。**「非整数导致整条附魔不生成」标推定，不作验收项**（R129-c）。
- **不核**：`max_level`（归 `check_enchants.py:113-115` 的 `1~255` 整数）、`slots` / `supported_items` / `primary_items` / `exclusive_set` / `effects`、`id` 解析、datapack 产物、运行期。字符串与 bool 走生成器 `:151-153` 已有 WARN 省略路径，不归本尺。

### 4.108 附魔定义整数字段尺验收（T-0124，R129 派，R130 验）+ 附魔代价字段形态尺接口冻结（T-0125）

- **T-0124 → VERIFIED（3/3）**：基线 `共 1 份附魔定义整数字段口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 2 份附魔 · 4 处整数字段引用 · 字段 weight/anvil_cost · 非整数形态 float 计`；六夹具 A~F 干净 `enchantments/` 副本逐字 EXIT=0/1/1/0/0/1（B `2.5`、C `3.0`、D 字符串静默、E `true` 静默、F 三条 sorted）；`wc=177`、`def check_ints`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条 EXIT=1；函数边界三 float 各 1 条 / 七形态 0 条 / `repr(1e3)`=`1000.0` / 双键 sorted / 重复不合并。接线 `check_all` 68→**69**（`69 个脚本 · 跑成 69 · 跳过 0 · 红 0`）。S8 零偏差不打回。
- **T-0125 接口冻结（新，S7 定死，S8 不推断）**：新文件 `check_enchant_cost_forms.py`；常量 `COST_KEYS = ("min_cost", "max_cost")`、`FIELDS = ("base", "per_level_above_first")`、`SUBDIR = "enchantments"`；函数 `_loads(text) -> dict|None` / `read_files(root) -> (rows, ok)`（行前缀 `enchantments/<文件名>`）/ `check_costs(rows) -> list[str]` / `main() -> int`（`--dir` 默认、`-v`；目录不可读打 1 条计 1）。三形态文案：非对象 `<前缀>: <键> 值 <v> 不是 Cost 对象（口径 {base, per_level_above_first}，解析零 WARN 原样透传）`；缺字段 `<前缀>: <键> 缺 <字段>（口径 {base, per_level_above_first}，解析零 WARN 原样透传）`；字段非整数 `<前缀>: <键>.<字段> 值 <x> 不是整数形态（解析零 WARN，原样透传进 datapack）`。整数字段判据 = `isinstance(x, int) and not isinstance(x, bool)`。末行 `共 1 份附魔代价字段口径对账表 · N 条问题`；`-v` `已检查 <n> 份附魔 · <k> 处代价字段引用 · 字段 min_cost/max_cost · 形态 base/per_level_above_first 整数`。
- **判据来源（R130-b/c）**：形状 `{base, per_level_above_first}` 来自项目自己的 `ENCHANT-API.md:114`，**不是**对原版 codec 的断言；「缺字段」判红属项目口径，原版是否放宽标未验证。「违反形状 → 整条附魔被 codec 丢弃」的运行期后果标推定，不进验收项。
- **不核**：`weight` / `anvil_cost` / `max_level`（归 T-0124 尺与 `check_enchants.py`）、`min_cost` / `max_cost` 的**值域**（负数 / 超大 / `base > max`，D16 不设上限）、对象内未知额外键、`slots` / `supported_items` / `primary_items` / `exclusive_set` / `effects` / `id`、datapack 产物、运行期。

### 4.109 附魔代价字段形态尺验收（T-0125，R130 派，R131 验）+ 附魔 `slots` 形态尺接口冻结（T-0126）

- **T-0125 → VERIFIED（3/3）**：基线 `共 1 份附魔代价字段口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 2 份附魔 · 4 处代价字段引用 · 字段 min_cost/max_cost · 形态 base/per_level_above_first 整数`；六夹具 A~F 干净 `enchantments/` 副本逐字 EXIT=0/1/1/1/1/1（B 非对象 `8`、C `max_cost.base 25.5`、D 缺 `per_level_above_first`、E `base: "5"`、F 四条 sorted）；`wc=157`、`def check_costs`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条 EXIT=1；函数边界 15 组全过。接线 `check_all` 69→**70**（`70 个脚本 · 跑成 70 · 跳过 0 · 红 0`）。S8 零偏差不打回（首轮 C/F 不出是 S7 夹具按多行块替换、默认文件实为单行内联，见 R131-a）。
- **T-0126 接口冻结（新，S7 定死，S8 不推断）**：新文件 `check_enchant_slot_forms.py`；常量 `SLOT_KEY = "slots"`、`SUBDIR = "enchantments"`；函数 `_loads(text) -> dict|None` / `read_files(root) -> (rows, ok)`（行前缀 `enchantments/<文件名>`）/ `check_slots(rows) -> list[str]` / `main() -> int`（`--dir` 默认、`-v`；目录不可读打 1 条计 1）。三坏形态文案：非数组 `<前缀>: slots 值 <v> 不是数组（解析零 WARN 原样透传）`；空数组 `<前缀>: slots 是空数组（解析零 WARN 原样透传）`；元素坏 `<前缀>: slots 第 <i> 项 值 <x> 不是非空字符串（解析零 WARN 原样透传）`（`<i>` 1 起，多坏元素各一条）。元素判据 = `isinstance(x, str) and x.strip()`。末行 `共 1 份附魔槽位字段口径对账表 · N 条问题`；`-v` `已检查 <n> 份附魔 · <k> 处 slots 引用 · 形态 非空数组 + 元素非空字符串`。
- **判据边界（R131-c）**：**槽位枚举名不进尺**（`mainhand` / `hand` / `armor` 等 `EquipmentSlotGroup` 名项目文档未冻结全表），只判形态；枚举合法性交原版 codec，标「未验证」。运行期后果（codec 丢弃整条附魔）标推定，不进验收项。
- **不核**：枚举名、元素去重、`weight` / `anvil_cost` / `max_level`（T-0124 尺与 `check_enchants.py`）、`min_cost` / `max_cost`（T-0125 尺）、`supported_items` / `primary_items` / `exclusive_set` / `effects` / `id` / `description`、datapack 产物、运行期。

### 4.110 客户端真机具（`rt-test` gameDir）与 14 基底模型卡接口冻结（T-0127，R132）

- **客户端具（S7 独占维护，不入库）**：`E:/client/rt-test` = 独立 gameDir，`libraries` / `assets` / `versions` 为指向 `E:/client/赤物语N客户端-0.0.1/.minecraft` 的 Junction（零拷贝），`mods/` 只放被测 jar；`launch.py` 按版本 json 的 `rules` 过滤 libraries 并替换占位符后 `BootstrapLauncher --launchTarget forgeclient`，`-Xms1G -Xmx3G`。**验收客户端不复制整份 mods**（R132-a）。
- **T-0127 接口冻结（新，S7 定死，S8 不推断）**：新建 14 份 `src/main/resources/assets/redtale_project/models/item/<base>.json`，`<base>` 取 `ItemBase` 的 14 个 id（`sword`/`dagger`/`axe`/`hammer`/`spear`/`staff`/`bow`/`shield`/`helmet`/`chestplate`/`leggings`/`boots`/`ring`/`amulet`）。每份结构逐字：`{"parent": "minecraft:item/generated", "textures": {"layer0": "<贴图>"}}`，`<贴图>` 按卡面表（`minecraft:item/iron_sword` / `wooden_sword` / `iron_axe` / `mace` / `trident` / `blaze_rod` / `bow` / `shield` / `iron_helmet` / `iron_chestplate` / `iron_leggings` / `iron_boots` / `amethyst_shard` / `gold_ingot`）。
- **判据边界**：`layer0` 一律引用**原版已有贴图**作占位，**不新建 PNG**、不自引用未存在的 `redtale_project:item/*`；占位不是终态，真美术另开工单。三条机器验收：14 文件 / JSON 结构与 `layer0` 逐字 / `grep redtale_project:item/` = 0 且 `git status` 只 14 个新文件。
- **不核**：模型旋转 / 显示变换（`display` 段）、贴图内容、`ITEM-MODEL.md` 文案、客户端渲染效果（客户端复核归 S7）。

### 4.111 附魔 `slots` 形态尺验收（T-0126，R131 派，R133 验）+ D1 武器线内容卡接口冻结（T-0128）

- **T-0126 → VERIFIED（3/3）**：基线 `共 1 份附魔槽位字段口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 2 份附魔 · 2 处 slots 引用 · 形态 非空数组 + 元素非空字符串`；六夹具 A~F 干净 `enchantments/` 副本逐字 EXIT=0/1/1/1/1/1（B 字符串非数组、C 空数组、D 第 2 项 `1`、E 第 1 项 `'  '`、F 三条 sorted）；`wc=197`、`def check_slots`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条 EXIT=1；函数边界 14 组 0 fails（含 `None` 跳过、`[1,2]` 2 条、嵌套 1 条、重复不合并、`sorted`）与 shim 裸键/单引号/嵌套注释/尾逗号。接线 `check_all` 70→**71**（`71 个脚本 · 跑成 71 · 跳过 0 · 红 0`）。S8 零偏差不打回。
- **T-0128 接口冻结（新，S7 定死，S8 不推断）**：新建两份内容 JSON5 —— `items/demo_dagger.json5`（`id demo_dagger` / `base dagger` / `durability 700` / `rarity uncommon` / `rev 1` / `sockets{count:1,types:["offensive"]}` / `weapon_attributes "bettercombat:dagger"` / `stats{attack_damage 3.5, attack_speed 2.4, critical_strike_chance 0.2, critical_strike_power 0.3}`）与 `items/demo_warhammer.json5`（`id demo_warhammer` / `base hammer` / `durability 1600` / `rarity rare` / `rev 1` / `sockets{count:2,types:["offensive","any"]}` / `weapon_attributes "bettercombat:hammer"` / `stats{attack_damage 10.0, attack_speed 0.9}`）。两份均不带 `set_id` / `abilities` / `gem` 段。
- **清单登记契约**：`ConfigStore.DEFAULT_FILES` 在 `"items/gem_sapphire.json5",` 之后、`"affixes/sharp.json5",` 之前插入 1 行注释 + 2 行文件（缩进 12 空格），`git diff --stat` 必须 `3 insertions(+)`、`-0`。验收计数：`check_items` `共 14 个文件`、`check_defaults` `清单 44 条 · 磁盘 44 个`、`check_all` `71 个脚本 · 红 0`。
- **判据来源（R133-b）**：`bettercombat:dagger` / `bettercombat:hammer` 从 BetterCombat 2.4.0 jar 的 `data/bettercombat/weapon_attributes/` 现查，**不是**项目自定枚举；属性 id `critical_strike_power`（`AttributeSpecs.java:59`）与 `critical_strike_chance`（`:58`）逐字取自 80 条表。
- **不核**：运行期载入结果（归 S7 验收的测试服 `item list` / `reload`）、`attack_speed` 目标次/秒→modifier 的换算（`ItemFactory` 既有路径）、`weapon_attributes` 生成产物内容、套装 / 技能绑定（本卡刻意不挂）、真美术。

### 4.112 模型三方尺接口冻结（T-0129，R134 派）+ T-0127 打回裁定（R134）

- **T-0127 → `[BOUNCED]`（1 处，卡面缺陷，S8 零偏差）**：验收 1~3 全过；验收 4（S7 客户端复核）实测 `Unable to load model` **14→0**、`FileNotFoundException` **0**，但 `Missing textures in model redtale_project:shield#inventory` **1 条**。证伪：原版 1.21.1 客户端 jar 的 `textures/item/` 共 **605** 张、**无 `shield.png`**。裁定：根因是卡面表格常量错（S7），修法只改 `models/item/shield.json` 一行 `layer0` → `minecraft:item/turtle_scute`，其余 13 份一字不动。
- **T-0129 接口冻结（新，S7 定死，S8 不推断）**：`python check_item_models.py [--root DIR] [--jar PATH] [-v]`（脚本落 `tools/`，下文按裸名引用）；`--root` 默认 `.`，`--jar` 默认 `E:/client/赤物语N客户端-0.0.1/.minecraft/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar`。
- **常量**：`ENUM_SRC = src/main/java/com/redtale/project/items/ItemBase.java`、`MODELS_DIR = src/main/resources/assets/redtale_project/models/item`、`PARENT = minecraft:item/generated`、`TEX_ROOT = assets/minecraft/textures/`。
- **固定函数名与签名**（验收会 grep）：`bases_of(text) -> list[str]`、`jar_sprites(path) -> set[str]`、`check_model(path) -> tuple[dict | None, list[str]]`、`check(root, jar) -> tuple[int, list[str]]`、`main(argv) -> int`。基底解析一律 `re.findall(r'^\s{4}[A-Z_]+\("([a-z_]+)"', text, re.M)`，嵌套 `enum Kind` 因无 `("` 天然排除，基线 14。
- **贴图 id 归一**：jar 条目 `assets/minecraft/textures/item/iron_sword.png` → `minecraft:item/iron_sword`（去 `TEX_ROOT`、去 `.png`、首段 `/` 换 `:`），只收 `*.png`。
- **八判据文案逐字**：①`基底 'zz' 缺少模型 models/item/zz.json` ②`模型 zz.json 没有对应基底（多余文件）` ③`zz.json 不是合法 JSON` ④`zz.json 顶层键应恰为 parent/textures，实际 [...]` ⑤`zz.json parent 应为 minecraft:item/generated，实际 '...'` ⑥`zz.json textures 应恰有一个键 layer0，实际 [...]` ⑦`zz.json layer0 命名空间应为 minecraft，实际 '...'` ⑧`zz.json layer0 'minecraft:item/x' 在原版贴图里不存在`。
- **输出契约**：末行 `共 14 份基底物品模型 · 0 条问题`（有红 `· N 条问题`），EXIT 0/1；`-v` 追加 `已检查 14 个基底 · 14 份模型 · 14 处 layer0 · 原版贴图 605 张`（张数现取，2026-11-26 实测 605）。读失败三类各算 1 条、EXIT=1、不抛栈。
- **基线**：14 基底 / 14 模型 / 14 处 layer0 / 605 贴图 / 0 问题。**前置依赖**：基线 0 条要求 T-0127 的 shield 修正先落地（T-0127 号更小，按号序满足）；先跑本卡会恰好看到 1 条判据 ⑧，那是 T-0127 未修。
- **不核**：模型 `display` 变换、贴图内容（只核存在性）、原版之外命名空间贴图、生成产物 `/give` 后的渲染效果、真美术。
- **卡禁接线**：本卡不得写进 `check_all.py` 的 `TOOLS`；交付时 `check_checkall` 红 1 属设计内红（R131-b），接线 71→72 由 S7 验收后做。

### 4.113 模型卡收口（T-0127 / T-0128 均 VERIFIED，R135）+ `weapon_attributes` 外部引用尺接口冻结（T-0130，R135 派）

- **T-0127 → VERIFIED（14 份模型已合流）**：验收 1~3 逐条过（14 文件 / 14 组 `(id, layer0)` 逐字 / 自引用 0）；验收 4 因**桌面无显示器**（`Failed to find a primary monitor` / `glfwGetPrimaryMonitor failed`）不可执行，改用**离线等价判据**：原版 jar `textures/**` 3070 张、`item/` **605** 张，14 个 `layer0` **全部命中**（`MISSING layer0: []`）。构建 jar 694888 B、`models/item/` 15 条。**欠账 D-01**：桌面可用时补跑客户端，`Unable to load model` 0 且 `Missing textures in model redtale_project:` 0 才销账（R135-a）。
- **T-0128 → VERIFIED（真机）**：三条机器验收逐字过；测试服 `Done (2.410s)` 后 `redtale items` = `12 件装备内容 · 基底 14 个`（`demo_dagger · dagger · 4 条属性 · 耐久 700 · bettercombat:dagger · 孔位 1`、`demo_warhammer · hammer · 2 条属性 · 孔位 2`）；`redtale content list` = `内容 12 件 · 带 weapon_attributes 4 件`；`redtale tooltip` 逐字 `攻速 8.333 tick · 2.4 次/秒`（dagger）与 `22.222 tick · 0.9 次/秒`（warhammer），`动作 bettercombat:dagger` / `bettercombat:hammer`；`reload` 44→**48** 份零 ERROR；停服后 25567/25577 无 LISTEN。
- **T-0130 接口冻结（新，S7 定死，S8 不推断）**：`python check_weapon_attr_ref.py [--dir DIR] [--jar-dir DIR] [-v]`（脚本落 `tools/`，下文按裸名引用）。
- **常量**：`DEFAULT_DIR = src/main/resources/redtale/defaults`、`ITEMS_SUB = items`、`OWN_NS = redtale_project`、`OWN_SUB = weapon_attributes`、`BC_NS = bettercombat`、`BC_PATH = data/bettercombat/weapon_attributes/`、`DEFAULT_JAR_DIR = E:/server-test/mods`、`JAR_GLOB = *bettercombat*.jar`。**卡面不写死带中文方括号的 jar 文件名**，用通配；命中多个取字典序第一个并在 `-v` 打出文件名。
- **固定函数名与签名**（验收会 grep）：`refs_of(dir_path) -> list[tuple[str, str]]`、`bc_actions(jar_path) -> set[str]`、`check(dir_path, jar_dir) -> tuple[int, list[str]]`、`main(argv) -> int`。JSON5 解析必须复用 `from check_progress import clean_json5`（与其它尺同源）。
- **五判据文案逐字**：①`物品目录读取失败：<path>` ②`BetterCombat jar 未找到：<path>` ③`<id>: weapon_attributes 不是 namespace:path 形式（<raw>）` ④`<id>: bettercombat:<path> 在 BetterCombat 内置动作里不存在` ⑤`<id>: redtale_project:<path> 缺配置 weapon_attributes/<path>.json5`。
- **命名空间三分口径**：`bettercombat:` 对 jar 内置动作表核存在性；`redtale_project:` 对 `<--dir>/weapon_attributes/<path>.json5` 核定义文件（与运行期 `ValidateCommand` 同判据）；**其它命名空间只计数不报问题**（镜像 `ValidateCommand` 的 `external++`）。
- **输出契约**：末行 `共 9 份物品内容 · 3 处 weapon_attributes 引用 · 0 条问题`，EXIT 0/1；`-v` 追加 `已检查 9 份物品 · 3 处引用（bettercombat 3 / redtale_project 0 / 外部 0） · BetterCombat 内置动作 33 个 · jar <文件名>`。
- **基线**：9 份物品 / 3 处引用 / BetterCombat 2.4.0 **33** 个内置动作 / 0 问题；2.4.0 内**无** `greatsword`（反事实用它）。
- **不核**：动作 JSON 的 schema 与数值（原样转发，`WeaponAttributesGenerator` 也不校验）、外部命名空间 id 的真实性、生成产物内容、运行期是否真播放动画。
- **卡禁接线**：本卡不得写进 `check_all.py` 的 `TOOLS`；接线 71→72 由 S7 验收后做（届时依 T-0129/T-0130 完成顺序顺延）。

### 4.114 资源面首尺收口（T-0129 VERIFIED，R136）+ 护甲三件套内容接口冻结（T-0131，R136 派）+ 欠账 D-01 销账

- **T-0129 → VERIFIED（`check_item_models.py` 已合流、已接线）**：基线 `共 14 份基底物品模型 · 0 条问题`、`-v` `已检查 14 个基底 · 14 份模型 · 14 处 layer0 · 原版贴图 605 张`；六夹具 A~F 逐字（缺模型 / 多余文件 / parent / textures 键集 / 命名空间 / 贴图不存在）；`--jar NO_SUCH.jar` 1 条、`--root NO_SUCH` 2 条读失败。`check_all` **71→72**。这是 `assets/` 面第一次进全量门禁：**「文件在不在」之外还要核「引用的东西在不在」**（R134 的 shield 死贴图即此类）。
- **欠账 D-01 已销**：`E:/client/rt-test` 客户端真机资源重载路径上 `Unable to load model` **0**、`Missing textures in model redtale_project:` **0**、`FileNotFoundException.*redtale_project` **0**、`ERROR` **0**（日志 `E:/client/rt-test/logs/client_r136.log`）。R134 的离线等价判据被真机证实，判据本身保留为「桌面不可用时的降级口径」。
- **T-0131 内容接口冻结（新，S8 不自行改数值）**：四份 JSON5 逐字写在卡面（`items/demo_helmet` / `demo_greaves` / `demo_boots` + `sets/ashen_vow`），`ConfigStore.DEFAULT_FILES` **恰 +4 行**（3 行 items 插在 `items/demo_warhammer.json5` 之后、1 行 sets 插在 `sets/emberforged.json5` 之后，**不加注释**，以便 `git diff --numstat` 断言 `4 0`）。
- **套装口径（沿用 `emberforged`，非新决策）**：`pieces` 写**内容 id**（不是物品注册 id）；`count <= 当前件数` 的档**全部**生效、同档多项相加；件数按内容 id 去重。`ashen_vow` 三件跨 HEAD / LEGS / FEET —— 三档可达性由 `check_set_reach` 的槽位表（`helmet→HEAD` / `leggings→LEGS` / `boots→FEET`）保证。
- **物品硬约束（本轮踩到并写入卡面）**：`rev` 必须 **≥1 的整数**（`check_items` 判红文案 `rev 必须是 >=1 的整数`）；`durability` / `rarity` / `set_id` 与已在役 9 份同形。
- **M6 代码面完成度（台账纠偏）**：8 个 `EntityType` 注册 + 每类型属性表 + 自然刷怪替换**均已落地**（`RedtaleEntities.java:40-52`、`RedtaleProject.java:34-35`、`GameHooks.java:52/126`）。**「M6 代码面剩模板实体注册 / 刷怪替换」一句作废**，M6 仅剩「自然刷怪需真人在线」这条真机挂账。

### 4.115 引用面收口（T-0130 VERIFIED，R137）+ 三档套装首证（T-0131 VERIFIED）+ `set probe` 判据重写 + 成员归属尺冻结（T-0132，R137 派）

- **T-0130 → VERIFIED（`check_weapon_attr_ref.py` 已合流、已接线 72→73）**：基线计数由 `9` 变为 **12**（T-0131 同批交付 3 件护甲），引用数仍 **3** 处、BetterCombat 2.4.0 **33** 个内置动作、**0 条问题**。**计数随内容增长，不要把「9」写死进任何文档断言**；判据只看「引用 ↔ 动作表」与「自家命名空间 ↔ 定义文件」。
- **T-0131 → VERIFIED**：三档套装**首次真机可达性证据** —— `redtale set probe ashen_vow` 逐档 `✓ 0/1/2/3 件`（在档 `[1]` → `[1,2]` → `[1,2,3]`，最大生命 20.0 → 22.0 → 22.0 → **28.0**，即 tier1 `max_health 2` 与 tier3 `max_health 6` 叠加生效），`✓ 脱回 1 件`、`✓ clear`，**pass 6 / fail 0**；`emberforged` 回归 **pass 5 / fail 0**。
- **`set probe` 判据重写（S7 独占文件 `core/command/SetCommand.java`，R137 改）**：原实现把「第 2 件 = 最高档」与「最高档必给 `attack_damage`」两件事写死，**对任何 3 档以上套装必然假红**（`ashen_vow` 首次探测即 1 fail）。新判据：按 `SetSpec.Bonus.stats()` 的**声明键**现解析 `AttributeSpec`，逐档核「`count <= 件数` 的档全在位、更高的档全不在位」（`tierMismatches()`），档位循环上界取 `min(档位数, 件数)`。**今后新增套装无论几档都直接可验，不需要再改命令。**
- **`check_set_reach.py` 末行改实际份数**：原硬编码 `共 1 份套装档位可达性表`（R96 单套装时代的遗留），`ashen_vow` 落地后与实际「2 份」冲突；已改为 `%d` 取 `len(sets)`，现输出 `共 2 份套装档位可达性表 · 0 条问题`。**这是卡面与产物不同步的根治，不是口径变更。**
- **T-0132 接口冻结（新）**：`check_set_pieces_sync.py`，三判据 ①套装目录/物品目录读取失败 ②`<set>: <piece> 没有 set_id` ③`<set>: <piece> 的 set_id 是 <other>（不是 <set>）`；`pieces` 引用不存在的物品**跳过只计数**（存在性归 `check_items`）；**反方向不报**（物品有 `set_id` 但 `pieces` 未收录是 `demo_robe` 的设计现状）。基线 `共 2 份套装定义 · 5 处 pieces 引用 · 0 条问题`。
- **计件口径再确认（D 层不变）**：件数**只**由 `ContentData.setId()` 决定（`SetBonus.counts()` 不读 `pieces`）；`pieces` 只服务「槽位可达性」与「`set probe` 真穿真脱」。任何「pieces 是权威名单」的假设都是错的。
- **观察项（未派卡，记此备查）**：护甲类物品 `redtale tooltip` 目前**不打印属性行**（`demo_chestplate` 与三件新护甲同形，只显示 `套装 X 0/N`），D20 只规定武器 tooltip 口径；是否需要给非武器补属性行属**显示面待定项**，等 Aki 或 M7 真机看到实际观感再定。

### 4.117 护甲词条池收口（T-0134 VERIFIED，R140）+ 词条段名 ↔ `kind` 尺冻结（T-0135，R140 派）

- **T-0134 → VERIFIED（已合流）**：`defaults/affixes/{plated,sturdy,vital,of_the_bulwark}.json5` + `defaults/affix_pools/armor_common.json5` 五份已入库，`ConfigStore.DEFAULT_FILES` 恰 +5 行。基线：`check_defaults` **58**、`check_affix_reach -v` `12 定义 / 2 池 / 5 段`、`check_affix_pool_refs -v` `2 池 / 12 定义 / 12 引用`、`check_all` 74/74。
- **真机口径**：`armor_common.applies_to` 的四个 id（`helmet` / `chestplate` / `leggings` / `boots`）**逐个** `tooltip` 验过各出 2 条词条；`slots: {prefix 1, suffix 1, core 0}` —— 护甲不开 `core` 段（D16：`0` = 关）。**只验一件不算验完**（R140-b）。
- **池语义（新登记，此前只有代码事实没有文档）**：池的三个段名是**过滤条件**，不是标签 —— `AffixRoller.java:102-109` 按 `slots` 三段循环抽签，`:140` 用 `def.kind().equals(kind)` 过滤，**不一致直接 `continue`**（不计数、不打日志），整段候选为空后 `:107-108` `break`，该段槽位**留空**。因此「段名 = 词条 `kind`」是内容硬约束，写错只表现为「少一条词条」。
- **T-0135 接口冻结（新）**：`check_affix_kind_sync.py`，单条判据 `词条池 <pool_id> 的 <段名> 段放了 <kind> 类词条 <id>`；**不核**四类（未定义 id 归 `check_affix_pool_refs`、数值归 `check_affix_weights` / `check_affix_levels`、`slots` 与条数匹配、`kind` 自身非法归 `AffixPools` 的既有 WARN）。函数签名 `read_def_kinds` / `read_pools` / `mismatches` / `_files` / `_load` / `main` 由 S7 定死；基线 `共 1 份词条段类型对账表 · 0 条问题`、`-v` `2 池 · 12 定义 · 12 引用`。**卡禁接线**，`check_all` 74 → 75 由 S7 在 R141 验收后做。
- **内容计数纪律（复述 R137-a / R140-b）**：`check_affix_reach` / `check_affix_pool_refs` 的份数是**时点快照**，随内容增长（8→12 定义、1→2 池）。文档里凡引用这两个数字必须带轮次，禁止当常量断言。

### 4.118 词条段类型尺收口（T-0135 VERIFIED，R141）+ 武器线三基底内容冻结（T-0136，R141 派）

- **T-0135 → VERIFIED（已合流，已接线）**：`check_affix_kind_sync.py` 123 行，`check_all` 清单 **74 → 75**（75/75 红 0）。验收：六夹具逐字 EXIT 0/1/1/1/1/0（B/C/D 各 1 条、E 2 条有序、F 0 条），文案与卡面逐字一致。**接口按卡面落地，零偏差**：`_load` / `_files` / `read_def_kinds` / `read_pools` / `mismatches` / `main`。
- **R141 反事实复核（新登记）**：`mismatches()` 的排序是**文案全序**而非 `(pool, kind)` 序 —— E 夹具证明「`prefix…vital` 在 `suffix…plated` 前」只对 `armor_common` 单池成立；跨池时按池 id 字典序也是同一结果（本卡输出层按 `read_pools` 保序逐池打印、计数取全量 `sorted` 长度），两者不矛盾但**不可互换**：打印顺序 = 文件序，末行计数 = 全量。
- **14 基底的模型面已冻结**：`check_item_models` 基线 `14 基底 / 14 模型 / 14 处 layer0 / 605 张`（T-0127 / T-0129）。**新增内容物品不新建模型**，一律复用基底模型；只有「新增基底」才需要新模型，而 D17 冻结了 14 个基底，所以这条不会再变。
- **T-0136 接口冻结（新）**：三份 `items/demo_greataxe.json5` / `demo_spear.json5` / `demo_battlestaff.json5` 全文见卡面，`ConfigStore.DEFAULT_FILES` 恰 +3 行（插在 `items/demo_boots.json5` 之后）。`stats` 只许写有消费者的五键（`attack_damage` / `attack_speed` / `critical_strike_chance` / `critical_strike_power` / `physical_damage`）；`rev: 1`（`rev: 0` 会被尺判红，R136-b）。
- **武器动作白名单（现查，此后引用以此为准）**：BetterCombat 2.4.0 `data/bettercombat/weapon_attributes/` **33** 个内置动作，含 `axe` / `spear` / `staff` / `battlestaff` / `glaive` / `halberd` / `lance` / `katana` / `rapier` / `claw` / `scythe`；**不含 `shield`**（所以盾牌内容无动作可挂，见池 C85）。

### 4.119 武器三基底收口（T-0136 VERIFIED，R142）+ 附魔内容 2→5 接口冻结（T-0137，R142 派）

- **T-0136 → VERIFIED（已合流）**：`defaults/items/demo_greataxe.json5` / `demo_spear.json5` / `demo_battlestaff.json5` 三份入库，`ConfigStore.DEFAULT_FILES` 恰 +3 行。真机计数：`reload` **65 份**、`redtale items` **18 件装备内容 · 基底 14 个**、`validate` `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`（外部 `weapon_attributes` 引用 **6** 条）。**11/14 基底已有内容**（缺 `bow` / `shield` / `ring`，池 C85 待拍板）。
- **攻速三档首证（D15 + D20）**：`demo_greataxe` `23.529 tick · 0.85 次/秒`、`demo_spear` `17.391 tick · 1.15 次/秒`、`demo_battlestaff` `16.667 tick · 1.2 次/秒`，`tooltip` 同时打印 `动作 bettercombat:axe|spear|staff`。D19 的物理地板 `min_attack_delay_ticks = 1.0` 在 0.85~1.2 区间远未触及。
- **T-0137 接口冻结（新）**：三份 `defaults/enchantments/{titan_grip,heavy_impact,ember_bite}.json5` 全文见卡面，`ConfigStore.DEFAULT_FILES` 恰 +3 行（插在 `enchantments/soul_reap.json5` 之后）。三条各用一个**原版已证**的 effect 组件：`minecraft:attributes`（抄 `efficiency.json`）/ `minecraft:knockback`（抄 `knockback.json`）/ `minecraft:post_attack` + `minecraft:ignite`（抄 `fire_aspect.json`）。**不碰脚本层**（无 `redtale_project:scripted`）。
- **附魔 lang 的唯一写入口（新登记，硬约束）**：`enchantment.redtale_project.*` 归 `gen_enchant_lang.py`（`KEY_PREFIX` 常量）；键形 = `"enchantment.redtale_project." + <文件名去 .json5>`。手改 `lang/zh_cn.json` / `en_us.json` **一律算越界**：`check_lang` 只报「缺键」，不报「谁写的」，生成器下次整份重写会把手工键按合并语义留住但键序漂移。新增附魔的验收链固定为「写 JSON5 → 登记 `ConfigStore` → 跑生成器」。
- **附魔不碰攻速（D18 边界，新登记）**：附魔的 `minecraft:attributes` 组件给的是 `add_value`，与 D18 要求的 `ADD_MULTIPLIED_TOTAL` + 固定 modifier id 不是同一条路；因此**任何附魔都不得给 `attack_speed`**。本卡用 `minecraft:generic.max_health`（与 `AttributeSpecs.java:69` 逐字一致，1.21.1 仍带 `generic.` 前缀）。
- **原版附魔样张位置（此后取证以此为路径）**：`server-1.21.1-<日期>-extra.jar` 的 `data/minecraft/enchantment/*.json`（**42 份**）；引用标签 `data/minecraft/tags/item/enchantable/{armor,sharp_weapon}.json`、`data/minecraft/tags/enchantment/exclusive_set/armor.json` **均在原版 jar**，新增附魔不需要新建标签。
- **判据边界**：`check_enchant_definition_ints` / `check_enchant_cost_forms` / `check_enchant_slot_forms` / `check_enchant_exclusive` 核的是**字段形态**，核不出「组件名写错」——`EnchantmentGenerator` 对 `effects` 原样透传不校验（R142-b）。组件是否真生效属真机项，不进离线尺。

### 4.120 附魔内容 2→5 收口（T-0137 VERIFIED，R143）+ 掉落内容 1→4 接口冻结（T-0138，R143 派）

- **T-0137 → VERIFIED（已合流）**：`defaults/enchantments/{titan_grip,heavy_impact,ember_bite}.json5` 三份入库，`ConfigStore.DEFAULT_FILES` 恰 +3 行。真机计数：`reload` **68 份**、`validate` `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`、`enchant list` **6 条**（`frost_edge` 为 R24 演练落盘残留，既有口径）。**D32 数据点 2→5、`effects` 组件面 1→4 种**：`minecraft:damage`（纯数值）/ `redtale_project:scripted`（脚本化）/ `minecraft:attributes` / `minecraft:knockback` / `minecraft:post_attack` + `minecraft:ignite`。
- **附魔必须重启才可用（新登记，硬边界）**：`world/datapacks/redtale_project/data/redtale_project/enchantment/*.json` 由 `reload` 写出，但 **datapack registry 在 server start 前 baked**；同一会话 `item replace … enchantments={levels:{…}}` 报 `Failed to get element <id>`（原版附魔同语法成功，排除组件语法问题）。验收链固定为「写 JSON5 → reload 落盘 → **重启** → `/enchant` 或组件解析验证」。凡卡面写「reload 后生效」对附魔一律算错。
- **装备类附魔的运行期行为需要玩家（新登记，欠账 D-02）**：无玩家时区块不 entity-tick，`detectEquipmentUpdates` 不跑（`titan_grip II` 胸甲 → `generic.max_health` 仍 20.0）、AI 不攻击（`post_attack` 测不出）。**原版 `respiration III` 对照同为 0.0** ⇒ 离线/无玩家侧只能证「注册表可见 + datapack 序列化逐字」，行为面不进离线尺。销账条件：有玩家在线。
- **T-0138 接口冻结（新）**：`defaults/drops/{stone_footman,frost_archer,bone_summoner}.json5` 全文见卡面（各 7 行），三只怪各在末尾 `}` 前追加 **1 行** `drops: "<裸 id>",`，`ConfigStore.DEFAULT_FILES` 恰 +3 行（插在 `drops/ember_guard.json5` 之后）。掉落表 schema 抄 `drops/ember_guard.json5`：`id`（裸名）/ `xp` / `drops[]`，每条 `{ item, min, max, chance, rolls }`；`item` 写真实物品带命名空间、写内容 id 用裸名（`gem_ruby`）。
- **掉落数值上界（引用口径）**：`MAX_ROLLS=16`、`xp[0,1000000]`、`count[0,64]`，由 `check_drop_rolls` / `check_drop_values` 双向核；本卡数值全在界内，不进真机项。

### 4.121 掉落内容 1→4 收口（T-0138 VERIFIED，R144）+ 「改已有默认文件必同步 live」硬约束 + 掉落 4→6 接口冻结（T-0139，R144 派）

- **T-0138 → VERIFIED（已合流）**：`defaults/drops/{stone_footman,frost_archer,bone_summoner}.json5` 三份入库，三只怪各追加 1 行 `drops: "<裸 id>",`，`ConfigStore.DEFAULT_FILES` 恰 +3 行。真机计数：`reload` **71 份**、`drop list` **4 张表 · 11 条 · 被引用 4/4**、`validate` `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`。
- **改已有默认文件的内容卡必须手工同步 live（新登记，硬约束）**：`ConfigStore.ensureDefaults():148` 是 `Files.exists → continue`（只补缺、不覆盖）⇒ **新增文件**（三张掉落表）自动补种到 `config/redtale_project/`，**改过的旧文件**（三只 `mobs/*.json5`）永远停在旧版，`reload` 份数照涨但内容不生效。T-0138 首读 `drop list` 即因此报三张「未被引用」。**固定动作**：内容卡 VERIFIED 后，S7 逐份 `diff <live> <jar 源>`，把卡面的行同步进 live，再复跑一次 `reload` 读引用计数。live 路径 `E:/server-test/config/redtale_project/`（机器本地，S8 不得触碰）。
- **`check_drop_rolls` / `check_drop_values` 的 `--dir` 语义（新登记）**：参数是**掉落表目录本身**（`…/defaults/drops`），不是 `defaults/` 根。传根目录会把 6 份顶层配置当掉落表读，输出「6 张 · 0 处 rolls · 0 条问题」的假绿（EXIT=0 但零覆盖）；识破它的唯一读数是 `-v` 的 rolls/min/max 计数。此后所有掉落尺验收命令一律显式 `--dir src/main/resources/redtale/defaults/drops`。
- **掉落真产出的验证边界（新登记）**：掉落物**不依赖实体 tick**——`LivingEntity.die()` 里 `spawnAtLocation` 直接生成，`/kill` 可触发，故**无玩家也能验**；与 R143-a「装备属性 / 附魔行为必须有玩家」是两条不同边界。数法：`/redtale mob spawn <id> <x> <y> <z>` → `/kill @e[type=<原型>]` → `execute if entity @e[type=item]` 计数 → `data get entity @e[type=item,limit=1,sort=random]` 读件数；验完必须 `kill @e[type=item]` 清场。
- **T-0139 接口冻结（新）**：`defaults/drops/{iron_horn_charger,gale_harrier}.json5` 全文见卡面（各 9 行），两只怪各在末尾 `}` 前追加 **1 行** `drops: "<裸 id>",`，`ConfigStore.DEFAULT_FILES` 恰 +2 行（插在 `drops/bone_summoner.json5` 之后）。数值：`iron_horn_charger` `xp 9` / `leather[1,3]@0.7` / `iron_nugget[1,3]@0.5` / `gem_ruby@0.06`；`gale_harrier` `xp 6` / `feather[1,4]@0.8` / `arrow[1,3]@0.4` / `gem_sapphire@0.06`。合流后掉落线覆盖 **6/8** 只默认怪（`gloom_moth` 按 C71 书面依据永久留空）。

### 4.122 掉落内容 4→6 收口（T-0139 VERIFIED，R145）+ live 同步的第二坑（行尾）+ 技能内容 4→7 接口冻结（T-0140，R145 派）

- **T-0139 → VERIFIED（已合流）**：`defaults/drops/{iron_horn_charger,gale_harrier}.json5` 两份入库，两只怪各追加 1 行 `drops: "<裸 id>",`，`ConfigStore.DEFAULT_FILES` 恰 +2 行。真机计数：`reload` **73 份**、`drop list` **6 张表 · 17 条 · 被引用 6/6**、`validate` `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`。掉落线到此覆盖 **6/8** 只默认怪（`gloom_moth` 按 C71 书面依据永久留空）。
- **真产出第二份证据（R145-c）**：`iron_horn_charger`×2 → 4 件（`minecraft:leather` count 2 / count 1、`minecraft:iron_nugget` count 1、`gem_ruby` count 1——掉落物是 `redtale_project:amulet` 带 `content_id: gem_ruby`）；`gale_harrier`×1+4 → 6 件（`arrow` ×3、`feather` ×3）。合计 **10 件全部落在两表并集内、无外来物**；杀前 `execute if entity @e[type=item]` = `Test failed`（0 件），保证计数从零开始。
- **live 同步的第二坑：行尾必须保持 LF（新登记，硬约束）**：手工同步 live 文件时若用 Python `pathlib.write_text()`，Windows 下按平台换行写 **CRLF**，而 jar 源与 git 工作副本是 **LF** ⇒ `diff <live> <jar 源>` 退化成「全文件 24 行全不等」，肉眼判不出「只差 1 行」。固定动作：`p.write_bytes(txt.replace("\r\n","\n").encode("utf-8"))`，同步后 `diff` 必须报 `IDENTICAL`（R145-b）。**判据**：`diff` 的粒度必须能落到「只差卡面那几行」，否则说明行尾被换了，不是内容对不上。
- **`drop list` 的「被引用 N 张」是接线唯一证据（R144-b 第二次）**：本轮首读 `drop list` = 「6 张 · 被引用 **4** 张」（两份新表「未被引用」），静态与 jar 全绿 ⇒ 又是 live 漂移，不是 S8 错。**凡内容卡含「改已有默认文件」，验收链固定为：静态三条 → 构建 → 起服 `reload` 读份数 → `diff live vs jar` → 手工同步 → 复 `reload` 读引用计数 → 真产出 → 停服**。
- **T-0140 接口冻结（新）**：`defaults/skills/{frost_lance,ram_charge,grave_bind}.json5` 全文见卡面；`ConfigStore.DEFAULT_FILES` 恰 +3 行（插在 `skills/arc_bolt.json5` 之后）。三条均**不写 `mana_cost`**——`skill probe` 的施法者是 FakePlayer，法力池无铺货，写了会让 A 组直接失败。运行期判据：`/redtale skill probe <id>` 的「跑了 N 条 effect」= **3**；A/B 掉血比值 物理 **1.25** / 法术 **1.00**（`frost_lance` 是法术、另两条物理）。本卡只做内容，**不**接到 `items` / `skill_trees`（接线属下一张卡）。
- **原语覆盖现状（新登记，供后续派卡）**：16 个原语中 `skills/` 只用到 5 个（`always` / `console_log` / `damage` / `damage_aoe` / `health_below`）。T-0140 合流后覆盖 8 个；仍零内容的是 `heal` / `buff` / `dash` / `projectile` / `pull` / `message` / `grant_exp` / `chance`（池 C91 下一批优先 `heal` / `buff` / `projectile`）。

### 4.123 技能内容 7→10 接口冻结（T-0141，R146 派）+ probe 的三条运行期事实（R146）

- **T-0140 → VERIFIED（已合流）**：`defaults/skills/{frost_lance,ram_charge,grave_bind}.json5` 三份入库、`ConfigStore.DEFAULT_FILES` 恰 +3 行。真机：`reload` **76 份**、`skill list` **7 条 · 17 条 effect · 原语 8 种**；三条 `skill probe` 逐字命中（3 effect / 比值 1.00·1.25·1.25）。**日志级行为证据**（唯一可观测面，见下条）：`debuff · Cow + minecraft:slowness 100t×1`、`knockback · … · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(1.0格 Δ0.40)`、`stun · Cow 60t` 与 `stun · Cow 60t（续定，原截止已覆盖）`。
- **`skill probe` 的 id 必须加引号（硬约束，R146-a）**：`/redtale skill probe "redtale_project:frost_lance"`。该参数是 Brigadier `string()`（`readUnquotedString` 不收 `:`）；不加引号 → `Expected whitespace to end one argument`，写裸名 → 「没有技能 <id>」。两种报错都不代表配置有问题。
- **probe 木桩的实体状态一律不可观测（R146-b）**：`SkillCommand.probe` 造牛即 `setNoAi(true)`、收尾 `finally { cow.discard(); }`。凡「目标是否真被减速 / 推动 / 停 AI」的判据，只能读原语自己的 INFO 日志行：`debuff` / `buff` / `heal` / `knockback`·`pull`（共用 `shove`）/ `stun` / `projectile` / `dash` 均有；`message` / `grant_exp` / `chance` **无日志面**（选原语时优先有日志面的）。
- **`heal` 与 `damage` 同值 ⇒ probe 不打比值行（R146-d）**：`probe` 仅在 `dealtA > 0.0D` 时打印 A/B 比值；净掉血 0 时该行静默消失，属预期而非回归。此型技能的判据改为「日志里 `heal · <目标> <before> → <after>（+N，等级 L，目标 target）」的 before 值」。
- **T-0141 接口冻结（新）**：`defaults/skills/blood_mend.json5`（`damage` 9.0 → `heal` 目标受害者 `flat` 9.0）、`ember_ward.json5`（`buff` `minecraft:absorption` 200t×1 + `damage` 6.0）、`shard_volley.json5`（`projectile` `minecraft:arrow` speed 2.5 + `damage` 7.0）；`ConfigStore.DEFAULT_FILES` 恰 +3 行（插在 `skills/grave_bind.json5` 之后）。三条均**不写 `mana_cost`**；三条均带一条 `damage` 以保证 A/B 比值判据（`blood_mend` 例外，见上条）。**不**接 `items` / `skill_trees`。
- **原语覆盖现状（R146 更新）**：16 个原语中 `skills/` 已用 8 个；T-0141 合流后为 11 个；仍零内容是 `dash` / `pull` / `message` / `grant_exp` / `chance`（池 C92）。

### 4.124 技能内容 10→12 接口冻结（T-0142，R147 派）+ T-0141 收口 + 「第三方 ERROR」与「份数口径」两条

- **T-0141 → VERIFIED（已合流）**：`defaults/skills/{blood_mend,ember_ward,shard_volley}.json5` 三份入库、`ConfigStore.DEFAULT_FILES` 恰 +3 行。真机：`reload` **79 份**、`skill list` **10 条 · 26 条 effect · 原语 11 种**；三条 `skill probe` 逐字命中（3 effect / 掉血 0·6·7 / 比值 0·1.25·1.25）。日志级证据：`heal · Cow 991.00 → 1000.00（+9.00，等级 1，目标 target）`（before **991.00** 与 `1000 - 9` 吻合，是 `heal` 首次被内容点亮）、`buff · [Minecraft] + minecraft:absorption 200t×1`、`projectile · [Minecraft] → minecraft:arrow · 速度 2.50`。
- **`skill probe` 的掉血 0 是预期（R146-d 复现，硬判据）**：`blood_mend` 的 `damage 9.0` 与 `heal 9.0` 同值 ⇒ `dealtA = 0` ⇒ 比值行静默不打印。凡此类「自伤/回补型」技能，判据改读 `heal` 日志行的 **before** 值，**不得**以「比值行缺失」判 BOUNCED。
- **「本模组 ERROR」的计数口径（新登记，硬约束）**：测试服日志里**必然**有第三方 `RecipeManager` 解析错误（本轮 4 条：`simplyswords:mythicmetals_compat/…` / `brewinandchewin:fermenting/kombucha` / `simplyswords:eldritch_end/dreadtide` / `minecraft:red_dye`）。验收命令固定为 `grep -cE "RedtaleProject.*(WARN|ERROR)" console_rNNN.log` → **0**；裸 `grep -c "ERROR"` 会把别人的错误算到自己头上。
- **`check_arg_keys` 的「份数」= `skills/` + `scripts/`（新登记，派卡必算）**：基线 `12 份配置 · 31 处带 args 的原语调用` 中 12 = 10 份技能 + 2 份脚本。新增 N 份技能后为 `12+N 份`，处数按**每条带 `args` 的原语调用**加。R147 派 T-0142 时卡面首版误写成 `12 份 / 33 处`，靠**派前副本预验**（`build/skills11/`）测出真值 `14 份 / 37 处` 才改正 —— 内容卡凡涉及 `check_arg_keys` 读数，必须先跑副本。
- **T-0142 接口冻结（新）**：`defaults/skills/blink_step.json5`（`dash` `power` 1.2 / `up` 0.25 / `direction` "look" + `damage` 5.0）、`void_grasp.json5`（`damage` 7.0 + `pull` `strength` 0.6 / `radius` **0** 显式只拉受害者）；`ConfigStore.DEFAULT_FILES` 恰 +2 行（插在 `skills/shard_volley.json5` 之后）。两条均**不写 `mana_cost`**、均带一条 `damage`（比值判据）。`pull` 的缺省半径 6 分支**故意不点亮**（探针木桩周围可能残留实体，`推动 n/m` 计数不可判）。**不**接 `items` / `skill_trees`。
- **原语覆盖现状（R147 更新）**：16 个原语中 `skills/` 已用 11 个；T-0142 合流后为 13 个；仍零内容是 `message` / `grant_exp` / `chance` —— 三条**都缺运行期可观测面**（`message` 无日志、`grant_exp` 无 exp 查询命令、`chance` 需 N 次统计），转池 C93 归 S7 先补观测面。

### 4.125 物品技能绑定 1→4 接口冻结（T-0143，R148 派）+ T-0142 收口 + 获技路径 / `cast` 无准入门 / `abilities` 单条三条口径

- **T-0142 → VERIFIED（已合流）**：`defaults/skills/{blink_step,void_grasp}.json5` 两份入库、`ConfigStore.DEFAULT_FILES` 恰 +2 行。真机：`reload` **81 份**、`skill list` **12 条 · 32 条 effect · 原语 13 种**；两条 `skill probe` 逐字命中（3 effect / 掉血 5·7 / 比值 1.25·1.25）。日志级证据：`dash · [Minecraft] · look · 力度 1.20 · 上抛 0.25 · 速度 (1.200, 0.250, 0.000)`、`pull · 源 … · 圈心 … · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(1.0格 Δ0.80)`。
- **技能的玩家获技路径 = `items[].abilities` ∪ `skill_trees[].effects[unlock_skill]`（硬判据，R148-a）**：`mobs[].skills` 只算怪物 AI 路径，**不得**计入玩家可达。R148 现查并集只有 2 条（`gale_slash` 两路、`quake_slam` 一路）；`skill probe` 走 FakePlayer 直调 `cast`，**不覆盖** `ContentItem.useAbility` 的右键分支与冷却门，不能拿它证明「右键能放」。
- **`SkillEngine.cast` 无准入门（R148-b）**：`grep -c unlock core/skill/SkillEngine.java` = 0。物品绑定与技能树解锁互不依赖，挂上即可放。加准入门属玩法决策，内容卡不得假设存在。
- **`abilities` 只取第一条 + 右键优先级（R148-c）**：`ContentItem.java:63-74` 顺序 = `use`（消耗品）→ `repair`（修理）→ `abilities`；`useAbility` 取 `abilities().get(0)`。一件武器一条技能是当前引擎粒度。
- **T-0143 接口冻结（新）**：`defaults/items/{demo_dagger,demo_battlestaff,demo_greataxe}.json5` 各**两处**改动 —— `rev: 1,` → `rev: 2,`（D33：`abilities` 是定义型字段）+ `weapon_attributes` 行后插入 3 行（空行 / 注释 `// 技能（M5 · R148 / T-0143）：右键释放，只认第一条（ContentItem:73）。` / `abilities: ["redtale_project:<skill>"]`）。配对 dagger→`blink_step`、battlestaff→`shard_volley`、greataxe→`ram_charge`。**`ConfigStore` 零改动**（无新文件，份数仍 77/81）。三份都是**改已有文件** ⇒ live 同步归 S7，且必须 LF（R145-a）。
- **`rev` 升级的语义边界**：`rev` 只对**定义型字段**（`sockets` / `set_id` / `abilities`）生效，`stats` 等数值字段改动不动 `rev`（见 `docs/ITEM-UPDATE.md`）。R148 起把此条登记为卡面必写项：凡改 `items/*.json5` 的定义型字段，卡面必须写 `rev` 前后值。

### 4.126 物品技能绑定 4→6 接口冻结（T-0144，R149 派）+ T-0143 收口 + 命令名与「装载三层」两条口径

- **T-0143 → VERIFIED（已合流）**：`defaults/items/{demo_dagger,demo_battlestaff,demo_greataxe}.json5` 各两处改动入库，`abilities` 引用 **1→4**。真机：`reload` **81 份**（零新文件，份数不变是正确判据）、`redtale items` 四把武器全带 `技能 1`、`tooltip` 三份各打 `技能 1：redtale_project:{blink_step,shard_volley,ram_charge}`、三把 `rev 2`（`demo_longsword` rev 3 零回归）、`validate` 18 件/0 问题。
- **`/redtale` 子命令名以 `RedtaleCommand.register` 为准（R149-a）**：装备内容列表是 **`/redtale items`**；`/redtale item` 只有 `scan` / `upgrade` / `sweep`，**没有** `item list`。误用会得到 `Incorrect argument for command`，形似内容事故。卡面与验收脚本一律照注册表写，不沿用上一轮记忆。
- **`abilities` 的「装载层」三层 = 无玩家时的全部可验面（R149-b）**：① `redtale items` 的 `技能 N` 列（解析成功且非空）；② `tooltip` 的 `技能 1：<id>` 行；③ `rev` 生效。**第 4 层（真右键 + 冷却门）必须 `ServerPlayer`**，`ContentItem.use` 首行就挡非 `ServerPlayer`、`skill probe` 又绕开 `use()` ⇒ 仍挂欠账 **D-02** / 可选解池 **C95**。卡面不得把三层写成「右键已验证」。
- **T-0144 接口冻结（新）**：`defaults/items/{demo_spear,demo_warhammer}.json5` 各**两处**改动 —— `rev: 1,` → `rev: 2,` + `weapon_attributes` 行后插入 3 行（空行 / 注释 `// 技能（M5 · R149 / T-0144）：右键释放，只认第一条（ContentItem:73）。` / `abilities: [...]`）。配对 spear→`frost_lance`、warhammer→`grave_bind`。`ConfigStore` **零改动**、`check_defaults` 仍 77。两份现查均**无 `use` / `repair` 段** ⇒ 右键必落技能分支（R148-c 顺序）。**`demo_robe` 与四件已 VERIFIED 武器不得触碰**（前者是白板化边界验收件）。
- **护甲/法器未定（C96）**：`ContentItem` 顺序使防具挂 `abilities` 技术上可行，但「防具能否当施法入口」是玩法决策（D 级），本库不放行；需要时由 Aki 拍板后另开卡。

### 4.127 刷怪规则 1→3 接口冻结（T-0145，R150 派）+ T-0144 收口 + 「右键第 4 层」口径改写（推翻 4.126 的第二条）

- **T-0144 → VERIFIED（已合流）**：`defaults/items/{demo_spear,demo_warhammer}.json5` 各两处改动入库，`abilities` 引用 **4→6**。真机：`reload` **仍 81 份**（零新文件）、两件 `技能 1 · rev 2`、`tooltip` 打 `技能 1：redtale_project:{frost_lance,grave_bind}`、`validate` 18 件/0 问题、RedtaleProject WARN/ERROR 0。
- **【改写 §4.126 第二条】右键第 4 层不需要玩家（R150-a）**：`/redtale skill use "<内容id>"`（R30 落地的 K7 探针）让 FakePlayer 持真实内容物品走 `ItemStack#use` 全链；**NeoForge 的 `FakePlayer` 是 `ServerPlayer` 子类**，`ContentItem#use` 首行的 `instanceof ServerPlayer` 门照样通过。R150 实测六把武器 **6/6**：A 组 `CONSUME` + 木桩掉血 + 剩余冷却 = 定义值、B 组 `FAIL` 掉血 0、C 组无 `abilities` 的 `gem_ruby` `PASS` 冷却 0、D 组 `cooldown_reduction +0.5` 减半。⇒ **M5 出口「右键释放」四层全部有真机证据，D-02 不再包含此项**，池 `C95` 判为重复收口。
  - 口径：判「某层只能等玩家」之前，先 `grep -n 'literal("' src/main/java/com/redtale/project/core/command/*.java` 与 `grep -rn "FakePlayer"` 找现成探针，**包括历史轮次留下的**。
- **T-0145 接口冻结（新）**：`defaults/spawn_rules/overworld_stray_archer.json5`（`match: ["minecraft:stray"]` → `frost_archer`，`chance 0.35`、`priority 90`、`per_chunk_cap 1`、条件 `world/light≤7/night/outside`）与 `defaults/spawn_rules/overworld_witch_caster.json5`（`match: ["minecraft:witch"]` → `ash_caster`，`chance 0.5`、`priority 90`、`per_chunk_cap 1`、条件 `world/light≤7`）。`ConfigStore` 在 `"spawn_rules/overworld_night_elite.json5"` 行后 **+4 行**（2 注释 + 2 清单），`check_defaults` 77→**79**。
  - **`match` 不得与已有规则重叠（R150-c）**：`overworld_night_elite` 已占 `zombie`/`husk`；同条件下重叠会让两条 `priority` 抢同一只原版怪，现象是「一半概率不换」而 `spawn list` 全绿。派卡前先求 `grep -h "match:" spawn_rules/*.json5` 的并集。
  - **条件不得比原版生成条件更严**：`stray` 贴原版（夜间/亮度/露天）；`witch` 原版能在地下生成，只卡 `world` + `light`，加 `time: night` 会变成只在夜里生效的死规则。
- **刷怪覆盖现状（C97）**：8 只模板怪里 T-0145 后 3 只有自然入口（`ember_guard` / `frost_archer` / `ash_caster`），剩 5 只（`stone_footman` / `bone_summoner` / `iron_horn_charger` / `gale_harrier` / `gloom_moth`）。自然刷怪真命中仍需玩家靠近才跑 `NaturalSpawner`，该层挂 D-02，**卡面不得写成「已在世界刷出」**。

### 4.128 刷怪规则 3→5 接口冻结（T-0146，R151 派）+ T-0145 收口 + `spawn replace probe` 读数口径

- **T-0145 → VERIFIED（已合流）**：`defaults/spawn_rules/{overworld_stray_archer,overworld_witch_caster}.json5` 两份新文件入库，规则 **1→3**。真机：`reload` **81→83 份**（新文件由 `ensureDefaults` 启动期补种，无需手工同步 live）、`spawn list` **3 条 · 引用怪物 3 只**、`spawn check` 引用完整、`validate` 零回归、RedtaleProject WARN/ERROR 0。
- **`spawn replace probe` 的真签名与三态读数（R151-b/c）**：`/redtale spawn replace probe <entity: ResourceLocation> <pos: BlockPos>`（`SpawnCommand.java:55-57`），**漏 `pos` 报 `Unknown or incomplete command`**，形似命令不存在。输出为「每条规则一行」：`match 不符` / `条件不满足` / `可达 · 概率 X · 区块现存 N`。**判「规则生效」必须双向**：目标实体上 `可达` + 无关实体上 `match 不符`；只报 `可达` 可能只是 `match` 写成了 `*`。probe 是 **dry-run 评估，不生成实体**。
- **条件门要用坐标 + 时间逼（R151-d）**：同一实体在 `0 100 0 · midnight` 可达、`0 70 0` 不满足 ⇒ 证明 `outside` / `light` / `time` 三维真在算。验完把时间还原 `day`。
- **T-0146 接口冻结（新）**：`defaults/spawn_rules/overworld_skeleton_summoner.json5`（`match: ["minecraft:skeleton"]` → `bone_summoner`，`chance 0.3`、`priority 80`、`per_chunk_cap 1`、条件 `world / light≤7 / night / outside`）与 `defaults/spawn_rules/overworld_goat_charger.json5`（`match: ["minecraft:goat"]` → `iron_horn_charger`，`chance 0.4`、`priority 80`、`per_chunk_cap 1`、条件 `world / light≥7`，**不卡 `time`**）。`ConfigStore` 在 `"spawn_rules/overworld_witch_caster.json5"` 行后 **+4 行**（2 注释 + 2 清单），`check_defaults` 79→**81**。
  - **`priority` 分层**：`night_elite` 100 > `stray_archer`/`witch_caster` 90 > 新两条 80。`match` 零重叠时优先级不参与判定，分层只为将来放宽 `match` 时排序语义稳定。
  - **CREATURE 类别路径未验（欠账）**：`goat` 属 CREATURE（非 MONSTER），`SpawnReplacer` 挂的是 `MobSpawnEvent.PositionCheck`（`SpawnReplacer.java:148`），该事件对任意 `Mob` 的 NATURAL 生成都会触发，但**本轮未取到真机证据** ⇒ 下轮 `probe` + 自然刷怪若不走该路径，`goat` 规则会被记为死配置并改 `match`。
- **尺修正（对账网第 62 例，R151-a）**：`tools/check_spawn_conditions.py:140` 的汇总行是字面量「共 1 份」，与 `-v` 的「已检查 N 份」自相矛盾；已改 `{len(rules)}`。全仓 47 处同型文案多为「一张聚合表」，**不批量改**；判据一律以 `-v` 为准。
- **T-0146 验收结项（R152）**：`spawn_rules/` **5 份**、`spawn list` 5 条、probe 逐条可达。R151 留的「CREATURE 类别是否走 `MobSpawnEvent.PositionCheck`」欠账**已从字节码关闭**：`NaturalSpawner.spawnCategoryForPosition` → `isValidPositionForMob` → `EventHooks.checkSpawnPosition`（`isValidPositionForMob` 的 `offset 44`）→ `MobSpawnEvent.PositionCheck`；`spawnCategoryForPosition` 首参是 `MobCategory`、`SPAWNING_CATEGORIES` 只滤 `MISC` ⇒ `goat` 规则有效。**`SpawnReplacer.onPositionCheck` 的钩子位置与语义不变**，本卡零 Java 改动。
- **T-0147 接口冻结（新）**：`defaults/drops/ash_caster.json5`（`id: "ash_caster"` / `xp: 8` / 3 条：`minecraft:blaze_powder` 1-2 @0.5r1、`minecraft:coal` 1-3 @0.7r1、`gem_ruby` 1-1 @0.1r1；**内容 id 裸名**、原版物品全名）与 `mobs/ash_caster.json5` 末尾 **+1 行** `drops: "ash_caster",`（位置：`skills` 数组收尾之后、对象收尾之前，与 `stone_footman` / `bone_summoner` 一致）。`ConfigStore` 在 `"drops/gale_harrier.json5",` 后 **+1 行**，`check_defaults` 81→**82**、`drops/` **6→7 张**。
  - **`xp` 口径**：取该怪 `level` 值（8），现役区间 5~12 —— 掉落表的 `xp` 是白值、加在原版经验上（`MobDrops`，R41 已验），本卡不改该逻辑。

### 4.130 掉落 7/7 收口（T-0147 合流）+ 武器词条池 3→6 基底接口冻结（T-0148，R153 派）

- **T-0147 → VERIFIED（已合流）**：`defaults/drops/ash_caster.json5`（`xp: 8` / 3 条：`minecraft:blaze_powder` 1-2 @0.5r1、`minecraft:coal` 1-3 @0.7r1、`gem_ruby` 1-1 @0.1r1）+ `mobs/ash_caster.json5` 的 `drops: "ash_caster",` + `ConfigStore` 清单 1 行入库，`drops/` **7 张**、接线怪 **7/7**（`gloom_moth` 按 C71 留空不算缺口）、`check_defaults` **82**。真机 `reload` **85→86 份**、`drop list` **7 张全被引用**。
- **真产出口径（R153-d）**：判据一律用 `execute as @e[type=item] run data get entity @s Item` **逐件打印**（能读 `id` / `count` / `components`），`execute if entity` 只作零基线。裸名内容 id（`gem_ruby`）掉落时是**我们自己的基底物品 + `redtale_project:content` 组件**（`{id: "redtale_project:amulet", components: {"redtale_project:content": {content_id: "gem_ruby"}}}`），**不是**掉了个同名原版物 —— 该分支本轮首次有真机证据。概率条目按期望值配样本量（18 只 × 2.25 = 40.5，实测 41）。
- **live 同步补丁（R153-a）**：`diff live vs 源` 出现**多于卡面那几行**的差异时，先判是否为历史遗留写漂移（`ensureDefaults` 只补缺不覆盖）。本轮 `mobs/ash_caster.json5` 除 `drops:` 外还缺 R39 的两行注释，属老账；处置 = 整文件按 LF 写、复 `diff` `IDENTICAL`、把漂移行记进台账，**不打回 S8**。
- **T-0148 接口冻结（新）**：
  - `defaults/affix_pools/sword_common.json5` 的 `applies_to` **整行替换**为 `["redtale_project:sword", "redtale_project:axe", "redtale_project:dagger", "redtale_project:hammer", "redtale_project:spear", "redtale_project:staff"]`（numstat `1	1`）。语义依据：三条武器词条（`sharp` / `heavy` / `keen` / `executioner` / `of_the_bear` / `of_the_hunt` / `of_ruin` / `runed`）全为**基底无关数值**，扩容无冲突；`check_affix_reach` 的「5 个有效槽位段」**改前改后都不变**（它数池内段数、不数基底），**不许为它改尺**。
  - `tools/` 下新建 `check_weapon_affix_pool.py`（≤140 行，只读、零接线）：`--dir` / `-v` 两个参数；武器定义 = `items/*.json5` 里 `weapon_attributes` **非空**者；命中 = 某池 `applies_to` 含 `redtale_project:<base>` / `<base>` / `*`；`-v` 逐件打 `  {id} {base} · 池 {pool}`；问题行 `  {id} {base}: 基底 {base} 未命中任何词条池（现有池：…）`；末行**必须**是 `共 {n} 件武器 · {hit} 命中词条池 · {len(problems)} 条问题`；EXIT 0/1。解析用 `from check_progress import clean_json5`（本机**无** `json5` 模块）。
  - `tools/check_all.py` 在 `"check_affix_kind_sync.py",` 后 **+1 行**，脚本数 **75→76**。
  - **尺必须自证**：对未改 `applies_to` 的 `defaults` 副本跑，必须报 `共 6 件武器 · 3 命中词条池 · 3 条问题`（`demo_battlestaff` / `demo_spear` / `demo_warhammer`），EXIT=1。只报绿不报红的尺不算验收。
- **词条覆盖面现状（C100）**：6 件带 `weapon_attributes` 的武器里 `staff` / `spear` / `hammer` 三件在本卡之前**摇不出任何词条**（`AffixRoller.poolFor` 返回 `null`、零 WARN）。`amulet` 基底（`demo_stew` / `gem_ruby` / `gem_sapphire`）**不是装备**，不进武器尺、也不加池。

### 4.131 词条池 6/6 收口（T-0148 合流）+ 附魔一档 5→9 接口冻结（T-0149，R154 派）

- **T-0148 → VERIFIED（已合流）**：`affix_pools/sword_common.json5` 的 `applies_to` 6 基底、`check_weapon_affix_pool.py` 95 行入库、`check_all` **76**。真机 `reload` **86 份**、`/redtale tooltip` 三把原零池武器（staff / spear / hammer）**全部摇出「词条 3」**、`validate` 18 件 / 问题 0 ⇒ 词条池基底覆盖面 **6/6 收口**（护甲 4 基底早已在 `armor_common` 内；`amulet` 基底非装备，不进尺）。
- **尺自证口径（R154）**：凡「补覆盖面」类的尺（`check_weapon_affix_pool` 一类）必须在**改前副本**上报红才算验收。本轮反证读数 `6 件 · 3 命中 · 3 条问题` EXIT=1，三条逐字点名三个基底 —— 这一步不可省，否则尺可能是「照着改后结果写死的」。
- **tooltip 口径（R154-a）**：`/redtale tooltip <content>` 每次都 `ItemFactory.build` → `rollAffixes(content, random)`（`ItemFactory.java:104-147`「生成时机 = 掉落时」）⇒ **词条是现摇的**。tooltip 只能证明「基底命中池且能摇出词条」，不能证明「某件已发放物品的词条」；验存量物品必须 `data get` 读该实体 `components`。
- **T-0149 接口冻结（新）**：`defaults/enchantments/` 新增 4 份（`supreme_protection` 30 行 / `supreme_efficiency` 25 / `supreme_unbreaking` 50 / `multishot_plus` 34，全文在卡面，行数须逐字相等），`ConfigStore` 在 `"enchantments/ember_bite.json5",` 后 **+4 行**，`check_defaults` 82→**86**、`enchantments/` **5→9**，`check_enchants` 从 `共 5 个文件` → `共 9 个文件`。
  - 组件面（`D32` 数据点）：新增 `minecraft:damage_protection` / `minecraft:item_damage` / `minecraft:projectile_count` / `minecraft:projectile_spread` 四个，仓库内 `effects` 组件种类 **5→8**（既有 `damage` / `attributes` / `knockback` / `post_attack`+`ignite` / `scripted`）。
  - **内部结构来源**：必须照抄原版数据包本体（`E:/client/rt-test/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar` 的 `data/minecraft/enchantment/{protection,efficiency,unbreaking,multishot}.json`）。`ENCHANT-API.md` §1 F3 只给组件**名**，`damage_protection` 的 `damage_source_properties` 条件、`item_damage` 的护甲/非护甲双分支、`projectile_count`+`projectile_spread` 的配对关系都只有原版文件能定。
  - **`MINING_EFFICIENCY` 属性 id**：`minecraft:player.mining_efficiency`（原版 efficiency.json 实证，与 ENCHANT-API §1 F7 一致）。
  - **派前已真机预验**（R154-b）：四条在测试服重启后全部被原版 `/enchant` 命中（`supreme_unbreaking III` / `supreme_protection III` / `supreme_efficiency IV` / `multishot_plus 1`），`data get` 回读 `{"minecraft:enchantments":{levels:{"redtale_project:supreme_efficiency":4}}}` ⇒ S8 拿到的卡面形态已被运行时证明有效。
- **新增附魔必须重启（R154-c，复现 R21-c）**：附魔是**启动期 datapack registry**。`/redtale reload` 在同一次调用里重生成 datapack 并触发重载，注册表快照已定 ⇒ 日志 `TagLoader Couldn't load tag minecraft:in_enchanting_table ... missing references: redtale_project:supreme_*`、命令面 `Can't find element 'X' of type 'minecraft:enchantment'`；**再补一次原版 `/reload` 仍失败**（本轮两次 reload 同报），重启后 0 条报错。⇒ 凡「新增附魔 / 新增 datapack registry 条目」的验收，起服命令写**重启**，不写 reload；改已有附魔的数值才走热更。
- **datapack 孤儿不清（C102）**：配置删掉后 `world/datapacks/redtale_project/data/redtale_project/enchantment/*.json` 仍在磁盘、注册表照旧生效（`frost_edge` 自 R24 起一直在，`enchant list` 因此长期比配置多 1 条）。`check_enchants --datapack` 对「仅磁盘有」只打 `[提示]`、不改退出码 ⇒ 目前靠人工口径（`enchant list` 条数 = 配置条数 + 1）判读。

### 4.132 附魔一档 9/9 收口（T-0149 合流）+ 附魔一档 9→13 接口冻结（T-0150，R155 派）

- **T-0149 收口（合流）**：`defaults/enchantments/` **5→9**；`ConfigStore` 在 `"enchantments/ember_bite.json5",` 后 +4 行；`check_defaults` 82→**86**、`check_enchants` `共 5 个文件` → `共 9 个文件`；lang 96→100 键由 `gen_enchant_lang.py` 生成。真机（**重启 1 次**）：`enchant list` **10 条 = 9 内容 + `frost_edge` 残留**、`reload` **86→90 份**、原版 `/enchant` 四条各命中一次并 `data get` 回读 `{levels:{"redtale_project:xxx":N}}`。四条接口细节（`damage_protection` 条件 / `item_damage` 双分支 / `projectile_count`+`projectile_spread` 配对 / `mining_efficiency` 属性 id）继续有效。
- **T-0150 接口冻结（新）**：`defaults/enchantments/` 新增 4 份（`endless_quiver` **30 行** / `deep_pierce` **26** / `master_angler` **34** / `super_mending` **26**，全文在卡面，行数须逐字相等），`ConfigStore` 在 `"enchantments/multishot_plus.json5",` 后 **+4 行**，`check_defaults` 86→**90**、`enchantments/` **9→13**、lang 100→**104** 键。
  - 组件面（`D32` 数据点）：新增 `minecraft:ammo_use` / `minecraft:projectile_piercing` / `minecraft:fishing_time_reduction` / `minecraft:fishing_luck_bonus` / `minecraft:repair_with_xp` 五个，仓库内 `effects` 组件种类 **8→13**。
  - **内部结构来源**：逐字照抄原版数据包本体（`E:/client/rt-test/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar` 的 `data/minecraft/enchantment/{infinity,piercing,lure,luck_of_the_sea,mending}.json`）。四处易错点：`ammo_use` 带 `match_tool: minecraft:arrow` 条件（原版 infinity 原文，别删）；`projectile_piercing` 是 `add` + `linear(1.0,1.0)`；钓鱼是**两个独立组件**、原版分属两条附魔；`repair_with_xp` 的效果类型是 `multiply` + `factor`（不是 `add`）。
  - **互斥 tag 现查**：`#minecraft:exclusive_set/bow` = `[infinity, mending]`、`#minecraft:exclusive_set/crossbow` = `[multishot, piercing]`。`endless_quiver` 挂 bow、`deep_pierce` 挂 crossbow（与 `multishot_plus` 三选一）；`master_angler` / `super_mending` 不写 `exclusive_set`（原版 `lure`/`luck_of_the_sea`/`mending` 都没有）。
  - **派前已真机预验**（R154-b 续）：四份在 live 重启两次后全部被原版 `/enchant` 命中（`endless_quiver 1` / `deep_pierce IV` / `master_angler III` / `super_mending 1`），`data get` 逐条回读，`TagLoader` 0 条 ⇒ 卡面形态已被运行时证明有效。
- **新增附魔首启的两类错（R155-a，R154-c 的完整形态）**：新增附魔的那一启日志必现 `TagLoader Couldn't load tag minecraft:in_enchanting_table ... missing references` + `ItemStack Tried to load invalid item: 'Failed to get element redtale_project:<新>`，因为 `ConfigStore` 补种与 datapack 生成发生在**注册表快照之后**。**第二次启动 0 条才是判据**；这两类错不是内容事故，是启动顺序的必然。
- **`/enchant` 只吃主手（R155-b）**：护甲/副手附魔必须先 `item replace entity <target> weapon.mainhand with <物品>` 换手，否则报 `<物品> cannot support that enchantment` —— 形似「附魔没注册」，实际是槽位不对。验注册表一律用原版 `/enchant`；`redtale enchant list` 读的是配置面。
- **`reload` 份数是新增内容的第二证据（R155-c）**：四份新默认文件 ⇒ `redtale reload` **86→90**。反方向不成立：删配置时 reload 只打「删除 N 条」，`world/datapacks/.../enchantment/*.json` 孤儿不会自动删（C102 的具体形态）。
- **预验清场顺序（R155-d）**：删 config → `redtale reload`（以删后配置重建 datapack 与 tags，`in_enchanting_table.json` 引用数回 9）→ 停服 → 再删 datapack 孤儿。顺序反了会让下一轮验收继承数组假红（R154 未重写 tags 即留了 4 条悬空引用）。
- **一档再往上的阻塞（C103）**：`mob_experience` / `block_experience` / `armor_effectiveness` / `smash_damage_per_fallen_block` 四项**原版数据包无样张**（42 份里 0 命中），需先 `javap` 读 codec；`crossbow_charge_time` 有样张但会与原版 `quick_charge` 叠出负充能时长 ⇒ 需 Aki 定钳制口径或加互斥 tag（加 tag = 改生成器）。⇒ 一档停在 13 条不影响 D32 验收。

### 4.133 附魔一档 13/13 收口（T-0150 合流）+ `effects` 组件名白名单接口冻结（T-0151，R156 派）

- **T-0150 收口（合流）**：`defaults/enchantments/` **9→13**；`ConfigStore` 在 `"enchantments/multishot_plus.json5",` 后 +4 行；`check_defaults` 86→**90**、`check_enchants` `共 9 个文件` → `共 13 个文件`；lang 100→**104** 键（`gen_enchant_lang.py`）。真机（**2 启 2 停**）：第 2 启后 `reload` **90→94 份**、`enchant list` **14 条 = 13 + `frost_edge` 残留**、原版 `/enchant` 四条各命中一次并 `data get` 回读 `endless_quiver 1` / `deep_pierce 4` / `master_angler 3` / `super_mending 1`（显示名走 lang 键：`Endless Quiver` / `Deep Pierce` / `Master Angler` / `Super Mending`）。组件面数据点：`effects` 组件种类 **8→13**，仓库内 **13 个 distinct 组件 / 15 处引用**。
- **`effects` 组件白名单（T-0151 接口冻结，新）**：`enchantments/*.json5` 的 `effects` 键必须是 `EnchantmentEffectComponents` 的 **30 个**之一（不带前缀的名字表见 `docs/ENCHANT-API.md` §1 F3 与 T-0151 卡面）。新尺 `tools/` 下新建 `check_enchant_effects.py`，读数 `共 13 份附魔 · 15 处组件引用 · 0 条问题`；`check_all` **76→77**。三条判据（effects 是对象 / 组件名 ∈ 白名单 / 组件值是非空 list 且每项含 `effect.type`）为唯一口径；`effect.type` 的**值域不核**（无权威表）。
- **组件名写错 = 整条附魔静默不注册（R156-a，本轮真机新证据）**：`EnchantmentGenerator.java:146-153` 对 `effects` 原样透传、只核 `max_level`/`weight`/`anvil_cost` 的数字形态；`check_enchants.py:110-131` 只从 effects 里捞 `scripted` 的 script 引用。把组件键写成 `"minecraft:damage_typo"` 后：生成器照抄进 `world/datapacks/.../enchantment/<id>.json`、**启动日志 0 条 WARN/0 条 ERROR 且全文不提该 id**、`redtale enchant list` 照旧列出（配置面）、原版 `/enchant` 报 `Can't find element ... of type 'minecraft:enchantment'`。⇒ 判「附魔在不在」只有 `/enchant` 一条真判据；`enchant list` 是配置面（R155-b 的延伸）。
- **首启两类错不是必然（R156-b，修正 R155-a 的强表述）**：T-0150 的第 1 启 **零** `TagLoader` / **零** invalid item（配置 9→13、datapack 10→14 均正常补种），同启 `/enchant` 仍报 `Can't find element` ⇒ **「要重启」是必然，「首启必刷两类错」取决于补种与 tags 重写的先后**。判据统一为「重启后 `/enchant` 命中」，不把「首启有没有报错」当判据。
- **临时验件清场的三步（R156-c）**：① 删 `config/.../enchantments/<临时>.json5` → ② `redtale reload`（重建 datapack 与 tags）→ ③ 停服后手删 `world/datapacks/redtale_project/data/redtale_project/enchantment/<临时>.json`（孤儿不自清，R155-c）。本轮 `t156_typo` 按此清场，目录回 **13 配置 / 14 产物**。

### 4.134 附魔 `effects` 的**形态家族表**（改写 §4.133 判据③，T-0151 裁定 A+）+ 四项「无样张」组件真机转正（T-0152，R157）

- **【改写 §4.133 第三条判据】**「组件值必须是非空 list、每项含 `effect.type`」只对 **23 个** `List<ConditionalEffect<…>>` / `List<TargetedConditionalEffect<…>>` 组件成立。`javap -p` 解 `server-1.21.1-…-srg.jar` 的 `EnchantmentEffectComponents`，30 个字段按泛型分五族（唯一口径，`tools/` 下新建 `check_enchant_effects.py` 照抄）：
  | 族 | 组件 | 值形态 |
  |---|---|---|
  | 默认（23 项） | 其余全部 | 非空 list；每项 dict；`effect.type` 非空且含 `:` |
  | `_ATTR` | `attributes` | 非空 list；每项 dict；`attribute` / `id` 非空含 `:`；`operation` ∈ `add_value` / `add_multiplied_base` / `add_multiplied_total`；`amount` 存在（内部不核） |
  | `_VALUE_OBJ` | `crossbow_charge_time`、`trident_spin_attack_strength` | **单对象**（不是 list）：`type` 非空含 `:` + `value` 存在 |
  | `_SOUNDS` | `crossbow_charging_sounds` | 非空 list；每项 `{start, end}`（`mid` 可选） |
  | `_SOUND_IDS` | `trident_sound` | 非空 list of 音效 id 字符串 |
  | `_UNIT` | `prevent_equipment_drop`、`prevent_armor_change` | 空对象 `{}` |
- **新增判据④**：组件名不在白名单 → 只报「未知组件」并 `continue`，不再跑形态（一次错误只报一条）。读数：干净面 **13 份 / 15 处 / 13 种 / 0 条**。
- **四项「无样张」组件转正（C103 结项）**：`mob_experience` / `block_experience` / `armor_effectiveness` / `smash_damage_per_fallen_block` 全属默认族，与在役 `minecraft:damage` 同形；`javap EnchantmentHelper` 有 `processMobExperience` / `processBlockExperience` / `modifyArmorEffectiveness` / `modifyFallBasedDamage` 四个消费者；R157 真机单组件探针 **4/4** 命中（`/enchant … redtale_project:t157<a|b|c|d> 1` 全 `Applied`）。
- **生成与注册分两启（R157-b，复证 R154-c）**：新附魔配置首次上 live 的那个启动只负责把产物写进 `world/datapacks/…`（`enchant list` 立刻可见，是配置面）；**注册表同启已定**，`/enchant` 报 `Can't find element` 属预期；**第二启**才真正注册。验收口径因此固定为「第二启后 `/enchant` 命中」，与「首启有没有报错」无关。
- **T-0152 接口（新）**：`defaults/enchantments/` **13→17**，四份 `deep_delve` / `hunter_insight` / `plated_core` / `meteor_fall`；`ConfigStore` 在 `"enchantments/super_mending.json5",` 后 **+4 行**（`git diff --numstat` = `4 0`）；lang 由 `gen_enchant_lang.py` 生成 **104→108** 键。`check_defaults` 期望 **94·94·0**、`check_enchant_effects` 期望 **17 份 / 19 处 / 17 种 / 0 条**。

### 4.135 附魔一档 17/17 收口（T-0152 合流）+ `effects` 家族尺上线（T-0151 VERIFIED）+ 技能树第二条接口冻结（T-0153，R158）

- **T-0152 收口（合流）**：`defaults/enchantments/` **13→17**（`deep_delve` / `hunter_insight` / `plated_core` / `meteor_fall`）；`ConfigStore` 在 `"enchantments/super_mending.json5",` 后 **+4 行**（numstat `4 0`）；lang 104→**108** 键（`gen_enchant_lang.py` 生成，跑两遍零 diff）。`check_defaults` **94·94·0**；`check_enchant_effects` **17 份 / 19 处 / 17 种 / 0 条**（新增 4 个 distinct 组件：`block_experience` / `mob_experience` / `armor_effectiveness` / `smash_damage_per_fallen_block`）。真机（**2 启 2 停**）：第 2 启 `enchant list` **18 条 = 17 + `frost_edge`**，原版 `/enchant` 四条全命中（`deep_delve III` / `hunter_insight I` / `plated_core I` / `meteor_fall I`）；**反向控制**：`meteor_fall` 对 `minecraft:stick` 报 `cannot support that enchantment` ⇒ `#minecraft:enchantable/mace` 标签门在生效（R158-d）。
- **`effects` 家族尺上线（T-0151 VERIFIED）**：`tools/check_enchant_effects.py` **191 行**、`check_all` **76→77**。读数末行固定 `共 <份> 份附魔 · <处> 处组件引用 · <n> 条问题`，`-v` 多一行 `已检查 <份> 份 · 组件 <k> 种：<升序>`；判据 = §4.134 的六族形态表 + 判据④（未知组件只报一条 `continue`）。反事实已固化为卡内自证：`damage_typo` 恰 1 条、`add_value_typo` 恰 1 条、缺目录 1 条且无 traceback。
- **技能树第二条接口冻结（T-0153，新）**：`defaults/skill_trees/mage_arcane.json5`（`id: mage_arcane`、`classes: ["mage"]`、`max_points: 36`、**16 个节点**：`root` + 4 条属性枝 + 9 条 `unlock_skill` + 2 条中间属性节点）+ `defaults/jobs/mage.json5`（`id: redtale_project:mage`、`max_level 60`、`geometric base 85 growth 1.09`、属性 `magical_damage 0.01` / `mana_regeneration 0.5`、`exp_sources ["kill","primitive"]`）。`ConfigStore` 两处锚点各 **+1 行**（`"jobs/warrior.json5",` 后、`"skill_trees/warrior_vanguard.json5",` 后）。节点 schema 不变（`cost` / `requires` / `pos` / `effects[type ∈ attribute|unlock_skill|passive]`）；`unlock_skill` 目标 = 在役 9 条技能（`ram_charge` 不在此树，留战士树扩枝）。
- **树面读数（派单时点）**：`check_trees` **`共 2 个文件 · 0 条问题`**、`check_tree_reach -v` **`已检查 2 棵树 · 26 个节点 · 0 个不可达`**；`unlock_skill` 节点 **2→11**、职业 **2→3**、`check_defaults` 期望 **96·96·0**。

### 4.136 词条 `stats` 尺上线（T-0155 VERIFIED）+ 四份顶层配置「多余键」白名单冻结（T-0156，R161 派）

- **`stats` 尺（T-0155 合流）**：`tools/` 下 `check_affix_stats.py` **136 行**、`check_all` **77→78**。读数末行固定 `共 <份> 份词条定义 · <处> 处 stats 键 · <种> 种属性 · <n> 条问题`，`-v` 多一行 `已检查 <份> 份词条定义 · 曲线对象 <k> 处`；判据 = `stats` 非空对象 / 键经 `normalize` 命中 80 表 / 值两形态（有限数字 或 曲线对象，子键只许 `base|per_item_level|spread|max_spread`）。基线 **12 份 / 14 处 / 11 种 / 0 条**（`11 种`为归一后去重：`max_health` 与 `minecraft:generic.max_health` 合流）。反事实已固化：属性键 typo / 曲线子键 typo / 值形态错 各恰 1 条 EXIT=1。
- **四份顶层配置键白名单（T-0156 冻结，接口面）**：`check_config_knobs.py` 只核「**多写了键**」这一个方向（缺键/类型/数值域仍归 `check_numeric`，不重复）：

  | 文件 | 允许的顶层键 | 数 |
  |---|---|---|
  | `attack_speed.json5` | `haste_attack_speed_per_level` / `effect_attack_speed` / `soft_cap` / `min_attack_delay_ticks` | 4 |
  | `crit.json5` | `enabled` / `chance_attribute` / `power_attribute` / `apply_to_vanilla_crit` / `force_on_roll` / `max_chance` | 6 |
  | `progression.json5` | `mob_exp_multiplier` | 1 |
  | `damage.json5` | `caps` / `sanity` / `multiplier` | 3 |
  | `damage.caps` | `percentCap` / `condCap` / `condCount` / `damageCap` | 4 |
  | `damage.sanity` | `negativeGuard` / `hardCeiling` / `logThreshold` / `logSampleRate` | 4 |

  基线 **`共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题`**；`-v` 首行 `已检查 4 份配置 · attack_speed 4 / crit 6 / progression 1 / damage 3`。
- **明确划走（防第二份真相）**：`damage.multiplier` 的子键不归本尺 —— `damage_types` / `percent_attributes` / `category_attributes` / `conditional_attributes` 分别由 `check_damage_whitelist` / `check_category_types` / `check_damage_types` / `check_arg_keys` 负责。
- **为什么必须做这个方向**：`CritRules.parse`（`core/damage/CritRules.java:33-45`）与 `AttackSpeedRules` / `ProgressSpec` 同为「`obj.get(<键名>)` + fallback」形状，键名 typo 只回默认、`warnings` 零条 ⇒ 只能靠键名白名单型尺兜住。新增/改名任一顶层键时，**必须同步本表 + `check_numeric` 的 `AS_KEYS`/`CRIT_KEYS`**，否则 `check_all` 会红（这是有意的锁步）。

### 4.137 四份顶层配置「多余键」尺上线（T-0156 VERIFIED）+ 附魔定义顶层键白名单冻结（T-0157，R162 派）

- **`check_config_knobs.py`（T-0156 合流）**：125 行、`check_all` **78→79**。读数末行固定 `共 <份> 份配置 · <处> 个顶层键 · <处> 个嵌套键 · <n> 条问题`，`-v` 多一行 `已检查 <份> 份配置 · attack_speed <a> / crit <c> / progression <p> / damage <d>`（按各文件**实测**顶层键数打印）；判据 = 白名单表（§4.136）+ 判据④（目录不可读 / 单份解析失败各恰 1 条、不抛栈、其余份继续核）。基线 **4 份 / 14 顶层 / 8 嵌套 / 0 条**。反事实已固化：顶层 typo / 顶层多余 / `caps` 多余 各恰 1 条，末行 `14·8·1` / `15·8·1` / `14·9·1`。
- **附魔定义顶层键白名单（T-0157 冻结，接口面）**：`enchantments/*.json5` 的顶层键只许下列 13 个（来源 = **读取点**，不是数据样本；7 个尺各管形态，本尺只核「多写」）：

  | 键 | 消费点 | 当前 17 份使用 |
  |---|---|---|
  | `id` | `EnchantmentGenerator.resolveId:185-205` | 17 |
  | `description` / `description_en` | `tools/gen_enchant_lang.py`（lang 值） | 17 / 17 |
  | `max_level` / `weight` / `anvil_cost` | `PASS_THROUGH` 前 3 项（`numericKey:172-174` 校验数字） | 17 / 17 / 17 |
  | `slots` / `supported_items` / `primary_items` | `PASS_THROUGH` 原样透传（`supported_items` 另有必填校验 `:129-141`） | 17 / 17 / **0** |
  | `min_cost` / `max_cost` / `exclusive_set` / `effects` | `PASS_THROUGH` 原样透传 | 17 / 17 / 10 / 17 |

  基线 **`共 17 份附魔定义 · 197 处顶层键 · 12 种 · 0 条问题`**；`-v` 首行 `已检查 17 份附魔定义 · 白名单 13 键`（13 是常量，`种` 才是实测去重数）。
- **明确划走（防第二份真相）**：`effects` **内部**不归本尺 —— 组件名归 `check_enchant_effects`（§4.134 六族形态表），`scripted.args` 归 `check_enchant_args_sync`；「缺键」也不归本尺（`check_enchants` 管 required 面）。
- **为什么必须做这个方向**：`EnchantmentGenerator.convert():112-170` 只读 `id` + `supported_items` + `PASS_THROUGH` 10 键，**其余键不读不校验不告警**。`exclusive_set:` 写成 `exclusive:` → 附魔静默失去互斥（玩法面）；`slots:` 写成 `slot:` → datapack 无 `slots`，注册成功但任何物品都附不上（观测面最难查：`enchant list` 列得出、`/enchant` 命得中，就是穿不上）。新增/改名任一顶层键时，**必须同步本表 + `EnchantmentGenerator.PASS_THROUGH`**（两侧锁步，否则 `check_all` 会红）。

### 4.138 物品定义顶层键白名单冻结（T-0158，R163 派）

- **`items/*.json5` 的顶层键只许下列 16 个**（来源 = **读取点**，不是数据样本；四类旧尺各管值域/引用/形态，本尺只核「多写」）：

  | 键 | 消费点 | 当前 15 份使用 |
  |---|---|---|
  | `id` / `base` / `durability` / `rarity` / `rev` | `ItemContent.parse` 直接读取（`:83` / `:94` / `:101` / `:107` / `:136`） | 15 / 15 / 13 / 15 / 12 |
  | `name` / `weapon_attributes` / `strip_vanilla_effects` | `:162` / `:163` / `:164`（`bool`，**当前零使用**，留给 M4 附魔层） | 15 / 6 / **0** |
  | `stats` | `:114`（属性键由 `check_items._stats` 核，本尺不核内部） | 11 |
  | `set_id` / `abilities` | `:157` / `:173`（引用存在性归 `check_items`） | 6 / 6 |
  | `sockets` / `gem` | `SocketSpec.parseLayout:48` / `parseGem:65` | 6 / 2 |
  | `use` / `consume` / `repair` | `ConsumableSpec:38,160` / `RepairSpec:36` | 1 / 1 / 1 |

  基线 **`共 15 份物品定义 · 125 处顶层键 · 15 种 · 0 条问题`**；`-v` 首行 `已检查 15 份物品定义 · 白名单 16 键`（16 是常量，`种` = 实测去重 15，少的就是零使用的 `strip_vanilla_effects`）。
- **明确划走（防第二份真相）**：`stats` 属性键归 `check_items._stats`、`sockets` 形态归 `check_items` + `check_equipment_slots`、`use.*` 归 `check_use_args` + `check_use_script`、`gem.*` 归 `check_gem_types`、`repair.*` 归 `check_repair_active`；「缺键」也不归本尺（`check_items` 管 required 面）。
- **为什么必须做这个方向**：`ItemContent.parse` 逐键 `root.get(<键名>)` + `return fallback`，`str():240` / `bool():248` / `num():257` 的告警分支**只覆盖「键在但类型不对」，缺键零告警**。后果按玩法面排序：`rve:` → `rev` 恒 0 ⇒ **存量物品升级链静默断开**（`ITEM-UPDATE.md`）；`durabilty:` → 静默用 `base.defaultDurability()`；`setid:` → 物品静默不属于任何套装（`SetBonus.counts()` 按 `setId` 计件）；`weapon_attribute:` → 回落 BetterCombat 默认动作（D15 失守）；`socket:` → 静默无孔。新增/改名任一顶层键时，**必须同步本表 + `check_item_keys.TOP_KEYS`**（锁步，否则 `check_all` 会红）。

### 4.139 怪物定义顶层键白名单冻结（T-0159，R164 派）

- **`mobs/*.json5` 的顶层键只许下列 10 个**（来源 = **读取点**，不是数据样本；`check_mobs` 一类旧尺各管值域/整数/下界/引用，本尺只核「多写」）：

  | 键 | 消费点（`mobs/MobSpec.java`） | 当前 8 份使用 |
  |---|---|---|
  | `id` / `name` / `base` | `id():89` / `name():98` / `base():106` | 8 / 8 / 8 |
  | `scale` / `level` | `scale():115`（缺省 1.0）/ `level():124`（缺省 1） | 8 / 8 |
  | `undead` / `drops` | `undead():136`（缺省 false）/ `drops():150`（缺省 ""） | **1** / 7 |
  | `attributes` / `equipment` / `skills` | `attributes():157` / `equipment():166` / `skills():186` | 8 / 7 / 7 |

  基线 **`共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题`**；`-v` 首行 `已检查 8 份怪物定义 · 白名单 10 键`（10 是常量；本卡 `种` 恰也 10，因为 10 个键全部有人用 —— 别把两者耦合）。
- **明确划走（防第二份真相）**：`attributes` 属性键归 `check_mobs` + `check_numeric`（80 条表）、`equipment[slot]` 双向归 `check_mob_equipment`、`skills[]` 内部归 `check_mob_skills` + `check_mob_skill_chance`、`drops` 表内部归 `check_drops*`；`drops/` 与 `spawn_rules/` 两个**子目录**不归本尺；「缺键」也不归本尺（`check_mobs` 管 required 面）。
- **为什么必须做这个方向**：`MobSpec` 的 10 个取值方法全是 `root.get(<键名>)`，**`e == null` 直接 `return` 默认值且零 WARN**（告警分支只覆盖「键在但类型不对」）。后果按玩法面排序：`undeadd:` → 原型不掉进 `#minecraft:undead`（`MobEntityTags`）⇒ `undead_damage` 条件乘区对整只怪失效；`equipments:` → `MobSpawner.applyEquipment` 拿到 null、怪物**光手出生**（其 `skips` 全仓无人读，C34 同一条静默链的上游）；`skill:` → 无技能；`scal:` → D4 体积回 1.0；`drop:` → 回原版掉落。反例（不算静默但仍在白名单内）：`base()` 有 WARN + 跳过整条。新增/改名任一顶层键时，**必须同步本表 + `check_mob_keys.TOP_KEYS`**（锁步，否则 `check_all` 会红）。

### 4.140 怪物顶层键尺上线（T-0159 VERIFIED）+ 词条定义顶层键白名单冻结（T-0160，R165 派）

- T-0159 收口：`check_mob_keys.py` 74 行，基线 `共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题`，反事实三组 `71·11·1` / `70·11·1` / `70·10·1`（C 组**汇总数字与基线全同、仅问题数 +1**，R164-a 判据首次独立复现），`check_all` **82/82**。
- **`affixes/*.json5` 的顶层键只许下列 6 个**（来源 = **读取点**，不是数据样本；六把旧词条尺各管 `kind` / `item_level` 截断 / 池引用 / 等级可达 / `stats` 内键 / 权重截断，本尺只核「多写」）：

  | 键 | 消费点（`items/AffixPools.java` `parseDefs`） | 当前 12 份使用 |
  |---|---|---|
  | `id` | `resolveId():141`（缺则回落**文件名**） | 12 |
  | `kind` | `:64`（不在 prefix/suffix/core ⇒ WARN + 跳过整条） | 12 |
  | `weight` | `:72`（缺省 **100**） | 12 |
  | `item_level` | `:69`（`level == null` ⇒ min 1 / max 60） | 12 |
  | `exclusive_group` | `:73`（缺省 `""` ⇒ `AffixRoller:149` 同组互斥失效） | 12 |
  | `stats` | `:73`（缺则词条零属性） | 12 |

  基线 **`共 12 份词条定义 · 72 处顶层键 · 6 种 · 0 条问题`**；`-v` 首行 `已检查 12 份词条定义 · 白名单 6 键`（6 是常量；本面 12 份同构、6 键各出现 12 次 ⇒ `种` 恰也 6，别耦合，R164-c）。
- **明确划走（防第二份真相）**：`item_level.min|max` 归 `check_affix_levels`、`stats` 属性键与曲线子键归 `check_affix_stats`、`kind` ↔ 池段名归 `check_affix_kind_sync`；`affix_pools/` **不归本尺**（池的顶层键是**动态段名**，语义不同）；「缺键」也不归本尺。
- **为什么必须做这个方向**：五个取值助手 `string()` / `integer()` / `object()` / `stats()` 全是 `parent.get(键名)` + `e == null` **直接 `return fallback`、零 WARN**（告警分支只覆盖「键在但类型不对」）。后果按玩法面排序：`exclusivegroup:` → 同组互斥静默失效（同装可同摇 `vital` 与 `of_the_bear`）；`stat:` → 词条零属性、物品照发；`wieght:` → 权重静默回 100；`item_levl:` → min 1 / max 60；`idd:` → id 回落文件名 ⇒ `affix_pools` 全部按 id 的引用变 `deadEntries`。新增/改名任一顶层键时，**必须同步本表 + `check_affix_keys.TOP_KEYS`**（锁步，否则 `check_all` 会红）。

### 4.141 词条定义顶层键尺上线（T-0160 VERIFIED）+ 掉落表两级键白名单冻结（T-0161，R166 派）

- **冻结**：`tools/` 下 `check_drop_keys.py` 的两组白名单常量（**来源只能是 `mobs/DropSpec.java` 的读取点**，不是数据样本，R162-c）：

  | 键 | 级别 | 消费点（`DropSpec.java`） | 当前用量 |
  |---|---|---|---|
  | `id` | 顶层 | `id():50`（缺失/非字符串 ⇒ 整表跳过 + WARN） | 7/7 份 |
  | `xp` | 顶层 | `xp():59` → `integer(root.get("xp"), 0, …)`（**缺键静默 0**） | 7/7 份 |
  | `drops` | 顶层 | `drops():65`（缺失 ⇒ 空表 + WARN） | 7/7 份 |
  | `item` | 条目 | `entry():81`（缺失/非法 id ⇒ 跳过该项 + WARN） | 20/20 条目 |
  | `min` | 条目 | `entry():86` → `integer(item.get("min"), 1, …)`（**缺键静默 1**） | 20/20 |
  | `max` | 条目 | `entry():87-88`（缺键按 `min`） | 20/20 |
  | `chance` | 条目 | `chance():95-96`（**缺键静默 1.0**） | 20/20 |
  | `rolls` | 条目 | `entry():91` → `integer(item.get("rolls"), 1, …)`（**缺键静默 1**） | 20/20 |

  基线 **`共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 0 条问题`**；`-v` 首行 `已检查 7 份掉落表 · 白名单 顶层 3 键 / 条目 5 键`（两个数字都是**常量**；本面顶层 `种` 恰 3、条目 `种` 恰 5 ⇒ 第三次同型耦合幻觉，R164-c / R165-c / R166）。
- **两级分开计数（R166-a）**：顶层与条目的 `处`/`种` **不得合并成一个汇总数**；合并后「哪一类键被改」在汇总行上不可读，反事实期望值只能靠总数反推。
- **明确划走（防第二份真相）**：`rolls` 上界归 `check_drop_rolls`、`xp`/`min`/`max` 绝对边界归 `check_drop_values`、`item` 引用存在性归 `check_mobs`、`mobs[].drops` 的引用解析归 `check_mobs`；本尺**只管键名集合**（多余键），不管缺键、不管值域、不管嵌套更深层（本面无更深层）。
- **为什么必须做这个方向**：`integer(JsonElement e, …)`（`:104-111`）与 `chance()`（`:94-96`）在 **`e == null` 时直接返回缺省值、零 WARN**，告警分支只覆盖「键在但类型不对」⇒ `chanc:` 让稀有宝石 6% 变**必掉**、`minn:`/`maxx:` 件数回 1、`roll:` 掷骰回 1、`xpp:` 经验回 0。`drops` / `item` 两个键的 typo **有** WARN，但因「语义全丢」（整表变空 / 整条被跳过）仍必须入表。
- 新增/改名任一键时：**同步本表 + `check_drop_keys.TOP_KEYS` / `ENTRY_KEYS` 与 `DropSpec` 读取点**（三处锁步，否则 `check_all` 会红或漏检）。

### 4.142 掉落表两级键尺上线（T-0161 VERIFIED）+ 套装定义两级键白名单冻结（T-0162，R167 派）

- **T-0161 收口**：`check_drop_keys.py` 94 行，基线 `共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 0 条问题`，反事实 `22·4` / `100·6` / `100·5`+20 条（C 组全库 20 处改名，**汇总与基线一字不差**），`check_all` **84/84**、`git status` 恰 3 条；判据④四边界逐条复验（缺目录 1 条无栈 / 坏档**整份退出** `17 条目/85 处` / 顶层非对象 `18 条目/90 处` / `drops[]` 非对象**计数不变**）。
- **`sets/*.json5` 的两级键只许下列 7 个**（来源 = **读取点**，不是数据样本；两把在役套装尺只管 `pieces`↔`set_id` 归属与档位可达，本尺只核「多写」）：

  | 键 | 级别 | 消费点（`items/SetSpec.java`，`stats` 走 `AffixPools`） | 当前用量 |
  |---|---|---|---|
  | `id` | 顶层 | `resolveId():81`（缺键回落**文件名**） | 2/2 份 |
  | `name` | 顶层 | `name():92`（缺省 = id） | 2/2 份 |
  | `pieces` | 顶层 | `pieces():104`（**`e == null` 静默空表、零 WARN**；`check_set_pieces_sync` 对空表 vacuous true ⇒ 两把尺全绿） | 2/2 份 |
  | `bonuses` | 顶层 | `bonuses():134`（**`e == null` 静默空表、零 WARN** ⇒ 整套装零加成、`activeBonuses` 恒空） | 2/2 份 |
  | `count` | 加成档 | `count():160`（缺键 WARN「已跳过该档」，但整档丢失 ⇒ 仍入表） | 5/5 档 |
  | `name` | 加成档 | `name():152` → `:92`（缺键 `return ""`、**零 WARN**） | **2/5 档**（不均） |
  | `stats` | 加成档 | `AffixPools.object(root,"stats",…)`（`:171-173` `e == null` ⇒ `return null`、**零 WARN** ⇒ `stats()` 返回空 Map ⇒ 该档零属性） | 5/5 档 |

  基线 **`共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题`**；`-v` 首行 `已检查 2 份套装定义 · 白名单 顶层 4 键 / 加成 3 键`（两个数字都是**常量**；本面顶层 `种` 恰 4、加成 `种` 恰 3 ⇒ **首次两级同时**撞上耦合幻觉，R164-c / R167-c）。
- **明确划走（防第二份真相）**：`pieces` ↔ 物品 `set_id` 归属归 `check_set_pieces_sync`、档位件数可达归 `check_set_reach`、`stats` 里的属性键归 `check_items` 的 `_stats()`、`items/*.json5` 的 `set_id` 归 `check_items`；「缺键」也不归本尺。
- **为什么必须做这个方向**：`SetSpec` 是**全仓唯一没有「未知键」分支的 L1 解析器**（兄弟 `SkillTreeSpec.java:45,53` 有，`MobSpec`/`DropSpec`/`AffixPools`/`EnchantmentGenerator` 也都各有归口），而它的四个顶层取值点全部 `e == null` 直接返默认值、零 WARN。按玩法面排序：`bonuse:` ⇒ 一整条套装线静默失效（D1「套装全做」的落点）；`peices:` ⇒ `pieces` 空表 + `check_set_pieces_sync` vacuous true（**两把尺同时放行**）；`stat:` ⇒ 该档零属性；`nmae:` ⇒ 档位显示名空。`count:` 的 typo 有 WARN 但整档丢失，仍入表（R162-c 第四次复用）。
- 新增/改名任一键时：**同步本表 + `check_set_keys.TOP_KEYS` / `BONUS_KEYS` 与 `SetSpec` 读取点**（三处锁步，否则 `check_all` 会红或漏检）。

### 4.143 等级/职业两级键白名单冻结（T-0163，R168 派）+ 套装键尺上线（T-0162 VERIFIED）+ 家族口径 `份` 含坏档（R168-a）

- **T-0162 收口**：`check_set_keys.py` 94 行，基线 `共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题`，反事实 `9·5` / `12·4` / `8·4`+`12·3`+5 条，`check_all` **85/85**、`git status` 恰 3 条；判据④四边界逐条复验（缺目录无栈 / 坏档该份键·档不计 / 顶层数组 / `bonuses[]` 非对象**计数不变**）。
- **家族统一口径（R168-a，此后所有 `check_*_keys` 一致）**：`份` = **扫描到的文件数（含解析失败）**；「整份不计」只作用于**键/档（曲线）数据**。`处` = 逐键求和，`种` = 该级去重键种类数，`条` = 问题条数（每键一条、不合并）。两级汇总**分级计数、不合并 `种`**。
- **`levels/*.json5` + `jobs/*.json5` 的两级键只许下列 10 个**（来源 = **读取点** `core/progression/ProgressSpec.java`，不是数据样本；三把在役尺 `check_progress`（schema+属性键）/ `check_progress_base`（`curve.base` 夹顶）/ `check_professions`（**只扫 `professions/`**）都不核「多写」）：

  | 键 | 级别 | 消费点（`ProgressSpec.java`） | 当前用量 |
  |---|---|---|---|
  | `id` | 顶层 | `:35-39`（缺/无冒号 WARN 并跳过整条） | 4/4 份 |
  | `name` | 顶层 | `:45-51`（**`el == null` 静默回落 `defName` = id 冒号后半段、零 WARN**） | 4/4 份 |
  | `max_level` | 顶层 | `:52-64`（**`el == null` 静默回落 `job ? 50 : 100`、零 WARN** ⇒ 职业 typo 直接落 50） | 4/4 份 |
  | `curve` | 顶层 | `:65-67`（缺/非对象**有** WARN，仍入表：白名单来源是读取点，R162-c） | 4/4 份 |
  | `attributes` | 顶层 | `:81-97`（**`ae == null` 整块静默跳过、零 WARN** ⇒ 升级不涨任何属性） | 4/4 份 |
  | `exp_sources` | 顶层 | `:99-101`（**`se == null` 静默回落 `[kill]`、零 WARN**；**只在 `if (job)` 里生效** ⇒ `levels/` 无此键） | **3/4 份**（`levels/main` 无） |
  | `mode` | curve | `:70-72`（未知值**有** WARN，回落 geometric） | 4/4 条曲线 |
  | `base` | curve | `num():73` → `:125-127`（**`el == null` 直接 `return fallback` 100.0、零 WARN**） | 4/4 条 |
  | `growth` | curve | `num():74`（同上，fallback 1.12；`geometric` 专用） | **3/4 条** |
  | `exponent` | curve | `num():75`（同上，fallback 1.5；`polynomial` 专用） | **1/4 条**（只有 `jobs/miner`） |

  基线 **`共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题`**；`-v` 首行 `已检查 4 份等级/职业定义 · 白名单 顶层 6 键 / 曲线 4 键`（两个数字都是**常量**；本面顶层实测 `种` 恰 6、曲线实测 `种` 恰 4 ⇒ **第二次两级同时**撞上耦合幻觉 R164-c / R167-c / R168-c，但 `exponent` 只 1/4 份用 ⇒ 相等是巧合）。
- **明确划走（防第二份真相）**：`curve.base` 超硬顶夹顶归 `check_progress_base`、`max_level` 上界与 `attributes` 属性键合法性归 `check_progress`、`exp_sources` 取值集合由 `ProgressSpec:110-112` 自己 WARN、`id` 重复/格式归 `check_progress`、`jobs/` 与 `skills_trees.classes` 对齐归 `check_trees`；「缺键」不归本尺。
- 新增/改名任一键时：**同步本表 + `check_level_keys.TOP_KEYS` / `CURVE_KEYS` 与 `ProgressSpec` 读取点**（三处锁步，否则 `check_all` 会红或漏检）。

### 4.144 等级/职业键尺上线（T-0163 VERIFIED）+ `affix_pools` 两级键白名单冻结（T-0164，R169 派）+ 「未知键」族收口宣告

- **T-0163 收口**：`check_level_keys.py` 109 行，基线 `共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题`，反事实 `24·7` / `12·5` / `23·6`+`12·4`+4 条，`check_all` **86/86**、`git status` 恰 3 条；判据④四边界逐条复验（`levels` 缺失、坏档 `份` 含而键不计、顶层数组、`curve` 非对象只跳该曲线）。
- **「未知键」族面普查结论（R169-a，此后新增内容面必须过这张表）**：`defaults/` 14 子目录 + 6 根文件，**唯一真静默面 = `affix_pools/`**（唯一没有未知键分支的解析器是 `AffixPools`，`grep -c "未知"` = 0）；`skill_trees` 已在 `SkillTreeSpec.java:45,53` 对顶层与节点都 WARN，**不列缺口**。其它面各有尺（见 §4.133~§4.143）。**做完 T-0164 后本族收口，下一族换方向**（候选：C108 二档附魔 / C102 datapack 孤儿 / C90 config drift）。
- **`affix_pools/*.json5` 的两级键只许下列 9 个**（来源 = **读取点** `items/AffixPools.java#parsePools:83-120`，不是数据样本）：

  | 键 | 级别 | 消费点 | 当前用量 | 缺失时行为 |
  |---|---|---|---|---|
  | `id` | 顶层 | `resolveId`（文件名回落），`**有 WARN**` | 2/2 份 | 回落文件名（合法形态） |
  | `applies_to` | 顶层 | `strings(root,"applies_to")` `:117` → `:181-183`（非数组有 WARN，**缺键无 WARN**） | 2/2 份 | 空表 ⇒ `poolFor` **永不命中任何基底** |
  | `slots` | 顶层 | `object(root,"slots")` `:112` → `:171-177`（**缺键无 WARN**、非对象有 WARN） | 2/2 份 | null ⇒ 三段槽位全 0 ⇒ **整池零词条** |
  | `prefix` / `suffix` | 顶层 | `object(root,kind)` `:100`（`KINDS:46`，缺键返回 null + `continue`、**零 WARN**） | 各 2/2 份 | 该段零候选 ⇒ `pick` 返 null、外层 `break`、槽位留空 |
  | `core` | 顶层 | 同上 | **1/2 份**（`armor_common` 无此段、`slots.core: 0`） | 同上 |
  | `slots.prefix` / `slots.suffix` | slots | `integer(slots, …)` `:114-116`（**缺键直返 0、零 WARN**） | 各 2/2 份 | 该段 0 槽 ⇒ 该段一件不摇 |
  | `slots.core` | slots | 同上 | 2/2 份 | 同上（`armor_common` 显式 `core: 0`） |

  基线 **`共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题`**；`-v` 首行 `已检查 2 份词条池 · 白名单 顶层 6 键 / slots 3 键`（两个数字都是**常量**；本面顶层实测 `种` 恰 6、`slots` 实测 `种` 恰 3 ⇒ **第三次两级同时**耦合幻觉 R164-c / R167-c / R168-c；且顶层 `core` 只 1/2 份用 ⇒ 相等是巧合，R168-c）。
- **明确划走（防第二份真相）**：段内词条 id 的存在性归 `check_affix_pool_refs`；`slots` 数值域/可达性归 `check_affix_reach`；`applies_to` 的基底合法性归 `check_weapon_affix_pool` / `check_items`；`slots` 段名与词条 `kind` 一致性归 `check_affix_pool_refs`（T-0135）；「缺键」不归本尺。
- 新增/改名任一键时：**同步本表 + `check_affix_pool_keys.POOL_KEYS` / `SLOT_KEYS` 与 `AffixPools.KINDS` / 读取点**（三处锁步，否则 `check_all` 会红或漏检）。

### 4.145 词条池两级键尺上线（T-0164 VERIFIED）+ 「未知键」族九面收口确认 + `/redtale config drift` 观测面接口冻结（T-0165，R170 派）

- **T-0164 收口**：`check_affix_pool_keys.py` 93 行，基线 `共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题`，反事实 `12·7` / `slots 6·4` / `11·6`+`6·3`+2 条（C 组汇总与基线一字不差），`check_all` **87/87**、`git status` 恰 3 条；判据④四边界逐条复验（缺目录 1 条无栈、坏档 `份` 含而键不计、顶层数组、`slots` 非对象时顶层照计、`slots` 3 处）。
- **「未知键」族收口确认（九面 / 十张卡 / `check_all` 78→87）**：四份顶层配置（T-0156）、`enchantments`（T-0157）、`items`（T-0158）、`mobs`（T-0159）、`affixes`（T-0160）、`drops`（T-0161，两级）、`sets`（T-0162，两级）、`levels`+`jobs`（T-0163，两级）、`affix_pools`（T-0164，两级）+ 词条 `stats`（T-0155）。**此后任何新增内容面必须先过 R169-a 三列普查表**，无静默面才算收口；`skill_trees` 由 `SkillTreeSpec.java:45,53` 原生 WARN 覆盖，不立离线尺。
- **`/redtale config drift` 接口冻结（T-0165，读 T-0164 的坑别重犯）**：

  | 项 | 冻结值 |
  |---|---|
  | 类 | `core/command/ConfigDriftCommand.java`（≤200 行，纯只读：不写盘、不 `reload`、不碰 `DEFAULT_FILES`） |
  | 签名 | `public static LiteralArgumentBuilder<CommandSourceStack> node()`；`public static String text(int same, int total, List<String> drifted, List<String> liveOnly)` |
  | 挂载 | `RedtaleCommand.java` **只加 1 行** `.then(ConfigDriftCommand.node())`（`display` 之后） |
  | live 根 | `RedtaleCore.get().config().root()`（**不要**自拼 `FMLPaths`） |
  | jar 对照 | `ConfigDriftCommand.class.getResourceAsStream("/redtale/defaults/" + rel)`，null = 「仅 live 有」 |
  | 比较口径 | 两边 UTF-8 全字节 → **先 `\r\n`→`\n` 归一** → `Arrays.equals`；**禁** mtime / 大小（R170-a / R170-b） |
  | 返回值 | `drifted.size()`（干净面 0） |
  | 输出 | `[redtale] 配置漂移：一致 <s> · 内容不同 <d> · 仅 live 有 <k>（live 共 <t> 份）` + 两行清单（各最多 8 个，超出折 `…等 N 份`），字典序 |
  | 基线（2026-12-06 实测） | live 100 / jar 96 / 归一后 **88 · 8 · 4**；raw 比 **9**（含 1 份纯 EOL 假红） |
  | 滞后 8 份 | `attack_speed.json5`、`damage.json5`、`drops/ember_guard.json5`、`enchantments/soul_reap.json5`、`enchantments/super_sharpness.json5`、`items/demo_chestplate.json5`、`items/demo_robe.json5`、`mobs/ember_guard.json5` |
  | 仅 live 有 4 份 | `items/probe_hungry.json5`、`items/t_test_sword.json5`、`items/t_upg_sword.json5`、`weapon_attributes/test_sword.json5`（R159-a 残留） |

- **不归本命令**：不做同步/覆盖（可写出口是 C120，等 Aki 拍语义，默认 A = 只列清单不写盘）；不判「内容是否合法」（各面已有尺）；不读 `E:/server-test/**` 之外的绝对路径（正式服那次只能 Aki 亲手跑）；不进 `check_all`（`check_all` 一律离线，C82 同理）。
- **改口径时的锁步点**：改 `ConfigStore` 的默认目录/资源前缀，必须同步本命令的 `/redtale/defaults/` 常量；改 `ensureDefaults` 的「只补缺不覆盖」语义，本命令的基线读数（88/8/4）随之失效，需重测并更新本表。

### 4.146 `/redtale config drift` 真机收口（T-0165 VERIFIED）+ `/redtale datapack enchant` 接口冻结（T-0166，R171 派）

- **T-0165 收口**：`ConfigDriftCommand.java` 102 行、单主类 + `$Scan`，`RedtaleCommand.java` 挂 1 行。构建 EXIT=0 / jar 732483 B / 主类精确 1；形态 6 项全中；真机首跑逐字 `[redtale] 配置漂移：一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）` + 8 名点满 + 4 名，**返回值经 `execute store result score` 读出 = 8**；反事实 `crit.json5` 加 `// drift probe`（不重启）→ `87 · 9 · 4` / 返回 **9**，还原后退回 `88 · 8 · 4` / **8**。
- **返回值断言手段冻结（R171-a，此后「返回 N」型验收统一照此）**：
  ```
  scoreboard objectives add rtdrift dummy
  scoreboard players set #rt rtdrift 0
  execute store result score #rt rtdrift run redtale config drift
  scoreboard players get #rt rtdrift
  scoreboard objectives remove rtdrift        # 收尾必做
  ```
- **`/redtale datapack enchant` 接口冻结（T-0166）**：

  | 项 | 冻结值 |
  |---|---|
  | 类 | `core/command/DatapackDriftCommand.java`（≤200 行，纯只读：不写、不删、不 `reload`） |
  | 签名 | `public static LiteralArgumentBuilder<CommandSourceStack> node()`；`public static String text(int produced, int configured, List<String> orphan, List<String> missing)` |
  | 挂载 | `RedtaleCommand.java` **只加 1 行** `.then(DatapackDriftCommand.node())`（`config drift` 之后） |
  | 产物根 | `src.getServer().getWorldPath(LevelResource.DATAPACK_DIR).resolve("redtale_project/data/redtale_project/enchantment")`（照抄 `EnchantListCommand.java:56`） |
  | 配置根 | `RedtaleCore.get().config().root().resolve("enchantments")` |
  | 取键 | 文件名去扩展名（产物 `.json`、配置 `.json5`）；**不解析 JSON5、不读 `id` 字段**（R171-c；`id`↔文件名不一致归 C121） |
  | 比较口径 | 两层**只扫本层不递归**；`orphan = 产物 − 配置`、`missing = 配置 − 产物`，各自字典序 |
  | 返回值 | `orphan.size() + missing.size()`（干净面 0） |
  | 输出 | `[redtale] 附魔产物对账：产物 <p> · 配置 <c> · 仅产物有 <o> · 仅配置有 <m>` + 两行清单（各最多 8 个，超出折 `…等 N 份`）；目录缺失 → 恰 1 行 + 返回 0 |
  | 基线（2026-12-06 06:4x 实测） | 产物 **18** / 配置 **17** / 仅产物有 **1**（`frost_edge`）/ 仅配置有 **0** / 返回 **1** |
  | 反事实 | live 加 `enchantments/zz_probe.json5`（**不重启不 reload**）→ `18 · 18 · 1 · 1` + `  仅配置有：zz_probe`、返回 **2**；删文件退回 `18 · 17 · 1 · 0` / **1** |

- **不归本命令**：不做 prune（删产物 = 自动删文件，风险归 C102 的可写出口，等 Aki）；不做内容比较（`effects` / `max_level` 与配置是否一致归 C121，**必须复用 `EnchantmentGenerator` 的键映射**）；不覆盖 `weapon_attributes/` 面（C122）；不进 `check_all`（离线门禁不读 world）。
- **改口径时的锁步点**：改生成器的产物目录名或扩展名，必须同步本命令的两侧后缀常量与 `EnchantListCommand`；改「只写不删」语义（改成 prune），基线读数与 C102 一并失效，需重测并更新本表。

### 4.147 `/redtale datapack enchant` 真机收口（T-0166 VERIFIED）+ `/redtale weaponattr` 接口冻结（T-0167，R172 派）

- **T-0166 收口结论**：3/3 通过（构建 / 形态 / 真机 `18·17·1·0` + 返回 **1**，反事实 `zz_probe.json5` → `18·18·1·1` + 返回 **2**）。**IO 异常兜底并入契约**：S8 提交时卡面未规定，实现在 `try { scan(...) } catch (IOException)` 单行输出 `[redtale] 附魔产物对账扫描失败：<message>` 且返回 0 —— 与 T-0165 同族兜底一致，**认可并冻结**（后续同族命令照这个句式）。
- **`/redtale weaponattr` 接口冻结（T-0167）**：

  | 项 | 冻结值 |
  |---|---|
  | 类 | `core/command/WeaponAttrDriftCommand.java`（≤200 行，纯只读：不写、不删、不 `reload`） |
  | 签名 | `public static LiteralArgumentBuilder<CommandSourceStack> node()`；`public static String text(int produced, int refs, List<String> orphan, List<String> missing)` |
  | 挂载 | 根级 `.then(WeaponAttrDriftCommand.node())`，插在 `.then(DatapackDriftCommand.node())` 之后；**禁止**再挂一个同名 `literal("datapack")`（Brigadier `children` 以名字为键，后者静默覆盖前者 ⇒ `/redtale datapack enchant` 消失且 `check_commands` 全绿，R172-b） |
  | 产物根 | `src.getServer().getWorldPath(LevelResource.DATAPACK_DIR).resolve("redtale_project/data/redtale_project/weapon_attributes")`，只扫本层 `.json` |
  | 期望集 | `RedtaleCore.get().contentItems().all()` 里 `weaponAttributes()` 经 **`WeaponAttributesGenerator.normalizeRef`** 归一化、命名空间 == `WeaponAttributesGenerator.NAMESPACE`（`redtale_project`）的 **path 段**，`TreeSet` 去重 |
  | 外部引用 | `bettercombat:*` 等非自家命名空间**不计入期望集**（`WeaponAttributesGenerator:100-105` 无定义时 `continue`，无产物是正常态） |
  | 比较口径 | `orphan = 产物 − 引用`、`missing = 引用 − 产物`，各自字典序；子目录型 path（`foo/bar`）本卡不覆盖（只扫本层，写进类注释） |
  | 返回值 | `orphan.size() + missing.size()`（干净面 0） |
  | 输出 | `[redtale] 武器动作产物对账：产物 <p> · 引用 <r> · 仅产物有 <o> · 仅引用有 <m>` + 两行清单（各最多 8 个，超出折 `…等 N 份`）；目录缺失 / IO 失败 → 恰 1 行 + 返回 0 |
  | 基线（2026-12-06 12:5x 实测） | 产物 **1**（`test_sword.json`）/ 内部引用 **1**（`t_test_sword`）/ 仅产物有 **0** / 仅引用有 **0** / 返回 **0** |
  | 反事实 | A：live 加 `items/zz_probe.json5`（`weapon_attributes: "redtale_project:zz_probe"`）+ `reload` → `1 · 2 · 0 · 1` + `  仅引用有：zz_probe`、返回 **1**；B：删 `t_test_sword.json5` 的 `weapon_attributes:` 行 + `reload` → `1 · 0 · 1 · 0` + `  仅产物有：test_sword`、返回 **1**；两例均需还原 + `cmp IDENTICAL` |

- **不归本命令**：不做 prune（C102 的可写出口，等 Aki）；不做产物内容比较（产物里 `attack`/`two_handed` 与配置是否一致 = C121 同族，需复用生成器映射）；不覆盖 `data/bettercombat/weapon_attributes/`（外部命名空间产物，那是别人的 jar）；不进 `check_all`（离线门禁不读 world）；不覆盖子目录型 path。
- **改口径时的锁步点**：改 `WeaponAttributesGenerator.NAMESPACE` / `CONFIG_DIR` / `normalizeRef` 语义，本命令自动跟随（复用而非复制）；改「只写不删」为 prune，基线读数与 C102 一并失效，需重测。

### 4.148 `/redtale weaponattr` 真机收口（T-0167 VERIFIED）+ 武器基底覆盖尺接口冻结（T-0168，R173 派）

- **T-0167 收口结论**：3/3 通过（构建 EXIT=0 / jar 743309 B / 主类 `.class` 精确 1；形态 `node()`=1、`literal("weaponattr")`=1、`literal("datapack")`=0、wc 110、`net.minecraft`=6、写盘 API=0、`git status` 3 条；真机 `Done (2.572s)` 首跑逐字 `产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0` + 返回 **0**，反事实 A `1·2·0·1` / **1**、B `1·0·1·0` / **1**，均还原 `cmp IDENTICAL`）。**`orphan` 侧首次被真机点亮**（T-0166 只亮过 `missing`）。附验同族三条命令同轮共存：`/redtale datapack enchant` 仍 `18·17·1·0`、`/redtale config drift` 仍 `88·8·4`。
- **`tools/` 下新建 `check_weapon_base_cover.py` 接口冻结（T-0168）**：

  | 项 | 冻结值 |
  |---|---|
  | CLI | `python check_weapon_base_cover.py [--dir <defaults 根>] [-v]`（脚本本轮尚未落地，落在 `tools/` 下）；`--dir` 缺省 `src/main/resources/redtale/defaults`，扫 `<dir>/items/*.json5` |
  | `WEAPON_BASES` | `sword` / `dagger` / `axe` / `hammer` / `spear` / `staff` / `bow` / `shield` —— 来源 `items/ItemBase.java:18-25` 的 8 个 `Kind.WEAPON`，**全仓只允许这一份** |
  | 归一 | `base` 取 `str(base).split(':')[-1]`；「有 `weapon_attributes`」= `isinstance(wa, str) and wa.strip() != ""`（空串算缺） |
  | 判据（双向） | ① 武器基底 ⇒ 必须有 `weapon_attributes`（D15 明文）；② 非武器基底 ⇒ 不应有（`WeaponAttributesGenerator:77-104` 不按 Kind 过滤，攻击手感会挂到非武器上）。两条文案**分开写死**，不合并措辞 |
  | 计数 | `份` = 扫描到的文件数（**含解析失败**，R168-a 家族口径）；坏档整份不计入 `武器基底`/`非武器基底` 两计数；每份最多 1 条（缺 `base` 优先） |
  | 输出 | 末行逐字 `共 <份> 份物品定义 · 武器基底 <w> 件 · 非武器基底 <nw> 件 · <p> 条问题`；`-v` 首行 `已检查 <份> 份物品定义 · 武器基底白名单 8 键`；EXIT 0/1 |
  | 基线（2026-12-06 18:5x 探针实测） | `15 / 6 / 9 / 0` |
  | 反事实 | A 复制 `demo_longsword`→`zz_probe` 删 `weapon_attributes:` → `16/7/9/1`；B `demo_helmet` `base` → `"sword"` → `15/7/8/1`；C `demo_stew`（`amulet`）加 `weapon_attributes` → **`15/6/9/1`**（汇总与基线全同、只问题数 +1，R164-a） |

- **不归本尺**：`base` 合法性（`check_items.py:60`）、引用是否有定义（`check_weapon_attr_ref.py`）、词条池命中（`check_weapon_affix_pool.py`）、`weapon_attributes/` 定义文件本身、运行期告警（C124，S7 面）。
- **改口径时的锁步点**：`ItemBase` 增删 `Kind.WEAPON` 基底必须同步本尺的 `WEAPON_BASES`（新尺会红 1 条假「非武器基底却声明」）；若 Aki 放开「饰品也能带武器动作」，先改判据②再改基线。

### 4.149 T-0168 离线收口（VERIFIED）+ `check_base_tables.py` 接口冻结（T-0169，R174 派）+ R172-b 口径更正

- **T-0168 收口结论**：3/3 逐字 + 判据④四边界全过（基线 `15/6/9/0`；反事实 `16/7/9/1` / `15/7/8/1` / **`15/6/9/1`**；`check_all` 88/88；wc 92；缺 `items/` 1 条无栈；坏档 `份 16` 且两计数不变；删 `base` 武器基底落 5；空串算缺）。尺归 S8 独占期结束，文件已合流 S7。
- **R172-b 更正（事实层）**：brigadier 1.3.10 的 `CommandNode.addChild` 对**同名 sibling 走合并分支**（子命令保留），**只有同名叶子且双方 `executes` 才后者覆盖前者**（离线探针读数列于 `docs/ROUND-R174-BASETABLES.md` §2）。原「新命令不许往别人 `node()` 里塞同名 literal」降级为**省事写法**，不再是框架禁令；C123 收窄为「不造同名叶子」。
- **`tools/` 下新建 `check_base_tables.py` 接口冻结（T-0169）**：

  | 项 | 冻结值 |
  |---|---|
  | CLI | `python check_base_tables.py [--root <仓库根>] [-v]`（脚本本轮尚未落地，落在 `tools/` 下）；`--root` 缺省 = 脚本上一级 |
  | 权威 | `<root>/src/main/java/com/redtale/project/items/ItemBase.java`，逐行正则 `^\s+([A-Z][A-Z0-9_]*)\("([^"]+)",\s*Kind\.([A-Z]+),\s*EquipmentSlotGroup\.([A-Z]+)` → `(常量名, id, Kind, 槽位组名)` |
  | 派生表（5 张，固定核序） | `check_equipment_slots.SLOT_OF` → `check_set_reach.SLOT_OF` → `check_mob_equipment.BASE_IDS` → `gen_item_lang.ZH` → `gen_item_lang.EN`；**必须 `ast.parse` + `ast.literal_eval` 取模块级 `Assign`，不许正则抓 dict** |
  | 判据（分形态，R174-c） | 槽位表（前两张）：键集 == 14 且 `表[id] ==` 该 id 的 `EquipmentSlotGroup` 名；集合表 / 语言表：只比键集 == 14 |
  | 文案 | 七类逐字（缺 / 多出 / `[<id>] = <值>，ItemBase 是 <应>` / 读不到 / 解析失败 / `ItemBase.java 读不到` / `ItemBase 常量 0 个`） |
  | 输出 | 末行 `共 <n> 个基底 · <t> 张派生表 · <p> 条问题`；`-v` 首行 `权威 ItemBase.java（<n> 常量）· 派生表 SLOT_OF×2 / BASE_IDS / ZH / EN`；EXIT 0/1 |
  | 早退 | `ItemBase.java` 读不到 或 常量 0 个 ⇒ 只 1 条、不扫派生表、末行 `共 0 个基底 · 0 张派生表 · 1 条问题` |
  | 计数 | `张` = 实际扫过的表数（**含解析失败的表**，R168-a）；坏表只影响自己 |
  | 基线（2026-12-07 01:4x 判据实现实测） | `14 个基底 · 5 张派生表 · 0 条问题` |
  | 反事实 | A `BASE_IDS` 加 `totem` → `14·5·1` 多出；B `SLOT_OF[ring]=OFFHAND` → **`14·5·1`**（汇总全同、只问题数 +1，R164-a）；C `EN` 删 `amulet` → `14·5·1` 缺 |

- **不归本尺**：14 这个数字本身（不给「变 15 个」报警）、`base` 合法性（`check_items.py:60`）、被核的 4 份 `tools/*.py` 的其它语义、`lang/*.json` 产物本身。
- **改口径时的锁步点**：`ItemBase` 增删常量时本尺会同时点亮 5 张表（这是设计意图，不是假红）；若 Aki 决定「第 15 个基底先只加代码不加文档」，必须先补这 5 张表再跑 `check_all`。

### 4.150 T-0169 离线收口（VERIFIED）+ `check_mob_bases.py` 接口冻结（T-0170，R175 派）+ 「验收列 vs 规则区」文案裁定

- **T-0169 收口结论**：3/3 逐字 + 判据④四边界全过（基线 `14/5/0`；反事实 `14·5·1` × 3；`check_all` 89/89；wc 136；删 `ItemBase.java` → `0·0·1` 无栈；ZH 括号未闭合 → 1 条 `解析失败` 其余 4 张照核；`SLOT_OF→SLOT_OF2` → `读不到`；`ZH` 加 `totem` → `多出`）。尺文件已合流 S7。
- **R175-a 文案裁定（先例）**：卡内**规则区模板**与**验收列逐字**冲突时，**以验收列逐字为准**（验收是机器可判的那一侧，规则区只是给人看的说明）。本次 `缺基底 <id>` vs `缺 <id>`，S8 主动标注并按验收实现 —— 判定 S8 正确，规则区模板已同步改为 `缺 <id>`，与 `多出 <id>` 对称。**代价不对称**：改模板 1 处 vs 改已通过验收的实现 + 重跑三组读数。
- **`tools/` 下新建 `check_mob_bases.py` 接口冻结（T-0170）**：

  | 项 | 冻结值 |
  |---|---|
  | CLI | `python check_mob_bases.py [--root <仓库根>] [-v]`（脚本本轮尚未落地，落在 `tools/` 下）；`--root` 缺省 = 脚本上一级 |
  | 权威 1 | `<root>/src/main/java/com/redtale/project/mobs/MobSpec.java`，正则 `BASES\s*=\s*Set\.of\(([^)]*)\)`（`re.S` 跨行）+ `"([^"]+)"` 取 id；`:107` 用它判 `base` 合法性 |
  | 权威 2 | `<root>/src/main/java/com/redtale/project/mobs/RedtaleEntities.java`，正则 `new Proto\("([^"]+)"`（与 `check_lang.py:12` 同形）；`:44-51` 用它注册 `EntityType` |
  | 派生 | `<root>/tools/check_mobs.py` 模块级 `Assign("BASES")`，**必须 `ast.parse` + `ast.literal_eval`，不许正则抓集合** |
  | 判据 | 三向两组双向：`BASES ↔ PROTOS`（多出 / 缺原型）、`check_mobs.BASES ↔ BASES`（多出 / 缺原型）；**逐级点名，不去重** |
  | 文案 | 八类逐字（`MobSpec.BASES 多出 <id>（BASES 有、RedtaleEntities 没注册）` / `MobSpec.BASES 缺原型 <id>（RedtaleEntities 注册了、BASES 没有）` / `check_mobs.py: BASES 多出 <id>（尺里有、MobSpec 没有）` / `check_mobs.py: BASES 缺原型 <id>（MobSpec 有、尺里没有）` / 三份「读不到」 / 两条「0 个」/ `解析失败：<首行>` / `读不到 BASES`） |
  | 输出 | 末行 `共 <n> 个原型 · 3 份名单 · <p> 条问题`（`n` = **`MobSpec.BASES` 个数**）；`-v` 首行 `权威 MobSpec.BASES（<n>）· RedtaleEntities Proto（<m>）· 派生 check_mobs.BASES`；EXIT 0/1 |
  | 早退 | 两权威任一读不到 / 解析出 0 个 ⇒ 只 1 条、不扫 `check_mobs.py`、末行 `共 0 个原型 · 0 份名单 · 1 条问题` |
  | 计数 | `份名单` **恒 3**（含解析失败/读不到的那份，R168-a）；坏份只影响自己 |
  | 基线（2026-12-07 07:1x 判据实现实测） | `8 个原型 · 3 份名单 · 0 条问题` |
  | 反事实 | A 尺加 `totem` / B 尺删 `ambient` / C 删 Java `new Proto("ambient", 0.5F, 1.0F, 8));` → 三组均 **`8·3·1`**（三个不同边上各证一次「汇总全同」） |

- **不归本尺**：8 这个数字本身、`mobs/*.json5` 的 `base` 合法性（`check_mobs.py:70`）、`lang` 键覆盖（`check_lang` 读 `ENTITY_RE` 已核 `EN`/`ZH`）、`PROTOS` 的宽高/追踪距离数值。
- **改口径时的锁步点**：加第 9 原型必须**同时**改 `MobSpec.BASES`、`PROTOS`、`check_mobs.BASES`（换 jar，D17 记账）；只改一处会被本尺点名，这是设计意图。

### 4.151 T-0170 离线收口（VERIFIED）+ `check_primitive_tables.py` 接口冻结（T-0171，R176 派）+ 「Python ↔ Python 表间漂移」新形态

- **T-0170 收口结论**：3/3 逐字 + 判据④四边界全过（基线 `8·3·0`；反事实 `8·3·1` × 3；`check_all` 90/90；wc 115；删 `MobSpec.java` → `0·0·1` 无栈；`Set.of()` → `常量 0 个` + 早退；坏档 → 1 条 `解析失败` 其余两级照比；`BASES2` → `读不到 BASES`）。尺文件已合流 S7。
- **`tools/` 下新建 `check_primitive_tables.py` 接口冻结（T-0171）**：

  | 项 | 冻结值 |
  |---|---|
  | CLI | `python check_primitive_tables.py [--root <仓库根>] [-v]`（脚本本轮尚未落地，落在 `tools/` 下）；`--root` 缺省 = 脚本上一级 |
  | 权威（Java） | 扫 `src/main/java/com/redtale/project/core/script/builtin/` 下 `*.java`（不递归、按名排序）：分类用 `(class\|record) … implements` 的接口名映射 `EffectType→effect` / `ConditionType→condition` / `TriggerType→trigger`（`record` 也算）；id 用 `public\s+String\s+id\s*\(\s*\)\s*\{\s*return\s*"…"`（`re.S`） |
  | 派生 4 表 | `check_scripts.py` 的 `EFFECTS` / `CONDITIONS` / `TRIGGERS`、`check_skills.py` 的 `CONDITIONS`；一律 `ast.parse` + 模块级 `Assign` + `literal_eval`，**禁正则抓集合** |
  | 判据 | 四条、**分层**：① Java `effect` ↔ `EFFECTS` 双向；② Java `condition` ↔ `CONDITIONS` 双向；③ Java `trigger` ↔ `TRIGGERS` 双向；④ `check_skills.CONDITIONS` ↔ `check_scripts.CONDITIONS` 双向（**不与 Java 直接比**，避免同一条漂移报两遍，R176-a） |
  | 文案 | 八类逐字（`check_scripts.py: EFFECTS 多出 <id>（尺里有、Java 没实现）` / `… 缺 <id>（Java 实现了、尺里没有）` × 三张表 / `check_skills.py: CONDITIONS 多出|缺 <id>（… check_scripts …）`）+ 五类读失败（`builtin 目录读不到` / `builtin 目录里 0 个原语实现（正则失配，先查 implements 写法）` / 两份 `读不到` / `解析失败：<首行>` / `<表> 读不到（ast 里没这个赋值）`） |
  | 输出 | 末行 `共 <e> 条 effect · <c> 条 condition · <t> 条 trigger · 5 份名单 · <p> 条问题`（`e/c/t` = **Java** 三类个数）；`-v` 首行 `权威 Java（effect <e> · condition <c> · trigger <t>）· 派生 check_scripts.EFFECTS/CONDITIONS/TRIGGERS · check_skills.CONDITIONS`；EXIT 0/1 |
  | 早退 | `builtin` 目录读不到 或 三类合计 0 ⇒ 只 1 条、不扫 4 表、末行 `共 0 条 effect · 0 条 condition · 0 条 trigger · 0 份名单 · 1 条问题` |
  | 计数 | `份名单` **恒 5**（Java 1 + `check_scripts` 3 + `check_skills` 1，含坏份，R168-a）；坏份只影响自己那级 |
  | 基线（2026-12-07 13:3x 判据实现实测） | `13 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条问题` |
  | 反事实 | A `EFFECTS` 加 `summon` / B 删 `HealthBelowCondition.java`（`condition` 计数降到 **2**）/ C 改 `check_skills.CONDITIONS` / D `TRIGGERS` 加 `tick` → 四组各**恰 1 条** |

- **不归本尺**：16/13/3/2 这些数字本身、`docs/SKILLS.md` 表格（`check_primitive_ids` 的活）、配置内容（`check_scripts` / `check_skills` 的活）、`check_skills.py:8` 的 `DEBUG_PRIMITIVES`（子集标记、非等值表）、原语 args 键集（C128 另议）。
- **改口径时的锁步点**：加原语必须**同时**改 Java 类 + `Builtins.register` + 4 张白名单表 + `SKILLS.md` §4（换 jar，D17 记账）。只改一处会被本尺点名；两侧后果不对称 —— 漏抄表是**假红**（挡生产），表留着而 Java 删了是**假绿**（`ScriptRegistries.effect(id)` 返 `null` 零日志）。

### 4.152 T-0171 离线收口（VERIFIED）+ `check_enchant_product_content.py` 接口冻结（T-0172，R177 派）+ `tools/primitive_args.py` 单一表合并

- **T-0171 收口结论**：3/3 逐字 + 判据④四边界全过（基线 `13·3·2·5·0`；反事实 A/B/C 各 1 条、`13·3·2·5·1`、EXIT 1/1/1；`check_all` 91/91；wc 149；删 `builtin/` → `0·0·0·0·1` 无栈；空目录 → `0 个原语实现（正则失配…）`；`TRIGGERS = }{` → 1 条 `解析失败：unmatched '}' (<unknown>, line 7)` 其余照比；`CONDITIONS2` → `读不到`）。尺文件已合流 S7。
- **C128 结构合并（不派卡，S7 自评落地）**：16 条原语的合法 args 键集原本在 `check_arg_keys.py:10-28` 与 `check_use_args.py:10-28` **逐字重复**，R177 抽出 `tools/primitive_args.py` 的 `ARG_KEYS` 单一权威，两尺改 `from primitive_args import ARG_KEYS`（键集 16 / 值全等 / 两尺单跑与 `check_all` 均绿）。**纪律**：`primitive_args.py` 不是 `check_*.py`、不进 `check_all` 清单（`check_checkall` 只扫 `check_` 前缀）；加原语改 args 键只改这一处。
- **`check_enchant_product_content.py` 接口冻结（T-0172，脚本本轮尚未落地、落在 `tools/` 下）**：

  | 项 | 冻结值 |
  |---|---|
  | CLI | `python check_enchant_product_content.py [--config <目录>] [--datapack <数据包根>]`；`--config` 缺省 = **脚本上一级**下的 `src/main/resources/redtale/defaults/enchantments`（**不许依赖 cwd**）；`--datapack` 缺省 `""` = 不做产物面（记 0 份对账、0 问题、EXIT 0） |
  | 读取 | 配置 `from check_progress import clean_json5` + `json.loads`；产物 `json.load`；产物路径 `<datapack>/data/<ns>/enchantment/<path>.json` |
  | id 解析 | `id` 非空字符串则用，否则 `redtale_project:` + 文件名去 `.json5`；无 `:` 补 `redtale_project:` |
  | 判据 | description 期望 `enchantment.<ns>.<path 里 / → .>`；10 键 `PASS_THROUGH` 按固定顺序逐键 deep-equal；配置缺/null ⇒ 产物不该有该键；`max_level`/`weight`/`anvil_cost` 配置值非数字 ⇒ 产物有该键才报；产物 `set(键) - PASS_THROUGH - {description}` 非空报未知键；**产物面多出文件不报**（T-0166 的活，R172-a） |
  | 文案 | 逐字八类（`<id>: <key> 不一致（配置 <cfg> · 产物 <prod>）` / `缺字段 <key>（配置有、产物没有）` / `多余字段 <key>（配置没写、产物有）` / `<key> 非数字（配置 <repr> · 产物照写了）` / `description 不一致（配置 <期望> · 产物 <实际>）` / `产物未知键 <k1,k2>` / `产物缺（配置有、datapack 没有）` / `产物 <id> 不是合法 JSON：<首行>`）+ 目录级 `配置目录读不到` / `datapack 读不到` + 坏档 `<file>: 解析失败：<首行>` |
  | 输出 | 末行 `共 <c> 条配置 · <p> 份对账 · <n> 条问题`；`条配置` = 成功解析份数（坏档不计）；`份对账` = 既有配置又有可解析产物的配对数；EXIT 0/1 |
  | 早退 | `--config` 读不到 ⇒ `共 0 条配置 · 0 份对账 · 1 条问题`；`--datapack` 不存在 ⇒ `共 <c> 条配置 · 0 份对账 · 1 条问题` |
  | 基线（2026-12-07 19:3x 判据实现实测） | 真机 `17 条配置 · 17 份对账 · 0 条问题`（jar 默认 ↔ live 产物）；合成夹具 `1 · 1 · 0` |
  | 反事实 | A 产物 `max_level` 2→3 / B 删产物 `slots` / C 产物 `description.translate` 改错 → 各恰 1 条、`1·1·1`、EXIT 1/1/1 |

- **本尺是 `convert()` 三条规则的 Python 复本**（「第二份真相」族新形态）：成立的前提是**真机基线 `17·17·0`** —— 复本 ↔ Java 产出在正常态逐键一致；此后任一侧漂移都会红。口径见 PLAN §13.180 R177-a。
- **不归本尺**：文件名集合（`check_enchants --datapack`）、配置值域/顶层键（`check_enchants` / `check_enchant_keys`）、产物面多出文件（T-0166）。

### 4.153 T-0172 离线收口（VERIFIED，92 门禁）+ `check_weaponattr_product_content.py` 接口冻结（T-0173，R178 派）

- **T-0172 收口结论**：3/3 逐字 + 判据④四边界 + 六项文案附验全过（真机 `17·17·0`；无参 `17·0·0` 且 cwd 无关；合成 A/B/C 各 1 条 `1·1·1`；`check_all` 92/92；wc 147；`--config` 显式缺 → `配置目录读不到` `0·0·1`、`--datapack` 缺 → `datapack 读不到` `1·0·1`、坏档 `0·0·1`、坏 JSON `1·0·1`；附验 `多余字段` / `产物未知键` / `非数字` / `产物缺` / `不是 JSON 对象` / 产物多出文件不报）。尺文件已合流 S7，此后归 S7。
- **`check_weaponattr_product_content.py` 接口冻结（T-0173，脚本本轮尚未落地、落在 `tools/` 下）**：

  | 项 | 冻结值 |
  |---|---|
  | CLI | `python check_weaponattr_product_content.py [--config <目录>] [--datapack <数据包根>]`；`--config` 缺省 = **脚本上一级**下 `src/main/resources/redtale/defaults/weapon_attributes`（见下注，**该目录当前不存在**）；`--datapack` 缺省 `""` = 不做产物面（0 份对账、0 问题、EXIT 0） |
  | 读取 | 配置 `from check_progress import clean_json5` + `json.loads`，**递归** `<config>/**/*.json5`；产物 `json.load`；产物路径 `<datapack>/data/<ns>/weapon_attributes/<path>.json` |
  | 文件名 ↔ id | 照抄 `WeaponAttributesGenerator.indexDefinitions:195-203`：`key` 里 `__` 首现 index > 0 ⇒ `ns:path`；否则 `redtale_project:key`。合法性照抄 `isValidNamespace` / `isValidPath` |
  | 判据 | **配置根 ↔ 产物根结构等价**（生成器纯透传、零键映射 ⇒ **不许**复写附魔那套 `PASS_THROUGH` / `description` / 数字三键规则）；嵌套 dict 扁平成 `a.b` 逐键点名、**list 与标量整体比**；配置有产物无 = `缺字段`、产物有配置无 = `多余字段`、值不等 = `不一致`；**产物文件不存在不报**（T-0167 的活）；**同 id ≥2 份 ⇒ 1 条 `重复定义`、整组弃权**（R178-b） |
  | 文案 | 逐字九类：`<id>: <路径> 不一致（配置 <cfg JSON> · 产物 <prod JSON>）` / `<id>: 缺字段 <路径>（配置有、产物没有）` / `<id>: 多余字段 <路径>（配置没写、产物有）` / `<id>: 重复定义（<k1>.json5 / <k2>.json5），跳过内容比对` / `<文件>.json5: 文件名不是合法 id（已跳过）` / `<文件>.json5: 不是 JSON 对象` / `产物 <id> 不是合法 JSON：<首行>` / `产物 <id> 不是 JSON 对象` / `<文件>.json5: 解析失败：<首行>` + 目录级 `配置目录读不到` / `datapack 读不到`。**`<id>` 用完整 id（`ns:path`）**，与 T-0172 的裸 path 不同（跨命名空间） |
  | 输出 | 末行 `共 <c> 条配置 · <p> 份对账 · <n> 条问题`；**无问题时只打末行**；`条配置` = 成功解析且 id 合法份数；`份对账` = 既有配置又有可解析产物的配对数；EXIT 0/1 |
  | 早退 | `--config` **显式**给出但目录不存在 ⇒ `配置目录读不到` + `共 0 条配置 · 0 份对账 · 1 条问题` + EXIT 1；`--config` **缺省**且目录不存在 ⇒ **不报**、`0·0·0`、EXIT 0（`check_all` 无参必须绿）；`--datapack` 不存在 ⇒ `datapack 读不到`、配置照常计数、`共 <c> 条配置 · 0 份对账 · 1 条问题` |
  | 基线（2026-12-08 02:0x 判据实现实测） | 真机 live：`--config E:/server-test/config/redtale_project/weapon_attributes --datapack E:/server-test/world/datapacks/redtale_project` → `1 条配置 · 1 份对账 · 0 条问题`；缺省（jar 无该目录）`0·0·0`；合成夹具 `1·1·0` |
  | 反事实 | A 产物 `attributes.range_bonus` 0.35→0.5 / B 删 `attributes.category` / C 加 `attributes.pose` → 各恰 1 条、`1·1·1`、EXIT 1/1/1；D 删产物文件 → `1·0·0` **不报**；⑦ 同 id 两份 → `2·0·1` |

  > 注：缺省配置路径 = 脚本上一级下的 `src/main/resources/redtale/defaults/weapon_attributes`。该目录**当前不存在**（jar 合法不带默认动作定义，现查 `defaults/items` 6 处引用全是 `bettercombat:*` 外部）—— 这是「缺省缺目录静默绿」这条口径存在的唯一理由，改路径前先回看 R178-c。

- **本尺是「等价型」而非「复本型」**：生成器 `GSON.toJson(root())` 纯透传，判据即结构等价，不存在"尺自己写歪"的空间（对比 T-0172 复写 `convert()` 三规则）。口径见 PLAN §13.181 R178-a。
- **不归本尺**：产物↔引用集合（T-0167 `/redtale weaponattr`）、`defaults/items` 覆盖（T-0168 `check_weapon_base_cover.py`）、产物面多出文件、`weapon_attributes` 配置文件自身 schema（`check_items` / `check_numeric` 的活）。

### 4.154 T-0173 离线收口（VERIFIED，93 门禁）+ `check_enchant_product_content.py` 的 **id 层**回填（T-0174，R179 派）

- **T-0173 收口结论**：3/3 逐字 + 判据④七边界全过（真机 live `1·1·0` EXIT=0；缺省 `0·0·0`、只给配置 `1·0·0`；合成 A/B/C 各 1 条 `1·1·1`；D 删产物 `1·0·0` 不报；`check_all` 93/93、wc 150、`def main` 1、禁词 0、`git status` 3 条；七边界 `0·0·1`/`0·0·0`/`1·0·1`/`0·0·1`/`1·0·1`/`0·0·1`/`2·0·1`）。尺文件已合流 S7。
- **`check_enchant_product_content.py` 的 id 层（T-0174 冻结，脚本本轮尚未落地）**：`compare()` 的三条转换规则（`description` / `PASS_THROUGH` / 数字三键）**不动**（T-0172 已验收）；本轮只改 id 解析与分组。

  | 项 | 冻结值 |
  |---|---|
  | CLI | `python check_enchant_product_content.py [--config <目录>] [--datapack <数据包根>]`（**不变**；`--config` 缺省 = 脚本上一级 `src/main/resources/redtale/defaults/enchantments`；`--datapack` 缺省 `""` = 不做产物面） |
  | id 三分支 | 照 `EnchantmentGenerator.resolveId:169-190`：缺键 / `null` ⇒ 文件名去 `.json5`；字符串 ⇒ **`.strip()`**，trim 空则回文件名；**其他任何类型** ⇒ `<key>.json5: id 类型不符（已跳过）`、不比对、不计 `条配置` |
  | id 合法性 | 照 `ResourceLocation.tryParse` + `EnchantmentGenerator:124-128`：`ns` `[a-z0-9_.-]+`、`path` `[a-z0-9_./-]+`、均非空、`path` 不含 `..` 不以 `/` 开头；不合法 ⇒ `<key>.json5: id 不是合法 id（已跳过）`、不比对、不计 `条配置` |
  | 同 id 弃权 | R178-b：同 `ident` ≥2 份 ⇒ 1 条 `<裸 path>: 重复定义（<a>.json5 / <b>.json5），跳过内容比对`（字典序、` / ` 分隔），整组不比对、`份对账` 计 **0**、不报 `产物缺` / 键级差异；**无 `--datapack` 也报** |
  | 文案 | T-0172 八类不变 + 新增 `重复定义` / `id 类型不符（已跳过）` / `id 不是合法 id（已跳过）`；标签用**裸 path**（T-0173 才用 `ns:path`，跨命名空间） |
  | 输出 | 末行不变 `共 <c> 条配置 · <p> 份对账 · <n> 条问题`；`条配置` = 成功解析**且 id 规则放行**份数；EXIT 0/1 |
  | 基线（2026-12-08 07:5x 判据实现实测） | 真机 live `17 条配置 · 17 份对账 · 0 条问题`（**加严不加红**，17 份 id 全与文件名一致、无空格无重复）；合成 `1·1·0` |
  | 反事实 | A 同 id 两份 → `2·0·1`、A′ 无 `--datapack` 同一条；B `id: " redtale_project:shared "` → `1·1·0`（原假红消失）；C `id: 5` → `0·0·1`；D `Bad/Path` → `0·0·1` |

- **两台生成器的 id 规则不同，卡面禁止互抄**：`WeaponAttributesGenerator:181-203` 用 `NS_SEP` + `putIfAbsent` 建索引（同 id 后者静默失效）；`EnchantmentGenerator:169-190` 用 `resolveId`（`root.id` 优先、trim、非字符串跳过）+ 逐条 `writeIfChanged`（**后写覆盖先写**）。同一句「同 id 弃权」在两边都成立，但「谁赢」的机制不同。
- 口径见 PLAN §13.182 R179-a~c（id 复本逐分支写 / 读数不符先查夹具 / VERIFIED 尺回填走新卡）。

### 4.155 `/redtale enchantreg` —— 附魔**注册表面**只读清单（T-0175，R181 派）

- **定位（第三张网）**：R171-b 的「配置面 / 产物面」之外再加一面 —— `registryAccess().registryOrThrow(Registries.ENCHANTMENT)` 里**真正生效**的那些 `Enchantment`。它只在服务端启动时 bake 一次，`/redtale reload` 改的是产物文件、不是它（R154-c 四度复现的根因）。

  | 面 | 载体 | 观测面 |
  |---|---|---|
  | 配置面 | live `config/redtale_project/enchantments/*.json5` | `/redtale config drift` |
  | 产物面 | `world/datapacks/redtale_project/.../enchantment/*.json` | `/redtale datapack enchant`、`/redtale enchant list`、`check_enchant_product_content.py` |
  | **注册面** | **`Registries.ENCHANTMENT` 里的实例** | **`/redtale enchantreg`（本契约）** |

  | 项 | 冻结值 |
  |---|---|
  | 命令树 | 根级 `literal("enchantreg")`，**无子命令、无参数**（不挂到 `enchant` 下 —— `EnchantListCommand.node()` 已 VERIFIED，R172-b） |
  | 类 | `com.redtale.project.core.command.EnchantRegistryCommand`（`final`、私有构造、`static node()` / `static run(CommandSourceStack)`） |
  | 判据 | `src.getServer().registryAccess().registryOrThrow(Registries.ENCHANTMENT).keySet()` → 只收 `ResourceLocation#getNamespace().equals("redtale_project")` 的 `getPath()`，`TreeSet` 字典序 |
  | 输出 | 首行逐字 `[redtale] 附魔注册面：redtale_project 命名空间 <n> 条`；`n>0` 时第二行 `  ` + 前 8 个（`, ` 分隔，超出补 `…等 <k> 条`）；`n==0` **只打首行** |
  | 返回值 | **`n`（条数）**，不是布尔 —— `execute store result score` 要能读出条数（R171-a 口径） |
  | 失败分支 | 无服务端实例 ⇒ `sendFailure("[redtale] 当前没有服务端实例")` 返 0；注册表读不到（理论不可达）⇒ 单行提示返 0 |
  | 只读性 | 不读配置、不读产物文件、不比对、不写盘、不打日志、不碰 tag —— 本命令**只有一面输入**，故不存在「第二份真相」或复本假红（R181-b） |

- **不归本命令**：产物↔配置集合（`/redtale datapack enchant`）、产物内容（`check_enchant_product_content.py`）、产物清单与脚本断链（`/redtale enchant list`）、可获取性 tag（`/redtale enchant obtain`）、jar↔live 配置漂移（`/redtale config drift`）。
- **真机验收口径（S7 跑）**：首启 `enchantreg` 条数 **== 同时刻 `enchant list` 条数**（当前 18 ↔ 18）；live 加 `enchantments/zz_probe.json5` + `reload` 后 `enchant list` 变 19 而 `enchantreg` **仍 18** —— 这就是「必须重启」的可断言形态。

### 4.156 T-0175 真机收口（VERIFIED）+ `enchantreg <id>` 单条查询接口冻结（T-0176，R182 派）

- **4.155 的实测收口**（三段真机，3 启 3 停）：首启 `enchantreg` 18 == `enchant list` 18、`execute store result` 读数 **18**；同进程 `reload` 后 `enchant list` **19** 而 `enchantreg` **仍 18**；**删配置留产物重启后注册表 19**（孤儿产物照样 bake，`reload`/启动不 prune）⇒ 下架 = 删配置 + 删产物 + 重启（§13.184 R182-a）。

- **T-0176 增量（冻结）**：

  | 项 | 冻结值 |
  |---|---|
  | 命令树 | `Commands.literal("enchantreg").executes(...)` **再挂** `.then(Commands.argument("id", ResourceLocationArgument.id()).executes(...))`；**no-arg 与输出逐字不变**（4.155 全部条款仍生效） |
  | 类 | `com.redtale.project.core.command.EnchantRegistryCommand`（`final`、私有构造、`static node()` / `static run(...)` / `static runOne(CommandSourceStack, ResourceLocation)`） |
  | id 解析 | 交给 `net.minecraft.commands.arguments.ResourceLocationArgument.id()` 与 `getId(ctx, "id")`（21.1.257 `javap` 核过，`getId` 不抛检查异常）；**禁止自写解析/校验/补前缀** —— 裸名由原版补 `minecraft:`，查本模组附魔必须写全 `redtale_project:<path>` |
  | 判据 | `registryAccess().registryOrThrow(Registries.ENCHANTMENT).keySet().contains(id)`，**命名空间不限**（`minecraft:sharpness` 必须命中，反证读的是真注册表） |
  | 输出 | `[redtale] 附魔 <ns:path>：已注册` / `[redtale] 附魔 <ns:path>：未注册`（`sendSuccess(..., false)`） |
  | 返回值 | 命中 **1** / 未命中 **0**（布尔语义，供 `execute store result`；注意 no-arg 仍返条数，两组断言要用**两个计分板**） |
  | 只读性 | 仍**只有注册表一面**：不读配置、不读产物、不比对、不写盘、不打日志（R181-b） |

- **不归本命令**：4.155 的「不归本命令」全部沿用；此外不做「按 id 查产物 / 查配置」——那两面各有自己的网。

### 4.157 T-0176 真机收口（VERIFIED）+ `/redtale attrreg` 属性注册面接口冻结（T-0177，R183 派）

- **T-0176 的实测收口**（真机 1 启 1 停，`Done (2.208s)`）：`redtale_project:deep_delve` → `已注册`、`rtregone` **1**；`redtale_project:zz_probe` → `未注册`、**0**；`minecraft:sharpness` → `已注册`、**1**（命名空间不限成立）；无参回归两行逐字与 R182 全同、`rtenchreg` **18**。
- **id 解析的实测结论**：裸名由原版 `ResourceLocationArgument.parse` 补 `minecraft:` ⇒ 查本模组附魔**必须写全 `redtale_project:<path>`**（`enchantreg deep_delve` 会返回「未注册」—— 这是正常语义，不是 bug）。

- **T-0177 增量（冻结）**：

  | 项 | 冻结值 |
  |---|---|
  | 命令树 | 根级 `Commands.literal("attrreg")`，**无子命令、无参数**（与既有 `/redtale attr` 是同前缀不同词，不冲突；不挂到 `attr` 下 —— `RedtaleCommand` 的 `attr` 分支已 VERIFIED） |
  | 类 | `com.redtale.project.core.command.AttributeRegistryCommand`（`final`、私有构造、`static node()` / `static run(CommandSourceStack)`） |
  | 判据 | **只有 `BuiltInRegistries.ATTRIBUTE` 一面**：① `keySet()` 里 `namespace == "redtale_project"` 的条数 `c`；② 其中 `get(id).isClientSyncable() == false` 的条数 `a`；③ `AttributeSpecs.vanilla()` 逐条 `ResourceLocation.tryParse(spec.id())` + `containsKey` 能否解析（`ok/total`，坏 id 收原样字符串） |
  | 输出 | 首行逐字 `[redtale] 属性注册面：自建 <c> 条 · 未同步 <a> 条 · 原版引用 <ok>/<total> 可解析`；`a>0` 或坏 id 非空时第二行 `  问题：` + 前 8 个（自建写裸 `path`、原版写 `spec.id()`），`, ` 分隔，超出补 `…等 <k> 条`；正常态**只打首行** |
  | 返回值 | **`c`（自建条数）**，供 `execute store result score` 一条断言「66 条都在」（问题数看输出，不看返回值） |
  | 禁抄常数 | 代码里**不得出现 `66` / `14`** —— 唯一权威是 `AttributeSpecs`（`ALL` 的 `vanilla()` 过滤），抄了就成第二份真相（§13.185 R183-c） |
  | API 约束 | 取值只走 `Registry#get(ResourceLocation)`（**`getValue` 不存在**）；同步性只走 `Attribute#isClientSyncable()`（`syncable` 是 private 字段）。两条均 21.1.257 `javap` 核实 |
  | 只读性 | 不读配置、不读 JSON、不写盘、不打日志、不碰 tag ⇒ 复本假红结构性不可能（R181-b） |

- **不归本命令**：属性值结算与拆来源（`/redtale attr <属性>`，D18）、属性表→文档→lang 三向（`check_attrs.py`）、实体是否挂上属性（`EntityAttributeModificationEvent`，启动日志 `属性挂载完成`）。

### 4.158 T-0177 真机收口（VERIFIED）+ `/redtale entityreg` 实体注册面接口冻结（T-0178，R184 派）

- **T-0177 的实测收口**（真机 2 启 2 停，`Done (2.080s)` ×2）：首启 `[redtale] 属性注册面：自建 66 条 · 未同步 0 条 · 原版引用 13/14 可解析` + `  问题：minecraft:generic.block_break_speed`，`rtattrreg` **66**；修正 `AttributeSpecs.java:108` 的 id（`generic.` → `player.`）后同机复跑 `14/14`、**只打首行**、读数仍 **66**。⇒ 4.157 的输出/返回值/只读性三栏**全部成立**，本条只补实测值。
- **4.157「不归本命令」的补注**：`EntityAttributeModificationEvent` 的挂载结果仍不归本命令（见 4.158 末尾「不归本命令」与池 C135）。

- **T-0178 增量（冻结）**：

  | 项 | 冻结值 |
  |---|---|
  | 命令树 | 根级 `Commands.literal("entityreg")`，**无子命令、无参数** |
  | 类 | `com.redtale.project.core.command.EntityRegCommand`（`final`、私有构造、`static node()` / `static run(CommandSourceStack)`） |
  | 判据 | 两面：① `BuiltInRegistries.ENTITY_TYPE.keySet()` 里 `namespace == "redtale_project"` 的条数 `r`；② `RedtaleEntities.ALL`（8 条，唯一权威）逐条 `holder.getKey().location()` 是否在注册表（`missing`）、在位者 `DefaultAttributes.hasSupplier(type)` 是否成立（`noSupplier`） |
  | 输出 | 首行逐字 `[redtale] 实体注册面：注册表 <r> 条 · 原型名单 <n> 条 · 有默认属性 <h> 条`；有问题时第二行 `  问题：` + 前 8 个（`未注册`/`无默认属性` 写裸 base、`多出` 写 `ns:path`）；正常态**只打首行** |
  | 返回值 | **`r`（注册表条数）**；问题数看输出，不看返回值 |
  | 禁抄常数 | 代码里**不得出现 `8`** —— 唯一权威是 `RedtaleEntities.ALL`（§13.185 R183-c 同源） |
  | id 取法 | 只许 `DeferredHolder#getKey().location()`；**禁止 `ResourceLocation.fromNamespaceAndPath` 拼字符串**（拼了就是第二份真相，`TYPES.register` 改前缀时静默漂移） |
  | API 约束 | `DefaultAttributes.hasSupplier(EntityType<?>)` 已 `javap` 核实；本卡**禁用** `getSupplier`（要 `EntityType<? extends LivingEntity>`，且 bake 顺序不可证） |
  | 只读性 | 不读配置、不读 JSON、不写盘、不打日志 ⇒ 复本假红结构性不可能（R181-b） |

- **不归本命令**：实体身上是否真存在这 66 条自建属性的 `AttributeInstance`（需活实体实例，池 C135 / `MobSpawner` 埋点）、`MobSpec` 解析合法性（`check_mobs.py`）、8 原型三份名单对账（`check_mob_bases.py`）。

### 4.159 T-0178 真机收口（VERIFIED）+ `/redtale damagereg` 伤害类型注册面接口冻结（T-0179，R185 派）

- **T-0178 的实测收口**（真机 1 启 1 停，`Done (2.399s)`）：`[redtale] 实体注册面：注册表 8 条 · 原型名单 8 条 · 有默认属性 8 条` 逐字**单行**（第二行不出现），`rtentityreg` 读数 **8**。⇒ 4.158 输出/返回值/只读性三栏成立；S8 复核项（「前 8 个」vs 禁写 `8`）裁定：折行上限取 `ALL.size()` 认可（R185-a）。问题行分支本轮真机未执行（R185-c 如实记账）。
- **T-0179 增量（冻结）**：

  | 项 | 冻结值 |
  |---|---|
  | 命令树 | 根级 `Commands.literal("damagereg")`，**无子命令、无参数** |
  | 类 | `com.redtale.project.core.command.DamageTypeRegistryCommand`（`final`、私有构造、`static node()` / `static run(CommandSourceStack)`） |
  | 判据 | **只有运行期 `Registries.DAMAGE_TYPE` 一面**：`srv.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).keySet()` 里 `namespace == "redtale_project"` 的 path 收 `TreeSet<String>`，条数 `n` |
  | 输出 | 首行逐字 `[redtale] 伤害类型注册面：redtale_project 命名空间 <n> 条`；`n > 0` 第二行 `  ` + 字典序前 8 个裸 path（照 `EnchantRegistryCommand` 的 `Math.min(8, n)`，超出补 `…等 <k> 条`）；`n == 0` 只打首行 |
  | 返回值 | **`n`（自建条数）**；供 `execute store result score` 断言 |
  | 禁抄常数 | 代码里**不得出现条目名**（`skill_physical` / `skill_magical` / `verification_strike`）与条数常数 `3` —— 唯一事实来自注册表本身 |
  | 只读性 | 不读配置、不读磁盘文件、不写盘、不打日志 ⇒ 复本假红结构性不可能（R181-b） |
  | API 约束 | `Registries.DAMAGE_TYPE` 是 `ResourceKey<Registry<DamageType>>`；`RegistryAccess#registryOrThrow(ResourceKey)` 是 default；`Registry#keySet()` → `Set<ResourceLocation>`（21.1.257 srg `javap` 已核） |

- **不归本命令**：`damage.json5` 白名单与配置引用（`check_damage_whitelist.py` / `check_damage_types.py` 离线尺）、伤害乘区本体（`MultiplierRules` / `DamageLayer`）、类型不存在时施法回落（`DamageEffect.holder()` `warnOnce`）。

### 4.160 T-0179 真机收口（VERIFIED）+ `/redtale itemreg` 物品与数据组件注册面接口冻结（T-0180，R186 派）

- **T-0179 的实测收口**（真机 1 启 1 停，`Done (2.148s)`）：两行逐字 `[redtale] 伤害类型注册面：redtale_project 命名空间 3 条` + `  skill_magical, skill_physical, verification_strike`，`rtdamagereg` 读数 **3**。⇒ 4.159 输出/返回值/只读性三栏成立。
- **T-0180 增量（冻结）**：

  | 项 | 冻结值 |
  |---|---|
  | 命令树 | 根级 `Commands.literal("itemreg")`，**无子命令、无参数** |
  | 类 | `com.redtale.project.core.command.ItemRegistryCommand`（`final`、私有构造、`static node()` / `static run(CommandSourceStack)`） |
  | 判据 | **两面只读**：`BuiltInRegistries.ITEM.keySet()` 中 `namespace == "redtale_project"` 的裸 path 收 `TreeSet<String>`（条数 `r`），逐个 `ItemBase.values()` 比对 `ItemBase#id()`（缺→`缺基底 <id>`；多出→`多出物品 <path>`）；`BuiltInRegistries.DATA_COMPONENT_TYPE.keySet()` 同 ns 条数 `c`，`containsKey(ContentComponents.CONTENT.getKey().location())` 为 false → `缺数据组件` |
  | 输出 | 首行逐字 `[redtale] 物品注册面：注册表 <r> 条 · 基底名单 <b> 条 · 数据组件 <c> 条`；有问题时第二行 `  问题：` + 前 `Math.min(issues.size(), b)` 个（上限取基底名单 `b`），`, ` 分隔，超出补 `…等 <k> 条`；无问题只打首行 |
  | 返回值 | **`r`（ITEM 注册表自建条数）**；供 `execute store result score` 断言 |
  | 禁抄常数 | 代码里**不得出现基底名**、条数常数 `14`、组件名字面量 `"content"`、`ResourceLocation.fromNamespaceAndPath` —— 唯一权威是 `ItemBase.values()` / 注册表本身 |
  | 只读性 | 不读配置、不读磁盘文件、不写盘、不打日志 |
  | API 约束 | `BuiltInRegistries.ITEM` 是 `DefaultedRegistry<Item>`、`BuiltInRegistries.DATA_COMPONENT_TYPE` 是 `Registry<DataComponentType<?>>`；`Registry#keySet()` / `containsKey(ResourceLocation)`；`DeferredHolder#getKey()` → `ResourceKey`（21.1.257 srg + neoforge-universal `javap` 已核） |

- **不归本命令**：`/redtale status` 的源码侧基底计数（`RedtaleItems.count()`）、内容物品的组件值正确性（`check_items.py` 等离线尺）、`ItemFactory` 建栈行为、实体身上 66 条属性挂载（池 C135）。

### 4.161 T-0180 真机收口（VERIFIED）+ `/redtale fxreg` 附魔实体效果类型注册面接口冻结（T-0181，R187 派）

- **T-0180 的实测收口**（真机 1 启 1 停，`Done (2.034s)`）：单行逐字 `[redtale] 物品注册面：注册表 14 条 · 基底名单 14 条 · 数据组件 1 条`（第二行不出现），`rtitemreg` 读数 **14**。⇒ 4.160 输出/返回值/只读性三栏成立。卡面禁词裸 `ring` 的裁定见 R187-a（`\b(...)\b` 口径）。
- **T-0181 增量（冻结）**：

  | 项 | 冻结值 |
  |---|---|
  | 命令树 | 根级 `Commands.literal("fxreg")`，**无子命令、无参数** |
  | 类 | `com.redtale.project.core.command.EnchantEffectRegCommand`（`final`、私有构造、`static node()` / `static run(CommandSourceStack)`） |
  | 判据 | **单面只读**：`BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE.keySet()` 中 `namespace == "redtale_project"` 的裸 path 收 `TreeSet<String>`（条数 `r`）；`present = reg.containsKey(ScriptedEnchantmentEffect.ID)`，false → `缺脚本类型 <ID.getPath()>`；本 ns 裸 path ≠ `ID.getPath()` → `多出效果类型 <path>` |
  | 输出 | 首行逐字 `[redtale] 附魔效果注册面：redtale_project 命名空间 <r> 条 · 脚本类型` +（`在位` / `缺失`）；`issues` 非空追加第二行 `  问题：` + 全部 issues（≤ `r + 1`，`, ` 分隔、不折行不省略）；无问题只打首行 |
  | 返回值 | **`r`（本 ns 注册表条数，正常态 1）**；供 `execute store result score` 断言 |
  | 禁抄常数 | 代码里**不得出现效果类型名字面量 `"scripted"`**、条数常数 `1`、`ResourceLocation.fromNamespaceAndPath` —— 唯一权威是 `ScriptedEnchantmentEffect.ID` 与注册表本身 |
  | 只读性 | 不读配置、不读磁盘文件、不写盘、不打日志 |
  | API 约束 | `BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE` 是 `Registry<MapCodec<? extends EnchantmentEntityEffect>>`；`Registry#keySet()` / `containsKey(ResourceLocation)`；`ScriptedEnchantmentEffect.ID` 是 `public static final ResourceLocation`（21.1.257 srg `javap` + 本仓 `ScriptedEnchantmentEffect.java:53` 已核） |

- **不归本命令**：`GameHooks:66-71` 启动日志（保留作交叉证据）、附魔 JSON5 生成与产物内容（`check_enchant_*` 离线尺）、`ScriptedEnchantmentEffect` 脚本执行体。

### 4.162 T-0181 真机收口（VERIFIED）+ `/redtale attrattach` 属性挂载面接口冻结（T-0182，R188 派）

- **T-0181 的实测收口**（真机 1 启 1 停，`Done (2.342s)`）：单行逐字 `[redtale] 附魔效果注册面：redtale_project 命名空间 1 条 · 脚本类型在位`（第二行不出现），`rtfxreg` 读数 **1**，与启动日志 `附魔实体效果注册：redtale_project:scripted 存在=true` 交叉一致。
- **T-0182 增量（冻结）**：

  | 项 | 冻结值 |
  |---|---|
  | 命令根 | 根级 `Commands.literal("attrattach")`（**无子命令、无参数**） |
  | 类 | `com.redtale.project.core.command.AttributeAttachCommand`（`final`、私有构造、`static node()` / `static run(CommandSourceStack)`） |
  | 判据 | **两面只读**：逐 `holder in RedtaleEntities.ALL.values()` × 逐 `path in RedtaleAttributes.customIds()`（`RedtaleAttributes.custom(path)` 取 holder），`DefaultAttributes.hasSupplier(type)` → `DefaultAttributes.getSupplier(type).hasAttribute(holder)` 计 `attached`；缺失按原型记 `issues`，`total = types * per` |
  | 输出 | 首行逐字 `[redtale] 属性挂载面：原型 <types> 条 · 自建属性 <per> 条 · 已挂 <attached>/<total> 处`；`issues` 非空追加第二行 `  问题：` + 前 `Math.min(issues.size(), types)` 个（`, ` 分隔，超出补 `…等 <k> 条`） |
  | 返回值 | **`attached`（已挂属性处数，正常态 `types × per` = 528）**；供 `execute store result score` 断言 |
  | 禁抄常数 | 代码里**不得出现条数常数 `66`/`8`/`528`**、原型名字面量、`ResourceLocation.fromNamespaceAndPath`；唯一权威是 `RedtaleAttributes.customIds()` 与 `RedtaleEntities.ALL` |
  | 只读性 | 不读配置、不读磁盘文件、不写盘、不打日志 |
  | API 约束 | `DefaultAttributes.getSupplier(EntityType<? extends LivingEntity>)` 走 `CommonHooks.getAttributesView()`；`AttributeSupplier#hasAttribute(Holder<Attribute>)`、`DefaultAttributes.hasSupplier(EntityType<?>)`、`RedtaleAttributes.customIds()/custom(String)`、`RedtaleEntities.ALL` 均在 21.1.257 srg + 本仓已核 |

- **不归本命令**：`RedtaleAttributes.onEntityAttributes` 的启动日志（保留作交叉证据）、`/redtale attrreg` 的 ATTRIBUTE 注册表条数、`/redtale entityreg` 的 `hasSupplier` 8/8。

### 4.163 T-0182 真机收口（VERIFIED）+ `/redtale playerattach` 玩家属性挂载面接口冻结（T-0183，R189 派）

- **T-0182 的实测收口**（真机 1 启 1 停，`Done (2.097s)`）：单行逐字 `[redtale] 属性挂载面：原型 8 条 · 自建属性 66 条 · 已挂 528/528 处`（第二行不出现），`rtattattach` 读数 **528**；启动日志交叉 `属性挂载完成：107 个实体类型 × 66 条自建属性（实际新增 7062 处）`。⇒ 4.162 输出/返回值/只读性三栏成立。S8 静默 4 天，本卡由 S7 按 B-01·执行回收自做自验；`grep -c "RedtaleEntities.ALL"` = 1 走 `var prototypes = RedtaleEntities.ALL.values()` 单次引用（同 T-0178）。
- **T-0183 增量（冻结）**：

  | 项 | 冻结值 |
  |---|---|
  | 命令根 | 根级 `Commands.literal("playerattach")`（**无子命令、无参数**） |
  | 类 | `com.redtale.project.core.command.PlayerAttachCommand`（`final`、私有构造、`static node()` / `static run(CommandSourceStack)`） |
  | 判据 | **单类型只读**：`EntityType<Player> type = EntityType.PLAYER`；`DefaultAttributes.hasSupplier(type)` → `DefaultAttributes.getSupplier(type)` 逐个 `path in RedtaleAttributes.customIds()` 走 `RedtaleAttributes.custom(path)` 取 holder 判 `AttributeSupplier#hasAttribute(Holder)`，计 `attached`；无 supplier → `无默认属性 玩家`；缺失 → `缺属性 <missing> 条` |
  | 输出 | 首行逐字 `[redtale] 玩家属性挂载面：自建属性 <per> 条 · 已挂 <attached>/<per> 处`；`issues` 非空追加第二行 `  问题：` + 全部 issues（≤2 条，`, ` 分隔、不折行）；无问题只打首行 |
  | 返回值 | **`attached`（玩家已挂属性条数，正常态 `per` = 66）**；供 `execute store result score` 断言 |
  | 禁抄常数 | 代码里**不得出现条数常数 `66`/`8`/`528`**、原型名字面量、`ResourceLocation.fromNamespaceAndPath`；不得改 `AttributeAttachCommand.java`；唯一权威是 `RedtaleAttributes.customIds()` 与 `EntityType.PLAYER` |
  | 只读性 | 不读配置、不读磁盘文件、不写盘、不打日志 |
  | API 约束 | `EntityType.PLAYER` 是 `EntityType<Player>`（`Player extends LivingEntity`）；`DefaultAttributes` 静态块登记 `Player.createAttributes()`（bytecode 行 273，21.1.257 srg `javap` 已核）；`hasSupplier(EntityType<?>)` / `getSupplier(EntityType<? extends LivingEntity>)` / `hasAttribute(Holder<Attribute>)` 同上轮已核 |

- **不归本命令**：`RedtaleAttributes.onEntityAttributes` 的启动日志（保留作交叉证据）、`/redtale attrattach` 的 8 原型挂载面（528/528）、`/redtale attrreg` 的 ATTRIBUTE 注册表条数、玩家属性面板渲染。

### 4.164 T-0183 真机收口（VERIFIED）+ 挂载观测三层闭环说明（R190）

- **T-0183 的实测收口**（真机 1 启 1 停，`Done (2.522s)`）：单行逐字 `[redtale] 玩家属性挂载面：自建属性 66 条 · 已挂 66/66 处`（第二行不出现），`rtplayerattach` 读数 **66**；`logs/latest.log` 交叉 `属性挂载完成：107 个实体类型 × 66 条自建属性（实际新增 7062 处）`。⇒ 4.163 输出/返回值/只读性三栏成立（S8 交付零偏差）。
- **本轮增量（活体实例层 / C135 收口，非命令冻结）**：S7 自测用 `/redtale mob spawn stone_footman 0 100 0` 生成活体，逐条原版 `/attribute @s redtale_project:<id> get`（id 取自 `AttributeSpecs.java` 66 条）→ **66/66 命中 / 0 失败**；`base set 5` 后 `/data get entity @s attributes` 才出现该条（默认基值 0 不进 NBT 列表，见 PLAN §13.192 R190-a）。⇒ 属性挂载的观测三层：`attrreg`（注册表 66）→ `attrattach`/`playerattach`（supplier 默认表 528/528、66/66）→ 活体 `/attribute get`（66/66）；三层均有真机证据。
- **不归本卡**：M7 玩家侧解锁链真机（D-03，需真人玩家/Aki）、`/redtale attr <属性>` 面板（需在线玩家上下文）。
### 4.165 命令根名保留约定（R194）

- **根名 `redtale` 只归 `redtale_project`**：`RedtaleCommand.register` 是 `Commands.literal("redtale")` 唯一注册者。同系列其它模组不得注册 `redtale` 根，改用独立根名（建议 `redtale_<系列>`）。
- **依据**：`brigadier-1.3.10.jar` 中 `CommandDispatcher.register` 调 `RootCommandNode.addChild`；同名节点已存在时不抛错，而是把新节点子节点递归合并进旧节点。新节点带 `command` 就覆盖旧 `command`，旧节点的 `requirement` 保留先注册者的。
- **撞名后果**：① 同名子命令互相覆盖，后注册者生效；② 权限门取先注册者：对方先注册则我们的 OP-only 丢失（管理命令对非 OP 暴露），我方先注册则把对方命令一并锁成 OP-only。
- **Q-027 关闭口径**：`/redtale` 根保持 `.requires(hasPermission(2))`；不新开玩家低权限命令根；玩家侧入口走 D30 箱子 GUI（`docs/GUI-CONTAINER.md`）。

### 4.166 `/redtale uitest` 演示命令接口冻结（T-0187，R197 派）

- **归属**：`com.redtale.project.core.command.UiTestCommand`（final，私有构造，`public static LiteralArgumentBuilder<CommandSourceStack> node()`）；根级 `Commands.literal("uitest")`，无子命令无参数；`RedtaleCommand` 在 `PlayerAttachCommand.node()` 后追加 `.then(UiTestCommand.node())`，不改已有行。根节点仍 OP-only（4.165 / Q-027）。
- **行为冻结**：无玩家上下文 → `sendFailure(Component.literal("[redtale] uitest 需要玩家上下文"))` + 返 0；有玩家 → `ChestMenuBase.open(player, Component.literal("赤物语 UI 测试"), 3, buttons, onClick)` 一次，返 1。`buttons` 下标即槽位：0 `DIAMOND_SWORD`=`测试按钮 A` / 1 `GOLDEN_APPLE`=`测试按钮 B` / 2 `EMERALD`=`测试按钮 C` / 3 `BARRIER`=`关闭`，名字只走 `DataComponents.CUSTOM_NAME`。
- **点击回调**：槽 0~2 → `sp.sendSystemMessage("[uitest] 点击按钮 " + slot)`；槽 3 → `sp.closeContainer()` 不发消息；空槽 4~26 → `sp.sendSystemMessage("[uitest] 空槽 " + slot)`。成功路径不调 `sendSuccess`，不读配置、不写盘、不打日志。
- **边界**：底座 `ChestMenuBase`（T-0184 / 4.16x）已 VERIFIED，本卡只读复用，禁改；不注册新 MenuType、无客户端代码、零新前置（D30 修订保持不变）。真机截图与失败态按 `docs/UI-CLIENT-TEST.md` / TASKS §2 第 10 条。

### 4.167 tooltip 模板解析器 `core/config/TooltipSpec`（T-0185，Q-025）

- **归属**：`com.redtale.project.core.config.TooltipSpec`（final，纯静态）。文件名常量 `PATH = "tooltip.json5"`；不读盘、不打日志、零 Minecraft / NeoForge import（`ConfigFile` 由调用方传入）。接线归 C143 下一张（`RedtaleCore` 持有 + `ContentTooltip` 取模板），**本类自身不许持有配置状态**。
- **数据结构冻结**：`record Form(boolean showArmorStats, String damage, String speed, String dps, String breakdown, String affixes, String abilities, String sockets, String gem, String set, String action, String stat, String source)` —— **13 个字段 = 11 个 formats 模板 + `showArmorStats` 布尔 + `source`**。「12 个模板」是 T-0185 卡面笔误，R199 已按 `docs/TOOLTIP-CONFIG.md` §3 的 11 键改判（`show_armor_stats` 是开关不是模板）。`DEFAULT` 逐字取 §3。
- **parse 口径（七条）**：① `configs` 为 null / 无 `PATH` 匹配 → 返回 `DEFAULT` 且零告警；命中的文件 `source = PATH`（未命中为 `""`）。② 根非对象 → 告警 1 条 + 回默认。③ 顶层只认 `show_armor_stats` / `formats`，其它键告警后忽略。④ `show_armor_stats` 缺省 true，非布尔告警后回落 true。⑤ `formats` 非对象 → 告警且全用默认；键不在 11 个模板名内 → 告警忽略；值非字符串 → 告警并保留默认；**空串合法 = 隐藏该行**；缺键用默认。⑥ 告警文案进传入的 `warnings` 列表，本类不自己打印。⑦ 同一次 parse 里同类告警可多条（按配置项计，不做全局去重）。
- **render 口径**：`template` 为 null → `""`；单趟替换 `{key}`（值内再出现占位符**不**二次展开）；缺键原样保留且**每个 key 只告警一次**；`values == null` 当空表；`warnings` 可为 null（当作不收集）。
- **边界**：不并入 `DisplaySpec`（DPS/属性拆解归后者），不改 `ContentTooltip` 现有行序，不做颜色/换行，不写默认文件（`ConfigStore.DEFAULT_FILES` **不含** `tooltip.json5`，缺文件即全默认，属预期）。

### 4.168 tooltip 模板服务端→客户端同步 `core/net/TooltipSync`（T-0204，R219）

- **归属**：`com.redtale.project.core.net.TooltipSync`（final，纯静态）+ 内嵌 `record Payload(String source, boolean showArmorStats, …13 字段同 TooltipSpec.Form)`。
- **通道**：`ResourceLocation redtale_project:tooltip_form`，`RegisterPayloadHandlersEvent.registrar("1").playToClient(TYPE, CODEC, (p, ctx) -> ctx.enqueueWork(() -> client = p.toForm()))`；`RedtaleProject` 注册 `TooltipSync::register`（mod bus）与 `TooltipSync::onLogin`（`PlayerLoggedInEvent`）。
- **推送时机**：登录一次 + `RedtaleCore.reload` 末尾 `TooltipSync.broadcast(srv)`（`active = true` 之后）；不推送数值、不推送结算规则。
- **读取**：`TooltipSync.form()` —— 客户端已收到 payload 时返回 `client`，否则回落 `RedtaleCore.get().tooltip()`（服务端命令面即此路）；`ContentTooltip.lines` 改读 `TooltipSync.form()`。
- **边界**：客户端没有服务端 `config/redtale_project/`，`contentItems()` 在客户端恒空——依赖 `ItemContent` 的行（孔位/套装/宝石）另走 T-0205 `ContentSync`；护甲属性行判据为 `ItemStack#getItem() instanceof ArmorItem`（不读 content）。
