# R145 · 2026-11-29 13:4x~14:0x · 验 T-0139（掉落 4→6 收口）+ live 同步第二坑（行尾）+ 派 T-0140（技能 4→7）

## 1. 卡板

| 卡 | 结果 | 读数 |
|---|---|---|
| T-0139 | **[DONE] → [VERIFIED]**（3/3，S8 零偏差） | 静态六尺 + 形态 + 逐字全过；真机 `reload` 71→**73**、`drop list` **6 张 · 被引用 6/6**、两怪真产出 **10 件** |
| T-0140 | **[OPEN] 新派**（在制品 1/3） | `skills/` 4→7，三条技能各带一条 `damage` + 一个零内容原语（`debuff` / `knockback` / `stun`） |

## 2. T-0139 验收证据

### 2.1 静态（三条全绿）

| 命令 | 读数 |
|---|---|
| `check_mobs.py` | 共 15 个文件 · 0 条问题 |
| `check_drop_rolls.py --dir …/defaults/drops -v` | 6 张掉落表 · 17 处 rolls · 边界 [1,16] · 0 条 |
| `check_drop_rolls.py` | 共 6 份 · 0 条问题 |
| `check_drop_values.py -v` | 6 张 · 6 处 xp · 17 min · 17 max · 0 条 |
| `check_drop_values.py` | 共 6 份 · 0 条问题 |
| `check_items.py` | 共 31 个文件 · 0 条问题 |
| `check_defaults.py` | 清单 69 条 · 磁盘 69 个 · 问题 0 条 |
| `check_all.py` | 共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0（EXIT=0） |

形态：`git status` 恰 6 条（2 `??` drops + 2 ` M` mobs + `ConfigStore` + 卡板）；`ConfigStore` numstat `2 0`；两只怪各 `1 0`；`grep -c 'drops: "'` 各 1；`gem_ruby` / `gem_sapphire` 计数 1/1；禁词 0。
逐字：两表与卡面代码块 `diff` 零差异（9 / 9 行）；两怪末 3 行 = `  ],` / `  drops: "<id>",` / `}`，`git diff` 只 +1 行。

### 2.2 真机（构建 + 测试服 1 启 1 停）

- 构建 EXIT=0，24s，jar **706549 B**（R144 为 705910，+639 B 全来自两份 JSON5）；`unzip -l` 确认 `redtale/defaults/drops/` **6 条**。
- 起服 `Done (2.362s)`，启动行 `6 张掉落表 · 8 只怪物`。
- `reload` → **73 份**（71→73），`6 张掉落表`。
- 首读 `drop list` = **6 张 · 条目 17 · 被引用 4 张**：`gale_harrier` / `iron_horn_charger` 报「未被引用」。
- 根因（第三次 live 漂移，预期内）：`ConfigStore.ensureDefaults():148` 只补缺不覆盖 ⇒ 两份**新表**自动补种，两只**旧怪文件**的 `drops:` 行到不了 live。`diff live vs jar 源` 逐只**恰差 1 行**。
- 手工同步两行 → 复 `reload` → `drop list` **被引用 6/6**（`掠风隼` / `铁角冲兽` 各 1 只）。
- 停服优雅（`All dimensions are saved` + `RCON Listener stopped`，停后 25567/25577 无 LISTEN）；**正式服未触碰**（25565/25575 全程无监听）。

### 2.3 真产出（R144-d 数法，卡面「不核」段归 S7）

| 步骤 | 读数 |
|---|---|
| 杀前 `execute if entity @e[type=item]` | `Test failed`（0 件，计数从零起） |
| `mob spawn iron_horn_charger` ×2 + `gale_harrier` ×1 → `kill` | 实体 `count: 2` / `count: 1` 确认在位，`Killed 2 entities` / `Killed 掠风隼` |
| 杀后 item 计数 | **5 件** |
| 补 4 只 `gale_harrier` → `kill` | **10 件** |
| `execute as @e[type=item] run data get entity @s Item.id` | `leather` ×2 / `iron_nugget` ×1 / `amulet`（`content_id: gem_ruby`）×1 / `arrow` ×3 / `feather` ×3 |
| 归属核 | 10 件**全部落在两表并集内、无外来物**；`leather` 抽读到 count 2，落在 `[1,3]` |
| 清场 | `kill @e[type=item]` → `Killed 10 entities`，复 `execute if entity` = `Test failed` |

`gem_sapphire` / `gem_ruby` 是 6% 档：本轮 `gem_ruby` 命中 1 次、`gem_sapphire` 未命中，属正常概率，不记缺口。

## 3. 真发现

### 3.1 R145-b live 同步第二坑：行尾被写成 CRLF

首轮同步用 `pathlib.write_text()` 直接写 live 两只怪，Windows 默认换行把原本 **LF** 的文件写成 **CRLF** ⇒ `diff <live> <jar 源>` 退化成「24 行全不等」，肉眼完全判不出「其实只差卡面那 1 行」。修正：`write_bytes(txt.replace("\r\n","\n").encode("utf-8"))` 后 `diff` 报 `IDENTICAL`。

判据含义：**`diff` 的粒度必须能落到「只差卡面那几行」**；若整文件全不等，第一嫌疑不是内容，是行尾。

### 3.2 R145-c 真产出计数必须从零起

`execute if entity @e[type=item]` 在杀前必须是 `Test failed`。本轮上一轮遗留物已清（R144 清过 20 件），本轮杀前 0 件、杀后 5 → 补样后 10，增量可归因。

### 3.3 R145-d 掉落线收口口径

6/8 只默认怪有掉落表，`gloom_moth` 按 C71 书面依据留空。此后掉落「缺口」不再成立，除非 Aki 要求 `gloom_moth` 也产出。

## 4. 派单 T-0140（在制品 1/3）

- **缺口是数出来的**：`grep -h "type:" skills/*.json5 | sort | uniq -c` → 5 种原语；`ls core/script/builtin/` → 17 个 `.java`（16 原语 + `Builtins`）。`debuff`（R32）/ `knockback`（R33）/ `stun`（R34）三条自实装起**零配置引用** —— 实现坏了内容面也看不见。
- **三条技能各带一条 `damage`**：`skill probe` 的判据是 A/B 掉血比值（物理 1.25 / 法术 1.00）+「跑了 N 条 effect」。纯增益技能（`heal` / `buff`）无 damage ⇒ 比值判据失效，所以本卡三条全部带伤害，纯增益留池 C91 下一批。
- **不写 `mana_cost`**：probe 施法者是 FakePlayer，法力池无铺货。
- **派前副本预验**（`build/skillsprev/`，已删）：`check_skills --dir` **7 文件/0**、`check_skill_args --skills -v` **7 份**/0、`check_numeric --dir` **4/0**。
- 本卡只做内容，**不**把新技能接到 `items` / `skill_trees`（接线属下一张卡）。

## 5. 门禁

| 尺 | 读数 |
|---|---|
| `check_all.py` | 75/75 · 红 0 |
| `check_tasks.py` | 140 张卡 · 在制品 **1** · 问题 0 · 提示 0 |
| `check_ownership.py` | 0 |
| `check_contracts.py` | **122** 条 · 0 提示 · 0 问题 |
| `check_docs.py` | 160 份 · 647 引用 · 0 提示 · 0 问题 |
| `check_rounds.py` / `check_checkall.py` | 0 / 0 |

## 6. 环境

- 构建 1 次（取锁 → 24s → 删锁），无锁残留。
- 测试服 **1 启 1 停**；停后 25567/25577 无 LISTEN。
- **正式服未触碰**（25565/25575 全程无监听）。
- 夹具：`build/skillsprev/` 已删；测试实体与掉落物已清；forceload 已 `remove`。
- live 侧两只 mob 留 `.r144.bak` 备份（`E:/server-test/config/redtale_project/mobs/`）。

## 7. 下一步（R146）

1. **验 T-0140**：静态三条 → 构建 → `reload` **73→76 份** / `skill list` **4→7** → 三条 `skill probe`（各「跑了 3 条 effect」，比值 物理 1.25 / 法术 1.00）→ 停服。**本卡不改已有文件，无 live 同步步骤**（三份都是新文件，`ensureDefaults` 自动补种）。
2. **D-02 欠账**：装备属性 / 附魔行为面仍需玩家；`rt-test` 客户端进服卡在 GUI 不可自动化。
3. M7 真机进服、Q-021 ~ Q-025 等 Aki；池 C85（`bow` / `shield` / `ring`）需先定语义；池 C90（live 漂移观测面）判据只能 INFO，仍不派；池 C91 下一批技能（`heal` / `buff` / `projectile`）。
