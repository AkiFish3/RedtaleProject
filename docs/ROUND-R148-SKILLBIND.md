# R148 · 2026-11-30 08:3x~08:5x · 验 T-0142（技能 10→12，`dash` / `pull` 首次真机点亮）+ 派 T-0143（物品技能绑定 1→4）

## 1. 卡板

| 卡 | 结果 | 读数 |
|---|---|---|
| T-0142 | **[DONE] → [VERIFIED]**（3/3 + 真机，S8 零偏差） | `reload` 79→**81 份**、`skill list` 10→**12 条 · 原语 11→13 种**、两条 probe 逐字（3 effect / 掉血 5·7 / 比值 1.25·1.25）、`dash` / `pull` 日志级证据齐 |
| T-0143 | **[OPEN] 新派**（在制品 1/3） | 玩家侧获技路径现查只有 **2 条技能**，本卡把 `abilities` 绑定 **1→4**（`blink_step` / `shard_volley` / `ram_charge` 首次可右键释放）；剩 7 条转池 C94 |

## 2. T-0142 验收证据

### 2.1 静态（三条全绿）

| 命令 | 读数 |
|---|---|
| `check_skills.py` | 共 12 个文件 · 0 条问题 |
| `check_skill_args.py -v` | 已检查 12 份技能 · 2 个值域键 · 0 条 |
| `check_arg_keys.py -v` | 已检查 14 份配置 · 37 处带 args 的原语调用 · 16 个原语 · 0 条 |
| `check_numeric.py` | 共 4 个文件 · 0 条问题 |
| `check_ability_refs.py` | 共 1 份物品技能引用表 · 0 条问题 |
| `check_defaults.py` | 清单 77 条 · 磁盘 77 个 · 问题 0 条 |
| `check_all.py` | 共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0（EXIT=0） |

形态：`git status` 恰 4 条（2 `??` skills + `ConfigStore` ` M` + 卡板 ` M`）；`ConfigStore` numstat `2	0`；两份新文件各 `type: "` = 3、`mana_cost` = 0；禁词 0。

逐字：两份与卡面代码块（**剥 2 空格缩进**）零差异，**15 / 16 行**；`ConfigStore` diff 只含 +2 行、上下文 3 行不变（插在 `skills/shard_volley.json5` 之后）。

### 2.2 真机（构建 + 测试服 1 启 1 停）

- 构建 EXIT=0（锁取删，31s），jar **711570 B**（R147 为 710267，+1303 B 全来自两份 JSON5）；`unzip -l` 确认 `redtale/defaults/skills/` **12 条**。
- 测试服 `Done (2.546s)`；`stop` 后 25565 / 25567 / 25575 / 25577 **全部无 LISTEN**；**正式服全程未触碰**（25565 自始至终无监听，等 Aki 手动 `E:/server/run.bat`）。
- 启动期 `ensureDefaults` 自动补种两份新技能（`ALREADY_SELECTED` + `写盘 0 个文件`，随后 `已载入 … 12 条技能（81 份配置文件）`）→ **本卡无 live 同步步骤**（两份都是新文件）。
- `redtale reload` → `已载入 2 条脚本 + 18 件装备内容 + 12 条技能 + 8 只怪物 + 6 张掉落表 + 1 条刷怪规则 + 3 条等级定义 + 1 棵技能树 + 2 个专业（81 份配置文件）`，即 **79 → 81 份**。
- `redtale skill list` → `技能 12 条 · 共 32 条 effect · 原语 13 种`（R147 为 10 / 26 / 11）；两条新技能各 `法力 0 · effects 3`。

### 2.3 两条 probe 逐字

| 技能 | effect 数 | A 组掉血 | B 组（physical_damage +0.25） | 比值 | 卡面预期 |
|---|---|---|---|---|---|
| `blink_step` | 3 | **5** | 6.25 | **1.25** | 1.25 ✓ |
| `void_grasp` | 3 | **7** | 8.75 | **1.25** | 1.25 ✓ |

### 2.4 日志级行为证据（`dash` / `pull` 的唯一可观测面）

```
[script] [skill] blink_step by [Minecraft]
[script] dash · [Minecraft] · look · 力度 1.20 · 上抛 0.25 · 速度 (1.200, 0.250, 0.000)
[script] damage · Cow 1000.00 → 995.00（白值 5.00，类型 redtale_skill_physical，已结算）
[script] [skill] void_grasp by [Minecraft]
[script] damage · Cow 1000.00 → 993.00（白值 7.00，类型 redtale_skill_physical，已结算）
[script] pull · 源 (-56.5, 72.0, 99.5) · 圈心 (-55.5, 72.0, 99.5) · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(1.0格 Δ0.80)
```

- `dash` 三分量与卡面 `power 1.2 / up 0.25 / direction "look"` 逐字吻合（A/B 两组各 1 条）。
- `pull` 的 **半径 0.0** 证明卡面「显式写 0、不点亮缺省 6」生效；`推动 1/1` 说明只拉受害者、未波及周围实体。
- `grep -cE "RedtaleProject.*(WARN|ERROR)" console_r148.log` = **0**（日志 3 条 ERROR 全是 `RecipeManager` 第三方配方：`simplyswords` ×2 / `brewinandchewin`）。
- 验后 `execute if entity @e[type=minecraft:arrow]` → `Test failed`（本卡无投射原语，0 残留）。

## 3. 真发现

### 3.1 12 条技能里只有 2 条玩家拿得到（R148-a，本轮最重要）

三个获技路径逐条现查：`items/*.json5` 的 `abilities` **只有 `demo_longsword` 一个**（`gale_slash`）；`skill_trees/*.json5` 的 `unlock_skill` **2 个节点**（`gale_slash` / `quake_slam`）。⇒ **M5 出口「右键释放技能」只被 2 条技能证明过**，12 条里 10 条无玩家路径，其中 8 条连树都没有（`mobs/` 里的 10 处技能绑定只服务怪物 AI，不是玩家路径）。

这不是「写份 JSON5 就完」的缺口统计口径问题，而是**里程碑出口的证明样本太少**：`dash` / `pull` / `projectile` 这些原语在玩家手上能不能触发条件、能不能正确进冷却，一直没被验过（`skill probe` 走的是 FakePlayer 直调 `SkillEngine.cast`，绕开了 `ContentItem.useAbility` 的右键分支与冷却门）。

### 3.2 `SkillEngine.cast` 不校验解锁，所以「挂上就能放」（R148-b）

`grep -c unlock core/skill/SkillEngine.java` = **0** —— 树上的 `unlock_skill` 只是记录，`cast` 不做准入判定。含义有两条：① 物品 `abilities` 与技能树是**两条独立路径**，不需要先点树；② 反过来，「没点树也能放」目前是既定行为，如果以后要做门槛，得在 `cast` 里加，属玩法决策不是内容问题。本条先记为现状口径，**不擅自加门槛**。

### 3.3 `abilities` 只放第一条，且 `use` / `repair` 段优先（R148-c）

`ContentItem.java:63-74`：右键先看 `use`（消耗品）→ 再看 `repair`（磨刀石）→ 最后才看 `abilities`。`useAbility` 取 `abilities().get(0)`，**后面写的技能静默不生效**（源码注释自述「配置里写了不生效是内容作者的错」）。⇒ 给物品挂多条的诱惑要挡住；一张卡一件武器一条技能，是当前引擎的真实粒度。

## 4. 派单：T-0143（物品技能绑定 1→4）

- **缺口是数出来的**：见 3.1。第一批取三条首次点亮价值最高的：`blink_step`（`dash` 位移）、`shard_volley`（`projectile`）、`ram_charge`（`knockback`）。
- **为什么改已有武器而不是新建**：`items/` 15 份内容已覆盖 12/14 基底（C85 的三个基底各有硬依赖待拍板），新建物品要同时写模型 / lang / 词条池可达性，一卡装不下；改已有武器只动 `rev` + 一条 `abilities`，两处改动、纯定义型。
- **`rev` 1→2 的依据**：`demo_longsword` 的注释已冻结口径「abilities 是定义型字段，改它必须 rev+1（D33）」，本卡照抄，不新立规则。
- **配对理由**（写进卡面）：`demo_dagger`（快/低伤）→ `blink_step`（位移）；`demo_battlestaff`（中速/法系手感）→ `shard_volley`（投射）；`demo_greataxe`（最慢/最高伤）→ `ram_charge`（伤害 + 击退）。
- **派前副本预验**（`build/abil_s7/`，已删）：`check_items --dir` **31 文件 / 0**、`check_ability_refs --dir -v` **15 份物品 · 12 条技能 id · 4 条 abilities 引用 / 0**（基线 1 条）、`check_numeric --dir` **4 / 0**。
- 文件数 **3**（全是改已有文件）+ 卡板；`ConfigStore` **零改动**（无新文件）。

## 5. 门禁

| 门禁 | 读数 |
|---|---|
| `check_all.py` | 75 / 75 · 红 0 |
| `check_tasks.py` | **143 张卡** · 在制品 **1** · 问题 0 · 提示 0 |
| `check_ownership.py` | 0 |
| `check_rounds.py` | 0 |
| `check_checkall.py` | 0 |

## 6. 环境

- 构建 1 次（锁取删，31s）；测试服 **1 启 1 停**；**正式服全程未触碰**（25565 / 25575 无 LISTEN）。
- 旧 jar 备份 `mods/redtale_project-0.1.0.jar.r148.bak`（710267 B = R147 产物）；夹具 `build/abil_s7/` 已删；无探针残留。
- 本轮 `src/` 只读（未改任何 Java 源码），改动集中在 `docs/**` 与卡板。

## 7. 下一步

- 验 T-0143：静态三条 → 构建（jar 应 > 711570 B）→ **live 同步三份 `items/*.json5`**（改已有文件，R144-a 口径；注意 LF，R145-a 坑）→ 测试服 1 启 1 停 → `reload` **81 份不变**（只改内容字段）→ `item list` 三件应显示 `技能 1` → 停服。
- 第二批绑定（池 C94 剩 7 条）：建议 3 条/卡，`ember_ward` / `blood_mend` 这类纯增益要靠日志行判，右键后客户端无可见反馈。
- 池 C93（`message` / `grant_exp` / `chance` 缺观测面）仍归 S7 跨文件；D-02（玩家侧行为）、M7 真机进服、Q-021~Q-025 等 Aki。
