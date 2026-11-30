# R149 · 2026-11-30 14:4x~15:0x · 验 T-0143（物品技能绑定 1→4，`abilities` 装载层首证）+ 派 T-0144（4→6）

## 1. 卡板

| 卡 | 结果 | 读数 |
|---|---|---|
| T-0143 | **[DONE] → [VERIFIED]**（3/3 + 真机，S8 零偏差） | `reload` 仍 **81 份**（零新文件）、`redtale items` 四把武器全带 `技能 1`、tooltip 三份各打 `技能 1：…`、三把 `rev 2` |
| T-0144 | **[OPEN] 新派**（在制品 1/3） | `abilities` **4→6**：`demo_spear`→`frost_lance`、`demo_warhammer`→`grave_bind`；`ConfigStore` 零改动；`demo_robe` 明确不碰 |

## 2. T-0143 验收证据

### 2.1 静态（三条全绿）

| 命令 | 读数 |
|---|---|
| `check_items.py` | 共 31 个文件 · 0 条问题 |
| `check_ability_refs.py -v` | 已检查 15 份物品 · 12 条技能 id · **4 条 abilities 引用** · 0 条问题 |
| `check_numeric.py` | 共 4 个文件 · 0 条问题 |
| `check_name_coercions.py` | 共 1 份名称静默改写口径对账表 · 0 条问题 |
| `check_defaults.py` | 清单 77 条 · 磁盘 77 个 · 问题 0 条 |
| `check_all.py` | 共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0（EXIT=0） |

形态：`git status` 恰 **4 条**（3 ` M` items + 卡板 ` M`）；三份 numstat 各 `4	1`；`rev: 2,` / `abilities:` 各 1；禁词 0。逐字：`git diff` 三份只含 `rev` 行 + 插入 3 行，注释含全角 `（` `）` `·` `：` 逐字一致。

### 2.2 live 同步（R144-a 第三次生效）

三份都是**改已有文件**。先 `diff live vs 源`：三份均**恰差卡面那两处**，无其它漂移 ⇒ 才允许整文件覆盖。

```
=== demo_dagger ===
8c8
<   rev: 1,
---
>   rev: 2,
15a16,18
> (空行) / 注释 / abilities: ["redtale_project:blink_step"],
```

`.r149.bak` 备份 → `write_bytes(txt.replace("\r\n","\n"))` 写入 → 复 diff 三份 **IDENTICAL**。

### 2.3 真机（构建 + 测试服 1 启 1 停）

- 构建 EXIT=0（锁取删，20s），jar **711912 B**（R148 为 711570）；`unzip -p … demo_dagger.json5` → `rev: 2,` + `abilities: ["redtale_project:blink_step"]`。
- 测试服：`Done` 后 25567/25577 LISTEN（PID 47320），25565/25575 全程无监听。
- `redtale reload` → **81 份**（R148 为 81）。**份数不变是本卡的通过项**：只改内容字段、无新文件。
- `redtale items`（**注意：不是 `item list`，见 §3.1**）：

```
demo_battlestaff · staff · 3 条属性 · 耐久 900 · bettercombat:staff · 孔位 1 · 技能 1 · rev 2
demo_dagger      · dagger · 4 条属性 · 耐久 700 · bettercombat:dagger · 孔位 1 · 技能 1 · rev 2
demo_greataxe    · axe · 3 条属性 · 耐久 1500 · bettercombat:axe · 孔位 2 · 技能 1 · rev 2
demo_longsword   · sword · 4 条属性 · 耐久 1200 · bettercombat:claymore · 孔位 2 · 套装 emberforged · 技能 1 · rev 3
```

- `redtale tooltip` 三份（伤害 / 攻速 / 词条行零变化，只多一行技能）：

| 内容 | 新增行 | 攻速行（无回归） |
|---|---|---|
| `demo_dagger` | `技能 1：redtale_project:blink_step` | `攻速 8.333 tick · 2.4 次/秒` |
| `demo_battlestaff` | `技能 1：redtale_project:shard_volley` | `攻速 16.667 tick · 1.2 次/秒` |
| `demo_greataxe` | `技能 1：redtale_project:ram_charge` | `攻速 23.529 tick · 0.85 次/秒` |

- `redtale validate` → `校验：18 件内容 / 2 个词条池 / 12 条词条定义 / 2 个套装 · 技能 12 条 · 问题 0 条`。
- 日志：RedtaleProject WARN/ERROR **0**；4 条 ERROR 全为第三方 `RecipeManager`（simplyswords ×2 / brewinandchewin / `minecraft:red_dye`）。
- `stop` 后四端口（25565/25567/25575/25577）**无 LISTEN**。

## 3. 本轮真发现

### 3.1 `R149-a` `/redtale item list` 根本不存在

验收第一步直接撞 `Incorrect argument for command … tale item list<--[HERE]`。查 `RedtaleCommand.register`：

```java
.then(Commands.literal("items").executes(RedtaleCommand::items))          // 列表真名
.then(Commands.literal("item")
        .then(Commands.literal("scan")…)                                   // 只有 scan/upgrade/sweep
        .then(Commands.literal("upgrade")…)
        .then(Commands.literal("sweep")…))
```

⇒ 命令名一律现查注册表。误报文案与真正的「内容坏了」长得一样，先查命令树再怀疑内容。

### 3.2 `R149-b` 无玩家时 `abilities` 只到「装载三层」

| 层 | 证据 | 本轮 |
|---|---|---|
| ① 解析装载 | `redtale items` 的 `技能 N` 列 | ✅ 4 件各 `技能 1` |
| ② 展示 | `redtale tooltip` 的 `技能 1：<id>` 行 | ✅ 三条 id 逐字对上 |
| ③ 定义生效 | `rev 2`（D33 定义型字段） | ✅ 三把 rev 2、longsword rev 3 零回归 |
| ④ **真右键 + 冷却门** | 需 `ServerPlayer` | ❌ 挂 **D-02** |

`ContentItem.use` 首行 `if (!(player instanceof ServerPlayer)) return pass`；`skill probe` 走 FakePlayer 直调 `SkillEngine.cast`，**绕开** `useAbility` 与冷却门 ⇒ 第 ④ 层无路可验。可选解记 **池 C95**：`/redtale ability probe <内容id>`（FakePlayer 持物直调 `ItemStack#use`）。

## 4. T-0144 派单（在制品 1/3）

- 目标：`abilities` **4→6**。配对依据现查技能定义：
  - `frost_lance` = `damage 9.0 skill_magical` + `slowness 100t amp1` → **`demo_spear`**（单体法术+减速，长枪对单）
  - `grave_bind` = `damage_aoe radius 4.0` + `stun 60t` → **`demo_warhammer`**（群体缚地，重击手感）
- 两份现查**均无 `use` / `repair` 段** ⇒ 右键必落技能分支（R148-c 的优先级不构成风险）。
- 明确**不碰 `demo_robe`**（白板化边界验收件）与四件已 VERIFIED 武器。
- 派前副本预验（`build/abil2_s7/`，已删）：`check_items --dir` **31/0**、`check_ability_refs --dir -v` **15 份 · 12 id · 6 条 abilities 引用**/0、`check_numeric --dir` 4/0。
- 剩 5 条（`arc_bolt` / `blood_mend` / `ember_burst` / `ember_ward` / `void_grasp`）留池 **C94**；新开 **C95**（右键无真验面）、**C96**（护甲能否当法器，等 Aki）。

## 5. 环境与门禁

- `check_all` 75/75 红 0、`check_tasks` **144 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_rounds` 0、`check_checkall` 0。
- 构建 1 次（锁取删 20s）；测试服 **1 启 1 停**；**正式服未触碰**（25565/25575 无监听）；live 侧 items 三份留 `.r149.bak`；预验夹具已删；无构建锁残留。
