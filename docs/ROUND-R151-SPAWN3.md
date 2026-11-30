# R151 · 2026-12-01 03:0x~03:2x · 验 T-0145（刷怪 1→3，三条规则全可达）+ 修刷怪条件尺硬编码「共 1 份」（第 62 例）+ 派 T-0146（刷怪 3→5）

## 1. 卡板

| 卡 | 结果 | 读数 |
|---|---|---|
| T-0145 | **[DONE] → [VERIFIED]**（3/3 + 真机，S8 零偏差） | `reload` **81→83 份**、`spawn list` **3 条**、`spawn check` 引用完整、probe 三条规则各出三态 |
| T-0146 | **[OPEN] 新派**（在制品 1/3） | `spawn_rules` **3→5 条** + `ConfigStore` **+4 行**：`skeleton`→`bone_summoner`、`goat`→`iron_horn_charger` |

## 2. T-0145 验收证据

### 2.1 静态（三条全绿）

| 命令 | 读数 |
|---|---|
| `check_spawn_conditions.py -v` | 已检查 **3 份规则 · 7 个条件维度** · 0 条问题（EXIT=0） |
| `check_spawn.py` | 共 1 个文件 · 0 条问题 |
| `check_defaults.py` | 清单 **79** 条 · 磁盘 **79** 个 · 问题 0 条 |
| `check_mobs.py` | 共 **17** 个文件 · 0 条问题 |
| `check_all.py` | 共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0（EXIT=0） |

形态：`git status` 恰 **4 条**（2 `??` spawn_rules + ` M` ConfigStore + ` M` TASKS）；ConfigStore numstat **`4	0`**；新文件 `wc -l` **18 / 16**；`grep -c 'id: "redtale_project:overworld_'` 各 1；禁词 0；`grep -c $'\r'` 各 **0**。

逐字：两份新文件与卡面代码块逐字一致（注释含全角 `（` `）` `·`）；ConfigStore 插入 4 行位置正确（紧跟 `overworld_night_elite` 行）；`clean_json5` 解析出 `mob` = `frost_archer` / `ash_caster`。

### 2.2 真机（构建 + 测试服 1 启 1 停）

| 步骤 | 读数 |
|---|---|
| 构建 | EXIT=0，20s，jar **713399 B**（R150 = 712133） |
| `unzip -l` | `defaults/spawn_rules/` **3 份**（652 / 544 / 552 B） |
| 启动 | `Done (2.374s)`；启动行 `3 条刷怪规则 replace 3`、`83 个文件` |
| `redtale reload` | **83 份配置文件**（81→83，两份新文件由 `ensureDefaults` 补种） |
| `redtale spawn list` | **3 条 · 引用怪物 3 只 · 每区块限量 3 条**：`night_elite` 0.25/100/1、`stray_archer` 0.35/90/1、`witch_caster` 0.50/90/1 |
| `redtale spawn check` | `3 条 · 问题 0 个` · **引用完整 ✓** |
| 停服 | `stop` → `All dimensions are saved` → `RCON Listener stopped`；四端口无 LISTEN |

**probe 三态读数（R151-c）**：

| 实体 | 坐标/时间 | 三条规则读数 |
|---|---|---|
| `minecraft:stray` | `0 64 0` 白天 | `night_elite`：match 不符 · **`stray_archer`：条件不满足** · `witch_caster`：match 不符 |
| `minecraft:stray` | `0 100 0` midnight | `night_elite`：match 不符 · **`stray_archer`：可达 · 概率 0.35 · 区块现存 0** · `witch_caster`：match 不符 |
| `minecraft:stray` | `0 70 0` midnight | `stray_archer`：条件不满足（y 低，露天/亮度不过） |
| `minecraft:witch` | `0 64 0` 白天 | **`witch_caster`：可达 · 概率 0.50 · 区块现存 0**（本规则只卡 world + light） |
| `minecraft:zombie` | `0 64 0` 白天 | `night_elite`：条件不满足（回归，零漂移） |
| `minecraft:cow` | `0 64 0` | 三条全 **match 不符**（反面对照） |

⇒ 条件门是真在算（同实体两坐标两种时间四格读数），不是橡皮章；`match` 双向证据齐（目标可达 + 无关不符）。

## 3. 真发现

### 3.1 `check_spawn_conditions.py:140` 汇总行硬编码「共 1 份」（对账网第 62 例，R151-a）

首跑读数是 `共 1 份刷怪规则条件表 · 0 条问题`，而卡面判据写「3 份规则」。查源码：

```python
if args.v:
    print(f"已检查 {len(rules)} 份规则 · {len(DIMS)} 个条件维度")   # 真值
...
print(f"共 1 份刷怪规则条件表 · {len(problems)} 条问题")            # 字面量 1
```

同一份输出两个数字互相打脸。若只读汇总行，会当场把 S8 打成 BOUNCED。已改 `{len(rules)}`，复跑 `共 3 份 · 0 条问题`，`check_all` 仍 75/75。

**全仓同型扫描**：47 个脚本同时存在「已检查 N 份」与「共 1 份 X 表」。绝大多数名词是**一张聚合对账表**（`词条权重口径对账表`、`怪物技能引用表`…），「1 份」语义可辩护 ⇒ **只修自相矛盾的那一处，不批量改 47 个文案**；判据一律以 `-v` 为准（写进 R151-a）。

### 3.2 `spawn replace probe` 必须带坐标（R151-b）

按卡面/记忆写 `redtale spawn replace probe minecraft:stray` → `Unknown or incomplete command`，高亮停在实体 id 尾部，形似「命令不存在」。真签名（`SpawnCommand.java:55-57`）：

```
literal("probe") → argument("entity", ResourceLocationArgument.id())
                 → argument("pos", BlockPosArgument.blockPos())
```

补 `0 64 0` 后立刻出五态读数。同类风险：`redtale item list` 不存在（R149-a）——命令面一律现查源码。

### 3.3 probe 是 dry-run，且必须双向取证（R151-c）

probe 不生成实体（`@e[type=minecraft:stray]` 验后仍 0），只做规则求值。判「新规则生效」需要：

1. 目标实体上该规则 `可达`（stray @ midnight/露天、witch @ 白天）；
2. 无关实体上该规则 `match 不符`（`cow` 三条全不符）。

只报 `可达` 可能只是 `match` 写成 `*`（R150-c 的反面）。

## 4. 派单 T-0146（刷怪 3→5）

**缺口靠数**：验完 3 只，剩 5 只无自然入口（`stone_footman` / `bone_summoner` / `iron_horn_charger` / `gale_harrier` / `gloom_moth`）。本卡取 2 只可收口的：

| 原版怪 | → 模板怪 | 原型 | chance | priority | 条件 |
|---|---|---|---|---|---|
| `minecraft:skeleton` | `bone_summoner` | summoner | 0.3 | 80 | world / light≤7 / night / outside |
| `minecraft:goat` | `iron_horn_charger` | charger | 0.4 | 80 | world / **light≥7** / 不卡 time |

- `match` 并集现查 = `zombie`/`husk`/`stray`/`witch` ⇒ 零重叠（R150-c）。
- `goat` 是 **CREATURE 类别**，第一次走「非 MONSTER」替换路径，顺带验 `MobSpawnEvent.PositionCheck` 是否覆盖动物生成 —— 该层挂下轮真机。
- 剩 3 只转 **C98**：`stone_footman`（`zombie` 已被 priority 100 占，需先定重叠语义）、`gale_harrier`（只能接 `phantom`，命中率极低）、`gloom_moth`（`bat`，C71 明确 `drops` 留空、纯装饰）。

**派前副本预验**（`build/sr151/` + 临时补丁 ConfigStore，验完已还原）：`check_spawn_conditions --rules` **5 份 · 7 维 · 0 问题**、`check_defaults` **81·81·0**、`check_mobs` **19/0**、`check_all` 75/75、两份 `wc -l` **18/16**。

## 5. 环境

- 构建 1 次（锁取删 20s）；测试服 **1 启 1 停**；`time` 已还原 `day`；probe 未生成实体。
- **正式服未触碰**（25565/25575 全程无监听）；live jar 留 `redtale_project-0.1.0.jar.r150.bak`。
- 夹具 `build/sr151/` 已删；临时 ConfigStore 补丁已由 `/e/tmp/ConfigStore.r151.saved` 还原为 S8 交件版。
- 门禁全 0：`check_all` 75/75、`check_tasks` **146 卡 · 在制品 1**、`check_contracts` **128**、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。

## 6. 下轮

验 T-0146：构建 → `reload` **83→85** → `spawn list` **5 条** → probe 五条（`skeleton` 夜间可达 / `goat` 白天可达 / `cow` 全不符）→ **重点**：CREATURE 类别（goat）是否也走 `MobSpawnEvent.PositionCheck`，不走则 `goat` 规则是死配置。M7 真机等 Aki 桌面；Q-021~Q-026 等 Aki。
