# R144 · 掉落内容 1→4 验收（T-0138）+ live 配置漂移第二次致误判 + 派 T-0139

- 轮次：R144 · 2026-11-29 07:3x~08:0x
- 里程碑：M6（实体 / 刷怪 / 掉落）· 掉落线 4/8 只默认怪已接线
- 本轮产出：T-0138 **VERIFIED**（3/3 + 真机）、T-0139 **OPEN**（掉落 4→6）、口径 §13.147 五条、池 C88 收口 / C89 →T-0139 / C90 新开

## 1. 静态验收（三条，逐字过）

| 项 | 命令 | 读数 |
|---|---|---|
| ① 对账 | `check_mobs.py` | `共 13 个文件 · 0 条问题` EXIT=0 |
| ① 对账 | `check_drop_rolls.py` / `-v` | `共 4 份 · 0 条问题` / `4 张 · 11 处 rolls · 边界 [1,16]` |
| ① 对账 | `check_drop_values.py` | `共 4 份 · 0 条问题`（`4 张 / 11 min / 11 max`） |
| ① 对账 | `check_items.py` | `共 31 个文件 · 0 条问题` |
| ① 对账 | `check_defaults.py` | `清单 67 条 · 磁盘 67 个 · 问题 0 条` |
| ① 对账 | `check_all.py` | `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0 |
| ② 形态 | `git status --porcelain` | 恰 8 条（3 `??` + 3 ` M` mobs + `ConfigStore` + 卡板） |
| ② 形态 | `git diff --numstat` | Java `3 0`；三怪各 `1 0` |
| ② 形态 | `grep -c 'drops: "'`（三怪） | 各 `1`；`gem_*` 计数 `0 / 1 / 1`；禁词 `0` |
| ③ 逐字 | `diff` 三份新表 ↔ 卡面代码块 | **零差异**，行数 **8 / 9 / 9** |

卡面写「每份 7 行」是 S7 文案漂移，S8 主动指出 ⇒ 认账不打回（同 R143-f 类型，第二次）。

## 2. 真机（构建 + 测试服 1 启 1 停）

- 构建：取锁 → `gradle build --offline` → **EXIT=0 / BUILD SUCCESSFUL in 24s** → 删锁；jar **705910 B**（R143 为 704959，增 951 B 来自三份 JSON5）。
- jar 条目：`unzip -l | grep defaults/drops/` → **4 条**（`ember_guard` 1277 / `bone_summoner` 269 / `frost_archer` 264 / `stone_footman` 210）。
- 测试服：`Done (2.373s)`；启动行 `4 张掉落表 / 8 只怪物`；`reload` → **71 份配置文件 · 4 张掉落表**；`validate` → `18 件 / 2 池 / 12 定义 / 2 套装 · 问题 0`；redtale WARN/ERROR **0**；`stop` 优雅（`All dimensions are saved` + `RCON Listener stopped`），25567/25577 无 LISTEN。

## 3. 真发现 ①（R144-b）live 配置漂移第二次发作 —— 差点把 S8 打成 BOUNCED

首读：

```
[redtale] 掉落表 4 张 · 条目合计 11 条 · 被引用 1 张
  bone_summoner · xp 10 · 条目 3 · 未被引用
  ember_guard   · xp 12 · 条目 3 · 引用 1 只：炽焰守卫
  frost_archer  · xp 7  · 条目 3 · 未被引用
  stone_footman · xp 5  · 条目 2 · 未被引用
```

静态全绿、jar 内三只怪确有 `drops:` 行 ⇒ 不是 S8 的错。根因：

```
$ diff /e/server-test/config/redtale_project/mobs/stone_footman.json5 \
       src/main/resources/redtale/defaults/mobs/stone_footman.json5
21a22
>   drops: "stone_footman",
```

`ConfigStore.ensureDefaults():148` = `Files.exists → continue`：**新文件**（三张表）自动补种成功，**改过的旧文件**（三只 mob）永远停在旧版。手工同步三行后复 `reload`：

```
[redtale] 掉落表 4 张 · 条目合计 11 条 · 被引用 4 张
  bone_summoner · 引用 1 只：枯骨唤者
  frost_archer  · 引用 1 只：霜羽弓手
  stone_footman · 引用 1 只：灰岩步卒
```

→ **改已有默认文件的内容卡，VERIFIED 之后由 S7 手工同步 live** 是必须动作（R144-a），已写进 `CONTRACTS` §4.121 与 `HOT-UPDATE` §5.1 的同族记录。

## 4. 真产出首证（卡面「不核」段归 S7）

| 怪 | 生成 / 击杀 | 观察 | 判 |
|---|---|---|---|
| `stone_footman` | `mob spawn` ×6 → `kill @e[type=redtale_project:melee]` | 6 死 → **9 件**掉落物；`data get` 抽到 `iron_nugget` count **2** | 落在 `[1,2]` ✓ |
| `frost_archer` | ×4 → `kill @e[type=redtale_project:ranged]` | `bone` count 1、2；`arrow` count 3、4 | `[1,2]` / `[1,4]` ✓ |
| `bone_summoner` | ×4 → `kill @e[type=redtale_project:summoner]` | `bone` count 1、2；`rotten_flesh` count 1、2 | `[2,4]` / `[1,2]` 内 ✓ |

抽样 12 件全部落在表内；`gem_ruby` / `gem_sapphire` 各 6~8% 未命中属正常（不记缺口）。清场：`kill @e[type=item]` **20 件**，`execute if entity` 双 `Test failed`。

**边界（R144-d）**：掉落物由 `die()` 内 `spawnAtLocation` 生成，**不依赖实体 tick** ⇒ 无玩家可验；与 R143-a「装备属性 / 附魔行为必须有玩家」是两条不同边界。

## 5. 真发现 ②（R144-c）`--dir` 传根目录出假绿

```
$ python tools/check_drop_rolls.py --dir build/drops8 -v
已检查 6 张掉落表 · 0 处 rolls 引用 · 边界 [1,16]
共 6 份掉落掷骰次数口径对账表 · 0 条问题          # EXIT=0，零覆盖
$ python tools/check_drop_rolls.py --dir build/drops8/drops -v
已检查 6 张掉落表 · 17 处 rolls 引用 · 边界 [1,16]
```

传 `defaults/` 根时，6 份顶层配置（`attack_speed` / `crit` / `damage` / `display` / `progression` / `spawn`）被当成掉落表，全部因无 `drops[]` 跳过 ⇒ 份数真、覆盖零。R143 修的 `len(rows)` 只管「份数不骗人」，**「份数对不对」仍只能看 `-v` 的 rolls 计数**。

## 6. 派 T-0139（在制品 1/3）

- 缺口（数出来的）：`drops/` 4 份、8 只怪 6 只接线 ⇒ `iron_horn_charger`（charger）/ `gale_harrier`（flyer）仍零产出；`gloom_moth` 按 C71 书面依据留空。
- 文件 5 个：2 张新表 + 2 行接线 + `ConfigStore` 恰 +2 行。
- 派前整份副本预验（`build/drops8/`，已删）：`check_mobs` **15/0**、`check_drop_rolls --dir …/drops -v` **6 张 · 17 rolls**/0、`check_drop_values` **6 张 · 17 min · 17 max**/0、`check_items` **31/0**、`check_name_coercions` 0。
- 合流后掉落线 **6/8**。

## 7. 门禁与环境

- 七门禁全 0：`check_all` 75/75、`check_tasks` 139 卡 · 在制品 1、`check_ownership` 0、`check_docs` 160 份、`check_rounds` 0、`check_contracts` 121 条、`check_checkall` 0。
- 构建 1 次（锁取删）、测试服 1 启 1 停、**正式服未触碰**（25565/25575 全程无监听，仍等 Aki 手动 `E:/server/run.bat`）。
- 夹具 `build/drops8/` 已删；测试实体与掉落物已清；live 侧三只 mob 文件留 `.r143.bak` 备份。

## 8. 下一步（R145）

1. 验 T-0139：`reload` 71→73、`drop list` 4→6 且全被引用；**验后必须手工同步两行 `drops:` 进 live**（R144-a），复 reload 确认 6/6。
2. D-02：附魔三组件 / 装备属性行为需玩家；`rt-test` 客户端 GUI 不可自动化。
3. M7 真机进服、Q-021~Q-025 等 Aki；池 C85 待定语义、C86 维持现状、C90（live 漂移观测面）暂不派。
