# R176 · 2026-12-07 13:2x · 验 T-0170（8 原型两 Java 权威三向对账尺，离线 3/3）+ 数出「第二份真相」族第三例（Python ↔ Python 表间漂移）+ 派 T-0171（原语白名单表 ↔ Java 实现类）

## 1. 验收 T-0170 → VERIFIED（3/3 逐字 + 判据④四边界，S8 零偏差）

| 项 | 期望（卡面） | 实测 |
|---|---|---|
| 基线末行 | `共 8 个原型 · 3 份名单 · 0 条问题` / EXIT 0 | 逐字命中 / EXIT **0** |
| `-v` 首行 | `权威 MobSpec.BASES（8）· RedtaleEntities Proto（8）· 派生 check_mobs.BASES` | 逐字命中 |
| A（尺加 `totem`） | 恰 1 条 `check_mobs.py: BASES 多出 totem（尺里有、MobSpec 没有）`、`8·3·1`、EXIT 1 | 逐字命中 / EXIT **1** |
| B（尺删 `ambient`） | 恰 1 条 `check_mobs.py: BASES 缺原型 ambient（MobSpec 有、尺里没有）`、`8·3·1`、EXIT 1 | 逐字命中 / EXIT **1** |
| C（删 Java `Proto("ambient"…)`） | 恰 1 条 `MobSpec.BASES 多出 ambient（BASES 有、RedtaleEntities 没注册）`、`8·3·1`、EXIT 1 | 逐字命中 / EXIT **1**；`-v` 同步降到 `Proto（7）` |
| 接线 | `共 90 个脚本 · 跑成 90 · 跳过 0 · 红 0` | 逐字命中 / EXIT **0** |
| 形态 | wc ≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 3 条 | **115** / 1 / 0 / 静默 / 3 条 |

判据④四边界（S7 附验）：

1. 删 `MobSpec.java` → 恰 1 条 `MobSpec.java 读不到`、末行 `共 0 个原型 · 0 份名单 · 1 条问题`、EXIT 1、**不抛栈**。
2. `BASES = Set.of()` → 1 条 `MobSpec 常量 0 个（正则失配，先查枚举写法）` + 早退 `0·0·1`。
3. `check_mobs.py` 的 `BASES = {` 写成 `BASES = }{"melee"` → 1 条 `check_mobs.py: 解析失败：unmatched '}' (<unknown>, line 7)`、**其余两级照比**、末行仍 `8·3·1`、份名单仍 3（R168-a）。
4. `BASES` 改名 `BASES2` → 1 条 `check_mobs.py: 读不到 BASES（ast 里没这个赋值）`。

结论：C 组是本卡的重点（两份 Java 权威之间的错位），实测**三个汇总数字全与基线相同、只有问题数 +1**，`R164-a` 的「汇总全同」判据在三个不同边上各证了一次。

## 2. 本轮缺口（数出来的，对账网第八十二例 / **「第二份真相」族第三例**）

前两例都是「Java 权威 ↔ Python 抄本」（T-0169 五张派生表、T-0170 两 Java + 一抄本）。本轮形态**再变**：**Python ↔ Python 表间漂移**，而且 Java 是第 5 份真相，**四份之间两两无人核**。

| 谁是真相 | 位置 | 它决定什么 |
|---|---|---|
| Java 实现类 | `core/script/builtin/` 17 个 `.java`：13 `EffectType` / 3 `ConditionType` / `Builtins.java` 内 2 条 `TriggerType` record | 运行期注册表真正有什么（`ScriptRegistries`） |
| 表 1 `EFFECTS` | `check_scripts.py:8-11`（13） | `effects[].type` 合法性（`:109`），并被 `check_use_script.py:5,8` 并进 `VALID` |
| 表 2 `CONDITIONS` | `check_scripts.py:12`（3） | `conditions[].type` 合法性（`:124`） |
| 表 3 `TRIGGERS` | `check_scripts.py:7`（2） | `trigger` 合法性 |
| 表 4 `CONDITIONS` | `check_skills.py:7`（3） | 技能 `conditions[].type` 合法性（`:91`）—— **与表 2 逐字重复** |

已有对账链只到两头：`check_primitives.py` 核「类文件 ↔ `Builtins` 里 `new Xxx()` 注册」，`check_primitive_ids.py` 核「Java `id()` ↔ `docs/SKILLS.md` §4 表格」。**中间这 4 张白名单表没有任何一把尺读过**。

静默两个方向，后果不对称：

- **假红（挡生产）**：Java 加第 14 条 effect（换 jar，D17 记账）只注册、没抄进 `EFFECTS` ⇒ 合法配置被判 `未注册`，`check_all` 红、`check_use_script` 同红。内容能跑却过不了门禁 ⇒ 长期会逼内容作者绕过门禁，把门禁变摆设。
- **假绿（漏问题）**：Java 删一条、表里留着 ⇒ 配置全绿，运行期 `ScriptRegistries.effect(id)`（`ScriptRegistries.java:45-47`）**返 `null`、零日志**（无 `getOrDefault`、无 WARN）⇒ 该条 effect 静默不执行。
- **表间漂移**：只改表 4 ⇒ 同一份配置在「技能」与「脚本」两个入口给出**相反结论**，而 `check_all` 只会指出其中一边。

## 3. 派 T-0171（在制品 1/3）

- 独占：`tools/` 下新建 `check_primitive_tables.py`（≤150 行）+ `check_all` **90→91** + 本卡两行。
- 权威取 Java：`(class|record) … implements EffectType|ConditionType|TriggerType`（`record` 也算，`Builtins` 类体本身不算）+ `public String id()` 字面量。
- 派生 4 张表一律 `ast.parse` + `ast.literal_eval`（禁正则抓集合）。
- **判据分层（R176-a）**：Java ↔ 表 1~3（类别权威）；表 4 只 ↔ 表 2（第二份抄本），**不与 Java 直接比** —— 否则同一条漂移报两遍、读者分不清源头。
- 派前判据实现实测 **8 组**（`/e/tmp/r176probe/judge3.py`）：基线 `13·3·2·5·0`；A 表加 `summon` / B 删 `HealthBelowCondition.java`（`condition` 计数掉到 **2**，这是与 A 唯一可辨的差别）/ C 改 `check_skills.CONDITIONS` / D 表加 `tick` 四组均**恰 1 条**；四边界含空目录 `0·0·0·0·1`、坏档仍计 5 份、`读不到`、`解析失败`。
- 新开池 **C127**（本卡）、**C128**（原语 args 键集两份逐字表，倾向「合并成单一模块」而非加尺）、C126 收口。

## 4. 环境

- **未构建**（本轮无 Java 改动、卡面亦禁 gradle/锁）、**未启测试服**（全离线）、**正式服未触碰**。
- 夹具 `/e/tmp/r176fx`、`/e/tmp/r176p`、`/e/tmp/r176b`、`/e/tmp/r176e`、`/e/tmp/r176probe` 用后即删。
- 一处自查：改 PLAN 的措辞时正则误伤了历史行（R137 那句「正式服未触碰（25565 全程无监听，等 Aki 手动拉）」被削掉括注），已逐字还原、`git diff` 现为纯插入。教训进 §13.179 之外的口径：**改长篇台账禁用宽匹配正则，只做字面精确替换**。
