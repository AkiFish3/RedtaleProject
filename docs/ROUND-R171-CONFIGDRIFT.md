# R171 · 2026-12-06 06:3x~07:0x · 验 T-0165（`/redtale config drift` 真机 `88·8·4` 收口）+ 派 T-0166（`/redtale datapack enchant` 产物↔配置集合对账）

## 1. 本轮做了什么

| # | 动作 | 结果 |
|---|---|---|
| 1 | 构建 + 部署新 jar + 起测试服 | EXIT=0 / jar **732483 B** / `Done (2.412s)` |
| 2 | 验收 **T-0165**（`ConfigDriftCommand`） | **VERIFIED**：3/3 + 真机，S8 零偏差 |
| 3 | 把「返回值」变成可断言数字 | `execute store result score` 读出 **8**（R171-a） |
| 4 | 派 **T-0166**（`core/command/DatapackDriftCommand.java` 新建 + 挂 1 行） | 在制品 **1/3** |

**里程碑**：M0 观测面（第七十六例落地、第七十七例开工）。本轮是**观测面真机收口 + 产物面开工**，无内容面改动。

## 2. 验收 T-0165

### 2.1 验收 ① 构建与产物

```
$ D:/redtale-work/tools/gradle-8.8/bin/gradle build --offline     → EXIT=0（16s）
$ ls -l build/libs/redtale_project-0.1.0.jar                      → 732483 B
$ unzip -l …jar | grep -cE "core/command/ConfigDriftCommand\.class$"  → 1
$ unzip -l …jar | grep "ConfigDriftCommand"
   2327  ConfigDriftCommand$Scan.class
   8946  ConfigDriftCommand.class
```

### 2.2 验收 ② 形态（6 项）

| 断言 | 期望 | 实测 |
|---|---|---|
| `grep -c "ConfigDriftCommand.node()" RedtaleCommand.java` | 1 | 1 |
| `grep -c 'literal("config")' ConfigDriftCommand.java` | 1 | 1 |
| `wc -l < ConfigDriftCommand.java` | ≤200 | 102 |
| `grep -cE "net\.minecraft" ConfigDriftCommand.java` | >0 | 4 |
| `grep -cE "Files\.write|createDirectories|\.delete\(|reload\(" …` | 0 | 0 |
| `git status --porcelain \| wc -l` | 3 | 3 |

`git diff --numstat` = `2 1 docs/TASKS.md`、`1 0 RedtaleCommand.java`，挂载行插在 `DisplayCommand` 之后，未动已有行与 import 区。

### 2.3 验收 ③ 真机

```
Done (2.412s)   PID 35764   25567 + 25577 LISTEN

/redtale config drift
[redtale] 配置漂移：一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）
  内容不同：attack_speed.json5, damage.json5, drops/ember_guard.json5, enchantments/soul_reap.json5,
            enchantments/super_sharpness.json5, items/demo_chestplate.json5, items/demo_robe.json5, mobs/ember_guard.json5
  仅 live 有：items/probe_hungry.json5, items/t_test_sword.json5, items/t_upg_sword.json5, weapon_attributes/test_sword.json5
```

**返回值（关键，R171-a）**：

```
scoreboard objectives add rtdrift dummy            → Created new objective
scoreboard players set #rt rtdrift 0               → Set [rtdrift] for #rt to 0
execute store result score #rt rtdrift run redtale config drift
scoreboard players get #rt rtdrift                 → #rt has 8 [rtdrift]
```

### 2.4 反事实（命令每次现读，全程不重启）

| 步 | 操作 | 输出首行 | 读数 |
|---|---|---|---|
| 基线 | —— | `一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）` | 8 |
| A | live `config/redtale_project/crit.json5` 末尾追加 `// drift probe` | `一致 87 · 内容不同 9 · 仅 live 有 4` | **9** |
| B | `cp` 回备份（`cmp` → IDENTICAL） | `一致 88 · 内容不同 8 · 仅 live 有 4` | **8** |

A 步的第二行 `crit.json5` 恰好插在 `attack_speed` 与 `damage` 之间（字典序成立），9 名点满后折 `…等 1 份`（`d>8` 分支被真测）⇒ 排序与折行都不是摆设。

## 3. 派单 T-0166（C102 的「看得见」半边）

### 3.1 缺口（数出来的）

| 面 | 现状 | 谁看得见 |
|---|---|---|
| jar 默认 ↔ live 配置 | 8 份滞后 | `config drift`（T-0165） |
| live 配置 ↔ world 产物 | **孤儿不清**（`frost_edge` 自 R24） | **无人**：`check_enchants --datapack` 只 `[提示]`、`check_all` 离线不读 world |

```
$ ls world/datapacks/redtale_project/data/redtale_project/enchantment/ | wc -l   → 18
$ ls config/redtale_project/enchantments/ | wc -l                                  → 17
$ comm 差集 → 仅产物有 { frost_edge } ；仅配置有 ∅
```

根因：`EnchantmentGenerator.generateAll` 只写不删。

### 3.2 卡面冻结要点

- 新类 `DatapackDriftCommand.java`（≤200 行、纯只读）+ `RedtaleCommand.java` 1 行（`config drift` 之后）。
- 产物根照抄 `EnchantListCommand.java:56` 的 `getWorldPath(LevelResource.DATAPACK_DIR)` 形；配置根 `RedtaleCore.get().config().root().resolve("enchantments")`。
- **只比文件名 stem，不解析 JSON5**（R171-c：文件名即生成器输出键；`id` 与文件名不一致的面划给 C121）。
- 返回 `orphan + missing`（基线 **1**）；真机期望 `产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0` + `  仅产物有：frost_edge`。
- 反事实往 live 配置加 `zz_probe.json5`（**不重启、不 reload**）→ `18 · 18 · 1 · 1`、返回 **2**，删文件退回。

### 3.3 池子

- **C121**（新开）：产物**内容**滞后（配置改了但生成器映射没接上 / 手工恢复文件），要做必须**复用 `EnchantmentGenerator.convert()` 的键映射**，否则第二份真相。
- **C122**（新开）：`weapon_attributes/` 同尺（`RedtaleCore:289` 同一「只写不删」），等 T-0166 形态真机证过再复制。
- **C120**（存）：`config sync` 可写出口，等 Aki 拍语义（默认 A = 只列清单不写盘）。

## 4. 环境与收尾

| 项 | 值 |
|---|---|
| 构建 | 1 次（取锁 → 删锁），EXIT=0，16s，jar 732483 B |
| 测试服 | 1 启 1 停（`run-test.bat` → RCON `stop`），`Done (2.412s)`，PID 35764 |
| 正式服 | **未触碰**（25565+25575 为 Aki 的 PID 46640，仅 `netstat` 观测） |
| live jar | 备份 `.r170.bak`（727228 B），新 jar `cmp` IDENTICAL |
| live 配置 | `crit.json5` 已 `cp` 还原并 `cmp` 校验；`zz_probe` 未创建 |
| 计分板 | `rtdrift` 已 `remove` |
| 构建锁 | 已删，`.queue/` 空 |

## 5. 门禁

`check_all` **87/87 红 0**、`check_tasks` **166 张卡 · 在制品 1 · 0 问题**、`check_commands` 0 问题、`check_contracts` **145 条**、`check_docs` **187 份/693 引用**、`check_rounds` / `check_ownership` / `check_checkall` 各 0。

## 6. 三条口径（§13.174）

| 编号 | 口径 |
|---|---|
| R171-a | 命令的「返回值」必须变成可断言的数字：`execute store result score <holder> <obj> run <cmd>`，读完 `remove`。肉眼读输出只能证打印。 |
| R171-b | 「配置面」与「产物面」是两张网：前者证「写不写得到服上」，后者证「生成器删不删 / 生不生成」。都绿才叫「改了 + 落地了 + 重新生成过」。 |
| R171-c | 「文件名就是输出键」可冻结，但要写进卡面，并明写被划出去的那条语义（`id`↔文件名不一致 → C121）。 |
