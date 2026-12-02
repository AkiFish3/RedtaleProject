# R159 · 2026-12-03 05:0x~05:3x —— 验 T-0153（技能树 1→2 棵，`reload` 份数口径纠偏）+ 派 T-0154（战士树扩枝，`unlock_skill` 11→12）

## 1. 本轮定位

T-0153 在 `[DONE]` 等收口 ⇒ 先验，在制品清零后再派一张小的内容卡（`ram_charge` 收尾）。S8 交付零偏差，没有 NEED-S7、没有打回。

## 2. 验 T-0153（`mage_arcane` 树 + `mage` 职业）→ VERIFIED

| # | 卡面期望 | 实测 |
|---|---|---|
| ① | `check_trees` `共 2 个文件 · 0 条问题`；`check_tree_reach -v` `2 棵树 · 26 节点 · 0 不可达` | 逐字命中，双 EXIT=0 |
| ② | `check_defaults` `96 · 96 · 0`；`check_all` 末行 `77 个脚本 · 跑成 77 · 跳过 0 · 红 0` | 逐字命中 |
| ③ | `git status` 恰 4 条；ConfigStore numstat `2 0`；`wc -l` 18 / 89；CR 0；禁词 0；`clean_json5` 解析（16 节点 / `max_level` 60） | 逐字命中（`nodes 16` / `classes ["mage"]` / `max_points 36` / `unlock_skill 9` / job `redtale_project:mage`） |

### 真机（构建 1 次 + 测试服 1 启 1 停）

- 构建 EXIT=0（锁取删 <1s），jar **727134 B**（R158 = 724857，+2277 B = 两份新 JSON5）；`unzip -l` 里 `defaults/jobs/` **3 份**、`defaults/skill_trees/` **2 份**。
- 启 `Done (2.268s)`：live 补种 2 份（`jobs/` 2→3、`skill_trees/` 1→2），**零 RedtaleProject WARN/ERROR、零 `Tried to load invalid item`**（R158 的 `save-all flush` 清场后遗症已消失，反证 R158-b 的处置有效）。
- `redtale reload` → `2 棵技能树`、`（100 份配置文件）`。
- `tree list` → `技能树 2 棵 · 节点 26 个 · 点数上限 57`；两行明细 `mage_arcane · 节点 16 · 点数 36` / `warrior_vanguard · 节点 10 · 点数 21`。
- `tree skills mage_arcane` → `声明技能 9 条`，9 个 id 逐条对上（`arc_bolt` / `shard_volley` / `ember_burst` / `void_grasp` / `frost_lance` / `grave_bind` / `blink_step` / `ember_ward` / `blood_mend`）。
- `tree state mage_arcane` → `上限 36 点 · 节点 16 个（控制台不读玩家存档）`。
- **欠账 D-03**：玩家侧「点数从哪来 / 点了节点真解锁技能」未取证 —— 控制台没有玩家上下文，须真人上线。与 D-02（装备属性/附魔行为）同族，不重复记。

## 3. 口径修正：`reload` 份数 ≠ `check_defaults` 份数（R159-a）

卡面写「`reload` 94→96」，实测 **100**。逐项拆：live 目录现查 **100 份 `*.json5`** = 默认 **96** + **4 份 Nov-16 遗留探针配置**：

```
items/probe_hungry.json5        270 B  2026-11-16 09:54
items/t_test_sword.json5        216 B  2026-11-16 00:34
items/t_upg_sword.json5         289 B  2026-11-16 07:07
weapon_attributes/test_sword.json5  421 B  2026-11-16 00:34
```

回查历史：R156 `reload` 90→94 时 `check_defaults` 是 90 —— 同样多 4。所以 `reload` 的「份」一直是 **live 全量**，不是「默认清单条数」；卡面把它写成默认条数是我方记账错误，不是 S8 的问题。判据改成 **`reload 份数 = check_defaults 份数 + live 残留份数`**，并把 4 份遗留文件登记为已知常量（不删：它们是早期验收夹具、清掉会改基线读数，且无害）。

> 这 4 份也解释了为什么每轮 `reload` 读数总比 `check_defaults` 多 4。以后写卡一律写「份数增量」（本卡 +2）而非绝对值。

## 4. 派 T-0154（在制品 1/3）

缺口是为 1 条技能：全仓 12 条技能里 11 条已有 `unlock_skill`，唯一剩下的 `redtale_project:ram_charge` 是 T-0153 明确「留给战士线」的。战士树第 4 列（`pos[3,*]`）全空、现有 10 节点 Σcost 19 对 `max_points` 21 还有 2 点余额 ⇒ 加 3 节点（1+3+2=6）后 Σ25、`max_points` 21→25 正好吃满。

派前副本预验（`E:/tmp/r159card/defaults`，已删）：`check_trees --dir` `共 2 个文件 · 0 条问题`、`check_tree_reach --trees … -v` `已检查 2 棵树 · 29 个节点 · 0 个不可达`、文件 80 行、`clean_json5` 解析 OK。⇒ 卡面形态已被尺证明，S8 只做落盘。

新开池 **C107**（本卡）、**C108**（二档附魔 0 条 + 行为面不可验，等 Aki 定口径）。

## 5. 门禁与环境

- 七门禁全 0：`check_all` **77/77 红 0**、`check_tasks` **154 卡 · 在制品 1 · 0 问题**、`check_contracts` **135**、`check_docs`（见 PLAN §13.162 实读数）、`check_rounds` / `check_ownership` / `check_checkall` 各 0。
- 构建 1 次（锁取删 <1s）、测试服 **1 启 1 停**（`Done (2.268s)`，RCON `stop` 干净退出、25567/25577 仅 TIME_WAIT 无 LISTEN）、**正式服未触碰**（25565~25579 全程无 LISTEN）、live jar 留 `.r158.bak`、夹具 `E:/tmp/r159card` 已删、无锁残留。
