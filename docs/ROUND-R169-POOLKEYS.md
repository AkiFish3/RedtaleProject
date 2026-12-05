# R169 · 2026-12-05 18:2x~18:4x · 验 T-0163（等级/职业两级键尺）+ 同族面普查 + 派 T-0164（词条池两级键尺）

## 1. 本轮做了什么

| # | 动作 | 结果 |
|---|---|---|
| 1 | 验收 **T-0163**（`check_level_keys.py`） | **VERIFIED**：3/3 逐字 + 判据④四边界，S8 零偏差 |
| 2 | 同族「未知键」面普查（14 子目录 + 6 根文件） | 真静默面**只剩 `affix_pools/`**；`skill_trees` 早有 WARN 排除 |
| 3 | 派 **T-0164**（`tools/` 下新建 `check_affix_pool_keys.py`，`check_all` 86→87） | 在制品 **1/3** |

**里程碑**：M0/M1/M2 已完成，M3 内容面持续补网、M4 附魔接口一档 17 条达标、M7 等级/职业线内容已落地；本轮仍属「离线对账网」范畴，**无 Java 改动、未构建、未起服**。

## 2. 验收 T-0163（逐条证据）

### 2.1 基线
```
$ python tools/check_level_keys.py
共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题      EXIT=0

$ python tools/check_level_keys.py -v | head -1
已检查 4 份等级/职业定义 · 白名单 顶层 6 键 / 曲线 4 键
```

### 2.2 反事实三组（副本 `E:/tmp/r169fx`，每组重拷干净 defaults）

| 组 | 构造 | 问题数 | 末行 | EXIT |
|---|---|---|---|---|
| A | `levels/main.json5` 加 `icon: "minecraft:book",` | 1 | `顶层 24 处/7 种 · 曲线 12 处/4 种 · 1 条问题` | 1 |
| B | `jobs/miner.json5` 单文件 `base: 80.0` → `bse: 80.0` | 1 | `顶层 23 处/6 种 · 曲线 12 处/5 种 · 1 条问题` | 1 |
| C | **全库 4 处** `    base: ` → `    bse: ` | **4** | `顶层 23 处/6 种 · 曲线 12 处/4 种 · 4 条问题` | 1 |

C 组是重点：汇总数字与基线**一字不差**（`23/6`、`12/4`），只有问题数 0→4 ⇒ 问题清单不是从汇总行反推的（R164-a）。逐文件分布 `main`/`mage`/`miner`/`warrior` 各 1 条（R167-b）。替换前 `grep -n "    base: "` 四份各恰 1 处（`main:11` / `mage:10` / `miner:10` / `warrior:9`），全在数据区（R161-a）。

### 2.3 判据④ 四边界

| 边界 | 读数 |
|---|---|
| `levels/` 缺失 | `3 份 / 3 条曲线 / 顶层 18 处·6 种 / 曲线 9 处·4 种` + `levels目录读取失败` 1 条、无栈、`jobs/` 照核 |
| `zz_bad.json5` 语法错 | `5 份 / 4 条曲线 / 23 处 / 12 处` + 1 条 ⇒ **份含坏档、键不计**（R168-a） |
| `zz_arr.json5` 顶层数组 | 同数 + `解析失败：顶层不是对象` 1 条 |
| `miner` 的 `curve` 写成字符串 | `4 份 / 3 条曲线 / 23 处 / 9 处·3 种` + `curve 不是对象，已跳过该曲线` 1 条 |

### 2.4 形态
`check_all` **86/86 红 0**、`wc -l` = **109**（≤150）、`def main` = 1、禁词 0、`py_compile` 静默、`git status --porcelain` 恰 3 条（numstat `1 0` + `2 1`）。

## 3. 同族面普查（本轮方法论产出）

判缺口的三个条件：①有没有 `check_*` 在读它 ②那个脚本有没有「未知键」分支 ③L1 解析器有没有未知键 WARN。三列全空 = 真缺口。

| 面 | 尺 | 结论 |
|---|---|---|
| `affixes/`(12) | `check_affix_keys` | 已覆盖（T-0160） |
| `drops/`(7) | `check_drop_keys` | 已覆盖（T-0161） |
| `enchantments/`(17) | `check_enchant_keys` | 已覆盖（T-0157） |
| `items/`(15) | `check_item_keys` | 已覆盖（T-0158） |
| `mobs/`(8) | `check_mob_keys` | 已覆盖（T-0159） |
| `sets/`(2) | `check_set_keys` | 已覆盖（T-0162） |
| `levels/`+`jobs/`(4) | `check_level_keys` | 本轮 VERIFIED（T-0163） |
| `professions/`(2) | `check_professions:104-105` | 已有未知键分支 |
| `scripts/` `skills/` `spawn_rules/` `display` `spawn` | 各自已有尺 | 已覆盖 |
| `skill_trees/`(2) | —— | `SkillTreeSpec.java:45`（顶层）+ `:53`（节点）**已有 WARN** ⇒ 不是静默面，离线尺优先级低 |
| **`affix_pools/`(2)** | 两把池尺都不核「多写」 | **唯一真静默面** → T-0164 |

## 4. 派 T-0164（词条池两级键尺）

- 文件：`tools/` 下新建 `check_affix_pool_keys.py`（≤150 行）
- 白名单：`POOL_KEYS` = `id`/`applies_to`/`slots`/`prefix`/`suffix`/`core`（读取点 `AffixPools.parsePools:89/117/112/100` + `KINDS:46`）；`SLOT_KEYS` = `prefix`/`suffix`/`core`（`:114-116`）。
- **覆盖率（R168-b 前置）**：`core` 顶层只 1/2 份；`slots` 三子键 2/2 ⇒ C 组只能选 `slots.prefix`。
- 基线（探针现算）：`共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题`。
- 反事实：A 顶层 `icon` → `12·7`；B 单文件 `slots.prefix→prefx` → `slots 6 处/4 种`；C **全库 2 处** → `11·6`+`6·3`+**2 条**（全同组，逐文件各 1 条）。
- 静默链路（`parsePools:83-120`）：`slots:` 缺键 → 三段槽位全 0 → **整池零词条**；`slots.prefx` → 该段 0 槽；顶层段名 `prefx:` → 该段零候选、`pick` 返 null → 外层 `break` 槽位留空；`applies_To:` → 空表 ⇒ 池永不命中。

## 5. 卡点 / 待拍板

- **无新增卡点**。仍挂：C93（三原语缺观测面，归 S7）/ C94 剩 5 条技能无合法宿主 / C98 三只怪无自然刷怪入口 / C102 datapack 孤儿语义 / C105 `crossbow_charge_time` 叠负 / C110 `amulet` 不是装备 / Q-016 / Q-021~Q-026 等 Aki。
- M7 真机（D-03 玩家侧解锁链）仍欠真人玩家，非本队列能补。

## 6. 环境与收尾

- 未构建（无 Java 改动）、未启测试服、**正式服未触碰**、夹具 `E:/tmp/r169fx` 与 `tools/__pycache__` 已清、无构建锁。
