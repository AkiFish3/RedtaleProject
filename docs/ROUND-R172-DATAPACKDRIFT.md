# R172 · 2026-12-06 12:4x~13:0x · 验 T-0166（`/redtale datapack enchant` 真机 `18·17·1·0` 收口）+ 派 T-0167（`weapon_attributes` 产物面同尺）

## 1. 本轮做了什么

| # | 动作 | 结果 |
|---|---|---|
| 1 | 构建 + 部署新 jar + 起测试服 | EXIT=0（UP-TO-DATE）/ jar **737745 B** / `Done (2.411s)` |
| 2 | 验收 **T-0166**（`DatapackDriftCommand`） | **VERIFIED**：3/3 + 真机，S8 零偏差 |
| 3 | 返回值用 `execute store result score` 读出 | 首跑 **1**、反事实 **2**（R171-a 第二次落地） |
| 4 | 派 **T-0167**（`WeaponAttrDriftCommand.java` 新建 + 挂 1 行） | 在制品 **1/3** |
| 5 | 派单前现查推翻 C122 的两条原设想 | 配置面 = 内部引用子集、外部引用必须排除（R172-a/c） |

**里程碑**：M0 观测面（第七十七例收口、第七十八例开工）。本轮无内容面改动，全部落点在「产物面看得见」。

## 2. 验收 T-0166

### 2.1 验收 ① 构建与产物

```
$ D:/redtale-work/tools/gradle-8.8/bin/gradle build --offline     → EXIT=0（UP-TO-DATE，5s）
$ ls -l build/libs/redtale_project-0.1.0.jar                      → 737745 B
$ unzip -l …jar | grep -cE "core/command/DatapackDriftCommand\.class$"  → 1
$ unzip -l …jar | grep "DatapackDriftCommand"
   2355  com/redtale/project/core/command/DatapackDriftCommand$Scan.class
   9250  com/redtale/project/core/command/DatapackDriftCommand.class
```

### 2.2 验收 ② 形态（6 项）

| 断言 | 期望 | 实测 |
|---|---|---|
| `grep -c "DatapackDriftCommand.node()" RedtaleCommand.java` | 1 | 1 |
| `grep -c 'literal("datapack")' DatapackDriftCommand.java` | 1 | 1 |
| `grep -c 'literal("enchant")' DatapackDriftCommand.java` | 1 | 1 |
| `wc -l < DatapackDriftCommand.java` | ≤200 | 95 |
| `grep -cE "net\.minecraft" DatapackDriftCommand.java` | >0 | 6 |
| `grep -cE "Files\.write|Files\.delete|createDirectories|reload\(" …` | 0 | 0 |
| `git status --porcelain \| wc -l` | 3 | 3 |

`git diff` 显示挂载行插在 `ConfigDriftCommand.node()` 之后、未动已有行与 import 区。工作副本换行与全仓一致（CRLF，`git` 提交时归一）。

### 2.3 验收 ③ 真机

```
Done (2.411s)   25567 + 25577 LISTEN（起服 → RCON stop → 两端口释放）

/redtale datapack enchant
[redtale] 附魔产物对账：产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0
  仅产物有：frost_edge
```

**返回值（R171-a）**：

```
scoreboard objectives add rtdp dummy                → Created new objective
scoreboard players set #rt rtdp 0                   → Set [rtdp] for #rt to 0
execute store result score #rt rtdp run redtale datapack enchant
scoreboard players get #rt rtdp                     → #rt has 1 [rtdp]
```

### 2.4 反事实（命令每次现读，全程不重启、不 reload）

| 步 | 操作 | 输出首行 | 读数 |
|---|---|---|---|
| 基线 | —— | `产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0` + `  仅产物有：frost_edge` | 1 |
| A | live 新建 `config/redtale_project/enchantments/zz_probe.json5` | `产物 18 · 配置 18 · 仅产物有 1 · 仅配置有 1` + `  仅配置有：zz_probe` | **2** |
| B | 删该文件 | 退回 `18 · 17 · 1 · 0` / `  仅产物有：frost_edge` | **1** |

「仅配置有」这一行（`missing` 侧）第一次被真机点亮：`zz_probe` 只出现在配置目录、产物里没有，正是「配置加了但没 reload/没重新生成」的形状。

### 2.5 附验

`grep RedtaleProject console_r172.log | grep -cE "WARN|ERROR"` = **0**、`invalid item` = **0**；计分板 `rtdp` 已 `remove`。

## 3. 派单 T-0167（`weapon_attributes` 产物面）

### 3.1 缺口（数出来的）

| 面 | 现状 | 谁看得见 |
|---|---|---|
| jar 默认 ↔ live 配置 | 8 份滞后 | `config drift`（T-0165） |
| live 配置 ↔ 附魔产物 | 孤儿 1（`frost_edge`） | `datapack enchant`（T-0166，本轮） |
| live 内容 ↔ **武器动作产物** | **孤儿不清**（`WeaponAttributesGenerator` 只写不删） | **无人**（离线尺只到配置↔配置） |

`items/WeaponAttributesGenerator.java:69-140` 与 `EnchantmentGenerator` 同族：`TagJson.writeIfChanged` 只覆写、没有 prune。内容侧删掉 `weapon_attributes:` 那一行后，`world/datapacks/redtale_project/data/redtale_project/weapon_attributes/<id>.json` 仍在磁盘、仍是 D15 的活前置。

### 3.2 基线实测（停机后离线 `ls`，2026-12-06 12:5x）

```
world/datapacks/redtale_project/data/redtale_project/weapon_attributes/
    test_sword.json                                  ← 产物 1 份
config/redtale_project/items/*.json5 里带 weapon_attributes 的 7 条：
    demo_battlestaff → bettercombat:staff            ← 外部 ×6，不算
    demo_dagger      → bettercombat:dagger
    demo_greataxe    → bettercombat:axe
    demo_longsword   → bettercombat:claymore
    demo_spear       → bettercombat:spear
    demo_warhammer   → bettercombat:hammer
    t_test_sword     → redtale_project:test_sword    ← 内部 ×1，算
⇒ 产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0 · 返回 0
```

### 3.3 派单前现查推翻 C122 的两条原设想

C122 原文写「配置面 = `items/*.json5` 里带 `weapon_attributes` 的那些，按内容过滤而不是全量」。照这句派会直接写错两处：

1. **配置面不是 items 全量，也不是定义集**：15 件物品里 7 件有引用，其中 6 件是外部命名空间 —— 拿 items 引用全集当期望集会造 6 条假 `missing`；反过来拿 `weapon_attributes/*.json5` 定义集当期望集也不对（定义存在但无人引用时本就无产物）。期望集只能是「引用里**内部命名空间**的 path 子集」。
2. **外部引用的「无产物」是正常态**：`WeaponAttributesGenerator:100-105` 对外部命名空间找不到定义时直接 `continue`（外部动作由对方 mod 的 jar 提供），**不生成、不告警**。把它算进引用侧就是 6 条永远红的 `missing`。

⇒ 口径 §13.175 R172-a / R172-c；卡面把 6 条外部引用逐条点名并写清「不算」。

### 3.4 卡面要点

- 新类 `core/command/WeaponAttrDriftCommand.java`（≤200 行，纯只读），`RedtaleCommand.java` 只加 1 行。
- **根级字面量 `/redtale weaponattr`**：不嵌进 `datapack` 下（理由见 §4 R172-b）。
- 引用侧复用 `WeaponAttributesGenerator.normalizeRef` + `NAMESPACE`（不许写第二份键映射）；`TreeSet` 去重；只扫本层 `.json`。
- 输出 `[redtale] 武器动作产物对账：产物 <p> · 引用 <r> · 仅产物有 <o> · 仅引用有 <m>`，两行清单各最多 8 个；返回 `o+m`。
- 真机期望 `产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0` / 返回 0；反事实 A（`items/zz_probe.json5` + reload）→ `1·2·0·1` / 1；反事实 B（删 `t_test_sword` 的 `weapon_attributes:` 行 + reload）→ `1·0·1·0` / 1，均需还原 + `cmp IDENTICAL`。

## 4. 本轮新发现：命令树的同名 literal 静默覆盖（C123）

派单时本来想「在 `datapack` 后面再挂一个 `weapon` 分支」，现查 Brigadier：`CommandNode.children` 是 `name → node` 的 map，**两个同名 `literal("datapack")` 兄弟节点后者覆盖前者**。后果的形状很毒：

- `/redtale weaponattr` 正常能跑；
- `/redtale datapack enchant`（T-0166 刚验收的那条）**直接消失**；
- `tools/check_commands.py` 只核「类 ↔ 挂载行」，`check_all` 全绿，编译期零警告。

⇒ 本卡改走**根级新字面量**，并在卡面写死「不许重挂同名分支」；新开池 **C123** 记这条元层盲区（默认 A = 不派，观察项）。

## 5. 环境与收尾

| 项 | 值 |
|---|---|
| 构建 | 1 次（取锁 → 删锁），EXIT=0（UP-TO-DATE 5s），jar 737745 B |
| 测试服 | 1 启 1 停（java 直调 `@libraries/…/win_args.txt` → RCON `stop`），`Done (2.411s)`，25567+25577 已释放 |
| 正式服 | **未触碰**（25565+25575 为 Aki 的 PID 46640，仅 `netstat` 观测） |
| live jar | 备份 `redtale_project-0.1.0.jar.r171.bak`（732483 B） |
| live 配置 | `enchantments/zz_probe.json5` 已删；`cmp` 无残留 |
| 计分板 | `rtdp` 已 `remove` |
| 构建锁 | 已删，`.queue/` 空 |

## 6. 门禁

`check_all` **87/87 红 0**、`check_tasks` **167 张卡 · 在制品 1 · 0 问题**、`check_commands` 0、`check_contracts` **146 条 · 0 问题**、`check_docs` **188 份/695 引用 · 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0。
