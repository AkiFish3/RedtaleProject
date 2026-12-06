# R174 · 2026-12-07 01:0x · 验 T-0168（武器基底双向覆盖尺，离线 3/3）+ 离线探针推翻 R172-b 的 Brigadier 前提（更正 C123）+ 派 T-0169（`ItemBase` 14 基底 ↔ 5 张派生表对账）

## 1. 验收 T-0168 → VERIFIED（3/3 逐字 + 判据④四边界，S8 零偏差）

| 项 | 期望（卡面） | 实测 |
|---|---|---|
| 基线末行 | `共 15 份物品定义 · 武器基底 6 件 · 非武器基底 9 件 · 0 条问题` / EXIT 0 | 逐字命中 / EXIT **0** |
| `-v` 首行 | `已检查 15 份物品定义 · 武器基底白名单 8 键` | 逐字命中 |
| A（新增武器缺字段） | `16/7/9/1`、文案含 `武器基底 sword 缺 weapon_attributes`、EXIT 1 | 逐字命中 / EXIT **1** |
| B（helmet 改 base=sword） | `15/7/8/1`、同上文案、EXIT 1 | 逐字命中 / EXIT **1** |
| C（amulet 加 weapon_attributes） | **`15/6/9/1`**（汇总与基线一字不差、只问题数 0→1）、EXIT 1 | 逐字命中 / EXIT **1** |
| 接线 | `共 88 个脚本 · 跑成 88 · 跳过 0 · 红 0` | 逐字命中 / EXIT **0** |
| 形态 | wc ≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 3 条 | 92 / 1 / 0 / 静默 / 3 条 |

判据④四边界（S7 附验）：

1. `items/` 缺失 → 恰 1 条 `items目录读取失败`、末行 `共 0 份物品定义 · 武器基底 0 件 · 非武器基底 0 件 · 1 条问题`、EXIT 1、**不抛栈**。
2. 坏档 `zz_bad.json5`（语法错）→ 1 条 `解析失败`、`份` **16**（含坏档，R168-a）、两个基底计数不变 `6/9`、其余 15 份照核。
3. 删 `demo_spear.json5` 的 `base:` 行 → 1 条 `缺 base（无法判定武器基底）`、`武器基底 5 件`（该件不再计入）。
4. `demo_dagger` 的 `weapon_attributes` 改 `""` → 1 条（空串算缺）、`15/6/9/1`。

## 2. 本轮最值钱：**R172-b 的前提被离线探针推翻**（C123 收窄，不是作废）

R172 我写下一条「Brigadier `children` 以名字为键，第二个同名 `literal` 兄弟节点会静默覆盖前一个」，并据此立了口径「新命令不许往别人 `node()` 里塞同名 literal」。**这条事实不完整**，本轮用 brigadier **1.3.10**（`E:/server-test/libraries/com/mojang/brigadier/1.3.10/brigadier-1.3.10.jar` + guava 32.1.2）写 20 行离线探针实测：

```
content -> [check, list]          // 两个同名 sibling literal("content")，子命令全在
dup     -> [x]                    // 同名叶子只剩一个
谁赢(111=先 / 222=后) = 222        // 同名且双方都有 executes → 后者覆盖前者
x 子节点数 = 0 · x 自身有 command = true
```

**结论**：Brigadier 对同名 sibling 走的是 `CommandNode.addChild` 的**合并**分支（遍历 `node.getChildren()` 逐个并进已有 child），**同名非叶不覆盖**；只有「同名 + 双方都是叶子（都 `executes`）」才**后者覆盖前者**。

线上同轮证据：`RedtaleCommand.java:92,94` 本来就是两个并列的 `literal("content")` 兄弟（`list` / `check` 各一条），命令树正常 —— 若「后者覆盖」成立，`/redtale content check` 早就不存在了。

⇒ **C123 收窄**：不存在的风险是「同名兄弟」，存在的风险是「同名叶子」。原口径「新命令走根级字面量」仍然是最省事的写法（不改别人的 VERIFIED 文件），但**不许**再当成 Brigadier 事实写进文档。

## 3. 本轮缺口（数出来的，对账网第八十例 / **「第二份真相」族第一例**）

`ItemBase.java` 是 14 个基底的唯一权威（`ITEM` 注册表项，D17 规定加第 15 种要换 jar）。但**五张 Python 派生表全是手抄冻结**，没有任何一把尺核它们：

| 表 | 位置 | 形态 |
|---|---|---|
| `SLOT_OF` | `tools/check_equipment_slots.py:14-19` | dict 14 键，值 = `EquipmentSlotGroup` 名 |
| `SLOT_OF` | `tools/check_set_reach.py:13-27` | dict 14 键，同形**第二份** |
| `BASE_IDS` | `tools/check_mob_equipment.py:12-13` | set 14 个 |
| `ZH` | `tools/gen_item_lang.py:31-46` | dict 14 键，中文名 |
| `EN` | `tools/gen_item_lang.py:48-63` | dict 14 键，英文名 |

为什么是静默（读源码坐实）：

- `check_equipment_slots.SLOT_OF` 注释写着「由 S7 从 ItemBase 冻结，S8 不读源码」—— **冻结的那一刻起就没有复核机制**；
- 值写错比缺键更隐蔽：`"ring": "OFFHAND"` 键集完全不变，`check_equipment_slots.py` / `check_set_reach.py` 照样全绿，而运行期 `ItemBase.RING` 是 `MAINHAND` —— 两类尺从此按错槽位判「可达」；
- `gen_item_lang.merge_into` 用的是 `names.get(item_id, item_id)` ⇒ **第 15 个基底没有 ZH/EN 条目时静默回落裸 id**（tooltip 显 `item.redtale_project.totem` 的英文 id），`gen_item_lang` 退出码仍是 0、`check_lang` 只看产物键覆盖。

判据基准（R173-a）：取**输入侧权威** `ItemBase.java` 枚举常量（`NAME("id", Kind.X, EquipmentSlotGroup.YYY, ...)`），不取任何一张派生表。

## 4. 派 T-0169（在制品 1/3）

`tools/` 下新建 `check_base_tables.py`（≤150 行）+ `check_all` **88→89**。用 `ast` 解析四份 `tools/*.py`（不用正则抓 dict），权威用一条正则读 `ItemBase.java`。

- 槽位表（2 张）：键集 == 14 ids，**且值 == 该 id 的 `EquipmentSlotGroup` 名**；
- 集合表（1 张）、语言表（2 张）：键集 == 14 ids。

**派前用判据实现跑过四组**（`/e/tmp/r174probe/judge.py`，跑完即删）：基线 `共 14 个基底 · 5 张派生表 · 0 条问题`；A `BASE_IDS` 加 `totem` → `14·5·1` + `BASE_IDS 多出 totem`；B `SLOT_OF[ring]=OFFHAND` → **`14·5·1`**（汇总与基线一字不差、只问题数 0→1）；C `EN` 删 `amulet` → `14·5·1` + `EN 缺 amulet`。新开池 **C125**。

## 5. 口径

### §13.177 R174 的三条口径（引用别人的框架事实必须带探针 / 「第二份真相」族判据取一份权威 / 派生表按形态分口径不能一锅端）

| 编号 | 口径 |
|---|---|
| R174-a | **写「框架行为」之前必须先用 jar 探针证一次**：R172-b 的「同名 literal 覆盖」是从「`children` 是 map」**推断**出来的，推断错在「合并分支」上；探针 20 行、10 秒跑完，成本远低于一条错口径带来的设计约束（它差点让后续所有命令卡「不许碰别人的 node()」）。判据：**推断 ≠ 事实**，凡要写进 PLAN 的框架行为，先跑一次最小复现。 |
| R174-b | **「第二份真相」族的判据只有一条路：挑一份权威、其余逐张点名**。本族与「未知键」族方向相反（那边查「读不到」，这边查「抄歪了」），但都栽在同一件事上 —— 没人规定谁是权威。权威必须是**输入侧**（`ItemBase.java` 是注册表源头），派生表只能是被检查方；反过来「以尺为准、代码为疑」会让 14 个基底永远自洽。 |
| R174-c | **派生表要按形态分口径，不能一锅端**：槽位表比**键集 + 值**（键集同、值写错 = 静默挂错槽，`check_equipment_slots` 那 14 行正是这种），集合/语言表只比**键集**（值是人类语言，不参与判定）。同一个变量名 `SLOT_OF` 出现在两个文件里就是**两份独立真相**，必须分别报，不许去重。 |
