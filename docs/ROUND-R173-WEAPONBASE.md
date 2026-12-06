# R173 · 2026-12-06 18:5x~19:1x · 验 T-0167（`/redtale weaponattr` 真机 `1·1·0·0` 收口，两侧反事实全亮）+ 派 T-0168（武器基底 ↔ `weapon_attributes` 双向覆盖尺）

## 1. 本轮做了什么

| # | 动作 | 结果 |
|---|---|---|
| 1 | 构建 + 部署新 jar + 起测试服 | EXIT=0（UP-TO-DATE 6s）/ jar **743309 B** / `Done (2.572s)` |
| 2 | 验收 **T-0167**（`WeaponAttrDriftCommand`） | **VERIFIED**：3/3 + 真机，S8 零偏差 |
| 3 | 返回值经 `execute store result score` 读出 | 基线 **0**、A **1**、B **1**（R171-a 第三次落地） |
| 4 | 派 **T-0168**（`tools/` 下新建 `check_weapon_base_cover.py`） | 在制品 **1/3** |
| 5 | 派单前用探针实测三组读数 | 基线 `15/6/9/0`、A `16/7/9/1`、B `15/7/8/1`、C `15/6/9/1` |

**里程碑**：M0 观测面（第七十八例收口、第七十九例开工）。本轮无内容面改动；T-0168 回到离线内容面，补 D15 的**配置侧完整性**。

## 2. 验收 T-0167

### 2.1 验收 ① 构建与产物

```
$ D:/redtale-work/tools/gradle-8.8/bin/gradle build --offline     → EXIT=0（UP-TO-DATE，6s）
$ ls -l build/libs/redtale_project-0.1.0.jar                      → 743309 B
$ unzip -l …jar | grep -cE "core/command/WeaponAttrDriftCommand\.class$"  → 1
$ unzip -l …jar | grep "WeaponAttrDriftCommand"
   2357  com/redtale/project/core/command/WeaponAttrDriftCommand$Scan.class
   9827  com/redtale/project/core/command/WeaponAttrDriftCommand.class
```

### 2.2 验收 ② 形态（6 项）

| 断言 | 期望 | 实测 |
|---|---|---|
| `grep -c "WeaponAttrDriftCommand.node()" RedtaleCommand.java` | 1 | 1 |
| `grep -c 'literal("weaponattr")' WeaponAttrDriftCommand.java` | 1 | 1 |
| `grep -c 'literal("datapack")' WeaponAttrDriftCommand.java` | **0**（不许重挂同名分支） | 0 |
| `wc -l < WeaponAttrDriftCommand.java` | ≤200 | 110 |
| `grep -cE "net\.minecraft" …` | >0 | 6 |
| `grep -cE "Files\.write\|Files\.delete\|createDirectories\|reload\(" …` | 0 | 0 |
| `git status --porcelain \| wc -l` | 3 | 3 |

挂载行插在 `.then(DatapackDriftCommand.node())` 之后（`RedtaleCommand.java:144`），未动已有行与 import 区。

### 2.3 验收 ③ 真机

```
Done (2.572s)   25567 + 25577 LISTEN（起服 → RCON stop → 两端口释放）

/redtale weaponattr
[redtale] 武器动作产物对账：产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0
```

**返回值（R171-a）**：`scoreboard objectives add rtwa dummy` → `execute store result score #rt rtwa run redtale weaponattr` → `#rt has 0`。

### 2.4 反事实（两启两停，每次 `reload` 后现读）

| 步 | 操作 | 输出 | 读数 |
|---|---|---|---|
| 基线 | —— | `产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0` | 0 |
| A（`missing` 侧） | live 新建 `items/zz_probe.json5`（`base: "sword"` + `weapon_attributes: "redtale_project:zz_probe"`）+ `reload` | `产物 1 · 引用 2 · 仅产物有 0 · 仅引用有 1` + `  仅引用有：zz_probe` | **1** |
| A′ | 删该文件 + `reload` | 退回 `1·1·0·0` | **0** |
| B（`orphan` 侧） | 备份后删掉 `items/t_test_sword.json5` 的 `weapon_attributes:` 行 + `reload` | `产物 1 · 引用 0 · 仅产物有 1 · 仅引用有 0` + `  仅产物有：test_sword` | **1** |
| B′ | `cp` 还原（`cmp IDENTICAL`）+ `reload` | 退回 `1·1·0·0` | **0** |

A 亮 `missing`、B 亮 `orphan` —— T-0166 只亮过 `missing`，**`orphan` 侧这是第一次被真机点亮**。

### 2.5 附验：同族命令未被同名 literal 覆盖（R172-b 的反向证）

```
/redtale datapack enchant  → [redtale] 附魔产物对账：产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0
/redtale config drift      → [redtale] 配置漂移：一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）
```

三条观测命令同轮共存、互不吞并。计分板 `rtwa` 已 `remove`。

## 3. 派单 T-0168（武器基底 ↔ `weapon_attributes` 双向覆盖）

### 3.1 缺口（数出来的，不是推测）

D15 明文「武器内容必须带 `weapon_attributes`」，但三把在役尺**没有一把**核这件事：

| 尺 | 管什么 | 漏什么 |
|---|---|---|
| `check_weapon_attr_ref.py` | **已声明**的引用 → 有没有定义文件 | 「没声明」的那批永远不在视野里 |
| `check_weapon_affix_pool.py:67` | 带 `weapon_attributes` 的武器必须命中词条池 | `if not data.get("weapon_attributes"): continue` —— **拿「有没有 `weapon_attributes`」当「是不是武器」** |
| `check_items.py:60` | `base` 是否 ∈ 14 个合法基底 | 基底 Kind ↔ `weapon_attributes` 的一致性 |

⇒ 一把剑漏写 `weapon_attributes`，**同时躲过词条池覆盖与 D15 完整性**。这是「判定基准错位：用结果定义输入」——本轮最值钱的一条（§4 R173-a）。

### 3.2 静默链路（读源码坐实）

- 正向：`items/WeaponAttributesGenerator.java:77-104` 只遍历 `weaponAttributes()` **非空**的 content ⇒ 剑没写就不生成 datapack 条目、**零 WARN**；BetterCombat 回落内置默认动作/攻速 ⇒ 武器照常能打，**手感与 `ATTACK_SPEED` 全线失守**，而 `check_all` 全绿。
- 反向：同一段循环**不按 `base` 的 Kind 过滤** ⇒ 非武器基底（`amulet`/`ring`/护甲）写了 `weapon_attributes` 照样生成条目，攻击手感挂到饰品上，同样零告警。

### 3.3 派单前探针实测（不是估的）

用 30 行探针实现判据，在 `E:/tmp/r173fx` 副本上跑四组：

| 组 | 操作 | 读数 |
|---|---|---|
| 基线 | —— | `共 15 份物品定义 · 武器基底 6 件 · 非武器基底 9 件 · 0 条问题` |
| A | 复制 `demo_longsword` → `zz_probe`、删 `weapon_attributes:` 行 | `16 / 7 / 9 / 1` |
| B | `demo_helmet` 的 `base: "helmet"` → `"sword"` | `15 / 7 / 8 / 1` |
| C | `demo_stew`（`amulet`）加 `weapon_attributes: "bettercombat:dagger"` | **`15 / 6 / 9 / 1`** |

C 组三个汇总数字与基线**一字不差**、只有问题数 0→1 —— R164-a 判据第六次落地。

### 3.4 卡面要点

- 新尺 `tools/` 下新建 `check_weapon_base_cover.py`（≤150 行）+ `check_all` **87→88**。
- `WEAPON_BASES` 8 键来自 `items/ItemBase.java:18-25` 的 `Kind.WEAPON`（**只允许写死这一份**）。
- 「有 `weapon_attributes`」= `isinstance(wa, str) and wa.strip() != ""`（**空串算缺**，与 `check_weapon_affix_pool:67` 的 truthiness 一致）。
- `份` 含解析失败（R168-a 家族口径）；每份最多 1 条；末行 `共 <份> 份物品定义 · 武器基底 <w> 件 · 非武器基底 <nw> 件 · <p> 条问题`。
- 明确划走：`base` 合法性、引用有定义、词条池命中（三把已有尺各自负责）。

## 4. 口径 §13.176

| 编号 | 口径 |
|---|---|
| R173-a | **判据的基准必须取「输入侧的权威来源」，不能取被检查的那个字段本身**：`check_weapon_affix_pool:67` 把「有 `weapon_attributes`」当「是武器」，于是「武器基底漏写」这件事**永远不会被任何尺看见**（它既不是词条池覆盖的输入，也不是 `check_items` 的检查项）。判据基准应是 `ItemBase` 的 `Kind.WEAPON`（8 个基底 id，`ItemBase.java:18-25`）。同族前九例都是「某字段读不到」，这一例是「**某字段不在任何人的视野里**」——更隐蔽，因为每把尺单独看都自洽。 |
| R173-b | **派单前的读数要用「判据实现」跑，不能用 `grep` 数**：本卡先写 30 行探针把判据实现一遍、在副本上跑四组，才敢把 `15/6/9/0`、`16/7/9/1`、`15/7/8/1`、`15/6/9/1` 写进卡面。`grep -c "weapon_attributes"` 会把注释块里的示例 token 也算进去（R161-a 同类陷阱），且数不出「武器基底 / 非武器基底」的拆分。 |
| R173-c | **双向判据必须给两条独立的理由，不能合成一句**：正向「武器基底必须有」来自 **D15 明文**（决策面）；反向「非武器基底不应有」来自 **生成器无 Kind 门**（`WeaponAttributesGenerator:77-104`，代码事实）。合成一句会让实现者以为两者同源，日后 Aki 若放开「饰品也能带武器动作」，改的只是其中一条。卡面因此把两条文案分开写死。 |

## 5. 环境与收尾

| 项 | 值 |
|---|---|
| 构建 | 1 次（取锁 → 删锁），EXIT=0（UP-TO-DATE 6s），jar 743309 B |
| 测试服 | **1 启 1 停**（java 直调 `@libraries/…/win_args.txt` → RCON `stop`），`Done (2.572s)`，25567+25577 已释放 |
| 正式服 | **未触碰**（25565+25575 为 Aki 的 PID 46640，仅 `netstat` 观测） |
| live jar | 备份 `/tmp/redtale_r172.bak.jar`（737745 B） |
| live 配置 | `items/zz_probe.json5` 已删；`t_test_sword.json5` 已 `cp` 还原 + `cmp IDENTICAL` |
| 计分板 | `rtwa` 已 `remove` |
| 夹具 | `E:/tmp/r173fx`、`fx`/`fx2`/`fx3`、`probe173.py`、`rcon.py` 已清 |
| 构建锁 | 已删，`.queue/` 空 |

## 6. 门禁

`check_all` **87/87 红 0**、`check_tasks` **168 张卡 · 在制品 1 · 0 问题**、`check_commands` 0、`check_contracts` **146 条 · 0 问题**、`check_docs` **188 份/695 引用 · 0 问题**、`check_rounds` / `check_ownership` / `check_checkall` 各 0。
