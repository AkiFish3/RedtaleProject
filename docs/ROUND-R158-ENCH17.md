# R158 · 2026-12-02 22:5x~23:1x —— 验 T-0151（`effects` 家族尺落地）+ 验 T-0152（附魔一档 13→17 真机 4/4）+ 派 T-0153（技能树 1→2 棵）

## 1. 本轮定位

上一轮（R157）是「裁定 + 派单」，两张卡都在 `[DONE]` 等收口 ⇒ 本轮先做验收，在制品清零后再派新卡（T-0153：法师技能树）。**两张卡都没有回退**，S8 交付零偏差。

## 2. 验 T-0151（`tools/check_enchant_effects.py`）→ VERIFIED

三条验收逐条对：

| # | 卡面期望 | 实测 |
|---|---|---|
| ① | 干净面 `共 13 份附魔 · 15 处组件引用 · 0 条问题` EXIT=0 | 现盘 **`共 17 份附魔 · 19 处组件引用 · 0 条问题`** EXIT=0；把 T-0152 的四份剔掉后副本逐字 **`13 / 15 / 0`** |
| ② | typo 恰 1 条、`operation` typo 恰 1 条、缺目录 1 条无栈 | 逐条命中（见下） |
| ③ | `check_all` 77/77 红 0、`check_checkall` 0、`wc -l` ≤200、numstat `1 0`、禁词 0 | **77/77 红 0**、`共 1 份清单 · 0 条问题`、`191`、`1	0`、`0` |

**基线漂移不是失败（R158-c）**：卡面把基线写死 13 份，是 R157 派单时的时点；T-0152 的 4 份内容已落盘 ⇒ 现盘 17 份。判据取「**同一份代码在 13 份子集上读出 13/15/0**」，而不是硬对绝对值。

```
共 13 份附魔 · 15 处组件引用 · 0 条问题            # 剔掉 T-0152 四份后的副本，EXIT=0
[问题] enchantments/super_sharpness.json5  未知组件 minecraft:damage_typo（…30 个里）     # 恰 1 条
共 17 份附魔 · 19 处组件引用 · 1 条问题            EXIT=1
[问题] enchantments/supreme_efficiency.json5 组件 minecraft:attributes 第 1 项形态不符（…）  # 恰 1 条，证明 _ATTR 分支真在核
[问题] enchantments 目录读取失败                                                          # 无 traceback
共 0 份附魔 · 0 处组件引用 · 1 条问题              EXIT=1
```

判据④（未知组件只报一条再 `continue`）**成立**：`damage_typo` 只出 1 条，没有再连带「形态不符」。

## 3. 验 T-0152（附魔一档 13→17）→ VERIFIED

- 静态：`check_enchants` **17 文件/0**、`exclusive` **17 份/0**、`args_sync` / `cost_forms` / `slot_forms` / `definition_ints` 各 0；`check_enchant_effects` **17 份 / 19 处 / 17 种 / 0 条**（新增 4 个 distinct 组件）。
- 清单/lang：`check_defaults` **94·94·0**；`gen_enchant_lang.py` 两遍**第二遍零 diff**、`check_lang` 0、两份 lang numstat 各 `4	0`。
- 形态：`git status` **10 条**（本卡 8 + T-0151 未合流 2，S8 已如实归因）；ConfigStore `4	0`；四份 `wc -l` **26/25/26/25**、CR 0、禁词 0、`clean_json5` 全解析。

### 真机（构建 1 次 + 测试服 2 启 2 停）

构建 EXIT=0（锁取删 12s，jar **724857 B**，R156 为 722069，+2788 B = 四份 JSON5；`unzip -l` `defaults/enchantments/` **17 份**）。

| 启 | 读数 |
|---|---|
| 第 1 启 `Done (2.519s)` | config **13→17**、datapack **14→18** 补种齐；`/enchant` 四条**全 `Can't find element`**（R154-c **第四次**复现）；1 条 `Tried to load invalid item`（R157 探针残留，见 §4） |
| 第 2 启 `Done (2.420s)` | ERROR **4 条全是第三方 `RecipeManager`**、invalid item **0**、RedtaleProject WARN/ERROR **0**；`enchant list` **18 条 = 17 + `frost_edge`**；`/enchant` 四条**全命中**：`deep_delve III` / `hunter_insight I` / `plated_core I` / `meteor_fall I` |

回读：`data get entity @e[tag=r158t,limit=1] HandItems[0]` → `{components: {"minecraft:enchantments": {levels: {"redtale_project:meteor_fall": 1}}}, id: "minecraft:mace"}`。

**反向控制（本轮新加，卡面没有）**：同一条 `meteor_fall` 对 `minecraft:stick` 报 `Stick cannot support that enchantment` ⇒ `#minecraft:enchantable/mace` 标签门真在生效。只验正例的话，「附魔对任何物品都能附」这种 bug 会漏。

## 4. 真发现：探针残留的「死而未被移除」实体（R158-b）

第 1 启那条 `Tried to load invalid item: 'Failed to get element redtale_project:t157a; …t157d'` 不是本轮内容问题，是 R157 预验的残留。定位过程值得记：

- `@e[type=!item]` 全量扫只有经验球；`@e[type=item]` 只有腐肉 ⇒ **实体选择器扫不到它**。
- 存档里 `grep` 也搜不到（区段 zlib 压缩）。
- 正解：写 20 行 python 解 `world/entities/r.0.0.mca` 的 1024 个区段（`zlib.decompress` 后 `b't157' in chunk`）⇒ 命中 chunk (0,0)：一只 `Tags:[r157t]`、`Health 0`、手持四附魔钻石剑的僵尸。
- 它 `Health 0` 但未被移除 ⇒ `kill @e[tag=r157t]` 报 **`No entity was found`**，`@e` 也扫不到；**`save-all flush` 让区块重写后自然消失**（复查区段 `hit False`），第 2 启 0 条 invalid item。

⇒ 口径：判 `Tried to load invalid item` 来源时，先按「存档面」找（解压 `region`/`entities` 的 mca 而不是 `grep`），再判是不是本轮内容；**残留实体可能既不响应 `@e` 也不响应 `kill`，`save-all flush` 是清场手段**。

## 5. 派 T-0153（在制品 1/3）

理由靠数：12 条技能里 `unlock_skill` 全仓只有 **2 个节点**（`gale_slash` / `quake_slam`），`abilities` 只让 6 件武器能右键放技能且可选武器已用完（T-0143/0144）⇒ 其余技能没有玩家获取路径。

卡面：新建 `jobs/mage.json5`（18 行）+ `skill_trees/mage_arcane.json5`（89 行，**16 个节点**：4 条属性枝 + 9 条 `unlock_skill` + root），`ConfigStore` 恰 **+2 行**；`ram_charge` 故意不进法师线（留给战士树扩枝）。做完：技能树 **1→2 棵**、职业 **2→3**、`unlock_skill` **2→11**。

派前副本预验（`E:/tmp/r158card/defaults`，已删）：`check_trees --dir` **`共 2 个文件 · 0 条问题`**、`check_tree_reach --trees … -v` **`已检查 2 棵树 · 26 个节点 · 0 个不可达`** ⇒ 属性全部落在 80 条表内、`classes` 能对上新建的 `mage` 职业、9 个 `unlock_skill` 全部命中在役技能 id。

## 6. 口径 §13.161

| 编号 | 口径 |
|---|---|
| R158-a | **MSYS 路径只在 argv 上被转换**：bash 里 `/e/tmp/x` 作为参数传给 `python` 会被转成 `E:\tmp\x`，但 heredoc / `python -c` 里的**字符串字面量不会** ⇒ `open('/e/tmp/...')` 必 FileNotFound。夹具一律写 `E:/tmp/...`。 |
| R158-b | **探针残留实体可能「死而未被移除」**：`Health 0` 的实体既不进 `@e` 也不响应 `kill`，只留一条启动期 `Tried to load invalid item`；`save-all flush`（区块重写）是清场手段。定位靠解压 `world/entities/*.mca` 搜字节，不靠 `grep`/选择器。 |
| R158-c | **基线读数随内容增长，判据取「子集复现」**：卡面写死的 `13 份 / 15 处` 是派单时点；同一份尺在「剔掉本轮新增文件」的副本上读出逐字原基线，才算「尺没被放松」。硬对绝对值会把正常增长判成回归。 |
| R158-d | **注册表类内容的验收要有反向控制**：`/enchant` 四条正例只能证「注册成功」，再加一条同附魔对不合法基底（`stick`）被拒，才证「标签门在生效」。同 R32 的 A/B 组、R157-c 的隔离探针一脉。 |

## 7. 门禁与环境

- 七门禁全 0（`check_all` **77/77 · 红 0**、`check_tasks` **153 卡 / 在制品 1 / 0 问题**、`check_contracts`、`check_docs`、`rounds`/`ownership`/`checkall`）。
- 构建 **1 次**（锁取删 12s）；测试服 **2 启 2 停**（`Done (2.519s)` / `Done (2.420s)`，均已 `stop` 正常退出，25567 无 LISTEN）。
- **正式服未触碰**（25565~25579 全程无 LISTEN）。
- live jar 备份 `.r157.bak`（722069 B）；探针僵尸已 `kill` + `save-all flush` 清残留；`/e/tmp/r158s7`、`/e/tmp/r158card` 夹具已删；构建锁无残留。
