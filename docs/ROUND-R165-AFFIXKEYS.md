# R165 · 验 T-0159（怪物顶层未知键尺）+ 派 T-0160（词条顶层键尺）

- 日期：2026-12-04 17:5x~18:1x
- 里程碑：M6（怪物内容面）→ M2（词条内容面）— 本轮无 Java 改动，纯离线对账网
- 在制品：验完 T-0159 归零 → 派 1 张（T-0160）⇒ 1/3

## 1. 验收 T-0159 → VERIFIED（3/3，全离线，S8 零偏差）

| # | 卡面要求 | 实测 | 判 |
|---|---|---|---|
| 1 | 基线逐字 `共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题`、`-v` 首行 `已检查 8 份怪物定义 · 白名单 10 键` | 逐字命中，EXIT=0 / EXIT=0 | ✅ |
| 2 | 反事实 A/B/C 各恰 1 条、末行 `71·11·1` / `70·11·1` / `70·10·1`、EXIT=1 | 逐字命中，1/1/1，EXIT 1/1/1 | ✅ |
| 3 | `check_all` `共 82 个脚本 · 跑成 82 · 跳过 0 · 红 0`、`wc` ≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条 | 82/82 · **74** · 1 · 0 · 静默 · 3 条 | ✅ |

反事实实测（逐字，每组从干净 defaults 重拷到 `E:/tmp/r164fx`，用完即删）：

```
A  [问题] ash_caster.json5: 未知顶层键 tags（MobSpec.parse 不读、运行期静默回落默认值）
   共 8 份怪物定义 · 71 处顶层键 · 11 种 · 1 条问题            EXIT=1

B  [问题] ash_caster.json5: 未知顶层键 scal（MobSpec.parse 不读、运行期静默回落默认值）
   共 8 份怪物定义 · 70 处顶层键 · 11 种 · 1 条问题            EXIT=1

C  [问题] ash_caster.json5: 未知顶层键 undeadd（MobSpec.parse 不读、运行期静默回落默认值）
   共 8 份怪物定义 · 70 处顶层键 · 10 种 · 1 条问题            EXIT=1
```

**C 组的意义**（R164-a 判据首次被独立复现）：C 的汇总行与基线**一字不差**（`70 处 · 10 种`），只有问题数 0→1 ⇒ 清单来自逐键比对，不是从汇总行反推。

**R161-a 纪律执行**：改前 `cat -n` 定位 —— `ash_caster.json5:10 scale` / `:12 undead`，均在数据区（文件头 5 行是注释，注释里出现 `undead` 字样）；B/C 用**整行唯一串**替换（`"  scale: 1.0,\n"` / `"  undead: true,\n"`），不是 `str.replace(count=1)`。

附验（判据④，卡面硬判据但未列进验收段）：

| 边界 | 实测 | 判 |
|---|---|---|
| `--dir E:/tmp/r164_nonexist` | 恰 1 条 `mobs目录读取失败`、EXIT=1、**不抛栈**，汇总行 `0 份 / 0 处 / 0 种 / 1 条` | ✅ |
| `mobs/zz_bad.json5` 写 `{{ bad` | 恰 1 条 `zz_bad.json5 解析失败：Expecting property name…`、EXIT=1、**其余 8 份照旧计入**（`9 份 / 70 处 / 10 种`） | ✅ |

## 2. 本轮缺口（数出来的，第五次同方向）

`affixes/*.json5` 的**顶层多写键**零覆盖：

```
$ grep -l "未知键" tools/check_affix*.py
（0 个文件）
```

六把词条尺各管一段，没人管「多写」：

| 尺 | 管什么 |
|---|---|
| `check_affix_kind_sync` | 池段名 ↔ 词条 `kind` |
| `check_affix_levels` | `item_level.min/max` 小数截断 |
| `check_affix_pool_refs` | 池里词条 id 的完整字符串引用 |
| `check_affix_reach` | 冻结物品等级下的等级/类型可达性 |
| `check_affix_stats` | `stats` 属性键 + 曲线子键 |
| `check_affix_weights` | 词条/池权重小数截断 |

**为什么是静默**（`items/AffixPools.java:52-80` `parseDefs`）：`string()` / `integer()` / `object()` / `stats()` 全是 `parent.get(键名)` + `e == null` **直接 `return fallback`、零 WARN**（告警分支只覆盖「键在但类型不对」）。按玩法面排序：

| typo | 后果 |
|---|---|
| `exclusive_group:` → `exclusivegroup:` | `Def.exclusiveGroup()` 回 `""` ⇒ `AffixRoller:149` 同组互斥**静默失效**（同装可同摇 `vital` 与 `of_the_bear`） |
| `stats:` → `stat:` | 词条**零属性**、物品照发、tooltip 无行 |
| `weight:` → `wieght:` | 权重静默回默认 **100**（不是文件写的 60）⇒ 整池抽签概率偏移 |
| `item_level:` → `item_levl:` | `level == null` ⇒ min 1 / max **60** 静默 |
| `id:` → `idd:` | `resolveId()` 回落**文件名**（`:139-146`）⇒ 词条 id 静默改名，`affix_pools` 按 id 的引用全部变 `deadEntries` |

反例：`kind:` typo **不算静默**（`:64-68` 有 WARN + 跳过整条），但仍进白名单（R162-c：白名单来源是**读取点**，不是「静默的那批」）。

## 3. 派 T-0160（在制品 1/3）

- `tools/` 下新建 `check_affix_keys.py`（≤150 行）+ `check_all` **82→83** + `docs/TASKS.md`。
- 白名单**逐字 6 键**：`id` / `kind` / `weight` / `item_level` / `exclusive_group` / `stats`（= `parseDefs:141/64/72/69/73/73` 六个读取点）。**6 键当前 12 份全部有使用**，无「允许但零使用」键。
- 基线现算 **`共 12 份词条定义 · 72 处顶层键 · 6 种 · 0 条问题`**（12 份 × 6 键）。
- 反事实：A `tags` → `73·7·1`；B `weight`→`weights` → `72·7·1`；C **全 12 份** `exclusive_group`→`exclusivegroup` → `72·6·12`。

## 4. R165-a：R164-a 的适用条件被修正

派单前先量「面同构度」：

| 项 | `mobs`（T-0159，可单份构造） | `affixes`（T-0160，不可） |
|---|---|---|
| 每份键集是否相同 | 否（7 份缺 `undead`/`equipment`/`skills` 中若干） | **是**（12 份各含同 6 键） |
| 全仓唯一键 | 有（`undead` 仅 `ash_caster` 1 处） | **无**（6 键各 12 处） |
| 单份改名的 `种` | 一增一减相抵（`10-1+1=10`） | **必 +1**（旧键在其余 11 份仍在） |

⇒ 同构面上「汇总数字全同」组不可构造，正确形态是**全库改名**：`处` 逐键 1:1 不变（72）、`种` 相抵（6）、问题数 = 份数（12）。判据价值不减，还多证一层「问题按文件逐条计、不合并」。

## 5. 门禁与环境

七门禁全 0：`check_all` **82/82 红 0**、`check_tasks` **160 张卡 · 在制品 1 · 0 问题**、`check_contracts` **139 条 · 0 问题**、`check_docs` **180 份 / 680 引用 · 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0。

环境：**未构建**（无 Java 改动，卡面亦禁 gradle/锁）、**未启测试服**（全离线）、**正式服未触碰**（25565~25579 无 LISTEN）、夹具 `E:/tmp/r164fx` 与 `tools/__pycache__` 已清、无构建锁。

## 6. 下轮

验 T-0160：基线 `12 份 / 72 处 / 6 种 / 0 条`、反事实末行 `73·7·1` / `72·7·1` / `72·6·12`、`check_all` **83/83**。

M7 真机（D-03 玩家侧解锁链）与 Q-021~Q-026 等 Aki；C93 / C94 / C98 / C102 / C105 / C108 / C110 待拍板或待调研。
