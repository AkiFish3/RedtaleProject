# R153 · 验 T-0147（掉落 6→7 收口）+ 三条环境口径 + 派 T-0148（武器词条池 3→6 基底 + 首尺）

- 日期：2026-12-01 15:3x~16:0x
- 里程碑：**M6 第四层（掉落）7/7 收口**；M2 词条线（D22）下一块 = 武器基底覆盖面
- 卡板：T-0147 `[DONE]` → **`[VERIFIED]`**；派 **T-0148**（在制品 1/3）

## 1. 静态验收（三条，逐字）

| 项 | 读数 |
|---|---|
| `check_drop_rolls.py` | `共 7 份掉落掷骰次数口径对账表 · 0 条问题` EXIT=0 |
| `check_drop_values.py` | `共 7 份掉落数值边界口径对账表 · 0 条问题` EXIT=0 |
| `check_mobs.py` | `共 20 个文件 · 0 条问题` |
| `check_defaults.py` | `清单 82 条 · 磁盘 82 个 · 问题 0 条` |
| `check_all.py` | `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0 |

形态：`git status --porcelain` 恰 **4 条**（` M docs/TASKS.md`、` M ConfigStore.java`、` M mobs/ash_caster.json5`、`?? drops/ash_caster.json5`）；ConfigStore numstat `1	0`；mobs numstat `1	0`；新文件 `wc -l` **12**；`grep -c 'id: "ash_caster"'` **1**；禁词 **0**；CR **0**。

逐字：新文件 vs 卡面代码块（剥 2 空格）**12/12 MATCH**；`clean_json5` 解出 `ash_caster 8 3`。

## 2. 真机（构建 + 测试服 1 启 1 停）

- 构建 `gradle build --offline` EXIT=0（锁取删 21s），jar **715327 B**（R152 = 714714），`unzip -l` 内 `redtale/defaults/drops/` **7 份**。
- 测试服 `Done (2.405s)`，25567 / 25577 LISTEN。
- 先同步 live（R144-a）：`diff live vs 源` 差 **3 行** —— 卡面的 `drops:` **1 行** + **R39 的两行 `undead` 注释**（历史漂移，见 §3-①）→ `.r152.bak` → 按 LF 写整文件 → 复 `diff` **IDENTICAL**。
- `redtale reload` → **86 份配置文件**（85→86）、`18 件装备 + 12 条技能 + 8 只怪物 + **7 张掉落表** + 5 条刷怪规则 + 3 条等级 + 1 棵技能树 + 2 个专业`。
- `redtale drop list` → **7 张 · 条目合计 20 条 · 被引用 7 张**；`ash_caster · xp 8 · 条目 3 · 引用 1 只：灰烬术士`。
- `stop` 后 25567/25577 无 LISTEN（只剩 TIME_WAIT 客户端套接字）；**正式服未触碰**（25565/25575 全程无监听）。

## 3. 真产出（第三份证据，也是本轮最强的一条）

清场顺序（R153-c 修正后）：`kill @e[type=redtale_project:caster]` → `kill @e[type=item]` → 读零基线 `execute if entity @e[type=item]` = `Test failed`。

- 批次 1：`mob spawn ash_caster 8 100 8` ×6 → `kill @e[type=redtale_project:caster]` → **7 堆 / 12 件**：`coal` 4 堆（count 2·2·3·1）、`blaze_powder` 3 堆（count 1·2·1）。
- 批次 2：再 12 只 → **15 堆 / 29 件**，其中 **`gem_ruby` 1 件**：

```
{components: {"minecraft:custom_name": '"赤红宝石"', "minecraft:rarity": "rare",
              "redtale_project:content": {content_id: "gem_ruby"}, …},
 id: "redtale_project:amulet", count: 1}
```

⇒ **裸名内容 id 走 `redtale_project:content` 组件分支**，掉出来的不是同名原版物，而是「基底物品 + 内容组件」。这是该分支首次有真机证据。

- 合计 **18 只 → 22 堆 / 41 件**；期望 `18 × (0.5×1.5 + 0.7×2 + 0.1×1) ≈ 40.5` 件，实测 41，三条条目全部命中，全在两表并集内。
- 清场后 `@e[type=item]` 复 0、`@e[type=redtale_project:caster]` 复 0。RedtaleProject WARN/ERROR **0**（4 条 ERROR 全为第三方 `RecipeManager`）。

## 4. 三条环境口径

| 编号 | 内容 |
|---|---|
| R153-a | **live 侧藏着历史漂移**：`mobs/ash_caster.json5` 除本卡的 `drops:` 外还缺 R39 加的两行注释（`ensureDefaults` 只补缺不覆盖）。判据不是「diff 空」，是「多出来的差异能逐行归因」；归因为历史写漂移后整文件按 LF 写、复 diff `IDENTICAL`、记台账，**不打回 S8**。 |
| R153-b | **别把 `build/libs` 当备份目录**：一条 `cp live.jar build/libs/…` 反向覆盖了刚构建的新 jar，`stat` 的字节数（714714 vs 715327）才暴露；`rm` + 重建 994ms 复位。备份一律 `.bak` 同目录或 `E:/tmp`，覆盖前后各 `stat` 一次。 |
| R153-c | **清场顺序会伪造基线**：首轮先清掉落再杀怪，读到 item 基线 = 2 —— 上一轮残留的一只 `ash_caster` 在被杀时掉了 2 件。正确顺序：先杀怪 → 再清掉落 → 再读零基线，并同时确认 `@e[type=<原型>]` 归零。 |

## 5. 派 T-0148 的取证

- `grep -h "applies_to" affix_pools/*.json5` → 只有 `["…:sword", "…:axe", "…:dagger"]` 与 `["…:helmet", "…:chestplate", "…:leggings", "…:boots"]`。
- `items/` 里带 `weapon_attributes` 的 **6 件**：`demo_longsword`(sword)、`demo_greataxe`(axe)、`demo_dagger`(dagger)、`demo_battlestaff`(staff)、`demo_spear`(spear)、`demo_warhammer`(hammer) ⇒ **后三件零池**。
- `AffixRoller.poolFor()`（`:52-72`）无池返回 `null`、零 WARN；`check_affix_reach -v` 改前改后同打 `2 个词条池 · 5 个有效槽位段` ⇒ **基底覆盖面零可观测**。同 C81（护甲零词条）一族：沉默缺口 + 缺尺。
- 派前副本预验（`build/affix148/`，已删）：打上 `applies_to` 扩容后 `check_affix_reach -v` 段数**不变**（正确预期，卡面写明不许为它改尺）。
- 卡内自带**尺的自证**：对未改副本必须报 `共 6 件武器 · 3 命中词条池 · 3 条问题` EXIT=1，只报绿不报红的尺不算验收。

## 6. 环境与收尾

- 构建 **2 次**（21s 正常 + 994ms 复位误覆盖）、测试服 **1 启 1 停**、**正式服未触碰**。
- 备份：live jar `.r152.bak`、live `mobs/ash_caster.json5` `.r152.bak`；夹具 `build/affix148/` 已删；构建锁已释放、无残留；实体与掉落物已清。
- 七门禁：`check_all` 75/75、`check_tasks` **148** 卡 · 在制品 1、`check_contracts` / `check_docs` / `rounds` / `ownership` / `checkall` 见 PLAN §13 R153 实测行。
