# R168 · 验 T-0162（套装两级键尺）+ 派 T-0163（等级/职业两级键尺）

> 2026-12-05 12:1x~12:3x · S7 轮次 · 全离线（无 Java 改动、未构建、未启测试服）

## 1. 验收 T-0162 → VERIFIED

3/3 逐字命中，S8 零偏差。

| 项 | 期望 | 实测 | 判 |
|---|---|---|---|
| 基线末行 | `共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题` | 逐字 | ✅ |
| `-v` 首行 | `已检查 2 份套装定义 · 白名单 顶层 4 键 / 加成 3 键` | 逐字 | ✅ |
| A `icon`（顶层） | `9 处/5 种` + `12·3` + 1 条 EXIT=1 | 逐字 | ✅ |
| B `stats→stat`（`ashen_vow` 单文件） | `8·4` + `12·4` + 1 条 EXIT=1 | 逐字 | ✅ |
| C 全库 `count→cnt`（5 处） | `8·4` + `12·3` + **5 条** EXIT=1 | 逐字，`ashen_vow` 3 + `emberforged` 2 | ✅ |
| `check_all` | `共 85 个脚本 · 跑成 85 · 跳过 0 · 红 0` | 逐字 | ✅ |
| 形态 | wc ≤150 / `def main`=1 / 禁词 0 / `py_compile` 静默 / `git status` 恰 3 条 | 94 / 1 / 0 / 静默 / 3 条（numstat `1 0`+`2 1`） | ✅ |

判据④四边界（附验）：

| 夹具 | 期望 | 实测 |
|---|---|---|
| 缺 `sets/` 目录 | 1 条 `sets目录读取失败`、无栈、EXIT=1 | `0 份 / 0 档 / … / 1 条问题` ✅ |
| `zz_bad` 语法错 | 1 条 `解析失败：…`、其余照核、该份键/档不计 | `3 份 / 5 档 / 8 处 / 12 处 / 1 条` ✅ |
| `zz_arr` 顶层写数组 | 1 条 `解析失败：顶层不是对象`、整份键不计 | `2 份 / 2 档 / 4 处/4 种 / 5 处/3 种` ✅ |
| `bonuses[]` 插 `42,` | 1 条 `不是对象，已跳过该档`、**计数不变** | `5 档 / 8 处 / 12 处` ✅ |

### R168-a 口径落定：`份` 含坏档

判据④写的「该份整份不计入**任何**计数」与实测读数冲突（坏档让 `份` +1）。查五张同族已 VERIFIED 卡（T-0158/0159/0160/0161/0162）**全是同一读数**：`份` = 扫描到的文件数（含解析失败），「整份不计」指**键/档（曲线）数据**。S8 在 T-0162 进度行主动标注了这处不一致 —— 不是它写错，是卡面措辞不严。本轮裁为**家族统一口径**，此后卡面直接写「`份` 含坏档，键/档不计」，不再留二义。

## 2. 缺口：`levels/` + `jobs/` 多写键零覆盖（同族第八例，第三次两级同卡）

现查证据：

- `grep -c "未知" tools/check_progress.py tools/check_progress_base.py` = `0` / `0`；
- `grep -ln "levels/\|jobs/" tools/*.py` = `check_all.py` / `check_progress.py` / `check_progress_base.py` / `check_trees.py`（后者只借 `jobs/` 做 `classes` 对齐）；
- 三把在役尺职责：`check_progress`（schema + `attributes` 属性键）、`check_progress_base`（`curve.base` 超硬顶夹顶）、`check_professions`（**只扫 `professions/`**，`--dir` 默认即该目录）。

**反证不是新范式**：`check_professions.py:104-105` 已有同形 `TOP_KEYS` + `未知键` 分支，键集几乎相同（`id/name/max_level/curve/attributes` + `grants`）⇒ `levels/`+`jobs/` 这一面是漏了尺。

静默链路（`core/progression/ProgressSpec.java`，143 行，`levels/` 1 份 + `jobs/` 3 份共用）：

| 键 | typo 后果 | 运行期 | 告警 |
|---|---|---|---|
| `name:` | 显示裸 id（`defName` = id 冒号后半段） | `:45-51` | **零** |
| `max_level:` | 职业静默落默认 50（`warrior`/`mage` 该是 60）；主等级恰也 100 故看不出 | `:52-64` | **零** |
| `attributes:` | 该等级/职业**升级不涨任何属性** | `:81-97` | **零** |
| `exp_sources:` | 只吃 `kill`，`primitive`/`command` 静默失效 | `:99-101` | **零** |
| `curve.base/growth/exponent:` | `bse: 80.0` 让 `miner` base 静默回 100.0（整条曲线上移） | `num():125-127` `el == null` 直接 `return fallback` | **零** |
| `curve.mode:` | — | `:71-72` | **有 WARN** |
| `curve:`（整个） | — | `:66-67` | **有 WARN** |
| `id:` | — | `:35-39` | **有 WARN** |

注意 `check_progress_base` 只夹 `curve.base` **上界**、不核键名 ⇒ `bse` 这条一路全绿。

## 3. T-0163 派单（派前已预验，不是估的）

按 R167-a 先列**逐键覆盖率**：

| 键 | 级 | 覆盖率 | 能否做「全库改名」全同组 |
|---|---|---|---|
| `id` / `name` / `max_level` / `curve` / `attributes` | 顶层 | 4/4 | 是（但顶层全同组要同时动 5 键，无必要） |
| `exp_sources` | 顶层 | 3/4（`levels/main` 无） | **否** |
| `mode` / `base` | curve | 4/4 | **是 → 选 `base`** |
| `growth` | curve | 3/4 | 否 |
| `exponent` | curve | **1/4**（只有 `jobs/miner`） | **否（换它算术必错）** |

探针实测（`E:/tmp` 副本，4 份重拷 × 3 组 + 基线，跑完即删）：

| 组 | 构造 | 顶层 | 曲线 | 问题 | EXIT |
|---|---|---|---|---|---|
| 基线 | — | 23 处 / 6 种 | 12 处 / 4 种 | 0 | 0 |
| A | `levels/main` 加 `icon:` | **24 / 7** | 12 / 4 | 1 | 1 |
| B | `jobs/miner` 单文件 `base→bse` | 23 / 6 | **12 / 5** | 1 | 1 |
| C | 4 份全库 `base→bse` | 23 / 6 | **12 / 4** | **4** | 1 |

C 组汇总与基线**一字不差**（第二次两级同时全同），问题 4 条 = 逐文件各 1 条（R167-b：小样本必须指名分布）。

## 4. R168-b 口径：耦合幻觉第二次两级同时

`TOP_KEYS` 6 键、实测顶层 `种` 恰 6；`CURVE_KEYS` 4 键、实测曲线 `种` 恰 4。但曲线那 4 种里 `exponent` 只 1 份用 —— **「种 == 白名单长度」纯属巧合**。契约必须两处分别写「常量 vs 实测、两者独立」，否则改白名单的人会以为改一处就够。

## 5. 门禁与环境

- 七门禁全 0（`check_all` **85/85**、`check_tasks` **163 张卡 · 在制品 1**、`check_contracts` **142**、`check_docs` 见台账、`check_rounds` / `check_ownership` / `check_checkall` 各 0）。
- 环境：**未构建**（无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（T-0162 / T-0163 全离线）、**正式服未触碰**、夹具 `E:/tmp/r167fx` `E:/tmp/r168fx` `E:/tmp/r168fx2` 与 `tools/__pycache__` 已清、无构建锁。
