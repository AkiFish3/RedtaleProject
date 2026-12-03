# R160 · 2026-12-03 11:1x~11:3x —— 验 T-0154（`unlock_skill` 11→12 收口）+ 派单前否掉「`amulet` 词条池」+ 派 T-0155（词条 `stats` 首尺）

## 1. 本轮定位

T-0154 在 `[DONE]` 等收口 ⇒ 先验、清零在制品再派一张。S8 交付零偏差、无 NEED-S7、无打回。

派单这一步本轮的真正产出不是「派了哪张卡」，而是**否掉了一张本来很顺手的坏卡**：按「4 件 `base: amulet` 零词条」派第三池，预验时发现那 4 件全不是装备。

## 2. 验 T-0154（战士树扩枝 3 节点）→ VERIFIED

| # | 卡面期望 | 实测 |
|---|---|---|
| ① | `check_trees` `共 2 个文件 · 0 条问题`；`check_tree_reach -v` `2 棵树 · 29 节点 · 0 不可达` | 逐字命中，双 EXIT=0 |
| ② | `check_defaults` `96 · 96 · 0`；`check_all` 末行 `77 个脚本 · 跑成 77 · 跳过 0 · 红 0` | 逐字命中 |
| ③ | `git status` 恰 2 条；numstat `15 1` 或 `15 2`；`wc -l` 80；CR 0；禁词 0；`clean_json5` 解析 `nodes 13` / `max_points 25` / `unlock_skill` 3 | numstat **`16 2`**（S8 已在进度行报差额 = `max_points` 那行 1 增 1 删，S7 漏算）；其余逐字命中（`nodes 13` / Σcost **25** / `unlock_skill 3`） |

### 真机（构建 1 次 + 测试服 1 启 1 停）

- live 同步：先 `diff` live ↔ 仓库 —— 恰卡面那两处（注释 + `max_points`）+ 14 行插入，**无历史漂移**（R153-a 的坑本轮没踩）→ `.r159.bak` → 按 LF 写入 → `cmp` **IDENTICAL**、CR **0**。
- 构建 EXIT=0（锁取删），jar **727228 B**（R159 = 727134，+94 B）；`unzip -l` 里 `defaults/skill_trees/` 2 份、`warrior_vanguard.json5` 入口 **4296 B** = live 字节数。
- 启 `Done (2.218s)`，RCON：
  - `tree list` → `技能树 2 棵 · 节点 29 个 · 点数上限 61`；明细 `mage_arcane · 16 · 36` / `warrior_vanguard · 13 · 25`。
  - `tree skills warrior_vanguard` → `声明技能 3 条`：`gale_slash` / `quake_slam` / **`ram_charge`**。
  - `tree state warrior_vanguard` → `上限 25 点 · 节点 13 个`。
  - `redtale reload` → `2 棵技能树`、`100 份配置文件`（零新增文件，符合 R160-a）。
  - `skill list` → 12 条 / 32 effect / 原语 13 种（零回归）。
- 日志：RedtaleProject **WARN 0 / ERROR 0**、`Tried to load invalid item` **0**；`stop` 干净，25567/25577 无 LISTEN。
- **M7「12 条技能全部有玩法获取路径」收口**（玩家侧真正点节点 / 解锁仍需真人，D-03 不变）。

## 3. 派单：先否掉一张坏卡（本轮最重要）

拟派的卡：`affix_pools/amulet_common.json5` + 4 条护身符词条（理由与 C81「护甲零词条」、C100「三把武器零池」同族 —— 数出来 `amulet` 是唯一「有现役内容、零池」的基底）。

判据③预验阶段读文件时发现：

| 文件 | `base` | 实际是什么 |
|---|---|---|
| `items/gem_ruby.json5` | amulet | 宝石（`gem:` 段） |
| `items/gem_sapphire.json5` | amulet | 宝石 |
| `items/demo_stew.json5` | amulet | 消耗品（`use:` 段） |
| `items/demo_whetstone.json5` | amulet | 消耗品 |

`amulet` 只是 **14 基底的「非护甲外观顶替」**（14 基底里没有食物/宝石格，Q-016 待拍板）。而 `ItemFactory.build` → `rollAffixes(content, random)`（`:117` / `:142-149`）**没有 kind 门**：给 `amulet` 配池，词条会照摇到宝石和浓汤的 `ContentData.rolledStats` 上。

⇒ 坏卡否掉，转池 **C110**（等 Aki 定 Q-016：要不要真做护身符装备 + 专属模型）。口径写进 R160-c。

## 4. 派 T-0155（词条 `stats` 首尺）

缺口靠数：

```
grep -n "stats" tools/check_affix_*.py      # 零命中（5 把词条尺分别管 item_level / kind / 池引用 / 等级截断 / 权重截断）
grep -n "_stats" tools/check_items.py       # :63 :66 :100 :137 —— 只喂 items / gems / set bonuses
```

运行期两种坏法不对称：

| 写错的东西 | 运行期行为 | 证据 |
|---|---|---|
| `stats` 的属性键（`attack_dmg`） | **有** WARN、该键被跳过 | `AffixPools.java:211` `stats.<key> 不是已知属性，已跳过` |
| 曲线子键（`per_level`） | **零告警**，按 0 处理 | `AffixPools.java:265-270` `number()` 对缺键直接 `return 0` |

⇒ 与 R156-a（附魔组件名写错静默不注册）同族：静默降级只能靠离线尺兜。

卡面（`docs/TASKS.md` T-0155）：`tools/` 下新建 `check_affix_stats.py`（≤180 行，四条判据：`stats` 非空对象 / 属性键 ∈ 80 表 / 值两形态 + 曲线子键白名单 `{base, per_item_level, spread, max_spread}` / 汇总行逐字）+ `check_all` +1 行（77→78）。基线 R160 现算：**12 份 / 14 处 / 11 种属性 / 曲线对象 12 处 / 0 条**。

派前已核（不是估算）：`python -c` 用 `check_progress.read_attrs()`（80 条）+ `normalize()` 走出 11 种属性名单（`critical_strike_chance` / `critical_strike_power` / `armor` / `armor_toughness` / `attack_damage` / `knockback_resistance` / `max_health` / `physical_damage` / `pve_damage` / `pvp_damage` / `undead_damage`）。

## 5. 口径（§13.163）

- **R160-a** 改「已存在」默认文件的卡，`check_defaults` 与 `reload` 份数都不变 ⇒ 真机判据只能是内容面读数。
- **R160-b** 卡面 numstat 预估不是门；判据 = 最终行数 + 内容逐字 + 解析结果。
- **R160-c** 「基底零内容/零词条」先验「这个基底上挂的是不是真装备」。
- **R160-d** 曲线子键 typo = 静默降级（缺键 `return 0`）。

## 6. 数字

- 门禁：`check_all` **77/77 红 0**、`check_tasks` **155 卡 · 在制品 1 · 0 问题**、`check_contracts` **134 条 · 0 问题**、`check_docs` **175 份 / 672 引用 / 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0。
- 环境：构建 1 次（锁取删）、测试服 **1 启 1 停**、**正式服未触碰**（25565~25579 全程无 LISTEN）、live jar `.r159.bak` + live `warrior_vanguard.json5` `.r159.bak`、夹具 `E:/tmp/r160card`（amulet 坏卡预验）已删、无锁。
- 技能树：**2 棵 / 29 节点 / 61 点**；`unlock_skill` **11→12**（12 条技能全有解锁链）。
