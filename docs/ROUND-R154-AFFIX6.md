# R154 · 验 T-0148（武器词条池 6/6 收口）+ 派 T-0149（附魔一档 5→9，派前真机预验）

- 日期：2026-12-01 21:4x~22:0x
- 里程碑：**M2 词条线基底覆盖面收口**（武器 6 基底 + 护甲 4 基底全覆盖）；M4 一档内容量开始补（5→9 在路上）
- 卡板：T-0148 `[DONE]` → **`[VERIFIED]`**；派 **T-0149**（在制品 1/3）

## 1. 静态验收（三条，逐字）

| 项 | 读数 |
|---|---|
| `check_weapon_affix_pool.py -v` | 六行全 `· 池 sword_common`；末行 `共 6 件武器 · 6 命中词条池 · 0 条问题` EXIT=0 |
| 同上，**未改副本**（`git show HEAD:` 还原） | `共 6 件武器 · 3 命中词条池 · 3 条问题` EXIT=1，逐字点名 `demo_battlestaff` / `demo_spear` / `demo_warhammer` |
| `check_all.py` | `共 76 个脚本 · 跑成 76 · 跳过 0 · 红 0` EXIT=0 |
| `check_checkall.py` | `共 1 份清单 · 0 条问题` |
| `check_defaults.py` | `清单 82 条 · 磁盘 82 个 · 问题 0 条` |

形态：`git status --porcelain` 恰 **4 条**；`sword_common` numstat `1	1`；`check_all.py` numstat `1	0`；新脚本 `wc -l` **95**（≤140）；CR **0**；禁词 **0**。

尺的自证是本卡的关键：`tools/check_weapon_affix_pool.py` 在「改前」的副本上必须报红，实测 3 命中 / 3 问题，说明它不是「对着改后结果写死的绿尺」。

## 2. 真机（构建 + 测试服 1 启 1 停）

- live 同步：`sword_common.json5` 先 `diff`（只差卡面那 1 行 `applies_to`，**无历史漂移**）→ 备份 `.r153.bak` → 按 LF 写 → 复 `diff` **IDENTICAL**。
- 构建 `gradle build --offline` EXIT=0（锁取删约 7s），jar **715340 B**（R153 = 715327，+13 B 全是新增的 `"redtale_project:hammer", "redtale_project:spear", "redtale_project:staff"` 字面量），`unzip -p` 确认 jar 内 `applies_to` 已是 6 基底。
- 测试服 `Done (2.434s)`；`redtale reload` → **86 份配置文件**（与 R153 同数，本卡零新配置）。
- `/redtale tooltip` 三把原本零词条的武器**全部摇出 3 条词条**：

| 武器 | 基底 | 词条 |
|---|---|---|
| `demo_battlestaff` | staff | keen · of_the_bear · runed |
| `demo_spear` | spear | executioner · of_ruin · runed |
| `demo_warhammer` | hammer | sharp · of_the_bear · runed |
| `demo_longsword`（回归） | sword | keen · of_the_bear · runed |

- `/redtale validate` → `18 件内容 / 2 个词条池 / 12 条词条定义 / 2 个套装 · 技能 12 条 · 问题 0 条`；本模组 WARN/ERROR **0**。
- `stop` 后四端口无 LISTEN；**正式服未触碰**。

## 3. 派前预验：附魔四条先上真机再派单（本轮新做法）

T-0149 要补的四份附魔用的是**仓库里没出现过的 4 个组件**（`damage_protection` / `item_damage` / `projectile_count` / `projectile_spread`）。为了让 S8 不试错，S7 先在测试服上把「运行时能不能吃」验掉：

1. 从 `E:/client/rt-test/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar` 解出原版 `data/minecraft/enchantment/{protection,efficiency,unbreaking,multishot}.json`，**照抄形态**而不是凭记忆写。
2. 四份 JSON5 写进 `build/r154b/`（夹具，已删）→ 静态六把尺全绿（`check_enchants` 9 文件 0 问题）。
3. 投进 `E:/server-test/config/redtale_project/enchantments/` → **重启** → 注册表四条全部可被原版 `/enchant` 命中：
   - `supreme_unbreaking III` → 钻石剑 `Applied enchantment ... III`
   - `supreme_protection III` → 钻石胸甲 `Applied enchantment ... III`
   - `supreme_efficiency IV` → 钻石镐 `Applied enchantment ... IV`，`data get` 回读 `{"minecraft:enchantments":{levels:{"redtale_project:supreme_efficiency":4}}}`
   - `multishot_plus 1` → 弩 `Applied enchantment ...`
4. 预验后把 4 份 live 配置 + 4 份 datapack 产物删回原状（`enchantments/` 回到 5 份、datapack 回到 6 份含 `frost_edge` 残留）。

## 4. 真发现：新增附魔**必须重启**（R21-c/R24 老账，本轮复现取证）

- `/redtale reload` 会在**同一次调用里**重生成 datapack 并触发数据包重载，但此时注册表快照已定 ⇒ 日志出现 `TagLoader Couldn't load tag minecraft:in_enchanting_table as it is missing following references: redtale_project:supreme_protection ...`，随后 `/enchant` 报 `Can't find element 'redtale_project:supreme_protection' of type 'minecraft:enchantment'`。
- 再单独跑一次原版 `/reload` **仍失败**（两次 reload 均报同 4 条缺引用）。
- **重启后 0 条 tag 报错**，四条全部可应用 ⇒ 结论：**附魔是启动期 datapack registry，新增一条要重启，改已有附魔的数值才够热更**。这与 `docs/ROUND-R24-HEAL.md` 第 79 行记录的 R21-c 完全一致 —— 是本轮 grep 历史轮次才没把它当新发现。
- 因此 T-0149 的「不核」栏写死：**真机验收必须重启，不许只 `/redtale reload`**。

## 5. 派 T-0149（在制品 1/3）

- 缺口靠数：`ls enchantments/` = **5**，`PLAN.md` §10 一档目标 **15~20** ⇒ 当前最大的**数量**缺口，且一档 = 纯 JSON5、零编译，正好咬 D32 硬指标。
- 卡面给全四份文件全文（30 / 25 / 50 / 34 行）+ `ConfigStore` +4 行 + 跑一次 `gen_enchant_lang.py`（96→100 键，生成器幂等，本轮已验证）。
- 判据只核三件：`check_enchants` **5→9 文件 0 问题**、`check_defaults` **82→86**、`check_all` **76/76 红 0**。
- 新开池 **C101**（一档附魔仍缺 6~11 条，列了 8 个待做组件面）与 **C102**（生成的 datapack 孤儿不清，`frost_edge` 自 R24 起就在）。

## 6. 口径

见 `PLAN.md` §13.157（R154-a~c）。
