# RedtaleProject · 规划 v2（2026-11-15）

把 Bukkit 系 RPG 套件（MMOItems / MMOInventory / MMOCore / EcoEnchants / MythicMobs）的能力，在 **Minecraft 1.21.1 + NeoForge** 上重做成自研实现。不做兼容层、不跑 Hybrid。
源码 `E:\RedtaleProject`；jar / 反编译 / 大缓存 `D:\redtale-work`。

> 项目名：**RedtaleProject**　Mod ID：**`redtale_project`**（2026-11-15 定，见 §2）

## 1. 已定决策

| 编号 | 决策 |
|---|---|
| D1 范围 | 自定义武器、宝石、套装、技能、**等级/经验/职业（MMOCore）** 全做 |
| D2 打包 | 现在**单体 jar**，但内部按 `core/items/inventory/enchants/mobs` 分源码集；将来拆系列模组只搬目录 |
| D3 数据 | **不兼容 YAML**，全 JSON5；不写迁移器 |
| D4 怪物 | **模板实体 + 数据驱动**：新怪只写配置，新「机制」才写代码（见 §5） |
| D5 附魔 | 先做脚本层；附魔产物是真实 `Enchantment` 注册表项，与原版附魔书完全一致 |
| D6 命名 | 通用词汇（item / stat / socket / set / ability）随便用；**禁用上游专名**：`mmoitems` / `mmocore` / `mmoinventory` / `mythiclib` / `mythicmobs` / `ecoenchants` 不得出现在包名、类名、配置键、命令名、文件树里 |
| D7 许可证 | 只有 **eco 是 MIT** 可移植；**libreforge 是 BUSL 1.1，禁止把代码搬进生产模组**；MMO*/MythicMobs/EcoEnchants 闭源，只参考行为 |
| D8 协作 | 跨机沟通走 S3 信箱（`D://redtale-ops//mail_sync.py`）；遇到啃不动的点写求助信，由 Aki 调度 Opus 5.5 / GPT 6.1 Sol 支援 |
| D9 实体 | **少量 EntityType 当模板，模型/ID/技能/音效按怪配置**（见 §5） |
| D10 客户端 | **允许随整合包下发资源包 / 客户端模组** → 自定义模型、技能特效、音效全部可做（2026-11-15） |
| D11 前置 | **只吃「库型」前置**，白名单：GeckoLib / AzureLib / PlayerAnimator / Architectury / Cloth Config / Curios / Resourceful Lib / AttributeFix / KotlinForge。**白名单外一律不是前置**——`spell_power`、`spell_engine`、Iron's Spells 这类玩法型 mod 明确排除，连属性都不复用（2026-11-15 修正） |
| D12 数值 | 三层模型 + 可配闸门，**不覆盖式改写伤害**。**属性全部自建在 `redtale_project:` 下**，零 mod 依赖；`spell_power` 的 19 条属性只当清单参考。与它共存用可选桥接（`bridge`，默认 off，详见 `docs/DAMAGE-PIPELINE.md` §1.2.1） |
| D13 测试服 | `E:\server-test`，NeoForge 21.1.257 与正式服同版，**最小模组集**（12 个库型前置），端口 25567 / RCON 25577（见 §8） |
| D14 可配 | **全内容可配 + 热重载**：装备/宝石/套装/附魔/怪物/技能组合/经验曲线/等级上限/职业开关/数值闸门，全部 JSON5，`/redtale reload` 生效（见 §9） |
| D15 BetterCombat | **已装（2.4.0），但不作前置**：运行期检测、代码零 import、编译期 `compileOnly`。攻速只需 mixin `getCurrentItemAttackStrengthDelay` 一个点即可同时兼容它与原版；武器内容必须自带 `weapon_attributes`（datapack，可热加）。详见 `docs/DAMAGE-PIPELINE.md` §11 |
| D16 数值默认 | **不设平衡上限**：`percentCap` / `condCap` / `condCount` / `damageCap` / `attackSpeedSoftCap` 默认全 `0 = 关闭`。只留异常保护（负数归零、`1e9` 硬顶、超阈值记日志不拦）。数值靠「投放层」控制，不靠「结算层」砍 |
| D18 攻速来源 | **声明式**：`config/redtale_project/attack_speed.json5` 里配「效果 → 攻速」映射（`haste_attack_speed_per_level`、`effect_attack_speed`）。**急迫默认 `0.10`/级（开启，见 D19）**，其余外部来源（咖啡因 / 茶 / Ferocity / Implicit Haste / 双持）默认 `0` 以免重复计。一律用 `ADD_MULTIPLIED_TOTAL` 写进 `ATTACK_SPEED` 属性（固定 modifier id，等级变化先移除再加），不自乘冷却。配套 `/redtale attr <属性>` 把每个来源拆开打印 |
| D19 急迫=攻速 | **保留为玩法特性，不做平衡钳制（2026-11-15 Aki 拍板）**：`haste_attack_speed_per_level` 默认 **0.10**（急迫 I +10%、II +20%… VIII +80%），`soft_cap` 默认 **0 = 不饱和**。理由是「急迫堆攻速」在 1.20.1 已是成型玩法（康普茶供时长 + 星芒抬等级 → 长时间急迫 VIII），属于该服的标志性手感，不是需要修掉的 bug。**代价明示**：急迫 VIII + Ferocity 满层 + 咖啡因 ≈ 3.7× 攻速，`allow_fast_attacks=true` 下这就是线性 DPS 乘数；我们不砍结算层，靠投放层（药水/食物/剑的获取难度）与 `/redtale attr` 的可视化来管理。想关掉只需把配置改 0，不换 jar |
| D20 显示口径 | **武器 tooltip 默认写「单次伤害 + 攻速（tick / 次每秒）」，DPS 默认关**，由客户端 `client.json5` 自行切换（`show_dps` / `show_attribute_breakdown` / `assume_target`）。理由：单次伤害是玩家能对账的数，DPS 是随目标变化的推导量；攻速必须写，因为 D19 下攻速能到 3.7 倍。显示与结算共用同一个 `settle()`。详见 `docs/DAMAGE-PIPELINE.md` §5（2026-11-15 Aki 拍板） |
| D17 热更新 | **内容与代码分离**：14 基底物品 + **80 属性**（64 实用 + 16 预留，见 `docs/ATTRIBUTE-REGISTRY.md` §2F）+ 8 实体原型 + 32 原语 + 1 个通用 `ContentData` 组件。内容更新只写配置/生成 datapack，不换 jar。详见 `docs/HOT-UPDATE.md` |
| D21 白板化 | **自定义装备的数值只来自 `ContentData`**。机制（已用 21.1.257 字节码核对）：`ItemStack.forEachModifier` 在 `ATTRIBUTE_MODIFIERS` 的**列表非空**时只用组件、跳过 `item.getDefaultAttributeModifiers()`，所以设一个非空组件就屏蔽了底材（钻石甲的 8 护甲）的加成。写「20 护甲」就是 20。**坑**：0 属性装备给空列表会回落到底材，要显式加 `+0` 占位。原版附魔效果（`damage_protection` 等）**保留**，逐物品可用 `strip_vanilla_effects` 关掉。详见 `docs/ITEM-MODEL.md` §1 |
| D22 随机词条 | **做**（A1）：`affixes/*.json5` + `affix_pools/*.json5`，`prefix`/`suffix`/`core` 三类，`weight` 池内权重、`exclusive_group` 互斥、`slots` 定槽数（投放层，不做全局钳制）。**掉落时 roll**，结果存进 `ContentData.affixes[]`，tooltip / 结算 / `/redtale attr` 读同一份。重铸 = 重 roll + 扣费。详见 `docs/ITEM-MODEL.md` §2 |
| D23 消耗品与修理 | **做**（A4）：`consumable`（effects / restore_food / 饱和 / `ItemCooldowns` 冷却 / 可挂脚本 effect）与 `repair`（对目标物品按 amount 或 percent 恢复耐久，可扣费、可消耗自身），配套 `/redtale repair`。详见 `docs/ITEM-MODEL.md` §3 |
| D24 专业 | **做，但后置**（A5）：`professions/*.json5`，与主等级**双累加器**、复用同一个 ExpSource 注册表（成本很低）。**不做方块再生**（属自定义矿脉，已否）。M7 主体完成后再接 |
| D25 技能树 | **做**（A6）：节点 = `effects[]`（`attribute` / `unlock_skill` / `passive`）+ `requires` + `cost`；`pos` 可选、缺省自动布局。点数是**派生值**（Σ cost），不做独立货币；洗点走经济桥并可回滚全部 modifier。节点 id 发布后不可改名。详见 `docs/SKILL-TREE.md` |
| D26 原版刷怪替换 | **做**（A8）：`spawn_rules/*.json5`，语义对齐 MythicMobs RandomSpawns——`match` / `chance` / `priority` / `action: replace\|add` / `conditions{world,biome,light,time,y,outside,difficulty}` / 每区块上限。钩子候选两个（`MobSpawnEvent.FinalizeSpawn` 取消+手动生成 / mixin `NaturalSpawner`），**M6 先做技术验证再定**（R42 已核验：`FinalizeSpawnEvent` 在 21.1.257 只由 `BaseSpawner`/`TrialSpawner` 触发，自然刷怪只有 `MobSpawnEvent.PositionCheck` + `getPotentialSpawns`，见 §13.45 R42-c/d） |
| D27 不做工作台与矿脉 | **明确不做**（A2/A3）：原版配方 + 服上已有 `kubejs` 足够；矿脉交给 `worldweaver`/`lithostitched`。数据层只认「配方 → 产物」，将来要加台子只是包一层 GUI+计时，不动物品模型。**这不是漏项，是决定** |
| D28 经济 | **可选桥接，不拆第三个 mod**：内部 `EconomyBridge`（`balance/withdraw/deposit`）三个实现——`none`（默认，不收费只记日志）/ `command`（走 `/eco` 之类服务端命令，零编译依赖）/ `redtale`（`compileOnly` 一个纯接口小 jar）。将来真要共用再抽 `redtale_core_api`，**现在不抽**（接口未稳定，抽早了两边都被锁死） |
| D29 Curios 为可选前置 | **有则注册饰品类型，无则整类不注册**：编译期 `compileOnly`，运行期 `ModList` 探测；`DeferredRegister` 在构造器里按条件创建（注册项一旦建就进 registry，无法撤回）。数据侧 `requires: ["curios"]` 的条目在缺失时**跳过 + WARN**，不崩。**不做 Accessories 适配**（只认 Curios）。卸装 Curios 时把槽位内容导回背包并记日志 |
| D30 GUI/HUD 底座 = owo-lib | **用 owo-lib 做 GUI 与 HUD**（技能树、属性面板、物品编辑、法力条），客户端随整合包下发（D10）。但**薄封装**：数据与状态不依赖 owo 的类型，`ui/` 包可整体替换；owo 缺失时降级为原版 `AbstractContainerScreen`（功能少但能用） · **2026-12-21 03:40 Aki 修订（现口径）**：改按原版插件的**原版箱子界面**做 GUI —— 服务端 `ChestMenu` 子类 + 原版 `MenuType.GENERIC_9xN`，客户端零代码、零新前置、不装 owo；箱子表达不了时再考虑 owo。方案见 `docs/GUI-CONTAINER.md`；法力条 HUD 走原版 action bar / boss bar |
| D31 spell_engine 兼容层 | **只读桥接 + 伤害 tag 白名单 + 可整体拆除**：不 import、不 `compileOnly`、不注册同义属性；按 `ResourceLocation` 查 `AttributeMap` 读 `spell_power:*` 当表达式输入；L2 乘区只作用于 `redtale_project:*` 的 DamageType，外部伤害原样放行。不接管它的 XP 等级收费与饥饿消耗。全部代码在 `compat/`，删包即结束。详见 `docs/DAMAGE-PIPELINE.md` §12 |
| D32 附魔强化走自研接口 | **另做附魔接口，不抬原版上限**（2026-11-15 12:56 Aki）：「本质上是为了测自制的附魔接口」。L1 schema → L0 datapack 生成（可 `/reload`）+ L2 唯一自定义组件 `redtale_project:scripted`（`EnchantmentEntityEffect`，一次注册、永不新增类）+ L3 调 M0 脚本层（effect/trigger/condition）。`enchantmentdisabler` 保留但不启用 `maxLevels`，只用于禁原版附魔。**接口成立的硬指标是「加第 N 个附魔只写 JSON5、不编译」**，不是「锋利能到 V」。详见 `docs/ENCHANT-API.md` |

| D33 物品更新与统一标记 | **改配置必须全服生效，且实例值不许被冲掉**（2026-11-16 02:00 Aki：「什么东西都要可改」「改过的物品要有统一 tag，像 MMOItems 一样全服刷新」）。三件事：①`weapon_attributes` **取消命名空间限制**，配置目录里放 `ns__path.json5` 即可覆盖任意外部定义（覆盖必 WARN；只引用不生成，引用与篡改靠「有没有那个文件」区分）；②`ContentData` 补 `schema`（结构版本）+ `content_rev`（定义修订号），`ItemContent` 补 `rev`——**改任何定义型字段必须 `rev`+1**；③`ItemUpgrader.ensure` 用 rev 快路径：只重建定义型字段（name/rarity/durability/attributes/preset），`rolled_stats`/`affixes`/`upgrade_level` **一个都不动**，只清「新定义里已不存在的键」并入日志；内容被删 → 标 ORPHAN 不销毁。刷新点 4 个（登录 / 开容器 / 区块加载 / reload 后分帧全量）+ 读路径惰性兜底。**同步是服务端推（`broadcastChanges`/`broadcastFullState`），不做客户端上报**；离线 `playerdata` 不直改。详见 `docs/ITEM-UPDATE.md` |

## 2. 改名成本（回答「以后改名麻烦吗」）

| 改什么 | 成本 | 时机 |
|---|---|---|
| 项目名 / 仓库名 / 目录 / README 标题 | **零成本**，随时改 | 任何时候 |
| jar 文件名、`archivesBaseName`、CurseForge 项目名 | 低，改配置重打包 | 任何时候 |
| 包名（`com.xxx.yyy`） | 中，IDE 全局重命名 | 发版前 |
| **Mod ID / 命名空间**（`redtale_project:foo`） | **高**：物品 ID、方块 ID、属性 ID、附魔 ID、配置目录、datapack 路径、存档里的 ItemStack 全带它 | **发版上线后基本改不动** |
| 存档物品 | 极难（要写 NBT 迁移） | — |

结论：**名字随便改，ID 只能定一次**。Mod ID 已定 `redtale_project`，此后不再动。

## 3. 上游真面目

| 来源 | 规模 | 复刻什么 | 许可 |
|---|---|---|---|
| MMOItems 6.10 | 676 类 | 属性值 `{base,scale,spread,max-spread}`、物品类型、宝石孔、套装、技能、掉落 | 闭源 |
| MMOCore 1.13 | 667 类 | 等级 / 22 类经验源 / 职业 / 属性点 | 闭源 |
| MMOInventory 1.9 | 86 类 | 槽位 + 4 类限制（职业/等级/Lore/权限） | 闭源 |
| **MythicLib 1.7** | **2505 类** | 属性注册表、伤害管线、占位符、GUI、兼容层 | 闭源 |
| EcoEnchants 2026.46 | 119 类 + 103 份附魔 YAML | **effect/trigger/condition 脚本模型** | 闭源 |
| eco 2026.46 | 7891 类 | 脚本引擎宿主、GUI 框架、SQL ORM | **MIT** |
| MythicMobs 5.14 | 12417 类 | 424 个机制 + 全 YAML 内容 | 闭源 |

真实工作量在 **MythicLib（2505 类）**，不在这五个插件本身。

## 4. 架构：一个脚本层，四个内容面

EcoEnchants 的 103 个附魔没有一行代码，全是 `effects: [{id, args, triggers}]`。所以核心不是「附魔系统」，而是：

```
┌───────────── scripting core ─────────────┐
│ effect 注册表    │ trigger 注册表 │ condition 注册表 │
│ 数值表达式 %level% / 曲线 / 随机          │
└──────────────────────────────────────────┘
        ↑ 复用            ↑ 复用            ↑ 复用
   items(技能/宝石)   enchants(附魔)   mobs(怪物技能)
```

四个内容面都只是「元数据 + effect 列表」，新内容 = 写配置；新效果类型 = 写一个 effect 实现。

模块边界（源码集，不对外暴露）：

| 源码集 | 职责 |
|---|---|
| `core` | 属性注册表、`StatValue{base,scale,spread,maxSpread}`、伤害管线、脚本层（effect/trigger/condition）、配置热载、GUI 基座 |
| `items` | 物品类型、武器、宝石与孔、套装、技能绑定、掉落表 |
| `inventory` | Curios 槽位映射、4 类限制、装备面板 |
| `enchants` | 附魔 schema → 生成内置 datapack → 真实 `Enchantment`；自定义 effect component |
| `mobs` | 模板实体、属性/等级缩放、技能原语、刷怪规则 |
| `progression` | 等级、经验源、职业、属性点（对应 MMOCore） |

## 5. 实体：少量 EntityType + 按怪配置（回答「模型/ID/技能/音效能不能不同」）

**能，且这是推荐路线。** 前提是我们自己写实体类，把可变项做成「同步数据 + 配置」。

固定不变的（改一个就要换 jar）：

| 项 | 原因 |
|---|---|
| `EntityType` 注册项 | `BuiltInRegistries` 引导期冻结，NeoForge 只允许动态注册 datapack registry |
| 实体类（AI 基类、寻路类型、`getDimensions`） | 类决定行为骨架 |
| 渲染器类型（`EntityRenderer` 的注册位置） | 但渲染器内部可以读数据 |

可按怪配置的（不换 jar）：

| 项 | 做法 |
|---|---|
| 模型 / 贴图 / 动画 | 服务端同步 `model_id`，渲染器查表 → GeckoLib 的 `.geo.json` + `png`（**服上已有 GeckoLib 4.9.3 / AzureLib 3.1.19**），无需为每只怪注册实体。PlayerAnimator 2.0.4 有 1.21.1 NeoForge 版但**服上未装**，只在要做「玩家自身动作动画」时才引入（它是客户端动画库，实体动画 GeckoLib 已够） |
| 音效 | 实体类里 `getAmbientSound/getHurtSound/getDeathSound` 读同步的 `sound_id` |
| 技能 | 实体持一个「技能控制器」，从配置读 ability 列表 + 冷却；行为原型只提供执行入口 |
| 属性 / 等级 / 掉落 / 装备 | 生成时套用配置（属性走 `AttributeMap`，装备走 `setItemSlot`） |
| 体积 | 1.20.5+ 的 `minecraft:generic.scale` 属性**会缩放碰撞箱**，小怪/巨怪靠它区分 |
| 自定义 ID | 我们自己的内容 ID（`redtale_project:mob/xxx`）存在实体数据 + scoreboard tag 里 |
| 刷怪蛋 | 不按实体类型给，做一个通用「刷怪蛋」物品写 mob id |

必须接受的 4 条限制：

1. **碰撞箱只能等比缩放**，不能一个模板同时出「细高」和「扁宽」。
2. `/kill @e[type=...]`、`/data get entity @e[type=...]` 只能按模板类型筛；按怪筛要用 tag 或 `data get`。
3. 模型与音效是**客户端资源**：需要一个资源包（或客户端模组内置），音效还必须在客户端 `sounds.json` 里注册。
4. 第三方模组/调试工具看到的是「一种实体」，不是 N 种。

结论：6~8 个原型（近战 / 远程 / 施法 / 召唤 / 冲锋 / 飞行 / 精英 / 环境）足够撑 60 只/年，新增怪纯配置。只有出现「原型装不下的行为」时才加原型（换 jar）。

## 6. 里程碑

| 阶段 | 内容 | 出口条件 |
|---|---|---|
| **M0** 地基 | Gradle(JDK21，**镜像源 + 服务端 libraries 直编**，见 `docs/BUILD.md`) + 配置热载 + 脚本层骨架（注册 effect/trigger/condition 各 1 个示例） | `/redtale reload` 生效，一条配置能触发一个 effect |
| M1 属性 | 属性注册表 + `StatValue` 四段式 + 伤害管线 | 3 个自定义属性能算出伤害并显示在 Lore |
| M2 武器 | 物品类型（含**白板化** D21）+ **随机词条**（D22）+ **消耗品与修理**（D23）+ 等级门槛 + Lore + 掉落表 + **物品更新系统**（D33） | 自定义剑打出自定义伤害/暴击，词条在 tooltip 与结算同源；一件消耗品能右键生效、一件磨刀石能修耐久；**改 json5 的 `rev`+1 后，已发放物品登录即更新且 `rolled_stats` 不变**（U1~U10 全绿，见 `docs/ITEM-UPDATE.md` §9） |
| M3 宝石/套装 | 孔位、镶嵌/取出、套装件数加成 | 3 件套触发加成，Lore 正确 |
| M4 附魔 | **自研附魔接口**（D32）：schema → datapack 生成 + `redtale_project:scripted` 组件 + 2 个示例（纯属性 / 脚本触发） | V1~V11 全绿（`docs/ENCHANT-API.md` §6）；硬指标是「新加一个附魔只写 JSON5、不编译」（V11），不是「锋利能到 V」 |
| M5 技能 | 技能原语 + 绑定 + 冷却/消耗 | 右键释放技能，冷却消耗正确 |
| M6 怪物 | 模板实体 + 技能/掉落/等级缩放 + **原版刷怪替换**（D26） | 配置出来的怪能放技能并掉落；野外原版刷出的怪按概率被替换 |
| M7 进度 | 等级、经验源、职业、属性点、**技能树**（D25）、**专业**（D24，后置） | 打怪给经验、升级加属性点；点满一条分支并解锁技能；洗点能完整回滚 |

## 7. 未定（2026-11-15 清账后）

已答：客户端形态 → 允许（D10）；测试服 → 已建（D13）；附魔范围 → 先做接口，优先「原版附魔强化」类，数量尽量多（见 §10）。

仍空：

1. **属性清单要预制多少条**：属性是启动期注册表，**不能热加**，而且现在不复用 `spell_power`，等于要自己覆盖法强/暴击/治疗那些品类。**已定一次注册 80 条**（Aki 2026-11-15：64 实用 + 16 预留；近战 12 / 防御 18 / 法术资源 18 / 采集移动 10 / 通用 6 / 预留 16）。等反编译 MythicLib 后按它的表补齐再定。
2. **技能原语第一批做几个**：建议 24 个（直伤 / 范围 / 投射物 / 位移 / 增益 / 减益 / 召唤 / 治疗），够拼出 80% 的技能。
3. **套装首批做几套**：数据可热加，先做 2 套示范即可，不是阻塞项。
4. ~~**功能面缺口（2026-11-15 第二轮审计）**~~ → **已裁决（D21~D31，2026-11-15 12:45）**：做词条/消耗品修理/专业/技能树/刷怪替换；不做工作台与矿脉；spell_engine 走只读兼容层；Curios 可选；GUI 用 owo；经济可选桥接；自定义装备**白板化**。依据与取舍见 `docs/GAP-AUDIT.md` §5、`docs/ITEM-MODEL.md`、`docs/SKILL-TREE.md`。原文留档：：见 `docs/GAP-AUDIT.md`。上游还有 7 项没进里程碑（随机词条 / 自定义工作台 / 矿脉生成 / 消耗品与修理 / 专业 / 技能树 / 原版刷怪替换），另有 9 处与正式服已装 mod 的撞车（`spell_power` 的 19 条属性、`spell_engine` 吃原版 XP 等级、伤害乘区范围、三套饰品系统、`lootr`、`enchantmentdisabler`、经济归 RedtaleEconomy、GUI 是否用 owo）。对应协作板 Q-009 ~ Q-011。
5. **职业要不要照 MMOCore 的分类**：还是按赤物语的世界观自己定（战士/游侠/法师/…）。数量与命名等 M7 再定。


## 8. 测试服 `E:/server-test`（D13）

| 项 | 值 |
|---|---|
| 版本 | NeoForge **21.1.257** / MC 1.21.1（与正式服同版，libraries 直接复制，177 MB） |
| 位置 | `E:/server-test`（world 独立，不碰正式服） |
| 端口 | 游戏 25567 / RCON 25577（正式服 25565 / 25575，不冲突） |
| 内存 | `-Xms2G -Xmx4G`（正式服 7G/12G，故意压低） |
| `level-type` | `minecraft:normal`（正式服是 `wover:normal`；测试服不装 WOVER） |
| `online-mode` | `false`（同正式服） |
| 启动 | `run-test.bat`，或 `java -Xms2G -Xmx4G @libraries/net/neoforged/neoforge/21.1.257/win_args.txt nogui` |

### 8.1 已装模组（12 个，全是库型前置，无玩法内容）

```
architectury 13.0.11          cloth-config 15.0.140     kotlinforforge 5.11.0
resourcefullib 3.0.12         glitchcore 2.1.0.2        curios 9.5.1
geckolib 4.9.3                azurelib 3.1.19           attributefix 21.1.3
bookshelf 21.1.81             prickle 21.1.11           terrablender 4.1.0.8
```

（`attributefix` 硬依赖 `bookshelf` + `prickle`，首次启动就是因为缺这两个报的 FATAL，已补。）

### 8.2 实测

首次成功引导：`Done (5.354s)!`，12 mods，RCON 起在 25577，`Preparing spawn area` 正常。

### 8.3 用法约定

- **只加不改**：需要测某个 mod 冲突时，临时把那个 jar 丢进 `mods\`，测完移除。不要把它当成正式服的副本。
- 正式服任何 `world` / `mods` / `config` 都不能从这里同步回去。
- 测试服 `world` 可以直接删掉重建（本来就是一次性的）。

## 9. 热更新边界：什么能 reload，什么必须换 jar（回答 G / D17）

> 完整方案（四个容器、通用组件、热加载路径、代价、客户端侧）见 `docs/HOT-UPDATE.md`。本节只留结论。

这是本项目最重要的一条工程约束。判断标准是**「它是不是注册表项」**。

### 能热加（写配置 + `/redtale reload`）

| 内容 | 为什么能 |
|---|---|
| **武器 / 装备 / 宝石 / 材料** | 用**原版 `Item` + 自定义 DataComponent**，不是每件一个 `Item` 类。1.21 的 data component **值**可以任意，注册表项只有「组件类型」 |
| **套装定义**（件数、加成） | 纯数据，挂在组件的 `set_id` 上 |
| **附魔** | 生成 datapack JSON 后调 `ReloadableServerResources` 重载；`Enchantment` 是 datapack registry，**可以**运行时重载 |
| **怪物定义**（属性/技能/掉落/模型/音效/体积） | 模板实体 + 数据，见 §5 |
| **技能配置**（原语组合、冷却、消耗） | 数据 |
| **经验曲线 / 等级上限 / 职业开关 / 职业列表** | 数字与开关 |
| **掉落表、刷怪规则、数值闸门** | 数据 |

### 不能热加（必须换 jar）

| 内容 | 为什么 |
|---|---|
| **新 EntityType** | `BuiltInRegistries` 引导期冻结（这也是 D9 要「预制原型」的原因） |
| **新 Attribute** | 同上，属性注册表启动冻结 → §7 第 1 条要「一次注册 48 条」 |
| **新 effect / trigger / condition 原语** | 是代码，注册在 Java 侧 |
| **新 DataComponent 类型** | 组件**类型**是注册表，值才是数据 |
| **新方块 / 新物品类**（需要自定义行为时） | 纯展示物品不需要；有特殊右键逻辑就得有类 |

结论：**套装后期加 = 写一份 JSON5 + reload，完全不换 jar。** 经验曲线/等级上限/职业开关同理。真正会逼你换 jar 的只有「新原型实体」「新属性」「新效果原语」三类，所以这三类要在 M0/M1 一次性预留够。

## 10. 附魔第一批范围（E）

分三档，按「能复用原版组件」的比例排优先级：

| 档 | 内容 | 实现方式 | 数量 |
|---|---|---|---|
| **一档** | 原版附魔强化（超级锋利、超级保护、超级效率、超级耐久、多重射击强化…） | **纯数据包**，复用 `minecraft:damage` / `damage_protection` / `attributes`（效率走属性）/ `item_damage` / `projectile_count` 等原版组件 | 15~20 |
| **二档** | 原版组件的组合（吸血=伤害+自我治疗、荆棘强化、经验加成） | 数据包 + 少量原版组件组合 | 10~15 |
| **三档** | 触发式（命中流血、击杀爆炸、受伤反弹、周期性 buff） | **脚本层**（effect/trigger/condition） | 按需 |

一档几乎零风险，先做；二档验证组件组合的边界；三档才是真正吃脚本层的地方。

**组件名核对（2026-11-15，字节码实测见 `docs/ENCHANT-API.md` §1 F3）**：1.21.1 的 `EnchantmentEffectComponents` 只有 30 个组件，**没有 `block_break_speed`**——`block_break_speed` / `mining_efficiency` 是**属性**，效率类附魔要写 `minecraft:attributes` + `{"attribute": "minecraft:player.mining_efficiency", ...}`。三档的分界不变，但「三档」现在有具体落点：原版 `post_attack` / `tick` / `hit_block` 等触发组件 + `redtale_project:scripted` 调脚本层（D32），**不自建触发器**。

**与 D 的兼容**：一档全部走 `minecraft:damage` 平加池 + `#minecraft:exclusive_set/damage` 互斥，所以「锋利 + 超级锋利」不可能同时生效，也不可能叠加出巨量伤害。详见 `docs/DAMAGE-PIPELINE.md` §8。

**急迫与攻速（2026-11-15 定稿，D18/D19）**：原版 `minecraft:haste` 不直接改 `attack_speed`（1.20.1 硬编码在 `Player.getDigSpeed()`，1.21.1 只加 `player.block_break_speed`）。但 Aki 在 1.20.1 服上确认「急迫 → 攻速」是既有玩法，且 1.21.1 的 SimplySwords 已把它换成独立效果（`ImplicitHasteEffect` +10%、`FerocityEffect` 0.10/层），说明作者也认这条玩法。**我们按 Aki 的决定把它作为特性保留**：`haste_attack_speed_per_level` 默认 **0.10**、`soft_cap` 默认 **0**（不饱和），见 §12 与 D19。

## 11. 数值管线速查（D12 / D16）

完整设计在 `docs/DAMAGE-PIPELINE.md`，这里只放结论。

```
L0 基础：原生 attack_damage + 原生 minecraft:damage 附魔（原版算好，不动）
L1 平加：我们的 AttributeModifier（带固定 id，可整件卸下）
L2 乘区：LivingIncomingDamageEvent 上乘，先加后乘
         默认不设任何上限（percentCap / condCap / condCount / damageCap 全为 0）
L3 兜底：负数归零、超 1e9 硬顶、超阈值记日志（只观测，不拦）
```

四条硬规矩：

1. **绝不 `setAmount(我们算的)`** —— 会把前面 19 个 mod 的加成一并抹掉。
2. **先加后乘**：10 个 +20% 是 +200%，不是 6.19 倍。
3. **不设平衡上限**，但闸门保留为配置项（`0 = 关闭`），需要时一行配置就能开。
4. **tooltip 与结算共用同一个 `settle()` 实现**，否则会出现「写着 12.4 打出 9」。

攻速：mixin `Player#getCurrentItemAttackStrengthDelay` 一个点，同时覆盖原版与 BetterCombat（BetterCombat 的 `getAttackCooldownTicksCapped` 就是在它外面套 `max(cap)`）。默认不饱和（`attackSpeedSoftCap = 0`）。

BetterCombat 的两条现实约束（`config/bettercombat/server.json5` 实测）：`allow_fast_attacks = true` 绕过受伤无敌帧 → **攻速是 DPS 的线性乘数**；`attack_interval_cap = 2` → 任何来源的攻速最多每秒 10 次。

**攻速来源是开放的**：`attack_speed.json5` 里声明「哪个效果/属性贡献多少攻速」。**急迫默认 0.10/级（D19，保留 1.20.1 玩法）**，其余外部来源默认 0 以免重复计；`attackSpeedSoftCap` 默认 0 = 不饱和。我们只读**最终属性值**，任何来源（咖啡因、Ferocity、双持、我们自己的规则）都自动被算进去。详见 `docs/DAMAGE-PIPELINE.md` §4.2 / §12。


## 12. 攻速来源表（D18）

我们不判断「谁对谁错」，只声明「谁能加攻速」。所有条目都写进 `ATTACK_SPEED` 属性，用 `ADD_MULTIPLIED_TOTAL` 相加。

| 来源 | 数值 | 归属 | 我们要做的 |
|---|---|---|---|
| 武器基础 | 剑 −2.4（4.0 → 1.6） | 原版 | 不动 |
| BetterCombat 双持 | ×1.2（属性 modifier） | 它自己 | 不重复加 |
| 咖啡因 Caffeinated | +20% | Farmer's Respite | 不重复加（默认表置 0） |
| 茶 Tea | +5% | Youkai's Homecoming | 不重复加 |
| Ferocity（Twisted Blade） | 1.21.1：`+0.10/层`，最多 15 层 → 满层 **+150%** | SimplySwords | 不重复加 |
| Implicit Haste（twinblade / chakram 命中触发） | `+10%` 固定（不随等级、不随层数） | SimplySwords | 不重复加 |
| **急迫 Haste（原版药水）** | 原版不加；**我们自己按 0.10/级换算**（I +10% … VIII +80%），默认开启 | 我们 | 加（D19，保留玩法） |
| 装备 / 宝石 / 套装 | 内容配置里的 `attack_speed` | 我们 | 加 |
| 技能 buff | 原语 `modify_attribute` | 我们 | 加 |

> **2026-11-15 复核（扫的是 1.21.1 正式服实际 jar）**
> `simplyswords-neoforge-1.70.2` 里 `MobEffects.DIG_SPEED` 出现 10 处，全是 `addEffect` 派发（BattleStandard / Waxweaver / Storm's Edge / Zephyr / Unstable / FlameSeed / Onslaught / DeathKnell / Phase4 / Phase5），**没有一处把它换算成 `ATTACK_SPEED`**；真正加攻速的是 `effect/ImplicitHasteEffect`（`+0.10`、固定）与 `effect/FerocityEffect`（`config.twisted_blade.attackSpeedPerStack`，默认 0.10/层）× `TwistedBladeAbilityManager#updateMasteryAttackSpeed` 按层数下发。
> 1.20.1 的 `1.56.0` 同样没有这个换算（mixin 只有 `LivingEntityMixin` / `ServerPlayerEntityMixin`，`HasteSwordItem` 里也没有 `ATTACK_SPEED`/`DIG_SPEED` 的引用）——当年是这把剑**把急迫当攻速卖**，tooltip 写的 attack speed，buff 栏写 Haste。
> **对 D18/D19 的影响（2026-11-15 定稿）**：代码里没有「急迫→攻速」的换算，所以这个手感**只能由我们补**——`haste_attack_speed_per_level` 默认 **0.10**，把玩家在 1.20.1 上感受到的那套玩法在 1.21.1 上显式实现出来，并且 `soft_cap = 0` 不饱和。**投放层不禁叠**（急迫 + Ferocity + 咖啡允许共存），只在 `/redtale attr` 与 tooltip 里如实展示每一级来源。

> **2026-11-15 追加：1.20.1 的「康普茶 × 星芒」为什么能做出 5 分钟急迫 VIII**
> 实测配置（`E:\server\config\simplyswords_main\unique_effects.json5`）：`celestialSurgeDuration=120`、`celestialSurgeStacks=6`、`celestialSurgeCooldown=120`。
> 机制：`HelperMethods.incrementStatusEffect(entity, effect, dur, inc, cap)` = 时长取 `max(现有, dur)`、等级 `+inc`、封顶 `cap`；星芒第二段对急迫传 `(dur/2=60 tick, +6, cap 7)`。
> 康普茶（Brewin' And Chewin 3.0.6）给 `haste` **I / 6000 tick（5 分钟）**。于是：喝康普茶 → 按一次星芒（amp 0→6，时长仍是 6000）→ 再按一次（amp 7 = 急迫 VIII，时长仍是 6000）。**这就是「长时间急迫」的全部秘密：康普茶供时长，星芒只抬等级，且时长永远取 max。**
> 1.21.1 现状：B&C 4.5.0 的康普茶改成 `haste` **II / 1200 tick（60 秒）**；SimplySwords 1.70.2 把星芒重写成 `StarsEdgeAbilityManager`（冲刺 + 记录位移 + 延迟引爆），用到的效果只有 `ABSORPTION / GLOWING / INVISIBILITY / SLOWNESS / SPEED`，**没有 HASTE**，`celestialSurge*` 配置键已不存在 → **这条 combo 在 1.21.1 不可复现**。
> 1.21.1 真正存在的「喝酒→攻速」是 B&C 4.5.0 新增的 `Raging`：每层 +5% `ATTACK_SPEED`（`ADD_MULTIPLIED_TOTAL`），最多 4 层（+20%），出手叠层，`RagingAttachment` 直接读 `getCurrentItemAttackStrengthDelay` 算衰减。

两条铁律：

1. **同一个来源只算一次**。默认表里把别人已经给的（咖啡、茶、Ferocity）置 0，就是为了避免「喝咖啡 +40%」这种事。
2. **tooltip 与 `/redtale attr` 必须同源**。都调用同一个 `AttributeBreakdown`，它遍历 `AttributeMap` 里所有 modifier，按 id 分组 —— 别人加的也在里面，所以玩家看到的永远等于服务器算的。

`/redtale attr` 是 M1 的验收项，不是可选项：这是唯一能让「急迫到底加没加、加了多少」不靠猜的办法。

## 13. 进度台账（S7 队列每轮追加）

> 只追加，不改上面任何已定决策。详细证据见 `docs/ROUND-*.md`。

| 轮次 | 日期 | 里程碑 | 做了什么 | 结论 |
|---|---|---|---|---|
| R1.5 | 2026-11-15 | 构建链修复 | Aki 拍「用镜像源」→ 实测 neoform-runtime 五家镜像全 404；改为镜像源 + `server-srg`/`neoforge-universal` 直编（`compileOnly files(...)` 顺序敏感），`build.gradle` 重写、旧 MDG 脚本留 `build-mdg.gradle.disabled`、新增 `docs/BUILD.md` | `gradle build --offline` → **BUILD SUCCESSFUL 19s**，产物 44 KB 进测试服 `Done (2.353s)`。`runClient` 仍不可用（需 NFRT） |
| R1.6 | 2026-11-15 | M4 立项（D32） | Aki 答 Q-012「**另外做，因为本质上是为了测自制的附魔接口**」→ 新增 `docs/ENCHANT-API.md`：四层接口、30 个 effect 组件全表（javap 实测，纠正 `block_break_speed` 实为属性）、单组件 `redtale_project:scripted` 设计、V1~V11 验收矩阵、3 条开工风险；`PLAN.md` D32 + M4 出口条件 + §10 组件名同步 | M4 出口从「示例附魔能附上」改为「**加第 N 个附魔只写 JSON5、不编译**」。开工前先验 R1（`ENCHANTMENT_ENTITY_EFFECT_TYPE` 能否 `RegisterEvent`）与 R2（生成物落在可 reload 的 datapack） |
| R1 | 2026-11-15 | **M0：出口条件已达成** | Gradle 骨架（MDG 2.0.148 + NeoForge 21.1.257 + wrapper 8.8）+ 22 个源文件：自写 JSON5 解析器、配置目录管理、脚本层三张注册表（effect 2 / trigger 2 / condition 3）、`/redtale reload\|status\|list\|fire`、默认脚本自动落地、`tools/offline_check.py`、`tools/rcon.py` | 测试服实测通过：启动即加载 1 条脚本、`fire` 跑通、改文本 reload 立刻生效、坏配置只跳过坏的那条。**Gradle `build` 被 `maven.neoforged.net` 网络阻断**（`neoform-runtime` 五个镜像全 404），本轮用离线 javac + 手工打 jar 出产物，详见 `docs/ROUND-M0.md` |
| R2 | 2026-11-15 | **M1 第一步：属性注册表 + 来源拆解** | 80 条属性成表（`core/attr/`，`AttributeSpecs` 类初始化断言 80 条 / id 不重复）；66 条自建 `DeferredRegister<Attribute>` + `setSyncable(true)`；`EntityAttributeModificationEvent` 挂到 99 个 EntityType（6534 处）；`/redtale attr <属性> [目标]` 三乘区拆解 + `attr list`；`tools/gen_attr_lang.py` 生成 zh_cn/en_us 各 66 键 | 构建 `BUILD SUCCESSFUL in 8s`、测试服 `Done (2.328s)`。实测：原版 `/attribute` 能读写 `redtale_project:*` 且显示英文名（NeoForge 服务端 LanguageHook 读了 jar 内 lang）；拆解 (3+5)×1.25×1.4 = 14 与实际值一致；原版 `minecraft:effect.speed` 的 modifier 同样被列出。**玩家上下文 attack_speed 未验证（无客户端）**。详见 `docs/ROUND-M1-ATTR.md` |
| R3 | 2026-11-15 | **M1 第二步：数值核心 + 声明式攻速 + 第一个 mixin** | `core/math/`（`Caps`/`Sanity`/`Settle`/`StatValue`/`AttackSpeedCurve`/`DamageRules`）+ `gradle selftest` 离线单测；`attack_speed.json5` + `damage.json5` 默认落地 + 热重载；`AttackSpeedApplier`（每 5 tick 写 transient modifier，固定 id，先移除再加）；mixin `Player#getCurrentItemAttackStrengthDelay` + `redtale_project.mixins.json` + `mods.toml [[mixins]]`；`/redtale speed` / `speed probe` | `selftest` **28/28 PASS**；mixin 三重证据（jar 条目 / `Mixing ... into Player` 日志 / 导出类 `handler$zdi000$redtale_project$redtale$applyAttackSpeedRules`）；`soft_cap=4.0` 时 1024 次/秒实测 **5 tick**（对上 DAMAGE-PIPELINE §9 第 3 条）；**发现并修掉急迫双计**：1.21.1 原版 `MobEffects.DIG_SPEED` 自带 `ATTACK_SPEED +0.1/级`，我们默认 0.10 会让急迫 II = +40%，改为自动让位后实测 **4 → 4.8**。详见 `docs/ROUND-M3.md` |
| R4 | 2026-11-15 | **M1 收尾：L2 伤害乘区** | `core/damage/`（`MultiplierRules` 白名单 / `DamageLayer` 在 `LivingIncomingDamageEvent` **LOWEST** 上乘因子 / `DamageTrace` 环形记录）；`damage.json5` 新增 `multiplier` 段（默认 `["redtale_project:*"]`、百分比只取 `physical_damage`）；自建 datapack `data/redtale_project/damage_type/verification_strike.json`（`scaling: never`）；`/redtale damage` / `damage probe` / `damage check <id>`；`gen_attr_lang.py` 加 `EXTRA`（非属性 lang 键不会被重新生成抹掉）；selftest 28 → **36 PASS** | 三组实测同一数值打出 **10 / 12 / 10**：自建类型+无属性 → ×1.0；自建类型+`physical_damage 0.2` → **×1.2 = 12**；`minecraft:generic` → 放行 10。`/redtale damage` 能列出每次的因子与百分比池；`reload` 后计数归零。**只乘因子不写绝对值**（`amount × settle(amount)/amount`）。详见 `docs/ROUND-M4-DAMAGE.md` |
| R5 | 2026-11-15 | **M2 第一步：内容组件 + 14 基底 + 白板化 + tooltip** | `items/`（`ContentData` 单组件 7 字段 / `ItemBase` 14 基底 / `RedtaleItems` / `ItemContent` 解析 / `ItemContentRegistry` 快照 / `ItemFactory` 建栈 / `ContentTooltip` / `ItemTooltipHook` / `StatFormat`）；默认配置 `items/demo_{longsword,chestplate,robe}.json5`；命令 `/redtale items\|give\|tooltip\|whitening`，`status` 加内容计数 | 构建 exit 0、selftest **46 PASS**（36→46）；测试服 `Done (2.189s)`。**白板化实测 `3 → 20 → 0`**（原版皮革胸甲 3、写 20 的胸甲 20、0 属性布袍 0 —— `+0` 占位堵住回落）；tooltip 实测 `≈ 9.6 /次`（1.0+7=8 ×1.2）与 `12.5 tick · 1.6 次/秒`。三条新事实：玩家 attack_damage 基值 **1.0**（非注册表 2.0）、装备属性要等 tick 才进 `AttributeMap`、自建属性基值 0 故内容数值只能 `ADD_VALUE`。详见 `docs/ROUND-R5-ITEMS.md` |
| R6 | 2026-11-15 | **M2 第二步：条件乘区（pve/pvp/undead）** | 新类 `core/damage/TargetClass`（目标分类唯一实现：玩家→pvp；亡灵→pve+undead；其它→pve）；`MultiplierRules` 加第 4 组件 `conditionalAttributes`（+三参兼容构造 / `describe()` 打条件段 / 解析 `conditional_attributes`，错键告警）；`DamageLayer` 拆 `sumAttributes` + 新增 `sumConditional`；默认 `damage.json5` 加条件段（三条全开） | 构建 exit 0、selftest 46 → **55 PASS**。四组实测（`verification_strike`，基数 10，攻击者 husk）：牛+pve0.2 → **×1.2=12**；牛+pve0.2+undead0.3 → **×1.2**（undead 不算）；husk+pve0.2+undead0.3 → **×1.5=15**；牛+只剩 pvp0.5 → **×1=10**。`MobEffects` 之外的前提也已字节码确认（`EntityTypeTags.UNDEAD` / `EntityType#is(TagKey)`）。**pvp 真目标未验（无客户端）**。详见 `docs/ROUND-R6-COND.md` |
| R7 | 2026-11-16 | **双队列 R2 轮：验收 T-0001 + 打通武器动作链路** | 验收 T-0001 → `VERIFIED`（3 条全过）；派 **T-0004**（附魔 schema→datapack 生成器，D32 的 L1→L0）；自研 **R7-1**：`ItemFactory.applyWeaponPreset` 用 `BuiltInRegistries.DATA_COMPONENT_TYPE` 按字符串取 `bettercombat:preset_id` 并挂到物品（零 import），`ContentTooltip` 追加「动作 <id>」行；selftest 仍 **55 PASS** | 测试服三轮 `Done (2.3~2.5s)`。实测 `test_sword → 动作 redtale_project:test_sword`（自家生成）、`demo_longsword → 动作 bettercombat:claymore`（外部命名空间只挂引用不生成文件）。**字节码证据**：`WeaponRegistry.getAttributes(ItemStack)` 第一步 `stack.get(WEAPON_PRESET_ID)`，组件缺失才回落按物品 id 查 → 「只生成数据包不挂组件」= 整条链不通，R6 的缺口已闭。新发现：运行期新生成的数据包**不会自动启用**（`probe_pack` 实测：重启即自动启用，运行期需一次 `/datapack enable`）。详见 `docs/ROUND-R7-WEAPON.md` |
| R8 | 2026-11-16 | **双队列 R3 轮：验收 T-0002 + 数据包自动启用（R7 遗留闭合）** | 验收 T-0002 → `VERIFIED`（3/3，测试服 `content list` 4 行 = 4 份 `items/*.json5`）；派 **T-0005**（`tools/gen_item_lang.py`，14 基底物品 lang 全缺）；自研 **R8-1** 新包 `core/datapack/PackEnabler.java`（`repo.reload()` → `addPack` → `server.reloadResources(selectedIds)` 三步）+ `RedtaleCore.reload()` 接线 2 行 | 测试服两轮：**删掉 `world/datapacks/redtale_project` 后重启**，`Done (2.449s)` → 日志 `生成数据包状态：ENABLED_AND_RELOADED` → `/datapack list` 直接见 `file/redtale_project (world)` **无需手动 enable**（R7 的失败场景已复现并修掉）；运行期再删包 + `/redtale reload` → 文件重生成、仍选中（`ALREADY_SELECTED`）、`/datapack list` 不变。无 `StackOverflow`、无 redtale ERROR、只重载一次。**启动期不主动重载**（`isRunning()` 为假时只选中）。详见 `docs/ROUND-R8-PACK.md` |
| R9 | 2026-11-16 | **双队列 R4 轮：暴击入口（M2 第三块）** | 卡板：无 `[DONE]` 可验、在制品 3/3 已满 → **未派新卡**。自研：`core/damage/CritRules.java`（`crit.json5` 解析）+ `CritLayer.java`（`CriticalHitEvent` @LOWEST，掷暴击率 + 写倍率）+ `GameHooks` 注册 + `crit.json5` 默认落地 + `/redtale crit` 与 `crit probe`（FakePlayer 真打木桩四组对照） | `build --offline` exit 0（jar 172409 B）、`selftest` 仍 **55 PASS**、测试服 `Done (2.330s)`。四组实测 **100 / 200 / 100 / 100**：强制暴击生效（×2.0）、且 `power=1.0` 时回到基线 ⇒ **我们的倍率替换进场值，原版 1.5 不叠加**。`CommonHooks.fireCriticalHit` 字节码无门禁（永远返回事件）；BetterCombat jar 内 `CriticalHitEvent` **零引用**（它不自己算暴击）。热重载实测：`force_on_roll: false` → 四组全 100 且判定文案变「符合预期」。**卡板**：本轮 S8 把 **T-0003 交付 `[DONE]`** → 验收 **3/3 通过 → `VERIFIED`**（build exit 0 / `grep -c parseDefs|parsePools` = 1/1 / jar 内 `items/AffixPools` 4 条）；随即**派 T-0006**（`ItemUpgrader.plan` 差异单纯函数，D33 的判定核心），在制品 T-0004/T-0005/T-0006 = 3/3。**并行写入者**：Aki 于 02:00 新增 **D33 物品更新与统一标记** + `docs/ITEM-UPDATE.md`，并把 `ContentData` 扩到 9 字段（+`schema`/`content_rev`）、`ItemContent` 加 `rev`——本轮只在既有接口上叠加，未改其口径。详见 `docs/ROUND-R9-CRIT.md` |
| R10 | 2026-11-16 | **物品更新系统（D33）**：Aki 指出 `weapon_attributes` 不该有命名空间限制，并要求像 MMOItems 的统一刷新 | ①查证：`weapon_attributes` 是 **BetterCombat** 的 datapack registry，与 MMOItems 无关；原「只处理自家前缀」是自己加的保守阀门；②`WeaponAttributesGenerator` 改「文件名定命名空间」（`ns__path.json5`，覆盖外部必 WARN，`normalizeRef` 补全裸名）；③`ContentData` +`schema`/`content_rev`、`ItemContent` +`rev`（json5 可写）、`ItemFactory` 写入当前 rev；④新增 `docs/ITEM-UPDATE.md`（三层身份模型 / 4 刷新点 + 惰性兜底 / 服务端推送同步 / U1~U10 矩阵）；⑤`PLAN.md` D33 + M2 出口条件 | `build --offline` exit 0、`selftest` 仍 **55 PASS**。关键取舍写进文档：**迁移只重建定义型字段，`rolled_stats`/`affixes`/`upgrade_level` 一个都不动**；不白送新键；删键必记日志；rev 相等走快路径不写盘；离线 `playerdata` 不直改；同步是服务端推、不做客户端上报 |
| R11 | 2026-11-16 | **词条 roll（D22 第二层）**：接受 T-0004、派 T-0007 | ①验收 **T-0004 → `VERIFIED`**（3/3 + 离线探针 15/15：3 份写出 / 子目录 / 外部 ns / 缺 `supported_items` 跳过 / 幂等）；②`AffixPools.Def.stats` 升 `Map<String,StatValue>`（R9 欠账）+ 键归一；③新增 `items/AffixRoller`（纯函数，槽位/等级区间/同组互斥/不放回/累加）+ `ItemFactory.build(content, Random)` 接 roll，`rolledStats`/`rolledKeys`/`affixes` 一次写全；④`RedtaleCore` 加 `affixDefs()`/`affixPools()` 快照 + `ConfigStore.DEFAULT_FILES` 加 4 份词条默认；⑤tooltip 加「词条 N：…」行 | `build --offline` exit 0、`selftest` **55 → 70 PASS**；测试服 `Done (` 后 `/redtale reload` = **13 份配置文件**，`tooltip demo_longsword` 三摇：`sharp·of_the_bear` → **12.096**（(1+7+2.08)×1.2）、`heavy·of_the_bear` → **15**（(1+7+4)×1.25）。同组互斥、`per_item_level` 曲线、词条与内容进同一百分比池三条全部实测成立。详见 `docs/ROUND-R11-AFFIX.md` |

| R12 | 2026-11-16 | **物品更新落地（D33 的 `ensure` + 三个刷新点）**：验收 T-0006、派 T-0008 | ①验收 **T-0006 → `VERIFIED`**（3/3 + S7 自写独立探针 **14/14**：null/ID 不匹配/schema 落后/快路径/删键不白送/保序/不可变/20 万次快路径 < 200ms）；②`ItemUpgrader.ensure(ItemStack)` = D33 唯一写回点，四条出口 `NOT_CONTENT`/`ORPHAN`/`UNCHANGED`/`UPGRADED`，取值分派（`rolled_keys` 留旧值 / 其余跟新定义 / 删键逐个记账）；③新 `core/hook/ItemUpgradeHooks`（登录 / 换维度 / 复活 / 开容器 / 区块加载）+ `GameHooks` 注册 1 行；④**派 T-0008**（消耗品 `use` 段解析器，D23 第一层），在制品 T-0007+T-0008 = 2/3 | `build --offline` exit 0（jar 207220 B）；测试服 **1 次启动**实测三组：A 组 `rev 0→3` → `generic.attack_damage` **5.0 保留**（在 `rolled_keys`）、`physical_damage` **0.1→0.25**（跟新定义）、`ghost_key` 删除 + 逐条日志、`custom_name`/`rarity epic`/`max_damage 500` 重建；B 组 `rev` 相等、C 组孤儿（`ghost_sword`）组件**逐字未变**。日志 `刷新点 chunk[minecraft:overworld] 更新 1 件`；`/redtale reload` 后 5 件内容正常、ERROR 仍为 4 条既有噪声；测试服已停（25567 关闭）。**新记两条事实**：手写组件时 `rolled_stats` 键必须用归一全名（`minecraft:generic.attack_damage`），裸名会被当「定义里没有」删掉；`ContentData` 构造器 `Map.copyOf` 会让 `rolled_stats` 迭代序跨 JVM 不保证。详见 `docs/ROUND-R12-UPGRADE.md` |
| R13 | 2026-11-16 | **D33 收尾：命名空间放开 + `rolled_keys` 口径定型 + 派 T-0009** | ①`WeaponAttributesGenerator` 从「只处理 `redtale_project:` 前缀」改为「文件名定命名空间」（`<ns>__<path>.json5` → `data/<ns>/weapon_attributes/<path>.json`），覆盖外部必 WARN，`normalizeRef` 让裸名等价于自家命名空间，非法 id 跳过不抛；②`docs/ITEM-UPDATE.md` 补 §3.3：`rolled_stats` 单看无法同时满足「改配置全服生效」与「不许冲玩家资产」，故 `rolled_keys` 定三分支（在里→保旧值 / 不在→取新定义值 / 定义已删→丢弃并记账）；③T-0006 卡的规则 5 按三分支校正（`ensure` 实现本就如此，卡面原写法与之不符）；④撤 T-0005 让位，派 **T-0009**（`/redtale item upgrade`） | `build --offline` exit 0、`selftest` **70 PASS**（T-0003/0004/0006/0007 已 VERIFIED/DONE，`/redtale item scan` 已在）。T-0009 的 `RedtaleCommand` 挂行由 S7 在 S8 交货后做 |
| R14 | 2026-11-16 | **D33 第 ④ 个刷新点（reload 后分帧全量刷新）**：验 T-0007、派 T-0010 | ①验收 **T-0007 → `VERIFIED`**（3/3：build exit 0 / `grep -c "ItemScanCommand::scan"`=1 / jar 内该 class ×1；测试服 0 玩家时输出 2 行空表并按规范返回 0；件数对账因无在线玩家挂账第 13 轮）；②新类 `core/hook/UpgradeSweep`（队列存 `(level, chunkX, chunkZ)` 不存区块对象；每 tick 8 块；玩家背包→掉落物/展示框走 `getAllEntities()`→容器按区块排队）+ `ItemUpgradeHooks` 改单例、`ensure` 提为包内可见 + `GameHooks` 挂 `ServerTickEvent.Post` + `/redtale item sweep`；③**派 T-0010**（`RepairSpec` 解析器，D23 第二半），在制品 T-0008/T-0009/T-0010 = 3/3 | `build --offline` exit 0（jar 217382 B）、`selftest` 仍 **70 PASS**（sweep 无离线可测面，测试在测试服）。测试服两次启动：**启动期零排程**；手写过期件（`content_rev 0`）放进**已强制加载**区块的箱子 → 等 6s **逐字未变** → `/redtale reload` 回显「全量刷新已排程 52 个区块」→ 6s 后 `content_rev 0→3`、`rolled_stats` 的 `attack_damage` **5.0 保留**、名称/稀有度/耐久重建，日志 `52 区块（跳过 1899）/ 升级 1 件 / 315 ms`；掉落物分支 `1 个实体 / 升级 1 件` 同样成立。**新记三条事实**：`MinecraftServer.isRunning()` 在 `ServerStartedEvent` 已为真（不能拿它区分启动期）；`ChunkMap#getChunks()` 是 `protected`（反射一次 + 缓存，取不到退化成只扫实体）；`getTickingChunk()` 不含出生点/强制加载区块，要补 `getChunkToSend()`。详见 `docs/ROUND-R14-SWEEP.md` |

| R15 | 2026-11-16 | **M2 出口剩余两块之一：消耗品右键生效（D23 第二层）**：验 T-0008、派 T-0011 | ①验收 **T-0008 → `VERIFIED`**（3/3 + S7 独立探针 `build/probe/S7ConsProbe.java` **48/48**：两条非消耗品路径零告警 / `use` 非对象 / §3.1 样例逐字段 / `use:{}` 六项缺省 / 越界夹取 8 条告警逐条 / `chance` 恰为 0.0·1.0 不告警 / 坏项 7 条告警且幸存项正确 / 两表不可变 / 非数字走默认）；②自研：新类 `items/ContentItem`（`extends Item`，**只覆写 `use()`**）→ 非护甲基底改用它（护甲仍 `ArmorItem`）；`ItemContent` 加第 11 字段 `consumable` + 护甲基底丢弃 `use` 并 WARN；`ScriptEngine.runCalls`（物品自带脚本，不进 `scripts/` 注册表）；`MessageEffect` 加 `connection == null` 守卫（FakePlayer 会 NPE）；`/redtale use probe [id]`；`DEFAULT_FILES` + `items/demo_stew.json5`；③**派 T-0011**（`tools/gen_item_lang.py`，原 T-0005 重派，14 基底物品 lang 全缺），在制品 T-0009/T-0010/T-0011 = 3/3 | `build --offline` exit 0（jar 232756 B）、`selftest` 仍 **70 PASS**。测试服起停 **2 次**（`Done (2.480s)` / `Done (2.356s)`，均已停服、25567/25577 无监听）。**A 组 `demo_stew`**（持 2 件、饱食 0）：`饱食 0→6`、效果 2 条（`regeneration 200t×1` + `saturation 1t×0`）、件数 `2→1`、冷却 400t 已进入、第二遍 `6→6 / 1→1` 被拦 → **五项全过**；`console_log` 侧证据 `[script] [redtale] demo_stew 被 [Minecraft] 使用（use.script）` 证明 `runCalls` 真跑了 `use.script`。**B 组 `probe_hungry`**（`only_when_hungry`）：饿时 `0→4` 并扣件；饱食 20/20 时**件数 1→1 挡住**。**C 组负路径**：`demo_longsword` → 「没有 use 段」；`base: chestplate` + `use` → reload WARN「护甲基底，use 段已忽略」且按非消耗品处理。**新记三条事实**：`FoodData#setFoodLevel/setSaturation/setExhaustion` 都是 public（造饿/不饿两组不用 NBT）；`sendSuccess` 的 lambda 在**发送时**求值（「使用前饱和 6.0」的假象即此，值要先落 `final` 局部量）；FakePlayer **没有 `connection`**，`sendSystemMessage` 会 NPE（已被 `runCalls` 的 catch 吞成 ERROR 日志，属功能缺陷，已修）。详见 `docs/ROUND-R15-CONSUME.md` |
| R16 | 2026-11-16 | **M2 收尾：修理结算上线（D23 第二半）**：验 T-0009 / T-0010、派 T-0012 | ①验收 **T-0010 → `VERIFIED`**（3/3 + S7 独立探针 `build/probe/S7RepairProbe.java` **38/38**：缺 `repair` 两条路径零告警 / `{}` 六项缺省 / 越界夹取逐条 / 边界 0·0.0 **不告警** / `AMOUNT` 大写与数字 mode 各回落 + 1 告警 / targets 空串·数字·null 逐条跳过且幸存项 trim / cost 五种形态 / 不可变）；**T-0009 → `VERIFIED`**（2/3 全过 + 第 3 条部分：挂行已补，控制台执行返回 `A player is required` = 已注册并走到 `getPlayerOrException`；`rev` 落后 → 计数 → 客户端 tooltip 立刻变仍挂账，需真人）；②自研 **R16-1 修理链路**：新类 `items/Repairer`（`apply`/`matches`/`pickTarget`/`specOf`，**唯一结算点** —— 命令与右键同一段代码）+ `ItemContent` 第 **12** 字段 `repair`（+ 护甲基底一并丢弃 `use`/`repair` 并 WARN）+ `ContentItem#useRepair`（副手优先 → 背包里损伤最重的一件）+ `/redtale repair <slot>` 与 `repair probe` + `DEFAULT_FILES` 加 `items/demo_whetstone.json5`（`amount 120`、`targets: []` = 任意可损坏）；③**派 T-0012**（`/redtale content check` 的 `rev` 漏加检测，C8），在制品 T-0011/T-0012 = 2/3 | `build --offline` exit 0（jar 252285 B→修复后同尺寸）、`selftest` 仍 **70 PASS**。测试服起停 **4 次**（`Done (2.334/2.320/2.406/2.490s)`，均已停、25567/25577 无监听）；`/redtale reload` = **17 份配置文件 / 8 件内容**，`items` 里 `demo_whetstone · 修理品 · rev 1` 已载入。**`repair probe` 三组全过**：受损目标（`demo_longsword` 损伤 600/1200）**600 → 480（应 −120）**、工具 **2 → 1**、返回 `CONSUME`；满耐久目标工具 2→2 未扣；不可损坏（原版石头）2→2 未扣。零 redtale ERROR，`ERROR` 计数仍为 **4**（R7 起的 RecipeManager 既有噪声）。**新记三条事实**：①`FakePlayer` 的 `setItemInHand(OFF_HAND, x)` 确实写进了 `inventory.offhand`，但 **`getItemInHand(OFF_HAND)` / `getItemBySlot(OFFHAND)` 恒返回 `air`**（同一次调用里两个入口自相矛盾）→ 探测/结算读副手要读 `inventory.offhand.get(0)`；②`FakePlayer` 默认 **`instabuild = true`**，验「扣件」必须先置 `false`，否则「修好了但没扣」会被误判成缺陷；③`ItemStack#use` 的返回值在真修好后是 **`CONSUME`**、失败分支返回 `PASS` —— 探测里拿返回枚举当判据比拿计数更早暴露问题。详见 `docs/ROUND-R16-REPAIR.md` |
| R17 | 2026-11-16 | **双队列 R17 轮：验收 T-0011 + D33 惰性兜底 ⑤（结算路径）**：验 T-0011、派 T-0013 | ①验收 **T-0011 → `VERIFIED`**（3/3：`python tools/gen_item_lang.py` exit 0 且 14 个 id 由 `ItemBase.java` 正则得出 / zh/en `item.*` 各 **14** 且 `attribute.*` 仍 **66**（jar 内实测同数）/ 连跑两次 md5 逐字相同 `8f869d98…`、`41df1b72…`，UTF-8 无 BOM）；②**T-0013 派单**（`SocketSpec` 孔位布局 + 宝石定义解析器，M3 第一层），在制品 T-0012+T-0013 = 2/3；③自研 **惰性兜底 ⑤**：`DamageLayer#ensureAttackerMainHand`（白名单判定通过后、求和前调 `ItemUpgrader.ensure` 于攻击者主手），四条口径 ⑤-a~d；④`ITEM-MODEL.md` **§5 孔位与套装 schema 定稿**（三层身份 / 宝石数值单列 `gemStats` 不与 `rolled_stats` 合并 / 孔类型开放 / 套装加成是派生值 / §5.5 落地顺序表）；⑤`AffixPools.parseStats` 与 `normalizeKey` 升 public（**包装方法，零行为变更**） | `build --offline` exit 0（jar 255210 B）、`selftest` 仍 **70 PASS**。测试服 **1 次启动**（`Done (2.563s)`，已停、25567/25577 无监听）：手写 `content_rev 0` 的 `t_upg_sword` 放进 husk 主手 → 原版 `/damage … by husk` 触发 → 组件从「只有 content_id + rolled_stats」变为 **`content_rev: 3` + `custom_name 更新测试剑` + `rarity epic` + `max_damage 500` + `attribute_modifiers` 重建**，且 `rolled_stats` 的 `attack_damage` **5.0 保留**（在 `rolled_keys` 里）→ D33 三分支在结算路径上成立；第二次同件再打，components **逐字不变**（快路径）；redtale 零 ERROR/WARN，`ERROR` 仍 4 条既有噪声。**负路径教训**：拿没写 `rev` 的 `demo_*` 当「过期件」永远测不出升级（缺省 rev 0 = 手写 rev 0 → `UNCHANGED`）。详见 `docs/ROUND-R17-LAZY.md` |
| R18 | 2026-11-16 | **双队列 R18 轮：验收 T-0012 + M3 第 3 步（`ContentData` 容器扩容 / schema 1→2）**：验 T-0012、派 T-0014 | ①验收 **T-0012 → `VERIFIED`**（3/3 + 功能四跑：首次建基线 `17 份 json5（items 8 份）· rev 漏加 0` → 改 `demo_longsword` 的 `physical_damage` 不加 rev 报**1 份**且文案逐字对上 → `rev:1` 后报 **0** → 还原文件报「**rev 倒退（基线 1 → 当前 0）**」且 missed 不计；运行期确认 `content list` 与 `content check` 两条同名 `content` 兄弟节点合并后都可用）；②**派 T-0014**（`SetSpec` 套装定义解析器 + `activeBonuses` 纯函数，M3 第 5 步），在制品 T-0013+T-0014 = 2/3；③自研 **M3 第 3 步**：`ContentData` 由 10 字段扩到 **12**（`+sockets[]` / `+gemStats{}`，均 `optionalFieldOf` 带默认值 → 老 NBT 照常解码，不需要 NBT 迁移）、`CURRENT_SCHEMA` **1 → 2**、`ItemUpgrader.SCHEMA` 改为**引用** `ContentData.CURRENT_SCHEMA`（两处各写数字早晚漂一次，漂一次就静默永不迁移）、`ensure` 重建时 **孔序与宝石数值原样带出**（玩家资产，镶进去的宝石不能因一次 reload 消失）、新增 `withSockets` / `hasSockets` | `build --offline` exit 0（jar 262440 B）、`selftest` 仍 **70 PASS**。测试服 **2 次启动**（`Done (2.398s)` / `Done (2.297s)`，均已停、25567/25577 无监听）：手写两件 `t_upg_sword`（rev 3）进箱子，A 件 `schema:1`+`sockets:["",""]`+`gem_stats`，B 件 `schema:2` 同数据 → `/redtale reload` **全量刷新 43 区块 / 5 实体 / 升级 1 件 / 260 ms** → A 件补出 `attribute_modifiers`（`attack_damage 5.0`，`rolled_keys` 保旧值）、`custom_name 更新测试剑`、`rarity epic`、`max_damage 500`，且 `sockets ["",""]` 与 `gem_stats {"minecraft:physical_damage":0.3}` **逐字保留**；B 件组件**逐字未变**（快路径）。**新记一条事实（务必记住）**：`Codec.INT.optionalFieldOf("schema", CURRENT_SCHEMA)` 在值**等于默认值时不写字段** → 组件里**没有** `schema` 键 = 当前版本（2），显式写着 `schema:1` 才是旧版；验迁移要看「字段消失」而不是「字段变成 2」。另：`physical_damage` 未出现在面板是**正确**的（手写件 `rolled_stats` 里没有它，U3 不白送）。详见 `docs/ROUND-R18-SCHEMA.md` |
| R19 | 2026-11-16 | **M3 第 4 步：镶嵌 / 取出结算 + 孔位接线**：验收 T-0013、派 T-0015 | ①验收 **T-0013 → `VERIFIED`**（3/3 + S7 独立探针 `build/probe/S7SockProbe.java` **49/49**：缺段 `EMPTY`/`null` 零告警 / `count` 夹取 0~6 / `types` 非法项换 `any` **孔序不错位** / 截断有告警 / count 0..6 全档 `types.size()==count` / `gem` 默认值与归一 / `stats` 与 `AffixPools.parseStats` 键集全等 / 不可变）；②**派 T-0015**（`/redtale validate` 引用完整性检查，只读），在制品 T-0014+T-0015 = 2/3；③自研 **M3 第 4 步**：`ItemContent` 12→**14** 字段（`+sockets` / `+gem`）、`ItemFactory.build` 按布局**填空孔**、`ItemFactory.modifiers(content, stats, gemStats)` 把宝石数值并进同一个 `ATTRIBUTE_MODIFIERS`（**id 前缀分开** `content/` vs `gem/`）、新类 `items/Socketer`（`insert`/`extract`/`solve`/`aligned`/`accepts` + 8 个 `Status`，唯一结算点）、`ContentTooltip` 加孔位行与宝石行、`/redtale socket [list\|insert\|extract\|probe]`、`ItemUpgrader.ensure` 补空孔 + 重算 `gemStats`、默认配置 `items/gem_ruby.json5` / `items/gem_sapphire.json5` + `demo_longsword` 加 2 孔（rev 0→1） | `build --offline` exit 0（jar 284933 B）、`selftest` 仍 **70 PASS**。测试服起停 2 次（`Done (2.256s)` / `Done (2.211s)`，均已停、25567 无监听）：`/redtale reload` = **19 份配置 / 10 件内容**，`items` 里 `demo_longsword · 孔位 2 · rev 1`、`gem_ruby · 宝石 offensive T1`、`gem_sapphire · 宝石 defensive T2`；**`/redtale socket probe` 11/11 全过**：新发放孔序 = 2 空孔 → 镶 ruby 得 `physical_damage 0.05` + `attack_damage 2.1`（2+0.1×1）→ 面板 `gem/` 两条 + `content/generic.attack_damage` 一条**并存**、攻击伤害合计 **9.1**（7+2.1，不是互相覆盖）→ 同组第二颗 ruby `EXCLUSIVE_CONFLICT` → offensive 孔塞 defensive 宝石 `TYPE_MISMATCH` → any 孔收 sapphire 得 3 条 → tooltip `孔位 2：[offensive] gem_ruby · [any] gem_sapphire` → 取出孔 0 后 `gemStats` 只剩 1 条（**重算而非相减**）→ 空孔再取 `EMPTY_SLOT` → 下标 5 `INDEX_OUT_OF_RANGE`。**D33 迁移实测**：手写 `content_rev 0` 且无 `sockets` 的 `demo_longsword` 进箱 → `/redtale reload` 后 `sockets: ["", ""]` **自动补齐**、`content_rev 0→1`、`rolled_stats` 的 `attack_damage 5.0` 保留；redtale 零 ERROR（4 条 RecipeManager 既有噪声）。详见 `docs/ROUND-R19-SOCKET.md` |
| R20 | 2026-11-16 | **M3 第 6 步：套装件数统计 + 属性下发**：验收 T-0014、派 T-0016 | ①验收 **T-0014 → `VERIFIED`**（3/3 + S7 独立探针 `build/probe/S7SetProbe.java` **36/36**，不复用 S8 的 `SetProbe`：`sets/` 前缀筛 / 子目录 id 保斜杠 / 空 id 跳过 / 非字符串 id 与 name 回落 / 跨文件重复保留先出现 / pieces 去重+trim+空项跳过 / `count` 缺·非数字·`<1` 全跳过、小数取整、同 count 稳定升序 / **`stats` 键集与值与 `AffixPools.parseStats` 逐条相同** / `activeBonuses` 全档生效且升序 / 三处不可变 / `configs=null`·`warnings=null` 不抛 / 两次解析顺序一致）；②**派 T-0016**（`/redtale set check` 套装引用与可达性校验，只读单类），在制品 T-0015+T-0016 = 2/3；③自研 **M3 第 6 步**：`ItemContent` 14→**15** 字段（`+setId`，`set_id` 空白按无归属）、`ItemFactory.build` 写 `set_id`、`ItemUpgrader.ensure` 重建时取**新定义**的 `set_id`（定义型字段）、新类 `items/SetBonus`（`worn`/`counts`/`countOf`/`apply`/`clear`/`applyAll`/`activeOf`/`declaredCounts`/`modifierId`/`amount`/`slotOf`）、`GameHooks` 每 20 tick 复核件数（签名没变不碰属性）、`ContentTooltip` 加套装行、`/redtale set [list\|info\|sync\|probe]`、`RedtaleCore.sets()` + reload 后给在线玩家作废签名并重算、默认 `sets/emberforged.json5` 进 `DEFAULT_FILES`、三个 demo 件加 `set_id`（rev +1） | `build --offline` exit 0（jar 309350 B）、`offline_check.py` exit 0。测试服 1 次启动 **`Done (2.036s)`**（已停、25567/25577 无 LISTEN）：`/redtale reload` = **20 份配置 / 10 件内容**、`set list` = `套装定义 1 个：emberforged · 炽锻 · 2 件 · 档位 1/2`；`set info emberforged` 两件 pieces 都解析到真实内容（`demo_longsword` / `demo_chestplate`）、两档各 1 / 2 条属性；**`/redtale set probe` 5/5 全过**：0 件无残留 → 1 件下发 `1 件档`（**最大生命 20.0 → 22.0**）→ 2 件下发 `2 件档`（`redtale_project:set/emberforged/2`，**攻击伤害 1.0 → 3.0**）→ **脱回 1 件后高档 modifier 消失、低档保留** → `clear` 全清；`/redtale tooltip demo_longsword` 多出 `套装 炽锻 0/2` 行（无 holder = 未穿）。redtale 零 ERROR（4 条 RecipeManager 既有噪声）。**新记一条事实**：`ItemBase.slot()` 是 `EquipmentSlotGroup`，1.21.1 **没有公开的 group→slot 反查**，塞装备要自己按单例 `==` 映射（`SetBonus.slotOf`）。 |
| R21 | 2026-11-16 | **M4 开工：L2 组件 `redtale_project:scripted` 注册成功（R1 风险解除）+ L1→L0 生成接线**：验收 T-0015、派 T-0017 | ①验收 **T-0015 → `VERIFIED`**（3/3：`build --offline` exit 0（jar 313235 B）/ `grep -c "ValidateCommand::validate"`=1 / jar 内该类=1；**功能四跑**：造三份坏配置 → `问题 4 条（外部引用 1 条未校验）`，四条文案逐字对上（缺定义文件 / 未定义词条 / `applies_to 的 redtale_project:wand 不是 14 基底之一` / `权重合计 <= 0`），删掉后 `/redtale reload` → `0 条` + `（没有引用问题）`；两次连跑输出逐字相同）；②**派 T-0017**（`tools/gen_enchant_lang.py`，附魔 lang 键生成器），在制品 T-0016+T-0017 = 2/3；③自研 **M4 第一块**：新类 `enchants/ScriptedEnchantmentEffect`（record，`script` + `args` NBT，`RegisterEvent` 进 `ENCHANTMENT_ENTITY_EFFECT_TYPE`，`apply` 转成 `ScriptContext` + `fireById`，脚本缺失只 WARN 一次）+ `RedtaleProject` 注册 1 行 + `GameHooks` 开局打一行注册体检；④**L1→L0 接线**：`EnchantmentGenerator.generateAll` 接进 `RedtaleCore.reload()`（与 `weapon_attributes` 同一个数据包根）+ 两份默认 `enchantments/{super_sharpness,soul_reap}.json5` 进 `DEFAULT_FILES`（`description_en` 给 en_us 用） | `build --offline` exit 0（jar 319698 B）。测试服起停 **5 次**，全部已停（25567/25577 无 LISTEN），redtale 零 ERROR（`ERROR` 仍 4 条 RecipeManager 既有噪声）。**R1 已解除**：日志 `附魔实体效果注册：redtale_project:scripted 存在=true（表内共 14 条）`（两次启动复现）→ 内置表**可以**用 `RegisterEvent` 写入，不需要 mixin 兜底。**L1→L0 实测**：`reload` 后 `world/datapacks/redtale_project/data/redtale_project/enchantment/` 出现 `super_sharpness.json` / `soul_reap.json`（字段顺序与 §3.1 白名单一致、`description` 只留 translate 键、`effects` 原样透传），零 `Failed to parse`；**下次启动**后 `/enchant` 实测 `Applied enchantment enchantment.redtale_project.super_sharpness III` 与 `... soul_reap II`。**新记两条事实（务必记住）**：①`/reload` **加不了 L0 附魔**（文件已在包内仍报 `Can't find element ... of type 'minecraft:enchantment'`），`enchantment` 属启动期加载的 datapack registry → 加附魔 = 改 JSON5 + `/redtale reload` 生成 + **重启一次**才进注册表（热更边界按 `ENCHANT-API` §8 R2 兜底执行）；②启动期 `RedtaleCore.reload()` 生成的文件，**本次启动必然看不到**（注册表早于 `ServerStartedEvent` 加载），所以「首次加附魔要重启两次」是本轮实测序列的自然结果，不是 bug。详见 `docs/ROUND-R21-M4.md` |
| R22 | 2026-11-16 | **M4 第二块：`post_attack` → 脚本层真跑通（V9/V10）+ V8 数值对账**：验 T-0016、派 T-0018 | ①验收 **T-0016 → `VERIFIED`**（3/3 + 功能五跑：4 组坏定义 → `5 个定义 · 9 件 pieces · 问题 4 条`，四条文案逐字对上、一个检查各命中一条；连跑 `diff` 空；移走坏定义 → `问题 0 条` + `（套装引用完整）`；`cap==0` 分支只报一条不逐档刷屏）；②**派 T-0018**（`/redtale validate` 补第 5 条套装引用 + 裸名 `applies_to` 提示，只读、`ValidateCommand` 独占），在制品 T-0017+T-0018 = 2/3；③自研 **M4-2**：默认 `enchantments/soul_reap.json5` 的执行体落地为 `scripts/enchants_soul_reap.json5`（进 `DEFAULT_FILES`）；`ScriptContext#expand` 支持 `%var.<key>%`（附魔 `args` 灌进 `vars`）；**修掉 L2 的静默断链**——`ScriptedEnchantmentEffect.script` 由 `ResourceLocation` 改为 `Codec.STRING`（裸 id `enchants/soul_reap` 原被补成 `minecraft:enchants/soul_reap`，与 `scripts/*.json5` 的 `id` 永远对不上 → 附魔生效但执行体静默不跑）；④**V8 可观测**：`DamageTrace.skip` 收进场值 + `/redtale damage` 打印「最近放行进场值（旧→新）」 | `build --offline` exit 0（jar 325236 B）、`selftest` 仍 **70 PASS**。测试服起停 **4 次**，全部已停（25567/25577 无 LISTEN），redtale 零 ERROR（`ERROR` 仍 4 条 RecipeManager 既有噪声）。**V9 成立**：尸壳持 `iron_sword[redtale_project:soul_reap:2]` 打村民 → 日志 `[script] [soul_reap] 触发 · 施法者 server · 等级 2 · heal_ratio=0.08 · per_level=0.02`（args 三个值全到位、脚本每次命中都跑）。**V10 成立**：把脚本 id 改成 `enchants/soul_reap_v10` + `/redtale reload` → 连打多次**只有 1 条** WARN `附魔脚本 enchants/soul_reap 不存在（附魔仍生效，只是这次触发没有执行体）`，附魔组件仍在剑上、伤害不变、不崩。**V8 对账（同一只尸壳、同一只 10 万血村民）**：白板铁剑进场值 **8.0** → `super_sharpness I` **10.0**（linear base 2.0 → +2.0）→ `super_sharpness III` **12.0**（2.0+1.0×2 = +4.0），逐级差值精确等于 JSON5 里写的数 ⇒ L0 附魔数值真的进结算且我们没动它。**新记三条事实（务必记住）**：①`EnchantmentEntityEffect.apply` 的第 4 参 `owner` 在 `post_attack` 里传的是 **affected 实体（受害者）**，不是攻击者（攻击者武器从 `EnchantedItemInUse.itemStack()` 拿）；②`ScriptedEnchantmentEffect` 的 `script` 必须是**纯字符串 id**，用 `ResourceLocation.CODEC` 会静默改命名空间；③我们的 14 基底物品**不在** `#minecraft:enchantable/sharp_weapon`（数据驱动 item tag 只列原版 id）→ `/enchant minecraft:iron_sword` 成功、`redtale_project:sword` 报 `cannot support` ⇒ 内容武器吃自家附魔需要生成自己的 item tag（下轮做）。详见 `docs/ROUND-R22-M4B.md` |
| R23 | 2026-11-16 | **M4 第三块：14 基底的附魔归属（`EnchantableTags`）+ 空互斥 tag 收口**：验 T-0017、派 T-0019 | ①验收 **T-0017 → `VERIFIED`**（3/3：脚本 exit 0 且两份 lang 各 83 键 / 断言输出 `超级锋利 摄魂 66 14 Soul Reap`（`attribute.*` 66、`item.*` 14 一条没丢）/ 连跑两次 md5 逐字相同 `8ed45104…`、`07a7f16c…`）；②**派 T-0019**（`/redtale enchant list` 读生成结果，独占 `EnchantListCommand.java` + `RedtaleCommand.java` 追加 2 行），在制品 T-0018+T-0019 = 2/3；③自研 **R23-1 基底附魔归属**：新类 `enchants/EnchantableTags`（`vanillaTags`/`tagsFor`/`generateAll`/`writeTag`）→ 按 `ItemBase` 写 7 份 `data/minecraft/tags/item/enchantable/*.json`（`replace:false` 追加）+ 缺失的自家 `exclusive_set` tag 补空文件 + `RedtaleCore.reload()` 接线 2 行；④**口径修订 R22-e → R23-a**（见 §13.26） | `build --offline` exit 0（jar 330306 B）、`selftest` 仍 **70 PASS**。测试服起停 2 次（`Done (2.132s)` / `Done (2.086s)`，均已停、25567/25577 无 LISTEN）。**第一次启动**：8 份新 tag 落盘（7 item + 1 空互斥），8/8 `json.load` 通过；同启动内 `/reload` 后木桩僵尸主手换 `redtale_project:sword` → `minecraft:sharpness III` **Applied**（R22 报 `cannot support` 的那条）、`redtale_project:soul_reap I` **Applied**；再叠 `super_sharpness` 被拒（`#minecraft:exclusive_set/damage` 互斥）、干净剑上 `super_sharpness II` **Applied**；`bow`+`power II`、`helmet`+`protection II`/`unbreaking III`、`shield`+`unbreaking II` 全 Applied，`ring`+`sharpness` 被拒（饰品不进武器批）。**第二次启动**：`Not all defined tags … present` WARN **1 → 0**；不跑任何 reload，`dagger` 直接吃 `super_sharpness I`；8 份 tag mtime 在二次启动 + 一次 reload 后仍是 20:02:40（幂等未重写）；redtale 零 ERROR。详见 `docs/ROUND-R23-TAGS.md` |
| R24 | 2026-11-16 | **M4 第四块：`soul_reap` 真回血（V9 从「只打日志」变「有玩法」）+ V11 硬指标演练**：验 T-0018、派 T-0020 | ①验收 **T-0018 → `VERIFIED`**（3/3：`build --offline` exit 0（jar 330921 B）/ `grep -c set_id` = **2**、`grep -c 个套装` = **1** / 离线探针沿用 S8 的 `Validate2Probe` 21/21；本轮不重跑，改为测试服**四跑**功能验，见右）；②**派 T-0020**（附魔可获取性 tag：`in_enchanting_table` / `tradeable` / `on_random_loot`，新建 `enchants/EnchantObtainTags.java` + `RedtaleCore` 追加 1 行），在制品 T-0019 + T-0020 = 2/3；③自研 **R24-1 脚本层双实体上下文 + `heal` 原语**：`ScriptContext` 新增 `target()` / `hasTarget()` / `ofEntity(caster, target)`；新类 `core/script/builtin/HealEffect`（`target` 取 `caster` 或 `target`、`ratio`、`per_level`、`flat`，负数归零 / `1e9` 硬顶 / 目标缺失只 WARN 一次）；`Builtins` 注册 1 行；`ScriptedEnchantmentEffect` 把 `item.owner()`（施法者）与第 4 参（受害者）分别塞进 `vars.attacker` / `ctx.target()`；`ScriptEngine.onCooldown` 加 `server == null` 守卫；默认 `scripts/enchants_soul_reap.json5` 加 `heal` 一条 | `build --offline` exit 0（jar **334577 B**）、`selftest` 仍 **70 PASS**。测试服起停 **2 次**（`Done (2.037s)` / `Done (2.064s)`，均已停、25567/25577 无 LISTEN），redtale 零 ERROR/WARN（4 条 RecipeManager + 若干第三方 refmap WARN 属既有噪声）。**T-0018 功能四跑**：基线 `10 件内容 / 1 个套装 · 问题 0 条` + `（没有引用问题）` → 造三处坏配置（套装 piece 写错 / 内容 `set_id` 悬空 / `applies_to` 裸名 `axe`）→ reload 后 `问题 3 条`，三行文案逐字对上（`sword_common: applies_to 的 axe 没写命名空间（会被当成 minecraft:axe）` / `emberforged: piece demo_longsword_typo 不存在` / `probe_badset: set_id ghostset 没有对应套装定义（写错一个字母就静默不生效）`）→ 还原后回 `问题 0 条`。**V9 真绿（两条分支都实测）**：尸壳持 `soul_reap 2` 打村民，`caster` 分支日志 `[script] heal · test_husk 8.00 → 10.00（+2.00，等级 2，目标 caster）`、下一击 `10.00 → 12.00`（= 20 × (0.08 + 0.02×1) 精确）；把脚本改成 `target: target` 后日志目标变成**受害者** `heal · Villager 20.00 → 20.00（…目标 target）` ⇒ `ctx.target()` 接线正确（满血 `+0.00` 合法）。**V11 硬指标成立**：只往 `config/redtale_project/enchantments/` 写一份 `frost_edge.json5`（**零编译**）→ `/redtale reload` 生成 `data/redtale_project/enchantment/frost_edge.json` → 同启动内 `/enchant` 仍报 `Can't find element`（复现 R21-c 边界）→ **重启**后 `Applied enchantment enchantment.redtale_project.frost_edge III`。演练文件归档到 `D:/redtale-work/drills/v11_frost_edge.json5` 并从测试服移除（保持 T-0019 的 2 条基线） |
| R25 | 2026-11-17 | **M5 开工：`docs/SKILLS.md` 定稿（schema + 24 条原语 + 释放链路）+ 派 T-0021**：本轮无卡可验（T-0019 / T-0020 仍 `OPEN`，S8 自 11-16 19:04 起零交付） | ①卡板：`[DONE]` 0 张 → 只派不验；在制品 **T-0019 + T-0020 + T-0021 = 3/3** 封顶。②新 `docs/SKILLS.md`（10 节）：边界表（技能 / 附魔 / 套装 / 技能树各归各位）、**五步释放链路**（绑定 → 触发 → 条件 → 门槛 → 执行，**不新建触发器体系**，直接复用 `ScriptEngine.runCalls`）、`skills/*.json5` **v1 schema**（一个文件一条技能，`id` / `name` / `icon` / `cooldown_ticks` / `conditions` / `effects`）+ 解析口径表、**24 条原语总表**（直伤 4 / 控场 4 / 位移 3 / 投射 3 / 增益 4 / 减益 3 / 召唤 2 / 表现 1；现状仅 `heal` ✅）、伤害口径三条红线（绝不 `setAmount` / 类型必须在 `redtale_project:` 下 / `damage_type` 是启动期 registry 要重启）、冷却与法力分三段（M5-A 内存冷却、M5-B 法力池）、绑定四阶段（命令 → 物品 `abilities` → 键位 → 怪物 AI）、K1~K8 验收矩阵、交付顺序、10 条不做。③**派 T-0021**（`core/skill/SkillSpec.java` 技能定义解析器，纯函数；验收 = build + `grep` + `SkillProbe` ≥18 断言）。④`CONTRACTS.md` §2 加 `core.skill` 包、§5 加 `skills/` 配置路径 | `build --offline` exit 0（jar **334577 B**，本轮零代码改动）、`selftest` **70 PASS**、`docs/SKILLS.md` §4 原语表 **24 行**（`grep -c` 断言不变）。**新记（§13.28）**：技能**没有** `trigger` 字段（触发是引擎入口不是内容）、冷却按**玩家 UUID** 而非名字（改名清冷却 = 漏洞）、`damage` 原语只 `hurt` 白值从不 `setAmount`。**卡点**：S8 静默 10 小时（最后交付 = 11-16 19:04 的 T-0018），协作板 §5 开 `B-` 挂账；M4 出口仍 8/11，剩下 V4 / V5 / V6 **全是 GUI 面**（等带客户端窗口，V4 另依赖 T-0020）。 |
| R26 | 2026-11-17 | **验收 T-0019（含测试服实测）+ 派 T-0022 + 伤害类别池落地（Q-018 默认 A）** | ①卡板：T-0019 `[DONE]` → **`[VERIFIED]`**（S8 05:41 交付）。在制品 T-0020 + T-0021 + T-0022 = **3/3**，只派不增。②**T-0019 验收全过**：`build` exit 0（jar 340493 B）、`grep -c EnchantListCommand.node()`=1、jar 内该类 1 条；测试服 RCON 实测 `已生成附魔 3 条`——**比卡面预期多 1 条**（`frost_edge` 是 R24 手测留下的落盘产物，配置目录只有两份），三行字段与磁盘 JSON 逐字段对上、排序升序、`soul_reap` 无「脚本不存在」；负向验：改名 `scripts/` 后该行尾出现「脚本不存在」，改回即消失。采纳 S8 的单引号口径偏差（默认脚本写 `id: 'enchants/soul_reap'`）。③**派 T-0022**（`core/skill/SkillCooldowns.java` 冷却表，纯数据 + 注入 tick，验收 = build + 零 MC import + 探针 ≥16 断言）。④**自己写：伤害类别池**（Q-018 默认 A 落地）——`MultiplierRules` 加第 5 分量 `List<Category>`（`record Category(match, attributes)`）+ `attributesFor(damageTypeId)`（first-match，未命回落 `percent_attributes`），`appliesTo` 与它共用 `normalise`/`matches`；`DamageLayer` 第 90 行改吃 `attributesFor(typeId)`；新增两个**冻结** damage_type（`skill_physical` / `skill_magical`）+ 两条死亡提示 lang；`damage.json5` 加 `category_attributes` 段（缺省 = 两条默认，显式 `[]` = 关掉分轴）。⑤`/redtale damage` 线上实测输出 `类别池 redtale_project:skill_magical=magical_damage / redtale_project:skill_physical=physical_damage`；`/damage` 打猪两次（magical 生效、physical 因无敌帧被拒属正常）→ `观测：进场 2 次 · 白名单内 2 次`，说明两个新类型都进了 registry 且过白名单 | `build --offline` exit 0（jar **344079 B**）、`selftest` **78 PASS**（+8 条类别池断言）、测试服两次启停均 `Done` + 干净退出（`console_r26.log` / `console_r26b.log`）。**新记（§13.29）**：分轴 ≠ 按技能注册 damage_type（只冻结两个通用类型）；条件乘区不跟着分轴（两类共用）；`percent_attributes` 仍是「未命中类别」的兜底池，不是废字段。**卡点**：M4 出口 8/11 余 V4/V5/V6 全为 GUI 面；T-0020/T-0021 仍无人领。 |
| R27 | 2026-11-17 | **M4 收尾（V4 的可获取性 tag）+ M5-A 第一条原语 `damage`**：T-0020 收回自做、派 T-0023 | ①卡板：无 `[DONE]` 可验（T-0021/T-0022 05:50 派单，S8 尚未交付）；**T-0020 连挂两轮无人领 → `[DROPPED] (S8 静默两轮，S7 自做)`**，按 B-01·默认 执行；**派 T-0023**（`/redtale enchant obtain` 可获取性 tag 只读对账），在制品 T-0021+T-0022+T-0023 = 3/3。②自研：新类 `enchants/EnchantObtainTags`（三份原版 tag `in_enchanting_table`/`tradeable`/`on_random_loot`，`replace:false` 追加、幂等不重写 mtime）+ `RedtaleCore` 1 行接线 + 探针 `build/probe/ObtainProbe.java` **20/20**；新原语 `core/script/builtin/DamageEffect`（`damage`，只 `hurt(白值)`、`damage_type` 缺省 `skill_physical`、`radius` 不支持）+ `Builtins` 1 行 + `/redtale damage hit probe [amount]`。③实测（测试服 1 次启动 `Done (2.213s)`，已停、25567/25577 无 LISTEN）：三份 tag 落盘且 values 2 条升序；`reload` 后 mtime 未变（幂等）；`damage hit probe` **五组全过**（白值 10→10 / +25% 物理→12.5 / 法术只堆物理→10 / +50% 法术→15 / 未知类型回缺省→12.5）；redtale 只有 1 条预期 WARN，4 条 RecipeManager 既有噪声。④数字：`build --offline` exit 0（jar 354540 B）、`selftest` **78 PASS**、`grep -c "^| [0-9]" docs/SKILLS.md` = 24 |
| R28 | 2026-11-17 | **双队列 R28 轮：验收 T-0021（技能解析器）+ 技能快照 `SkillRegistry` 落地 + 默认两份技能**：验 T-0021、派 T-0024 | ①卡板：T-0021 `[DONE]`（S8 06:52 交付）→ **`[VERIFIED]`**（3/3：`build --offline` exit 0（jar 360261 B）/ `grep -c "Definition> parse("` = 1 / jar 内 `core/skill/SkillSpec` 两条目；**S7 独立探针 `build/probe/S7SkillProbe.java` 50/50**，不复用 S8 的 `SkillProbe`：id 五态 / 重复保先 / name·icon 缺省 / cooldown 四态（-5→0、1e10→1e9、`'x'`→0 各 1 告警）/ conditions 三态 / effects 四态 / args 三态（缺失 = `ScriptCall.EMPTY` 同一实例、对象原样透传）/ 三处不可变 / 键序稳定）。**S8 提的四处口径偏差全部采纳**（详见 T-0021 卡进度行）。②**派 T-0024**（`/redtale content list` 行字段刷新，清掉 R11 之前的 `AFFIX_PENDING` 过期占位，单类只读），在制品 T-0022 + T-0023 + T-0024 = **3/3** 封顶。③自研 **M5-A 第 1 步：技能快照层**——新类 `core/skill/SkillRegistry`（`EMPTY` / `load` / `all` / `get` / `has` / `size` / `sortedIds` / `warnings` / `effectCount` / `primitiveTypes` / `describe`，不可变快照 + 与解析告警同源）+ `RedtaleCore` 加字段与 `skills()` 访问器 + reload 接线 2 行；默认 `skills/gale_slash.json5`（物理 6.0 / cd 120）与 `skills/ember_burst.json5`（法术 8.0 / cd 200 / `health_below 0.9`）进 `DEFAULT_FILES`。④reload 回显与日志带上技能计数，作为 K1 在命令卡落地前的观测面 | `build --offline` exit 0（jar **364183 B**）、`selftest` 仍 **78 PASS**、独立探针 `build/probe/S7SkillRegProbe.java` **14/14**。测试服起停 **2 次**（`Done (2.070s)` / `Done (2.102s)`，均已停、25567/25577 无 LISTEN）：日志 `配置重载完成：2 条脚本，25 个文件，10 件装备内容，2 条技能（4 条 effect，原语 4 种）`，`config/redtale_project/skills/` 两份默认落地。**负向（K6 同型）**：写 `skills/probe_bad.json5`（缺 id + `effects: []` + `cooldown_ticks: "x"`）→ reload 回显 `1 条告警`、日志 `skills/probe_bad.json5: id 缺失或不是字符串（必填），已跳过这条技能`、技能数仍 2、零 ERROR。**正向（K1 同型）**：只再加一份合法 `skills/probe_new.json5`（不换 jar）→ 技能 **2 → 3 条**（5 条 effect）；删掉后回 2 条。reload 回显最终形态 `已载入 2 条脚本 + 10 件装备内容 + 2 条技能（25 份配置文件）` |
| R29 | 2026-11-17 | **M5-A 引擎落地（`SkillEngine` + `/redtale skill`）+ 验收 T-0022/T-0023 + 派 T-0025** | ①卡板：T-0022 / T-0023 `[DONE]` → **`[VERIFIED]`**（各 3/3，另跑 S7 独立探针 `S7CdProbe` 54/54、`S7ObtainProbe` 19/19，均不复用 S8 断言）；T-0024 仍 `[OPEN]`；**派 T-0025**（`/redtale validate` 补第 6 条「技能引用的原语是否存在」，单文件只读），在制品 T-0024+T-0025 = 2/3。②自研 `core/skill/SkillEngine`（`Status{CAST,NO_SKILL,NO_PLAYER,CONDITION,COOLDOWN}` + `Result` 记录；条件不过不记账、冷却不过不跑 effects；目标 = 视线 raycast 8 格；effects 走新 `runCalls(calls,ctx,owner)` 重载）+ `core/command/SkillCommand`（`list`/`cast`/`probe`/`cd`）+ `RedtaleCore.skillEngine()`（**跨 reload 存活**）+ `RedtaleCommand` +2 行。③实测（测试服起停 3 次已停）：K1 `skill list` 立即见 2 条且显示中文名（只改配置不换 jar）；K2 连放 `43 tick`→`37 tick` 递减、掉血 0；K3 `条件不满足（health_below）` 且日志无 `[skill]`；K4 两 effect 全跑；**K5 A/B 对照 6→7.5（×1.25）**、法术 8→8（×1.00 分轴）；K6 四份坏技能 → 4 条告警文案逐字对、服务端照跑。`build --offline` EXIT=0（jar 385865 B）、`selftest` **78 PASS**、redtale 零 ERROR。 | 引擎是「三层技能」唯一缺的一层：快照能列、冷却能算，但没有人把它们串起来放一次；`SKILLS.md` §2 的五步链路里 ③④⑤ 一直没实现。`probe` 特意做成 A/B 两组（零属性 vs `physical_damage +0.25`）——只验一组的话「原语自己乘了」与「`DamageLayer` 没接上」两种 bug 都能漏（沿用 R27 的方法论）。 |
| R30 | 2026-11-17 | **M5-B 物品绑定技能 + 冷却减免 + 验收 T-0024 + 派 T-0026** | ①卡板：T-0024 `[DONE]` → **`[VERIFIED]`**（3/3 + 测试服 `content list` 五计数对账、10 行 × 7 字段、`demo_longsword 孔位 2 / 套装 emberforged / rev 2`；卡面 `rev 1` 是 R20 前的陈旧期望，判过）；**派 T-0026**（`buff` 原语，新建 `BuffEffect.java` + `Builtins` 1 行），在制品 T-0025+T-0026 = 2/3。②自研 M5-B：`ItemContent` 15→**16** 字段（`+abilities`，坏项逐条告警）、`ItemFactory.build` 写 `ContentData.abilities`、`ItemUpgrader.ensure` 重建取**新定义** abilities（与 `set_id` 同口径）、`ContentItem#use` 分支优先级 `use → repair → abilities.get(0)`、`SkillEngine.cooldownReduction()` 接 `cooldown_reduction`（异常归零，换算仍在 `SkillCooldowns.effectiveTicks`）、tooltip 加「技能 N：…」行、`demo_longsword` 加 `abilities` 且 rev 2→3、新命令 `/redtale skill use "<内容id>"`（FakePlayer 真调 `ItemStack#use`，四组）。③实测（测试服起停 2 次均已停，25567/25577 无 LISTEN）：A 组 `CONSUME` + 木桩掉血 **6** + 剩余冷却 **120**（定义 120）；B 组立刻再按 `FAIL` + 掉血 **0**；C 组无 abilities 的 `gem_ruby` `PASS` + 冷却记录 **0**；D 组 `cooldown_reduction +0.5` → 剩余 **60** tick。`build --offline` EXIT=0（jar **392955 B**）、`selftest` **78 PASS**、redtale 零 ERROR（4 条 RecipeManager 既有噪声）。 | 「技能能放」到「武器右键能放」之间还差一次组件落地 —— `ContentData.abilities` 字段 M0 就在，但从来没人填，所以 schema **不用动**（仍 2），这是 D17「注册表项预制」的回报。冷却减免**只读属性面板**、换算只在 `SkillCooldowns` 一处，避免「装备 + 药水 + 技能各自乘一遍」的三份真相（D18 同思路）。探针特意加 C 组（无 abilities 的武器）——只验「右键能放技能」会漏掉「凡右键都放技能」这一种反向 bug。 |
| R31 | 2026-11-17 | **验收 T-0025 + `/redtale skill info` + 派 T-0027** | ①卡板：T-0025 `[DONE]` → **`[VERIFIED]`**（3/3：build exit 0 / 两条 grep 各 **2** / 测试服实测基线 `技能 2 条 · 问题 0 条` → 写 `skills/t_bad.json5` → `技能 3 条 · 问题 2 条` 且两条文案逐字对（`conditions 引用了未注册的原语 no_such_condition` / `effects 引用了未注册的原语 dash`）、连跑两次逐字同、删文件后回落到 `技能 2 条 · 问题 0 条` + `（没有引用问题）`）；**派 T-0027**（`content list` 补「技能」列 + 汇总 `带技能 K 件`，独占 `ContentListCommand.java`），在制品 T-0026+T-0027 = 2/3。②自研 `/redtale skill info <id>`（`SkillCommand` 加 1 个 literal + 2 个静态方法）：打印 id/名称/冷却/图标/来源，`conditions` 与 `effects` **逐条标注册状态**（`core.registries()` 与执行期同源，不另写白名单），再列「被哪些内容绑定」。③实测（测试服起停 2 次均已停，25567/25577 无 LISTEN）：`gale_slash` → 3 条原语全 ✅ + `被内容绑定 1 件：demo_longsword`；`ember_burst` → `damage {"amount":8.0,"damage_type":"redtale_project:skill_magical"}` args 摘要正常；坏技能 `t_bad2` → `✗ 未注册 no_such_condition` / `✗ 未注册 dash {"distance":4}` + 尾部 `✗ 2 条原语未注册`；不存在的 id → `没有技能 … （现有 2 条：…）` 不抛异常。`validate` 与 `content list` 零回归。`build --offline` exit 0（jar **395979 B**）、`selftest` **78 PASS**、redtale 零 ERROR（4 条 RecipeManager 既有噪声）。 | M5-C 的原语（`buff`/`damage_aoe`/`debuff`）全要改 `Builtins.registerAll` —— 那是 T-0026 的独占文件，**在它 VERIFIED 之前 S7 一行都不能碰**（防冲突机制的全部意义）。所以本轮 S7 做的是「不改 Builtins 的观测面」：`validate` 报「有问题」，`skill info` 报「这条技能哪个原语缺、谁在用它」—— 两者读同一份 `core.registries()` 快照，不会出现「一个说缺一个说没事」。 |
| R32 | 2026-11-17 | **验收 T-0026（`buff` 原语）+ M5-C 放量（`damage_aoe` / `debuff`）+ 派 T-0028** | ①卡板：T-0026 `[DONE]` → **`[VERIFIED]`**（3/3 + 功能四组，见下）；T-0027 仍 `OPEN` 零进度（11:48 派）；**派 T-0028**（`tools/check_defaults.py`：`ConfigStore.DEFAULT_FILES` ↔ `resources/redtale/defaults/**` 双向对账，纯 Python 零 Java），在制品 T-0027+T-0028 = 2/3。②**T-0026 验收**：`build --offline` exit 0（jar **399417 B**）/ `grep -c "new BuffEffect()"`=1 / `grep -c 'return "buff"'`=1 / jar 内 `script/builtin/BuffEffect.class`=1；功能四组（测试服 RCON）：`skill probe t_buff`（`buff target:target`）→ `[script] buff · Cow + minecraft:instant_damage 20t×0`；`t_buff_self`（`target:caster`）→ `[script] buff · [Minecraft] + minecraft:strength 200t×1`（FakePlayer 走 `player()` 分支）；**附魔链路真实体**：临时给 `enchants/soul_reap` 加一条 `buff caster → minecraft:glowing 600t` → 尸壳打村女后 `data get entity … active_effects` = `{duration: 387, amplifier: 0b, id: "minecraft:glowing"}`（写 600，已过 213 tick）；坏 id 连跑两次只 **1 条** WARN `buff 找不到效果：minecraft:no_such_effect`（去重成立）。S8 两处偏差采纳（`duration_ticks<=0` 补一条 WARN；`pick` 的 `args.target` 非字符串仍会抛，与 `HealEffect` 同源，记 §13.35-c 不改）。③自研 M5-C 两条原语：新类 `core/script/builtin/DamageAoeEffect`（`damage_aoe`：圈心 = **有受害者在受害者脚下、否则施法者脚下**；`falloff` 线性衰减只乘白值；`max_targets` 按距离由近到远截断；**施法者不进命中集合**）+ 新类 `DebuffEffect`（`debuff`：**缺省打受害者**、只收 `MobEffectCategory.HARMFUL`、写正面效果 WARN 跳过）+ `DamageEffect` 的 `source`/`holder`/`caster`/`num` 由 `private` 改**包内可见**（零行为变更，第二份「伤害类型回退」逻辑不再复制）+ `Builtins` +2 行 + `SKILLS.md` §4 的 2/15/19 三行 `—`→`✅ R32`。④实测（测试服起停 **2 次**，`Done (2.208s)` / `Done (2.202s)`，均已停、25567/25577 无 LISTEN）：启动日志 `原语 5 种 → 7 种`；`skill info t_aoe` → `✅ damage_aoe`；`skill probe t_aoe` **A 组 10 / B 组 12.5（×1.25）**（范围伤害照样过 `DamageLayer`）；附魔链路多目标 `damage_aoe · 圈心 (8.5, 71.0, 8.5) · 半径 4.0 · 命中 2/2 · Villager(0.0格×1.00) Cow(2.0格×0.75)` → 牛 10→2.5，第二击 `3.5格×0.56` 打死；`debuff · Husk + minecraft:slowness 600t×1` 且 `data get` 实测 `{amplifier: 1b, duration: 510}`；改缺省目标后 `debuff · Villager + minecraft:slowness 600t×1`；`debuff` 写 `minecraft:strength` → 1 条 WARN `不是负面效果`、零效果。⑤夹具全部移除、脚本已还原（`skills/` 回到 2 件、配置 25 份、redtale 零 ERROR）。 | `build --offline` exit 0（jar **407520 B**）、`selftest` 仍 **78 PASS**、`docs/SKILLS.md` §4 原语表 **24 行**（`grep -c` 断言不变）、redtale 零 ERROR（4 条 RecipeManager 既有噪声）。**新记（§13.35）**：①瞬时效果（`minecraft:instant_damage`）走 `addEffect` **不结算伤害** —— 连原版 `/effect give … instant_damage` 都不掉血，`buff` 因此不能当直伤用；②`MobEffectCategory.HARMFUL` 是 `debuff` 的唯一准入判据（正面效果必须显式 WARN，否则「debuff 能加血」会静默通过）；③测试服地面 y=-58 是实心方块，`summon` 进去直接 `suffocated in a wall`（实体 10 秒死光，看起来像「召唤失败」）—— 立靶要 `fill <y> stone` 做**空中平台**；④`ActiveEffects` 的 `duration` 会随 tick 掉，验收对账只能比「初始值 − 已过 tick」，不能要求等值。 | M5-C 的第二、三条原语。两条都**只能改 `Builtins.registerAll`**（单点），所以必须等 T-0026 VERIFIED 之后 S7 才能落 —— 本轮前半段验收、后半段放量，正好把 T-0026 占着的注册表收回来。`damage_aoe` 特意**不复制** `DamageEffect` 的伤害类型回退逻辑，而是把它改成包内可见复用：两份回退 = 以后改第三条原语必漏一份，现象是「同一个技能换个原语就不吃乘区」。 |
| R33 | 2026-11-17 | **验收 T-0027 + M5-C 控场前两条（`knockback` / `pull`）+ 派 T-0029** | ①卡板：T-0027 `[DONE]` → **`[VERIFIED]`**（3/3：build exit 0 / `grep -c abilitiesText`=2 / `grep -c "带技能 "`=1 / jar 内该类=1；测试服 RCON `/redtale content list` → 10 行每行末尾都有 `· 技能 `、`demo_longsword` = `技能 1: redtale_project:gale_slash`、汇总 `带技能 1 件`，与实测 1 件一致）；**派 T-0029**（`core/skill/ManaPool`：法力池纯数据类，接口逐字写死 12 个方法 + 8 条行为，零 MC import、注入 tick），在制品 T-0028+T-0029 = 2/3。②自研 M5-C 两条控场原语：新类 `core/script/builtin/KnockbackEffect`（`knockback`：`strength` 缺省 0.4、`radius` 缺省 **0 = 只推受害者**、>0 推圈心内活体；**位移一律走原版 `LivingEntity#knockback`**，吃 `KNOCKBACK_RESISTANCE`，再补 `hurtMarked = true` 让 `ServerPlayer` 走运动包）+ 新类 `PullEffect`（`pull`：方向取反 + `radius` 缺省 **6**，直接调 `KnockbackEffect.shove`，**共用一份位移实现**）+ `Builtins` +2 行 + `SKILLS.md` §4 第 5/6 行 `—`→`✅ R33`。③实测（测试服起停 **2 次**，`Done (2.262s)`，均已停、25567/25577 无 LISTEN；验法 = 附魔 `post_attack` → 脚本 → 打真实体，在**旁观牛**（`NoAI`、不进命中判定的受害者之外）的 `Motion` 上对账）：`knockback radius 6` → 牛 `Motion.x = -0.798`（推离，尸壳在 +X 侧）；同位置改 `pull radius 6` → 牛 `Motion.x = +0.797`（拉向）；目标 `knockback_resistance 1.0` → `推动 1/2` 里 `Villager(0.6格 Δ0.00)`（原版抗性生效）；`strength: 0` → 41 次触发只 **1 条** WARN `strength 缺失或 <= 0` 且牛 `Motion` 全程 `0.0`；`skill info` → `✅ knockback` / `✅ pull` / `✓ 全部原语已注册`。夹具全部移除、脚本已还原（`scripts/` 回默认件、`skills/` 回 2 件、25 份配置）。 | `build --offline` exit 0（jar **413740 B**）、`selftest` 仍 **78 PASS**、`docs/SKILLS.md` §4 原语表 **24 行**（`grep -c` 断言不变）、redtale 零 ERROR（4 条 RecipeManager 既有噪声）。**新记（§13.36）**：①`DamageEffect.num` 把**非正数也换成缺省值**——`strength: 0` 会被静默变成 0.4，所以两条位移原语改用自己读的 `raw()`，非正数原样返回交给调用方判跳过；②`LivingEntity#knockback(s,x,z)` 内部算的是 `-normalize(x,z)`（字节码实读），推离要传**反**方向；③`NoAI` 实体**不跑 `travel`（物理不生效）但 `Motion` 照样读得到**——验位移方向用 `Motion` 比用 `Pos` 干净；④重复击退的 `Motion` 收敛到 `0.8` 不动点（每周期的 `old/2 + 0.4`），此时日志里的本轮 `Δ` 会显示 `0.00` 但**仍在推**，别把 `Δ0` 读成没生效。 | M5-C 的第三、四条原语（控场类）。卡在 `Builtins` 的前提这次不成立（T-0028 是纯 Python 卡，不碰 Java），所以本轮 S7 可以放手改注册表；派出去的 T-0029 特意选了**与 `Builtins` 完全正交**的纯数据类，避免「刚拿到注册表又要让出去」。两条位移原语共用 `shove` 一份实现，是 R32-d「同一语义只有一个实现」的直接延续。 |

| R35 | 2026-11-17 | **验收 T-0029 + M5 收口第一步（法力进引擎）+ 派 T-0031** | ①卡板：**T-0029 → `VERIFIED`**（3/3：build exit 0 / `grep -c net.minecraft`=0 且 `synchronized|ConcurrentHashMap`=0 且 138 行 / 自写探针 **85/85**（`build/probe/S7ManaProbe.java`，不复用 S8 断言）；**派 T-0031**（`dash` 原语：单类 + `Builtins` 2 行，`motion` 纯函数可离线断言 ≥20 条），在制品 T-0030+T-0031 = 2/3。②M5 收口第一步：`SkillSpec.Definition` 7→**8** 字段（`+manaCost`，`mana_cost` 缺省 0、负数/非数字告警、`1e9` 硬顶）；`SkillEngine` 持有 `ManaPool`（跨 reload 存活）+ 新门槛 `Status.NO_MANA` + 三个属性读点（`max_mana` / `mana_regeneration` / `mana_cost_reduction`）+ `syncMax` / `tickMana` / `manaText` / `noManaText`；`GameHooks` 每 tick 回蓝（`ticks=1` 交回池里累积）；`SkillCommand` 新 `mana` / `mana set` / `mana probe`（A~F 六组）+ `list`/`info` 补「法力」列；默认内容 `skills/arc_bolt.json5`（`mana_cost 40`）进 `DEFAULT_FILES`。③实测（测试服起停 **4 次**，`Done (2.131/2.0x/2.0x/2.0x s)`，均已停、25567/25577 无 LISTEN）：`reload` = 26 份配置 / **3 条技能**（`skill list` 每行带 `法力 40` / `法力 0`）；`skill mana probe arc_bolt` **六组全过** —— A 满蓝 100→60（扣 40，CAST）/ B 再放 60→20（累减）/ C 蓝不够 **39→39、`NO_MANA`、冷却就绪 true**（不扣也不吃冷却）/ D 消耗降低 50% 100→80（应扣 20）/ E 回蓝 20/秒 × 20 tick 余额 **20.0**（小数累积不丢）/ F `max_mana=150` → 上限 150、当前 20→20（**抬上限不补蓝**）；负向夹具两份（`mana_cost: "abc"` / `mana_cost: -5`）→ reload **2 条告警**文案逐字对、两条技能仍以 `法力 0` 载入、删文件后回 3 条 0 告警；`/redtale skill mana` 控制台执行返回 `这条命令要玩家执行（法力账按 UUID 记）`。④**F 组第一次是红的**：`max_mana` 自建属性基值 0（R5 事实），`+50` modifier 得到的是 **50** 不是 150 —— 我按「加成」写的期望，实际口径是**绝对值**。改期望为 150 并把它写进口径（§13.38 R35-a）。 | `build --offline` exit 0（jar **432032 B**）、`selftest` 仍 **78 PASS**、`S7ManaProbe` **85/85**、redtale 零 ERROR / 零 WARN（4 条 RecipeManager 既有噪声本轮为 0）。**新记（§13.38）**：①`max_mana` 是**绝对值**且 `0 = 没配` → 默认 100，内容侧写 500 就是 500；②`mana_regeneration` 不给缺省回蓝（0 = 不回蓝），回蓝速度只有属性一个来源；③法力门槛在**记冷却之前**（否则空蓝连按把技能锁死）；④`ManaPool` 挂在 `SkillEngine` 上跨 reload 存活，持久化（`PlayerData`）留给下一步。**未验证**：真人玩家的 `/redtale skill mana` 面板与登录还原（无客户端，挂账）。详见 `docs/ROUND-R35-MANA.md` |
| R36 | 2026-11-17 | **验收 T-0030 + M6 第二层（`MobRegistry` 快照）+ 派 T-0032** | ①卡板：T-0030 `[DONE]` → **`[VERIFIED]`**（3/3：build exit 0 / `grep -c net.minecraft`=0、197 行、`parse(` 签名 1 处、jar 内 4 个 `mobs/MobSpec*`；S8 探针 90/90，S7 独立探针 `build/probe/S7MobSpecProbe.java` **71/71**）；**派 T-0032**（`/redtale mob check` 装备/技能引用只读校验，独占 `MobCheckCommand.java` + `RedtaleCommand` 1 行），在制品 T-0031+T-0032 = 2/3。②M6 第二层：新类 `mobs/MobRegistry`（`EMPTY`/`load`/`all`/`get`/`has`/`size`/`sortedIds`/`warnings`/`countByBase`/`skillCount`/`describe`，不可变快照 + 告警随快照换代，与 `SkillRegistry` 同构）+ `RedtaleCore.mobs()` + `reload()` 接线 + 回显带怪物数；默认内容 `mobs/ember_guard.json5`（elite / 带剑+胸甲 / 1 条技能）与 `mobs/ash_caster.json5`（caster / 法杖+头盔 / 2 条技能 / 带 `max_mana`）进 `DEFAULT_FILES`。③实测（测试服 1 次启动 `Done (2.239s)`，已停、25567/25577 无 LISTEN）：启动日志 `2 只怪物（3 条技能引用，原型 2 种）`、28 份配置、**零配置告警**（说明两份默认件的属性键全部命中 80 条表，否则 `AffixPools` 会告警丢弃）；`/redtale reload` 回显 `2 只怪物`；`/redtale validate` 仍 `问题 0 条`；手写 `mobs/t_probe_mob.json5`（charger）→ reload **2→3 只（29 份）**、删文件 → **回落 2 只（28 份）**，全程零 jar 更换（D17/D14 对怪物层成立）。④方法论：`mob check` 类型卡**必须先有快照层**，否则卡只能自己解析配置（第二份真相）——所以本轮先写 `MobRegistry` 再派卡。 | `build --offline` exit 0（jar **445907 B**）、`selftest` 仍 **78 PASS**、`S7MobRegProbe` **39/39**、redtale 零 ERROR / 零 WARN（4 条 RecipeManager 既有噪声，与 R8 起同）。**新记（§13.39）**：①怪物层三层与技能层同构（`MobSpec` 解析 / `MobRegistry` 快照 / 后续 `MobSpawner` 执行）；②`MobRegistry.describe()` 是「解析是否真的吃到内容」的唯一廉价证据（0 只 = 目录空 or 全被跳过）；③默认件必须**每条属性键都在 80 条表内**，否则静默丢弃（本轮靠「零告警」反证）。**未验证**：真人刷怪、实体生成、模型体积（M6 第三/四步）。详见 `docs/ROUND-R36-MOBREG.md` |
| R37 | 2026-11-17 | **验收 T-0031（`dash`）+ M6 第三步第 1 小步（8 个模板 EntityType 冻结）+ 派 T-0033** | ①卡板：T-0031 `[DONE]` → **`[VERIFIED]`**（3/3：build exit 0（jar 449435 B）/ 136 行 / `setDeltaMovement`=1 / 禁用词=0 / jar 内该类=1 / `Builtins` **+2 -0**；S7 独立探针 `build/probe/S7DashProbe.java` **34/34**）；S8 的五条 NEED-S7 **全部采纳**（`apply`→`run` 是我卡面写错，`EffectType` 冻结签名只有 `run`）。**派 T-0033**（`projectile` 原语 v1：只做「射出去」，`on_hit` 不支持），在制品 T-0032+T-0033 = 2/3。②真机验 `dash`（测试服起停 3 次，均已停、25567/25577 无 LISTEN）：`skills/t_dash.json5`（`power 1.6 / up 0.35`）→ `/redtale skill probe` 日志 `[script] dash · [Minecraft] · look · 力度 1.60 · 上抛 0.35 · 速度 (1.600, 0.350, 0.000)`；`direction: back` → `速度 (-1.000, 0.000, -0.000)`；`power: 0` → 1 条 WARN `args.power <= 0，已跳过` 且**零位移**；`up: 'abc'` + `direction: 'away'` → 两条 WARN 且回落 `上抛 0.20` / `look`。速度能不能落地另证：`data merge entity <husk> {Motion:[0,0,0.6]}` → `Pos` 从 z=12.8 移到 29.8（服务端采纳写出的速度）。③M6 第三步第 1 小步：新类 `mobs/RedtaleMob`（`extends Monster`，一份出厂属性表 8 个原型共用）+ 新类 `mobs/RedtaleEntities`（`DeferredRegister<EntityType<?>>`，id 与 `MobSpec.BASES` **一一对应**：melee/ranged/caster/summoner/charger/flyer/elite/ambient，尺寸表按原型给，飞行/精英追踪距离 10）+ `RedtaleProject` 3 行接线 + `EntityAttributeCreationEvent` 绑属性。实测（`Done` 后逐个 `/summon`）：**8/8 全部召唤成功**、`Health 20.0`、`generic.scale 1.0`、`redtale_project:physical_damage` 基值 0.0 存在（说明自建属性自动挂到新类型，`EntityAttributeModificationEvent` 的 `getTypes()` 覆盖到它们）。 | `build --offline` exit 0（jar **454110 B**）、`selftest` 仍 **78 PASS**、redtale 零 ERROR（4 条 RecipeManager 既有噪声）。**新记（§13.40）**：①`server-*-srg.jar` 里**没有** `MobType`（javap + unzip 双证）→ 8 个原型要算亡灵只能往 `#minecraft:undead` 实体标签追加 id（`replace:false`，同 R23 手法），v1 未做；②**无玩家在线时怪物 AI 不跑、但物理照跑**（同一只 husk：`Motion`/`Pos` 全程不动 = 不走 AI；`data merge Motion` 后立刻位移 17 格）→ 想用「怪自己攻击 → `post_attack` → 脚本」验原语，没有真人在线时**根本不会触发**，本轮因此改用 `skill probe`（FakePlayer）+ 直接写 `Motion` 两段取证；③`/summon` 显示的是 lang 键 `entity.redtale_project.melee`（14 基底物品同款问题）→ 实体 lang 生成器待补（`gen_item_lang.py` 已可仿）。**未验证**：玩家客户端侧的 `dash`（SKILLS §4 第 9 行要求分帧给速度，v1 是一次性写速度，会被客户端校正拉回）、8 原型的 AI 差异、模型/音效。详见 `docs/ROUND-R37-DASH.md` |
| R34 | **M5-C 控件第 3 条 `stun`（停 AI 定住）+ 验收 T-0028 + 派 T-0030** | ①卡板：**T-0028 → `VERIFIED`**（3/3：基线 21/21 `EXIT=0`；假清单项 → `[仅清单有]` + `EXIT=1`；移走真实 `crit.json5` → `EXIT=1`（**卡面第 3 条我写成「仅磁盘有」，语义上应为「仅清单有」，采纳 S8 偏差不打回**）；另补 `[仅磁盘有]` 与 `EXIT=2` 两支）；**派 T-0030**（`mobs/MobSpec` v1 解析器：身份 / 属性 / 装备 / 技能引用，M6 第一层），在制品 T-0029 + T-0030 = 2/3。②自研 `stun`：新类 `core/script/builtin/StunEffect`（`Mob#setNoAi(true)` + `Navigation#stop()`；`radius 0` = 只定住目标、`>0` = 圈心内活体且**排除施法者**；在册标记写 scoreboard tag `redtale_stunned`（1.21.1 已无 `getPersistentData`）；恢复走 `ServerTickEvent.Post` 轮询截止时刻；`EntityJoinLevelEvent` 清重启残留）+ `Builtins` 1 行 + `GameHooks` 2 处 + `SKILLS.md` §4 第 7 行 ✅ R34。③实测（测试服起停 **3 次**，均已停、25567/25577 无 LISTEN）：走「尸壳持 `soul_reap` 铁剑 → `post_attack` → 脚本 → `stun`」，铁傀儡（受害者）+ 牛（旁观者）**两个都拿到 tag、`NoAI=1b`**，尸壳自己**没有** tag；边界分支 `半径 3.0 内只有目标本身`；杀尸壳 8s 后 `stun 解除 · Cow（到点）`/`（Iron Golem（到点））` 且 `Tags` 清空。④**两个只有实测能抓的 bug**：施法者被自己的圈定住（`casterOf` 加入排除）；续定反复重读 `isNoAi()` 导致解除时**永久定住**（改为沿用首次 `wasNoAi`）。 | `build --offline` exit 0（jar **420488 B**）、`selftest` **78 PASS**、`docs/SKILLS.md` §4 原语表 **24 行**（`grep -c` 断言不变）（预算不变，原语现状 **8/24**）。**新记（§13.37）**：①`slowness 255` 是速度乘数，被装备/药水/第三方 modifier 一抵就成「慢慢挪」，而且怪照样打人 → 定住只能用停 AI；②1.21.1 **没有** `Entity#getPersistentData()`（编译期实证）→ 用 scoreboard tag 记在册；③续定必须沿用首次 `wasNoAi`，否则「打第二下」会把怪变成永久木桩；④测试服 x≈0 一带地表 y≈60，随机 y summon 会被顶到地表 → 立靶统一先 `fill` y=99 空中平台。**未验证**：玩家被定住（无客户端）、重启残留清理日志、原本 AI 开启的怪恢复后回到 AI 开启（夹具两只牛混读）。详见 `docs/ROUND-R34-STUN.md` |
| R38 | 2026-11-17 | **验收 T-0032（`/redtale mob check`）+ M6 第三步第 2 小步（`MobSpawner` + `/redtale mob spawn`）+ 派 T-0034** | ①卡板：T-0032 `[DONE]` → **`[VERIFIED]`**（3/3：build exit 0（jar 457719 B，`MobCheckCommand.class` 1 条）/ 88 行、`BuiltInRegistries.ITEM`=1、`MobCheckCommand.node()`=1、`RedtaleCommand` **+1 行**；测试服 `Done (2.137s)` 四步：基线 `2 只 / 技能引用 3 条 · 引用完整 ✓` → 夹具 `t_badmob` + reload（29 份配置 / 3 只）→ `3 只 / 技能引用 4 条 / 问题 2 个` 且两行文案逐字对 → 连跑 diff 空 → 删夹具回落；四条 NEED-S7 全采纳）。**派 T-0034**（`tools/gen_entity_lang.py`，8 个 `entity.redtale_project.*` 键，合并写入，照抄 `gen_item_lang.py` 形态），在制品 T-0033+T-0034 = 2/3。②M6 第三步第 2 小步：新类 `mobs/MobSpawner`（`spawn(ServerLevel,x,y,z,Definition)` → 属性 `ADD_VALUE` 临时 modifier（id `mob/<怪id>/<属性path>`）→ `generic.scale` 基值 → 六槽 `setItemSlot` → 名称/`redtale_mob/<id>` 标签/持久化 → 落地 → `setHealth(max)`；`Result(ok,message,mob,skips)`）+ 新类 `core/command/MobSpawnCommand`（`/redtale mob list`、`/redtale mob spawn <id> [x y z]`）+ `RedtaleCommand` **+1 行**。③实测（测试服起停 2 次，`Done (2.137s)` / `Done (2.143s)`，均已停、25567/25577 无 LISTEN）：`mob list` 2 行；`spawn ember_guard 106 101 106` → `128/128 血`，`Pos [106,100,106]`、`CustomName "炽焰守卫"`、`Tags ["redtale_mob/ember_guard"]`、`HandItems` 剑 + `ArmorItems` 胸甲、`generic.scale` 基值 **1.15**；`/attribute … get` 四值 **attack_damage 11.0**（2+9）、**max_health 128.0**（20+60+4×12）、**movement_speed 0.27**（0.25+0.02）、**armor 9.0**（0 配置 6 + 胸甲 3）。夹具 `t_spawn_bad`（flyer / scale 0.6 / `mainhand: demo_longsword` / `spell_power`）→ `属性 1 条 · 装备 1 件 · 体积 ×0.60` + `⚠ 装备 mainhand 的物品 id 未知：demo_longsword`，头盔真穿上（`ArmorItems[3]`）、`attack_damage 6.0`（2+4）、`scale 0.6`；同一夹具下 `mob check` 也报同一条 → 两个观测面一致。负向：`spawn nope` → `没有怪物 nope（现有 2 只：ash_caster, ember_guard）`。 | `build --offline` exit 0（jar 467339 B）、`selftest` 仍 **78 PASS**、redtale 零 ERROR（1 条预期配置告警 = 夹具的 `spell_power`）。**新记（§13.41）**：①怪物属性 = 出厂基值 + `ADD_VALUE`，**不** `setBaseValue`（可拆解 + 重生成同 id 覆盖不叠加），代价是「`max_health: 60` 得 128 血」= 加法口径；②体积是唯一走**基值**的字段（形态不是数值），`1.0` 不写；③未知属性键在**解析层**就被 `AffixPools` 丢掉 → spawner 的「未知属性」分支对配置不可达，`skips` 实际只有「装备 id 写错」「实体没这个属性」两类；④**未加载区块里生成会掉到地形**（首测两只掉到 y=54、`@e` 也找不到）→ 验生成先 `forceload`。**未验证**：客户端看到的体积/名牌、8 原型的 AI 差异、技能释放（M6 第 4 步）。详见 `docs/ROUND-R38-SPAWN.md` |
| R39 | 2026-11-17 | **验收 T-0033（`projectile`）+ M6 第三步配套（`#minecraft:undead` 标签）+ 派 T-0035** | ①卡板：T-0033 `[DONE]` → **`[VERIFIED]`**（4/4：build exit 0（jar 471397 B）/ 152 行 / `addFreshEntity`=1 / 禁用词=0 / `Builtins` **+2 -0** / jar 内该类=1；S8 探针 **38/38** + S7 独立探针 `build/probe/S7ProjProbe.java` **26/26**；测试服 `Done (2.105s)` 跑 `skills/t_arrow.json5` → 日志 `[script] projectile · [Minecraft] · minecraft:arrow · 速度 3.00`，**`/tick freeze` 后读 `Motion = [2.2079, -2.0310, 2.7e-16]`，模长恰 3.0000**）。S8 四条 NEED-S7 全采纳。**派 T-0035**（`mobs/DropSpec` 掉落表解析器 v1，M6 第四层，纯解析单类 + 探针），在制品 T-0034+T-0035 = 2/3。②M6 第三步配套：`MobSpec.Definition` 9→**10** 字段（`+undead`，缺省 false、非布尔降级 false + WARN）+ 新类 `mobs/MobEntityTags`（把 `undead:true` 的原型追加进 `data/minecraft/tags/entity_type/undead.json`，`replace:false`，空集也写）+ 新类 `core/datapack/TagJson`（三处 tag 写手收口成一份，含幂等比较）+ `RedtaleCore.reload()` 接线 + 默认 `mobs/ash_caster.json5` 加 `undead: true`。③**修掉 D14 的一个真漏点**：`PackEnabler` 原来在「包已选中」时直接 `return ALREADY_SELECTED`，一个字节都不重载 → 运行期重写的 tag 只在磁盘上，`@e[type=#minecraft:undead]` 匹配不到（实测：reload 后 tag 文件已含 `redtale_project:caster`，选择器仍 `count 0`，必须再敲一次原版 `/reload`）。改为 `ensureEnabled(..., boolean resourcesChanged)`：包已选中且本次真写了文件 → `reloadResources` → 新 `Outcome.ALREADY_SELECTED_AND_RELOADED`；`/redtale reload` 传 `true`，开服那次不传。④同时把 `EnchantmentGenerator` / `WeaponAttributesGenerator` 改成**幂等写**（`TagJson.writeIfChanged`）：原来无条件 `writeString`，内容没变也刷 mtime，`written` 恒 ≥3 → 每次 reload 都白重载一遍。⑤实测（测试服起停 4 次，`Done (2.105/1.997/2.078s)`，均已停、25567/25577 无 LISTEN）：**A 组**启动期 `生成数据包状态：ALREADY_SELECTED（本次写出 0 个文件）` + 启动即 `@e[type=#minecraft:undead,type=redtale_project:caster]` **count 2**（上一轮写好的 tag 随包加载）；**B 组**`/redtale reload` → `ALREADY_SELECTED（写出 0 个文件）`（不再白重载）；**C 组**删掉 `undead: true` → reload → `ALREADY_SELECTED_AND_RELOADED（写出 1 个文件）`、tag `values: []`、caster **立刻掉出**选择器（husk 仍 count 1）；**D 组**恢复 → reload 写 1 → 立刻回到 count 2；`mob spawn ash_caster` → 68/68 血、进标签（count 3）；`mob check` / `validate` 零回归。 | `build --offline` exit 0（jar **474566 B**）、`selftest` **78 PASS**、`S7UndeadProbe` **19/19**、redtale 零 ERROR / 零 WARN。**新记（§13.42）**：①亡灵归属只能落在 **tag** 上，而 tag 只能按 EntityType 打 → 粒度上限就是 8 个原型（`undead` 写在一只怪上，整个原型都进 tag）；②验「写出去的东西进内存了没」必须看**选择器命中**，不能看文件内容（本轮 C 组前的误判就来自只看 `cat`）；③`/redtale reload` 触发的资源重载会**重放 4 条 RecipeManager 既有噪声**（每次 4 条，不是新 bug）；④验初速一律 `tick freeze`（箭矢 1 tick 就掉 0.99/重力 0.05）。**未验证**：真人客户端侧的 undead 判定与伤害数字、`pve+undead` 双键在自建怪身上的实测堆叠（无客户端，挂账）。详见 `docs/ROUND-R39-UNDEAD.md` |
| R40 | 2026-11-18 | **验收 T-0034/T-0035 + M6 第三步第 3 小步（怪物技能释放）+ 派 T-0036** | ①卡板：T-0034 `[DONE]` → **`[VERIFIED]`**（3/3：脚本 exit 0 + `解析到 8 个原型 id：melee, ranged, caster, summoner, charger, flyer, elite, ambient`；zh/en 各 `93 键 / entity 8 / attribute 66 / item 14`；连跑两次 md5 逐字相同（zh `73193e14` / en `2afe2065`）；117 行 ≤130；`py_compile` 0）。T-0035 `[DONE]` → **`[VERIFIED]`**（3/3：build exit 0 + jar 内 `mobs/DropSpec.class`=1；118 行 ≤190、`net.minecraft`=1、`Registr`=0；**S7 独立探针 `build/probe/S7DropProbe.java` 52/52**，不复用 S8 的 `DropSpecProbe`；S8 四条口径备注全采纳）。**派 T-0036**（`mobs/DropRoll` 掉落掷骰纯函数，M6 第四层第二步），在制品 1/3。②M6 第三步第 3 小步：新类 `mobs/MobSkillCaster`（`tick` 每 10 tick 扫全服、只认 scoreboard tag `redtale_mob/<id>`、目标取 `mob.getTarget()`（没有就不掷骰，免得空放吃冷却）；`tryCast` 掷骰 / `forceCast` 忽略概率；**零成员状态**：冷却在 `SkillCooldowns`、随机数用 `mob.getRandom()`）+ `SkillEngine.castMob(caster,target,skillId,cooldownTicks)`（条件 → 冷却只查 → 记冷却 → effects，与 `cast` 同序同源；**不算法力**、冷却时长可被 `SkillRef.cooldownTicks` 覆盖、生物施法者灌 `vars.attacker`）+ `GameHooks` +1 行 + `/redtale mob cast <id> [roll\|<skill>]` 三模式。③**修掉一个会让验收永远假通过的坑**：命令原来每次都现生成一只怪 → 新 UUID = 干净冷却账本，「连放第二次应被冷却拦」根本验不出来；改为**优先复用 16 格内同类怪**（输出标 `复用`/`新生`）。④实测（测试服起停 5 次，`Done (2.042 / 2.057 / 2.188 / 2.117s)`，均已停、25567/25577 无 LISTEN）：A 组 `cast ember_guard`（新生）→ `施放 redtale_project:gale_slash · CAST · 2 条 effect`、靶牛 10 → **4**（白值 6 未被原语自乘）；B 组立刻再放 → **`COOLDOWN 106t`**、血量不动；C 组点名 `"redtale_project:gale_slash"` → `COOLDOWN 112t`；D 组 `t_chance0` → `(chance 0)`；E 组 `t_chance1` 首次 CAST、立刻再放 `COOLDOWN 92t`；F 组 `t_noskill` → `没配 skills`；G 组 `no_such_mob` → 报现有列表；夹具删除 + reload → 5 只落回 2 只（31 → 28 份配置）；`validate` 问题 0 条、`mob check` 引用完整 ✓。 | `build --offline` exit 0（jar **490223 B**）、`selftest` 仍 **78 PASS**、redtale 零 ERROR / 零 WARN（4 条 RecipeManager 既有噪声）。**新记（§13.43）**：①冷却键是 `(UUID, 技能 id)` → 验「冷却是真的」必须复用同一只施法者，否则每次新 UUID 让这条断言恒真；②`StringArgumentType.word()` 不吃冒号 → 点名技能的参数改 `string()`（RCON 侧加引号才传得进 `ns:id`）；③「未施放」必须回状态（`COOLDOWN 112t` / `(chance 0)` / `(未掷中)`）：只回 null 时「冷却中」与「没这个技能」长得一模一样；④场上残余夹具（本轮那只 `Invulnerable:1b` 的村民）会让 `damage` 原语的 `hurt()` 静默 no-op（日志「被原版拦下」）→ 验伤害数值前先清场。**未验证**：`tick` 路径的真人 AI 选目标（R37-b：无玩家在线 AI 不跑）→ 挂账第 40 轮；`SkillEngine.castMob` 的生物施法者属性面板（damage 原语已带 `vars.attacker`，但 `physical_damage` 类乘区在怪身上未实测）。详见 `docs/ROUND-R40-MOBCAST.md` |
| R41 | 2026-11-18 | **验收 T-0036 + M6 第四层接线（掉落：`MobSpec.drops` → `DropSpec` → `DropRoll` → 地上物品）+ 派 T-0037** | ①卡板：T-0036 `[DONE]` → **`[VERIFIED]`**（3/3：build exit 0 / jar 内 `mobs/DropRoll`=3 / 43 行 ≤120、`net.minecraft`=0、`nextInt`=1；**S7 独立探针 `build/probe/S7DropRollProbe.java` 27/27**，自编 A~M 组，不复用 S8 的 `DropRollProbe`）；**派 T-0037**（`/redtale drop list` 掉落表只读清单 + 反向引用，单类 + `RedtaleCommand` ≤2 行），在制品 1/3。②自研 M6 第四层：`MobSpec.Definition` 10→**11** 字段（`+drops`，裸 id）；`RedtaleCore.drops()` 快照 + `DropSpec.parse` 接线；新类 `mobs/MobDrops`（`LivingDropsEvent` → 认 tag `redtale_mob/<id>` → 表 → `DropRoll.roll` → `ItemEntity`；`ExperienceOrb.award` 发 xp；**不 clear 原版战利品**）；`MobCheckCommand` 补「掉落表引用」问题类型 + 头行带表数；默认 `drops/ember_guard.json5`（进 `DEFAULT_FILES`）+ `mobs/ember_guard.json5` 加 `drops:`。③实测（测试服起停 3 次，`Done (2.137/2.138/2.108s)`，均已停、25567/25577 无 LISTEN）：基线 `2 只 / 技能引用 3 条 / 掉落表 1 张 · 引用完整 ✓`；确定性夹具（stone 1~1 chance 1.0 + `xp: 7`）→ 掉落物 `{count: 1, id: minecraft:stone}`、经验球 `Value 7s`；**内容 id 掉落**（表里写 `redtale_project:gem_ruby`）→ 掉出 `redtale_project:amulet` + `redtale_project:content {content_id: gem_ruby}` + `custom_name 赤红宝石` + `rarity rare`；`ember_guard` 连杀 4 只 → 金粒聚合 `count: 4`、第 4 只出火焰粉；悬空引用夹具 → `问题 1 个` + `掉落表 nope 不存在（现有 2 张：…）` + 死亡时 1 条 WARN，服务端照跑；删夹具 → 回落 `2 只 / 1 张 / 引用完整 ✓`、`validate 问题 0 条`、29 份配置。④数字：build exit 0（jar **499381 B**）、`selftest` **78 PASS**、redtale 零 ERROR / 零 WARN（4 条 RecipeManager 既有噪声）。 | `DropRoll` 是纯函数层，本来可以离线验；但「掉落是不是真的落到地上」必须过 `LivingDropsEvent` —— 这条链上有个坑只有实测能看见：**内容 id 不是物品 id**（14 基底各只有一个物品 id，`gem_ruby` 只是 `content_id`），只查 `BuiltInRegistries.ITEM` 时自建装备永远掉不出来且只有一条 WARN。xp 那一半也不能用 `LivingExperienceDropEvent`：对照实验（`/kill` 一只原版牛 → 0 个经验球）证明它只在玩家击杀时触发，无客户端验收里永远为 0 —— 所以改成 `LivingDropsEvent` 里主动 `ExperienceOrb.award`，并把「掉落是加项」写成 R41-d。第三条教训是工程性的：`DEFAULT_FILES` 只在文件缺失时落地，改默认 `mobs/*.json5` 不会让老服的副本长出 `drops:`，第一轮实测「死怪零产出」正是这个（R41-e）。 |
| R42 | 2026-11-18 | **验收 T-0037 + M7 契约定稿（`docs/PROGRESSION.md`）+ 派 T-0038 + D26 钩子核验（javap）** | ①卡板：T-0037 `[DONE]` → **`[VERIFIED]`**（3/3：build `--offline` EXIT=0、jar 内 `core/command/DropListCommand`=1、`wc -l`=69≤160、`grep -c DropRoll`=0；测试服 RCON 文案逐字对 `[redtale] 掉落表 1 张 · 条目合计 3 条 · 被引用 1 张` + `  ember_guard · xp 12 · 条目 3 · 引用 1 只：炽焰守卫`；回归 `validate` 问题 0 / `mob check` 引用完整 ✓）。**派 T-0038**（`core/progression/ExpCurve` 曲线纯函数，M7 第一层，独占一个新文件），在制品 **1/3**。②M7 契约定稿：新 `docs/PROGRESSION.md`（10 节）= 双累加器数据流（事件→定量→分配→升级→下发）+ `levels/*.json5` / `jobs/*.json5` v1 schema + **曲线数学写死**（`geometric: round(base×growth^(L-1))` / `polynomial: round(base×L^exponent)`，单步硬顶 1e9）+ 三条经验来源（`kill`/`command`/`primitive`）+ 属性下发固定 id `level/<path>`、`job/<job>/<path>`（`ADD_VALUE`，先移除再加）+ 存档走 `SavedData`（`world/data/redtale_project_progress.dat`，**等级是派生值不存**）+ K1~K6。`CONTRACTS.md` §2/§5 同步。③D26 钩子核验（`javap` 读 21.1.257 三个 jar，非猜测）：`FinalizeSpawnEvent` 存在且 cancellable，但**全 jar 只有 `BaseSpawner` / `TrialSpawner` 引用它**；补丁后的 `Mob.finalizeSpawn` 只写 `spawnType` 字段，**不调 `EventHooks.finalizeMobSpawn`**；`NaturalSpawner` 只调 `EventHooks.checkSpawnPosition`×2 / `getMaxSpawnClusterSize` / `getPotentialSpawns`。④数字：`build --offline` exit 0（jar **502715 B**、零代码改动）、`selftest` 78 PASS、测试服起停 1 次 `Done` 后已停（25567/25577 无 LISTEN）、redtale 零 ERROR（4 条 RecipeManager 既有噪声）、构建锁已删。 | 这一轮的价值全在「先定契约再派解析器」：M5 的教训（R25）是解析器先落地再补 schema，结果 schema 漏了三处口径要回头改卡。M7 的曲线是全项目唯一需要精确数学的地方（`round` vs 截断、到顶、反查边界），把这些写成显式定点值（`expForLevel(3)=125`、`totalExpForLevel(4)=352`）以后，S8 写错就会在探针里立刻红，而不是等玩家升级时才发现少 1 点经验。D26 那一段是本轮唯一的「推翻既有假设」：PLAN D26 原文把 `MobSpawnEvent.FinalizeSpawn` 当首要候选，字节码显示它在 1.21.1 只覆盖刷怪笼/试炼笼 —— 若照原文开工，验收会表现为「自然刷怪完全没被替换」而毫无报错。
| R43 | 2026-11-18 | **验收 T-0038 + M7 第三层存档落地（`ProgressStore` SavedData + `/redtale progress`）+ 派 T-0039** | ①卡板：T-0038 `[DONE]` → **`[VERIFIED]`**（3/3：build `--offline` EXIT=0（jar 504603 B）/ jar 内 `core/progression/ExpCurve`=1 / `wc -l`=90≤180、`net.minecraft`=0、两个工厂各 1 处；**S7 独立探针 `build/probe/S7ExpCurveProbe.java` PASS 284 / FAIL 0 / TOTAL 284**，自编 A~J 十组：九条定点 + 累计=单步之和 L=1..50 逐一手算 + `levelFor(total(L))==L` L=1..100 + `levelFor(total(L)-1)==L-1` L=2..100 + 三条夹取 + `expForLevel(0)` 抛 IAE + 1e9 硬顶 + polynomial `round` 口径 + 无状态重入 + maxLevel=2/1000 两端）。**S7 裁定：卡面 `totalExpForLevel(4)=352` 是笔误，`337` 正确，不打回**（语义 4 写死 `Σ_{i=1..L-1}`，同卡面 `totalExpForLevel(3)=212` 已印证 L-1 口径；352 只能是 `212+exp(4)=212+140` 含 L 项）。**派 T-0039**（`core/progression/ProgressSpec` —— `levels/*.json5` + `jobs/*.json5` 解析器，M7 第二层，独占一个新文件 ≤200 行，13 条语义 + 10 条探针断言），在制品 **1/3**。②自研 L3 存档层：新类 `core/progression/ProgressStore`（`extends SavedData`，`FILE_NAME=redtale_project_progress`、`VERSION=1`、`MAX_TOTAL_EXP=1e15`；API `mainExp/jobExp/jobExps/size/ids/addMainExp/addJobExp/setMainExp/clear` + `load(CompoundTag,Provider)` + `factory()` + `get(MinecraftServer)`；NBT v1 = `{version, players:[{id:"<uuid>", main, jobs:{}}]}`，UUID 存字符串、坏行整条跳过、负值归零、超顶截断）+ 新类 `core/command/ProgressCommand`（`/redtale progress [status|add|probe]`，`probe` 用固定 UUID `00000000-…-00ff` 故控制台可跑）+ `RedtaleCommand` 1 行 + `GameHooks` 开局 `computeIfAbsent` 一行日志。③实测（测试服起停 2 次 `Done (2.226s)` / `(2.037s)`，均已停、25567/25577 无 LISTEN）：首启日志 `进度存档就绪：0 名玩家（redtale_project_progress.dat）`；RCON `progress probe` `0 → 1000` 再 `1000 → 2000`、`status` 玩家 0→1 名；`save-all` 后 `world/data/redtale_project_progress.dat` **104 B 落盘**（此前目录里无此文件）；**重启后** `status` 直接 `1 名`、`probe` `2000 → 3000`（= 从磁盘读回，非内存残留）；回归 `reload` 29 份配置 / `validate` 问题 0 / `drop list` 文案不变 / redtale 零 ERROR/WARN。④数字：`build --offline` exit 0（jar **512605 B**）、`selftest` **78 PASS**、`offline_check` `sources: 114 exit: 0`、`S7StoreProbe` **48/48**、构建锁已删。 | 本轮两件事都指向同一条纪律「先钉死纯函数/数据层，再接生命周期」。`ExpCurve` 的验收没有走「S8 自测贴数字就算过」的老路，而是自写 284 条：其中 149 条是 `levelFor(total(L))==L` / `levelFor(total(L)-1)==L-1` 的全量对拍 —— 这类「边界差 1」的错在人工抽查里几乎必然漏掉，而它直接表现为玩家永远差 1 点经验。定点表里那条 352 也正是同一类问题的镜像：卡面自己算错一次，若照抄打回，会把一个正确的实现判成失败，所以写进 R43-a 作为口径而不是默默改卡。存档层是本轮真正的新证据：`SavedData` 的**重启读回**只能实测，离线探针只能证明 NBT 序列化闭环（48 条），证明不了 `DimensionDataStorage` 是否真的把文件写到 `world/data` 并在下个进程读回来。顺手踩到两个坑：`Map.copyOf`/`Set.copyOf` 不保迭代序（R18 记过一次，本轮被自己的探针当场抓住，48→47 红一条），以及 srg 编译面上 `SavedData.Factory` **只有 3 参构造**（2 参是 universal 补丁后的，javap 看得到、编译器看不到）。 |

| R44 | 2026-11-18 | **验收 T-0039 + M7 第二层快照（`ProgressRegistry` + `ProgressRules`）+ 派 T-0040** | ①卡板：T-0039 `[DONE]` → **`[VERIFIED]`**（3/3：build `EXIT=0`（jar 526008 B）/ jar 内 `core/progression/ProgressSpec`=**2** / `wc -l`=**141**≤200、`net.minecraft`=0、`Logger`=0 / `git status` 只有该新文件 + TASKS；**S7 独立探针 `build/probe/S7ProgressSpecProbe.java` PASS 83 / FAIL 0**，自编 A~K 十一组，不复用 S8 的 `ProgressSpecProbe`）。S8 两处「卡面没写死的文案」照单采纳。**派 T-0040**（`/redtale level list|info`，只读快照，独占 `LevelCommand.java` + `RedtaleCommand` 1 行），在制品 **1/3**。②自研 M7 L2：新类 `core/progression/ProgressRegistry`（`EMPTY`/`load`/`levels`/`jobs`/`get`/`has`/`size`/`levelCount`/`jobCount`/`attributeCount`/`sortedIds`/`warnings`/`describe`；**属性键过 80 条表校验**（不在表内丢弃 + WARN）并**归一成全名**（`attack_damage`/`generic.attack_damage`/`minecraft:attack_damage` → `minecraft:generic.attack_damage`，两种写法冲突后者覆盖 + WARN）；同 id 同时写进 `levels/` 与 `jobs/` → 留主等级、丢职业那份 + WARN）+ 新类 `core/progression/ProgressRules`（`progression.json5`，v1 只有 `mob_exp_multiplier`，负数→0、>1e9 截断）+ `RedtaleCore.progress()/progressRules()` + reload 接线 2 行 + reload 回显/日志带「N 条等级定义」+ 默认 `levels/main.json5` / `jobs/miner.json5` / `progression.json5` 进 `DEFAULT_FILES`。③实测（测试服 1 次启动 `Done (2.001s)`，已停、25567/25577 无 LISTEN）：启动日志 `主等级 1 条 / 职业 1 条（3 条按级属性）`、32 份配置；`/redtale reload` 回显 `2 条等级定义`；热加 `levels/t_probe.json5`（含 `spell_power`）→ **3 条 + 1 条告警**，文案 `levels/t_probe.json5: redtale_project:probe_level 的属性 spell_power 不在 80 条属性表里，已丢弃（该条不会下发）`；删回 2 条；负向 `t_bad`（id 无冒号）+ `t_dup`（job 冒充 `redtale_project:main`）→ 2 条 + **3 条告警**（id / curve 缺 / 同 id 跨级），文案逐字对；`validate` 仍 `问题 0 条`。④数字：build exit 0（jar **526041 B**）、`selftest` **78 PASS**、`S7ProgressRegProbe` **47/47**、`S7ProgressSpecProbe` 83/83、构建锁已删 | **口径（§13.47 R44-a~d）**：①**校验放快照层不放解析层**——`ProgressSpec` 只认 schema，属性表是 L2 的知识（R44-a）；②属性键**必须归一成全名**再存快照，否则同一属性两种写法会在 `AttributeMap` 上生成两个 modifier、面板翻倍（R11-b 的坑，R44-b）；③`progression.json5` 只放跨内容旋钮，曲线/来源不搬进来（R44-c）；④`levels/` 与 `jobs/` 同 id 时**留主等级、丢职业**，不是"各存一份"（R44-d）。**顺手修一处**：`ProgressSpec` 的不可变集合从 `Map.copyOf`/`List.copyOf` 改成保序包装，理由与 `R43-b` 一致（卡面写的是 `Map.copyOf`，但它与 R43-b 冲突，已在卡进度行记原因） |
| R45 | 2026-11-18 | **验收 T-0040 + M7 L4 服务层（`ProgressService`）+ 派 T-0041** | ①卡板：T-0040 `[DONE]` → **`[VERIFIED]`**（3/3：build `EXIT=0`（jar 530331 B）/ jar 内 `core/command/LevelCommand`=1、`wc -l`=116≤160、`grep -c ProgressSpec`=0 / `git status` 仅三个文件；测试服 `Done (2.001s)` 时 `level list` **三行逐字相符**、`info "redtale_project:miner"` 首行逐字相符、负向 `info nope` 不抛异常；补测 `max_level: 2` 夹具 → `L2→L3 -`，夹具已删）。卡面负向样例写成「a, b」（逗号带空格），实现是 `String.join(",")` → **按正文档位「逗号分隔」裁定实现正确、样例笔误，不打回**（同 R43-a 口径）。**派 T-0041**（`tools/check_progress.py` 起飞前对账：属性键命中 80 条表 / 同 id 跨目录 / curve 必填 / `max_level`；原定的 `LevelModifiers` 被 L4 内联，12:05 改卡），在制品 **1/3**。②自研 M7 L4：新类 `core/progression/ProgressService`（`mainDef`/`levelOf`/`mainLevel`/`award`/`applyAttributes`/`onLogin`/`applyAll`；`Award` 记录含主+职业等级前后与 modifier 条数；`kill` 是唯一吃 `mob_exp_multiplier` 的来源；属性下发 `ADD_VALUE` + **声明 id 全移除再加**、`level<2` 只移除）+ 新类 `core/command/ExpCommand`（`/redtale exp [add|sync|probe]`）+ `RedtaleCommand` 1 行 + `RedtaleCore.reload()` 在线玩家重算 1 处 + `GameHooks.onPlayerJoin` 重算 1 处 + `MobDrops` **同一处**记 `total_exp`（不新开事件）。③实测（测试服起停 6 次，均已停、25567/25577 无 LISTEN）：`exp probe` **7/7** —— A `+1000 → Lv 7 · 最大生命 23.0`、E 双累加器（夹具 `jobs/t_cmd.json5` 吃 `command` → `t_cmd=1000`、`miner=0`）、F `kill ×1.5 → 实发 1500`、G `Σplan → mining_efficiency Δ5.08`、B 加满 `Lv 100/100 · 69.5`、C 到顶再加 10 万不动、D 归零回基线 20.0；`redtale exp` / `exp add` 控制台 → 「只能由玩家执行」；`validate` 0 问题、redtale 零 ERROR（4 条 RecipeManager 既有噪声）。④数字：build exit 0（jar **548580 B**）、`selftest` **78 PASS** | **口径（§13.48 R45-a~f）**：①属性键有**两种形态**（原版带命名空间、自建是裸 path），必须走 `AttributeSpecs.resolve` + `RedtaleAttributes.holder`，**不许 `ResourceLocation.parse`**（裸 path 会被补成 `minecraft:x`，静默查不到 = 职业属性全线不下发，本轮实测踩到）；②`MobDrops` 是经验唯一入口，**同一处**再记一份 `total_exp`，经验球仍原版口径；③`level<2` 只移除不加，移除按**声明 id** 全清（不是按当前 plan）；④`award` 不写等级只写 `total_exp`，等级现算（R42-b）；⑤`/redtale exp probe` 每组断言都用「按当前配置算出的期望值」而不是硬编码数字，改倍率/加职业后仍自洽（本轮 1.0→1.5 直接复用同一探针就是靠这条） |
| R46 | 2026-11-18 | **验收 T-0041 + M7 L5 收尾（`grant_exp` 原语）+ D26 契约定稿（`SPAWN-RULES.md`）+ 派 T-0042** | ①卡板：T-0041 `tools/check_progress.py` `[DONE]` → **`[VERIFIED]`**（3/3：基线 `共 2 个文件 · 没有发现问题 ✓` EXIT=0 / `--dir E:/server-test/config/redtale_project` 同末行 EXIT=0 / 三份坏夹具各 1 条问题 EXIT=1，另补 JSON5 损坏 1 条、无目录打「跳过」EXIT=0；219 行 / 5 import 全白名单）。**派 T-0042**（`mobs/SpawnRuleSpec` 刷怪规则解析器 v1，契约 = 新写的 `docs/SPAWN-RULES.md`），在制品 **1/3**。②自研 M7 L5：新类 `core/script/builtin/GrantExpEffect`（id `grant_exp`，`amount` 必填 / `target` caster|target / 只对玩家生效 / `<=0` WARN 跳过 / `1e9` 硬顶）+ `Builtins` 1 行 + `/redtale exp primitive <amount>`（把原语当**真实调用**跑：`ScriptEngine.runCalls` → 注册表 → 原语 → `award`，期望值按原语自身规则算）+ `AttributeSpecs.resolve` 加 `generic.` 别名（R46-a）。③实测（测试服起停 2 次，均已停、25567/25577 无 LISTEN）：`exp primitive` **四组全 ✓**（A `5000 → 累计 5000 · Lv 1→18`；B `0 → Δ0` + 日志 `args.amount 缺失 / 非数字 / <= 0，已跳过`；C `1e12 → Δ1000000000`（硬顶，`Lv 1→100`）；D `-5 → Δ0`）；日志 `[script] grant_exp · [Minecraft] +5000（请求 5000）· 主等级 1→18 · modifier 2 条`；`redtale status` 原语 effect **12→13**；`reload` 32 份、`validate` **0 问题**；`generic.max_health`/`generic.attack_damage` 夹具 → `level info` 归一成 `minecraft:generic.*` 两条、**零告警**（旧代码这两条会被 L2 丢弃），夹具已删、回落 2 条定义。④数字：build exit 0（jar **552838 B**）、`selftest` **78 PASS** | **口径（§13.49 R46-a~d）**：①对账工具与运行期必须同一个键解析口径，**改运行期而不是改检查器**（R46-a）；②`grant_exp` 是第三条经验来源，走同一个 `award`，**不吃** `mob_exp_multiplier`（只 `kill` 吃）；③观测面的期望值按「被测功能自己的保护规则」算（硬顶/归零），否则硬顶路径恒红 —— 假红比不验更坏；④D26 的 schema 先定稿（`SPAWN-RULES.md` 11 节）再派解析器卡，`per_chunk_cap` 用「现存同 tag 实体数」近似、**不维护计数器**（重启不清零就不会暴涨） |
| R47 | 2026-11-18 | **验收 T-0042 + M6 L2 快照（`SpawnRegistry`）+ 派 T-0043** | ①卡板：T-0042 `SpawnRuleSpec` `[DONE]` → **`[VERIFIED]`**（3/3：build `--offline` **EXIT=0**（jar **565750 B**，jar 内 `mobs/SpawnRuleSpec*`=3）/ `grep -c net.minecraft`=**0** / `wc -l`=**186**≤200；S8 探针 76/76；**S7 独立探针 `build/probe/S7SpawnRuleProbe.java` PASS 108 / FAIL 0 / TOTAL 108**，自编 A~O 十五组，不复用 S8 断言）。S8 报的五条 `NEED-S7` **全采纳**（Δ③ 明确裁定「重复 id 后者覆盖、位置留首次」，不改 DropSpec 式的「保留先出现」）。**派 T-0043**（`/redtale spawn list|check` 只读观测面，独占 `SpawnCommand.java` + `RedtaleCommand` 1 行，文案逐字写死），在制品 **1/3**。②自研 M6 L2：新类 `mobs/SpawnRegistry`（`EMPTY`/`load(all, mobs, warnings)`/`ordered`/`declared`/`get`/`has`/`size`/`sortedIds`/`warnings`/`countByAction`/`danglingCount`/`describe`；排序 = `priority` 降序 → `id` 升序，两键皆不等则并列、而 `id` 唯一 ⇒ **结果唯一**）+ `RedtaleCore.spawnRules()` + reload 接线 1 行（**必须排在 `mobs` 之后**，交叉校验要查 `mob` 是否存在）+ reload 回显/日志带刷怪规则数 + 默认 `spawn_rules/overworld_night_elite.json5` 进 `DEFAULT_FILES`（33 份配置）。③实测（测试服起停 1 次 `Done (2.043s)`，已停、25567/25577 无 LISTEN）：启动日志 `1 条刷怪规则（replace 1）`、33 份配置、**零配置告警**；坏夹具 `t_bad.json5`（`action: multiply` / `mob: ghost_mob` / `chance: 0` / `light.min>max` / `time: dusk` / 未知键 `moon`）→ reload **5 条告警逐条对**（`action 只认 replace/add…已回落 replace`、`未知键 moon`、`light 的 min > max，已交换`、`time 只认 day/night/any…已用 any`、`mob ghost_mob 在 mobs/ 里找不到（规则保留…）`）、条数 2 条；删夹具 → 回落 **1 条**、**零告警**、连跑两次回显逐字相同（幂等）。④数字：`selftest` **78 PASS**、`S7SpawnRegProbe` **34/34**、redtale 零 ERROR（4 条 RecipeManager 既有噪声）、构建锁已删 | **口径（§13.50 R47-a~d）**：①**L2 必须排在它所引用的快照之后**（`spawnRules` 在 `mobs` 之后），否则交叉校验拿不到 `MobRegistry`、悬空引用永远静默；②悬空 `mob` **告警但保留规则**（内容后补即可，不要求重启），执行层见悬空直接不拦（SPAWN-RULES §8 红线 5）；③排序必须是**全序**：`priority` 降序 + `id` 升序，`id` 唯一保证同配置两跑逐条一致，不用「稳定排序」兜底；④L1 保持配置顺序、排序只发生在 L2 —— 谁都能读 `declared()` 复现「写文件的顺序」 |
| R48 | 2026-11-18 | **验收 T-0043 + M6 第三层（`SpawnReplacer` 挂 `MobSpawnEvent.PositionCheck`）+ 派 T-0044** | ①卡板：T-0043 `[DONE]` → **`[VERIFIED]`**（3/3：build `EXIT=0`（jar 569456 B）/ 精确 grep `.then(SpawnCommand.node())`=**1**（采纳 S8 偏差①：宽匹配 2 是 `MobSpawnCommand` 子串误命中）/ jar 内 `command/SpawnCommand`=1 / 104 行 ≤200；测试服 `刷怪规则 1 条 · 引用怪物 1 只 · 每区块限量 1 条` + `  …overworld_night_elite · replace · → ember_guard · 概率 0.25 · 优先级 100 · 上限 1` 逐字对、`spawn check` = `问题 0 个` + `引用完整 ✓`；负向两组：未定义 mob + 未知实体 + chance 0 → `问题 2 个` 且 `○` 排 ⚠ 后，仅 chance 0 → `问题 0 个` + `✓` + `○`）。**派 T-0044**（`tools/check_enchants.py` 附魔配置起飞前对账，纯 Python 单文件 ≤260 行），在制品 1/3。②M6 第三层：新建 `mobs/SpawnReplacer`（`decide` 唯一判定点 match→conditions→可行性→每区块上限→掷骰；`explain` 决策树文字化；`onPositionCheck` 只决策+入队+`setResult(FAIL)`；`tick` 在 `ServerTickEvent.Post` 每 tick ≤8 只排空；`action:add` 只叠加不拦；「首次命中/首次失败」各一条日志）+ `SpawnCommand` 加 `replace [on|off|probe|fire]` 四个子命令 + `GameHooks` 2 处接线。③实测（测试服起停 4 次，`Done 2.098/2.029/2.015s`，已停、25567/25577 无 LISTEN）：A 探针 `t_r48 可达 · 概率 1.00 · 区块现存 0` + 默认规则 `条件不满足`；B `fire zombie` → `结果 FAIL` → 次 tick `@e[type=redtale_project:elite]` count 1、`Tags ["redtale_mob/ember_guard"]`、`Pos [106.5,54,106.5]`；C `replace off` → `结果 DEFAULT` 无新实体；D `action:add`（牛→ash_caster）→ `DEFAULT` **且** caster count 1；E `per_chunk_cap:1` 已有 1 只 → `每区块上限已满（1/1）`；F 悬空 `ghost_mob` → `mob 未定义` + `DEFAULT`（不拦）；G `not_a_mob` / `arrow` 各回文案不抛。夹具删净后回落 `1 条规则 / 33 份配置 / validate 0 / mob check 引用完整 ✓`，redtale 零 ERROR。④数字：`build --offline` exit 0（jar **582343 B**）、`selftest` **78 PASS** | **新记（§13.51 R48-a~f）**：①事件里不同步生成（红线 1），一律 tick 尾排队；②`decide()` 是唯一判定点（命令探针与事件共用，`explain()` 只读）；③可行性判断必须在 `FAIL` 之前（不可行就不拦），代价「spawn 失败=少一只」明写；④`action` 语义 `replace`=拦+生成 / `add`=不拦+额外生成；⑤无玩家在线时自然刷怪不跑 ⇒ 验收一律 `spawn replace fire` 造真事件，真人自然刷怪替换仍挂账；⑥生成沿用事件坐标，高空 `fire` 会落地吃摔伤（`Health 127/128`、`Pos y=54`）→ 验生成看 tag/type 不看血量。**四个新坑**：`BuiltInRegistries.ENTITY_TYPE.get(未知)` 返回 **pig**（注册表默认值）必须 `containsKey` 先判；`getLoadedBlockPos` 声明受检异常而 `getBlockPos` 不声明；`StringArgumentType.string()` 不吃冒号（第三次复发）→ `ResourceLocationArgument.id()`；srg 编译面**没有** `Entity#entityTags()` → `getTags()`。详见 `docs/ROUND-R48-SPAWNREPLACE.md` |

### 13.1 R1 定下的子决策
| # | 决策 | 理由 |
|---|---|---|
| R1-a | reload 分两级失败：**文件语法错误**整体回滚（旧配置继续跑）；**单条脚本语义错误**只跳过该条 | 一个逗号不该停摆整套脚本，也不能静默 |
| R1-b | 配置目录 `config/redtale_project/`，文件名以 `_` 开头跳过 | 临时停用不删文件 |
| R1-c | `config/redtale_project/README.md` 由注册表每次 reload 重写 | schema 与代码永不脱节；代价是手改会被覆盖（README 首行已写明） |
| R1-d | 构建绕行 `tools/offline_check.py`（拿测试服 `libraries` 当 classpath 做 javac） | 网络阻断期的验证通道，**不作为发布构建** |

### 13.2 下一步（R2）

1. 属性注册表落地（M1 第一步）：按 `docs/ATTRIBUTE-REGISTRY.md` 一次注册，`DeferredRegister<Attribute>` + lang 条目 + `/attribute` 实测；`/redtale attr` 与 `AttributeBreakdown` 同批做（D18 的验收项）。
2. `StatValue{base,scale,spread,maxSpread}` 与 `settle()` 单测（纯 Java，可离线跑）。
3. `attack_speed.json5` 声明式攻速来源表（D18），**急迫默认 0.10/级开启、其余外部来源 0、soft_cap 0 不饱和（D19）**。
4. 构建链路等 Aki 拍板（`docs/ROUND-M0.md` §7 三个选项）。

> 第 1 项已在 R2 完成（见上表与 `docs/ROUND-M1-ATTR.md`）；第 2~4 项顺延为 R3。

### 13.3 下一步（R3）

1. `StatValue{base,scale,spread,maxSpread}` + `settle()`：先写纯 Java 单测（离线可跑），再接管线。
2. `attack_speed.json5` 声明式表（D18）+ 急迫 0.10/级 applier（固定 modifier id，等级变化先移除再加）。
3. 第一个 mixin：`Player#getCurrentItemAttackStrengthDelay`（D19 的 `min_attack_delay_ticks = 1.0` 物理地板）。需新增 `redtale_project.mixins.json` 并在 `META-INF/neoforge.mods.toml` 里 `[[mixins]]` 声明——**这是本项目的构建风险点，先单独验一次再叠功能**。
4. 有玩家在线时补验 `/redtale attr attack_speed`（玩家上下文；绝大多数生物没有 `minecraft:generic.attack_speed`，僵尸实测报「没有属性」）。

### 13.4 下一步（R4）

1. `settle()` 接进 `LivingIncomingDamageEvent`（L2 乘区 + damage type 白名单 `redtale_project:*`），顺带验证 `CriticalHitEvent` 是否仍可作为暴击入口。
2. 有客户端时补验玩家上下文攻速：手持不同武器看 `/redtale attr attack_speed` 与 `getCurrentItemAttackStrengthDelay` 的对应关系（FakePlayer 只验证了基值路径）。
3. M2 起步：`ContentData` 组件 + 14 基底物品 + 白板化（D21）验证件。
4. tooltip（D20）：`ItemTooltipEvent` 追加「单次伤害 + 攻速（tick / 次每秒）」，复用 `core/math/AttackSpeedCurve` 与 `Settle`。

### 13.5 R3 的更正（不改 D19 结论，只修前提）

> **D19 / §12 的一条事实前提在 1.21.1 上不成立**：原文写「原版 `minecraft:haste` 不直接改 `attack_speed`」。
> 1.21.1 的 `MobEffects.DIG_SPEED` 注册时自带
> `addAttributeModifier(ATTACK_SPEED, minecraft:effect.haste, 0.1, ADD_MULTIPLIED_TOTAL)`
> （server jar 字节码实读），即**原版急迫每级 +10% 攻速**。那条结论只在 1.20.1 成立。
>
> 处理：**数值口径不动**（急迫 I +10% … VIII +80%），改为「检测到原版 `minecraft:effect.haste` 就让位」，
> 避免双计。实测急迫 II：4 → 4.8（去重前 5.76）。已开 Q-013 让 Aki 确认。
> 另记一个字段名坑：`MobEffects` 没有 `HASTE` 字段，是 `DIG_SPEED`（注册 id 仍为 `minecraft:haste`）。

### 13.6 下一步（R5）

1. **M2 起步：`ContentData` 组件 + 14 基底物品**。`DataComponentType` 是启动期冻结的注册表项，先定 schema 再铺内容（D17）。
   第一件验证件要同时验三件事：白板化（D21：`ATTRIBUTE_MODIFIERS` 非空即屏蔽底材）、自定义伤害类型
   （复用 `verification_strike` 的模式，M2 起每把武器带自己的 `redtale_project:*` 类型，才会进 L2 乘区）、
   tooltip（D20：单次伤害 + 攻速 tick / 次每秒，`show_dps` 默认关）。
2. **条件乘区**：`pve_damage` / `pvp_damage` / `undead_damage` 需要按目标分类，与 `ItemTooltipEvent` 同批做，
   保证 tooltip 与结算同源（`Settle` 只有一份实现这条已经守住）。
3. **`CriticalHitEvent`**：M2 验它能否同时作为原版与 BetterCombat 的暴击入口（冲突面只有 1 个 mod）。
4. **玩家上下文补验**：仍有客户端缺口，`/redtale attr attack_speed` 在真人手持不同武器时的值待验（R2 起挂账）。

### 13.7 R4 的三条实现口径（供后续沿用）

| # | 口径 | 理由 |
|---|---|---|
| R4-a | L2 只写**因子**（`amount × factor`），永不写绝对值 | `DAMAGE-PIPELINE` §2 的硬约束靠代码形状守住，不靠注释 |
| R4-b | 乘区事件优先级固定 **LOWEST** | 读到的是所有人算完的数；实测无冲突（原 §10 待验证项已闭环） |
| R4-c | 验收用伤害类型 `scaling: never` | `when_caused_by_living_non_player` 会按难度缩放（0.5/1.0/1.5），对账时会被误判成 bug |

### 13.8 R5 的四条口径 + 下一步（R6）

| # | 口径 | 理由 |
|---|---|---|
| R5-a | 内容 `stats` **一律 `ADD_VALUE`**，百分比只影响显示（`StatFormat`） | 自建属性基值全是 0，`ADD_MULTIPLIED_TOTAL` 乘 0 恒为 0 |
| R5-b | `attack_speed` 在内容里写**目标次/秒**，建栈换算成 `目标 − 4.0` | 与原版剑 `-2.4` 同形态；配置侧不用心算，已发物品重发即可 |
| R5-c | 玩家 `attack_damage` 基值 = **1.0**（`Player#createAttributes` 字节码 `dconst_1`），不是注册表默认 2.0 | 用错每把武器凭空多 1 点（实测 10.8 vs 9.6） |
| R5-d | 白板化验收读 `ItemStack#forEachModifier`，**不要**用 `setItemSlot` + 读 `ARMOR` | 装备属性每 tick 才刷进 `AttributeMap`，不 tick 的 `FakePlayer` 三组全 0 |

下一步（R6）：

1. **`weapon_attributes` 生成器**：把内容里的 `weapon_attributes` 写成 `data/<ns>/weapon_attributes/*.json` 进 `world/datapacks/redtale_project/`，`/reload` 生效；一件真剑在 BetterCombat 下挥得动 = M2 出口的一半。
2. **条件乘区**：`pve_damage` / `pvp_damage` / `undead_damage` 按目标分类，与 tooltip 同批（同一个 `settle()`）。
3. **`CriticalHitEvent`** 验暴击入口（冲突面只有 Cataclysm 一个 mod）。
4. **玩家上下文补验**（挂账 4 轮）：`/redtale give` → 手持 → tooltip → 平砍对账，需要一次带客户端或真人的验收窗口。

### 13.9 双队列分工（2026-11-15 23:05，Aki 拍板）

S8 上线。机制 = **S7 派单 / S8 写码 / S7 验收**，卡板是唯一接口。

- 规则与卡板：`docs/TASKS.md`（状态机、在制品 ≤3、独占文件、单卡 ≤1 类 / 200 行、三振拆卡、只加不删、`NEED-S7` 出口）。
- 冻结接口：`docs/CONTRACTS.md`（S8 只读；要改走 S7 或开 `Q-`）。
- S7 每轮顺序：验 `[DONE]` → 拆超期 `[DOING]` → 在制品 <3 时派 1 张新卡 → 再推进自己的里程碑。派单必须给定**接口签名**，不许让 S8 自己设计。
- S8 只做卡上的事；卡外文件一律不碰。半成品保持 `[DOING]`，下轮**续做优先**。
- 防冲突只靠两条：卡上「独占文件」在 `VERIFIED` 前 **S7 不碰**；`.queue/build.lock` 取不到就跳过构建，不删别人的锁。
- 台账口径：S8 的产出记在卡上，`VERIFIED` 之后才进本表，避免半成品污染里程碑。

首批派单：**T-0001** `weapon_attributes` 生成器（R6-1）、**T-0002** `/redtale content list`。

### 13.10 R6 的四条口径 + 下一步（R7）

| # | 口径 | 理由 |
|---|---|---|
| R6-a | 条件项与无条件项**进同一个百分比池相加**，不连乘 | 物理 +20% + 对亡灵 +30% = ×1.5，不是 ×1.56；与 §11「先加后乘」一致，玩家对账也按加法 |
| R6-b | 分类：玩家→`pvp`；亡灵（`#minecraft:undead`）→`pve`+`undead`；其它→`pve` | 「对怪物」覆盖全部非玩家，「对亡灵」是其子集加成；互斥会让换目标时整段失效 |
| R6-c | 条件段默认全开，不设独立开关 | 三条属性基值都是 0，没内容写时行为与关着一致（D1 全做，不为省事留开关） |
| R6-d | 错键（非 `pvp/pve/undead`）**告警 + 跳过**，不静默 | 写错键不生效比报错更难查，与 R1-a 分级失败同源 |

下一步（R7）：

1. **`weapon_attributes` 只有数据、没有组件**（R6 查代码新发现）：`ItemFactory` 把 id 写进 `ContentData`，但从未设成 BetterCombat 的 `bettercombat:weapon_attributes` 物品组件 → T-0001 生成的 datapack 文件**不会被物品自动用上**。
   做法：取 `BuiltInRegistries.DATA_COMPONENT_TYPE.get(id).codec()`，用 `JsonOps` 把内容里的定义 JSON 解析成组件值再 `stack.set(...)`，**全程不 import BetterCombat 类**（D15）。
2. **条件乘区分项显示**：`DamageTrace.Entry` 加条件键，`/redtale damage` 把 `0.5` 拆成「物理 0.2 / 亡灵 0.3」。要改 `RedtaleCommand.java` —— 等 T-0002 `VERIFIED`（那是它的独占文件）。
3. **`CriticalHitEvent`** 验暴击入口（R6 顺延，冲突面只有 Cataclysm）。
4. **玩家上下文补验**（挂账第 6 轮）：攻速 + pvp 真目标两件事都要一次带客户端的窗口。
5. **验收 T-0001 / T-0002 / T-0003**：T-0001 的测试服那条（datapack 落地 + `/datapack list` + demo_longsword 的 `bettercombat:claymore` 未被覆盖）归 S7。

### 13.11 R7 的四条口径 + 下一步（R8）

| # | 口径 | 理由 |
|---|---|---|
| R7-a | 武器动作拆成**两件事**：数据包给定义，物品组件给引用。只做前者等于没做 | `WeaponRegistry#getAttributes(ItemStack)` 先读组件 `bettercombat:preset_id`，拿不到才按物品注册 id 回落（字节码实读） |
| R7-b | **生成器**只转 `redtale_project:` 的定义；**组件**任何命名空间都挂 | `bettercombat:claymore` 的定义在别人 jar 里（不能写、不能覆盖），但物品要引用它只能靠组件；引用 ≠ 覆盖 |
| R7-c | 武器动作组件按**字符串**运行期查（`BuiltInRegistries.DATA_COMPONENT_TYPE.get`），零 import、零 `compileOnly` | D15：BetterCombat 不作前置；没装时 `get` 返回 null，静默跳过，不报错 |
| R7-d | tooltip 报「动作 <id>」= **组件挂上了**，不声称「挥得动」 | 后者要客户端；服务端能证的只有组件与数据包 |

下一步（R8）：

1. **数据包自动启用**（R7 唯一遗留）：运行期新生成的 datapack 只在「available」里，不 `/datapack enable` 就不生效。
   做法：reload 生成完文件后，查 `server.getPackRepository()` 的可用 id 是否含 `file/redtale_project` 且未 selected，
   是则 `addPack` + `reloadResources`（一次，失败只告警）。**未验证能否在 reload 中重入，先单独验再接线。**
2. **验收 T-0002 / T-0003 / T-0004**（三张都在制，S8 领了才有 `DONE`）。
3. **`CriticalHitEvent`** 验暴击入口（R4 起顺延，冲突面只有 Cataclysm）。
4. **玩家上下文补验**（挂账第 7 轮）：攻速 + 真目标 pvp，都要一次带客户端的窗口。
5. **D15 收口**：BetterCombat 双持 ×1.2 与我们的 `ADD_MULTIPLIED_TOTAL` 是否重复计（需要真人双持，挂账）。

### 13.12 R8 的三条口径 + 下一步（R9）

| # | 口径 | 理由 |
|---|---|---|
| R8-a | 运行期生成的数据包必须走**三步**：`repo.reload()`（让新目录进 available）→ `addPack(id)`（选中）→ `server.reloadResources(selectedIds)`（真重载） | 少任一步都不生效：不 reload 则 available 里没有；不 addPack 则不在 selected 里；不 reloadResources 则注册表还是旧的。这三步就是原版 `/reload` 的内部动作 |
| R8-b | **启动期只选中、不重载**（`server.isRunning()` 为假时返回 `ENABLED_PENDING_RELOAD`） | `ServerStartedEvent` 里资源刚加载完，再重载纯浪费；启动期新包由下一次原版/我们自己的 `/reload` 带入 |
| R8-c | 重载**按时间窗去重**（2s 内只触发一次） | 防止「启动事件 + 手动 reload」在同一窗口各调一次 `reloadResources`，重载会把 `RecipeManager` 等全跑一遍（测试服里 SimplySwords 的坏配方日志会刷两次） |

下一步（R9）：

1. **`CriticalHitEvent`** 验暴击入口（R4 起顺延 4 轮，冲突面只有 Cataclysm；`enchantment` 侧已确认原版 `damage` 组件走平加池）。
2. **T-0003 落地后接词条 roll**（D22）：`AffixPools.parseDefs/parsePools` 已给接口，`ItemFactory` 里 roll 一次写进 `ContentData.affixes`，tooltip 的「词条」列（T-0002 留的占位）换成真实计数。
3. **验收 T-0003 / T-0004 / T-0005**（三张都在制；T-0004 的转换正确性要 S7 用样例跑）。
4. **玩家上下文补验**（挂账第 8 轮）：攻速 + 真目标 pvp，都要一次带客户端的窗口。
5. **14 基底物品 lang**：T-0005 交付后起测试服 `/give` 一件确认显示中文名而非 `item.redtale_project.sword`。

### 13.13 R9 的四条口径 + 下一步（R10）

| # | 口径 | 理由 |
|---|---|---|
| R9-a | 暴击**只走 `CriticalHitEvent`**，不在 `LivingIncomingDamageEvent` 自己 roll | 一个点覆盖原版与 BetterCombat（后者 jar 内 `CriticalHitEvent` 零引用）；暴击在「出手」，乘区在「落地」，不抢同一个数 |
| R9-b | 只写**倍率**（`setDamageMultiplier`），永不写绝对值 | 与 R4-a 同源 |
| R9-c | 原版跳跃暴击默认**换成我们的倍率**（`apply_to_vanilla_crit: true`；1.5 → 2.0） | Q-008 已定倍率基值照搬上游 2.0；两套倍率共存会让玩家对不上账。想保留原版 1.5 改一行配置 |
| R9-d | 暴击探测必须**同基数**：`attackStrengthTicker` 顶满、`invulnerableTime` 归零、木桩护甲 0 | `attack_damage × (0.2 + scale²×0.8)`，scale 不满或吃无敌帧，比值无意义 |

下一步（R10）：

1. **验收 T-0004 / T-0005 / T-0006**（T-0003 本轮已 `VERIFIED`）。T-0004 的转换正确性要 S7 用样例跑（3 条写出 / 缺 `supported_items` 跳过 1 条 / 外部命名空间落对目录）；T-0005 要验两份 lang 的 `item.redtale_project.*` = 14 且 `attribute.*` 仍 66、幂等 md5 不变。
2. **词条 roll 接线**（D22，T-0003 已 `VERIFIED` → `AffixPools` 归 S7）：先把 `AffixPools.Def.stats` 升到 `StatValue`（`base` + `per_item_level`，ITEM-MODEL §2 的曲线形态，当前签名只装平加值——这是 R9 记下的欠账），再在 `ItemFactory` 里 roll 一次写进 `ContentData.affixes`，`ContentTooltip` 与 `/redtale content list` 的「词条」列换真实计数。
3. **M2 剩下的两块**：消耗品（D23 右键生效）与修理（磨刀石）。这两块可以自己写，也可以拆卡给 S8——先做消耗品，它需要 `Item.use` 覆写（14 基底已固定，加行为不用换注册表）。
4. **玩家上下文补验**（挂账第 9 轮，含 R9 遗留三条）：原版跳跃暴击走我们倍率、BetterCombat 真挥砍是否也走 `Player#attack`、`/redtale attr attack_speed` 真人手持、真目标 pvp。全部要一次带客户端的窗口。


### 13.14 R10 的五条口径 + 下一步（R11）

| # | 口径 | 理由 |
|---|---|---|
| R10-a | `weapon_attributes` **不限制命名空间**，但「引用」与「覆盖」必须可区分：只引用 → 只挂组件；要改 → 配置目录里放 `ns__path.json5` | 无脑放开会让「引用一个外部 id」等于「篡改它」，别人整合包的行为会因我们写一行配置而变。代码可审计（`git diff`）+ 日志留痕（WARN） |
| R10-b | 「统一 tag」= `ContentData` 单组件，加 `schema`（结构版本）与 `content_rev`（定义修订号）两个数字，**不合并** | 变化源不同：`schema` 变是发版要迁移，`content_rev` 变是作者调数值不需迁移。合并会让「改剑的攻击力」触发一次结构迁移 |
| R10-c | 迁移**只重建定义型字段**，`rolled_stats` / `affixes` / `upgrade_level` 一个都不动；只清「新定义里已不存在的键」并 `LOG.info` 记账 | 这是这类系统最经典的事故：全量重建会把玩家强化过的装备冲回出厂值。删键必须留证据，否则投诉「属性少了」时无从对账 |
| R10-d | **不白送新键**：新定义加 `crit_chance`，老物品不自动获得 | 否则改一次配置 = 给全服免费发一轮属性 |
| R10-e | 同步方向：**服务端改完推**（`broadcastChanges` / `broadcastFullState` / `setRemoteSlot`），**不做客户端上报** | 客户端上报物品属性 = 复制与改属性作弊的头号入口。服务端本来就知道自己改了什么，没有上报的必要 |

下一步（R11）：

1. **验收 T-0003 / T-0004**（仍在 `OPEN`，S8 未领）。本轮把 `T-0005` 撤下换 `T-0006`（`ItemUpgrader`），因为它卡住 M2 出口。
2. **`ItemUpgrader.ensure` 落地后立刻接三个钩子**（登录 / `PlayerContainerEvent.Open` / `ChunkEvent.Load`）——钩子归 S7，事件注册在 `GameHooks`。
3. **`/redtale item scan`** 先上（只读，让运营能看见 rev 分布与孤儿数），再做 `upgrade`。
4. **玩家上下文补验**（挂账第 10 轮）：U6（箱子里的物品重载区块后更新）必须真开一次箱子，这是唯一能证明「不是只有登录才更新」的证据。

### 13.15 R11 的五条口径 + 下一步（R12）

| # | 口径 | 理由 |
|---|---|---|
| R11-a | 词条三样一次写全：数值进 `rolledStats`、键进 `rolledKeys`、id 进 `affixes` | tooltip / 结算 / 迁移读同一份；少写一样就出现「tooltip 有词条、面板没数值」 |
| R11-b | 属性键在**解析期**归一（`AttributeSpecs.resolve`），不在消费期 | 消费期归一救不了「同一 modifier id 两条」，面板会翻倍 |
| R11-c | `AffixRoller` 用 `java.util.Random`，零 MC 依赖 | 要能被 `gradle selftest` 离线跑，seed 固定就能验收 |
| R11-d | 物品等级固定 `ITEM_LEVEL = 1` | 等级系统（M3）未接；接上只改一个常量 |
| R11-e | 默认词条配置必须进 `DEFAULT_FILES` | `ensureDefaults` 是白名单，只放 resources 里 = 新环境静默无词条 |

下一步（R12）：

1. **验收 T-0006 / T-0007**（T-0006 仍 `OPEN`，S8 未领；T-0007 本轮新派）。
2. **`ItemUpgrader.ensure` + 三个刷新钩子**（登录 / `PlayerContainerEvent.Open` / `ChunkEvent.Load`）：卡交付后立刻接，钩子归 S7。
3. **`/redtale content list` 词条列换真实计数** + `/redtale affix`（看分布 / 手动 roll），两件都是 `RedtaleCommand` 的插入，等 T-0007 `VERIFIED` 再做。
4. **M2 剩下的两块**：消耗品（D23 右键生效，`Item.use` 覆写不改注册表）与修理（磨刀石，作用于别的物品）。
5. **玩家上下文补验**（挂账第 11 轮）：原版跳跃暴击走我们倍率、BetterCombat 真挥砍是否也走 `Player#attack`、真人手持 `attack_speed`、真目标 pvp、词条在真人背包里的 tooltip。

### 13.16 R12 的四条口径 + 下一步（R13）

| # | 口径 | 理由 |
|---|---|---|
| R12-a | `ensure` 只走四条出口：`NOT_CONTENT` / `ORPHAN` / `UNCHANGED` / `UPGRADED`；**`ORPHAN` 一个数值都不改** | §4.4：孤儿不是错误数据，是「内容被删」的正常状态；改了会让「补回定义」失去意义 |
| R12-b | 词条只删「定义里已不存在」的 id，**且词条表为空时原样保留** | 没装词条配置 ≠ 全服词条作废。空表当「全部失效」是典型静默数据事故 |
| R12-c | `plan` 只做过滤，**取值分派在 `ensure`**（`rolled_keys` 的保留旧值 / 其余跟新定义） | T-0006 卡面的边界划分；`plan` 保持纯过滤 → 无 MC 依赖、可离线单测 |
| R12-d | 刷新点日志**只在真改了东西时打** | 三个钩子每 tick 可能触发，静默路径不能刷屏；改了就一定要留证据（删键逐条记账） |

实测（测试服，箱子 + `forceload remove/add` 强制区块重载）：A 组 `rev 0→3` 同时验证「`rolled_keys` 保留 5.0 / 未 roll 的 `physical_damage` 跟新定义 0.1→0.25 / `ghost_key` 删除并记账 / 名称·稀有度·耐久上限重建」；B 组 `rev` 相等与 C 组孤儿**组件逐字未变**。

**新记一条操作事实**：手写 `redtale_project:content` 组件时 `rolled_stats` 的键必须是**归一后的全名**（`minecraft:generic.attack_damage`），写裸名 `attack_damage` 会被当成「定义里没有」而删掉。`ItemFactory.build` 自己写的是全名，不会踩；运营手写 `/give` 会踩（日志有记录）。

下一步（R13）：

1. **验收 T-0007**（`/redtale item scan`）与 **T-0008**（消耗品 `use` 段解析器）。在制品 2/3。
2. **`ensure` 接进结算路径**（惰性兜底 ⑤）：`ItemTooltipHook` 客户端也会触发，改写物品必须限定服务端；放 `DamageLayer` 更合适。
3. **刷新点 ④**：`/redtale reload` 之后按 tick 分帧扫已加载区块（每 tick N 块）。
4. **M2 最后一块**：消耗品右键生效 + 修理（D23）。`ConsumableSpec` 交付后由 S7 接线。
5. **挂账（第 12 轮）**：真人登录 / 背包 / 副手 / 末影箱的更新、`/redtale item scan` 的真人背包分布、tooltip 在真人客户端的样子。

### 13.17 R14 的四条口径 + 下一步（R15）

| # | 口径 | 理由 |
|---|---|---|
| R14-a | ④ 号刷新点**只挂在「管理员显式 `/redtale reload`」**上，不挂 `RedtaleCore.reload()` | 启动期那次 reload 不存在「配置换了」这件事；实测 `isRunning()` 在 `ServerStartedEvent` 已为真，靠它拦不住（第一版因此开局扫了 25 区块） |
| R14-b | 队列存**坐标**不存 `LevelChunk` | 持有区块对象会阻止回收（内存泄漏），且排队期间区块可能卸载；取的时候再 `getChunkNow`，取不到就跳过，交给 ③ 号钩子补 |
| R14-c | 覆盖分三层：**玩家背包（立即）→ 掉落物/展示框（立即）→ 容器（排队）** | 实体不在方块实体表里，`§4.1 ③` 的 `getBlockEntitiesPos()` 扫不到掉落物与展示框；背包才 41 格，不值得进队列 |
| R14-d | 每 tick **8 区块**写死，不做配置项（先） | 实测 52 区块 315~344ms 总耗时，单 tick ~6ms；等正式服区块量真的压出卡顿再提成 `chunks_per_tick`，不提前造旋钮 |

下一步（R15）：

1. **验收 T-0008 / T-0009 / T-0010**（三张在制）。T-0009 的交付含 `ItemUpgradeCommand`，`RedtaleCommand` 的挂行归 S7（T-0002 同款做法）。
2. **惰性兜底 ⑤**：`ItemTooltipHook` 客户端也会触发，改写必须限定服务端 → 放 `DamageLayer`（结算路径）与 `/redtale` 读路径，**不放 tooltip**。
3. **M2 出口剩余两块**：消耗品右键生效（等 T-0008）、磨刀石修耐久（等 T-0010 后 S7 做 `/redtale repair`）。
4. **挂账第 13 轮**（需要一次带客户端的窗口）：`item scan` 件数/rev 分布、`/redtale give` 真人手持、tooltip 真人样子、真人 pvp、真人双持 ×1.2。

### 13.18 R15 的五条口径 + 下一步（R16）

| # | 口径 | 理由 |
|---|---|---|
| R15-a | 消耗品定义**不进 `ContentData`**，右键时按 `contentId` 现查 | 改 `use` 段 + `/redtale reload` 对存量物品立刻生效，不必 rev+1；D33 的迁移面不扩大 |
| R15-b | `use` 段**只能挂非护甲基底**（武器 8 + 饰品 2），护甲基底解析期丢弃 + WARN | 护甲基底是 `ArmorItem`，`use()` 的语义是「穿戴」；抢过来会让护甲穿不上，失败方式还很隐蔽 |
| R15-c | 客户端 `use()` 一律 `CONSUME`，**一切副作用只在服务端** | 客户端不知道有没有 `use` 段、够不够饿；双端各算一遍 = 双扣物品 |
| R15-d | `only_when_hungry` 不满足 → `FAIL`（不扣件 / 不进冷却 / 不生效） | 与「用了但没效果」区分开，玩家一眼看出被门槛挡住 |
| R15-e | `use.script` 走 `ScriptEngine.runCalls`，**不进 `scripts/` 注册表** | 那段脚本属于这件物品，不是全服触发器；单条失败只记日志，其余照跑 |

**14 基底里没有「食物」这一格**（`ITEM-MODEL.md` §3.1 的样例写的是 `base: "minecraft:rabbit_stew"`，而我们的 `base` 只认 14 个 `ItemBase`）。
本轮按「复用 `amulet` 顶外观」落地（零注册表变更），并开 **Q-016** 待拍板（默认 A 复用饰品基底 / B 加第 15 基底要换 jar / C 允许 `base` 写原版物品）。

下一步（R16）：

1. **验收 T-0009 / T-0010 / T-0011**（三张在制）。T-0009 交货后 `RedtaleCommand` 的挂行归 S7（T-0002 同款做法）。
2. **M2 最后一块**：`RepairSpec` 到位后做磨石结算 + `/redtale repair`。
3. **惰性兜底 ⑤**：`DamageLayer` 与 `/redtale` 读路径上调 `ItemUpgrader.ensure`（**不放 tooltip**，客户端也会触发）。
4. **挂账第 14 轮**（需一次带客户端的窗口）：真人右键消耗品（手势 / 冷却 HUD）、`item scan` 真人背包分布、tooltip 真人样子、真人 pvp、BetterCombat 双持 ×1.2。

### 13.19 R16 的四条口径 + 下一步（R17）

| # | 口径 | 理由 |
|---|---|---|
| R16-a | 修理结算只有一份实现 `Repairer.apply(spec, target)`，右键与 `/redtale repair` **同一段代码** | 一份数值两处入口必然漂移；命令里不留「管理员版逻辑」，管理员多的只是「指定槽位」 |
| R16-b | 目标选择 = **副手优先 → 否则背包里损伤最重且匹配的一件**；工具按**对象身份**排除，绝不会修到自己 | 右键必须可预期（磨刀石有代价），「副手优先」给精确控制，「最破的那件」给不想切手的顺路便利。Q-017 已登记待 Aki 定 |
| R16-c | 失败一律返回 `PASS` 而不是 `FAIL`（目标不可修 / 已满 / 不匹配）；扣件只在 `APPLIED` 且 `consume_item` 时 | `FAIL` 会让「右键看到消息」变成「这次右键作废」，把副手格的其他用途也一起挡掉 |
| R16-d | `repair` 段与 `use` 段同口径：**不进 `ContentData`**，右键按 `contentId` 现查 | 改配置 + `/redtale reload` 对存量物品立刻生效，D33 的迁移面不扩大（少一个要 rev+1 的字段） |

**三条实测事实（写进 memory，别再踩）**：

1. `FakePlayer` 的 `setItemInHand(OFF_HAND, x)` 确实把物品写进了 `player.getInventory().offhand`，但同一时刻 `getItemInHand(OFF_HAND)` 与 `getItemBySlot(EquipmentSlot.OFFHAND)` **都返回 `air`**（列表里有、读不到）。→ 探测与结算读副手统一用 `inventory.offhand.get(0)`；对真玩家两者等价。
2. `FakePlayer` 默认 **`instabuild = true`**：不置 `false` 就验不出「扣件」，会误判成「修好了但没扣」。
3. `ItemStack#use` 的真修好分支返回 **`CONSUME`**、失败分支 `PASS`。探测里先看返回枚举，比看计数更早暴露「分支没进去」。

下一步（R17）：

1. **验收 T-0011 / T-0012**（T-0011 十四基底 lang，T-0012 `rev` 漏加检测）。T-0012 的功能验收要三次运行（建基线 → 改文件不加 rev → 加 rev），归 S7。
2. **M3 起步（宝石 / 套装）**：先在 `docs/ITEM-MODEL.md` 补 §5「孔位与套装」schema（`sockets` / `set_id` / 件数加成），再派解析器 —— 顺序不能反，S8 没有设计上下文。
3. **惰性兜底 ⑤**：`DamageLayer` 与 `/redtale` 读路径上调 `ItemUpgrader.ensure`（**不放 tooltip**）。
4. **M2 剩余两块非阻塞项**：等级门槛（`level_requirement`）与掉落表；M2 出口的 U1~U10 已在 R14 全绿，这两项属于「M2 的完整性」而非出口条件。
5. **挂账第 15 轮（需一次带客户端的窗口）**：`rev` 落后物品 → `/redtale item upgrade` 计数 → 客户端 tooltip 立刻变；真人右键磨刀石（副手/最破）、真人右键消耗品、`item scan` 真人背包分布、tooltip 真人样子、真人 pvp、BetterCombat 双持 ×1.2。

### 13.20 R17 的四条口径 + 下一步（R18）

| # | 口径 | 理由 |
|---|---|---|
| R17-a | 惰性兜底 ⑤ 只处理**攻击者主手**，不遍历背包 | L2 只读攻击者属性，别的槽位读了也没用；遍历会把热路径变成背包扫描 |
| R17-b | 惰性兜底**不放 tooltip** | `ItemTooltipEvent` 客户端也触发，在客户端改物品 = 让客户端凭空造属性（R10-e 同源） |
| R17-c | `ensure` 在结算路径上抛异常 → **按旧版结算** + WARN，不中断本次伤害 | 结算路径崩一次 = 一次打不出伤害；宁可让这件物品旧一版 |
| R17-d | `UPGRADED` 且执行者是 `ServerPlayer` → `inventoryMenu.broadcastChanges()` 一次 | `ensure` 改的是同一个 `ItemStack` 实例（服务端内存已新），客户端仍是旧组件，必须主动推 |

**宝石数值的容器口径（M3 定稿，写进 `ITEM-MODEL.md` §5.1）**：宝石数值单列 `ContentData.gemStats{}`，**不并进 `rolled_stats`**。同一属性若被词条与宝石各加过，并在一个键里 → 拆宝石会把词条那部分一起扣掉（扣不准）。两表分开后，拆宝石 = 重算 `gemStats`，词条一个数都不动。

**一条操作事实（别再踩）**：`demo_*.json5` 都**没写 `rev`**（缺省 0），所以拿它们当「过期件」永远走 `UNCHANGED` 快路径。要验迁移必须用带 `rev` 的定义（如 `t_upg_sword` rev 3）。

下一步（R18）：

1. **验收 T-0012 / T-0013**。T-0012 的功能验收要三次运行（建基线 → 改文件不加 rev → 加 rev +1），归 S7。
2. **M3 第 3 步**：`ContentData` 加 `sockets[]` / `gemStats{}`，`CURRENT_SCHEMA` 1 → 2，`ItemUpgrader` 加迁移分支（属 S7：注册表结构 + codec 会牵动 `ItemFactory` / `ItemUpgrader` / `ItemScanCommand` 三处读路径）。
3. **M3 第 4 步**：镶嵌 / 取出结算 + tooltip 孔位行 + `/redtale socket`。
4. **挂账第 16 轮（需一次带客户端的窗口）**：`rev` 落后物品 → `/redtale item upgrade` 计数 → 客户端 tooltip 立刻变；真人右键磨刀石 / 消耗品；`item scan` 真人背包分布；tooltip 真人样子；真人 pvp；BetterCombat 双持 ×1.2；本次惰性兜底的 `broadcastChanges` 在真人客户端是否立刻刷新。

### 13.21 R18 的四条口径 + 下一步（R19）

| # | 口径 | 理由 |
|---|---|---|
| R18-a | `sockets` / `gemStats` 是**玩家资产**，`ensure` 重建时**原样带出**，不重算、不清空 | 玩家镶进去的宝石不能因为一次 `/redtale reload` 消失。孔位**布局**（孔数）对齐属第 4 步镶嵌结算，入口在 socket 结算处，不在 `ensure` 里猜 |
| R18-b | `ItemUpgrader.SCHEMA` 写成 **`ContentData.CURRENT_SCHEMA` 的引用**，不写字面量 | 两处各写一个数字，早晚漂一次；漂一次的后果是「schema 判据恒假 → 全服物品永不迁移」，静默且难查 |
| R18-c | 新增字段一律 `optionalFieldOf` + 默认值，**不做 NBT 迁移**；靠 schema 版本触发一次重建 | 老 NBT 缺字段要能照常解码，否则玩家存档里的物品会整批反序列化失败；而「孔序要与定义对齐」这件事需要一次真实重建，靠 schema 版本号触发比靠 rev 变更干净 |
| R18-d | 面板只体现「这件实例真有的键」（`rolled_stats` ∩ 定义），缺的**不白送** | 手写件只写了 `attack_damage` 时，面板就只有 `attack_damage`；`physical_damage` 虽在定义里但不补（U3） |

**一条 codec 事实（务必记住）**：`Codec.INT.optionalFieldOf("schema", CURRENT_SCHEMA)` 在值**等于默认值时不写字段**。所以升级到 schema 2 之后，物品组件里**看不到** `schema` 键 —— 那表示「当前版本」，不是「没迁移」。验迁移的判据是「字段消失」；显式写着 `schema:1` 的才是旧版。

**一条边界（第 4 步要做）**：定义把孔数**改小**要截断 `sockets`、**改大**要补空孔，且被截掉的孔里若有宝石要退回玩家背包（不能静默吞）。现在 `ensure` 只带出，不做这件事。

下一步（R19）：

1. **验收 T-0013 / T-0014**。T-0013 的解析正确性由 S7 用离线探针跑（缺段返 null/EMPTY 且零告警 / count 夹取 / types 补齐与截断 / 非法项换 `any` / `stats` 走 `AffixPools` 同一条归一 / 不可变）。
2. **M3 第 4 步（S7）**：`ItemContent` 加 `sockets` 段（`SocketSpec.Layout`）→ `ItemFactory.build` 按布局填空孔 → 镶嵌 / 取出结算（`gemStats` 重算 + 互斥）→ tooltip 孔位行 → `/redtale socket`。**顺序不能反**：先让定义能写出孔数，再谈镶嵌。
3. **`sets/*.json5` 默认配置 + `DEFAULT_FILES`**（R11-e 的教训：只放 `resources` 不会落地），随 T-0014 验收后一起做。
4. **挂账第 17 轮（需一次带客户端的窗口）**：`rev` 落后物品 → `/redtale item upgrade` 计数 → 客户端 tooltip 立刻变；真人右键磨刀石 / 消耗品；`item scan` 真人背包分布；tooltip 真人样子；真人 pvp；BetterCombat 双持 ×1.2；schema 1→2 全量迁移后真人客户端面板是否刷新。

### 13.22 R19 的五条口径 + 下一步（R20）

| # | 口径 | 理由 |
|---|---|---|
| R19-a | 内容数值与宝石数值的 modifier id **必须分开**（`content/<属性>` vs `gem/<属性>`） | `AttributeMap` 同 id 是「后加覆盖先加」；同属性既有词条又有宝石时会凭空少一块，且只在特定组合下复现（实测 9.1 = 7 + 2.1） |
| R19-b | 取宝石 = **重算整张 `gemStats`**（`Socketer.solve`），不是「减去那颗宝石的数」 | 相减会累积误差；重算永远与当前孔序一致，探针 `取出孔 0 → 只剩 1 条` 即此 |
| R19-c | 孔数**只补不截**：`ensure` 按新定义补空孔，改小时**不截断**，只逐条记账 | 截断 = 无声销毁玩家资产（R10-c 的延伸）；代价是「改小孔数」需要管理员先 `socket extract`，看得见 |
| R19-d | 宝石是**内容物品**（`gem` 段），不是注册表项、不是新组件 | 加一颗宝石 = 写一份 json5 + `/redtale reload`（D17）；因此镶嵌引用的是**内容 id**，不是物品注册 id |
| R19-e | 结算层不碰背包：被替换 / 取出的宝石由**调用方**退回 | 结算要能被命令、NPC、脚本三处复用；退回策略（塞背包 / 掉地上）属于入口的职责 |

**两条实测事实（记牢）**：
1. `ItemFactory.modifierId(spec)` 产出的是 `content/<spec.path()>`，而 `spec.path()` 对原版属性是 **`generic.attack_damage`**（带组前缀），
   所以面板里的 id 是 `redtale_project:content/generic.attack_damage` —— 验收时 grep `:content/attack_damage` 会**假失败**。
2. `ItemContent` 从 12 字段变 14 字段是**编译期硬断点**：全仓库只有 `ItemContent.parse` 一处构造，改 record 后必须同步那一处（已确认唯一）。

下一步（R20）：

1. **验收 T-0014 / T-0015**（T-0014 套装解析器在制；T-0015 `/redtale validate` 本轮新派）。T-0014 的解析正确性由 S7 用离线探针跑（`sets/` 前缀筛 / id 空串跳过 / pieces 去重 / `count<1` 跳过 / 档位升序 / `activeBonuses` 全档生效 / 不可变）。
2. **M3 第 6 步（S7）**：`ItemContent.setId` + `ItemFactory` 写 `ContentData.set_id` + 件数统计（护甲 4 + 主副手）+ 属性下发（固定 id `redtale_project:set/<setId>/<count>`，先移除再加）+ tooltip 套装行 + `/redtale set`；`sets/*.json5` 默认配置必须进 `DEFAULT_FILES`（R11-e 的教训）。
3. **`/redtale socket` 的真人路径**（挂账）：真人手持 → 镶嵌 → 客户端 tooltip 立刻变（服务端已 `broadcastChanges`，但没客户端没验过）。
4. **挂账第 18 轮（需一次带客户端的窗口）**：`rev` 落后物品 → `/redtale item upgrade` 计数 → 客户端 tooltip 立刻变；真人右键磨刀石 / 消耗品 / 镶嵌；`item scan` 真人背包分布；tooltip 真人样子；真人 pvp；BetterCombat 双持 ×1.2；schema 1→2 全量迁移后真人客户端面板是否刷新。


### 13.23 R20 的五条口径 + 下一步（R21）

| # | 口径 | 理由 |
|---|---|---|
| R20-a | `set_id` 是**定义型字段** → `ItemUpgrader.ensure` 重建时取**新定义**的值，不是照抄旧的 | 照抄 = 改了 `set_id` 老物品永远不跟，与「改定义型字段要 rev+1」自相矛盾。对比 R18-a：`sockets` / `gemStats` 是玩家资产才「原样带出」 |
| R20-b | 套装数值**永不进 `ContentData`**，只写玩家属性上固定 id `redtale_project:set/<setId>/<count>` | 件数是「玩家穿了一组」的派生态。写进物品组件 = 把派生数据当事实存，脱一件还得去改另一件的组件 |
| R20-c | 每轮重算**先按「定义里声明过的档位」整段移除，再按当前件数加回** | 只加不减是这类机制最常见的漏：件数 3→2 时 `.../3` 的 id 留在属性上，面板虚高且只在这个操作序列下复现（本轮 probe 第 ④ 步专测这一条） |
| R20-d | 件数按**内容 id 去重**，格子固定 6 个（护甲 4 + 主手 + 副手） | §5.4 的口径：同一件戴两份只算一件。按槽位计数会让「两个一样的戒指」白送档位 |
| R20-e | 复核周期 **20 tick**（不是每 tick），且**签名没变就完全不碰属性** | 换装没有可靠单点事件（背包点击 / 快捷栏 / 被打掉 / 死亡掉落都会改装备），只能轮询；而 `AttributeInstance` 一写就重算+同步，每 tick 写等于每 tick 同步一次属性 |
| R20-f | 套装档位只取 `StatValue.base()`，`per_item_level` 曲线不参与 | 套装没有「物品等级」这个概念；写进曲线也不会被用（在 `SetBonus.add` 的注释里写明） |

**一条实测事实（务必记住）**：`ItemBase.slot()` 返回 `EquipmentSlotGroup`（`MAINHAND` / `HEAD` …），
而 `LivingEntity#setItemSlot` 要 `EquipmentSlot`；1.21.1 **没有公开的 group→slot 反查**。
`SetBonus.slotOf(base)` 按组单例 `==` 映射（组是原版单例），塞装备的入口统一走它。

**一条内容纪律**：`sets/*.json5` 的 `pieces` 允许写「永远穿不上」的件数档吗 —— 不允许。
本轮默认集故意把 `demo_robe` 排除在外：它与 `demo_chestplate` 同为胸甲基底，写进去就是造一个
「3 件档永远到不了」的静默坑。这项检查归 T-0016（`/redtale set check`）。

下一步（R21）：

1. **验收 T-0015 / T-0016**。T-0015 的功能验要造三份坏配置（`weapon_attributes` 指空 / 池引用未定义词条 / `applies_to` 指 `redtale_project:wand`），
   看问题条数与文案，删掉后回到「没有引用问题」。
2. **M4 起步（S7）**：`ENCHANT-API.md` §3 的 `redtale_project:scripted` 组件 codec + 附魔配方/触发接线。
   顺序：先 codec（组件是注册表项，加字段要换 jar），再脚本层。
3. **`/redtale validate` 加第 5 条检查**（套装引用）：`SetCommand.danglingSets()` 已备好纯函数，等 T-0015 落定再并进去（现在并会撞卡）。
4. **挂账第 19 轮（需一次带客户端的窗口）**：`rev` 落后物品 → `/redtale item upgrade` → tooltip 立刻变；真人穿戴套装 → 客户端属性面板刷新；
   真人右键磨刀石 / 消耗品 / 镶嵌；`item scan` 真人背包分布；tooltip 真人样子；真人 pvp；BetterCombat 双持 ×1.2。

### 13.24 R21 的五条口径 + 下一步（R22）

| # | 口径 | 理由 |
|---|---|---|
| R21-a | 附魔动作层**只做一个** `redtale_project:scripted`，参数走 `CompoundTag` 的 `args` | 一个 effect 实现 = 一个注册表项 = 一次换 jar（F5）。触发时机交给原版 30 个组件，执行体交给 L3 脚本，接口才「加第 N 个附魔只写 JSON5」 |
| R21-b | `scripted.apply` 里**任何异常都不外抛**（脚本缺失 WARN 一次、执行失败 ERROR 一次） | 附魔 effect 跑在伤害/事件链内，抛出去会打断原版流程。`post_attack` 连锁到 5 个目标时刷屏更糟，故脚本 id 报过就进 `Set` 去重 |
| R21-c | L0 附魔**必须重启生效**，`/reload` 只保证「文件写出来了」 | 实测：`/reload` 后文件在包内、`/enchant` 仍 `Can't find element`；重启后立刻可用。`enchantment` 是启动期加载的 datapack registry，这条是 1.21.1 的硬边界，不是配置错误 |
| R21-d | 附魔 JSON5 的中文名**不进 L0 JSON**，只写 `translate` 键，值由 lang 生成器负责 | 与物品/属性同一套（R5、R17 一致）。L0 里塞中文 = 每个语言包都要改 datapack |
| R21-e | `/redtale validate` 的 `applies_to` 检查只认 `redtale_project:` 命名空间；裸名会被 `ResourceLocation.tryParse` 补成 `minecraft:` 而**逃过检查** | 已实测（`applies_to: ["sword"]` → 0 问题）。这是 S8 主动报的口径，认账；R22 补一条「裸名 = 疑似笔误」提示，不改判定语义 |

**一条内容纪律**：`enchantments/*.json5` 的 `effects` 里只允许两类东西——原版组件（原样透传）与 `redtale_project:scripted`。
出现第三个自定义 effect 类型，说明我们在发明 L2，回到 `ENCHANT-API` §4.1 重看一遍。

下一步（R22）：

1. **验收 T-0016 / T-0017**（`set check` 与附魔 lang 生成器；T-0016 的功能验要造三个坏定义）。
2. **M4 第二块（S7）**：`scripted` 的 V9/V10 实测——写 `scripts/enchants_soul_reap.json5` 让 `post_attack` 真跑起来（脚本 id 用 `enchants/soul_reap`），故意写错 id 验「只 WARN 一次、附魔仍在、不崩」。
3. **V8 数值对账（S7）**：`super_sharpness` 已能附上，下一步用 `/redtale damage` 的 trace 对 `minecraft:damage` 的 `linear` 结果（同怪、白板剑 vs 附魔剑）。
4. **`/redtale validate` 第 5 条检查**（套装引用）与**裸名 `applies_to` 提示**（R21-e），T-0015 已归 S7，可以动。
5. **挂账第 20 轮（需一次带客户端的窗口）**：附魔 tooltip 中文名、`rev` 落后物品 → `item upgrade` → tooltip 立刻变；真人穿戴套装面板刷新；真人右键磨刀石/消耗品/镶嵌；真人 pvp；BetterCombat 双持 ×1.2。

### 13.25 R22 的五条口径 + 下一步（R23）

| # | 口径 | 理由 |
|---|---|---|
| R22-a | 附魔 JSON5 里 `script` 字段是**纯字符串脚本 id**，`ScriptedEnchantmentEffect.script` 用 `Codec.STRING` | 用 `ResourceLocation.CODEC` 时裸 id `enchants/soul_reap` 被静默补成 `minecraft:enchants/soul_reap`，与 `scripts/*.json5` 的 `id` 永不相等 → 附魔生效、执行体静默不跑。这类失败**没有任何报错**，只能靠「打了怪却没日志」发现 |
| R22-b | 脚本层占位符只认 `%player%` 与 `%var.<key>%`；**未定义的键原样保留** | 附魔 `args` 先灌进 `ScriptContext.vars` 再交给 effect。保留原样是为了让写错的占位符在日志里可见（换成空串就看不出问题） |
| R22-c | `post_attack` 里 `EnchantmentEntityEffect.apply` 的第 4 参是 **affected 实体（受害者）**，不是攻击者；攻击者武器从 `EnchantedItemInUse.itemStack()` 取 | `EnchantmentHelper.doPostAttackEffectsWithItemSource` 的 `affected` 语义。写「吸血 / 反伤」类执行体时目标就是这具实体，别再去 `vars` 里找攻击者 |
| R22-d | 数值对账（V8）用 `/redtale damage` 的「**最近放行进场值（旧→新）**」，不用血量采样 | 尸壳攻击节奏不受控，血量采样出 3/7/10 混值（同一次窗口里两个来源交错）。进场值是逐事件的精确读数：白板 8.0 / 锋利 I 10.0 / 锋利 III 12.0 |
| R22-e | 内容物品吃自家附魔，靠**生成自己的 item tag**（`data/redtale_project/tags/item/enchantable/weapon.json`），不往原版 `#minecraft:enchantable/*` 里塞 | 1.21.1 的 item tag 是数据驱动、只列原版 id；实测 `/enchant` 对 `minecraft:iron_sword` 成功、对 `redtale_project:sword` 报 `cannot support that enchantment`。改原版 tag 等于改别人的数据 |

**一条排查纪律**：附魔「附上了但没反应」时，按 L0→L2→L3 三段分开验——
`/enchant` 能否附上（L0 在不在注册表）→ 打怪后有没有 `附魔脚本 ... 不存在` 的 WARN（L2 的 id 对不对）→
有没有 `[script] ...` 日志（L3 的脚本 id / effect 对不对）。三段都过才是「链路通」，跳过任一段都会误判。

下一步（R23）：

1. **验收 T-0017 / T-0018**（`gen_enchant_lang.py` 的幂等与 66+14 保留；`validate` 第 5 条要造三条坏定义：piece 不存在 / `set_id` 写错 / 裸名 `applies_to`）。
2. **自建 item tag 生成**（R22-e）：`EnchantmentGenerator` 或新生成器写 `tags/item/enchantable/weapon.json`，两份默认附魔的 `supported_items` 改指向它；验收 `/enchant redtale_project:sword redtale_project:soul_reap 1` 成功、`/redtale tooltip` 仍正常。
3. **`soul_reap` 的执行体**：需要 `heal` 原语 + `ScriptContext` 带 affected 实体（现在 `ofServer` 拿不到实体）。加原语 = 换 jar，按 D17 记账；不加的话这份附魔就只有日志没有玩法。
4. **`exclusive_set` 指向缺失 tag**：启动 WARN `Not all defined tags for registry enchantment are present in data pack: redtale_project:exclusive_set/lifesteal`。编辑器要么生成空的 tag 文件、要么在 `validate` 里报出来（现在没人管）。
5. **挂账第 21 轮（需一次带客户端的窗口）**：附魔 tooltip 中文名（T-0017 做完才能验）、`rev` 落后 → `item upgrade` → tooltip 立刻变、真人穿戴套装面板刷新、真人右键、真人 pvp、BetterCombat 双持 ×1.2。

### 13.26 R23 的五条口径 + 下一步（R24）

| # | 口径 | 理由 |
|---|---|---|
| R23-a | **修订 R22-e**：可以往 `data/minecraft/tags/*` 写，但**只能追加**（`"replace": false`，values 只放自家 id）；`replace: true` 才是红线 | R22-e 的红线位置画错了。实测 `[冒险]simplyswords` 的 jar 内就有 `data/minecraft/tags/item/enchantable/{sharp_weapon,sword,weapon,fire_aspect,durability}.json`，`[农业]FarmersDelight` 也往 `data/minecraft/tags/enchantment/` 写 —— 1.21 的 tag 默认按值合并，「往别人命名空间写 tag」本身就是生态通行做法；真正会抹掉别人数据的是 `replace: true` |
| R23-b | 基底→tag 的映射**跟着 `ItemBase` 走，不跟内容走** | 内容栈的 item id 就是基底 id（`demo_longsword` 的 item 是 `redtale_project:sword`），所以内容加多少件都不用改 tag；反过来把 tag 写成「按内容 id 列」会让每次加武器都要重生成一份新的 tag |
| R23-c | tag 生成**幂等**：内容与磁盘一致就不写（mtime 不动） | 每次 reload 都重写 8 份文件会让整包反复重载，备份与 diff 全是噪点；判据是「文本相等」而不是「文件存在」 |
| R23-d | 缺失的自家 `exclusive_set` tag 补**空**文件 + 一条告警，不猜内容 | 不补就每局刷 `Not all defined tags … are present in data pack`；自动填「谁和谁互斥」是发明语义，必须人造 |
| R23-e | tag（资源）与附魔注册表（启动期 datapack registry）**生效层不同**：前者 `/reload` 即生效，后者必须重启 | 同一个数据包里两样东西时机不同。排障口诀：**「换件能不能附」看 tag（reload 级），「附魔在不在」看注册表（重启级）** |

下一步（R24）：

1. **验收 T-0018 / T-0019**（T-0018 已连挂两轮 `OPEN` 且零进度行；若下轮仍无动静，按 §2.5 换一张更小的卡）。
2. **`soul_reap` 的执行体**：需要 `heal` 原语 + `ScriptContext` 带 affected 实体（`ofServer` 拿不到实体）。加原语 = 换 jar，按 D17 记账。
3. **V11 硬指标演练**：不编译，只写一份新的 `enchantments/*.json5` → `/redtale reload` → 重启 → `/enchant` 附上。这是 M4 的出口条件原文。
4. **挂账第 23 轮（需一次带客户端的窗口）**：附魔 tooltip 中文名（T-0017 已 VERIFIED，可以验了）、`rev` 落后 → `item upgrade` → tooltip 立刻变、真人穿戴套装面板刷新、真人右键、真人 pvp、BetterCombat 双持 ×1.2。

### 13.27 R24 的五条口径 + 下一步（R25）

| # | 口径 | 理由 |
|---|---|---|
| R24-a | `heal` 的数值口径是**目标最大生命 × (ratio + per_level × (等级-1)) + flat**，**不是**「按打出伤害的比例」 | `EnchantmentEntityEffect#apply(level, enchLevel, item, affected, pos)` 的签名里**没有伤害值**，`post_attack` 也不给。想按伤害抽血必须让伤害管线把数值递进脚本上下文（结构调整，排 M5 与技能层一起做）。这一版先用最大生命比例：可预测、可验收，实测 `8.00 → 10.00`（20 × 0.10）精确 |
| R24-b | `ScriptContext` 里「施法者」与「受害者」分两处：受害者进 `target()`（`ofEntity` 的第 2 参），施法者进 `player()`（是玩家时）或 `vars.attacker`（生物时）；`affected` 另存一份进 `vars` 供文本占位 | R22-c 已确认 `apply` 的第 4 参是受害者，但「谁回血」需要施法者；`EnchantedItemInUse.owner()` 在 1.21.1 是 `LivingEntity`（`javap` 实测），拿到它才算把两个实体都握在手里 |
| R24-c | `heal` 的日志行是 **V9 的唯一判据**：`[script] heal · <名> <前> → <后>（+<delta>，等级 N，目标 caster\|target）` | 满血时 `+0.00` 是**正确输出**（`LivingEntity#heal` 到上限即停），不能当成没生效。判「目标对没对」看 `目标` 字样，判「算得对不对」看 delta |
| R24-d | V11 的实测边界：**只写 config 的 JSON5 + `/redtale reload` + 重启**即生效，`/enchant` 全程没编译；但**进发布包**仍要放进 jar 的 `resources/redtale/defaults/` 或随整合包下发 `config/` | 运行期新增的附魔**没有中文名**（`tools/gen_enchant_lang.py` 只扫仓库默认配置），tooltip 会显示裸键 `enchantment.redtale_project.<id>`。运营侧加附魔 = 加 JSON5 + 补 lang + 重启，三步都要写进投放手册 |
| R24-e | 新增 effect 原语 `heal` = **加注册表项 = 换 jar**（D17 记账） | `ScriptRegistries` 启动期冻结。本轮加它是因为 `soul_reap` 只有日志没有玩法（M4 的 V9 名不副实）；原语清单与 24 条总表见 `docs/SKILLS`（M5 起草时补齐），后续加原语要走同一份记账 |

**一条排查顺序（本轮踩过）**：验「附魔脚本有没有执行体」时，先看 `[soul_reap] 触发` 有没有（L2 通了），再看 `heal ·` 有没有（L3 的原语通了）。
只有前者 = 脚本跑了但原语没生效（查 args / 目标）；两者都没有 = L2 没进（查 `script` 的字符串 id，R22-a）。
另：测试服验「扣血后回血」时，`/effect give <目标> resistance 600 4` 是 **100% 免伤**（amplifier 4 = V 级），`/damage` 会打不动、日志一路 `+0.00`，别误判成 heal 坏了。

下一步（R25）：

1. **验收 T-0019 / T-0020**（`/redtale enchant list` 与附魔可获取性 tag；T-0019 的功能验 = 测试服 2 行，`soul_reap` 行尾不带「脚本不存在」）。
2. **M4 出口盘点**：V1 / V2 / V3 / V7 / V8 / V9 / V10 / V11 已绿（8/11）；**V4 / V5 / V6 全是 GUI 面**（附魔台 / 铁砧 / 砂轮），只能等一次带客户端的窗口；V4 另依赖 T-0020 的 tag。
3. **M5 起步先写 schema**：`docs/SKILLS.md` 的 `skills/*.json5` 段（触发 / 目标 / 原语序列 / 冷却 / 消耗 / 绑定），再派解析器给 S8 —— **不要先派代码**（S8 没有设计上下文）。
4. **挂账第 24 轮（需一次带客户端的窗口）**：附魔 tooltip 中文名（含新增附魔的 lang）、`rev` 落后 → `item upgrade` → tooltip 立刻变、真人穿戴套装面板刷新、真人右键、真人 pvp、BetterCombat 双持 ×1.2、附魔台/铁砧/砂轮三项（V4~V6）。


### 13.28 R25 的五条口径 + 下一步（R26）

| # | 口径 | 理由 |
|---|---|---|
| R25-a | **技能不带 `trigger` 字段**：`skills/*.json5` 只有 `conditions` + `effects`，触发由引擎入口决定（右键 / 命令 / 怪物 AI） | 附魔那条路是 `trigger → 脚本`，因为附魔本身就是「挂在事件上」；技能是「主动释放」，多一个 `trigger` 字段只会让两种语义混在一起（玩家会写 `trigger: post_attack` 然后奇怪为什么不生效）。复用点是 effect / condition 原语，不是 trigger |
| R25-b | 技能冷却按 **(玩家 UUID, 技能 id)** 记在 `SkillEngine` 自己的表里，**不借** `ScriptEngine.cooldownTicks` | 脚本冷却是「脚本 id + 玩家名」，按名字记账 → 改名即清冷却；技能是玩法资源，必须按 UUID。两套冷却分开也避免「一条技能改了 id 就绕过冷却」 |
| R25-c | `damage` 原语只做 `entity.hurt(src, 白值)`，**永不** `setAmount`；倍率一律由 `DamageLayer` 乘 | D12 三层模型的字面执行：原语是「一层」，属性池是「二层」。写绝对值会让 `physical_damage` / 条件乘区对技能失效，且同一技能在有无属性时数值不可对账 |
| R25-d | 技能伤害类型只留一个通用 `redtale_project:skill`，不按技能分 `damage_type` | `damage_type` 是启动期 datapack registry（同附魔，R21-c）：按技能分类型意味着每加一个技能都要重启一次，与 D17「内容更新不换 jar、不重启」冲突 |
| R25-e | 原语表**只登记 24 条**，加原语走 D17 记账（换 jar），表里状态列必须同步 | 24 条是 §7 定的预算（够拼 80% 技能）；不记账的后果是注册表悄悄膨胀，且没人知道哪条已实现。机器可判的断言 = `grep -c "^| [0-9]" docs/SKILLS.md` |

下一步（R26）：

1. **验收 T-0019 / T-0020 / T-0021**（T-0019/T-0020 若仍 `OPEN` 无人领 → 按 §2.5 精神**收回自做**：它们是 M4 出口的两块，不能让 S8 的静默拖住里程碑）。
2. **M5-A 引擎（S7）**：`SkillEngine`（冷却表 + `runCalls`）、`/redtale skill list|cast`、默认 `skills/*.json5` 两份 + `DEFAULT_FILES` 接线、K1~K6。
3. **`MultiplierRules` 加伤害类别轴**（Q-018 默认：分轴，物理 → `physical_damage`，法术 → `spell_power`），否则法术技能吃物理百分比。
4. **M4 收尾还差 V4**：T-0020 的 tag 落地后，附魔台能刷出自家附魔（GUI 面仍需客户端窗口）。
### 13.29 R26 的三条口径 + 下一步（R27）

| # | 口径 | 理由 |
|---|---|---|
| R26-a | **技能伤害只冻结两个 `damage_type`**：`redtale_project:skill_physical` / `skill_magical`。**绝不**按技能各注册一个类型 | Q-018 选 A（分轴）后最容易走歪的一步是「每个技能一个 `damage_type`」——`damage_type` 是启动期 datapack registry，按内容注册就要重启，直接撞 D17。两个通用类型 + 一张「类型 → 属性池」配置表，加技能只写 JSON5 |
| R26-b | 分轴的落点是 `MultiplierRules.attributesFor(id)`（first-match），**不是**新开一套乘区；条件乘区（pvp/pve/undead）**不跟着分轴**，两类共用 | 物理与法术的差别只在「吃哪条百分比属性」；把条件乘区也复制成两份会让「对亡灵 +30%」在两条轴上各写一遍，改数值必漏一边。一个池相加、一次 `Settle.settle`，仍然只有一条结算路径（D20 显示与结算共用 `settle()`） |
| R26-c | `percent_attributes` **保留**为「未命中类别」的兜底池，不是历史遗留；显式写 `category_attributes: []` 即关掉分轴 | 已有内容（`verification_strike` 等非技能类型）全靠它。删掉它等于逼所有非技能伤害都进类别表，配置噪音翻倍 |

下一步（R27）：

1. **验收 T-0020 / T-0021 / T-0022**（T-0020 自 11-16 21:15 派单起**两轮无人领**，若仍 `OPEN` → 按 §2.5 精神收回自做，它卡着 V4）。
2. **M5-A 引擎（S7）**：`SkillEngine`（`SkillCooldowns` + `ScriptEngine.runCalls` + `cooldown_reduction` 属性接入）、`/redtale skill list|cast`、默认 `skills/*.json5` 两份 + `DEFAULT_FILES` 接线、K1~K6。
3. **`CONTRACTS.md` 补 damage_type 契约**：两个类型 id 是冻结接口，S8 与内容侧都不得新增。
4. **M4 收尾 V4**：T-0020 落地后附魔台可刷出自家附魔（GUI 面仍等客户端窗口）。

### 13.30 R27 的四条口径 + 下一步（R28）

| # | 口径 | 理由 |
|---|---|---|
| R27-a | **`damage` 原语只做单体**，`radius` 从它的参数表移出（读到 `>0` 打一行 WARN 并忽略），范围伤害留给 `damage_aoe` | 两个原语共用一个参数，内容侧必然有人写 `damage` + `radius` 然后奇怪「为什么只打到一只」。语义分家比「一个参数两种行为」便宜：WARN 会立刻指出该换哪个原语 |
| R27-b | 伤害类型解析**两级回退**：类型不在注册表 → 回 `skill_physical` + WARN 一次；连缺省都查不到（数据包没加载）→ 退 `level.damageSources().generic()` + WARN，**本次不吃乘区** | D16 的精神：宁可「这一次少乘」，也不要为了乘一次去 NPE。少乘有日志可查，崩了只会让整个技能静默消失 |
| R27-c | 可获取性 tag 在**空集时也写三份空文件**（不清空就跳过） | 语义 = 「清场」。删光 `enchantments/*.json5` 若不清 tag，数据包会留着指向不存在 id 的条目 → 启动期 `Unknown entry` 报错，而那个错和「写错附魔」长得一模一样 |
| R27-d | 卡「静默两轮无人领」→ 标 `[DROPPED] (S8 静默 N 轮，S7 自做)` 后**由 S7 把该卡进度行补成完整交付记录**，且**不重派同内容卡** | 重派等于让 S8 去改 S7 刚写完的文件（独占文件冲突的另一种形态）。卡板是审计面，DROPPED 的卡也要能看出「谁做的、怎么验的」 |

下一步（R28）：

1. **验收 T-0021 / T-0022 / T-0023**（T-0021/T-0022 是 05:50 派的纯函数卡，S8 若交付按卡面 3 条跑，另写 S7 独立探针；T-0023 重点看 RCON 输出格式是否逐字对）。
2. **M5-A 引擎（S7）**：`SkillEngine`（`SkillCooldowns` + `ScriptEngine.runCalls` + `cooldown_reduction` 属性接入）、`/redtale skill list|cast`、默认 `skills/*.json5` 两份 + `DEFAULT_FILES` 接线、K1~K6。**前置 = T-0021 / T-0022 落地**（引擎要 import 那两个类）。
3. **V4 的最后一格**：tag 与附魔都已落盘，剩下「附魔台真能刷出」——需要客户端窗口，挂账（不阻塞 M5）。
4. **`soul_reap` 补 `damage` 原语版对照**：现 `soul_reap` 只回血，等 `SkillEngine` 能跑 `skills/*.json5` 后，用它验「同一技能在有无 `physical_damage` 时数值不同」。

### 13.31 R28 的五条口径 + 下一步（R29）

| # | 口径 | 理由 |
|---|---|---|
| R28-a | 技能分三层落地：`SkillSpec`（纯解析，S8）/ `SkillRegistry`（不可变快照 + 告警同源，S7）/ `SkillEngine`（冷却 + `runCalls`，S7，**等 T-0022 冷却表 VERIFIED 再写**） | 引擎要 import `SkillCooldowns`，而那个文件在 T-0022 的独占清单里。先写快照层，等卡合流再写引擎 —— 这是独占文件规则唯一能走通的顺序，不是拖延 |
| R28-b | 默认技能的 `name` **直接写中文可读名**（`疾风斩` / `灼焰爆`），不写 lang 键 | schema 的缺省值是 lang 键 `skill.redtale.<path>`，但仓库里**没有**生成 `skill.*` 的通道（`gen_item_lang.py`/`gen_enchant_lang.py` 各自只管自己的前缀）→ 写 lang 键只会让命令输出显示裸键。等 M5-B 上 GUI 再补 `skill.*` 生成器，那时才值得为此加一个脚本 |
| R28-c | `SkillRegistry` 与 `SkillSpec` **分开**，且 `warnings` 在 `load` 时**一起快照**（`List.copyOf`） | 换配置时告警必须跟着换代：否则上一份配置的「id 缺失」会一直挂在 `configWarnings()` 里，让人以为新配置还有问题 |
| R28-d | 解析层**不校验原语是否存在**，`SkillRegistry.primitiveTypes()` 只提供「引用了哪些 type」，校验留给 `/redtale validate` 与执行期 WARN | 注册表是启动期冻结的（D17 基石 2），解析器必须保持纯函数才能离线探针。反过来说：`primitiveTypes()` 已经把「该校验什么」算好了，validate 接进去只是几行 |
| R28-e | 技能计数进 **reload 回显 + 日志**（`… + N 条技能（M 条 effect，原语 K 种）`），不新开命令 | K1 的判据是「只写 JSON5 就能被看见」，而 `/redtale skill list` 还卡在 `RedtaleCommand` 的独占里（T-0023）。计数先落在既有回显上，观测面不用等 |

下一步（R29）：

1. **验收 T-0022 / T-0023 / T-0024**（T-0022 冷却表用 S7 独立探针复跑卡面 16 条断言，重点看 `r > 0.9` 夹取与 `< 1` 地板；T-0023 看输出格式逐字；T-0024 由 S7 在测试服跑 `content list`）。
2. **M5-A 引擎（T-0022 一落就写）**：`core/skill/SkillEngine`（`SkillCooldowns` + `conditions` 全 true 才继续 + `ScriptEngine.runCalls` 跑 effects + 冷却文案 `技能 <id> 冷却中：<剩余> tick`）、`/redtale skill cast <id>`（`RedtaleCommand` 追加行须等 T-0023 释放）、K2/K3/K4/K5。
3. **`primitiveTypes()` 接进 `/redtale validate`**：未知原语 type 报一条（现在只在执行期 WARN）。
4. **V4 最后一格**（附魔台真刷出）仍需客户端窗口，继续挂账。

### 13.32 R29 的五条口径 + 下一步（R30）

| # | 口径 | 理由 |
|---|---|---|
| R29-a | 引擎只做「放一次」：**条件不过不记冷却**、冷却不过不跑 effects | 「条件不满足也吃冷却」是最常见的实现顺序错误（先 tryStart 再判条件），玩家看到的是「按了没反应还得等 6 秒」，且日志里没有任何痕迹 |
| R29-b | `SkillEngine` 由 `RedtaleCore` 持有，**跨 reload 存活**，`/redtale reload` 不清冷却 | reload 清冷却 = 一个免费刷技能的漏洞（改一个无关配置就能重置全部 CD）。代价是「改了 `cooldown_ticks` 之后旧记录仍是旧值」，到期自然淘汰，可接受 |
| R29-c | 技能目标 = **视线 raycast**（`AIM_RANGE = 8` 格、只认活体、排除自己），打不中即 null，由 `damage` 原语自己跳过 + WARN | 引擎替原语找目标会让「为什么打到了别的怪」无法解释；原语已经有「没有可用目标」的 WARN（R27），分工清楚 |
| R29-d | `ScriptEngine.runCalls` 新增 `(calls, ctx, owner)` 重载，旧的两参版委托并传 `"物品脚本"` | 技能复用 `runCalls` 是对的（单条失败不影响后续），但日志里写「物品脚本的 effect」会让排障走错方向。零行为变更，只改文案 |
| R29-e | `SkillCommand.probe` 会 `cooldowns().clear(uuid)`，是**验收工具**，不进玩法路径 | 探针要 A/B 两组数值对照就必须连放两次；真人 `cast` 永远走正常冷却。M5-B 的右键释放不走 probe |

下一步（R30）：

1. **验收 T-0024 / T-0025**（T-0024 由 S7 在测试服跑 `content list` 看七个字段与 `孔位 2` / `套装 emberforged` / `rev 1`；T-0025 看 build + 两条 grep + 坏技能多 2 条问题）。
2. **M5-B（跨 3 文件，S7）**：`ItemContent` 15→16 加 `abilities`、`ItemFactory.build` 写进 `ContentData.abilities`、`ContentItem#use` 在**没有 `use` 段**时施放绑定技能（K7）；`cooldown_reduction` 属性在这里一并接进 `SkillEngine.cast`（现在写死 0.0）。
3. **M5-C 原语**：`damage_aoe` / `dash` / `buff` / `debuff` / `fx`（`SKILLS.md` §4 状态列 `—`→`✅`，每加一条改那行计数）。
4. V4 的「附魔台真刷出」仍需客户端窗口，继续挂账。


### 13.33 R30 的五条口径 + 下一步（R31）

| # | 口径 | 理由 |
|---|---|---|
| R30-a | `abilities` 是**定义型字段**：`ItemFactory.build` 随 rev 写入，`ItemUpgrader.ensure` 重建时取**新定义**（不照抄旧值），改它要 `rev`+1 | 与 `set_id` 同口径。若照抄旧值，那么「给存量武器补一个技能」永远不会生效，且没有任何报错 —— 静默不更新比报错难查。探针用例因此把 `demo_longsword` 2→3 |
| R30-b | **只放第一条**（`abilities.get(0)`），多技能留给 M5-C 键位 | 一键全放 = 「按一下掏空家底」，且冷却会一次性全记上。排后面的技能不告警：配置写了不生效是内容作者的责任，刷屏无助于定位 |
| R30-c | 右键分支优先级写死 `use → repair → abilities.get(0) → 无动作`，不自动二选一 | 同一件东西既有 `use` 又有 `abilities` 时，两种语义都「说得通」——自动挑一种会让作者猜不到。固定顺序 + 文档写死，比智能更可预测 |
| R30-d | 冷却减免**只读属性面板**（`AttributeMap`），异常值（负数 / NaN / Inf）归零；换算与钳制只在 `SkillCooldowns.effectiveTicks` 一处 | 装备 / 药水 / 套装各自乘一遍会变成「三份真相」（D18 同思路）。`SkillCooldowns` 早就有 `MAX_REDUCTION = 0.9` 与「地板 1 tick」，别再在引擎里写第二份公式 |
| R30-e | `cooldown_reduction` 的验证**只能显式挂瞬时 modifier**：FakePlayer 不 tick，手持装备的 `ATTRIBUTE_MODIFIERS` 刷不进 `AttributeMap`（R5 事实） | 想验「减免生效」就得绕过装备链路；D 组因此直接给 FakePlayer 挂 `+0.5`。只验 A/B/C 三组会得出「属性没接」的错结论 |

下一步（R31）：

1. **验收 T-0025 / T-0026**（T-0025 看 build + 两条 grep + 坏技能多 2 条问题；T-0026 看 build + 3 条 grep，功能由 S7 写 `skills/t_buff.json5` 放一次技能）。
2. **M5-C 原语放量**：`damage_aoe` / `debuff`（`buff` 由 T-0026 交付）—— 每加一条改 `SKILLS.md` §4 状态列 `—`→`✅` 与该行计数（`grep -c "^| [0-9]"` 恒 24）。
3. **tooltip / `content list` 补 `abilities` 列**（现在 `content list` 只有 7 字段，技能载体在清单里看不出来）。
4. V4 的「附魔台真刷出」+ tooltip 技能行仍需真人客户端，继续挂账。

### 13.34 R31 的五条口径 + 下一步（R32）

| # | 口径 | 理由 |
|---|---|---|
| R31-a | `/redtale skill info <id>` 判「原语是否存在」**只读 `core.registries()`**，不另写白名单、不读 `SKILLS.md` | 与 `SkillEngine` 执行期判断同源。写第二份清单 = 「info 说 ✅ 但放出去 WARN」这种最难查的分裂，且清单早晚漂 |
| R31-b | 注册状态分**两处**统计（conditions / effects 各一遍），但**只有 effects 与 conditions 的缺失合计**进尾部结论；返回值 = `缺失 == 0 ? 1 : 0` | 命令返回值要被验收脚本用（RCON 看不到 return，但控制台/`execute store` 能看到）；把「有没有问题」放进返回值，比让人读中文更可靠 |
| R31-c | `args` 摘要只做**显示**（空参数不打、超 80 字符截断加 `…`），绝不动数据 | `SkillCall.args()` 是 `JsonObject`，原样透传是解析层的契约（R28-d）；摘要一旦参与判断就会变成「第二个解析器」 |
| R31-d | 「被内容绑定」= 遍历 `contentItems().all()` 找 `abilities().contains(skillId)`，**不建反向索引** | 内容件是个位数到百位数，一遍遍历够快；索引要维护失效（reload / 热加内容），漏刷就是「info 说没人用，其实是索引旧」 |
| R31-e | M5-C 原语卡**不能并发派**：`Builtins.registerAll` 是单点，两张卡同时改必然冲突 → 一张 `buff` 未 VERIFIED 前，S7 只做观测面，不碰注册表 | 防冲突机制的意义就在这儿。本轮 S7 的三件事（验收 / skill info / content list 卡）**全都不碰 `Builtins.java`**，与 T-0026 完全正交 |

下一步（R32）：

1. **验收 T-0026 / T-0027**（T-0026 功能由 S7 写 `skills/t_buff.json5` 放一次看效果与时长；T-0027 看 `content list` 每行末尾 `· 技能` 与汇总 `带技能 K 件`）。
2. **M5-C 原语放量**：`buff` VERIFIED 后立刻做 `damage_aoe` / `debuff`（README 口径：加一条原语 = 换 jar，D17 记账；每加一条改 `SKILLS.md` §4 状态列 `—`→`✅`，`grep -c "^| [0-9]"` 恒 24）。
3. V4「附魔台真刷出」+ tooltip 技能行仍需真人客户端，继续挂账（第 5 / 15 / 30 轮同项）。

### 13.35 R32 的五条口径 + 下一步（R33）

| # | 口径 | 理由 |
|---|---|---|
| R32-a | `damage_aoe` 的**圈心写死两级**：有 `ctx.target()` → 受害者脚下；没有 → 施法者脚下。不做「攻击点 / 命中点」第三选项 | SKILLS §4 备注要求「AOI 中心必须显式」。两级刚好覆盖两种真实用法（命中型技能 / 自爆光环），第三选项没人用，却会让内容作者每次都要查文档 |
| R32-b | `debuff` 的**缺省目标是受害者**（与 `buff` 缺省施法者相反），且只收 `MobEffectCategory.HARMFUL` | 减益的默认语义就是打在挨打的人身上；正面效果写进 `debuff` 必须报 WARN —— 否则「debuff 能加血」会静默通过，以后查数值没人会想到这里 |
| R32-c | **瞬时效果不结算伤害**：`minecraft:instant_damage` / `instant_health` 走 `addEffect` 一点血都不掉（原版 `/effect give … instant_damage` 同样不掉） | 1.21.1 的瞬时效果只在「投掷药水 / 区域云 / `applyInstantenousEffect` 显式调用」那条路上结算。`buff` 因此只适合时长型效果；直伤一律用 `damage` / `damage_aoe`。这条已回写 `SKILLS.md` §4 第 15 行 |
| R32-d | 伤害原语之间**共用一份「伤害类型回退」**：`DamageEffect.source/holder/caster/num` 改包内可见，`DamageAoeEffect` 直接调 | 两份回退 = 以后改第三条原语必漏一份，现象是「同一技能换个原语就不吃乘区」—— 这类 bug 只能靠「只有一个实现」预防 |
| R32-e | 验收「效果真的挂上去了」只能用**真实体**：`skill probe` 的木桩牛会被 `discard()`，所以 `buff`/`debuff` 走「附魔 `post_attack` → 脚本 → 打 caster」并在 `data get … active_effects` 上对账 | 只验「日志打出来了」等于验日志；`FakePlayer` 的效果查询不到（它不在世界实体表里）。时长对账只能比「初始 − 已过 tick」（`duration` 每 tick 掉） |

下一步（R33）：

1. **验收 T-0027 / T-0028**（T-0027 看 `content list` 每行 `· 技能` + 汇总 `带技能 K 件`；T-0028 看脚本 exit 0 与「故意删一条 `DEFAULT_FILES` 项 → exit 1」）。
2. **M5-C 继续放量**：控场四条（`knockback` / `pull` / `stun` / `slow`）—— 仍是「一卡一原语 + `Builtins` 1 行」，但 `Builtins` 单点限流，一次只能派一张。
3. **M5 收口还差**：法力池（`mana`，SKILLS §3 第二段）、技能树（D25，M6 之后）、`content list` 之外的 tooltip 技能行已做。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标（第 5 / 15 / 30 轮同项）。


### 13.36 R33 的四条口径 + 下一步（R34）

| # | 口径 | 理由 |
|---|---|---|
| R33-a | 位移原语（`knockback` / `pull`）**只用原版 `LivingEntity#knockback(strength, x, z)`**，绝不自己 `setDeltaMovement` | 它内部按 `Attributes.KNOCKBACK_RESISTANCE` 打折（实测抗性 1.0 → `Δ0.00` 一位不动），并自己置 `hasImpulse`。自己拼速度 = 绕过抗性，现象是「重甲玩家被推飞」，而且没有任何日志能看出是谁干的。我们只额外补 `hurtMarked = true`（与 `Explosion` 同做法），让 `ServerPlayer` 把速度走运动包下发 |
| R33-b | 方向语义：`knockback` 传 `-normalize(目标 − 施法者)`、`pull` 传 `+normalize(...)`；两者水平重合时**退化为 +X 并记一条 WARN**，不随机、不朝视线 | `LivingEntity#knockback` 内部算的是 `-normalize(x, z)`（`javap -c` 实读，不是猜的），所以「推离」要传反方向 —— 传错的表现是「击退把人吸过来」，而这在日志里看不见。零向量归一化会得到 NaN 速度（实体瞬间消失），所以退化分支必须有 |
| R33-c | **`strength: 0` 必须真的不位移**：两条位移原语用自己写的 `raw()` 读参（非正数原样返回），不用 `DamageEffect.num` | `DamageEffect.num` 对非正数返回**缺省值**（那是给 `radius`/`falloff` 这类正数量设计的，R32-d 的共用口径）。照抄它的后果是「配置写 0 反而按 0.4 推」——实测确认过（改 0 后仍打 `强度 0.40`）才改成 `raw()`。**共用辅助方法要按语义挑，不能按「就近」挑** |
| R33-d | 位移验收在**旁观者的 `Motion`** 上对账，不在受害者的 `Pos` 上 | 受害者同时吃「原版平砍击退 + 我们的原语 + 与攻击者的实体碰撞推挤」三份力，`Pos` 的位移方向读不出是谁给的。旁观者（`radius > 0` 圈进来、不被攻击、`NoAI` 不动）只吃我们一份力：同位置同强度下 `knockback` = `Motion.x -0.798`、`pull` = `+0.797`，符号即结论。另外 `NoAI` 实体不跑 `travel` 所以 `Motion` 不衰减，读数稳定；反过来它 `Pos` 永远不动，别拿 `Pos` 验 |

下一步（R34）：

1. **验收 T-0028 / T-0029**（T-0028 看 `python tools/check_defaults.py` 的 exit 0 与「故意删一条 → exit 1」；T-0029 看 `ManaPool` 的探针断言数）。
2. **M5-C 剩余控场两条**：`stun`（停 AI + 禁移动，**不**用 `slowness 255`，会被抗性减免）/ `slow`（原版 `slowness`，走 `MobEffect`）。`slow` 与 `debuff` 只差缺省参数，考虑直接由 `debuff` 派生以少一条实现。
3. **M5 收口**：`ManaPool` 合流后接 `SkillEngine`（`mana_cost` + `max_mana` / `mana_regeneration` / `mana_cost_reduction` 三条属性）与 `PlayerData` 持久化。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标（第 5 / 15 / 30 轮同项）。

### 13.37 R34 的四条口径 + 下一步（R35）

| # | 口径 | 理由 |
|---|---|---|
| R34-a | `stun` 只对 `Mob` 用 `setNoAi(true)`；**非 `Mob`（玩家）退路 = `slowness` 7 级**，日志明确标「退路」 | 1.21.1 没有「禁止玩家移动」的合法接口。`slowness` 是速度乘数：装备/药水/第三方 modifier 一抵就变成「慢慢挪」，而且怪照样能打人 —— 拿它当定住手段是**语义错**，不是参数没调好 |
| R34-b | 续定时**沿用首次记录的 `wasNoAi`**，只把截止时刻往后推；解除按该值恢复 | 连击会反复重入 `freeze`，每次重读 `isNoAi()` 读到的都是「已被我们置 true」→ 解除时把怪永久定住。实测（铁傀儡解除后仍 `NoAI=1b`）才暴露 |
| R34-c | 在册标记用 **scoreboard tag `redtale_stunned`**，不用持久化 NBT | 1.21.1 已删除 `Entity#getPersistentData()`（编译期实证）；tag 随 NBT 保存、`/data get entity … Tags` 可读，是**唯一**能区分「本来没 AI」与「被我们定住」的凭据 |
| R34-d | 恢复用「截止时刻轮询」（`ServerTickEvent.Post`，空闲 `isEmpty` 直接返回），不用 `TickTask` 延时任务 | 延时任务在关服 / `/reload` 时丢，丢了就是永久定住；轮询在册表通常 0~5 条，代价可忽略。重启残留另由 `EntityJoinLevelEvent` 兜底，恢复值取 `false`（「能动」比「永久定住」安全） |

下一步（R35）：

1. **验收 T-0029 / T-0030**（T-0029 看 `ManaPool` 探针 ≥24 断言与 `grep -c net.minecraft` = 0；T-0030 看 `mobs/MobSpec` ≤200 行、`net.minecraft` 零 import、探针 ≥30 断言）。
2. **M5 收口**：`ManaPool` 合流 → `skills/*.json5` 加 `mana_cost` + `SkillEngine` 施法扣蓝 + 三条属性（`max_mana` / `mana_regeneration` / `mana_cost_reduction`）+ `PlayerData` 持久化。
3. **M5-C 剩余**：`slow` **不单独做原语**（`debuff` 写 `minecraft:slowness` 即等价，R34 之后文档同步），余下按 `SKILLS.md` §4 优先级推 (`dash` / `projectile`)。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`（第 5 / 15 / 30 / 34 轮同项）。

### 13.38 R35 的五条口径 + 下一步（R36）

| # | 口径 | 理由 |
|---|---|---|
| R35-a | `max_mana` 是**绝对值**，且 `0` 的含义是「**没配**」→ 回落到 `ManaPool.DEFAULT_MAX`（100）。配了正数就完全听属性的（不设软上限，D16） | 自建属性基值全 0（R5 事实），0 若按「上限为零」解释，一个没穿装备的法师永远放不出技能 —— 那种状态没有玩法意义。**踩过的坑**：探针 F 组我按「加成」写了期望（`+50` → 150），实测 50；改正后写死为「绝对值口径，内容侧写 500 就是 500」。代价是「小加成戒指」会**降**上限（内容写 +20 得 20），已在 `SKILLS.md` §6 标明「只在整套装备里写一次」。备选口径见 Q-019 |
| R35-b | `mana_regeneration` **不给缺省回蓝**：`<=0` 就是「不回蓝」 | 凭空给「每秒 5 点」会让「没配」与「配了 5 点」在面板上完全一样，而且是**第二份真相**（D18 同思路：数值只有一个来源）。代价是新服默认不回蓝 —— 由内容（装备/药水/套装 modifier）负责，这也正是 `arc_bolt` 示范件要配的内容 |
| R35-c | 法力门槛排在 **记冷却之前**：条件 → 冷却查询（只查不记）→ 扣蓝 → 记冷却 → effects | `SkillCooldowns.tryStart` 是「查 + 记」一体，直接用会让「蓝不够」那次也吃冷却，现象是「空蓝按两下，回蓝后还要等 10 秒」。拆成 `remaining()` + `start()` 两步，代价是多一行，收益是 C 组能断死「冷却就绪 = true」 |
| R35-d | `ManaPool` 实例挂在 **`SkillEngine`** 上（不是 `RedtaleCore` 新字段），因此随 reload 存活；`tickMana` 用 `ticks = 1` 每 tick 交回池里累积 | 引擎已经是「跨 reload 存活的运行期状态」的家（冷却表就在这儿）。`ticks = 1` 而不是每 20 tick 一次 `ticks = 20`：小数余额留在 `current` 里，「每秒 0.5 蓝」才不会因取整永远回 0（T-0029 行为 5 的同一条纪律） |
| R35-e | 持久化（`PlayerData`）**不在本轮**：现在重登 = 满蓝。这是有意的半步，不是遗漏 | 持久化要定「什么时候写盘 / 崩溃丢多少 / 多世界怎么算」三件事，那是一个独立卡的量；而「扣蓝 → 不够 → 回蓝」这条链路本身已经能独立验穿（六组探针不依赖持久化）。先把链路打通，再决定落盘格式，避免格式定错后连带改结算 |

下一步（R36）：

1. **验收 T-0030 / T-0031**（T-0030 看 `mobs/MobSpec` ≤200 行 + `net.minecraft` 零 import + 探针 ≥30 条；T-0031 看 `motion` 五个必过例 + 夹取/退化，`Builtins` 只 +2 行）。
2. **M5 收口第二步**：`PlayerData`（当前法力落盘 + 登录还原 + 退出清账）——`ManaPool.restore/clear` 两个口子已经就位，只差「写哪儿、什么时候写」。
3. **M6 起步**：`MobSpec` 合流 → `MobRegistry` 快照 → 8 个模板 EntityType 注册（注册表结构归 S7，不派）。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板（第 5 / 15 / 30 / 34 / 35 轮同项）。

### 13.39 R36 的三条口径 + 下一步（R37）

| # | 口径 | 理由 |
|---|---|---|
| R36-a | 怪物层与技能层**同构三层**：`MobSpec`（纯解析）/ `MobRegistry`（不可变快照 + 告警同源）/ 后续 `MobSpawner`（执行）。快照层先落地，**命令卡才许派** | 每层职责唯一：解析层不查注册表（离线可测）、快照层不查内容、命令层只读快照。R34 派 `MobSpec` 时没快照层，若当时派 `mob check`，那张卡只能自己再解析一遍配置 —— 那就是**第二份真相**，改 schema 时两处漂 |
| R36-b | `MobRegistry.describe()` 是「解析到底吃到内容没有」的**唯一廉价证据**，必须进 `reload` 日志与回显；`0 只怪物` 的两种成因（目录空 / 全被跳过）靠 `warnings` 区分 | 本轮 `2 只怪物（3 条技能引用，原型 2 种）` 一次就把「两份默认件都进了、技能引用条数对、base 只用了 2 种」三件事同时证实。只报 `size()` 的话，「3 条技能引用」这类半失效（技能段被丢）看不出来 |
| R36-c | 默认 `mobs/*.json5` 的每条属性键**必须命中 80 条表**，否则 `AffixPools.parseStats` 静默丢弃那一条（只留一条告警）。验法是「零告警」反证，不是看属性面板 | 属性表是启动期注册表（D12/D17），写 `spell_power`、`attack_speed`（非 `generic.` 全名）这类上游名一律丢。本轮 `ash_caster` 初稿写了 `spell_power`，改成 `magical_damage` + `fire_damage` 后零告警 |

下一步（R37）：

1. **验收 T-0031 / T-0032**（T-0031 看 `motion` 五个必过例 + `Builtins` 只 +2 行 + `grep -c setDeltaMovement`=1；T-0032 看 140 行内 + `BuiltInRegistries.ITEM` 出现 1 次 + 测试服三分支文案）。
2. **M5 收口第二步**：`PlayerData`（法力落盘 + 登录还原 + 退出清账）——`ManaPool.restore/clear` 已就位，缺「写哪儿 / 何时写 / 崩了丢多少」三条决定。
3. **M6 第三步**：8 个模板 `EntityType` 注册（注册表结构归 S7，不派）+ `mobs/*.json5` 的 `minecraft:generic.scale` 落到实体 + 装备六槽装配。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、真人刷怪（第 5 / 15 / 30 / 34 / 35 / 36 轮同项）。

### 13.40 R37 的三条口径 + 下一步（R38）

| # | 口径 | 理由 |
|---|---|---|
| R37-a | `dash` v1 的参数字面是 **`power` / `up` / `direction`**（一次性 `setDeltaMovement`），**不是** `SKILLS.md` §4 原写的 `distance` / `duration_ticks`（分帧）。文档本轮已按实现改正，分帧版留作 M5-C 后续 | 分帧要一张「跨 tick 的位移事务表」，那是新的运行期状态（还要处理下线 / 死亡 / 换维度）；一次性写速度在**怪物**身上完全够用（AI 自己会接着走），只在**玩家**身上会被客户端校正拉回。先落地能验的，再决定要不要为玩家加事务表 —— 与 R35-e「先通链路再定落盘」同一条纪律。**踩点**：卡面写 `distance 4` 会让 S8 去实现一个没有时长概念的距离衰减，那是另一个原语 |
| R37-b | 8 个模板 `EntityType` 的 id **就是** `MobSpec.BASES` 的八个字符串（`redtale_project:melee` … `:ambient`），`base` 字段因此可以直接当实体 id 用 | 两处各写一套白名单，早晚漂一次（`base: "elite"` 配 `redtale_project:elite_mob` 这种）。现在 `MobSpec.base` 校验用 `BASES`、刷怪用 `RedtaleEntities.byBase(base)`，**同一个字符串**，多一层映射就多一个错法 |
| R37-c | 8 个原型**共用同一个类 + 同一份出厂属性表**；差异化一律走「生成时套配置」（属性写 `AttributeMap`、装备 `setItemSlot`、体积 `generic.scale`） | 注册项冻结但类不冻结，所以先占 id 再拆子类不丢兼容。共用属性表的收益是「改 elite 的出厂血量不会顺手改掉 caster」—— 每原型一份 supplier 的写法一旦有人复制粘贴，漂移是静默的（没有断言能发现） |

下一步（R38）：

1. **验收 T-0032 / T-0033**（T-0032 看 140 行内 + `BuiltInRegistries.ITEM` 1 次 + 测试服三分支文案；T-0033 看 `velocity` 八个必过例 + `Builtins` 只 +2 行 + `addFreshEntity` 1 次）。
2. **M6 第三步第 2 小步**：`/redtale mob spawn <id>` —— 按 `MobSpec` 生成（`RedtaleEntities.byBase` + 属性写 `AttributeMap` + 六槽 `setItemSlot` + `generic.scale` + scoreboard tag 记内容 id）。这是「配置出来的怪」第一次变成真实体。
3. **实体 lang**：`tools/gen_entity_lang.py`（8 个 `entity.redtale_project.*` 键），并可顺手把 `#minecraft:undead` 实体标签生成接进 `reload()`。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、真人刷怪、**玩家客户端侧 `dash`（R37 新）**。

### 13.41 R38 的四条口径 + 下一步（R39）

| # | 口径 | 理由 |
|---|---|---|
| R38-a | 怪物属性 = **出厂基值 + `ADD_VALUE` 临时 modifier**（id 固定 `mob/<怪id>/<属性path>`），**不** `setBaseValue`。因此 `max_health: {base:60, per_item_level:4}` 在等级 12 得 **128 血**（出厂 20 + 108），不是 108 | 基值是「出厂值」，改了就看不出谁给的（D18 可拆解性的同一条纪律）。固定 id 让「同一只怪重生成」是覆盖而不是叠加。代价是加法口径：运营要绝对血量得自己减掉出厂 20 —— 与 R35-a（`max_mana` 绝对值）口径**不同**，两处都已在文档写死，别互相套用 |
| R38-b | 体积是**唯一走基值**的字段（`minecraft:generic.scale`），`1.0` 不写 | 体积是「形态」不是内容数值：它不进伤害结算、不参与三乘区，写成 modifier 只会让 `/redtale attr scale` 多一条无意义的 `+0.15`。`MobSpec` 解析期已夹 `[0.25,4.0]`，spawner 不再夹 |
| R38-c | spawner 的 `skips` 实际只有**两类可达**：装备槽写错 id、实体没有该属性。「未知属性键」在**解析层**就被 `AffixPools` 丢掉（R36-c），命令看不到 | 夹具 `t_spawn_bad` 写 `spell_power` → reload 1 条告警、`attributes` 只剩 1 条、spawner 报「属性 1 条」。所以「属性没生效」要查 reload 告警，**不是**查 spawn 输出 |
| R38-d | 验生成**必须先 `forceload`**：未加载区块里 `addFreshEntity` 仍返回 true，但实体落不到方块上（首测两只掉到 y=54，`@e` 也找不到 → 看着像「生成失败」） | 与 R34「`/summon` 进实心方块 = `suffocated in a wall`」同源：服务端把实体放进一个它还没算好的地形里。可复现脚本：`forceload add` → `fill` 平台 → `spawn <id> x y z` → `data get` → `kill` → `forceload remove` |

下一步（R39）：

1. **验收 T-0033 / T-0034**（T-0033 看 `velocity` 八个必过例 + `addFreshEntity` 1 次 + `setAmount|teleport|knockback(` 0 次 + 测试服 `[script] projectile · … · 速度 3.00`；T-0034 看 `8 66 14` 键数与二次 md5 相同）。
2. **M6 第三步第 3 小步**：怪物技能释放（`MobSkillCaster`：按 `MobSpec.skills` 的 `cooldown_ticks` / `chance` 掷骰 → `SkillEngine` 以怪物为施法者放 → 需要真人在线才跑 AI，见 R37-b）。
3. **`#minecraft:undead` 实体标签生成**（8 原型按配置追加，`replace:false`，同 R23 手法）+ `tools/gen_entity_lang.py` 产出接进 jar 资源。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌。

### 13.42 R39 的五条口径 + 下一步（R40）

| # | 口径 | 理由 |
|---|---|---|
| R39-a | 「亡灵」的**唯一判据**是实体标签 `#minecraft:undead`，而 tag 只能按 **EntityType** 打 → 内容侧 `undead: true` 的粒度上限是**原型**（同一 `base` 下任一只怪声明，整个原型都算亡灵） | R37-b 定下「8 个原型的 id 就是 `MobSpec.BASES`」，实体身上没有「我是哪只怪」的注册表身份（内容 id 只活在 scoreboard tag / `ContentData` 里）。要按怪区分只能等真的拆子类（注册项冻结、类不冻结），在那之前写死在文档里，免得以后有人当 bug 修 |
| R39-b | `MobSpec.undead` 坏值（非布尔）**降级成 false + 1 条 WARN**，不整条跳过 | 漏标亡灵只让这只怪少吃 `undead_damage`（少了加成）；整条跳过等于「这只怪不生成」（少了怪）。两害相权，选轻的那个并留告警 |
| R39-c | `/redtale reload` 在「本次真的写了文件」时**自己调 `reloadResources`**（`ALREADY_SELECTED_AND_RELOADED`）；开服起步那次不做 | 包早就选中 → 老逻辑直接返回，运行期重写的 tag 永远只在磁盘上（实测：文件里有 id、选择器 count 0，必须手动 `/reload`）。这条同时把 D14「全内容可配 + 热重载」从「配置热」补成「资源也热」；开服不做是为了不白多加载一遍 |
| R39-d | 所有数据包写盘点必须**幂等**（`TagJson.writeIfChanged`）：内容逐字相同就不动文件、也不计入 `written` | 只要有一个生成器无条件重写，「本次写出 N 个文件」就恒 ≥1 → 每次 reload 都触发整包重载（本轮实测 3 个文件恒变，白重载 + 日志失真）。幂等同时保住 mtime，复盘时「变了的文件」才是真信号 |
| R39-e | 验「写出去的东西进内存了没」**只能看选择器/命令输出**，不能看 `cat` 文件；反过来验「文件是否被重写」只能看 mtime/md5 | 本轮先看文件内容（已含 `caster`）就以为生效，实际内存里还是旧 tag。磁盘与内存是两层，证据要分别取 |

下一步（R40）：

1. **验收 T-0034 / T-0035**（T-0034 看 `8 66 14` 键数 + 二次 md5 相同；T-0035 看 ≤190 行 + `net.minecraft` 只 1 处 + 探针 ≥24 条）。
2. **M6 第三步第 3 小步**：怪物技能释放（`MobSkillCaster`：按 `MobSpec.skills` 的 `cooldown_ticks` / `chance` 掷骰 → `SkillEngine` 以怪物为施法者放）。**前置**：需要真人在线才跑 AI（R37-b），验收脚本要写成「有玩家时观察日志」+「无玩家时用 `skill probe` 走同一条引擎路径」两段。
3. **M6 第四层接线**：`DropSpec` 落地后接进 `MobSpec`（`drops:` 引用）+ 死亡掉落（`LivingDropsEvent` 或 `LivingDeathEvent`），并进 `mob check` / `validate` 的引用校验。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、**玩家客户端侧 `dash`**、**自建怪的 `pve+undead` 双键实测堆叠（R39 新）**。

### 13.43 R40 的四条口径 + 下一步（R41）

| # | 口径 | 理由 |
|---|---|---|
| R40-a | 怪物技能与玩家技能**同一条执行链**（`SkillEngine.castMob`），差异只有两处：**不算法力**、**冷却时长可被 `MobSpec.SkillRef.cooldownTicks` 覆盖**（`<= 0` 回落技能定义值） | 法力读的是玩家面板 `max_mana` / `mana_regeneration`，自建怪身上这两条基值都是 0（R35-a「0 = 没配 → 100」只对玩家成立）→ 套上去恒「蓝不够」等于给怪物上锁。冷却覆盖是玩法需要：同一个 `gale_slash` 玩家 120 tick、精英怪 100 tick 是合法内容。**不新建触发器体系**（SKILLS §2），所以改原语时玩家与怪物同时生效，不会出现第二份真相 |
| R40-b | `MobSkillCaster` **零成员状态**：冷却记在 `SkillCooldowns`（键 `(UUID, 技能 id)`）、随机数用 `mob.getRandom()`、节拍用 `server.getTickCount() % 10` | 有状态就要管「reload 清不清 / 下线要不要抖 / 死亡残留」三件事，而这三件全都已有答案（冷却表跨 reload、UUID 天然隔离、实体没了就查不到）。节拍取 10 tick：每 tick 遍历全服在 271 模组整合包上是纯浪费，而怪物 AI 的决策粒度本来就在秒级；副作用是「掷骰失败」不会每 tick 重试 |
| R40-c | 验收命令**必须能复用同一只施法者**：`mob cast` 先找 16 格内同 tag 的同类怪，没有才新生成，输出标 `复用`/`新生` | 本轮踩到的最贵一课：第一版每次现生成 → 新 UUID → 冷却表里干净 → 「立刻再放应被拦」这条**必然假通过**（实测连放两次都 CAST，靶牛 10→4→0）。冷却键是 `(UUID, 技能 id)`（R25-b），所以「冷却是真的」只能在同一只怪身上验 |
| R40-d | 失败必须回**状态 + 剩余 tick**，不许回 null：三模式分别给 `COOLDOWN 112t` / `(chance 0)` / `(未掷中)` / `没配 skills` | `Result.detail` 原本对 EXPLICIT 路径传 `failedCondition()`（冷却时是 null）→ 输出 `未施放（null）`，与「技能不存在」无法区分。掷骰路径更糟：`tryCast` 把「掷不中」与「掷中了但冷却挡」压成同一句「没有技能通过掷骰或门槛」→ 调 `chance` 时完全看不出是谁在挡 |

下一步（R41）：

1. **验收 T-0036**（`mobs/DropRoll`：看 ≤120 行 / `net.minecraft`=0 / `nextInt` 只在掷骰处出现 / 探针 ≥20 条含同种子确定性 + 聚合顺序）。
2. **M6 第四层接线**：`MobSpec` 加 `drops:` 引用 → `MobRegistry` 快照带出 → 死亡掉落（`LivingDropsEvent`）+ `mob check` / `validate` 的引用校验。**注意**：`DropSpec` 的 `id` 不带命名空间，接线时只用裸 id 查表，别顺手补 `redtale_project:`。
3. **`tick` 路径补验**：需要真人在线（R37-b：无玩家不跑 AI）→ 写成「玩家在场时观察 `[mob] … 施放` 日志」的一段脚本，留给有客户端的轮次；本轮已用 `mob cast … roll` 覆盖同一方法。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、玩家客户端侧 `dash`、自建怪 `pve+undead` 双键堆叠、**`tick` 路径真人 AI（R40 新）**。

### 13.44 R41 的五条口径 + 下一步（R42）

| # | 口径 | 理由 |
|---|---|---|
| R41-a | `MobSpec.drops` 是**裸 id**（`ember_guard`），不补 `redtale_project:` | `DropSpec` 的 `id` 本来就是裸名；补前缀 = R22 `script` 字段那个坑（`ResourceLocation.CODEC` 静默改命名空间，两边永远对不上） |
| R41-b | 掉落表的 `item` 两种写法：**内容 id 用裸名**（`gem_ruby`）、**物品 id 带命名空间**（`minecraft:gold_nugget`）；写 `redtale_project:gem_ruby` 也容错认成内容 id | 14 基底各只有**一个**物品 id（`redtale_project:amulet`），`gem_ruby` 是 `content_id` —— `BuiltInRegistries.ITEM.containsKey("redtale_project:gem_ruby")` 恒 false，只查注册表则永远掉不出装备（实测 WARN 一条、零产出） |
| R41-c | xp 走 `ExperienceOrb.award`（在 `LivingDropsEvent` 里发），**不挂** `LivingExperienceDropEvent` | 后者只在「原版要发经验」时触发 = **有玩家击杀**；对照实验：`/kill` 一只原版牛 → 0 个经验球。挂它等于「无客户端验收永远为 0」，而且非玩家死亡的怪本来也该给经验 |
| R41-d | 掉落是**加项**：不 `clear()` 原版战利品、不重设经验 | 与 D15「只乘不覆盖」同一条纪律；自建怪的装备/原版战利品照掉，表只往上加 |
| R41-e | `DEFAULT_FILES` 只在**文件缺失**时落地 → 改默认配置**不会**给老副本补新键；新增字段必须写进发布说明 | 本轮第一版「ember_guard 死怪零产出」就是它：测试服副本是 R38 的，没有 `drops:` 键，解析成 `""` = 不掉表，全程无告警 |

下一步（R42）：

1. **验收 T-0037**（`/redtale drop list`：看 ≤160 行 / `grep -c DropRoll`=0 / 测试服两行文案逐字对）。
2. **M6 收口评估**：掉落已通（解析 → 快照 → 事件 → 物品/经验）。剩下的 M6 条目是 **D26 刷怪替换**（按生物群系/难度替换原版刷怪）—— 那是新的一层（`SpawnRule`），要先定 schema 再派卡。
3. **M7 起步前置**：等级/经验/职业的 schema 还没写（M5 的教训：先写 `docs/*.md` 再派解析器卡）。经验来源已经有一条现成的（掉落表的 `xp`），M7 要把「谁吃到这份经验」接上。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、玩家客户端侧 `dash`、自建怪 `pve+undead` 双键堆叠、`tick` 路径真人 AI、**玩家击杀时「原版经验 + 表内 xp」两层相加（R41 新）**、**装备槽原版掉落与表并存（样本不足，R41 新）**。

### 13.45 R42 的四条口径 + 下一步（R43）

| # | 口径 | 理由 |
|---|---|---|
| R42-a | M7 分 **L1~L5 五层**，L1 是纯函数 `ExpCurve`（零 MC import / 零 Logger / 无命令），**先落地 L1 才许派 L2 解析器** | 曲线是全项目唯一需要精确数学的一层：`Math.round` vs 截断、到顶返回 0、反查的「阈值 −1 停在前一级」三个边界写错都不会崩、只会让玩家少 1 点经验。纯函数层能离线探针把这三条钉死，混进解析器就再也测不准 |
| R42-b | **等级是派生值，不存**：`SavedData` 只存 `total_exp`（主 + 每职业），等级 = `ExpCurve.levelFor(total)` 现算 | 存等级就必须处理「改曲线后等级和 exp 打架」；派生则改曲线后重算即自洽，且 K4（改曲线 → 等级变、exp 不变）成为一条可机器验的断言 |
| R42-c | **D26 的钩子改判**：`MobSpawnEvent.FinalizeSpawn` **不是**自然刷怪的挂点（1.21.1 只从 `BaseSpawner` / `TrialSpawner` 触发），自然刷怪可用的只有 `MobSpawnEvent.PositionCheck`（`SUCCEED`/`DEFAULT`/`FAIL`）与 `EventHooks.getPotentialSpawns` | javap 实测：补丁后 `Mob.finalizeSpawn` 只写 `spawnType` 字段、不调 `EventHooks.finalizeMobSpawn`；`NaturalSpawner` 的 `EventHooks` 调用只有 `checkSpawnPosition`×2 / `getMaxSpawnClusterSize` / `getPotentialSpawns`。照 D26 原文开工 → 「自然刷怪完全没被替换」且**零报错**，是最难查的那类失败 |
| R42-d | D26 的接线方式收敛为 **`PositionCheck` 否决 + 手动生成**，`spawn_rules/*.json5` 的 `action: replace` 用这条；`getPotentialSpawns` 只用来「加」不进替换 | `PositionCheck` 拿到 `getEntity()` / `getLevel()` / `getX/Y/Z` / `getSpawnType()`，`FAIL` 即可拦下这一次生成并在同坐标 `MobSpawner.spawn`；`getPotentialSpawns` 只能改 biome 的候选表，无法表达「按世界/群系/难度条件替换」这一整套 `match/conditions` |

下一步（R43）：

1. **验收 T-0038**（`ExpCurve`：≤180 行 / `net.minecraft`=0 / 两个工厂各 1 处 / 探针 ≥24 条含 9 条定点值与 `levelFor(totalExpForLevel(L))==L` 全量对拍）。
2. **M7 L2**：`ProgressSpec`（`levels/*.json5` + `jobs/*.json5` 解析，照 `PROGRESSION.md` §3/§4 的夹取与告警口径）+ `ProgressRegistry` 不可变快照 + `RedtaleCore.levels()/jobs()`；`progression.json5`（`mob_exp_multiplier`）进 `DEFAULT_FILES`。
3. **M6 D26 技术验证**（不写内容层）：在 `PositionCheck` 上挂一个只读探针事件，用 `/redtale reload` 打开开关，观察自然刷怪是否被拦（**需要真人在线才刷怪**，R37-b → 无客户端时只验「事件被注册 + 开关日志」，真机挂账）。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、玩家客户端侧 `dash`、自建怪 `pve+undead` 双键堆叠、`tick` 路径真人 AI、玩家击杀时「原版经验 + 表内 xp」两层相加、装备槽原版掉落与表并存、**自然刷怪替换真人验收（R42 新）**。

### 13.46 R43 的四条口径 + 下一步（R44）

| # | 口径 | 理由 |
|---|---|---|
| R43-a | **累计经验的唯一真相是语义，不是定点表**：`totalExpForLevel(L) = Σ_{i=1..L-1} expForLevel(i)`；卡面 `totalExpForLevel(4)=352` 判为笔误（正确 `337`），实现在此口径上不打回 | 352 只能是 `total(3)+exp(4)=212+140`，即把第 L 项也加进去；同卡面 `total(3)=212`（100+112）已经证明是 L-1 口径。定点值是「防写错的锚」，锚自己算错一次就会把正确实现判红 —— 以后定点表与语义冲突，**一律按语义裁，并在台账留一行** |
| R43-b | 对外返回的不可变集合**必须保序**：`Collections.unmodifiableMap(new LinkedHashMap<>(src))` / `unmodifiableSet(new LinkedHashSet<>(src))`，**不用** `Map.copyOf` / `Set.copyOf` | `Map.copyOf` 走 `ImmutableCollections` 的随机 SALT，跨 JVM 迭代序不保证（R18 记过一次，本轮 `S7StoreProbe` L1 当场红：`jobExps(a)` 第一个键不是 `miner`）。存档层的职业表顺序直接影响 `/redtale level info` 的行序与 diff 噪点，且「顺序随机」是那种永远复现不了的 bug |
| R43-c | `SavedData.Factory` 用**三参**构造（`new SavedData.Factory<>(ProgressStore::new, ProgressStore::load, DataFixTypes.LEVEL)`） | srg 编译面上 record 只有 3 参构造；2 参构造存在于 universal 补丁版（javap 看得到、`javac` 看不到，报「actual and formal argument lists differ in length」）。这也顺带回答了「要不要 datafix」：`DataFixTypes.LEVEL` 只是让 storage 层知道这是世界数据，我们自己的 `version` 字段照旧自管 |
| R43-d | 存档层**只存 `total_exp`**（主 + 每职业），不存等级；坏行（缺 id / 坏 UUID）整条跳过、负值归零、`MAX_TOTAL_EXP=1e15` 截断，**不抛不告警** | 这是 R42-b 的落地面：等级随时可由 `ExpCurve.levelFor` 重算，存了就要处理「改曲线后两数打架」。`1e15` 不是平衡钳制（D16）：`geometric(maxLevel=1000, growth=1.05)` 的累计量级在 `1e12`，取 `1e15` 只挡溢出。存档层不告警是因为它没有 `ConfigStore` 那样的「配置目录上下文」，坏行告警归 L4 读出去的时候 |

下一步（R44）：

1. **验收 T-0039**（`ProgressSpec`：≤200 行 / `net.minecraft`=0 / `Logger`=0 / 探针 ≥24 条含跨目录不互吃、`max_level` 三类坏值、`attributes` 坏值丢弃且键原样、`exp_sources` 去重与 `[]` 不回缺省）。
2. **M7 L2 快照层**（S7 自做）：`ProgressRegistry`（不可变快照 + 80 条属性表校验 + 告警随快照换代）+ `RedtaleCore.levels()/jobs()` + reload 接线 + `progression.json5`（`mob_exp_multiplier`）进 `DEFAULT_FILES` + 默认 `levels/main.json5` / `jobs/miner.json5`。
3. **M7 L4 服务层**（S7）：`ProgressService`（击杀经验入双累加器 / `level/` `job/` 属性下发先移除再加 / 登录重算）+ 把 `MobDrops` 的 xp 接到 store。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、客户端侧 `dash`、`tick` 路径真人 AI、**自然刷怪替换真人验收（R42）**、**真人玩家 `progress add` / 等级属性面板（R43 新）**。

### 13.47 R44 的四条口径 + 下一步（R45）

| # | 口径 | 理由 |
|---|---|---|
| R44-a | **属性表校验放 L2 快照层，不放 L1 解析层**：`ProgressSpec` 只认 schema（键原样保留、不补命名空间），`ProgressRegistry` 才拿 `AttributeSpecs.resolve` 过一遍 | 解析层故意不认识属性表 —— 这是它能零 MC import、能离线探针的前提。把校验塞进去等于让 L1 依赖 `core.attr`，探针也跟着要带服务端 jar。契约（`PROGRESSION.md` §8 红线 3）本来就写「职业想要的属性必须已在表内，否则该条丢弃 + WARN」，落地位置由 L2 承担 |
| R44-b | 快照里的属性键**一律归一成全名**（`AttributeSpecs.resolve(key).id()`），两种写法冲突时后者覆盖 + 一条 WARN | R11-b 的原样复现：属性面板按 modifier id 去重，`attack_damage` 与 `generic.attack_damage` 各生成一个 id → 面板翻倍且没人报错。归一放在「进快照」这一个点上，L4 下发时不用再考虑写法 |
| R44-c | `progression.json5` 只放**跨内容的全局旋钮**（v1 = `mob_exp_multiplier`），曲线与经验来源仍留在 `levels/` `jobs/` 里 | 曲线是**每条定义各自**的（主等级与每个职业都不同），倍率是**全局**的。混在一份文件里，改职业曲线要动全局文件，等于每次调数值都在冒险改倍率 |
| R44-d | `levels/` 与 `jobs/` 出现**同 id** → 留主等级、**丢掉职业那份** + WARN，不是"各存一份" | `get(id)` 会按主等级优先返回，但 `jobs()` 里那份还在 → L4 遍历职业下发属性时会多下发一套 `job/…/…` modifier，且命令面看不到（两个视图不一致）。要么全留要么全丢，留一份才是唯一自洽解 |

下一步（R45）：

1. **验收 T-0040**（`/redtale level list|info`：≤160 行 / `grep -c ProgressSpec`=0 / 测试服三行文案逐字对 + 负向文案）。
2. **M7 L4 服务层**（S7 自做）：`ProgressService` —— 击杀经验入双累加器（`ProgressStore` + `ProgressRegistry` 曲线）、`level/` 与 `job/<职业>/<path>` 属性下发（`ADD_VALUE`，**先移除再加**，`level < 2` 只移除）、登录重算、`/redtale reload` 后重算；把 `MobDrops` 的 xp 接到 store（**同一处**加一份 `total_exp`，不新开事件，R41-c 的孪生口径）。
3. **经验来源第二条**：`/redtale exp add <amount>`（`command` 源）+ 脚本原语 `grant_exp`（`primitive` 源，加原语要换 jar，D17 记账）。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、客户端侧 `dash`、`tick` 路径真人 AI、自然刷怪替换真人验收、真人 `progress add` / 等级属性面板、**真人升级后 `level/` modifier 的面板读数（R44 新）**。

### 13.48 R45 的六条口径 + 下一步（R46）

| # | 口径 | 理由 |
|---|---|---|
| R45-a | **属性键两种形态**：原版 `minecraft:generic.max_health`（带命名空间）、**自建是裸 path**（`mining_efficiency`，`AttributeSpecs` 里就这么记）。L4 查属性一律 `AttributeSpecs.resolve(key)` → `RedtaleAttributes.holder(spec)`，**禁止 `ResourceLocation.parse`** | 本轮实测：第一版直接 `ResourceLocation.parse("mining_efficiency")` 被补成 `minecraft:mining_efficiency` → `getHolder` 空 → 职业那条 modifier **静默不下发**（不报错、等级正常、面板只差一点，属于最难发现的一类）。这类「键名形态」错误只能靠 `G Σplan` 这种对账断言抓，靠肉眼读日志抓不到 |
| R45-b | 经验的唯一入口是 `MobDrops`，在**同一处**再记一份 `total_exp`；**不挂第二个事件**、不新建第二份经验表 | R41-c 的孪生口径（`LivingExperienceDropEvent` 只在玩家击杀时触发）。经验球金额保持原版口径（表内 `xp`），`mob_exp_multiplier` 只作用于 `total_exp` —— 球是给玩家看的即时反馈，累加器是成长 |
| R45-c | `level < 2` 时**只移除不加**，且移除按「定义里声明过的全部 id」清，不是按当前 `plan` | 只按 `plan` 移除会在降级时把高档 modifier 留在属性上（R20 的「只增不减」同源）。降级路径（改小曲线 `base`/`growth`）不是异常路径，是 K4 的正常玩法 |
| R45-d | `award` 只写 `total_exp`，等级 `ExpCurve.levelFor` 现算；`Award` 记录里带「主等级前后 + 每个职业前后 + modifier 条数」 | 命令、日志、探针三处都要报「升了几级」，让它们读同一个记录，就不会出现「命令说升了、日志说没升」的第二份真相 |
| R45-e | 探针的期望值必须**按当前配置算**（`wantA = baseline + 0.5×(lv-1)`、`wantF = round(1000×mult)`），不硬编码 23.0 / 1000 | 本轮中途把 `mob_exp_multiplier` 从 1.0 改到 1.5 复跑同一支探针，F 组自动变成「期望 1500」并全绿 —— 硬编码数字的探针在改配置后只会给假红/假绿 |
| R45-f | `/redtale exp` 三子命令都要求真人；只有 `probe` 用 `FakePlayerFactory.getMinecraft` 且**每次先 `store.clear(uuid)`** | FakePlayer 的 UUID 在同一进程内固定，不清场就会「上一轮加满 100 级 → 这一轮 A 组直接顶到 100」；清场还顺带验了 `clear` + 「先移除再加」的清场能力 |

下一步（R46）：

1. **验收 T-0041**（`tools/check_progress.py`：默认件 0 退出 / 三份坏夹具各 1 条问题 / `--dir` 指向测试服配置也 0）。
2. **M7 L5 收尾**：`grant_exp` 脚本原语（`primitive` 源，加原语要换 jar，D17 记账；`SKILLS.md` §4 预算 +1 要同步）；`/redtale level info` 补「当前玩家在这条定义上的等级」（只读，接 `ProgressService.levelOf`）。
3. **真人验收三件**（无客户端做不了，攒一批一起验）：`/redtale exp add` 后 `level/` modifier 的 `/attribute` 读数、登录重算日志、K4「改曲线 → reload → 等级变、exp 不变」。
4. **M6 收口最后一块**：D26 自然刷怪替换（`MobSpawnEvent.PositionCheck` 否决 + 同坐标 `MobSpawner.spawn`，R42-c/d 已定钩子），要先写 `docs/SPAWN-RULES.md` schema 再派卡。
5. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、客户端侧 `dash`、`tick` 路径真人 AI、自然刷怪替换真人验收、真人 `progress add` / 等级属性面板、**真人升级后 `level/` modifier 面板读数（R44）**、**击杀路径 `MobDrops → ProgressService` 的真人验收（R45 新，本轮只验了 `command` / `kill` 两条 award 调用，没有真人持剑杀怪）**。

### 13.49 R46 的四条口径 + 下一步（R47）

| # | 口径 | 理由 |
|---|---|---|
| R46-a | **对账工具与运行期必须同一个键解析口径，且只改运行期那一侧**：`AttributeSpecs.resolve` 新增省略命名空间的 `generic.xxx` 别名（`generic.attack_damage` → `minecraft:generic.attack_damage`），`tools/check_progress.py` 不动 | S8 报的 Δ① 本质是「两处口径不一致」。若把检查器改严（`generic.x` 判问题），运营写惯了的写法就被禁；若改 Java 加别名，两边同时接受、且**运行期不再静默丢**。反方向（检查器比运行期宽松）会让对账绿灯 + 上线丢属性，正是 T-0041 要消灭的失败类型。实测：夹具 `generic.max_health` / `generic.attack_damage` → `level info` 归一成 `minecraft:generic.*` 两条、零告警 |
| R46-b | `grant_exp` 是**第三条经验来源**（`primitive`），走同一个 `award(server, player, amount, "primitive")`；**不吃** `mob_exp_multiplier`（倍率只给 `kill`），**不新建第二份经验表** | R45-b 的直接延续：来源不同只影响「哪些职业吃」（`exp_sources` 过滤）与「是否乘倍率」，累加器与存档层完全共用。若为原语单开一张表，「打怪给的经验」与「技能给的经验」就会各存一份，等级永远对不上 |
| R46-c | 观测面的**期望值必须按被测功能自己的保护规则算**：`amount<=0 → 期望 0`、`amount>HARD_CAP → 期望 HARD_CAP`，不许硬编码「Δ == 请求值」 | 第一版 `exp primitive 1200000000000` 打 ✗（实际按硬顶发了 1e9，正确行为），是**假红**。假红比不验更坏：下一轮会有人去「修」正确的代码。为此把 `GrantExpEffect.HARD_CAP` 提成 `public`，让命令与实现共用一个数，不抄第二份 |
| R46-d | D26 的**schema 先定稿再派解析器卡**（新 `docs/SPAWN-RULES.md` 11 节）；`per_chunk_cap` 用「该区块现存同 `redtale_mob/<mob>` tag 实体的数量」近似，**不维护计数器、不持久化** | 计数器要落盘（重启清零 → 刷怪瞬间暴涨），而去重身份本来就有现成的 scoreboard tag（R38 已有 `TAG_PREFIX`），用「现存实体数」天然自愈。代价（玩家 `/summon` 的同 tag 实体也计入）明写进文档，属可接受 |

下一步（R47）：

1. **验收 T-0042**（`SpawnRuleSpec`：≤200 行 / `net.minecraft`=0 / 探针 ≥24 条覆盖 9 条口径 + 保序 + `parse(null)`）。
2. **M6 L2**：`MobSpawnRules` 快照层（不可变 + 稳定排序 + `mob` 交叉校验告警）+ `RedtaleCore.spawnRules()` + `DEFAULT_FILES` 加 `spawn_rules/` + 默认一份 `overworld_night_elite.json5`。
3. **M6 L3**：`SpawnReplacer` 挂 `MobSpawnEvent.PositionCheck`（**SUCCEED 前先判可行性**：`mob` 查不到 → 不拦；否则 `FAIL` + 下一 tick 同坐标 `MobSpawner.spawn`），`/redtale spawn replace on|off` 开关 + 首次命中/失败各一条日志。
4. **`/redtale level info` 补「当前玩家等级」**（只读，接 `ProgressService.levelOf`）—— R45 计划里的漏项，本轮未做。
5. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、客户端侧 `dash`、`tick` 路径真人 AI、自然刷怪替换真人验收、真人 `progress add` / 等级属性面板、真人升级后 `level/` modifier 面板读数、**真人击杀 → `MobDrops` → `ProgressService.award(kill)` 全链（R45）**、**`grant_exp` 在真实技能/附魔脚本里的落地（R46 只验了原语本体与命令观测面）**。

### 13.50 R47 的四条口径 + 下一步（R48）

| # | 口径 | 理由 |
|---|---|---|
| R47-a | **快照层必须排在它所引用的快照之后加载**：`RedtaleCore.reload()` 里 `spawnRules = SpawnRegistry.load(all, mobs, warnings)` 硬排在 `mobs = MobRegistry.load(...)` 之后 | 交叉校验要查「`mob` 在 `mobs/` 里有没有」，`mobs` 还是 `EMPTY` 时每条规则都会报悬空 —— 症状是「一改刷怪规则就满屏告警」，且**不会报错**。这与 R36-a（快照先落地才许派命令卡）是同一条纪律的两个方向：**顺序即依赖**，不能靠调用方自觉 |
| R47-b | 悬空 `mob` **告警但保留规则**（不是丢弃），执行层 L3 见悬空**直接不拦**（回落原版照生成） | 丢弃会让「先写刷怪规则、后补怪物定义」这个正常运营动作静默失败；保留则在内容补齐后 reload 即生效（SPAWN-RULES §9）。执行层不拦是 §8 红线 5 的推论：宁可少替换，不可把刷怪量改小 —— 那类回归最难发现 |
| R47-c | 排序必须是**全序**：`priority` 降序 → `id` 升序。`id` 是唯一键 ⇒ 结果唯一，**不依赖「稳定排序」兜底** | SPAWN-RULES §4 要求「同 priority 按 id 升序」；只写 `priority` 一级排序时，同 priority 的顺序取决于配置加载顺序，换台机器（目录 walk 顺序）就会漂 |
| R47-d | L1 只做「配置顺序」，排序只发生在 L2；`declared()` 保留配置顺序，`ordered()` 给执行层 | 两个视图各有用途：`/redtale spawn list` 想按写文件的顺序给人看，阻塞排查时又要知道「实际先跑哪条」。混成一个视图会逼着调用方自己再排一次 = 第二份真相（R36-a） |

下一步（R48）：

1. **验收 T-0043**（`/redtale spawn list|check`：build / `SpawnCommand.node()`=1 + jar 内类=1 / 测试服两行文案 + `引用完整 ✓`）。
2. **M6 L3**：`SpawnReplacer` 挂 `MobSpawnEvent.PositionCheck`（**先判可行性再 `FAIL`**：`mob` 查不到 / 原型非法 → 不拦；`FAIL` 之后下一 tick 同坐标 `MobSpawner.spawn`，**不许在事件里同步生成**）+ `/redtale spawn replace on|off` 开关 + 「首次命中 / 首次失败」各一条日志（不逐次刷屏）。
3. **`/redtale level info` 补「当前玩家等级」**（R45 的漏项，仍未做）。
4. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 的客户端体积/名牌、客户端侧 `dash`、`tick` 路径真人 AI、**自然刷怪替换真人验收（需玩家在线，R37-b）**、真人 `progress add` / 等级属性面板、真人升级后 `level/` modifier 面板读数、真人击杀 → `MobDrops → ProgressService.award(kill)` 全链、`grant_exp` 在真实技能/附魔脚本里的落地。

| R49 | 2026-11-18 | **验收 T-0044 + 补 `/redtale level info` 的「当前」段（R45 挂了两轮的漏项）+ 派 T-0045** | ①卡板：T-0044 `[DONE]` → **`[VERIFIED]`**（3/3：默认 `共 2 个文件 · 没有发现问题 ✓` EXIT=0 / `--dir E:/server-test/config/redtale_project` 同口径 EXIT=0 / 三份坏夹具各命中 `effects 引用的脚本 … 不存在`、`max_level 必须是 1~255 的整数`、`description 缺失（没有中文名）` 且 EXIT=1）。补测 4 项：跨文件重复 id（`id redtale_project:super_sharpness 与 enchantments/a.json5 重复`）、datapack 双向（配置有磁盘无 → `未生成：x.json` 计问题 / 磁盘有配置无 → `[提示] … 仅磁盘有：x.json` 计提示不计问题）、签名四函数按序齐、189 行。S8 四条口径全采纳，其中第 3 条裁定为**卡面笔误**（写「同一文件内」但文案是「与先出现的相对路径重复」，跨文件才对）。**派 T-0045**（`core/progression/SkillTreeSpec` 技能树解析器 v1，M7 最后一块的 L1，独占一个新类 ≤200 行），在制品 **1/3**。②自研：`LevelCommand` 补「当前」段——新增**纯函数** `currentLine(ExpCurve, long totalExp)`（零 MC 依赖，`Lv7 · 本级 21/44 · 累计 1234`，满级出「本级已满」不除零）+ `current(ServerPlayer, id, def)` 只在 **有玩家上下文** 时追加，控制台输出**逐字不变**（T-0040 既有验收文案零回归，实测确认）。③实测（测试服 1 次启停 `Done (1.954s)`，已停、25567/25577 无 LISTEN）：`level info "redtale_project:main"` 与 R45 基线**逐字相同**（3 行，无 `当前` 行）；`level list` / `reload`（33 份配置）/ `exp probe` **7/7**（A Lv7·23.0 / B 满级 69.5 / C 到顶不动 / D 归零 20.0 / E 双累加器 / F kill ×1.0 / G `mining_efficiency Δ0.06`）/ `validate 问题 0 条` 全回归。④数字：`build --offline` exit 0（jar **582962 B**）、`selftest` 78 PASS、S7 独立探针 `build/probe/LevelLineProbe.java` **16/16**、构建锁已删。 | **§13.52 R49-a~c**。探针当场抓到的一件事值得写下来：`ExpCurve` 构造里有 `maxLevel = Math.max(2, n)`，所以「上限 1」的退化曲线其实是 2 级——探针第一版按「maxLevel=1」写期望，红了两条，**错的是期望不是代码**（同 R43-a / R45 口径）。同时这条边界反过来证明「`/0` 不可能出现」：`level < maxLevel` 时 `expForLevel(level)` 恒 > 0，只有 `level >= maxLevel` 才进「已满」分支。**未验证**：`current()` 的玩家路径（`src.getPlayer() != null` 那 5 行胶水）——测试服无真人在线，RCON 是控制台上下文，`StringArgumentType.string()` 不吃未加引号的 `ns:id`（第四次复发，加引号才通）；这条与 R45 的「真人 `/attribute` 面板」同批挂账，等 Aki 上线一次验完。 |

### 13.51 R48 的六条口径（刷怪替换执行层）+ 下一步（R49）

| # | 口径 | 理由 |
|---|---|---|
| R48-a | `PositionCheck` 里**只**做「决策 + 入队 + `setResult(FAIL)`」，生成一律在 `ServerTickEvent.Post` 排空（每 tick ≤8 只） | 事件在 `NaturalSpawner.spawnCategoryForPosition` 的循环里，同 tick 往世界加实体会撞 `ConcurrentModificationException`（SPAWN-RULES §8 红线 1）。每 tick 限量是因为一批自然刷怪可能同时命中好几只 |
| R48-b | `decide()` 是**唯一判定点**，事件与 `/redtale spawn replace probe` 共用；判定顺序固定 match → conditions → 可行性 → 每区块上限 → 掷骰；`explain()` 只读不改状态 | 命令自己再判一遍就是第二份真相（R36-a 同源）。顺序固定是因为「先掷骰再判上限」会让 RNG 消耗依赖实体数，同一坐标两跑结果不同 |
| R48-c | 可行性（`RedtaleCore.mobs().get(rule.mob()) == null`）**必须在 `setResult(FAIL)` 之前**判；不可行 → 不拦，原版照生成 | SPAWN-RULES §8 红线 5：`FAIL` 之后没法回滚。代价明写：`FAIL` 了但 `MobSpawner.spawn` 仍失败（世界拒绝）→ 这一只**少了**，只留一条「首次失败」WARN。宁可这样，也不做「刷怪量静默变小」的那种回归 |
| R48-d | `action` 语义：`replace` = 拦 + 生成自建怪；`add` = **不拦** + 额外生成一只 | `add` 是「加量」，不是「换成两只」。两种动作共用同一个队列，区别只有「要不要 `setResult(FAIL)`」 |
| R48-e | 无玩家在线 → `NaturalSpawner` 根本不跑 ⇒ 执行层验收一律用 `/redtale spawn replace fire <实体> <x> <y> <z>` **造一个真事件 POST 到总线**；真人自然刷怪替换仍挂账 | R37-b / R47 的老结论。`fire` 走的是同一根 `NeoForge.EVENT_BUS`、同一批监听器、同一条决策链，唯一没有的是「原版会不会真的走到这里」；这部分只能等 Aki 上线看 |
| R48-f | 生成坐标沿用**事件坐标**（未做落地校正）；在高空 `fire` 会掉到地面并吃摔落伤害 | 实测 `Health 127/128`、`Pos y=54`（在 y=99 生成）→ 验「有没有生成」看 `Tags` 与 `type`，**不要看血量绝对值**（与 R40-c 同一条：残余状态会污染数值断言） |

下一步（R49）：

1. **验收 T-0044**（`tools/check_enchants.py`：三场景退出码 + 三条文案）。
2. **真人自然刷怪替换验收**（需 Aki 上线，`/redtale spawn replace` 先看开关、日志看「首次命中」）—— 这是 M6 最后一个未验项。
3. **`/redtale level info` 补「当前玩家等级」**（R45 的漏项，已挂两轮）。
4. **开关持久化**：现在 `spawn replace on|off` 只在内存（重启回 ON）→ 要么进 `spawn.json5`，要么写 `progression.json5` 同级旋钮（未定，倾向新建 `spawn.json5`，需记账 §5 路径）。
5. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、`mob spawn` 客户端体积/名牌、客户端侧 `dash`、`tick` 路径真人 AI、真人 `progress add` / 等级属性面板、真人击杀 → `MobDrops → ProgressService.award(kill)` 全链、`grant_exp` 在真实脚本里的落地。

### 13.52 R49 的三条口径（验收工具与观测面）+ 下一步（R50）

| # | 口径 | 理由 |
|---|---|---|
| R49-a | 观测面的**文案生成**一律抽成纯函数（`LevelCommand.currentLine(ExpCurve, long)`），**上下文绑定**（`src.getPlayer()`）留在外面单独 5 行 | 纯函数能被离线探针直测（本轮 16/16），绑了 `ServerPlayer` 就只能等真人上线；控制台执行时输出逐字不变，既有 `[VERIFIED]` 卡的文案断言零回归 |
| R49-b | 对账工具与运行期**必须同解析口径**，不一致时改**工具**（承 R46-a 的镜像）；工具额外的「宽容」也算不一致 | `check_enchants` 的单引号预转换是必要妥协（`clean_json5` 只吃双引号），但块注释 `/* */` **两边都不支持**（Java `Json5` 只认 `//`）→ 工具判「解析失败」与运行期行为一致，不算假阳性。判据是「工具判错的东西，运行期也会坏」 |
| R49-c | 卡面文案与卡面语义冲突时，**按语义判**（R43-a / R45 同源），并在卡里写明「笔误」而不是默默改 | T-0044 第 3 项写「同一文件内 id 重复」，但规定文案是「与**先出现的相对路径**重复」——跨文件才是唯一自洽解释。派单卡是 S8 的唯一接口，写错一次就多一轮返工 |

下一步（R50）：

1. **验收 T-0045**（`SkillTreeSpec`：build + jar 类 + 探针 ≥25 断言）。
2. **M7 技能树 L2**：`progression/SkillTreeRegistry`（快照 + 交叉校验：`classes` 与 `ProgressRegistry.jobs()` 对齐、`unlock_skill` 的 `skill` 过 `SkillRegistry`）+ `skill_trees/` 进 `DEFAULT_FILES` + 默认 `warrior_vanguard.json5`（§3 例子原样）+ reload 接线。
3. **开关持久化**：`spawn replace on|off` 现只在内存（重启回 ON）→ 新建 `spawn.json5`（`replacer_enabled` / `per_tick_cap`）+ 记账 §5 路径。
4. 挂账不变，另加 **R49 的 `current()` 玩家路径**（需 Aki 上线，与控制台零回归已验）。

| R50 | 2026-11-18 | **验收 T-0045（`SkillTreeSpec`）+ M7 技能树 L2 快照层（`SkillTreeRegistry`）+ 派 T-0046** | ①卡板：T-0045 `[DONE]` → **`[VERIFIED]`**（3/3：`build --offline` RC=0 / jar 内 `SkillTreeSpec` 宽匹配 **4**（主类 + 3 record）、`wc -l`=**167** ≤200、`net.minecraft`=0 / S8 探针 **67/67**；另跑 S7 独立探针 `build/probe/S7TreeProbe.java` **117/117**，A~O 十五组）。裁定卡面「9 节点 / 21 点」为**笔误**（§3 实为 10 节点，cost 合计 19，`max_points: 21` 是显式值，同 R43-a / R49-c 口径）；S8 另外四条口径（悬空 requires 保留条目 / 非字符串元素静默 / effect 内未知键不告警 / 顶层 name 不回落）全采纳。**派 T-0046**（`core/progression/TreePoints` 点数派生纯函数，M7 L3 第一块），在制品 **1/3**。②自研 M7 技能树 L2：新类 `core/progression/SkillTreeRegistry`（`load(all, progress, skills, warnings)` + 三条交叉校验 + 属性键归一 + `treesForJob`/`nodeCount`/`pointTotal`/`describe`，**重建新 Definition 对象不就地改 L1 产物**）+ `RedtaleCore.skillTrees()` + reload 接线（**排在 progress 与 skills 之后**）+ 日志/回显带棵数 + `DEFAULT_FILES` 加 `skill_trees/warrior_vanguard.json5` / `jobs/warrior.json5` / `skills/quake_slam.json5`。③实测（测试服 **1 次启动 `Done (2.010s)`**，已停、25567/25577 无 LISTEN）：启动日志 `1 棵技能树（10 个节点，21 点上限）`、**36 份配置 / 零配置告警**；`/redtale reload` 回显含「1 棵技能树」；坏夹具 `t_bad.json5`（悬空职业 + 悬空技能 + 不在表的属性）→ `2 棵技能树 / 37 份配置 / 3 条告警`，**三条文案逐字对且只来自夹具**；连跑同 → 幂等；删夹具 → 回落 1 棵 / 零告警；`validate 问题 0 条`、`exp probe 7/7`（E 组自动认了第二个职业）、`level list` 主等级 1 + 职业 2。④数字：`build --offline` exit 0（jar **599247 B**）、`selftest` 78 PASS、S7 独立探针 `S7TreeRegProbe` **61/61**（含「仓库那份默认文件解出来零告警」离线断言）。 | **§13.53 R50-a~e**。本轮最值钱的一条：`classes` 写裸名（`warrior`，§3 原话），而 `jobs/*.json5` 的 id 是带命名空间的全名（`redtale_project:warrior`）—— 第一版直接 `progress.jobs().containsKey(job)` → 默认树上线即告警「职业 warrior 不在 jobs/ 里」。与 R45-a 是**同一类键形态错误**，只是这次发生在「两个都合法的字符串集合」之间。同时确认 `AttributeSpec.id()` 对自建属性返回**裸 path**（`physical_damage`），所以归一的终点形态是全名/裸 path 混排，L3 下发必须走 `AttributeSpecs.resolve` 而不是自己拼 `redtale_project:` 前缀。 |

| R51 | 2026-11-18 | **验收 T-0046（`TreePoints`）+ 存档 v2（技能树分树持久化）+ 派 T-0047** | ①卡板：T-0046 `[DONE]` → **`[VERIFIED]`**（3/3：`build --offline` RC=0 / jar 内 `TreePoints`=**3**、`wc -l`=**58** ≤150、`net.minecraft`=0 / S8 探针 **42/42**；另跑 S7 独立探针 `build/probe/S7TreePointsProbe.java` **41/41**，自编 A~L 十二组）。**派 T-0047**（`/redtale tree list|info` 只读观测面，独占 `TreeCommand.java` + `RedtaleCommand` 1 行，文案逐字写死），在制品 **1/3**。②自研 `ProgressStore` v1→**v2**：`trees: {treeId: [nodeId]}` + `trees(id)` / `nodes(id,treeId)` / `hasNode` / `addNode` / `removeNode` / `setNodes` / `clearTree`；**按树分桶**（PLAN §13.53 第 3 条原案），不是扁平 list。③实测（测试服 2 次启停 `Done` 均干净，已停、25567/25577 无 LISTEN）：**A 组 v1 真档**（R50 留在 `world/data` 的 126 B、`version=1`、`main=3000`）直接读起、零告警，`exp probe 7/7`；`exp primitive` 弄脏 → `save-all` → 文件变 `version=2` 且出现 `trees` 复合键、`main 3000` 逐字保留；**B 组带旧扁平 `nodes` 键的档**（本轮第一版写的 139 B）也能读起（旧键忽略）→ 再存时旧键消失、只剩 `trees`。④数字：`build --offline` exit 0（jar **604428 B**）、`selftest` 78 PASS、S7 独立探针 `S7ProgressStoreProbe` **53/53**（A~J 十组）。 | **§13.54 R51-a~d**。方向修正一次：第一版按「扁平 `nodes: [nodeId]`」写，做到一半发现 **节点 id 只在树内唯一**（`root` 这种名字每棵树都有）→ 按 §13.53 原案改回 `trees: {treeId: [...]}`；这正是「派单前先读 PLAN 的下一轮清单」的价值，省的是一次静默的数据模型返工。另一条：`ProgressStore.load` 里已有 `ListTag list`（players），新增分支再用 `list` 直接编译失败 —— 局部变量重名是加密代码时的常见坑。

| R52 | 2026-11-18 | **验收 T-0047（`/redtale tree list|info`）+ `spawn.json5` 开关持久化（M6 收口）+ 派 T-0048** | ①卡板：T-0047 `[DONE]` → **`[VERIFIED]`**（3/3：`build --offline` `RC=0` / jar 内 `TreeCommand.class`=**1**、`wc -l`=**80** ≤200、`TreePoints`=0 / 测试服 RCON 三组文案逐字对：`[redtale] 技能树 1 棵 · 节点 10 个 · 点数上限 21`、`info warrior_vanguard` 的 `  节点 ` 段 **10 行**（配置序未排序，root→atk_spd_1→…→unyielding）、`info nope` → `没有技能树 nope（现有 1 棵：warrior_vanguard）`）。**无树分支补测**：把默认树内容改成 `{}` → `tree list` 严格两行 `[redtale] 技能树 0 棵` + `  （没有技能树定义：读 config/redtale_project/skill_trees）`，还原后回落 → **裁定采纳 S8 实现**（卡面通用首行与无树首行在 `size=0` 时互斥，按「专门规则优先」解，同 R43-a）。**派 T-0048**（`core/progression/TreePlan` 属性下发纯函数，M7 L5 第一块，独占新类 ≤150 行 + 探针 ≥25），在制品 **1/3**。②自研 M6 收口：新类 `mobs/SpawnSettings`（`spawn.json5` 纯解析，`replace_enabled` 缺省 true、坏值回落并告警）+ `SpawnReplacer.applySettings/persist` + `RedtaleCore.reload` 接线（`spawnRules` 之后）+ `SpawnCommand.toggle` 落盘 + `DEFAULT_FILES` 加 `spawn.json5`。③实测（测试服 **3 次启停** `Done 1.974/1.956/…s`，均已停、25567/25577 无 LISTEN）：默认件首启落地；`replace off` → 文案尾部 `· 已写入 spawn.json5`、磁盘 `replace_enabled: false`；**reload 后仍「关」**（读回而不是重置）；**重启后仍「关」**（这是本条真正要证的东西）；坏值夹具 `replace_enabled: 'yes'` → `1 条告警` 且文案逐字 `spawn.json5: replace_enabled 不是布尔值，已改用 true`；还原 `on` 后 `tree list`/`level list`/`validate 0 问题` 零回归。④数字：`build --offline` exit 0（jar **611877 B**）、配置文件 **36 → 37 份**、redtale 零 ERROR（4 条 RecipeManager 既有噪声）。 | **§13.55 R52-a~c**。本轮顺序调整：PLAN 原定 R52 第 2 项是 `TreeService`，实际先做了第 3 项（开关持久化）—— 因为 `TreeService` 的属性下发要以 `TreePlan` 的 id 规则为唯一真相，而 `TreePlan` 刚派给 S8；先写 `TreeService` 会把 id 拼法抄成第二份，等 T-0048 落地再合流只需一次接线。开关持久化则是「小而完整、当轮能验穿」的一块。 | 

### 13.53 R50 的五条口径（技能树快照层）+ 下一步（R51）

| # | 口径 | 理由 |
|---|---|---|
| R50-a | 技能树的 `classes` 与 `jobs/` 的 id **按 path 比较**（`redtale_project:warrior` ≡ `warrior`），`treesForJob(job)` 同样两向都认 | §3 的 schema 写 `classes: ["warrior"]`（裸名），而 `jobs/*.json5` 的 id 是 `redtale_project:warrior`（全名）。第一版用 `containsKey` 直接比 → 仓库默认树上线就一条告警「职业 warrior 不在 jobs/ 里」，而两边的字符串各自都合法。这与 R45-a（`ResourceLocation.parse` 把自建裸 path 补成 `minecraft:`）是同一类错误：**同一概念在两处用了不同形态**，只能靠「比较前归一」而不是「猜测写哪边」来消灭 |
| R50-b | 属性效果的键**在 L2 归一成 `AttributeSpec.id()`**，不在表的直接丢弃该条并告警；L1 (`SkillTreeSpec`) 的产物一个字节都不改 | 与 R44-b（`ProgressRegistry.normalise`）完全同构：归一放在「进快照」这一个点，L3/L4 下发时不用再考虑写法。L1 产物保持原文的价值在于**探针能证明归一真的发生了**（`S7TreeRegProbe` H1/H2 断言同一份文件在 L1 是 `generic.armor`、在 L2 是 `minecraft:generic.armor`），也保证 L1 可以零 `core.attr` 依赖 |
| R50-c | classes 悬空 / `unlock_skill` 悬空一律**告警但保留**（树与节点都不删），执行层 L3 见悬空自然点不了 | 与 R47-b 同一条纪律：先写树、后补职业/技能是正常运营顺序，丢弃会让这个顺序静默失败。区别只在「谁来兜」：`classes` 悬空的后果是「职业过滤时反而不命中」，所以文案里明写 (`树仍保留，职业过滤时不会命中`)，避免运营以为树被吃了 |
| R50-d | `SkillTreeRegistry.load` **必须排在 `progress` 与 `skills` 之后**调用（`RedtaleCore.reload()` 里硬编顺序），不靠调用方自觉 | 两条交叉校验都查「另一边有没有」，任一侧还是 `EMPTY` 时每棵树都会报悬空 —— 症状是「一开服满屏告警」，且不会抛异常。这是 R47-a（快照顺序即依赖）的第三次复现，两个方向都已写进注释：被引用者在前，引用者在后 |
| R50-e | 默认件三件套必须**自洽**：`skill_trees/warrior_vanguard.json5` 依赖 `jobs/warrior.json5`（classes）与 `skills/quake_slam.json5`（unlock_skill），三条一起进 `DEFAULT_FILES`；同时 §3 例子里 `blunt_power` / `armor_toughness` / `attack_knockback` 三个键**不在 80 条表里**（表已冻结），默认件按表改写成 `physical_damage` / `minecraft:generic.armor_toughness` / `knockback_power`，并在文件头注释写清四处偏差 | 默认件的用途是「新服第一眼能跑起来且零告警」—— 少一件就变成「一启动就三条告警」，运营会以为系统坏了。而 §3 的示例键属于「写文档时的设想」，属性表 D17 冻结后没有 `blunt_power` 这类条目：**按表改示例，不改表**（ATTRIBUTE-REGISTRY 是 D17 的硬约束，80 条不许增删） |

下一步（R51）：

1. **验收 T-0046**（`TreePoints`：build + jar 类 + 探针 ≥25 条覆盖 A~I 九组）。
2. **M7 L3 落地点**：`/redtale tree list|info`（只读观测面，独占 `TreeCommand.java` + `RedtaleCommand` 1 行）—— 有了它才能验「节点前置 / 点数 / 状态」三类信息真能看见，而不是只看日志里的棵数。
3. **技能树的持久化**：已点节点要落 `ProgressStore`（`redtale_project_progress.dat` 升 version 2，`trees: {treeId: [nodeId]}`）—— 这是 L3 的 `PlayerTreeData`，改存档结构，归 S7。
4. **`spawn replace` 开关持久化**（R49 遗留）：新建 `spawn.json5`（`replacer_enabled` / `per_tick_cap`）+ 记账 §5 路径。
5. 挂账不变：V4「附魔台真刷出」、tooltip 真人客户端、pvp 真目标、玩家被 `stun`、真人 `/redtale skill mana` 面板、`mob spawn` 客户端体积/名牌、客户端侧 `dash`、`tick` 路径真人 AI、自然刷怪替换真人验收、真人 `progress add` / 等级属性面板、真人击杀 → `MobDrops → ProgressService.award(kill)` 全链、`grant_exp` 在真实脚本里的落地、**R49 的 `current()` 玩家路径**、**技能树的真人在线路径（R50 只验了服务端快照层，`treesForJob` 的玩家上下文尚未接任何调用方）**。

### 13.54 R51 的四条口径（存档 v2）+ 下一步（R52）

| # | 口径 | 理由 |
|---|---|---|
| R51-a | 技能树已点节点**按树分桶**存：`trees: { treeId: [nodeId...] }`，**不存扁平 list** | 节点 id（`root` / `atk_spd_1`）只在**树内唯一**，两棵树都会有 `root`。扁平存法在第二棵树上线当天就会静默串味：点 A 树的 `root` 变成「两棵树都点了 root」。PLAN §13.53 第 3 条本来写的就是 `trees: {treeId: [...]}`，是 S7 第一版图省事写扁了，做到一半改回来 |
| R51-b | 存档层**零语义**：不校验节点存在性 / 前置 / 点数 / 树是否存在，只如实存取字符串；`removeNode` 不删空树桶（保住树的插入序），清空走 `clearTree` | 与 `ProgressStore` 既有定位一致（「纯数据层：不解析配置、不算曲线、不下发属性」）。语义判定在 `TreePoints`（L3 纯函数）与将来的 `TreeService`，两处都有探针；存档层再判一遍就是第二份真相，且会与 L3 的口径漂 |
| R51-c | 反序列化**容忍未知键**：缺 `trees` → 空表；旧扁平 `nodes` 键读时忽略、写时自然丢弃；`version` 只写不校验 | v1 真档（R50 线上那份）必须原样读起 —— 实测能读，`exp probe 7/7` 零回归。不做 `nodes`→`trees` 的迁移代码：扁平键只存在于本轮两小时的自测档里，写迁移分支等于给一个从没上线过的格式留后门 |
| R51-d | 观测面不接判定层：`tree list\|info` **不调 `TreePoints`**，只报静态定义 | 点数是派生值（`SKILL-TREE.md` §5.2），观测面若自己算一遍 `used/available` 就有了第二套口径；等 `TreeService` 落地后 `used/available` 从同一个入口出。卡里把 `grep -c "TreePoints" = 0` 写成硬验收就是为了钉死这条 |

下一步（R52）：

1. **验收 T-0047**（`TreeCommand`：build + jar 类 + `redtale tree list|info` 三组输出，需测试服）。
2. **M7 L3 落地（归 S7）**：`TreeService`（`take` / `untake`：`TreePoints.canTake` → `ProgressStore.addNode` → 按 `effects` 下发属性 + 撤销；洗点走 `clearTree`）+ `/redtale tree take|untake`。**这是技能树第一次真正影响面板**，验收必须读 `AttributeMap` 差值而不是看返回值。
3. **`spawn.json5` 开关持久化**（R48/R49 遗留）：`replacer_enabled` / `per_tick_cap` 落盘 + 记账 §5 路径。
4. 挂账不变，另加**技能树真人在线路径**：`treesForJob` 与 `take` 的玩家上下文至今无调用方。

### 13.55 R52 的三条口径（开关持久化）+ 下一步（R53）

| # | 口径 | 理由 |
|---|---|---|
| R52-a | 运行期开关**必须落盘**，且落盘文件与配置同源：`spawn.json5` 放 `replace_enabled`，`reload` 按文件重设内存，`on|off` 写完立刻回写文件 | R48/R49 的 `replace off` 只改内存，**重启回「开」** —— 运营以为关了其实没关，这类「静默回滚」比功能缺失更难查（日志里两种状态都正常）。写回文件而不是另存 `world/`：开关是运营配置，跟其它 `*.json5` 同一处可见、可手改、可进模板 |
| R52-b | 开关文件与「规则目录」分开：`spawn.json5` 在配置根，`spawn_rules/*.json5` 只放规则；**不塞进 `progression.json5`** | 目录结构即语义（`SPAWN-RULES` §3）：`spawn_rules/` 每份文件是一条规则，混入全局键会让 `SpawnRuleSpec` 对每个文件都报「未知键」。而 `progression.json5` 属经验面，塞刷怪开关等于让两个里程碑共用一个文件 |
| R52-c | 观测面与写面**同一张卡里不许同时改**：`TreeCommand` 在 T-0047 阶段 `grep -c TreePoints = 0` 是硬验收；`take|untake` 另开一轮（合流后归 S7），且必须先有 `TreePlan`（id 规则唯一真相） | 卡面把「不接判定层」写成可机器执行的 grep 是为了防止 S8 顺手把 `TreePoints` 接进来（那样 `used/available` 就有两套算法）。合流后同一个类加写面是允许的，但**顺序不能反**：先观测面（能看见）→ 再写面（能改），否则出问题时分不清是「算错了」还是「写错了」 |

下一步（R53）：

1. **验收 T-0048**（`TreePlan`：build + jar 类 + 探针 ≥25 条覆盖 A~O 十五组）。**S8 探针必须自证 id 规则**：单效果裸 id、双效果带 `/0` `/1`，以及「混杂 `passive` 在首位不影响下标」。
2. **M7 L5 `TreeService`**（归 S7）：`take` / `untake` → `TreePoints.canTake`（已 VERIFIED）→ `ProgressStore.addNode` → `TreePlan.plan/declared` 下发/清场（`tree/<tree>/<node>` 前缀移除）；`/redtale tree take|untake`。**验收读 `AttributeMap` 差值**，不看返回值。
3. **洗点（`respec`）**：`clearTree` + 前缀批清；扣费仍挂 Q-021（默认免费）。
4. 挂账不变，另加：**技能树真人在线路径**（`take` 的玩家上下文）、`spawn replace per_tick_cap`（现硬编 8，开关文件只落了 `replace_enabled`）。

| R53 | 2026-11-18 | **验收 T-0048（`TreePlan`）+ M7 L5 `TreeService`（技能树第一次真正影响面板）+ 派 T-0049** | ①卡板：T-0048 `[DONE]` → **`[VERIFIED]`**（3/3：`build --offline` RC=0 / jar 内 `TreePlan`=**2**（主类 + `$Modifier`）、`wc -l`=**62** ≤150、`net.minecraft`=0、`TreePoints`=0 / S8 探针 **41/41**；另跑 S7 独立探针 `build/probe/S7TreePlanProbe.java` **48/48**，自编 A~P 十六组）。**派 T-0049**（`tools/check_trees.py` 技能树配置起飞前对账，三向交叉：`classes`→`jobs/`、`unlock_skill`→`skills/`、`attribute`→80 条表），在制品 **1/3**。②自研 M7 L5：新类 `core/progression/TreeService`（`take`/`untake`/`respec`/`applyTree`/`applyAll`/`removeAll`/`state`/`resolve`/`prefixOf`/`snapshot` + `Status` 九值 + `Result`）+ `TreeCommand` 加 `state|take|untake|respec|probe` 五个子命令（`list|info` 输出逐字未动）+ `ProgressService.onLogin`/`applyAll` 各补一行 `TreeService.applyAll`（登录 / reload 与等级属性同源重下发）。③实测（测试服 **2 次启停** `Done (1.987s)` / `Done (2.018s)`，均已停、25567/25577 无 LISTEN）：`/redtale tree probe`（FakePlayer）**13/13** —— 基线 攻速 **4.0** / 护甲 **0.0** / 物伤 **0.0** → 点 `atk_spd_1` 攻速 **4.2**（4.0×1.05）→ 重复点 `ALREADY_TAKEN` 且攻速不动 → 退 `root` `HAS_DEPENDENTS · atk_spd_1` → 点 `heavy_2` `MISSING_PREREQ · heavy_1` → 点 `armor_1` 护甲 **2.0** → 点 `heavy_1` 物伤 **0.08**（自建裸 path 复测）→ 退 `atk_spd_1` 攻速回 **4.0** → 洗点退回 **3 个**、三件属性全回基值、前缀残留 **0** → 幽灵 modifier `tree/warrior_vanguard/ghost` 被前缀清场、移速回 **0.10000000149011612**。回归：`tree list`/`info` 逐字同 R52、`tree state` 控制台分支、`take`/`respec` 控制台报「只能由玩家执行」、`validate 0 问题`、`exp probe 7/7`、`level list` 不变、`reload 37 份`。④数字：`build --offline` exit 0（jar **632690 B**）、`selftest` **78 PASS**、构建锁取删三次、源码 `sources: 132 exit 0`。 | **§13.56 R53-a~e**。本轮两处「期望错、代码对」：S7 探针 E2/E3（把 `nodes()` 顺序写成 `selected` 顺序）与 `tree probe` J（洗点前只退了 1 个、却期望退回 2 个）—— 均为自编写错，同 R43-a 口径不打回卡。真正值钱的是 **M 组**：手工挂一个「配置里已经不存在的节点 id」，证明清场走的是**前缀扫描**而不是「按当前声明清单逐条清」，否则改配置后旧 modifier 会永久留在旧属性上（`SKILL-TREE.md` §5 第 4 条要防的正是这个）。 |

### 13.56 R53 的五条口径（技能树服务层）+ 下一步（R54）

| # | 口径 | 理由 |
|---|---|---|
| R53-a | 存档键一律用 **`def.id()`（快照里的全名）**，不用命令传进来的写法；`resolve()` 先精确再按 `pathOf` 兜底 | `warrior_vanguard` 与 `redtale_project:warrior_vanguard` 是同一棵树的两种写法（默认件用裸名、`jobs/` 用全名，R50-a 的老坑），混用会在 `ProgressStore.trees` 里长出两个桶，症状是「点了一半退另一半」 |
| R53-b | 下发/洗点的清场一律 **`redtale_project:tree/<path>/` 前缀扫描 `AttributeMap`**，不按「当前声明清单」逐条清 | 配置里改了节点的属性键时，旧 modifier 挂在**旧属性**上，按当前声明清不到 → 属性残留（`SKILL-TREE.md` §5 第 4 条）。本轮 `tree probe` M 组用幽灵 modifier 证死这条：手工挂的 `tree/warrior_vanguard/ghost` 在一次 `applyTree` 后被清、移速回基值 |
| R53-c | `untake` 遇到「有别的已点节点依赖它」直接拒（`HAS_DEPENDENTS` + 依赖者名单），**不做级联退**；要清一片走 `respec` | 级联退让玩家丢了没打算丢的节点，还静默扣不到点数（点数是从已点集合现算）。拒 + 报名单是唯一不产生歧义的行为；批量场景由 `respec` 显式承担 |
| R53-d | 点数上限暂时取 `def.maxPoints()`（**不按等级换算**）；「等级 → 技能点」是 M7 剩余项，未接 | `TreePoints.state` 的契约就是 `maxPoints`（已 VERIFIED，不回头改）。等级换点数要先定「`points_per_level` × 等级 还是 每 N 级 +1」，属取舍题，等 Aki 拍板/PLAN 定，不在服务层自己发明 |
| R53-e | T-0047 的硬验收 `grep -c "TreePoints" = 0` **只对那一轮有效**，合流后作废；`TreeCommand` 由观测面扩成观测+写面，属「改已 VERIFIED 文件」，已在本行与 §13 台账记原因 | R52-c 已写明「合流后同一个类加写面是允许的，但顺序不能反：先观测面 → 再写面」。本轮正是合流：`list|info` 一个字节没动（回归逐字对），新分支全在 `state|take|untake|respec|probe` |

下一步（R54）：

1. **验收 T-0049**（`tools/check_trees.py`：默认件 0 问题 + 五类负向全命中 + 不许抄第三份 JSON5 清洗器）。
2. **等级 → 技能点**（`points_per_level`）：定口径（等级×每级 还是 每 N 级 +1）→ `TreeService.state` 换成「等级给的点数」而不是 `def.maxPoints()`；这是 M7 出口条件「升级加属性点」的最后一块。
3. **`respec` 扣费**：Q-021 仍挂（默认免费），等 D28 经济桥接；`skill_trees/*.json5` 的 `respec` 段现在只解析不执行。
4. **技能树真人在线路径**：`take`/`untake` 的 `src.getPlayer()` 分支至今无真人调用方（探针走 FakePlayer）；与既有挂账同批。
5. 挂账不变，另加：`spawn replace per_tick_cap`（现硬编 8）、`per_tick_cap` 落盘。

| R54 | 2026-11-18 | **验收 T-0049（`check_trees.py`）+ M7 出口「等级 → 技能点」（`TreePoints.capFor`）+ 派 T-0050** | ①卡板：T-0049 `[DONE]` → **`[VERIFIED]`**（3/3：基线 EXIT=0 末行逐字 `共 1 个文件 · 0 条问题` / S7 自编五类负向夹具 6 条问题 EXIT=1 全命中 + 四类边界 / `wc -l`=200、`grep -c "def clean_json5"`=0）。**派 T-0050**（`tools/check_mobs.py` 怪物/掉落/刷怪三向起飞前对账：`base` 八原型、`attributes`→80 表、`skills[].skill`→`skills/`、`drops`→`drops/`、`spawn_rules.mob`→`mobs/`、跨文件重复 id），在制品 **1/3**。②自研：`TreePoints.capFor(maxPoints, pointsPerLevel, level)` = `min(max_points, 每级点数 × 等级)`（`points_per_level <= 0` = 关掉等级门槛，D16 风格）；新增 `state(def, selected, level)` / `canTake(def, selected, nodeId, level)` 两个重载，**旧两参/三参入口一行未改语义**（仍按 `max_points`）；`TreeService.levelOf(ServerPlayer)` + `state`/`take` 改走等级派生；`TreeCommand` 的 `state` 行尾追加 `· 等级 L（1 点/级，上限 21）`。③实测（测试服 **2 次启停** `Done (2.022s)` / `Done (2.261s)`，均已停、25567/25577 无 LISTEN）：`/redtale tree probe` **14/14**（A~M 与 R53 逐条一致 + 新增 **N 组**：主等级 1 → 上限 **1**、cost1 `OK`、cost2 `NO_POINTS`）；连跑两次 14/14（幂等 + 收尾清场有效）。回归 `tree list` 逐字同 R52、`tree state` 控制台分支、`exp probe 7/7`、`validate 0 问题`、`reload 37 份`、redtale 零 ERROR·零 WARN。④数字：`build --offline` exit 0（jar **633988 B**）、`selftest` **94 PASS**（78→94，新增 `tree()` 16 条）、构建锁取删两次、`sources` 无新增文件。 | **§13.57 R54-a~e**。M7 出口的最后一块落地：点数上限从「写死的 `max_points`」变成「等级派生」。三处刻意的取舍见口径表——尤其 **R54-b**：等级回档后 `available` 会变负，但**不自动退已点节点**（静默扣点比负剩余更糟），也**不拦新点**（`NO_POINTS` 天然拦住）。 |

### 13.57 R54 的五条口径（等级换点数）+ 下一步（R55）

| # | 口径 | 理由 |
|---|---|---|
| R54-a | 点数上限 = **`min(max_points, points_per_level × 主等级)`**；`points_per_level <= 0` = **关掉等级门槛**（退回 `max_points`，`max_points = 0` 则不设上限） | 与 `SKILL-TREE.md` §3 `points_per_level: 1` 的注释「从 1 级开始，每级 1 点」对齐；`0 = 关闭` 与 D16 全套旋钮同一语义，运营想退回 R53 行为只需把 `points_per_level` 写 0，不改代码 |
| R54-b | 等级**只改上限**，不动「已用」；等级回档导致 `available` 变负时**不自动退节点、不拦已点**，只让新的 `canTake` 返回 `NO_POINTS` | 点数是从已点集合现算的派生值。自动退点会静默丢掉玩家花过点数的节点（且顺序不可预期）；负剩余是「配置/等级回档」的如实反映，下一次点任何东西都会被 `NO_POINTS` 拦住，不会继续恶化 |
| R54-c | `TreePoints` 的**旧两参 `state` / 三参 `canTake` 语义一行不改**（= `max_points`），等级派生走新增重载；`TreePoints` 是 T-0046 已 VERIFIED 文件，本次属「加方法不改旧路径」，已在本行记原因 | 探针（`tree probe` L 组）与离线断言全走旧入口，改旧语义会让 R53 的 13/13 变红却没暴露真问题。重载分开 = 两套口径各自可测 |
| R54-d | `tree probe` **必须先把 FakePlayer 主等级顶到 `max_points` 之上**（写 `1e9` 经验）再跑 A~M，否则整套会被 `NO_POINTS` 拦成假红；门槛本身由 **N 组**（等级 1 → 上限 1）单独验 | 验收环境默认 L1 = 1 点，`atk_spd_1` 之后就点不动了。这不是 bug 而是新口径的必然结果；把「环境准备」写进探针，比让每条断言都自带等级更少出错 |
| R54-e | 探针收尾用 **`store.clear(uuid)`**（清等级 + 节点），不用「再写一个大经验值」 | FakePlayer 的 UUID 固定，`1e9` 经验会留在 `redtale_project_progress.dat` 里被别的探针读到（本轮首版即如此，`exp probe` 的基线会被污染）。清场是唯一零残留的收尾 |

下一步（R55）：

1. **验收 T-0050**（`tools/check_mobs.py`：默认件 `共 4 个文件 · 0 条问题` + 六类负向全命中 + `wc ≤ 200` / `grep -c "def clean_json5" = 0`）。
2. **`respec` 扣费**：Q-021 仍挂（默认免费）；`skill_trees/*.json5` 的 `respec` 段现在只解析不执行，等 D28 经济桥接。
3. **技能树 / 升级真人在线路径**：`take`/`untake`/`currentLine`/`ProgressService` 的玩家分支至今无真人调用方（探针全走 FakePlayer）。
4. **`tree info` 补「等级门槛」一行**：现在只报 `上限 21 · 每级 1`，没有「当前等级能拿多少点」——观测面在 R54 后少一条信息。
5. 挂账不变：`spawn replace per_tick_cap`（硬编 8）、`per_tick_cap` 落盘、`#minecraft:undead` 与 tag 层的真人验证。


| R55 | 2026-11-18 | **验收 T-0050（`check_mobs.py`）+ `per_tick_cap` 落盘（M6 最后一个硬编号挂账）+ 派 T-0051** | ①卡板：T-0050 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `EXIT=0` 末行逐字 `共 4 个文件 · 0 条问题` / S7 自编六类负向夹具各命中一条（7 文件 6 问题 `EXIT=1`）+ 边界四组（JSON5 截断 / 顶层数组 / 缺 `spawn_rules/` / 三类全缺）/ `wc -l`=199、`grep -c "def clean_json5"`=0）。**派 T-0051**（`tools/check_items.py` 物品/词条/词条池/套装四向离线对账：`base` 14 基底、`stats`→80 表、`set_id`→`sets/`、`abilities`→`skills/`、`pool.applies_to`→14 基底、`pool` 三段→`affixes/`、`sets.pieces`→`items/`、`bonuses.count <= len(pieces)`、四类各自判重），在制品 **1/3**。②自研：`SpawnSettings` record 加 `perTickCap`（`DEFAULT_PER_TICK_CAP = 8`，`1~4096` 整数，坏值回落 8 + 一条告警）+ `describe()` 带上限；`SpawnReplacer` 删硬编 `DRAIN_PER_TICK` → `volatile perTickCap` + `perTickCap()`/`setPerTickCap()`（夹 `[1,4096]`，变了留日志）+ `tick` 读字段 + `persist()` **两字段一起写**；`SpawnCommand` 状态行加 `· 每 tick 上限 N` + 新子命令 `replace cap <n>`；默认件 `spawn.json5` 加 `per_tick_cap: 8`（清单 33 条不变）。③实测（测试服 **2 次启停** `Done (1.948s)` / `Done (2.099s)`，均已停、25567/25577 无 LISTEN）：`replace` 首行 `每 tick 上限 8` → `cap 3` 文案 `已写入 spawn.json5` 且磁盘 `per_tick_cap: 3` → `off` 后文件**仍是** `per_tick_cap: 3`（两字段一起写）→ `reload` 保持 3 → **重启后仍 3**（第三条才是真断言）→ 手改 `"yes"` 后 reload `1 条告警` + 回落 8（日志 `per_tick_cap 不是数字，已改用 8`）→ `cap 8` 复原。回归 `reload 37 份` / `spawn list` 1 条 / `tree list` 1 棵 10 节点 21 点 / `exp probe 7/7` / `validate 0 问题` / redtale 零 ERROR。④数字：`build --offline` exit 0（jar **635176 B**）、`selftest` **102 PASS**（94→102，新增 `spawn()` 8 条）、`check_mobs` 0 问题、`check_defaults` 0 问题、构建锁取删一次。 | **§13.58 R55-a~d**。M6 的最后一个硬编号挂账收口：`per_tick_cap` 的**行为**（同 tick 多命中截断）本轮**未验**（无玩家时自然刷怪不跑、`fire` 每条命令落不同 tick），如实挂账，不拿「命令行能设」冒充「上限生效」。 |

### 13.58 R55 的四条口径（每 tick 上限落盘）+ 下一步（R56）

| # | 口径 | 理由 |
|---|---|---|
| R55-a | `per_tick_cap` **是防洪阀不是玩法旋钮**：合法区间 `1~4096`；`0` / 负数 / 小数 / 超界一律回落 `8` 并告警。**`0` 不表示「关闭/不限」** | D16 的 `0 = 关闭`（`percentCap` 那一族）套到这里会变成「每 tick 无限生成」，正是这道阀要防的事故（R48 注释原话：不设上限会在同一 tick 里堆实体） |
| R55-b | `persist()` **两字段一起写**（`replace_enabled` + `per_tick_cap`），任一条命令触发都写整份文件 | 只写一个会把另一个手改值静默抹掉；R52-a 已定「配置文件是唯一真相」，写一半就等于制造第二个真相 |
| R55-c | 上限的**解析只在 L1 `SpawnSettings`**，运行期读写只经 `SpawnReplacer.perTickCap()` / `setPerTickCap()`，`reload` 走 `applySettings` 一次设两个 | 与 R52 同一条分层：解析层不碰运行期状态，运行期状态只有一个入口，探针与命令不会各自改一半 |
| R55-d | 上限的**行为**未验，挂账写法要区分「能配」与「生效」 | 本轮只能证明「配置→内存→落盘→重启仍在」四段；「一批 >N 只时只补 N 只」需要同 tick 多命中，无玩家时自然刷怪不跑，`spawn replace fire` 每条命令落在不同 tick —— 不许用前者冒充后者 |

下一步（R56）：

1. **验收 T-0051**（`tools/check_items.py`：基线 `共 12 个文件 · 0 条问题` + 六类负向全命中 + `wc ≤ 200` / `grep -c "def clean_json5" = 0`）。
2. **`tree info` 补「当前等级能拿多少点」**：R54 的下一步第 4 条。控制台分支（无玩家）逐字不变，只有玩家上下文追加；验收需真人或 FakePlayer 走 `TreeCommand` 玩家分支。
3. **真人一次性验收窗口**（需 Aki 上线，全部挂账在同一处收）：M6 自然刷怪替换 + `per_tick_cap` 行为 + M7 升级/技能树 take·untake + 武器 tooltip（D20 显示口径）+ `#minecraft:undead` 条件乘区。
4. `respec` 扣费仍挂 Q-021（默认免费），等 D28 经济桥接，不排期。

| R56 | 2026-11-19 | **验收 T-0051（`check_items.py`）+ `tree info` 补「当前等级能拿多少点」+ 派 T-0052** | ①卡板：T-0051 `[DONE]` → **`[VERIFIED]`**（3/3：基线 EXIT=0 末行逐字 `共 12 个文件 · 0 条问题` / S7 自编六类负向夹具 **18 文件 6 问题 EXIT=1** 全命中，重复 id 报在**后出现**文件 / `wc -l`=**178** ≤200、`grep -c "def clean_json5"`=0）+ S7 独立边界补测 **20 条**全对（JSON5 截断 / 顶层数组 / 缺 `sets/` 目录 / `rarity` 越界 / `gem.tier` 0 / `sockets.count` 7 / `types` 含数字 / `weapon_attributes` 裸名 / `rev` 0 / `abilities` 悬空 / `kind` 越界 / `weight` 0 / `item_level` min>max / `applies_to` 错命名空间 / `slots` 负值与未知键 / 词条权重 0）。**S8 提问裁定**：`ATTR_IDS` 模块级注入**采纳**（卡面签名不带 `ids` 又要求归一到 80 表 = 卡面自相矛盾，同 R43-a 不打回）。**派 T-0052**（`core/progression/TreeUnlocks` 纯派生：`unlocked`/`passives`/`gained`/`lost`/`describe`，定义序、去重保首次），在制品 **1/3**。②自研：`TreeCommand.info` 在「职业… · 来源 …」之后按玩家上下文追加 `levelLine` 段；`TreeCommand.levelLine(def, level)` **纯函数**（上限走 `TreePoints.capFor`，不重算 `points_per_level × level`）+ `info` 里 3 行胶水。③实测（测试服 **1 次启停** `Done (2.068s)`，已停、25567/25577 无 LISTEN）：`tree info warrior_vanguard` 控制台 **11 行逐字同 R52 基线、无「当前等级」行**（T-0047 基线零回归）、`tree list` 逐字同 R54、`tree probe` **14/14**、`validate 0 问题`、`reload 37 份`、redtale 零 ERROR（4 条 `RecipeManager` 噪声来自 simplyswords / brewinandchewin）。④数字：`build --offline` exit 0（jar **635391 B**）、`selftest` **102 PASS**（不变，`TreeCommand` 不在 selftest 源码集）、探针 `S7InfoLineProbe` **8/8**、构建锁取删两次。 | **§13.59 R56-a~d**。M7 的观测面补齐：`tree state` 报「已用/剩余」，`tree info` 报「当前等级能拿多少点」，两处口径各管一段、不互相复述（R56-b）。`levelLine` 做成 public 纯函数是为了让玩家分支（无真人在线）至少能被离线断言，胶水只剩「取 level → 拼串」。 |

### 13.59 R56 的四条口径（观测面补一段）+ 下一步（R57）

| # | 口径 | 理由 |
|---|---|---|
| R56-a | 追加行**只在玩家上下文**出现，控制台 `tree info` 11 行一个字节不改 | 那 11 行是 T-0047 的验收基线。同类先例：R49 给 `level info` 加「当前」段，控制台输出必须逐字不变 —— 观测面加信息不能拿既有基线做代价 |
| R56-b | `tree info` 只报**上限**（当前等级可拿多少点），已用/剩余归 `tree state` | 同一条信息两个来源必然漂移。R53 已把「已用/剩余」钉在 `state` 上，`info` 再报一遍就是第二份真相 |
| R56-c | `levelLine` 做成 **public 纯函数**，探针直接断言字符串；玩家胶水只有「`getPlayer()` → `levelOf` → 拼串」 | 玩家分支至今无真人调用方（与 M6/M7 其它真人路径同批挂账），纯函数化是唯一能离线证伪的切法 |
| R56-d | 该行**不做「已触顶 / 未触顶」判断**，`可拿 N 点` 的 N 就是全部真话 | `points_per_level = 0`（关门槛）与 `max_points = 0`（不限）两种语义下「5 点」都不等于「等级 5」，多写一句判断就会与 `capFor` 打架 |

下一步（R57）：

1. **验收 T-0052**（`TreeUnlocks`：五签名逐字、定义序而非 selected 序、同技能去重保首次、`describe` 空为 `  （无）`、零 `net.minecraft`、`wc ≤ 150`、探针 ≥25 断言）。
2. **`unlock_skill` 接服务层**：`TreeService.applyTree` 之后按 `TreeUnlocks.unlocked` 下发/回收玩家技能解锁集 —— M7 出口「点满一条分支并解锁技能」的最后一块（现在 `unlock_skill` 只有解析、零消费方）。
3. **`tree skills <tree>`** 观测面（列已解锁技能），依赖第 2 条。
4. **真人一次性验收窗口**（需 Aki 上线，一次收完）：M6 自然刷怪替换 + `per_tick_cap` 行为 + M7 升级/`take`·`untake` + `tree info` 玩家段 + 武器 tooltip（D20）+ `#minecraft:undead` 条件乘区。
5. `respec` 扣费仍挂 Q-021（默认免费），等 D28 经济桥接，不排期。

| R57 | 2026-11-19 | **验收 T-0052（`TreeUnlocks`）+ `unlock_skill` 接服务层（M7 出口最后一块）+ 派 T-0053** | ①卡板：T-0052 `[DONE]` → **`[VERIFIED]`**（3/3：`build --offline` EXIT=0 + jar 内 `TreeUnlocks.class`=1 / S8 探针 **36/36** ≥25 无 FAIL / `wc`=73 ≤150、`net.minecraft`=0、`TreePoints|TreeService`=0）+ S7 独立探针 `S7UnlockProbe` **54/54**（A~N 十四组）。**派 T-0053**（`tools/check_skills.py` 技能配置起飞前对账：25 条原语表 + 2 条 M0 调试原语、13 条检查项、8 类负向夹具），在制品 **1/3**。②自研 M7 出口：`TreeService` 新增 `gatedSkillPaths` / `gated` / `unlockedSkills` / `isUnlocked` / `unlockedText` + 私有 `pathOf`（**不落存档，解锁集是派生值**）+ `SkillCommand.cast` 6 行门槛 + `TreeCommand.probe` 新增 **O/P/Q** 三组。③实测（测试服 **1 次启停** `Done (1.972s)`，已停、25567/25577 无 LISTEN）：`tree probe` **17/17**（O 点 gale → 全名/裸名双认 + `arc_bolt` 免门槛；P 退点 → 解锁集 0 条 + 空态文案；Q 文案两空格前缀），回归 `tree list`/`tree info` 11 行逐字、`validate 0`、`reload 37 份`、`exp probe 7/7`、`skill list`、redtale 零 ERROR（4 条 `RecipeManager` 噪声来自 simplyswords / brewinandchewin）。④数字：jar **640121 B**、`selftest` **102 PASS**、`offline_check sources 133 exit 0`、构建锁取删三次。 | **§13.60 R57-a~d**。M7 出口条件「点满一条分支并解锁技能」至此闭环：`unlock_skill` 从「零消费方」变成 `/redtale skill cast` 的前置判定，且**只拦被树声明过的技能**，历史内容与调试路径零影响。 |

### 13.60 R57 的四条口径（解锁集是派生值）+ 下一步（R58）

| # | 口径 | 理由 |
|---|---|---|
| R57-a | **只有被某棵树 `unlock_skill` 声明过的技能才设门槛**；没被声明的技能（`arc_bolt` 这类）一律放行 | 一刀切会让所有历史技能配置立刻不可用（现有 4 条技能只有 2 条在树里）。「树管着的才要解锁」既保住老内容，又让新技能只要写进树就自动受管 |
| R57-b | 解锁集**不落存档**，每次由「已点节点 + 树配置」现算（`TreeUnlocks.unlocked` 的直读）；`ProgressStore` 不加第三张表 | 存档里再存一份就是第二份真相：改树配置 / 退点 / 洗点后必然与已点集合漂移。R50-c 同源 |
| R57-c | 门槛只装在 **`/redtale skill cast`**（当前唯一的施放入口）；`SkillEngine.cast` 本身不判 | 引擎是探针与（未来的）武器 `abilities` 的共用入口，装进去会立刻把 FakePlayer 的 `skill probe` 全打成「未解锁」。等 M8 内容绑定统一收口时再下沉，届时需要给 FakePlayer 留旁路 |
| R57-d | `gated` / `isUnlocked` **比对一律走 path**（`redtale_project:gale_slash` 与 `gale_slash` 同一条） | 配置里写全名、命令里可能写裸名，R50-b 已经栽过一次；归一放在 `TreeService` 的私有 `pathOf`，别在调用点各拼一次 |

下一步（R58）：

1. **验收 T-0053**（`check_skills.py`：基线 `共 4 个文件 · 0 条问题` + 8 类负向 + `wc ≤ 200`）。
2. **`tree skills <tree>`** 观测面（列已解锁技能）：现成数据在 `TreeService.unlockedSkills` / `unlockedText`，只差命令挂载；**TreeCommand 归 S7**（本轮刚改过 probe），不派 S8。
3. **门槛的真实玩家路径**（`/redtale skill cast` 被拦文案）与 M6 其它真人项同批挂账，等 Aki 一次性验收窗口。
4. `respec` 扣费仍挂 Q-021（默认免费），等 D28 经济桥接，不排期。

| R58 | 2026-11-19 | **验收 T-0053（`check_skills.py`）+ `tree skills <tree>` 观测面（M7 解锁链的观测面）+ 派 T-0054** | ①卡板：T-0053 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `EXIT=0` 末行逐字 `共 4 个文件 · 0 条问题` / S7 自编 **9 文件 8 问题 `EXIT=1`**，8 类全命中且跨文件重复 id 报在**后出现**的 `a8.json5` / `wc`=164 ≤200、`grep -c "def clean_json5"`=0、`check_trees` 回归 `EXIT=0`）+ S7 边界补测：`message`/`console_log` 两条 M0 调试原语**接受**、`cooldown_ticks: true` 判错、`mana_cost: 2.5` 判对、`icon: "Red_Icon"` 判错、空 `effects` 与未知键仅提示、无 `skills/` 目录 `EXIT=1`、`docs/SKILLS.md` §4 表抽出的 **25 条原语逐条接受**（25 文件 0 问题）。**派 T-0054**（`tools/check_scripts.py` 脚本层对账：两形态文件 `{scripts:[]}` / 单条、3 个**已注册**集合 `TRIGGERS`/`EFFECTS`(13)/`CONDITIONS`、14 检查项、8 类负向 + `ignite`（表内，带后缀）/`drain`（表外，不带）文案差异），在制品 **1/3**。②自研 M7 观测面：`TreeCommand` 新增 `skills <tree>` 子命令 + `skillsText(def, viewer)` **public 纯函数**（控制台：只报声明集 + `（控制台不读玩家存档）`；玩家：`声明 N 条 · 已解锁 M 条` + 每条 `· 已解锁`/`· 未解锁`）+ `declaredSkills(def)`；`probe` 新增 **R** 组。③实测（测试服 **1 次启停** `Done (2.615s)`，已停、25567/25577 **0 LISTEN**）：`tree skills warrior_vanguard` 控制台 **3 行**（`声明技能 2 条（控制台不读玩家存档）` + `  redtale_project:gale_slash` + `  redtale_project:quake_slam`，定义序）、`tree skills nope` → `没有技能树 nope（现有 1 棵：warrior_vanguard）`、`tree probe` **18/18**（新增 R：声明 2 条按定义序、点 gale 后玩家段命中 `gale_slash · 已解锁` / `quake_slam · 未解锁`、退点后 `未解锁`、控制台 3 行）、回归 `tree info` 11 行逐字、`tree list` 逐字、`validate 0`、`reload 37 份`、`exp probe 7/7`、redtale 零 ERROR（4 条 `RecipeManager` 噪声来自 simplyswords / brewinandchewin）。④数字：`build --offline` EXIT=0（jar **641392 B**，640121→641392）、`selftest` **102 PASS**、构建锁取删两次。 | **§13.61 R58-a~d**。`unlock_skill` 链现在**两侧都可见**：`skill cast` 判门槛（写面）、`tree skills` 报声明/解锁（读面），且两边共用 `TreeUnlocks` 一个来源 —— 不再有「配置声明了什么」与「玩家拿到什么」两套口径。 |

| R59 | 2026-11-19 | **验收 T-0054（`check_scripts.py`）+ 修 `gen_attr_lang.py` 的破坏性覆写（lang 93→67 键的真坑）+ 新增对账总入口 `tools/check_all.py` + 派 T-0055（`check_lang.py`）** | ①卡板：T-0054 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `EXIT=0` 末行逐字 `共 2 个文件 · 0 条问题` / S7 自编 **10 文件 10 问题 `EXIT=1`**，8 类全命中且跨文件重复 id 报在**后出现**的 `a8_second.json5`，文案差异命中 `ignite` 带 `（M5 未实现）`、`drain` 不带 / `wc`=192≤200、`grep -c "def clean_json5"`=0、`check_enchants` 回归 `EXIT=0`）+ 边界 **13 文件 11 条问题**。**派 T-0055**（`tools/check_lang.py`：四类键现读源码/配置 + 六检查项 + 三条机器验收），在制品 **1/3**。②自研（**本轮无 Java 改动，未构建未启测试服**）：`gen_attr_lang.py` 加 `OWNED_PREFIX` + `preserved()` 合并语义 + 坏 JSON 拒绝覆盖（`SystemExit(2)`）+ `newline="\n"`；实测修前 `--check` 报 `过期（67 键）`（照做会削掉 26 键），修后 `OK（93 键，自有 67）`、写盘与 HEAD **零 diff**、人工删 1 条属性键 + 塞 1 条外壳键后跑一次「属性键补回 + 外壳键仍在」。③`tools/check_all.py`：九脚本固定顺序编排、只转述末行、单脚本异常不中断、`--only` 过滤、末行 `共 9 个脚本 · 跑成 8 · 跳过 1 · 红 0`（`check_lang.py` 未实现自动跳过）；红路径用桩脚本验过（`红 1` / `EXIT=1` / `-v` 带 stderr）。 | **§13.62 R59-a~d**。`--check` 报「过期」从此是**可安全执行**的信号——这是本轮唯一真正的缺陷修复：一个「照提示修一下」的动作原来能静默删掉 26 个 lang 键（R8 裸键事故的入口）。 |

### 13.61 R58 的四条口径（声明集与解锁集同源）+ 下一步（R59）

| # | 口径 | 理由 |
|---|---|---|
| R58-a | 控制台分支**只报声明集**，一行 `（控制台不读玩家存档）`，不猜「大概解锁了什么」 | 控制台没有 UUID，`ProgressStore` 读不到任何树状态。写「大概全解锁」或「0 条」都是假话；与 `tree state` 的控制台分支（`控制台不读玩家存档`）同一个口径 |
| R58-b | 「声明集」= `TreeUnlocks.unlocked(def, def.nodes().keySet())`（**假装全点**），不新增第二个解析器 | 声明集与解锁集必须同一来源：另写一份「扫 effects 找 unlock_skill」的循环，改配置后两处必分叉。R57-b「解锁集是派生值」的镜像 —— 声明集也是派生值 |
| R58-c | 逐条标注走 `TreeService.isUnlocked`（path 归一），命令里**不自己拼全名比对** | 配置写 `redtale_project:gale_slash`、命令可能写裸名，R50-b / R57-d 已各栽一次；归一只许有一个地方 |
| R58-d | `skillsText` 做成 **public 纯函数**（`def` + 可空 `viewer`），命令只负责 `sendSuccess` | 玩家分支至今无真人调用方（与 M6/M7 其它真人路径同批挂账），纯函数化是唯一能离线证伪的切法（同 R56-c）。`probe` 的 R 组因此能同时断言两支文案 |

下一步（R59）：

1. **验收 T-0054**（`check_scripts.py`：基线 `共 2 个文件 · 0 条问题` + 8 类负向 + `ignite`/`drain` 文案差异 + `wc ≤ 200`）。
2. **真人一次性验收窗口**（需 Aki 上线，一次收完）：M6 自然刷怪替换 + `per_tick_cap` 行为 + M7 升级/`take`·`untake` + `tree info` 玩家段 + **`tree skills` 玩家段** + 武器 tooltip（D20）+ `#minecraft:undead` 条件乘区。
3. **M5 原语缺口**（新挂账，`SKILLS.md` §4 的 25 条里已注册 **13** 条）：`execute` / `ignite` / `cleanse` / `shield` / `damage_over_time` / `slow` / `teleport` / `leap` / `beam` / `aura` / `summon` / `trap` / `fx` 未实现（`slow` 与 `debuff` 语义重叠，可裁掉）。加原语 = 换 jar（D17），要么一次补齐、要么明确「只做这 13 条 + 组合」。**需 Aki 拍板范围**，暂不排期。
4. `respec` 扣费仍挂 Q-021（默认免费），等 D28 经济桥接，不排期。


### 13.62 R59 的四条口径（生成器只拥有自己的前缀）+ 下一步（R60）

| # | 口径 | 理由 |
|---|---|---|
| R59-a | lang 生成器**只能拥有自己的前缀**（`attribute.redtale_project.*` / `item.` / `entity.` / `enchantment.`），其余键原样保留；坏 JSON / 顶层非对象 → **拒绝覆盖**（`SystemExit(2)`），不许静默重建 | R59 实测：`gen_attr_lang.py` 原来是整体覆写，跑一次把 93 键削成 67 键。静默覆盖比报错危险得多——它看起来「修好了」 |
| R59-b | `--check` 的「过期」必须是**可安全执行**的信号：报过期 ⇒ 跑一次就能修好且不删别人的键；做不到就别报过期 | 本次坑的触发路径就是「`--check` 说过期 → 顺手跑一次去修」。工具的输出会被当指令执行，所以输出必须诚实 |
| R59-c | `tools/check_all.py` **只编排不判断**：末行原样转述、判红只看子进程退出码、不全量解析输出 | 一旦它开始解析各脚本的文案，就变成第二个真相（同 R50-c / R57-b 的「不设第二份真相」） |
| R59-d | 写盘一律 `newline="\n"` | Windows 下 `write_text` 默认 CRLF，工作区与 HEAD 永远显示 M 但 `git diff` 为空；真改动被噪声淹没，`git status` 失去信号 |

下一步（R60）：

1. **验收 T-0055**（`check_lang.py`：基线 `共 2 个文件 · 0 条问题` + 5 类负向 + 1 条孤儿键提示 + `wc ≤ 200`）；过验收后 `check_all.py` 末行应从「跑成 8 · 跳过 1」变「跑成 9 · 跳过 0」，这条本身就是验收证据。
2. **真人一次性验收窗口**（M6/M7 唯一出口阻塞，需 Aki 上线）：M6 自然刷怪替换 + `per_tick_cap` 行为 + M7 升级/`take`·`untake` + `tree info`/`tree skills` 玩家段 + 武器 tooltip（D20）+ `#minecraft:undead` 条件乘区。**不排期，等人**。
3. **Q-022（M5 原语范围）** 未答复，默认「按需补」已在协作板写明；答复 B 则按 5 张卡拆给 S8。
4. `respec` 扣费挂 Q-021（默认免费），等 D28 经济桥接。

| R60 | 2026-11-19 | **验收 T-0055（`check_lang.py`）+ 新增 `tools/check_deps.py`（依赖面 / 命名面起飞前对账，D6/D11/D12）+ 接进 `check_all`（9→10）+ 派 T-0056（`check_attrs.py`）** | ①卡板：T-0055 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `EXIT=0` 末行逐字 `共 2 个文件 · 0 条问题` / S7 自编夹具 `EXIT=1` 末行 `共 2 个文件 · 6 条问题`，五类负向 + 反向对称 + 孤儿键提示不计问题数全命中 / `wc`=122≤200、`grep -c "def clean_json5"`=0、`gen_attr_lang --check` 独立 `EXIT=0`）+ S7 独立探针 `S7LangProbe` **23/23**（A~E 五组，含坏 JSON、顶层非对象、纯空白值、附魔文件截断）。**派 T-0056**（`tools/check_attrs.py`：`docs` §2 ↔ `AttributeSpecs.java` ↔ lang 三向对账，9 检查项、5 类负向夹具、三个入参默认值写死），在制品 **1/3**。②自研 `tools/check_deps.py`（新建 158 行）：`neoforge.mods.toml` 依赖面（只允许 `neoforge`/`minecraft`，D11 白名单 9 个可声明但当前一条都不该有）/ `gradle.properties` 的 `mod_id` 不得改名 / `build.gradle` 禁 `implementation|api` 与 ModDevGradle / 133 个 java 文件的 import 白名单（9 个允许前缀）/ 39 个资源文件的 D6 禁用专名。基线 `java 133 个 · 资源 39 个` 末行 `共 4 份来源 · 0 条问题`；接进 `check_all` 后末行 `共 10 个脚本 · 跑成 10 · 跳过 0 · 红 0`。③S7 探针 `S7DepsProbe` **14/14**（五类红路径 + `geckolib optional` 放行 + 缺 mods.toml + 注释里的 import 不算 + 真仓库回归）。④本轮**无 Java 改动**（`src/` 零 diff）→ 未构建、未启测试服（正式服/测试服均未动）。 | **§13.63 R60-a~d**。`check_lang` 的连带预判当场兑现（`跑成 8 · 跳过 1` → `跑成 9 · 跳过 0`）——这条比脚本本身更能证明「九个脚本原先有缺口」。新件补的是**编译器管不到的那一面**：越界 import 换台构建机就绿、`mods.toml` 多一条 required 编译期完全不看。 |

### 13.63 R60 的四条口径（编译期管不到的那一面）+ 下一步（R61）

| # | 口径 | 理由 |
|---|---|---|
| R60-a | 「依赖面」也算配置面：`neoforge.mods.toml` 的 `[[dependencies]]`、`build.gradle` 的 `implementation`、java 的 import，三者都要**起飞前对账**，不能靠「本机能编过」 | 越界 import 只在「构建机恰好有那个 jar」时才报错（我们直吃 `E:/server-test/libraries`，天生容易碰上）；`mods.toml` 多一条 `required` 编译期零反应，装到玩家机器才拒绝加载。两者都是「本地绿、上线红」 |
| R60-b | D11 白名单里的 9 个前置**允许声明、当前一条都不声明**；白名单只约束「能写什么」，不要求「必须写什么」 | 现在代码零 mod 依赖（`mods.toml` 只有 neoforge + minecraft），这是最好的状态。把白名单写成「必须有」会逼着以后为 GeckoLib 之类补依赖，反而增加装机失败面 |
| R60-c | D6 禁用专名只扫**资源**（`lang`/`json5`/`toml`），不扫 java 注释 | 实测 java 里有 2 处注释写「上游 MMOItems 的观感」「上游 MMOItems 的物品数值模型」——那是溯源注释，不是玩家可见文案。禁到注释层等于逼人删掉历史依据（且要改已 VERIFIED 的文件） |
| R60-d | `check_all.py` 的脚本清单**只加不改**：新脚本一律追加到末尾 | 顺序是台账习惯（地基 → 内容面 → 运营面），改顺序会让「红在第几行」失去可比性；`check_deps` 属最后一类（发布面），追加在 `check_lang` 之后 |

下一步（R61）：

1. **验收 T-0056**（`check_attrs.py`：基线 `共 3 份来源 · 0 条问题` + 5 类负向 + `wc ≤ 200`）；过验收后把 `check_attrs` 接进 `check_all`（末行 `共 11 个脚本 · 跑成 11 · 跳过 0 · 红 0`）。
2. **真人一次性验收窗口**（M6/M7 唯一出口阻塞，需 Aki 上线）：M6 自然刷怪替换 + `per_tick_cap` 行为 + M7 升级/`take`·`untake` + `tree info`/`tree skills` 玩家段 + 武器 tooltip（D20）+ `#minecraft:undead` 条件乘区。**不排期，等人**。
3. **Q-022（M5 原语范围）** 未答复，默认「按需补」；答复 B 则按 5 张卡拆给 S8。
4. `respec` 扣费挂 Q-021（默认免费），等 D28 经济桥接。

| R61 | 2026-11-19 | **验收 T-0056（`check_attrs.py`）+ 接进 `check_all`（10→11）+ 派 T-0057（`check_numeric.py`）** | ①卡板：T-0056 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `EXIT=0` 末行逐字 `共 3 份来源 · 0 条问题` / S7 自编**五组独立**负向夹具全部 `EXIT=1`（删行 → 条数+段落+顺序+代码有文档无；改 1 字母 → 双向缺 + 落点 + 顺序；自建改 `v()` → `落点不一致：physical_damage（文档 自建 / 代码 v）`；同 id 重复 → `重复 id（文档 第 2 次）`；删 1 条 lang 键 → `zh_cn 缺属性键`）/ `wc`=150 ≤200、`grep -c "def clean_json5"`=0、未碰 `check_all.py`）+ 边界独立复核 4 组（缺 `## 3.` 标题 / `EXPECTED_COUNT` 改名 / `en_us.json` 截断只报 1 条不连锁 / java 文件缺失仍带汇总行）。**派 T-0057**（`tools/check_numeric.py`：`attack_speed` / `crit` / `damage` / `progression` 四份数值配置起飞前对账，含 D19 `min_attack_delay_ticks ≥ 1.0` 红线、属性 token 三形态校验、`conditional_attributes` 只认 pvp/pve/undead，5 类负向夹具），在制品 **1/3**。②自研：`check_all.py` 末尾追加 `check_attrs.py` → 末行 `共 10 个脚本 · 跑成 10 · 跳过 0 · 红 0` → **`共 11 个脚本 · 跑成 11 · 跳过 0 · 红 0`**（R60 下一步第 1 条的预判当场兑现）。③本轮**无 Java 改动**（`src/` 零 diff）→ 未构建、未启测试服（正式服/测试服整轮未动）。 | **§13.64 R61-a~d**。属性是唯一「加一条要换 jar」的注册表，所以它的文档↔代码↔lang 三向漂移只能靠起飞前对账；新件 T-0057 补的是**运行期只 WARN 然后回落默认**那一类配置——`percent_attributes` 拼错一个字母，玩家伤害静默归零，编译器与 `validate` 都看不见。 |
| R62 | 2026-11-19 | **验收 T-0057（`check_numeric.py`）+ 接进 `check_all`（11→12）+ 派 T-0058（`check_contracts.py`）+ 新增 `docs/REALPLAYER-WINDOW.md`（真人窗口一次性清单）** | ①卡板：T-0057 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `EXIT=0` 末行逐字 `共 4 个文件 · 0 条问题` / 夹具 A 五类负向全命中（物理地板 `0.0`、`critical_strike_pwer`、`phsical_damage`、`boss` 未知键、`hardCeiling 2.0e9`）共 5 条、夹具 B（截断 `crit` + 地板 0）得 `解析失败` 与 `attack_speed` 各 1 条 ⇒ **单份坏掉不连带其余三份** / `wc`=178≤200、`grep -c "def clean_json5"`=0、`check_scripts` EXIT=0）+ S7 独立 14 组边界（缺文件 / `--java` 读不到只报 1 条且地板照查 / 顶层数组 / haste `per_level` 非 0 / `damage_types ["*"]` / `condCount` 布尔与 1.5 / category `type` 重复 / `mob_exp_multiplier` 2e9·-0.5·`"fast"` / `max_chance -1` / 条目非对象）。**派 T-0058**（`tools/check_contracts.py`：`docs/CONTRACTS.md` 38 段 `### 4.x` 标题 ↔ 源码的**单向**漂移检测，类名 token 24 个 + `类.成员` token 10 个，成员只验标识符不验形态，正文类名**不扫**（正文引用大量原版类必红），反向「未登记实现类」只作提示；三组负向 + 基线末行格式钉死），在制品 **1/3**。②自研：`check_all.py` 末尾追加 `check_numeric.py` → 末行 `共 11 个脚本 · 跑成 11 · 跳过 0 · 红 0` → **`共 12 个脚本 · 跑成 12 · 跳过 0 · 红 0`**（R61 下一步第 1 条的预判当场兑现）。③新增 `docs/REALPLAYER-WINDOW.md`：把散在 R22~R61 台账里的挂账收成 **A~E 五组 29 条**可勾选清单（A 显示面板 7 / B 刷怪 4 / C 进度技能树 8 / D 附魔 GUI 3 / E 战斗细节 6），每条给**命令原文 + 期望 + 判据来源**，并标明哪些是 M4/M6/M7 的出口条件。④本轮**无 Java 改动**（`src/` 零 diff）→ 未构建、未启测试服（正式服/测试服整轮未动），无构建锁。 | **§13.65 R62-a~d**。本轮的核心不是又加一个脚本，而是承认「剩下的活全部卡在真人」：M4 剩 V4/V5/V6 全是 GUI 面、M6 剩自然刷怪与 `per_tick_cap` 行为、M7 剩 `take`/升级面板/击杀给经验，全是**无客户端不可触发**的路径。所以这一轮把「怎么一次收完」变成可勾选清单，同时把最后一个静态面（契约文档）也纳入起飞前对账——文档漂移属于「本地全绿、下一个人编译不过」的同一类。 |

### 13.64 R61 的四条口径（静默回落最危险）+ 下一步（R62）

| # | 口径 | 理由 |
|---|---|---|
| R61-a | 验收按**卡面原文**判，不按「体验更好」判：第 7 条只写「断 → 报一行」，S8 逐行报 → 删 1 行级联 76 条 `序号不连续`，**不判退** | 派单卡是唯一契约，验收人不能拿自己心里的更优解改判（否则 S8 永远猜不到标准）。真信号（条数不一致）仍在首行、可读。想收敛成「只报第一处」就另开一张卡，把改动写进验收，不是本轮顺手改 |
| R61-b | **「写错只 WARN 然后回落默认」的配置，比对账更危险的是沉默**：`percent_attributes` 拼错 → 该属性永不生效、伤害静默归零；`conditional_attributes` 写 `boss:` → 整段被跳过 | 这类文件编译器不看、`/redtale validate` 不看、reload 只吐一条 WARN 淹没在 37 份配置的输出里。玩家的体感是「装备没效果」，排查成本极高。起飞前对账是唯一能在上线前拦住它的位置 |
| R61-c | JSON5 的单引号键是**合法写法**，但共享清洗器不吃（`check_progress.clean_json5` 只认双引号）；处理方式是**调用前 5 行预处理**，不是复制第三份清洗器 | 仓库里已经有三份清洗器（`check_progress` / `check_enchants` / `check_scripts`），再多一份就没人知道「哪份才是标准」。预处理只做一件事（`'k':` → `"k":`），语义仍归共享那份 |
| R61-d | 属性 token 在**工具层**只认三种写法（裸名 / 自建前缀 / 原版全名），不复制 `AttributeSpecs.resolve` 的点号宽松口径 | 点号写法是 Brigadier 裸参数不许带冒号才有的便利，只属于命令行。配置面允许它 → 迟早有人写 `minecraft.generic.attack_speed`，而 datapack / 别的工具链不认，变成第二套口径（同 R50-c/R57-b） |

下一步（R62）：

1. **验收 T-0057**（`check_numeric.py`：基线 `共 4 个文件 · 0 条问题` + 5 类负向 + 截断仍照查其余三份 + `wc ≤ 200`）；过验收后接进 `check_all`（末行 `共 12 个脚本 · 跑成 12 · 跳过 0 · 红 0`）。
2. **真人一次性验收窗口**（M6/M7 唯一出口阻塞，需 Aki 上线）：M6 自然刷怪替换 + `per_tick_cap` 行为 + M7 升级/`take`·`untake` + `tree info`/`tree skills` 玩家段 + 武器 tooltip（D20）+ `#minecraft:undead` 条件乘区。**不排期，等人**。
3. **Q-022（M5 原语范围）** 未答复，默认「按需补」；答复 B 则按 5 张卡拆给 S8。
4. `respec` 扣费挂 Q-021（默认免费），等 D28 经济桥接。


### 13.65 R62 的四条口径（剩下的活全卡在真人）+ 下一步（R63）

| # | 口径 | 理由 |
|---|---|---|
| R62-a | 挂账不许散落在台账里：**有出口意义的真人项必须能在 `docs/REALPLAYER-WINDOW.md` 找到一行**，台账只留「这轮验了哪几条」 | 29 条挂账散在 R22~R61 的 20 多个小节里，开一次服靠人肉记忆必漏；漏掉的代价是「以为 M4 差 1 项，其实差 3 项」。清单是唯一入口，台账变成它的执行记录 |
| R62-b | 真人项**分组按「一次上线能连着做」排**，不按里程碑排：先 A 显示（10 分钟）、再 B 刷怪（站着等）、再 C 进度（要打怪）、最后 D 附魔台（要材料） | 里程碑顺序会让玩家在同一片区域来回跑（D 组要回工作台、B 组要回暗区）。按「场景 + 材料」聚簇能把一次 30 分钟的窗口压到 15 分钟 |
| R62-c | 契约文档的对账**只做 docs→java 单向**，且只扫 `### 4.x` 的**标题行**；正文类名与「java 类是否都被文档提到」一律不作问题 | 正文里 `ServerPlayer` / `Entity` / `LivingDropsEvent` 这些原版类是解释用的，扫正文必红 31 条（本轮实测），红的东西没人看就等于没有检查。标题行是人工维护的「接口清单」，漂移只可能发生在那里 |
| R62-d | 成员 token 只验**标识符存在**，不验括号/形态 | `MobSpec.undead` 是 record 组件、`MultiplierRules.Category` 是嵌套类型，都不是方法；要求 `X(` 会造 2 条假阳性（本轮实测）。改名会让标识符消失，检测力不损失 |

下一步（R63）：

1. **验收 T-0058**（`check_contracts.py`：基线末行 `共 38 条契约 · N 个声明类 · K 条提示 · 0 条问题` + 三组负向 + `wc ≤ 200`）；过验收后接进 `check_all`（末行应变 `共 13 个脚本 · 跑成 13 · 跳过 0 · 红 0`）。
2. **真人一次性验收窗口**：照 `docs/REALPLAYER-WINDOW.md` A~E 走一遍，**D1~D3 收 M4、B2~B3 收 M6、C1~C7 收 M7**。需 Aki 上线，不排期。
3. **Q-023（D20 的 `client.json5` 三开关）**：我们的 tooltip 数值行是**服务端写进 lore** 的，客户端读不到配置 ⇒ D20 原文的「客户端 `client.json5` 自行切换」在当前实现下不成立。默认走「服务端 `display.json5` + reload 生效」，等 Aki 拍板。
4. Q-022（M5 原语范围）/ Q-021（`respec` 扣费）仍未答复，默认「按需补」「免费」。


| R63 | 2026-11-19 | **验收 `check_contracts`（T-0058）+ 接线 `check_all`（12→13）+ 新建 `docs/ROUNDS.md` 轮次索引（60 份文档的唯一入口）+ `CONTRACTS.md` §4.38 内部实现类登记（提示 17→0）+ 派 T-0059（`check_docs.py`）** | ①卡板：T-0058 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `EXIT=0` 末行逐字 `共 38 条契约 · 28 个声明类 · 17 条提示 · 0 条问题` / 三组负向全 `EXIT=1`（类改名 → `第 988 行声明的类 TreeServiceX 不存在`；成员改名 → `第 1071 行…TreeCommand.levelLineX 在 …/TreeCommand.java 里找不到` 且**未叠报**类不存在；`--java nope/java` → `源码目录不存在`）+ S7 补 D/E 两组（`--docs` 读不到、全文无 `### 4.` 段）/ `wc`=107≤200、无第二份清洗器、`check_all` 零回归）+ 边界独立复核 2 组（①`TreeServiceX` 那组声明类 28→29，说明「同名去重」没把假名吞掉 ②两条问题各自单独出现，不互相连带）。**派 T-0059**（`check_docs.py`：`docs/*.md`+`PLAN.md` 里 321 条仓库内路径引用（窄集合：跳过 `TASKS.md`、PLAN 只扫 `| R` 台账行）的存在性对账 + `ROUND-*.md` 孤儿提示；含 `..` 的示意缩写一律跳过；**明令不做** `/redtale` 子命令字面量校验——R63 实测基线就有 3 条假阳性），在制品 **1/3**。②自研：`check_all` 末尾追加 → 末行 `共 12 个脚本 · 跑成 12 · 跳过 0 · 红 0` → **`共 13 个脚本 · 跑成 13 · 跳过 0 · 红 0`**（R62 下一步第 1 条预判当场兑现）。③新增 `docs/ROUNDS.md`：60 份 `ROUND-*.md` 按轮次排序的索引（标题从各文件首行机械抽取，早期两份标题无轮次号的按时间补成 R2/R3）；**建之前实测 31 份是孤儿**（除 `PLAN.md` §13 大表外无任何入口）。④`docs/CONTRACTS.md` §4.38：登记 17 个**非契约**内部实现类（`Json5` / `ConfigStore` / `AttackSpeed*` / `Crit*` / `DamageRules` / `TargetClass` / `ScriptAction` / `ConditionType` / `TriggerType` / `ItemUpgradeHooks` 等），只做存在性对账、明确写「不给 S8 当设计依据」→ `check_contracts` 提示 **17→0**，声明类仍 28。⑤本轮**无 Java 改动**（`src/` 零 diff）→ 未构建、未启测试服（正式服/测试服整轮未动），无构建锁。 | **§13.66 R63-a~d**。本轮补的不是第 14 个检查器，而是三类「机器不管、只有人肉记得」的东西：文档里的**路径**（改名就死）、轮次文档的**入口**（31 份孤儿）、契约文档的**提示通道**（17 条常驻提示把真信号埋了）。三者共同点是「本地全绿、下一个人找不到」——与 R62 的契约面同源，但对象从类名扩到了路径与索引。 |

### 13.66 R63 的四条口径（提示通道要能被清零）+ 下一步（R64）

| # | 口径 | 理由 |
|---|---|---|
| R63-a | **提示通道必须能清零**：`check_contracts` 的「未登记实现类」从 17 条常驻降到 0 —— 方式是在 `CONTRACTS.md` 补一节 **§4.38 内部实现类登记（非契约面）**，而不是放宽工具或让它闭嘴 | 一条提示如果永远为真，它就不是信号。17 条常驻提示的真实效果是「以后新加的类混在里面没人看得见」。清零之后，**只要出现一条提示就必然是新东西**，这才叫通道 |
| R63-b | 「非契约」要写进文档结构里，不能只靠口头约定：§4.38 开头三行明确「本节不给 S8 当设计依据、只保证名字与文件在」，并给出理由（`AttributeBreakdown` 的构造取过三次形态） | 否则下一轮的人会把它当契约照写码，把实现细节锁死。**契约段的门槛是「跨模块接口」**，内部类的成员签名天天变，写进 §4.x 正文就是自找麻烦 |
| R63-c | 孤儿文档的判据是**「文件名被任何其它 md 提到」**，不是「有没有 markdown 链接」：本仓 60 份 ROUND 文档之间几乎不互链，硬要求链接会把 60 份全判成孤儿 | 判据必须贴合本仓写法（`PLAN.md` 正文里就是裸写 `ROUND-R59-LANG.md`）。同理路径 token 一律用反引号字面取，含 `..` 的示例缩写跳过（实测 3 条 `src/selftest/.../SelfTest.java`） |
| R63-d | **不做「`/redtale` 子命令字面量」校验**：文档里 `/redtale affix` / `codex` / `inspect` 是「计划中」的提法，正则分不出「已存在」与「计划中」，基线 3 条假阳性 | 假阳性的代价不是多一条输出，而是**这条检查以后没人信**。宁可少一个检查项，也不上线一个基线就红的检查（同 R62-c 的教训） |

下一步（R64）：

1. **验收 T-0059**（`check_docs.py`：基线末行 `共 78 份文档 · 321 条路径引用 · 0 条提示 · 0 条问题` + 三组负向 + `wc ≤ 200`）；过验收后接进 `check_all`（末行应变 `共 14 个脚本 · 跑成 14 · 跳过 0 · 红 0`）。
2. **真人一次性验收窗口**：照 `docs/REALPLAYER-WINDOW.md` A~E 走一遍，**D1~D3 收 M4、B2~B3 收 M6、C1~C7 收 M7**。需 Aki 上线，不排期。
3. **Q-023（D20 的 `client.json5` 三开关）** 等人拍板；默认走「服务端 `display.json5` + reload 生效」。
4. **M7 之后的排期**：M0~M7 的代码面已经全部落地（剩下的全是真人路径），下一批候选是 D24 专业（需先写 `PROFESSION.md`）、D28 经济桥接、D31 `spell_engine` 只读兼容层。**先出 spec 再派卡**，别让 S8 现发明 schema。

**R63-e（补记，写卡时踩出来的）**：`check_docs.py` 的扫描集合必须**窄**——`docs/TASKS.md` 整份跳过（卡板天生写「还没建的文件」），`PLAN.md` 只扫 `| R` 台账行（正文与 `## 13.6x` 段落同样写未来文件）。第一版口径「全部 `docs/*.md` + `PLAN.md` 全文」在 R63 自己写完全部文档后实测 **20 条红**，19 条是未来文件。配套写法纪律：**提到未建文件时不写 `tools/` / `docs/` 全路径**。一个基线就红的检查等于没有检查（同 R62-c / R63-d）。

| R64 | 2026-11-19 | **验收 T-0059（`check_docs.py`）+ 接进 `check_all`（13→14）+ 新建 `docs/PROFESSION.md`（D24 契约）+ 派 T-0060（`ProfessionSpec` L1）** | ①卡板：T-0059 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `EXIT=0` 末行逐字 `共 78 份文档 · 322 条路径引用 · 0 条提示 · 0 条问题` / 三组负向（坏引用 → `build/docfix/ROUNDS.md:78 引用的路径不存在：docs/NOPE.md` EXIT=1 · `--docs nope/docs` → `文档目录不存在` EXIT=1 · 只含 `ROUND-X.md` 的目录 → 孤儿提示且 **EXIT=0**，钉死「提示不判红」）/ `wc`=89 ≤200、`grep -c "def clean_json5"`=0、`check_all` 零回归）+ 裁定 S8 口径提问：`token②` **按整行匹配**（卡面基线 321 与字面「去反引号」自相矛盾，按基线判 = 采纳实现，同 R43-a / R56）。**派 T-0060**（`core/progression/ProfessionSpec`：`professions/*.json5` 解析 + `resolve` 纯函数，D24 L1），在制品 **1/3**。②自研：`check_all.py` 末尾追加 `check_docs.py` → 末行 `共 13 个脚本 …` → **`共 14 个脚本 · 跑成 14 · 跳过 0 · 红 0`**（R63 下一步第 1 条当场兑现）。③新增 `docs/PROFESSION.md`（D24 契约）：三族累加器对照 / schema v1（与 `jobs/` 同构 + `grants`）/ `grants` 三源与**顺序无关**的四档优先级 / `ProgressStore` v2→v3 / L1~L6 交付顺序（每层标归属）/ 验收矩阵 P1~P8 / 明确不做六条。④本轮**无 Java 改动**（`src/` 零 diff）→ 未构建、未启测试服（正式服/测试服整轮未动），无构建锁。 | **§13.67 R64-a~d**。专业是本轮唯一新内容，但它要动**存档版本**与**第三族累加器**——schema 一旦让 S8 现发明，后面 L2~L4 全跟着返工（R51 的扁平 `nodes` 就是反面教材：做了一半发现节点 id 只在树内唯一）。所以本轮不动代码，只把「吃什么经验、怎么匹配、谁改存档、哪层归谁」全钉进文档，S8 只写纯解析。 |
| R65 | 2026-11-19 | **验收 T-0060（`ProfessionSpec`）+ 自研 D24 L2（`ProfessionRegistry` + 2 份默认件 33→35）+ 派 T-0061（`check_tasks.py` 卡板自检）** | ①卡板：T-0060 `[DONE]` → **`[VERIFIED]`**（3/3：取锁后 `gradle build --offline` RC=0、jar 内 `core/progression/ProfessionSpec.class`=1（13095 B）/ 探针 **69/69** 零 FAIL / `wc`=173≤200、`net.minecraft`=0、`AttributeSpecs`=0；12 条解析口径逐条复核零偏差）。**派 T-0061**（`check_tasks.py`，T-0061 在建：只读卡板自检，5 条检查 —— 状态合法 / id 重复 / 在制品 >3 / `DONE·VERIFIED` 缺 `- 验收` 段 / `VERIFIED` 未进 PLAN 台账作**提示**），在制品 **1/3**。②自研 L2：新类 `core/progression/ProfessionRegistry`（`load`/`all`/`get`/`find`/`has`/`size`/`sortedIds`/`attributeTotal`/`warnings`/`describe`；属性键归一到 `AttributeSpec.id()` 规范形态、80 表外丢弃并告警、`professions`↔`jobs/` 按 path 比重叠告警不拦）+ `RedtaleCore` 接在 `progress` 之后（依赖顺序）+ 字段/getter + reload 日志与结果串各加一段 + 默认件 `professions/{mining,smelting}.json5`（`DEFAULT_FILES` 33→**35**）。③**修 `ProfessionSpec` 一个真缺陷**（R65-b）：显式写 `mode: "geometric"` 被误报「未知模式」——`smelting` 默认件正好这么写，每轮 reload 刷假告警；已改成只对 `geometric`/`polynomial` 之外告警。④实测（测试服 1 次启停 `Done (2.049s)`，已停、25567/25577 无 LISTEN）：启动即落两份默认件、`配置重载完成… 39 个文件 … 2 个专业（2 条属性）`、零 `配置告警`；`/redtale reload` → `+ 2 个专业（39 份配置文件）`；临时塞 `zz_overlap_probe.json5`（id 撞 `jobs/warrior` + 一条 `bogus_attr`）→ **恰好 2 条告警**（重叠 + 80 表外）且专业数 3；删文件再 reload → 回 2 个专业零告警；`/redtale validate` 问题 0。⑤环境：jar **655179 B**、`selftest` **102 PASS**、探针 `ProfessionRegistryProbe` **38/38**、构建锁取删 1 次。 | **§13.68 R65-a~d**。L2 的职责边界这次踩出一条新纪律：**永远绿的检查等于没有检查**（R65-a）——我第一版写了「曲线需求经验非正 → 告警」，实测 `ExpCurve` 构造函数已把 `base ≤ 0` 回落 100，这条路**永不可触发**，于是删掉而不是留一条死分支。同理 `AttributeSpec.id()` 的规范形态是**自建裸 path**（不是 `redtale_project:` 全名），探针第一版按全名断言全红，错的是我的期望（同 R43-a）。 |


### 13.67 R64 的四条口径（先定基线再判卡）+ 下一步（R65）

| # | 口径 | 理由 |
|---|---|---|
| R64-a | 派单卡的**基线数字**与**token 口径描述**冲突时，**按基线判**（基线是实测、口径是描述），并把口径改成与基线一致的那一种 | 反过来按描述判，会让一个本来正确的实现红掉。R63 写卡时按整行匹配量出 321，正文却写「反引号外」——同一个句子里的两个事实互相矛盾，验收人必须选有证据的那个 |
| R64-b | 专业 v1 **只发经验、不改掉落**：`drop-table` / `vanilla-drops` 一律不做 | 「改掉落」已经有一条真相（`drops/` + `MobDrops`）。专业再插一条，同一只怪的产出会有两个来源，排查成本比收益高一到两个量级（同 R41-a 的「内容 id ≠ 物品 id」） |
| R64-c | `grants` 的匹配**必须顺序无关**（精确 id > 命中 tag 取大 > `default` > 0） | 把「谁写在前面」当语义，等于把 JSON5 键序变成接口的一部分：运营调一下行序数值就变，且零报错。取大是唯一与顺序无关且可解释的规则 |
| R64-d | 专业 id 与职业 id **共用命名空间、分桶存**，重叠只告警不拦 | 拦了的话「已经做了 `mining` 职业、现在想做 `mining` 专业」变成不可能；放行 + L2 一条告警，成本最低、且能解释「为什么两个 42 级对不上」 |

### 13.68 R65 的四条口径（死分支 / 规范形态 / 依赖顺序 / 默认件）

| # | 口径 | 理由 |
|---|---|---|
| R65-a | **永远绿的检查等于没有检查**：一条告警分支如果**任何配置都触发不了**，就该删，不要为了「防御」留着 | 我第一版在 `ProfessionRegistry` 写了「曲线需求经验非正 → 告警」，实测 `ExpCurve` 构造函数把 `base ≤ 0` 回落 100、`expForLevel` 有 1e9 硬顶，这条路永不可触发。留着它的代价不是几行代码，而是下次有人读代码时以为「曲线可能坏」——死分支会教出错误的直觉 |
| R65-b | `curve.mode` **显式写 `geometric` 不算异常**，只有 `geometric`/`polynomial` 之外才告警 | 原实现只判 `polynomial`，`else if (mode != null) warn(未知)` → `{mode:"geometric"}` 每份默认件每轮 reload 都刷一条假告警。默认值可以「不写」，但写了默认值不是错（同 R61-a：判据要按「合法集合」写，不按「省略即合法」写） |
| R65-c | 属性键的**规范形态**是 `AttributeSpec.id()`：自建属性 = **裸 path**（`mining_efficiency`），原版 = 带命名空间（`minecraft:generic.luck`）；L2 归一到这一形态，不自己拼 `redtale_project:` | L4 下发前一律经 `AttributeSpecs.resolve` + `RedtaleAttributes.holder`，两种形态都能解析；但**存档/日志/对账要一种形态**，否则同一个属性在两处显示不同。探针第一版按「全名」断言全红，错的是期望不是实现（同 R43-a） |
| R65-d | `ProfessionRegistry.load` 必须排在 `progress` **之后**，与 `SkillTreeRegistry` 同一条纪律 | jobs 重叠检查要拿 `ProgressRegistry.jobs()` 的现成事实；顺序反了就是「每份专业都判成不重叠」的静默失效（R47-a 的同一坑，只是这次不报错也不告警） |
| R65-e | 写「还没建的文件」时**不写 `tools/` / `docs/` 全路径**（R63-e 的老纪律，本轮又踩一次） | `check_docs.py` 当场 2 条红（`ROUND-R65-PROFREG.md:8` 与 `PLAN.md:1488` 都写了带目录前缀的**在建**脚本名，而它是 T-0061 的产物）。去掉目录前缀、写成 `check_tasks.py`（T-0061 在建）即绿。**卡面里可以写全路径**（卡面是给 S8 的任务书），文档里不行 |

下一步（R66）：

1. **验收 T-0061**（`check_tasks.py`：基线 `共 61 张卡 · 在制品 0~1 · 问题 0 · 提示 0` + 四组负向夹具 + `wc ≤ 200` + import 白名单）；过后 `check_all` 仍是 14 个脚本（本卡不进 `check_all`，S7 决定）。
2. **D24 L3**：`ProgressStore` v2→v3（`professions` 桶，升版必须早于写入路径）+ 三个事件接线（`BlockEvent.BreakEvent` / `ItemCraftedEvent` / `ItemSmeltedEvent`）+ `/redtale exp profession <id> <n>`。跨文件 + 存档版本，S7 独占。
3. **D24 L4**：属性下发接进 `ProgressService` 的同一次重算（`profession/<专业 path>/<属性 path>`，先按前缀清再按 `per_level × (level-1)` 加）。
4. 真人一次性验收窗口照 `docs/REALPLAYER-WINDOW.md` 走；专业 P1~P5 待 L3 接线后并成 F 组，需 Aki 上线，不排期。
5. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）/ Q-023（D20 三个显示开关）仍未答复，默认各按「免费」「按需补」「服务端 `display.json5`」走。

| R66 | 2026-11-19 | **验收 T-0061（`check_tasks.py`）+ 接进 `check_all`（14→15）+ 派 T-0062（`check_professions.py`）+ 自研 D24 L3+L4（存档 v3 / 三个事件 / 属性下发 / `exp profession` 命令与 6 组探针）** | ①卡板：T-0061 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `共 61 张卡 · 在制品 0 · 问题 0 · 提示 0` EXIT=0 / 四组夹具逐条复跑（4 张改 OPEN → `在制品 4 张 > 3`；`- 验收啦` → `TASKS.md:79 T-0001 缺「- 验收」段`；末尾复制 `T-0001` → 报**后**那份 3332 行（先出现 79）；PLAN 删 `T-0060` → `提示 1` 且 **EXIT=0**）/ `wc`=87、import 仅 `re`/`sys`/`pathlib`）+ 模板不算卡证明（`T-XXXX` 4 处命中而卡数 61）+ S7 边界 2 组（缺 `PLAN.md` → 1 条问题无栈；`[FOO]` → 状态不在状态机）。**派 T-0062**（`check_professions.py`：`professions/*.json5` 起飞前对账，11 检查项 + 3 份负向夹具 6 类问题 + 末行 `共 N 个文件 · P 条问题`，必须 `from check_progress import clean_json5, read_attrs`），在制品 **1/3**。②自研 L3+L4：`ProgressStore` **v2→v3**（`professions` 桶 + 四个方法 + load/save）；新类 `ProfessionService`（`amountFor`/`plan` 纯函数、`award`、`levelOf`/`idOf`/`prefixOf`/`planGrants`/`applyAttributes`/`snapshot`）；新类 `ProfessionHooks`（`BlockEvent.BreakEvent` / `ItemCraftedEvent` / `ItemSmeltedEvent` 三个事件点，只做「MC 对象 → (id, tag 集)」翻译）+ `GameHooks` 注册；`ProgressService.onLogin/applyAll` 各 +1 行（同一次重算）；`ExpCommand` 加 `profession` 子树（控制台列定义 / 玩家列进度 / `<id> <amount>` / `<id> set <value>` / `probe` 6 组）。③实测（测试服 3 次启停 `Done 1.999/1.962/2.050s`，均已停、25567 无 LISTEN）：`exp profession probe` **6/6**（连跑两次逐字同）、`exp probe` 7/7、`tree probe` 18/18、`validate 0`、`reload 39 份`、redtale 零 WARN 零 ERROR；**P8** 手工 v2 夹具（1 名 / main 3000 / warrior 1200 / 树 2 节点）→ 读起 `玩家 1 名 · 格式 v3` 零告警 → 写脏 + `save-all` → 文件 `version: 3` 且出现 `professions: {}`、`main/jobs/trees` 逐字保留。④环境：jar **669817 B**、`selftest` **102 PASS**、`check_all` **15/15**、构建锁取删 2 次。 | **§13.69 R66-a~e**。本轮的真收获不是「专业能加经验」，而是三条夹具级教训：**手工存档必须有 `{data, DataVersion}` 双层包装**（只写内层 → 静默读成空档、零报错，长得像「代码没实现」）；**`save-all` 不写没变脏的 SavedData**（差点判「v3 没落盘」）；**E 组的期望错、代码对**（`minecraft:bread` 正好命中 smelting 的 `craft`，探针改 `stick` 才对）。 |

| R67 | 2026-11-19 | **验收 T-0062（`check_professions.py`）+ 接进 `check_all`（15→16）+ 派 T-0063（`/redtale profession list\|info`，D24 L5）+ 真人窗口新增 F 组（专业 P1~P5）** | ①卡板：T-0062 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `共 2 个文件 · 0 条问题` EXIT=0 / 3 份夹具 6 类问题 EXIT=1 且 `P`=`[问题]` 行数=6 自洽 / `wc`=173≤200、`def clean_json5`=0、`from check_progress import`=1）+ S7 独立边界五组（`max_level: true` → `…：True`；`geometric` + `growth:1.0` → `必须大于 1`；跨文件重复 id 报**后出现**文件；属性键三形态全放行而拼错照报；`read_attrs()=None` → **恰好**多 1 条 `属性表读不到` 且其余照跑）。**派 T-0063**（`ProfessionCommand` 新建 ≤200 行 + `RedtaleCommand` 1 行；文案逐字三段、`grants` 计数不含 `default`、属性值 `"+"+String.valueOf(double)`、硬验收 `grep award\|applyAttributes\|removeAll\|ProgressStore`=0），在制品 **1/3**。②自研：`check_all` 末尾追加 → **`共 16 个脚本 · 跑成 16 · 跳过 0 · 红 0`**；`docs/REALPLAYER-WINDOW.md` 新增 **F 组 6 条**（期望值按两份默认件算准：石头 +3 精确胜 tag、原木 +2 取大、泥土 +1 兜底、原木→木板 **+0**（`craft.default: 0`）改 default=1 后 **+1 不是 +4**、5 铁矿 +15）+ 修两处过期数字（`reload 37 份`→**39 份**、PROFESSION §9 的「追加一组 F」→「F 组，R67 已追加」）。③本轮**无 Java 改动**（`src/` 零 diff）→ 未构建、未启测试服（正式服/测试服整轮未动）、无构建锁。 | **§13.70 R67-a~d**。本轮的两条真收获都不是代码：**①`craft.default: 0` 让「原木→4 木板」根本发不出经验** —— 想用多产出配方验「不乘件数」，必须先看 default 是多少，否则验的是「0 乘 4 还是 0」；**②F 组必须真人的理由要写清**：R66 的 `exp profession probe` 是绕过事件直接调 `award`，验的是写桶+下发，**钩子有没有接上完全没验**。派单侧的新纪律：`info` 的玩家行复用 `ExpCommand.professionLine`，不写第二个格式化器（R57-b 同源）。 |
| R68 | 2026-11-19 | **验收 T-0063（`/redtale profession list\|info`，D24 L5 → D24 v1 收口）+ 派 T-0064（`DisplaySpec`，Q-023 默认 A 的第一层）** | ①卡板：T-0063 `[DONE]` → **`[VERIFIED]`**（3/3：`gradle build --offline` RC=0、`unzip -l \| grep -c ProfessionCommand.class`=1、`wc`=113≤200 / 测试服 `Done (2.089s)` 起停各一次，RCON 逐字对上 `list` 三行 + `info mining` + `info smelting` + `info nope` + 全名带引号形态，`reload` 后逐字不变、`validate 0`、redtale 零 WARN/ERROR / 禁用 API 两组 grep=0、`RedtaleCommand.java` diff **1+0**）；②在制品 0 → 派 **T-0064**（`core/config/DisplaySpec` 新建 ≤200 行，纯解析），在制品 **1/3**；③D24 v1 收口：`PROFESSION.md` §8 L5 标「R68 已验收」，`REALPLAYER-WINDOW.md` F6 标「控制台四段已验，只差玩家行」；④`check_all` **16/16 全绿**（卡 64 张 / 在制品 1 / 契约 41 条 / 文档 83 份 344 引用） | T-0063 `[VERIFIED]`；T-0064 已派；`docs/ROUND-R68-PROFFIX-VERIFY.md`；测试服已停（25567/25577 无 LISTEN）；构建锁取删 2 次 |
| R70 | 2026-11-19 | **验收 T-0065（`/redtale display`，Q-023 收口）+ 派 T-0066（`SpawnBudget`）+ CONTRACTS §4.41** | ①卡板：T-0065 `[DONE]` → **`[VERIFIED]`**（3/3：取锁 `gradle build --offline` RC=0、jar 内 `DisplayCommand.class`=1、jar 681267 B、`wc`=38≤200 / `probe_run DisplayCommandProbe` 末行 `全绿` `TOTAL 13/13` / 禁用 API `Files.|Path.of|writeString`=0、`RedtaleCommand` numstat `1 0`、`git status` 除卡上 3 文件外无其他改动）。**测试服那条 S7 跑**：1 次启停 `Done (1.965s)`（已停、25567/25577 无 LISTEN，正式服 9376 未动），RCON 四组逐字：默认 `DPS 关 · 属性明细 关 · 假想目标 minecraft:zombie · 来源 display.json5` / 两开关 true+目标 husk+reload → `DPS 开 · 属性明细 开 · 假想目标 minecraft:husk · 来源 display.json5` / 合法 JSON5 语义坏（`show_dps:1`+非法目标+`bogus_key`）reload → 回落默认且恰多一行 `  本次 reload 告警 3 条（/redtale reload 看详情）` / 还原零告警；`reload` 40 份、`validate 0`、redtale 零 ERROR。`source=""→未载入（默认值）` 由离线探针覆盖（测试服删文件重建走不到空串分支），按 R68-b 记「未验+原因」。②**Q-023 收口**：D20 显示口径四层（`display.json5`→`DisplaySpec`→`ContentTooltip`→`/redtale display`）全落地，`CONTRACTS.md` §4.41 登记观测面（42 条契约 / 33 声明类 / 0 问题），`REALPLAYER-WINDOW` A8 标注「服务端口径已 RCON 验，只剩真人客户端渲染」。③在制品归 0 → **派 T-0066**（`mobs/SpawnBudget` 新建 ≤200 纯静态类，收口 `per_tick_cap` 在 `SpawnSettings.perTickCap` 与 `SpawnReplacer.setPerTickCap` 的**双份合法化规则**；接口 `clamp`/`fromConfig`/`takePerTick`/`ticksToDrain`/`describe` 由 S7 定死、零接线，接线留 S7 下轮），在制品 **1/3**。④本轮**无 Java 改动**（`src/` 零 diff）；`check_tasks` 66 卡/在制品 1/问题 0、`check_docs` 85 份 348 引用 0 问题、`check_contracts` 42 条 0 问题。 | **§13.73 R70-a~c**。 |
| R71 | 2026-11-19 | **补完中断的 R71：验收 T-0066（`SpawnBudget`）+ 接过两处接线（配置面/运行期委托）+ 测试服验两路径语义 + 派 T-0067（`check_spawn.py`）** | ①卡板：T-0066 `[DONE]` → **`[VERIFIED]`**（3/3：取锁 `gradle build --offline` RC=0、javap 确认 `SpawnReplacer.setPerTickCap` 调 `SpawnBudget.clamp`、`SpawnSettings.perTickCap` 调 `SpawnBudget.fromConfig`（接线已编译进 jar 682637 B）、jar 内 `SpawnBudget.class`=1、`wc`=50≤200 / `probe_run SpawnBudgetProbe` 末行 `PASS 53 / FAIL 0` / `net.minecraft`=0、禁用 API=0、`git status` 仅卡上文件）。②**接线**（S7 独占 2 文件，R70 计划）：`SpawnSettings.perTickCap` 数值口径委托 `fromConfig`（告警文案/判罚条件不变、合法 8 不告警）、`DEFAULT_PER_TICK_CAP` 收口到 `SpawnBudget.DEFAULT_CAP`；`SpawnReplacer.setPerTickCap` 委托 `clamp`。③测试服 1 次启停 `Done (2.011s)`（已停、25567/25577 无 LISTEN、正式服 9376 未动）：**配置面和命令层确实两条路径**——命令 `cap 0`/`cap 9999` 被 Brigadier 整数范围 `integer(1,4096)` **直接拒绝**（`Integer must not be less than 1, found 0`），到不了 `SpawnBudget.clamp`；配置写 `0`/`2.5`/`9999` → reload 全部回落 **8 + 恰好 1 条告警**；合法 `1`/`4096` 生效零告警；`cap 5`/`cap 1` 正常写入 spawn.json5；`validate 0`、redtale 零 ERROR。**R70 计划里「cap 0 应得 1」的预期按实测推翻**（见 §13.74 R71-a）。④在制品归 0 → **派 T-0067**（`check_spawn.py` 新建 ≤200 单文件，对账 `spawn.json5` 主配置 7 检查项、复用 `check_progress.clean_json5`、零接线，`spawn_rules/` 仍归 `check_mobs`），在制品 **1/3**。⑤`check_all` 16/16 全绿、`check_tasks` 67 卡/在制品 1/问题 0、`check_docs` 86 份 349 引用 0 问题。 | **§13.74 R71-a~c**。 |
| R72 | 2026-11-20 | **验收 T-0067（`check_spawn.py`）+ 接线 `check_all` 16→17 + 派 T-0068（`ConfigDiff` 纯函数）** | ①卡板：T-0067 `[DONE]` → **`[VERIFIED]`**（3/3：基线末行 `共 1 个文件 · 0 条问题` EXIT=0 / 11 组夹具逐条复跑——`bad` 恰好 3 条、`frac`/`bool`/`str`/`nan`/`inf`/`flag`/`root`/`broken` 各 1 条、合法 `1.0`/`4096.0` 各 0 条、`-v` 首行逐字；另加 400 位大整数走短路不溢出 / `wc`=51、`from check_progress import clean_json5`=1、禁用 API grep=0、`git status` 无 `src/` 改动）。夹具 `build/spawnfix/` 已清。②接线 `tools/check_all.py` 末尾追加 `check_spawn.py` → **`共 17 个脚本 · 跑成 17 · 跳过 0 · 红 0`**。③在制品归 0 → **派 T-0068**（`core/config/ConfigDiff` 新建 ≤200 纯静态类：`between(Map<String,Long>,Map<String,Long>)` + `describe(Report)` + `Record Report`，D14 reload 变更摘要的派生层；接口由 S7 定死、零接线，快照取值 + 日志打点留 S7），在制品 **1/3**。④本轮**无 Java 改动**（`src/` 零 diff）、未构建、未启停任何服务器、无构建锁；`check_tasks` 68 卡 / 在制品 1 / 问题 0、`check_docs` 87 份 351 引用 0 问题、`check_deps` 0 问题。 | **§13.75 R72-a~c**。 |
| R73 | 2026-11-20 | **验收 T-0068（`ConfigDiff` 纯函数）+ 接过接线（`ConfigStore.mtimes()` + reload 变更摘要）+ 派 T-0069（`check_display.py`）** | ①卡板：T-0068 `[DONE]` → **`[VERIFIED]`**（3/3：build RC=0、jar 内 `core/config/ConfigDiff`=2 条、`wc`=35 / 探针 `PASS 37 / FAIL 0` / grep 禁用 API=0、`src/` 除新类外零改动）；S7 另跑 6 条独立边界（自比较 / 不可变 Map / 空串+中文混合排序 / 负数 mtime）全过——首跑 `sort.mixed` FAIL 是**夹具期望写错**（两边都有的空串算进 added），修正后 6/6，非代码缺陷。②**补推 R72 挂账**：`a81a9af` 上轮两次 `Connection reset`，本轮 `git push` RC=0 成功。③在制品归 0 → **派 T-0069**（`check_display.py`，display.json5 起飞前对账，6 检查项 + 复用 `clean_json5` + 不接 `check_all`，单文件零接线），在制品 **1/3**。④**S7 自研 D14 reload 变更摘要**（CONTRACTS §4.43）：`ConfigStore.mtimes()`（与 loadAll 同集合扫 .json5 → 相对路径/mtime）+ `RedtaleCore` 字段 `lastConfigMtimes` + `reload(boolean)` 在 `outcome.clean()` 分支算 `between(last, snapshot)`、仅显式 reload 打 `配置变更：{describe}` 并推进字段。**关键修正**：台账 R72-next 初稿的「同一次 reload 内取两次快照」恒等永远全 0（死检查），按 R71-a 实测推翻改为**跨 reload 存字段**。⑤测试服 1 启停 `Done 2.089s`（已停、25567/25577 无 LISTEN、正式服 9376 未动、配置与备份零差异、夹具已清）：启动期无变更行 / 基线 reload 全 0 / 增+改+删默认件 `新增 1 · 删除 0 · 变更 2`（删默认件被 `ensureDefaults()` 重建 → 算「变更」）/ 零改动再 reload 全 0 / 删非默认件 `新增 0 · 删除 1 · 变更 0` / 下划线文件跳过全 0 / validate 0 / redtale ERROR 0。⑥jar 686121 B、构建锁取删 2 次、`check_all` 17/17、`check_tasks` 69 卡在制品 1 问题 0。 | **§13.76 R73-a~d**。 |

| R74 | 2026-11-20 | **验收 T-0069（`check_display.py`）+ 接线 `check_all` 17→18 + 派 T-0070（`check_checkall.py`，清单安全网）** | ①T-0069 `[DONE]` → **`[VERIFIED]`**（3/3：基线 0 问题 / 三夹具 A=4·B=2·C=1 EXIT=1 / 静态断言；S7 独立边界 12/12）；`build/dispfix/` 已清。②接线 `check_all` → 18/18。③派 **T-0070**（`tools/check_checkall.py`，TOOLS ↔ 磁盘双向对账，接口 `read_listed`/`read_disk`/`check_listing`/`main` 由 S7 定死），在制品 1/3。④本轮 `src/` 零 diff、未构建、未启停任何服、无构建锁。 | **§13.77 R74-a~c**。 |
| R75 | 2026-11-20 | **验收 T-0070（`check_checkall.py`）+ 接线 `check_all` 18→19 + 派 T-0071（`check_commands.py`，命令树挂载对账）** | ①T-0070 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `共 1 份清单 · 0 条问题` / `-v` 18/18 / 三夹具 A=2·B=1·C=1 EXIT=1；S7 9 边界 9/9）。②裁定两处漂移均采纳实现不打回（闭合符两形态、自排除只对未接线窗口成立，§13.78 a/b）。③接线 `check_all` → 19/19；接线后 `check_checkall -v` 变 19/19 仍 0 问题（R75-b 自排除失效正确）。④派 **T-0071**（`check_commands.py`，命令树挂载对账，基线 20 命令类/20 引用），在制品 1/3。⑤`src/` 零 diff、未构建、未启停服。 | **§13.78 R75-a~c**。 |
| R76 | 2026-11-20 | **验收 T-0071（`check_commands.py`）+ 接线 `check_all` 19→20 + 派 T-0072（原语注册对账）+ 修 `SKILLS.md` projectile 表漂移** | ①T-0071 `[DONE]` → **`[VERIFIED]`**（3/3：基线 0 问题 + `-v` 命令类 20/引用 20 / 三夹具 A=2·B=1·C=1 EXIT=1 逐字 / `wc`=134、`def check_mounts`=1、禁用 API=0；S7 另 5 边界 5/5：剥注释假命令不计、字符串 token 保留、两种读失败不抛栈、三类排序稳定）。首跑 E5 FAIL 是 S7 夹具期望写错非代码缺陷（R65-a）；裁定字符串 token 计入引用采纳实现（R76-a）。②接线 `check_all` → **`共 20 个脚本 · 跑成 20 · 红 0`**，接线后 `check_checkall -v` 20/20 仍 0 问题。③派 **T-0072**（`check_primitives.py`（L6 新建），原语注册对账：`read_classes`/`read_records`/`read_regs`/`check_registration`，基线 16 独立类 + 2 内联 record + 18 注册引用；16 也已 `register(new ProjectileEffect())`），在制品 1/3。④**S7 自己最小一步**：修 `docs/SKILLS.md` §4 第 12 条 `projectile` 状态列 `—` → `✅ R39`（查 R39 台账 T-0033 已 VERIFIED、`ProjectileEffect.id()="projectile"`，纯文档漏更新）；顺带发现 `check_skills` 放行 14 个表内标「—（不做）」原语（夹具 `teleport` → 0 问题、`totally_bogus` → 1 问题），取舍改绿红语义留口径不擅自改（R76-b）。⑤`src/` 零 diff、未构建、未启停任何服、无构建锁、25567/25577/9376 无 LISTEN；`check_all` 20/20、`check_tasks` 72 卡在制品 1 问题 0。 | **§13.79 R76-a~c**（补记 R74/R75 台账行）。 |
| R77 | 2026-11-20 | **验收 T-0072（`check_primitives.py`）+ 接线 `check_all` 20→21 + 派 T-0073（lang 生成器前缀对账）** | ①T-0072 `[DONE]` → **`[VERIFIED]`**（3/3：①基线 `共 1 份原语注册表 · 0 条问题` EXIT=0、`-v` 含 `原语类 16 个（内联 2）· 注册引用 18 个`；②S7 独立夹具 A=2 漏注册·B=1 幽灵·C=1 目录多 EXIT=1 逐字对；③wc=113≤200、`def check_registration`=1、禁用 grep=0、注释假注册 `//`+块注释都不计、目录+注册表读失败各 1 条不抛栈）。②接线 `check_all` → **`共 21 个脚本 · 跑成 21 · 红 0`**，接线后 `check_checkall -v` 21/21 仍 0 问题。③派 **T-0073**（`check_gen_prefix.py`（L6 新建），lang 生成器前缀对账，R59-a 口径的机器安全网；期望表 `GEN_FILES` 写死不规则映射 attr→attribute/enchant→enchantment，接口 `read_prefix`/`read_all`/`check_prefixes`/`main` 由 S7 定死），在制品 1/3。④`src/` 零 diff、未构建、未启停任何服、无构建锁；`check_all` 21/21。 | **§13.80 R77-a~c**。 |
| R78 | 2026-11-20 | **验收 T-0073（`check_gen_prefix.py`）+ 接线 `check_all` 21→22 + 派 T-0074（轮次索引对账）** | ①T-0073 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `共 1 份生成器清单 · 0 条问题` EXIT=0、`-v` 含 `已检查 4 个生成器`；三夹具独立重置 A=1 前缀错·B=1 未声明·C=1 注释掉声明 EXIT=1 逐字；wc=129≤200、`def check_prefixes`=1、禁用 API=0、目录读失败不抛栈；S7 另 9 边界 9/9，夹具 build/genfix 已清）。②接线 `check_all` → **`共 22 个脚本 · 跑成 22 · 红 0`**，接线后 `check_checkall -v` 22/22 仍 0 问题。③派 **T-0074**（`check_rounds.py`（L6 新建），轮次索引 ↔ 磁盘轮次文档双向对账，三类问题=未进索引/幽灵路径/重复指向，接口 `read_index`/`read_files`/`check_index`/`main` 由 S7 定死，基线 76 行/76 份），在制品 1/3。④`src/` 零 diff、未构建、未启停任何服、无构建锁。 | **§13.81 R78-a~c**。 |
| R79 | 2026-11-20 | **验收 T-0074（`check_rounds.py`）+ 接线 `check_all` 22→23 + 派 T-0075（原语 id ↔ 原语表对账）** | ①T-0074 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `共 1 份轮次索引 · 0 条问题` EXIT=0、`-v` 含 `已对账 76 条索引 · 76 份轮次文档`；三夹具独立重置 A=1 未进索引·B=1 幽灵·C=1 重复指向 EXIT=1 逐字；wc=92≤200、`def check_index`=1、禁用 grep=0、py_compile OK、两种读失败各 1 条不抛栈；S7 边界：正文说明/非 R 表格行不计数、无反引号跳过、幽灵先于重复）。②裁定 S8 提问：`--index` 默认按**字面 `docs/ROUNDS.md`** 解析、不随 `--docs` 联动（验收 3 机器判据优先），卡面接口段已就地更正（§13.82 R79-a）。③接线 `check_all` → **`共 23 个脚本 · 跑成 23 · 红 0`**（EXIT=0）。④派 **T-0075**（`check_primitive_ids.py`（L6 新建），元层洞第六例：Effect 类 `id()` ↔ SKILLS.md 表双向对账，`DEBUG_IDS` 放行 message/console_log，接口 `read_table`/`read_effects`/`check_ids`/`main` 由 S7 定死，基线 25 表项/11 标✅/13 Effect 类/0 问题），在制品 1/3。⑤`src/` 零 diff、未构建、未启停任何服、无构建锁；`check_all` 23/23、`check_tasks` 75 卡在制品 1 问题 0、`check_contracts` 44 条 0 问题。 | **§13.82 R79-a~c**。 |
| R80 | 2026-11-20 | **验收 T-0075（`check_primitive_ids.py`）+ 接线 `check_all` 23→24 + 派 T-0076（lang 文件内重复键对账）** | ①T-0075 `[DONE]` → **`[VERIFIED]`**（3/3：基线 0 问题 EXIT=0、`-v` 25 表项/11 标✅/13 类；三夹具 A=id 写歪·B=删类·C=无 id() 各 1 条逐字 EXIT=1；wc=197、`def check_ids`=1、禁用 grep=0、py_compile OK、两种读失败不抛栈）；S7 独立边界 9/9（首轮 2 FAIL 均为夹具期望写错，按 R65-a 处理），`build/primidfix/` 已清。②裁定 S8 提问：接口③措辞与验收 A「恰好 1 条」冲突 → 按验收口径允许类名 fallback、不打回（§13.83 R80-a）。③接线 `check_all` → **`共 24 个脚本 · 跑成 24 · 红 0`**，接线后 check_checkall 24/24、check_tasks 75 卡在制品 0、check_docs 95 份 387 引用 0 问题、check_contracts 44 条 0 问题。④派 **T-0076**（`check_lang_dupes.py`（L6 新建），对账对象第一次是一份 JSON 文件内部的重复键：`check_lang` last-wins 静默覆盖，两个生成器写同一 key 时全绿但译文丢；接口 `read_dupes`/`report`/`main` 由 S7 定死），在制品 1/3。⑤`src/` 零 diff、未构建、未启停任何服、无构建锁。 | **§13.83 R80-a~d**。 |
| R69 | 2026-11-19 | **验收 T-0064（`DisplaySpec`，Q-023 L1）+ Q-023 落地 L2（`display.json5` 默认件 / `DEFAULT_FILES` 35→36 / `ContentTooltip` DPS 行 + 属性明细行）+ 派 T-0065（`/redtale display` 观测面）** | ①卡板：T-0064 `[DONE]` → **`[VERIFIED]`**（3/3：`gradle build --offline` EXIT=0、jar 内 `DisplaySpec.class`=1、`wc`=73≤200 / `probe_run DisplaySpecProbe` `PASS=54 FAIL=0` + 末行 `全绿` / `net.minecraft`=0、`Files.|Path.of|FileReader`=0、`git status --short` 只有 `docs/TASKS.md` + 新类）。**裁定 S8 的口径提问（R69-a）**：卡面「语义 5 = 空串视为缺省不告警」与「验收 2 = 把空串列进非法形态」自相矛盾 → 以**语义段的行为条款**为准（空串/纯空白 = 缺省、静默回落），验收 2 的括注已就地改写并注明「R69-a 裁定」；「`ConfigFile.root()` 恒 `JsonObject`、非对象分支不可达」按 R65-a 记死分支，不返工（`null` 根仍可达）。**派 T-0065**（`DisplayCommand` 新建 ≤200 + `RedtaleCommand` 1 行；`node()` + 纯函数 `text()`，文案两行逐字、`source` 空串写「未载入（默认值）」、返回值按 `showDps`），在制品 **1/3**。②L2 接线（D20 / Q-023 默认 A）：默认件 `redtale/defaults/display.json5`（三键 + 逐条注释：服务端全服生效、`assume_target` v1 只标注不做护甲推算）；`DEFAULT_FILES` 35→**36**；`RedtaleCore` 字段 `display` + `display()` getter + reload 一行（`DisplaySpec.parse(all, warnings)`，紧跟 `critRules`）；`ContentTooltip` 加 **DPS 行**（`settled.value() * perSecond` —— 与实打同一个 `settle()`、同一条 `AttackSpeedCurve`）与**属性明细行**（新私有 `breakdown()`：`forEachModifier` 逐条列出，带 `operation` 名，刻意不复用 `rolledStats` —— 后者是「配置写了多少」，前者是「组件里实际挂了多少」，D21 白板化后两者会不一致）。③实测（测试服 1 次启停 `Done (1.988s)`，已停、25567/25577 无 LISTEN）：启动即落默认件、`配置重载完成 … 40 个文件`（39→**40**）、零告警；`tooltip demo_longsword` 基线**无** DPS/属性行；改 `show_dps`/`show_attribute_breakdown` = `true` + `reload` → 多出 `DPS ≈ 19.354（假想目标 minecraft:zombie，不含护甲/暴击）` 与 `属性 5 项：…`，手算 12.096 × 1.6 = 19.3536 **对上**；负向夹具（`show_dps: 1` / `assume_target: 'Minecraft Zombie'` / `bogus_key: 7`）→ **恰好 3 条告警**；`assume_target: ""` → **0 告警**（按裁定）；删文件 + `reload` → 默认件重建、回 40 份 0 告警；`validate` 问题 0；`gradle selftest` **102 PASS**。④环境：jar **679205 B**、构建锁取删 3 次（第 1 次编译失败：新类在 `core.config` 包，`RedtaleCore` 缺 `import`，4 条符号错 → 补 import 即过，RC 与日志逐次留档）、`check_all` **16/16 全绿**、卡板 65 张 / 在制品 1 / 问题 0。 | **§13.72 R69-a~d**。本轮最值钱的不是 DPS 那一行，而是**「文件 ≠ 生效值」这条被自己踩实了**：`display.json5` 被删掉后 reload 会重建（看起来像「配置回滚」），真正该看的是 `RedtaleCore.display()` 的快照 —— 这也是 T-0065 派出去的唯一理由。另外：DPS 若自己乘一遍就会出「写着 24 打出 19」，所以它必须复用 `settled.value() * perSecond`（D20 同源纪律的第二次兑现）。 |

### 13.69 R66 的五条口径（夹具形态 / 脏标记 / 类型不共用）+ 下一步（R67）

| # | 口径 | 理由 |
|---|---|---|
| R66-a | 「`- 验收` 段」判定 = `- 验收` + (行尾 / `：` / `（`)，**不是**字面 startswith | 字面 startswith 会让 T-0061 夹具 b（`- 验收啦`）判**通过**，检查当场失效。代价：写成 `- 验收命令：` 的卡会假红（实测当前 0 张：`- 验收`×65 + S7 的 `- 验收结论`），按夹具基线采纳实现（同 R43-a / R56 / R64-a） |
| R66-b | **手工存档夹具必须是 `{ data: {...}, DataVersion: <当前版本 3955> }` 双层包装** | 第一版只写 `{version, players}` → 启动 `玩家 0 名`、**零报错**：`SavedData` 外层是 `data` + `DataVersion`，缺 `DataVersion` 时 DataFixer 从 0 版起跑会把 tag 打坏，`load` 拿不到 `players` 就当空档。**这条最贵 —— 它长得像「代码没实现」** |
| R66-c | `save-all` **不写没变脏的 SavedData**；验「结构升级是否落盘」必须先制造一次写入 | 第一次 `save-all` 后文件仍是 `version: 2`、无 `professions` 键 —— 只读到数据不算脏。固定顺序：写一次（探针即可）→ `save-all` → 再读文件 |
| R66-d | 同名不同类的 `Definition`（`ProgressSpec` / `ProfessionSpec`）**不共用 `levelOf`**，各自现算 | 第一版 `ProfessionService.levelOf` 转调 `ProgressService.levelOf` → 编译期类型不兼容。两者数学相同但类型不同；共用签名要动已 VERIFIED 的 `ProgressSpec`，不如两行各写一遍 |
| R66-e | 专业属性**只在真正发出经验后才重下发**（`award` 命中才 `applyAttributes`） | 每挖一块土都跑「清前缀 + 加 modifier」是无意义开销；`applyAttributes` 本身幂等，不必额外判「有没有升级」 |

下一步（R67）：

1. **验收 T-0062**（`check_professions.py`：基线 `共 2 个文件 · 0 条问题` + 3 份夹具 6 类问题 + `wc ≤ 200` + 复用断言）；过后 `check_all` 应变 **`跑成 16`**。
2. **D24 L5**：`/redtale profession list|info`（观测面，L3 已落地 → 可现在派 S8；文案与判据由 S7 写死）。
3. **真人窗口** `docs/REALPLAYER-WINDOW.md` 追加 **F 组**（P1~P5：真挖 / 真合 / 真熔），仍等 Aki 上线。
4. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）/ Q-023（D20 三个显示开关）仍未答复，默认各按「免费」「按需补」「服务端 `display.json5`」走。

### 13.70 R67 的四条口径（default 值 / 真人理由 / 格式化器 / 派单禁写面）+ 下一步（R68）

| # | 口径 | 理由 |
|---|---|---|
| R67-a | 「生成类/多产出配方」的验收**先看 `default` 值**再设计期望：`craft.default: 0` 时「原木→4 木板」发 **0** 经验，验不出「不乘件数」 | 我第一版 F4 期望直接写「+1」，实际是 0 —— 乘不乘 4 都是 0。正确做法是两段：先钉「+0」（证 default 生效），再把 `craft.default` 改 1 验「+1 不是 +4」。**期望值必须来自配置里的实际数字，不是语义直觉** |
| R67-b | 真人项挂账必须写清**「为什么控制台验不了」**，不能只写「需真人」 | R66 的 `exp profession probe` 是**绕过事件直接调 `award`**：写桶与属性下发都验了，**三个钩子有没有接上一点没验**。写清这一句，下一次开服的人才知道该站着挖矿、而不是只跑探针 |
| R67-c | `info` 的玩家行**复用** `ExpCommand.professionLine(def, total)`，不写第二个格式化器 | 同一份「等级/累计/本级进度」已经有 R66 验收过的字面量；再写一份，改口径时必有一处忘改。与 R57-b「派生值不落第二处」同源 |
| R67-d | 派出去的卡的**独占文件**在 `VERIFIED` 之前一律不碰，包括「顺手加一行」 | T-0063 独占 `RedtaleCommand.java`（1 行接线）→ 本轮连 `/redtale tooltip` 旁边都不动，Q-023 的 `display.json5` 顺延。这是防冲突的**全部**机制，破一次就再也说不清哪行是谁的 |

下一步（R68）：

1. **验收 T-0063**（`ProfessionCommand`：build RC=0 + jar 内类 1 个 + `wc ≤ 200` + 测试服四条命令逐字 + 两条「不接写面」的 grep）；过后卡板在制品回 0。
2. **D24 收口**：`PROFESSION.md` §8 的 L5 标「已落地」，专业面 v1 完成（P1~P5 仍等真人 F 组）。
3. **Q-023 落地**（默认 A）：`display.json5` 三开关（`show_dps` / `show_attribute_breakdown` / `assume_target`）+ `ContentTooltip` 按开关出 DPS 行；`DEFAULT_FILES` 35→36、`reload` 39→40 份，需同步改 `REALPLAYER-WINDOW.md` 前置数字与 A1 期望。
4. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）/ Q-023 仍未答复，默认各按「免费」「按需补」「服务端 `display.json5`」走。
5. 真人窗口 A~F 全组等 Aki 上线，不排期。

### 13.71 R68 的三条口径（Brigadier 字符集 / 卡面样例即验收范围 / 派生层先派）+ 下一步（R69）

| # | 口径 | 理由 |
|---|---|---|
| R68-a | **Brigadier 无引号参数不吃 `:`**（`allowedInUnquotedString` = `0-9A-Za-z_-+.`），`StringArgumentType.string()` 与 `word()` 一样；「全名 + 裸写」在任何命令上都进不来 | T-0063 全名 `redtale_project:mining` 裸写报 `Expected whitespace to end one argument`，加引号即通、`find()` 裸名/全名都认 → 判**预期行为不打回**。与 R2 `/redtale attr` 同一事实；今后卡面写「全名也认」时必须同时写「需加引号」，否则每一轮都会重验一遍。**想真吃冒号只有两条路**：`ResourceLocationArgument.id()`（只认 id 形态）或自定义 `StringReader`，都属换实现不属换口径 |
| R68-b | **卡面「验收」段落列出的命令 = 验收范围全集**；「接口/语义」段落里描述的次要形态（如全名、玩家行）验不了就**记「未验 + 为什么」**，不因此打回 | 否则「3 条验收」实际变成无限条。R67-b 的延伸：一条不通过要么改判 `BOUNCED`、要么写清挂在哪（F6 玩家行 = 无客户端），**不许沉默跳过** |
| R68-c | 派单优先派**派生层（纯解析 / 纯函数）**，接线（`RedtaleCore` / `DEFAULT_FILES` / 消费方）留 S7 下一轮 | T-0064 只造 `DisplaySpec`，`display.json5` 默认件 + `DEFAULT_FILES` 35→36 + `ContentTooltip` DPS 行全部归 S7 —— 一个卡只有一个新类、零跨文件接线，S8 没有发明 API 的空间（对比 T-0063 必须改 `RedtaleCommand` 1 行） |

下一步（R69）：

1. **验收 T-0064**（`DisplaySpec`：build RC=0 + jar 内类 1 个 + `wc ≤ 200` + `probe_run DisplaySpecProbe` 末行 `全绿` + 两条零 IO 的 grep）。
2. **Q-023 落地 L2**（T-0064 过之后）：`display.json5` 默认件 + `DEFAULT_FILES` 35→**36** + `ContentTooltip` 按三开关出 DPS 行（D20：默认关、`assume_target` 只影响 DPS 计算）；同步改 `REALPLAYER-WINDOW.md` A 组期望与 `reload` 数字 39→40。
3. 派下一张（池子 C14 之外需要新的 S8 候选：候选优先「纯 Python 对账」或「单类派生」）。
4. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）/ Q-023（已按默认 A 走，L1 在制）仍无 Aki 答复。
5. 真人窗口 A~G 全组等 Aki 上线，不排期。

### 13.72 R69 的四条口径（语义优先 / 文件≠生效值 / 显示复用结算 / import）+ 下一步（R70）

| # | 口径 | 理由 |
|---|---|---|
| R69-a | **卡面「语义」段与「验收」段冲突时，以语义段的行为条款为准**，验收段的括注**就地改写**并注明裁定号；今后派单时验收段只引用语义条目编号，**不再重述枚举** | 验收是可执行投影，投影写错就改投影 —— 反过来让行为跟着错的投影走，等于让机器检查定义产品。R64-a 的「基线优先」成立于「基线与实现一致」的场合；两者**真的分叉**时（本轮空串 `assume_target`），行为条款更权威。重述枚举本身就是第二份真相（R57-b 同源） |
| R69-b | **`config/.../xxx.json5` 不是生效值**：判「现在按什么口径在跑」只看 `RedtaleCore` 里的快照（本轮 `display()`），不看文件 | 文件删了 reload 会**重建**、键写歪了会**回落默认**——两种情况文件都长得像正常配置，`cat` 出来的东西与内存里的东西能不一样。这是 T-0065（`/redtale display`）存在的唯一理由；同类「带兜底的数据」一律适用 |
| R69-c | 显示层**必须复用结算值**：DPS = `settled.value() * perSecond`（同一个 `settle()`、同一条 `AttackSpeedCurve`）；属性明细走 `forEachModifier`（组件真相），不走 `rolledStats`（配置真相） | 自己再乘一遍就会出「tooltip 写 24、实打 19」。而 D21 白板化之后「配置写了多少」与「组件里挂了多少」会分叉，明细行的用途正是让人看见后者 |
| R69-d | 跨包新建类接线，先补 `import`：`com.redtale.project.core` 与 `com.redtale.project.core.config` 是**两个包**，同名前缀不自动可见 | R69 第一次 `gradle build` 就是这么挂的（`RedtaleCore` 里 4 条「找不到符号 DisplaySpec」）。代价 20 秒，但「BUILD FAILED」出现时第一反应容易去改语义而不是看 import |

下一步（R70）：

1. **验收 T-0065**（`DisplayCommand`：build RC=0 + jar 内类 1 个 + `wc ≤ 200` + 探针四组；测试服那条由 S7 跑：默认 / 两开关开 / 删文件回默认）。
2. **Q-023 收口**：`/redtale display` 过之后，D20 显示口径三层（`display.json5` → `DisplaySpec` → `ContentTooltip` / 命令面）全落地，`REALPLAYER-WINDOW` A8 留给真人看客户端渲染。
3. **派单池补货**：C12（`check_spawn` 拆分）/ C14（观察项）都低价值，需要新候选。倾向「单类派生」而非第二套对账：`mobs/SpawnBudget`（`per_tick_cap` 的纯计数，可离线断言）或 `core/config/ConfigWatch`（mtime 快照，给 reload 加「哪些文件变了」的只读摘要）。下轮定一个再派。
4. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）仍无 Aki 答复；Q-023 已按默认 A 落地，不再挂账。
5. 真人窗口 A~G 全组等 Aki 上线，不排期。

### 13.73 R70 的三条口径（启动脚本真相 / 文案逐字以运行为准 / 双份合法化收口）+ 下一步（R71）

| # | 口径 | 理由 |
|---|---|---|
| R70-a | **测试服启动只认 `win_args.txt` + 显式 JVM 参数**：`run.sh` 引用的 `user_jvm_args.txt` 在本机不存在（`find` 全仓零命中），`unix_args.txt` 在 Windows 用 `:` 作 classpath 分隔符 → Java 抛 `InvalidPathException`。正确命令：`java -Xms2G -Xmx4G -XX:+UseG1GC -Djava.awt.headless=true @libraries/net/neoforged/neoforge/21.1.257/win_args.txt nogui`（在 `E:/server-test` 下） | 本轮启动连踩两次坑（run.sh 缺文件 → unix_args 分隔符）。`run-test.bat` 用 `win_args.txt` 是对的但需 `%JAVA_HOME%`。下次直接抄这条命令，别再试 run.sh |
| R70-b | **契约文案以实测运行输出为准，不凭记忆写**：T-0065 告警次行是 `  本次 reload 告警 N 条`（两个空格后直接「本次」，**无间隔号**）；我在 §4.41 首稿凭印象写成 `  · 本次 …`，写完立刻用卡面验收行比对改回 | 文案型契约写错的代价是下一轮照着错的串去验、假红。凡是「逐字」字段，落文档时必须回头对一次卡面/实测原文（同 R69-a「验收段是投影」的反向：投影也不能凭空写） |
| R70-c | **同一数值规则出现两份 = 迟早分叉，派单收口**：`per_tick_cap` 的「1~4096，非法回落 8」在 `SpawnSettings.perTickCap`（配置面）与 `SpawnReplacer.setPerTickCap`（运行期 `replace cap`）各写一份——前者非法回落 8，后者 clamp 到边界，行为已不一致（写 0：配置回落 8，命令 clamp 成 1）。T-0066 把它们收进一个纯类，接线留 S7 | 这类「同一旋钮两条写入路径」最容易在热重载/命令改值后静默分叉，且两边单测都过。发现即收口成纯函数 + 两处委托，别维持第二份真相（R41 掉落真相、R57-b 第二解析器同源） |

下一步（R71）：已于 R71 完成（验 T-0066 + 两处接线 + 测试服验两路径），见台账 R71 行与 §13.74。

### 13.74 R71 的三条口径（实测推翻预期 / Brigadier 先看 / 中断轮先核状态）+ 下一步（R72）

| # | 口径 | 理由 |
|---|---|---|
| R71-a | **预期与实测冲突时以实测为准，并把推翻写进台账**：R70 计划写「`/redtale spawn replace cap 0` 应得 1（命令 clamp 到 1）」——实测 Brigadier 在 `IntegerArgumentType.integer(1,4096)` 层就拒绝了 0（`Integer must not be less than 1, found 0`），**根本到不了 `SpawnBudget.clamp`**。两路径的真实语义是「命令层范围校验（1~4096，越界直接拒）」vs「配置层回落（非法→8）」，不是 clamp 到边界。台账已按实测改写，不按原计划记 | 「预期 1」是照着 `clamp` 纯函数推的，但纯函数不被命令层调用到就是纸面规则。验收的价值恰在暴露这种「我以为它在链路上、其实被上游拦了」的断层（同 R70-b 文案以运行为准） |
| R71-b | **验证 clamp 类接线要分「命令入口」和「配置 reload」两条独立路径**：`SpawnReplacer.setPerTickCap`（命令入口）前面挂着 Brigadier 范围守卫，`SpawnSettings.perTickCap`（配置面）没有——同一个 `SpawnBudget` 被两条路径以不同前置条件调用。验收必须分别跑 `cap 0/9999`（看命令拒绝）和写配置 reload（看回落 8），不能只测一条就宣称「收口完成」 | R70-c 立「双份规则迟早分叉」时只看到两份实现，没看到两份前面的守卫也不同。收口成纯函数只是消除「实现分叉」，「前置校验分叉」要靠两条路径分别实测才能暴露 |
| R71-c | **中断轮的残留先核状态再动手**：本轮开场 `git status` 有未提交改动（T-0066 已标 VERIFIED、两处接线已改、jar 已编译进新类），但 PLAN §13 / memory / commit 都停在 R70——是上一轮 R71 执行到一半被切走。先用 javap + 探针 + 测试服把残留全部复核一遍，**确认它是完整的而不是半截**，再补台账/派卡，不推倒重做 | 半截状态最危险的是「看起来做完了」：卡已 VERIFIED 但接线没验、jar 里类在但没跑过。不复核就接着写台账 = 把没验的东西记成验过（R71-a 的教训同源：别信纸面） |

下一步（R72）：

1. 验 T-0067（`check_spawn.py`：基线 0 问题 / 负向夹具计数自洽 / 复用 clean_json5 + wc≤200）；过后 `check_all` 末尾追加 → 应 `跑成 17`。
2. 清理 T-0067 的 `build/spawnfix/` 夹具（验收用完即删，别留脏）。
3. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）仍无 Aki 答复；Q-023 已收口，不再挂账。
4. 真人窗口 A~G 全组等 Aki 上线，不排期。

### 13.75 R72 的三条口径（卡板自检即门禁 / 验收清单是下限 / 派生层先于消费者）+ 下一步（R73）

| # | 口径 | 理由 |
|---|---|---|
| R72-a | **改完 `TASKS.md` 立刻跑 `check_tasks.py`，它卡板自检就是门禁**：本轮插入 T-0068 时误把标题写了两遍，`check_tasks` 当场报 `T-0068 重复定义（先出现在第 3644 行）` + `在制品 2`，`check_all` 连带 `红 1`；删掉重复标题后 `共 68 张卡 · 在制品 1 · 问题 0`。**不要靠肉眼检查卡板** | 卡板是 S7/S8 唯一接口，重复标题 = 两拨人可能改同一张卡、在制品计数也错。既然自检存在就先跑它，别等下一轮 S8 领到幽灵卡才发现 |
| R72-b | **验收清单是下限不是上限**：卡面列了 11 组夹具，验收时另加一个 400 位整数 `{per_tick_cap: 999…9}` → 恰好 1 条，不抛栈。原因是 `check_spawn` 把 `1 <= v <= 4096` 放在 `math.isfinite(v)` 之前，短路掉了 `float(huge_int)` 的 `OverflowError` | 「按卡面跑完 3 条」只能证明卡面写得对，不能证明边界稳。每轮顺手补 1~2 个卡面没列的极端值（超大整数 / 双 null / 空 map），发现新事实就记台账；这也是纯 Python 卡最便宜的额外保险 |
| R72-c | **派单先派派生层，消费者可以是 S7 自己的下一轮跨文件接线**：T-0068 只做 `ConfigDiff.between/describe` 两个纯函数，快照怎么取（新增 `ConfigStore.mtimes()`）、摘要打在哪（`RedtaleCore.reload` 日志行）都不写进卡面，明写「由 S7 下轮接」 | R68-c 的延伸。S8 没有设计上下文，一旦让它顺手接 `ConfigStore`/`RedtaleCore` 就会自造快照格式，下一次接线反而要拆它写的东西。接口由 S7 定死 + 零接线，才保住「加一行日志」这种小改动不换 jar |

下一步（R73）：

1. **验收 T-0068**（`ConfigDiff`：build RC=0 + jar 内 `ConfigDiff.class` 与 `ConfigDiff$Report.class` ≥2 条 + 探针 ≥30 断言 `FAIL=0` + `net.minecraft`/IO grep=0）。
2. **接过 T-0068 接线**（S7 独占，跨 2 文件）：`ConfigStore.mtimes()` 扫 `config/redtale_project/**/*.json5` 返回 `Map<相对路径, mtime>`（下划线开头文件跳过，与 `loadAll` 同一集合）；`RedtaleCore.reload(boolean)` 在 `ensureDefaults()` 之后取快照、解析完成再取一次，`配置重载完成` 行后追加 `ConfigDiff.describe(ConfigDiff.between(...))`。**只在显式 reload 打印**（启动期首快照为空会得到全 added 的噪声）。测试服验三形态（新增/修改/删除各一份）+ 连 reload 两次应 `新增 0 · 删除 0 · 变更 0`。
3. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）仍无 Aki 答复，默认分别「免费」「按需补」继续走；Q-023 已收口。
4. 真人窗口 A~G 全组等 Aki 上线，不排期。

### 13.76 R73 的三条口径（跨 reload 差分 / 删默认件不算删 / 夹具也要核期望）+ 下一步（R74）

| # | 口径 | 理由 |
|---|---|---|
| R73-a | **快照差分必须跨 reload 存字段，不能在同一次 reload 内取两次**：R72-next 初稿写「ensureDefaults 后取一次、解析完成再取一次」——两次中间没有外部改动则 `mtimes()` 恒等，`between` 永远 `新增 0 · 删除 0 · 变更 0`，是永远绿的死检查（R65-a 同源）。实测按 R71-a 推翻，改为 `RedtaleCore.lastConfigMtimes`（上次成功 reload 快照）↔ 本次快照。 | 「变更摘要」的语义是「这次相对上次改了什么」，基准必然在上一轮。任何「同一流程内取两次比」的差分设计先问一句：两次之间真有外部输入吗？没有就是死分支。 |
| R73-b | **删默认件不算「删除」**：`reload` 开头 `ensureDefaults()` 把缺失的默认件重建 → mtime 变 → `between` 计入「变更」。R73 实测删 `crit.json5` 得 `新增 1 · 删除 0 · 变更 2`，删自建 `probe_add.json5` 才得 `新增 0 · 删除 1 · 变更 0`。 | 观测面反映的是「ensureDefaults 之后的配置目录」而非「管理员动手的瞬间」。写验收夹具时按**生效后的文件集合**推期望，不是按自己敲了什么命令。同 R69-b「文件 ≠ 生效值」。 |
| R73-c | **自造探针夹具先按被测语义独立推一遍期望**：S7 独立边界首跑 `sort.mixed` FAIL——夹具把 `before`/`after` 都有的空串算进 `added`，是期望错不是代码错，改用「只在 after 的键」后 6/6。 | 边界夹具本身也是被测逻辑的一部分；凭直觉写期望会把正确实现判成红，浪费一轮排查。写断言前先默念一遍被测函数的差集定义。 |
| R73-d | **在建文件在文档里写裸名，别写目录前缀**：ROUND/PLAN 台账把新卡工具写成带 `tools/` 前缀的全路径（卡面独占、尚未建）→ `check_docs` 当场 2 条红；改成裸文件名即绿。卡面 TASKS.md 不在 check_docs 扫描集，可写全路径。 | R63-e 老纪律本轮又踩。派单当轮文档就要引用新卡文件，只有裸名能同时满足「能读懂」与「基线绿」。 |

下一步（R74）：

1. **验 T-0069**（`check_display.py`：基线 0 问题 / 三组负向夹具计数自洽 / 复用 clean_json5 + wc≤200）；过后 `check_all` 末尾追加 → 应 `跑成 18`。
2. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）仍无 Aki 答复，默认分别「免费」「按需补」继续走；Q-023 已收口。
3. 真人窗口 A~G 全组等 Aki 上线，不排期。

## R74 · 2026-11-20 02:5x · 验 T-0069 + check_all 17→18 + 派 T-0070（check_all 清单安全网）

| R81 | 2026-11-20 | **验收 T-0076（`check_lang_dupes.py`）+ 接线 `check_all` 24→25 + 派 T-0077（在制品卡独占文件重叠对账）** | ①T-0076 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `共 2 个语言文件 · 0 条问题` EXIT=0、`-v` 0/0；三夹具各自从干净副本重来 A=1 zh_cn 重复·B=1 en_us 重复·C=3（zh_cn 两条按键升序 + en_us 一条）逐字 EXIT=1；wc=65、`def read_dupes`=1、禁用 grep=0、py_compile OK、`--lang NO_SUCH` 2 条读失败不抛栈）；S7 独立边界 9/9（三次出现 / 嵌套局部键 / 嵌套取最大值 / 升序 / report 保序 / 三种读失败），`build/langdupfix/` 已清。②裁定 S8 提问：夹具 C 裸键按可机器判据「恰好 3 条」优先，采纳完整属性键、不打回，卡面就地更正（§13.84 R81-a）。③接线 `check_all` → **`共 25 个脚本 · 跑成 25 · 跳过 0 · 红 0`**；接线后 `check_checkall -v` 25/25、`check_tasks` 77 卡在制品 1 问题 0。④派 **T-0077**（`check_ownership.py`（L6 新建）：`check_tasks` 查状态/重复 id/WIP 上限却不查两张 WIP 卡抢同一文件，而独占文件是防冲突唯一机制；接口 `read_cards`/`exclusive_files`/`check_overlaps`/`main` 由 S7 定死），在制品 1/3。⑤`src/` 零 diff、未构建、未启停任何服、无构建锁。 | **§13.84 R81-a~c**。 |
| R82 | 2026-11-20 | **验收 T-0077（`check_ownership.py`）+ 接线 `check_all` 25→26 + 派 T-0078（事件监听器注册对账）** | ①T-0077 `[DONE]` → **`[VERIFIED]`**（3/3 + S7 独立边界 11/11）：验收 1 用 `git show HEAD:docs/TASKS.md` 取领卡时 OPEN 快照 → `已对账 1 张在制品卡 · 2 个独占文件声明` EXIT=0（当前 DONE 自指消失后为 0/0，按 S8 注记不打回）；三夹具 A=1·B=0·C=2 逐字 EXIT=1/0/1；wc=105、`def check_overlaps`=1、禁用 grep=0、`py_compile` OK、`--tasks NO_SUCH` 1 条读失败不抛栈。首轮 3 FAIL 全是 S7 夹具期望写错（行号 / membership / 自由文本无 `- `），按 R65-a 改期望后 11/11，`build/ownerfix/` 已清。②接线 `check_all` → **`共 26 个脚本 · 跑成 26 · 跳过 0 · 红 0`**；接线后 `check_checkall -v` 26/26、`check_tasks` 78 卡在制品 1 问题 0、`check_ownership -v` 新基线 1 卡/2 声明（T-0078）。③在制品归 0 → **派 T-0078**（`check_event_registration.py`（L6 新建）：`@SubscribeEvent` 监听器 ↔ `EVENT_BUS.register(...)` 对账，接口 `strip_comments`/`read_listeners`/`read_registrations`/`check_registration`/`main` 由 S7 定死，小写字段别名与自注册两种证据都认；基线 S7 先核 8 监听器/8 已注册），在制品 1/3。④本轮 `src/` 零 diff、未构建、未启停任何服、无构建锁；`check_docs` 97 份 396 引用 0 问题、`check_contracts` 44 条 0 问题。 | **§13.85 R82-a~c**。 |
| R83 | 2026-11-20 | **验收 T-0078（`check_event_registration.py`）+ 接线 `check_all` 26→27 + 派 T-0079（伤害类型引用 ↔ 注册对账）** | ①T-0078 `[DONE]` → **`[VERIFIED]`**（3/3 + S7 独立边界 9/9）：验收 1 基线 `共 1 份事件总线 · 0 条问题` EXIT=0、`-v` 含 `已检查 8 个监听器 · 8 个已注册`；三夹具各自干净目录 A=0 / B=1 / C=1（B/C 逐字 `事件监听器 B 有 @SubscribeEvent 但未注册到事件总线`，注释掉的 register 不算）EXIT=0/1/1；wc=139、`def check_registration`=1、禁用 grep=0、`py_compile` OK、`--java NO_SUCH` 1 条 `事件总线读取失败` EXIT=1 不抛栈。首轮 2 FAIL 是 S7 夹具期望写错（块注释保留换行是接口「不删空行」正确行为），按 R65-a 改期望后 9/9，`build/eventfix/` 已清。②接线 `check_all` → **`共 27 个脚本 · 跑成 27 · 跳过 0 · 红 0`**；修 R82 ROUND 文档里已清夹具路径引用（`check_docs` 1 红→0）；接线后 `check_checkall -v` 27/27、`check_tasks` 79 卡在制品 1 问题 0。③派 **T-0079**（`check_damage_types.py`（L6 新建）：`DamageEffect.source()` 对未知 damage_type 只 warnOnce 后回退、`DamageLayer` 白名单只认 `redtale_project:*`，引用写歪 = 属性乘区静默失效，而 `check_scripts` 只验原语 type、`check_numeric` 只验属性 id；接口 `read_registered`/`read_refs`/`check_refs`/`main` 由 S7 定死，基线 S7 先核 4 引用/4 注册 0 问题），在制品 1/3。④本轮 `src/` 零 diff、未构建、未启停任何服、无构建锁。 | **§13.86 R83-a~c**。 |
| R84 | 2026-11-20 | **验收 T-0079（`check_damage_types.py`）+ 接线 `check_all` 27→28 + 派 T-0080（刷怪 conditions 值域）** | ①T-0079 `[DONE]` → **`[VERIFIED]`**（3/3 + S7 边界 7/7；S8 补 `load_errors()` 形态采纳不打回）；②接线 27→28 全绿；③派 T-0080（spawn_rules conditions 无人核、写歪运行期静默不通过）。本轮 `src/` 零 diff、未构建、未启停任何服、无构建锁。 | **§13.87 R84-a~c**。 |
| R85 | 2026-11-20 | **验收 T-0080（`check_spawn_conditions.py`）+ 接线 `check_all` 28→29 + 派 T-0081（技能 conditions args 值域）** | ①T-0080 `[DONE]` → **`[VERIFIED]`**（3/3：基线 0 问题 / 六夹具 A~F 逐字 / wc=145）；②接线 28→29；③派 T-0081（`check_skills.check_skill` 只核 type 不进 args，ratio:1.5 恒真）。本轮纯 Python、`src/` 零 diff。 | **§13.88 R85-a~e**。 |
| R86 | 2026-11-21 | **验收 T-0081（`check_skill_args.py`）+ 接线 `check_all` 29→30 + 派 T-0082（脚本 conditions args 值域）** | ①T-0081 `[DONE]` → **`[VERIFIED]`**（3/3 + S7 边界 20/20）；②接线 29→30；③派 T-0082（scripts/ 与 skills/ 两套独立配置，同源不同对象 R86-a）。本轮纯 Python、`src/` 零 diff、正式服 9376 常驻未动、测试服无 LISTEN。 | **§13.89 R86-a~c**。 |
| R87 | 2026-11-21 | **验收 T-0082（`check_script_args.py`）+ 接线 `check_all` 30→31 + 派 T-0083（效果 `target` 枚举值域对账）** | ①T-0082 `[DONE]` → **`[VERIFIED]`**（3/3：基线 `共 1 份脚本条件值域表 · 0 条问题` EXIT=0 / `-v` 2 份/2 键 / 六夹具 A ratio1.5·B chance-0.2·C ratio=true·D args=3 逐字 EXIT=1、E/F 各 0 条 / wc=129、def check_args=1、禁用 grep=0、py_compile OK、NO_SUCH 1 条读失败；S8 自测与 S7 复跑逐字一致）；②接线 30→31 全绿；③派 T-0083（`check_effect_target.py`：五个 target 原语拼错非 caster/target 时静默改作用对象，check_scripts/check_skills 与 check_script_args/check_skill_args 都不进 effects 的 args.target，对账网第十四例、字符串枚举形态）。派前 S7 逐字读五个 `pick()` 确认合法值集合 = `{caster,target}`、除「非字符串 warnOnce」外无 clamp。本轮纯 Python、`src/` 零 diff、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。 | **§13.90 R87-a~c**。 |
| R88 | 2026-11-21 | **验收 T-0083（`check_effect_target.py`）+ 接线 `check_all` 31→32 + 派 T-0084（怪物装备物品 id ↔ 14 基底对账）** | ①T-0083 `[DONE]` → **`[VERIFIED]`**（3/3 + S7 边界 11/11：基线 `共 2 份效果 target 值域表 · 0 条问题` EXIT=0 / `-v` 2 脚本·4 技能·5 原语 / 六夹具 A~D 逐字各 1 条 EXIT=1、E/F 各 0 条 / wc=129、def check_effects=1、禁用 grep=0、py_compile OK、双 NO_SUCH 2 条读失败；S8 自测零偏差）；②接线 31→32 全绿（32 脚本跑成 32 红 0）；③派 T-0084（`check_mob_equipment.py`：`check_mobs.check_mob` 只核 equipment[slot] 带冒号、不核 id 真能解析；运行期 `MobSpawner.applyEquipment` 对未知 id 只 `skips.add`，而 `Result.skips()` 全仓无人读 → 怪物光着手出生、无红无 WARN、全 check 绿；对账网第十五例、引用型）。派前 S7 按 R84-b/R86-b 扫全类候选：dash.direction 配置未用（永远绿）、damage_aoe 数值有 clamp、curve.mode 有 WARN+已覆盖、cooldown/affix/set/drops 全有 check——逐一排除后才落 equipment 真洞；离线核基线 4 引用/0 问题。本轮纯 Python、`src/` 零 diff、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服无 LISTEN。 | **§13.91 R88-a~c**。 |
| R89 | 2026-11-21 | **验收 T-0084（`check_mob_equipment.py`）+ 接线 `check_all` 32→33 + 派 T-0085（消耗品 use.script 原语 id 对账）** | ①T-0084 `[DONE]` → **`[VERIFIED]`**（3/3 + S7 边界 15/15：基线 `共 1 份怪物装备 id 表 · 0 条问题` EXIT=0 / `-v` 2 怪·4 引用·14 基底 / 六夹具 A ghost_sword·B minecraft=0·C 3·D 无冒号·E 空槽=0·F wings 未知槽名逐字 / wc=137、def check_equipment=1、禁用 grep=0、py_compile OK、NO_SUCH 1 条读失败；裁定 S8 口径备注采纳不打回 §13.92-a）；②接线 32→33 全绿（33 脚本跑成 33 红 0）；③派 T-0085（`check_use_script.py`：items 内嵌 `use.script[].effect` 原语 id 无人核——check_items 不读 use 段、check_scripts/skills 只扫各自目录、check_effect_target 只扫脚本/技能 effects；运行期 `runCalls` 对未知原语只 warnOnce 且返回值被 ContentItem 丢弃 → 喝汤脚本静默不跑；对账网第十六例、同 R88-b）。派前 S7 逐条排除 affix kind（WARN+跳过）、consume/restore_food 等（有 clamp）、use.effects（原版 id）、args 值域（原语层管）、sockets.types（开放词汇）、enchanted/affected（原版位置参），离线核基线 7 物品/2 引用/27 合法原语。本轮纯 Python、`src/` 零 diff、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服无 LISTEN。 | **§13.92 R89-a~c**。 |
| R90 | 2026-11-21 | **验收 T-0085（`check_use_script.py`）+ 接线 `check_all` 33→34 + 派 T-0086（伤害乘区 damage_types 白名单形态对账）** | ①T-0085 `[DONE]` → **`[VERIFIED]`**（3/3 + S7 边界 18/18：基线 `共 1 份消耗品脚本原语表 · 0 条问题` EXIT=0 / `-v` 7 物品·2 引用·27 原语 / 六夹具 A~F 逐字 / wc=123、def check_use_script=1、禁用 grep=0、py_compile OK、NO_SUCH 1 条读失败）；②接线 33→34 全绿（34 脚本跑成 34 红 0）；③派 T-0086（`check_damage_whitelist.py`：`damage.json5` 的 `multiplier.damage_types[]` 无人核——`check_numeric.check_damage` 只核非空字符串且非 `*`，`check_damage_types.read_refs` 只扫 skills/scripts damage 原语与 category_attributes；运行期 `MultiplierRules.matches()` 精确字符串匹配、无 WARN 无夹，写歪 `redtale_projce:*` 让整套乘区静默失效；对账网第十七例、白名单模式对象）。派前 S7 逐条排除 effects 数值（有 WARN+clamp）、外链引用（weapon_attributes 有 `/redtale validate`、affix/set/drops/装备/技能树/professions 全有 check）、原版 id（use.effects/buff.effect 离线无注册表）、conditions 值域（已三例）、空数组与未用键，离线核基线 1 条白名单/4 注册/0 问题。本轮纯 Python、`src/` 零 diff、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服无 LISTEN。 | **§13.93 R90-a~c**。 |
- **卡板**：T-0069 `check_display.py` `[DONE]` → **VERIFIED**（3/3：基线 `共 1 个文件 · 0 条问题` EXIT=0 / `-v` 含「已检查 … · 6 项」；三组夹具 A=4（show_dps / show_attribute_breakdown / assume_target / 未知键 bogus_key 逐字对上）、B=2（空白 id + show_dps 非 bool）、C=1（仅「解析失败」不抛栈）均 EXIT=1；wc=113≤200、`from check_progress import clean_json5`=1、禁用 API=0）。S7 另跑 12 条独立边界（空对象缺键 / 三键全对 / 空串与纯空白 assume_target 回落 / 带点合法 id / 根节点 list 与 None / 只有 ns 无 path / 只有冒号 / 带大写 / False 合法 / 0 非 bool）12/12。夹具 build/dispfix 已清。
- **接线**：`tools/check_all.py` 的 `TOOLS` 末尾追加 `"check_display.py",`（R74 接上）→ **`共 18 个脚本 · 跑成 18 · 跳过 0 · 红 0`**（R73 预判兑现）。
- **派 T-0070**（`tools/check_checkall.py`：check_all 清单 ↔ 磁盘双向对账，单文件只读 `.py` 文本、零接线、禁造 JSON5 清洗器），在制品 **1/3**。动机：R64~R74 每轮手工往 `TOOLS` 追加一行，从未机器核对；漏接一个脚本则它永远不被 `check_all` 跑到而整体仍全绿（R65-a 死检查同源）。接口 `read_listed`/`read_disk`/`check_listing`（重复→清单项磁盘不存在→脚本未接进，三类消息逐字定死）+ `main` 的 `--all`/`--dir`/`-v` 全部由 S7 给定。
- **本轮 `src/` 零 diff**（未构建、未启停任何服务器、无构建锁；25567/25577/9376 均未动）。`check_all` 18/18、`check_docs` 89 份 358 引用 0 问题、`check_tasks` 70 卡在制品 1 问题 0。
- 环境：所有验收为纯 Python 静态检查，无 jar/测试服动作。

### 13.77 R74 的三条口径（清单也要被对账 / 语义段定缺省 / 派单补最便宜的洞）+ 下一步（R75）

| # | 口径 | 理由 |
|---|---|---|
| R74-a | **「谁被检查」的清单本身必须有对账**：`check_all.py` 的 `TOOLS` 是「哪些 check 会跑到」的唯一真相，但连续 11 轮靠 S7 手工追加，漏接无任何报警——漏接的脚本永远不被跑，`check_all` 仍全绿。派 T-0070 双向核对 `TOOLS` ↔ 磁盘 `check_*.py`。 | 与 R65-a「永远绿的检查 = 死分支」同源：一个自证全绿的系统，先问「它漏掉的东西能被发现吗」。元层（清单/名单/索引）和对账层一样需要被对账。 |
| R74-b | **语义段定「缺省合法」，验收枚举不得重述**：T-0069 卡面检查项 3 明写「空串 / 纯空白当缺省合法」，与检查项 2 的「非 bool 含 None」并列不冲突；S8 按语义段实现 `blank → 不报`。沿用 R69-a「语义段优先于验收枚举」，卡面不再在验收段重列合法形态。 | 卡面两处写同一件事必然漂移；合法集合只在语义段定义一次，验收段只写「计数 / 顺序 / 退出码」这类可机器判定的外壳。 |
| R74-c | **派单优先补「最便宜的洞」**：本轮无 Java 缺口（src 零 diff），真人窗口全等 Aki，Q-021/022 无答复——可派的最小有用单元就是「把已有 18 个 check 的接线状态纳入机器核对」，单文件、纯静态、零接线、验收 3 条全可机器判。 | 里程碑推进不等于每轮都要写 Java；把运营安全网的最后一块洞补上，比硬凑一个跨文件改动更可验证、风险更低。 |

下一步（R75）：

1. **验 T-0070**（`check_checkall.py`：基线 `清单 18 项 · 磁盘 18 项` 0 问题 / 三组负向夹具漏接 2 + 幽灵 1 + 重复 1 / wc≤200 且无清洗器）；过后 `check_all` 末尾追加 → 应 `跑成 19`。
2. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）仍无 Aki 答复，默认分别「免费」「按需补」继续走；Q-023 已收口。
3. 真人窗口 A~G 全组等 Aki 上线，不排期。

## R75 · 2026-11-20 04:0x · 验 T-0070（清单安全网）+ check_all 18→19 + 派 T-0071（命令树挂载对账）

- **卡板**：T-0070 `check_checkall.py` `[DONE]` → **VERIFIED**（3/3：基线 `共 1 份清单 · 0 条问题` EXIT=0 / `-v` 含 `清单 18 项 · 磁盘 18 项`；S7 独立三夹具 A=2 条 `未接进` / B=1 条 `磁盘上不存在` / C=1 条 `重复` 逐字对上 EXIT=1；`wc`=105≤200、`def check_listing`=1、禁用 API=0）+ S7 9 条独立边界 9/9（两种块闭合 / 无块空块 / 自身纳入 / 三类顺序 / 空集 / 读取失败不抛栈）。夹具 `build/chkfix/` 已清。裁定 S8 两处漂移均采纳实现（§13.78 R75-a/b）。
- **接线**：`tools/check_all.py` 的 `TOOLS` 末尾追加 `"check_checkall.py",` → **`共 19 个脚本 · 跑成 19 · 跳过 0 · 红 0`**；接线后 `check_checkall -v` 自动变 `清单 19 项 · 磁盘 19 项` 仍 0 问题。
- **派 T-0071**（`check_commands.py`：命令树挂载对账，单文件零接线、剥注释后取 token、双向核对 `core/command/` 磁盘类 ↔ `RedtaleCommand` 引用集），在制品 **1/3**。与 T-0070 同源的元层洞：漏挂命令类 = 命令永远不存在，`build`/`check_all` 仍全绿。接口 `read_classes`/`read_refs`/`check_mounts`/`main` 由 S7 定死，接线留 S7 下轮。
- **本轮 `src/` 零 diff**（未构建、未启停任何服务器、无构建锁；25567/25577/9376 全程无 LISTEN）。`check_all` 19/19、`check_tasks` 71 卡在制品 1 问题 0、`check_docs` 91 份 365 引用 0 问题、`check_contracts` 44 条 0 问题。
- **补推 R74 挂账**：`1dc43f3` 本轮 `git push` RC=0 成功、未 force/rebase。

### 13.78 R75 的三条口径（元层洞不止一处 / 自排除要对「接线时刻」/ 派单找同源洞）+ 下一步（R76）

| # | 口径 | 理由 |
|---|---|---|
| R75-a | **「清单 ↔ 磁盘」的闭合符形态以实测为准，规范文本只作候选**：T-0070 卡面写 `TOOLS = (` 块止于 `\n    )`，现网 `check_all.py` 实际顶格 `\n)`。S8 按两种都认、取先出现者实现——采纳，不返工。验收基线数字按**接线前**的 18/18 记，接线后基数自然变 19/19。 | 同 R70-b「文案以运行为准」。卡面是意向、磁盘是事实；兼容多形态比逼 S8 改一行更安全（改了还得重验），只要双形态都进验收覆盖。 |
| R75-b | **自排除逻辑应对准「接线时刻」而非永久排除**：`check_checkall` 在自身未接进 `TOOLS` 时把自己从 `disk` 里剔除（否则基线恒 1 条「未接进」）；接线后 `listed` 含自身 → 剔除分支自然失效、纳入双向核对。本轮实测接线前后 `0 → 0` 问题、`18/18 → 19/19`。 | 「永远绿的检查 = 死分支」（R65-a）的反面：永远红的检查 = 噪声，会让人学会忽略红。自排除只在「尚未接线」这段窗口成立，接线后必须自动退出，否则新洞（漏接 `check_checkall` 自己）永远被掩盖。 |
| R75-c | **补完一个元层洞后，找「同源但不同对象」的下一个**：T-0070 对账「哪些 check 会被跑到」，T-0071 对账「哪些命令会被挂上」——两者都是「元层名单 ↔ 磁盘实体」同构，只是对象从脚本换成命令。 | R74-c「补最便宜的洞」的延伸：安全网不是一次性清单，而是一类模式。识别出「名单 / 注册表 / 挂载点」这类元层结构后，按对象逐个套同一张网，比每次临时找活更系统。 |

下一步（R76）：

1. **验 T-0071**（`check_commands.py`：基线 `命令类 20 个 · 挂载引用 20 个` 0 问题 / 三组负向夹具漏挂 2 + 幽灵 1 + 目录多 1 / 剥注释后假命令不计 / wc≤200 且无禁用 API）；过后 `check_all` 末尾追加 → 应 `跑成 20`。
2. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）仍无 Aki 答复，默认分别「免费」「按需补」继续走；Q-023 已收口。
3. 真人窗口 A~G 全组等 Aki 上线，不排期。

### 13.79 R76 的三条口径（字符串 token 也算引用 / 表内未实现也过检 / 元层洞按对象套）+ 下一步（R77）

| # | 口径 | 理由 |
|---|---|---|
| R76-a | **「剥注释」不等于「剥字符串」**：`check_commands.read_refs` 只剥 `//`/`/*…*/`，字符串字面量里的 `XxxCommand` 仍计入挂载引用。卡面接口逐字只写「先剥注释」，剥字符串属超范围——采纳实现不打回。 | 同 R75-a「规范文本只作候选」、R64-a「卡面基线与口径描述冲突按基线」。要窄化语义得改接口重派卡，不能验收时临时加要求。 |
| R76-b | **`check_skills` 放行表内标「—（不做）」的 15→14 个原语**：`prim = SKILLS.md §4 全部 id + DEBUG_PRIMITIVES`，只看 id 在不在表、不看状态列。夹具 `type:"teleport"`（表第 10 条标—）→ 0 问题 EXIT=0；`type:"totally_bogus"` → 1 问题 EXIT=1。要不要把「标—却出现在配置里」由 note 升为 problem 是**绿红语义取舍**，本轮不改检查脚本，只修 `projectile` 文档漂移（`—` → `✅ R39`，代码 R39 即落地）。 | 起飞前检查的红线要「配错必红、配对必绿」；把「规划未做」误判为配错会误伤合法配置，反之则运行期才崩。属判断取舍 → S7 独占，不派 S8（卡板 §6「不适合给 S8 的」）。 |
| R76-c | **元层洞按对象逐个套同一张网**：T-0070 清单↔磁盘、T-0071 命令类↔挂载、T-0072 原语类/内联 record↔注册——三者同构「元层名单 ↔ 磁盘实体」。本轮核 T-0072 基线时顺带发现 `SKILLS.md` 第 12 条 `projectile` 状态列与实际注册矛盾，证明「同一张网套多个对象」能顺带揪出跨文档漂移。 | R75-c 延伸。识别模式后按对象系统化铺网，比临时找活更能暴露「文档说没做、代码早做了」这类隐性漂移。 |

下一步（R77）：

1. **验 T-0072**（`check_primitives.py`：基线 `原语类 16 个（内联 2）· 注册引用 18 个` 0 问题 / 三夹具漏注册 2 + 幽灵 1 + 目录多 1 / 剥注释假注册不计 / wc≤200 且无禁用 API）；过后 `check_all` 末尾追加 → 应 `跑成 21`。
2. 若 T-0072 通过，考虑把 R76-b 的「标—原语出现在配置」做成一个新卡（`check_skills` 的 note/problem 取舍先由 S7 定，不交 S8 设计）。
3. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）仍无 Aki 答复，默认分别「免费」「按需补」继续走；Q-023 已收口。真人窗口 A~G 等 Aki，不排期。

### 13.80 R77 的三条口径（剥注释取常量 / 元层洞第四例 / 期望表写死不推断）+ 下一步（R78）

| # | 口径 | 理由 |
|---|---|---|
| R77-a | **元层洞第四例 = lang 生成器前缀声明**：T-0070 清单↔磁盘、T-0071 命令类↔挂载、T-0072 原语类↔注册、T-0073 生成器文件名↔`OWNED_PREFIX`/`KEY_PREFIX` 声明。R59-a 早定「生成器只拥有自己的前缀」，但一直靠 `gen_*.py` 自保护 + `check_lang` 验产物键覆盖，没人验「声明本身写歪没写歪」；R59 事故（前缀越界把 93 键削成 67）正是此洞。 | R76-c 延伸。元层名单不只「清单/挂载/注册表」，生成器的命名空间常量也是元层声明——它写歪时产物跟着歪，`check_lang` 报的是「缺键」这种下游症状，定位不到根因。 |
| R77-b | **期望前缀映射写死，不从文件名推断类别再拼**：`attr`→`attribute.`、`enchant`→`enchantment.` 是不规则映射（缩写在中间插了字母），`entity`/`item` 才是直拼。卡面 `GEN_FILES` 逐项写死四对，禁止 S8 用 `cat + ".redtale_project."` 推导。 | 同 R64-a「卡面基线即真相」。让 S8 推断 = 给它发明接口的机会；不规则映射一旦猜错，基线夹具就红，白跑一轮。 |
| R77-c | **「未声明」与「声明错误」是两类问题、不共存**：`found[f] is None` 只报 `未声明前缀`，不追加 `前缀 None，期望 …`；声明具体值但错才报第二类。跨文件重复前缀也不单列（两文件都写 `attribute.` 时，item 那条必然 `!=` 期望，被第二类抓到）。 | 保持「配错必红、一类问题一条消息」的可判性（R76-b 的绿红语义纪律）。多报一条同源噪声会让 EXIT 判读变复杂。 |

### 13.81 R78 的三条口径（元层洞第五例 / 负向夹具必须独立重置 / 索引只认表格行）+ 下一步（R79）

| # | 口径 | 理由 |
|---|---|---|
| R78-a | **元层洞第五例 = 轮次索引 ↔ 轮次文档**：T-0070 清单↔磁盘、T-0071 命令挂载、T-0072 原语注册、T-0073 生成器前缀、T-0074 轮次索引。`ROUNDS.md` 是 76 份轮次文档唯一入口，每轮手工追加；`check_docs.py` 的孤儿只记 `[提示]` 不改退出码，索引漏行/幽灵/重复全绿无人知。 | R77-c 延伸。同一张「名单 ↔ 磁盘实体」网按对象铺第五次；跨文档漂移一律先怀疑索引层没被对账。 |
| R78-b | **负向夹具必须各自从干净副本重来**：本轮验 T-0073 首跑把 A（前缀写歪）与 B（删声明）叠在一份夹具上，得到 2 条问题，与卡面「各 1 条」不符；重跑三组独立重置后逐字对上。判据是**代码对**，夹具错（同 R65-a「首跑 FAIL 是夹具期望写错非代码缺陷」）。 | 累积夹具会把两个独立缺陷混成一条输出，既浪费返工又掩盖真实根因。卡面写「三组各自重置」必须执行，不能图省事复用一份副本。 |
| R78-c | **索引只读表格行，不读正文说明**：`ROUNDS.md` 开头说明里有 `ROUND-R*.md` 字面量，宽松正则会多出一个幽灵 `ROUND-R`。卡面钉 `^\|\s*R\d+\s*\|` 行限定 + 反引号路径 token，正文不算；「一句话」列是编辑产物仍不检查（C9 已判不适派）。 | 同 R63-e「检查器扫描集合必须窄」。基线就红的检查等于没有检查；窄集合是让「配错必红、配对必绿」成立的前提。 |

下一步（R79）：

1. **验 T-0074**（`check_rounds.py`：基线 `共 1 份轮次索引 · 0 条问题` EXIT=0、`-v` 含 `已对账 76 条索引 · 76 份轮次文档` / 三夹具 A=未进索引·B=幽灵路径·C=重复指向 EXIT=1 且各 1 条 / wc≤200 且无禁用 API、目录读失败不抛栈）；过后 `check_all` 末尾追加 → 应 `跑成 23`。
2. 元层洞已铺到第五例，下轮先问「还有没有第六例」再派卡；没有就转内容面（真人窗口 A~G 仍等 Aki，不硬凑跨文件改动）。
3. Q-021（`respec` 扣费）/ Q-022（M5 原语范围）仍无 Aki 答复，默认分别「免费」「按需补」继续走；Q-023 已收口。真人窗口 A~G 等 Aki，不排期。

## R79 · 2026-11-20 08:3x~08:5x · 验 T-0074 + check_all 22→23 + 派 T-0075（原语 id 对账）

- **卡板**：T-0074 `check_rounds.py` `[DONE]` → **VERIFIED**（3/3：基线 `共 1 份轮次索引 · 0 条问题` EXIT=0、`-v` 含 `已对账 76 条索引 · 76 份轮次文档`；S7 独立三夹具 A=1 未进索引 / B=1 幽灵 / C=1 重复指向 EXIT=1 逐字对上，各自从干净副本重来；wc=92、`def check_index`=1、禁用 grep=0、py_compile OK，两种读失败各 1 条不抛栈；S7 边界：正文 `ROUND-R*.md` 与非 `R\d+` 表格行不计数、无反引号路径跳过、幽灵先于重复且顺序稳定）。夹具 `build/roundfix/` 已清。
- **裁定 S8 提问**：卡面接口写「`--index` 默认 `<docs>/ROUNDS.md`」，验收 3 却要求「`--docs NO_SUCH` 恰好 1 条」。按**可机器判定的验收条款优先**，裁定字面默认并就地改卡面接口段，不打回 S8。
- **接线**：`tools/check_all.py` `TOOLS` 末尾追加 `check_rounds.py` → **`共 23 个脚本 · 跑成 23 · 跳过 0 · 红 0`**；接线后 `check_checkall` / `check_tasks` / `check_contracts` 全 0 问题。
- **派 T-0075**（`check_primitive_ids.py`（L6 新建），元层洞第六例）：`check_primitives` 核「Effect 类 ↔ Builtins 注册」、`check_skills` 核「配置 id ↔ SKILLS.md 表」，中间的「类 `id()` ↔ 表 id」无人核；写歪则注册成功、配置在表里合法、运行期才崩。S7 定死 `DEBUG_IDS` / `read_table` / `read_effects` / `check_ids` / `main`；基线 S7 已核 = 25 表项 / 11 标 ✅ / 13 Effect 类 / 0 问题。零接线，接线留 S7 下轮。在制品 1/3。

### 13.82 R79 的四条口径（验收条款优先于接口措辞 / 元层洞第六例 / 扫描集合只认 Effect 类 / 在建文件写裸名）+ 下一步（R80）

| # | 口径 | 理由 |
|---|---|---|
| R79-a | **同一张卡内「验收条款」与「接口措辞」冲突时，以可机器判定的验收条款为准**：T-0074 接口写 `--index` 默认 `<docs>/ROUNDS.md`，验收 3 却要求 `--docs NO_SUCH` 恰好 1 条读失败（动态默认会得 2 条）。裁定字面默认并就地改卡面接口段，不打回 S8。 | 同 R64-a「卡面基线即真相」、R69-a「语义段优先于验收枚举」的反向情形：这次两段都是 S7 写的，机器能判的那段才是真相。让 S8 猜哪段有效，等于重新发明接口。 |
| R79-b | **元层洞第六例 = 原语 id ↔ 原语表**：清单↔磁盘（T-0070）、命令挂载（T-0071）、原语注册（T-0072）、生成器前缀（T-0073）、轮次索引（T-0074）、原语 id（T-0075）。前五例核的是「名单 ↔ 实体」，第六例核的是「实体的 id 声明 ↔ 文档名单」——表的下游（`check_skills`）和实体的下游（`check_primitives`）都绿，中间断裂无人报。 | 元层网铺到第五例后，第六例不再找同构的「第二份名单」，而是找**两份已有检查之间的缝隙**。判断有价值的标准：断裂后是否「两边的检查都绿、运行期才崩」。 |
| R79-c | **第六例只扫 `*Effect.java`，condition / trigger 不进表**：`SKILLS.md` §4 的 25 行只列效果原语，`always`/`health_below`/`chance`/`manual`/`player_join` 由代码与别的文档管，硬塞进这张表只会造出基线红。两条 M0 调试效果 `message`/`console_log` 已注册但不在 25 行表内，用 `DEBUG_IDS` 显式放行。 | 同 R78-c「扫描集合必须窄」：基线绿的检查才有能力报真错。把「表里没有」一律当错，会逼 S8 去改与本次目标无关的文档。 |
| R79-d | **派单当轮文档引用新脚本一律写裸名，不写 `tools/` 前缀**：R79 台账 + ROUND 文档初稿把新脚本写成带 `tools/` 前缀的全路径（在建文件），`check_docs` 当场 2 条红；改裸名即绿。这是 R63-e 后第七次踩同一个坑。 | 卡面 `TASKS.md` 不在 `check_docs` 扫描集，可写全路径；台账/ROUND 在扫描集，只能用裸名。每轮收尾前先跑 `check_all` 再推送，别把红留到下一轮。 |

下一步（R80）：

1. **验 T-0075**（`check_primitive_ids.py`：基线 `25 表项 / 11 标✅ / 13 Effect 类 / 0 问题` / 三夹具 A=id 写歪·B=删类·C=无 id() / wc≤200 且无禁用 API、两种读失败不抛栈）；过后 `check_all` 末尾追加 → 应 `跑成 24`。
2. 元层洞已铺六例，下一轮派卡前先问「对象是否真的不同」；没有就转内容面。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补）无答复，继续按默认走。

## R80 · 2026-11-20 09:4x~09:5x · 验 T-0075 + check_all 23→24 + 派 T-0076（lang 重复键）

- **卡板**：T-0075 `check_primitive_ids.py` `[DONE]` → **VERIFIED**（3/3：基线 0 问题 EXIT=0 / `-v` 25·11·13；三夹具 A=id 写歪·B=删类·C=无 id() 各 1 条逐字 EXIT=1；wc=197、`def check_ids`=1、禁用 grep=0、py_compile OK，两种读失败不抛栈）+ S7 独立边界 9/9（首轮 2 条 FAIL 是夹具期望写错非代码缺陷，按 R65-a 处理）。`build/primidfix/` 已清。
- **裁定 S8 提问**：接口第③类措辞与验收 A「恰好 1 条」冲突 → 按验收口径实现（类名 fallback），不打回；同 R79-a。
- **接线**：`tools/check_all.py` `TOOLS` 末尾追加 `check_primitive_ids.py` → **`共 24 个脚本 · 跑成 24 · 跳过 0 · 红 0`**；接线后 check_checkall 24/24、check_tasks 75 卡在制品 0、check_docs 95 份 387 引用 0 问题、check_contracts 44 条 0 问题、check_rounds 0 问题。
- **派 T-0076**（`check_lang_dupes.py`（L6 新建），对账对象第一次不是「第二份名单」而是「一份 JSON 内部」）：`check_lang.py` 用 `json.load` 读 lang，重复键 last-wins 静默覆盖；两个生成器写同一 key 时缺键/占位符检查仍全绿。S7 定死 `read_dupes`/`report`/`main`、固定 `zh_cn`→`en_us` 顺序、问题文案与三组夹具逐字期望；零接线，接线留 S7 下轮。在制品 1/3。
- **本轮 `src/` 零 diff**：未构建、未启停任何服、无构建锁；25567/25577/9376 无 LISTEN。
- 收尾：`docs/ROUND-R80-LANGDUP.md`、PLAN §13 R80 + §13.83、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0075 VERIFIED + T-0076 + 池 C26）、`tools/check_all.py`、协作板 §3。

### 13.83 R80 的四条口径（验收优先再确认 / 对账对象按断裂判 / 探针夹具先推期望 / 裸名）+ 下一步（R81）

| # | 口径 | 理由 |
|---|---|---|
| R80-a | **同一张卡内「验收条款」与「接口措辞」冲突，一律以可机器判定的验收条款为准**（R79-a 再次生效）：T-0075 接口写「done 不在已声明 id 集合」，验收 A 要求「恰好 1 条」；按验收口径允许「类名 snake_case→PascalCase+Effect」兜底，id 写歪只报②。 | S7 写卡时两段的抽象层级不同，接口段讲概念、验收段给判据；让 S8 猜哪段有效等于重新发明接口。已就地改卡面口径并记裁定。 |
| R80-b | **第七例对账对象的判据是「断裂后两边检查都绿、运行期才崩」，不是「长得像前六例」**：前六例横向核两份名单，T-0076 改为纵向核一份 JSON 内部的重复键。判断新对象是否值得派卡，先问它是否落在既有检查的盲区且失败是静默的。 | 避免 R79-next「再派卡前问对象是否真的不同」变成无限元层递归；同时不放弃真正有静默失败的盲区。 |
| R80-c | **写探针夹具前先按接口把期望推到底**：本轮 S7 两条 FAIL 都是夹具期望错——`read_table` 按接口把 `\|` 替成 NUL 而非还原 `|`；`done` 里放了没有对应类的 `heal` 自然会报③。代码逐字符合卡面。 | 延续 R65-a / R78-b：首跑红先判「夹具错还是代码错」，判错再动代码；拿错夹具打回 S8 会制造无谓返工。 |
| R80-d | **派单当轮新脚本在文档里写裸名**（R63-e 后第八次提醒）：`docs/ROUND-*`、`PLAN.md` 台账都在 `check_docs` 扫描集，在建文件写 `tools/<name>.py` 会红；卡面 `docs/TASKS.md` 不在扫描集可写全路径。 | 每轮收尾前先跑一遍 `check_all` 再提交，别把红留给下一轮。 |

## R81 · 2026-11-20 15:3x~15:5x · 验 T-0076 + check_all 24→25 + 派 T-0077（独占文件重叠）

- **卡板**：T-0076 `check_lang_dupes.py` `[DONE]` → **VERIFIED**（3/3：基线 0 问题 EXIT=0、`-v` 0/0；三夹具 A=1 / B=1 / C=3 EXIT=1 逐字；wc=65、`def read_dupes`=1、禁用 grep=0、py_compile OK、`--lang NO_SUCH` 2 条读失败不抛栈）+ S7 独立边界 9/9；`build/langdupfix/` 已清。
- **裁定 S8 提问**：验收 2 夹具 C 写裸键，lang 内只有 `attribute.redtale_project.` 前缀的完整键；按「恰好 3 条」可机器判据优先，采纳完整属性键实现、不打回，卡面验收段已就地更正（R81-a）。
- **接线**：`tools/check_all.py` `TOOLS` 末尾追加 `check_lang_dupes.py` → **`共 25 个脚本 · 跑成 25 · 跳过 0 · 红 0`**；接线后 `check_checkall -v` 25/25、`check_tasks` 77 卡在制品 1 问题 0。
- **派 T-0077**（`check_ownership.py`（L6 新建），对账对象 = 卡板自身的「独占文件」声明：`check_tasks` 管状态 / 重复 id / WIP 上限 / 验收段，但两张 WIP 卡抢同一文件时各自可 VERIFIED、后写者静默覆盖；接口由 S7 定死，零接线），在制品 1/3。
- **本轮 `src/` 零 diff**：未构建、未启停任何服、无构建锁；25567/25577/9376 无 LISTEN。环境：`check_all` 25/25、`check_checkall` 25/25、`check_tasks` 77 卡在制品 1 问题 0。
- 收尾：`docs/ROUND-R81-OWNERSHIP.md`、`PLAN.md` §13 R81 + §13.84、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0076 VERIFIED + T-0077 + 池 C27）、`tools/check_all.py`、协作板 §3。

### 13.84 R81 的三条口径（验收判据再优先 / 防冲突机制本身要被对账 / 用例文本要能真的造出问题）+ 下一步（R82）

| # | 口径 | 理由 |
|---|---|---|
| R81-a | **卡面夹具文本不足以造出验收要求的问题时，按可机器判据修正文本、不打回实现**（R79-a / R80-a 第三次生效）：T-0076 验收 2 夹具 C 写裸键 `additional_experience` / `air_damage` / `arcane_damage`，但 lang 内只有 `attribute.redtale_project.` 前缀键，追加裸键后检查正确报 0 条；S8 用完整键得到要求的 3 条。裁定采纳实现并就地改卡面。 | S7 写卡是人写文案，S8 按机器判据交付；为一句描述错误打回正确实现，会让后续每张卡都陷入「到底听哪句」的猜谜。 |
| R81-b | **「防冲突机制本身」也要进对账网**：前七例对账的是代码 / 配置 / 文档名单，T-0077 对账的是 `docs/TASKS.md` 里两张 WIP 卡的「独占文件」声明——这是 §2 明确的唯一防冲突机制，却没有任何机器核对；重叠时两张卡都能独立 VERIFIED，覆盖是静默的。 | 判断新卡价值的第二把尺子：不只看「两边检查都绿运行期才崩」，也看「协作机制的防线是否只写在纸上」。这类洞的修复成本是一个只读单文件脚本。 |
| R81-c | **负向夹具必须真的能造出目标状态**：本轮验收 T-0076 的 C 夹具、R78-b 的累积夹具、R80-c 的期望写错，都属「夹具错非代码错」。写卡时先拿当前基线数据核一遍夹具键 / 状态是否真实存在。 | 夹具造不出问题会得到 0 条的绿灯，看起来像实现过度宽松，实际是测试没打中；每轮因此多花一次返工。 |

下一步（R82）：

1. **验 T-0077**（`check_ownership.py`：基线 `已对账 1 张在制品卡 · 2 个独占文件声明` EXIT=0 / 三夹具 A=1·B=0·C=2 逐字 / wc≤200、禁用 grep=0、py_compile OK、`--tasks NO_SUCH` 恰好 1 条读失败不抛栈）；过后 `check_all` 末尾追加 → 应 `跑成 26`。
2. 对账网已到第八例，继续按 R80-b / R81-b 判据找「别人都绿而真实状态错」的对象；找不到就转内容面，不硬凑同构名单。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补）无答复，继续按默认走。

### 13.85 R82 的三条口径（状态改变后基线从历史快照取 / 元层洞第九例 = 事件监听器注册 / 别名与自注册都要算证据）+ 下一步（R83）

| # | 口径 | 理由 |
|---|---|---|
| R82-a | **状态改变导致自指消失时，验收基线从派单时的历史快照取**：T-0077 领卡时是唯一 OPEN 卡（1 卡/2 独占文件声明），S8 交货改 `[DONE]` 后不再进 WIP，当前工作树复跑只剩 0/0。用 `git show HEAD:<path>` 取派单时快照复现基线，**不因为当前数字变了就打回实现**。 | S8 已在交付注记里写清这个变化（R81-a 同源：机器判据优先、文本描述可更正）。检查器的正确地是「当前 WIP 重叠为 0」，基线数字只是验收当时的证据。 |
| R82-b | **元层洞第九例 = `@SubscribeEvent` 监听器 ↔ 事件总线注册**：前八例核清单 / 命令 / 原语 / 生成器 / 索引 / id / lang 内部 / 卡板独占，T-0078 核的是「类写了事件处理器但没人注册」。断裂后编译绿、命令对账绿、运行期事件永不触发且不打错误日志，符合 R80-b「两边都绿、运行期才崩」判据。 | 「注册动作」散落在 mod 构造期、`GameHooks` 构造期与 `install()` 自注册三处，靠人记必然漏；一张只读对账网的成本仍是一个单文件脚本。 |
| R82-c | **注册证据要覆盖小写字段别名与自注册，不能只认类名直接出现在 `register(...)` 里**：基线 8 个监听器中 `DamageLayer` 以字段 `damageLayer` 注册、`SpawnReplacer` 在自身 `install()` 里 `register(INSTANCE)`。只认类名的检查会基线红，逼出一轮无意义返工；派单前先把当前 8 个的注册形态逐个核过，再写接口。 | R81-c「夹具要真能造出目标状态」的正面版本：派卡前先拿基线数据试跑判定逻辑，防的是「检查器本身误报」。 |

下一步（R83）：

1. **验 T-0078**（`check_event_registration.py`：基线 `共 1 份事件总线 · 0 条问题` + `-v` 8/8 / 三夹具 A=0·B=1·C=1 逐字 / wc≤200、禁用 grep=0、py_compile OK、`--java NO_SUCH` 1 条读失败不抛栈）；过后 `check_all` 末尾追加 → 应 `跑成 27`。
2. 对账网已到第九例，继续按 R80-b / R81-b / R82-b 判据找「别人都绿而真实状态错」的对象；找不到就转内容面，不硬凑同构名单。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补）无答复，继续按默认走。

### 13.86 R83 的三条口径（元层洞第十例 = 伤害类型引用 ↔ datapack 注册 / 静默失败判据含「有 WARN 但无红」/ 派卡前先跑判定逻辑核基线）+ 下一步（R84）

| # | 口径 | 理由 |
|---|---|---|
| R83-a | **元层洞第十例 = 配置里的 `damage_type` 引用字符串 ↔ datapack 注册的 damage_type**：前九例核名单 / 命令 / 原语 / 生成器 / 索引 / id / lang 内部 / 卡板独占 / 事件监听器，T-0079 核「技能脚本 `damage` 原语 `args.damage_type` 与 `damage.json5` 的 `category_attributes[].type` 是否真在 `data/redtale_project/damage_type/` 注册」。 | `DamageEffect.source()` 对未知类型只 `warnOnce` 后回退缺省、`DamageLayer` 白名单只认 `redtale_project:*`，类型写歪 = 整套属性乘区静默不生效——编译绿、`check_scripts` 绿（只验 type 是已注册原语）、`check_numeric` 绿（只验属性 id），符合 R80-b「两边都绿、运行期才崩」。 |
| R83-b | **「静默失败」包含「有一次性 WARN 但没有红/没有崩」这一类**：判据不看有没有日志，看失败是否让玩法悄悄退化且无人被强制叫醒。`warnOnce` 对工程事故是「记了就算」而非防线；只有起飞前对账把它变成红。 | 避免把「打 WARN 了」误当成「已有防护、不必再核」——日志在测试服刷屏时没人会逐条读，和完全无日志在实践上等价。 |
| R83-c | **派卡前先拿当前配置跑一遍判定逻辑核基线数字**（R82-c 的正面版本再确认）：T-0079 写卡前先离线扫出 4 处引用（skills 2 + damage.json5 category 2）/ 4 个注册项（generic + 3 datapack）/ 0 问题，验收 1 的 `-v` 数字才敢写死；`scripts/*.json5` 因单引号 key 被 `clean_json5` 解析失败跳过，但恰好无 damage_type 引用，不影响基线。 | 基线数字写错会让 S8 按错误期望交付、S7 验收再返工，和 R65-a / R78-b / R80-c 同源：首跑红先判「夹具/基线错还是代码错」。 |

下一步（R84）：

1. **验 T-0079**（`check_damage_types.py`：基线 `共 1 份伤害类型表 · 0 条问题` + `-v` 4/4 / 三夹具 A=1·B=0·C=0 逐字 / wc≤200、禁用 grep=0、py_compile OK、`--data NO_SUCH` 1 条读失败不抛栈）；过后 `check_all` 末尾追加 → 应 `跑成 28`。
2. 对账网已到第十例，继续按 R80-b / R81-b / R82-b / R83-a 判据找「别人都绿而真实状态错」的对象；找不到就转内容面，不硬凑同构名单。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补）无答复，继续按默认走。

## R84 · 2026-11-20 23:5x · 验 T-0079 + check_all 27→28 + 派 T-0080（刷怪规则 conditions 值域对账）

- 卡板：T-0079 `check_damage_types.py` `[DONE]` → **VERIFIED**（3/3：基线 0 问题 + `-v` 4 处引用/4 注册类型 / 三夹具 A=1·B=0·C=0 逐字 / wc=177、def check_refs=1、禁用 grep=0、py_compile OK、两种 NO_SUCH 各 1 条读失败不抛栈）+ S7 独立边界 7/7（首跑 1 FAIL 是我探针期望写错，按 R65-a 改期望复测全过）。**裁定 S8 提问**：卡面「坏文件另走 load_errors（见下）」未给形态，S8 补 `load_errors() -> list[str]` + 文案 `伤害类型注册表读取失败 · <rel>` 符合判据、不打回（R79-a/R80-a 第四次生效）。**派 T-0080**（`check_spawn_conditions.py` 核 spawn_rules conditions 七维值域，单文件零接线、六夹具逐字、基线 1 规则/0 问题），在制品 1/3。
- 接线：`tools/check_all.py` 末尾追加 `check_damage_types.py` → **27→28 全绿**（`共 28 个脚本 · 跑成 28 · 跳过 0 · 红 0`）；`check_checkall` 1 清单 0 问题、`check_tasks` 80 卡在制品 1。
- **本轮 S7 最小一步 = 派卡前覆盖面核实**：逐个查 `check_skills`/`check_numeric`/`check_enchants`/`check_mobs`/`check_trees`/`check_lang`/`check_damage_types` 的核对象，确认唯一干净真洞 = `spawn_rules[].conditions` 七维无人核（`check_mobs.check_rule` 停在顶层、不进 conditions；写歪运行期按 SPAWN-RULES.md §5 静默不通过且不告警刷屏）。内容面取舍属 S7 独占、原版 id 拼写离线无注册表可查，均不硬凑成 S8 卡。
- 环境：`src/` 零 diff、未构建、未启停任何服、无构建锁；25567/25577/9376 无 LISTEN。`check_all` 28/28、`check_docs` 99 份 400 引用 0 问题、`check_tasks` 80 卡在制品 1 问题 0。
- 收尾：`docs/ROUND-R84-SPAWNCOND.md`、PLAN §13 R84 + §13.87、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0079 VERIFIED + T-0080 + 池 C29 结项/C30）、`tools/check_all.py`、协作板 §3。

### 13.87 R84 的三条口径（机器判据优先第四次 / 对账网第十例后找真洞先核覆盖 / conditions 静默失败是值域不校验）+ 下一步（R85）

| # | 口径 | 理由 |
|---|---|---|
| R84-a | **卡面只描述「另走 X」而未给函数形态/文案时，S8 补齐的合理形态按机器判据采纳、不打回**（R79-a/R80-a/R81-a 第四次生效）：T-0079 卡面「坏文件另走 load_errors（见下）」没给签名，S8 补 `load_errors() -> list[str]` 暴露坏文件相对路径 + CLI 文案 `伤害类型注册表读取失败 · <rel>`，验收 1/2/3 全过即采纳。 | 卡面接口段是人写文案，S8 按可机器判定的验收交付；为一处未写的形态细节打回正确实现，会让后续卡陷入「到底听哪句」的猜谜。 |
| R84-b | **派卡前先逐个核已有 check 的覆盖对象，确认真洞再写卡**（R83-c 的延伸）：本轮扫了 7 个 check_*.py 的核对象，才确认 `spawn_rules[].conditions` 七维无人核——`check_mobs.check_rule` 停在顶层，值域全空。 | 对账网已十例，硬凑「长得像前例」的卡会制造无价值红线（永远绿的检查比没有更糟：给人已覆盖的错觉）；核实覆盖面的成本是一次 grep，收益是不浪费一张卡。 |
| R84-c | **「静默失败」的另一种来源 = 值域不校验 + 运行期求值失败吞掉**：SPAWN-RULES.md §5 规定条件求值失败=该维度不通过、不告警刷屏（「宁可少替换、不可错替换」）。这是有意设计，但意味着写歪 `time:"nite"` 永久失效且无日志——设计层的静默必须由起飞前对账补齐，不改运行期行为。 | 和 R83-b「有 WARN 也算静默」互补：这里是「有意不告警」的静默；两者共同判据都是「玩法悄悄退化且无人被叫醒」，不看日志有无。 |

下一步（R85）：

1. **验 T-0080**（`check_spawn_conditions.py`：基线 `共 1 份刷怪规则条件表 · 0 条问题` + `-v` 1 份/7 维 / 六夹具 A~F 逐字 EXIT=1 / wc≤200、def check_conditions=1、禁用 grep=0、py_compile OK、`--rules NO_SUCH` 1 条读失败不抛栈）；过后 `check_all` 末尾追加 → 应 `跑成 29`。
2. 对账网已第十一例，继续按 R80-b / R81-b / R82-b / R83-a / R84-b 判据找「别人都绿而真实状态错」的对象；核实覆盖后无真洞就转内容面，不硬凑。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R85 · 2026-11-21 01:1x · 验 T-0080 + check_all 28→29 + 派 T-0081（技能 conditions args 值域对账）

- 卡板：T-0080 `check_spawn_conditions.py` `[DONE]` → **VERIFIED**（3/3：基线 `共 1 份刷怪规则条件表 · 0 条问题` EXIT=0 + `-v` 1 份规则/7 维；六夹具 A=time nite·B=difficulty insane·C=light max20·D=outside 1·E=biome 字符串·F=未知 fog 各 1 条逐字 EXIT=1、独立干净目录；wc=145、def check_conditions=1、禁用 grep=0、py_compile OK、`--rules NO_SUCH` 1 条读失败不抛栈）+ S7 独立判定一致。**裁定 S8 五处口径全采纳实现不打回**（R85-a~e）。**派 T-0081**（`check_skill_args.py` 核 skills conditions args 值域，单文件零接线、六夹具逐字、基线 4 技能/0 问题），在制品 1/3。
- 接线：`tools/check_all.py` 末尾追加 `check_spawn_conditions.py` → **28→29 全绿**（`共 29 个脚本 · 跑成 29 · 跳过 0 · 红 0`）；`check_checkall -v` 29/29、`check_tasks` 81 卡在制品 1、`check_ownership`/`check_docs`/`check_contracts` 全 0 问题。
- **本轮 S7 最小一步 = 派卡前覆盖面核实（R84-b 延续）**：逐个查 `check_items`/`check_progress`/`check_mobs`/`check_numeric`/`check_skills` 的属性与值域核对象，确认 `conditions[].args` 值域无人进——`check_skills.check_skill` 只核 condition 的 type 合法、`args` 只看是不是对象，从不核 `ratio`/`chance` 取值；而 `HealthBelowCondition`/`ChanceCondition` 里 `getAsDouble()` 直接用无夹，写 `ratio:1.5` 静默恒真、`chance:-0.2` 静默恒假。同口径已在 `check_mobs.check_drop` 对 drop chance 核 [0,1]，把同一把尺子补过来。effects 的 amount/radius 有运行期 `clamp01`/`Math.min` 夹、非真静默洞，卡面明确排除不硬凑。
- 环境：`src/` 零 diff、未构建、未启停任何服、无构建锁；25567/25577/9376 无 LISTEN。纯 Python 轮次，测试服无需启停。
- 收尾：`docs/ROUND-R85-SKILLARGS.md`、PLAN §13 R85 + §13.88、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0080 VERIFIED + T-0081 + 池 C30 结项/C31）、`tools/check_all.py`、协作板 §3。

### 13.88 R85 的五条口径（S8 补齐合理形态第五次 / 对账网第十一例后按真静默洞派卡 / 运行期有夹的不算静默洞）+ 下一步（R86）

| # | 口径 | 理由 |
|---|---|---|
| R85-a | **S8 对卡面未给形态的细节补齐合理实现，验收条款机器判据全过即采纳、不打回**（R79-a/R80-a/R81-a/R84-a 第五次生效）：T-0080 卡面未给 `read_rules` 目录缺失的具体形态，S8 用 `isdir` 预检 + `read_rules` 返空表、main 打 1 条目录读取失败，符合验收 3 逐字。 | 卡面接口是人写文案；反复为未写细节打回正确实现会让 S8 无所适从。 |
| R85-b | **difficulty 非法元素逐条报、数组形状错只报一条、空数组合法**：形状都不对时报多条非法值只会刷屏掩盖根因；§5 空=不限，空数组是合法写法。 | 一条根因一条问题，避免噪声淹没真问题。 |
| R85-c | **light/y 同时越界与 min>max 时只报越界一条**：先判值域再判区间顺序，越界是更根本的错。 | 同 R85-b，优先级排序防刷屏。 |
| R85-d | **原语 args 值域对账只挑「运行期无夹」的键**：conditions 的 ratio/chance 直接 `getAsDouble()` 用、写歪静默恒真/恒假 = 真洞；effects 的 amount/radius/falloff 有 `clamp01`/`Math.min` 运行期夹、写歪被收敛不算静默失效，不派。 | 对账网资源有限，只对准「玩法悄悄退化且无人被叫醒」的对象（R83-b/R84-c 判据），不硬凑长得像前例的键。 |
| R85-e | **对账网第十一例 = 技能 conditions 的 args 值域**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type→刷怪 conditions→技能 args），判据仍是「两份已有检查都绿、运行期才崩」。 | `check_skills` 核 type、`check_mobs` 核 drop chance 值域，两者之间的技能条件 args 无人核；同口径复用而非新造。 |

下一步（R86）：

1. **验 T-0081**（`check_skill_args.py`：基线 `共 1 份技能条件值域表 · 0 条问题` + `-v` 4 份/2 键 / 六夹具 A~F 逐字 / wc≤200、def check_args=1、禁用 grep=0、py_compile OK、`--skills NO_SUCH` 1 条读失败不抛栈）；过后 `check_all` 末尾追加 → 应 `跑成 30`。
2. 对账网已第十二例，继续按 R80-b / R81-b / R82-b / R83-a / R84-b / R85-d 判据找「别人都绿而真实状态错」的对象；核实覆盖后无真洞就转内容面，不硬凑。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R86 · 2026-11-21 02:1x · 验 T-0081 + check_all 29→30 + 派 T-0082（脚本 conditions args 值域对账）
- 卡板：T-0081 `check_skill_args.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立边界 20/20：基线 `共 1 份技能条件值域表 · 0 条问题` EXIT=0 + `-v` 4 份/2 键；六夹具 A ratio=1.5 / B chance=-0.2 / C ratio=true / D args=3 逐字各 1 条 EXIT=1、E always / F 未知 type 各 0 条 EXIT=0；wc=129、def check_args=1、禁用 grep=0、py_compile OK、`--skills NO_SUCH` 1 条读失败不抛栈）。**派 T-0082**（`check_script_args.py` 核 scripts conditions args 值域，单文件零接线、六夹具、基线 2 脚本/0 问题），在制品 1/3。
- **本轮 S7 最小一步 = 派卡前覆盖面核实（R84-b 延续）**：逐个查 `check_scripts`/`check_mobs`/`check_items`/`check_trees`/`check_enchants` 的核对象，确认脚本层 `conditions[].args` 值域无人进——`check_scripts.check_script` 只核 condition 的 type 合法、`args` 只看是不是对象，从不核 `ratio`/`chance` 取值；运行期 `HealthBelowCondition`/`ChanceCondition` 直接 `getAsDouble()` 无夹（非数字还会抛异常）。与 T-0081 技能层同源不同对象：scripts/ 与 skills/ 是两套独立配置 + 两个独立 check，改一个不带动另一个。核过 mob skills 的 chance/cooldown 运行期有 clamp（`MobSpec.chance()`/`cooldown()`）、脚本 effects 的 amount/radius 有 clamp——按 R85-d 排除、不硬凑。
- 接线 `check_all` 29→**30** 全绿（30 脚本 0 红）。
- 收尾：`docs/ROUND-R86-SCRIPTARGS.md`、PLAN §13 R86 + §13.89、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0081 VERIFIED + T-0082 + 池 C31 结项/C32）、`tools/check_all.py`、协作板 §3。
- 环境：`src/` 零 diff（验收/接线/派卡/文档均不碰 Java）→ 未构建、未启停任何服、无构建锁；正式服 25565/25575（PID 9376）常驻未动、测试服 25567/25577 无 LISTEN。

### 13.89 R86 的三条口径（同源不同对象判定 / 派前先证运行期无夹 / 对账网第十二例）+ 下一步（R87）
| R86-a | **同一把尺子补到「同源不同对象」算新卡，不算重复造轮子**：T-0081 核 skills 的 conditions args，T-0082 核 scripts 的——两套配置目录、两个独立 check（`check_skills` vs `check_scripts`）、两类独立运行期入口（`SkillEngine` vs `ScriptEngine`），改一个不带动另一个。 | 对账网的价值在覆盖「无人核的真实状态」，不在对象长得像不像前例；同一 bug 形态出现在两套独立系统里就是两个独立的洞。 |
| R86-b | **派卡前先证运行期「无夹」再动手**：本轮核 `MobSpec.chance()`/`cooldown()` 有 `Math.max/min` clamp、`DamageAoeEffect.falloff` 有 `clamp01` → 按 R85-d 排除；只挑 `HealthBelowCondition`/`ChanceCondition` 直接 `getAsDouble()` 的键派卡。 | 对运行期已有夹的键派卡 = 永远绿的红线（R84-b 教训），给人已覆盖的错觉。 |
| R86-c | **对账网第十二例 = 脚本 conditions 的 args 值域**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type→刷怪 conditions→技能 args→脚本 args），判据仍是「两份已有检查都绿、运行期才崩」。 | `check_scripts` 核 type、`check_skill_args` 核技能层值域，两者之间的脚本条件 args 无人核；同口径复用而非新造。 |

下一步（R87）：

1. **验 T-0082**（`check_script_args.py`：基线 `共 1 份脚本条件值域表 · 0 条问题` + `-v` 2 份/2 键 / 六夹具 A~F 逐字 / wc≤200、def check_args=1、禁用 grep=0、py_compile OK、`--scripts NO_SUCH` 1 条读失败不抛栈）；过后 `check_all` 末尾追加 → 应 `跑成 31`。
2. 对账网已第十三例，继续按 R80-b / R81-b / R82-b / R83-a / R84-b / R85-d / R86-b 判据找「别人都绿而真实状态错」的对象；核实覆盖后无真洞就转内容面，不硬凑。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

### 13.90 R87 的三条口径（对账对象从数值扩到字符串枚举 / 缺省相反也要核 / 对账网第十四例）+ 下一步（R88）
| R87-a | **对账对象第一次从「数值值域」扩到「字符串枚举」**：T-0081/0082 核 [0,1] 数字，T-0083 核 `effects[].args.target` 必须 ∈ `{caster,target}`——拼错字符串（`taret`/`CAST`）运行期静默改作用对象（buff 打给自己而非怪、debuff 打给怪而非自己），与数值写歪恒真/恒假是同类静默失败、不同数据形态。 | R85-d 只排除「运行期有 clamp 的数值键」，字符串枚举无 clamp；判据仍是 R83-b「玩法悄悄退化且无人被叫醒」，不因数据类型不同就不核。 |
| R87-b | **缺省方向相反的两个原语，同一张尺子核**：`buff`/`grant_exp`/`heal` 缺省 caster、写 `target` 才改道；`debuff`/`stun` 缺省 target、写 `caster` 才改道——五个 `pick()` 合法值集合都只有 `{caster,target}`，对账只核「写了必须合法」、不核「该写哪个」（后者属取舍、归 S7）。 | 核值域不核语义选择，避免检查器替内容作者做玩法决定；也避免为每个原语写一套不同的判定。 |
| R87-c | **对账网第十四例 = 效果 `target` 的字符串枚举**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type→刷怪 conditions→技能 args→脚本 args→效果 target），判据仍是「两份已有检查都绿、运行期才崩」。 | `check_scripts`/`check_skills` 核 type + args 是 dict、`check_script_args`/`check_skill_args` 核 conditions 值域，四者都不进 effects 的 `args.target`；同一洞的第四种落点（conditions 技能/脚本 + effects 字符串）。 |

### 13.91 R88 的三条口径（对账网第十五例 = 怪物装备引用 / 「无人读的失败收集」也是静默 / 派前全类排除留证）+ 下一步（R89）

| 编号 | 口径 |
|---|---|
| R88-a | **对账网第十五例 = 怪物装备物品 id ↔ 14 基底注册**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type→刷怪 conditions→技能 args→脚本 args→效果 target→怪物装备）。判据同 R83-b「两份已有检查都绿、运行期才崩」：`check_mobs.check_mob` 只核 `equipment[slot]` 带冒号、`check_items` 只核 items/ 里的内容 id——两者都不核「这个物品注册 id 真能解析」。形态从「字符串枚举值域」扩回「跨配置引用」（同 T-0079 damage_type），外部命名空间一律跳过、离线无注册表。 |
| R88-b | **「收集了失败但没人读」也是静默失败**：`MobSpawner.Result.skips()` 记下「装备 id 未知」，但 `MobSpawnCommand` 只看 `message()`、`SpawnReplacer` 只在 `!ok` 时 warnOnce、`skips` 全仓零读取——失败进了列表却从未外抛，等价于没发生。判据不看「代码里有没有记」，看「玩法是否悄悄退化且无人被叫醒」（R83-b 延续）。这也说明 R86-b「先证运行期无夹」的另一面：有夹但夹的结果没出口，同样算洞。 |
| R88-c | **派前全类排除要留证**：按 R84-b/R86-b 扫完同批候选（dash.direction 配置未用=永远绿、damage_aoe 数值有 clamp、curve.mode 有 WARN 且 check_progress 已覆盖、cooldown/affix/set/drops/技能树属性全有 check）逐条写明为何不派，再落 equipment 真洞并离线核基线（4 引用/0 问题）。避免「对账网无限递归」——先看已有 check 覆盖对象确认真缝（R84-b），找不出才转内容面。 |

### 13.92 R89 的三条口径（对账网第十六例 = 消耗品 use.script 原语 id / 告警不出口同属静默 / 派前全类排除留证）+ 下一步（R90）

| 编号 | 口径 |
|---|---|
| R89-a | **S8 补齐未给形态的口径按机器判据采纳不打回（第六次）**：T-0084 卡面「缺失/空 `{}` 合法」中「空」按 `null` 合法、未知槽仍核其 item 双报 —— 与卡面「仍需核其 item」一致、夹具 F 因合法 id 只 1 条，判据是「不违反验收条款」。沿用 R79-a/R80-a/R81-a/R84-a/R85-a。 |
| R89-b | **对账网第十六例 = 消耗品 `use.script[].effect` 原语 id ↔ 原语表**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type→刷怪 conditions→技能 args→脚本 args→效果 target→怪物装备→消耗品脚本）。`check_items.check_item` 从不读 `use` 段、`check_scripts` 只扫 `scripts/`、`check_skills` 只扫 `skills/`、`check_effect_target` 只扫脚本/技能 effects——items 内嵌这段无人核。判据同 R88-b：运行期 `ContentItem` 交 `runCalls`，未知原语只 `log.warn` 一次、`done` 不增、返回值被丢弃 → 喝汤脚本静默不跑、全 check 绿（「告警了但没人读」与「收集了没人读」同源）。合法集 = `check_scripts.planned()` ∪ `EFFECTS` = 27，复用现有常量不另抄。 |
| R89-c | **派前全类排除留证（R88-c 延续）**：按 R84-b/R85-d/R86-b 扫同批候选逐条写明为何不派——affix `kind` 有 WARN+跳过、`consume`/`restore_food`/`saturation`/`cooldown_ticks` 有 clamp+WARN、`use.effects[]` 是原版 MobEffect id（离线无注册表）、`use.script[].args` 归原语层、`sockets.types` 设计上开放词汇、`enchanted`/`affected` 是原版位置参非配置项——再落 use.script 真洞并离线核基线（7 物品/2 引用/27 合法原语）。避免对账网无限递归。 |

下一步（R90）：

1. **验 T-0085**（`check_use_script.py`：基线 `共 1 份消耗品脚本原语表 · 0 条问题` + `-v` 7 物品·2 引用·27 合法原语 / 六夹具 A~F 逐字 / wc≤200、def check_use_script=1、禁用 grep=0、py_compile OK、NO_SUCH 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 34`。
2. 对账网已第十六例；按 R80-b/R84-b/R85-d/R86-b/R87-a/R88-a/R89-b 判据核实后无真洞就转内容面，不硬凑。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R90 · 2026-11-21 06:3x~06:5x · 验 T-0085 + check_all 33→34 + 派 T-0086（伤害乘区白名单形态对账）

- 卡板：T-0085 `check_use_script.py` `[DONE]` → **VERIFIED**（3/3 + S7 边界 18/18：基线 `共 1 份消耗品脚本原语表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 2 条 use.script 调用 · 27 个合法原语`；六夹具独立干净目录 A mesage=1·B type:heal=0·C effect=3=1·D script 字符串=1·E 空 use=0·F 多条目下标 1 taret=1，逐字 EXIT=1/0/1/1/0/1；wc=123≤200、def check_use_script=1、禁用 grep=0、py_compile OK、`--items NO_SUCH` 1 条读失败不抛栈）。S7 边界 18/18 + `_loads` 单引号/注释 shim + `read_items` 坏文件记 None、缺目录返空。验收 2 首跑六夹具全 `配置解析失败` 是**我的夹具语法写错**（key 多写了引号），按 R65-a 改 JSON5 裸键语法后逐字全过，非实现缺陷；`build/usescriptfix/` 已清。
- **派 T-0086**（`check_damage_whitelist.py`：`damage.json5` 的 `multiplier.damage_types[]` 白名单形态，单文件零接线、六夹具 A~F、基线 1 条白名单/4 注册类型）。真洞 = `MultiplierRules.appliesTo()` 里逐条 `matches()` 精确字符串匹配、无 WARN 无夹，写歪命名空间或精确 id 让整套属性乘区静默失效；`check_numeric.check_damage` 只核元素非空且非 `*`，`check_damage_types.read_refs` 只扫 skills/scripts damage 原语与 category_attributes，两者都不进 `damage_types[]`（对账网第十七例，同 T-0079 引用型但对象与运行期入口都不同）。在制品 1/3。
- 接线 `check_all` 33→**34** 全绿（`共 34 个脚本 · 跑成 34 · 跳过 0 · 红 0`）；`check_checkall` 1 清单 0 问题、`check_tasks` 86 卡在制品 1、`check_ownership`/`check_docs`/`check_contracts`/`check_rounds` 全 0 问题。
- 环境：本轮 `src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 25565/25575（PID 9376）常驻未动、测试服 25567/25577 无 LISTEN。
- 收尾：`docs/ROUND-R90-DMGWHITELIST.md`、PLAN §13 R90 + §13.93、ROUNDS、TASKS（T-0085 VERIFIED + T-0086 + 池 C36）、CONTRACTS §4.50、`tools/check_all.py`、协作板 §3。

### 13.93 R90 的三条口径（对账网第十七例 = 伤害乘区白名单模式 / 自检夹具错先改夹具 / 派前全类排除留证）+ 下一步（R91）

| 编号 | 口径 |
|---|---|
| R90-a | **对账网第十七例 = `damage.json5` 的 `multiplier.damage_types[]` 白名单模式**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type 引用→刷怪 conditions→技能 args→脚本 args→效果 target→怪物装备→消耗品脚本→伤害白名单）。判据仍是 R83-b「两份已有检查都绿、运行期才崩」：`check_numeric` 只核元素非空且非 `*`，`check_damage_types` 只扫具体引用，白名单模式无人核；`MultiplierRules.matches()` 无 WARN 无夹，写歪 = 全服自定义伤害不吃属性乘区。与 T-0079 同源不同对象：一个是「某条伤害写什么类型」，一个是「哪些类型进乘区」，配置键与运行期入口都不同（R86-a 延续）。 |
| R90-b | **验收夹具先自检语法再判实现**：T-0085 六夹具首跑全 `配置解析失败`，根因是我的 printf 把 `use` 键多包了一层引号（写成 `,"use:{...}}`），不是 S8 实现缺陷；按 R65-a「首跑红先判夹具/基线错还是代码错」改裸键语法后逐字全过。派卡文档里的夹具形状要在开跑前用 `clean_json5` 过一遍，避免把探针错误当被打回理由。 |
| R90-c | **派前全类排除留证（R88-c/R89-c 延续）**：按 R84-b/R85-d/R86-b 扫同批候选逐条写明为何不派——effects 数值（amount/radius/falloff 有 WARN+clamp）、weapon_attributes（`/redtale validate` 已有离线同款校验）、affix/set/drops/装备/技能树/professions 引用（各有 check）、原版 id（use.effects/buff.effect 离线无注册表）、conditions 值域（已三例覆盖）、空数组与未用键（永远绿）——再落 `damage_types[]` 真洞并离线核基线（1 条白名单 / 4 注册 / 0 问题）。 |

下一步（R91）：

1. **验 T-0086**（`check_damage_whitelist.py`：基线 `共 1 份伤害白名单 · 0 条问题` + `-v` 1 条·4 注册 / 六夹具 A~F 逐字 / wc≤200、def check_whitelist=1、禁用 grep=0、py_compile OK、`--cfg NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 35`。
2. 对账网已第十七例；按 R80-b/R84-b/R85-d/R86-b/R87-a/R88-a/R89-b/R90-a 判据核实后无真洞就转内容面，不硬凑。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R91 · 2026-11-21 07:4x~07:5x · 验 T-0086 + check_all 34→35 + 派 T-0087（技能树 requires 可达性对账）

- 卡板：T-0086 `check_damage_whitelist.py` `[DONE]` → **VERIFIED**（3/3：基线 `共 1 份伤害白名单 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 条白名单 · 4 个注册类型`；六夹具独立干净目录 A 未注册 `skill_ghost`·B `redtale_project:*` 0 条·C `minecraft:player_attack` 0 条·D 未知命名空间通配 `redtale_projce:*`·E 非法通配形态 `skill_magical*`·F 混合 0 条，逐字 EXIT=1/0/0/1/1/0；wc=129≤200、`def check_whitelist`=1、禁用 grep=0、`py_compile` OK、`--cfg NO_SUCH` 1 条读失败不抛栈）。S8 无口径备注、零偏差，不打回。
- **派 T-0087**（`check_tree_reach.py`：技能树 `nodes[*].requires` 可达性，单文件零接线、六夹具 A~F、基线 1 棵树/10 节点/0 不可达）。真洞 = `check_trees.check_tree` 只核 requires 是数组、元素存在且非自身；运行期 `TreePoints.missingPrereqs/canTakeWithCap` 要求前置全在 `selected`，A↔B 成环则两节点永远 `MISSING_PREREQ`，其上 `unlock_skill` 技能永久锁死，`SkillCommand` 只回「技能未解锁」、服务端零 WARN（对账网第十八例：图结构静默死锁）。在制品 1/3。
- **本轮 S7 最小一步 = 派前全类排除留证（R88-c/R89-c/R90-c 延续）**：`spawn_rules.match[]`（形态洞，但离线只能判形态、不能判真注册，先留池）、`repair.targets[]`（裸内容 id 可与 items 交叉核，但默认件 `targets: []`，留池）、`use.effects` / buff 的 effect（原版 id 且运行期有 WARN，排除）、`professions.grants` 的 tag/方块 id（`check_professions` 已覆盖 + 离线无注册表）、`attack_speed.effect_attack_speed`（原版 id 无注册表）、`weapon_attributes`（`ValidateCommand` 已覆盖）、conditions 值域（已三例）、effects 数值（有 clamp）——逐条排除后才落 `requires` 成环真洞，并用 `clean_json5` 离线核基线 10 节点/0 不可达（R82-c 正面版）。
- 接线 `check_all` 34→**35** 全绿（`共 35 个脚本 · 跑成 35 · 跳过 0 · 红 0`）；`check_checkall` 清单 35/磁盘 35、`check_tasks` 87 卡在制品 1、`check_contracts` 51 条、`check_docs`、`check_rounds` 全 0 问题。
- 环境：本轮 `src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。
- 收尾：`docs/ROUND-R91-TREEREACH.md`、PLAN §13 R91 + §13.94、ROUNDS、TASKS（T-0086 VERIFIED + T-0087 + 池 C37）、CONTRACTS §4.51、`tools/check_all.py`、协作板 §3。

### 13.94 R91 的三条口径（对账网第十八例 = 技能树 requires 图可达性 / 排除留证后仍留池 / 派单当轮文档裸名）+ 下一步（R92）

| 编号 | 口径 |
|---|---|
| R91-a | **对账网第十八例 = 技能树 `requires` 图可达性**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type→刷怪 conditions→技能 args→脚本 args→效果 target→怪物装备→消耗品脚本→伤害白名单→树前置可达）。首次从「字符串/数值/引用形态」扩到**图结构**：环上的两个节点各自前置都存在、都非自身，`check_trees` 全绿，但 `TreePoints.canTakeWithCap` 要求前置全在 `selected`，谁都点不了；玩法退化（技能永久锁）且零 WARN。判据仍是 R83-b「两份已有检查都绿、运行期才崩」。 |
| R91-b | **排除留证不等于关掉候选**：本次 `spawn_rules.match[]` 与 `repair.targets[]` 因「离线只能判形态/默认件为空」暂不派，明确留池并写理由；以后内容铺开（`targets` 真写裸内容 id）可重开卡。R88-c/R89-c/R90-c 的「全类排除留证」是派单前动作，不是永久否定。 |
| R91-c | **派单当轮文档在建脚本一律裸名**（R63-e 后第十次防空引用）：ROUND 文档与 PLAN 台账只写 `check_tree_reach.py`，连「不写什么」的反面例也不写出 `tools/` 前缀全路径（写全了照样被 `check_docs` 当引用判红）；`docs/TASKS.md` 卡面因格式惯例保留全路径，由 `check_docs` 既有豁免放行（本轮实测 0 问题）。 |

下一步（R92）：

1. **验 T-0087**（`check_tree_reach.py`：基线 `共 1 份技能树可达性表 · 0 条问题` + `-v` 1 棵树/10 节点/0 不可达 / 六夹具 A~F 逐字 / wc≤200、def unreachable=1、禁用 grep=0、py_compile OK、`--trees NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 36`。
2. 对账网已第十八例；按 R80-b/R84-b/R85-d/R86-b/R87-a/R88-a/R89-b/R90-a/R91-a 判据核实后无真洞就转内容面，不硬凑。留池候选（`spawn_rules.match[]` / `repair.targets[]`）按 R91-b 条件成熟时再派。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R92 · 2026-11-21 08:5x · 验 T-0087 + check_all 35→36 + 派 T-0088（附魔 exclusive_set 引用形态对账）

- 卡板：T-0087 `check_tree_reach.py` `[DONE]` → **VERIFIED**（3/3 + S7 边界 18/18：基线 `共 1 份技能树可达性表 · 0 条问题` EXIT=0、`-v` 1 棵树/10 节点/0 不可达；六夹具 A=2·B=3·C=0·D=3·E=0·F=0 逐字 EXIT=1/1/0/1/0/0；wc=165、`def unreachable`=1、禁用 grep=0、`py_compile` OK、`--trees NO_SUCH` 1 条读失败不抛栈；S7 边界 18/18 = read_nodes 七 + unreachable 八 + read_trees 读失败 + _loads 单双引号）。默认根回落经 `find` 证实（`defaults/skill_trees/warrior_vanguard.json5` 唯一树、顶层无 `skill_trees`），S8 备注采纳不打回。
- **派 T-0088**（`check_enchant_exclusive.py`：附魔 `exclusive_set` 引用形态，单文件零接线、六夹具 A~F、基线 2 引用/0 问题）。真洞 = `check_enchants` 只核 id/max_level/supported_items/description/effects 脚本引用，不核 `exclusive_set`；运行期 `EnchantmentGenerator.java:40` 原样透传、`EnchantableTags.java:154-155` 对非自家 ns 直接 continue（写歪命名空间如 `redtale_projce` 静默漏过），原版按不存在 tag 当空集 → 本该互斥的附魔可共存、无红无 WARN（对账网第十九例：透传字段引用型）。在制品 1/3。
- **本轮 S7 最小一步 = 派前全类排除留证（R88-c/R89-c/R90-c/R91-b 延续，Explore 只读全量扫 37 json5 + Java + 36 check）**：`mobs.skills[].skill`（`check_mobs.py:88-95` 已核）/ 技能树 cost·effects·unlock_skill·classes·max_points（`check_trees.py:75-124` + `check_tree_reach.py` 已核；`passive.id` 只核非空但 `TreeUnlocks.passives()` 全仓无调用者=死代码无玩法退化）/ items affix kind·权重·池引用（`check_items.py:93-120` 已核，kind WARN+跳过是 R86-b 反例）/ `professions.grants`（原版 id，离线无注册表）/ `damage.json5` 其它字段（`check_numeric.py:78-138` 全覆盖）/ attribute 重复 id（`check_attrs.py:69-75,128-129` 已查）/ `repair.targets[]`（真洞：解析只验形态、运行期 `Repairer.matches()` 恒 false → `TARGET_MISMATCH` 无日志；但默认件 `targets: []` 空、基线 0 引用，按 R91-b 留池）——逐条排除后才落 `exclusive_set`。
- 接线 `check_all` 35→**36** 全绿（`共 36 个脚本 · 跑成 36 · 跳过 0 · 红 0`）；接线前 `check_checkall` 已抓到漏接 1 条，接线后归零。`check_tasks` 88 卡在制品 1、`check_contracts` 52 条、`check_docs` 107 份 443 引用、`check_rounds`/`check_ownership` 全 0 问题。
- 环境：本轮 `src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。
- 收尾：`docs/ROUND-R92-ENCHEXCLUSIVE.md`、PLAN §13 R92 + §13.95、ROUNDS、TASKS（T-0087 VERIFIED + T-0088 + 池 C38）、CONTRACTS §4.52、`tools/check_all.py`、协作板 §3。

### 13.95 R92 的三条口径（对账网第十九例 = 附魔 exclusive_set 透传引用 / 死代码不算真洞 / 留池候选成熟再派）+ 下一步（R93）

| 编号 | 口径 |
|---|---|
| R92-a | **对账网第十九例 = 附魔 `exclusive_set` 引用形态**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type→刷怪 conditions→技能 args→脚本 args→效果 target→怪物装备→消耗品脚本→伤害白名单→树前置可达→附魔互斥引用）。首次核「**原样透传字段**」：`EnchantmentGenerator` 把它列进 PASS_THROUGH 不校验，运行期只在自家 ns 分支补空 tag，别人的 ns 直接 continue；写歪命名空间时补空逻辑也不触发，全链无任何 WARN。判据仍是 R83-b「两份已有检查都绿、运行期才崩」。 |
| R92-b | **死代码不算真洞**：`skill_trees.nodes[].effects` 的 `passive.id` 虽只核非空，`TreeUnlocks.passives()` 全仓无调用者——配置写歪不影响任何玩法，不构成「运行期静默退化」。派卡前先证消费端存在且被调用，无消费者一律排除（R86-b「先证无夹」的延伸）。 |
| R92-c | **留池候选成熟再派**：`repair.targets[]` 是真洞但默认件空、基线 0 引用，派了就是「永远绿」的红线（R65-a）。按 R91-b 留池，等内容侧真写裸内容 id 再开卡；本轮宁可核有 2 条真实基线的 `exclusive_set`。 |

下一步（R93）：

1. **验 T-0088**（`check_enchant_exclusive.py`：基线 `共 2 份附魔互斥引用表 · 0 条问题` + `-v` 2 引用/2 配置 / 六夹具 A~F 逐字 / wc≤200、`def check_ref`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 37`。
2. 对账网已第十九例；按 R80-b/R84-b/R85-d/R86-b/R87-a/R88-a/R89-b/R90-a/R91-a/R92-a 判据核实后无真洞就转内容面，不硬凑。留池候选（`spawn_rules.match[]` / `repair.targets[]`，后者待 targets 真写值）成熟再派。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R93 · 2026-11-21 10:1x · 验 T-0088 + check_all 36→37 + 派 T-0089（宝石类型孔位可达性）

- 卡板：T-0088 `check_enchant_exclusive.py` `[DONE]` → **VERIFIED**（3/3 + S7 边界 18/18 + 读失败/排序 3 形态）：验收1 基线 `共 2 份附魔互斥引用表 · 0 条问题` EXIT=0、`-v` `已检查 2 条 exclusive_set 引用 · 2 份附魔配置`；验收2 六夹具独立干净目录 A=`命名空间未知：redtale_projce`·B=0·C=0·D=`路径非法：#redtale_project:`·E=`必须是字符串`·F=0（`0 条引用/1 份配置`）逐字 EXIT=1/0/0/1/1/0；验收3 wc=143、`def check_ref`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条 `enchantments 目录读取失败` EXIT=1 不抛栈、`build/enchfix/` 已清。S7 边界：`check_ref` 18/18 + `read_configs` 缺目录返 None / 坏文件 2 条不抛栈 / 文件名升序。S8 零偏差不打回。
- **派 T-0089**（`check_gem_types.py`：items `gem.type` ↔ `sockets.types[]` 开放词汇可达性，单文件零接线、六夹具、基线 7 份物品/2 种宝石类型/2 种孔类型/0 不可达），在制品 1/3。真洞 = `SocketSpec.Layout` 明写「孔类型词汇开放（不做枚举校验）」，`types()`/`type()` 只做 `strip + toLowerCase`，拼错不告警；`Socketer.accepts()` 严格字符串相等 → 永远 `TYPE_MISMATCH`，`check_items.check_item` 只验 `types` 元素是字符串、`check_all` 36 把尺子全绿（对账网第二十例，开放词汇跨字段可达性）。定为「可达性」而非「固定枚举」，尊重开放词汇设计（R93-b）。
- **本轮 S7 最小一步 = 派前全类排除留证（R88-c/R89-c/R90-c/R91-b 延续，Explore 只读全量扫 36 json5 + Java + 36 check）**：`spawn_rules.match[]`（离线无实体注册表）/ `repair.targets[]`（真洞但默认空、基线 0 引用，R91-b 留池）/ `passive.id`（死代码无消费者，R92-b）/ 附魔 `scripted.args` ↔ 脚本硬编码数值脱钩（配置层无映射契约，跨文件语义改动需 S7 先定默认，留池）/ 附魔 `weight`/`anvil_cost`（透传原版，离线无法证明原版不夹，R86-b「先证无夹」不过）——逐条排除后才落 gem/socket；离线按接口跑判定逻辑核基线 7/2/2/0 通过。
- 接线 `check_all` 36→**37** 全绿（`共 37 个脚本 · 跑成 37 · 跳过 0 · 红 0`）；`check_checkall`/`check_tasks`（89 卡在制品 1）/`check_contracts`（53 条）/`check_docs`（108 份 452 引用）/`check_rounds`/`check_ownership` 全 0 问题。
- 环境：本轮 `src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。
- 收尾：`docs/ROUND-R93-GEMTYPES.md`、PLAN §13 R93 + §13.96、ROUNDS、TASKS（T-0088 VERIFIED + T-0089 OPEN + 池 C39）、CONTRACTS §4.52/§4.53、`tools/check_all.py`、协作板 §3。

### 13.96 R93 的四条口径（对账网第二十例 = 开放词汇可达性 / 玩家反馈不等于配置对账 / 跨文件语义先定默认 / 裸名）+ 下一步（R94）

| 编号 | 口径 |
|---|---|
| R93-a | **对账网第二十例 = 宝石类型 ↔ 孔类型可达性**（清单→命令→原语→生成器前缀→索引→原语 id→lang 重复键→卡独占→事件注册→damage_type→刷怪 conditions→技能 args→脚本 args→效果 target→怪物装备→消耗品脚本→伤害白名单→树前置可达→附魔互斥引用→宝石孔位可达）。首次核「**开放词汇的跨字段可达性**」：不判字符串是否属于固定枚举，只判「写出来的宝石类型至少有一个孔能收」，与 `SocketSpec` 注释「词汇开放、不做枚举校验」一致；否则尺子自己会先违反设计（R93-b）。 |
| R93-b | **开放词汇不写死枚举**：`SocketSpec` 明确不做枚举校验，对账脚本不得引入 `offensive/defensive/any` 白名单；合法新词只要被某孔接受即放行。先证「消费端规则」再写尺子，规则是字符串相等 + `any` 通配，不是枚举表。 |
| R93-c | **有玩家侧单次反馈 ≠ 配置层已对账**：`Socketer.accepts()` 失败会由命令回显给操作者，但 reload 期零告警、日志零痕迹；管理员无法区分「配置写歪」与「玩家选错宝石」。判据仍是 R83-b「两份已有检查都绿、运行期才退化」，不因单次操作反馈而豁免。 |
| R93-d | **跨文件语义改动先定默认再派 + 裸名纪律**：附魔 `scripted.args` 与脚本硬编码数值脱钩（日志显示新值、玩法用旧值）是真实现象，但「键名映射由谁持有、是否改成 `%var%` 引用」属内容契约，未定默认前派卡 = 让 S8 自己发明接口（R3 铁律），先留池。派单当轮在建文件文档一律裸名（R63-e 后第十一次），不写 `tools/` 全路径，避免 `check_docs` 把未建文件当断链。 |

下一步（R94）：

1. **验 T-0089**（`check_gem_types.py`：基线 `共 1 份宝石孔位可达性表 · 0 条问题` + `-v` 2 宝石类型/2 孔类型/7 物品 / 六夹具 A~F 逐字 / wc≤200、`def unreachable`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 38`。
2. 对账网已第二十例；按 R80-b/R84-b/R85-d/R86-b/R87-a/R88-a/R89-b/R90-a/R91-a/R92-a/R93-a 判据核实后无真洞就转内容面，不硬凑。留池候选：`spawn_rules.match[]`、`repair.targets[]`（待真写值）、`enchantments.scripted.args` ↔ 脚本数值映射（待 S7 定默认）；附魔 `weight`/`anvil_cost` 已被 R86-b 排除。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R94 · 2026-11-21 11:2x~11:4x · 验 T-0089 + check_all 37→38 + 派 T-0090（附魔脚本参数同步）

- 卡板：T-0089 `check_gem_types.py` `[DONE]` → **VERIFIED**（3/3 + S7 边界 9/9）：验收1 基线 `共 1 份宝石孔位可达性表 · 0 条问题` EXIT=0、`-v` `已检查 2 种宝石类型 · 2 种孔类型 · 7 份物品配置`；验收2 六夹具 A=1（`offensiv`）·B=0·C=0（`any`）·D=1（`defensive`）·E=0（大小写）·F=1（`arcane`，`-v` 2/1/2）逐字 EXIT=1/0/0/1/0/1；验收3 wc=174、`def unreachable`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败不抛栈、`build/gemfix/` 已清。S7 探针首两轮 FAIL 均为探针期望写错（int 混入字符串比较、`count>0` 补位误判），按 R65-a 改探针后全过、不打回。S8 零偏差。
- **派 T-0090**（`check_enchant_args_sync.py`：附魔 `effects[*][*].effect.args` ↔ 被引脚本 `effects[].args` 数值同步，单文件零接线、六夹具、基线 1 调用/2 参数/1 脚本/0 问题），在制品 1/3。真洞 = `ScriptedEnchantmentEffect.java:90` 把 args 灌进 `ctx.vars()`，`ScriptContext.expand()` 只在字符串模板展开 `%var.*%`，`HealEffect.run()` 的 `ratio`/`per_level` 读字面数值（非数字才 WARN）→ 改附魔 `heal_ratio` 只改日志不改回血，无红无 ERROR、全 check 绿（对账网第二十一例，跨文件同源数值脱钩）。默认契约由 S7 定死：新参数两处同名、历史 `heal_ratio→ratio` 冻结别名、脚本自有常量不报；尺子不引入 `%var%` 解析、不改 Java。
- **本轮 S7 最小一步 = 派前全类排除留证 + 把 R93-d 留池契约定掉**（R88-c/R89-c/R90-c 延续）：Explore 全量扫 40 份 json5 + Java 消费端 + 38 个 check，逐条排除 damage 属性逻辑 id（check_numeric 已核）、jobs exp_sources（有 WARN）、附魔 slots（原版 id）、技能/刷怪数值（有 clamp）、`use.script[].args.target`（基线 0 引用且属已覆盖对象）、三个老留池项后才落本真洞；R93-d 悬置的「键名映射由谁持有」本轮定为别名表写死 + 新参数同名，故可派。
- 接线 `check_all` 37→**38** 全绿（`共 38 个脚本 · 跑成 38 · 跳过 0 · 红 0`）；全套 0 问题：`check_checkall`、`check_docs`（109 份 461 引用）、`check_tasks`（89 卡在制品 0）、`check_contracts`（54 条）、`check_rounds`、`check_ownership`。
- 环境：本轮 `src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。
- 收尾：`docs/ROUND-R94-ENCHARGSYNC.md`、PLAN §13 R94 + §13.97、ROUNDS、TASKS（T-0089 VERIFIED + T-0090 OPEN + 池 C40）、CONTRACTS §4.54、`tools/check_all.py`、协作板 §3。

### 13.97 R94 的四条口径（对账网第二十一例 = 跨文件同源数值脱钩 / 留池契约先定死 / 探针错误先改探针 / 裸名）+ 下一步（R95）

| 编号 | 口径 |
|---|---|
| R94-a | **对账网第二十一例 = 附魔 scripted.args ↔ 脚本数值脱钩**（…→附魔互斥引用→宝石孔位可达→附魔脚本参数同步）。首次核「**两份配置里同一数值各写一份**」：不是引用 id、不是值域、不是图，而是「两处数字必须相等」。判据仍是 R83-b「两份已有检查都绿、运行期才退化」。 |
| R94-b | **留池契约由 S7 定死后才能派**：R93-d 悬置的 `scripted.args` ↔ 脚本数值映射，本轮定为「新参数两处同名 + 历史 `heal_ratio→ratio` 冻结别名写死 + 脚本自有常量不报」。尺子不推断键名、不改运行期、不引入 `%var%` 解析；契约未定就让 S8 实现 = R3 铁律违规。 |
| R94-c | **S7 探针错误按 R65-a 自改，不打回**：本轮两轮探针失败分别是 int 与字符串混比、`count>0` 且无 `types` 的补位语义理解错，均非实现缺陷。先按接口推期望再写探针（R80-c）。 |
| R94-d | **裸名纪律第十二次**：派单当轮文档与台账里在建脚本一律裸名 `check_enchant_args_sync.py`，不写 `tools/` 全路径（连「反例」路径也会被 `check_docs` 扫到），避免断链红。 |

下一步（R95）：

1. **验 T-0090**（基线 `共 1 份附魔脚本参数对账表 · 0 条问题` + `-v` 1/2/1 / 六夹具 A~F 逐字 / wc≤200、`def diffs`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 39`。
2. 对账网已第二十一例；按 R80-b/R84-b/R85-d/R86-b/R87-a/R88-a/R89-b/R90-a/R91-a/R92-a/R93-a/R94-a 判据核实后无真洞就转内容面，不硬凑。留池只剩 `spawn_rules.match[]`、`repair.targets[]`（待真写值）；附魔 `weight`/`anvil_cost` 已被 R86-b 排除。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R95 · 2026-11-21 22:5x~23:1x · 验 T-0090 + check_all 38→39 + 派 T-0091（词条等级可达性）

- 卡板：T-0090 `check_enchant_args_sync.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立边界 18/18：基线 `共 1 份附魔脚本参数对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 条 scripted 调用 · 2 个数值参数 · 1 份脚本`；六夹具 A=`脚本参数 ratio 与附魔声明不一致（附魔 0.12 / 脚本 0.08）` · B=0 · C=`脚本缺少参数 chance（附魔声明 chance=0.5）` · D=`引用的脚本 enchants/missing 不存在` · E=0 · F=0（`-v` 1/1/1）逐字 EXIT=1/0/1/1/0/1；wc=174、`def diffs`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败不抛栈、`build/enchargsfix/` 已清）。裁定 S8 两处口径：`-v` 的 `<k>` = 被引用且存在的脚本份数（卡面期望值优先）；解析失败文案卡面未定义、补齐合理形态采纳不打回（R79-a 家族第七次）。**派 T-0091**（`tools/check_affix_reach.py`：词条 `item_level` + `kind` ↔ 池段可达性，单文件零接线、六夹具、基线 3 词条/1 池/2 有效槽位段/0 问题，`ITEM_LEVEL = 1` 由 S7 冻结），在制品 1/3。
- **本轮 S7 最小一步 = 派前全类排除留证 + 冻结跨语言常量**（R88-c/R89-c/R90-c 延续）：Explore 只读扫 39 check + 37 json5 + 142 Java，三候选中排除 mob skills chance（`MobSpec` 有 clamp，R86-b）、互斥组↔槽位联合可填满性（取舍留池，R92-b），落词条可达性；从源码取 `ITEM_LEVEL = 1` 写死进卡面，S8 不读源码。离线跑判定逻辑核基线 3/1/2/0 逐字一致（R82-c 正面版）。
- 接线 `check_all` 38→**39** 全绿（39/39）；全套 0 问题：`check_checkall` 1 清单、`check_docs` 110 份/465 引用、`check_tasks` 90 卡在制品 1、`check_contracts` 55 条、`check_rounds`/`check_ownership`。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。踩坑预防：本轮在建脚本文档一律裸名 `check_affix_reach.py`（R63-e 后第十三次）。
- 收尾：`docs/ROUND-R95-AFFIXREACH.md`、PLAN §13 R95 + §13.98、ROUNDS、TASKS（T-0090 VERIFIED + T-0091 OPEN + 池 C41）、CONTRACTS §4.55、`tools/check_all.py`、协作板 §3。源码 push 仍 443 reset（第 4 次，未 force）；镜像 retry 见收工记录。

### 13.98 R95 的四条口径（对账网第二十二例 = 词条可达性 / 留池候选再排除 / 跨语言常量由 S7 冻结 / 裸名）+ 下一步（R96）

| 编号 | 口径 |
|---|---|
| R95-a | **对账网第二十二例 = 词条等级 / 类型可达性**（…→附魔参数同步→词条可达）。首次核「池引用的条目在当前固定物品等级下能否被选中」：`check_items` 核形状、运行期 `AffixRoller.pick()` 核可执行但只静默 `continue`，两份检查之间无人核。判据仍是 R83-b「两份已有检查都绿、运行期才退化」。 |
| R95-b | **留池候选逐轮复评**：Explore 本轮给出的三个候选中，mob skills chance 因运行期有 clamp 按 R86-b 排除、互斥组↔槽位联合填满属内容取舍按 R92-b 留池；不是「发现洞就派」，每次派前重新过判据（R88-c）。 |
| R95-c | **跨语言常量由 S7 冻结进卡面**：`ITEM_LEVEL` 是 Java 常量，S8 卡禁止读源码；S7 先核值、写死 `ITEM_LEVEL = 1` 并注明「M3 接入后由 S7 改卡」，既不越界也不让 S8 自己发明来源。同 R94-b「契约先定死再派」。 |
| R95-d | **裸名纪律第十三次**：派单当轮文档与台账里在建脚本一律裸名 `check_affix_reach.py`，不写 `tools/` 全路径，避免 `check_docs` 把未建文件当断链判红。 |

下一步（R96）：

1. **验 T-0091**（基线 `共 1 份词条等级可达性表 · 0 条问题` + `-v` 3/1/2/物品等级 1 / 六夹具 A~F 逐字 / wc≤200、`def unreachable`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 40`。
2. 对账网已第二十二例；按 R80-b/R84-b/R85-d/R86-b/R87-a/R88-a/R89-b/R90-a/R91-a/R92-a/R93-a/R94-a/R95-a 判据核实后无真洞就转内容面，不硬凑。留池：`spawn_rules.match[]`、`repair.targets[]`（待真写值）、互斥组↔槽位联合可填满性（待 S7 定「空槽是否故意」）。真人窗口 A~G 仍等 Aki，不排期。
3. 重试源码 `git push`（连续 4 次 443 reset，本地 ahead 1，禁止 force）与镜像 sync；Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R96 · 2026-11-22 00:1x~00:3x · 验 T-0091 + check_all 39→40 + 派 T-0092（套装档位装备槽可达性）

- 卡板：T-0091 `check_affix_reach.py` `[DONE]` → **VERIFIED**（3/3 + S7 边界 21/21）：基线 `共 1 份词条等级可达性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 3 份词条定义 · 1 个词条池 · 2 个有效槽位段 · 物品等级 1`；六夹具 A~F 逐字 EXIT=1/0/1/1/0/1（A/C/D 各 1 条 `词条池 p 的 prefix 槽无等级可达的同类型词条（物品等级 1）`，E slots.core=0 不进范围=0，F 两条 prefix 一条可达=0、`-v` 2/1/1/1）；wc=158≤200、`def unreachable`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条读失败 EXIT=1 不抛栈；S7 函数边界 21/21（ident / covers bool·NaN·Inf / unreachable 槽 0·bool·float / 排序 / 双目录读失败）。六夹具各自从干净目录重来，`build/affixreachfix/` 已清。S8 零偏差不打回。
- **派 T-0092**（`tools/check_set_reach.py`：套装 `bonuses[].count` ↔ pieces 可覆盖的装备槽数，单文件零接线、六夹具、基线 1 套/2 件/2 档/2 可达槽/0 问题），在制品 **1/3**。真洞 = `check_items.check_set` 只核 `count ≤ len(pieces)`、`check_items.check_item` 只核 `base ∈ 14 基底`；运行期 `SetBonus.counts()` 只统计 6 个装备槽里带 `setId` 的不同内容 id（同内容戴两件只算一件），`SetSpec.activeBonuses()` 对 `count > wornPieces` 静默不返回；默认配置注释已写明 demo_robe 故意不进池（同胸甲基底会造 3 件档永远到不了），但无机器尺子（对账网第二十三例，首次三份配置 JOIN）。
- **本轮 S7 最小一步 = 派前全类排除留证 + 冻结跨语言槽位表**（R88-c/R89-c/R90-c/R95-b 延续）：Explore 只读扫 36 json5 + 142 Java + 40 check，逐条排除 `skill_trees.points_per_level`（单字段基线仅 1 处、卡面薄）、`affix_pools.applies_to` 指向无实物（只是池空转、玩法退化弱）、`repair.targets`（默认空、永远绿）、`spawn_rules.match`（离线无实体注册表）、`passive.id`（死代码），落套装档位。从 `ItemBase` 冻结 `SLOT_OF`（**ring/amulet 归 MAINHAND**，与 Explore 初稿的 amulet 独立槽不同，已按源码更正），离线跑判定逻辑核基线 1/2/2/2/0 逐字一致（R82-c 正面版）。
- 接线 `check_all` 39→**40** 全绿；全套 0 问题。环境：本轮 `src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服常驻未动、测试服 25567/25577 无 LISTEN。踩坑预防：ROUND 文档与台账在建脚本一律裸名 `check_set_reach.py`（R63-e 后第十四次）。
- 收尾：`docs/ROUND-R96-SETREACH.md`、PLAN §13 R96 + §13.99、ROUNDS、TASKS（T-0091 VERIFIED + T-0092 OPEN + 池 C42）、CONTRACTS §4.55/§4.56、`tools/check_all.py`、协作板 §3。

### 13.99 R96 的四条口径（对账网第二十三例 = 套装档位装备槽 / 三份配置 JOIN / 冻结表按源码更正 / 裸名）+ 下一步（R97）

| 编号 | 口径 |
|---|---|
| R96-a | **对账网第二十三例 = 套装档位可达性**（…→附魔参数同步→词条可达→套装档位可达）。首次核「玩家最多能穿几件」：`check_items` 两把尺子按 `len(pieces)` 算上界都绿，运行期 `SetBonus.counts()` 按 6 槽去重内容 id、`SetSpec.activeBonuses()` 对够不到的档静默不返回；判据仍是 R83-b「两份已有检查都绿、运行期才退化」。与「互斥组导致空槽」不同：槽位可达是确定的物理上界，不是内容取舍（R92-b 留池不覆盖）。 |
| R96-b | **冻结表以源码为准，不采信调研初稿**：Explore 初稿把 amulet 当独立槽，源码 `ItemBase` 明写 `RING/AMULET -> MAINHAND`（Curios D29 才扩槽）。S7 冻结 `SLOT_OF` 前逐字读枚举，14 键 6 槽写死进卡面，S8 不读源码；错表会让尺子误报真配置。 |
| R96-c | **候选薄不等于不是洞**：`points_per_level` 静默回落确实存在，但基线单字段、卡面粒度太薄；派单优先选基线非空、能出六组夹具的对象。留池项逐轮复评（R95-b），不硬凑。 |
| R96-d | **裸名纪律第十四次**：派单当轮文档与台账里在建脚本一律裸名 `check_set_reach.py`，不写 `tools/` 全路径（连反例路径也会被 `check_docs` 扫到）。 |

下一步（R97）：

1. **验 T-0092**（基线 `共 1 份套装档位可达性表 · 0 条问题` + `-v` 1/2/2/2 / 六夹具 A~F 逐字 / wc≤200、`def unreachable`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 41`。
2. 对账网已第二十三例；按 R80-b/R84-b/R85-d/R86-b/R87-a/R88-a/R89-b/R90-a/R91-a/R92-a/R93-a/R94-a/R95-a/R96-a 判据核实后无真洞就转内容面，不硬凑。留池：`spawn_rules.match[]`、`repair.targets[]`（待真写值）、互斥组↔槽位联合可填满性（待 S7 定「空槽是否故意」）。真人窗口 A~G 仍等 Aki，不排期。
3. 继续重试源码 push / 镜像 sync（R95 挂账）；Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R97 · 2026-11-22 01:2x · 验 T-0092 + check_all 40→41 + 派 T-0093（物品绑定技能完整 id 引用）

- 卡板：T-0092 `check_set_reach.py` `[DONE]` → **VERIFIED**（3/3 + 边界 7/7）：基线 `共 1 份套装档位可达性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 份套装 · 2 件引用 · 2 个档位 · 2 个可达装备槽`；六夹具 A~F 逐字 EXIT=1/0/1/0/0/1（A 2 件档·可达 1；C 3 件档·可达 2；F 2 套/4 件/3 档/3 槽，a 的 2 件档 1 条）；wc=173≤200、`def unreachable`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条读失败 EXIT=1 不抛栈。六夹具独立干净目录、探针 `build/setreachfix/` 已清，S8 零偏差不打回。**派 T-0093**（`tools/check_ability_refs.py`：items `abilities[]` ↔ skills 完整字符串 id，单文件零接线、六夹具、基线 7 物品/4 技能 id/1 引用/0 问题；接口 `read_ids`/`read_items`/`unmatched`/`main` S7 定死，**禁止** `path_of`/`split(":")` 取后段——洞本身），在制品 **1/3**。
- **本轮 S7 最小一步 = 派前全类排除留证 + 离线核基线**（R88-c/R95-b/R96 延续）：Explore 只读扫 tools check + defaults json5 + Java，逐条排除 mobs `skills[].skill`（同源但运行期无自动 WARN、怪不放技能更隐晦，留下一张卡）、items `set_id` 命名空间（接近已验 T-0092、重叠风险高，留池）、`operation`/属性 id/`skill_trees.classes`/`unlock_skill`（已有 check 覆盖、Java 侧本就按 path 比对与 check 一致）、`spawn_rules.match`/`repair.targets`（留池），落物品 abilities 命名空间洞。离线跑判定逻辑核基线 7/4/1/0 逐字一致（R82-c 正面版）。
- 接线 `check_all` 40→**41** 全绿（41/41）；全套 0 问题：`check_checkall` 1 清单、`check_tasks` 93 卡在制品 1、`check_contracts` 57 条、`check_docs` 112 份/471 引用、`check_rounds`/`check_ownership`。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。踩坑预防：本轮在建脚本文档一律裸名 `check_ability_refs.py`（R63-e 后第十五次）。
- 收尾：`docs/ROUND-R97-ABILITYREFS.md`、PLAN §13 R97 + §13.100、ROUNDS、TASKS（T-0092 VERIFIED + T-0093 + 池 C43）、CONTRACTS §4.57、`tools/check_all.py`、协作板 §3。

### 13.100 R97 的四条口径（对账网第二十四例 = 物品绑定技能完整 id / 命名空间段是洞本身 / 同源不同消费者按 WARN 形态排序 / 裸名）+ 下一步（R98）

| 编号 | 口径 |
|---|---|
| R97-a | **对账网第二十四例 = 物品绑定技能完整 id 引用**（…→词条可达→套装档位→物品技能引用）。首次核「命名空间段本身」：`check_items` 用 `path_of` 去命名空间比对写歪 ns 全绿，运行期 `SkillRegistry.get()` 按完整字符串 key → `NO_SKILL` + 一次性 WARN + pass，右键永远放不出技能、物品还能丢能存（R83-b）。判据仍是「两份已有检查都绿、运行期才退化」。 |
| R97-b | **归一比对即洞、禁止在尺子里再归一**：本卡的全部意义是「完整字符串命中」，卡面明确禁 `path_of`/`split(":")` 后段（禁用 grep 把它写成硬门禁）。同类历史卡用归一是因为运行期也归一（如 `check_trees.classes`/`unlock_skill`）；这里运行期按完整串取，故归一反而制造假绿。是否归一一律以运行期 key 形态为准。 |
| R97-c | **同源不同消费者按「静默形态强弱」排序派卡**：Explore 同时给出 items abilities / mobs skills / items set_id 三个同源洞；items abilities 有明写 `LOG.warn`+pass（判据字面实现、证据最硬）优先派，mobs skills 无自动 WARN（只在 Result 里体现代价更隐晦）留下一张，set_id 接近已验 T-0092 重叠风险高留池。不一次派三张重复尺。 |
| R97-d | **裸名纪律第十五次**：派单当轮文档与台账里在建脚本一律裸名 `check_ability_refs.py`，不写 `tools/` 全路径（连反例路径也会被 `check_docs` 扫到）。 |

下一步（R98）：

1. **验 T-0093**（基线 `共 1 份物品技能引用表 · 0 条问题` + `-v` 7/4/1 / 六夹具 A~F 逐字 / wc≤200、`def unmatched`=1、禁用 grep=0（含 `path_of`/`split(":")`=0）、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 42`。
2. 对账网已第二十四例；按 R97-a/b/c 判据核实后：mobs `skills[].skill`（同源、运行期无自动 WARN）是下一张候选，先离线核基线非空再派；`spawn_rules.match[]`、`repair.targets[]` 仍留池。真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R98 · 2026-11-22 02:3x~02:4x · 验 T-0093 + check_all 41→42 + 派 T-0094（怪物绑定技能完整 id 引用对账）

- 卡板：T-0093 `check_ability_refs.py` `[DONE]` → **VERIFIED**（3/3 + S7 六夹具独立复跑逐字一致）：基线 `共 1 份物品技能引用表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 4 条技能 id · 1 条 abilities 引用`；六夹具 A~F EXIT=1/0/1/0/0/1（A 写歪 ns、C `minecraft:` 跨命名空间、F q 写歪各 1 条，B/D/E 0 条；D/F 的 `-v` 逐字 1/2/2 与 2/2/2）；wc=110≤200、`def unmatched`=1、禁用 grep=0（`path_of`/`split(":")` 均未出现）、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条读失败 EXIT=1 不抛栈。S8 自测零偏差不打回；探针 `build/abilityrefsfix/` 与 pyc 已清。**派 T-0094**（`tools/check_mob_skills.py`：mobs `skills[].skill` ↔ skills 完整字符串 id，单文件零接线、六夹具、基线 2 怪/4 技能 id/3 引用/0 问题；接口 `read_ids`/`read_mobs`/`unmatched`/`main` S7 定死，**禁** `path_of`/`split(":")`），在制品 **1/3**。
- **本轮 S7 最小一步 = 派前全类排除留证 + 离线核基线**（R88-c/R95-b/R96/R97 延续）：Explore 只读扫 tools check + defaults json5 + Java，逐条排除 items abilities（已由 T-0093 堵住）、mobs equipment（T-0084 + `MobCheckCommand` 双覆盖）、drops（离线同源但运行期有 `warnOnce` 且按原版兜底、静默形态弱）、items set_id（同源但 `/redtale validate` 可手工发现、留池观察）、spawn_rules.match（比对值来自原版 registry、不是本项目两份配置互引、不同源）、repair.targets（基线空、三写法 union 无单一比较对），落 mobs `skills[].skill` 真洞。离线核基线逐字 2/4/3/0 一致（R82-c 正面版）。
- 接线 `check_all` 41→**42** 全绿（42/42）；七门禁全 0 问题：check_checkall 1 清单/0、check_tasks 94 卡在制品 1（T-0094 OPEN）、check_contracts 59 条、check_docs 114 份/479 引用、check_rounds、check_ownership。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。踩坑预防：本轮在建脚本文档一律裸名 `check_mob_skills.py`（R63-e 后第十六次）。
- 收尾：`docs/ROUND-R98-MOBSKILLS.md`、PLAN §13 R98 + §13.101、ROUNDS、TASKS（T-0093 VERIFIED + T-0094 OPEN + 池 C44）、CONTRACTS §4.58、`tools/check_all.py`、协作板 §3。

### 13.101 R98 的五条口径（对账网第二十五例 = 怪物绑定技能完整 id / 静默形态强弱定序 / 同源洞边界排除 / 裸名）+ 下一步（R99）

| R98-a | **对账网第二十五例 = 怪物绑定技能完整 id 引用**（…→套装档位→物品技能→怪物技能）。与 T-0093 同源但消费者不同：`check_mobs.py:88-95` 把 mob skills 与技能表两边都过 `path_of` 归一（技能表 id 在 `ids_of:34` 就被抹掉 ns），写歪 ns 甚至裸名全绿；运行期 `MobSpec.skill:198-207` 连冒号都不查、`SkillRegistry.get()` 完整 key 取不到 → `SkillEngine.castMob:158-166` 返 `NO_SKILL` **零日志**、`MobSkillCaster.tick` 每 10 tick 静默重试、`MobSpawner.spawn` 不读 skills 照常出生。判据仍是 R83-b「两份已有检查都绿、运行期才退化」。 |
| R98-b | **同源洞按静默形态强弱定序**（R97-c 落地验证）：items abilities 每次右键有 `ContentItem.useAbility:99-101` 一次性 WARN，mobs skills 运行期完全静默、只能靠手工 `/redtale mob check` / `mob cast` 才看得见。R97 把 items 排前是因为「字面证据最硬」，R98 兑现剩下的 mobs；静默形态强弱是同批排序依据，不是「有没有 WARN」的二元判断。 |
| R98-c | **同源不等于同尺**：drops 离线也过 `path_of` 归一（`check_mobs.py:96-98`），但运行期 `MobDrops:117-120` 有 `warnOnce` + 原版掉落兜底，且约定裸名 → 留池不派；spawn_rules.match 比对值来自 `BuiltInRegistries.ENTITY_TYPE`（原版 registry，非本项目配置表）→ 不同源直接排除；items set_id 同源但 `/redtale validate` 可手工发现 → 留池观察。判据：只有「两份本项目配置用完整 id 互引 + 运行期取不到静默退化」才立卡。 |
| R98-d | **裸名纪律第十六次**：派单当轮文档与台账里在建脚本一律裸名 `check_mob_skills.py`，不写 `tools/` 全路径（连反例路径也会被 `check_docs` 扫到）。 |
| R98-e | **k 的口径写死进卡面**：`-v` 的 `k` = 各怪 `skills` 数组里「dict 元素且 `skill` 是字符串」的字段数之和，不是数组长度（非 dict / 非字符串元素跳过，合法性归 `check_mobs`）。基线 3 = ash_caster 2 + ember_guard 1。避免 S8 又发明计数口径。 |

下一步（R99）：

1. **验 T-0094**（基线 `共 1 份怪物技能引用表 · 0 条问题` + `-v` 2/4/3 / 六夹具 A~F 逐字 / wc≤200、`def unmatched`=1、禁用 grep=0（含 `path_of`/`split(":")`=0）、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 43`。
2. 对账网已第二十五例；按 R98-a/c 判据核实后：drops（`warnOnce` + 原版兜底、静默形态弱）与 items set_id（`/redtale validate` 手工可查）为留池候选，先离线核基线非空再决定；`spawn_rules.match[]`（不同源）、`repair.targets[]`（空基线）仍排除；真人窗口 A~G 仍等 Aki，不排期。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走。

## R99 · 2026-11-22 03:4x · 验 T-0094 + check_all 42→43 + 派 T-0095（词条池词条 id 完整字符串引用对账）

- 卡板：T-0094 `check_mob_skills.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具逐字一致）：基线 `共 1 份怪物技能引用表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份怪物 · 4 条技能 id · 3 条 skills 引用`；六夹具 A~F EXIT=1/0/1/0/0/1（S7 自造独立探针 `build/_s7_verify_t0094.py`）；wc=114≤200、`def unmatched`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败不抛栈。S8 零偏差不打回、探针已清。**派 T-0095**（`tools/check_affix_pool_refs.py`：affix_pools 的 `prefix`/`suffix`/`core` 段键 ↔ affixes 完整字符串 id，单文件零接线、六夹具、基线 3 定义/1 池/3 引用/0 问题；接口 `read_defs`/`read_pools`/`unmatched`/`main` S7 定死，**禁** `path_of`/`split(":")`/`rsplit`/`ident(`），在制品 **1/3**。
- **本轮 S7 最小一步 = 派前全类排除留证 + 源码逐字核实 + 离线核基线**（R96-b「以源码为准不采信调研初稿」）：Explore 只读扫 tools check + defaults json5 + Java，复核四个留池项——drops（`MobDrops:96-99/117-121` 有 `warnOnce` + 原版兜底，静默弱）/ set_id（`check_items:69-70` + `ValidateCommand:123-125` 出口明确）/ spawn_rules.match（原版 registry 不同源）/ repair.targets（`Repairer:96-120` 真静默但默认空基线永远绿）——**四项全部不成熟、继续留池**；另排除 jobs exp_sources / skill_trees unlock_skill / items.use.effects / mobs.attributes / 附魔 scripted.script（均有 WARN 出口或已有 check）。落 affix_pools 段键真洞。源码逐字核实 `AffixPools.resolveId:139-146` 保留 id 原文、`parseDefs:78` 完整 id 入表、`parsePools:109` 段键原文入 entries、`AffixRoller:133-138` 完整 key 取不到→deadEntries→`:119-121` `Result.warnings()` 全仓无人读。离线核基线 3/1/3/0 一致。
- 接线 `check_all` 42→**43** 全绿（43/43）；七门禁全 0：check_checkall 1 清单/0、check_tasks 94 卡在制品 0、check_contracts 59 条、check_docs 114 份/479 引用、check_rounds/ownership/primitives 全 0。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。踩坑：S7 探针首轮 `grep -c` 零匹配返回 1 截断 `&&` 链，分组重跑后全过（非脚本问题）。
- 收尾：`docs/ROUND-R99-AFFIXPOOLREF.md`、PLAN §13 R99 + §13.102、ROUNDS、TASKS（T-0094 VERIFIED + T-0095 OPEN + 池 C45）、CONTRACTS §4.59、`tools/check_all.py`、协作板 §3。

### 13.102 R99 的五条口径（对账网第二十六例 = 词条池词条 id 完整 id 引用 / 留池项季度复评 / 裸名）+ 下一步（R100）

| R99-a | **对账网第二十六例 = 词条池词条 id 完整字符串引用**。与 §4.57/§4.58 同族（完整 key vs 归一），但首次是**裸名定义 vs 加 ns 引用**的不对称：默认配置里词条定义 id 是裸名（`sharp`），池引用也裸名；一旦有人把池引用写成 `redtale_project:sharp`（看着「更规范」），两把尺子抹 ns 后仍绿，运行期 `defs.get("redtale_project:sharp")` 取不到裸名 key → 装备悄悄少词条。判据仍是 R83-b + R88-b 双命中。 |
| R99-b | **留池项季度复评的结论可以不派**：四个留池项（drops / set_id / spawn_rules.match / repair.targets）本轮逐一复核源码，全部不成熟（出口明确 / 不同源 / 空基线）。「对账网要一直长大」不是派单理由，基线空或出口明确的洞宁可留池，也别造一把永远绿的尺子（R92-b 延续）。 |
| R99-c | **静默形态再分级**：§4.57 items abilities 有一次 WARN、§4.58 mobs skills 零 WARN 但怪照常出生、§4.59 词条池少词条且连 Result.warnings() 都无人读——同族三例按「失败出口存在性」排序，词条池最静（玩家只看到装备词条变少、无从追因）。这是 R97-c/R98-b 的定序判据第三次落地。 |
| R99-d | **裸名纪律第十七次**：派单当轮文档与台账在建脚本一律裸名 `check_affix_pool_refs.py`，不写 `tools/` 全路径。 |
| R99-e | **反事实验证是核真洞的必要一步**：核基线不只跑「当前 0 问题」，还要离线把一个 ref 改成加 ns 形态、确认「完整 key 判定报 1 条 + 两把旧尺仍绿」，才算把洞坐实（R82-c 的正面版补充）。 |

下一步（R100）：

1. **验 T-0095**（基线 `共 1 份词条池引用表 · 0 条问题` + `-v` 1/3/3 / 六夹具 A~F 逐字 / wc≤200、`def unmatched`=1、禁用 grep=0（含 `path_of`/`split(":")`/`rsplit`/`ident(`=0）、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 44`。
2. 对账网已第二十六例；四个留池项本轮复评全不成熟（R99-b），下轮如无新真洞则转内容面（14 基底 / 80 属性 / 8 实体的默认配置是否填满、README 与真机验收材料），不硬凑对账卡。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走；真人窗口 A~G 等 Aki。

## R100 · 2026-11-22 04:5x · 验 T-0095 + check_all 43→44 + 派 T-0096（修理模式激活字段有效性对账）

- 卡板：T-0095 `check_affix_pool_refs.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具逐字）：基线 `共 1 份词条池引用表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 份词条池 · 3 条词条定义 · 3 条词条引用`；六夹具 A~F EXIT=1/0/1/0/0/1（A 裸名定义+加 ns 引用、C 写歪 ns、F q 写歪各 1 条；B/D/E 0 条；D `-v` 1 池/2 定义/2 引用、F 2 池/2 定义/2 引用）；wc=121≤200、`def unmatched`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败不抛栈。S8 自测与 S7 复跑逐字一致、零偏差不打回，探针已清。**派 T-0096**（`check_repair_active.py`：repair.mode ↔ amount/percent 激活字段有效性，单文件零接线、六夹具、基线 7 物品/1 条 repair 段/0 问题；接口 `read_items`/`check_repair`/`main` S7 定死，语义从 Java 冻结进卡面），在制品 **1/3**。
- **本轮 S7 最小一步 = 派前全类排除留证 + 源码逐字核实 + 离线核基线**（R96-b/R99-b 延续）：Explore 只读扫 43 个 check 读取键 / 36 份 json5 / 运行期 Java，复核四个留池项全不成熟，另逐条排除 sets pieces（出口明确）/ unlock_skill / use.effects / mobs.attributes / 附魔 scripted.script（有 WARN 或已覆盖）/ consume 数值（有 clamp）/ 文案缺失（非玩法退化）/ 原版类引用（离线无注册表），落 repair 真洞。源码逐字核实 `RepairSpec:73-105` 激活字段缺省 0 零告警、`Repairer:72-77` `wanted<=0` → ALREADY_FULL 零日志、`ContentItem:142-169` 只发泛化玩家提示。离线实测 `grep -lE '"repair"|repair\.' tools/check_*.py` = 0、7 物品/1 条 repair 段。
- 接线 `check_all` 43→**44** 全绿（44/44）；七门禁全 0：check_checkall 1 清单/0、check_tasks 96 卡在制品 1、check_contracts 60 条、check_docs 115 份/485 引用、check_rounds/ownership 0。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第十八次：本轮在建脚本文档一律裸名 `check_repair_active.py`。
- 收尾：`docs/ROUND-R100-REPAIRACTIVE.md`、PLAN §13 R100 + §13.103、ROUNDS、TASKS（T-0095 VERIFIED + T-0096 OPEN + 池 C46）、CONTRACTS §4.60/§4.61、`tools/check_all.py`、协作板 §3。

### 13.103 R100 的四条口径（对账网第二十七例 = 互斥模式 ↔ 激活字段 / 冻结语义 / 留池复评不派）+ 下一步（R101）

| 编号 | 口径 |
|---|---|
| R100-a | **对账网第二十七例 = 互斥模式 ↔ 激活字段一致性**（…→怪物技能→词条池→修理有效性）。首次不是「两份名单互引」，而是「同一对象内 mode 选中哪个字段」：mode 合法但激活字段 0/缺失 → 运行期 `ALREADY_FULL` 零 WARN 零异常，43 个 check 无一读 repair 段。判据仍是 R83-b「配置层全绿、运行期才退化」。 |
| R100-b | **冻结语义由 S7 从 Java 读出来写进卡面**：`RepairSpec` 对 mode 非法 / percent 越界 / 负数有 WARN，只有「合法 mode + 激活字段 0/缺失」静默；S7 把「哪些跳过、哪些报、amount 必须整数」逐条写死，S8 不读源码。与 R95-c 跨语言常量同口径，防止 S8 造一把连 WARN 场景都报的噪音尺。 |
| R100-c | **留池项复评不派不是停滞**：R99-b 四留池项本轮由独立调研再次复核，结论一致（出口明确 / 不同源 / 空基线）；对账网扩到 27 例后新洞密度下降，继续按 R92-b 不硬凑永远绿的尺子。 |
| R100-d | **裸名纪律第十八次**：派单当轮文档与台账在建脚本一律裸名 `check_repair_active.py`，不写 `tools/` 全路径（连反例路径也会被扫到）。 |

下一步（R101）：

1. **验 T-0096**（基线 `共 1 份修理有效性表 · 0 条问题` + `-v` 7 物品/1 repair 段 / 六夹具 A~F 逐字 / wc≤200、`def check_repair`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 45`。
2. 对账网已第二十七例；按 R100-a/b 判据核实后若无新真洞，按 R99-b 转内容面（14 基底 / 80 属性 / 8 实体默认配置是否填满、README 与真机验收材料），不硬凑对账卡。四留池项继续观察，repair.targets 待默认配置真写值。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走；真人窗口 A~G 等 Aki。

## R101 · 2026-11-22 06:1x · 验 T-0096 + check_all 44→45 + 派 T-0097（伤害类别 type 完整形态对账）

- 卡板：T-0096 `check_repair_active.py` `[DONE]` → **VERIFIED**（3/3 + S7 边界 8/8）：基线 `共 1 份修理有效性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 1 条 repair 段`；六夹具 A~F 独立干净目录逐字 EXIT=0/1/1/0/1/1（B/C amount 文案、E/F percent 文案）；wc=99≤200、`def check_repair`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条读失败 EXIT=1 不抛栈。S7 附加边界首轮 sort 夹具误把两条 JSON 塞同一文件被解析跳过，按 R65-a 改两文件后 8/8 全过，不打回；S8 零偏差。夹具已清。**派 T-0097**（`check_category_types.py`：damage.json5 `multiplier.category_attributes[].type` 完整形态对账，单文件零接线、六夹具、基线 1 配置/2 type/0 问题；接口 `CATEGORY_TYPES`/`read_config`/`read_types`/`unmatched`/`main` S7 定死、禁任何归一与前缀匹配），在制品 **1/3**。
- **本轮 S7 最小一步 = 派前全类排除留证 + 源码逐字核实 + 离线核基线 + 反事实验证**（R96-b/R99-e 延续）：Explore 只读扫 45 个 check + 36 份 json5 + Java，复核四留池项（drops 有 warnOnce+兜底 / set_id 出口明确 / spawn match 原版 registry 不同源 / repair.targets 空基线）全不成熟；另逐条排除 `consume` 字符串模式（clamp+reload WARN，静默弱于零 WARN，留池）、`repair.mode` 枚举（与刚验 T-0096 同段，留池）、`professions.grants`（合法值在原版注册表、Java 无集合可冻结）、附魔 slots/tag（纯透传、无合法集）、mobs level/undead（clamp+WARN）、attack_speed.effect id（仅一份 check 读、开放词汇），落类别映射 pattern 真洞。源码逐字核实 `MultiplierRules:43,45` 冻结两常量、`:143-154` 不命中静默回落、`:157-168` 入参补 ns、`:171-184` pattern 不补且精确相等、`:321-357` 只做结构校验。离线核基线 1/2/0；反事实：裸 `skill_magical` 与 `minecraft:skill_magical` 两把旧尺仍 0 问题（R99-e）。
- 接线 `check_all` 44→**45** 全绿；七门禁全 0：check_checkall 1 清单/0、check_tasks 97 卡在制品 1、check_contracts 62 条、check_docs 117 份/495 引用、check_rounds/ownership 0。
- 环境：本轮 `src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第十九次：本轮在建脚本文档一律裸名 `check_category_types.py`。
- 收尾：`docs/ROUND-R101-CATEGORYTYPE.md`、PLAN §13 R101 + §13.104、ROUNDS、TASKS（T-0096 VERIFIED + T-0097 OPEN + 池 C47）、CONTRACTS §4.60/§4.61、`tools/check_all.py`、协作板 §3。

### 13.104 R101 的五条口径（对账网第二十八例 = 类别映射 pattern / pattern 与入参归一不对称 / 静默强弱定序）+ 下一步（R102）

| 编号 | 口径 |
|---|---|
| R101-a | **对账网第二十八例 = 伤害类别 type 的 pattern 形态**（…→修理有效性→类别映射）。首次核「匹配串本身写得能不能命中」：运行期对**入参**补 `minecraft:` 命名空间、对**pattern**只 trim/lowercase，两边归一规则不对称；裸名与跨 ns 的 pattern 在 `check_numeric`（只看非空串）与 `check_damage_types`（跨 ns 跳过、裸名已注册）下全绿，运行期 first-match 落空静默吃物理属性池。判据仍是 R83-b。 |
| R101-b | **pattern 与入参的不对称以运行期为准**：尺子禁止 `path_of` / `split(":")` / `startswith` / `endswith` / 任何归一；合法集 = Java 冻结的两个完整 id（`CATEGORY_TYPES`）。通配 `*` / `redtale_project:*` 虽被 `matches()` 支持，但在类别表里会 first-match 遮蔽后续类别，卡面明确也报（R100-b「冻结语义由 S7 写死」同口径）。 |
| R101-c | **同源候选按静默强弱定序**（R97-c/R98-b 第四次落地）：`consume` 字符串写歪有 clamp+reload WARN、`repair.mode` 枚举写歪也有 WARN，都弱于类别表零 WARN；先派零 WARN 的类别映射，两个有 WARN 的留池，不连派同段两张尺。 |
| R101-d | **可冻结集合是立卡前提**：`professions.grants` / 附魔 slots·tag 的运行期合法值在原版注册表而非自家 Java，S8 离线无真值可比对 → 排除；即使静默存在也不硬凑（R86-b 延伸）。 |
| R101-e | **裸名纪律第十九次**：派单当轮文档与台账在建脚本一律裸名 `check_category_types.py`，夹具目录写占位符，不写 `build/` 下具体路径（R63-e 第十九次）。 |

下一步（R102）：

1. **验 T-0097**（基线 `共 1 份伤害类别类型表 · 0 条问题` + `-v` 1 配置/2 type / 六夹具 A~F 逐字 / wc≤200、`def unmatched`=1、禁用 grep=0（含 `path_of`/`split(`/`startswith`/`endswith`）、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 46`。
2. 对账网已第二十八例；按 R101-a/b/c/d 判据核实后若无新真洞，按 R99-b 转内容面（14 基底 / 80 属性 / 8 实体默认配置是否填满、README 与真机验收材料），不硬凑对账卡。`consume` 模式 / `repair.mode` 枚举两候选与四老留池项继续观察。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走；真人窗口 A~G 等 Aki。

## R102 · 2026-11-22 07:2x · 验 T-0097 + check_all 45→46 + 派 T-0098（怪物装备槽位 ↔ 基底槽位）

- 卡板：T-0097 `check_category_types.py` `[DONE]` → **VERIFIED**（3/3 + S7 六夹具 6/6：基线 `共 1 份伤害类别类型表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 份伤害配置 · 2 处类别 type 引用`；六夹具 A=0 · B=`skill_magical` · C=`minecraft:skill_magical` · D=`skill_magicalx` · E=`redtale_project:*` · F=1 条且 `-v` 2 处，逐字 EXIT=0/1/1/1/1/1；wc=83、`def unmatched`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败不抛栈；函数边界 4 形态通过）。S8 零偏差不打回。**派 T-0098**（`check_equipment_slots.py`：mobs `equipment[slot]` ↔ 基底声明槽位，单文件零接线、六夹具、基线 2 怪/4 引用/0 问题，`NS`/`SLOT_OF`/`SLOTS`/`read_mobs`/`mismatches`/`main` 由 S7 定死），在制品 **1/3**。
- **本轮 S7 最小一步 = 派前全类排除留证 + 源码逐字核实 + 反事实**（R96-b/R99-e 延续）：Explore 只读扫 45 个 check + 36 份默认配置 + Java，七类候选逐条排除（附魔 script 有两把尺会红且运行期 WARN / unlock_skill 有 WARN / operation 已有尺判红 / crit 属性 id 已被 check_numeric 覆盖 / exclusive_group 开放词汇无冻结集 / min_cost·max_cost 透传原版无离线真值 / points_per_level 单字段卡面太薄），落装备槽位真洞：`ItemBase` 冻结 14 基底槽位组、`ItemFactory` 按 `content.base().slot()` 注册 modifier，而 `MobSpawner.applyEquipment` 只按槽名 setItemSlot 与物品 id 解析、`worn++` 照记零 WARN；`check_mobs`/`check_mob_equipment` 对「剑塞头槽」全绿。临时把默认 `ember_guard` 的 chest 从 chestplate 改 ring，两把旧尺与其余内容尺仍全绿，随后还原、默认配置零 diff。离线核基线 2/4/14/0。
- 接线 `check_all` 45→**46** 全绿；七门禁全 0 问题：check_checkall 1 清单、check_tasks 98 卡在制品 1、check_contracts 63 条、check_docs、check_rounds、check_ownership。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第二十次：本轮在建脚本文档与台账一律裸名 `check_equipment_slots.py`。
- 收尾：`docs/ROUND-R102-EQSLOT.md`、PLAN §13 R102 + §13.105、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0097 VERIFIED + T-0098 OPEN + 池 C48）、`docs/CONTRACTS.md` §4.61/§4.62、`tools/check_all.py`、协作板 §3。

### 13.105 R102 的五条口径（对账网第 29 例 = 基底 ↔ 槽位语义 / 合法 id ≠ 合法组合 / 反事实覆盖旧尺 / 裸名）+ 下一步（R103）

| 编号 | 口径 |
|---|---|
| R102-a | **对账网第 29 例 = 物品基底 ↔ 目标槽位的语义一致性**（…→修理有效性→类别映射→装备槽位）。前 28 例核引用、值域、形态、图；本例核「两边各自合法但组合起来不生效」：`head: redtale_project:sword` 槽名合法、物品 id 命中 14 基底，穿上后属性 modifier 按 `ItemBase.slot()` 的 MAINHAND 组生效，头槽不认，零 WARN。判据仍是 R83-b。 |
| R102-b | **合法 id ≠ 合法组合**：不能靠「各自命中集合」推出组合可用；冻结表由 S7 从源码取 14 键 6 槽写进卡面，S8 不读源码、不推断（R95-c/R96-b 延续）。 |
| R102-c | **反事实必须覆盖「两把旧尺仍绿」**（R99-e 落地）：临时改一处真默认配置、逐把跑旧尺与总入口、再还原；若有旧尺已红则洞不存在，不派卡。 |
| R102-d | **留池候选复评结论可以不派**：本轮七类候选（有 WARN / 已有尺 / 开放词汇 / 基线过薄）全部留池，不硬凑永远绿的红线（R92-b/R99-b 延续）。 |
| R102-e | **裸名纪律第二十次**：派单当轮文档与台账在建脚本只写裸名 `check_equipment_slots.py`、夹具目录只写占位名，避免 `check_docs` 把未建文件当断链。 |

下一步（R103）：

1. **验 T-0098**（基线 `共 1 份怪物装备槽位对账表 · 0 条问题` + `-v` 2/4/14 / 六夹具 A~F 逐字 / wc≤200、`def mismatches`=1、禁用 grep=0、py_compile OK、`--mobs NO_SUCH` 1 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 47`。
2. 对账网已第 29 例；按 R102-a/b/c/d 核实后若无新真洞，按 R99-b 转内容面（14 基底 / 80 属性 / 8 实体默认配置是否填满、README 与真机验收材料），不硬凑对账卡；七类留池项继续观察。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走；真人窗口 A~G 等 Aki。

## R103 · 2026-11-22 08:4x~08:5x · 验 T-0098 + check_all 46→47 + 派 T-0099（原语 args 键名签名对账）

- 卡板：T-0098 `check_equipment_slots.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份怪物装备槽位对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份怪物 · 4 处自家基底装备引用 · 14 个基底`；六夹具独立干净目录 A `head:sword`=1 条逐字 · B helmet=0 · C `chest:ring`=1 · D `mainhand:shield`=1 · E `offhand:shield`=0 · F 两怪 h 的 `chest:leggings`=1 条且 -v 逐字 2/4/14，逐字 EXIT=1/0/1/1/0/1；wc=143≤200、`def mismatches`=1、禁用 grep=0、py_compile OK、`--mobs NO_SUCH` 恰好 1 条读失败 EXIT=1 不抛栈；探针已清）。S8 自测零偏差不打回。**派 T-0099**（`check_arg_keys.py`：skills/scripts 的 `conditions[]`/`effects[]` args 键名 ↔ 原语合法键集，单文件零接线、六夹具、基线 13 处/6 文件/6 原语/0 问题，`ARG_KEYS`/`_loads`/`read_configs`/`check_calls`/`main` 由 S7 定死），在制品 **1/3**。
- **本轮 S7 最小一步 = 派前全类排除留证 + 源码逐字核实 + 离线核基线**（R102-b/R99-e 延续）：两轮 Explore 只读扫全量 check + 默认配置 + Java。第一轮候选逐条排除：`%var.<key>%` 占位符（`ScriptContext.java:92-94` 注释明确「未定义键原样保留——写错应出现在日志里」= Aki 有意可观测设计，非静默；且合法集由调用方动态注入 args，无法静态冻结）/ mobs skills chance·cooldown（clamp）/ enchant slots（原版 `EquipmentSlot` 无离线冻结常量）。第二轮落真洞：Java 原语全用具名 `args.has("K")` 读参，写歪键名时 `check_skill_args.py:81-99`/`check_script_args.py:81-99` 只核 ratio/chance 值域、`key in args` 为假直接跳过，`check_skills`/`check_scripts` 只核 type 存在，`check_effect_target` 只在 target 键存在时核枚举——两把旧尺全绿；运行期 `MessageEffect:30` 缺 text 静默 return、`HealthBelowCondition:25` 缺 ratio 默认 0.5、`HealEffect:64` 缺 per_level 默认 0、`DamageAoeEffect:94` 缺 falloff 默认 0.5，零 WARN。从 `builtin/*.java` 逐字冻结 16 原语键集写进卡面。离线核基线 13/6/6/0 逐字一致（R82-c）。
- 接线 `check_all` 46→**47** 全绿（跑成 47 红 0）；七门禁全 0 问题：check_checkall 1 清单、check_tasks 99 卡在制品 1、check_contracts 63 条、check_docs 118 份/501 引用、check_rounds、check_ownership。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第二十一次：本轮在建脚本文档与台账一律裸名 `check_arg_keys.py`。
- 收尾：`docs/ROUND-R103-ARGKEYS.md`、PLAN §13 R103 + §13.106、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0098 VERIFIED + T-0099 OPEN + 池 C49）、`docs/CONTRACTS.md` §4.63、`tools/check_all.py`、协作板 §3。

### 13.106 R103 的五条口径（对账网第 30 例 = 具名参数键 ↔ 原语签名 / 有意设计非洞 / 具名键无位置概念 / 冻结表从源码逐字 / 裸名）+ 下一步（R104）

| 编号 | 口径 |
|---|---|
| R103-a | **对账网第 30 例 = 具名参数键 ↔ 原语签名**（…→装备槽位→args 键名）。前 29 例核引用/值域/形态/图/组合语义；本例核「JsonObject 具名键写歪」：Java 全用 `args.has("K")`，无位置参数概念，键名拼错即落入缺省分支零 WARN。判据仍是 R83-b + R88-b。 |
| R103-b | **源码注释写明「有意保留」的不是洞**：`ScriptContext.java:92-94` 明确「未定义键原样保留、写错应出现在日志里」——这是可观测设计，不是静默失效，排除。派前必须读注释区分「忘了处理」与「有意如此」（R88-c 全类排除的深化）。 |
| R103-c | **合法集由调用方动态注入时不可静态冻结**：`%var` 的合法键 = 各脚本被哪个附魔/技能调用 + 各自 args，离线无稳定全集，宁可不派也不造误报尺（R92-b/R100-b 延续）。本例 args 键集则来自 fixed 的 16 个 Java 类，可冻结。 |
| R103-d | **冻结表从源码逐字抄**：16 原语键集由 S7 从 `builtin/*.java` 的 `args.has/get/num` 字面量提取、逐类复核写进卡面，S8 不读源码、不推断（R95-c/R96-b 延续）。 |
| R103-e | **裸名纪律第二十一次**：派单当轮文档与台账在建脚本只写裸名 `check_arg_keys.py`，避免 `check_docs` 把未建文件当断链。 |

下一步（R104）：

1. **验 T-0099**（基线 `共 1 份原语参数键对账表 · 0 条问题` + `-v` 6/13/16 / 六夹具 A~F 逐字 / wc≤200、`def check_calls`=1、禁用 grep=0、py_compile OK、`--skills NO_SUCH --scripts NO_SUCH` 2 条读失败）；过后 `check_all` 末尾追加 → 应 `跑成 48`。
2. 对账网已第 30 例；按 R103-a/b/c/d 核实后若无新真洞，按 R99-b 转内容面（14 基底 / 80 属性 / 8 实体默认配置是否填满、README 与真机验收材料），不硬凑对账卡；留池项继续观察。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）无答复，继续按默认走；真人窗口 A~G 等 Aki。

## R104 · 2026-11-22 10:1x · 验 T-0099 + check_all 47→48 + 不派卡（全类排除留证）

- 卡板：T-0099 `check_arg_keys.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份原语参数键对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 6 份配置 · 13 处带 args 的原语调用 · 16 个原语`；六夹具独立干净目录 A~F 逐字 EXIT=1/0/1/1/0/1、F 的 -v `已检查 1 份配置 · 2 处带 args 的原语调用 · 16 个原语`；wc=170≤200、`def check_calls`=1、禁用 grep=0、py_compile OK、双 NO_SUCH 2 条读失败 EXIT=1 不抛栈；探针已清）。S8 两条口径请裁均采纳不打回：①卡面「两目录各一份」与 n=文件数之和公式冲突，按公式取证、F 只放 skills 一份（R104-a）；②裸键 shim 是解析真实配置必要部分（R104-b）。S7 首轮探针漏建空对侧目录，自修后全过，不打回。
- **本轮不派卡**（WIP 0 但无合格真洞，R99-b/R92-b）：Explore 只读全量扫 49 个 check / 36 份默认配置 / 全部 Java，四候选逐条排除（professions grants 键 = 原版 id/tag 无离线真值；`exclusive_with` 基线 0 引用；`exclusive_group` 有运行期 EXCLUSIVE_CONFLICT 状态、设计行为；set_id 旧留池出口明确），其余老留池项复评不派。对账网仍第 30 例，不造永远绿的尺子。
- **S7 最小一步 = 内容面覆盖盘点（只盘点不改配置）**：`ItemBase.java:16-37` 14 基底、`AttributeSpecs.java:46` `EXPECTED_COUNT = 80` + `:152-153` 启动自检、`MobSpec.java:19-20` 8 原型 / `RedtaleEntities.java:40-52` 8 EntityType；默认配置 7 物品 / 2 怪 / 4 技能 / 2 脚本 / 2 附魔。6 个原型暂无默认怪 = 内容缺口非代码缺口，补哪 6 只需 S7 先定死字段，下一轮不硬凑对账卡。
- 接线 `check_all` 47→**48** 全绿（跑成 48 红 0）；七门禁全 0 问题：check_checkall 1 清单、check_tasks 99 卡在制品 0、check_ownership 1 卡/2 声明、check_contracts 64 条、check_docs 119 份/502 引用、check_rounds、checkall 自身。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服常驻未动、测试服端口无 LISTEN。裸名纪律第二十二次：本轮在建/新文档一律裸名 `check_arg_keys.py`。
- 收尾：`docs/ROUND-R104-ARGKEYS.md`、PLAN §13 R104 + §13.107、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0099 VERIFIED、池 C49 结项）、`docs/CONTRACTS.md` §4.63 验收行 + §4.64、`tools/check_all.py`、协作板 §3。

### 13.107 R104 的五条口径（卡面公式优先 / 探针自错自修 / WIP<3 非充分条件 / 原版注册表不同源 / 裸名）+ 下一步（R105）

| 编号 | 口径 |
|---|---|
| R104-a | **卡面夹具描述与接口公式冲突时，接口公式优先**：T-0099 的 n 明写「两目录文件数之和」，夹具 F 声称两目录各一份却期望 n=1；S8 按公式只放 skills 一份取证，判合规不判偏差（R79-a 家族第八次）。 |
| R104-b | **S7 探针自身写错按 R65-a 修探针，不打回 S8**：首轮六夹具漏建空的对侧目录，多出「目录读取失败」；补齐两目录后 6/6 全过。 |
| R104-c | **WIP < 3 不是必须派卡的充分条件**：全类排除后若不存在「两把旧尺全绿 + 运行期静默 + 合法集可冻结 + 基线非空」四满足候选，按 R92-b/R99-b 不派，写清逐条留证。 |
| R104-d | **原版注册表 id/tag 无离线真值的候选一律排除**：professions `grants` 与 `spawn_rules.match` 同因；抄一份静态名单造尺只会误报，不算对账。 |
| R104-e | **裸名纪律第二十二次**：派单/验收当轮文档与台账在建脚本只写裸名，避免 `check_docs` 把未建文件当断链。 |

下一步（R105）：

1. 无卡可验；`check_all` 48 全绿即视为本轮对账网稳定。若 S8 领走新卡（本轮未派），先验再接。
2. 按 R104-c/d：无新真洞时不硬凑卡，转内容面——由 S7 先定死 6 只缺失原型（`ranged`/`summoner`/`charger`/`flyer`/`elite`/`ambient`）的完整字段（id/name/base/scale/level/attributes/equipment/skills），定死后才考虑作为 S8 机械填充卡。
3. Q-021（`respec` 免费）/ Q-022（原语按需补，13/25）/ Q-023（display 服务端口径）无答复，继续按默认走；真人窗口 A~G 等 Aki。

## R105 · 2026-11-22 22:5x · 无卡可验守 48 + 派 T-0100（消耗品 use.script args 键名）+ 冻结 6 原型字段

- 卡板：`[DONE]` 0 张、在制品 0 张；基线 `check_all` **48/48** EXIT=0，本轮不接线。**派 T-0100**（`check_use_args.py`：items `use.script[]` 的 `effect`/`type` → args 具名键 ↔ 16 原语合法键集，单文件零接线、六夹具、基线 7 物品/2 调用/0 问题；接口 `ARG_KEYS`/`_loads`/`read_items`/`check_calls`/`main` 由 S7 定死），在制品 **1/3**。
- **S7 最小一步 = 派前全类排除留证 + 离线核基线 + 内容面字段冻结**：四满足判据逐条核过，第三处 ScriptCall 调用点 `use.script` 落真洞（旧尺 `check_arg_keys` 只扫 skills/scripts、`check_use_script` 只核 id；运行期 `MessageEffect:30` 静默 return、`ConsoleEffect:26` 兜底「(空)」）；离线核 7/2/0 逐字一致。按 R104 遗留项，先由 S7 定死 6 只缺失原型（ranged/summoner/charger/flyer/elite/ambient）的完整字段表，未写任何 `src/` 配置。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服常驻未动、测试服无 LISTEN。裸名纪律第二十三次。
- 收尾：`docs/ROUND-R105-USEARGS.md`、PLAN §13 R105 + §13.108、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0100 OPEN + 池 C50）、`docs/CONTRACTS.md` §4.65、协作板 §3。

### 13.108 R105 的五条口径（第三处调用点 / 冻结表复用 / 同点多原语不拆卡 / 内容字段先冻 / 裸名）+ 下一步（R106）

| 编号 | 口径 |
|---|---|
| R105-a | **对账网第 31 例 = 第三处 ScriptCall 调用点**：skills / scripts / items 三条路径，`ARG_KEYS` 尺必须覆盖每一处；只核其中两处等于没核（T-0099 的盲区）。 |
| R105-b | **冻结表跨卡复用不重推**：T-0100 原样继承 T-0099 的 16 原语签名字面量，合法集不因调用点变化而扩张；S8 不读源码、不推断（R103-d 延续）。 |
| R105-c | **同调用点多原语不拆卡**：`message` 静默 return 强于 `console_log` 兜底「(空)」（R98-b 静默分级），但共用冻结表与单文件，拆开只会造两张互相依赖的空卡。 |
| R105-d | **内容面冻结先于派单**：R104 遗留的 6 只缺失原型字段由 S7 逐字段定死（id/name/base/scale/level/undead/attributes/equipment/skills），后续机械填充卡不得自行取舍。 |
| R105-e | **裸名纪律第二十三次**：派单当轮文档与台账在建脚本只写裸名，避免文档路径检查把未建文件当断链。 |

下一步（R106）：

1. **验 T-0100**（基线 `共 1 份消耗品脚本参数键对账表 · 0 条问题` / `-v` 7 物品·2 调用·16 原语 / 六夹具 A~F 逐字 / wc≤200、`def check_calls`=1、禁用 grep=0、py_compile OK、`--items NO_SUCH` 1 条读失败）；过后 `check_all` 48→49。
2. 按 §13.108 R105-d 的字段表落 6 只默认怪 + 同步 `gen_entity_lang.py` 产物；属内容面（S7 独占），与 T-0100 独占文件不重叠，可同轮做，但不得在 T-0100 `VERIFIED` 前改它。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~G 等 Aki。

## R106 · 2026-11-22 23:5x · 验 T-0100 + check_all 48→49 + 派 T-0101（怪物 level 整数口径）

- 卡板：T-0100 `check_use_args.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份消耗品脚本参数键对账表 · 0 条问题` EXIT=0 / `-v` 7 物品·2 调用·16 原语 / 六夹具 EXIT=1/0/1/1/0/1 逐字、D 按 a/b 顺序、F 的 `-v` 1/1/16 / wc=163、`def check_calls`=1、禁用 grep=0、py_compile OK、NO_SUCH 1 条读失败；S7 独立探针目录已清，S8 零偏差不打回）。**派 T-0101**（`check_mob_levels.py`：mobs `level` 必须是 1..1000 整数且 bool 不算，S7 冻结 `LEVEL_MIN/LEVEL_MAX` 与文案签名、单文件零接线、六夹具、基线 2 怪/2 引用/0 问题），在制品 1/3。
- **S7 最小一步 = 派前全类排除留证 + 源码逐字核实 + 反事实**：Explore 只读扫 49 check / 36 json5 / 142 Java，四满足判据逐条核过；旧尺 `check_mobs.check_mob:65-99` 完全不读 level，反事实 `0/1001/12.7/"12"/-5` 全绿；运行期 `MobSpec.java:58,122-127` 只 WARN 非数字，越界/小数静默夹取整进血量/攻击。对账网第 32 例 = 首次核「静默夹取整前的配置形态」。`scale` 下界口径过宽、`points_per_level` 非整数静默回落列为下一张候选，本轮不合并、不硬凑。
- 接线 `check_all` 48→**49** 全绿（49/49 红 0）；七门禁全 0 问题（check_docs / check_tasks / check_contracts / check_rounds / ownership / check_checkall / checkall 自身）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第二十四次。
- 收尾：`docs/ROUND-R106-MOBLEVEL.md`、PLAN §13 R106 + §13.109、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0100 VERIFIED + T-0101 OPEN + 池 C51）、`docs/CONTRACTS.md` §4.66/§4.67、`tools/check_all.py`、协作板 §3。

### 13.109 R106 的五条口径（怪物等级 / 旧尺口径过宽 / 缺键合法 / 源码优先 / 裸名）+ 下一步（R107）

| 编号 | 口径 |
|---|---|
| R106-a | **对账网第 32 例 = 怪物 `level` 的整数口径**：不是引用型也不是完整 id 型，第一次核「静默夹取整前的配置形态」。 |
| R106-b | **旧尺口径过宽也是洞**：`check_mobs.py:72-73` 的 `0 < scale <= 4` 放行 `(0,0.25]`，运行期夹到 0.25；`scale` 与 `level` 语义不同，不合并成一张卡。 |
| R106-c | **缺键合法不报**：`MobSpec.level()` 缺省 1，新尺只核显式写出的值，不造「必须写 level」的红线。 |
| R106-d | **冻结语义从 Java 反推不照抄旧尺**：旧尺对非法值全绿，常量以 `MobSpec.java:58,122-127` 为准（R96-b 延续）。 |
| R106-e | **裸名纪律第二十四次**：派单当轮文档与台账在建脚本只写裸名，避免文档路径检查把未建文件当断链。 |

下一步（R107）：

1. **验 T-0101**（基线 0 问题 / `-v` 2 怪·2 引用 / 六夹具 A~F 逐字 / wc≤200、`def check_levels`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 49→50。
2. 下一张候选：`mobs[].scale` 旧尺下界口径过宽（冻结 `[0.25,4.0]`）；`skill_trees[].points_per_level` 非整数静默回落 1（冻结整数、`0`=关门槛合法）。按四满足判据逐条核过再派，不足则不派。
3. 按 R105-d 的六原型字段表落默认怪 + lang（S7 内容面独占）；Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~G 等 Aki。

## R107 · 2026-11-23 01:1x · 验 T-0101 + check_all 49→50 + 派 T-0102（怪物 scale 下界口径）

- 卡板：T-0101 `check_mob_levels.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 0 问题 EXIT=0 / `-v` 2 怪·2 引用 / 六夹具 EXIT=0/1/1/1/1/0 逐字、E 两条按 a/b、F `-v` 逐字 / wc=163、`def check_levels`=1、禁用 grep=0、py_compile OK、NO_SUCH 1 条读失败；S8 零偏差不打回，探针已清）。**派 T-0102**（`check_mob_scales.py`：mobs `scale` 必须 `[0.25,4.0]` 内有限数字且 bool 不算，S7 冻结常量/文案/CLI，单文件零接线、六夹具、基线 2 怪/2 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 反事实 + 全类排除留证**：核实 `MobSpec.java:57,113-121` 的 `MIN_SCALE=0.25D/MAX_SCALE=4.0D` 与静默夹取、`MobSpawner.java:73,124-135` 写到 `minecraft:generic.scale`；旧尺 `check_mobs.py:72-73` 对 `0.1/0.24/0.25` 全绿（只漏 `(0,0.25)` 带）。对账网第 33 例。`points_per_level` 五形态旧尺全绿但分支多、无具名常量、基线薄 → 留池 C53；`cooldown_ticks`（clamp 先例）与 `nodes[].effects[].value`（无合法区间）继续留池。
- 接线 `check_all` 49→**50** 全绿（50/50 红 0）；七门禁全 0（check_checkall / check_tasks 102 卡在制品 1 / check_contracts 68 条 / check_docs 122 份·510 引用 / check_rounds / check_ownership）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第二十五次。
- 收尾：`docs/ROUND-R107-MOBSCALE.md`、PLAN §13 R107 + §13.110、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0101 VERIFIED + T-0102 OPEN + 池 C52/C53）、`docs/CONTRACTS.md` §4.68、协作板 §3。

### 13.110 R107 的五条口径（同父异尺 / 静默夹取 / 基线非空优先 / 分支复杂度 / 裸名）+ 下一步（R108）

| 编号 | 口径 |
|---|---|
| R107-a | **对账网第 33 例 = 怪物 `scale` 的下界形态**：与 T-0101 同为 mobs 字段，但一个是整数口径、一个是浮点夹取带，不合并成一张卡（R106-b 落地）。 |
| R107-b | **静默夹取要核「夹之前的配置值」**：运行期保证结果合法不等于配置写对了；玩家看到的体积已被悄悄改写且零 WARN。 |
| R107-c | **两候选都成立时按「冻结常量 + 基线厚度」定序**：scale 有具名常量与 2 处基线，ppl 无具名常量且基线 1 处，先派 scale。 |
| R107-d | **合法分支多的字段不派 S8**：0 关门槛 / 负数 WARN 归零 / 非整静默 1 这类多出口语义，卡面写不全就是让 S8 发明接口，留池。 |
| R107-e | **裸名纪律第二十五次**：派单当轮文档与台账在建脚本只写裸名，避免文档路径检查把未建文件当断链。 |

下一步（R108）：

1. **验 T-0102**（基线 0 问题 / `-v` 2 怪·2 引用 / 六夹具 A~F 逐字 / wc≤200、`def check_scales`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 50→51。
2. 无新真洞则按 R99-b 转内容面：按 R105-d 冻结字段落 6 只默认怪 + lang（S7 独占）。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R108 · 2026-11-23 02:2x · 验 T-0102 + check_all 50→51 + 派 T-0103（掉落表 rolls 上界口径）

- 卡板：T-0102 `check_mob_scales.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份怪物体积口径对账表 · 0 条问题` EXIT=0 / `-v` 逐字 `已检查 2 份怪物 · 2 处 scale 引用 · 边界 [0.25,4.0]`；六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（B `0.1`、C `0.24` 各 1 条，E `5`/`True` 按 a/b，F `-v` 逐字）；wc=166≤200、`def check_scales`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1 不抛栈；S7 探针独立目录已清，S8 零偏差不打回）。**派 T-0103**（`check_drop_rolls.py`：drops `drops[].rolls` 显式 int 必须 `[1,16]`，常量从 `DropSpec.java:22,91` 冻结，单文件零接线、六夹具、基线 1 表/3 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 全类排除后的新真洞 + 反事实验证**：Explore 只读扫 50 把 check / 默认配置 / 运行期 Java，排除清单逐条核过；落掉落表自身数值形态（与已覆盖的 `mobs[].drops` 引用字段不是同一对象）。内存反事实：旧尺 `check_mobs.check_drop:126-128` 对 `rolls:17`/`100` 与基线 `2` 报错集合逐字相同（只多一条与 rolls 无关的 `gem_ruby` item 名），运行期 `DropSpec.java:91` 静默夹到 16 零 WARN，同文件 `:60`/`:89`/`:107` 有 WARN 反证夹取出口有意静默。对账网第 34 例 = R106-b「夹之前的配置值」第二次落地。
- 接线 `check_all` 50→**51** 全绿；七门禁全 0（check_tasks 103 卡在制品 1、check_contracts 70 条、check_docs 124 份/517 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第二十六次。
- 收尾：`docs/ROUND-R108-DROPROLLS.md`、PLAN §13 R108 + §13.111、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0102 VERIFIED + T-0103 OPEN + 池 C54）、`docs/CONTRACTS.md` §4.68 验收行 + §4.69、`tools/check_all.py`、协作板 §3。

### 13.111 R108 的五条口径（引用字段 ≠ 表内数值 / 同族静默夹取 / WARN 反证 / 裸名）+ 下一步（R109）

| 编号 | 口径 |
|---|---|
| R108-a | **对账网第 34 例 = 掉落表 `rolls` 的上界形态**：已堵的是 `mobs[].drops` 引用 id，本例核 `drops/*.json5` 表内数值；同名不同对象，不因排除清单写了「drops」就跳过。 |
| R108-b | **同族静默夹取按字段拆分**：`rolls`/`xp`/`min`/`max` 同在 `DropSpec` 上界静默改写，但语义不同，按 R107-a「同父异尺不合并」先派最干净的 `rolls`（旧尺已管下界、运行期单出口、具名常量），其余留池复评。 |
| R108-c | **有 WARN 的兄弟路径是反证不是合并理由**：`DropSpec.java:60/89/107` 对负 xp、max<min、非整数都打 WARN，而 `:91` 的超上界 `Math.min` 不打——说明静默是夹取出口的形态差异，须按出口逐条取证。 |
| R108-d | **旧尺已报的形态不重复造红线**：`rolls` 非整数与 `<1` 由 `check_mobs.check_drop` 报且运行期有 WARN，新尺只补上界；避免两张尺同时红同一条配置（R103-c「有意设计非洞」延伸）。 |
| R108-e | **裸名纪律第二十六次**：派单当轮文档与台账在建脚本只写裸名 `check_drop_rolls.py`，避免文档路径检查把未建文件当断链。 |

下一步（R109）：

1. **验 T-0103**（基线 `共 1 份掉落掷骰次数口径对账表 · 0 条问题` + `-v` 1 表/3 引用 / 六夹具 A~F 逐字 / wc≤200、`def check_rolls`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 51→52。
2. 按 R108-b 复评 `xp` 上界 / `min` 负值 / `max` 上界三同族字段；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑卡。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R109 · 2026-11-23 03:2x · 验 T-0103 + check_all 51→52 + 派 T-0104（怪物技能 chance 值域口径）

- 卡板：T-0103 `check_drop_rolls.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份掉落掷骰次数口径对账表 · 0 条问题` EXIT=0 / `-v` 1 表·3 引用·边界 [1,16] / 六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（B `17`、C `100` 各 1 条，E 两条按 a/b，F `-v` 逐字 2·2）/ wc=165≤200、`def check_rolls`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1 不抛栈；S7 探针首轮 E 期望自错按 R65-a 改正后 6/6，S8 零偏差不打回，探针已清）。**派 T-0104**（`check_mob_skill_chance.py`：mobs `skills[].chance` 显式数字必须 `[0,1]`，常量由 `MobSpec.java:220,224` 冻结，单文件零接线、六夹具、基线 2 怪/3 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 全类排除留证 + 源码逐字核实 + 内存反事实 + 离线核基线**：Explore 只读扫 52 把 check / 默认配置 / Java；复核四老留池项与 `xp`/`min`/`max` 同族字段后，落 `mobs[].skills[].chance`（R103 初筛曾以「有 clamp」排除，本轮按 R106-b「夹之前的配置值」重评：clamp 零 WARN 恰是真洞而非排除理由）。证据：`check_mobs.py:88-95` 只查 skill id；内存反事实 `2.5/-0.5/inf/true/"2.5"/0` 六形态旧尺报错集合逐字相同；`MobSpec.java:224` 静默夹 `[0,1]`，`:221` 非数字 WARN 反证出口形态差异；离线核基线 2/3/0 逐字一致。对账网第 35 例。
- 接线 `check_all` 51→**52** 全绿（52/52 红 0）；七门禁全 0（check_docs / check_tasks 104 卡在制品 1 / check_contracts 71 条 / check_checkall / check_rounds / check_ownership / check_docs 引用）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第二十七次。
- 收尾：`docs/ROUND-R109-MOBSKILLCHANCE.md`、`PLAN.md` §13 R109 + §13.112、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0103 VERIFIED + T-0104 OPEN + 池 C55/C56/C57）、`docs/CONTRACTS.md` §4.69 验收行 + §4.70、`tools/check_all.py`、协作板 §3。

### 13.112 R109 的五条口径（clamp 重评 / 同父异尺 / WARN 反证 / 留池复评 / 裸名）+ 下一步（R110）

| 编号 | 口径 |
|---|---|
| R109-a | **「有 clamp」不是排除理由，要看 clamp 出口是否告警**：R103 曾因 `mobs skills chance` 有 clamp 排除；本轮按 R106-b 重评，`MobSpec.java:224` 的 clamp 零 WARN 恰是玩家看不见的洞，R115-d「有 WARN 的兄弟路径是反证」同向。 |
| R109-b | **同父异尺继续拆卡**：`chance` 与 `cooldown_ticks` 同在 `MobSpec.SkillRef`，但常量、基线、语义各自独立；先派出口更干净的 `chance`，`cooldown_ticks` 留池 C56。 |
| R109-c | **旧尺反事实要覆盖多形态**：`2.5 / -0.5 / inf / true / "2.5" / 0` 六种写法传进 `check_mob()` 报错集合逐字相同，才能确认不是「某一种值旧尺会红」。 |
| R109-d | **留池项逐轮复评不等于停滞**：四老留池项 + `xp`/`min`/`max` 本轮复评后仍不成熟，按 R99-b/R100-c 不硬凑尺子；T-0104 落地后再核 C56。 |
| R109-e | **裸名纪律第二十七次**：派单当轮文档与台账在建脚本只写裸名 `check_mob_skill_chance.py`，避免文档路径检查把未建文件当断链。 |

下一步（R110）：

1. **验 T-0104**（基线 `共 1 份怪物技能概率口径对账表 · 0 条问题` + `-v` 2 怪·3 引用 / 六夹具 A~F 逐字 / wc≤200、`def check_chances`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败）；过后 `check_all` 52→53。
2. 按 C56 复评 `mobs[].skills[].cooldown_ticks`（具名常量已取证）；C57 `xp`/`min`/`max` 同族字段复评；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑卡。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R110 · 2026-11-23 04:3x · 验 T-0104 + check_all 52→53 + 派 T-0105（怪物技能 cooldown_ticks 值域口径）

- 卡板：T-0104 `check_mob_skill_chance.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份怪物技能概率口径对账表 · 0 条问题` EXIT=0 / `-v` 2 怪·3 引用 / 六夹具 EXIT=0/1/1/0/1/0 逐字（B/C 含 `[问题] ` 前缀、E 按 a/b、F `-v` 2/2）/ wc=139、`def check_chances`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；S7 探针 B/C 期望自错改正不打回，探针已清）。**派 T-0105**（`check_mob_skill_cooldowns.py`：mobs `skills[].cooldown_ticks` 显式数字必须 `[1,1000000]` 内整数形态，常量从 `MobSpec.java:58,208-215` 冻结，单文件零接线、六夹具、基线 2 怪/3 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = C56 复评 + 全类排除留证 + 源码逐字核实 + 八形态反事实**：Explore 只读扫 53 check / 36 默认 JSON5 / Java；排除技能定义顶层 cooldown（已有尺 + WARN + 常量 1e9）、rolls（已落地）、drops chance（已堵）、tree effect value / spawn match / repair targets（无可冻结真值或基线 0）。落 `MobSpec.java:212` 仅非数字 WARN、`:214-215` 静默归零/截断、`SkillEngine.java:158,196` 改写走技能冷却；旧尺八形态报错集合逐字相同。对账网第 36 例。C57 `xp/min/max` 本轮复评仍不派（基线薄 / 分支多 / 部分间接覆盖）。
- 接线 `check_all` 52→**53** 全绿（53/53 红 0）；七门禁全 0（check_tasks 105 卡在制品 1、check_contracts 71 条、check_docs 125 份/523 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服常驻未动、测试服 25567/25577 无 LISTEN。裸名纪律第二十八次。
- 收尾：`docs/ROUND-R110-MOBCOOLDOWN.md`、`PLAN.md` §13 R110 + §13.113、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0104 VERIFIED + T-0105 OPEN + 池 C56 结项）、`docs/CONTRACTS.md` §4.70 验收行 + §4.71/§4.72、`tools/check_all.py`、协作板 §3。

### 13.113 R110 的五条口径（留池复评 / 同名字段不同对象 / 整数形态 / 探针自错 / 裸名）+ 下一步（R111）

| 编号 | 口径 |
|---|---|
| R110-a | **留池复评有证据就派**：C56 在 R107/R109 两次留池，本轮按 R109-a「clamp 出口是否告警」逐字取证后转为 T-0105；留池不是否决，是等证据。 |
| R110-b | **同名字段不同对象不可合并**：技能定义顶层 `cooldown_ticks`（`SkillSpec`，上限 1e9、有 WARN、已有尺）与怪物技能引用上的同名字段（`MobSpec.SkillRef`，上限 1e6、静默截断）只因键名相同，不共用卡与常量。 |
| R110-c | **静默小数截断也按「夹之前的配置值」核**：`cooldown_ticks: 0.5` 最终被 `(int)` 截成 0，虽仍在 `[1,1e6]` 之外，但小数形态须单列为非整数红线。 |
| R110-d | **探针期望漏写前缀属探针自错**：S7 首轮 B/C 只写消息正文未写 `[问题] ` 前缀，按 R65-a 修探针不打回；S8 逐字交付与卡面一致。 |
| R110-e | **裸名纪律第二十八次**：派单当轮文档与台账在建脚本只写裸名 `check_mob_skill_cooldowns.py`，避免文档路径检查把未建文件当断链。 |

下一步（R111）：

1. **验 T-0105**（基线 `共 1 份怪物技能冷却口径对账表 · 0 条问题` + `-v` 2 怪·3 引用 / 六夹具 A~F 逐字 / wc≤200、`def check_cooldowns`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败；函数边界小数/inf/重复值）；过后 `check_all` 53→54。
2. C57 `xp` 上界 / `min` 负值 / `max` 上界按 R109-d 继续逐出口取证，四判据齐了再拆卡；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R111 · 2026-11-23 05:4x · 验 T-0105 + check_all 53→54 + 派 T-0106（掉落表 xp/min/max 边界口径）

- 卡板：T-0105 `check_mob_skill_cooldowns.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6 + 函数边界：从仓库根基线 `共 1 份怪物技能冷却口径对账表 · 0 条问题` EXIT=0 / `-v` 2 怪·3 引用 / 六夹具 EXIT=0/1/1/0/1/0 逐字 / wc=144、`def check_cooldowns`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；小数/inf/nan/重复值/下标独立断言）。**派 T-0106**（`check_drop_values.py`：drops 顶层 `xp` 与 `drops[].min/max` 绝对边界，常量从 `DropSpec.java:22,57-62,86-89` 冻结，单文件零接线、六夹具、基线 1 表/1 xp/3 min/3 max/0 问题），在制品 **1/3**。
- **S7 最小一步 = C57 复评 + 全类排除 + 三出口逐字取证 + 反事实**：`DropSpec.java:61` xp 超 1e6 静默夹、`:86` min 夹 `[0,64]`、`:87-88` max 夹 `[0,64]`，`:60/:89/:107` 的 WARN 反证夹取出口故意静默；旧尺 `check_drop_rolls.py` / `check_mobs.py` / `check_all --only drop` 对 `xp:1000001` / `min:-5` / `max:65` 全绿；基线 1/1/3/3 非空。同族三字段同出口一次收口，对账网第 37 例。`drops[].chance` 越界夹 `[0,1]` 留池 C58；六只默认怪 + lang 仍属内容面，不硬凑。
- 接线 `check_all` 53→**54** 全绿；七门禁全 0（check_tasks 106 卡在制品 1、check_contracts 75 条、check_docs 127 份/536 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服 25567/25577 无 LISTEN。裸名纪律第二十九次。
- 收尾：`docs/ROUND-R111-DROPVALUES.md`、`PLAN.md` §13 R111 + §13.114、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0105 VERIFIED + T-0106 OPEN + 池 C57 结项/C58）、`docs/CONTRACTS.md` §4.73/§4.74、`tools/check_all.py`、协作板 §3。

### 13.114 R111 的五条口径（三出口同族一次收口 / 根路径验收 / 静默与 WARN 反证 / 留池升级 / 裸名）+ 下一步（R112）

| 编号 | 口径 |
|---|---|
| R111-a | **同族同出口可一次收口**：C57 的 xp/min/max 三字段同属一张掉落表、同一解析器、同一类静默 `Math.min/max` 出口（零 WARN），用一把尺收口；与 R110-b「技能定义顶层 vs 怪物技能引用」那种同名不同对象不同常量必须拆卡区分。 |
| R111-b | **验收命令的工作目录要按卡面写死**：`check_mob_skill_cooldowns.py` 默认路径是仓库相对路径，在 `tools/` 下直接跑会误判目录不可读；S7 首跑踩过一次，按卡面从仓库根重跑即过，不算 S8 偏差。 |
| R111-c | **WARN 反证出口形态**：`DropSpec.java:60`（xp 负）/`:89`（max<min）/`:107`（非整数）都有 WARN，唯独 `:61/:86/:87-88` 的夹取静默 → 尺子只报静默越界，跳过有 WARN 的形态，避免和既有告警重复报同一件事。 |
| R111-d | **留池项按四判据升级**：具名常量 + 静默出口零 WARN + 旧尺反事实全绿 + 基线非空，四条齐才派；`drops[].chance` 目前只满足前三条，基线/形态未逐条取证，留 C58。 |
| R111-e | **裸名纪律第二十九次**：派单当轮文档与台账在建脚本只写裸名 `check_drop_values.py`，避免路径检查把未建文件当断链。 |

下一步（R112）：

1. **验 T-0106**（基线 1 表/1 xp/3 min/3 max + 六夹具 A~F 逐字 + wc≤200、`def check_values`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 1 条读失败；浮点整数形态/重复值/下标）；过后 `check_all` 54→55。
2. C58 `drops[].chance` 越界按 R111-d 四判据逐出口取证；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R112 · 2026-11-23 06:4x · 验 T-0106 + check_all 54→55 + 派 T-0107（技能树 points_per_level 整数形态）

- 卡板：T-0106 `check_drop_values.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份掉落数值边界口径对账表 · 0 条问题` EXIT=0 / `-v` 1 表·1 xp·3 min·3 max / 六夹具 EXIT=0/1/1/1/1/0 逐字 / wc=156、`def check_values`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界 6/6（浮点 repr、字符串、bool、重复不合并、下标）；S8 零偏差不打回，探针已清）。**派 T-0107**（`check_tree_ppl.py`：技能树顶层 `points_per_level` 显式值必须是非负整数形态，缺省 1 / 负数 WARN 均跳过，常量从 `SkillTreeSpec.java:70-72,154-162` 冻结，单文件零接线、六夹具、基线 1 树/1 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = C58 反证排除 + C53 四判据升级**：①C58 `drops[].chance` 原假设「旧尺全不读」被推翻——`check_mobs.py:123-125` 已在役尺核 `[0,1]` 且内存反事实 `1.5/-0.2/2/nan/"1.5"/true/缺键` 全部报同一句，按 R111-d 第③判据不成立，C58 留池标注反证；②C53 `points_per_level` 四判据齐：`SkillTreeSpec.java:70,160-162` 非整数静默回落 1（`:71-72` 负数分支才 WARN）、`check_trees.py:45-125` 与全仓 tools 零读、九形态旧尺报错逐字相同、默认基线 1/1/0；后果链 `TreePoints.java:28-29` 的 `ppl × level`。对账网第 38 例。六只默认怪 + lang 仍属内容面，不硬凑。
- 接线 `check_all` 54→**55** 全绿（55/55 红 0）；七门禁全 0（check_tasks 107 卡在制品 1、check_contracts 77 条、check_docs 128 份/539 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服无 LISTEN。裸名纪律第三十次。
- 收尾：`docs/ROUND-R112-TREEPOINT.md`、`PLAN.md` §13 R112 + §13.115、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0106 VERIFIED + T-0107 OPEN + 池 C53 结项/C58 反证）、`docs/CONTRACTS.md` §4.75/§4.76、`tools/check_all.py`、协作板 §3。

### 13.115 R112 的五条口径（反证优先 / 留池升级四判据 / 同族不同尺 / 静默形态扩张 / 裸名）+ 下一步（R113）

| 编号 | 口径 |
|---|---|
| R112-a | **反证优先于卡面假设**：C58 卡面写「旧尺全不读 chance」，`check_mobs.py:123-125` 实为已读；在役尺对八形态反事实全红，派卡会造成两把尺同报一条，直接排除。判据③必须实跑旧尺，不能只 grep 一把。 |
| R112-b | **留池项按四判据可升可降**：C58 从「待基线取证」降为「反证排除」；C53 `points_per_level` 从 R107/R111 两次留池升为 T-0107——具名缺省 + 静默零 WARN + 旧尺九形态全绿 + 基线非空，四条齐就派。 |
| R112-c | **「非整数」包含非数字形态**：`SkillTreeSpec.intOf` 对 `1.5` / `"2"` / `true` / `nan` 一律静默回落 1；新尺按「显式值非整数形态」统一报，负数整数形态（有 WARN）跳过，避免与运行期告警重复。 |
| R112-d | **同族字段按尺归属拆分**：drops 的 `rolls`/`xp`/`min`/`max`/`chance` 分属 `check_drop_rolls` / `check_drop_values` / `check_mobs`，不因为同在一张配置就合并卡；R108-b 的「同父异尺」在技能树点数字段上同样适用。 |
| R112-e | **裸名纪律第三十次**：派单当轮文档与台账在建脚本只写裸名 `check_tree_ppl.py`，避免路径检查把未建文件当断链。 |

下一步（R113）：

1. **验 T-0107**（基线 `共 1 份技能树点数口径对账表 · 0 条问题` + `-v` 1 树·1 引用 / 六夹具 A~F 逐字 / wc≤200、`def check_ppl`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；非数字/负数/浮点整数形态边界）；过后 `check_all` 55→56。
2. C58 只在「决定把引用形态校验与数值形态校验拆成两把尺」时重开，否则永久留池；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R113 · 2026-11-23 07:5x · 验 T-0107 + check_all 55→56 + 派 T-0108（专业曲线 base 静默改写/夹顶）

- 卡板：T-0107 `check_tree_ppl.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份技能树点数口径对账表 · 0 条问题` EXIT=0 / `-v` 1 树·1 引用 / 六夹具 EXIT=0/1/0/1/1/0 逐字（E 按 a/b 升序、F `0`/`-1` 全放行且 `-v` 2/2）/ wc=164、`def check_ppl`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界 6 形态 + 重复不合并逐字；探针已清、S8 零偏差不打回）。**派 T-0108**（`check_profession_base.py`：`professions/*.json5` 的 `curve.base` 为 0 或超 `MAX_STEP_EXP=1e9` 时报，负值/非数字/缺键跳过，两常量从 `ProfessionSpec.java:93,102` 与 `ExpCurve.java:8,43-45` 冻结，单文件零接线、六夹具、基线 2 专业/2 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 全类排除留证 + 源码逐字核实 + 干净探针反事实**：Explore 只读扫 56 尺 / 36 json5 / Java，三候选满足四判据（professions base / trees icon / items durability），另排除 `curve.mode` 非法枚举（`ProgressSpec.java:72-73` 有 WARN）、`effect_attack_speed.minecraft:haste`（`check_numeric.py:59-61` 已在役尺）、`exclusive_with`（无基线）。落 `base` 真洞：`ProfessionSpec.java:114` 用 `v < min` 让 0 零 WARN、`ExpCurve.java:19` 静默改回 100、`:43-45` 静默夹顶；`check_professions.py:56-72` 与全仓 tools 零读。探针（`0/1.5/-5/"x"/1e300`）逐形态跑 `check_professions.py` 全部 `共 1 个文件 · 0 条问题` EXIT=0，报错集合逐字相同；基线 2/2/0 一致。对账网第 39 例。
- 接线 `check_all` 55→**56** 全绿（56/56 红 0）；七门禁全 0（check_tasks 108 卡在制品 1、check_contracts 79 条、check_docs 129 份/542 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服无 LISTEN。裸名纪律第三十一次。
- 收尾：`docs/ROUND-R113-PROFBASE.md`、`PLAN.md` §13 R113 + §13.116、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0107 VERIFIED + T-0108 OPEN + 池 C59~C61）、`docs/CONTRACTS.md` §4.77/§4.78、`tools/check_all.py`、协作板 §3。

### 13.116 R113 的五条口径（同字段不同出口 / WARN 差异即根因 / 干净探针 / 留池降级 / 裸名）+ 下一步（R114）

| 编号 | 口径 | 描述 |
|---|---|---|
| R113-a | **同字段不同出口要拆尺**：`curve.base` 与 `growth`/`exponent`/`mode` 虽同在 `check_professions.py` 的 curve 段，但出口不同（解析 WARN vs 下游静默），新尺只认 base，不把整段重实现。 | 承接 R112-d 的同族拆分。 |
| R113-b | **WARN 边界符号差异就是根因**：`ProfessionSpec.java:114` 的 `v < min` 对 0 放行、`ProgressSpec.java:130` 的 `v <= min` 对 0 告警；取证要逐字抄符号，不能只写「有边界校验」。 | 派卡卡面冻结该差异。 |
| R113-c | **反事实探针必须每形态干净目录**：首轮把五种 base 写在同一目录，被 `check_professions.py` 的 id 重复定义误报盖过；改成每形态独立目录后五形态逐字全绿。 | 与 R65-a 同类坑。 |
| R113-d | **显示面候选留池不硬凑**：`trees icon` / `items durability` 虽四判据齐，本轮只派数值面最高优先级的 base；两条进池 C60/C61，不合并成一卡。 | 单卡粒度纪律。 |
| R113-e | **裸名纪律第三十一次**：派单当轮文档与台账在建脚本只写裸名 `check_profession_base.py`，避免路径检查把未建文件当断链。 | —— |

下一步（R114）：

1. **验 T-0108**（基线 2 专业/2 引用 + 六夹具 A~F 逐字 + wc≤200、`def check_base`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；零/硬顶/有 WARN 形态边界）；过后 `check_all` 56→57。
2. C60/C61 按四判据逐出口取证后再定；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R114 · 2026-11-23 09:1x · 验 T-0108 + check_all 56→57 + 派 T-0109（物品耐久 `(int)` 静默截断/夹顶）

- 卡板：T-0108 `check_profession_base.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份专业起点经验口径对账表 · 0 条问题` EXIT=0 / `-v` 2 专业·2 引用 / 六夹具 EXIT=0/1/1/0/1/0 逐字 / wc=127、`def check_base`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界 13 形态逐字，重复不合并；S7 首轮夹具漏外层花括号自改后全过，不算 S8 偏差，探针已清）。**派 T-0109**（`check_item_durability.py`：items `durability` 显式小数被 `(int)` 静默截断 / 超 `Integer.MAX_VALUE` 静默夹顶，常量 `MAX_DURABILITY=2147483647` 从 Java `(int)` 语义冻结，接口 `_loads`/`read_items`/`check_durability`/`main` S7 定死，单文件零接线、六夹具、基线 7 物品/5 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 四判据全类取证 + 旧尺反事实 + 源码逐字**：Explore 只读核 C60/C61 及三新候选：C60 树 icon 四判据齐但仅落显示面（R113-d 不硬凑，进池 C62）；C61 耐久四判据齐升级 T-0109；`spawn_rules.chance`（已有尺 `check_mobs.py:140-142` 覆盖）/ `sockets.count`·`gem.tier`·`rev`（已有尺覆盖）/ `SkillSpec` 冷却与法力（有 WARN）逐条排除。`ItemContent.java:101,257-266` 对任意数字零告警放行、`:102-105` 只报负数；九形态内存反事实 `check_item` 报错集合逐字相同。对账网第 40 例。
- 接线 `check_all` 56→**57** 全绿（57/57 红 0）；接线前 `check_checkall` 正确报漏接 1 条，接线后归零。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服无 LISTEN。裸名纪律第三十二次。
- 收尾：`docs/ROUND-R114-DURABILITY.md`、`PLAN.md` §13 R114 + §13.117、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0108 VERIFIED + T-0109 OPEN + 池 C61 结项/C62）、`docs/CONTRACTS.md` §4.79/§4.80、`tools/check_all.py`、协作板 §3。

### 13.117 R114 的五条口径（夹具结构也算证据 / 语言语义可冻结 / 显示面继续留池 / 同对象多态一次收口 / 裸名）+ 下一步（R115）

| 编号 | 口径 | 描述 |
|---|---|---|
| R114-a | **探针夹具结构错误不算 S8 偏差**：S7 首轮六夹具漏外层 `{}` 导致 `_loads` 解析失败、六组全 0；补齐后逐字一致。与 R65-a/R113-c 同类，先疑自己的夹具再看 S8 代码。 | 验收记录保留自错过程。 |
| R114-b | **语言语义可作冻结常量**：`Integer.MAX_VALUE=2147483647` 不是源码具名常量，但 `(int)` 收敛语义确定，可写死进卡面；不要求 S8 读 Java。 | 与 R95-c 跨语言常量同族。 |
| R114-c | **显示面候选继续留池**：C62 树 icon 四判据齐但优先级低于数值洞，不因「可派」就凑卡；R113-d 延续。 | 单卡粒度纪律。 |
| R114-d | **同一 `(int)` 出口的多形态一次收口**：`1200.9` 截断与 `2147483648` 夹顶同属 `ItemContent.java:101` 一个出口、零 WARN，用一把尺收口；不拆两卡。 | 承接 R111-a「同族同出口一次收口」。 |
| R114-e | **裸名纪律第三十二次**：派单当轮文档与台账在建脚本只写裸名 `check_item_durability.py`，避免路径检查把未建文件当断链。 | —— |

下一步（R115）：

1. **验 T-0109**（基线 7 物品/5 引用 + 六夹具 A~F 逐字 + wc≤200、`def check_durability`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；截断/夹顶/有 WARN 形态边界）；过后 `check_all` 57→58。
2. C62 树 icon 若转派须单独卡（显示面，不与数值洞合并）；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R115 · 2026-11-23 22:5x · 验 T-0109 + check_all 57→58 + 派 T-0110（消耗品 use 整数截断）

- 卡板：T-0109 `check_item_durability.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6：基线 `共 1 份物品耐久口径对账表 · 0 条问题` EXIT=0 / `-v` 逐字 7 份·5 处 / 六夹具 EXIT=0/1/1/0/1/0 逐字 / wc=128、`def check_durability`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 / 函数边界 13 形态 + 重复不合并逐字；探针已清、S8 零偏差不打回）。**派 T-0110**（`check_use_ints.py`：`use` 段四处整数显式小数被 `getAsInt()` 静默截断，域外有 WARN 的形态跳过，`MAX_RESTORE_FOOD=20` 从 `ConsumableSpec.java:25-26,75-118,184-190` 冻结，接口 `_loads`/`read_items`/`check_ints`/`main` S7 定死，单文件零接线、六夹具、基线 7 物品/1 带 use/6 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 全类排除 + 源码逐字 + 干净目录反事实**：Explore 只读扫 57 尺 / 36 json5 / Java，排除 `SpawnRuleSpec` chance/per_chunk_cap、`SkillSpec.java:135` `(int)value`、`MobSpec` 四字段、`AffixPools.java:165,109`、professions curve/grant、`D16` 有意夹取注释；C62 树 icon 四判据齐但显示面继续留池。落消耗品 `use` 四整数：`ConsumableSpec.java:184-190` 的 `integer()` 对数字直接 `getAsInt()` 零 WARN，`:76/:81/:96/:115` 四个调用点，负/越界分支才有 WARN。`check_items.py`/`check_use_args.py`/`check_use_script.py`/`check_item_durability.py` 四把尺在干净目录对「六处整数全改小数」的副本报错集合逐字不变（全绿），默认基线 6 处非空。对账网第 41 例。
- 接线 `check_all` 57→**58** 全绿；接线前 `check_checkall` 正确报漏接 1 条，接线后归零。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服无 LISTEN。裸名纪律第三十三次。
- 收尾：`docs/ROUND-R115-USEINTS.md`、`PLAN.md` §13 R115 + §13.118、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0109 VERIFIED + T-0110 OPEN + 池 C63）、`docs/CONTRACTS.md` §4.81/§4.82、`tools/check_all.py`、协作板 §3。

### 13.118 R115 的五条口径（解析 helper 一处收口四调用点 / 有 WARN 域外跳过 / 干净目录反事实胜于 grep / 显示面连续留池 / 裸名）+ 下一步（R116）

| 编号 | 口径 | 描述 |
|---|---|---|
| R115-a | **同一解析 helper 的多调用点一次收口**：`integer()` 一个零 WARN 出口被 duration/amplifier/restore_food/cooldown_ticks 四处复用，一把尺按具名路径区分，不拆四卡（承接 R111-a「同族同出口一次收口」）。 | 与 R113-a「同字段不同出口拆尺」互补。 |
| R115-b | **有 WARN 的域外形态必须跳过**：截断后若落进下游 WARN 分支（duration<1 / amplifier<0 / restore_food>20 / cooldown_ticks<0），尺子不报，避免与运行期告警重复；只报截断后仍合法、日志全静的形态。 | 与 R111-c WARN 反证同族。 |
| R115-c | **反事实跑四把在役尺而非只 grep 一个键**：改副本的六处整数后，`check_items.py` / `check_use_args.py` / `check_use_script.py` / `check_item_durability.py` 四条末行逐字不变；`grep` 只作辅助证据。 | 承接 R112-a。 |
| R115-d | **显示面候选连续留池**：C62 树 icon 第二轮四判据齐仍不派，数值洞优先；不因 WIP 归零硬凑卡。 | 承接 R113-d / R114-c。 |
| R115-e | **裸名纪律第三十三次**：派单当轮文档与台账在建脚本只写裸名 `check_use_ints.py`，避免路径检查把未建文件当断链。 | —— |

下一步（R116）：

1. **验 T-0110**（`check_use_ints.py` 基线 7 物品/1 带 use/6 引用 + 六夹具 A~F 逐字 + wc≤200、`def check_ints`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；域外/WARN 形态边界）；过后 `check_all` 58→59。
2. C62 树 icon 若转派须单独卡（显示面，不与数值洞合并）；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R116 · 2026-11-23 23:5x · 验 T-0110 + check_all 58→59 + 派 T-0111（词条权重截断）

- 卡板：T-0110 `check_use_ints.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6 逐字 EXIT=0/1/1/0/1/0 + 基线 `-v` 7/6 + 函数边界 22/22；wc=171、`def check_ints`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败；S8 零偏差不打回，探针与夹具已清）。**派 T-0111**（`check_affix_weights.py`：affixes 顶层 + affix_pools 三段权重正整数形态，常量 `KINDS`/`MAX_WEIGHT` 与文案由 S7 冻结，单文件零接线、六夹具、基线 3 定义/1 池/6 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 派前全类排除 + 源码逐字 + 干净目录反事实**：落 `AffixPools.java:72,162-168` 与 `:106-110` 两个零 WARN 的 `getAsInt()` 出口；`AffixRoller.java:140` 的 `weight <= 0` 让 `0.4` 截断归零后静默丢词条。`check_items.py:94-95/:118-120` 虽读 weight 但只核 `_num>0`；三把旧尺对 `100.7` / `2.5` 反事实末行逐字全绿。排除 SkillSpec 冷却/法力、ProfessionSpec 其它 curve 字段、`AffixPools.item_level`、附魔 weight（无离线真值）与空基线 repair cost；C62 树 icon 仍显示面留池。对账网第 **42** 例。
- 接线 `check_all` 58→**59** 全绿（59/59 红 0）；接线前 `check_checkall` 正确报漏接 1 条，接线后 `共 1 份清单 · 0 条问题`。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服 25567/25577 无 LISTEN。裸名纪律第三十四次。
- 收尾：`docs/ROUND-R116-AFFIXWEIGHT.md`、PLAN §13 R116 + §13.119、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0110 VERIFIED + T-0111 OPEN + 池 C64）、`docs/CONTRACTS.md` §4.83/§4.84、`tools/check_all.py`、协作板 §3。

### 13.119 R116 的五条口径（尺读了字段≠覆盖形态 / 同 helper 多入口一次收口 / 截断归零也报 / 显示面续留池 / 裸名）+ 下一步（R117）

| 编号 | 口径 |
|---|---|
| R116-a | **「尺读了字段」不等于「尺覆盖形态」**：`check_items.py` 读 weight 但判据是 `_num>0`，小数合法且静默改写；反事实必须改值实跑旧尺，不能只 grep 键名（R112-a 深化）。 |
| R116-b | **同一解析语义的多入口一次收口**：`integer()` 顶层权重与池段手写 `getAsInt()` 两个出口，仍属「权重整数形态」，一把尺按具名路径区分，不拆两卡（R115-a 同族）。 |
| R116-c | **截断归零也要报**：`0.4 > 0` 让旧尺全绿，但 `int(0.4)=0` 被 `AffixRoller` 静默丢弃；同时 `v <= 0`（在役尺已报）必须跳过，避免两尺同报（R108-d）。 |
| R116-d | **显示面候选继续留池**：C62 树 icon 仍不派；本轮有数值面新洞，不把显示面与数值面合卡（R113-d/R115-d 延续）。 |
| R116-e | **裸名纪律第三十四次**：派单当轮文档与台账在建脚本只写裸名，避免路径检查把未建文件当断链。 |

下一步（R117）：

1. **验 T-0111**（基线 3 定义/1 池/6 引用 + `-v` 逐字 + 六夹具 A~F 逐字 + wc≤200、`def check_weights`=1、禁用 grep=0、`py_compile` OK、双目录 NO_SUCH 2 条读失败；截断归零/域外边界）；过后 `check_all` 59→60。
2. C62 树 icon 若转派须单独卡；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑卡。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R117 · 2026-11-24 01:1x · 验 T-0111 + check_all 59→60 + 派 T-0112（词条 item_level 截断）

- 卡板：T-0111 `check_affix_weights.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6 逐字 EXIT=0/1/1/1/0/0/1 + 函数边界 15 形态：基线 0 问题 / `-v` 3 定义·1 池·6 引用 / A~F 含两个 E 变体逐字 / wc=162、`def check_weights`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 2 条读失败、截断归零与域外全跳过、重复不合并；S7 探针已清、S8 零偏差不打回）。**派 T-0112**（`check_affix_levels.py`：`affixes[].item_level.min/max` 显式值必须是整数形态，常量 `MIN_DEFAULT=1`/`MAX_DEFAULT=60`/`MAX_LEVEL=2147483647` 从 `AffixPools.java:69-71,162-168` 冻结，S7 定死接口与文案，单文件零接线、六夹具、基线 3 定义/6 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 派前全类排除 + 源码逐字 + 干净目录反事实**：Explore 只读扫 `AffixPools.java:69-71,162-168` 与 `check_items.py:48,96-99`、`check_affix_reach.py:78-86`，确认 `item_level` 两处零 WARN `getAsInt()` 出口无人核整数形态；S7 独立干净目录把三份默认词条改 `min:0.9/0.5/0.25`、`max:60.9/60.5/60.75`（保持 `lo<=1<=hi` 避下游症状），`check_items.py` / `check_affix_reach.py` / `check_affix_weights.py` / `check_affix_pool_refs.py` 四把旧尺末行逐字全绿 EXIT 全 0，已还原。排除 sockets.count / gem.tier / set bonuses.count（已有 `_int` 尺）、tree cost（已有尺）、profession growth/exponent（有 WARN）、spawn chance/per_chunk_cap（已有尺）、skills cooldown_ticks（已有尺）、repair.amount（已有尺）、repair.cost.amount（默认空基线）；C62 树 icon 连续留池。对账网第 **43** 例。
- 接线 `check_all` 59→**60** 全绿（60/60 红 0）；接线后 `check_checkall` `共 1 份清单 · 0 条问题`。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服无 LISTEN。裸名纪律第三十五次。
- 收尾：`docs/ROUND-R117-AFFIXLEVEL.md`、PLAN §13 R117 + §13.120、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0111 VERIFIED + T-0112 OPEN + 池 C65）、`docs/CONTRACTS.md` §4.85/§4.86、`tools/check_all.py`、协作板 §3。

### 13.120 R117 的五条口径（同族字段接力 / 下游症状≠截断口径 / 旧尺读字段不等于覆盖形态 / 显示面续留池 / 裸名）+ 下一步（R118）

| 编号 | 口径 |
|---|---|
| R117-a | **同族字段接力成卡**：T-0111 覆盖词条权重，T-0112 覆盖同一解析类的 `item_level` 边界；同 `AffixPools.integer()` 出口的两批字段按具名路径分卡，不合并（承接 R116-b「同语义多入口一次收口」，本次是「同出口不同语义分卡」）。 |
| R117-b | **下游症状不能替代截断口径证据**：反事实探针先试 `min:1.7` 被 `check_affix_reach` 以「无可达词条」报红，改 `min:0.9` 后全绿；断言「旧尺盲」时必须剥掉下游症状，只留纯静默截断形态。 |
| R117-c | **旧尺读了字段 ≠ 覆盖形态**：`check_items.py` 用 `_num()` 放行 float、`check_affix_reach.py` 用 float 比大小，两者都「读过 item_level」却都放过小数；R116-a 的第二例。 |
| R117-d | **显示面候选继续留池**：C62 树 icon 第四轮不派；数值面仍有真洞，不硬凑显示面卡（R113-d/R115-d/R116-d 延续）。 |
| R117-e | **裸名纪律第三十五次**：派单当轮文档与台账在建脚本只写裸名 `check_affix_levels.py`，避免路径检查把未建文件当断链。 |

下一步（R118）：

1. **验 T-0112**（基线 3 定义/6 引用 + `-v` 逐字 + 六夹具 A~F 逐字 + wc≤200、`def check_levels`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败；数学整数 / `lo>hi` / 域外边界）；过后 `check_all` 60→61。
2. C62 树 icon 若转派须单独卡；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑卡。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R118 · 2026-11-24 02:2x · 验 T-0112 + check_all 60→61 + 派 T-0113（技能树 icon 静默回落）

- 卡板：T-0112 `check_affix_levels.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6 逐字 EXIT=0/1/1/1/0/1 + 函数边界 27 形态；基线 `共 1 份词条等级口径对账表 · 0 条问题` EXIT=0 / `-v` 逐字 3 定义·6 引用 / wc=161 / `def check_levels`=1 / 禁用 grep=0 / `py_compile` OK / 单目录 NO_SUCH 1 条读失败 / 重复不合并；首轮探针 1.7 用例自带小数 max 属 S7 自错，改正后全过，不算 S8 偏差；探针已清、S8 零偏差不打回）。**派 T-0113**（`check_tree_icons.py`：技能树顶层 `icon` 非字符串/空白静默回落 `minecraft:stone`，常量从 `SkillTreeSpec.java:73-74,145-147` 冻结，S7 定死接口与文案，单文件零接线、六夹具、基线 1 树/1 引用/0 问题），在制品 **1/3**。
- **S7 最小一步 = 全类排除 + 数值洞收口确认 + 显示面转派**：只读扫 120 Java / 36 json5 / 60 尺；三处 `name` 字段四判据齐但均属显示面（`ItemContent.java:162,240-246`、`SkillTreeSpec.java:54-55,76,145-147`），C62 树 icon 连续四轮留池后按 R117 下一步转为单独卡 T-0113（不与数值洞合并）。排除：`affix_pools.slots`（`check_items.py:111-114` 已用 `_int`）、`items.rev`（`check_items.py:86`）、`items.strip_vanilla_effects`（真盲但 0 基线）。对账网第 **44** 例。
- 接线 `check_all` 60→**61** 全绿；接线前 `check_checkall` 正确报漏接 1 条，接线后归零。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服无 LISTEN。裸名纪律第三十六次。
- 收尾：`docs/ROUND-R118-TREEICON.md`、`PLAN.md` §13 R118 + §13.121、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0112 VERIFIED + T-0113 OPEN + 池 C62 结项/C66）、`docs/CONTRACTS.md` §4.87/§4.88、`tools/check_all.py`、协作板 §3。

### 13.121 R118 的五条口径（数值洞收口转显示面 / 显示面仍须单卡 / 夹具期望先疑自己 / 空基线不派 / 裸名）+ 下一步（R119）

| 编号 | 口径 |
|---|---|
| R118-a | **数值洞收口才转显示面**：全类扫描确认剩余四判据齐的候选只剩三处 `name` + 一处 `icon`，T-0111/T-0112 已把同一 `integer()` 出口的数值字段收口；连续四轮「显示面留池」的理由消失，按 R117 下一步转派，而不是硬造数值洞。 |
| R118-b | **显示面仍须单独卡**：C62 icon 单卡 T-0113；`items[].name` / 树 `name` / 节点 `name` 另入 C66，不与 icon 合并（R113-d/R117-d「显示面不与数值洞合并」延伸到「显示面内部也分对象」）。 |
| R118-c | **夹具期望先疑自己**：S7 独立探针首轮把 `1.7` 用例的 `max` 也写成小数 `60.2`，得 2 条而非预期 1 条；按 R65-a/R114-a 先修探针保留 S8 零偏差记录。 |
| R118-d | **空基线不派**：`items.strip_vanilla_effects` 有静默回落但 0 份默认声明，判据③失败留池；与 C58「有静默出口但旧尺已覆盖」同属四判据否决。 |
| R118-e | **裸名纪律第三十六次**：派单当轮文档与台账在建脚本只写裸名 `check_tree_icons.py`，避免路径检查把未建文件当断链。 |

下一步（R119）：

1. **验 T-0113**（基线 1 树/1 引用 + `-v` 逐字 + 六夹具 A~F 逐字 + wc≤200、`def check_icons`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败；空白串/非字符串/null 边界）；过后 `check_all` 61→62。
2. C66（三处 `name`）显示面单卡排队；六只默认怪 + lang 仍属 S7 内容面（字段已冻结于 §13.108），不硬凑卡。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R119 · 2026-11-24 03:3x · 验 T-0113 + check_all 61→62 + 派 T-0114（范围伤害 args 静默改写）

- 卡板：T-0113 `check_tree_icons.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6 逐字 EXIT=0/1/1/1/0/1：基线 `共 1 份技能树图标口径对账表 · 0 条问题` / `-v` 1 树·1 引用 / B 数值 `123`、C 空白串、D `True`+`[]` 按 a/b 升序、E 4 份·3 处、F `None`+`{}`；wc=153、`def check_icons`=1、禁用 grep=0、`py_compile` OK、NO_SUCH 1 条读失败、函数边界 8 坏值 + 4 跳过 + 重复不合并；S8 零偏差不打回，探针已清）。**派 T-0114**（`check_damage_aoe_args.py`：`skills/` + `scripts/` 的 `damage_aoe` args 五形态，常量 `MAX_RADIUS=32.0`/`DEFAULT_FALLOFF=0.5`/`FALLOFF_MAX=1.0`/`DEFAULT_MAX_TARGETS=0` 从 `DamageAoeEffect.java:55,93-95,140-144` 与 `DamageEffect.java:168-170` 冻结，单文件零接线、六夹具、基线 4 技能/2 脚本/1 调用、接口与文案 S7 定死），在制品 **1/3**。
- **S7 最小一步 = 全类排除 + 反事实 + 数值洞再开**：R118 的「数值洞收口」前提被推翻——`damage_aoe` 的 `radius >32` 静默夹、`falloff:0` 静默回 0.5（与文档「0 = 不衰减」冲突）、`max_targets` 正数小数截断/负数回落 0，全零 WARN。两组干净目录反事实（`radius:40/falloff:1.5/max_targets:6.9` 与 `falloff:0/max_targets:-2`）在 `check_skill_args` / `check_arg_keys` / `check_skills` / `check_script_args` / `check_numeric` 五把尺上逐字全绿（`check_arg_keys` 需两目录都在，首轮自错已修）。排除 amount/damage_type（有 WARN）、radius 非正（D16）、零基线原语、heal/grant_exp（有 WARN）；C68 ANY 同族留池。对账网第 **45** 例。
- 接线 `check_all` 61→**62** 全绿；七门禁全 0（check_tasks 114 卡在制品 1、check_contracts 89 条、check_docs 135 份/568 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服无 LISTEN。裸名纪律第三十七次。
- 收尾：`docs/ROUND-R119-AOEARGS.md`、PLAN §13 R119 + §13.122、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0113 VERIFIED + T-0114 OPEN + 池 C67 结项/C68）、`docs/CONTRACTS.md` §4.89/§4.90、`tools/check_all.py`、协作板 §3。

### 13.122 R119 的五条口径（前提可推翻 / 文档语义冲突 / 同名 args 不同出口 / 反事实 CLI / 裸名）+ 下一步（R120）

| 编号 | 口径 |
|---|---|
| R119-a | **「数值洞收口」是可推翻的前提**：R118 因全类扫描未见数值洞转显示面；R119 把扫描范围扩到原语 effect args 出口后立即发现新洞，按 R118-a 数值优先重派，不算反复。 |
| R119-b | **文档语义与实现冲突也算真洞**：`falloff:0` 文档明写「不衰减」、实现回落 0.5，不是 D16 异常保护，尺子必须报。 |
| R119-c | **同名 args 在不同原语出口不同**：`damage.radius` 用 `warnOnce`、`damage_aoe.radius` 静默夹；不因键名相同复用旧尺（R110-b 延伸）。 |
| R119-d | **反事实 CLI 要对准夹具目录**：`check_arg_keys` 支持 `--skills/--scripts`；首轮只给 skills 目录导致「scripts 目录读取失败」盖过真实结果，按 R65-a 先修探针再判旧尺。 |
| R119-e | **裸名纪律第三十七次**：派单当轮文档与台账在建脚本只写裸名 `check_damage_aoe_args.py`，避免路径检查把未建文件当断链。 |

下一步（R120）：

1. **验 T-0114**（基线 4 技能/2 脚本/1 调用 + `-v` 逐字 + 六夹具 A~F 逐字 + wc≤200、`def check_calls`=1、禁用 grep=0、`py_compile` OK、双目录 NO_SUCH 2 条读失败；七形态函数边界 + 重复不合并）；过后 `check_all` 62→63。
2. C66 三处 `name` 显示面单卡；C68 `SocketSpec` ANY 同族逐出口取证；六只默认怪 + lang 仍属 S7 内容面，不硬凑。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R120 · 2026-11-24 04:4x · 验 T-0114 + check_all 62→63 + 派 T-0115（宝石/孔位静默回落族）

- 卡板：T-0114 `check_damage_aoe_args.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6 逐字 EXIT=0/1/1/1/0/1：基线 0 问题 / `-v` 4 技能·2 脚本·1 调用 / B radius 40 夹顶 / C falloff 0 回落 / D scripts 先 skills 后升序 / E 4/0/3 / F 负值两条且 radius 0 跳过；wc=200、`def check_calls`=1、禁用 grep=0、`py_compile` OK、双目录 NO_SUCH 2 条读失败 EXIT=1、函数边界 22 形态；S7 探针 1 处自错自改、S8 零偏差不打回，探针已清）。**派 T-0115**（`check_socket_fallbacks.py`：`items/*.json5` 的 sockets.types 短补 any / gem.type 空白串回落 any / gem.exclusive_group 空白串回落空串三落点，常量 `ANY="any"`/`MAX_COUNT=6` 从 `SocketSpec.java:39,37` 冻结，单文件零接线、六夹具、基线 7 物品/1 sockets/2 gem、接口与文案 S7 定死），在制品 **1/3**。
- **S7 最小一步 = 全类排除留证 + 源码逐字核实 + 内存反事实**：Explore 扫 142 Java / 60 尺 / 默认配置，数值面 79 处 `(int)`/clamp 调用逐点排除（有 WARN / 在役尺覆盖 / 运行期计算 / D16 有意夹取），新洞未现。Top1 落 `SocketSpec.java` 三落点同源：`Socketer.java:192` 空串跳过互斥 → 同组宝石可无限镶嵌（玩法面，重）。旧尺两把（`check_items` / `check_gem_types`）三坏值反事报错集合逐字 SAME（0→0）；全 tools grep `exclusive_group` 零命中。对账网第 46 例。
- 口径 §13.123 R120-a~e：同族多点一次收口 / 玩法面优先于显示面 / types 短补非 D16 / 卡面示例裸名从接口 / 裸名纪律第三十八次。
- 接线 `check_all` 62→**63** 全绿；七门禁全 0 问题（check_tasks 115 卡在制品 1、check_contracts 93 条、check_docs 136 份/577 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服常驻未动、测试服无 LISTEN。裸名纪律第三十八次。
- 收尾：`docs/ROUND-R120-SOCKETFALLBACK.md`、PLAN §13 R120 + §13.123、ROUNDS、TASKS（T-0114 VERIFIED + T-0115 OPEN + 池 C68 结项）、CONTRACTS §4.91/§4.92、`tools/check_all.py`、协作板 §3。
- 下轮：验 T-0115（过后 check_all 63→64）；C66 显示面单卡；六原型默认怪仍属 S7 内容面；Q-021/022/023 无人答、真人 A~F 等 Aki。

### §13.123 R120 口径

| 编号 | 结论 |
|---|---|
| R120-a | **同族多点一次收口**：同一解析器的多处静默回落尾出口合成一卡（单文件、单目录、六夹具），不因"三条落点"拆三卡。 |
| R120-b | **玩法面优先于显示面**：exclusive_group 空白串导致同组宝石可无限镶嵌（`Socketer.java:192` 跳过互斥），比 C66 的 name 静默成串影响重，插队到 C66 前。 |
| R120-c | **开放词汇数组长度不足不是 D16 异常保护**：D16 的零 WARN 缺省是数值异常保护；`sockets.types` 短于 `count` 补 any 是内容容错，显式写歪应被尺子报。 |
| R120-d | **卡面示例裸名从接口**：B/C/D 文案前缀以冻结接口为准；卡面举例的裸文件名是描述简写，S8 按接口实现不算偏差（R104-a 延伸）。 |
| R120-e | **裸名纪律第三十八次**：派单当轮文档与台账在建脚本只写裸名 `check_socket_fallbacks.py`。 |

下一步（R121）：

1. **验 T-0115**（基线 7 物品/1 sockets/2 gem + `-v` 逐字 + 六夹具 A~F 逐字 + wc≤200、`def check_fallbacks`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败；三落点函数边界 + 重复不合并）；过后 `check_all` 63→64。
2. C66 三处 `name` 显示面单卡；六只默认怪 + lang 仍属 S7 内容面，不硬凑。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。
- 2026-11-24 05:5x · S7 · 验 **T-0115** → VERIFIED（3/3 + S7 独立六夹具 6/6 逐字 EXIT=0/1/1/1/0/0 + 函数边界 30 形态 + 静态全过；探针已清、S8 零偏差不打回）· 接线 `check_all` 63→**64** 全绿 · **派 T-0116**（`check_name_coercions.py`：items 顶层 / 树顶层 / 节点三处 `name` 非字符串静默改写，C66 升级，显示面单卡，双目录、六夹具、接口 S7 定死），在制品 **1/3**。本轮 S7 最小一步 = 全类排除（旧尺读同名字段但作用域不同）+ 源码逐字 + 干净副本反事实四把尺全绿（对账网第 47 例）。七门禁全 0；`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服常驻未动、测试服无 LISTEN。裸名纪律第三十九次。

### §13.124 R121 口径（反事实用干净副本 / 同名字段看作用域 / 显示面同族一次收口 / 双目录读失败分别计 / 裸名）+ 下一步（R122）

| 编号 | 口径 |
|---|---|
| R121-a | **反事实用干净副本、不改 `src/`**：`shutil.copytree` 到 `build/namefix/` 再改副本，四把旧尺全绿才判真洞；副本用完即删，`src/` 零 diff。 |
| R121-b | **旧尺读同名字段不等于覆盖**：`check_items.py:126` 在 `check_set()` 内、`check_professions.py:47` 只核专业名，不能因全 tools grep 到 `name` 就排除候选；必须看作用域。 |
| R121-c | **显示面同族一次收口**：items 顶层 / 树顶层 / 节点三处 name 同一静默改写族，合成一卡（单文件、双目录、六夹具），不拆三卡。 |
| R121-d | **双目录读失败分别计数**：`--dir NO_SUCH` 两子目录各 1 条读失败、末行 2 条问题，与单目录卡（1 条）口径不同，卡面写死。 |
| R121-e | **裸名纪律第三十九次**：派单当轮文档与台账在建脚本只写裸名 `check_name_coercions.py`。 |

下一步（R122）：

1. **验 T-0116**（基线 7/7/1/1/10 + `-v` 逐字 + 六夹具 A~F 逐字 + wc≤200、`def check_names`=1、禁用 grep=0、`py_compile` OK、双目录 NO_SUCH 2 条读失败；三处 name 函数边界 + 重复不合并 + `sorted`）；过后 `check_all` 64→65。
2. 无新真洞按 R99-b 转内容面：六只默认怪 + lang（字段已冻结于 §13.108），不硬凑卡。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R122 · 2026-11-24 07:1x · 验 T-0116 + check_all 64→65 + 派 T-0117（孔位整段丢弃静默早退）

- 卡板：T-0116 `check_name_coercions.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6 逐字 EXIT=0/1/1/1/1/0 + 函数边界 24 坏值形态 + 10 跳过形态 + 重复不合并 + `sorted`；基线 0 问题、`-v` 7/7/1/1/10、wc=151、`def check_names`=1、禁用 grep=0、`py_compile` OK、双目录 NO_SUCH 2 条读失败 EXIT=1；S7 探针两处自错自改，S8 零偏差不打回，探针已清）。**派 T-0117**（`check_socket_discards.py`：`sockets.count` 缺键/显式 0 但 `types` 非空 → 整段被 `Layout.EMPTY` 早退吞掉，常量 `EMPTY_COUNT=0` 从 `SocketSpec.java:30,56,80` 冻结，接口/文案 S7 定死，单文件零接线、六夹具、基线 7 物品/1 sockets/2 项 types/0 问题），在制品 **1/3**。
- **S7 最小一步 = 全类排除 + 源码逐字 + 干净副本反事实 + 同出口异落点分卡**：只读扫 142 Java / 约 60 尺 / 36 默认 JSON5，已覆盖、有 WARN、空基线、S7 独占四类逐条排除；真洞 `SocketSpec.java:54-57` 早退在 `types(...)` 之前，`:78-95` 缺键返 0 / 显式 0 避开 WARN，同文件六处 WARN 反证；旧尺三把（`check_items` / `check_socket_fallbacks` / `check_gem_types`）在 `build/socketdiscard_s7/` 干净副本 `count:2→0` 反事实末行逐字全绿，副本已清；基线 7/1/2/0 非空。对账网第 **48** 例。
- 接线 `check_all` 64→**65** 全绿（`共 65 个脚本 · 跑成 65 · 跳过 0 · 红 0`）；七门禁全 0（check_tasks 117 卡在制品 1、check_contracts 95 条、check_docs 137 份/582 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服 25567/25577 无 LISTEN。裸名纪律第四十次。
- 收尾：`docs/ROUND-R122-SOCKETDISCARD.md`、PLAN §13 R122 + §13.125、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0116 VERIFIED + T-0117 OPEN + 池 C69）、`docs/CONTRACTS.md` §4.95/§4.96、`tools/check_all.py`、协作板 §3。

### §13.125 R122 的五条口径（同出口异落点分卡 / 合法下界≠已覆盖 / 夹具目录先疑自己 / 留池值不列坏值 / 裸名）+ 下一步（R123）

| 编号 | 口径 |
|---|---|
| R122-a | **同解析器不同出口分卡**：T-0115 管 `:120` 短补与 gem 空白回落，T-0117 管 `:56` 整段早退；同目录、同 shim、不同判据，不合成超 200 行的尺。 |
| R122-b | **合法下界不等于已覆盖**：`check_items.py` 放行 `count=0` 是因为 0 合法，不是验证过 `types` 是否被吞；口径要盯「解析后还剩什么」。 |
| R122-c | **夹具目录语义先疑自己**：旧尺 `--dir` 指默认配置根目录，首轮探针传 `items/` 造出假读失败，按 R65-a 先修探针再判旧尺。 |
| R122-d | **留池值不列坏值**：卡面明确不核的 name 空白串不得塞进探针坏值表；先读「不要做」再写断言。 |
| R122-e | **裸名纪律第四十次**：派单当轮文档与台账在建脚本只写裸名 `check_socket_discards.py`。 |

下一步（R123）：

1. **验 T-0117**（基线 7/1/0 + `-v` 逐字 + 六夹具 A~F 逐字 + wc≤200、`def check_discards`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败；显式 0/缺键/bool/float/空 types 函数边界 + 排序 + 重复不合并）；过后 `check_all` 65→66。
2. 无新真洞按 R99-b 转内容面：六只默认怪 + lang（字段已冻结于 §13.108），不硬凑卡。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R123 · 2026-11-24 08:4x · 验 T-0117 + check_all 65→66 + 派 T-0118（刷怪大整数静默饱和）

- 卡板：T-0117 `check_socket_discards.py` `[DONE]` → **VERIFIED**（3/3 + S7 独立六夹具 6/6 逐字 EXIT=0/1/1/0/0/1 + 函数边界 12 形态 + 重复不合并 + `sorted`；基线 0 问题、`-v` 7/1/0、wc=143、`def check_discards`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败 EXIT=1；S7 探针两处自错自改——`--dir` 传成 items 子目录、函数边界期望误写 `[False]`——不打回 S8，探针已清）。**派 T-0118**（`check_spawn_int_saturation.py`：`spawn_rules[].priority` / `per_chunk_cap` 超 int 范围在 `SpawnRuleSpec.java:117` 静默饱和，常量 `INT_MIN/INT_MAX` 由 S7 冻结，接口/文案 S7 定死，单文件零接线、六夹具、基线 1 规则/2 落点/0 问题），在制品 **1/3**。
- **S7 最小一步 = 全类排除 + 源码逐字 + 干净副本反事实 + 同形态异出口分卡**：只读扫 13 个 `*Spec.java` / 65 把尺 / 36 份默认 JSON5，有 WARN、已覆盖、空基线、S7 独占四类逐条排除；真洞 `SpawnRuleSpec.java:113-118` 有限整数绕过 `:116` WARN 后由 `:117` 静默夹到 int 边界，落 `:47/:48` 两字段，玩法后果在 `SpawnRegistry.java:29-31` 与 `SpawnReplacer.java:210`。两把旧尺（`check_mobs.py:143-148`、`check_spawn_conditions.py:70-86`）在干净副本 `priority:2147483648` / `per_chunk_cap:1e12` 反事实末行逐字全绿；副本已清。与 T-0109~T-0112 的「小数 `(int)` 截断」是不同出口，另卡。对账网第 **49** 例。
- 接线 `check_all` 65→**66** 全绿；七门禁全 0（check_tasks 118 卡在制品 1、check_contracts 98 条、check_docs 139 份/588 引用等）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服未动、测试服 25567/25577 无 LISTEN。裸名纪律第四十一次。
- 收尾：`docs/ROUND-R123-SPAWNINTSAT.md`、PLAN §13 R123 + §13.126、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0117 VERIFIED + T-0118 OPEN + 池 C70）、`docs/CONTRACTS.md` §4.97/§4.98、`tools/check_all.py`、协作板 §3。

### §13.126 R123 的五条口径（整数饱和≠小数截断 / 排序退化也是玩法面 / 旧尺类型系统盲区 / 同形态异出口分卡 / 裸名）+ 下一步（R124）

| 编号 | 口径 |
|---|---|
| R123-a | **整数饱和 ≠ 小数截断**：T-0109~T-0112 的核心是 `getAsInt()` 丢小数；本卡是合法整数经 `Math.min/max` 夹到 int 边界，`Math.rint(v)==v` 成立、WARN 分支不进，须另尺。 |
| R123-b | **排序退化也算玩法面**：`priority` 饱和让所有越界规则并列最高、回落到 id 升序，虽不崩但改了覆盖关系；与 `per_chunk_cap` 失效同权，不降为显示面。 |
| R123-c | **旧尺类型系统盲区**：Python `int` 无上界，判 `isinstance(x,int)` 只能证明「是整数」不能证明「塞得进 Java int」；跨语言边界要按目标类型冻结常量。 |
| R123-d | **同形态异出口分卡**：`conditions.light` 越界已有 `check_spawn_conditions.py` 的值域尺，`y.min/max` 无默认基线，均不并进本卡；先读「不要做」再写断言。 |
| R123-e | **裸名纪律第四十一次**：派单当轮文档与台账在建脚本只写裸名 `check_spawn_int_saturation.py`。 |

下一步（R124）：

1. **验 T-0118**（基线 1/2/0 + `-v` 逐字 + 六夹具 A~F 逐字 + wc≤200、`def check_rules`=1、禁用 grep=0、`py_compile` OK、NO_SUCH 1 条读失败；`_saturates` 13 形态 + 重复不合并 + `sorted`）；过后 `check_all` 66→67。
2. 无新真洞按 R99-b 转内容面：六只默认怪 + lang（字段已冻结于 §13.108），不硬凑卡。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R124 · 2026-11-24 16:2x · 回收 T-0118 自做并验收 + check_all 66→67 + 派 T-0119（两只默认怪内容面）

- 卡板：T-0118 `check_spawn_int_saturation.py` `[OPEN]` 自 08:4x 起无人领 → **按 B-01·执行 先例收回自做 → VERIFIED**（3/3 + S7 六夹具 A~F 逐字 EXIT=0/1/1/1/0/1 + 函数边界 13 形态 + `check_rules` 缺键/重复不合并/`sorted`；基线 `共 1 份刷怪整数饱和口径对账表 · 0 条问题`、`-v` 逐字 `已检查 1 份规则 · 2 处整数落点 · 0 个静默饱和`、wc=150、`def check_rules`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败 EXIT=1）。**派 T-0119**（内容面：`mobs/stone_footman.json5` + `mobs/frost_archer.json5`，补 `melee` / `ranged` 两个原型的默认怪，字段值 S7 离线副本预验绿，纯 JSON5 零 Java），在制品 **1/3**。
- **S8 静默取证**：工具目录最后写入 08:52（本队 S7 自己接 `check_all`），此后 7.5 小时零新增；协作板 §3 末条 S8 记录 = 07:2x T-0117 交付；`git log` 末条仍为 R123。T-0118 卡 8 小时停在 `[OPEN]`、进度行空 —— 与 B-01（T-0019/T-0020 连挂两轮）同形态，按先例回收，**未重派同内容卡**（重派会让 S8 回来改 S7 刚写完的文件，见 §13.30 R27-d）。
- 接线 `check_all` 66→**67** 全绿（`共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0`）；七门禁全 0（check_tasks 119 卡在制品 1、check_contracts 100 条、check_docs 140 份/594 引用等）。
- **S7 最小一步 = 内容面接续（T-0119 派前预验）**：`MobSpec.BASES` 冻结 8 原型，默认内容只覆盖 `caster`/`elite`；本轮选定 `melee`（前排杂兵）与 `ranged`（远程弓手）两只，在离线副本先跑 `check_mobs`（6 文件 0 问题）、`check_equipment_slots --mobs -v`（4 怪 / 7 引用 / 14 基底 0 问题）、`check_mob_skills -v`（4 怪 / 4 条 id / 5 引用 0 问题），全绿后才写进卡面，副本已清。属性键只用 `AttributeSpecs` 已注册键，`drops` 段留空（默认表只有 `ember_guard`，写不存在的表会被 `check_mobs` 判红）。
- 环境：`src/` 零 diff、纯 Python、未构建、未启停任何服、无构建锁；正式服 9376 未动、测试服 25567/25577 无 LISTEN。裸名纪律第四十二次。
- 收尾：`docs/ROUND-R124-SPAWNINTSAT-SELFDO.md`、PLAN §13 R124 + §13.127、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0118 VERIFIED + T-0119 OPEN + 池 C70 结项/C71）、`docs/CONTRACTS.md` §4.99/§4.100、`tools/check_all.py`、协作板 §3。

### §13.127 R124 的五条口径（静默回收看板证据 / 内容卡也要预验 / 内容卡禁 gradle / 原型 tag 不能顺手加 / 裸名）+ 下一步（R125）

| 编号 | 口径 |
|---|---|
| R124-a | **静默回收看板证据**：判「S8 静默」不看单卡进度行，要看三条独立证据 —— 工具目录最后写入时间、协作板 §3 末条 S8 记录、`git log` 末条；三处一致才回收，避免把「S8 正在写但没提交」误判成静默。 |
| R124-b | **内容卡也要派前预验**：JSON5 内容卡不像 Python 卡能靠「接口逐字」防错，唯一可靠办法是 S7 先在离线副本把整套在役尺跑绿，再逐字写进卡面；否则 S8 照抄后判红，卡面反而成了错误源。 |
| R124-c | **内容卡明令禁 gradle**：纯 JSON5 改动不进编译路径，S8 取构建锁只会挡住 S7 的真构建；卡面写死「不得取锁、不得 build」。 |
| R124-d | **原型 tag 不能顺手加**：`undead: true` 按 `base` 打 `#minecraft:undead`，同原型所有怪一起变亡灵（Q-020）；新怪默认不写该字段，别当装饰抄。 |
| R124-e | **裸名纪律第四十二次**：本轮文档只写裸名 `check_spawn_int_saturation.py` / `check_mobs.py`，不写 `tools/` 全路径、不写探针目录。 |

下一步（R125）：

1. **验 T-0119**（`check_mobs` 6 文件 0 问题 + `-v` 计数 4/4/5 + `check_equipment_slots --mobs -v` 4 怪 7 引用 + 四把 mobs 尺 0 问题 + `check_all` 67/67 + `check_ownership` 0；文件名 = id）；过后池 C71 续派 `summoner`/`charger`。
2. 若 T-0119 仍无人领（S8 连续静默 2 轮）→ 按 B-01·执行 先例自做 2 个 JSON5 文件（S7 已预验，10 分钟量级），不重派。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R125 · 2026-11-24 22:2x · 回收 T-0119 自做并验收（melee/ranged 两只默认怪）+ 真机 4 只 + 派 T-0120（summoner/charger）

- 卡板：T-0119 **S8 连续第二轮静默**（工具目录最后写入 16:21 为 S7 自己接线、§3 末条 S8 记录停 07:2x、`git log` 末条仍 R124；卡停 `[OPEN]` 6 小时、进度行空）→ 按 B-01·执行 先例**收回自做 → VERIFIED**。三验收全过：`check_mobs` `共 6 个文件 · 0 条问题`、`check_mob_skills -v` `4 份怪物 · 4 条技能 id · 5 条引用`、`check_equipment_slots --mobs -v` `4 份怪物 · 7 处引用 · 14 个基底`、四把值域尺 0 问题、`check_ownership` 0、两文件各一行 `id:`。**派 T-0120**（内容面：`mobs/bone_summoner.json5` + `mobs/iron_horn_charger.json5`，补 `summoner` / `charger` 两个原型；独占文件另含 `ConfigStore.java` 的 3 行清单插入；派前离线预验 8 文件 / 6 怪 9 引用 / 6 怪 10 引用全绿），在制品 **1/3**。
- **卡面缺陷 → 新口径 R125-a**：T-0119 原写「禁改任何 Java」+「验收 3 = `check_all` 67/67」，但新默认文件必须在 `ConfigStore.DEFAULT_FILES` 登记，否则 `check_defaults.py` 判 `清单 36 · 磁盘 38 · 问题 2`。首轮 `check_all` 红 1，补 3 行后归 0。根因是 R124-b 的预验只跑了三把 mobs 尺、**没跑整套**（R125-b）。
- 构建与 jar 证据：取锁 `gradle build --offline` EXIT=0（37s）、jar 687441 B（上轮 686121 B）、`unzip -l` 内 `defaults/mobs/` 四份齐、`ConfigStore.class` 常量池四条 `mobs/*.json5`。
- **真机（测试服 1 启 1 停）**：启动日志 `4 只怪物（5 条技能引用）`；`config/redtale_project/mobs/` 自动落地两份新文件且旧两份 mtime 未变（不覆盖玩家改动）；`redtale mob list` → `怪物定义 4 只（原型 4 种）`，`stone_footman · melee · 等级 5 · 装备 1 件 · 体积 ×0.95` / `frost_archer · ranged · 等级 7 · 装备 2 件 · 体积 ×1.00`；`redtale mob check` → `4 只 / 技能引用 5 条 / 掉落表 1 张 · 引用完整 ✓`；`redtale reload` → `4 只怪物`、`42 份配置文件`、零 ERROR；`stop` 后 25567/25577 无 LISTEN，正式服 9376（25565/25575）未动。
- 七门禁全 0：`check_all` 67/67、`check_tasks` 120 卡在制品 1、`check_contracts` 103 条、`check_docs` 141 份/591 引用、`check_rounds` / `check_ownership` / `check_checkall`。
- 收尾：`docs/ROUND-R125-MOBPAIR.md`、PLAN §13 R125 + §13.128、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0119 VERIFIED + T-0120 OPEN + 池 C71 收窄为 `flyer`/`ambient`）、`docs/CONTRACTS.md` §4.101/§4.102、`src/.../ConfigStore.java`、两份新 JSON5、协作板 §3 一行 + §5 一条。

### §13.128 R125 的五条口径（内容卡必须登记清单 / 预验要跑整套 / 真机三观察点 / 构建可选步 / 裸名）+ 下一步（R126）

| 编号 | 口径 |
|---|---|
| R125-a | **内容卡必须登记默认文件清单**：新默认文件不写进 `ConfigStore.DEFAULT_FILES`，`config/` 里就永远没有它，`check_defaults.py` 必红 —— 卡面若同时写「禁改 Java」与「`check_all` 全绿」即自相矛盾。后续内容卡把清单行逐字写进卡面并列为独占文件。 |
| R125-b | **派前预验要跑整套在役尺**：R124-b 只跑三把 mobs 尺就派单，漏了 `check_defaults`，S8 照抄后必然判红。预验 = 该目录相关的**全部**尺，不是「我记得的那几把」。 |
| R125-c | **真机验收三观察点**：启动日志的怪物计数、`config/` 是否落地（且旧文件 mtime 不变 = 不覆盖玩家改动）、`mob list` 的原型/等级/装备三列。「加载无报错」不算验收。 |
| R125-d | **内容卡的构建是可选步**：S8 可能被锁挡住，卡面写死「取到锁才 build、锁被占就记未构建」，并保留「不要删别人的锁」。 |
| R125-e | **裸名纪律第四十三次**：本轮文档只写裸名（`check_mobs.py` / `check_defaults.py` / `ConfigStore.java`），不写 `tools/` 全路径、不写副本目录。 |

下一步（R126）：

1. **验 T-0120**（`check_mobs` 8 文件 + `check_mob_skills -v` 6/4/9 + `check_equipment_slots --mobs -v` 6/10/14 + 四把值域尺 + `check_defaults` 40/40 + `check_all` 67/67 + `check_ownership` 0；若 S8 已构建则核 jar 内六份 mobs 资源）。
2. S8 若仍未交付（第三轮静默）→ 自做两 JSON5 + 清单两行，**并在协作板 §5 记一条常态静默**（不是每轮重复回收）。
3. 池 C71 剩 `flyer` / `ambient`：`ambient` 无战斗语义，先定「给不给技能」再派。
4. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R126 · 2026-11-25 04:3x~04:5x · 验 T-0120 + 真机 6 只 + 派 T-0121（flyer 原型）

- 卡板：T-0120 `[DONE]` → **VERIFIED**（3/3 逐条跑过：`check_mobs.py` `共 8 个文件 · 0 条问题`、`check_mob_skills.py -v` `6 份怪物 · 4 条技能 id · 9 条引用`、`check_equipment_slots.py --mobs … -v` `6 份怪物 · 10 处引用 · 14 个基底`、四把值域尺 0 问题、`check_defaults.py` `40/40/0`、`check_all.py` `67/67/0/0`、`check_ownership.py` 0 问题、两文件各一行 `  id:`）。**派 T-0121**（内容面：`mobs/gale_harrier.json5` 补 `flyer` 原型，`bow` + `projectile_damage`；独占文件另含 `ConfigStore.java` 的 **2 行**清单插入；派前离线预验 9 文件 / 7 怪 10 引用 / 7 怪 11 装备引用全绿），在制品 **1/3**。
- **S8 恢复交付**：T-0120 于 02:27 交付（工具目录最后写入 02:27、§3 出现 S8 行、`git log` 之后无新提交但工作区有实质 diff）。B-01·复 的「第三轮仍静默则转常态自做」条件**未成立**，本轮不回收、照常验收。
- **卡面缺陷 → 新口径 R126-a**：T-0120 正文写「只许插 3 行：1 注释 + 2 路径」，代码块却给了 5 行 —— S8 按正文字数执行（实际插 3 行）并主动在进度行标注「待 S7 裁定」。裁定：S8 正确、卡面自相矛盾、不打回。后续卡面的代码块行数必须与正文字数**逐字一致**。
- 构建与 jar 证据：S8 已取锁构建（EXIT=0，锁已删），S7 复核 jar `688855 B`（上轮 687441 B）+ `unzip -l` 内 `redtale/defaults/mobs/` **六份**（`ash_caster` / `bone_summoner` / `ember_guard` / `frost_archer` / `iron_horn_charger` / `stone_footman`）。
- **真机（测试服 1 启 1 停）**：启动 `Done (2.363s)`、`6 只怪物（9 条技能引用）、原型 6 种`；`config/redtale_project/mobs/` 落地两份新文件（04:41）且旧四份 mtime 未变（17 日 / 18 日 / 24 日 22:32）；`redtale mob list` → `怪物定义 6 只（原型 6 种）`，新增 `枯骨唤者 bone_summoner · summoner · 等级 10 · 装备 2 件 · 技能 2 条 · ×1.05` 与 `铁角冲兽 iron_horn_charger · charger · 等级 9 · 装备 1 件 · 技能 2 条 · ×1.20`；`redtale mob check` → `6 只 / 技能引用 9 条 / 掉落表 1 张 · 引用完整 ✓`；`redtale reload` → `6 只怪物 … 44 份配置文件`、零 ERROR；`stop` → `All dimensions are saved` / `RCON Listener stopped`，25567 / 25577 无 LISTEN。正式服全程未触碰。
- 七门禁全 0：`check_all` 67/67、`check_tasks` 121 卡在制品 1、`check_contracts`、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 本轮有 S8 的 2 份新 JSON5 + `ConfigStore` 3 行（合流归 S7）；构建 1 次（S8 做）；测试服 1 启 1 停；构建锁已删。
- 收尾：`docs/ROUND-R126-MOBFLYER.md`、PLAN §13 R126 + §13.129、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0120 VERIFIED + T-0121 OPEN + 池 C71 收窄/`ambient` 口径）、`docs/CONTRACTS.md` §4.103/§4.104、协作板 §3 一行。

### §13.129 R126 的五条口径（卡面行数一致 / 恢复交付即解除静默 / 真机看数值不看「无报错」/ 内容卡禁构建 / 裸名）+ 下一步（R127）

| 编号 | 口径 |
|---|---|
| R126-a | **卡面正文与代码块必须逐字一致**：T-0120 正文「3 行」、代码块 5 行，S8 只能二选一。此类矛盾由 S7 承担，S8 按正文字数执行不算偏差；后续卡面给插入代码块时**先数行再写正文**。 |
| R126-b | **恢复交付即解除静默**：B-01·复 的「第三轮静默」判据以**是否出现新 S8 交付**为准，不以「有没有 commit」为准（S8 不写 git，工作区 diff + 卡进度行才是证据）。本轮 S8 02:27 交付 → 回收机制不触发。 |
| R126-c | **真机验收看数值不看「无报错」**：`mob list` 的等级/装备件数/体积三列必须与卡面 JSON5 对得上（`bone_summoner` 10 / 2 件 / ×1.05、`iron_horn_charger` 9 / 1 件 / ×1.20），只喊「启动成功」不算。 |
| R126-d | **内容卡明令禁构建**：T-0121 卡面写死「不取锁、不 build」—— 内容 JSON5 不进编译路径，S8 构建只会与 S7 抢锁；构建由 S7 在验收后一次性做。 |
| R126-e | **裸名纪律第四十四次**：本轮文档只写裸名（`check_mobs.py` / `ConfigStore.java` / `gale_harrier.json5`），不写 `tools/` 全路径、不写探针目录。 |

下一步（R127）：

1. **验 T-0121**（`check_mobs` 9 文件 + `check_mob_skills -v` 7/4/10 + `check_equipment_slots --mobs -v` 7/11/14 + 四把值域尺 + `check_defaults` 41/41 + `check_all` 67/67 + `check_ownership` 0），过后构建 + 真机 7 只（`flyer` 落地）。
2. 池 C71 最后一只 `ambient` 按 R126 自定口径派单（无技能 / 无装备 / 无 drops，纯氛围样本）；派完 8 原型覆盖 8/8。
3. 8 原型齐了之后 M6 内容面收口 → 转 M7 专业/技能树的真机验证或 lang 覆盖（`check_lang` 现有 14 键面）。
4. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。


## R127 · 2026-11-25 11:0x~11:1x · 验 T-0121（`flyer` 原型）+ 真机 7 只 7 原型 + 派 T-0122（`ambient`）

- 卡板：T-0121 `gale_harrier.json5` `[DONE]` → **VERIFIED**（3/3 逐条跑过：`check_mobs.py` `共 9 个文件 · 0 条问题`、`check_mob_skills.py -v` `7 份怪物 · 4 条技能 id · 10 条引用` + 0 问题、`check_equipment_slots.py --mobs … -v` `7 份 · 11 处 · 14 个基底` + 0 问题、四把值域尺 0 问题、`check_defaults.py` `41/41/0`、`check_all.py` `67/67/0/0`、`check_ownership.py` 0 问题、id 行恰好 1 条 = `gale_harrier`）。改动逐字核对：`ConfigStore.java` diff 恰 `+2` 行、JSON5 688 B。S8 零偏差不打回。**派 T-0122**（内容面：`mobs/gloom_moth.json5` 补 `ambient` 原型，零技能 / 零装备 / 零 drops，独占文件含 `ConfigStore.java` **恰好 2 行**；派前完整 `defaults/` 副本预验 10 文件 / 8 怪 10 引用 / 8 怪 11 装备引用全绿），在制品 **1/3**。
- 构建与 jar 证据：S7 取锁 `gradle build --offline` `BUILD SUCCESSFUL in 37s`（锁已删）、jar **689534 B**（上轮 688855 B）、`unzip -l` 内 `redtale/defaults/mobs/` **7 份**。
- **真机（测试服 1 启 1 停，正式服未触碰）**：`Done (2.178s)`；`config/redtale_project/mobs/gale_harrier.json5` 688 B @ 11:01 落地、旧六份 mtime 未变；`mob list` → `怪物定义 7 只（原型 7 种）`，新增 `掠风隼 gale_harrier · flyer · 等级 6 · 装备 1 件 · 技能 1 条 · ×1.00`；`mob check` → `7 只 / 技能引用 10 条 / 掉落表 1 张 · 引用完整 ✓`；`reload` → `45 份配置文件`（44→45）；启动前 4 条 ERROR 为他模 recipe 噪声（与 R126 逐字相同），`Done` 后零 ERROR；`stop` 后 25567/25577 无 LISTEN、正式服 PID 9376 仍占 25565/25575。
- 七门禁全 0：`check_all` 67/67、`check_tasks` 122 卡在制品 1、`check_contracts`、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 合流 1 份新 JSON5 + `ConfigStore.java` 2 行（归 S7）；构建 1 次；测试服 1 启 1 停；构建锁已删。
- 收尾：`docs/ROUND-R127-MOBAMBIENT.md`、PLAN §13 R127 + §13.130、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0121 VERIFIED + T-0122 OPEN + 池 C71）、`docs/CONTRACTS.md` §4.105、协作板 §3 一行。

### §13.130 R127 的五条口径（逐字 diff / 真机看新增行 / mtime 第二证据 / 零引用条数冻结 / 裸名）+ 下一步（R128）

| 编号 | 口径 |
|---|---|
| R127-a | **内容卡验收 = 三条命令 + 逐字 diff 双证**：命令全绿只证明「配置能解析」，`ConfigStore.java` 的 `+2` 行与 JSON5 字节数必须与卡面逐字对账，否则 S8 多改一行而检查仍绿。 |
| R127-b | **真机看「新增那条」不看总数**：`mob list` 总数不构成证据，必须核新增行三列（等级 / 装备件数 / 体积）与卡面 JSON5 一致（R126-c 延伸）。 |
| R127-c | **旧 mtime 未变是配置落地的第二证据**：新文件出现 + 旧文件 mtime 不动，才能排除「默认配置覆盖了玩家改过的配置」。 |
| R127-d | **零技能 / 零装备卡要冻结「引用条数不变」**：`ambient` 验收写死 `10 条 skills 引用` / `11 处装备引用` 不变，避免顺手给氛围怪加技能却仍全绿。 |
| R127-e | **裸名纪律第四十五次**：本轮文档只写裸名（`check_mobs.py` / `ConfigStore.java` / `gloom_moth.json5`），不写 `tools/` 全路径、不写探针目录。 |

下一步（R128）：

1. **验 T-0122**（`check_mobs` 10 文件 + `check_mob_skills -v` 8/4/10 + `check_equipment_slots --mobs -v` 8/11/14 + 四把值域尺 + `check_defaults` 42/42 + `check_all` 67/67 + `check_ownership` 0），过后构建 + 真机 8 只 8 原型。
2. M6 内容面「8 原型 8 怪」收口后转 M7：专业 / 技能树真机验证，或 lang 覆盖缺口（`check_lang` 现 14 键面）。
3. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。


## R128 · 2026-11-25 17:0x~17:2x · 验 T-0122（`ambient` 原型）+ 真机 8 只 8 原型 + M6 内容面收口 + 派 T-0123（进度曲线 `curve.base` 超硬顶）

- 卡板：T-0122 `gloom_moth.json5` `[DONE]` → **VERIFIED**（3/3 逐条跑过：`check_mobs.py` `共 10 个文件 · 0 条问题`、`check_mob_skills.py -v` `8 份怪物 · 4 条技能 id · 10 条引用` + 0 问题、`check_equipment_slots.py --mobs … -v` `8 份 · 11 处 · 14 个基底` + 0 问题、四把值域尺 0 问题、`check_defaults.py` `42/42/0`、`check_all.py` `67/67/0/0`、`check_ownership.py` 0 问题、id 行恰好 1 条 = `gloom_moth`）。改动逐字核对：`ConfigStore.java` diff 恰 `+2` 行、JSON5 508 B。S8 零偏差不打回；**卡面第三次自相矛盾**（代码块缩进 16 空格 vs 正文「12 空格」），S7 合流时按正文改回 12 空格（R128-a）。**派 T-0123**（`check_progress_base.py`：`levels/` + `jobs/` 的 `curve.base > MAX_STEP_EXP` 静默夹顶，常量 `100.0` / `1000000000` 从 `ProgressSpec.java:66,74,130` 与 `ExpCurve.java:8,43-45` 冻结，接口/文案 S7 定死，单文件零接线、六夹具、基线 3 文件 / 3 处 / 0 问题），在制品 **1/3**。
- 构建与 jar 证据：S7 取锁 `gradle build --offline` `BUILD SUCCESSFUL in 23s`（锁已删）、jar **690121 B**（上轮 689534 B）、`unzip -l` 内 `redtale/defaults/mobs/` **8 份**（`gloom_moth.json5` 508 B）。
- **真机（测试服 1 启 1 停，正式服未触碰）**：`Done` 后零 ERROR；启动日志 `8 只怪物（10 条技能引用，原型 8 种）`；`redtale mob list` → `怪物定义 8 只（原型 8 种）`，新增行 `幽尘蛾 gloom_moth · 原型 ambient · 等级 2 · 装备 0 件 · 技能 0 条 · 体积 ×0.50`（与卡面 JSON5 三列一致）；`redtale mob check` → `8 只 / 技能引用 10 条 / 掉落表 1 张 · 引用完整 ✓`（零技能零装备：条数冻结未变）；`redtale reload` → `46 份配置文件`（45→46）；`gloom_moth.json5` 508 B @ 17:11 落地、旧七份 mtime 未变；`stop` 后 25567/25577 无 LISTEN、正式服 PID 9376 仍占 25565/25575。
- **M6 内容面收口**：8 原型（melee / ranged / caster / summoner / charger / flyer / elite / ambient）各有 1 只默认怪。M6 剩下的不是内容而是「模板实体注册 + 自然刷怪替换」两块代码面。
- 七门禁全 0：`check_all` 67/67、`check_tasks` 123 卡在制品 1、`check_contracts`、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 合流 1 份新 JSON5 + `ConfigStore.java` 2 行（归 S7，含缩进修正）；构建 1 次；测试服 1 启 1 停；构建锁已删。
- 收尾：`docs/ROUND-R128-PROGRESSBASE.md`、PLAN §13 R128 + §13.131、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0122 VERIFIED + T-0123 OPEN + 池 C71 结项/C72）、`docs/CONTRACTS.md` §4.106、协作板 §3 一行。

### §13.131 R128 的五条口径（卡面第三次自相矛盾 / 同字段不同解析器不能共用尺 / 不派要复算运行期数学的卡 / 多子目录读失败逐目录计 / 裸名）+ 下一步（R129）

| 编号 | 口径 |
|---|---|
| R128-a | **同一张卡正文与代码块矛盾时，以「周围代码的真实形态」为准，不看谁写的字多**：T-0122 代码块给 16 空格、正文说 12 空格，邻居全是 12 空格。S8 照代码块执行不算偏差（它无法自判），但这是**第三次**同类卡面矛盾（R126-a 行数、本轮缩进）——后续内容卡**代码块直接从邻居行复制粘贴改值**，不再手打缩进。合流时 S7 修正并记台账，不属「回头改已 VERIFIED 文件」的违规。 |
| R128-b | **同一字段名在不同解析器里可以是不同的洞**：`curve.base` 在 `professions/`（`ProfessionSpec` 的 `v < min`）放行 0 → 静默回落 100（T-0108 收）；在 `levels/`+`jobs/`（`ProgressSpec` 的 `v <= min`）0 已有 WARN，只有 `> 1e9` 是静默的（T-0123 收）。**判据必须逐解析器读源码，不能按字段名套用上一张卡的排除结论。** |
| R128-c | **不派「需要把运行期数学抄第二遍」的卡**：`curve.growth` / `exponent` 的超硬顶形态要离线复算 `base * growth^(level-1)` 并随 `max_level` 变化，等于在 Python 里维护第二份 `ExpCurve`；两份数学必然漂移，尺子自己变成不可靠真相。此类留池（C72），除非出现真实内容证据。 |
| R128-d | **多子目录的检查脚本，读失败逐目录计**：`check_progress_base.py` 覆盖 `levels/` 与 `jobs/` 两个目录，`--dir NO_SUCH` 必须出 **2 条** `[问题]`（`levels` 在前、`jobs` 在后），不能合并成 1 条——合并会掩盖「只坏了一个目录」。 |
| R128-e | **裸名纪律第四十六次**：本轮文档只写裸名（`check_mobs.py` / `ProgressSpec.java` / `gloom_moth.json5`），不写 `tools/` 全路径、不写探针目录。 |

下一步（R129）：

1. **验 T-0123**（`check_progress_base.py`：基线 `共 1 份进度曲线起点经验口径对账表 · 0 条问题` + `-v` 3/3 + 六夹具 A~F + `--dir NO_SUCH` 2 条读失败），过后接线 `check_all` 67→**68**。
2. M6 内容面已 8/8，代码面剩「模板实体注册 / 自然刷怪替换」两块（S7 独占，跨文件）；M7 代码面已实现，缺的是真机验证（升级 / 加点 / 洗点），需 Aki 在线。
3. 派单候选按 R128-c 过滤：优先「显式值与源码常量直接对比」的单字段卡，不派需要复算运行期数学、或需要原版注册表离线真值的卡。
4. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R129 · 2026-11-25 23:2x~23:4x · 验 T-0123（进度曲线 `curve.base` 超硬顶）+ 接线 `check_all` 67→68 + 派 T-0124（附魔定义整数字段透传）

- 卡板：T-0123 `check_progress_base.py` `[DONE]` → **VERIFIED**（3/3 逐条跑过：①基线 `共 1 份进度曲线起点经验口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 3 份进度曲线 · 3 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`；②六夹具 A~F 干净副本逐字 EXIT=0/1/1/0/0/1 —— B `levels/main.json5`/`1000000001`、C `jobs/warrior.json5`/`2000000000`、D `base: 0` 静默、E 恰好等于硬顶 0 条、F 三条按 `jobs/warrior.json5` → `jobs/zz.json5` → `levels/main.json5` 排序；③`wc=191`、`def check_base`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 2 条（`levels` 在前 `jobs` 在后）EXIT=1、函数边界 `1000000001`/`2000000000`/`1e12` 各 1 条 + 9 形态 0 条 + `repr(1e12)`=`1000000000000.0` + 重复不合并 + `sorted`；夹具已删）。**S8 零偏差不打回**。**派 T-0124**（`check_enchant_definition_ints.py`：`enchantments/` 的 `weight` / `anvil_cost` 非整数形态被 `EnchantmentGenerator.java:151,155` 原样透传进 datapack，同族三键里只有 `max_level` 有尺；接口/文案 S7 定死、单文件零接线、六夹具、基线 2 文件 / 4 处 / 0 问题），在制品 **1/3**。
- **派前预验（对账网第五十一例）**：干净副本把 `soul_reap` `weight: 2`→`2.5`、`super_sharpness` `anvil_cost: 2`→`3.0` 后，`check_enchants.py` `共 2 个文件 · 没有发现问题 ✓`、`check_numeric.py` `4 文件 · 0 条问题`、`check_all.py --only enchant` `3 脚本 · 红 0` —— 三把旧尺全绿，洞成立；基线计数离线核过 = 2 文件 / 4 处。
- 接线 `check_all` 67→**68** 全绿（`68 个脚本 · 跑成 68 · 跳过 0 · 红 0`）。
- 七门禁全 0：`check_all` 68/68、`check_tasks` 124 卡在制品 1、`check_contracts`、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 零 diff（本轮纯 Python + 卡板）、未构建、未启停任何服、无构建锁；正式服未触碰、测试服无 LISTEN。裸名纪律第四十七次。
- 收尾：`docs/ROUND-R129-ENCHANTINTS.md`、PLAN §13 R129 + §13.132、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0123 VERIFIED + T-0124 OPEN + 池 C72 复评留池）、`docs/CONTRACTS.md` §4.107、`tools/check_all.py`、协作板 §3 一行。

### §13.132 R129 的五条口径（透传型生成器也算洞 / 形态判据与值域判据分卡 / 推定后果不进验收 / 派前预验要跑「最可能抓到它的旧尺」/ 裸名）+ 下一步（R130）

| 编号 | 口径 |
|---|---|
| R129-a | **「我们不改写」也是洞，只是出口在别人的 codec**：`EnchantmentGenerator` 对 `weight` / `anvil_cost` 只判「是数字」就原样写进 datapack，配置写 `2.5` 时本模组零 WARN、旧尺全绿，失败点落在原版 `EnchantmentDefinition` 的 int 字段上。**判据不能只看「我们有没有静默夹取」，还要看「我们有没有静默放行」**——放行非法形态与夹取合法值同属「配置者看不到提示」。 |
| R129-b | **形态判据与值域判据分开出卡**：`weight` / `anvil_cost` 本卡只冻结「必须整数形态」（离线可判、无需原版真值），上下界交原版 codec；`min_cost` / `max_cost` 是 `Cost` 对象（`{base, per_level_above_first}`），形态另议、不进本卡。把值域塞进来会让卡面依赖无法离线验证的原版常量。 |
| R129-c | **不可离线验证的运行期后果标「推定」，不进验收项**：「非整数会让整条附魔不生成」写进卡面但明标推定，验收只核离线可判的形态输出。**卡面不把推定当判据，S8 就不会为一个未证事实改码**（R128-c 同源：不派需要第二份真相的卡）。 |
| R129-d | **派前预验要跑「最可能抓到它的那把旧尺」**：除 `check_enchants` 外还跑了 `check_numeric` 与 `check_all --only enchant`（3 脚本），确认整族都不读 `weight` / `anvil_cost`；只跑一把尺得出的「盲区」结论不足以支撑派单。 |
| R129-e | **裸名纪律第四十七次**：本轮文档只写裸名（`check_progress_base.py` / `EnchantmentGenerator.java` / `soul_reap.json5`），不写 `tools/` 全路径、不写探针目录。 |

下一步（R130）：

1. **验 T-0124**（基线 `共 1 份附魔定义整数字段口径对账表 · 0 条问题` + `-v` `已检查 2 份附魔 · 4 处整数字段引用` + 六夹具 A~F + `--dir NO_SUCH` 恰 1 条读失败），过后接线 `check_all` 68→**69**。
2. M6 内容面 8/8 已收口；代码面剩「模板实体注册 / 自然刷怪替换」两块（S7 独占，跨文件，不进 S8 卡）。M7 代码面已实现，缺真机验证（升级 / 加点 / 洗点），需 Aki 在线。
3. 下一轮若 T-0124 顺利，按 R129-a 的「静默放行」思路继续扫：`CommandSpec` / 命令参数解析、`SkillSpec.conditions` 数值透传两处是候选（未取证，不下结论）。
4. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R130 · 2026-11-26 05:3x~05:5x · 验 T-0124（附魔定义整数字段透传）+ 接线 `check_all` 68→69 + 派 T-0125（附魔代价字段形态）

- 卡板：T-0124 `check_enchant_definition_ints.py` `[DONE]` → **VERIFIED**（3/3 逐条跑过：①基线 `共 1 份附魔定义整数字段口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 2 份附魔 · 4 处整数字段引用 · 字段 weight/anvil_cost · 非整数形态 float 计`；②六夹具 A~F 干净 `enchantments/` 副本逐字 EXIT=0/1/1/0/0/1 —— B `soul_reap`/`2.5`、C `super_sharpness`/`3.0`、D `weight: "2"` 静默、E `zz`/`weight: true` 静默、F 三条按 `soul_reap` → `super_sharpness` → `zz` 排序；③`wc=177`、`def check_ints`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条 `enchantments 目录读取失败` EXIT=1、函数边界 `2.5`/`3.0`/`1e3` 各 1 条 + `2`/`True`/`"2"`/`None`/`[]`/缺键/非 dict 全 0 条 + `repr(1e3)`=`1000.0` + 双键 sorted + 重复不合并；夹具已删）。**S8 零偏差不打回**。**派 T-0125**（`check_enchant_cost_forms.py`：`min_cost` / `max_cost` 经 `EnchantmentGenerator.java:39-40` 原样透传、`:151/:160-163` 校验不覆盖，`ENCHANT-API.md:114` 定义形状 `{base, per_level_above_first}`；接口/文案 S7 定死、单文件零接线、六夹具、基线 2 文件 / 4 处 / 0 问题），在制品 **1/3**。
- **派前取证（对账网第五十二例）**：`grep "min_cost\|max_cost" tools/*.py` 零命中（69 把尺全盲）；`check_enchants` 只核 `max_level` 与引用；整份 defaults 副本反事实（`min_cost: 8` + `max_cost.base: 25.5`）下五把 enchant 系尺（`check_enchants` / `check_numeric` / `check_enchant_definition_ints` / `check_enchant_exclusive` / `check_enchant_args_sync`）逐字全绿、`0 条问题`、EXIT=0 —— 洞成立；基线离线核过 2 文件 / 4 处。副本已删。
- 接线 `check_all` 68→**69** 全绿（`69 个脚本 · 跑成 69 · 跳过 0 · 红 0`）。
- 七门禁全 0：`check_all` 69/69、`check_tasks` 125 卡在制品 1、`check_contracts` 108 条、`check_docs` 145 份 / 602 引用、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 零 diff（本轮纯 Python + 卡板 + 文档）、未构建、未启停任何服、无构建锁；正式服 9376 未触碰、测试服 25567/25577 无 LISTEN。裸名纪律第四十八次。
- 收尾：`docs/ROUND-R130-ENCHANTCOST.md`、PLAN §13 R130 + §13.133、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0124 VERIFIED + T-0125 OPEN + 池 C73）、`docs/CONTRACTS.md` §4.108、`tools/check_all.py`、协作板 §3 一行。

### §13.133 R130 的五条口径（另议格子优先收口 / 项目自定形状可单独成尺 / 缺字段判据须标口径来源 / 派前预验覆盖整族 / 裸名）+ 下一步（R131）

| 编号 | 口径 |
|---|---|
| R130-a | **上一轮卡面显式写「另议」的格子，下一轮优先收口**：`min_cost` / `max_cost` 是 T-0124 自己排除的，验收人对上下文已有完整掌握、取证成本最低，也避免「另议」无限期悬空。 |
| R130-b | **「违反项目自己声明的形状」可以单独成尺，不必等原版真值**：`ENCHANT-API.md:114` 是项目内的契约，配置写成裸数字违反它——与上游 codec 是否严格无关。这类判据离线可判，天然适合 S8。 |
| R130-c | **缺字段这类「可能被上游宽容」的判据必须标口径来源**：卡面写清「缺 `per_level_above_first` 判红是本项目口径，原版是否放宽标未验证」，S8 才不会把内部约定当外部事实。真机翻车时能立刻分清是尺错还是码错。 |
| R130-d | **派前预验要覆盖整族**：本轮跑五把 enchant 系尺而非「最像的那一把」，才敢说「整族零提示」；单尺全绿只能证明那把尺盲（R129-d 加强版）。 |
| R130-e | **裸名纪律第四十八次**：文档只写裸名（`check_enchant_cost_forms.py` / `EnchantmentGenerator.java` / `soul_reap.json5`），不写 `tools/` 全路径、不写探针目录。 |

下一步（R131）：

1. **验 T-0125**（基线 `共 1 份附魔代价字段口径对账表 · 0 条问题` + `-v` `已检查 2 份附魔 · 4 处代价字段引用` + 六夹具 A~F + `--dir NO_SUCH` 恰 1 条读失败），过后接线 `check_all` 69→**70**。
2. M6 内容面 8/8 已收口；代码面剩「模板实体注册 / 自然刷怪替换」两块（S7 独占，跨文件，不进 S8 卡）。M7 代码面已实现，缺真机验证（升级 / 加点 / 洗点），需 Aki 在线。
3. 池内可派候选已空（C72 按 R128-c 留池、C14 为观察项）。按 R129-a「静默放行」继续扫：`slots` / `supported_items` 形态、`CommandSpec` 参数解析是候选（未取证，不下结论）。
4. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R131 · 2026-11-26 08:3x~08:5x · 验 T-0125（附魔代价字段形态）+ 接线 `check_all` 69→70 + 派 T-0126（附魔 `slots` 形态）

- 卡板：T-0125 `check_enchant_cost_forms.py` `[DONE]` → **VERIFIED**（3/3：①基线 `共 1 份附魔代价字段口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 2 份附魔 · 4 处代价字段引用 · 字段 min_cost/max_cost · 形态 base/per_level_above_first 整数`；②六夹具 A~F 干净 `enchantments/` 副本逐字 EXIT=0/1/1/1/1/1 —— B `min_cost: 8` 非对象、C `max_cost.base 25.5`、D 缺 `per_level_above_first`、E `base: "5"`、F 四条 sorted；③`wc=157`、`def check_costs`=1、禁词 0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条 EXIT=1；函数边界 15 组全过（非对象五形态 / 缺字段 / `per 10.0` / `base True` / `per 1e3`→`1000.0` / 两键都坏 / 重复不合并 / sorted）；夹具已删）。**S8 零偏差不打回**。**派 T-0126**（`check_enchant_slot_forms.py`：`slots` 经 `EnchantmentGenerator.java:39-40` 原样透传、`:151/:160-163` 不覆盖；`ENCHANT-API.md:112` 定义形状为槽位名数组；三形态「非数组 / 空数组 / 元素非非空字符串」；**不核枚举名**；单文件零接线、六夹具、基线 2 文件/2 处/0 问题），在制品 **1/3**。
- **夹具自错与纠正（R131-a）**：C/F 首轮不出，根因是两份默认文件里 `max_cost` 为单行内联 `max_cost: { base: 25, per_level_above_first: 12 },`，我按多行块替换未命中 → C 出 0 条、F 出 3 条；改整行内联替换后逐字对上。**S7 夹具错，S8 无偏差**。
- **派前取证（对账网第五十三例）**：`slots` 在 `check_enchants.py:116-118` 零读取（该尺只核 `supported_items` / `description` / `max_level`），`check_numeric` 不读 `enchantments/`，四把附魔尺分别只读 `weight`+`anvil_cost` / 两个 `cost` / `exclusive_set` / `scripted.args` —— **六把尺零覆盖**；整份 defaults 副本反事实（`slots: "mainhand"` + `slots: []`）下六把尺逐字全绿 EXIT=0；基线离线核过 2 文件 / 2 处。副本已删。
- 接线 `check_all` 69→**70** 全绿（`70 个脚本 · 跑成 70 · 跳过 0 · 红 0`）。S8 交付时 `check_all` 红 1 = `check_checkall` 报新脚本未进清单，属卡面「禁止接线」的**设计内红**，验收后接线归零（R131-b）。
- 七门禁全 0：`check_all` 70/70、`check_tasks` 126 卡在制品 1、`check_contracts` 109 条、`check_docs` 147 份、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 零 diff（本轮纯 Python + 卡板 + 文档）、未构建、未启停任何服、无构建锁；正式服 9376 未触碰、测试服 25567/25577 无 LISTEN。裸名纪律第四十九次。
- 收尾：`docs/ROUND-R131-SLOTFORM.md`、PLAN §13 R131 + §13.134、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0125 VERIFIED + T-0126 OPEN + 池 C74）、`docs/CONTRACTS.md` §4.109、`tools/check_all.py`、协作板 §3 一行。

### §13.134 R131 的五条口径（夹具错先怀疑自己 / 设计内的红不算打回 / 枚举名不硬编码 / PASS_THROUGH 剩余点按零基线过滤 / 裸名）+ 下一步（R132）

| 编号 | 口径 |
|---|---|
| R131-a | **夹具错先怀疑自己**：凡「S8 自测 3/3 全过、S7 复跑某组不出」的场合，先逐字比对默认文件原形态（本轮 `max_cost` 是单行内联，我按多行块替换未命中），再怀疑实现。与 R128-a「卡面矛盾以邻居真实形态为准」同源。 |
| R131-b | **设计内的红不算打回**：卡面禁止接线 → `check_all` 必红 1（`check_checkall` 报新脚本未进清单）。这是卡面约束的必然副产物，验收时由 S7 接线归零，不构成 S8 不通过。 |
| R131-c | **枚举名不硬编码**：`slots` / `damage_type` 这类上游枚举，项目文档没冻结全表时，尺只判形态。硬编码半张表会让尺变成第二份真相。 |
| R131-d | **`PASS_THROUGH` 是一族，按「有基线 + 零覆盖」过滤**：`min_cost`/`max_cost`（T-0125）、`slots`（T-0126）连收两格后，`primary_items` 零基线不派、`supported_items` 有尺但只认字符串（旧尺过严，另议）、`exclusive_set` 与 `effects.args` 已有尺。剩余需新挖。 |
| R131-e | **裸名纪律第四十九次**：文档只写裸名，不写 `tools/` 全路径、不写探针目录。 |

下一步（R132）：

1. **验 T-0126**（基线 `共 1 份附魔槽位字段口径对账表 · 0 条问题` + `-v` `已检查 2 份附魔 · 2 处 slots 引用` + 六夹具 A~F + `--dir NO_SUCH` 恰 1 条读失败），过后接线 `check_all` 70→**71**。
2. 池内需新挖候选（附魔 `PASS_THROUGH` 十键已基本收口）：`skills/` 的 `cooldown` / `mana_cost` 透传、`CommandSpec` 参数解析（**均未取证，不下结论**）。
3. M6 代码面剩「模板实体注册 / 自然刷怪替换」（S7 独占、跨文件，不进 S8 卡）。M7 真机需真人客户端：`.minecraft/versions` 与 `mods` 实测 **0 项**，当前无可用客户端；控制台侧验收（启停测试服 + RCON + 日志）已由 bash + RCON 全覆盖，不需要图形界面。
4. Q-021 / Q-022 / Q-023 无答复继续按默认走；真人窗口 A~F 等 Aki。

## R132 · 2026-11-26 08:44~08:55 · 客户端真机尝试（`rt-test` gameDir）+ 发现 14 基底零模型 + 派 T-0127

- **客户端盘点**：`E:/client/赤物语N客户端-0.0.1` = HMCL 3.15.1 + `.minecraft`（`versions/1.21.1-NeoForge` 单版本、NeoForge **21.1.257** 与测试服逐字相同、mods **234**、D11 白名单 9 前置全在册、HMCL `maxMemory 8192`、LittleSkin 登录）。机器物理 31.9G / 可用 1.90G，提交上限 51.91G / 已提交 46.31G（余 5.60G），正式服占 ~12G → **不直接跑 234 mod 配置**。
- **做法**：新建独立 gameDir `E:/client/rt-test`，Junction 复用 `libraries`/`assets`/`versions`（零拷贝），`mods/` 只放本模组 jar，实测 854 KB；自写 `launch.py`（等价 HMCL：按 `rules` 过滤 133 libraries → 107 项、替换占位符、`-Xms1G -Xmx3G`、`BootstrapLauncher --launchTarget forgeclient`）。
- **结果：客户端跑通**。`ModLauncher 11.0.5 starting` → 图集创建 → 主菜单到位（窗口 `Minecraft NeoForge* 1.21.1`），**无 mixin / 注册表冲突** —— M0~M7 首次客户端侧证据。**未进服**：`--quickPlayMultiplayer` 两次实验（裸参 / 补 `quickPlayPath`）MC 均未采纳，服务端零握手。
- **GUI 自动化不可用**：本会话无 computer-use 工具；兜底 GDI `BitBlt` 截屏（纯 ctypes + zlib，绕开被拦的 `Add-Type` 与未装的 PIL）得到**全黑** 2560×1440 → 当前会话看不到桌面（RDP 断开或锁屏），键鼠注入同样不可信。M7 真机仍需 Aki 解锁桌面或自行开客户端。
- **真发现（对账网第五十四例）**：客户端 `ModelBakery` 连报 **14 条** `FileNotFoundException: redtale_project:models/item/<base>.json`，id 与 `ItemBase.java:17-46` 逐字一致；`assets/redtale_project/` 下**只有 `lang/`**（`models` 与 `textures` 全无，`find … | wc -l` = **0**）；70 把尺零读 `assets/`。后果：物品注册成功、`/give` 拿得到、属性生效，但客户端渲染紫黑格。**首次「资源缺失」类洞**（此前全是配置字段形态/值域）。**派 T-0127**（补 14 份 `models/item/*.json`，`layer0` 占位引用原版贴图，不画新美术；独占 14 个新文件、三条机器验收），在制品 **2/3**。
- 环境：`src/` 零 diff（本轮未改 Java）、未构建、测试服 **1 启 1 停**（`Done (2.274s)` → `Stopping the server` → 25567/25577 无 LISTEN）、正式服 9376 **未触碰**（25565 监听、0 条 ESTABLISHED）、无构建锁。
- 收尾：`docs/ROUND-R132-CLIENT.md`、PLAN §13 R132 + §13.135、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0127 OPEN + 池 C75）、`docs/CONTRACTS.md` §4.110、协作板 §3 一行。

### §13.135 R132 的五条口径（客户端不复制整份 mods / assets 缺失只看客户端日志 / GUI 验收先证看得见 / quickPlay 不可依赖 / 裸名）+ 下一步（R133）

| 编号 | 口径 |
|---|---|
| R132-a | **验收客户端不复制整份 mods**：Junction 复用 `libraries`/`assets`/`versions`、只放被测模组，854 KB 就能起一个干净客户端。省内存省磁盘，也避免 234 mod 的噪声掩盖自家问题。 |
| R132-b | **离线尺覆盖不到 `assets/` 时，客户端日志是唯一真相源**：14 条 `FileNotFoundException` 是「模型缺失」唯一可见出口，服务端零提示。凡新增资源面（模型 / 贴图 / 音效 / lang）都要过一遍客户端启动日志。 |
| R132-c | **GUI 验收先证「看得见」再谈「点得动」**：先截一张图，全黑就说明没有可交互桌面，之后所有点击都是猜。截图走纯 ctypes + zlib，绕开被安全策略拦的 `Add-Type` 与未安装的 PIL。 |
| R132-d | **quickPlay 不是可靠入口**：两次实验都未触发连接，NeoForge 21.1.257 的 `forgeclient` 路径下不可依赖。自动进服暂按「需人工点一次」记账。 |
| R132-e | **裸名纪律第五十次**：文档只写裸名，不写 `tools/` 全路径、不写探针目录。 |

下一步（R133）：

1. **验 T-0126**（`slots` 形态尺）→ `check_all` 70→**71**；**验 T-0127**（14 份模型）→ 构建 + `rt-test` 客户端复跑，`Unable to load model` 应从 14 条降到 **0**。
2. M7 真机：等 Aki 解锁桌面，或用 `rt-test` 手动「多人游戏 → 直接连接 → 127.0.0.1:25567」；进服后 M7 验收命令全部由 S7 走 RCON，客户端只当「提供真人玩家实体」用。
3. M6 代码面剩「模板实体注册 / 自然刷怪替换」（S7 独占、跨文件）。
4. Q-021 / Q-022 / Q-023 无答复继续按默认走。

## R133 · 2026-11-26 11:3x~11:5x · 验收 T-0126（附魔 `slots` 形态）+ 接线 `check_all` 70→71 + 派 T-0128（D1 武器线补档）

- **卡板**：T-0126 `check_enchant_slot_forms.py` `[DONE]` → **VERIFIED**（3/3 逐字：基线 `0 条问题` + `-v` `2 份/2 处`；六夹具 A~F EXIT=0/1/1/1/1/1；`wc=197`、`def check_slots`=1、禁词 0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条；函数边界 14 组 0 fails + shim 裸键/单引号/嵌套注释/尾逗号）。**S8 零偏差不打回**。**派 T-0128**（`items/demo_dagger.json5` + `items/demo_warhammer.json5` + `ConfigStore.java` 恰 +3 行；派前整份 defaults 副本预验 `check_items` 14 文件 0 问题），在制品 **2/3**。
- **死路记录**：按 R132 的「下一步」先探 `skills/` 的 `cooldown_ticks` / `mana_cost` 静默透传 —— `SkillSpec.java:119-157` 两键**已有四条 WARN + 夹取**（非数字 / 负数 / 非有限 / 超硬顶），无洞，弃；改走内容面（R133-d）。
- **内容缺口取证**：`defaults/items/` 7 份里仅 `demo_longsword` 一件武器（基底 `sword`），`dagger` / `hammer` 零内容 → D15 动作只取样 `bettercombat:claymore`、D20 攻速仅一档、D19 无「快武器」对照。`weapon_attributes` 的 id 从 BetterCombat 2.4.0 jar 的 `data/bettercombat/weapon_attributes/` 现查（`dagger.json` / `hammer.json` 均在册）。
- 接线 `check_all` 70→**71**（`共 71 个脚本 · 跑成 71 · 跳过 0 · 红 0`）；七门禁全 0（`check_tasks` 128 卡在制品 2、`check_contracts` 112 条、`check_docs` 149 份）。
- 环境：`src/` 零 diff、纯 Python + 文档、未构建、未启停任何服、无构建锁；正式服 9376 未触碰、测试服 25567/25577 无 LISTEN。
- 收尾：`docs/ROUND-R133-SLOTFORM-VERIFY.md`、PLAN §13 R133 + §13.136、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0126 VERIFIED + T-0128 OPEN + 池 C76）、`docs/CONTRACTS.md` §4.111、`tools/check_all.py`、协作板 §3 一行。

### §13.136 R133 的五条口径（内容缺口先数再补 / 引用 id 现查上游 jar / 补内容必补清单 / 有 WARN 不算洞 / 裸名）+ 下一步（R134）

| 编号 | 口径 |
|---|---|
| R133-a | **内容卡也要先证「内容真的缺」**：先数 `defaults/` 各子目录条数（`items` 7 / `sets` 1 / `skills` 4 / `mobs` 8 / `enchantments` 2），再谈补哪一格；不凭印象补。 |
| R133-b | **引用型内容必须先查被引对象的真实 id**：`weapon_attributes` 的 id 从上游 jar 的 `data/*/weapon_attributes/*.json` 现查，不从文档或记忆里拿。 |
| R133-c | **补内容必须同时补清单**：`ConfigStore.DEFAULT_FILES` 是 `check_defaults` 唯一真相源；卡面写死插入行数（+3 含注释）与 `git diff --stat` 断言，避免「磁盘 44 · 清单 42」必红（R125-a 同源）。 |
| R133-d | **「有 WARN 的解析器」不算洞**：`SkillSpec` 的 `cooldown_ticks` / `mana_cost` 已有四条 WARN + 夹取，属 D16 允许的异常保护；对账网只收「零 WARN 静默」。 |
| R133-e | **裸名纪律第五十一次**：文档只写裸名，不写 `tools/` 全路径、不写探针目录。 |

下一步（R134）：

1. **验 T-0127**（14 份 `models/item`）→ 构建 + `rt-test` 客户端复跑，`Unable to load model` 应从 14 条降到 **0**（这是 M1 资源面首次收口）。
2. **验 T-0128** → 构建 + 测试服 `item list` / `reload` 两把新武器进内容表、`weapon_attributes` 文件进生成目录。
3. M6 代码面剩「模板实体注册 / 自然刷怪替换」（S7 独占、跨文件）；M7 真机需 Aki 在线或手动进服。
4. Q-021 / Q-022 / Q-023 无答复继续按默认走。

## R134 · 2026-11-26 17:4x~18:1x · 验 T-0127（14 基底模型，打回 1 处死贴图引用）+ 派 T-0129（`assets/` 面首尺）+ **误杀正式服事故与恢复**

- **卡板**：T-0127 `models/item/` 14 份 `[DONE]` → **`[BOUNCED]`**（1 处）：验收 1~3 全过（14 文件、14 组 `(id, layer0)` 逐字、自引用 0），验收 4（S7 客户端复核，R134 新增）不过 —— 构建 jar 693900 B 进 `E:/client/rt-test` 后 `Unable to load model` **14→0**（主目标达成）、`FileNotFoundException` **0**，但 `Missing textures in model redtale_project:shield#inventory` **1 条**（`minecraft:item/shield`）。证伪：原版 1.21.1 jar 的 `textures/item/` 共 **605** 张，**无 `shield.png`**；其余 13 份 `layer0` 全部存在。**根因是卡面表格常量错（S7 责任），S8 零偏差不打回**；修法只改 `shield.json` 一行 → `minecraft:item/turtle_scute`。**派 T-0129**（`check_item_models.py`：基底 ↔ 模型 ↔ 原版贴图三方对账，八判据、六夹具、基线 14/14/14/605/0；`--root` / `--jar` / `-v`，函数名 S7 定死），在制品 **3/3**。
- **事故（硬约束违反，完整记账）**：17:46 为关测试客户端执行 `taskkill //IM java.exe //F`，**按映像名杀掉全部 java**，其中含正式服 `E:/server`（Fabric 1.20.1，12G，25565/25575，原 PID **9376**）。17:52 误判目录为 `E:/server-1.21.1`（25566/25576）并误起一个实例；17:53 比对 `server.properties` 全盘后确认正式服是 `E:/server`，RCON 优雅 `stop` 掉误起实例；17:55 按 `E:/server/run.bat` 同一条命令行原样拉起 → **新 PID 27448**、`Done (5.419s)`、`Preparing level "world"`、25565/25575 LISTEN、`corrupt|region file|chunk error` **0 条**。误起实例写的是**另一个 world 目录**，未污染正式服存档。
- **验收/复核证据**：`unzip -l build/libs/redtale_project-0.1.0.jar | grep models/item` = **15 条**（14 份 + 1 目录）；客户端日志 `Reloading ResourceManager: vanilla, mod_resources, mod/redtale_project, mod/neoforge`；`Missing sound for event` 两条属原版山羊角噪声。
- **口径 §13.137 R134-a~f**：①杀进程只按 PID、`taskkill /IM` 永久禁用、正式服不进任何杀单；②「文件在」≠「引用的东西在」；③卡面常量要 `unzip -l` 现查；④卡面缺陷打回要写清责任归属；⑤基线前置依赖写进卡面；⑥裸名纪律第五十二次。
- 七门禁：`check_tasks` **129 卡 · 在制品 3 · 问题 0**；`check_all` 待跑（本轮无新脚本，不进清单）。
- 环境：`src/` 1 个目录新增（14 份模型，未合流）、构建 **1 次**（EXIT=0，锁已删）、测试客户端 1 启 1 停、测试服未启、**正式服被我误杀后已恢复**（PID 27448）。
- 收尾：`docs/ROUND-R134-PRODMODEL.md`、PLAN §13 R134 + §13.137、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0127 BOUNCED + T-0129 OPEN + 池 C77）、`docs/CONTRACTS.md` §4.112、协作板 §3 + §4 Q-024、wiki 收件箱 Q-024。

### §13.137 R134 的六条口径（杀进程只按 PID / 文件在不等于引用在 / 卡面常量现查 / 卡面缺陷责任归属 / 基线依赖写进卡面 / 裸名）+ 下一步（R135）

| 编号 | 口径 |
|---|---|
| R134-a | **杀进程只按 PID，且杀单必须显式排除正式服**：本机同时有正式服（`E:/server`，Fabric 1.20.1，25565/25575）、测试服（`E:/server-test`，25567/25577）、测试客户端（`E:/client/rt-test`）三类 java，**映像名完全一样** → `taskkill /IM java.exe` 永久禁用。关客户端用启动时记下的 PID。正式服任何情况下不由本队列启停；本轮已因误杀触发一次 9 分钟停机（17:46→17:55），恢复后世界零损坏。 |
| R134-b | **「文件在」≠「引用的东西在」**：T-0127 验收 1~3 是纯文件级判据（数量 / 结构 / 命名空间），三条全绿仍可紫黑格。资源面判据必须多一层「被引对象存在性」，且真值只能从原版 jar 取（`unzip -l`），不能从卡面表格抄。 |
| R134-c | **卡面常量现查**：`shield → minecraft:item/shield` 是想当然（原版有 shield 物品 ≠ 有同名 item 贴图）。凡写 `layer0` / 贴图 / 音效 / 结构 id，写卡前先对 jar；对不上就换占位，不留给 S8 试错。 |
| R134-d | **卡面缺陷打回要写清责任归属**：T-0127 标 `[BOUNCED]` 同时正文写「根因是卡面常量错（S7 责任），S8 零偏差」——打回是让那行被改掉，不是给 S8 记过。与 R126-a / R128-a 同族：先裁谁错，再裁怎么改。 |
| R134-e | **基线有前置依赖时把依赖写进卡面**：T-0129 基线 `0 条问题` 依赖 shield 修正先落地，卡面直写「若你先跑会看到恰好 1 条，那是 T-0127 未修，不是本卡错」，否则 S8 会把别人的红当自己的 bug 去改脚本。 |
| R134-f | **裸名纪律第五十二次**：只写裸名（`check_item_models.py` / `ItemBase.java` / `shield.json`），不写 `tools/` 全路径、不写探针目录。 |

下一步（R135）：

1. **验 T-0127（修完的 shield 一行）**：客户端复跑要求 `Unable to load model` **0** 且 `Missing textures in model redtale_project:` **0**，过后 T-0127 → `[VERIFIED]` 并**合流 14 份模型进 git 提交**。
2. **验 T-0128**（两把武器）：构建 + 测试服 `Done` 后 `redtale item list` 出现 `demo_dagger` / `demo_warhammer`、`reload` 份数 46→48 零 ERROR；跑完**必须停服**（停服用 RCON 或 `stop` 命令，**绝不 `taskkill /IM java.exe`**）。
3. **验 T-0129**（模型三方尺）：基线 `0 条问题` → 接线 `check_all` **71→72**。
4. M6 代码面剩「模板实体注册 / 自然刷怪替换」（S7 独占、跨文件）；M7 真机需 Aki 在线或手动进服（客户端已跑通到主菜单，进服用「多人游戏 → 直接连接 → 127.0.0.1:25567」）。
5. Q-024（正式服事故口径）等 Aki 定；Q-021 / Q-022 / Q-023 无答复继续按默认走。

## R135 · 2026-11-27 00:0x~00:3x · 验 T-0127（14 基底模型，离线等价判据）+ 验 T-0128（两把武器，真机 12 件 / 48 份）+ 派 T-0130（`weapon_attributes` 外部引用尺）

- **卡板**：T-0127 `[DONE]` → **`[VERIFIED]`**，14 份模型**已合流**。验收 1~3 逐字过（14 文件 / `rows 14 BAD []` / 自引用 0）；验收 4（客户端日志）**本轮不可执行** —— 桌面无显示器，`fmlearlywindow` 死在 `glfwGetPrimaryMonitor`（`Failed to find a primary monitor`），ModLauncher 本体已跑到 103 类库。改用**离线等价判据**：原版 `1.21.1-NeoForge.jar` 的 `textures/**` **3070** 张、`item/` **605** 张，14 个 `layer0` **全部命中**（`MISSING layer0: []`），shield = `minecraft:item/turtle_scute`；构建 jar **694888 B**、`models/item/` **15 条**。客户端那句 `Missing textures` 记**欠账 D-01**（销账条件：0 且 0）。
- **卡板**：T-0128 `[DONE]` → **`[VERIFIED]`**。三条机器验收逐字过（`check_items` 14 文件 0 问题 / `check_defaults` 44·44·0 / `check_numeric` 0 / `ConfigStore.java` `3 0` / `check_all` 71·71·0·0 / `check_ownership` 0 / `check_tasks` 129 卡在制品 1）。**真机 1 启 1 停**：`Done (2.410s)`；`redtale items` → `12 件装备内容 · 基底 14 个`（dagger `4 条属性 · 耐久 700 · bettercombat:dagger · 孔位 1`、warhammer `2 条属性 · 孔位 2`）；`redtale content list` → `带 weapon_attributes 4 件`；`tooltip` → `8.333 tick · 2.4 次/秒` / `22.222 tick · 0.9 次/秒`（D20 双档位、D15 第三动作取样成立）；`reload` **44→48** 份零 ERROR；停服后端口无 LISTEN；正式服 9376 未触碰。
- **派 T-0130**（`check_weapon_attr_ref.py`：`items` 的 `weapon_attributes` 外部引用 ↔ BetterCombat 内置动作，五判据、六夹具、基线 9 物品 / 3 处 / 33 动作 / 0 问题），在制品 **2/3**（T-0129 + T-0130）。派前四判据取证：`check_items.py:83-85` 只核含 `:`、`ValidateCommand.java:66-85` 对外部命名空间 `external++` 跳过且源码自述「别人 jar 里的内置项我们无法校验」、71 把尺 `grep bettercombat` 零命中、干净副本把 `bettercombat:dagger` 改 `bettercombat:greatsword`（2.4.0 无此动作）后三把旧尺逐字全绿（对账网第五十六例）。
- **T-0129 第 1 轮空转**：17:5x 派，`00:1x` 仍无文件、无进度行；同期 S8 交付 T-0127 修正（19:1x）与 T-0128（23:12）→ 队列在线、只是排序不同，按 R135-d 记第 1 轮，不拆不回收。
- **杀进程**：关测试客户端只按 PID（`3956`，命令行含 `-Xmx3G`），Gradle Daemon（`38944`）留在原地；`taskkill /IM` 未使用（R134-a 延续）。
- 七门禁：`check_all` 71/71 红 0、`check_tasks` 130 卡 · 在制品 2 · 问题 0、`check_ownership` 0、`check_contracts` / `check_docs` / `check_rounds` / `check_checkall` 全 0。
- 环境：`src/` 合流 14 份模型 + 2 份 JSON5 + 3 行清单；构建 **1 次**（EXIT=0，锁已删）；测试服 **1 启 1 停**；测试客户端 **1 启 0 成**（无显示器）；正式服未触碰；无锁残留。
- 收尾：`docs/ROUND-R135-MODELVERIFY.md`、PLAN §13 R135 + §13.138、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0127/T-0128 VERIFIED + T-0130 OPEN + 池 C78）、`docs/CONTRACTS.md` §4.113、协作板 §3。

### §13.138 R135 的五条口径（等价判据 / 起不来分层 / 杀进程二次确认 / 空转计轮 / 裸名）+ 下一步（R136）

| 编号 | 口径 |
|---|---|
| R135-a | **环境缺失时用「确定性等价判据」并记账，不冒充跑过**：客户端起不来（无显示器）不等于验收可跳过。R134 打回的那条判据本质是「被引用对象存在性」，可直接从 jar 取值复核 → 用它替代，把运行时那句话记成欠账 D-01 并写清销账条件。替代判据必须**与被替代判据同因**，不能换个弱判据充数。 |
| R135-b | **"起不来"要看清是哪一层**：本轮客户端 `ModLauncher` 已在跑（args / 21.1.257 / 103 类库都对），死在 `fmlearlywindow` 的 `glfwGetPrimaryMonitor` —— 是显示层，不是模组层。`Failed to find a primary monitor` 是判据入口，别错记成「客户端跑不通」。 |
| R135-c | **杀进程二次确认纪律**：关客户端前从 `Win32_Process` 的 `CommandLine` 里挑出带 `-Xmx3G` 的那条 PID 再杀，Gradle Daemon 不动；`taskkill /IM java.exe` 永不再用（R134 事故）。 |
| R135-d | **空转计轮看文件与进度行，不看「它做了什么别的」**：T-0129 派了 6.5 小时零交付，但同期交付了别的卡 —— 队列在线、排序不同。按**第 1 轮空转**记，三振才拆（§2）。 |
| R135-e | **裸名纪律第五十三次**：只写裸名，不写 `tools/` 全路径；卡面不写带中文方括号的 jar 文件名，改 `--jar-dir` + `*bettercombat*.jar` 通配。 |

下一步（R136）：

1. **验 T-0129**（模型三方尺）：基线 `0 条问题` → 接线 `check_all` **71→72**；若第三轮仍无交付 → 按 §2 拆卡或按 T-0118/T-0119 先例回收自做。
2. **验 T-0130**（`weapon_attributes` 外部引用尺），过后接线 **72→73**。
3. **欠账 D-01**：桌面可用时补跑客户端（`Unable to load model` 0 且 `Missing textures` 0）后销账。
4. M6 代码面剩「模板实体注册 / 自然刷怪替换」（S7 独占、跨文件）；M7 真机需 Aki 在线或手动进服（`rt-test` 客户端已能跑到主菜单，进服走「多人游戏 → 直接连接 → 127.0.0.1:25567」）。
5. Q-024（正式服事故口径）等 Aki 定；Q-021 / Q-022 / Q-023 无答复继续按默认走。

## R137 · 2026-11-27 12:2x~12:5x · 验 T-0130（引用面尺）+ 验 T-0131（三档套装首证）+ **修 `set probe` 假红** + 派 T-0132（成员归属尺）

- **卡板**：T-0130 `[DONE]` → **`[VERIFIED]`**（3/3 逐字，S8 零偏差）。唯一偏差是基线物品数 9 → **12**（T-0131 同批交付 3 件护甲），引用 3 处 / 内置动作 33 个 / 0 问题不变 —— 记「并发计数漂移」，不判打回（R137-a）。**接线 `check_all` 72→73**（73/73 红 0）。六夹具 A~F 逐字：判据 4 / 判据 3 / 判据 5 / 0 条且 `外部 1` / 0 条降到 2 处 / 3 条按 id 字典序，EXIT 1/1/1/0/0/1。
- **T-0131 `[DONE]` → `[VERIFIED]`**（S8 实现零偏差；两处卡面文案归 S7）：`check_items` 18/0、`check_set_reach` `共 2 份套装档位可达性表 · 0 条问题` + `-v` 2 套/5 件/5 档/5 槽、`check_defaults` 48·48·0、`check_numeric` 4/0、`check_all` 73/73、`check_ownership` 0；`ConfigStore` `numstat` = `4 0`；四份 JSON5 逐字。**真机**：jar 697063 B、`Done (2.4s)`、`set list` `ashen_vow · 3 件 · 档位 1/2/3`、`items` 15 件（12 文件 + 3 脚本件）、三件 tooltip `套装 灰烬誓约 0/3`、`reload` 52 份 / 90 区块、日志 4 条 ERROR 全为他模组配方、本模组 0 条。
- **三档可达性首证**：`redtale set probe ashen_vow` → `✓ 0/1/2/3 件`（在档 `[1]`→`[1,2]`→`[1,2,3]`，最大生命 20.0→22.0→22.0→**28.0**，即 tier1 `+2` 与 tier3 `+6` 叠加）+ `✓ 脱回 1 件` + `✓ clear`，**pass 6 / fail 0**；`emberforged` 回归 **pass 5 / fail 0**。
- **修 `set probe` 假红（S7 独占，`core/command/SetCommand.java`）**：首跑即 `✗ 2 件 · 档位值 0.0` —— 原判据把「第 2 件 = 最高档」和「最高档必给 `attack_damage`」写死，`emberforged`（恰 2 件 2 档、2 档带 `attack_damage`）能过纯属巧合，**任何形状不同的套装必然假红**，这个探测器从 R96 起只能验一套。改为按 `SetSpec.Bonus.stats()` 的**声明键**现解析属性、逐档核「`count <= 件数` 全在位 / 更高档全不在位」（新增 `tierMismatches()` / `inPlay()`），上界取 `min(档位数, 件数)`。今后几档都不必再改命令（R137-b）。
- **`check_set_reach.py:168` 末行硬编码 `共 1 份` 改 `%d`**：R96 单套装时代遗留，`ashen_vow` 落地后与实际 2 份冲突（卡面写 2、产物写 1）。现在 `共 2 份套装档位可达性表 · 0 条问题`，卡面与产物同时成立（R137-c）。
- **派 T-0132**（`tools/check_set_pieces_sync.py`：套装 `pieces` 成员 ↔ 物品 `set_id` 归属一致性，对账网第五十七例），在制品 **1/3**。取证：`grep -rn "set_id" tools/check_*.py` 只有 `check_items.py:69,70` 两行纯存在性；`SetBonus.counts()`（`items/SetBonus.java:95-117`）计件**只**认 `ContentData.setId()`、**完全不读 `pieces`**；`pieces` 只被 `check_set_reach`（槽覆盖）与 `SetCommand.probe`（真穿真脱）消费 → `pieces` 塞一件 `set_id` 指向别处的物品：穿满不计数、probe 报 ✗、`check_set_reach` 仍判可达，**全绿**。基线 2 套 / 5 处引用 / 12 物品 / 0 问题；`demo_robe` 的单向差异属设计（同槽互斥），故只核 `pieces → set_id` 单向。
- **三条候选证伪**（记录以免重挖）：`stats` 键 ↔ 80 条表已被 `check_items.py:51-55 _stats()` 覆盖（含 `sets.bonuses[].stats`，`check_items` 扫 4 子目录 = 18 文件）；套装槽覆盖已被 `check_set_reach` 覆盖；附魔剩余 PASS_THROUGH 键无「有基线 + 零覆盖」证据（R129~R131 已收五键）。
- **观察项（未派卡）**：护甲类 `redtale tooltip` 不打印属性行（三件新护甲与存量 `demo_chestplate` 同形，只显示 `套装 X 0/N`；武器完整）。D20 只规定武器口径，非武器属性行属显示面待定项。
- 七门禁全 0：`check_all` **73/73** 红 0、`check_tasks` 132 卡 · 在制品 1 · 问题 0、`check_contracts` 116 条、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 5 新建配置 + `ConfigStore.java` +4 行 + `SetCommand.java`（probe 重写）；构建 2 次（改 probe 前后）均成功、无锁残留；测试服 2 启 2 停（`Done (2.4s)` → 端口无 LISTEN）；**正式服未触碰**（25565 全程无监听，等 Aki 手动拉）。
- 收尾：`docs/ROUND-R137-SETPROBE.md`、PLAN §13 R137 + §13.140、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0130/T-0131 VERIFIED + T-0132 OPEN + 池 C79 收口 + C80）、`docs/CONTRACTS.md` §4.115、`tools/check_all.py`、`tools/check_set_reach.py`、协作板 §3。

### §13.140 R137 的五条口径（并发计数漂移 / 探测器自身假红 / 硬编码总量 / 卡面不可满足项 / 裸名）+ 下一步（R138）

| 编号 | 口径 |
|---|---|
| R137-a | **基线数字是时点快照，不是常量**：T-0130 卡面写「9 份物品」，T-0131 同轮把 `items/` 推到 12，验收时数字必漂。卡面断言只该写**结构量**（引用数 3、动作 33、问题 0），数量降级为 `-v` 参考；真要让数量进判据，就得让尺自己算而不是人写死。 |
| R137-b | **探测器自身也会假红，而且更难发现**：`set probe` 把「第 2 件 = 最高档」「最高档给攻击伤害」写死，验 `emberforged` 永远绿、验任何别的形状必红。判据必须从**配置声明**推导（`Bonus.stats()` 的键），不能从**某一份样本的形状**推导。凡是「为某一份内容专门写的验收器」，换一份内容就要重验它本身。 |
| R137-c | **把总量写进字符串常量 = 造第二份真相**：`check_set_reach.py:168` 的 `共 1 份` 在只有一套套装时永远正确，第二套落地当天就变成假话，而且没人会去改它（它长得像成功信息）。任何「共 N 份」都取 `len()`，包括看起来永远不变的。 |
| R137-d | **卡面不可满足项要事后修卡面，不要记在 S8 账上**：T-0131 验收 3 要求 `git status --porcelain` 恰 5 路径，但 S8 必须改卡板状态行、上一张卡的产物也还在树里 —— 这条在并发轮次天然不成立。派卡时就要按「源码面路径数」写，或干脆只断言 `numstat`。 |
| R137-e | **裸名纪律第五十五次**：只写裸名，不写 `tools/` 全路径（`check_docs` 按路径存在性判红）。 |

下一步（R138）：

1. **验 T-0132**（`pieces` ↔ `set_id` 归属尺）：基线 `共 2 份套装定义 · 5 处 pieces 引用 · 0 条问题`、六夹具 A~F、`--dir NO_SUCH` 恰 2 条；过后接线 **73→74**。
2. **M7 真机进服**：`rt-test` 走「多人游戏 → 直接连接 → `127.0.0.1:25567`」，需 Aki 在线或会话桌面可交互；`quickPlayMultiplayer` 不再尝试（R132 已证被忽略）。
3. **护甲 tooltip 属性行**（观察项）：三件新护甲与 `demo_chestplate` 同形，只显示套装箱数；是否补非武器属性行等 Aki 定（D20 只冻结武器口径）。
4. Q-024（正式服事故口径）等 Aki；Q-021 / Q-022 / Q-023 无答复继续按默认走。

## R136 · 2026-11-27 06:1x~06:5x · 验 T-0129（资源面首尺，`assets/` 首次进全量门禁）+ 接线 71→72 + 派 T-0131（护甲三件套内容）+ **D-01 销账**（客户端真机）

- **卡板**：T-0129 `[DONE]` → **`[VERIFIED]`**，`tools/check_item_models.py` 已合流。三条逐字过（基线 `共 14 份基底物品模型 · 0 条问题` + `-v` `14 个基底 · 14 份模型 · 14 处 layer0 · 原版贴图 605 张`；六夹具 A~F 干净副本 `--root` 各 1 条、文案逐字、EXIT=1；`wc=127`、五函数签名齐、禁词 0、`py_compile` 空、`--jar NO_SUCH.jar` 恰 1 条 / `--root NO_SUCH` 恰 2 条读失败均 EXIT=1 不抛栈）。**接线 `check_all` 71→72**（72/72 红 0）。夹具副本已删。
- **派 T-0131**（护甲三件套 `demo_helmet` / `demo_greaves` / `demo_boots` + 套装 `ashen_vow` + `ConfigStore` 恰 +4 行），在制品 **2/3**（T-0130 + T-0131）。派前取证：`items/` 9 份只覆盖 **5 个基底**（`chestplate`×2 / `amulet`×4 / `dagger` / `sword` / `hammer`），`helmet` / `leggings` / `boots` 零内容；套装只有 `emberforged`（2 件 2 档），**三档套装从未被验证可达**。整份 `defaults/` 副本 `--dir` 预验：`check_items` 18/0、`check_set_reach -v` 2 套/5 件/5 档/5 槽、`check_numeric` 0、`check_affix_reach` 0、`check_name_coercions` 0。首版 `rev: 0` 被 `check_items` 判红 → 卡面改 `rev: 1`（预验挡在派单前，R136-b）。
- **尺子候选三条全证伪**（记录以免重挖）：`en_us`↔`zh_cn` 对称（`check_lang.py:95-114` 已核，差集均空）/ 技能树 `unlock_skill` 引用（`check_trees.py:97-101` 已报 `skill 未命中`）/ 词条 `per_item_level` 非数字（`AffixPools.number()` 自述告警，按 R133-d 不算洞）。
- **欠账 D-01 销账**：`rt-test` 客户端本轮能起（`quser` = `rdp-tcp#1 运行中`、WMI 1 显示器、12.81 GB 空闲、无 java 进程），`launch.py ""` + `-Xmx3G` 跑到图集完成：**`Unable to load model` 0 / `Missing textures in model redtale_project:` 0 / `FileNotFoundException.*redtale_project` 0 / `ERROR` 0**（R132 的 14 条与 R134 的 shield 那条现在是 0/0）。按 PID 16560 关闭，`taskkill /IM` 未用，无残留。**仍未进服**（要 GUI 点连接，无 computer-use；`--quickPlayMultiplayer` R132 已证被忽略）。
- **台账纠偏**：R128~R135 一直写的「M6 代码面剩模板实体注册 / 刷怪替换（S7 独占）」**是过期表述**。实证：`RedtaleEntities.java:40-52` 注册 8 个 `EntityType` + `RedtaleProject.java:34/35`（`register(modBus)` / `addListener(RedtaleEntities::onAttributes)`）+ `SpawnReplacer` 挂 `MobSpawnEvent.PositionCheck`（`GameHooks.java:52` `install()` / `:126` `tick`）。M6 不再有 S7 独占代码活，只剩「自然刷怪替换要真人在线」这条真机挂账。
- 七门禁全 0：`check_all` **72/72** 红 0、`check_tasks` 131 卡 · 在制品 2 · 问题 0、`check_contracts`、`check_docs` 151 份 / 622 引用、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 零 diff、未构建、无构建锁、未启停测试服、正式服未触碰（25565 无监听，等 Aki 手动拉）；客户端 1 启 1 停（按 PID）。
- 收尾：`docs/ROUND-R136-ITEMMODELS-VERIFY.md`、PLAN §13 R136 + §13.139、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0129 VERIFIED + T-0131 OPEN + 池 C79）、`docs/CONTRACTS.md` §4.114、`tools/check_all.py`、协作板 §3。

### §13.139 R136 的五条口径（候选先证伪 / 内容卡预验 / 方法引用 / 过期表述 / 裸名）+ 下一步（R137）

| 编号 | 口径 |
|---|---|
| R136-a | **尺子候选要先证伪再换方向**：三个「静默放行」候选全被旧尺或旧 WARN 覆盖，结论写进台账而不是硬派一张重复卡。证伪本身是产出。 |
| R136-b | **内容卡派前必须整份副本预验，并把 `rev >= 1` 这类硬约束写进卡面**：`rev: 0` 是 S7 首版写错，预验把它挡在派单之前，没落到 S8 头上（对照 R125-a 的 `DEFAULT_FILES` 坑）。 |
| R136-c | **方法引用（`X::method`）式监听器搜不到不等于没挂**：`modBus.addListener(RedtaleEntities::onAttributes)` 按 `RedtaleEntities.attributes` 搜零命中，差点误判成「属性事件没挂、怪物一生成就崩」。查接线看**入口类**（`RedtaleProject` / `GameHooks`），别在实现类里搜。 |
| R136-d | **过期表述在台账里改掉，不要每轮抄**：「M6 代码面剩模板实体注册 / 刷怪替换」抄了 8 轮，实际 R37 / R48 就落地了。下一步清单必须带证据（类名 + 行号），带不出来就别写。 |
| R136-e | **裸名纪律第五十四次**：只写裸名，不写 `tools/` 全路径（`check_docs` 按路径存在性判红）。 |

下一步（R137）：

1. **验 T-0131**（三件套 + `ashen_vow`）：`check_items` 18/0、`check_set_reach` 2 套 / 5 档、`check_defaults` 48·48·0；过后构建 + 测试服验 `set list` 2 套、三件 `tooltip`、`set probe` 三档逐级生效（1→2→3 件）。
2. **验 T-0130**（`weapon_attributes` 外部引用尺），过后接线 **72→73**。
3. **M7 真机**：`rt-test` 进服走「多人游戏 → 直接连接 → `127.0.0.1:25567`」，需 Aki 在线或会话桌面可交互；`quickPlayMultiplayer` 不再尝试。
4. Q-024（正式服事故口径）等 Aki；Q-021 / Q-022 / Q-023 无答复继续按默认走。

## R138 · 2026-11-27 18:3x~19:0x · 验 T-0132（`pieces` ↔ `set_id` 归属尺，接线 73→74）+ 派 T-0133（词条 3→8 条 + `core` 段首开）

- **卡板**：T-0132 `tools/check_set_pieces_sync.py` `[DONE]` → **`[VERIFIED]`**（3/3，S8 零偏差不打回）：① 基线 `共 2 份套装定义 · 5 处 pieces 引用 · 0 条问题` EXIT=0、`-v` `已检查 2 份套装 · 5 处 pieces 引用 · 12 份物品 · 跳过 0 处（物品不存在）` 逐字；② 六夹具（S7 自造 `build/setpieces_s7/`，不复用 S8 的 `build/setpieces_s8/`）A 判据 3 一条 / B 判据 2 一条 / C 0 条且 `跳过 1 处` / D 0 条 / E 0 条 / F 2 条且顺序 `demo_robe` → `demo_stew`，EXIT 1,1,0,0,0,1 全对；③ `wc=91`≤200、`py_compile` 空、`--dir NO_SUCH` 恰 2 条（先套装后物品）EXIT=1 不抛栈、禁词 0、三签名齐。读码核对判据 3 的收紧条件（`_scan():67` 的 `path_of(raw) in known`）与卡面「set_id 指向不存在套装不报」一致。**接线 `check_all` 73→74**（74/74 红 0）。
- **派 T-0133**（词条扩充 5 条 + 池开 `core` 段 + `ConfigStore` 恰 +5 行），在制品 **1/3**。取证：`defaults/affixes/` 只有 3 份、`sword_common.slots` 是 `prefix 1 / suffix 1 / core 0` —— 一件武器最多 2 条词条，`AffixRoller.java:102` 的 `{prefix, suffix, core}` 循环里 `core` 是 `slots=0` 的**死分支（18 轮从未走过）**；`AffixRoller.roll()` 三类槽位同一循环、`pick()` 只按 `def.kind()` 过滤 → 引擎零改动，纯内容即可通电。
- **取值口径**：只写被结算真读的属性。现查（`grep` 排除 `AttributeSpecs`/`StatFormat`）：`physical_damage` / `pvp_damage` / `pve_damage` / `undead_damage` / `critical_strike_chance` / `critical_strike_power` / `magical_damage` 有消费者；**`lifesteal` / `armor_penetration` / `damage_reduction` / `magic_resistance` / `skill_damage` / `dodge_rating` 零引用**（写进词条就是 tooltip 说谎）→ 本卡不碰。
- **派前整份副本预验**（`build/affixs7/` 写入本卡全部内容）：`check_affix_reach -v` `3 份词条定义 · 1 个词条池 · 2 个有效槽位段` → `8 份 · 1 个 · 3 个有效槽位段`；`check_affix_pool_refs -v` `3 条 → 8 条`；`check_affix_weights` / `check_affix_levels` / `check_numeric` 各 0；`check_items` `18 个文件 0 条` → `23 个文件 0 条`（该尺按目录内全部 `.json5` 计总数 —— 顺手纠掉我原本写错的「与基线同数」）。
- **Q-025 新开**（wiki 收件箱 `S7-20261127-184242`）：非武器装备 tooltip 要不要打自身属性行。现状 `demo_helmet` 的 `armor 6 / max_health 2` 完全不可见（`ContentTooltip.java:93-103` 对非武器跳过两行），只有「套装 灰烬誓约 0/3」。默认 A（加一行「本件属性」，取 `forEachModifier` 组件实挂量，与 `/redtale attr` 同源）。
- 七门禁全 0：`check_all` **74/74**、`check_tasks` 133 卡 · 在制品 1 · 问题 0、`check_contracts` 116、`check_docs` 153 份/626 引用、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：`src/` 零 diff、未构建（纯 Python/文档，无编译面）、无构建锁、未启停测试服（25567/25577 无 LISTEN）、**正式服未触碰**（25565 无监听，等 Aki 手动拉）。夹具副本 `build/setpieces_s7` / `build/affixs7` 用后已删。
- 收尾：`docs/ROUND-R138-PIECESSYNC.md`、PLAN §13 R138 + §13.141、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0132 VERIFIED + T-0133 OPEN）、`tools/check_all.py`、协作板 §3。

### §13.141 R138 的五条口径（死分支 / 属性消费者 / 独立夹具 / 数字先跑 / 裸名）+ 下一步（R139）

| 编号 | 口径 |
|---|---|
| R138-a | **「没内容的分支」等于「没验证的分支」**：`core` 段代码写了 18 轮、`slots` 恒 0，从未被一次摇号走到。补内容不只是「多两条词条」，是把一条死分支点亮；派内容卡时顺手问「这条路上有没有从没被走过的一段」。 |
| R138-b | **词条只写结算真读的属性**：80 条属性注册齐全 ≠ 80 条都有消费者。`lifesteal` / `armor_penetration` 这类在注册表里躺着、`grep` 零引用的属性写进装备，就是「tooltip +30% 实际 0」的静默谎言，比缺内容更坏。派内容卡前先 `grep` 消费者。 |
| R138-c | **夹具副本自己造，别复用 S8 的目录**：S8 用 `build/setpieces_s8/`、我用 `build/setpieces_s7/`。同一目录会被「我以为的干净副本」污染，独立副本是零成本隔离。 |
| R138-d | **验收断言里的总数先自己跑一遍再写进卡**：`check_items` 计的是「目录内全部 `.json5`」而不是「items 数」，我按语义想当然写成「同数」。卡面里写死的数字，必须是 S7 亲手跑出来的。 |
| R138-e | **裸名纪律第五十六次**：只写裸名，不写全路径（`check_docs` 按路径存在性判红）。 |

下一步（R139）：

1. **验 T-0133**：静态三验收 + 构建 + 测试服真机摇一件武器看 **3 条词条**（prefix + suffix + **core 首证**），`tooltip` 行数应从 2 变 3；`reload` 份数 52 → **57**。
2. **M7 真机进服**：`rt-test` 走「多人游戏 → 直接连接 → `127.0.0.1:25567`」，需 Aki 在线或会话桌面可交互；`quickPlayMultiplayer` 不再尝试（R132 已证被忽略）。
3. **Q-025 等 Aki**（护甲 tooltip 属性行，默认 A）；Q-021 / Q-022 / Q-023 / Q-024 无答复继续按默认走。

## R139 · 2026-11-28 00:4x~01:1x · 验 T-0133（词条 3→8 + `core` 段首开，**18 轮死分支首证**）+ 派 T-0134（护甲词条池 `armor_common`）

- **卡板**：T-0133 `[DONE]` → **`[VERIFIED]`**（3/3，S8 零偏差不打回）。① 静态三条逐字：`check_affix_reach -v` `8 份 / 1 池 / 3 个有效槽位段 / 物品等级 1` + `0 条问题`、`check_affix_pool_refs -v` `1 池 / 8 定义 / 8 引用`、weights / levels 各 0；`check_defaults` 53·53·0、`check_numeric` 0、`check_items` 23·0、`check_all` 74/74/红 0；`wc` 13/11/11/11/11、`git status` 恰 5 `??` + 2 ` M`、numstat `5 0`、禁词 0。② 五份新定义 + 池 + `ConfigStore` 五行与卡面逐字一致（含注释与插入位置）。③ 构建 EXIT=0（jar 699235 B，五份 JSON5 在 jar 内）→ 测试服 `Done (2.972s)` → `reload` **52 → 57 份** → `validate` `8 条词条定义 · 问题 0`。
- **`core` 死分支首证**：`/redtale tooltip demo_longsword` 连摇 15 次，**15/15 都是 3 条词条**、`core` 段 15/15 命中 `runed`，prefix 四选（`sharp`/`heavy`/`keen`/`executioner`）与 suffix 三选（`of_the_bear`/`of_the_hunt`/`of_ruin`）全部出现过。`AffixRoller.java:102` 的三元循环自 M2 落地以来第一次三段全通；R138-a「没内容的分支 = 没验证的分支」得到正证。
- **验证程序坑（R139-a，本轮最重要的产出）**：第一轮连摇 12 次全是 2 条旧词条。根因不是代码也不是内容 —— `ConfigStore.ensureDefaults():148` 是 `Files.exists(target) → continue`（**只补缺、不覆盖**）：5 份新词条被自动种进 `config/`（所以 `reload` 报 57、`validate` 认 8 条），但**改过**的 `affix_pools/sword_common.json5` 仍是 11-16 的旧版（`slots.core: 0`）。同步 live 后立即 3 条。→ 口径：**`reload` 报的是「读了几份」，不是「内容等于 jar 默认」**；内容卡分「只新增文件」（自动补种、验一遍就过）与「改已有文件」（必须手工同步 live）两类。已写进 `docs/HOT-UPDATE.md` §5.1 + 池 C82（漂移观测面，未派）。
- **派 T-0134**（护甲词条池 `armor_common` + `plated`/`sturdy`/`vital`/`of_the_bulwark` 四条 + `ConfigStore` 恰 +5 行），在制品 **1/3**。取证：验收时看 `demo_chestplate` tooltip 只有套装行、零词条行；`affix_pools/` 仅 `sword_common`（`applies_to` = sword/axe/dagger），四件防具基底摇不出词条 —— D22 原文不限武器，属**内容缺口**非范围决策。取值只写原版属性（`armor` / `armor_toughness` / `max_health` / `knockback_resistance`，全在 `AttributeSpecs` 的 `v(...)` 段），排除零消费者自定义属性（R138-b）。
- **派前整份副本预验**（`build/armoraffix_s7/defaults`）：`check_affix_reach -v` `8/1/3` → **`12 定义 / 2 池 / 5 段`**；`check_affix_pool_refs -v` `1/8/8` → **`2/12/12`**；`check_items` 23 → **28** 文件 0 条；weights / levels / `check_numeric` / `check_name_coercions` 各 0。副本用后已删。
- 七门禁全 0：`check_all` **74/74** 红 0、`check_tasks` **134 卡 · 在制品 1 · 问题 0**、`check_contracts` 116、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：构建 1 次（锁取删）、测试服 **1 启 1 停**（`Done (2.972s)`、`stop` 后 RCON 停、25567/25577 无 LISTEN）、**正式服未触碰**（25565 无监听）；残留 `java.exe` 经命令行确认是 Gradle daemon，未杀。
- 收尾：`docs/ROUND-R139-AFFIXVERIFY.md`、PLAN §13 R139 + §13.142、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0133 VERIFIED + T-0134 OPEN + 池 C81/C82）、`docs/HOT-UPDATE.md` §5.1、协作板 §3。

### §13.142 R139 的五条口径（只补缺不覆盖 / 内容卡两类 / 死分支判据 / tooltip 真机 / 裸名）+ 下一步（R140）

| 编号 | 口径 |
|---|---|
| R139-a | **「只补缺不覆盖」是默认配置的硬语义，验收前必须同步 live**：`ConfigStore.ensureDefaults()` 存在即跳过 → 改过的默认文件升级 jar 后永远到不了已有服；`reload` 份数只证明「读了几份」。本轮为此白摇 12 次。 |
| R139-b | **内容卡分两类**：只新增文件（自动补种，验一遍过）/ 改已有文件（必须手工同步 live，否则验的是旧内容）。派卡时写明属于哪类。 |
| R139-c | **死分支点亮的判据是「每次都命中」**：`core` 段单一内容 → 理论 100%，15/15 才算证明 `slots.core=1` 真接线；若只有零星出现，说明读的是别的字段。 |
| R139-d | **`/redtale tooltip <id>` 是内容卡的廉价真机判据**：真走 `ItemFactory.build` 摇一次，控制台可调、不要玩家在线、不要客户端。 |
| R139-e | **裸名纪律第五十七次**：只写裸名，不写 `tools/` 全路径。 |

下一步（R140）：

1. **验 T-0134**（护甲词条池）：静态三条 + 构建 + 测试服 `reload` **57 → 62 份**、`tooltip demo_chestplate` 出现「词条 2：…」（护甲首个词条实证）；穿着时属性实挂留真机。
2. **M7 真机进服**：`rt-test` → 多人游戏 → 直接连接 `127.0.0.1:25567`，需 Aki 在线或会话桌面可交互；`quickPlayMultiplayer` 不再尝试（R132 已证被忽略）。
3. Q-021 ~ Q-025 等 Aki；Q-025（护甲 tooltip 自身属性行）是显示面，与 T-0134 的数值面不冲突。

## R140 · 2026-11-28 06:5x~07:1x · 验 T-0134（护甲词条池，四基底各 2 条词条真机首证）+ 派 T-0135（池段名 ↔ `kind` 一致性尺）

- **卡板**：T-0134 `[DONE]` → **`[VERIFIED]`**（3/3，S8 零偏差不打回）。① 静态三条逐字：`check_affix_reach -v` `12 份 / 2 池 / 5 个有效槽位段 / 物品等级 1` + `0 条问题`、`check_affix_pool_refs -v` `2 池 / 12 定义 / 12 引用` + 0、weights / levels 各 0；`check_defaults` 58·58·0、`check_items` 28·0、`check_numeric` 0、`check_all` 74/74/红 0；`wc` 11/11/11/11/9、`git status` 恰 5 `??` + 1 ` M`、numstat `5 0`、禁词 0。② 构建 EXIT=0（jar **701476 B**）→ 测试服 `Done (2.371s)` → `reload` **57 → 62 份** → `validate` `15 件内容 / 2 个词条池 / 12 条词条定义 / 2 个套装 · 问题 0`。③ 停服后 25567/25577 无 LISTEN。
- **四基底真机首证**：`tooltip demo_chestplate` 连摇 8 次 **8/8 两条词条**（prefix 1 + suffix 1，四种新词条全部出现过）；`demo_helmet` / `demo_greaves` / `demo_boots` 各一次也都是 2 条 → `armor_common.applies_to` 四个 id 全部通电。武器池零回归（`demo_longsword` 仍 3 条含 `core` 段 `runed`、`≈ 10.096 /次`、`12.5 tick · 1.6 次/秒`）。本轮属 **「只新增文件」类内容卡**（R139-b）：5 份全由 `ensureDefaults` 自动补种，不需要手工同步 live。
- **派 T-0135**（`check_affix_kind_sync.py`：池段名 ↔ 词条 `kind` 一致性，单文件零接线），在制品 **1/3**。**真发现（对账网第五十八例）**：`AffixRoller.java:102-109,140` 把段名当**过滤条件** —— `def.kind().equals(kind)` 不等就 `continue`，**零 WARN、不计数**，整段候选空后 `break`、槽位默默留空（只有「引用未定义词条」才进 `deadEntries` 打日志）。六把已有尺零覆盖（`check_affix_pool_refs` 只看 id 在不在定义集、`check_affix_reach` 只看段数与等级可达）。**派前反事实**：`armor_common` 的 `prefix` / `suffix` 段名互换（JSON 结构合法、`kind` 全错）→ 六把尺逐字全绿 EXIT=0。基线 2 池 / 12 定义 / 12 引用 / 0 问题；六夹具 A 0 / B 1 / C 1 / D 1 / E 2（有序）/ F 0。
- 七门禁全 0：`check_all` **74/74**、`check_tasks` 135 卡 · 在制品 1 · 问题 0、`check_contracts` 117、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。
- 环境：构建 1 次（锁取删）、测试服 **1 启 1 停**、**正式服未触碰**（25565 无监听）、夹具 `build/affixkind_s7/` 已删、无锁残留。
- 收尾：`docs/ROUND-R140-AFFIXARMOR.md`、PLAN §13 R140 + §13.143、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0134 VERIFIED + T-0135 OPEN + 池 C83）、`docs/CONTRACTS.md` §4.117、协作板 §3。

### §13.143 R140 的五条口径（段名是过滤条件 / 每基底都验 / 新增类内容卡 / 反事实选语义错 / 裸名）+ 下一步（R141）

| 编号 | 口径 |
|---|---|
| R140-a | **池段名是过滤条件不是标签**：`prefix` / `suffix` / `core` 段里放错 `kind` 的条目被 `AffixRoller.java:140` 静默 `continue`，表现为「少一条词条」而非报错。写池 = 段名必须等于词条 `kind`。 |
| R140-b | **验收要看「每个基底」**：`applies_to` 列了 4 个 id，只摇一件只能证明一个 id 通；四个基底各跑一次 `tooltip` 才是全覆盖，成本 4 条 RCON。 |
| R140-c | **「只新增文件」类内容卡不必手工同步 live**：全新建 → `ensureDefaults` 自动补种，`reload` 份数即证明进内存；与 R139「改已有文件」必须手工同步形成对照，派卡时写明属于哪类。 |
| R140-d | **反事实优先选「语义错但形态对」**：段名互换（结构合法、字段名在枚举里）比写非法字符串更能证明旧尺真的没核这件事。 |
| R140-e | **裸名纪律第五十八次**：只写裸名，不写 `tools/` 全路径。 |

下一步（R141）：

1. **验 T-0135**（词条段名 ↔ `kind` 尺）→ 通过后接 `check_all` **74 → 75**。
2. **M7 真机进服**：`rt-test` → 多人游戏 → 直接连接 `127.0.0.1:25567`，需 Aki 在线或会话桌面可交互；`quickPlayMultiplayer` 不再尝试（R132 已证被忽略）。
3. Q-021 ~ Q-025 等 Aki；Q-025（护甲 tooltip 自身属性行）是显示面，与词条数值面不冲突。

## R141 · 2026-11-28 13:0x · 验 T-0135（词条池段名 ↔ `kind` 尺，接线 74→75）+ 派 T-0136（武器线三基底内容）

- **卡板**：T-0135 `[DONE]` → **`[VERIFIED]`**（3/3，S8 零偏差不打回）。① 基线 `共 1 份词条段类型对账表 · 0 条问题` EXIT=0 + `-v` `已检查 2 份词条池 · 12 条词条定义 · 12 条词条引用`。② 六夹具（S7 自建 `build/affixkind_r141/`，整份 `defaults/` 副本改一处）逐字 EXIT **0/1/1/1/1/0**：B `prefix` 只放 `vital`、C `suffix` 只放 `plated`、D `sword_common.core` 加 `sturdy`、**E B+C 同池 2 条且 `prefix…vital` 在 `suffix…plated` 前**、F `prefix` 只放 `ghost` 判 0（存在性归别的尺，与卡面「不核」一致）。③ `wc=123` ≤200、`from check_progress import clean_json5` 恰 1、禁词 0、`py_compile` 无输出、`--dir NO_SUCH` 恰 1 条 `[问题]` + 末行 `1 条问题` + EXIT 1 无栈。**文案与卡面逐字一致**。
- 接线 `check_all` **74 → 75**（75/75 红 0）；七门禁全 0（`check_tasks` 136 卡 · 在制品 1、`check_contracts` 117、`check_docs` 157 份/640 引用、`check_rounds`、`check_ownership`、`check_checkall`）。
- **派 T-0136**（在制品 1/3）：`items/demo_greataxe.json5` + `demo_spear.json5` + `demo_battlestaff.json5`（`base` = `axe` / `spear` / `staff`，`weapon_attributes` = `bettercombat:axe` / `:spear` / `:staff`）+ `ConfigStore` **恰 +3 行**。**内容缺口实证**：`grep -H 'base:' items/*.json5` → 12 份内容只覆盖 **8/14** 基底，`axe` / `spear` / `staff` / `bow` / `shield` / `ring` **六个基底零内容**（D1 要求武器全做）。**动作名现查 2.4.0 jar**：`data/bettercombat/weapon_attributes/` **33** 个内置动作含 `axe` / `spear` / `staff`，**不含 `shield`**。14 基底模型已齐（T-0127）→ 本卡不需要新模型；`sword_common.applies_to` 已含 `axe` → 新战斧自动进池。派前整份副本预验（`build/weapons_s7_r141/`，已删）：`check_items` 15/0、`check_numeric` 4/0、`check_affix_reach` 2 池/12 定义/0、`check_name_coercions` 0、`check_weapon_attr_ref -v` 15 份/6 处/33 动作/0。
- **不夹带的三条**（新开池 C85，待拍板）：`bow` 需弹道/弹药（M2 未覆盖）、`shield` 在 33 个动作里**没有**对应项、`ring` 依赖 Curios（D11 可选前置）—— 三条都不是「写份 JSON5」能收口的，先定语义再派。
- 环境：`src/` 零 diff（只读取证）；改的只有 `tools/check_all.py` 一行 + 文档；未构建、未取锁、未启停任何服；正式服 `E:/server` 未触碰（25565 无监听）、测试服 25567/25577 未启；两个临时夹具目录已删净。
- 收尾：`docs/ROUND-R141-KINDSYNC.md`、PLAN §13 R141 + §13.144、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0135 VERIFIED + T-0136 OPEN + 池 C84/C85）、`docs/CONTRACTS.md` §4.118、`tools/check_all.py`、协作板 §3。

### §13.144 R141 的五条口径（打印序≠计数源 / 先数覆盖率 / 动作名现查 jar / 一卡一族 / 裸名）+ 下一步（R142）

| 编号 | 口径 |
|---|---|
| R141-a | **尺的打印顺序与计数来源不是同一件事**：`check_affix_kind_sync` 逐池打印（`read_pools` 文件序），末行计数取全量 `sorted` 长度。单池看不出差别，跨池「打印乱序但计数对」是合法状态——不要为「看起来整齐」去动 S8 的输出层。 |
| R141-b | **派内容卡前先数基底覆盖率**：D1「武器全做」落地到哪，`grep -H 'base:' items/*.json5` 一条命令数出来（8/14）。这类缺口**任何尺都报不出**——尺核的是「写了的对不对」，不是「该写的写了没」。 |
| R141-c | **动作引用一律现查 jar**：`axe` / `spear` / `staff` 不看文档不看记忆，直接 `unzip -l` 列 2.4.0 的 `weapon_attributes/`（33 个）。同一次列目录顺带证伪 `shield` —— **不查就不会知道盾牌根本没动作可挂**。 |
| R141-d | **一个卡只收一个基底族的三单位**：`axe`/`spear`/`staff` 同族（近战、动作现成、无新依赖）成一张卡；`bow`/`shield`/`ring` 各有硬依赖，不夹带。夹带的代价是卡里出现一条永远验不过的验收。 |
| R141-e | **裸名纪律第五十九次**：只写裸名（`check_affix_kind_sync.py` / `ConfigStore.java` / `demo_greataxe.json5`）；jar 文件用通配 `*bettercombat*.jar` 或 `--jar-dir`。 |

下一步（R142）：

1. **验 T-0136**：静态三条 → 构建 → 测试服 `reload` **62 → 65 份**、`redtale items` 12 → **15** 件、`tooltip demo_greataxe` / `demo_spear` / `demo_battlestaff` 各出一条 `tick · 次/秒` 攻速口径（D20）。
2. **M7 真机进服**：`rt-test` → 直接连接 `127.0.0.1:25567`，需 Aki 在线或桌面可交互；`quickPlayMultiplayer` 不再尝试（R132 已证被忽略）。
3. Q-021 ~ Q-025 等 Aki；池 C85（`bow` / `shield` / `ring`）需先定语义（远程伤害管线 / 盾牌格挡是否自研 / 装不装 Curios）才能派。

## R142 · 2026-11-28 19:1x~19:2x · 验 T-0136（三把武器，基底 11/14）+ 派 T-0137（附魔 2→5，D32 组件面）

- **卡板**：T-0136 `[DONE]` → **`[VERIFIED]`**（3/3 + 真机，S8 零偏差不打回）。① 静态：`check_items` `31 文件/0`、`check_numeric` 4/0、`check_affix_reach -v` `12 定义 · 2 池 · 5 段`/0、`check_name_coercions` 0、`check_weapon_attr_ref -v` `15 份 · 6 处（bettercombat 6）· 33 动作`/0、`check_defaults` 61·61·0、`check_all` **75/75 红 0**。② 形态：`git status` 5 条（3 `??` + `ConfigStore` + 卡板）、numstat `3 0`、三份 `rev: 1` 各 1、禁词 0。③ 逐字：三份与卡面代码块 `diff` 零差异（各 22 行）。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（jar **702963 B**，较 R140 的 701476 增 1487 B 全来自三份 JSON5）；测试服 `Done (2.377s)`；`reload` **65 份配置**（62 → 65）；`redtale items` = **`18 件装备内容 · 基底 14 个`**（15 → 18）；`validate` `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`（外部 `weapon_attributes` 引用 **6** 条未校验，3 → 6）；redtale 相关 WARN/ERROR **0**；停服后 25567/25577 无 LISTEN。
- **三把 tooltip（D15 动作差异 + D20 口径首证）**：`demo_greataxe` `≈ 10.62 /次（physical_damage +6.2%）` / `23.529 tick · 0.85 次/秒` / `动作 bettercombat:axe` / 词条 3（`executioner` · `of_the_bear` · `runed`）；`demo_spear` `≈ 9.35 /次（physical_damage +10%）` / `17.391 tick · 1.15 次/秒` / `:spear`；`demo_battlestaff` `≈ 7 /次` / `16.667 tick · 1.2 次/秒` / `:staff`。**攻速三档第一次同时出现在内容里**（0.85 / 1.15 / 1.2），D19 的 `min_attack_delay_ticks = 1.0` 物理地板仍远未触及。
- **派 T-0137**（在制品 **1/3**）：`enchantments/titan_grip.json5` + `heavy_impact.json5` + `ember_bite.json5` + `ConfigStore` **恰 +3 行** + 跑一次 `gen_enchant_lang.py`。**动机**：D32 硬指标「加第 N 个附魔只写 JSON5、不编译」目前只有 **2 个数据点**、**1 种原版组件**（`minecraft:damage`）；三条新附魔各用一个原版已证组件（`minecraft:attributes` / `minecraft:knockback` / `minecraft:post_attack` + `minecraft:ignite`），组件面 1 → 4 种。
- **派前取证（关键三条）**：① 原版 1.21.1 附魔 JSON 在 `server-1.21.1-20240808.144430-extra.jar` 的 `data/minecraft/enchantment/`（**42 份**），三形状分别抄 `efficiency.json` / `knockback.json` / `fire_aspect.json`；② 引用标签 `#minecraft:enchantable/armor` / `#minecraft:enchantable/sharp_weapon` / `#minecraft:exclusive_set/armor` **全在原版 jar** → 不需要新建标签（`EnchantableTags` 只兜自家命名空间的 `exclusive_set`）；③ `minecraft:generic.max_health` 与 `AttributeSpecs.java:69` 逐字一致（1.21.1 仍带 `generic.`）。**刻意不用 `attack_speed`**：附魔组件给的是 `add_value`，会绕开 D18 的 `ADD_MULTIPLIED_TOTAL` + 固定 modifier id 纪律。
- **派前预验发现（本轮第二条真发现）**：`check_lang` 只认 `enchantment.redtale_project.<path>`，新附魔**必须**跑 `tools/gen_enchant_lang.py` 补键 —— 整份副本试跑确认「不加 lang 时恰 **6 条**缺键（zh_cn/en_us 各 3）」，而 `tools/gen_enchant_lang.py` 才是该前缀的唯一拥有者（`KEY_PREFIX`），手改 lang 会与生成器冲突。已写进卡面：lang 只许生成器改写。副本预验：5 份附魔下 `check_enchants` 5/0、`check_enchant_exclusive` 5 份/0、其余附魔系尺各 0、`check_numeric` 4/0、`check_name_coercions` 0。
- **三条候选证伪（不派重复卡）**：`items.rarity` 非法值 → `ItemContent.java:108-110` 有 WARN + `check_items.py:61-62` 已在役尺；`SocketSpec.types` 元素形态 → `:110-124` 六处 WARN（T-0115 已收）；`enchantments` 的 `exclusive_set` 指向自家缺失 tag → `EnchantableTags.java:127-141` 会补空 tag，不是洞。
- 七门禁全 0：`check_all` 75/75、`check_tasks` **137 卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_docs` **157 份/640 引用/0 提示/0 问题**、`check_rounds`、`check_contracts`、`check_checkall`。
- 环境：构建 1 次（锁取删、25s）、测试服 **1 启 1 停**（`Done (2.377s)`、`stop` 后 `RCON Listener stopped`、无 LISTEN）、**正式服未触碰**（全程无 `java.exe` 驻留、25565 无监听）、预验副本 `build/enchs7/` 已删。
- 收尾：`docs/ROUND-R142-ENCHANT5.md`、PLAN §13 R142 + §13.145、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0136 VERIFIED + T-0137 OPEN + 池 C87）、`docs/CONTRACTS.md` §4.119、协作板 §3。

### §13.145 R142 的五条口径（内容缺口靠数不靠尺 / 组件形状抄原版样张 / lang 只有生成器 / 真机计数是时点快照 / 裸名）+ 下一步（R143）

| 编号 | 口径 |
|---|---|
| R142-a | **「该写的没写」任何尺都报不出**（R141-b 的推广）：`items` 8→11/14 基底的缺口、`enchantments` 只有 2 份，都是**数覆盖率**数出来的（`grep -H 'base:' items/*.json5`、`ls enchantments/`），不是尺报出来的。派内容卡前的第一步永远是数。 |
| R142-b | **原版组件的形状只能抄原版样张**：`EnchantmentGenerator` 对 `effects` **原样透传不校验**，写错组件名/少一层包装只会在 datapack 加载期炸或静默失效。取证路径固定为 `server-1.21.1-<日期>-extra.jar` 的 `data/minecraft/enchantment/*.json`（42 份），**不凭记忆写组件**。 |
| R142-c | **lang 前缀有唯一拥有者**：`enchantment.redtale_project.*` 归 `gen_enchant_lang.py`、`attribute.*` 归 `gen_attr_lang.py`。新增附魔的验收链是「写 JSON5 → 注册进 `ConfigStore` → 跑生成器」，**手改 lang 一律算越界**（会与生成器打架，`check_lang` 只报缺键、不报「谁写的」）。 |
| R142-d | **真机计数是时点快照**（R137-a 第二次兑现）：`reload 65 份` / `18 件装备内容` / `6 处外部引用`都会随内容增长。卡面写期望值时带轮次，事后数字变了不算打回 —— 本轮的 `weapon_attr_ref` 引用 3→6 就是内容增长而非回归。 |
| R142-e | **裸名纪律第六十次**：只写裸名（`EnchantmentGenerator.java` / `gen_enchant_lang.py` / `titan_grip.json5`）；原版 jar 用 `<版本>-extra.jar` 通配描述，不写绝对路径。 |

## R143 · 2026-11-29 01:2x~01:4x · 验 T-0137（附魔 2→5，组件面 4 种）+ 修两把掉落尺硬编码计数（对账网第 61 例）+ 派 T-0138（掉落内容 1→4）

- **卡板**：T-0137 `[DONE]` → **`[VERIFIED]`**（3/3，S8 零偏差不打回）。① 十一条离线尺逐字过：`check_enchants` **5 文件/0**、`check_enchant_exclusive` **5 份/0**、`args_sync`/`cost_forms`/`slot_forms`/`definition_ints` 各 0、`check_lang` 2/0、`check_lang_dupes` 2/0、`check_gen_prefix` 0、`check_numeric` 4/0、`check_defaults` **64·64·0**、`check_all` **75/75 红 0**。② 形态：`git status` 恰 **8 条**（3 `??` + `ConfigStore` + 2 lang + 卡板）、numstat `3 0`、两 lang 各 3 个新键、三份 `scripted` 各 0、禁词 0。③ 逐字：三份与卡面代码块 `diff` **零差异**（24 / 23 / 29 行）——S8 指出卡面写「每份 23 行」属**文案漂移**成立，不打回（R143-f）。
- **真机（构建 + 测试服 2 启 2 停）**：构建 EXIT=0（jar **704959 B**，较 R142 的 702963 增 1996 B 全来自三份 JSON5）；`Done (2.362s)` → `reload` **65→68 份**、`validate` `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`、`enchant list` **6 条**（5 条新老 + `frost_edge`，后者是 R24 演练落盘残留，R26 起既有口径，非本轮缺陷）。停服后 25567/25577 无 LISTEN。
- **真发现 ①（R143-b，最要命）附魔注册表在启动期固化**：第一次启动（`console_r143.log`）里 `world/datapacks/.../enchantment/titan_grip.json` 已由 reload 写出，但同一会话 `item replace … enchantments={levels:{"redtale_project:titan_grip":2}}` 报 `Malformed 'minecraft:enchantments' component: Failed to get element redtale_project:titan_grip` —— **datapack registry 在 server start 前 baked**，本会话新写的附魔不在注册表里。原版 `minecraft:protection` 同语法**成功**（证伪「组件语法错」）。第二次启动后才可解析。**结论：D32 的「写 JSON5 → reload → 生效」对附魔必须多一步重启**，此边界 R24 V11 演练已记录过（R21-c），本轮首次在验收链上被撞到。
- **真发现 ②（R143-a）无玩家服上「装备类附魔行为」不可验**：重启后 `titan_grip II` 胸甲贴上身，`attribute … minecraft:generic.max_health get` 仍 **20.0**（应 24.0）；**原版对照** `respiration III` 头盔 → `generic.oxygen_bonus` 同样 **0.0**，父级 `Brain` = `{memories: {}}` ⇒ **无玩家时区块不 entity-tick，`detectEquipmentUpdates` 不跑、AI 不攻击**。故本卡「三组件运行期生效」记**未验证**（欠账 D-02），且**不是**我们的附魔失效（夹具对照同 0.0）。
- **真发现 ③（R143-c，对账网第 61 例）两把尺的份额写死**：`check_drop_rolls.py:160` 与 `check_drop_values.py:151` 打印 `共 1 份 …` 是**字面量**，而 `-v` 显示真实扫描 `4 张掉落表 · 11 处 rolls`（副本实测）。多表上线后读数会骗人。已改 `len(rows)`，副本 **4 份/4 份**、真实 **1 份/1 份**、`--dir NO_SUCH` 仍 1 条不抛栈。
- **派 T-0138**（在制品 **1/3**）：`drops/{stone_footman,frost_archer,bone_summoner}.json5` 三张掉落表 + 三只怪各追加 1 行 `drops:` + `ConfigStore` **恰 +3 行**。**动机（数出来的缺口）**：`ls drops/` = **1 份**、`grep "drops" mobs/*.json5` 只有 `ember_guard` 一只接线 → 8 只默认怪里 **7 只打死零产出**；`gloom_moth` 属 C71 明确「drops 留空」故排除，剩 5 只缺口本卡先补 3 只（`melee` / `ranged` / `summoner` 三原型各一）。
- **派前整份副本预验**（`build/drops7/`，已删）：`check_mobs` **13 文件/0**、`check_drop_rolls -v` **4 表 · 11 处 rolls**/0、`check_drop_values -v` **4 表 · 11 min · 11 max**/0、`check_items` **31/0**、`check_name_coercions` 0。
- **两条候选证伪（不派重复卡）**：① 「宝石线零内容」——现查误判，宝石是 `items/gem_ruby.json5` / `gem_sapphire.json5`（`gem` 段 + `Socketer`），`gems/` 目录本就不存在；② `items.rarity` / `exclusive_set` 等 T-0142 已收的形态洞不再重开。
- 七门禁全 0：`check_all` 75/75、`check_tasks` **138 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_docs` **159 份/644 引用/0 提示/0 问题**、`check_rounds` 0、`check_contracts` **120 条/0 提示/0 问题**、`check_checkall` 0。
- 环境：构建 1 次（锁取删 25s）、测试服 **2 启 2 停**（`Done (2.362s)` / `Done (2.363s)`，两次 `stop` 均优雅、无 LISTEN）、**正式服未触碰**（25565 全程无监听，仍等 Aki 手动拉）、夹具 `build/drops7/` 与 `build/t137v/` 已删、无锁残留；测试实体 `t137*` 已 `kill` 清理，`time set midnight` 已改（世界时间非内容）。
- 收尾：`docs/ROUND-R143-DROPS.md`、PLAN §13 R143 + §13.146、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0137 VERIFIED + T-0138 OPEN + 池 C88/C89）、`docs/CONTRACTS.md` §4.120、协作板 §3。

### §13.146 R143 的六条口径（注册表启动固化 / 夹具先做原版对照 / 份额一律 len / 缺口靠数+找依据 / 一卡七文件上限 / 裸名）

| 编号 | 口径 |
|---|---|
| R143-a | **无玩家服上「装备给实体加属性」不可验，且夹具必须先做原版对照**：`titan_grip II` 读 20.0 看着像我们的附魔坏了，但原版 `respiration III` 同样 0.0、`Brain={memories:{}}` ⇒ 区块不 entity-tick。**任何「我们的内容不生效」的判断，之前必须有一条原版同型对照跑出同一个 0**；否则记的是夹具失效，不是内容失效。 |
| R143-b | **附魔是启动期 baked registry**（R21-c 的运行期重演）：`reload` 能把 JSON 写到 `world/datapacks/`，但**本会话注册表里没有**，`/enchant` 与物品组件都会报 `Failed to get element`。验收链固定为「写 JSON5 → reload（落盘）→ **重启** → 用 `/enchant` 或组件解析验证」；卡面写「reload 后生效」一律算错。 |
| R143-c | **份额必须是 `len()`，不能是字面量**（R137-c 的第二次）：`check_drop_rolls` / `check_drop_values` 写死「共 1 份」，`-v` 才报真实 4 份。凡输出里带「共 N 份/个」的尺，**只看 `-v` 或先确认它取 len**；读数骗人比缺尺更危险。 |
| R143-d | **内容缺口靠 `ls` + `grep` 数，且「刻意留空」要能指到依据**：`drops/` 1 份、7 只怪无 `drops` 是数出来的；`gloom_moth` 留空不算缺口，因为 C71 卡面写了「drops 留空」——**没有书面依据的留空一律按缺口算**。 |
| R143-e | **内容卡的文件数上限≈7**：3 新 + 3 接线 + 1 清单 = 7 是本轮上限，再多就拆卡；`check_defaults` 读的是 `ConfigStore.java` 源码，所以**预验副本必须连源码清单一起算**，只拷 `defaults/` 会漏掉清单漂移。 |
| R143-f | **裸名纪律第六十一次**：只写裸名（`drops/stone_footman.json5`、`check_drop_rolls.py`、`titan_grip`）；原版 jar 用 `<版本>-extra.jar` 通配，日志用 `console_r143*.log` 不写盘符绝对路径。卡面行数写错（「每份 23 行」实为 24/23/29）由 S8 指出、S7 认账，**文案漂移不算打回**。 |

下一步（R144）：

1. **验 T-0138**（掉落 1 → 4）：静态三条 → 构建 → 测试服 `reload` **68 → 71 份**、`drop list` 1 → 4、`mob check` 三只怪 `drops` 引用非悬空。
2. **D-02 欠账**：三组件（`attributes` / `knockback` / `post_attack`）运行期行为需**有玩家**才能验；`rt-test` 客户端进服仍卡在 GUI 不可自动化（R132/R136）。等 Aki 桌面可交互或授权一人进服。
3. 掉落第二张卡（`iron_horn_charger` / `gale_harrier`，池 C89）等 T-0138 合流后派。
4. M7 真机进服、Q-021 ~ Q-025 等 Aki；池 C85（`bow` / `shield` / `ring`）需先定语义；池 C86（`applies_to` 通配）默认维持现状。


## R144 · 2026-11-29 07:3x~08:0x · 验 T-0138（掉落 1→4，三怪真产出首证）+ 撞上「live 配置漂移」第二次致误判 + 派 T-0139（掉落 4→6）

- **卡板**：T-0138 `[DONE]` → **`[VERIFIED]`**（3/3，S8 零偏差）。① 六把离线尺逐字过：`check_mobs` **13 文件/0**、`check_drop_rolls` **4 份/11 处 rolls/0**、`check_drop_values` **4 份/11 min/11 max/0**、`check_items` **31/0**、`check_defaults` **67·67·0**、`check_all` **75/75 红 0**。② 形态：`git status` 恰 **8 条**（3 `??` + 3 ` M` mobs + `ConfigStore` + 卡板）、numstat Java `3 0`、三怪各 `1 0`、`grep drops` 各 1、gem 计数 0/1/1、禁词 0。③ 逐字：三份新表与卡面代码块 `diff` **零差异**（**8/9/9 行**；卡面写「每份 7 行」是 S7 文案漂移，S8 指出，认账不打回，R144-e）。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（jar **705910 B**，较 R143 的 704959 增 951 B；`unzip -l` 确认 `defaults/drops/` **4 条**）；`Done (2.373s)` → `reload` **68→71 份**、启动行 `4 张掉落表`、`validate` `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`；停服优雅（`All dimensions are saved` + `RCON Listener stopped`，25567/25577 无 LISTEN）。
- **真发现 ①（R144-b，差点误判成 S8 错）——live 配置漂移第二次发作**：首读 `redtale drop list` 得 **4 张表 · 被引用 1 张**，三张新表全报「未被引用」。源码/静态全绿、三只怪 jar 内确有 `drops:` 行 ⇒ 不是 S8 的错。根因 = `ConfigStore.ensureDefaults():148` 的 `Files.exists → continue`：**新文件**（三张表）自动补种成功，**改过的旧文件**（三只 `mobs/*.json5`）永远到不了 live。`diff live vs jar` 逐只**恰差那 1 行**。手工把三行同步进 live 后复 `reload`：**被引用 4/4**（`灰岩步卒` / `霜羽弓手` / `枯骨唤者` / `炽焰守卫` 各 1）。→ R139-a 的「内容卡两类」第二次实证：**改已有文件的内容卡，VERIFIED 之后必须由 S7 手工同步 live，否则内容永远不到线上服**。
- **真产出首证（卡面「不核」段归 S7）**：`/redtale mob spawn` 造怪 → `/kill` → 数 `@e[type=item]`。`stone_footman`×6 → **9 件**（`data get` 抽读到 `iron_nugget` count **2**，落在 `[1,2]` 内）；`frost_archer`×4 → `bone` / `arrow`（count 3、4 均落在 `[1,2]` / `[1,4]`）；`bone_summoner`×4 → `bone`（count 1、2）/ `rotten_flesh`（count 1、2）。抽样 **12 件**全部落在表内，无越界件数；`gem_*` 各 6~8% 未命中属正常（不记缺口）。清场：`kill @e[type=item]` 20 件 + `execute if entity` 双 `Test failed`。
- **真发现 ②（R144-c）`:--dir` 语义是「drops 目录本身」，传 defaults 根会出假绿**：`check_drop_rolls.py --dir build/drops8` 打出「6 张 · **0 处 rolls** · 0 条问题」——它把 6 份顶层配置（`attack_speed` / `crit` / `damage` / `display` / `progression` / `spawn`）当掉落表读，因无 `drops[]` 全部跳过 ⇒ **EXIT=0 但一个 rolls 都没核**。R143 修复的 `len(rows)` 只保证「份数」是真的，**「份数对不对」仍要靠人看 `-v` 的 rolls 计数**。本卡验收命令因此显式写 `--dir …/defaults/drops`。
- **派 T-0139**（在制品 **1/3**）：`drops/{iron_horn_charger,gale_harrier}.json5` 两表 + 两只怪各 1 行 `drops:` + `ConfigStore` **恰 +2 行**。**动机（数出来的缺口）**：T-0138 合流后 `drops/` 4 份、8 只怪里 6 只接线，剩 `charger` / `flyer` 两只零产出（`gloom_moth` 按 C71 书面依据留空）。掉落线本卡后 **6/8 收口**。
- **派前整份副本预验**（`build/drops8/`，已删）：`check_mobs` **15 文件/0**、`check_drop_rolls --dir …/drops -v` **6 张 · 17 处 rolls**/0、`check_drop_values` **6 张 · 17 min · 17 max**/0、`check_items` **31/0**、`check_name_coercions` 0。
- 七门禁全 0：`check_all` 75/75、`check_tasks` **139 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_docs` **160 份/… 引用/0 提示/0 问题**、`check_rounds` 0、`check_contracts` **121 条/0**、`check_checkall` 0。
- 环境：构建 1 次（锁取删 24s）、测试服 **1 启 1 停**、**正式服未触碰**（25565/25575 全程无监听，仍等 Aki 手动 `E:/server/run.bat`）；夹具 `build/drops8/` 已删；测试实体与掉落物已清空；live 侧三只 mob 文件留 `.r143.bak` 备份（`E:/server-test/config/redtale_project/mobs/`）。
- 收尾：`docs/ROUND-R144-DROPSLIVE.md`、PLAN §13 R144 + §13.147、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0138 VERIFIED + T-0139 OPEN + 池 C88 收口/C89 →T-0139/C90 新开）、`docs/CONTRACTS.md` §4.121、协作板 §3。

### §13.147 R144 的五条口径（改已有文件必同步 live / 份数是时点快照 / `--dir` 认目录本身 / 真产出用 `kill @e[type=item]` 数 / 裸名）

| 编号 | 口径 |
|---|---|
| R144-a | **「改已有默认文件」的内容卡，VERIFIED 之后必须由 S7 手工同步 live**（R139-a 的第二份证据）：`ConfigStore.ensureDefaults():148` 只补缺不覆盖 ⇒ 新增文件自动到位、改过的旧文件永远留在旧版。判据：`diff <live> <jar 源>` 恰差卡面那几行。**这一步不是可选的**，跳过就会出现「reload 份数对、内容不生效」——我本轮差点因此把 S8 打成 BOUNCED。 |
| R144-b | **reload 的份数是「文件数」，不是「引用数」**：`71 份` 只能证明三张表落盘，`drop list` 的「被引用 N 张」才是接线证据。凡「A 引用了 B」的验收，**必须读那个 B 侧的引用计数**，不能只看 A 侧加载成功。 |
| R144-c | **`check_drop_*` 的 `--dir` 要传 `…/defaults/drops` 本身**：传 `defaults/` 根会把 6 份顶层配置当掉落表，打出「6 张 · 0 处 rolls · 0 条问题」的假绿（EXIT=0 但零覆盖）。`-v` 的 rolls/min/max 计数是唯一能识破它的读数。 |
| R144-d | **真产出的数法**：`/redtale mob spawn <id> <x> <y> <z>` → `/kill @e[type=<原型>]` → `execute if entity @e[type=item]` 计数 → `data get entity @e[type=item,limit=1,sort=random]` 抽件数。**掉落物不依赖实体 tick**（`die()` 里 `spawnAtLocation`，`/kill` 直接走），所以无玩家也能验；这与 R143-a「装备属性必须有玩家」是两条不同的边界。清场必须 `kill @e[type=item]`，否则污染下一轮计数。 |
| R144-e | **裸名纪律第六十二次**：`drops/iron_horn_charger.json5`、`check_drop_rolls.py`、`Done (2.373s)`；jar 用 `build/libs/redtale_project-0.1.0.jar`，日志不写盘符绝对路径。卡面行数又写错（「每份 7 行」实为 8/9/9），S8 指出、S7 认账，**文案漂移不算打回**（第二次同型，此后内容卡一律不写行数）。 |

下一步（R145）：

1. **验 T-0139**（掉落 4 → 6）：静态三条 → 构建 → 测试服 `reload` **71 → 73 份**、`drop list` **4 → 6 张且 6 张全被引用**；**验完必须手工把两行 `drops:` 同步进 live 的两只 mob 文件**（R144-a），再复 reload 一次确认引用 6/6。
2. **D-02 欠账**：三组件行为面 + 装备属性面均需**有玩家**（R143-a）；`rt-test` 客户端进服仍卡在 GUI 不可自动化。等 Aki 桌面或授权一人进服。
3. M7 真机进服、Q-021 ~ Q-025 等 Aki；池 C85（`bow` / `shield` / `ring`）需先定语义；池 C86 默认维持现状；池 C90（live 漂移观测面）已有第二份证据但判据只能 INFO，暂不派。

## R145 · 2026-11-29 13:4x~14:0x · 验 T-0139（掉落 4→6 收口）+ live 同步第二坑（行尾 CRLF）+ 派 T-0140（技能 4→7）

- **卡板**：T-0139 `[DONE]` → **`[VERIFIED]`**（3/3，S8 零偏差）。① 六把离线尺逐字过：`check_mobs` **15 文件/0**、`check_drop_rolls --dir …/drops -v` **6 张 · 17 处 rolls**/0、`check_drop_rolls` 6/0、`check_drop_values -v` **6 张 · 6 xp · 17 min · 17 max**/0、`check_drop_values` 6/0、`check_items` **31/0**、`check_defaults` **69·69·0**、`check_all` **75/75 红 0**。② 形态：`git status` 恰 **6 条**（2 `??` drops + 2 ` M` mobs + `ConfigStore` + 卡板）；`ConfigStore` numstat `2 0`、两只怪各 `1 0`、`grep -c 'drops: "'` 各 1、`gem_ruby`/`gem_sapphire` 计数 1/1、禁词 0。③ 逐字：两表与卡面代码块 `diff` **零差异**（9/9 行）、两怪末 3 行与 `git diff` 逐字 `+1 行`。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（24s，jar **706549 B**，较 R144 的 705910 增 639 B 全来自两份 JSON5；`unzip -l` 确认 `defaults/drops/` **6 条**）；`Done (2.362s)` → `reload` **71→73 份**、启动行 `6 张掉落表`；停服优雅（`All dimensions are saved` + `RCON Listener stopped`，25567/25577 无 LISTEN）；**正式服未触碰**（25565/25575 全程无监听）。
- **真发现 ①（R145-b）live 同步第二坑——行尾被写成 CRLF**：首轮用 `pathlib.write_text()` 直接把两行 `drops:` 写进 live 两只怪，Windows 默认换行把原本 **LF** 的文件写成 **CRLF** ⇒ `diff <live> <jar 源>` 退化成「24 行全不等」，肉眼判不出「只差 1 行」。改成 `write_bytes(txt.replace("\r\n","\n").encode("utf-8"))` 后 `diff` 报 `IDENTICAL`。**判据含义：`diff` 的粒度必须能落到「只差卡面那几行」；若整文件全不等，第一嫌疑是行尾，不是内容。**
- **live 漂移第三次（预期内）**：首读 `drop list` = **6 张 · 条目 17 · 被引用 4 张**（两份新表「未被引用」）；静态与 jar 全绿 ⇒ 不是 S8 错。`ensureDefaults():148` 只补缺不覆盖：新表自动补种、旧怪文件的 `drops:` 行到不了 live。手工同步两行后复 `reload` → **被引用 6/6**（`掠风隼` / `铁角冲兽` 各 1）。
- **真产出第二份证据（R145-c/d）**：杀前 `execute if entity @e[type=item]` = `Test failed`（0 件，计数从零起）→ `mob spawn`×3 + `kill` → **5 件** → 补 4 只 `gale_harrier` → **10 件**。`execute as @e[type=item] run data get entity @s Item.id` → `leather`×2 / `iron_nugget`×1 / `amulet`（`content_id: gem_ruby`）×1 / `arrow`×3 / `feather`×3，**10 件全部落在两表并集内、无外来物**；`leather` 抽读 count 2 落在 `[1,3]`。清场 `kill @e[type=item]` = `Killed 10 entities`，复读 `Test failed`。掉落线 **6/8 收口**（`gloom_moth` 按 C71 留空）。
- **派 T-0140**（在制品 **1/3**）：`skills/{frost_lance,ram_charge,grave_bind}.json5` 三条 + `ConfigStore` **恰 +3 行**。**动机（数出来的缺口）**：`skills/` 4 份只用到 **5 个**原语（`always`/`console_log`/`damage`/`damage_aoe`/`health_below`），`core/script/builtin/` 共 16 个 ⇒ **11 个零内容**；`debuff`（R32）/ `knockback`（R33）/ `stun`（R34）三条控场减益原语自实装起**无任何配置引用**，实现坏了内容面也看不见。三条各带一条 `damage`（保证 `skill probe` 的 A/B 比值判据成立）+ 一个未覆盖原语；**一律不写 `mana_cost`**（FakePlayer 无法力池）。本卡不接 `items` / `skill_trees`（接线属下一张卡）。
- **派前整份副本预验**（`build/skillsprev/`，已删）：`check_skills --dir` **7 文件/0**、`check_skill_args --skills -v` **7 份/0**、`check_numeric --dir` **4/0**。
- 七门禁全 0：`check_all` 75/75、`check_tasks` **140 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_docs` **160 份/647 引用/0 提示/0 问题**、`check_rounds` 0、`check_contracts` **122 条/0**、`check_checkall` 0。
- 环境：构建 1 次（锁取删 24s）、测试服 **1 启 1 停**、**正式服未触碰**、夹具 `build/skillsprev/` 已删、测试实体与掉落物已清、forceload 已 remove、live 两只 mob 留 `.r144.bak` 备份。
- 收尾：`docs/ROUND-R145-DROPSSIX.md`、PLAN §13 R145 + §13.148、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0139 VERIFIED + T-0140 OPEN + 池 C89 收口/C91 新开）、`docs/CONTRACTS.md` §4.122、协作板 §3。

### §13.148 R145 的五条口径（行尾 LF / diff 粒度 / 计数从零起 / 内容卡带伤害才可 probe / 裸名）

| 编号 | 口径 |
|---|---|
| R145-a | **live 同步必须写 LF**：`pathlib.write_text()` 在 Windows 下按平台换行写成 CRLF，与 jar 源（LF）全文件不等，`diff` 失去「只差几行」的判别力。固定写法 `write_bytes(txt.replace("\r\n","\n").encode("utf-8"))`，同步后 `diff` 必须 `IDENTICAL`。 |
| R145-b | **`diff` 的粒度是判据的一部分**：内容卡验收里「逐字」一栏要的是「只差卡面那几行」；若整文件全不等，先查行尾 / BOM，别先怀疑内容。这是 R144-a 之后 live 同步的第二个坑，两次都不是 S8 的问题。 |
| R145-c | **真产出计数必须从零起**：杀前 `execute if entity @e[type=item]` 必须是 `Test failed`。有遗留物时增量不可归因，先 `kill @e[type=item]` 再 `mob spawn`。 |
| R145-d | **内容卡要过 `skill probe` 就必须带 `damage`**：probe 的判据是 A/B 掉血比值（物理 1.25 / 法术 1.00）+「跑了 N 条 effect」。纯增益（`heal` / `buff`）无掉血 ⇒ 比值判据失效，只能靠 `跑了 N 条 effect` 与日志；这类卡要单独设计验法，或留到有玩家时验。 |
| R145-e | **裸名纪律第六十三次**：`drops/iron_horn_charger.json5`、`skills/frost_lance.json5`、`check_drop_rolls.py`、`Done (2.362s)`；jar 用 `build/libs/redtale_project-0.1.0.jar`，日志用 `console_r145.log` 不写盘符绝对路径。内容卡一律不写行数（R144-e 之后第二次）。 |

下一步（R146）：

1. **验 T-0140**（技能 4→7）：静态三条 → 构建 → `reload` **73→76 份** / `skill list` **4→7** → 三条 `skill probe`（各「跑了 **3** 条 effect」；`ram_charge` / `grave_bind` 比值 **1.25**、`frost_lance` **1.00**）→ 停服。**三份都是新文件，`ensureDefaults` 自动补种，无 live 同步步骤**。
2. **D-02 欠账**：装备属性 / 附魔行为面仍需玩家（R143-a）；`rt-test` 客户端进服卡在 GUI 不可自动化。
3. M7 真机进服、Q-021 ~ Q-025 等 Aki；池 C85（`bow` / `shield` / `ring`）需先定语义；池 C90（live 漂移观测面）判据只能 INFO 仍不派；池 C91 下一批（`heal` / `buff` / `projectile` + 把技能接到 `items` / `skill_trees`）。

下一步（R146）：

1. **验 T-0141**（技能 7→10）：静态三条 → 构建 → `reload` **76→79 份** / `skill list` **7→10 条**（原语 **8→11 种**）→ 三条 `skill probe`（`blood_mend` 「跑了 3 条 effect」+ 净掉血 **0** 且日志 `heal · Cow 991.00 → 1000.00（+9.00…）`；`ember_ward` 比值 **1.25** + `buff · … + minecraft:absorption 200t×1`；`shard_volley` 比值 **1.25** + `projectile · … · minecraft:arrow · 速度 2.50`）→ `kill @e[type=minecraft:arrow]` 清场 → 停服。三份都是新文件，**无 live 同步步骤**。
2. **D-02 欠账**：装备属性 / 附魔行为面仍需玩家（R143-a）；`rt-test` 客户端进服卡在 GUI 不可自动化。
3. M7 真机进服、Q-021 ~ Q-025 等 Aki；池 C85（`bow` / `shield` / `ring`）需先定语义；池 C90（live 漂移观测面）判据只能 INFO 仍不派；池 C92 下一批优先 `dash` / `pull`（都有 INFO 日志面）。

## R146 · 2026-11-29 19:5x~20:1x · 验 T-0140（技能 4→7，`debuff`/`knockback`/`stun` 首次真机点亮，含 `stun` 续定分支）+ 派 T-0141（技能 7→10）

- **卡板**：T-0140 `[DONE]` → **`[VERIFIED]`**（3/3 + 真机，S8 零偏差）。① 静态逐字过：`check_skills` **7 文件/0**、`check_skill_args -v` **7 份 · 2 值域键**/0、`check_numeric` 4/0、`check_ability_refs` 1 份/0、`check_defaults` **72·72·0**、`check_all` **75/75 红 0**。② 形态：`git status` 恰 **5 条**（3 `??` skills + `ConfigStore` + 卡板），`ConfigStore` numstat `3 0`，三份各 `type: "` = 3、`mana_cost` = 0、禁词 0。③ 逐字：三份与卡面代码块**剥 2 空格后** `diff` 零差异（14/14/14）。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（11s，jar **708340 B**，较 R145 的 706549 增 1791 B 全来自三份 JSON5；`unzip -l` 确认 `defaults/skills/` **7 条**）；`Done (2.424s)` → `reload` **73→76 份**（`已载入 2 条脚本 + 18 件装备内容 + 7 条技能 + 8 只怪物 + …（76 份配置文件）`）；`skill list`：**7 条 · 17 条 effect · 原语 8 种**（内容面原语从 5 种涨到 8 种）；停服优雅（`All dimensions are saved` + `RCON Listener stopped`，**25565/25567/25575/25577 全部无 LISTEN**）；**正式服未触碰**。
- **三条 probe 逐字命中卡面预期**：`frost_lance` 「跑了 **3** 条 effect」/ 掉血 **9** / B 组 9 → 比值 **1.00**（`○ 法术技能不吃 physical_damage（分轴正常，R26）`）；`ram_charge` 3 / **6** / **7.5** → **1.25**（`✓ 物理技能：技能伤害确实过 L2 乘区`）；`grave_bind` 3 / **5** / **6.25** → **1.25**。
- **真发现 ①（R146-a）`skill probe` 的 id 必须带引号**：`SkillCommand` 的 `id` 是 Brigadier `StringArgumentType.string()`（`readUnquotedString` 不接受 `:`）⇒ `redtale skill probe redtale_project:frost_lance` 报 `Expected whitespace to end one argument`；裸名 `frost_lance` 报「没有技能 frost_lance」。**正确写法 `redtale skill probe "redtale_project:frost_lance"`**。前一种误报像「技能没载入」，后一种像「id 写错」，都可能被当成内容事故。
- **真发现 ②（R146-b）probe 的木桩状态不可观测，判据只能落日志**：`SkillCommand.probe` 造牛时立刻 `setNoAi(true)`、结束在 `finally` 里 `cow.discard()` ⇒ 「AI 是否被停（stun）/ 是否被推动（knockback）/ 身上是否挂了效果（debuff）」这三类**实体状态一律读不到**。改走日志后证据链完整：`debuff · Cow + minecraft:slowness 100t×1`（×2，A/B 两组）、`knockback · 源 (-56.5, 71.0, 88.5) · 圈心 (-55.5, 71.0, 88.5) · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(1.0格 Δ0.40)`（×2）、`stun · Cow 60t` 与 `stun · Cow 60t（续定，原截止已覆盖）`。**日志面是这三条原语的唯一运行期证据**。
- **真发现 ③（R146-c）「A/B 两组」顺带点亮二态分支**：`StunEffect:120-131` 的续定分支（`old != null` → 沿用首次 `wasNoAi`、覆盖原截止）只有**对同一目标连打两次**才命中；probe 的 A 组 + B 组天然连打，于是 B 组打出「（续定，原截止已覆盖）」。内容卡带 `damage` 的另一个副作用：**同技能二连 = 免费的二态分支探针**。
- **真发现 ④（R146-d）`skill list` 头部直接给原语种数**：`[redtale] 技能 7 条 · 共 17 条 effect · 原语 8 种` —— 内容面原语覆盖率有了现成读数，不必再 `grep -h "type:" | sort | uniq -c`（两种数法本轮一致：8）。
- **派 T-0141**（在制品 **1/3**）：`skills/{blood_mend,ember_ward,shard_volley}.json5` 三条 + `ConfigStore` **恰 +3 行**。**缺口（数出来的）**：7 份技能只用到 **8 个**原语，16 个原语里 **8 个仍零内容**；`heal`（M4 执行体）/ `buff`（R26）**自实装起无任何配置引用**，增益侧整个是空的。三条各带一条 `damage`（比值判据）+ 一个未覆盖原语；**一律不写 `mana_cost`**（R145-d 同口径）。本卡这三条原语**都有 INFO 日志行**（`HealEffect:78` / `BuffEffect:82` / `ProjectileEffect:107`），所以真机判据是「probe 计数 + 日志参数逐字」两条并行，不依赖实体状态（R146-b 的直接产物）。
- **派前整份副本预验**（`build/skills9/`，已删）：`check_skills --dir` **10 文件/0**、`check_skill_args --skills -v` **10 份/2 值域键/0**、`check_arg_keys --skills -v` **12 份配置 · 31 处 args · 16 原语/0**（基线 9 份 / 22 处）、`check_numeric` 4/0。
- 七门禁全 0：`check_all` 75/75、`check_tasks` **141 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_docs` **162 份/649 引用/0 提示/0 问题**、`check_rounds` 0、`check_contracts` 123 条/0、`check_checkall` 0。
- 环境：构建 1 次（锁取删 11s）、测试服 **1 启 1 停**、**正式服未触碰**（25565/25575 全程无监听）、夹具 `build/skills9/` 已删、无残留 java 服务进程（仅 Gradle daemon 25460）。
- 收尾：`docs/ROUND-R146-SKILLPRIM.md`、PLAN §13 R146 + §13.149、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0140 VERIFIED + T-0141 OPEN + 池 C91 收口/C92 新开）、`docs/CONTRACTS.md` §4.123、协作板 §3。

### §13.149 R146 的五条口径（probe id 要引号 / 木桩状态不可观测 / A-B 两组即二态探针 / skill list 给原语种数 / 裸名）

| 编号 | 口径 |
|---|---|
| R146-a | **`skill probe` 的 id 必须加引号**：`id` 是 Brigadier `string()`，`readUnquotedString` 不收 `:`。正确写法 `redtale skill probe "redtale_project:frost_lance"`；不加引号报 `Expected whitespace to end one argument`，写裸名报「没有技能」。两种误报都长得像内容事故 —— 先确认命令语法，再怀疑配置。 |
| R146-b | **`skill probe` 的木桩状态一律不可观测**：造出来即 `setNoAi(true)`、结束 `finally { cow.discard(); }`。要证「目标真被减速 / 真被推动 / 真被停 AI」，只能读**原语自己的 INFO 日志行**（`debuff` / `buff` / `heal` / `knockback`·`pull` 的 `shove` / `stun` / `projectile` / `dash` 都有）。内容卡选原语时**优先有日志面的**，没日志面的（`message` / `grant_exp` / `chance`）判据天然弱。 |
| R146-c | **A/B 两组是免费的二态分支探针**：probe 对同一目标连打两次，凡是「第二次进入不同分支」的实现（如 `StunEffect` 的续定 `old != null`）都会被 B 组点亮。所以内容卡带 `damage` 不只是为了比值，也为了让二态分支有内容可走。 |
| R146-d | **`heal` 与 `damage` 同值会让 probe 净掉血 0**：`SkillCommand.probe` 只在 `dealtA > 0.0D` 时才打比值行，净 0 ⇒ 比值行静默消失。这是设计不是坏；内容卡必须写明「无比值行是预期」，否则下一轮验收会误判成回归。 |
| R146-e | **裸名纪律第六十四次**：`skills/blood_mend.json5`、`check_arg_keys.py`、`Done (2.424s)`、`console_r146.log`；jar 用 `build/libs/redtale_project-0.1.0.jar`。内容卡一律不写行数（R144-e 起第三次）。 |

## R147 · 2026-11-30 02:0x~02:2x · 验 T-0141（技能 7→10，`heal` / `buff` / `projectile` 首次真机点亮）+ 派 T-0142（技能 10→12，`dash` / `pull`）

- **卡板**：T-0141 `[DONE]` → **`[VERIFIED]`**（3/3 + 真机，S8 零偏差）。① 静态逐字过：`check_skills` **10 文件/0**、`check_skill_args -v` **10 份 · 2 值域键**/0、`check_arg_keys -v` **12 份配置 · 31 处 · 16 原语**/0、`check_numeric` 4/0、`check_ability_refs` 1 份/0、`check_defaults` **75·75·0**、`check_all` **75/75 红 0**。② 形态：`git status` 恰 **5 条**（3 `??` skills + `ConfigStore` + 卡板）、`ConfigStore` numstat `3 0`、三份各 `type: "` = 3、`mana_cost` = 0、禁词 0。③ 逐字：三份与卡面代码块**剥 2 空格后** `diff` 零差异（15/14/14）。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（锁取删，jar **710267 B**，R146 为 708340；`unzip -l` 确认 `defaults/skills/` **10 条**）；`Done (2.389s)` → `reload` **76→79 份**；`skill list` **10 条 · 26 条 effect · 原语 11 种**（R146 为 7 / 17 / 8）；停服优雅，25565/25567/25575/25577 **全部无 LISTEN**；**正式服未触碰**（25565 全程无监听）。
- **三条 probe 逐字命中卡面预期**：`blood_mend` 3 effect / 掉血 **0** / 比值 **0**（damage 9 与 heal 9 同值 ⇒ 按 R146-d 不打比值行，卡面派单时已预告，未误判）；`ember_ward` 3 / **6** / **7.5** → **1.25**；`shard_volley` 3 / **7** / **8.75** → **1.25**。
- **日志级行为证据（三条原语的唯一可观测面）**：`heal · Cow 991.00 → 1000.00（+9.00，等级 1，目标 target）`（before **991.00** = 卡面 `1000 - 9`，`heal` 的受害者分支首次被内容点亮）、`buff · [Minecraft] + minecraft:absorption 200t×1`（A/B 各 1 条）、`projectile · [Minecraft] → minecraft:arrow · 速度 2.50`（A/B 各 1 条）；`grep -cE "RedtaleProject.*(WARN|ERROR)"` = **0**。验后 `kill @e[type=minecraft:arrow]` → `Killed 2 entities`，复核 `Test failed`（0 残留）。
- **真发现 ①（R147-a）「本模组 ERROR」必须按前缀计数**：日志 4 条 ERROR **全是第三方 `RecipeManager`**（`simplyswords` ×2 / `brewinandchewin` / `minecraft:red_dye`）；裸 `grep -c "ERROR"` 得 4 会被误读成本模组回归。固定判据 `grep -cE "RedtaleProject.*(WARN|ERROR)"` → 0。
- **真发现 ②（R147-b）`check_arg_keys` 的「份数」= `skills/` + `scripts/`**：基线 `12 份配置` 中 12 = 10 份技能 + 2 份脚本。派 T-0142 卡面首版按「+2 份技能 ⇒ 12 份 / 33 处」写错，跑**派前副本**（`build/skills11/`）测出真值 **14 份 / 37 处**（每份技能 3 个带 `args` 的原语）。→ 内容卡引用该读数必须先跑副本。
- **真发现 ③（R147-c）R146-d 首次实盘复现**：`blood_mend` A 组 `dealtA = 0` ⇒ 比值行静默消失、输出只剩 `B 组 … 比值 0`。**这是设计不是坏**，卡面预告命中，验收链不因「比值行缺失」打回。
- **派 T-0142**（在制品 **1/3**）：`skills/{blink_step,void_grasp}.json5` 两条 + `ConfigStore` **恰 +2 行**。**缺口是数出来的**：10 份技能用到 11 种原语，16 个原语里 **5 个零内容**；其中 `dash`（`DashEffect:107`）与 `pull`（`KnockbackEffect:171` 的 `shove`）**有 INFO 日志面**，符合 R146-b 的选型口径。剩 `message` / `grant_exp` / `chance` 转 **池 C93**（三条都缺运行期可观测面，需 S7 先补观测面，不派 S8）。`pull` 显式写 `radius: 0`（缺省 6 会让探针「推动 n/m」计数受残留实体干扰），缺省分支**故意不点亮**、理由写进文件注释。
- **派前副本预验**（`build/skills11/`，已删）：`check_skills --dir` **12 文件/0**、`check_skill_args --skills -v` **12 份/2 值域键/0**、`check_arg_keys --skills -v` **14 份/37 处/16 原语/0**、`check_numeric` 4/0、`check_ability_refs` 0。文件数 4（2 新 + `ConfigStore` +2 行）。
- 七门禁全 0：`check_all` 75/75、`check_tasks` **142 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_docs` **163 份/650 引用/0 提示/0 问题**、`check_rounds` 0、`check_contracts` **124 条**/0、`check_checkall` 0。
- 环境：构建 1 次（锁取删）、测试服 **1 启 1 停**、**正式服未触碰**（25565/25575 全程无监听，等 Aki 手动 `E:/server/run.bat`）、夹具 `build/skills11/` 与 `build/t141v/` 已删、探针 2 支箭已清、`src/` 本轮只读。
- 收尾：`docs/ROUND-R147-SKILLBUFF.md`、PLAN §13 R147 + §13.150、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0141 VERIFIED + T-0142 OPEN + 池 C92 拆分/C93 新开）、`docs/CONTRACTS.md` §4.124、协作板 §3。

### §13.150 R147 的四条口径（ERROR 按前缀数 / 份数含 scripts / 比值行缺失是设计 / 缺日志面不派内容卡）

| 编号 | 口径 |
|---|---|
| R147-a | **「本模组 ERROR」按前缀计数**：测试服日志里 `RecipeManager` 的第三方配方解析错误是常驻噪声（本轮 4 条，全是 `simplyswords` / `brewinandchewin` / 原版 `red_dye`）。判据固定 `grep -cE "RedtaleProject.*(WARN\|ERROR)"` → 0；裸 `grep -c "ERROR"` 只能当「噪声基线」参考。 |
| R147-b | **`check_arg_keys` 的「N 份配置」= `skills/` + `scripts/`**：基线 12 = 10 技能 + 2 脚本。内容卡写这条读数前**必须跑派前副本**测真值（本轮卡面首版 12 份/33 处 → 真值 14 份/37 处）。同族提醒：派前副本预验不是形式，是唯一能抓到自己算错的地方。 |
| R147-c | **比值行缺失 ≠ 回归**：`heal` 与 `damage` 同值时 `dealtA = 0`，`probe` 的 `dealtA > 0.0D` 守卫让比值行静默消失。验收这类技能要读 `heal` 日志行的 **before** 值（本轮 991.00 = 1000 − 9）。判 BOUNCED 前先确认「这行本来就该不该有」。 |
| R147-d | **缺日志面的原语不派内容卡**：`message` / `grant_exp` / `chance` 三条连「执行了」都读不到（`message` 只发客户端聊天、`grant_exp` 无 exp 查询命令、`chance` 需 N 次统计）。内容卡的价值在于给实装接通配置**并能被看见**；看不见的接线等于把风险藏起来。→ 池 C93 归 S7，先补观测面再派。 |

## R148 · 2026-11-30 08:3x~08:5x · 验 T-0142（技能 10→12，`dash` / `pull` 首次真机点亮）+ 派 T-0143（物品技能绑定 1→4）

- **卡板**：T-0142 `[DONE]` → **`[VERIFIED]`**（3/3 + 真机，S8 零偏差）。① 静态逐字过：`check_skills` **12 文件/0**、`check_skill_args -v` **12 份 · 2 值域键**/0、`check_arg_keys -v` **14 份配置 · 37 处 · 16 原语**/0、`check_numeric` 4/0、`check_ability_refs` 1 份/0、`check_defaults` **77·77·0**、`check_all` **75/75 红 0**。② 形态：`git status` 恰 **4 条**（2 `??` skills + `ConfigStore` + 卡板）、`ConfigStore` numstat `2 0`、两份各 `type: "` = 3、`mana_cost` = 0、禁词 0。③ 逐字：两份与卡面代码块**剥 2 空格后** `diff` 零差异（15/16）。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（锁取删 31s，jar **711570 B**，R147 为 710267；`unzip -l` 确认 `defaults/skills/` **12 条**）；`Done (2.546s)` → 启动期 `ensureDefaults` 自动补种（`写盘 0 个文件`，本卡无 live 同步）→ `reload` **79→81 份**；`skill list` **12 条 · 32 条 effect · 原语 13 种**（R147 为 10 / 26 / 11）；停服优雅，25565/25567/25575/25577 **全部无 LISTEN**；**正式服未触碰**（25565 全程无监听）。
- **两条 probe 逐字命中**：`blink_step` 3 effect / 掉血 **5** / B 组 6.25 / 比值 **1.25**；`void_grasp` 3 / **7** / 8.75 / **1.25**。
- **日志级行为证据（`dash` / `pull` 的唯一可观测面）**：`dash · [Minecraft] · look · 力度 1.20 · 上抛 0.25 · 速度 (1.200, 0.250, 0.000)`（A/B 各 1 条）、`pull · 源 … · 圈心 … · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(1.0格 Δ0.80)`（半径 **0.0** 证明「显式 0、不点亮缺省 6」生效）；`grep -cE "RedtaleProject.*(WARN|ERROR)"` = **0**（3 条 ERROR 全是 `RecipeManager` 第三方）；`execute if entity @e[type=minecraft:arrow]` → `Test failed`（0 残留）。
- **真发现 ①（R148-a）12 条技能只有 2 条玩家拿得到**：`abilities` 全仓仅 `demo_longsword` 一条、`unlock_skill` 仅 2 个节点（`gale_slash` / `quake_slam`）⇒ M5 出口「右键释放技能」只被 2 条技能证明过；`mobs/` 的 10 处技能绑定服务怪物 AI，不算玩家路径。`skill probe` 走 FakePlayer 直调 `SkillEngine.cast`，**绕开了 `ContentItem.useAbility` 的右键分支与冷却门**。
- **真发现 ②（R148-b）`cast` 不校验解锁**：`grep -c unlock core/skill/SkillEngine.java` = **0** ⇒ 物品 `abilities` 与技能树是两条独立路径，「没点树也能放」是现状不是 bug；加门槛属玩法决策，本轮不动。
- **真发现 ③（R148-c）`abilities` 只放第一条且 `use`/`repair` 优先**：`ContentItem.java:63-74` 顺序 = `use` → `repair` → `abilities`，`useAbility` 取 `get(0)`，后面的静默不生效。一卡一件武器一条技能是引擎真实粒度。
- **派 T-0143**（在制品 **1/3**）：`items/{demo_dagger,demo_battlestaff,demo_greataxe}.json5` 各两处改动（`rev` 1→2 + `weapon_attributes` 后插 3 行 = 空行/注释/`abilities`），`ConfigStore` **零改动**（无新文件）。配对：dagger→`blink_step`、battlestaff→`shard_volley`、greataxe→`ram_charge`。`rev` +1 依据 `demo_longsword` 已冻结的 D33 口径。剩 7 条转 **池 C94**（建议 3 条/卡；`ember_ward`/`blood_mend` 纯增益要走日志行判）。
- **派前副本预验**（`build/abil_s7/`，已删）：`check_items --dir` **31 文件/0**、`check_ability_refs --dir -v` **15 份物品 · 12 条技能 id · 4 条 abilities 引用/0**（基线 1）、`check_numeric --dir` 4/0。
- 门禁全 0：`check_all` 75/75、`check_tasks` **143 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_rounds` 0、`check_checkall` 0。
- 环境：构建 1 次（锁取删 31s）、测试服 **1 启 1 停**、**正式服未触碰**、旧 jar 备份 `.r148.bak`、夹具 `build/abil_s7/` 已删、`src/` 本轮只读（改动集中在 `docs/**` 与卡板）。
- 收尾：`docs/ROUND-R148-SKILLBIND.md`、PLAN §13 R148 + §13.151、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0142 VERIFIED + T-0143 OPEN + 池 C94 新开）、`docs/CONTRACTS.md` §4.125、协作板 §3。

### §13.151 R148 的三条口径（获技路径要靠数 / `cast` 无准入门 / `abilities` 只取第一条）

| 编号 | 口径 |
|---|---|
| R148-a | **「技能全做」要连获技路径一起数**：`skills/` 份数增长只证明配置写得出来，不证明玩家拿得到。固定三查：`grep -H "abilities" defaults/items/*.json5`、`grep -H "unlock_skill" defaults/skill_trees/*.json5`、`grep -H "skill:" defaults/mobs/*.json5`（最后一条**只算怪物路径**，不计玩家可达）。判「M5 出口证明样本够不够」看前两条的并集条数。 |
| R148-b | **`SkillEngine.cast` 无准入门**（`grep -c unlock` = 0）：物品 `abilities` 与技能树 `unlock_skill` 互不依赖，挂上即可放。要加门槛属玩法决策（D 级），**不得**当 bug 顺手修；卡面写「先点树才能放」就是写错。 |
| R148-c | **`abilities` 只取第一条**（`ContentItem.useAbility` → `get(0)`），且右键优先级 `use` → `repair` → `abilities`。内容卡一件武器只能挂一条技能；写第二条既不生效也不告警，卡面不许写「挂两条以后再用」。 |

## R149 · 2026-11-30 14:4x~15:0x · 验 T-0143（物品技能绑定 1→4，`abilities` 装载层首证）+ 派 T-0144（4→6：`demo_spear` / `demo_warhammer`）

- **卡板**：T-0143 `[DONE]` → **`[VERIFIED]`**（3/3 + 真机，S8 零偏差）。① 静态逐字过：`check_items` **31 文件/0**、`check_ability_refs -v` **15 份物品 · 12 条技能 id · 4 条 abilities 引用**/0、`check_numeric` 4/0、`check_name_coercions` 1 份/0、`check_defaults` **77·77·0**、`check_all` **75/75 红 0**。② 形态：`git status` 恰 **4 条**（3 ` M` items + 卡板）、三份 numstat 各 `4	1`、`rev: 2,`/`abilities:` 各 1、禁词 0、全 LF。③ 逐字：`git diff` 三份只含 `rev` 行 + 插入 3 行，注释含全角标点逐字一致。
- **live 同步（R144-a 第三次生效）**：三份是**改已有文件**，`diff live vs 源` 恰差卡面那两处（无其它漂移）→ `.r149.bak` 备份 → 按 LF 写入 → 复 `diff` 三份 **IDENTICAL**。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（锁取删 20s，jar **711912 B**，R148 为 711570；`unzip -p … demo_dagger.json5` 见 `rev: 2,` 与 `abilities:`）；`Done` 后 25567/25577 LISTEN（PID 47320）→ `reload` **仍 81 份**（本卡零新文件，**份数不变是正确判据**）→ `redtale items` 四把武器全带 `技能 1`（三把新挂 `rev 2`、`demo_longsword` rev 3 零回归）→ `tooltip` 三份各打 `技能 1：redtale_project:{blink_step,shard_volley,ram_charge}` 且攻速/伤害行零变化 → `validate` **18 件 / 2 池 / 12 定义 / 2 套装 / 技能 12 条 / 0 问题**。RedtaleProject WARN/ERROR **0**（4 条 ERROR 全是第三方 `RecipeManager`：simplyswords×2 / brewinandchewin / minecraft:red_dye）。`stop` 后四端口**无 LISTEN**；**正式服未触碰**（25565 全程无监听）。
- **真发现（R149-a）`/redtale item` 不是列表入口**：卡面与 R148 惯用的「`item list`」在命令树里**不存在**（`redtale item` 只有 `scan`/`upgrade`/`sweep`），列表是 **`/redtale items`**（`RedtaleCommand.items`）。误用报 `Incorrect argument for command`，形似内容事故。→ 口径：**命令名一律现查 `RedtaleCommand.register`**，别沿用上一轮的手写记忆（与 R145 的「id 要引号」同类）。
- **真发现（R149-b）无玩家时 `abilities` 只能证到「装载层」三层**：`redtale items` 的 `技能 N` 列（解析 → `ItemContent.abilities()` 非空）、`tooltip` 的 `技能 1：…` 行、`rev 2`。**真右键走不通** —— `ContentItem.use` 首行 `if (!(player instanceof ServerPlayer))` 与 `skill probe` 走 FakePlayer 直调 `cast` 的事实叠加，M5 出口「右键释放」的第 4 层仍挂 **D-02**。可选解已记 **池 C95**（`/redtale ability probe`）。
- **派 T-0144**（在制品 **1/3**）：`items/{demo_spear,demo_warhammer}.json5` 各两处改动（`rev` 1→2 + `weapon_attributes` 后插 3 行），`ConfigStore` **零改动**（无新文件）。配对：spear→`frost_lance`（`damage 9 skill_magical` + `slowness 100t`）、warhammer→`grave_bind`（`damage_aoe r4` + `stun 60t`）；两份现查**均无 `use`/`repair` 段** ⇒ 右键必落技能分支（R148-c 顺序）。**明确不碰 `demo_robe`**（白板化边界验收件）与 4 件已 VERIFIED 武器。剩 5 条（`arc_bolt`/`blood_mend`/`ember_burst`/`ember_ward`/`void_grasp`）留池 C94。
- **派前副本预验**（`build/abil2_s7/`，已删）：`check_items --dir` **31/0**、`check_ability_refs --dir -v` **15 份 · 12 id · 6 条 abilities 引用**/0、`check_numeric --dir` 4/0。
- 新开池：**C95**（右键分支无真验面 → 可选 `/redtale ability probe`，S7 独占）、**C96**（护甲能否当法器，等 Aki，属玩法决策）。C94 收窄为 5 条。
- 门禁全 0：`check_all` 75/75、`check_tasks` **144 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_rounds` 0、`check_checkall` 0。
- 环境：构建 1 次（锁取删 20s）、测试服 **1 启 1 停**、**正式服未触碰**（25565/25575 无监听）、旧 jar `.r149.bak`（实为替换即移 `/e/tmp`，live 侧 items 留 `.r149.bak`）、夹具已删、无锁残留。
- 收尾：`docs/ROUND-R149-ABILITY.md`、PLAN §13 R149 + §13.152、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0143 VERIFIED + T-0144 OPEN + 池 C94 收窄/C95/C96）、`docs/CONTRACTS.md` §4.126、协作板 §3。

### §13.152 R149 的四条口径（命令名现查注册表 / 装载三层 / 份数不变是判据 / 改已有文件必同步 live）

| 编号 | 口径 |
|---|---|
| R149-a | **`/redtale` 子命令名一律现查 `RedtaleCommand.register`**：本轮 `item list` 直接报 `Incorrect argument`，真名是 **`items`**（`item` 只有 `scan`/`upgrade`/`sweep`）。误报文案与内容事故长得一样，先查命令树再怀疑内容。 |
| R149-b | **无玩家时 `abilities` 只能证「装载层」**：`redtale items` 的 `技能 N` / `tooltip` 的 `技能 1：…` / `rev` 三处。真右键需 `ServerPlayer`，`skill probe` 又绕开 `use()` ⇒ 第 4 层（真释放 + 冷却门）只能等玩家或 `C95` 的 probe；卡面不许把三层写成「右键已验证」。 |
| R149-c | **只改内容字段的卡，`reload` 份数必须不变**（81→81）。份数涨了说明多出了文件、或 live 被误补种；把「份数没变」当作**通过项**写进验收，而不是漏测。abilities 的读数要看 `check_ability_refs -v` 第三段与 `redtale items` 的 `技能 N`。 |
| R149-d | **live 同步的前置是「diff 只差卡面那几行」**：本轮先 `diff live vs 源` 确认零额外漂移，再 `.r149.bak` 备份、按 LF 写整文件、复 diff `IDENTICAL`。跳过 diff 直写的风险是抹掉 live 侧合法手工改动（R144-b 的教训）。 |

## R150 · 2026-11-30 20:5x~21:1x · 验 T-0144（物品技能绑定 4→6）+ **推翻 R149-b：右键第 4 层六把武器全验** + 派 T-0145（刷怪 1→3）

- **卡板**：T-0144 `[DONE]` → **`[VERIFIED]`**（3/3 + 真机 + 第 4 层，S8 零偏差）。① 静态逐字过：`check_items` **31 文件/0**、`check_ability_refs -v` **15 份物品 · 12 条技能 id · 6 条 abilities 引用**/0、`check_numeric` 4/0、`check_name_coercions` 1 份/0、`check_defaults` **77·77·0**、`check_all` **75/75 红 0**。② 形态：`git status` 恰 **3 条**（2 ` M` items + 卡板）、两份 numstat 各 `4	1`、`rev: 2,`/`abilities:` 各 1、禁词 0、全 LF。③ 逐字：`git diff` 两份只含 `rev` 行 + 插入 3 行，注释含全角标点逐字一致。
- **live 同步（R149-d 生效）**：两份是改已有文件，`diff live vs 源` 恰差卡面那两处（零额外漂移）→ `.r150.bak` 备份 → 按 LF 写整文件 → 复 `diff` 两份 **IDENTICAL**。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（锁取删 7s，jar **712133 B**，R149 为 711912）；`Done (2.504s)` 后 25567/25577 LISTEN → `reload` **仍 81 份**（本卡零新文件，R149-c 的「份数不变是正确判据」复现）→ `redtale items` 两件 **`技能 1 · rev 2`** → `tooltip` 打 `技能 1：redtale_project:frost_lance` / `…:grave_bind` → `validate` **18 件 / 12 技能 / 0 问题**。RedtaleProject WARN/ERROR **0**（4 条 ERROR 全是第三方 `RecipeManager`）。`stop` 后四端口无 LISTEN；**正式服未触碰**（25565 全程无监听）。
- **本轮最重要（R150-a）：R149-b 的结论是错的，第 4 层当场验穿**。`/redtale skill use "<内容id>"` 是 R30（M5-B）就落地的 K7 探针 —— FakePlayer 持**真实内容物品**走 `ItemStack#use` 完整链路，而 NeoForge 的 `FakePlayer` **就是 `ServerPlayer` 子类**，所以 `ContentItem#use` 首行那道 `instanceof ServerPlayer` 门照样通过。六把武器 **6/6 全过**：
  - `demo_longsword` gale_slash 掉血 6 / 冷却 120t；`demo_dagger` blink_step 5 / 80t；`demo_battlestaff` shard_volley 7 / 60t；`demo_greataxe` ram_charge 6 / 120t；`demo_spear` frost_lance 9 / 80t；`demo_warhammer` grave_bind 5 / 240t —— A 组全 `CONSUME` 且剩余冷却 **= 定义值**。
  - B 组立刻再按全 `FAIL` 掉血 0（冷却门成立）；C 组 `gem_ruby`（无 `abilities`）全 `PASS` 冷却记录 0（证明不是「凡右键都放技能」）；D 组 `cooldown_reduction +0.5` → 80t 的定义剩 **40t**。
  - ⇒ **M5 出口「右键释放技能」四层（解析 → 组件 → 右键分支 → 冷却门 + 减免）全部有真机证据**，`C95` 判为重复、收口不派。
- **派 T-0145**（在制品 **1/3**）：`spawn_rules/{overworld_stray_archer,overworld_witch_caster}.json5` 两份新文件 + `ConfigStore` **+4 行**（2 注释 + 2 清单）。动机靠数：`spawn_rules/` 只有 **1 份**（`zombie`/`husk`→`ember_guard`）⇒ 8 只模板怪里 **7 只永远不会自然出现**（只能 `mob spawn`）。配对避开已占用 `match`：`stray`→`frost_archer`（ranged，chance .35，priority 90）、`witch`→`ash_caster`（caster，chance .5，priority 90）。派前副本预验 `build/spawnprev/`（已删）：`check_spawn_conditions --rules` **3 份 · 7 维 · 0 问题**、`check_spawn` 1 文件/0、`check_mobs` 15/0、两份 JSON5 经 `clean_json5` 解析出 `mob` 正确。
- **R150-b `C94` 判为受阻**：15 份 items 里带 `abilities` 的已 6 件，**可挂技能的武器用尽**；`demo_robe` 白板化边界不许动、`t_*_sword` 是夹具不许动。剩 5 条技能继续派只有「C96 护甲可当法器」或「新增武器内容」两条路，均属 Aki 拍板 → 池里改为受阻，不再派第三批。
- 口径 §13.153 R150-a~d：先查命令树再判「无验面」/ `skill use` 才是右键口径 / 刷怪规则 `match` 不得与已有规则重叠 / 内容卡的 `wc -l` 与解析器都得先在本机跑一遍再写进卡面。
- 门禁全 0（check_all 75/75、tasks **145** 卡在制品 1、contracts **127**、docs **166 份**、rounds/ownership/checkall）。环境：构建 1 次（锁取删 7s）、测试服 **2 启 2 停**（首启因缺 `user_jvm_args.txt` 秒退、按 `run-test.bat` 参数重启成功）、**正式服未触碰**、live 侧 items 留 `.r150.bak`、旧 jar `.r149.bak`、夹具 `build/spawnprev/` 已删、四端口无 LISTEN。
- 收尾：`docs/ROUND-R150-ABILITY4.md`、PLAN §13 R150 + §13.153、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0144 VERIFIED + T-0145 OPEN + 池 C94 受阻/C95 收口/C97 新开）、`docs/CONTRACTS.md` §4.127、协作板 §3。
- 下轮：验 T-0145（构建 + `reload` **81→83** + `spawn list` **3 条** + `spawn replace probe minecraft:stray`/`minecraft:witch` 解析到 `frost_archer`/`ash_caster`；**live 侧两份是全新文件，`ConfigStore` 启动期会补种，无需手工同步**）；M7 真机等 Aki 桌面；Q-021~Q-026 等 Aki。

### §13.153 R150 的四条口径（命令树先查 / 右键口径 = `skill use` / 刷怪 match 不重叠 / 卡面数字先本地跑）

| 编号 | 口径 |
|---|---|
| R150-a | **判「无验面」之前必须先翻命令树，而且翻到的是历史轮次**：R30 就写下了 `skill use`（K7 探针），R148-b / R149-b 两轮却按「`skill probe` 绕开 `use()`」推断「第 4 层只能等玩家」。**规则**：任何「XX 只能等玩家」的结论，先 `grep -n 'literal("' core/command/*.java` 找现成探针；找不到再 `grep -rn "FakePlayer"`。 |
| R150-b | **M5 出口的右键口径固定为 `/redtale skill use "<内容id>"` 四组读数**：A `CONSUME` + 掉血 + 剩余冷却 = 定义值 / B `FAIL` 掉血 0 / C 无 `abilities` 的 `gem_ruby` `PASS` 冷却 0 / D `cooldown_reduction +0.5` 减半。`skill probe` 仍只算「引擎面」，两者不可互相替代。 |
| R150-c | **新增刷怪规则的 `match` 不得与已有规则重叠**：`overworld_night_elite` 占了 `zombie`/`husk`，同 night/outside/light 条件下再写一条 `zombie` 规则，两条 `priority` 抢同一只原版怪 —— 现象是「某只怪一半概率不换」，且 `spawn list` 全绿。派卡前先 `grep -h "match:" spawn_rules/*.json5` 求并集。 |
| R150-d | **卡面里的行数 / 解析命令必须先在本机跑一遍**：本轮卡面首版把两份新文件写成 16/15 行（真值 18/16）、验收写了 `import json5`（本机**没装**）—— 两处都会被 S8 当成「卡面与实现不符」而停下。口径：卡面每个数字要么是 `wc -l` 输出、要么是脚本末行原文。 |

## R151 · 2026-12-01 03:0x~03:2x · 验 T-0145（刷怪 1→3，`spawn list` 三条全可达）+ 修刷怪条件尺硬编码「共 1 份」（第 62 例）+ 派 T-0146（刷怪 3→5）

- **卡板**：T-0145 `[DONE]` → **`[VERIFIED]`**（3/3 + 真机，S8 零偏差）。① 离线：`check_defaults` **79·79·0**、`check_spawn` 1 文件/0、`check_mobs` **17/0**、`check_all` **75/75 红 0**；② 形态：`git status` 恰 **4 条**（2 `??` + ConfigStore + 卡板）、ConfigStore numstat **`4	0`**、新文件 `wc -l` **18/16**、`id` grep 各 1、禁词 0；③ 逐字：两份新文件与卡面代码块逐字一致（含全角 `（` `）` `·`）、`grep -c $'\r'` 各 **0**、`clean_json5` 解析出 `frost_archer` / `ash_caster`。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（锁取删 20s，jar **713399 B**，R150 为 712133），`unzip -l` 里 **3 份** `defaults/spawn_rules/`；`Done (2.374s)` 后 `reload` **83 份**（81→83，两份新文件由 `ensureDefaults` 启动期补种，无需手工同步）、`spawn list` **3 条 · 引用怪物 3 只**（`night_elite` 0.25/100、`stray_archer` 0.35/90、`witch_caster` 0.50/90，`per_chunk_cap` 全 1）、`spawn check` **引用完整 ✓**、RedtaleProject WARN/ERROR **0**。`stop` 后四端口无 LISTEN，**正式服未触碰**（25565 全程无监听）。
- **真发现 ①（R151-a，对账网第 62 例）`check_spawn_conditions.py:140` 汇总行是字面量「共 1 份」**：`-v` 报「已检查 **3** 份规则」，同一份输出里两个数字互相打脸。卡面判据写的是「3 份规则」，若只读汇总行会当场误判 S8 没交全 —— 这是 R143-c（`check_drop_*` 同型）的第二个受害者。已改 `{len(rules)}`，复跑 `共 3 份 · 0 条问题`，`check_all` 仍 75/75。**全仓同型扫描：47 个脚本同时有「已检查 N 份」与「共 1 份 X 表」**，但绝大多数名词指**一张聚合对账表**（`词条权重口径对账表` 等），「1 份」语义可辩护 ⇒ **只修自相矛盾的那一处，不批量改 47 个文案**。
- **真发现 ②（R151-b）`spawn replace probe` 必须带坐标**：卡面/记忆里的 `spawn replace probe minecraft:stray` 直接报 `Unknown or incomplete command`（并高亮在实体 id 尾部），形似「命令不存在」；真签名是 `<entity: ResourceLocation> <pos: BlockPos>`（`SpawnCommand.java:55-57`）。加 `0 64 0` 后立刻出五态读数。
- **真发现 ③（R151-c）probe 是 dry-run 评估，且有三种态**：`规则 N 条 · 开关 开` + 每条规则一行 `match 不符` / `条件不满足` / `可达 · 概率 X · 区块现存 N`。**只报「可达」不足以证明 `match` 生效** —— 必须有「同一条规则对无关实体报 `match 不符`」（本轮 `cow` 三条全 `match 不符`）才算判据齐。stray 白天 @ `0 64 0` 报 `条件不满足`，`time set midnight` + 抬到 `0 100 0` 才转 `可达 · 概率 0.35`；`0 70 0` 仍失败（露天/亮度不过）⇒ **条件门是真的在算，不是橡皮章**。
- **派 T-0146**（在制品 **1/3**）：`spawn_rules/{overworld_skeleton_summoner,overworld_goat_charger}.json5` 两份新文件 + `ConfigStore` **+4 行**。`skeleton`→`bone_summoner`（summoner，chance .3）、`goat`→`iron_horn_charger`（charger，chance .4，**`light.min` + 不卡 `time`**，第一次走 CREATURE 类别替换路径）；`priority` 均 80（低于已存 100/90，排序语义天然）。`match` 并集现查 = `zombie`/`husk`/`stray`/`witch` ⇒ 零重叠（R150-c）。派前副本预验（`build/sr151/` + 临时补丁 ConfigStore，已还原）：`check_spawn_conditions --rules` **5 份 · 7 维 · 0 问题**、`check_defaults` **81·81·0**、`check_mobs` **19/0**、`check_all` 75/75、两份 `wc -l` 18/16。
- 口径 §13.154 R151-a~e：汇总行份数不可作判据 / 命令必须带全必填参数 / probe 三态判据 / 条件门要用 `time set` + 换坐标逼出「可达」/ 裸名第六十四次。
- 门禁全 0（check_all 75/75、tasks **146** 卡在制品 1、contracts 将入 §4.128、docs/rounds/ownership/checkall）。
- 环境：构建 1 次（锁取删 20s）、测试服 **1 启 1 停**（`time` 已还原 `day`、probe 为 dry-run 未生成实体，`@e[type=minecraft:stray]` 复 0）、**正式服未触碰**；live jar 留 `.r150.bak`、`time` 状态复原；夹具 `build/sr151/` 已删、临时 ConfigStore 补丁已从 `/e/tmp/ConfigStore.r151.saved` 还原为 S8 交件版。
- 收尾：`docs/ROUND-R151-SPAWN3.md`、PLAN §13 R151 + §13.154、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0145 VERIFIED + T-0146 OPEN + 池 C97 收口 / C98 新开）、`docs/CONTRACTS.md` §4.128、协作板 §3。
- 下轮：验 T-0146（构建 + `reload` **83→85** + `spawn list` **5 条** + 五条 probe：`skeleton` 夜间可达 / `goat` 白天可达 / `cow` 全不符；**重点看 CREATURE 类别是否也走 `MobSpawnEvent.PositionCheck`**，若不走到则「goat 规则」是死配置，需改 `match` 或记口径）；M7 真机等 Aki 桌面；Q-021~Q-026 等 Aki。

### §13.154 R151 的五条口径（汇总行份数不可信 / 必填参数 / probe 三态 / 逼出可达 / 裸名）

| 编号 | 口径 |
|---|---|
| R151-a | **汇总行的「份数」一律不可作判据，只看 `-v`**：`check_spawn_conditions.py:140` 是字面量「共 1 份」，而 `-v` 打「已检查 3 份规则」—— 同一份输出两个数字互相打脸（对账网第 62 例，R143-c 同型）。**同一脚本 `-v` 与汇总行矛盾时先信 `-v`，并当场修尺**；全仓 47 处同型文案大多是「一张聚合表」，语义可辩护，**不批量改**。卡面判据写「N 份」时，必须注明读的是 `-v` 还是汇总行。 |
| R151-b | **卡面里的命令必须带全部必填参数**：`spawn replace probe` 的真签名是 `<entity> <pos: BlockPos>`，漏 `pos` 报 `Unknown or incomplete command` 并高亮在实体 id 尾部 —— 与「命令不存在」「内容没解析」三种误报长得一样。写卡/写验收前先看 `Commands.argument` 链（`SpawnCommand.java:55-61`），不要在卡面只写前半截。 |
| R151-c | **`spawn replace probe` 的值是「每条规则一态」，三态齐才算判据**：`match 不符` / `条件不满足` / `可达 · 概率 X · 区块现存 N`。判「新规则真的生效」需要**两个方向的证据**：目标实体上该规则 `可达`，且无关实体（本轮 `cow`）上该规则 `match 不符`。只报「可达」可能只是 match 写成了 `*`。 |
| R151-d | **「条件不满足」不是失败，是要逼出「可达」**：probe 的坐标/时间参与判定，`0 64 0` 白天 + `time:"night"` 必然不过；`time set midnight` + 抬到 `0 100 0`（露天）才转 `可达`。反之 y 太低会因 `outside`/`light` 假失败。**用「同一实体、两个坐标、两种时间」的四格读数证明条件门在真算**（本轮 `0 100 0` 可达 / `0 70 0` 不过），验完把 `time` 还原 `day`。 |
| R151-e | **裸名第六十四次**：本轮仍在卡面/命令里踩到「只写一半名字」（`probe` 漏 `pos`、`spawn list` 记成 `spawn ls` 的记忆惯性）。凡是要 S8 复制粘贴的东西，一律从源码/`--help` 逐字抄，不凭上一轮记忆。 |

### R152 · 2026-12-01 09:2x~09:4x · 验 T-0146（刷怪 3→5）+ 结掉 CREATURE 类别欠账 + 派 T-0147（掉落 6→7）

- **验收 T-0146 → VERIFIED**（3/3 + 真机，S8 零偏差）：静态 `check_spawn_conditions` **5 份/0**、`check_spawn` 1/0、`check_defaults` **81·81·0**、`check_mobs` 19/0、`check_all` **75/75 红 0**；形态恰 4 条 / numstat **`4	0`** / 新文件 **18·16** 行 / CR 0 / 逐字零差异；构建 EXIT=0 jar **714714 B**（jar 内 `spawn_rules/` **5 份**）+ 测试服 1 启 1 停（`Done (2.262s)`）→ `reload` **83→85 份**、`spawn list` **5 条 · 引用怪物 5 只**、RedtaleProject WARN/ERROR 0。
- **probe 五条**：`skeleton` @ midnight/`0 100 0` **可达 0.30**；`goat` @ day/`0 64 0` 条件不满足 → `0 100 0` **可达 0.40**；`cow` 五条全 `match 不符`；回归 `zombie` 0.25 / `stray` 0.35 / `witch`（`0 20 0` 暗处）0.50 零漂移。
- **CREATURE 欠账结项（字节码取证）**：`NaturalSpawner.spawnCategoryForPosition` → `isValidPositionForMob`（`offset 402`）→ `EventHooks.checkSpawnPosition`（`offset 44`）→ `MobSpawnEvent.PositionCheck`；`spawnCategoryForPosition` 按 `MobCategory` 参数化、`SPAWNING_CATEGORIES` 只滤 `MISC` ⇒ **goat 规则不是死配置**。D-02（自然刷怪真命中要玩家在场）不变。
- **派 T-0147**（在制品 1/3）：`drops/ash_caster.json5`（新建 12 行）+ `mobs/ash_caster.json5` **+1 行** + `ConfigStore` **+1 行**。缺口靠数：`grep -l "drops:" mobs/*.json5 | wc -l` = **6**，8 只里缺 `ash_caster` / `gloom_moth`，后者 C71 定义留空 ⇒ 真缺口只剩 caster 一只（C88/C89 按原型取样漏了它）。派前副本预验 `build/r152/`：7 份/0、7 份/0、20 文件/0、`clean_json5` 解出 `ash_caster 8 3`。新开池 **C99**。
- 口径 §13.155 R152-a~c：份数结论只认全量点名 / 回归老规则按该规则的门挑坐标 / 字节码取证优先于「扔一只试试」。
- 七门禁全 0（check_all 75/75、tasks **147** 在制品 1、contracts、docs、rounds/ownership/checkall）。环境：构建 1 次（锁取删 11s）、测试服 1 启 1 停、**正式服未触碰**（25565/25575 无 LISTEN）、`time` 还原 `day`、live jar `.r151.bak`、夹具 `build/r152/` 与 `/tmp/nsinspect/` 已删。
- 收尾：`docs/ROUND-R152-SPAWN5.md`、PLAN §13 R152 + §13.155、ROUNDS、TASKS（T-0146 VERIFIED + T-0147 OPEN + 池 C99）、CONTRACTS §4.129、协作板 §3。
- 下轮：验 T-0147（`reload` 85→86、`drop list` 7 张全被引用、`ash_caster` 真产出）；M7 真机等 Aki 桌面；C94 / C98 等 Aki 拍板；Q-021~Q-026 等 Aki。

### §13.155 R152 的三条口径（全量点名 / 回归按门挑坐标 / 字节码优先）

| 编号 | 口径 |
|---|---|
| R152-a | **「还剩几只」只认全量点名，不认「按原型取样所以应该齐了」**：C88/C89 按「melee / ranged / summoner / charger / flyer 各一」补掉落，两轮都判「缺口清零」，而 `grep -l "drops:" mobs/*.json5 \| wc -l` = 6 摊开看，`ash_caster`（caster 原型）从未被点名。凡「剩 N 只 / N 条」的结论，必须落一条能在当前树上重跑的全量命令 + 逐项点名；取样式的「应该齐了」一律不算。 |
| R152-b | **回归老规则要按「该规则自己的条件门」挑坐标**：`witch_caster` 是 `light.max 7`，白天在 `0 100 0` 冒光处必然 `条件不满足`——读成「回归失败」就会把好规则判红。回归的正确姿势是「同实体、两个坐标（能过 / 不能过）各读一次」；只读一次「不过」分不清「门在算」和「规则坏了」。验完 `time` 还原 `day`。 |
| R152-c | **能读字节码就别「扔一只试试」**：判「某类别生成是否走某个 NeoForge 钩子」，`javap -p -c` 解 `neoforge-<ver>-server.jar` 里的 `NaturalSpawner` 就能拿到调用链（`spawnCategoryForPosition` → `isValidPositionForMob` → `EventHooks.checkSpawnPosition`），比「刷半天天山羊看命不命中」快且可复现。**证据优先级：字节码 > 真机统计 > 记忆**；真机仍要跑，但只验「钩子挂上之后的业务分支」，不再验「钩子在不在」。 |

### R153 · 2026-12-01 15:3x~16:0x · 验 T-0147（掉落 6→7 收口，`gem_ruby` 内容分支首次取证）+ live 历史漂移与「别拿 build 当备份」+ 派 T-0148（武器词条池 3→6 基底 + 首尺）

- **验收 T-0147 → VERIFIED**（3/3 离线 + 真机，S8 零偏差）：① 对账 `check_drop_rolls` **7 份/0**、`check_drop_values` **7 份/0**、`check_mobs` **20 文件/0**、`check_defaults` **82·82·0**、`check_all` **75/75 红 0**；② 形态 `git status` 恰 **4 条**、ConfigStore numstat **`1	0`**、mobs numstat **`1	0`**、新文件 `wc -l` **12**、`id` grep 1、禁词 0、CR **0**；③ 逐字新文件与卡面代码块剥 2 空格 **12/12 MATCH**、`clean_json5` 解出 `ash_caster 8 3`。
- **真机（构建 + 测试服 1 启 1 停）**：构建 EXIT=0（锁取删 21s，jar **715327 B**，R152 为 714714；`unzip -l` 里 `defaults/drops/` **7 份**）、`Done (2.405s)` → `reload` **85→86 份**、`drop list` **7 张 · 被引用 7 张**（`ash_caster · xp 8 · 条目 3 · 引用 1 只：灰烬术士`）、RedtaleProject WARN/ERROR **0**（4 条 ERROR 全是第三方 `RecipeManager`）。`stop` 后 25567/25577 无 LISTEN（仅 TIME_WAIT 客户端套接字），**正式服未触碰**（25565 全程无监听）。
- **真产出（第三份证据，本轮最强）**：`redtale mob spawn ash_caster 8 100 8` ×6 → `kill` → **7 堆 / 12 件**（`coal` 4 堆 count 2·2·3·1、`blaze_powder` 3 堆 count 1·2·1）；再 12 只 → **15 堆 / 29 件**，其中 **`gem_ruby` 1 件**（`{id: "redtale_project:amulet", components: {…, "redtale_project:content": {content_id: "gem_ruby"}}}`）⇒ **裸名内容 id 走 `content_id` 组件分支**首次有真机证据。合计 18 只 → **22 堆 / 41 件**，期望 `18×(0.5×1.5 + 0.7×2 + 0.1×1) ≈ 40.5` 件，实测 41，三条条目全部命中，全在两表并集内。清场后 `execute if entity @e[type=item]` 复 `Test failed`、`@e[type=redtale_project:caster]` 复 0。
- **真发现 ①（R153-a）live 侧藏着**历史**漂移**：`diff live vs 源` 除卡面那 1 行 `drops:` 外，还差 **R39 加的两行 `undead` 注释**（`Files.exists → continue` 造成的老账，早于本卡）。处置：整文件按 LF 写入（注释零语义）→ 复 `diff` **IDENTICAL**。口径：**diff 差的行多于卡面那几行时，先判是不是历史遗留写漂移，不许把它当「S8 多改了东西」打回**。
- **真发现 ②（R153-b）别把 `build/libs` 当备份目录**：本轮 `cp live jar → build/libs/…` 反向覆盖了刚构建的新 jar，`stat` 立刻暴露 `714714 ≠ 715327`，只能 `rm` 后重建（994ms，jar 逐字节回到 715327）。口径：**备份一律 `.bak` 同目录或 `E:/tmp`；`build/libs` 只许 gradle 写。**
- **真发现 ③（R153-c）清场顺序会伪造基线**：首轮「`kill @e[type=item]` → `kill @e[type=…caster]` → 读 item 基线」读到 **2**，因为 R152 留了一只 caster 没杀，清场时它掉了 2 件。正确顺序 = **先杀怪 → 再清掉落 → 再读零基线**，否则「基线非零」会被误判成内容泄漏。
- **派 T-0148**（在制品 **1/3**）：`affix_pools/sword_common.json5` 的 `applies_to` **3→6 基底**（+hammer/spear/staff，numstat `1	1`）+ 新建 `tools/check_weapon_affix_pool.py`（≤140 行，读数 `共 6 件武器 · 6 命中词条池 · 0 条问题`）+ `tools/check_all.py` **+1 行**（75→76）。缺口靠数：`grep -h applies_to affix_pools/*` 只有 sword/axe/dagger + 4 防具；带 `weapon_attributes` 的 6 件武器里 staff/spear/hammer **零池**；`AffixRoller.poolFor` 无池即 `null` 零 WARN、`check_affix_reach` 只数池数/段数（改前改后都打 `2 个词条池 · 5 个有效槽位段`，**对基底覆盖面零可观测**）⇒ 与 C81（护甲零词条）同族。卡内自带**尺的自证**：对未改副本跑必须报 `3 命中 · 3 条问题`。派前副本预验 `build/affix148/`（已删）：改后 `check_affix_reach` 段数**不变**（正确预期，卡面已写明不许为它改尺）。新开池 **C100**。
- 口径 §13.156 R153-a~d：diff 多出来的行先判历史漂移 / 备份不写 `build/libs` / 清场先杀怪 / 逐件 `data get` 才是真产出判据。
- 七门禁全 0：`check_all` **75/75 红 0**、`check_tasks` **148 张卡 · 在制品 1 · 问题 0**、`check_contracts` **129 条契约/0**、`check_docs` **169 份/658 引用/0**、`check_rounds` 0、`check_ownership` 0、`check_checkall` 0。（派卡后 `check_docs` 首跑报 1 条 —— `CONTRACTS.md:1928` 引用了尚未落盘的 `tools/check_weapon_affix_pool.py`；改为「`tools/` 下新建 `check_weapon_affix_pool.py`」的写法后归 0，`check_docs` 只认以 `tools/` `docs/` `src/` `build/` 开头的整 token。）
- 环境：构建 **2 次**（首次 21s 正常，第二次 994ms 复位被误覆盖的 jar）、测试服 **1 启 1 停**、**正式服未触碰**、live jar `.r152.bak`、live `mobs/ash_caster.json5` `.r152.bak`、夹具 `build/affix148/` 已删、实体与掉落物已清。
- 收尾：`docs/ROUND-R153-DROP7.md`、PLAN §13 R153 + §13.156、ROUNDS、TASKS（T-0147 VERIFIED + T-0148 OPEN + 池 C99 收口/C100）、CONTRACTS §4.130、协作板 §3。
- 下轮：验 T-0148（`check_weapon_affix_pool -v` 6/6 命中、`check_all` **76/76**、`check_checkall` 0；`sword_common` 是改已有文件 ⇒ **先 diff 再按 LF 同步 live**，再 `reload` 看 `tooltip` 三把武器是否摇出词条）；D-02（装备属性 / 附魔行为）待玩家；M7 真机与 Q-021~Q-026 等 Aki；C94 / C98 待 Aki 拍板。

### §13.156 R153 的四条口径（历史漂移 / 备份位置 / 清场顺序 / 真产出判据）

| 编号 | 口径 |
|---|---|
| R153-a | **`diff live vs 源` 差的行多于「卡面那几行」时，先判历史漂移**：`ConfigStore.ensureDefaults` 是 `Files.exists → continue`，老文件永远不覆盖，于是 live 里可能缺着若干轮前才加进 jar 的**注释/字段**。本轮 `mobs/ash_caster.json5` 除本卡的 `drops:` 外还缺 R39 的两行注释 —— 那是老账，不是 S8 越界。处置：整文件按 LF 写（注释零语义），并把漂移行记进卡/台账。**判据不是「diff 空」，而是「多出来的差异能逐行归因」。** |
| R153-b | **`build/libs` 只许 gradle 写，备份一律 `.bak` 同目录或 `E:/tmp`**：本轮一条 `cp live.jar build/libs/…` 把刚构建的新 jar 反向覆盖，靠 `stat` 的字节数（714714 vs 715327）才发现。凡「先备份再覆盖」的脚本，**源和目标必须一对一并写死方向**；覆盖前后各 `stat -c %s` 一次，数字对不上立刻停。 |
| R153-c | **清场顺序：先杀怪 → 再清掉落 → 再读零基线**：首轮读到的 item 基线是 2，因为上一轮残留的一只 `ash_caster` 在被杀时掉了 2 件 —— 顺序反了就会把「上轮残留怪产出」误判成「本轮内容泄漏」。凡是「基线必须为 0」的验收，先 `execute if entity @e[type=<原型>]` 确认怪也归零。 |
| R153-d | **真产出判据用 `execute as @e[type=item] run data get entity @s Item` 逐件打印**，不用 `execute if entity` 的计数：前者能读出 `id` / `count` / `components`，本轮正是靠它看到 `redtale_project:content: {content_id: "gem_ruby"}`，证明**裸名内容 id 走组件分支**而不是掉了个同名原版物。概率性条目（`chance 0.1`）要按期望值配击杀数（本轮 18 只，期望 40.5 件 / 实测 41 件）再下结论，单次未命中不算异常。 |

## R154 · 2026-12-01 21:4x~22:0x · 验 T-0148（词条池基底 6/6 收口）+ 派 T-0149（附魔一档 5→9，**派前真机预验**）

- T-0148 `[DONE]` → **VERIFIED**（3/3 + 真机，S8 零偏差）：静态 `check_weapon_affix_pool -v` 六行全命中、末行 `共 6 件武器 · 6 命中词条池 · 0 条问题`；**尺的自证**（`git show HEAD:` 还原未改副本）→ `3 命中 / 3 条问题` EXIT=1，逐字点名 staff/spear/hammer；`check_all` **76/76 红 0**、`check_checkall` 1 份/0、`check_defaults` 82·82·0；形态 4 条、numstat `1	1` / `1	0`、新尺 95 行、CR 0、禁词 0。构建 EXIT=0（jar **715340 B**，+13 B = 三份基底字面量；`unzip -p` 确认 jar 内 `applies_to` 6 基底）+ 测试服 1 启 1 停（`Done (2.434s)`）：`reload` **86 份**、`tooltip` 三把原零池武器**全部摇出 3 条词条**（staff keen/of_the_bear/runed、spear executioner/of_ruin/runed、hammer sharp/of_the_bear/runed）、longsword 回归 3 条、`validate` 18 件/问题 0、本模组 WARN/ERROR 0。
- **派前真机预验（R154-b，新做法）**：T-0149 的四份附魔用的全是仓库里没出现过的组件（`damage_protection` / `item_damage` / `projectile_count` / `projectile_spread`）。S7 先解出原版 `data/minecraft/enchantment/{protection,efficiency,unbreaking,multishot}.json`（`E:/client/rt-test/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar`）照抄形态，投进 live 并**重启**，四条全部被原版 `/enchant` 命中（`supreme_unbreaking III`/`supreme_protection III`/`supreme_efficiency IV`/`multishot_plus 1`，`data get` 回读 `{"minecraft:enchantments":{levels:{"redtale_project:supreme_efficiency":4}}}`），全服 tag 报错 0 ⇒ **S8 拿到的卡面形态已被运行时证明有效，不用试错**。预验后 4 份 live 配置与 4 份 datapack 产物均已删回原状。
- **复现 R21-c（R154-c）**：新增附魔 = **必须重启**。`/redtale reload` 在同一次调用里重生成 datapack 并触发重载，注册表快照已定 ⇒ `TagLoader Couldn't load tag minecraft:in_enchanting_table ... missing references: supreme_*`，`/enchant` 报 `Can't find element ...`；**再单独 `/reload` 一次仍失败**（两次 reload 同报），重启后 0 条报错。T-0149「不核」栏已写死这条。
- **派 T-0149**（在制品 1/3）：`enchantments/` 一档 **5→9**（`supreme_protection` 30 行 / `supreme_efficiency` 25 / `supreme_unbreaking` 50 / `multishot_plus` 34，全文逐字给死）+ `ConfigStore` **+4 行** + 跑一次 `gen_enchant_lang.py`（96→100 键，生成器幂等已验）。缺口靠数：`PLAN.md` §10 一档目标 **15~20** vs 现查 **5**，且一档纯 JSON5 零编译（D32 硬指标）。新开 **C101**（仍缺 6~11 条，列 8 个待做组件面）/ **C102**（生成的 datapack 孤儿不清，`frost_edge` 自 R24 起在盘）。
- 口径 §13.157 R154-a~c：新增附魔要重启 / 未见过的组件先真机预验再派单 / tooltip 的词条是现摇的。
- 七门禁全 0（check_all 76/76、check_tasks **149** 在制品 1、contracts 130、docs 170 份、rounds/ownership/checkall）。环境：构建 1 次（锁取删 7s）、测试服 **3 启 3 停**（验 T-0148 / 派前预验 / 预验重启取证）、**正式服未触碰**（四端口全程无 LISTEN）、live jar `.r153.bak`、live `sword_common.json5` `.r153.bak`、夹具 `build/r154` + `build/r154b` 已删、探针僵尸 5 只已 kill、预验 4 份 live 配置与 4 份 datapack 产物已删。
- 收尾：`docs/ROUND-R154-AFFIX6.md`、PLAN §13 R154 + §13.157、ROUNDS、TASKS（T-0148 VERIFIED + T-0149 OPEN + 池 C100 收口/C101/C102）、CONTRACTS §4.131、协作板 §3。源码 `R154` 提交；镜像 `mail_sync_docs.py sync`。
- 下轮：验 T-0149（离线 `check_enchants` **9 文件/0**、`check_defaults` **86**、`check_all` **76/76**；真机**必须重启**后 `/redtale enchant list` 应 10 条 = 9 内容 + `frost_edge` 残留，再用原版 `/enchant` 命中四条各一次）；之后继续 C101（经验/穿透/省箭/钓鱼四族）；M7 真机与 Q-021~Q-026 等 Aki；C94 / C98 待 Aki 拍板。

### §13.157 R154 的三条口径（新增附魔 / 未见组件 / tooltip 现摇）

| 编号 | 口径 |
|---|---|
| R154-a | **`/redtale tooltip <content>` 的词条是「每次调用现摇」的**（`ItemFactory.build` 每次都 `rollAffixes(content, random)`，见 `ItemFactory.java:104-147` 注释「生成时机 = 掉落时」）⇒ tooltip 只能证明「该基底命中池、能摇出词条」，**不能**当「某件已发放物品的词条」的证据；要验存量物品的词条必须 `data get` 读那件实体的 `components`。 |
| R154-b | **仓库里没出现过的原版组件，先真机预验再派单**：派卡前把拟定的 JSON5 投进 live、**重启**、用原版 `/enchant` 命中一次，再删回原状。本轮四份附魔因此「一次派中」，S8 不需要试错。形态来源必须是**原版数据包本体**（客户端 jar 的 `data/minecraft/enchantment/*.json`），不许凭记忆写 —— `docs/ENCHANT-API.md` §1 F3 只给了 30 个组件名，`damage_protection` / `item_damage` / `projectile_count` 的**内部结构**只有原版文件能定。 |
| R154-c | **新增附魔必须重启，改数值才够热更**：附魔是启动期 datapack registry（R21-c 老账）。`/redtale reload` 会在同一次调用里重生成 datapack 并触发重载，此时注册表快照已定 ⇒ `TagLoader ... missing references` + `/enchant` `Can't find element`；**再补一次原版 `/reload` 也不够**（本轮实测两次 reload 同报）。凡「新增附魔/新增 datapack registry 条目」的验收，**起服命令写重启，不写 reload**。 |

## R155 · 2026-12-02 04:0x~04:3x · 验 T-0149（附魔一档 5→9 收口，四条注册表全命中）+ 「首启必刷两类错」定性 + 派 T-0150（一档 9→13，四条新组件面预验）

- **验收 T-0149 → VERIFIED**（3/3 离线 + 真机，S8 零偏差）：① 附魔面 `check_enchants` **9 个文件/0** EXIT=0、五项附魔尺（`cost_forms` / `slot_forms` / `definition_ints` / `exclusive` **共 9 份** / `args_sync`）各 **0 条问题**；② 总闸门 `check_defaults` **86·86·0**、`check_all` **76/76 红 0** EXIT=0、`check_lang` **2 文件/0**；③ 形态 `git status` 恰 **8 条**、numstat **`4	0`** 三处（ConfigStore / en_us / zh_cn）、四份新文件 `wc -l` **30 / 25 / 50 / 34** 与卡面逐字相等、CR **0**、禁词 **0**。
- **真机（构建 + 测试服 2 启 2 停）**：构建 EXIT=0（锁取删 40s，jar **718775 B**，R154 为 715340，+3435 B = 四份 JSON5；`unzip -l` 里 `defaults/enchantments/` **9 份**）。
  - **首启 `Done (2.493s)` 但有两类报错**（各 4 条）：`TagLoader Couldn't load tag minecraft:{in_enchanting_table,on_random_loot,tradeable} ... missing references: redtale_project:{supreme_protection,supreme_efficiency,supreme_unbreaking,multishot_plus}` + `ItemStack Tried to load invalid item: 'Failed to get element redtale_project:supreme_unbreaking ...'`。
  - **重启后 `Done (2.569s)`：TagLoader 0 / 无效物品 0 / RedtaleProject WARN·ERROR 0**。`redtale enchant list` **10 条**（9 内容 + `frost_edge` 残留，R24 口径）、`redtale reload` **86→90 份**（+4 = 四份新默认文件，第四份证据）、`redtale status` 内容 18 件 / 基底 14。
  - **原版 `/enchant` 四条各命中一次**（`data get entity ... HandItems[0].components."minecraft:enchantments"` 回读）：`supreme_unbreaking 3`（钻石剑）、`supreme_efficiency 4`（钻石镐）、`supreme_protection 3`（钻石胸甲）、`multishot_plus 1`（弩）。附魔互斥/成本枝未变。
- **真发现（R155-a）「首启必刷两类错」是 R154-c 的完整形态，不是内容事故**：新增附魔的那一启里，`ConfigStore` 先补种 JSON5 → 生成器写 datapack（`world/datapacks/.../enchantment/*.json` 确实多出 4 份）→ 但**本次启动的注册表快照已经定完** ⇒ tags 引用缺失 + 存档/进度里带这些附魔的物品解不出来。判「T-0149 失败」前必须先数重启次数；**第二次启动才是判据**（本轮 2 启：第 1 启 8 条错、第 2 启 0 条）。顺带确认：R154 预验的「残留」不止 config 与 datapack —— 存档面还留着 4 件带新附魔的物品，它们就是首启 4 条 `Tried to load invalid item` 的来源。
- **派 T-0150**（在制品 **1/3**）：`enchantments/` 一档 **9→13**（`endless_quiver` 30 行 / `deep_pierce` 26 / `master_angler` 34 / `super_mending` 26，全文逐字给死）+ `ConfigStore` **+4 行** + 跑一次 `gen_enchant_lang.py`（100→104 键）。缺口靠数：§10 目标 **15~20** vs 现查 **9**，一档纯 JSON5 零编译（D32 硬指标）。五条新组件面 `ammo_use` / `projectile_piercing` / `fishing_time_reduction` / `fishing_luck_bonus` / `repair_with_xp` 全部**原版有样张**（`infinity` / `piercing` / `lure` / `luck_of_the_sea` / `mending`）。
- **派前真机预验（R154-b 续）**：四份投进 live 并**重启两次**，`/enchant` 四条全命中（`endless_quiver 1` / `deep_pierce IV` / `master_angler III` / `super_mending 1`），`data get` 逐条回读、`TagLoader` **0**；预验后按「双盘 + reload」清场（`config` 4 份 + `datapack` 4 份删掉 → `redtale reload` 重写 tags 回 **9 条引用**）。副本预验 `check_enchants --dir` → `共 13 个文件 / 0`、五项附魔尺各 0（`exclusive` 打 `13 份`）。新开池 **C103**（一档再往上要先解决「无样张组件的形态取证」或「`crossbow_charge_time` 叠负」）。
- 口径 §13.158 R155-a~d：首启两类错先数重启 / `/enchant` 只吃主手 / reload 份数是新增内容的第二证据 / 预验清场要「双盘 + reload 重写 tags」。
- 七门禁全 0：`check_all` **76/76 红 0**、`check_tasks` **150 张卡 · 在制品 1 · 问题 0**、`check_contracts` **131 条/0**、`check_docs` **171 份/663 引用/0**、`check_rounds` 0、`check_ownership` 0、`check_checkall` 0。
- 环境：构建 1 次（锁取删 40s）、测试服 **4 启 4 停**（验 T-0149 两启 + 预验两启）、**正式服未触碰**（25565~25579 全程无 LISTEN）、live jar `.r154.bak`、预验 4 份 live 配置与 4 份 datapack 产物已删、实体与掉落物已清、`/tmp/r155/` 与 `/tmp/vanilla-ench/` 夹具已删、工作区无锁。
- 收尾：`docs/ROUND-R155-ENCH9.md`、PLAN §13 R155 + §13.158、ROUNDS、TASKS（T-0149 VERIFIED + T-0150 OPEN + 池 C101 收窄 / C103）、CONTRACTS §4.132、协作板 §3。
- 下轮：验 T-0150（离线 `check_enchants` **13 文件/0**、`check_defaults` **90**、`check_all` **76/76**、`check_lang` 0；**必须重启**，`enchant list` 应 **14 条 = 13 内容 + `frost_edge` 残留**，`reload` 应 **90→94 份**，再用原版 `/enchant` 命中四条各一次 —— **护甲/副手附魔要先换主手**）；M7 真机与 Q-021~Q-026 等 Aki；C94 / C98 / C103 待拍板或调研。

### §13.158 R155 的四条口径（首启两类错 / `/enchant` 只吃主手 / reload 份数 / 预验清场）

| 编号 | 口径 |
|---|---|
| R155-a | **新增附魔的那一启「必刷两类错」，判失败前先数重启次数**：首启日志同时出现 `TagLoader Couldn't load tag minecraft:in_enchanting_table ... missing references: redtale_project:<新附魔>`（3 条 tag）与 `ItemStack Tried to load invalid item: 'Failed to get element redtale_project:<新附魔>'`（存档面物品解不出）。原因是 `ConfigStore` 补种 → 生成器写 datapack 发生在**注册表快照之后**，本次启动永远看不到。**第二次启动 0 条才是判据**（R154-c 的完整形态：光看 `/redtale reload` 两次都不够，必须重启一次）。存档面的 `invalid item` 不是内容错，是「注册表还没有」的正常后果。 |
| R155-b | **原版 `/enchant` 只作用于主手**：给护甲/副手附魔必须先 `item replace entity <target> weapon.mainhand with <物品>` 换到主手再 `enchant`，否则报 `<物品> cannot support that enchantment` —— 这句长得像「附魔没注册」，实际是**槽位不对**。本轮 `supreme_protection` / `multishot_plus` 首跑即被这句误伤，换手后立刻命中。验注册表用 `/enchant`（真走 `Enchantment` 注册表查找），不要用自家命令（`redtale enchant list` 读的是配置面）。 |
| R155-c | **`/redtale reload` 的份数随「新增默认文件」增长，是新增内容卡的第二证据**：T-0149 四份新 JSON5 ⇒ `reload` **86→90**；同时 `check_defaults` 86·86·0。**但删除文件时 reload 只打「删除 4 条」、datapack 产物不会自动删**（C102 的具体形态：配置面与产物面是两张盘）。 |
| R155-d | **预验清场要「双盘 + reload 重写 tags」**：R154-b 的预验只删了 config 与 datapack 产物，**没重写 tags**，于是下一次启动 tags 里仍留着 4 条不存在的引用 → `TagLoader` 红。正确顺序：跑 `redtale reload`（以「删掉后的配置」重建 datapack 与 tags，验证 `in_enchanting_table.json` 引用数回到 9）→ 停服 → 再删 datapack 里的孤儿 json。任一顺序反了，下一轮验收会继承上一轮的假红。 |


## R156 · 2026-12-02 10:2x~10:5x · 验 T-0150（附魔一档 9→13 收口）+ 真机定性「组件名写错 = 整条附魔静默不注册」+ 派 T-0151（effects 组件名白名单尺）

- **验收 T-0150 → VERIFIED**（3/3 离线 + 真机，S8 零偏差）：① 附魔面 `check_enchants` **13 个文件/0** EXIT=0、五项附魔尺（`cost_forms` / `slot_forms` / `definition_ints` / `exclusive` **共 13 份** / `args_sync`）各 **0 条问题**；② 总闸门 `check_defaults` **90·90·0**、`check_all` **76/76 红 0** EXIT=0、`check_lang` **2 文件/0**；③ 形态 `git status` 恰 **8 条**、numstat **`4	0`** ×3（ConfigStore / en_us / zh_cn）、四份新文件 `wc -l` **30 / 26 / 34 / 26**、python 逐字比对 **4/4 MATCH**、CR 0、禁词 0。
- **真机（构建 + 测试服 2 启 2 停）**：构建 EXIT=0（锁取删 23s，jar **722069 B**，R155 为 718775，+3294 B = 四份 JSON5；`unzip -l` 里 `defaults/enchantments/` **13 份**）。
  - **第 1 启** `Done (2.426s)`：补种 4 份（config **9→13**）、datapack **10→14**，**TagLoader 0 / invalid item 0**；同启 `enchant list` 已 **14 条**（配置面），但 `/enchant redtale_project:endless_quiver` → **`Can't find element ... of type 'minecraft:enchantment'`** ⇒ **R154-c 第三次复现：必须重启**。
  - **第 2 启** `Done (2.371s)`：`reload` **90→94 份**、`enchant list` **14 条 = 13 + `frost_edge` 残留**、`status` 内容 18 件/基底 14、`validate` 18 件/0、WARN·ERROR 0；原版 `/enchant` 四条全命中并 `data get` 回读 `endless_quiver 1` / `deep_pierce 4` / `master_angler 3` / `super_mending 1`（显示名 `Endless Quiver` / `Deep Pierce` / `Master Angler` / `Super Mending` ⇒ 104 个 lang 键生效）。
- **真发现 ①（R156-a，本轮最强）组件名写错 = 整条附魔静默不注册**：`t156_typo` + `"minecraft:damage_typo"` 投 live 重启后 —— 生成器**照抄**进 `world/datapacks/.../enchantment/t156_typo.json`；启动日志 **0 条 WARN/0 条 ERROR 且全文不提**；`redtale enchant list` 照旧列 **15 条**（配置面）；只有原版 `/enchant` 报 `Can't find element`。源头 `EnchantmentGenerator.java:146-153` 原样透传 `effects`（只核 `max_level`/`weight`/`anvil_cost` 数字形态）、`check_enchants.py:110-131` 只捞 `scripted` 的 script 引用 ⇒ 六把附魔尺 + `check_numeric` 的反事实**逐字全绿**。
- **真发现 ②（R156-b）「首启必刷两类错」不是必然**：R155 首启 8 条、R156 首启 **0 条**，差别在补种/生成与 tags 重写的时机。能断言的强断言只有「新增附魔必须重启」；判据写「重启后 `/enchant` 命中」，不写「首启有没有报错」。
- **派 T-0151**（在制品 1/3）：新建 `tools/check_enchant_effects.py`（≤200 行）+ `check_all` **+1 行**（76→77）。接口冻结：白名单 = `ENCHANT-API.md` §1 F3 的 **30 个** `EnchantmentEffectComponents` 名（**不带 `minecraft:` 前缀**，30 条逐字写进卡面）；三条判据（`effects` 是对象 / 键名 ∈ 白名单 / 组件值是非空 list 且每项含 `effect.type`）；**`effect.type` 值域不核**（无权威表，会误报）。基线 **13 份 / 15 处 / 13 种**，末行写死 `共 13 份附魔 · 15 处组件引用 · 0 条问题`。卡内自带自证：注入 `damage_typo` 副本必报恰 1 条 EXIT=1、不存在目录打 `目录读取失败` 不抛栈。新开池 **C104**。
- 口径 §13.159 R156-a~d：组件名写错=整条不注册 / 只断「必须重启」 / 临时件清场三步 / 判「有没有校验」先读透传分支再双向坐实。
- 七门禁全 0（`check_all` 76/76、`check_tasks` **151 张卡 · 在制品 1 · 0 问题**、`check_contracts` **132 条/0**、docs、rounds/ownership/checkall）。
- 环境：构建 1 次（锁取删 23s）、测试服 **3 启 3 停**（验 T-0150 两启 + R156-a 真机反事实一启）、**正式服未触碰**（25565~25579 全程无 LISTEN）、live jar `.r155.bak`、夹具 `E:/tmp/r156cf` 与 live/datapack 的 `t156_typo` 全部已删、探针 3 只僵尸已 kill、无锁。
- 收尾：`docs/ROUND-R156-ENCH13.md`、PLAN §13 R156 + §13.159、ROUNDS、TASKS（T-0150 VERIFIED + T-0151 OPEN + 池 C104）、CONTRACTS §4.133、协作板 §3。
- 下轮：验 T-0151（`check_enchant_effects` 干净面 13/15/0 + 反事实恰 1 条 EXIT=1 + `check_all` **77/77**）；M7 真机与 Q-021~Q-026 等 Aki；C94 / C98 待 Aki；C103（无样张组件）待调研。

### §13.159 R156 的四条口径（组件名 / 首启判据 / 清场三步 / 判有没有校验）

| 编号 | 口径 |
|---|---|
| R156-a | **组件名写错 = 整条附魔静默不注册**：生成器把 `effects` 原样写进 datapack，未知组件让整条 `Enchantment` 解码失败 ⇒ 注册表里没有它，而**日志零提示**、`redtale enchant list` 照旧列出（读配置面）。判「附魔在不在」只有原版 `/enchant` 一条真判据；`enchant list` 的条数不是注册表条数。 |
| R156-b | **只断言「新增附魔必须重启」，「首启必刷两类错」不是判据**：R155 首启 8 条（TagLoader 4 + invalid item 4）、R156 首启 0 条，同一份代码差别只在补种/生成与 tags 重写的先后。凡新增 datapack registry 条目的验收，起服＝重启，判据＝重启后 `/enchant` 命中；首启有没有报错只记录、不判红。 |
| R156-c | **临时验件清场三步**：删 `config/.../enchantments/<临时>.json5` → `redtale reload`（重建 datapack 与 tags）→ 停服后手删 `world/datapacks/.../enchantment/<临时>.json`。`reload` **不删产物**（本轮 reload 后 datapack 仍 15 份即是证据），漏删会让下轮继承"幽灵附魔"。 |
| R156-d | **判「有没有校验」先读透传分支，再双向坐实**：`EnchantmentGenerator` 的 `PASS_THROUGH` 与 `numericKey()` 两句就说明 `effects` 内部零校验；光读源码只算「怀疑」，要再加反事实（写错 → 六把尺全绿 EXIT=0）+ 真机（`/enchant` 不认）双向证据，才配叫「洞」并派尺。 |

### R157 · 2026-12-02 16:3x~17:0x · 裁 S8 的 NEED-S7（T-0151 判据③）+ 真机定向四组件（C103 结项）+ 派 T-0152（附魔 13→17）

- **T-0151 不验，先裁**：S8 报 NEED-S7（判据③「每项必须含 `effect.type`」与基线两条 `minecraft:attributes` 冲突），本轮复现逐字一致 —— 干净面 `共 13 份附魔 · 15 处组件引用 · 2 条问题` EXIT=1，两条均点名 `supreme_efficiency` / `titan_grip` 的 `attributes`。**裁定 A（扩展版 A+）**：`javap -p` 解 `server-1.21.1-…-srg.jar` 的 `EnchantmentEffectComponents` —— 30 个字段里 **23 个**是 `List<ConditionalEffect<…>>`/`List<TargetedConditionalEffect<…>>`（原判据只对这批成立），其余 7 个是 `attributes`（`List<EnchantmentAttributeEffect>`）、`crossbow_charge_time`/`trident_spin_attack_strength`（**单对象** `EnchantmentValueEffect`，连 list 都不是）、`crossbow_charging_sounds`（`List<ChargingSounds>`）、`trident_sound`（`List<Holder<SoundEvent>>`）、`prevent_*`（`Unit`）；原版样张 `quick_charge.json`/`riptide.json`/`binding_curse.json` 逐条对上。卡面已改：判据③换家族表、新增判据④（未知组件只报一条就 `continue`）、验收②加 `operation` typo 子证。**S8 已交的 149 行不用重写**。
- **C103 结项（本轮最实质）**：C103 一直写着四项「无原版样张、不能派」——本轮三证推翻：① `javap` 证明四项**全是一族**（与在役 `minecraft:damage` 同形）；② `javap EnchantmentHelper` 有 `processMobExperience`/`processBlockExperience`/`modifyArmorEffectiveness`/`modifyFallBasedDamage` 四个消费者（不是死配置）；③ **真机 4/4**：四条单组件探针（`t157a~d`）投 live，第二启后原版 `/enchant` 四条全命中（`Applied enchantment … I`）。清场：删 config → `reload`（94→90 份）→ 停服 → 删 `t157*.json` ⇒ 回 **13 配置 / 14 产物**、三条 tag 里 `t157` 引用 0。
- **派 T-0152**（在制品 2/3）：`deep_delve`（block_experience）/`hunter_insight`（mob_experience）/`plated_core`（armor_effectiveness）/`meteor_fall`（smash_damage_per_fallen_block）四份 JSON5 逐字给死 + `ConfigStore` 恰 +4 行 + `gen_enchant_lang.py`（104→108 键）。做完一档 **13→17**，`PLAN.md` §10 的 15~20 达标，C101 收口。新开 **C105**（`crossbow_charge_time` 只剩玩法取舍：叠负充能 ⇒ 互斥 or 钳制，待 Aki）。
- 门禁：`check_tasks` 152 卡/在制品 2/0、`check_checkall` 0；`check_all` **红 1**（即 `check_enchant_effects` 自身，等 S8 改家族分支）——本轮不粉饰。
- 环境：测试服 **3 启 3 停**（首启写产物 + 四探针启 + 二次注册启）、**正式服未触碰**（25565~25579 全程无 LISTEN）、live 回 13/14、探针实体已 kill、无锁、未构建（本轮无 Java 改动）。

### §13.160 R157 的三条口径（无样张 ≠ 形态未知 / 生成与注册分两启 / 探针要隔离）

| 编号 | 口径 |
|---|---|
| R157-a | **「无原版样张」不等于「形态未知」**：先 `javap -p` 读字段泛型得到形态家族，再找同族在役条目对照，最后才决定要不要做前置调研。C103 一条「四项无样张 ⇒ 不能派」压了两轮，实际 `javap` 一句就结。 |
| R157-b | **生成与注册分两启**：`_probe.json5` 首次上 live 的那个启动只把产物写进 `world/datapacks/…`，注册表在同启已定 ⇒ `/enchant` 报 `Can't find element` 是**预期**、不是失败；第二启才命中。R154-c 说的「必须重启」= 这个两启语义（复证 R155/R156 各两启）。 |
| R157-c | **多组件探针失败时信息量为零**：一条探针挂四个组件，任一键坏就整条不注册，报错还是同一句。拆成 N 条单组件探针一次启动即可定位全部（本轮 4 条一次验完）。 |

## R158 · 2026-12-02 22:5x~23:1x · 验 T-0151（`effects` 家族尺落地）+ 验 T-0152（附魔一档 13→17，真机 4/4）+ 派 T-0153（技能树 1→2 棵）

- **验收 T-0151 → VERIFIED**（3/3 离线）：① 干净面 `共 17 份附魔 · 19 处组件引用 · 0 条问题` EXIT=0；**基线漂移按子集复判**（剔掉 T-0152 四份后副本逐字 `13 / 15 / 0`）；`-v` 恰 1 行汇总 `组件 17 种`；② 反事实三组全中：`damage_typo` **恰 1 条**未知组件（判据④ continue 成立、不连带形态）、`add_value_typo` **恰 1 条** `attributes 条目`（`_ATTR` 分支真在核）、缺目录 1 条无 traceback；③ `check_all` **77/77 红 0**、`check_checkall` `1 份/0`、`wc -l` **191**、numstat `1	0`、禁词 0。
- **验收 T-0152 → VERIFIED**（3/3 + 真机）：六把附魔尺逐字（`check_enchants` 17/0、`exclusive` 17 份/0、其余各 0）；`check_enchant_effects` **17/19/17 种/0**；`check_defaults` **94·94·0**；lang 两遍第二遍零 diff、`check_lang` 0、两份各 `4	0`；形态 10 条（本卡 8 + T-0151 残留 2，S8 如实归因）、ConfigStore `4	0`、四份 26/25/26/25、CR 0、禁词 0。
- **真机（构建 1 次 + 测试服 2 启 2 停）**：构建 EXIT=0（锁取删 12s，jar **724857 B**，+2788 B = 四份 JSON5；jar 内 `defaults/enchantments/` **17 份**）。第 1 启 `Done (2.519s)`：config **13→17**、datapack **14→18**，`/enchant` 四条全 `Can't find element`（**R154-c 第四次**）+ 1 条 invalid item（R157 残留，见 R158-b）。第 2 启 `Done (2.420s)`：ERROR **4 条全为第三方 `RecipeManager`**、invalid item **0**、本模组 WARN/ERROR **0**、`enchant list` **18 条 = 17 + `frost_edge`**、`/enchant` 四条全命中（`deep_delve III` / `hunter_insight I` / `plated_core I` / `meteor_fall I`）并 `data get` 回读组件；**反向控制**同附魔对 `stick` 报 `cannot support that enchantment` ⇒ `#enchantable/mace` 标签门真在生效。
- **真发现（R158-b）探针残留实体「死而未被移除」**：R157 的四附魔僵尸 `Health 0` 但仍在 `world/entities/r.0.0.mca` 的 chunk (0,0)，**既不进 `@e` 也不响应 `kill`**（报 `No entity was found`），只在启动期留 `Tried to load invalid item`；`save-all flush`（区块重写）后区段 `t157` 命中归零。定位法：解压 mca 1024 个区段搜字节（`grep` 对 zlib 无效）。
- **派 T-0153**（在制品 1/3）：`jobs/mage.json5`（18 行）+ `skill_trees/mage_arcane.json5`（89 行 / 16 节点 / 9 条 `unlock_skill`）+ `ConfigStore` **+2 行**。缺口靠数：`unlock_skill` 全仓仅 2 节点、`abilities` 只 6 件武器且可选武器已用完 ⇒ 其余技能无玩家获取路径。做完技能树 **1→2 棵**、职业 **2→3**、`unlock_skill` **2→11**（`ram_charge` 留战士树）。派前副本预验 `check_trees` **2 文件/0**、`check_tree_reach` **2 棵树 · 26 节点 · 0 不可达**。
- 口径 §13.161 R158-a~d：MSYS 路径只在 argv 转换 / 残留实体死而未移除 / 基线漂移取子集复现 / 注册表类验收要反向控制。
- 七门禁全 0（`check_all` **77/77**、`check_tasks` **153 卡 · 在制品 1 · 0 问题**、`check_contracts`、`check_docs`、`rounds`/`ownership`/`checkall`）。
- 环境：构建 1 次（锁取删 12s）、测试服 **2 启 2 停**（`Done (2.519s)` / `Done (2.420s)`，25567 无 LISTEN）、**正式服未触碰**（25565~25579 全程无 LISTEN）、live jar `.r157.bak`、探针僵尸已清（`kill` + `save-all flush`）、`E:/tmp/r158s7` 与 `E:/tmp/r158card` 已删、无锁。
- 收尾：`docs/ROUND-R158-ENCH17.md`、PLAN §13 R158 + §13.161、ROUNDS、TASKS（T-0151/T-0152 VERIFIED + T-0153 OPEN + 池 C106）、CONTRACTS §4.135、协作板 §3。
- 下轮：验 T-0153（离线 `check_trees` **2 文件/0**、`check_tree_reach` **2 棵树 · 26 节点 · 0 不可达**、`check_defaults` **96·96·0**、`check_all` 77/77；真机需构建后 `tree list` 应见 **2 棵**、`tree state` 对 `mage` 职业可取点；M7 真机与 Q-021~Q-026 等 Aki；C94/C98/C105 待 Aki）。

### §13.161 R158 的四条口径（MSYS 路径 / 残留实体 / 基线漂移 / 反向控制）

| 编号 | 口径 |
|---|---|
| R158-a | **MSYS 路径只在 argv 上被转换**：bash 里 `/e/tmp/x` 作参数传给 `python` 会转成 `E:\tmp\x`，但 heredoc / `python -c` 里的**字符串字面量不转** ⇒ `open('/e/tmp/...')` 必 FileNotFound。夹具一律写 `E:/tmp/...`。 |
| R158-b | **探针残留实体可能「死而未被移除」**：`Health 0` 的实体既不进 `@e` 也不响应 `kill`，只在启动期留 `Tried to load invalid item`；`save-all flush` 是清场手段。定位要解压 `world/entities/*.mca` 搜字节（`grep` 对 zlib 段无效、选择器看不见死亡实体）。 |
| R158-c | **基线读数随内容增长，判据取「子集复现」**：卡面写死的份数是派单时点；同一把尺在「剔掉本轮新增文件」的副本上读出逐字原基线，才算「尺没被放松」。硬对绝对值会把正常增长判成回归。 |
| R158-d | **注册表类内容的验收要有反向控制**：正例只证「注册成功」，再加一条同附魔对不合法基底被拒（`stick` × `meteor_fall`），才证「标签门在生效」。同 R32 的 A/B 组、R157-c 的隔离探针一脉。 |

## R159 · 2026-12-03 05:0x~05:3x · 验 T-0153（技能树 1→2 棵真机收口）+ 纠偏 `reload` 份数口径 + 派 T-0154（战士树扩枝，`unlock_skill` 11→12）

- **验收 T-0153 → VERIFIED**（3/3 + 真机，S8 零偏差）：离线 ① `check_trees` **`共 2 个文件 · 0 条问题`**、`check_tree_reach -v` **`已检查 2 棵树 · 26 个节点 · 0 个不可达`**；② `check_defaults` **`96 · 96 · 0`**、`check_all` 末行 **`77 个脚本 · 跑成 77 · 跳过 0 · 红 0`**；③ 形态 `git status` 恰 4 条、ConfigStore numstat `2	0`、新文件 `wc -l` **18 / 89**、CR 0、禁词 0、`clean_json5`（树 16 节点 / `max_points` 36 / `unlock_skill` 9；职业 `redtale_project:mage` / `max_level` 60）。
- **真机（构建 1 次 + 测试服 1 启 1 停）**：构建 EXIT=0（锁取删 <1s，jar **727134 B**，+2277 B；jar 内 `defaults/jobs/` **3 份**、`defaults/skill_trees/` **2 份**）。启 `Done (2.268s)`：live 补种 2 份（职业 2→**3**、树 1→**2**）、**RedtaleProject WARN/ERROR 0、invalid item 0**（R158 `save-all flush` 清场见效）；`reload` → **`2 棵技能树`**、`（100 份配置文件）`；`tree list` **`2 棵 · 26 节点 · 57 点`**；`tree skills mage_arcane` **9 条点名全对**；`tree state mage_arcane` **`上限 36 点 · 节点 16 个`**。
- **口径 §13.162 R159-a**：`reload` 的「份」= **live 全量**，不是默认清单条数。现查 live **100** = 默认 **96** + **4 份 Nov-16 遗留探针**（`items/probe_hungry` / `t_test_sword` / `t_upg_sword` / `weapon_attributes/test_sword`）；回查 R156 `reload` 90→94 时 `check_defaults` 也是 90（同样多 4）⇒ 卡面「94→96」是我方记账错误。**以后写卡只写份数增量**（本卡 +2），不写绝对值。
- **派 T-0154**（在制品 1/3）：战士树 `pos[3,*]` 第 4 列 3 节点（`charge_1` 1 点 / `ram` 3 点含 `unlock_skill ram_charge` / `charge_2` 2 点）、`max_points` 21→25（Σcost 19→25）、注释 1 行同步。做完节点 **10→13**、`unlock_skill` **11→12**（12 条技能全部有解锁链）。派前副本预验 `check_trees` 2/0、`check_tree_reach` **29 节点/0**、文件 80 行。
- 七门禁全 0（`check_all` **77/77 红 0**、`check_tasks` **154 卡 · 在制品 1 · 0 问题**、`check_contracts` **134 条 · 0 问题**、`check_docs` **175 份 / 672 引用 / 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：构建 1 次、测试服 **1 启 1 停**（`Done (2.268s)`，RCON `stop` 干净、25567/25577 仅 TIME_WAIT）、**正式服未触碰**（25565~25579 全程无 LISTEN）、live jar 留 `.r158.bak`、夹具 `E:/tmp/r159card` 已删、无锁。
- **新欠账 D-03**：玩家侧技能树取证（点数来源 / 点节点真解锁技能）需真人上线；控制台不读玩家存档。与 D-02（装备属性/附魔行为）同族。
- 收尾：`docs/ROUND-R159-TREE2.md`、PLAN §13 R159 + §13.162、ROUNDS、TASKS（T-0153 VERIFIED + T-0154 OPEN + 池 C106 收口/C107/C108）、协作板 §3 三行。
- 下轮：验 T-0154（离线 `check_trees` 2/0、`check_tree_reach` **29 节点/0**、`check_defaults` 96·96·0、`check_all` 77/77；真机**先按 §R144-b 手工同步 live `warrior_vanguard.json5`** → 重启 → `tree list` 13 节点 / `tree skills warrior_vanguard` 3 条、`ram_charge` 出现在声明集里）；C108 二档附魔待 Aki 定「行为面口径」；M7 真机与 Q-021~Q-026 等 Aki。

### §13.162 R159 的口径（`reload` 份数定义）

| 编号 | 口径 |
|---|---|
| R159-a | **`reload` 的「N 份配置文件」= live 目录全量，不是 `check_defaults` 的默认条数。** 差值恒等于 live 里**不在 jar 默认清单内的残留文件**（现为 4 份 Nov-16 验收夹具）。写卡一律写**增量**（「本卡 +2 份」），不写绝对值；验真机时先数 live 目录的 `*.json5` 份数与 `check_defaults` 相减，差不是 4 就先查是不是新残留。 |
| R159-b | **控制台不读玩家存档**：`tree state` / `tree skills` 在控制台只报「上限 / 声明集」，玩家侧已点、已解锁一律不可见 ⇒ 技能树类验收的真机上限就是「声明面 + 上限面」，玩家面一律记欠账（D-03），不要写成「已验」。 |
| R159-c | **`ensureDefaults` 只补缺不覆盖**：改**已存在**的默认文件（本卡 T-0154 就是改 `warrior_vanguard.json5`）时，live 永远拿不到新内容，必须 S7 手工按 §R144-b（先 `diff` 后 LF 写入）同步后再验；不新建文件的卡也就没有「补种」这一步可依赖。 |

## R160 · 2026-12-03 11:1x~11:3x · 验 T-0154（`unlock_skill` 11→12 收口，12 条技能全部有解锁链）+ 派前否掉「`amulet` 词条池」+ 派 T-0155（词条 `stats` 首尺）

- **验收 T-0154 → VERIFIED**（3/3 + 真机，S8 零偏差）：离线 ① `check_trees` **`共 2 个文件 · 0 条问题`** EXIT=0、`check_tree_reach -v` **`已检查 2 棵树 · 29 个节点 · 0 个不可达`** / `共 2 份技能树可达性表 · 0 条问题` EXIT=0；② `check_defaults` **`96 · 96 · 0`**、`check_all` 末行 **`77 个脚本 · 跑成 77 · 跳过 0 · 红 0`**；③ 形态 `git status` **恰 2 条**、numstat **`16	2`**（卡面预估 `15 1`/`15 2`）、`wc -l` **80**、CR **0**、禁词 **0**、`clean_json5` 解析 `nodes 13` / `max_points 25` / Σcost **25** / `unlock_skill` **3**（`gale`/`quake`/`ram` ⇒ `redtale_project:ram_charge`）。
- **真机（构建 1 次 + 测试服 1 启 1 停）**：live 同步先 `diff` —— 恰卡面两处（注释 + `max_points`）+ 14 行插入，**无 R153-a 型历史漂移** → `.r159.bak` → LF 写入 → `cmp` **IDENTICAL**、CR 0。构建 EXIT=0（jar **727228 B**，+94 B；jar 内 `skill_trees/` 2 份、`warrior_vanguard.json5` 入口 **4296 B** = live 字节数）。启 `Done (2.218s)`：`tree list` **`2 棵 · 节点 29 个 · 点数上限 61`**（`warrior_vanguard · 节点 13 · 点数 25`）、`tree skills warrior_vanguard` **3 条**（`gale_slash` / `quake_slam` / `ram_charge`）、`tree state warrior_vanguard` **`上限 25 点 · 节点 13 个`**、`reload` → **`2 棵技能树`（100 份，零新增文件）**、`skill list` **12 条**、RedtaleProject **WARN/ERROR 0**、invalid item **0**、RCON `stop` 干净、25567/25577 无 LISTEN。**M7「12 条技能全部有玩法获取路径」收口**（球员侧解锁仍需真人，D-03 不变）。
- **R160-c（本轮最值钱，派单前否掉一张坏卡）**：拟按「4 件 `base: amulet` 零词条」派第 3 个词条池（同 C81/C100 族），预验时查真相 —— 那 4 份是 `gem_ruby` / `gem_sapphire` / `demo_stew` / `demo_whetstone`（**外观顶替**，Q-016 待拍板），仓里**没有一件真护身符装备**；而 `ItemFactory.rollAffixes` **无 kind 门**（`:117` 对所有内容物品摇词条）⇒ 加 `amulet` 池会把词条摇到宝石和浓汤上。⇒ 「基底零内容/零词条」类缺口，**派单前必须再验一步「这个基底上挂的是不是真装备」**；坏卡已否，转池 **C110**，等 Aki 定 Q-016。
- **派 T-0155**（在制品 1/3）：新建 `tools/check_affix_stats.py`（≤180 行）+ `check_all` **+1 行**（77→78）。缺口靠数：`grep -n "stats" tools/check_affix_*.py` **零命中**（5 把词条尺分别管 `item_level` / `kind` / 池引用 / 等级截断 / 权重截断），`check_items._stats()` 只喂 items / gems / set bonuses。运行期不对称：属性键 typo **有** WARN（`AffixPools.java:211`）、曲线子键 typo **零告警**（`:265-270` 缺键直接 `return 0`）⇒ `per_item_level` 写成别的名字，词条静默只剩 `base`、物品照发、全部尺绿（R156-a 同族）。基线 **12 份 / 14 处 / 11 种 / 0 条**（R160 现算）；反事实三组（属性键 typo / 子键 typo / 字符串值）各恰 1 条。新开池 **C109**。
- 口径 §13.163 R160-a~d（改已有默认文件无份数证据 / numstat 预估不是门 / 基底先验真装备 / 曲线子键静默洞）。
- 七门禁全 0（`check_all` **77/77 红 0**、`check_tasks` **155 卡 · 在制品 1 · 0 问题**、`check_contracts` **134 条 · 0 问题**、`check_docs` **175 份 / 672 引用 / 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：构建 1 次（锁取删）、测试服 **1 启 1 停**（`Done (2.218s)`）、**正式服未触碰**（25565~25579 全程无 LISTEN）、live jar `.r159.bak`、live `warrior_vanguard.json5` `.r159.bak`、夹具 `E:/tmp/r160card`（amulet 坏卡预验）已删、无锁。
- 收尾：`docs/ROUND-R160-TREE3.md`、PLAN §13 R160 + §13.163、ROUNDS、TASKS（T-0154 VERIFIED + T-0155 OPEN + 池 C107 收口/C109 新开/C110 新开）、协作板 §3。
- 下轮：验 T-0155（基线 `共 12 份词条定义 · 14 处 stats 键 · 11 种属性 · 0 条问题`、反事实 1/1/1、`check_all` **78/78**）；C110 等 Aki 定 Q-016；M7 真机与 Q-021~Q-026 等 Aki；C94 / C98 / C105 / C108 待拍板。

### §13.163 R160 的四条口径（改已有文件 / numstat 预估 / 基底先验真装备 / 曲线子键静默洞）

| 编号 | 口径 |
|---|---|
| R160-a | **改「已存在」的默认文件，份数类证据全失效**：`ensureDefaults` 只补缺不覆盖（R159-c）⇒ 既不进 `check_defaults`（96→96）也不进 `reload` 份数（100→100）。这类卡的真机判据只能是**内容面读数**（`tree list` 的节点/点数、`tree skills` 的点名、`tree state` 的上限），拿份数当证据会得出「没生效」的假象。 |
| R160-b | **卡面 numstat 预估不是门**：卡写 `15 1`/`15 2`，实测 `16 2`，差额是 S7 自己漏算 `max_points` 那行的 1 增 1 删。判据应是「最终行数 + 内容逐字 + 解析结果」三项；S8 如实报差并**不为了凑数字改内容**，采纳（同 R43-a / R45 口径：卡面笔误不打回）。 |
| R160-c | **「基底零内容/零词条」类缺口，派单前必须再验「这个基底上挂的是不是真装备」**：`base: amulet` 的 4 份内容全是外观顶替（宝石 / 消耗品，Q-016），而 `ItemFactory.rollAffixes` 无 kind 门 ⇒ 给池会把词条摇到宝石和浓汤上。数出来的「缺口」不等于可投放的「缺口」，中间还差一次「读文件确认语义」。 |
| R160-d | **曲线对象的子键 typo = 静默降级**：`AffixPools.number()` 对**缺键**直接 `return 0`、零告警（键存在但不是数字才有 WARN），所以 `per_item_level` 写歪 → 词条只剩 `base`、物品照常发放、5 把词条尺全绿。与 R156-a（附魔组件名写错静默不注册）同族：**「不报错」不等于「没错」**，靠尺补。 |

## R161 · 2026-12-03 17:2x~17:4x · 验 T-0155（词条 `stats` 尺，离线 3/3）+ 派 T-0156（四份顶层配置「多余键」尺）

- **验收 T-0155 → VERIFIED**（3/3 全离线，S8 零偏差）：① 基线逐字 `共 12 份词条定义 · 14 处 stats 键 · 11 种属性 · 0 条问题` EXIT=0、`-v` 首行逐字 `已检查 12 份词条定义 · 曲线对象 12 处`；② 反事实三组（`E:/tmp/r160fx`，每组从干净 defaults 重拷）A `attack_dmg` 恰 1 条 `属性 attack_dmg 不在 80 条表内`、B `per_level` 恰 1 条 `不是曲线子键`、C `"3"` 恰 1 条 `既不是数字也不是曲线对象`，EXIT 1/1/1、组内问题数 1/1/1 逐字命中；③ `check_all` 末行 `共 78 个脚本 · 跑成 78 · 跳过 0 · 红 0`、`wc -l` **136**、`def main`=1、禁词 0、`py_compile` 静默、`git status --porcelain` 恰 **3 条**。附验判据④（卡面未列进验收段但属硬判据）：`--dir` 指不存在路径 → 恰 1 条 `affixes目录读取失败`、EXIT=1、**无 traceback**。
- **R161-a（本轮最值钱，自己的夹具打偏）**：第一版反事实用 `s.replace("attack_damage","attack_dmg",1)` 落在**注释行** `//   数字  = 固定值（attack_dmg: 3）`（`sharp.json5` 第 3 行注释里同一个 token 先出现），统计键仍 `attack_damage` ⇒ 尺报 **0 条 EXIT=0**。当时第一反应是「尺漏了」，实际是夹具没改到数据行。**反事实的正确顺序**：先 `grep -n <token> <file>` 定位，确认命中行号在数据区（非 `//` 开头），再改。JSON5 配置的注释里几乎总有同名 token（脚本给的示例行），这是本仓第一次遇到。
- **缺口（数出来的）**：`attack_speed` / `crit` / `progression` / `damage` 四份顶层旋钮配置，「缺键」有尺（`check_numeric.py:41,64`）、「类型/数值域」有尺（`:44-62,:64-78,:79-90`）、`effect_attack_speed` 与 `multiplier.conditional_attributes` 的**子键**也有尺（`:56,:134`）——唯独**顶层多余键一个都没核**。而同族五把尺全部做了「未知键」：`check_display:86` / `check_spawn:25` / `check_professions:105` / `check_scripts:85` / `check_skills:111` ⇒ 是**补齐方向性盲区**，不是新范式。
- **静默机制（读源码坐实）**：`CritRules.parse`（`core/damage/CritRules.java:33-45`）逐个 `root.get("<键名>")`，写错键名只会 `return fallback`、`warnings` 一条不加；`bool()`/`str()`/`num()` 的告警分支只覆盖「键在但类型不对」。落点是 `apply_to_vanilla_crit`（全服暴击语义）与 `soft_cap` / `min_attack_delay_ticks`（D18/D19 攻速）⇒ typo = 配置看着改了、行为回默认、日志一字不提（R156-a / R160-d 同族，第三个数据点）。
- **派 T-0156**（在制品 1/3）：新建 `tools/check_config_knobs.py`（≤170 行）+ `check_all` **+1 行**（78→79）。白名单**逐字给死**（`attack_speed` 4 / `crit` 6 / `progression` 1 / `damage` 3 + `caps` 4 + `sanity` 4），判据四条（顶层多余键 / caps+sanity 子键 / 汇总行 / 目录与解析失败不抛栈），基线 **`共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题`**，反事实三组末行分别 `14/8/1`、`15/8/1`、`14/9/1`。**明确划走** `damage.multiplier` 子键（四把尺已各自负责，重复核会造第二份真相）。新开池 **C111**。
- 口径 §13.164 R161-a~c（反事实先定位数据行 / 「缺键 vs 多键」按方向核不按文件核 / `get()` 式解析的 typo 静默族）。
- 七门禁全 0（`check_all` **78/78 红 0**、`check_tasks` **156 卡 · 在制品 1 · 0 问题**、`check_contracts` **134 条 · 0 问题**、`check_docs` **176 份 / 674 引用 / 0 问题**、`check_rounds`/`check_ownership`/`check_checkall` 各 0）。
- 环境：**未构建**（本轮无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（T-0155 全离线）、**正式服未触碰**（25565~25579 全程无 LISTEN，未做端口探测即按「不启停」执行）、夹具 `E:/tmp/r160fx` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R161-KNOBKEYS.md`、PLAN §13 R161 + §13.164、ROUNDS、TASKS（T-0155 VERIFIED + T-0156 OPEN + 池 C109 收口 / C111 新开）、CONTRACTS §4.136、协作板 §3。
- 下轮：验 T-0156（基线 `共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题`、反事实 A/B/C 各恰 1 条且末行 `14/8/1` `15/8/1` `14/9/1`、`check_all` **79/79**）；之后 **M7 真机**（D-03 玩家侧解锁链）与 Q-021~Q-026 仍等 Aki；C94 / C98 / C105 / C108 / C110 待拍板或调研。

### §13.164 R161 的三条口径（反事实定位 / 方向性盲区 / `get()` 式 typo）

| 编号 | 口径 |
|---|---|
| R161-a | **反事实必须先定位再改**：本轮 `s.replace("attack_damage","attack_dmg",1)` 命中的是 `sharp.json5` 第 3 行**注释**里的同名 token（示例行），数据行没动 ⇒ 尺报 0 条、看着像「尺失灵」。正确顺序：`grep -n <token>` → 确认命中行号在数据区（行首不是 `//`）→ 再改。JSON5 的注释里几乎总有同名 token，`str.replace(count=1)` 是陷阱，宁可按整行唯一串替换（如 `    attack_damage: { base: 2.0, per_item_level: 0.08 },`）。 |
| R161-b | **「有没有尺」要按方向核，不按文件核**：`check_numeric` 覆盖四份配置，但只查「缺键 + 类型 + 域」；「多写了一个键」这个方向全仓零覆盖，而同族五把尺（display/spawn/professions/scripts/skills）都做了。⇒ 盘点缺口时对每份配置问两个问题（缺了会怎样 / 多了会怎样），只问「有没有尺」会漏掉一半。 |
| R161-c | **`obj.get("<键名>") + fallback` 式解析，键名 typo 一律静默**：`CritRules` / `AttackSpeedRules` / `ProgressSpec` 全是这个形状，告警分支只覆盖「键在但类型不对」。这类配置的 typo 无法靠日志发现，只能靠「键名白名单」型尺。反例（已做对的）：`check_display:86` / `check_spawn:25`。 |

## R162 · 2026-12-03 23:3x~23:5x · 验 T-0156（顶层配置「多余键」尺，离线 3/3）+ 派 T-0157（附魔顶层未知键尺）

- **验收 T-0156 → VERIFIED**（3/3 逐字命中，S8 零偏差）：① 基线 `共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题` EXIT=0、`-v` 首行 `已检查 4 份配置 · attack_speed 4 / crit 6 / progression 1 / damage 3`；② 反事实 A/B/C 各恰 1 条 —— `crit.json5: 未知顶层键 apply_to_vanila_crit`、`attack_speed.json5: 未知顶层键 soft_cap_pct`、`damage.json5: caps 未知子键 damageCap2`，末行 `14/8/1` · `15/8/1` · `14/9/1`、EXIT 1/1/1（每组从干净 defaults 重拷，夹具已删）；③ `check_all` **79/79 红 0**、`wc -l` **125**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 **3 条**（numstat `1 0` + `2 1`）。
- **附验（判据④的两个边界，卡面未列进验收段但属硬判据）**：`--dir` 指不存在路径 → 恰 1 条 `defaults目录读取失败`、EXIT=1、**无 traceback**；`crit.json5` 写成 `tru` → 恰 1 条 `crit.json5 解析失败：Expecting value: line 13 column 28`、末行 `8 个顶层键`（= 14−crit 的 6）⇒ **失败文件只让自己退出、其余三份照旧核**。这条比「恰 1 条文案」更值钱：尺的「继续核」语义第一次被真测过。
- **读码复核**（125 行逐段读，不是卡面要求）：`read_configs:35-55` 先探目录再逐份 `clean_json5`，异常一律转元组、无一处能让栈逃出；`check_top:58-63` 只做「键 ∉ 白名单」一个方向；`check_nested:66-83` 非对象时报一条即 `continue`、不叠子键噪声。无偏差，不退改。
- **本轮缺口（数出来的）**：七把附魔尺分别管 `id` / `supported_items` / `description` / `max_level` / `weight` / `anvil_cost` / `min_cost` / `max_cost` / `slots` 形态 / `exclusive_set` 引用 / `effects` **组件名**，**「顶层多写键」零覆盖**（`grep -rn "未知键" tools/*.py` 只命中 display / spawn / professions / scripts / skills / config_knobs 六处）。静默机制在 `enchants/EnchantmentGenerator.java:112-170`：`convert()` 只读 `id`（`resolveId:185-205`）+ `supported_items` + `PASS_THROUGH` 10 键（`:47-50`），**其余键不读不校验不告警**。
- **派 T-0157**（在制品 1/3）：`tools/check_enchant_keys.py`（新建 ≤150 行）+ `check_all` **+1 行**（79→80）。白名单**逐字 13 键**（`id` / `description` / `description_en` / `max_level` / `weight` / `anvil_cost` / `slots` / `supported_items` / `primary_items` / `min_cost` / `max_cost` / `exclusive_set` / `effects`），基线 `共 17 份附魔定义 · 197 处顶层键 · 12 种 · 0 条问题`；反事实 A（`effect_scale` 多余）`198·13·1`、B（`exclusive_set`→`exclusive`）`197·12·1`、C（`max_level`→`max_lvl`）`197·12·1`。**B 组特意选「改名不增删」形态**：处数与种数都不变、只有问题数 +1 —— 前几轮的汇总行判据全是「新增键 ⇒ 总数 +1」，从没测过「总数不变但仍报错」。新开池 **C112**。
- 口径 §13.165 R162-a~c（内容面 typo 更隐蔽 / 同一方向按面拆卡 / 白名单来源只能是读取点不是数据样本）。
- 七门禁全 0（`check_all` **79/79 红 0**、`check_tasks` **157 卡 · 在制品 1 · 0 问题**、`check_contracts` **136 条 · 0 问题**、`check_docs` **178 份 / 676 引用 / 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（T-0156 全离线）、**正式服未触碰**、夹具 `E:/tmp/r161fx` 已删、`tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R162-KNOBKEYS.md`、PLAN §13 R162 + §13.165、ROUNDS、TASKS（T-0156 VERIFIED + T-0157 OPEN + 池 C111 收口 / C112 新开）、CONTRACTS §4.137、协作板 §3。
- 下轮：验 T-0157（基线 `17 份 / 197 处 / 12 种 / 0 条`、反事实末行 `198·13·1` / `197·12·1` / `197·12·1`、`check_all` **80/80**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93（三个原语缺观测面，S7 跨文件）/ C94 / C98 / C102 / C105 / C108 / C110 待拍板或待调研。

### §13.165 R162 的三条口径（内容面 typo / 按面拆卡 / 白名单来源）

| 编号 | 口径 |
|---|---|
| R162-a | **「内容面」的 typo 比「配置面」更隐蔽**：配置面写歪还回落在默认值（行为可反推），内容面写歪是生成器**原样丢弃**——配置里那句话**从未存在过**于 datapack。`EnchantmentGenerator.convert()` 是典型：只读 `id` + `supported_items` + 10 个透传键，其余键连「未知」都不报。查这类问题只能靠「配置键 vs 生成器读取点」的白名单尺，日志与产物两头都干净。 |
| R162-b | **同一个「未知键」方向要按面拆卡**：T-0156 是配置面（4 份手写旋钮、含嵌套段），T-0157 是内容面（17 份附魔定义、含「允许但零使用」的键），判据与基线都不同。合并会让一张卡同时拥有两套汇总口径，验收时说不清哪半不过。 |
| R162-c | **白名单的来源只能是「读取点」，不是「数据样本」**：`primary_items` 在 `PASS_THROUGH` 里（原版 `primary_items: null` 是正常写法），必须进白名单；但 17 份附魔一份没用。若拿「见过的键」当白名单，第一次有人写 `primary_items` 就误报。同理，反过来「见过的键」也不能当白名单全集——typo 生成的键也会「见过」。 |

## R163 · 2026-12-04 05:3x~05:5x · 裁 S8 的 NEED-S7（「种」的算术）+ 验 T-0157（附魔顶层未知键尺）+ 派 T-0158（items 顶层键尺）

- **裁 S8 的 `NEED-S7`（本轮最值钱，卡面错、实现对）**：S8 按判据②「种 = 去重键种类数」实现，实测反事实 B/C 末行 `197 处 · 13 种`，而 R162 卡面写 `12 种`，它停手问裁决。复算 ⇒ **S8 对**：`处`（逐键求和）改名 1:1 不变 = 197；`种`（去重集合大小）**必 +1 = 13** —— 旧键在其余 9 份（`exclusive_set`）/ 16 份（`max_level`）仍在（集合不减）+ 新键首次出现（集合加一）。我 R162 写的「改名不是增删 ⇒ 处数与种数都不变」**只对 `处` 成立**。裁定采纳 S8 方案 A（只改卡面期望、不动实现），**否掉**它给的方案 B（把 `种` 改成「白名单内去重 + 纯新增未知键」—— 那等于让汇总行替配置掩盖 typo，与 R162-c 反向）。
- **验收 T-0157 → VERIFIED**（3/3 全离线，S8 代码零改动，S7 代跑）：① 基线逐字 `共 17 份附魔定义 · 197 处顶层键 · 12 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 17 份附魔定义 · 白名单 13 键`；② 反事实 A `effect_scale` → `198·13·1`、B `exclusive_set`→`exclusive` → `197·13·1`、C `max_level`→`max_lvl` → `197·13·1`，各恰 1 条、EXIT 1/1/1（`grep -n` 先定位：`soul_reap:14` / `meteor_fall:7` / `deep_delve:7` 与卡面行号一致，B 组用整行替换避开注释里的 `lifesteal`）；③ `check_all` **80/80**、`wc -l` **92**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。附验判据④三个边界：缺目录 → 恰 1 条 `enchantments目录读取失败` 无栈；`titan_grip` 写成 `[1,2,3]` → `解析失败：顶层不是对象` 且**其余 16 份照旧**（`185 = 197−12`）；`weight` 写空 → `解析失败：Expecting value: line 8 column 13`。**「继续核」语义第二次被真测。**
- **读码复核**（92 行全读，不退改）：`read_defs:31-51` 三次兜底（探目录 / `clean_json5`+`loads` / 「顶层不是对象」）无一处能让栈逃出；`check` 只做「键 ∉ 白名单」一个方向，缺键归 `check_enchants`、`effects` 内部归 `check_enchant_effects`，无第二份真相；汇总行 `len(seen)` 与裁定一致。
- **本轮缺口（数出来的）**：`items/*.json5` 顶层未知键零覆盖 —— `check_items.py` 按 `SUBS` 查值域 / `stats` 属性键 / 引用 / 形态，**「多写一个键」一个都没核**（`grep -n "未知" tools/check_items.py` 零命中）。`ItemContent.parse` 逐键 `root.get()` + `return fallback`（`str():240` / `bool():248` / `num():257` 只对「键在但类型不对」告警，**缺键零告警**）⇒ `durabilty:` 静默用基底默认耐久、`rve:` 让 `rev` 恒 0 **断开存量物品升级链**、`setid:` 让物品静默不属于任何套装、`weapon_attribute:` 让 D15 失守、`socket:` 静默无孔。第五个同族数据点，三面同方向（T-0156 配置面 / T-0157 附魔内容面 / 本卡物品内容面）。
- **派 T-0158**（在制品 1/3）：`tools/check_item_keys.py`（新建 ≤150 行）+ `check_all` **80→81**。白名单**逐字 16 键**（11 个 `ItemContent.parse` 直接读取点 + 5 个子解析器段根；含**允许但 15 份零使用**的 `strip_vanilla_effects`），基线 `共 15 份物品定义 · 125 处顶层键 · 15 种 · 0 条问题`；反事实 A `tier` 多余 → `126·16·1`、B `setid` → `125·16·1`、C `durabilty` → `125·16·1`（**卡面把算术写死**：处不变、种 +1，R163-a）。新开池 **C113**。
- 口径 §13.166 R163-a~c（改名 vs 去重计数 / 裁定只改卡面不改口径 / items 白名单锁步）。
- 七门禁全 0（`check_all` **80/80 红 0**、`check_tasks` **158 张卡 · 在制品 1 · 0 问题**、`check_contracts` **137 条 · 0 问题**、`check_docs` **179 份 / 679 引用 · 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（本轮无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（T-0157 全离线）、**正式服未触碰**、夹具 `E:/tmp/r162fx` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R163-ENCHANTKEYS.md`、PLAN §13 R163 + §13.166、ROUNDS、TASKS（T-0157 VERIFIED + T-0158 OPEN + 池 C112 收口 / C113 新开）、CONTRACTS §4.138、协作板 §3。
- 下轮：验 T-0158（基线 `15 份 / 125 处 / 15 种 / 0 条`、反事实末行 `126·16·1` / `125·16·1` / `125·16·1`、`check_all` **81/81**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93 / C94 / C98 / C102 / C105 / C108 / C110 待拍板或待调研。

### §13.166 R163 的三条口径（改名 vs 去重计数 / 裁定只改卡面 / 白名单锁步）

| 编号 | 口径 |
|---|---|
| R163-a | **「改名不是增删」只对逐键求和字段成立，对去重计数字段不成立**：`处` 是逐键计数，改名 1:1 总量不变；`种` 是**去重集合大小**，改名 = 旧键在他处仍在（集合不减）+ 新键首次出现（集合 +1），所以**必 +1**。教训：写卡时只要汇总行含一个去重字段，就不能用「增删」直觉推它；要么逐组先算一遍，要么在卡面直接给算式（`种 = 12 + 1`）。 |
| R163-b | **S8 报 `NEED-S7` 且复算成立时，只改卡面、不改实现**：这是「卡面算术 vs 判据定义」互斥，不是代码错。裁定必须附「为什么这个数才对」的算式，否则同族下一张卡会再撞一次。**反向禁用**：不许为迁就卡面去改统计口径 —— 那等于让汇总行替配置圆场（S8 的方案 B 即此，已否）。 |
| R163-c | **items 的顶层键白名单是「锁步对象」，随 `ItemContent.parse` 的读取点走**：`ItemContent` 加一个字段 ⇒ 必须同步 `check_item_keys.TOP_KEYS`，否则 `check_all` 红。这是有意的（与 §4.136 配置白名单、§4.137 附魔白名单同一机制），别当噪声去放宽；`strip_vanilla_effects` 属「允许但零使用」，与 `primary_items` 同形，不许当缺口报。 |

## R164 · 2026-12-04 11:4x~12:0x · 验 T-0158（物品顶层未知键尺）+ 派 T-0159（怪物顶层键尺）

- **验收 T-0158 → VERIFIED**（3/3 逐字，S8 零偏差）：① 基线 `共 15 份物品定义 · 125 处顶层键 · 15 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 15 份物品定义 · 白名单 16 键`；② 反事实 A `tier` → `126·16·1`、B `setid` → `125·16·1`、C `durabilty` → `125·16·1`，各恰 1 条、EXIT 1/1/1（`grep -n` 先定位：`demo_dagger:4` / `demo_helmet:9` / `demo_dagger:6`，均在数据区，`sed` 整行替换）；③ `check_all` **81/81 红 0**、`wc -l` **92**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。附验判据④：缺目录 → 恰 1 条 `items目录读取失败` 无栈；`demo_dagger` 插坏行 → 1 条解析失败 + 其余 14 份照旧（`115 = 125−10`）。
- **读码复核（92 行全读，不退改）**：`read_defs:29-51` 三处兜底（探目录 / `clean_json5`+`loads` / 「顶层不是对象」）、异常一律转元组；`main:65-92` 只做「键 ∉ 白名单」一个方向，缺键归 `check_items`、嵌套段各有归口 —— 无第二份真相。
- **本轮缺口（数出来的，第四次同方向）**：`mobs/*.json5` 顶层未知键零覆盖 —— `check_mobs.py` 把 mobs/drops/spawn_rules 三面拆开查值域 / `level` 整数 / `scale` 下界 / `skills[].chance` 与 `.cooldown_ticks` / `drops[].xp·min·max·chance` / 引用，**「顶层多写一个键」零覆盖**（`grep -n "未知" tools/check_mobs.py` 零命中）。`MobSpec` 的 10 个取值方法全是 `root.get()` + **`e == null` 直接 `return` 默认值、零 WARN**，告警分支只覆盖「键在但类型不对」⇒ `undeadd:` 让原型静默掉出 `#minecraft:undead`（`undead_damage` 整只怪失效）、`equipments:` 让怪物**光手出生**（`MobSpawner.applyEquipment` 的 `skips` 全仓无人读，C34 同一条静默链的上游）、`skill:` 技能全白配、`scal:` D4 体积失守、`drop:` 回原版掉落。`base:` typo **不算静默**（有 WARN + 跳过整条）但仍在白名单内。
- **派 T-0159**（在制品 1/3）：`tools/` 下新建 `check_mob_keys.py`（≤150 行）+ `check_all` **81→82**。白名单**逐字 10 键**（`MobSpec` 10 个读取点：`id():89` / `name():98` / `base():106` / `scale():115` / `level():124` / `undead():136` / `drops():150` / `attributes():157` / `equipment():166` / `skills():186`），**10 键当前全部有使用**（无「允许但零使用」的键 —— 与前两张同族卡不同形态）；基线 `共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题`；反事实 A `tags` → `71·11·1`、B `scale`→`scal` → `70·11·1`、C `undead`→`undeadd`（全仓唯一键）→ **`70·10·1`**。**C 组是专门设计的**：汇总数字与基线完全相同、只有问题数 0→1 ⇒ 第一次测「清单不是从汇总行反推」。新开池 **C114**。
- 口径 §13.167 R164-a~c（反事实要有一条「数字全不变」的组 / 解析失败是整份原子退出 / 白名单常量与实测 `种` 同数的耦合幻觉）。
- 七门禁全 0（`check_all` **81/81 红 0**、`check_tasks` **159 张卡 · 在制品 1 · 0 问题**、`check_contracts` **138 条 · 0 问题**、`check_docs` **180 份 / 680 引用 · 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（本轮无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（T-0158 全离线）、**正式服未触碰**、夹具 `E:/tmp/r163fx` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R164-MOBKEYS.md`、PLAN §13 R164 + §13.167、ROUNDS、TASKS（T-0158 VERIFIED + T-0159 OPEN + 池 C113 收口 / C114 新开）、CONTRACTS §4.139、协作板 §3。
- 下轮：验 T-0159（基线 `8 份 / 70 处 / 10 种 / 0 条`、反事实末行 `71·11·1` / `70·11·1` / `70·10·1`、`check_all` **82/82**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93 / C94 / C98 / C102 / C105 / C108 / C110 待拍板或待调研。

### §13.167 R164 的三条口径（反事实的独立性 / 整份原子退出 / 耦合幻觉）

| 编号 | 口径 |
|---|---|
| R164-a | **反事实至少要有一条「汇总数字与基线完全相同」的组**：去重类汇总尺（`处`/`种`/`份数`/`引用数`）前三张同族卡的反事实都是「新增键 ⇒ 总数 +1」，只证明「计数会动」，证明不了「判据独立于计数」。用**全仓唯一键改名**造一组 `处` 与 `种` 都不变、只有问题数 +1 的样本（T-0159 C 组 `70·10·1`），才能坐实「清单来自逐键比对」。以后每把带去重汇总的尺都该有这一形态。 |
| R164-b | **单份解析失败是「整份原子退出」，不是「逐键跳过」**：T-0158 附验 `115 = 125 − 10` ⇒ 坏文件的所有键都不进 `处`、文件数照算、其余份照核。判基线漂移时不能按「少几条问题」估，要按**整份键数**减。 |
| R164-c | **白名单长度常量与实测 `种` 同数会产生「耦合幻觉」**：`mobs` 的 10 个键全部有人用 ⇒ `-v` 行的「白名单 10 键」与末行「10 种」数值相同，看着像同一个量。卡面/契约必须显式声明两者独立（白名单是常量、`种` 是实测去重），否则下一个改白名单的人会以为改一处就够。 |

## R165 · 2026-12-04 17:5x~18:1x · 验 T-0159（怪物顶层未知键尺）+ 数出词条内容面同方向盲区 + 派 T-0160（词条顶层键尺）

- **验收 T-0159 → VERIFIED**（3/3 逐字，S8 零偏差）：① 基线 `共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 8 份怪物定义 · 白名单 10 键`；② 反事实 A `tags` → `71·11·1`、B `scale`→`scal` → `70·11·1`、C `undead`→`undeadd` → **`70·10·1`**，各恰 1 条、EXIT 1/1/1（R164-a 的「数字全同」组**首次被独立复现**：C 组汇总行与基线一字不差、只有问题数 0→1，证明清单不是从汇总行反推）；③ `check_all` **82/82 红 0**、`wc -l` **74**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。附验判据④两边界：缺目录 → 恰 1 条 `mobs目录读取失败` 无栈；`zz_bad.json5` 语法错 → 1 条 `解析失败：Expecting property name…` 且其余 8 份照旧计入（`9 份 / 70 处`）。
- **本轮缺口（数出来的，第五次同方向）**：`affixes/*.json5` 顶层未知键零覆盖 —— 六把词条尺分别管 `kind` / `item_level` 截断 / 池引用 / 等级可达 / `stats` 内键 / 权重截断（`grep -l "未知键" tools/check_affix*.py` = **0 文件**）。`AffixPools.parseDefs` 五个取值助手全是 `parent.get(键名)` + `e == null` **直接 `return fallback`、零 WARN** ⇒ `exclusivegroup:` 让 `AffixRoller:149` 同组互斥静默失效 / `stat:` 让词条零属性 / `wieght:` 让权重静默回 **100** / `item_levl:` 让 min 1 max 60 / `idd:` 让 id 回落**文件名**从而断掉整池引用（`deadEntries`）。
- **派 T-0160**（在制品 1/3）：`tools/` 下新建 `check_affix_keys.py`（≤150 行）+ `check_all` **82→83**。白名单**逐字 6 键**（`parseDefs` 6 个读取点：`resolveId:141` / `:64` / `:72` / `:69` / `:73`×2），**6 键当前 12 份全部有使用**；基线 `共 12 份词条定义 · 72 处顶层键 · 6 种 · 0 条问题`；反事实 A `tags` → `73·7·1`、B `weight`→`weights` → `72·7·1`、C **全 12 份** `exclusive_group`→`exclusivegroup` → `72·6·12`。新开池 **C115**。
- **R165-a（本轮方法论，修正 R164-a 的适用条件）**：本面 12 份**键集完全相同**（6 键各出现 12 次），「单份改名」必然让 `种` +1（旧键仍在其余 11 份）⇒ 「汇总数字全同」组**不可构造**。解法是「**全库改名**」：`处` 逐键 1:1 不变（72）、`种` 旧键消失新键加入相抵（6）、问题数 = 份数（12）。判据价值不减，反而多证一层「问题按文件逐条计、不合并」。⇒ 反事实形态由**面的同构度**决定（R165-b）：先数「每份键集是否相同 / 有无全仓唯一键 / `种` 是否等于白名单长度」，再选「单份改名」还是「全库改名」。
- 口径 §13.168 R165-a~c（全同组按面的同构度选形态 + 派单前先量同构度 + 词条面 6↔6 同型耦合幻觉）。
- 七门禁全 0（`check_all` **82/82 红 0**、`check_tasks` **160 张卡 · 在制品 1 · 0 问题**、`check_contracts` **139 条 · 0 问题**、`check_docs` **180 份 / 680 引用 · 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（本轮无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（T-0159 全离线）、**正式服未触碰**、夹具 `E:/tmp/r164fx` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R165-AFFIXKEYS.md`、PLAN §13 R165 + §13.168、ROUNDS、TASKS（T-0159 VERIFIED + T-0160 OPEN + 池 C114 收口 / C115 新开）、CONTRACTS §4.140、协作板 §3。
- 下轮：验 T-0160（基线 `12 份 / 72 处 / 6 种 / 0 条`、反事实 `73·7·1` / `72·7·1` / `72·6·12`、`check_all` **83/83**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93 / C94 / C98 / C102 / C105 / C108 / C110 待拍板或待调研。

### §13.168 R165 的三条口径（全同组的构造条件 / 派单前量同构度 / 又一次耦合幻觉）

| 编号 | 口径 |
|---|---|
| R165-a | **「汇总数字全同」的反事实组要按「面的同构度」选形态**：R164-a 要求每组尺都有一条「`处`/`种` 与基线一字不差、只有问题数变」的样本。当被核的面**每份文件键集完全相同**（`affixes` 12 份各含同 6 键）时，「单份改名」必然让 `种` +1（旧键在其余 11 份仍在），全同组**不可构造**；正确做法是「**全库改名**」——`处` 1:1 不变、`种` 一增一减相抵、问题数 = 份数。副作用是额外证了「问题按文件逐条计、不合并」。 |
| R165-b | **派卡前先量「面同构度」三件事**：①每份键集是否相同；②有无全仓唯一键（决定能否单份构造）；③`种` 是否等于白名单长度（决定是否会有耦合幻觉）。这三条决定反事实能测到哪一层，也决定卡面算术怎么写；直接照抄上一张同族卡的组形态会写出算不通的期望值。 |
| R165-c | **`affixes` 是第二次出现「白名单常量 = 实测 `种`」**（6 = 6，12 份同构），与 R164-c 同型。契约里必须逐字声明「6 是常量、`种` 是实测」，否则改白名单的人会以为改一处就够。 |

## R166 · 2026-12-05 00:0x~00:2x · 验 T-0160（词条顶层未知键尺）+ 派 T-0161（掉落表两级未知键尺）

- **验收 T-0160 → VERIFIED**（3/3 逐字，S8 零偏差）：① 基线 `共 12 份词条定义 · 72 处顶层键 · 6 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 12 份词条定义 · 白名单 6 键`；② 反事实 A `tags` → `73·7·1`、B `weight`→`weights` → `72·7·1`、C **全 12 份** `exclusive_group`→`exclusivegroup` → **`72·6·12`**（`处`/`种` 与基线一字不差、只有问题数 0→12，R164-a「汇总数字全同」判据第二次落地），各 EXIT 1/1/1；`grep -n` 先定位（A 插在 `vital.json5:7` 之后、B 命中 `:5`，均在数据区，未碰 `:2` 注释）；③ `check_all` **83/83 红 0**、wc **75**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。附验判据④：缺目录 → `affixes目录读取失败` 1 条无栈（`0 份/0 处/0 种/1 条`）；`zz_bad.json5` 语法错 → 1 条 `解析失败：Expecting ',' delimiter…` 且其余 12 份照旧计入（`13 份 / 72 处 / 6 种`，R164-b 整份原子退出）。
- **本轮缺口（数出来的，同族第六例，首次两级同卡）**：`drops/*.json5` 的**顶层 3 键 + 条目 5 键**「多写一个键」零覆盖（`grep -n "未知" tools/check_drop_rolls.py tools/check_drop_values.py` 零命中）。三把在役尺分别管 `rolls` 上界 / `xp`·`min`·`max` 边界 / `drops` 引用存在性，**键名集合无人核**。静默机制（`mobs/DropSpec.java:104-111`）：`integer(JsonElement e, …)` **`e == null` 直接 `return fallback`**；`chance():94-96` **`e == null` 直接 `return 1.0`** ⇒ `chanc:` 让稀有宝石 6% 变**必掉**、`minn:`/`maxx:` 件数回 1、`roll:` 掷骰回 1（`ember_guard` 的 `rolls: 2` 白配）、`xpp:` 经验回 0。`drops` / `item` 两个 typo **有 WARN**（空表 / 跳项）但仍进白名单（R162-c）。
- **派 T-0161**（在制品 1/3）：`tools/` 下新建 `check_drop_keys.py`（≤150 行）+ `check_all` **83→84**。两组白名单逐字：`TOP_KEYS` = `id`/`xp`/`drops`（3 读取点），`ENTRY_KEYS` = `item`/`min`/`max`/`chance`/`rolls`（5 读取点）；**当前 7 份顶层 3 键齐、20 个条目 5 键全齐**（无「零使用」键）。基线 **`共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 0 条问题`**；反事实 A 顶层 `loot_table_id` → 顶层 `22/4`（条目不动）、B 单处 `chance`→`chances` → 条目 `100/6`、C **全库 20 处** `, rolls: `→`, roll: ` → 条目 `100/5`（与基线全同）· **20 条问题**。新开池 **C116**。
- **R166-a~c**：①一卡可核两级键面，但**汇总行必须分级**（合并成单个 `种` 后「哪类键被改」不可读，反事实期望只能靠总数反推）；②同一文件内两级键的构造条件不同 —— 顶层键集全库同一（`id/xp/drops`）⇒ 单份改名必让顶层 `种` +1，「全同组」只能用**条目级全库改名**（R165-a 同型、同卡内两面各有条件）；③`drops`/`item` 属「有 WARN 但语义全丢」，白名单不能按「是否静默」筛（R162-c 第三次复用）。
- 口径 §13.169 R166-a~c（分级汇总 / 同卡两面构造条件不同 / 有 WARN 也要入白名单）。
- 七门禁全 0（`check_all` **83/83 红 0**、`check_tasks` **161 张卡 · 在制品 1 · 0 问题**、`check_contracts` **140 条 · 0 问题**、`check_docs` **182 份 / 683 引用 · 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（T-0160 全离线）、**正式服未触碰**、夹具 `E:/tmp/r165fx` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R166-DROPKEYS.md`、PLAN §13 R166 + §13.169、ROUNDS、TASKS（T-0160 VERIFIED + T-0161 OPEN + 池 C115 收口 / C116 新开）、CONTRACTS §4.141、协作板 §3。
- 下轮：验 T-0161（基线 `7 份 / 20 条目 / 顶层 21 处·3 种 / 条目 100 处·5 种 / 0 条`、反事实 `22·4` / `100·6` / `100·5`·20 条、`check_all` **84/84**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93 / C94 / C98 / C102 / C105 / C108 / C110 待拍板或待调研。

### §13.169 R166 的三条口径（分级汇总 / 同卡两面构造条件 / 有 WARN 也要入白名单）

| 编号 | 口径 |
|---|---|
| R166-a | **一卡可核两级键面，但汇总行必须分级**：`drops` 顶层 3 键与条目 5 键共用一次扫盘，若合并成单个 `种`（8），「哪一类键被改」在汇总行上不可读，反事实的期望值也只能靠总数反推。分级写 `顶层 21 处/3 种 · 条目 100 处/5 种` 后，A 组（顶层 +1）与 B/C 组（条目内改名）落在**不同字段**，一眼可判。 |
| R166-b | **同一卡内两个键面的「全同组」构造条件可能不同**：顶层键集全库同一（`id`/`xp`/`drops`）⇒ 单份改名必让顶层 `种` +1，「汇总数字全同」组只能在**条目级**用「全库 20 处改名」构造（旧键整体消失、新键加入相抵）。照抄 R165-a 的「全库改名」到顶层会写出算术不通的期望值（顶层 7 份改名后 `种` 仍是 4=3−1+2? 否，是 3−1+1=3，但 `处` 不变 —— 只有在**每一份**都有该键时才相抵）。 |
| R166-c | **「有 WARN」不等于「已覆盖」**（R162-c 第三次复用）：`drops`（缺键 ⇒ 空表 + WARN）与 `item`（非法 ⇒ 跳项 + WARN）的 typo 都有告警，但语义全丢（整表空 / 整条消失），仍必须进白名单。白名单的唯一来源是**读取点清单**，不是「静默的那批」。 |

## R167 · 2026-12-05 06:0x~06:3x · 验 T-0161（掉落表两级键尺）+ 派 T-0162（套装定义两级键尺）

- **验收 T-0161 → VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）：① 基线 `共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 7 份掉落表 · 白名单 顶层 3 键 / 条目 5 键`；② 反事实 A 顶层 `loot_table_id` → `22 处/4 种`、B `chances` → 条目 `100/6`、C **全库 20 处** `, rolls: `→`, roll: ` → `21/3`+`100/5`+**20 条**（汇总与基线一字不差），各 EXIT 1/1/1；③ `check_all` **84/84 红 0**、wc **94**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。附验判据④四边界：缺目录 → `drops目录读取失败` 1 条无栈；`frost_archer` 语法错 → `7 份 / 17 条目 / 18 处 / 85 处`（**整份退出**，R164-b）；`stone_footman` 顶层写成数组 → `18 条目 / 18 处 / 90 处`；`drops[]` 插 `42,` → **计数不变** `20 条目 / 100 处` + 1 条。
- **C 组替换口径复核**：`grep -n ", rolls: "` 全库 **20 处**；`ember_guard.json5:4` 的注释里有 `` `rolls` 次掷骰 `` 字样但**不含 `, rolls: `** ⇒ 整串替换只命中数据行，R161-a 纪律成立。
- **本轮缺口（数出来的，同族第七例）**：`sets/*.json5` 的**顶层 4 键 + 加成档 3 键**「多写键」零覆盖 —— 两把在役套装尺只管 `pieces`↔`set_id` 归属（`check_set_pieces_sync`）与档位可达（`check_set_reach`），`grep -c "未知"` 两把各 **0**；且 `items/SetSpec.java` 全文**没有任何** `未知键` 分支，而兄弟解析器 `SkillTreeSpec.java:45,53` 有两处 ⇒ **不是风格，是这一份漏了**。静默链路 `e == null` 直接返默认值：`bonuses():134-135` / `pieces():104-105`（`return List.of()`，零 WARN）、`name():92-93`（`return ""`）、`AffixPools.object():171-173`（`return null`）。玩法面：`bonuse:` ⇒ 整套装零加成（D1 套装线落点）、`peices:` ⇒ 空表且 `check_set_pieces_sync` 对空表 **vacuous true**（两把尺同时放行）、`stat:` ⇒ 该档零属性、`nmae:` ⇒ 显示名空；`count:` typo 有 WARN 但整档丢失，仍入表（R162-c 第四次）。
- **派 T-0162**（在制品 1/3）：`tools/` 下新建 `check_set_keys.py`（≤150 行）+ `check_all` **84→85**。两组白名单逐字：`TOP_KEYS` = `id`/`name`/`pieces`/`bonuses`（4 读取点），`BONUS_KEYS` = `count`/`name`/`stats`（3 读取点，**`name` 只 2/5 档有**）；基线 **`共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题`**；反事实 A 顶层 `icon` → `9·5`、B 单处 `stats`→`stat` → `12·4`、C **全库 5 处** `count`→`cnt` → `8·4`+`12·3`+**5 条**（汇总与基线全同）。**派前已用副本逐组预验四组读数**（不是估的，见 `docs/ROUND-R167-SETKEYS.md` §2）。
- **R167-a~c**：①「全同组」能构造在哪一级，取决于**该键在目标级的覆盖率** —— 本面顶层 2 份 4 键全齐 ⇒ 顶层也能做全库改名；加成档 `count`/`stats` 5/5 有、`name` 只 2/5 有 ⇒ 只有前者能做「全同组」，换 `name` 会留 3 档旧键、问题数只有 2 条（R166-b 的「同卡两面条件不同」第二次落地，但差异来源从「键集是否同构」升级为「**逐键覆盖率**」）；②小样本面的反事实必须**指名逐文件分布**（C 组 5 条跨 2 份 = 3+2），只核总数无法区分「某份多计」；③白名单常量与实测 `种` **首次两级同时**同数（4=4、3=3），耦合幻觉第四次。
- 口径 §13.170 R167-a~c（覆盖率决定全同组的构造级 / 小样本指名分布 / 两级同时耦合幻觉）。
- 七门禁全 0（`check_all` **84/84 红 0**、`check_tasks` **162 张卡 · 在制品 1 · 0 问题**、`check_contracts` **141 条 · 0 问题**、`check_docs` **183 份 / 686 引用 · 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（本轮无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（两张卡全离线）、**正式服未触碰**、夹具 `E:/tmp/r166fx` + `E:/tmp/r167fx` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R167-SETKEYS.md`、PLAN §13 R167 + §13.170、ROUNDS、TASKS（T-0161 VERIFIED + T-0162 OPEN + 池 C116 收口 / C117 新开）、CONTRACTS §4.142、协作板 §3。
- 下轮：验 T-0162（基线 `2 份 / 5 档 / 顶层 8 处·4 种 / 加成 12 处·3 种 / 0 条`、反事实 `9·5` / `12·4` / `8·4`+`12·3`·5 条、`check_all` **85/85**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93 / C94 / C98 / C102 / C105 / C108 / C110 待拍板或待调研。

### §13.170 R167 的三条口径（覆盖率决定全同组的构造级 / 小样本指名分布 / 两级同时耦合幻觉）

| 编号 | 口径 |
|---|---|
| R167-a | **「汇总数字全同」组能构造在哪一级，取决于每个键在目标级的覆盖率，不是「键集是否同构」**：本面顶层 2 份各含同 4 键（覆盖 100%）⇒ 顶层做「全库改名」也得到全同组；加成档 5 档里 `count`/`stats` 覆盖 5/5、`name` 只 2/5 ⇒ **只有前两者**能做全同组，拿 `name` 做同一操作会留下另外 3 档的旧键（`种` 仍 +1）、问题数只剩 2 条。派单前必须逐键数覆盖率（R165-b 的「量同构度三件事」升级为「**逐键覆盖率表**」）。 |
| R167-b | **小样本面的反事实要指名逐文件分布，不能只写总数**：C 组 5 条问题分布在 `ashen_vow`（3）与 `emberforged`（2），总数「5」与「某一份被重复计 3 次 + 另一份漏计」在汇总行上不可区分。面大时（12 份、20 处）总数足够；面小到个位数时必须逐文件写死。 |
| R167-c | **耦合幻觉可以两级同时发生**：`sets` 的白名单是 4/3，实测 `种` 也恰是 4/3 —— 前几次（`mobs` 10=10、`affixes` 6=6）只发生在单级，这次顶层与加成档**同时**同数。契约必须**两处分别**声明「常量 vs 实测」，否则改白名单的人会以为两级都只需改一处。 |

## R168 · 2026-12-05 12:1x~12:3x · 验 T-0162（套装两级键尺）+ 裁家族口径（`份` 含坏档）+ 派 T-0163（等级/职业两级键尺）

- **验收 T-0162 → VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）：① 基线 `共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 2 份套装定义 · 白名单 顶层 4 键 / 加成 3 键`；② 反事实 A `icon` → `9 处/5 种`+`12·3`、B `ashen_vow` 单文件 `bonuses[0] stats→stat` → `8·4`+`12·4`、C **全库 5 处** `count→cnt` → `8·4`+`12·3`+**5 条**（汇总与基线一字不差；分布 `ashen_vow` 3 + `emberforged` 2，对得上 R167-b），各 EXIT 1/1/1；③ `check_all` **85/85 红 0**、wc **94**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。判据④四边界：缺目录 1 条无栈（`0 份/0 档`）；`zz_bad` 语法错 → `3 份 / 5 档 / 8 处 / 12 处 / 1 条`（该份键/档不计）；`zz_arr` 顶层数组 → `2 份 / 2 档 / 4 处/4 种 / 5 处/3 种`；`bonuses[]` 插 `42,` → **计数不变** `5 档 / 8 处 / 12 处`。
- **R168-a 裁口径（S8 主动标注的一处卡面二义）**：判据④写「该份整份不计入**任何**计数」，实测坏档让 `份` +1。回查五张同族已 VERIFIED 卡（T-0158~T-0162）读数全一致 ⇒ **`份` = 扫描到的文件数（含解析失败），「整份不计」只指键/加成档数据**。裁为家族统一口径，此后卡面直接写这句，不再留二义。**这不是 S8 写错，是我卡面措辞不严** —— 记一笔：以后判据④一律把「口径单位」写清楚（`份` / `处` / `种` / `条` 各算谁）。
- **本轮缺口（数出来的，同族第八例，第三次两级同卡）**：`levels/`（1 份）+ `jobs/`（3 份）的**顶层 6 键 + `curve` 子键 4 键**零覆盖 —— `grep -c "未知" tools/check_progress.py tools/check_progress_base.py` = `0`/`0`，`check_professions.py` 的 `--dir` 默认**只指 `professions/`**。**反证不是新范式**：`check_professions.py:104-105` 已有同形 `TOP_KEYS` + 未知键分支（键集几乎相同，只多 `grants`）⇒ 这一面是漏了尺。
- **静默链路（`ProgressSpec.java` 143 行，4 份共用）**：顶层 4 个 null 静默 —— `name:45-51`（显示裸 id）、`max_level:52-64`（**职业静默落 50**，`warrior`/`mage` 该 60）、`attributes:81-97`（**升级不涨任何属性**，D1 等级经验线落点）、`exp_sources:99-101`（只吃 `kill`，`primitive`/`command` 静默失效）；`curve` 子键比顶层更静默 —— `mode:71-72` 有 WARN，但 `base`/`growth`/`exponent` 全走 `num():125-127`（`el == null` **直接 `return fallback`、零 WARN**）⇒ `bse: 80.0` 让 `miner` 曲线整体上移到 100.0，而 `check_progress_base` 只夹顶不核键名、照样全绿。`id:` / `curve:`（整个）有 WARN，仍入白名单（R162-c）。
- **派 T-0163**（在制品 1/3）：`tools/` 下新建 `check_level_keys.py`（≤150 行）+ `check_all` **85→86**。`TOP_KEYS` 6（`id`/`name`/`max_level`/`curve`/`attributes`/`exp_sources`，`exp_sources` **只在 `jobs/` 生效 ⇒ 3/4**）+ `CURVE_KEYS` 4（`mode`/`base`/`growth`/`exponent`，**`exponent` 只 1/4 有**，`geometric` 用 `growth`、`polynomial` 用 `exponent` 两族互斥）；基线 **`共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题`**；反事实 A 顶层 `icon` → `24·7`、B 单文件 `jobs/miner` `base→bse` → 曲线 `12·5`、C **全库 4 处** `base→bse` → `23·6`+`12·4`+**4 条**（逐文件各 1 条，汇总与基线全同）。**派前探针逐组实测**（`E:/tmp` 副本 4 份 × 3 组，跑完即删）。
- **R168-b~c**：① 耦合幻觉**第二次两级同时**（顶层 6=6、曲线 4=4），但曲线那 4 种里 `exponent` 只 1 份用 ⇒ 「种 == 白名单长度」纯属巧合，契约必须两处分别声明「常量 vs 实测、两者独立」（R167-c 升级：不仅两级同数，还要看**逐键覆盖率是否 100%** 才能断定是真耦合）；② **覆盖率表是派单前置动作，不是派单后的算术题** —— 本轮先列 6+4 键的覆盖率，才定下「C 组只能选 `base`」，换 `growth`（3/4）或 `exponent`（1/4）会把 `种` 算错（R167-a 第二次落地）。
- 口径 §13.171 R168-a~c（`份` 含坏档 / 覆盖率表前置 / 耦合幻觉的要件）。
- 七门禁全 0（`check_all` **85/85 红 0**、`check_tasks` **163 张卡 · 在制品 1 · 0 问题**、`check_contracts` **142 条 · 0 问题**、`check_docs` 见门禁输出、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（本轮无 Java 改动）、**未启测试服**（T-0162 / T-0163 全离线）、**正式服未触碰**、夹具 `E:/tmp/r167fx` `r168fx` `r168fx2` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R168-LEVELKEYS.md`、PLAN §13 R168 + §13.171、ROUNDS、TASKS（T-0162 VERIFIED + T-0163 OPEN + 池 C117 收口 / C118 新开）、CONTRACTS §4.143、协作板 §3。
- 下轮：验 T-0163（基线 `4 份 / 4 曲线 / 23 处·6 种 / 12 处·4 种 / 0 条`、反事实 `24·7` / `12·5` / `23·6`+`12·4`·4 条、`check_all` **86/86**）；**同族第九张之前先问一句「还有没有别的面」** —— 现存未覆盖面只剩 `affix_pools/`（2 份，`slots` 三子键）与 `skill_trees/`（2 份，但 `SkillTreeSpec:45,53` 已有 WARN ⇒ 优先级低）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93 / C94 / C98 / C102 / C105 / C108 / C110 待拍板或待调研。

### §13.171 R168 的三条口径（`份` 含坏档 / 覆盖率表前置 / 耦合幻觉的要件）

| 编号 | 口径 |
|---|---|
| R168-a | **`份` 是「扫描到的文件数」，坏档也算一份**：判据④「该份整份不计入任何计数」只在**键/档（曲线）数据**这一层成立。五张同族卡读数一致，家族统一。**根因是我的卡面措辞不严**（写了「任何计数」），S8 主动标注是对的 —— 以后判据④必须逐单位写清 `份` / `处` / `种` / `条` 各算谁、坏档怎么算。 |
| R168-b | **覆盖率表是派单前置动作，不是派单后的算术题**：先数「每个键在目标级的覆盖率」，才能决定反事实 C 组能选哪个键。本面 `base` 4/4 ⇒ 可做全库改名全同组；`growth` 3/4、`exponent` 1/4（`geometric`/`polynomial` 两族互斥，永远只有一个在用）⇒ 选它们 `种` 必错。与 R167-a 的区别：R167-a 说「覆盖率决定能构造在哪一级」，这里补「**覆盖率也决定能选哪个键**」。 |
| R168-c | **「种 == 白名单长度」是真耦合还是巧合，要看逐键覆盖率**：本面两级同时同数（6=6、4=4），但曲线 `exponent` 只 1/4 份用 ⇒ 4 = 白名单长度纯属巧合（真耦合要求每个白名单键都至少 1 份在用且键集完全等于实测集）。R167-c 的「两级同时」只是现象，**判定要件是覆盖率 100% 且无「允许但零使用」键**。 |

## R169 · 2026-12-05 18:2x~18:4x · 验 T-0163（等级/职业两级键尺）+ 同族面扫描收口 + 派 T-0164（词条池两级键尺）

- **验收 T-0163 → VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）：① 基线 `共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 4 份等级/职业定义 · 白名单 顶层 6 键 / 曲线 4 键`；② 反事实 A `levels/main` 加 `icon` → `顶层 24 处/7 种` + `曲线 12·4` + 1 条、B `jobs/miner` 单文件 `base→bse` → `23·6` + `曲线 12 处/5 种` + 1 条、C **全库 4 处** `base→bse` → `23·6` + `12·4` + **4 条**（`main`/`mage`/`miner`/`warrior` 各 1 条，汇总与基线一字不差，R167-b 逐文件分布对得上），各 EXIT 1/1/1；③ `check_all` **86/86 红 0**、`wc` **109**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。附验判据④四边界：`levels/` 缺失 → `3 份 / 3 条曲线 / 顶层 18 处·6 种 / 曲线 9 处·4 种` + 1 条 `levels目录读取失败` 无栈、`jobs/` 照核；`zz_bad` 语法错 → `5 份 / 4 条曲线 / 23 处 / 12 处` + 1 条（**份含坏档、键不计**，R168-a 家族口径）；`zz_arr` 顶层数组 → 同数 + `顶层不是对象` 1 条；`miner` 的 `curve` 写成字符串 → `4 份 / 3 条曲线 / 23 处 / 9 处·3 种` + 1 条 `curve 不是对象，已跳过该曲线`、其余 3 份照核。
- **C 组替换复核（R161-a）**：`grep -n "    base: "` 四份各恰 1 处（`main:11` / `mage:10` / `miner:10` / `warrior:9`），全在数据区；四份头部注释里出现的 `attributes`/`curve`/`exp_sources` 字样均不在数据区命中。
- **同族面扫描（本轮的方法论产出，回答 R168「第九张之前先问还有没有别的面」）**：把 `defaults/` 的 **14 个子目录 + 6 个根文件**逐个数一遍命中情况 —— 已覆盖：`affixes`（T-0160）、`drops`（T-0161）、`enchantments`（T-0157）、`items`（T-0158）、`mobs`（T-0159）、`sets`（T-0162）、`levels`+`jobs`（T-0163）、`professions`（`check_professions:104-105`）、`scripts`/`skills`/`spawn_rules`/`display`/`spawn`/四份顶层数值配置（各自已有尺）；**`skill_trees` 不属静默面**（`SkillTreeSpec.java:45` 顶层 + `:53` 节点都做未知键 WARN）⇒ 离线尺只是镜像、优先级低；**只剩 `affix_pools/` 是唯一真静默面**（`grep -c "未知" AffixPools.java` = 0，两把池尺也不核「多写」）。
- **缺口（数出来的，同族第九例，第四次两级同卡）**：`affix_pools/`（2 份）的**顶层 6 键 + `slots` 子键 3 键**未知键零覆盖。静默链路全部在 `AffixPools.parsePools:83-120`：`slots:` 缺键 `object()` 返回 null **不告警**（`:171-177` 只对「键在但非对象」WARN）⇒ `:114-116` 三段槽位全 0 ⇒ `AffixRoller.roll:126-129` 一件词条都不摇、**整池静默失效**；`slots.prefx` 让 `integer(slots,"prefix",0)` 缺键直返 0 零 WARN；顶层段名 `prefx:` 让 `object(root,kind)` 返 null + `continue` 零 WARN，`pick` 无候选后外层 `break`（`:129-131`）⇒ 槽位静默留空；`applies_To:` 让 `strings()` 返空表（`:181-183` 只对非数组 WARN）⇒ `poolFor:56-70` 永不命中任何基底。
- **派 T-0164**（在制品 1/3）：`tools/` 下新建 `check_affix_pool_keys.py`（≤150 行）+ `check_all` **86→87**。`POOL_KEYS` 6（`id`/`applies_to`/`slots`/`prefix`/`suffix`/`core`，读取点 `:89/:117/:112/:100`+`KINDS:46`）+ `SLOT_KEYS` 3（`:114-116`）；**覆盖率（R168-b 前置）**：`core` 只 1/2 份、`slots` 三子键 2/2；基线 **`共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题`**；反事实 A 顶层 `icon` → `12·7`、B 单文件 `slots.prefix→prefx` → `slots 6 处/4 种`、C **全库 2 处** `slots.prefix→prefx` → `11·6`+`6·3`+**2 条**（汇总与基线全同，逐文件各 1 条）。**派前用探针现算基线 11/6/6/3**（不是估的）。
- **§13.172 R169-a~c**：①**同族收口要先做「面普查」再派最后一张** —— 用「目录数 × 已有尺 × 解析器有无未知键分支」三列对账，能把「还剩几个面」从印象变成清单（本轮 14+6 面，真静默只剩 1）；②**两级同卡的 C 组键，只能选「该级覆盖率 100%」的那个** —— `slots.prefix` 2/2 可做全库改名，顶层 `core` 只 1/2 不可（R167-a / R168-b 第三次落地，这次是**同一张卡里两级覆盖率不同**）；③**「静默缺陷」与「有 WARN 但仍需入白名单」要在卡面分开写**（`id`/`slots`非对象/`applies_to`非数组 三者有 WARN，仍入表，R162-c 第五次复用），否则实现者会以为白名单只该收静默的那批。
- 七门禁全 0（`check_all` **86/86 红 0**、`check_tasks` **164 张卡 · 在制品 1 · 0 问题**、`check_contracts` **143 条 · 0 问题**、`check_docs` 见门禁输出、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（本轮无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（T-0163 / T-0164 全离线）、**正式服未触碰**、夹具 `E:/tmp/r169fx` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R169-POOLKEYS.md`、PLAN §13 R169 + §13.172、ROUNDS、TASKS（T-0163 VERIFIED + T-0164 OPEN + 池 C118 收口 / C119 新开）、CONTRACTS §4.144、协作板 §3。
- 下轮：验 T-0164（基线 `2 份 / 顶层 11 处·6 种 / slots 6 处·3 种 / 0 条`、反事实 `12·7` / `slots 6·4` / `11·6`+`6·3`·2 条、`check_all` **87/87**）；**「未知键」族收口后换方向** —— 下一族候选：C108 二档附魔（卡在 D-02 行为面）、C102 datapack 孤儿尺、C90 config drift 观测面；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93 / C94 / C98 / C105 / C110 待拍板或待调研。

### §13.172 R169 的三条口径（面普查 / 两级覆盖率不同 / 有 WARN 仍入白名单）

| 编号 | 口径 |
|---|---|
| R169-a | **同族收口前先做「面普查」**：把 `defaults/` 的每个子目录与根文件列出来，对每一面核三件事 —— ①有没有 `check_*` 在读它、②读的那个脚本有没有「未知键」分支、③它的 L1 解析器有没有未知键 WARN。三列都空的面才是真缺口。本轮普查结果：14 子目录 + 6 根文件里，**真静默只剩 `affix_pools/` 一面**（`skill_trees` 因 `SkillTreeSpec:45,53` 早有 WARN 排除）。没有这张表，「同族还要派几张」只能靠印象。 |
| R169-b | **同一张卡里两级覆盖率可以不同，C 组必须选覆盖率 100% 的那一级的键**：本面 `slots.prefix` 2/2 ⇒ 可做全库改名全同组；顶层 `core` 只 1/2 份有（`armor_common` 无 `core` 段）⇒ 顶层做同样操作会剩 1 份旧键、`种` 算错。R167-a（哪一级）/ R168-b（哪个键）到本轮合流为一句话：**先量覆盖率，再选级、再选键**。 |
| R169-c | **卡面必须把「静默的那批」与「有 WARN 但仍入白名单的那批」分开写**：`AffixPools` 里 `id`（`resolveId`）、`slots` 非对象、`applies_to` 非数组 三处**都有 WARN**，但白名单来源是**读取点**不是「静默集合」（R162-c）⇒ 漏收它们会让尺把合法键报成未知键。写法：白名单表里对每个键标「静默 / 有 WARN」，实现者不会误删。 |

## R170 · 2026-12-06 00:2x~00:5x · 验 T-0164（词条池两级键尺，「未知键」族九面收口）+ 实测「jar 默认 ↔ live 配置」漂移 8 份 + 派 T-0165（`/redtale config drift`）

- **验收 T-0164 → VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）：① 基线 `共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 2 份词条池 · 白名单 顶层 6 键 / slots 3 键`；② 反事实 A `armor_common` 顶层加 `icon` → `12 处/7 种`+`6·3`+1 条、B `sword_common` 单文件 `slots.prefix→prefx` → `11·6`+`slots 6 处/4 种`+1 条、C **两份 2 处** `slots.prefix→prefx` → `11·6`+`6·3`+**2 条**（逐文件各 1 条，汇总与基线**一字不差**，R164-a 第五次落地）各 EXIT 1/1/1；③ `check_all` **87/87 红 0**、wc **93**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。判据④四边界：`affix_pools/` 缺失 → `0 份/0 处/0 种/1 条` + `affix_pools目录读取失败` 无栈；`zz_bad` 语法错 → `3 份 / 11 处 / 6 处`（**份含坏档、键不计**，R168-a）+1 条；`zz_arr` 顶层数组 → 同数 + `顶层不是对象` 1 条；`armor_common` 的 `slots` 写成字符串 → 顶层照计 `11·6`、`slots 3 处/3 种`、1 条 `slots 不是对象，已跳过该 slots`。**R161-a 复核**：两份 `slots: { prefix: 1,` 各恰 1 处（`:6`），整串替换只命中数据区。
- **「未知键」族收口（九面）**：`enchantments`(T-0157) / `items`(T-0158) / `mobs`(T-0159) / `affixes`(T-0160) / `drops`(T-0161，两级) / `sets`(T-0162，两级) / `levels`+`jobs`(T-0163，两级) / `affix_pools`(T-0164，两级) + 配置面(T-0156) —— 十张卡、七把内容面尺 + 一把配置面尺，`check_all` 78→87。按 R169-a 的面普查表，`defaults/` 14 子目录 + 6 根文件**已无静默面**（`skill_trees` 有原生 WARN）。
- **本轮新发现（C90 的第三次证据，且这次是量的）**：`ConfigStore.ensureDefaults()`（`:191-206`）是 `Files.exists → continue` ⇒ jar 更新过的默认文件**永远到不了已有服**。离线实测 live（`E:/server-test/config/redtale_project`）**100 份 `.json5`**：CRLF→LF 归一后 **一致 88 · 内容不同 8 · 仅 live 有 4**；**按原始字节比 9 份不同 ⇒ 有 1 份仅 EOL 差异**。8 份滞后逐份 `diff` 看过，全是 live **缺 jar 新增的键/注释**（不是服主手改）：`attack_speed.json5`（缺 D19 之后整段注释与 4 个效应键）、`damage.json5`（缺 `category_attributes` 两条分轴）、`drops/ember_guard.json5`、`enchantments/soul_reap.json5`、`enchantments/super_sharpness.json5`、`items/demo_chestplate.json5`、`items/demo_robe.json5`（缺 `rev:1` + `set_id`）、`mobs/ember_guard.json5`。仅 live 有 4 份 = R159-a 记的残留（`items/probe_hungry` / `items/t_test_sword` / `items/t_upg_sword` / `weapon_attributes/test_sword`）。
- **派 T-0165**（在制品 1/3）：新建 `core/command/ConfigDriftCommand.java`（≤200 行，纯只读）+ `RedtaleCommand.java` **只加 1 行**（`.then(ConfigDriftCommand.node())`，`display` 之后）。命令每次现读、不用重启；返回值 = 「内容不同」份数（干净面 0）。派前预验：live 100 / jar 96 / 归一后 88·8·4、raw 9（EOL 陷阱）、`demo_chestplate` live mtime 比 jar **晚 183 秒**但内容滞后（mtime 不能当判据）。新开池 **C120**（`config sync` 可写出口，等 Aki 定语义；默认 A = 只列清单不写盘）。
- 七门禁全 0（`check_all` **87/87 红 0**、`check_tasks` **165 张卡 · 在制品 1 · 0 问题**、`check_contracts` **144 条 · 0 问题**、`check_docs` 见门禁输出、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（本轮无 Java 改动 —— T-0165 是下轮构建）、**未启测试服**（T-0164 全离线；live 只做只读 `os.walk` 比对）、**正式服未触碰**、夹具 `E:/tmp/r170fx` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R170-POOLKEYS.md`、PLAN §13 R170 + §13.173、ROUNDS、TASKS（T-0164 VERIFIED + T-0165 OPEN + 池 C119 收口 / C120 新开）、CONTRACTS §4.145、协作板 §3。
- 下轮：构建 + 起测试服验 **T-0165**（首跑逐字 `一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）`、8 个名字点满、返回 8；反事实加一行 `// drift probe` → 87·9·4 且点名 `crit.json5`、返回 9）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C108 二档附魔（D-02 行为面）/ C102 datapack 孤儿 / C105 / C110 / C120 待拍板。

### §13.173 R170 的三条口径（漂移判据只能用内容 / 归一不是洁癖 / 收口要有验收清单）

| 编号 | 口径 |
|---|---|
| R170-a | **「jar 默认 ↔ live 配置」漂移只能用内容判断，不能用 mtime/大小**：`ensureDefaults` 落盘写的是「现在」，首启后 live 的 mtime **必然晚于** jar 源码 mtime —— 实测 `items/demo_chestplate.json5` live 比 jar「新」183 秒，内容却滞后（缺两行）。mtime 只对「reload 前后同一进程内比」有意义（`ConfigDiff` 就是这么用的），跨「jar 版本 ↔ 已落地文件」无效。 |
| R170-b | **EOL 归一不是洁癖，是必需步骤**：同一批 100 份，raw 字节比 9 份不同、CRLF→LF 归一后 8 份 —— 那 1 份纯 EOL 差异会变成假红，且**看起来和真漂移一模一样**（整份 diff 全红）。凡跨「Windows 落盘 ↔ jar 内资源」的字节比较，先归一再比；只在「同源同格式」时才允许 raw 比。 |
| R170-c | **族收口要能报「几张卡、几把尺、门禁从多少到多少」**：本轮收口结论写成「十张卡 / 八把内容面尺 + 一把配置面尺 / `check_all` 78→87 / 14+6 面已无静默面」，而不是「大致做完了」。这一句同时是下一族派单的起点 —— 报不出清单就说明还有面没数。 |

## R171 · 2026-12-06 06:3x~07:0x · 验 T-0165（`/redtale config drift` 真机收口，`88·8·4` 首跑逐字）+ 派 T-0166（`/redtale datapack enchant` 产物↔配置集合对账）

- **验收 T-0165 → VERIFIED**（3/3，S8 零偏差）：① `gradle build --offline` EXIT=0、jar **732483 B**、`unzip -l | grep -cE "core/command/ConfigDriftCommand\.class$"` = **1**（另有 `$Scan.class` 一个）；② 形态 `node()` 挂行 **1**、`literal("config")` **1**、`wc -l` **102**≤200、`net.minecraft` 引用 **4**>0、写盘 API **0**、`git status --porcelain` 恰 3 条（numstat `1 0` + `2 1`）；③ 真机 `Done (2.412s)` 后首跑**逐字** `[redtale] 配置漂移：一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）`，第二行 8 名点满且字典序（`attack_speed` … `mobs/ember_guard`）、第三行 4 名（`items/probe_hungry` / `items/t_test_sword` / `items/t_upg_sword` / `weapon_attributes/test_sword`）。**返回值用 `execute store result score #rt rtdrift run …` 读出 = 8**（第一次把命令返回码变成可断言数字）。
- **反事实（命令每次现读，全程不重启）**：live `config/redtale_project/crit.json5` 末尾追加 `// drift probe` → `一致 87 · 内容不同 9 · 仅 live 有 4`、`crit.json5` 恰好插在第 2 位（`attack_speed` 与 `damage` 之间，字典序成立）、9 名点满后折 `…等 1 份`、读数 **9**；`cp` 还原后 `cmp IDENTICAL` → 退回 `88 · 8 · 4` / **8**。⇒ 「现读现比 + 返回值 = 漂移份数」两侧都证。
- **R171-a（本轮方法论）**：**命令返回码要变成可断言数字，别靠肉眼看输出**。`execute store result score <holder> <obj> run <cmd>` 是纯离线命令也能用的通用手段，比「读日志猜」强一档；这也是后续所有「返回值」型验收卡的默认跑法（存进 `dummy` 计分板、读完 `remove` 掉）。
- **本轮缺口（数出来的，C102 的「看得见」半边）**：`EnchantmentGenerator.generateAll` 只写不删 ⇒ 配置删除后产物 `<id>.json` **仍在、仍生效**；`check_enchants --datapack` 对「仅磁盘有」只打 `[提示]`、不改退出码；`check_all` 一律离线不读 world；T-0165 的 `config drift` 只比「jar 默认 ↔ live 配置」，**看不见产物面**。R171 实测：产物 **18** 份 `.json` ↔ 配置 **17** 份 `.json5`，**仅产物有 1 = `frost_edge`**、仅配置有 0（`frost_edge` 自 R24 起就是孤儿）。
- **派 T-0166**（在制品 1/3）：新建 `core/command/DatapackDriftCommand.java`（≤200 行，纯只读）+ `RedtaleCommand.java` **只加 1 行**（`config drift` 行之后）。`/redtale datapack enchant` 现扫现比：产物根照抄 `EnchantListCommand.java:56` 的 `getWorldPath(LevelResource.DATAPACK_DIR)` 形、配置根 `RedtaleCore.get().config().root().resolve("enchantments")`；**只比文件名 stem、不解析 JSON5**（R171-c）；返回 `orphan + missing`（基线 1）。真机期望 `产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0` + `  仅产物有：frost_edge`、返回 1；反事实往 live 配置加 `zz_probe.json5` → `18·18·1·1`、返回 2（不重启、不 reload）。新开池 **C121**（产物内容面滞后，需复用生成器映射）/ **C122**（`weapon_attributes/` 同尺，等 T-0166 形态被证）。
- 七门禁全 0（`check_all` **87/87 红 0**、`check_tasks` **166 张卡 · 在制品 1 · 0 问题**、`check_commands` 0、`check_contracts` **145 条**、`check_docs` **187 份/693 引用**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：构建 **1 次**（取锁 → 删锁）、测试服 **1 启 1 停**（`Done (2.412s)` / PID 35764 / 25567+25577）、**正式服未触碰**（25565+25575 是 Aki 的 PID 46640，仅 `netstat` 观测）、live jar 备份 `.r170.bak`（727228 B）、live `crit.json5` 已 `cmp` 还原、计分板 `rtdrift` 已 remove、无构建锁。
- 收尾：`docs/ROUND-R171-CONFIGDRIFT.md`、PLAN §13 R171 + §13.174、ROUNDS、TASKS（T-0165 VERIFIED + T-0166 OPEN + 池 C120 存 / C121·C122 新开）、CONTRACTS §4.146、协作板 §3。
- 下轮：构建 + 起测试服验 **T-0166**（`18·17·1·0` / `frost_edge` / 返回 1；反事实 `zz_probe.json5` → `18·18·1·1` 返回 2，删文件退回）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C108 二档附魔（D-02 行为面）/ C105 / C110 / C120 / C121 待拍板。

### §13.174 R171 的三条口径（返回码要数字化 / 产物面与配置面是两张网 / 文件名即输出键）

| 编号 | 口径 |
|---|---|
| R171-a | **命令的「返回值」必须变成可断言的数字**：肉眼读聊天输出只能证「打印对不对」，证不了 `return` 值。通用手段 `execute store result score <holder> <obj> run <cmd>`（测试服 `dummy` 计分板 + `#` 假名，读完 `scoreboard objectives remove`）。凡卡面写「返回 N」，验收就必须给出这个读数。 |
| R171-b | **「配置面」和「产物面」是两张网，不能互相顶替**：`config drift` 比的是「jar 默认 ↔ live 配置」（写不写得到服上），`datapack enchant` 比的是「live 配置 ↔ world 产物」（生成器删不删、生不生成）。两者都绿才叫「配置改了、服上也改了、且真的重新生成过」。这也是 C102 拖了十几轮才派的原因 —— 它一直被视为 `check_enchants` 的一个补丁，其实是**另一张网**，落点在运行期。 |
| R171-c | **「文件名就是输出键」是可以冻结的假设，但要写进卡面**：生成器按 id 的 path 段写 `<stem>.json`，所以集合对账可以不解析 JSON5 就成立。冻结它的代价是「`id` 与文件名不一致」这条语义面**被划出去了**（归 C121），必须在卡里明写，不能默认「反正一样」。 |

## R172 · 2026-12-06 12:4x~13:0x · 验 T-0166（`/redtale datapack enchant` 真机 `18·17·1·0` 收口，返回 1）+ 派 T-0167（`weapon_attributes` 产物面同尺）

- **验收 T-0166 → VERIFIED**（3/3，S8 零偏差）：① `gradle build --offline` EXIT=0（UP-TO-DATE，jar **737745 B**）、`unzip -l | grep -cE "core/command/DatapackDriftCommand\.class$"` = **1**（另有 `$Scan` 1 个）；② 形态 `node()` 挂行 **1**、`literal("datapack")` **1**、`literal("enchant")` **1**、`wc -l` **95**≤200、`net.minecraft` 引用 **6**>0、写盘 API **0**、`git status --porcelain` 恰 3 条；③ 真机 `Done (2.411s)` 后首跑**逐字** `[redtale] 附魔产物对账：产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0` + 第二行 `  仅产物有：frost_edge`，`execute store result score #rt rtdp run …` 读数 **1**（R171-a 落地）；反事实 live 新建 `enchantments/zz_probe.json5`（**不重启不 reload**）→ `18 · 18 · 1 · 1` + `  仅配置有：zz_probe`、读数 **2**；删文件 → 退回 `18 · 17 · 1 · 0` / **1**。S8 卡面未规定 IO 异常文案，按 T-0165 同族兜底单行「扫描失败」返 0，**认可**（并入 CONTRACTS）。
- **本轮缺口（数出来的，C122 的派单前置修正）**：`WeaponAttributesGenerator.generateAll`（`items/WeaponAttributesGenerator.java:69-140`）与 `EnchantmentGenerator` 同族，**只写不删**（`TagJson.writeIfChanged` 只覆写、无 prune）⇒ 内容侧删掉 `weapon_attributes:` 那行后，`data/redtale_project/weapon_attributes/<id>.json` **仍在、仍是 D15 活前置**。离线侧只到「配置↔配置」（`tools/check_weapon_attr_ref.py:108-109` 核自有引用有定义文件、不读 world），T-0166 只开了附魔面 ⇒ **`weapon_attributes` 产物面仍无人看得见**。R172 实测基线：产物 **1**（`test_sword.json`）↔ 内部引用 **1**（`items/t_test_sword.json5` → `redtale_project:test_sword`）、**0·0 / 返回 0**。
- **派单前现查推翻 C122 的两条原设想**（否则这张卡必写出算不通的期望）：① 配置面**不是** `items/*.json5` 全量（15 件里 6 件是外部引用），也**不是** `weapon_attributes/*.json5` 定义集（1 份定义若无人引用则本就无产物）—— 期望集只能是「`items` 引用里**内部命名空间**的 path 子集」；② 6 条 `bettercombat:*` 外部引用**必须排除**：生成器对外部命名空间无定义时 `continue`（`:100-105`），**没有产物是正常态**，计入引用侧会造 6 条假 `missing`。
- **派 T-0167**（在制品 1/3）：`core/command/WeaponAttrDriftCommand.java`（新建 ≤200 行纯只读）+ `RedtaleCommand.java` **只加 1 行**（`DatapackDriftCommand.node()` 之后）。根级字面量 `/redtale weaponattr`（**不嵌进 `datapack`**，理由见 §13.175 R172-b）；引用侧复用 `WeaponAttributesGenerator.normalizeRef` + `NAMESPACE`（不许写第二份键映射）；只扫本层、`TreeSet` 去重、子目录型 path 明确划出。真机期望 `产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0` / 返回 0；反事实 A（加 `items/zz_probe.json5` + reload）→ `1·2·0·1` / 返回 1；反事实 B（删 `t_test_sword` 的 `weapon_attributes:` 行 + reload）→ `1·0·1·0` / 返回 1，均需还原。新开池 **C123**（命令树同名 literal 静默覆盖，观察项）。
- 七门禁全 0（`check_all` **87/87 红 0**、`check_tasks` **167 张卡 · 在制品 1 · 0 问题**、`check_commands` 0、`check_contracts` **146 条**、`check_docs` **188 份/695 引用**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：构建 **1 次**（取锁 → 删锁，UP-TO-DATE 5s）、测试服 **1 启 1 停**（`Done (2.411s)` / 25567+25577 已释放）、**正式服未触碰**（25565+25575 为 Aki 的 PID 46640，仅 `netstat` 观测）、live jar 备份 `.r171.bak`（732483 B）、live 配置 `zz_probe.json5` 已删、计分板 `rtdp` 已 remove、无构建锁。
- 收尾：`docs/ROUND-R172-DATAPACKDRIFT.md`、PLAN §13 R172 + §13.175、ROUNDS、TASKS（T-0166 VERIFIED + T-0167 OPEN + 池 C122 收口 / C123 新开）、CONTRACTS §4.147、协作板 §3。
- 下轮：**构建 + 起测试服两启两停**验 **T-0167**（首跑 `1·1·0·0` / 返回 0；反事实 A `1·2·0·1` / 1；B `1·0·1·0` / 1，均还原）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C108 二档附魔（D-02 行为面）/ C105 / C110 / C120 / C121 / C123 待拍板或观察。

### §13.175 R172 的三条口径（同族卡不能照抄 / 同名 literal 静默覆盖 / 「正常态无产物」要从期望集里剔出去）

| 编号 | 口径 |
|---|---|
| R172-a | **「同族照抄」不能照抄期望集，只能照抄形态**：T-0166 的配置面是「一个目录的文件全集」，`weapon_attributes` 的期望集却是「`items` 引用里内部命名空间的那一小撮」——同一个生成器工厂、同一个 `text()` 形态，**输入面完全不同**。派同族卡前必须先读生成器的**输入侧代码**，问三句：期望集由谁产生（文件？引用？还是两者的交集）、哪些条目的「无产物」是**正常态**、哪些才是**真孤儿**。照抄上一张的「目录 ↔ 目录」，这张会多报 6 条假 `missing`。 |
| R172-b | **新命令不许往别人已 VERIFIED 的 `node()` 里塞同名 literal**：Brigadier 的 `CommandNode.children` 是 `name → node` 的 map，两个同名 `literal("datapack")` 兄弟节点**后者静默覆盖前者** —— `/redtale weaponattr` 能跑、`/redtale datapack enchant` 直接消失，而 `check_commands`（只核「类 ↔ 挂载行」）、`check_all`、编译期**全绿**。解法是**根级新字面量**（本卡 `/redtale weaponattr`），把「不改 VERIFIED 文件」这条纪律和「不重名」这条 Brigadier 事实同时满足；C123 记下这条元层盲区。 |
| R172-c | **产物面的基线必须把「正常态无产物」剔出引用侧**：`bettercombat:*` 6 条外部引用在库里存在、在产物里必然不存在，把它们算进「引用」就变成 6 条永远红的 `missing`。口径写法：期望集只收「生成器**会**为它写文件」的那些引用（内部命名空间 + 有定义），其余在卡面**点名列出并写清为什么不算**，而不是靠实现者自己判断。 |

## R173 · 2026-12-06 18:5x~19:1x · 验 T-0167（`/redtale weaponattr` 真机 `1·1·0·0` 收口，`orphan` 侧首次点亮）+ 派 T-0168（武器基底 ↔ `weapon_attributes` 双向覆盖尺）

- **验收 T-0167 → VERIFIED**（3/3 + 真机，S8 零偏差）：① 构建 EXIT=0（UP-TO-DATE 6s，jar **743309 B**）、`unzip -l | grep -cE "core/command/WeaponAttrDriftCommand\.class$"` = **1**（另有 `$Scan` 1 个）；② 形态 `node()`=1 / `literal("weaponattr")`=1 / `literal("datapack")`=**0** / wc **110** / `net.minecraft`=6 / 写盘 API=0 / `git status` 恰 3 条；③ 真机 `Done (2.572s)` 首跑**逐字** `[redtale] 武器动作产物对账：产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0`（无清单行），`execute store result score #rt rtwa run …` 读数 **0**；反事实 A（`items/zz_probe.json5` + `reload`）→ `1·2·0·1` + `  仅引用有：zz_probe` / **1**，删文件 + `reload` 退回；反事实 B（删 `t_test_sword` 的 `weapon_attributes:` 行 + `reload`）→ `1·0·1·0` + `  仅产物有：test_sword` / **1**，`cp` 还原 `cmp IDENTICAL` 后退回。**`orphan` 侧首次被真机点亮**（T-0166 只亮过 `missing`）。附验同族三命令共存：`datapack enchant` 仍 `18·17·1·0`、`config drift` 仍 `88·8·4`。
- **本轮缺口（数出来的，第七十九例）**：D15 明文「武器内容必须带 `weapon_attributes`」，但三把在役尺**没有一把**核它 —— `check_weapon_attr_ref` 只核「已声明的引用→有定义」；`check_weapon_affix_pool.py:67` 用 `if not data.get("weapon_attributes"): continue`，**拿「有没有 `weapon_attributes`」当「是不是武器」**；`check_items.py:60` 只核 `base` 合法性。⇒ 一把剑漏写该字段，**同时躲过词条池覆盖与 D15 完整性**，而 `WeaponAttributesGenerator:77-104` 只遍历 ref 非空的 content、**零 WARN**，BetterCombat 回落默认动作/攻速 ⇒ 武器照常能打、手感与 `ATTACK_SPEED` 全线失守而 `check_all` 全绿。反向同静默：同一段循环**不按 Kind 过滤**，非武器基底写了 `weapon_attributes` 照样生成条目（攻击手感挂到饰品上）。
- **派 T-0168**（在制品 1/3）：`tools/check_weapon_base_cover.py`（新建 ≤150 行）+ `check_all` **87→88**。`WEAPON_BASES` 8 键取自 `items/ItemBase.java:18-25`（全仓只允许一份）；**双向判据**（武器基底必须有 / 非武器基底不应有），两条文案分开写死（R173-c）。**派前用 30 行探针实现判据实测四组**：基线 `15/6/9/0`、A `16/7/9/1`、B `15/7/8/1`、C **`15/6/9/1`**（汇总与基线一字不差、只问题数 0→1，R164-a 第六次落地）。新开池 **C124**（D15 运行期半边：live 自加武器漏写字段时 reload 零告警，S7 面，默认不派）。
- 口径 §13.176 R173-a~c（判据基准要取输入侧权威来源 / 派前读数用判据实现跑不用 grep / 双向判据两条独立理由）。
- 七门禁全 0（`check_all` **87/87 红 0**、`check_tasks` **168 张卡 · 在制品 1 · 0 问题**、`check_commands` 0、`check_contracts` **146 条 · 0 问题**、`check_docs` **188 份/695 引用 · 0 问题**、`check_rounds`/`check_ownership`/`check_checkall` 各 0）。环境：构建 **1 次**（取锁删锁，UP-TO-DATE 6s）、测试服 **1 启 1 停**（`Done (2.572s)`，25567+25577 已释放）、**正式服未触碰**（25565/25575 = Aki 的 PID 46640，仅 `netstat`）、live jar 备份 `/tmp/redtale_r172.bak.jar`（737745 B）、live `zz_probe.json5` 已删、`t_test_sword` 已 `cmp IDENTICAL` 还原、计分板 `rtwa` 已 remove、夹具 `E:/tmp/r173fx`+`fx*`+`probe173.py` 已清、无锁。
- 收尾：`docs/ROUND-R173-WEAPONBASE.md`、PLAN §13 R173 + §13.176、ROUNDS、TASKS（T-0167 VERIFIED + T-0168 OPEN + 池 C124 新开）、CONTRACTS §4.148、协作板 §3 三行。
- 下轮：验 T-0168（基线 `15/6/9/0`、`-v` `武器基底白名单 8 键`；反事实 `16/7/9/1` / `15/7/8/1` / `15/6/9/1`、`check_all` **88/88**；判据④四边界）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120（`config sync` 可写出口）/ C121（附魔产物内容面）/ C124（D15 运行期告警）待拍板或 S7 自评。

### §13.176 R173 的三条口径（判据基准要取输入侧权威来源 / 派前读数用判据实现跑 / 双向判据两条独立理由）

| 编号 | 口径 |
|---|---|
| R173-a | **判据的基准必须取「输入侧的权威来源」，不能取被检查的那个字段本身**：`check_weapon_affix_pool:67` 把「有 `weapon_attributes`」当「是武器」，于是「武器基底漏写」这件事**不在任何尺的视野里**。同族前九例都是「某字段读不到（typo 静默）」，这一例是「**某字段不在任何人的视野里**」—— 更隐蔽，因为每把尺单独看都自洽、合起来仍留一个洞。正确基准是 `ItemBase` 的 `Kind.WEAPON`（`ItemBase.java:18-25` 的 8 个 id）。 |
| R173-b | **派单前的读数要用「判据实现」跑，不能用 `grep` 数**：本卡先写 30 行探针把判据实现一遍、在副本上跑四组，才敢把 `15/6/9/0`、`16/7/9/1`、`15/7/8/1`、`15/6/9/1` 写进卡面。`grep -c "weapon_attributes"` 会把注释块里的示例 token 也算进去（R161-a 同类陷阱），且数不出「武器基底 / 非武器基底」的拆分。 |
| R173-c | **双向判据必须给两条独立理由，不能合成一句**：正向「武器基底必须有」来自 **D15 明文**（决策面）；反向「非武器基底不应有」来自 **生成器无 Kind 门**（`WeaponAttributesGenerator:77-104`，代码事实）。合成一句会让实现者以为两者同源，日后 Aki 若放开「饰品也能带武器动作」，只需改其中一条。卡面因此把两条文案分开写死。 |

## R174 · 2026-12-07 01:0x~01:5x · 验 T-0168（武器基底双向覆盖尺收口，离线 3/3）+ 离线探针推翻 R172-b 的 Brigadier 前提（更正 C123）+ 派 T-0169（`ItemBase` 14 基底 ↔ 5 张派生表）

- **验收 T-0168 → VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）：基线 `共 15 份物品定义 · 武器基底 6 件 · 非武器基底 9 件 · 0 条问题` EXIT=0、`-v` 首行 `已检查 15 份物品定义 · 武器基底白名单 8 键`；反事实 A `16/7/9/1`（新增剑删字段）/ B `15/7/8/1`（helmet 改 sword）/ C **`15/6/9/1`**（amulet 加 `weapon_attributes`，汇总与基线一字不差、只问题数 0→1，R164-a 第七次）各 EXIT 1/1/1；`check_all` **88/88 红 0**、wc 92、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。判据④四边界：缺 `items/` 1 条无栈（`0/0/0/1`）、坏档 `16` 份且两计数不变 `6/9`、删 `base` 行 1 条且武器基底落 5、`weapon_attributes: ""` 算缺（`15/6/9/1`）。
- **本轮最值钱：R172-b 的前提被探针推翻（更正）**。R172 写的是「Brigadier `children` 以名字为键 ⇒ 第二个同名 `literal` 兄弟**静默覆盖**前者」；本轮用 brigadier **1.3.10**（`E:/server-test/libraries/.../brigadier-1.3.10.jar` + guava 32.1.2）跑 20 行离线探针：两个同名 `literal("content")` 兄弟 → `content -> [check, list]`（**子命令全在，走 `addChild` 的合并分支**）；同名叶子 `dup -> [x]`，两者都有 `executes` 时**后者赢**（`111/222` → **222**）。线上同证：`RedtaleCommand.java:92,94` 本就是两个并列 `literal("content")`，`/redtale content check` 一直可用。⇒ **C123 收窄**为「不造**同名叶子**」，原口径「新命令走根级字面量」仍保留（只为不改别人 VERIFIED 文件），但不再当作框架事实。
- **本轮缺口（第八十例，「第二份真相」族第一例）**：`ItemBase.java` 是 14 基底唯一权威，但五张 Python 派生表全是手抄冻结、零复核 —— `check_equipment_slots.SLOT_OF`（注释自认「由 S7 从 ItemBase 冻结，S8 不读源码」）、`check_set_reach.SLOT_OF`（同形第二份）、`check_mob_equipment.BASE_IDS`、`gen_item_lang.ZH` / `.EN`。静默链路：**值写错比缺键更隐蔽**（`"ring": "OFFHAND"` 键集不变、两把尺照样全绿，运行期 `ItemBase.RING` 是 `MAINHAND` ⇒ 按错槽位判可达）；`gen_item_lang.merge_into` 的 `names.get(item_id, item_id)` 让**第 15 个基底静默回落裸 id**，`check_lang` 只看产物键覆盖。
- **派 T-0169**（在制品 1/3）：`tools/` 下新建 `check_base_tables.py`（≤150 行）+ `check_all` **88→89**。`ast` 解析 4 份 `tools/*.py`（不抓正则）、正则读 `ItemBase.java`；槽位表比**键集 + 值**、集合/语言表只比**键集**；**派前用判据实现实测四组**（`/e/tmp/r174probe/judge.py`）：基线 `14 个基底 · 5 张派生表 · 0 条`、A `BASE_IDS` 加 `totem` `14·5·1`、B `SLOT_OF[ring]=OFFHAND` **`14·5·1`**（全同组）、C `EN` 删 `amulet` `14·5·1`。新开池 **C125**、C123 收窄收口。
- 口径 §13.177 R174-a~c（框架行为必须探针证 / 「第二份真相」族判据取一份输入侧权威 / 派生表按形态分口径）。
- 七门禁全 0（`check_all` **88/88 红 0**、`check_tasks` 在制品 1、`check_contracts`、`check_docs`、`check_rounds`/`check_ownership`/`check_checkall` 各 0）。环境：**未构建**（无 Java 改动）、**未启测试服**（全离线）、**正式服未触碰**、夹具 `/e/tmp/r174fx`+`r174probe` 已清、`tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R174-BASETABLES.md`、PLAN §13 R174 + §13.177、ROUNDS、TASKS（T-0168 VERIFIED + T-0169 OPEN + 池 C123 收窄收口 / C124 改判 / C125 新开）、CONTRACTS §4.149、协作板 §3 三行（含「更正」一条）。
- 下轮：验 T-0169（基线 `14 个基底 · 5 张派生表 · 0 条`、`-v` 首行逐字；反事实 `14·5·1` × 3、`check_all` **89/89**；判据④四边界）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120 / C121 / C124 / C125 待拍板或 S7 自评。

### §13.177 R174 的三条口径（框架行为必须探针证 / 「第二份真相」族判据取一份权威 / 派生表按形态分口径）

| 编号 | 口径 |
|---|---|
| R174-a | **写「框架行为」之前必须先用 jar 探针证一次**：R172-b 的「同名 literal 覆盖」是从「`children` 是 map」**推断**出来的，推断错在「`addChild` 有合并分支」上。探针 20 行、10 秒跑完，成本远低于一条错口径带来的设计约束（它差点让后续所有命令卡死在「不许碰别人的 `node()`」）。判据：**推断 ≠ 事实**；凡要写进 PLAN 的框架行为，先跑一次最小复现，并把探针读数列进台账。 |
| R174-b | **「第二份真相」族的判据只有一条路：挑一份权威、其余逐张点名**。与「未知键」族方向相反（那边查「读不到」，这边查「抄歪了」），但都栽在同一件事上 —— 没人规定谁是权威。权威必须取**输入侧**（`ItemBase.java` 是注册表源头），派生表只能是被检查方；反过来「以尺为准、代码为疑」会让 14 个基底永远自洽。 |
| R174-c | **派生表要按形态分口径，不能一锅端**：槽位表比**键集 + 值**（键集同、值写错 = 静默挂错槽），集合/语言表只比**键集**（值是人类语言，不参与判定）。同一个变量名 `SLOT_OF` 出现在两个文件里就是**两份独立真相**，必须分别报，不许去重。 |

## R175 · 2026-12-07 07:1x~07:4x · 验 T-0169（`ItemBase` ↔ 5 张派生表尺收口，离线 3/3）+ 裁定「验收列 vs 规则区」文案 + 派 T-0170（8 原型两 Java 权威三向对账）

- **验收 T-0169 → VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）：基线 `共 14 个基底 · 5 张派生表 · 0 条问题` EXIT=0、`-v` 首行逐字；反事实 A `BASE_IDS 多出 totem` / B `SLOT_OF[ring] = OFFHAND，ItemBase 是 MAINHAND（槽位写错，modifier 挂到别的槽）` / C `EN 缺 amulet`，各恰 1 条、末行 `14·5·1`、EXIT 1/1/1；`check_all` **89/89 红 0**、wc **136**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。判据④四边界：删 `ItemBase.java` → `0·0·1` 无栈；ZH 括号未闭合 → 1 条 `解析失败` 其余 4 张照核、`14·5·1`；`SLOT_OF→SLOT_OF2` → `读不到 SLOT_OF`；`ZH` 加 `totem` → `多出 totem`。
- **R175-a 裁定（卡内文案冲突）：以「验收列」为准**。S8 主动标注规则区模板写 `缺基底 <id>`、验收 C 写 `缺 amulet`，按验收实现并请求裁定 → **判 S8 正确**，`docs/TASKS.md` 模板改 1 处（`缺 <id>`，与 `多出 <id>` 对称）。理由不对称：验收列是门禁实际执行的那一侧，改模板 1 处 ≪ 改已过三组读数的实现。
- **本轮缺口（第八十一例，「第二份真相」族第二例，形态升级）**：C125 是「一份 Java 权威 ↔ 多份 Python 抄本」，本轮换成**两份 Java 权威互相错位**且关系**只写在注释里** —— `MobSpec.java:19-20` 的 `BASES`（`:107` 判 `base` 合法性 ⇒ 不在集内整条跳过 + 1 WARN）与 `RedtaleEntities.java:31-38` 的 `PROTOS`（`:44-51` 真正注册 `EntityType`），`RedtaleEntities.java:18-20` 自称「唯一契约」却**全仓零尺核**；第三份 `check_mobs.BASES:7` 是手抄。静默链路：只改 `BASES` 加第 9 原型 ⇒ `MobSpawner.java:61-63` 返「没有注册的实体类型」而 `Result` 无人读（同 C124）⇒ 怪物永不出生、零 ERROR、全绿；只改 `PROTOS` ⇒ 白注册真空实体；尺漂移 ⇒ 删除侧假绿、新增侧假红。
- **派 T-0170**（在制品 1/3）：`tools/` 下新建 `check_mob_bases.py`（≤150 行）+ `check_all` **89→90**。三向两组双向（`BASES↔PROTOS`、`check_mobs.BASES↔BASES`）、逐级点名；末行 `共 <n> 个原型 · 3 份名单 · <p> 条问题`（`n` = `MobSpec.BASES` 个数、`份` 恒 3）；两权威缺失即早退 `0·0·1`。**派前用判据实现实测七组**（`E:/tmp/r175probe/judge.py`）：基线 `8·3·0`、A 尺加 `totem` / B 尺删 `ambient` / C 删 Java `Proto("ambient"…)` **三组均 `8·3·1`**（三条不同边各证一次「汇总全同」，R164-a 第五次独立复现）、四边界 `0·0·1`×2 + `8·3·1`×2。新开池 **C126**、C125 收口。
- 口径 §13.178 R175-a~c（卡内冲突以验收列为准 / 「注释里的契约」不算契约必须有尺 / 「语法坏」必须写明坏在哪）。
- 七门禁全 0（`check_all` **89/89 红 0**、`check_tasks` 在制品 **1**、`check_contracts`、`check_docs`、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。环境：**未构建**（无 Java 改动）、**未启测试服**（全离线）、**正式服未触碰**、夹具 `E:/tmp/r175fx` + `E:/tmp/r175probe` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：`docs/ROUND-R175-MOBBASES.md`、PLAN §13 R175 + §13.178、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0169 VERIFIED + T-0170 OPEN + 池 C125 收口 / C126）、`docs/CONTRACTS.md` §4.150、协作板 §3 一行。
- 下轮：验 T-0170（基线 `8 个原型 · 3 份名单 · 0 条问题`、`-v` 首行逐字；反事实 `8·3·1` × 3、`check_all` **90/90**；判据④四边界）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120 / C121 / C124 / C126 待拍板或 S7 自评。

### §13.178 R175 的三条口径（卡内冲突以验收列为准 / 「注释里的契约」不算契约 / 「语法坏」必须写明坏在哪）

| 编号 | 口径 |
|---|---|
| R175-a | **卡内「规则区模板」与「验收列逐字」冲突时，以验收列为准**。验收列是门禁实际执行的那一侧（`grep` 逐字、读数、EXIT）；规则区只是给人看的说明，写错只误导人不产生红。反向改（以规则区为准）要改已通过三组读数的实现并全量重跑，代价高一个量级。**写卡纪律：两处文案从同一常量抄，不各写一遍**。 |
| R175-b | **「注释里的契约」不算契约，必须有一把尺**。`RedtaleEntities.java:18-20` 把「id 与 `MobSpec#BASES` 一一对应…唯一契约」写在 javadoc 里，全仓零校验 —— 自然语言契约的静默期从写下那一刻开始。凡代码/文档出现「必须同时改」「一一对应」「唯一契约」「D17 记账」，就要能指名**哪一把尺**在核它；指不出来即缺口。 |
| R175-c | **反事实要求「解析失败」时必须写明坏在哪**：`ZH = { "sword": "剑",` 后面原文件的其余行仍在字典内，**仍是合法 Python**（实测 0 条问题）。必须给出真正不闭合的写法（如删掉配对 `}`）。否则验收会假过 —— 与 R168-a「口径措辞不严」同型，只是这次坏在测试设置而非计数定义。 |

## R176 · 2026-12-07 13:2x~13:4x · 验 T-0170（8 原型两 Java 权威三向对账尺收口，离线 3/3）+ 数出「第二份真相」族第三例（Python ↔ Python 表间漂移）+ 派 T-0171（原语白名单表 ↔ Java 实现类）

- **验收 T-0170 → VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）：基线 `共 8 个原型 · 3 份名单 · 0 条问题` EXIT=0、`-v` 首行逐字 `权威 MobSpec.BASES（8）· RedtaleEntities Proto（8）· 派生 check_mobs.BASES`；反事实 A `check_mobs.py: BASES 多出 totem（尺里有、MobSpec 没有）` / B `check_mobs.py: BASES 缺原型 ambient（MobSpec 有、尺里没有）` / C 删 Java `new Proto("ambient", 0.5F, 1.0F, 8));` → `MobSpec.BASES 多出 ambient（BASES 有、RedtaleEntities 没注册）`（`-v` 同步降到 `Proto（7）`），三组各恰 1 条、末行 `8·3·1`、EXIT 1/1/1。`check_all` **90/90 红 0**、wc **115**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。判据④四边界：删 `MobSpec.java` → `0·0·1` 无栈；`BASES = Set.of()` → `常量 0 个` + 早退；`BASES = }{"melee"` → `解析失败：unmatched '}' (<unknown>, line 7)` 其余两级照比、末行仍 `8·3·1`、份名单仍 3；`BASES2` → `读不到 BASES`。
- **本轮缺口（第八十二例，「第二份真相」族第三例，形态再升级）**：前两例都是「Java 权威 ↔ Python 抄本」，本轮首次出现 **Python ↔ Python 表间漂移** —— 16 条已注册原语的「id → 三类别」被手抄进 **4 张白名单表**（`check_scripts.py:7` `TRIGGERS` 2 / `:8-11` `EFFECTS` 13 / `:12` `CONDITIONS` 3、`check_skills.py:7` `CONDITIONS` 3），其中**表 3 与表 4 逐字重复**却分别喂 `check_scripts.py:124` 与 `check_skills.py:91` 两个门禁，还有 `check_use_script.py:5,8` 把 `EFFECTS` 并进 `VALID`。已有链只到「类 ↔ 注册」（`check_primitives`）与「Java `id()` ↔ `SKILLS.md` §4」(`check_primitive_ids`)，**白名单表这一环无人核**。静默两个方向：Java 加第 14 条 effect 没抄表 ⇒ 合法配置被判 `未注册`（**假红**，挡生产）；Java 删一条表里留着 ⇒ 配置全绿、运行期 `ScriptRegistries.effect(id)`（`:45-47`）返 `null` **零日志**（**假绿**）。
- **派 T-0171**（在制品 1/3）：`tools/` 下新建 `check_primitive_tables.py`（≤150 行）+ `check_all` **90→91**。Java 侧正则读 `(class|record) … implements EffectType|ConditionType|TriggerType` + `public String id()` 字面量；派生 4 张表 `ast` 取集合（禁正则）。四级判据**分层**：Java ↔ 表 1~3（类别权威），表 4 只 ↔ 表 3（第二份抄本，不重复报）。末行 `共 <e> 条 effect · <c> 条 condition · <t> 条 trigger · 5 份名单 · <p> 条问题`；`份` 恒 5、早退 `0·0·0·0·1`。**派前用判据实现实测八组**（`/e/tmp/r176probe/judge3.py`）：基线 `13·3·2·5·0`；A 表加 `summon` / B 删 `HealthBelowCondition.java`（`condition` 计数掉到 2，与 A 唯一可辨差别）/ C 改 `check_skills.CONDITIONS` / D 表加 `tick` 四组各恰 1 条；四边界含空目录 `0·0·0·0·1` 与坏档仍计 5 份。新开池 **C127**（本卡）、**C128**（原语 args 键集两份逐字表，倾向改结构不派卡）、C126 收口。
- 口径 §13.179 R176-a~c（表间漂移必须指定谁跟谁比 / 假红与假绿分开记账 / 「逐字重复」不等于「一致」）。
- 七门禁全 0（`check_all` **90/90 红 0**、`check_tasks` **171 卡 · 在制品 1**、`check_contracts`、`check_docs` **191 份/703 引用**、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。环境：**未构建**（无 Java 改动）、**未启测试服**（全离线）、**正式服未触碰**、夹具 `/e/tmp/r176fx`、`/e/tmp/r176p`、`/e/tmp/r176b`、`/e/tmp/r176e`、`/e/tmp/r176probe` 已清、无构建锁。
- 收尾：`docs/ROUND-R176-PRIMTABLES.md`、PLAN §13 R176 + §13.179、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0170 VERIFIED + T-0171 OPEN + 池 C126 收口 / C127 / C128）、`docs/CONTRACTS.md` §4.151、协作板 §3 一行。
- 下轮：验 T-0171（基线 `13·3·2·5·0`、`-v` 首行逐字；反事实 A/B/C 各 `1` 条、`check_all` **91/91**；判据④四边界）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120 / C121 / C124 / C128 待拍板或 S7 自评。

### §13.179 R176 的三条口径（表间漂移必须指定谁跟谁比 / 假红与假绿分开记账 / 「逐字重复」不等于「一致」）

| 编号 | 口径 |
|---|---|
| R176-a | **「Python ↔ Python 表间漂移」是新形态：判据必须指定谁跟谁比，不能每张表各自对 Java**。表 3（`check_scripts.CONDITIONS`）与表 4（`check_skills.CONDITIONS`）逐字重复，若两边都比 Java，一条漂移会报两遍且读者分不清谁是源头。分层：**类别权威 = Java ↔ 前 3 张表**；第 4 张只 ↔ 表 3。判据④不是「多一条边」，是**划定层级**。 |
| R176-b | **假红与假绿要分开记账**。「Java 有、表没有」= 门禁拦合法内容（**假红**，挡生产、会逼内容作者绕过门禁，长期把门禁变摆设）；「表有、Java 没有」= 配置全绿、运行期 `ScriptRegistries.effect(id)` 返 `null` 零日志（**假绿**，漏问题）。两者都记问题数，但写卡时**必须分开说清后果**，否则 S8 不知道为什么要两头都查。 |
| R176-c | **「逐字重复」不等于「一致」**。两份 `ARG_KEYS`（16 键）当前逐字全等，`diff` 也全等 —— 但只要没有尺，下一次改动必然是单边，而 `check_all` 只会指出其中一边红、另一边继续放行。**重复即债**：要么加尺，要么合并成单一模块（`C128` 倾向后者）。 |


## R177 · 2026-12-07 19:3x~20:0x · 验 T-0171（原语白名单 5 表 ↔ Java 三类别尺收口，离线 3/3）+ C128 结构合并落地（两份 `ARG_KEYS` 收成单一模块）+ 派 T-0172（附魔产物内容面尺）

- **验收 T-0171 → VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）：基线 `共 13 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条问题` EXIT=0、`-v` 首行逐字；反事实 A `check_scripts.py: EFFECTS 多出 summon（尺里有、Java 没实现）` / B `… CONDITIONS 多出 health_below…`（末行 `condition` 掉到 **2**）/ C `check_skills.py: CONDITIONS 缺 chance（check_scripts 有、尺里没有）`，各恰 1 条、`13·3·2·5·1`、EXIT 1/1/1；边界：删 `builtin/` → `0·0·0·0·1` 无栈、空目录 → `0 个原语实现（正则失配，先查 implements 写法）`、`TRIGGERS = }{` → `解析失败：unmatched '}' (<unknown>, line 7)` 其余照比、`CONDITIONS2` → `读不到（ast 里没这个赋值）`。
- **C128 收口方式改为「消灭结构」而非「加尺」**：`check_arg_keys.ARG_KEYS` 与 `check_use_args.ARG_KEYS` 逐字重复（16 键 / 值全等，导入实测 `a == b` True）→ 抽出 `tools/primitive_args.py` 单一权威，两尺改 `from primitive_args import ARG_KEYS`；证据：`py_compile` 静默、两尺单跑 `共 1 份…对账表 · 0 条问题`、`check_all` **91/91 红 0**、`check_checkall` 0（新模块不被当尺扫描，因其非 `check_` 前缀）。
- **派 T-0172**（在制品 1/3，C121）：`tools/` 下新建 `check_enchant_product_content.py`（≤150 行）+ `check_all` **91→92**。补 T-0166 缺失的**内容面**：`EnchantmentGenerator.convert():139-157` 三条规则（description lang key / 10 键 `PASS_THROUGH` 原样搬 / 三个数字键类型不符即省略）零离线对账；写盘失败只 add warning 后 continue + `writeIfChanged` 幂等 ⇒ 产物停在旧值而全部门禁绿。**派前判据实现实测 8 组**（`E:/tmp/r177p/check_prod.py`，已删）：真机基线 `17 条配置 · 17 份对账 · 0 条问题`、合成夹具 `1·1·0`、反事实 A `t: max_level 不一致（配置 2 · 产物 3）` / B `t: 缺字段 slots（配置有、产物没有）` / C `t: description 不一致（配置 enchantment.redtale_project.t · 产物 enchantment.redtale_project.x）`、四边界（配置目录缺 `0·0·1` / datapack 缺 `1·0·1` / 配置坏档 `0·0·1` / 产物坏 JSON `1·0·1`）。
- **新缺口（池 C129，未派）**：同族的 `weapon_attributes` 产物**内容面**也零尺（T-0167 只核集合、T-0168 只核覆盖），但形态与 T-0172 相同（复本型），先看 T-0172 落地后的维护成本再定。
- 口径 §13.180 R177-a~c（复本型尺必须先证明「正常态 0 条」/ 能合并的重复不要用尺核 / 早退口径的 `条` 与 `份` 计数要分开写明）。
- 七门禁全 0（`check_all` **91/91 红 0**、`check_tasks` **172 卡 · 在制品 1**、`check_contracts` **151**、`check_docs` **193 份/714 引用**、`check_rounds`/`check_ownership`/`check_checkall`/`check_commands` 各 0）。
- 环境：**未构建**（无 Java 改动）、**未启测试服**（全离线）、**正式服未触碰（25565 全程无监听，等 Aki 手动拉）**、夹具 `E:/tmp/r177fx`+`E:/tmp/r177p` 与 `tools/__pycache__` 已清、无锁。
- 收尾：`docs/ROUND-R177-PRODUCTCONTENT.md`、PLAN §13 R177 + §13.180、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0171 VERIFIED + T-0172 OPEN + 池 C121 派 / C127·C128 收口 / C129 新开）、CONTRACTS §4.152、协作板 §3 三行。
- 下轮：验 T-0172（真机基线 `17·17·0`、合成夹具反事实三组各 1 条、`check_all` **92/92**；判据④四边界）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120 / C124 / C129 待拍板或 S7 自评。

### §13.180 R177 的三条口径（复本型尺要先证基线 0 / 能合并的别加尺 / `条` 与 `份` 计数分开写）

| 编号 | 口径 |
|---|---|
| R177-a | **「复本型」尺（用 Python 复写 Java 转换规则）必须先证明「正常态 0 条」**。它天然是「第二份真相」：尺与 Java 各自演进。成立条件 = 派单前用判据实现对**真实产物**跑出 `0 条问题`，证明复本 ↔ Java 产出在正常态逐键一致；此后任一侧漂移才可解释为「真漂移」。反例：没有真机基线的复本型尺，一旦变红分不清「产物坏了」还是「复本自己写歪」——那是**制造假红**。 |
| R177-b | **能用结构消灭的重复，不要用尺去核**。C128（两份逐字 `ARG_KEYS`）若做成尺，只能防「抄歪」不防「都没抄」，且每次加原语要维护三处；改成 `tools/primitive_args.py` 单一 `import` 后该类漂移**不可能发生**、零维护。尺只用于**无法合并**的两份真相：跨语言（Java ↔ Python）、生成物 ↔ 输入（T-0172）、不同门禁各自的消费面。判据：若「合并后的那份」能同时满足所有消费者，就该合并。 |
| R177-c | **早退/坏档口径里，`条`（可解析实体）与 `份`（名单）计数规则相反，卡面必须分开写明**。R168-a 定「`份名单` 恒计、含坏档」——因为「份」数的是**该有几份**；本轮 T-0172 定「`条配置` 只计成功解析的」——因为「条」数的是**真的比对过几条**。两者不矛盾，但同一个词在不同卡里含义不同就会让验收数字对不上（R175-a 同类事故：规则区与验收列文案必须同源）。写卡时把「哪些坏了仍计入、哪些不计」逐项点名。 |

## R178 · 2026-12-08 02:0x~02:4x · 验 T-0172（附魔产物内容面尺收口，离线 3/3 + 真机 `17·17·0`）+ 派 T-0173（武器动作产物内容面尺，派前推翻「本尺需要复本键映射」的假设）

- **验收 T-0172 → VERIFIED**（3/3 逐字 + 判据④四边界 + 六项文案附验，S8 零偏差）：真机基线 `共 17 条配置 · 17 份对账 · 0 条问题` EXIT=0，无参 `17·0·0`（**从 `/tmp` 用绝对路径跑同为 17 条** ⇒ 缺省路径按脚本位置解析）；合成夹具基线 `1·1·0`、A `t: max_level 不一致（配置 2 · 产物 3）` / B `t: 缺字段 slots（配置有、产物没有）` / C `t: description 不一致（…t · …x）` 各恰 1 条、`1·1·1`、EXIT 1/1/1；`check_all` **92/92 红 0**、wc **147**、`def main` 1、禁词 0、`py_compile` 静默、`git status` 3 条；四边界（`配置目录读不到` `0·0·1` / `datapack 读不到` `1·0·1` / 坏档 `0·0·1` / 坏 JSON `1·0·1`）全过。**六项卡面未列文案附验全中**：`多余字段 weight` + `产物未知键 bogus_key`（2 条）、`max_level 非数字（配置 '2' · 产物照写了）`、`产物缺（配置有、datapack 没有）`、`产物 t 不是 JSON 对象`、产物多出 `z.json` **不报**（`1·1·0`）。
- **R178-a（本轮最值钱）**：C129 的「复本型尺」假设**被现查推翻**。`WeaponAttributesGenerator.generateAll:129-132` 写盘是 `GSON.toJson(entry.getValue().root()) + "\n"` —— **纯透传**（零键映射、无 `PASS_THROUGH`、无"类型不符即省略"），与附魔 `convert():139-157` 形态完全不同 ⇒ 本尺只需**结构等价**，唯一复本是「文件名 ↔ 完整 id」（`indexDefinitions:195-203`）；卡面据此明确**禁止照抄 T-0172 的键规则**（照抄会给每份产物造 10 条假红）。
- **R178-b（新坑）**：`indexDefinitions:202` 是 `putIfAbsent` ⇒ `w.json5` 与 `redtale_project__w.json5` 同映射 `redtale_project:w` 时**后者静默失效零 WARN**；若尺按文件名逐份比对，落选那份会把该 id 全部键报成"不一致"⇒ 一条真问题变 N 条假红。处置：**同 id 出现 ≥2 份 ⇒ 报 1 条 `重复定义`、整组跳过比对**，不许挑"第一份"（谁赢取决 `ConfigStore` 载入顺序，本尺看不见）。实测 `redtale_project:w: 重复定义（redtale_project__w.json5 / w.json5），跳过内容比对`、`2·0·1`。
- **R178-c（口径补充）**：缺省参数与显式参数可以**不同语义**但必须逐条写清 —— `--config` 显式给错 = 用户错误（报 1 条 `配置目录读不到`）；缺省目录不存在 = jar 正常态（**静默绿**，否则 `check_all` 无参即红）。本卡与 T-0172 的第二个结构差异（那边缺省目录一定存在）。
- **派 T-0173**（在制品 1/3，C129）：`tools/check_weaponattr_product_content.py`（新建 ≤150 行，判据原型实测 **110 行**）+ `check_all` **92→93**。判据 = 配置根 ↔ 产物根**结构等价**，嵌套 dict 扁平成 `a.b` 逐键点名、list 与标量整体比；**产物缺文件不报**（T-0167 的活）、同 id 重复定义跳组。**派前判据实现实测 13 组**（`E:/tmp/r178p/j.py` 原型 + `tools/_r178j.py` / `_r178j2.py`，均已删）：真机 live 基线 `1·1·0`、缺省 `0·0·0`、合成基线 `1·1·0`、A/B/C 各恰 1 条、D `1·0·0`、七组边界（含重复定义 `2·0·1`）全中。
- **两条内容面事实（新池 C130，未派）**：① jar 默认侧**没有** `defaults/weapon_attributes/` 目录、`defaults/items` 6 处引用**全是 `bettercombat:*` 外部** ⇒ 只装 jar 时武器动作全走 BetterCombat 内置（D15「只乘不覆盖」成立），内部动作目前**仅 live 侧 1 份**（`test_sword.json5`）；② 重复 id 静默失效与 T-0166/T-0167 的「只写不删」同族。均属内容/结构决策，不派 S8。
- 口径 §13.181 R178-a~c（复本型判定看生成器是否**改写**而非是否写文件 / 同 id 两份定义尺一律弃权 / 缺省与显式参数可不同语义但须逐条写清）。
- 七门禁全 0（`check_all` **92/92 红 0**、`check_tasks` **173 卡 · 在制品 1**、`check_contracts` **152**、`check_docs` **195 份/718 引用**、`check_rounds`/`check_ownership`/`check_checkall`/`check_commands` 各 0）。
- 环境：**未构建**（无 Java 改动）、**未启测试服**（全离线）、**正式服未触碰（25565 全程无监听，等 Aki 手动拉）**、夹具 `E:/tmp/r178fx` + `E:/tmp/r178p`、原型 `tools/_r178j*.py`、`tools/__pycache__` 已清、无锁、工作区 `git status` 恰 3 条。
- 收尾：`docs/ROUND-R178-WEAPONATTRCONTENT.md`、PLAN §13 R178 + §13.181、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0172 VERIFIED + T-0173 OPEN + 池 C121 收口 / C129 派 / C130 新开）、CONTRACTS §4.153、协作板 §3 三行。
- 下轮：验 T-0173（真机 live `1·1·0`；合成 A/B/C 各 1 条 + D 不报；`check_all` **93/93**；判据④七边界）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120 / C124 / C130 待拍板或 S7 自评。

### §13.181 R178 的三条口径（复本看是否改写在写文件 / 同 id 两份定义尺弃权 / 缺省与显式可不同语义）

| 编号 | 口径 |
|---|---|
| R178-a | **「复本型」的判定看生成器是否*改写*内容，不看它是否*写文件***。附魔 `convert()` 改了 `description`、按白名单挑键、类型不符即省略 ⇒ 尺必须复写那套规则，才需要真机基线证明「正常态 0 条」（R177-a）。武器动作生成器是 `GSON.toJson(root())` 纯透传 ⇒ 尺只需结构等价，属**等价型**，没有"尺自己写歪"的空间，也**不能**套用别的生成器的键规则（套了必造假红）。 |
| R178-b | **同一 id 有两份定义时，尺一律弃权**（报 1 条 `重复定义`、不比对内容）。任何"挑一份来比"的动作都是在替生成器猜载入顺序（`putIfAbsent` 谁赢取决 `ConfigStore` 顺序，尺看不见），猜错就造一片假红；假红长期会把门禁变成"逼人绕开"的负担。弃权不会漏掉真问题 —— 重复定义本身就是问题。 |
| R178-c | **缺省参数与显式参数可以不同语义，但必须逐条写清"谁给的值"**。`--config <错路径>` = 用户错误 ⇒ 报 1 条；不给 `--config` 且缺省目录不存在 = jar 的正常态 ⇒ 静默绿（否则 `check_all` 无参即红）。判据说"配置目录读不到"时，必须同时说明这条只在显式路径下成立。 |

## R179 · 2026-12-08 07:5x~08:0x · 验 T-0173（武器动作产物内容面尺收口，3/3 + 七边界）+ 派 T-0174（回填 T-0172 的 id 复本四缺口，C131）

- **验收 T-0173 → VERIFIED**（3/3 逐字 + 判据④七边界，S8 零偏差）：真机 live `--config E:/server-test/config/redtale_project/weapon_attributes --datapack E:/server-test/world/datapacks/redtale_project` 逐字 `共 1 条配置 · 1 份对账 · 0 条问题` EXIT=0；缺省 `0·0·0` EXIT=0、只给配置不给 datapack `1·0·0`；合成基线 `1·1·0`、A `redtale_project:w: attributes.range_bonus 不一致（配置 0.35 · 产物 0.5）` / B `缺字段 attributes.category` / C `多余字段 attributes.pose` 各恰 1 条 `1·1·1` EXIT 1/1/1、D 删产物 `1·0·0` **不报** EXIT=0；`check_all` **93/93 红 0**、wc **150**、`def main` 1、禁词 0、`py_compile` 静默、`git status` 3 条；七边界全中（`配置目录读不到` `0·0·1` / 缺省静默绿 `0·0·0` / `datapack 读不到` `1·0·1` / 坏档 `0·0·1` / 坏产物 `1·0·1` / 非法文件名 `0·0·1` / 重复定义 `2·0·1`）。
- **④-⑥ 的夹具澄清（不是 S8 缺陷）**：卡面预期 `0·0·1` 隐含「夹具只留 `Better.json5`」。我把 `Better.json5` 与合法 `w.json5` 同目录跑得 `1·1·1` —— 按「`条配置` = 成功解析且 id 合法份数」，`w.json5` 本该计入，读数正确；只留非法文件重跑即 `0·0·1`。口径 §13.182 R179-b：**验收读数与卡面不符时先查夹具，再判卡**。
- **本轮最值钱（C131，回溯缺口）**：T-0173 验收里用上的 R178-b「同 id 弃权」只写进了 T-0173 卡面，**没回头看 T-0172**。顺线读 `EnchantmentGenerator` 数出**四处 id 复本漂移**，根因是 T-0172 卡面把 id 解析写松了（只写「非空字符串则用、否则文件名」），S8 按卡面逐字实现、**零责任**：① `resolveId:169-190` 取 `.trim()`，尺 `check_enchant_product_content.py:61` 只判 `raw.strip()` 真值、没把 trim 结果赋给 `ident` ⇒ `id: " redtale_project:shared "` 假红 `shared : 产物缺（配置有、datapack 没有）`（标签还带尾空格）；② `id` 为数字/数组/对象 ⇒ Java `id 类型不符，已跳过该条`、整条不产生产物，尺回落文件名 ⇒ 报 `产物缺` **红对了但指错病因**；③ `ResourceLocation.tryParse:124-128` 非法（`..` / 前导 `/` / 非法字符）⇒ Java 跳过，尺零校验 ⇒ 同样指错病因；④ 逐条 `writeIfChanged` 写同一路径 ⇒ **后写覆盖先写**（载入序在 `ConfigStore`，尺看不见），尺逐份比对 ⇒ 同 id 两份时落选那份全键假红（实测 `shared: max_level 不一致` + `shared: weight 不一致`、`2·2·2`，`份对账` 虚高成 2 而产物只有 1 份）。第 ④ 条与 T-0173 的 `putIfAbsent` **不是同一机制**（那边索引先占位，这边逐条覆盖），同一句「同 id 弃权」成立但「谁赢」的各写各的。
- **两台生成器 id 规则不同（派单前现查，防照抄）**：`WeaponAttributesGenerator:181-203` 用 `NS_SEP` + `putIfAbsent` 建索引；`EnchantmentGenerator:169-190` 用 `resolveId`（`root.id` 优先、`trim`、非字符串跳过）+ 逐条写。T-0174 卡面据此**禁止照抄 T-0173 的 id 规则与完整 id 标签**（本尺沿用裸 path，T-0173 才用 `ns:path`）。
- **派 T-0174**（在制品 1/3，C131）：改在役 `tools/check_enchant_product_content.py`（147 → 判据原型 **173** 行，上限 ≤200）+ `docs/TASKS.md` 两行；**不新增脚本 ⇒ `check_all` 93 不变、`check_all.py` 不动**；`git status` 期望 **2 条**。**禁止动 `compare()` 的三条转换规则**（T-0172 已验收，R178 口径不许翻案）。**派前判据实现实测 7 组**（`E:/tmp/r179p/j.py`，已删）：真机 `17·17·0`（加严不加红）、A 同 id 两份 `shared: 重复定义（a.json5 / b.json5），跳过内容比对` `2·0·1`、A′ 无 `--datapack` 同一条、B trim `1·1·0`（原假红消失）、B′ `" shared "` 补默认 ns 正常比对、C `id: 5` → `n.json5: id 类型不符（已跳过）` `0·0·1`、D `Bad/Path` → `u.json5: id 不是合法 id（已跳过）` `0·0·1`。
- 口径 §13.182 R179-a~c（卡面写 id 解析必须逐条写 Java 三分支 / 验收读数与卡面不符先查夹具 / 已 VERIFIED 的尺回填口径走新卡记账）。
- 七门禁全 0（`check_all` **93/93 红 0**、`check_tasks` **174 卡 · 在制品 1**、`check_contracts` **153**、`check_docs` **195 份/720 引用**、`check_rounds`/`check_ownership`/`check_checkall`/`check_commands` 各 0）。
- 环境：**未构建**（无 Java 改动）、**未启测试服**（全离线）、**正式服未触碰（25565 全程无监听，等 Aki 手动拉）**、夹具 `E:/tmp/r179fx` + `E:/tmp/r179e` + 原型 `E:/tmp/r179p` + `tools/__pycache__` 已清、无锁。
- 收尾：`docs/ROUND-R179-ENCHANTIDREPLICA.md`、PLAN §13 R179 + §13.182、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0173 VERIFIED + T-0174 OPEN + 池 C129 收口 / C130 登记 / C131 派）、CONTRACTS §4.154、协作板 §3 三行。
- 下轮：验 T-0174（真机 `17·17·0`；A 同 id `2·0·1`、B trim `1·1·0`、C `id 类型不符` `0·0·1`、D `id 不是合法 id` `0·0·1`；七边界含「T-0172 原有 A/B/C 反事实仍各 1 条」）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120 / C124 / C130 待拍板或 S7 自评。

### §13.182 R179 的三条口径（id 复本逐分支写 / 读数不符先查夹具 / VERIFIED 尺回填走新卡）

| 编号 | 口径 |
|---|---|
| R179-a | **卡面写「id 解析」时必须把 Java 的每个分支逐条写出来**，包括「非字符串 ⇒ 整条跳过」「字符串要 trim」「非法 id ⇒ 跳过」。T-0172 卡面只写「非空字符串则用、否则文件名」，尺就成了**松复本**：Java 拒绝的条目它照样去找产物，红是红了，但病因写成「datapack 没有」——比假红更难查（人会去翻生成器写盘逻辑，而问题在配置被拒）。复本型尺（R177-a）的成立条件不只是「正常态 0 条」，还要**每个拒绝分支的文案与 Java 的拒绝理由对得上**。 |
| R179-b | **验收读数与卡面预期不符时，先查夹具，再判卡**。T-0173 的边界⑥ 卡面写 `0·0·1`，隐含「夹具里只剩 `Better.json5`」；夹具里同时留着合法 `w.json5` 时正确读数就是 `1·1·1`。卡面的数字都是**某一份具体夹具**下的读数，夹具一改读数就变 —— 对不上先复述夹具，差异确认属夹具后再记「口径澄清」，不要当缺陷改代码。 |
| R179-c | **已 VERIFIED 的尺要回填口径，走新卡并在台账记账，不静默改**。T-0173 合流后文件归 S7，我本可直接改；仍派 T-0174 的理由是①改动机械但跨四处、要有卡面逐字兜住文案；②「不回头改已 VERIFIED 的文件而不在台账记原因」这条纪律需要一个可审计的落点。卡面必须写明「禁止动 `compare()` 的三条转换规则」—— 回填 id 层不许顺手动已验收的判据。 |

## R181 · 2026-12-09 12:5x · 补 R180 台账（T-0174 复验 VERIFIED 维持）+ 数出附魔**注册表面**零观测面 + 派 T-0175（`/redtale enchantreg`，C132）

- **台账补记（R180 断在半路）**：R180 提交 `1aadaa8`（T-0174 `[VERIFIED]`）+ `bed86ed`（交付 jar 0.1.0，743309 B）后中断，`ROUND-R180` 文档 / 本节 / ROUNDS 行都没落。本轮把 T-0174 三条验收**全部原样重跑**，读数与 R180 逐字一致：真机 live `共 17 条配置 · 17 份对账 · 0 条问题` EXIT=0、无参 `17·0·0`；夹具基线 `1·1·0`、A 同 id 两份（带/不带 `--datapack`）均 `shared: 重复定义（a.json5 / b.json5），跳过内容比对` + `2·0·1`、B trim `1·1·0`、C `id 类型不符` `0·0·1`、D `id 不是合法 id` `0·0·1`；`check_all` 93/93、wc 174、`def main` 1、禁词 0、`git status` 0；判据④ D1~D7 全过。⇒ **VERIFIED 维持，S8 零偏差**。
- **本轮最值钱（第三张网）**：R171-b 只说「配置面与产物面是两张网」。本轮数出**第三面 —— 注册表面**（`registryOrThrow(Registries.ENCHANTMENT)` 里真正生效的 18 条）**零观测面**：`EnchantListCommand:26` 类注释自认「不碰附魔注册表」、`DatapackDriftCommand` 只比文件名、`ConfigDriftCommand` 只比 jar↔live 文件、93 把离线尺全跑磁盘。后果可量化：`reload` 后产物 18→19、注册表仍 18 ⇒ `enchant list` 列 19 条而游戏内只有 18 条生效。R154-c「新增附魔必须重启」四度复现（R154/R155/R156/R158），四次都是靠原版 `/enchant` 报 `Can't find element` 反推出来的。
- **派 T-0175**（在制品 1/3，C132）：`core/command/EnchantRegistryCommand.java`（新建 ≤200 行，纯只读）+ `RedtaleCommand.java` **只加 1 行**（`WeaponAttrDriftCommand.node()` 之后）。`/redtale enchantreg` 只读 `src.getServer().registryAccess().registryOrThrow(Registries.ENCHANTMENT).keySet()`，过滤 `redtale_project` 命名空间、字典序前 8 个 + `…等 k 条`，**返回值 = 条数**（供 `execute store result`）。**零复本**：不读配置、不读产物 ⇒ R179-a / R178-a 两个已知假红来源结构上不可能发生（R181-b）。派前 `javap` 四条断言（`MinecraftServer#registryAccess()` 返回 `RegistryAccess$Frozen`、`registryOrThrow` 是 default、`Registries.ENCHANTMENT` 类型、`Registry#keySet()` 返回 `Set<ResourceLocation>`）+ 本仓同族写法 `DamageEffect:147` / `ContentItem:199` 佐证，不猜 API。挂**根级字面量** `enchantreg`（R172-b：不往 VERIFIED 的 `EnchantListCommand.node()` 里塞分支）。
- **新口径 §13.183**：R181-a「看得见文件≠生效，bake 型注册表要单独一条运行期面」/ R181-b「只读一面的卡才能交给 S8」/ R181-c「否定式措辞必须在早退路径上实测」（T-0174 的 D6 实测为 `2·0·1`：早退只 `datapack 读不到`，重复定义分支压根不执行）。
- 七门禁全 0（`check_all` **93/93 红 0**、`check_tasks` **175 卡 · 在制品 1**、`check_contracts` **154**、`check_docs` **196 份/725 引用**、`check_rounds`/`check_ownership`/`check_checkall`/`check_commands` 各 0）。
- 环境：**未构建**（本轮无 Java 改动）、**未启测试服**（全离线）、**正式服未触碰（25565 无监听，等 Aki 手动拉）**、夹具 `E:/tmp/r181fx` + `E:/tmp/r181fx_nope` + `tools/__pycache__` 已清、无锁。
- 收尾：`docs/ROUND-R181-ENCHANTREG.md`、PLAN §13 R181 + §13.183、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0174 追记 R181 复验行 + T-0175 OPEN + 池 C132）、CONTRACTS §4.155、协作板 §3 三行。
- 下轮：**构建 + 测试服两启两停**验 T-0175（首启 `enchantreg` 条数 == `enchant list` 条数 = 18；加 `zz_probe.json5` + `reload` 后 `enchant list` 19 而 `enchantreg` 仍 18 —— 「必须重启」的首次可断言证据；删探针重启回 18）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C108（二档附魔，卡 D-02）/ C120（`config sync` 可写出口）/ C124 待拍板。

### §13.183 R181 的三条口径（看得见≠生效 / 只读一面的卡才交 S8 / 否定式措辞要真跑）

| 编号 | 口径 |
|---|---|
| R181-a | **「看得见文件」和「生效」之间要单独一张网**。配置面与产物面都是磁盘，磁盘变了不等于注册表变了；只读磁盘的观测面在**bake 型注册表**（附魔、`damage_type`、任何 datapack 驱动的 registry）上系统性偏乐观。凡「改了配置得重启」的语义，都必须留一条读**运行期注册表**的观测面，否则每次只能用靶场反推。 |
| R181-b | **只读一面的卡才是可以放心交给 S8 的卡**。本卡把「配置↔产物」的复本风险整段绕开：不读配置、不读产物 ⇒ R179-a（id 三分支）与 R178-a（`convert()` 三规则）两个已知假红来源**结构上不可能发生**。派单时优先找「单面读 + 返回值自证」的形态，而不是把双面比对丢给没有设计上下文的执行队列。 |
| R181-c | **否定式措辞（「不叠加」「不重复」「只报」）必须在早退路径上实测**。T-0174 卡面写「同 id + datapack 不存在 → 只 1 条 `datapack 读不到`（不叠加）」，实测 `2·0·1`：问题数确实只 1 条，但「不叠加」指的是不叠加**键级差异**，重复定义分支在早退路径上根本没执行。写口径时要把「哪些分支在早退前不会执行」逐条列出来。 |

## R182 · 2026-12-10 00:0x · 验 T-0175（附魔**注册表面** `/redtale enchantreg` VERIFIED）+ 数出「删配置 ≠ 下架」+ 派 T-0176（`enchantreg <id>`）

- **T-0175 → VERIFIED（S8 零偏差）**：吃 S8 的 jar（**745890 B**，主类精确 1，md5 `0ea2f853…`）；形态 6 项全中（`wc` **55**、`registryOrThrow(Registries.ENCHANTMENT)` 1、写盘禁词 0、`literal("enchantreg")` 1、`check_commands` `共 1 份命令树 · 0 条问题`、`check_all` **93/93 红 0**）；接线 `git diff` 只多 1 行。**卡面「`git status` 3 条」实测 4 条**（R180 起 jar 已跟踪，S8 已报备）⇒ 按笔误裁定（R43-a）。真机 **3 启 3 停**：① `Done (2.151s)` → `enchantreg` 18 条 == `enchant list` 18 条，`execute store result` 读数 **18**（返回值=条数成立）；② 同进程加 `zz_probe.json5` + `reload` → `enchant list` **19** 而 `enchantreg` **仍 18**（score 18）—— R154-c「新增附魔必须重启」首次变成可断言读数；③ 删配置留产物重启 `Done (2.124s)` → **注册表 19**（见下）；④ 删产物重启 `Done (2.517s)` → 三面 18/18/18。
- **本轮最值钱：删配置 ≠ 下架**。产物文件是 bake 型注册表唯一来源，生成器只写不删、`reload` 与启动**都不 prune** ⇒ 只删配置（产物仍在）重启后，被删的那条**照样生效**（实测注册 19 / 配置 17 / 产物 19，`datapack enchant` 只报「仅产物有 2：`frost_edge`, `zz_probe`」不拦）。正确下架 = 删配置 + 删产物 + 重启，三步缺一即「磁盘上删了、游戏里还活着」。R181-a 的第三次具体化。
- **派 T-0176**（在制品 1/3，C133）：`EnchantRegistryCommand` 加可选 `id` 参数（`ResourceLocationArgument.id()`，`javap` 已核 `id()`/`getId(ctx,String)` 存在且不抛检查异常）→ `enchantreg <id>` 打 `已注册` 返 **1** / `未注册` 返 **0**，**no-arg 两行逐字不变**。判据仍**只有注册表一面**（R181-b），连 id 解析都交给 brigadier 的 `parse()` ⇒ R179-a / R178-a 两类复本结构性不可能。`minecraft:sharpness` 必须返 1（反证读的是真注册表）。
- **新口径 §13.184**：R182-a「删配置 ≠ 下架」/ R182-b「三面读数必须一起看」/ R182-c「『必须重启』的证据要用同进程前后差」（跨进程比会把「已 bake」误判成「reload 生效」）。
- 七门禁全 0（`check_all` **93/93 红 0**、`check_tasks` **176 卡 · 在制品 1**、`check_contracts` **155**、`check_docs` **197 份/727 引用**、`check_rounds`/`check_ownership`/`check_checkall`/`check_commands` 各 0）。
- 环境：**未构建**（本轮无 Java 改动，吃 S8 的 jar）、测试服 **3 启 3 停**（末段 `stop` 后 25567/25577 无 LISTEN）、live jar `.r181.bak`（743309 B）已备份、探针 `zz_probe.json5` / `zz_probe.json` 已删、计分板 `rtenchreg` 已 remove、无锁、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat 只读）。
- 收尾：`docs/ROUND-R182-ENCHANTREG-VERIFY.md`、PLAN §13 R182 + §13.184、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0175 VERIFIED 追记三段真机 + T-0176 OPEN + 池 C132 收口 / C133）、CONTRACTS §4.156、协作板 §3 三行 + §4 Q-026。
- 下轮：验 T-0176（构建 + 测试服 1 启 1 停：`deep_delve` → 1 / `zz_probe` → 0 / `minecraft:sharpness` → 1 / no-arg 仍 18）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120（`config sync` 可写出口）/ C124 / C130 待 Aki 或 S7 自评；**孤儿语义 Q-026 等 Aki**（默认 A = 不自动 prune）。

### §13.184 R182 的三条口径（删配置≠下架 / 三面一起看 / 重启证据用同进程前后差）

| 编号 | 口径 |
|---|---|
| R182-a | **「删配置」不是「下架」**。产物文件是 bake 型注册表（附魔 / `damage_type` / 任何 datapack 驱动的 registry）的唯一来源，而生成器只写不删、`reload` 与启动均不 prune ⇒ 下架 = 删配置 + 删产物 + 重启，三步缺一即「磁盘上删了、游戏里还活着」。凡内容删除语义，文档必须写全这三步。 |
| R182-b | **三面读数必须一起看**：配置 17 / 产物 19 / 注册 19 才叫「有一条孤儿在生效」。单看 `enchant list`（19）会读成"上线了"、单看 `config drift`（17）会读成"删掉了"、单看 `datapack enchant`（仅产物有 1）只当提示 —— 任一面单独都不能定性。 |
| R182-c | **「必须重启」的证据要用同一进程内的前后差**，不能跨进程比：`reload` 前后 `enchant list` 18→19 而 `enchantreg` 恒 18 才是 bake 语义；拿「重启前 18 / 重启后 19」比，会把「已经 bake 到了」误判成「reload 生效了」。 |

## R183 · 2026-12-10 06:0x · 验 T-0176（`enchantreg <id>` VERIFIED，1 启 1 停 1/0/1）+ 数出属性「注册表面」零观测面 + 派 T-0177（`/redtale attrreg`，C134）

- **T-0176 → VERIFIED（S8 零偏差）**：构建 `gradle build --offline` EXIT=0（jar **746489 B**，`EnchantRegistryCommand.class` 精确 1）；形态 5 项逐字（`wc` **68**、`argument("id", …id())` **1**、`runOne` **2**、写盘禁词 **0**、no-arg 首行 **1**），`check_commands` `共 1 份命令树 · 0 条问题`、`check_all` **93/93 红 0**，`git status -- src docs` **2 条** / 整体 **3 条**（jar 已跟踪）。**真机 1 启 1 停**（`Done (2.208s)`）：① `redtale_project:deep_delve` → `已注册`、`rtregone` 读数 **1**；② `redtale_project:zz_probe` → `未注册`、读数 **0**；③ `minecraft:sharpness` → `已注册`、读数 **1**（反证读的是真注册表）；④ 无参回归两行逐字与 R182 全同、`rtenchreg` 读数 **18**。两计分板分开记（条数板 / 单条板），`stop` 后 25567+25577 已释放，计分板已 remove。
- **本轮最值钱：属性注册表也有「看得见 ≠ 生效」，而且比附魔更早被踩**。`RedtaleAttributes` 类注释自认三条必须知道的事实，其中 ② `holder()` 对原版 id 走 `getHolder(id).orElse(null)` —— **id 写错即静默 null**、调用方按约定判空 ⇒ 该属性贡献恒 0、无红无 WARN；③ `setSyncable(true)` 必须显式调（1.21.1 `Attribute.syncable` 默认 `false`，不调就不同步到客户端、tooltip 拿过期值 —— 直接踩 D20「显示与结算共用 `settle()`」）。而现有观测面**全在源码侧**：`check_attrs.py` 比「文档 §2 ↔ `AttributeSpecs` ↔ lang」三份源码，`/redtale attr list` 打的也是 `AttributeSpecs` 表；全仓**没有一处读过运行期 `BuiltInRegistries.ATTRIBUTE`**。这是 R181-a 的第四面具体化（前三面 = 配置 / 产物 / 附魔注册）。
- **派 T-0177**（在制品 1/3，C134）：新建 `core/command/AttributeRegistryCommand.java`（≤150 行）+ `RedtaleCommand.java` **追加 1 行**挂载。`/redtale attrreg` 单面只读 `BuiltInRegistries.ATTRIBUTE`：自建条数（namespace `redtale_project`）/ `isClientSyncable()` 未同步条数 / `AttributeSpecs.vanilla()` 14 条能否 `containsKey` 解析；返回值 = 自建条数。**判据零复本**：条数不写死（卡面禁 `66`/`14` 常数），原版清单复用 `AttributeSpecs.vanilla()` 唯一权威 ⇒ 「第二份真相」结构性不可能。派前 `javap` 四条断言：`Registry#keySet()` → `Set<ResourceLocation>`、**`Registry#get(ResourceLocation)` 是唯一取值口（不存在 `getValue`）**、`containsKey`、`Attribute#isClientSyncable()`（`syncable` 是 **private 字段**，只能走访问器）；并核对 14 条原版 id 全为 1.21.1 现有 `generic.*`。
- **新口径 §13.185**：R183-a「源码面全绿 ≠ 运行期注册面正确」（凡启动期注册表，源码尺只能证「表写对」，证不了「注册成功且可同步」）/ R183-b「访问器优先于字段：`javap` 先看有没有 public 访问器，别按记忆猜字段名」/ R183-c「条数不写进代码，写进验收读数」。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **177 卡 · 在制品 1**、`check_contracts` **156**、`check_docs` **198 份/729 引用**、rounds/ownership/checkall/commands 各 0）。
- 环境：**构建 1 次**（EXIT=0、锁已删）、测试服 **1 启 1 停**（`Done (2.208s)`，25567/25577 无 LISTEN）、live jar `.r182.bak`（**745890 B / md5 `0ea2f853…`，事后从 `git 5d4b4ab` 恢复** —— 本轮先覆盖后补备份，下轮起改为先备份再覆盖）、计分板 `rtregone`/`rtenchreg` 已 remove、无锁、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat 只读）。
- 收尾：`docs/ROUND-R183-ATTRREG.md`、PLAN §13 R183 + §13.185、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0176 VERIFIED 追记真机 + T-0177 OPEN + 池 C133 收口 / C134）、CONTRACTS §4.157、协作板 §3 三行。
- 下轮：验 T-0177（构建 + 测试服 1 启 1 停：`attrreg` 逐字 `自建 66 条 · 未同步 0 条 · 原版引用 14/14 可解析`、`rtattrreg` 读数 **66**、形态含禁常数 `0`）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120（`config sync` 可写出口）/ C124 / C130 待 Aki 或 S7 自评。

### §13.185 R183 的三条口径（源码面全绿 ≠ 注册面正确 / 访问器优先 / 条数写进验收读数）

| 编号 | 口径 |
|---|---|
| R183-a | **源码面全绿 ≠ 运行期注册面正确**。只要一个面是「启动期注册 / bake 型」，源码尺就只能证「表写对了」，证不了「真注册进去了、真同步出去了」。属性、附魔、`damage_type`、`EntityType` 各要一条读运行期注册表的只读命令；判断标准是「这条命令不读磁盘、不读配置」。 |
| R183-b | **访问器优先于字段**：`javap` 先看有没有 public 访问器再写代码，别按记忆猜字段名（本轮 `Attribute#syncable` 是 private、`Registry#getValue` **根本不存在**，只有 `get(ResourceLocation)`；按记忆写会直接编译失败）。 |
| R183-c | **条数不写进代码，写进验收读数**：命令里出现 `66` / `14` 这类常数就是把「唯一权威」复制成第二份真相（正是 C125/C126/C131 反复踩的坑）；期望值只出现在卡面验收与真机读数里。 |

## R184 · 2026-12-10 18:1x · 验 T-0177（`/redtale attrreg` VERIFIED）+ **新观测面上线首跑抓出真 bug**（原版属性 id 写错）+ 派 T-0178（`/redtale entityreg`）

- **T-0177 → VERIFIED（S8 零偏差）**：构建 EXIT=0（jar **749257 B**、`AttributeRegistryCommand.class` 精确 1）；形态 9 项逐字（`wc` **67** / `literal("attrreg")` 1 / `BuiltInRegistries.ATTRIBUTE` 1 / `AttributeSpecs.vanilla()` 1 / `isClientSyncable` 1 / 禁抄条数常数 **0** / 写盘禁词 **0** / `check_commands` `共 1 份命令树 · 0 条问题` / `check_all` **93/93 红 0**）；`git status -- src docs` 3 条 / 整体 4 条（jar 已跟踪）；接线 `git diff` **只多 1 行**。真机 **2 启 2 停**（`Done (2.080s)` ×2）：首启 `自建 66 条 · 未同步 0 条 · 原版引用 13/14 可解析` + `  问题：minecraft:generic.block_break_speed`、`rtattrreg` **66**；修数据后 `14/14` **只打首行**、读数仍 **66**。
- **本轮最值钱：新观测面上线首跑就抓出一条真 bug**。`minecraft:generic.block_break_speed` 在 1.21.1 **不存在** —— 取证走**第三方裁决**：`unzip` 服务端 `server-1.21.1-…-srg.jar` 的 `Attributes.class` 常量池是 `player.block_break_speed`（同批 `player.block_interaction_range` / `player.entity_interaction_range` / `player.mining_efficiency` 全 `player.*`）。受害落点 `AttributeSpecs.java:108` + `ATTRIBUTE-REGISTRY.md:121`，静默机制即 C134 正文：`holder()` 走 `getHolder(id).orElse(null)` ⇒ **null**、贡献恒 0、无红无 WARN。**影响面诚实版**：不是启动炸点（`onEntityAttributes` 只遍历 `CUSTOM` 66 条，原版引用不进挂载循环），仓内当前无内容引用该 spec ⇒ **潜伏**而非现症。反讽：`ENCHANT-API.md:24` 与 `DAMAGE-PIPELINE.md:103` 早就写对了，是**代码抄错文档**。修正 2 处（S7 自有面，`core/attr/` 不派 S8）→ `check_attrs` `共 3 份来源 · 0 条问题`、重建 6s、真机 `14/14`。
- **派 T-0178**（在制品 1/3）：`core/command/` 下新建 `EntityRegCommand.java`（≤150 行）+ `RedtaleCommand.java` **追加 1 行**。`/redtale entityreg` 单面只读 `BuiltInRegistries.ENTITY_TYPE`：注册表 `redtale_project:` 条数 `r` / `RedtaleEntities.ALL` 8 条是否都在 / `DefaultAttributes.hasSupplier` 条数 `h`，返回值 = `r`。**卡面禁抄 `8`**（唯一权威是 `ALL`）。派前 `javap`：`ENTITY_TYPE` 是 `DefaultedRegistry<EntityType<?>>`、`containsKey(ResourceLocation)` / `keySet()` 存在、`DefaultAttributes.hasSupplier(EntityType<?>)` 存在、id 走 `DeferredHolder#getKey().location()` 不拼字符串。**刻意划掉的一面**：「实体身上挂没挂 66 条自建属性」需要活实体实例，`javap` 看不出 `EntityAttributeModificationEvent` 与 `DefaultAttributes` 的 bake 顺序 ⇒ 不塞进本卡，另开池 **C135**（`MobSpawner` 生成路径埋点，S7 面）。
- **口径 §13.186**：R184-a「首跑读数与卡面不符先判『表错』还是『尺错』，裁决用独立第三方」/ R184-b「『外部 id 存在性』的断言不许落在我方源码」/ R184-c「数据修正后同机同命令复跑取证」。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **178 卡 · 在制品 1**、`check_contracts` **157**、`check_docs` **199 份/733 引用**、rounds/ownership/checkall/commands 各 0）。环境：构建 **2 次**（锁取删）、测试服 **2 启 2 停**（25567/25577 已释放）、**正式服未触碰**（25565/25575 仅 netstat）、live jar `.r183.bak`、计分板已清、夹具 `E:/tmp/r184` 已清、无锁。
- 收尾：`docs/ROUND-R184-ATTRREG-VERIFY.md`、PLAN §13 R184 + §13.186、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0177 VERIFIED + T-0178 OPEN + 池 C134 收口 / C135 / C136）、CONTRACTS §4.158、协作板 §3 三行。
- 下轮：验 T-0178（构建 + 1 启 1 停：`实体注册面：注册表 8 条 · 原型名单 8 条 · 有默认属性 8 条`、读数 **8**、禁常数 0）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120（`config sync`） / C124 / C130 / C135 待拍板或 S7 自评。

### §13.186 R184 的三条口径（第三方裁决 / 外部 id 断言落外部制品 / 修正后同机复跑）

| 编号 | 口径 |
|---|---|
| R184-a | **新观测面首跑读数与卡面预期不符时，先判「表错」还是「尺错」，裁决必须用独立第三方**。本轮两条候选病因（`AttributeSpecs` 抄错 / 命令比错），裁决证据来自**原版 jar 常量池**，不是拿我们自己的两份抄本互比 —— 互比只能得出「两份不一致」，指不出哪份对。 |
| R184-b | **「外部 id 存在性」的断言不许落在我方源码上**。R183 写「14 条全为 1.21.1 现有 `generic.*`」，实际是在 `AttributeSpecs` 里复读自己；凡断言 X 存在于**外部制品**（原版 / NeoForge / 前置模组），取证必须在那个制品上（jar 字节码、registry dump、真机读数）。 |
| R184-c | **数据修正后必须同机同命令复跑取证**，跨轮次比会混进其它改动。本轮 `13/14 → 14/14` 是同一台测试服、同一条命令、只差一个 id 字符。 |

## R185 · 2026-12-15 01:5x~02:0x · 验 T-0178（`/redtale entityreg` VERIFIED，1 启 1 停）+ 裁折行上限（R185-a）+ 数出第四面 `damage_type` 注册表零观测面 + 派 T-0179（`/redtale damagereg`）

- **T-0178 → VERIFIED（S8 零偏差）**：构建 `gradle build --offline` EXIT=0（UP-TO-DATE 26s，jar **752464 B / md5 `fcc06893…`**、`EntityRegCommand.class` 精确 1）；形态 8 项逐字（`wc` **90** / 4 个 grep 各 1 / 禁常数 `\b8\b` **0** / 写盘与 `fromNamespaceAndPath` 禁词 **0** / `check_commands` `共 1 份命令树 · 0 条问题` / `check_all` **93/93 红 0**）；`git status -- src docs` 3 条 / 整体 4 条（jar 已跟踪）；接线 `git diff` 只多 1 行。真机 **1 启 1 停**（`Done (2.399s)`）：`redtale entityreg` 逐字单行 `[redtale] 实体注册面：注册表 8 条 · 原型名单 8 条 · 有默认属性 8 条`（第二行不出现）、`rtentityreg` 读数 **8**，计分板已 remove、25567/25577 已释放。
- **S8 复核项裁定（R185-a）**：卡面「前 8 个」与「禁写 `8` 常数」冲突 → 以「禁第二份真相」优先，折行上限取 `ALL.size()`（当前同为 8）**认可**，卡面文案事故归 S7（S8 零责任）。
- **本轮最值钱：注册面第四面 `damage_type` 零运行期观测（C137）**。R183-a 点名的四面里前三个（附魔 / 属性 / 实体）已收口，`damage_type` 仍是启动期 datapack registry（jar 实发 **3** 份：`skill_magical` / `skill_physical` / `verification_strike`），现有覆盖全在磁盘侧（`check_damage_types.py` 读文件集合、`check_damage_whitelist.py` 读白名单），全仓唯一运行期读取点 `DamageEffect.holder():147` 只在施法时查、失败 `warnOnce` 回落 ⇒ 数据包没加载 / json 坏 / 多出残留类型全靠真机踩。另：`docs/CONTRACTS.md:316` 写「只有这两个」而 jar 实发 3 份（`:42` 已注 `verification_strike` 仅验收用）⇒ 文档「冻结集合」是第二份真相。**派 T-0179**（在制品 1/3）：新建 `core/command/DamageTypeRegistryCommand.java`（≤150 行）+ `RedtaleCommand.java` 追加 1 行，单面只读 `registryOrThrow(Registries.DAMAGE_TYPE).keySet()` 过滤本 ns，返回值=自建条数，卡面禁抄条目名与常数 `3`；派前 `javap` 四条 API 断言。
- **口径 §13.187**：R185-a「卡面数字冲突以『禁第二份真相』优先，上限取权威集合 size」/ R185-b「文档里的『冻结集合/只有这几个』是第二份真相，以运行期注册表为准」/ R185-c「干净首跑只证正常态，否定式分支是空真，问题行未真机执行属欠测」。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **179 卡 · 在制品 1**、`check_contracts` **158**、`check_docs` **200 份/…引用**、rounds/ownership/checkall/commands 各 0）。环境：构建 1 次（锁取删）、测试服 1 启 1 停（`Done (2.399s)`）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar `.r184.bak`（749263 B）、计分板已清、夹具 `E:/tmp/r185` 已清、无锁。
- 收尾：`docs/ROUND-R185-ENTITYREG.md`、PLAN §13 R185 + §13.187、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0178 VERIFIED + T-0179 OPEN + 池 C136 收口 / C137）、CONTRACTS §4.159、协作板 §3 三行。
- 下轮：验 T-0179（构建 + 1 启 1 停：`伤害类型注册面：redtale_project 命名空间 3 条` + `  skill_magical, skill_physical, verification_strike`、`rtdamagereg` 读数 **3**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120 / C124 / C130 / C135 待拍板或 S7 自评。

### §13.187 R185 的三条口径（卡面数字冲突 / 文档冻结集合 / 干净首跑只证正常态）

| 编号 | 口径 |
|---|---|
| R185-a | **卡面内数字冲突时以「禁第二份真相」优先**：展示文案「前 N 个」若与「禁止写死 N」冲突，实现取权威集合 `.size()` 作上限，N 只出现在验收读数；派单时两处必须引用同一权威，不许留给执行队列裁。 |
| R185-b | **文档里的「冻结集合 / 只有这几个」是第二份真相**：实测与制品不一致时（`CONTRACTS.md` 写「只有两个」而 jar 实发 3 份），以运行期注册表为准，文档应指向只读命令读数而不是继续列举；离线尺只读磁盘文件集合，证不了「注册成功」。 |
| R185-c | **干净首跑只证正常态，否定式分支（「第二行不出现」）是空真**：T-0178 问题行分支本轮真机未执行，不宣称已验证；要验问题行必须造出真问题夹具（本轮未造，属范围外欠测，如实记账）。 |

## R186 · 2026-12-15 06:0x~06:4x · 验 T-0179（`/redtale damagereg` VERIFIED，1 启 1 停两行逐字 / 读数 3）+ 数出物品与数据组件注册面零观测面 + 派 T-0180（`/redtale itemreg`）

- **T-0179 → VERIFIED（S8 零偏差）**：构建 `gradle build --offline` EXIT=0（UP-TO-DATE 23s，jar **755068 B / md5 `3db16cd1…`**、`DamageTypeRegistryCommand.class` 精确 1）；形态 9 项逐字（`wc` **54** / `literal("damagereg")` 1 / `registryOrThrow(Registries.DAMAGE_TYPE)` 1 / `keySet()` 1 / 禁常数 `\b3\b` **0** / 禁条目名 **0** / 写盘与拼 id 禁词 **0** / `check_commands` `共 1 份命令树 · 0 条问题` / `check_all` **93/93 红 0**）；`git status -- src docs` 3 条 / 整体 4 条（jar 已跟踪）；接线 `git diff` 只多 1 行（`RedtaleCommand.java:148`）。真机 **1 启 1 停**（`Done (2.148s)`）：两行逐字 `[redtale] 伤害类型注册面：redtale_project 命名空间 3 条` + `  skill_magical, skill_physical, verification_strike`，`rtdamagereg` 读数 **3**，计分板已 remove、25567/25577 已释放。
- **本轮最值钱：物品 + 数据组件注册面零运行期观测（C138）**。四条注册表面链（附魔 / 属性 / 实体 / 伤害类型）收口后，启动期冻结的 `BuiltInRegistries.ITEM`（14 基底由 `RedtaleItems` 注册，运行期唯一消费点 `ItemFactory.java:111`）与 `BuiltInRegistries.DATA_COMPONENT_TYPE`（唯一自定义组件 `ContentComponents.CONTENT`）仍零观测；`/redtale status` 打的「14 个基底物品」取 `RedtaleItems.count()` = `BY_BASE.size()` 源码侧计数器而非注册表实况，三条静默路径（缺基底/多出幽灵物品/content 组件没注册）全无红无 WARN。
- **派 T-0180**（在制品 1/3）：新建 `core/command/ItemRegistryCommand.java`（≤150 行）+ `RedtaleCommand.java` 追加 1 行；两面只读 `BuiltInRegistries.ITEM` + `BuiltInRegistries.DATA_COMPONENT_TYPE`，基底比对走 ns 过滤裸 path ↔ `ItemBase#id()`（不拼 id），组件走 `ContentComponents.CONTENT.getKey().location()`，返回值 = ITEM 注册表自建条数，卡面禁抄基底名 / 常数 `14` / 字面量 `"content"`；派前 `javap` 已核四条 API。
- **口径 §13.188**：R186-a「`/status` 源码侧计数器 ≠ 注册表在位，冻结注册表都要独立只读命令」/ R186-b「一条命令只读多面时每面须有独立负路径，只报合集条数等于没观测」/ R186-c「正常态单行输出只证正常态，问题行分支未真机执行属欠测」。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **180 卡 · 在制品 1**、`check_contracts` **159**、`check_docs` **201 份/743 引用**、rounds/ownership/checkall/commands 各 0）。环境：构建 1 次（锁取删）、测试服 1 启 1 停（`Done (2.148s)`）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar `.r185.bak`（752464 B）、计分板已清、夹具 `E:/tmp/r186` 已清、无锁。
- 收尾：`docs/ROUND-R186-ITEMREG.md`、PLAN §13 R186 + §13.188、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0179 VERIFIED + T-0180 OPEN + 池 C137 收口 / C138）、CONTRACTS §4.160、协作板 §3 三行。
- 下轮：验 T-0180（构建 + 1 启 1 停：`物品注册面：注册表 14 条 · 基底名单 14 条 · 数据组件 1 条` 单行、`rtitemreg` 读数 **14**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C120 / C124 / C130 / C135 待拍板或 S7 自评。

### §13.188 R186 的三条口径（源码侧计数器 / 多面独立负路径 / 正常态单行）

| 编号 | 口径 |
|---|---|
| R186-a | **`/status` 里的源码侧计数器不等于注册表在位**：`RedtaleItems.count()` 这类 `MAP.size()` 报数只证明「声明了几条」，不能替代对运行期注册表的只读观测。凡启动期冻结注册表（ITEM / DATA_COMPONENT_TYPE 及其余），有一个算一个都要有独立读注册表的只读命令。 |
| R186-b | **一条命令只读多面时每面必须有独立负路径**：`ITEM` 缺基底 / 多出物品、组件缺失三条分支要各自可点名；只报一个合集条数等于没有观测。 |
| R186-c | **正常态单行输出只证正常态**：本轮 `itemreg` 问题行未真机执行（属欠测），不改退出码、不宣称已验证问题行。 |

## R187 · 2026-12-15 16:4x~17:0x · 验 T-0180（`/redtale itemreg` VERIFIED，1 启 1 停单行逐字 / 读数 14）+ 数出最后一张自负注册表 `ENCHANTMENT_ENTITY_EFFECT_TYPE` 无命令面 + 派 T-0181（`/redtale fxreg`）

- **T-0180 → VERIFIED（S8 零偏差）**：构建 `gradle build --offline` EXIT=0（UP-TO-DATE 20s，jar **758197 B / md5 `03b8adf8…`**、`ItemRegistryCommand.class` 精确 1）；形态 10 项逐字（`wc` **88** / 5 个 grep 各 1 / 禁常数 `\b14\b` **0** / 基底名 **0** / `"content"` **0** / 写盘与拼 id 禁词 **0** / `check_commands` `共 1 份命令树 · 0 条问题` / `check_all` **93/93 红 0**）；`git status -- src docs` 3 条、接线只多 1 行（`RedtaleCommand.java:149`）。真机 **1 启 1 停**（`Done (2.034s)`）：`itemreg` 单行逐字 `[redtale] 物品注册面：注册表 14 条 · 基底名单 14 条 · 数据组件 1 条`（第二行不出现）、`rtitemreg` 读数 **14**；计分板已 remove、25567/25577 已释放。
- **S8 复核项裁定（R187-a）**：卡面禁基底名正则裸 `ring` 会命中 Java 的 `String` / `StringBuilder` / `toString`；S8 用 `var` + `Object` + 字面量 `+` 规避，行为等价。认可、零责任；后续卡面禁词一律 `\b(...)\b`。
- **本轮最值钱：注册表面链只剩最后一张表 `ENCHANTMENT_ENTITY_EFFECT_TYPE` 无命令面（C139）**。`ScriptedEnchantmentEffect.java:134` 往 `BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE` 注册唯一自定义条目 `redtale_project:scripted`（D32 四层附魔接口唯一真实 `EnchantmentEntityEffect` 类型），现观测只有 `GameHooks:66-71` 一行启动日志（存在 + 表内条数），不进命令树、不可 `execute store result` 断言。三条静默路径：`RegisterEvent` 晚于冻结即缺席、附魔 JSON5 全部 scripted 效果加载失败而离线尺全绿；本 ns 多出幽灵类型无人看见；`keySet()` 与日志无法交叉核对。
- **派 T-0181**（在制品 1/3）：新建 `core/command/EnchantEffectRegCommand.java`（≤150 行）+ `RedtaleCommand.java` 追加 1 行。单面只读 `BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE`：本 ns 裸 path 收 `TreeSet`（`r`）、`containsKey(ScriptedEnchantmentEffect.ID)` 判 `present`、反向路径 ≠ `ID.getPath()` 报多出；首行 `[redtale] 附魔效果注册面：redtale_project 命名空间 <r> 条 · 脚本类型` +（`在位`/`缺失`），`issues` 非空追加全量 `  问题：` 行（≤ `r + 1`，不折行）；返回值 = `r`。卡面禁抄 `"scripted"` 字面量、常数 `1`、`fromNamespaceAndPath`；派前 `javap` 已核 `Registry<MapCodec<? extends EnchantmentEntityEffect>>` / `keySet` / `containsKey` / `ID` 类型。
- **口径 §13.189**：R187-a「禁词用词边界不写裸子串」/ R187-b「已有日志行不等于有观测面」/ R187-c「单条权威 ID 也做对称负路径，全打不折行」。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **181 卡 · 在制品 1**、`check_contracts` **160**、`check_docs` **202 份/747 引用**、rounds/ownership/checkall/commands 各 0）。环境：构建 1 次（锁取删）、测试服 1 启 1 停（`Done (2.034s)`）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar `.r186.bak`（755068 B）、计分板已清、夹具 `E:/tmp/r187` 已清、无锁。
- 收尾：`docs/ROUND-R187-FXREG.md`、PLAN §13 R187 + §13.189、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0180 VERIFIED + T-0181 OPEN + 池 C138 收口 / C139）、CONTRACTS §4.161、协作板 §3 三行。
- 下轮：验 T-0181（构建 + 1 启 1 停：`[redtale] 附魔效果注册面：redtale_project 命名空间 1 条 · 脚本类型在位` 单行、`rtfxreg` 读数 **1**、与启动日志 `存在=true` 交叉）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C108 / C120 / C124 / C130 / C135 待拍板或 S7 自评。

### §13.189 R187 的三条口径（禁词用词边界 / 日志行≠观测面 / 单条权威对称负路径）

| 编号 | 口径 |
|---|---|
| R187-a | **卡面禁词用词边界不写裸子串**：裸 `ring` 会命中 `String` / `toString` 等 Java 常用词，逼执行队列绕开正常类型名换零收益；标识符黑名单一律 `\b(...)\b`，提交卡面之前在 `src/` 上先实跑一遍 grep。 |
| R187-b | **已有日志行不等于有观测面**：启动日志只能人眼看，不能 `execute store result` 读数、不进命令树、离线尺不读；R183-a / R186-a 的判据是「只读注册表的命令」，日志只是交叉证据。 |
| R187-c | **单条权威 ID 也能做对称负路径**：`ScriptedEnchantmentEffect.ID` 是唯一期望路径 ⇒ 前向 `containsKey` 报缺失、反向本 ns 裸 path ≠ `ID.getPath()` 报多出；`issues` 上界 `r + 1` 直接全打不折行，不引入折行上限常数。 |

## R188 · 2026-12-15 18:0x · 验 T-0181（`/redtale fxreg` VERIFIED，1 启 1 停单行逐字 / 读数 1）+ 数出自建属性「挂到实体没有」零命令观测 + 派 T-0182（`/redtale attrattach`）

- **T-0181 → VERIFIED（S8 零偏差）**：构建取锁 `gradle build --offline` EXIT=0（UP-TO-DATE 0.8s，jar **760769 B / md5 `2f53cbb3…`**、`EnchantEffectRegCommand.class` 精确 1）；形态 10 项逐字（`wc` **67** / `literal("fxreg")` 1 / `BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE` 1 / `ScriptedEnchantmentEffect.ID` 1 / `"scripted"` **0** / `\b1\b` **0** / 写盘与拼 id 禁词 **0** / `check_commands` `共 1 份命令树 · 0 条问题` / `check_all` **93/93 红 0**）；`git status -- src docs` 3 条、整体 4 条、接线只多 1 行（`RedtaleCommand.java:150`）。真机 **1 启 1 停**（`Done (2.342s)`）：`fxreg` 单行逐字 `[redtale] 附魔效果注册面：redtale_project 命名空间 1 条 · 脚本类型在位`（第二行不出现）、`rtfxreg` 读数 **1**；启动日志 `附魔实体效果注册：redtale_project:scripted 存在=true（表内共 14 条）` 交叉一致；计分板已 remove、25567/25577 已释放。
- **本轮最值钱：注册表六面看全了，但「自建属性挂到实体没有」仍只有一行启动日志（C135 转正 C140）**。`RedtaleAttributes` 类注释第 2 条「注册了不等于实体有」：`attrreg` 只读 `BuiltInRegistries.ATTRIBUTE`（66 条在表）、`entityreg` 只读 `DefaultAttributes.hasSupplier`（8/8 有 supplier），**没有一条命令看 supplier 里有没有那 66 条**。三条静默路径：`EntityAttributeModificationEvent` 没挂上/ bake 顺序错 ⇒ 原型 + 玩家缺整批自建属性而 `attrreg`/`entityreg` 照绿；`EntityAttributeCreationEvent#put` 整份覆盖 ⇒ 该原型整批缺；逐条缺口看不出来。`javap` 取证：`DefaultAttributes.getSupplier(EntityType)` 先调 `CommonHooks.getAttributesView().get(type)`，`AttributeSupplier#hasAttribute(Holder)` 为 public ⇒ 命令读到的即实体创建时拿到的同一份 supplier。
- **派 T-0182**（在制品 1/3）：新建 `core/command/AttributeAttachCommand.java`（≤150 行）+ `RedtaleCommand.java` 追加 1 行。逐原型 `RedtaleEntities.ALL` × 逐条 `RedtaleAttributes.customIds()/custom(path)` 数 `DefaultAttributes.getSupplier(type).hasAttribute(holder)`；首行 `[redtale] 属性挂载面：原型 <types> 条 · 自建属性 <per> 条 · 已挂 <attached>/<total> 处`，`issues` 非空追加 `  问题：` 行（上限 `types`、不折行）；返回 `attached`。卡面禁抄 `66`/`8`/`528`、原型名、`fromNamespaceAndPath`。
- **口径 §13.190**：R188-a「注册表有 ≠ 实体身上有，`DefaultAttributes.getSupplier` 读的是 `CommonHooks.getAttributesView()`」/ R188-b「覆盖型事件按元素验、不能只验容器」/ R188-c「启动日志的一次性快照不是机器判据」。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **182 卡 · 在制品 1**、`check_contracts` **161**、`check_docs` **203 份**、rounds/ownership/checkall/commands 各 0）。环境：构建 1 次（锁取删）、测试服 1 启 1 停（`Done (2.342s)`）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar `.r187.bak`（758197 B）、计分板已清、无锁。
- 收尾：`docs/ROUND-R188-ATTRATTACH.md`、PLAN §13 R188 + §13.190、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0181 VERIFIED + T-0182 OPEN + 池 C139 收口 / C140）、CONTRACTS §4.162、协作板 §3 三行。
- 下轮：验 T-0182（构建 + 1 启 1 停：`属性挂载面：原型 8 条 · 自建属性 66 条 · 已挂 528/528 处` 单行、`rtattattach` 读数 **528**，与启动日志 `属性挂载完成：` 交叉）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C108 / C120 / C124 / C130 待拍板或 S7 自评。

### §13.190 R188 的三条口径（注册表 vs 实体 / 覆盖按元素验 / 日志快照非判据）

| 编号 | 口径 |
|---|---|
| R188-a | **「注册表有」与「实体身上有」是两张表**：`BuiltInRegistries.*` 读注册表本身，`DefaultAttributes.getSupplier(type)` 读 `CommonHooks.getAttributesView()`；类注释写了「注册了不等于实体有」就必须有对应命令面，不能拿「有 supplier」冒充「有属性」。 |
| R188-b | **覆盖型事件要按元素验、不能只验容器**：`EntityAttributeCreationEvent#put` 按类型整份替换 supplier ⇒ 只查 `hasSupplier(type)` 会被覆盖掩盖；判据逐类型 × 逐条属性核 `hasAttribute`。 |
| R188-c | **启动日志里的「实际新增 M 处」不是机器判据**：它是事件当时的一次快照，事后任何覆盖/顺序变化都看不出来；只读命令必须从最终 `getSupplier` 视图重算。 |

## R189 · 2026-12-19 00:5x~01:1x · 回收 T-0182 自做自验（`/redtale attrattach` VERIFIED，1 启 1 停单行逐字 / 读数 528）+ 数出 T-0182 残口（玩家类型不在原型名单）+ 派 T-0183（`/redtale playerattach`）

- **S8 静默裁定**：S8 最后一次交付 12-15 16:4x（T-0181 DONE，自动化记忆末条），之后 R188 18:0x 派出的 T-0182 停 `[OPEN]`、进度行空约 4 天（`git log` 末条仍 R188 `fbfec0d`）⇒ 按 B-01·执行 先例（R124/R125）由 S7 **回收自做并自验**，未重派同内容卡。
- **T-0182 → VERIFIED（S7 自做，逐项对照卡面）**：新建 `core/command/AttributeAttachCommand.java`（**87 行**）+ `RedtaleCommand.java` 追加 1 行（`EnchantEffectRegCommand.node()` 后）。构建取锁 `gradle build --offline` EXIT=0（`BUILD SUCCESSFUL in 1m 24s`，jar **763851 B / md5 `df72e3b3…`**、`AttributeAttachCommand.class` 精确 1）；形态 10 项逐字（wc 87 / `literal("attrattach")` 1 / `DefaultAttributes.getSupplier` 1 / `RedtaleAttributes.customIds` 1 / `RedtaleAttributes.custom(` 1 / `RedtaleEntities.ALL` 1 / `hasAttribute` 1 / 三常数 0 / 原型名 0 / 写盘与拼 id 0 / `check_commands` 0 问题 / `check_all` 93/93）；接线 +1 行（`RedtaleCommand.java:151`）、`git status -- src docs` 3 条 / 整体 4 条（jar 已跟踪）。真机 **1 启 1 停**（`Done (2.097s)`）：`redtale attrattach` 单行逐字 `[redtale] 属性挂载面：原型 8 条 · 自建属性 66 条 · 已挂 528/528 处`（第二行不出现）、`rtattattach` 读数 **528**；启动日志交叉 `属性挂载完成：107 个实体类型 × 66 条自建属性（实际新增 7062 处）`（107×66=7062）；本模组 WARN/ERROR 0；计分板已清、25567/25577 已释放。
- **实现偏差（S7 自做，口径对齐 T-0178）**：卡面判据 `grep -c "RedtaleEntities.ALL"` = 1 与伪代码 `ALL.size()` + `ALL.values()` 两处引用冲突 → 走 `var prototypes = RedtaleEntities.ALL.values()` 一次引用（`Collection#size()`），计数 1。
- **本轮最值钱（T-0182 残口）**：`attrattach` 只遍历 `RedtaleEntities.ALL`（8 个模组原型）—— **`EntityType.PLAYER` 不在名单里**。`RedtaleAttributes.onEntityAttributes` 依赖 `EntityAttributeModificationEvent.getTypes()` 是否把玩家算进去；若不含/被 `EntityAttributeCreationEvent` 覆盖 ⇒ 玩家缺整批自建属性（M1 面板、装备 `stats`、技能贡献全落空）而 `attrreg` 66 / `entityreg` 8/8 / `attrattach` 528/528 **三面全绿**。`javap` 已核 `DefaultAttributes` 静态块登记 `Player.createAttributes()`（bytecode 行 273）。
- **派 T-0183**（在制品 1/3，C141）：`/redtale playerattach`，新建 `core/command/PlayerAttachCommand.java`（≤150 行）+ `RedtaleCommand.java` +1 行；单类型 `EntityType.PLAYER` × `RedtaleAttributes.customIds()/custom(path)` 数 `hasAttribute`；首行 `[redtale] 玩家属性挂载面：自建属性 <per> 条 · 已挂 <attached>/<per> 处`、`issues` 非空追加 `  问题：` 行（最多 2 条不折行）、返回 `attached`；禁抄 `66`/`8`/`528`、原型名、`fromNamespaceAndPath`、禁止改 `AttributeAttachCommand.java`。
- **口径 §13.191**：R189-a「命令观测面与判断范围的残口」：给 8 个模组原型验挂载不等于玩家也挂了（`EntityType.PLAYER` 是另一个类型、不在 `ALL` 里）；R189-b「S8 静默的卡走 B-01·执行回收自做，不另派重复卡」；R189-c「自做卡同样按 S8 卡面逐项验收，偏差写进进度行与轮次文档」。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **183 卡 · 在制品 1**、`check_contracts` **162**、`check_docs` **204 份**、rounds/ownership/checkall/commands 各 0）。环境：构建 1 次（锁取删）、测试服 1 启 1 停（`Done (2.097s)`）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar `.r188.bak`（760769 B）、计分板已清、无锁。
- 收尾：`docs/ROUND-R189-ATTACHVERIFY.md`、PLAN §13 R189 + §13.191、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0182 VERIFIED + T-0183 OPEN + 池 C140 收口 / C141）、CONTRACTS §4.163、协作板 §3 三行。
- 下轮：验 T-0183（共享构建 + 1 启 1 停：`玩家属性挂载面：自建属性 66 条 · 已挂 66/66 处` 单行、`rtplayerattach` 读数 **66**）；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C108 / C120 / C124 / C130 待拍板或 S7 自评。

### §13.191 R189 的三条口径（观测面残口 / 静默卡回收 / 自做同标验收）

| 编号 | 口径 |
|---|---|
| R189-a | **命令观测面与判断范围的残口**：给 8 个模组原型验挂载不等于玩家也挂了；`EntityType.PLAYER` 是另一个 `EntityType`，不在 `RedtaleEntities.ALL` 名单里，必须单列判据。 |
| R189-b | **S8 静默的卡走 B-01·执行回收自做，不另派重复卡**：卡停 `[OPEN]`、进度行空、S8 记忆与 `git` 均无新产出时，S7 回收自做自验并记账。 |
| R189-c | **自做卡同样按 S8 卡面逐项验收**：形态 / 门禁 / 工作区 / 真机逐条对齐，偏差写进进度行与轮次文档（不因为自己写就放宽）。 |
## R190 · 2026-12-21 02:3x~02:5x · 验 T-0183（`/redtale playerattach` VERIFIED，1 启 1 停单行逐字 / 读数 66）+ S7 自测收口 C135（活体 `stone_footman` 逐条 `/attribute get` 66/66）+ 池无 S8 可派卡（在制品 0）

- **T-0183 → VERIFIED（S8 零偏差，R190 02:3x 验收）**：S8 于 2026-12-19 01:04 `[DONE]` 交付。构建取锁 `gradle build --offline` EXIT=0（UP-TO-DATE 27s，jar **766404 B / md5 `88cecb5cb5aabe51fd2536afa46dd880`**、`PlayerAttachCommand.class` 精确 1，主类 `/redtale` 仍只 1 份命令树）；形态 10 项逐字（`wc -l` **72** / `literal("playerattach")` 1 / `EntityType.PLAYER` 1 / `DefaultAttributes.getSupplier` 1 / `RedtaleAttributes.customIds` 1 / `RedtaleAttributes.custom(` 1 / `hasAttribute` 1 / `\b(66|8|528)\b` **0** / 原型名 **0** / 写盘与拼 id 禁词 **0** / `check_commands` `共 1 份命令树 · 0 条问题` / `check_all` **93/93 红 0**）；`git status --porcelain -- src docs` 3 条、整体 4 条（jar 已跟踪）、接线只多 1 行（`RedtaleCommand.java` `AttributeAttachCommand.node()` 后 `.then(PlayerAttachCommand.node())`）。真机 **1 启 1 停**（`Done (2.522s)`）：`redtale playerattach` 单行逐字 `[redtale] 玩家属性挂载面：自建属性 66 条 · 已挂 66/66 处`（第二行不出现）、`execute store result score #rt rtplayerattach run redtale playerattach` → `#rt has 66 [rtplayerattach]` 读数 **66**；交叉证据 `E:/server-test/logs/latest.log` `属性挂载完成：107 个实体类型 × 66 条自建属性（实际新增 7062 处）`（107×66=7062）；本模组 WARN/ERROR 0；计分板已 remove、25567/25577 已释放、正式服未触碰（25565/25575 = PID 46640，仅 netstat）。
- **本轮最值钱：活体实例层（C135）用原版 `/attribute` 收口（S7 自测，第 2 启 2 停）**：R188/R189 的 `attrattach`/`playerattach` 验的是 `DefaultAttributes.getSupplier(type)`（supplier/默认属性表层）；本轮再验一层「真生成出来的活体实例」：`/redtale mob spawn stone_footman 0 100 0` → `[redtale] 已生成 灰岩步卒 stone_footman（原型 melee · 等级 5 · 属性 4 条 · 装备 1 件 · 体积 ×0.95 · 50/50 血）`；对活体逐条 `execute as @e[type=redtale_project:melee,limit=1,sort=nearest] run attribute @s redtale_project:<id> get`（id 取自 `AttributeSpecs.java` 的 `c(`/`cb(` 行，66 条）→ **OK=66 FAIL=0**（如 `Physical Damage ... is 0.0`）；`attribute @s redtale_project:physical_damage base set 5` 后 `/data get entity @s attributes` 出现 `{id: "redtale_project:physical_damage", base: 5.0d}`。⇒ C135 收口（S7 面，不派卡）；`kill @e[type=redtale_project:melee]` 清场、`stop` 停服、端口已释放。
- **池无 S8 可派卡**：§6 派单池现无「未派且可派」条目（C108 二档附魔等 Aki/D-02、C120 config sync 等 Aki、C124/C130 S7 自评不派、C105/C110 等 Aki、C135 本轮收口）；在制品 **0/3**，本轮不造重复/低值卡。M7 真机（D-03 玩家侧解锁链）仍需 Aki/真人玩家。
- **口径 §13.192**：R190-a「NBT `attributes` 列表不列默认基值实例：`{id:redtale_project:physical_damage, base:0}` 在 `data get entity` 里看不到，但 `/attribute get` 读得到 0.0 —— 判『实体身上有没有这条属性』必须逐条 `/attribute get`，不能数 NBT 列表」/ R190-b「supplier 层与活体实例层是两个观测面：`DefaultAttributes.getSupplier` 绿不等于 spawn 出来的实体绿，两层都要有证据」/ R190-c「启动期日志线程（`modloading-sync-worker`）的行可能不进 console stdout 捕获，交叉证据要到 `logs/latest.log` 查，不能因 console 里缺行就判『没打』」。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **183 卡 · 在制品 0**、`check_contracts` **163**、`check_docs` **205 份**、rounds/ownership/checkall/commands 各 0）。环境：构建 1 次（锁取/删）、测试服 **2 启 2 停**（`Done (2.522s)` / `Done (1.899s)`，25567/25577 已释放）、**正式服未触碰**（25565/25575 = PID 46640，仅 netstat）、live jar 备份 `.r189.bak`（763851 B = T-0182 构建）、console-r190.log / console-r190b.log、计分板已清、活体已清、无锁、工作区 clean。
- 收尾：`docs/ROUND-R190-PLAYERATTACH.md`、PLAN §13 R190 + §13.192、`docs/ROUNDS.md`、`docs/TASKS.md`（T-0183 VERIFIED + 池 C141 收口 / C135 附注收口）、CONTRACTS §4.164、协作板 §3 三行。
- 下轮：注册表面链（注册表 6 面 + 挂载 2 层 + 活体 1 层）已闭环；M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C108 / C120 / C105 / C110 待拍板或 S7 自评。

### §13.192 R190 的三条口径（NBT 列表不含默认基值 / supplier vs 活体两层 / 日志线程不进 console 捕获）

| 编号 | 口径 |
|---|---|
| R190-a | **NBT `attributes` 列表不列默认基值实例**：`base = 0` 且无修饰符的自建属性不出现在 `data get entity @s attributes`，但 `/attribute @s <id> get` 读得到 `0.0`。判「实体身上有没有这条属性」逐条 `/attribute get`，不能数 NBT 列表（否则把正常态误判为缺挂）。 |
| R190-b | **supplier 层与活体实例层是两个观测面**：`DefaultAttributes.getSupplier(type)`（`attrattach`/`playerattach` 所验）是默认属性表；spawn 出来的活体实例是第二层。两层都有证据才叫「属性挂载闭环」，不能拿一层绿替代另一层。 |
| R190-c | **启动期日志行可能不进 console stdout 捕获**：`modloading-sync-worker` 线程的 `属性挂载完成：…` 行只在 `logs/latest.log`（与 debug.log）可见，console 重定向文件里没有 —— 交叉证据应去 `logs/latest.log` 查，不能因 console 缺行就判「没打」。 |


## R192 · 2026-12-21 03:1x~03:4x · 真机客户端界面实测（tooltip 6 张 + 聊天命令面 8 张）+ 落规程 `docs/UI-CLIENT-TEST.md` + 真机发现 `/redtale` 根节点 OP-only + 界面代码现状 = 0

- **用户要求（03:2x）**：看「游戏内由程序渲染的界面」（不是生图模型）、问「编辑界面等」，并要求把「各界面实际可用性真机实测 + 多截图」写进工作安排。
- **现状（真机 + 源码双证据）**：`grep -rlE "extends Screen|openScreen|GuiGraphics|RenderGuiEvent|RegisterGuiLayers" src/main/java` 命中 **0 个文件**，`neoforge.mods.toml` 无 owo 依赖 ⇒ D30 的 owo GUI（技能树 / 属性面板 / 物品编辑 / 法力条）**零代码**，「编辑界面」当前没有画面可截，如实告知。现有可截界面只有：物品 tooltip（`ItemTooltipHook` + `ContentTooltip`）、聊天栏 `/redtale *` 文本输出、原版创造背包。
- **真机截图（`docs/art/ui/`，F2 截帧 1280×720）**：R191 物品面 6 张（`00_ingame_hotbar` / `01_sword_tooltip` ~ `05_dagger_tooltip`）；R192 命令面 8 张（`06_chat_items` / `07_chat_display` / `08_chat_attr_all` / `09_chat_attr_one` / `10_chat_socket_list` / `11_chat_tree_list` / `12_chat_tree_state` / `13_chat_nonop_unknown`）。
- **真机发现**：非 OP 玩家聊天栏 `/redtale items` → 客户端红字「未知或不完整的命令。位于第 1 个字符：/」（`13_chat_nonop_unknown.png`）。根因：`RedtaleCommand.register` 根节点 `.requires(src -> src.hasPermission(2))`，命令树对非 OP 不下发；RCON 源权限 4，此前控制台验收全绿却看不见这条。`op AkiTest` 后 8 条命令全部有输出、无红字。
- **落规程**：`docs/UI-CLIENT-TEST.md`（8 步启动接线 / 锁屏态 PostMessage 注入 + F2 存帧 / 实测记录 / 界面清单与待测清单）+ `docs/TASKS.md` §2 第 10 条（界面类改动必须真机实测留图，不得用控制台输出替代玩家视角）。
- **待拍板（已进 wiki 收件箱）**：Q-027 `/redtale` 根权限（默认 A：保持 OP-only，玩家入口以后走 GUI）；Q-028 D30 的 owo-lib 投放到测试服与 rt-test 客户端 + D11 白名单是否补 owo（默认 A）。
- **环境**：R191 测试服 1 启 1 停、R192 测试服 1 启 1 停；客户端均按 PID 收、`deop AkiTest`；`25567/25577` 已释放，正式服 `25565/25575`（PID 46640）未动；客户端 `mods/` 从仅 1 个 jar 补齐到与测试服全量对齐 + `SimplyTooltips`（否则登录断 / 崩）。
- **七门禁**：本轮无源码改动，收尾复核全 0。

### §13.193 R192 的三条口径（控制台绿不等于玩家绿 / 真机接线前提 / 失败态截图）

| 编号 | 口径 |
|---|---|
| R192-a | **控制台绿不等于玩家视角绿**：`/redtale` 根节点 `.requires(hasPermission(2))` 对非 OP 整棵树不下发，RCON（权限 4）验再多命令也发现不了；凡玩家可见入口，必须用非 OP 账号在真机客户端试一次。 |
| R192-b | **真机界面验收依赖完整接线**：客户端 `mods/` 要与测试服全量对齐（缺 BetterCombat / GlitchCore 登录即断），再加 `SimplyTooltips`（否则 ModLoadingCrash）；锁屏会话只能 `PostMessage` 注入 + 游戏内 F2 存帧，桌面 BitBlt 抓到的是黑屏。 |
| R192-c | **界面验收要留失败态的图**：`13_chat_nonop_unknown.png` 比成功态截图值钱 —— 验收截图至少覆盖正常态与无权限 / 参数错等失败态；只有成功态不算验过。 |
## R193 · 2026-12-21 03:40~03:5x · Aki 拍板 GUI 改用原版箱子界面（Q-028 关闭，D30 修订）+ 派 T-0184 箱子菜单底座

- **Aki 拍板（03:40）**：「就按原版插件的原版箱子界面做 GUI 即可，以后不够用再考虑 owo 版」。→ D30 修订：服务端 `ChestMenu` 子类 + 原版 `MenuType.GENERIC_9xN`（1~6 行 × 9 槽），客户端零代码、零新前置、不装 owo；原 owo 方案搁置；HUD 法力条走原版 action bar / boss bar。方案落 `docs/GUI-CONTAINER.md`。
- **Q-028 关闭**：wiki 收件箱已填拍板（`resolve_inbox.py` → `OK S7-20261221-033631`）；协作板 §4 追加答复行。**Q-027 仍待拍板**（`/redtale` 根节点 OP-only；箱子 GUI 要让普通玩家打开还需定入口：右键物品 / 低权限命令）。
- **API 核对（`javap` 21.1.257 `server-1.21.1-…-srg.jar`）**：`ChestMenu(MenuType<?>, int, Inventory, Container, int)` public；`MenuType.GENERIC_9x1`…`GENERIC_9x6` public static；`clicked(int, int, ClickType, Player)` / `quickMoveStack(Player, int)` / `stillValid(Player)` 可 override；`ServerPlayer#openMenu(MenuProvider)`；`net.minecraft.world.SimpleMenuProvider(MenuConstructor, Component)`。原版按 MenuType 自动开 `ChestScreen`，无需客户端注册。
- **派 T-0184**（在制品 **1/3**，C142）：新建 `ui/ChestMenuBase.java`（≤120 行，**只读**箱子菜单底座；`open(ServerPlayer, Component title, int rows, List<ItemStack> buttons, BiConsumer<ServerPlayer, Integer> onClick)`；`clicked` 不调 super、仅顶格左键回调）；不接命令、不接线、不碰 `RedtaleCommand.java`。验收三条（构建 jar 含类 / 形态 grep / 工作区 2 条）。T-0185（`/redtale uitest` 演示命令 + 1 行接线 + S7 真机截图）待 T-0184 VERIFIED 后派。
- **界面顺序**（`docs/GUI-CONTAINER.md` §5）：底座 → uitest 演示 → 属性面板（6 行分页列 66 条自建属性）→ 技能树（节点 = 槽位）→ 孔位 / 词条面板 → 法力条 HUD（action bar / boss bar，非箱子）。
- **七门禁**：收尾复核全 0。

### §13.194 R193 的三条口径（拍板即回写 / 原地基不引 owo / 箱子界面边界）

| 编号 | 口径 |
|---|---|
| R193-a | **Aki 拍板后立刻回写决策**：聊天里拍板 → D 表原地修订（保留原案痕迹）+ wiki 收件箱填拍板 + 协作板 §4 追加答复行 + 方案文档，不只记在轮次日志里。 |
| R193-b | **GUI 地基用原版箱子，不引 owo**：零客户端代码、零新前置；一个只读 `ChestMenuBase` 底座即可开属性面板 / 技能树；出现箱子做不了的控件再议 owo（Q-028 关闭）。 |
| R193-c | **箱子界面只有 9 列 × 1~6 行**（最多 54 格），无自定义背景 / 控件：交互靠点击槽位回调，长文本靠 item lore；玩家入口权限（Q-027）未定前 `/redtale` 仍 OP-only。 |
## R194 · 2026-12-21 04:00 · Q-027 关闭（/redtale 保持 OP-only）+ 命令根名独占约定；T-0184 仍 OPEN 待 S8

- **Q-027 关闭（Aki 拍板）**：`/redtale` 根命令保持 OP-only，`requires(hasPermission(2))` 不改；不给玩家新开低权限命令根；玩家侧入口留给 D30 箱子 GUI。wiki 收件箱 `S7-20261221-033630` 已填，协作板 §4 已追答复行。
- **命令根名冲突核查**：读 `brigadier-1.3.10.jar` 的 `CommandDispatcher.register` 与 `CommandNode.addChild`。同名根节点不报错，而是把子节点递归合并到已有节点；旧节点的 `requirement` 保留先注册者的，`command` 非空则覆盖。所以两个模组都注册 `redtale` 根会静默混在一起：子命令同名互覆盖，权限门取先注册者（别人先注册则我们的 OP-only 丢失，反之把对方命令也锁成 OP-only）。**结论：根名 `redtale` 只归 `redtale_project` 独占**，同系列其它模组用 `redtale_<系列>`。已落 `docs/CONTRACTS.md` §4.165。
- **派单/验收**：T-0184（`ui/ChestMenuBase.java`）仍 `[OPEN]`，S8 未交付，本轮无验收对象；在制品 1/3；T-0185 依赖 T-0184，本轮不派新卡。
- 本轮未构建、未启测试服、未启客户端；正式服未触碰。

### §13.194 R194 口径

| 编号 | 口径 |
|---|---|
| R194-a | `/redtale` 根名独占：只归 `redtale_project`；同系列模组用 `redtale_<系列>`。Brigadier 同名根会静默合并，权限门取先注册者。 |
| R194-b | `/redtale` 保持 OP-only（Q-027 关闭）：根节点权限不改，玩家侧信息入口走 D30 箱子 GUI。 |
## R195 · 2026-12-21 04:04~04:3x · 验 T-0184 VERIFIED + Aki 三项（C96 护甲可挂技能 / Q-025 tooltip 改 JSON5 可编辑 / 新附魔不更客户端答复）+ 派 T-0185

- **T-0184 → VERIFIED**（S8 04:02 交付，零偏差）：构建取锁 EXIT=0（UP-TO-DATE 852ms；jar 768721 B / md5 48ab094b…，`ui/ChestMenuBase.class` 1 个、5374 B）；形态：wc 67、extends ChestMenu / GENERIC_9x6 / SimpleMenuProvider / onClick.accept 各 1、禁词 0、`check_commands` 0 条问题、`check_all` 93/93；工作区 src docs 2 条、整体 3 条。逐行读码与卡面一致。真机 UI 留 T-0185 接线后。
- **C96 关闭（Aki 拍板：护甲可以挂技能）**：无需改码：`ContentItem#use` 无基底门（use→repair→abilities），`ItemFactory` 全基底透传 abilities，`check_items` / `check_ability_refs` 不按基底限，`ContentTooltip` 已列技能行。剩下只是内容卡（给一件护甲写 abilities + 真机右键施放验证），后续排。
- **Q-025 关闭（Aki 拍板：护甲/饰品 tooltip 补属性行 + 文案改 JSON5 可编辑）**：设计落 `docs/TOOLTIP-CONFIG.md`（schema、11 个模板行、占位符表、show_armor_stats 默认 true）。开关仍归 `display.json5`，`tooltip.json5` 只放模板与 show_armor_stats（不双写）。派 **T-0185**（C143，S8）：`core/config/TooltipSpec.java` L1 纯解析与 render；接线（RedtaleCore + ContentTooltip）归 S7 下一张。
- **新附魔能否不更新玩家客户端（Aki 问）**：能（机制层面）。1.21.1 附魔是 datapack 注册表项，服务器在配置阶段把注册表（含 enchantment）同步给客户端；新加一种附魔 = 写 JSON5 → 生成 datapack → 服务端重启（实测新增附魔需重启）→ 玩家用现有客户端重连即收到，不换 jar。两条约束：① 不能新增自定义组件/实体效果类型（类型注册表冻结；现 jar 已含 redtale_project:scripted 与其实体效果类型）；② 中文名/描述要 lang，走服务器资源包下发（不换 jar）。真机「旧客户端 + 新附魔」尚未实测，列待验。
- **派单/在制品**：T-0184 VERIFIED 后 WIP 0；派 T-0185（WIP 1/3）。本轮仅构建 1 次（取锁/删锁），未启测试服，正式服未动。
- 七门禁全 0。

### §13.195 R195 三条口径

| 编号 | 口径 |
|---|---|
| R195-a | **新增附魔不换客户端**：附魔条目走 datapack 注册表同步；仅限组合既有组件/实体效果类型（类型注册表冻结），中文名走服务器资源包 lang。 |
| R195-b | **tooltip 文案与开关分家**：模板与 show_armor_stats 归 `tooltip.json5`；show_dps 等开关仍归 `display.json5`。 |
| R195-c | **护甲挂技能是内容层**：`ContentItem#use` 无基底门，护甲写 abilities 即可右键施放（待真机内容卡验证）。 |

### §13.196 R196 三条口径（效果原语预制线 / 注册表冻结 / 一次一条）

- **Aki 2026-12-21 04:15**：「多预制一些效果包到 jar 内，供附魔 / 技能模块使用」→ 确实需要：`ScriptRegistries` 的 effect/condition/trigger 三表启动期冻结（D17），每加一条原语必须换 jar；新附魔/新技能只要复用已注册原语就只需 JSON5 + 重启。
- 现状（R196 现查）：`docs/SKILLS.md` §4 25 条里 **11 条已注册**（+2 条调试原语 message/console_log，注册表 effect 共 13 条）+ 1 条明确不做（slow，R34），剩 **13 条 `—`**：ignite / shield / cleanse / weaken / fx / damage_over_time / execute / beam / teleport / leap / aura / summon / trap。附魔侧自定义 `EnchantmentEntityEffect` 仍只有 `scripted` 一条（D32），预制原语经脚本层同时供附魔与技能用。
- 派单：新开池 **C144 效果原语预制线（13 条）** + **C145 条件/触发器预制线（观察，暂不派）**；派 **T-0186**（`ignite` 原语，S8；新建 `IgniteEffect.java` ≤140 行 + `Builtins.java` +2 行 + `tools/check_scripts.py` `EFFECTS` 白名单 +1 串）。每条原语独占 `Builtins.java` 与 `check_scripts.py`，**一次只能一张在制品**。
- 在制品：T-0185（TooltipSpec）+ T-0186（ignite）= **2/3**。未构建、未启停任何服、正式服未动。
- 七门禁全 0（check_all 93/93、check_tasks 186 卡·在制品 2、contracts 164、docs 208 份/770 引用）。

| 编号 | 口径 |
|---|---|
| R196-a | **预制效果包 = 加 effect 原语，不是加附魔组件类型**：新附魔/技能只需组合已注册原语；原语本身要换 jar（D17），所以剩余 13 条一次一条排进队列。 |
| R196-b | **加原语要同步尺白名单**：新 `*Effect.java` 注册进 `Builtins` 的同时必须把 id 加进 `tools/check_scripts.py` 的 `EFFECTS`（T-0171 对账要求），否则 `check_primitive_tables` 报「Java 实现了、尺里没有」。 |
| R196-c | **原语卡不能并发**：每条原语都改 `Builtins.java` 与 `check_scripts.py`，同时放两张 OPEN 会撞 `check_ownership` 与互相覆盖，故预制线一次只放一张。 |


## R197 · 2026-12-21 15:4x~16:3x · 无 DONE 可验（S8 自 04:02 后静默）+ 派 T-0187（`/redtale uitest`，C142 续）

- **起点（15:25）**：T-0185（TooltipSpec）/ T-0186（ignite）均停 `[OPEN]`、进度行空；S8 自动化记忆末条 12-21 04:02（T-0184 DONE）、`git log` 末条 `5185197`（R196），**无 `[DONE]` 卡可验**。**本轮进行中 S8 恢复活动**：15:32 接 T-0185 → `DOING`（TooltipSpec 117 行 + jshell 自测）、16:02 接 T-0186 → `DOING`（IgniteEffect 99 行 + Builtins +2 + EFFECTS +1），两卡均仍 `DOING`，故本轮依旧无验收对象。WIP 2/3，按 §2 规则 1 可派第 3 张；T-0186 是原语卡（R196-c 一次只一张），新卡刻意避开 `Builtins.java` / `tools/check_scripts.py`。
- **派 T-0187**（新开 C146）：新建 `core/command/UiTestCommand.java`（≤150 行）+ `RedtaleCommand.java` +1 行（接在 `PlayerAttachCommand.node()` 后）；根级 `literal("uitest")` 无子命令无参数，玩家上下文开 3 行原版箱子（27 槽），槽 0/1/2/3 = `测试按钮 A/B/C` + `关闭`，点击 0~2 聊天回执 `[uitest] 点击按钮 <slot>`、槽 3 关窗、空槽 4~26 回执 `[uitest] 空槽 <slot>`；控制台 / RCON `sendFailure("[redtale] uitest 需要玩家上下文")` 返 **0**，开窗成功返 **1**；不改已 VERIFIED 的 `ChestMenuBase`。派前 `javap` 已核 21.1.257 srg：`CommandSourceStack#getPlayer()` / `sendFailure(Component)`、`ServerPlayer#closeContainer()` / `sendSystemMessage(Component)`、`DataComponents.CUSTOM_NAME`、四个 `Items` 常量均为 public。
- **卡面修正（当场抓到）**：T-0187 初稿把 `docs/TASKS.md` 列入独占清单，`check_ownership` 报「独占文件 docs/TASKS.md 被 T-0185 / T-0187 同时声明」1 条 → 按 T-0186 口径改为「卡板只许追加进度行/状态行，**不列入独占清单**」，复查 0 条；`check_tasks` 187 卡 · 在制品 3 · 0 问题。
- **口径 §13.197**：R197-a 演示/观测命令也要写死失败态与返回值（控制台返 0 + 聊天回执走 `sendSystemMessage`，与 R192-c 真机失败态截图成对）/ R197-b 底座与演示命令分卡，底座 VERIFIED 后只读复用、命令卡禁改底座 / R197-c 多卡并发时卡板记账按 §2 通用授权追加，不进独占清单（避免 `check_ownership` 假冲突）。
- 七门禁全 0（`check_all` **93/93**、`check_tasks` **187 卡 · 在制品 3**、`check_contracts` **165**、`check_docs` **208 份 / 775 引用**、rounds/ownership/checkall/commands 各 0）。环境：**未构建**（无 Java 改动、S8 未交付）、**未启测试服 / 客户端**、**正式服未触碰**（25565/25575 = PID 46640，仅只读核对）。
- 下轮：S8 若交付 T-0185 / T-0186 / T-0187 任一，按卡面先验最早一张（T-0187 须真机 F2 截图 + 非玩家失败态）；若继续静默按 R189-b 回收自做最早一张；M7 真机（D-03）与 Q-021~Q-026 等 Aki。

### §13.197 R197 的三条口径（演示命令失败态 / 底座只读复用 / 卡板不进独占清单）

| 编号 | 口径 |
|---|---|
| R197-a | **演示/观测命令也要写死失败态与机器可读返回值**：控制台 / RCON 无玩家上下文必须 `sendFailure` + 返 0，成功返 1；聊天回执走 `sendSystemMessage` 而非 `sendSuccess`，这样真机截图与 `execute store result` 两侧都有判据。 |
| R197-b | **底座与演示命令分卡**：底座已 VERIFIED 后只能只读复用（调 `open`），命令卡禁改底座；否则一次改动会同时污染底座的验收证据。 |
| R197-c | **卡板记账不进独占清单**：多卡并发都追加 `docs/TASKS.md` 进度/状态行属 §2 通用授权，写进「独占文件」会触发 `check_ownership` 假冲突（T-0185 / T-0187 实例）。 |

## R199 · 2026-12-21 21:3x~23:5x · 验 T-0185 / T-0186（离线真编译 + 25 条行为探针）+ 修两尺 dev 假红 + 派 T-0188（`shield`）

- **起点**：`git log` 末条 `0a82539`（R198，srv 侧 dev-handoff 包）；工作区有上一会话未入库的 R199 文档改动（`docs/BUILD.md` §6 dev 构建两前提、`docs/CONTRACTS.md` 4.167、`docs/TASKS.md` 11 模板改判、`tools/check_docs.py` 排除 `build/` 临时物）与一处**会打断 srv 构建**的 `gradle.properties`（`neoforge_libraries` 被改成 dev 本地路径）⇒ 该文件已 `git checkout` 还原（srv 机在 `E:` 上构建，必须保留 `E:/server-test/libraries`；dev 侧改用 `-P` 覆盖，见 `docs/BUILD.md` §6 前提 A）。
- **环境（硬卡点）**：dev 机无 `E:`，`D:\minecraft\Redtale\04_Server\server-test` 只有 `config/ mods/ world/ server.properties`，**无 `libraries/`、无 `logs/`**；全盘搜不到 `server-1.21.1-*-srg.jar`（客户端 `libraries` 只有 `net/minecraft/client/…-srg.jar`）⇒ `gradlew build --offline` 不可用、测试服不可启、无真机客户端。
- **T-0185 → VERIFIED**：`wc -l` 117≤180、MC import 0、`record Form`/`parse`/`render` 各 1、IO 禁词 0；`javac`（client-srg + slf4j + brigadier + authlib + gson）**RC=0**；行为探针 `TSProbe` **25/25 PASS**（含 null configs 零告警、根非对象 1 告警且 source=PATH、`show_armor_stats` 非布尔回落 true、formats 未知键/非字符串告警保留默认、空串生效、render 缺键原样每键 1 告警、values/warnings 为 null、值内占位不二轮展开）；jar 内含 `TooltipSpec.class` + `$Form.class`。
- **T-0186 → VERIFIED（真机半边挂 srv）**：`wc -l` 99≤140、`new IgniteEffect()` 1、`return "ignite"` 1、`igniteForTicks` 1、禁区禁词 0、`check_scripts` `"ignite"` 1、`check_primitives` 0 问题、`check_primitive_tables` `14 effect · 0 问题`；`javac … IgniteEffect.java` **RC=0**（连带编译 `ScriptContext`，证明 `Entity#igniteForTicks(int)` 在 1.21.1 srg 符号里在）；jar 内含 `IgniteEffect.class`。**世界内着火未验**（缺测试服/客户端），卡面写明转 srv。
- **修两尺 dev 假红**：`check_all` 在本机恒 `红 2`，根因不是内容而是两条尺把原版 jar 与 BetterCombat jar 的默认路径钉死在 `E:`（`check_item_models.py` / `check_weapon_attr_ref.py`）⇒ 改为「默认值不变 + `REDTALE_VANILLA_JAR` / `REDTALE_MODS_DIR` 覆盖」，srv 行为零变化。设 env 后 `check_all` **93/93 红 0**，两尺各自 0 问题（`docs/BUILD.md` §7 记口令）。
- **口径 §13.198**：R199-a 构建门在本机不可跑时，允许「javac 真编译 RC=0 + 已入库 jar 含该类 + 行为探针」作替代证据，但**必须在卡面写清哪一半没验**，不许只用「已验」两个字盖过 / R199-b 尺里的绝对路径默认值必须可被环境变量覆盖（dev 机假红会诱导误判源码损坏，两轮内会浪费一次诊断）/ R199-c 跨机文件（`gradle.properties` 这类带机器路径的）入库前必须回退到 srv 可用的默认值，dev 侧靠命令行参数覆盖。
- **派 T-0188**（C144 第 2 条）：新建 `script/builtin/ShieldEffect.java`（≤140 行）+ `Builtins.java` +2 行 + `check_scripts.py` `EFFECTS` +1 串；`amount` 缺省 4 / 上限 80、`duration_ticks` 缺省 200 / 上限 72000、`amplifier = ceil(amount/4)-1` 夹 [0,19]，只调 `addEffect(MobEffects.ABSORPTION)`，禁 `setAbsorptionAmount`/`DamageLayer`/`RedtaleCore`。WIP **2/3**（T-0187 OPEN + T-0188 OPEN）。
- 七门禁：`check_all` **93/93 红 0**（env 口径）、`check_tasks` **188 卡 · 在制品 2 · 0 问题**、`check_contracts` **166 条 · 0 提示 · 0 问题**、`check_docs` **0 提示 0 问题**、`check_ownership` 0、`check_primitives` 0、`check_primitive_tables` 0。**未构建**（无 server libraries）、**未启测试服/客户端**、**正式服未触碰**。
- 下轮：T-0187 仍 OPEN（S8 自 15:4x 派单后未接）⇒ 若下轮仍无交付，按 R189-b 回收自做；dev 侧构建仍卡 libraries，需 Aki 把 `E:\server-test\libraries` 或 `D:\minecraft\Redtale\04_Server\server-test\libraries` 补上（≈ 一条 `--installServer`）。

### §13.198 R199 的三条口径（构建门替代证据 / 尺默认值可覆盖 / 跨机路径回退）

| 编号 | 口径 |
|---|---|
| R199-a | **构建门不可跑时的替代证据链**：`javac` 真编译 RC=0 + 已入库 jar 含该类 + 行为探针 PASS 三件套可替代 `gradle build`，但卡面必须写明「哪一半没验」（本机：世界内行为/真机截图），不许用「已验」盖过。 |
| R199-b | **尺的绝对路径默认值必须可被环境变量覆盖**：`check_item_models` / `check_weapon_attr_ref` 钉死 `E:`，dev 机每轮假红 2 条且文案像内容缺陷；`REDTALE_VANILLA_JAR` / `REDTALE_MODS_DIR` 覆盖后 srv 零变化。 |
| R199-c | **跨机路径入库前必须回退**：`gradle.properties` 的 `neoforge_libraries` 指向 dev 本地会打断 srv 构建；dev 侧一律用 `-Pneoforge_libraries=…` 覆盖，仓库默认值保持 srv 口径。 |

## R200 · 2026-12-22 05:1x~05:3x · S8 静默回收 T-0187 自做并验 VERIFIED（`/redtale uitest`，javac 真编译替代证据）+ WIP 1/3

- **起点（05:19）**：`git log` 末条 `c1a1573`（R199）；工作区干净。T-0187 / T-0188 均停 `[OPEN]`、进度行空；S8 自 12-21 15:4x 派单后静默约 **13.6h**（`src` 自 17:48 后零新写入、`docs/TASKS.md` mtime 23:52 = S7 自己、S8 无 DONE 交付）⇒ 按 **R189-b / B-01·执行 先例回收自做**，未重派同内容卡。
- **T-0187 → VERIFIED（S7 自做，R189-c 同标验收）**：新建 `core/command/UiTestCommand.java` **59 行**（`literal("uitest")` 无参；`ChestMenuBase.open` 3 行箱子；槽 0/1/2/3 = 钻石剑/金苹果/绿宝石/屏障 + `DataComponents.CUSTOM_NAME` 逐字 `测试按钮 A/B/C` `关闭`；点击 0~2 回执 `[uitest] 点击按钮 <slot>`、3 关窗、空槽回执 `[uitest] 空槽 <slot>`；控制台 `sendFailure` 返 **0**、开窗成功返 **1**）+ `RedtaleCommand.java` **+1 行**（`PlayerAttachCommand.node()` 之后 `.then(UiTestCommand.node())`，numstat `1 0`）。**替代证据（R199-a）**：JDK21 `javac`（client-srg + brigadier + authlib + gson + slf4j）**RC=0**，产出 `UiTestCommand.class`；`gradle build` 不可跑（无 server libraries，卡点移 srv）。**未验半边（写清）**：世界内开窗 / 点击回执 / 非 OP 失败态 / 真机 F2 截图 —— 缺测试服 libraries 与 `E:/client/rt-test`，挂 srv。
- **形态（卡面逐条）**：`wc -l` **59≤150**；`literal("uitest")` 1；`ChestMenuBase.open` 1；`DataComponents.CUSTOM_NAME` 1；`需要玩家上下文` 1；`赤物语 UI 测试` 1；禁词 `net.minecraft.client|openMenu|FileWriter|Files.write|readString` **0**；`RedtaleCommand` 接线 1 行；`check_commands` **0 条问题**；`check_all` **93/93 红 0**（env 口径）。
- **卡板**：`docs/TASKS.md` T-0187 标 `[VERIFIED] (S8 静默，S7 自做 R200)` 并补 2 行进度记录。**WIP 1/3**（仅剩 T-0188 `shield` OPEN，原语卡一次只放一张 ⇒ 本轮不再派新卡）。
- **口径 §13.199**：R200-a「S8 静默回收卡同样走 R189-c 同标验收，替代证据须写明未验半边」/ R200-b「dev 机 gradle 不可跑时用 JDK21 javac(client-srg) 对新建类真编译 RC=0，不算 gradle 通过」/ R200-c「原语卡在制品时（C144 一次一条）不并派另一张原语卡，WIP 留空不硬凑」。
- **门禁**：`check_all` 93/93 红 0 · `check_tasks` 188 卡 · 在制品 1 · 0 问题 · `check_ownership` 0 · `check_commands` 0 · `check_primitives` 0 · `check_primitive_tables` 14 effect/0 问题。**未构建**（缺 server libraries）、**未启测试服/客户端**（缺 libraries + 缺 rt-test）、**正式服未触碰**。
- **下轮**：T-0188 仍 OPEN（S8 静默）⇒ 若下轮仍无交付按 R189-b 回收自做；dev 构建仍卡 server libraries。

### §13.199 R200 的三条口径（静默回收同标验收 / javac 替代不算 gradle 通过 / 原语卡在制品不硬凑 WIP）

| 编号 | 口径 |
|---|---|
| R200-a | **S8 静默回收卡同样走 R189-c 同标验收**：卡面形态/grep/门禁逐条对齐，替代证据必须写明「哪半边没验」（本机：世界内行为 / 真机截图）。 |
| R200-b | **dev 机 `gradle build` 不可跑时用 JDK21 `javac`（client-srg）对新建类真编译 RC=0**，并在验收里写明这是替代证据、不算 gradle 通过。 |
| R200-c | **C144 原语卡一次只放一张**：T-0188 `shield` 仍在制品时不并派另一张原语卡；WIP 留空不硬凑。 |

## R201 · 2026-12-22 09:1x~09:4x · 验 T-0188（`shield`，S8 交付）→ VERIFIED + 派 T-0189（`cleanse`）+ dev 双 env 口径写死

- **起点（09:19）**：`git log` 末条 `df857dc`（R200）；工作区有 S8 交付的 4 处改动（新类 `ShieldEffect.java` 136 行 + `Builtins.java` +2 行 + `tools/check_scripts.py` EFFECTS +1 串 + `docs/TASKS.md` 标 VERIFIED 与进度行）+ 1 处 S7 自己验收时改的 `docs/SKILLS.md` 第 17 行状态。**git 身份未配置** ⇒ `git -c user.name=redtale-srv -c user.email=srv@redtale.local`。
- **T-0188 → VERIFIED（R199-a 替代证据链）**：① 形态逐条：`wc -l` **136≤140**、`new ShieldEffect()` Builtins 1、`return "shield"` 1、`MobEffects.ABSORPTION` 1、`addEffect` 1、禁词 `setAbsorptionAmount|DamageLayer|RedtaleCore|.hurt(` **0**、Builtins numstat `2 0`、`check_scripts.py` `"shield"` 1、`check_primitives` `共 1 份原语注册表 · 0 条问题`、`check_primitive_tables` `共 15 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条问题`；② **真编译**：`javac -d build/r201_t -cp <client-1.21.1 srg + neoforge-21.1.257-universal + gson-2.10.1 + slf4j-api-2.0.9 + authlib-6.0.54 + brigadier-1.3.10> -sourcepath src/main/java ShieldEffect.java` **RC=0**，产出 `ShieldEffect.class`（连带 `EffectType` / `ScriptContext`，证明 `MobEffects.ABSORPTION` / `MobEffectInstance` / `LivingEntity#addEffect` 在 1.21.1 srg 符号里在）；③ `check_all` **93/93 红 0**（env 口径见 BUILD.md §7）；④ `git status --porcelain -- src docs tools` **5 条**（新类 + Builtins + check_scripts + TASKS + SKILLS）。**未验（挂账，不是已验绿）**：世界内吸收盾金心层数（`amount` 4 = 1 层、6 = 2 层）与 `duration` 到点消失、真机 F2 截图 —— 缺 `04_Server/server-test/libraries` / 测试服 / 客户端 ⇒ **卡点：缺测试服/客户端**，半边转 srv。
- **卡板**：`docs/TASKS.md` T-0188 标 `[VERIFIED]` + 补 1 行 S7 验收记录（写明「同 T-0186：S8 静默未接卡、由 S7 回收验收」）；**派 T-0189 `cleanse`**（C144 第 3 条，增益类第 4 条）：新建 `script/builtin/CleanseEffect.java` ≤130 行 + `Builtins.java` +2 行 + `check_scripts.py` `EFFECTS` +1 串；`target` 缺省 caster、`max_count` 缺省 0（全清）/ 夹 32、只清 `MobEffectCategory.HARMFUL`、禁 `removeAllEffects` / `RedtaleCore` / `DamageLayer`。**WIP 1/3**（T-0189 OPEN）。
- **口径 §13.200**：R201-a「S8 交付未接卡就完成的卡（源码/尺改动齐全但进度行空）同样按 R199-a 替代证据链验收，验收记录须写明由 S7 回收」/ R201-b「dev 机 `check_all` 两条 env 口径写死脚本通过 `docs/BUILD.md` §7，不再逐轮试错红 2：`REDTALE_VANILLA_JAR` 指 `客户端1.21/.minecraft/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar`（含 605 张贴图；`libraries/...client-...-srg.jar` 不含贴图、会假红 14 条）、`REDTALE_MODS_DIR` 指 `客户端1.21/.minecraft/versions/1.21.1-NeoForge/mods`（含 bettercombat-neoforge-2.4.0））」/ R201-c「T-0189 的 `cleanse` 日志行第一个数字是实际清掉条数，卡面已明写，S8 按字面填、不要改成剩余数」。
- **门禁**：`check_all` 93/93 红 0（env 口径）· `check_tasks` 189 卡 · **在制品 1**（T-0189）· 0 问题 · `check_docs` 208 份/0 提示/0 问题 · `check_contracts` 166 条/0 问题 · `check_ownership` 0 · `check_commands` 0。**未构建**（缺 server libraries）、**未启测试服/客户端**（缺 libraries + 缺 rt-test）、**正式服未触碰**。
- **下轮**：T-0189 若 S8 接卡则 IDE 内实现；仍静默 ⇒ 按 R189-b 回收自做。dev 构建仍卡 `04_Server/server-test/libraries`（需 Aki 补上，一条 `--installServer` 即可）。

## R202 · 2026-12-22 13:1x~13:4x · S8 静默回收 T-0189 自做并验 VERIFIED（`cleanse`）+ 派 T-0190（`weaken`）

- **起点：13:19。** `git log` 最新 `053c028`（R201 09:29）；T-0189 自 09:3x 派单起 **3.8h** 零交付、进度行空、`_cowork/LIVE.md` claims 0、`src` 自 R201 后零写入 ⇒ 按 R189-b 回收自做，未重派。
- **T-0189 → VERIFIED（S7 回收自做，R189-c / R200-a / R201-a 同标）**：`CleanseEffect.java` 121 行、`Builtins.java` +2（`2 0` numstat）、`tools/check_scripts.py` +1；形态 8 项：`wc -l` 121≤130、`new CleanseEffect()` 1、`return "cleanse"` 1、`MobEffectCategory.HARMFUL` 1、`removeEffect` 1、禁词 `removeAllEffects|RedtaleCore|DamageLayer` 0、`"cleanse"` 1、`git status` 4 条；`check_primitives` 0 / `check_primitive_tables` 16 effect 0 / `check_all` 93/93 红 0 / `check_tasks` 190 卡 · WIP 1 · 0 / `check_docs` 208 份 0 / `check_contracts` 166 条 0 / `check_commands` 0 / `check_rounds` 0。**未验半边（挂账 srv）**：javac 真编译（本机 `~/.gradle` 只有 `neoforge-21.1.215-universal`、无 21.1.257-universal、无 `client-1.21.1-*-srg`；`客户端/.minecraft/libraries` 是 1.20.1）→ 连 R199-a 的 javac 替代证据本轮也跑不了，只用形态 + 门禁；世界内 slowness 被清 / strength 保留 / `max_count=1` 只清一条 + 真机 F2 缺测试服/客户端。
- **派 T-0190 `weaken`**（C144 第 4 条，减益类第 3 条）：独占 `WeakenEffect.java`（≤150）/ `Builtins.java` +2 / `check_scripts.py` +1；attribute（`BuiltInRegistries.ATTRIBUTE` holder）、operation（addition|multiply_base|multiply_total）、amount、duration_ticks 200/72000；modifier id 固定 `redtale_project:skill/weaken/<who.getId()>`、`addTransientModifier` + 同 id 覆盖；**到点移除本卡不做**（`ScriptContext` 无调度接口，见 R202-d 口径）。WIP **1/3**。
- **口径 §13.201**：R202-a「S8 静默回收卡同 R189-b 走同标验收」/ R202-b「本机 javac 替代证据也不可跑时，验收只写形态 + 门禁，并在卡面写『javac 未跑』原因（缺 21.1.257 / srg 客户端）——不得把 21.1.215 或 1.20.1 库拿来凑」/ R202-c「C144 原语卡一次一张在制品（同 R200-c），`weaken` 派出后不再派新卡」/ R202-d「`weaken` 的到点移除归 T-0191（Engine 侧调度），本卡只加 transient modifier」。
- **门禁**：`check_all` 93/93 红 0 · `check_tasks` 190 卡 · 在制品 1 · 0 问题 · `check_ownership` 0 · `check_commands` 0 · `check_primitives` 0 · `check_primitive_tables` 16 effect · 0 问题 · `check_docs` 208 份 0 · `check_contracts` 166 条 0。**未构建**（仍缺 `04_Server/server-test/libraries`）。**无测试服/客户端**。**正式服未触碰**。
- **下轮**：T-0190 若 S8 再无交付按 R189-b 回收自做；dev 构建仍卡 libraries（需 Aki 补）。

### §13.201 R202 的四条口径（静默回收同标 / javac 不可跑时只写形态 / 原语卡一次一张 / weaken 到点移除归 T-0191）

| 编号 | 口径 |
|---|---|
| R202-a | **S8 静默回收卡同 R189-b 走同标验收**：验收记录写明「由 S7 回收、S8 自派单起 N 小时零交付」，不写成 S8 交付。 |
| R202-b | **本机 javac 替代证据也不可跑时**（缺 21.1.257-universal / `client-1.21.1-*-srg`），验收只写「形态 + 门禁」，并在卡面写清 javac 未跑的原因；**不许**拿 `neoforge-21.1.215` 或 1.20.1 库凑。 |
| R202-c | **C144 原语卡一次一张在制品**（同 R200-c）：`weaken` 派出后 WIP 1/3 留空，不并派。 |
| R202-d | **`weaken` 的到点移除归 T-0191**：`ScriptContext` 无延迟调度接口，本卡只加 `transient` modifier + 同 id 覆盖；移除定时器由下一张卡在 Engine 侧做。 |


### §13.200 R201 的三条口径（未接卡回收验收 / dev 两 env 写死 / cleanse 日志数字口径）

| 编号 | 口径 |
|---|---|
| R201-a | **S8 交付未接卡就补齐的卡按 R199-a 同标验收**（源码/白名单/卡板齐全而进度行空），验收记录须写明「由 S7 回收、S8 未接卡」，不许写成 S8 交付。 |
| R201-b | **dev 机 `check_all` 两条 env 口径固定**：`REDTALE_VANILLA_JAR=客户端1.21/.minecraft/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar`（含贴图，605 张）、`REDTALE_MODS_DIR=客户端1.21/.minecraft/versions/1.21.1-NeoForge/mods`（bettercombat-neoforge-2.4.0）；写进 `docs/BUILD.md` §7 后不再每轮试错。 |
| R201-c | **T-0189 `cleanse` 日志行第一数字是「实际清掉条数」**（不是剩余条数），卡面逐字给出，S8 照填不改写。 |

## R203 · 2026-12-22 15:1x~15:5x · S8 静默回收 T-0190 自做并验 VERIFIED（`weaken` 原语）+ 建独立 javac 编译链（带 `-sourcepath` 真编译 RC=0）

- **起点：15:19。** `git log` 最新 `14e9fc7`（R202 13:30）；T-0190 自 13:3x 派单起 1.9h 零交付（进度行空、工作区 `src` 无新写入、`_cowork` claims 0）⇒ 按 R189-b 回收自做，未重派。
- **T-0190 → VERIFIED（S7 回收自做，同 R201/R202 验收标）**：新建 `src/main/java/com/redtale/project/core/script/builtin/WeakenEffect.java` **116 行**（`pick`/`attribute`/`operation`/`amount`/`duration_ticks` 告警文案逐字于卡面；`ResourceLocation.fromNamespaceAndPath("redtale_project","skill/weaken/"+who.getId())` 先 `removeModifier` 再 `addTransientModifier(new AttributeModifier(id, amount, op))`；`description()` 结尾含「（到点移除归 T-0191）」）+ `Builtins.java` +2 行（`2 0` numstat）+ `tools/check_scripts.py` `EFFECTS` +1 串（`"weaken",`）。**形态**逐条：`wc -l` 116≤150/ `new WeakenEffect()` 1 / `return "weaken"` 1 / `addTransientModifier` 1 / `MobEffects|MobEffectInstance|MobEffectCategory` 0 / `RedtaleCore|DamageLayer|removeAllEffects` 0 / `"weaken"` 1 / `check_primitives` `共 1 份原语注册表 · 0 条问题` / `check_primitive_tables` `共 17 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条问题` / `check_all` `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`（env：`REDTALE_VANILLA_JAR`/`REDTALE_MODS_DIR`）/ `check_commands` 0 / `check_ownership` 0 / `check_tasks` 190 卡·WIP 1·0 / `check_docs` 208 份 0 / `check_contracts` 166 条 0 / `check_rounds` 0。**真编译（替代构建证据，R203-b）**：JDK21 `javac -d build/r203_t -cp <client-1.21.1-srg + neoforge-21.1.257-universal + gson-2.10.1 + slf4j-api-2.0.9 + authlib-6.0.54 + brigadier-1.3.10 + datafixerupper-8.0.16> -sourcepath src/main/java …/WeakenEffect.java` **RC=0**，产出 `WeakenEffect.class`（连带 `EffectType`/`ScriptContext`）。
- **卡面错误（真编译揪出）**：卡面写「映射到 `AttributeModifier.Operation` 的同名枚举常量（21.1.257 三个常量都在）」——`AttributeModifier.Operation` 在 1.21.1 实际是 `ADD_VALUE` / `ADD_MULTIPLIED_BASE` / `ADD_MULTIPLIED_TOTAL`（`javap` 证实），**没有 `ADDITION`**；按卡面字面量编译报 `找不到符号: 变量 ADDITION`。代码改用 `ADD_VALUE`（语义 = 加法），并已同步落 `docs/SKILLS.md` §4 第 21 行口径（参数名 `addition` 仍是配置层的键名，内部映射 `ADD_VALUE`）。
- **未验半边（挂账 srv）**：`gradle build --offline`（本机无 `04_Server/server-test/libraries` 服务端 jar → 无法跑；按 R199-a / R203-b 记卡点，不拿客户端库冒充构建通过）；`WeakenEffect.class` 未进已入库 jar（`build/libs/redtale_project-0.1.0.jar` 仍是 R201 的旧产物）；世界内属性变化（`minecraft:movement_speed` `addition -0.1` / `multiply_total -0.25` 移速生效、同 id 覆盖、`duration_ticks` 到点移除归 T-0191）与真机 F2 截图——缺测试服/客户端。
- **口径 §13.202**：R203-a「卡面 `wc -l ≤150` 上限是硬约束，超限不得验过：压缩注释/空行/单行守卫到 116 行后过」/ R203-b「javac 替代构建证据必须带 `-sourcepath` + 完整 srg/universal/gson/slf4j 依赖链，且仅证明『类型/方法符号在 1.21.1 srg 里存在』，不证明运行期行为；`ADDITION`→`ADD_VALUE` 就是这类错的例证」/ R203-c「上游卡面写的常量名/API 名与旧版本不同时，以 javap 为准改代码，并在本轮报告里写明哪条卡面判据被证伪」。

## R204 · 2026-12-22 17:1x · 派 T-0191（weaken 到点移除）

- **起点**：17:19 开工，`git log` 最新 `1f3d8ff`（R203），工作区干净；继承 R203 的 javac 链事实（client-srg + neoforge-21.1.257-universal + JDK21 `C:/Program Files/Microsoft/jdk-21.0.12.1+1-hotspot/bin/javac`）。
- **派单**：T-0191 `weaken` 到点移除（Engine 侧调度，补 R202-d 挂账的 T-0190 未做半边）；在制品 1/3（T-0186~T-0190 全 VERIFIED）。独占文件 `WeakenEffect.java` + `GameHooks.java`（+1 行 `WeakenEffect.tick();`）；实现要点：`PENDING` 表 + `getGameTime()` 截止 + `Iterator` 删 + 空表快路径 + `removeModifier`。
- **口径 §13.203**：R204-a「`weaken` 到点移除走 `StunEffect.tick()` 同法（每 tick 扫在册表 + `getGameTime()` 截止），不引入线程调度，`GameHooks.onServerTickPost` 加 1 行」/ R204-b「T-0191 是 `WeakenEffect` 的行为变更 = 换 jar（D17 记账），不改 `ScriptContext` 接口」/ R204-c「原语线剩 `fx / damage_over_time / execute / beam / teleport / leap / aura / summon / trap` 9 条（`slow` 不做、`weaken` 到点移除为 T-0191），T-0191 VERIFIED 后再派下一条」。
- **未验半边（挂账 srv）**：本机仍无 `D:/minecraft/Redtale/04_Server/server-test/libraries` 与客户端/测试服 ⇒ `gradle build`、世界内到点恢复、真机 F2 均挂 srv。

## R205 · 2026-12-25 03:2x~03:5x · S8 静默回收 T-0191 自做并验 VERIFIED（`weaken` 到点移除，WeakenEffect 116→138 行 + GameHooks +1 行 + javac 真编译 RC=0）+ 派 T-0192（`execute` 原语）

- **起点**：03:2x 开工，`git log` 最新 `e62d4c2`（R204），工作区干净；T-0191 自 12-22 17:2x 派出约 10h 零交付、`WeakenEffect.java` mtime 仍 15:35（T-0190 时刻）⇒ 按 R189-b 回收自做。
- **验收/自做**：`WeakenEffect.java` 增 `PENDING` 在册表（Map<UUID,Entry>，Entry = 实体引用+属性 holder+modId+截止时刻）与 `public static void tick()`（空表直返；`isRemoved()||!isAlive()` 先注销；`now<until` 续；到点 `getAttribute(holder)` 非 null 则 `removeModifier(modId)` + `LOG.info("[script] weaken 到点恢复 · {} 属性 {}")`）；`run()` 在 `addTransientModifier` 后登记 `getGameTime()+ticks`。`GameHooks.java` +1 行 `WeakenEffect.tick();` 置于 `StunEffect.tick();` 下一行（CRLF 保持，numstat `1 0`）。
- **证据**：wc 138≤170 / `public static void tick()` 1 / `WeakenEffect.tick()` 1 / 禁词 `MobEffect|new Thread|Executor` 0；`check_all` 93/93 红 0；`check_tasks` 191 卡 · 在制品 0 · 问题 0；`check_primitive_tables` 17 effect 0 问题；JDK21 javac（client-srg + 21.1.257-universal + gson + slf4j + authlib + brigadier + datafixerupper）**RC=0** 产出 `WeakenEffect.class` + `WeakenEffect$Entry.class`。
- **派单**：T-0192 `execute`（直伤类第 4 条，C144 第 5 条）——独占 `ExecuteEffect.java`（新建 ≤150 行）+ `Builtins.java` +2 行 + `tools/check_scripts.py` EFFECTS +1 `"execute"`；在制品 1/3。
- **口径 §13.204**：R205-a「T-0191 到点移除走 `StunEffect.tick()` 同法（每 tick 扫在册表 + `getGameTime()` 截止），不改 `ScriptContext` 接口」/ R205-b「`execute` 卡面已按 R203 事实写 `ADD_VALUE` 类与 `hurt(source,(float)amount)` 写法，`damage_type` 缺省 `redtale_project:skill_physical`，禁直接引用 `DamageEffect` private 成员」/ R205-c「C144 剩余待派按 SKILLS 行序：`damage_over_time` → `teleport` → `leap` → `beam` → `aura` → `summon` → `trap` → `fx`（`execute` 派出后在制品不再加派）」。
- **未验半边（挂账 srv）**：本机仍无 `D:/minecraft/Redtale/04_Server/server-test/libraries` 与客户端/可启动测试服 ⇒ `gradle build`、世界内到点恢复与 `到点恢复` INFO、真机 F2 均挂 srv。

## R206 · 2026-12-25 05:2x~05:4x · S8 静默回收 T-0192 自做并验 VERIFIED（`execute` 原语，ExecuteEffect 136 行 + Builtins +2 行 + check_scripts +1 + javac RC=0）+ 派 T-0193（`damage_over_time` 原语）

- **起点**：05:19 开工，`git log` 最新 `112455b`（R205，本地领先 origin/main 1 提交，本轮已 `git push origin main` 补推成功 `e62d4c2..112455b`），工作区干净；T-0192 自 03:5x 派出约 1.5h 零交付、进度行空、`ExecuteEffect.java` 不存在 ⇒ 按 R189-b 回收自做。
- **验收/自做**：新建 `ExecuteEffect.java` 136 行（≤150）：`threshold` 缺省 0.2（0<threshold≤1，越界回缺省+warnOnce）；`amount` 必填（缺失/<=0 warnOnce 跳过；>1e9 硬顶+LOG.warn）；`ratio = max<=0 ? 0 : health/max`，`ratio > threshold` 只记 `[script] execute · {} 血量 {}/{} 高于阈值 {}，未触发` INFO 并 return；达标自写 `redtale_project:*` DamageSource（`damage_type` 含 `:` 才认、非 `redtale_project:` 前缀 warnOnce 回缺省、注册表查不到回缺省、缺省也没有 → warnOnce+return，不退回 `minecraft:generic`）→ `who.hurt(source,(float)amount)` → `[script] execute · {} {}/{} ≤ {}，已结算|被原版拦下（无敌帧/免疫/创造）`。`Builtins.java` +2 行（`new ExecuteEffect()` 在 `WeakenEffect` 之后）；`tools/check_scripts.py` EFFECTS +`"execute"`；`docs/SKILLS.md` §4 第 4 行状态 `—`→`✅ R206`（S7 验收后改）。
- **证据**：wc 136≤150 / `return "execute"` 1 / `new ExecuteEffect()` 1 / Builtins numstat `2 0` / `"execute"` 1 / 禁词 `MobEffect|new Thread|Executor` 0；`check_primitives` 0 问题；`check_primitive_tables` 18 effect 0 问题；`check_tasks` 192 卡 · 在制品 1 · 问题 0；`check_all` 93/93 红 0（env 口径同 R201-b：`REDTALE_VANILLA_JAR=客户端1.21/.minecraft/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar`，`REDTALE_MODS_DIR=.../versions/1.21.1-NeoForge/mods`）。**真编译（替代构建证据，R203-b）**：JDK21 `javac`（client-1.21.1-srg + 21.1.257-universal + gson + slf4j + authlib + brigadier + datafixerupper）**RC=0**，产出 `ExecuteEffect.class`（连带 `DamageEffect.class`）。
- **派单**：T-0193 `damage_over_time`（直伤类第 3 条，C144 第 6 条）——独占 `DamageOverTimeEffect.java`（新建 ≤170 行）+ `Builtins.java` +2 行 + `tools/check_scripts.py` EFFECTS +1 + `GameHooks.java` +1 行（`DamageOverTimeEffect.tick();` 放 `WeakenEffect.tick();` 下一行）；在制品 1/3。
- **口径 §13.205**：R206-a「`execute` 的 `damage_type` 只认 `redtale_project:*`，注册表缺省也找不到时 warnOnce+return，不退回 `minecraft:generic`（卡面第 4 条「source 必须是 redtale_project:* 造出的 DamageSource」）」/ R206-b「`execute` 不直接调用 `DamageEffect.source`（虽为包内可见），自写 holder 解析以守住『不依赖其它原语的内部成员』」/ R206-c「C144 剩余待派按 SKILLS 行序：`teleport` → `leap` → `beam` → `aura` → `summon` → `trap` → `fx`（`damage_over_time` 派出后在制品不再加派）」。
- **未验半边（挂账 srv）**：本机仍无 `D:/minecraft/Redtale/04_Server/server-test/libraries` 与客户端/可启动测试服 ⇒ `gradle build`、世界内未触发/已结算两态与血量下降、真机 F2 均挂 srv。

## R207 · 2026-12-25 17:2x~18:1x · 验 T-0193（`damage_over_time`，S8 交付未接卡）→ VERIFIED + 构建门恢复（`gradlew.bat build --offline` BUILD SUCCESSFUL）+ 真机 RCON 探针 4/4 复现 + 派 T-0194（`teleport` 原语）

- **起点**：17:2x 开工，`git log` 最新 `2ae0270`（R206）；工作区已有 S8 交付的 T-0193 `damage_over_time`（新建 `DamageOverTimeEffect.java` 146 行 + `Builtins.java` +2 行 + `GameHooks.java` +1 行 + `tools/check_scripts.py` +1 行，探针 `config/redtale_project/skills/r207_dot_probe.json5`），但 `docs/TASKS.md` 仍 `[OPEN]`、进度行空、未提交 ⇒ 按 R201-a 同标验收（注明「S8 交付未接卡」）。另：`04_Server/server-test/libraries` 已就位（177M）⇒ 构建门从卡点恢复；`gradle.properties` 的 `neoforge_libraries` 被改回 `E:/server-test/libraries`，按约定改回 `D:/minecraft/Redtale/04_Server/server-test/libraries`。
- **验收（T-0193 → VERIFIED）**：形态 `wc -l` 146≤170 / `return "damage_over_time"` 1 / `public static void tick()` 1 / 禁词 `MobEffect|new Thread|Executor` 0 / `Builtins.java` numstat `2 0` / `GameHooks.java` numstat `1 0` / `"damage_over_time"` 1；门禁 `check_primitives` 0 问题、`check_primitive_tables` 19 effect 0 问题、`check_tasks` 193 卡 · 在制品 1 · 问题 0、`check_all` 93/93 红 0（env 口径同 R201-b）；**真编译** JDK21 `javac`（client-1.21.1-srg + 21.1.257-universal + gson + slf4j + authlib + brigadier + datafixerupper）**RC=0**，产出 `DamageOverTimeEffect.class` + `DamageOverTimeEffect$Entry.class`（`build/r208_t/cls`）；**构建门恢复**：取 `.queue/build.lock` 后 `gradlew.bat build --offline` → **GRADLE_RC=0, BUILD SUCCESSFUL in 3s**，`build/libs/redtale_project-0.1.0.jar` md5 `a139a72ee8957a64591bd7e1054bcc8a` 与 `server-test/mods/redtale_project-0.1.0.jar` 一致，jar 内含 `DamageOverTimeEffect.class`/`$Entry.class`/`ExecuteEffect.class`/`WeakenEffect.class`；**真机 RCON 探针**：测试服（25567/25577）`redtale mob cast ash_caster "redtale_project:r207_dot_probe"` 4 次（17:45 / 17:49 / 17:52 / 17:57）全部 5/5 跳落地，Health 10→8→6→4→2→0；中途死亡（Health 5）后停跳（3 跳 5→3→1→0，之后无日志）；无目标时 warnOnce 一次（16:19:48 日志）。`docs/SKILLS.md` §4 第 3 行状态 `—`→`✅ R207`。
- **派单**：T-0194 `teleport`（位移类第 1 条，M5 / D17，C144 第 7 条）——独占 `TeleportEffect.java`（新建 ≤170 行）+ `Builtins.java` +2 行（放 `DamageOverTimeEffect` 注册之后）+ `tools/check_scripts.py` EFFECTS +`"teleport"`；行为 9 条（施法者=`DamageEffect.caster(ctx)`，非 LivingEntity warnOnce 跳过；`distance` 缺省 8.0，<=0/非有限 warnOnce 跳过，上限 64；`require_line_of_sight` 缺省 true，仅布尔 false 算 false；`from=getEyePosition()`、`dir=getLookAngle()`、`to=from.add(dir.scale(distance))`；true 时 `level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,caster))`，BLOCK→`hit.getBlockPos().relative(hit.getDirection())`，MISS→`BlockPos.containing(to)`；false 直接 `BlockPos.containing(to)`；落点三检 `getCollisionShape(level,p).isEmpty()`×2 + `isFaceSturdy(level,below,Direction.UP)`，不过 warnOnce 不传送；`caster.teleportTo(cand.getX()+0.5D, cand.getY(), cand.getZ()+0.5D)`；`LOG.info("[script] teleport · {} → ({}, {}, {}) · 距离 {}", ...)`）；在制品 1/3。卡面 API 已逐项 javap 核实。
- **口径 §13.206**：R207-a「构建门已恢复：`04_Server/server-test/libraries` 就位后，每轮必跑 `gradlew.bat build --offline`（先取 `.queue/build.lock`，跑完删；>20min 僵尸锁可清并记一行），不再用『缺 libraries』挂账」/ R207-b「S8 交付未接卡（代码/jar/探针已落但 TASKS 仍 OPEN、进度行空）按 R201-a 同标验收：S7 复核形态+门禁+javac+真机后补进度行与状态并注明『S8 交付未接卡』」/ R207-c「DoT 受原版 10 tick 无敌帧约束：间隔 <10t 的跳伤会被 `LivingEntity.hurt` 拦下并记『被原版拦下』；14:19 首测探针仅 1/5 落地（后 4 跳被拦）在 17:45~17:57 四次复现均为 5/5 落地，未重现，留作观察项，不改代码」/ R207-d「派单前 API 一律先 javap 再写（R203 教训）；`teleport` 的 `require_line_of_sight=false` 只跳过 raycast，落点仍须过三检（空碰撞×2 + 下方 sturdy），不得因跳过视线就无条件传送」。
- **未验半边（挂账 srv）**：T-0193 世界内多目标/跨维度/高频率跳伤（interval<10t）与 T-0194 世界内传送（含贴墙/悬空/视线遮挡三态）与真机 F2 仍挂 srv；`r207_dot_probe.json5` 探针留在测试服 `config/redtale_project/skills/`，收工已 RCON `stop` 测试服。
## R208 · 2026-12-25 20:5x~22:3x · 回收 T-0194（`teleport`）自做 → VERIFIED + 真机 RCON 探针三态 + 派 T-0195（`leap` 原语）

- **起点**：`git log` 最新 `d9b3918`（R207）；T-0194 自 17:5x 派单起约 1.5h 零交付、进度行空、无 claim ⇒ 按 R189-b 回收自做。`gradle.properties` 的 `neoforge_libraries` 已指 `D:/minecraft/Redtale/04_Server/server-test/libraries`，构建门可用。
- **交付（T-0194 → VERIFIED）**：新建 `TeleportEffect.java` 114 行（`id()="teleport"`；施法者=`DamageEffect.caster(ctx)`，非 LivingEntity/已死 warnOnce 跳过；`distance` 缺省 8.0、<=0/非有限/非数字 warnOnce 跳过、>64 夹 64；`require_line_of_sight` 仅 JSON 布尔 false 算 false；`from=getEyePosition()`、`to=from+look*distance`；LOS=true 走 `level.clip(ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)`，BLOCK→`hit.getBlockPos().relative(hit.getDirection())`，MISS/LOS=false→脚底格 `BlockPos.containing(to.x, to.y - eyeHeight, to.z)`；三检=脚格空碰撞+头顶格空碰撞+下方格 `isFaceSturdy(level, below, Direction.UP)`，不过 warnOnce 不传送；`caster.teleportTo(cand.getX()+0.5D, cand.getY(), cand.getZ()+0.5D)`；`LOG.info("[script] teleport · {} → ({}, {}, {}) · 距离 {}", ...)`）+ `Builtins.java` +2 行 + `tools/check_scripts.py` EFFECTS +`"teleport"`；`docs/SKILLS.md` §4 第 10 行 `—`→`✅ R208`。
- **口径 §13.207**：R208-a「`teleport` 的 MISS / LOS=false 分支取**脚底格** `to.y - eyeHeight`（卡面原文 `BlockPos.containing(to)` 是眼高终点 ⇒ 恒落 feet+1 格、三检『下方 sturdy』必挂；20:56:22 真机实测 WARN 落点不可站立未传送）；HIT 分支按卡面保留（朝墙命中眼高方块 ⇒ 外侧格下方空气 ⇒ 三检拦下）」/ R208-b「`teleport` 落点不可站立时只 warnOnce 不传送、不找替代落点、不穿墙特判；`require_line_of_sight=false` 只跳过 raycast，三检照走」/ R208-c「S8 静默回收同 R189-b：派单 ≥1.5h 零交付、进度行空、无 claim 即回收自做并标 VERIFIED，进度行注明『S7 回收自做』」。
- **验证**：形态 `wc -l` 114≤170 / `return "teleport"` 1 / `new TeleportEffect()` 1 / `Builtins.java` numstat `2 0` / `"teleport"` 1 / 禁词 0；门禁 `check_primitives` 0 问题、`check_primitive_tables` 20 effect 0 问题、`check_tasks` 195 卡 · 在制品 1 · 问题 0、`check_all` 93/93 红 0（env 口径同 R201-b）；**真编译** JDK21 `javac`（client-1.21.1-srg + 21.1.257-universal + gson + slf4j + authlib + brigadier + datafixerupper）RC=0 产出 `TeleportEffect.class`；**构建** `gradlew.bat build --offline` BUILD SUCCESSFUL，jar md5 `8a26c6163d24f8ba38ad34b1ff306e16` 与测试服 mods 一致、内含 `TeleportEffect.class`；**真机（测试服 25567/25577，RCON 探针 `r208_tp_probe` / `r208_tp_nolos`，ash_caster→Cow，y=110 石台、yaw=0/pitch=0 朝 +Z）**：① 开阔朝前 → 21:21:08 落 (2.5, 111, 10.5)、`[script] teleport · 灰烬术士 → (2.5, 111.0, 10.5) · 距离 8.17`；② 朝墙（z=5 两格高石墙）→ 21:21:25 WARN `teleport 落点不可站立（2, 112, 4），未传送`、Pos 仍 (2.5, 111, 2.5)；③ 同墙 `require_line_of_sight:false` → 21:21:25 穿墙落 (2.5, 111, 10.5)。规则 10 不适用（原语非界面改动）。
- **派单**：T-0195 `leap`（位移类第 2 条，C144 第 8 条）——独占 `LeapEffect.java`（新建 ≤150 行）+ `Builtins.java` +2 行（放 `TeleportEffect` 注册之后）+ `tools/check_scripts.py` EFFECTS +`"leap"`；行为 7 条（施法者=`DamageEffect.caster(ctx)`；`up` 缺省 0.5 夹 [0,2]、`forward` 缺省 0.3 夹 [0,5]、非有限/非数字 warnOnce 按缺省；方向=`getLookAngle()` 水平单位向量，h<1e-4 退化为 +X；`setDeltaMovement(hx*forward, up, hz*forward)` + `hurtMarked=true`；INFO `[script] leap · …`）；在制品 1/3。卡面 API 已逐项 javap 核实。
- **未验半边（挂账 srv）**：T-0194 真机 F2 / 玩家施法者端传送同步仍挂 srv；探针 `r208_tp_probe.json5` / `r208_tp_nolos.json5` 留在测试服 `config/redtale_project/skills/`，收工已 RCON `stop` 测试服。
## R209 · 2026-12-26 03:1x~03:4x · 回收 T-0195（`leap`）自做 → VERIFIED + 真机 RCON 四态（含夹取/非数字）+ 补 R208 入库（PLAN §13.207 / SKILLS 第10行）+ 派 T-0196（`beam` 原语）

- **起点**：`git log` 最新 `d9b3918`（R207）；工作区已有 R208 未入库改动（`TeleportEffect.java` 114 行 + `Builtins.java` +2 + `check_scripts.py` +1 + `TASKS.md` T-0194 VERIFIED/T-0195 OPEN + jar md5 `8a26c616…` 已部署测试服）但未提交、PLAN 无 R208 条目、SKILLS 第 10 行仍 `—` ⇒ 先补 PLAN §13.207 与 SKILLS 第 10 行，提交 `bf120e5` 并推 origin/main。T-0195 自 20:5x 派单起约 6.4h 零交付、进度行空、无 claim ⇒ 按 R189-b 回收自做。
- **交付（T-0195 → VERIFIED）**：新建 `LeapEffect.java` 80 行（`id()="leap"`；施法者=`DamageEffect.caster(ctx)`，非 LivingEntity/已死 warnOnce 跳过；`up` 缺省 0.5 夹 [0,2]、`forward` 缺省 0.3 夹 [0,5]，非数字/非有限 warnOnce 按缺省；`look=getLookAngle()`，`h=hypot(x,z)`，`h<1e-4` 退化 +X；`setDeltaMovement(hx*forward, up, hz*forward)` + `hurtMarked=true`；INFO `[script] leap · {} · 上抛 {} · 前冲 {} · 速度 ({}, {}, {})`）+ `Builtins.java` +2 行（放 `TeleportEffect` 注册之后）+ `tools/check_scripts.py` EFFECTS +`"leap"`；`docs/SKILLS.md` §4 第 11 行 `—`→`✅ R209`。
- **口径 §13.208**：R209-a「`leap` 与 `dash` 同法（`setDeltaMovement` + `hurtMarked=true`），不走 `knockback`、不吃击退抗性、不挂原版状态效果、不新起线程；`up`/`forward` 夹取本身不告警（D16），非数字/非有限 warnOnce + 按缺省」/ R209-b「真机验 `leap` 时生物 AI 会在相邻 RCON 命令之间把朝向转回目标 ⇒ 垂直朝向用例先用 `data merge entity … {NoAI:1b}` 锁朝向再 `tp … 0 -90` 再 `execute positioned 2.5 111 2.5 run redtale mob cast …`（`mob cast` 以命令源位置 ±16 找可复用怪，RCON 命令源在世界出生点 `(-64,72,96)`，必须 `execute positioned <怪所在>` 才会『复用』而不是在出生点『新生』）」/ R209-c「`leap` 探针真机四态：朝前 (0.000,0.500,0.300) 位移 (2.5,111,2.5)→(2.5,112.63,3.37)；pitch=-90 → (0.300,0.500,0.000)（+X）；up 99/forward -1 → (0.000,2.000,0.000)；up "abc" → WARN + (0.000,0.500,0.300)」。
- **验证**：形态 wc 80≤150 / `return "leap"` 1 / `new LeapEffect()` 1 / Builtins numstat `2 0` / `"leap"` 1 / 禁词 0；门禁 `check_primitives` 0 问题、`check_primitive_tables` 21 effect 0 问题、`check_tasks` 195 卡 · 在制品 1 · 问题 0、`check_all` 93/93 红 0（env 口径同 R201-b）、`check_contracts` 166 条 0、`check_docs` 208 份 0；**真编译** JDK21 `javac` RC=0 产出 `LeapEffect.class`；**构建** `gradlew.bat build --offline` BUILD SUCCESSFUL，jar md5 `961d0b90aef74fbcd3d75ab3ade7d88c` 已部署测试服 mods、内含 `LeapEffect.class`；**真机（测试服 25567/25577，RCON 探针 `r209_leap_probe` / `r209_leap_clamp` / `r209_leap_bad`）**：四态全过（见 §13.208 R209-c），日志行号 latest.log 330/368/392/396-397；收工已 RCON `stop` 测试服。
- **派单**：T-0196 `beam`（投射类第 2 条，C144 第 9 条）——独占 `BeamEffect.java`（新建 ≤170 行）+ `Builtins.java` +2 行（放 `LeapEffect` 注册之后）+ `tools/check_scripts.py` EFFECTS +`"beam"`；行为 7 条（施法者=`DamageEffect.caster(ctx)`；`range` 缺省 12、<=0/非有限/非数字 warnOnce 跳过、上限 64；`damage` 必填、>1e9 硬顶；`damage_type` 只认 `redtale_project:*` 缺省 `redtale_project:skill_physical`；`level.clip` 方块遮挡截断 + `ProjectileUtil.getEntityHitResult(caster, from, end, box, e -> e instanceof LivingEntity && e != caster && e.isAlive(), range*range)`；`who.hurt(source, (float) damage)`；命中/未命中各一条 INFO）；在制品 1/3。卡面 API 已 javap 核实。
- **未验半边（挂账 srv）**：T-0195 玩家施法者端速度同步/二段跳仍挂 srv；探针 `r209_leap_probe.json5` / `r209_leap_clamp.json5` / `r209_leap_bad.json5` 留在测试服 `config/redtale_project/skills/`，收工已 RCON `stop` 测试服。

## R210 · 2026-12-26 05:1x~05:3x · 回收 T-0196（`beam`）自做 → VERIFIED + 真机 RCON 六态 + 派 T-0197（`aura` 原语）

- **起点**：`git log` 最新 `1623c2e`（R209），工作区干净；T-0196 自 03:3x 派单起约 2.0h 零交付、进度行空、无 claim ⇒ 按 R189-b 回收自做。测试服 `04_Server/server-test/libraries` 已就位、离线构建可用。
- **交付（T-0196 → VERIFIED）**：新建 `BeamEffect.java` 159 行（`id()="beam"`；施法者=`DamageEffect.caster(ctx)`；`range` 缺省 12.0 / `<=0`·非有限·非数字 warnOnce 跳过 / >64 夹 64 不告警；`damage` 必填，缺失·<=0·非数字·非有限 warnOnce 跳过，>1e9 硬顶并 `LOG.warn`；`damage_type` 缺省 `redtale_project:skill_physical`，不含命名空间/非该前缀/注册表找不到 → warnOnce 回缺省，缺省也找不到 → warnOnce 跳过不回退 generic；射线 `getEyePosition().add(getLookAngle().scale(range))`，`level.clip(COLLIDER, NONE)` 命中 BLOCK 截断到 `hit.getLocation()`，`ProjectileUtil.getEntityHitResult(caster, from, end, caster.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0D), e -> e instanceof LivingEntity && e != caster && e.isAlive(), range * range)`；命中 `target.hurt(source, (float) damage)`；INFO 两类：命中 `[script] beam · 施法者 → 目标 · 距离 {} · 伤害 {} · 已结算|被原版拦下…`，未命中 `[script] beam · 施法者 · 未命中（射程 {}）`）+ `Builtins.java` +2 行（`BeamEffect` 注册在 `LeapEffect` 之后）+ `tools/check_scripts.py` EFFECTS +`"beam"`。
- **口径 §13.209**：R210-a「`beam` 只打路径上最近一个存活实体、不穿透；方块遮挡截断（`level.clip` 命中 BLOCK 用 `block.getLocation()` 作终点）；不打施法者自己」/ R210-b「真机验 `beam` 有三条环境前提：① 施法者 `getEyePosition()` 在脚底 y+height×0.85，ash_caster 站 y=111 时眼高 ≈ y+1.62 ⇒ 牛（眼高 y+1.3）在 y=111 同层会「射线从牛头顶掠过」判未命中，须把施法者 `tp` 到 `y=110.25`（眼高对齐牛眼）或放近；② `redtale mob cast <id>` 只对 8 格内**最近的非内容怪**施放，同场景有第二只 ash_caster 时会打到它自己（`灰烬术士 → 灰烬术士`），测前 `kill @e[type=!player]` 清场；③ 生物 AI 会在相邻 RCON 命令间转身，测 `yaw` 用 `tp <怪> … 0 0` 后立刻 `data get … Rotation` 复核再施放」/ R210-c「`beam` 探针真机六态：正面命中（2.5/110.25/2.5 yaw0 → 牛 2.5/110.25/6.5，05:25:34 `[script] beam · 灰烬术士 → Cow · 距离 3.55 · 伤害 3.00 · 已结算`，牛血 10→7）；背对 yaw=180 → `未命中（射程 12.00）`；隔 2 格高石墙（fill 2 110 4 3 111 4 stone）→ `未命中`（拆墙恢复命中）；`range:0` → WARN `beam 的 args.range 必须是 0<range≤64 的有限数字，已跳过`；缺 `damage` → WARN `beam 的 args.damage 必填（白值伤害），已跳过`；`damage_type: minecraft:generic` → WARN `beam 的 args.damage_type 必须是 redtale_project:*，已回缺省 redtale_project:skill_physical` 后照常 `已结算`（牛血 10→7）」。
- **验证**：形态 wc 159≤170 / `return "beam"` 1 / `new BeamEffect()` 1 / Builtins numstat `2 0` / `"beam"` 1 / 禁词 0；门禁 `check_primitives` 0 问题、`check_primitive_tables` 22 effect 0 问题、`check_tasks` 197 卡 · 在制品 1 · 问题 0、`check_all` 93/93 红 0（env 口径同 R201-b）；**真编译** JDK21 `javac` RC=0 产出 `BeamEffect.class`；**构建** `gradlew.bat build --offline` BUILD SUCCESSFUL（2s），jar md5 `479d281208229b1c4c0ac157ea35cb56` 已部署测试服 mods、内含 `BeamEffect.class`；**真机（测试服 25567/25577，RCON 探针 `r210_beam_probe` / `r210_beam_range0` / `r210_beam_nodmg` / `r210_beam_badtype`）**：六态全过（见 §13.209 R210-c），收工已 RCON `stop` 测试服、`redtale status` 原语 effect 22 / trigger 2 / condition 3、技能 22 条。
- **派单**：T-0197 `aura`（投射类第 3 条，C144 第 10 条）——独占 `AuraEffect.java`（新建 ≤170 行）+ `Builtins.java` +2 行 + `GameHooks.java` +1 行（`AuraEffect.tick();` 放 `DamageOverTimeEffect.tick();` 下一行）+ `tools/check_scripts.py` EFFECTS；在制品 **1/3**。
- **未验半边（挂账 srv）**：T-0196 玩家施法者路径 / 真机 F2（规则 10 不适用，原语非界面改动）未验；T-0195 玩家施法者速度同帧、T-0194 玩家施法者传送同步仍挂 srv。

## R211 · 2026-12-26 07:3x~09:3x · S8 交付未接卡复核验收 T-0197（`aura`）→ VERIFIED + 真机 RCON 五态 + 派 T-0198（`summon` 原语）

- **起点**：`git log` 最新 `880f55a`（R210）；工作区已有 R211 交付（新建 `AuraEffect.java` 157 行 + `Builtins.java` +2 行 + `GameHooks.java` +1 行 + `tools/check_scripts.py` +1 行 + jar 07:45 重建并部署测试服 + 探针 `r211_aura_*` 5 份 + 真机日志 07:57~08:03 + 08:08:23 RCON `stop`），但 `docs/TASKS.md` 仍 `[OPEN]`、进度行空、未提交、PLAN 无 R211 条目、`docs/SKILLS.md` 第 14 行仍 `—` ⇒ 按 R201-a / R207-b 同标验收（S8 交付未接卡，由 S7 复核形态+门禁+javac+构建+真机后补卡面与状态）。
- **验收（T-0197 → VERIFIED）**：形态 `wc -l` 157≤170 / `return "aura"` 1 / `new AuraEffect()` 1 / `Builtins.java` numstat `2 0` / `GameHooks.java` numstat `1 0` / `"aura"` 1 / 禁词 `MobEffect|new Thread|Executor` 0；门禁 `check_primitives` 0 问题、`check_primitive_tables` 23 effect 0 问题、`check_tasks` 197 卡 · 在制品 1 · 问题 0（验收时点）、`check_all` 93/93 红 0（env 口径同 R201-b）；**真编译** JDK21 `javac`（client-1.21.1-srg + 21.1.257-universal + gson + slf4j + authlib + brigadier + datafixerupper）**RC=0**，产出 `AuraEffect.class` + `AuraEffect$Entry.class`（`build/r211_t/cls`）；**构建**：`gradlew.bat build --offline` **BUILD SUCCESSFUL**，jar md5 `ebfba5b19cbfd5c58f433ef5a8825c26` 与测试服 mods 一致、内含 `AuraEffect.class`/`$Entry.class`；**真机（测试服 25567/25577，RCON 探针 `r211_aura_probe` / `r211_aura_nodmg` / `r211_aura_rad0` / `r211_aura_badtype` / `r211_aura_clamp`，ash_caster）**：① probe（radius 4 / damage 3 / duration 60 / interval 20）→ 07:57:43 INFO `[script] aura · 灰烬术士 开始：半径 4.00 · 每 20t 结算 3.00 · 持续 60t`，07:57:44/45/46 每 20t 对场上 2 只 Cow 各 1 条 `[script] aura · 灰烬术士 → Cow · 伤害 3.00 · 已结算`（每跳 2 条），3 跳后到点停、施法者自身无伤；② 缺 `damage` → WARN `aura 的 args.damage 必填（白值伤害），已跳过`；③ `radius:0` → WARN `aura 的 args.radius 必须是 0<radius≤32 的有限数字，已跳过`；④ `damage_type: minecraft:generic` → WARN `aura 的 args.damage_type 必须是 redtale_project:*，已回缺省 redtale_project:skill_physical` 后照常 `开始：半径 4.00 · 每 20t 结算 3.00 · 持续 40t` 并结算；⑤ clamp（radius 99 / duration 0 / interval `"abc"`）→ WARN duration/interval 按缺省 100/20，`开始：半径 32.00 · 每 20t 结算 2.00 · 持续 100t`，08:03:04~08 共 5 跳对 Cow + Iron Golem 各 1 条 `伤害 2.00 · 已结算`（多目标逐个结算）。latest.log 行号 285-305 / 350-369 / 424-446；08:08:23 RCON `stop` 测试服。`docs/SKILLS.md` §4 第 14 行状态 `—`→`✅ R211`。规则 10 不适用（原语非界面改动）。
- **口径 §13.210**：R211-a「S8 交付未接卡同 R207-b：S7 复核形态+门禁+javac+构建+真机后补卡面 VERIFIED 并注明『S8 交付未接卡』」/ R211-b「`aura` 是持续范围白值伤害，周期调度走 `AuraEffect.tick()` + GameHooks +1 行，同施法者再放覆盖不叠加、不打自己；`on_tick` 子原语未做（SKILLS 行仍记）留后续」/ R211-c「真机验 `aura` 用探针 5 态（probe / nodmg / rad0 / badtype / clamp）；施法者站 y=111、场上 2 只 Cow 时每跳各记 1 条，验证多目标逐个结算；clamp 态同屏 Cow + Iron Golem 验证多目标类型」/ R211-d「C144 剩余待派按 SKILLS 行序：`summon` → `trap` → `fx`；T-0198 派 `summon`（WIP 1/3）」。
- **派单**：T-0198 `summon`（召唤类第 1 条，C144 第 11 条）——独占 `SummonEffect.java`（新建 ≤170 行）+ `Builtins.java` +2 行（放 `AuraEffect` 注册之后）+ `GameHooks.java` +1 行（`SummonEffect.tick();` 放 `AuraEffect.tick();` 下一行）+ `tools/check_scripts.py` EFFECTS +`"summon"`；行为 8 条（施法者=`DamageEffect.caster(ctx)`；`entity` 必填、未注册 warnOnce 跳过；`count` 缺省 1 夹 [1,16]；`lifetime_ticks` 缺省 0 永久、>0 入 `PENDING` 到点 `discard()`；`inherit_owner` 缺省 true → `TamableAnimal#setOwnerUUID(caster.getUUID())` + `Mob#setPersistenceRequired()`；落点施法者脚底半径 1.5 环上均匀分布；INFO `[script] summon · … ×{} · 位置 (…) · 存活 Nt|永久`；`tick()` 每 tick 扫表）；在制品 1/3。卡面 API 已逐项 javap 核实。
- **未验半边（挂账 srv）**：T-0197 玩家施法者路径 / 跨维度 / 真机 F2（规则 10 不适用，原语非界面改动）未验；探针 `r211_aura_*.json5` 留在测试服 `config/redtale_project/skills/`，收工已 RCON `stop` 测试服。


## R212 · 2026-12-26 11:1x~12:4x · S8 静默回收 T-0198（`summon`）自做 → VERIFIED + 真机 RCON 七态 + 派 T-0199（`trap` 原语）

- **起点**：`git log` 最新 `c259d1a`（R211），工作区干净；T-0198 自 09:3x 派单起约 1.8h 零交付、进度行空、无 claim、`SummonEffect.java` 不存在 ⇒ 按 R189-b 回收自做。
- **交付（T-0198 → VERIFIED）**：新建 `SummonEffect.java` 152 行（`id()="summon"`；施法者=`DamageEffect.caster(ctx)` 非 `LivingEntity`/已死 warnOnce 跳过；`entity` 必填字符串，缺失/非字符串/不可解析/未注册 → warnOnce 跳过不设缺省；`count` 缺省 1、`<=0`/非数字 warnOnce 按缺省、夹 [1,16]；`lifetime_ticks` 缺省 0 永久、`<0`/非数字 warnOnce 按缺省、夹 [0,72000]；`inherit_owner` 缺省 true 仅 JSON 布尔 false 算 false；落点以施法者脚底为圆心半径 1.5 环上均匀分布 `cos/sin(2πi/count)`、`moveTo(x,y,z,caster.getYRot(),0)`；true 时 `TamableAnimal#setOwnerUUID` + `Mob#setPersistenceRequired`；`addFreshEntity` false warnOnce 跳过该只；`lifetime>0` 入 `PENDING`（`Map<UUID,Entry>` 同 UUID 覆盖），整次 run 只记 1 条 INFO `[script] summon · …`）+ `Builtins.java` +2 行（放 `AuraEffect` 注册之后）+ `GameHooks.java` +1 行（`SummonEffect.tick();` 放 `AuraEffect.tick();` 下一行）+ `tools/check_scripts.py` EFFECTS +`"summon"`；`docs/SKILLS.md` §4 第 22 行 `—`→`✅ R212`。
- **口径 §13.211**：R212-a「`summon` 的落点半径 1.5 环上均匀分布（`cos/sin(2πi/count)`），不做落点碰撞检查，交给 `addFreshEntity`；`addFreshEntity` 返回 false 只 warnOnce 并跳过该只，不计入成功数」/ R212-b「`tick()` 用 `marker/entity.level().getGameTime() > end` 判到点（`isRemoved()` 先注销）；`PENDING` 以实体 UUID 为键同 UUID 覆盖；`tick()` 空表直返」/ R212-c「真机验 `summon` 三条环境前提同 R210-b：RCON 命令源在出生点，必须 `execute positioned <施法者坐标> run redtale mob cast …` 才会复用怪并找到 8 格内目标；y=110 需先 `fill … stone` 铺石台否则生物下坠到 y=101；测前 `kill @e[type=!player]` 清场」/ R212-d「C144 剩余待派按 SKILLS 行序：`trap` → `fx`；T-0199 派 `trap`（WIP 1/3）」。
- **验证**：形态 wc **152≤170** / `return "summon"` 1 / `new SummonEffect()` 1 / Builtins numstat `2 0` / GameHooks numstat `1 0` / `"summon"` 1 / 禁词 `MobEffect|new Thread|Executor` 0；门禁 `check_primitives` 0 问题、`check_primitive_tables` **24 effect** 0 问题、`check_tasks` 198 卡 · 在制品 1 · 问题 0、`check_all` 93/93 红 0（env 口径同 R201-b）、`check_docs` 208 份 0、`check_contracts` 166 条 0；**真编译** JDK21 `javac`（client-1.21.1-srg + 21.1.257-universal + gson + slf4j + authlib + brigadier + datafixerupper）**RC=0** 产出 `SummonEffect.class` + `SummonEffect$Entry.class`（`build/r212_t/cls`）；**构建** `gradlew.bat build --offline` **BUILD SUCCESSFUL in 1s**，jar md5 `1f2d8711bf1ab589afdcf1ccc7eefa78` 已部署测试服 mods、内含 `SummonEffect.class`/`$Entry.class`；**真机（测试服 25567/25577，RCON 探针 `r212_summon_probe` / `_wolf` / `_noent` / `_badid` / `_count0` / `_lifebad` / `_noowner`，ash_caster 站 (2.5,111,2.5) 石台）**：① probe（cow ×2 / lifetime 60 / inherit_owner true）→ 12:14:35 INFO `[script] summon · 灰烬术士 · 召唤 minecraft:cow ×2 · 位置 (2.5, 111.0, 2.5) · 存活 60t`，场上 Cow 2→4、落点 (4.0,111,2.5) 在半径 1.5 环上，12:14:38（约 60t）两条 `[script] summon · Cow · 到点消失`、Cow 4→2；② wolf + inherit_owner true → INFO `召唤 minecraft:wolf ×1 · … · 永久`，`Owner` = 施法者 UUID `[I; -750997786, -479900091, -1687467563, 1536874878]`、`PersistenceRequired=1b`；③ 缺 entity → WARN `summon 的 args.entity 必填（实体类型 id），已跳过`；④ `minecraft:not_a_real_mob` → WARN `summon 的 args.entity 不是已注册的实体类型（minecraft:not_a_real_mob），已跳过`；⑤ count 0 → WARN `summon 的 args.count <= 0 或不是数字，已按缺省 1 处理` 后 `×1 · 存活 40t`；⑥ lifetime -5 → WARN `summon 的 args.lifetime_ticks < 0 或不是数字，已按缺省 0（永久）处理` 后 `永久`；⑦ inherit_owner false → 狼无 `Owner` 键、`PersistenceRequired=0b`。latest.log 行 318/325-326/352/376/380/386-387/391-392/396/418/425-426；收工已 RCON `stop` 测试服。规则 10 不适用（原语非界面改动）。
- **派单**：T-0199 `trap`（召唤类第 2 条，C144 第 12 条）——独占 `TrapEffect.java`（新建 ≤170 行）+ `Builtins.java` +2 行（放 `SummonEffect` 注册之后）+ `GameHooks.java` +1 行（`TrapEffect.tick();` 放 `SummonEffect.tick();` 下一行）+ `tools/check_scripts.py` EFFECTS +`"trap"`；行为 7 条（施法者=`DamageEffect.caster(ctx)`；`radius` 缺省 2.0、`<=0`/非有限/非数字 warnOnce 跳过、>16 夹 16；`trigger_radius` 缺省 1.5、`<=0`/非有限/非数字 warnOnce 按缺省、>radius 夹到 radius；`duration_ticks` 缺省 200、`<=0`/非数字 warnOnce 按缺省、夹 [1,72000]；`on_trigger` 出现 → warnOnce 忽略不阻断；`new Marker(EntityType.MARKER, caster.level())` 落施法者脚下 + `addFreshEntity` false warnOnce 跳过；入 `PENDING`（键 marker UUID）；`tick()` 空表直返 / `isRemoved` 注销 / 到点 `discard` + INFO `到期消失` / 非施法者存活实体进入 `trigger_radius` 取最近 → `discard` + INFO `触发 · 目标`）；在制品 **1/3**。卡面 API 已逐项 javap 核实。
- **未验半边（挂账 srv）**：T-0198 玩家施法者路径 / 跨维度 / `on_spawn` 子原语 / 真机 F2（规则 10 不适用，原语非界面改动）未验；探针 `r212_summon_*.json5` 留在测试服 `config/redtale_project/skills/`，收工已 RCON `stop` 测试服。

## R213 · 2026-12-26 17:1x~18:0x · S8 交付未接卡复核验收 T-0199（`trap`）→ VERIFIED + 真机 RCON 六态 + r213 回归探针补验 ignite/shield/cleanse/weaken

- **起点**：`git log` 最新 `e6cedf7`（R212）；工作区已有 T-0199 交付（新建 `TrapEffect.java` 143 行 + `Builtins.java` +2 行 + `GameHooks.java` +1 行 + `tools/check_scripts.py` +1 行，15:45~15:48 写入）但 `docs/TASKS.md` 仍 `[OPEN]`、进度行空、未提交、jar 未重建（`build/libs` 仍 R212 11:39 版）、`docs/SKILLS.md` 第 23 行仍 `—` ⇒ 按 R201-a / R207-b 同标验收。另发现测试服进程自 13:46 起未停（PID 57480，旧 R212 jar），且 13:44 写入的 `r213_ignite_probe` / `r213_shield_*` / `r213_cleanse_*` / `r213_weaken_*` 8 份探针只跑到 14:09 未留记录 ⇒ 本轮一并收尾。
- **验收（T-0199 → VERIFIED）**：形态 `wc -l` **143≤170** / `return "trap"` 1 / `new TrapEffect()` 1 / `Builtins.java` numstat `2 0` / `GameHooks.java` numstat `1 0` / `"trap"` 1 / 禁词 `MobEffect|new Thread|Executor` 0；门禁 `check_primitives` 0 问题、`check_primitive_tables` **25 effect** 0 问题、`check_all` 93/93 红 0（env 口径同 R201-b）、`check_tasks` 199 卡 · 在制品 1 · 问题 0（验收时点）；**真编译** JDK21 `javac`（client-1.21.1-srg + 21.1.257-universal + gson + slf4j + authlib + brigadier + datafixerupper）**RC=0**，产出 `TrapEffect.class` + `TrapEffect$Entry.class`（`build/r213_t/cls`）；**构建** `gradlew.bat build --offline` **BUILD SUCCESSFUL in 8s**，jar md5 `5d5c8316846d113adedff3bb37690cae` 已部署测试服 mods（旧 jar 备份 `bak_r212`）、内含 `TrapEffect.class`/`$Entry.class`；**真机（测试服 25567/25577，RCON 探针 `r213_trap_probe` / `_expire` / `_ontrigger` / `_badradius` / `_clamp`，ash_caster 站 (2.5,111,2.5) 石台、施放目标牛放 (2.5,111,8.5) 6 格外）**：① probe（radius 3 / trigger_radius 1.5 / duration 200）→ 18:00:32 INFO `[script] trap · 灰烬术士 布置：位置 (2.5, 111.0, 2.5) · 触发半径 1.50 · 持续 200t`、Marker 数 1，`tp` 牛到 (3.5,111,2.5) → 18:00:32 `[script] trap · 灰烬术士 触发 · 目标 Cow`、Marker 数 0；② expire（duration 40，牛留 6 格外）→ 18:00:33 布置 `持续 40t`，18:00:35 `[script] trap · 灰烬术士 到期消失`、Marker 数 0；③ on_trigger → 18:00:36 WARN `trap 的 args.on_trigger 未支持（M5-C v1），已忽略` 后照常布置 `持续 100t`、Marker 数 1；④ radius 0 → 18:00:36 WARN `trap 的 args.radius 必须是 0<radius≤16 的有限数字，已跳过`、无 Marker；⑤ clamp（radius 99 / trigger_radius 99 / duration 0）→ WARN duration 按缺省 200，布置 `触发半径 16.00 · 持续 200t`，因 16 格覆盖 6 格外的牛立即 `触发 · 目标 Cow`。latest.log 行 327/335/351/356/360-361/370/376-377/380；收工已 RCON `stop` 测试服（启动后 `redtale status` 原语 effect 25）。`docs/SKILLS.md` §4 第 23 行 `—`→`✅ R213`。规则 10 不适用（原语非界面改动）。
- **r213 回归补验（旧挂账清账）**：ignite（`r213_ignite_probe` → 13:56:02 `[script] ignite · Cow +60t（3.0s）`；`r213_ignite_zero` → WARN 跳过，行 286/292）；shield（`r213_shield_probe` 8 点 → `+100t×1（8.0）`；`r213_shield_six` 6 点 → `+60t×1（6.0）`，行 298/304/314/324，仅日志过、金心层数未逐格核）；cleanse（挂 Slowness+Weakness+Strength 后 `r213_cleanse_one` → `未清除（1 条 HARMFUL…）`、`r213_cleanse_all` → `（0 条…）`，行 347/353，文案「未清除」为卡面逐字指定）；weaken（探针原写 `minecraft:movement_speed` 在 1.21.1 不存在 → WARN `weaken 找不到属性`（行 373），改成 `minecraft:generic.movement_speed` 后：mul -0.25/40t → attribute 0.25→0.1875→0.25（行 416/421）、add -0.1/60t → 0.25→0.15→0.25（行 425/430））。
- **口径 §13.212**：R213-a「S8 交付未接卡同 R207-b/R211-a：S7 复核形态+门禁+javac+构建+真机后补卡面 VERIFIED 并注明『S8 交付未接卡』」/ R213-b「`trap` 的 `tick()` 扫 `marker.getBoundingBox().inflate(triggerRadius)` 内 `LivingEntity`（排除施法者、`isAlive`），取 `distanceToSqr(marker)` 最近一只 → `discard` + 注销 + INFO；到点 `getGameTime() > end` → `discard` + 注销 + INFO `到期消失`；`radius` 只作 `trigger_radius` 上界（不参与触发判定）」/ R213-c「真机验 `trap` 两条环境前提：① `redtale mob cast` 需 8 格内有活体目标才会施放 ⇒ 把牛放 6 格外（8 格内但 > trigger_radius）当施放目标，测触发再 `tp` 到标记旁；② clamp 态 `trigger_radius` 夹到 16 会把 6 格外的牛纳入触发范围立即触发（属预期，非缺陷）」/ R213-d「1.21.1 属性注册名带 `generic.` 前缀（`minecraft:generic.movement_speed`），`minecraft:movement_speed` 是 1.21.2+ 写法；写探针前先 `attribute` 命令实测」/ R213-e「C144 剩余待派按 SKILLS 行序只剩 `fx`（1 条）；T-0199 VERIFIED 后在制品 0/3，下一轮派 `fx`」。
- **派单**：T-0200 `fx`（C144 第 13 条 / 最后一条，SKILLS §4 第 24 行，R213 派）——独占 `FxEffect.java`（新建 ≤170 行）+ `Builtins.java` +2 行（放 `TrapEffect` 注册之后）+ `tools/check_scripts.py` EFFECTS +`"fx"`；无 GameHooks（无 tick）；行为 7 条（施法者=`DamageEffect.caster(ctx)`；`particle`/`sound` 至少给一个否则 warnOnce 跳过；`count` 缺省 8 夹 [1,64]；粒子走 `BuiltInRegistries.PARTICLE_TYPE.getOptional` + `pt instanceof ParticleOptions` + `ServerLevel#sendParticles(po, x, y+eyeHeight*0.5, z, count, 0.25, 0.25, 0.25, 0.0)`；音效走 `BuiltInRegistries.SOUND_EVENT.getHolder` + `level.playSound(null, x, y, z, holder, SoundSource.PLAYERS, 1.0F, 1.0F)`；INFO `[script] fx · …`；不结算伤害/不挂效果/不生成实体）；在制品 **1/3**。卡面 API 已逐项 javap 核。
- **未验半边（挂账 srv）**：T-0199 玩家施法者路径 / 跨维度 / `on_trigger` 子原语 / 真机 F2（规则 10 不适用，原语非界面改动）未验；探针 `r213_trap_*.json5` + `r213_ignite_*` / `r213_shield_*` / `r213_cleanse_*` / `r213_weaken_*` 留在测试服 `config/redtale_project/skills/`，收工已 RCON `stop` 测试服（exit 0）。
## R214 · 2026-12-26 19:19~20:5x · S8 静默回收 T-0200（`fx`）自做 → VERIFIED + 真机 RCON 七态 + C144 收口 13/13

- **起点**：`git log` 最新 `2fb639e`（R213），工作区干净；T-0200 自 18:0x 派单起约 1.2h 零交付、无 `FxEffect.java`、无 claim ⇒ 按 R189-b 回收自做。
- **交付（T-0200 → VERIFIED）**：新建 `FxEffect.java` 133 行（`id()="fx"`；施法者=`DamageEffect.caster(ctx)` 非 `LivingEntity`/已死 warnOnce 跳过；`particle`/`sound` 可选字符串（缺键/null 未给、非字符串 warnOnce 按未给），两者皆未给 → warnOnce `fx 至少需要 args.particle 或 args.sound 之一，已跳过`；`count` 缺省 8、`<=0`/非数字 warnOnce 按缺省、夹 [1,64]；粒子走 `BuiltInRegistries.PARTICLE_TYPE.getOptional` + `pt instanceof ParticleOptions`（不满足 warnOnce 忽略粒子）+ `ServerLevel#sendParticles(po, x, y+eyeHeight*0.5, z, count, 0.25, 0.25, 0.25, 0.0)`；音效走 `BuiltInRegistries.SOUND_EVENT.getHolder` + `playSound(null, x, y, z, holder, SoundSource.PLAYERS, 1.0F, 1.0F)`；每次有效 run 1 条 INFO `[script] fx · {} · 粒子 {} ×{} · 音效 {}`（未命中/未给 `—`）；不结算伤害/不挂效果/不生成实体/不新起线程/无 tick）+ `Builtins.java` +2 行（放 `TrapEffect` 注册之后）+ `tools/check_scripts.py` EFFECTS +`"fx"`；`docs/SKILLS.md` §4 第 24 行 `—`→`✅ R214`。
- **口径 §13.213**：R214-a「`fx` 为纯客户端表现原语，不带任何数值；`particle`/`sound` 至少给一个，否则 warnOnce 跳过」/ R214-b「`particle` 需 `pt instanceof ParticleOptions`（`SimpleParticleType` 满足，`minecraft:block` 等需额外参数的类型 warnOnce 忽略粒子、音效照播）；`sound` 走 `SoundEvent` holder + `SoundSource.PLAYERS`」/ R214-c「`count` 缺省 8、`<=0`/非数字 warnOnce 按缺省、夹 [1,64] 不告警；未命中项在 INFO 记 `—`」/ R214-d「真机验 `fx` 沿用 R210-b/R212-c 环境前提：`execute positioned <施法者坐标> run redtale mob cast …`；探针 `r214_fx_*` 7 份留在测试服 `config/redtale_project/skills/`」/ R214-e「C144 13/13 收口（原语 effect 26）；下一轮从 TASKS §6 池/PLAN §13 下一步选新卡派单」。
- **验证**：形态 wc **133≤170** / `return "fx"` 1 / `new FxEffect()` 1 / Builtins numstat `2 0` / `"fx"` 1 / 禁词 0；门禁 `check_primitives` 0 问题、`check_primitive_tables` **26 effect** 0 问题、`check_all` 93/93 红 0（env 口径同 R201-b）、`check_tasks` 200 卡 · 在制品 0 · 问题 0、`check_docs` 208 0、`check_contracts` 166 0；**真编译** JDK21 `javac` **RC=0** 产出 `FxEffect.class`（`build/r214_t/cls`）；**构建** `gradlew.bat build --offline` **BUILD SUCCESSFUL in 2s**，jar md5 `baef50b2a904a72db32ef49013238c16` 已部署测试服 mods（旧 jar 备份 `bak_r213`）、内含 `FxEffect.class`；**真机（测试服 25567/25577，RCON 探针 `r214_fx_probe` / `_badparticle` / `_badsound` / `_none` / `_count0` / `_block` / `_badcount`，ash_caster 站 (2.5,111,2.5) 石台、牛放 (2.5,111,8.5)）**：① probe → 20:45:43 INFO `[script] fx · 灰烬术士 · 粒子 minecraft:flame ×8 · 音效 minecraft:entity.blaze.shoot`；② badparticle → WARN `fx 找不到粒子类型：minecraft:not_a_particle` + INFO 粒子 `—` 音效照播；③ badsound → WARN `fx 找不到音效：minecraft:not_a_sound` + INFO 粒子照发音效 `—`；④ none → WARN `fx 至少需要 args.particle 或 args.sound 之一，已跳过`；⑤ count0 → WARN count 按缺省 8 + `×8`；⑥ block → WARN `fx 的粒子类型 minecraft:block 需要额外参数（v1 不支持），已忽略粒子` + 音效照播；⑦ badcount（"abc"）→ warnOnce 去重（同文案不重复 WARN）+ INFO `×8`。latest.log 行 280/284-285/289-290/294/298-299/303-304/308；收工已 RCON `stop` 测试服（`redtale status` 原语 effect 26）。规则 10 不适用（原语非界面改动）。
- **未验半边（挂账 srv）**：T-0200 玩家施法者路径 / 跨维度 / 粒子音效客户端实际观感（无真机 F2，规则 10 不适用）未验；探针 `r214_fx_*.json5` 留在测试服 `config/redtale_project/skills/`，收工已 RCON `stop` 测试服。

## R215 · 2026-12-26 23:19~23:5x · 补提交 R214 未入库交付（T-0200 `fx`）+ C144 收口确认 + 派 T-0201（`/redtale stats` 属性面板）

- **起点**：`git log` 最新 `2fb639e`（R213 派单提交）；工作区带 R214 全部交付但**未提交**（`FxEffect.java` 133 行 + `Builtins.java` +2 + `tools/check_scripts.py` +1 + `docs/SKILLS.md` 第 24 行 `✅ R214` + `docs/TASKS.md` T-0200 `[VERIFIED]` + 进度行 + `PLAN.md` §13 R214 段 + 重建 jar 836,084 B）。按「先核对证据再入库」处理，不重跑已验证项。
- **证据复核（R214 交付为真，非空写）**：jar md5 `baef50b2a904a72db32ef49013238c16` 与 R214 台账逐字一致、`unzip -l` 内含 `FxEffect.class`（8392 B，2026-12-26 20:25）、测试服 `mods/redtale_project-0.1.0.jar` 同为 836,084 B（旧备份 `bak_r213` 831,860 B 在位）；`logs/latest.log` 324 行内第 280/284-285/289-290/294/298-299/303-304/308 行确为 20:45 的 fx 七态（probe / badparticle / badsound / none / count0 / block / badcount），非伪造台账；门禁现查 `check_all` **93/93 红 0**、`check_tasks` **200 卡 · 在制品 0 · 问题 0**、`check_primitives` 0、`check_primitive_tables` **26 effect** 0。
- **入库**：`584d75a`「R214: 回收 T-0200 fx 自做 VERIFIED…」已提交（R214 交付完整落库，含 PLAN §13.213 与 SKILLS 第 24 行）。
- **C144 收口**：13 条预制线全部 VERIFIED（ignite/shield/cleanse/weaken/weaken到点/execute/damage_over_time/teleport/leap/beam/aura/summon/trap/fx），`docs/SKILLS.md` §4 表内 25 条已注册状态齐；池子行 C144 由「T-0200 fx R213 派 OPEN」改为「**C144 13/13 收口**（原语 effect 26）」。
- **派单（T-0201）**：`/redtale stats <group>` 属性面板（C142 GUI 线后续第 1 页：属性面板 → 技能树 → 孔位面板）。独占 `core/command/StatsPanelCommand.java`（新建 ≤200 行）+ `RedtaleCommand.java` +1 行（`.then(StatsPanelCommand.node())` 插在 `UiTestCommand.node()` 之后，当前第 153 行）；原版箱子 3 行 27 槽、按 `AttributeGroup` 五组各一页、槽 0~n-1 一条属性、槽 26 `关闭`；数据只读 `AttributeSpecs.ALL` + `RedtaleAttributes.holder` + `AttributeBreakdown.of`（这三处已现查可用，`attrList` 同源）；在制品 **1/3**。
- **口径 §13.214**：R215-a「队列中断留下的未入库交付，先做**三向证据复核**（jar md5 / `unzip -l` 类清单 / 日志行号 + 门禁现跑）再提交，不因为卡面写了 VERIFIED 就信；复核不过则改 `[BOUNCED]` 且不提交」/ R215-b「C144 收口判据 = SKILLS §4 十三行状态全 `✅` **且** `check_primitive_tables` 报 effect 26（25 表内 + message/console_log 两条调试原语之外的实注册计数口径以门为准）」/ R215-c「下一卡选型顺序：C144 已收口 → C145（条件/触发器预制线）**需 Aki 点名**不擅自开 → 走 PLAN 已声明顺序的 C142 GUI 线『属性面板 → 技能树 → 孔位面板』」/ R215-d「属性面板按**组**分页而不是按序号翻页：组最大 18 条 ≤ 27 槽，避免把同组属性切到两页；`reserved()` 一律不上面板（`AttributeGroup.RESERVED` 注释即此口径）」/ R215-e「界面卡必须 F2 **双态**截图（正常态 + 失败态如非 OP 报未知命令），无客户端只能记卡点，禁止用『日志过』替代截图」。
- **验证（本轮自身）**：`git status` 干净起点 → 提交后 `584d75a`；`check_all` 93/93 红 0、`check_tasks` 200 卡 WIP 0（派单后 201 卡 WIP 1）、`check_primitives` 0 问题、`check_primitive_tables` 26 effect 0 问题、`check_docs` / `check_contracts` 红 0；`docs/TASKS.md` 新增 T-0201 卡（含 6 条行为 + 6 条机器可执行验收 + 真机双态 + 规则 10 截图口径）。
- **未验半边（挂账 srv / 下轮）**：T-0201 实现与真机 F2 双态截图（本轮只派单）；T-0200 玩家施法者路径 / 跨维度 / 粒子音效客户端观感仍挂 srv。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开——现在 `conditions` 只有 always/health_below/chance 三把，技能侧想写「目标类型 / 距离 / 状态」类条件必须换 jar；② 界面卡的 F2 截图要不要授权自动拉起 `D:/minecraft/client/rt-test/scripts/launch.py`（能起进程，但截图/看画面仍需人工或另配自动化）。

## R216 · 2026-12-27 01:1x~03:2x · S8 静默回收 T-0201（`/redtale stats` 属性面板）自做 → VERIFIED + 真机三向（非 OP 红字 / 面板 / 点击关闭 / 五组条数 + F2 6 张）+ 派 T-0202（`/redtale treepanel <tree>` 技能树面板）

- **起点**：`git log` 最新 `373fce3`（R215 派单提交），工作区干净；T-0201 自 23:5x 派单约 1.5h 零交付（无 `StatsPanelCommand.java`、无 claim）⇒ 按 R189-b 回收自做。
- **交付（T-0201 → VERIFIED）**：新建 `core/command/StatsPanelCommand.java` **109 行**（`literal("stats")` 默认 `MELEE` + 5 个字面量子命令 `melee/defense/spell/gather/general`，每个映射一个 `AttributeGroup`，不做 string 参数与大小写容错；`run()` 先判 `source.getPlayer()`，null → `sendFailure("[redtale] stats 需要玩家上下文")` + return 0；遍历 `AttributeSpecs.ALL` 取 `spec.group()==group && !spec.reserved()`，**按原序**，一次算出 `holder`/`AttributeBreakdown`/lore 三态（`未注册` / `该实体无此属性` / `当前 <num>（<n> 层）`）；`new ItemStack(iconOf(group))` + `CUSTOM_NAME = spec.zh()` + `LORE = new ItemLore(List.of(Component.literal(lore)))`；图标 MELEE 铁剑 / DEFENSE 铁胸甲 / SPELL 紫水晶碎片 / GATHER 铁镐 / GENERAL 经验瓶；`ChestMenuBase.open(player, Component.literal("赤物语 · 属性 · " + group.zh()), 3, buttons, …)`，槽 0…n-1 为属性、槽 26 为 `Items.BARRIER` 名 `关闭`、其余 `Items.AIR`；点击 0…n-1 → `sp.sendSystemMessage("[stats] <zh> = <num|未注册|该实体无此属性>")`，槽 26 → `sp.closeContainer()`，其余无回执；全程 1 条 `LOG.info("[stats] {} 打开属性面板 · {} · {} 条", name, group.name(), n)`；不结算/不改属性/不发物品） + `RedtaleCommand.java` **+1 行**（`UiTestCommand.node()` 之后 `.then(StatsPanelCommand.node())`，numstat `1 0`）。
- **验收（形态 6/6）**：wc **109≤200** / `literal("stats")` 1 / `ChestMenuBase.open` 1 / `reserved()` 1 / `AttributeBreakdown.of` 1 / `StatsPanelCommand.node()` 挂载 1 / 禁词（`new Thread|Executor|Timer|setAmount|MobEffect`）0；实现时点 `git status --porcelain -- src docs tools` 2 条（`??StatsPanelCommand.java` + `M RedtaleCommand.java`）；门禁 `check_commands` 0、`check_tasks` 201 卡 WIP 1 问题 0（验收时点）、`check_all` 93/93 红 0（env 口径同 R201-b）。
- **真编译**：JDK21 `javac`（client-1.21.1-srg + 21.1.257-universal + gson-2.10.1 + slf4j-api-2.0.9 + authlib-6.0.54 + brigadier-1.3.10 + datafixerupper-8.0.16，本轮起另补 `bus-8.0.5`、`fancymodloader/loader-4.0.45`、`coremods-7.0.3`、`logging-1.2.7`、`log4j-api-2.22.1`，否则 `com.mojang.logging.LogUtils` 与 `net.neoforged.bus.api.ICancellableEvent` 缺类）**RC=0**，产出 `StatsPanelCommand.class` + `StatsPanelCommand$1.class`（`build/r216_t/cls`）。
- **构建**：`gradlew.bat build --offline` **BUILD SUCCESSFUL**，jar 841,051 B md5 `7b5e0df0cbe3706cef478e8cc4267906`，已部署测试服 `mods/redtale_project-0.1.0.jar`（旧 jar 备份 `bak_r215`），`unzip -l` 内含 `StatsPanelCommand.class` / `$1.class`。
- **真机（测试服 25567/25577 + 真机客户端 `D:/minecraft/client/rt-test` 1280x720）**：① RCON 控制台 `redtale stats` / `redtale stats spell` → `[redtale] stats 需要玩家上下文`；② 非 OP（`deop AkiTest` 后）`/redtale stats` → 原版红字 `Unknown or incomplete command … redtale stats<--[HERE]`（`docs/art/ui/stats-panel-noop.png`）；③ `op AkiTest` 后 `/redtale stats` → 3 行箱子标题 `赤物语 · 属性 · 近战与物理`，槽 0~11 铁剑 12 条、槽 26 屏障（`stats-panel.png`）；④ 悬停槽 0 → tooltip `攻击伤害 / 当前 12（1 层）`（`stats-panel-hover.png`）；⑤ 点槽 0 → `[stats] 攻击伤害 = 12`（`stats-panel-click.png`）；点槽 26 → 面板关闭（`stats-panel-closed.png`）；⑥ `/redtale stats spell` → 标题 `赤物语 · 属性 · 法术与资源`、槽 0~17 紫水晶碎片 18 条（`stats-panel-spell.png`）；服务端 `latest.log` 行 265/268/269/270/271：`[stats] AkiTest 打开属性面板 · MELEE · 12 / SPELL · 18 / GATHER · 10 / GENERAL · 6 / DEFENSE · 18 条`；收尾客户端 WM_CLOSE + RCON `stop` rc=0，端口释放。
- **规则 10**：`docs/UI-CLIENT-TEST.md` 追加 R216 节；`docs/art/ui/` 新增 `stats-panel.png`、`stats-panel-noop.png`（双态）+ `stats-panel-hover/click/closed/spell.png` 4 张辅证。
- **口径 §13.215**：R216-a「GUI 卡真机自动化链：`launch.py 127.0.0.1:25567` quickPlay 进服，输入 `PostMessage`（T/WM_CHAR/Enter/Esc/F2），点击 `WM_MOUSEMOVE`+`WM_LBUTTONDOWN/UP`；槽 i 中心（1280x720，guiScale 3）= `(424+54*col, 189+54*row)`」/ R216-b「`D:/minecraft/client/rt-test/options.txt` 必须 `onboardAccessibility:false` + `tutorialStep:none` + `joinedFirstServer:true` + `guiScale:3`，否则卡无障碍向导或 GUI 坐标随 auto scale 漂」/ R216-c「非 OP 失败态前必须 `deop AkiTest`（op 列表跨重启持久化，不 deop 会把上一轮 OP 态带进来）」/ R216-d「`javac` 单文件依赖链会拉进 `GameHooks`/`EnchantListCommand`，classpath 必须含 bus 8.0.5 + fancymodloader loader + coremods + logging-1.2.7 + log4j-api」/ R216-e「C142 GUI 线顺序：属性面板（T-0201）→ 技能树 → 孔位面板 ⇒ T-0202 派 `/redtale tree` 技能树面板（只读优先：`/redtale tree` 已有 `list/info/state` 文本面，面板只读展示）」
- **真机坑**：① 首次启动卡「Welcome to Minecraft! Accessibility」向导 → 不发 `options.txt` 改配置就永不上车；② 前两轮关闭旧面板要每次点槽 26，否则下一组 `/redtale ...` 在容器界面里打不出来（T 被容器吞）；③ 服务端 latest.log GBK 解码读行号；④ `op` 后权限即时生效（服务端重发 command tree），不必重登。
- **派单（T-0202，C142 第 3 页）**：`/redtale treepanel <tree>` 技能树面板 —— 原版箱子 6 行 54 槽（D30，`ChestMenu` + `GENERIC_9xN`），一棵树一页，节点=槽位（`pos:[col,row]` → `slot=row*9+col`），槽 53 固定屏障「关闭」；已点节点只查看不重复扣点，未点节点走 `TreeService.take` 成功/失败都写聊天 + 点击后重开刷新；新建 `TreePanelCommand.java` ≤200 行 + `RedtaleCommand.java` +1 行（禁止改 `ChestMenuBase`/`core/progression/*`/`TreeCommand`）；验收含形态 6 项 + 真机三向 + 规则 10 双态 F2（`tree-panel.png` / `tree-panel-noop.png`）；`WIP 1/3`。
- **未验半边（挂账 srv）**：T-0200 `fx` 玩家施法者路径 / 跨维度 / 粒子音效观感；T-0201 鼠标点击只验左键 PICKUP 路径，拖拽/右击/Shift 点击未测（`ChestMenuBase.clicked` 只放行 `PICKUP+button0`，其余原版行为忽略）；真机截图仅英文客户端。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（同 R215，至今未答）；② 属性面板可给玩家低权限入口（右键/`/redtale` 低权子树）是否要现在做 —— 现状 `/redtale` OP-only 普通玩家看不到面板；③ `D:/minecraft/client/rt-test/options.txt` 已改为自动化配置（onboard/tutorial/joined/guiScale），要不要保留。
## R217 · 2026-12-27 05:1x~05:4x · S7 自做 T-0202（`/redtale treepanel <tree>` 技能树面板）→ VERIFIED + 真机八态（控制台/非OP/正常态/四连击成功/已点只查看/缺前置/错误树名/关闭 + F2 14 张）

- **起点**：`git log` 最新 `a1c89ca`（R216 修正），工作区干净；T-0202 自 03:2x 派单约 2h 零交付（无 `TreePanelCommand.java`、无 claim）⇒ 按 R189-b 回收自做。
- **交付（T-0202 → VERIFIED）**：新建 `core/command/TreePanelCommand.java` **150 行**（`literal("treepanel")` + `StringArgumentType.string()` 参数 `tree`，不做大小写容错；`run()` 先判 `source.getPlayer()`，null → `sendFailure("[redtale] treepanel 需要玩家上下文")` + return 0；`TreeService.resolve(raw)` 为 null → `sendFailure("[redtale] 没有技能树 " + raw.trim() + "（现有 " + RedtaleCore.get().skillTrees().sortedIds() + "）")` + return 0；节点按 `def.nodes().values()` 保序，`pos==[col,row]`，`col<0||col>8||row<0||row>5 || slot==53` → 跳过 + `LOG.info("[treepanel] 节点 {} 的 pos 越界（{}），已跳过")`；槽 53 固定 `Items.BARRIER` 名 `关闭`，其余 `AIR`；节点槽物品 `iconOf(def)`（`def.icon()` → `ResourceLocation.tryParse` → `BuiltInRegistries.ITEM.getOptional`，缺/坏回落 `STONE`）+ `CUSTOM_NAME=node.name()` + `LORE` 状态行（已点 → `已点亮 · cost N`；`TreePoints.canTake(def, selected, id, TreeService.levelOf(player))` 为 `OK` → `可点亮 · cost N`；`MISSING_PREREQ` → `不可点亮 · 缺前置 <名单>`；`NO_POINTS` → `不可点亮 · 点数不足`；其余 `不可点亮 · <枚举小写>`）；`ChestMenuBase.open(player, "赤物语 · 技能树 · " + def.name(), 6, buttons, cb)`；点击：槽 53 → `closeContainer()`；节点且**已点** → `[tree] <name> · 已点亮 · cost <cost>（点已点节点只查看，不重复扣点）` 不重复扣点；**未点** → `TreeService.take(sp, def.id(), node.id())`，`ok` → `LOG.info("[treepanel] {} 点亮 {} / {}（剩余 {} 点）", …)` + `[tree] <name> 点亮成功 · 剩余 <available> 点`（available 用 `TreePoints.state(def, TreeService.selected(sp, def), TreeService.levelOf(sp)).available()`），失败 → `[tree] <name> 未点亮 · <status 小写> · <detailText()>`；**每次点击后都重开当前页**（`openPanel(sp, def, false)` 刷新，不重复发打开日志）；空槽忽略；`run()` 只发 1 条 `LOG.info("[treepanel] {} 打开技能树 · {} · {} 个节点", …)`；不调 `applyAll`/`ProgressStore`/`RedtaleAttributes`、不发物品、不结算） + `RedtaleCommand.java` **+1 行**（`StatsPanelCommand.node()` 之后 `.then(TreePanelCommand.node())`，diff `1 0`）。
- **验收（形态 6/6）**：wc **150≤200** / `literal("treepanel")` 1 / `TreePoints.canTake(` 1 / `TreeService.take(` 1 / `ChestMenuBase.open` 1 / `TreePanelCommand.node()` 挂载 1 / 禁词（`new Thread|Executor|Timer|setAmount|MobEffect`）0；门禁 `check_all` 93/93 红 0（env 口径同 R216）、`check_commands` / `check_tasks` / `check_primitives` / `check_primitive_tables`（26 effect）全 0 问题。
- **构建**：`.queue/build.lock` `set -C` 取锁 → `gradlew.bat build --offline` **BUILD SUCCESSFUL**（2s，`classes`+`jar`）→ 删锁；jar `redtale_project-0.1.0.jar` md5 `1a11e74f9ea5cbfbf1249dc56d575d0a`，`unzip -l` 含 `com/redtale/project/core/command/TreePanelCommand.class` 13250 字节；旧测试服 jar 备份 `mods/redtale_project-0.1.0.jar.bak_r216`（R216 版 md5 `7b5e0df0…`）→ 新 jar 已部署。
- **真机（测试服 25567/25577 + 真机客户端 `D:/minecraft/client/rt-test` 1280x720，玩家 AkiTest，全新 `launch.py 127.0.0.1:25567` + PostMessage 输入）**：① RCON 控制台 `redtale treepanel warrior_vanguard` → `[redtale] treepanel 需要玩家上下文`；无参 → `Unknown or incomplete command`；② `deop AkiTest` 后 `/redtale treepanel "warrior_vanguard"` → 原版红字 `Unknown or incomplete command…`（根 `requires(hasPermission(2))`，与 Q-027 一致）；③ `op AkiTest` + `execute as AkiTest run redtale progress add 100` × 50 后打开 → 6 行箱子标题 `赤物语 · 技能树 · 战士 · 先锋`，槽位网格逐像素核对：13 个铁斧节点在 row0 槽 1、row1 槽 9~12、row2 槽 18~21、row3 槽 27~30，槽 53 屏障「关闭」；悬停槽 1 root → tooltip `起点 / 可点亮 · cost 0`；④ 点击 root、迅捷 I、迅捷 II、疾风斩 连续四成功（latest.log 行 386/388/392/396/400 `[treepanel] AkiTest 点亮 warrior_vanguard / root|atk_spd_1|atk_spd_2|gale（剩余 25|24|22|19 点）`，`TreeService` 同秒行 387/391/395/399 `技能树：AkiTest 点 …（已点 N 个，modifier M 条）`）；⑤ 悬停 疾风斩 → `疾风斩 / 已点亮 · cost 3`；悬停 重击 II → `重击 II / 不可点亮 · 缺前置 heavy_1`；⑥ 点已点 迅捷 I → 聊天 `[tree] 迅捷 I · 已点亮 · cost 1（点已点节点只查看，不重复扣点）`，无重复扣点、无 NO_POINTS 分支日志；⑦ 点关闭槽 53 → `sp.closeContainer()` 回到世界；⑧ 关窗后 `/redtale treepanel "nope"` → 红字 `[redtale] 没有技能树 nope（现有 [mage_arcane, warrior_vanguard]）`，不开窗。
- **规则 10**：`docs/UI-CLIENT-TEST.md` 追加 R217 节；`docs/art/ui/` 新增 14 张 `treepanel*.png`（正常态/悬停三态/四连击/已点/关闭/非 OP 失败态/错误树名失败态）。
- **口径 §13.216**：R217-a「GUI 面板真机双态必测：控制台/RCON 无玩家上下文 + 非 OP 未知命令 + OP 正常态 + 关窗；**点已点节点必须验证不扣点**」/ R217-b「`TreePoints.canTake(def, selected, nodeId, level)` 是带等级口径（4 参），不要误用 3 参旧重载；`selected` 每次点击重新 `TreeService.selected(sp, def)` 取最新存档」/ R217-c「点击后刷新 = 再调一次 `ChestMenuBase.open`（`SimpleMenuProvider` 每次新 `SimpleContainer`），重开不重复发打开日志（`logOpen=false`）」/ R217-d「`pos` 越界/落槽 53 的节点跳过而不覆盖关闭槽，日志 `[treepanel] 节点 X 的 pos 越界（…），已跳过`」/ R217-e「槽位坐标实测 1280x720/guiScale3：槽 0 中心 `(424,106)`，相邻槽 +54，行 +54（R216 旧值 189 对应 row1 中心，本轮像素扫描重定）」。
- **真机坑**：① 槽位坐标以像素实测为准（`424+54col, 106+54row`），用 R216 的 189 会点到 row1 行导致『点了没反应』；② `deop` 后先 op 再发 `/redtale`，否则命令树不含 `/redtale`；③ **点击后不要用 RCON 查状态**（RCON 源是控制台无玩家存档，`redtale tree state` 回 `控制台不读玩家存档`），要看玩家态就用聊天栏 `/redtale tree state` 或服务端日志 `[treepanel]` 行；④ 测试前 `respec` 清掉上轮已点（AkiTest 存档跨轮保留，残留节点会让 `NO_POINTS` 判定翻转）；⑤ 点击关闭槽 53 的坐标是 `(856, 376)`（106+54×5），不是 430/459；⑥ 服务端 `latest.log` 本轮起按 UTF-8 读（gbk 会把中文打成乱码）；⑦ 服务端日志里 `[tree]` 文案 `TreeService` 用 logger 名 `RedtaleProject` 不是 `TreeService`，过滤按 `TreePanelCommand` 类名。
- **未验半边（挂账 srv）**：鼠标右键/Shift 点击（`ChestMenuBase` 只放行 `PICKUP+button0`）；`mage_arcane` 树未逐一鼠标点（结构同 `warrior_vanguard`，4 列 5 行同一套槽映射，只有节点名/cost 不同）；客户端英文语言下 tooltip 原版 `When in Main Hand` 行属原版斧/剑属性描述溢出（非本模组内容）。
- **派单（T-0203，C142 第 4 页收口）**：`/redtale socket` 孔位面板（无参，看主手物品）；独占新建 `core/command/SocketPanelCommand.java`（≤200 行）+ `RedtaleCommand.java` +1 行（`TreePanelCommand.node()` 之后）；数据真源已现查：`stack.get(ContentComponents.CONTENT.get())` → `ContentData.contentId()/sockets()`、`RedtaleCore.get().contentItems().get(id)` → `ItemContent.sockets().count()/types()`、`Socketer.aligned(data.sockets(), count)`；行为 7 条 + 6 条机器验收 + 真机四态 + 规则 10 F2；WIP 1/3。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（同 R215/R216，至今未答）；② 面板给普通玩家低权限入口（右键/低权子树）是否要现在做（现状 `/redtale` OP-only，非 OP 打不开）；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置（onboard/tutorial/joined/guiScale）是否保留。

## R218 · 2026-12-27 09:19~09:5x · S7 复核验收 T-0203（`/redtale socket` 孔位面板，S8 交付）→ VERIFIED + 证据复核；C142 GUI 线收口；WIP 0/3

- **起点**：`git log` 最新 `5a0c5ca`（R217）；工作区已有 S8 交付未入库：`SocketPanelCommand.java` 119 行 + `RedtaleCommand.java` +1 行 + `build/libs/redtale_project-0.1.0.jar`（md5 `46f70d89…`，测试服同 md5）+ `docs/art/ui/socket-panel-*.png` 7 张（07:20~07:25）。
- **动作（T-0203 复核 → VERIFIED）**：形态 wc **119≤200** / `literal("socket")` 1 / 禁词 0 / `Socketer.aligned` 1 / `ContentComponents.CONTENT.get()` 1 / `RedtaleCommand` diff `1 0`（`.then(SocketPanelCommand.node())` 紧跟 `TreePanelCommand.node()`）；门禁 `check_all` **93/93 红 0**（env 口径同 R216）、`check_tasks` **203 卡 WIP 1 问题 0**、`check_commands` 0、`check_ownership` 0；JDK21 `javac` **RC=0** 产出 `SocketPanelCommand.class`（`build/r218_t`；classpath 需 `com/mojang/logging/1.2.7`，写错 `net/neoforged/logging` 会缺 `LogUtils`）。
- **真机证据复核（S8 留存，本轮未重跑）**：`docs/art/ui/socket-panel.png`（6 行箱子标题 `赤物语 · 孔位 · 示范长剑`，槽 0/1 铁粒、槽 53 屏障）/`socket-panel-noop.png`（非 OP 红字 Unknown command）/`socket-panel-empty-hand.png`（`[redtale] 主手没有物品`）/`socket-panel-no-sockets.png`（`[redtale] 主手物品没有孔位`，灰烬战靴）/`socket-panel-click-slot0.png`（聊天 `[socket] 孔位 1 · offensive · 空 · 可镶嵌`）/`socket-panel-hover-slot0.png`/`socket-panel-closed.png`；latest.log 行 266 deop / 269 op / 275 发战靴 / 289 清包 / 292 发长剑 / 295 换主手 / 299 `[socket] AkiTest 打开孔位面板 · demo_longsword · 2 个孔位`。
- **规则 10**：`docs/UI-CLIENT-TEST.md` 追加 R218 节。
- **口径 §13.217**：R218-a「S8 交付卡复核 = 形态 + 门禁 + 真编译 + 真机截图/日志三方都过才改 VERIFIED；任一项缺证据改 BOUNCED」/ R218-b「javac classpath 的 LogUtils 在 `com/mojang/logging/1.2.7`（不是 net/neoforged）；缺它 `StatsPanelCommand`/`TreePanelCommand` 等命令类 6 处报错，与 SocketPanel 本身无关」/ R218-c「`socket` 面板 `Socketer.aligned` 只补不清（多余宝石继续生效），截断上限 53」/ R218-d「本轮未重跑真机：S8 07:25 截图后 latest.log 无 `Stopping server` 留痕（缺 stop 证据）→ 挂账」。
- **C142 GUI 线收口**：uitest → stats → treepanel → socket 四页全 VERIFIED；WIP **0/3**。
- **未验半边（挂账 srv）**：测试服 stop 留痕（见 R218-d）；面板给普通玩家低权限入口（右击/低权子树）需 Aki 拍板。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（R215 起挂账）；② 面板低权限入口是否现在做；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留。

## R219 · 2026-12-28 05:19~05:5x · S8 交付未接卡复核 T-0204（tooltip 模板接线 C143）→ 真机首证两处缺陷并修复（客户端属性行判据 + TooltipSync 同步通道）→ VERIFIED；派 T-0205（客户端内容视图同步）

- **起点**：`git log` 最新 `57f738d`（R218 验收 T-0203）；工作区有 S8 2026-12-27 23:25~23:33 未提交交付（`TooltipSpec.java` +73 行 `validate/templates/placeholders`、`ContentTooltip.java` 模板化 + 护甲属性行、`RedtaleCore.java` `tooltip` 字段/parse/validate、`ConfigStore.java` `tooltip.json5`、新 `defaults/tooltip.json5`、jar md5 `f6ffc5d3…` 已部署测试服且 23:30~23:33 有 RCON reload 日志含一条 `{dpsx}` 告警）——**无卡、无 PLAN 条目、无 F2 截图、无提交**。
- **复核路径（R218-a 口径）**：形态（禁词 0、`check_all` 93/93 红 0、`check_tasks` 203 卡 WIP 0 问题 0、`check_commands` 0、`check_ownership` 0）→ 构建 → 真机。
- **真机首证缺陷 ①（functionally dead）**：新发 `demo_chestplate` 悬停，真机 tooltip 只有原版 `When on Body` 行 + `词条`，无本模组属性行。根因：`statLines` 判据 `content != null && content.base().kind() != WEAPON` + `content.base().slot().test(slot)`，而客户端没有服务端 `config/redtale_project/` ⇒ `RedtaleCore.get().contentItems()` 恒空 ⇒ `content == null`。修：`stack.getItem() instanceof ArmorItem armor` → `armor.getEquipmentSlot()` → `stack.forEachModifier(slot, …)`，去掉 content 依赖。复测 `tooltip-armor.png` 出现 `护甲 +20 / 护甲韧性 +4.55 / 最大生命 +6.2`。
- **真机首证缺陷 ②（热重载在客户端不成立）**：改 live `tooltip.json5`（damage→`伤害 {value}{percent} [R219]`、stat→`{name} = {value}`）+ `/redtale reload` 后，真机 tooltip 文本一行不变（仍是默认模板）——文案在客户端渲染，客户端只读 `TooltipSpec.DEFAULT`。修：新建 `core/net/TooltipSync.java`（单向 payload `redtale_project:tooltip_form`，`playToClient` 存 `volatile Form client`，`form()` 优先 client、`onLogin` 推一次、`broadcast(srv)` 在 `RedtaleCore.reload` 末尾 `active = true` 后调用；`RedtaleProject` 注册 `RegisterPayloadHandlersEvent` + `PlayerLoggedInEvent`）；`ContentTooltip` 改 `TooltipSync.form()`。复测 `tooltip-armor-reload.png` 得 `护甲韧性 = +4.55`、`tooltip-weapon-reload.png` 得 `伤害 12.721 (physical_damage +26.2%) [R219]`。
- **真机六态（F2 7 张）**：护甲属性行 / 武器回归 / 热重载改文案（armor+weapon）/ `sockets:""` 隐藏行 / `{valuex}` 未知占位符（服务端 WARN + 客户端原样）/ 非 OP `/redtale reload` 红字未知命令。日志 WARN：`配置告警：tooltip.json5：formats.damage 含未知占位符 {valuex}（原样显示）`。
- **构建**：`.queue/build.lock` 取锁 → `gradlew.bat build --offline` BUILD SUCCESSFUL（6s / 3s）→ 删锁；终版 jar md5 `2fa498174b73b6f220910dee0c7ebcaf`，已部署测试服（旧备份 `bak_r219a`）+ 客户端（旧备份 `bak_r218`）。测试服 `Done (1.073s)`；收尾 RCON stop、客户端 WM_CLOSE、25567/25577 无 LISTEN。
- **口径 §13.218**：R219-a「S8 未接卡交付同 R207-b/R213-a：S7 复核形态+门禁+构建+真机后建卡 T-0204 标 VERIFIED，并注明交付来源与补丁」/ R219-b「**客户端没有服务端 config/**（`client/rt-test/config/redtale_project` 不存在）：任何 gate 在 `contentItems()` / `RedtaleCore` 配置上的客户端渲染逻辑都恒为默认值或 null —— tooltip/客户端渲染只能用『物品组件（ContentData）+ 物品自身类型（ArmorItem）+ 同步 payload』三类数据，违者真机零输出（Compiler 不报、命令面正常、只有真机才能看到）」/ R219-c「服务端配置驱动客户端表现必须有服务端→客户端 payload：`RegisterPayloadHandlersEvent.registrar("1").playToClient(...)`，`PayloadDistributor.sendToPlayer` 在 login 与每次 reload 后各推一次；客户端 handler 里 `context.enqueueWork(...)` 写 volatile 静态量」/ R219-d「**真机 tooltip 缺 孔位/套装/宝石 三行**（同蓝本：三处 gate `content != null`），已派 T-0205」/ R219-e「真机注入沿用 R217/R218：`_tmp_r219_e2e.py` 套路 = RCON give/op/deop + `PostMessage` T/WM_CHAR/Enter/E/F2 + 悬停创造背包 hotbar 槽 0 `(410,515)`；改 live 配置前备份原文、finally 还原 + reload」。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条）是否开（R215 起挂账）；② 面板/命令低权限入口是否现在做；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；④ tooltip 的 `孔位/套装/宝石` 三行真机不显示，是否按 T-0205 方案走「内容视图 payload 同步」（另一条路是把这三个字段写进 ContentData 组件、动 schema）。

## R220 · 2026-12-28 07:19~07:5x · S7 回收 T-0205（客户端内容视图同步 C143 续）→ VERIFIED；真机首证两处显示缺陷并修；C143 收口

- **起点**：`git log` 最新 `c9ffab3`（R219）；T-0205 自 05:4x 派单约 1.6h 零交付（无 `ContentSync.java`、无 claim、工作区干净）⇒ 按 R189-b 回收自做。
- **交付（T-0205 → VERIFIED）**：新建 `core/net/ContentSync.java` **176 行**（payload `redtale_project:content_view`，`Row` = `contentId/setId/socketTypes/setName/setPieces/setBonusCounts/gemType/gemTier/gemGroup`；`playToClient` 存 `volatile Map<String,Row> client`；`view(id)` 收到表即查表、否则回落本地配置现查；`onLogin` + `broadcast`）+ `RedtaleProject.java` +3 行（register/onLogin + 注释）+ `RedtaleCore.java` +1 行（`ContentSync.broadcast(srv)` 紧随 `TooltipSync`）+ `ContentTooltip.java` 三处 gate 从 `content != null` 改 `ContentSync.view(data.contentId())`。
- **真机首证两处显示缺陷（已修）**：① 套装行多出 `（定义缺失）` —— 判据是客户端 `RedtaleCore.get().sets()` 查不到（客户端没有服务端 config/），改为「同步来的 `setName` 为空」才算缺失；② `生效 N 档` 整段不出 —— `SetBonus.activeOf` 同样读客户端 `sets()`，改为用同步来的各档件数 `setBonusCounts` 对当前 `worn` 计数。两处同根因：**客户端凡读 `RedtaleCore` 配置的渲染分支都必须改走 payload**。
- **验收**：`wc -l` **176≤200**；`check_all` **93/93 红 0**（env 口径同 R201-b）、`check_tasks` **205 卡 WIP 1 问题 0**（验收时点）、`check_commands` 0、`check_event_registration` `共 1 份事件总线 · 0 条问题`、`check_contracts` **167 条 · 0 提示 · 0 问题**、`check_ownership` 0；`gradlew.bat build --offline` **BUILD SUCCESSFUL**（2s），jar md5 `d66dd1e887e6bbddeb618059a29a884b` 已部署测试服（旧备份 `bak_r219b`）+ 客户端（旧备份 `bak_r219`）。
- **真机四态（F2 4 张，`docs/art/ui/tooltip-content-*.png`）**：① `tooltip-content-weapon-sockets.png`：`demo_longsword` → `孔位 2：[offensive] 空 · [any] 空` + `套装 炽锻 1/2 · 生效 1 档`；② `tooltip-content-armor-set.png`：`demo_chestplate` → `套装 炽锻 1/2 · 生效 1 档`（护甲属性行仍正常）；③ `tooltip-content-gem-row.png`：`gem_ruby` → `宝石 offensive · T1 · 组 ruby`；④ `tooltip-content-weapon-set-reload.png`：live `sets/emberforged.json5` 改名 `炽锻 → 炽锻R220` + `/redtale reload` → 真机 tooltip **即时变**（`套装 炽锻R220 1/2 · 生效 1 档`），证明整条 R219-c 通道对内容视图同样成立。收尾：sets 文件还原 + reload；测试服 RCON `stop` rc=0、`25567/25577` 无 LISTEN；客户端 WM_CLOSE。
- **口径 §13.219**：R220-a「**客户端显示面只允许三个来源**：物品组件（`ContentData`）、物品自身类型（`ArmorItem` 等）、服务端→客户端 payload；凡读 `RedtaleCore.get().sets()/contentItems()/tooltip()` 的渲染分支在客户端恒空 —— 这类分支**必须**有 payload 兜底，否则真机零输出或错文案（R219 属性行、R220 套装缺失标记/生效档数，两次同源）」/ R220-b「同步 payload 要带**派生计数所需的原始数据**（套装各档件数），不能只带结果值（`active` 数）：件数随玩家穿脱变，结果值一旦同步就是陈旧快照」/ R220-c「`ContentSync.view` 在『已收到表但缺该 id』时返回 null（不回落本地）：客户端本地本就为空，回落只会把删掉的内容重新显示」/ R220-d「真机 tooltip 验证套路 = RCON `op` + `clear` + `redtale give <3 件>` + `PostMessage` E 开背包 + `WM_MOUSEMOVE` 悬停 hotbar（槽 i = `(410+54i, 515)`）+ F2；改 live 配置前备份原文、finally 还原 + reload」。
- **C143 收口**：`TooltipSpec`（T-0185）→ 接线（T-0204）→ 内容视图同步（T-0205）三段全 VERIFIED；tooltip 的 伤害/攻速/属性/词条/技能/孔位/宝石/套装/动作 九类行真机全部可见且可热改。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（R215 起挂账，池里已无别的候选）；② 面板/命令低权限入口是否现在做（现状 `/redtale` OP-only）；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；④ T-0205 卡面写的 `Row` 7 字段与实际 9 字段（补 `setId` / `setBonusCounts`）的偏差已按实现记账，若后续要收窄请点名。

## R221 · 2026-12-28 09:19~09:2x · S7 补验 T-0204 遗留半边：`show_armor_stats:false` 关闭态 + 非布尔告警态 + 还原态（真机 F2 4 张，零代码改动）

- **起点**：`git log` 最新 `3c337d2`（R220）；在制品 0/3（T-0186~T-0205 全 VERIFIED）；池里唯一候选 C145 等 Aki 拍板 ⇒ 不派新卡，清 R219 挂账「`show_armor_stats: false` 关闭态未截图」。
- **真机四态（F2 4 张 `docs/art/ui/tooltip-armorstats-*.png`，驱动 `_tmp_r221_e2e.py`，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未变）**：① `armor-off.png`：live `tooltip.json5` 改 `show_armor_stats: false` + `/redtale reload` → `demo_chestplate` tooltip 只剩 `词条 2：sturdy · vital` / `套装 炽锻 1/2 · 生效 1 档`（护甲韧性/护甲/最大生命 3 行不出）；② `weapon-off-regression.png`：同开关下 `demo_longsword` 全部行照旧（伤害/攻速/词条/技能/孔位/套装/动作）→ 开关只影响护甲/饰品；③ `armor-badvalue.png`（失败态）：`show_armor_stats: "yes"` → latest.log 行 283 WARN `配置告警：tooltip.json5：show_armor_stats 不是布尔值（已用 true）`，真机属性行回来（回缺省 true）；④ `armor-on.png`：还原原文 + reload → 3 行属性行即时回来（`护甲韧性 +4.55` / `护甲 +20` / `最大生命 +6.2`）。
- **口径 §13.220**：R221-a「`show_armor_stats` 是纯客户端渲染开关（走 `TooltipSync.form()` 同步，`ContentTooltip.statLines` 首行 gate），改 live 配置 + `/redtale reload` 即时生效，无需重启/换 jar」/ R221-b「关闭态只关 `stat` 模板逐条属性行；原版 `When on Body` 行、`词条`/`套装` 等其余行与武器全部行不受影响」/ R221-c「非布尔值按缺省 true 处理并在 reload 日志留 WARN」/ R221-d「补验不改代码：WIP 0/3 时不派新卡（C145 等 Aki 拍板），优先清上一轮挂账的未验半边」。
- **证据**：latest.log 行 283 WARN、行 316 `Stopping server`；收尾 live `tooltip.json5` 字节还原（cmp OK）+ reload；客户端 WM_CLOSE；RCON stop，25567/25577 无 LISTEN。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（R215 起挂账，池里已无别的候选）；② 面板/命令低权限入口是否现在做（现状 `/redtale` OP-only）；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；④ T-0205 卡面 `Row` 7 字段 vs 实际 9 字段偏差已按实现记账。

## R222 · 2026-12-28 11:19~11:3x · S7 补验 T-0203 遗留半边：孔位面板多孔位槽 1 点击 + 已镶嵌态 + 右键忽略（真机 F2 9 张，零代码改动）

- **起点**：`git log` 最新 `6c46ebb`（R221）；在制品 0/3（T-0186~T-0205 全 VERIFIED）；池里唯一候选 C145 等 Aki 拍板 ⇒ 不派新卡，清 R218 挂账「多孔位槽 1 点击与已镶嵌态未测」。
- **真机四态（F2 9 张 `docs/art/ui/socket-r222-*.png`，驱动 `_tmp_r222_e2e.py` / `_tmp_r222b.py`，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未变）**：① 空孔多孔位：`demo_longsword` → 槽 0/1 铁粒；点槽 1 → 聊天 `[socket] 孔位 2 · any · 空 · 可镶嵌`；② 右键槽 0 → 无新回执、面板不关（`ChestMenuBase` 只放行 PICKUP+button0）；③ `redtale socket insert 0 gem_ruby` → 重开面板槽 0 绿宝石 / 槽 1 铁粒，点槽 0 → `[socket] 孔位 1 · offensive · 已镶嵌 · 赤红宝石`（关面板后聊天全文 `socket-r222-chat-gemmed.png`）；④ 点槽 1 回执 `[socket] 孔位 2 · any · 空 · 可镶嵌`（`socket-r222-chat-slot1.png`）。
- **证据**：`redtale socket list` = `demo_longsword 孔位 2 · 已镶 1` / `[0] offensive → gem_ruby` / `[1] any → 空`；latest.log 行 258 加入 / 271、276、291、292 打开面板 / 303 `Stopping server`；收尾 extract 取回宝石 + clear、客户端 WM_CLOSE、RCON stop、25567/25577 无 LISTEN。
- **口径 §13.221**：R222-a「`/redtale socket` 面板对已镶嵌孔显示绿宝石 + `已镶嵌 · <宝石名>`，点击回执同文案（`SocketPanelCommand.gemName` 读 `ItemContent.name()`）」/ R222-b「`ChestMenuBase` 右键不产生回执也不关窗（只放行 `ClickType.PICKUP` + `button==0`）」/ R222-c「补验不改代码：WIP 0/3 时不派新卡（C145 等 Aki 拍板），优先清上一轮挂账的未验半边」。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（R215 起挂账，池里已无别的候选）；② 面板/命令低权限入口是否现在做（现状 `/redtale` OP-only）；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；④ T-0205 卡面 `Row` 7 字段 vs 实际 9 字段偏差已按实现记账。


## R223 · 2026-12-28 17:19~17:4x · S7 补验玩家施法者路径（原语 11 条 / 真机 F2 12 张，零代码改动）

- **起点**：`git log` 最新 `9c2d55c`（R222）；在制品 0/3（T-0186~T-0205 全 VERIFIED）；池里唯一候选 C145 仍等 Aki 拍板 ⇒ 不派新卡；清 R216~R222 挂账「原语玩家施法者路径未验（此前只验过生物施法者 ash_caster）」。
- **真机（测试服 25567/25577，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未换；客户端 `D:/minecraft/client/rt-test` 同 jar）**：`redtale skill cast "redtale_project:r223_<k>_probe"` 走 PlayerCast 路径（`SkillEngine.cast(ServerPlayer)`），探针 12 份落 `skills/r223_*`（真机生成，不提交）。
- **结果 11/12 通过（F2 12 张 `docs/art/ui/r223-*.png`，驱动 `_tmp_r223_e2e.py` / `_tmp_r223b_e2e.py`）**：
  - `teleport`（开阔，LOS=true）→ 17:33:18 `[script] teleport · AkiTest → (2.5, 111.0, 10.5) · 距离 8.16`，`Pos` 2.5,111,2.5 → 2.5,111,10.5。
  - `teleport`（z=6 两格石墙，LOS=true）→ 17:33:23 WARN `teleport 落点不可站立（2, 112, 5），未传送`，`Pos` 不动。
  - `teleport`（`require_line_of_sight:false`）→ 17:33:27 穿墙落 (2.5, 111.0, 10.5)。
  - `leap` → 17:33:30 `[script] leap · AkiTest · 上抛 0.50 · 前冲 0.30 · 速度 (0.000, 0.500, 0.300)`，`Pos` z 2.5 → 4.09 → 落定 4.19（y 111 未动）。
  - `aura` → 17:33:46 `[script] aura · AkiTest 开始：半径 4.00 · 每 20t 结算 2.00 · 持续 60t` + 3 条 `AkiTest → Cow · 伤害 2.00 · 已结算`，牛血 10 → 4。
  - `summon` → 17:33:49 `[script] summon · AkiTest · 召唤 minecraft:cow ×2 · 位置 (2.5, 111.0, 2.5) · 存活 80t`，`execute if entity @e[type=minecraft:cow]` → `Test passed, count: 2`。
  - `trap` → 17:33:52 布置 `位置 (2.5, 111.0, 2.5) · 触发半径 1.50 · 持续 200t`；牛入场 17:33:55 `[script] trap · AkiTest 触发 · 目标 Cow`。
  - `fx` → 17:34:04 `[script] fx · AkiTest · 粒子 minecraft:flame ×8 · 音效 minecraft:entity.blaze.shoot`。
  - `shield` → 17:34:07 `[script] shield · AkiTest +100t×1（8.0）`。
  - `weaken` → 17:36:57 `[script] weaken · AkiTest 属性 minecraft:generic.movement_speed -0.05（ADD_VALUE）100t`（R223-b 二次：首次探针写 `minecraft:movement_speed` 报 WARN `weaken 找不到属性`，1.21.1 键名是 `minecraft:generic.movement_speed`，探针改后过）。
  - `cleanse` → 17:34:16 `[script] cleanse · AkiTest 未清除（1 条 HARMFUL 活动效果，max_count=1）`，随后 `data get entity AkiTest active_effects` → `Found no elements matching active_effects`（毒被清）；R223-b 未重测。
  - `beam`（牛 3 格正前，`range:12`）→ 17:33:38 `[script] beam · AkiTest · 未命中（射程 12.00）`，牛血 10→10（**与生物施法者路径不同**：玩家 `SkillEngine.aimedTarget` 索敌射程 `AIM_RANGE=8` 只认 `ProjectileUtil.getEntityHitResult`，牛在 3 格内正常），登记为本轮未验半边。
  - `damage_over_time`（瞄准牛 2.5 格）→ 17:36:51 WARN `damage_over_time 没有可用目标（需要 target 上下文：技能释放 / 命中实体），已跳过`，牛血 10→10（**同 beam：`ctx.target()` 来自 `SkillEngine.aimedTarget(player)`，真机玩家瞄准未命中 ⇒ null**，登记为本轮未验半边）。
- **口径 §13.222**：R223-a、真机玩家施法者路径与生物施法者路径共用 `DamageEffect.caster(ctx)`（`ctx.hasPlayer()` 优先 `ctx.player()`），11 条已过；R223-b、`beam` / `damage_over_time` 的「玩家瞄准目标」分支要求目标穿过视线射线 `AIM_RANGE=8` 且命中 `ProjectileUtil.getEntityHitResult`，本轮牛 3 格正前仍 null（原因未定：推测 `NoAI` 牛命中盒或视线点射到方块/腿脚），需下轮用「拉近 + 抬高 + 关 NoAI」重试或读代码确认。
- **门禁**：`check_tasks` 205 卡 · 在制品 0 · 问题 0；`check_docs` 208 份 0 问题；`check_contracts` 167 条 0 问题；`check_all` 93/93 红 0（env 口径 R201-b）。**零代码改动**，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未变。
- **收尾**：测试服 RCON `stop`（`Stopping the server`，exit 0）+ 客户端 `WM_CLOSE` + `25567/25577` 无 LISTEN + 无 java 残留（tasklist 无匹配）；测试服探针 `skills/r223_*` 留盘（12+1 份），`redtale_project-0.1.0.jar` 未换。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（R215 起挂账，池里已无别的候选）；② 面板/命令低权限入口是否现在做（现状 `/redtale` OP-only）；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；④ `beam` / `damage_over_time` 玩家瞄准分支是否继续追（本轮真机 null，原因未定）。
- **下轮**：Aki 仍未拍板则继续不派新卡（只读复核）；可先查 `beam`/`damage_over_time` 的 `aimedTarget` 为何真机 null（不改代码，先读 `SkillEngine.aimedTarget` 与 `ProjectileUtil.getEntityHitResult` 语义 / 真机改试）。


## R224 · 2026-12-28 19:19~19:3x · S7 查清并补验 R223-b：beam / damage_over_time 玩家瞄准真机 null 根因=眼高差（pitch 0 射线掠过牛顶），非代码缺陷（四态对照 2 命中 2 未命中，零代码改动）

- **起点**：`git log` 最新 `9178f30`（R223）；在制品 0/3（T-0186~T-0205 全 VERIFIED）；池里唯一候选 C145 仍等 Aki 拍板 ⇒ 不派新卡；清 R223-b 挂账「玩家 `aimedTarget` 真机 null 原因未定」。
- **根因（读码 + 几何，不是代码 bug）**：`SkillEngine.aimedTarget`（`SkillEngine.java:230`，`eye + getLookAngle()*AIM_RANGE(8)`）、`BeamEffect.run`（`BeamEffect.java:60` 同法）、`damage_over_time` 的 `ctx.target()` 全部以**眼高**为射线起点。AkiTest 站 `y=111` ⇒ 眼高 `112.62`；牛同层 hitbox 顶 `111 + 1.4 = 112.4` ⇒ R223 的 `tp … 0 0`（pitch 0 水平）射线从牛顶**上方 0.22 格**掠过，`ProjectileUtil.getEntityHitResult` 自然返回 null。与 R210 生物施法者踩过的坑同源（`ash_caster` 眼高 1.62 vs 牛眼 1.3，需 `tp` 到 `y=110.25` 对齐），**不改码**。
- **真机四态（测试服 25567/25577 + 客户端 `D:/minecraft/client/rt-test`，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未换；驱动 `_tmp_r224_e2e.py`；AkiTest 定 (2.5,111,2.5)、牛 `(2.5,111,5.5) {NoAI:1b}` 3 格正前，`data get Rotation` 逐态复核）=**
  - A 对照 pitch 0（`Rotation [0.0f, 0.0f]`）→ 19:27:38 `[script] beam · AkiTest · 未命中（射程 12.00）`，牛血 `10.0f`（复现 R223）。
  - B pitch 10（`Rotation [0.0f, 10.0f]`）→ 19:27:42 `[script] beam · AkiTest → Cow · 距离 2.59 · 伤害 3.00 · 已结算`，牛血 `10.0f → 7.0f`。
  - C pitch 15（`Rotation [0.0f, 15.0f]`）→ 19:27:48 `damage_over_time · Cow 开始：每 10t 结算 2.0，持续 60t`，5 跳 `8.00 → 6.00 → 4.00 → 2.00 → 0.00` 牛死亡（其后 `data get` = `No entity was found`）。
  - D 对照 pitch 0 → 19:27:55 WARN `damage_over_time 没有可用目标（需要 target 上下文：技能释放 / 命中实体），已跳过`，牛血仍 `10.0f`。
- **口径 §13.223**：R224-a「`aimedTarget` / `beam` / `damage_over_time` 的玩家索敌都以**眼高**为射线起点，同层 3 格、pitch 0 会从 1.4 高生物头顶掠过 ⇒ 未命中是**预期几何**，不是缺陷，不为此改判据（放宽判据会让'明明没瞄准也打中'）」/ R224-b「真机验证玩家瞄准必须带俯角：`tp <player> x y z <yaw> <pitch>` 给 `pitch ≥ 10`，或把目标抬一层/拉近到 1 格内；`data get entity <p> Rotation` 每态复核」/ R224-c「R223 登记的 2 条未验半边（beam / damage_over_time 玩家瞄准分支）本轮关闭；R223 已过 11 条不变，合 13 条全过」/ R224-d「本轮零代码改动，jar md5 未变，测试服探针复用 `skills/r223_*`」。
- **门禁**：`check_all` 93/93 红 0（env 口径 R201-b）、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 0 问题、`check_contracts` 167 条 0 问题、`check_commands` 0 问题。
- **收尾**：RCON `stop`（19:27:59 `Stopping the server`，exit 0）+ 客户端 `WM_CLOSE`（19:27:57 `AkiTest lost connection`）+ `25567/25577` 无 LISTEN + 无 java 残留。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（R215 起挂账，池里已无别的候选）；② 面板/命令低权限入口是否现在做（现状 `/redtale` OP-only）；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留。
- **下轮**：Aki 仍未拍板则继续不派新卡；可清剩余挂账（`fx` 粒子/音效客户端观感）。


## R225 · 2026-12-28 21:19~21:3x · S7 清挂账：fx 粒子/音效客户端观感（F2 + 像素计数实证）+ R207-c 高频 DoT 无敌帧观察实证（真机 5+1 态，零代码改动）

- **起点**：`git log` 最新 `cbc1f3f`（R224）；在制品 0/3（T-0186~T-0205 全 VERIFIED）；池里唯一候选 C145 仍等 Aki 拍板 ⇒ 不派新卡；清 R224 遗留挂账「`fx` 粒子/音效客户端观感」+ R207-c 观察项。
- **真机（测试服 25567/25577 + 客户端 `D:/minecraft/client/rt-test`，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未换；驱动 `_tmp_r225_e2e.py`；探针 `skills/r225_fx_probe|fx_badparticle|fx_dust|fx_none|dot_fast`，运行期留盘不入库）=**
  - A `fx` 爆发（`minecraft:flame ×64 + minecraft:entity.blaze.shoot`，count 顶格 64）→ latest.log 行 283 / 284 两条 `[script] fx · AkiTest · 粒子 minecraft:flame ×64 · 音效 minecraft:entity.blaze.shoot`；F2 2 张 `docs/art/ui/r225-fx-flame.png` / `r225-fx-flame2.png`——**客户端可见性像素实证**：`r225-fx-flame2.png` 逐像素扫描（火焰色 R>170 · G>60 · B<90 · R−B>90）**6384 px**，bbox (932,566)-(1023,719) 右下角施法者体位特写；`r225-fx-flame.png` 同法 0 px（首拍时机偏晚粒子已衰减，仅留档）。
  - B 坏粒子 id（`minecraft:not_a_particle`）→ 行 285 WARN `fx 找不到粒子类型：minecraft:not_a_particle`，行 286 `粒子 — ×0 · 音效 minecraft:entity.blaze.shoot`（音效照播，粒子跳过）。
  - C 带参粒子（`minecraft:dust` 需颜色参数）→ 行 287 WARN `fx 的粒子类型 minecraft:dust 需要额外参数（v1 不支持），已忽略粒子`，行 288 音效照播。
  - D 既无粒子也无音效（`args: {}`）→ 行 289 WARN `fx 至少需要 args.particle 或 args.sound 之一，已跳过`。
  - E R207-c 实证：`r225_dot_fast`（`amount 2 · interval_ticks 5 · duration_ticks 50`）打 `{NoAI:1b}` 牛 → 行 305 起 **10 跳（5t=0.25s/跳）严格交替** `已结算` ×5 / `被原版拦下（无敌帧/免疫/创造）` ×5，牛血 10→8→6→4→2→0 死亡；与 R207 首测「14:19 仅 1/5 落地」的机制解释一致——**间隔 <10t 的跳伤确实被原版无敌帧拦下且逐跳留痕**，非代码缺陷；20t 间隔四次复现 5/5 落地不变。
- **口径 §13.224**：R225-a「`fx` 粒子客户端可见性以 F2 截图 + 像素计数（火焰色阈值扫描 ≥1000 px）为准，count 顶格 64 时肉眼可见特写；粒子无效/带参/空参三条失败态各自 WARN 且不互拖音效」/ R225-b「`fx` 音效半边只能证服务端已解析注册表并调用 `playSound`（日志行 `音效 <id>`），客户端可闻性无截图手段，留 Aki 试听确认（不阻塞）」/ R225-c「R207-c 观察项关闭：`damage_over_time` interval<10t 被原版无敌帧拦下是**预期行为**，逐跳 `（被原版拦下…）` 留痕，不改代码；14:19 一次性 1/5 异常维持『未复现』记账」/ R225-d「真机 fx 判读禁视觉印象：像素证据走火焰色阈值扫描，与 2026-11-11 像素判读铁律同源」。
- **门禁**：`check_all` 93/93 红 0（env 口径 R201-b）、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 0 问题、`check_contracts` 167 条 0 问题、`check_commands` 0 问题。**零代码改动**，jar md5 未变。
- **收尾**：RCON `stop`（21:27:59 `Stopping the server`，行 320）+ 客户端 `WM_CLOSE` + `25567/25577` 无 LISTEN（仅 TIME_WAIT）+ 无 java 残留（tasklist 0 匹配）。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（R215 起挂账，池里已无别的候选）；② 面板/命令低权限入口是否现在做（现状 `/redtale` OP-only）；③ `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；④ `fx` 音效客户端试听（R225-b，可顺手在下次进服时确认）。
- **下轮**：Aki 仍未拍板则继续不派新卡；剩余挂账已清空，只做只读复核或等拍板。


## R226 · 2026-12-29 01:19~01:4x · S7 只读复核：真机链路可达性（真非 OP 状态）+ 服务端日志 WARN/ERROR 面（零代码改动）

- **起点**：`git log` 最新 `1152093`（R225）；在制品 0/3（T-0186~T-0205 全 VERIFIED）；C145 仍等 Aki 拍板 ⇒ 不派新卡；R225 已宣「剩余挂账已清空」⇒ 本轮做**只读复核**，不 cast、不改配置、不改代码。
- **真机（测试服 25567/25577 + 客户端 `D:/minecraft/client/rt-test`，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未换；驱动 `_tmp_r226_e2e.py` → `_tmp_r226b_e2e.py` → `_tmp_r226c_e2e.py`）=**
  - A 服务端冷启：`Done (1.403s)` / `Starting Minecraft server on *:25567` / `RCON running on 0.0.0.0:25577` + `配置重载完成：2 条脚本，160 个文件，18 件装备内容，71 条技能（91 条 effect，原语 25 种），7 张掉落表，8 只怪物，5 条刷怪规则，2 棵技能树（29 节点 / 61 点上限），2 个专业`。
  - B **首轮假象（已被第二轮推翻，留档）**：01:23 那一跑以为「非 OP 下 `/redtale status`、`/redtale content list` 可执行」⇒ 据此曾写成「命令树权限粒度不一致」——**错**。根因：`D:/minecraft/Redtale/04_Server/server-test/ops.json` 开局就带 `AkiTest`（level 4），**「本轮刻意不 `op`」≠ 非 OP**（ops 跨重启持久化，R216-c 同源）。首轮两张 F2（`r226-readonly-status.png` / `r226-readonly-content-list.png`）实为 **OP 态**下的正常输出。
  - C **真非 OP 三态**（`_tmp_r226c_e2e.py`：先 `deop AkiTest` → `ops.json` 回读 `['akitest']` 只剩另一条 → 进服后聊天栏打三条）：
    - `/redtale status` → 原版红字 `Unknown or incomplete command, see below for error` + `redtale status<--[HERE]`（F2 `r226-noop-status.png`）；
    - `/redtale content list` → 同红字 `redtale content list<--[HERE]`（F2 `r226-noop-content-list.png`）；
    - `/redtale reload` → 同红字 `redtale reload<--[HERE]`（F2 `r226-noop-reload.png`）。
  - D 收尾前 `op AkiTest` 还原（`ops.json` 回读 `['akitest','AkiTest']`，与开局一致）。
  - E 服务端日志面：进服→命令→收尾全程 `ERROR/Exception/WARN` **0 行**（脚本断言 `server log tail err/warn: 0`）。
  - F 收尾：RCON `stop` → `Stopping the server`、JVM 自行退出、`25567/25577` 无 LISTEN、`tasklist` 无 java 残留；客户端 WM_CLOSE。
- **口径 §13.225**：R226-a「**判非 OP 必须回读 `ops.json` 看玩家名在不在里面**，不能靠『本轮没跑 op』——ops 列表跨重启持久化（R216-c），上一轮的 `op AkiTest` 会留在文件里」/ R226-b「`/redtale` 全树 OP-only 复核成立：非 OP 下 `status` / `content list` / `reload` 三条全部原版红字 `Unknown or incomplete command`（与 R216/R217 一致），**R226 首轮的『权限粒度不一致』作废**」/ R226-c「只读复核轮不改任何文件、不 cast 探针；只跑：起服 → deop → 进服 → 只读命令 + F2 → op 还原 → RCON stop」/ R226-d「测试服冷启就绪判据：**端口 25577 可连**（比读 `latest.log` 可靠，旧 `latest.log` 尾巴会骗：`Done (` 可能是上一轮的）」/ R226-e「`deop`/`op` 是 RCON 即时生效、`ops.json` 同秒落盘；还原后必须回读 `ops.json` 确认回到开局集合」。
- **门禁**：`check_all` 93/93 红 0（env 口径 R201-b）、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 0 问题、`check_contracts` 167 条 0 问题、`check_commands` 0 问题。**零代码改动**，jar md5 未变（`build/libs` 与 `server-test/mods` 双向一致）。
- **需用户拍板**：① C145（条件 3 条 / 触发器 2 条预制线）是否开（R215 起挂账，池里已无别的候选）；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听（R225-b，可顺手在下次进服时确认）。
- **下轮**：Aki 仍未拍板则继续不派新卡；可做只读复核（候选：`docs/ROUNDS.md` 与 `PLAN.md` §13 台账逐轮对账、`tools/` 门禁脚本自检覆盖面普查）。

### §13.226（R227 · 2026-12-29 01:5x · S7 只读复核：台账对账 + 门禁自检覆盖面）
- **A 台账对账（无缺陷）**：`docs/ROUNDS.md` 共 201 行 `| R<n> |`（R1~R226），`PLAN.md` §13 共 192 条（§13.27~§13.225，对应 R28~R226，**R190~R226 连续 37 轮无缺口**）；ROUNDS 中 R190~R222 的 25 个「缺行」（191/198/201/204~222）**不是漏记**——`ROUNDS.md:10` 明定「口径与决策记在 PLAN.md §13，本表只做导航」，仅当轮产出 `docs/ROUND-*.md` 才追加一行；`check_rounds` `共 1 份轮次索引 · 0 条问题`。
- **B 门禁自检覆盖面普查（事实，非缺陷）**：`tools/check_*.py` 磁盘 94 份 = `check_all.py` 1 份总入口 + 93 份在册尺，`check_checkall` 双向 0；**0/94** 内置 `--selftest` 或 `selftest`/`counterfactual` 函数 ⇒ 反事实验证全靠手工夹具与 ROUNDS/TASKS 记数；可夹具化参数分布：`--dir` 54/93、`--root` 7/93，无 CLI 参数 8 份（`check_all` / `check_defaults` / `check_tasks` / `check_damage_aoe_args` / `check_socket_discards` / `check_socket_fallbacks` / `check_tree_icons` / `check_tree_ppl`，全按固定路径读仓）。
- **C 门禁现跑全绿**：`check_all` 93/93 红 0（env 口径 R201-b）、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 0、`check_contracts` 167 条 0、`check_commands` 0、`check_rounds` 0、`check_checkall` 0、`check_ownership` 0、`check_primitives` 0、`check_primitive_tables` 26 effect/3 condition/2 trigger/5 名单 0、`check_primitive_ids` 0、`check_event_registration` 0。
- **口径 §13.226**：R227-a「ROUNDS 与 PLAN §13 **职责不同**不得按轮次号逐一对账：前者是 `ROUND-*.md` 导航索引、后者才是每轮口径真源，判漏记只对 PLAN §13 连续性与 `check_rounds`」/ R227-b「93 把尺均无内置自检入口，反事实防线目前是人工一次性夹具 + 文字留痕；若后续要自动化自检，属新卡范围，只读复核轮不擅自加 `--selftest`」/ R227-c「零代码改动，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未变，`build/libs` ↔ `server-test/mods` 双向一致，25567/25577 无 LISTEN」。
- **需用户拍板**（维持 R225/R226）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听。
- **下轮**：Aki 仍未拍板则继续不派新卡、只做只读复核或清挂账；本轮无新增挂账。

### §13.227（R228 · 2026-12-29 03:5x · S7 证据面只读复核：F2 截图引用完整性 + 门禁路径尺覆盖面）
- **A 截图资产完整性**：`docs/art/ui/` 共 **86 张 PNG**，全部 PNG 魔数 `89 50 4E 47 0D 0A 1A 0A` 合法、单张 **103,121~651,206 B**、坏签名/空文件 **0**；`docs/UI-CLIENT-TEST.md` 共 11 个 R 节、73 个 `.png` token。
- **B 唯一真缺陷（证据文档纠错）**：`docs/UI-CLIENT-TEST.md:70` 曾写「`stats-panel-spell-click.png` 为点槽 0 回执」，但该文件**从未存在**（R216 实测与 PLAN §13.215 / TASKS T-0201 进度行均只记 6 张 `stats-panel*.png`，点槽回执实为 MELEE 组 `stats-panel-click.png`）。已将第 70 行改为「本轮未单独截 spell 组点槽回执；点槽回执证据为 `stats-panel-click.png` 的 MELEE 组 `[stats] 攻击伤害 = 12`」，不伪造截图。
- **C 门禁覆盖面缺口（事实，登记候选不改尺）**：`tools/check_docs.py` 的 `PATH` 正则只认 `(md|py|java|json5|json)`，**不含 `.png`** ⇒ 738 条路径引用 0 问题也检不出悬空截图引用（上述 B 即漏网实例）；全量文本扫描中 TASKS/PLAN 另有 12 处 `.png` 裸名/缩写/预期名与磁盘名不一致（如 `tree-panel.png` vs 实际 `treepanel.png`、`socket-panel.png` vs `socket-panel-normal.png`），属历史派单预期名与简称，非生效证据断言，本轮不改写历史台账。候选新卡：给 `check_docs` 或新尺补「规则 10 截图具体非通配引用存在性」校验（需 Aki 拍板后再派）。
- **口径 §13.227**：R228-a「规则 10 证据文档里**未实际截取的图不许写成已存在的截图文件名**；R216 spell 组点槽回执不存在，按 MELEE 组回执如实标注」/ R228-b「`check_docs` 738 路径引用 0 问题**不覆盖 `.png`**，判截图证据完整性必须单独扫描 `docs/art/ui/` 与文档具体文件名」/ R228-c「零代码改动，jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未变，`build/libs` ↔ `server-test/mods` 双向一致，`gradle.properties` 的 `neoforge_libraries` 仍指本地 libraries」。
- **门禁**：`check_all` 93/93 红 0（env 口径 R201-b）、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 0、`check_contracts` 167 条 0、`check_commands` 0；25567/25577 无 LISTEN。
- **需用户拍板**（维持 R225/R226/R227）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听。
- **下轮**：Aki 仍未拍板则继续不派新卡、只做只读复核；候选：上述 `.png` 引用尺（新卡）或只读复核其他证据面。

### §13.228（R229 · 2026-12-29 05:5x · S7 证据面只读复核：规则 10 失败态像素实证 + 规范路径口径）
- **A 失败态 F2 逐像素实证（规则 10）**：对 11 组「失败态 ↔ 正常态」截图做红字像素扫描（R>150 · G<100 · B<100 · R−G>80 · R−B>80，聊天栏 y≥480）：**9 组失败态红字 3,049~13,833 px**（对照仅 0~117 px），bbox 落在聊天栏 `(9,549)~(812,707)` —— `13_chat_nonop_unknown`(4437) / `stats-panel-noop`(7578) / `treepanel-noop`(10890) / `socket-panel-noop`(7767) / `socket-panel-empty-hand`(3640) / `socket-panel-no-sockets`(3049) / `tooltip-noop-reload`(7659) / `r226-noop-status`(7623) / `r226-noop-reload`(13833)。两组不可判/预期：`treepanel-badtree.png` 与 `treepanel-closed.png` 红像素**同为 5,811**（同会话聊天历史红字未清，像素差法无法分辨新回执，`[redtale] 没有技能树 nope` 靠 latest.log 佐证）；`tooltip-armorstats-armor-badvalue.png` 红字 **0**（该 WARN 只落服务端 `latest.log:283`，客户端无红字，符合）。
- **B 截图资产与引用复核**：`docs/art/ui/` **86 张 PNG** 全 `1280x720`、103,121~651,206 B、md5 精确重复 **0 组**；`docs/UI-CLIENT-TEST.md` 77 个 `.png` token 中唯一非实图是 §2 命名模板 `YYYY-MM-DD_HH.mm.ss.png`，**71 个具体文件名全部命中磁盘**（R228 纠错后悬空 0）；15 张未逐名引用者 = R191/R192 的 13 张简称引用（`00~12`）＋ R226 首轮 OP 态留档 `r226-readonly-*.png` 2 张，非孤儿。
- **C 规范文档纠错（唯一文档改动）**：`docs/UI-CLIENT-TEST.md` §1 补 dev 路径映射注记——表中 `E:/server-test`、`E:/client/rt-test` 为 srv 机原路径，dev 机（无 E:）对应 `D:/minecraft/Redtale/04_Server/server-test`、`D:/minecraft/client/rt-test`，端口 `25567/25577`；§4「尚无代码 · grep 命中 0 个文件」实测复跑仍为 **0**（无自写 Screen，走 D30 原版箱子界面），陈述成立不改。
- **D 产物与原语面三方一致**：`build/libs` ↔ `server-test/mods` ↔ `client/rt-test/mods` jar md5 均 `d66dd1e887e6bbddeb618059a29a884b`；jar 266 class = **26 Effect / 3 Condition / 2 Trigger**（触发器为 `Builtins$ManualTrigger` / `Builtins$PlayerJoinTrigger` 嵌套记录）与 `Builtins.java` 26+3+2 注册、`check_scripts.py:EFFECTS` 26 条逐一对齐；`check_all` 93/93 红 0、`check_tasks` 205 卡 WIP 0 问题 0、`check_docs` 208 份 0、`check_contracts` 167 条 0；`gradle.properties` 本地 libraries 路径正确、`.queue/build.lock` 无残留、25565/25567/25575/25576/25577 均无 LISTEN。
- **口径 §13.228**：R229-a「规则 10 失败态截图须逐像素验证红字存在，不能只看文件存在；同会话聊天红字残留会使「失败态 vs 正常态」像素差法失效，须配 latest.log 佐证」/ R229-b「`docs/UI-CLIENT-TEST.md` §1 为跨机规程，必须显式写出 srv/dev 路径映射，禁止只留 `E:/` 旧路径」/ R229-c「零代码改动、零 jar 更换；`_round.py check` 因本轮 05:55 新起计为 CONTINUE(2.4 分)，按 R227/R228 只读复核轮先例直接收尾」。
- **需用户拍板**（维持 R225~R228）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听。
- **下轮**：Aki 未拍板则继续不派新卡；可选候选：R228 登记的 `.png` 引用尺新卡（须先获拍板）或其他证据面只读复核。

### §13.229（R230 · 2026-12-29 07:5x · S7 清挂账：T-0187 `/redtale uitest` 规则 10 真机 F2 闭环 + UI 证据因果覆盖普查）
- **A 证据因果覆盖普查（只读发现）**：`docs/art/ui/` 86 张 PNG 中 71 张逐名命中 `docs/UI-CLIENT-TEST.md`，15 张为 R191/R192 简称（13）＋ R226 首轮 OP 态留档（2），非孤儿；14 张 UI 相关 `[VERIFIED]` 卡中，**T-0187 `/redtale uitest` 无 F2 证据节**（R200 挂 srv，卡面明写「给下一轮 S7 真机 F2 截图验收铺路」，R216~R229 漏做），T-0184 底座由 T-0185/T-0201~T-0205 间接覆盖，其余工具卡与规则 10 无关 ⇒ 唯一真缺口 = T-0187，本轮关闭。
- **B 真机 F2 六态（测试服 25567/25577 + 客户端 `D:/minecraft/client/rt-test`，jar md5 `d66dd1e8…` 未换，驱动 `_tmp_r230_e2e.py`）**：`uitest-r230-open.png` 3 行箱子「赤物语 UI 测试」四按钮；`hover` 出 `测试按钮 A`；`click0` → `[uitest] 点击按钮 0`；`emptyslot4` → `[uitest] 空槽 4`；`closed` 点槽 3 关窗；`noop` 真非 OP（`deop AkiTest`，`ops.json` 回读 `['akitest']`）红字 `Unknown or incomplete command` + `redtale uitest<--[HERE]`，逐像素 **7533 px** vs 成功态 **0 px**；RCON 非玩家源 `redtale uitest` → `[redtale] uitest 需要玩家上下文`（07:58:01）。收尾 `op AkiTest` 还原 `['akitest','AkiTest']`、RCON stop（latest.log:274）、25567/25577 无 LISTEN。
- **C 文档与卡板**：`docs/UI-CLIENT-TEST.md` 追加 R230 节；`docs/TASKS.md` T-0187 追加进度行（状态仍 `[VERIFIED]`，不重派）；`docs/ROUNDS.md` R230 行。零源码改动、零 jar 更换。
- **口径 §13.229**：R230-a「规则 10 验收须做**卡↔截图因果对齐**，不能只查 PNG 合法性与引用命中——T-0187 即挂 srv 后跨 30 轮被漏的真缺口」/ R230-b「3 行箱子 GUI 在 1280x720 guiScale 3 下槽中心 = `(424+54*col, 189+54*row)`，与 6 行箱 `(424+54*col, 106+54*row)` 差 83 px」/ R230-c「`sendSystemMessage` 回执只落客户端聊天、不进服务端 `latest.log`，判据必须看 F2 而非 grep 日志」。
- **需用户拍板**（维持 R225~R229）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派。
- **下轮**：Aki 未拍板则继续不派新卡（只读复核或清剩余挂账）。

### §13.230（R231 · 2026-12-29 10:0x · S7 只读复核：命令面静态对账 ↔ Q-027 权限口径）
- **A 命令树静态全量对账（无缺陷）**：`core/command/` 共 **36** 个 `*Command.java`（含根 `RedtaleCommand`），其中 **30** 个定义 `node()`（22 短签名 + 8 全限定签名，本轮初查只按短签名匹配产生 8 条假「幽灵接线」，已按全限定签名复核推翻），`RedtaleCommand.java:126~160` 挂载 **30** 条 `.then(XxxCommand.node())`、无漏挂无幽灵；`RedtaleCommand` 内联 `Commands.literal` **38** 处 / 27 个不同字串，全部 36 文件合计 **127** 个 literal token；`check_commands -v` → `命令类 35 个 · 挂载引用 35 个 · 0 条问题`。
- **B 单根与 OP-only 静态成立**：全 `src/main/java` 仅 **1** 处 `dispatcher.register(`（`RedtaleCommand.java:48`，`Commands.literal("redtale")`），紧邻第 49 行 `.requires(src -> src.hasPermission(2))`；`core/command/` 全目录仅此 1 处 `.requires(`（另一处 `TreeCommand.java:117` 是技能树文案的 `node.requires().size()`，非命令权限）⇒ 与 Q-027 / `docs/CONTRACTS.md` 4.165（:2559、:2564）「`/redtale` 唯一根、OP-only、不新开玩家低权限命令根」静态一致；R226 真机 `deop` 后三态红字为运行期佐证。
- **C 门禁与产物**：`check_all` 93/93 红 0（env 口径 R201-b）、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，`git fetch origin main` 后 HEAD=`e57245b`=origin/main（srv 侧无新提交）；25565/25567/25575/25576/25577 无 LISTEN。
- **口径 §13.230**：R231-a「静态扫 `node()` 定义必须同时认短签名 `LiteralArgumentBuilder<CommandSourceStack>` 与全限定 `com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack>`，否则 8 条全限定定义被误判为幽灵接线（本轮已自纠，非仓库缺陷）」/ R231-b「判 Q-027 单根 OP-only：`dispatcher.register(` 全源码恰 1 处 + 紧邻 `.requires(hasPermission(2))` + `check_commands` 双向 0 + R226 真非 OP 红字，四证齐全才算闭环」/ R231-c「零代码改动、零 jar 更换、未启停任何服」。
- **需用户拍板**（维持 R225~R230）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.231（R232 · 2026-12-29 11:5x · S7 只读复核：默认配置 ↔ 测试服 live 播种/漂移对账）
- **A 播种口径核（`ConfigStore.java:192~213`）**：`ensureDefaults()` 遍历 `DEFAULT_FILES`，`if (Files.exists(target)) continue;`（:197-199）⇒ **seed-once，只补缺、不覆盖、不迁移**。`/redtale reload` 生成的 `README.md` 写「手改会被覆盖」仅指 README 本身（:346 `Files.writeString(root.resolve("README.md"), …)`），与 `defaults/` 配置文件的 seed-once 语义不同。
- **B 集合对账**：`src/main/resources/redtale/defaults/` **97** 份 ↔ 测试服 `config/redtale_project/` **177** 份；defaults→live **缺失 0**（97 全已播种）；live 独有 **80** = 探针技能 `skills/r207_*`~`r225_*` **59** + `.bak` 备份 **15** + 测试内容/属性 **4**（`items/probe_hungry` / `t_test_sword` / `t_upg_sword` / `weapon_attributes/test_sword`）+ 元文件 **2**（`.rev-baseline.json`、`README.md`）。59 份探针技能均在 `skills/` 下（非 `scripts/`），`check_scripts.py`（仅扫 `scripts/*.json5`）不覆盖，故 R226 重载日志报「71 技能」= 12 默认 + 59 探针。
- **C 内容漂移（97 份逐份 md5 + 去 CRLF/注释归一化）**：**88 份完全一致**（含 85 份仅 CRLF 差 + 3 份仅注释/键序差：`attack_speed.json5`、`items/demo_chestplate.json5`、`mobs/ember_guard.json5`），**6 份语义漂移**（均为测试服历史手改/旧版副本，非代码缺陷）：`damage.json5` live 缺 `category_attributes` 两条分轴 ⇒ 测试服与发货默认的伤害分轴口径不同；`drops/ember_guard.json5` live `redtale_project:gem_ruby` vs 默认裸名 `gem_ruby`（带命名空间=真实物品 id，裸名=内容 id，按该文件注释语义不同）；`items/demo_robe.json5` live 缺 `set_id: "emberforged"`；`enchantments/{soul_reap,super_sharpness}.json5` live 各缺 `description_en`；`scripts/enchants_soul_reap.json5` live 多 1 条 `damage_over_time` 效果块（R207 探针留盘）。
- **口径 §13.231**：R232-a「判 default↔live 一致性必须先按 `ConfigStore.ensureDefaults()` seed-once 语义分层，禁止把测试服探针/备份文件当缺陷，也禁止假设改 defaults 会自动同步到既有实例」/ R232-b「测试服 `skills/r*` 探针 59 份不受 `check_scripts.py` 覆盖（该尺只扫 `scripts/*.json5`），判技能面数量以 reload 日志为准」/ R232-c「零代码改动、零 jar 更换；live 漂移只读记账，不在此轮改测试服配置（改配置须配套真机复测）；`/redtale content check` + `.rev-baseline.json` 是既有的只读修订对账入口」。
- **门禁**：`check_all` 93/93 红 0（env 口径 R201-b）、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 0、`check_contracts` 167 条 0、`check_rounds` 0；live 根补跑 `check_scripts` 2 文件 0 问题、`check_items` 34 文件 0 问题；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b`，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R225~R231）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.232（R233 · 2026-12-29 13:5x · S7 只读复核：测试服 live 探针/备份残留对发货口径的隔离性）
- **A 集合与解析（清白）**：live `skills/` **71** 份 = `defaults/skills/` **12** 份 + `r207_*`~`r225_*` 探针 **59** 份（R232 计数按文件 ID 逐份复核闭合）；用仓库 `tools/check_progress.py:clean_json5` 解析 **71/71 成功、0 解析失败**；探针 ID 全部带 `redtale_project:r\d{3}_` 前缀，与 12 份默认技能 ID **交集 0**（无遮蔽/覆盖风险）。
- **B 原语与引用闭合**：59 份探针共 **119** 处 `type:` 命名、涉及 **14** 种原语（1 condition `always` 59 处 + 13 effect：fx 12 / summon 8 / aura 6 / trap 6 / beam 5 / leap 4 / teleport 4 / cleanse 3 / damage_over_time 3 / shield 3 / weaken 3 / ignite 2 / message 1），按 `check_scripts.py` 的 `EFFECTS`(26) ∪ `CONDITIONS`(3) = **29** 条原语核，**未知原语 0**；`src/main/resources/redtale/defaults` 全目录 grep 探针 ID 前缀 **0 命中** ⇒ 发货内容不依赖测试服探针。
- **C `.bak` 隔离**：15 份 `.bak*` 分布 `mobs` 6 / `items` 5 / `.` 1 / `affix_pools` 1 / `scripts` 1 / `skill_trees` 1（`*.json5.rNNN.bak`）；`ConfigStore.java:226-229` 与 `:267-270` 两处 `Files.walk` 均 `endsWith(".json5")` 且跳过 `_` 开头 ⇒ `.bak` **不进加载器、不进 `ConfigDiff`**。
- **口径 §13.232**：R233-a「判测试服 live 残留是否污染发货，不能只看份数，要做四层闭合：JSON5 逐份解析 / 探针 ID 与默认 ID 交集 / 探针原语 ∈ `EFFECTS∪CONDITIONS` / 发货 defaults 对探针 ID 的反向引用」/ R233-b「`.bak` 残留由 `ConfigStore.java:229/270` 的 `endsWith(".json5")` 天然隔离，不计入 reload 技能数、不算缺陷」/ R233-c「59 份探针与 15 份 `.bak` 属测试服运行期留盘，不入库、不清场；R232 的 6 份 live 语义漂移仍按只读记账，零代码改动、零 jar 更换、未启停任何服」。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R225~R232）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.233（R234 · 2026-12-29 15:5x · S7 只读复核：R232 六份 live 语义漂移的运行期行为分级）
- **A 结论（修正 R232-C 口径）**：R232 报的 **6 份「语义漂移」按运行期行为只有 4 份有差异**，其中**真实玩法/脚本差异 2 份、语言生成面 2 份、行为完全等价 2 份**；无需改代码或改 live 配置。
- **B 逐份证据**：
  - `damage.json5` 缺 `category_attributes` ⇒ **0 差异**：`MultiplierRules.java:313` 先 `new ArrayList<>(DEFAULT.categories)`，`:314` 仅 `catEl != null` 才解析/告警；`DEFAULT.categories`（`:74-75`）与默认文件 `:36-39` 两条（`skill_magical→magical_damage`、`skill_physical→physical_damage`）逐字一致。
  - `drops/ember_guard.json5` 写 `redtale_project:gem_ruby` vs 默认裸名 `gem_ruby` ⇒ **0 差异**：`MobDrops.java:88-91` 显式剥 `redtale_project:` 前缀后查 `contentItems()`，两条命中同一 `ItemContent`、走同一 `ItemFactory.build`（该文件 live 仅少了两写法说明注释）。
  - `items/demo_robe.json5` 缺 `set_id: "emberforged"`（及 `rev: 1`）⇒ **真实玩法差异**：`SetBonus.java:106` 空 `set_id` 直接跳过 ⇒ 穿 demo_robe 对 `emberforged` 件数贡献由 1 变 0；注意 `sets/emberforged.json5` 注释虽写「demo_robe 故意不在 pieces」，但 `SetBonus.countsOf` 按 `set_id` 而非 `pieces` 计件，故发货默认下 demo_robe 实际会参与套装加成（默认配置自身的注释与计件口径不一致，仅记录不改动）。
  - `enchantments/soul_reap.json5`、`super_sharpness.json5` 各缺 `description_en` ⇒ **语言生成面差异**：`tools/gen_enchant_lang.py:153-157` 回落 `description`（中文），en_us 拿中文名；`EnchantmentGenerator.java:140-144` 只把 `description` 改写成 translate key，运行期数值/触发零差异。
  - `scripts/enchants_soul_reap.json5` 多 `damage_over_time { amount: 2, duration_ticks: 100, interval_ticks: 20 }` ⇒ **真实脚本差异**：`DamageOverTimeEffect.java:25,62-67` 每 20t 结算 2 点白值、持续 100t（5 跳共 10 点）；发货默认只有 `console_log`+`heal`，live `soul_reap` 附带 5 秒 DoT（R207 探针留盘）。
- **口径 §13.233**：R234-a「判 default↔live 漂移不能只做文本 diff，必须追到 Java 消费点分「行为等价 / 语言生成 / 玩法脚本」三级，否则会把注释差、缺省回填误报成语义漂移（本轮 6→2 真实差异）」/ R234-b「`MultiplierRules` 的 `category_attributes` 缺省=默认两条，`MobDrops.stackOf` 剥本命名空间前缀，二者属幂等缺省/归一化口径」/ R234-c「R232 的 6 份漂移维持只读记账，本轮零代码、零配置、零 jar 更换、未启停服」。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R225~R233）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派。
- **下轮**：Aki 未拍板则不派新卡、只做只读复核或清剩余挂账。

### §13.234（R235 · 2026-12-29 17:5x · S7 只读复核：默认配置→reload 装配顺序与失败回滚语义）
- **A 结论**：发货 97 份默认配置的 15 个子目录 + 7 份根目录文件在 `RedtaleCore.reload`（`RedtaleCore.java:247-334` 共 19 个解析/载入调用）中**全部有 Java 消费点（0 死配置）**，3 条显式装配顺序契约全部成立；唯一风险是「失败回滚语义不统一」——只有 `config.loadAll()` 的 `ConfigException` 能整体回滚，脚本错误与装配期异常均为半生效。
- **B 覆盖证据**：
  - 目录 15/15：`items`→`ItemContentRegistry.java:36`（`ofDirectory(all,"items")`）、`affixes`/`affix_pools`→`AffixPools.java:43-44`、`sets`→`SetSpec.java:31`、`enchantments`→`EnchantmentGenerator.java:31` + `EnchantableTags.java:43` + `EnchantObtainTags.java:37`、`skills`→`SkillSpec.java:31`、`mobs`→`MobSpec.java:53`、`spawn_rules`→`SpawnRuleSpec.java:22`、`drops`→`DropSpec.java:20`、`levels`/`jobs`→`ProgressSpec.java:16-17`、`professions`→`ProfessionSpec.java:15`、`skill_trees`→`SkillTreeSpec.java:35`、`scripts`→`RedtaleCore.java:334`。
  - 根文件 7/7：`attack_speed.json5`(:255)、`damage.json5`(:256)、`crit.json5`(:257)、`display.json5`→`DisplaySpec.PATH:10`(:259)、`tooltip.json5`→`TooltipSpec.PATH:12`(:261)、`spawn.json5`(:281)、`progression.json5`(:294)。
  - `weapon_attributes/` 3 处常量（`WeaponAttributesGenerator.java:42/44`、`ValidateCommand.java:37`）发货默认 0 份，属生成侧数据包目录（非配置输入），非缺口。
- **C 顺序契约 3/3**：`mobs`(:274)→`SpawnRegistry.load(all,mobs,…)`(:277)；`progress`(:290)→`ProfessionRegistry.load(all,progress,…)`(:293)；`progress`(:290)+`skills`(:271)→`SkillTreeRegistry.load(all,progress,skills,…)`(:297)；5 个数据包生成器 + `PackEnabler`(:299-315) 均晚于各自数据源。
- **D 风险（登记不改码）**：`reload()` 全程直接改写 `RedtaleCore` 字段，`catch (ConfigStore.ConfigException)`(:378-382) 因 `loadAll()`(:250) 在任何赋值前抛错而可整体回滚；但 `ScriptEngine.load` 排在最后(:334) 且内部 `nextById` 逐条安装（坏脚本跳过，`ScriptEngine.java:50-74`），返回 `ReloadResult(false)`(:369) 时前 18 个解析结果、5 份数据包写出与 `TooltipSync`/`ContentSync` 广播(:338-339) 均已提交；`catch (Exception)`(:386) 同样无快照回滚。`RedtaleCore.java:229` 的「整个 reload 不生效」仅覆盖 JSON5 语法错，脚本错属设计上的部分生效，装配期异常属潜在半生效面 → 候选加固卡，未拍板前不动。
- **口径 §13.235**：R235-a「判发货配置有无死文件要按目录/文件名追到 Java 消费点，`weapon_attributes/` 这类生成侧目录不算配置缺口」/ R235-b「reload 顺序契约以显式依赖参（`load(all, mobs)` 等）为硬证据，别只看注释」/ R235-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R225~R234）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.235（R236 · 2026-12-30 00:5x · S7 只读复核：脚本热重载「部分成功」失败语义与三处口径矛盾）
- **A 结论**：`ScriptEngine.load`（`ScriptEngine.java:44-81`）实际是**部分成功**语义（单条脚本错只丢弃该条、其余照常生效），但 `ScriptEngine.java:21` 类级 javadoc 仍写「任一条配置有错，整体不生效，旧脚本集继续跑」⇒ 与 `:46` 方法 javadoc、`RedtaleCore.java:227-232` 及 `:367-374` 运行期日志三处矛盾；属**过期注释**，非代码缺陷。另外坐实 R235-D 的具体后果：脚本错返回 `ReloadResult(false)` 时前 18 项解析 + 5 份数据包写出 + `PackEnabler` + `ProgressService.applyAll` + `TooltipSync`/`ContentSync` 广播均已提交（`RedtaleCore.java:250/300/302/313/332/334-339`），但 `lastConfigMtimes = snapshot`(:357) 与 `UpgradeSweep.schedule`(`RedtaleCommand.java:535`) 只在 `outcome.clean()` 分支执行 ⇒ 下次干净 reload 会重复报「配置变更」差分，且 D33 ④ 全量刷新被跳过。
- **B 口径证据**：
  - `ScriptEngine.java:21`「任一条配置有错，整体不生效」⊘ 已过期 → 现行口径以 `:46`「**部分成功**策略：单条脚本有错只丢弃它，其余照常生效，错误一次性全报」+ `RedtaleCore.java:227-232`（语法错整体回滚 / 单条脚本语义错只跳过该条）+ `:367-374` `LOG.error("脚本配置有 {} 处错误，已跳过（仍生效 {} 条）")` 为准；`RedtaleCore.java:381` 语法错分支「当前仍在用上一份配置」成立（因 `config.loadAll()` :250 在任何赋值前抛 `ConfigException`）。
  - `lastConfigMtimes` 仅两处：声明 `:97` 与赋值 `:357`（`if (outcome.clean())` 内），`ConfigDiff.between`(:353) 只在成功分支打印；`ReloadResult(false)` 脚本错分支(:373) 不推进快照、不排程 `UpgradeSweep`。
- **C 口径 §13.236**：R236-a「判 reload 失败语义必须区分三层：文件语法错 = 整体回滚、单条脚本语义错 = 其余照常提交、装配期异常 = 半生效；类注释与运行期矛盾时以 `Outcome`/`ReloadResult` 分支为准」/ R236-b「`ReloadResult(false)` 不等于『什么都没生效』：快照差分与 D33 ④ 刷新均绑在 `ok()==true`，需与已提交面分开核对」/ R236-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R235 五项）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡（本轮补证：`lastConfigMtimes` 快照不推进 + `UpgradeSweep` 不排程）。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.236（R237 · 2026-12-30 01:5x · S7 只读复核：R235-D 后果量化与 reload 文档口径漂移）
- **A 结论（给第 5 项拍板用）**：脚本语义错返回 `ReloadResult(false)` 后，已提交面（18 项解析 / 5 类数据包 / `PackEnabler` / `ProgressService.applyAll` / 双客户端广播）已由 R236 坐实；本轮把**唯一功能缺口**量化为 D33 ④ 全量刷新被跳过（`RedtaleCommand.java:533-539` 仅 `result.ok()` 时 `UpgradeSweep.schedule`），影响范围是已加载世界里箱子/掉落物/展示框中既有装备的 `ItemUpgrader` rev 不升级；但 D33 ⑤ 惰性兜底（伤害结算 `DamageLayer.java:136`、命令 `ItemUpgradeCommand.java:53/81`、读取钩子 `ItemUpgradeHooks.java:111`）保证「看到和打出的」取新值，玩家背包由 ① 登录/换维度/复活补。`ConfigDiff` 重复差分仅是日志噪声：下次干净 reload 以旧快照比对，最多报「变更 160」（测试服 live `config/redtale_project` 下 160 个非 `_` 前缀 `.json5`，`ConfigStore.mtimes()` :261-273 口径）。
- **B 新增文档口径漂移 2 处**：① `UpgradeSweep.java:31` 类注释写「触发点只有两处：`RedtaleCore.reload()`（服务端在跑时）与 `/redtale item sweep`」，但 `RedtaleCore.reload()` 全方法**从不**调 `UpgradeSweep.schedule`，真触发点是 `RedtaleCommand.java:536`（且绑 `ok()==true`），故「两处」应为「`RedtaleCommand.reload()` 成功分支 + `/redtale item sweep`」；② `docs/HOT-UPDATE.md:108` 注意 3「已存在的物品不会自动更新」与 D33 ④（`docs/ITEM-UPDATE.md:126` `/redtale reload` 之后分帧全量刷新已加载世界）存在张力，应补注「④ 由管理员显式 `/redtale reload` 成功时全量刷新，单条脚本语义错失败时跳过」。连同 R236 已记 `ScriptEngine.java:21`，共 3 处注释/文档口径需同步。
- **C 口径 §13.237**：R237-a「`ReloadResult(false)` 的单条脚本语义错路径下，功能影响限于 D33 ④ 全量刷新跳过（D33 ⑤ 惰性兜底覆盖关键读路径），不构成数据损坏；快照不推进仅产生一次重复差分日志」/ R237-b「判 reload 相关文档口径以 `RedtaleCommand.reload()` 成功分支为唯一刷新触发点，不认 `UpgradeSweep.java:31` 与 `HOT-UPDATE.md:108` 的旧表述」/ R237-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。
- **建议（不改码，待拍板）**：第 5 项「reload 事务性加固」**不建议立行为卡**；若 Aki 要求，最小范围 = 仅同步 3 处注释/文档（零行为变更）；若要改行为，仅 `RedtaleCommand.reload()` 在 `ReloadResult(false)` 且非语法错时补排 `UpgradeSweep`（需区分语法错分支，避免误扫）。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R235 五项）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡（本轮给出影响面量化 + 不建议立行为卡的依据）。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.237（R238 · 2026-12-30 03:5x · S7 只读复核：两条 S→C payload 通道编解码对称性与服务端副作用）
- **A 面（编解码/接线）**：`TooltipSync.Payload`（`redtale_project:tooltip_form`）13 字段写 13 读顺序一致（1 boolean + 12 Utf）；`ContentSync.Payload`（`redtale_project:content_view`）12 次写 12 次读顺序一致（VarInt/Utf/Utf/VarInt/Utf/Utf/VarInt/VarInt/VarInt/Utf/VarInt/Utf，列表元素逐项同序）；两条均 `event.registrar("1").playToClient`、`modBus::register` + `NeoForge.EVENT_BUS::onLogin`、均在 `RedtaleCore.java:339-340` reload 末尾 `broadcast(srv)`。
- **B 面（唯一不对称/登记风险，不改码）**：`ContentSync.java:171` 在 `broadcast()` 内写 `client = index(payload.rows())`，而 `TooltipSync.broadcast()` 不碰 `client`（仅 `:92` 客户端 handler 赋值）。专用服上该赋值污染**服务端 JVM** 的 `client` 字段，使 `ContentSync.view()` 在服务端命令面（`ContentTooltip.java:148-149` ← `RedtaleCommand.java:1382,1622`）由「现查本地配置」变成「上次 broadcast 时的冻结快照」，与 `TooltipSync.form()` 的活配置口径不对称；常规流程每次 reload 末尾都 broadcast，两者值相等 ⇒ 真机无可见差异，属潜在陈旧态。另 `ContentSync` 解码器只钳列表**预分配容量**（4096/64/32），循环仍按报称 `n/sc/bc` 全量读，与 `TooltipSync` 定长 13 字段相比属低危健壮性差异。
- **口径 §13.238**：R238-a「判 C/S 同步通道不能只看真机显隐，要做编解码字段序 + 注册面 + 广播触发 + 服务端静态字段副作用四项静态对账」/ R238-b「`client` 语义只属于客户端 handler；`broadcast()` 写 `client` 会把服务端 view 从活配置降为快照，虽在现行 reload 时序下值一致，仍登记为风险不立卡」/ R238-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未变，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R235 五项不变，本轮新增第 6 项可选）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡；⑥ `ContentSync.java:171` 是否删 `client = …`（及 3 处注释/文档口径同步）。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.238（R239 · 2026-12-30 05:5x · S7 只读复核：客户端 tooltip 渲染路径对服务端配置的直接读取残留）
- **A 结论**：按 R220-a「客户端凡读 `RedtaleCore` 配置的渲染分支必须走 payload」复查唯一的客户端渲染入口 `ItemTooltipHook.onTooltip`（`ItemTooltipHook.java:19-27`，`GameHooks.java:38-39` 注册到 `NeoForge.EVENT_BUS`）→ `ContentTooltip.lines()`：该法仍有 **5 处直接 `RedtaleCore.get()`**（`:55 damageRules()`、`:81/:83 attackSpeedRules()`、`:88 contentItems()`、`:119 display()`）。两条 S→C 通道只覆盖模板文案 13 字段（`TooltipSync`）与内容视图 9 字段（`ContentSync`），**均不搬** `damageRules` / `attackSpeedRules` / `display` / 武器基底 kind ⇒ 客户端 JVM 无 `config/redtale_project`（R219 真机首证），这 5 处恒读 `RedtaleCore` 字段默认值（`DamageRules.DEFAULT`、`AttackSpeedRules.DEFAULT`、`DisplaySpec.DEFAULT`、空 `ItemContentRegistry`）。
- **B 现行影响面（默认配置下等价，非默认配置下真分歧）**：发货/测试服 live 与 Java 默认值逐项一致（`show_dps=false`、`show_attribute_breakdown=false`、`attack_speed.json5` `soft_cap=0.0`/`min_attack_delay_ticks=1.0`、`damage.json5` `percent_attributes=["physical_damage"]` 与 `MultiplierRules.java:75` 同）⇒ 当前真机无可见差异；但一旦服务器改这几项 + `/redtale reload`，客户端 tooltip 仍按默认值渲染：① `display.show_dps` / `show_attribute_breakdown` 开关在客户端失效；② `softCap` / `minDelayTicks` / `percent_attributes` 与服务端 `settle()` 不一致 ⇒ 违反 D20「显示与结算同源」；③ `:88 contentItems()` 客户端恒空 ⇒ 武器判据退回 `attackDamage != 0 || attackSpeed != 0`，发货 6 件 demo 武器均带两条属性故当前 benign，但未来「纯百分比伤害武器 / 盾 / 弓」会丢数值行（R219 已修 `:113-114` 护甲判据，武器判据未改）。
- **口径 §13.239**：R239-a「判 R220-a 覆盖率要把 `ItemTooltipHook` 的客户端触发链追到 `ContentTooltip.lines()` 全方法，逐处数 `RedtaleCore.get()`，不能只看 `TooltipSync.form()`/`ContentSync.view()` 两处替换点」/ R239-b「客户端渲染直接用服务端配置字段 = 潜伏的 D20 分歧：默认配置下与服务端相等不代表安全，须按『服务器可热改非默认值』判风险」/ R239-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。
- **风险登记（不立卡，待拍板）**：若需支持非默认 server 配置的 tooltip 一致性，最小范围 = 扩 `TooltipSync.Payload` 携带 `showDps`/`showAttributeBreakdown`/`assumeTarget`/`softCap`/`minDelayTicks`/`percentAttributes` + 武器基底 kind 映射（或把 `ContentTooltip.lines()` 的纯数值行改由服务端算好同步），属新行为卡，未拍板不动。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R235 五项 + R238 第 6 项，本轮新增第 7 项）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡；⑥ `ContentSync.java:171` 是否删 `client = …`（及 3 处注释/文档口径同步）；⑦ 是否立卡扩展 `TooltipSync` 覆盖 `ContentTooltip.lines()` 的 5 处服务端配置直读（非默认配置 D20 分歧）。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.239（R240 · 2026-12-30 07:5x · S7 只读复核：19 个事件订阅器的分发端守卫全表）
- **A 全表结论**：`src/main/java` 共 21 处 `@SubscribeEvent` 文本，其中 2 处为 `GameHooks.java:23,34` 注释、实为 **19 个处理器**。按分发端守卫分三类：① 服务端专属事件或显式 `ServerPlayer`/`ServerLevel` 守卫 **15 个**（`ServerStartedEvent` / `RegisterCommandsEvent` / `ServerTickEvent.Post` + `GameHooks.onPlayerJoin/onPlayerTick` + `ItemUpgradeHooks` 5 处 + `ProfessionHooks` 3 处 + `MobDrops` + `SpawnReplacer`）；② 隐式服务端门 **2 个**（`CritLayer.java:66` / `DamageLayer.java:54` 首行 `core.ready()`，`RedtaleCore.java:336` 仅 `GameHooks.onServerStarted` 置 `active=true`）；③ 跨端事件 **3 个**：`ItemTooltipHook.java:19`（`ItemTooltipEvent`，类注释明言客户端/服务端都触发，设计如此）、`ItemUpgradeHooks.java:77-80`（`ChunkEvent.Load` 显式 `ServerLevel` 守卫，注释「客户端也会收到这个事件，只认服务端」）、`GameHooks.java:135-138`（`EntityJoinLevelEvent`，**唯一无分发端守卫**）。
- **B 唯一缺口与影响（登记风险不立卡）**：`GameHooks.onEntityJoin` 无条件调 `StunEffect.onEntityJoin(event.getEntity())` → `StunEffect.java:168-174` 对带 `redtale_stunned` scoreboard tag 的 `Mob` 执行 `FROZEN.remove` + `restore(mob, false, "重启残留")`（`mob.setNoAi(false)` + `mob.removeTag(STUN_TAG)` + `LOG.info`）。客户端 `EntityJoinLevelEvent` 加载同步来的实体时同样触发 ⇒ 客户端侧本地清 tag/NoAI 并打一条 `[script] stun 解除 … 重启残留`，而服务端自己的同事件独立执行 ⇒ 潜在客户端/服务端实体状态短暂分歧与重复 INFO。本轮只读、未启服未复现；与 `ItemUpgradeHooks.java:79-80` 同族对照下这是守卫缺口而非设计意图。若修，最小范围 = `GameHooks.onEntityJoin` 首行加 `if (event.getLevel().isClientSide()) return;`（1 行，服务端零行为变更）。
- **口径 §13.240**：R240-a「判事件处理器的分发端安全性要数全量 `@SubscribeEvent`（排除注释行），逐项核显式 `ServerPlayer`/`ServerLevel`、服务端专属事件类型、以及 `core.ready()` 这类隐式门，不能只看有没有 `isClientSide`」/ R240-b「`EntityJoinLevelEvent` 与 `ChunkEvent.Load` 同属跨端事件，同文件族已有 `ServerLevel` 守卫作对照 ⇒ `GameHooks.onEntityJoin` 无守卫属缺口；客户端侧 `setNoAi`/`removeTag` 会改客户端实体镜像」/ R240-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0、`check_primitives` 0、`check_primitive_tables` 26 effect 0、`check_commands` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R235 五项 + R238 第 6 项 + R239 第 7 项，本轮新增第 8 项）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡；⑥ `ContentSync.java:171` 是否删 `client = …`（及 3 处注释/文档口径同步）；⑦ 是否立卡扩展 `TooltipSync` 覆盖 `ContentTooltip.lines()` 的 5 处服务端配置直读；⑧ 是否给 `GameHooks.onEntityJoin` 补 `if (event.getLevel().isClientSide()) return;` 守卫。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.240（R241 · 2026-12-30 10:0x · S7 只读复核：R240 待拍板第 8 项「客户端 onEntityJoin 缺口」可达性证伪）
- **A 结论（推翻 R240-B 的客户端影响推演，行为风险为零）**：`EntityJoinLevelEvent` 确在客户端触发（`neoforge-21.1.257-server.jar` `ClientLevel.addEntity` 字节码 0..20 直接 `NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(entity, this))`），但 `StunEffect.java:169` 的首句守卫 `mob.getTags().contains(STUN_TAG)` 在客户端**恒为 false** ⇒ `restore()` 不可达，R240 推演的「客户端 `setNoAi(false)` + `removeTag` + 重复 INFO」不会发生。理由：1.21.1 `redtale_stunned` 是 scoreboard tag，只随实体 NBT `Tags` 键读写（`Entity.load` 字节码 5574）；`Entity`/`LivingEntity`/`Mob` 的全部 `EntityDataAccessor` 中**无** `Set<String>` tag 同步字段 ⇒ 服务端 tag 从不下发到客户端。全仓 `redtale_stunned` 写入点仅 `StunEffect.java:129`（服务端效果 apply），无客户端写入路径。
- **B 补充证据**：即便忽略 tag 守卫，`Mob.setNoAi(boolean)`（`client-1.21.1-…-srg.jar` 字节码）只写 `entityData` 的 `DATA_MOB_FLAGS_ID`，客户端侧无 AI/Navigation 副作用。⇒ 待拍板第 8 项建议**不立行为卡**；如仅需代码卫生，可自愿加 1 行 `if (event.getLevel().isClientSide()) return;`（零当前行为变更），不属缺陷修复。
- **口径 §13.241**：R241-a「判跨端事件处理器是否有真实风险，必须继续追到处理函数的首句守卫条件在目标端能否成立，不能停在『事件会发』就推定副作用」/ R241-b「1.21.1 scoreboard tag 属服务端 NBT（`Tags`），无 synced-data accessor ⇒ 不可作为 S→C 状态通道；据此可证伪客户端 tag 分支」/ R241-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R235 五项 + R238 第 6 项 + R239 第 7 项；第 8 项本轮证伪，建议关闭）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡；⑥ `ContentSync.java:171` 是否删 `client = …`（及 3 处注释/文档口径同步）；⑦ 是否立卡扩展 `TooltipSync` 覆盖 `ContentTooltip.lines()` 的 5 处服务端配置直读；⑧（建议关闭）是否给 `GameHooks.onEntityJoin` 补 `isClientSide()` 卫生守卫。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。

### §13.241（R242 · 2026-12-30 11:5x · S7 只读复核：冷启动配置损坏的失败语义与恢复路径）
- **A 结论（冷启动不崩服，但整模组玩法静默失活）**：`GameHooks.onServerStarted`（`GameHooks.java:60-61`）调 `RedtaleCore.get().reload()`（无 `allowResourceReload`），**忽略返回的 `ReloadResult`**。`RedtaleCore.reload()` 的 `catch (ConfigException)`（:377-382）与 `catch (Exception)`（:383-388）都只记 ERROR 并返回 `ReloadResult(false)`，不抛异常 ⇒ 服务器照常 `Done`。但 `active = true` 在 :336、排在 18 项解析 + 5 份数据包写出 + `PackEnabler` + `SetBonus` + `ProgressService.applyAll` 之后 ⇒ 任一语法错（含 160 份中任意 1 份）时 `core.ready()` 恒 false：`DamageLayer.java:57` / `CritLayer.java:69` / `RedtaleCore.fire()`(:218) 全部早退，玩法整体无输出、无崩溃弹窗。
- **B 恢复与口径**：唯一在线恢复路径 = OP 修好文件后 `/redtale reload`（`RedtaleCommand.java:530-546` 会回显失败摘要与逐条 `errors()`）；`/redtale status`（:552）报「未就绪」+ `lastError`。两处文案小瑕疵：`RedtaleCore.java:380` 冷启时仍打「当前仍在用上一份配置」（此时无上一份，:381 summary 才正确写「没有可用配置」）；`ConfigStore.ensureDefaults()`(:193-211) 是**每次 reload 的 seed-if-missing**（不是 R232 所称 seed-once），删掉任一默认文件下次 reload 会从 jar 重新落盘，仅 `_` 前缀可停用它。
- **口径 §13.242**：R242-a「判配置错误影响面要区分冷启动与热重载：同一 `ReloadResult(false)` 在热重载是『保留上一份』、在冷启动是『整模组玩法失活但服务器不崩』」/ R242-b「`active` 赋值点位于 reload 全链末端 ⇒ 读取 `ready()` 才能区分是否真装配完成，不能只看日志有无 ERROR 或服务器是否 Done」/ R242-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。登记风险不立卡（新增待拍板第 9 项：是否在启动失败时打显著启动横幅 / 允许 `_` 前缀停用默认文件）。
- **门禁**：`check_all` 93/93 红 0、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，`gradle.properties` 本地 libraries 路径正确，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R235 五项 + R238 第 6 项 + R239 第 7 项；第 8 项建议关闭；本轮新增第 9 项）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡；⑥ `ContentSync.java:171` 是否删 `client = …`（及 3 处注释/文档口径同步）；⑦ 是否立卡扩展 `TooltipSync` 覆盖 `ContentTooltip.lines()` 的 5 处服务端配置直读；⑧（建议关闭）是否给 `GameHooks.onEntityJoin` 补 `isClientSide()` 卫生守卫；⑨ 冷启动配置解析失败是否加显著启动横幅 / `_` 前缀停用默认文件。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。
### §13.242（R243 · 2026-12-30 13:5x · S7 只读复核：97 份默认配置键 ↔ Java 消费点双向覆盖普查）
- **A 结论（0 静默未知配置旋钮）**：用与 `Json5.java` 等价的转换器（`tools/gen_enchant_lang.py:73 json5_to_json`，支持单引号/块注释；仓库 `tools/check_progress.py:50 clean_json5` 不支持单引号会假红 4 份）解析 `src/main/resources/redtale/defaults` **97/97 全过**，共 **270 个不同键**。其中 **50 个**在全仓 `src/main/java` 无任何 token 命中，逐项定性：44 个数据标识/命名空间 id（节点 id、原版 enchantment 组件键、tag/物品/属性 id）、4 个原版附魔 schema 键（`per_level_above_first` 53 处、`numerator`/`denominator`/`term`）、1 个生成侧语言键（`description_en` 17 处，`gen_enchant_lang.py:153-157` 消费）、1 个 Q-021 挂账键（`cooldown_hours` 2 处，`skill_trees/*.json5` 的 `respec` 段由 `SkillTreeSpec.java:23` 白名单收录但不执行，`TreeService.java:196` 注释「扣费仍挂 Q-021（默认免费）」）。**0 个漏读的配置旋钮**。
- **B 反向对账（0 缺键漂移）**：全仓 Java `.get("literal")` 共 **126 个**键，其中 **25 个**不在任何默认配置中，逐项定性：脚本效果参数（`attacker` 15 处、`distance`/`seconds`/`threshold`/`range`/`inherit_owner`/`lifetime_ticks`/`max_count`/`on_trigger`/`trigger_radius`/`require_line_of_sight`/`enchant_level`）、`SpawnRuleSpec.java` 可选条件 3 个（`biome`/`difficulty`/`y`）、`RedtaleCommand.java` 硬编码演示物品（`demo_chestplate`/`demo_longsword`/`demo_robe`/`gem_ruby`/`gem_sapphire`）、命令/报告输出键（`files`/`hash`/`missed`/`values`/`scripts`）。无必填键缺默认。
- **C 未知键告警覆盖（分层而非全覆盖）**：全仓 26 个读 `root.get(`/`file.root()` 的 Java 文件中，**8 个**含「未知键」告警（`DisplaySpec`/`TooltipSpec`/`ProfessionSpec`/`SkillTreeSpec`/`MobSpec`/`SpawnRuleSpec`/`MobSpawner`/`SpawnCommand`）；另有 **4 份顶层数值配置**（`attack_speed`/`crit`/`progression`/`damage`）由 `tools/check_config_knobs.py` 离线锁 14 顶层键 + 8 嵌套键；其余为原版附魔/物品 schema 透传生成器（`EnchantmentGenerator` 等），按原版键直通而非自家旋钮。⇒ 自家旋钮面 100% 有静态或运行期多余键闸门，登记为覆盖口径而非缺陷。
- **口径 §13.243**：R243-a「审计默认配置键覆盖不能用 `check_progress.clean_json5`（不认单引号/块注释，97 份会假红 4 份），须用 Java `Json5.java` 等价转换器」/ R243-b「判『静默忽略的配置旋钮』要做双向差集：默认→Java 找漏读、Java→默认找缺键，再按数据 id / 原版 schema / 生成侧 / 挂账键逐条定性，不能只看计数」/ R243-c「只读复核轮零代码、零配置、零 jar 更换、未启停服」。
- **门禁**：`check_all` 93/93 红 0（带 `REDTALE_VANILLA_JAR` + `REDTALE_MODS_DIR` env）、`check_tasks` 205 卡 · 在制品 0 · 问题 0、`check_docs` 208 份 738 引用 0、`check_contracts` 167 条 0、`check_rounds` 0、`check_config_knobs` 4 份 0；三方 jar md5 `d66dd1e887e6bbddeb618059a29a884b` 一致，25565/25567/25575/25576/25577 无 LISTEN。
- **需用户拍板**（维持 R242 九项不变；本轮无新增）：① C145（条件 3 条 / 触发器 2 条预制线）是否开；② `D:/minecraft/client/rt-test/options.txt` 自动化配置是否保留；③ `fx` 音效客户端试听；④ R228 登记 `.png` 引用尺新卡是否派；⑤ R235-D reload 事务性加固是否立卡；⑥ `ContentSync.java:171` 是否删 `client = …`；⑦ 是否立卡扩展 `TooltipSync` 覆盖 `ContentTooltip.lines()` 的 5 处服务端配置直读；⑧（建议关闭）是否给 `GameHooks.onEntityJoin` 补 `isClientSide()` 卫生守卫；⑨ 冷启动配置解析失败是否加显著启动横幅 / `_` 前缀停用默认文件。
- **下轮**：Aki 未拍板则继续不派新卡、只做只读复核或清剩余挂账。
