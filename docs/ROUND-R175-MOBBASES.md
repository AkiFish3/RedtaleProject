# R175 · 2026-12-07 07:1x · 验 T-0169（`ItemBase` ↔ 5 张派生表尺，离线 3/3）+ 裁定「验收列 vs 规则区」文案 + 派 T-0170（8 原型两 Java 权威三向对账）

## 1. 验收 T-0169 → VERIFIED（3/3 逐字 + 判据④四边界，S8 零偏差）

| 项 | 期望（卡面） | 实测 |
|---|---|---|
| 基线末行 | `共 14 个基底 · 5 张派生表 · 0 条问题` / EXIT 0 | 逐字命中 / EXIT **0** |
| `-v` 首行 | `权威 ItemBase.java（14 常量）· 派生表 SLOT_OF×2 / BASE_IDS / ZH / EN` | 逐字命中 |
| A（`BASE_IDS` 加 `totem`） | 恰 1 条 `check_mob_equipment.py: BASE_IDS 多出 totem（表里有、ItemBase 没有）`、`14·5·1`、EXIT 1 | 逐字命中 / EXIT **1** |
| B（`SLOT_OF[ring]=OFFHAND`） | 恰 1 条 `check_equipment_slots.py: SLOT_OF[ring] = OFFHAND，ItemBase 是 MAINHAND（槽位写错，modifier 挂到别的槽）`、**`14·5·1`**、EXIT 1 | 逐字命中 / EXIT **1** |
| C（`EN` 删 `amulet`） | 恰 1 条 `gen_item_lang.py: EN 缺 amulet（ItemBase 有、表里没有）`、`14·5·1`、EXIT 1 | 逐字命中 / EXIT **1** |
| 接线 | `共 89 个脚本 · 跑成 89 · 跳过 0 · 红 0` | 逐字命中 / EXIT **0** |
| 形态 | wc ≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 3 条 | **136** / 1 / 0 / 静默 / 3 条 |

判据④四边界（S7 附验）：

1. 删 `ItemBase.java` → 恰 1 条 `ItemBase.java 读不到`、末行 `共 0 个基底 · 0 张派生表 · 1 条问题`、EXIT 1、**不抛栈**。
2. `gen_item_lang.py` 的 ZH 块括号未闭合 → 1 条 `gen_item_lang.py: 解析失败：'{' was never closed (gen_item_lang.py, line 31)`、**其余 4 张照核**、末行 `14·5·1`（坏档仍计入 5 张，R168-a）。注：单纯把 `ZH = {` 改写成 `ZH = { "sword": "剑",` **不会语法坏**（后续行仍在字典里，Python 照收），必须让括号真的不闭合 —— 这是本轮实测出来的一个坑，写卡时「语法坏」必须指明坏在哪。
3. `check_set_reach.py` 的 `SLOT_OF` 改名 `SLOT_OF2` → 1 条 `check_set_reach.py: 读不到 SLOT_OF（ast 里没这个赋值）`。
4. `ZH` 加 `"totem": "图腾"` → 1 条 `gen_item_lang.py: ZH 多出 totem（表里有、ItemBase 没有）`。

## 2. 本轮裁定：**卡内「验收列」与「规则区模板」冲突时，以验收列为准**（R175-a）

S8 在卡尾主动标注：规则区文案模板写 `<表> 缺基底 <id>`，验收 C 写 `EN 缺 amulet`，两者差一个「基底」字样。S8 按**验收列**实现（`缺 <id>`，与 `多出 <id>` 对称），并向 S7 请求裁定。

裁定：**S8 正确，规则区模板改 1 处**。理由不对称：

- 验收列是**机器可判的那一侧**（`grep` 逐字、门禁跑的就是它）；规则区是给人读的说明，写错只误导人，不产生红。
- 若反过来「以规则区为准」，要改的是**已通过三组读数验证的实现**，且必须把三组反事实重跑一遍（读数全变），成本与风险都高一个量级。
- 与 R174-b 同构：**权威要取「判据实际执行的那一份」**，不取旁边那份自然语言描述。

`docs/TASKS.md` 的 T-0169 规则区模板已同步改为 `缺 <id>（ItemBase 有、表里没有）`，并标注裁定来源。

## 3. 本轮缺口（数出来的，对账网第八十一例 / **「第二份真相」族第二例**）

C125 收口后，同族还能不能找到下一例？**能，而且形态变了**：C125 是「一份 Java 权威 ↔ 多份 Python 抄本」，本轮是**两份 Java 权威互相错位**，且关系只写在注释里：

| 谁是权威 | 位置 | 它决定什么 |
|---|---|---|
| `MobSpec.BASES` | `MobSpec.java:19-20`（`Set.of(...)` 8 项，跨两行） | `mobs/*.json5` 的 `base` **合法性**（`:107` 不在集内 ⇒ 整条定义跳过 + 1 条 WARN） |
| `RedtaleEntities.PROTOS` | `RedtaleEntities.java:31-38`（`new Proto("melee", 0.6F, 1.95F, 8)` 8 条） | **真正注册 `EntityType`**（`:44-51` 循环注册成 `redtale_project:<id>`） |
| `check_mobs.BASES` | `tools/check_mobs.py:7`（手抄 set） | 离线尺判 `base` 合法性（`:70`） |

`RedtaleEntities.java:18-20` 明写「id 与 `MobSpec#BASES` 一一对应…这条对应关系是本类的**唯一契约**，新增原型必须同时改 `BASES`」—— **但没有任何机器在读这句话**：全仓 `grep` 下来，读 `MobSpec.BASES` 的只有 Java 自己（`:107`、`MobEntityTags.java:51`），读 `PROTOS` 的 Python 只有 `check_lang.py:12`（拿 id 核 lang 键覆盖），**三份之间零对账**。

静默链路（读源码坐实，不是推测）：

- **加第 9 个原型只改 `MobSpec.BASES`**：配置 `base: "newone"` 通过 `MobSpec` 校验 → `MobSpawner.java:61` 走 `RedtaleEntities.byBase()` → `:74-76` `ALL.get(base)` 返 null → `:62-63` 返回 `原型 newone 没有注册的实体类型`。而 `Result` 的失败**全仓无人读**（与 C124 同一个出口）⇒ 怪物永不出生、零 ERROR、`check_all` 全绿。
- **只改 `PROTOS`**：实体注册成功、`MobSpec.BASES` 不含它 ⇒ 任何配置都写不进这个 base，白注册一个永不出现的真空实体（还多一份 `EntityAttributeCreationEvent` 注册）。
- **尺侧漂移**：`MobSpec` 删一个、`check_mobs.BASES` 还留着 ⇒ **假绿**（配置通过离线检查、运行期整条跳过）；反向 `MobSpec` 加一个、尺没加 ⇒ **假红**（合法配置被离线判死）。

判据基准（R174-b 直接复用）：取**输入侧**两份 Java（`BASES` 决定「能不能写」、`PROTOS` 决定「能不能生」），Python 那份是被检查方。

## 4. 派 T-0170（在制品 1/3）

`tools/` 下新建 `check_mob_bases.py`（≤150 行）+ `check_all` **89→90**。

- **判据三向两组双向**：`BASES ↔ PROTOS`（多出 / 缺原型）、`check_mobs.BASES ↔ BASES`（多出 / 缺原型）；逐级点名，不去重。
- **计数**：末行 `共 <n> 个原型 · 3 份名单 · <p> 条问题`，`n` 取 **`MobSpec.BASES` 个数**，`份名单` 恒 3（R168-a）。
- **早退**：两权威任一读不到 / 解析出 0 个 ⇒ 1 条 + `0·0·1`；`check_mobs.py` 坏了**不早退**（只丢自己那两级比较，`份` 仍计 3）。

派单前用判据实现实测**七组**（`E:/tmp/r175probe/judge.py`，跑完即删）：

| 组 | 改动 | 读数 |
|---|---|---|
| 基线 | — | `8 个原型 · 3 份名单 · 0 条问题` EXIT 0 |
| A | 尺 `BASES` 加 `totem` | `8·3·1` / `check_mobs.py: BASES 多出 totem（尺里有、MobSpec 没有）` |
| B | 尺 `BASES` 删 `ambient` | `8·3·1` / `check_mobs.py: BASES 缺原型 ambient（MobSpec 有、尺里没有）` |
| C | 删 Java `new Proto("ambient", 0.5F, 1.0F, 8));` | `8·3·1` / `MobSpec.BASES 多出 ambient（BASES 有、RedtaleEntities 没注册）` |
| ④① | 删 `MobSpec.java` | `0·0·1` / `MobSpec.java 读不到` 无栈 |
| ④② | `BASES = Set.of()` | `0·0·1` / `MobSpec 常量 0 个（正则失配，先查枚举写法）` |
| ④③ | 尺 `BASES = {` → `BASES = }{"x",` | `8·3·1` / `解析失败：unmatched '}'` |
| ④④ | 尺 `BASES` 改名 `BASES2` | `8·3·1` / `读不到 BASES（ast 里没这个赋值）` |

**三组反事实全同**（`8·3·1`）是本卡的设计点：不是「某一条边凑巧汇总相同」，而是**三条不同边各自**只动问题数、不动任何汇总数字 —— R164-a 的判据在一条卡里被独立复现三次。

## 5. 口径 §13.178 R175-a~c

| 编号 | 口径 |
|---|---|
| R175-a | **卡内文案冲突，以「验收列」为准**（见 §2）。判据：验收列是门禁实际执行的那一侧；改模板 1 处 ≪ 改实现 + 重跑读数。**写卡时规则区与验收列的文案必须从同一常量抄**，不要各写一遍。 |
| R175-b | **「注释里的契约」不算契约，必须有一把尺**：`RedtaleEntities.java:18-20` 把「一一对应」写成「唯一契约」，全仓却无人校验 —— **自然语言契约的静默期 = 它被写下的那一刻起**。凡在注释/javadoc 里出现「必须同时改」「一一对应」「唯一契约」字样，就应有一条机器对账（本轮正式把它列为族判据）。 |
| R175-c | **「语法坏」在验收里必须写明坏在哪**：`ZH = { "sword": "剑",` 加上原文件后续行仍是**合法** Python（字典继续收行），实测 0 条问题。凡反事实要求「解析失败」，必须给出真正不闭合/不匹配的写法，否则验收会假过。 |

## 6. 环境与门禁

- 七门禁全 0（`check_all` **89/89 红 0**、`check_tasks` 在制品 **1**、`check_contracts`、`check_docs`、`check_rounds` / `check_ownership` / `check_checkall`）。
- 环境：**未构建**（无 Java 改动）、**未启测试服**（全离线）、**正式服未触碰**、夹具 `E:/tmp/r175fx` + `E:/tmp/r175probe` 与 `tools/__pycache__` 已清、无构建锁。
- 收尾：本文档、`docs/ROUNDS.md`、`PLAN.md` §13 R175 + §13.178、`docs/TASKS.md`（T-0169 VERIFIED + T-0170 OPEN + 池 C125 收口 / C126 新开）、`docs/CONTRACTS.md` §4.150、协作板 §3 一行。
