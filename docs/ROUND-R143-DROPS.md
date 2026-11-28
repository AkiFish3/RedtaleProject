# R143 · 验 T-0137（附魔 2→5）+ 修两把掉落尺计数 + 派 T-0138（掉落内容 1→4）

> 2026-11-29 01:2x~01:4x · S7 · 里程碑 M4（附魔接口）收口推进 / M6（掉落内容）续补

## 1. 结论

1. **T-0137 → VERIFIED（3/3）**：附魔内容 2→5，`effects` 组件面 **1 种 → 4 种**（`minecraft:damage` / `scripted` / `attributes` / `knockback` / `post_attack`+`ignite`）。D32 硬指标的数据点 2→5。
2. **两条真发现**：① 附魔是**启动期 baked registry**，`reload` 落盘但本会话不可用（R143-b）；② 无玩家时区块不 entity-tick，装备类附魔行为**在测试服上不可验**，且必须先用原版附魔做对照才敢说「我们的不生效」（R143-a）。
3. **对账网第 61 例**：`check_drop_rolls.py` / `check_drop_values.py` 的「共 1 份」是字面量，多表时读数骗人。已改为 `len(rows)`。
4. **派 T-0138**：8 只默认怪只有 1 张掉落表，补 3 只（`melee` / `ranged` / `summoner` 各一）。

## 2. T-0137 验收（三条全离线 + 真机）

### 2.1 静态

| 验收 | 命令 | 结果 |
|---|---|---|
| 对账 | `check_enchants` | `共 5 个文件 · 没有发现问题 ✓` EXIT=0 |
| | `check_enchant_exclusive` | `共 5 份附魔互斥引用表 · 0 条问题` |
| | `check_enchant_args_sync` / `cost_forms` / `slot_forms` / `definition_ints` | 各 `0 条问题` |
| | `check_lang` / `check_lang_dupes` / `check_gen_prefix` | `0 条问题` ×3 |
| | `check_numeric` | `共 4 个文件 · 0 条问题` |
| | `check_defaults` | `清单 64 条 · 磁盘 64 个 · 问题 0 条` |
| | `check_all` | `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0 |
| 形态 | `git status --porcelain` | 恰 8 条：3 `??`（三份附魔）+ `ConfigStore` + 2 lang + 卡板 |
| | `git diff --numstat …ConfigStore.java` | `3	0` |
| 逐字 | `diff` 卡面代码块 vs 文件 | 三份 **零差异**（24 / 23 / 29 行） |

卡面写「每份 23 行」，实际 24 / 23 / 29 —— S8 在进度行里指出并给了逐份行数，**文案漂移不算打回**（本轮的错在 S7 的卡面，认账）。

### 2.2 真机（构建 + 测试服 2 启 2 停）

- 构建 EXIT=0，jar **704959 B**（R142 是 702963，+1996 B 全来自三份 JSON5）。
- 第 1 次启动 `Done (2.362s)`：`reload` **65 → 68 份**、`validate` `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`、`enchant list` **6 条**。
- `enchant list` 的 6 条 = 5 条内容 + `redtale_project:frost_edge`（R24 V11 演练落盘残留，R26 起即有口径，**非本轮缺陷**）。

## 3. 真发现 ①：附魔注册表在启动期固化（R143-b）

同一会话内：

```
item replace entity @e[tag=t137,limit=1] armor.chest with \
  minecraft:diamond_chestplate[enchantments={levels:{"redtale_project:titan_grip":2}}]
→ Malformed 'minecraft:enchantments' component:
  'Failed to get element redtale_project:titan_grip …'
```

同时 `minecraft:protection`（原版）同语法 **成功** → 证伪「组件语法写错」。

而 `world/datapacks/redtale_project/data/redtale_project/enchantment/titan_grip.json` 在 `01:23` 已由 reload 写出。⇒ **datapack registry 在 server start 之前 baked**，本会话新写的附魔进不了注册表。第 2 次启动后同一命令解析正常。

**对 D32 的影响**：「写 JSON5 → reload → 生效」对附魔**必须多一步重启**。R24 V11 演练记过这条边界（R21-c），本轮是首次在**验收链**上被撞到 —— 之前几轮验的都是「已启动前就在盘上的老附魔」。

## 4. 真发现 ②：无玩家服上装备类附魔行为不可验（R143-a）

第 2 次启动后（注册表里已有 `titan_grip`）：

| 探针 | 期望 | 实测 |
|---|---|---|
| `titan_grip II` 胸甲 → `generic.max_health` | 24.0 | **20.0** |
| 原版 `respiration III` 头盔 → `generic.oxygen_bonus` | 1.0+ | **0.0** |
| 尸壳 `Brain` | 有 `memories` | **`{memories: {}}`** |

原版对照同样 0.0 ⇒ 不是我们的附魔失效，而是**无玩家时区块不 entity-tick**：`detectEquipmentUpdates` 不跑（属性不刷）、AI 不攻击（`post_attack` 的点燃也测不出，僵尸/尸壳站在村民旁边 25s 零伤害）。

**记欠账 D-02**：`attributes` / `knockback` / `post_attack` 三组件的**运行期行为**未验；销账条件 = 有玩家在线（`rt-test` 进服或 Aki 授权一人进服）。**离线侧能证的只到「注册表可见 + datapack 序列化逐字」**。

## 5. 对账网第 61 例：份额写死（R143-c）

副本实测（4 张掉落表）：

```
check_drop_rolls.py --dir build/drops7/defaults/drops
→ 已检查 4 张掉落表 · 11 处 rolls 引用 · 边界 [1,16]
→ 共 1 份掉落掷骰次数口径对账表 · 0 条问题      ← 字面量，骗人
```

`check_drop_rolls.py:160` / `check_drop_values.py:151` 把「共 1 份」写死。改为 `len(rows)` 后：副本 **4 份**、真实 **1 份**、`--dir NO_SUCH` 仍 1 条问题且不抛栈。

同族第三例（R137-c 起）：**凡输出带「共 N 份」的尺，读数前先看它是不是 len**。

## 6. 派 T-0138（掉落内容 1→4）

**缺口是数出来的**：

```
ls drops/                      → 1 份（ember_guard）
grep -n "drops" mobs/*.json5   → 只有 ember_guard:13 接线
```

8 只默认怪里 7 只无掉落。`gloom_moth` 属 C71 卡面明确「drops 留空」的氛围样本，**不算缺口**；剩 5 只缺口，本卡先补 3 只（三原型各一）：

| 怪 | 原型 | 掉落表要点 |
|---|---|---|
| `stone_footman` | melee | xp 5；腐肉 1-2 @0.6；铁粒 1-2 @0.25 |
| `frost_archer` | ranged | xp 7；骨头 1-2 @0.5；箭 1-4 @0.7；`gem_sapphire` @0.08 |
| `bone_summoner` | summoner | xp 10；骨头 2-4 @0.9；腐肉 1-2 @0.4；`gem_ruby` @0.08 |

派前整份副本预验（`build/drops7/`，已删）：`check_mobs` **13 文件/0**、`check_drop_rolls -v` **4 表 · 11 rolls**/0、`check_drop_values -v` **4 表 · 11 min · 11 max**/0、`check_items` **31/0**。

**两条候选证伪**：① 「宝石线零内容」是误判 —— 宝石是 `items/gem_ruby.json5` / `gem_sapphire.json5`（`gem` 段由 `Socketer` 消费），`gems/` 目录本就不存在；② T-0142 已收的形态洞不重开。

## 7. 环境与边界

| 项 | 状态 |
|---|---|
| 构建 | 1 次（锁取删 25s），EXIT=0 |
| 测试服 | 2 启 2 停，均 `stop` 优雅停服，25567/25577 无 LISTEN |
| 正式服 `E:/server` | **未触碰**（25565 全程无监听，仍等 Aki 手动 `run.bat`） |
| 夹具 | `build/drops7/`、`build/t137v/` 已删 |
| 测试实体 | `t137*` 全部 `kill`；`time set midnight` 仅改世界时间 |
| 构建锁 | 无残留 |

## 8. 下一轮

1. 验 T-0138（`reload` 68→71、`drop list` 1→4）。
2. D-02 欠账等玩家；M7 真机进服仍是 GUI 不可自动化（R132/R136）。
3. 掉落第二张卡（`iron_horn_charger` / `gale_harrier`）等 T-0138 合流。
