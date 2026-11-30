# R150 · 2026-11-30 20:5x~21:1x · 验 T-0144（物品技能绑定 4→6）+ 推翻 R149-b（右键第 4 层六把武器全验）+ 派 T-0145（刷怪 1→3）

## 1. 卡板

| 卡 | 结果 | 读数 |
|---|---|---|
| T-0144 | **[DONE] → [VERIFIED]**（3/3 + 真机 + 第 4 层，S8 零偏差） | `reload` 仍 **81 份**（零新文件）、两件 `技能 1 · rev 2`、tooltip 打 `技能 1：…`、`skill use` **2/2 全过** |
| T-0145 | **[OPEN] 新派**（在制品 1/3） | `spawn_rules` **1→3 条** + `ConfigStore` **+4 行**：`stray`→`frost_archer`、`witch`→`ash_caster` |

## 2. T-0144 验收证据

### 2.1 静态（三条全绿）

| 命令 | 读数 |
|---|---|
| `check_items.py` | 共 31 个文件 · 0 条问题 |
| `check_ability_refs.py -v` | 已检查 15 份物品 · 12 条技能 id · **6 条 abilities 引用** · 0 条问题 |
| `check_numeric.py` | 共 4 个文件 · 0 条问题 |
| `check_name_coercions.py` | 共 1 份名称静默改写口径对账表 · 0 条问题 |
| `check_defaults.py` | 清单 77 条 · 磁盘 77 个 · 问题 0 条 |
| `check_all.py` | 共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0（EXIT=0） |

形态：`git status` 恰 **3 条**（2 ` M` items + 卡板 ` M`）；两份 numstat 各 `4	1`；`rev: 2,` / `abilities:` 各 1；禁词 0；`grep -c $'\r'` 各 0。
逐字：`git diff` 两份只含 `rev` 行 + 插入 3 行（空行 / 注释 / `abilities`），注释含全角 `（` `）` `·` `：` 逐字一致。

### 2.2 live 同步（R149-d 生效）

两份都是**改已有文件**。先 `diff live vs 源`：恰差卡面那两处，零额外漂移 ⇒ 才允许整文件覆盖。

```
8c8
<   rev: 1,
---
>   rev: 2,
15a16,18
> (空行) / 注释 / abilities: ["redtale_project:frost_lance"],   # warhammer 为 grave_bind
```

`.r150.bak` 备份 → `write_bytes(txt.replace(b"\r\n", b"\n"))` 写入 → 复 diff 两份 **IDENTICAL**。

### 2.3 真机

| 项 | 读数 |
|---|---|
| 构建 | EXIT=0（取锁→构建→删锁 7s），jar **712133 B**（R149 = 711912） |
| 启动 | `Done (2.504s)`，25567/25577 LISTEN |
| `reload` | **仍 81 份**（本卡零新文件 —— 份数不变是正确判据，R149-c） |
| `redtale items` | `demo_spear`/`demo_warhammer` 均 `技能 1 · rev 2` |
| `redtale tooltip` | `技能 1：redtale_project:frost_lance` / `…:grave_bind` |
| `redtale validate` | 18 件内容 / 2 池 / 12 定义 / 2 套装 / 技能 12 条 / **0 条问题** |
| 日志 | RedtaleProject WARN/ERROR **0**（4 条 ERROR 全是第三方 `RecipeManager`） |
| 停服 | `stop` 后 25565/25567/25575/25577 无 LISTEN；**正式服全程未触碰** |

## 3. 本轮最重要：R149-b 被推翻，第 4 层（真右键 + 冷却门）已验

`/redtale skill use "<内容id>"` 是 **R30（M5-B）就落地**的 K7 探针：FakePlayer 持**真实内容物品**，走 `ItemStack#use` 完整链路。关键事实：NeoForge 的 `FakePlayer` **extends `ServerPlayer`**，所以 `ContentItem#use` 首行那道 `instanceof ServerPlayer` 门**照样通过** —— R148-b / R149-b 的「无玩家只能证装载三层」是错的。

六把武器 6/6，四组读数全对：

| 武器 | 技能 | A 组（首次右键） | B 组（立刻再按） | C 组（`gem_ruby`） |
|---|---|---|---|---|
| `demo_longsword` | `gale_slash` | CONSUME · 掉血 6 · 冷却 120t（定义 120） | FAIL · 0 | PASS · 冷却 0 |
| `demo_dagger` | `blink_step` | CONSUME · 掉血 5 · 80t（80） | FAIL · 0 | PASS · 0 |
| `demo_battlestaff` | `shard_volley` | CONSUME · 掉血 7 · 60t（60） | FAIL · 0 | PASS · 0 |
| `demo_greataxe` | `ram_charge` | CONSUME · 掉血 6 · 120t（120） | FAIL · 0 | PASS · 0 |
| `demo_spear` | `frost_lance` | CONSUME · 掉血 9 · 80t（80） | FAIL · 0 | PASS · 0 |
| `demo_warhammer` | `grave_bind` | CONSUME · 掉血 5 · 240t（240） | FAIL · 0 | PASS · 0 |

`demo_spear` 另跑 D 组 `cooldown_reduction +0.5` → 剩余 **40t**（80 的 50%）。

⇒ **M5 出口「右键释放技能」四层（解析 → 组件 → 右键分支 → 冷却门 + 减免）全部有真机证据**，`C95` 判为重复、池内收口。

## 4. 派 T-0145（刷怪替换 1→3）

缺口靠数：`ls spawn_rules/` = **1 份**（`zombie`/`husk` → `ember_guard`）⇒ 8 只模板怪里 **7 只永远不会自然出现**（只能 `mob spawn`）。

本卡补 2 条，`match` 各选原版自然刷怪的、且**不在**已有规则 `match` 里的实体（R150-c）：

- `minecraft:stray` → `frost_archer`（ranged 原型 / `debuff` 减速），`chance 0.35`、`priority 90`、条件 `world + light≤7 + night + outside`（贴着原版流浪者生成条件写）。
- `minecraft:witch` → `ash_caster`（caster 原型），`chance 0.5`、`priority 90`、条件只 `world + light≤7`（女巫原版也能在地下生成，加 `time` 会变成只在夜里生效的死规则）。

`ConfigStore` **+4 行**（2 注释 + 2 清单条目）。派前副本预验（`build/spawnprev/`，已删）：

| 命令 | 读数 |
|---|---|
| `check_spawn_conditions.py --rules build/spawnprev/defaults/spawn_rules -v` | **3 份规则 · 7 个条件维度 · 0 条问题** |
| `check_spawn.py` | 共 1 个文件 · 0 条问题 |
| `check_mobs.py` | 共 15 个文件 · 0 条问题 |
| `clean_json5` 解析两份 | `mob` = `frost_archer` / `ash_caster` |
| `wc -l` | **18** / **16** 行 |

## 5. 池变动

- **C95 收口**（判为重复，不派）：`skill use` 即 C95 想要的东西，R30 已有。
- **C94 判为受阻**：带 `abilities` 的 items 已 6 件，**可挂技能的武器用尽**；`demo_robe`（白板化边界）与 `t_*_sword`（夹具）不许动。继续派只有「C96 护甲可当法器」或「新增武器内容」，均待 Aki。
- **C97 新开**：8 只模板怪里 5 只仍无自然刷怪入口（`stone_footman` / `bone_summoner` / `iron_horn_charger` / `gale_harrier` / `gloom_moth`），第二条已派 T-0145。

## 6. 口径（§13.153）

| 编号 | 口径 |
|---|---|
| R150-a | 判「无验面」之前先翻命令树，且要翻**历史轮次**：`skill use` 是 R30 的产物，两轮按错误推断挂了 D-02。规则 = 任何「只能等玩家」结论都先 `grep -n 'literal("' core/command/*.java` 与 `grep -rn FakePlayer`。 |
| R150-b | M5 右键口径固定为 `skill use` 四组读数（A/B/C/D）；`skill probe` 只算引擎面，两者不可互替。 |
| R150-c | 新增刷怪规则 `match` 不得与已有规则重叠，否则两条 `priority` 抢同一只原版怪、现象是「一半概率不换」且 `spawn list` 全绿。派卡前先求 `grep -h "match:"` 并集。 |
| R150-d | 卡面里的行数 / 解析命令必须先在本机跑一遍：本轮首版写 16/15 行（真值 18/16）、验收写 `import json5`（本机没装）。数字只能来自 `wc -l` 或脚本末行原文。 |

## 7. 环境

构建 1 次（锁取删 7s）；测试服 **2 启 2 停**（首启因缺 `user_jvm_args.txt` 秒退 → 按 `run-test.bat` 参数重启成功）；**正式服未触碰**（25565/25575 全程无 LISTEN）；live 侧 items 留 `.r150.bak`、旧 jar `.r149.bak`；夹具 `build/spawnprev/` 已删；探针木桩由 `finally discard` 自清，`@e[type=cow]`/`@e[type=arrow]` 复查为 0；四端口无 LISTEN。
