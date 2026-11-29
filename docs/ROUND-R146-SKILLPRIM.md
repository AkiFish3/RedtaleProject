# R146 · 2026-11-29 19:5x~20:1x · 验 T-0140（技能 4→7，三条减益原语首次真机点亮）+ 派 T-0141（技能 7→10）

## 1. 卡板

| 卡 | 结果 | 读数 |
|---|---|---|
| T-0140 | **[DONE] → [VERIFIED]**（3/3 + 真机，S8 零偏差） | `reload` 73→**76**、`skill list` 4→**7 条 · 原语 8 种**、三条 probe 逐字命中（3 effect / 1.00 · 1.25 · 1.25）、三原语日志级行为证据齐 |
| T-0141 | **[OPEN] 新派**（在制品 1/3） | `skills/` 7→10，首次给 `heal` / `buff` / `projectile` 接配置（池 C91 第二批） |

## 2. T-0140 验收证据

### 2.1 静态（三条全绿）

| 命令 | 读数 |
|---|---|
| `check_skills.py` | 共 7 个文件 · 0 条问题 |
| `check_skill_args.py -v` | 已检查 7 份技能 · 2 个值域键 · 0 条 |
| `check_numeric.py` | 共 4 个文件 · 0 条问题 |
| `check_ability_refs.py` | 共 1 份物品技能引用表 · 0 条问题 |
| `check_defaults.py` | 清单 72 条 · 磁盘 72 个 · 问题 0 条 |
| `check_all.py` | 共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0（EXIT=0） |

形态：`git status` 恰 5 条（3 `??` skills + `ConfigStore` ` M` + 卡板 ` M`）；`ConfigStore` numstat `3	0`；三份新文件各 `type: "` = 3、`mana_cost` = 0；禁词 0。

逐字：卡面代码块整体缩进 2 格（Markdown 列表缩进），**剥 2 空格后**三份 `diff` 零差异（14 / 14 / 14 行）；`ConfigStore` diff 只含 +3 行、上下文 3 行不变（插在 `skills/arc_bolt.json5` 之后）。

### 2.2 真机（构建 + 测试服 1 启 1 停）

- 构建 EXIT=0，11s，jar **708340 B**（R145 为 706549，+1791 B 全来自三份 JSON5）；`unzip -l` 确认 `redtale/defaults/skills/` **7 条**。
- 测试服 `Done (2.424s)`，`stop` 后 25565 / 25567 / 25575 / 25577 **全部无 LISTEN**；正式服全程未触碰。
- `reload` → **76 份配置文件**、`已载入 2 条脚本 + 18 件装备内容 + 7 条技能 + 8 只怪物 + 6 张掉落表 + …`。
- `skill list` → **7 条 · 共 17 条 effect · 原语 8 种**（内容面原语 5 → 8 种）。

| 技能 | probe 读数 | 判据 |
|---|---|---|
| `frost_lance` | 跑了 **3** 条 effect · 掉血 **9** · B 组 9 → 比值 **1.00** | `○ 法术技能不吃 physical_damage（分轴正常，R26）` ✓ |
| `ram_charge` | 跑了 **3** 条 · 掉血 **6** · B 组 **7.5** → **1.25** | `✓ 物理技能：技能伤害确实过 L2 乘区（×1.25）` ✓ |
| `grave_bind` | 跑了 **3** 条 · 掉血 **5** · B 组 **6.25** → **1.25** | 同上 ✓ |

### 2.3 三个原语的日志级行为证据（超出卡面要求）

`skill probe` 的木桩在 `finally` 里被 `discard()`、且一开始就 `setNoAi(true)`，**实体状态读不到**（R146-b）。改为读日志后证据链完整（A/B 两组各一条）：

```
[script] debuff · Cow + minecraft:slowness 100t×1
[script] knockback · 源 (-56.5, 71.0, 88.5) · 圈心 (-55.5, 71.0, 88.5) · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(1.0格 Δ0.40)
[script] stun · Cow 60t
[script] stun · Cow 60t（续定，原截止已覆盖）      ← B 组命中 StunEffect 的续定分支
```

配套的伤害行（`damage · Cow 1000.00 → 991.00（白值 9.00，类型 redtale_skill_magical）` / `→ 994.00` / `damage_aoe · 圈心 (-55.5, 71.0, 88.5) · 半径 4.0 · 命中 1/1 · 白值 5.0`）证明三条 effect 按序执行、原语参数与配置逐字一致（`strength 0.60` / `半径 0.0` / `60t` / `100t×1`）。redtale WARN / ERROR = **0**。

## 3. 四条真发现

| 编号 | 发现 |
|---|---|
| R146-a | `skill probe` 的 `id` 是 Brigadier `string()`（不收 `:`）：`redtale skill probe redtale_project:frost_lance` → `Expected whitespace to end one argument`；裸名 → 「没有技能 frost_lance」。正确写法 **加引号** `"redtale_project:frost_lance"`。两种误报都长得像内容事故。 |
| R146-b | probe 木桩状态不可观测（`setNoAi(true)` + `finally discard()`）⇒ 「被减速 / 被推动 / 被停 AI」只能靠原语 INFO 日志。选原语时优先有日志面的；`message` / `grant_exp` / `chance` 无日志面。 |
| R146-c | probe 的 A/B 两组 = **免费的二态分支探针**：`StunEffect:120-131` 的续定分支（`old != null`）只有对同一目标连打两次才命中，B 组正好点亮。内容卡带 `damage` 的额外收益。 |
| R146-d | `heal` 与 `damage` 同值会让净掉血 0 ⇒ `dealtA > 0.0D` 守卫下**比值行静默消失**。属预期，内容卡必须写明，否则下一轮验收会误判回归。 |

另：`skill list` 头部直接给「共 N 条 effect · 原语 M 种」，原语覆盖率有了现成读数，不必再 `grep -h "type:" | sort | uniq -c`（本轮两种数法一致 = 8）。

## 4. 派 T-0141（技能 7→10）

- 缺口（数出来的）：7 份技能用 **8 个**原语，16 个原语里 **8 个仍零内容**；`heal`（M4 执行体）/ `buff`（R26）**自实装起无任何配置引用**，增益侧整个是空的。
- 三条各带一条 `damage` + 一个未覆盖原语；**一律不写 `mana_cost`**（R145-d 同口径）。
- 三条原语**都有 INFO 日志行**（`HealEffect:78` / `BuffEffect:82` / `ProjectileEffect:107`）⇒ 真机判据 = probe 计数 + 日志参数逐字，不依赖实体状态。
- `blood_mend` 的 `damage` 与 `heal` 同值（9.0），净掉血 0、无比值行；判据改看 `heal` 的 before 值 = 1000 − 9 = **991.00**（R146-d 的直接产物）。
- 派前整份副本预验（`build/skills9/`，已删）：`check_skills --dir` **10 文件/0**、`check_skill_args --skills -v` **10 份/2 值域键/0**、`check_arg_keys -v` **12 份配置 · 31 处 args · 16 原语/0**（基线 9 份 / 22 处）、`check_numeric` 4/0。

## 5. 门禁与环境

- 七门禁全 0：`check_all` 75/75、`check_tasks` **141 张卡 · 在制品 1 · 问题 0**、`check_ownership` 0、`check_docs` **162 份/649 引用/0 提示/0 问题**、`check_rounds` 0、`check_contracts` **123 条/0**、`check_checkall` 0。
- 构建 1 次（锁取删，11s）；测试服 1 启 1 停；正式服未触碰（25565/25575 全程无监听）；夹具 `build/skills9/` 已删；无残留服务进程（仅 Gradle daemon PID 25460）。

## 6. 下一步

1. 验 T-0141：`reload` 76→**79 份**、`skill list` 7→**10 条**（原语 8→**11 种**）、三条 probe + 日志参数逐字、`kill @e[type=minecraft:arrow]` 清场 → 停服。三份都是新文件，无 live 同步步骤。
2. D-02 欠账：装备属性 / 附魔行为面仍需玩家。
3. M7 真机进服、Q-021 ~ Q-025 等 Aki；池 C85（`bow` / `shield` / `ring`）需先定语义；池 C92 下一批优先 `dash` / `pull`。
