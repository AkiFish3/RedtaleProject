# R147 · 2026-11-30 02:0x~02:2x · 验 T-0141（技能 7→10，`heal` / `buff` / `projectile` 首次真机点亮）+ 派 T-0142（技能 10→12，`dash` / `pull`）

## 1. 卡板

| 卡 | 结果 | 读数 |
|---|---|---|
| T-0141 | **[DONE] → [VERIFIED]**（3/3 + 真机，S8 零偏差） | `reload` 76→**79**、`skill list` 7→**10 条 · 原语 11 种**、三条 probe 逐字命中（3 effect / 掉血 0 · 6 · 7 / 比值 0 · 1.25 · 1.25）、三原语日志级证据齐 |
| T-0142 | **[OPEN] 新派**（在制品 1/3） | `skills/` 10→12，首次给 `dash` / `pull` 接配置；剩 `message` / `grant_exp` / `chance` 转池 C93（缺观测面，归 S7） |

## 2. T-0141 验收证据

### 2.1 静态（三条全绿）

| 命令 | 读数 |
|---|---|
| `check_skills.py` | 共 10 个文件 · 0 条问题 |
| `check_skill_args.py -v` | 已检查 10 份技能 · 2 个值域键 · 0 条 |
| `check_arg_keys.py -v` | 已检查 12 份配置 · 31 处带 args 的原语调用 · 16 个原语 · 0 条 |
| `check_numeric.py` | 共 4 个文件 · 0 条问题 |
| `check_ability_refs.py` | 共 1 份物品技能引用表 · 0 条问题 |
| `check_defaults.py` | 清单 75 条 · 磁盘 75 个 · 问题 0 条 |
| `check_all.py` | 共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0（EXIT=0） |

形态：`git status` 恰 5 条（3 `??` skills + `ConfigStore` ` M` + 卡板 ` M`）；`ConfigStore` numstat `3	0`；三份新文件各 `type: "` = 3、`mana_cost` = 0；禁词 0。

逐字：卡面代码块整体缩进 2 格（Markdown 列表缩进），**剥 2 空格后**三份 `diff` 零差异（15 / 14 / 14 行）；`ConfigStore` diff 只含 +3 行、上下文 3 行不变（插在 `skills/grave_bind.json5` 之后）。

### 2.2 真机（构建 + 测试服 1 启 1 停）

- 构建 EXIT=0（锁取删），jar **710267 B**（R146 为 708340，+1927 B 全来自三份 JSON5）；`unzip -l` 确认 `redtale/defaults/skills/` **10 条**。
- 测试服 `Done (2.389s)`，`stop` 后 25565 / 25567 / 25575 / 25577 **全部无 LISTEN**；正式服全程未触碰（25565 自始至终无监听，等 Aki 手动拉）。
- `redtale reload` → `已载入 2 条脚本 + 18 件装备内容 + 10 条技能 + 8 只怪物 + 6 张掉落表 + 1 条刷怪规则 + 3 条等级定义 + 1 棵技能树 + 2 个专业（79 份配置文件）`，即 **76 → 79 份**。
- `redtale skill list` → `技能 10 条 · 共 26 条 effect · 原语 11 种`（R146 为 7 条 / 17 条 effect / 8 种）。

### 2.3 三条 probe 逐字

| 技能 | effect 数 | A 组掉血 | B 组（physical_damage +0.25） | 比值 | 卡面预期 |
|---|---|---|---|---|---|
| `blood_mend` | 3 | **0** | 2.25 | **0** | 0（damage 9 与 heal 9 同值，**不打比值行**，逐字命中 R146-d） |
| `ember_ward` | 3 | 6 | 7.5 | **1.25** | 1.25 ✓ |
| `shard_volley` | 3 | 7 | 8.75 | **1.25** | 1.25 ✓ |

### 2.4 日志级行为证据（三条原语的唯一可观测面，R146-b 口径）

```
[script] [skill] blood_mend by [Minecraft]
[script] damage · Cow 1000.00 → 991.00（数值 9.00，类型 redtale_skill_physical，已结算）
[script] heal · Cow 991.00 → 1000.00（+9.00，等级 1，目标 target）
[script] buff · [Minecraft] + minecraft:absorption 200t×1
[script] projectile · [Minecraft] → minecraft:arrow · 速度 2.50
```

- `heal` 的 **before = 991.00**，与卡面写的 `1000 - 9` 逐字吻合 → `heal` 的「受害者分支」首次被内容点亮。
- `buff` / `projectile` 各出现 **2 次**（probe 的 A 组 + B 组），说明两条原语在两组里都执行。
- `grep -cE "RedtaleProject.*(WARN|ERROR)" console_r147.log` = **0**。
- 验后 `kill @e[type=minecraft:arrow]` → `Killed 2 entities`，复核 `execute if entity @e[type=minecraft:arrow]` = `Test failed`（0 残留）。

## 3. 真发现

### 3.1 「本模组 ERROR」必须按前缀计数，不能裸 `grep ERROR`（R147-a）

日志里 **4 条 ERROR 全部是第三方 `RecipeManager`**：`simplyswords:mythicmetals_compat/adamantite/adamantite_twinblade`、`brewinandchewin:fermenting/kombucha`、`simplyswords:eldritch_end/dreadtide`、`minecraft:red_dye`。裸 `grep -c "ERROR"` 得 4，会被误读成我们的回归。固定判据改为 `grep -cE "RedtaleProject.*(WARN|ERROR)"` → 0。

### 3.2 `check_arg_keys` 的「份数」口径 = `skills/` + `scripts/`（R147-b）

基线 `12 份配置 · 31 处带 args 的原语调用` 里的 12 = **10 份技能 + 2 份脚本**，不是 10 份技能。派 T-0142 时卡面首版按「+2 份技能 ⇒ 12 份 / 33 处」写，跑派前副本（`build/skills11/`）测出真值是 **14 份 / 37 处**（每份技能 3 个带 `args` 的原语 ⇒ +6 处）才改正。**内容卡凡引用 `check_arg_keys` 读数，必须先跑副本。**

### 3.3 `heal` 与 `damage` 同值是「无比值行」而不是坏（R146-d 的首次实盘复现）

`blood_mend` A 组掉血 0 ⇒ `SkillCommand.probe` 的 `dealtA > 0.0D` 守卫不成立 ⇒ 比值行静默消失，输出只剩 `B 组 … 掉血 2.25，比值 0`。卡面在派单时已写明「这是设计」，本轮逐字命中，**未误判为 BOUNCED**。

## 4. 派单：T-0142（技能 10→12，`dash` / `pull`）

- **缺口是数出来的**：`skills/` 10 份用到 11 种原语，`builtin/` 共 16 个 ⇒ **5 个零内容**。其中 `dash`（`DashEffect:107` 打「力度 / 上抛 / 速度三分量」）与 `pull`（走 `KnockbackEffect:171` 的 `shove`，打「半径 / 强度 / 推动 n/m」）**都有 INFO 日志面**，符合 R146-b 的选型口径。
- **剩三条不派**（池 C93）：`message` 只 `displayClientMessage`、控制台零痕迹；`grant_exp` 落 `core/progression` 但 `/redtale` 无 exp 查询命令；`chance` 是概率包装，单次探针无法证伪。三条都要先补观测面，属 S7 跨文件改动。
- **接口由 S7 定死**：`blink_step`（`dash` power 1.2 / up 0.25 / direction "look" + `damage` 5.0）、`void_grasp`（`damage` 7.0 + `pull` strength 0.6 / **radius 0**）。`radius` 显式写 0 而不用缺省 6：探针木桩周围可能残留实体，半径 6 会让「推动 n/m」计数不可判 —— 缺省 6 分支本卡**故意不点亮**，理由写进文件注释。
- **派前副本预验**（`build/skills11/`，已删）：`check_skills --dir` **12 文件 / 0**、`check_skill_args --skills -v` **12 份 / 2 值域键 / 0**、`check_arg_keys --skills -v` **14 份 / 37 处 / 16 原语 / 0**、`check_numeric` 4/0、`check_ability_refs` 0。
- 文件数 **4**（2 新 + `ConfigStore` +2 行），远低于 R143-e 的七文件上限。

## 5. 门禁

| 门禁 | 读数 |
|---|---|
| `check_all.py` | 75 / 75 · 红 0 |
| `check_tasks.py` | **142 张卡** · 在制品 **1** · 问题 0 · 提示 0 |
| `check_contracts.py` | **124 条**契约 · 0 问题 |
| `check_docs.py` | **163 份**文档 · **650 条**路径引用 · 0 提示 · 0 问题 |
| `check_rounds.py` | 0 |
| `check_ownership.py` | 0 |
| `check_checkall.py` | 0 |

## 6. 环境

- 构建 1 次（锁取删），测试服 **1 启 1 停**，**正式服全程未触碰**（25565 / 25575 无 LISTEN）。
- 夹具 `build/skills11/`、`build/t141v/` 已删；探针射出的 2 支箭已 kill；无残留 java 服务进程。
- 本轮 `src/` 只读（未改任何 Java 源码），改动集中在 `docs/**`。

## 7. 下一步

- 验 T-0142：`reload` 79→81、`skill list` 12 条 · 原语 13 种、日志 `dash · [Minecraft] · look · 力度 1.20 · 上抛 0.25 · 速度 (…)`、`pull · 源 … · 圈心 … · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(…)`，验后 `kill @e[type=minecraft:arrow]`（本卡无 projectile，应无残留）。
- 池 C93 三条要先补观测面（`message` / `grant_exp` / `chance`），属 S7 跨文件，暂不派。
- D-02（三组件运行期行为待有玩家）、M7 真机进服、Q-021~Q-025 全部等 Aki 桌面可用。
