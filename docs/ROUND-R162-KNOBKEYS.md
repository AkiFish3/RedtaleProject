# R162 · 验 T-0156（顶层配置「多余键」尺）+ 派 T-0157（附魔顶层未知键尺）

- 日期：2026-12-03 23:3x
- 里程碑：M2（数值面）→ M4（附魔面）— 本轮无 Java 改动，纯离线对账网
- 在制品：1/3（T-0157）

## 1. 验收 T-0156 → VERIFIED（3/3，全离线）

| # | 卡面要求 | 实测 | 判 |
|---|---|---|---|
| 1 | 基线末行逐字 `共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题`、`-v` 首行 `已检查 4 份配置 · attack_speed 4 / crit 6 / progression 1 / damage 3` | 逐字命中，EXIT=0 / EXIT=0 | ✅ |
| 2 | 反事实三组各恰 1 条、末行 `14/8/1` `15/8/1` `14/9/1`、EXIT=1 | 1/1/1，末行逐字命中，EXIT 1/1/1 | ✅ |
| 3 | `check_all` `共 79 个脚本 · 跑成 79 · 跳过 0 · 红 0`、`wc` ≤170、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条 | 79/79 · **125** · 1 · 0 · 静默 · 3 条 | ✅ |

反事实实测文案（逐字）：

```
A  [问题] crit.json5: 未知顶层键 apply_to_vanila_crit（运行期静默回落默认值）
   共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 1 条问题          EXIT=1
B  [问题] attack_speed.json5: 未知顶层键 soft_cap_pct（运行期静默回落默认值）
   共 4 份配置 · 15 个顶层键 · 8 个嵌套键 · 1 条问题          EXIT=1
C  [问题] damage.json5: caps 未知子键 damageCap2（运行期静默忽略）
   共 4 份配置 · 14 个顶层键 · 9 个嵌套键 · 1 条问题          EXIT=1
```

附验卡面判据④（未列进验收段，属硬判据）：

```
--dir 指向不存在路径   → [问题] defaults目录读取失败 / 共 0 份配置 · 0 · 0 · 1 条问题   EXIT=1、无 traceback
crit.json5 写成 tru    → [问题] crit.json5 解析失败：Expecting value: line 13 column 28
                          共 4 份配置 · 8 个顶层键 · 8 个嵌套键 · 1 条问题   EXIT=1
```

第二条的关键是**其余三份照旧计入**：`8 个顶层键` = 14 − crit 的 6，说明失败文件只是自己退出、没有把整轮拖停。这条比「恰 1 条文案」更值钱 —— 尺的**继续核**语义是真被测过的。

## 2. 读码复核（本轮顺手做，不是卡面要求）

`tools/check_config_knobs.py` 125 行，逐段读过，三个判据都在该在的地方：

- `read_configs:35-55` 先 `os.listdir` 探目录（`OSError → return None`），再逐份 `clean_json5` + `json.loads`，异常一律转成 `(name, None, reason)` —— 没有一处会让 traceback 逃出去。
- `check_top:58-63` 只做「键 ∉ 白名单」一个方向，缺键不判（注释写明「归 `check_numeric`，本尺不重复」）—— 与卡面「防第二份真相」一致。
- `check_nested:66-83` 只对 `damage` 生效，`caps` / `sanity` 非对象时**报一条并 `continue`**，不再往下判子键（避免了「不是对象」+「子键全未知」两串噪声）。

无偏差，不需要退改。

## 3. 本轮缺口（数出来的）：附魔顶层未知键

七把附魔尺的覆盖面对齐后，中间空了一整块：

| 尺 | 管什么 |
|---|---|
| `check_enchants.py` | 文件数 / `id` / `supported_items` / `description` / `max_level` 存在性 |
| `check_enchant_definition_ints.py` | `weight` / `anvil_cost` 非整数形态 |
| `check_enchant_cost_forms.py` | `min_cost` / `max_cost` 形态 |
| `check_enchant_slot_forms.py` | `slots` 形态 |
| `check_enchant_exclusive.py` | `exclusive_set` 引用形态 |
| `check_enchant_effects.py` | `effects` **组件名**白名单 |
| `check_enchant_args_sync.py` | `scripted.args` ↔ 脚本数值 |

**「顶层多写了一个键」零覆盖。** `grep -rn "未知键" tools/*.py` 只命中 display / spawn / professions / scripts / skills / config_knobs 六处。

静默机制在生成器里（`enchants/EnchantmentGenerator.java:112-170`）：`convert()` 只取 `id`（`resolveId:185-205`）、`supported_items`（缺失才告警跳过）、`PASS_THROUGH` 那 10 个键（`:47-50`），**其余键不读、不校验、不告警**。

落点是两个不同面：

- `exclusive_set:` 写成 `exclusive:` → 附魔**静默失去互斥**，可与本应互斥的同挂（玩法面，玩家能感知但日志零提示）；
- `max_level:` 写成 `max_lvl:` → datapack 里没有 `max_level`，注册面直接受影响（这条会被原版 codec 抓到，属于「有下游兜底」的那半）；
- `slots:` 写成 `slot:` → datapack 没有 `slots`，附魔注册成功但**任何物品都附不上**（最难查的一类：`enchant list` 列得出来、`/enchant` 能命中，就是穿不上）。

基线现算（`clean_json5` + `json.loads` 遍历，不是手数）：**17 份 / 197 处 / 12 种 / 0 条**；12 种 = `id` `description` `description_en` `max_level` `weight` `anvil_cost` `slots` `supported_items` `min_cost` `max_cost` `exclusive_set` `effects`（`primary_items` 在白名单里但 17 份**一份没用** —— 原版 `primary_items: null` 是正常写法，不许当缺口报）。

## 4. 派 T-0157

`tools/` 下新建 `check_enchant_keys.py`（≤150 行）+ `check_all` **79→80**。白名单**逐字 13 键**，判据四条，基线 `共 17 份附魔定义 · 197 处顶层键 · 12 种 · 0 条问题`，反事实三组（纯多余键 / 互斥键 typo / 等级键 typo）末行分别 `198·13·1`、`197·12·1`、`197·12·1`。

B 组特意选「改名而非增删」的形态：**处数与种数都不变、只有问题数 +1** —— 这条能同时验「逐文件逐键判」和「汇总行没被改坏」。前几轮的汇总行多是「新增一个键 ⇒ 总数 +1」，从没测过「总数不变但有问题」。

## 5. 口径（入 PLAN §13.165）

| 编号 | 口径 |
|---|---|
| R162-a | **「内容面」的 typo 比「配置面」更隐蔽**：配置面写歪 → 回默认值（还能从行为反推）；内容面写歪 → 生成器**原样丢弃**，配置里那句话**从未存在过**于 datapack。查这类问题只能靠「配置键 vs 生成器读取点」的白名单尺，日志和产物两头都干净。 |
| R162-b | **同一个「未知键」方向要按面拆卡，不并卡**：T-0156 是配置面（4 份手写旋钮）、T-0157 是内容面（17 份附魔定义），判据不同（前者含嵌套段、后者含允许但零使用的键）、基线不同。合并会让一张卡同时拥有两套汇总口径，验收时说不清哪半不过。 |
| R162-c | **白名单里要区分「允许但零使用」与「根本不许写」**：`primary_items` 在 `PASS_THROUGH` 里（原版 `null` 是正常写法），所以必须进白名单；但 17 份一份没用 ⇒ 若尺拿「见过的键」当白名单，第一次有人写 `primary_items` 就会误报。白名单的来源只能是**读取点**（生成器 / lang 生成器），不是**数据样本**。 |
