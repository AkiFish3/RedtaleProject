# R177 · 2026-12-07 19:3x · 验 T-0171（原语 5 表 ↔ Java 三类别对账尺，离线 3/3）+ C128 结构合并落地 + 派 T-0172（附魔产物内容面尺）

## 1. 验收 T-0171 → VERIFIED（3/3 逐字 + 判据④四边界，S8 零偏差）

| 项 | 期望（卡面） | 实测 |
|---|---|---|
| 基线末行 | `共 13 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条问题` / EXIT 0 | 逐字命中 / EXIT **0** |
| `-v` 首行 | `权威 Java（effect 13 · condition 3 · trigger 2）· 派生 check_scripts.EFFECTS/CONDITIONS/TRIGGERS · check_skills.CONDITIONS` | 逐字命中 |
| A（`EFFECTS` 加 `summon`） | 恰 1 条 `check_scripts.py: EFFECTS 多出 summon（尺里有、Java 没实现）`、`13·3·2·5·1`、EXIT 1 | 逐字命中 / EXIT **1** |
| B（删 `HealthBelowCondition.java`） | 恰 1 条 `check_scripts.py: CONDITIONS 多出 health_below（尺里有、Java 没实现）`、末行 `condition` 降到 **2**、EXIT 1 | 逐字命中 / EXIT **1** |
| C（改 `check_skills.CONDITIONS`） | 恰 1 条 `check_skills.py: CONDITIONS 缺 chance（check_scripts 有、尺里没有）`、`13·3·2·5·1`、EXIT 1 | 逐字命中 / EXIT **1** |
| 接线 | `共 91 个脚本 · 跑成 91 · 跳过 0 · 红 0` | 逐字命中 / EXIT **0** |
| 形态 | wc ≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 3 条 | **149** / 1 / 0 / 静默 / 3 条 |

判据④四边界（S7 附验）：

1. 删 `builtin/` 整个目录 → 恰 1 条 `builtin 目录读不到`、末行 `共 0 条 effect · 0 条 condition · 0 条 trigger · 0 份名单 · 1 条问题`、EXIT 1、**不抛栈**。
2. `builtin/` 存在但空（0 个 `.java`）→ 1 条 `builtin 目录里 0 个原语实现（正则失配，先查 implements 写法）` + 同形早退。
3. `TRIGGERS = {` 写成 `TRIGGERS = }{` → 1 条 `check_scripts.py: 解析失败：unmatched '}' (<unknown>, line 7)`、**其余三级照比**、末行仍 `13·3·2·5·0→1`、份名单仍 **5**（R168-a）。
4. `check_skills` 的 `CONDITIONS` 改名 `CONDITIONS2` → 1 条 `check_skills.py: CONDITIONS 读不到（ast 里没这个赋值）`。

结论：B 组的「`condition` 计数跟着掉到 2」是它与 A 唯一可辨的差别，S8 逐字命中；坏档边界第 3 条同时证了「坏份仍计入 5」（R168-a）在本尺成立。

## 2. C128 收口：改成「消灭结构」而不是「加尺」

| 步骤 | 证据 |
|---|---|
| 两份表逐字相等（先证，别假设） | 导入实测 `check_arg_keys.ARG_KEYS == check_use_args.ARG_KEYS` → **True**；16 键、键集差 `无`、值差 `无` |
| 抽单一权威 | 新建 `tools/primitive_args.py`（`ARG_KEYS`，16 条） |
| 两尺改导入 | `check_arg_keys.py:9` / `check_use_args.py:9` → `from primitive_args import ARG_KEYS`（各删 19 行表字面量） |
| 不变式 | `py_compile` 静默；两尺单跑 `共 1 份…对账表 · 0 条问题`；`check_all` **91/91 红 0**；`check_checkall` 0（新模块非 `check_` 前缀、不进清单） |

理由（R177-b）：做成尺只能防「抄歪」不防「都没抄」，且每次加原语要维护三处；合并后该类漂移**不可能发生**、零维护。

## 3. 本轮缺口（数出来的，对账网第八十三例 / C121）：产物**内容面**零尺

T-0166 只比**文件名集合**，真机 `18 份产物 · 17 份配置 · 1 条 · 0 提示`。内容面三条规则零离线对账，且静默方向不对称：

| 环节 | 位置 | 静默后果 |
|---|---|---|
| description 改写 | `EnchantmentGenerator.convert():141-144` | lang key 写歪 ⇒ 游戏里显示 `enchantment.redtale_project.xxx` 裸键 |
| 10 键 `PASS_THROUGH` | `:38-41, 146-156` | 类型不符只 add warning 后 `continue` ⇒ 该字段静默丢失 |
| 三个数字键 | `:151-154, 161-163` | 同上 |
| 落盘 | `:101-105` `TagJson.writeIfChanged` | **改了才写**；写失败只 warning ⇒ 产物停在旧值，配置面全绿 |

## 4. 派 T-0172（在制品 1/3，C121）

- 独占：`check_enchant_product_content.py`（`tools/` 下新建，≤150 行）、`tools/check_all.py`（+1 行，91→92）、`docs/TASKS.md`（本卡）。
- CLI：`python check_enchant_product_content.py [--config <目录>] [--datapack <数据包根>]`；`--config` 缺省按**脚本位置**解析（不许依赖 cwd）；`--datapack` 缺省 `""` = 不做产物面（`check_all` 无参跑必须绿）。
- **派前判据实现实测 8 组**（`E:/tmp/r177p/check_prod.py`，派单后即删）：

| 组 | 实测 |
|---|---|
| 真机基线（jar 默认 ↔ live 产物） | `共 17 条配置 · 17 份对账 · 0 条问题` EXIT **0** |
| 合成夹具基线 | `共 1 条配置 · 1 份对账 · 0 条问题` EXIT **0** |
| A 产物 `max_level` 2→3 | `t: max_level 不一致（配置 2 · 产物 3）` / `1·1·1` / EXIT 1 |
| B 删产物 `slots` | `t: 缺字段 slots（配置有、产物没有）` / `1·1·1` / EXIT 1 |
| C `description.translate` 改错 | `t: description 不一致（配置 enchantment.redtale_project.t · 产物 enchantment.redtale_project.x）` / `1·1·1` / EXIT 1 |
| 边界①配置目录缺 | `配置目录读不到` / `0·0·1` / EXIT 1 |
| 边界②datapack 缺 | `datapack 读不到` / `1·0·1` / EXIT 1 |
| 边界③/④ 配置坏档 / 产物坏 JSON | `<file>: 解析失败：…` / `产物 t 不是合法 JSON：…` |

- **本卡是「复本型」尺**：它复写 `convert()` 的三条规则。成立前提 = 真机基线 `17·17·0`（复本 ↔ Java 产出在正常态逐键一致）。口径见 §13.180 R177-a。

## 5. 新池 C129（未派）

`weapon_attributes` 产物**内容面**同族零尺：T-0167 只核集合（`1·1·0·0`）、T-0168 只核 `defaults/items/*.json5` 覆盖。配置改攻速 + 写盘失败 ⇒ 武器实际攻速停在旧值（D15 玩家手感面，最难发现）。**暂不派**：与 T-0172 同形态（复本型），先看一张的维护成本。

## 6. 口径 §13.180（三条）

| 编号 | 一句话 |
|---|---|
| R177-a | 复本型尺必须先证明「正常态 0 条」，否则变红分不清尺错还是产物错 |
| R177-b | 能合并成单一模块 `import` 的重复不要加尺；尺只留给无法合并的（跨语言 / 生成物 ↔ 输入） |
| R177-c | `条`（可解析实体）与 `份`（名单）坏档计数规则相反，卡面必须逐项写明 |

## 7. 环境

未构建（无 Java 改动）、未取锁、未启停任何服（测试服与正式服都未触碰，25565 全程无监听）、夹具 `E:/tmp/r177fx`（8 份副本）+ `E:/tmp/r177p`（原型 + 6 份合成夹具）+ `tools/__pycache__` 已清。
