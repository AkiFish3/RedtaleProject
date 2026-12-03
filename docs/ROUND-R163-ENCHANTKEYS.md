# R163 · 裁 S8 的 NEED-S7（「种」的算术）+ 验 T-0157（附魔顶层未知键尺）+ 派 T-0158（items 顶层键尺）

- 日期：2026-12-04 05:4x
- 里程碑：M4（附魔面）→ 物品内容面 — 本轮无 Java 改动，纯离线对账网
- 在制品：验完 T-0157 归零 → 派 1 张（T-0158）⇒ 1/3

## 1. S8 的 NEED-S7 裁定：**卡面错，实现对**（本轮最值钱）

S8 在 T-0157 的进度行里停手报冲突（`2026-12-04 02:5x`）：卡面反事实 B/C 期望末行 `197 处 · 12 种`，实测 `197 处 · 13 种`，它按判据②「种 = 去重键种类数」实现，两种说法互斥。

**复算，S8 的算术是对的**：

| 组 | 动作 | 处 | 种 |
|---|---|---|---|
| 基线 | — | 197 | 12 |
| A | `deep_delve` 加 `effect_scale` | 197+1 = **198** | 12+1 = **13** |
| B | `soul_reap` `exclusive_set:` → `exclusive:` | 197（改名不增删） | `exclusive_set` 仍在其余 9 份 ⇒ 旧种在、新种 +1 = **13** |
| C | `meteor_fall` `max_level:` → `max_lvl:` | 197（同上） | 同上 = **13** |

我 R162 写卡时的推理是「改名不是增删 ⇒ 处数与种数都不变」。**这句话只对「处」成立**：`处` 是逐键计数，改名 1:1 不改变总量；`种` 是**去重集合大小**，改名 = 删一个（但该键在别的文件还在，集合不减）+ 加一个（新键，集合加一），所以**必 +1**。这不是实现偏差。

**裁定：采纳 S8 的方案（A）—— 只改卡面期望，不动实现。** B/C 末行改为 `197 处 · 13 种 · 1 条`。
不采纳「把种定义为白名单内去重 + 纯新增未知键种类」（S8 给的方案 B）：那等于**把 typo 生成的键排除在统计外**，尺的汇总行会替配置掩盖错误，与 R162-c「白名单来源只能是读取点」同一条精神的反面。

## 2. 验收 T-0157 → VERIFIED（3/3，全离线）

| # | 卡面要求 | 实测 | 判 |
|---|---|---|---|
| 1 | 基线末行逐字 `共 17 份附魔定义 · 197 处顶层键 · 12 种 · 0 条问题`、`-v` 首行 `已检查 17 份附魔定义 · 白名单 13 键` | 逐字命中，EXIT=0 / EXIT=0 | ✅ |
| 2 | 反事实三组各恰 1 条、EXIT=1 | 1/1/1，EXIT 1/1/1（B/C 末行为裁定后的 `13 种`） | ✅（卡面数值经 §1 更正） |
| 3 | `check_all` `共 80 个脚本 · 跑成 80 · 跳过 0 · 红 0`、`wc` ≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条 | 80/80 · **92** · 1 · 0 · 静默 · 3 条 | ✅ |

反事实实测文案（逐字，每组从干净 defaults 重拷）：

```
A  [问题] deep_delve.json5: 未知顶层键 effect_scale（生成器原样丢弃、零告警）
   共 17 份附魔定义 · 198 处顶层键 · 13 种 · 1 条问题          EXIT=1

B  [问题] soul_reap.json5: 未知顶层键 exclusive（生成器原样丢弃、零告警）
   共 17 份附魔定义 · 197 处顶层键 · 13 种 · 1 条问题          EXIT=1

C  [问题] meteor_fall.json5: 未知顶层键 max_lvl（生成器原样丢弃、零告警）
   共 17 份附魔定义 · 197 处顶层键 · 13 种 · 1 条问题          EXIT=1
```

**R161-a 纪律执行到位**：改之前 `grep -n` 确认命中行在数据区 —— `soul_reap.json5:14` / `meteor_fall.json5:7` / `deep_delve.json5:7`，与卡面给的行号逐字一致；B 组用「第 14 行整行替换」而非 `str.replace(count=1)`，避开了 `soul_reap` 注释里的 `lifesteal` 字样。

附验（卡面判据④，未列进验收段但属硬判据）：

```
--dir 不存在            → [问题] enchantments目录读取失败 / 共 0 份 · 0 处 · 0 种 · 1 条问题   EXIT=1、无 traceback
titan_grip 写成 [1,2,3] → [问题] titan_grip.json5 解析失败：顶层不是对象
                          共 17 份附魔定义 · 185 处顶层键 · 13 种 · 2 条问题   EXIT=1
deep_delve weight 写空  → [问题] deep_delve.json5 解析失败：Expecting value: line 8 column 13 (char 133)
                          共 17 份附魔定义 · 185 处顶层键 · 12 种 · 1 条问题   EXIT=1
```

`185 = 197 − 12`（`deep_delve` / `titan_grip` 各 12 键）⇒ **失败文件只让自己退出、其余 16 份照旧计入**，与 T-0156 同一条「继续核」语义第二次被真测。

## 3. 读码复核（92 行全读，不退改）

- `read_defs:31-51` 先 `os.listdir` 探目录（`OSError → None`），逐份 `clean_json5` + `json.loads` + 「顶层不是对象」三次兜底，异常一律转 `(name, None, reason)`，没有一处能让栈逃出。
- 白名单 `TOP_KEYS:15-19` 13 键逐字与卡面一致；`SINGLE_KEY:21` 归一与 `check_numeric:31` 同口径。
- `main:71-79` 只做「键 ∉ 白名单」一个方向，缺键不判（归 `check_enchants`），`effects` 内部不判（归 `check_enchant_effects`）—— 无第二份真相。
- 汇总行 `86-87` 的 `种` 取 `len(seen)`（全量去重），与裁定一致。

## 4. 本轮缺口（数出来的）：`items/*.json5` 顶层未知键

`items` 是最大的一块内容面（15 份、玩家直接接触），`check_items.py` 把它拆成 4 类查（`SUBS`）：值域（`base`/`rarity`/`gem.tier`）、`stats` 属性键、引用（`set_id`/`abilities`/`affix_pools`）、形态（`sockets`/`weapon_attributes`）—— **「顶层多写了一个键」零覆盖**（`grep -n "未知" tools/check_items.py` 零命中；全仓 `未知键` 只命中 display / spawn / professions / scripts / skills / config_knobs / enchant_keys 七处）。

静默机制（读 `items/ItemContent.java` 坐实，唯一读取点 `ItemContentRegistry:37`）：

| typo | 读取点 | 后果 |
|---|---|---|
| `durability:` → `durabilty:` | `:101` `num()`，缺键**直接返 `base.defaultDurability()`** | 静默变成基底默认耐久（`num()` 只对「键在但非数字」告警，**缺键零告警**） |
| `rev:` → `rve:` | `:136` 同上 | `rev` 恒 0 ⇒ 存量物品的升级链静默断开（`ITEM-UPDATE.md`） |
| `set_id:` → `setid:` | `:157` `str()` | 物品静默不属于任何套装（`SetBonus.counts()` 按 `setId` 计件，穿满不给加成） |
| `weapon_attributes:` → `weapon_attribute:` | `:163` | 静默回落到 BetterCombat 默认动作（D15「武器内容必须带 `weapon_attributes`」失守） |
| `sockets:` → `socket:` | `SocketSpec:48` | 静默无孔（宝石无处可镶） |

基线现算（`clean_json5` 遍历，不是手数）：**15 份 / 125 处 / 15 种 / 0 条**。15 种 = `id` `base` `name` `rarity` `durability` `rev` `stats` `sockets` `weapon_attributes` `abilities` `set_id` `gem` `use` `consume` `repair`（`strip_vanilla_effects` 在 `:164` 有读取点、**15 份一份没用** —— 与附魔的 `primary_items` 同形，必须进白名单）。

## 5. 派 T-0158

`tools/` 下新建 `check_item_keys.py`（≤150 行）+ `check_all` **80→81**。白名单**逐字 16 键**，判据四条，基线 `共 15 份物品定义 · 125 处顶层键 · 15 种 · 0 条问题`，反事实三组（纯多余键 / 套装键 typo / 耐久键 typo）末行 `126·16·1`、`125·16·1`、`125·16·1`。

B/C 两组都用「改名」形态且**期望值已按 §1 的裁定算对**：两组的 `处` 都不变、`种` 都 +1。卡面把这条算术**写进卡里**，不许 S8 再推。

## 6. 口径（入 PLAN §13.166）

| 编号 | 口径 |
|---|---|
| R163-a | **「改名不是增删」只对逐键计数字段成立，对去重计数字段不成立**：`处`（逐键求和）改名 1:1 不变；`种`（去重集合大小）改名 = 旧键在他处仍在（不减）+ 新键首次出现（+1）⇒ **必 +1**。汇总行只要含一个去重字段，就不能用增删直觉推它 —— 要么写卡时逐组算一遍，要么卡面直接给算式（如 `种 = 12 + 1`）。 |
| R163-b | **S8 报 `NEED-S7` 且复算成立时，只改卡面、不改实现**：它是「卡面算术 vs 判据定义」互斥，不是代码错。裁定必须同时给「为什么这个数才对」的算式，否则下一张同族卡会再撞一次。**不许**为了迁就卡面去改统计口径（那等于让汇总行替配置圆场）。 |
| R163-c | **items 的顶层键白名单随 `ItemContent.parse` 的读取点走，是锁步对象**：`ItemContent` 加一个字段 ⇒ 必须同步 `check_item_keys.TOP_KEYS`，否则 `check_all` 红。这是有意的（与 §4.137 附魔白名单、§4.136 配置白名单同一机制），**别把它当噪声去放宽**。`strip_vanilla_effects` 属「允许但零使用」，与 `primary_items` 同形，不许当缺口报。 |
