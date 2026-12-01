# R155 · 验 T-0149（附魔一档 5→9 收口）+ 派 T-0150（一档 9→13，四条新组件面已预验）

- 日期：2026-12-02 04:0x~04:3x
- 里程碑：**M4 附魔一档内容量 5→9 收口**（D32 数据点：`effects` 组件种类 5→8）；派出第二批继续向 §10 的 15~20 条推进
- 卡板：T-0149 `[DONE]` → **`[VERIFIED]`**；派 **T-0150**（在制品 1/3）

## 1. 静态验收（三条，逐字）

| 项 | 读数 |
|---|---|
| `check_enchants.py` | `共 9 个文件 · 没有发现问题 ✓` EXIT=0 |
| `check_enchant_cost_forms.py` | `共 1 份附魔代价字段口径对账表 · 0 条问题` |
| `check_enchant_slot_forms.py` | `共 1 份附魔槽位字段口径对账表 · 0 条问题` |
| `check_enchant_definition_ints.py` | `共 1 份附魔定义整数字段口径对账表 · 0 条问题` |
| `check_enchant_exclusive.py` | `共 9 份附魔互斥引用表 · 0 条问题` |
| `check_enchant_args_sync.py` | `共 1 份附魔脚本参数对账表 · 0 条问题` |
| `check_defaults.py` | `清单 86 条 · 磁盘 86 个 · 问题 0 条` |
| `check_all.py` | `共 76 个脚本 · 跑成 76 · 跳过 0 · 红 0` EXIT=0 |
| `check_lang.py` | `共 2 个文件 · 0 条问题` |

形态：`git status --porcelain` 恰 **8 条**（4 新建 JSON5 + ConfigStore + en_us + zh_cn + TASKS）；numstat `4	0` 三处；四份新文件 `wc -l` **30 / 25 / 50 / 34** 与卡面逐字相等；CR **0**；禁词 **0**。

## 2. 真机（构建 + 测试服 2 启 2 停）

- 构建 `gradle build --offline` EXIT=0（锁取删约 40s），jar **718775 B**（R154 = 715340，+3435 B = 四份 JSON5）；`unzip -l` 确认 jar 内 `redtale/defaults/enchantments/` **9 份**（+目录项）。
- live 部署：`mods/redtale_project-0.1.0.jar` `.r154.bak` 备份 → 覆盖新 jar（`stat` 前后各一次，718775 命中）。
- **第 1 启** `Done (2.493s)`，两类报错各 4 条：

```
[TagLoader] Couldn't load tag minecraft:in_enchanting_table as it is missing following references:
    redtale_project:multishot_plus / supreme_efficiency / supreme_protection / supreme_unbreaking
[ItemStack] Tried to load invalid item: 'Failed to get element redtale_project:supreme_unbreaking ...'
```

- **第 2 启** `Done (2.569s)`：**TagLoader 0 / 无效物品 0 / RedtaleProject WARN·ERROR 0**。
- `redtale enchant list` → **10 条**（9 内容 + `frost_edge` 残留，R24 既有口径）；`redtale reload` → **90 份**（R154 为 86，+4 = 四份新默认文件）；`redtale status` → 内容 18 件 / 基底 14 / 属性 80。
- **原版 `/enchant` 四条各命中一次，`data get` 回读**：

| 附魔 | 物品 | 回读组件 |
|---|---|---|
| `redtale_project:supreme_unbreaking` | 钻石剑 | `{levels: {"redtale_project:supreme_unbreaking": 3}}` |
| `redtale_project:supreme_efficiency` | 钻石镐 | `{levels: {"redtale_project:supreme_efficiency": 4}}` |
| `redtale_project:supreme_protection` | 钻石胸甲 | `{levels: {"redtale_project:supreme_protection": 3}}` |
| `redtale_project:multishot_plus` | 弩 | `{levels: {"redtale_project:multishot_plus": 1}}` |

- `stop` 后 25565~25579 无 LISTEN；**正式服未触碰**。

## 3. 本轮真发现：首启两类错是 R154-c 的完整形态（R155-a）

`ConfigStore` 补种 → 生成器写 datapack（首启后 `world/datapacks/.../enchantment/` 已多出 4 份，共 10 份）→ 但**本次启动的注册表快照已经定完**，于是 tags 缺引用、存档面物品解不出。第二次启动 0 条。**判「内容卡失败」前先数重启次数**，这与 R154-c「新增附魔必须重启」是同一件事的两半：reload 两次不够、重启一次才够。

顺带确认：R154 预验的残留不止 config 与 datapack，**存档面还留着 4 件带新附魔的物品**（首启 4 条 `Tried to load invalid item` 的来源）。

## 4. 派前预验（R154-b 续）与清场

四条候选 `effects` 形态全部有原版样张：`ammo_use`（infinity）/ `projectile_piercing`（piercing）/ `fishing_time_reduction`+`fishing_luck_bonus`（lure + luck_of_the_sea）/ `repair_with_xp`（mending）。投进 live、**重启两次**后 `/enchant` 四条全命中：

| 候选 | 物品 | 回读 |
|---|---|---|
| `endless_quiver` | 弓 | `{levels: {"redtale_project:endless_quiver": 1}}` |
| `deep_pierce` | 弩 | `{levels: {"redtale_project:deep_pierce": 4}}` |
| `master_angler` | 钓竿 | `{levels: {"redtale_project:master_angler": 3}}` |
| `super_mending` | 钻石剑 | `{levels: {"redtale_project:super_mending": 1}}` |

`TagLoader` 全程 0。清场按新口径（R155-d）：删 config 4 份 → `redtale reload`（日志 `删除 4 条`，tags 回到 **9 条引用**）→ 停服 → 删 datapack 4 份孤儿 json → 目录回 **10 份 = 9 + `frost_edge`**。

## 5. 派 T-0150（附魔一档 9→13）

- 缺口靠数：`PLAN.md` §10 一档目标 **15~20** vs T-0149 验后 **9**（仍缺 6~11）。本卡补 4 条，五条**仓库未出现过的组件**全部有原版样张。
- 互斥 tag 现查：`exclusive_set/bow` = `[infinity, mending]`、`exclusive_set/crossbow` = `[multishot, piercing]` ⇒ `endless_quiver` 挂 bow、`deep_pierce` 挂 crossbow（与 `multishot_plus` 三选一）；钓鱼与修补不写 `exclusive_set`（原版那两条也没有）。
- 副本预验：`check_enchants --dir` → `共 13 个文件 / 0`；五项附魔尺各 0（`exclusive` 打 `13 份`）。四份行数 **30 / 26 / 34 / 26** 已写进卡面。
- 新开池 **C103**：一档再往上只剩四项**无原版样张**的组件（`mob_experience` / `block_experience` / `armor_effectiveness` / `smash_damage_per_fallen_block`）+ `crossbow_charge_time`（叠负风险），需要先做 codec 调研或 Aki 拍板，不能直接派 S8。

## 6. 口径（§13.158）

| 编号 | 一句话 |
|---|---|
| R155-a | 新增附魔首启**必刷**两类错（TagLoader 缺引用 + 存档面 invalid item），判失败前先数重启次数；第二次启动才是判据 |
| R155-b | 原版 `/enchant` **只吃主手**：护甲/副手附魔先 `item replace ... weapon.mainhand` 换手，否则 `cannot support that enchantment` 形似「没注册」 |
| R155-c | `redtale reload` 份数随新增默认文件增长（86→90），是新增内容卡的第二证据；但删文件时 datapack 产物不会自动删 |
| R155-d | 预验清场要「双盘 + reload 重写 tags」：先 reload 重建 tags（回 9 引用）→ 停服 → 再删 datapack 孤儿 |

## 7. 环境

| 项 | 状态 |
|---|---|
| 构建 | 1 次（锁取删 40s），jar 718775 B |
| 测试服 | **4 启 4 停**（验 T-0149 两启 + 派前预验两启），全 `stop` 干净 |
| 正式服 | **未触碰**（25565~25579 全程无 LISTEN） |
| 备份 | live jar `.r154.bak`；预验 4 份 live 配置与 4 份 datapack 产物已删 |
| 夹具 | `/tmp/r155/`、`/tmp/vanilla-ench/` 已删；实体与掉落物已清 |
| 门禁 | 七门禁全 0（check_all 76/76、tasks **150** 在制品 1、contracts **131**、docs **171 份/663 引用**、rounds/ownership/checkall） |
