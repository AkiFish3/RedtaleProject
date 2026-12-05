# R170 · 2026-12-06 00:2x~00:5x · 验 T-0164（词条池两级键尺，「未知键」族九面收口）+ 实测 live↔jar 漂移 8 份 + 派 T-0165（`/redtale config drift`）

## 1. 本轮做了什么

| # | 动作 | 结果 |
|---|---|---|
| 1 | 验收 **T-0164**（`check_affix_pool_keys.py`） | **VERIFIED**：3/3 逐字 + 判据④四边界，S8 零偏差 |
| 2 | 收口「未知键」族（九面 / 十张卡） | `check_all` **78→87**，`defaults/` 14+6 面**已无静默面**（`skill_trees` 有原生 WARN） |
| 3 | 审计 C90（jar 默认 ↔ live 配置漂移） | **实测 8 份滞后 + 1 份纯 EOL 差异**，mtime 判据被证伪 |
| 4 | 派 **T-0165**（`core/command/ConfigDriftCommand.java` 新建 + 挂 1 行） | 在制品 **1/3** |

**里程碑**：M0/M1/M2 完成，M3 内容面补网，M4 附魔一档 17 条达标。本轮是**离线尺收口 + 观测面开工**，**无 Java 改动、未构建、未起服**（T-0165 的构建与真机在下轮）。

## 2. 验收 T-0164（逐条证据）

### 2.1 基线
```
$ python tools/check_affix_pool_keys.py
共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题        EXIT=0

$ python tools/check_affix_pool_keys.py -v | head -1
已检查 2 份词条池 · 白名单 顶层 6 键 / slots 3 键
```

### 2.2 反事实三组（副本 `E:/tmp/r170fx`，每组重拷干净 defaults）

| 组 | 构造 | 问题数 | 末行 | EXIT |
|---|---|---|---|---|
| A | `armor_common.json5` 的 `id:` 后加 `icon: "minecraft:book",` | 1 | `顶层 12 处/7 种 · slots 6 处/3 种 · 1 条问题` | 1 |
| B | `sword_common.json5` 单文件 `slots: { prefix: 1,` → `slots: { prefx: 1,` | 1 | `顶层 11 处/6 种 · slots 6 处/4 种 · 1 条问题` | 1 |
| C | **两份 2 处** `slots: { prefix: 1,` → `slots: { prefx: 1,` | **2** | `顶层 11 处/6 种 · slots 6 处/3 种 · 2 条问题` | 1 |

C 组是本卡重点：汇总数字与基线**一字不差**（`11/6`、`6/3`），只有问题数 0→2 ⇒ 问题清单不是从汇总行反推的（R164-a 第五次落地）。2 份的小样本先指名逐文件（`armor_common` 与 `sword_common` 各 1 条，R167-b）。替换前 `grep -n 'slots: { prefix: 1,'` 两份各恰 1 处（`:6`），整串替换只命中数据行，未碰注释区（R161-a）。

### 2.3 判据④ 四边界

| 边界 | 读数 |
|---|---|
| `affix_pools/` 缺失 | `0 份 / 0 处 / 0 种 / 1 条` + `affix_pools目录读取失败`、无栈 |
| `zz_bad.json5` 语法错 | `3 份 / 顶层 11 处 / slots 6 处` + 1 条 ⇒ **份含坏档、键不计**（R168-a） |
| `zz_arr.json5` 顶层数组 | 同数 + `解析失败：顶层不是对象` 1 条 |
| `armor_common` 的 `slots` 写成字符串 | `3 份`、顶层照计 `11 处/6 种`、slots `3 处/3 种`（只剩 `sword_common`）、1 条 `slots 不是对象，已跳过该 slots` |

### 2.4 接线与形态
```
$ python tools/check_all.py 2>&1 | tail -1
共 87 个脚本 · 跑成 87 · 跳过 0 · 红 0
$ wc -l < tools/check_affix_pool_keys.py     → 93
$ grep -c "def main" tools/check_affix_pool_keys.py → 1
$ grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" … → 0
$ git status --porcelain → 恰 3 条（新增脚本 + check_all + TASKS）
```

## 3. 「未知键」族收口清单

| 面 | 卡 | 级别 | `check_all` |
|---|---|---|---|
| 四份顶层数值配置 | T-0156 | 单级（14 + 8 嵌套） | 78→79 |
| `enchantments/` | T-0157 | 单级（13 键） | 79→80 |
| `items/` | T-0158 | 单级（16 键） | 80→81 |
| `mobs/` | T-0159 | 单级（10 键） | 81→82 |
| `affixes/` | T-0160 | 单级（6 键） | 82→83 |
| `drops/` | T-0161 | **两级**（顶层 3 + 条目 5） | 83→84 |
| `sets/` | T-0162 | **两级**（4 + 3） | 84→85 |
| `levels/` + `jobs/` | T-0163 | **两级**（6 + 曲线 4） | 85→86 |
| `affix_pools/` | T-0164 | **两级**（6 + slots 3） | 86→87 |

**结论**：十张卡（含 T-0155 词条 `stats`）、八把内容面尺 + 一把配置面尺，`check_all` **78→87**。按 R169-a 的三列普查表，`defaults/` 的 14 个子目录 + 6 个根文件已无「静默未知键」面；`skill_trees` 由 `SkillTreeSpec.java:45,53` 原生 WARN 覆盖，不另立离线尺。

## 4. 新发现：live ↔ jar 默认漂移 **8 份**（C90 第三次证据，这次带量）

判据与读数（只读 `os.walk`，未改 live 任何字节）：

| 口径 | 一致 | 内容不同 | 仅 live 有 | 合计 |
|---|---|---|---|---|
| 原始字节 | 87 | **9** | 4 | 100 |
| CRLF→LF 归一 | 88 | **8** | 4 | 100 |

⇒ **有 1 份仅 EOL 差异**（raw 比会假红，整份 diff 全红、与真漂移外观一致），故任何跨「Windows 落盘 ↔ jar 资源」的字节比较**必须先归一**（R170-b）。

8 份滞后名单（每份 `diff` 看过，全是 live **缺 jar 新增的键/注释**，不是服主手改）：

| 文件 | 落后内容（摘要） |
|---|---|
| `attack_speed.json5` | 缺 D19 之后整段注释与 4 个 `effect_attack_speed` 键 |
| `damage.json5` | 缺 `category_attributes` 两条分轴（R26-b / Q-018） |
| `drops/ember_guard.json5` | 缺 jar 新增注释行 |
| `enchantments/soul_reap.json5` | 缺尾段若干行 |
| `enchantments/super_sharpness.json5` | 同上 |
| `items/demo_chestplate.json5` | 缺 `set_id` 段与 `rev` 注释 |
| `items/demo_robe.json5` | 缺 `rev: 1` + `set_id` |
| `mobs/ember_guard.json5` | 缺 `drops` 说明注释 |

仅 live 有 4 份 = R159-a 记的残留：`items/probe_hungry.json5`、`items/t_test_sword.json5`、`items/t_upg_sword.json5`、`weapon_attributes/test_sword.json5`。

**根因**：`ConfigStore.ensureDefaults()`（`:191-206`）`Files.exists(target) → continue`（T-0059 口径「只补缺不覆盖」）。⇒ jar 更新过的默认文件永远到不了已有服；R139-a（白摇 12 次）、R144（三只怪 `drops:` 到不了 live）是同一病的两次发作，本轮把「有没有、有几份」变成了可数的读数。

**mtime 判据被证伪**（R170-a）：`items/demo_chestplate.json5` 的 live mtime 比 jar **晚 183 秒**、内容却滞后 —— `ensureDefaults` 落盘写的是「现在」，首启后 live mtime 必然晚于 jar 源码 mtime。mtime 只对「同一进程内 reload 前后」有效（`ConfigDiff` 正是这么用的）。

## 5. 派单 T-0165

新建 `core/command/ConfigDriftCommand.java`（≤200 行，**纯只读**：不写盘、不 reload、不碰 `DEFAULT_FILES`）+ `RedtaleCommand.java` **只加 1 行**（`.then(ConfigDriftCommand.node())`，`display` 之后）。命令 `/redtale config drift` 每次现读 live 与 jar 资源、按 CRLF→LF 归一后逐份比较，返回「内容不同」份数（干净面 0）。

派前预验（本机离线核算，非估）：

```
$ python -c "walk E:/server-test/config/redtale_project + src/main/resources/redtale/defaults"
live json5: 100          jar json5: 96
SAME: 88   DIFF: 8   LIVEONLY: 4        (归一后)
raw  → SAME: 87   DIFF: 9               (未归一，多 1 份 EOL 假红)
```

真机期望（下轮验）：`一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）` + 8 个名字点满、返回 8；反事实（live `crit.json5` 加一行 `// drift probe`，命令现读不用重启）→ `87 · 9 · 4`、点名 `crit.json5`、返回 9。

## 6. 门禁与环境

- 七门禁全 0：`check_all` **87/87 红 0**、`check_tasks` **165 张卡 · 在制品 1 · 0 问题**、`check_contracts` **144 条 · 0 问题**、`check_docs` 见门禁输出、`check_rounds` / `check_ownership` / `check_checkall` 各 0。
- 环境：**未构建**（无 Java 改动）、**未启测试服**（T-0164 全离线，live 只做只读比对）、**正式服未触碰**、夹具 `E:/tmp/r170fx` 与 `tools/__pycache__` 已清、无构建锁。

## 7. 口径 §13.173

| 编号 | 口径 |
|---|---|
| R170-a | 漂移判据只能是**内容**，不能是 mtime/大小（`ensureDefaults` 落盘写「现在」，live mtime 必然晚于 jar 源）。 |
| R170-b | 跨「Windows 落盘 ↔ jar 资源」的字节比较**先 CRLF→LF 归一**：raw 9 vs 归一 8，那 1 份纯 EOL 差异的 diff 外观与真漂移完全一样。 |
| R170-c | 族收口要报出**「几张卡 / 几把尺 / 门禁从多少到多少 / 还剩几个面」**，报不出清单就是还有面没数。 |
