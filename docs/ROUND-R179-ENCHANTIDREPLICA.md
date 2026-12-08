# R179 · 2026-12-08 · 验 T-0173（武器动作产物内容面收口）+ 派 T-0174（回填 T-0172 的 id 复本四缺口）

工作目录 `E:/RedtaleProject`。全离线本轮（无 Java 改动 ⇒ 未构建、未启测试服；正式服未触碰，25565 无监听）。

## 1. 验收 T-0173 → VERIFIED（3/3 逐字 + 判据④七边界，S8 零偏差）

| 项 | 实测 |
|---|---|
| ① 真机基线（我跑） | `--config E:/server-test/config/redtale_project/weapon_attributes --datapack E:/server-test/world/datapacks/redtale_project` → 逐字 `共 1 条配置 · 1 份对账 · 0 条问题` EXIT=0 |
| ① 缺省 | `共 0 条配置 · 0 份对账 · 0 条问题` EXIT=0（jar 默认侧无 `defaults/weapon_attributes/`，R178-c 口径成立）；只给 `--config` 不给 `--datapack` → `1·0·0` EXIT=0 |
| ② 合成基线 | `1 条配置 · 1 份对账 · 0 条问题` EXIT=0 |
| ② A | `redtale_project:w: attributes.range_bonus 不一致（配置 0.35 · 产物 0.5）` / `1·1·1` / EXIT 1 |
| ② B | `redtale_project:w: 缺字段 attributes.category（配置有、产物没有）` / `1·1·1` / EXIT 1 |
| ② C | `redtale_project:w: 多余字段 attributes.pose（配置没写、产物有）` / `1·1·1` / EXIT 1 |
| ② D | 删产物文件 → **不报**、`1·0·0` EXIT=0（集合面归 T-0167，分工正确） |
| ③ 形态 | `check_all` 逐字 `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`；wc **150** ≤150；`def main`=1；禁词（`net.minecraft|subprocess|exec(|urllib|requests`）=0；`py_compile` 静默；`git status` 恰 3 条 |
| ④-① | `--config <不存在>` → `配置目录读不到` + `0·0·1` EXIT=1，无栈 |
| ④-② | 不给 `--config` 且缺省目录不存在 → `0·0·0` EXIT=0，无任何问题行 |
| ④-③ | `--datapack <不存在>` → `datapack 读不到` + `1·0·1` EXIT=1 |
| ④-④ | 坏配置档 → `w.json5: 解析失败：Expecting property name enclosed in double quotes: line 1 column 39 (char 38)` + `0·0·1` |
| ④-⑤ | 产物 `{"attributes":{` → `产物 redtale_project:w 不是合法 JSON：… (char 15)` + `1·0·1` |
| ④-⑥ | `Better.json5`（夹具**只留**这一份）→ `Better.json5: 文件名不是合法 id（已跳过）` + `0·0·1` EXIT=1 |
| ④-⑦ | 同 id 两份 → `redtale_project:w: 重复定义（redtale_project__w.json5 / w.json5），跳过内容比对` + `2·0·1` EXIT=1 |

**④-⑥ 的一处口径澄清（不是 S8 缺陷）**：卡面写的预期 `0·0·1` 隐含「夹具里只有 `Better.json5`」。我第一次跑时把 `Better.json5` 与合法 `w.json5` 放在同一目录，读数是 `1 条配置 · 1 份对账 · 1 条问题` —— 按卡面「`条配置` = 成功解析且 id 合法的份数」这条定义，`w.json5` 本来就该计入，读数正确。只留非法文件的一份重跑即 `0·0·1`，与卡面一致 ⇒ 差异在夹具，不在尺。口径见 §13.182 R179-b。

七类文案（不一致 / 缺字段 / 多余字段 / 重复定义 / 非法文件名 / 坏档 / 坏产物）全部逐条点亮，无纸面文案。尺文件已合流 S7。

## 2. 本轮最值钱：T-0172 的 id 复本比 Java 松四处（S8 零责任，是我卡面漏写）

T-0173 的 R178-b 结论（「同 id 两份定义 ⇒ 尺弃权」）回头一看，**T-0172 那半边没回填**。顺着这条线读 `EnchantmentGenerator`，发现尺的 id 复本与 Java 有四处不一致，且**根因在卡面**——T-0172 卡面只写「`id` 为非空字符串则用它，否则 `redtale_project:` + 文件名」，而 Java 是三分支 + 合法性校验：

| # | Java 行为（`EnchantmentGenerator.java`） | 尺现状（`check_enchant_product_content.py:60-64`） | 实测后果 |
|---|---|---|---|
| 1 | `resolveId:169-190` 对字符串 `raw.getAsString().trim()` | `ident = raw if isinstance(raw, str) and raw.strip()` —— **只判真值不赋值 trim 结果** | `id: " redtale_project:shared "` → Java 写 `shared.json`；尺找 `" shared ".json` → **假红** `shared : 产物缺（配置有、datapack 没有）`（标签还带尾空格） |
| 2 | `id` 非 null 且非字符串 ⇒ `warnings.add("id 类型不符，已跳过该条")`、**整条不产生产物** | 非字符串 ⇒ 回落文件名 | `id: 5` → Java 跳过、产物本就不该有；尺报 `n: 产物缺` —— 红对了但**指错病因**（读者会去查生成器写盘而实际是 id 被拒） |
| 3 | `ResourceLocation.tryParse:124-128` 非法 ⇒ `warnings.add("id ... 不是合法 id，已跳过")` | 只 `partition(":")`，**零合法性校验** | `id: "redtale_project:Bad/Path"` → 尺报 `Bad/Path: 产物缺`，同上指错病因 |
| 4 | 逐条 `writeIfChanged` 写同一路径 ⇒ **后写覆盖先写**（载入序在 `ConfigStore` 里，尺看不见） | 逐份比对同一产物 | 两份配置同 `redtale_project:shared`（一份 2/5、一份 3/7）→ 落选那份全键报不一致：实测 **2 条假红** `shared: max_level 不一致（配置 2 · 产物 3）` / `shared: weight 不一致（配置 5 · 产物 7）`、`2·2·2`（`份对账` 也虚高成 2，实际只有 1 份产物） |

第 4 条与 R178-b 是同一条规则的另一个落点：**R178 的口径只写进 T-0173 的卡面，没回头看 T-0172**。这是「口径落点」缺陷，不是实现缺陷 —— S8 按卡面逐字实现，零偏差。

价值排序：第 4 条是**假红**（把门禁变成逼人绕开的负担）；第 1 条是假红 + 标签脏（`shared :` 尾空格）；第 2、3 条是**病因误导**（红对了，理由错），属「假红也不该有的那一类」。

## 3. 派 T-0174（池 C131，在制品 1/3）

`tools/check_enchant_product_content.py`（改在役文件，147 → 原型 **173** 行）+ `docs/TASKS.md` 本卡两行。**不新增脚本 ⇒ `check_all` 仍 93**，`check_all.py` 不动。

判据四处修法（全部照 Java 逐分支复写，不发明）：

- id 三分支：`null`/缺键 → 文件名；字符串 → **trim** 后为空则文件名；其他类型 → `<key>.json5: id 类型不符（已跳过）`、**不计入 `条配置`**；
- 合法性：`ns` `[a-z0-9_.-]+`、`path` `[a-z0-9_./-]+`、非空、不含 `..`、不以 `/` 开头 → 不合法报 `<key>.json5: id 不是合法 id（已跳过）`、**不计入**；
- 同 id ≥2 份 → 1 条 `<裸 path>: 重复定义（<a>.json5 / <b>.json5），跳过内容比对`、整组不进比对、`份对账` 计 0；文件名按字典序；**无 `--datapack` 也报**（与产物面无关）。

**派前判据实现实测（`E:/tmp/r179p/j.py` 原型，已删；7 组）**：

| 组 | 读数 |
|---|---|
| 真机基线 | `共 17 条配置 · 17 份对账 · 0 条问题` EXIT=0（**加严不加红**：live 17 份 id 全部与文件名一致且无空格） |
| A 同 id 两份 | `shared: 重复定义（a.json5 / b.json5），跳过内容比对` + `2·0·1` EXIT=1 |
| A′ 同 id 且无 `--datapack` | 同一条 + `2·0·1` EXIT=1 |
| B `id: " redtale_project:shared "` | `1·1·0` EXIT=0（trim 后对上产物，原先的假红消失） |
| B′ `id: " shared "`（无命名空间 + 空格） | 补默认 ns 后正常比对，仅报 `shared: 多余字段 slots`（夹具差异，非 id 问题） |
| C `id: 5` | `n.json5: id 类型不符（已跳过）` + `0·0·1` EXIT=1 |
| D `id: "redtale_project:Bad/Path"` | `u.json5: id 不是合法 id（已跳过）` + `0·0·1` EXIT=1 |

`条配置` 口径不变（成功解析份数），**新增「被 id 规则跳过的不计入」** —— 与 Java「整条跳过」同义，也与 T-0173 的「id 合法才计入」对齐。

## 4. 环境与门禁

- 七门禁全 0：`check_all` **93/93 红 0**、`check_tasks` **174 卡 · 在制品 1**、`check_contracts` **153**、`check_docs` 见 PLAN §13 R179、`check_rounds` / `check_ownership` / `check_checkall` / `check_commands` 各 0。
- 未构建（无 Java 改动）、未启测试服、正式服未触碰（25565 无监听，等 Aki 手动拉）。
- 夹具 `E:/tmp/r179fx`（T-0173 验收）+ `E:/tmp/r179e`（id 漂移实测）+ `E:/tmp/r179p`（判据原型）+ `tools/__pycache__` 已清；无锁；`git status` 收工前仅本轮的 3 条（TASKS/PLAN 等）。
- 派单前读了 `WeaponAttributesGenerator:181-203`（T-0173 已 VERIFIED 的 id 规则）与 `EnchantmentGenerator:169-190`（本轮），确认**两台生成器的 id 规则不同**（前者 `NS_SEP` + `putIfAbsent` 索引，后者 `resolveId` + 逐条写 ⇒ 后写覆盖）—— 同一句「同 id 弃权」在两边成立，但「谁赢」的机制不同，卡面必须各写各的。
