# R157 · 2026-12-02 16:3x~17:0x —— 裁 S8 的 NEED-S7（`effects` 形态家族）+ 四项「无样张」组件真机转正（C103 结项）+ 派 T-0152

## 1. 本轮定位

T-0151 在轮中被 S8 停下（`NEED-S7`）：判据③「每个组件的每项都必须含 `effect.type`」与基线里两条合法 `minecraft:attributes` 互斥。本轮**不验、先裁**，裁完顺手把 C103 压了两轮的「四项无样张不能派」用 `javap` + 真机结掉，并派 T-0152。

## 2. 裁定：NEED-S7 成立（A+ 扩展版 A）

复现 S8 的读数，逐字一致：

```
已检查 13 份 · 组件 13 种：minecraft:ammo_use,minecraft:attributes,…
[问题] enchantments/supreme_efficiency.json5 组件 minecraft:attributes 第 1 项形态不符（缺 effect.type / 不是对象 / 组件值不是非空 list）
[问题] enchantments/titan_grip.json5       组件 minecraft:attributes 第 1 项形态不符（缺 effect.type / 不是对象 / 组件值不是非空 list）
共 13 份附魔 · 15 处组件引用 · 2 条问题        EXIT=1
```

`javap -p` 解 `server-1.21.1-20240808.144430-srg.jar` 的 `EnchantmentEffectComponents`，30 个字段按泛型分五族：

| 族 | 个数 | 组件 | 值形态 |
|---|---|---|---|
| `List<ConditionalEffect<…>>` / `List<TargetedConditionalEffect<…>>` | 23 | 其余全部 | 非空 list，每项含 `effect.type` |
| `List<EnchantmentAttributeEffect>` | 1 | `attributes` | 每项 `{attribute, amount, operation, id}` |
| `EnchantmentValueEffect`（**单对象**） | 2 | `crossbow_charge_time`、`trident_spin_attack_strength` | `{type, value}`，**不是 list** |
| `List<CrossbowItem.ChargingSounds>` | 1 | `crossbow_charging_sounds` | 每项 `{start, mid?, end}` |
| `List<Holder<SoundEvent>>` | 1 | `trident_sound` | 音效 id 字符串 list |
| `Unit` | 2 | `prevent_equipment_drop`、`prevent_armor_change` | `{}` |

原版样张逐条对上：`efficiency.json`（attributes）、`quick_charge.json`（crossbow_charge_time 单对象 + crossbow_charging_sounds）、`riptide.json`（trident_sound 字符串 list + 单对象）、`binding_curse.json`（`{}`）。

卡面已改（`docs/TASKS.md` T-0151）：判据③换家族表、新增判据④（未知组件只报一条即 `continue`）、验收②加 `operation` typo 子证。**S8 已交的 149 行不用重写**，只改 `check_effects` 的形态分支。

## 3. C103 结项：四项「无样张」组件其实同族

C103 原文写「`mob_experience` / `block_experience` / `armor_effectiveness` / `smash_damage_per_fallen_block` 原版数据包无样张 ⇒ 需前置调研、不能派」。三证推翻：

1. **形态**：四项泛型全是 `List<ConditionalEffect<EnchantmentValueEffect>>`，与在役 `minecraft:damage` 完全同形（`super_sharpness.json5` 就是这种）。
2. **消费者**：`javap -p EnchantmentHelper` 有 `processMobExperience` / `processBlockExperience` / `modifyArmorEffectiveness` / `modifyFallBasedDamage` 四个方法 ⇒ 不是死配置。
3. **真机**：写四条单组件探针（`t157a`~`t157d`，逐条只挂一个组件）投 live，第二启后原版 `/enchant` 四条全命中：

```
--- t157a  Applied enchantment enchantment.redtale_project.t157a I to Zombie's item
--- t157b  Applied enchantment enchantment.redtale_project.t157b I to Zombie's item
--- t157c  Applied enchantment enchantment.redtale_project.t157c I to Zombie's item
--- t157d  Applied enchantment enchantment.redtale_project.t157d I to Zombie's item
```

第一版把四个组件塞进**同一条**探针（`t157_probe`），`/enchant` 报 `Can't find element` —— 任一键坏则整条不注册，报错还是同一句，信息量为零。拆成四条后一次启动定位全部（口径 R157-c）。

## 4. 两启语义（R157-b，复证 R154-c）

- 第 1 启（配置刚进 live）：生成器把 `t157_probe.json` 写进 `world/datapacks/redtale_project/data/redtale_project/enchantment/`，`redtale enchant list` 立刻列出 15 条（配置面），但 `/enchant` 报 `Can't find element`。
- 第 2 启（产物已在盘）：注册成功，`/enchant` 命中。
- ⇒ 「新增附魔必须重启」的精确含义是**生成与注册分两个启动**；首启报 `Can't find element` 是**预期**，不是失败判据。

清场按 R156-c 三步：删 config → `redtale reload`（94→90 份）→ 停服后删 `t157*.json`。终态 **13 配置 / 14 产物**，三条 tag（`tradeable` / `on_random_loot` / `in_enchanting_table`）里 `t157` 引用 **0**。

## 5. 派 T-0152（在制品 2/3）

四份内容逐字给死：`deep_delve`（`block_experience`，挖掘 +25%/级）、`hunter_insight`（`mob_experience`，+50%/级）、`plated_core`（`armor_effectiveness`，+10%/级）、`meteor_fall`（`smash_damage_per_fallen_block`，+0.5/格/级，挂 `#minecraft:enchantable/mace`）。`ConfigStore` +4 行、`gen_enchant_lang.py` 104→108 键。做完一档 **13→17**，§10 的 15~20 达标，C101 收口。新开 **C105**：`crossbow_charge_time` 只剩玩法取舍（叠负充能 ⇒ 互斥 or 钳制），待 Aki。

## 6. 门禁与环境

- `check_tasks` **152 卡 / 在制品 2 / 0 问题**、`check_checkall` 0 条、`check_enchant_effects` 2 条（待 S8 改家族分支）、`check_all` **77/77 · 红 1**（就是它自己）。本轮**不粉饰**：总闸门在 S8 交件前回不到红 0。
- 测试服 **3 启 3 停**（首启写产物 + 四探针启 + 二次注册启），**正式服未触碰**（25565~25579 全程无 LISTEN），探针僵尸 `kill` 3 只，无构建锁、本轮无 Java 改动未跑 gradle。
