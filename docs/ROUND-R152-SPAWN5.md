# R152 · 2026-12-01 09:2x~09:4x · 验 T-0146（刷怪 3→5，五条规则全可达）+ 结掉 CREATURE 类别欠账（字节码取证）+ 派 T-0147（掉落 6→7）

## 1. 卡板

| 卡 | 结果 | 读数 |
|---|---|---|
| T-0146 | **[DONE] → [VERIFIED]**（3/3 + 真机，S8 零偏差） | `reload` **83→85 份**、`spawn list` **5 条 · 引用怪物 5 只**、probe 五条规则各出三态 |
| T-0147 | **[OPEN] 新派**（在制品 1/3） | `drops/` **6→7 张**（`ash_caster`）+ 接线 1 行 + `ConfigStore` 1 行 |

## 2. T-0146 验收证据

### 2.1 静态（三条全绿）

| 命令 | 读数 |
|---|---|
| `check_spawn_conditions.py` | 共 **5 份**刷怪规则条件表 · 0 条问题（`-v`：5 份 / 7 维）EXIT=0 |
| `check_spawn.py` | 共 1 个文件 · 0 条问题 |
| `check_defaults.py` | 清单 **81** 条 · 磁盘 **81** 个 · 问题 0 条 |
| `check_mobs.py` | 共 **19** 个文件 · 0 条问题 |
| `check_all.py` | 共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0（EXIT=0） |

形态：`git status --porcelain` 恰 **4 条**（2 `??` spawn_rules + ` M` ConfigStore + ` M` TASKS）；`git diff --numstat ConfigStore.java` = **`4	0`**；`wc -l` 两份新文件 **18 / 16**；`grep -c 'id: "redtale_project:overworld_'` 各 **1**；五条 `match` 零重叠（`goat` / `zombie+husk` / `skeleton` / `stray` / `witch`）；禁词 **0**；`grep -c $'\r'` 各 **0**（全 LF）。

逐字：两份新文件与卡面代码块逐字一致（含全角 `（` `）` `·` 与 `<=7`）；`ConfigStore` 插入位置正确（紧跟 `overworld_witch_caster.json5` 行）；`clean_json5` 解出 `bone_summoner` / `iron_horn_charger`，`action` / `priority` / `per_chunk_cap` / `conditions` 与卡面逐字相同。

### 2.2 真机（构建 + 测试服 1 启 1 停）

| 步骤 | 读数 |
|---|---|
| 构建 | EXIT=0，11s，jar **714714 B**（R151 = 713399） |
| `unzip -l` | `redtale/defaults/spawn_rules/` **5 份**（583 / 652 / 594 / 544 / 552 B） |
| 启动 | `Done (2.262s)` |
| `redtale reload` | **85 份配置文件**（83→85，两份新规则由 `ensureDefaults` 补种）+ `5 条刷怪规则` |
| `redtale spawn list` | **5 条 · 引用怪物 5 只 · 每区块限量 5 条**：`night_elite` 0.25/100、`stray_archer` 0.35/90、`witch_caster` 0.50/90、**`goat_charger` 0.40/80**、**`skeleton_summoner` 0.30/80** |
| 日志 | RedtaleProject 前缀 WARN/ERROR **0** 条（启动期第三方 `RecipeManager` 报错属既有噪声，与本模组无关） |
| 停服 | `stop` → `All dimensions are saved` → `RCON Listener stopped`；25567/25577 无 LISTEN（只剩客户端 TIME_WAIT） |

**probe 读数（R151-c 三态口径 + R151-d 逼出可达）**：

| 实体 | 坐标 / 时间 | 本卡两条规则读数 |
|---|---|---|
| `minecraft:skeleton` | `0 100 0` @ midnight | **`skeleton_summoner`：可达 · 概率 0.30 · 区块现存 0** |
| `minecraft:goat` | `0 64 0` @ day | `goat_charger`：**条件不满足**（y 太低，亮度门不过） |
| `minecraft:goat` | `0 100 0` @ day | **`goat_charger`：可达 · 概率 0.40 · 区块现存 0** |
| `minecraft:cow` | `0 100 0` @ day | 五条全 **match 不符**（反面对照） |
| `minecraft:zombie` | `0 100 0` @ midnight | `night_elite`：**可达 0.25**（回归零漂移）；`skeleton_summoner`：match 不符 |
| `minecraft:stray` | `0 100 0` @ midnight | `stray_archer`：**可达 0.35**（回归零漂移） |
| `minecraft:witch` | `0 100 0` @ day | `witch_caster`：**条件不满足**（该规则 `light.max 7`，白天露天必不过，见 R152-b） |
| `minecraft:witch` | `0 20 0` @ day | `witch_caster`：**可达 0.50**（换暗坐标后恢复，回归零漂移） |

⇒ 五条规则里四条各自拿到「目标可达」，第五条（`night_elite`）用 `zombie` 回归补上；`match` 双向证据齐（目标可达 + `cow` 全不符）。

### 2.3 CREATURE 类别欠账已结（R151 留的那条）

R151 记的欠账是「`goat` 属 CREATURE 类别，`MobSpawnEvent.PositionCheck` 是否也覆盖动物生成未验，不覆盖则 goat 规则是死配置」。本轮从 `neoforge-21.1.257-server.jar`（打补丁的原版类）直接取证，**不需要真扔一只山羊**：

```
NaturalSpawner.spawnCategoryForPosition(MobCategory, ServerLevel, ChunkAccess, BlockPos, ...)
  └─ offset 402: invokestatic NaturalSpawner.isValidPositionForMob(ServerLevel, Mob, D)Z
       └─ offset 44: invokestatic EventHooks.checkSpawnPosition(Mob, ServerLevelAccessor, MobSpawnType)Z
            └─ MobSpawnEvent.PositionCheck（SpawnReplacer.java:148 挂的就是它）
```

- `spawnCategoryForPosition` 的首参是 `MobCategory`，**类别无关**；`SPAWNING_CATEGORIES`（`<clinit>`）只把 `MISC` 滤掉，`CREATURE` 在其中 ⇒ 山羊的自然生成走同一条钩子。
- `javap` 命令：`javap -p -c -classpath . net.minecraft.world.level.NaturalSpawner`，`EventHooks.checkSpawnPosition` 出现在 `isValidPositionForMob` 的 `offset 44`（`/tmp/nsinspect/` 内解包取证，夹具已删）。
- **结论：goat 规则不是死配置**，欠账关闭。仍保留 D-02（无玩家靠近不跑 `NaturalSpawner`，自然刷怪真命中只能等真机）。

## 3. 真发现

### 3.1 老规则回归必须按该规则的亮度门挑坐标（R152-b）

回归 `witch_caster`（`light.max 7`）时先在 `0 100 0` @ day 探，读 `条件不满足`——差点写成「回归失败」。这是**规则自己的门在真算**，不是漂移：换 `0 20 0`（暗）立刻 `可达 0.50`。

口径：**回归老规则不是「同一坐标跑一遍」，而是「按该规则的条件门挑一个能过的坐标」**；反过来，新规则也要在「能过」和「不能过」两种坐标各读一次（本轮 `goat` 的 `0 64 0` 不过 / `0 100 0` 可达），否则区分不了「规则生效」与「规则恒真」。

### 3.2 缺口是靠「全量数」数出来的，不是靠上一轮的记忆

C88 → C89 两轮补掉落，取的是「melee / ranged / summoner + charger / flyer 各一」，**默认「8 只 = ember_guard + 5 + gloom_moth(留空)」**，把 `caster` 原型漏在外面。R152 用 `grep -l "drops:" mobs/*.json5 | wc -l` 数出 **6**，再逐只点名才看见 `ash_caster`。

口径：**「剩几只」这类结论只认全量 `grep`/`ls` 的点名结果**，不认「上一轮我按原型取样所以应该齐了」。这与 R151-a（份数以 `-v` 为准）、R150（获技路径要连数一起数）同源。

## 4. 派单 T-0147（掉落 6→7）

| 文件 | 内容 |
|---|---|
| `drops/ash_caster.json5` | 新建 12 行：`id: "ash_caster"` / `xp: 8` / 3 条掉落（`blaze_powder` 0.5、`coal` 0.7、`gem_ruby` 0.1） |
| `mobs/ash_caster.json5` | `skills` 收尾后 +1 行 `drops: "ash_caster",` |
| `ConfigStore.java` | `"drops/gale_harrier.json5",` 后 +1 行 `"drops/ash_caster.json5",` |

- 取样依据：`xp` 现役区间 5~12，本表取 8 = 该怪 `level: 8`；宝石内容 id 现查只有 `gem_ruby` / `gem_sapphire`，火系取 ruby。
- **派前副本预验**（`build/r152/`，验完已删）：`check_drop_rolls --dir` **7 份 · 0 问题**、`check_drop_values --dir` **7 份 · 0 问题**、`check_mobs --dir` **20 个文件 · 0 问题**、`check_mob_levels --dir` 0；新文件 `wc -l` **12**、`clean_json5` 解出 `ash_caster 8 3`。
- 剩 3 只无自然刷怪入口（C98）与剩 5 条技能无宿主（C94）**仍在等 Aki**，本轮不派。

## 5. 环境

- 构建 **1 次**（锁取删：取 `s7-r152-0929` → 构建 11s → 删锁）；测试服 **1 启 1 停**；`time` 已还原 `day`（`1000`）；probe 全程 dry-run，未生成实体。
- **正式服未触碰**（25565/25575 全程无 LISTEN）；live jar 留 `redtale_project-0.1.0.jar.r151.bak`。
- 夹具 `build/r152/` 已删；`/tmp/nsinspect/`（字节码取证解包）已删；`/e/tmp/ash_caster_check.json5` 已删。
- 门禁全 0：`check_all` 75/75、`check_tasks` **147 卡 · 在制品 1**、`check_contracts`、`check_docs`、`check_rounds`、`check_ownership`、`check_checkall`。

## 6. 下轮

验 T-0147：静态三验收 → 构建 → `reload` **85→86 份** → `redtale drop list` **7 张且全部被引用** → 打死一只 `ash_caster` 看真产出（`spawn mob ash_caster` + `damage`，判据照 R144）。M7 真机等 Aki 桌面；Q-021~Q-026 等 Aki；C94 / C98 等 Aki 拍板。
