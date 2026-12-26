# 技能（M5）：schema、25 条原语、释放链路

2026-11-17 · R25 定稿。回答「右键释放技能，冷却消耗正确」这一出口条件具体长什么样。
本文件是 **M5 的接口契约**：`skills/*.json5` 的字段、原语清单、伤害口径由这里定，S8 只照卡实现，不设计。

## 1. 边界：技能不是什么

| 系统 | 给什么 | 复用谁的实现 |
|---|---|---|
| **技能**（本条，M5） | 一次主动释放：条件 → 冷却 → 原语序列 | 脚本层的 `effect` / `condition` 原语（不新开一套「触发器」） |
| 附魔（M4） | 命中/受击时的被动 | `redtale_project:scripted` → 脚本层 |
| 套装（M3） | 穿戴件数触发的永久属性 | `SetBonus` 直接写 `AttributeMap` |
| 技能树（M7） | 解锁「能不能用」某个技能 | `unlock_skill` 效果 + 本表的技能 id |
| 属性（M1） | 数值 | `AttributeSpecs` 的 80 条，技能只读不建 |

一句话：**技能 = 带冷却与释放条件的脚本包**。内容加多少技能都不用换 jar；加原语才换 jar（D17）。

## 2. 释放链路（五步，缺一步就静默不生效）

```
① 绑定  物品的 abilities[] 里有这个技能 id（M5-B）  /  v1 用 /redtale skill cast <id>
② 触发  右键（ContentItem#use）→ SkillEngine.cast(player, skillId, level)
③ 条件  skill.conditions（脚本层 condition 原语，全部 true 才继续）
④ 门槛  冷却（按 玩家 × 技能 id）→ 资源（M5-B 的法力池）
⑤ 执行  skill.effects 顺序跑（复用 ScriptEngine.runCalls，单条失败只记日志不影响后续）
```

- **不新建触发器体系**：技能没有 `trigger` 字段。触发是引擎的入口（右键 / 命令 / M6 怪物 AI），不是内容。
- **不做「技能等级」**：v1 里一条技能只有一档数值；等级缩放排在 M7（技能树 + 职业）之后，避免同时引入两个缩放轴。
- 冷却与脚本层的 `cooldown_ticks` 是两件事：脚本冷却按「脚本 id + 玩家名」记在 `ScriptEngine`；技能冷却按「技能 id + 玩家 UUID」记在 `SkillEngine`，**互不借道**。

## 3. `skills/*.json5` schema（v1，一个文件一条技能）

```json5
// config/redtale_project/skills/gale_slash.json5
{
  id: "redtale_project:gale_slash",   // 必填，必须含 `:`；缺了就跳过这条（不猜命名空间）
  name: "skill.redtale.gale_slash",   // 可选，缺省 skill.redtale.<id 的 path>
  icon: "minecraft:iron_sword",       // 可选，缺省 minecraft:paper（只给 GUI 用，服务端不管）
  cooldown_ticks: 120,                // 可选，缺省 0 = 无冷却；负数/非数字 → 0 + 一条 WARN
  mana_cost: 40.0,                    // 可选，缺省 0 = 不耗法力（R35）；负数/非数字 → 0 + 一条 WARN，硬顶 1e9

  // 可选，脚本层 condition 原语，全部 true 才释放；某项坏掉只丢该项
  conditions: [
    { type: "health_below", args: { ratio: 0.5 } },
  ],

  // 必填，至少 1 条有效项；全坏 → 整条技能跳过 + 一条 WARN
  effects: [
    { type: "console_log", args: { text: "[skill] gale_slash by %player%" } },
    { type: "damage", args: { amount: 6.0, radius: 3.5 } },
  ],
}
```

解析口径（`SkillSpec.parse` 的契约，与 `scripts/*.json5` 的 R1-a 分级失败一致）：

| 情况 | 处理 |
|---|---|
| `id` 缺失 / 空白 / 不含 `:` | 整条跳过 + 1 条 WARN（不补命名空间，避免 `a:b` 与 `b` 被静默合并） |
| 同一 id 出现两次 | 保留**先出现**的 + 1 条 WARN（与 `EnchantmentGenerator` 同口径） |
| `effects` 缺失 / 空数组 / 全项坏 | 整条跳过 + 1 条 WARN（没有可执行 effect 的技能是配置错误） |
| 单项 `type` 缺失或非字符串 | 丢该项 + 1 条 WARN，其余照跑 |
| `args` 非对象 | 该项按空 args 处理 + 1 条 WARN |
| `cooldown_ticks` 越界 | 负数 → 0；`> 1e9` → `1e9`（D16 只留异常保护，不设玩法上限） |
| `mana_cost` 非数字 / 负数 / 非有限 | 一律按 `0`（不耗法力）+ 1 条 WARN；`> 1e9` 夹到 `1e9` |

**解析层不校验原语是否存在**：那需要 `ScriptRegistries`，属启动期冻结的注册表，交给运行期（`runCalls` 对未知 type 打一行 WARN）与 `/redtale validate`（后续并入）。解析器保持纯函数 = 可离线探针。

## 4. 25 条原语总表（8 类，R46 已扩到 25）

状态：`✅` 已注册 · `—` 待实现（**加原语 = 换 jar，D17 必须记账**）。
已注册的 4 条 effect（`message` / `console_log` / `heal` / `damage`）里 `heal` 与 `damage` 计入 24 条，前两条是 M0 的调试原语。

| # | id | 类 | 参数（全部可选，缺省见右） | 状态 | 备注 |
|---|---|---|---|---|---|
| 1 | `damage` | 直伤 | `amount` 白值（必填）· `damage_type` 缺省 `redtale_project:skill_physical` | ✅ R27 | **只给白值**，倍率由 `DamageLayer` 统一乘（§5）。`radius` 由 R27 移出本行：范围伤害是第 2 条 `damage_aoe` 的语义，本原语读到 `radius>0` 打一行 WARN 并忽略 |
| 2 | `damage_aoe` | 直伤 | `amount` · `radius` 4 · `falloff` 0.5 · `max_targets` 0=不限 · `damage_type` | ✅ R32 | 与 1 分开：圈心**有受害者就在受害者脚下，否则在施法者脚下**（R32-a）。衰减线性、只乘白值；施法者不在命中集合 |
| 3 | `damage_over_time` | 直伤 | `amount` 必填 · `duration_ticks` 100 · `interval_ticks` 20 · `damage_type` | ✅ R207 | `amount` 必填（每跳白值，缺失/`<=0` warnOnce 跳过、`>1e9` 硬顶）；`duration_ticks` 缺省 100、`interval_ticks` 缺省 20（上限 1200）；首跳不立刻（`next = now + interval`）、`now > end` 注销；同目标再次释放覆盖旧条目不叠加；`damage_type` 缺省 `redtale_project:skill_physical`（只认 `redtale_project:*`）；`tick()` 每 tick 扫 `PENDING`（GameHooks +1 行），每跳 `who.hurt` 走原版、受原版 10 tick 无敌帧约束（被拦下只记 INFO） |
| 4 | `execute` | 直伤 | `threshold` 0.2（目标血量比例）· `amount` 必填 · `damage_type` | ✅ R206 | 目标血量比例 ≤ `threshold` 才结算一次白值 `hurt`，达标走 `DamageLayer` 乘区；`ratio > threshold` 只记「未触发」INFO；`damage_type` 必须 `redtale_project:*`（缺省 `redtale_project:skill_physical`），不回退 `minecraft:generic`；`amount>1e9` 硬顶 |
| 5 | `knockback` | 控场 | `strength` 0.4 · `radius` 0 | ✅ R33 | 推离施法者，走原版 `knockback`（吃 `KNOCKBACK_RESISTANCE`，抗性 1.0 位移逐位不变）；`radius 0` = 只推受害者 |
| 6 | `pull` | 控场 | `strength` 0.4 · `radius` 6 | ✅ R33 | 反向击退（拉向施法者）+ 缺省半径 6；与 5 共用 `KnockbackEffect.shove` 一份位移实现（R32-d 口径）；玩家抗性由原版 `knockback` 打折，不需要额外 `no_knockback` 判断 |
| 7 | `stun` | 控场 | `target` target · `radius` 0 · `duration_ticks` 60 | ✅ R34 | 停 AI（`Mob#setNoAi`）：不移动 / 不攻击 / 不放技能，**不**用 `slowness 255`（那是速度乘数，会被速度修正抵消成「慢慢挪」）。`radius 0` = 只定住目标；玩家没有「禁移动」接口，退路为 `slowness` 7 级（R34-a）。恢复按截止时刻轮询 + 进世界兜底清重启残留 |
| 8 | `slow` | 控场 | `amplifier` 1 · `duration_ticks` 100 | — (不做) | **R34 拍：不单独做原语** —— `debuff` 写 `minecraft:slowness` 与它完全等价，多一条实现只会让「减益」与「控场」两套语义漂移；内容作者需要减速就用第 19 条 |
| 9 | `dash` | 位移 | `power` 0.8 · `up` 0.2 · `direction` look\|back | ✅ R37 | **施法者自己**冲出去（不吃自己的击退抗性），一次性 `setDeltaMovement` + `hurtMarked`；`power<=0` 告警跳过、夹 `[0,5]`、`up` 夹 `[-1,2]`、`direction` 只认 `look`/`back`（`away` 等近义词不收）；水平分量为 0 时退化为 `+X`。**分帧版（原写的 `distance`/`duration_ticks`）未做**：怪物身上一次性速度由 AI 接着走，只有玩家会被客户端校正拉回（R37-a，挂账） |
| 10 | `teleport` | 位移 | `distance` 8 · `require_line_of_sight` true | ✅ R208 | 视线 raycast 落点，落点必须在可站立方块上；MISS/LOS=false 取脚底格（`to.y-eyeHeight`）；落点三检（脚格/头顶格空碰撞 + 下方格 `isFaceSturdy UP`）不过 warnOnce 不传送 |
| 11 | `leap` | 位移 | `up` 0.5 · `forward` 0.3 | ✅ R209 | 施法者自己一次性速度冲量：沿视线水平分量×`forward`、垂直 `up`；`setDeltaMovement` + `hurtMarked=true`，不吃击退抗性、不挂原版状态效果；`up` 夹 [0,2]、`forward` 夹 [0,5]，非数字/非有限 warnOnce 按缺省；`h<1e-4` 水平退化 +X |
| 12 | `projectile` | 投射 | `entity` 缺省 `minecraft:arrow` · `speed` 2.0 · `on_hit` 原语序列 | ✅ R39 | T-0033 已验收：真正放出投射物实体，`on_hit` 可带 `damage` 子原语（M5-C）。**原「—」标记是漏更新的漂移**，代码 2026-11-17 即落地 |
| 13 | `beam` | 投射 | `range` 12 · `damage` · `damage_type` | ✅ R210 | 从施法者眼睛沿视线一次纯 raycast，命中最近存活实体结算白值 `hurt`（走 `DamageLayer` 乘区）；不生成实体、不挂状态效果、不新起线程、不穿透（只打最近一个）、不穿墙（`level.clip` COLLIDER 命中 BLOCK 截断到 `getLocation()`）、不打施法者自己；`range>64` 夹 64 不告警，`damage` 必填、`>1e9` 硬顶并 warn，`damage_type` 非 `redtale_project:*` 回缺省、缺省也找不到则跳过不回退 generic |
| 14 | `aura` | 投射 | `radius` 4 · `duration_ticks` 100 · `interval_ticks` 20 · `on_tick` 原语序列 | ✅ R211 | T-0197 交付：施法者为中心周期范围白值伤害（走 `DamageLayer` 乘区）；`radius` 缺省 4、`<=0`/非有限/非数字 warnOnce 跳过、>32 夹 32；`damage` 必填、`>1e9` 硬顶；`duration_ticks` 缺省 100 夹 [1,72000]、`interval_ticks` 缺省 20 夹 [1,1200]（`<=0`/非数字 warnOnce 按缺省）；`damage_type` 只认 `redtale_project:*` 缺省 `redtale_project:skill_physical`；`tick()` 每 tick 扫 `PENDING`（GameHooks +1 行），同施法者再放覆盖不叠加、不打自己；`on_tick` 子原语未做 |
| 15 | `buff` | 增益 | `target` caster · `effect` 原版 id · `amplifier` 0 · `duration_ticks` 200 | ✅ R32 | T-0026 交付；**瞬时效果（`instant_damage` 等）走 `addEffect` 不结算伤害**（R32-d 实测），别拿它当直伤 |
| 16 | `heal` | 增益 | `target` caster·`ratio`·`per_level`·`flat` | ✅ R24 | 按最大生命比例（R24-a） |
| 17 | `shield` | 增益 | `amount` · `duration_ticks` | ✅ R201 | `absorption` 心形护盾，不进 `DamageLayer`；只挂原版效果，扣盾与到点回收交给原版生命周期，**不调 `setAbsorptionAmount`**（T-0188）。`amount` 按原版「每级 4 点」取上档换算 `amplifier = ceil(amount/4)-1`（上限 19），`<=0`/非有限跳过、夹 80；`duration_ticks` 缺省 200、夹 72000 |
| 18 | `cleanse` | 增益 | `max_count` 0=全清 | ✅ R202 | T-0189 交付；只清 `MobEffectCategory.HARMFUL` 活动效果，`getActiveEffects()` 自然序取前 `max_count`（0=全清、上限 32），不 `removeAllEffects`；日志第一数字是实际清掉条数 |
| 19 | `debuff` | 减益 | `target` target · `effect` · `amplifier` 0 · `duration_ticks` 200 | ✅ R32 | 缺省打**受害者**；只收 `MobEffectCategory.HARMFUL`，写正面效果 WARN 跳过（R32-b） |
| 20 | `ignite` | 减益 | `seconds` 4 | ✅ R199 | 只调 `Entity#igniteForTicks`（内部按更大值写 `remainingFireTicks`，**只延长不缩短**），不结算伤害、不是 `MobEffect`；`<=0` 跳过，上限 3600 秒 |
| 21 | `weaken` | 减益 | `attribute` · `operation` · `amount` · `duration_ticks` | ✅ R203 | 限时属性 modifier（`addTransientModifier`，不落盘），id 固定 `redtale_project:skill/weaken/<entityId>` 同 id 覆盖不叠加；`operation` 键名 `addition`/`multiply_base`/`multiply_total` 映射 `AttributeModifier.Operation.ADD_VALUE`/`ADD_MULTIPLIED_BASE`/`ADD_MULTIPLIED_TOTAL`（1.21.1 enum）；`addition` 映射 `ADD_VALUE`（1.21.1 `AttributeModifier.Operation` 无 `ADDITION`）；**到点移除归 T-0191**（`ScriptContext` 无延迟调度接口） |
| 22 | `summon` | 召唤 | `entity` · `count` 1 · `lifetime_ticks` 0=永久 · `inherit_owner` true | ✅ R212 | T-0198 交付：在施法者脚底半径 1.5 环上均匀生成 `count` 只 `entity`（`entity` 必填、缺失/非字符串/未注册 warnOnce 跳过；`count` 缺省 1、`<=0`/非数字 warnOnce 按缺省、夹 [1,16]；`lifetime_ticks` 缺省 0 永久、`<0`/非数字 warnOnce 按缺省、夹 [0,72000]；`inherit_owner` 缺省 true、仅 JSON 布尔 false 算 false）；true 时 `TamableAnimal#setOwnerUUID(caster.getUUID())` + `Mob#setPersistenceRequired()`；`lifetime_ticks>0` 入 `PENDING`，`tick()` 每 tick 扫表到点 `discard()` + INFO `到点消失`（GameHooks +1 行）；`addFreshEntity` 返回 false warnOnce 跳过该只；整次 run 只记 1 条 INFO；`on_spawn` 子原语未做 |
| 23 | `trap` | 召唤 | `radius` 2 · `trigger_radius` 1.5 · `duration_ticks` 200 · `on_trigger` 原语序列 | ✅ R213 | T-0199 交付：施法者脚下放不可见 `Marker`，`trigger_radius` 内非施法者存活实体进入即触发并消失（取最近一只）；`duration_ticks` 到点消失；`radius` 缺省 2、`<=0`/非有限/非数字 warnOnce 跳过、>16 夹 16；`trigger_radius` 缺省 1.5、`<=0`/非有限/非数字 warnOnce 按缺省、>radius 夹到 radius；`duration_ticks` 缺省 200、`<=0`/非数字 warnOnce 按缺省、夹 [1,72000]；`on_trigger` 出现 → warnOnce 忽略不阻断；`tick()` 每 tick 扫 `PENDING`（GameHooks +1 行）；不结算伤害、不挂状态效果、不新起线程、不打施法者自己 |
| 24 | `fx` | 表现 | `particle` · `sound` · `count` 8 | ✅ R214 | T-0200 交付：施法者位置播粒子 + 音效，纯客户端表现、不带任何数值；`particle`/`sound` 至少给一个否则 warnOnce 跳过；`particle` 走 `BuiltInRegistries.PARTICLE_TYPE.getOptional` + `instanceof ParticleOptions`（`minecraft:block` 等需额外参数的类型 warnOnce 忽略粒子），`ServerLevel#sendParticles(po, x, y+eyeHeight*0.5, z, count, 0.25, 0.25, 0.25, 0.0)`；`sound` 走 `BuiltInRegistries.SOUND_EVENT.getHolder` + `playSound(null, x, y, z, holder, SoundSource.PLAYERS, 1.0F, 1.0F)`；`count` 缺省 8、`<=0`/非数字 warnOnce 按缺省、夹 [1,64]；不结算伤害/不挂效果/不生成实体/不新起线程；每有效次 1 条 INFO `[script] fx · …` |
| 25 | `grant_exp` | 表现 | `amount`（必填）· `target` caster\|target | ✅ R46 | **不是技能效果，是 M7 经验来源 `primitive`**（`PROGRESSION.md` §5 三条来源之一）。只对玩家生效、走 `ProgressService.award` 同一入口（R45-b 口径：`kill` 才吃 `mob_exp_multiplier`）；非正数 WARN 跳过、`1e9` 硬顶。D17 记账：原语预算 24 → **25**（换 jar 加的） |

**计数口径**：25 = 直伤 4 + 控场 4 + 位移 3 + 投射 3 + 增益 4 + 减益 3 + 召唤 2 + 表现 2（`fx` + R46 的 `grant_exp`）。
`grep -c "^| [0-9]" docs/SKILLS.md` = 25 是本表唯一机器可判的断言，S7 每轮加原语时同步改这一行。

## 5. 伤害口径（三层模型不许破）

技能伤害**只准走这一条路**：

```
damage 原语   entity.hurt(skillDamageSource(), amount)      ← 只给白值（D12 的「一层」）
   ↓
LivingIncomingDamageEvent（LOWEST）
   ↓  DamageLayer 乘属性池（physical_damage / spell_power / 条件乘区）  ← 「二层」
   ↓
最终值 = 原版护甲/抗性结算                                 ← 「三层」原版
```

三条红线：

1. **绝不 `setAmount()`**：`damage` 原语只 `hurt`，不碰事件里的 amount。谁写绝对值谁破坏 `DAMAGE-PIPELINE` 的可加性。
2. **技能类型必须在 `redtale_project:` 下**：`DamageLayer` 的白名单是 `redtale_project:*`（R4），写 `minecraft:generic` 的技能伤害**不会被乘**（等于绕过整套属性）。
3. **`damage_type` 是启动期 datapack registry**：新增技能伤害类型 = 生成 `data/redtale_project/damage_type/*.json` + **重启**（与附魔同层，R21-c）。所以**只冻结两个**：`redtale_project:skill_physical` / `redtale_project:skill_magical`，**绝不按技能各注册一个**（R26-a 取代本条的 R25-d 旧口径：按技能注册 = 每加一个技能重启一次，直接撞 D17）。

**已落地（R26-B，本节原写的「M5-A 要补」已完成）**：`MultiplierRules.attributesFor(id)` 按类别取属性池（first-match），`category_attributes` 把 `skill_physical` / `skill_magical` 分到两条轴；条件乘区（pvp/pve/undead）不跟着分轴、两类共用。`percent_attributes` 保留作「未命中类别」的兜底池，显式写 `category_attributes: []` 即关掉分轴。

4. **法术技能必须显式写 `damage_type: redtale_project:skill_magical`**：`damage` 原语的缺省是 `skill_physical`。忘写不报错，但法术会去吃物理百分比属性——玩家看到的现象是「堆了一身法伤装备没反应」，且日志里没有任何提示。这是缺省值带默认值的代价，写内容时按「技能是物理还是法术」先定这一行。

## 6. 冷却与资源

| 项 | v1（M5-A） | 之后 |
|---|---|---|
| 冷却 | `SkillEngine` 内存表 `key = (玩家 UUID, 技能 id)` → 到期 tick；重启清零 | **已接入（R30）**：`SkillEngine.cooldownReduction()` 读 `redtale_project:cooldown_reduction`，公式 `cd × (1 - min(0.9, 值))` 在 `SkillCooldowns.effectiveTicks` 单点换算，**不设 0 冷却**（下限 1 tick，理由同 D19 的物理地板） |
| 法力 | **已接入（R35）**：`mana_cost` 白值 → `ManaPool.effectiveCost(raw, mana_cost_reduction)`（上限 0.9 + 地板 1 点）→ 扣蓝 | 上限 = `redtale_project:max_mana` **绝对值**（`0` = 没配 → 默认 100，R35-a；**换装抬上限不补蓝**）；回复 = `mana_regeneration`/秒，`<=0` = 不回蓝（R35-b，不给缺省值）；门槛顺序 **条件 → 冷却查询 → 扣蓝 → 记冷却 → effects**（R35-c：蓝不够不吃冷却）；`ManaPool` 挂在 `SkillEngine` 上跨 reload 存活，**重登仍满蓝**（持久化 = M5 收口第二步 `PlayerData`，R35-e） |
| 物品消耗 | 无 | M5-C：`cost.item` / `cost.durability`，复用 `Repairer` 的扣件口径 |

冷却文案：`技能 <id> 冷却中：<剩余tick> tick`（写死便于 grep）。**冷却按 UUID 不按名字**（改名清冷却是个漏洞）。

## 7. 绑定（谁能放这个技能）

| 阶段 | 做法 | 换 jar？ |
|---|---|---|
| v1（M5-A） | `/redtale skill cast <id> [等级]`，只验引擎 | 否 |
| v1.5 | 物品绑定：`items/*.json5` 的 `abilities: ["redtale_project:gale_slash"]` → **`ItemContent` 加 `abilities` 字段（15 → 16，换一次 jar）** → 写进 `ContentData.abilities`（该字段已在，只是没人填）→ `ContentItem#use` 在没有 `use` 段时尝试施放 —— **R30 已落地**，之后加技能只写 JSON5 | 是（仅 `ItemContent` 加字段那一次；已换过） |
| M5-C | 键位绑定（客户端 mod + payload，D10 允许随包下发） | 是 |
| M6 | 怪物技能：同一 `SkillEngine`，`SkillController` 从怪配置读 ability 列表 | 是 |

右键释放的取舍：**武器右键 = 施放绑定技能**（`ContentItem#use`），不再单独占键位。BetterCombat 不占右键（已验），所以不冲突；代价是「右键格挡」这类未来功能要让位给键位。

## 8. 验收矩阵（M5 出口）

| # | 项 | 判据 |
|---|---|---|
| K1 | 注释/配置零编译 | 只写一份 `skills/*.json5` → `/redtale reload` → `/redtale skill list` 见该条（**不换 jar**） |
| K2 | 冷却 | 连放两次：第一次生效，第二次返回「冷却中」且剩余 tick 递减；`cooldown_ticks: 0` 时不拦 |
| K3 | 条件 | `conditions` 不满足时一句「条件不满足」且 `effects` 一条都没跑（用 `console_log` 作证） |
| K4 | 原语序列 | 一条技能里 3 个 effect 按序全跑；中间一个参数写坏只丢那一条 |
| K5 | 伤害走管线 | `damage` 技能打木桩：白板 10 → 属性 `physical_damage 0.2` 时 **12**（证明吃 L2 乘区，不是 `setAmount`） |
| K6 | 坏配置不崩 | 缺 `id` / `id` 不含 `:` / `effects` 空 / `cooldown_ticks: "x"` → reload 各 1 条 WARN，服务端照跑 |
| K7 | 绑定 | 带 `abilities` 的武器右键施放，空手右键不施放（M5-B）—— ✅ R30：`/redtale skill use` 四组（施放 / 冷却拦截 / 无 abilities 不放 / 减免 50%） |
| K8 | 怪物技能 | 配置的怪能放同一技能（M6 验） |

## 9. 交付顺序

| 段 | 内容 | 谁做 |
|---|---|---|
| M5-A | `SkillSpec`（解析，纯函数，派 S8）→ `SkillEngine`（冷却表 + `runCalls`）→ `/redtale skill list\|cast` → 默认 2 条技能配置 → K1~K6 | S8 解析器；引擎与命令 S7。**R29 已落地**（`SkillEngine` + `/redtale skill list\|cast\|probe\|cd`，K1~K6 实测通过，见 `docs/ROUND-R29-SKILLENGINE.md`） |
| M5-B | `ItemContent.abilities` + `ContentData` 写入 + 右键施放 + `cooldown_reduction`/法力池 | S7（跨 3 文件） |
| M5-C | 6 条高频原语（`damage` / `damage_aoe` / `dash` / `buff` / `debuff` / `fx`）+ 默认技能放量 | S7 定接口，可按原语逐条派卡 |
| M6 | 怪物技能控制器复用 `SkillEngine` | S7 |

## 10. 不做

- 不做技能等级/技能点（M7 技能树的 `unlock_skill` 只管「能不能用」）。
- 不做「技能热键栏」GUI（owo 排后，M5 只做命令 + 右键）。
- 不做 `projectile` 的自定义弹道形状（原版实体 + 参数够用；要曲线弹道再单开原语）。
- 不做技能与 `spell_engine` 的任何互操作（D11：连属性都不复用）。
- 不做「按打出伤害抽血」：`post_attack` 组件签名不带伤害值（R24-a），技能侧由 `damage` 原语自己 `hurt`，天然有值；附魔侧维持「按最大生命」口径。
