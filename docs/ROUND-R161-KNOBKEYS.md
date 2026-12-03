# R161 · 验 T-0155（词条 `stats` 尺）+ 派 T-0156（顶层配置「多余键」尺）

- 日期：2026-12-03 17:2x
- 里程碑：M2（词条/数值面）— 本轮无 Java 改动，纯离线对账网
- 在制品：1/3（T-0156）

## 1. 验收 T-0155 → VERIFIED（3/3，全离线）

| # | 卡面要求 | 实测 | 判 |
|---|---|---|---|
| 1 | 基线末行逐字 `共 12 份词条定义 · 14 处 stats 键 · 11 种属性 · 0 条问题`、`-v` 首行 `已检查 12 份词条定义 · 曲线对象 12 处` | 逐字命中，EXIT=0 / EXIT=0 | ✅ |
| 2 | 反事实三组各恰 1 条、EXIT=1 | A/B/C = 1/1/1，EXIT 1/1/1 | ✅ |
| 3 | `check_all` 末行 `共 78 个脚本 · 跑成 78 · 跳过 0 · 红 0`、`wc` ≤180、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条 | 78/78 · **136** · 1 · 0 · 静默 · 3 条 | ✅ |

反事实实测文案（逐字）：

```
A  [问题] affixes/sharp.json5: 属性 attack_dmg 不在 80 条表内
B  [问题] affixes/sharp.json5: 属性 attack_damage 的子键 per_level 不是曲线子键（运行期按 0 处理、不告警）
C  [问题] affixes/sharp.json5: 属性 attack_damage 既不是数字也不是曲线对象
```

附验卡面判据④（未列进验收段，属硬判据）：`--dir` 指不存在路径 → 恰 1 条 `affixes目录读取失败`、EXIT=1、无 traceback。

## 2. R161-a · 我自己的夹具先打偏了一次

第一版 A 组用 `s.replace("attack_damage", "attack_dmg", 1)`，命中 `sharp.json5` 第 3 行**注释**里的示例 token：

```json5
//   数字  = 固定值（attack_dmg: 3）
```

数据行的 `attack_damage` 没动 ⇒ 尺报 **0 条 EXIT=0**，第一反应是「尺漏了」。改按整行唯一串替换后立刻命中。

结论（已入 §13.164 R161-a）：JSON5 注释里几乎总有同名 token，`str.replace(count=1)` 是陷阱；反事实的正确顺序是 `grep -n` 定位 → 确认行号在数据区 → 再改。

## 3. 本轮缺口（数出来的）

四份顶层旋钮配置 `attack_speed` / `crit` / `progression` / `damage`：

| 方向 | 现覆盖 | 证据 |
|---|---|---|
| 缺键 | ✅ | `check_numeric.py:41`（`k not in d`）、`:64`（`CRIT_KEYS`） |
| 类型 / 数值域 | ✅ | `:44-62`、`:64-78`、`:79-90`（`caps` 四个键）、`:134`（`conditional_attributes`） |
| `effect_attack_speed` 子键 | ✅ | `:56`（`只有 flat / per_level`） |
| **顶层多写了键** | ❌ **零覆盖** | 全仓 `grep "未知键"` 只命中 display / spawn / professions / scripts / skills |

静默机制（读源码）：`CritRules.parse`（`core/damage/CritRules.java:33-45`）逐个 `root.get("<键名>")`，写错键名只 `return fallback`，`warnings` 一条不加；`bool()/str()/num()` 的告警只覆盖「键在但类型不对」。

落点：`apply_to_vanilla_crit`（全服暴击语义）、`soft_cap` / `min_attack_delay_ticks`（D18/D19 攻速）。

## 4. 派 T-0156

`tools/` 下新建 `check_config_knobs.py`（≤170 行）+ `check_all` **+1 行**（78→79）。

- 白名单逐字：`attack_speed` 4 / `crit` 6 / `progression` 1 / `damage` 3 + `caps` 4 + `sanity` 4
- 基线：`共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题`
- 反事实末行：A `14/8/1`、B `15/8/1`、C `14/9/1`
- 划走：`damage.multiplier` 子键（四把已有尺各自负责，重复核 = 第二份真相）

## 5. 门禁

| 尺 | 读数 |
|---|---|
| `check_all` | **78/78 · 红 0** |
| `check_tasks` | **156 卡 · 在制品 1 · 0 问题** |
| `check_contracts` | **134 条 · 0 问题** |
| `check_docs` | **176 份 / 674 引用 · 0 问题** |
| `check_rounds` / `check_ownership` / `check_checkall` | 0 / 0 / 0 |

## 6. 环境

- 未构建（无 Java 改动；卡面亦禁 gradle/锁）
- 未启测试服（T-0155 全离线）
- **正式服未触碰**（25565~25579 未探测即按「不启停」执行）
- 夹具 `E:/tmp/r160fx` + `tools/__pycache__` 已清，无构建锁
