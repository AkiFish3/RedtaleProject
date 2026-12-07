# R178 · 2026-12-08 · 验 T-0172（附魔产物内容面收口）+ 派 T-0173（武器动作产物内容面）

工作目录 `E:/RedtaleProject`。全离线本轮（无 Java 改动 ⇒ 未构建、未启测试服；正式服未触碰）。

## 1. 验收 T-0172 → VERIFIED（3/3 逐字 + 判据④四边界 + 六项文案附验，S8 零偏差）

| 项 | 实测 |
|---|---|
| ① 真机基线 | `--datapack E:/server-test/world/datapacks/redtale_project` → 逐字 `共 17 条配置 · 17 份对账 · 0 条问题` EXIT=0 |
| ① 无参 | `共 17 条配置 · 0 份对账 · 0 条问题` EXIT=0；**从 `/tmp` 用绝对路径跑同为 17 条** ⇒ 缺省配置路径按脚本位置解析、不依赖 cwd |
| ② 合成基线 | `1 条配置 · 1 份对账 · 0 条问题` EXIT=0 |
| ② A | `t: max_level 不一致（配置 2 · 产物 3）` / `1·1·1` / EXIT 1 |
| ② B | `t: 缺字段 slots（配置有、产物没有）` / `1·1·1` / EXIT 1 |
| ② C | `t: description 不一致（配置 enchantment.redtale_project.t · 产物 enchantment.redtale_project.x）` / `1·1·1` / EXIT 1 |
| ③ 形态 | `check_all` 逐字 `共 92 个脚本 · 跑成 92 · 跳过 0 · 红 0`；wc **147** ≤150；`def main`=1；禁词 0；`py_compile` 静默；`git status` 恰 3 条 |
| ④-1 | `--config <不存在>` → `配置目录读不到` + `0·0·1` EXIT=1，无栈 |
| ④-2 | `--datapack <不存在>` → `datapack 读不到` + `1·0·1` EXIT=1 |
| ④-3 | 坏档 → `t.json5: 解析失败：Expecting property name enclosed in double quotes: line 2 column 1 (char 45)` + `0·0·1` |
| ④-4 | 产物 `{"description":{` → `产物 t 不是合法 JSON：… (char 17)` + `1·0·1` |

S8 的进度行只跑了两条离线验收（卡面第 1 条写明「S7 跑」），本轮由我补跑真机基线与四边界 —— 全过。

**六项卡面未列的文案附验（我加的，验收从严）**：

- `t: 多余字段 weight（配置没写、产物有）` + `t: 产物未知键 bogus_key` → 2 条、`1·1·2`；
- `t: max_level 非数字（配置 '2' · 产物照写了）`（配置侧非数字、产物照写）→ 1 条；
- `t: 产物缺（配置有、datapack 没有）` → 1 条、`1·0·1`；
- `产物 t 不是 JSON 对象`（产物写 `[1,2]`）→ 1 条、`1·0·1`；
- 产物多出 `z.json`（配置没有）→ **不报**、`1·1·0`，分工正确（T-0166 的活）。

⇒ 八类文案逐条点亮，无一条只在纸面上。尺文件已合流 S7。

## 2. 本轮最值钱：C129 的形态假设被现查推翻（不需要复本键映射）

派 T-0173 前按 R172-a 纪律先读生成器**输入侧**：`WeaponAttributesGenerator.generateAll:129-132` 写盘是

```java
TagJson.writeIfChanged(out, GSON.toJson(entry.getValue().root()) + "\n", "weapon_attributes", warnings)
```

即**配置根整段透传**：不改写任何键、没有 `PASS_THROUGH` 白名单、没有"类型不符就省略"规则。对比附魔的 `EnchantmentGenerator.convert():139-157` 三条规则，两者形态完全不同。

结论：C129 的中心工作是**结构等价比对**，唯一需要复本的是「配置文件名 ↔ 完整 id」（`indexDefinitions:195-203` 的 `NS_SEP` 规则）。**卡面必须明确禁止照抄 T-0172 的 `PASS_THROUGH` / `description` 改写 / 数字三键规则** —— 抄过来会对每一份产物造 10 条假红（产物里没有 `weight`、`description` 形状也不一样）。

副产品：R177-a「复本型尺必须先证正常态 0 条」这条口径仍然成立，但**适用范围要收窄** —— 只有「尺复写了转换规则」时才需要；纯透传型生成器的尺不属于复本型（判据即等价，不存在"尺自己写歪"的空间）。

## 3. 新发现的坑：同 id 两份定义会让本尺造一片假红

`indexDefinitions:202` 是 `defs.putIfAbsent(id, file)`：`w.json5` 与 `redtale_project__w.json5` 都映射到 `redtale_project:w`，**后者静默失效、零 WARN**。若本尺按文件名逐份去比产物，落选那份会把该 id 的全部键报成"不一致" —— 一条真问题变成 N 条假红，且读者无从判断谁是源头。

处置（写进卡面）：**同一 `ns:path` 出现 ≥2 份 ⇒ 该 id 报 1 条 `重复定义`、整组跳过内容比对**。不许挑"第一份"——谁赢取决于 `ConfigStore` 的载入顺序，不在本尺可见范围内。

实测（判据原型）：`w.json5` + 复制出的 `redtale_project__w.json5` → 恰 1 条 `redtale_project:w: 重复定义（redtale_project__w.json5 / w.json5），跳过内容比对`、`共 2 条配置 · 0 份对账 · 1 条问题`、EXIT=1。

## 4. 派 T-0173（在制品 1/3，C129）

- 独占文件：`tools/` 下新建 `check_weaponattr_product_content.py`（≤150 行；判据原型实测 **110 行**，留 40 行余量）+ `tools/check_all.py` **+1 行**（92→93）+ `docs/TASKS.md`（本卡状态/进度）。
- CLI：`--config <目录>` 缺省 = 脚本上一级下 `src/main/resources/redtale/defaults/weapon_attributes`（**该目录当前不存在**，jar 合法不带默认动作定义 ⇒ 缺省缺目录必须静默绿，否则 `check_all` 无参即红）；`--datapack ""` 缺省 = 不做产物面。
- 判据：结构等价 + 嵌套 dict 扁平成 `a.b` 路径逐键点名，list 与标量整体比；产物缺文件不报（T-0167 的活）；同 id 重复定义跳组。
- 「`--config` 显式缺目录报 1 条 / 缺省缺目录静默绿」两口径分开写 —— 这是本卡与 T-0172 的第二个结构差异（那边缺省目录一定存在）。

**派前判据实现实测 11 组**（`E:/tmp/r178p/j.py` 原型 + `tools/` 下的临时原型 `_r178j.py` / `_r178j2.py`，均已删）：

| 组 | 读数 | EXIT |
|---|---|---|
| 真机 live 基线（`--config E:/server-test/config/redtale_project/weapon_attributes`） | `1 条配置 · 1 份对账 · 0 条问题` | 0 |
| 缺省（jar 无该目录） | `0·0·0` | 0 |
| 合成基线 | `1·1·0` | 0 |
| A 产物 `range_bonus` 0.35→0.5 | `redtale_project:w: attributes.range_bonus 不一致（配置 0.35 · 产物 0.5）`、`1·1·1` | 1 |
| B 删 `attributes.category` | `redtale_project:w: 缺字段 attributes.category（配置有、产物没有）`、`1·1·1` | 1 |
| C 加 `attributes.pose` | `redtale_project:w: 多余字段 attributes.pose（配置没写、产物有）`、`1·1·1` | 1 |
| D 删产物文件 | `1·0·0`（不报） | 0 |
| ① `--config` 显式不存在 | `配置目录读不到`、`0·0·1` | 1 |
| ③ `--datapack` 不存在 | `datapack 读不到`、`1·0·1` | 1 |
| ④ 配置坏档 | `w.json5: 解析失败：… (char 39)`、`0·0·1` | 1 |
| ⑤ 产物坏 JSON | `产物 redtale_project:w 不是合法 JSON：… (char 16)`、`1·0·1` | 1 |
| ⑥ 大写非法名 | `Better.json5: 文件名不是合法 id（已跳过）`、`0·0·1` | 1 |
| ⑦ 同 id 重复定义 | `重复定义（redtale_project__w.json5 / w.json5）`、`2·0·1` | 1 |

## 5. 现查出的两条内容面事实（新池 C130，未派）

1. **jar 默认侧 0 份动作定义**：`src/main/resources/redtale/defaults/` 下**没有** `weapon_attributes/` 目录；`defaults/items/*.json5` 里 6 处引用**全是 `bettercombat:*` 外部**（`staff` / `dagger` / `axe` / `claymore` / `spear` / `hammer`），内部引用 0 处。⇒ 只装 jar 时武器动作**全部走 BetterCombat 内置项**，D15 的"只乘不覆盖"成立；`redtale_project:*` 内部动作目前**只在 live 侧存在 1 份**（`test_sword.json5`，Aki 手写）。
2. **重复 id 静默失效**（见 §3）：`putIfAbsent` + 零 WARN，与 T-0166/T-0167 的"只写不删"同族。

两条都属内容/结构决策，不派 S8；记池 **C130**（默认动作定义要不要补 = Aki 面；重复 id 已有离线尺兜住）。

## 6. 口径 §13.181（三条）

- **R178-a**：「复本型」的判定看生成器**是否改写**，不看它是否"写文件"。纯透传（`GSON.toJson(root())`）的尺是**等价型**，没有"尺自己写歪"的空间 ⇒ 不需要真机基线来"证明正常态"，也不能照抄别的生成器那套键规则。
- **R178-b**：同一 id 有两份定义时，**尺一律弃权**（报重复、不比对）。任何"挑一份来比"的选择都在替生成器猜载入顺序，猜错就造假红；假红最终逼内容作者绕门禁。
- **R178-c**：缺省参数与显式参数可以**不同语义**，但必须逐条写清。`--config` 显式给错 = 用户错误（报 1 条）；缺省目录不存在 = jar 的正常态（静默绿）。同一行为在两条路径上给不同答案，前提是卡面把"谁给的值"写进判据。

## 7. 环境

未构建（无 Java 改动）、未启测试服（全离线）、**正式服未触碰**、夹具 `E:/tmp/r178fx` + `E:/tmp/r178p` 与 `tools/__pycache__`、原型 `tools/_r178j*.py` 已清、无锁、工作区 `git status` 恰 3 条（TASKS + check_all + 新尺待落）。
