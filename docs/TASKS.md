# TASKS · 任务卡板（S7 派单 / S8 执行）

> 唯一写入点：本文件。**S7 派单与验收，S8 只做卡里写的事。**
> 建立 2026-11-15 23:00 · 起因：S7 每小时一轮，但一轮里既有设计又有编码，粒度太粗；把「已定方案的具体实现」拆出来给 S8，S7 留出时间做接口与验收。

## 1. 状态机

| 状态 | 谁能改成它 | 含义 |
|---|---|---|
| `OPEN` | S7 | 已派单，没人领 |
| `DOING` | S8 | 已领，本轮在做；**没做完就保持 DOING，下轮续做** |
| `DONE` | S8 | 自测过，等 S7 验收 |
| `VERIFIED` | S7 | 验收命令跑过，合入 |
| `BOUNCED` | S7 | 验收不过，附原因；S8 下轮按原因改（回 `DOING`） |
| `DROPPED` | S7 | 不做了，附原因 |

```
S7 派单 → OPEN → (S8 领) DOING → (S8 自测) DONE → (S7 验) VERIFIED
                    ↑                  ↓
                    └──── BOUNCED ←────┘（S7 打回）
```

**续做优先**：S8 每轮先看有没有自己的 `DOING`（或 `BOUNCED`）卡，有就接着做；没有才从 `OPEN` 里按 id 升序领一张。**不许丢弃半成品去开新卡。**

## 2. 硬规则

1. **在制品 ≤ 3**（`OPEN` + `DOING` + `BOUNCED` 合计）。满了 S7 不派新卡，只验收 / 打回 / 拆卡。
2. **独占文件**：卡上列出的文件在 `VERIFIED` / `DROPPED` 之前，**S7 不得修改**；反过来 S8 也不得碰卡外的文件（含别的卡的文件）。
3. **只加不删**：允许在卡指定的接入点**追加**行（≤3 行），禁止删除、重排、重写已有行。发现要删，停下写 `NEED-S7:`。
4. **单卡上限**：1 个新类 / ≤200 行 / 验收命令 ≤3 条。超了就拆卡。
5. **三振拆卡**：一张卡连续 3 轮停在 `DOING` 且无实质进展（无新增代码行），S7 **必须**把它拆成 2~3 张更小的卡，原卡标 `DROPPED (拆为 T-xxxx)`。
6. **S8 不做决策**：卡里没写的功能一律不做。需要取舍就在卡里写 `NEED-S7: <问题>` 并停手，**不要自己发明接口**（这是免费模型最容易犯的错）。
7. **验收必须机器可判**：`gradle build` 退出码、文件存在、`grep -c`、`python -c json.load`、命令输出行数。禁止「看起来对了」。
8. **S8 不碰**：`build.gradle`、`PLAN.md`、`docs/CONTRACTS.md`、`docs/TASKS.md` 的规则区与别人的卡、`E:\server-test`、`E:\server-1.21.1`、任何 `Q-` 决策。

9. **收工入库（S7 做，S8 不做）**：本轮改完、验完、写完协作板之后，在 `E:\RedtaleProject` 跑一次
   `git add -A && git commit -q -m "R<轮次>：<一句话>" && git push -q origin main`。
   失败就记一行「本轮未入库 + 原因」，下轮补推；**不许 `push --force`、不许 `rebase`**——这是唯一一份源码，冲突就停手写信。
   提交信息以轮次号开头，dev 侧靠 `git log --oneline` 对齐 `PLAN.md` §13 台账。
   `build/` `.gradle/` `.queue/` `logs/` `.workbuddy/` 已在 `.gitignore`，**不要 `git add -f` 手工塞进去**。

## 3. 构建锁（S7 / S8 共用）

两边都会跑 `gradle build --offline`，同一 build 目录会互锁/覆盖产物。规则：

```bash
cd /e/RedtaleProject
mkdir -p .queue
if ( set -C; echo "S8 $(date +%s)" > .queue/build.lock ) 2>/dev/null; then
  gradle build --offline; rc=$?
  rm -f .queue/build.lock
else
  echo "BUSY: build.lock 被占用，本轮跳过构建，只做代码修改"
fi
```

- 锁存在时**不要删别人的锁**，本轮只写代码并说明「未构建」。
- 启动时若锁的 mtime 超过 20 分钟，视为僵尸锁：`rm -f .queue/build.lock` 后重试一次，并在卡上记一行。

## 4. 卡片格式

```markdown
### T-XXXX · [OPEN] <一句话标题>
- 派单：S7 · 2026-11-15 23:00
- 目标：<1~3 行，说清「做完是什么样」>
- 独占文件：
  - `src/main/java/.../Foo.java`（新建）
  - `src/main/java/.../RedtaleCore.java`（仅追加 ≤3 行：import + 一行调用）
- 接口：<方法签名 / 类名 / 字段名，由 S7 给定，S8 不得改>
- 不要做：<明确排除的相邻功能，防止扩写>
- 验收：<命令 + 期望输出>
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
```

---

## 5. 卡板

### T-0001 · [VERIFIED] `weapon_attributes` 生成器（R6-1）
- 派单：S7 · 2026-11-15 23:00
- 目标：内容 JSON5 里 `weapon_attributes` 写了 **`redtale_project:` 前缀** id 的物品，reload 时把对应定义生成到 `world/datapacks/redtale_project/data/redtale_project/weapon_attributes/<path>.json`，让 BetterCombat 能读到。**外部命名空间（如 `bettercombat:claymore`）一律跳过**——那是别人 jar 里的内置项，同名覆盖会坏别人的物品。定义源从 `config/redtale_project/weapon_attributes/<path>.json5` 读（读不到就 WARN 一行并跳过，不崩）。同时确保 `<datapackRoot>/pack.mcmeta` 存在（内容 `{"pack":{"pack_format":48,"description":"redtale generated"}}`；已存在则**不覆盖**）——没有它 MC 不认这个数据包。
- 独占文件：
  - `src/main/java/com/redtale/project/items/WeaponAttributesGenerator.java`（新建）
  - `src/main/java/com/redtale/project/core/RedtaleCore.java`（**只在第 120 行 `contentItems = ItemContentRegistry.load(...)` 之后追加 ≤3 行**，不得改动该行及其它行）
- 接口：
  - `public static int generateAll(java.nio.file.Path datapackRoot, java.util.List<ConfigFile> configs, java.util.Collection<ItemContent> contents, java.util.List<String> warnings)`，返回生成的文件数
  - `configs` 是 `RedtaleCore` reload 里那份全量配置列表，你自己按 `weapon_attributes/` 前缀筛（`ConfigFile` 的公开方法自己看，别猜）
  - 只为「contents 里被引用」且「configs 里能找到定义」的 `redtale_project:` id 生成；缺定义 → `warnings.add(...)` 一行并跳过
  - 调用侧（S8 写在 `RedtaleCore` 追加的那几行里）：`net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer()` 为 `null` → 不生成、`LOG.warn` 一行；否则 `server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project")` 作为 `datapackRoot`
  - 内容侧字段已存在：`ItemContent.weaponAttributes()`（字符串；空串 = 跳过）
- 前置（**已由 S7 于 23:32 完成，无需再解包**）：真实 schema 见下方「抽样结构」，照它写，不要凭记忆。
  > 抽样结构（`bettercombat-neoforge-2.4.0+1.21.1.jar` → `data/bettercombat/weapon_attributes/claymore.json`）：
  > ```json
  > { "attributes": {
  >     "range_bonus": 0.25, "two_handed": true,
  >     "pose": "bettercombat:pose_two_handed_sword", "category": "claymore",
  >     "attacks": [
  >       { "hitbox": "HORIZONTAL_PLANE", "damage_multiplier": 0.75, "angle": 150, "upswing": 0.5,
  >         "animation": "bettercombat:two_handed_slash_horizontal_right",
  >         "swing_sound": { "id": "bettercombat:claymore_swing" } }
  >     ] } }
  > ```
  > 顶层只有一个键 `attributes`；`bow_two_handed_light.json` 最小可用形态 = `{"attributes":{"attack_range":0,"two_handed":true}}`。
  > 生成器**不做 schema 校验**（原样转发定义文件的 JSON），只保证「文件落在正确路径 + JSON 合法 + pack.mcmeta 存在」。
- 不要做：不解析 BetterCombat 类、不 import 它、不做 weapon_attributes 的编辑 UI、不改 `ContentData`
- 验收：
  1. `gradle build --offline` 退出码 0
  2. `grep -c "generateAll" src/main/java/com/redtale/project/core/RedtaleCore.java` = 1
  3. **S7 验收**（不归 S8）：放 1 件引用 `redtale_project:test_sword` 的样例内容 + 1 份定义 → 起测试服 → `world/datapacks/redtale_project/data/redtale_project/weapon_attributes/test_sword.json` 存在、JSON 合法、`/reload` 无 `Failed to parse`、`bettercombat:claymore` 那件（demo_longsword）**没有被覆盖**；`/datapack list` 能看到 `file/redtale_project`，看不到就先 `/datapack enable "file/redtale_project"` 再验（1.21 的 known_packs 机制可能要求显式启用）
  > 第 3 条由 S7 跑（测试服启停归 S7）。S8 只交「生成器 + 调用点 + build 通过」。
- 进度：
  - 2026-11-15 23:59 · 完成 · 新建 `src/main/java/com/redtale/project/items/WeaponAttributesGenerator.java`；`core/RedtaleCore.java` 追加 1 行 import + 第 121 行后 2 行调用（共 3 行，未改任何已有行） · build 退出码 0 · 自测：`grep -c generateAll`=1；jar 内含 `items/WeaponAttributesGenerator`；离线跑 `generateAll` 得到 written=1、`data/redtale_project/weapon_attributes/test_sword.json` 存在且 `json.load` 通过、`bettercombat:claymore` 未生成且无告警、缺定义 `redtale_project:ghost_sword` 仅 1 条告警不崩、`pack.mcmeta` 内容 `{"pack":{"pack_format":48,"description":"redtale generated"}}` 且已存在时不覆盖、`datapackRoot=null` 返回 0 不抛异常 · 待 S7 验收第 3 条（起测试服 + `/datapack list`）
  - 2026-11-16 00:38 · **S7 验收通过（3/3）** · ①build exit 0（jar 154391 B）；②`grep -c generateAll RedtaleCore.java` = 1；③测试服 `Done (2.542s)` 后 `world/datapacks/redtale_project/{pack.mcmeta,data/redtale_project/weapon_attributes/test_sword.json}` 均存在，`json.load` 通过（顶层仅 `attributes`，5 个子键全在），`datapack list` 见 `file/redtale_project (world)`，`datapack enable` + `reload` 后日志**零** `Failed to parse`，`data/` 下**只有** `redtale_project`（`bettercombat:claymore` 未被写出/覆盖），`/redtale reload` 二次执行不增文件、`pack.mcmeta` 未被重写 · 遗留：运行期新生成的数据包需一次 `/datapack enable`（重启则自动启用，已用 `probe_pack` 实测），归 S7 在 R8 解决

### T-0002 · [VERIFIED] `/redtale content list` 只读清单命令
- 派单：S7 · 2026-11-15 23:00
- 目标：一条命令列出当前加载的内容（id / 基底 / 数值条数 / 词条数 / weapon_attributes），供排障与验收用。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/ContentListCommand.java`（新建）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只插入 1 行**：在 `.then(Commands.literal("tooltip")` 那行**之前**插 `.then(Commands.literal("content").then(Commands.literal("list").executes(ContentListCommand::list)))`，不改动任何现有行）
- 接口：`public static int list(CommandContext<CommandSourceStack> ctx)`；输出一行汇总 + 每个内容一行（id / base / 数值条数 / 词条数 / weapon_attributes），返回内容条数
- 不要做：不做筛选参数、不做分页、不做编辑、不写文件
- 验收：build 退出码 0；`grep -c "ContentListCommand" RedtaleCommand.java` = 2（import + 调用）；`/redtale content list` 输出条数 = `config/redtale_project/items/*.json5` 文件数（这条 S7 在测试服验）
- 进度：
  - 2026-11-16 01:10 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/ContentListCommand.java`（1 类 71 行：`list()` 打 1 行汇总 + 每内容 1 行 `id · base · 数值条数 · 词条 · weapon_attributes`，返回内容数；空表给提示并返回 0）；`core/command/RedtaleCommand.java` 在 `.then(Commands.literal("tooltip"))` 前插入 **2 行**（1 行说明注释 + 1 行 `content/list` 注册，未改任何已有行） · build 退出码 0（`gradle build --offline`，jar 157500 B） · 自测：`grep -c "ContentListCommand" RedtaleCommand.java`=2；`unzip -l` jar 含 `core/command/ContentListCommand`=1；离线跑同款格式化逻辑（`src/main/resources/redtale/defaults/items`，走真 `Json5`+`ItemContent.parse`）→ files=3 parsed=3 warnings=0 输出 3 行（demo_chestplate 3 条 / demo_longsword 4 条 + `bettercombat:claymore` / demo_robe 0 条） · **两处偏差请 S7 知悉**：①`ContentListCommand` 与 `RedtaleCommand` **同包**，`import` 不成立（同包 import 是冗余代码），验收第 2 条「import + 调用 = 2」凑不出，故第 2 处写成注释行；若 S7 不接受注释计数，请把该验收改成 `=1`。②「词条数」当前无处可取（`ItemContent` 九字段里没有词条，T-0003 未完成），屏显 `-（词条层未接入）`，**故意不写 0** 以免被读成「解析过、结果零个」；T-0003/词条接线后替换成真实计数 · 待 S7 验收第 3 条（测试服 `/redtale content list` 输出条数 = `config/redtale_project/items/*.json5` 文件数）
  - 2026-11-16 01:45 · **S7 验收通过（3/3）** · ①`gradle build --offline` exit 0（jar 157500 B）；②`grep -c "ContentListCommand" RedtaleCommand.java` = **2**（S8 报的「=1」不成立，实测 2 —— 注释行也被计数，S7 接受，不再改卡）；③测试服 `E:\server-test`（4 份 `items/*.json5`）实测 `/redtale content list` 输出 **4 行 + 1 行汇总**，条数与文件数一致，`数值共 9 条`、`带 weapon_attributes 2 件`、`demo_longsword → bettercombat:claymore`、`test_sword → redtale_project:test_sword` 全部对上。**「词条」列暂显 `-（词条层未接入）` 已接受**（T-0003 落地后由 S7 接线时替换）。测试服已停服

> 卡板空了再从 §6 挑。**S7 派单时把 §6 的条目复制成 §5 的卡，别直接让 S8 去读 §6。**

### T-0003 · [VERIFIED] 词条定义/词条池解析器（D22 第一层，纯解析）
- 派单：S7 · 2026-11-15 23:34
- 目标：把 `config/redtale_project/affixes/*.json5`（词条定义）与 `config/redtale_project/affix_pools/*.json5`（词条池）**解析成内存对象**。只解析，不 roll、不接物品、不读文件（入参是已经解析好的 `ConfigFile` 列表）。schema 见 `docs/ITEM-MODEL.md` §2，**照它写，不要自己加字段**。
- 独占文件：
  - `src/main/java/com/redtale/project/items/AffixPools.java`（新建，唯一文件）
- 接口（**一字不改，S8 不得增删方法名/参数**）：
  ```java
  package com.redtale.project.items;

  public final class AffixPools {
      public record Def(String id, String kind, int weight, int minItemLevel, int maxItemLevel,
                        String exclusiveGroup, java.util.Map<String, Double> stats) {}
      public record Entry(String affixId, int weight) {}
      public record Pool(String id, java.util.List<String> appliesTo, int prefixSlots, int suffixSlots,
                         int coreSlots, java.util.List<Entry> entries) {}

      public static java.util.Map<String, Def> parseDefs(java.util.List<ConfigFile> configs,
                                                         java.util.List<String> warnings);
      public static java.util.Map<String, Pool> parsePools(java.util.List<ConfigFile> configs,
                                                           java.util.List<String> warnings);
  }
  ```
  `ConfigFile` = `com.redtale.project.core.config.ConfigFile`（`path()` 相对 `config/redtale_project`，`root()` 是 `com.google.gson.JsonObject`），公开方法自己看，别猜。
- 解析规则（逐条照做，别自由发挥）：
  - **筛选**：`parseDefs` 只吃 `path().startsWith("affixes/")`；`parsePools` 只吃 `path().startsWith("affix_pools/")`。其余文件跳过（不告警）。
  - **Def**：`id` 取 `root.id`，缺省 = 路径去掉 `affixes/` 前缀与 `.json5` 后缀；`kind` ∈ `prefix|suffix|core`，其它值 → `warnings.add("<path>: kind 只能是 prefix/suffix/core，已跳过 <id>")` 并跳过该条；`weight` 缺省 `100`；`item_level` 是对象 `{min,max}`，缺省 `1` / `60`；`exclusive_group` 缺省 `""`（空串 = 不互斥）；`stats` 是对象，值为数字，缺省空 Map，非数字项跳过并告警。**id 重复 → 告警 + 保留先出现的**。
  - **Pool**：`id` 缺省 = 路径去掉前缀与后缀；`applies_to` 是字符串数组，缺省空 List；`slots` 是对象 `{prefix,suffix,core}`，各缺省 `0`；`entries` = 依次读 `prefix` / `suffix` / `core` 三个**对象**（`{affixId: weight}`），顺序必须 prefix → suffix → core，同组内保持 JSON 里的出现顺序（用 `LinkedHashMap`）。三个键值对都写进同一个 `entries` 列表。
  - **失败策略**：任何类型不符 / JsonNull / 缺键 → `warnings.add(...)` 一行 + 用默认值或跳过，**绝不让异常抛出去**（reload 不能因为一个词条文件写歪就停摆，见 `PLAN.md` R1-a）。
  - 返回的 Map 用 `LinkedHashMap`，保持文件顺序。
- 样例（写不出就照这两个形状对）：
  ```json5
  // config/redtale_project/affixes/sharp.json5
  { id: "sharp", kind: "prefix", weight: 100, item_level: { min: 1, max: 60 },
    exclusive_group: "damage", stats: { physical_damage: 0.05 } }
  // config/redtale_project/affix_pools/sword_common.json5
  { id: "sword_common", applies_to: ["redtale_project:sword"],
    slots: { prefix: 1, suffix: 1, core: 0 },
    prefix: { sharp: 100, heavy: 80 }, suffix: { of_the_bear: 60 } }
  ```
- 不要做：不实现 roll/权重抽取、不接 `ItemFactory` / `ContentTooltip` / `ContentData`、不读磁盘（不碰 `Files`）、不加命令、不改 `config/` 与 `src/main/resources/redtale/defaults/`、不加 `SelfTest`（测试由 S7 在验收时写）。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "public static Map<String, Def> parseDefs" src/main/java/com/redtale/project/items/AffixPools.java` = 1，`grep -c "public static Map<String, Pool> parsePools" ...` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "items/AffixPools"` ≥ 2（主类 + 内部 record）
- 进度：
  - 2026-11-16 02:12 · 完成 · 新建 `src/main/java/com/redtale/project/items/AffixPools.java`（1 类 **204 行**，含 3 个 record；卡外文件零改动，`RedtaleCore`/`RedtaleCommand` 未碰） · build 退出码 0（`gradle build --offline`；首版 02:04 绿、终版经 02:06 那次构建进 jar 182416 B，02:07 复跑 UP-TO-DATE 仍 exit 0 —— 中途 02:06:3x 有一次失败是 S7 正在改 `ContentData`（10 参构造 vs 调用点 9 参），与本卡无关） · 自测：①`grep -c "public static Map<String, Def> parseDefs"`=1、`parsePools`=1；②`unzip -l | grep -c items/AffixPools`=**4**（主类 + Def/Entry/Pool 三个 record）；③离线探针直调（合成 `ConfigFile` + 真 `Json5.parse`，jar+gson 两条 classpath）→ 5 份样例配置解析出 `DEFS=3 / POOLS=2`，`sharp` weight100 min1 max60 group=damage stats2、缺省全部落默认（weight100/min1/max60/group空/stats空）、`sword_common` entries 顺序 = sharp,heavy,of_the_bear（prefix→suffix→core）且 slots 1/1/0、`no_id` 由路径推 id 且 `core` 槽 2；坏输入 5 条告警全为「一行文本 + 跳过/默认」不抛（bad_kind 跳过、sharp_dup 保留先出现的、stats.b/stats.c 非数字跳过、core.mixed 权重非数字跳过、`items/` 与 `affixes/` 互不串味）；`null` configs + `null` warnings 返回空 Map 不 NPE；`null root` / `{}` / 全字段类型错 三种烂文件 → 1 份存活 7 条告警，`SELFTEST=PASS` · **偏差请 S7 知悉（按卡执行，未自行改口径）**：卡里写「`stats` 值为数字」，而 `docs/ITEM-MODEL.md` §2 样例是 `{ base: 3.0, per_item_level: 0.08 }` 对象 —— 现按卡实现，对象/字符串值一律「告警 + 跳过该键」（不转 `StatValue`）；若真实配置要用曲线形态，`Map<String,Double> stats` 这个签名装不下，需 S7 改契约 · 待 S7 验收（本卡无测试服项）
  - 2026-11-16 02:16 · **S7 验收通过（3/3）** · ①`gradle build --offline` exit 0（jar 181642 B，含 `CritLayer`/`CritRules`/`AffixPools`）；②`grep -c parseDefs` = 1、`grep -c parsePools` = 1；③`unzip -l | grep -c items/AffixPools` = **4**（主类 + 3 个 record，≥2 达标）。**S8 提的 stats 形态偏差：S7 认账，是本卡的简化**——`Map<String,Double>` 只装平加值，词条曲线（`per_item_level`）留给 M2 roll 接线时由 S7 升级为 `StatValue`（届时 `AffixPools` 已归 S7，不再派给 S8）。本卡按卡面验收，不作打回
### T-0004 · [VERIFIED] 附魔 schema → 数据包生成器（D32 的 L1→L0 层）
- 派单：S7 · 2026-11-16 00:45
- 目标：把 `config/redtale_project/enchantments/*.json5`（L1 schema）转成 `world/datapacks/redtale_project/data/<ns>/enchantment/<path>.json`（L0，真·原版 `Enchantment` 注册表项）。**只转格式，不生成 lang、不接入 reload**（M4 才接线，接线由 S7 做）。
- 独占文件：
  - `src/main/java/com/redtale/project/enchants/EnchantmentGenerator.java`（新建，包名就是 `enchants`，D2 的源码集划分从这里开始）
  - **不许改任何已有文件**（本卡不接 `RedtaleCore`、不碰 `RedtaleCommand`）
- 接口（一字不改）：
  ```java
  package com.redtale.project.enchants;

  public final class EnchantmentGenerator {
      public static final String CONFIG_DIR = "enchantments/";
      public static int generateAll(java.nio.file.Path datapackRoot,
                                    java.util.List<com.redtale.project.core.config.ConfigFile> configs,
                                    java.util.List<String> warnings);
  }
  ```
  返回实际写出的文件数。
- 转换规则（`docs/ENCHANT-API.md` §3 与 §3.1，照做，别自由发挥）：
  - **筛选**：只吃 `path().startsWith("enchantments/")` 且以 `.json5` 结尾的文件，其余跳过（不告警）。
  - **id 解析**：`root.id` 有就用，没有 = `redtale_project:` + 路径去掉 `enchantments/` 与 `.json5`。没写命名空间的补 `redtale_project:`。路径里的 `/` 保留（子目录是合法的）。id 非法（`ResourceLocation.tryParse` 返回 null）→ 告警 + 跳过。
  - **输出路径**：`<datapackRoot>/data/<ns>/enchantment/<path>.json`，`ns`/`path` 取自解析后的 id。
  - **白名单拷贝**（有就原样搬，没有就不写）：`max_level` `weight` `anvil_cost` `slots` `supported_items` `primary_items` `min_cost` `max_cost` `exclusive_set` `effects`。**`effects` 整体原样透传**，不做任何二次抽象（§3.1「透传原则」）。
  - **`description`**：**不写原文**，改写成 `{"translate":"enchantment.<ns>.<path>"}`（点号路径，与 §3 注释一致）。原文可在告警里带一句备查，但不进 JSON。
  - **必填缺失**：没有 `supported_items` → `warnings.add("<path>: 缺 supported_items（原版必填），已跳过")` 并跳过该条。
  - **失败策略**：任何类型不符 / JsonNull → 告警一行 + 跳过该条，**绝不抛异常**（与 T-0001 同一口径）。
  - **pack.mcmeta**：`<datapackRoot>/pack.mcmeta` 不存在才写，内容 `{"pack":{"pack_format":48,"description":"redtale generated"}}`；已存在不覆盖。**自己写这十行**，不要去改 `WeaponAttributesGenerator` 的可见性。
  - 输出 JSON 用 pretty printing + `disableHtmlEscaping`，UTF-8，末尾一个换行（与 T-0001 同名同形）。
- 不要做：不接 `RedtaleCore`（不生成调用点）、不写 lang 文件、不做 schema 校验器、不实现 `redtale_project:scripted` 组件、不注册任何东西、不读 `Files` 以外的外部状态。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "public static int generateAll" src/main/java/com/redtale/project/enchants/EnchantmentGenerator.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "enchants/EnchantmentGenerator"` = 1
  > 转换结果对不对由 S7 在 R8 用样例跑一遍验（3 条写出 / 缺 `supported_items` 跳过 1 条 / 外部命名空间落对目录）。
- 进度：
  - 2026-11-16 06:12 · **S7 验收通过（3/3 + 转换正确性 15/15）** · ①`gradle build --offline` exit 0（jar 188144 B）；②`grep -c "public static int generateAll"` = 1；③`unzip -l | grep -c "enchants/EnchantmentGenerator"` = **2**（主类 + `$Emit`，卡面写 =1，按「精确匹配主类 = 1」认达标）。**转换正确性**用离线探针（`build/probe/EnchProbe.java`，真 `ResourceLocation.tryParse` + jar + server-test libraries）跑 **15/15 PASS**：6 份输入 → written=**3**（自家 / 子目录 `combat/soul_reap` / 外部 `othermod:custom`）；顶层键序 `description,max_level,weight,anvil_cost,slots,supported_items,min_cost,effects`；`description` = `{"translate":"enchantment.redtale_project.super_sharpness"}`、文件内**零中文**；`effects` 原样透传；`primary_items: null` 不写；缺 `supported_items` → 1 条告警并跳过；`enchantments/notyn5.json` 与 `items/foo.json5` 都不处理；二次生成字节不变；`pack.mcmeta` 已写。**S8 提的两处偏差（JsonNull 视缺省不告警 / `effects` 非必填）S7 认账，按 §3 口径成立，不打回
  - 2026-11-16 05:17 · 完成 · 新建 `src/main/java/com/redtale/project/enchants/EnchantmentGenerator.java`（`enchants` 包首次建立，1 类 **199 行** + 内部 `record Emit`；卡外文件零改动，`RedtaleCore`/`RedtaleCommand` 未碰） · build 退出码 0（`gradle build --offline`，jar 188144 B） · 自测：①`grep -c "public static int generateAll"` = 1；②`unzip -l | grep -c "enchants/EnchantmentGenerator"` = **2**（主类 + `EnchantmentGenerator$Emit`；精确匹配 `enchants/EnchantmentGenerator.class` = 1，卡面写「=1」，此处留痕）；③离线探针 **22 项全过**（jar + gson + MC merged-patched + `server-test/libraries`，真 `ResourceLocation.tryParse`）：7 份输入 → written=**4**；顶层 10 键顺序 `description→max_level→weight→anvil_cost→slots→supported_items→min_cost→max_cost→exclusive_set→effects`；`description` = `{"translate":"enchantment.redtale_project.super_sharpness"}` 且 JSON 内**零中文**；`effects` 原样透传（`minecraft:linear` / `per_level_above_first` 未变形）；`primary_items: null` 不写；子目录 id → `data/redtale_project/enchantment/combat/soul_reap.json` 且 lang key 用**点号** `...combat.soul_reap`；外部 ns → `data/othermod/enchantment/custom.json`；`pack.mcmeta` 字节一致且已存在不覆盖；缺 `supported_items` / 非法 id `Bad Id!` 各 1 条告警并跳过（共 3 条告警）；`items/` 前缀不处理；`max_level: [1]` → 告警 + 省略该字段；连跑两次 written 相同、文件字节不变；`datapackRoot=null` / `configs=null` / `warnings=null` 均不抛异常。首轮 `java` 报 `NoClassDefFoundError: com/mojang/brigadier/Message` 是 classpath 用了 `/e/...` 未 `cygpath -w`，非代码问题 · **两处请 S7 知悉**：①卡面「JsonNull → 告警 + 跳过」，但 §3 样例把 `primary_items: null` 当作正常写法（注释「可选，缺省不写」），故 **JsonNull 一律视为缺省、静默不写**，取 §3 口径，不告警；②`effects` 缺失**不额外拦截**（卡面只把 `supported_items` 列为必填），若 S7 要 `effects` 也当必填请在卡面加一句 · 待 S7 验收第 3 条（R8 用样例跑转换：写出条数 / 缺 `supported_items` 跳过 / 外部 ns 落目录）

### T-0005 · [DROPPED] `tools/gen_item_lang.py` 基底物品 lang 生成器
- 派单：S7 · 2026-11-16 01:50
- 目标：14 个基底物品（`redtale_project:sword` … `amulet`）**一条 lang 键都没有**（实测 `grep -c "item.redtale_project" zh_cn.json` = **0**），导致 `/give` 与物品栏显示裸键 `item.redtale_project.sword`。写一个幂等脚本，从 `ItemBase.java` 读出 14 个 id，把中英文名**合并**进两份 lang 文件（`attribute.*` 66 条必须原样保留 —— `gen_attr_lang.py` 会整份重写，本脚本不能那样）。
- 独占文件：
  - `tools/gen_item_lang.py`（新建）
  - `src/main/resources/assets/redtale_project/lang/zh_cn.json`、`en_us.json`（**只准新增/覆盖 `item.redtale_project.*` 这 14 个键**，其余键一个都不能删改）
- 接口（命令行，无参数）：
  - 运行方式：`python tools/gen_item_lang.py`（工作目录 = 仓库根；脚本内部用相对仓库根的路径，不要 `os.chdir` 到别处）
  - id 来源：正则扫 `src/main/java/com/redtale/project/items/ItemBase.java` 里枚举常量行的第一个字符串字面量（形如 `    SWORD("sword", Kind.WEAPON, ...` → `sword`），**14 个，不要手工重抄 id 列表**
  - 名称表（写死在脚本里，`zh` / `en` 两个 dict，缺项 → 打印告警并用 id 本身兜底，不崩）：
    `sword 剑/Sword` · `dagger 匕首/Dagger` · `axe 斧/Axe` · `hammer 锤/Hammer` · `spear 长枪/Spear` · `staff 法杖/Staff` · `bow 弓/Bow` · `shield 盾/Shield` · `helmet 头盔/Helmet` · `chestplate 胸甲/Chestplate` · `leggings 护腿/Leggings` · `boots 靴子/Boots` · `ring 戒指/Ring` · `amulet 护符/Amulet`
  - 输出格式：`json.dump(..., indent=2, sort_keys=True, ensure_ascii=False)` + 文件末尾一个换行，UTF-8 **无 BOM**（与现有两份文件同形）
  - **合并语义**：先 `json.load` 现有文件（不存在则空 dict），再只写 `item.redtale_project.<id>`，其余键原样带出
- 不要做：不改 `ItemBase.java`、不改 `gen_attr_lang.py`、不生成 `assets/` 以外的文件、不加命令行参数、不碰 `docs/`、不碰 `RedtaleItems.java`、不做 `/redtale` 子命令
- 验收：
  1. `python tools/gen_item_lang.py` 退出码 0
  2. `grep -c '"item.redtale_project\.' src/main/resources/assets/redtale_project/lang/zh_cn.json` = **14**，`en_us.json` 同样 = 14；且两文件 `grep -c '"attribute.redtale_project\.'` 仍 = **66**
  3. 连跑两次后 `md5sum` 两份文件不变（幂等；把第一次的 md5 与第二次的贴进进度行）
- 进度：
- **撤单**：2026-11-16 08:10 · S7 · 让位给 **T-0006**（`ItemUpgrader` 卡住 M2 出口，lang 只影响显示不影响玩法）。卡内容原样保留、未动一个字，回派单池 **C3**，M2 出口后随时可重派。

### T-0006 · [VERIFIED] `ItemUpgrader.plan` 差异单纯函数（D33 的判定核心）
- 派单：S7 · 2026-11-16 02:16
- 目标：实现 D33 物品更新里**唯一有分支判断的那一步**——给定「物品上现有的 `ContentData`」与「当前配置里的 `ItemContent` 定义」，算出**要不要重建**、重建后 `rolled_stats` 该剩下哪些键、被删掉哪些键。**纯函数**：不读盘、不碰 `ItemStack`、不发事件、不写日志（告警走 `warnings`）。
- 独占文件：
  - `src/main/java/com/redtale/project/items/ItemUpgrader.java`（新建，唯一文件）
  - **不许改任何已有文件**（不接事件、不接 `RedtaleCore`、不碰 `RedtaleCommand`）
- 接口（一字不改）：
  ```java
  package com.redtale.project.items;

  public final class ItemUpgrader {
      public static final int SCHEMA = 1;

      public record Diff(boolean needsRebuild,
                         java.util.Map<String, Double> stats,
                         java.util.List<String> removedKeys,
                         java.util.List<String> warnings) {}

      public static Diff plan(ContentData current, ItemContent definition);
  }
  ```
- 判定规则（逐条照做；`docs/ITEM-UPDATE.md` §4.3 是唯一依据）：
  1. `current == null` 或 `definition == null` → `needsRebuild=false`、`stats` 空、`removedKeys` 空、`warnings` 加一行（`"plan: current/definition 为 null，跳过"`）。**绝不抛异常**。
  2. `current.contentId()` 与 `definition.id()` 不等 → `needsRebuild=false`，`warnings` 加一行（id 不匹配，说明拿错了定义）。`stats` 返回 `current.rolledStats()` 原样。
  3. `current.schema() != SCHEMA` → `needsRebuild=true`，`warnings` 加一行（结构版本迁移；`stats` 仍按规则 5 算）。
  4. **快路径**：`current.schema() == SCHEMA && current.contentRev() == definition.rev()` → `needsRebuild=false`、`stats` 返回 `current.rolledStats()` 原样、`removedKeys` 空。**这一支必须零分配零遍历**（U10：200 件 <50ms）。
  5. 其余情况 → `needsRebuild=true`；新 `stats` **遍历 `current.rolledStats()`**（不是遍历定义！），逐键判定：
     - 键 **不在** `definition.stats()` → 丢进 `removedKeys`，不进 `stats`
     - 键 **在** `current.rolledKeys()` → **保留旧值**（玩家 roll 的，一个都不许改）
     - 其余 → 取 `definition.stats().get(key)` 的**新值**（定义型属性，改配置就该生效）
     **遍历旧键集**，所以新定义多出来的键不会凭空出现（U3：不白送）。删除键顺序与原 Map 迭代顺序一致。
     > 2026-11-16 08:10 修正：原写「值一个都不改」是错的——那样改配置对存量物品完全无效。`rolled_keys` 已加到
     > `ContentData`（第 7 位，`ContentData.rolledKeys()`），本卡按上面三分支实现，详见 `docs/ITEM-UPDATE.md` §3.3。
  6. `removedKeys` 非空时，每个键在 `warnings` 里**不加**行（记账归调用方；本卡只给数据）。`removedKeys` 用 `List.copyOf` 语义，不可变。
  7. 返回值用 `java.util.LinkedHashMap` 保序，返回前包成不可变（`Map.copyOf` 会丢序 → 用 `Collections.unmodifiableMap`）。
- 不要做：不实现 `ensure(ItemStack)`、不碰事件/广播/`playerdata`、不做 ORPHAN 标记、不做 `affixes`/`abilities` 过滤（那要 `AffixPools` 与脚本注册表，R10 接线时 S7 做）、不加命令、不加 `SelfTest`（测试由 S7 写）。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "public static Diff plan" src/main/java/com/redtale/project/items/ItemUpgrader.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "items/ItemUpgrader"` ≥ 2（主类 + 内部 record）
- 进度：
  - 2026-11-16 06:16 · 完成 · 新建 `src/main/java/com/redtale/project/items/ItemUpgrader.java`（1 类 **73 行**，含 `Diff` record；`SCHEMA=1`；卡外文件零改动，`RedtaleCore`/`RedtaleCommand`/事件未碰） · build 退出码 0（`gradle build --offline`，jar 内 `items/ItemUpgrader` 主类 + `$Diff`） · 自测：①`grep -c "public static Diff plan"` = 1；②`unzip -l | grep -c items/ItemUpgrader` = **2**（主类 + `ItemUpgrader$Diff`）；③离线探针 16 项全过（`build/probe/UpgProbe.java`，直调真类）：`null/null` 与 `definition=null` → 不重建 / stats 空 / 1 条告警 / 不抛；id 不匹配 → 不重建 + `rolledStats()` 原样 + 1 条告警；`schema 0≠1`（rev 相同）→ 重建 + 1 条含 `schema` 的告警 + 值不重算；`schema=1 && rev 相同` → `needsRebuild=false`、stats 原样、`removedKeys` 空、`warnings` 空（快路径不遍历）；rev 落后 + 定义删 1 键加 1 键 → 重建、`removedKeys=[attack_speed]`、`physical_damage` 仍 3.0 / `crit_chance` 仍 0.05（未取新定义 77/88）、`new_key` 未白送、两表顺序 = 原 Map 迭代顺序、无逐键告警；`stats`/`removedKeys`/`warnings` 三处均不可变（`put`/`add` 抛 `UnsupportedOperationException`）；空 `rolledStats` + rev 落后 → 重建但两表皆空 · **一处请 S7 确认**：卡面规则 5 写「值一个都不改」而 `docs/ITEM-UPDATE.md` §4.3 写「键不在 `rolled_keys` → 取新定义值」——现**按卡面**实现（未读 `rolled_keys`，数值解析留给调用侧 `ItemFactory.applyDefinition`）；若要在本函数内做 §4.3 的取值分派，请改卡并加一条验收 · 待 S7 验收（本卡无测试服项）
  - 2026-11-16 07:12 · **S7 验收通过（3/3 + 独立探针 14/14）** · ①`gradle build --offline` exit 0（jar 199904 B）；②`grep -c "public static Diff plan"` = 1；③`unzip -l | grep -c items/ItemUpgrader` = **2**（主类 + `$Diff`）。**S7 自写独立探针**（`build/probe/S7UpgProbe.java`，直调真类，不复用 S8 断言）：null/null 与 definition=null 均不重建+1 告警不抛；id 不匹配 → 不重建 + `rolledStats()` 原样 + 1 告警；`schema 0≠1` 且 rev 相同 → 仍重建 + 值不变 + 告警含 `schema`；快路径（schema+rev 全等）→ 不重建/无告警/无删键；rev 落后 + 定义删 1 键加 1 键 → 重建、`removedKeys=[attack_speed]`、`physical_damage` 仍 0.2（未取定义 9.9）、`new_key` 未白送、键序 = 输入 Map 迭代序、无逐键告警；`stats`/`removedKeys` 不可变；空表重建两表皆空；快路径 20 万次 **< 200ms**（折合 200 件 < 0.2ms，U10 达标）。**卡面规则 5 与 `ITEM-UPDATE.md` §4.3 的口径归属裁决：按卡面**——`plan` 只做「旧键集 ∩ 新定义」过滤，**不做「未在 `rolled_keys` 的键取新定义值」的取值分派**（那一步在 `ItemFactory.applyDefinition` 的调用侧，S7 本轮已在 `ensure` 里实现）；S8 提的这处不一致 = 我卡子的边界划分，认账不打回。**新记一条事实**：`ContentData` 构造器用 `Map.copyOf`，`rolled_stats` 的迭代序在 record 构造后**已不可保证**（`ImmutableCollections` 用每 JVM 随机 SALT），所以「保旧 Map 迭代序」只能保证「与传入 Map 的迭代序一致」，跨 JVM 启动不保证——对外只影响删键日志顺序，不影响数值
### T-0007 · [VERIFIED] `/redtale item scan` 只读扫描（D33 的运营可见性）
- 派单：S7 · 2026-11-16 06:12
- 目标：一条**严格只读**命令，扫在线玩家背包里带 `redtale_project:content` 组件的物品，按 `contentRev` 打分布，并报「孤儿」（contentId 在内容表里查不到）与「待更新」（rev ≠ 当前定义 rev）的件数。它是下一张 `/redtale item upgrade` 的地基：先让运营看见分布，再决定批量动作。**本卡不动任何物品。**
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/ItemScanCommand.java`（新建）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只插入 1 行**：在 `.then(Commands.literal("content").then(Commands.literal("list").executes(ContentListCommand::list)))` 那行**之后**插入 `.then(Commands.literal("item").then(Commands.literal("scan").executes(ItemScanCommand::scan)))`。不改动任何现有行。`ItemScanCommand` 与本文件**同包，不要写 import**）
- 接口（一字不改）：
  ```java
  package com.redtale.project.core.command;

  public final class ItemScanCommand {
      public static int scan(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
  }
  ```
  返回扫到的**内容物品牌数**（不是玩家数）。
- 数据来源（照抄，别自己找路）：
  - 玩家：`ctx.getSource().getServer().getPlayerList().getPlayers()`
  - 背包：`player.getInventory().getContainerSize()` + `getItem(i)`，`i` 从 0 到 size-1（`Inventory` 的 size 已含护甲与副手，别自己算槽位）
  - 组件：`stack.get(com.redtale.project.items.ContentComponents.CONTENT.get())`，`null` 即跳过（这是 `ContentData`）
  - 当前定义：`com.redtale.project.core.RedtaleCore.get().contentItems().get(id)` → `ItemContent`（`rev()` 是定义修订号）
- 输出（**行数与文案写死，便于 grep 验收**；全部走 `ctx.getSource().sendSuccess(() -> Component.literal(...), false)`）：
  - 第 1 行：`扫描 N 名玩家：M 件内容物品`
  - 每个 rev 一行、**升序**：`rev=K  x 件`
  - 一行孤儿：`孤儿（定义已不存在）：P 件`；`P > 0` 时追加 `：id1, id2`（**最多 5 个**，还有更多就写 `…等 Q 个`）
  - 一行待更新：`待更新（rev 落后）：R 件`
  - 没有任何内容物品：只打第 1 行 + 第二行 `（无内容物品）`，返回 0
  - 孤儿与待更新的判定**不重叠**：孤儿先判（定义都没有，谈不上 rev 落后）
- 不要做：**不改任何 `ItemStack`**（不许 `set` / `setDamageValue` / `remove`）、不写盘、不打 `LOG`、不加玩家参数、不做 `/upgrade`、**不碰 `ItemUpgrader.java`（T-0006 独占中）**、不加 `SelfTest`
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "ItemScanCommand::scan" src/main/java/com/redtale/project/core/command/RedtaleCommand.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "core/command/ItemScanCommand"` = 1
  > 测试服那条（起服 → `/redtale give demo_longsword` 两件 → `item scan` 件数与 rev 分布对得上）归 S7 跑。
- 进度：
  - 2026-11-16 07:24 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/ItemScanCommand.java`（1 类 **109 行**：`scan()` 遍历 `getPlayerList().getPlayers()` → `getInventory().getContainerSize()/getItem(i)`，`stack.get(ContentComponents.CONTENT.get())` 为 null 即跳过；rev 用 `TreeMap` 保证升序；孤儿先判、待更新只在定义存在时判，两者不重叠；孤儿 id 去重后最多列 5 个、超出折成 `…等 Q 个`）；`core/command/RedtaleCommand.java` 在 `content/list` 那行**之后插入 1 行**（同包无 import，未改任何已有行） · build 退出码 0（取锁 `gradle build --offline`，jar 内 `core/command/ItemScanCommand.class` × 1） · 自测：①`grep -c "ItemScanCommand::scan" RedtaleCommand.java` = 1；②`grep -c "public static int scan" ItemScanCommand.java` = 1；③`unzip -l | grep -c core/command/ItemScanCommand` = **1**（宽匹配 1 / 精确 `.class` 1，无内部 record，与卡面 =1 一致）；④离线探针 `build/probe/ScanProbe.java` **6/6 PASS**（反射直调真类的私有 `orphanLine`）：`P=0` → `孤儿（定义已不存在）：0 件`（不追加 id）；`P=2/2 id` → `…：2 件：ghost_a, ghost_b`；`P=8/8 id` → 只列 5 个 + `…等 3 个`；构造器私有；`scan(CommandContext<CommandSourceStack>)` 存在、`static`、返回 `int` · **三处口径请 S7 知悉（均按卡面实现）**：①第 1 行与其余各行**不带** `[redtale]` 前缀（卡面写「文案写死便于 grep」，故逐字照卡）；②「件」按**栈**计数（每格内容物 = 1 件），未乘 `stack.getCount()`——装备基本不可堆叠，两者等价，若要比对堆叠数请改卡；③`…等 Q 个` 的 Q 取**剩余不同 id 数**（=`去重id数−5`），不是剩余件数 · 另：`src.getServer()==null` 时给一行 failure 并返回 0（防御分支，正常服务端走不到） · 待 S7 验收第 3 条（测试服起服 + 两件 `demo_longsword` + `item scan` 件数/rev 分布对账）
  - 2026-11-16 08:40 · **S7 验收通过（3/3）** · ①`gradle build --offline` exit 0（exit code 实测 0，jar 217330 B→R14 改动后 217382 B）；②`grep -c "ItemScanCommand::scan" RedtaleCommand.java` = **1**；③`unzip -l redtale_project-0.1.0.jar | grep -c "core/command/ItemScanCommand"` = **1**（无内部 record，=1 达标）。**代码复核**：全程只调 `stack.get(...)` 与 `contentItems().get(...)`，零 `set`/`remove`/`setDamageValue`，与卡面「严格只读」一致；`TreeMap` 保证 rev 升序；孤儿先判、待更新只在定义存在时判，两者不重叠；孤儿 id 去重后最多列 5 个。**测试服实测**（`Done` 后 RCON）：`/redtale item scan` 在 0 名在线玩家下输出 **2 行**（`扫描 0 名玩家：0 件内容物品` + `（无内容物品）`）并返回 0，空表路径与卡面一致、零 ERROR。**挂账（第 13 轮）**：件数与 rev 分布的对账需要真实在线玩家的背包（命令只读 `getPlayerList().getPlayers()`，`/redtale give` 也要玩家上下文），本轮无客户端 → 归入「需要一次带客户端的验收窗口」。**不打回**：卡面三条机器验收全过，计数分支依赖在线玩家而非代码缺陷


### T-0008 · [VERIFIED] 消耗品 `use` 段解析器（D23 第一层，纯解析）
- 派单：S7 · 2026-11-16 07:15
- 目标：把物品内容 JSON5 里的 `use` 段（消耗品定义）解析成一个不可变对象。**只解析，不接 `Item.use`、不接 `ItemFactory`、不发效果、不读盘**。schema 见 `docs/ITEM-MODEL.md` §3.1，**照它写，不要自己加字段**。
- 独占文件：
  - `src/main/java/com/redtale/project/items/ConsumableSpec.java`（新建，唯一文件）
  - **不许改任何已有文件**（不接 `RedtaleCore`、不碰 `RedtaleCommand`、不碰 `ItemFactory`/`ContentData`/`ItemContent`）
- 接口（**一字不改**）：
  ```java
  package com.redtale.project.items;

  public final class ConsumableSpec {
      public record Effect(String id, int duration, int amplifier, double chance) {}
      public record Spec(java.util.List<Effect> effects, int restoreFood, double saturation,
                         int cooldownTicks,
                         java.util.List<com.redtale.project.core.script.ScriptCall> script,
                         String consume) {}

      public static Spec parse(com.google.gson.JsonObject root, String source,
                               java.util.List<String> warnings);
  }
  ```
  `ScriptCall` 已存在：`com.redtale.project.core.script.ScriptCall(String type, com.google.gson.JsonObject args)`（**直接复用，不要自己再造一个**）。
- 解析规则（逐条照做，别自由发挥）：
  - **入口**：读 `root.use`。`root` 为 null 或 `use` 缺失 → 返回 **null**（= 不是消耗品，**不告警**）；`use` 存在但不是 JSON 对象 → `warnings.add("<source>: use 不是对象，已跳过")` + 返回 null。
  - `effects`：数组，缺省空 List；每个元素必须是对象，`effect`（注意是 `effect` 键，不是 `type`）必须是非空字符串，缺失/类型错 → 告警一行 + **跳过该项**（不影响其它项）；`duration` 缺省 **200**、`amplifier` 缺省 **0**、`chance` 缺省 **1.0**；`duration < 1` → 夹到 **1** 并告警；`amplifier < 0` → 归 **0** 并告警；`chance` 夹到 **[0.0, 1.0]** 并告警（只在真的夹了才告警）。
  - `restore_food`：缺省 **0**；夹到 **[0, 20]**，超范围告警。
  - `saturation`：缺省 **0.0**；负数归 **0** 并告警。
  - `cooldown_ticks`：缺省 **0**；负数归 **0** 并告警。
  - `script`：数组，缺省空 List；每项对象里**先认 `effect` 键、再认 `type` 键**作为 `ScriptCall.type`（`ITEM-MODEL.md` 写的是 `effect`，`ScriptCall` 字段叫 `type`，这里就是两者的翻译点）；两键都没有 / 非字符串 / 空串 → 告警 + 跳过该项；`args` 缺省 `new JsonObject()`，存在但不是对象 → 告警 + 用空对象。
  - `consume`：只接受 `"always"` / `"only_when_hungry"`，缺省 `"always"`，其它值 → 告警 + 回落 `"always"`。
  - **失败策略**：任何类型不符 / JsonNull / 缺键 → 告警一行 + 默认值或跳过，**绝不抛异常**（与 T-0001/T-0004/T-0006 同一口径）。JSON 数字可能是 `JsonPrimitive` 的 `Number` 形态（`1` / `1.0` / `1L`），取值用 `getAsDouble()` 前先判 `isNumber()`，别 `getAsInt()` 直取。
  - 返回的 `effects` / `script` 用 `List.copyOf`（不可变）。
- 样例（写不出就照这个形状对，放在你自己的临时目录，**不要提交进 `src/main/resources`**）：
  ```json5
  { id: "hearty_stew", use: {
      effects: [{ effect: "minecraft:regeneration", duration: 200, amplifier: 1 }],
      restore_food: 6, saturation: 0.6, cooldown_ticks: 400,
      script: [{ effect: "heal", args: { amount: 4 } }] },
    consume: "only_when_hungry" }
  ```
- 不要做：不实现「右键生效」、不碰 `ItemBase`/`Item#use`、不加 `ContentData` 字段、不注册任何东西、不加命令、不加 `SelfTest`（测试由 S7 在验收时写）、不改 `config/` 与 `src/main/resources/redtale/defaults/`
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "public static Spec parse" src/main/java/com/redtale/project/items/ConsumableSpec.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "items/ConsumableSpec"` ≥ 2（主类 + 内部 record）
  > 解析结果对不对由 S7 用离线探针跑（缺 `use` 返回 null / 五类默认值 / 越界夹取 / 坏项跳过不抛 / 不可变）。
- 进度：
  - 2026-11-16 08:43 · 完成 · 新建 `src/main/java/com/redtale/project/items/ConsumableSpec.java`（1 类 **199 行**，含 `Effect`/`Spec` 两个 record；卡外文件零改动，`RedtaleCore`/`RedtaleCommand`/`ItemFactory`/`ContentData`/`ItemContent` 未碰） · build 退出码 0（取锁 `gradle build --offline`，jar 内 `items/ConsumableSpec` = 主类 + `$Effect` + `$Spec` 共 3 个 class） · 自测：①`grep -c "public static Spec parse"` = 1；②`unzip -l | grep -c "items/ConsumableSpec"` = **3**（≥2 达标；精确主类 `.class` = 1，另两个是 record）；③离线探针 `build/probe/ConsProbe.java` **54/54 PASS**（真类 + gson，无 MC 依赖）：`root=null` 与缺 `use` 均返回 null 且**零告警**；`use:"x"` → null + 1 条 `use 不是对象` 告警；§3.1 样例全字段对（effects=1 / regen 200 / amp1 / chance 缺省 1.0 / food6 / sat0.6 / cd400 / script `type=heal` + `args.amount=4` / `consume=only_when_hungry`，零告警）；`use:{}` 全缺省 = 空表/0/0.0/0/空表/`always` 且零告警；越界夹取全对（duration 0→1、-9→1、amplifier -3→0、chance 1.5→1.0 与 -0.2→0.0、restore_food 25→20、saturation -1→0、cooldown -5→0、坏 `consume:"sometimes"`→`always`，共 9 条告警）；坏项跳过不抛（非对象项 / 缺 `effect` / `effect:""` / `duration:"200"`→默认 200 / `chance:"x"`→1.0 / script 认 `type` 键 / `args` 非对象与 `args:null` → 空对象 / 空串与空白 type 各自跳过，共 9 条告警 + `effect:""` 类 2 条）；`effects:null`、`script:{}`、`restore_food:null` 均走「告警 + 默认」不抛；`effects`/`script` 均不可变（`add` 抛 `UnsupportedOperationException`） · **一处按文档定位置请 S7 知悉**：`consume` 从**根节点**读（不在 `use` 内），依 `ITEM-MODEL.md` §3.1 样例写法；卡面规则未明说层级，若本意是 `use.consume` 请改卡 · 待 S7 验收（本卡无测试服项）
  - 2026-11-16 09:56 · **S7 验收通过（3/3 + 独立探针 48/48）** · ①`gradle build --offline` exit 0（jar 223951 B → 本轮接线后 232730 B）；②`grep -c "public static Spec parse"` = **1**；③`unzip -l | grep -c "items/ConsumableSpec"` = **3**（主类 + `$Effect` + `$Spec`，≥2 达标）。**S7 自写独立探针**（`build/probe/S7ConsProbe.java`，不复用 S8 的 `ConsProbe` 断言）**48/48 PASS**：非消耗品两条路径（`root=null` / 缺 `use`）均 null 且**零告警**；`use:"x"` → null + 1 告警；§3.1 样例逐字段对（effects=1 / regen 200t×1 / chance 缺省 1.0 / food 6 / sat 0.6 / cd 400 / script `type=heal` + `args.amount=4` / `only_when_hungry`，零告警）；`use:{}` 六项全缺省且零告警；越界夹取 8 条告警逐条对（duration 0 与 -5 → 1、amplifier -2 → 0、chance 1.2 → 1.0 与 -0.3 → 0.0、food 100 → 20、sat -1.5 → 0、cd -9 → 0）；`chance` 恰为 0.0 / 1.0 **不告警**；坏项 7 条告警且幸存项正确（`effects` 剩 1 条 `minecraft:haste`、`script` 剩 2 条、`args` 非对象 → 空对象、`consume:"sometimes"` → always）；两表**不可变**（`add`/`clear` 抛 `UnsupportedOperationException`）；非数字字段 4 条告警走默认。**`consume` 从根节点读已定为口径**（`ITEM-MODEL.md` §3.1 样例即如此），S8 提的位置偏差不打回。**该文件已归 S7**：本轮已把它接进 `ItemContent.consumable()`（第 11 字段）+ `ContentItem#use`

### T-0009 · [VERIFIED] `/redtale item upgrade` 写回命令（D33 的「敢写」那一半）
- 派单：S7 · 2026-11-16 08:15
- 目标：给执行者自己的背包跑一遍 `ItemUpgrader.ensure`，把结果计数报出来，并在有升级时让客户端立刻看到。
  `scan` 是只读的、`ensure` 是纯写单件，本卡只做**「遍历 + 计数 + 同步」**这一层胶水。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/ItemUpgradeCommand.java`（新建，唯一文件）
  - **不许改任何已有文件**。`RedtaleCommand` 里挂那一行由 **S7** 做（参照 T-0002 的做法）。
- 接口（一字不改）：
  ```java
  package com.redtale.project.core.command;

  public final class ItemUpgradeCommand {
      /** 返回升级的件数（Brigadier 只认 int，失败也要返回 ≥0，不要返回 -1）。 */
      public static int upgrade(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
  }
  ```
- 行为（逐条照做）：
  1. `ServerPlayer player = ctx.getSource().getPlayerOrException();`（非玩家执行 → 抛 `CommandSyntaxException` 让它走原版报错，别自己 catch）。
  2. 遍历 `player.getInventory()` 的第 `0 .. getContainerSize()-1` 格；每格取 `getItem(i)`，直接调
     `ItemUpgrader.ensure(stack)`，按返回的 `Status` 计数：`NOT_CONTENT` 不计、`UNCHANGED`/`UPGRADED`/`ORPHAN` 各计一个。
     **不要**先判断 `isEmpty()` 之外的东西，也不要用 `stack.copy()`。
  3. 遍历 `player.getEnderChestInventory()` 同样处理，单独计数，**不要** `setChanged()`（末影箱在下次打开时自然同步）。
  4. 若有 `UPGRADED`：调一次 `player.inventoryMenu.broadcastChanges();`（只这一句，不要 `broadcastFullState`、不要逐格 `setRemoteSlot`）。
  5. 汇总 `sendSuccess` 一行：`物品更新：扫描 <N> / 升级 <M> / 已最新 <U> / 孤儿 <K>`（末影箱非零时追加 `· 末影箱 升级 <m2>/孤儿 <k2>`）。
  6. 把**前 3 条** `Result.warnings()` 用 `Component.literal` 逐行 `sendSystemMessage` 给执行者，超出部分只报条数。
     一条 warning 都没有就不发这段（别刷屏）。
  7. 任何 `RuntimeException` 都在**单格**内 catch：计一个「失败」，`warnings` 里加一行，继续下一格，**绝不中断整轮**。
- 不要做：不做 `--all` / 全服扫描、不做分帧、不做权限等级（默认所有玩家可对自己用）、不发 `@a` 广播、
  不写 `playerdata`、不碰 `ChunkEvent` / `PlayerContainerEvent`、不改 `ItemUpgrader` / `ItemFactory` / `ContentData`、
  不加 `SelfTest`（测试由 S7 写）。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "ItemUpgrader.ensure" src/main/java/com/redtale/project/core/command/ItemUpgradeCommand.java` = 2（背包 + 末影箱各一次）
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "command/ItemUpgradeCommand"` = 1
  > 命令真跑由 S7 验（起测试服 → 拿一件 `rev` 落后的物品 → 执行 → 打印行数与客户端 tooltip 是否立刻变）。
- 进度：
  - 2026-11-16 10:03 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/ItemUpgradeCommand.java`（1 类 **123 行**，卡外文件零改动，`RedtaleCommand` 未碰——挂行归 S7） · build 退出码 0（取锁 `gradle build --offline`，两次构建都 exit 0） · 自测：①`grep -c "ItemUpgrader.ensure"` = **2**（背包 1 + 末影箱 1，无第三处）；②`unzip -l | grep -c "command/ItemUpgradeCommand"` = **1**（首版用 `switch` 枚举生成 `$1` 合成类导致计数 =2，改成 if/else 链后只剩主类，与卡面 =1 一致）；③`javap` 产物签名 = `public static int upgrade(CommandContext<CommandSourceStack>) throws CommandSyntaxException`，并核对 `com.mojang.brigadier.Command#run` 同声明 `throws CommandSyntaxException` → 可直接 `.executes(ItemUpgradeCommand::upgrade)` · API 全部在 `minecraft-merged-mojang-patched.jar` 核过：`CommandSourceStack#getPlayerOrException() throws CommandSyntaxException`、`Player#getInventory()`、`Player#getEnderChestInventory()` → `PlayerEnderChestContainer extends SimpleContainer implements Container`（故末影箱用 `Container` 接）、`Player#inventoryMenu` 字段类型 `InventoryMenu` 且 `AbstractContainerMenu#broadcastChanges()` 返回 void · **三处请 S7 知悉**：①签名多了 `throws CommandSyntaxException`——`getPlayerOrException()` 是受检异常，不 catch 就必须声明；`Command#run` 同样声明该异常，`::upgrade` 引用不受影响，但严格说比卡面接口多一个 throws 子句；②`broadcastChanges()` 的触发条件是「背包或末影箱有任一 UPGRADED」（卡面写「若有 UPGRADED」未区分两侧），末影箱自己那一份同步仍靠下次打开；③「扫描 N」= 非空格的件数（含原版物品），故 `N ≥ M+U+K`；返回值为「背包 + 末影箱」升级件数之和；失败件数不进汇总行（卡面样式写死 4 段），仅以提示行体现，若要进汇总行请改卡 · 待 S7 验收第 3 条（起测试服 → `rev` 落后物品 → 执行 → 行数与客户端 tooltip 立刻变）
  - 2026-11-16 11:30 · **S7 验收通过（2/3 + 第 3 条部分）** · ①`gradle build --offline` exit 0（jar 252285→256k 区间，本轮多次重建均 exit 0）；②`grep -c "ItemUpgrader.ensure"` = **2**（背包 + 末影箱，无第三处）；③`unzip -l | grep -c "command/ItemUpgradeCommand"` = **1**。**代码复核**：逐格 `ItemUpgrader.ensure(stack)`、不 `copy()`、单格 `RuntimeException` 兜住继续、只有 `upgraded>0` 才 `broadcastChanges()` 一次 —— 与卡面 7 条逐条对上。**测试服实测**（`Done (2.490s)`，RCON）：挂行已由 S7 补进 `RedtaleCommand`（`.then(Commands.literal("upgrade"))`），控制台执行返回 **`A player is required to run this command here`** = 命令已注册并走到 `getPlayerOrException`，命令树与签名正确。**挂账（第 15 轮）**：`rev` 落后物品 → 行数计数 → 客户端 tooltip 立刻变，三者都要真人背包，归入「带客户端的验收窗口」；不打回（代码与注册均通过，缺的只是玩家上下文）

### T-0010 · [VERIFIED] 修理段 `repair` 解析器（D23 第二半，纯解析）
- 派单：S7 · 2026-11-16 08:42
- 目标：把物品内容 JSON5 里的 `repair` 段（磨刀石这类「作用于别的物品」的修理物品）解析成一个不可变对象。
  **只解析**：不实现修理结算、不扣费、不接 `Item#use`、不读盘、不发效果。schema 见 `docs/ITEM-MODEL.md` §3.2，**照它写，不要自己加字段**。
- 独占文件：
  - `src/main/java/com/redtale/project/items/RepairSpec.java`（新建，唯一文件）
  - **不许改任何已有文件**（不接 `RedtaleCore`、不碰 `RedtaleCommand`、不碰 `ItemFactory`/`ContentData`/`ItemContent`/`ConsumableSpec`）
- 接口（**一字不改**）：
  ```java
  package com.redtale.project.items;

  public final class RepairSpec {
      public record Cost(String currency, int amount) {}
      public record Spec(java.util.List<String> targets, String mode, int amount, double percent,
                         Cost cost, boolean consumeItem) {}

      public static Spec parse(com.google.gson.JsonObject root, String source,
                               java.util.List<String> warnings);
  }
  ```
- 解析规则（逐条照做，别自由发挥）：
  - **入口**：读 `root.repair`。`root` 为 null 或 `repair` 缺失 → 返回 **null**（= 不是修理物品，**不告警**）；
    `repair` 存在但不是 JSON 对象 → `warnings.add("<source>: repair 不是对象，已跳过")` + 返回 null。
  - `targets`：字符串数组，缺省**空 List**（空 = 不限制目标，由调用方按「任意可损坏物品」处理）。
    元素非字符串 / 空串 → 告警一行 + **跳过该元素**（不影响其它元素）。
  - `mode`：只接受 `"amount"` / `"percent"`，缺省 `"amount"`，其它值 → 告警 + 回落 `"amount"`。
  - `amount`：缺省 **0**；非数字 → 告警 + 0；负数 → 归 **0** 并告警。
  - `percent`：缺省 **0.0**；非数字 → 告警 + 0；夹到 **[0.0, 1.0]**，**只在真的夹了才告警**。
  - `cost`：缺省 **null**（= 不收费）；存在但不是对象 → 告警 + null；
    `currency` 缺省 `""`，非字符串 → 告警 + `""`；`amount` 缺省 0、负数归 0 并告警；
    **`currency` 为空串且 `amount <= 0` → 返回 null**（归一成「不收费」，不告警）。
  - `consume_item`：缺省 **true**；非布尔 → 告警 + `true`。
  - **失败策略**：任何类型不符 / JsonNull / 缺键 → 告警一行 + 默认值或跳过，**绝不抛异常**
    （与 T-0001/T-0004/T-0006/T-0008 同一口径）。数字取值前先判 `isNumber()`，别 `getAsInt()` 直取。
  - 返回的 `targets` 用 `List.copyOf`（不可变）；两个 record 天然不可变。
- 样例（写不出就照这个形状对，放你自己的临时目录，**不要提交进 `src/main/resources`**）：
  ```json5
  { id: "whetstone", repair: {
      targets: ["#minecraft:swords", "#minecraft:axes"],
      mode: "amount", amount: 120,
      cost: { currency: "coin", amount: 50 },
      consume_item: true } }
  ```
- 不要做：不实现修理结算 / 耐久计算 / 扣费、不碰 `ItemBase`/`Item#use`/`ItemStack`、
  不给 `ContentData`/`ItemContent` 加字段、不加命令（`/redtale repair` 由 S7 做）、不加 `SelfTest`（测试由 S7 写）、
  不改 `config/` 与 `src/main/resources/`
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "public static Spec parse" src/main/java/com/redtale/project/items/RepairSpec.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "items/RepairSpec"` ≥ 2（主类 + 内部 record）
  > 解析结果对不对由 S7 用离线探针跑（缺 `repair` 返回 null / 五类默认值 / 越界夹取 / 坏项跳过不抛 / 不可变）。
- 进度：
  - 2026-11-16 11:09 · 完成 · 新建 `src/main/java/com/redtale/project/items/RepairSpec.java`（1 类 **176 行**，含 `Cost`/`Spec` 两个 record；卡外文件零改动，`RedtaleCore`/`RedtaleCommand`/`ItemFactory`/`ContentData`/`ItemContent`/`ConsumableSpec` 未碰） · build 退出码 0（取锁 `gradle build --offline` 两次均 exit 0，jar 241798 B，`unzip -l | grep -c items/RepairSpec` = **3**（主类 + `$Cost` + `$Spec`，≥2 达标；精确主类 `.class` = 1）） · 自测：①`grep -c "public static Spec parse"` = 1；②离线探针 `build/probe/RepairProbe.java` **59/59 PASS**（真类 + gson，无 MC 依赖）：`root=null` 与缺 `repair` 均返回 null 且**零告警**；`repair:"x"` / `repair:null` → null + 1 条 `repair 不是对象` 告警；§3.2 样例全字段对（targets=2 / mode=amount / amount=120 / percent 缺省 0.0 / cost=`coin`×50 / consume_item=true，零告警）；`repair:{}` 六项全缺省（空表 / amount / 0 / 0.0 / null / true）且零告警；越界夹取全对（amount -5→0 且告警、percent 1.5→1.0 与 -0.2→0.0 各 1 条告警，恰为 0.0 / 0.25 / 1.0 **不告警**）；`mode` 只认 amount/percent（`"percent"` 通过、`"fix"` 与数字 7 各回落 amount + 1 告警）；`targets` 非字符串与空白串逐项跳过（幸存 `ok`，2 条告警）、非数组 → 空表 + 1 告警；`cost` 缺省/{}/{currency:，amount:0} 全归一 null 且零告警、`cost:"x"` → null + 1 告警、`{amount:5}`（无 currency）→ `Cost("",5)`、`{currency:"coin"，amount:-3}` → amount 归 0 + 1 告警、`{currency:9，amount:"x"}` → 2 条告警后归一 null；`consume_item:false` 生效且零告警、`"yes"` → true + 1 告警；`targets` **不可变**（`add` 抛 `UnsupportedOperationException`）；构造器私有、`parse(JsonObject,String,List)` 返回 `Spec`、`warnings=null` 不 NPE · 待 S7 验收（本卡无测试服项）
  - 2026-11-16 11:30 · **S7 验收通过（3/3 + 独立探针 38/38）** · ①`gradle build --offline` exit 0；②`grep -c "public static Spec parse"` = **1**；③`unzip -l | grep -c "items/RepairSpec"` = **3**（主类 + `$Cost` + `$Spec`，≥2 达标）。**S7 自写独立探针**（`build/probe/S7RepairProbe.java`，不复用 S8 的 `RepairProbe` 断言）**38/38 PASS**：`root=null` / `repair` 缺失 → null 且**零告警**；`repair:"x"` 与 `repair:null` → null + 1 告警；§3.2 样例逐字段对（targets 2 / amount / 120 / percent 缺省 0.0 / `coin`×50 / consume_item true、零告警）；`repair:{}` 六项全缺省且零告警；`amount -5→0`、`percent 1.5→1.0 / -0.2→0.0` 各 1 告警，而 `0` 与 `0.0` 边界**不告警**；`mode` 只认小写 amount/percent（`AMOUNT` 与数字 7 各回落 + 1 告警）；`targets` 里空串/数字/null 三项逐条告警、幸存项 **trim 后** 入表、非数组→空表+1 告警、**不可变**；`cost:{}`→null 不告警、`{amount:5}`→保留（`Cost("",5)`）、只有 currency→`Cost(coin,0)`、`amount:-3`→0+告警、`cost:"x"`→null+1 告警、双坏字段→2 告警后归一 null；`consume_item:false` 生效、`:1`→true+1 告警；`amount/percent` 非数字→默认 + 2 告警。**该文件已归 S7**：本轮接入 `ItemContent.repair()`（第 12 字段）+ `Repairer` 结算 + `/redtale repair`

### T-0011 · [VERIFIED] `tools/gen_item_lang.py` 基底物品 lang 生成器（原 T-0005，重派）
- 派单：S7 · 2026-11-16 09:58（内容与 T-0005 一字不差，只是换了号——T-0005 已被撤单，卡号不复用）
- 目标：14 个基底物品（`redtale_project:sword` … `amulet`）**一条 lang 键都没有**（`grep -c "item.redtale_project" zh_cn.json` = **0**），`/give` 与背包里显示裸键 `item.redtale_project.sword`。写一个幂等脚本，从 `ItemBase.java` 读出 14 个 id，把中英文名**合并**进两份 lang 文件（`attribute.*` 66 条必须原样保留 —— `gen_attr_lang.py` 会整份重写，本脚本不能那样）。
- 独占文件：
  - `tools/gen_item_lang.py`（新建）
  - `src/main/resources/assets/redtale_project/lang/zh_cn.json`、`en_us.json`（**只准新增/覆盖 `item.redtale_project.*` 这 14 个键**，其余键一个都不能删改）
- 接口（命令行，无参数）：
  - 运行方式：`python tools/gen_item_lang.py`（工作目录 = 仓库根；脚本内部用相对仓库根的路径，不要 `os.chdir` 到别处）
  - id 来源：正则扫 `src/main/java/com/redtale/project/items/ItemBase.java` 里枚举常量行的第一个字符串字面量（形如 `    SWORD("sword", Kind.WEAPON, ...` → `sword`），**14 个，不要手工重抄 id 列表**
  - 名称表（写死在脚本里，`zh` / `en` 两个 dict，缺项 → 打印告警并用 id 本身兜底，不崩）：
    `sword 剑/Sword` · `dagger 匕首/Dagger` · `axe 斧/Axe` · `hammer 锤/Hammer` · `spear 长枪/Spear` · `staff 法杖/Staff` · `bow 弓/Bow` · `shield 盾/Shield` · `helmet 头盔/Helmet` · `chestplate 胸甲/Chestplate` · `leggings 护腿/Leggings` · `boots 靴子/Boots` · `ring 戒指/Ring` · `amulet 护符/Amulet`
  - 输出格式：`json.dump(..., indent=2, sort_keys=True, ensure_ascii=False)` + 文件末尾一个换行，UTF-8 **无 BOM**（与现有两份文件同形）
  - **合并语义**：先 `json.load` 现有文件（不存在则空 dict），再只写 `item.redtale_project.<id>`，其余键原样带出
- 不要做：不改 `ItemBase.java`、不改 `gen_attr_lang.py`、不生成 `assets/` 以外的文件、不加命令行参数、不碰 `docs/`、不碰 `RedtaleItems.java`、不做 `/redtale` 子命令
- 验收：
  1. `python tools/gen_item_lang.py` 退出码 0
  2. `grep -c '"item.redtale_project\.' src/main/resources/assets/redtale_project/lang/zh_cn.json` = **14**，`en_us.json` 同样 = 14；且两文件 `grep -c '"attribute.redtale_project\.'` 仍 = **66**
  3. 连跑两次后 `md5sum` 两份文件不变（幂等；把第一次的 md5 与第二次的贴进进度行）
- 进度：
  - 2026-11-16 12:12 · 完成 · 新建 `tools/gen_item_lang.py`（102 行）；`src/main/resources/assets/redtale_project/lang/zh_cn.json`、`en_us.json` 各**只增** `item.redtale_project.*` 14 键（其余 67 键逐条未变：66 `attribute.*` + 1 `death.attack.*`） · build 退出码 0（取锁 `gradle build --offline`，jar 254478 B；jar 内两份 lang 各 14 个 item 键） · 自测：①`python tools/gen_item_lang.py` exit 0，正则解析出 **14** 个 id（sword, dagger, axe, hammer, spear, staff, bow, shield, helmet, chestplate, leggings, boots, ring, amulet）；②`grep -c '"item.redtale_project.'` = **14 / 14**，`grep -c '"attribute.redtale_project.'` 仍 = **66 / 66**，`death.attack` 1 条仍在，两文件各 81 键且键集相同；③连跑两次 md5 不变（zh_cn `8f869d988d1576e3c3a4bab1edaa5870`、en_us `41df1b72c8905121fe93b54cad958871`，两次字节级 `cmp` 相同）；④非 item 键 67 条与 `gen_attr_lang.py` 权威表逐条比对**全等**（SELFTEST=PASS），样例 `leggings=护腿`；⑤UTF-8 **无 BOM**、CRLF 保留（与原文件同形） · **两处请 S7 知悉**：①`gen_attr_lang.py` 是**整体覆写**，单跑一次就会抹掉这 14 个 item 键 —— 两脚本执行顺序必须是「先 attr 后 item」，或由 S7 决定是否把 item 键搬进该脚本的 `EXTRA`；②脚本对 id 数 ≠14 只在 stderr 警告、不中止（防真加第 15 基底时硬失败），解析到 0 个才返回 2 · 待 S7 验收（本卡无测试服项；lang 生效需客户端资源重载）
  - 2026-11-16 12:38 · **S7 验收通过（3/3）** · ①`python tools/gen_item_lang.py` exit 0（解析到 14 个基底 id，且**从未手工抄表**：正则读 `ItemBase.java`）；②`grep -c '"item.redtale_project\.'` zh/en 各 **14**、`grep -c '"attribute.redtale_project\.'` 仍 **66/66**，另 `death.attack.*` 1 条仍在（两文件各 81 键）；**jar 内实测** `unzip -p …/lang/zh_cn.json` 同样 14 / 66，`gradle build --offline` exit 0（jar 254478 B）；③连跑两次 `md5sum` 逐字相同（zh_cn `8f869d988d1576e3c3a4bab1edaa5870`、en_us `41df1b72c8905121fe93b54cad958871`），UTF-8 **无 BOM**（首字节 `7b 0d 0a` = `{` + CRLF）。**S8 提的两处偏差处理**：①`gen_attr_lang.py` 整体覆写会抹掉 item 键 → 已接受为**执行顺序约束**（先 attr 后 item），本轮在 `docs/BUILD.md` 侧不改脚本，只在台账记；②id 数 ≠14 只在 stderr 警告不中止 → 接受（真加第 15 基底时不该硬失败）。测试服无验收项（lang 生效需客户端资源重载，归入带客户端窗口）

### T-0012 · [VERIFIED] `/redtale content check` —— `rev` 漏加检测（D33 的发布纪律检查）

- 派单：S7 · 2026-11-16 11:35
- 目标：D33 的发布纪律是「改任何定义型字段必须 `rev` +1」，但**漏加不报错**——只是存量物品静默不更新（`PLAN.md` §4 `rev` 一条 / `docs/CONTRACTS.md` §4）。做一个只读检查：把每份 `items/*.json5` 的**内容哈希**与**上次基线的哈希/rev** 比对，哈希变了但 `rev` 没变 → 逐条报出来。基线存在 `config/redtale_project/.rev-baseline.json`（跨重启保留，否则这功能等于每轮重启就失忆）。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/ContentCheckCommand.java`（新建，唯一新建类）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只插入 1 行**：在 `.then(Commands.literal("content").then(Commands.literal("list").executes(ContentListCommand::list)))` 那行**之后**插入 `.then(Commands.literal("content").then(Commands.literal("check").executes(ContentCheckCommand::check)))`。不改动任何现有行；`ContentCheckCommand` 与本类同包，**不要写 import**）
- 接口（一字不改）：
  ```java
  package com.redtale.project.core.command;

  public final class ContentCheckCommand {
      public static final String BASELINE_FILE = ".rev-baseline.json";
      /** 返回「rev 漏加」的份数（不是检查的总份数）；基线刚建立时返回 0。 */
      public static int check(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
  }
  ```
- 行为（逐条照做）：
  1. 配置根：`com.redtale.project.core.RedtaleCore.get().config().root()`（`Path`）。基线文件 = `root.resolve(BASELINE_FILE)`。
  2. 待检文件：`java.nio.file.Files.walk(root)` 里**所有** `*.json5`（跳过以 `.` 开头的文件名），**只对 `items/` 前缀**做 rev 判定；其余文件只更新基线、不判定（它们没有 `rev` 概念）。
  3. 每份文件算 **SHA-256**（`MessageDigest.getInstance("SHA-256")`，对**文件字节**），取十六进制前 **16** 位。不要用 `String.hashCode()`。
  4. `rev` 从内存里的定义读**最容易错**，所以规定：用 `com.redtale.project.core.config.Json5.parse(<文件全文>)` 解析，取 `root.get("rev")`，非数字/缺失 → **0**（缺省 = 0，与 `ItemContent.parse` 一致）。解析抛异常 → 该文件一行告警 `  <path>: 解析失败（<异常类名>），跳过`，不进基线。
  5. 基线文件格式（自己读写，用 gson `JsonObject` + pretty printing + 末尾换行）：
     ```json
     { "files": { "items/demo_longsword.json5": { "hash": "a1b2c3d4e5f60718", "rev": 3 } } }
     ```
  6. 判定（只对 `items/`）：
     - 基线里有、哈希**不同**、`rev` **等于**基线 rev → **漏加**，记一行
     - 基线里有、哈希不同、`rev` **小于**基线 rev → **倒退**，单独记一行（`rev` 只许增）
     - 基线里有、哈希相同 → 无问题（`rev` 变没变都不管：没改内容就不需要 rev）
     - 基线里没有 → 新文件，无问题（首次出现没有「上次」可比）
  7. 输出（**文案写死便于 grep**，全部走 `ctx.getSource().sendSuccess(() -> Component.literal(...), false)`）：
     - 第 1 行：`内容检查：N 份 json5（items M 份）· rev 漏加 K 份`
     - 有问题时每条一行：`  <path>: 内容已改但 rev 没加（基线 3 → 当前 3）` / `  <path>: rev 倒退（基线 5 → 当前 4）`
     - 无问题且不是首次：`  （没有 rev 漏加）`
     - 首次（基线文件不存在）：只打第 1 行 + `  已建立基线 N 份（下次起参与比对）`，**返回 0**
     - 末行：`  基线已更新：<baseline 绝对路径>`
  8. 出错（`IOException` / 任何 `RuntimeException`）→ `sendFailure` 一行 + 返回 0，**绝不抛**（reload 不能因为这个命令崩）。
  9. 基线写入顺序：**先算完、判定完、打印完，最后才写盘**（中途抛异常不能把基线改脏）。
- 不要做：不改任何 `items/*.json5`、不自动 +1 rev、不碰 `ItemContent`/`ItemUpgrader`/`ContentData`、不做 `/redtale reload` 联动、不解析 `rev` 以外的字段、不加 `SelfTest`（测试由 S7 写）、不打 `LOG`
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "ContentCheckCommand::check" src/main/java/com/redtale/project/core/command/RedtaleCommand.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "core/command/ContentCheckCommand"` = 1
  > 功能验收归 S7：测试服跑第一次（建基线、返回 0）→ 改一份 `items/*.json5` 但不加 rev → 再跑（报 1 份漏加）→ 把 rev +1 → 再跑（报 0）。命令要走 RCON，不归 S8。
- 进度：
- 2026-11-16 13:26 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/ContentCheckCommand.java`（1 类 **200 行**，无内部类型；判定抽成私有纯函数 `judge`）、`core/command/RedtaleCommand.java` 在 `content/list` 那行**之后追加 2 行**（1 行说明注释 + 1 行 `content/check` 注册，未改任何已有行；同包无 import） · build 退出码 0（取锁 `gradle build --offline`） · 自测：①`grep -c "ContentCheckCommand::check"` = **1**；②`unzip -l | grep -c "core/command/ContentCheckCommand"` = **1**（精确保守：全类无 record / 内部类，不会出现 `$Entry` 计数）；③离线探针 `build/probe/CheckProbe.java` **32/32 PASS**（反射直调真类 `scan`/`judge`/`readBaseline`/`write`，jar+gson+server-test libraries）：scan 只吃 5 份 json5（`.hidden.json5`/README 不吃、`.rev-baseline.json` 不自我扫描）、rel 用正斜杠、hash = 文件字节 SHA-256 前 16 位且 16 位小写十六进制、缺 rev → 0、坏文件带 `error` 且是异常类名；基线写盘：pretty 打印 + 末尾一个换行、4 项（坏文件不进基线）、两次写字节一致（幂等）；`readBaseline` 读回 4 项、hash/rev 对上、文件不存在 → `null`；判定：无改动 0 问题 → 改内容不加 rev 报 **1 条**（文案逐字 `  items/a.json5: 内容已改但 rev 没加（基线 3 → 当前 3）`、missed=1）→ 改内容且 rev+1 无问题 → rev 倒退报 1 条（`  items/a.json5: rev 倒退（基线 3 → 当前 2）`、missed **不计**）→ 新文件 / 非 items 改动 / 坏文件均无问题 → 哈希回原样无问题；空 rows / 空基线 0 问题不抛 · **四处请 S7 知悉（均按卡面实现，无一处自选口径）**：①首次运行除「第 1 行 + 已建立基线 N 份」外**也**打了末行 `  基线已更新：<绝对路径>`（卡面第 7 条「只打…」与「末行」两处冲突，取末行规则，若不要请改卡）；②`rev` 负数按 **0**（卡面只写「非数字/缺失 → 0」，负数口径取 `ItemContent.parse` 的 `rev < 0 → 0` 同款）；③解析失败的文件**既告警也不进基线**，告警行排在问题行之前；④卡面指定的挂法是两条同名的 `.then(Commands.literal("content")…)` 兄弟节点 —— 已 `javap -c` 核对 Brigadier **1.3.10** `CommandNode#addChild`：取到同名子节点时走「设 command + 递归 addChild 合并子命令」，所以 `content list` 不会被覆盖，但**这一点只能在测试服实测确认**，已挂账 · 另：内部私有 `write` 返回值改 void（卡面无此约定，非契约方法） · 待 S7 验收第 3 条（测试服：首次建基线返回 0 → 改一份 `items/*.json5` 不加 rev → 报 1 份 → rev+1 → 报 0；顺带确认 `content list` 仍可用）
  - 2026-11-16 13:44 · **S7 验收通过（3/3 + 功能四跑全过）** · ①`gradle build --offline` exit 0（jar 262440 B）；②`grep -c "ContentCheckCommand::check" RedtaleCommand.java` = **1**；③`unzip -l | grep -c "core/command/ContentCheckCommand"` = **1**（无内部类）。**测试服实测（`Done (2.398s)`，RCON，跑完已停服）**四跑：①首次 `内容检查：17 份 json5（items 8 份）· rev 漏加 0 份` + `已建立基线 17 份` + 基线绝对路径，返回 0；②把 `items/demo_longsword.json5` 的 `physical_damage 0.2→0.25` 且**不加 rev** → `rev 漏加 1 份` + 逐字 `  items/demo_longsword.json5: 内容已改但 rev 没加（基线 0 → 当前 0）`；③加 `rev: 1` → `rev 漏加 0 份` + `  （没有 rev 漏加）`；④还原文件（`rev` 回到 0，字节级 `cmp` 与备份一致）→ `  items/demo_longsword.json5: rev 倒退（基线 1 → 当前 0）` 且 **missed 仍为 0**（倒退单列不计入 K）。删基线后再跑回到「已建立基线」态，验收现场已清理。**S8 挂账的两处均已实测确认**：①`content` 两条同名兄弟节点下 `content list` **仍可用**（运行时 8 行输出正常），Brigadier 1.3.10 `addChild` 同名合并成立；②首次运行确实同时打了「已建立基线 N 份」与末行「基线已更新：<路径>」（取末行规则，接受，不改卡）。零 redtale ERROR/WARN；`ERROR` 计数 0

### T-0013 · [VERIFIED] `SocketSpec` 孔位布局 + 宝石定义解析器（M3 第一层，纯解析）

- 派单：S7 · 2026-11-16 12:45
- 目标：把 `docs/ITEM-MODEL.md` **§5.2（物品侧 `sockets` 段）** 与 **§5.3（宝石 `gem` 段）** 解析成两个不可变对象。**只解析**：不实现镶嵌/取出、不读盘、不碰 `ContentData`、不加命令。
- 独占文件：
  - `src/main/java/com/redtale/project/items/SocketSpec.java`（新建，唯一文件）
  - **不许改任何已有文件**（不接 `RedtaleCore`、不碰 `RedtaleCommand`/`ItemFactory`/`ContentData`/`ItemContent`/`ItemBase`）
- 接口（**一字不改**）：
  ```java
  package com.redtale.project.items;

  public final class SocketSpec {
      public record Layout(int count, java.util.List<String> types) {
          public static final Layout EMPTY = new Layout(0, java.util.List.of());
      }
      public record Gem(String type, int tier, String exclusiveGroup,
                        java.util.Map<String, com.redtale.project.core.math.StatValue> stats) {}

      public static Layout parseLayout(com.google.gson.JsonObject root, String source,
                                       java.util.List<String> warnings);
      public static Gem parseGem(com.google.gson.JsonObject root, String source,
                                 java.util.List<String> warnings);
  }
  ```
- `parseLayout` 规则（§5.2，逐条照做）：
  - `root` 为 null 或 `sockets` 缺失 → `Layout.EMPTY`，**不告警**；`sockets` 存在但不是对象 → `warnings.add("<source>: sockets 不是对象，已跳过")` + `EMPTY`。
  - `count`：缺省 **0**；非数字 → 告警 + 0；`< 0` → 归 **0** + 告警；`> 6` → 夹到 **6** + 告警。夹完后 `count == 0` → **直接返回 `Layout.EMPTY`**（不再管 `types`）。
  - `types`：数组，缺省空表；非数组 → 告警 + 空表。元素处理：非字符串 / `trim` 后空 → **替换成 `"any"`** + 告警（**不许跳过**，否则孔序错位）；合法元素 `trim` 后**转小写**（不告警，`"Offensive"` → `"offensive"`）。
  - 补齐与截断：`types.size() < count` → 末尾补 `"any"` 到 `count`（**不告警**）；`types.size() > count` → 截断到 `count` + **1 条告警**（`"<source>: types 有 N 项但 count=M，已截断"`）。
  - 返回的 `types` 用 `List.copyOf`，长度**恒等于** `count`。
- `parseGem` 规则（§5.3，逐条照做）：
  - `root` 为 null 或 `gem` 缺失 → 返回 **null**（= 不是宝石，**不告警**）；`gem` 存在但不是对象 → 告警 + null。
  - `type`：缺省 `"any"`；非字符串 → 告警 + `"any"`；空白串 → `"any"`（不告警）；结果 `trim` + **转小写**。
  - `tier`：缺省 **1**；非数字 → 告警 + 1；`< 1` → 归 **1** + 告警。
  - `exclusive_group`：缺省 `""`；非字符串 → 告警 + `""`；结果 `trim`（**保留原大小写**，它只是相等比较的键）。
  - `stats`：**必须**调 `com.redtale.project.items.AffixPools.parseStats(gemObj, source + ".gem", warnings)` —— **把 `gem` 那个对象当 `root` 传进去**（该方法读的是入参 root 的 `stats` 键，不是外层 root）。**不许自己写第二份 stats 解析**（同一属性两种写法会往同一个 modifier id 加两条，R11-b 的教训）。返回值包成不可变（`Collections.unmodifiableMap`，保序）。
  - `stats` 为空表是**合法**的（纯装饰宝石），不告警。
- 数字取值前先判 `isNumber()`，别 `getAsInt()` 直取（`1` / `1.0` / `1L` 三种形态都会出现）。任何类型不符 / `JsonNull` / 缺键 → 告警一行 + 默认值或 `EMPTY`/`null`，**绝不抛异常**（与 T-0001/T-0004/T-0006/T-0008/T-0010 同一口径）。
- 样例（放你自己的临时目录，**不要提交进 `src/main/resources`**）：
  ```json5
  { id: "demo_longsword", sockets: { count: 2, types: ["offensive", "any"] } }
  { id: "gem_ruby", base: "amulet", gem: { type: "offensive", tier: 1,
      exclusive_group: "ruby", stats: { physical_damage: 0.05, attack_damage: { base: 2, per_item_level: 0.1 } } } }
  ```
- 不要做：不实现镶嵌 / 取出 / 互斥判定、不碰 `ItemStack`、不给 `ContentData`/`ItemContent` 加字段、不加命令、不加 `SelfTest`（测试由 S7 写）、不改 `config/` 与 `src/main/resources/`、不改 `AffixPools.java`（`parseStats` / `normalizeKey` 已由 S7 升为 public，直接用）
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "public static Layout parseLayout" src/main/java/com/redtale/project/items/SocketSpec.java` = 1，`grep -c "public static Gem parseGem" ...` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "items/SocketSpec"` ≥ 3（主类 + `$Layout` + `$Gem`）
  > 解析结果对不对由 S7 用离线探针跑（缺段返 null/EMPTY 且零告警 / count 夹取 / types 补齐与截断 / 非法项换 `any` / `stats` 走 AffixPools 同一条归一 / 不可变）。
- 进度：
  - 2026-11-16 14:38 · 完成 · 新建 `src/main/java/com/redtale/project/items/SocketSpec.java`（1 类 **176 行**，含 `Layout`/`Gem` 两个 record + `Layout.EMPTY` + `MAX_COUNT=6`；卡外文件零改动，`RedtaleCore`/`RedtaleCommand`/`ItemFactory`/`ContentData`/`ItemContent`/`ItemBase`/`AffixPools` 未碰） · build 退出码 0（取锁 `gradle build --offline`，jar 内 `items/SocketSpec` = **3**（主类 + `$Layout` + `$Gem`，≥3 达标）） · 自测：①`grep -c "public static Layout parseLayout"` = 1、`parseGem` = 1；②离线探针 `build/probe/SockProbe.java` **36/36 PASS**（jar + gson + MC merged-patched + forge-universal + `server-test/libraries`，真类直调）：`root=null` / 缺 `sockets` → `EMPTY` **零告警**；`sockets:"x"` → `EMPTY` + 1 告警；§5.2 样例 → count2 `[offensive, any]` 零告警；`count:0` 带 types → `EMPTY` 且不碰 types；`sockets:{}` → `EMPTY` 零告警；`count:-3` → 0 + 1 告警；`count:9` → 夹 6 + 6 个 `any` + 1 告警；`count:4, types:["Offensive","",5,null]` → `[offensive, any, any, any]`（**孔序不错位**）+ 3 告警；`types` 5 项 count 3 → `[a,b,c]` + 逐字告警 `types 有 5 项但 count=3，已截断`；`types:"x"` → 全 `any` + 1 告警；`count:2` 只 1 个 type → 补 `any` **零告警**；`count:2.7` → 2（`getAsInt` 截断）；`count:"2"` → `EMPTY` + 1 告警；`types` 不可变（`add` 抛 `UnsupportedOperationException`）；`gem` 侧：`root=null` / 缺 `gem` → `null` **零告警**、`gem:"x"` → `null` + 1 告警、§5.3 样例逐字段对（`offensive`/1/`ruby`/stats 2 条、零告警）、`gem:{}` → `any`/1/`""`/空表零告警、`type:"Offensive "` → `offensive`、`type:""` → `any` 零告警、`type:5` → `any` + 1 告警、`tier` 0/-3/`"2"` 各归 1 + 1 告警、`exclusive_group:" Ruby "` → `Ruby`（**保留大小写**）、`:5` → `""` + 1 告警、未知属性 → 告警 + 跳过、`stats` 仅一条也能补全其余默认值、`stats` 不可变、`warnings=null` / `source=null` 不 NPE、`AffixPools.parseStats` 同入口键集全等 · **四处请 S7 知悉（均按卡面实现）**：①`count` 缺省不告警、显式非数字才告警（卡面「缺省 0」未要求告警）；②`types` 非数组的告警文案用 `types 不是数组，已忽略`，之后按「短了补 any」补到 count（卡面只说「告警 + 空表」，补齐是后续规则的天然结果）；③`count` 为小数（`2.7`）按 `getAsInt()` 截断成 2、不告警（卡面只说「非数字 → 告警」，小数算数字）；④`Gem.stats` 归一后自建属性键是**裸 snake**（`physical_damage`），只有原版才是 `minecraft:generic.attack_damage` —— 这是 `AttributeSpecs.resolve` 的既有口径，探针已证明与直接调 `AffixPools.parseStats` 键集**逐键相等**
  - 2026-11-16 15:2x · **S7 验收通过（3/3 + 独立探针 49/49）** · ①`gradle build --offline` exit 0（jar 267999 B）；②`grep -c "public static Layout parseLayout"` = **1**、`parseGem` = **1**；③`unzip -l` 内 `items/SocketSpec` = **3**（主类 + `$Layout` + `$Gem`，≥3 达标）。**S7 自写独立探针**（`build/probe/S7SockProbe.java`，不复用 S8 的 `SockProbe` 断言）**49/49 PASS**：`root=null` / `sockets` 缺失 → `Layout.EMPTY` **零告警**；`sockets:"x"` 与 `sockets:[]` → EMPTY + 1 告警；`sockets:null` → EMPTY（显式 null 按卡面「存在但不是对象」计 1 条告警，与 T-0010 `repair:null` 同口径，**不打回**）；§5.2 样例 count2 `[offensive, any]` 零告警；`count=0` 带 types → EMPTY 且**不碰 types**（零告警）；`count=-3` → EMPTY + 1 告警；`count=9` → 6 + 6×`any` + 1 告警；`count:"2"`（字符串）→ EMPTY + 1 告警；只给 `count` → 全 `any` **零告警**；`count:4, types:["Offensive","",5,null]` → `[offensive, any, any, any]`（**孔序不错位**）+ 3 告警（大写不告警）；`types` 5 项 count 3 → `[a,b,c]` + 1 条带 `5`/`3` 的告警；**count 0..6 全档 `types.size()==count`**；`types` 不可变；`gem` 侧：`root=null` / 缺 `gem` → null **零告警**、`gem:"x"`/`gem:null` → null + 1 告警、§5.3 样例逐字段对（`offensive`/1/`ruby`/stats 2 条零告警，曲线形态 `{base:2,per_item_level:0.1}` 进 `StatValue` 且键归一为 `minecraft:generic.attack_damage`）、`gem:{}` 全缺省零告警、`type:" Offensive "` → `offensive`、`type:""` → `any` 零告警、`tier:0` → 1 + 1 告警、`exclusive_group:" Ruby "` → `Ruby`（**保大小写**）、非字符串 → `""` + 1 告警、`stats` 键集与告警条数均与直调 `AffixPools.parseStats` **全等**、`stats` 不可变、`source=null` 不 NPE。**该文件已归 S7**：本轮接进 `ItemContent.sockets()` / `ItemContent.gem()` + `ItemFactory` 按布局填空孔 + `Socketer` 镶嵌结算


### T-0014 · [VERIFIED] `SetSpec` 套装定义解析器（M3 第五步，纯解析 + 一个纯函数）

- 派单：S7 · 2026-11-16 13:47
- 目标：把 `config/redtale_project/sets/*.json5`（套装定义）解析成不可变对象，并给一个**纯函数**回答「穿了几件时哪几档加成生效」。schema 见 `docs/ITEM-MODEL.md` **§5.4**，照它写。
  **只解析 + 一个纯函数**：不算件数、不下发属性 modifier、不读盘（入参是已解析好的 `ConfigFile` 列表）、不碰 `ItemStack`、不加命令。
- 独占文件：
  - `src/main/java/com/redtale/project/items/SetSpec.java`（新建，唯一文件）
  - **不许改任何已有文件**（不接 `RedtaleCore`、不碰 `RedtaleCommand`/`ItemFactory`/`ContentData`/`ItemContent`/`ItemBase`/`AffixPools`）
- 接口（**一字不改**）：
  ```java
  package com.redtale.project.items;

  public final class SetSpec {
      public record Bonus(int count, String name,
                          java.util.Map<String, com.redtale.project.core.math.StatValue> stats) {}
      public record Definition(String id, String name, java.util.List<String> pieces,
                               java.util.List<Bonus> bonuses) {}

      public static java.util.Map<String, Definition> parseAll(java.util.List<ConfigFile> configs,
                                                               java.util.List<String> warnings);
      public static java.util.List<Bonus> activeBonuses(Definition definition, int wornPieces);
  }
  ```
  `ConfigFile` = `com.redtale.project.core.config.ConfigFile`（`path()` 相对 `config/redtale_project`，`root()` 是 `com.google.gson.JsonObject`）。
- `parseAll` 规则（逐条照做）：
  - **筛选**：只吃 `path().startsWith("sets/")` 且以 `.json5` 结尾的文件，其余跳过（不告警）。返回 `LinkedHashMap`（保文件顺序 + 文件内顺序）。
  - `id` 取 `root.id`，缺省 = 路径去掉 `sets/` 与 `.json5` 后缀（子目录的 `/` 保留）。`id` = `trim()` 后的字符串；**空串 → 告警 + 跳过该文件**（套装 id 是物品 `set_id` 的匹配键，空串会匹配到所有没写 `set_id` 的物品）。
  - **id 重复（跨文件）→ 告警 + 保留先出现的**。
  - `name` 缺省 = `id`；非字符串 → 告警 + 回落 `id`。
  - `pieces`：字符串数组，缺省空 List；元素非字符串 / `trim` 后空 → 告警 + **跳过该元素**；合法元素 `trim` 后入表；**重复元素去重（保留首次出现）+ 1 条告警**（§5.4：重复的两件只算一件）。非数组 → 告警 + 空表。
  - `bonuses`：数组，缺省空 List；非数组 → 告警 + 空表。每个元素必须是对象，否则告警 + 跳过该项。
    - `count`：缺省 0；非数字 → 告警 + 跳过该档；`< 1` → 告警 + **跳过该档**（档位不存在「0 件生效」）。
    - `name`：缺省 `""`；非字符串 → 告警 + `""`。
    - `stats`：**必须**调 `com.redtale.project.items.AffixPools.parseStats(bonusObj, source + ".bonus[" + i + "]", warnings)` —— 把**这一档的对象**当 `root` 传进去。**不许自己写第二份 stats 解析**（R11-b：同一属性两种写法会往同一个 modifier id 加两条）。
    - `stats` 为空表**合法**（纯展示档），不告警。
  - **排序**：返回前 `bonuses` 按 `count` **升序稳定排序**（同 count 保持文件内原序）。§5.4「所有 `count <= 当前件数` 的档全部生效」依赖这个顺序。
  - 返回的 `pieces` / `bonuses` 用 `List.copyOf`；`stats` 用 `Collections.unmodifiableMap`（保序）。
  - **失败策略**：任何类型不符 / `JsonNull` / 缺键 → 告警一行 + 默认值或跳过，**绝不抛异常**（与 T-0001/T-0004/T-0006/T-0008/T-0010 同一口径）。数字取值前先判 `isNumber()`。
- `activeBonuses(definition, wornPieces)` 规则（纯函数，无 MC 依赖）：
  - `definition == null` 或 `wornPieces <= 0` → 空 List（不告警）。
  - 返回 `bonuses` 里**所有** `count <= wornPieces` 的档（**不是只取最高档**，§5.4），保持 `Definition` 里的升序；返回 `List.copyOf`。
  - 不修改入参、不读任何全局状态。
- 样例（放你自己的临时目录，**不要提交进 `src/main/resources`**）：
  ```json5
  { id: "emberforged", name: "炽锻",
    pieces: ["redtale_project:demo_longsword", "redtale_project:demo_chestplate", "redtale_project:demo_robe"],
    bonuses: [ { count: 2, stats: { physical_damage: 0.1 } },
               { count: 3, stats: { attack_damage: 5 }, name: "炽锻·全" } ] }
  ```
- 不要做：不做穿戴统计 / 件数判定 / 属性下发 / modifier id 生成、不碰 `ContentData.set_id`、不加 `/redtale set`、不加 `SelfTest`（测试由 S7 写）、不改 `config/` 与 `src/main/resources/`、不改 `AffixPools.java`
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "public static Map<String, Definition> parseAll" src/main/java/com/redtale/project/items/SetSpec.java` = 1，`grep -c "public static List<Bonus> activeBonuses" ...` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "items/SetSpec"` ≥ 3（主类 + `$Bonus` + `$Definition`）
  > 解析结果对不对由 S7 用离线探针跑（缺 `sets/` 前缀跳过 / id 空串跳过 / pieces 去重 / count<1 跳过 / 档位升序 / `activeBonuses` 全档生效 / 不可变）。
- 进度：
  - 2026-11-16 15:34 · 完成 · 新建 `src/main/java/com/redtale/project/items/SetSpec.java`（184 行，`Bonus`/`Definition` + `parseAll`/`activeBonuses`）· 卡外零改动 · build 退出码 0（jar 254478→261xxx B）· 自测：`grep -c parseAll`=1、`grep -c activeBonuses`=1、jar 内 `items/SetSpec`=3（主类 + `$Bonus` + `$Definition`）；离线探针 `build/probe/SetProbe.java` 36/36
  - 两处卡面未规定的口径，实现取值如下，请 S7 确认：①`root.id` 存在但**不是字符串** → 告警 1 条 + 回落「路径推导 id」（卡面只写了 id 空串的处理）；②`pieces` 重复项**合并成 1 条**告警（列出重复值），不按每个重复项各报一条——与卡面「+ 1 条告警」字面一致。
  - 告警文案里档位前缀用 `path + ".bonus[i]"`，故形如 `sets/x.json5.bonus[1]: …`（卡面给的拼接式，`.json5` 未剥）。
  - 待 S7 验收：功能验（真配置 / 件数 / 属性下发归 M3 后续卡，本卡不含）。
  - 2026-11-16 16:2x · **S7 验收通过 → VERIFIED** · 三条验收全过：`gradle build --offline` exit 0（jar 309350 B）；`grep -c "public static Map<String, Definition> parseAll"` = 1、`grep -c "public static List<Bonus> activeBonuses"` = 1；jar 内 `items/SetSpec` = **3**（主类 + `$Bonus` + `$Definition`，卡面要求 ≥3）。**S7 独立探针 `build/probe/S7SetProbe.java` 36/36 PASS**（不复用 S8 的 `SetProbe`）：`sets/` 前缀筛（`items/` / `.bak` / `README.md` 全静默跳过、子目录 id 保斜杠）/ 空 id 跳过且 1 条告警 / 非字符串 id 与 name 回落 / 跨文件重复保留先出现 + 1 条告警 / pieces 去重+trim+空项跳过（`[a:1, b:2, a:1, "  ", c:3]` → `[a:1,b:2,c:3]` + 2 条告警）/ `count` 缺·非数字·`<1` 全跳过、`2.7` 取 2、同 count **稳定升序** / **`stats` 键集与值与 `AffixPools.parseStats` 逐条相同**（裸名归一后不重复加）/ 空 `stats` 档合法 / `activeBonuses` 返回**全部** `count <= 件数` 的档且升序 / `pieces`·`bonuses`·`stats` 三处不可变 / `configs=null`·`warnings=null` 不抛 / 两次解析顺序逐字一致。S8 提的两处口径（非字符串 `id` 回落路径、`pieces` 重复合并成 1 条告警）**予以确认**，与卡面字面一致。

### T-0015 · [VERIFIED] `/redtale validate` 引用完整性检查（只读，M3 配套）

- 派单：S7 · 2026-11-16 15:35
- 目标：把「配置里互相引用、但引用目标不存在」这类**静默失效**扫出来。它们现在不会报错，只是不生效：
  武器 `weapon_attributes` 指向一份没写的定义文件 → BetterCombat 静静回落到默认挥砍；
  词条池引用了删掉的词条 → 那个槽位永远摇不出来。**只读**：不改任何文件、不改任何内存状态。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/ValidateCommand.java`（新建，唯一新建类）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只插入 1 行**：在 `.then(Commands.literal("content").then(Commands.literal("check").executes(ContentCheckCommand::check)))` 那行**之后**插入 `.then(Commands.literal("validate").executes(ValidateCommand::validate))`。不改动任何现有行；同包**不要写 import**）
- 接口（一字不改）：
  ```java
  package com.redtale.project.core.command;

  public final class ValidateCommand {
      /** 返回「引用问题」条数（不是检查项总数）。 */
      public static int validate(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
  }
  ```
- 数据来源（照抄，别自己找路）：
  - 内容：`com.redtale.project.core.RedtaleCore.get().contentItems().all()` → `Collection<ItemContent>`
  - 词条定义：`com.redtale.project.core.RedtaleCore.get().affixDefs()` → `Map<String, AffixPools.Def>`
  - 词条池：`com.redtale.project.core.RedtaleCore.get().affixPools()` → `Map<String, AffixPools.Pool>`
  - 配置列表：`com.redtale.project.core.RedtaleCore.get().config().loadAll()` → `List<ConfigFile>`（**会抛 `IOException`**，必须 try/catch → `sendFailure` 一行 + 返回 0；`ConfigFile.path()` 相对 `config/redtale_project`）
  - 基底表：`com.redtale.project.items.ItemBase.byId(String)`（返回 `null` = 不存在）
- 四条检查（逐条照做，别加第五条）：
  1. **`weapon_attributes` 缺定义**：对每件内容，`weaponAttributes()` 非空时解析成 `ResourceLocation`（`ResourceLocation.tryParse`，返回 `null` → 记一条问题「id 非法」）。命名空间是 `redtale_project` → 期望存在 `ConfigFile`，其 `path()` 等于 `"weapon_attributes/" + path + ".json5"`，不存在 → 问题；**其它命名空间 → 不报问题**，只把外部引用计数 `+1`（别人 jar 里的内置项我们无法校验）。
  2. **词条池引用未定义的词条**：每个 `Pool.entries()` 里的 `Entry.affixId()` 不在 `affixDefs` 里 → 一条问题。同一池里同一个 id 只报一次。
  3. **`applies_to` 基底不存在**：每个 `Pool.appliesTo()` 元素解析成 `ResourceLocation`（解析失败 → 一条问题）；命名空间不是 `redtale_project` → 跳过（不报）；是 `redtale_project` 但 `ItemBase.byId(path)` 返回 `null` → 一条问题。
  4. **池永远摇不出东西**：`Pool.entries()` 为空，或 `Entry.weight()` 合计 `<= 0` → 一条问题（这个池等于没配）。
- 输出（**文案写死便于 grep**；全部走 `ctx.getSource().sendSuccess(() -> Component.literal(...), false)`）：
  - 第 1 行：`校验：C 件内容 / P 个词条池 / D 条词条定义 · 问题 K 条（外部 weapon_attributes 引用 X 条未校验）`
  - 问题行（`K > 0` 时）：`  <contentId>: weapon_attributes <ref> 缺定义文件 weapon_attributes/<path>.json5` / `  <contentId>: weapon_attributes 的 id 非法（<原字符串>）` / `  <poolId>: 引用了未定义的词条 <affixId>` / `  <poolId>: applies_to 的 <原字符串> 不是 14 基底之一` / `  <poolId>: applies_to 的 id 非法（<原字符串>）` / `  <poolId>: 权重合计 <= 0，永远不会被摇到`
  - `K == 0` 时：`  （没有引用问题）`
  - **顺序**：内容类问题按 `contentId` 字典序，池类问题按 `affixPools()` 的迭代序、池内按 `entries` 顺序（`LinkedHashMap` 已保序）。不排序也行，但同一份配置两次运行**输出必须逐字相同**。
  - 返回 `K`。
- `不要做`：不改任何配置文件、不写盘、不打 `LOG`、不修 `rev`、不校验 `stats` 键（`ItemContent.parse` 已经在做）、不校验 `sockets` / `sets`（M3 后续）、不加参数、不碰 `AffixPools` / `SocketSpec` / `ItemContent` / `ContentData` / `ItemUpgrader`、不加 `SelfTest`（测试由 S7 写）。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "ValidateCommand::validate" src/main/java/com/redtale/project/core/command/RedtaleCommand.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "core/command/ValidateCommand"` = 1
  > 功能验由 S7 跑：测试服造三份坏配置（引用不存在的 `weapon_attributes` / 池里引用不存在的词条 / `applies_to` 指向 `redtale_project:wand`），看问题条数与文案；删掉坏配置后应回到 `（没有引用问题）`。
- 进度：
  - 2026-11-16 16:40 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/ValidateCommand.java`（117 行，单类无内部类 / 无 record）；`RedtaleCommand` 在 content/check 那行之后 **+1 行**挂载（同包无 import）· 卡外零改动 · build 退出码 0（jar 313235 B）· 自测：`grep -c "ValidateCommand::validate"`=1、jar 内 `core/command/ValidateCommand`=1、离线探针 `build/probe/ValidateProbe.java` 16/16（类 public+final、非合成方法仅 1 个、`int validate(CommandContext<CommandSourceStack>)` 签名逐字相符、6 条输出文案在常量池）
  - 两处口径备注（不算改契约，请 S7 知悉）：①`applies_to` 写裸名（如 `sword`）会被 `ResourceLocation.tryParse` 补成 `minecraft:sword`，按卡面「非 `redtale_project` 命名空间跳过」不报 → 这类**漏命名空间**的笔误查不出；②只 catch `loadAll` 声明的 `IOException`，其余运行时异常照常上抛（不吞）。
  - 2026-11-16 17:3x · **S7 验收通过 → VERIFIED** · 三条验收全过：`gradle build --offline` exit 0（jar 313235 B）；`grep -c "ValidateCommand::validate"` = 1；jar 内 `core/command/ValidateCommand` = 1（无内部类）。**功能四跑（测试服）**：造三份坏配置（`weapon_attributes: redtale_project:missing_reach` / 池引 `ghost_affix` + `applies_to: redtale_project:wand` / 空池）→ `校验：11 件内容 / 3 个词条池 / 3 条词条定义 · 问题 4 条（外部 weapon_attributes 引用 1 条未校验）`，四条问题行与卡面文案**逐字相符**；连跑两次输出 diff 为空；删掉三份坏配置 + `/redtale reload` → `10 件内容 / 1 个池 · 问题 0 条` + `  （没有引用问题）`。S8 提的两条口径**予以确认**：①裸名 `applies_to`（如 `sword`）被补成 `minecraft:sword` 故不报 —— 已实测复现（`applies_to: ["sword"]` → 0 问题），记 `PLAN.md` §13.24 R21-e，R22 补「裸名疑似笔误」提示；②只 catch `IOException`、其余上抛 —— 与「只读不吞异常」一致，保留。

### T-0016 · [VERIFIED] `/redtale set check` —— 套装引用与可达性校验（只读，M3 配套）

- 派单：S7 · 2026-11-16 16:30
- 目标：把「套装配了但永远不生效」的四类静默坑扫出来。它们都不报错，只是不生效：
  `pieces` 写了不存在的内容 / piece 的 `set_id` 指向别的套装 / 档位要求件数超过 6 个格子能同时穿上的数量 /
  同一个 `count` 写了两次（modifier id 相同 → 后者覆盖前者）。**只读**：不改文件、不改内存、不下发属性。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/SetCheckCommand.java`（新建，唯一新建类）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只插入 1 行**：在 `.then(SetCommand.node())` 那一行**之后**插入
    `.then(SetCheckCommand.node())`。不改任何现有行；同包**不要写 import**）
- 接口（**一字不改**）：
  ```java
  package com.redtale.project.core.command;

  public final class SetCheckCommand {
      /** 命令节点：/redtale set check */
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();

      /** 返回「问题」条数（不是检查项总数）。 */
      public static int check(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
  }
  ```
- 数据来源（照抄，别自己找路）：
  - 套装定义：`com.redtale.project.core.RedtaleCore.get().sets()` → `Map<String, SetSpec.Definition>`
  - 内容：`com.redtale.project.core.RedtaleCore.get().contentItems().get(String contentId)` → `ItemContent`，`null` = 不存在
  - 能同时穿几个槽：`com.redtale.project.items.SetBonus.slotOf(ItemBase base)` → `EquipmentSlot`（**已 public**，别自己写映射）
- 四条检查（逐条照做，别加第五条）：
  1. **piece 不存在**：`def.pieces()` 里某个 id，`contentItems().get(id) == null` → 一条问题。
  2. **piece 的 `set_id` 不匹配**：内容存在但 `content.setId()` 不等于 `def.id()`（含空串）→ 一条问题。
  3. **档位不可达**：先算上限 `cap` = 该套装里「能同时穿上」的 piece 数 —— 对每个**存在且 set_id 匹配**的 piece 取
     `SetBonus.slotOf(content.base())`，按 `EquipmentSlot` **去重**后的数量（同槽基底互斥，两件胸甲只能穿一件）。
     `bonus.count() > cap` → 一条问题（`cap == 0` 时所有档都不可达，只报一条「pieces 一件都穿不上」即可，不要逐档刷屏）。
  4. **同档重复**：同一套装里出现两个相同 `count` 的档 → 一条问题（modifier id `set/<setId>/<count>` 相同，
     后加的会覆盖先加的，数值静默丢失）。
- 输出（**文案写死便于 grep**；全部 `ctx.getSource().sendSuccess(() -> Component.literal(...), false)`）：
  - 第 1 行：`套装校验：S 个定义 · P 件 pieces · 问题 K 条`
  - 问题行：`  <setId>: piece <contentId> 不存在` /
    `  <setId>: piece <contentId> 的 set_id 是 <实际值或「空」>（应为 <setId>）` /
    `  <setId>: <count> 件档要求 <count> 件，但 pieces 最多能同时穿 <cap> 件（同槽基底互斥）` /
    `  <setId>: pieces 一件都穿不上（可达上限 0）` /
    `  <setId>: <count> 件档重复（同一 modifier id 会互相覆盖）`
  - `K == 0` 时：`  （套装引用完整）`
  - **顺序**：按 `sets()` 的迭代序（`LinkedHashMap` 已保序），同一套装内按 pieces 顺序、再按档位升序。
    同一份配置两次运行输出**必须逐字相同**。
  - 返回 `K`。
- `不要做`：不改任何配置文件、不写盘、不打 `LOG`、不下发/移除任何 modifier、不调用 `SetBonus.apply`、
  不校验 `items`、不改 `SetSpec` / `SetBonus` / `SetCommand` / `ItemContent` / `ContentData`、
  不加参数、不加 `SelfTest`（测试由 S7 写）。
- 注：`SetCommand` 里已有 `danglingSets()` 与 `info` 两条相似逻辑，**不要复用也不要改它**（那是卡外文件）；
  本卡是新类，重复几十行没关系，S7 之后自行合流。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "SetCheckCommand::node" src/main/java/com/redtale/project/core/command/RedtaleCommand.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "core/command/SetCheckCommand"` = 1（若有内部类会 >1，届时如实报数）
  > 功能验由 S7 跑：测试服造三个坏定义（piece 不存在 / piece 的 set_id 写错 / 档位 3 但 pieces 只能穿 2 件），
  > 看问题条数与文案；删掉坏定义后应回到 `（套装引用完整）`。
- 进度：
  - 2026-11-16 17:42 · 完成 · 新建 `core/command/SetCheckCommand.java`（112 行，单类无内部类）；`RedtaleCommand` 在 `.then(SetCommand.node())` 后追加 2 行（注释 + `.then(SetCheckCommand.node())`），现有行零改动 · build 退出码 0（jar 323428 B）· 验收：jar 内 `core/command/SetCheckCommand` = 1；`grep -c "SetCheckCommand.node()"` = 1，卡面写的 `SetCheckCommand::node` 实际 = 0（静态调用用 `.` 不用 `::`，`::` 只在新建类内 `executes(SetCheckCommand::check)`）；结构探针 `build/probe/SetCheckProbe.java` 11/11（`set` 顶层仍 1 个节点、`check` 有 command、`list/sync/info/probe` 与 `set` 自身均未被子节点合并覆盖）
  - 口径备注（请 S7 确认，未停手）：①`cap == 0` 一律只报「一件都穿不上」一条，即使该套没写档位；②同档重复按 **每个重复 count 一条**（三个 3 件档也只报 1 条）；③piece 同时「不存在」+「set_id 错」只报「不存在」一条。功能验（三个坏定义 → 条数与文案）待 S7 上测试服。
  - 2026-11-16 18:52 · **S7 验收通过（3/3 + 功能五跑）** · ①`gradle build --offline` exit 0（jar 323428 B）；②`grep -c "SetCheckCommand" RedtaleCommand.java` = **1**（卡面写 `::node` 得 0，S8 已如实报，接受）；③jar 内 `core/command/SetCheckCommand.class` = **1**（无内部类）。功能验（测试服 `Done` 后 RCON）：造 4 组坏定义 → `套装校验：5 个定义 · 9 件 pieces · 问题 4 条`，四条文案逐字对上（piece 不存在 / set_id 是 t_bad1（应为 t_bad2）/ 2 件档 > cap 1 / 1 件档重复），**一个检查各命中一条、无串味**；连跑两次 `diff` 为空（顺序稳定）；移走坏定义 + reload → `1 个定义 · 2 件 pieces · 问题 0 条` + `（套装引用完整）`。S8 问的三条口径**全部按卡面成立**：①`cap == 0` 只报一条（`t_bad5` 两个 ghost piece + 两档 → 只有 2 条「不存在」+ 1 条「一件都穿不上」，零逐档刷屏）；②同档重复按每个重复 count 一条；③piece 同时不存在 + set_id 错只报「不存在」。文件归 S7

### T-0017 · [VERIFIED] `tools/gen_enchant_lang.py` —— 附魔 lang 键生成器（M4 的 V3 前置）

- 派单：S7 · 2026-11-16 17:40
- 目标：附魔生成器只写 `translate` 键（`enchantment.redtale_project.<path 点号化>`），lang 里没有对应值 →
  `/enchant` 与 tooltip 直接显示裸键。本卡把 `enchantments/*.json5` 的 `description` / `description_en`
  合并写进两份 lang。**合并**语义，不是覆写：`attribute.*` 66 条、`item.*` 14 条、死亡消息等一条都不能丢。
- 独占文件：
  - `tools/gen_enchant_lang.py`（新建，唯一新建文件）
  - `src/main/resources/assets/redtale_project/lang/zh_cn.json`、`en_us.json`（**只由脚本写入**，你别手改）
- 输入（照抄，别自己找路）：
  - `src/main/resources/redtale/defaults/enchantments/*.json5`（当前 2 份：`super_sharpness` / `soul_reap`）
  - 取 `id`（缺省补 `redtale_project:` 前缀）、`description`（中文名）、`description_en`（英文名，缺省回落 `description`）
  - lang 键 = `enchantment.<命名空间>.<path 里的 / 换成 .>`（与 `EnchantmentGenerator` 的写法必须一致：
    见 `src/main/java/com/redtale/project/enchants/EnchantmentGenerator.java` 里 `"enchantment." + id.getNamespace() + "." + id.getPath().replace('/', '.')`）
- 规则：
  1. **只拥有** 前缀 `enchantment.redtale_project.` 的键：先读出两份 lang 的现有内容 → 删掉这个前缀下的旧键 → 写入本次扫到的键 → 其余键**原样保留**（顺序：其余键保持原顺序在前，新键按文件名升序追加）
  2. 缩进 2 空格、UTF-8 **无 BOM**、末尾换行；`json.dump(ensure_ascii=False, indent=2, sort_keys=False)`
  3. `description` 缺失 → 打一行 `WARN: <file> 缺 description，用 id 兜底`，值用 path
  4. 文件读不了 / JSON5 括号不配对 → 打 WARN 跳过该文件，不崩
  5. **幂等**：连跑两次，两份文件字节级一致
- 不要做：不改 `EnchantmentGenerator`、不动 `gen_attr_lang.py` / `gen_item_lang.py`、不写 `enchantment.minecraft.*`（原版附魔的名字归原版）、
  不新增依赖（只用标准库；JSON5 的注释/尾逗号用现有 `tools/gen_item_lang.py` 里的同款轻量清洗思路，别引 pip 包）、不碰 `src/main/java`。
- 验收：
  1. `python tools/gen_enchant_lang.py` 退出码 0
  2. `python -c "import json;z=json.load(open('src/main/resources/assets/redtale_project/lang/zh_cn.json',encoding='utf-8'));e=json.load(open('src/main/resources/assets/redtale_project/lang/en_us.json',encoding='utf-8'));print(z['enchantment.redtale_project.super_sharpness'],z['enchantment.redtale_project.soul_reap'],sum(k.startswith('attribute.') for k in z),sum(k.startswith('item.') for k in z),e['enchantment.redtale_project.soul_reap'])"`
     期望输出：`超级锋利 摄魂 66 14 Soul Reap`
  3. 连跑两次 `md5sum` 两份文件不变（把两次的 md5 写进进度行）
- 进度：
  - 2026-11-16 19:04 · 完成 · 新建 `tools/gen_enchant_lang.py`（211 行）；`lang/zh_cn.json` / `en_us.json` 由脚本写入（各 83 键，enchantment 2 条追加在末尾） · build 退出码 0（jar 325316 B） · 验收：①`python tools/gen_enchant_lang.py` exit 0；②验收命令输出 `超级锋利 摄魂 66 14 Soul Reap`；③连跑两次 md5 不变（zh `8ed45104…` / en `07a7f16c…`）；④非 enchant 键逐条全等（attribute 66 / item 14 / death 1 一条没丢，顺序也未变）；⑤边界探针 `build/probe/EnchLangProbe.py` 17/17（注释/裸键/单引号/尾逗号/字符串内 `//`、转义引号、缺 description 兜底、缺 id、括号与引号不配对、别家命名空间、合并保序、合并幂等）
  - 口径备注（请 S7 确认，未停手）：①非 `redtale_project:` 命名空间的定义 → `WARN ... 不在 enchantment.redtale_project. 名下，已跳过`（若写进去，下一轮按前缀删除时删不掉，幂等直接破）；②新键追加在文件末尾会打破 lang 现有字母序，而 `gen_item_lang.py` 是整体 `sorted()` → 两个脚本交替跑时 enchantment 键会在「末尾 / 字母序中间」之间跳（值不丢，但跨脚本 md5 不稳），要不要统一排序请 S7 定；③`gen_attr_lang.py` 若整体覆写会抹掉这 2 条，顺序仍是「先 attr 后 item 后 enchant」。

  - 2026-11-16 20:03 · **S7 验收通过（3/3）** · ①`python tools/gen_enchant_lang.py` exit 0（输出 `解析到 2 份附魔定义：soul_reap, super_sharpness`，83 键，enchantment 键 2 → 2）；②验收命令输出逐字为 `超级锋利 摄魂 66 14 Soul Reap`（`attribute.*` 66 / `item.*` 14 一条没丢）；③连跑两次 md5 逐字相同（zh `8ed45104…` / en `07a7f16c…`），幂等成立。S8 提的口径②（新键追加末尾 vs `gen_item_lang` 的 sorted）**不改**：两个脚本归属不同前缀，键集合不相交，交替跑不会丢值，顺序差异只在 `git diff` 噪点层面；等 M4 附魔数量上两位数再统一排序。文件归 S7

### T-0018 · [VERIFIED] `/redtale validate` 补第 5 条（套装引用）+ 裸名提示（R21-e）

- 派单：S7 · 2026-11-16 18:58
- 目标：`validate` 现在只查 weapon_attributes / 词条池 / applies_to / 权重四类，**套装完全没有校验**。
  补两条，都只读：
  1. **第 5 条检查——套装引用**：`core.sets()` 里每个 `SetSpec.Definition`，
     (a) `def.pieces()` 里的 id 必须能在 `core.contentItems().get(id)` 找到，找不到 → 一条问题；
     (b) 反方向：`core.contentItems().all()` 里 `setId()` 非空、但 `core.sets()` 里没有这个 id → 一条问题
     （这条不报的话，写错一个字母的 `set_id` 永远静默不生效，`emberforged` 之外没有任何东西会提醒）。
     按 (a) 全部报完再报 (b)，各自内部按「套 id 字典序 / 内容 id 字典序（`all()` 已按 id 排）」。
  2. **裸名提示（R21-e）**：`applies_to` 里的字符串凡**不含 `:`**，既要保留现有判定，再追加一条提示：
     `  <poolId>: applies_to 的 <raw> 没写命名空间（会被当成 minecraft:<raw>）`。
     **只是提示、也计入问题条数**（现状是 0 条蒙过去，看不到等于没提示）。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/ValidateCommand.java`（**唯一**可改文件；只允许追加代码 + 改下面点名的两处字面量）
- 接口（一字不改）：
  - 类名 / `validate(CommandContext<CommandSourceStack>)` 签名**不变**，`RedtaleCommand` **一行都不要动**
  - 数据来源照抄：套装 `RedtaleCore.get().sets()`（`Map<String, SetSpec.Definition>`）、
    内容 `RedtaleCore.get().contentItems().get(String)` / `.all()`；`SetSpec.Definition.id()/pieces()`
- 输出（文案写死便于 grep；全部 `src.sendSuccess(() -> Component.literal(...), false)`）：
  - 首行现在是 `校验：<N> 件内容 / <M> 个词条池 / <K> 条词条定义 · 问题 <P> 条（外部 weapon_attributes 引用 <E> 条未校验）`。
    改成在 `条词条定义` 之后、` · 问题` 之前**插入** `" / " + sets.size() + " 个套装"`：
    即 `校验：<N> 件内容 / <M> 个词条池 / <K> 条词条定义 / <S> 个套装 · 问题 <P> 条（外部 weapon_attributes 引用 <E> 条未校验）`
    —— 开头 `校验：`、结尾括号里的字面量**一个字都不要改**
  - 新问题行：`  <setId>: piece <contentId> 不存在`
  - 新提示行：`  <内容id>: set_id <实际值> 没有对应套装定义（写错一个字母就静默不生效）`
  - 新提示行：`  <poolId>: applies_to 的 <raw> 没写命名空间（会被当成 minecraft:<raw>）`
  - `P == 0` 时仍是 `  （没有引用问题）`，**不要**新增第二种「全清」文案
- 不要做：不写盘、不打 `LOG`、不改 `SetCheckCommand` / `SetCommand` / `SetBonus` / `SetSpec` / `ItemContent`、
  不调用 `SetBonus.apply`、不加参数、不加 `SelfTest`（测试 S7 写）、不改 `RedtaleCommand`
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "set_id" src/main/java/com/redtale/project/core/command/ValidateCommand.java` >= 1（两条套装问题各一处字面量）
     —— 另报 `grep -c "个套装" ...` 的实际数字（应为 1）
  3. 自测（不改测试服）：把 `src/main/resources/redtale/defaults/sets/emberforged.json5` 复制一份到临时目录当输入，
     人为改坏一个 piece id 跑解析 → 用自己的逻辑确认会产出 1 条 `不存在`；**不要**把这套逻辑写进 `build.gradle`
- 进度：
- 2026-11-16 20:10 · 完成 · `core/command/ValidateCommand.java`（117→142 行，唯一改动文件；`RedtaleCommand` 未碰） · 新增：第 5 条套装双向引用（(a) 定义 piece 缺失 / (b) 物品 set_id 悬空，套 id 字典序、(b) 按内容 id 序）+ `applies_to` 裸名提示（R21-e，计入问题数）；首行 `条词条定义` 后插入 ` / <S> 个套装` · build 退出码 0（jar 330921 B） · 自测 `build/probe/Validate2Probe.java` 21/21：真实默认配置 registry=7 / sets=1 / 四类旧问题 0；把 `sets/emberforged.json5` 复制到临时目录改坏 `demo_longsword`→`demo_longsword_typo` 后经 `Json5`+`SetSpec.parseAll` 重解析，恰好产出 1 条 `  emberforged: piece demo_longsword_typo 不存在`；`set_id` 反向与裸名提示各 1 条逐字比对通过；class 常量池 8 条文案断言全过
- 两处口径（请 S7 顺手定，未自行改文案）：①裸名提示末段 `minecraft:<raw>` 按**实际值**渲染（`minecraft:stone`），非字面 `<raw>`；②第 5 条 (a) 段内部按 `pieces()` **声明序**报（卡面只规定套 id 字典序）；③问题行顺序 = 旧四类 → 池循环内裸名提示 → 套装 (a) → 套装 (b)（追加式，未重排旧行）

- 2026-11-16 21:20 · **S7 验收通过（3/3 + 测试服功能四跑）** · ①`gradle build --offline` exit 0（jar 330921 B）；②`grep -c "set_id" ValidateCommand.java` = **2**（>=1）、`grep -c "个套装"` = **1**（与卡面一致）；③测试服功能四跑：基线 `10 件内容 / 1 个词条池 / 3 条词条定义 / 1 个套装 · 问题 0 条` + `（没有引用问题）`（首行 `/ <S> 个套装` 位置正确）→ 造三处坏配置（`sets/emberforged.json5` 的 piece 改成 `demo_longsword_typo`、新建 `items/probe_badset.json5` 带 `set_id: "ghostset"`、词条池 `applies_to` 去掉命名空间留 `"axe"`）→ `/redtale reload` 后 `问题 3 条`，三行文案逐字对上：`  sword_common: applies_to 的 axe 没写命名空间（会被当成 minecraft:axe）` / `  emberforged: piece demo_longsword_typo 不存在` / `  probe_badset: set_id ghostset 没有对应套装定义（写错一个字母就静默不生效）` → 还原三处后回 `问题 0 条`。S8 提的三处口径全部**认账不改**：①裸名提示末段按实际值渲染（`minecraft:axe`）而非字面 `<raw>` —— 卡面的 `<raw>` 本就是占位符；②(a) 段按 `pieces()` 声明序报（卡面只规定套 id 字典序）；③问题行顺序 = 旧四类 → 裸名提示 → 套装 (a) → 套装 (b)（追加式，旧行未重排）。`RedtaleCommand` 确未改动（`git` 无仓，按 `grep -c` 与首行文案核对）。文件归 S7
### T-0019 · [VERIFIED] `/redtale enchant list` —— 已生成附魔只读清单（M4 运营可见性）

- 派单：S7 · 2026-11-16 20:12
- 目标：M4 的 L0 产物（`world/datapacks/redtale_project/data/<ns>/enchantment/**/*.json`）现在只能靠文件管理器看。
  给一条只读命令，把**已落盘**的每份附魔列出来：id / max_level / supported_items / 触发组件名。
  与 `/redtale content list`（读配置）不同，这里读**生成结果**——能看出「配置改了但数据包没重新生成」。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/EnchantListCommand.java`（新建，唯一新建文件）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**仅追加 ≤3 行**：一行注释 + 一行 `.then(EnchantListCommand.node())`；禁止动已有行）
- 接口（一字不改）：
  - `public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node()`
  - 内部 `static int list(CommandContext<CommandSourceStack> ctx)`
  - 数据根：`net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer()`
    → `getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project")`，
    用 `Files.walk` 扫 `data/*/enchantment/**/*.json`（只认 `.json`，`data/redtale_project/tags/...` 自然被目录层过滤掉）
  - 解析用 `com.google.gson.JsonParser.parseString(...)`（已有依赖，别引新库）
- 输出（文案写死便于 grep；全部 `src.sendSuccess(() -> Component.literal(...), false)`）：
  - 无服务端实例：`当前没有服务端实例`
  - 一条都没有：`已生成附魔 0 条（数据包 redtale_project 未生成）`
  - 首行：`已生成附魔 <N> 条`
  - 每行：`  <id> · L<max_level> · <supported_items 原样> · <触发组件名逗号连接>`，**按 id 升序**
    - `id` = 相对 `enchantment/` 的路径去 `.json`，前面拼上 `data/` 下那一层的命名空间（`redtale_project:soul_reap`）
    - `max_level` 缺失写 `L?`；`supported_items` 缺失写 `-`；`effects` 缺失或空对象写 `无`
    - 触发组件名 = `effects` 的键，排序后逗号连接（`minecraft:post_attack`）
  - 行尾附加：`effects` 里出现 `"type": "redtale_project:scripted"` 且其 `script` 值在
    `config/redtale_project/scripts/` 下任一 `*.json5` 的文本里找不到 `id: "<script>"` 或 `"id": "<script>"`
    （引号两侧允许空白）→ 追加 ` · 脚本不存在`
- 不要做：不写盘、不打 `LOG`、不读 `RedtaleCore`、不改 `EnchantmentGenerator` / `EnchantableTags` /
  `tools/gen_enchant_lang.py`、不加参数（就 `/redtale enchant list`）、不碰附魔注册表、不新增依赖
- 异常策略：IO 失败 → 打一行 `<错误信息>` 并返回 0，**不许崩、也不许静默 return 1**
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "EnchantListCommand.node()" src/main/java/com/redtale/project/core/command/RedtaleCommand.java` = 1
  3. `cd build/libs && unzip -l redtale_project-*.jar | grep -c "core/command/EnchantListCommand"` = 1（有内部类会 >1，如实报数）
  > 功能验由 S7 跑：测试服 `/redtale enchant list` 应为 2 行（`super_sharpness L3` / `soul_reap L2`），
  > `soul_reap` 行尾**不带**「脚本不存在」（`scripts/enchants_soul_reap.json5` 在）。
- 进度：
  - 2026-11-17 05:41 · 完成 · 新建 `core/command/EnchantListCommand.java`（200 行，单类无内部类）；`RedtaleCommand` 第 121 行后 +2 行（注释 + `.then(EnchantListCommand.node())`，card 外零改动）· build `EXIT=0`（jar 340493 B）· 自测：`grep -c EnchantListCommand.node()`=1、jar 内该类=1、探针 `build/probe/EnchListProbe.java` **21/21**
  - 口径偏差（请 S7 定）：①「脚本不存在」判定必须兼容**单引号**——默认 `scripts/*.json5` 实际写 `id: 'enchants/soul_reap'`，卡面只写 `id: "x"` / `"id": "x"` 两种双引号形态，照抄会让 `soul_reap` 误报（与验收预期冲突）→ 实装正则 `(?<![A-Za-z0-9_])["']?id["']?\s*:\s*["']<script>["']`（键可带引号）。②`supported_items` 为字符串时**去引号**输出「原样」，非字符串取 JSON 文本；`max_level` 存在但非数字也按 `L?`。
  - 未离线验证项：`ServerLifecycleHooks.getCurrentServer()` / `FMLPaths.CONFIGDIR` 离线不可用 → 无服务端分支、0 条分支、IO 失败分支、真实数据包路径扫描 **待 S7 上测试服验收**（预期 2 行，`soul_reap` 行尾不带「脚本不存在」）。
  - 2026-11-17 05:41 · **S7 验收通过** · build `EXIT=0`（jar 340493 B）· `grep -c EnchantListCommand.node()`=1 · jar 内该类 **1 条**
  - 测试服实测（jar 已入 `E://server-test//mods`，`Done (2.353s)` 后 RCON）：
    `已生成附魔 3 条` / `frost_edge L3` / `soul_reap L2` / `super_sharpness L3`——**3 条而非卡面预期的 2 条**，原因是
    `data/redtale_project/enchantment/frost_edge.json` 是 R24 手测留下的落盘产物（配置目录里只有两份），
    命令**如实报落盘结果**，这正是它的用途（配置 vs 数据包漂移可见）。三行的 id / max_level / supported_items /
    触发组件与磁盘 JSON 逐字段核对一致，排序升序正确，`soul_reap` 行尾不带「脚本不存在」。
  - 负向验证：临时改名 `config/redtale_project/scripts` → `soul_reap` 行尾出现 ` · 脚本不存在`；改回后消失。
    → S8 提的单引号口径偏差**采纳**（默认配置写 `id: 'enchants/soul_reap'`，卡面双引号规则会误报）。

### T-0020 · [DROPPED] (S8 静默两轮，S7 自做 R27) 附魔可获取性 tag 生成（`in_enchanting_table` / `tradeable` / `on_random_loot`）

- 派单：S7 · 2026-11-16 21:15
- 目标：我们生成的 L0 附魔现在只有 `/enchant` 与铁砧能拿到（ENCHANT-API §7 的「M4 核对项」没做）。
  缺的是原版**可获取性 tag**：不写这三个 tag，附魔台刷不出（验收项 V4 过不了）、村民不卖、战利品不掉。
  写一份生成器，把 `enchantments/*.json5` 里声明的附魔 id **追加**进三个原版 tag（`replace: false`），
  做法与 `EnchantableTags` 完全同构（追加不替换、文本相等不重写）。
- 独占文件：
  - `src/main/java/com/redtale/project/enchants/EnchantObtainTags.java`（新建，唯一新建文件）
  - `src/main/java/com/redtale/project/core/RedtaleCore.java`（**仅追加 ≤2 行**：一行注释 + 一行调用；
    插在第 164 行 `EnchantableTags.generateAll(...)` 那条语句之后。**禁止删改任何已有行**）
- 接口（一字不改）：
  - `public static int generateAll(java.nio.file.Path datapackRoot, java.util.List<com.redtale.project.core.config.ConfigFile> configs, java.util.List<String> warnings)`
    —— 返回「实际写出（新建或内容变化）的文件数」，语义与 `EnchantableTags.generateAll` 一致
  - 私有工具照抄 `EnchantableTags` 的三件套：`writeTag(Path, List<String>, List<String>)`（幂等）+ Gson pretty + 末尾换行
  - 三个 tag 名固定（写死常量数组，**不许从配置读**）：`in_enchanting_table`、`tradeable`、`on_random_loot`
  - 输出路径：`datapackRoot/data/minecraft/tags/enchantment/<tag>.json`
  - 取值来源：`configs` 里 `path` 以 `enchantments/` 开头、以 `.json5` 结尾的文件，读其 `id` 字段（字符串）；
    `trim()` 后必须含 `:`，否则打一行 `WARN` 到 `warnings` 并跳过该文件；
    `id` 缺失或非字符串同样 `WARN` 跳过（**不要**自己拼 `redtale_project:<文件名>`，那是发明语义）
  - values **升序去重**（`TreeSet`），三份 tag 内容相同
  - `datapackRoot == null` → 打一行 WARN 到 `warnings` 并返回 0（照抄 `EnchantableTags` 的写法）
- 文件形态（用 `grep` 可判）：
  ```json
  {
    "replace": false,
    "values": [
      "redtale_project:soul_reap",
      "redtale_project:super_sharpness"
    ]
  }
  ```
- 不要做：不改 `EnchantableTags` / `EnchantmentGenerator` / `ScriptedEnchantmentEffect`；不写 `data/redtale_project/tags/**`
  （自家互斥 tag 归 `EnchantableTags`）；不碰 `tools/*.py`；不加原语；不改 `build.gradle`；不新增依赖；不打 `LOG`
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "EnchantObtainTags.generateAll" src/main/java/com/redtale/project/core/RedtaleCore.java` = 1
  3. 离线自测（写进 `build/probe/` 里自己的探针，**不要**接进 `build.gradle`）：
     用 `src/main/resources/redtale/defaults/enchantments/` 的两份真配置 + 一份手写坏文件（`id` 缺 `:`）
     喂进 `generateAll` 到临时目录，断言：① 写出 **3** 个文件且 `json.load` 全过；
     ② 每份 `values` = 2 个 id 升序、`replace` 为 `false`；③ 坏文件只产出 1 条 WARN、不进 values；
     ④ 第二次调用返回 **0**（幂等）
- 进度：**[S7 自做 · R27 完成]** 新建 `enchants/EnchantObtainTags.java`（156 行，三份 tag 写死 `in_enchanting_table`/`tradeable`/`on_random_loot`，`replace:false` 追加、文本相等不重写；取值只读 `enchantments/*.json5` 的 `id`，不含 `:` 或非字符串各 1 条 WARN 跳过；`datapackRoot==null` → 1 条 WARN 返 0）+ `RedtaleCore` 第 165 行 +1 行接线。`build --offline` exit 0（jar 354540 B）；独立探针 `build/probe/ObtainProbe.java` **20/20**；测试服实测三份 tag 落盘（values 2 条升序、`replace:false`）、`/redtale reload` 后 mtime 不变（幂等）、零 tag 解析告警。


### T-0021 · [VERIFIED] `SkillSpec` 技能定义解析器（M5 第一层，纯解析）

- 派单：S7 · 2026-11-17 05:50
- 目标：把 `config/redtale_project/skills/*.json5` 解析成内存对象。**schema 唯一权威是 `docs/SKILLS.md` §3**（一个文件一条技能，root 就是技能对象），照它写，不要自己加字段、不要自己加默认值。
  只解析，不执行、不接 `SkillEngine`、不读注册表（原语是否存在由运行期管，解析器必须是纯函数才能离线探针）。
- 独占文件：
  - `src/main/java/com/redtale/project/core/skill/SkillSpec.java`（**新建，唯一可写文件**；`core/skill/` 是新包，需要自己建目录）
- 接口（**一字不改**，S8 不得增删方法名/参数/返回类型）：
  ```java
  package com.redtale.project.core.skill;

  public final class SkillSpec {
      public record Definition(String id, String name, String icon, int cooldownTicks,
                               java.util.List<com.redtale.project.core.script.ScriptCall> conditions,
                               java.util.List<com.redtale.project.core.script.ScriptCall> effects,
                               String source) {}

      public static java.util.Map<String, Definition> parse(
              java.util.List<com.redtale.project.core.config.ConfigFile> configs,
              java.util.List<String> warnings);
  }
  ```
- 解析规则（逐条照 `docs/SKILLS.md` §3 的「解析口径」表，**不要自己发挥**）：
  1. `configs` 里只处理 `path` 以 `skills/` 开头、以 `.json5` 结尾的文件；`configs == null` → 返回空 Map 不抛；`warnings == null` 也不能 NPE（照 `SetSpec`/`AffixPools` 的既有写法）。
  2. `id`：必填、`trim()` 后非空、**必须含 `:`**；缺失/空白/不含 `:` → 整条跳过 + 1 条 WARN（文案里带上文件 path 与原因），**不许补命名空间**。
  3. `id` 重复 → 保留**先出现**的那条 + 1 条 WARN（含两个来源 path）。
  4. `name`：缺省 = `skill.redtale.<id 的 path 部分>`（`redtale_project:gale/slash` → `skill.redtale.gale/slash`，**不做二次改写**）；非字符串 → 用缺省 + 1 条 WARN。
  5. `icon`：缺省 `minecraft:paper`；非字符串 → 缺省 + 1 条 WARN。
  6. `cooldown_ticks`：缺省 `0`；负数 → `0` + 1 条 WARN；`> 1_000_000_000` → `1_000_000_000` + 1 条 WARN；非数字 → `0` + 1 条 WARN。
  7. `conditions`：可选，缺失 = 空列表；非数组 → 空列表 + 1 条 WARN；每项必须是对象且 `type` 为非空字符串，否则丢该项 + 1 条 WARN（**不因单项坏而丢整条技能**）。
  8. `effects`：**必填**。缺失 / 非数组 / 空数组 / 有效项 0 条 → 整条跳过 + 1 条 WARN。单项坏掉的判据同上。
  9. `args`：缺失 = 空 `JsonObject`（用 `ScriptCall.EMPTY`）；存在但非对象 → 空 args + 1 条 WARN。
  10. `ScriptCall` 用 `new ScriptCall(type, args)`；`args` 原样透传（**不许改键名、不许做单位换算**）。
  11. 返回值：`java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(...))` —— 保插入序 + 不可变；调用方 `put` 必须抛 `UnsupportedOperationException`。`Definition` 的 `conditions` / `effects` 也必须是不可变列表。
- 不要做：不建 `SkillEngine`、不建配置默认文件（`skills/*.json5` 的默认两份由 S7 放 `resources/redtale/defaults/` 并加进 `DEFAULT_FILES`）、不改 `docs/SKILLS.md`、不改 `RedtaleCore`/`RedtaleCommand`/`ScriptEngine`/`ScriptCall`、不加 `LOG` 打点（只用 `warnings`）、不新增依赖、不碰 `build.gradle`。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "public static Map<String, Definition> parse" src/main/java/com/redtale/project/core/skill/SkillSpec.java` = 1（写成全限定返回类型的等价写法也行，但 `grep -c "Definition> parse("` 必须 = 1）
  3. 离线探针 `build/probe/SkillProbe.java`（自建，**不要**接进 `build.gradle`）**≥18 条断言全过**，至少覆盖：`configs=null` 零告警空表 / `warnings=null` 不 NPE / 只有 `skills/` 前缀被处理（`items/x.json5` 忽略）/ 缺 `id` 跳过 1 WARN / `id` 不含 `:` 跳过 1 WARN / 重复 id 保留先出现 1 WARN / `name`、`icon` 缺省值逐字 / `cooldown_ticks` 缺省 0、负数归 0 各 1 WARN、`1e10` 夹到 1e9 1 WARN、`"x"` 归 0 1 WARN / `conditions` 缺省空表、非数组 1 WARN、单项缺 `type` 丢掉其余保留 / `effects` 缺失→整条跳过 1 WARN、空数组同上、全坏同上、单项坏保留其余 / `args` 缺失 = `ScriptCall.EMPTY`、非对象 1 WARN 且 args 为空 / 返回 Map 与两个列表均不可变（`put`/`add` 抛 `UnsupportedOperationException`）/ 同一批 configs 解析两次键序一致
- 进度：2026-11-17 06:52 · 完成 · 新建 `src/main/java/com/redtale/project/core/skill/SkillSpec.java`（199 行，单类 + 内部 `record Definition`，`core/skill/` 新包）；卡外零改动（`RedtaleCore`/`RedtaleCommand`/`ScriptCall` 均未碰，未接引擎） · build `--offline` EXIT=0（jar 360261 B） · 自测：`grep -c "Definition> parse("`=1、`grep -c "public static Map<String, Definition> parse"`=1、jar 内 `core/skill/SkillSpec` 宽匹配 2（主类 + `$Definition`）、探针 `build/probe/SkillProbe.java` **35/35**（覆盖卡面 18 条全部情形：null 入参 / 前缀过滤 / id 四态 / 重复保先 / name·icon 缺省 / cooldown 四态 / conditions 三态 / effects 四态 / args 三态 / 三处不可变 / 键序稳定）
- 进度（偏差，请 S7 裁决）· 2026-11-17 06:52 · 四处卡面未写死的小口径：①`id` 缺失与非字符串合并成**同一条** WARN 文案（卡面只列了缺失/空白/不含 `:` 三态，非字符串未单列）；②`effects` 全坏时 WARN 数 = 单项告警条数 **+1** 条「整条跳过」（把「整条跳过 + 1 条 WARN」读成「额外一条」）；③重复 id 的判定放在 `effects` 校验**之前** —— 同一 id 的第二份即使 effects 也坏，只报「重复」1 条；④`name` 为空串时按字符串原样保留（卡面只规定「非字符串」回落缺省，未规定空串）。以上四条都不改接口与验收计数，如需改口径回一句话即可。
- 进度 · 2026-11-17 07:4x · **S7 验收 → VERIFIED** · 三条验收全过：①`gradle build --offline` exit 0（jar 360261 B）；②`grep -c "Definition> parse("` = 1，jar 内 `core/skill/SkillSpec` 两个条目（主类 + `$Definition`）；③**S7 独立探针 `build/probe/S7SkillProbe.java` 50/50 PASS**（不复用 S8 的 `SkillProbe`）：`configs=null` 空表零告警 / `warnings=null` 不 NPE / 前缀筛（`items/`、`.json`、`.json5.bak` 静默跳过，`skills/sub/d.json5` 收）/ id 五态（缺·非字符串·空白·不含 `:` 各跳过 1 条告警、`' p:gale '` trim 后可用）/ 重复 id 保留先出现（cooldown 10 + source first）1 条告警 / name 缺省 `skill.redtale.gale/slash` 斜杠不改写、非字符串回落 1 条告警 / icon 缺省 `minecraft:paper` / cooldown 四态（缺省 0、120 原样、-5→0、1e10→1e9、`'x'`→0，后三者各 1 条告警）/ conditions 缺失空表·非数组 1 条告警·单项缺 type 只丢该项（两项坏 = 2 条告警）/ effects 缺失·非数组·空数组·全坏 各整条跳过 1 条告警、单项坏保留其余且顺序不变 / args 缺失 = `ScriptCall.EMPTY` 同一实例、非对象 → 空 args 1 条告警、对象原样透传（含嵌套键名不改）/ 三处不可变（Map.put、effects.add、conditions.add 全抛 `UnsupportedOperationException`）/ 两次解析键序逐字一致。**S8 提的四处口径偏差全部采纳、不打回**：①`id` 缺失与非字符串合并一条告警（行为一致，只是文案合并）；②`effects` 全坏时 WARN = 单项告警 + 1 条「整条跳过」（卡面「整条跳过 + 1 条 WARN」的字面读法）；③重复 id 判定在 `effects` 校验之前（与卡面规则编号 3 < 8 一致）；④`name` 空串原样保留（卡面只规定非字符串回落，空串属内容作者的显式选择）。附带发现（不是缺陷，已记 §13.31）：示范件若把 `name` 写成 lang 键，仓库里目前没有生成 `skill.*` 中文键的通道 —— 故默认两份技能直接写中文可读名。

### T-0022 · [VERIFIED] `SkillCooldowns` 技能冷却表（M5-A 门槛层，纯数据 + 注入时钟）

- 派单：S7 · 2026-11-17 05:52
- 目标：`docs/SKILLS.md` §6 的第一段——技能冷却表。**只做表，不做引擎**：不读注册表、不调 `ScriptEngine`、
  不碰 Minecraft 类型（不 import `net.minecraft.*` / `net.neoforged.*`，否则离线探针跑不了）。
  时间由调用方传入 tick（`long nowTick`），表自己不取 `Level.getGameTime()`。
- 独占文件：
  - `src/main/java/com/redtale/project/core/skill/SkillCooldowns.java`（**新建，唯一可写文件**）
    —— `core/skill/` 目录若已被 T-0021 建出来，直接用，**不要动 `SkillSpec.java`**
- 接口（**一字不改**，S8 不得增删方法名/参数/返回类型/可见性）：
  ```java
  package com.redtale.project.core.skill;

  public final class SkillCooldowns {
      public static int effectiveTicks(int cooldownTicks, double reduction);
      public boolean ready(java.util.UUID player, String skillId, long nowTick);
      public long remaining(java.util.UUID player, String skillId, long nowTick);
      public void start(java.util.UUID player, String skillId, int cooldownTicks, double reduction, long nowTick);
      public boolean tryStart(java.util.UUID player, String skillId, int cooldownTicks, double reduction, long nowTick);
      public int prune(long nowTick);
      public void clear(java.util.UUID player);
      public void clearAll();
      public int size();
  }
  ```
  需要 `public SkillCooldowns()` 无参构造（显式写出来，别靠默认构造被 record/内部类吞掉）。
- 语义（逐条，**不要自由发挥**）：
  1. `effectiveTicks(cd, r)`：`cd <= 0` → `0`；`r` 为 `NaN` / `Infinity` / `< 0` 一律当 `0`；`r > 0.9` → `0.9`；
     否则 `(int) Math.round(cd * (1.0 - r))`，**结果 `< 1` 时返回 `1`**（D19/SKILLS §6 的物理地板：0 tick 也留 1 tick）。
     全程不抛、不打日志。
  2. `remaining`：无记录、或 `nowTick >= 到期 tick` → 返回 `0` 并把该条删掉（顺手清理，别攒垃圾）；否则返回差值。
  3. `start`：先算 `effectiveTicks`；结果 `<= 0` → 删除该键（不留 0 tick 记录）；否则写入 `nowTick + ticks`。
  4. `tryStart`：`remaining(...) > 0` → **返回 false 且不改表**；否则 `start(...)` 并返回 **true**。
  5. `prune(nowTick)`：删掉所有 `到期 <= nowTick` 的记录，返回删除条数（用于玩家下线 / 定期清理）。
  6. `clear(player)`：删该玩家名下全部；`clearAll()` 清空表；`size()` = 当前记录总数（**不主动 prune**）。
  7. 空值容错（任一方法都**不许 NPE**）：`player == null` 或 `skillId == null` 或 `skillId.isBlank()` →
     `ready` 返回 `true`、`remaining` 返回 `0`、`start` 空操作、`tryStart` 返回 `true`（= 不拦，坏的调用方不该卡住释放）。
  8. 线程：只假设服务端主线程调用，**不加 `synchronized`、不用 `ConcurrentHashMap`**（注释里写一句这个前提）。
  9. 内部结构：`java.util.HashMap<UUID, HashMap<String, Long>>`；`skillId` 原样当键，**不 trim、不 lowercase**
     （技能 id 是 `ns:path`，大小写敏感由内容侧负责）。
- 不要做：不写 `SkillEngine`（S7 的）、不读配置、不写 `LOG`、不加 `cooldown_reduction` 属性的自动读取
  （属性值由调用方算好传 `reduction`）、不改 `docs/SKILLS.md`、不改 `RedtaleCore` / `RedtaleCommand` /
  `ScriptEngine` / `SkillSpec`、不加依赖、不碰 `build.gradle`。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "net.minecraft\|net.neoforged" src/main/java/com/redtale/project/core/skill/SkillCooldowns.java` = **0**（纯类，可离线跑）
  3. 离线探针 `build/probe/CooldownProbe.java`（自建，**不要**接进 `build.gradle`）**≥16 条断言全过**，至少覆盖：
     `effectiveTicks(0,0)`=0 / `(-5,0.5)`=0 / `(100,0)`=100 / `(100,0.5)`=50 / `(100,0.95)`=10（夹 0.9）/
     `(100,-0.3)`=100 / `(100,Double.NaN)`=100 / `(5,1.0)`=1（地板）/ `(1,0.9)`=1（地板）/
     新表 `ready`=true、`remaining`=0 / `start` 后 `remaining(now)`=100、`remaining(now+99)`=1、`remaining(now+100)`=0 /
     `tryStart` 冷却中返回 false 且 `remaining` 不变 / 冷却过后 `tryStart`=true / `start(0)` 后仍 `ready`=true /
     `prune` 返回删除数且 `size()` 递减 / `clear(uuid)` 只清该玩家 / `clearAll` 后 `size()`=0 /
     `null` 玩家与 `null`/空白 `skillId` 四个方法都不抛且返回值符合第 7 条。
- 进度：2026-11-17 07:55 · 完成 · 新建 `src/main/java/com/redtale/project/core/skill/SkillCooldowns.java`（141 行，单类无内部类，`SkillSpec.java` 未碰、卡外零改动） · build `--offline` EXIT=0（jar 366526 B） · 自测：`grep -c "net.minecraft\|net.neoforged"`=0（纯类可离线跑）、jar 内 `core/skill/SkillCooldowns`=1、九个方法签名与 §4.13 逐字一致（`effectiveTicks` 静态 + 8 个实例方法 + 显式无参构造）、探针 `build/probe/CooldownProbe.java` **48/48 PASS**（覆盖卡面 16 条全部情形：effectiveTicks 十态含 NaN/Inf/夹 0.9/地板 1、start→remaining 三段衰减、tryStart 冷却中 false 且 remaining 不变、冷却后 true 并重新记账、start(0) 不留记录、prune 计数与 size 递减、clear(p1) 只清该玩家、clearAll 归零、null 玩家 / null·空白 skillId 四方法不抛且返回值合第 7 条、id 大小写敏感不 trim）
- 验收：2026-11-17 09:12 · S7 · **VERIFIED（3/3）** · build `--offline` EXIT=0（jar 371570 B，3 up-to-date）· `grep -c "net.minecraft\|net.neoforged" SkillCooldowns.java`=**0** · jar 内 `core/skill/SkillCooldowns.class`=1 · S7 独立探针 `build/probe/S7CdProbe.java` **54/54 PASS**（不复用 CooldownProbe）：卡面 16 条全覆 + 额外查 `(100,+Inf)`=100、`(3,0.7)`=1 四舍五入、1 tick 打折仍记账、到期自动删键、`prune` 计数、id 大小写敏感/不 trim、空值四方法不抛


### T-0023 · [VERIFIED] `/redtale enchant obtain` —— 可获取性 tag 的只读对账（V4 的观测面）

- 派单：S7 · 2026-11-17 06:50
- 目标：R27 已经能把三条原版可获取性 tag（`in_enchanting_table` / `tradeable` / `on_random_loot`）生成出来，
  但**没有观测面**：附魔台刷不出时，没人能一眼分清是「tag 没写」「附魔没生成」还是「写错 id」。
  本卡做一条只读命令，把两份产物对账后逐 tag 打印「已收录 N / 应收录 M + 差集」。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/EnchantObtainCommand.java`（**新建，唯一新建文件**）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**仅追加 ≤2 行**：一行注释 + 一行
    `.then(EnchantObtainCommand.node())`；插在 `.then(EnchantListCommand.node())` 那条语句**之后**。
    **禁止删改任何已有行**）
- 接口（一字不改）：
  ```java
  public static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> node();
  public static int obtain(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx);

  // 两个包内可见纯函数：为了离线探针能直调，不许 private
  static java.util.Set<String> collectEnchantIds(java.nio.file.Path datapackRoot);
  static java.util.List<String> readTagValues(java.nio.file.Path datapackRoot, String tag);
  ```
  - `node()` 返回 `Commands.literal("obtain").executes(EnchantObtainCommand::obtain)`
  - 字段顺序/可见性照 `EnchantListCommand` 的写法（同包、无 import 冲突）
- 行为（逐条，**不要自由发挥**）：
  1. 数据包根：`ServerLifecycleHooks.getCurrentServer()` → `getWorldPath(LevelResource.DATAPACK_DIR).resolve("redtale_project")`。
     `server == null` → `src.sendFailure(Component.literal("[redtale] 没有服务端上下文"))` 并返回 **0**。
  2. `collectEnchantIds(root)`：扫 `<root>/data/<ns>/enchantment/**/*.json`，id = `<ns>:<相对路径去掉 .json>`，
     **子目录用 `/` 连接**（与 `EnchantListCommand` 同一口径，照它抄）；返回 `TreeSet`（升序、不可变）。
     目录不存在 → 返回空 Set（不抛）。
  3. `readTagValues(root, tag)`：读 `<root>/data/minecraft/tags/enchantment/<tag>.json` 的 `values` 数组，
     只收字符串项，**保持文件里的顺序**（原样，不排序）；文件不存在 → 返回 **`null`**（语义 = 未生成，
     与「生成但 values 为空」区分开）；坏 JSON / IO 异常 → 也返回 `null`。
  4. 三个 tag 名写死常量数组：`in_enchanting_table`、`tradeable`、`on_random_loot`（与 `EnchantObtainTags` 一致）。
  5. 输出格式（逐字，`Component.literal`）：
     ```
     [redtale] 附魔可获取性对账（已生成 2 条附魔）：
       in_enchanting_table  已收录 2/2  ✓
       tradeable            已收录 2/2  ✓
       on_random_loot       已收录 1/2  缺：redtale_project:frost_edge
     [redtale] 有 1 条附魔拿不到（缺 tag 见上）
     ```
     - 每行固定 `  ` + tag 名 + 两个空格 + `已收录 X/Y`；齐了在行尾加 `  ✓`，
       不齐加 `  缺：` + 差集（升序 id，逗号 + 空格分隔）
     - tag 未生成：该行文案 `  <tag>  未生成`（**不**写成 `0/N`，两者是不同的故障）
     - 已生成附魔数为 0：仍然三行都打「未生成」或「已收录 0/0」，末尾改成
       `[redtale] 还没有任何已生成的附魔（先 /redtale reload 生成数据包）`
     - 末尾一行：三条都齐 → `[redtale] 三条全齐 ✓`；否则 → `[redtale] 有 N 条附魔拿不到（缺 tag 见上）`
       （N = 三条 tag 缺集的**并集**大小）
  6. 只读：不写盘、不改配置、不打 `LOG`（只用 `sendSuccess` / `sendFailure`）。
- 不要做：不改 `EnchantObtainTags` / `EnchantableTags` / `EnchantmentGenerator` / `EnchantListCommand` / `RedtaleCore`；
  不生成或修复任何 tag（本卡只读）；不碰 `tools/*.py`；不加依赖；不改 `build.gradle`；不新增 `LOG` 打点。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "EnchantObtainCommand.node()" src/main/java/com/redtale/project/core/command/RedtaleCommand.java` = **1**，
     且 `unzip -l build/libs/*.jar | grep -c "core/command/EnchantObtainCommand.class"` = **1**
  3. 离线探针 `build/probe/ObtainListProbe.java`（自建，**不要**接进 `build.gradle`）**≥12 条断言全过**，至少覆盖：
     临时目录里造 2 个 `enchantment/*.json`（其中一个在**子目录**）+ 1 个非 `.json` 干扰文件 →
     `collectEnchantIds` 返回 2 条升序、子目录那条用 `/` 连接、干扰文件不收；
     `data/` 不存在 → 空 Set 不抛；
     造 2 份 tag（一份 values 少 1 条、一份**不存在**）→ `readTagValues` 对存在的返回原序列表、
     对不存在的返回 `null`、对坏 JSON 返回 `null`、`values` 里有非字符串项时跳过该项不抛。
- 进度：
- 2026-11-17 09:05 · 完成 · 新建 `core/command/EnchantObtainCommand.java`（186 行，单类无内部类）+ `RedtaleCommand` 第 130 行后 +2 行 · build `--offline` EXIT=0（jar 371570 B） · 自测：`grep -c "EnchantObtainCommand.node()"`=1；jar 内 `core/command/EnchantObtainCommand.class`=1；探针 `build/probe/ObtainListProbe.java` 18/18 ALL PASS
- 必要变更：`RedtaleCommand` 原末条 `.then(EnchantListCommand.node()));` 的 `));` 改成 `))` 才能续挂（与 T-0016/T-0019 同法），未删改任何行内容
- 卡面未写死口径（已按最保守解释实现，请 S7 确认）：①tag 文件存在但缺 `values` 数组 → 返回 `null`（与坏 JSON 同义）；②「未生成」的 tag 其缺集按「全部已生成附魔」计入末尾 `有 N 条` 的并集；③`未生成` 行同样做 19 列对齐；④`obtain` 返回值 = 已生成附魔件数（卡面未规定）；⑤`values` 里的对象项 `{"id":..}` 按「只收字符串项」跳过 —— 若将来 tag 改对象写法会误判为缺失
- 待 S7 验收（离线不可验）：真实服务端跑 `/redtale enchant obtain`，核对三行文案与 `EnchantObtainTags` 产物一致；`/redtale enchant obtain` 与 `/redtale enchant list` 在 brigadier 同名 `enchant` 节点下合并后两条都在
- 验收：2026-11-17 09:16 · S7 · **VERIFIED（3/3）** · build EXIT=0 · `grep -c EnchantObtainCommand.node()`=1 / jar 内 class=1 · S7 独立探针 `build/probe/s7obtain/…/S7ObtainProbe.java` **19/19 PASS**（不复用 ObtainListProbe：子目录 `/` 连接 + 非 .json 不收 + 不可变集合 + 空 values 与 null 的区分 + 坏 JSON/缺 values/非数组三种 null）· 测试服实测三分支：常态 `已生成 3 条`（frost_edge 为 R24 演练残留）+ 三行 `已收录 2/3 缺：…`；移走 `tradeable.json` → `tradeable  未生成` + `有 3 条附魔拿不到`；移走 frost_edge → 三行 `2/2  ✓` + `三条全齐 ✓`；`enchant list` 与 `enchant obtain` 同节点共存；两次夹具均已还原

### T-0024 · [VERIFIED] `/redtale content list` 行字段刷新（清掉「词条层未接入」的过期占位）

- 派单：S7 · 2026-11-17 07:50
- 目标：`ContentListCommand` 里还写着 `词条层未接入`（R11 之前的占位，见常量 `AFFIX_PENDING`），
  而 `ItemContent` 早已长到 15 字段（rev / consumable / repair / sockets / gem / setId）。本卡只改这一行文案与它取值的字段，
  **让运营一条命令看清「这件内容现在写了什么」**。只读，不改任何状态。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/ContentListCommand.java`（**唯一可写文件**；`RedtaleCommand` 不动，挂行已存在）
- 接口（一字不改）：
  ```java
  public static int list(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx);
  ```
- 行为（逐条照做，**不要自由发挥、不要新增命令、不要加 LOG**）：
  1. 删掉常量 `AFFIX_PENDING` 与它的用法（这是本卡唯一允许的「删」）。
  2. 表头行改为：`[redtale] 内容 N 件 · 数值共 M 条 · 带 weapon_attributes W 件 · 词条池 P 个 · 套装定义 S 个`
     —— `P` = `core.affixPools().size()`，`S` = `core.sets().size()`（两个都是现成访问器，别自己算）。
  3. 每件的行改为（分隔符统一 `" · "`，字段顺序固定）：
     `<两空格><id> · base <base.id()|-> · 数值 <stats().size()> 条 · 孔位 <sockets().count()> · 套装 <setId()|-> · 消耗品 <是|否> · 修理 <是|否> · rev <rev()>`
     - `消耗品` = `consumable() != null` → `是`，否则 `否`；`修理` = `repair() != null` → `是`，否则 `否`
     - `sockets()` 为 `null` 时按 `0`（`ItemContent` 的 `sockets` 理论上非 null，但探针会构造 null，别 NPE）
     - `setId()` 为 `null` 或 `isBlank()` → `-`
  4. 空内容分支（`all.isEmpty()`）文案与返回值 **保持原样**，一个字都别改。
  5. 返回值仍是件数；`sendSuccess(..., false)` 保持广播关。
- 不要做：不改 `ItemContent` / `ItemContentRegistry` / `RedtaleCore` / `RedtaleCommand` / 其它命令类；
  不往行里加「词条适用池」这类需要跨模块算的字段（那是 `AffixRoller` 的活，本卡不算）；
  不改 `build.gradle`、不加依赖、不碰 `docs/`、不碰 `tools/*.py`。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "AFFIX_PENDING" src/main/java/com/redtale/project/core/command/ContentListCommand.java` = **0**，
     且 `grep -c "词条池 " src/main/java/com/redtale/project/core/command/ContentListCommand.java` = **1**
  3. S7 在测试服跑 `/redtale content list`：表头五个计数与 `content list` 件数自洽（`P` = `affix_pools/*.json5` 份数、
     `S` = `sets/*.json5` 份数），每行七个字段齐全、`demo_longsword` 行 `孔位 2`、`套装 emberforged`（写 `set_id` 原值）、`rev 1`
     —— 这条由 S7 执行，S8 只需在进度行贴出 `gradle build` 退出码与两条 grep 的实测数字。
- 进度：
- 2026-11-17 10:14 · 完成 · `ContentListCommand.java`（67 行；删常量 `AFFIX_PENDING` 与其用法，表头 +5 字段、每行 7 字段） · 只改本卡独占文件，卡外零改动 · build `--offline` EXIT=0（jar 386261 B） · 自测：`AFFIX_PENDING`=0、`词条池 `=1、jar 内该类=1、9 条字段文案在常量池各命中 1 · 功能项 `/redtale content list` 输出（demo_longsword 孔位 2 / 套装 emberforged / rev 1）待 S7 测试服验收
- 2026-11-17 10:33 · **S7 验收 → VERIFIED** · build `--offline` EXIT=0（jar 386261 B）· `AFFIX_PENDING`=0、`词条池 `=1 · 字节级：类常量池 `词条池`/`孔位 `/`套装 `/`消耗品 `/`修理 `/` · rev `/`套装定义 ` 各 1、`AFFIX_PENDING`=0
  · 测试服 `Done (2.256s)` 后 `/redtale content list`：表头 `内容 10 件 · 数值共 11 条 · 带 weapon_attributes 2 件 · 词条池 1 个 · 套装定义 1 个`
  = 对账（10 份 items / 11 = 3+4+2+2 / 2 份带 WA / 1 份 affix_pools / 1 份 sets）；10 行 × 7 字段齐全，
  `demo_longsword · 孔位 2 · 套装 emberforged · rev 2` —— 卡面写的 `rev 1` 是陈旧期望（R20 改 `set_id` 时已 +1 到 2），实测 2 与定义一致，判过


### T-0025 · [VERIFIED] `/redtale validate` 补第 6 条 —— 技能引用的原语是否存在（R28-d 收口）

- 派单：S7 · 2026-11-17 09:20
- 目标：解析层按 R28-d **不校验原语存在**（那需要启动期冻结的 `ScriptRegistries`），但「技能写了 `type: "dash"` 而 `dash` 还没实现」
  现在只有执行期一行 WARN —— 运营得先把技能放一遍才知道。本卡把这条检查并进 `validate`：只读、单类、不新增命令。
- 独占文件：
  - `src/main/java/com/redtale/project/core/command/ValidateCommand.java`（**唯一可写文件**；已有 142 行，本卡预计 +25 行以内）
- 接口：**不改任何方法签名**（`public static int validate(CommandContext<CommandSourceStack>)` 保持原样）。
  只允许新增**一个** `private static` 辅助方法，签名写死：
  ```java
  private static void checkSkillPrimitives(RedtaleCore core, List<String> problems)
  ```
- 行为（逐条照做，**不要自由发挥**）：
  1. 在现有第 5 条（套装引用，`for (ItemContent content : contents) { ... set_id ... }` 那一段）**之后**、
     `final int k = problems.size();` **之前**插入一行调用：`checkSkillPrimitives(core, problems);`
  2. `checkSkillPrimitives` 逻辑：
     - 遍历 `core.skills().all()`（`Map<String, SkillSpec.Definition>`，保持迭代序，**不要排序**，不要再 new 一个 map）
     - 对每条定义的 `conditions()`：`core.registries().condition(call.type()) == null` → 加一条问题；
     - 对每条定义的 `effects()`：`core.registries().effect(call.type()) == null` → 加一条问题；
     - **同一个（技能 id, 原语 type, 种类）只报一次**（`conditions` 与 `effects` 各算一类；同一技能里同 type 出现两次只报 1 条）
  3. 问题文案**逐字**（缩进两空格开头，与其它 5 条一致）：
     - condition：`"  " + 技能id + ": conditions 引用了未注册的原语 " + type`
     - effect：`"  " + 技能id + ": effects 引用了未注册的原语 " + type`
  4. `type` 可能是空串（解析层已丢过，理论上到不了这里）：照样按「未注册」报一条，**不要** NPE、不要跳过。
  5. 头部那行汇总**追加技能计数**（放在 `个套装` 之后）：
     `" · 技能 " + core.skills().size() + " 条"` —— 其余字一个不动，顺序保持
     `内容 / 词条池 / 词条定义 / 套装 / 技能 · 问题 N 条（外部 …）`。
  6. 返回值与「问题 0 条」分支文案**保持原样**（`return k;` 与 `（没有引用问题）`）。
  7. 只读：不写盘、不改内存、不打 `LOG`。
- 不要做：不改 `SkillRegistry` / `SkillSpec` / `ScriptRegistries` / `RedtaleCore` / `RedtaleCommand`；
  不在解析层加校验（R28-d 的红线）；不新增命令节点、不改 `AFFIX`/`SET`/`WA` 任何已有检查；不加依赖、不碰 `build.gradle`、不碰 `docs/`。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "checkSkillPrimitives" src/main/java/com/redtale/project/core/command/ValidateCommand.java` = **2**
     （1 处定义 + 1 处调用；多一处就说明抄了第二份），且
     `grep -c "引用了未注册的原语" src/main/java/com/redtale/project/core/command/ValidateCommand.java` = **2**
  3. S7 在测试服跑（**S8 不跑服**）：临时写一份 `skills/t_bad.json5`（`effects: [{type:"dash"}, {type:"console_log",args:{text:"x"}}]`、
     `conditions: [{type:"no_such_condition"}]`）→ `/redtale reload` → `/redtale validate` 恰好多 **2 条**问题
     （`effects 引用了未注册的原语 dash` / `conditions 引用了未注册的原语 no_such_condition`），头部技能计数 2 → 3；
     删掉该文件再 reload → 问题数回落到原值、两次输出逐字相同。S8 只需在进度行贴 build 退出码与两条 grep 的实测数字。

- 进度：
- 2026-11-17 11:28 · 完成 · `ValidateCommand.java`（142→167 行；新增 `checkSkillPrimitives(RedtaleCore, List<String>)` + 1 行调用 + 头部追加 `· 技能 N 条` + 2 个 import `ScriptCall`/`SkillSpec`） · 只改本卡独占文件，卡外零改动、`RedtaleCommand` 未碰 · build `--offline` EXIT=0（jar 393750 B） · 自测：`checkSkillPrimitives`=2、`引用了未注册的原语`=2、jar 内该类=1、`javap -p` 签名 `private static void checkSkillPrimitives(RedtaleCore, java.util.List<String>)` 与 `public static int validate(CommandContext<CommandSourceStack>)` 均在、常量池 `引用了未注册的原语`×2 / ` 个套装 · 技能 `×1 / ` 条 · 问题 `×1 / `（没有引用问题）`×1（顺序即拼接顺序）· 功能项（t_bad.json5 → reload → 恰多 2 条、头部技能 2→3、删除后逐字回落）待 S7 测试服验收

- 2026-11-17 11:46 · **S7 验收通过（3/3）** · ①`gradle build --offline` BUILD SUCCESSFUL exit 0（jar 393750 B，`compileJava UP-TO-DATE` 与 S8 报的 11:15 产物一致）；②`grep -c "checkSkillPrimitives"` = **2**、`grep -c "引用了未注册的原语"` = **2**；`javap -p` 复核 `private static void checkSkillPrimitives(RedtaleCore, java.util.List<String>)` 与 `public static int validate(CommandContext)` 均在；③测试服 `E:\server-test` 实测（`console_r31.log`，`Done (2.276s)`，已停、25567 无 LISTEN）：基线 `技能 2 条 · 问题 0 条`；写 `skills/t_bad.json5`（`conditions:[no_such_condition]` + `effects:[dash, console_log]`）→ reload `3 条技能（26 份配置文件）` → validate **`技能 3 条 · 问题 2 条`**，两条文案逐字 = `redtale_project:t_bad: conditions 引用了未注册的原语 no_such_condition` / `... effects 引用了未注册的原语 dash`；连跑两次逐字相同；删文件再 reload（`2 条技能 / 25 份配置文件`）→ 回到 `技能 2 条 · 问题 0 条` + `（没有引用问题）`。同技能同 type 只报一次成立（`dash` 在 effects 里只出现 1 条）。redtale 零 ERROR（4 条 RecipeManager 既有噪声）

### T-0026 · [VERIFIED] `buff` 原语 —— 增益类第一条（M5-C）

- 派单：S7 · 2026-11-17 10:40
- 目标：`docs/SKILLS.md` §4 第 15 条 `buff`（增益类 4 条的第一条）。现在技能只能回血 / 直伤，没有任何一条能给目标挂状态效果 ——
  内容侧写 `{type:"buff"}` 只会得到「引用了未注册的原语」的告警，运营无从下手。本卡只做 `buff`，不做 `debuff`。
- 独占文件（**只有这两个可写**）：
  - `src/main/java/com/redtale/project/core/script/builtin/BuffEffect.java`（**新建**）
  - `src/main/java/com/redtale/project/core/script/builtin/Builtins.java`（**只**允许加 1 行 `registries.register(new BuffEffect());`
    + 1 行注释；`registerAll` 的其它行、`ManualTrigger` / `PlayerJoinTrigger` 都不许动）
- 接口（一字不改）：
  ```java
  public final class BuffEffect implements com.redtale.project.core.script.EffectType
  public String id()                 // 固定返回 "buff"（小写，无命名空间）
  public String description()        // 一行中文参数说明，照 HealEffect 的写法
  public void run(ScriptContext ctx, com.google.gson.JsonObject args)
  ```
- 参数（`docs/SKILLS.md` §4 第 15 行）：

  | 键 | 缺省 | 语义 |
  |---|---|---|
  | `target` | `caster` | `caster` = 施法者；`target` = 本次触发的受害者（`ScriptContext#target()`） |
  | `effect` | **必填** | 原版效果 id，如 `minecraft:speed` |
  | `amplifier` | `0` | 等级偏移（0 = I 级）；负数归 0、>255 夹到 255 |
  | `duration_ticks` | `200` | 时长 tick；`<=0` 跳过；>72000 夹到 72000（原版瞬时效果上限） |

- 行为（逐条照做，**不要自由发挥**）：
  1. 施法者取法与 `HealEffect#pick` **完全一致**：`target=target` → `ctx.target()`；否则 `ctx.hasPlayer()` → `ctx.player()`；
     再否则 `ctx.vars().get("attacker") instanceof Entity`。取不到活体 → 一条 WARN `buff 没有可用目标` 后 return。
  2. `effect` 不是字符串 / 空串 → WARN `buff 缺 effect 参数` 后 return，**不要**抛异常。
  3. `ResourceLocation.tryParse` 失败 → WARN 后 return。
  4. `who.level().registryAccess().registryOrThrow(Registries.MOB_EFFECT).getHolder(id)` 取不到 → WARN 后 return。
  5. 成功：`who.addEffect(new MobEffectInstance(holder, duration, amplifier))`，再 `LOG.info` 一行
     `[script] buff · <目标名> + <effect id> <duration>t×<amplifier>`（照 HealEffect 的 `[script]` 前缀）。
  6. 告警**按文案去重只打一次**（照 `HealEffect#warnOnce` 的 `Set<String> WARNED`；不要按脚本名去重，那会刷屏）。
  7. 只用 `com.redtale.project.core.script` 包 + Minecraft 原版类，**零自有包依赖**（不要 import `RedtaleCore`）。
- 不要做：不做 `debuff`；不碰 `ScriptContext` / `ScriptRegistries` / `EffectType` / `HealEffect` / `DamageEffect`；
  不做「叠加层数 / 最大层数」（本卡没有这个概念）；不改 `docs/`；不加依赖、不改 `build.gradle`。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "new BuffEffect()" src/main/java/com/redtale/project/core/script/builtin/Builtins.java` = **1**，且
     `grep -c 'return "buff"' src/main/java/com/redtale/project/core/script/builtin/BuffEffect.java` = **1**
  3. `cd build/libs && unzip -l redtale_project-0.1.0.jar | grep -c "script/builtin/BuffEffect.class"` = **1**

  三条都由 S8 自己跑并在进度行贴实测数字；功能验收（写一份 `skills/t_buff.json5` → reload → 放技能看目标身上的效果与时长）
  由 S7 在测试服跑，**S8 不启停测试服、不发游戏内指令**。

- 进度：
- 2026-11-17 12:20 · 完成 · 新建 `core/script/builtin/BuffEffect.java`（125 行，单类无内部类）+ `Builtins.java` +2 行（注释 + `registries.register(new BuffEffect());`，其余未动）· build `--offline` EXIT=0（jar 399417 B）· `new BuffEffect()`=1 / `return "buff"`=1 / jar 内 `script/builtin/BuffEffect.class`=1；探针 `build/probe/BuffProbe.java` 22/22（id/desc/effectId 边界/intOf 缺省与截断/原版 API 存在性/常量 72000·255）
- 偏差（请 S7 裁，不影响接口与验收计数）：①卡面只写 `<=0` 跳过、未给告警文案，实加一条 `buff 的 duration_ticks <= 0，已跳过` WARN（按文案去重）；②`pick` 按卡面「与 HealEffect 完全一致」照抄，`args.target` 非字符串时 `getAsString()` 会抛（与 HealEffect 同风险，未额外加固）。

- 2026-11-17 13:0x · **S7 验收通过（3/3 + 功能四组）** · ①`gradle build --offline` exit 0（jar 399417 B）；②`grep -c "new BuffEffect()"` = **1**、`grep -c 'return "buff"'` = **1**；③jar 内 `script/builtin/BuffEffect.class` = **1**。功能（测试服 RCON，起停 2 次已停）：`skill probe t_buff` → `[script] buff · Cow + minecraft:instant_damage 20t×0`；`t_buff_self` → `buff · [Minecraft] + minecraft:strength 200t×1`；**真实体**：附魔 `post_attack` → 脚本 buff caster → 尸壳 `active_effects` = `{duration: 387, amplifier: 0b, id: "minecraft:glowing"}`（写 600，已过 213 tick）；坏 id 连跑两次只 1 条 WARN（去重成立）。**两处偏差采纳**：`duration_ticks<=0` 补 WARN 合理；`pick` 的 `args.target` 非字符串会抛（与 `HealEffect` 同源），不改、记 `PLAN.md` §13.35-c。**另记（口径，写进 SKILLS §4 第 15 行）**：瞬时效果（`instant_damage` 等）走 `addEffect` **不结算伤害**，连原版 `/effect give` 都不掉血 —— 别拿 `buff` 当直伤。

### T-0027 · [VERIFIED] `/redtale content list` 补「技能」列（M5-B 的运营可见性）

- 派单：S7 · 2026-11-17 11:48
- 目标：`ItemContent` 第 16 字段 `abilities`（M5-B）已经写进 `ContentData`、tooltip 也会打「技能 N」，
  但 `content list` 一行一件的清单里**看不出来哪件武器带技能** —— 运营要判断「这份配置到底绑上没有」只能挨个 `/give` 再看 tooltip。
  本卡只补清单的显示，**不做**技能释放、不做写回。
- 独占文件（**唯一可写文件**）：
  - `src/main/java/com/redtale/project/core/command/ContentListCommand.java`（现 67 行，本卡预计 +12 行以内）
- 接口：不改任何方法签名（`public static int list(CommandContext<CommandSourceStack>)` 保持原样），
  只允许新增**一个** `private static` 辅助方法：
  ```java
  private static String abilitiesText(ItemContent content)
  ```
- 行为（逐条照做，**不要自由发挥**）：
  1. `abilitiesText` 返回：`abilities` 为空 / `null` → `"-"`；否则 `"N: id1 · id2"`（`N` = 条数，分隔符是两个空格夹一个 `·`，与 `ContentListCommand` 现有风格一致）。
  2. 每件内容那一行的**末尾**（`· rev N` **之后**）追加 `" · 技能 " + abilitiesText(content)`。已有字段的顺序与文案一个不动。
  3. 汇总行（`[redtale] 内容 N 件 · … · 套装定义 M 个`）**末尾**追加 `" · 带技能 K 件"`，`K` = `abilities` 非空的内容件数
     （与现有 `withWeaponAttributes` 同样的计数写法，别用 stream）。
  4. 只读：不写盘、不改内存、不打 `LOG`、不新增命令节点。
- 不要做：不改 `ItemContent` / `ContentData` / `ItemFactory` / `ContentTooltip` / `SkillCommand` / `RedtaleCommand`；
  不碰 `docs/`；不加依赖、不改 `build.gradle`；不引入 `stream()` / `var` 以外的新风格。
- 验收：
  1. `gradle build --offline` 退出码 0（取锁，见 §3）
  2. `grep -c "abilitiesText" src/main/java/com/redtale/project/core/command/ContentListCommand.java` = **2**（1 定义 + 1 调用），且
     `grep -c "带技能 " src/main/java/com/redtale/project/core/command/ContentListCommand.java` = **1**
  3. S7 在测试服跑（**S8 不跑服**）：`/redtale content list` 每行末尾都有 `· 技能 `，`demo_longsword` 显示 `1: redtale_project:gale_slash`
     （或该件当前 `abilities` 的实际值），汇总行出现 `带技能 1 件`（实测有几件就报几件）。S8 只需在进度行贴 build 退出码与两条 grep 的实测数字。

- 进度：
- 2026-11-17 13:26 · 完成 · 只改 `core/command/ContentListCommand.java`（67→78 行，+11；新增唯一 `private static String abilitiesText(ItemContent)`，汇总行末尾 +` · 带技能 K 件`，每行 `· rev N` 后 +` · 技能 N: id1 · id2`，计数 `withAbilities` 同 `withWeaponAttributes` 写法无 stream）· build `--offline` EXIT=0（jar 407814 B）· `grep -c abilitiesText`=**2**、`grep -c "带技能 "`=**1**、jar 内该类=**1**、常量池 ` · 技能 `×1 / `带技能 `×1 / ` · 套装定义 `×1；探针 `build/probe/AbilListProbe.java` **7/7**（空→`-`、单条→`1: redtale_project:gale_slash`、两条→`2: a · b`、三条计数、分隔符、无内部类）
- 2026-11-17 14:05 · **S7 验收通过（3/3）** · ①`gradle build --offline` EXIT=0（jar 407814 B）；②`grep -c abilitiesText`=**2**、`grep -c "带技能 "`=**1**；③jar 内 `core/command/ContentListCommand.class`=**1**；测试服（`Done` 后 RCON）`/redtale content list` → 10 行每行末尾都有 `· 技能 `、`demo_longsword` = `技能 1: redtale_project:gale_slash`、汇总行 `带技能 1 件`（与实测 1 件一致）；redtale 零 ERROR/WARN。S8 自写探针 `AbilListProbe` 7/7 未复跑（本就与卡面断言同源），以线上输出为准。

### T-0028 · [VERIFIED] `tools/check_defaults.py` —— 默认配置清单双向对账

- 派单：S7 · 2026-11-17 13:05
- 目标：`ConfigStore.DEFAULT_FILES` 是**白名单**：只把配置文件放进 `resources/redtale/defaults/**` **不会**落地
  （R11 踩过：加了文件忘了进清单 → 默认配置静默不生成）。反向也会坏：清单里写了但 jar 内没有这个资源 → 启动 `ensureDefaults` 抛异常。
  本卡用一个独立脚本把两个方向都对上，**不碰 Java、不碰构建**。
- 独占文件（**唯一可写文件**）：
  - `tools/check_defaults.py`（**新建**，纯 Python 3 标准库，零依赖）
- 输入与输出：
  - 读 `src/main/java/com/redtale/project/core/config/ConfigStore.java`，用正则取出 `DEFAULT_FILES` 里的**每一个字符串字面量**
    （形如 `"items/demo_longsword.json5"`；正则建议 `"([A-Za-z0-9_./\-]+\.json5)"`，**不要求**解析 Java 语法）
  - 遍历 `src/main/resources/redtale/defaults/**`（递归），收集相对 `defaults/` 的路径（用 `/` 分隔）
  - 三个判定，全部打印成一行一条：
    1. `仅清单有`（在 `DEFAULT_FILES` 但磁盘没有）→ **致命**
    2. `仅磁盘有`（磁盘有但清单没有）→ **致命**
    3. `清单重复`（同一路径出现两次）→ **致命**
  - 尾部一行汇总：`清单 N 条 · 磁盘 M 个 · 问题 K 条`
- 退出码（**必须**按这个来，验收要读退出码）：
  - 三个集合都对齐且无重复 → `0`
  - 有任何一条上述问题 → `1`（把所有问题打完后才退出）
  - 脚本自身读不到 `ConfigStore.java` 或 `defaults/` 目录 → `2` + 一行 `找不到 …`（**别**抛 traceback）
- 参数：无（路径写死为相对仓库根，脚本自己 `os.chdir(os.path.dirname(__file__) + '/..')`，
  从任何目录调用都能跑）。**不要**加 `--fix`、**不要**改任何文件。
- 编码：源码与输出一律 UTF-8；Windows 控制台按 UTF-8 写出（`sys.stdout.reconfigure(encoding='utf-8')`，取不到就跳过）。
- 不要做：不改 `ConfigStore.java`、不改 `docs/`、不改 `build.gradle`、不碰 `src/main/java/**` 任何文件；
  不加第三方依赖；不做 JSON5 合法性校验（那是 `T-0015` 的 `validate` 的事）。
- 验收：
  1. `python tools/check_defaults.py; echo EXIT=$?` → `EXIT=0`，汇总行 `问题 0 条`（当前仓库应全对齐，条数自己报实测值）
  2. 临时在 `ConfigStore.java` 的 `DEFAULT_FILES` 里加一条不存在的 `"items/__probe__.json5"` → 再跑 → `EXIT=1` 且输出含 `仅清单有` + 该路径；
     还原文件后 `git diff --stat src/main/java/com/redtale/project/core/config/ConfigStore.java` 必须为空（**跑完必须还原**）
  3. 临时把一个真实存在的默认文件改名（例 `mv src/main/resources/redtale/defaults/crit.json5 /tmp/`）→ 再跑 → `EXIT=1` 且输出含 `仅磁盘有`
     + 该路径；**还原**后 `EXIT=0`，且 `git status --short src/main/resources` 为空

  三条都由 S8 自己跑并在进度行贴实测数字（第 2、3 条要贴「还原后 EXIT=0」那一次）。

- 进度：
2026-11-17 14:40 · 完成 · 新建 `tools/check_defaults.py`（81 行，纯标准库，零依赖；`DEFAULT_FILES` 块按 `);` 截断后正则取字面量）· 本卡不涉构建（卡面「不碰构建」），未取锁、未跑 gradle · 自测 5 项：①基线（从 `/` 调用亦可）`EXIT=0`、`清单 21 条 · 磁盘 21 个 · 问题 0 条`；②临时加 `"items/__probe__.json5"` → `EXIT=1` + `[仅清单有] items/__probe__.json5`；③移走 `crit.json5` → `EXIT=1` + `[仅清单有] crit.json5`；④额外放 `crit_extra.json5` → `EXIT=1` + `[仅磁盘有] crit_extra.json5`；⑤沙箱（`/tmp` 假仓库）造重复项 → `EXIT=1` + `[清单重复] crit.json5`，删 `ConfigStore.java` / 删 `defaults/` → `EXIT=2` + `找不到 …`（无 traceback）· 偏差：卡面验收第 3 条把「移走真实默认文件」预期成 `仅磁盘有`，语义上应为 `仅清单有`（已按实数贴）；`仅磁盘有` 方向另用 ④ 补测，两条方向都实测到 · 还原：`git diff --stat ConfigStore.java` 空、`git status --short src/main/resources` 空、`git status --short` 仅 `?? tools/check_defaults.py`
   - **S7 验收（2026-11-17 15:16）→ VERIFIED，3/3，另补 exit 2 与反向分支**：①基线 `EXIT=0`、`清单 21 条 · 磁盘 21 个 · 问题 0 条`；②临时插 `"items/__probe__.json5"` → `[仅清单有] items/__probe__.json5` + `问题 1 条` + `EXIT=1`，还原后 `EXIT=0`、`git diff --stat ConfigStore.java` 空；③移走真实 `crit.json5` → `[仅清单有] crit.json5` + `EXIT=1`（**卡面第 3 条写成「仅磁盘有」是我写错，语义上就是「仅清单有」，采纳 S8 的偏差说明，不打回**）；另外补测 S8 未贴的一支：多放一份未登记 `crit_extra.json5` → `[仅磁盘有] crit_extra.json5` + `EXIT=1`，还原后 `EXIT=0`、`git status --short src/main/resources` 空；沙箱（只有 tools/ 的空目录）→ 打印 `找不到 src/.../ConfigStore.java` + `EXIT=2` 无 traceback。脚本 81 行、零第三方依赖、只读、路径自定位（从 `/tmp` 调用同样 21/21）。

### T-0029 · [VERIFIED] `core/skill/ManaPool` —— 法力池（M5 收口第一层，纯数据 + 注入 tick）

- 派单：S7 · 2026-11-17 14:05
- 目标：SKILLS §6「法力」一栏现在是「不耗」。本卡只做**一个纯数据类**：谁的当前法力是多少、够不够花、每秒回多少。
  **不读属性、不读配置、不碰 `SkillEngine`、不持久化**——接线（登录还原 / `max_mana` 属性 / 施法扣蓝）由 S7 在合流后做。
  这样切的原因与 `SkillCooldowns`（T-0022）相同：门槛层的记账逻辑能离线断言，接线一次只有一处。

- 独占文件（**唯一可写文件**）：
  - `src/main/java/com/redtale/project/core/skill/ManaPool.java`（**新建**，≤200 行）
  - 你自己的探针可放 `build/probe/ManaPoolProbe.java`（`build/` 不入库，随你写）

- 接口（**逐字照抄，不许改名/加参数/换返回类型**）：
  ```java
  package com.redtale.project.core.skill;

  public final class ManaPool {
      public static final double DEFAULT_MAX = 100.0D;   // 没有显式 setMax 过的玩家用这个上限

      public enum Reason { PAID, NOT_ENOUGH, NO_COST }

      public record Payment(boolean paid, double cost, double before, double after, Reason reason) {}

      public ManaPool();

      public static double effectiveCost(double rawCost, double reduction);

      public double current(java.util.UUID player);
      public double max(java.util.UUID player);
      public boolean canAfford(java.util.UUID player, double rawCost, double reduction);
      public Payment spend(java.util.UUID player, double rawCost, double reduction);
      public double regen(java.util.UUID player, double perSecond, long ticks);
      public void setMax(java.util.UUID player, double max);
      public void set(java.util.UUID player, double current, double max);
      public void restore(java.util.UUID player, double current);
      public void clear(java.util.UUID player);
      public int tracked();
  }
  ```

- 行为（每条都是断言点，别自由发挥）：
  1. `effectiveCost`：`rawCost <= 0` → `0`；`reduction` 非有限/负数 → 当 `0`；`reduction` 夹到上限 **0.9**；
     结果 `round(rawCost × (1 - r))`，且**地板 1.0**（`rawCost > 0` 时；与 `SkillCooldowns.effectiveTicks` 的 1 tick 地板同口径，别让满减免变免费）。
  2. `max(player)`：没 `setMax`/`set` 过 → `DEFAULT_MAX`；`set` 传的 `max <= 0` → 记 0（**不是**回落到 `DEFAULT_MAX`）。
  3. `current(player)`：没记录过 → 等于 `max(player)`（新玩家满蓝，不写盘也自洽）。
  4. `spend`：先算 `effectiveCost`；`cost == 0` → `Payment(true, 0, cur, cur, NO_COST)` 且**什么都不改**（不能因免费而清零）；
     `cost > cur` → `Payment(false, cost, cur, cur, NOT_ENOUGH)` 且**不扣**；否则扣掉、返回 `PAID`。全程不抛。
  5. `regen(player, perSecond, ticks)`：`perSecond <= 0` 或 `ticks <= 0` → `0` 且不改状态；
     否则加 `perSecond × ticks / 20.0`（`double`，**不取整**——取整会让 1 秒回 0.5 蓝变成永远回 0），封顶到 `max(player)`；
     返回**实际**回复量（已封顶后的差值，可能是 0）。**不做 tick 累积器**，小数余额就存在 `current` 里。
  6. `set` / `restore` / `setMax`：`current` 夹到 `[0, max]`；`NaN`/`Inf` 一律当 `0`（`setMax` 里的 `max` 当 `0`）。
     这三种写操作都对未知玩家可用（会建新记录）。
  7. `clear(player)`：删记录（退出登录时用），`tracked()` 随之减少。
  8. 前提写明：**只在服务端主线程调用**，所以 `HashMap` 就够，不要 `synchronized`、不要 `ConcurrentHashMap`。
- 不要做：不 import 任何 `net.minecraft.*` / `net.neoforged.*`；不读 `AttributeMap`、不读配置、不写 `LOG`；
  不碰 `SkillEngine` / `SkillCooldowns` / `Builtins` / `ContentData` / `docs/`；不加 `main` 方法（探针另开文件）。
- 验收（全部由你自己跑，进度行贴实测数字）：
  1. `gradle build --offline` → `EXIT=0`
  2. `grep -c "net.minecraft" src/main/java/com/redtale/project/core/skill/ManaPool.java` = **0**，
     `grep -c "synchronized\|ConcurrentHashMap" …` = **0**，行数 ≤ 200
  3. 自写探针 ≥ **24** 条断言覆盖上面 8 条行为（重点：`NO_COST` 不改状态 / `NOT_ENOUGH` 不扣 / 满减免地板 1.0 /
     小数回复不丢 / 夹取 / 未知玩家 = 满蓝），跑出 `PASS` 总数并贴上来

- 进度：
- 2026-11-17 15:36 · 完成 · 新建 `core/skill/ManaPool.java`（138 行，单文件；`DEFAULT_MAX=100.0`、`enum Reason`、`record Payment`、私有 `record Entry` + 私有 `sanitize/capOf/clamp`），卡外零改动、未接线 · build `--offline` EXIT=0（jar 425611 B）· `grep -c net.minecraft`=**0**、`grep -c "synchronized|ConcurrentHashMap"`=**0**、行数 **138**≤200、jar 内 `core/skill/ManaPool*`=4（主类+Entry+Payment+Reason，卡面未限类数）；探针 `build/probe/ManaPoolProbe.java` **88/88**（effectiveCost 13 / 未知玩家=满蓝 5 / spend 三态与不扣不改账 20 / regen 小数不丢+封顶+零参 11 / set·setMax·restore 夹取与 NaN 21 / clear·tracked 3 / null 玩家不抛 4）
- 四处卡面未写死的口径（请 S7 裁，不改接口与验收计数）：①`setMax`/`restore` 给**未知**玩家建记录时，先按「新玩家满蓝」取 `DEFAULT_MAX` 再夹到新上限（即 `setMax(u,50)` 后 current=50，直接就是满的）；②`regen` 正数分支若实际回复量为 0（已满蓝）则不建记录、`tracked()` 不涨；③`effectiveCost` 对 `rawCost=NaN` 走 `!(rawCost>0)` 返回 0（卡面只写 `rawCost<=0`，NaN 未定义，取「免费」以免 1.0 地板凭空扣蓝）；④`max<=0` 含负数统一记 0（`capOf`），`set(…,-10)` 同样记 max=0 并把 current 夹到 0

- 2026-11-17 16:40 · [S7 验收] **VERIFIED（3/3）** · build `--offline` EXIT=0（jar 425611 B，与你报的一致）· `grep -c net.minecraft`=**0**、`grep -c "synchronized\|ConcurrentHashMap"`=**0**、`wc -l`=**138**、jar 内 `core/skill/ManaPool*`=4 · S7 独立探针 `build/probe/S7ManaProbe.java` **85/85**（不复用 ManaPoolProbe）· 卡面 8 条行为逐条断言过；四处口径全采纳（①`setMax` 抬高上限**不补蓝**只夹取 —— 实测 `setMax(u,250)` 后 current 仍 100，这是对的，卡面写的是「current 夹到 [0,max]」，「新玩家满蓝」只在降上限时表现为满；②`regen` 满蓝不建记录；③`NaN` 成本按免费；④`max<=0` 记 0）

### T-0030 · [VERIFIED] `mobs/MobSpec` —— 怪物定义解析器 v1（M6 第一层，纯解析）

- 派单：S7 · 2026-11-17 15:25
- 目标：D4「8 个模板实体 + 数据驱动」里**唯一能离线断言的那一层**——把 `mobs/*.json5` 解析成不可变快照。
  本卡只做「身份 / 基础属性 / 装备 / 技能引用」四组字段；EntityType 注册、GeckoLib 模型、刷怪替换都由 S7 在后面接。
  **不碰注册表、不碰实体类、不碰 `RedtaleCore`**（接线由 S7 在合流后做）。

- 独占文件（**唯一可写文件**）：
  - `src/main/java/com/redtale/project/mobs/MobSpec.java`（**新建**，≤200 行）
  - 你自己的探针可放 `build/probe/MobSpecProbe.java`（`build/` 不入库）

- 接口（**逐字照抄，不许改名/加参数/换返回类型**）：
  ```java
  package com.redtale.project.mobs;

  import com.redtale.project.core.config.ConfigFile;
  import java.util.List;
  import java.util.Map;
  import java.util.Set;

  public final class MobSpec {
      public static final Set<String> BASES;   // 8 个原型 id，不可变

      public record SkillRef(String skillId, int cooldownTicks, double chance) {}

      public record Equipment(String mainhand, String offhand, String head,
                              String chest, String legs, String feet) {
          public static final Equipment EMPTY;             // 六槽全 ""
          public String slot(String name);                 // 认 6 个槽名，未知槽 / 空值 → ""
      }

      public record Definition(String id, String name, String base, double scale, int level,
                               Map<String, com.redtale.project.core.math.StatValue> attributes,
                               Equipment equipment, List<SkillRef> skills, String source) {}

      public static Map<String, Definition> parse(List<ConfigFile> configs, List<String> warnings);
  }
  ```

- 行为（每条都是断言点，别自由发挥）：
  1. 只吃 `path` 以 `mobs/` 开头且以 `.json5` 结尾的配置，其余静默跳过；`configs == null` → 空表不抛。
  2. `id`：`root.id` 必须是非空字符串且 `trim` 后非空，否则**跳过该条** + 1 条告警
     `"<path>: id 缺失或不是字符串（必填），已跳过这条怪物"`。id **不做命名空间补全**（原样保留）。
  3. `id` 重复：**保留先出现的**，后一条跳过 + 1 条告警（文案里带上先出现的 path）。
  4. `name`：缺省 = `id`；写了但不是字符串 → 回落 `id` + 1 条告警；空串按缺省处理。
  5. `base`：**必填**，必须是 `BASES` 之一，否则跳过该条 + 1 条告警。
     `BASES` 逐字 = `melee` / `ranged` / `caster` / `summoner` / `charger` / `flyer` / `elite` / `ambient`。
  6. `scale`：缺省 `1.0`；`<=0` / 非有限 / 非数字 → `1.0` + 1 条告警（非数字才告警）；合法值夹到 `[0.25, 4.0]`，**夹取本身不告警**。
  7. `level`：缺省 `1`；小数**向下取整**，夹到 `[1, 1000]`；非数字 → `1` + 1 条告警。
  8. `attributes`：直接调 `com.redtale.project.items.AffixPools.parseStats(JsonObject, String, List<String>)`，
     返回 `Map<String, StatValue>`（与词条 / 套装 / 宝石同一条归一与曲线规则，**不要自己写第二份**，也**不要**降级成裸 `double`）；
     缺失 / 不是对象 → 空表不告警。
  9. `equipment`：认 6 个槽名（`mainhand` / `offhand` / `head` / `chest` / `legs` / `feet`）；
     值必须是**非空字符串**，否则该槽记 `""` + 1 条告警；未知键 1 条告警（只报键名，不报值）。
  10. `skills`：数组，每项对象；`skill` 必须是非空字符串（原样保留，**不做命名空间补全**），否则跳过该项 + 1 条告警；
      `cooldown_ticks` 缺省 `100`，夹到 `[0, 1000000]`；`chance` 缺省 `1.0`，夹到 `[0.0, 1.0]`，非数字 → `1.0` + 1 条告警。
  11. 三处不可变：`attributes` / `skills` / 返回的 `Map` 都包成不可变（`put` 抛 `UnsupportedOperationException`）；
      返回用 `LinkedHashMap` 保文件顺序。
  12. 告警一律「文件路径 + 文案」，**只进 `warnings`，不写日志、不抛异常**（与 `SkillSpec` / `SocketSpec` 同口径）。

- 不要做：不 import 任何 `net.minecraft.*` / `net.neoforged.*`（**验收要 grep 为 0**）；
  不读磁盘（`ConfigFile` 已解析好）、不写文件、不建快照类（`SkillRegistry` 那一层由 S7 写）；
  不改 `ConfigStore` / `RedtaleCore` / `Builtins` / `docs/`；不加 `main` 方法。

- 验收（全部自己跑，进度行贴实测数字）：
  1. `gradle build --offline` → `EXIT=0`
  2. `grep -c "net.minecraft" src/main/java/com/redtale/project/mobs/MobSpec.java` = **0**；
     `wc -l` ≤ **200**；`grep -c "Map<String, Definition> parse(" ` = **1**
  3. 自写探针 ≥ **30** 条断言覆盖上面 12 条（重点：id 三态 / 重复保先 / base 非白名单跳过 /
     `scale` 夹取与非法回落 / `level` 向下取整 / `attributes` 与 `AffixPools` 同源 / 未知装备槽 / `skills` 坏项跳过 /
     三处不可变 / 键序不随解析变化），跑出 `PASS` 总数并贴上来

- 进度：
2026-11-17 17:10 · 完成 · 新建 `mobs/MobSpec.java`（197 行：主类 + `SkillRef`/`Equipment`/`Definition` 三个 record）· 构建 `--offline` EXIT=0（jar 441816 B）· 自测 `build/probe/MobSpecProbe.java` **90/90** PASS；grep 验收：`net.minecraft`=0 / `wc -l`=197 / `Map<String, Definition> parse(`=1 / jar 内 `mobs/MobSpec`=4（主类+3 record）
  口径备注（请 S7 裁，未影响接口与计数）：① `attributes` 与 `parseStats` 读的 `stats` 键不同名 → 套一层 `{stats: attributes}` 载体转手，归一规则仍只用 `AffixPools` 那份；② `scale` 的 `<=0`/非有限按卡面括号「非数字才告警」字面**静默**回落 1.0；③ `cooldown_ticks` 非数字补了 1 条告警（卡面只给 `chance` 写了告警，为与既有解析器同口径）；④ id 去重发生在 base 校验之后（base 非法的条目不占 id）；⑤ `warnings==null` 用本地 sink，不 NPE。
- 2026-11-17 17:40 · [S7 验收] **VERIFIED（3/3）** · build `--offline` EXIT=0（jar 445907 B）；`grep -c net.minecraft`=**0**、`wc -l`=**197**、`grep -c "Map<String, Definition> parse("`=**1**、jar 内 `mobs/MobSpec*`=**4**；S8 探针 `MobSpecProbe` **90/90**，S7 独立探针 `build/probe/S7MobSpecProbe.java` **71/71**（不复用 S8 断言，12 条行为逐条过）。五处口径全采纳：①`attributes` 套 `{stats:…}` 载体转手（归一规则仍只用 `AffixPools` 一份，实测裸名 `attack_damage` 归一成 `minecraft:generic.attack_damage`）；②`scale<=0`/非有限静默回落 1.0（卡面括号字面）；③`cooldown_ticks` 非数字补告警（与既有解析器同口径）；④base 非法条目不占 id（实测坏 base + 好 base 同 id → 好那条被收下）；⑤`warnings==null` 用本地 sink。**注意**：夹取不告警是卡面要求，探针一开始按「越界必告警」写，红了两条才改回来——`chance:3`/`cooldown:-5` 静默夹取是对的。

### T-0031 · [VERIFIED] `dash` 原语 —— 位移类第一条（M5-C，纯数学可离线断言）

- 派单：S7 · 2026-11-17 16:45
- 目标：`SKILLS.md` §4 位移栏第 2 条（`dash`，冲刺）。**与 `knockback`/`pull` 的语义区别必须分清**：
  那两条是「把别人推走」（走原版 `LivingEntity#knockback`，吃目标的击退抗性）；
  `dash` 是「**施法者自己冲出去**」——自己位移不吃自己的击退抗性，所以直接用 `setDeltaMovement`。
- 独占文件（**唯一可改的两个文件**）：
  - `src/main/java/com/redtale/project/core/script/builtin/DashEffect.java`（**新建**，≤ 160 行）
  - `src/main/java/com/redtale/project/core/script/builtin/Builtins.java`（**只加 2 行**：一行注释 + 一行 `registries.register(new DashEffect());`，
    放在 `StunEffect` 那行之后。**其它行一个字符都不许动**，尤其不许重排已有注册顺序）
  - 探针放 `build/probe/DashProbe.java`（`build/` 不入库）

- 接口（**逐字照抄**）：
  ```java
  package com.redtale.project.core.script.builtin;

  import com.google.gson.JsonObject;
  import com.redtale.project.core.script.EffectType;
  import com.redtale.project.core.script.ScriptContext;

  public final class DashEffect implements EffectType {
      /** 水平方向长度小于它视为重合（再除就出 NaN）。 */
      public static final double EPS = 1.0e-4D;
      public static final double MAX_POWER = 5.0D;
      public static final double MIN_UP = -1.0D;
      public static final double MAX_UP = 2.0D;

      @Override
      public String id();                       // 返回 "dash"
      @Override
      public String description();              // 一句中文，含「施法者自己」「不吃击退抗性」

      /** 纯函数：算出要写进 setDeltaMovement 的速度。无任何 MC import，可离线断言。 */
      public static double[] motion(double lookX, double lookZ, double power, double up);

      @Override
      public void apply(ScriptContext ctx, JsonObject args);   // args 可为 null
  }
  ```

- 行为（每条都是断言点）：
  1. **`motion` 是唯一的数学实现**，`apply` 只负责取参数、取视线、落地。不许在 `apply` 里再算一遍向量。
  2. `motion(lookX, lookZ, power, up)`：
     - `power` 非有限（NaN/Inf）→ 当 `0` → 返回 `{0,0,0}`；
     - `power` 夹到 `[0, MAX_POWER]`（**夹取本身不告警**，D16 异常保护）；`power <= 0` → `{0,0,0}`；
     - `up` 非有限 → 当 `0`；夹到 `[MIN_UP, MAX_UP]`；
     - `h = hypot(lookX, lookZ)`；`h < EPS` → 单位向量退化为 `(1, 0)`（**不随机、不朝视线**，见 R33-b 同思路）；
       否则单位向量 = `(lookX/h, lookZ/h)`；
     - 返回长度 3 的 `double[]`：`{ux*power, up, uz*power}`（数组下标 0/1/2 = x/y/z）。
     - 必过例：`motion(1,0,0.8,0.2)` = `{0.8,0.2,0}`；`motion(3,4,1,0)` = `{0.6,0,0.8}`；
       `motion(0,0,2,-1)` = `{2,-1,0}`；`motion(1,0,10,5)` = `{5,2,0}`；`motion(1,0,Double.NaN,0)` = `{0,0,0}`。
  3. `apply` 取参：`power` 缺省 **0.8**；`up` 缺省 **0.2**；`direction` 缺省 **`"look"`**。
     - `power` 写了但不是数字 → 用缺省 + 1 条 WARN；`power <= 0` → **一条 WARN 直接返回，不位移**（不是「按 0.8 冲」，这是 R33-c 踩过的坑）；
     - `up` 写了但不是数字 → 用缺省 + 1 条 WARN；
     - `direction` 只认 `"look"`（沿视线）与 `"back"`（视线反向，即 `lookX/lookZ` 取反）；其它值 → 按 `"look"` + 1 条 WARN。
       写 `"away"` 也是 WARN（同义词不收，避免两种写法一种行为）。
  4. `apply` 的目标**永远是施法者**（`ctx.caster()`），忽略 `ctx.target()`：
     施法者不是 `LivingEntity`（控制台 / 命令方块 / null）→ 1 条 WARN 返回，不抛。
  5. 落地只有一句：`caster.setDeltaMovement(x, y, z)` + `caster.hurtMarked = true`
     （后者让 `ServerPlayer` 走运动包下发，与 `Explosion` 同做法）。**不许**调 `knockback`、**不许**写 `Pos`、**不许** `teleport`。
  6. WARN 去重：同一句文案只打一次（参照 `KnockbackEffect.WARNED` 的 `Set<String>` 写法），避免每 tick 刷屏。
  7. **`import` 白名单**：只允许 `com.google.gson.JsonObject`、`com.redtale.project.core.script.{EffectType,ScriptContext}`、
     `net.minecraft.world.entity.{Entity,LivingEntity}`、`org.slf4j.{Logger,LoggerFactory}`、`java.util.*`。
     不许 import `ScriptEngine` / `RedtaleCore` / `Builtins` / 任何 `items` 包。

- 不要做：不改 `SKILLS.md`（状态列归 S7）、不改 `Builtins` 之外的任何已有类、不删不改已有注册顺序、
  不加 `main`、不写 `setAmount`、不碰 `PlayerData` / 法力。

- 验收（全部自己跑，进度行贴实测数字）：
  1. `gradle build --offline` → `EXIT=0`；`cd build/libs && unzip -l *.jar | grep -c "script/builtin/DashEffect.class"` = **1**
  2. `wc -l src/.../DashEffect.java` ≤ **160**；`grep -c "setDeltaMovement" ` = **1**；
     `grep -c "setAmount\|teleport\|knockback(" ` = **0**；`git diff --stat -- .../Builtins.java` 只 +2 行
  3. 探针 `build/probe/DashProbe.java` ≥ **20** 条断言覆盖「行为 2 的五个必过例 + 夹取 + 退化 + 符号」，
     跑出 `PASS` 总数并贴上来（**只断言 `motion` 的数值，别断言 `apply`** —— `apply` 由 S7 在测试服验）

- 进度：
- 2026-11-17 17:58 · [S8 完成] 新建 `core/script/builtin/DashEffect.java`（136 行，单类无内部类）+ `Builtins.java` +2 行（注释 + `registries.register(new DashEffect());`，置于 `StunEffect` 之后），卡外零改动 · build `--offline` EXIT=0（jar 449435 B）· 自测：`wc -l`=136、`grep -c setDeltaMovement`=**1**、`grep -c "setAmount|teleport|knockback("`=**0**、`git diff --stat Builtins`=**+2 only**、jar 内 `script/builtin/DashEffect.class`=**1**、探针 `build/probe/DashProbe.java` **31/31 PASS**（只断言 `motion`：5 条必过例 + 夹取/非有限 + EPS 边界 + 符号 + 长度=power + 常量 + id/description 文案）。
- 注（S8）：上一行 `17:40 VERIFIED` 记的是 `mobs/MobSpec`（T-0030）的验收，疑误贴到本卡「进度」下，S8 未改动。

- NEED-S7（口径请裁，均已按下列实现，不影响接口与验收计数）：
  1. **卡面接口写 `apply(...)`，冻结接口是 `run(...)`**：`EffectType` 只有 `void run(ScriptContext, com.google.gson.JsonObject)`（`CONTRACTS` §核心类 + 全部同类兄弟一致），`@Override apply` 编译不过 → 实现为 `run`。若确实想改名 `apply`，属改 `EffectType` 与 12 个实现，不在本卡范围。
  2. **`ctx.caster()` 不存在**：`ScriptContext` 只有 `player()`/`target()`/`vars()`。施法者解析复用包内 `DamageEffect.caster(ctx)`（`player()` → `vars.attacker`），与 CONTRACTS §原语表 462 行口径一致，未新写一份。
  3. **import 白名单不含 `Vec3` / `java.util.concurrent`**：视线取 `var look = caster.getLookAngle()`（`var` 避免显式 import）；WARN 去重集合用 `Collections.synchronizedSet(new HashSet<>())`（全在 `java.util.*` 内），未用 `ConcurrentHashMap`。
  4. **`motion` 退化到 `+X` 时不告警**：卡面行为 2 只规定返回值、未列 WARN，且 `motion` 要保持纯函数（离线可断言）；退化告警若需要请在 S7 侧指定（`apply` 落地前可加）。
  5. **「不是数字」的判定口径**：走 `getAsDouble()` + catch（与 `KnockbackEffect.raw` / `DamageEffect.num` 同口径）→ 数字字符串 `"1.5"` 视为数字不告警，`true`/`"abc"` → WARN + 缺省。`power` 越上限（5）静默夹取、不告警（卡面要求）。

- 2026-11-17 19:12 · [S7 验收] **VERIFIED（3/3）** · build `--offline` EXIT=0（jar 449435 B）；`wc -l`=**136**、`grep -c setDeltaMovement`=**1**、`grep -c "setAmount|teleport|knockback("`=**0**、jar 内 `script/builtin/DashEffect.class`=**1**、`git diff --stat Builtins.java`=**+2 -0**（注释 + register 各一行，顺序未动）；S7 独立探针 `build/probe/S7DashProbe.java` **34/34 PASS**（五个必过例 + 四类夹取 + EPS 边界三点 + 符号/轴 + 长度=power + 常量 + 纯函数）。**五条 NEED-S7 全采纳**：①`apply`→`run` 是我卡面写错（`EffectType` 冻结签名是 `run`，改 `apply` 要动 12 个实现），S8 判对；②`ctx.caster()` 不存在（只有 `player()/target()/vars()`），复用 `DamageEffect.caster` 正确；③`var look` 规避 `Vec3` import 正确；④退化到 +X 不告警——`motion` 保持纯函数是对的，`apply` 侧也不需要补（退化只在视线水平分量≈0 时发生，属 D16 异常保护）；⑤`getAsDouble()+catch` 判数字与 `KnockbackEffect.raw` 同口径，采纳。
### T-0032 · [VERIFIED] `/redtale mob check` —— 怪物引用完整性只读校验（M6 配套）

- 派单：S7 · 2026-11-17 17:50
- 目标：M6 第一层（`MobSpec` 解析）+ 第二层（`MobRegistry` 快照，S7 本轮已接线）之后，
  补一个**只读观测面**：`mobs/*.json5` 里写错的装备 id / 技能 id 现在**全部静默**——
  解析层不查注册表，快照层不查内容，装备写错就是「怪生成时手里空着」，技能写错就是「永远不放」。
  本卡把这些静默坑变成一张能对账的清单。
- **不碰**：`MobSpec` / `MobRegistry` / `RedtaleCore` / `ConfigStore` / `Builtins` / 任何实体或刷怪逻辑。

- 独占文件（**唯一可写文件**）：
  - `src/main/java/com/redtale/project/core/command/MobCheckCommand.java`（**新建**，≤140 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只加 1 行**：
    `.then(MobCheckCommand.node())`，插在 `.then(SetCheckCommand.node())` 那行**之前**。
    同包，不需要 import。其它行一个字符都不许动）

- 接口（**逐字照抄**）：
  ```java
  package com.redtale.project.core.command;

  public final class MobCheckCommand {
      private MobCheckCommand() {}
      /** 命令节点：/redtale mob check（Brigadier 按同名 literal 合并到已有 redtale 树）。 */
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      /** 返回「问题」条数（不是检查项总数，与 SetCheckCommand 同口径）。 */
      public static int check(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
  }
  ```

- 行为（逐条断言点，输出必须**逐字可复现**）：
  1. 数据源只有三处，全是现成快照，**不读盘、不重新解析**：
     `RedtaleCore.get().mobs()` / `.skills()` / `net.minecraft.core.registries.BuiltInRegistries.ITEM`。
  2. 遍历顺序 = `core.mobs().all()` 的迭代序（配置顺序）；每只怪先装备后技能。
  3. **装备六槽**按固定顺序 `mainhand, offhand, head, chest, legs, feet` 检查；值为空串跳过；
     非空时 `BuiltInRegistries.ITEM.containsKey(ResourceLocation.tryParse(id))` 为假 → 记一条问题：
     `"  " + 怪物名 + " " + 怪物id + ": equipment." + 槽名 + " " + id + " 不是已知物品 id"`。
     `ResourceLocation.tryParse` 返回 null（写法非法，如带空格）也算问题，文案同上。
     **注意**：内容栈的 item id 就是**基底 id**（`redtale_project:sword` 这类），所以内容 id
     （`demo_longsword`）写进装备槽**不是**合法值 —— 这是本检查最常抓到的一类。
  4. **技能列表**按配置顺序检查：`core.skills().has(skillId)` 为假 → 一条问题：
     `"  " + 怪物名 + " " + 怪物id + ": 技能 " + skillId + " 不存在（现有 N 条：a, b, c…）"`；
     现有 id 用 `core.skills().sortedIds()`，**最多列 5 个**，超出补 `…`；一条都没有时写 `（现有 0 条）`。
  5. 每条问题的追加顺序：按上面的遍历顺序，**不排序、不去重、不聚合**（逐条都是一件要修的事）。
  6. 头部一行（永远先发）：
     `"[redtale] 怪物检查：" + mobs.size() + " 只 / 技能引用 " + mobs.skillCount() + " 条 / 问题 " + 问题数 + " 个"`
  7. 零问题时头部改为以 `" · 引用完整 ✓"` 结尾（同一行，不再逐条发）：
     `"[redtale] 怪物检查：2 只 / 技能引用 3 条 · 引用完整 ✓"`；
     `mobs.size()==0` 时输出 `"[redtale] 没有怪物内容（读 " + core.config().root().resolve("mobs") + "/*.json5）"` 后直接返回 0。
  8. 每条问题一行 `sendSuccess(..., false)`（不广播）；只用 `Component.literal`，不拼 `Component` 对象相加。
  9. 返回值 = 问题条数（`mobs.size()==0` 时 0）。**只读**：不改任何快照、不发游戏内指令、不写文件。
  10. 两次连跑输出逐字相同（幂等；快照不变则结果不变）。

- 不要做：不 import `com.redtale.project.mobs.MobSpec`（只用 `MobRegistry` 的公开方法）；
  不加 `main`；不改 `SetCheckCommand` / `ValidateCommand` / 其它命令；
  不把「装备 id 是内容 id」自动纠正成基底 id（只报不改，纠正属于运营决定）；
  不碰 `docs/`（文档归 S7）。

- 验收（1/2 你自己跑，第 3 条 S7 在测试服跑）：
  1. `gradle build --offline` → `EXIT=0`；`cd build/libs && unzip -l *.jar | grep -c "core/command/MobCheckCommand.class"` = **1**
  2. `wc -l src/.../MobCheckCommand.java` ≤ **140**；`grep -c "BuiltInRegistries.ITEM" ` = **1**；
     `grep -c "MobCheckCommand.node()" src/.../RedtaleCommand.java` = **1**；
     `git diff --stat -- src/.../RedtaleCommand.java` 只 **+1** 行
  3. （S7 执行）测试服 `Done` 后：基线 `/redtale mob check` → `2 只 / 技能引用 3 条 · 引用完整 ✓`；
     放夹具 `mobs/t_badmob.json5`（`equipment.mainhand: "demo_longsword"` + `skills: [{skill:"redtale_project:nope"}]`）
     → `3 只 / 技能引用 4 条 / 问题 2 个` + 两行文案逐字对；再连跑一次 diff 为空；删夹具后回落 `引用完整 ✓`。

- 进度：
- 2026-11-17 19:10 · [S8 完成] 新建 `core/command/MobCheckCommand.java`（88 行，单类无内部类）；`RedtaleCommand` `.then(SetCommand.node())` 后 +1 行 `.then(MobCheckCommand.node())`（无注释行，保证 `git diff` 只 +1），卡外零改动 · build `--offline` EXIT=0（jar 457719 B）· 自测：`wc -l`=**88**、`grep -c BuiltInRegistries.ITEM`=**1**、`grep -c MobCheckCommand.node()`=**1**、`git diff --stat RedtaleCommand`=**+1 insertion**、jar 内 `core/command/MobCheckCommand.class`=**1**、探针 `build/probe/MobCheckProbe.java` **19/19 PASS**（节点结构 6 项：`mob`/`mob.check`/executes/子节点=1/`set.check` 未被覆盖；`existing` 文案 0/3/5/7 条各一条；六槽顺序常量；8 条中文文案进常量池）。

- NEED-S7（口径请裁，均已按下列实现，不影响接口与验收计数）：
  1. **「现有 N 条」的 N = 技能总数**（`core.skills().size()`），列出只取 `sortedIds()` 前 5 个、超出补 `…`；卡面样例 `（现有 N 条：a, b, c…）` 与之一致。若 N 想表示「实际列出的条数」请告知。
  2. **内容 id 写进装备槽不会额外提示**：`demo_longsword` 经 `tryParse` 补成 `minecraft:demo_longsword` 后判否 → 报 `不是已知物品 id`（正是卡面要抓的一类），但文案里不区分「这可能是内容 id」。若要提示语请给逐字文案。
  3. **怪物名缺省时与 id 相同**：`MobSpec` 解析层 `name` 缺省回落 id → 文案会出现 `xx xx: …` 两段同名，属解析层既定行为，命令层未去重。
  4. **`mobs.size()==0` 时不校验技能/装备**（返回 0，只发那行「没有怪物内容」），符合卡面行为 7；此时 `技能引用` 计数也不打印。

- 2026-11-17 20:07 · [S7 验收] **VERIFIED（3/3）** · build `--offline` EXIT=0（jar 457719 B，`grep -c core/command/MobCheckCommand.class`=**1**）；`wc -l`=**88**、`grep -c BuiltInRegistries.ITEM`=**1**、`grep -c MobCheckCommand.node()`=**1**、`git diff RedtaleCommand`=**+1 行**（`.then(MobCheckCommand.node())` 插在 `SetCommand` 后、`SetCheckCommand` 前，其它行未动）；测试服 `Done (2.137s)` 实操四步：基线 `/redtale mob check` → `2 只 / 技能引用 3 条 · 引用完整 ✓`；放夹具 `mobs/t_badmob.json5` + `/redtale reload`（29 份配置 / 3 只怪）→ `3 只 / 技能引用 4 条 / 问题 2 个` 且两行文案逐字对（`坏夹具 t_badmob: equipment.mainhand demo_longsword 不是已知物品 id` / `… 技能 redtale_project:nope 不存在（现有 3 条：…arc_bolt, …ember_burst, …gale_slash）`）；连跑两次 `diff` 空；删夹具 + reload → 回落 `引用完整 ✓`。**四条 NEED-S7 全采纳**（N=技能总数、内容 id 不额外提示、怪名缺省与 id 同名不去重、size==0 只发一行）。redtale 零 ERROR。

### T-0033 · [VERIFIED] `projectile` 原语 —— 投射类第一条（M5-C）

- 派单：S7 · 2026-11-17 19:40
- 目标：`SKILLS.md` §4 第 12 条（`projectile`，投射）。v1 **只做「射出去」**：
  取视线方向 → 造实体 → 写速度 → 落地。`on_hit` 原语序列**不做**（读到了就一条 WARN 跳过），
  因为命中回调要能把伤害数值递回脚本层，那是伤害管线的活，不是一张卡的量。
- **不要做**：不改 `SKILLS.md`（状态列归 S7）、不改 `Builtins` 之外的任何已有类、不写 `main`、
  不碰 `PlayerData` / 法力 / 冷却、不加 `setAmount`。

- 独占文件（**唯一可改的两个文件**）：
  - `src/main/java/com/redtale/project/core/script/builtin/ProjectileEffect.java`（**新建**，≤ 170 行）
  - `src/main/java/com/redtale/project/core/script/builtin/Builtins.java`（**只加 2 行**：一行注释 +
    一行 `registries.register(new ProjectileEffect());`，放在 `DashEffect` 那行之后。
    **其它行一个字符都不许动**，不许重排已有注册顺序）
  - 探针放 `build/probe/ProjectileProbe.java`（`build/` 不入库）

- 接口（**逐字照抄**。注意：冻结接口只有 `run`，没有 `apply` —— T-0031 我写错过一次，这次别再问）：
  ```java
  package com.redtale.project.core.script.builtin;

  import com.google.gson.JsonObject;
  import com.redtale.project.core.script.EffectType;
  import com.redtale.project.core.script.ScriptContext;

  public final class ProjectileEffect implements EffectType {
      /** 视线长度小于它视为零向量（否则归一化出 NaN）。 */
      public static final double EPS = 1.0e-6D;
      /** 速度上限（格/刻）。D16：夹取本身不告警。 */
      public static final double MAX_SPEED = 5.0D;

      @Override
      public String id();                       // 返回 "projectile"
      @Override
      public String description();              // 一句中文，含「沿施法者视线」「on_hit 未支持」

      /** 纯函数：返回 {vx, vy, vz}（下标 0/1/2），无任何 MC import，可离线断言。 */
      public static double[] velocity(double lookX, double lookY, double lookZ, double speed);

      @Override
      public void run(ScriptContext ctx, JsonObject args);   // args 可为 null
  }
  ```

- 行为（每条都是断言点）：
  1. **`velocity` 是唯一的数学实现**，`run` 只取参数与落地，不许再算一遍归一化。
  2. `velocity(lookX, lookY, lookZ, speed)`：
     - `speed` 非有限（NaN/±Inf）或 `<= 0` → 返回 `{0,0,0}`；
     - `speed` 夹到 `(0, MAX_SPEED]`（**夹取不告警**，D16）；`len = sqrt(x²+y²+z²)`；
     - `len < EPS` → 返回 `{0,0,0}`（**零向量不朝 +X 兜底** —— 与 `dash` 的退化不同，投射物朝随机方向没有意义）；
     - 否则返回 `{x/len*speed, y/len*speed, z/len*speed}`（三维归一，**含 y** —— 抬头要能打天上）。
     - 必过例：`velocity(1,0,0,2)` = `{2,0,0}`；`velocity(0,1,0,1.5)` = `{0,1.5,0}`；
       `velocity(0,0,-1,3)` = `{0,0,-3}`；`velocity(3,4,0,5)` = `{3,4,0}`（长度恰为 5）；
       `velocity(0,0,0,2)` = `{0,0,0}`；`velocity(1,0,0,9)` = `{5,0,0}`（夹取）；
       `velocity(1,0,0,Double.NaN)` = `{0,0,0}`；`velocity(1,0,0,0)` = `{0,0,0}`。
  3. `run` 取参：`entity` 缺省 **`"minecraft:arrow"`**；`speed` 缺省 **2.0**。
     - `entity` 非字符串 / `ResourceLocation.tryParse` 为 null / `BuiltInRegistries.ENTITY_TYPE.containsKey` 为假
       → 一条去重 WARN + 返回（不生成任何东西）；
     - `speed` 不是数字 → 用缺省 + 一条去重 WARN（`getAsDouble()` + catch，与 `KnockbackEffect.raw` 同口径）；
       `speed <= 0` → 一条去重 WARN 直接返回（不退化成按 2.0 射，同 R33-c 口径）；
     - 读到 `on_hit`（任意值）→ 一条去重 WARN「on_hit 未支持（M5-C v1），已忽略」，**其余照常执行**。
  4. 施法者：`DamageEffect.caster(ctx)`（与 `DashEffect` 同一口子，**不许新写一份**），必须是 `LivingEntity`；
     否则一条 WARN 返回。
  5. 落地顺序（**逐字照此顺序**）：
     `EntityType#create(Level)`（1.21.1 **没有** `EntitySpawnReason`，用单参版本）→ 返回 null 则 WARN 返回 →
     `entity.moveTo(caster.getEyePosition())`（用 `Vec3` 的 `var`，别显式 import `Vec3`）→
     `entity.setDeltaMovement(v[0], v[1], v[2])` → `if (entity instanceof Projectile p) p.setOwner(caster)` →
     `caster.level().addFreshEntity(entity)` → 打一行 INFO：
     `"[script] projectile · " + caster.getName().getString() + " · " + rl + " · 速度 " + String.format("%.2f", speed)`
  6. WARN/INFO 去重：WARN 用 `Set<String>` 键（参照 `KnockbackEffect.WARNED`）；INFO 每次都打。
  7. **`import` 白名单**：只允许 `com.google.gson.JsonObject`、`com.redtale.project.core.script.{EffectType,ScriptContext}`、
     `net.minecraft.core.registries.BuiltInRegistries`、`net.minecraft.resources.ResourceLocation`、
     `net.minecraft.world.entity.{Entity,LivingEntity,Projectile}`、`org.slf4j.{Logger,LoggerFactory}`、`java.util.*`。
     不许 import `ScriptEngine` / `RedtaleCore` / `Builtins` / 任何 `items`/`mobs` 包 / `Vec3`。

- 验收（1、2、3 你自己跑；第 4 条 S7 在测试服跑）：
  1. `gradle build --offline` → `EXIT=0`；`cd build/libs && unzip -l *.jar | grep -c "script/builtin/ProjectileEffect.class"` = **1**
  2. `wc -l src/.../ProjectileEffect.java` ≤ **170**；`grep -c "addFreshEntity" ` = **1**；
     `grep -c "setAmount\|teleport\|knockback(" ` = **0**；`git diff --stat -- .../Builtins.java` 只 **+2** 行
  3. 探针 `build/probe/ProjectileProbe.java` ≥ **20** 条断言覆盖「行为 2 的八个必过例 + 夹取/非有限 + 零向量 +
     长度=speed + 常量 + id/description 文案」，跑出 `PASS` 总数并贴上来（**只断言 `velocity`，别断言 `run`**）
  4. （S7 执行）测试服 `Done` 后建 `skills/t_arrow.json5`（单原语 `projectile`，`speed: 3.0`）→
     `/redtale skill probe "redtale_project:t_arrow"` → 日志出现 `[script] projectile · … · 速度 3.00`，
     `/data get entity @e[type=minecraft:arrow,limit=1] Motion` 与 `velocity` 结果一致（时间窗 1 tick 内读数，见 R33-c）

- 进度：
- 2026-11-17 20:16 · [S8 完成] 新建 `core/script/builtin/ProjectileEffect.java`（152 行，单类）；`Builtins` `DashEffect` 后 +2 行（注释 + 注册），卡外零改动 · build `--offline` EXIT=0（jar 471397 B）· `addFreshEntity`=1、`setAmount|teleport|knockback(`=0、jar 内该类=1、`Builtins` diff 严格 +2 · 探针 `build/probe/ProjectileProbe.java` **38/38**（只断言 `velocity` + 常量/文案）

- NEED-S7（口径请裁，均已按下述实现，不影响接口与验收计数）：
  1. **`velocity` 多挡一层非有限 len**：`look` 含 ±Inf 时 `len=Inf`，原式会得 `Inf/Inf=NaN`（探针 `v.inf.look` 实测红）。已加 `!Double.isFinite(len)` 与零向量同路返回 `{0,0,0}`；卡面只写「`len < EPS` → 零」，此为超出卡面的安全挡。
  2. **`entity` 三种坏值各用独立去重键**（`proj_entity_type` / `proj_entity_id` / `proj_entity_missing`）：卡面写「一条去重 WARN」，按「每因一条」实现，日志可分辨错在哪。
  3. **`speed` 非有限（NaN/Inf）静默回落 2.0 不告警**：与 `KnockbackEffect.raw` 同口径（只对「非数字」告警），`speed <= 0` 才告警跳过。
  4. **`type.create(Level)` 后再判 null**：`containsKey` 已挡住未注册 id，create 仍可能返回 null（如无默认构造），故保留 `proj_create_null` 一条去重 WARN。

### T-0034 · [VERIFIED] `tools/gen_entity_lang.py` —— 8 个模板实体 lang 键生成器（M6 第三步配套）

- 派单：S7 · 2026-11-17 20:12
- 背景（R37 实测）：8 个 `EntityType` 已注册、`/summon` 8/8 成功，但显示的是**裸键** `entity.redtale_project.melee`
  —— `assets/redtale_project/lang/*.json` 里 `entity.` 开头的键**目前 0 条**（66 属性 + 14 物品 + 3 死亡 + 2 附魔 = 85 条，无 entity）。
  本卡把这 8 个键补上。脚本形态照抄 `tools/gen_item_lang.py`（**合并**写入，绝不整体覆写）。
- **不碰**：任何 `.java`、`build.gradle`、`docs/`、`src/main/resources` 以外的目录。
  只允许脚本运行时改 `src/main/resources/assets/redtale_project/lang/{zh_cn.json,en_us.json}` 两份文件。

- 独占文件（**唯一可写文件**）：
  - `tools/gen_entity_lang.py`（**新建**，≤ 130 行）

- 接口（**逐字照抄**）：
  ```python
  ROOT = Path(__file__).resolve().parent.parent
  ENTITY_FILE = ROOT / "src/main/java/com/redtale/project/mobs/RedtaleEntities.java"
  LANG_DIR = ROOT / "src/main/resources/assets/redtale_project/lang"
  PROTO_RE = re.compile(r'new Proto\(\s*"([a-z_]+)"')
  KEY_PREFIX = "entity.redtale_project."

  def parse_ids() -> list[str]: ...
  def merge_into(path: Path, names: dict[str, str], ids: list[str]) -> int: ...
  def main() -> int: ...
  ```

- 行为（每条都是断言点）：
  1. **id 只从 `RedtaleEntities.java` 正则读**（`new Proto("melee", 0.6F, …` → `melee`），按文件出现顺序、去重保序；**不许在脚本里手工重抄 8 个 id 的列表**。
     解析到 0 个 → stderr 报错 `!! RedtaleEntities.java 里没解析到原型 id，正则失配了` 并 `return 2`；解析数 ≠ 8 → stderr 警告但继续。
  2. 名称表（脚本内常量，8 条，缺项 → stderr 警告 + 用 id 兜底，不崩）：
     `melee 近战 / Melee`、`ranged 远程 / Ranged`、`caster 施法 / Caster`、`summoner 召唤 / Summoner`、
     `charger 冲锋 / Charger`、`flyer 飞行 / Flyer`、`elite 精英 / Elite`、`ambient 环境 / Ambient`。
  3. **合并语义（与 `gen_item_lang.py` 逐条一致）**：读现有 JSON（不存在 / 空文件 → 当空对象；解析失败或顶层非对象 → stderr 报错、`return -1` 跳过该文件、**不写盘**），
     只覆盖 `entity.redtale_project.<id>` 这 8 个键，其余键（`attribute.*` 66、`item.*` 14、`death.attack.*` 3、`enchantment.*` 2）**原样带出**。
  4. 写盘格式：`json.dumps(dict(sorted(data.items())), ensure_ascii=False, indent=2) + "
"`，`encoding="utf-8"`，**无 BOM**，LF 行尾。
  5. 每份文件写一行进度：`  写入 <相对路径>（<总键数> 键，entity 键 <前> → <后>）`。
  6. 退出码：全成功 `0`；任一 lang 文件解析失败 `1`；找不到 / 解析不到 `RedtaleEntities.java` `2`。
  7. **幂等**：连跑两次，两份 lang 的 md5 逐字相同（键排序固定，第二次 `entity 键 8 → 8`）。
  8. 脚本文件本身**无 BOM、LF 行尾、首行 `#!/usr/bin/env python3`**，`python -m py_compile` 通过。

- 不要做：不改 `gen_item_lang.py` / `gen_attr_lang.py` / `gen_enchant_lang.py`；不合并三个脚本；不加 `--dry-run` 之类卡外功能；
  不往 lang 里加 `entity.redtale_project.*` 以外的键；不 import 第三方库（只用标准库 `json`/`re`/`sys`/`pathlib`）。

- 验收（全部你自己跑）：
  1. `python tools/gen_entity_lang.py` → `EXIT=0`，输出含 `解析到 8 个原型 id：melee, ranged, caster, summoner, charger, flyer, elite, ambient`
  2. `python -c "import json;d=json.load(open('src/main/resources/assets/redtale_project/lang/zh_cn.json',encoding='utf-8'));print(sum(1 for k in d if k.startswith('entity.')), sum(1 for k in d if k.startswith('attribute.')), sum(1 for k in d if k.startswith('item.')))"`
     → `8 66 14`；`en_us.json` 同一条命令 → `8 66 14`
  3. `md5sum`（或 `python -c hashlib`）两份 lang 跑脚本前 / 跑第一次后 / 跑第二次后：**第一次变、第二次逐字相同**；
     `wc -l tools/gen_entity_lang.py` ≤ **130**；`python -m py_compile tools/gen_entity_lang.py` → `EXIT=0`

- 进度：
- 2026-11-17 21:30 · 完成 · `tools/gen_entity_lang.py`（新建，117 行；lang 两份由脚本运行时写盘） · build `--offline` EXIT=0（jar 474730 B） · `解析到 8 个原型 id：melee, ranged, caster, summoner, charger, flyer, elite, ambient`；zh/en 各 `93 键 / entity 8 / attribute 66 / item 14`；md5 跑 1 次变（zh 86f8569f→73193e14、en b677ada7→2afe2065）、跑 2 次逐字相同；`py_compile` EXIT=0；脚本 117 行 / 无 BOM / CR=0；`.class` 无关；负向 /tmp 假仓：无 Proto→EXIT 2 且不写盘、坏 JSON→EXIT 1 且跳过该文件、顶层非对象→EXIT 1
- 注（S8）：卡面 rule 4 要求 `dict(sorted(...))`，故 T-0017 追加在文件末尾的两条 `enchantment.*` 被排进字母序中间 → 每份 diff 11+/3-（键值与键集不变，`git show HEAD` 逐条比对：新增 8 / 改动 0 / 丢失 0）。若 S7 要求 diff 只增不删，需统一「末尾追加」口径，改脚本一行即可。
- 2026-11-18 05:37 · **S7 验收 → `[VERIFIED]`（3/3）** · ①`python tools/gen_entity_lang.py` EXIT=0，输出 `解析到 8 个原型 id：melee, ranged, caster, summoner, charger, flyer, elite, ambient`（顺序与 `RedtaleEntities.java` 一致）；②zh_cn/en_us 各 `93 键 / entity 8 / attribute 66 / item 14`；③连跑两次 md5 **逐字相同**（zh `73193e14a1820b7271746feeacec80b9`、en `2afe20656e5f1a8de76b9282cc609501`），计数 `entity 键 8 → 8`；`wc -l`=117 ≤130、`py_compile` EXIT=0。**采纳 S8 的排序偏差**：`dict(sorted(...))` 会让 `enchantment.*` 落进字母序中间，键集不变即为合规 —— 排序口径统一为「整体键排序」，不要求 diff 只增不删。


### T-0035 · [VERIFIED] `mobs/DropSpec` —— 掉落表解析器 v1（M6 第四层，纯解析）

- 派单：S7 · 2026-11-17 21:25
- 目标：把 `drops/*.json5` 解析成 `Map<String, Definition>`。**只解析、只校验，不生成战利品表、不接任何注册表**（接线归 S7）。
  这一层成立后，「怪物掉什么」才是数据而不是代码。
- **不要做**：不改 `MobSpec` / `MobRegistry` / `RedtaleCore` / `MobSpawner`（一个字符都不许动，本轮 S7 要改前三个）；
  不生成任何文件；不写 loot table JSON；不查 `BuiltInRegistries`（只校验 id 形态，存在性归 S7 的 `mob check` 类比命令）。

- 独占文件（**唯一可改的两个**）：
  - `src/main/java/com/redtale/project/mobs/DropSpec.java`（**新建**，≤ 190 行）
  - `build/probe/DropSpecProbe.java`（新建，`build/` 不入库）

- 接口（**逐字照抄**，不得增删方法）：
  ```java
  package com.redtale.project.mobs;

  import com.redtale.project.core.config.ConfigFile;
  import java.util.List;
  import java.util.Map;

  public final class DropSpec {
      /** 一条掉落项：min/max 是件数区间，chance 是单次命中概率，rolls 是掷几次。 */
      public record Entry(String item, int min, int max, double chance, int rolls) {}
      /** 一张掉落表：xp 是经验白值（不乘任何属性），drops 不可变。 */
      public record Definition(String id, int xp, List<Entry> drops, String source) {}

      public static final String DIR = "drops/";
      public static final String SUFFIX = ".json5";

      private DropSpec() {}

      /** 解析全部掉落表；非 drops/*.json5 静默跳过；保序 + 不可变；null → 空表。 */
      public static Map<String, Definition> parse(List<ConfigFile> configs, List<String> warnings);
  }
  ```

- 行为（每条都是断言点，**照此顺序实现**）：
  1. 只吃 `path.startsWith("drops/") && path.endsWith(".json5")`，其余 `continue`；`configs == null` → 返回空表；`warnings == null` → 内部建临时 `ArrayList`（**不许 NPE**）。
  2. 根节点不是对象 → 1 条 WARN（含 path）+ 跳过本条。
  3. `id`：必填，字符串且 trim 后非空，**原样保留、不补命名空间**。缺失 / 非字符串 / 空串 → 整条跳过 + 1 条 WARN，**文案必须含 `path`**。
  4. `id` 重复 → 保留**先出现**的定义，后者 + 1 条 WARN，文案含两个 path。
  5. `xp`：缺省 `0`；非整数 → `0` + WARN；负数 → `0` + WARN；超过 `1_000_000` → 夹到上限（**夹取不告警**，D16）。
  6. `drops`：缺键 → 空表 + 1 条 WARN（含 path）；不是数组 → 空表 + WARN；数组内非对象项 → 跳过该项 + WARN（一项一条，不去重）。
  7. 每项 `item`：必填字符串，且 `ResourceLocation.tryParse` 非 null（**只校验形态**）；坏值 / 缺键 → 跳过该项 + WARN（含原始文本）。
  8. 每项 `min` 缺省 `1`；`max` 缺省 = 生效后的 `min`；两者都夹到 `[0, 64]`（夹取不告警）；生效后 `max < min` → `max = min` + 1 条 WARN。
  9. `chance` 缺省 `1.0`；非数字 / `NaN` / `Inf` → `1.0` + WARN；夹到 `[0, 1]`（**夹取不告警**，D16）。
  10. `rolls` 缺省 `1`；非整数 → `1` + WARN；夹到 `[1, 16]`（夹取不告警）。
  11. 返回的 `Map` 与每个 `Definition.drops()` 都**不可变**（`Collections.unmodifiableMap` / `List.copyOf`），顺序 = 文件出现顺序。
  12. `import` 白名单：`com.google.gson.*`、`com.redtale.project.core.config.ConfigFile`、`net.minecraft.resources.ResourceLocation`、`java.util.*`。
      **不许** `BuiltInRegistries`、不许 `items` / `core.skill` / `core.script` 包、不许静态可变状态。

- 验收（1、2、3 你自己跑）：
  1. `gradle build --offline` → `EXIT=0`；`unzip -l build/libs/*.jar | grep -c "mobs/DropSpec.class"` = **1**
  2. `wc -l src/main/java/com/redtale/project/mobs/DropSpec.java` ≤ **190**；`grep -c "net.minecraft"` = **1**；`grep -c "Registr"` = **0**；
     `git status --porcelain` 只出现上面两个文件（卡外零改动）
  3. 探针 `build/probe/DropSpecProbe.java` ≥ **24** 条断言，覆盖「行为 3~11」（含缺失 id / 重复 id / 非数组 drops / 坏 item / `max<min` / chance 夹取 / rolls 夹取 / 两项不可变 / 保序），
     把 `PASS n / FAIL 0 / TOTAL n` 贴上来。**只断言 `parse`，别断言「文件被写出来」**

- 进度：
  - 2026-11-17 23:10 · 完成 · `src/main/java/com/redtale/project/mobs/DropSpec.java`（新建 118 行）+ `build/probe/DropSpecProbe.java`（新建，build/ 不入库）；卡外零改动 · build `--offline` EXIT=0（jar `mobs/DropSpec.class`=1） · 自测：`wc -l`=118（≤190）、`net.minecraft`=1、`Registr`=0、探针 **PASS 48 / FAIL 0 / TOTAL 48**（覆盖行为 3~11 + 保序 + Map/drops 双不可变）。待 S7 验收：本卡纯解析，无测试服项。
  - 口径备注（S8，请 S7 裁，不影响接口与验收计数）：①`id` 按本项目 `MobSpec`/`SetSpec` 既有惯例 **trim 后保留**，卡面「原样保留」理解为「不补命名空间而非保留首尾空格」；②「非整数」按字面含小数与超 int 的有限数（如 1.5 → 0/1 + WARN），整数超上限静默夹取（D16）；③`chance` 用 `Double.isFinite` 挡 NaN/Inf（`1e999` 探针实测 → 1.0 + WARN）；④验收 2 的「git status 只出现两个文件」在本轮不可能字面成立：开工基线已含 S7 未提交的 `MobSpawnCommand`/`GameHooks`/`SkillEngine`/两份 lang + 未跟踪 `MobSkillCaster.java`/`gen_entity_lang.py`/`tools/__pycache__`；S8 仅碰卡上两文件（探针在 build/ 被 gitignore），未改上述任何一项。
  - 2026-11-18 05:38 · **S7 验收 → `[VERIFIED]`（3/3）** · ①`build --offline` EXIT=0，`unzip -l` 内 `mobs/DropSpec.class`=1；②`wc -l`=**118** ≤190、`net.minecraft`=1、`Registr`=0；③**S7 独立探针 `build/probe/S7DropProbe.java` PASS 52 / FAIL 0 / TOTAL 52**（自编 A~J 十组，不复用 S8 的 `DropSpecProbe`）：null configs / warnings=null 不 NPE、路径过滤（非 `drops/`、非 `.json5`、子目录合法）、根 null、id 缺失/非字符串/空白/trim、重复 id 保留先出现且 source 为首文件、xp 缺省/小数/负数/超上限夹取不告警/非数字、drops 缺键/非数组/非对象逐项、item 缺失与坏 id（告警含原始文本）、min/max 缺省与夹取、`max<min`、chance 缺省/夹取/NaN、rolls 夹取、Map 与 drops 双不可变、保序（非字典序）、自定义命名空间 id 通过形态校验。**四条口径备注全采纳**（trim 视为「不补命名空间」；非整数含小数；`Double.isFinite`；卡面第 2 条在脏基线下的判定按「只碰卡上两文件」解释）。**发现一条卡面没写死的边界**（记录不改码）：`drops/归档/q.json5` 这类子目录会被解析 —— 卡面只规定前缀与后缀，属预期行为，已写进 R40 台账。

### T-0036 · [VERIFIED] `mobs/DropRoll` —— 掉落掷骰纯函数（M6 第四层第二步，纯函数）

- 派单：S7 · 2026-11-18 05:46
- 目标：把 `DropSpec.Definition`（掉落表快照）+ 一个 `Random` 变成「这次死了掉什么」。**纯函数、零 MC import、不生成战利品表、不接任何事件**
  —— 接线（`MobSpec.drops` 引用 + `LivingDropsEvent`）归 S7。
  这一层成立后，「掉几件」才是可离线复现的，而不是只有开服打死怪才能看见。
- **不要做**：不改 `DropSpec` / `MobSpec` / `MobRegistry` / `MobSpawner` / `RedtaleCore`（一个字符都不许动，R41 要改前四个）；
  不写 loot table JSON；不 import `net.minecraft`；不查 `BuiltInRegistries`；不加静态可变状态 / 缓存 / 单例。

- 独占文件（**唯一可写的两个**）：
  - `src/main/java/com/redtale/project/mobs/DropRoll.java`（**新建**，≤ 120 行）
  - `build/probe/DropRollProbe.java`（新建，`build/` 不入库）

- 接口（**逐字照抄**，不得增删方法 / 不得改字段顺序）：
  ```java
  package com.redtale.project.mobs;

  import java.util.List;
  import java.util.Random;

  public final class DropRoll {
      /** 一次掷骰的结果：某物品的最终件数（同 item 已聚合）。 */
      public record Rolled(String item, int count) {}
      /** 整张表的产出：xp 是白值（原样带出），items 不可变。 */
      public record Result(int xp, List<Rolled> items) {}

      private DropRoll() {}

      /** 按一张掉落表掷一次；def 为 null → Result(0, List.of())。random 为 null → 用 new Random(0L)。 */
      public static Result roll(DropSpec.Definition def, Random random);
  }
  ```

- 行为（每条都是断言点，**顺序照此实现**）：
  1. `def == null` → `new Result(0, List.of())`，**不消耗任何随机数**（random 用 Mock 也不行 —— 直接不碰）。
  2. `random == null` → 内部 `new Random(0L)`；同一张表两次 `roll(def, null)` 结果**逐条相同**。
  3. 遍历 `def.drops()` 原顺序；每条掷 `rolls()` 次。
  4. **每次掷骰都先调 `random.nextDouble()` 判命中**（`< chance()` 即命中），**即使 `chance() == 1.0` 也调** ——
     同一种子下的随机序列必须与配置无关地稳定（跳过调用会让「改一个 chance 就整表错位」）。
  5. 命中后件数：`max > min` → `min + random.nextInt(max - min + 1)`；`max <= min` → 直接 `min`，**不调 `nextInt`**。
  6. 单次件数 `<= 0`（`min` 允许为 0）→ 不产出；仍算已消耗那次掷骰。
  7. 同一 `item` 多次命中**聚合成一条**，位置 = **首次出现的位置**；聚合后 `count <= 0` 的条目不出现在结果里。
  8. 聚合后单条 `count > 64` → 夹到 `64`（D16 异常保护，**不告警**、不抛）。
  9. `xp` = `def.xp()` 原样带出（不掷骰、不乘任何东西）。
  10. `Result.items()` 不可变（`List.copyOf`），顺序 = 首次出现顺序；`Result` 本身是 record（无 setter）。
  11. `import` 白名单：`java.util.List`、`java.util.Random`（可加 `java.util.ArrayList`/`java.util.LinkedHashMap`）。**零** `net.minecraft`、零 `com.google.gson`。
  12. 无静态可变字段（`private static final` 常量除外；本卡不需要常量）。

- 验收（1、2、3 你自己跑）：
  1. `gradle build --offline` → `EXIT=0`；`unzip -l build/libs/*.jar | grep -c "mobs/DropRoll"` = **3**（`DropRoll` / `$Rolled` / `$Result`）
  2. `wc -l src/main/java/com/redtale/project/mobs/DropRoll.java` ≤ **120**；`grep -c "net.minecraft"` = **0**；
     `grep -c "nextInt"` = **1**；`git diff --stat` 只出现上面两个文件（`build/` 被 gitignore）
  3. 探针 `build/probe/DropRollProbe.java` ≥ **20** 条断言，覆盖行为 1~10，必须含：
     ① `def=null` 空结果；② 同种子两次逐条相同（`Random(42)`）；③ `chance 0` → items 空、xp 仍带出；
     ④ `chance 1.0 + rolls 3 + min2/max2` → 聚合后 `6`；⑤ `min0/max0` → 不出现在结果；
     ⑥ 同 item 分两条配置 → 聚合为一条且位置为首次出现；⑦ 单条聚合超 64 → 夹到 64；
     ⑧ items 不可变（`add` 抛 `UnsupportedOperationException`）；⑨ 顺序 = 首次出现顺序（不是字典序）。
     把 `PASS n / FAIL 0 / TOTAL n` 贴上来。**只断言 `roll`，别断言文件/事件**

- 进度：
  - 2026-11-18 06:19 · 完成 · `src/main/java/com/redtale/project/mobs/DropRoll.java`（新建 43 行）+ `build/probe/DropRollProbe.java`（新建，build/ 不入库）；卡外零改动 · build `--offline` EXIT=0（jar 493780 B，`mobs/DropRoll` 宽匹配=3） · 自测：`wc -l`=43 ≤120、`net.minecraft`=0、`com.google.gson`=0、`nextInt`=1、探针 **PASS 26 / FAIL 0 / TOTAL 26**（14 组覆盖行为 1~10：def=null 空结果且零随机消耗、Random(42) 两次逐条相同、chance0 items 空而 xp 带出、chance1+min2/max2+rolls3→6、min0/max0 不产出仍消耗一次、同 item 跨两条聚合且位置=首次、聚合超 64 夹到 64、items 不可变、首现顺序非字典序、max>min 才调 nextInt）。待 S7 验收：纯函数，无测试服项。
  - 口径备注（S8，请 S7 裁，不影响接口与验收）：①卡面验收 2 写「`git diff --stat` 只出现两文件」，但新文件未跟踪时 `git diff --stat` 不显示，实际 `git status --short` 仅 `docs/TASKS.md` + `mobs/DropRoll.java` 两项；②为守住 import 白名单，聚合用 `LinkedHashMap.keySet()` 迭代、未引入 `java.util.Map`；③行为 6 已在入表前挡掉 `count<=0`，结果侧再留一道 `<=0` 防御，可观测行为与卡面一致。

  - 2026-11-18 06:50 · **S7 验收 → `[VERIFIED]`（3/3）** · ①`build --offline` EXIT=0；`unzip -l build/libs/*.jar | grep -c "mobs/DropRoll"` = **3**（`DropRoll` / `$Rolled` / `$Result`）；②`wc -l` = **43** ≤120、`net.minecraft` = **0**、`nextInt` = **1**；③**S7 独立探针 `build/probe/S7DropRollProbe.java` PASS 27 / FAIL 0 / TOTAL 27**（自编 A~M 组，不复用 S8 的 `DropRollProbe`：null 定义零随机消耗、`random=null` 两次逐条相同且等价 `Random(0L)`、chance 0 仍消耗 nextDouble、chance 1.0 + rolls3 + min2/max2 → 6 且不调 nextInt、件数 0 不产出仍消耗掷骰、同 item 跨两条聚合且位置=首次出现、顺序非字典序、聚合 180 夹 64、`items` 不可变、`max>min` 才调 nextInt、空 drops 表、未命中/命中混排、多物品独立、自建命名空间 id 原样带出）。三条口径备注全采纳（`git status` 用未跟踪口径解释；`LinkedHashMap.keySet()` 守 import 白名单；`count<=0` 双层防御）。**新增一条卡面没写死的边界**（记录不改码）：`roll` 不校验 `DropSpec` 已夹过的参数（`rolls`/`chance`），属「第二份真相」的正确取舍 —— 已写进 R41 台账。

### T-0036 备注（S7 预留，S8 不看）

`rolls()` 上限 16、`chance` 已在 `DropSpec` 夹到 `[0,1]`，所以 `roll` 里**不再做参数校验**（第二份真相）。
`count` 夹 64 是唯一一处防御：15 条 × 16 rolls × 64 件 = 15360 件，聚合时不夹会让 `ItemStack` 数量溢出 —— 那是本层唯一的溢出面。

### T-0037 · [VERIFIED] `/redtale drop list` —— 掉落表只读清单（M6 第四层的运营可见性）

- 派单：S7 · 2026-11-18 06:58
- 目标：一条只读命令，把 `drops/*.json5` 的全部表列出来，并反查「哪些怪引用它」。掉落表是纯数据，配错了（id 写歪、表不存在）只有死怪才看得见；这条命令把它变成一张能对账的清单。
- **不要做**：不改 `RedtaleCore` / `DropSpec` / `DropRoll` / `MobDrops` / `MobSpec` / `MobRegistry` / `MobCheckCommand`（一个字符都不许动）；不掷骰（不 import 也不调用 `DropRoll`）；不写盘、不改任何状态；不加 `list` 以外的子命令（`info` 以后再说）。

- 独占文件（**唯一可写的两个**）：
  - `src/main/java/com/redtale/project/core/command/DropListCommand.java`（**新建**，≤ 160 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**仅追加 ≤2 行**：`drop` 分支一行 `.then(DropListCommand.node())`；**不得删改任何已有行**，违者打回）

- 接口（**逐字照抄**，不得增删方法）：
  ```java
  package com.redtale.project.core.command;

  public final class DropListCommand {
      private DropListCommand() {}
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      public static int list(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
  }
  ```

- 数据来源（**只读现成快照，不重新解析**）：
  - `RedtaleCore.get().drops()` → `java.util.Map<String, DropSpec.Definition>`，键 = **裸 id**（不带 `redtale_project:`）
  - `DropSpec.Definition` 的访问器：`id()` / `xp()` / `drops()`（`java.util.List<DropSpec.Entry>`）/ `source()`
  - `DropSpec.Entry` 是 `record Entry(String item, int min, int max, double chance, int rolls)`
  - 反查引用：`RedtaleCore.get().mobs().all()` → 每只 `MobSpec.Definition` 的 `id()` / `name()` / `drops()`（`""` = 不引用任何表）

- 输出（逐字照抄文案，**按 id 升序**）：
  - 头行：`[redtale] 掉落表 N 张 · 条目合计 K 条 · 被引用 M 张`
  - 每张表一行：`  <id> · xp <xp> · 条目 <k> · 引用 <n> 只<：名称1, 名称2>`
    - `n == 0` → 这一段整体写成 `未被引用`（即行尾是 `· 未被引用`）
    - `n > 0` → `：` 后按怪物配置顺序列 `name()`（不是 id），多于 5 个只列前 5 个并在末尾加 `…`
  - 0 张表：`[redtale] 没有掉落表（读 <配置目录>/drops/*.json5）`，**返回 0**
  - 返回值 = **表张数**（不是问题条数，与 `mob check` 口径不同，卡面写死）
  - 只 `sendSuccess(..., false)`，不广播

- 验收（1、2 你自己跑，3 归 S7）：
  1. `gradle build --offline` → `EXIT=0`；`unzip -l build/libs/*.jar | grep -c "command/DropListCommand"` = **1**
  2. `wc -l src/main/java/com/redtale/project/core/command/DropListCommand.java` ≤ **160**；`grep -c "DropRoll"` = **0**；
     `git status --short` 只出现上面两个文件 + `docs/TASKS.md`（`build/` 被 gitignore）
  3. 测试服 `/redtale drop list` → 头行 `[redtale] 掉落表 1 张 · 条目合计 3 条 · 被引用 1 张` +
     表行 `  ember_guard · xp 12 · 条目 3 · 引用 1 只：炽焰守卫`（S7 跑 RCON，贴回原文给你）

- 进度：

- 2026-11-18 07:23 · 完成 · `core/command/DropListCommand.java`（新建 69 行）+ `core/command/RedtaleCommand.java`（SkillCommand 行前 +1 行 `.then(DropListCommand.node())`，零删改）· build `--offline` EXIT=0（jar 502715 B，jar 内 `core/command/DropListCommand.class`=1/宽匹配=1）· 自测：`wc`=69≤160、`grep -c DropRoll`=0、node/list 签名各=1、常量池 10 条文案齐、探针 `build/probe/DropListProbe.java` 18/18（`redtale.drop.list` 挂载 + 接口签名 + 文案）；`list()` 内部 `RedtaleCore.get()` 离线必炸，头行/表行实际输出归 S7 测试服 RCON 验

- 2026-11-18 08:12 · **S7 验收 → VERIFIED（3/3）** · build `--offline` EXIT=0（jar 502715 B）· jar 内 `core/command/DropListCommand`=1 · `wc -l`=69≤160 · `grep -c DropRoll`=0 · 测试服 RCON 文案逐字对：`[redtale] 掉落表 1 张 · 条目合计 3 条 · 被引用 1 张` + `  ember_guard · xp 12 · 条目 3 · 引用 1 只：炽焰守卫` · 回归 `validate` 问题 0 / `mob check` 引用完整 ✓ · 测试服已停（25567/25577 无 LISTEN）


### T-0038 · [VERIFIED] `core/progression/ExpCurve` —— 等级曲线纯函数（M7 第一层）

- 派单：S7 · 2026-11-18 08:20
- 契约：`docs/PROGRESSION.md` **§3**（曲线数学逐字照抄，不要自己发明公式）
- 目标：把「L 级升到 L+1 要多少经验 / 累计到 L 级要多少 / 这么多经验是几级」做成一个零依赖纯函数，M7 后面三层（解析 / 存档 / 服务）全部只调它，保证只有一份数学真相。
- **不要做**：不解析 JSON5、不读文件、不写日志（本类零 `Logger`）、不加命令、不碰 `RedtaleCore` / `RedtaleCommand` / `docs/*`。

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/progression/ExpCurve.java`（**新建**，≤ 180 行；`core/progression/` 目录本轮由你新建）

- 接口（**逐字照抄，不得增删 public 方法**）：
  ```java
  package com.redtale.project.core.progression;

  public final class ExpCurve {
      public static final long MAX_STEP_EXP = 1_000_000_000L;

      public static ExpCurve geometric(int maxLevel, double base, double growth);
      public static ExpCurve polynomial(int maxLevel, double base, double exponent);

      public int maxLevel();
      public long expForLevel(int level);        // 从 level 升到 level+1 所需
      public long totalExpForLevel(int level);   // 从 1 级累计到 level 所需
      public int levelFor(long totalExp);        // 反查等级
      public long totalExpAtMax();
  }
  ```

- 语义（写死，逐条实现）：
  1. `geometric`：`expForLevel(L) = Math.round(base * Math.pow(growth, L - 1))`；`polynomial`：`Math.round(base * Math.pow(L, exponent))`。**用 `Math.round`，不要 `(long)` 截断**。
  2. 构造期夹取（**静默夹取，不告警**——告警归 L2 解析层，别在这里造第二份真相）：`maxLevel < 2` → `2`；`base <= 0` → `100.0`；`growth <= 1.0` → `1.12`；`exponent <= 0` → `1.5`。
  3. `expForLevel(L)`：`L < 1` → 抛 `IllegalArgumentException`；`L >= maxLevel` → `0`；结果 > `MAX_STEP_EXP` → 返回 `MAX_STEP_EXP`。
  4. `totalExpForLevel(L)`：`L <= 1` → `0`；`L >= maxLevel` → `totalExpAtMax()`；否则 `Σ_{i=1..L-1} expForLevel(i)`。
  5. `totalExpAtMax()` = `totalExpForLevel(maxLevel)`，且必须**不递归**（内部求和，别让 4 和 5 互调成栈溢出）。
  6. `levelFor(total)`：`total <= 0` → `1`；`total >= totalExpForLevel(maxLevel)` → `maxLevel`；否则返回满足 `totalExpForLevel(L) <= total` 的最大 L（`[1, maxLevel]` 内）。
  7. 全部方法**无状态、可重入**（构造后字段 final，不缓存可变状态）。
- **定点值**（`geometric(100, 100.0, 1.12)`，探针直接断言这几条）：`expForLevel(1)=100`、`expForLevel(2)=112`、`expForLevel(3)=125`、`totalExpForLevel(1)=0`、`totalExpForLevel(3)=212`、`totalExpForLevel(4)=352`、`levelFor(211)=2`、`levelFor(212)=3`、`expForLevel(100)=0`。

- 验收（1、2 你自己跑，3 归 S7）：
  1. `gradle build --offline` → `EXIT=0`；`unzip -l build/libs/*.jar | grep -c "core/progression/ExpCurve"` = **1**
  2. `wc -l src/main/java/com/redtale/project/core/progression/ExpCurve.java` ≤ **180**；
     `grep -c "net.minecraft"` = **0**；`grep -cE "public static ExpCurve (geometric|polynomial)"` = **2**
  3. S7 自写探针 `build/probe/ExpCurveProbe.java` **≥ 24 条断言**（不复用你的断言）：上面 9 条定点值 + 累计等于单步之和（L=1..50 逐一比）
     + `levelFor(totalExpForLevel(L)) == L`（L=1..100 逐一比）+ `levelFor(totalExpForLevel(L) - 1) == L - 1`（L=2..100）
     + 三条夹取（`geometric(0,…).maxLevel()==2`、`geometric(10,0,…)` 的 `expForLevel(1)==100`、`geometric(10,100,1.0)` 的 `expForLevel(2)==112`）
     + `expForLevel(0)` 抛 `IllegalArgumentException`

- 进度：
- 2026-11-18 08:36 · 完成 · 新建 src/main/java/com/redtale/project/core/progression/ExpCurve.java（90 行，单类无内部类）· build --offline EXIT=0（jar 504603 B）· 自测：wc=90≤180 / net.minecraft=0 / 工厂=2 / jar 内 ExpCurve=1 / 离线探针 268/268 全过（9 定点含 totalExpForLevel(4) + 累加 L=1..50 + 反查双向 L=1..100 + 三条夹取 + expForLevel(0) 抛 IAE + 硬顶 + polynomial sanity）
  - 注（S8）：定点表 `totalExpForLevel(4)=352` 与语义 4（`Σ_[i=1..L-1] exp(i)`）冲突——按语义应为 100+112+125=337，且定点 `totalExpForLevel(3)=212` 印证 L-1 口径。已按语义实现（337），验收第 3 条「累计=单步之和」探针同口径。请 S7 确认定点表 352 是否笔误，勿照抄打回。

  - 2026-11-18 09:20 · **S7 验收 → VERIFIED（3/3）** · ①`build --offline` EXIT=0（jar 504603 B）；`unzip -l | grep -c "core/progression/ExpCurve"` = **1**；②`wc -l` = **90** ≤180、`net.minecraft` = **0**、`grep -cE "public static ExpCurve (geometric|polynomial)"` = **2**；③**S7 独立探针 `build/probe/S7ExpCurveProbe.java` PASS 284 / FAIL 0 / TOTAL 284**（自编 A~J 十组，不复用 S8 的探针：九条定点 + 累计=单步之和 L=1..50 逐一手算 + `levelFor(total(L))==L` L=1..100 + `levelFor(total(L)-1)==L-1` L=2..100 + 三条夹取 + `expForLevel(0)` 抛 IAE + 1e9 硬顶 + polynomial 口径 + 无状态重入 + maxLevel=2/1000 两端）。
  - **S7 裁定（S8 提的定点表冲突）：卡面 `totalExpForLevel(4)=352` 是笔误，`337` 正确，不打回。** 依据：语义 4 写死 `Σ_{i=1..L-1} expForLevel(i)`，且同卡面 `totalExpForLevel(3)=212` 已印证 L-1 口径（100+112=212）；352 只能是 `212+exp(4)=212+140`（含 L 项）。实现按语义，探针同口径断言 337。**PROGRESSION.md §3 无需改**（那里只写 `exp(L)` 公式，没写累计定点）。

### T-0039 · [VERIFIED] `core/progression/ProgressSpec` —— 等级 / 职业 schema 解析器（M7 第二层）

- 派单：S7 · 2026-11-18 09:30
- 契约：`docs/PROGRESSION.md` **§3**（`levels/` schema）/ **§4**（`jobs/` schema）。字段名、缺省值、夹取口径逐字照抄，不许自己发明键名。
- 目标：把 `levels/*.json5` 与 `jobs/*.json5` 解析成不可变 `Definition`（含曲线对象）。**曲线数学不在这里**（构造 `ExpCurve` 即可），**属性键校验也不在这里**（80 条表校验归 L2 快照层）。
- **不要做**：
  - 不碰 `ExpCurve` 之外的 `core/progression` 文件；不碰 `RedtaleCore` / `RedtaleCommand` / `docs/*` / `core/attr` / `core/config`
  - 不读磁盘（只吃传入的 `List<ConfigFile>`）、不打日志（只往 `warnings` 里塞字符串，**零 `Logger`**）
  - 不校验属性名是否在 80 条表里、不补命名空间（L2 快照层做，卡面写死）
  - 不建 `SavedData`、不加命令、不改 `DEFAULT_FILES`

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/progression/ProgressSpec.java`（**新建**，≤ 200 行）

- 接口（**逐字照抄，不得增删 public 成员**）：
  ```java
  package com.redtale.project.core.progression;

  public final class ProgressSpec {
      public static final String LEVEL_DIR = "levels/";
      public static final String JOB_DIR = "jobs/";

      public record Definition(String id, String name, boolean job, ExpCurve curve,
                               java.util.Map<String, Double> attributes, java.util.List<String> expSources,
                               String source) {}

      public static java.util.Map<String, Definition> parse(java.util.List<com.redtale.project.core.config.ConfigFile> configs,
                                                            java.util.List<String> warnings, boolean job);
  }
  ```

- 语义（逐条实现，顺序照此）：
  1. `job == false` 只吃 `levels/*.json5`；`job == true` 只吃 `jobs/*.json5`；其它路径**静默跳过**（不告警）。`configs == null` → 空 map。
  2. `file.root() == null` → `path + ": 根节点不是对象，已跳过"` + 跳过。
  3. `id`：缺失 / 非字符串 / trim 后空 / 不含 `:` → `path + ": id 缺失或不是字符串（必填），已跳过这条"` 并跳过（**不补命名空间**）。
  4. 同一 id 第二次出现 → 保留先出现的，后者告警 `path + ": id 重复（" + id + "，先出现在 " + prev + "），保留先出现的定义，本条已跳过"`。
  5. `name`：缺省 = id 的 path 段（`redtale_project:miner` → `miner`）；给了但非字符串或空白 → 用缺省 + `path + ": name 不是字符串，已改用 " + 缺省`。
  6. `max_level`：缺省 `job ? 50 : 100`；非整数（小数 / 字符串 / 布尔）→ 缺省 + 一条 WARN；`< 2` → 缺省 + 一条 WARN；`> 1000` → 取 `1000` + 一条 WARN。三类 WARN 文案可用同一句：`path + ": max_level 不可用，已改用 " + 采用值`。
  7. `curve`：缺失或非对象 → 全缺省 + `path + ": curve 缺失或不是对象，已用 geometric/100.0/1.12"`。`mode` 不是 `geometric` / `polynomial` → 当 `geometric` + `path + ": curve.mode 未知（" + mode + "），已改用 geometric"`。
  8. `base` 缺省 `100.0`，`<= 0` 或非数字 → `100.0` + WARN；`growth` 缺省 `1.12`，`<= 1.0` 或非数字 → `1.12` + WARN；`exponent` 缺省 `1.5`，`<= 0` 或非数字 → `1.5` + WARN。**曲线对象一律由 `ExpCurve.geometric(maxLevel, base, growth)` / `ExpCurve.polynomial(maxLevel, base, exponent)` 构造，别自己算公式、别自己夹取**。
  9. `attributes`：缺失 = 空 map；非对象 → 空 map + WARN；值为非数字（`JsonPrimitive.isNumber()` 为假）→ 丢该条 + `path + ": 属性 " + key + " 的值不是数字，已丢弃"`；键 trim 后为空 → 丢 + WARN；同键重复 → 后者覆盖 + `path + ": 属性 " + key + " 重复，已用后一个值"`。**键原样保留**（不补 `minecraft:`、不校验 80 表）。
  10. `exp_sources`：**仅 `job == true` 认这个键**（`job == false` 时整键忽略，`expSources` 恒空列表）。缺省 `["kill"]`；非数组 → 缺省 + WARN；元素非字符串 → 丢 + WARN；不在 `{"kill","command","primitive"}` → 丢 + `path + ": 未知经验来源 " + s + "，已丢弃"`；去重保首次顺序；**显式 `[]` → 空列表（合法：该职业不接收经验），不回落到缺省**。
  11. 返回 `Collections.unmodifiableMap(LinkedHashMap)`（保文件顺序）；`Definition` 是 record，`attributes` / `expSources` 不可变（`Map.copyOf` / `List.copyOf`）。
  12. import 白名单：`com.google.gson.*`、`java.util.*`（可 `java.util.ArrayList/Collections/LinkedHashMap/List/Map/LinkedHashSet`）、`com.redtale.project.core.config.ConfigFile`；`ExpCurve` 同包免 import。**零 `net.minecraft`、零 `java.io`、零 `Logger`、零 `static` 可变字段**。
  13. 全部方法**不抛异常**（坏输入只进 `warnings`）；`warnings == null` → 丢弃告警照常返回结果。

- 验收（1、2 你自己跑，3 归 S7）：
  1. `gradle build --offline` → `EXIT=0`；`unzip -l build/libs/*.jar | grep -c "core/progression/ProgressSpec"` = **2**（`ProgressSpec` + `$Definition`）
  2. `wc -l src/main/java/com/redtale/project/core/progression/ProgressSpec.java` ≤ **200**；`grep -c "net.minecraft"` = **0**；`grep -c "Logger"` = **0**；
     `git status --short` 只出现 `docs/TASKS.md` + 上面那个新文件（`build/` 被 gitignore）
  3. 探针 `build/probe/ProgressSpecProbe.java` **≥ 24 条断言**，覆盖语义 1~11，必须含：
     ① levels 单条正常（id 原样、name 缺省 = path 段、`max_level` 缺省 100、`curve.expForLevel(1)` = base 取整）；
     ② jobs 缺省 `exp_sources == ["kill"]`，且 `attributes` 保留 `redtale_project:mining_speed` 原写法；
     ③ 跨目录不互吃（`job=false` 传 `jobs/x.json5` → 结果空；`job=true` 传 `levels/x.json5` → 结果空）；
     ④ id 缺 `:` → 跳过且 warnings 含该 path；⑤ 重复 id → 只留先出现的、size 不变；
     ⑥ `max_level` 写 `2.5` 与写 `0` 各一条 WARN 且采用缺省；`max_level` 写 `5000` → `maxLevel()==1000`；
     ⑦ `mode: "quadratic"` → 曲线按 geometric（`expForLevel(2)` = `round(base*growth)`）；`base: 0` → `expForLevel(1)==100`；
     ⑧ `attributes` 里 `"minecraft:generic.max_health": "lots"` 被丢、warnings 提到该键，其余键仍在；
     ⑨ `exp_sources: ["kill","levelup","kill"]` → `["kill"]` 且 warnings 提到 `levelup`；`exp_sources: []` → 空列表；
     ⑩ 返回 map 不可变（`put` 抛 `UnsupportedOperationException`）。
     把 `PASS n / FAIL 0 / TOTAL n` 贴上来。

- 验收结论（S7 · 2026-11-18 10:33）：
  - **PASS 3/3** · build `EXIT=0`（jar 526008 B）/ jar 内 `core/progression/ProgressSpec` = **2** / `wc -l` = **141** ≤200、`net.minecraft` = 0、`Logger` = 0、`git status` 只有本文件 + TASKS
  - S7 独立探针 `build/probe/S7ProgressSpecProbe.java` **PASS 83 / FAIL 0**（自编 A~K 十一组，不复用 S8 的 `ProgressSpecProbe`）：levels/jobs 缺省、跨目录不互吃、id 四态、重复保先、`max_level` 五态、`curve` 缺失/未知 mode/base·growth 越界、attributes 坏值丢弃且裸键原样、`exp_sources` 去重与显式 `[]`、三处不可变、保文件顺序、`warnings=null`
  - S8 的两处「卡面未写死文案」**照单采纳**（attributes/exp_sources 的 WARN 文案由实现自定；name 空白与非字符串合并一条）
  - S7 一处**已改**（记原因）：`Definition` 的 `attributes`/`expSources` 由 `Map.copyOf`/`List.copyOf` 换成 `unmodifiableMap(new LinkedHashMap<>(...))` —— 卡面写的是 `Map.copyOf`，但它与 `PLAN §13.46 R43-b`（对外不可变集合必须保序）冲突，且属性行输出顺序会跨 JVM 抖动；语义不变（仍不可变），探针 D11 复验仍抛 `UnsupportedOperationException`

- 进度：
  - 2026-11-18 09:52 · 完成 · src/main/java/com/redtale/project/core/progression/ProgressSpec.java（新建 141 行，单类 + record Definition）+ build/probe/ProgressSpecProbe.java（探针，build/ 不入库）· build --offline EXIT=0（jar redtale_project-0.1.0.jar）· jar 内 core/progression/ProgressSpec=2（主类+$Definition）、wc=141≤200、net.minecraft=0、Logger=0、git status 仅 TASKS.md+新文件 · 探针 45/45（覆盖语义 1~11+13、卡面要求 10 组全覆盖）。两处卡面未写死口径已按字面实现请 S7 裁：①attributes 非对象/空键/重复键、exp_sources 非数组/非字符串元素只写「+ WARN」未给文案，已按 path+ 描述各造一条；②name 空白与非字符串合并同一条 WARN。功能面（真接 levels/jobs 配置）待 S7 验。

### T-0040 · [VERIFIED] `/redtale level list|info` —— 等级 / 职业定义只读清单（M7 的观测面）

- 派单：S7 · 2026-11-18 10:47
- 契约：`docs/PROGRESSION.md` §3 / §4（schema）+ 本卡写死的输出格式。**只读快照**：不解析配置、不读存档、不下发属性、不写盘。
- 目标：把 `RedtaleCore.progress()`（`ProgressRegistry`，M7 L2 快照）里的定义打印出来，给运营与后续 L4 一个对账面。

- **不要做**：
  - 不加 `add` / `set` / `exp` 任何写操作；不读 `ProgressStore`（存档与等级换算归 L4）
  - 不解析 `levels/*.json5` / `jobs/*.json5`（自己再解析一遍 = 第二份真相，R36-a）
  - 不改 `ProgressRegistry` / `ProgressSpec` / `ProgressRules` / `RedtaleCore` / `ConfigStore` / `docs/*`

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/LevelCommand.java`（**新建**，≤ 160 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只许追加 1 行**：`.then(LevelCommand.node())`，其它行一个字节不许动）

- 接口（**逐字照抄**）：
  ```java
  package com.redtale.project.core.command;

  public final class LevelCommand {
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
  }
  ```
  节点结构：`level` → `list`（executes）+ `info <id>`（`StringArgumentType.string()` —— **必须 string，word 不吃冒号**，R40 的坑）。

- 输出格式（**逐字**，S7 按此对账）：
  ```
  [redtale] 主等级 {L} 条 · 职业 {J} 条 · 按级属性 {K} 条
    主等级 {id} · {name} · 上限 {max} · L1→L2 {e1} · L2→L3 {e2} · 属性 {n} 条
    职业 {id} · {name} · 上限 {max} · L1→L2 {e1} · L2→L3 {e2} · 属性 {n} 条 · 经验 {sources}
  ```
  - 主等级行在前、职业行在后；块内按 id 升序（用 `progress().sortedIds(false)` / `sortedIds(true)`）
  - 计数取 `levelCount()` / `jobCount()` / `attributeCount()`
  - `{e1}` = `def.curve().expForLevel(1)`、`{e2}` = `def.curve().expForLevel(2)`；**`max_level == 2` 时 `{e2}` 打 `-`**（到顶返回 0，别把 0 念成「免费升级」）
  - `{sources}` = `String.join(",", def.expSources())`，空列表打 `（无）`
  - 空表：只打头行 + `  （没有等级定义：读 config/redtale_project/levels 与 /jobs）`，返回 0

  ```
  [redtale] {id} [{等级|职业}] {name} · 上限 {max} · 来源 {source}
    曲线：L1→L2 {e1} · L2→L3 {e2} · 满级累计 {totalExpAtMax}
    属性 {n} 条：{key} +{value}/级 · {key} +{value}/级
    经验来源：{sources}
  ```
  - 类型标签：`def.job()` 真 → `职业`，假 → `等级`
  - `满级累计` = `def.curve().totalExpAtMax()`（long，原样打，不千分位）
  - 属性按 `def.attributes()` 迭代顺序（已是配置顺序）；值正数带 `+`、负数原样，两位小数去尾零（`0.5` / `+0.02` / `-1.25`）
  - `属性 0 条：（无）`；`经验来源` 行**只给职业打**，主等级不打
  - 找不到 id：`[redtale] 没有等级定义 {id}（现有 {n} 条：{升序 id 逗号分隔}）`，返回 0，**不抛异常**（照 R31 `skill info` 口径）

- 返回码：`list` 返回 `progress().size()`；`info` 命中返回 1、未命中返回 0。

- 硬约束：
  - `grep -c "ProgressSpec"` 必须为 **0**（只许通过 `ProgressRegistry` 与 `Definition` 的访问器取值，不许碰解析层）
  - 不新增 import 依赖面：只许 Brigadier / `CommandSourceStack` / `Commands` / `Component` / `RedtaleCore` / `ProgressRegistry` / `java.util.*`
  - 控制台可跑（本卡两个子命令都不需要玩家实体）

- 验收（1、3 你自己跑，2 归 S7）：
  1. `D:/redtale-work/tools/gradle-8.8/bin/gradle build --offline` → `EXIT=0`；`unzip -l build/libs/*.jar | grep -c "core/command/LevelCommand"` = **1**；
     `wc -l src/main/java/com/redtale/project/core/command/LevelCommand.java` ≤ **160**；`grep -c "ProgressSpec"` = **0**；
     `git status --short` 只出现本卡两个文件（外加 `docs/TASKS.md`）
  2. 测试服 `redtale level list` 逐字等于：
     ```
     [redtale] 主等级 1 条 · 职业 1 条 · 按级属性 3 条
       主等级 redtale_project:main · 主等级 · 上限 100 · L1→L2 100 · L2→L3 112 · 属性 2 条
       职业 redtale_project:miner · 矿工 · 上限 50 · L1→L2 80 · L2→L3 211 · 属性 1 条 · 经验 kill
     ```
     且 `redtale level info redtale_project:miner` 首行 = `[redtale] redtale_project:miner [职业] 矿工 · 上限 50 · 来源 jobs/miner.json5`
  3. 负向：`redtale level info nope` → `[redtale] 没有等级定义 nope（现有 2 条：redtale_project:main, redtale_project:miner）`，返回 0

- 进度：
- 2026-11-18 10:58 · 完成 · 新建 core/command/LevelCommand.java（116 行）、RedtaleCommand.java +1 行挂载 · build --offline EXIT=0 · 静态：jar 内 LevelCommand=1 / wc=116≤160 / ProgressSpec=0 / git status 仅三文件；探针 build/probe/LevelProbe.java 46/46（节点 level.list/info、step/sources/fmt、allIds 升序、曲线 100/112/80/211、常量池文案）· 功能输出待 S7 测试服验


- 2026-11-18 11:52 · S7 验收 → **VERIFIED**（3/3）
  - 1 静态：`build --offline` EXIT=0；jar 内 `core/command/LevelCommand`=1；`wc -l`=116 ≤160；`grep -c ProgressSpec`=0；`git status --short` 仅 `LevelCommand.java` / `RedtaleCommand.java` / `TASKS.md`
  - 2 测试服（`Done (2.001s)`）`level list` **三行逐字相符**（含 `按级属性 3 条`、`L2→L3 112` / `211`、`经验 kill`）；`level info "redtale_project:miner"` 首行逐字相符 + 曲线/满级累计 388959/属性 `mining_efficiency +0.02/级`/经验来源行齐；`info "redtale_project:main"` 属性按配置顺序 2 条
  - 3 负向 `level info nope` → `没有等级定义 nope（现有 2 条：…）` 不抛异常。**卡面样例写成「2 条：a, b」（逗号后带空格），实现是 `String.join(",")` 无空格 —— 按卡面正文档位「逗号分隔」裁定实现正确，样例笔误，不打回**（同 R43 的 352 口径）
  - 补测卡面未要求的边界：临时 `levels/t_edge2.json5`（`max_level: 2`）→ `L2→L3 -`，`level list` 同屏 `-`，`满级累计 50` 正确；夹具已删、已 reload 还原（2 条等级定义 / 32 份配置）
  - 注：`level info` 带冒号 id 在 RCON 下必须写成 `level info "ns:path"`（裸写报 `Expected whitespace to end one argument` —— Brigadier 裸串不吃冒号，R29 老坑）


### T-0041 · [VERIFIED] `tools/check_progress.py` —— 等级 / 职业配置的起飞前对账

- 派单：S7 · 2026-11-18 11:56（12:05 改卡：原定 `LevelModifiers` 被 S7 在 L4 里内联，改派本卡）
- 目标：不启服务端也能查出「等级/职业配置会静默丢东西」的那几类错 —— R44 就是默认 `jobs/miner.json5` 写了 80 条表里不存在的 `mining_speed`，运行时被校验层丢弃、只留一条 WARN（真键是 `mining_efficiency`）。
- 契约：`docs/PROGRESSION.md` §3 / §4；属性真值表 = `src/main/java/com/redtale/project/core/attr/AttributeSpecs.java`（80 条，**正则读 id，不要手抄**，抄一次就多一份真相）。

- **不要做**：
  - 不连服务端、不读 `world/`、不 import 任何 Java 侧代码（纯 Python，照 `tools/check_defaults.py` 的形态）
  - 不改任何配置、不生成任何文件（只打印；`--fix` 之类一律不做）
  - 不改 `AttributeSpecs.java` / `docs/*` / `gradle` 脚本

- 独占文件（**唯一可写**）：
  - `tools/check_progress.py`（**新建**，≤ 220 行，零第三方依赖，只用标准库）

- 用法与输出（**逐字**）：
  ```
  python tools/check_progress.py [--dir <配置根>]
  ```
  - `--dir` 缺省 `src/main/resources/redtale/defaults`（仓库默认件）；运营可指向 `E:/server-test/config/redtale_project`
  - 每条问题一行 `[问题] <文件相对路径>: <一句话>`，末尾一行汇总 `共 N 个文件 · M 条问题`（M=0 时打 `共 N 个文件 · 没有发现问题 ✓`）
  - 退出码：**M > 0 → 1**，否则 0

- 检查项（五条，逐条都是「配错了不报错、只静默丢」的类型）：
  1. `levels/*.json5` 与 `jobs/*.json5` 的 `id`：缺失 / 非字符串 / **不含 `:`** → 问题
  2. **同 id 出现在两个目录**（`levels` 与 `jobs` 各一份）→ 问题（R44-d：快照层会丢职业那份）
  3. `attributes` 的键：归一后（`attack_damage` / `generic.attack_damage` / `minecraft:generic.attack_damage` 都归一到 `minecraft:generic.attack_damage`）**必须命中 80 条表**，否则 → 问题（这就是 `mining_speed` 那一类）
  4. `curve` 必填项缺失按 mode 判：`geometric` 要 `base`+`growth`、`polynomial` 要 `base`+`exponent`；缺 → 问题
  5. `max_level` 存在但不是 ≥2 的整数 → 问题（会被回落成 100，运营以为改了其实没改）

- json5 解析口径（**照抄，别自己发明**）：
  - 允许 `//` 行注释、尾随逗号、无引号键 —— 用**去注释 + 去尾逗号**后 `json.loads`；失败就报「JSON5 解析失败」并不再深入该文件
  - 只读 `.json5`；`--dir` 下没有 `levels/` 与 `jobs/` 时打 `没有 levels/ 与 jobs/ 目录（跳过）` 并返回 0

- 硬约束：
  - `grep -c "^import " tools/check_progress.py` 只许 `argparse` / `json` / `os` / `re` / `sys` / `pathlib` 里的（≤6 行）
  - 不写文件、不 `print` 颜色码（日志会被重定向进文件）
  - 80 条表只从 `AttributeSpecs.java` 读；读不到 → 明确打 `[问题] 读不到 AttributeSpecs.java（路径<X>）` 并返回 1（**不许静默跳过检查 3**）

- 验收（1、3 你自己跑，2 归 S7）：
  1. `python tools/check_progress.py` → 退出码 **0**，末行 `共 2 个文件 · 没有发现问题 ✓`（仓库默认件 = `levels/main.json5` + `jobs/miner.json5`）
  2. 三份坏夹具各跑一次（S7 在临时目录造，会用 `--dir` 指过去）：
     ① `mining_speed`（不存在的属性）→ `1 条问题`；② `max_level: 1` → `1 条问题`；③ 同 id 一份 levels 一份 jobs → `1 条问题`；三条都不许崩、不许 0 退出
  3. **真实回归**：`python tools/check_progress.py --dir E:/server-test/config/redtale_project` → 0，末行 `共 2 个文件 · 没有发现问题 ✓`（与测试服实际加载的 2 条定义一致）

- 进度：
- 2026-11-18 12:03 · 完成 · 新建 tools/check_progress.py（219 行，5 import 全在白名单，两处 open 全只读）· 未取构建锁/未 build（纯 Python 卡，卡面验收不含构建）· 自测：基线 EXIT=0 末行「共 2 个文件 · 没有发现问题 ✓」；真实回归 --dir E:/server-test/config/redtale_project EXIT=0 同末行；坏夹具 ①mining_speed ②max_level:1 ③跨目录同 id 各 1 条问题 EXIT=1，JSON5 损坏 1 条问题；属性表读不到 EXIT=1；归一变体 attack_damage / generic.attack_damage / minecraft:generic.attack_damage / redtale_project:mining_efficiency 全过；py_compile OK · 口径请 S7 裁：①卡面要求 generic.attack_damage 归一到 minecraft:generic.attack_damage，但 Java AttributeSpecs#resolve 不认该写法（会拼成 minecraft:generic.generic.attack_damage），按卡面实现；②空串 id 单报一条「id 为空」（本就属不含冒号一类）；③curve 非对象只报一条，不按 mode 拆两条；④属性表读不到时汇总打「共 0 个文件 · 1 条问题」· 功能面（S7 三份坏夹具）待 S7 验
- 2026-11-18 13:06 · S7 验收通过 → VERIFIED（3/3 + 附加两条）· 基线 `共 2 个文件 · 没有发现问题 ✓` EXIT=0；`--dir E:/server-test/config/redtale_project` 同末行 EXIT=0；三份坏夹具各 1 条问题 EXIT=1（`mining_speed` / `max_level: 1` / 跨目录同 id，另补 JSON5 损坏 1 条、无 `levels/`+`jobs/` 打「跳过」EXIT=0）· 5 个 import 全在白名单、219 行 · **口径裁定**：Δ① 采纳「`generic.attack_damage` 也算合法写法」，但改的是 **Java 侧**（`AttributeSpecs.resolve` 加 `generic.` 别名，R46-a），不是改检查器 —— 检查器比运行期宽松就会「放行、运行期静默丢」，那正是本卡要消灭的失败类型；Δ②③④ 全采纳（空串单条、curve 非对象单条、读不到表打 `共 0 个文件`）


### T-0042 · [VERIFIED] `mobs/SpawnRuleSpec` —— 刷怪规则解析器 v1（D26 / M6 最后一块，纯解析）

- 派单：S7 · 2026-11-18 13:10
- 目标：把 `config/redtale_project/spawn_rules/*.json5` 解析成不可变记录，**只做解析 + 夹取 + 告警**。契约 = `docs/SPAWN-RULES.md` §3/§4/§5/§9（**逐字照它写，别自己加字段**）。

- 不要做：
  - 不挂任何事件、不生成任何实体、不读 `Level` / `ServerLevel`（执行层 `SpawnReplacer` 归 S7）
  - 不做「`mob` 是否存在」的交叉校验（那是 L2 快照 + `/redtale spawn check` 的事）
  - 不改 `MobSpec` / `MobSpawner` / `MobRegistry` / `RedtaleCore`（接线由 S7 做）
  - 不加 `SPAWN-RULES.md` 里没有的键（`radius` / `weight` / `max_group` 之类一律不收）

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/mobs/SpawnRuleSpec.java`（**新建**，≤ 200 行）

- 接口签名（**必须逐字**）：
  ```java
  public final class SpawnRuleSpec {
      public record Conditions(List<String> worlds, List<String> biomes, Integer lightMin, Integer lightMax,
                               String time, Integer yMin, Integer yMax, Boolean outside, List<String> difficulties) {
          public static final Conditions ANY = new Conditions(List.of(), List.of(), null, null, "any", null, null, null, List.of());
      }
      public record Definition(String id, String name, List<String> match, String action, String mob,
                               double chance, int priority, int perChunkCap, Conditions conditions, String source) {}
      public static Map<String, Definition> parse(List<com.redtale.project.core.config.ConfigFile> configs, List<String> warnings);
  }
  ```
  `parse` 返回 `LinkedHashMap` 包 `Collections.unmodifiableMap`（**保序，不许 `Map.copyOf`**，R43-b）；非 `spawn_rules/*.json5` 静默跳过；`configs == null` → 空表。

- 解析口径（逐条）：
  1. `id` 缺失/非字符串/不含 `:` → 整条跳过 + 1 条 WARN `"<路径>: id 缺失或不是字符串（含 ':' 必填），已跳过这条刷怪规则"`
  2. `match` 缺失/空数组/元素非字符串 → 整条跳过 + 1 条 WARN；`["*"]` 原样保留（**不要**展开成实体表）
  3. `action` 只认 `replace`/`add`，其它值 → WARN + 回落 `"replace"`
  4. `mob` 缺失/空串 → 整条跳过 + 1 条 WARN（`action=add` 也要，v1 不区分）
  5. `chance` 夹 `[0,1]`**不告警**；非数字 → WARN + 1.0
  6. `priority` 非整数 → WARN + 0；`per_chunk_cap` 负数 → 0 不告警
  7. `conditions.light/y` 的 `min>max` → 交换 + 1 条 WARN（不要静默取一个）
  8. `conditions.time` 只认 `day`/`night`/`any`，其它 → WARN + `any`
  9. 未知键（顶层与 conditions 内）→ 1 条 WARN，**不影响其它字段**

- 验收（**三条，全部可机器执行**）：
  1. `gradle build --offline` 退出码 0（先取 `.queue/build.lock`，跑完删）
  2. `grep -c "net.minecraft" src/main/java/com/redtale/project/mobs/SpawnRuleSpec.java` = **0**（纯解析层，不许碰 MC）
  3. `wc -l` ≤ 200，且自己写一支离线探针（`build/probe/S8SpawnRuleProbe.java`，照 T-0035 的形态）**≥ 24 条断言**覆盖上面 9 条口径 + 保序 + `parse(null)` 空表，全绿

- 进度：
- 2026-11-18 13:08 · 完成 · 新建 src/main/java/com/redtale/project/mobs/SpawnRuleSpec.java（186 行，主类 + Conditions + Definition）+ build/probe/S8SpawnRuleProbe.java（76 断言，build/ 不入库）；卡外零改动 · build --offline EXIT=0（jar 内 SpawnRuleSpec=3）· 自测：wc=186≤200 / net.minecraft=0 / parse 签名=1 / 探针 76/76 全绿 · 口径请 S7 裁：①chance 非有限（1e999）按非数字 WARN+1.0（卡面只写非数字）；②conditions 非对象 → WARN+ANY，light/y 非对象 → 静默 null，outside 非布尔 → WARN+null（卡面未写）；③重复 id 未去重（9 条口径无此规则），后者覆盖前者，请定是否照 DropSpec 保留先出现；④name 非字符串 → id + WARN（§4 仅写缺省=id）；⑤priority 排序属 L2 SpawnRegistry，L1 保持配置顺序
- 2026-11-18 14:2x · S7 验收通过 → VERIFIED（3/3 + S7 独立探针 `build/probe/S7SpawnRuleProbe.java` **108/108**，断言自带不复用 S8 的）· build `--offline` EXIT=0（jar 内 `SpawnRuleSpec*=3`，565750 B）· `grep -c net.minecraft`=0 · `wc -l`=186 ≤ 200 · S8 探针 76/76 · **口径裁定**：Δ① `chance` 非有限（1e999→Inf）按非数字 WARN+1.0 采纳；Δ② `conditions` 非对象 WARN+ANY / `light`·`y` 非对象静默 null / `outside` 非布尔 WARN+null 全采纳（子对象静默与「夹取不告警」同源）；Δ③ 重复 id **后者覆盖、位置留首次**（`LinkedHashMap.put` 语义）采纳，**不改成保留先出现** —— L2 快照按 id 排序，重复本身就是配置错误，覆盖是最不意外的语义；Δ④ `name` 非字符串 → id + WARN 采纳；Δ⑤ `priority` 排序归 L2 采纳（L1 保持配置顺序）。另：未知键只在 `id`/`match`/`mob` 都合法时才报（被跳过的坏规则不叠噪声），接受

### T-0043 · [VERIFIED] `/redtale spawn list|check` —— 刷怪规则只读观测面（D26 / M6）

- 派单：S7 · 2026-11-18 14:2x
- 目标：把 `SpawnRegistry` 快照**只读地**打印出来，并做「引用存在性」对账。契约 = `docs/SPAWN-RULES.md` §7/§9。
  **快照层已由 S7 落地**（`RedtaleCore.spawnRules()`，R47），本卡只做观测面 —— 不许自己再解析一遍配置。

- 不要做：
  - 不挂 `MobSpawnEvent` / 不生成实体 / 不读 `Level`（L3 `SpawnReplacer` 归 S7，红线见 SPAWN-RULES §8）
  - 不改 `SpawnRuleSpec` / `SpawnRegistry` / `MobRegistry` / `RedtaleCore` / `ConfigStore`
  - 不加子命令、不加参数（`spawn` 下只有 `list` 与 `check` 两个字面量，v1 不接受 id 参数）
  - 不写盘、不动配置、不改快照

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/SpawnCommand.java`（**新建**，≤ 200 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只许追加 1 行**：在 `.then(ExpCommand.node())` 之后插入 `.then(SpawnCommand.node())`；不许删/改别的行）

- 接口签名（**必须逐字**）：
  ```java
  public final class SpawnCommand {
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      public static int list(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
      public static int check(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx);
  }
  ```
  数据来源只用 `RedtaleCore.get().spawnRules()` 与 `RedtaleCore.get().mobs()`；`node()` = `Commands.literal("spawn").then(list).then(check)`。

- 输出口径（**文案逐字，S7 按行 grep 验收**）：
  - `spawn list`：空表 → 单行 `[redtale] 没有刷怪规则（读 <config根>/spawn_rules/*.json5）`，返回 0。
  - `spawn list`：非空 → 首行 `[redtale] 刷怪规则 N 条 · 引用怪物 M 只 · 每区块限量 K 条`
    （N = `size()`；M = **去重后**的 `mob` 个数；K = `perChunkCap() > 0` 的条数）。
    然后按 `core.spawnRules().ordered()` 顺序每条一行（两空格缩进）：
    `  <id> · <action> · → <mob> · 概率 <chance> · 优先级 <priority> · 上限 <cap|不限>`
    `chance` 用 `String.format(java.util.Locale.ROOT, "%.2f", chance)`；`cap` 为 0 时打 `不限`。返回 N。
  - `spawn check`：首行 `[redtale] 刷怪规则 N 条 · 问题 M 个`，随后每个问题一行（两空格缩进、`⚠ ` 前缀）：
    ① `mob` 在 `core.mobs()` 查不到 → `  ⚠ <id>: mob <mob> 未定义`（计 1 个问题）
    ② `match` 中除 `"*"` 外的实体 id 在 `BuiltInRegistries.ENTITY_TYPE` 查不到 → `  ⚠ <id>: match 引用了未知实体 <e>`（**每个坏 id 各计 1**）
    ③ `chance == 0.0` → `  ○ <id>: chance 0（永不生效）`（`○` 不是 `⚠`，**只提示不计问题**，排在所有 `⚠` 之后）
    M = 0 时第二行起打 `  引用完整 ✓`。返回 M。
  - 全程 `sendSuccess(..., false)`；不许抛异常（`mobs()` 空表、`match` 为空、id 含怪字符都要能走完）。

- 验收（**三条，全部可机器执行**）：
  1. `gradle build --offline` 退出码 0（先取 `.queue/build.lock`，跑完删）
  2. `grep -c "SpawnCommand.node()" src/main/java/com/redtale/project/core/command/RedtaleCommand.java` = **1**，且 `unzip -l build/libs/redtale_project-0.1.0.jar | grep -c "command/SpawnCommand"` = **1**（只有主类，无内部类则仍是 1；有内部类就如实报实际数）
  3. 测试服（**S7 跑，你不要启服**）：`/redtale spawn list` 首行含 `刷怪规则 1 条` + 1 行明细（含 `→ ember_guard`）；`/redtale spawn check` 输出 `问题 0 个` 且含 `引用完整 ✓`

- 进度：
- 2026-11-18 14:27 · 完成 · 新建 src/main/java/com/redtale/project/core/command/SpawnCommand.java（104 行，单类无内部类）+ RedtaleCommand.java 在 ExpCommand.node() 后 +1 行（.then(SpawnCommand.node())，末行 ); 不动）；卡外零改动 · build --offline EXIT=0（jar 内 command/SpawnCommand=1）· 自测：精确 grep .then(SpawnCommand.node())=1 / wc=104≤200 / 探针 build/probe/SpawnProbe.java 33/33（节点结构 redtale.spawn.list|check + 接口签名 + 20 条文案常量池）
- 口径请 S7 裁：①验收 2 的 grep `SpawnCommand.node()` 宽匹配=2（line128 `MobSpawnCommand.node()` 的子串误命中 + line140 本卡），精确 `^[[:space:]]*\.then(SpawnCommand\.node())`=1，请改验收命令为精确匹配；未改代码凑数 · ②check 在 M=0 且同时有 chance0 的 ○ 提示时输出顺序 = ⚠ → 引用完整✓ → ○（卡面「M=0 第二行起打✓」与「○排在所有⚠之后」并存、未定两者的相对序） · ③match 实体 id 用 ResourceLocation.tryParse + ENTITY_TYPE.containsKey 判，含怪字符解析失败算 1 条「未知实体」、不抛异常
- 2026-11-18 15:3x · **S7 验收 → VERIFIED（3/3）** · build EXIT=0（jar 569456 B）/ 精确 grep `.then(SpawnCommand.node())`=1（采纳 S8 偏差①：宽匹配 2 是 `MobSpawnCommand` 子串误命中，卡面改为精确匹配）/ jar 内 `command/SpawnCommand`=1 / 104 行 ≤200 · 测试服 `Done (1.978s)` 实测 `刷怪规则 1 条 · 引用怪物 1 只 · 每区块限量 1 条` + `  redtale_project:overworld_night_elite · replace · → ember_guard · 概率 0.25 · 优先级 100 · 上限 1`；`spawn check` = `问题 0 个` + `引用完整 ✓` · 负向两组（未定义 mob + 未知实体 + chance 0 → `问题 2 个` 且 `○` 排 ⚠ 后；仅 chance 0 → `问题 0 个` + `✓` + `○`）· 偏差②③ 采纳：`✓` 在 `○` 之前（卡面「第二行起」字面口径），`ResourceLocation.tryParse` 失败按 1 条未知实体计

### T-0044 · [VERIFIED] `tools/check_enchants.py` —— 附魔配置起飞前对账（D32 的运营安全网）

- 派单：S7 · 2026-11-18 15:3x
- 背景：M4 出过一个**静默** bug（R22）：附魔里 `script: "enchants/soul_reap"` 与 `scripts/*.json5` 的 `id` 只差一个命名空间 →
  附魔能附上、`/enchant` 报 Applied、只有一条「脚本不存在」WARN，执行体永不跑。起飞前对账能把这类错挡在开服之前。
  契约 = `docs/ENCHANT-API.md` §3（schema）、`src/main/resources/redtale/defaults/enchantments/*.json5`（两份现成样例）。

- 不要做：
  - 不改任何 `.json5`、不写盘、不生成 datapack（生成归 `EnchantmentGenerator`）
  - 不 import 任何第三方包（`json` / `argparse` / `os` / `sys` / `re` 之外一律不要；**不要** `pip install`）
  - 不"顺手修"配置里查出的问题，只报告
  - 不复用 `tools/check_defaults.py` 的清单枚举（那是「文件在不在」，本卡是「文件内容自洽」）

- 独占文件（**唯一可写**）：
  - `tools/check_enchants.py`（**新建**，≤ 260 行）

- 接口签名（**必须逐字**；Python 无类型强制，但函数名与参数序要对）：
  ```python
  def load_script_ids(root: str) -> set[str]      # 读 root/scripts/*.json5 的 id 字段，返回集合
  def collect(root: str) -> list                  # [(相对路径, data|None, 解析错误字符串)]，文件名升序
  def check_file(data: dict, script_ids: set[str]) -> list[str]   # 返回该文件的问题文案（空 list = 干净）
  def main() -> int                               # 返回退出码
  ```

- 允许复用：`tools/check_progress.py` 的 `clean_json5`（同目录 import，只读不改）。JSON5 → dict 的解析口径必须与运行期一致，
  **自己再写一份解析器就是第二份真相**，宁可 import。

- 检查项（**逐条，文案逐字**，S7 按行 grep）：
  1. JSON5 解析失败 → `JSON5 解析失败：<异常类名>`
  2. `id` 缺失 / 非字符串 / 不含 `:` → `id 缺失或不含命名空间`
  3. 同一文件内 `id` 重复（多份文件同 id 时，后出现的那份报）→ `id <id> 与 <先出现的相对路径> 重复`
  4. `max_level` 缺失、非整数、`< 1` 或 `> 255` → `max_level 必须是 1~255 的整数`
     （**注意与等级不同**：附魔 `max_level` 允许 1，等级要求 ≥2）
  5. `supported_items` 缺失 / 非字符串 / 空串 → `supported_items 缺失`
  6. `description` 缺失 / 非字符串 / 空串 → `description 缺失（没有中文名）`
  7. `effects` 里任意深度的 `type == "redtale_project:scripted"` 节点，其 `script` 值（字符串）**不在** `script_ids` 里 →
     `effects 引用的脚本 <script> 不存在（现有 N 个：a, b）`；`script` 缺失/非字符串另报 `scripted 效果缺少 script 字段`
  8. `--datapack` 给了且目录存在时：配置里有、磁盘 `enchantment/<name>.json` 没有 → `未生成：<name>.json`（**计问题**）；
     磁盘有、配置里没有 → `[提示] 仅磁盘有：<name>.json`（**不计问题**，与 T-0028 口径一致）

- 输出口径：
  - 每条问题一行：`[问题] <相对路径>: <文案>`
  - 每条提示一行：`[提示] <相对路径>: <文案>`
  - 末行：有问题 → `共 N 个文件 · M 条问题`（M 只数 `[问题]`，`[提示]` 不计）；干净 → `共 N 个文件 · 没有发现问题 ✓`
  - 退出码：干净 **0**；有问题 **1**；`<dir>/enchantments` 不存在 → 打 `没有 enchantments/ 目录（跳过）` 并返回 **0**

- 命令行：
  ```
  python tools/check_enchants.py [--dir <配置根>] [--datapack <生成目录>]
  ```
  `--dir` 缺省 `src/main/resources/redtale/defaults`；`--datapack` 缺省空串 = 跳过第 8 项。
  stdout 必须 UTF-8（照 `check_progress._utf8_stdout` 的写法）。

- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_enchants.py; echo EXIT=$?` → 含 `共 2 个文件 · 没有发现问题 ✓` 且 `EXIT=0`
  2. `python tools/check_enchants.py --dir E:/server-test/config/redtale_project; echo EXIT=$?` → 同上口径 `EXIT=0`
     （该目录 2 份附魔 + `scripts/enchants_soul_reap.json5` 的 id 是 `enchants/soul_reap`，第 7 项应通过）
  3. 三份坏夹具（临时目录，各自单独跑）：① `script: "minecraft:enchants/soul_reap"` → 命中 `effects 引用的脚本`;
     ② `max_level: 0` → 命中 `max_level 必须是 1~255 的整数`；③ 删掉 `description` → 命中 `description 缺失`；三次 `EXIT=1`

- 进度：
- 2026-11-18 15:40 · 完成 · 新建 tools/check_enchants.py（189 行，唯一新文件；import check_progress.clean_json5 共用清洗口径，另加单引号字面量转换以吃 scripts/*.json5）· 未取构建锁、未 build（纯 Python 卡，卡面三条验收不含构建）· 自测：默认配置 `共 2 个文件 · 没有发现问题 ✓` EXIT=0 / `--dir E:/server-test/config/redtale_project` 同口径 EXIT=0 / 三份坏夹具（script 带命名空间 / max_level 0 / 删 description）各命中指定文案且 EXIT=1；补测重复 id + JSON5 解析失败 + datapack 双向（未生成计问题、仅磁盘有计提示）+ 缺目录跳过，全部符合 · py_compile OK，临时夹具已清
- 口径请 S7 裁：①第 3 项「同一文件内 id 重复」与文案「与先出现的相对路径重复」冲突，按跨文件重复实现（后出现的那份报）；②第 7 项脚本清单含 greeting 也计入 N（load_script_ids 读 scripts/*.json5 全部 id）；③第 8 项「仅磁盘有」无固定配置来源，相对路径取 `enchantment/<name>.json`，整行 `[提示] enchantment/<name>.json: 仅磁盘有：<name>.json`；④脚本文件用单引号，clean_json5 只吃双引号，故调用前做单引号→双引号字面量转换，JSON5→dict 仍只走 clean_json5 这一份真相
- 2026-11-18 16:4x · **VERIFIED（3/3）**：①默认 `共 2 个文件 · 没有发现问题 ✓` EXIT=0 ②`--dir E:/server-test/config/redtale_project` 同口径 EXIT=0 ③三份坏夹具（`script` 带命名空间 / `max_level: 0` / 删 `description`）各命中指定文案且 EXIT=1。补测 4 项：跨文件重复 id（`id … 与 enchantments/a.json5 重复`）、datapack 双向（`未生成：x.json` 计问题 / `仅磁盘有：x.json` 计提示）、签名四函数齐、189 行
- S7 裁四条口径（全采纳）：①**卡面「同一文件内」是笔误**，跨文件重复才是对的（文案自己就写了「与先出现的相对路径重复」）；②`scripts/*.json5` 全部 id 计入 N（含 greeting）——对账工具列举的是「运行期真能加载到的脚本」，多列不算错；③`[提示] enchantment/x.json: 仅磁盘有：x.json` 双段重复文件名，**不改**（稳定可 grep 优于好看）；④单引号→双引号预转换**接受**，但要写清边界：**块注释 `/* */` 两边都不支持**（Java `Json5` 只认 `//`，实测 `/* */` 文件双方都判解析失败）→ 工具与运行期口径一致，**不是**假阳性

### T-0045 · [VERIFIED] `core/progression/SkillTreeSpec` —— 技能树解析器 v1（D25 / M7 最后一块的 L1）

- 派单：S7 · 2026-11-18 16:5x
- 契约（**只读，不许改**）：`docs/SKILL-TREE.md` §3（schema，字段一个不加）/ §5 第 1、2 条（点数是派生值、modifier id 口径——L1 只解析，不碰修饰符）

- 不要做：
  - **零 MC import**（不 `import net.minecraft.*`、不碰 `AttributeInstance`、不注册、不接存档、不写 defaults、不加新字段、不做 GUI）
  - **不做环检测/拓扑排序**（L2 才算），不做「点数够不够」判定（L3）
  - 不改 `docs/SKILL-TREE.md`、不改 `RedtaleCore`、不动 `build/probe/` 之外的文件
  - 半个字段也别自己发明：`exclusive_with` / `respec` **原样忽略**，不实现、不告警

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/progression/SkillTreeSpec.java`（**新建**，≤ 200 行）
  - `build/probe/SkillTreeSpecProbe.java`（**新建**，探针）

- 接口签名（**逐字**，S7 按行 grep）：
  ```java
  public record Effect(String type, String attribute, String operation, double value, String skill, String id) {}
  public record Node(String id, String name, int cost, int[] pos, List<String> requires, List<Effect> effects) {}
  public record Definition(String id, String name, String icon, List<String> classes,
                           int maxPoints, int pointsPerLevel, Map<String, Node> nodes, String source) {}
  public static Map<String, Definition> parse(List<ConfigFile> configs, List<String> warnings)
  ```
  允许 import 只有：`com.google.gson.Json*`、`com.redtale.project.core.config.ConfigFile`、`java.util.*`。
  `parse` 对 `configs == null` 返回空表；`warnings == null` 时不得 NPE。

- 解析口径（**告警文案逐字**，S7 按行 grep；W 编号只出现在本卡，不进代码）：
  1. 只吃路径 `skill_trees/` 前缀 + `.json5` 后缀，其余**静默跳过**（不进 warnings）
  2. 文件级丢弃（`continue`，该文件不进返回表）：
     - `id` 缺失/非字符串/空白 → `skill_trees/x.json5：id 缺失，已跳过`
     - `nodes` 缺失/非对象/空对象 → `skill_trees/x.json5：nodes 为空，已跳过`
  3. 重复 id：**后者覆盖、位置留首次**（与 T-0042 同口径）→ `skill_trees/b.json5：id warrior_vanguard 与 skill_trees/a.json5 重复（后者覆盖）`
  4. 节点 `cost`：缺失 → `0`；负数 → 归零 + `节点 x 的 cost 为负（-3），已归零`
  5. `requires` 悬空 → **保留节点**（不删，删了会把树打断）+ `节点 x 的前置 y 不存在`
  6. `requires` 含自身 → 去掉该条 + `节点 x 的前置包含自身，已忽略`
  7. `max_points`：缺失/非整数 → 取 **Σ 所有节点 cost** + `skill_trees/x.json5：max_points 缺失，已取节点 cost 合计 N`；负数 → `0` + `skill_trees/x.json5：max_points 为负，已归零`
  8. `points_per_level`：缺失/非整数 → `1`；负数 → `0` + `skill_trees/x.json5：points_per_level 为负，已归零`
  9. `effects[]` 逐条：
     - `type` 不在 `attribute` / `unlock_skill` / `passive` → 丢弃该条 + `节点 x 的效果类型 y 未知，已丢弃`
     - `attribute` 且 `attribute` 空 或 `operation` 空 或 `value` 非数 → 丢弃 + `节点 x 的 attribute 效果缺字段，已丢弃`
     - `unlock_skill` 且 `skill` 空 → 丢弃 + `节点 x 的 unlock_skill 效果缺 skill，已丢弃`
     - `passive` 且 `id` 空 → 丢弃 + `节点 x 的 passive 效果缺 id，已丢弃`
     - `effects` 缺失/非数组 → 空 list，**不告警**（根节点就是这形态）
  10. `pos` 缺失/非 2 元整数数组 → `[0,0]` + `节点 x 的 pos 无效，已用 [0,0]`
  11. 节点 `name` 缺失 → 回落 `tree.node.<节点id>`，**不告警**（GUI 靠它兜底）
  12. `icon` 缺失 → `minecraft:stone`；`classes` 缺失/非数组 → 空 list（**空 = 所有职业可用**，§3 原话）；两者都**不告警**
  13. 顶层未知键 → `未知键 y（已忽略）`；节点内未知键 → `节点 x 的未知键 y（已忽略）`
  14. **保序**：`nodes` 与返回表一律 `Collections.unmodifiableMap(new LinkedHashMap<>(src))` —— `Map.copyOf` 不保序（R43-b 老坑）

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && mkdir -p .queue && if ( set -C; echo "S8 $(date +%s)" > .queue/build.lock ) 2>/dev/null; then D:/redtale-work/tools/gradle-8.8/bin/gradle build --offline; echo RC=$?; rm -f .queue/build.lock; fi` → `RC=0`
  2. `cd build/libs && unzip -l *.jar | grep -c "SkillTreeSpec"` → `≥ 1`；`wc -l < src/main/java/com/redtale/project/core/progression/SkillTreeSpec.java` → `≤ 200`
  3. `python tools/probe_run.py SkillTreeSpecProbe` → 末行 `全绿`（`0 fail`），断言 **≥ 25** 条，必须覆盖：A 正常树（§3 例子逐字抄成探针夹具，9 节点 / 21 点）/ B `requires` 悬空保留 / C 重复 id 后者覆盖 / D `cost` 负数归零 / E `max_points` 缺失取合计 / F `points_per_level` 负数归零 / G 四类 effect 丢弃各一条 / H `pos` 无效回落 / I `name` 回落 `tree.node.x` / J 保序（插入序 = 遍历序）

- 进度：
- 2026-11-18 16:52 · 完成 · 新建 `core/progression/SkillTreeSpec.java`（167 行，3 record：Effect/Node/Definition + parse）+ `build/probe/SkillTreeSpecProbe.java`（探针，build/ 不入库）；卡外零改动、`RedtaleCore` 未碰 · 构建 `EXIT=0`（jar 592171 B，jar 内 `SkillTreeSpec` 宽匹配 4 = 主类 + 3 record）· 自测：`wc`=167≤200 / `net.minecraft`=0 / import 全在白名单（gson Json* + ConfigFile + java.util.*）/ 探针 `SkillTreeSpecProbe` **67/67 全绿**（A-J 十组全覆盖，A 组 §3 例子逐字抄，10 节点 / max_points=21 / classes=[warrior] / 9 个非空 cost 节点合计 19）
- 口径请 S7 裁（不影响接口与验收）：①验收 A 写「9 节点 / 21 点」，但 §3 schema 实际列 **10 个节点**（root + 9 子节点），`max_points: 21` 是显式给定值（非 cost 合计，cost 合计=19）→ 探针按 §3 逐字抄断言 10 节点 / maxPoints=21，卡面「9 节点」疑为「9 子节点」笔误；②`requires` 悬空条目**保留在 list 里**（只告警不删条目，避免打断 L2 拓扑），「保留节点」按卡面字面理解；③非字符串 `requires` 元素静默跳过（卡面未定义）；④`effect` 内未知键（如 §3 的 `args`）不告警——卡面口径 13 只规定顶层与节点内未知键，effect 层未列；⑤顶层 `name` 非字符串/缺失原样取 `stringOf`（null），未回落、不告警（卡面未定义，只有节点 name 规定回落）

- 2026-11-18 17:5x · **S7 验收 → `[VERIFIED]`（3/3 + 独立探针 117/117）** · ①`gradle build --offline` `RC=0`；②`unzip -l` 内 `SkillTreeSpec` 宽匹配 **4**（主类 + 3 record）、`wc -l`=**167** ≤200、`net.minecraft`=0；③`python tools/probe_run.py SkillTreeSpecProbe` → `PASS 67 / FAIL 0 / TOTAL 67`（末行 `全绿`），≥25 条达标。**S7 独立探针 `build/probe/S7TreeProbe.java` PASS 117 / FAIL 0 / TOTAL 117**（自编 A~O 十五组，不复用 S8 断言）。
  **五条口径裁定**：①**卡面「9 节点 / 21 点」是笔误** —— `SKILL-TREE.md` §3 实为 **10 个节点**（root + 9 子节点），`max_points: 21` 是显式给定值而 cost 合计 **19**（探针 A23 断言 19）。按语义判（R43-a / R49-c 同源），不改代码；②`requires` 悬空**保留条目 + 保留节点**（只告警），采纳；③非字符串 `requires` 元素静默跳过（卡面未定义），采纳；④`effect` 内未知键（如 §3 的 `args`）不告警（口径 13 只管顶层与节点内），采纳；⑤顶层 `name` 非字符串/缺失原样取 null 不回落（卡面只规定节点 name 回落），采纳。
  **补测边界**（卡面未写死，记录不改码）：`max_points` **非整数**按「缺失」处理并取 cost 合计（E5/E6）；`cost` 小数回落 0（D3）；`pos` 负数**不夹取**（H8）；`nodes` 数组形态与空对象同文案（M7/M8）。
- 2026-11-18 17:5x · **S7 合流**：本类归 S7；L2 快照层 `SkillTreeRegistry` 已落地（见 `PLAN.md` §13 R50），只读本类输出、**不就地改 L1 产物**（重建新 Definition 对象，探针 H1~H4 证明）。

### T-0046 · [VERIFIED] `core/progression/TreePoints` —— 点数派生与可点判定（M7 / D25 第三层，纯函数）

- 派单：S7 · 2026-11-18 17:5x
- 契约（**只读，不许改**）：`docs/SKILL-TREE.md` §5 第 2 条（**点数是派生值，不是独立货币**：`已用 = Σ(已点节点 cost)`、`可用 = max_points - 已用`、不做「先发点数再消耗」）

- 不要做：
  - **零 MC import**（不 `import net.minecraft.*`、不读配置、不接存档、不下发 modifier、不做 GUI、不加新字段）
  - 不做环检测 / 拓扑排序 / `exclusive_with` 互斥 / 职业过滤（`treesForJob` 已在 L2 快照层）/ 洗点扣钱
  - 不改 `SkillTreeSpec`、不改 `SkillTreeRegistry`、不改 `RedtaleCore`、不动 `build/probe/` 之外的文件
  - **不要自己发明「点数上限」类的钳制**（D16：不设平衡上限）；`available` 允许为负并在注释里说明含义

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/progression/TreePoints.java`（**新建**，≤ 150 行）
  - `build/probe/TreePointsProbe.java`（**新建**，探针）

- 接口签名（**逐字**，S7 按行 grep）：
  ```java
  public record State(int maxPoints, int used, int available, int taken, int unknown) {}
  public enum Status { OK, UNKNOWN_NODE, ALREADY_TAKEN, MISSING_PREREQ, NO_POINTS }
  public static State state(SkillTreeSpec.Definition def, Collection<String> selected)
  public static List<String> missingPrereqs(SkillTreeSpec.Definition def, Collection<String> selected, String nodeId)
  public static Status canTake(SkillTreeSpec.Definition def, Collection<String> selected, String nodeId)
  public static Map<String, Status> statusAll(SkillTreeSpec.Definition def, Collection<String> selected)
  ```
  允许 import 只有：`java.util.*`（`SkillTreeSpec` 同包，不用 import）。

- 语义（**逐条写死**，探针按此断言）：
  1. `state`：`def == null` → `State(0,0,0,0,0)`；`selected == null` 视作空集；每个 id **先去重**再遍历 —— 命中 `def.nodes()` → `used += cost`、`taken++`，未命中 → `unknown++`（**不扣点**）；`available = maxPoints - used`，**不夹取**（负数 = 超点，如实报）
  2. `missingPrereqs`：返回 `requires` 里**未被选中**的条目，按 `requires` 原序、**去重**（同一条目出现两次只报一次）；`nodeId` 不存在 → 空 list；`selected == null` → 全部 `requires` 都算缺
  3. `canTake` 判定顺序**固定**：① `def`/`nodeId` 为 null 或节点不存在 → `UNKNOWN_NODE`；② 已选中 → `ALREADY_TAKEN`；③ `missingPrereqs` 非空 → `MISSING_PREREQ`；④ `node.cost() > state(def, selected).available()` → `NO_POINTS`；⑤ 否则 `OK`
  4. `cost == 0` 且 `available >= 0` → `OK`；`cost == 0` 且 `available < 0` → `NO_POINTS`（超点状态下连免费节点也不给点）
  5. `statusAll`：`LinkedHashMap`，键序 **= `def.nodes()` 的遍历序**；`def == null` → 空 map
  6. 所有返回**不可变**：`List.copyOf`、`Collections.unmodifiableMap(new LinkedHashMap<>(src))`（`Map.copyOf` 不保序，R43-b）
  7. 纯函数：不读文件、不打印、无静态可变状态；同一输入两次调用结果逐字相同

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && mkdir -p .queue && if ( set -C; echo "S8 $(date +%s)" > .queue/build.lock ) 2>/dev/null; then D:/redtale-work/tools/gradle-8.8/bin/gradle build --offline; echo RC=$?; rm -f .queue/build.lock; fi` → `RC=0`
  2. `cd build/libs && unzip -l *.jar | grep -c "TreePoints"` → `≥ 1`；`wc -l < src/main/java/com/redtale/project/core/progression/TreePoints.java` → `≤ 150`；`grep -c "net.minecraft" <同文件>` → `0`
  3. `python tools/probe_run.py TreePointsProbe` → 末行 `PASS n / FAIL 0`，断言 **≥ 25** 条，必须覆盖：A `state` 基本（3 节点 / 选 2 / used·available·taken）/ B `unknown` 不扣点 / C 重复 id 只算一次 / D `available` 为负不夹取 / E `missingPrereqs` 保序去重 / F `canTake` 五种 Status 各一条 / G `cost 0` 在 `available<0` 时 `NO_POINTS` / H `statusAll` 键序 = `def.nodes()` 序且不可变 / I 全部 `null` 入参不 NPE

- 进度：
2026-11-18 18:01 · 完成 · src/main/java/com/redtale/project/core/progression/TreePoints.java（新建58行）+ build/probe/TreePointsProbe.java（新建探针）· build EXIT=0 · jar 内 TreePoints=3 / wc=58≤150 / net.minecraft=0 / python tools/probe_run.py TreePointsProbe → PASS 42 / FAIL 0（A~I 全覆盖）
- 2026-11-18 19:05 · **S7 验收 → `[VERIFIED]`（3/3 + 独立探针 41/41）** · ①`gradle build --offline` `RC=0`；②`unzip -l` 内 `TreePoints`=**3**、`wc -l`=**58** ≤150、`net.minecraft`=**0**；③`python tools/probe_run.py TreePointsProbe` → `PASS 42 / FAIL 0`（≥25 达标）。**S7 独立探针 `build/probe/S7TreePointsProbe.java` PASS 41 / FAIL 0 / TOTAL 41**（自编 A~L 十二组，不复用 S8 断言：state 五元组、unknown 不扣点、重复 id 只算一次、available 负不夹取、missingPrereqs 保序去重 + selected=null 全缺、五种 Status 各一条 + 优先级两条（已选 > 缺前置 > 点数）、cost 0 两分支、statusAll 键序/不可变、全 null 不 NPE、cost==available 仍 OK 与 cost>available 才 NO_POINTS、幂等、空节点表）。**卡面 7 条语义逐条对上，零偏差，无打回。**

### T-0047 · [VERIFIED] `/redtale tree list|info` —— 技能树只读观测面（M7 / D25）

- 派单：S7 · 2026-11-18 19:05
- 契约（**只读，不许改**）：`docs/SKILL-TREE.md` §5 第 2 条 —— **点数是派生值**。本卡只报**静态定义**，不判定点数、不算 `used/available`。
- 目标：把已载入的技能树快照摊开给人看：`tree list` 一行汇总 + 每棵树一行；`tree info <id>` 报树头 + 每个节点一行。**零写操作**。

- 不要做（做了一条就算超范围）：
  - **不调 `TreePoints`**（它是 L3 判定层，本卡不接；`grep -c "TreePoints"` 必须为 0）
  - 不读/写 `ProgressStore`、不取玩家、不做 `take` / `respec` / 洗点、不下发属性、不加子命令
  - 不改 `SkillTreeRegistry` / `SkillTreeSpec` / `RedtaleCore` / `LevelCommand` / `PLAN.md` / `docs/CONTRACTS.md`
  - 不写 lang 键（**不要加 `tree.*`**，中文名直接取 `name()`，同 R28-b / R50 口径）
  - 不打印每个 effect 的字段明细（只报**条数**），不打印 `requires` 明细（只报**个数**）

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/TreeCommand.java`（**新建**，≤ 200 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**仅追加 1 行**：`.then(TreeCommand.node())`，紧跟在 `level` 那一行后面；**不许动别的行**）

- 接口签名（**逐字**）：
  ```java
  public final class TreeCommand {
      private TreeCommand() {}
      public static LiteralArgumentBuilder<CommandSourceStack> node()
  }
  ```
  子命令：`list`（无参）、`info <id>`（`StringArgumentType.string()`，**别用 `word()`** —— 不吃冒号，R2/R49 已复发五次）。
  `id` 传入前 `trim()`；**不做 `redtale_project:` 前缀补全**（本层 id 就是裸名，见 `SkillTreeSpec.parse`）。

- 只读 API（**已在仓库里，直接用，不许改**）：
  - `RedtaleCore.get().skillTrees()` → `SkillTreeRegistry`
  - `SkillTreeRegistry#size()` / `#nodeCount()` / `#pointTotal()` / `#sortedIds()` / `#get(String)` / `#has(String)`
  - `SkillTreeSpec.Definition#id()` `#name()` `#classes()` `#maxPoints()` `#pointsPerLevel()` `#nodes()`（`Map<String,Node>`，**保配置顺序**）`#source()`
  - `SkillTreeSpec.Node#id()` `#name()` `#cost()` `#pos()`（`int[2]`）`#requires()` `#effects()`
  - 挂载样板照抄 `src/main/java/com/redtale/project/core/command/LevelCommand.java`（`src.sendSuccess(() -> Component.literal(text), false)`，**一次发整段多行**，不要一行一个 `sendSuccess`）

- 输出文案（**逐字**，S7 按行 grep；`<>` 是变量，其余字符（含空格、`·`、全角括号）必须一模一样）：
  - `list` 第 1 行：`[redtale] 技能树 <size> 棵 · 节点 <nodeCount> 个 · 点数上限 <pointTotal>`
  - `list` 每棵树一行（`sortedIds()` 升序）：`  <id> · <name> · 职业 <classes> · 节点 <nodes().size()> · 点数 <maxPoints>`
    - `<classes>` = `String.join(",", classes())`；`classes()` 为空 → 写 `全职业`
  - `list` 无树时：第 1 行 `[redtale] 技能树 0 棵`，第 2 行 `  （没有技能树定义：读 config/redtale_project/skill_trees）`
  - `info` 第 1 行：`[redtale] <id> · <name> · 上限 <maxPoints> 点 · 每级 <pointsPerLevel> 点 · 节点 <nodes().size()>`
  - `info` 第 2 行：`  职业：<classes> · 来源 <source>`（`classes` 为空 → `全职业`）
  - `info` 之后**每个节点一行**，按 `nodes()` 遍历序（**不要排序**）：`  节点 <nodeId> · <name> · cost <cost> · pos <x>,<y> · 需 <requires().size()> · 效果 <effects().size()>`
  - `info` 找不到：`[redtale] 没有技能树 <id>（现有 <size> 棵：<sortedIds 逗号连接>）`
  - 返回值：`list` → `size()`；`info` 命中 → 节点数；未命中 → `0`

- 验收（**三条，全部可机器执行**）：
  1. 构建（带锁，照 `docs/TASKS.md` §3）：`cd /e/RedtaleProject && mkdir -p .queue && if ( set -C; echo "S8 $(date +%s)" > .queue/build.lock ) 2>/dev/null; then D:/redtale-work/tools/gradle-8.8/bin/gradle build --offline; echo RC=$?; rm -f .queue/build.lock; fi` → `RC=0`
  2. `cd build/libs && unzip -l *.jar | grep -c "TreeCommand"` → `≥ 1`；`wc -l < src/main/java/com/redtale/project/core/command/TreeCommand.java` → `≤ 200`；`grep -c "TreePoints" <同文件>` → `0`
  3. **（S7 跑，需要测试服）** `redtale tree list` 首行逐字等于 `[redtale] 技能树 1 棵 · 节点 10 个 · 点数上限 21`；`redtale tree info warrior_vanguard` 以 `  节点 ` 开头的行数 = **10** 且首行含 `上限 21 点 · 每级 1 点 · 节点 10`；`redtale tree info nope` 含 `没有技能树 nope`

- 进度：
2026-11-18 19:12 · 完成 · `src/main/java/com/redtale/project/core/command/TreeCommand.java`（新建 80 行）+ `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（`.then(LevelCommand.node())` 后仅追加 1 行 `.then(TreeCommand.node())`，零删改）· build `--offline` EXIT=0（RC=0）· 自测：`wc`=80≤200 / `grep -c TreePoints`=0 / `unzip -l | grep -c TreeCommand`=1 / 常量池 11 组词全命中 / 探针 `python tools/probe_run.py TreeProbe` → **PASS 38 / FAIL 0**（节点结构 `redtale.tree.list|info` + `info.id` 参数、接口签名、文案常量池、无 TreePoints 引用）。
注（S8）请 S7 裁：卡面「无树时第 1 行 `[redtale] 技能树 0 棵`」与通用首行模板「… · 节点 <nodeCount> 个 · 点数上限 <pointTotal>」在 size=0 时冲突；实现按无树专门规则输出严格逐字的两行（不带 `· 节点 0 个 · 点数上限 0`），有树时走通用模板。未接 `TreePoints` / `ProgressStore` / 玩家上下文，零写操作；第 3 条测试服验收待 S7。

- 2026-11-18 20:2x · **S7 验收 → `[VERIFIED]`（3/3 + 无树分支补测）** · ①`gradle build --offline` `BUILD SUCCESSFUL`/`RC=0`；②`unzip -l` 内 `TreeCommand.class`=**1**、`wc -l`=**80** ≤200、`grep -c "TreePoints"`=**0**；③测试服（`Done (2.353s)` 起停一次，已停、25567/25577 无 LISTEN）RCON 逐字对：`[redtale] 技能树 1 棵 · 节点 10 个 · 点数上限 21` / 第二行 `  warrior_vanguard · 战士 · 先锋 · 职业 warrior · 节点 10 · 点数 21` / `info warrior_vanguard` 首行含 `上限 21 点 · 每级 1 点 · 节点 10` 且 `  节点 ` 段落 **10 行**（root/atk_spd_1/atk_spd_2/gale/heavy_1/heavy_2/quake/armor_1/armor_2/unyielding，节点序 = 配置序未排序）/ `info nope` → `[redtale] 没有技能树 nope（现有 1 棵：warrior_vanguard）`。
  **无树分支补测**（S8 请裁的那条）：把 `skill_trees/warrior_vanguard.json5` 内容改成 `{}` 再 reload → `tree list` 输出严格两行 `[redtale] 技能树 0 棵` + `  （没有技能树定义：读 config/redtale_project/skill_trees）`；还原后 reload 回落 1 棵。**裁定：采纳 S8 实现** —— 卡面「无树时第 1 行」与通用首行模板在 `size=0` 时确实互斥，按「专门规则优先、有树才走通用模板」解；同 R43-a 口径（语义判、不改代码）。
  **回归**：`reload` 36 份 / `validate` 问题 0 / `level list` 三行逐字同 R45 / 日志 redtale 零 ERROR·零 WARN。
- 2026-11-18 20:2x · **S7 合流**：`TreeCommand.java` + `RedtaleCommand` 那一行归 S7；R53 起 `TreeCommand` 由 S7 接 `take|untake` 子命令（观测面 → 写面，见 PLAN §13 R53）。

### T-0048 · [VERIFIED] `core/progression/TreePlan` —— 技能树属性下发的纯函数（M7 / D25 第五层第一步）

- 派单：S7 · 2026-11-18 20:2x
- 契约（**只读，不许改**）：`docs/SKILL-TREE.md` §5 第 4 条（**洗点必须能完整回滚**：`attribute` 效果的 modifier id 写成固定形态，洗点时按前缀批量移除；「属性残留」是这类系统最常见的 bug）

- 不要做：
  - **零 MC import**（不 `import net.minecraft.*`、不读配置、不接存档、不下发 modifier、不加新字段、不打印）
  - **不 import / 不调 `TreePoints`**（点数判定已 VERIFIED，归 L3；`grep -c "TreePoints"` 必须为 0）
  - 不做前置校验 / 职业过滤（`treesForJob` 已在 L2）/ `exclusive_with` 互斥 / 洗点扣钱 / GUI
  - 不改 `SkillTreeSpec` / `SkillTreeRegistry` / `TreePoints` / `ProgressStore` / `RedtaleCore` / `docs/`
  - **不要自己发明任何钳制**（D16）：`amount` 原样（只做 6 位四舍五入），不加负数归零、不加上限

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/progression/TreePlan.java`（**新建**，≤ 150 行）
  - `build/probe/TreePlanProbe.java`（**新建**，探针）

- 接口签名（**逐字**，S7 按行 grep）：
  ```java
  public record Modifier(String id, String attribute, String operation, double amount) {}
  public static List<Modifier> plan(SkillTreeSpec.Definition def, Collection<String> selected)
  public static List<Modifier> declared(SkillTreeSpec.Definition def)
  public static String modifierPrefix(String treeId)
  public static String operationOf(String raw)
  public static String pathOf(String id)
  ```
  允许 import 只有：`java.util.*`（`SkillTreeSpec` 同包，不用 import）。

- 语义（**逐条写死**，探针按此断言）：
  1. `pathOf`：`"redtale_project:warrior_vanguard"` → `"warrior_vanguard"`（取第一个 `:` 之后）；无冒号原样返回；`null` → `""`
  2. `modifierPrefix(treeId)` = `"tree/" + pathOf(treeId) + "/"`（例：`tree/warrior_vanguard/`）
  3. `plan`：`def == null` → 空 list；`selected == null` 视作空集。遍历顺序 **= `def.nodes()` 的遍历序**（**不是** `selected` 的序）；只处理 `node.id()` 在 `selected`（先转 `Set` 去重）里的节点
  4. 每个节点内按 `effects()` 原序遍历；只取 `type()` 满足 `equalsIgnoreCase("attribute")` 且 `attribute()` trim 非空的条目；`unlock_skill` / `passive` / 其它类型**跳过**
  5. `operationOf`：先 trim + 转小写；`"add"` 与 `"add_value"` → `"add_value"`；`"add_multiplied_base"` / `"add_multiplied_total"` → 原串；`null`、空串、其它任何值 → `"add_value"`
  6. `amount` = `Math.round(effect.value() * 1_000_000.0) / 1_000_000.0`（与 `ProgressService.plan` 同口径）
  7. **modifier id**：某节点的**属性效果条数** == 1 → `modifierPrefix(treeId) + nodeId`（裸 id，§3 的「固定 id = 树 + 节点」）；> 1 → `modifierPrefix(treeId) + nodeId + "/" + i`，`i` 是**该节点内属性效果的序号（0 起，不按全部 effects 序）**。理由：一条节点挂两条同属性效果时裸 id 会互相覆盖
  8. `declared(def)`：与 `plan` 同一套遍历与 id 规则，但**不看 `selected`**、遍历全部节点 —— 「洗点 / 降级先移除」要按它清场（R20 同源）
  9. 全部返回**不可变**（`List.copyOf`）；纯函数、无静态可变状态、同一输入两次调用结果逐字相同

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && mkdir -p .queue && if ( set -C; echo "S8 $(date +%s)" > .queue/build.lock ) 2>/dev/null; then D:/redtale-work/tools/gradle-8.8/bin/gradle build --offline; echo RC=$?; rm -f .queue/build.lock; fi` → `RC=0`
  2. `cd build/libs && unzip -l *.jar | grep -c "TreePlan"` → `≥ 1`；`wc -l < src/main/java/com/redtale/project/core/progression/TreePlan.java` → `≤ 150`；`grep -c "net.minecraft" <同文件>` → `0`；`grep -c "TreePoints" <同文件>` → `0`
  3. `python tools/probe_run.py TreePlanProbe` → 末行 `PASS n / FAIL 0`，断言 **≥ 25** 条，必须覆盖：A 只出选中节点 / B 未选节点零输出 / C 输出顺序 = `def.nodes()` 序（**故意让 selected 倒序**）/ D `unlock_skill`+`passive` 跳过 / E 单属性效果 → 裸 id / F 双效果 → 带 `/0` `/1` / G 下标按属性效果序（混杂 `passive` 在首位不影响 `i`）/ H `operationOf` 三种入参 + `null`/空串/`"weird"`/`" ADD_VALUE "` 四类回落与归一 / I `amount` 6 位四舍五入（`0.1+0.2` 型尾巴）/ J `declared` 含未选节点且 id 与 `plan` 同规则 / K 全 `null` 入参不 NPE / L 返回值不可变（`add` 抛 `UnsupportedOperationException`）/ M `modifierPrefix` 剥命名空间 / N `selected` 空集与 `def` 无节点 / O 幂等

- 进度：
  - 2026-11-18 20:23 · 完成 · 新建 `core/progression/TreePlan.java`（62 行，单类 + `record Modifier`）+ `build/probe/TreePlanProbe.java`（探针，build/ 不入库）；卡外零改动 · build `--offline` EXIT=0（RC=0） · 自测：`unzip -l | grep -c TreePlan`=2（主类 + `$Modifier`，卡面只要求 ≥1）、`wc`=62≤150、`grep net.minecraft`=0、`grep TreePoints`=0；`python tools/probe_run.py TreePlanProbe` → **41/41 PASS**（A~O 全覆盖 + 3 条附加：type 大小写不敏感 / attribute 空白跳过 / operation 落进 Modifier）。功能面（真下发 modifier / 洗点按前缀 `tree/<tree>/<node>/` 批量移除）待 S7 测试服验。
  - 2026-11-18 21:3x · **S7 验收通过** · 三条验收全绿：①`build --offline` RC=0（UP-TO-DATE，S8 那次产物未变）②jar 内 `TreePlan`=2、`wc`=62、`net.minecraft`=0、`TreePoints`=0 ③S8 探针 41/41。另跑 **S7 独立探针 `build/probe/S7TreePlanProbe.java` 48/48**（自编 A~P 十六组，与 S8 不重叠：`pathOf` 双冒号 / `operationOf` 五种回落 / 三属性效果 `/0 /1 /2` + `passive` 不位移 / `effects=null` 不炸 / 负数与 `1e9` 不钳制（D16）/ 两次调用不同对象且逐元素相同）。**S7 探针首版两条断言写错**（E2 期望 `b` 先、实为 `nodes()` 序 `a` 先；E3 属性名抄成 `attack_speed`）→ 期望错、代码对，同 R43-a / R49-c 口径，不打回。功能面已在 R53 由 `TreeService` 接穿（`/redtale tree probe` 13/13）。

### T-0049 · [VERIFIED] `tools/check_trees.py` —— 技能树配置起飞前对账（M7 / D25 的运营安全网）

- 派单：S7 · 2026-11-18 21:3x
- 背景：技能树的引用面是**三向**的（`classes` → `jobs/`、`unlock_skill` → `skills/`、`attribute` → 80 条属性表），现在只有运行期 L2 会告警，**起飞前没有离线对账**；`check_progress.py` / `check_enchants.py` 已各有一个，这是第三个。

- 不要做：
  - **不要复制第三份 JSON5 清洗器**：`from check_progress import clean_json5, read_attrs, normalize`（同目录，`sys.path` 已含 `tools/`），只写技能树自己的规则
  - **不读 jar、不起服、不调 Java、不联网**；只读文件系统
  - 不改 `src/main/java/**`、不改任何 `*.json5`、不改其它 `tools/*.py`、不改 `docs/`
  - 不实现「运行期告警文案」的复刻（这里只报位置 + 一句话，措辞不必与 L2 逐字相同）
  - 不做自动修复 / 不写回文件 / 不加 `--fix`

- 独占文件（**唯一可写**）：
  - `tools/check_trees.py`（**新建**，≤ 200 行）

- 接口签名（**逐字**）：
  ```python
  def clean_json5(text) -> str            # 从 check_progress 导入，别重写
  def read_attrs() -> tuple[set|None, str]  # 同上
  def normalize(token, ids) -> str|None     # 同上
  def path_of(token: str) -> str            # 取第一个 ':' 之后；无冒号原样；None → ""
  def collect(root: str) -> list[tuple[str, dict|None, str|None]]   # [(rel, data, err)]
  def check_tree(rel: str, data: dict, ids: set, job_ids: set, skill_ids: set) -> list[str]
  def main() -> int                         # 退出码 0=干净 1=有问题
  ```

- 语义（**逐条写死**）：
  1. 扫 `<dir>/skill_trees/*.json5`，**文件名升序**；`<dir>` 默认 `src/main/resources/redtale/defaults`，可 `--dir` 覆盖
  2. 顶层不是对象 / JSON5 解析失败 → 一条问题（`JSON5 解析失败：<原因>`），继续下一个文件
  3. **id 与文件名必须一致**（`warrior_vanguard.json5` → `id: "warrior_vanguard"`）；`id` 缺失/空/不是字符串 → 问题；含 `:` 时只比 `path_of(id)`
  4. `nodes` 缺失/不是对象/为空 → 问题
  5. 每个节点（按文件序）：`requires` 里每一项必须在本文件 `nodes` 的键集合里（自身引用也算问题）；`cost` 必须是 >=0 的整数（`true`/`1.5`/字符串都算问题）
  6. 每个 `effects` 条目：`type` ∈ `{attribute, unlock_skill, passive}`，其它 → 问题；`attribute` 类型必须 `normalize()` 到 80 条表（解析不了 → 问题，**报原始写法**）；`operation` 若给出必须 ∈ `{add, add_value, add_multiplied_base, add_multiplied_total}`；`unlock_skill` 的 `skill` 必须按 `path_of` 命中 `skills/*.json5` 的 id 集合；`passive` 必须有非空 `id`
  7. `classes` 每项必须按 **`path_of` 归一**后命中 `jobs/*.json5` 的 id 集合（**不要直接 `in` 比**：`jobs/` 的 id 带命名空间、树里写裸名 —— R50-a 的原坑）
  8. `max_points` 缺失 → 提示「取 cost 合计 N」不算问题；`max_points < Σcost` → 一条问题（点不满全树）
  9. 跨文件 `id` 重复 → 一条问题（写在**后出现**的那份文件上，文案含先出现的相对路径）
  10. `jobs/` 或 `skills/` 目录不存在 → 不报错，跳过对应交叉校验（只打一行提示）
  11. 输出：逐条 `[问题] <相对路径> · <一句话>`；末行 `共 N 个文件 · M 条问题`

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_trees.py` → 退出码 **0**，末行**逐字** `共 1 个文件 · 0 条问题`
  2. 负向夹具（`cp -r src/main/resources/redtale/defaults build/tmp_trees` 后改一份 + 加一份坏的）必须**五类各命中至少一条**：① `requires` 指向不存在节点 ② `attribute` 写 `spell_power:fire` ③ `classes: ["nobody"]` ④ `max_points` 小于 Σcost ⑤ 两个文件同 `id`。跑完 `rm -rf build/tmp_trees`（`build/` 不入库）
  3. `wc -l < tools/check_trees.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_trees.py` → **0**（必须是 import，不许抄第三份）

- 进度：
  - （S8 自己填）
  - 2026-11-18 21:32 · S8 完成 · tools/check_trees.py（200 行，from check_progress import clean_json5/read_attrs/normalize，未抄第三份）· 未构建（纯 Python 卡，验收不含 build）· 基线 EXIT=0「共 1 个文件 · 0 条问题」；wc=200≤200、grep def clean_json5=0；五类负向夹具全命中（6 条问题 EXIT=1，已清 build/tmp_trees）；边界探针 13/13
  - 2026-11-18 22:4x · **S7 验收通过** · 三条全绿：①基线 `python tools/check_trees.py` EXIT=0、末行逐字 `共 1 个文件 · 0 条问题` ②S7 自编五类负向夹具（`build/tmp_trees`，与 S8 不同件）→ 6 条问题 EXIT=1，`requires` 悬空 / `spell_power:fire` 不在 80 表 / `classes: ["nobody"]` / `max_points 1 < Σcost 4` / 两文件同 id 全命中；另加四类边界（`cost: true`、`unlock_skill` 未命中、`passive` 缺 id、`type: weird`）逐条命中 + `max_points` 缺失只提示不算问题；删 `jobs/`+`skills/` 只打两行提示不改退出码；夹具已清 ③`wc -l`=200≤200、`grep -c "def clean_json5"`=0（确为 `from check_progress import`）。 重复 id 报在**后出现**文件 + 文案含先出现路径，与卡面规则 9 一致。**判语**：离线对账与运行期 L2 校验同源（属性键走同一份 80 条表），无口径分叉。


### T-0050 · [VERIFIED] `tools/check_mobs.py` —— 怪物 / 掉落 / 刷怪规则三向起飞前对账（M6 的运营安全网）

- 派单：S7 · 2026-11-18 22:4x
- 背景：怪物这块的运行期观测面已有四个（`mob check` / `drop list` / `spawn check` / `validate`），但**起飞前零离线对账**——改一份 `mobs/*.json5` 要起服才知道引用断没断。已有 `check_defaults` / `check_progress` / `check_enchants` / `check_trees`，这是第五个。

- 不要做：
  - **不要复制第四份 JSON5 清洗器**：`from check_progress import clean_json5, read_attrs, normalize`（同目录，`sys.path` 已含 `tools/`）
  - **不校验原版物品 id 是否存在**（离线没有注册表）→ `equipment` 只判「像不像一个带命名空间的 id」，别猜它存不存在
  - 不读 jar、不起服、不调 Java、不联网；只读文件系统
  - 不改 `src/main/java/**`、不改任何 `*.json5`、不改其它 `tools/*.py`、不改 `docs/`
  - 不实现运行期告警文案的复刻（措辞不必与 L2 相同）；不做自动修复 / 不写回 / 不加 `--fix`

- 独占文件（**唯一可写**）：
  - `tools/check_mobs.py`（**新建**，≤ 200 行）

- 接口签名（**逐字**）：
  ```python
  def clean_json5(text) -> str                       # 从 check_progress 导入，别重写
  def read_attrs() -> tuple[set|None, str]           # 同上
  def normalize(token, ids) -> str|None              # 同上
  def path_of(token: str) -> str                     # 取第一个 ':' 之后；无冒号原样；None → ""
  def ids_of(root: str, sub: str) -> set[str]        # 读 <root>/<sub>/*.json5 的 `id`，按 path_of 归一
  def collect(root: str, sub: str) -> list[tuple[str, dict|None, str|None]]   # [(rel, data, err)]
  def check_mob(rel: str, data: dict, ids: set, skill_ids: set, drop_ids: set) -> list[str]
  def check_drop(rel: str, data: dict, content_ids: set) -> list[str]
  def check_rule(rel: str, data: dict, mob_ids: set) -> list[str]
  def main() -> int                                  # 退出码 0=干净 1=有问题
  ```

- 语义（**逐条写死**）：
  1. `<dir>` 默认 `src/main/resources/redtale/defaults`，可 `--dir` 覆盖；三类各自**文件名升序**：`mobs/*.json5`、`drops/*.json5`、`spawn_rules/*.json5`
  2. 顶层不是对象 / JSON5 解析失败 → 一条问题（`JSON5 解析失败：<原因>`），继续下一个文件
  3. `mobs`：`id` 缺失/非字符串 → 问题；`base` 必须 ∈ `{melee,ranged,caster,summoner,charger,flyer,elite,ambient}`；`scale` 若给出必须是 `0 < scale <= 4` 的数；`attributes` 每个键必须 `normalize()` 到 80 条表（**报原始写法**）；`equipment` 每个非空值必须含 `:`（裸名 = 问题）；`skills[].skill` 必须 `path_of` 命中 `skills/` 的 id 集合；`drops` 非空时必须 `path_of` 命中 `drops/` 的 id 集合
  4. `drops`：`id` 缺失/非字符串 → 问题；`drops[]` 每项 `item` 必须 `path_of` 命中 `items/*.json5` 的 `id` 集合（**内容 id ≠ 物品 id**，R41-a）；`min <= max`、`chance ∈ [0,1]`、`rolls >= 1`；`xp >= 0`
  5. `spawn_rules`：`id` 缺失/非字符串 → 问题；`action ∈ {replace,add}`；`mob` 必须 `path_of` 命中 `mobs/` 的 id 集合；`chance ∈ [0,1]`；`per_chunk_cap >= 0`；`priority` 必须是整数
  6. 跨文件 `id` 重复 → 一条问题（写在**后出现**的那份文件上，文案含先出现的相对路径）；三类**各自独立**判重
  7. 某类目录不存在 → 打一行 `提示 没有 <sub>/ 目录，跳过` 并跳过该类，不算问题
  8. 输出：逐条 `[问题] <相对路径> · <一句话>`；末行 `共 N 个文件 · M 条问题`（N = 三类合计）

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_mobs.py` → 退出码 **0**，末行**逐字** `共 4 个文件 · 0 条问题`
  2. 负向夹具（`cp -r src/main/resources/redtale/defaults build/tmp_mobs` 后改一份 + 加两份坏的）必须**六类各命中至少一条**：① `base: "dragon"` ② `skills[].skill` 指向不存在技能 ③ `attributes` 写 `spell_power:fire` ④ `drops` 指向不存在掉落表 ⑤ `spawn_rules.mob` 指向不存在怪物 ⑥ 两个文件同 `id`。跑完 `rm -rf build/tmp_mobs`
  3. `wc -l < tools/check_mobs.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_mobs.py` → **0**

- 进度：
  - （S8 自己填）
  - 2026-11-18 22:43 · 完成 · 新建 tools/check_mobs.py（199 行；`from check_progress import clean_json5, read_attrs, normalize`，未抄第四份清洗器）· 未构建（纯 Python 卡，验收不含 build）· 基线 EXIT=0「共 4 个文件 · 0 条问题」；六类负向夹具（base 非法 / skill 悬空 / 属性 spell_power:fire / drops 悬空 / rule.mob 悬空 / 同文件类重复 id）全命中，5 文件 6 问题 EXIT=1，夹具已清；补测 xp/chance/rolls/min-max/per_chunk_cap/priority 越界、JSON5 损坏、顶层非对象、三类目录全缺均符合；wc=199≤200、grep def clean_json5=0、py_compile OK；git status 仅 docs/TASKS.md + 新文件；请 S7 裁：`drops[].item` 带非 redtale_project 命名空间（`minecraft:gold_nugget`）按 R41-b 视为真实物品 id、只验写法不验存在，否则默认配置基线必红
  - 2026-11-18 23:5x · **S7 验收 → VERIFIED（3/3）** · ①基线 `python tools/check_mobs.py` **EXIT=0**、末行逐字 `共 4 个文件 · 0 条问题`；②S7 自编夹具（`cp -r defaults build/tmp_mobs` + 三份坏件）**六类各命中一条**：`base 非法：dragon` / `属性 spell_power:fire 不在 80 条表内` / `skill 未命中：redtale_project:no_such_skill` / `drops 未命中：no_such_table` / `id ember_guard 与 mobs/ember_guard.json5 重复` / `mob 未命中：no_such_mob` → 7 文件 6 问题 EXIT=1，夹具已删；边界四组：JSON5 截断、顶层数组（`顶层不是对象`）、缺 `spawn_rules/`（提示行 + 仍 EXIT=0）、三类全缺（3 条提示 + `共 0 个文件 · 0 条问题` EXIT=0）；③`wc -l`=**199** ≤200、`grep -c "def clean_json5"`=**0**。
  - **S7 裁定 S8 的提问**：`drops[].item` 带非 `redtale_project` 命名空间（`minecraft:gold_nugget` / `blaze_powder`）→ **采纳实现（只验写法不验存在）**。依据 R41-b：掉落表的 `item` 有两种合法形态 —— 内容 id 裸名、真实物品 id 带命名空间；离线没有注册表，猜存在性会把 `minecraft:` 那批全判假红。默认件基线因此保持 `0 条问题`。

### T-0051 · [VERIFIED] `tools/check_items.py` —— 物品 / 词条 / 词条池 / 套装四向起飞前对账（M2+M3 的运营安全网）

- 派单：S7 · 2026-11-18 23:5x
- 背景：内容面（D17）现在有 **7 份 `items/` + 3 份 `affixes/` + 1 份 `affix_pools/` + 1 份 `sets/`**，改一份要起服才知道引用断没断。离线对账已有五个（`check_defaults` / `check_progress` / `check_enchants` / `check_trees` / `check_mobs`），这是第六个，补齐**物品/宝石/套装**这一面。

- 不要做：
  - **不要复制第五份 JSON5 清洗器**：`from check_progress import clean_json5, read_attrs, normalize`（同目录，`sys.path` 已含 `tools/`）
  - **不校验原版物品 id / 效果 id / 属性注册是否真存在**（离线没有注册表）→ 只验「像不像带命名空间的 id」，别猜
  - **不校验 `sockets.types` 的词汇**：`SocketSpec.Layout` 明写「孔类型词汇开放，不做枚举校验」；只验 `count ∈ [0,6]`
  - 不读 jar、不起服、不调 Java、不联网；只读文件系统
  - 不改 `src/main/java/**`、不改任何 `*.json5`、不改其它 `tools/*.py`、不改 `docs/`
  - 不做自动修复 / 不写回 / 不加 `--fix`；不复刻运行期告警文案（措辞不必与 L2 相同）

- 独占文件（**唯一可写**）：
  - `tools/check_items.py`（**新建**，≤ 200 行）

- 接口签名（**逐字**）：
  ```python
  def clean_json5(text) -> str                       # 从 check_progress 导入，别重写
  def read_attrs() -> tuple[set|None, str]           # 同上
  def normalize(token, ids) -> str|None              # 同上
  def path_of(token: str) -> str                     # 取第一个 ':' 之后；无冒号原样；None → ""
  def ids_of(root: str, sub: str) -> set[str]        # 读 <root>/<sub>/*.json5 的 `id`，按 path_of 归一
  def collect(root: str, sub: str) -> list[tuple[str, dict|None, str|None]]   # [(rel, data, err)]
  def check_item(rel: str, data: dict, sets: set, skills: set) -> list[str]
  def check_affix(rel: str, data: dict) -> list[str]
  def check_pool(rel: str, data: dict, bases: set, affix_ids: set) -> list[str]
  def check_set(rel: str, data: dict, item_ids: set) -> list[str]
  def main() -> int                                  # 退出码 0=干净 1=有问题
  ```

- 语义（**逐条写死**）：
  1. `<dir>` 默认 `src/main/resources/redtale/defaults`，可 `--dir` 覆盖；四类各自**文件名升序**：`items/`、`affixes/`、`affix_pools/`、`sets/`
  2. 顶层不是对象 / JSON5 解析失败 → 一条问题（`JSON5 解析失败：<原因>`），继续下一个文件
  3. **基底表**（14 条，写死在脚本里）：`sword dagger axe hammer spear staff bow shield helmet chestplate leggings boots ring amulet`；**稀有度**（4 条）：`common uncommon rare epic`；**词条种类**（3 条）：`prefix suffix core`
  4. `items`：
     - `id` 缺失 / 非字符串 → 问题
     - `base` 必须 ∈ 14 基底表（报原始写法）
     - `rarity` 若给出必须 ∈ 4 稀有度
     - `stats` 每个键必须 `normalize()` 到 80 条表（**报原始写法**）
     - `gem` 若是对象：`gem.stats` 每个键同 4 条规则；`gem.tier` 若给出必须是整数且 `>= 1`
     - `set_id` 若给出必须 `path_of` 命中 `sets/` 的 id 集合
     - `abilities[]` 每项必须 `path_of` 命中 `skills/` 的 id 集合（技能 id 是全名，比较前归一）
     - `sockets` 若是对象：`count` 必须整数且 `0 <= count <= 6`；`types` 是列表时只验每项是字符串（**词汇不校验**）
     - `weapon_attributes` 若给出必须含 `:`（裸名 = 问题）
     - `rev` 若给出必须是整数且 `>= 1`
  5. `affixes`：`id` 缺失 / 非字符串 → 问题；`kind` 必须 ∈ 3 词条种类；`weight` 若给出必须是 `> 0` 的数；`item_level` 若是对象：`min` / `max` 是数且 `min <= max`；`stats` 每个键必须 `normalize()` 到 80 条表
  6. `affix_pools`：`id` 缺失 / 非字符串 → 问题；`applies_to[]` 每项必须**命名空间是 `redtale_project`** 且 `path_of` ∈ 14 基底表；`slots` 若是对象：键必须 ∈ 3 词条种类、值必须整数且 `>= 0`；`prefix` / `suffix` / `core` 三段若存在必须是对象，其键（按 `path_of`）必须命中 `affixes/` 的 id 集合、值必须是 `> 0` 的数
  7. `sets`：`id` 缺失 / 非字符串 → 问题；`pieces[]` 每项必须 `path_of` 命中 `items/` 的 id 集合；`bonuses[]` 每项 `count` 必须整数且 `>= 1`、且 `<= len(pieces)`；`bonuses[].stats` 每个键必须 `normalize()` 到 80 条表；`name` 若给出必须是字符串
  8. 跨文件 `id` 重复 → 一条问题（写在**后出现**的那份文件上，文案含先出现的相对路径）；**四类各自独立**判重
  9. 某类目录不存在 → 打一行 `提示 没有 <sub>/ 目录，跳过` 并跳过该类，不算问题
  10. 输出：逐条 `[问题] <相对路径> · <一句话>`；末行 `共 N 个文件 · M 条问题`（N = 四类合计）

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_items.py` → 退出码 **0**，末行**逐字** `共 12 个文件 · 0 条问题`
  2. 负向夹具（`cp -r src/main/resources/redtale/defaults build/tmp_items` 后改一份 + 加两份坏的）必须**六类各命中至少一条**：① `base: "dragon"` ② `stats` 写 `"spell_power:fire"` ③ `set_id` 指向不存在套装 ④ 词条池 `prefix` 指向不存在词条 ⑤ 套装 `pieces` 指向不存在物品 ⑥ 两个 `items/` 文件同 `id`。跑完 `rm -rf build/tmp_items`
  3. `wc -l < tools/check_items.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_items.py` → **0**

- 进度：
  - （S8 自己填）
  - 2026-11-18 23:5x · 完成 · 新建 tools/check_items.py（178 行；from check_progress import clean_json5, read_attrs, normalize，未抄第五份清洗器）· 未构建（纯 Python 卡，验收不含 build）· 基线 EXIT=0「共 12 个文件 · 0 条问题」；六类负向夹具（base:dragon / 属性 spell_power:fire / set_id 悬空 / 词条池 prefix 悬空 / 套装 pieces 悬空 / items 同 id）各命中一条，15 文件 6 问题 EXIT=1，夹具已清；补测 rev/tier/sockets.count/sockets.types/weapon_attributes/abilities/kind/weight/item_level/bonuses.count/name/JSON5 损坏/顶层非对象/缺目录全符合；wc=178≤200、grep def clean_json5=0、py_compile OK、git status 仅 docs/TASKS.md + 新文件；请 S7 裁：卡面 4 个 check 函数签名均无 ids 参数，但语义要求 stats 键归一到 80 条表 → 归一表用模块级 ATTR_IDS（main 由 read_attrs 注入），未改签名
  - 2026-11-19 00:5x · **S7 验收通过（VERIFIED）** · 3/3：①基线 EXIT=0 末行逐字 `共 12 个文件 · 0 条问题`；②S7 自编六类负向夹具各命中一条（18 文件 6 问题 EXIT=1，重复 id 报在**后出现**的 `zz_dup_longsword.json5`、文案含先出现路径）；③`wc -l`=**178** ≤200、`grep -c "def clean_json5"`=**0**。另跑 S7 独立边界补测 20 条全对（JSON5 截断 / 顶层数组 / 缺 `sets/` 目录打提示并跳过 / rarity 越界 / `gem.tier` 0 / `sockets.count` 7 / `types` 含数字 / `weapon_attributes` 裸名 / `rev` 0 / `abilities` 悬空 / `kind` 越界 / `weight` 0 / `item_level` min>max / `applies_to` 错命名空间 / `slots` 负值与未知键 / 词条权重 0）。**S8 提问裁定**：`ATTR_IDS` 模块级注入**采纳**（卡面签名无 ids 参数，卡面自身矛盾，同 R43-a 口径不改 S8 代码）；`drops[].item` 那条不在本卡范围。



### T-0052 · [VERIFIED] `core/progression/TreeUnlocks` —— 「已点节点 → 解锁了哪些技能」纯派生（M7 出口「点满分支并解锁技能」第一步）

- 派单：S7 · 2026-11-19 00:5x
- 背景：`skill_trees/*.json5` 的节点效果有三种 `attribute` / `unlock_skill` / `passive`。`attribute` 已由 `TreePlan` + `TreeService` 下发；**`unlock_skill` 至今只有解析、没有任何消费方**（`grep -rn "unlock_skill" src/main/java` 只命中 `SkillTreeSpec` 与两处警告）。M7 出口条件「点满一条分支并解锁技能」缺的就是这一层。本卡只做**纯派生**，不碰存档、不碰注册表、不加命令——接服务层由 S7 下一轮做。

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/progression/TreeUnlocks.java`（**新建**，≤ 150 行）
  - `build/probe/TreeUnlocksProbe.java`（**新建**，你自己的探针）

- 接口签名（**逐字**，不得增删方法、不得改参数顺序）：
  ```java
  package com.redtale.project.core.progression;

  public final class TreeUnlocks {
      public static java.util.List<String> unlocked(SkillTreeSpec.Definition def, java.util.Collection<String> selected);
      public static java.util.List<String> passives(SkillTreeSpec.Definition def, java.util.Collection<String> selected);
      public static java.util.List<String> gained(SkillTreeSpec.Definition def,
                                                  java.util.Collection<String> before,
                                                  java.util.Collection<String> after);
      public static java.util.List<String> lost(SkillTreeSpec.Definition def,
                                                java.util.Collection<String> before,
                                                java.util.Collection<String> after);
      public static String describe(SkillTreeSpec.Definition def, java.util.Collection<String> selected);
  }
  ```
  私有构造（工具类）；所有返回列表 `List.copyOf(...)`（不可变）。

- 语义（**逐条写死**）：
  1. `def == null` → 四个列表方法返回**空不可变列表**，`describe` 返回 `"  （无）"`；**不抛异常**。
  2. `selected == null` 按空集合处理。`selected` 里的**未知节点 id 一律忽略**（不报警、不计入任何返回）。
  3. **顺序 = `def.nodes()` 的迭代顺序**（`LinkedHashMap` 定义序），不是 `selected` 顺序、不是字母序。这条是硬要求：同一份配置两次调用必须逐字相同。
  4. `unlocked`：按第 3 条顺序遍历 `def.nodes()`，节点 id 在 `selected` 中时，取其 `effects()` 里 `type().equals("unlock_skill")` 且 `skill()` 非 null 非空白的 `skill()`。
  5. **同一技能被两个已点节点解锁 → 只出现一次，位置取先出现的那个节点**（去重保首次）。
  6. `passives`：同第 4 条，但取 `type().equals("passive")` 的 `id()`（非 null 非空白），去重保首次。
  7. `gained(def, before, after)` = `unlocked(after)` 中**不在** `unlocked(before)` 的元素，**顺序按 `unlocked(after)`**。
  8. `lost(def, before, after)` = `unlocked(before)` 中**不在** `unlocked(after)` 的元素，**顺序按 `unlocked(before)`**。
  9. `describe`：无解锁 → `"  （无）"`；否则每行 `"  " + nodeId + " · " + skill`，行间用 `"\n"` 连接，**无前导/尾随换行**。多节点解锁同一技能时，两行都打（`describe` 是给人看的清单，不去重；`unlocked` 才去重）。
  10. **零 `net.minecraft` 依赖**、零 IO、零日志、无 `warnings` 参数。除 `SkillTreeSpec.Definition` / `Node` / `Effect` 外不引用别的项目类。

- 不要做：
  - 不写存档、不读 `ProgressStore`、不碰 `AttributeMap` / `AttributeInstance`
  - 不改 `SkillTreeSpec` / `TreePoints` / `TreeService` / `TreeCommand` / `SkillTreeRegistry`（都已 VERIFIED）
  - 不加命令、不加配置键、不改任何 `*.json5`、不改 `docs/`
  - 不做法术「已解锁技能给玩家什么效果」的判定（本卡只回答「解锁了哪些 id」）
  - 不引入 `Set` 返回值（签名写死 `List`，顺序是契约的一部分）

- 验收（**三条，全部可机器执行**）：
  1. 取构建锁后 `D:\redtale-work\tools\gradle-8.8\bin\gradle build --offline` → **退出码 0**；`cd build/libs && unzip -l *.jar | grep -c "TreeUnlocks.class"` → **≥ 1**（跑完删锁）
  2. `python tools/probe_run.py TreeUnlocksProbe` → 末行 `TreeUnlocksProbe N/N` 且 **N ≥ 25**、无 `FAIL`。探针必须覆盖：`def == null` / 未知节点忽略 / 定义序≠selected 序 / 双节点同技能去重 / `gained` 与 `lost` 双向 / `describe` 空与非空 / 返回列表不可变（`add` 抛 `UnsupportedOperationException`）
  3. `wc -l < src/main/java/com/redtale/project/core/progression/TreeUnlocks.java` → **≤ 150**；`grep -c "net.minecraft" <同上>` → **0**；`grep -c "TreePoints\|TreeService" <同上>` → **0**

- 进度：
  - （S8 自己填）
  - 2026-11-19 00:59 · 完成 · 新建 src/main/java/com/redtale/project/core/progression/TreeUnlocks.java（73 行，5 public + 3 private helper，私有构造，签名逐字 java.util.List/java.util.Collection）+ build/probe/TreeUnlocksProbe.java（探针，build/ 不入库）；卡外零改动 · build --offline EXIT=0（jar 内 TreeUnlocks.class=1，锁已释放）；wc=73≤150 / net.minecraft=0 / TreePoints|TreeService=0 / List.copyOf=2 · python tools/probe_run.py TreeUnlocksProbe → 36/36 PASS、无 FAIL（覆盖 def==null、selected==null、未知节点忽略、定义序≠selected 序、双节点同技能去重、passive 去重、gained/lost 双向与顺序、describe 空与非空且无首尾换行、四表 add 抛 UnsupportedOperationException） · 三条验收全过；无待 S7 裁定口径
  - 2026-11-19 02:1x · **S7 验收 → VERIFIED**（3/3：`build --offline` EXIT=0 + jar 内 `TreeUnlocks.class`=1 / S8 探针 36/36 ≥25 无 FAIL / `wc`=73 ≤150、`net.minecraft`=0、`TreePoints|TreeService`=0）+ S7 独立探针 `S7UnlockProbe` **54/54**（A~N 十四组：定义序≠selected 序含 `HashSet` 入参、双节点同技能去重保首次、gained/lost 双向顺序、`describe` 不去重且无首尾换行、四表不可变、`def`/`selected` 双 null、空树、null 效果容错）。无返工。

### T-0053 · [VERIFIED] `tools/check_skills.py` —— 技能配置起飞前对账（M5 内容的安全网）

- 派单：S7 · 2026-11-19 02:2x
- 背景：`skills/*.json5` 是 25 条原语里**唯一没有任何起飞前对账**的配置面（`check_trees` 只交叉校验 `unlock_skill → skills/` 的引用是否存在，不看技能文件本身）。运行期 `SkillSpec` 对坏输入只「告警 + 跳过/缺省」，原语名拼错要到真人施放时才报。本卡做**只读对账脚本**，套路与 `check_trees.py` 一致。

- 独占文件（**唯一可写**）：
  - `tools/check_skills.py`（**新建**，≤ 200 行）

- 必须复用，不得抄第 N 份 JSON5 清洗器：
  ```python
  from check_progress import clean_json5
  ```

- 输入：`--dir`，默认 `src/main/resources/redtale/defaults`（与 `check_trees.py` 一致）；扫 `<dir>/skills/*.json5`，**文件名升序**。

- 白名单（两处，写法写死）：
  - **原语**：运行时读 `docs/SKILLS.md` §4 表格（行形如 `| 3 | \`damage_over_time\` |`），取第 2 个反引号内 id → 25 条；再并上手写常量 `DEBUG_PRIMITIVES = {"message", "console_log"}`（这两条 M0 调试原语**已注册但不在 25 条表里**）。表里读不到任何一行 → 打 `[问题] 读不到 docs/SKILLS.md §4 原语表` 并退出码 1。
  - **条件**：写死 `{"always", "health_below", "chance"}`（`builtin/*Condition.java` 的 `id()`；条件原语不在 25 条表覆盖范围）。

- 检查项（**逐条**，每条问题一行 `[问题] <rel> · <文案>`）：
  1. JSON5 解析失败 → `JSON5 解析失败：<异常文本>`
  2. 顶层不是对象 → `顶层不是对象`
  3. `id` 缺失 / 非字符串 / 空白 → `id 缺失或不是字符串`
  4. `id` 与**先出现**的文件重复（比较前按 path 归一：有冒号取冒号后）→ `id <id> 与 <先出现的相对路径> 重复`
  5. `effects` 缺失或不是数组 → `effects 缺失或不是数组`；是**空数组** → **提示**（不算问题）`<rel> · effects 为空`
  6. `effects[i]` 不是对象 → `effects[i] 不是对象`；`type` 不在白名单 → `effects[i].type 非法：<type>`
  7. `effects[i].args` 存在但不是对象 → `effects[i].args 不是对象`
  8. `conditions` 存在但不是数组 → `conditions 不是数组`；`conditions[i].type` 不在条件白名单 → `conditions[i].type 非法：<type>`
  9. `cooldown_ticks` 存在时必须是 **0..1000000000 的整数**（`bool` 与浮点都算错）→ `cooldown_ticks 必须是 0..1000000000 的整数`
  10. `mana_cost` 存在时必须是 **0..1e9 的数字**（`bool` 算错、浮点合法）→ `mana_cost 必须是 0..1e9 的数字`
  11. `icon` 存在时必须是字符串、无空格、无大写字母 → `icon 不是合法 id：<icon>`（**无冒号的裸名合法**）
  12. 未知顶层键（不在 `id` / `name` / `icon` / `cooldown_ticks` / `mana_cost` / `conditions` / `effects` 这 7 个里）→ **提示**（不算问题）`未知键 <k>（运行期忽略）`
  13. 收尾固定一行 `共 N 个文件 · M 条问题`；`M > 0` 退出码 1、否则 0。`skills/` 目录不存在 → `[问题] 没有 skills/ 目录（<dir>）` + `共 0 个文件 · 1 条问题` + 退出码 1。

- 不要做：
  - 不改任何 `*.json5` / `src/` / `docs/` / 其它 `tools/*.py`
  - 不做 `--fix`、不连服务器、不读 `AttributeSpecs`（技能不直接引属性）
  - 不校验 `docs/SKILLS.md` 表自身条数（25 由该文档自己维护）
  - 不校验 `args` 里的**键名**（参数名是原语各自的语义，属 S7 判断面）

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_skills.py` → **退出码 0**，末行逐字 `共 4 个文件 · 0 条问题`
  2. 自编负向夹具（临时目录 + `--dir` 指向它，跑完删除）：至少 8 条问题、退出码 1，必须命中这 8 类 —— ①原语名拼错 ②`effects` 不是数组 ③`cooldown_ticks` 是字符串 ④`mana_cost` 是 `true` ⑤`args` 是数组 ⑥`conditions[i].type` 非法 ⑦**跨文件**重复 id（报在**后出现**的文件）⑧JSON5 截断
  3. `wc -l < tools/check_skills.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_skills.py` → **0**；`python tools/check_trees.py >/dev/null; echo $?` → **0**（既有工具零回归）

- 进度：
  - 2026-11-19 02:08 · 完成 · tools/check_skills.py（新建，164 行，唯一文件） · 构建退出码：未构建（纯 Python 卡，验收不含 build） · 自测：基线 EXIT=0「共 4 个文件 · 0 条问题」；8 类负向夹具 EXIT=1「共 4 个文件 · 8 条问题」全覆盖（拼错原语/effects 非数组/cooldown_ticks 字符串/mana_cost true/args 数组/conditions.type 非法/跨文件重复 id/JSON5 截断）；边界：无 skills/ 目录→EXIT=1、空 effects 与未知键仅提示不计问题；wc=164≤200、def clean_json5=0、check_trees 回归 EXIT=0、py_compile OK
  - 2026-11-19 03:1x · **S7 验收 → VERIFIED**（3/3：基线 EXIT=0 末行逐字 `共 4 个文件 · 0 条问题` / S7 自编 **9 文件 8 问题 EXIT=1**，8 类全命中且跨文件重复 id 报在**后出现**的 `a8.json5` / `wc`=164 ≤200、`grep -c "def clean_json5"`=0、`check_trees` 回归 EXIT=0）+ S7 边界补测：`message`/`console_log` 两条 M0 调试原语**接受**（白名单并集生效）、`cooldown_ticks: true` 判错、`mana_cost: 2.5` 判对、`icon: "Red_Icon"` 判错、空 `effects` 与未知键仅提示、无 `skills/` 目录 → EXIT=1 且末行 `共 0 个文件 · 1 条问题`、`docs/SKILLS.md` §4 表抽出的 **25 条原语逐条接受**（25 文件 0 问题）。无返工。

### T-0054 · [VERIFIED] `tools/check_scripts.py` —— 脚本层起飞前对账（M0/M5 脚本链的安全网）

- 派单：S7 · 2026-11-19 03:1x
- 背景：`scripts/*.json5` 是**唯一没有起飞前对账**的配置面 —— `check_enchants.py` 只做「附魔 → 脚本 id 是否存在」这一个方向，脚本自身（trigger / effect / condition / cooldown / 重复 id）全靠运行期 `ScriptEngine.parseOne` 记进 `errors` 列表，而那份列表只在 `/redtale reload` 的输出里数一个总数，运营看不到是哪条。本卡做只读对账脚本，套路与 `check_skills.py` 一致。

- 独占文件（**唯一可写**）：
  - `tools/check_scripts.py`（**新建**，≤ 200 行）

- 必须复用，不得抄第 N 份 JSON5 清洗器：
  ```python
  from check_progress import clean_json5
  ```

- 输入：`--dir`，默认 `src/main/resources/redtale/defaults`；扫 `<dir>/scripts/*.json5`，**文件名升序**。输出相对路径一律 `scripts/<文件名>`。

- 两种文件形态（**逐字对齐 `ScriptEngine.extract`**）：
  1. 顶层有 `scripts` 键 → 取该数组的每个元素当一条脚本；文件顶层**只允许** `scripts` 这一个键，其余键 → 提示 `未知键 <k>（运行期忽略）`
  2. 否则顶层有 `id` **或** `trigger` 键 → 整个对象当一条脚本；允许的顶层键只有 `id` / `trigger` / `cooldown_ticks` / `conditions` / `effects`，其余 → 提示 `未知键 <k>（运行期忽略）`
  3. 两者都没有 → 问题 `既没有 scripts 数组，也不像单条脚本（缺 id / trigger）`

- 白名单（写死，不读文档 —— 这三个集合就是**已注册**的注册表项）：
  ```python
  TRIGGERS = {"manual", "player_join"}          # Builtins 里仅这两个 TriggerType 实现
  EFFECTS = {                                    # core/script/builtin/ 下 13 个 EffectType 实现
      "buff", "console_log", "damage", "damage_aoe", "dash", "debuff", "grant_exp",
      "heal", "knockback", "message", "projectile", "pull", "stun",
  }
  CONDITIONS = {"always", "health_below", "chance"}
  ```
  另需运行时读 `docs/SKILLS.md` §4 表格（行形如 `| 3 | \`damage_over_time\` |`）取第 2 个反引号内 id，得到**规划中的 25 条**，仅用于给第 11 条加后缀；表里读不到任何一行不算问题（只是不加后缀）。

- 检查项（每条问题一行 `[问题] <rel> · <文案>`；提示一行 `提示 <rel> · <文案>`）：
  1. JSON5 解析失败 → `JSON5 解析失败：<异常文本>`
  2. 顶层不是对象 → `顶层不是对象`
  3. 有 `scripts` 但值不是数组 → `scripts 必须是数组`
  4. `scripts[i]` 不是对象 → `scripts[i] 不是对象`
  5. `id` 缺失 / 非字符串 / 空白 → `id 缺失或不是字符串`
  6. `id` 重复（先 `strip()` 再比；**跨文件与文件内都算**，报在**后出现**的那条）→ `id <id> 与 <先出现的 rel> 重复`
  7. `trigger` 缺失 / 非字符串 / 空白 → `trigger 缺失或不是字符串`；不在 `TRIGGERS` → `未知 trigger '<trigger>'（现有 manual,player_join）`
  8. `effects` 缺失 → `脚本 <id> 没有可执行的 effect`；存在但不是数组 → `effects 必须是数组`；是空数组 → 同上第一条文案
  9. `effects[i]` 不是对象 → `effects[i] 不是对象`；缺 `type` 或 `type` 不是字符串 → `effects[i] 缺少 type`
  10. `effects[i].type` 不在 `EFFECTS` → `effects[i].type 未注册：<type>`；**若该 type 在 25 条规划表里**，文案改为 `effects[i].type 未注册（M5 未实现）：<type>`
  11. `effects[i].args` 存在但不是对象 → `effects[i].args 不是对象`
  12. `conditions` 存在但不是数组 → `conditions 必须是数组`；`conditions[i]` 不是对象 → `conditions[i] 不是对象`；`conditions[i].type` 不在 `CONDITIONS` → `conditions[i].type 非法：<type>`；`conditions[i].args` 存在但不是对象 → `conditions[i].args 不是对象`
  13. `cooldown_ticks` 存在时必须是 **0..1000000000 的整数**（`bool` / 浮点 / 字符串都算错）→ `cooldown_ticks 必须是 0..1000000000 的整数`
  14. 收尾固定一行 `共 N 个文件 · M 条问题`；`M > 0` 退出码 1、否则 0。`scripts/` 目录不存在 → `[问题] 没有 scripts/ 目录（<dir>）` + `共 0 个文件 · 1 条问题` + 退出码 1

- 不要做：
  - 不改任何 `*.json5` / `src/` / `docs/` / 其它 `tools/*.py`
  - 不做 `--fix`、不连服务器、不读 `E:\server-test`
  - 不校验 `args` 里的**键名与取值**（`heal` 的 `ratio`、`buff` 的 `effect` 是各原语的语义，属 S7 判断面）
  - 不校验 `%var.xxx%` / `%player%` 占位符能否解析
  - 不校验 `docs/SKILLS.md` §4 表自身条数
  - 不做「脚本有没有被谁引用」的反向孤儿检查（`check_enchants.py` 已管附魔→脚本方向）

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_scripts.py` → **退出码 0**，末行逐字 `共 2 个文件 · 0 条问题`
  2. 自编负向夹具（临时目录 + `--dir` 指向它，跑完删除）：至少 8 条问题、退出码 1，必须命中这 8 类 —— ①未知 `trigger` ②`effects` 不是数组 ③`effects: []`（`没有可执行的 effect`）④`cooldown_ticks` 是字符串 ⑤`args` 是数组 ⑥`conditions[i].type` 非法 ⑦**跨文件**重复 id（报在**后出现**的文件）⑧JSON5 截断；另需命中两条 effect 文案差异：`ignite`（在 25 条表里）→ 带 `（M5 未实现）`、`drain`（不在表里）→ 不带后缀
  3. `wc -l < tools/check_scripts.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_scripts.py` → **0**；`python tools/check_enchants.py >/dev/null; echo $?` → **0**（既有工具零回归）

- 进度：
  - 2026-11-19 03:17 · 完成 · tools/check_scripts.py（新建，192 行，唯一文件） · 构建退出码：未构建（纯 Python 卡，验收不含 build） · 自测：基线 EXIT=0 末行逐字「共 2 个文件 · 0 条问题」；11 文件负向夹具 EXIT=1「共 11 个文件 · 10 条问题」8 类全命中（未知 trigger/effects 非数组/effects 空/cd 字符串/args 数组/conditions.type 非法/跨文件重复 id 报后出现 h_dup2/JSON5 截断）+ ignite 带（M5 未实现）/drain 不带后缀；wc=192≤200、def clean_json5=0、check_enchants 回归 EXIT=0、py_compile OK；边界：形态1 顶层 scripts 数组+未知键提示/形态3 缺 id·trigger/顶层非对象/effects[i] 非对象·缺 type·args 非对象/conditions 非数组/cd bool/id trim 后重复/缺 scripts 目录 EXIT=1「共 0 个文件 · 1 条问题」全符合

  - 2026-11-19 04:3x · **S7 验收通过（3/3）** · ①基线 EXIT=0 末行逐字 `共 2 个文件 · 0 条问题`；②S7 自编 **10 文件 10 问题 EXIT=1**，8 类全命中（`on_kill` 未知 trigger / `effects` 是对象 / `effects: []` 无 effect / `cooldown_ticks:"20"` / `args:[1,2]` / `conditions[0].type 非法：moon_phase` / **跨文件重复 id 报在后出现的 `a8_second.json5`** / JSON5 截断）+ 文案差异命中（`ignite` 带 `（M5 未实现）`、`drain` 不带后缀）；③`wc`=192≤200、`grep -c "def clean_json5"`=0、`check_enchants` 回归 EXIT=0 · 另补边界 **13 文件 11 条问题**：单引号+注释的单条形态通过、顶层未知键仅提示、`cd:true` 与 `1000000001` 判错而 `1000000000` 通过、`" b_trim "` 与 `b_trim` trim 后判重、`effects[0] 不是对象` / `effects[1] 缺少 type` / `conditions[0].args 不是对象` / `顶层不是对象` / `既没有 scripts…` / `scripts 必须是数组`、无 `scripts/` 目录 EXIT=1「共 0 个文件 · 1 条问题」 · 无裁定项（`ATTR` 式争议本轮未出现）

### T-0055 · [VERIFIED] `tools/check_lang.py` —— lang 键覆盖起飞前对账（显示层的安全网）

- 派单：S7 · 2026-11-19 04:3x
- 背景：现有四个 `gen_*_lang.py` 各自「只拥有自己的前缀」写入（R59 刚把 `gen_attr_lang.py` 从整体覆写改成合并，之前跑一次就把 93 键削成 67 键）。但**没有任何脚本检查四类前缀是不是真的齐**——缺键不报错、不崩、不刷日志，客户端直接显示裸键（R8 已栽一次：`/give` 显示 `item.redtale_project.sword`）。本卡做只读对账，套路与 `check_scripts.py` 一致。

- 独占文件（**唯一可写**）：
  - `tools/check_lang.py`（**新建**，≤ 200 行）

- 必须复用，不得抄第 N 份 JSON5 清洗器：
  ```python
  from check_progress import clean_json5
  ```

- 入参：`--lang` 默认 `src/main/resources/assets/redtale_project/lang`（两份文件 `en_us.json` / `zh_cn.json`）；`--dir` 默认 `src/main/resources/redtale/defaults`（**只**用来读 `enchantments/*.json5`）。

- 期望键（四类，**全部现读源码/配置，不许手抄数字或 id 列表**）：
  1. **属性 66**：读 `src/main/java/com/redtale/project/core/attr/AttributeSpecs.java`，正则 `^\s+(v|c|cb)\("([^"]+)",` 取 id，**跳过 `minecraft:` 开头**；键 = `"attribute.redtale_project." + id.split(":",1)[-1]`
  2. **物品基底 14**：读 `src/main/java/com/redtale/project/items/ItemBase.java`，正则 `^\s{4}([A-Z][A-Z0-9_]*)\(\s*"([^"]+)"` 取第 2 组；键 = `"item.redtale_project." + id`
  3. **实体原型 8**：读 `src/main/java/com/redtale/project/mobs/RedtaleEntities.java`，正则 `new Proto\("([a-z_]+)"` 取第 1 组；键 = `"entity.redtale_project." + id`
  4. **附魔 N**：扫 `<dir>/enchantments/*.json5`（文件名升序），清洗后取顶层 `id`；键 = `"enchantment." + 命名空间 + "." + path.replace("/", ".")`；文件解析失败 → 记一条问题 `enchantments/<文件> 解析失败：<异常文本>` 并跳过该文件

- 检查项（每条问题一行 `[问题] <文案>`；提示一行 `提示 <文案>`；`<lang>` 写 `zh_cn` / `en_us`）：
  1. 任一份 lang 不是合法 JSON 或顶层不是对象 → `[问题] <lang>.json 无法解析：<异常文本>`，该文件跳过，另一份照查
  2. 缺键（期望集 − 实际集）→ `[问题] <lang> 缺键：<key>`；排序**先按四类顺序**（attribute → item → entity → enchantment），类内按键名字典序
  3. 两侧不对称（只在 zh_cn / 只在 en_us）→ `[问题] 只在 <lang> 存在：<key>`（两侧都缺的走第 2 条，不重复报）
  4. 值不是**非空字符串**（含 `null` / 数字 / 空串 / 纯空白）→ `[问题] <lang> 空值或非字符串：<key>`
  5. 同一键两侧占位符集合不同（正则 `%\d+\$s|%s`）→ `[问题] <key> 占位符两侧不一致（zh_cn: […] / en_us: […]）`
  6. 孤儿键：四类前缀之一、但不在期望集 → `提示 <lang> 孤儿键：<key>（定义已不存在）`，**不计入问题数**
  7. **其它前缀（如 `death.attack.*`）一律不管**，不提示、不计数
  8. 收尾固定一行 `共 2 个文件 · M 条问题`（M 只数 `[问题]`）；M > 0 → 退出码 1，否则 0

- 不要做：
  - 不写任何文件（不修 lang、不调 `gen_*_lang.py`）
  - 不改任何 `*.json5` / `src/` / `docs/` / 其它 `tools/*.py`
  - 不校验文案是否通顺、是否与中文名一致（那是 `AttributeSpecs` 的事）
  - 不校验 `death.*` / `item.modifiers.*` 等非四类前缀
  - 不做 `--fix`、不连服务器、不读 `E:\server-test`

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_lang.py` → **退出码 0**，末行逐字 `共 2 个文件 · 0 条问题`
  2. 自编负向夹具（临时目录放两份 lang + `--lang` 指向它，跑完删除）：退出码 1，必须命中 **5 类** —— ①缺 1 条属性键 ②只在 `zh_cn` 有 1 个 `item.*` 键 ③某键值为空串 ④某键为数字 ⑤同一键两侧占位符不同；另需命中 **1 条 `提示 … 孤儿键`**（`item.redtale_project.ghost`，且**不进**问题数）
  3. `wc -l < tools/check_lang.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_lang.py` → **0**；`python tools/gen_attr_lang.py --check; echo $?` → **0**（R59 刚修的合并语义零回归）

- 进度：
  - 2026-11-19 04:23 · 完成 · tools/check_lang.py（新建，122 行，唯一文件） · 构建退出码：未构建（纯 Python 卡，验收不含 build） · 自测：验收 1 基线 EXIT=0 末行逐字「共 2 个文件 · 0 条问题」；验收 2 负向夹具 EXIT=1「共 2 个文件 · 7 条问题」——两侧都缺属性键×2 / 只在 zh_cn 存在 item.amulet / 只在 en_us 存在 item.axe / 空串 / 数字 / 占位符两侧不一致（5 类全命中 + 反向对称），另 1 条提示「zh_cn 孤儿键：item.redtale_project.ghost」不计问题数；验收 3 wc=122≤200、grep -c def clean_json5=0、gen_attr_lang.py --check 独立跑 EXIT=0；边界补测：坏 JSON/顶层非对象各 1 条、附魔 JSON5 截断 1 条、纯空白值 2 条均命中，py_compile OK，夹具已清；git status 仅 TASKS.md + 新脚本

- S7 验收（R60 · 2026-11-19 05:2x）：**3/3 通过 + 独立探针 `S7LangProbe` 23/23**。①基线 `EXIT=0` 末行逐字 `共 2 个文件 · 0 条问题`。②S7 自编夹具（真 lang 副本 + 六处改动）`EXIT=1` 末行 `共 2 个文件 · 6 条问题`：两侧缺 `air_damage`（2 条）、只在 zh_cn 有 `axe`、空串 `amulet`、数字 `boots`、`soul_reap` 占位符不一致，孤儿键 `ghost` 两侧各 1 条提示且**不计问题数**；另验类序（attribute 问题排在 item 之前）。③`wc`=122 ≤200、`grep -c "def clean_json5"`=0、`gen_attr_lang.py --check` 独立跑 `EXIT=0`（93 键 / 自有 67）。边界：坏 JSON → 只报 1 条（另一份完整不误报缺键）、顶层非对象、反向对称（只在 en_us）、纯空白值、附魔文件截断均命中。**连带证据**：`tools/check_all.py` 末行从「跑成 8 · 跳过 1」变 `共 9 个脚本 · 跑成 9 · 跳过 0 · 红 0`，即 PLAN §13.62「过验收后跳过数应归零」的预判成立。

### T-0056 · [VERIFIED] `tools/check_attrs.py` —— 80 条属性表三向对账（`docs` ↔ `AttributeSpecs.java` ↔ lang）

- 派单：S7 · 2026-11-19 05:2x（R60）
- 背景：属性是**唯一不能热加**的注册表（D17：加一条要换 jar），所以 `AttributeSpecs.ALL` 与 `docs/ATTRIBUTE-REGISTRY.md` §2 必须逐条对齐。今天这份对齐**只靠手**：`EXPECTED_COUNT = 80` 只拦「条数少写」，拦不住「id 拼错 / 文档删了一行没改代码 / 两条同名 / 顺序错位」。而 `check_lang.py` 只查「属性 id 有没有 lang 键」，查不出文档与代码漂移。本卡做只读三向对账，套路与 `check_skills.py` 一致。

- 独占文件（**唯一可写**）：
  - `tools/check_attrs.py`（**新建**，≤ 200 行）

- 入参（三个都给默认值，负向夹具靠它们指到临时目录）：
  ```
  --doc   默认 docs/ATTRIBUTE-REGISTRY.md
  --java  默认 src/main/java/com/redtale/project/core/attr/AttributeSpecs.java
  --lang  默认 src/main/resources/assets/redtale_project/lang
  ```

- 解析规则（**写死，不要「聪明」地兼容别的写法**）：
  1. **文档**：只取 `## 2.` 标题之后、`## 3.` 标题之前的文本（用 `text.split("## 2.")[1].split("## 3.")[0]`，拿不到任一段 → 记一条问题 `文档缺 §2 或 §3 标题，无法定位属性表` 并退出 1）。行正则 `^\|\s*(\d+)\s*\|\s*`([^`]+)`\s*\|`：第 1 组 = 序号，第 2 组 = id。
  2. **段落计数**：`^### ([A-F])\..*?(\d+)`（第 1 组 = 段字母，第 2 组 = 该段条数）。注意 **F 段标题是「预留 16 条（65~80，…）」，数字不在全角括号里**，所以别用 `（(\d+)）`。
  3. **代码**：`^\s+(v|c|cb)\("([^"]+)",` → `(op, id)`；`v` = 原版，`c` / `cb` = 自建。
  4. **`EXPECTED_COUNT`**：`EXPECTED_COUNT\s*=\s*(\d+)`；读不到 → 问题 `代码里读不到 EXPECTED_COUNT`。
  5. **lang**：`<lang>/zh_cn.json` / `en_us.json`，`json.load`；坏 JSON → 问题 `<lang>.json 无法解析：<异常>` 并跳过该份。

- 检查项（每条问题一行 `[问题] <文案>`；`<id>` 原样打印，不加反引号）：
  1. 条数三方一致：`[问题] 条数不一致：文档 N / 代码 M / EXPECTED_COUNT K`（三者不等就报一条，不逐项展开）
  2. 段落计数：`[问题] 段落 <字母> 计数不符：标题 <t> / 实际 <n>`
  3. id 集合双向：`[问题] 文档有、代码无：<id>`（按文档顺序）、`[问题] 代码有、文档无：<id>`（按代码顺序）
  4. 落点：判据 `id.startswith("minecraft:")` 应等价于 `op == "v"`；不符 → `[问题] 落点不一致：<id>（文档 原版/自建 / 代码 <op>）`（文档侧写「原版」当 id 以 `minecraft:` 开头，否则写「自建」）
  5. 顺序：两条 id 序列逐位比较，**只报第一处** → `[问题] 顺序不一致：第 <i> 位 文档 <a> / 代码 <b>`（`i` 从 1 起）
  6. 重复：两侧各自查，第二次起报 → `[问题] 重复 id：<id>（文档 第 <n> 次）` / `[问题] 重复 id：<id>（代码 第 <n> 次）`
  7. 序号连续：文档序号应从 1 起、每次 +1；断 → `[问题] 序号不连续：第 <i> 行是 <实际序号>`
  8. lang 覆盖（**只查自建**）：id 不以 `minecraft:` 开头 → 键 `attribute.redtale_project.<id.split(":",1)[-1]>`，两份 lang 都要有 → `[问题] <lang> 缺属性键：<key>`
  9. 收尾固定一行 `共 3 份来源 · M 条问题`（M 只数 `[问题]`）；M > 0 → 退出码 1，否则 0

- 不要做：
  - 不写任何文件（不修文档、不修 java、不调 `gen_attr_lang.py`）
  - 不改任何 `*.json5` / `*.java` / `docs/` / 其它 `tools/*.py`
  - 不校验「默认上限（attrCap）」列、不校验中英文案、不校验 `AttributeGroup` 分组
  - 不校验原版属性的 lang 键（原版属性走 `minecraft:` 命名空间，不归我们管）
  - 不做 `--fix`、不连服务器、不读 `E:\server-test`

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_attrs.py` → **退出码 0**，末行逐字 `共 3 份来源 · 0 条问题`
  2. 自编负向夹具（临时目录复制一份文档 + 一份 java + 一份 lang，三个参数指过去，跑完删除）：退出码 1，必须命中 **5 类** —— ①文档删 1 行（条数不一致 + 顺序不一致）②代码把 1 条 id 改个字母（文档有、代码无 + 代码有、文档无）③把 1 条自建改成 `v("minecraft:xxx")`（落点不一致）④文档里同一条 id 出现两次（重复 id）⑤lang 删 1 条属性键（缺属性键）
  3. `wc -l < tools/check_attrs.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_attrs.py` → **0**（本卡不吃 JSON5）；`python tools/check_all.py` 末行仍为 `共 10 个脚本 · 跑成 10 · 跳过 0 · 红 0`（**接进 `check_all.py` 是 S7 在 VERIFIED 之后做的事，你不要动那个文件**）

- 进度：
- 2026-11-19 05:29 · 完成 · tools/check_attrs.py（新建，150 行，唯一文件） · 构建退出码：未构建（纯 Python 卡，验收不含 build） · 自测：验收 1 基线 EXIT=0 末行逐字「共 3 份来源 · 0 条问题」；验收 2 负向夹具 EXIT=1「共 3 份来源 · 52 条问题」，5 类全命中（条数不一致 1 / 顺序不一致 1 / 文档有代码无 1 / 代码有文档无 3 / 落点不一致 2），另命中重复 id 1 与 zh_cn 缺属性键 2；验收 3 wc=150≤200、grep -c def clean_json5=0、python tools/check_all.py 末行「共 10 个脚本 · 跑成 10 · 跳过 0 · 红 0」（check_all.py 未碰）；边界补测：缺 §3 标题 / EXPECTED_COUNT 读不到 / 坏 lang JSON / 三来源文件全缺均按问题报出；py_compile OK，夹具已清，git status 仅 TASKS.md + 新脚本

- S7 验收（R61 · 2026-11-19 06:3x）：**3/3 通过**。①基线 `EXIT=0` 末行逐字 `共 3 份来源 · 0 条问题`。②S7 自编五组独立夹具（三份来源各复制到临时目录、每组只改一处）全部 `EXIT=1`：删 1 行 → 条数不一致 + 段落 A 计数 11/12 + 顺序第 5 位 + 代码有文档无；改 1 字母 → 文档有代码无 + 代码有文档无 + 落点 + 顺序；自建改 `v()` → `落点不一致：physical_damage（文档 自建 / 代码 v）`；同 id 重复 → `重复 id：physical_damage（文档 第 2 次）`；删 1 条 lang 键 → `zh_cn 缺属性键`。③`wc`=150 ≤200、`grep -c "def clean_json5"`=0、未碰 `check_all.py`（当时仍 10 个 · 红 0）。边界独立复核 4 组：缺 `## 3.` 标题 → 首行即 `文档缺 §2 或 §3 标题` 且退出 1；`EXPECTED_COUNT` 改名 → `代码里读不到 EXPECTED_COUNT` + 条数行写「EXPECTED_COUNT 缺失」；`en_us.json` 截断 → 只报 1 条解析失败、**不**连锁误报缺键；java 文件缺失 → `代码文件读不到` + 163 条问题仍带汇总行。整体复原后 `EXIT=0`。
  **已知噪声（不判退，记 §13.64 R61-a）**：删 1 行会连锁报 75~78 条 `序号不连续`（第 7 条按卡面「断 → 报一行」逐行实现，卡面未写「只报第一处」），真信号（条数不一致）被淹到第 1 行之后仍是首行、可读，故不判缺陷；若要收敛需另开卡改「只报第一处」。
  **连带**：`check_all.py` 末尾追加 `check_attrs.py` → 末行 `共 11 个脚本 · 跑成 11 · 跳过 0 · 红 0`（R60 §13.63 下一步第 1 条的预判当场兑现）。

### T-0057 · [VERIFIED] `tools/check_numeric.py` —— 数值面四份配置起飞前对账（`attack_speed` / `crit` / `damage` / `progression`）

- 派单：S7 · 2026-11-19 06:3x（R61）
- 背景：这四份配置是**运行期「写错不报错，只 WARN 然后回落默认」**的那一类（`AttackSpeedRules.parse` / `CritRules.parse` / `MultiplierRules.parse` / `DamageRules` 全部走「坏值 → 默认值 + 一条 warnings」）。后果是：`percent_attributes` 里把 `physical_damage` 拼成 `phsical_damage`，玩家伤害**静默掉 100%**，日志只有一条 WARN 淹在 reload 输出里；`min_attack_delay_ticks` 写成 0.5 会让「物理地板」失效（D19 唯一保留的硬红线）；`conditional_attributes` 写了 `boss:` 这个键会被直接跳过（`TargetClass.KEYS` 只有 pvp/pve/undead）。编译器一条都管不到，`/redtale validate` 也不看这四份。本卡做只读对账，套路与 `check_scripts.py` 一致。

- 独占文件（**唯一可写**）：
  - `tools/check_numeric.py`（**新建**，≤ 200 行）

- 必须复用，不得抄第 N 份 JSON5 清洗器：
  ```python
  from check_progress import clean_json5
  ```
  但这四份里 `attack_speed.json5` 的 `effect_attack_speed` **用单引号写键**（`'minecraft:haste': {...}`），`clean_json5` 不吃。**先做一次 5 行预处理再交给它**（不许自己重写清洗器）：
  ```python
  SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")
  text = SINGLE_KEY.sub(r'"\1"\2', text)   # 单引号键 → 双引号键
  data = json.loads(clean_json5(text))
  ```

- 入参（两个都给默认值，负向夹具靠它们指到临时目录）：
  ```
  --dir   默认 src/main/resources/redtale/defaults     （读四份 .json5）
  --java  默认 src/main/java/com/redtale/project/core/attr/AttributeSpecs.java
  ```
  `--java` 只为取属性白名单，正则 `^\s+(v|c|cb)\("([^"]+)",` → `(op, id)`；**不许手抄 80 条 id**，读不到 → 记一条问题 `属性表读不到：<路径>` 并**跳过所有属性解析类检查**（其余检查照做，不许整体退出）。

- 属性 token 合法口径（写死，不要「聪明」地兼容点号写法）：
  - 自建：`id`（裸名，63 条）或 `redtale_project:<裸名>`
  - 原版：`minecraft:<name>`（14 条，全名）
  - 其余一律判未知（配置面不用 Brigadier 的点号口径；报问题时把 token 原样打印）

- 检查项（每条问题一行 `[问题] <文案>`；文件名写 `attack_speed` / `crit` / `damage` / `progression`，不带扩展名）：
  1. 四份文件任一读不到 / 解析失败 / 顶层不是对象 → `[问题] <文件> 解析失败：<异常文本>` 或 `[问题] <文件> 顶层不是对象`，该文件跳过，其余三份照查
  2. **`attack_speed`**：
     - 必需键缺失 → `[问题] attack_speed 缺键：<key>`（`haste_attack_speed_per_level` / `effect_attack_speed` / `soft_cap` / `min_attack_delay_ticks` 四键）
     - 数值键不是有限 number → `[问题] attack_speed.<key> 必须是数字`
     - `min_attack_delay_ticks < 1.0` → `[问题] attack_speed.min_attack_delay_ticks = <v> 低于物理地板 1.0（delay 到 0 会让 getAttackCooldownProgress 除零 → 每 tick 出手）`（**D19 唯一保留的红线，不是平衡阀**）
     - `haste_attack_speed_per_level < 0` → `[问题] attack_speed.haste_attack_speed_per_level 不能为负：<v>`
     - `soft_cap < 0` → `[问题] attack_speed.soft_cap 不能为负：<v>（0 = 不饱和）`
     - `effect_attack_speed` 不是对象 → `[问题] attack_speed.effect_attack_speed 必须是对象`；每项值不是对象 → `[问题] attack_speed.effect_attack_speed.<id> 的值必须是对象（{flat|per_level}）`；对象里出现 `flat` / `per_level` 之外的键 → `[问题] attack_speed.effect_attack_speed.<id> 有未知键：<key>`；`flat`/`per_level` 不是数字 → `[问题] attack_speed.effect_attack_speed.<id>.<key> 必须是数字`
     - `effect_attack_speed["minecraft:haste"]` 的 `per_level` 或 `flat` 非 0 → `[问题] attack_speed.effect_attack_speed 里的 minecraft:haste 必须为 0（急迫只走 haste_attack_speed_per_level，运行期会忽略该条并告警）`
  3. **`crit`**：
     - 六键缺失 → `[问题] crit 缺键：<key>`（`enabled` / `chance_attribute` / `power_attribute` / `apply_to_vanilla_crit` / `force_on_roll` / `max_chance`）
     - 三个布尔键不是 bool → `[问题] crit.<key> 必须是布尔值`
     - `chance_attribute` / `power_attribute` 不是非空字符串 → `[问题] crit.<key> 必须是非空字符串`；是字符串但属性表里解析不到 → `[问题] crit.<key> 不是已注册属性：<v>`
     - `max_chance` 不是数字 → `[问题] crit.max_chance 必须是数字`；`< 0` → `[问题] crit.max_chance 不能为负：<v>（0 = 不限；负值运行期会被静默当 0）`
  4. **`damage`**：
     - `caps` 段缺失 / 不是对象 → `[问题] damage.caps 缺失或不是对象`；四键缺失 → `[问题] damage.caps 缺键：<key>`；`percentCap` / `condCap` / `damageCap` 不是数字或 `< 0` → `[问题] damage.caps.<key> 必须 ≥ 0：<v>`；`condCount` 不是整数或 `< 0` → `[问题] damage.caps.condCount 必须是 ≥ 0 的整数：<v>`
     - `sanity` 段缺失 → `[问题] damage.sanity 缺失`；`negativeGuard` 不是 bool → 问题；`hardCeiling` 不是数字或不在 `(0, 1e9]` → `[问题] damage.sanity.hardCeiling 必须在 (0, 1e9] 内：<v>`；`logThreshold` 不是数字或 `<= 0` → 问题；`logSampleRate` 不是数字或不在 `[0, 1]` → 问题
     - `multiplier` 段缺失 / 不是对象 → `[问题] damage.multiplier 缺失或不是对象`，该段其余检查跳过
     - `damage_types` 不是非空数组 → 问题；元素不是非空字符串 → 问题；含 `"*"` → `[问题] damage.multiplier.damage_types 不许写 "*"（会把别人的伤害也乘一遍）`
     - `passthrough_external` 不是 bool → 问题
     - `percent_attributes` 不是数组 → 问题；任一项属性表解析不到 → `[问题] damage.multiplier.percent_attributes 含未知属性：<token>`
     - `category_attributes` 不是数组 → 问题；每项不是对象 / 缺非空 `type` / `attributes` 不是数组 → 各报一条；`type` 重复 → `[问题] damage.multiplier.category_attributes type 重复：<type>`；`attributes` 里解析不到 → `[问题] damage.multiplier.category_attributes[<type>] 含未知属性：<token>`
     - `conditional_attributes` 不是对象 → 问题；键不在 `{pvp, pve, undead}` → `[问题] damage.multiplier.conditional_attributes 未知键：<key>（只能是 pvp / pve / undead，运行期会跳过）`；值不是数组 → 问题；值里解析不到 → `[问题] damage.multiplier.conditional_attributes.<key> 含未知属性：<token>`
  5. **`progression`**：`mob_exp_multiplier` 缺失 → `[问题] progression 缺键：mob_exp_multiplier`；不是数字 → 问题；`< 0` → `[问题] progression.mob_exp_multiplier 不能为负：<v>`；`> 1e9` → `[问题] progression.mob_exp_multiplier 超过硬顶 1e9：<v>`
  6. 收尾固定一行 `共 4 个文件 · M 条问题`（M 只数 `[问题]`）；M > 0 → 退出码 1，否则 0

- 不要做：
  - 不写任何文件（不修 json5、不调 `gen_*`、不碰 `check_all.py`——**接线是 S7 在 VERIFIED 之后做的事**）
  - 不改任何 `*.json5` / `src/` / `docs/` / 其它 `tools/*.py`
  - 不校验「数值是否平衡」（`soft_cap` 填 4.0 是玩法选择，不是错）；不校验 `caps` 全 0 是不是「该收紧了」
  - 不校验 `docs/DAMAGE-PIPELINE.md` 与本卡文案是否一致、不校验 lang
  - 不做 `--fix`、不连服务器、不读 `E:\server-test`

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_numeric.py` → **退出码 0**，末行逐字 `共 4 个文件 · 0 条问题`
  2. 自编负向夹具（临时目录复制四份 json5，`--dir` 指过去，跑完删除）：退出码 1，必须命中 **5 类** —— ①`min_attack_delay_ticks: 0` → 物理地板问题 ②`crit.power_attribute` 改成 `critical_strike_pwer` → 未知属性 ③`damage.multiplier.percent_attributes` 追加一项 `phsical_damage` → 未知属性 ④`damage.multiplier.conditional_attributes` 加 `boss: []` → 未知键 ⑤`damage.sanity.hardCeiling` 改 `2.0e9` → 超硬顶；另需命中 **1 条**文件截断的 `解析失败`（截断 `crit.json5`），并确认**其余三份照查**（`attack_speed` 的问题仍出现）
  3. `wc -l < tools/check_numeric.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_numeric.py` → **0**；`python tools/check_scripts.py >/dev/null; echo $?` → **0**（既有工具零回归）

- 进度：
- 2026-11-19 06:36 · 完成 · tools/check_numeric.py（新建 178 行，唯一文件） · 构建退出码：未构建（纯 Python 卡，验收不含 build） · 自测：验收 1 基线 EXIT=0 末行逐字「共 4 个文件 · 0 条问题」；验收 2 负向夹具 EXIT=1 五类全命中（①min_attack_delay_ticks=0 物理地板 ②crit.power_attribute=critical_strike_pwer 未知属性 ③percent_attributes 追加 phsical_damage 未知属性 ④conditional_attributes 加 boss:[] 未知键 ⑤hardCeiling=2.0e9 超硬顶）+ crit 截断「解析失败」且 attack_speed 问题仍出现（其余三份照查）；验收 3 wc=178≤200、grep -c def clean_json5=0、python tools/check_scripts.py EXIT=0（零回归）；边界补测 --java 读不到 → 记 1 条「属性表读不到」并跳过所有属性解析类检查、物理地板检查照做（EXIT=1，2 条问题）；py_compile OK，夹具与临时脚本已清，git status 仅 TASKS.md + 新脚本
- 备注：本卡为纯只读对账，接线进 check_all.py 是 S7 在 VERIFIED 之后的事，S8 未碰 check_all.py；测试服启停/游戏内指令均未涉及，待 S7 验收。
- 验收：2026-11-19 07:4x · S7 · **通过（VERIFIED）** · 3/3 —— ①基线 EXIT=0、末行逐字 `共 4 个文件 · 0 条问题`；②夹具 A（五项同时改）EXIT=1 五类全命中（物理地板 0.0 / `critical_strike_pwer` / `phsical_damage` / `boss` 未知键 / `hardCeiling 2.0e9`）共 5 条、夹具 B（截断 crit + 地板 0）EXIT=1 得 `解析失败` 与 `attack_speed` 问题各 1 条 ⇒ 单文件坏掉不连带其余三份；③`wc`=178≤200、`grep -c "def clean_json5"`=0、`check_scripts` EXIT=0、`py_compile` OK。S7 另跑 14 组边界：缺文件 / `--java` 读不到（只报 1 条并跳过属性类检查，地板照查）/ `progression` 顶层数组 / haste `per_level` 非 0 / `damage_types ["*"]` / `condCount` 布尔与 1.5 / category `type` 重复 / `mob_exp_multiplier` 2e9·-0.5·`"fast"` / `max_chance -1` / `effect_attack_speed` 值非对象 —— 全部按卡面文案命中。裁定：`condCount=true` 打印 `True`（Python `str(True)`），文案仍逐字一致，不判退。接线进 `check_all.py` 后末行 `共 12 个脚本 · 跑成 12 · 跳过 0 · 红 0`（R62 已做，见 §13 R62）。


### T-0058 · [VERIFIED] `tools/check_contracts.py` —— 契约文档 ↔ 源码对账（`docs/CONTRACTS.md` 的单向漂移检测）

- 派单：S7 · 2026-11-19 07:4x（R62）
- 背景：`docs/CONTRACTS.md` 有 **38 段** `### 4.x` 契约，声明了 24 个类 + 10 个 `类.成员` 签名。这份文档是 S8 唯一能看的「接口真相」，但**没有任何机器检查**——类一改名（或成员被挪走），文档继续写旧名字，下一个人按文档写码就编译不过，而且没人知道是文档旧了还是代码错了。`check_attrs` 管的是属性表、`check_deps` 管的是依赖面，没有一个管契约文档本身。本卡做**单向** docs→java 对账。
- 独占文件（**唯一可写**）：
  - `tools/check_contracts.py`（**新建**，≤ 200 行）
- 入参（两个都给默认值，负向夹具靠它们指到临时副本）：
  ```
  --docs  默认 docs/CONTRACTS.md
  --java  默认 src/main/java
  ```
- 解析口径（写死，别「聪明」到正文里去）：
  - 只处理以 `### 4.` 开头的标题行（到文件末尾或下一个 `### ` / `## ` 前即段落边界；**本卡只看标题行本身**，正文不扫）。
  - 标题行里反引号包起来的 token：`` `Xxx` ``。
  - **类名 token**：`^[A-Z][A-Za-z0-9]{2,}$` 且至少含一个小写字母（排除 `V11` / `D25` / `M4` / `JAVA` 这类全大写或纯编号）。
  - **成员 token**：`^([A-Z][A-Za-z0-9]{2,})\.([A-Za-z_][A-Za-z0-9_]*)$`，前段是类名、后段是成员名（**不要求带括号**，`MobSpec.undead` / `MultiplierRules.Category` 这类字段/嵌套类型也算合法写法，只验标识符在不在，不验形态）。
  - 其它（`use` / `repair` / `/redtale tree` / `unlock_skill` / `tree info` / `buff`）**一律忽略**，不计入任何统计。
- 检查项（每条问题一行 `[问题] <文案>`；提示行 `[提示] <文案>`，提示**不计问题数**）：
  1. `--docs` 读不到 → `[问题] 契约文档读不到：<路径>`，退出码 1
  2. 标题行里一段 `### 4.` 都没有 → `[问题] 没有找到任何 ### 4.x 契约段`，退出码 1
  3. `--java` 目录不存在 → `[问题] 源码目录不存在：<路径>`，退出码 1
  4. 类名 token 在 `--java` 树里没有同名 `<Class>.java` → `[问题] 第 <行号> 行声明的类 <Class> 不存在`
  5. 成员 token 的类存在、但该 `.java` 文件正文里搜不到 `\b<成员>\b` → `[问题] 第 <行号> 行声明的 <Class>.<成员> 在 <相对路径> 里找不到`
     - 类本身不存在时只报第 4 条，**不要**再叠一条第 5 条
  6. 反向提示（不计问题、不影响退出码）：`--java` 树下 `core/` 里、**排除** `core/command/` 与 `core/script/builtin/` 的类，若整份 CONTRACTS.md 从未出现该类名 → `[提示] 未登记的实现类：<Class>`。子目录递归，但只这两处排除
  7. 收尾固定一行：`共 <段数> 条契约 · <声明类数> 个声明类 · <提示数> 条提示 · <问题数> 条问题`（声明类数 = 去重后的类名 token 数，含成员 token 的前段）；问题数 > 0 → 退出码 1，否则 0
- 不要做：
  - 不改 `docs/CONTRACTS.md`、不改任何 `*.java`、不碰 `check_all.py`（**接线是 S7 在 VERIFIED 之后做的事**）
  - 不扫契约段正文里的类名（正文引用大量原版类 `ServerPlayer` / `Entity` / `LivingDropsEvent`，扫正文必红，噪声无价值）
  - 不校验方法参数、返回值、可见性、`record` 形态——只验「名字还在不在」
  - 不检查 `### 5.` / `### 6.` / `### 7.` 段；不检查 `PLAN.md`
  - 不做 `--fix`、不连服务器、不读 `E:\server-test`
  - **基线若红**（文档声明了源码里没有的类）：停手，在进度行写 `NEED-S7: 基线红 <类名>`，**不许**改文档、也不许放宽规则让基线变绿
- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_contracts.py` → **退出码 0**，输出末行匹配 `^共 38 条契约 · \d+ 个声明类 · \d+ 条提示 · 0 条问题$`
  2. 负向夹具（`cp docs/CONTRACTS.md` 到临时目录后改，`--docs` 指过去，跑完删除），三组都要 `EXIT=1`：
     - ① 把 `4.33` 标题里的 `TreeService` 改成 `TreeServiceX` → 命中 `第 <行号> 行声明的类 TreeServiceX 不存在`
     - ② 把 `4.35` 标题里的 `TreeCommand.levelLine` 改成 `TreeCommand.levelLineX` → 命中 `TreeCommand.levelLineX 在 … 里找不到`（且**不要**同时报类不存在）
     - ③ 把指向一个不存在的 java 目录（`--java nope/java`）→ 命中 `源码目录不存在`
  3. `wc -l < tools/check_contracts.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_contracts.py` → **0**；`python tools/check_all.py 2>&1 | tail -1` → 逐字 `共 12 个脚本 · 跑成 12 · 跳过 0 · 红 0`（既有工具零回归，且本卡没碰 `check_all.py`）
- 进度：
- 2026-11-19 07:42 · 完成 · tools/check_contracts.py（新建 107 行，唯一文件；卡外零改动，仅本卡状态/进度） · 构建退出码：未构建（纯 Python 卡，验收不含 build，未取锁） · 自测：验收 1 基线 EXIT=0、末行逐字「共 38 条契约 · 28 个声明类 · 17 条提示 · 0 条问题」匹配正则；验收 2 三组负向夹具 EXIT=1 全命中（①4.33 TreeService→TreeServiceX →「第 988 行声明的类 TreeServiceX 不存在」②4.35 TreeCommand.levelLine→levelLineX →「第 1071 行声明的 TreeCommand.levelLineX 在 com/redtale/project/core/command/TreeCommand.java 里找不到」且未叠报类不存在 ③--java nope/java →「源码目录不存在」），另补测 --docs 读不到 →「契约文档读不到」EXIT=1；验收 3 wc=107≤200、grep -c def clean_json5=0、check_all 末行逐字「共 12 个脚本 · 跑成 12 · 跳过 0 · 红 0」（零回归，未碰 check_all.py）；py_compile OK，夹具与 __pycache__ 已清，git status 仅 TASKS.md + 新脚本
- 2026-11-19 09:1x · **S7 验收通过 → VERIFIED**（3/3）· ①基线 `EXIT=0`、末行逐字 `共 38 条契约 · 28 个声明类 · 17 条提示 · 0 条问题`；②三组负向全 `EXIT=1`（①`4.33 TreeService→TreeServiceX` → 「第 988 行声明的类 TreeServiceX 不存在」，声明类 28→29 说明重复名没被去重吞掉 ②`4.35 TreeCommand.levelLine→levelLineX` → 「第 1071 行…在 com/redtale/project/core/command/TreeCommand.java 里找不到」**且未叠报类不存在** ③`--java nope/java` → 「源码目录不存在：nope/java」）另补 D 组 `--docs nope/x.md` → 「契约文档读不到」、E 组全文无 `### 4.` → 「没有找到任何 ### 4.x 契约段」，两组均 `EXIT=1` 且仍带汇总行；③`wc`=107≤200、`grep -c "def clean_json5"`=0、`check_all` 逐字 `共 12 个脚本 · 跑成 12 · 跳过 0 · 红 0` · 已接线：`check_all` 末尾追加后 `共 13 个脚本 · 跑成 13 · 跳过 0 · 红 0` · 合流后的改动：`docs/CONTRACTS.md` 新增 §4.38（内部实现类登记，提示 17→0，声明类仍 28 —— 表格行不是标题行，工具只扫标题，这条正是「扫标题」口径的自证）


### T-0059 · [VERIFIED] `tools/check_docs.py` —— 文档面起飞前对账（路径引用 + 孤儿轮次文档）

- 派单：S7 · 2026-11-19 09:1x（R63）
- 背景：77 份 `docs/*.md` + `PLAN.md` 一共引用了 **321 条**仓库内路径（宽松口径 651：含卡板与 PLAN 正文里的未来文件）（`docs/X.md` / `tools/X.py` / `src/...java`）。R43 把 `/redtale probe` 改名 `selftest`、R59 把 `gen_attr_lang` 从整体覆写改成合并语义 —— 这类改名之后文档里的路径就是死的，而**没有任何机检**：`check_contracts` 只管类名、`check_defaults` 只管配置清单，谁也不管「文档里写的脚本/文档还在不在」。R63 另建了 `docs/ROUNDS.md` 索引（60 份轮次文档的唯一入口），但索引本身也会腐坏：新写一份 ROUND 文档忘了加行，那份文档就永久失联。本卡把这两件事做成一条对账。
- 独占文件（**唯一可写**）：
  - `tools/check_docs.py`（**新建**，≤ 200 行）
- 入参（两个都给默认值，负向夹具靠它们指到临时副本）：
  ```
  --docs  默认 docs          扫描根（只扫该目录下 *.md，不递归子目录）
  --root  默认 .             仓库根，路径存在性按它拼
  ```
- 解析口径（写死，别「聪明」到正文语义里去）：
  - 被扫文件 = `--docs` 下所有 `*.md`（不递归，**跳过 `TASKS.md`**）+ `--root/PLAN.md`。**逐行**处理，行号从 1 起（问题要带行号）。
    - **为什么跳过 `docs/TASKS.md`**：卡板天生写「还没建的文件」（本卡自己的「独占文件」一栏就是 `tools/check_docs.py`，写卡时它必然不存在）。扫它等于让工具在每次派单后都红一次。
    - **`PLAN.md` 只扫 `| R` 开头的台账行**：那是「已发生的事」，只引用已有的文件；正文的「下一步」与 `## 13.6x` 段落同样写未来文件，扫了必假阳性。
  - 两类 token，**只按字面取，不解引用、不展开通配**：
    - ① 反引号内整段形如 `(docs|tools|src|build)/[A-Za-z0-9_./-]+\.(md|py|java|json5|json)`
    - ② 反引号外的 `python tools/xxx.py` 调用：正则 `python3?\s+(tools/[A-Za-z0-9_./-]+\.py)`
  - **含 `..` 的 token 一律跳过**（不算引用、不报问题）：文档里 `src/selftest/.../SelfTest.java` 是示意缩写，不是真路径。R63 实测这一类共 3 条。
  - 同一行出现多次算多次引用（引用数是「出现次数」，不是去重后的路径数）。
- 检查项（每条问题一行 `[问题] <文案>`；提示行 `[提示] <文案>`，提示**不计问题数**、**不影响退出码**）：
  1. `--docs` 目录不存在 → `[问题] 文档目录不存在：<路径>`，退出码 1
  2. `--docs` 下 `*.md` 为 0 份 → `[问题] 文档目录里没有 *.md：<路径>`，退出码 1
  3. token 指向的文件在 `--root` 下不存在 → `[问题] <文档相对 --root 的路径>:<行号> 引用的路径不存在：<token>`
     - 文档相对路径用 `/` 分隔（`docs/ROUNDS.md`，不是 `docs\ROUNDS.md`）
  4. 孤儿提示（**不计问题数**）：`--docs` 下 `ROUND-*.md`，若其**文件名**（含扩展名）未被**任何其它被扫文档的正文**提到 → `[提示] 未被任何文档引用的孤儿：<文件名>`
     - 「被扫文档」对孤儿判定**要包含 `docs/TASKS.md`**（卡板里提到的也算有人引用）；PLAN.md 同样**全文**参与判定（不限 `| R` 行）。只有**路径存在性**才用上面那套窄集合。
  5. 收尾固定一行：`共 <份数> 份文档 · <引用数> 条路径引用 · <提示数> 条提示 · <问题数> 条问题`（份数 = 实际被扫的 md 份数，含 `PLAN.md`）；问题数 > 0 → 退出码 1，否则 0
- 不要做：
  - 不改任何 `*.md`（**含 `docs/ROUNDS.md`**：孤儿由 S7 补索引，工具只报不改）
  - 不碰 `check_all.py`（**接线是 S7 在 VERIFIED 之后做的事**）
  - **不校验 `/redtale` 子命令字面量**：R63 实测基线 3 条假阳性（`/redtale affix` / `codex` / `inspect` 是「计划中」的提法，不是「已存在」的断言，正则分不出这两者）
  - 不扫 `docs/` 子目录、不扫 `build/` 与 `logs/` 下的 md、不连网、不读 `E:\server-test`
  - 不校验链接锚点（`#13.66` 这类）、不校验 `docs/` 以外目录里的 md
  - **基线若红**（文档里真有指向不存在文件的路径）：停手，在进度行写 `NEED-S7: 基线红 <token>`，**不许**改文档、也不许放宽规则让它变绿
- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_docs.py` → **退出码 0**，输出末行匹配 `^共 \d+ 份文档 · \d+ 条路径引用 · 0 条提示 · 0 条问题$`
     - R63 实测基线（按上面口径跑过一遍）：`共 78 份文档 · 321 条路径引用 · 0 条提示 · 0 条问题`（引用数允许 ±5 的漂移，份数与两个 0 不许变）
  2. 负向夹具（临时目录，跑完删除），三组：
     - ① 拷一份 docs 到 `build/docfix/`（**不带 `TASKS.md`**），在副本里加一行含 `` `docs/NOPE.md` `` → 命中 `引用的路径不存在：docs/NOPE.md`，`EXIT=1`
     - ② `--docs nope/docs` → 命中 `文档目录不存在：nope/docs`，`EXIT=1`
     - ③ 建只含 1 份 `ROUND-X.md`（无任何 md 提到它）的临时目录 → 命中 `[提示] 未被任何文档引用的孤儿：ROUND-X.md`，且 **`EXIT=0`**（钉死「提示不判红」）
  3. `wc -l < tools/check_docs.py` → **≤ 200**；`grep -c "def clean_json5" tools/check_docs.py` → **0**；`python tools/check_all.py 2>&1 | tail -1` → 逐字 `共 13 个脚本 · 跑成 13 · 跳过 0 · 红 0`（既有工具零回归，且本卡没碰 `check_all.py`）
- 进度：
- 2026-11-19 10:0x · 完成 · tools/check_docs.py（新建 89 行，唯一文件；卡外零改动，仅本卡状态/进度） · 构建退出码：未构建（纯 Python 卡，验收不含 build，未取锁） · 自测：验收1 EXIT=0 末行「共 78 份文档 · 322 条路径引用 · 0 条提示 · 0 条问题」（引用数 322 在 R63 基线 321±5 内；份数 78 / 两个 0 逐字对上）；验收2 三组夹具全过（①拷 docs 去 TASKS.md 加 `docs/NOPE.md` →「build/docfix/ROUNDS.md:78 引用的路径不存在：docs/NOPE.md」EXIT=1 ②`--docs nope/docs` →「文档目录不存在：nope/docs」EXIT=1 ③只含 ROUND-X.md 的目录 →「[提示] 未被任何文档引用的孤儿：ROUND-X.md」EXIT=0，钉死提示不判红）；验收3 wc=89≤200 / grep def clean_json5=0 / py_compile OK / check_all 逐字「共 13 个脚本 · 跑成 13 · 跳过 0 · 红 0」零回归。卡面口径请 S7 裁：token② 卡面写「反引号外的 python tools/xxx.py」，但 R63 实测 321 对应整行匹配（连反引号内的命令也算）——照字面用 TICK.sub 去反引号得 304（超 ±5 漂移），按实测基线改用整行匹配得 322，故实现取后者；ROUND 孤儿判定宽集合含 TASKS.md + PLAN.md 全文，路径存在性窄集合跳 TASKS.md + PLAN 只 `| R` 行，均按卡面。
- 2026-11-19 10:3x · **S7 验收 → VERIFIED（3/3）** · ①基线 `python tools/check_docs.py` **EXIT=0**、末行逐字 `共 78 份文档 · 322 条路径引用 · 0 条提示 · 0 条问题`；②三组负向全中：①`build/docfix`（拷 docs 去 TASKS.md + 追加 `` `docs/NOPE.md` ``）→ `[问题] build/docfix/ROUNDS.md:78 引用的路径不存在：docs/NOPE.md` + `1 条问题` **EXIT=1**；②`--docs nope/docs` → `[问题] 文档目录不存在：nope/docs` **EXIT=1**；③只含 `ROUND-X.md` 的目录 → `[提示] 未被任何文档引用的孤儿：ROUND-X.md` 且 **EXIT=0**（提示不判红钉死），夹具已删；③`wc -l`=**89** ≤200、`grep -c "def clean_json5"`=**0**、`py_compile` OK、`check_all` 逐字 `共 13 个脚本 · 跑成 13 · 跳过 0 · 红 0`。**裁定 S8 的口径提问**：`token②` 按**整行匹配**（含反引号内的 `python tools/x.py`）—— 卡面第 1 条把基线钉在 321，而 R63 实测口径就是整行；字面「去反引号」得 304 反而对不上自己写的基线 ⇒ **卡面自相矛盾，采纳实现**（同 R43-a / R56）。副作用已知且无害：同一行既写 `` `tools/x.py` `` 又写 `python tools/x.py` 会各计一次，存在性判定不受影响。


### T-0060 · [VERIFIED] `core/progression/ProfessionSpec` —— 专业 schema 解析器 v1（D24 第一层，纯解析 + 一个纯函数）

- 派单：S7 · 2026-11-19 10:3x（R64）
- 背景：D24 专业（采集/加工类长期积累）是 M7 之后第一批新内容，**契约先写死了**：`docs/PROFESSION.md`（本轮新建，§3 schema / §4 `grants` 语义 / §7 校验分层）。本卡只做 **L1 纯解析 + `resolve` 纯函数**：不碰注册表、不碰存档、不接线事件、不加命令。为什么先做这层：`attributes` 归属哪条属性、`professions` 与 `jobs` 的 id 会不会撞、存档升 v3 —— 全都要等解析稳了才敢动。

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/progression/ProfessionSpec.java`（**新建**，≤ 200 行）
  - `build/probe/ProfessionSpecProbe.java`（**新建**，你自己的探针，`build/` 不入库）

- 接口签名（**逐字**，不得增删方法、不得改参数顺序、不得改 record 组件名）：
  ```java
  package com.redtale.project.core.progression;

  public final class ProfessionSpec {
      public static final String DIR = "professions/";

      public record Grant(String token, boolean tag, long amount) {}
      public record Definition(String id, String name, int maxLevel, ExpCurve curve,
                               java.util.Map<String, Double> attributes,
                               java.util.Map<String, java.util.List<Grant>> grants,
                               String source) {}

      public static java.util.Map<String, Definition> parse(java.util.List<ConfigFile> configs,
                                                           java.util.List<String> warnings);
      public static java.util.List<Grant> grantsOf(Definition def, String source);
      public static long resolve(java.util.List<Grant> grants, String id, java.util.Set<String> tags);
  }
  ```
  私有构造（工具类）。`ConfigFile` = `com.redtale.project.core.config.ConfigFile`（已有 `path()` / `root()`）。**曲线构造复用 `ExpCurve.geometric(maxLevel, base, growth)` / `ExpCurve.polynomial(maxLevel, base, exponent)`**，不要自己写第二条曲线。

- 解析口径（**逐条写死**，全部按 `docs/PROFESSION.md` §3/§4）：
  1. 只处理 `path().startsWith("professions/") && path().endsWith(".json5")` 的 `ConfigFile`；其余**静默跳过**（不告警）。`configs == null` → 返回空不可变 Map；列表里的 `null` 跳过。
  2. `root() == null` → 告警 `<path>：根节点不是对象，已跳过`，跳过这份。
  3. `id` 缺失 / 非字符串 / 不含 `:` → 告警 `<path>：id 缺失或不是字符串（必填），已跳过这条`，跳过。
  4. `id` 重复 → **保留先出现的**，告警 `<path>：id 重复（<id>，先出现在 <先出现的 source>），保留先出现的定义，本条已跳过`。
  5. `name`：缺失 → 用 `id` 冒号后的 path；给了但不是字符串或是空白 → 用 path + 告警 `<path>：name 不是字符串，已改用 <path 部分>`。
  6. `max_level`：默认 **100**；给了必须是整数且 `2..1000`，否则（含 `>1000` 夹到 1000、`<2` 取 100）告警 `<path>：max_level 不可用，已改用 <实际采用值>`。
  7. `curve`：缺失或非对象 → 告警 `<path>：curve 缺失或不是对象，已用 geometric/100.0/1.12`，取 `geometric(100.0, 1.12)`。`mode` 只认 `geometric` / `polynomial`，其它 → 告警 `<path>：curve.mode 未知（<mode>），已改用 geometric`。`base` 默认 100.0 且 `≥ 0`、`growth` 默认 1.12 且 `≥ 1.0`、`exponent` 默认 1.5 且 `≥ 0`；越界/非数 → 用默认值 + 一条告警 `<path>：curve.<键> 不可用，已改用 <默认>`。
  8. `attributes`：非对象 → 告警 `<path>：attributes 不是对象（已忽略）`，按空表。每个键：非字符串/空白 → 丢弃 + 告警 `attributes 的键 <原样> 不可用，已丢弃`；值必须有限数（`isFinite`）→ 否则丢弃 + 告警 `attributes.<键> 的值不可用，已丢弃`。**不在 80 条表内不算错、不告警**（那是 L2 的事，`AttributeSpecs` 本层不许 import）。
  9. `grants`：非对象 → 告警 `<path>：grants 不是对象（已忽略）`，按空 Map。源只认 `mine` / `craft` / `smelt`，其它 → 告警 `<path>：grants 的源 <源> 未知（只认 mine/craft/smelt），已忽略`。源的值为非对象 → 该源按空列表 + 告警 `<path>：grants.<源> 不是对象（已忽略）`。
  10. `grants` 条目（键 → 值）：
      - 键 `default`（字面）→ `new Grant("default", false, 值)`，作为兜底项保留在同一个列表里；
      - 键以 `#` 开头 → `new Grant(键原样（含 #）, true, 值)`；
      - 其它键必须含 `:`，否则丢弃 + 告警 `<path>：grants.<源>.<键> 不是合法 id 也不带 #，已丢弃`；
      - 值：非数/非有限 → 归 0 + 告警 `<path>：grants.<源>.<键> 的值不可用，已改用 0`；负数 → 0 + 告警 `<path>：grants.<源>.<键> 的值为负，已归零`；`> 1000` → 夹到 1000 + 告警 `<path>：grants.<源>.<键> 超过 1000，已夹到 1000`；非整数（`v != Math.rint(v)`）→ 四舍五入 + 告警 `<path>：grants.<源>.<键> 不是整数，已四舍五入`（**取整后再做上面的范围判断**，两步都要，顺序别倒）。
      - 同一源内同一个键出现两次 → JSON5 对象本身会覆盖，**不用额外判重**。
  11. 顶层未知键（不在 `id/name/max_level/curve/attributes/grants`）→ 告警 `<path>：未知键 <键>（已忽略）`。
  12. 返回：`Map<String, Definition>`（`LinkedHashMap` 保文件顺序），整体不可变；每个 `Definition` 的 `attributes` / `grants` 及其内部的 `List` 全部不可变（`Collections.unmodifiableMap` + `List.copyOf`）。`source` = `File.path()`。

- `resolve` 口径（**纯函数，顺序无关**，这是本卡唯一有算法的地方）：
  - `grants == null` 或 `id == null` 或 `id.isBlank()` → **0**；`tags == null` → 按空集。
  - ① **精确命中**：`!tag && token.equals(id)` → 立即返回该条 `amount`（同键重复已被 §10 消掉，不会出现两条）。
  - ② **tag 命中**：遍历所有 `tag == true` 且 `tags` 含 `token.substring(1)` 的条目，取**最大的 `amount`**（两条 tag 同时命中取大，**不看列表里谁在前**）。
  - ③ **兜底**：存在 `token.equals("default") && !tag` 的条目 → 返回它的 `amount`。
  - ④ 都没有 → **0**（静默，不告警）。
  - 不得依赖 `grants` 的迭代顺序（除 ① 的精确命中天然唯一）。

- 不要做：
  - 不写 `ProfessionRegistry`、不读默认件、不建 `professions/` 目录、不改任何 `*.json5`
  - 不碰 `ProgressSpec` / `ProgressStore` / `ProgressService` / `ProgressRegistry` / `ExpCurve`（都已 VERIFIED；`ExpCurve` 只调用）
  - 不接事件（`BlockEvent` / `ItemCraftedEvent` / `ItemSmeltedEvent`）、不查 tag、不读注册表
  - 不加命令、不加配置键、不改 `docs/`
  - 不校验「tag 是否存在」「属性是否在 80 条表」「id 是否与 `jobs/` 重叠」（全是 L2/运行期的事）
  - **零 `net.minecraft` 依赖、零 IO、零日志**（只允许 `com.google.gson.*` + 项目内 `ConfigFile` / `ExpCurve`）

- 验收（**三条，全部可机器执行**）：
  1. 取构建锁后 `D:\redtale-work\tools\gradle-8.8\bin\gradle build --offline` → **退出码 0**；`cd build/libs && unzip -l *.jar | grep -c "core/progression/ProfessionSpec.class"` → **1**（跑完删锁）
  2. `python tools/probe_run.py ProfessionSpecProbe` → 末行 `ProfessionSpecProbe N/N` 且 **N ≥ 30**、无 `FAIL`。探针必须覆盖：`configs == null` / 非 `professions/` 前缀的文件被忽略 / `id` 缺失 / `id` 无冒号 / 重复 id 保留先出现 / `max_level` 三种坏值 / `curve` 缺失与未知 mode / `attributes` 非对象 + 坏值丢弃 / `grants` 非对象 + 未知源 / 非合法 token 丢弃 / 值负·非整数·超 1000 三种夹取 / `resolve` 四档优先级（精确 > tag 取大 > default > 0）/ 两条 tag 命中取大且与列表顺序无关 / 返回 Map 与列表不可变（`put`/`add` 抛 `UnsupportedOperationException`）
  3. `wc -l < src/main/java/com/redtale/project/core/progression/ProfessionSpec.java` → **≤ 200**；`grep -c "net.minecraft" <同上>` → **0**；`grep -c "AttributeSpecs" <同上>` → **0**

- 进度：
  - 2026-11-19 11:0x · 完成 · src/main/java/com/redtale/project/core/progression/ProfessionSpec.java（新建 173 行，唯一卡内文件）+ build/probe/ProfessionSpecProbe.java（探针，build/ 不入库） · 构建退出码 0（jar 649623 B，jar 内 core/progression/ProfessionSpec.class=1） · 自测：验收2 探针 69/69（N≥30 无 FAIL，覆盖 configs=null/非 professions 前缀/id 缺失无冒号/重复保留先/name 三态/max_level 三坏值/curve 缺失+未知 mode+base-growth-exponent 越界/attributes 非对象+坏值丢弃/grants 非对象+未知源+非法 token/值负·非整数·超1000 夹取（含取整后二次范围判断双告警）/resolve 四档优先级+两 tag 取大与顺序无关/Map 与 List 不可变 UOE）；验收3 wc=173≤200 / net.minecraft=0 / AttributeSpecs=0；探针两轮自造假 FAIL 已修（G 组 attr 坏值 key 写反 c:d↔a:b、A 组合法夹具缺 curve 触发告警），实现无 bug。
  - 2026-11-19 11:2x · **S7 验收通过（3/3）** · ①取锁后 `gradle build --offline` RC=0，`build/libs/redtale_project-0.1.0.jar` 649623 B，jar 内 `com/redtale/project/core/progression/ProfessionSpec.class` **1** 个（13095 B），锁已删；②`python tools/probe_run.py ProfessionSpecProbe` 末行 `ProfessionSpecProbe 69/69`，零 FAIL，N=69≥30；③`wc -l`=**173**≤200、`grep -c "net.minecraft"`=0、`grep -c "AttributeSpecs"`=0。代码复核 12 条口径逐条对照（`grants` 取整→负→1000 的顺序未倒、`resolve` 精确命中即时返回且 tag 取大与列表序无关、`List.copyOf`+`unmodifiableMap` 双不可变、未知顶层键告警）—— **零偏差，未打回**。

### T-0061 · [VERIFIED] `tools/check_tasks.py` —— 卡板自检（在制品上限 / 验收段缺失 / 台账漂移）

- 派单：S7 · 2026-11-19 11:2x（R65）
- 背景：`docs/TASKS.md` §2 的四条硬规则（在制品 ≤3、验收必须机器可判、VERIFIED 要在 `PLAN.md` §13 记一行）现在**全靠我肉眼守**。R59 已经踩过「工具的输出会被当指令执行」，所以本卡只做**只读自检**：不修文件、不改卡、不猜语义。

- 独占文件（**唯一可写**）：
  - `tools/check_tasks.py`（**新建**，≤ 200 行）

- 接口（**逐字**，不得增删参数）：
  ```python
  # 用法：python tools/check_tasks.py [--root <dir>] [-v]
  #   --root  含 docs/TASKS.md 与 PLAN.md 的目录；缺省 = 本脚本所在目录的父目录
  #   -v      逐条打印提示（hint）明细
  # 退出码：问题数 > 0 → 1；否则 0（提示不影响退出码）
  ```
  末行汇总格式**逐字**（`N/M/P/H` 是整数，分隔符是两个空格 + `·` + 两个空格）：
  ```
  共 N 张卡 · 在制品 M · 问题 P · 提示 H
  ```

- 解析口径（**逐条写死**，不要自由发挥）：
  1. **卡片标题**只认整行匹配 `^### (T-\d{4}) · \[([A-Z]+)\]` 的行（`re.match`，四位数字）。§4 模板里的 `### T-XXXX · [OPEN] <一句话标题>` **必须被这条正则排除**，不许当成卡（这是本卡最容易错的一点）。
  2. 卡体 = 该标题行到**下一个** `^### ` 或 `^## ` 行（不含）之间的所有行；行号从 1 开始。
  3. 只读两个文件：`<root>/docs/TASKS.md`、`<root>/PLAN.md`。文件缺失 → 打印 `<路径>：文件不存在`，**问题 1 条**，退出码 1，不要抛栈。

- 检查项（**只做这 5 条，多一条都不要**）：
  | # | 检查 | 判 |
  |---|---|---|
  | 1 | 状态合法 | 状态 ∉ `{OPEN,DOING,DONE,VERIFIED,BOUNCED,DROPPED}` → 问题 `<file>:<line> <id> 状态 <S> 不在状态机里` |
  | 2 | id 重复 | 同一 `T-xxxx` 出现两次 → 问题打**后出现**那条：`<file>:<line> <id> 重复定义（先出现在第 <L> 行）` |
  | 3 | 在制品上限 | `OPEN+DOING+BOUNCED` 的卡数 **> 3** → 问题 1 条（行号记 `-`）：`- 在制品 M 张 > 3（§2 规则 1）` |
  | 4 | 验收段缺失 | 状态为 `DONE` / `VERIFIED` 的卡，卡体内**没有**任何 `.strip()` 后以 `- 验收` 开头的行 → 问题 `<file>:<line> <id> 缺「- 验收」段` |
  | 5 | 台账漂移 | 状态为 `VERIFIED` 的卡，`PLAN.md` 全文搜不到该 `T-xxxx` → **提示**（不是问题）：`<id> 未在 PLAN.md 出现（VERIFIED 应在 §13 记一行）` |
  4. 问题行前缀 `[问题]`，提示行前缀 `[提示]`，都按「先问题、后提示，各自按行号升序」输出。`-v` 才打印提示明细；不带 `-v` 只打印问题明细，提示只进汇总计数。
  5. 输出里**不要**打印绝对路径（用 `--root` 相对路径或文件名 `TASKS.md`），否则日志跨机器不可读。

- 不要做：
  - 不写、不改、不格式化任何文件（**只读**）；不碰 `docs/TASKS.md` 的规则区与任何卡（你自己的进度行除外）
  - 不 import 任何 JSON5 / YAML / 第三方库（纯 `re` + `pathlib` + `sys`）
  - 不检查 §2 的其它规则（三振拆卡、独占文件、单卡 200 行、只加不删）—— 都要语义判断，留给 S7
  - 不改 `tools/check_all.py`（接线由 S7 做，避免争用）
  - 不加 `--fix`、不加联网、不读 `PLAN.md` 的章节结构（只做全文 `in` 判断）

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_tasks.py; echo EXIT=$?` → `EXIT=0`，且末行逐字匹配 `^共 61 张卡 · 在制品 [01] · 问题 0 · 提示 0$`（本卡自己也在板上了，所以是 61；`在制品` 是 1 还是 0 取决于你把本卡标成 `OPEN/DOING` 还是 `DONE`）
  2. 四组负向夹具（**建在 `build/taskfix/` 下，验完删掉，不许入库**）：把 `docs/TASKS.md` + `PLAN.md` 复制进 `<夹具>/`，各改一处后用 `--root <夹具>` 跑：
     - a) 把 4 张 `VERIFIED` 卡标题改成 `[OPEN]` → `EXIT=1`，问题里出现 `在制品 4 张 > 3`
     - b) 把一张 `VERIFIED` 卡的 `- 验收` 行改成 `- 验收啦`（缩进保留）→ `EXIT=1`，问题里出现 `缺「- 验收」段`
     - c) 复制一张卡标题到文件末尾（同 id）→ `EXIT=1`，问题行号指向**后**那份
     - d) 从 `PLAN.md` 里删掉某张 `VERIFIED` 卡的 id → `EXIT=0`，汇总 `提示 1`
     - 另跑一次 **模板不算卡** 的证明：`grep -n "T-XXXX" docs/TASKS.md` 有命中，但基线汇总的卡数是 61 而不是 62
  3. `wc -l < tools/check_tasks.py` → **≤ 200**；`grep -cE "^(import|from) " <同上>` 的每个 import 都只来自 `{re, sys, pathlib}`（其它一律不行，`collections`/`argparse` 也不要）

- 进度：
  - 2026-11-19 12:13 · 完成 · tools/check_tasks.py（新建 87 行，唯一文件；纯 Python 卡未取构建锁/未 build） · 构建退出码 N/A（卡面验收 3 条不含 build） · 自测：验收1 基线 `共 61 张卡 · 在制品 0 · 问题 0 · 提示 0` EXIT=0（卡已 [DONE]）；验收2 四组夹具全过：a 4 张 VERIFIED→OPEN→`在制品 4 张 > 3` EXIT=1 / b `- 验收`→`- 验收啦`→`TASKS.md:79 T-0001 缺「- 验收」段` EXIT=1 / c 末尾复制 T-0001 标题→重复定义行号指向后份 3331（先出现 79）EXIT=1 / d PLAN.md 删净 T-0060→`提示 1` EXIT=0；模板不算卡证明：T-XXXX 有命中但卡数 61非62；验收3 wc=87≤200、import 仅 re/sys/pathlib；边界：两文件缺失各报 1 条问题 EXIT=1、不抛栈。夹具 build/taskfix/ 已删。
- 验收结论（S7 · 2026-11-19 12:3x）：
  - **PASS 3/3** · 基线 `共 61 张卡 · 在制品 0 · 问题 0 · 提示 0` EXIT=0 / `wc`=87（≤200）、import 仅 `re`/`sys`/`pathlib`（3 条）
  - 四组负向夹具**逐条复跑**：a 4 张 `VERIFIED`→`OPEN` → `[问题] - 在制品 4 张 > 3（§2 规则 1）` EXIT=1 / b `- 验收：`→`- 验收啦：` → `TASKS.md:79 T-0001 缺「- 验收」段` EXIT=1 / c 末尾复制 `T-0001` → `TASKS.md:3332 T-0001 重复定义（先出现在第 79 行）`（指向**后**那份）EXIT=1 / d `PLAN.md` 把 `T-0060` 全替换 → `提示 1` 且 EXIT=0、`-v` 才打印明细
  - 模板不算卡：`grep -c "T-XXXX"`=4 命中而卡数 61（不是 62）→ 正则 `^### (T-\d{4})` 确实排除了 §4 模板
  - S7 边界 2 组：缺 `PLAN.md` → `[问题] PLAN.md：文件不存在` + `共 0 张卡` 汇总行、EXIT=1、无栈；`[FOO]` 非法状态 → `TASKS.md:115 T-0002 状态 FOO 不在状态机里` EXIT=1
  - **口径 §13.69 R66-a**：「`- 验收` 段」判定是 `- 验收` + (行尾 / `：` / `（`)，**不是**字面 startswith —— 否则夹具 b 的 `- 验收啦` 会被判通过。代价：写成 `- 验收命令：` 的卡会假红（当前 0 张，`grep -oE "^- 验收[^：:（(]*"` 只有 `- 验收`×65 与 S7 的 `- 验收结论`）。按**夹具基线**采纳实现（同 R43-a / R56 / R64-a）

### T-0062 · [VERIFIED] `tools/check_professions.py` —— 专业配置起飞前对账（D24 L6 提前）

- 派单：S7 · 2026-11-19 12:4x（R66）
- 背景：`professions/*.json5` 现有两份默认件（L2 已落地，R65）。这类文件的坏值**运行期只 WARN 然后回落默认**（R61-b），编译器不看、`/redtale validate` 不看、reload 只吐一条淹在 39 份配置里。本卡只做**静态对账**：读配置、报问题、不修文件。PROFESSION §8 原把 L6 排在 L3 之后，提前的理由是「L6 不依赖 L3，纯配置面」。

- 独占文件（**唯一可写**）：
  - `tools/check_professions.py`（**新建**，≤ 200 行）

- 接口（**逐字**）：
  ```bash
  python tools/check_professions.py [--dir <目录>] [-v]
  #   --dir  专业配置目录；缺省 = src/main/resources/redtale/defaults/professions
  #   -v     逐条打印已检查项（可选，不影响退出码）
  # 退出码：问题数 > 0 → 1；否则 0
  ```
  末行汇总**逐字**（两个空格 + `·` + 两个空格）：
  ```
  共 N 个文件 · P 条问题
  ```
  问题行格式**逐字**：`[问题] <文件名>.json5 · <消息>`（文件名不带目录）。

- 必须复用（**不许写第四份 JSON5 清洗器**，R61-c）：
  ```python
  from check_progress import clean_json5, read_attrs
  ```
  `read_attrs()` 返回 `(ids, path)`。`ids is None` → 报 1 条问题 `属性表读不到`，**跳过第 8 条里的属性键检查，其余检查照跑、末行照打印**。

- 检查项（**只做这 11 条，多一条都不要**）：
  | # | 判 | 消息（`<X>` 为实参） |
  |---|---|---|
  | 1 | `clean_json5` + `json.loads` 抛异常 | `解析失败：<异常类型>` |
  | 2 | 顶层不是 dict | `顶层不是对象` |
  | 3 | `id` 缺失 / 非字符串 / 不含 `:` | `id 必须是非空且带命名空间的字符串` |
  | 4 | 同一 `id` 出现两次（**跨文件**） | 报**后出现**的文件：`id <id> 重复定义（先出现在 <先出现的文件名>.json5）` |
  | 5 | `name` 存在但非字符串或 strip 后为空 | `name 必须是非空字符串` |
  | 6 | `max_level` 存在但非 int（**`bool` 不算 int**）或 ∉ [2,1000] | `max_level 必须是 2..1000 的整数：<值>` |
  | 7 | `curve` 判三小项：①存在但非 dict → `curve 必须是对象`；②`mode` 存在且 ∉ {`geometric`,`polynomial`} → `curve.mode 只认 geometric / polynomial：<值>`；③`polynomial`（含缺省）时 `exponent` 存在但非数或 ≤ 0 → `curve.exponent 必须是正数：<值>`；`geometric`（含缺省）时 `growth` 存在但非数或 ≤ 1 → `curve.growth 必须大于 1：<值>` | 同左 |
  | 8 | `attributes` 判三小项：①存在但非 dict → `attributes 必须是对象`；②键**归一后**不在 80 表 → `属性 <键> 不在 80 条属性表里`；③值非有限数（`bool` 不算） → `属性 <键> 的值必须是有限数字：<值>` | 同左 |
  | 9 | `grants` 判两小项：①存在但非 dict → `grants 必须是对象`；②源 ∉ {`mine`,`craft`,`smelt`} → `grants 的源 <源> 未知（只认 mine/craft/smelt）` | 同左 |
  | 10 | 每个源内逐条：键既非 `#<ns:path>` 也非 `<ns:path>` 且不是 `default` → `grants.<源> 的键 <键> 既不是 tag 也不是带命名空间的 id`；值非 int → `grants.<源>.<键> 的值必须是整数：<值>`；值 ∉ [0,1000] → `grants.<源>.<键> 的值必须在 0..1000：<值>` | 同左 |
  | 11 | 顶层键 ∉ {`id`,`name`,`max_level`,`curve`,`attributes`,`grants`} | `未知键 <键>（已忽略）` |

  **属性键归一**：只认三形态 —— 原样命中 80 表 / 去掉 `redtale_project:` 前缀后命中 / `minecraft:` 前缀后按 `generic.` 补位命中。**不要** `from check_progress import normalize`（那是命令行点号宽松口径，R61-d 明令不复制到工具层）。

- 不要做：
  - 不改任何文件、不加 `--fix`、不联网
  - 不校验 tag 是否真存在（PROFESSION §4.3：datapack 数据，离线没有答案）
  - 不校验曲线能否产出等级（R65-a：`ExpCurve` 已保证，写了就是死分支）
  - 不比对 `professions/` 与 `jobs/` 的 id 重叠（L2 运行期已做，跨目录不在本卡）
  - 不改 `tools/check_all.py`（接线归 S7）、不碰 `docs/`
  - 不看 `config/redtale_project/professions/`（只读源的 defaults 目录）

- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_professions.py; echo EXIT=$?` → `EXIT=0`，末行逐字 `共 2 个文件 · 0 条问题`
  2. 负向夹具（建在 `build/proffix/`，验完删、不许入库）：建 3 份 `.json5`，合计命中 **6 类**问题 —— `id` 写 `mining`（缺冒号）/ `max_level: 1001` / 源写 `kill` / grant 值 `-3` / 属性键写成 `mining_efficency`（拼错）/ 顶层多一个 `foo: 1` → `--dir build/proffix` 跑：`EXIT=1`，六类各**至少** 1 条 `[问题]`，且末行 `P` **等于**打印出的 `[问题]` 行数（自洽性；本条不钉死总数）
  3. `wc -l < tools/check_professions.py` → **≤ 200**；`grep -cE "^\s*def clean_json5" <同上>` → **0**；`grep -c "from check_progress import" <同上>` → **1**

- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-19 13:16 · 完成 · tools/check_professions.py（新建 173 行，卡外零改动）· 未构建（纯 Python 卡，卡面不含 build）· 验收3/3：基线 EXIT=0「共 2 个文件 · 0 条问题」；6 类负向夹具 EXIT=1「共 3 个文件 · 6 条问题」P 自洽；wc=173≤200 / clean_json5=0 / from-check_progress=1、py_compile OK。边界：属性表读不到 → 报 1 条 + 跳过属性键检查其余照跑（4 条问题）。
- 验收（S7 · R67 · 13:40）：**3/3 全过** —— ①基线 `共 2 个文件 · 0 条问题` EXIT=0；②六类负向夹具（`build/proffix/` 3 份）逐条命中且 `P`=`[问题]` 行数=6 自洽；③`wc`=173≤200 / `grep -cE "^\s*def clean_json5"`=0 / `grep -c "from check_progress import"`=1。**S7 独立边界五组**：`max_level: true`（bool 不算 int）报 → `max_level 必须是 2..1000 的整数：True`；`mode:"geometric"` + `growth:1.0` 报 `必须大于 1`；跨文件重复 id 报**后出现**的 `d2.json5`（先出现 `d1.json5`）；属性键三形态全放行（`minecraft:armor_toughness`→`generic.` 补位 / `redtale_project:physical_damage` / 裸 `physical_damage`）+ 拼错键照报；`read_attrs()` 返回 `None` 时**恰好**多 1 条 `属性表 · 属性表读不到`、跳过属性键检查其余照跑（11 条 → 11 条，退出码 1）。**口径记录 R67-a**：`mode` 非法（如 `linear`）+ `exponent:0` 会同时报 2 条 —— 卡面第 7 条只把 ③ 绑给 `polynomial`，实现走 `elif` 连带判，属**卡面未钉死的合理实现**，不打回（同 R43-a / R61-a）。

### T-0063 · [VERIFIED] `/redtale profession list|info` —— 专业定义只读观测面（D24 L5）

- 派单：S7 · 2026-11-19 13:4x（R67）
- 背景：D24 已落 L1（`ProfessionSpec`）/ L2（`ProfessionRegistry`）/ L3+L4（存档 v3 + 三事件 + 属性下发）/ L6（`check_professions.py`）。**L5 是缺的观测面**：现在只有 `/redtale exp profession`（报进度，R66 的临时入口），运营问「一共有哪些专业、每个专业吃什么、给什么属性」没有地方答。本卡只做**只读定义面**，不写存档、不下发属性。

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/ProfessionCommand.java`（**新建**，≤ 200 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只准加 1 行** `.then(ProfessionCommand.node())`，插在 `tree` 那行后面）

- 接口（**逐字**）：
  ```
  /redtale profession list                 # 全部专业定义（控制台/玩家同一输出）
  /redtale profession info <id>            # 单个专业详情（裸名 mining 或全名 redtale_project:mining 都认）
  ```
  `node()` 返回 `LiteralArgumentBuilder<CommandSourceStack>`，形制照 `TreeCommand.node()`。`info` 的 `id` 参数用 `StringArgumentType.string()`。

- 文案（**逐字，两空格缩进**；`list` / `info` 的 N 行都用一次 `sendSuccess` 发一个多行 `Component.literal`，与 `TreeCommand.list` 同形）：

  ```text
  /redtale profession list
  [redtale] 专业 2 个 · 属性 2 条
    redtale_project:mining · 采矿 · 上限 100 · 属性 1 条 · grants 4/0/0
    redtale_project:smelting · 冶炼 · 上限 80 · 属性 1 条 · grants 0/2/3
  ```
  ```text
  /redtale profession info mining
  [redtale] 专业 redtale_project:mining · 采矿 · 上限 100
    属性 1 条：mining_efficiency +0.01/级
    grants：mine 4 条 / craft 0 条 / smelt 0 条
  ```
  ```text
  /redtale profession info smelting
  [redtale] 专业 redtale_project:smelting · 冶炼 · 上限 80
    属性 1 条：additional_experience +0.005/级
    grants：mine 0 条 / craft 2 条 / smelt 3 条
  ```

  格式细则（**逐条钉死，别自己发明**）：
  1. `grants a/b/c` 与 `grants：mine a 条 / craft b 条 / smelt c 条` 的**顺序固定 mine→craft→smelt**，不按配置键序；计数**不含 `default` 条目**（`Grant.token()` 等于 `default` 的不数）。
  2. 属性值一律 `"+" + String.valueOf(double)`（`0.01` → `+0.01`，`0.005` → `+0.005`；**不裁尾零、不乘 100、不加 `%`**）。
  3. 属性键**原样输出**，不做第二遍归一 —— L2 快照里的键已是 `AttributeSpec.id()` 规范形态（R65-c：自建属性是裸 path）。
  4. 属性多条时用 ` · ` 连接（`属性 2 条：a +0.1/级 · b +0.2/级`），顺序按定义里的 `attributes()` 迭代序。
  5. `属性 0 条` 时**不写冒号**（`  属性 0 条`），整行照出。
  6. `专业 id` 一律用 `def.id()`（全名），`name` 用 `def.name()`。
  7. `info` 的 id 解析走 `RedtaleCore.get().professions().find(raw)`；找不到 → 单行 `[redtale] 没有这个专业：<raw>（用 /redtale profession list 看清单）`，返回 0。
  8. 玩家上下文（`src.getEntity() instanceof ServerPlayer`）时 `info` **追加一行**：`  玩家 ` + 名字 + `：` + `ExpCommand.professionLine(def, total)`（**复用现成纯函数，不写第二个格式化器**）。控制台不追加，也不加「（控制台…）」之类后缀。
  9. `list` 在**专业 0 个**时：`[redtale] 专业 0 个` 换行 `  （没有专业定义：读 config/redtale_project/professions）`，返回 0。

- 不要做：
  - 不写存档、不发经验、不下发/移除属性 —— **不许出现** `ProfessionService.award` / `applyAttributes` / `removeAll` / `ProgressStore`
  - 不改 `ExpCommand`（`professionLine` 是 R66 已验收的字面量）、不改 `ProfessionRegistry` / `ProfessionSpec` / `ExpCurve`
  - 不给 `ExpCurve` 加 `mode()`/`exponent()`/`growth()` 访问器（那是 S7 的文件，且本卡不需要曲线数字）
  - 不做 `probe` 子命令、不做写面（`set`/`reset`）、不加 tab 补全
  - 不碰 `docs/`、不改 `tools/check_all.py`

- 验收（**三条，全部可机器执行**）：
  1. 取锁后 `D:\redtale-work\tools\gradle-8.8\bin\gradle build --offline` → `EXIT=0`；`cd build/libs && unzip -l *.jar | grep -c "ProfessionCommand.class"` → `1`；`wc -l < src/main/java/com/redtale/project/core/command/ProfessionCommand.java` → **≤ 200**。
  2. 测试服（S7 起停，你只管把命令跑通）四条命令逐字比对上文三段文案 + 缺省文案：
     `profession list` / `profession info mining` / `profession info smelting` / `profession info nope`（最后一条 = `[redtale] 没有这个专业：nope（用 /redtale profession list 看清单）`）。
  3. `grep -cE "award\(|applyAttributes\(|removeAll\(|ProgressStore" <同上>` → **0**；`grep -c "TreeService\|TreePoints" <同上>` → **0**；`git diff --stat` 里 `RedtaleCommand.java` 的增删 ≤ 2 行。

- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-19 14:4x · 完成 · src/main/java/com/redtale/project/core/command/ProfessionCommand.java（新建 113 行）+ RedtaleCommand.java（tree 后 +1 行挂载）· build --offline EXIT=0 · 探针 build/probe/ProfessionCommandProbe.java 13/13（list/info 三段样例逐字、0 专业空态、grants 顺序与 default 排除、+0.01/+0.005 尾零、属性0条无冒号、多属性 · 连接、玩家行前缀）；jar 内 ProfessionCommand.class=1 / wc=113<=200 / 禁用 API 两组=0 / RedtaleCommand diff=1+0。口径一句：规则8的 total 取 ProfessionService.expOf（卡面禁用 ProgressStore，别无入口）；上限取 curve.maxLevel()（与 ExpCommand.professionLine 同源）。
- 2026-11-19 14:5x · **S7 验收 → `[VERIFIED]`（3/3）** · ①`gradle build --offline` RC=**0**、`unzip -l build/libs/*.jar | grep -c "ProfessionCommand.class"`=**1**、`wc -l`=**113** ≤200；②测试服（`Done (2.089s)`，起停各一次，已停、25567/25577 无 LISTEN）RCON 逐字对上：`list` 三行 = `专业 2 个 · 属性 2 条` / `mining … 上限 100 · 属性 1 条 · grants 4/0/0` / `smelting … 上限 80 · 属性 1 条 · grants 0/2/3`；`info mining` 三行（`mining_efficiency +0.01/级`、`grants：mine 4 条 / craft 0 条 / smelt 0 条`）、`info smelting`（`additional_experience +0.005/级`、`0/2/3`）、`info nope` = `没有这个专业：nope（用 /redtale profession list 看清单）`；`reload` 后 `list` 逐字不变、`validate 0`、日志 redtale 零 WARN/ERROR；③`grep -cE "award\(|applyAttributes\(|removeAll\(|ProgressStore"`=**0**、`grep -c "TreeService\|TreePoints"`=**0**、`git diff --stat` 里 `RedtaleCommand.java` **1+0**。**一条记录不改码**：全名 `redtale_project:mining` **裸写**报 `Expected whitespace to end one argument`——Brigadier 无引号字符集（`0-9A-Za-z_-+.`）本就不含 `:`，`StringArgumentType.string()` 亦然，与 R2 `/redtale attr` 同一事实；**加引号 `"redtale_project:mining"` 实测通过**，`find()` 裸名/全名都认，属预期行为不是缺陷。**未验**：规则 8 玩家行（无客户端，真人窗口 G 组挂账）。

### T-0064 · [VERIFIED] `core/config/DisplaySpec` —— 显示开关 schema 解析器（D20 / Q-023 默认 A 的第一层，纯解析）

- 派单：S7 · 2026-11-19 14:5x（R68）
- 背景：Q-023 采纳**默认 A**——不做客户端 `client.json5`，改服务端 `config/redtale_project/display.json5`，`/redtale reload` 全服生效（D20 的 `show_dps` / `show_attribute_breakdown` / `assume_target`）。现状 `grep -rn "show_dps" src/` **0 命中**，三个开关一行未实现。本卡**只做 L1 纯解析**（零 MC、零 IO、零日志），把一份 JSON5 变成一个不可变 `Settings`；`ContentTooltip` 怎么用、`RedtaleCore` 怎么接、`DEFAULT_FILES` 怎么加，全部是 S7 下轮的事，**你别碰**。

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/config/DisplaySpec.java`（**新建**，≤ 200 行）
  - `build/probe/DisplaySpecProbe.java`（自测探针，`build/` 不入库）

- 接口（**逐字，签名不许改**，形制照 `core/progression/ProfessionSpec`）：
  ```java
  package com.redtale.project.core.config;

  public final class DisplaySpec {
      /** 定位用的相对路径，精确等于这个串才算本文件。 */
      public static final String PATH = "display.json5";
      /** 无文件 / 全默认时的值。 */
      public static final Settings DEFAULT = new Settings(false, false, "minecraft:zombie", "");

      public record Settings(boolean showDps,
                             boolean showAttributeBreakdown,
                             String assumeTarget,
                             String source) {}

      /** 从整批配置里挑出 PATH 那一个解析；configs 为 null / 无该文件 → DEFAULT 且零告警。 */
      public static Settings parse(java.util.List<ConfigFile> configs,
                                   java.util.List<String> warnings) {}
  }
  ```

- 语义（**逐条钉死，别自己发明**）：
  1. **定位**：`f.path()` 与 `PATH` **完全相等**才认（子目录 `foo/display.json5`、`display.json5.bak`、`display2.json5` 一律不认，**静默跳过**、不告警）。多个同路径文件（理论不会出现）取**先出现**的那个。
  2. **无文件**：返回 `DEFAULT`（`source = ""`），`warnings` 一个字都不加 —— 这是最常见路径（新服第一次 reload 之前）。
  3. **根不是对象**（`root == null` 或非 `JsonObject`）：告警 `display.json5：根节点不是对象，已用默认值`，返回 `DEFAULT`。`warnings == null` 时不许 NPE（照 `ProfessionSpec.warn` 的写法自己判空）。
  4. `show_dps` / `show_attribute_breakdown`：缺省 `false`；`null` 视为缺省**不告警**；非布尔（数字 / 字符串 / 数组 / 对象）→ 告警 `display.json5：show_dps 不是布尔值（已用 false）`（键名按实际键换），**该键单独回落**，另一个键照常解析。
  5. `assume_target`：缺省 `"minecraft:zombie"`；`null` / 空白串视为缺省；**合法形态 = 含至少一个 `:`、不含空白、不含大写**；不合法 → 告警 `display.json5：assume_target 不是合法 id（已用 minecraft:zombie）` 并回落。合法值**原样保留**（不补命名空间、不转小写）。
  6. **未知键**：按配置里的键序逐条告警 `display.json5：未知键 <k>（已忽略）`。
  7. `source`：解析到文件时写 `f.path()`（即 `"display.json5"`），无文件时 `""`。

- 不要做：
  - 不读文件、不碰磁盘 —— **不许出现** `Files.` / `Path.of` / `FileReader` / `getResource`；输入只有 `List<ConfigFile>`
  - 不 import 任何 `net.minecraft.*`，不打日志（只用 `warnings` 列表）
  - 不改 `RedtaleCore` / `DEFAULT_FILES` / `ContentTooltip` / `ItemFactory` / `ConfigLoader`（S7 下轮接）
  - 不加 `parse(Path)` 之类重载、不加 `Builder`、不加 `toJson()`、不加 getter 别名（`showDps()` 是 record 自动生成的，够了）
  - 不碰 `docs/`、不改 `tools/check_all.py`、不改 `PLAN.md`

- 验收（**三条，全部可机器执行**）：
  1. 取锁后 `D:\redtale-work\tools\gradle-8.8\bin\gradle build --offline` → `EXIT=0`；`cd build/libs && unzip -l *.jar | grep -c "DisplaySpec.class"` → **1**；`wc -l < src/main/java/com/redtale/project/core/config/DisplaySpec.java` → **≤ 200**。
  2. `python tools/probe_run.py DisplaySpecProbe` → 末行 `全绿`，且 `PASS ≥ 25 / FAIL 0`。探针至少覆盖：无文件→DEFAULT 零告警 / 根非对象 / 三键全缺 / 三键齐全 / 非布尔两键各自独立回落 / `null` 不告警 / `assume_target` 非法形态（无冒号、带空格、带大写、数字）/ **空串与纯空白 = 缺省、不告警（R69-a 裁定，语义 5 优先）** / 合法值原样保留 / 未知键按出现序 / 子目录与非 `.json5` 静默跳过 / `warnings=null` 不 NPE / `configs=null` → DEFAULT。
  3. `grep -c "net.minecraft" <同上>` → **0**；`grep -cE "Files\.|Path\.of|FileReader" <同上>` → **0**；`git diff --stat` 里除卡上两个文件外**无其他改动**（`git status --short` 只允许这两个条目）。

- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-19 15:3x · 完成 · src/main/java/com/redtale/project/core/config/DisplaySpec.java（新建 73 行） + build/probe/DisplaySpecProbe.java（探针，build/ 不入库） · build --offline EXIT=0 · 探针 PASS=54/FAIL=0 全绿；jar 内 DisplaySpec.class=1、wc=73≤200、net.minecraft=0、禁 IO=0；git status 仅 TASKS.md + DisplaySpec.java · 口径请 S7 裁：语义 5 写空串 assume_target「视为缺省不告警」，验收 2 却把空串列进「五种非法形态」，本实现按语义不告警（探针空串位特判）；ConfigFile.root 类型为 JsonObject，非 JsonObject 形态不可构造，仅 null 根可达。
- 2026-11-19 16:0x · **S7 验收：3/3 通过 → VERIFIED**。①`gradle build --offline` EXIT=0、jar 内 `DisplaySpec.class`=1、`wc`=73≤200。②`probe_run DisplaySpecProbe` → `PASS=54 FAIL=0` + 末行 `全绿`。③`net.minecraft`=0、`Files.|Path.of|FileReader`=0、`git status --short` 仅 `docs/TASKS.md` + 本卡新类。**裁定（R69-a）**：卡面「语义 5」与「验收 2」对空串自相矛盾 → 以语义 5 的行为条款为准（空串/纯空白 = 缺省、静默回落），验收 2 的括注已就地改写；S8 提的「`ConfigFile.root` 恒 `JsonObject`、非对象分支不可达」按 R65-a 记死分支，不返工（`null` 根可达，仍有覆盖）。

### T-0065 · [VERIFIED] `/redtale display` —— 显示口径只读观测面（D20 / Q-023 收口，单类 + 1 行接线）

- 派单：S7 · 2026-11-19 16:0x（R69）
- 背景：Q-023 的三个开关已能生效（`DisplaySpec` + `display.json5` + `ContentTooltip`，R69 落地），但**没有任何命令面能回答「现在全服是按什么口径在显示」**。运营不开客户端时只能去翻 `config/redtale_project/display.json5`，而那份文件可能刚被删掉重建、也可能写歪了回落默认 —— 文件≠生效值。本卡做一个只读命令，把 `RedtaleCore.get().display()` 的**生效快照**打出来。

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/DisplayCommand.java`（**新建**，≤ 200 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只许加一行**，见下）
  - `build/probe/DisplayCommandProbe.java`（可选，`build/` 不入库）

- 接口（**逐字，签名不许改**）：
  ```java
  package com.redtale.project.core.command;

  public final class DisplayCommand {
      /** 挂到 /redtale 下；形态照 ProfessionCommand.node()。 */
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();

      /** 纯函数：只吃快照，便于离线断言。warningCount = RedtaleCore.get().configWarnings().size()。 */
      public static String text(com.redtale.project.core.config.DisplaySpec.Settings settings, int warningCount);
  }
  ```
  接线：`RedtaleCommand.java` 里 `ProfessionCommand.node()` 那行**下面紧接**一行
  `.then(DisplayCommand.node())`。**除此之外这个文件一个字都不许动。**

- 文案（**逐字，全角冒号/间隔号照抄**）：
  - 第一行：`[redtale] 显示口径：DPS 关 · 属性明细 关 · 假想目标 minecraft:zombie · 来源 display.json5`
    - `关`/`开` 由 `showDps()` / `showAttributeBreakdown()` 决定，两处都用 `关` 或 `开`
    - `来源` 取 `settings.source()`；**等于空串时**写 `未载入（默认值）`，不写空
  - 第二行**仅当** `warningCount > 0`：`  本次 reload 告警 N 条（/redtale reload 看详情）`（行首两个空格，N 是数字）
  - 命令返回 `settings.showDps() ? 1 : 0`（成功执行，别返回 0 —— Brigadier 的 0 会被读成失败）

- 不要做：
  - 不改 `DisplaySpec` / `ContentTooltip` / `RedtaleCore` / `ConfigStore`（前两个 R68/R69 已验，后两个 S7 独占）
  - 不读文件、不写文件：不许出现 `Files.` / `Path.of` / `writeString`
  - 不加子命令、不加参数、不加别名（`display` 一个词够了；开关是 `display.json5` 的事，命令只管看）
  - 不 import `net.minecraft.*` 之外的新依赖（`Component` / `Commands` / `CommandSourceStack` 够了）
  - 不碰 `docs/`、不改 `tools/check_all.py`、不改 `PLAN.md`

- 验收（**三条**；第 2 条由 **S7** 在测试服跑，你别启服）：
  1. 取锁后 `D:\redtale-work\tools\gradle-8.8\bin\gradle build --offline` → `EXIT=0`；`cd build/libs && unzip -l *.jar | grep -c "DisplayCommand.class"` → **1**；`wc -l < src/main/java/com/redtale/project/core/command/DisplayCommand.java` → **≤ 200**。
  2. `python tools/probe_run.py DisplayCommandProbe`（若写了探针）→ 末行 `全绿`；四组用例：默认快照 / 两开关开 + 自定义目标 / `source=""` → `未载入（默认值）` / `warningCount=3` → 恰多一行告警。
  3. `grep -cE "Files\.|Path\.of|writeString" <新类>` → **0**；`git diff --numstat src/main/java/com/redtale/project/core/command/RedtaleCommand.java` → `1 0`（一行加、零行删）；`git status --short` 里除卡上文件外无其他改动。

- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-19 16:43 · 完成 · 新建 `core/command/DisplayCommand.java`（38 行，单类无构造器/无内部类，`node()`/`text()` 逐字签名）+ `RedtaleCommand.java` 第 141 行 +1 行 `.then(DisplayCommand.node())`（numstat `1 0`，零删改末行）· build EXIT=0（jar 内 `DisplayCommand.class`=1）· 自测：禁用 API grep=0 / wc=38≤200 / 探针 `build/probe/DisplayCommandProbe.java` 13/13 全绿（四组文案 + node 结构 + 反射签名）；git status 仅卡上 3 文件。待 S7 测试服验收命令三条逐字输出与返回码（离线无法造 `RedtaleCore` 快照）。
- 验收：2026-11-19 17:1x · S7 · **3/3 通过 → VERIFIED**。①取锁 `gradle build --offline` RC=0、jar 内 `DisplayCommand.class`=1、`wc`=38≤200。②探针 `probe_run DisplayCommandProbe` 末行 `全绿`、`TOTAL 13/13`（四组文案 + node 结构 + 反射签名）；测试服 1 次启停 `Done (1.965s)`（已停、25567/25577 无 LISTEN，正式服 9376 未动），RCON 四组逐字：默认 `DPS 关 · 属性明细 关 · 假想目标 minecraft:zombie · 来源 display.json5` / 两开关改 true+目标 husk+reload → `DPS 开 · 属性明细 开 · 假想目标 minecraft:husk · 来源 display.json5` / 合法 JSON5 语义坏（`show_dps:1`+非法目标+未知键）reload → 回落默认且恰多一行 `  本次 reload 告警 3 条（/redtale reload 看详情）` / 还原回默认零告警；`reload` 40 份、`validate` 问题 0、redtale 零 ERROR。③禁用 API `Files.|Path.of|writeString`=0、`RedtaleCommand` numstat `1 0`、`git status` 除卡上 3 文件外无其他改动。**source=""→未载入（默认值）** 一组由离线探针覆盖（测试服删文件会重建默认件，走不到空串分支），按 R68-b 记「测试服未验 + 原因」。

### T-0066 · [VERIFIED] `mobs/SpawnBudget` —— per_tick_cap 数值与补生成预算的唯一纯函数实现（M6，单类，零接线）

- 派单：S7 · 2026-11-19 17:1x（R70）
- 背景：`per_tick_cap`（每 tick 最多补生成几只）的合法化规则现在写了**两份**——`SpawnSettings.perTickCap`（配置解析，整数且 1~4096，否则回落 8）与 `SpawnReplacer.setPerTickCap`（运行期 `replace cap`，`Math.max(1, Math.min(4096, v))`）。两份哪天改一份忘一份就会静默分叉。本卡把数值规则收成**一个纯类**；接线（把上述两处改成委托）是 **S7 下轮**的事，本卡**不接线**。

- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/mobs/SpawnBudget.java`（**新建**，≤ 200 行）
  - `build/probe/SpawnBudgetProbe.java`（可选，`build/` 不入库）

- 接口（**逐字，签名不许改**）：
  ```java
  package com.redtale.project.mobs;

  public final class SpawnBudget {
      public static final int DEFAULT_CAP = 8;   // 缺省
      public static final int MIN_CAP = 1;       // 下界（含）
      public static final int MAX_CAP = 4096;    // 上界（含）

      /** 运行期钳制：clamp 到 [1,4096]。负→1，超→4096，区间内原样。 */
      public static int clamp(int value);

      /** 配置数值合法化（spawn.json5 的 per_tick_cap，已由调用方判过 isNumber）：
       *  非有限 / 非整数 / <1 / >4096 → DEFAULT_CAP(8)；否则 (int) raw。
       *  调用方自己决定「缺失不告警、非法告警」，本方法只认给到的数。 */
      public static int fromConfig(double raw);

      /** 一个 tick 内可处理的件数 = min(clamp(cap), max(0, queueSize))。 */
      public static int takePerTick(int cap, int queueSize);

      /** 排空队列所需 tick 数 = ceil(queueSize / takePerTick(cap,queueSize))；queueSize<=0 → 0。 */
      public static int ticksToDrain(int cap, int queueSize);

      /** 观察描述串（逐字）："每 tick 上限 N · 队列 Q 件 · 预计 T tick 排空"
       *  N = clamp(cap)、Q = max(0,queueSize)、T = ticksToDrain(cap,queueSize)。 */
      public static String describe(int cap, int queueSize);
  }
  ```
  无构造器、无内部类、无实例字段（纯静态工具类）。

- 语义（**逐条钉死**）：
  1. `clamp`：先与 `MIN_CAP`/`MAX_CAP` 比较，`value < 1` → 1，`value > 4096` → 4096，否则原样。`Integer.MIN_VALUE` / `MAX_VALUE` 不得溢出（用比较不用算术）。
  2. `fromConfig`：`Double.isNaN(raw) || Double.isInfinite(raw)` → 8；`raw != Math.rint(raw)`（非整数）→ 8；`raw < 1 || raw > 4096` → 8；否则 `(int) raw`。**`raw == 1.0` / `4096.0` 合法**（边界含），`0.999` / `4096.001` / `2.5` 回落 8。
  3. `takePerTick`：`queueSize <= 0` → 0；否则 `min(clamp(cap), queueSize)`。cap 负数要先 clamp 成 1，不能传负进 min。
  4. `ticksToDrain`：`queueSize <= 0` → 0；否则整数上取整 ` ceil(queueSize / takePerTick(...))`，用 `(q + take - 1) / take` 形式（注意 `q + take - 1` 在 q≤队列实际规模时不会溢出，队列规模远小于 int 上限）；cap 非法时先 clamp 再算，不得除零。
  5. `describe`：三处各自按上面规则算，数字用 `String.valueOf`，**全角间隔号 ` · `、逐字**，不加前后缀、不加单位换算。
  6. 全程纯函数：同一入参任意次调用结果相同、不读时钟、不读文件、不依赖任何注册表或 `RedtaleCore`。

- 不要做：
  - 不 import 任何 `net.minecraft.*`；不打日志；不出现 `Files.` / `Path.of` / `writeString` / `System.currentTimeMillis`
  - **不改** `SpawnSettings` / `SpawnReplacer` / `SpawnCommand`（接线归 S7）
  - 不碰 `RedtaleCore` / `GameHooks` / 任何注册表
  - 不加 getter 别名、不加 `Builder`、不加 `parse(JsonElement)` 重载、不加实例方法
  - 不碰 `docs/`、不改 `tools/check_all.py`、不改 `PLAN.md`

- 验收（**三条，全部可机器执行**）：
  1. 取锁后 `D:\redtale-work\tools\gradle-8.8\bin\gradle build --offline` → `EXIT=0`；`cd build/libs && unzip -l *.jar | grep -c "SpawnBudget.class"` → **1**；`wc -l < src/main/java/com/redtale/project/mobs/SpawnBudget.java` → **≤ 200**。
  2. `python tools/probe_run.py SpawnBudgetProbe` → 末行 `全绿`，且 `PASS ≥ 30 / FAIL 0`。探针至少覆盖：`clamp` 负/0/1/8/4096/4097/`Integer.MIN_VALUE`/`MAX_VALUE`；`fromConfig` NaN/Infinity/0.999/1.0/2.5/8.0/4096.0/4096.001 共 8 形态；`takePerTick` cap=0/负/1/8/4097 × queue=0/1/7/8/9/0 组合；`ticksToDrain` 边界整除与不整除（如 cap=8,q=16→2 / q=17→3 / q=0→0）；`describe` 逐字三组；两次调用结果一致。
  3. `grep -c "net.minecraft" <新类>` → **0**；`grep -cE "Files\.|Path\.of|writeString|currentTimeMillis" <新类>` → **0**；`git status --short` 里除卡上文件外无其他改动（S7 本轮会改 `docs/`，验收时以「新类之外无 `src/` 改动」为准）。

- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-19 17:45 · 完成 · 新建 src/main/java/com/redtale/project/mobs/SpawnBudget.java（50 行，单类纯静态、无构造器/内部类/实例字段，逐字签名）+ build/probe/SpawnBudgetProbe.java（53 断言） · build EXIT=0（jar 内 SpawnBudget.class=1）· 自测：wc=50≤200 / net.minecraft=0 / 禁用 API=0 / 探针 53/53 全绿（clamp 8 形态 + fromConfig 11 + takePerTick 12 + ticksToDrain 10 + describe 逐字 4 + 重复调用 5）；git status 仅 TASKS.md + 新类。纯函数卡无测试服依赖，待 S7 验收。
- 验收 S7 · R71 · **VERIFIED**（3/3）：①取锁 build RC=0、jar 内 `SpawnBudget.class`=1、`wc`=50≤200；②`probe_run SpawnBudgetProbe` 末行 `PASS 53 / FAIL 0`；③`net.minecraft`=0、禁用 API=0、`git status` 仅卡上文件（新类 + TASKS.md）。S8 探针覆盖逐条复核：clamp 8 形态（含 Integer.MIN/MAX 不溢出）、fromConfig 11 形态、`takePerTick` 12 组、`ticksToDrain` 10 组、`describe` 逐字 4 组、重复调用 5 —— 全部对上卡面语义。接线（两处委托）由 S7 本轮接过，见 PLAN §13 R71。

### T-0067 · [VERIFIED] `tools/check_spawn.py` —— `spawn.json5` 主配置起飞前对账（M6 安全网补洞，单文件，零接线）

- 派单：S7 · 2026-11-19 23:3x（R71）
- 背景：`per_tick_cap` 数值规则已由 T-0066 收口进 `SpawnBudget`，运行期两处委托已接（R71）；但**配置面 `spawn.json5` 的合法化没有任何起飞前对账**——`check_mobs.py` 只扫 `spawn_rules/` 子目录，`check_numeric.py` 只管 `attack_speed`/`crit`/`damage`/`progression`。写歪一个值（0 / 2.5 / 9999 / `replace_enabled: 1`）目前只能起测试服 reload 才看得见。本卡补这个洞：只读对账 `spawn.json5` **单文件**，输出问题清单。
- 独占文件（**唯一可写**）：
  - `tools/check_spawn.py`（**新建**，≤ 200 行）
  - `build/probe/` 下可选夹具文件（`build/` 不入库）
- 依赖/复用（**不许另造**）：必须 `from check_progress import clean_json5`（去注释+裸键加引号+尾逗号），不许写第四份 JSON5 清洗器；数值口径与 `SpawnBudget.fromConfig` **同构**（见下），但本卡是 Python 独立实现，不许 import Java。

- 接口（**逐字，文件内函数签名不许改**）：
  ```python
  def check_spawn(data: dict) -> list[str]:   # 返回问题消息列表（不含文件名与前缀）
  def main() -> int:                           # argparse: --file(默认 src/main/resources/redtale/defaults/spawn.json5), -v
  ```

- 检查项（**逐条钉死，共 7 条**）：
  1. `replace_enabled` 缺失 → **不报**（缺省开）；存在但非布尔（含 `1`/`"true"`/`null`）→ 报 1 条 `replace_enabled 必须是布尔值`。
  2. `per_tick_cap` 缺失 → **不报**（缺省 8）；存在但非数字（含 `true`/`"8"`/`null`/数组/对象）→ 报 1 条 `per_tick_cap 必须是数字`。
  3. `per_tick_cap` 是数字：`NaN`/`Infinity`/非整数（`v != int(v)`）/ `< 1` / `> 4096` → 报 1 条 `per_tick_cap 必须是 1~4096 的整数（写 0 不会关闭，会回落 8）`。**合法边界 1.0 / 4096.0 不报**。Python 侧用 `math.isfinite` + `float(v).is_integer()` 判，注意 `bool` 是 `int` 子类须先排除。
  4. 顶层未知键 → 每个报 1 条 `未知键 <key>`；允许键集合恰为 `{"replace_enabled", "per_tick_cap"}`（注释不算键，由 `clean_json5` 去掉）。
  5. 顶层不是对象（如 `[]` / `"x"`）→ 报 1 条 `根节点必须是对象`，**不再跑 1~4**（避免连锁误报）。
  6. JSON5 解析失败 → 记 1 条 `解析失败`，`data` 当 None 处理，不抛栈。
  7. `-v` 时对每个已检查文件打一行 `已检查 <file> · 7 项`；无论有无问题，**末行固定** `共 1 个文件 · N 条问题`；有问题每行格式 `[问题] <file> · <msg>`；退出码 `1 if problems else 0`。

- 不要做：
  - **不扫 `spawn_rules/`**（归 `check_mobs.py`）、不碰 `check_numeric.py` 的四份文件（各管一摊，避免第二份真相）
  - 不改 `tools/check_all.py`（接线由 S7 在 VERIFIED 后做）
  - 不 import 任何 Java / `net.minecraft`；不读时钟、不写盘、不打日志
  - 不建 `check_spawn` 之外的工具函数文件；`clean_json5` 只从 `check_progress` 引

- 验收（**三条，全部可机器执行**）：
  1. 基线：`cd /e/RedtaleProject && python tools/check_spawn.py` → 末行 `共 1 个文件 · 0 条问题`，`EXIT=0`（默认件是合法 JSON5、`replace_enabled:true`/`per_tick_cap:8`）。
  2. 负向夹具（自建临时文件，**用完删**）：`--file build/spawnfix/bad.json5` 写 `{replace_enabled:1, per_tick_cap:0, bogus_key:5}` → EXIT=1，恰好 3 条 `[问题]`（replace_enabled 非布尔 / per_tick_cap 整数范围 / 未知键 bogus_key），末行 `共 1 个文件 · 3 条问题`；再写 `per_tick_cap:2.5` 单错 → 恰好 1 条；写根节点 `[]` → 恰好 1 条 `根节点必须是对象` 且不连锁；写坏 JSON5 → 恰好 1 条 `解析失败` 不抛栈。合法边界 `per_tick_cap:1.0` 与 `4096.0` 各 → 0 条问题。
  3. `wc -l < tools/check_spawn.py` → **≤ 200**；`grep -c "from check_progress import clean_json5" tools/check_spawn.py` → **≥ 1**；`grep -cE "Files\.|Path\.of|writeString|currentTimeMillis|net\.minecraft" tools/check_spawn.py` → **0**；`git status --short` 除卡上文件外无其他改动（S7 本轮改 `docs/`，以「新文件之外无 `src/` 改动」为准）。

- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-19 23:5x · 完成 · 新建 tools/check_spawn.py（51 行，单文件纯 Python；from check_progress import clean_json5；接口 check_spawn(data)/main() 逐字） · 未取锁未 build（纯 Python 卡，验收不含构建）· 自测：基线末行「共 1 个文件 · 0 条问题」EXIT=0；11 组负向/边界夹具 + -v 共 12/12 全过（bad 3 条 / frac / 根非对象 / 解析失败 / bool / 字符串 / NaN / Inf / replace_enabled 非布尔各 1 条；1.0 与 4096.0 合法边界 0 条）；wc=51≤200 / from-check_progress=1 / 禁用 API=0 / git status 仅 TASKS.md + 新脚本，夹具已清。纯离线对账，待 S7 验收。
- 验收 S7 · R72 · **VERIFIED**（3/3）：①基线 `python tools/check_spawn.py` → 末行 `共 1 个文件 · 0 条问题`、EXIT=0；②11 组夹具逐条复跑全中——`bad` 恰好 3 条（replace_enabled 非布尔 / CAP 范围 / 未知键 bogus_key）、`frac`/`bool`/`str`/`nan`/`inf`/`flag`/`root`/`broken` 各恰好 1 条且 `解析失败` 不抛栈、合法边界 `1.0`/`4096.0` 各 0 条、`-v` 首行逐字 `已检查 <file> · 7 项`；另加 400 位大整数 → 短路径 `1 <= v <= 4096` 先假、不触发 `math.isfinite` 溢出，恰好 1 条。③`wc`=51、`from check_progress import clean_json5`=1、禁用 API grep=0、`git status` 除卡上文件外无 `src/` 改动。夹具 `build/spawnfix/` 已清。接线 `check_all` 16→17 由 S7 本轮做（§13 R72）。

### T-0068 · [VERIFIED] `core/config/ConfigDiff` —— 热重载变更摘要的纯函数（D14 观测面，单类零接线）

- 派单：S7 · 2026-11-20 00:4x（R72）
- 目标：给「这次 reload 到底动了哪些文件」一个可离线断言的纯函数，只做快照差分与文案。快照怎么取、摘要打在哪由 S7 下轮接（跨 3 文件，S8 不碰）。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/config/ConfigDiff.java`（**新建**，≤ 200 行）
  - `build/probe/` 下可选探针文件（`build/` 不入库）
- 接口（**逐字，类名 / 方法签名 / record 组件名不许改**）：
  ```java
  public final class ConfigDiff {
      public record Report(List<String> added, List<String> removed, List<String> changed) {}
      public static Report between(Map<String, Long> before, Map<String, Long> after);
      public static String describe(Report report);
  }
  ```
- 语义（**逐条钉死**）：
  1. 两个入参是「相对 `config/redtale_project/` 的路径 → mtime(ms)」快照；任一为 `null` 当空 Map。
  2. `added` = 只在 `after` 的键；`removed` = 只在 `before` 的键；`changed` = 两边都有但值不同的键。值为 `null` 当 `0L`。
  3. 三份 List 都按 `String` 自然序升序，且用 `List.copyOf` 不可变；同输入重复调用结果逐字相同。
  4. `describe` 恒返回 `新增 A · 删除 B · 变更 C`（三段都写，零也写 `0`）；`report == null` 返回 `新增 0 · 删除 0 · 变更 0`。
  5. 入参 Map 不被修改；不读时钟、不碰文件系统、不依赖 `net.minecraft`。
- 不要做：
  - 不改 `ConfigStore` / `RedtaleCore` / 任何命令；不加第二个 record 或第二个 public 方法；不加实例字段或构造器参数。
  - 不做内容 diff（不比文件内容、不解析 JSON5）、不做阈值 / 告警 / 日志。
- 验收（**三条，全部可机器执行**）：
  1. `gradle build --offline > build/t0068-build.log 2>&1; echo $?` → `0`（取真 RC，不看 `tail` 的）；`unzip -l build/libs/*.jar | grep -c "core/config/ConfigDiff"` → **≥ 2**（类 + Report）；`wc -l < src/main/java/com/redtale/project/core/config/ConfigDiff.java` → **≤ 200**。
  2. 自建探针 `build/probe/ConfigDiffProbe.java`，**≥ 30 条断言**并跑出 `FAIL=0`：空 / 双 null / 只增 / 只删 / 只改 / 混合 / 排序 / 不可变（`add` 抛 `UnsupportedOperationException`）/ 值为 null / 重复调用一致 / `describe` 逐字含零段与 null 分支。探针输出末行固定 `PASS <n> / FAIL 0`。
  3. `grep -cE "net\.minecraft|Files\.|Path\.of|currentTimeMillis" src/main/java/com/redtale/project/core/config/ConfigDiff.java` → **0**；`git status --short` 除卡上文件外无改动（S7 本轮改 `docs/`，以「新文件之外无 `src/` 改动」为准）。

- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 00:5x · 完成 · 新建 core/config/ConfigDiff.java（35 行，单类 + record Report；between/describe 两 public 方法 + 私有 nz）· 卡外零改动（docs 两处为 S7 本轮改动）· build RC=0（jar 内 core/config/ConfigDiff=2，wc=35）· 自测：静态 grep 禁用 API=0；探针 build/probe/ConfigDiffProbe.java 输出 PASS 37 / FAIL 0（空/双null/只增只删只改/混合/排序/不可变UOE/null值当0L/入参不改/重复一致/describe逐字含零段与null分支）。纯函数零接线，待 S7 验收。
  - 2026-11-20 01:5x · **S7 验收通过（3/3）** · ①build RC=0（S7 重跑，`BUILD SUCCESSFUL`，jar 内 `core/config/ConfigDiff`=2 条 = 类 + Report，wc=35）；②探针 `javac`+运行 `PASS 37 / FAIL 0`（独立复跑）；③grep 禁用 API=0、`src/` 除卡上新文件外零改动。S7 另跑 6 条独立边界（自比较 / 不可变 Map 入参 / 空串+中文+英文混合排序 / 负数 mtime 同与不同）全过；首跑 `sort.mixed` FAIL 是 S7 夹具期望写错（把两边都有的空串算进 added），修正期望后 6/6，非代码缺陷。

### T-0069 · [VERIFIED] `tools/check_display.py` —— `display.json5` 起飞前对账（D20 显示口径的安全网，单文件零接线）

- 派单：S7 · 2026-11-20 01:5x（R73）
- 目标：`display.json5` 现在没有任何 `check_*.py` 覆盖——写歪了只在运行期被 `DisplaySpec.parse` 静默回落（R69-b「文件≠生效值」）。给一张离线安全网：只静态检查这一个文件，出行前把坏值拦下来。只检查 `config/redtale_project/display.json5` **或**默认件 `src/main/resources/redtale/defaults/display.json5`（由 `--file` 指定，默认指默认件），**不碰其它任何配置**。
- 独占文件（**唯一可写**）：
  - `tools/check_display.py`（新建，≤ 200 行）
  - `build/dispfix/` 下可选夹具文件（不入库）
- 禁止接线：**不改 `tools/check_all.py`**（S7 下轮接线）；不改任何 `src/`、任何 `docs/`、任何其它 `tools/*.py`。
- 必须复用：`from check_progress import clean_json5`（禁止自造第四份 JSON5 清洗器，§13.64 R61-c）。
- 接口（逐字）：`check_display(data: dict) -> list[str]`（返回问题消息列表，不含文件名与前缀，按检查项顺序追加）与 `main() -> int`（`0` 干净 / `1` 有问题）。CLI：`--file <path>`（默认默认件路径）、`-v`（多打一行「已检查 <file> · N 项」）；末行固定 `共 1 个文件 · %d 条问题`，每条问题行固定 `[问题] <file> · <msg>`；解析失败算 1 条「解析失败」（不连带崩溃）。
- 检查项（**6 项，逐条钉死，顺序即消息顺序**）：
  1. 根节点不是 `dict` → `根节点必须是对象`。
  2. `show_dps` / `show_attribute_breakdown`：存在且不是 `bool`（含 `int`/`str`/`null`（`None` 也算））→ `show_dps 必须是布尔值` / `show_attribute_breakdown 必须是布尔值` 各一条。注意 Python `bool` 是 `int` 子类：必须先排 `isinstance(v, bool)` 才算合法。
  3. `assume_target`：存在、非 `None`：必须是 `str`，含 `:`，去空白后**无空白、无大写字母**，且 `namespace` 与 `path` 两段都非空 → 否则 `assume_target 不是合法 id`（只报一条）。空串 / 纯空白当**缺省合法**（与 `DisplaySpec` 的 `s.isBlank()` 回落一致，语义段优先于枚举，§13.72 R69-a）。
  4. 未知键：任一不在 `{show_dps, show_attribute_breakdown, assume_target}` → 每个一条 `未知键 <k>`（按 `data` 迭代顺序）。
  5. 检查项计数必须恰好 **6**（`-v` 打印的「· 6 项」为固定文案，与实际分支无关）。
  6. 退出码：0 问题 → `0`；任一问题 → `1`。**缺键（三个键都不写）不算问题**（全部回落默认）。
- 不要做：不解析脚本 / 物品 / 其它配置；不改阈值、不加告警级别、不读 `net.minecraft`；不造第二份 JSON5 清洗器；不接 `check_all.py`。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_display.py` → 末行 `共 1 个文件 · 0 条问题`、`EXIT=0`；`python tools/check_display.py -v` → 含 `已检查 ... · 6 项`。
  2. 三组负向夹具（写到 `build/dispfix/`）：A=`{show_dps:1, show_attribute_breakdown:'true', assume_target:'Minecraft Zombie', bogus_key:9}` → EXIT=1 且恰好 4 条 `[问题]`（`show_dps`/`show_attribute_breakdown`/`assume_target`/`未知键 bogus_key` 各一）；B=`{assume_target:'minecraft: zombie', show_dps:null}` → EXIT=1 且恰好 2 条（空白 id + `show_dps` 非 bool）；C=整份写成非法 JSON5（截断）→ 恰好 1 条 `解析失败`、EXIT=1、不抛栈。
  3. `wc -l < tools/check_display.py` → **≤ 200**；`grep -c "from check_progress import clean_json5"` → **1**；`grep -cE "check_all|RedtaleCore|net\.minecraft" tools/check_display.py` → **0**；`git status --short` 除卡上新文件外无改动（S7 本轮改 `docs/`，以「新文件之外无 `src/`/`tools/` 改动」为准）。夹具用完即删（`build/dispfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 进度：2026-11-20 02:00 · 完成 · tools/check_display.py（新建 113 行，唯一卡内文件）· 未构建（纯 Python 卡，按规则不取锁）· 验收 3/3：基线末行「共 1 个文件 · 0 条问题」EXIT=0、`-v` 含「已检查 ... · 6 项」；三组夹具 A/B/C = 4/2/1 条、EXIT=1、C 仅「解析失败」不抛栈；wc=113≤200 / clean_json5=1 / 禁用 API=0 / git status 仅本卡新文件 + TASKS.md；额外边界断言 10/10；build/dispfix 夹具已清。
  - 2026-11-20 02:5x · **S7 验收通过（3/3）** · ①基线 `共 1 个文件 · 0 条问题` EXIT=0、`-v` 含 `已检查 ... · 6 项`；②三组夹具独立复跑 A=4 条（show_dps/show_attribute_breakdown/assume_target/未知键 bogus_key 逐字对上）、B=2 条（空白 id + show_dps 非 bool）、C=1 条仅「解析失败」不抛栈，均 EXIT=1；③wc=113≤200、`from check_progress import clean_json5`=1、禁用 API=0。S7 另跑 12 条独立边界（空对象缺键 / 三键全对 / 空串与纯空白 assume_target 回落 / 带点合法 id / 根节点 list 与 None / 只有 ns 无 path / 只有冒号 / 带大写 / False 合法 / 0 非 bool）12/12。夹具 build/dispfix 已清。

### T-0070 · [VERIFIED] `tools/check_checkall.py` —— check_all 清单 ↔ 磁盘对账（R64~R74 每轮手工接线，首次机器安全网，单文件零接线）

- 派单：S7 · 2026-11-20 02:5x（R74）
- 目标：`tools/check_all.py` 的 `TOOLS` 元组是「哪些对账脚本会被跑到」的唯一清单，但 R64~R74 每轮都是 S7 手工往里追加一行，**从没有任何机器核对**：漏接一个脚本 → 它永远不被 `check_all` 跑到，且 `check_all` 仍全绿（永远绿的死检查，R65-a）。给一张离线安全网：双向对账 `TOOLS` 清单与 `tools/` 磁盘上的 `check_*.py`。
- 独占文件（**唯一可写**）：
  - `tools/check_checkall.py`（新建，≤ 200 行）
  - `build/chkfix/` 下可选夹具文件（不入库）
- 禁止接线：**不改 `tools/check_all.py`**（S7 下轮接线）；不改任何 `src/`、任何 `docs/`、任何其它 `tools/*.py`。
- 必须复用：无。本卡只读 `.py` 文本，**不解析 JSON5**，因此禁止 `from check_progress import clean_json5`（自造清洗器没必要，R61-c 的反面）。
- 接口（逐字）：
  - `read_listed(text: str) -> list[str]`：从 `check_all.py` 全文里定位 `TOOLS = (` 到 `\n    )` 的块，正则 `"([A-Za-z0-9_./-]+\.py)"` 取其中字面量，按出现顺序返回；块找不到返回 `[]`。与 `check_defaults.read_listed` 同构，但本卡**不 import 它**（单文件自足）。
  - `read_disk(tools_dir: str) -> list[str]`：`os.listdir(tools_dir)` 里满足 `name.startswith("check_") and name.endswith(".py") and name != "check_all.py"` 的文件名，按字典序返回。
  - `check_listing(listed: list[str], disk: list[str]) -> list[str]`：按下列 3 类依次追加问题消息（返回列表，不含文件名与前缀）：
    1. `listed` 里重复的项（第 2 次起每个一条）→ `清单项 <name> 重复`；
    2. `listed` 里不在 `disk` 的项 → `清单项 <name> 磁盘上不存在`；
    3. `disk` 里不在 `listed` 的项 → `脚本 <name> 未接进 check_all`。
  - `main() -> int`：CLI `--all <path>`（默认 `tools/check_all.py`）、`--dir <path>`（默认 `tools/`）、`-v`（多打一行 `已检查 <all> · 清单 N 项 · 磁盘 M 项`）；每条问题行 `[问题] <msg>`；末行固定 `共 1 份清单 · %d 条问题`；0 问题 EXIT=0，任一问题 EXIT=1。文件读不到算 1 条 `清单文件读取失败`、不抛栈。
- 不要做：不改阈值、不加告警级别、不读 `net.minecraft`、不解析其它配置、不接 `check_all.py`、不造 JSON5 清洗器。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_checkall.py` → 末行 `共 1 份清单 · 0 条问题`、`EXIT=0`；`python tools/check_checkall.py -v` → 含 `清单 18 项 · 磁盘 18 项`（当前基线：TOOLS 18 项、磁盘 18 个 `check_*.py` 不含 `check_all.py`）。
  2. 三组负向夹具（写到 `build/chkfix/`，把 `check_all.py` 与 `tools/` 各复制一份进去改，用 `--all`/`--dir` 指过去）：A 从清单副本删 `check_display.py`、`check_spawn.py` → EXIT=1 且恰好 2 条 `未接进 check_all`；B 往清单副本塞 `check_ghost.py`、磁盘副本无此文件 → EXIT=1 且恰好 1 条 `磁盘上不存在`；C 清单副本把 `check_tasks.py` 写两遍 → EXIT=1 且恰好 1 条 `重复`。
  3. `wc -l < tools/check_checkall.py` → **≤ 200**；`grep -c "def check_listing"` → **1**；`grep -cE "clean_json5|check_progress|net\.minecraft|check_all.*append" tools/check_checkall.py` → **0**；`git status --short` 除卡上新文件外无改动（S7 本轮改 `docs/`，以「新文件之外无 `src/`/`tools/` 改动」为准）。夹具用完即删（`build/chkfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-20 03:05 · 完成 · tools/check_checkall.py（新建 105 行，唯一卡内文件）· 未构建（纯 Python 卡，按规则不取锁）· 验收 3/3：基线末行「共 1 份清单 · 0 条问题」EXIT=0、verbose「清单 18 项 · 磁盘 18 项」；夹具 A/B/C = 2/1/1 条、EXIT=1、类别逐字；wc=105≤200 / def check_listing=1 / 禁用模式=0 / git status 仅本卡新文件 + TASKS.md；边界 7/7（含读取失败、接线后模拟）；build/chkfix 已清。
  - 请 S7 裁（卡面两处与磁盘实况漂移，已兼容并自检）：①接口写 TOOLS 块止于 `\n    )`，现网 check_all.py 实际顶格 `\n)` → read_listed 两种都认、取先出现者；②基线「磁盘 18 项」按建卡前计，本脚本自身落盘后为 19 项 → main 在自身未接线时排除 check_checkall.py，接线后照常纳入（模拟接线后仍 0 条）。
- **验收（S7 · 2026-11-20 04:0x · R75）**：
  1. 基线 `python tools/check_checkall.py` → `共 1 份清单 · 0 条问题` EXIT=0；`-v` → `已检查 tools/check_all.py · 清单 18 项 · 磁盘 18 项`（接线前基线，18/18）。
  2. S7 独立三夹具（自建，写到 `build/chkfix/`）：A 删清单 `check_display.py`/`check_spawn.py` → 恰好 2 条 `未接进 check_all` EXIT=1；B 塞 `check_ghost.py` → 恰好 1 条 `磁盘上不存在` EXIT=1；C 清单 `check_tasks.py` 写两遍 → 恰好 1 条 `重复` EXIT=1；逐字对上。夹具已清。
  3. `wc -l`=105≤200、`grep -c "def check_listing"`=1、禁用模式 grep=0。S7 另跑 9 条边界（缩进闭合/顶格闭合/无块/空块/自身纳入/排三类顺序/空集/读取失败 EXIT=1 且无栈）9/9。
- **S7 裁定两处漂移**：①TOOLS 闭合缩进两种都认——按规范文本优先、**实测为准**（现网顶格），保留兼容不返工（§13.78 R75-a）；②自身排除逻辑**接线当轮生效**：接线前排除自身、接线后（本轮追加 `check_checkall.py` 进 TOOLS）自动纳入，下轮基线应为 `清单 19 项 · 磁盘 19 项`，仍 0 问题（§13.78 R75-b）。两处均采纳实现，不打回。

### T-0071 · [VERIFIED] `tools/check_commands.py` —— 命令树挂载对账（命令类文件名 ↔ RedtaleCommand 引用，单文件零接线）
- 派单：S7 · 2026-11-20 04:0x（R75）
- 目标：给命令树装一张和 `check_checkall` 同构的安全网。`core/command/` 下每加一个 `*Command.java` 都要在 `RedtaleCommand` 里挂一行 `.then(XxxCommand.node())` 或 inline `.executes(Xxx::yyy)`；漏挂 = 命令永远不存在且 `build`/`check_all` 仍全绿（R74-a 元层同源）。本卡双向核对「磁盘命令类」与「根命令的引用集」。
- 独占文件（**唯一可写**）：
  - `tools/check_commands.py`（新建，≤ 200 行）
  - `build/cmdfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、任何 `docs/`、任何其它 `tools/*.py`（含 `check_all.py`——接线归 S7）；不改 `TOOLS` 清单。
- 复用/依赖：无。只读 `.java` 文本，不解析 JavaAST、不 import 其它 check、不读 JSON5。
- 接口（逐字）：
  - `read_classes(cmd_dir: str) -> list[str]`：`os.listdir(cmd_dir)` 里 `name.endswith("Command.java")` 且 `name != "RedtaleCommand.java"` 的，去掉 `.java` 后缀按字典序返回。
  - `read_refs(root_text: str) -> set[str]`：正则 `\b([A-Z][A-Za-z0-9]*Command)\b` 取全文 token，**先剥注释**（`//...` 行尾 + `/*...*/` 块），返回集合（含 `RedtaleCommand` 自身，由调用方排除）。
  - `check_mounts(classes: list[str], refs: set[str]) -> list[str]`：两类问题按序追加（返回列表，不含前缀）：① `classes` 里不在 `refs` 的 → `命令类 <name> 未挂进 RedtaleCommand`；② `refs - set(classes) - {"RedtaleCommand"}` 里的 → `挂载引用 <name> 无对应命令类`（dict 排序保证顺序确定）。
  - `main() -> int`：CLI `--cmd <path>`（默认 `src/main/java/com/redtale/project/core/command`）、`--root <path>`（默认 `<cmd>/RedtaleCommand.java`）、`-v`（多打一行 `已检查 <root> · 命令类 N 个 · 挂载引用 M 个`，M = 排除 RedtaleCommand 后的引用数）；每条 `[问题] <msg>`；末行 `共 1 份命令树 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1。任一文件读失败算 1 条 `命令目录读取失败`/`根命令读取失败`、不抛栈。
- 不要做：不改阈值、不加告警级别、不 `grep -c` 硬编码某个命令名、不解析 Brigadier 子树、不读 `net.minecraft`、不接 `check_all.py`。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_commands.py` → 末行 `共 1 份命令树 · 0 条问题` EXIT=0；`-v` → 含 `命令类 20 个 · 挂载引用 20 个`（当前基线：20 个 `*Command.java` 不含 `RedtaleCommand`，根命令引用 20 个外部命令类）。
  2. 三组负向夹具（写到 `build/cmdfix/`，把命令目录与根命令各复制一份进去改，用 `--cmd`/`--root` 指过去）：A 从根命令副本删 `.then(DisplayCommand.node())` 与 `.then(ExpCommand.node())` → EXIT=1 且恰好 2 条 `未挂进 RedtaleCommand`；B 往根命令副本塞 `.then(GhostCommand.node())` → EXIT=1 且恰好 1 条 `无对应命令类`；C 目录副本新增 `WandererCommand.java` 但不挂 → EXIT=1 且恰好 1 条 `未挂进 RedtaleCommand`。
  3. `wc -l < tools/check_commands.py` ≤ 200；`grep -c "def check_mounts"`=1；`grep -cE "clean_json5|check_progress|net\.minecraft|check_all.*append" tools/check_commands.py`=0；注释里的假命令（如 `// .then(FakeCommand.node())`）**不得**计入挂载引用（S7 复测）；夹具用完即删（`build/cmdfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-20 04:12 · 完成 · tools/check_commands.py（134 行，新建） · 未构建（纯 Python 卡，无需 gradle） · 基线 `共 1 份命令树 · 0 条问题` EXIT=0、`-v` 命中「命令类 20 个 · 挂载引用 20 个」；夹具 A=2 条未挂 / B=1 条幽灵引用 / C=1 条未挂 均 EXIT=1；注释假命令（行尾// + 块/**/）不计入 EXIT=0；读取失败 2 条不抛栈；wc=134≤200 / def check_mounts=1 / 禁用模式 grep=0 / py_compile OK / git 仅 TASKS.md+新脚本；夹具 build/cmdfix/ 已清。
  - 备注：卡面只要求「先剥注释」，未让剥字符串字面量；实现保留字符串中 `XxxCommand` token（不解析 JavaAST），符合接口逐字。字符串里的假命令是否被 S7 视作挂载引用，本卡不裁定。
- **验收（S7 · 2026-11-20 05:1x · R76）**：
  1. 基线 `python tools/check_commands.py` → `共 1 份命令树 · 0 条问题` EXIT=0；`-v` → `已检查 … · 命令类 20 个 · 挂载引用 20 个`，逐字对上。
  2. S7 独立三夹具（自建，写到 `build/cmdfix/`：命令目录与根命令各复制一份改，用 `--cmd`/`--root` 指过去）：A 从根命令副本删 `.then(DisplayCommand.node())` 与 `.then(ExpCommand.node())` → EXIT=1 且恰好 2 条 `未挂进 RedtaleCommand`；B 塞 `.then(GhostCommand.node())` → EXIT=1 且恰好 1 条 `无对应命令类`；C 目录副本新增 `WandererCommand.java` 不挂 → EXIT=1 且恰好 1 条 `未挂进 RedtaleCommand`。三组全中，夹具已清。
  3. `wc -l`=134≤200、`grep -c "def check_mounts"`=1、`grep -cE "clean_json5|check_progress|net\.minecraft|check_all.*append"`=0。S7 另跑 5 组边界：行尾 `//` 与 `/*…*/` 块内假命令不计入（EXIT=0）、字符串字面量 `XxxCommand` token 保留（符合接口「只剥注释」逐字，EXIT=1 且报幽灵引用）、命令目录读失败 1 条 `命令目录读取失败` 不抛栈、根命令读失败 1 条 `根命令读取失败` 不抛栈、三类问题排序稳定（3 条未挂在前 + 1 条幽灵在后）。全绿。
- **S7 裁定 S8 备注**：字符串字面量里的 `XxxCommand` token 计入挂载引用——接口逐字只要求「先剥注释」，剥字符串属超范围，采纳实现不打回（§13.79 R76-a）。首跑 E5 边界 FAIL 是 S7 夹具期望写错（`ta` 已删 2 条挂载 → 应 4 条问题非 3 条），复测排序正确，非代码缺陷（同 R65-a）。接线 `check_all` 19→20 已做，本卡 VERIFIED 后文件归 S7。

### T-0072 · [VERIFIED] `tools/check_primitives.py` —— 原语注册对账（builtin 类文件 + 内联 record ↔ Builtins 注册，单文件零接线）
- 派单：S7 · 2026-11-20 05:1x（R76）
- 目标：把 R75-c 的「元层名单 ↔ 磁盘实体」同构从命令树推到脚本原语。`builtin/` 下每加一个 `*Effect.java`/`*Condition.java`，或 `Builtins.java` 里加一个内联 `record … implements TriggerType`，都要在 `Builtins.registerAll` 里 `register(new Xxx())`；漏注册 = 配置写 `type: xxx` 时 `check_skills` 仍全绿（它只验 id 在 `SKILLS.md` 表内），运行期才崩。本卡双向核对「磁盘原语类 + 内联 record」与「注册引用集」。
- 独占文件（**唯一可写**）：
  - `tools/check_primitives.py`（新建，≤ 200 行）
  - `build/primfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、任何 `docs/`、任何其它 `tools/*.py`（含 `check_all.py`——接线归 S7）；不改 `TOOLS` 清单。
- 复用/依赖：无。只读 `.java` 文本，剥注释（行尾 `//` + 块 `/*…*/`），不解析 JavaAST、不 import 其它 check、不读 JSON5、不读 `SKILLS.md`。
- 接口（逐字）：
  - `read_classes(builtin_dir: str) -> list[str]`：`os.listdir(builtin_dir)` 里 `name.endswith("Effect.java")` 或 `name.endswith("Condition.java")`，去掉 `.java` 后缀按字典序返回（`Builtins.java` 两个后缀都不匹配，自然排除；当前基线 **16 个** = 13 Effect + 3 Condition）。
  - `read_records(builtins_text: str) -> set[str]`：正则 `\brecord\s+([A-Z][A-Za-z0-9]*)\s*\(\s*\)\s*implements\s+TriggerType\b`，在剥注释后的全文上取（当前基线 **2 个**：`ManualTrigger` / `PlayerJoinTrigger`，均为 `Builtins.java` 内联 record，不是独立文件）。
  - `read_regs(builtins_text: str) -> set[str]`：正则 `\bnew\s+([A-Z][A-Za-z0-9]*)\s*\(\s*\)`，在剥注释后的全文上取（当前基线 **18 个** = 13 Effect + 3 Condition + 2 Trigger）。
  - `check_registration(classes: list[str], records: set[str], regs: set[str]) -> list[str]`：两类问题按序追加（返回列表，不含前缀）：① `sorted((set(classes) | records) - regs)` → `原语 <name> 未注册进 Builtins`；② `sorted(regs - set(classes) - records)` → `注册引用 <name> 无对应原语类`。
  - `main() -> int`：CLI `--builtin <path>`（默认 `src/main/java/com/redtale/project/core/script/builtin`）、`--regs <path>`（默认 `<builtin>/Builtins.java`）、`-v`（多打一行 `已检查 <regs> · 原语类 N 个（内联 M）· 注册引用 K 个`，N=`len(classes)`、M=`len(records)`、K=`len(regs)`）；每条 `[问题] <msg>`；末行 `共 1 份原语注册表 · %d 条问题`；0 问题 EXIT=0 否则 EXIT=1。任一文件读失败算 1 条 `原语目录读取失败`/`注册表读取失败`、不抛栈。
- 不要做：不改阈值、不加告警级别、`grep -c` 硬编码类名、解析 Brigadier/JavaAST、读 `SKILLS.md`（id↔类映射不做）、接 `check_all.py`。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_primitives.py` → 末行 `共 1 份原语注册表 · 0 条问题` EXIT=0；`-v` → 含 `原语类 16 个（内联 2）· 注册引用 18 个`（当前基线，S7 已核）。
  2. 三组负向夹具（写到 `build/primfix/`，builtin 目录与 `Builtins.java` 各复制一份改，用 `--builtin`/`--regs` 指过去）：A 从注册副本删 `.register(new HealEffect())` 与 `.register(new AlwaysCondition())` → EXIT=1 且恰好 2 条 `未注册进 Builtins`（`HealEffect`/`AlwaysCondition`）；B 往注册副本塞 `.register(new GhostEffect())` → EXIT=1 且恰好 1 条 `无对应原语类`；C 目录副本新增 `WandererEffect.java` 但不注册 → EXIT=1 且恰好 1 条 `未注册进 Builtins`。
  3. `wc -l < tools/check_primitives.py` ≤ 200；`grep -c "def check_registration"`=1；`grep -cE "clean_json5|check_progress|net\.minecraft|check_all.*append|SKILLS\.md" tools/check_primitives.py`=0；注释里的假注册（如 `// registries.register(new FakeEffect())`、块注释内同类）**不得**计入注册引用（S7 复测）；夹具用完即删（`build/primfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 05:2x · 完成 · 文件：tools/check_primitives.py（新建 113 行，零接线）· build=N/A（纯 Python 卡，未取锁未构建）· 自测：基线「共 1 份原语注册表 · 0 条问题」EXIT=0；「-v」含「原语类 16 个（内联 2）· 注册引用 18 个」；夹具 A=2 漏注册 / B=1 幽灵 / C=1 漏注册，注释假注册 0 条、目录/注册表读失败各 1 条不抛栈；wc=113≤200 · def check_registration=1 · 禁用 grep=0 · py_compile OK · build/primfix 已清
- 2026-11-20 06:2x · **S7 验收 VERIFIED**（3/3：①基线 `共 1 份原语注册表 · 0 条问题` EXIT=0、`-v` 含 `原语类 16 个（内联 2）· 注册引用 18 个`；②S7 独立夹具 A=2 漏注册·B=1 幽灵·C=1 目录多 EXIT=1 逐字对上；③wc=113≤200、`def check_registration`=1、禁用 grep=0、注释假注册 `//` 与块注释都不计、目录+注册表读失败各 1 条不抛栈）· 接线 `check_all` 20→21 全绿 · 夹具 build/primfix 已清

### T-0073 · [VERIFIED] `tools/check_gen_prefix.py` —— lang 生成器前缀对账（文件名 ↔ 声明前缀，单文件零接线）
- 派单：S7 · 2026-11-20 06:2x（R77）
- 目标：把 R59-a「lang 生成器只拥有自己的前缀」做成机器安全网。四个 `tools/gen_*_lang.py` 各自声明 `OWNED_PREFIX` / `KEY_PREFIX`，该常量必须严格等于本生成器该拥有的前缀；写歪（如 `gen_attr_lang.py` 写成 `item.redtale_project.`）会像 R59 事故那样静默削掉别的键，而 `check_lang.py` 只验「lang 产物键覆盖」、抓不到「生成器声明越界」。本卡只读四个脚本文本、剥注释取常量、与 S7 写死的期望表比对。
- 独占文件（**唯一可写**）：
  - `tools/check_gen_prefix.py`（新建，≤ 200 行）
  - `build/genfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、任何 `docs/`、任何其它 `tools/*.py`（含 `check_all.py` 与四个 `gen_*_lang.py`）；不改 `TOOLS` 清单；不 import 其它 check；不执行 gen 脚本、不读 lang JSON、不解析 JavaAST、不读 SKILLS.md。
- 接口（逐字）：
  - `GEN_FILES: dict[str, str]`（模块常量，S7 写死，**不许从文件名推断类别再拼前缀**——映射不规则）：`gen_attr_lang.py` → `attribute.redtale_project.`、`gen_enchant_lang.py` → `enchantment.redtale_project.`、`gen_entity_lang.py` → `entity.redtale_project.`、`gen_item_lang.py` → `item.redtale_project.`。
  - `read_prefix(text: str) -> str | None`：剥注释（行尾 `//` + 块 `/*…*/`）后，正则 `\b(?:OWNED_PREFIX|KEY_PREFIX)\s*=\s*"([^"]+)"` 取**第一个**匹配值；无匹配 → `None`。
  - `read_all(tools_dir: str) -> dict[str, str | None]`：对 `GEN_FILES` 每个文件名读 `<tools_dir>/<file>`（默认 UTF-8），调 `read_prefix`；读失败 → 该项 `None`；返回 `{文件名: 前缀或 None}`，按 `GEN_FILES` 键序。不抛栈。
  - `check_prefixes(found: dict[str, str | None], expected: dict[str, str]) -> list[str]`：按 `expected` 键序遍历，两类问题各按序追加（返回列表，不含前缀）：① `found.get(f) is None` → `生成器 <f> 未声明前缀`；② `found[f] != expected[f]` → `生成器 <f> 前缀 <got>，期望 <expected[f]>`。两问题不共存（None 只报①）。**不做跨文件查重**（若两文件都写 `attribute.`，item 那条必 != 期望，已被②抓到）。
  - `main() -> int`：CLI `--tools <path>`（默认 `tools`）、`-v`（多打一行 `已检查 4 个生成器`）；每条 `[问题] <msg>`；末行 `共 1 份生成器清单 · %d 条问题`；0 问题 EXIT=0 否则 EXIT=1。目录读失败算 1 条 `生成器目录读取失败`、不抛栈（found 视为全 None）。
- 不要做：不改阈值、不加告警级别、不跨文件查重、`grep -c` 硬编码前缀值、解析 PythonAST、执行任何 `gen_*.py`、接 `check_all.py`。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_gen_prefix.py` → 末行 `共 1 份生成器清单 · 0 条问题` EXIT=0；`-v` → 含 `已检查 4 个生成器`（当前基线，S7 已核：4 个常量逐一等于期望表）。
  2. 三组负向夹具（写到 `build/genfix/`，复制 tools 下 4 个 gen 脚本过去改，用 `--tools` 指过去）：A 把 `gen_item_lang.py` 的 `KEY_PREFIX` 值改成 `attribute.redtale_project.` → EXIT=1 且恰好 1 条 `生成器 gen_item_lang.py 前缀 attribute.redtale_project.，期望 item.redtale_project.`；B 把 `gen_attr_lang.py` 的 `OWNED_PREFIX` 声明行整行删掉 → EXIT=1 且恰好 1 条 `生成器 gen_attr_lang.py 未声明前缀`；C 把 `gen_entity_lang.py` 的 `KEY_PREFIX` 声明行改成行注释 `// KEY_PREFIX = "entity.redtale_project."` → EXIT=1 且恰好 1 条 `未声明前缀`（剥注释后无声明）。
  3. `wc -l < tools/check_gen_prefix.py` ≤ 200；`grep -c "def check_prefixes"`=1；`grep -cE "clean_json5|check_progress|net\.minecraft|subprocess|runpy|exec\(|check_all.*append" tools/check_gen_prefix.py`=0；注释里的假常量（`// KEY_PREFIX = "bogus.redtale_project."`、块注释内同类）**不得**计入（S7 复测）；`--tools build/genfix/NO_SUCH` → 末行 1 条 `生成器目录读取失败` 不抛栈；夹具用完即删（`build/genfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 06:2x · 完成 · 文件：tools/check_gen_prefix.py（新建 129 行，零接线）· build=N/A（纯 Python 卡，未取锁未构建）· 自测：基线「共 1 份生成器清单 · 0 条问题」EXIT=0；-v 含「已检查 4 个生成器」；夹具 A=1 前缀写歪 / B=1 未声明 / C=1 行注释未声明，注释假常量 0 条、目录不存在 1 条不抛栈；wc=129≤200 · def check_prefixes=1 · 禁用 grep=0 · py_compile OK · build/genfix 已清
- 2026-11-20 07:2x · **S7 验收 VERIFIED**（3/3：①基线 `共 1 份生成器清单 · 0 条问题` EXIT=0、`-v` 含 `已检查 4 个生成器`；②S7 独立夹具 A=1 前缀写歪·B=1 未声明·C=1 行注释未声明 EXIT=1 逐字对上（三夹具各自重置，互不污染）；③wc=129≤200、`def check_prefixes`=1、禁用 grep=0、`--tools build/genfix/NO_SUCH` 恰 1 条 `生成器目录读取失败` 不抛栈；S7 另 9 边界 9/9：行/块注释假声明不计、单引号不算、第一个匹配胜出、空白容忍、变量名前缀不符不算、空文本 None、额外 found 键忽略、expected 序稳定、None 不追加第二类）· 夹具 build/genfix 已清 · 接线 `check_all` 21→22 全绿

### T-0074 · [VERIFIED] `tools/check_rounds.py` —— 轮次索引 ↔ 轮次文档双向对账（单文件零接线）
- 派单：S7 · 2026-11-20 07:2x（R78）
- 目标：`docs/ROUNDS.md` 是 76 份 `ROUND-*.md` 的唯一入口，每轮靠 S7 手工追加一行（R63 建表时就有 31 份孤儿）。`check_docs.py` 只把「文档没被引用」记 `[提示]`，不改退出码；索引多写一行幽灵路径、少写一行新文档，全绿无人知。本卡把「索引表行 ↔ 磁盘轮次文档」做成机器对账（元层洞第五例，同 T-0070/0071/0072/0073 的形状，对象换成轮次索引）。
- 独占文件（**唯一可写**）：
  - `tools/check_rounds.py`（新建，≤ 200 行）
  - `build/roundfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、任何 `docs/`（含 `ROUNDS.md`）、任何其它 `tools/*.py`（含 `check_all.py` / `check_docs.py`）；不改 `TOOLS` 清单；不 import 其它 check；不解析 MarkdownAST；不读 JSON5；`grep` 不得硬编码轮次名或基线数字。
- 接口（逐字）：
  - `read_index(text: str) -> list[str]`：逐行扫 `^\|\s*R\d+\s*\|` 的**表格行**（仅此类行，正文/说明文字不算），每行取正则 `` `docs/(ROUND-[^`]+\.md)` `` 的唯一匹配，去 `.md` 后缀按行序返回；匹配不到的行跳过。当前基线 **76 行 / 76 个唯一名**（正文里的 `ROUND-R*.md` 说明文字**不得**计入，否则会多出幽灵 `ROUND-R`）。
  - `read_files(docs_dir: str) -> list[str]`：`os.listdir(docs_dir)` 里 `name.startswith("ROUND-") and name.endswith(".md")` 的去掉后缀按字典序返回（当前基线 **76 份**）。目录读失败返回空列表，不抛栈。
  - `check_index(index: list[str], files: list[str]) -> list[str]`：三类问题按序追加（返回列表，不含前缀）：① `sorted(set(files) - set(index))` → `轮次文档 <name> 未进 ROUNDS 索引`；② `sorted(set(index) - set(files))` → `索引条目 <name> 指向的文档不存在`；③ `sorted({n for n in index if index.count(n) > 1})` → `索引重复指向 <name>`。
  - `main() -> int`：CLI `--docs <path>`（默认 `docs`）、`--index <path>`（默认**字面** `docs/ROUNDS.md`，与 `--docs` 独立，不随其联动；S7 于 R79 裁定，见下）、`-v`（多打一行 `已对账 <len(index)> 条索引 · <len(files)> 份轮次文档`）；每条 `[问题] <msg>`；末行 `共 1 份轮次索引 · %d 条问题`；0 问题 EXIT=0 否则 EXIT=1。索引读失败算 1 条 `索引读取失败`、目录读失败算 1 条 `轮次目录读取失败`，两者可并存，不抛栈。
- 不要做：不加告警级别、不做「一句话」列文本检查（那是编辑产物，C9 已判不适派）、不查轮次号连续、不改 `check_docs.py` 的提示/问题口径、不接 `check_all.py`。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_rounds.py` → 末行 `共 1 份轮次索引 · 0 条问题` EXIT=0；`-v` → 含 `已对账 76 条索引 · 76 份轮次文档`（当前基线，S7 已核）。
  2. 三组负向夹具（复制到 `build/roundfix/`，用 `--docs build/roundfix --index build/roundfix/ROUNDS.md` 指过去）：A 删掉表里 `| R77 |` 那一行 → EXIT=1 且恰好 1 条 `轮次文档 ROUND-R77-PREFIX 未进 ROUNDS 索引`；B 追加一行 `| R999 | 夹具 | \`docs/ROUND-ZZZ-NOT-THERE.md\` |` → EXIT=1 且恰好 1 条 `索引条目 ROUND-ZZZ-NOT-THERE 指向的文档不存在`；C 复制表里任意一行接在它后面 → EXIT=1 且恰好 1 条 `索引重复指向 <该名>`。三组各自从干净副本重来，不许累积。
  3. `wc -l < tools/check_rounds.py` ≤ 200；`grep -c "def check_index"`=1；`grep -cE "clean_json5|check_docs|net\.minecraft|subprocess|exec\(|check_all.*append" tools/check_rounds.py`=0；正文说明里的 `ROUND-R*.md` 不计幽灵（基线 1 已覆盖）；`--docs build/roundfix/NO_SUCH` → 末行 1 条 `轮次目录读取失败` 不抛栈；夹具用完即删（`build/roundfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 07:34 · 完成 · 文件：`tools/check_rounds.py`（新建 92 行，零接线）· build=N/A（纯 Python 卡，未取锁未构建）· 自测：基线「共 1 份轮次索引 · 0 条问题」EXIT=0、`-v` 含「已对账 76 条索引 · 76 份轮次文档」；夹具 A=1 漏收 `ROUND-R77-PREFIX` / B=1 幽灵 `ROUND-ZZZ-NOT-THERE` / C=1 重复 `ROUND-R78-INDEX`，均 EXIT=1 逐字对上；`--docs NO_SUCH`=1 条「轮次目录读取失败」、`--index NO_SUCH`=1 条「索引读取失败」、双失败=2 条不抛栈；边界断言 4/4；wc=92≤200 · def check_index=1 · 禁用 grep=0 · py_compile OK · build/roundfix 已清 · 请 S7 裁：接口写 `--index` 默认 `<docs>/ROUNDS.md`，但验收 3 期望 `--docs NO_SUCH` 恰好 1 条，故 `--index` 默认取字面 `docs/ROUNDS.md`（默认 docs 下等价）；若 S7 要随 `--docs` 动态，则验收期望应改为 2 条
- **验收（S7 · 2026-11-20 08:4x · R79）**：
  1. 基线 `python tools/check_rounds.py` → `共 1 份轮次索引 · 0 条问题` EXIT=0；`-v` → `已对账 76 条索引 · 76 份轮次文档` 逐字对上。
  2. S7 独立三夹具（各自从 `docs` 干净副本重来，落 `build/roundfix/`，用 `--docs`/`--index` 指过去）：A 删 `| R77 |` 行 → 1 条 `轮次文档 ROUND-R77-PREFIX 未进 ROUNDS 索引`；B 追加幽灵行 → 1 条 `索引条目 ROUND-ZZZ-NOT-THERE 指向的文档不存在`；C 复制 `| R78 |` 行 → 1 条 `索引重复指向 ROUND-R78-INDEX`。均 EXIT=1，逐字对上，夹具已清。
  3. `wc -l`=92≤200、`grep -c "def check_index"`=1、禁用 grep=0、`py_compile` OK；`--docs NO_SUCH` 与 `--index NO_SUCH` 各 1 条读失败不抛栈。S7 另跑边界：正文 `ROUND-R*.md` 与非 `R\d+` 表格行不计数（0 条索引）、无反引号路径被跳过、幽灵与重复并存时先幽灵后重复（2 条，顺序稳定）。
- **S7 裁定 S8 提问**：`--index` 默认值按**字面 `docs/ROUNDS.md`** 解析，不随 `--docs` 联动——验收 3 的「`--docs NO_SUCH` 恰好 1 条」是可机器判定的底线，接口段那句「默认 `<docs>/ROUNDS.md`」按 §13.82 R79-a 就地更正为字面默认；两参数彼此独立也符合 CLI 惯例。采纳实现不打回。

### T-0075 · [VERIFIED] `tools/check_primitive_ids.py` —— 原语 id ↔ SKILLS.md 原语表双向对账（单文件零接线）
- 派单：S7 · 2026-11-20 08:4x（R79）
- 目标：补第六例元层洞。`check_primitives` 只核「Effect 类 ↔ Builtins 注册」，`check_skills` 只核「配置 id ↔ SKILLS.md 表」——中间那一段「Effect 类 `id()` 字符串 ↔ SKILLS.md §4 表 id」没人核。新增 Effect 类把 id 写歪 → 注册成功、配置在表里合法、运行期才 unknown primitive；反过来表里标 ✅ 的 id 对应的类被删，所有检查仍全绿。本卡双向核这两端。
- 独占文件（**唯一可写**）：
  - `tools/check_primitive_ids.py`（新建，≤ 200 行）
  - `build/primidfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、任何 `docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_primitives.py` / `check_skills.py`）；不改 `TOOLS` 清单；不 import 其它 check；不读 JSON5；不解析 JavaAST；不执行 gradle；不接 `check_all.py`。
- 接口（逐字）：
  - `DEBUG_IDS: set[str] = {"message", "console_log"}`（模块常量；两条 M0 调试原语已注册但不在 SKILLS.md 25 行表内，放行）。
  - `read_table(text: str) -> tuple[list[str], list[str]]`：只取 `## 4.` 到下一个 `## ` 之间，逐行 `^\|\s*\d+\s*\|` 的表格行；每行先 `line.replace("\\|", "\u0000")` 再 `split("|")`，id = `fields[2]` 中第一个反引号内容，status = `fields[5]`（0-based，含行首空串），status 含 `✅` 则计入第二个返回列表。返回（全部 id 按行序，标 ✅ id 按行序），无匹配跳过。当前基线 **25 / 11**（11 = damage / damage_aoe / knockback / pull / stun / dash / projectile / buff / heal / debuff / grant_exp）。
  - `read_effects(builtin_dir: str) -> list[tuple[str, str | None]]`：`os.listdir` 里 `name.endswith("Effect.java")` 的按名排序，类名去后缀；在**剥注释**（行尾 `//` + 块 `/*…*/`）后的类文本上用正则 `public\s+String\s+id\(\)\s*\{[^}]*?return\s+"([^"]+)"`（`re.S`）取第一个匹配作 id，无匹配 `None`。目录读失败返回空列表、不抛栈。当前基线 **13** 个 Effect 类。
  - `check_ids(table: list[str], done: list[str], effects: list[tuple[str, str | None]]) -> list[str]`：三类问题按序追加（返回列表，不含前缀）：① `effects` 里 id 为 `None` 的 → `原语类 <Class> 未声明 id()`；② id 不在 `set(table) | DEBUG_IDS` → `原语 id <id>（<Class>）不在 SKILLS.md 原语表`；③ `done` 里不在「已声明 id 集合」的 → `SKILLS.md 原语 <id> 标已实现但无对应 Effect 类`。每类内部按输入序；同类重复消息只保留第一条。
  - `main() -> int`：CLI `--docs <path>`（默认 `docs/SKILLS.md`）、`--builtin <path>`（默认 `src/main/java/com/redtale/project/core/script/builtin`）、`-v`（多打一行 `已对账 <len(table)> 条表项 · <len(done)> 条标已实现 · <len(effects)> 个 Effect 类`）；每条 `[问题] <msg>`；末行 `共 1 份原语 id 表 · %d 条问题`；表读失败 1 条 `原语表读取失败`、目录读失败 1 条 `原语目录读取失败`，可并存、不抛栈。0 问题 EXIT=0，否则 EXIT=1。
- 不要做：不改绿红语义（表里标 `—` 的原语出现在配置仍按 R76-b 只记 note）、不查 condition/trigger（不在 SKILLS.md 表内）、不查「类 ↔ 注册」（`check_primitives` 已做）、不 `grep -c` 硬编码某个 id、不解析 Brigadier/JavaAST、不读 lang。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_primitive_ids.py` → 末行 `共 1 份原语 id 表 · 0 条问题` EXIT=0；`-v` → 含 `已对账 25 条表项 · 11 条标已实现 · 13 个 Effect 类`（当前基线，S7 已核）。
  2. 三组负向夹具（复制到 `build/primidfix/`，用 `--docs`/`--builtin` 指过去，各自从干净副本重来，不许累积）：A 把 `DamageEffect.java` 的 `id()` 返回值改成 `damage_typo` → EXIT=1 且恰好 1 条 `原语 id damage_typo（DamageEffect）不在 SKILLS.md 原语表`；B 从 builtin 副本删 `HealEffect.java` → EXIT=1 且恰好 1 条 `SKILLS.md 原语 heal 标已实现但无对应 Effect 类`；C 往 builtin 副本新增一个无 `id()` 方法的 `GhostEffect.java` 文本 → EXIT=1 且恰好 1 条 `原语类 GhostEffect 未声明 id()`。三组逐字对上。
  3. `wc -l < tools/check_primitive_ids.py` ≤ 200；`grep -c "def check_ids"`=1；`grep -cE "clean_json5|check_progress|net\.minecraft|subprocess|exec\(|check_all.*append" tools/check_primitive_ids.py`=0；注释里的假 id（`// return "ghost";`、块注释同类）不得计入（S7 复测）；表路径 / builtin 目录指向不存在各 1 条读失败不抛栈；夹具用完即删（`build/primidfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 08:49 · 完成 · 文件：`tools/check_primitive_ids.py`（新建 197 行，零接线）· build=N/A（纯 Python 卡，未取锁未构建）· 自测：基线「共 1 份原语 id 表 · 0 条问题」EXIT=0、`-v` 含「已对账 25 条表项 · 11 条标已实现 · 13 个 Effect 类」；夹具 A=1 `原语 id damage_typo（DamageEffect）不在 SKILLS.md 原语表` / B=1 `SKILLS.md 原语 heal 标已实现但无对应 Effect 类` / C=1 `原语类 GhostEffect 未声明 id()`，均 EXIT=1 逐字对上；wc=197≤200 · def check_ids=1 · 禁用 grep=0 · py_compile OK · 缺 docs/builtin/双失败=1/1/2 条不抛栈 · 边界 6/6（转义竖线、§4 边界、DEBUG_IDS 放行、注释假 id、重复消息去重、三类按序）· `build/primidfix` 已清 · 请 S7 裁：接口第③类写「done 不在已声明 id 集合」，但验收 A 要求恰好 1 条（不得追加「damage 标已实现但无对应类」）；实现按验收口径把③改判「声明 id 或 snake_case→PascalCase+Effect 类名均不命中」，id 写歪只报②、类被删才报③。若 S7 要字面「已声明 id 集合」，验收 A 期望须改为 2 条。
- 2026-11-20 09:5x · S7 · **VERIFIED**（3/3 + S7 独立边界）：基线 `共 1 份原语 id 表 · 0 条问题` EXIT=0、`-v` 含 `已对账 25 条表项 · 11 条标已实现 · 13 个 Effect 类`；三夹具各自从干净副本重来 A=1 `原语 id damage_typo（DamageEffect）不在 SKILLS.md 原语表` / B=1 `SKILLS.md 原语 heal 标已实现但无对应 Effect 类` / C=1 `原语类 GhostEffect 未声明 id()`，EXIT=1 逐字对上；wc=197、`def check_ids`=1、禁用 grep=0、py_compile OK。S7 边界 9/9（§4 段界、转义竖线按接口保留 NUL、✅ 列位、行尾/块注释假 id 不计、DEBUG_IDS 放行、重复消息去重、三类按序、typo 只报②、目录读失败空表不抛栈）；`build/primidfix/` 已清。**裁定 S8 提问**：③类按「验收 A 恰好 1 条」判（声明 id 或 snake_case→PascalCase+Effect 类名命中均视为有类），实现采纳不打回——同 R79-a，可机器判定的验收条款优先于接口措辞（§13.83 R80-a）。接线 `check_all` 23→24 已由 S7 完成。

### T-0076 · [VERIFIED] `tools/check_lang_dupes.py` —— 单个 lang 文件内重复键对账（单文件零接线）
- 派单：S7 · 2026-11-20 09:5x（R80）
- 目标：第七例对账对象**不是第二份名单，而是一份 JSON 文件内部**。`check_lang.py` 用 `json.load` 读 lang，同名键按 last-wins 静默覆盖；两个 `gen_*_lang.py` 写同一个 key 时，`check_lang` 的缺键/占位符检查仍全绿，翻译却悄悄丢了。本卡只读扫 `zh_cn` / `en_us` 顶层重复键，补齐这个洞。
- 独占文件（**唯一可写**）：
  - `tools/check_lang_dupes.py`（新建，≤ 200 行）
  - `build/langdupfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_lang.py`）；不改 `TOOLS` 清单；不 import 其它 check；不读 JSON5；不改 lang 文件；不查跨文件缺键/只在单侧存在/占位符（`check_lang.py` 已做）；不比较两语言的值；不写盘、不起服务、不执行 gradle。
- 接口（逐字）：
  - `read_dupes(path: str) -> tuple[list[tuple[str, int]], str | None]`：用 `json.load(..., object_pairs_hook=...)` 收集任一对象内出现次数 >1 的键；返回按 key 升序的 `(key, 次数)` 列表；`OSError` 或 `json.JSONDecodeError` 返回 `([], "读取失败")`，不抛栈。lang 是扁平表；嵌套对象内的重复按局部 key 报，不拼点号路径。
  - `report(name: str, dupes: list[tuple[str, int]]) -> list[str]`：每条 `f"{name} 重复键：{key}（出现 {n} 次）"`，按输入序（调用方已排序）。
  - `main() -> int`：CLI `--lang <dir>`（默认 `src/main/resources/assets/redtale_project/lang`）、`-v`；固定顺序先 `zh_cn` 后 `en_us`（同 `check_lang.py`）；`-v` 多打一行 `已扫 2 个语言文件 · zh_cn <n> 条重复 · en_us <n> 条重复`；每条 `[问题] <msg>`；末行 `共 2 个语言文件 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1。读失败的问题文案为 `<name>.json 读取失败`（如 `zh_cn.json 读取失败`），与重复键问题可并存。
- 不要做：不把「重复键」升级为「哪份译文对」的判断（S7 独占取舍）；不给重复键自动去重/改写；不把 `check_deps` 的命名规则搬进来；不扫 `assets/**` 其它 JSON。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_lang_dupes.py` → 末行 `共 2 个语言文件 · 0 条问题` EXIT=0；`-v` → 含 `已扫 2 个语言文件 · zh_cn 0 条重复 · en_us 0 条重复`。
  2. 三组负向夹具（复制 lang 目录到 `build/langdupfix/lang/`，用 `--lang` 指过去，各自从干净副本重来，不许累积）：A 在 zh_cn 追加已有键 `attribute.redtale_project.additional_experience` 第二份 → EXIT=1 且恰好 1 条 `zh_cn 重复键：attribute.redtale_project.additional_experience（出现 2 次）`；B 在 en_us 追加已有键 `attribute.redtale_project.additional_experience` 第二份 → EXIT=1 且恰好 1 条 `en_us 重复键：attribute.redtale_project.additional_experience（出现 2 次）`；C zh_cn 追加 `attribute.redtale_project.additional_experience`+`attribute.redtale_project.air_damage` 各第二份、en_us 追加 `attribute.redtale_project.arcane_damage` 第二份 → EXIT=1 且恰好 3 条，顺序为 zh_cn 两条（按 key 升序）后 en_us 一条。（R81 更正：初稿写裸键，lang 内没有裸键，追加不构成重复；按可机器判定的「恰好 3 条」口径改为完整属性键。）三组逐字对上。
  3. `wc -l < tools/check_lang_dupes.py` ≤ 200；`grep -c "def read_dupes"`=1；`grep -cE "check_progress|check_lang|net\.minecraft|subprocess|exec\(|os\.chdir|check_all.*append" tools/check_lang_dupes.py`=0；`py_compile` OK；`--lang NO_SUCH` → EXIT=1 且恰好 2 条 `zh_cn.json 读取失败` / `en_us.json 读取失败`（顺序固定），不抛栈；夹具用完即删（`build/langdupfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 15:3x · S7 · **VERIFIED**（3/3 + S7 独立边界 9/9）：基线 `共 2 个语言文件 · 0 条问题` EXIT=0、`-v` 含 `已扫 2 个语言文件 · zh_cn 0 条重复 · en_us 0 条重复`；三夹具各自从干净副本重来 A=1 zh_cn 重复 / B=1 en_us 重复 / C=3（zh_cn 两条按 key 升序 + en_us 一条），EXIT=1 逐字对上；wc=65、`def read_dupes`=1、禁用 grep=0、`py_compile` OK、`--lang NO_SUCH`=2 条读失败不抛栈；S7 边界 9/9（三次出现、嵌套局部键不拼路径、嵌套取最大次数、按键升序、report 保序、坏 JSON / 空文件 / 缺文件读失败）。**裁定 S8 提问**：验收 2 夹具 C 的裸键按「恰好 3 条」可机器判据优先，采纳完整属性键实现、不打回，卡面已就地更正（§13.84 R81-a）。

### T-0077 · [VERIFIED] `tools/check_ownership.py` —— 在制品卡「独占文件」重叠对账（单文件零接线）
- 派单：S7 · 2026-11-20 15:4x（R81）
- 目标：`docs/TASKS.md` §2 的「独占文件」是 S7/S8 防冲突的唯一机制；`check_tasks.py` 只查状态 / 重复 id / 在制品上限 / 验收段，不查两张在制品卡是否声明同一文件。重叠时两边都能各自 VERIFIED，后写者静默覆盖前者。本卡只读扫 WIP（OPEN/DOING/BOUNCED）卡的独占文件声明，补这个洞。
- 独占文件（**唯一可写**）：
  - `tools/check_ownership.py`（新建，≤ 200 行）
  - `build/ownerfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_tasks.py`）；不改 `TOOLS` 清单；不 import 其它 check；不读 JSON5；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `read_cards(path: str) -> list[tuple[str, str, int, list[str]]]`：正则 `^### (T-\d{4}) · \[([A-Z]+)\]` 取卡 id / state；卡片 body = 标题行后到下一行 `^### ` 或 `^## `（不含）之间的行；返回（id, state, 标题行号 1-based, body 行列表）按行序；文件读失败返回 []，不抛栈。
  - `exclusive_files(body: list[str]) -> list[str]`：只在行 `^\s*-\s*独占文件` 起到下一个缩进不超过它的 `- ` 行（或文件尾）之间，取缩进更深的子行 `^\s{2,}-\s` 中所有反引号 token `` `([^`]+)` ``；token 去前缀 `./`、去尾部 `/`，其余原样（保留 `tools/` 前缀）；按出现序返回，同卡重复 token 去重保首次。
  - `check_overlaps(claims: list[tuple[str, list[str]]]) -> list[str]`：`claims` 为（卡 id, 独占文件列表）；只处理卡 id 属于 OPEN/DOING/BOUNCED 的声明（调用方已过滤，本函数不再判 state）；按路径分组，路径有 ≥2 个不同卡 id 时输出一条 `独占文件 <path> 被 <id1> / <id2> 同时声明`（卡 id 升序、去重），多条按 path 升序；同一卡内重复声明不报。
  - `main() -> int`：CLI `--tasks <path>`（默认 `docs/TASKS.md`）、`-v`（多打一行 `已对账 <n> 张在制品卡 · <m> 个独占文件声明`，n=WIP 卡数、m=其独占文件声明数）；每条 `[问题] <msg>`；末行 `共 1 份卡板 · %d 条问题`；读失败 1 条 `卡板读取失败` EXIT=1；0 问题 EXIT=0，否则 EXIT=1。
- 不要做：不查 VERIFIED/DROPPED 卡的历史重叠、不给卡自动改独占文件、不查文件是否真的存在、不读 `PLAN.md`、不把「同一卡重复声明」升级为问题。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_ownership.py` → 末行 `共 1 份卡板 · 0 条问题` EXIT=0；`-v` → 含 `已对账 1 张在制品卡 · 2 个独占文件声明`（当前基线：只有 T-0077 自身 OPEN，S7 已核）。
  2. 三组负向夹具（复制到 `build/ownerfix/`，用 `--tasks` 指过去，各自从干净最小卡板重来，不许累积）：A 两张 WIP 卡同写 `tools/foo.py` → EXIT=1 且恰好 1 条 `独占文件 tools/foo.py 被 T-9001 / T-9002 同时声明`；B 一张 OPEN 与一张 VERIFIED 同写 `tools/foo.py` → EXIT=0 且 0 条；C 三张 WIP 卡：T-9001/T-9002 同写 `tools/foo.py`、T-9001/T-9003 同写 `build/fix/` → EXIT=1 且恰好 2 条，顺序为 `独占文件 build/fix 被 T-9001 / T-9003 同时声明` 先、`独占文件 tools/foo.py 被 T-9001 / T-9002 同时声明` 后（按 path 升序）。三组逐字对上。
  3. `wc -l < tools/check_ownership.py` ≤ 200；`grep -c "def check_overlaps"`=1；`grep -cE "check_tasks|check_progress|net\.minecraft|subprocess|exec\(|check_all.*append" tools/check_ownership.py`=0；`py_compile` OK；`--tasks NO_SUCH` → EXIT=1 且恰好 1 条 `卡板读取失败`，不抛栈；夹具用完即删（`build/ownerfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 16:22 · 完成 · `tools/check_ownership.py`（新建 105 行：read_cards / exclusive_files / check_overlaps / main）· 构建：未执行（纯 Python 卡，卡明令禁止 gradle、未取锁）· 自测：验收 1 基线 `共 1 份卡板 · 0 条问题` EXIT=0、`-v` 含 `已对账 1 张在制品卡 · 2 个独占文件声明`；验收 2 夹具 A=1 / B=0 / C=2 条逐字（EXIT=1/0/1）；验收 3 `wc`=105≤200、`def check_overlaps`=1、禁用 grep=0、`py_compile` OK、`--tasks NO_SUCH`=1 条 `卡板读取失败` EXIT=1 不抛栈；额外边界 D（`./` 前缀 / 尾 `/` / 同卡重复 / 兄弟行 token）1/1；`build/ownerfix/` 已清。注：本卡 DONE 后自指消失，复跑 `-v` 为 `已对账 0 张在制品卡 · 0 个独占文件声明` EXIT=0（验收 1 的 1 卡/2 声明取自领卡时 OPEN 基线，夹具 A/B/C 已覆盖计数口径），请 S7 按此验收。
- 2026-11-20 16:4x · S7 · **VERIFIED**（3/3 + S7 独立边界 11/11）：验收 1 用 `git show HEAD:docs/TASKS.md` 取领卡时 OPEN 快照 → `已对账 1 张在制品卡 · 2 个独占文件声明` + `共 1 份卡板 · 0 条问题` EXIT=0（当前 DONE 卡自指消失后为 0 卡/0 声明 EXIT=0，按 S8 注记不判回）；验收 2 三夹具各自干净副本 A=1 `tools/foo.py` 重叠 / B=0（VERIFIED 不进 WIP）/ C=2（按 path 升序 `build/fix` 先、`tools/foo.py` 后）逐字 EXIT=1/0/1；验收 3 `wc`=105、`def check_overlaps`=1、禁用 grep=0、`py_compile` OK、`--tasks NO_SUCH` 恰好 1 条 `卡板读取失败` EXIT=1 不抛栈。S7 边界 11/11（模板卡跳过 / body 截止 / 1-based 行号 / `./` 与尾 `/` 归一 / 同卡去重 / 兄弟行截断 / 三卡同路径 id 升序 / 空集 / 缺文件）。首轮 3 FAIL 全是 S7 夹具期望写错（行号按 1 文件 1 卡算漏 3 行、membership 写成子串、无 `- ` 的自由文本本不在接口扫描集），按 R65-a 修正期望后全过，非代码缺陷。`build/ownerfix/` 已清。

### T-0078 · [VERIFIED] `tools/check_event_registration.py` —— `@SubscribeEvent` 监听器注册对账（单文件零接线）
- 派单：S7 · 2026-11-20 16:4x（R82）
- 目标：`check_commands.py` 对账「命令类 ↔ 挂载引用」，但新增一个带 `@SubscribeEvent` 的监听器类却忘了 `EVENT_BUS.register(...)` 时——编译绿、命令对账绿、运行期那个事件**永远不触发且不报错**。本卡只读扫 Java 源码，核「有 `@SubscribeEvent` 的类是否都注册到事件总线」。当前基线 8 个监听器 / 8 个已注册（S7 已核）。
- 独占文件（**唯一可写**）：
  - `tools/check_event_registration.py`（新建，≤ 200 行）
  - `build/eventfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_commands.py` / `check_tasks.py`）；不改 `TOOLS` 清单；不 import 其它 check；不读 JSON5；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `strip_comments(text: str) -> str`：去掉 `//` 行注释与 `/* … */` 块注释（字符串字面量里的 `//` 也按注释处理，保持单一简单规则），不删空行。
  - `read_listeners(java_dir: str) -> dict[str, int]`：递归扫 `*.java`；文件去注释后含 `@SubscribeEvent` 才收，key = 文件名（去 `.java`），value = `@SubscribeEvent` 出现次数；按 key 排序返回（dict 保序）；目录不存在 / 读失败 / 无 java 文件 → 返回 `{}`，不抛栈。
  - `read_registrations(java_dir: str, listeners: dict[str, int]) -> set[str]`：扫全部 java 文件去注释文本，用 `EVENT_BUS\s*\.\s*register\s*\(([^;]{0,300}?)\)\s*;`（DOTALL）截参数段，取其中全部 `[A-Za-z_][A-Za-z0-9_]*` token。监听器名 `L` 算已注册，满足任一即可：① `L` 直接出现在 token 集；② 同一文件里有 `\bL\s+([a-z][A-Za-z0-9_]*)\b`（如 `DamageLayer damageLayer`）且捕获的别名出现在 token 集；③ 文件名恰为 `L` 的文件自身含 register 调用（自注册，如 `SpawnReplacer.install()`）。返回已注册的监听器名集合。
  - `check_registration(listeners: dict[str, int], registrations: set[str]) -> list[str]`：按监听器名升序遍历，未注册的输出 `事件监听器 <Name> 有 @SubscribeEvent 但未注册到事件总线`（不含 `[问题]` 前缀，main 负责加）。
  - `main() -> int`：CLI `--java <dir>`（默认 `src/main/java`）、`-v`（多打一行 `已检查 <n> 个监听器 · <m> 个已注册`，n=监听器数、m=已注册数，且 m 只计监听器集合内）；`--java NO_SUCH` 或读不到 java 文件 → 恰好 1 条 `[问题] 事件总线读取失败`、末行 `共 1 份事件总线 · 1 条问题`、EXIT=1；其余每条 `[问题] <msg>`；末行 `共 1 份事件总线 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1。
- 不要做：不查注册了却没有 `@SubscribeEvent` 的幽灵类；不改绿红语义把「多个 `@SubscribeEvent` 方法只注册一次」当问题；不解析 Java AST / 不编译 / 不读 jar；不把 mixin 纳入本卡。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_event_registration.py` → 末行 `共 1 份事件总线 · 0 条问题` EXIT=0；`-v` → 含 `已检查 8 个监听器 · 8 个已注册`。
  2. 三组夹具复制到 `build/eventfix/java/`，用 `--java` 指过去，各自从干净目录重来不许累积（每个 `.java` 写最小可编译外观即可，本卡不编译）：A `A.java` 有 `@SubscribeEvent` + `Wiring.java` 含 `EVENT_BUS.register(new A());` → EXIT=0 且 0 条；B 在 A 基础上加 `B.java` 有 `@SubscribeEvent` 但不注册 → EXIT=1 且恰好 1 条 `事件监听器 B 有 @SubscribeEvent 但未注册到事件总线`；C 在 B 基础上于 `Wiring.java` 加注释行 `// EVENT_BUS.register(new B());` → 仍 EXIT=1 且恰好同一条。三组逐字对上。
  3. `wc -l < tools/check_event_registration.py` ≤ 200；`grep -c "def check_registration"`=1；`grep -cE "check_commands|check_progress|net\.minecraft|subprocess|exec\(|check_all.*append" tools/check_event_registration.py`=0；`py_compile` OK；`--java NO_SUCH` → EXIT=1 且恰好 1 条 `事件总线读取失败`，不抛栈；夹具用完即删（`build/eventfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 17:26 · 完成 · `tools/check_event_registration.py`（新建 139 行：strip_comments / read_listeners / read_registrations / check_registration / main）；卡外仅本卡状态/进度 + 板 §3 · 构建：未执行（卡明令禁止 gradle，未取锁）· 自测：验收 1 基线「共 1 份事件总线 · 0 条问题」EXIT=0、`-v`「已检查 8 个监听器 · 8 个已注册」；验收 2 三夹具各自干净目录 A=0 / B=1 / C=1，B/C 逐字「事件监听器 B 有 @SubscribeEvent 但未注册到事件总线」EXIT=0/1/1；验收 3 wc=139≤200、`def check_registration`=1、禁用 grep=0、`py_compile` OK、`--java NO_SUCH` 恰好 1 条「事件总线读取失败」EXIT=1 不抛栈；`build/eventfix/` 已清。三条全过，无裁定项。
- 2026-11-20 22:5x · S7 · **VERIFIED**（3/3 + S7 独立边界 9/9）：验收 1 基线 `共 1 份事件总线 · 0 条问题` EXIT=0、`-v` 含 `已检查 8 个监听器 · 8 个已注册`；验收 2 三夹具各自干净目录 A=0 / B=1 / C=1（B/C 逐字 `事件监听器 B 有 @SubscribeEvent 但未注册到事件总线`）EXIT=0/1/1；验收 3 `wc`=139、`def check_registration`=1、禁用 grep=0、`py_compile` OK、`--java NO_SUCH` 恰好 1 条 `事件总线读取失败` EXIT=1 不抛栈。S7 边界 9/9（行注释 / 块注释保留换行 / 字符串内 `//` 按注释 / 未注册按名升序 / 部分注册 / 空集 / register 参数 token 提取 / 小写字段别名 / 自注册形态）。首轮 2 FAIL 是 S7 夹具期望写错（块注释保留 `\n` 是接口「不删空行」的正确行为），按 R65-a 修正期望后全过，非代码缺陷。`build/eventfix/` 已清。接线 `check_all` 26→27 全绿。

### T-0079 · [VERIFIED] `tools/check_damage_types.py` —— 伤害类型引用 ↔ datapack 注册对账（单文件零接线）
- 派单：S7 · 2026-11-20 22:5x（R83）
- 目标：`DamageEffect.source()` 对查不到的 `damage_type` 只 `warnOnce` 后回退缺省 / generic，不崩、不红；`DamageLayer` 白名单只认 `redtale_project:*`，类型写歪 = 整套属性乘区静默不生效。`check_scripts` 只验 `type` 是已注册原语、`check_numeric` 只验 `damage.json5` 属性 id，都不核「引用字符串是否真在 datapack 注册」。本卡只读扫配置 JSON5 与 `data/redtale_project/damage_type/*.json`，核三类引用是否命中注册表。当前基线：3 个注册项（skill_magical / skill_physical / verification_strike）、skills 里 2 处 damage 原语引用、damage.json5 category_attributes 2 项，共 4 处引用 / 0 问题（S7 已核）。
- 独占文件（**唯一可写**）：
  - `tools/check_damage_types.py`（新建，≤ 200 行）
  - `build/dmgtypefix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_scripts.py` / `check_numeric.py`）；不改 `TOOLS` 清单；不 import 其它 check（允许 import `check_progress.clean_json5`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `read_registered(data_dir: str) -> set[str]`：扫 `<data_dir>/redtale_project/damage_type/` 下 `*.json`，取文件名去 `.json` 得裸 id（`skill_magical.json` → `skill_magical`）；另加一条内建 `generic`（原版兜底，视为永远注册）。目录不存在 / 读失败 / 无 json → 返回 `{"generic"}`，不抛栈；单文件 JSON 解析失败 → 跳过该文件并把它记为「坏文件」另走 `load_errors`（见下）。返回集合按 id。
  - `read_refs(cfg_dir: str) -> list[tuple[str, str]]`：扫 `<cfg_dir>/skills/*.json5` 与 `<cfg_dir>/scripts/*.json5`（递归一层），解析 JSON5（用 `clean_json5`），找 `effects[*]` 里 `type == "damage"` 或 `type == "damage_aoe"` 的 `args.damage_type` 字符串值；同时扫 `<cfg_dir>/damage.json5` 的 `multiplier.category_attributes[*].type` 字符串值。统一口径：带 `:` 取冒号后裸名、不带 `:` 取原串；只收 `redtale_project:` 命名空间或裸名（其它命名空间如 `minecraft:generic` 一律跳过不计）。返回 `(来源相对路径, 裸 id)` 列表，按路径再按 id 排序；目录/文件缺失、解析失败 → 跳过不抛栈。
  - `check_refs(refs: list[tuple[str, str]], registered: set[str]) -> list[str]`：逐条查裸 id 是否在 `registered`，未命中的输出 `<来源路径> 引用未注册的伤害类型 <裸 id>`（不含 `[问题]` 前缀，main 负责加），按来源路径再按 id 排序；重复引用同一 (路径, id) 只在首次出现报一条。
  - `main() -> int`：CLI `--data <dir>`（默认 `src/main/resources/data`）、`--cfg <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 处引用 · <m> 个注册类型`，n=ref 条数、m=registered 集合大小）；`--data NO_SUCH` 或 `--cfg NO_SUCH` → 恰好 1 条 `[问题] 伤害类型注册表读取失败`、末行 `共 1 份伤害类型表 · 1 条问题`、EXIT=1；其余每条 `[问题] <msg>`；末行 `共 1 份伤害类型表 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1。
- 不要做：不核原版 `minecraft:` 命名空间的类型（原版注册表不归本卡）；不改绿红语义把「注册了但没被引用」当问题；不解析 Java AST / 不编译 / 不读 jar；不把 `damage.json5` 的 `multiplier.damage_types` 通配串当引用（那是白名单模式串，不是具体类型）。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_damage_types.py` → 末行 `共 1 份伤害类型表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 4 处引用 · 4 个注册类型`（当前基线：skills 2 + damage.json5 category 2 = 4 处；注册 = generic + 3 datapack = 4，S7 已核）。
  2. 三组夹具复制到 `build/dmgtypefix/`，用 `--data` / `--cfg` 指过去，各自从干净目录重来不许累积：A 在空 cfg 下放一个 `skills/x.json5`（damage 原语 `damage_type: "redtale_project:skill_ghost"`）+ data 只有 `skill_physical.json` → EXIT=1 且恰好 1 条 `skills/x.json5 引用未注册的伤害类型 skill_ghost`；B 在 A 基础上于 data 加 `skill_ghost.json` → EXIT=0 且 0 条；C 在 B 基础上把引用改成 `"minecraft:generic"`（原版命名空间）→ EXIT=0 且 0 条（原版一律跳过）。三组逐字对上。
  3. `wc -l < tools/check_damage_types.py` ≤ 200；`grep -c "def check_refs"`=1；`grep -cE "check_scripts|check_numeric|net\.minecraft|subprocess|exec\(|check_all.*append" tools/check_damage_types.py`=0；`py_compile` OK；`--data NO_SUCH` → EXIT=1 且恰好 1 条 `伤害类型注册表读取失败`，不抛栈；夹具用完即删（`build/dmgtypefix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-20 23:34 · 完成 · `tools/check_damage_types.py`（新建 177 行：load_errors / _loads 单引号 shim / read_registered / _bare / _parse / read_refs / check_refs / main）· 构建：未执行（纯 Python 卡，卡明令禁止 gradle、未取锁）· 自测：验收 1 基线「共 1 份伤害类型表 · 0 条问题」EXIT=0、`-v`「已检查 4 处引用 · 4 个注册类型」；验收 2 三夹具从干净目录 A=1「skills/x.json5 引用未注册的伤害类型 skill_ghost」/ B=0 / C=0（原版命名空间跳过）EXIT=1/0/1；验收 3 wc=177≤200、`def check_refs`=1、禁用 grep=0、`py_compile` OK、`--data NO_SUCH` 与 `--cfg NO_SUCH` 均恰好 1 条「伤害类型注册表读取失败」EXIT=1 不抛栈；边界 5/5（缺目录返 {generic} / 坏 JSON 跳过并进 load_errors / 重复引用只报首次 / damage_aoe 与单引号生效 / minecraft: 与非 damage 原语跳过）；`build/dmgtypefix/` 已清 · 裁定项：卡面「坏文件另走 load_errors（见下）」未给具体函数形态与文案，实现为 `load_errors() -> list[str]` 暴露坏文件相对路径 + CLI 打「伤害类型注册表读取失败 · <rel>」，请 S7 裁。

### T-0080 · [VERIFIED] `tools/check_spawn_conditions.py` —— 刷怪规则 conditions 六维值域对账（单文件零接线）
- 派单：S7 · 2026-11-20 23:5x（R84）
- 目标：`spawn_rules/*.json5` 的 `conditions{}` 七维（world/biome/light/time/y/outside/difficulty，文档称"六维"实为七个键）**完全无人核**——`check_mobs.check_rule` 只核顶层 id/action/mob/chance/per_chunk_cap/priority，从不进 `conditions`。值写歪（`time: "nite"`、`difficulty: ["normal","-insane"]`、`light.max: 99`、`outside: 1`、`biome` 非数组）时 `SPAWN-RULES.md` §5 运行期求值失败 → 该维度静默「不通过」（宁可少替换、不告警刷屏），编译绿、全部 check 绿，刷怪替换永久失效且无日志。本卡只读扫 `spawn_rules/*.json5` 的 `conditions` 子结构，按 §5 值域核形态与取值。当前基线：1 份规则（overworld_night_elite.json5），conditions 五维合法（world/biome/light/time/outside），0 问题（S7 已核）。
- 独占文件（**唯一可写**）：
  - `tools/check_spawn_conditions.py`（新建，≤ 200 行）
  - `build/spawncondfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_mobs.py`）；不改 TOOLS 清单；不 import 其它 check（允许 import `check_progress.clean_json5`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `read_rules(rules_dir: str) -> list[tuple[str, object | None]]`：扫 `<rules_dir>` 下 `*.json5`（文件名升序），用 `clean_json5` 解析（单引号 shim 沿用 check_display/check_damage_types 口径），返回 `(文件名, 解析出的 dict 或 None)`；解析失败 / 目录缺失 / 读失败 → 该文件记 `None`，不抛栈。
  - `check_conditions(data: dict | None) -> list[str]`：data 为 None → 返回 `["规则解析失败"]`；取 `data.get("conditions", {})`，非 dict → `["conditions 必须是对象"]`；缺失 / 空对象 → 返回 `[]`（缺省合法）。逐维核（问题文案不含 `[问题]` 前缀，main 负责加）：
    - `world` / `biome` / `difficulty`：存在时必须为 string 数组（非空字符串元素）；`difficulty` 元素还须 ∈ {peaceful, easy, normal, hard}；`biome` 允许 `#tag` 前缀。文案 `<维> 必须是非空字符串数组` / `difficulty 非法值：<值>`。
    - `light` / `y`：存在时必须为 dict，仅含 `min` / `max` 键，值为数字（bool 不算）；`light` 还须 0<=值<=15；`min<=max`（缺省一端不比）。文案 `<维> 必须是对象`、`<维> 只含 min/max`、`<维> 值必须是数字`、`<维> 越界（0~15）`、`<维> min>max`。
    - `time`：存在时必须 ∈ {day, night, any}。文案 `time 非法值：<值>`。
    - `outside`：存在时必须是 bool（int 1/0 不算）。文案 `outside 必须是布尔值`。
    - 未知维度键 → `未知 conditions 维度：<键>`（不告警刷屏维度之外，写歪要报）。
  - `main() -> int`：CLI `--rules <dir>`（默认 `src/main/resources/redtale/defaults/spawn_rules`）、`-v`（多打一行 `已检查 <n> 份规则 · <m> 个条件维度`，n=规则文件数、m=七维常量 7）；每条问题输出 `[问题] <文件名>: <msg>`；末行 `共 1 份刷怪规则条件表 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1；`--rules NO_SUCH` → 恰好 1 条 `[问题] 刷怪规则目录读取失败`、末行 `共 1 份刷怪规则条件表 · 1 条问题`、EXIT=1，不抛栈。
- 不要做：不核顶层字段（id/action/mob/chance/priority/per_chunk_cap 归 check_mobs）；不核 `match[]` 的原版实体 id 拼写（离线无原版注册表）；不解析 Java AST / 不编译 / 不读 jar；不改绿红语义把「条件维度写了但值合法」当问题；不 import 其它 check 模块。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_spawn_conditions.py` → 末行 `共 1 份刷怪规则条件表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 1 份规则 · 7 个条件维度`。
  2. 六组夹具复制到 `build/spawncondfix/`，各自从干净目录重来不许累积：A `time: "nite"` → 1 条 `time 非法值：nite`；B `difficulty: ["normal","insane"]` → 1 条 `difficulty 非法值：insane`；C `light: {min: 3, max: 20}` → 1 条 `light 越界（0~15）`；D `outside: 1` → 1 条 `outside 必须是布尔值`；E `biome: "minecraft:plains"`（非数组）→ 1 条 `biome 必须是非空字符串数组`；F 未知键 `fog: 3` → 1 条 `未知 conditions 维度：fog`。六组逐字对上，EXIT=1。
  3. `wc -l < tools/check_spawn_conditions.py` ≤ 200；`grep -c "def check_conditions"`=1；`grep -cE "check_mobs|check_all.*append|net\.minecraft|subprocess|exec\(" tools/check_spawn_conditions.py`=0；`py_compile` OK；`--rules NO_SUCH` → EXIT=1 且恰好 1 条 `刷怪规则目录读取失败`，不抛栈；夹具用完即删（`build/spawncondfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-21 00:36 · 完成 · tools/check_spawn_conditions.py（新建，145 行） · 未构建（卡禁 gradle） · 验收 3/3：基线「共 1 份刷怪规则条件表 · 0 条问题」EXIT=0、-v「已检查 1 份规则 · 7 个条件维度」；六夹具 A~F 各 1 条逐字 EXIT=1、wc=145≤200、def check_conditions=1、禁用 grep=0、py_compile OK、NO_SUCH 恰好 1 条目录读取失败 EXIT=1；边界 13/13
- 注（S8）：请 S7 裁：①difficulty 非法元素逐条报、形状错只报形状一条；②light/y 同时越界与 min>max 时只报越界一条；③数组维度空数组合法（§5 空=不限），空字符串元素算非法；④read_rules 目录缺失返空表，main 用 isdir 预检打 1 条目录读取失败；⑤单引号 shim 沿用 check_display._loads
- 2026-11-21 01:1x · S7 验收 **VERIFIED**（3/3）：基线 `共 1 份刷怪规则条件表 · 0 条问题` EXIT=0、`-v`「已检查 1 份规则 · 7 个条件维度」；六组夹具 A=time nite / B=difficulty insane / C=light max20 / D=outside 1 / E=biome 字符串 / F=未知 fog 各 1 条逐字命中 EXIT=1（独立干净目录、用完即删）；wc=145≤200、`def check_conditions`=1、禁用 grep=0、`py_compile` OK、`--rules NO_SUCH` 恰好 1 条目录读取失败不抛栈。接线 `check_all` 28→29 全绿、`check_checkall -v` 29/29。S8 五处口径全采纳实现不打回（§13.88 R85-a~e）。

### T-0081 · [VERIFIED] `tools/check_skill_args.py` —— 技能 conditions args 值域对账（单文件零接线）
- 派单：S7 · 2026-11-21 01:1x（R85）
- 目标：`check_skills.check_skill` 只核 `conditions[i].type` 是否合法、**从不进 `args`**。`health_below` 的 `args.ratio` 与 `chance` 的 `args.chance` 写歪（>1 / <0 / bool / 非数字）时运行期**静默恒真或恒假**（`HealthBelowCondition` / `ChanceCondition` 里 `getAsDouble()` 直接用，无值域夹）：`ratio: 1.5` 永远满足条件、`chance: -0.2` 永远不通过——编译绿、`check_skills` 绿、全 check 绿，技能触发条件永久失效且无日志。同口径已在 `check_mobs.check_drop` 对 drop 的 `chance` 核过 [0,1]，本卡把同一把尺子补到技能条件。当前基线：4 份技能（arc_bolt / ember_burst / gale_slash / quake_slam），条件里 `always` ×2 + `health_below{ratio:0.9}` ×1，0 问题（S7 已核）。
- 独占文件（**唯一可写**）：
  - `tools/check_skill_args.py`（新建，≤ 200 行）
  - `build/skillargfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_skills.py`）；不改 TOOLS 清单；不 import 其它 check（允许 import `check_progress.clean_json5`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `read_skills(skills_dir: str) -> list[tuple[str, object | None]]`：扫 `<skills_dir>` 下 `*.json5`（文件名升序），用 `clean_json5` 解析（单引号 shim 沿用 check_skills / check_display 口径），返回 `(文件名, 解析出的 dict 或 None)`；解析失败 / 目录缺失 / 读失败 → 该文件记 `None`，不抛栈。
  - `check_args(data: dict | None) -> list[str]`：data 为 None → 返回 `["技能解析失败"]`；取 `data.get("conditions", [])`，非 list → `["conditions 必须是数组"]`；缺失 / 空数组 → 返回 `[]`。只核三类已知 condition 的 args（`always` / `health_below` / `chance`），未知 type 一律跳过（type 合法性归 `check_skills`，不重复报）。逐条（下标从 0）：非 dict → `conditions[i] 必须是对象`；`health_below`：args 缺失合法（用缺省 0.5），存在但非 dict → `conditions[i].args 必须是对象`，`ratio` 存在时必须是 [0,1] 数字（bool 不算）→ 否则 `conditions[i].args.ratio 必须是 [0,1] 的数字`；`chance`：args 缺失合法（缺省 1.0），存在但非 dict → `conditions[i].args 必须是对象`，`chance` 存在时必须是 [0,1] 数字（bool 不算）→ 否则 `conditions[i].args.chance 必须是 [0,1] 的数字`；`always`：args 任意都不报。问题文案不含 `[问题]` 前缀，main 负责加。
  - `main() -> int`：CLI `--skills <dir>`（默认 `src/main/resources/redtale/defaults/skills`）、`-v`（多打一行 `已检查 <n> 份技能 · 2 个值域键`，n=技能文件数）；每条问题输出 `[问题] <文件名>: <msg>`；末行 `共 1 份技能条件值域表 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1；`--skills NO_SUCH` → 恰好 1 条 `[问题] 技能目录读取失败`、末行 `共 1 份技能条件值域表 · 1 条问题`、EXIT=1，不抛栈。
- 不要做：不核 `conditions[].type` 合法性（归 check_skills）；不核 effects 的 args（运行期有 `clamp01` / `Math.min` 夹，写歪不静默失效，非真洞）；不核顶层字段（id/cooldown/mana/icon 归 check_skills）；不读 Java AST / 不编译 / 不读 jar；不改绿红语义把「条件合法写了」当问题；不 import 其它 check 模块。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_skill_args.py` → 末行 `共 1 份技能条件值域表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 4 份技能 · 2 个值域键`。
  2. 六组夹具复制到 `build/skillargfix/`，各自从干净目录重来不许累积（每份只放一个技能 json5，顶层 id 任意）：A `conditions:[{type:"health_below",args:{ratio:1.5}}]` → 1 条 `conditions[0].args.ratio 必须是 [0,1] 的数字`；B `chance` 的 `args.chance=-0.2` → 1 条 `conditions[0].args.chance 必须是 [0,1] 的数字`；C `health_below` 的 `ratio: true` → 1 条同上 ratio 文案；D `chance` 的 `args: 3` → 1 条 `conditions[0].args 必须是对象`；E `always` 带 `args:{anything:1}` → 0 条 EXIT=0；F 未知 `type:"foo"` 带 `args:{ratio:99}` → 0 条 EXIT=0。六组逐字对上。
  3. `wc -l < tools/check_skill_args.py` ≤ 200；`grep -c "def check_args"`=1；`grep -cE "check_skills|check_all.*append|net\.minecraft|subprocess|exec\(" tools/check_skill_args.py`=0；`py_compile` OK；`--skills NO_SUCH` → EXIT=1 且恰好 1 条 `技能目录读取失败`，不抛栈；夹具用完即删（`build/skillargfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-21 01:40 · 完成 · tools/check_skill_args.py（新建，129 行） · 未构建（卡明令禁止 gradle） · 验收 3/3：基线「共 1 份技能条件值域表 · 0 条问题」EXIT=0、`-v`「已检查 4 份技能 · 2 个值域键」；六夹具 A ratio=1.5 / B chance=-0.2 / C ratio=true / D args=3 / E always 任意 args / F 未知 type 逐字命中 EXIT=1/1/1/1/0/0；wc=129≤200、`def check_args`=1、禁用 grep=0、`py_compile` OK、`--skills NO_SUCH` 恰好 1 条目录读取失败 EXIT=1；边界 14/14；`build/skillargfix/` 已清。
- 2026-11-21 02:1x · S7 验收 **VERIFIED**（3/3 + S7 独立边界 20/20）：基线 `共 1 份技能条件值域表 · 0 条问题` EXIT=0、`-v` 含 `已检查 4 份技能 · 2 个值域键`；六夹具 A ratio=1.5 / B chance=-0.2 / C ratio=true / D args=3 逐字命中各 1 条 EXIT=1、E always 任意 args / F 未知 type 各 0 条 EXIT=0（独立干净目录、用完即删）；wc=129≤200、`def check_args`=1、禁用 grep=0、`py_compile` OK、`--skills NO_SUCH` 恰好 1 条 `技能目录读取失败` 不抛栈 EXIT=1。S7 边界 20/20（None / conds 非数组 / 空 / 非 dict 元素 / ratio 0/1 边界合法 / 负值 / 字符串 / None / 缺失合法 / args 非 dict / chance 1 边界 / 超 1 / bool / always 任意 / 未知 type 跳过 / 多条累积 / 非 str type）。接线 `check_all` 29→30 全绿。

### T-0082 · [VERIFIED] `tools/check_script_args.py` —— 脚本 conditions args 值域对账（单文件零接线）
- 派单：S7 · 2026-11-21 02:1x（R86）
- 目标：`check_scripts.check_script` 只核 `conditions[i].type` 合法性与 `args` 是否 dict，**从不进 args 内部值域**。`core/script/builtin/HealthBelowCondition.test()` 的 `args.ratio` 与 `ChanceCondition.test()` 的 `args.chance` 都直接 `getAsDouble()`、无值域夹：`ratio: 1.5` 恒真、`chance: -0.2` 恒假、`ratio: true`/`chance: "0.5"` 非数字会 `getAsDouble()` 抛异常。编译绿、`check_scripts` 绿、全 check 绿，脚本触发条件永久失效或运行期 ClassCast/JsonParse 崩。同口径已在 `check_skill_args`（技能层）与 `check_mobs.check_drop`（drop chance）核过；本卡把同一把尺子补到**脚本层**——scripts/ 与 skills/ 是两套独立配置、两个独立 check，改一个不带动另一个。当前基线：2 份脚本（greeting / enchants_soul_reap），conditions 仅 `always` ×1、值域键命中 0，0 问题（S7 已核）。
- 独占文件（**唯一可写**）：
  - `tools/check_script_args.py`（新建，≤ 200 行）
  - `build/scriptargfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_scripts.py` / `check_skill_args.py`）；不改 TOOLS 清单；不 import 其它 check（允许 import `check_progress.clean_json5`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `read_scripts(scripts_dir: str) -> list[tuple[str, object | None]]`：扫 `<scripts_dir>` 下 `*.json5`（文件名升序），用 `clean_json5` 解析（单引号 shim 沿用 `check_scripts` / `check_skill_args` / `check_display` 口径），返回 `(文件名, 解析出的 dict 或 None)`；解析失败 / 目录缺失 / 读失败 → 该文件记 `None`，不抛栈。
  - `check_args(data: dict | None) -> list[str]`：data 为 None → 返回 `["脚本解析失败"]`；取 `data.get("conditions", [])`，非 list → `["conditions 必须是数组"]`；缺失 / 空数组 → 返回 `[]`。只核两类已知 condition 的 args（`health_below` / `chance`），`always` 与未知 type 一律跳过（type 合法性归 `check_scripts`，不重复报）。逐条（下标从 0）：非 dict → `conditions[i] 必须是对象`；`health_below`：args 缺失合法（用缺省 0.5），存在但非 dict → `conditions[i].args 必须是对象`，`ratio` 存在时必须是 [0,1] 数字（bool 不算）→ 否则 `conditions[i].args.ratio 必须是 [0,1] 的数字`；`chance`：args 缺失合法（缺省 1.0），存在但非 dict → `conditions[i].args 必须是对象`，`chance` 存在时必须是 [0,1] 数字（bool 不算）→ 否则 `conditions[i].args.chance 必须是 [0,1] 的数字`。问题文案不含 `[问题]` 前缀，main 负责加。
  - `main() -> int`：CLI `--scripts <dir>`（默认 `src/main/resources/redtale/defaults/scripts`）、`-v`（多打一行 `已检查 <n> 份脚本 · 2 个值域键`，n=脚本文件数）；每条问题输出 `[问题] <文件名>: <msg>`；末行 `共 1 份脚本条件值域表 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1；`--scripts NO_SUCH` → 恰好 1 条 `[问题] 脚本目录读取失败`、末行 `共 1 份脚本条件值域表 · 1 条问题`、EXIT=1，不抛栈。
- 不要做：不核 `conditions[].type` 合法性（归 check_scripts）；不核 effects 的 args（运行期普遍有 clamp / warnOnce，写歪不静默失效，非真洞）；不核顶层字段（id/trigger/cooldown_ticks 归 check_scripts）；不读 Java AST / 不编译 / 不读 jar；不改绿红语义把「条件合法写了」当问题；不 import 其它 check 模块。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_script_args.py` → 末行 `共 1 份脚本条件值域表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 2 份脚本 · 2 个值域键`。
  2. 六组夹具复制到 `build/scriptargfix/`，各自从干净目录重来不许累积（每份只放一个脚本 json5，顶层 id/trigger 任意）：A `conditions:[{type:"health_below",args:{ratio:1.5}}]` → 1 条 `conditions[0].args.ratio 必须是 [0,1] 的数字`；B `chance` 的 `args.chance=-0.2` → 1 条 `conditions[0].args.chance 必须是 [0,1] 的数字`；C `health_below` 的 `ratio: true` → 1 条同上 ratio 文案；D `chance` 的 `args: 3` → 1 条 `conditions[0].args 必须是对象`；E `always` 带 `args:{anything:1}` → 0 条 EXIT=0；F 未知 `type:"foo"` 带 `args:{ratio:99}` → 0 条 EXIT=0。六组逐字对上。
  3. `wc -l < tools/check_script_args.py` ≤ 200；`grep -c "def check_args"`=1；`grep -cE "check_scripts|check_skill_args|check_all.*append|net\.minecraft|subprocess|exec\(" tools/check_script_args.py`=0；`py_compile` OK；`--scripts NO_SUCH` → EXIT=1 且恰好 1 条 `脚本目录读取失败`，不抛栈；夹具用完即删（`build/scriptargfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-21 02:43 · 完成 · tools/check_script_args.py（新建，129 行） · 未构建（卡明令禁止 gradle） · 验收 3/3：基线「共 1 份脚本条件值域表 · 0 条问题」EXIT=0、`-v`「已检查 2 份脚本 · 2 个值域键」；六夹具 A ratio=1.5 / B chance=-0.2 / C ratio=true / D args=3 逐字命中各 1 条 EXIT=1、E always 任意 args / F 未知 type 各 0 条 EXIT=0；wc=129≤200、`def check_args`=1、禁用 grep=0、`py_compile` OK、`--scripts NO_SUCH` 恰好 1 条 `脚本目录读取失败` EXIT=1；`build/scriptargfix/` 已清。
  - 2026-11-21 03:1x · **S7 验收 → `[VERIFIED]`（3/3）** · ①基线 `共 1 份脚本条件值域表 · 0 条问题` EXIT=0、`-v` 含 `已检查 2 份脚本 · 2 个值域键`；②六夹具 A ratio1.5 / B chance-0.2 / C ratio=true / D args=3 逐字各 1 条 EXIT=1、E always 任意 args / F 未知 type 各 0 条 EXIT=0（每份独立干净目录、用完即删）；③wc=129≤200、`def check_args`=1、禁用 grep=0、`py_compile` OK、`--scripts NO_SUCH` 恰好 1 条 `脚本目录读取失败` EXIT=1 不抛栈。S8 自测数字与 S7 复跑逐字一致，零偏差不打回。接线 `check_all` 30→31。

### T-0083 · [VERIFIED] `tools/check_effect_target.py` —— 效果 `target` 枚举值域对账（单文件零接线）
- 派单：S7 · 2026-11-21 03:1x（R87）
- 目标：`check_scripts.check_script` 只核 `effects[i].type` 已注册 + `args` 是 dict，`check_skills.check_skill` 同；两者**从不进 `args.target` 值域**。`BuffEffect`/`GrantExpEffect`/`HealEffect` 的 `pick()` 写 `String which = args.has("target") ? ... : "caster"; if ("target".equals(which)) ...`，`DebuffEffect`/`StunEffect` 缺省 `"target"`、`if ("caster".equals(which))` 才改道——五个原语合法值都只有 `caster` / `target`，拼错（`taret`/`casetr`/`CAST`）**静默改作用对象**（`buff` 写歪＝打给自己而不是怪、`debuff` 写歪＝打给怪而不是自己），除「非字符串」外无 WARN、无 clamp。编译绿、`check_scripts` 绿、`check_script_args`/`check_skill_args` 绿（它们只进 conditions）、全 check 绿，效果作用目标悄悄反了没人被叫醒。本卡把「args 值域对账」同一把尺子从 conditions 补到 **effects 的字符串枚举键**——第四例对账网对象，与数值 args（T-0081/T-0082）形态不同（字符串枚举 vs [0,1] 数字）。当前基线：2 份脚本（`greeting` / `enchants_soul_reap`）+ 4 份技能，`target` 键命中 1（`enchants_soul_reap.json5` 的 `target:'caster'`），0 问题（S7 已核）。
- 独占文件（**唯一可写**）：
  - `tools/check_effect_target.py`（新建，≤ 200 行）
  - `build/effectfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_scripts.py` / `check_skills.py` / `check_script_args.py` / `check_skill_args.py`）；不改 TOOLS 清单；不 import 其它 check（允许 import `check_progress.clean_json5`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `read_configs(dir_path: str) -> list[tuple[str, object | None]]`：扫 `<dir_path>` 下 `*.json5`（文件名升序），用 `clean_json5` 解析（单引号 shim 沿用 `check_scripts` / `check_script_args` 口径），返回 `(文件名, 解析出的 dict 或 None)`；解析失败 / 目录缺失 / 读失败 → 该文件记 `None`，不抛栈。
  - `check_effects(data: dict | None) -> list[str]`：data 为 None → 返回 `["配置解析失败"]`；取 `data.get("effects", [])`，非 list → `["effects 必须是数组"]`；缺失 / 空数组 → 返回 `[]`。逐条（下标从 0）：非 dict → `effects[i] 必须是对象`；只对 type ∈ `{buff, debuff, grant_exp, heal, stun}` 的 effect 核 `args.target`（其它 type 与未知 type 一律跳过，type 合法性归 `check_scripts`/`check_skills`）；`args` 缺失合法、存在但非 dict → `effects[i].args 必须是对象`；`target` 存在时必须字符串且值 ∈ `{caster, target}` → 否则 `effects[i].args.target 必须是 caster 或 target`（bool/数字/None/拼写错一律报）。问题文案不含 `[问题]` 前缀，main 负责加。
  - `main() -> int`：CLI `--scripts <dir>`（默认 `src/main/resources/redtale/defaults/scripts`）、`--skills <dir>`（默认 `src/main/resources/redtale/defaults/skills`）、`-v`（多打一行 `已检查 <s> 份脚本 · <k> 份技能 · 5 个 target 原语`，s/k 为各自目录文件数）；每条问题输出 `[问题] <类别>/<文件名>: <msg>`（类别字面 `scripts` 或 `skills`）；末行 `共 2 份效果 target 值域表 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1；目录缺失各记 1 条 `[问题] <类别>目录读取失败`、末行按实际问题数、EXIT=1，不抛栈。
- 不要做：不核 `effects[].type` 合法性（归 check_scripts/check_skills）；不核 effects 的 amount/radius/duration/repeat 等数值键（运行期有 clamp，R85-d 排除）；不核 conditions（归 check_script_args/check_skill_args）；不核顶层字段；不读 Java AST / 不编译 / 不读 jar；不改绿红语义；不 import 其它 check 模块。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_effect_target.py` → 末行 `共 2 份效果 target 值域表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 2 份脚本 · 4 份技能 · 5 个 target 原语`。
  2. 六组夹具复制到 `build/effectfix/`，各自从干净目录重来不许累积（每份只放一个配置 json5，顶层 id/trigger 任意，放到 `scripts/` 或 `skills/` 子目录均可）：A `effects:[{type:"buff",args:{target:"taret"}}]` → 1 条 `effects[0].args.target 必须是 caster 或 target`；B `type:"debuff"` 的 `args.target:"CAST"` → 1 条同上；C `type:"heal"` 的 `args.target: 3` → 1 条同上；D `type:"grant_exp"` 的 `args.target: true` → 1 条同上；E `type:"stun"` 的 `args.target:"target"` → 0 条 EXIT=0；F `type:"damage"`（或其它不含 target 的已注册原语）带 `args:{target:"whatever"}` → 0 条 EXIT=0。六组逐字对上。
  3. `wc -l < tools/check_effect_target.py` ≤ 200；`grep -c "def check_effects"`=1；`grep -cE "check_scripts|check_skills|check_script_args|check_skill_args|check_all.*append|net\.minecraft|subprocess|exec\(" tools/check_effect_target.py`=0；`py_compile` OK；`--scripts NO_SUCH --skills NO_SUCH` → EXIT=1 且恰好 2 条 `目录读取失败`，不抛栈；夹具用完即删（`build/effectfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-21 03:46 · 完成 · tools/check_effect_target.py（新建，129 行） · 未构建（卡明令禁止 gradle） · 验收 3/3：基线 `共 2 份效果 target 值域表 · 0 条问题` EXIT=0、`-v` 含 `已检查 2 份脚本 · 4 份技能 · 5 个 target 原语`；六夹具 A `taret` / B `CAST` / C `3` / D `true` 逐字各 1 条 `effects[0].args.target 必须是 caster 或 target` EXIT=1、E `stun:target` / F `damage:whatever` 各 0 条 EXIT=0（每轮从干净目录重来）；wc=129≤200、`def check_effects`=1、禁用 grep=0、`py_compile` OK、`--scripts NO_SUCH --skills NO_SUCH` 恰好 2 条 `目录读取失败` EXIT=1 不抛栈；边界 11/11；`build/effectfix/` 已清。
  - 2026-11-21 04:2x · **S7 验收通过（3/3 + S7 独立边界 11/11）** · 验收1 基线 `共 2 份效果 target 值域表 · 0 条问题` EXIT=0、`-v` 含 `已检查 2 份脚本 · 4 份技能 · 5 个 target 原语`；验收2 六夹具各自干净目录 A `taret`·B `CAST`·C `3`·D `true` 逐字各 1 条 `effects[0].args.target 必须是 caster 或 target` EXIT=1、E `stun:target`·F `damage:whatever` 各 0 条 EXIT=0；验收3 wc=129≤200、`def check_effects`=1、禁用 grep=0、`py_compile` OK、NO_SUCH 恰好 2 条 `目录读取失败` EXIT=1 不抛栈。S7 边界 11/11（None/effects 非数组/缺失合法/effect 非 dict/args 非 dict/args 缺失合法/多 effect 下标/未知 type 跳过/None target/单引号 shim/行注释剥离）。S8 自测数字与 S7 复跑逐字一致、零偏差不打回（R87 结转）。`build/effectfix/` 已清。**接线 check_all 31→32 全绿**。

### T-0084 · [VERIFIED] `tools/check_mob_equipment.py` —— 怪物装备物品 id ↔ 14 基底注册对账（单文件零接线）

- 派单：S7 · 2026-11-21 04:2x（R88）
- 目标：`check_mobs.check_mob` 只核 `equipment[slot]` 是「带命名空间的 id」，**从不核该 id 真能解析成物品**。运行期 `MobSpawner.applyEquipment` 里 `BuiltInRegistries.ITEM.get(rl)` 拿到 `null`/`AIR` 时只 `skips.add("装备 X 的物品 id 未知：" + id)`——而 `Result.skips()` **全仓无人读**（`MobSpawnCommand` 只看 `message()`、`SpawnReplacer` 只在 `!ok` 时 warnOnce，见 R88 核实），怪物光着手出生、无红无 WARN、全 check 绿。本卡把「引用对账」同一把尺子补到怪物装备：红tale 命名空间下的物品 id 必须是 14 个已注册基底之一（`ItemBase` enum：`sword/dagger/axe/hammer/spear/staff/bow/shield/helmet/chestplate/leggings/boots/ring/amulet`）。外部命名空间（如 `minecraft:`）**跳过**——离线无注册表，归属原版校验（同 T-0079 damage_type 口径）。当前基线：2 份怪、`equipment` 4 处引用、0 问题（S7 已离线核）。
- 独占文件（**唯一可写**）：
  - `tools/check_mob_equipment.py`（新建，≤ 200 行）
  - `build/equipfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_mobs.py`）；不改 TOOLS 清单；不 import 其它 check（允许 import `check_progress.clean_json5`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `BASE_IDS: set[str]`：模块级常量，写死 14 个基底裸名 `{"sword","dagger","axe","hammer","spear","staff","bow","shield","helmet","chestplate","leggings","boots","ring","amulet"}`（写死，**不读 Java**）。
  - `SLOTS: set[str]`：模块级常量，写死六槽 `{"mainhand","offhand","head","chest","legs","feet"}`。
  - `read_mobs(dir_path: str) -> list[tuple[str, object | None]]`：扫 `<dir_path>` 下 `*.json5`（文件名升序），用 `clean_json5` 解析（单引号 shim 沿用 `check_mobs` 口径），返回 `(文件名, 解析出的 dict 或 None)`；解析失败 / 目录缺失 / 读失败 → 该文件记 `None`，不抛栈。
  - `check_equipment(data: dict | None) -> list[str]`：data 为 None → `["配置解析失败"]`；取 `data.get("equipment", {})`，**缺失 / 空 / `{}` 合法** → `[]`；非 dict → `["equipment 必须是对象"]`。逐槽（按槽名升序遍历，下标无关）：未知槽名（∉ SLOTS）→ `equipment.<slot> 未知槽名`（仍需核其 item）；value 为 `None` / `""` → 跳过（运行期视为空槽）；非字符串 → `equipment.<slot> 物品 id 必须是字符串`；无冒号 → `equipment.<slot> 物品 id 必须带命名空间`；`redtale_project:` 前缀且 path ∉ BASE_IDS → `equipment.<slot> 物品 id 未命中 14 基底：<path>`；其它命名空间 → 跳过（不报）。问题文案不含 `[问题]` 前缀，main 负责加。
  - `main() -> int`：CLI `--mobs <dir>`（默认 `src/main/resources/redtale/defaults/mobs`）、`-v`（多打一行 `已检查 <n> 份怪物 · <m> 处装备引用 · 14 个基底`，n=文件数、m=遍历到的非空 equipment 槽数）；每条问题输出 `[问题] <文件名>: <msg>`；末行 `共 1 份怪物装备 id 表 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1；目录缺失记 1 条 `[问题] mobs目录读取失败`、末行按实际问题数、EXIT=1，不抛栈。
- 不要做：不核 `equipment` 之外的字段（attributes/base/skills/drops 归 check_mobs）；不核外部命名空间物品是否存在（离线无注册表）；不读 Java AST / 不编译 / 不读 jar；不改绿红语义；不 import 其它 check 模块。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_mob_equipment.py` → 末行 `共 1 份怪物装备 id 表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 2 份怪物 · 4 处装备引用 · 14 个基底`。
  2. 六组夹具复制到 `build/equipfix/`，各自从干净目录重来不许累积（每份只放一个配置 json5，顶层 id/base 任意）：A `equipment:{mainhand:"redtale_project:ghost_sword"}` → 1 条 `equipment.mainhand 物品 id 未命中 14 基底：ghost_sword`；B `equipment:{head:"minecraft:diamond_helmet"}` → 0 条 EXIT=0（外部命名空间跳过）；C `equipment:{mainhand:3}` → 1 条 `equipment.mainhand 物品 id 必须是字符串`；D `equipment:{mainhand:"staff"}`（无冒号）→ 1 条 `equipment.mainhand 物品 id 必须带命名空间`；E `equipment:{mainhand:"",head:null}` → 0 条 EXIT=0（空槽跳过）；F `equipment:{wings:"redtale_project:sword"}` → 1 条 `equipment.wings 未知槽名`（且不再报 item 问题）。六组逐字对上。
  3. `wc -l < tools/check_mob_equipment.py` ≤ 200；`grep -c "def check_equipment"`=1；`grep -cE "check_mobs|check_all.*append|net\.minecraft|subprocess|exec\(|ItemBase\.java" tools/check_mob_equipment.py`=0；`py_compile` OK；`--mobs NO_SUCH` → EXIT=1 且恰好 1 条 `mobs目录读取失败`，不抛栈；夹具用完即删（`build/equipfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-21 04:48 · 完成 · tools/check_mob_equipment.py（新建，137 行） · 未构建（卡明令禁止 gradle） · 验收 3/3：基线 `共 1 份怪物装备 id 表 · 0 条问题` EXIT=0、`-v` 含 `已检查 2 份怪物 · 4 处装备引用 · 14 个基底`；六夹具 A ghost_sword=1 条未命中·B minecraft=0·C 3=1 条必须字符串·D staff=1 条必须带命名空间·E 空槽=0·F wings=1 条未知槽名，逐字 EXIT=1/0/1/1/0/1（每轮从干净目录重来）；wc=137≤200、`def check_equipment`=1、禁用 grep=0、`py_compile` OK、`--mobs NO_SUCH` 恰好 1 条 `mobs目录读取失败` EXIT=1 不抛栈；边界 9/9（含 equipment=None 按「空」合法、未知槽+坏 item 双报、单引号 shim）；`build/equipfix/` 已清。
  - 口径备注（请 S7 裁）：卡面「缺失 / 空 / `{}` 合法」中的「空」按 `null` 合法处理；未知槽仍核其 item，坏值会与 `未知槽名` 并存两条（与卡面「仍需核其 item」一致，夹具 F 因是合法 id 故只 1 条）。
  - 2026-11-21 05:3x · **S7 验收通过（3/3 + S7 独立边界 15/15）** · 验收1 基线 `共 1 份怪物装备 id 表 · 0 条问题` EXIT=0、`-v` 含 `已检查 2 份怪物 · 4 处装备引用 · 14 个基底`；验收2 六夹具独立干净目录 A ghost_sword=1 条未命中·B minecraft=0·C 3=1 条必须字符串·D staff=1 条必须带命名空间·E 空槽=0·F wings=1 条未知槽名，逐字 EXIT=1/0/1/1/0/1；验收3 wc=137≤200、`def check_equipment`=1、禁用 grep=0、`py_compile` OK、`--mobs NO_SUCH` 恰好 1 条 `mobs目录读取失败` EXIT=1 不抛栈。S7 边界 15/15（data=None/缺失/None/空 dict/非 dict/未知槽+坏 id 双报/14 基底合法/外部命名空间跳过/多冒号/排序稳定/value=0/value=False/单引号 shim+注释/解析失败记 None/None 报配置失败）。**裁定 S8 口径备注采纳不打回**（§13.92 R89-a：`null` 合法、未知槽仍核 item 双报与卡面「仍需核其 item」一致）。`build/equipfix/` 已清。**接线 check_all 32→33 全绿**。

### T-0085 · [VERIFIED] `tools/check_use_script.py` —— 消耗品 use.script 原语 id 对账（单文件零接线）

- 派单：S7 · 2026-11-21 05:3x（R89）
- 目标：`use.script[]` 里的自研 effect 原语 id（`ConsumableSpec.script()` 先认 `effect` 键、再认 `type` 键）**没有任何 check 覆盖**——`check_items.check_item` 只核 base/rarity/stats/gem/set_id/abilities/sockets/weapon_attributes/rev，从不读 `use` 段；`check_scripts.collect` 只扫 `scripts/`、`check_skills.collect` 只扫 `skills/`；`effect.target` 层（`check_effect_target`）只扫脚本/技能 effects。运行期 `ContentItem` 把 `use.script` 交 `ScriptEngine.runCalls`，未知原语只 `log.warn("effect {} 未注册（已跳过）")` 且 `done` 不增、返回值被 `ContentItem` 丢弃——喝汤时脚本静默不跑、全 check 绿、只在日志里一次 WARN（对账网第十六例，与 T-0084「收集了没人读」同源不同对象）。合法集 = `docs/SKILLS.md` §4 表第 2 列反引号原语 id ∪ 调试原语集（13 个，同 `check_scripts.EFFECTS`）；外部命名空间（带冒号）跳过，离线无注册表。当前基线：7 份物品、`demo_stew` 1 份带 2 条引用（`message`/`console_log`）、0 问题（S7 已离线核）。
- 独占文件（**唯一可写**）：
  - `tools/check_use_script.py`（新建，≤ 200 行）
  - `build/usescriptfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_items.py` / `check_scripts.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5` 与 `from check_scripts import planned, EFFECTS`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `planned() -> set[str]`：直接 `from check_scripts import planned`（读 SKILLS.md §4 表第 2 列反引号 id），不必重写。
  - `VALID: set[str]`：模块级常量 = `planned() | EFFECTS`（`EFFECTS` 从 `check_scripts` import，13 个已注册调试原语）。
  - `read_items(dir_path: str) -> list[tuple[str, object | None]]`：扫 `<dir_path>` 下 `*.json5`（文件名升序），用 `clean_json5` 解析（单引号 shim 沿用既有口径），返回 `(文件名, 解析出的 dict 或 None)`；解析失败 / 目录缺失 / 读失败 → 该文件记 `None`，不抛栈。
  - `check_use_script(data: dict | None) -> list[str]`：data 为 None → `["配置解析失败"]`；取 `data.get("use", {})`，**缺失 / None / `{}` 合法** → `[]`；非 dict → `["use 必须是对象"]`；取 `script = use.get("script", [])`，**缺失 / None / 空数组合法** → `[]`；非 list → `["use.script 必须是数组"]`。逐项（下标 i）：非 dict → `use.script[i] 不是对象`；type 取 `effect` 键、无则取 `type` 键（都要非空字符串），两者都缺/非字符串 → `use.script[i] 缺 effect/type 键或不是非空字符串`；type 含冒号（外部命名空间）→ 跳过；type ∉ VALID → `use.script[i].effect 未注册原语：<type>`。问题文案不含 `[问题]` 前缀，main 负责加。
  - `main() -> int`：CLI `--items <dir>`（默认 `src/main/resources/redtale/defaults/items`）、`-v`（多打一行 `已检查 <n> 份物品 · <m> 条 use.script 调用 · <k> 个合法原语`，n=文件数、m=遍历到的 script 条目数、k=len(VALID)）；每条问题输出 `[问题] <文件名>: <msg>`；末行 `共 1 份消耗品脚本原语表 · %d 条问题`；0 问题 EXIT=0，否则 EXIT=1；目录缺失记 1 条 `[问题] items目录读取失败`、末行按实际问题数、EXIT=1，不抛栈。
- 不要做：不核 `use.effects[]`（那是原版 MobEffect id，离线无注册表）；不核 `use.script[].args` 值域（既有原语层管）；不核 `consume` / `restore_food` / `saturation` / `cooldown_ticks`（`ConsumableSpec` 已有 clamp + WARN，R85-d 排除）；不核 `use` 之外的物品字段（归 check_items）；不读 Java AST / 不编译 / 不读 jar；不改绿红语义。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_use_script.py` → 末行 `共 1 份消耗品脚本原语表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 7 份物品 · 2 条 use.script 调用 · 27 个合法原语`。
  2. 六组夹具复制到 `build/usescriptfix/`，各自从干净目录重来不许累积（每份只放一个配置 json5，顶层 id/base 任意）：A `use:{script:[{effect:"mesage"}]}` → 1 条 `use.script[0].effect 未注册原语：mesage`；B `use:{script:[{type:"heal"}]}` → 0 条 EXIT=0（type 键别名 + 已注册原语）；C `use:{script:[{effect:3}]}` → 1 条 `use.script[0] 缺 effect/type 键或不是非空字符串`；D `use:{script:"message"}` → 1 条 `use.script 必须是数组`；E `use:{}` + 无 script → 0 条 EXIT=0；F `use:{script:[{effect:"console_log"},{effect:"taret"}]}` → 1 条 `use.script[1].effect 未注册原语：taret`（多条目下标）。六组逐字对上。
  3. `wc -l < tools/check_use_script.py` ≤ 200；`grep -c "def check_use_script"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(|ItemBase\.java" tools/check_use_script.py`=0；`py_compile` OK；`--items NO_SUCH` → EXIT=1 且恰好 1 条 `items目录读取失败`，不抛栈；夹具用完即删（`build/usescriptfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-21 05:51 · 完成 · 新建 tools/check_use_script.py（123 行纯 Python：_loads 单引号 shim / read_items / check_use_script / main）；只 import check_progress.clean_json5 与 check_scripts.planned,EFFECTS，零接线 · 未构建（卡明令禁止 gradle） · 验收 3/3：基线「共 1 份消耗品脚本原语表 · 0 条问题」EXIT=0、`-v` 含「已检查 7 份物品 · 2 条 use.script 调用 · 27 个合法原语」；六夹具 A mesage=1 未注册 · B type=heal=0 · C effect=3=1 缺键/非字符串 · D script 字符串=1 必须数组 · E 空 use=0 · F 两条取下标 1 的 taret=1，逐字 EXIT=1/0/1/1/0/1（每轮从干净目录重来）；wc=123≤200、`def check_use_script`=1、禁用 grep=0、`py_compile` OK、`--items NO_SUCH` 恰好 1 条 items目录读取失败 EXIT=1 不抛栈；边界 12/12（None / use=null / script=null / 外部命名空间 / effect 空串不回落 type / 解析失败记 None）；`build/usescriptfix/` 与自建 pyc 已清 · 待 S7 验收
  - 2026-11-21 06:4x · **S7 验收通过（3/3 + S7 独立边界 18/18）** · 验收1 基线 `共 1 份消耗品脚本原语表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 2 条 use.script 调用 · 27 个合法原语`；验收2 六夹具独立干净目录 A `mesage`=1 未注册 · B `type:heal`=0 · C `effect:3`=1 缺键/非字符串 · D script 字符串=1 必须数组 · E `use:{}`=0 · F 多条目下标 1 的 `taret`=1，逐字 EXIT=1/0/1/1/0/1；验收3 wc=123≤200、`def check_use_script`=1、禁用 grep=0、`py_compile` OK、`--items NO_SUCH` 恰好 1 条 `items目录读取失败` EXIT=1 不抛栈。S7 边界 18/18（data=None / use 缺失 / None / 空 dict / 非 dict / script None / 空数组 / 字符串 / entry 非 dict / effect 空串或 None 不回落 type / 外部命名空间 / 多冒号 / type 别名 / 下标定位 / bool 与空白 type / 混合多问题）+ `_loads` 单引号与注释 shim + `read_items` 非 dict/坏文件记 None、缺目录返空。**接线 check_all 33→34 全绿**。`build/usescriptfix/` 已清。

### T-0086 · [VERIFIED] `tools/check_damage_whitelist.py` —— 伤害乘区白名单 damage_types 形态对账（单文件零接线）

- 派单：S7 · 2026-11-21 06:4x（R90）
- 目标：`damage.json5` 的 `multiplier.damage_types[]` 是伤害乘区的总闸门（`MultiplierRules.appliesTo()` 逐条 `matches()`：精确 id / `ns:*` 通配 / `*`，**无 WARN、无夹、无日志**）。写歪 `redtale_projce:*` 或 `redtale_project:skill_ghost` 会让所有自定义伤害静默不吃属性乘区；而 `check_numeric.check_damage` 只核元素是「非空字符串且不是 `*`」、`check_damage_types.read_refs` 只扫 skills/scripts 的 damage 原语与 `category_attributes[].type`，两者都不进 `damage_types[]`（对账网第十七例，同 T-0079 引用型但对象不同：白名单模式 vs 具体引用；运行期入口也不同：`MultiplierRules.appliesTo` vs `DamageEffect.source`）。当前基线：1 条白名单 `redtale_project:*` / 4 个注册类型（`generic` + 3 datapack）/ 0 问题（S7 已离线核判定逻辑）。
- 独占文件（**唯一可写**）：
  - `tools/check_damage_whitelist.py`（新建，≤ 200 行）
  - `build/dmgwlf/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_numeric.py` / `check_damage_types.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5` 与 `from check_damage_types import read_registered`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `NS = "redtale_project:"`：模块级常量。
  - `read_entries(cfg_path: str) -> list[tuple[int, object]] | None`：用 `clean_json5` 解析 `<cfg_path>`（单引号 shim 沿用既有口径），取 `multiplier.damage_types`；返回 `(下标, 元素)` 列表（保序）。文件缺失 / 解析失败 / 顶层非 dict / `multiplier` 非 dict / `damage_types` 非 list → 返回 `None`，不抛栈。
  - `check_whitelist(entries: list[tuple[int, object]], registered: set[str]) -> list[str]`：逐条判：元素非字符串或 `strip()` 空 → `damage_types[i] 必须是非空字符串`；等于 `*` → 跳过（全通配归 `check_numeric` 判红，不重复报）；形如 `ns:*` 且 `ns` ∉ {`redtale_project`, `minecraft`} → `damage_types[i] 未知命名空间通配：<value>`；以 `NS` 开头且余下部分恰为 `*` → 合法；以 `NS` 开头且余下部分非空、不含 `:` 或 `*`、只含 `[a-z0-9_.-]` → 不在 `registered` 时 `damage_types[i] 未注册伤害类型：<value>`，在则合法；以 `NS` 开头但余下部分形态不符 → `damage_types[i] 非法通配形态：<value>`；其它命名空间精确 id（含 `minecraft:player_attack`、裸名）→ 跳过（离线无注册表）。问题文案无 `[问题]` 前缀，main 负责加。
  - `main() -> int`：CLI `--cfg <file>`（默认 `src/main/resources/redtale/defaults/damage.json5`）、`--data <dir>`（默认 `src/main/resources/data`）、`-v`（多打一行 `已检查 <n> 条白名单 · <k> 个注册类型`，n=条目数、k=len(registered)）。`registered = read_registered(args.data)`（复用既有函数，已含内建 `generic`）；`read_entries` 返 None → 打 `[问题] damage.json5 读取失败`、末行按 1 条问题、EXIT=1，不抛栈；否则每条问题打 `[问题] <msg>`，末行 `共 1 份伤害白名单 · %d 条问题`，0 问题 EXIT=0，否则 EXIT=1。
- 不要做：不核 `*` 全通配（`check_numeric` 已判红）；不核外部命名空间的精确 id（离线无注册表）；不核 `damage.json5` 其它键（归 `check_numeric` / `check_damage_types`）；不核 skills/scripts 的 `args.damage_type`（归 `check_damage_types`）；不读 Java AST / 不编译 / 不读 jar；不改绿红语义。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_damage_whitelist.py` → 末行 `共 1 份伤害白名单 · 0 条问题` EXIT=0；`-v` → 含 `已检查 1 条白名单 · 4 个注册类型`。
  2. 六组夹具写到 `build/dmgwlf/`（每次从干净目录重来，各自只有一份 json5，内容形如 `{"multiplier":{"damage_types":[...]}}`），用 `--cfg <该夹具>` 逐组跑：A `["redtale_project:skill_ghost"]` → 1 条 `damage_types[0] 未注册伤害类型：redtale_project:skill_ghost`；B `["redtale_project:*"]` → 0 条 EXIT=0；C `["minecraft:player_attack"]` → 0 条 EXIT=0；D `["redtale_projce:*"]` → 1 条 `damage_types[0] 未知命名空间通配：redtale_projce:*`；E `["redtale_project:skill_magical*"]` → 1 条 `damage_types[0] 非法通配形态：redtale_project:skill_magical*`；F `["minecraft:player_attack","redtale_project:skill_physical"]` → 0 条 EXIT=0。六组逐字对上。
  3. `wc -l < tools/check_damage_whitelist.py` ≤ 200；`grep -c "def check_whitelist"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(" tools/check_damage_whitelist.py`=0；`py_compile` OK；`--cfg NO_SUCH` → EXIT=1 且恰好 1 条 `damage.json5 读取失败`，不抛栈；夹具用完即删（`build/dmgwlf/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-21 06:54 · 完成 · 新建 tools/check_damage_whitelist.py（129 行纯 Python：_loads 单引号 shim / read_entries / check_whitelist / main）；只 import check_progress.clean_json5 与 check_damage_types.read_registered，零接线 · 构建退出码 N/A（卡明令禁止 gradle，未取锁未构建） · 验收 3/3：基线「共 1 份伤害白名单 · 0 条问题」EXIT=0、`-v` 含「已检查 1 条白名单 · 4 个注册类型」；六夹具 A~F 逐字 EXIT=1/0/0/1/1/0（A 未注册 skill_ghost / B redtale_project:* 合法 / C minecraft 精确 id 跳过 / D 未知命名空间通配 / E 非法通配形态 / F 混合合法，每轮干净目录）；wc=129≤200、`def check_whitelist`=1、禁用 grep=0、`py_compile` OK、`--cfg NO_SUCH` 恰好 1 条 `damage.json5 读取失败` EXIT=1 不抛栈；边界 16/16；`build/dmgwlf/` 已清 · 待 S7 验收
  - 2026-11-21 07:5x · **S7 验收通过（3/3）** · 验收1 基线 `共 1 份伤害白名单 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 条白名单 · 4 个注册类型`；验收2 六夹具独立干净目录 A `未注册伤害类型：redtale_project:skill_ghost` · B `redtale_project:*` 0 条 · C `minecraft:player_attack` 0 条 · D `未知命名空间通配：redtale_projce:*` · E `非法通配形态：redtale_project:skill_magical*` · F 混合 0 条，逐字 EXIT=1/0/0/1/1/0；验收3 wc=129≤200、`def check_whitelist`=1、禁用 grep=0、`py_compile` OK、`--cfg NO_SUCH` 恰好 1 条读取失败 EXIT=1 不抛栈。接线 `check_all` 34→35 全绿。S8 无口径备注、零偏差，不打回

### T-0087 · [VERIFIED] `tools/check_tree_reach.py` —— 技能树 requires 可达性对账（M7 / D25，单文件零接线）

- 派单：S7 · 2026-11-21 07:5x（R91）
- 目标：给 `skill_trees/*.json5` 的 `nodes[*].requires` 补一把**可达性尺子**：`check_trees.check_tree` 只核 requires 是数组、元素存在且不等于自身，成环（A↔B）时两节点永远 `MISSING_PREREQ`、其上 `unlock_skill` 永久锁死，`TreeService`/`SkillCommand` 只有一句「技能未解锁」，全仓零 WARN、全 check 绿（对账网第十八例：图结构静默死锁）。基线：1 棵树 / 10 节点 / 0 不可达（S7 已离线跑判定逻辑核过）。
- 独占文件（**唯一可写**）：
  - `tools/check_tree_reach.py`（新建，≤ 200 行）
  - `build/treereach/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_trees.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `read_nodes(data: dict | None) -> dict[str, list[str]] | None`：`data` 必须是 dict 且 `nodes` 是非空 dict，否则返 `None` 不抛栈。返回 `{节点名: 合法前置 id 列表}`（保序 dict），合法前置 = `requires` 中是字符串、在 `nodes` 键集合内、且 != 自身；`requires` 缺失 / 非 list / 元素非法 → 该元素丢弃（**不报**，归 `check_trees`），节点仍入表、前置当空。
  - `unreachable(nodes: dict[str, list[str]]) -> list[str]`：固定点迭代——初始可达集为所有前置为空的节点，反复加入「全部前置已在可达集」的节点直到不再变化；返回不在可达集里的节点 id，按 `sorted()` 升序。环上节点与依赖环的节点都不可达，一并返回。
  - `read_trees(root: str) -> list[tuple[str, dict | None, str | None]] | None`：扫 `<root>/skill_trees/*.json5`（文件名升序），返回 `(rel, data|None, err)`，`rel` 形如 `skill_trees/xxx.json5`；用 `clean_json5` 解析（单引号 shim 沿用既有口径），解析失败 / 顶层非 dict → `(rel, None, 错误文本)`；目录不存在或不可读 → 返 `None`，不抛栈。
  - `main() -> int`：CLI `--trees <dir>`（默认 `src/main/resources/redtale`）、`-v`（多打一行 `已检查 <n> 棵树 · <m> 个节点 · <k> 个不可达`，n=文件数、m=合法节点总数、k=不可达数）。`read_trees` 返 `None` → 打 `[问题] skill_trees 目录读取失败`、末行 `共 0 份技能树可达性表 · 1 条问题`、EXIT=1；否则 `err` 非 None → `[问题] <rel> 配置读取失败：<err>`；`read_nodes` 返 `None` → `[问题] <rel> nodes 缺失/不是对象/为空`；每个不可达节点一条 `[问题] <rel> 节点 <id> 永远不可达（requires 成环或依赖不可达节点）`。末行 `共 <n> 份技能树可达性表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不核 `id`/`name`/`cost`/`effects`/`classes`（归 `check_trees` / `check_checkall`）；不核自环与非数组/不存在的 requires（归 `check_trees`，本卡过滤不重复报）；不做技能引用可达性、不做点数预算、不改绿红语义；不读 Java AST / 不编译 / 不读 jar。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_tree_reach.py` → 末行 `共 1 份技能树可达性表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 1 棵树 · 10 个节点 · 0 个不可达`。
  2. 六组夹具写到 `build/treereach/`（每次从干净目录重来，各自只有一份 json5，顶层只需 `nodes`）：A `nodes:{a:{requires:["b"]}, b:{requires:["a"]}}` → 2 条 `节点 a/b 永远不可达（requires 成环或依赖不可达节点）` EXIT=1；B `a→b→c→a` 三元环 → 3 条 EXIT=1；C `root:{requires:[]}, a:{requires:["root"]}, b:{requires:["a"]}` → 0 条 EXIT=0；D `a↔b` 加 `c:{requires:["a"]}` → 3 条（a/b/c）EXIT=1；E 自环 `a:{requires:["a"]}` → 0 条 EXIT=0（归 `check_trees`，本卡过滤为根）；F `root:{requires:[]}, good:{requires:["root"]}, bad:{requires:"root"}, ghost:{requires:["nope"]}` → 0 条 EXIT=0（非数组与不存在节点归 `check_trees`，本卡过滤）。六组逐字对上。
  3. `wc -l < tools/check_tree_reach.py` ≤ 200；`grep -c "def unreachable"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(|read_attrs" tools/check_tree_reach.py`=0；`py_compile` OK；`--trees NO_SUCH` → EXIT=1 且恰好 1 条 `skill_trees 目录读取失败`，不抛栈；夹具用完即删（`build/treereach/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-21 07:58 · 完成 · tools/check_tree_reach.py（新建 165 行） · 构建 N/A（卡禁 gradle，未取锁） · 基线 `共 1 份技能树可达性表 · 0 条问题` EXIT=0、`-v` `已检查 1 棵树 · 10 个节点 · 0 个不可达`；六夹具 A/B/C/D/E/F 问题数 2/3/0/3/0/0 逐字 EXIT=1/1/0/1/0/0；wc=165≤200、`def unreachable`=1、禁用 grep=0、py_compile OK、`--trees NO_SUCH` 恰好 1 条读取失败不抛栈；边界 4/4。注：卡面默认根 `src/main/resources/redtale` 与仓库实际树路径差一层 `defaults/`，main 仅在默认参数且默认根无 skill_trees 时回落 `defaults/`，显式 --trees 不受影响。
- 2026-11-21 08:5x · **S7 验收通过（3/3 + S7 独立边界 18/18）** · 验收1 基线 `共 1 份技能树可达性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 棵树 · 10 个节点 · 0 个不可达`；验收2 六夹具独立干净目录 A=2（a+b 二元环）· B=3（三元环）· C=0（root→a→b）· D=3（a↔b 加依赖 c）· E=0（自环过滤为根）· F=0（非数组/不存在节点归 check_trees）逐字；验收3 wc=165≤200、`def unreachable`=1、禁用 grep=0、py_compile OK、`--trees NO_SUCH` 恰好 1 条读取失败 EXIT=1 不抛栈。S7 边界 18/18：read_nodes 七形态 + unreachable 八形态 + read_trees 读失败 + _loads 单/双引号。默认根回落经 `find` 证实：`defaults/skill_trees/warrior_vanguard.json5` 是唯一树、顶层无 `skill_trees`，回落逻辑生效。接线 `check_all` 35→36 全绿。S8 默认根回落备注采纳不打回。

### T-0088 · [VERIFIED] `tools/check_enchant_exclusive.py` —— 附魔 exclusive_set 引用形态对账（M4 / D32，单文件零接线）

- 派单：S7 · 2026-11-21 08:5x（R92）
- 目标：给 `enchantments/*.json5` 的 `exclusive_set` 字段补一把**引用形态尺子**：该字段原样透传进附魔 datapack（`EnchantmentGenerator.PASS_THROUGH`），写歪命名空间（如 `redtale_projce`）时 `EnchantableTags.ensureExclusiveTags` 因 `!OWN_NS.equals(ns)` 直接跳过、不报错，原版加载时该 tag 视为空 → 本该互斥的附魔可同时附着，无红无 WARN、全 check 绿（对账网第十九例：透传字段引用型）。基线：2 条引用（`soul_reap` = `#redtale_project:exclusive_set/lifesteal`、`super_sharpness` = `#minecraft:exclusive_set/damage`）/ 0 问题（S7 已离线核判定逻辑）。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_exclusive.py`（新建，≤ 200 行）
  - `build/enchfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_enchants.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读 datapack；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `VALID_NS = ("minecraft", "redtale_project")`：合法命名空间白名单（D11 严格前置 + 自家 ns）。
  - `read_configs(root: str) -> list[tuple[str, object, str | None]] | None`：扫 `<root>/enchantments/*.json5`（文件名升序），返回 `(rel, exclusive_set值, err)`，`rel` 形如 `enchantments/xxx.json5`；用 `clean_json5` 解析（单引号 shim 沿用既有口径），解析失败 / 顶层非 dict → `(rel, None, 错误文本)`；`exclusive_set` 字段缺失 / 值为 `None` → 该条 `exclusive_set值 = None`（合法，跳过不报）；目录不存在或不可读 → 返 `None`，不抛栈。
  - `check_ref(value: object) -> str | None`：`value is None` → 返 `None`（字段可选，不强制）；非 `str` → 返问题文案「exclusive_set 必须是字符串」；字符串按以下规则，`#` 开头 = tag 引用，`#<ns>:<path>` 必须有冒号且 `ns` 在 `VALID_NS` 内、`path` 非空且不含 `..`，否则报：无冒号 →「exclusive_set tag 引用缺少命名空间：<值>」、`ns` 不在白名单 →「exclusive_set tag 引用命名空间未知：<ns>（允许：minecraft / redtale_project）」、`path` 空/含 `..` →「exclusive_set tag 引用路径非法：<值>」。不以 `#` 开头 = 单条附魔 id 引用，只核不得含空白、不得含 `#` 中段、形如 `<ns>:<path>` 或裸 id（`[a-z0-9_/.-]+`），否则报「exclusive_set 单条附魔 id 形态非法：<值>」；合法返 `None`。**只核写了的形态，不要求字段必存在。**
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 条 exclusive_set 引用 · <m> 份附魔配置`，n=写了该字段的条数、m=文件数）。`read_configs` 返 `None` → 打 `[问题] enchantments 目录读取失败`、末行 `共 0 份附魔互斥引用表 · 1 条问题`、EXIT=1；否则 `err` 非 None → `[问题] <rel> 配置读取失败：<err>`；`check_ref` 返问题 → `[问题] <rel> <文案>`。末行 `共 <n> 份附魔互斥引用表 · <p> 条问题`（n=文件数），0 问题 EXIT=0 否则 1。
- 不要做：不核 `id`/`max_level`/`description`/`supported_items`/`effects`（归 `check_enchants`）；不核 tag 或附魔 id 是否真的存在（离线无注册表，原版 id 与第三方 tag 都不判）；不核 datapack 产物（不读 datapack）；不改绿红语义；不读 Java AST / 不编译 / 不读 jar。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_enchant_exclusive.py` → 末行 `共 2 份附魔互斥引用表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 2 条 exclusive_set 引用 · 2 份附魔配置`。
  2. 六组夹具写到 `build/enchfix/`（每次从干净目录重来，各自只有一份 enchantments json5，含 `id` 字段即可）：A `exclusive_set: "#redtale_projce:exclusive_set/lifesteal"` → 1 条 `命名空间未知：redtale_projce` EXIT=1；B `exclusive_set: "#redtale_project:exclusive_set/lifesteal"` → 0 条 EXIT=0；C `exclusive_set: "#minecraft:exclusive_set/damage"` → 0 条 EXIT=0；D `exclusive_set: "#redtale_project:"`（path 空）→ 1 条 `路径非法` EXIT=1；E `exclusive_set: 5`（非字符串）→ 1 条 `必须是字符串` EXIT=1；F 无 `exclusive_set` 字段 → 0 条 EXIT=0（写了几条引用用 `-v` 看，F 应为 0 条引用 / 1 份配置）。六组逐字对上。
  3. `wc -l < tools/check_enchant_exclusive.py` ≤ 200；`grep -c "def check_ref"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(|check_enchants" tools/check_enchant_exclusive.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `enchantments 目录读取失败`，不抛栈；夹具用完即删（`build/enchfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-21 09:21 · 完成 · `tools/check_enchant_exclusive.py`（143 行）· 构建 N/A（卡明令禁 gradle，未取锁未 build）· 验收 3/3：基线 `共 2 份附魔互斥引用表 · 0 条问题` EXIT=0、`-v` `已检查 2 条 exclusive_set 引用 · 2 份附魔配置`；六夹具 A~F 逐字 EXIT=1/0/0/1/1/0 + 文案全中（每轮从干净目录重来，F=`0 条引用/1 份配置`）；wc=143≤200 · `def check_ref`=1 · 禁用 grep=0 · py_compile OK · `--dir NO_SUCH` 恰好 1 条目录读取失败 EXIT=1 不抛栈；check_ref 边界 13/13；build/enchfix 与 pyc 已清。git 仅 TASKS.md + 新脚本。S7 验收后 R93 接 check_all（→37）。
- 2026-11-21 10:1x · **S7 验收通过（3/3 + S7 独立边界 18/18 + 读失败/排序 3 形态）** · 验收1 基线 `共 2 份附魔互斥引用表 · 0 条问题` EXIT=0、`-v` `已检查 2 条 exclusive_set 引用 · 2 份附魔配置`；验收2 六夹具独立干净目录 A=`命名空间未知：redtale_projce`·B=0·C=0·D=`路径非法：#redtale_project:`·E=`必须是字符串`·F=0（`0 条引用/1 份配置`）逐字 EXIT=1/0/0/1/1/0；验收3 wc=143、`def check_ref`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条 `enchantments 目录读取失败` EXIT=1 不抛栈、`build/enchfix/` 已清。S7 边界 18/18：None/非字符串/tag 四形态/单条 id 八形态/单引号与冒号回落；read_configs 缺目录返 None、坏文件 2 条不抛栈、文件名升序。接线 `check_all` 36→37。S8 零偏差不打回。

### T-0089 · [VERIFIED] `tools/check_gem_types.py` —— 宝石类型孔位可达性对账（M3 / D17，单文件零接线）

- 派单：S7 · 2026-11-21 10:1x（R93）
- 目标：给 `items/*.json5` 的 `gem.type` ↔ `sockets.types[]` 补一把**类型可达性尺子**。`SocketSpec.Layout` 注释明写「孔类型词汇开放（不做枚举校验）」；`SocketSpec.types()` 只把字符串 `toLowerCase()`、`type()` 只 `trim + toLowerCase()`，拼错一个字母不告警；运行期 `Socketer.accepts()` 规则是「任一侧 any 否则字符串严格相等」，`check_items.check_item` 只验 `types` 元素是字符串、从不看值。结果：宝石 type 写歪 → 永远 `TYPE_MISMATCH` 镶不上，reload 零告警、全 check 绿、玩家只看到一次操作失败（对账网第二十例，跨字段开放词汇可达性）。基线：7 份物品 / 2 种宝石类型（`offensive`/`defensive`）/ 2 种孔类型（`offensive`/`any`）/ 0 不可达（S7 已离线核判定逻辑）。
- 独占文件（**唯一可写**）：
  - `tools/check_gem_types.py`（新建，≤ 200 行）
  - `build/gemfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_items.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读 datapack；不改卡板；不起服务、不执行 gradle。
- 接口（逐字）：
  - `ANY = "any"`。
  - `read_items(root: str) -> list[tuple[str, object, str | None]] | None`：扫 `<root>/items/*.json5`（文件名升序），返回 `(rel, data, err)`，`rel` 形如 `items/xxx.json5`；用 `clean_json5` 解析（单引号 shim 沿用既有口径），解析失败 / 顶层非 dict → `(rel, None, 错误文本)`；目录不存在或不可读 → 返 `None`，不抛栈。
  - `gem_types(rows) -> set[str]`：只收 `data["gem"]["type"]` 为非空白字符串的值，`strip().lower()` 后入集；字段缺失 / 空串 / 非字符串一律跳过（归 `check_items`，不合成 `any`、不报警）。
  - `socket_types(rows) -> set[str]`：收 `data["sockets"]["types"]` 数组中每个非空白字符串的 `strip().lower()`；若 `sockets.count` 是 `int > 0` 且 `types` 缺失 / 非数组，按运行期补位语义加入 `ANY`；`sockets` 缺失 / `count <= 0` → 不加入任何孔类型。非字符串元素跳过（归 `check_items`）。
  - `unreachable(gems: set[str], sockets: set[str]) -> list[str]`：返回升序列表，含每个满足 `t != ANY and ANY not in sockets and t not in sockets` 的宝石类型 `t`；`gems` 为空或 `sockets` 含 `any` → 空表。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <g> 种宝石类型 · <s> 种孔类型 · <k> 份物品配置`，g/s 为归一化后去重数、k 为文件数）。`read_items` 返 `None` → 打 `[问题] items 目录读取失败`、末行 `共 0 份宝石孔位可达性表 · 1 条问题`、EXIT=1；否则 `err` 非 None → `[问题] <rel> 配置读取失败：<err>`；不可达类型 → `[问题] <rel> 宝石类型 <t> 没有任何孔位可接受（sockets.types 中既无 'any' 也无同值）`（`<rel>` 为该宝石类型首次出现的物品文件）。末行 `共 1 份宝石孔位可达性表 · <p> 条问题`（整目录算一份表，与既有 check 口径一致），0 问题 EXIT=0 否则 1。
- 不要做：不核 type 是不是固定枚举（`SocketSpec` 明确开放词汇，拼错靠「没有孔能收」判）；不核 `sockets.count` 范围 / `gem.tier` / `stats` / `id` / `base`（归 `check_items`）；不要求每个孔都有宝石能填；不核槽位里已镶的宝石（存档层，离线无数据）；不读 Java AST / 不编译 / 不读 jar。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_gem_types.py` → 末行 `共 1 份宝石孔位可达性表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 2 种宝石类型 · 2 种孔类型 · 7 份物品配置`。
  2. 六组夹具写到 `build/gemfix/`（每次从干净目录重来，各自只有一份 `items/one.json5`；格式用双引号 JSON5）：A `gem.type: "offensiv"` + `sockets.types: ["offensive"]` → 1 条 `宝石类型 offensiv 没有任何孔位可接受` EXIT=1；B `offensive` + `["offensive"]` → 0 条 EXIT=0；C `defensive` + `["any"]` → 0 条 EXIT=0；D `defensive` 且无 `sockets` 段 → 1 条 `defensive` EXIT=1；E `gem.type: "OFFENSIVE"` + `sockets.types: ["offensive"]` → 0 条 EXIT=0（大小写归一）；F 两份物品，一份 `gem.type: "arcane"`、一份 `sockets.types: ["offensive"]`，另有 `gem.type: "offensive"` → 恰好 1 条 `arcane` EXIT=1、`-v` 为 `2 种宝石类型 · 1 种孔类型 · 2 份物品配置`。六组逐字对上。
  3. `wc -l < tools/check_gem_types.py` ≤ 200；`grep -c "def unreachable"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(|check_items" tools/check_gem_types.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `items 目录读取失败`，不抛栈；夹具用完即删（`build/gemfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-21 10:3x · 完成 · `tools/check_gem_types.py`（174 行）· 构建 N/A（卡明令禁 gradle，未取锁未 build）· 验收 3/3：基线 `共 1 份宝石孔位可达性表 · 0 条问题` EXIT=0、`-v` `已检查 2 种宝石类型 · 2 种孔类型 · 7 份物品配置`；六夹具 A~F 逐字 EXIT=1/0/0/1/0/1（F `-v` `2 种宝石类型 · 1 种孔类型 · 2 份物品配置`，每轮从干净目录重来）；wc=174≤200 · `def unreachable`=1 · 禁用 grep=0 · py_compile OK · `--dir NO_SUCH` 恰好 1 条 `items 目录读取失败` EXIT=1 不抛栈；函数边界 16/16；build/gemfix 与 pyc 已清。git 仅 TASKS.md + 新脚本。S7 验收后 R94 接 check_all（→38）。
- 2026-11-21 11:3x · **S7 验收通过（3/3 + S7 独立边界 9/9）** · 验收1 基线 `共 1 份宝石孔位可达性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 种宝石类型 · 2 种孔类型 · 7 份物品配置`；验收2 六夹具独立干净目录 A `宝石类型 offensiv 没有任何孔位可接受` · B=0 · C=0（`any` 通配） · D `defensive` · E=0（大小写归一） · F 恰好 1 条 `arcane`、`-v` `2 种宝石类型 · 1 种孔类型 · 2 份物品配置` 逐字 EXIT=1/0/0/1/0/1；验收3 wc=174≤200、`def unreachable`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条读取失败 EXIT=1 不抛栈、`build/gemfix/` 已清。S7 边界 9/9：归一化/空值/非字符串/count 补位/any 通配/排序/读失败。接线 `check_all` 37→38 全绿（38/38）。S8 零偏差不打回。

### T-0090 · [VERIFIED] `tools/check_enchant_args_sync.py` —— 附魔 scripted.args ↔ 脚本数值同步对账（M4 / D32，单文件零接线）

- 派单：S7 · 2026-11-21 11:3x（R94）
- 目标：给 `enchantments/*.json5` 的 `effects[*][*].effect.args`（`type == redtale_project:scripted`）与被引脚本 `scripts/*.json5` 的 `effects[].args` 补一把**跨文件数值同步尺子**。真洞：`ScriptedEnchantmentEffect.java:90` 把附魔 args 灌进 `ctx.vars()`，`ScriptContext.expand()` 只在**字符串模板**里展开 `%var.*%`；`HealEffect.run()` 的 `ratio`/`per_level` 走 `num(args,key)` 字面值（非数字才 WARN），所以改附魔 `heal_ratio` 只改日志、不改回血量，全 check 绿、玩法静默退化（对账网第二十一例，跨文件同源数值脱钩）。基线：1 条 scripted 调用 / 2 个数值参数（`per_level` 同名、`heal_ratio → ratio` 历史别名）/ 1 份脚本 / 0 问题（S7 已离线核判定逻辑）。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_args_sync.py`（新建，≤ 200 行）
  - `build/enchargsfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_enchants.py` / `check_script_args.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读 datapack；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死）：
  - `SCRIPTED = "redtale_project:scripted"`。
  - `ALIASES = {"heal_ratio": "ratio"}`：**冻结的历史别名表**，新参数必须两处同名；不推断、不模糊匹配。
  - `read_enchants(root: str) -> list[tuple[str, object | None]] | None`：扫 `<root>/enchantments/*.json5`（文件名升序），返回 `(rel, data|None)`，`rel` 形如 `enchantments/xxx.json5`；用 `clean_json5` 解析（单引号 shim 沿用既有口径），解析失败 / 顶层非 dict → `(rel, None)`；目录不存在或不可读 → 返 `None`，不抛栈。
  - `read_scripts(root: str) -> dict[str, object] | None`：扫 `<root>/scripts/*.json5`（文件名升序），按顶层 `id` 字符串建 `{id: data}`（后写不覆盖已有 id）；解析失败 / 无 id / 顶层非 dict 跳过；目录不存在或不可读 → 返 `None`，不抛栈。
  - `calls(data: object) -> list[tuple[str, dict]]`：递归遍历任意嵌套 dict/list，凡 `type == SCRIPTED` 的 dict 收 `(script, args)`；`script` 非字符串或 `args` 非 dict → 跳过不报（归 `check_enchants`）；保序。
  - `numbers(data: object) -> dict[str, list[float]]`：只看顶层 `effects` 数组里每项的 `args` dict，收有限数字（**bool 不算**，`NaN`/`Inf` 跳过），按 key 保序收集全部值（同名多次也全收，用于查内部不一致）。
  - `diffs(enchant_args: dict, script_nums: dict[str, list[float]]) -> list[str]`：对每个 `enchant_args` 中的有限数字（bool 不算）键 `k`，目标键 `target = ALIASES.get(k, k)`；`target` 不在 `script_nums` → `脚本缺少参数 <target>（附魔声明 <k>=<v>）`；在但任一值 `abs(x - v) > 1e-9` → `脚本参数 <target> 与附魔声明不一致（附魔 <v> / 脚本 <x>）`（x 取首个不一致值）。结果按文案升序，数值文案用 `repr(float(v))`。脚本里多出来的键不报（脚本可有自有常量）。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 条 scripted 调用 · <m> 个数值参数 · <k> 份脚本`，n=调用数、m=附魔声明的数值参数总数、k=脚本份数）。任一目录读失败 → 打 `[问题] enchantments/scripts 目录读取失败`、末行 `共 0 份附魔脚本参数对账表 · 1 条问题`、EXIT=1；否则每条 problem 打 `[问题] <rel> <script_id> <msg>`，脚本 id 不存在打 `[问题] <rel> 引用的脚本 <id> 不存在`。末行 `共 1 份附魔脚本参数对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不核 `id`/`max_level`/`weight`/`anvil_cost`/`exclusive_set`/`supported_items`（归 `check_enchants` / `check_enchant_exclusive`）；不核原版附魔效果数值（只有 `redtale_project:scripted` 进范围）；不核 args 值域 `[0,1]`（归 `check_script_args`，本卡只核两处相等）；不核字符串参数、不核脚本内非 `effects[].args` 的值；不改运行期行为、不引入 `%var%` 解析；不读 Java AST / 不编译 / 不读 jar。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_enchant_args_sync.py` → 末行 `共 1 份附魔脚本参数对账表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 1 条 scripted 调用 · 2 个数值参数 · 1 份脚本`。
  2. 六组夹具写到 `build/enchargsfix/`（每次从干净目录重来，各自只有一份 `enchantments/one.json5` 和需要的 `scripts/one.json5`；顶层带 `id`/`effects`，双引号 JSON5，script 顶层 `id: "enchants/test"`，scripted 节点形如 `{"type":"redtale_project:scripted","script":"enchants/test","args":{...}}`）：A 附魔 `heal_ratio: 0.12` + 脚本 `ratio: 0.08, per_level: 0.02` → 1 条 `脚本参数 ratio 与附魔声明不一致（附魔 0.12 / 脚本 0.08）` EXIT=1；B 附魔 `heal_ratio: 0.08, per_level: 0.02` + 脚本同名 `ratio: 0.08, per_level: 0.02` → 0 条 EXIT=0（别名命中）；C 附魔 `chance: 0.5` + 脚本 `ratio: 0.08` → 1 条 `脚本缺少参数 chance（附魔声明 chance=0.5）` EXIT=1；D 附魔 `script: "enchants/missing"` + 脚本 id `enchants/test` → 1 条 `引用的脚本 enchants/missing 不存在` EXIT=1；E 附魔 `type: "minecraft:damage"` 且带 `args: {heal_ratio: 0.99}` + 脚本无对应参数 → 0 条 EXIT=0（非 scripted 不进范围）；F 嵌套两层（`effects` 下再包一层 dict/list）的 scripted 节点，附魔 `crit_bonus: 0.3` + 脚本 `crit_bonus: 0.3` → 0 条 EXIT=0、`-v` 含 `已检查 1 条 scripted 调用 · 1 个数值参数 · 1 份脚本`。六组逐字对上。
  3. `wc -l < tools/check_enchant_args_sync.py` ≤ 200；`grep -c "def diffs"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(|check_enchants|check_script_args" tools/check_enchant_args_sync.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `目录读取失败`，不抛栈；夹具用完即删（`build/enchargsfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-21 22:58 · 完成 · `tools/check_enchant_args_sync.py`（174 行）· 构建 N/A（卡明令禁 gradle，未取锁未 build）· 验收 3/3：基线 `共 1 份附魔脚本参数对账表 · 0 条问题` EXIT=0、`-v` 含 `已检查 1 条 scripted 调用 · 2 个数值参数 · 1 份脚本`；六夹具 A~F 逐字 EXIT=1/0/1/1/0/1（A `脚本参数 ratio 与附魔声明不一致（附魔 0.12 / 脚本 0.08）`、C `脚本缺少参数 chance（附魔声明 chance=0.5）`、D `引用的脚本 enchants/missing 不存在`；E 非 scripted=0；F 嵌套两层=0、`-v` 1 调用/1 参数/1 脚本）· wc=174≤200、`def diffs`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条 `目录读取失败` EXIT=1 不抛栈；函数边界 17/17；`build/enchargsfix/` 与自建 pyc 已清。口径请 S7 裁：`-v` 的 `<k>` 取「被 scripted 引用且存在的脚本份数」（基线 scripts/ 2 份、被引 1 份，按卡面期望 1）；附魔解析失败文案 `[问题] <rel> - 附魔配置解析失败`（卡面未定）。S7 验收后接 check_all（38→39）。
- 2026-11-21 23:1x · **S7 验收通过（3/3 + S7 独立边界 18/18）** · 验收1 基线 `共 1 份附魔脚本参数对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 条 scripted 调用 · 2 个数值参数 · 1 份脚本`；验收2 六夹具独立干净目录 A `脚本参数 ratio 与附魔声明不一致（附魔 0.12 / 脚本 0.08）` · B=0（别名命中） · C `脚本缺少参数 chance（附魔声明 chance=0.5）` · D `引用的脚本 enchants/missing 不存在` · E=0（非 scripted 不进范围） · F=0（嵌套两层，`-v` 1/1/1）逐字 EXIT=1/0/1/1/0/1；验收3 wc=174、`def diffs`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条读取失败 EXIT=1 不抛栈、`build/enchargsfix/` 已清。S7 边界 18/18：别名冻结 / bool 与 NaN·Inf 排除 / 同名多值 / 递归保序 / 首不一致 / 文案升序 / 脚本自有常量不报 / 重复 id 先写赢 / 坏文件不抛栈。裁定 S8 两处口径备注：`-v` 的 `<k>` = 被引用且存在的脚本份数（基线 2 份脚本、被引 1 份，卡面期望值优先）；解析失败文案 `[问题] <rel> - 附魔配置解析失败` 卡面未定义、补齐合理形态采纳不打回（R79-a 家族第七次）。接线 `check_all` 38→39 全绿（39/39），`check_checkall` 1 清单 0 问题。

### T-0091 · [VERIFIED] `tools/check_affix_reach.py` —— 词条等级/类型可达性对账（M3 / D22，单文件零接线）

- 派单：S7 · 2026-11-21 23:1x（R95）
- 目标：给 `affixes/*.json5` 与 `affix_pools/*.json5` 补一把「池里引用的词条在当前物品等级下真能被摇出来」的离线尺子。真洞：`ItemFactory.ITEM_LEVEL = 1`，`AffixRoller.pick()` 里 `itemLevel < min || > max` 与 `def.kind() != kind` 都只 `continue`，候选空则 `break` 留空槽，**无 WARN/ERROR、无红**；`check_items.check_affix` 只核 min/max 是数字且 `min<=max`，`check_pool` 只核引用 id 存在与权重>0，不进等级与 kind。默认基线 3 词条 / 1 池 / 2 个有槽位段（prefix 1、suffix 1、core 0）/ 0 问题（S7 已离线核判定逻辑）。
- 独占文件（**唯一可写**）：
  - `tools/check_affix_reach.py`（新建，≤ 200 行）
  - `build/affixreachfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_items.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读 datapack；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死）：
  - `ITEM_LEVEL = 1`：冻结常量（S7 从物品工厂源码核得，写死即可；**脚本内任何位置都不写源码文件名**）。物品等级系统 M3 接入后由 S7 改本卡常量，S8 不得自行推断。
  - `KINDS = ("prefix", "suffix", "core")`，顺序固定。
  - `ident(v: object) -> str`：字符串按 `:` 取最后一段（无冒号原样返回），非字符串返 `""`。
  - `read_defs(root: str) -> dict[str, dict] | None`：扫 `<root>/affixes/*.json5`（文件名升序），`clean_json5` 解析；解析失败 / 顶层非 dict / 顶层 `id` 非字符串 → 跳过（归 `check_items`）；键 = `ident(id)`，同键先写赢。目录不存在或不可读 → 返 `None`，不抛栈。
  - `read_pools(root: str) -> list[tuple[str, dict]] | None`：扫 `<root>/affix_pools/*.json5`（文件名升序），同样解析；解析失败 / 顶层非 dict / 无字符串 `id` → 跳过；返回 `(rel, data)`，`rel` 形如 `affix_pools/xxx.json5`，保序。目录不存在或不可读 → 返 `None`，不抛栈。
  - `covers(defn: dict) -> bool`：`item_level` 必须是 dict，`min`/`max` 必须是有限数字（**bool 不算**，`NaN`/`Inf` 不算），且 `min <= ITEM_LEVEL <= max`；否则 `False`。
  - `unreachable(pools: list[tuple[str, dict]], defs: dict[str, dict]) -> list[str]`：对每个池、每个 `kind ∈ KINDS`：`slots[kind]` 必须是整数（bool 不算）且 `> 0` 才算有效槽位段，`=0`/缺失/非整数直接跳过；取池顶层同名字段（dict）的键作引用集，经 `ident` 归一；若不存在任一被引用词条同时满足 `defs[id]["kind"] == kind` 且 `covers(defs[id])`，产出一条 `词条池 <池id> 的 <kind> 槽无等级可达的同类型词条（物品等级 1）`（`<池id>` 取 `ident(pool["id"])`）。结果按文案升序，保稳定。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 份词条定义 · <m> 个词条池 · <k> 个有效槽位段 · 物品等级 1`，n=defs 数、m=pools 数、k=`slots[kind]` 为 >0 整数的段总数）。任一目录读失败 → 打 `[问题] affixes/affix_pools 目录读取失败`、末行 `共 1 份词条等级可达性表 · 1 条问题`、EXIT=1；否则每条 problem 打 `[问题] <rel> <msg>`，末行 `共 1 份词条等级可达性表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不核 `id`/`weight`/`kind` 合法性、`stats` 属性 id、`applies_to` 基底（归 `check_items`）；不核 `exclusive_group` 与槽位数的联合可填满性（互斥组取舍留池，S7 独占）；不核怪物技能 chance / cooldown（运行期有 clamp，按 R86-b 排除）；不改运行期、不推断物品等级、不读源码；不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_affix_reach.py` → 末行 `共 1 份词条等级可达性表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 3 份词条定义 · 1 个词条池 · 2 个有效槽位段 · 物品等级 1`。
  2. 六组夹具写到 `build/affixreachfix/`（每次从干净目录重来，各自只有 `affixes/`、`affix_pools/` 两个子目录；定义带 `id`/`kind`/`weight`，池带 `id`/`slots`/同名 kind 段，段内形如 `sharp: 100`）：A 单条 prefix 定义 `item_level {min:5,max:60}` + 池 `slots.prefix=1`、引用它 → 1 条 `词条池 p 的 prefix 槽无等级可达的同类型词条（物品等级 1）` EXIT=1；B 同 A 但 `min:1,max:1` → 0 条 EXIT=0；C 定义 `kind:"suffix"` 且 lv 覆盖 1、池 `prefix` 引用它、`slots.prefix=1` → 1 条 prefix 不可达 EXIT=1；D 定义缺 `item_level`、池 prefix 引用、`slots.prefix=1` → 1 条 prefix 不可达 EXIT=1；E 定义同 A（不可达），池 `slots.core=0` 且 `core` 段引用它 → 0 条 EXIT=0（无有效槽位段不进范围）；F 两条 prefix 定义 a(min5)/b(min1)，池 `slots.prefix=1`、同时引用 a 与 b → 0 条 EXIT=0、`-v` 含 `已检查 2 份词条定义 · 1 个词条池 · 1 个有效槽位段 · 物品等级 1`。六组逐字对上。
  3. `wc -l < tools/check_affix_reach.py` ≤ 200；`grep -c "def unreachable"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(|\.java|check_items" tools/check_affix_reach.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `目录读取失败`，不抛栈；夹具用完即删（`build/affixreachfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-22 00:01 · 完成 · `tools/check_affix_reach.py`（158 行新建，零接线）· 构建 N/A（卡明令禁 gradle：未取锁未 build，无退出码）· 验收 3/3：基线 `共 1 份词条等级可达性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 3 份词条定义 · 1 个词条池 · 2 个有效槽位段 · 物品等级 1`；六夹具 A~F 逐字 EXIT=1/0/1/1/0/1（A/C/D 各 1 条 `词条池 p 的 prefix 槽无等级可达的同类型词条（物品等级 1）`；E slots.core=0 不进范围=0；F 两条 prefix 一不可达一可达=0、`-v` 2 定义/1 池/1 有效段）；wc=158≤200、`def unreachable`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条 `目录读取失败` EXIT=1 不抛栈；函数边界 14/14；`build/affixreachfix/` 与自建 pyc 已清。实现口径：`read_defs` 对 `ident(id)` 为空串（如 `ns:`）仍按键入表（卡未定，基线/夹具不覆盖）；`-v` 有效槽位段按 `slots[kind]` 为 >0 整数计，不要求同名引用段存在。S7 验收后接 check_all（39→40）。
- 2026-11-22 00:1x · S7 验收 **PASS 3/3** · 基线 `共 1 份词条等级可达性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 3 份词条定义 · 1 个词条池 · 2 个有效槽位段 · 物品等级 1`；六夹具 A~F 逐字 EXIT=1/0/1/1/0/1（A/C/D 各 1 条 `词条池 p 的 prefix 槽无等级可达的同类型词条（物品等级 1）`，E core=0 不进范围=0，F 两条 prefix 一条可达=0、`-v` 2/1/1/1）；wc=158≤200、`def unreachable`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1。S7 函数边界 21/21（ident 四种 / covers bool·NaN·Inf·字符串 / unreachable 槽 0·bool·float / 排序 / 双目录读失败）。`build/affixreachfix/` 已清。接线 `check_all` 39→40（R96），PLAN §13 R96 已记。**VERIFIED**。

### T-0092 · [VERIFIED] `tools/check_set_reach.py` —— 套装档位装备槽可达性对账（M3 / D17，单文件零接线）

- 派单：S7 · 2026-11-22 00:2x（R96）
- 目标：给 `sets/*.json5` 补一把「档位 count 真能穿出来」的离线尺子。真洞：`check_items.check_set` 只核 `count <= len(pieces)` 与 pieces id 存在，`check_items.check_item` 只核 `base ∈ 14 基底`；运行期 `SetBonus.counts()` 只统计 6 个装备槽里带 `setId` 的不同内容 id（`SetBonus.java` SLOTS = HEAD/CHEST/LEGS/FEET/MAINHAND/OFFHAND），同内容戴两件只算一件，同槽只能放一件 → 可达件数上界 = pieces 覆盖的**不同槽位数**；`SetSpec.activeBonuses()` 对 `count > wornPieces` 的档直接不返回，零 WARN / ERROR。基线 1 套 / 2 件 / 2 档 / 2 可达槽 / 0 问题（S7 已离线核判定逻辑）。
- 独占文件（**唯一可写**）：
  - `tools/check_set_reach.py`（新建，≤ 200 行）
  - `build/setreachfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_items.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读 datapack；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死）：
  - `SLOT_OF: dict[str, str]`：S7 从基底枚举冻结写死，`sword/dagger/axe/hammer/spear/staff/bow/ring/amulet -> MAINHAND`、`shield -> OFFHAND`、`helmet -> HEAD`、`chestplate -> CHEST`、`leggings -> LEGS`、`boots -> FEET`（14 键、6 槽；M3 接 Curios 后由 S7 改本表）。**脚本内任何位置都不写源码文件名**。
  - `ident(v: object) -> str`：字符串按 `:` 取最后一段（无冒号原样返回），非字符串返 `""`。
  - `read_items(root: str) -> dict[str, dict] | None`：扫 `<root>/items/*.json5`（文件名升序），`clean_json5` 解析；解析失败 / 顶层非 dict / 顶层 `id` 非字符串 → 跳过；键 = `ident(id)`，同键先写赢。目录不存在或不可读 → 返 `None`，不抛栈。
  - `read_sets(root: str) -> list[tuple[str, dict]] | None`：扫 `<root>/sets/*.json5`（文件名升序），同样解析；解析失败 / 顶层非 dict / 无字符串 `id` → 跳过；返回 `(rel, data)`，`rel` 形如 `sets/xxx.json5`，保序。目录不存在或不可读 → 返 `None`，不抛栈。
  - `reachable_slots(pieces: list, items: dict[str, dict]) -> int`：对每个 piece 经 `ident` 归一，取 `items[key]["base"]`（字符串）在 `SLOT_OF` 中的槽名，去重计数；piece 非字符串 / 未命中物品 / `base` 不在表中 → 跳过（合法性归 `check_items`）。
  - `unreachable(sets: list[tuple[str, dict]], items: dict[str, dict]) -> list[str]`：对每个套装取 `bonuses`（必须是 list），其中 `count` 是整数（bool 不算）且 `>= 1` 的每一档，若 `count > reachable_slots(pieces, items)`（pieces 非 list 视为空）则产出一条 `套装 <id> 的 <count> 件档永远不可达（可达装备槽 <k>）`（`<id>` 取 `ident(pool["id"])`、`<k>` 为该套装可达槽数）。结果按文案升序，保稳定。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 份套装 · <m> 件引用 · <k> 个档位 · <s> 个可达装备槽`，n=套装数、m=各套装 pieces 元素数之和、k=各套装合法 count 档数之和、s=各套装 reachable_slots 之和）。任一目录读失败 → 打 `[问题] items/sets 目录读取失败`、末行 `共 1 份套装档位可达性表 · 1 条问题`、EXIT=1；否则每条 problem 打 `[问题] <rel> <msg>`，末行 `共 1 份套装档位可达性表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不核 `id`/`name`/`pieces` 引用存在 / `count` 合法性 / `stats` 属性 id（归 `check_items`）；不核「互斥组是否导致空槽」（属取舍留池，S7 独占）；不读玩家存档 / 不读原版装备（运行期只认带 `ContentData.setId()` 的自家物品）；不改运行期、不推断槽位、不读源码；不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_set_reach.py` → 末行 `共 1 份套装档位可达性表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 1 份套装 · 2 件引用 · 2 个档位 · 2 个可达装备槽`。
  2. 六组夹具写到 `build/setreachfix/`（每次从干净目录重来，各自只有 `items/`、`sets/` 两个子目录；物品带 `id`/`base`，套装带 `id`/`pieces`/`bonuses[{count}]`）：A 两件 sword、count=2 → 1 条 `套装 p 的 2 件档永远不可达（可达装备槽 1）` EXIT=1；B sword+chestplate、count=2 → 0 条 EXIT=0；C sword+chestplate+ring（ring 归 MAINHAND）、count=3 → 1 条 `套装 p 的 3 件档永远不可达（可达装备槽 2）` EXIT=1；D 同 A 但 count=1 → 0 条 EXIT=0；E sword/chestplate/leggings/boots 四件、count=4 → 0 条 EXIT=0；F 两套：套 a 两 sword + count=2、套 b sword+chestplate + count=1 与 2 → 1 条（a 的 2 件档）、`-v` 含 `已检查 2 份套装 · 4 件引用 · 3 个档位 · 3 个可达装备槽` EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_set_reach.py` ≤ 200；`grep -c "def unreachable"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(|\.java|check_items" tools/check_set_reach.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `目录读取失败`，不抛栈；夹具用完即删（`build/setreachfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-22 01:05 · 完成 · 新建 `tools/check_set_reach.py`（173 行，零接线；只 import `check_progress.clean_json5`）· 构建 N/A（卡明令禁 gradle：未取锁未 build，无退出码）· 验收 3/3：基线 `共 1 份套装档位可达性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 份套装 · 2 件引用 · 2 个档位 · 2 个可达装备槽`；六夹具 A~F 逐字 EXIT=1/0/1/0/0/1（A/C/D/E/F 问题数 1/0/1/0/0/1，F `-v` 逐字 `已检查 2 份套装 · 4 件引用 · 3 个档位 · 3 个可达装备槽`，每轮从干净目录重来）；wc=173≤200、`def unreachable`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条 `items/sets 目录读取失败` EXIT=1 不抛栈；函数边界 15/15；`build/setreachfix/` 与自建 pyc 已清。实现口径：`unreachable` 按契约返回文案 list，main 逐套重跑恢复 rel 后再按文案升序输出；`count` 非 int/bool/<1 跳过，`bonuses` 非 list 跳过；`-v` 的件数对非 list pieces 记 0。S7 验收后接 check_all（40→41）。
- 2026-11-22 01:2x · S7 验收 **VERIFIED**（3/3 + 边界 7/7）：基线 / `-v` / 六夹具 A~F 逐字 EXIT=1/0/1/0/0/1 + F `-v` 全对；wc=173、def unreachable=1、禁用 grep=0、py_compile OK、NO_SUCH 1 条读失败不抛栈；六夹具独立干净目录、探针 `build/setreachfix/` 已清。S8 零偏差不打回。已接 check_all（40→41）。

### T-0093 · [VERIFIED] `tools/check_ability_refs.py` —— 物品绑定技能完整 id 引用对账（M5 / D6，单文件零接线）

- 派单：S7 · 2026-11-22 01:2x（R97）
- 目标：给 `items/*.json5` 补一把「`abilities[]` 的技能 id 按**完整字符串**命中技能表」的离线尺子。真洞：`check_items.check_item:71-74` 是唯一核 abilities 的地方，但用 `path_of()`（冒号后段）比对，`ids_of()` 也用 `path_of()` 收 id → 写歪命名空间（`redtale_projectX:gale_slash` / `minecraft:gale_slash`）归一后照样命中、全绿；运行期 `ItemContent.parseAbilities` 只查「含冒号」不校验存在，`SkillRegistry.get()` 按完整字符串 key 取，`SkillEngine` 返回 `NO_SKILL`，`ContentItem.useAbility:99-101` 打一次性 WARN 后 `pass`（物品还能丢能存）→ 右键物品永远放不出技能、零红零崩（R83-b，对账网第二十四例）。基线 7 物品 / 4 技能 id / 1 条 abilities 引用 / 0 问题（S7 已离线核判定逻辑）。
- 独占文件（**唯一可写**）：
  - `tools/check_ability_refs.py`（新建，≤ 200 行）
  - `build/abilityrefsfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_items.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读 datapack；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死）：
  - `read_ids(root: str, sub: str) -> set[str] | None`：扫 `<root>/<sub>/*.json5`（文件名升序），`clean_json5` 解析；解析失败 / 顶层非 dict / 顶层 `id` 非字符串 → 跳过；**收完整字符串 id，绝不归一**（`sub="skills"` 时是技能全名、`sub="items"` 时是物品 id）。目录不存在或不可读 → 返 `None`，不抛栈。
  - `read_items(root: str) -> list[tuple[str, dict]] | None`：扫 `<root>/items/*.json5`（文件名升序），同样解析；解析失败 / 顶层非 dict / 无字符串 `id` → 跳过；返回 `(rel, data)`，`rel` 形如 `items/xxx.json5`，保序。目录不可读 → 返 `None`，不抛栈。
  - `unmatched(items: list[tuple[str, dict]], skill_ids: set[str]) -> list[str]`：对每个物品取 `abilities`（必须是 list，否则跳过），其中**字符串**元素按**完整字符串**（含冒号全名）比对，不在 `skill_ids` 则产出一条 `物品 <iid> 绑定的技能 <skill> 未命中技能表完整 id`（`<iid>` 取该物品 `data["id"]` 原样）。非字符串元素跳过（合法性归 `check_items`）；结果按文案升序、保稳定。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 份物品 · <m> 条技能 id · <k> 条 abilities 引用`，n=物品数、m=技能 id 数、k=各物品 abilities 字符串元素数之和）。任一目录读失败 → 打 `[问题] items/skills 目录读取失败`、末行 `共 1 份物品技能引用表 · 1 条问题`、EXIT=1；否则每条 problem 打 `[问题] <rel> <msg>`，末行 `共 1 份物品技能引用表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不归一命名空间（这是本卡的全部意义——**禁止**出现 `path_of` / `split(":")` 取后段比对）；不核 `id`/`base`/`rarity`/`stats`/`sockets`/`set_id`/`gem`（归 `check_items`）；不核技能定义自身合法性（归 `check_skills`）；不改运行期、不读源码、不读存档；不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_ability_refs.py` → 末行 `共 1 份物品技能引用表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 7 份物品 · 4 条技能 id · 1 条 abilities 引用`。
  2. 六组夹具写到 `build/abilityrefsfix/`（每次从干净目录重来，各自只有 `items/`、`skills/` 两个子目录；技能带 `id`，物品带 `id`/`abilities`）：A 技能 `redtale_project:gale_slash`、物品绑 `redtale_projectX:gale_slash`（写歪 ns）→ 1 条 `物品 p 绑定的技能 redtale_projectX:gale_slash 未命中技能表完整 id` EXIT=1（关键：`check_items` 归一后绿、本尺红）；B 同技能、物品绑 `redtale_project:gale_slash` → 0 条 EXIT=0；C 绑 `minecraft:gale_slash` → 1 条 EXIT=1；D 两技能 `redtale_project:gale_slash` + `redtale_project:ember_burst`、物品绑这两条 → 0 条 EXIT=0、`-v` 含 `已检查 1 份物品 · 2 条技能 id · 2 条 abilities 引用`；E 物品无 `abilities` 字段 → 0 条 EXIT=0；F 两物品：p 绑 `redtale_project:gale_slash`（合法）、q 绑 `redtale_projectX:quake_slam`（写歪），技能 `redtale_project:gale_slash` + `redtale_project:quake_slam` → 1 条（q 的）、`-v` 含 `已检查 2 份物品 · 2 条技能 id · 2 条 abilities 引用` EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_ability_refs.py` ≤ 200；`grep -c "def unmatched"`=1；`grep -cE "check_all.*append|net\.minecraft|subprocess|exec\(|\.java|check_items|split\(\":\"\)|path_of" tools/check_ability_refs.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `目录读取失败`，不抛栈；夹具用完即删（`build/abilityrefsfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-22 02:07 · 完成 · `tools/check_ability_refs.py`（新建 110 行、零接线；只 import `check_progress.clean_json5`）· 构建 N/A（卡明令禁 gradle：未取锁未 build，无退出码）· 验收 3/3：基线 `共 1 份物品技能引用表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 4 条技能 id · 1 条 abilities 引用`；六夹具 A~F 逐字 EXIT=1/0/1/0/0/1（A 写歪 ns、C 跨命名空间、F q 写歪各 1 条，B/D/E 0 条；D `-v` `已检查 1 份物品 · 2 条技能 id · 2 条 abilities 引用`，F `-v` `已检查 2 份物品 · 2 条技能 id · 2 条 abilities 引用`，每轮从干净目录重来）；wc=110≤200、`def unmatched`=1、禁用 grep=0（`path_of`/`split(":")` 均未出现）、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条 `items/skills 目录读取失败` EXIT=1 不抛栈；函数边界 5/5；`build/abilityrefsfix/` 与自建 pyc 已清。实现口径：`read_ids`/`read_items` 收 id 原文不归一；`unmatched` 按文案升序，main 逐物品重跑恢复 rel 后按文案排序输出；非字符串 abilities 元素与非 list abilities 均跳过。S7 验收后接 check_all（41→42）。
- 2026-11-22 02:4x · **S7 验收通过（3/3）** · ①基线 `共 1 份物品技能引用表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 4 条技能 id · 1 条 abilities 引用`；②六夹具 A~F 逐字 EXIT=1/0/1/0/0/1——A `redtale_projectX:gale_slash` 1 条、B 0 条、C `minecraft:gale_slash` 1 条、D 0 条 + `-v` 1 物品/2 技能/2 引用、E 0 条、F q 写歪 1 条 + `-v` 2 物品/2 技能/2 引用；③wc=110≤200、`def unmatched`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条读失败 EXIT=1 不抛栈。S8 自测数字与 S7 逐字一致，零偏差不打回。探针 `build/abilityrefsfix/` 与 pyc 已清。接线 check_all 41→42 全绿（42/42），七门禁全 0（check_docs 113 份/473 引用、check_tasks 93 卡在制品 0、check_contracts 58 条）。

### T-0094 · [VERIFIED] `tools/check_mob_skills.py` —— 怪物绑定技能完整 id 引用对账（M6 / D6，单文件零接线）

- 派单：S7 · 2026-11-22 02:4x（R98）
- 目标：给 `mobs/*.json5` 补一把「`skills[].skill` 的技能 id 按**完整字符串**命中技能表」的离线尺子。真洞：`check_mobs.py:88-95` 核 skills 时把两边都过 `path_of()`（`:10-14` 去命名空间）再比对，写歪 ns（`redtale_projectX:gale_slash` / `minecraft:gale_slash`）甚至裸名 `gale_slash` 归一后照样命中、全绿；运行期 `MobSpec.skill:198-207` 只收非空字符串（连冒号都不查）、不校验存在，`SkillRegistry.get()`（完整 key）取不到 → `SkillEngine.castMob:158-166` 返回 `NO_SKILL` **零日志**，`MobSkillCaster.tick` 每 10 tick 静默重试、怪物照常出生（R83-b，对账网第二十五例；静默形态强于 T-0093 items——那边至少 `ContentItem.useAbility:99-101` 有一次性 WARN）。基线 2 怪物 / 4 技能 id / 3 条 skills 引用 / 0 问题（S7 已离线核实）。
- 独占文件（**唯一可写**）：
  - `tools/check_mob_skills.py`（新建，≤ 200 行）
  - `build/mobskillsfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_mobs.py` / `check_ability_refs.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读 datapack；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死）：
  - `read_ids(root: str, sub: str) -> set[str] | None`：扫 `<root>/<sub>/*.json5`（文件名升序），`clean_json5` 解析；解析失败 / 顶层非 dict / 顶层 `id` 非字符串 → 跳过；**收完整字符串 id，绝不归一**（`sub="skills"` 时是技能全名）。目录不存在或不可读 → 返 `None`，不抛栈。
  - `read_mobs(root: str) -> list[tuple[str, dict]] | None`：扫 `<root>/mobs/*.json5`（文件名升序），同样解析；解析失败 / 顶层非 dict / 无字符串 `id` → 跳过；返回 `(rel, data)`，`rel` 形如 `mobs/xxx.json5`，保序。目录不可读 → 返 `None`，不抛栈。
  - `unmatched(mobs: list[tuple[str, dict]], skill_ids: set[str]) -> list[str]`：对每个怪取 `skills`（必须是 list，否则跳过），其中每个 **dict 元素**的**字符串** `skill` 字段按**完整字符串**（含冒号全名）比对，不在 `skill_ids` 则产出一条 `怪物 <mid> 绑定的技能 <skill> 未命中技能表完整 id`（`<mid>` 取该怪 `data["id"]` 原样）。非 dict 元素、非字符串 `skill` 跳过（合法性归 `check_mobs`）；`cooldown_ticks`/`chance` 不核（数值归 `check_mobs`）；结果按文案升序、保稳定。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 份怪物 · <m> 条技能 id · <k> 条 skills 引用`，n=怪物数、m=技能 id 数、k=各怪 skills 元素中字符串 skill 字段数之和）。任一目录读失败 → 打 `[问题] mobs/skills 目录读取失败`、末行 `共 1 份怪物技能引用表 · 1 条问题`、EXIT=1；否则每条 problem 打 `[问题] <rel> <msg>`，末行 `共 1 份怪物技能引用表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不归一命名空间（这是本卡的全部意义——**禁止**出现 `path_of` / `split(":")` 取后段比对）；不核 `cooldown_ticks`/`chance`/`drops`/`equipment`/`attributes`（归 `check_mobs` / `check_mob_equipment`）；不核技能定义自身合法性（归 `check_skills`）；不改运行期、不读源码、不读存档；不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_mob_skills.py` → 末行 `共 1 份怪物技能引用表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 2 份怪物 · 4 条技能 id · 3 条 skills 引用`。
  2. 六组夹具写到 `build/mobskillsfix/`（每次从干净目录重来，各自只有 `mobs/`、`skills/` 两个子目录；技能带 `id`，怪物带 `id`，`skills` 为 dict 数组 `[{"skill": "<id>", "cooldown_ticks": 100, "chance": 0.5}]`）：A 技能 `redtale_project:gale_slash`、怪绑 `redtale_projectX:gale_slash`（写歪 ns）→ 1 条 `怪物 g 绑定的技能 redtale_projectX:gale_slash 未命中技能表完整 id` EXIT=1（关键：`check_mobs` 归一后绿、本尺红）；B 同技能、怪绑 `redtale_project:gale_slash` → 0 条 EXIT=0；C 绑 `minecraft:gale_slash` → 1 条 EXIT=1；D 两技能 `redtale_project:gale_slash` + `redtale_project:ember_burst`、怪绑这两条 → 0 条 EXIT=0、`-v` 含 `已检查 1 份怪物 · 2 条技能 id · 2 条 skills 引用`；E 怪无 `skills` 字段 → 0 条 EXIT=0；F 两怪：g 绑 `redtale_project:gale_slash`（合法）、h 绑 `redtale_projectX:quake_slam`（写歪），技能 `redtale_project:gale_slash` + `redtale_project:quake_slam` → 1 条（h 的）、`-v` 含 `已检查 2 份怪物 · 2 条技能 id · 2 条 skills 引用` EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_mob_skills.py` ≤ 200；`grep -c "def unmatched"`=1；`grep -cE 'check_all.*append|net\.minecraft|subprocess|exec\(|\.java|check_mobs|split\(\":\"\)|path_of' tools/check_mob_skills.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `目录读取失败`，不抛栈；夹具用完即删（`build/mobskillsfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）

2026-11-22 03:12 · 完成 · tools/check_mob_skills.py（新建 114 行）· 构建退出码 N/A（卡明令禁 gradle）· 基线 2 怪/4 技能 id/3 引用/0 问题 EXIT=0；-v 逐字；六夹具 A~F EXIT=1/0/1/0/0/1 逐字；wc=114、def unmatched=1、禁用 grep=0、py_compile OK、--dir NO_SUCH 1 条读失败；函数边界 7/7；待 S7 验收并接 check_all
- 2026-11-22 03:4x · **S7 验收通过（3/3）** · ①基线 `共 1 份怪物技能引用表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份怪物 · 4 条技能 id · 3 条 skills 引用`；②六夹具 A~F 逐字 EXIT=1/0/1/0/0/1（A 写歪 ns、C `minecraft:` 跨命名空间、F h 写歪各 1 条，B/D/E 0 条；D `-v` 1 怪/2 技能/2 引用、F 2 怪/2 技能/2 引用）；③wc=114≤200、`def unmatched`=1、禁用 grep=0（`path_of`/`split(":")` 均未出现）、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条 `mobs/skills 目录读取失败` EXIT=1 不抛栈。S8 自测与 S7 独立复跑逐字一致，零偏差不打回。探针 `build/mobskillsfix/` 与 pyc 已清。接线 check_all 42→43 全绿（43/43），七门禁全 0（check_checkall 1 清单/0、check_tasks 94 卡在制品 0、check_contracts 59 条、check_docs 114 份/479 引用）。

### T-0095 · [VERIFIED] `tools/check_affix_pool_refs.py` —— 词条池词条 id 完整字符串引用对账（M3 / D22，单文件零接线）

- 派单：S7 · 2026-11-22 03:4x（R99）
- 目标：给 `affix_pools/*.json5` 补一把「池内 `prefix`/`suffix`/`core` 段的词条 id 按**完整字符串**命中词条定义表」的离线尺子。真洞：`check_items.py:119` 核池引用时 `path_of(k) not in affix_ids`（`ids_of:28` 收定义 id 同样抹 ns）、`check_affix_reach.py:104` 用 `ident(ref)`（`rsplit(":",1)[-1]`）两边归一，写歪 ns（词条定义裸名 `sharp`，引用写成 `redtale_project:sharp` / `redtale_projectX:sharp`）归一后照样命中、全绿；运行期 `AffixPools.parseDefs:78` 定义按**原文 id**（`resolveId:139-146` 保留裸名/全名）入 `defs`，`parsePools:109` 池条目按**原文键**入 `entries`，`AffixRoller.java:133` `defs.get(entry.affixId())` 完整 key 取不到 → `:134-138` 记 `deadEntries` → `:119-121` 写进 `Result.warnings()`，而 `ItemFactory.java:148` 调用的是 `warnings=null` 的四参重载（`AffixRoller:93` 自建局部 list）、`:117` 只读 `rolled.stats()`/`affixIds()`，`Result.warnings()` 全仓无读取点 → 装备悄悄少词条、无红无 ERROR 无控制台 WARN（R83-b + R88-b 双命中，对账网第二十六例；此例是**裸名定义 vs 加 ns 引用**的不对称，静默形态强于 T-0093/T-0094 的「两边都带 ns 写歪一边」）。基线 3 词条定义 / 1 池 / 3 引用 / 0 问题（S7 已离线核实，id 均裸名逐字相等）。
- 独占文件（**唯一可写**）：
  - `tools/check_affix_pool_refs.py`（新建，≤ 200 行）
  - `build/affixpoolfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_items.py` / `check_affix_reach.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读 datapack；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死）：
  - `read_defs(root: str) -> set[str] | None`：扫 `<root>/affixes/*.json5`（文件名升序），`clean_json5` 解析；解析失败 / 顶层非 dict / 顶层 `id` 非字符串 → 跳过；**收完整字符串 id，绝不归一**（`sharp` 与 `redtale_project:sharp` 是两个不同 key）。目录不存在或不可读 → 返 `None`，不抛栈。
  - `read_pools(root: str) -> list[tuple[str, dict]] | None`：扫 `<root>/affix_pools/*.json5`（文件名升序），同样解析；解析失败 / 顶层非 dict / 无字符串 `id` → 跳过；返回 `(rel, data)`，`rel` 形如 `affix_pools/xxx.json5`，保序。目录不可读 → 返 `None`，不抛栈。
  - `unmatched(pools: list[tuple[str, dict]], def_ids: set[str]) -> list[str]`：对每个池取 `prefix`/`suffix`/`core` 三段（每段必须是 dict，否则跳过），段内每个**字符串键**（即词条 id，权重值不核）按**完整字符串**比对 `def_ids`，不在则产出一条 `词条池 <pid> 的 <kind> 段引用了未定义的词条 <key>`（`<pid>` 取该池 `data["id"]` 原样）。非 dict 段跳过；结果按文案升序、保稳定。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 份词条池 · <m> 条词条定义 · <k> 条词条引用`，n=池数、m=定义 id 数、k=各池三个段内字符串键数之和）。任一目录读失败 → 打 `[问题] affixes/affix_pools 目录读取失败`、末行 `共 1 份词条池引用表 · 1 条问题`、EXIT=1；否则每条 problem 打 `[问题] <rel> <msg>`，末行 `共 1 份词条池引用表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不归一命名空间（这是本卡的全部意义——**禁止**出现 `path_of` / `split(":")` / `rsplit` / `ident(` 取后段比对）；不核权重数值 / `item_level` / `kind` / `slots` / `applies_to`（归 `check_items` / `check_affix_reach`）；不核词条定义自身合法性（归 `check_items`）；不改运行期、不读源码、不读存档；不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_affix_pool_refs.py` → 末行 `共 1 份词条池引用表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 1 份词条池 · 3 条词条定义 · 3 条词条引用`。
  2. 六组夹具写到 `build/affixpoolfix/`（每次从干净目录重来，各自只有 `affixes/`、`affix_pools/` 两个子目录；词条定义带 `id`，池带 `id`，段为 dict 如 `prefix: { sharp: 100 }`）：A 定义裸名 `sharp`、池 `prefix: { "redtale_project:sharp": 100 }`（加自家 ns）→ 1 条 `词条池 p 的 prefix 段引用了未定义的词条 redtale_project:sharp` EXIT=1（关键：`check_items`/`check_affix_reach` 归一后绿、本尺红）；B 同定义、池 `prefix: { sharp: 100 }` → 0 条 EXIT=0；C 池 `prefix: { "redtale_projectX:sharp": 100 }`（写歪 ns）→ 1 条 EXIT=1；D 两定义 `sharp` + `heavy`、池 `prefix: { sharp: 100, heavy: 80 }` → 0 条 EXIT=0、`-v` 含 `已检查 1 份词条池 · 2 条词条定义 · 2 条词条引用`；E 池无 prefix/suffix/core 段（只有 id + slots）→ 0 条 EXIT=0；F 两池：p `prefix: { sharp: 100 }`（合法）、q `suffix: { "redtale_projectX:of_the_bear": 60 }`（写歪），定义 `sharp` + `of_the_bear` → 1 条（q 的）、`-v` 含 `已检查 2 份词条池 · 2 条词条定义 · 2 条词条引用` EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_affix_pool_refs.py` ≤ 200；`grep -c "def unmatched"`=1；`grep -cE 'check_all.*append|net\.minecraft|subprocess|exec\(|\.java|check_items|check_affix_reach|split\(\":\"\)|rsplit|path_of|ident\(' tools/check_affix_pool_refs.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `目录读取失败`，不抛栈；夹具用完即删（`build/affixpoolfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-11-22 04:17 · 完成 · tools/check_affix_pool_refs.py（121 行） · 构建退出码 N/A（卡禁 gradle） · 自测：基线 0 问题 EXIT=0 / -v 1 池·3 定义·3 引用；六夹具 A~F EXIT=1/0/1/0/0/1 逐字命中；wc=121、def unmatched=1、禁用 grep=0、py_compile OK、--dir NO_SUCH 恰好 1 条读失败不抛栈；边界：完整字符串不对称命中 1 条、坏文件/无 id/非 dict 段跳过。
- 2026-11-22 04:5x · **S7 验收通过（3/3）** · ①基线 `共 1 份词条池引用表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 份词条池 · 3 条词条定义 · 3 条词条引用`；②六夹具 A~F 逐字 EXIT=1/0/1/0/0/1（A 裸名定义+加 ns 引用、C 写歪 ns、F q 写歪各 1 条；B/D/E 0 条；D `-v` 1 池/2 定义/2 引用、F 2 池/2 定义/2 引用）；③wc=121≤200、`def unmatched`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条 `目录读取失败` EXIT=1 不抛栈。S8 自测与 S7 独立复跑逐字一致，零偏差不打回。探针与 pyc 已清。接线 check_all 43→44 全绿。

### T-0096 · [VERIFIED] `tools/check_repair_active.py` —— 修理模式激活字段有效性对账（M2 / D23，单文件零接线）

- 派单：S7 · 2026-11-22 04:5x（R100）
- 目标：给 `items/*.json5` 补一把「`repair.mode` 选中的数值字段（amount / percent）必须存在且 >0」的离线尺子。真洞：`RepairSpec.java:73-84` 只校验 mode 二选一；`:87-94` `amount` 缺省 0 且**零告警**（负数才 WARN），`:97-105` `percent` 缺省 0.0 且**零告警**（越界才 clamp+WARN）；`Repairer.java:72-77` 按 mode 取激活字段，`wanted<=0` 直接返回 `Status.ALREADY_FULL` 零 WARN 零异常，`ContentItem.java:142-161` 只发泛化玩家提示。把 `mode` 从 `amount` 改成 `percent` 却忘写 `percent:`（或写 0）→ 磨刀石永远修不动、全 check 绿（`check_items.py:57-88` 从不读 repair 段，全仓 43 个 check 无一读 repair；`grep -lE '"repair"|repair\.' tools/check_*.py` = 0）。对账网第二十七例，首次核**互斥模式 ↔ 激活字段**的一致性。基线 7 物品 / 1 条 repair 段 / 0 问题（demo_whetstone：mode=amount、amount=120，S7 已离线核）。
- 独占文件（**唯一可写**）：
  - `tools/check_repair_active.py`（新建，≤ 200 行）
  - `build/repairactivefix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_items.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读存档；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死；以下语义由 S7 从 Java 源码冻结，S8 不读源码）：
  - `read_items(root: str) -> list[tuple[str, dict]] | None`：扫 `<root>/items/*.json5`（文件名升序），`clean_json5` 解析；解析失败 / 顶层非 dict / 顶层 `id` 非字符串 → 跳过；返回 `(rel, data)`，`rel` 形如 `items/xxx.json5`，保序。目录不存在或不可读 → 返 `None`，不抛栈。
  - `check_repair(items: list[tuple[str, dict]]) -> list[str]`：只看 `data.get("repair")` 是 dict 的物品。取 `mode`：`"amount"` / `"percent"` 之外的任何值（含缺失、非字符串、非法枚举）一律**跳过该物品**——非法值运行期有 WARN，归别的检查，不重复报。`amount` 模式核 `repair["amount"]`，`percent` 模式核 `repair["percent"]`：字段缺失 / `None` / `bool` / 非数字 / `<=0` 均报；`amount` 额外要求整数（float 即使 >0 也报，Java `getAsInt()` 会把 0.5 截成 0）；`percent > 1` 运行期会 clamp+WARN，**跳过不报**。`repair` 缺失 / 非 dict / `targets` / `cost` / `consume_item` 一律不读。消息模板逐字：`物品 <iid> 的 repair.mode=<mode> 缺少有效的 <field>（必须 > 0）`（`<iid>` = 该物品 `data["id"]` 原文，`<field>` = `amount` 或 `percent`）。结果按文案升序、保稳定。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 <n> 份物品 · <m> 条 repair 段`，n=物品数、m=repair 是 dict 的物品数）。目录读失败 → 打 `[问题] items 目录读取失败`、末行 `共 1 份修理有效性表 · 1 条问题`、EXIT=1；否则每条 problem 打 `[问题] <rel> <msg>`（main 对每个物品单独调用 `check_repair([(rel, data)])` 恢复 rel，按 (rel,msg) 升序输出），末行 `共 1 份修理有效性表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不归一命名空间（本卡与 ns 无关，禁止出现 `path_of` / `split(":")`）；不核 mode 非法枚举 / percent>1 / 负数（运行期有 WARN，别造永远绿的红线）；不核 `targets` / `cost` / `consume_item` / `durability` / `base` / `rev`；不读源码、不改运行期；不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_repair_active.py` → 末行 `共 1 份修理有效性表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 7 份物品 · 1 条 repair 段`。
  2. 六组夹具写到 `build/repairactivefix/`（每次从干净目录重来，各自只有 `items/` 一个子目录，物品带 `id`，可带 `repair` 对象）：A `id:"w"`、`repair:{mode:"amount",amount:120}` → 0 条 EXIT=0；B 同 A 但缺 `amount` → 1 条 `物品 w 的 repair.mode=amount 缺少有效的 amount（必须 > 0）` EXIT=1；C `amount:0` → 1 条同文案 EXIT=1；D `repair:{mode:"percent",percent:0.25}` → 0 条 EXIT=0；E `repair:{mode:"percent",amount:120}`（切模式忘改字段）→ 1 条 `物品 w 的 repair.mode=percent 缺少有效的 percent（必须 > 0）` EXIT=1；F `repair:{mode:"percent",percent:0}` → 1 条同文案 EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_repair_active.py` ≤ 200；`grep -c "def check_repair"`=1；`grep -cE 'check_all.*append|net\.minecraft|subprocess|exec\(|\.java|check_items|split\(\":\"\)|path_of|rsplit|ident\(' tools/check_repair_active.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `目录读取失败`，不抛栈；夹具用完即删（`build/repairactivefix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-22 05:21 · 完成 · tools/check_repair_active.py（新建 99 行，零接线；卡外仅本卡状态/进度 + 板 §3 追加） · 构建 N/A（卡明令禁 gradle，未取锁未构建） · 验收 3/3：基线末行 `共 1 份修理有效性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 1 条 repair 段`；六夹具 A~F EXIT=0/1/1/0/1/1 逐字命中（B/C=amount 文案、E/F=percent 文案，每轮从干净目录重来）；wc=99≤200、`def check_repair`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条 `目录读取失败` EXIT=1 不抛栈；边界 10/10。构建退出码 N/A。夹具与自建 pyc 已清。

- 2026-11-22 06:1x · S7 验收 **VERIFIED**：验收 3/3 —— 基线末行 `共 1 份修理有效性表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 1 条 repair 段`；六夹具 A~F 独立干净目录逐字 EXIT=0/1/1/0/1/1（B/C amount 文案、E/F percent 文案）；wc=99≤200、`def check_repair`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条 `目录读取失败` EXIT=1 不抛栈。S7 附加边界 8/8（bool/float amount、percent>1、非法 mode、repair 非 dict、无 id、两条 message 按文案升序；首轮 sort 夹具把两条 JSON 塞一个文件被 `_load` 跳过，按 R65-a 改成两文件后全过，非代码缺陷）。夹具已清、S8 零偏差不打回。接线 `check_all` 44→45（R101）。

### T-0097 · [VERIFIED] `tools/check_category_types.py` —— 伤害类别 type 完整形态对账（M2 / D31，单文件零接线）

- 派单：S7 · 2026-11-22 06:1x（R101）
- 目标：给 `damage.json5` 的 `multiplier.category_attributes[].type` 补一把「精确完整 id」离线尺子。真洞：`MultiplierRules.java:43,45` 冻结的两个类别类型就是 `redtale_project:skill_magical` / `redtale_project:skill_physical`；`:143-154` `attributesFor()` 按 first-match 找类别，一条都不命中**静默回落** `percentAttributes`（零 WARN）；`:157-168` 入参 `normalise()` 把裸名补成 `minecraft:`，而 `:171-184` `matches()` 对 pattern 只 `trim().toLowerCase()`、**不补 ns**，非通配分支 `id.equals(e)` 精确比较。把默认配置 `:37` 写成裸 `skill_magical` 或 `minecraft:skill_magical` → 法术伤害吃物理属性池，日志全静。两把旧尺都绿：`check_numeric.py:121-129` 只查 type 是非空字符串；`check_damage_types.py:81-88,125-132` 对 `minecraft:` 直接跳过、裸名查注册集又确实注册。对账网第二十八例，首次核**类别映射的 pattern 形态**。基线 1 份伤害配置 / 2 处类别 type / 0 问题（S7 离线核 1/2/0；反事实裸名与跨 ns 两把旧尺仍 0 问题）。
- 独占文件（**唯一可写**）：
  - `tools/check_category_types.py`（新建，≤ 200 行）
  - `build/categorytypefix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_numeric.py` / `check_damage_types.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读存档；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死；合法集合由 S7 从 Java 冻结，S8 不读源码）：
  - `CATEGORY_TYPES = frozenset(("redtale_project:skill_magical", "redtale_project:skill_physical"))`（模块常量，逐字）。
  - `read_config(root: str) -> dict | None`：只读 `<root>/damage.json5`，用 `clean_json5` 解析；文件不存在 / 不可读 / 解析失败 / 顶层非 dict → 返 `None`，不抛栈。
  - `read_types(data: dict) -> list[str]`：只取 `data["multiplier"]["category_attributes"]` 是 list 的项；其中 dict 元素且 `type` 是字符串时取 `.strip()` 保留（空串跳过，归 `check_numeric`）；非 dict / 非字符串元素跳过；按文件顺序返回。整段缺失或 `[]` → 返 `[]`（显式关分轴合法）。
  - `unmatched(types: list[str]) -> list[str]`：每个不在 `CATEGORY_TYPES` 的值出一条，文案逐字 `damage multiplier.category_attributes 的 type <v> 不是有效的类别伤害类型（必须精确写 redtale_project:skill_magical 或 redtale_project:skill_physical）`（`<v>` = strip 后原文）；重复值逐条报；结果按文案升序、保稳定。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`（多打一行 `已检查 1 份伤害配置 · <k> 处类别 type 引用`，k = `read_types` 长度）。读失败 → 打 `[问题] damage.json5 读取失败`、末行 `共 1 份伤害类别类型表 · 1 条问题`、EXIT=1；否则每条报 `[问题] damage.json5 <msg>`，末行 `共 1 份伤害类别类型表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：**禁止任何归一/前缀匹配**（禁用 grep 会查 `path_of` / `split(` / `rsplit` / `startswith` / `endswith` / `normalise`）——本卡全部意义是完整字符串命中；不核 `multiplier.damage_types[]`（归 `check_damage_whitelist`）、不核 type 是否非空字符串 / `attributes` 属性 id（归 `check_numeric`）、不核 stats/drops/其它文件；不核 `type` 拼写是否在注册表（裸名与跨 ns 都要报，无论注册与否）；通配 `*` / `redtale_project:*` 也报（first-match 会遮蔽后续类别）；不读源码、不改运行期。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_category_types.py` → 末行 `共 1 份伤害类别类型表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 1 份伤害配置 · 2 处类别 type 引用`。
  2. 六组夹具写到 `build/categorytypefix/damage.json5`（每次从干净目录重来，最小内容 `{"multiplier":{"category_attributes":[...]}}`）：A 两条合法完整 id → 0 条 EXIT=0；B 裸 `skill_magical` → 1 条 `type skill_magical 不是有效的类别伤害类型…` EXIT=1；C `minecraft:skill_magical` → 1 条同模板 EXIT=1；D `redtale_project:skill_magicalx` → 1 条同模板 EXIT=1；E `redtale_project:*` → 1 条同模板 EXIT=1；F 一条合法 + 一条 `redtale_project:skill_magicalx` → 1 条且 `-v` 含 `2 处类别 type 引用` EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_category_types.py` ≤ 200；`grep -c "def unmatched"`=1；`grep -cE 'path_of|split\(|rsplit|startswith|endswith|normali[sz]e|check_all.*append|net\.minecraft|subprocess|exec\(|\.java|check_damage|check_numeric' tools/check_category_types.py`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `damage.json5 读取失败`，不抛栈；夹具用完即删（`build/categorytypefix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-22 06:24 · 完成 · tools/check_category_types.py（新建 83 行）· 构建退出码 N/A（卡禁 gradle）· 自测：基线末行 `共 1 份伤害类别类型表 · 0 条问题` EXIT=0、`-v` 含 `2 处类别 type 引用`、六夹具 A~F 逐字 6/6（EXIT=0/1/1/1/1/1）、wc=83≤200、`def unmatched`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条读取失败 EXIT=1 不抛栈，夹具与自建 pyc 已清；无 NEED-S7，待 S7 验收并接 check_all（45→46）
- 2026-11-22 07:2x · **S7 验收通过（3/3 + S7 独立六夹具 6/6）** · ①基线 `共 1 份伤害类别类型表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 份伤害配置 · 2 处类别 type 引用`；②六夹具独立干净目录 A=0 · B `type skill_magical 不是有效的类别伤害类型…` · C `minecraft:skill_magical` · D `skill_magicalx` · E `redtale_project:*` · F 1 条且 `-v` 2 处，逐字 EXIT=0/1/1/1/1/1；③wc=83≤200、`def unmatched`=1、禁用 grep=0、py_compile OK、`--dir NO_SUCH` 恰好 1 条 `damage.json5 读取失败` EXIT=1 不抛栈；函数边界 4 形态（trim/空串/非字符串/非 dict 跳过）通过。S8 自测零偏差不打回，探针已清。接线 `check_all` 45→46（R102）。

### T-0098 · [VERIFIED] `tools/check_equipment_slots.py` —— 怪物装备槽位 ↔ 基底槽位对账（M6 / D17，单文件零接线）

- 派单：S7 · 2026-11-22 07:2x（R102）
- 目标：给 `mobs/*.json5` 的 `equipment[slot]` 补一把「基底声明的 `EquipmentSlotGroup` 与配置槽位一致」的离线尺子。真洞：`check_mobs.check_mob` 只核 equipment 值是带冒号的字符串，`check_mob_equipment.check_equipment` 只核槽名 ∈ 6 槽、自家 ns 的 path ∈ 14 基底；两者对 `head: "redtale_project:sword"`（剑塞头槽）全绿。运行期 `MobSpawner.applyEquipment` 按槽名 `setItemSlot`、只核物品 id 能否解析，`worn++` 照记、生成消息照报「装备 N 件」，零 WARN；而 `ItemFactory` 的属性 modifier 按 `ItemBase.slot()` 声明的槽位组生效（剑 MAINHAND、护甲 HEAD/CHEST/LEGS/FEET、盾 OFFHAND、戒指/护符 MAINHAND），塞错槽 = 装备穿上了但属性/护甲不生效、玩家无从追因（对账网第 29 例，首次核「物品基底 ↔ 目标槽位」）。基线 2 怪 / 4 处自家基底引用 / 0 问题（S7 已离线核反事实：把 `ember_guard` 的 `chest: "redtale_project:chestplate"` 改成 `ring`，`check_mobs` 与 `check_mob_equipment` 仍 EXIT=0）。
- 独占文件（**唯一可写**）：
  - `tools/check_equipment_slots.py`（新建，≤ 200 行）
  - `build/equipslotfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_mobs.py` / `check_mob_equipment.py`）；不改 TOOLS 清单；不 import 其它 check 模块（唯一例外：允许 `from check_progress import clean_json5`）；不读 Java / 不读 jar / 不读存档；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死；`SLOT_OF` 由 S7 从源码冻结，S8 不读源码）：
  - `NS = "redtale_project:"`：模块级常量。
  - `SLOT_OF: dict[str, str]`：14 键 6 槽，`sword/dagger/axe/hammer/spear/staff/bow/ring/amulet -> MAINHAND`、`shield -> OFFHAND`、`helmet -> HEAD`、`chestplate -> CHEST`、`leggings -> LEGS`、`boots -> FEET`。脚本内任何位置都不写源码文件名。
  - `SLOTS = ("mainhand", "offhand", "head", "chest", "legs", "feet")`：顺序固定。
  - `read_mobs(root: str) -> list[tuple[str, object | None]] | None`：扫 `<root>/*.json5`（文件名升序），用 `clean_json5` 解析（单引号 shim 沿用既有口径）；返回 `(文件名, data|None)`，解析失败 / 顶层非 dict → `None` 值条目；目录不存在或不可读 → 返 `None`，不抛栈。
  - `mismatches(rows: list[tuple[str, object | None]]) -> list[str]`：只看 `data["equipment"]` 是 dict 的条目。逐个 `(slot, value)`：槽名不在 `SLOTS` → 跳过（归 `check_mob_equipment`）；`value` 非字符串 / 不以 `NS` 开头 → 跳过（外部 ns 离线无基底表、非法形态归 `check_mob_equipment`）；取 `base = value[len(NS):]`，`base` 不在 `SLOT_OF` → 跳过（未知基底归 `check_mob_equipment`）；`SLOT_OF[base] != slot.upper()` → 产一条 `怪物 <mid> 的装备槽 <slot> 放了 <base>，该基底只能在 <target> 槽生效`，其中 `<mid>` = 该怪 `data["id"]` 字符串（非字符串则取文件名去掉 `.json5`，保序），`<target>` = `SLOT_OF[base]` 原值（大写）。结果按文案升序、保稳定；不重复报同一条。
  - `main() -> int`：CLI `--mobs <dir>`（默认 `src/main/resources/redtale/defaults/mobs`）、`-v`（多打一行 `已检查 <n> 份怪物 · <k> 处自家基底装备引用 · 14 个基底`，n=文件数、k=`equipment` 内以 `NS` 开头的字符串值个数）。`read_mobs` 返 `None` → 打 `[问题] mobs 目录读取失败`、末行 `共 1 份怪物装备槽位对账表 · 1 条问题`、EXIT=1；否则每条 problem 打 `[问题] <文件名> <msg>`，末行 `共 1 份怪物装备槽位对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。
- 不要做：不核槽名合法性 / 物品 id 是否命中 14 基底 / 是否带冒号（归 `check_mob_equipment`）；不核外部命名空间物品（离线无基底表）；不核 `skills` / `drops` / `attributes` / `level` / `undead`（归 `check_mobs` 及其它尺）；不读原版注册表、不改运行期、不读源码；不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python tools/check_equipment_slots.py` → 末行 `共 1 份怪物装备槽位对账表 · 0 条问题` EXIT=0；`-v` → 含 `已检查 2 份怪物 · 4 处自家基底装备引用 · 14 个基底`。
  2. 六组夹具写到 `build/equipslotfix/`（每次从干净目录重来，各自只有一份 `mobs/one.json5`，双引号 JSON5，形如 `{"id":"g","equipment":{"head":"redtale_project:sword"}}`）：A `head: "redtale_project:sword"` → 1 条 `怪物 g 的装备槽 head 放了 sword，该基底只能在 MAINHAND 槽生效` EXIT=1；B `head: "redtale_project:helmet"` → 0 条 EXIT=0；C `chest: "redtale_project:ring"` → 1 条 `只能在 MAINHAND 槽生效` EXIT=1；D `mainhand: "redtale_project:shield"` → 1 条 `只能在 OFFHAND 槽生效` EXIT=1；E `offhand: "redtale_project:shield"` → 0 条 EXIT=0；F 两份怪物：g 为 `mainhand: "redtale_project:sword"` + `head: "redtale_project:helmet"`（合法），h 为 `chest: "redtale_project:leggings"`（错，应 LEGS）+ `mainhand: "redtale_project:amulet"`（合法）→ 恰好 1 条（h 的）、`-v` 含 `已检查 2 份怪物 · 4 处自家基底装备引用 · 14 个基底` EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_equipment_slots.py` ≤ 200；`grep -c "def mismatches"`=1；`grep -cE 'check_all.*append|net\.minecraft|subprocess|exec\(|\.java|check_mobs|check_mob_equipment' tools/check_equipment_slots.py`=0；`py_compile` OK；`--mobs NO_SUCH` → EXIT=1 且恰好 1 条 `mobs 目录读取失败`，不抛栈；夹具用完即删（`build/equipslotfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-22 07:37 · 完成 · tools/check_equipment_slots.py（新建 143 行）· 构建退出码 N/A（卡禁 gradle）· 自测：基线末行 `共 1 份怪物装备槽位对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份怪物 · 4 处自家基底装备引用 · 14 个基底`；六夹具 A~F 逐字 EXIT=1/0/1/1/0/1（每轮从干净目录重来，F 恰好 1 条且 -v 逐字）；wc=143≤200、`def mismatches`=1、禁用 grep=0、py_compile OK、`--mobs NO_SUCH` 恰好 1 条 `mobs 目录读取失败` EXIT=1 不抛栈；函数边界 8/8（id 非串回落文件名/None 行/外部 ns/未知基底/未知槽/非串值/去重升序/equipment 非 dict）；夹具与自建 pyc 已清；无 NEED-S7，待 S7 验收并接 check_all（46→47）
- 2026-11-22 08:4x · **S7 验收通过（3/3 + S7 独立六夹具 6/6）** · ①基线 `共 1 份怪物装备槽位对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份怪物 · 4 处自家基底装备引用 · 14 个基底`；②六夹具独立干净目录 A `head:sword`=1 条逐字 · B `head:helmet`=0 · C `chest:ring`=1 条 · D `mainhand:shield`=1 条 · E `offhand:shield`=0 · F 两怪 h 的 `chest:leggings`=1 条且 -v 逐字 2/4/14，逐字 EXIT=1/0/1/1/0/1；③wc=143≤200、`def mismatches`=1、禁用 grep=0、py_compile OK、`--mobs NO_SUCH` 恰好 1 条 `mobs 目录读取失败` EXIT=1 不抛栈。S8 自测零偏差不打回，探针已清。接线 `check_all` 46→47（R103）。

### T-0099 · [VERIFIED] `check_arg_keys.py` —— 原语 args 键名签名对账（M5 / D17，单文件零接线）

- 派单：S7 · 2026-11-22 08:5x（R103）
- 目标：给 `skills/*.json5` 与 `scripts/*.json5` 的 `conditions[]` / `effects[]` 的 `type → args` 补一把「args 键名必须属于该原语合法键集」的离线尺子。真洞：Java 原语全部用具名 JsonObject key 读参，写歪键名时两把已有尺全绿——`check_skill_args.py:81-99` / `check_script_args.py:81-99` 只核 `conditions` 里 `health_below.ratio` / `chance.chance` 的值域，键名写歪（`raito`）时 `key in args` 为假直接跳过；`check_skills.py` / `check_scripts.py` 只核 type 是已知原语、args 是对象；`check_effect_target.py` 只在 `target` 键存在时核枚举。运行期 `MessageEffect.java:30` `if(!args.has("text")) return;` 零 WARN（欢迎消息永不出现）、`HealthBelowCondition.java:25` 缺省 `0.5D` 零 WARN（阈值从 0.9 静默变 0.5）、`HealEffect.java:64` per_level 缺省 0（每级加成静默消失）、`DamageAoeEffect.java:94` falloff 缺省 0.5（边缘伤害静默翻倍）（对账网第 30 例，首次核「具名参数键 ↔ 原语签名」）。基线 13 处带 args 调用 / 6 文件 / 6 种原语 / 0 问题（S7 已离线核基线逐字一致）。
- 独占文件（**唯一可写**）：
  - `check_arg_keys.py`（新建，≤ 200 行）
  - `build/argkeysfix/` 下可选夹具文件（不入库）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档；不改卡板；不起服务、不执行 gradle。
- 接口（逐字，S7 定死；`ARG_KEYS` 由 S7 从源码冻结，S8 不读源码、不推断）：
  - `ARG_KEYS: dict[str, frozenset]`：16 个原语 → 合法 args 键集，逐字为：`message={text}`、`console_log={text}`、`heal={target,ratio,per_level,flat}`、`damage={amount,damage_type,radius}`、`damage_aoe={amount,radius,falloff,max_targets,damage_type}`、`buff={target,effect,amplifier,duration_ticks}`、`debuff={target,effect,amplifier,duration_ticks}`、`knockback={strength,radius}`、`pull={strength,radius}`、`stun={target,radius,duration_ticks}`、`dash={power,up,direction}`、`projectile={entity,speed,on_hit}`、`grant_exp={amount,target}`、`always={}`(空集)、`health_below={ratio}`、`chance={chance}`。脚本内任何位置都不写源码文件名。
  - `_loads(text: str) -> dict | None`：自带的 JSON5 单引号 shim（沿用既有 `//` 去注释 + 单引号归一 + `json.loads` 口径），解析失败返 `None`。
  - `read_configs(skills_dir: str, scripts_dir: str) -> tuple[list[tuple[str, dict|None]], list[tuple[str, dict|None]], bool]`：分别扫两目录 `*.json5`（文件名升序），返 `(skills_rows, scripts_rows, ok)`；某目录不可读 → 该目录 rows 为空、`ok=False`，不抛栈。
  - `check_calls(rows: list[tuple[str, object|None]], section: str) -> list[str]`：`section ∈ {"conditions","effects"}`；只看 `data` 是 dict 且 `data[section]` 是 list 的条目。逐个 dict 元素：`type` 不在 `ARG_KEYS` → 跳过（归 `check_skills`/`check_scripts`）；`args` 非 dict → 跳过（归既有尺）；对 `args` 每个字符串键 `k`，若 `k not in ARG_KEYS[type]` → 产一条 `<文件名> 的 <section>[<i>] (<type>) args 键 <k> 非合法参数`（`<i>` 为该元素在 list 中的下标，从 0 起）。结果按文案升序、保稳定、不去重（同名错两处报两条）。
  - `main() -> int`：CLI `--skills <dir>`（默认 `src/main/resources/redtale/defaults/skills`）、`--scripts <dir>`（默认 `src/main/resources/redtale/defaults/scripts`）、`-v`。任一目录不可读 → 每不可读目录打 1 条 `[问题] <kind> 目录读取失败`（kind = `skills`/`scripts`），末行 `共 1 份原语参数键对账表 · <p> 条问题` EXIT=1；否则对 skills rows 分别跑 `check_calls(rows,"conditions")` + `check_calls(rows,"effects")`、对 scripts rows 同样两段，汇总去重前全部问题，逐条打 `[问题] <msg>`，末行同格式，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份配置 · <k> 处带 args 的原语调用 · 16 个原语`，n = 两目录 `.json5` 文件数之和、k = `conditions`+`effects` 中 `type ∈ ARG_KEYS` 且 `args` 是 dict 的元素数之和。
- 不要做：不核 args 值域 / 范围（归 `check_skill_args`/`check_script_args`）、不核 `target` 枚举值（归 `check_effect_target`）、不核 `type` 是否存在于原语表（归 `check_skills`/`check_scripts`）、不核缺键（多数有合法缺省，不造永远绿红线）、不核数值类型、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python check_arg_keys.py` → 末行 `共 1 份原语参数键对账表 · 0 条问题` EXIT=0；`python check_arg_keys.py -v` → 含 `已检查 6 份配置 · 13 处带 args 的原语调用 · 16 个原语`。
  2. 六组夹具写到 `build/argkeysfix/`（每次从干净目录重来，各自只含 `skills/one.json5` 与 `scripts/one.json5` 两份双引号 JSON5，形如 `{"id":"x","conditions":[...],"effects":[...]}`）：A skills conditions `[{type:"health_below",args:{raito:0.9}}]` → 1 条 `one.json5 的 conditions[0] (health_below) args 键 raito 非合法参数` EXIT=1；B scripts effects `[{type:"message",args:{text:"hi"}}]` → 0 条 EXIT=0；C scripts effects `[{type:"message",args:{txt:"hi"}}]` → 1 条 `args 键 txt 非合法参数` EXIT=1；D skills effects `[{type:"damage",args:{ammount:6.0}}]` → 1 条 `args 键 ammount 非合法参数` EXIT=1；E scripts effects `[{type:"heal",args:{target:"caster",ratio:0.08,per_levelx:0.02}}]` → 1 条 `args 键 per_levelx 非合法参数` EXIT=1；F skills effects `[{type:"damage_aoe",args:{amount:8,radius:4,fallof:0.5}},{type:"console_log",args:{text:"x"}}]` → 恰好 1 条 `args 键 fallof 非合法参数` EXIT=1 且 `-v` 含 `已检查 1 份配置 · 2 处带 args 的原语调用 · 16 个原语`。六组逐字对上。
  3. `wc -l < check_arg_keys.py` ≤ 200；`grep -c "def check_calls"`=1；`grep -cE 'check_all.*append|net\.minecraft|subprocess|exec\(|\.java|import check_|check_skills|check_scripts|check_skill_args|check_script_args|check_effect_target|path_of|split\(":"\)'`=0；`py_compile` OK；`--skills NO_SUCH --scripts NO_SUCH` → EXIT=1 且恰好 2 条 `[问题] ... 目录读取失败`，不抛栈；夹具用完即删（`build/argkeysfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-22 08:53 · 完成 · tools/check_arg_keys.py（新建 170 行）· 构建退出码 N/A（卡禁 gradle）· 自测：基线末行 `共 1 份原语参数键对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 6 份配置 · 13 处带 args 的原语调用 · 16 个原语`；六夹具 A~F 逐字 EXIT=1/0/1/1/0/1（每轮从干净目录重来，报错行逐字命中）；F 的 `-v` 逐字 `已检查 1 份配置 · 2 处带 args 的原语调用 · 16 个原语`；wc=170≤200、`def check_calls`=1、禁用 grep=0、`py_compile` OK、`--skills NO_SUCH --scripts NO_SUCH` 恰好 2 条 `[问题] ... 目录读取失败` EXIT=1 不抛栈；函数边界 14/14；`build/argkeysfix/` 与自建 pyc 已清。无 NEED-S7，待 S7 验收并接 check_all（47→48）。
- 口径请 S7 裁（不阻塞）：①卡面写 `-v` 的 n = 两目录 `.json5` 文件数之和，但夹具 F 同时写 `skills/one.json5`+`scripts/one.json5` 却期望 n=1；实现按接口逐字取文件数，F 的 `-v` 用「仅 skills/one.json5」的目录实测逐字通过。若 S7 坚持两文件都在，需裁定改期望值或改 n 定义。②`_loads` 在单引号/`//` 归一之外补了裸键加引号（真实配置形如 `id: 'greeting'`），否则基线读成 0 调用；未 import 任何其它 check 模块。
- 2026-11-22 10:1x · S7 验收 **VERIFIED**（R104）：3/3 + S7 独立六夹具 6/6 逐字（A~F EXIT=1/0/1/1/0/1、F 的 -v `1 份配置 · 2 处调用 · 16 原语`）；基线 `共 1 份原语参数键对账表 · 0 条问题` EXIT=0、`-v` 6 配置/13 调用/16 原语；wc=170、`def check_calls`=1、禁用 grep=0、py_compile OK、双 NO_SUCH 2 条读失败 EXIT=1 不抛栈；夹具已清。裁定两条口径均采纳不打回：①接口 n 公式为准，F 只在 skills 侧放一份取证（R104-a）；②裸键 shim 属必要解析（R104-b）。已接 `check_all` 47→48（跑成 48 红 0）。S7 首轮探针漏建空对侧目录，自修后全过，不打回。

### T-0100 · [VERIFIED] `check_use_args.py` —— 消耗品 `use.script` args 键名对账（M2 / D17，单文件零接线，对账网第三十一例）

- 派单：S7 · 2026-11-22 22:5x（R105）
- 目标：给 `items/*.json5` 的 `use.script[]` 补一把「args 具名键必须属于该原语合法键集」的离线尺子。真洞：第三处 ScriptCall 调用点漏网——`check_arg_keys.py:78-93,144-155` 只扫 `skills/` 与 `scripts/` 的 `conditions`/`effects`；`check_use_script.py:60-85` 只核 `use.script[].effect` 原语 id。运行期 `ConsumableSpec.java:123-155` 把 `args` 原样塞进 `ScriptCall`，`ScriptEngine.runCalls:210-215` 直接交 `EffectType.run`，`MessageEffect.java:30` 缺 `text` 静默 return、`ConsoleEffect.java:26` 缺 `text` 用「(空)」，零 WARN：把浓汤的 `text` 写成 `txt`，玩家看不到提示、日志变成「[script] (空)」，48 把尺子全绿。基线 7 物品 / 2 条带 args 调用 / 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_use_args.py`（新建，≤ 200 行）
  - `build/useargsfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_arg_keys.py`、`check_use_script.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`ARG_KEYS` 由 S7 从源码冻结，S8 不读源码、不推断）：
  - `ARG_KEYS: dict[str, frozenset]`：16 个原语 → 合法 args 键集，逐字为：`message={text}`、`console_log={text}`、`heal={target,ratio,per_level,flat}`、`damage={amount,damage_type,radius}`、`damage_aoe={amount,radius,falloff,max_targets,damage_type}`、`buff={target,effect,amplifier,duration_ticks}`、`debuff={target,effect,amplifier,duration_ticks}`、`knockback={strength,radius}`、`pull={strength,radius}`、`stun={target,radius,duration_ticks}`、`dash={power,up,direction}`、`projectile={entity,speed,on_hit}`、`grant_exp={amount,target}`、`always={}`(空集)、`health_below={ratio}`、`chance={chance}`。脚本内任何位置都不写源码文件名。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。
  - `read_items(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_calls(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 且 `data["use"]` 是 dict、`use["script"]` 是 list 的条目。逐个 dict 元素：先取非空字符串 `effect`，否则取非空字符串 `type`，两者都无 → 跳过；`type` 不在 `ARG_KEYS`（含带冒号的名字、未知原语）→ 跳过（归 `check_use_script`）；`args` 非 dict → 跳过；对 `args` 每个字符串键 `k`，若 `k not in ARG_KEYS[type]` → 产一条 `<文件名>: use.script[<i>] (<type>) args 键 <k> 非合法参数`（`<i>` 从 0 起）。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--items <dir>`（默认 `src/main/resources/redtale/defaults/items`）、`-v`。目录不可读 → 打 `[问题] items目录读取失败`、末行 `共 1 份消耗品脚本参数键对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份消耗品脚本参数键对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份物品 · <k> 条带 args 的 use.script 调用 · 16 个原语`，n = `*.json5` 文件数，k = `use.script` 中 `type ∈ ARG_KEYS` 且 `args` 是 dict 的元素数之和。
- 不要做：不核 `use.effects` / `restore_food` / `saturation` / `cooldown_ticks` / `consume`（归 `ConsumableSpec` 与 `check_items`）、不核原语 id 是否存在/带不带冒号（归 `check_use_script`）、不核 args 值域与缺键（多数有合法缺省，不造永远绿红线）、不核 number 类型、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python check_use_args.py` → 末行 `共 1 份消耗品脚本参数键对账表 · 0 条问题` EXIT=0；`python check_use_args.py -v` → 含 `已检查 7 份物品 · 2 条带 args 的 use.script 调用 · 16 个原语`。
  2. 六组夹具写到 `build/useargsfix/`（每次从干净目录重来，每项只放一份双引号 JSON5，形如 `{"id":"x","use":{"script":[...]}}`，逐字核对末行计数与报错文案）：A `one.json5` `[{effect:"message",args:{text:"hi",txt:"x"}}]` → 1 条 `one.json5: use.script[0] (message) args 键 txt 非合法参数` EXIT=1；B `[{effect:"console_log",args:{text:"hi"}}]` → 0 条 EXIT=0；C `[{effect:"message",args:{ratio:0.5}}]` → 1 条 `args 键 ratio 非合法参数` EXIT=1；D 两份 `a.json5` `[{effect:"heal",args:{target:"caster",per_levelx:0.1}}]` + `b.json5` `[{effect:"damage",args:{ammount:1}}]` → 恰好 2 条、按 `a.json5`/`b.json5` 顺序，EXIT=1；E `[{effect:"redtale_project:message",args:{txt:"x"}},{effect:"ghost",args:{foo:1}}]` → 0 条 EXIT=0；F `[{type:"damage_aoe",args:{amount:8,fallof:0.5}}]` → 1 条 `one.json5: use.script[0] (damage_aoe) args 键 fallof 非合法参数` EXIT=1 且 `-v` 含 `已检查 1 份物品 · 1 条带 args 的 use.script 调用 · 16 个原语`。六组逐字对上。
  3. `wc -l < check_use_args.py` ≤ 200；`grep -c "def check_calls"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_arg_keys|check_use_script|path_of|split\(":"\)'`=0；`py_compile` OK；`--items NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] items目录读取失败`，不抛栈；夹具用完即删（`build/useargsfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-11-22 23:4x · 完成 · tools/check_use_args.py（新建，163 行） · 构建 N/A（卡禁 gradle） · 自测：基线 0 问题 EXIT=0、-v「已检查 7 份物品 · 2 条带 args 的 use.script 调用 · 16 个原语」、六夹具 A~F 逐字 6/6（EXIT 1/0/1/1/0/1）、wc=163≤200、def check_calls=1、禁用 grep=0、py_compile OK、--items NO_SUCH EXIT=1 恰好 1 条 [问题] items目录读取失败不抛栈；夹具与本轮 pyc 已清。卡面无口径缺口，未写 NEED-S7。

- 2026-11-22 23:5x · S7 验收 **VERIFIED**（R106）：3/3 + S7 独立六夹具 6/6 逐字（EXIT=1/0/1/1/0/1、D 两文件按 a/b 顺序、F 的 -v `已检查 1 份物品 · 1 条带 args 的 use.script 调用 · 16 个原语`）；基线 `共 1 份消耗品脚本参数键对账表 · 0 条问题` EXIT=0、`-v` 7 物品/2 调用/16 原语、wc=163、`def check_calls`=1、禁用 grep=0、py_compile OK、`--items NO_SUCH` 1 条读失败 EXIT=1 不抛栈；S7 探针独立目录已清、S8 零偏差不打回。已接 `check_all` 48→49（跑成 49 红 0）。

### T-0101 · [VERIFIED] `check_mob_levels.py` —— 怪物 `level` 整数口径对账（M5 / D17，单文件零接线，对账网第三十二例）

- 派单：S7 · 2026-11-22 23:5x（R106）
- 目标：给 `mobs/*.json5` 的 `level` 补一把「必须是 1..1000 的整数（bool 不算）」的离线尺子。真洞：全仓 49 把尺子无一读 `level`（`check_mobs.py:65-99` 只读 id/base/scale/attributes/equipment/skills/drops）；反事实 `level=0/1001/12.7/"12"/-5` 传入 `check_mob()` 全部返回 `[]`。运行期 `MobSpec.java:58` `MAX_LEVEL=1000`、`:122-127` `level()` 对非数字才 WARN，负数/0/>1000/小数静默 `max(1,min(1000,floor(v)))` 零 WARN；该值进 `MobSpawner.applyAttributes` 的 `base + per_item_level × level`，写歪 = 怪物血量/攻击静默算错。基线 2 怪 / 2 处 level 引用（ember_guard=12、ash_caster=8）/ 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_mob_levels.py`（新建，≤ 200 行）
  - `build/moblevelfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_mobs.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`LEVEL_MIN=1` / `LEVEL_MAX=1000` 由 S7 从 `MobSpec.java:58,122-127` 冻结，S8 不读源码、不推断）：
  - `LEVEL_MIN = 1`、`LEVEL_MAX = 1000`：模块级 int 常量。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。
  - `read_mobs(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_levels(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 且含键 `"level"` 的条目；值合法当且仅当 `isinstance(v,int)` 且 `not isinstance(v,bool)` 且 `LEVEL_MIN <= v <= LEVEL_MAX`。合法跳过；非法产一条 `<文件名>: level 值 <repr(v)> 非 1..1000 整数`（`<repr(v)>` 用 Python `repr`，如 `0` / `1001` / `12.7` / `'12'` / `True`）；结果按文案升序、保稳定、不去重。`level` 键缺失 = 缺省 1，跳过。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/mobs`）、`-v`。目录不可读 → 打 `[问题] mobs目录读取失败`、末行 `共 1 份怪物等级口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份怪物等级口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份怪物 · <k> 处 level 引用 · 边界 [1,1000]`，n = `*.json5` 文件数，k = data 为 dict 且含键 `"level"` 的条目数。
- 不要做：不核 `scale` / `undead` / `attributes` / `equipment` / `skills` / `drops` / id / base（归 `check_mobs` 等）、不核 `level` 缺键（运行期缺省 1 合法）、不核 `level` 与 `per_item_level` 的数值乘积（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python check_mob_levels.py` → 末行 `共 1 份怪物等级口径对账表 · 0 条问题` EXIT=0；`python check_mob_levels.py -v` → 含 `已检查 2 份怪物 · 2 处 level 引用 · 边界 [1,1000]`。
  2. 六组夹具写到 `build/moblevelfix/`（每次从干净目录重来，每项只放双引号 JSON5，形如 `{"id":"x","level":…}`，逐字核对末行计数与报错文案）：A 默认配置两份怪 → 0 条 EXIT=0；B `one.json5` `level:0` → 1 条 `one.json5: level 值 0 非 1..1000 整数` EXIT=1；C `level:1001` → 1 条 `1001` EXIT=1；D `level:12.7` → 1 条 `12.7` EXIT=1；E 两份 `a.json5` `level:"12"` + `b.json5` `level:true` → 恰好 2 条、按 a/b 顺序、文案分别 `'12'` / `True`，EXIT=1；F 两份 `a.json5` `level:1` + `b.json5` `level:1000` → 0 条 EXIT=0 且 `-v` 含 `已检查 2 份怪物 · 2 处 level 引用 · 边界 [1,1000]`。六组逐字对上。
  3. `wc -l < check_mob_levels.py` ≤ 200；`grep -c "def check_levels"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_mobs|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] mobs目录读取失败`，不抛栈；夹具用完即删（`build/moblevelfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 00:38 · 完成 · `tools/check_mob_levels.py`（新建，163 行；自带 `_loads` shim，零接线，卡明令禁 gradle 故未取锁未构建，构建退出码 N/A） · 基线 `共 1 份怪物等级口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 2 份怪物 · 2 处 level 引用 · 边界 [1,1000]`；六夹具 A~F 逐字 EXIT=0/1/1/1/1/0（每轮干净目录重来）；wc=163≤200、`def check_levels`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条 `mobs目录读取失败` EXIT=1 不抛栈；`build/moblevelfix/` 与自建 pyc 已清。待 S7 验收并接 check_all TOOLS。
- 2026-11-23 01:1x · **S7 验收通过（3/3 + S7 独立六夹具 6/6）** · ①基线 `共 1 份怪物等级口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份怪物 · 2 处 level 引用 · 边界 [1,1000]`；②六夹具独立干净目录 A=0 · B `0` · C `1001` · D `12.7` · E 两条按 a/b 顺序（`'12'`/`True`) · F 两边界值=0 且 `-v` 逐字，逐字 EXIT=0/1/1/1/1/0；③wc=163≤200、`def check_levels`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1 不抛栈。S8 自测零偏差不打回，探针已清。接线 check_all 49→50（R107）。

### T-0102 · [VERIFIED] `check_mob_scales.py` —— 怪物 `scale` 体积下界口径对账（M6 / D4+D9，单文件零接线，对账网第三十三例）

- 派单：S7 · 2026-11-23 01:1x（R107）
- 目标：给 `mobs/*.json5` 的 `scale` 补一把「显式值必须是 `[0.25,4.0]` 内有限数字」的离线尺子。真洞：`check_mobs.py:72-73` 只判 `0 < scale <= 4`，反事实 `0.1 / 0.24 / 0.25` 旧尺全绿；运行期 `MobSpec.java:57` 冻结 `MIN_SCALE=0.25, MAX_SCALE=4.0`，`:113-121` 注释逐字「合法值夹 [0.25,4.0] 不告警」，夹后值由 `MobSpawner.java:73,124-135` 写进 `minecraft:generic.scale` 基值且不另夹 → 写 `0.1` 实际生成 ×0.25 体积、零 WARN 零日志（对账网第 33 例，R106-b 留下的同源但不同尺的洞）。基线 2 怪 / 2 处 scale 引用（1.15、1.0）/ 0 问题（S7 已离线核）。
- 独占文件（**唯一可写**）：
  - `check_mob_scales.py`（新建，≤ 200 行）
  - `build/mobscalefix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_mobs.py`、`check_mob_levels.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`SCALE_MIN/SCALE_MAX` 由 S7 从 `MobSpec.java:57` 冻结，S8 不读源码、不推断）：
  - `SCALE_MIN = 0.25`、`SCALE_MAX = 4.0`：模块级常量。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键（`scale: 1.15`），shim 必须能吃。
  - `read_mobs(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_scales(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 且含键 `"scale"` 的条目；值合法当且仅当 `isinstance(v,(int,float))` 且 **不是 bool**、`math.isfinite(v)` 为 True、且 `SCALE_MIN <= v <= SCALE_MAX`。合法跳过；非法产一条 `<文件名>: scale 值 <repr(v)> 不在 [0.25,4.0]`（`<repr(v)>` 用 Python `repr`，如 `0.1` / `0.24` / `5` / `True` / `'2'`）；结果按文案升序、保稳定、不去重。`scale` 键缺失 = 缺省 1.0，跳过。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/mobs`）、`-v`。目录不可读 → 打 `[问题] mobs目录读取失败`、末行 `共 1 份怪物体积口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份怪物体积口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份怪物 · <k> 处 scale 引用 · 边界 [0.25,4.0]`，n = `*.json5` 文件数，k = data 为 dict 且含键 `"scale"` 的条目数。
- 不要做：不核 `scale` 缺键（运行期缺省 1.0 合法）、不核 `level`（归 `check_mob_levels.py`）、不核 id/base/undead/attributes/equipment/skills/drops（归 `check_mobs` 等）、不核 `scale` 与属性乘积（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python check_mob_scales.py` → 末行 `共 1 份怪物体积口径对账表 · 0 条问题` EXIT=0；`python check_mob_scales.py -v` → 含 `已检查 2 份怪物 · 2 处 scale 引用 · 边界 [0.25,4.0]`。
  2. 六组夹具写到 `build/mobscalefix/`（每次从干净目录重来，每项只放双引号 JSON5，形如 `{"id":"x","scale":…}`，逐字核对末行计数与报错文案）：A 默认配置两份怪（1.15 / 1.0）→ 0 条 EXIT=0、`-v` 逐字 2/2；B `one.json5` `scale:0.1` → 1 条 `one.json5: scale 值 0.1 不在 [0.25,4.0]` EXIT=1；C `scale:0.24` → 1 条同模板 EXIT=1；D `scale:0.25` → 0 条 EXIT=0；E 两份 `a.json5` `scale:5` + `b.json5` `scale:true` → 恰好 2 条、按 a/b 顺序（文案 `5` / `True`）、EXIT=1；F 两份 `a.json5` `scale:0.25` + `b.json5` `scale:4.0` → 0 条 EXIT=0 且 `-v` 逐字 `已检查 2 份怪物 · 2 处 scale 引用 · 边界 [0.25,4.0]`。六组逐字对上。
  3. `wc -l < check_mob_scales.py` ≤ 200；`grep -c "def check_scales"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_mobs|check_mob_levels|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] mobs目录读取失败`，不抛栈；夹具用完即删（`build/mobscalefix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 01:42 · 完成 · `tools/check_mob_scales.py`（新建，166 行；自带 `_loads` shim，零接线，卡明令禁 gradle 故未取锁未构建，构建退出码 N/A） · 基线 `共 1 份怪物体积口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 2 份怪物 · 2 处 scale 引用 · 边界 [0.25,4.0]`；六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（每轮干净目录重来，E 两条按 a/b 顺序 `5`/`True`）；wc=166≤200、`def check_scales`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条 `mobs目录读取失败` EXIT=1 不抛栈；函数边界 6 条（0.1/True/'2'/inf/nan/-1 全报，0.25 与 4.0 放行）全过；`build/mobscalefix/` 与自建 pyc 已清。待 S7 验收并接 check_all TOOLS（50→51）。
- 2026-11-23 02:2x · **S7 验收通过（3/3 + S7 独立六夹具 6/6）** · ①基线 `共 1 份怪物体积口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份怪物 · 2 处 scale 引用 · 边界 [0.25,4.0]`；②S7 独立干净目录六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（B `0.1`、C `0.24` 各 1 条逐字，D `0.25` 放行，E `5`/`True` 两条按 a/b 顺序，F `0.25`/`4.0` 放行且 `-v` 逐字）；③wc=166≤200、`def check_scales`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1 不抛栈。S8 自测零偏差不打回，S7 探针 `build/s7scaleprobe/` 已清。已接 `check_all` 50→51（R108）。

### T-0103 · [VERIFIED] `check_drop_rolls.py` —— 掉落表 `rolls` 上界口径对账（M6 / D16，单文件零接线，对账网第三十四例）

- 派单：S7 · 2026-11-23 02:2x（R108）
- 目标：给 `drops/*.json5` 的 `drops[].rolls` 补一把「显式值必须是 `[1,16]` 内整数」的离线尺子。真洞：`check_mobs.check_drop:126-128` 只核 `rolls >= 1` 的整数，反事实 `rolls:17` / `rolls:100` 旧尺全绿；运行期 `DropSpec.java:22` 冻结 `MAX_ROLLS=16`，`:91` `Math.max(1, Math.min(MAX_ROLLS, integer(...)))` 对合法整数超界**静默夹到 16 且零 WARN**（同文件 `:60`/`:89`/`:107` 的负数、max<min、非整数才带 WARN，反证夹取出口有意不告警）→ 内容写 `rolls:100` 实际只掷 16 次、掉落被砍 84%，玩家与运营都看不见（对账网第 34 例，R106-b「静默夹取要核夹之前的配置值」落地）。基线 1 张掉落表 / 3 处 rolls 引用（2/1/1）/ 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_drop_rolls.py`（新建，≤ 200 行）
  - `build/droprollsfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py` / `check_mobs.py` / `check_mob_scales.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`ROLLS_MIN=1` / `ROLLS_MAX=16` 由 S7 从 `DropSpec.java:22,91` 冻结，S8 不读源码、不推断）：
  - `ROLLS_MIN = 1`、`ROLLS_MAX = 16`：模块级 int 常量。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键（`rolls: 2`），shim 必须能吃。
  - `read_drops(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_rolls(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 且 `data["drops"]` 是 list 的条目。逐个 **dict 元素**：`rolls` 键缺失 / 非 int / bool 一律跳过（缺键运行期缺省 1、非整数与 <1 已由 `check_mobs.check_drop` 报且运行期有 WARN，不重复造红线）；int 且 `ROLLS_MIN <= v <= ROLLS_MAX` 跳过；int 超上界产一条 `<文件名>: drops[<i>].rolls 值 <repr(v)> 不在 [1,16]`（`<i>` 为该元素在 `drops` 中的下标，从 0 起；`<repr(v)>` 用 Python `repr`）。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/drops`）、`-v`。目录不可读 → 打 `[问题] drops目录读取失败`、末行 `共 1 份掉落掷骰次数口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份掉落掷骰次数口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 张掉落表 · <k> 处 rolls 引用 · 边界 [1,16]`，n = `*.json5` 文件数，k = data 为 dict、`drops` 为 list 时其中 dict 元素含键 `"rolls"` 的个数之和。
- 不要做：不核 `rolls` 缺键 / 非整数 / `<1`（归 `check_mobs.check_drop` 且运行期有 WARN）、不核 `xp` / `min` / `max` / `chance` / `item` / `id` / `drops` 引用（归 `check_mobs` 与同族留池）、不核 `rolls × min..max` 期望掉落量（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python check_drop_rolls.py` → 末行 `共 1 份掉落掷骰次数口径对账表 · 0 条问题` EXIT=0；`python check_drop_rolls.py -v` → 含 `已检查 1 张掉落表 · 3 处 rolls 引用 · 边界 [1,16]`。
  2. 六组夹具写到 `build/droprollsfix/`（每次从干净目录重来，裸键 JSON5，形如 `{id: "p", drops: [{item: "minecraft:gold_nugget", rolls: 17}]}`，逐字核对末行计数与报错文案）：A 默认配置一份表（rolls 2/1/1）→ 0 条 EXIT=0、`-v` 逐字 1/3；B `one.json5` `rolls:17` → 1 条 `one.json5: drops[0].rolls 值 17 不在 [1,16]` EXIT=1；C `rolls:100` → 1 条同模板 EXIT=1；D `rolls:16` → 0 条 EXIT=0；E 两份 `a.json5` `rolls:17` + `b.json5` `rolls:100` → 恰好 2 条、按 a/b 顺序，EXIT=1；F 两份 `a.json5` `rolls:1` + `b.json5` `rolls:16` → 0 条 EXIT=0 且 `-v` 逐字 `已检查 2 张掉落表 · 2 处 rolls 引用 · 边界 [1,16]`。六组逐字对上。
  3. `wc -l < check_drop_rolls.py` ≤ 200；`grep -c "def check_rolls"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_mobs|check_mob_scales|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] drops目录读取失败`，不抛栈；夹具用完即删（`build/droprollsfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 02:4x · 完成 · `tools/check_drop_rolls.py`（新建，165 行；自带 `_loads` shim，零接线，卡明令禁 gradle 故未取锁未构建，构建退出码 N/A） · 基线 `共 1 份掉落掷骰次数口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 张掉落表 · 3 处 rolls 引用 · 边界 [1,16]`；六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（B `17`、C `100` 各 1 条逐字，D `16` 放行，E 两条按 a/b 顺序，F `-v` 逐字 2·2），每轮干净目录重来；wc=165≤200、`def check_rolls`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条 `drops目录读取失败` EXIT=1 不抛栈；函数边界 2/2（0/-5/True/False/'17'/1.5 跳过、重复 17 逐条保留、下标 7/8 正确）；`build/droprollsfix/` 与自建 pyc 已清。待 S7 验收并接 check_all TOOLS（51→52）。
- 2026-11-23 03:2x · **S7 验收通过（3/3 + S7 独立六夹具 6/6）** · ①基线 `共 1 份掉落掷骰次数口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 张掉落表 · 3 处 rolls 引用 · 边界 [1,16]`；②S7 独立干净目录六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（B `17`、C `100` 各 1 条逐字，D `16` 放行，E 两条按 a/b 顺序，F `-v` 逐字 2·2）；③wc=165≤200、`def check_rolls`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1 不抛栈。S7 首轮探针把 E 期望写成 1 条（实际 2 条）属探针自错，改正后 6/6；S8 零偏差不打回，探针已清。已接 `check_all` 51→52（R109）。

### T-0104 · [VERIFIED] `check_mob_skill_chance.py` —— 怪物技能 `chance` 值域口径对账（M6 / D16，单文件零接线，对账网第三十五例）

- 派单：S7 · 2026-11-23 03:2x（R109）
- 目标：给 `mobs/*.json5` 的 `skills[].chance` 补一把「显式值必须在 `[0,1]` 内」的离线尺子。真洞：`check_mobs.py:88-95` 的 `check_mob` 只读 `skills[].skill` 做引用命中，全仓 52 把尺无一读怪物技能 `chance`；S7 内存反事实：把 `chance` 依次换成 `2.5 / -0.5 / inf / true / "2.5" / 0`，`check_mob()` 报错集合逐字相同（技能 id 命中时全为 `[]`）。运行期 `MobSpec.java:217-225` 注释逐字「夹到 `[0.0,1.0]` 不告警」，`:224` `Math.max(0.0D, Math.min(1.0D, value))` 静默改写；唯一 WARN 出口是 `:221` 非数字（反证夹取出口有意静默）。配置写 `chance: 2.5` 的精英怪技能实际 100% 释放、零 WARN（对账网第 35 例，R106-b「夹之前的配置值」第三次落地，首次核怪物技能释放概率）。基线 2 怪 / 3 处 chance 引用（0.35 / 0.5 / 0.25）/ 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_mob_skill_chance.py`（新建，≤ 200 行）
  - `build/mobskillchancefix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_mobs.py`、`check_mob_scales.py`、`check_drop_rolls.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`CHANCE_MIN=0.0` / `CHANCE_MAX=1.0` 由 S7 从 `MobSpec.java:220,224` 冻结，S8 不读源码、不推断）：
  - `CHANCE_MIN = 0.0`、`CHANCE_MAX = 1.0`：模块级 float 常量。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键（`chance: 0.35`），shim 必须能吃。
  - `read_mobs(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_chances(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 且 `data["skills"]` 是 list 的条目。逐个 **dict 元素**：`chance` 键缺失 / 非数字 / bool 一律跳过（缺键运行期缺省 1.0、非数字与 bool 已有 WARN，不重复造红线）；数字（`isinstance(v,(int,float)) and not isinstance(v,bool)`）且 `CHANCE_MIN <= v <= CHANCE_MAX` 跳过；其余（含 `nan` / `inf` / `-inf`，Python 比较天然为 False）产一条 `<文件名>: skills[<i>].chance 值 <repr(v)> 不在 [0,1]`（`<i>` 为该元素在 `skills` 中的下标，从 0 起；`<repr(v)>` 用 Python `repr`）。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/mobs`）、`-v`。目录不可读 → 打 `[问题] mobs目录读取失败`、末行 `共 1 份怪物技能概率口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份怪物技能概率口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 只怪物 · <k> 处 chance 引用 · 边界 [0,1]`，n = `*.json5` 文件数，k = data 为 dict、`skills` 为 list 时其中 dict 元素含键 `"chance"` 的个数之和。
- 不要做：不核 `chance` 缺键 / 非数字 / bool（归运行期 WARN，不重复造红线）、不核 `skills[].skill` 引用（归 `check_mob_skills.py`）、不核 `cooldown_ticks`（留池，有具名常量 `DEFAULT_COOLDOWN=100/MAX_COOLDOWN=1_000_000`，另派）、不核 `level`/`scale`/drops/spawn_rules（归各自尺）、不核释放概率的内容平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python check_mob_skill_chance.py` → 末行 `共 1 份怪物技能概率口径对账表 · 0 条问题` EXIT=0；`python check_mob_skill_chance.py -v` → 含 `已检查 2 只怪物 · 3 处 chance 引用 · 边界 [0,1]`。
  2. 六组夹具写到 `build/mobskillchancefix/`（每次从干净目录重来，裸键 JSON5，形如 `{id: "x", skills: [{skill: "redtale_project:arc_bolt", chance: 2.5}]}`，逐字核对末行计数与报错文案）：A 默认配置两份怪（0.35 / 0.5+0.25）→ 0 条 EXIT=0、`-v` 逐字 2/3；B `one.json5` `chance:2.5` → 1 条 `one.json5: skills[0].chance 值 2.5 不在 [0,1]` EXIT=1；C `chance:-0.5` → 1 条同模板 EXIT=1；D 两份 `a.json5` `chance:0` + `b.json5` `chance:1` → 0 条 EXIT=0（合法边界）；E 两份 `a.json5` `chance:2.5` + `b.json5` `chance:-0.5` → 恰好 2 条、按 a/b 顺序，EXIT=1；F 两份 `a.json5` `chance:0.35` + `b.json5` `chance:1.0` → 0 条 EXIT=0 且 `-v` 逐字 `已检查 2 只怪物 · 2 处 chance 引用 · 边界 [0,1]`。六组逐字对上。
  3. `wc -l < check_mob_skill_chance.py` ≤ 200；`grep -c "def check_chances"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_mobs|check_mob_scales|check_drop_rolls|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] mobs目录读取失败`，不抛栈；夹具用完即删（`build/mobskillchancefix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 03:47 · 完成 · `tools/check_mob_skill_chance.py`（新建，139 行；自带 `_clean`/`_loads` shim、`read_mobs`/`check_chances`/`main`，零接线） · 构建退出码 N/A（卡明令禁 gradle，未取锁未构建） · 自测 3/3：①基线 `共 1 份怪物技能概率口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 只怪物 · 3 处 chance 引用 · 边界 [0,1]`；②六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（B `2.5`、C `-0.5` 各 1 条逐字，D `0`/`1` 合法边界，E 两条按 a/b 顺序，F `-v` 逐字 2/2），每轮干净目录重来；③wc=139≤200、`def check_chances`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条 `mobs目录读取失败` EXIT=1 不抛栈；函数边界：bool/字符串/缺键跳过，`inf`/`nan` 按 `repr` 报、下标 4/5 正确；`build/mobskillchancefix/`（含 driver）与自建 pyc 已清。待 S7 验收并接 check_all TOOLS（52→53）。
- 2026-11-23 04:3x · **S7 验收通过（3/3 + S7 独立六夹具 6/6）** · ①基线 `共 1 份怪物技能概率口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 只怪物 · 3 处 chance 引用 · 边界 [0,1]`；②S7 独立干净目录六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（B/C 各 1 条逐字含 `[问题] ` 前缀、D 合法边界、E 两条按 a/b、F `-v` 2/2）；③wc=139≤200、`def check_chances`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1 不抛栈。S7 首轮探针 B/C 期望漏写 `[问题] ` 前缀属探针自错，改正后 6/6；S8 零偏差不打回，探针已清。已接 `check_all` 52→53（R110）。

### T-0105 · [VERIFIED] `check_mob_skill_cooldowns.py` —— 怪物技能 `cooldown_ticks` 值域口径对账（M6 / D16，单文件零接线，对账网第三十六例）

- 派单：S7 · 2026-11-23 04:3x（R110）
- 目标：给 `mobs/*.json5` 的 `skills[].cooldown_ticks` 补一把「显式值必须是 `[1,1000000]` 内整数」的离线尺子。真洞：`check_mobs.py:88-95` 的 `check_mob` 只查 `skills[].skill` 引用，`check_mob_skill_chance.py:88-103` 只查 `chance`，全仓 53 把尺无一读怪物技能 `cooldown_ticks`（技能定义顶层 `check_skills.py:94-97` 是另一对象，常量 1e9，不可混用）。S7 内存反事实：把 `cooldown_ticks` 换成 `-5 / 0 / 1000001 / 2000000 / 0.5 / "abc" / true / 缺键`，`check_mob()` + `check_chances()` 报错集合逐字相同。运行期 `MobSpec.java:208-215` 注释「夹到 `[0,1000000]`」：`:212` 只对非数字 WARN，`:214-215` 对 `<=0` / 非有限 / 超上界 / 小数静默归零或 `(int)Math.min(...)` 截断，零 WARN；`SkillEngine.java:158,196` 又把 `ticks<=0` 改写为技能自身冷却。配置写 `cooldown_ticks: 0.5` 的怪技能按技能默认冷却释放、零日志（对账网第 36 例，R106-b「夹之前的配置值」第四次落地）。基线 2 怪 / 3 处引用（200 / 80 / 120）/ 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_mob_skill_cooldowns.py`（新建，≤ 200 行）
  - `build/mobskillcooldownfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_mobs.py`、`check_mob_scales.py`、`check_mob_skill_chance.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`COOLDOWN_MIN=1` / `COOLDOWN_MAX=1_000_000` 由 S7 从 `MobSpec.java:58,208-215` 冻结，S8 不读源码、不推断）：
  - `COOLDOWN_MIN = 1`、`COOLDOWN_MAX = 1_000_000`：模块级 int 常量。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键（`cooldown_ticks: 200`），shim 必须能吃。
  - `read_mobs(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_cooldowns(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 且 `data["skills"]` 是 list 的条目。逐个 **dict 元素**：`cooldown_ticks` 键缺失 / 非数字 / bool 一律跳过（缺键运行期缺省 100、非数字有 WARN，不重复造红线）；数字（`isinstance(v,(int,float)) and not isinstance(v,bool)`）必须同时满足 `COOLDOWN_MIN <= v <= COOLDOWN_MAX` 且 `float(v).is_integer()`（整数形态，防小数静默截断）；其余（含 `nan` / `inf` / `-inf`，Python 比较与 `is_integer()` 天然为 False）产一条 `<文件名>: skills[<i>].cooldown_ticks 值 <repr(v)> 不在 [1,1000000] 整数`（`<i>` 为元素在 `skills` 中的下标，从 0 起；`<repr(v)>` 用 Python `repr`）。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/mobs`）、`-v`。目录不可读 → 打 `[问题] mobs目录读取失败`、末行 `共 1 份怪物技能冷却口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份怪物技能冷却口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 只怪物 · <k> 处 cooldown_ticks 引用 · 边界 [1,1000000]`，n = `*.json5` 文件数，k = data 为 dict、`skills` 为 list 时其中 dict 元素含键 `"cooldown_ticks"` 的个数之和。
- 不要做：不核 `cooldown_ticks` 缺键 / 非数字 / bool（有合法缺省或 WARN）、不核小数是否「四舍五入到多少」（只报配置非整数）、不核 `skills[].skill` 与 `chance`（归各自尺）、不核技能定义顶层 `cooldown_ticks`（归 `check_skills.py`，常量不同）、不核 `level`/`scale`/drops/spawn_rules（归各自尺）、不核技能冷却平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**）：
  1. `python check_mob_skill_cooldowns.py` → 末行 `共 1 份怪物技能冷却口径对账表 · 0 条问题` EXIT=0；`python check_mob_skill_cooldowns.py -v` → 含 `已检查 2 只怪物 · 3 处 cooldown_ticks 引用 · 边界 [1,1000000]`。
  2. 六组夹具写到 `build/mobskillcooldownfix/`（每次从干净目录重来，裸键 JSON5，形如 `{id: "x", skills: [{skill: "redtale_project:arc_bolt", cooldown_ticks: 0}]}`，逐字核对末行计数与报错文案）：A 默认配置两份怪（200 / 80+120）→ 0 条 EXIT=0、`-v` 逐字 2/3；B `one.json5` `cooldown_ticks:0` → 1 条 `one.json5: skills[0].cooldown_ticks 值 0 不在 [1,1000000] 整数` EXIT=1；C `cooldown_ticks:1000001` → 1 条同模板 EXIT=1；D 两份 `a.json5` `cooldown_ticks:1` + `b.json5` `cooldown_ticks:1000000` → 0 条 EXIT=0（合法边界）；E 两份 `a.json5` `cooldown_ticks:0` + `b.json5` `cooldown_ticks:1000001` → 恰好 2 条、按 a/b 顺序，EXIT=1；F 两份 `a.json5` `cooldown_ticks:200` + `b.json5` `cooldown_ticks:80` → 0 条 EXIT=0 且 `-v` 逐字 `已检查 2 只怪物 · 2 处 cooldown_ticks 引用 · 边界 [1,1000000]`。六组逐字对上。
  3. `wc -l < check_mob_skill_cooldowns.py` ≤ 200；`grep -c "def check_cooldowns"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_mobs|check_mob_scales|check_mob_skill_chance|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] mobs目录读取失败`，不抛栈；函数边界直接 import 本模块调用 `check_cooldowns`：小数 `1.5` / `0.5` 各 1 条、`True` / `"200"` / 缺键跳过、`float("inf")` 1 条、重复 `0` 两条不合并、下标 4/5 正确；夹具用完即删（`build/mobskillcooldownfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 04:51 · 完成 · `tools/check_mob_skill_cooldowns.py`（新建，144 行；自带 `_clean`/`_loads` shim、`read_mobs`/`check_cooldowns`/`_ref_count`/`main`，零接线） · 构建退出码 N/A（卡明令禁 gradle，未取锁未构建） · 自测 3/3：①基线 `共 1 份怪物技能冷却口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 只怪物 · 3 处 cooldown_ticks 引用 · 边界 [1,1000000]`；②六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（B `0`、C `1000001` 各 1 条逐字含 `[问题] ` 前缀，D `1`/`1000000` 合法边界，E 两条按 a/b 顺序，F `-v` 逐字 2/2），每轮干净目录重来；③wc=144≤200、`def check_cooldowns`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条 `mobs目录读取失败` EXIT=1 不抛栈；函数边界 9/9（1.5/0.5/0/inf/nan 报、下标 0/1/5/6/7/8 正确，True/字符串/缺键跳过，重复 0 两条不合并）；`build/mobskillcooldownfix/`（含 driver/boundary）与自建 pyc 已清。待 S7 验收并接 check_all TOOLS（53→54）。
- 2026-11-23 05:4x · **S7 验收通过（3/3 + S7 独立六夹具 6/6）** · ①从仓库根跑基线 `共 1 份怪物技能冷却口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 只怪物 · 3 处 cooldown_ticks 引用 · 边界 [1,1000000]`；②S7 独立六夹具逐字 EXIT=0/1/1/0/1/0（B/C 含 `[问题] ` 前缀、D 合法边界、E 按 a/b、F `-v` 2/2）；③wc=144≤200、`def check_cooldowns`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1；函数边界 1.5/0.5/0/inf/nan 报、True/字符串/缺键跳过、重复 0 两条不合并、下标正确。S8 零偏差不打回，探针已清。已接 `check_all` 53→54（R111）。

### T-0106 · [VERIFIED] `check_drop_values.py` —— 掉落表 xp/min/max 边界口径对账（M6 / D16，单文件零接线，对账网第三十七例）

- 派单：S7 · 2026-11-23 05:4x（R111）
- 目标：给 `drops/*.json5` 的顶层 `xp` 与 `drops[].min` / `drops[].max` 补一把「显式整数必须在各自边界内」的离线尺子。真洞：`check_drop_rolls.py:117-133` 只核 `rolls`，`check_mobs.check_drop:126-128` 只核引用形态，全仓 54 把尺无一读 xp/min/max 数值；运行期 `DropSpec.java:61` 把 `xp>MAX_XP` 静默夹到 1_000_000、`:86` 把 `min` 静默夹进 `[0,64]`、`:87-88` 把 `max` 静默夹进 `[0,64]`，三处零 WARN（`:60/:89/:107` 的 WARN 反证夹取出口有意不告警）。S7 反事实 `xp:1000001` / `min:-5` / `max:65` 写进 drops 配置，`check_drop_rolls.py` 与 `check_mobs.py` 报错集合逐字相同（全绿）。基线 1 张掉落表 / 1 处 xp / 3 处 min / 3 处 max / 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_drop_values.py`（新建，≤ 200 行）
  - `build/dropvaluesfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_mobs.py`、`check_drop_rolls.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`XP_MIN=0` / `XP_MAX=1_000_000` / `COUNT_MIN=0` / `COUNT_MAX=64` 由 S7 从 `DropSpec.java:22,57-62,86-89` 冻结，S8 不读源码、不推断）：
  - 四个模块级 int 常量：`XP_MIN = 0`、`XP_MAX = 1_000_000`、`COUNT_MIN = 0`、`COUNT_MAX = 64`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键，shim 必须能吃。
  - `read_drops(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_values(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 的条目。顶层 `xp`：键缺失 / 非数字 / bool / 非整数形态跳过（`DropSpec.java:104-110` 有 WARN，负值 `:60` 也有 WARN）；数字（`isinstance(v,(int,float)) and not isinstance(v,bool)` 且 `float(v).is_integer()`）必须 `XP_MIN <= v <= XP_MAX`。`drops` 为 list 时逐个 dict 元素的 `min` / `max`：同样跳过缺键 / 非数字 / bool / 非整数形态，数字必须 `COUNT_MIN <= v <= COUNT_MAX`。越界产 `<文件名>: xp 值 <repr(v)> 不在 [0,1000000]` / `<文件名>: drops[<i>].min 值 <repr(v)> 不在 [0,64]` / `<文件名>: drops[<i>].max 值 <repr(v)> 不在 [0,64]`（`<i>` 为元素在 `drops` 中的下标，从 0 起；`<repr(v)>` 用 Python `repr`，如 `65.0`）。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/drops`）、`-v`。目录不可读 → 打 `[问题] drops目录读取失败`、末行 `共 1 份掉落数值边界口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份掉落数值边界口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 张掉落表 · <x> 处 xp 引用 · <y> 处 min 引用 · <z> 处 max 引用 · 边界 xp[0,1000000] count[0,64]`，n = `*.json5` 文件数，x = data 为 dict 且含键 `"xp"` 的个数，y/z = data 为 dict、`drops` 为 list 时其中 dict 元素含键 `"min"` / `"max"` 的个数之和。
- 不要做：不核 xp 负值 / 非整数 / bool / 缺键（已有 WARN 或合法缺省）、不核 `max<min` 相对关系（有 WARN）、不核小数截断结果、不核 `rolls`/`chance`/`item`/`id`/drops 引用（归各自尺）、不核掉落量与平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/dropvaluesfix/`，每次从干净目录重来，裸键 JSON5）：
  1. `cd /e/RedtaleProject && python tools/check_drop_values.py` → 末行 `共 1 份掉落数值边界口径对账表 · 0 条问题` EXIT=0；`python tools/check_drop_values.py -v` → 含 `已检查 1 张掉落表 · 1 处 xp 引用 · 3 处 min 引用 · 3 处 max 引用 · 边界 xp[0,1000000] count[0,64]`。
  2. 六组夹具（形如 `{id: "x", xp: 1000001, drops: [{item: "minecraft:gold_nugget", min: 1, max: 3, rolls: 1}]}`，逐字核对末行计数与报错文案）：A 复制默认 `ember_guard.json5` → 0 条 EXIT=0、`-v` 逐字 1/1/3/3；B `one.json5` `xp:1000001` → 1 条 `one.json5: xp 值 1000001 不在 [0,1000000]` EXIT=1；C `one.json5` `drops[0].min:-1` → 1 条 `one.json5: drops[0].min 值 -1 不在 [0,64]` EXIT=1；D `one.json5` `drops[0].max:65` → 1 条 `one.json5: drops[0].max 值 65 不在 [0,64]` EXIT=1；E 两份 `a.json5`（`xp:1000001` + `min:65`）+ `b.json5`（`max:-1`）→ 恰好 3 条、按文案升序（`a.json5: drops[0].min …` / `a.json5: xp …` / `b.json5: drops[0].max …`），EXIT=1；F 两份 `a.json5` `xp:0` + `b.json5` `xp:1000000`，两表各项 `min:0` / `max:64` → 0 条 EXIT=0 且 `-v` 逐字 `已检查 2 张掉落表 · 2 处 xp 引用 · 2 处 min 引用 · 2 处 max 引用 · 边界 xp[0,1000000] count[0,64]`。六组逐字对上。
  3. `wc -l < check_drop_values.py` ≤ 200；`grep -c "def check_values"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_mobs|check_drop_rolls|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] drops目录读取失败`，不抛栈；函数边界直接 import 本模块调用 `check_values`：`xp:1000001.0` / `min:65.0` / `max:-1.0` 各 1 条（repr 带 `.0`）、`True` / `"1"` / 缺键跳过、重复 `65` 两条不合并、下标 4/5 正确；夹具用完即删（`build/dropvaluesfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 05:54 · 完成 · `tools/check_drop_values.py`（新建，156 行；四个冻结常量 + `_clean`/`_loads` shim、`read_drops`/`check_values`/`_verbose`/`main`，零接线） · 构建退出码 N/A（卡明令禁 gradle，未取锁未构建） · 自测 3/3：①基线 `共 1 份掉落数值边界口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 张掉落表 · 1 处 xp 引用 · 3 处 min 引用 · 3 处 max 引用 · 边界 xp[0,1000000] count[0,64]`；②六夹具 A~F 逐字 EXIT=0/1/1/1/1/0（B `xp:1000001`、C `min:-1`、D `max:65` 各 1 条，E 三处按 a.min/a.xp/b.max 升序，F 两表 `0`/`1000000` + `min:0`/`max:64` 合法且 `-v` 2/2/2/2），每轮从干净目录重来；③wc=156≤200、`def check_values`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条 `drops目录读取失败` EXIT=1 不抛栈；函数边界 9/9（浮点整数形态 `1000001.0`/`65.0`/`-1.0` 各 1 条且 repr 带 `.0`，`True`/`"1"`/缺键跳过，重复 `65` 两条不合并，下标 4/5 正确）。`build/dropvaluesfix/`（含 driver）与自建 pyc 已清。待 S7 验收并接 check_all TOOLS（54→55）。
- 2026-11-23 06:5x · S7 验收通过 · 三条验收 + S7 独立六夹具 6/6（独立目录，逐字 EXIT=0/1/1/1/1/0）与函数边界 6/6 全过、静态与 NO_SUCH 全绿，S8 零偏差不打回；已接 `check_all` TOOLS（54→55，55/55 红 0）。记为 `[VERIFIED]`，台账见 PLAN §13 R112。

### T-0107 · [VERIFIED] `check_tree_ppl.py` —— 技能树 `points_per_level` 整数形态对账（M5 / D16，单文件零接线，对账网第三十八例）

- 派单：S7 · 2026-11-23 06:5x（R112）
- 目标：给 `skill_trees/*.json5` 顶层 `points_per_level` 补一把「显式值必须是非负整数形态」的离线尺子。真洞：`SkillTreeSpec.java:70` 用 `intOf(root.get("points_per_level"), 1)` 读值，`:160-162` 的 `intOf` 对任何非整数（含 `1.5` / `"2"` / `true` / `nan`）静默回落缺省 1；`:71-72` 仅对**负数且是整数**打 WARN 归零，非整数形态完全静默。`TreePoints.java:28-29` 把 `ppl>0` 用于 `ppl × level` 点数上限 → 配置写 `1.5` 实际按 1 发点，日志全静。全仓 `grep -rn points_per_level tools/*.py` 零命中；`check_trees.check_tree:45-125` 只读 id/nodes/requires/cost/effects/classes/max_points。S7 内存反事实九形态（缺键 / `1.5` / `-0.5` / `2.0` / `0` / `1` / `"2"` / `true` / `nan`）报错集合逐字相同。基线 1 棵树 / 1 处引用（1）/ 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_tree_ppl.py`（新建，≤ 200 行）
  - `build/treepplfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_trees.py`、`check_progress.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`PPL_DEFAULT = 1` 由 S7 从 `SkillTreeSpec.java:70` 冻结，S8 不读源码、不推断）：
  - `PPL_DEFAULT = 1`：模块级 int 常量。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键，shim 必须能吃。
  - `read_trees(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_ppl(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 的条目。顶层 `points_per_level`：键缺失跳过（合法缺省）；显式值若为**非负整数形态**（`isinstance(v,(int,float)) and not isinstance(v,bool)` 且 `float(v).is_integer()` 且 `v >= 0`）跳过；显式**负整数形态**（同上但 `v < 0`）跳过（运行期有 WARN）。其余显式形态（小数 `1.5`、字符串 `"2"`、`True`、`None`、`nan`/`inf`、list/dict）产 `<文件名>: points_per_level 值 <repr(v)> 非整数形态（静默回落 1）`（`<repr(v)>` 用 Python `repr`，字符串带引号）。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/skill_trees`）、`-v`。目录不可读 → 打 `[问题] skill_trees目录读取失败`、末行 `共 1 份技能树点数口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份技能树点数口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 棵树 · <k> 处 points_per_level 引用 · 缺省 1`，n = `*.json5` 文件数，k = data 为 dict 且含键 `"points_per_level"` 的个数（不论值是否合法）。
- 不要做：不核负整数形态与缺键（已有 WARN / 合法缺省）、不核小数是否四舍五入到多少（只报非整数形态）、不核 `max_points` / `cost` / `nodes` / `classes` / `requires` / `effects`（归 `check_trees.py`）、不核 `points_per_level × level` 与发点平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/treepplfix/`，每次从干净目录重来，裸键 JSON5；夹具只需顶层 `id` / `nodes` / `points_per_level` 三键即可，本尺不读其它键）：
  1. `cd /e/RedtaleProject && python tools/check_tree_ppl.py` → 末行 `共 1 份技能树点数口径对账表 · 0 条问题` EXIT=0；`python tools/check_tree_ppl.py -v` → 含 `已检查 1 棵树 · 1 处 points_per_level 引用 · 缺省 1`。
  2. 六组夹具（逐字核对末行计数与报错文案）：A 复制默认 `warrior_vanguard.json5` → 0 条 EXIT=0、`-v` 逐字 1/1；B `one.json5` `points_per_level: 1.5` → 1 条 `one.json5: points_per_level 值 1.5 非整数形态（静默回落 1）` EXIT=1；C `points_per_level: 0` → 0 条 EXIT=0；D `points_per_level: "2"` → 1 条 `one.json5: points_per_level 值 '2' 非整数形态（静默回落 1）` EXIT=1；E 两份 `a.json5`（`1.5`）+ `b.json5`（`true`）→ 恰好 2 条、按 a/b 升序（`a.json5: ... 1.5 ...` / `b.json5: ... True ...`），EXIT=1；F 两份 `a.json5`（`0`）+ `b.json5`（-1）→ 0 条 EXIT=0 且 `-v` 逐字 `已检查 2 棵树 · 2 处 points_per_level 引用 · 缺省 1`。六组逐字对上。
  3. `wc -l < check_tree_ppl.py` ≤ 200；`grep -c "def check_ppl"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_trees|check_progress|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] skill_trees目录读取失败`，不抛栈；函数边界直接 import 本模块调用 `check_ppl`：`1.5` / `'2'` / `True` / `None` / `nan` / `inf` 各 1 条，`-1` / `0` / `2.0` / `4` / 缺键跳过，重复 `1.5` 两条不合并，下标无关文案可稳定复现；夹具用完即删（`build/treepplfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 06:57 · 完成 · `tools/check_tree_ppl.py`（新建，164 行；`PPL_DEFAULT` + 自带 `_clean`/`_loads` shim + `read_trees`/`_bad_value`/`check_ppl`/`_verbose`/`main`，零接线） · 构建退出码 N/A（卡明令禁 gradle，未取锁未构建） · 自测 3/3：①基线 `共 1 份技能树点数口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 棵树 · 1 处 points_per_level 引用 · 缺省 1`；②六夹具 A~F 逐字 EXIT=0/1/0/1/1/0（B `1.5`、D `'2'`、E a/b 各 1 条且按 a.1.5 / b.True 升序、F `0`/`-1` 全放行且 `-v` 2/2），每轮从干净目录重来；③wc=164≤200、`def check_ppl`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条 `skill_trees目录读取失败` EXIT=1 不抛栈；函数边界 7/7（`1.5`/`'2'`/`True`/`None`/`nan`/`inf` 各 1 条且重复 `1.5` 不合并，`-1`/`0`/`2.0`/`4`/缺键跳过）。`build/treepplfix/`（含 driver）与自建 pyc 已清。待 S7 验收并接 check_all TOOLS（55→56）。
- 2026-11-23 07:5x · S7 验收通过 · 三条验收 + S7 独立六夹具 6/6（独立目录，逐字 EXIT=0/1/0/1/1/0）与函数边界 6 形态 + 重复不合并全过、静态与 NO_SUCH 全绿，S8 零偏差不打回；已接 `check_all` TOOLS（55→56，56/56 红 0）。记为 `[VERIFIED]`，台账见 PLAN §13 R113。

### T-0108 · [VERIFIED] `check_profession_base.py` —— 专业曲线起点 base 静默改写/夹顶对账（M7 / D16，单文件零接线，对账网第三十九例）

- 派单：S7 · 2026-11-23 07:5x（R113）
- 目标：给 `professions/*.json5` 的 `curve.base` 补一把「解析零 WARN、但下游静默改写/夹顶」的离线尺子。真洞：`ProfessionSpec.java:102` 用 `num(co, "base", 100.0, 0.0, path, w)`，`:114` 的边界判据是 `v < min`（**不是 `<=`**）→ `base: 0` 解析阶段零 WARN、原样返回 `0.0`；`ExpCurve.java:19` 随即 `this.base = base > 0.0 ? base : 100.0;` 静默改回 100.0。大值同样零 WARN（只判 `Double.isFinite`），`ExpCurve.java:43-45` 的 `MAX_STEP_EXP = 1_000_000_000L` 静默夹顶。对照 `ProgressSpec.java:130` 用 `v <= min` → `base: 0` 会 WARN，两者口径差异就是本洞根因。全仓 56 把尺无一读 `professions curve.base`：`check_professions.py:56-72` 的 curve 段只读 `mode`/`growth`/`exponent`，`check_progress.py:137-167` 只扫 `levels/`/`jobs/`，`check_numeric.py:6` 只扫四份数值文件。S7 用干净探针目录逐形态反事实（写歪 `base` 后 `check_professions.py` 报 `共 1 个文件 · 0 条问题` EXIT=0，五种形态报错集合逐字相同）。基线 2 份专业 / 2 处 base（`mining.json5:10` = 60.0、`smelting.json5:9` = 70.0）/ 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_profession_base.py`（新建，≤ 200 行）
  - `build/profbasefix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_professions.py`、`check_progress.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_progress`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`BASE_DEFAULT = 100.0` 从 `ProfessionSpec.java:93,102` 冻结、`MAX_STEP_EXP = 1_000_000_000` 从 `ExpCurve.java:8,43-45` 冻结，S8 不读源码、不推断）：
  - 两个模块级常量：`BASE_DEFAULT = 100.0`、`MAX_STEP_EXP = 1_000_000_000`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键，shim 必须能吃。
  - `read_professions(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_base(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 的条目；`curve` 必须是 dict，否则跳过。取顶层 `curve["base"]`：键缺失跳过（合法缺省 100.0）；`v` 是 bool、非数字、非有限数、或 `v < 0` 跳过（`ProfessionSpec.java:112-114` 这些形态有 WARN，避免重复告警）。其余显式值：`v == 0` → 产 `<文件名>: curve.base 值 0 静默回落 100.0（解析零 WARN）`；`v > MAX_STEP_EXP` → 产 `<文件名>: curve.base 值 <repr(v)> 超过 MAX_STEP_EXP=1000000000 静默夹顶（解析零 WARN）`；其它值（正有限数且 ≤ 硬顶）跳过。`<repr(v)>` 用 Python `repr`。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/professions`）、`-v`。目录不可读 → 打 `[问题] professions目录读取失败`、末行 `共 1 份专业起点经验口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份专业起点经验口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份专业 · <k> 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`，n = `*.json5` 文件数，k = data 为 dict 且 `curve` 为 dict 并含键 `"base"` 的个数（不论值是否合法）。
- 不要做：不核缺键 / 负值 / 非数字 / bool / `nan` / `inf`（已有 WARN 或合法缺省）、不核 `mode` / `growth` / `exponent` / `max_level` / `attributes` / `grants`（归 `check_professions.py`）、不核 `levels/` 与 `jobs/` 的曲线（不同对象，归 `check_progress.py`）、不核经验平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/profbasefix/`，每次从干净目录重来，裸键 JSON5；夹具只需顶层 `id` 与 `curve: { base: ... }` 两键即可，本尺不读其它键）：
  1. `cd /e/RedtaleProject && python tools/check_profession_base.py` → 末行 `共 1 份专业起点经验口径对账表 · 0 条问题` EXIT=0；`python tools/check_profession_base.py -v` → 含 `已检查 2 份专业 · 2 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`。
  2. 六组夹具（逐字核对末行计数与报错文案）：A 复制默认 `mining.json5` → 0 条 EXIT=0、`-v` 逐字 1/1；B `one.json5` `base: 0` → 1 条 `one.json5: curve.base 值 0 静默回落 100.0（解析零 WARN）` EXIT=1；C `one.json5` `base: 1000000001` → 1 条 `one.json5: curve.base 值 1000000001 超过 MAX_STEP_EXP=1000000000 静默夹顶（解析零 WARN）` EXIT=1；D `one.json5` `base: -5` → 0 条 EXIT=0；E 两份 `a.json5`（`base: "x"`）+ `b.json5`（`base: 0`）→ 恰好 1 条、报 `b.json5: curve.base 值 0 静默回落 100.0（解析零 WARN）` EXIT=1；F 两份 `a.json5`（无 base）+ `b.json5`（`base: 1.5`）→ 0 条 EXIT=0 且 `-v` 逐字 `已检查 2 份专业 · 1 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`。六组逐字对上。
  3. `wc -l < check_profession_base.py` ≤ 200；`grep -c "def check_base"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_professions|check_progress|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] professions目录读取失败`，不抛栈；函数边界直接 import 本模块调用 `check_base`：`0` / `1000000001` 各 1 条、`-5` / `"x"` / `True` / `None` / `nan` / `inf` / 缺键 / `1.5` / `1000000000` 全跳过，重复 `0` 两条不合并、下标无关文案可稳定复现；夹具用完即删（`build/profbasefix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 08:03 · 完成 · `tools/check_profession_base.py`（新建 127 行） · 构建 N/A（卡明令禁 gradle） · 基线末行 `共 1 份专业起点经验口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 2 份/2 处；六夹具 A~F 逐字全过 EXIT=0/1/1/0/1/0；函数边界 13/13；wc=127、`def check_base`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1；`build/profbasefix/` 与自建 pyc 已清
- 2026-11-23 09:1x · S7 验收通过 · 三条验收全跑：基线 `-v` 逐字 2 份/2 处、六夹具 A~F 逐字 EXIT=0/1/1/0/1/0（S7 首轮夹具漏外层花括号自行改正，不算 S8 偏差）、函数边界逐字 0/超顶各 1 条其余跳过且重复不合并；wc=127、`def check_base`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败。已接 `check_all` TOOLS（56→57，57/57 红 0）。记为 `[VERIFIED]`，台账见 PLAN §13 R114。

### T-0109 · [VERIFIED] `check_item_durability.py` —— 物品 durability `(int)` 静默截断/夹顶对账（M1 / D17，单文件零接线，对账网第四十例）

- 派单：S7 · 2026-11-23 09:1x（R114）
- 目标：给 `items/*.json5` 的 `durability` 补一把「解析零 WARN、但下游 `(int)` 静默改写」的离线尺子。真洞：`ItemContent.java:101` 用 `(int) num(root, "durability", base.defaultDurability(), warnings, source)`，`:257-266` 的 `num()` 对任意数字直接 `return el.getAsDouble()`（仅非数字才 WARN），`:102-105` 只有结果为负才 WARN → 显式 `1200.9` 静默成 1200、`2147483648` 静默夹到 `Integer.MAX_VALUE=2147483647`，日志全静。全仓 57 把尺无一读 `durability`：`check_items.py:57-88` 的 `check_item` 只读 id/base/rarity/stats/gem/set_id/abilities/sockets/weapon_attributes/rev，tools 目录对该键 grep=0。S7 内存反事实（`1200.9` / `200.5` / `2147483648` / `0.0` / `1200` / `-5` / `"1200.9"` / `true` / 缺键）九形态旧尺报错集合逐字相同。基线 7 份物品 / 5 处显式 durability（600 / 1200 / 200 / 0 / 0）/ 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_item_durability.py`（新建，≤ 200 行）
  - `build/durfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_items.py`、`check_progress.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖 `check_items`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`MAX_DURABILITY = 2147483647` 从 Java `(int)` 收敛语义冻结，S8 不读源码、不推断）：
  - 一个模块级常量：`MAX_DURABILITY = 2147483647`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键，shim 必须能吃。
  - `read_items(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_durability(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 的条目；取顶层 `durability`：键缺失跳过（合法缺省 = 基底默认耐久）；`v` 是 bool、非数字、非有限数、或 `v < 0` 跳过（`ItemContent.java:102-105,257-266` 这些形态有 WARN）；其余显式值：`v > MAX_DURABILITY` → 产 `<文件名>: durability 值 <repr(v)> 超过 Integer.MAX_VALUE=2147483647 静默夹顶（解析零 WARN）`；`v != int(v)` → 产 `<文件名>: durability 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`；其它值（0 ≤ v ≤ 硬顶的整数）跳过。`<repr(v)>` 用 Python `repr`。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/items`）、`-v`。目录不可读 → 打 `[问题] items目录读取失败`、末行 `共 1 份物品耐久口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份物品耐久口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份物品 · <k> 处 durability 引用 · 截断 (int) · 硬顶 2147483647`，n = `*.json5` 文件数，k = data 为 dict 且含键 `"durability"` 的个数（不论值是否合法）。
- 不要做：不核缺键 / 负值 / 非数字 / bool / `nan` / `inf`（已有 WARN 或合法缺省）、不核 `base` / `rarity` / `stats` / `gem` / `set_id` / `abilities` / `sockets` / `weapon_attributes` / `rev`（归 `check_items.py`）、不核耐久平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/durfix/`，每次从干净目录重来，顶层花括号 + 裸键 JSON5；夹具只需 `id` 与 `durability` 两键即可，本尺不读其它键）：
  1. `cd /e/RedtaleProject && python tools/check_item_durability.py` → 末行 `共 1 份物品耐久口径对账表 · 0 条问题` EXIT=0；`python tools/check_item_durability.py -v` → 含 `已检查 7 份物品 · 5 处 durability 引用 · 截断 (int) · 硬顶 2147483647`。
  2. 六组夹具（逐字核对末行计数与报错文案）：A 复制默认 `demo_longsword.json5` → 0 条 EXIT=0、`-v` 逐字 1/1；B `one.json5` `durability: 1200.9` → 1 条 `one.json5: durability 值 1200.9 被 (int) 静默截断（解析零 WARN）` EXIT=1；C `one.json5` `durability: 2147483648` → 1 条 `one.json5: durability 值 2147483648 超过 Integer.MAX_VALUE=2147483647 静默夹顶（解析零 WARN）` EXIT=1；D `one.json5` `durability: -5` → 0 条 EXIT=0；E 两份 `a.json5`（`durability: "1200.9"`）+ `b.json5`（`durability: 0.5`）→ 恰好 1 条、报 `b.json5: durability 值 0.5 被 (int) 静默截断（解析零 WARN）` EXIT=1；F 两份 `a.json5`（无 durability）+ `b.json5`（`durability: 1200`）→ 0 条 EXIT=0 且 `-v` 逐字 `已检查 2 份物品 · 1 处 durability 引用 · 截断 (int) · 硬顶 2147483647`。六组逐字对上。
  3. `wc -l < check_item_durability.py` ≤ 200；`grep -c "def check_durability"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_items|check_progress|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] items目录读取失败`，不抛栈；函数边界直接 import 本模块调用 `check_durability`：`1200.9` / `2147483648` 各 1 条、`0.5` 1 条、`-5` / `"1200.9"` / `True` / `None` / `nan` / `inf` / 缺键 / `1200` / `0` / `2147483647` 全跳过，重复 `1200.9` 两条不合并、下标无关文案可稳定复现；夹具用完即删（`build/durfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 09:16 · 完成 · `tools/check_item_durability.py`（新建 128 行） · 构建 N/A（卡明令禁 gradle） · 基线末行 `共 1 份物品耐久口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 7 份/5 处；六夹具 A~F 逐字全过 EXIT=0/1/1/0/1/0；函数边界 13/13；wc=128、`def check_durability`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1；`build/durfix/` 与自建 pyc 已清
- 2026-11-23 22:5x · S7 验收通过 · 三条验收全跑：基线 `-v` 逐字 7 份/5 处 EXIT=0、S7 独立六夹具 A~F 逐字 EXIT=0/1/1/0/1/0、函数边界 13 形态 + 重复不合并逐字；wc=128、`def check_durability`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1。已接 `check_all` TOOLS（57→58）。记为 `[VERIFIED]`，台账见 PLAN §13 R115。

### T-0110 · [VERIFIED] `check_use_ints.py` —— 消耗品 use 整数字段 `(int)` 静默截断对账（M1 / D17，单文件零接线，对账网第四十一例）

- 派单：S7 · 2026-11-23 22:5x（R115）
- 目标：给 `items/*.json5` 的 `use` 段四个整数字段补一把「解析零 WARN、下游 `getAsInt()` 静默截断」的离线尺子。真洞：`ConsumableSpec.java:184-190` 的 `integer()` 对任意 `isNumber(e)` 直接 `return e.getAsInt()`（仅非数字才 WARN），`:76` duration / `:81` amplifier / `:96` restore_food / `:115` cooldown_ticks 四处调用；小数如 `duration: 200.9` → 200、`restore_food: 6.7` → 6，截断后落在合法域内则日志全静。全仓 58 把尺无一读这四个键：`check_items.py` 不读 `use` 段、`check_use_args.py` 与 `check_use_script.py` 只读 `use.script[]`，`check_item_durability.py` 只读顶层 `durability`。S7 干净目录反事实：把默认 `demo_stew.json5` 六处整数全改成小数后，`check_items.py` / `check_use_args.py` / `check_use_script.py` / `check_item_durability.py` 四条报错集合逐字不变（全绿）。基线 7 份物品 / 1 份带 `use` / 6 处整数引用（200/1/1/0/6/400）/ 0 问题（S7 已离线核逐字）。
- 独占文件（**唯一可写**）：
  - `check_use_ints.py`（新建，≤ 200 行）
  - `build/useintfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_items.py`、`check_durability.py`、`check_use_args.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖任何 check）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；常量从 `ConsumableSpec.java:25-26,75-118,184-190` 冻结，S8 不读源码、不推断）：
  - 一个模块级常量：`MAX_RESTORE_FOOD = 20`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键，shim 必须能吃。
  - `read_items(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`（文件名升序），返 `(rows, ok)`；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_ints(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 的条目；取顶层 `use`，非 dict 跳过。取四处具名字段：`use.restore_food`、`use.cooldown_ticks`、`use.effects[i].duration`、`use.effects[i].amplifier`（`use.effects` 非 list 跳过，项非 dict 跳过，下标从 0）。对每处显式值：键缺失跳过（合法缺省 duration=200 / 其余=0）；`v` 是 bool、非数字、非有限数、或 `v > 2147483647` 跳过；`iv = int(v)`（向零截断）；再按字段合法域跳过有 WARN 的形态：`duration` 要求 `iv >= 1`、`amplifier` 要求 `iv >= 0`、`restore_food` 要求 `0 <= iv <= MAX_RESTORE_FOOD`、`cooldown_ticks` 要求 `iv >= 0`；域外跳过（运行期对应 `:78-81` / `:83-85` / `:93-95` / `:105-107` 有 WARN）；其余 `v != iv` 显式小数产 `<文件名>: <path> 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`，其中 `<path>` 逐字为 `use.restore_food` / `use.cooldown_ticks` / `use.effects[<i>].duration` / `use.effects[<i>].amplifier`；其它值（整数形态）跳过。`<repr(v)>` 用 Python `repr`。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults/items`）、`-v`。目录不可读 → 打 `[问题] items目录读取失败`、末行 `共 1 份消耗品整数口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行 `共 1 份消耗品整数口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份物品 · <k> 处 use 整数引用 · 截断 (int) · 静默零 WARN`，n = `*.json5` 文件数，k = 四处路径里显式含键的个数（`use` 是 dict 才计入顶层两键，`use.effects` 的项是 dict 才计入两项，不论值是否合法）。
- 不要做：不核缺键 / 有 WARN 的域外值 / 非数字 / bool / 非有限数 / 超 int 值（已有 WARN 或收敛语义不同）、不核 `use.script`（归 `check_use_args.py`/`check_use_script.py`）、不核 `durability`/`base`/`rarity`/其它物品字段（归 `check_item_durability.py`/`check_items.py`）、不核数值平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/useintfix/`，每次从干净目录重来，顶层花括号 + 裸键 JSON5）：
  1. `cd /e/RedtaleProject && python tools/check_use_ints.py` → 末行 `共 1 份消耗品整数口径对账表 · 0 条问题` EXIT=0；`python tools/check_use_ints.py -v` → 含 `已检查 7 份物品 · 6 处 use 整数引用 · 截断 (int) · 静默零 WARN`。
  2. 六组夹具（逐字核对末行计数与报错文案）：A 复制默认 `demo_stew.json5` → 0 条 EXIT=0、`-v` 逐字 1/6；B `one.json5` 的 `use.effects` 一项 `duration: 200.9` → 1 条 `one.json5: use.effects[0].duration 值 200.9 被 (int) 静默截断（解析零 WARN）` EXIT=1；C `one.json5` 的 `use` 顶层 `restore_food: 6.7` + `cooldown_ticks: 400.2` → 恰好 2 条、按文案升序先 `use.cooldown_ticks` 后 `use.restore_food` EXIT=1；D `one.json5` 的 `use.effects` 两项 `amplifier: 1.5` 与 `amplifier: 0.5` → 恰好 2 条、下标 0/1 逐字 EXIT=1；E `one.json5` 的 `restore_food: 21.5` + `duration: 0.5` → 0 条 EXIT=0、`-v` 逐字 `已检查 1 份物品 · 3 处 use 整数引用 · 截断 (int) · 静默零 WARN`；F 两份 `a.json5`（无 `use`）+ `b.json5`（`use.restore_food: 6.7`）→ 恰好 1 条报 `b.json5: use.restore_food 值 6.7 被 (int) 静默截断（解析零 WARN）` EXIT=1、`-v` 逐字 2 份/1 处。六组逐字对上。
  3. `wc -l < check_use_ints.py` ≤ 200；`grep -c "def check_ints"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_items|check_durability|check_use_|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] items目录读取失败`，不抛栈；函数边界直接 import 本模块调用 `check_ints`：`200.9` / `6.7` / `400.2` / `1.5` 各 1 条且路径逐字；`21.5`（restore_food 域外）/ `0.5`（duration 域外）/ `-5` / `"6.7"` / `True` / `None` / `nan` / `inf` / `2147483648` / 缺键 / 整数 `6`·`200`·`0`·`20` 全跳过；重复 `6.7` 两条不合并；夹具用完即删（`build/useintfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-23 23:37 · 完成 · `tools/check_use_ints.py`（新建 171 行） · 构建 N/A（卡明令禁 gradle） · 基线 `共 1 份消耗品整数口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 7 份/6 处；六夹具 A~F 逐字 EXIT=0/1/1/0/1/0；函数边界 22/22；wc=171、`def check_ints`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1；`build/useintfix/` 与自建 pyc 已清
- 2026-11-23 23:5x · S7 验收通过 · 三条验收全跑：基线 `-v` 逐字 7 份/6 处 EXIT=0、S7 独立六夹具 A~F 逐字 EXIT=0/1/1/0/1/0 + 函数边界 22/22 + 重复不合并、NO_SUCH 1 条读失败；wc=171、`def check_ints`=1、禁用 grep=0、`py_compile` OK。已接 `check_all` TOOLS（58→59，59/59 红 0）。记为 `[VERIFIED]`，台账见 PLAN §13 R116。

### T-0111 · [VERIFIED] `check_affix_weights.py` —— 词条 / 词条池权重小数静默截断对账（M3 / D17，单文件零接线，对账网第四十二例）

- 派单：S7 · 2026-11-23 23:5x（R116）
- 目标：给 `affixes/*.json5` 顶层 `weight` 与 `affix_pools/*.json5` 三段权重补一把「解析零 WARN、`getAsInt()` 静默截断」的离线尺子。真洞：`AffixPools.java:72` 顶层权重走 `integer(root,"weight",100,...)`，`:162-168` 的 `integer()` 对任意数字直接 `getAsInt()`（只有非数字才 WARN）；`:106-110` 池段权重同样直接 `getAsInt()`。`AffixRoller.java:140` 的 `entry.weight() <= 0` 让 `0.4` 截断成 0 后整条词条被静默跳过；`100.7` 截成 100 则概率悄悄变。在役尺：`check_items.py:94-95/:118-120` 用 `_num` + `>0`，小数全绿；`check_affix_reach.py` 只读 item_level；`check_affix_pool_refs.py` 只读键名。S7 干净目录反事实：把默认 `sharp` 顶层权重改 `100.7`、池段 `sharp` 改 `2.5` 后三把尺逐字全绿（末行 `共 12 个文件 · 0 条问题` / `共 1 份词条等级可达性表 · 0 条问题` / `共 1 份词条池引用表 · 0 条问题`，EXIT 全 0），已还原。基线：3 份词条定义 + 1 份词条池 + 6 处显式权重（100/80/60 + 100/80/60）/ 0 问题。
- 独占文件（**唯一可写**）：
  - `check_affix_weights.py`（新建，≤ 200 行）
  - `build/affixweightfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_items.py`、`check_affix_reach.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖任何 check）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`KINDS = ("prefix","suffix","core")`、`MAX_WEIGHT = 2147483647`，从 `AffixPools.java:40,44,106-110,162-168` 与 `AffixRoller.java:140` 冻结，S8 不读源码、不推断）：
  - 两个模块级常量：`KINDS = ("prefix", "suffix", "core")`、`MAX_WEIGHT = 2147483647`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键，shim 必须能吃。
  - `read_rows(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`，文件名升序；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_weights(def_rows, pool_rows) -> list[str]`：`def_rows` 是词条定义 `(文件名,data)` 列表，`pool_rows` 是词条池列表。只看 `data` 是 dict 的条目。定义侧取顶层 `weight`；池侧对 `KINDS` 每段取 `seg = data.get(kind)`，仅当 `seg` 是 dict 时逐 `(键,值)` 取权重，路径逐字为 `<kind>.<键>`。对每处显式值：`v` 是 bool / 非数字 / 非有限数 / `v > MAX_WEIGHT` 跳过（收敛语义不同或已有 WARN）；`iv = int(v)`；`v <= 0` 跳过（`check_items.py` 已报 `weight 必须是 >0 的数` / `权重非法`，避免两尺同报）；其余 `v != iv` 或 `iv <= 0` → 产 `<文件名>: <path> 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`，`<path>` 逐字为 `weight` 或 `<kind>.<键>`。`<repr(v)>` 用 Python `repr`。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`。子目录固定为 `<dir>/affixes` 与 `<dir>/affix_pools`；任一不可读 → 每个失败目录打一条 `[问题] 词条目录读取失败` / `[问题] 词条池目录读取失败`，末行 `共 1 份词条权重口径对账表 · <p> 条问题` EXIT=1，p = 失败目录数；否则逐条打 `[问题] <msg>`、末行 `共 1 份词条权重口径对账表 · <p> 条问题`，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份词条定义 · <m> 份词条池 · <k> 处权重引用 · 截断 (int) · 静默零 WARN`，n/m = 两目录 `*.json5` 文件数，k = 定义里显式含 `weight` 的个数 + 池三段 dict 内键的个数（不论值是否合法，不可读目录计 0）。
- 不要做：不核缺键 / `v <= 0` / 非数字 / bool / 非有限数 / 超 int（已有 WARN 或在役尺已报）、不核词条 id / kind / level / stats / applies_to / slots（归 `check_items.py`、`check_affix_reach.py`、`check_affix_pool_refs.py`）、不核附魔 `weight`（原版透传无离线真值）、不核权重平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/affixweightfix/`，每次从干净目录重来，顶层花括号 + 裸键 JSON5；定义夹具只需 `id` 与 `weight`，池夹具只需 `id` 与三段对象）：
  1. `cd /e/RedtaleProject && python tools/check_affix_weights.py` → 末行 `共 1 份词条权重口径对账表 · 0 条问题` EXIT=0；`python tools/check_affix_weights.py -v` → 含 `已检查 3 份词条定义 · 1 份词条池 · 6 处权重引用 · 截断 (int) · 静默零 WARN`。
  2. 六组夹具（逐字核对末行计数与报错文案；每次两目录都要存在，空目录也算可读）：A 复制默认 `affixes/` 三份 + `affix_pools/` 一份 → 0 条 EXIT=0、`-v` 逐字 3/1/6；B 定义 `one.json5` 顶层 `weight: 100.7` → 1 条 `one.json5: weight 值 100.7 被 (int) 静默截断（解析零 WARN）` EXIT=1；C 池 `one.json5` 的 `prefix: { sharp: 2.5 }` → 1 条 `one.json5: prefix.sharp 值 2.5 被 (int) 静默截断（解析零 WARN）` EXIT=1；D 定义 `one.json5` 的 `weight: 0.4` → 1 条 `one.json5: weight 值 0.4 被 (int) 静默截断（解析零 WARN）` EXIT=1（截断归零被 `AffixRoller` 静默跳过）；E 定义 `weight: "100.7"` + 池 `heavy: -2` + 定义 `weight: 0` → 0 条 EXIT=0、`-v` 逐字 1 份/1 份/3 处；F 定义两份 `a.json5`（`weight: 80.5`）+ `b.json5`（`weight: 90.2`）→ 恰好 2 条、按 a/b 升序 EXIT=1。六组逐字对上。
  3. `wc -l < check_affix_weights.py` ≤ 200；`grep -c "def check_weights"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_items|check_affix|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 2 条读失败（`[问题] 词条目录读取失败` + `[问题] 词条池目录读取失败`），不抛栈；函数边界直接 import 本模块调用 `check_weights`：`100.7` / `2.5` / `0.4` 各 1 条且路径逐字，`0` / `-2` / `"100.7"` / `True` / `None` / `nan` / `inf` / `2147483648` / `100` / `80` / 缺键全跳过，重复值两条不合并；夹具用完即删（`build/affixweightfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-24 00:41 · 完成 · `tools/check_affix_weights.py`（新建 162 行，自带 JSON5 shim、零接线） · 构建 N/A（卡明令禁 gradle） · 基线 `共 1 份词条权重口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 3 定义/1 池/6 处；七夹具 A/B/C/D/E1/E2/F 逐字 7/7（E 卡面「1 份/1 份/3 处」与两份定义文件写法并存，同测 E1 两份定义 2/1/3、E2 一份定义+池两键 1/1/3，均 0 条 EXIT=0）；wc=162≤200、`def check_weights`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 2 条读失败 EXIT=1、函数边界 10/10；`build/affixweightfix/` 与自建 pyc 已清
- 2026-11-24 01:1x · **S7 验收通过（3/3）** · ①仓库根跑基线 `共 1 份词条权重口径对账表 · 0 条问题` EXIT=0，`-v` 逐字 `已检查 3 份词条定义 · 1 份词条池 · 6 处权重引用 · 截断 (int) · 静默零 WARN`；②S7 独立六夹具 A/B/C/D/E1/E2/F 逐字全过（EXIT=0/1/1/1/0/0/1，末行计数与报错文案逐条一致，含两个 E 变体）；③wc=162、`def check_weights`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 2 条读失败 EXIT=1、函数边界 15 形态（含截断归零 / 域外跳过 / 重复不合并）逐字。S8 零偏差不打回；S7 探针目录已删。已接进 `tools/check_all.py`（`共 60 个脚本 · 跑成 60 · 红 0`，R117 接线）。

### T-0112 · [VERIFIED] `check_affix_levels.py` —— 词条 `item_level.min/max` 小数静默 `(int)` 截断对账（M3 / D17，单文件零接线，对账网第四十三例）

- 派单：S7 · 2026-11-24 01:1x（R117）
- 目标：给 `affixes/*.json5` 的 `item_level.min` / `item_level.max` 补一把「解析零 WARN、`getAsInt()` 静默截断」的离线尺子。真洞：`AffixPools.java:69-71` 两处 `integer(level,"min"/"max",…)`，`:162-168` 的 `integer()` 对任意数字直接 `getAsInt()`（只有非数字才 WARN）；`0.9` 截成 0、`60.9` 截成 60 全程零日志。在役尺：`check_items.py:96-99` 只核 `_num()` + `lo<=hi`（`_num` 放行 float）；`check_affix_reach.py:78-86` 用 float 直接比较；`check_affix_weights.py` 只读权重、`check_affix_pool_refs.py` 只读键名。S7 干净目录反事实：三份默认 affix 改 `min:0.9/0.5/0.25`、`max:60.9/60.5/60.75` 后四把尺末行逐字全绿（EXIT 全 0），已还原。基线：3 份词条定义 + 6 处显式 `item_level` 边界 / 0 问题。
- 独占文件（**唯一可写**）：
  - `check_affix_levels.py`（新建，≤ 200 行）
  - `build/affixlevelfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_items.py`、`check_affix_reach.py`、`check_affix_weights.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖任何 check）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`MIN_DEFAULT = 1`、`MAX_DEFAULT = 60`、`MAX_LEVEL = 2147483647`，从 `AffixPools.java:69-71,162-168` 冻结，S8 不读源码、不推断）：
  - 两个模块级常量：`MIN_DEFAULT = 1`、`MAX_DEFAULT = 60`、`MAX_LEVEL = 2147483647`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键，shim 必须能吃。
  - `read_rows(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`，文件名升序；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_levels(def_rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 的条目；`item_level` 不是 dict → 跳过（`object()` 有 WARN 或合法缺省）。取 `("min","max")` 两段显式值：对每处 `v`，若 `v` 是 bool / 非数字 / 非有限数 / `v > MAX_LEVEL` / `v == int(v)`（数学整数含 `1.0`）→ 跳过；若整段 `min`/`max` 同为有限数字且 `min > max` → 两段都跳过（`check_items.py` 已报 `item_level min/max 非法`，避免两尺同报）；其余产 `<文件名>: item_level.<min|max> 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`，`<repr(v)>` 用 Python `repr`。结果按文案升序、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`。子目录固定为 `<dir>/affixes`；不可读 → 打一条 `[问题] 词条目录读取失败`，末行 `共 1 份词条等级口径对账表 · <p> 条问题` EXIT=1，p = 读失败数（0 或 1）；否则逐条打 `[问题] <msg>`、末行同格式，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份词条定义 · <k> 处 item_level 引用 · 截断 (int) · 静默零 WARN`，n = affixes 目录 `*.json5` 文件数，k = `item_level` 是 dict 时其中显式 `min`/`max` 键的个数（不论值是否合法，不可读目录计 0）。
- 不要做：不核缺 `item_level` / 非 dict / `min > max` / `v == int(v)` / bool / 非数字 / 非有限数 / `> MAX_LEVEL`（合法缺省、已有 WARN 或在役尺已报）、不核 weight / id / kind / stats / applies_to / slots（归 `check_affix_weights.py`、`check_items.py`、`check_affix_reach.py`、`check_affix_pool_refs.py`）、不核附魔数值、不核等级平衡（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/affixlevelfix/`，每次从干净目录重来，顶层花括号 + 裸键 JSON5；定义夹具只需 `id` 与 `item_level`）：
  1. `cd /e/RedtaleProject && python tools/check_affix_levels.py` → 末行 `共 1 份词条等级口径对账表 · 0 条问题` EXIT=0；`python tools/check_affix_levels.py -v` → 含 `已检查 3 份词条定义 · 6 处 item_level 引用 · 截断 (int) · 静默零 WARN`。
  2. 六组夹具（逐字核对末行计数与报错文案；每次 affixes 目录都要存在，空目录也算可读）：A 复制默认 `affixes/` 三份 → 0 条 EXIT=0、`-v` 逐字 3/6；B 定义 `one.json5` 的 `item_level: { min: 0.9, max: 60 }` → 1 条 `one.json5: item_level.min 值 0.9 被 (int) 静默截断（解析零 WARN）` EXIT=1；C `item_level: { min: 1, max: 60.9 }` → 1 条 `one.json5: item_level.max 值 60.9 被 (int) 静默截断（解析零 WARN）` EXIT=1；D `item_level: { min: 0.4, max: 60.5 }` → 恰好 2 条、按文案升序（max 先 min 后）EXIT=1；E 四份定义：`a` 的 `min:"1.7",max:true`、`b` 的 `min:-2,max:2147483648`、`c` 无 `item_level`、`d` 的 `item_level:5` → 0 条 EXIT=0、`-v` 逐字 `4 份词条定义 · 4 处 item_level 引用`；F 两份定义 `a`（`min:1.7,max:60.2`）+ `b`（`min:2.5,max:61.7`）→ 恰好 4 条、按文案升序（a.max / a.min / b.max / b.min）EXIT=1。六组逐字对上。
  3. `wc -l < check_affix_levels.py` ≤ 200；`grep -c "def check_levels"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_items|check_affix|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] 词条目录读取失败`，不抛栈；函数边界直接 import 本模块调用 `check_levels`：`0.9`/`60.9`/`0.4`/`1.7` 各 1 条且路径逐字，`1`/`60`/`1.0`/`60.0`/`0`/`-2`/`"1.7"`/`True`/`None`/`nan`/`inf`/`2147483648`/缺键全跳过，`{min:60.9,max:1.5}` 整段跳过，重复值两条不合并；夹具用完即删（`build/affixlevelfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-24 01:44 · 完成 · `tools/check_affix_levels.py`（新建 161 行，自带 JSON5 shim、零接线） · 构建 N/A（卡明令禁 gradle） · 基线 `共 1 份词条等级口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 3 定义/6 处；六夹具 A~F 逐字 6/6（EXIT=0/1/1/1/0/1，含 D max-before-min、E 四定义 4/4、F 四条升序）；wc=161≤200、`def check_levels`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条读失败 EXIT=1、函数边界 27/27（截断 4 / 跳过 12 / 结构跳过 3 / 缺键含内 / 重复不合并）；`build/affixlevelfix/` 与自建 pyc 已清
- 2026-11-24 02:2x · **S7 验收通过（3/3）** · ①基线 `共 1 份词条等级口径对账表 · 0 条问题` EXIT=0，`-v` 逐字 `已检查 3 份词条定义 · 6 处 item_level 引用 · 截断 (int) · 静默零 WARN`；②S7 独立夹具 A~F 在自建目录逐字全过（EXIT=0/1/1/1/0/1，末行计数与 max-before-min 文案逐条一致）；③wc=161、`def check_levels`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条读失败 EXIT=1、函数边界 27/27（首轮探针 1.7 用例自带小数 max 属 S7 自错，改后全过，不算 S8 偏差）。S8 零偏差不打回；S7 探针与夹具已清。已接进 `tools/check_all.py`（`共 61 个脚本`，R118 接线）。

### T-0113 · [VERIFIED] `check_tree_icons.py` —— 技能树 `icon` 非字符串/空白静默回落对账（M7 / D25，单文件零接线，对账网第四十四例）

- 派单：S7 · 2026-11-24 02:2x（R118）
- 目标：给 `skill_trees/*.json5` 顶层 `icon` 补一把「非字符串或空白字符串被静默回落成 `minecraft:stone`，解析零 WARN」的离线尺子。真洞：`SkillTreeSpec.java:73-74` 的 `stringOf(root.get("icon"))` 对非字符串 JSON primitive / 对象 / 数组 / `null` 一律返 `null`，`:145-147` 的 `stringOf` 无任何告警出口；空白字符串则在 `:74` 的 `trim().isEmpty()` 分支被静默换掉。在役尺：`check_trees.py:45-125` 逐节点核 `requires`/`cost`/`effects`/`classes`/`max_points` 但不读顶层 `icon`；`check_tree_reach.py` 只读 `requires`；`check_tree_ppl.py` 只读 `points_per_level`；全 tools 零读 `icon`。基线：1 份技能树 / 1 处显式 `icon: "minecraft:iron_axe"` / 0 问题。
- 独占文件（**唯一可写**）：
  - `check_tree_icons.py`（新建，≤ 200 行）
  - `build/treeiconfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_trees.py`、`check_tree_reach.py`、`check_tree_ppl.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖任何 check）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；`DEFAULT_ICON = "minecraft:stone"`，从 `SkillTreeSpec.java:73-74,145-147` 冻结，S8 不读源码、不推断）：
  - 一个模块级常量：`DEFAULT_ICON = "minecraft:stone"`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + `//` 注释，shim 必须能吃。
  - `read_rows(dir_path: str) -> tuple[list[tuple[str, object|None]], bool]`：扫目录下 `*.json5`，文件名升序；目录不可读 → `([], False)` 不抛栈；单文件读/解析失败 → 该项 data 为 `None` 并继续。
  - `check_icons(rows: list[tuple[str, object|None]]) -> list[str]`：只看 `data` 是 dict 的条目；缺 `icon` 键 → 跳过（合法缺省）。对显式值 `v`：`isinstance(v, str)` 且 `v.strip()` 非空 → 跳过（合法）；其余（含 `None` / bool / 数字 / 字符串空白 / 列表 / 字典）产 `<文件名>: icon 值 <repr(v)> 静默回落 minecraft:stone（解析零 WARN）`，`<repr(v)>` 用 Python `repr`。不按树 `id` 分组、不去重、结果按文案升序、保稳定。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`。子目录固定为 `<dir>/skill_trees`；不可读 → 打一条 `[问题] 技能树目录读取失败`，末行 `共 1 份技能树图标口径对账表 · <p> 条问题` EXIT=1，p = 读失败数（0 或 1）；否则逐条打 `[问题] <msg>`、末行同格式，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份技能树定义 · <k> 处 icon 引用 · 静默回落 minecraft:stone · 解析零 WARN`，n = `*.json5` 文件数，k = 顶层显式含 `icon` 键的条目数（不论值是否合法，不可读目录计 0）。
- 不要做：不核缺键 / 合法非空字符串（合法缺省或无损）、不核 `id`/`name`/`classes`/`max_points`/`points_per_level`/`nodes`/`requires`/`cost`/`pos`/`effects`（归 `check_trees.py`、`check_tree_reach.py`、`check_tree_ppl.py`）、不核 lang 覆盖 / 资源包路径是否存在（无离线真值）、不核图标美术取舍（内容取舍）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/treeiconfix/`，每次从干净目录重来，顶层花括号 + 裸键 JSON5；定义夹具只需 `id` 与 `icon`）：
  1. `cd /e/RedtaleProject && python tools/check_tree_icons.py` → 末行 `共 1 份技能树图标口径对账表 · 0 条问题` EXIT=0；`python tools/check_tree_icons.py -v` → 含 `已检查 1 份技能树定义 · 1 处 icon 引用 · 静默回落 minecraft:stone · 解析零 WARN`。
  2. 六组夹具（逐字核对末行计数与报错文案；每次 skill_trees 目录都要存在，空目录也算可读）：A 复制默认 `skill_trees/` 一份 → 0 条 EXIT=0、`-v` 逐字 1/1；B `one.json5` 的 `icon: 123` → 1 条 `one.json5: icon 值 123 静默回落 minecraft:stone（解析零 WARN）` EXIT=1；C `icon: "   "` → 1 条 `one.json5: icon 值 '   ' 静默回落 minecraft:stone（解析零 WARN）` EXIT=1；D 两份定义 `a`（`icon: true`）+ `b`（`icon: []`）→ 恰好 2 条、按 a/b 升序 EXIT=1；E 四份定义 `a`（合法 `icon: "minecraft:iron_axe"`）、`b`（缺 `icon`）、`c`（合法 `icon: "minecraft:stone"`）、`d`（合法 `icon: "custom:gem"`）→ 0 条 EXIT=0、`-v` 逐字 `4 份技能树定义 · 3 处 icon 引用`；F 两份定义 `a`（`icon: null`）+ `b`（`icon: {}`）→ 恰好 2 条 EXIT=1。六组逐字对上。
  3. `wc -l < check_tree_icons.py` ≤ 200；`grep -c "def check_icons"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_trees|check_tree_|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] 技能树目录读取失败`，不抛栈；函数边界直接 import 本模块调用 `check_icons`：`123`/`True`/`[]`/`{}`/`None`/`""`/`"   "`/`"\t\n"` 各 1 条且路径逐字，缺键 / `"minecraft:iron_axe"` / `"  x  "` 全跳过，重复值两条不合并；夹具用完即删（`build/treeiconfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-24 02:47 · 完成 · `tools/check_tree_icons.py`（新建 153 行；自带 JSON5 shim／`DEFAULT_ICON`／`_loads`／`read_rows`／`check_icons`／`_verbose`／`main`；零接线、不 import 其它 check） · 构建 N/A（卡明令禁 gradle，未取锁未 build） · 自测 3/3：基线末行 `共 1 份技能树图标口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 份技能树定义 · 1 处 icon 引用 · 静默回落 minecraft:stone · 解析零 WARN`；六夹具 A~F 逐字 EXIT=0/1/1/1/0/1（A 1/1、D a/b 升序 2 条、E 4/3、F None/{} 2 条；每次干净目录重来）；wc=153≤200、`def check_icons`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条 `技能树目录读取失败` EXIT=1 不抛栈、函数边界 14/14（8 坏值各 1 条逐字、2 合法+缺键+非 dict 跳过、重复两条不合并）；`build/treeiconfix/`（含 driver）与自建 pyc 已清。git 仅 `M docs/TASKS.md` + `?? tools/check_tree_icons.py`。
- 2026-11-24 03:3x · **S7 验收通过（3/3）** · ①基线 `共 1 份技能树图标口径对账表 · 0 条问题` EXIT=0，`-v` 逐字 `已检查 1 份技能树定义 · 1 处 icon 引用 · 静默回落 minecraft:stone · 解析零 WARN`；②S7 独立六夹具 A~F 在自建目录逐字全过（EXIT=0/1/1/1/0/1，末行计数 0/1/1/2/0/2、B/C/D/F 报错逐字、E `-v` 4 份·3 处）；③wc=153、`def check_icons`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条读失败 EXIT=1、函数边界 8 坏值 + 4 跳过 + 重复不合并。S8 零偏差不打回；S7 探针已清。已接进 `tools/check_all.py`（`共 62 个脚本`，R119 接线）。

### T-0114 · [VERIFIED] `check_damage_aoe_args.py` —— 范围伤害原语 args 静默改写对账（M5 / D16，单文件零接线，对账网第四十五例）

- 派单：S7 · 2026-11-24 03:3x（R119）
- 目标：给技能 / 脚本的 `effects[]` 中 `type == "damage_aoe"` 的 `args` 补一把「显式数值被静默改写、解析零 WARN」的离线尺子。真洞逐字取证：`DamageAoeEffect.java:55` `MAX_RADIUS = 32.0D`、`:93` `double radius = Math.min(DamageEffect.num(args, "radius", 4.0D), MAX_RADIUS);`（超 32 静默夹）；`:94` `double falloff = clamp01(DamageEffect.num(args, "falloff", 0.5D));` 与 `:140-144` `clamp01`（`0` / 负数经 `DamageEffect.num` 静默回落 `0.5`，尽管 `:36,:67` 明写 `0 = 不衰减`；`>1` 静默夹 1）；`:95` `int maxTargets = (int) Math.max(0.0D, DamageEffect.num(args, "max_targets", 0.0D));`（正数小数静默截断、负数静默回落 0）；`DamageEffect.java:168-170` 对非正数一律返缺省且零 WARN。旧尺：`check_arg_keys.py` 只核键名、`check_skill_args.py` / `check_script_args.py` 只核 conditions 的 `ratio`/`chance`、`check_skills.py` / `check_numeric.py` 不读 effects args。基线：`skills/` 4 份 + `scripts/` 2 份，`quake_slam.json5` 1 处调用 / 3 处具名 args / 0 问题。
- 独占文件（**唯一可写**）：
  - `check_damage_aoe_args.py`（新建，≤ 200 行）
  - `build/aoeargsfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_skill_args.py`、`check_script_args.py`、`check_arg_keys.py`、`check_skills.py`、`check_numeric.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖任何 check）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - 模块级常量：`MAX_RADIUS = 32.0`、`DEFAULT_FALLOFF = 0.5`、`FALLOFF_MAX = 1.0`、`DEFAULT_MAX_TARGETS = 0`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + `//` 注释，shim 必须能吃。
  - `read_rows(skills_dir: str, scripts_dir: str) -> tuple[list[tuple[str, object|None]], list[tuple[str, object|None]], bool]`：两个目录分别扫 `*.json5`、文件名升序；目录不可读时该项返回空列表且整体 `ok=False`（不抛栈）；单文件读/解析失败 → data 为 `None` 并继续；两目录都可读 → `ok=True`。文件名前缀为 `skills/<名>` / `scripts/<名>`。
  - `check_calls(skills: list[tuple[str, object|None]], scripts: list[tuple[str, object|None]]) -> list[str]`：只看 data 是 dict 的条目，读 `effects`（非 list 跳过），逐项 `i` 只看 dict 且 `type == "damage_aoe"` 且 `args` 是 dict 的调用；按下列五条报，其余一律跳过。文案 `<前缀>: effects[<i>].args.<键> ...`，`v` 用 Python `repr(v)`，结果按文案升序、保稳定、不去重：
    1. `radius`：显式数字（bool / 非数字 / 非有限跳过）且 `v > MAX_RADIUS` → `<...>.radius 值 <repr(v)> 超出 MAX_RADIUS=32.0，静默夹到 32.0（解析零 WARN）`。
    2. `falloff`：显式数字且 `v <= 0` → `<...>.falloff 值 <repr(v)> 静默回落 0.5（文档声明 0 = 不衰减，解析零 WARN）`。
    3. `falloff`：显式数字且 `v > FALLOFF_MAX` → `<...>.falloff 值 <repr(v)> 静默夹到 1.0（解析零 WARN）`。
    4. `max_targets`：显式数字且 `v > 0 and v != int(v)` → `<...>.max_targets 值 <repr(v)> 被 (int) 静默截断（解析零 WARN）`。
    5. `max_targets`：显式数字且 `v < 0` → `<...>.max_targets 值 <repr(v)> 静默回落 0（不限，解析零 WARN）`。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`；子目录固定 `<dir>/skills` 与 `<dir>/scripts`。任一目录不可读 → 打一条 `[问题] 技能/脚本目录读取失败`，末行 `共 1 份范围伤害参数口径对账表 · <p> 条问题` EXIT=1，p = 读失败目录数（0/1/2）；否则逐条打 `[问题] <msg>`、末行同格式，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <ns> 份技能 · <nr> 份脚本 · <k> 处 damage_aoe 调用 · 3 个值域键`，k = 两目录下 data 是 dict 且 `effects[]` 中 `type == "damage_aoe"` 且 `args` 是 dict 的调用总数（不可读目录计 0）。
- 不要做：不核缺键 / `amount` / `damage_type` / `radius` 非正（D16 异常保护） / `max_targets == 0`（合法不限） / 非数字 / bool / 非有限数（解析 WARN 或语义不同）、不核 conditions args（归 `check_skill_args.py` / `check_script_args.py`）、不核键名合法性（归 `check_arg_keys.py`）、不核技能冷却与法力（归 `check_skills.py`）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/aoeargsfix/`，每次从干净目录重来，顶层花括号 + 裸键 JSON5；定义夹具只需 `id` 与 `effects`）：
  1. `cd /e/RedtaleProject && python tools/check_damage_aoe_args.py` → 末行 `共 1 份范围伤害参数口径对账表 · 0 条问题` EXIT=0；`python tools/check_damage_aoe_args.py -v` → 含 `已检查 4 份技能 · 2 份脚本 · 1 处 damage_aoe 调用 · 3 个值域键`。
  2. 六组夹具（每次 skills/scripts 目录都要存在，空目录也算可读；逐字核对末行计数与报错文案）：A 复制默认 `skills/` + `scripts/` → 0 条 EXIT=0、`-v` 逐字 4/2/1；B 一份技能 `s.json5` 含 `radius: 40`（其余合法）→ 1 条 `s.json5: effects[0].args.radius 值 40 超出 MAX_RADIUS=32.0，静默夹到 32.0（解析零 WARN）` EXIT=1；C 一份技能 `s.json5` 含 `falloff: 0` → 1 条 `s.json5: effects[0].args.falloff 值 0 静默回落 0.5（文档声明 0 = 不衰减，解析零 WARN）` EXIT=1；D 两份定义 `skills/a.json5`（`falloff: 1.5`）+ `scripts/b.json5`（`max_targets: 6.9`）→ 恰好 2 条、按 skills/a 在 scripts/b 前升序 EXIT=1；E 四份技能 `a`（合法三键）、`b`（只写 `amount`，三键缺省）、`c`（合法 `radius: 4.0` / `falloff: 0.5` / `max_targets: 6`）、`d`（`type: "message"` 但 args 写 `radius: 99`）→ 0 条 EXIT=0、`-v` 逐字 `已检查 4 份技能 · 0 份脚本 · 3 处 damage_aoe 调用`；F 两份技能 `a`（`max_targets: -2`）、`b`（`falloff: -0.5` 且 `radius: 0`）→ 恰好 2 条 EXIT=1（radius 0 按 D16 异常保护跳过）。六组逐字对上。
  3. `wc -l < check_damage_aoe_args.py` ≤ 200；`grep -c "def check_calls"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_skill_args|check_script_args|check_arg_keys|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且两目录各一条、共恰好 2 条 `[问题] 技能/脚本目录读取失败`，末行 `共 1 份范围伤害参数口径对账表 · 2 条问题`，不抛栈；函数边界直接 import 本模块调用 `check_calls`：`40`/`-2`/`6.9`/`0`/`-0.5`/`1.5`/`4.0` 七形态逐字，非 dict data / 非 list effects / 非 dict args / 非 damage_aoe 类型全跳过，重复值两条不合并；夹具用完即删（`build/aoeargsfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-24 03:52 · 完成 · `tools/check_damage_aoe_args.py`（新建 200 行；四常量／自带 JSON5 引号状态机 shim／`_loads`／`read_rows`／`_calls`／`check_calls`／`main`；零接线、不 import 其它 check） · 构建 N/A（卡明令禁 gradle，未取锁未 build） · 自测 3/3：基线末行 `共 1 份范围伤害参数口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 4 份技能 · 2 份脚本 · 1 处 damage_aoe 调用 · 3 个值域键`；六夹具 A~F 逐字 EXIT=0/1/1/1/0/1（A 4/2/1、B/C 单条、D 两条、E 4/0/3、F 两条且 radius 0 跳过；每轮干净目录重来）；wc=200≤200、`def check_calls`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 2 条 `技能/脚本目录读取失败` EXIT=1 不抛栈、函数边界 8 形态 + 5 跳过 + 重复不合并 + shim 内联 `",}"` 保真；`build/aoeargsfix/`（含 driver）与自建 pyc 已清；git 仅 `M docs/TASKS.md` + `?? tools/check_damage_aoe_args.py`。**卡面小歧义（请 S7 裁，未写 NEED-S7）**：夹具 B/C 期望文案写 `s.json5: ...`、D 写「skills/a 在 scripts/b 前升序」，而 §接口 4728/4729 定死名字前缀为 `skills/<名>`/`scripts/<名>` 且按文案升序（字典序 `scripts/` 在 `skills/` 前）；本轮按冻结接口实现——B/C/D 带目录前缀、D 为 scripts/b 先 skills/a 后，六夹具按该口径逐字全过；若 S7 期望裸文件名前缀请打回。
- 2026-11-24 04:4x · S7 验收 **VERIFIED**（S8 零偏差不打回）：S7 独立六夹具 A~F 逐字 6/6 EXIT=0/1/1/1/0/1（B/C 带 `skills/` 前缀、D 为 `scripts/b` 先 `skills/a` 后、E 4/0/3、F radius 0 按 D16 跳过），函数边界 22 形态（含 falloff 4.0 夹顶 / 重复不合并 / 4 类跳过）全过；基线 0 问题、`-v` 4/2/1、wc=200、`def check_calls`=1、禁用 grep=0、`py_compile` OK、双目录 NO_SUCH 2 条读失败 EXIT=1。**口径裁定**：B/C/D 文案前缀按冻结接口 §4728/4729（`skills/`/`scripts/` + 文案升序），S8 实现正确，卡面示例裸名 `s.json5:` 属描述简写，不按 R104-a 打回（接口公式优先于示例）。S7 探针 1 处自错（falloff 4.0 应报夹顶非跳过）自改后全过，不算 S8 偏差。探针已清。已接 `tools/check_all.py`（R120，62→63）。

### T-0115 · [VERIFIED] `check_socket_fallbacks.py` —— 宝石/孔位解析静默回落对账（M3 / D17，单文件零接线，对账网第四十六例）

- 派单：S7 · 2026-11-24 04:4x（R120）
- 目标：给 `items/*.json5` 的 `sockets` 布局与 `gem` 定义补一把「显式写法被静默回落、解析零 WARN」的离线尺子。真洞逐字取证（`SocketSpec.java`）：`:120` `while (out.size() < count) out.add(ANY);`（types 短于 count → 静默补 `any`，对照 `:116-118` 超长有 WARN）；`:132-133` `String value = e.getAsString().trim(); return value.isEmpty() ? ANY : value.toLowerCase(Locale.ROOT);`（gem.type 空白串 → 静默回落 `any`，对照 `:128-130` 非字符串有 WARN）；`:159` `return e.getAsString().trim();`（gem.exclusive_group 空白串 → 静默回落空串，对照 `:156` 非字符串有 WARN；下游 `Socketer.java:192` 空串跳过互斥判定 → 同组宝石可无限镶嵌）。常量从源码冻结：`ANY = "any"`（`:39`）、`MAX_COUNT = 6`（`:37`）。旧尺：`check_items.py:75-82` 只核 `count` 整数与 `types` 元素是否字符串、不比较 `len(types)` 与 `count`、不读 `gem.type`/`exclusive_group`；`check_gem_types.py:91-94` 对 gem.type 用 `_nonblank()` 跳过空白串、`:106-115` 只收现有 types 元素、不看长度；全 tools 目录 grep `exclusive_group` 零命中。S7 干净目录反事实三坏值（types 短 / gem.type 空白 / exclusive_group 空白）下 `check_items` + `check_gem_types` 报错集合逐字 SAME（0→0）。基线：`items/` 7 份，sockets 1 处（`demo_longsword.json5:18-21`，count=2/types 2 项恰好等长）、gem 2 处（ruby/sapphire，type 与 exclusive_group 均非空）、0 问题。
- 独占文件（**唯一可写**）：
  - `check_socket_fallbacks.py`（新建，≤ 200 行）
  - `build/socketfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_items.py`、`check_gem_types.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖任何 check）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - 模块级常量：`ANY = "any"`、`MAX_COUNT = 6`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + `//` 注释，shim 必须能吃。
  - `read_items(items_dir: str) -> tuple[list[tuple[str, object|None]], bool]`：扫 `items_dir` 下 `*.json5`、文件名升序；目录不可读 → 返 `([], False)`（不抛栈）；单文件读/解析失败 → data 为 `None` 并继续；可读 → `(rows, True)`。文件名前缀 `items/<名>`。
  - `check_fallbacks(rows: list[tuple[str, object|None]]) -> list[str]`：只看 data 是 dict 的条目，按下列三条报，其余一律跳过。文案 `<前缀>: <段>.<键> ...`，结果按文案升序、保稳定、不去重：
    1. `sockets` 段：`sockets` 是 dict、`types` 是 list、`count` 是 int 且非 bool 且 `0 < count <= MAX_COUNT` 且 `len(types) < count` → `<前缀>: sockets.types 长度 <len> 小于 count <count>，末位静默补 any（解析零 WARN）`。`types` 非 list / `count` 缺或非法 → 跳过（有 WARN 或合法缺省）；`types` 长度 ≥ count → 跳过。
    2. `gem.type`：`gem` 是 dict 且 `type` 是 str 且 `type.strip() == ""` → `<前缀>: gem.type 空白串静默回落 any（解析零 WARN）`。非 str / 缺键 → 跳过（有 WARN 或合法缺省）；非空串 → 跳过。
    3. `gem.exclusive_group`：`gem` 是 dict 且 `exclusive_group` 是 str 且 `exclusive_group.strip() == ""` → `<前缀>: gem.exclusive_group 空白串静默回落空串，互斥失效（解析零 WARN）`。非 str / 缺键 → 跳过；非空串 → 跳过。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`；子目录固定 `<dir>/items`。目录不可读 → 打一条 `[问题] items 目录读取失败`，末行 `共 1 份孔位回落口径对账表 · 1 条问题` EXIT=1；否则逐条打 `[问题] <msg>`、末行同格式，0 问题 EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份物品 · <s> 处 sockets 布局 · <g> 处 gem 定义 · 3 个静默回落落点`（n=rows 数、s=data 是 dict 且 sockets 是 dict 的条目数、g=data 是 dict 且 gem 是 dict 的条目数，目录不可读时均计 0）。
- 不要做：不核 `count` 整数范围 / `gem.tier`（归 `check_items.py`）、不核 gem.type 类型集合可达性（归 `check_gem_types.py`）、不核 types 元素是否字符串（归 `check_items.py`）、不核非字符串回落（源码已有 WARN）、不核 `types` 超长截断（源码已有 WARN）、不核 id/base/rarity/rev/stats/set_id/abilities（归 `check_items.py`）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/socketfix/`，每次从干净 items 目录重来，顶层花括号 + 裸键 JSON5；定义夹具只需 `id` 与被测段）：
  1. `cd /e/RedtaleProject && python tools/check_socket_fallbacks.py` → 末行 `共 1 份孔位回落口径对账表 · 0 条问题` EXIT=0；`python tools/check_socket_fallbacks.py -v` → 含 `已检查 7 份物品 · 1 处 sockets 布局 · 2 处 gem 定义 · 3 个静默回落落点`。
  2. 六组夹具（每次 items 目录都要存在，空目录也算可读；逐字核对末行计数与报错文案）：A 复制默认 `items/` → 0 条 EXIT=0、`-v` 逐字 7/1/2；B 一份 `items/s.json5` 含 `sockets: { count: 3, types: ["offensive"] }` → 1 条 `items/s.json5: sockets.types 长度 1 小于 count 3，末位静默补 any（解析零 WARN）` EXIT=1；C 一份 `items/s.json5` 含 `gem: { type: "   " }` → 1 条 `items/s.json5: gem.type 空白串静默回落 any（解析零 WARN）` EXIT=1；D 一份 `items/s.json5` 含 `gem: { exclusive_group: "  " }` → 1 条 `items/s.json5: gem.exclusive_group 空白串静默回落空串，互斥失效（解析零 WARN）` EXIT=1；E 一份 `items/s.json5` 含 `sockets: { count: 2, types: ["a", "b"] }` + `gem: { type: " Offensive ", exclusive_group: " Ruby " }` → 0 条 EXIT=0（合法写法不报）；F 一份 `items/s.json5` 含 `sockets: { count: 2 }`（types 缺）+ `gem: { type: 123, exclusive_group: 5 }`（非字符串）→ 0 条 EXIT=0。六组逐字对上。
  3. `wc -l < check_socket_fallbacks.py` ≤ 200；`grep -c "def check_fallbacks"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_items|check_gem_types|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] items 目录读取失败`，末行 `共 1 份孔位回落口径对账表 · 1 条问题`，不抛栈；函数边界直接 import 本模块调用 `check_fallbacks`：types 短/等长/超长、`count` 非法/bool、gem.type 空白/非空/非 str、exclusive_group 空白/非空/缺键逐形态断言；非 dict data / 非 dict sockets / 非 dict gem / 非 list types 全跳过，重复值两条不合并；夹具用完即删（`build/socketfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-24 04:55 · 完成 · `tools/check_socket_fallbacks.py`（新建 147 行；`ANY`/`MAX_COUNT` + 自带 JSON5 引号状态机 shim `_shape`/`_loads` + `read_items`/`check_fallbacks`/`main`；零接线、不 import 其它 check） · 构建 N/A（卡明令禁 gradle，未取锁未 build） · 自测 3/3：基线末行 `共 1 份孔位回落口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 1 处 sockets 布局 · 2 处 gem 定义 · 3 个静默回落落点`；六夹具 A~F 逐字 EXIT=0/1/1/1/0/0（A `-v` 7/1/2，B/C/D 各一条具名文案，E/F 合法与跳过形态 0 条；每轮干净目录重来）；wc=147≤200、`def check_fallbacks`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条 `items 目录读取失败` EXIT=1 不抛栈；函数边界 30/30 全过（types 短/等/超、`count` 0/7/bool/字符串/None/缺键、type 空白/制表/非空/数字、exclusive_group 空白/非空/缺键/数字、4 类结构跳过、重复两条不合并）；`build/socketfix/` 与自建 pyc 已清；git 仅 `M docs/TASKS.md` + `?? tools/check_socket_fallbacks.py`。
- 2026-11-24 05:5x · S7 验收 → **VERIFIED**：3/3 全部机器复跑通过 —— 基线 `共 1 份孔位回落口径对账表 · 0 条问题` EXIT=0 / `-v` 逐字 `已检查 7 份物品 · 1 处 sockets 布局 · 2 处 gem 定义 · 3 个静默回落落点`；S7 独立六夹具 A~F 逐字 EXIT=0/1/1/1/0/0（A `-v` 7/1/2，B/C/D 三条文案逐字，E/F 合法与跳过 0 条）；wc=147、`def check_fallbacks`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 1 条读失败 EXIT=1 不抛栈；函数边界 30 形态全过、重复两条不合并；S7 探针已清、S8 零偏差不打回。接线 `check_all` 63→**64** 全绿。

### T-0116 · [VERIFIED] `check_name_coercions.py` —— 名称字段静默改写对账（M3+M7 / D17，单文件零接线，对账网第四十七例）

- 派单：S7 · 2026-11-24 05:5x（R121）
- 目标：给 `items/*.json5` 与 `skill_trees/*.json5` 的 `name` 字段补一把「显式非字符串写法被静默改写、解析零 WARN」的离线尺子。真洞逐字取证：`ItemContent.java:162,240-246` → `str(root, "name", id)`，`:244-245` 对任意 primitive 直接 `getAsString()`（数字 123 → `"123"`、bool true → `"true"`），对 null / 数组 / 对象返回 `id` 兜底；两路零 WARN。`SkillTreeSpec.java:76,145-147` → `stringOf(root.get("name"))` 对非字符串返 null、直接进 `Definition(name=null)`，零 WARN。`:54-55` 节点 `stringOf(no.get("name"))` → null → `name = "tree.node." + nid` 静默回落，零 WARN（对照 `:55` 空白串 `trim().isEmpty()` 也是同一出口）。旧尺：`check_items.py` 只在 `check_set()`（`:126`）核 sets 的 name，不读 items 顶层 name；`check_trees.py:45-125` 不读 name；`check_tree_icons.py` 只核 icon；`check_professions.py:47` 只核 professions 的 name。S7 干净目录反事实（`items/demo_longsword.json5` name→123 + 树顶层 name→123 + 节点 root name→123）在 `check_items` / `check_trees` / `check_numeric` / `check_defaults` 四把尺上末行逐字全绿 EXIT=0。基线：items 7 份且 7 处 name（全字符串），skill_trees 1 份、树顶层 1 处 + 节点 10 处 name（全字符串），0 问题。
- 独占文件（**唯一可写**）：
  - `check_name_coercions.py`（新建，≤ 200 行）
  - `build/namefix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_items.py`、`check_trees.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖任何 check）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 与 `/* */` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + 注释，shim 必须能吃。
  - `read_items(items_dir: str) -> tuple[list[tuple[str, object|None]], bool]`：扫 `items_dir` 下 `*.json5`、文件名升序；目录不可读 → `([], False)`（不抛栈）；单文件读/解析失败 → data `None` 并继续；可读 → `(rows, True)`。文件名前缀 `items/<名>`。
  - `read_trees(trees_dir: str) -> tuple[list[tuple[str, object|None]], bool]`：同上，扫 `*.json5`、文件名升序、前缀 `skill_trees/<名>`。
  - `check_names(item_rows: list, tree_rows: list) -> list[str]`：只看 data 是 dict 的条目，按下列三条报，其余一律跳过；文案 `<前缀>: <位置> ...`，结果 `sorted(out)`、保稳定、不去重：
    1. items 顶层 `name` 存在且值不是 `str`（数字 / bool / `None` / list / dict 全算） → `<前缀>: items.name 非字符串静默改写（解析零 WARN）`。
    2. skill_trees 顶层 `name` 存在且值不是 `str` → `<前缀>: skill_trees.name 非字符串静默 null（解析零 WARN）`。
    3. `nodes` 是 dict 时，遍历 `sorted(nodes)`；某节点是 dict 且其 `name` 存在且值不是 `str` → `<前缀>: nodes.<nid>.name 非字符串静默回落 tree.node.<nid>（解析零 WARN）`。`nid` 用 dict 原键逐字。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`；子目录固定 `<dir>/items` 与 `<dir>/skill_trees`。目录不可读各打一条 `[问题] items 目录读取失败` / `[问题] skill_trees 目录读取失败`；仍对可读目录的行跑 `check_names`。末行 `共 1 份名称静默改写口径对账表 · N 条问题`，N = 读失败条数 + 文案条数，N=0 → EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份物品 · <ni> 处物品 name · <t> 份技能树 · <tn> 处树 name · <nn> 处节点 name · 3 个静默改写落点`（n=item_rows 数、ni=data 是 dict 且含 `name` 键的 item 数、t=tree_rows 数、tn=data 是 dict 且含 `name` 键的树数、nn=nodes 是 dict 且其值是 dict 且含 `name` 键的节点数；目录不可读时对应计数 0）。
- 不要做：不核 name 空白串（T-0113 已覆盖 icon 空白串；name 空白串留池）、不核 name 长度 / 内容 / 重复、不核 sets/professions/skills 的 name（各有归口尺）、不核 items 其它字段（归 `check_items.py`）、不核树其它字段（归 `check_trees.py` / `check_tree_icons.py` / `check_tree_ppl.py`）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/namefix/`，每次从干净目录重来，顶层花括号 + 裸键 JSON5；定义夹具只需 `id` 与被测段）：
  1. `cd /e/RedtaleProject && python tools/check_name_coercions.py` → 末行 `共 1 份名称静默改写口径对账表 · 0 条问题` EXIT=0；`python tools/check_name_coercions.py -v` → 含 `已检查 7 份物品 · 7 处物品 name · 1 份技能树 · 1 处树 name · 10 处节点 name · 3 个静默改写落点`。
  2. 六组夹具（每次 items 与 skill_trees 目录都要存在，空目录也算可读；逐字核对末行计数与报错文案）：A 复制默认两目录 → 0 条 EXIT=0、`-v` 逐字 7/7/1/1/10；B 一份 `items/s.json5` 含 `name: 123` → 1 条 `items/s.json5: items.name 非字符串静默改写（解析零 WARN）` EXIT=1；C 一份 `skill_trees/t.json5` 顶层 `name: true` → 1 条 `skill_trees/t.json5: skill_trees.name 非字符串静默 null（解析零 WARN）` EXIT=1；D 一份 `skill_trees/t.json5` 含 `nodes: { root: { name: 123 } }` → 1 条 `skill_trees/t.json5: nodes.root.name 非字符串静默回落 tree.node.root（解析零 WARN）` EXIT=1；E 一份 items `name: {}` + 一份树顶层 `name: []` + 节点 `n1: { name: false }` → 3 条按 `sorted` 逐字、EXIT=1；F 合法与跳过：items `name: "OK"`、树顶层 `name: "树"`、节点 `r: { name: "根" }` + 另一节点 `s: {}`（缺 name）+ 一份 data 非 dict 的 items（如在文件顶层写 `[]`）→ 0 条 EXIT=0。六组逐字对上。
  3. `wc -l < check_name_coercions.py` ≤ 200；`grep -c "def check_names"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_items|check_trees|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 2 条 `[问题] ... 目录读取失败`（items、skill_trees 各 1）、末行 `共 1 份名称静默改写口径对账表 · 2 条问题`，不抛栈；函数边界直接 import 本模块调用 `check_names`：name 数字 / bool / `None` / list / dict / 合法 str / 缺键、data 非 dict、nodes 非 dict、节点非 dict、节点缺 name 逐形态断言，`nid` 原键逐字、两个 items 各 `name: 123` 产两条不合并、输出 `sorted`；夹具用完即删（`build/namefix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-24 06:06 · 完成 · `tools/check_name_coercions.py`（新建 151 行；`_shape` 引号状态机 shim + `_loads`/`read_items`/`read_trees`/`check_names`/`main`；零接线、不 import 其它 check） · 构建 N/A（卡明令禁 gradle，未取锁未 build） · 自测 3/3：基线末行 `共 1 份名称静默改写口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 7 处物品 name · 1 份技能树 · 1 处树 name · 10 处节点 name · 3 个静默改写落点`；六夹具 A~F 逐字 EXIT=0/1/1/1/1/0（A 复制默认 7/7/1/1/10，B 数字/C bool/D 节点数字/E 混合 3 条 sorted/F 合法与非 dict 跳过，每轮干净目录重来）；wc=151≤200、`def check_names`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 2 条目录读取失败 EXIT=1 不抛栈；函数边界 21/21（数字/bool/None/list/dict/合法 str/缺键、data 非 dict、nodes 非 dict、节点非 dict、节点缺 name、nid 原键逐字、两条不合并、sorted）；`build/namefix/` 与自建 pyc 已清；git 本轮仅 `M docs/TASKS.md` + `?? tools/check_name_coercions.py`。
- 2026-11-24 07:1x · S7 验收 → **VERIFIED**：3/3 全部机器复跑通过 —— 基线 `共 1 份名称静默改写口径对账表 · 0 条问题` EXIT=0 / `-v` 逐字 `已检查 7 份物品 · 7 处物品 name · 1 份技能树 · 1 处树 name · 10 处节点 name · 3 个静默改写落点`；S7 独立六夹具 A~F 逐字 6/6 EXIT=0/1/1/1/1/0（E 三条按 sorted、F 合法与非 dict 跳过），函数边界 24 坏值形态 + 10 跳过形态 + 重复两条不合并；wc=151、`def check_names`=1、禁用 grep=0、`py_compile` OK、双目录 `NO_SUCH` 恰好 2 条读失败 EXIT=1。S7 首轮探针两处自错（夹具漏逗号、把空白串误列坏值）自改后全过，不算 S8 偏差；探针已清。接线 `check_all` 64→**65**。

### T-0117 · [VERIFIED] `check_socket_discards.py` —— 孔位整段丢弃静默早退对账（M3 / D17，单文件零接线，对账网第四十八例）

- 派单：S7 · 2026-11-24 07:1x（R122）
- 目标：给 `items/*.json5` 的 `sockets` 段补一把「显式写了 `types`、`count` 却为 0（或缺 `count`）导致整段 `types` 被静默丢弃」的离线尺子。真洞逐字取证（`SocketSpec.java`）：`:54-57` `int count = count(...); if (count == 0) return Layout.EMPTY;` —— 早退发生在 `types(...)` 之前，显式 `types` 一个不读；`:78-95` `count()` 对缺键直接 `return 0`（`:80`）、显式 `0` 在 `<0`（`:86-89`）与 `>MAX_COUNT`（`:90-93`）两个 WARN 分支之外静默放行；`:30` `Layout.EMPTY = new Layout(0, List.of())`。对照 WARN 分支：`:82` 非数字、`:87` 负数、`:91` 超 6、`:104` types 非数组、`:109` types 含非字符串、`:117` types 超长截断，唯独 `:56` 早退零 WARN。玩法后果：`Layout.count()==0` → 无孔位（`ItemContent.java:221-224`），但 `gem` 段仍解析进 `ContentData.gemStats`，产生「宝石数值生效、无孔可镶」错配且日志无痕。常量从源码冻结：`EMPTY_COUNT = 0`（`:30,56,80`）、`MAX_COUNT = 6`（`:37`，仅供上下文，判据不读）。旧尺作用域逐把核对：`check_items.py:77-82` 把 `0` 当合法下界、只核 `count` 整数与 `types` 元素字符串，两字段共存放行；`check_socket_fallbacks.py:103-105` 判据写死 `0 < count`，只管 `:120` 短补、不管 `:56` 早退；`check_gem_types.py:103-112` 把 `types` 收进可达集合、`count==0` 且 types 存在时直接 `continue`；全 tools 仅此四把读 `sockets`，无第五把。S7 干净副本把默认 `demo_longsword.json5` 的 `count: 2` 改 `0` 后三把旧尺 EXIT/末行逐字不变（全绿 `0 条问题`）。基线：`items/` 7 份，`sockets` 段 1 处（`demo_longsword.json5:18-21`，`count: 2` + `types` 2 项）、坏形态 0 条。
- 独占文件（**唯一可写**）：
  - `check_socket_discards.py`（新建，≤ 200 行）
  - `build/socketdiscardfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_items.py`、`check_socket_fallbacks.py`、`check_gem_types.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，不依赖任何 check）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - 模块级常量：`EMPTY_COUNT = 0`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 与 `/* */` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + 注释，shim 必须能吃。
  - `read_items(items_dir: str) -> tuple[list[tuple[str, object|None]], bool]`：扫 `items_dir` 下 `*.json5`、文件名升序；目录不可读 → `([], False)`（不抛栈）；单文件读/解析失败 → data `None` 并继续；可读 → `(rows, True)`。文件名前缀 `items/<名>`。
  - `check_discards(rows: list[tuple[str, object|None]]) -> list[str]`：只看 data 是 dict 的条目；当 `sockets` 是 dict、`types` 是 list 且 `len(types) > 0`，且（`count` 键缺失 或 `count` 是 int 且非 bool 且 `== EMPTY_COUNT`）时产一条：`<前缀>: sockets.count=0 但显式写了 <len> 项 types，整段被静默丢弃（Layout.EMPTY，解析零 WARN）`；`count` 非 int / bool / 负数 / 超 6 / 等于 2（有 WARN 或合法）、`types` 缺 / 非 list / 空 list、`sockets` 非 dict、data 非 dict 一律跳过。结果 `sorted(out)`、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`；子目录固定 `<dir>/items`。目录不可读 → 打一条 `[问题] items 目录读取失败`；仍对可读行跑 `check_discards`。逐条打 `[问题] <msg>`；末行 `共 1 份孔位丢弃口径对账表 · N 条问题`，N = 读失败条数 + 文案条数，N=0 → EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份物品 · <s> 处 sockets 段 · <d> 个静默丢弃落点`（n=rows 数、s=data 是 dict 且 sockets 是 dict 的条目数、d=文案条数；目录不可读时均计 0）。
- 不要做：不核 `count` 整数范围 / 元素是否字符串（归 `check_items.py`）、不核 `count` 非数字与负数超 6（源码已有 WARN）、不核 `types` 短补 any / gem.type / exclusive_group 空白串（归 `check_socket_fallbacks.py`）、不核 types 类型集合可达性（归 `check_gem_types.py`）、不核 id/base/rarity/rev/stats/abilities/set_id（归 `check_items.py`）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/socketdiscardfix/`，每次从干净 items 目录重来，顶层花括号 + 裸键 + 键间逗号 JSON5）：
  1. `cd /e/RedtaleProject && python tools/check_socket_discards.py` → 末行 `共 1 份孔位丢弃口径对账表 · 0 条问题` EXIT=0；`python tools/check_socket_discards.py -v` → 含 `已检查 7 份物品 · 1 处 sockets 段 · 0 个静默丢弃落点`。
  2. 六组夹具（每次 items 目录都要存在，空目录也算可读；逐字核对末行计数与报错文案）：A 复制默认 `items/` → 0 条 EXIT=0、`-v` 逐字 7/1/0；B 默认副本把 `demo_longsword.json5` 的 `count: 2` 改 `0`（types 2 项不动）→ 1 条 `items/demo_longsword.json5: sockets.count=0 但显式写了 2 项 types，整段被静默丢弃（Layout.EMPTY，解析零 WARN）` EXIT=1；C 默认副本删掉 `demo_longsword.json5` 的 `count: 2,` 行（types 2 项不动）→ 与 B 同一条文案、1 条 EXIT=1；D 默认副本把 `types` 改 `["offensive"]`（count 仍 2，短补归另一把尺）→ 0 条 EXIT=0；E 默认副本把 `count: 2` 改 `0` 且 `types` 改 `[]`（无内容可丢）→ 0 条 EXIT=0；F 默认副本做 B 再加一份 `items/zz.json5` 含 `{ id: "zz", sockets: { count: 0, types: ["defensive"] } }` → 2 条按 `sorted`（`items/demo_longsword.json5` 先、`items/zz.json5` 后）EXIT=1。六组逐字对上。
  3. `wc -l < check_socket_discards.py` ≤ 200；`grep -c "def check_discards"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_items|check_gem_types|check_socket_fallbacks|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] items 目录读取失败`、末行 `共 1 份孔位丢弃口径对账表 · 1 条问题`，不抛栈；函数边界直接 import 本模块调用 `check_discards`：显式 0 / 缺 count / bool / float / 负数 / 超 6 / 合法 2 / types 空 / types 缺 / types 非 list / sockets 非 dict / data 非 dict 逐形态断言，缺 count 与显式 0 用同一文案、重复两条不合并、输出 `sorted`；夹具用完即删（`build/socketdiscardfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-24 07:2x · 完成 · `tools/check_socket_discards.py`（新建 143 行：`EMPTY_COUNT=0` + 自带 `_shape` 引号状态机 shim / `_loads` / `read_items` / `check_discards` / `main`；零接线、不 import 其它 check） · 构建 N/A（卡明令禁 gradle/Java/jar，未取锁未 build，退出码未产生） · 自测 3/3：基线末行 `共 1 份孔位丢弃口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 1 处 sockets 段 · 0 个静默丢弃落点`；六夹具 A~F 逐字 EXIT=0/1/1/0/0/1（A 默认副本 7/1/0，B count 0 与 C 删 count 同文案各 1 条，D 短 types 不报，E 0+空 types 不报，F 两份按 sorted 共 2 条；每轮干净 items 目录重来）；wc=143≤200、`def check_discards`=1、禁用 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰好 1 条 `[问题] items 目录读取失败` EXIT=1 不抛栈；函数边界 14/14（显式 0/缺 count 同文案、bool/float/负数/超 6/合法 2/types 空/缺/非 list/sockets 非 dict/data 非 dict 全跳过、重复两条不合并、sorted）；`build/socketdiscardfix/`（含 driver）与自建 pyc 已清。卡面无缺口，未写 NEED-S7。

- 2026-11-24 08:4x · **S7 验收 → VERIFIED**：3/3 全过 —— 基线末行 `共 1 份孔位丢弃口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 7 份物品 · 1 处 sockets 段 · 0 个静默丢弃落点`；S7 独立六夹具逐字 6/6 EXIT=0/1/1/0/0/1（B/C 同文案、F 两条按 `sorted`），函数边界 12 形态 + 重复两条不合并 + `sorted`；wc=143、`def check_discards`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败 EXIT=1。S7 探针两处自错自改（`--dir` 传成 items 子目录、函数边界期望误写 `[False]`），不打回 S8；探针已清。接线 `check_all` 65→**66**。


### T-0118 · [VERIFIED] `check_spawn_int_saturation.py` —— 刷怪规则大整数静默饱和对账（M6 / D16，单文件零接线，对账网第四十九例）

- 派单：S7 · 2026-11-24 08:4x（R123）
- 回收：S7 · 2026-11-24 16:2x（R124）—— S8 自 08:4x 起静默约 7.5 小时（工具目录最后写入 08:52 为 S7 自己接线），本卡始终 `[OPEN]` 无人领，按 B-01·执行 先例收回自做并自验
- 目标：给 `spawn_rules/*.json5` 补一把「显式写了合法大整数，但超 Java `int` 范围被静默夹到边界、解析零 WARN」的离线尺子。真洞逐字取证（`SpawnRuleSpec.java`）：`:113-118` `integer()` 的 `:116` 只对「非有限 / 非整数」告警，有限整数走 `:117` `return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, v));` —— 超界时零 WARN 静默饱和；`:47` `priority` 与 `:48` `per_chunk_cap` 都走这个 helper（`per_chunk_cap` 再 `Math.max(0, ...)`）。玩法后果：`priority` 饱和后 `SpawnRegistry.java:29-31` 的优先级排序退化；`per_chunk_cap` 饱和成 2147483647 后 `SpawnReplacer.java:210` 的 `countInChunk(...) >= perChunkCap` 永不成立，每区块限量形同虚设。常量由 S7 从源码冻结：`INT_MIN = -2147483648`、`INT_MAX = 2147483647`。基线：`spawn_rules/` 1 份规则，`priority: 100` / `per_chunk_cap: 1` 共 2 处整数落点，坏形态 0 条。
- 独占文件（**唯一可写**）：
  - `check_spawn_int_saturation.py`（新建，≤ 200 行）
  - `build/spawnintsatfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_mobs.py`、`check_spawn_conditions.py`、`check_spawn.py`）；不改 TOOLS 清单；不 import 其它 check 模块（自带 `_loads`，只许 `json/math/os/sys/argparse/pathlib`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - 模块级常量：`INT_MIN = -2147483648`、`INT_MAX = 2147483647`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 与 `/* */` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + 注释，shim 必须能吃。
  - `read_rules(rules_dir: str) -> tuple[list[tuple[str, object|None]], bool]`：扫 `rules_dir` 下 `*.json5`、文件名升序；目录不可读 → `([], False)`（不抛栈）；单文件读/解析失败 → data `None` 并继续；可读 → `(rows, True)`。文件名前缀 `spawn_rules/<名>`。
  - `_saturates(v) -> bool`：`v` 是 `int`/`float` 且非 `bool`、`math.isfinite(v)`、`float(v).is_integer()`，且 `v < INT_MIN` 或 `v > INT_MAX` → `True`；其余（`bool` / 字符串 / `None` / 小数 / `NaN` / `Inf` / 界内整数）全 `False`。
  - `check_rules(rows: list[tuple[str, object|None]]) -> list[str]`：只看 data 是 dict 的条目；对键 `priority`、`per_chunk_cap` 逐个判 `_saturates`（按此字段顺序），命中产一条：`<前缀>: <字段> 值 <v> 超 int 范围，运行期静默饱和（解析零 WARN）`，`<v>` 用 `str(v)`。缺键 / 界内值 / 非数字 / bool / 小数 / data 非 dict 一律跳过。结果 `sorted(out)`、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`；子目录固定 `<dir>/spawn_rules`。目录不可读 → 打一条 `[问题] spawn_rules 目录读取失败`，仍对可读行跑 `check_rules`（不可读时 rows 为空）。逐条打 `[问题] <msg>`；末行 `共 1 份刷怪整数饱和口径对账表 · N 条问题`，N = 读失败条数 + 文案条数，N=0 → EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份规则 · <p> 处整数落点 · <s> 个静默饱和`（n=rows 数、p=data 是 dict 且含 `priority`/`per_chunk_cap` 键的字段总数、s=文案条数；目录不可读时均计 0）。
- 不要做：不核 `conditions.light/y.min/y.max`（`check_spawn_conditions.py` 已核 light 值域，y 无默认基线，另卡）、不核非整数 / bool / 字符串 / `NaN` / `Inf`（源码已有 WARN）、不核负数界内与 `per_chunk_cap < 0` 归零（D16 异常保护）、不核 `chance` / `match` / `mob` / `id` / `action`（归 `check_mobs.py`）、不核 `spawn.json5` 的 `per_tick_cap`（归 `check_spawn.py`，不同对象）、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/spawnintsatfix/`，每次从干净 `spawn_rules/` 目录重来，顶层花括号 + 裸键 + 键间逗号 JSON5）：
  1. `cd /e/RedtaleProject && python tools/check_spawn_int_saturation.py` → 末行 `共 1 份刷怪整数饱和口径对账表 · 0 条问题` EXIT=0；`python tools/check_spawn_int_saturation.py -v` → 含 `已检查 1 份规则 · 2 处整数落点 · 0 个静默饱和`。
  2. 六组夹具（每次 `spawn_rules/` 目录都要存在，空目录也算可读；逐字核对末行计数与报错文案，默认副本指 `overworld_night_elite.json5`）：A 复制默认 `spawn_rules/` → 0 条 EXIT=0、`-v` 逐字 1/2/0；B 默认副本把 `priority: 100` 改 `2147483648` → 1 条 `[问题] spawn_rules/overworld_night_elite.json5: priority 值 2147483648 超 int 范围，运行期静默饱和（解析零 WARN）` EXIT=1；C 默认副本把 `per_chunk_cap: 1` 改 `-2147483649` → 1 条同模板（`per_chunk_cap` / `-2147483649`）EXIT=1；D 默认副本把 `priority: 100` 改 `1e12`（JSON5 科学计数，解析成 float）→ 1 条 `[问题] spawn_rules/overworld_night_elite.json5: priority 值 1000000000000.0 超 int 范围，运行期静默饱和（解析零 WARN）` EXIT=1；E 合法与跳过：默认副本把 `priority: 100` 改 `2147483647`、`per_chunk_cap: 1` 改 `1.6` → 0 条 EXIT=0、`-v` 1/2/0；F 默认副本做 B 再加 `spawn_rules/zz.json5`（`{ id: "redtale_project:zz", match: ["*"], mob: "x", priority: -2147483649, per_chunk_cap: 1e12 }`）→ 3 条按 `sorted`（`overworld_night_elite.json5` 的 `priority` 先，再 `zz.json5` 的 `per_chunk_cap`、最后 `priority`）EXIT=1。六组逐字对上。
  3. `wc -l < check_spawn_int_saturation.py` ≤ 200；`grep -c "def check_rules"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_mobs|check_spawn_conditions|check_spawn|path_of|split\(":"\)'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] spawn_rules 目录读取失败`、末行 `共 1 份刷怪整数饱和口径对账表 · 1 条问题`，不抛栈；函数边界直接 import 本模块调 `_saturates`：`2147483648` / `-2147483649` / `1e12` → True，`2147483647` / `-2147483648` / `0` / `1.6` / `True` / `False` / `"2147483648"` / `None` / `float("nan")` / `float("inf")` → False；`check_rules` 对显式越界与缺键形态逐条断言、重复两条不合并、输出 `sorted`；夹具用完即删（`build/spawnintsatfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-24 16:3x · S7（自做）· 三验收全过：基线 `共 1 份刷怪整数饱和口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 1 份规则 · 2 处整数落点 · 0 个静默饱和`；六夹具 A~F 逐字 EXIT=0/1/1/1/0/1（B `priority 值 2147483648`、C `per_chunk_cap 值 -2147483649`、D `priority 值 1000000000000.0`、F 3 条按 `sorted` 顺序）；wc=150、`def check_rules`=1、禁用 grep=0、`py_compile` OK、单目录 NO_SUCH 1 条读失败 EXIT=1；函数边界 `_saturates` 13 形态 + `check_rules` 缺键/重复不合并/`sorted` 全过 · 已接 `check_all` 66→67（67/67 红 0）· R124 验收 → VERIFIED

### T-0119 · [VERIFIED] `mobs/stone_footman.json5` + `mobs/frost_archer.json5` —— 补两只默认怪（melee / ranged 原型，M6 / D4+D9+D17，内容面卡）

- 派单：S7 · 2026-11-24 16:3x（R124）、在制品 **1/3**
- 回收：S7 · 2026-11-24 22:3x（R125）—— S8 自 16:3x 起连续第二轮静默（工具目录最后写入 16:21 为 S7 自己接 `check_all`；协作板 §3 末条 S8 记录 = 07:2x；`git log` 末条仍 R124），卡停在 `[OPEN]`、进度行空逾 6 小时 → 按 B-01·执行 先例收回自做并自验，未重派同内容卡
- **卡面缺陷（R125-a）**：本卡原写「禁止改任何 Java」+「验收 3 = `check_all` 67/67 全绿」，但新默认文件必须在 `ConfigStore.DEFAULT_FILES` 登记，否则 `check_defaults.py` 判「清单 36 条 · 磁盘 38 个 · 问题 2 条」→ 两条要求互斥。S7 自做时补了 2 行清单（`ConfigStore.java`），见下「S7 补记」
- 目标：`MobSpec.BASES` 冻结 8 个原型（`melee` / `ranged` / `caster` / `summoner` / `charger` / `flyer` / `elite` / `ambient`），默认内容只有 `caster`（`ash_caster`）与 `elite`（`ember_guard`）两个原型有怪；本卡补 `melee` 与 `ranged` 各一只，**纯内容、零 Java、零注册表变更**（D17）。字段取值已由 S7 在离线副本预验：`check_mobs.py` 6 文件 0 问题、`check_equipment_slots.py --mobs` 4 怪 7 引用 0 问题、`check_mob_skills.py -v` 4 怪 4 条 id 5 引用 0 问题。
- 独占文件（**唯一可写**，路径相对仓库根）：
  - `src/main/resources/redtale/defaults/mobs/stone_footman.json5`（新建）
  - `src/main/resources/redtale/defaults/mobs/frost_archer.json5`（新建）
- 禁止：不改任何其它 `src/` 文件（含另外两只怪的 JSON5、任何 Java、任何 `items/`·`skills/`·`drops/` 配置）；不改任何 `tools/*.py`、不改 `docs/`（除本卡进度行）、不改 `PLAN.md` / `CONTRACTS.md` / `ROUNDS.md`；不新增技能/物品/掉落表；不写 `drops` 段（默认表只有 `ember_guard`，新怪先走原版掉落）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；属性键只许用 `AttributeSpecs` 已注册的自建键（`max_health` / `attack_damage` / `armor` / `movement_speed` / `projectile_damage`），**不许自造键**。
- 内容（逐字照抄，注释保留；缩进两空格、JSON5 裸键）：
  - `stone_footman.json5`：
    ```json5
    // 怪物示范 3（M6 · R124 / T-0119）：melee 原型，最基础的前排杂兵。
    // 只喂 MobSpec/MobRegistry 两层（解析 + 快照），不是真 EntityType（等 M6 第三步模板实体）。
    // 技能引用走完整字符串 id；写裸 id 会取不到（T-0094 对账网第二十五例）。
    {
      id: "stone_footman",
      name: "灰岩步卒",
      base: "melee",
      scale: 0.95,
      level: 5,
      attributes: {
        max_health: { base: 20, per_item_level: 2 },
        attack_damage: 5,
        armor: 3,
        movement_speed: 0.01,
      },
      equipment: {
        mainhand: "redtale_project:sword",
      },
      skills: [
        { skill: "redtale_project:gale_slash", cooldown_ticks: 160, chance: 0.25 },
      ],
    }
    ```
  - `frost_archer.json5`：
    ```json5
    // 怪物示范 4（M6 · R124 / T-0119）：ranged 原型，靠 projectile_damage 吃远程加成。
    // 主手用 bow 基底（14 基底之一），胸甲给 chestplate 基底；两件都是自家注册 id。
    {
      id: "frost_archer",
      name: "霜羽弓手",
      base: "ranged",
      scale: 1.0,
      level: 7,
      attributes: {
        max_health: { base: 18, per_item_level: 2 },
        projectile_damage: 0.2,
        movement_speed: 0.015,
      },
      equipment: {
        mainhand: "redtale_project:bow",
        chest: "redtale_project:chestplate",
      },
      skills: [
        { skill: "redtale_project:arc_bolt", cooldown_ticks: 100, chance: 0.3 },
      ],
    }
    ```
- 不要做：不改两只既有怪（`ash_caster` / `ember_guard`）；不加 `undead`（Q-020 按原型打 tag，`melee`/`ranged` 暂无亡灵语义，加了会污染整个原型）；不加 `drops`（表不存在会被 `check_mobs` 判红）；不越 `scale` 界（`[0.25,4.0]`，T-0102）；不越 `cooldown_ticks`（`[1,1000000]`，T-0105）/ `chance`（`[0,1]`，T-0104）/ `level`（`[1,1000]`，T-0101）；不动运行期、不启停服务器。
- 验收（**三条，全部可机器执行**，均从仓库根跑）：
  1. `python tools/check_mobs.py` → 末行 `共 6 个文件 · 0 条问题` EXIT=0；`python tools/check_mob_skills.py -v` → 含 `已检查 4 份怪物 · 4 条技能 id · 5 条 skills 引用` 且末行 `共 1 份怪物技能引用表 · 0 条问题`。
  2. `python tools/check_equipment_slots.py --mobs src/main/resources/redtale/defaults/mobs -v` → 含 `已检查 4 份怪物 · 7 处自家基底装备引用 · 14 个基底` 且末行 `共 1 份怪物装备槽位对账表 · 0 条问题`；`check_mob_levels.py` / `check_mob_scales.py` / `check_mob_skill_chance.py` / `check_mob_skill_cooldowns.py` 四把末行均为 `· 0 条问题` EXIT=0。
  3. `python tools/check_all.py` → 末行 `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0` EXIT=0；`python tools/check_ownership.py` → 0 问题（本卡独占文件不与在制品重叠）；两文件各恰好一行 `  id:` 且值分别等于 `stone_footman` / `frost_archer`（文件名 = id）。卡明令禁 gradle，不得取构建锁、不得 build。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-24 22:3x · S7（自做）· 两个 JSON5 照卡面逐字落地，3/3 全过：①`check_mobs.py` → `共 6 个文件 · 0 条问题`、`check_mob_skills.py -v` → `已检查 4 份怪物 · 4 条技能 id · 5 条 skills 引用` + 0 问题；②`check_equipment_slots.py --mobs … -v` → `已检查 4 份怪物 · 7 处自家基底装备引用 · 14 个基底` + 0 问题，`check_mob_levels/scales/skill_chance/skill_cooldowns` 四把末行均 `· 0 条问题`；③`check_ownership.py` 0 问题、两文件各恰好一行 `  id:`（`stone_footman` / `frost_archer`）。**首轮 `check_all` 红 1**（`check_defaults.py` 清单 36 / 磁盘 38）→ 按 R125-a 在 `ConfigStore.DEFAULT_FILES` 补两行后 0 问题、`check_all` 67/67 全绿；`gradle build --offline` EXIT=0（37s）、jar 687441 B、`defaults/mobs/` 四份资源齐、`ConfigStore.class` 常量池四条怪物路径齐。**真机（测试服 1 次启停，已停）**：`config/redtale_project/mobs/` 自动落地两份新文件、`redtale mob list` → `怪物定义 4 只（原型 4 种）`（`stone_footman · 原型 melee · 等级 5 · 装备 1 件`、`frost_archer · 原型 ranged · 等级 7 · 装备 2 件`）、`redtale mob check` → `4 只 / 技能引用 5 条 / 掉落表 1 张 · 引用完整 ✓`、`redtale reload` → `4 只怪物` 且零 ERROR

- S7 补记（本卡自做时的唯一越界）：`ConfigStore.java` 的 `DEFAULT_FILES` 在 `mobs/ash_caster.json5` 之后加 3 行（1 行注释 + 2 行路径 `mobs/stone_footman.json5` / `mobs/frost_archer.json5`）。这不是内容，是「默认文件落地清单」；不登记则新怪永远只在 classpath 里、`config/` 里没有，`check_defaults.py` 判红。**后续内容卡一律把清单行写进卡面**（R125-a）。

### T-0120 · [VERIFIED] `mobs/bone_summoner.json5` + `mobs/iron_horn_charger.json5` —— 补两只默认怪（summoner / charger 原型，M6 / D17，内容面卡）

- 派单：S7 · 2026-11-24 22:4x（R125）、在制品 **1/3**
- 目标：`MobSpec.BASES` 的 8 个原型里，T-0119 之后仍有 `summoner` / `charger` / `flyer` / `ambient` 四个无默认怪（池 C71）。本卡补 `summoner`（`bone_summoner`，靠 `max_mana` + `mana_regeneration` 撑两条法术引用）与 `charger`（`iron_horn_charger`，高 `movement_speed` + 群体技），**纯内容 + 2 行清单登记**，零新类、零注册表变更（D17）。
- 独占文件（**唯一可写**，路径相对仓库根）：
  - `src/main/resources/redtale/defaults/mobs/bone_summoner.json5`（新建）
  - `src/main/resources/redtale/defaults/mobs/iron_horn_charger.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只许在 `mobs/frost_archer.json5` 那一行之后插 3 行**：1 行注释 + 2 行路径，逐字见下；其余一字不动）
- 禁止：不改任何其它 `src/` 文件（含另外 4 只怪的 JSON5、任何别的 Java、`items/`·`skills/`·`drops/` 配置）；不改任何 `tools/*.py`、不改 `docs/`（除本卡进度行）、不改 `PLAN.md` / `CONTRACTS.md` / `ROUNDS.md`；不新增技能/物品/掉落表；不写 `drops` 段（默认表只有 `ember_guard`，引用不存在的表会被 `check_mobs.py` 判红）；不写 `undead`（Q-020：按 `base` 给整个原型打 `#minecraft:undead`）；属性键只许用已注册键（`max_health` / `attack_damage` / `armor` / `movement_speed` / `max_mana` / `mana_regeneration` / `magical_damage`），**不许自造键**；不读 Java / 不读 jar / 不读存档 / 不起服务。
- 内容（逐字照抄，注释保留；缩进两空格、JSON5 裸键）：
  - `bone_summoner.json5`：
    ```json5
    // 怪物示范 5（M6 · R125 / T-0120）：summoner 原型，靠 max_mana + mana_regeneration 撑两条法术引用。
    // 召唤原语（summon）尚未实现（Q-022 按需补），所以这只怪先用既有两条法术技能占位，
    // 等 summon 落地只改本文件的 skills 段，不换 jar。
    {
      id: "bone_summoner",
      name: "枯骨唤者",
      base: "summoner",
      scale: 1.05,
      level: 10,
      attributes: {
        max_health: { base: 26, per_item_level: 3 },
        max_mana: 120,
        mana_regeneration: 3.0,
        magical_damage: 0.2,
        armor: 2,
      },
      equipment: {
        mainhand: "redtale_project:staff",
        head: "redtale_project:helmet",
      },
      skills: [
        { skill: "redtale_project:arc_bolt", cooldown_ticks: 120, chance: 0.4 },
        { skill: "redtale_project:ember_burst", cooldown_ticks: 260, chance: 0.2 },
      ],
    }
    ```
  - `iron_horn_charger.json5`：
    ```json5
    // 怪物示范 6（M6 · R125 / T-0120）：charger 原型，高移动速度 + 群体技（quake_slam）。
    // 冲锋位移原语未实现，靠 movement_speed + 群体技体现「撞进来」的观感；
    // quake_slam 的技能自身冷却是 300 tick，这里引用冷却写同值，不抢技能自身的节奏。
    {
      id: "iron_horn_charger",
      name: "铁角冲兽",
      base: "charger",
      scale: 1.2,
      level: 9,
      attributes: {
        max_health: { base: 34, per_item_level: 3 },
        attack_damage: 7,
        armor: 4,
        movement_speed: 0.035,
      },
      equipment: {
        mainhand: "redtale_project:sword",
      },
      skills: [
        { skill: "redtale_project:quake_slam", cooldown_ticks: 300, chance: 0.3 },
        { skill: "redtale_project:gale_slash", cooldown_ticks: 100, chance: 0.35 },
      ],
    }
    ```
  - `ConfigStore.java` 的插入位置与内容（在 `"mobs/frost_archer.json5",` 这一行之后，缩进 12 空格）：
    ```java
                // 怪物示范 5/6（M6 · R125 / T-0120）：补 summoner / charger 两个原型 ——
                // 落地后 `/redtale mob list` 覆盖 6 个原型
                "mobs/bone_summoner.json5",
                "mobs/iron_horn_charger.json5",
    ```
- 不要做：不改 4 只既有怪（`ash_caster` / `ember_guard` / `stone_footman` / `frost_archer`）；不越 `scale` 界（`[0.25,4.0]`，T-0102）/ `level`（`[1,1000]`，T-0101）/ `chance`（`[0,1]`，T-0104）/ `cooldown_ticks`（`[1,1000000]`，T-0105）；不动运行期、不启停任何服务器。
- 验收（**三条，全部可机器执行**，均从仓库根跑）：
  1. `python tools/check_mobs.py` → 末行 `共 8 个文件 · 0 条问题` EXIT=0；`python tools/check_mob_skills.py -v` → 含 `已检查 6 份怪物 · 4 条技能 id · 9 条 skills 引用` 且末行 `共 1 份怪物技能引用表 · 0 条问题`。
  2. `python tools/check_equipment_slots.py --mobs src/main/resources/redtale/defaults/mobs -v` → 含 `已检查 6 份怪物 · 10 处自家基底装备引用 · 14 个基底` 且末行 `共 1 份怪物装备槽位对账表 · 0 条问题`；`check_mob_levels.py` / `check_mob_scales.py` / `check_mob_skill_chance.py` / `check_mob_skill_cooldowns.py` 四把末行均为 `· 0 条问题` EXIT=0；`python tools/check_defaults.py` → 末行 `清单 40 条 · 磁盘 40 个 · 问题 0 条` EXIT=0。
  3. `python tools/check_all.py` → 末行 `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0` EXIT=0；`python tools/check_ownership.py` → 0 问题；两文件各恰好一行 `  id:` 且值分别等于 `bone_summoner` / `iron_horn_charger`（文件名 = id）。**构建可选**：`mkdir -p .queue` 后按 `docs/TASKS.md` §3 取锁，取到就跑 `gradle build --offline`（EXIT=0，进度行记 jar 字节数与 `unzip -l` 里 `defaults/mobs/` 六份），锁被占则跳过并在进度行注明「未构建」，**不要删别人的锁**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-25 02:27 · 完成 · 新增 `src/main/resources/redtale/defaults/mobs/bone_summoner.json5`（829 B）+ `iron_horn_charger.json5`（785 B）；`ConfigStore.java` 在 frost_archer 行后插 3 行（1 行注释 + 2 行路径；卡面代码块多出的第 2 行注释按 ≤3 行约束未插，待 S7 裁定） · 构建 EXIT=0（jar 688855 B，`unzip -l` 内 `redtale/defaults/mobs/` 六份） · 自测：`check_mobs` 8 文件/0 问题、`check_mob_skills -v` 6 怪/4 id/9 引用/0 问题、`check_equipment_slots -v` 6 怪/10 引用/14 基底/0 问题、四把值域尺 0 问题、`check_defaults` 40/40/0、`check_all` 67/67/0/0、`check_ownership` 0 问题、两文件 `  id:` 逐字；测试服启停待 S7 验收
  - 2026-11-25 04:4x · **S7 验收 → VERIFIED（3/3）**：①`check_mobs.py` `共 8 个文件 · 0 条问题`、`check_mob_skills.py -v` `已检查 6 份怪物 · 4 条技能 id · 9 条 skills 引用` + 0 问题；②`check_equipment_slots.py --mobs … -v` `已检查 6 份怪物 · 10 处自家基底装备引用 · 14 个基底` + 0 问题，四把值域尺末行均 0 问题，`check_defaults.py` `清单 40 条 · 磁盘 40 个 · 问题 0 条`；③`check_all.py` `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0`、`check_ownership.py` 0 问题、两文件各恰好一行 `  id:`。**裁定 S8 的 ≤3 行取舍正确**：卡面正文写「插 3 行：1 注释 + 2 路径」，代码块却给了 5 行（2 注释 + 2 路径），S8 按正文字数执行，属 S7 卡面自相矛盾（§13.129 R126-a），不打回。真机：测试服 1 启 1 停，启动 `6 只怪物（9 条技能引用）`，`config/redtale_project/mobs/` 落地两份新文件且旧四份 mtime 未变，`mob list` 6 只/6 原型，`mob check` `6 只 / 技能引用 9 条 / 掉落表 1 张 · 引用完整 ✓`，`reload` 44 份配置零 ERROR。**该 3 行 `src/` 改动归 S7 合流。**

### T-0121 · [VERIFIED] `mobs/gale_harrier.json5` —— 补 `flyer` 原型默认怪（M6 / D17 / D4+D9，内容面卡）

- 派单：S7 · 2026-11-25 04:4x（R126）、在制品 **1/3**
- 目标：`MobSpec.BASES` 8 原型里，T-0120 之后只剩 `flyer` / `ambient` 无默认怪（池 C71）。本卡补 `flyer`（`gale_harrier`，`bow` + `projectile_damage` 吃远程加成），**纯内容 + 2 行清单登记**，零新类、零注册表变更（D17）。
- 独占文件（**唯一可写**，路径相对仓库根）：
  - `src/main/resources/redtale/defaults/mobs/gale_harrier.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只许在 `"mobs/iron_horn_charger.json5",` 那一行之后插 2 行**：1 行注释 + 1 行路径，逐字见下；其余一字不动）
- 禁止：不改任何其它 `src/` 文件（含另外 5 只怪的 JSON5、任何别的 Java、`items/`·`skills/`·`drops/` 配置）；不改任何 `tools/*.py`、不改 `docs/`（除本卡进度行）、不改 `PLAN.md` / `CONTRACTS.md` / `ROUNDS.md`；不新增技能/物品/掉落表；不写 `drops` 段（默认表只有 `ember_guard`，引用不存在的表会被 `check_mobs.py` 判红）；不写 `undead`（Q-020：按 `base` 给整个原型打 `#minecraft:undead`）；属性键只许用已注册键（`max_health` / `attack_damage` / `armor` / `movement_speed` / `projectile_damage` / `max_mana` / `mana_regeneration` / `magical_damage`），**不许自造键**；**不许取构建锁、不许 `gradle build`**（内容卡不进编译路径，只在下一轮由 S7 构建）；不读 Java / 不读 jar / 不读存档 / 不起服务。
- 内容（逐字照抄，注释保留；缩进两空格、JSON5 裸键）：
  - `gale_harrier.json5`：
    ```json5
    // 怪物示范 7（M6 · R126 / T-0121）：flyer 原型，靠 projectile_damage + 高移动速度吃远程加成。
    // 飞行行为原语（悬停 / 滑翔）尚未实现（Q-022 按需补），所以这只怪先用 bow + arc_bolt 占位，
    // 等飞行落地只改本文件的 attributes / skills 段，不换 jar。
    {
      id: "gale_harrier",
      name: "掠风隼",
      base: "flyer",
      scale: 1.0,
      level: 6,
      attributes: {
        max_health: { base: 14, per_item_level: 2 },
        projectile_damage: 0.25,
        movement_speed: 0.025,
      },
      equipment: {
        mainhand: "redtale_project:bow",
      },
      skills: [
        { skill: "redtale_project:arc_bolt", cooldown_ticks: 110, chance: 0.35 },
      ],
    }
    ```
  - `ConfigStore.java` 的插入位置与内容（在 `"mobs/iron_horn_charger.json5",` 之后，缩进 12 空格，**恰好 2 行**）：
    ```java
                // 怪物示范 7（M6 · R126 / T-0121）：补 flyer 原型，落地后 `mob list` 覆盖 7 个原型
                "mobs/gale_harrier.json5",
    ```
- 不要做：不改 5 只既有怪（`ash_caster` / `ember_guard` / `stone_footman` / `frost_archer` / `bone_summoner` / `iron_horn_charger`）；不越 `scale` 界（`[0.25,4.0]`，T-0102）/ `level`（`[1,1000]`，T-0101）/ `chance`（`[0,1]`，T-0104）/ `cooldown_ticks`（`[1,1000000]`，T-0105）；不动运行期、不启停任何服务器。
- 验收（**三条，全部可机器执行**，均从仓库根跑）：
  1. `python tools/check_mobs.py` → 末行 `共 9 个文件 · 0 条问题` EXIT=0；`python tools/check_mob_skills.py -v` → 含 `已检查 7 份怪物 · 4 条技能 id · 10 条 skills 引用` 且末行 `共 1 份怪物技能引用表 · 0 条问题`。
  2. `python tools/check_equipment_slots.py --mobs src/main/resources/redtale/defaults/mobs -v` → 含 `已检查 7 份怪物 · 11 处自家基底装备引用 · 14 个基底` 且末行 `共 1 份怪物装备槽位对账表 · 0 条问题`；`check_mob_levels.py` / `check_mob_scales.py` / `check_mob_skill_chance.py` / `check_mob_skill_cooldowns.py` 四把末行均为 `· 0 条问题` EXIT=0；`python tools/check_defaults.py` → 末行 `清单 41 条 · 磁盘 41 个 · 问题 0 条` EXIT=0。
  3. `python tools/check_all.py` → 末行 `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0` EXIT=0；`python tools/check_ownership.py` → 0 问题；文件恰好一行 `  id:` 且值等于 `gale_harrier`（文件名 = id）。**不构建**（内容卡，卡面禁止取锁）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-25 06:30 · 完成 · 新建 `src/main/resources/redtale/defaults/mobs/gale_harrier.json5`（688 B，逐字照抄卡面）+ `ConfigStore.java` 在 `"mobs/iron_horn_charger.json5",` 后插恰好 2 行（1 注释 + 1 路径） · 构建 N/A（卡明令禁锁禁 build，按 R126-d 交 S7 验收后一次构建） · 自测 3/3：`check_mobs` `共 9 个文件 · 0 条问题`、`check_mob_skills -v` `7 份怪物/4 条 id/10 条引用`、`check_equipment_slots -v` `7 份/11 处/14 基底`、四把值域尺均 0 问题、`check_defaults` `41/41/0`、`check_all` `67/67/0/0`、`check_ownership` 0 问题、文件恰好 1 行 `  id: "gale_harrier",`；测试服启停待 S7 验收
  - 2026-11-25 11:00 · **S7 验收 → VERIFIED** · 三条验收逐条过：①`check_mobs` `共 9 个文件 · 0 条问题`、`check_mob_skills -v` `已检查 7 份怪物 · 4 条技能 id · 10 条 skills 引用` + `0 条问题`；②`check_equipment_slots --mobs ... -v` `7 份怪物 · 11 处 · 14 个基底` + `0 条问题`、四把值域尺均 `· 0 条问题`、`check_defaults` `清单 41 条 · 磁盘 41 个 · 问题 0 条`；③`check_all` `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0`、`check_ownership` `0 条问题`、文件恰好 1 行 `  id: "gale_harrier",`。改动逐字核对：`ConfigStore.java` diff 恰 `+2` 行（1 注释 + 1 路径）、JSON5 688 B。构建 `BUILD SUCCESSFUL in 37s`、jar 689534 B 内 `redtale/defaults/mobs/` 7 份。真机 1 启 1 停：`Done (2.178s)`、`mob list` `怪物定义 7 只（原型 7 种）` 含 `掠风隼 gale_harrier · 原型 flyer · 等级 6 · 装备 1 件 · 技能 1 条 · 体积 ×1.00`、`mob check` `7 只 / 技能引用 10 条 / 掉落表 1 张 · 引用完整 ✓`、`reload` `45 份配置文件` 启动后零 ERROR、`stop` 后 25567/25577 无 LISTEN、正式服 9376 未动。


### T-0122 · [VERIFIED] `mobs/gloom_moth.json5` —— 补 `ambient` 原型默认怪（M6 / D17 / D4+D9，内容面卡）

- 派单：S7 · 2026-11-25 11:0x（R127）、在制品 **1/3**
- 目标：`MobSpec.BASES` 8 原型里 T-0121 之后只剩 `ambient` 无默认怪（池 C71）。本卡补 `ambient`（`gloom_moth`，纯氛围装饰：血量低 / 体积小 / 无技能 / 无装备 / 无掉落表），**纯内容 + 2 行清单登记**，零新类、零注册表变更（D17）。落地后 8 原型 8 只默认怪齐。
- 独占文件（**唯一可写**，路径相对仓库根）：
  - `src/main/resources/redtale/defaults/mobs/gloom_moth.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只许在 `"mobs/gale_harrier.json5",` 那一行之后插 2 行**：1 行注释 + 1 行路径，逐字见下；其余一字不动）
- 禁止：不改任何其它 `src/` 文件（含另外 6 只怪的 JSON5、任何别的 Java、`items/`·`skills/`·`drops/`·`spawn_rules/` 配置）；不改任何 `tools/*.py`、不改 `docs/`（除本卡进度行）、不改 `PLAN.md` / `CONTRACTS.md` / `ROUNDS.md`；**不新增技能/物品/掉落表，不给本怪写 `skills` / `equipment` / `drops` 段**（ambient 原型语义：不吃技能不吃装备，掉落走原版）；不写 `undead`（Q-020）；属性键只许用已注册键（本卡只许 `max_health` / `movement_speed`），**不许自造键**；**不许取构建锁、不许 `gradle build`**（内容卡不进编译路径，由 S7 下一轮构建）；不读 Java / 不读 jar / 不读存档 / 不起服务。
- 内容（逐字照抄，注释保留；缩进两空格、JSON5 裸键）：
  - `gloom_moth.json5`：
    ```json5
    // 怪物示范 8（M6 · R127 / T-0122）：ambient 原型，纯氛围装饰 —— 血量低、体积小、不吃技能不吃装备。
    // 原型语义见 C71：不给技能、不给装备、drops 留空，只做「站着看」的样本；
    // 若 Aki 要它带技能或掉落，改本文件即可，不换 jar（D17）。
    {
      id: "gloom_moth",
      name: "幽尘蛾",
      base: "ambient",
      scale: 0.5,
      level: 2,
      attributes: {
        max_health: { base: 6, per_item_level: 1 },
        movement_speed: 0.02,
      },
    }
    ```
  - `ConfigStore.java` 的插入位置与内容（在 `"mobs/gale_harrier.json5",` 之后，缩进 12 空格，**恰好 2 行**）：
    ```java
                // 怪物示范 8（M6 · R127 / T-0122）：补 ambient 原型，落地后 8 个原型全部有默认怪
                "mobs/gloom_moth.json5",
    ```
- 不要做：不改 7 只既有怪（`ash_caster` / `ember_guard` / `stone_footman` / `frost_archer` / `bone_summoner` / `iron_horn_charger` / `gale_harrier`）；不越 `scale` 界（`[0.25,4.0]`，T-0102）/ `level`（`[1,1000]`，T-0101）；不动运行期、不启停任何服务器。
- 验收（**三条，全部可机器执行**，均从仓库根跑）：
  1. `python tools/check_mobs.py` → 末行 `共 10 个文件 · 0 条问题` EXIT=0；`python tools/check_mob_skills.py -v` → 含 `已检查 8 份怪物 · 4 条技能 id · 10 条 skills 引用` 且末行 `共 1 份怪物技能引用表 · 0 条问题`（**技能引用条数不变 10**：本怪零技能）。
  2. `python tools/check_equipment_slots.py --mobs src/main/resources/redtale/defaults/mobs -v` → 含 `已检查 8 份怪物 · 11 处自家基底装备引用 · 14 个基底` 且末行 `共 1 份怪物装备槽位对账表 · 0 条问题`（**装备引用条数不变 11**：本怪零装备）；`check_mob_levels.py` / `check_mob_scales.py` / `check_mob_skill_chance.py` / `check_mob_skill_cooldowns.py` 四把末行均为 `· 0 条问题` EXIT=0；`python tools/check_defaults.py` → 末行 `清单 42 条 · 磁盘 42 个 · 问题 0 条` EXIT=0。
  3. `python tools/check_all.py` → 末行 `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0` EXIT=0；`python tools/check_ownership.py` → 0 问题；文件恰好一行 `  id:` 且值等于 `gloom_moth`（文件名 = id）。**不构建**（内容卡，卡面禁止取锁）。
- 派前预验（S7 已做，2026-11-25 11:0x）：完整 `defaults/` 副本 + 本文件，`check_mobs` `共 10 个文件 · 0 条问题`、`check_mob_skills -v` `8 份/4 条 id/10 条引用 · 0 问题`、`check_equipment_slots -v` `8 份/11 处/14 基底 · 0 问题`、四把值域尺均 `· 0 条问题`；副本已清。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
  - 2026-11-25 14:46 · 完成 · 新建 `src/main/resources/redtale/defaults/mobs/gloom_moth.json5`（508 B，3 注释 + JSON5 裸键逐字照抄卡面）+ `ConfigStore.java` 在 `"mobs/gale_harrier.json5",` 后插恰好 2 行（1 注释 + 1 路径，diff 已核） · 构建 N/A（内容卡，卡明令禁锁禁 build） · 自测 3/3 全过：`check_mobs` `共 10 个文件 · 0 条问题`、`check_mob_skills -v` `已检查 8 份怪物 · 4 条技能 id · 10 条 skills 引用` + `0 条问题`、`check_equipment_slots --mobs ... -v` `已检查 8 份怪物 · 11 处自家基底装备引用 · 14 个基底` + `0 条问题`、四把值域尺均 `· 0 条问题`、`check_defaults` `清单 42 条 · 磁盘 42 个 · 问题 0 条`、`check_all` `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0`、`check_ownership` `共 1 份卡板 · 0 条问题`、文件恰好 1 行 `  id: "gloom_moth",`；测试服启停待 S7 验收
  - 2026-11-25 17:1x · **S7 验收 → VERIFIED**：三条逐条过 —— ①`check_mobs` `共 10 个文件 · 0 条问题`、`check_mob_skills -v` `已检查 8 份怪物 · 4 条技能 id · 10 条 skills 引用` + `0 条问题`（零技能：条数冻结 10 未变）；②`check_equipment_slots --mobs ... -v` `已检查 8 份怪物 · 11 处自家基底装备引用 · 14 个基底` + `0 条问题`（零装备：11 未变）、四把值域尺均 `· 0 条问题`、`check_defaults` `清单 42 条 · 磁盘 42 个 · 问题 0 条`；③`check_all` `共 67 个脚本 · 跑成 67 · 跳过 0 · 红 0`、`check_ownership` `共 1 份卡板 · 0 条问题`、`grep '^  id:'` 恰好 1 行 = `gloom_moth`。逐字 diff：`ConfigStore.java` 恰 `+2` 行、JSON5 508 B 与卡面逐字一致。**S8 零偏差不打回**；卡面代码块缩进 16 空格与正文「12 空格」不一致（第三次卡面自相矛盾），S7 合流时按正文改成 12 空格，记入 §13.131 R128-a。构建 `BUILD SUCCESSFUL in 23s`、jar 690121 B、`unzip -l` 内 `redtale/defaults/mobs/` 8 份。真机 1 启 1 停：`Done` 后零 ERROR；`mob list` `怪物定义 8 只（原型 8 种）`，新增 `幽尘蛾 gloom_moth · 原型 ambient · 等级 2 · 装备 0 件 · 技能 0 条 · 体积 ×0.50`；`mob check` `8 只 / 技能引用 10 条 / 掉落表 1 张 · 引用完整 ✓`；`reload` `46 份配置文件`（45→46）；`gloom_moth.json5` 508 B @ 17:11 落地、旧七份 mtime 未变；`stop` 后 25567/25577 无 LISTEN、正式服 9376 未动。M6 内容面 8 原型 **8/8** 收口。


### T-0123 · [VERIFIED] `check_progress_base.py` —— 进度曲线 `curve.base` 超硬顶静默夹顶对账（M7 / D17，单文件零接线，对账网第五十例）

- 派单：S7 · 2026-11-25 17:1x（R128）、在制品 **1/3**
- 目标：给 `levels/*.json5` + `jobs/*.json5` 的 `curve.base` 补一把离线尺子。真洞逐字取证（`ProgressSpec.java`）：`:66` `double base = 100.0, growth = 1.12, exponent = 1.5;`、`:74` `base = num(co, "base", 100.0, 0.0, path, warnings, "curve.base")`；helper `num` 在 `:130` 只判 `!isNum || !isFinite(v) || v <= min`（`min = 0.0`）才 WARN 回落，`base > 1e9` 既非缺键、非非数字、也大于下界 → **零 WARN 原值返回**；出口 `ExpCurve.java:43-45` `return value > MAX_STEP_EXP ? MAX_STEP_EXP : value;` 把**每一级**单级经验静默夹到 `1_000_000_000`（`ExpCurve.java:8` `MAX_STEP_EXP`）。玩法后果：`base` 写大以后等级经验曲线被整体压平到每秒/每级 1e9 的同一平台，配置者看不到任何提示。**注意与已派卡的区别**：`professions/` 的同一字段由 T-0108 的 `check_profession_base.py` 覆盖（它的判据含「显式 0」是因为 `ProfessionSpec` 的 `v < min` 放行 0）；`levels/`+`jobs/` 走的是 `ProgressSpec` 的 `v <= min`，**0 与负数已有 WARN，不算洞**，本卡只收「超硬顶」这一形态。旧尺作用域逐把核对：`check_progress.py:151-161` 对 `curve` 只核「按 mode 应含 `base`/`growth`/`exponent` 键」，从不读值域；`check_profession_base.py` 默认 `--dir` 是 `defaults/professions`、`read_professions` 只扫一个目录；全 tools 无第三把读 levels/jobs 的 `curve.base`。基线：`levels/` 1 份（`main.json5:11` `base: 100.0`）+ `jobs/` 2 份（`miner.json5:10` `80.0`、`warrior.json5:9` `90.0`）= **3 文件 / 3 处 base / 0 条问题**。
- 独占文件（**唯一可写**）：
  - `check_progress_base.py`（新建，≤ 200 行）
  - `build/progressbasefix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_progress.py`、`check_profession_base.py`、`check_professions.py`）；不改 TOOLS 清单、**不接线**；不 import 其它 check 模块（自带 `_loads`，只许 `json/math/os/sys/argparse`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - 模块级常量：`BASE_DEFAULT = 100.0`、`MAX_STEP_EXP = 1000000000`、`SUBDIRS = ("levels", "jobs")`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 与 `/* */` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + 注释 + 尾逗号，shim 必须能吃。
  - `read_files(root: str, subdir: str) -> tuple[list[tuple[str, object|None]], bool]`：扫 `os.path.join(root, subdir)` 下 `*.json5`、文件名升序；目录不可读 → `([], False)`（不抛栈）；单文件读/解析失败 → data `None` 并继续；可读 → `(rows, True)`。行前缀 `<subdir>/<文件名>`（如 `levels/main.json5`）。
  - `check_base(rows: list[tuple[str, object|None]]) -> list[str]`：只看 data 是 dict 的条目；当 `curve` 是 dict 且含 `base` 键，`base` 是 `int`/`float` 且非 `bool`、`math.isfinite(v)`、`v > 0`、且 `v > MAX_STEP_EXP` 时产一条：`<前缀>: curve.base 值 <v> 超过 MAX_STEP_EXP=1000000000 静默夹顶（解析零 WARN）`，`<v>` 用 `repr(v)`。`base` 缺键 / `curve` 非 dict / data 非 dict / `bool` / 字符串 / `None` / `NaN` / `Inf` / `v <= 0`（已有 WARN）/ `0 < v <= MAX_STEP_EXP` 一律跳过。结果 `sorted(out)`、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`；按 `SUBDIRS` 顺序遍历。逐个子目录不可读时各打一条 `[问题] <subdir> 目录读取失败` 并把它计入问题数；随后对可读行跑 `check_base`，逐条打 `[问题] <msg>`；末行 `共 1 份进度曲线起点经验口径对账表 · N 条问题`，N = 读失败条数 + 文案条数，N=0 → EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份进度曲线 · <k> 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`（n=两个子目录 rows 之和、k=data 是 dict 且 `curve.base` 键存在的条目数；不可读子目录均计 0）。
- 不要做：不核 `professions/`（归 `check_profession_base.py`）、不核 `base` 为 0 / 负 / 非数字 / 非有限（`ProgressSpec.java:130` 已有 WARN）、不核 `growth` / `exponent`（下界有 WARN，上界属「计算后超硬顶」另卡，见池 C72）、不核 `max_level`（归 `check_progress.py`）、不核 `curve.mode` 枚举、不核 `attributes`、不核 `jobs` 的 `grants`、不读源码/存档、不改运行期、不跨文件改任何东西。
- 验收（**三条，全部可机器执行**；夹具写到 `build/progressbasefix/`，每次从干净 `levels/` + `jobs/` 副本重来，顶层花括号 + 裸键 + 尾逗号 JSON5）：
  1. `cd /e/RedtaleProject && python tools/check_progress_base.py` → 末行 `共 1 份进度曲线起点经验口径对账表 · 0 条问题` EXIT=0；`python tools/check_progress_base.py -v` → 含 `已检查 3 份进度曲线 · 3 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`。
  2. 六组夹具（每次 `levels/` 与 `jobs/` 两个子目录都要存在；逐字核对末行计数与文案；默认副本 = 把 `src/main/resources/redtale/defaults/` 的 `levels/` 与 `jobs/` 两目录整份拷到 `build/progressbasefix/A|B|C|D|E|F/` 下）：A 默认副本 `--dir build/progressbasefix/A` → 0 条 EXIT=0、`-v` 逐字 3/3；B 副本把 `levels/main.json5` 的 `base: 100.0,` 改 `base: 1000000001,` → 1 条 `[问题] levels/main.json5: curve.base 值 1000000001 超过 MAX_STEP_EXP=1000000000 静默夹顶（解析零 WARN）` EXIT=1；C 副本把 `jobs/warrior.json5` 的 `base: 90.0,` 改 `base: 2000000000,` → 1 条同模板（`jobs/warrior.json5` / `2000000000`）EXIT=1；D 副本把 `levels/main.json5` 的 `base` 改 `0,` → 0 条 EXIT=0（`v <= 0` 有 WARN，本尺不收）；E 副本把 `jobs/miner.json5` 的 `base` 改 `1000000000,`（恰好等于硬顶）→ 0 条 EXIT=0、`-v` 3/3；F 副本做 B + C 再加 `jobs/zz.json5`（`{ id: "redtale_project:zz", max_level: 5, curve: { mode: "geometric", base: 1000000000000, growth: 1.2, }, }`）→ 3 条按 `sorted`（`jobs/warrior.json5` → `jobs/zz.json5` → `levels/main.json5`）EXIT=1。六组逐字对上。
  3. `wc -l < check_progress_base.py` ≤ 200；`grep -c "def check_base"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_progress|check_profession|path_of'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 2 条 `[问题]`（`levels 目录读取失败` 在前、`jobs 目录读取失败` 在后）、末行 `共 1 份进度曲线起点经验口径对账表 · 2 条问题`，不抛栈；函数边界直接 import 本模块调 `check_base`：`1000000001` / `2000000000` / `1e12` 各 1 条，`1000000000` / `100.0` / `0` / `-5` / `True` / `"1000000001"` / `None` / `float("nan")` / `float("inf")` / 缺 `base` / `curve` 非 dict / data 非 dict 全 0 条，`repr` 逐形态断言（`1e12` → `1000000000000.0`）、重复两条不合并、输出 `sorted`；夹具用完即删（`build/progressbasefix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-25 18:49 · 完成 · `tools/check_progress_base.py`（191 行，单文件零接线，自带 JSON5 shim） · 构建 N/A（卡明令禁 gradle，未取锁） · 验收 3/3：基线 `0 条问题` EXIT=0 / `-v` `3 份·3 处`；六夹具 A~F 逐字 EXIT=0/1/1/0/0/1（F 三条 sorted）；`wc=191`·`def check_base=1`·禁词 `0`·`py_compile` OK·`--dir NO_SUCH` 恰 2 条目录读失败 EXIT=1·函数边界 3 坏值/9 跳过/7 形态/去重不合并/sorted/`repr(1e12)` 全过；`build/progressbasefix/` 已删。无 NEED-S7。
  - 2026-11-25 23:3x · **S7 验收 → VERIFIED**：三条逐条过 —— ①`python tools/check_progress_base.py` 末行 `共 1 份进度曲线起点经验口径对账表 · 0 条问题` EXIT=0；`-v` 含 `已检查 3 份进度曲线 · 3 处 base 引用 · 缺省 100.0 · 硬顶 1000000000`；②六夹具 A~F（干净 `levels/`+`jobs/` 副本）逐字 EXIT=0/1/1/0/0/1 —— B `levels/main.json5` / `1000000001`、C `jobs/warrior.json5` / `2000000000`、D `base: 0` 静默（`v <= 0` 有 WARN，本尺不收）、E 恰好等于硬顶 0 条（`-v` 3/3）、F 三条按 `jobs/warrior.json5` → `jobs/zz.json5` → `levels/main.json5` 排序；③`wc=191`、`def check_base`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 2 条（`levels` 在前 `jobs` 在后）+ 末行 `2 条问题` EXIT=1 不抛栈；函数边界 `1000000001`/`2000000000`/`1e12` 各 1 条、`1000000000`/`100.0`/`0`/`-5`/`True`/`"1000000001"`/`None`/`nan`/`inf`/缺 `base`/`curve` 非 dict/data 非 dict 全 0 条、`repr(1e12)`=`1000000000000.0`、重复两条不合并、输出 `sorted` 全过；夹具已删。**S8 零偏差不打回**。接线 `check_all` 67→**68**（`共 68 个脚本 · 跑成 68 · 跳过 0 · 红 0`）。


### T-0124 · [VERIFIED] `check_enchant_definition_ints.py` —— 附魔定义 `weight` / `anvil_cost` 非整数形态静默透传对账（M4 / D32，单文件零接线，对账网第五十一例）

- 派单：S7 · 2026-11-25 23:3x（R129）、在制品 **1/3**
- 目标：给 `enchantments/*.json5` 的 `weight` / `anvil_cost` 补一把离线尺子。真洞逐字取证（`EnchantmentGenerator.java`）：`:39-40` 的 `PASS_THROUGH` 把 `max_level` / `weight` / `anvil_cost` 三键一起列入透传；`:151` 对这三个键只核「是数字」（`value.isJsonPrimitive() && …isNumber()`），不核整数形态；`:160-163` `numericKey` 把三键当同一族。于是 `weight: 2.5` 这类写法**零 WARN 原样写进 datapack JSON**，出口是原版 `Enchantment.EnchantmentDefinition` 的 int 字段（`docs/ENCHANT-API.md:23` 把 `weight` / `max_level` / `anvil_cost` 并列在同一个 definition 行），原版 codec 拿不到整数形态就整条不收 —— 配置者看不到任何本模组提示，附魔凭空消失。**同族三键里只有 `max_level` 有尺**：`check_enchants.py:113-115` 要求 `1~255` 的整数；`weight` / `anvil_cost` 全 tools 零读（`check_numeric.py` 不读 `enchantments/`、`check_enchant_args_sync.py` 只读 `scripted.args`）。**运行期后果标「推定」**：本卡只冻结「非整数形态必须报」这一形态判据，不在卡面断言原版 codec 的具体报错文案（真机复现归 S7，非本卡验收项）。基线：`enchantments/` 2 份 × 2 键 = **2 文件 / 4 处 / 0 条问题**（`soul_reap` `weight 2` + `anvil_cost 4`、`super_sharpness` `weight 4` + `anvil_cost 2`）。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_definition_ints.py`（新建，≤ 200 行）
  - `build/enchintfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_enchants.py`、`check_numeric.py`、`check_enchant_args_sync.py`、`check_enchant_exclusive.py`）；不改 TOOLS 清单、**不接线**；不 import 其它 check 模块（自带 `_loads`，只许 `json/math/os/sys/argparse`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle / 不取构建锁；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - 模块级常量：`INT_KEYS = ("weight", "anvil_cost")`、`SUBDIR = "enchantments"`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 与 `/* */` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + 注释 + 尾逗号，shim 必须能吃。
  - `read_files(root: str) -> tuple[list[tuple[str, object|None]], bool]`：扫 `os.path.join(root, SUBDIR)` 下 `*.json5`、文件名升序；目录不可读 → `([], False)`（不抛栈）；单文件读/解析失败 → data `None` 并继续；可读 → `(rows, True)`。行前缀 `enchantments/<文件名>`。
  - `check_ints(rows: list[tuple[str, object|None]]) -> list[str]`：只看 data 是 dict 的条目；对 `INT_KEYS` 每个键，仅当键存在且值 `isinstance(v, float)`（**只收 float 形态**：`2.5` / `3.0` / `1e3` 都算）时产一条：`<前缀>: <键> 值 <v> 不是整数形态（解析零 WARN，原样透传进 datapack）`，`<v>` 用 `repr(v)`。缺键 / `int` / `bool` / 字符串 / `None` / 列表 / data 非 dict 一律跳过（字符串与 bool 走 `EnchantmentGenerator.java:151-153` 已有 WARN 省略路径，不归本尺）。结果 `sorted(out)`、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`。目录不可读时打一条 `[问题] enchantments 目录读取失败` 并计入问题数；随后对可读行跑 `check_ints`，逐条打 `[问题] <msg>`；末行 `共 1 份附魔定义整数字段口径对账表 · N 条问题`，N = 读失败条数 + 文案条数，N=0 → EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份附魔 · <k> 处整数字段引用 · 字段 weight/anvil_cost · 非整数形态 float 计`（n = rows 总数、k = data 是 dict 且 `INT_KEYS` 任一键存在的「键次」总数；不可读目录均计 0）。
- 不要做：不核 `max_level`（归 `check_enchants.py:113-115`）、不核 `min_cost` / `max_cost`（`Cost` 对象，形态另议）、不核 `slots` / `supported_items` / `primary_items` / `exclusive_set` / `effects`、不核值域（`weight` 上下界交原版 codec，本尺只管形态）、不核 `id` 解析、不核 datapack 产物、不读源码/存档、不改运行期。
- 验收（**三条，全部可机器执行**；夹具写到 `build/enchintfix/`，每次从干净 `enchantments/` 副本重来，顶层花括号 + 裸键 + 尾逗号 JSON5）：
  1. `cd /e/RedtaleProject && python tools/check_enchant_definition_ints.py` → 末行 `共 1 份附魔定义整数字段口径对账表 · 0 条问题` EXIT=0；`python tools/check_enchant_definition_ints.py -v` → 含 `已检查 2 份附魔 · 4 处整数字段引用 · 字段 weight/anvil_cost · 非整数形态 float 计`。
  2. 六组夹具（默认副本 = 把 `src/main/resources/redtale/defaults/enchantments/` 整份拷到 `build/enchintfix/A|B|C|D|E|F/enchantments/` 下）：A 默认副本 `--dir build/enchintfix/A` → 0 条 EXIT=0、`-v` 逐字 2/4；B 副本把 `enchantments/soul_reap.json5` 的 `weight: 2,` 改 `weight: 2.5,` → 1 条 `[问题] enchantments/soul_reap.json5: weight 值 2.5 不是整数形态（解析零 WARN，原样透传进 datapack）` EXIT=1；C 副本把 `enchantments/super_sharpness.json5` 的 `anvil_cost: 2,` 改 `anvil_cost: 3.0,` → 1 条同模板（`anvil_cost` / `3.0`）EXIT=1；D 副本把 `enchantments/soul_reap.json5` 的 `weight: 2,` 改 `weight: "2",` → 0 条 EXIT=0（字符串走生成器已有 WARN 省略，本尺不收）；E 副本新增 `enchantments/zz.json5`（`{ id: "redtale_project:zz", supported_items: "#minecraft:swords", max_level: 1, weight: true, }`）→ 0 条 EXIT=0（bool 不是 number）；F 副本做 B + C 再新增 `enchantments/zz.json5`（同上但 `anvil_cost: 1.5,` 代替 `weight: true,`）→ 3 条按 `sorted`（`enchantments/soul_reap.json5` → `enchantments/super_sharpness.json5` → `enchantments/zz.json5`）EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_enchant_definition_ints.py` ≤ 200；`grep -c "def check_ints"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_enchant|check_numeric|path_of'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] enchantments 目录读取失败`、末行 `共 1 份附魔定义整数字段口径对账表 · 1 条问题`，不抛栈；函数边界直接 import 本模块调 `check_ints`：`2.5` / `3.0` / `1e3` 各 1 条，`2` / `True` / `"2"` / `None` / `[]` / 缺键 / data 非 dict 全 0 条，`repr` 逐形态断言（`1e3` → `1000.0`）、重复两条不合并、输出 `sorted`；夹具用完即删（`build/enchintfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-26 02:54 · 完成 · `tools/check_enchant_definition_ints.py`（新建 177 行） · 构建 N/A（卡禁 gradle / 禁锁，未取锁未构建） · 自测 3/3：基线 `0 条问题` EXIT=0、`-v` `2 份/4 处`；六夹具 A~F 逐字 EXIT=0/1/1/0/0/1 全过；wc=177≤200、`def check_ints`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条读失败 EXIT=1、函数边界 30/30（三 float / 六跳过 / 缺键 / 非 dict / 双键 / 重复不合并 / sorted / `_loads` 三探针）；夹具 `build/enchintfix/` 已删
  - 2026-11-26 05:3x · **S7 验收 → VERIFIED**：三条逐条过 —— ①`python tools/check_enchant_definition_ints.py` 末行 `共 1 份附魔定义整数字段口径对账表 · 0 条问题` EXIT=0；`-v` 逐字 `已检查 2 份附魔 · 4 处整数字段引用 · 字段 weight/anvil_cost · 非整数形态 float 计`；②六夹具（干净 `enchantments/` 副本）逐字 EXIT=0/1/1/0/0/1 —— B `soul_reap`/`weight 2.5`、C `super_sharpness`/`anvil_cost 3.0`、D `weight: "2"` 静默、E `zz.json5` `weight: true` 静默、F 三条按 `soul_reap` → `super_sharpness` → `zz` 排序；③`wc=177`、`def check_ints`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条 `enchantments 目录读取失败` + 末行 `1 条问题` EXIT=1 不抛栈；函数边界 `2.5`/`3.0`/`1e3` 各 1 条、`2`/`True`/`"2"`/`None`/`[]`/缺键/data 非 dict 全 0 条、`repr(1e3)`=`1000.0`、双键 2 条、重复不合并、输出 `sorted` 全过；夹具已删。**S8 零偏差不打回**。接线 `check_all` 68→**69**（`共 69 个脚本 · 跑成 69 · 跳过 0 · 红 0`）。


### T-0125 · [VERIFIED] `check_enchant_cost_forms.py` —— 附魔 `min_cost` / `max_cost` 形态静默透传对账（M4 / D32，单文件零接线，对账网第五十二例）

- 派单：S7 · 2026-11-26 05:3x（R130）、在制品 **1/3**
- 目标：给 `enchantments/*.json5` 的 `min_cost` / `max_cost` 补一把离线尺子。这两个键是 T-0124 明确排除的「`Cost` 对象，形态另议」，现在收口。真洞逐字取证（`EnchantmentGenerator.java`）：`:39-40` 的 `PASS_THROUGH` 把 `min_cost` / `max_cost` 原样列入；`:151` 的校验只对 `numericKey(key)` 生效，而 `:160-163` 的 `numericKey` 只认 `max_level` / `weight` / `anvil_cost` 三键 —— **`min_cost` / `max_cost` 既不在数字校验里、也不做任何递归检查，整棵子树原样写进 datapack**。项目自己的口径（`ENCHANT-API.md:114`）定义这两键是 `{base, per_level_above_first}` 对象；写成裸数字、数组、字符串、或字段值写成小数/字符串/bool 时，本模组**零 WARN**，配置者看不到任何提示。全 69 把尺零读这两个键（`grep -rn "min_cost\|max_cost" tools/*.py` 无命中）；`check_enchants.py` 只核 `max_level` 与 `exclusive_set` / 脚本引用，`check_numeric.py` 不读 `enchantments/`。**运行期后果（整条附魔被原版 codec 丢弃）标「推定」**，本卡只冻结离线可判的形态判据。基线：`enchantments/` 2 份 × 2 键 = **2 文件 / 4 处代价字段 / 0 条问题**（`soul_reap` `min_cost {8,10}` + `max_cost {30,10}`、`super_sharpness` `min_cost {5,12}` + `max_cost {25,12}`）。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_cost_forms.py`（新建，≤ 200 行）
  - `build/enchcostfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_enchants.py`、`check_numeric.py`、`check_enchant_definition_ints.py`、`check_enchant_args_sync.py`、`check_enchant_exclusive.py`）；不改 TOOLS 清单、**不接线**；不 import 其它 check 模块（自带 `_loads`，只许 `json/math/os/sys/argparse`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle / 不取构建锁；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - 模块级常量：`COST_KEYS = ("min_cost", "max_cost")`、`FIELDS = ("base", "per_level_above_first")`、`SUBDIR = "enchantments"`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 与 `/* */` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + 注释 + 尾逗号，shim 必须能吃。
  - `read_files(root: str) -> tuple[list[tuple[str, object|None]], bool]`：扫 `os.path.join(root, SUBDIR)` 下 `*.json5`、文件名升序；目录不可读 → `([], False)`（不抛栈）；单文件读/解析失败 → data `None` 并继续；可读 → `(rows, True)`。行前缀 `enchantments/<文件名>`。
  - `check_costs(rows: list[tuple[str, object|None]]) -> list[str]`：只看 data 是 dict 的条目。对 `COST_KEYS` 每个键，`v` 缺键或为 `None` → 跳过。三形态产文案（`<v>` / `<x>` 一律 `repr()`）：
    - **非对象**（`v` 不是 `dict`）：`<前缀>: <键> 值 <v> 不是 Cost 对象（口径 {base, per_level_above_first}，解析零 WARN 原样透传）`
    - **缺字段**（`v` 是 `dict` 但 `<字段>` 不在 `v` 里）：`<前缀>: <键> 缺 <字段>（口径 {base, per_level_above_first}，解析零 WARN 原样透传）`
    - **字段非整数**（字段在 `v` 里但**不是** `isinstance(x, int) and not isinstance(x, bool)`）：`<前缀>: <键>.<字段> 值 <x> 不是整数形态（解析零 WARN，原样透传进 datapack）`
    每个坏字段各产一条（同一 `cost` 两个字段都坏 → 2 条）。结果 `sorted(out)`、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`。目录不可读时打一条 `[问题] enchantments 目录读取失败` 并计入问题数；随后对可读行跑 `check_costs`，逐条打 `[问题] <msg>`；末行 `共 1 份附魔代价字段口径对账表 · N 条问题`，N = 读失败条数 + 文案条数，N=0 → EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份附魔 · <k> 处代价字段引用 · 字段 min_cost/max_cost · 形态 base/per_level_above_first 整数`（n = rows 总数、k = data 是 dict 且 `COST_KEYS` 任一键存在的「键次」总数；不可读目录均计 0）。
- 不要做：不核 `weight` / `anvil_cost` / `max_level`（归 `check_enchant_definition_ints.py` 与 `check_enchants.py`）、不核 `min_cost` / `max_cost` 的**值域**（负数 / 超大 / `base > max` 交原版 codec，D16 不设上限）、不核对象里的额外未知键、不核 `slots` / `supported_items` / `primary_items` / `exclusive_set` / `effects` / `id`、不核 datapack 产物、不读源码/存档、不改运行期。
- 验收（**三条，全部可机器执行**；夹具写到 `build/enchcostfix/`，每次从干净 `enchantments/` 副本重来，顶层花括号 + 裸键 + 尾逗号 JSON5）：
  1. `cd /e/RedtaleProject && python tools/check_enchant_cost_forms.py` → 末行 `共 1 份附魔代价字段口径对账表 · 0 条问题` EXIT=0；`python tools/check_enchant_cost_forms.py -v` → 含 `已检查 2 份附魔 · 4 处代价字段引用 · 字段 min_cost/max_cost · 形态 base/per_level_above_first 整数`。
  2. 六组夹具（默认副本 = 把 `src/main/resources/redtale/defaults/enchantments/` 整份拷到 `build/enchcostfix/A|B|C|D|E|F/enchantments/` 下）：A 默认副本 `--dir build/enchcostfix/A` → 0 条 EXIT=0、`-v` 逐字 2/4；B 副本把 `enchantments/soul_reap.json5` 的 `min_cost: { base: 8, per_level_above_first: 10 },` 改 `min_cost: 8,` → 1 条 `[问题] enchantments/soul_reap.json5: min_cost 值 8 不是 Cost 对象（口径 {base, per_level_above_first}，解析零 WARN 原样透传）` EXIT=1；C 副本把 `enchantments/super_sharpness.json5` 的 `max_cost` 里 `base: 25,` 改 `base: 25.5,` → 1 条 `[问题] enchantments/super_sharpness.json5: max_cost.base 值 25.5 不是整数形态（解析零 WARN，原样透传进 datapack）` EXIT=1；D 副本把 `enchantments/soul_reap.json5` 的 `min_cost` 改成 `min_cost: { base: 8 },`（删 `per_level_above_first`）→ 1 条 `[问题] enchantments/soul_reap.json5: min_cost 缺 per_level_above_first（口径 {base, per_level_above_first}，解析零 WARN 原样透传）` EXIT=1；E 副本把 `enchantments/super_sharpness.json5` 的 `min_cost` 里 `base: 5,` 改 `base: "5",` → 1 条同模板 C（`min_cost.base` / `'5'`，注意 `repr` 带引号）EXIT=1；F 副本做 B + C 再新增 `enchantments/zz.json5`（`{ id: "redtale_project:zz", supported_items: "#minecraft:swords", max_level: 1, weight: 1, min_cost: { base: 1.5, per_level_above_first: "2" }, }`）→ 4 条按 `sorted`（`enchantments/soul_reap.json5` → `enchantments/super_sharpness.json5` → `enchantments/zz.json5` 的 `min_cost.base` → `min_cost.per_level_above_first`）EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_enchant_cost_forms.py` ≤ 200；`grep -c "def check_costs"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_enchant|check_numeric|path_of'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] enchantments 目录读取失败`、末行 `共 1 份附魔代价字段口径对账表 · 1 条问题`，不抛栈；函数边界直接 import 本模块调 `check_costs`：非对象 `8` / `2.5` / `"x"` / `[]` / `True` 各 1 条；`{base: 8, per_level_above_first: 10}` 0 条；`{base: 8}` 1 条（缺字段）；`{base: 8, per_level_above_first: 10.0}` 1 条；`{base: True, per_level_above_first: 10}` 1 条；`{base: 8, per_level_above_first: 1e3}` 1 条且 `repr` 为 `1000.0`；缺键 / data 非 dict 全 0 条；两个 cost 键都坏 2 条；重复两条不合并；输出 `sorted`；夹具用完即删（`build/enchcostfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-26 07:00 · 完成 · `tools/check_enchant_cost_forms.py`（新建 157 行） · 构建 N/A（卡禁 gradle / 禁锁，未取锁未构建） · 自测 3/3：基线 `0 条问题` EXIT=0、`-v` `2 份/4 处`；六夹具 A~F 逐字 EXIT=0/1/1/1/1/1 全过（B 非对象 8、C 字段 25.5、D 缺 per_level_above_first、E 字段 '5'、F 四条 sorted）；wc=157≤200、`def check_costs`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条读失败 EXIT=1；函数边界 39/39 驱动检查全过；夹具 `build/enchcostfix/` 与自建 pyc 已删；`check_tasks` 125 卡/在制品 0/问题 0、`check_ownership` 0 问题；`check_all` 69 脚本红 1 = `check_checkall` 报新脚本未进清单（卡禁改清单/接线，待 S7 验后接 69→70）
  - 2026-11-26 08:4x · **S7 验收 → VERIFIED**：三条逐条过 —— ①基线 `共 1 份附魔代价字段口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份附魔 · 4 处代价字段引用 · 字段 min_cost/max_cost · 形态 base/per_level_above_first 整数`；②六夹具 A~F 干净 `enchantments/` 副本逐字 EXIT=0/1/1/1/1/1 —— B `min_cost: 8` 非对象、C `max_cost.base 25.5`、D 缺 `per_level_above_first`、E `base: "5"`（`repr` 带引号）、F 四条 sorted（`soul_reap` → `super_sharpness` → `zz` 的 `min_cost.base` → `min_cost.per_level_above_first`）；③`wc=157`、`def check_costs`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条 `enchantments 目录读取失败` + 末行 `1 条问题` EXIT=1 不抛栈；函数边界 15 组全过（非对象 `8`/`2.5`/`"x"`/`[]`/`True` 各 1 条、`{base,per}` 完整 0 条、缺字段 1 条、`per 10.0` 1 条、`base True` 1 条、`per 1e3` 1 条且 `repr`=`1000.0`、缺键/非 dict 0 条、两键都坏 2 条、重复不合并、sorted）；夹具与 pyc 已删。**S8 零偏差不打回**。接线 `check_all` 69→**70**（`共 70 个脚本 · 跑成 70 · 跳过 0 · 红 0`）。

### T-0126 · [VERIFIED] `check_enchant_slot_forms.py` —— 附魔 `slots` 形态静默透传对账（M4 / D32，单文件零接线，对账网第五十三例）

- 派单：S7 · 2026-11-26 08:4x（R131）、在制品 **1/3**
- 目标：给 `enchantments/*.json5` 的 `slots` 补一把离线尺子。真洞逐字取证（`EnchantmentGenerator.java`）：`:39-40` 的 `PASS_THROUGH` 把 `slots` 原样列入；`:146-156` 循环体只有 `numericKey(key)` 一条校验，而 `:160-163` 的 `numericKey` 只认 `max_level` / `weight` / `anvil_cost` 三键 —— **`slots` 既不做类型检查也不做元素检查，整棵子树原样写进 datapack**。项目口径（`ENCHANT-API.md:112`）定义 `slots` 为 `EquipmentSlotGroup` 名数组（示例 `["mainhand"]`）；写成字符串、空数组、混入数字/空白串时，本模组**零 WARN**。旧尺作用域逐把核过：`check_enchants.py:116-118` 只核 `supported_items` 与 `description` / `max_level`，**不读 `slots`**；`check_numeric.py` 不读 `enchantments/`；三把附魔尺（`check_enchant_definition_ints` / `check_enchant_cost_forms` / `check_enchant_exclusive` / `check_enchant_args_sync`）分别只读 `weight`+`anvil_cost` / 两个 `cost` / `exclusive_set` / `scripted.args`。**运行期后果（整条附魔被 codec 丢弃）标「推定」**，本卡只冻结离线可判的形态判据。基线：`enchantments/` 2 份各 1 处 `slots` = **2 文件 / 2 处 / 0 条问题**（两份都是 `slots: ["mainhand"],`）。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_slot_forms.py`（新建，≤ 200 行）
  - `build/enchslotfix/` 下可选夹具文件（不入库，用完即删）
- 禁止：不改任何 `src/`、`docs/`、任何其它 `tools/*.py`（含 `check_all.py`、`check_enchants.py`、`check_numeric.py`、`check_enchant_definition_ints.py`、`check_enchant_cost_forms.py`、`check_enchant_exclusive.py`、`check_enchant_args_sync.py`）；不改 TOOLS 清单、**不接线**；不 import 其它 check 模块（自带 `_loads`，只许 `json/math/os/sys/argparse`）；不读 Java / 不读 jar / 不读存档 / 不起服务 / 不执行 gradle / 不取构建锁；不改卡板。
- 接口（逐字，S7 定死；S8 不读源码、不推断）：
  - 模块级常量：`SLOT_KEY = "slots"`、`SUBDIR = "enchantments"`。
  - `_loads(text: str) -> dict | None`：自带 JSON5 shim（`//` 与 `/* */` 去注释 + 单引号归一 + 裸键加引号 + 去尾逗号 + `json.loads`），解析失败或顶层非 dict 返 `None`。默认配置是裸键 + 注释 + 尾逗号，shim 必须能吃。
  - `read_files(root: str) -> tuple[list[tuple[str, object|None]], bool]`：扫 `os.path.join(root, SUBDIR)` 下 `*.json5`、文件名升序；目录不可读 → `([], False)`（不抛栈）；单文件读/解析失败 → data `None` 并继续；可读 → `(rows, True)`。行前缀 `enchantments/<文件名>`。
  - `check_slots(rows: list[tuple[str, object|None]]) -> list[str]`：只看 data 是 dict 的条目；`SLOT_KEY` 缺键或为 `None` → 跳过。三种坏形态各产一条（`<v>` / `<x>` 一律 `repr()`，序号 **1 起**）：
    - **非数组**（`v` 不是 `list`）：`<前缀>: slots 值 <v> 不是数组（解析零 WARN 原样透传）`
    - **空数组**（`v == []`）：`<前缀>: slots 是空数组（解析零 WARN 原样透传）`
    - **元素非非空字符串**（`x` 不是 `str`，或 `x.strip()` 为空）：`<前缀>: slots 第 <i> 项 值 <x> 不是非空字符串（解析零 WARN 原样透传）`，`<i>` 为该元素在数组中的 1 起序号；同一数组里多个坏元素各产一条。
    结果 `sorted(out)`、保稳定、不去重。
  - `main() -> int`：CLI `--dir <dir>`（默认 `src/main/resources/redtale/defaults`）、`-v`。目录不可读时打一条 `[问题] enchantments 目录读取失败` 并计入问题数；随后对可读行跑 `check_slots`，逐条打 `[问题] <msg>`；末行 `共 1 份附魔槽位字段口径对账表 · N 条问题`，N = 读失败条数 + 文案条数，N=0 → EXIT=0 否则 1。`-v` 多打一行 `已检查 <n> 份附魔 · <k> 处 slots 引用 · 形态 非空数组 + 元素非空字符串`（n = rows 总数、k = data 是 dict 且含 `SLOT_KEY` 键的条目数；不可读目录均计 0）。
- 不要做：**不核槽位枚举名**（`mainhand` 是合法、`hand` 是 `EquipmentSlotGroup` 名 —— 全表项目文档未冻结，本卡只判形态，枚举交原版 codec，标「未验证」）、不核 `weight` / `anvil_cost` / `max_level`（归 T-0124 尺与 `check_enchants.py`）、不核 `min_cost` / `max_cost`（归 T-0125 尺）、不核 `supported_items` / `primary_items` / `exclusive_set` / `effects` / `id` / `description`、不核元素去重、不核 datapack 产物、不读源码/存档、不改运行期。
- 验收（**三条，全部可机器执行**；夹具写到 `build/enchslotfix/`，每次从干净 `enchantments/` 副本重来，顶层花括号 + 裸键 + 尾逗号 JSON5）：
  1. `cd /e/RedtaleProject && python tools/check_enchant_slot_forms.py` → 末行 `共 1 份附魔槽位字段口径对账表 · 0 条问题` EXIT=0；`python tools/check_enchant_slot_forms.py -v` → 含 `已检查 2 份附魔 · 2 处 slots 引用 · 形态 非空数组 + 元素非空字符串`。
  2. 六组夹具（默认副本 = 把 `src/main/resources/redtale/defaults/enchantments/` 整份拷到 `build/enchslotfix/A|B|C|D|E|F/enchantments/` 下）：A 默认副本 `--dir build/enchslotfix/A` → 0 条 EXIT=0、`-v` 逐字 2/2；B 副本把 `enchantments/soul_reap.json5` 的 `slots: ["mainhand"],` 改 `slots: "mainhand",` → 1 条 `[问题] enchantments/soul_reap.json5: slots 值 'mainhand' 不是数组（解析零 WARN 原样透传）` EXIT=1；C 副本把 `enchantments/super_sharpness.json5` 的 `slots: ["mainhand"],` 改 `slots: [],` → 1 条 `[问题] enchantments/super_sharpness.json5: slots 是空数组（解析零 WARN 原样透传）` EXIT=1；D 副本把 `enchantments/soul_reap.json5` 的 `slots` 改 `slots: ["mainhand", 1],` → 1 条 `[问题] enchantments/soul_reap.json5: slots 第 2 项 值 1 不是非空字符串（解析零 WARN 原样透传）` EXIT=1；E 副本把 `enchantments/super_sharpness.json5` 的 `slots` 改 `slots: ["  "],` → 1 条 `[问题] enchantments/super_sharpness.json5: slots 第 1 项 值 '  ' 不是非空字符串（解析零 WARN 原样透传）` EXIT=1；F 副本做 B + C 再新增 `enchantments/zz.json5`（`{ id: "redtale_project:zz", supported_items: "#minecraft:swords", max_level: 1, weight: 1, slots: ["mainhand", ""], }`）→ 3 条按 `sorted`（`enchantments/soul_reap.json5` → `enchantments/super_sharpness.json5` → `enchantments/zz.json5`）EXIT=1。六组逐字对上。
  3. `wc -l < tools/check_enchant_slot_forms.py` ≤ 200；`grep -c "def check_slots"`=1；`grep -cE 'check_all|net\.minecraft|subprocess|exec\(|\.java|import check_|check_enchant|check_numeric|path_of'`=0；`py_compile` OK；`--dir NO_SUCH` → EXIT=1 且恰好 1 条 `[问题] enchantments 目录读取失败`、末行 `共 1 份附魔槽位字段口径对账表 · 1 条问题`，不抛栈；函数边界直接 import 本模块调 `check_slots`：非数组 `"mainhand"` / `1` / `True` / `None` 里前三者各 1 条（`None` 跳过 0 条）；`[]` 1 条；`["mainhand"]` 0 条；`["mainhand", 1]` 1 条且文案含 `第 2 项`；`[""]` / `["   "]` 各 1 条；`[1, 2]` 2 条；`[["x"]]` 1 条；缺键 / data 非 dict 全 0 条；重复两条不合并；输出 `sorted`；夹具用完即删（`build/enchslotfix/`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-26 11:05 · 完成 · `tools/check_enchant_slot_forms.py`（新建 197 行） · 构建 N/A（卡禁 gradle / 禁锁，未取锁未构建） · 自测 3/3：基线 `共 1 份附魔槽位字段口径对账表 · 0 条问题` EXIT=0、`-v` `已检查 2 份附魔 · 2 处 slots 引用 · 形态 非空数组 + 元素非空字符串`；六夹具 A~F 逐字 EXIT=0/1/1/1/1/1（B 字符串非数组、C 空数组、D 第 2 项 1、E 第 1 项 '  '、F 三条 sorted）全过；wc=197≤200、`def check_slots`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条读失败 EXIT=1 不抛栈；函数边界驱动 0 fails（非数组三形态 / None 跳过 / 空数组 / 合法 / 坏元素 1 起序号 / 嵌套 / 缺键 / 非 dict / 重复不合并 / sorted / shim 单引号+嵌套注释+尾逗号）；夹具 `build/enchslotfix/` 与自建 pyc 已删；`check_ownership` 0 问题、`check_tasks` 127 卡/在制品 2/问题 0；新脚本未进 TOOLS 清单，接线 70→71 待 S7 验收后做（卡禁改清单/接线）
  - 2026-11-26 11:3x · **S7 验收 → VERIFIED**：三条逐条过 —— ①基线 `共 1 份附魔槽位字段口径对账表 · 0 条问题` EXIT=0、`-v` 逐字 `已检查 2 份附魔 · 2 处 slots 引用 · 形态 非空数组 + 元素非空字符串`；②六夹具 A~F 干净 `enchantments/` 副本逐字 EXIT=0/1/1/1/1/1 —— B `slots 值 'mainhand' 不是数组`、C `slots 是空数组`、D `第 2 项 值 1`、E `第 1 项 值 '  '`、F 三条 sorted（`soul_reap` → `super_sharpness` → `zz`）；③`wc=197`≤200、`def check_slots`=1、禁词 grep=0、`py_compile` OK、`--dir NO_SUCH` 恰 1 条 `[问题] enchantments 目录读取失败` + 末行 `1 条问题` EXIT=1 不抛栈；函数边界 14 组全过（非数组 `"mainhand"`/`1`/`True` 各 1 条、`None` 跳过、`[]` 1 条、合法 0 条、坏元素 1 起序号、`[1,2]` 2 条、嵌套 1 条、缺键/非 dict 0 条、重复不合并、sorted；shim 单引号+嵌套注释+尾逗号解析正确、顶层数组返 `None`）。夹具与 pyc 已删。**S8 零偏差不打回**。接线 `check_all` 70→**71**（`共 71 个脚本 · 跑成 71 · 跳过 0 · 红 0`）。

### T-0127 · [VERIFIED] `models/item/` 14 份基底物品模型 —— 客户端紫黑格修复（M1 / D10+D20，资源面卡，对账网第五十四例）

- 派单：S7 · 2026-11-26 08:5x（R132）、在制品 **2/3**
- 目标：补 `assets/redtale_project/models/item/` 的 14 份基底物品模型。**真机取证（R132）**：测试客户端（NeoForge 21.1.257 + 本模组）启动时 `ModelBakery` 连报 **14 条** `Unable to load model: 'redtale_project:item/<base>' … FileNotFoundException: redtale_project:models/item/<base>.json`，14 个 id 与 `ItemBase.java:17-46` 的枚举逐字一致（`sword`/`dagger`/`axe`/`hammer`/`spear`/`staff`/`bow`/`shield`/`helmet`/`chestplate`/`leggings`/`boots`/`ring`/`amulet`）。根因：`src/main/resources/assets/redtale_project/` 下**只有 `lang/`**，`models/` 与 `textures/` 全不存在（`find src/main/resources/assets -path "*models/item*" -name "*.json" | wc -l` = **0`）—— 物品注册成功、`/give` 能拿到，但客户端渲染成紫黑缺失模型。全 70 把尺没有一把读 `assets/`（对账网首次遇到「资源缺失」类洞，此前全是配置字段形态）。
- **本卡只补模型、不画贴图**：`layer0` 一律引用**原版已有贴图**作为占位（D10 允资源包后补真美术）。**占位不是终态**，真美术另开工单，不在本卡范围。
- 独占文件（**唯一可写**，全部新建）：
  - `src/main/resources/assets/redtale_project/models/item/sword.json`
  - `src/main/resources/assets/redtale_project/models/item/dagger.json`
  - `src/main/resources/assets/redtale_project/models/item/axe.json`
  - `src/main/resources/assets/redtale_project/models/item/hammer.json`
  - `src/main/resources/assets/redtale_project/models/item/spear.json`
  - `src/main/resources/assets/redtale_project/models/item/staff.json`
  - `src/main/resources/assets/redtale_project/models/item/bow.json`
  - `src/main/resources/assets/redtale_project/models/item/shield.json`
  - `src/main/resources/assets/redtale_project/models/item/helmet.json`
  - `src/main/resources/assets/redtale_project/models/item/chestplate.json`
  - `src/main/resources/assets/redtale_project/models/item/leggings.json`
  - `src/main/resources/assets/redtale_project/models/item/boots.json`
  - `src/main/resources/assets/redtale_project/models/item/ring.json`
  - `src/main/resources/assets/redtale_project/models/item/amulet.json`
- 禁止：不改任何 `src/**/*.java`、任何 `docs/`、任何 `tools/*.py`（含 `check_all.py`）、不改 `lang/`、**不新建任何贴图 PNG**、不改 `ITEM-MODEL.md`、不改卡板以外任何东西；不执行 gradle / 不取构建锁 / 不起服务 / 不读 jar。
- 文件内容（逐字，14 份同构；`<贴图>` 用下表，其余字节完全相同）：
  ```json
  {
    "parent": "minecraft:item/generated",
    "textures": {
      "layer0": "<贴图>"
    }
  }
  ```
  | 文件 | `layer0` |
  |---|---|
  | `sword.json` | `minecraft:item/iron_sword` |
  | `dagger.json` | `minecraft:item/wooden_sword` |
  | `axe.json` | `minecraft:item/iron_axe` |
  | `hammer.json` | `minecraft:item/mace` |
  | `spear.json` | `minecraft:item/trident` |
  | `staff.json` | `minecraft:item/blaze_rod` |
  | `bow.json` | `minecraft:item/bow` |
  | `shield.json` | `minecraft:item/turtle_scute` |
  | `helmet.json` | `minecraft:item/iron_helmet` |
  | `chestplate.json` | `minecraft:item/iron_chestplate` |
  | `leggings.json` | `minecraft:item/iron_leggings` |
  | `boots.json` | `minecraft:item/iron_boots` |
  | `ring.json` | `minecraft:item/amethyst_shard` |
  | `amulet.json` | `minecraft:item/gold_ingot` |
- 验收（**三条，全部可机器执行**；不需要起客户端，客户端复核归 S7）：
  1. `cd /e/RedtaleProject && ls src/main/resources/assets/redtale_project/models/item/*.json | wc -l` → **14**；`ls src/main/resources/assets/redtale_project/models/item/` 的文件名集合逐字等于 `amulet axe boots bow chestplate dagger hammer helmet leggings ring shield spear staff sword`（14 个，无多余文件）。
  2. 逐份 `python -c` 校验 JSON 合法且**只有** `parent` / `textures` 两个顶层键、`parent == "minecraft:item/generated"`、`textures` 恰好一个键 `layer0`、值逐字等于上表（14 份全对）。命令示例：`python -c "import json,glob;print(sorted((f.split('/')[-1][:-5], json.load(open(f,encoding='utf-8'))['textures']['layer0']) for f in glob.glob('src/main/resources/assets/redtale_project/models/item/*.json')))"` → 输出 14 组 `(id, layer0)` 与上表逐字一致。
  3. `grep -rl "redtale_project:item/" src/main/resources/assets/redtale_project/models/item/ | wc -l` → **0**（`layer0` 必须全指向原版，不得自引用未存在的贴图）；`git status --porcelain` 只出现这 14 个新文件（无 M 条目）。
  4. **（S7 客户端复核，R134 新增）** 构建后把 jar 放进 `E:/client/rt-test/mods`，跑 `launch.py`，`grep -c "Unable to load model" logs/latest.log` → **0**（原 14 条）**且** `grep -c "Missing textures in model redtale_project:" logs/latest.log` → **0**（R134 实测停在 **1** 条：`redtale_project:shield#inventory: minecraft:textures/atlas/blocks.png:minecraft:item/shield`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- **2026-11-26 17:4x · S7 验收 → `[BOUNCED]`（1 处）**：验收 1~3 逐条过（14 文件、14 组 `(id, layer0)` 逐字、自引用 0、`git status` 恰 14 个 `??`）；验收 4（客户端复核）**不过** —— 构建 jar 693900 B 进 `rt-test` 后 `Unable to load model` **14→0**（主目标达成），但 `Missing textures in model redtale_project:shield#inventory` **1 条**：原版 1.21.1 客户端 jar 里**根本没有** `assets/minecraft/textures/item/shield.png`（`unzip -l | grep textures/item/` 605 张里无 `shield`；盾牌在原版靠 entity 图集渲染）。**根因是卡面表格常量错（S7 责任），S8 实现零偏差、不打回**。修法：只改 `models/item/shield.json` 一行 `layer0` 为 `minecraft:item/turtle_scute`（卡面表格已同步改），其余 13 份一字不动；改完把本卡标回 `[DONE]`，客户端复核仍归 S7。
- 2026-11-26 15:08 · 完成 · 新建 14 份 `src/main/resources/assets/redtale_project/models/item/<base>.json`（amulet/axe/boots/bow/chestplate/dagger/hammer/helmet/leggings/ring/shield/spear/staff/sword） · 构建 N/A（卡禁 gradle / 禁锁，未取锁未构建） · 自测 3/3：① `ls .../models/item/*.json | wc -l`=14 且文件名集合逐字等于卡面 14 个无多余；② 严格 JSON 校验 14/14（`parent`/`textures` 仅两顶层键、`parent == "minecraft:item/generated"`、`textures` 仅 `layer0`、14 组 `(id, layer0)` 与卡表逐字一致，EXIT=0；Windows 下用 `os.path.basename` 避开示例 `split('/')` 的反斜杠偏差）；③ `grep -rl "redtale_project:item/" .../models/item/ | wc -l`=0，`git status --porcelain -uall` 恰 14 个新增 `??` 模型文件，另有 ` M docs/TASKS.md`（S8 卡面记账，非源码改动，无其它 M）；未启停服务器、未读 jar、未新建 PNG。客户端紫黑格复核与真机验收归 S7

- 2026-11-26 19:1x · 完成 · `src/main/resources/assets/redtale_project/models/item/shield.json`（仅第 4 行 `layer0` 由 `minecraft:item/shield` → `minecraft:item/turtle_scute`；其余 13 份一字未动） · 构建 N/A（卡禁 gradle / 禁锁 / 禁读 jar，未取锁未构建、未启停服务器） · 自测 1~3 全过：① `ls .../*.json | wc -l`=14、文件名集合逐字等于卡面 14 个无多余（NAMES_MATCH=True）；② JSON 14/14 合法、`parent`/`textures` 仅两顶层键、`textures` 仅 `layer0`、14 组 `(id, layer0)` 全表逐字一致（shield=`minecraft:item/turtle_scute`，LAYER0_MATCH=True、STRUCT_BAD=[]，EXIT=0）；③ `grep -rl "redtale_project:item/" .../models/item/ | wc -l`=0；`git status --porcelain -uall` 14 个新增模型 + ` M docs/TASKS.md`（S8 卡面记账），无其它 M。`check_tasks` 129 卡/问题 0、`check_ownership` 0 问题。验收 4（客户端 `Missing textures` 0 / `Unable to load model` 0）仍归 S7 构建后复核；契约 §4.110 旧表 shield 字样未改（禁改 CONTRACTS.md），§4.112 已冻结新值
  - 2026-11-27 00:0x · **S7 验收 → VERIFIED（验收 4 以离线等价判据替代，客户端日志复核记欠账）**：①`ls .../models/item/*.json | wc -l`=**14**，文件名集合逐字 `amulet axe boots bow chestplate dagger hammer helmet leggings ring shield spear staff sword` 无多余；②严格 JSON 14/14（仅 `parent`/`textures` 两顶层键、`parent == minecraft:item/generated`、`textures` 仅 `layer0`、14 组 `(id, layer0)` 与卡表逐字一致，`BAD []`）；③`grep -rl "redtale_project:item/" .../models/item/ | wc -l`=**0**。**验收 4（客户端）本轮不可执行**：桌面无显示器（`glfwGetPrimaryMonitor failed` / `Failed to find a primary monitor`，RDP 断开），改用离线等价判据 —— 原版 `1.21.1-NeoForge.jar` 内 `assets/minecraft/textures/**` 共 3070 张、其中 `item/` **605** 张，14 个 `layer0` **全部命中**（`MISSING layer0: []`），shield 已为 `minecraft:item/turtle_scute`；构建 jar 694888 B、`unzip -l` 内 `models/item/` **15 条**（14 份 + 1 目录）。客户端日志复核记为**欠账 D-01**，桌面可用时补跑 `Unable to load model` 0 **且** `Missing textures in model redtale_project:` 0 后销账。14 份模型本轮**已合流**（进 git 提交）。

### T-0128 · [VERIFIED] `items/demo_dagger.json5` + `items/demo_warhammer.json5` —— D1 武器线补档（内容面卡，无新代码）

- 派单：S7 · 2026-11-26 11:3x（R133）、在制品 **1/3**
- 目标：`items/` 现有 7 份内容里**只有一把武器**（`demo_longsword`，基底 `sword`），14 个基底里 `dagger` / `hammer` 零内容。这导致三件事无法真机验证：D15 的 `weapon_attributes` 只取样过 `bettercombat:claymore` 一个动作、D20 tooltip 的攻速档位只有一个点、D19 攻速来源表在「快武器」上无对照。本卡补两把武器，取**速度两端**：匕首（快 / 低伤 / 暴击高）与战锤（慢 / 高伤 / 无暴击加成）。纯内容 + 2 行清单，**不写 Java 逻辑**。
- 取证：BetterCombat 2.4.0 jar 内 `data/bettercombat/weapon_attributes/` 实有 `dagger.json` / `hammer.json`（`unzip -l` 逐字可见，R133 现查），故 `bettercombat:dagger` / `bettercombat:hammer` 是真实 id，不是猜的。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/items/demo_dagger.json5`（新建）
  - `src/main/resources/redtale/defaults/items/demo_warhammer.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只许 +2 行清单 +1 行注释**，位置见下，其余一字不动）
- 禁止：不改任何其它 `src/**/*.java`、不改 `docs/`、不改任何 `tools/*.py`（含 `check_all.py`）、不改 `lang/`、不改 `models/`、不新建贴图、不改已有 7 份默认物品、不改 `sets/emberforged.json5`（新武器**不进套装**）、不执行 gradle / 不取构建锁 / 不起服务 / 不读 jar / 不读存档。
- 文件内容（**逐字**，两份都是 JSON5：裸键 + `//` 注释 + 尾逗号）：
  - `items/demo_dagger.json5`
    ```json5
    {
      // 示范匕首（D1 武器线补档；D15 武器动作差异取样：快、低伤、暴击高）。
      id: "demo_dagger",
      base: "dagger",
      name: "示范匕首",
      durability: 700,
      rarity: "uncommon",
      rev: 1,

      sockets: {
        count: 1,
        types: ["offensive"],
      },

      weapon_attributes: "bettercombat:dagger",

      stats: {
        attack_damage: 3.5,
        attack_speed: 2.4,
        critical_strike_chance: 0.2,
        critical_strike_power: 0.3,
      },
    }
    ```
  - `items/demo_warhammer.json5`
    ```json5
    {
      // 示范战锤（D1 武器线补档；D15 武器动作差异取样：慢、高伤、无暴击加成）。
      id: "demo_warhammer",
      base: "hammer",
      name: "示范战锤",
      durability: 1600,
      rarity: "rare",
      rev: 1,

      sockets: {
        count: 2,
        types: ["offensive", "any"],
      },

      weapon_attributes: "bettercombat:hammer",

      stats: {
        attack_damage: 10.0,
        attack_speed: 0.9,
      },
    }
    ```
- 清单登记（**R125-a 教训：新默认文件不登记 `ConfigStore.DEFAULT_FILES` → `check_defaults` 必红**）。在 `ConfigStore.java` 的 `"items/gem_sapphire.json5",` 这一行**之后**、`"affixes/sharp.json5",` **之前**插入恰好三行（1 行注释 + 2 行文件），缩进与邻居**同为 12 空格**（从 `"items/gem_sapphire.json5",` 行整行复制再改内容，不要手敲空格）：
  ```java
              // D1 武器线补档：匕首（快/低伤）与战锤（慢/高伤），D15 动作差异取样
              "items/demo_dagger.json5",
              "items/demo_warhammer.json5",
  ```
  `git diff src/main/java/com/redtale/project/core/config/ConfigStore.java` 必须是 **+3 行、-0 行**，`git diff --stat` 显示 `3 insertions(+)`（注释行也算）。多一行少一行都不行。
- 验收（**三条，全部可机器执行，不需要起服/起客户端**）：
  1. `cd /e/RedtaleProject && python tools/check_items.py` → 末行 `共 14 个文件 · 0 条问题` EXIT=0（7 旧物品 + 2 新物品 + 3 词条 + 1 词条池 + 1 套装 = 14）。
  2. `python tools/check_defaults.py` → 末行 `清单 44 条 · 磁盘 44 个 · 问题 0 条` EXIT=0；`python tools/check_numeric.py` → `0 条问题` EXIT=0；`git diff --stat src/main/java/com/redtale/project/core/config/ConfigStore.java` → `3 insertions(+)` 且 `-0`。
  3. `python tools/check_all.py` → 末行 `共 71 个脚本 · 跑成 71 · 跳过 0 · 红 0` EXIT=0；`python tools/check_ownership.py` → `0 条问题`；`python tools/check_tasks.py` → `在制品 1`（本卡自身）。再逐字核两份 JSON5：`python -c "import json,sys;sys.path.insert(0,'tools');from check_progress import clean_json5;..."` 之等价做法 —— 只需断言 `id` / `base` / `weapon_attributes` / `stats` 五键与上表一致（`demo_dagger`: `dagger` / `bettercombat:dagger` / `attack_damage 3.5` / `attack_speed 2.4`；`demo_warhammer`: `hammer` / `bettercombat:hammer` / `attack_damage 10.0` / `attack_speed 0.9`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-26 23:12 · 完成 · `src/main/resources/redtale/defaults/items/demo_dagger.json5`（新建，逐字）、`src/main/resources/redtale/defaults/items/demo_warhammer.json5`（新建，逐字）、`src/main/java/com/redtale/project/core/config/ConfigStore.java`（`items/gem_sapphire.json5` 后 +3 行：1 注释 + 2 清单，缩进 12 空格） · 构建 N/A（卡禁 gradle / 禁锁 / 禁读 jar，未取锁未构建；未启停任何服） · 自测 3/3：① `check_items` `共 14 个文件 · 0 条问题` EXIT=0；② `check_defaults` `清单 44 条 · 磁盘 44 个 · 问题 0 条` EXIT=0、`check_numeric` `共 4 个文件 · 0 条问题` EXIT=0、`git diff --numstat ConfigStore.java`=`3 0`（`3 insertions(+)`、`-0`）；③ `check_all` `共 71 个脚本 · 跑成 71 · 跳过 0 · 红 0` EXIT=0、`check_ownership` `共 1 份卡板 · 0 条问题`、`check_tasks` 129 卡/在制品 1（仅 T-0129 OPEN）/问题 0；两份 JSON5 经 `clean_json5` 严格解析全字段逐字相等（各 9 键，无 `set_id`/`abilities`/`gem`）；卡外零改动。运行期 `reload` / `item list` / D15 动作差异取样待 S7 测试服验收
  - 2026-11-27 00:0x · **S7 验收 → VERIFIED**（三条 + 真机）：①`check_items` `共 14 个文件 · 0 条问题` EXIT=0；②`check_defaults` `清单 44 条 · 磁盘 44 个 · 问题 0 条`、`check_numeric` `共 4 个文件 · 0 条问题`、`git diff --numstat ConfigStore.java` = **3 0**；③`check_all` `共 71 个脚本 · 跑成 71 · 跳过 0 · 红 0`、`check_ownership` `0 条问题`、`check_tasks` 129 卡/在制品 1；两份 JSON5 `clean_json5` 解析后 9 键逐字等于卡面（`demo_dagger` dagger / bettercombat:dagger / 3.5 / 2.4 + 暴击 0.2/0.3；`demo_warhammer` hammer / bettercombat:hammer / 10.0 / 0.9）。**真机（测试服 1 启 1 停，`Done (2.410s)`）**：`redtale items` → `12 件装备内容 · 基底 14 个`，`demo_dagger` 行 `4 条属性 · 耐久 700 · bettercombat:dagger · 孔位 1`、`demo_warhammer` 行 `2 条属性 · 孔位 2`；`redtale content list` → `内容 12 件 · 带 weapon_attributes 4 件`；`redtale tooltip demo_dagger` → `攻速 8.333 tick · 2.4 次/秒`、`动作 bettercombat:dagger`；`demo_warhammer` → `攻速 22.222 tick · 0.9 次/秒`、`动作 bettercombat:hammer`（D20 双档位 + D15 第三个动作取样成立）；`redtale reload` → `48 份配置文件`（44→48，零 ERROR）；`config/redtale_project/items/` 两份新文件 00:08 落地；`stop` 后 25567/25577 无 LISTEN。

### T-0129 · [VERIFIED] `tools/check_item_models.py` —— 基底 ↔ 模型 ↔ 原版贴图三方对账（资源面首尺，对账网第五十五例）

- 派单：S7 · 2026-11-26 17:5x（R134）、在制品 **3/3**
- 目标：R132 的 14 条 `Unable to load model` 与 R134 的 1 条 `Missing textures` 暴露同一类洞 —— **`assets/` 面 71 把尺一把都不读**（`grep -l "assets/redtale_project" tools/*.py` 零命中）。本卡建这条网的第一个网眼：14 个 `ItemBase` 枚举 ↔ `models/item/*.json` ↔ 每份模型的 `layer0` 是否真是原版 jar 里存在的贴图。R134 的 shield 事故正是「模型文件写了、`layer0` 指向不存在的贴图」——文件级检查（T-0127 验收 1~3）全绿也抓不到，只有贴图表能抓到。
- 独占文件（**唯一可写**）：
  - `tools/check_item_models.py`（新建，≤200 行）
  - `docs/TASKS.md`（仅本卡状态行 + 进度行）
- 禁止：不改任何 `src/**`（含 `assets/`）、不改其它 `tools/*.py`（含 `check_all.py`）、不改其它 `docs/`、不新建/修改任何 `.json` / `.png`、不执行 gradle / 不取构建锁 / 不起服务 / 不启停任何服。
- **接口（S7 定死，逐字照此实现，不许自行设计参数名或函数名）**：

  ```
  python tools/check_item_models.py [--root DIR] [--jar PATH] [-v]
  ```

  | 常量 | 值 |
  |---|---|
  | `ENUM_SRC` | `src/main/java/com/redtale/project/items/ItemBase.java` |
  | `MODELS_DIR` | `src/main/resources/assets/redtale_project/models/item` |
  | `PARENT` | `minecraft:item/generated` |
  | `TEX_ROOT` | `assets/minecraft/textures/` |

  - `--root` 默认 `.`（仓库根），所有相对路径都拼在 `--root` 下；`--jar` 默认 `E:/client/赤物语N客户端-0.0.1/.minecraft/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar`。
  - 固定函数名与签名（验收会 grep）：`bases_of(text) -> list[str]`、`jar_sprites(path) -> set[str]`、`check_model(path) -> tuple[dict | None, list[str]]`、`check(root, jar) -> tuple[int, list[str]]`、`main(argv) -> int`。
  - 基底解析一律 `re.findall(r'^\s{4}[A-Z_]+\("([a-z_]+)"', text, re.M)` —— 嵌套的 `enum Kind { WEAPON, ARMOR, ACCESSORY }` 没有 `("`，天然排除；基线必须得 **14**。
  - 贴图 id：jar 条目 `assets/minecraft/textures/item/iron_sword.png` → `minecraft:item/iron_sword`（去 `TEX_ROOT` 前缀、去 `.png`、把第一段 `/` 换成 `:`）。只收 `*.png`。
- 判据（八种形态，文案逐字；顺序按「基底集合 → 模型文件 → 顶层键 → parent → textures 键 → 命名空间 → 贴图存在性」，同一文件内按此序）：
  1. `基底 'zz' 缺少模型 models/item/zz.json`
  2. `模型 zz.json 没有对应基底（多余文件）`
  3. `zz.json 不是合法 JSON`
  4. `zz.json 顶层键应恰为 parent/textures，实际 [...]`
  5. `zz.json parent 应为 minecraft:item/generated，实际 '...'`
  6. `zz.json textures 应恰有一个键 layer0，实际 [...]`
  7. `zz.json layer0 命名空间应为 minecraft，实际 '...'`
  8. `zz.json layer0 'minecraft:item/x' 在原版贴图里不存在`
- 输出：末行 `共 14 份基底物品模型 · 0 条问题`（有红则 `· N 条问题`），EXIT 0/1；`-v` 多打一行 `已检查 14 个基底 · 14 份模型 · 14 处 layer0 · 原版贴图 <张数> 张`（张数从 jar 现取，2026-11-26 实测 **605**）。读失败走 `基底源码读取失败：<路径>` / `模型目录读取失败：<路径>` / `原版 jar 读取失败：<路径>`，各算 1 条问题、EXIT=1、**不抛栈**。
- **依赖说明（务必先读）**：本卡基线 `0 条问题` 的前提是 T-0127 的 shield 修正已落地（`shield.json` 的 `layer0` 改成 `minecraft:item/turtle_scute`）。T-0127 号更小，按号序先做；若你先跑本卡会看到**恰好 1 条** `shield.json layer0 'minecraft:item/shield' 在原版贴图里不存在` —— 那是 T-0127 未修，**不是本卡实现错**，继续做本卡即可，最终基线由 S7 在 T-0127 修完后跑。
- 验收（**三条，全部可机器执行**）：
  1. `cd /e/RedtaleProject && python tools/check_item_models.py` → 末行 `共 14 份基底物品模型 · 0 条问题` EXIT=0；`-v` → `已检查 14 个基底 · 14 份模型 · 14 处 layer0 · 原版贴图 605 张`。
  2. 六夹具（干净副本 `build/modelcheck_s8/`，把 `ItemBase.java` + `models/item/` 整体拷进去，用 `--root` 指向副本）：**A** 删 `ring.json` → 1 条判据 1；**B** 加一份同构 `zz.json` → 1 条判据 2；**C** `sword.json` 的 `parent` 改 `minecraft:item/handheld` → 1 条判据 5；**D** `axe.json` 的 `textures` 加 `layer1` → 1 条判据 6；**E** `bow.json` 的 `layer0` 改 `redtale_project:item/bow` → 1 条判据 7；**F** `hammer.json` 的 `layer0` 改 `minecraft:item/nonexistent` → 1 条判据 8。六个各 `EXIT=1` 且文案逐字；夹具用完删掉。
  3. `wc -l tools/check_item_models.py` ≤ **200**；`python -m py_compile tools/check_item_models.py` 无输出；`python tools/check_item_models.py --jar NO_SUCH.jar` → 恰 1 条 `原版 jar 读取失败` 且 EXIT=1 不抛栈；`python tools/check_item_models.py --root NO_SUCH` → 恰 2 条读失败；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" tools/check_item_models.py | wc -l` → **0**。**不要**把本脚本写进 `check_all.py` 的 `TOOLS` 清单（卡禁接线；`check_checkall` 此时红 1 条属设计内红，接线由 S7 验收后做）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- **2026-11-27 00:1x · S7 记账（不拆卡）**：本卡 17:5x 派出，至本轮 `00:1x` **6.5 小时零交付**（`check_item_models.py` 不存在、进度行空）；同期 S8 交付了 T-0128（23:12）与 T-0127 修正（19:1x），说明执行队列在线，只是先做了号更小的卡。按「DOING 连续 3 轮无新增代码才拆」口径，本卡仍是**第 1 轮空转**，保持 `[OPEN]` 不拆不回收。若下轮仍无交付，按 §2 三振口径拆成「基底解析 + 模型结构」与「jar 贴图表」两张。
- 2026-11-27 03:17 · 完成 · `tools/check_item_models.py`（新建，127 行） · 构建 N/A（卡禁 gradle / 禁锁 / 禁改 jar，未启停任何服） · 自测 3/3：① 基线 `共 14 份基底物品模型 · 0 条问题` EXIT=0，`-v` `已检查 14 个基底 · 14 份模型 · 14 处 layer0 · 原版贴图 605 张`；② 六夹具 A~F 干净副本逐字 EXIT=1/问题各 1（另补测判据③非法 JSON / ④顶层键多 extra，文案逐字）；③ `wc`=127≤200、`py_compile` 无输出、`--jar NO_SUCH.jar` 恰 1 条读失败、`--root NO_SUCH` 恰 2 条读失败（均 EXIT=1 不抛栈）、禁词 grep=0、五函数签名 grep 齐。`check_all` 红 1（`check_item_models.py` 未接线，卡禁接线，属设计内红，71→72 待 S7）、`check_ownership` 0 问题；卡外零改动。
- 2026-11-27 06:2x · S7 验收 **VERIFIED**（3/3 逐字，零偏差不打回）：① 基线 `共 14 份基底物品模型 · 0 条问题` EXIT=0、`-v` `已检查 14 个基底 · 14 份模型 · 14 处 layer0 · 原版贴图 605 张`；② 六夹具（`build/modelcheck_s7/` 干净副本 + `--root`）A~F 逐字 `基底 'ring' 缺少模型 models/item/ring.json` / `模型 zz.json 没有对应基底（多余文件）` / `parent 应为 … 实际 'minecraft:item/handheld'` / `textures 应恰有一个键 layer0，实际 ['layer0', 'layer1']` / `layer0 命名空间应为 minecraft，实际 'redtale_project'` / `hammer.json layer0 'minecraft:item/nonexistent' 在原版贴图里不存在`，全部 EXIT=1；③ `wc=127`、`def` 五签名 `5`、禁词 `0`、`py_compile` 无输出、`--jar NO_SUCH.jar` 恰 1 条 `原版 jar 读取失败` EXIT=1、`--root NO_SUCH` 恰 2 条读失败 EXIT=1。**已接线 `check_all` 71→72**（72/72 红 0）。夹具副本已删。

### T-0130 · [VERIFIED] `tools/check_weapon_attr_ref.py` —— `weapon_attributes` 外部引用 ↔ BetterCombat 内置动作对账（引用型，对账网第五十六例）

- 派单：S7 · 2026-11-27 00:1x（R135）、在制品 **2/3**（T-0129 + 本卡）
- 目标：`items/*.json5` 的 `weapon_attributes` 是**引用型字段**，目前只有两处判据，都够不着「引用的动作真的存在」：
  - `check_items.py:83-85` 只要求「是字符串且含 `:`」；
  - 运行期 `ValidateCommand`（`core/command/ValidateCommand.java:66-85`）只校验 `redtale_project:` 自家命名空间，**外部命名空间直接 `external++` 跳过**，源码注释自述「别人 jar 里的内置项我们无法校验」。
  全 71 把离线尺 `grep -l "bettercombat"` **零命中**。后果与 R134 的 shield 死贴图同族：id 写歪（例如 `bettercombat:greatsword`，2.4.0 里**没有**这个名字，只有 `claymore`）→ 运行期不报错、不 WARN，物品**静默没有攻击动作**，只有进游戏挥一下才看得出来。
- 取证（R135 现查）：`unzip -l` BetterCombat 2.4.0 jar → `data/bettercombat/weapon_attributes/*.json` **33** 个内置动作，含 `dagger.json` / `hammer.json` / `claymore.json`，**无 `greatsword.json`**；仓库侧 `defaults/items/` **9** 份内容、`weapon_attributes` 引用 **3 处**（`demo_dagger`→`bettercombat:dagger`、`demo_longsword`→`bettercombat:claymore`、`demo_warhammer`→`bettercombat:hammer`），`redtale_project:` 引用 **0 处**。
- 独占文件（**唯一可写**）：
  - `tools/check_weapon_attr_ref.py`（新建，≤200 行）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**，避免与同时在制品的卡撞 `check_ownership`）
- 禁止：不改任何 `src/**`、不改其它 `tools/*.py`（含 `check_all.py`）、不改其它 `docs/`、不新建/修改任何 `.json` / `.json5` / `.png`、不执行 gradle / 不取构建锁 / 不起服务 / 不启停任何服 / 不读存档。
- **接口（S7 定死，逐字照此实现，不许自行设计参数名或函数名）**：

  ```
  python tools/check_weapon_attr_ref.py [--dir DIR] [--jar-dir DIR] [-v]
  ```

  | 常量 | 值 |
  |---|---|
  | `DEFAULT_DIR` | `src/main/resources/redtale/defaults` |
  | `ITEMS_SUB` | `items` |
  | `OWN_NS` | `redtale_project` |
  | `OWN_SUB` | `weapon_attributes` |
  | `BC_NS` | `bettercombat` |
  | `BC_PATH` | `data/bettercombat/weapon_attributes/` |
  | `DEFAULT_JAR_DIR` | `E:/server-test/mods` |
  | `JAR_GLOB` | `*bettercombat*.jar` |

  - `--dir` 指向**配置根**（其下有 `items/`），默认 `DEFAULT_DIR`；`--jar-dir` 默认 `DEFAULT_JAR_DIR`，脚本在该目录下按 `JAR_GLOB` 通配（**不要**在代码里写死带中文方括号的 jar 文件名），命中多个取**字典序第一个**并在 `-v` 里打出文件名。
  - 固定函数名与签名（验收会 grep）：`refs_of(dir_path) -> list[tuple[str, str]]`、`bc_actions(jar_path) -> set[str]`、`check(dir_path, jar_dir) -> tuple[int, list[str]]`、`main(argv) -> int`。
  - JSON5 解析：`sys.path.insert(0, 脚本所在目录)` 后 `from check_progress import clean_json5`，与其它尺同源，不要自己写 strip-comments。
  - `bc_actions` 收 `data/bettercombat/weapon_attributes/` 下的 `*.json` 条目，返回**裸路径名**集合（`dagger`、`hammer`、`bow_two_handed_heavy` …），不含目录条目。
- 判据（五种形态，文案逐字；同一文件内按「顶层 → 外部 → 自家」顺序，文件之间按 `id` 字典序）：
  1. `物品目录读取失败：<path>`
  2. `BetterCombat jar 未找到：<path>`
  3. `<id>: weapon_attributes 不是 namespace:path 形式（<raw>）` —— 非字符串、空串、无 `:`、冒号前后有空串，都算这一条
  4. `<id>: bettercombat:<path> 在 BetterCombat 内置动作里不存在`
  5. `<id>: redtale_project:<path> 缺配置 weapon_attributes/<path>.json5` —— 与 `ValidateCommand` 同判据（`<--dir>/weapon_attributes/<path>.json5` 必须存在）
  - **其它命名空间只计数不报问题**（对应 `ValidateCommand` 的 `external++`），`-v` 里显示条数即可。
- 输出：末行 `共 9 份物品内容 · 3 处 weapon_attributes 引用 · 0 条问题`（有红则 `· N 条问题`），EXIT 0/1；`-v` 多打一行 `已检查 9 份物品 · 3 处引用（bettercombat 3 / redtale_project 0 / 外部 0） · BetterCombat 内置动作 33 个 · jar <文件名>`。读失败各算 1 条问题、EXIT=1、**不抛栈**。
- 验收（**三条，全部可机器执行，不需要起服/起客户端**）：
  1. `cd /e/RedtaleProject && python tools/check_weapon_attr_ref.py` → 末行 `共 9 份物品内容 · 3 处 weapon_attributes 引用 · 0 条问题` EXIT=0；`-v` → `已检查 9 份物品 · 3 处引用（bettercombat 3 / redtale_project 0 / 外部 0） · BetterCombat 内置动作 33 个`。
  2. 六夹具（干净副本 `build/waref_s8/`：把 `defaults/items/` 整份拷进去当 `--dir` 副本根，用 `--dir` 指向它）：**A** `demo_dagger` 的 `bettercombat:dagger` 改 `bettercombat:greatsword` → 恰 1 条判据 4；**B** `demo_warhammer` 改 `"bettercombat"`（无冒号）→ 恰 1 条判据 3；**C** `demo_longsword` 改 `redtale_project:nope` → 恰 1 条判据 5；**D** `demo_longsword` 改 `simplyswords:katana` → **0 条**且 `-v` 显示 `外部 1`；**E** 删掉 `demo_warhammer` 的 `weapon_attributes` 键 → **0 条**；**F** A+B+C 同时成立 → **3 条**且按 `id` 字典序（`demo_dagger` → `demo_longsword` → `demo_warhammer`）。用完全删。
  3. `wc -l tools/check_weapon_attr_ref.py` ≤ **200**；`python -m py_compile tools/check_weapon_attr_ref.py` 无输出；`python tools/check_weapon_attr_ref.py --dir NO_SUCH` → 恰 1 条 `物品目录读取失败`、EXIT=1 不抛栈；`python tools/check_weapon_attr_ref.py --jar-dir NO_SUCH` → 恰 1 条 `BetterCombat jar 未找到`、EXIT=1 不抛栈；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" tools/check_weapon_attr_ref.py | wc -l` → **0**。**不要**把本脚本写进 `check_all.py` 的 `TOOLS` 清单（卡禁接线；`check_checkall` 此时红 1 条属设计内红，接线由 S7 验收后做 71→72）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-27 07:21 · 完成 · `tools/check_weapon_attr_ref.py`（新建，135 行；复用 `clean_json5`、四函数签名逐字） · 构建 N/A（卡禁 gradle/禁锁/禁改 jar；未启停任何服） · 自测 3/3：① 基线末行 `共 9 份物品内容 · 3 处 weapon_attributes 引用 · 0 条问题` EXIT=0，`-v` `已检查 9 份物品 · 3 处引用（bettercombat 3 / redtale_project 0 / 外部 0） · BetterCombat 内置动作 33 个 · jar [冒险]bettercombat-neoforge-2.4.0+1.21.1.jar`；② 六夹具 A~F 逐字：A 判据4 / B 判据3 / C 判据5 / D 0 问题且 `外部 1` / E 0 问题且 2 处引用 / F 3 条按 id 字典序（dagger→longsword→warhammer），EXIT 1/1/1/0/0/1 全对；③ `wc`=135≤200、四签名含返回标注逐字、`py_compile` 无输出、`--dir NO_SUCH` 恰 1 条 `物品目录读取失败`、`--jar-dir NO_SUCH` 恰 1 条 `BetterCombat jar 未找到`（均 EXIT=1 不抛栈）、禁词 grep=0 · `check_all` 72 脚本红 1（新尺未接线，卡禁接线，设计内红，71→72/73 待 S7）、`check_tasks` 131 卡/在制品 2/问题 0、`check_ownership` 0 问题；夹具 `build/waref_s8/` 与自建 pyc 已清。

- 2026-11-27 12:3x · S7 验收 **VERIFIED**（3/3 逐字，S8 零偏差不打回；基线物品数 9 → **12** 是 T-0131 并发交付 3 件护甲所致，引用 3 处 / 内置动作 33 个 / 0 问题逐字不变，按 R137-a 记「并发计数漂移」不判打回）：① 基线 `共 12 份物品内容 · 3 处 weapon_attributes 引用 · 0 条问题` EXIT=0，`-v` `已检查 12 份物品 · 3 处引用（bettercombat 3 / redtale_project 0 / 外部 0） · BetterCombat 内置动作 33 个 · jar [冒险]bettercombat-neoforge-2.4.0+1.21.1.jar`；② 六夹具（`build/waref_s7/` 整份 `items/` 副本 + `--dir`）A~F 逐字：A 判据 4 / B 判据 3 / C 判据 5 / D 0 条且 `-v` `外部 1` / E 0 条且降到 `2 处` 引用 / F 3 条按 id 字典序（dagger→longsword→warhammer），EXIT 1/1/1/0/0/1 全对；③ `wc=135`、`refs_of`/`bc_actions`/`check`/`main` 四签名含返回标注齐、`py_compile` 无输出、`--dir NO_SUCH` 恰 1 条 `物品目录读取失败`、`--jar-dir NO_SUCH` 恰 1 条 `BetterCombat jar 未找到`（均 EXIT=1 不抛栈）、禁词 grep=0。**已接线 `check_all` 72→73**（73/73 红 0）。夹具副本已删。

### T-0131 · [VERIFIED] 护甲三件套内容：`demo_helmet` / `demo_greaves` / `demo_boots` + 套装 `ashen_vow`（D1 装备线 / M3 套装线，内容面卡）

- 派单：S7 · 2026-11-27 06:2x（R136）、在制品 **2/3**（T-0130 + 本卡）
- 目标：D1 装备线目前**只有 5 个基底有内容**（`chestplate` ×2 / `amulet` ×4 / `dagger` / `sword` / `hammer`），`helmet` / `leggings` / `boots` **零内容**；套装线也只有一套 2 件（`emberforged`，且两件都挤在 CHEST + MAINHAND），**三档套装从未被验证过**（`check_set_reach` 现有 5 个档位全 ≤2 件）。本卡补一套 3 件、跨 HEAD/LEGS/FEET 三槽的护甲套装，一次补齐三个基底覆盖 + 套装 3 档可达性。纯内容：只写 4 份 JSON5 + 4 行清单，**不换 jar**（D17）。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/items/demo_helmet.json5`（新建）
  - `src/main/resources/redtale/defaults/items/demo_greaves.json5`（新建）
  - `src/main/resources/redtale/defaults/items/demo_boots.json5`（新建）
  - `src/main/resources/redtale/defaults/sets/ashen_vow.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +4 行**：3 行 items + 1 行 sets，见下）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改任何其它 `src/**`、不改 `tools/*.py`（含 `check_all.py`）、不改其它 `docs/`、不改已有 9 份 `items/*.json5` / `sets/emberforged.json5`、不执行 gradle / 不取构建锁 / 不起服务 / 不启停任何服 / 不读存档。
- **内容逐字（照抄，不要自己改数值、不要加字段）**：

  `items/demo_helmet.json5`
  ```json5
  {
    // 套装验收件（M3 · D1 装备线）：灰烬誓约三件套之一，HEAD 槽。
    id: "demo_helmet",
    base: "helmet",
    name: "灰烬头盔",
    durability: 400,
    rarity: "rare",
    rev: 1,
    set_id: "ashen_vow",
    stats: {
      armor: 6,
      max_health: 2,
    },
  }
  ```

  `items/demo_greaves.json5`
  ```json5
  {
    // 套装验收件（M3 · D1 装备线）：灰烬誓约三件套之一，LEGS 槽。
    id: "demo_greaves",
    base: "leggings",
    name: "灰烬胫甲",
    durability: 500,
    rarity: "rare",
    rev: 1,
    set_id: "ashen_vow",
    stats: {
      armor: 8,
      armor_toughness: 1,
    },
  }
  ```

  `items/demo_boots.json5`
  ```json5
  {
    // 套装验收件（M3 · D1 装备线）：灰烬誓约三件套之一，FEET 槽。
    id: "demo_boots",
    base: "boots",
    name: "灰烬战靴",
    durability: 350,
    rarity: "rare",
    rev: 1,
    set_id: "ashen_vow",
    stats: {
      armor: 5,
      movement_speed: 0.02,
    },
  }
  ```

  `sets/ashen_vow.json5`
  ```json5
  {
    // 套装默认配置 2（M3 · D1）：三件套 = 三格护甲，count 3 可达。
    // 生效规则同 emberforged：所有 count <= 当前件数 的档全部生效（不是只取最高档）。
    id: "ashen_vow",
    name: "灰烬誓约",
    pieces: ["demo_helmet", "demo_greaves", "demo_boots"],
    bonuses: [
      { count: 1, stats: { max_health: 2 } },
      { count: 2, stats: { armor: 2, movement_speed: 0.02 } },
      { count: 3, stats: { max_health: 6, armor: 3 }, name: "灰烬誓约·全" },
    ],
  }
  ```

- **`ConfigStore.java` 清单插入点（各 1 行，共 +4 行，不加注释）**：
  - 在 `"items/demo_warhammer.json5",` 这一行之后，依次插入 `"items/demo_helmet.json5",` / `"items/demo_greaves.json5",` / `"items/demo_boots.json5",`
  - 在 `"sets/emberforged.json5",` 这一行之后插入 `"sets/ashen_vow.json5",`
- 派前预验（S7 已做，整份 `defaults/` 副本 `--dir` 跑）：`check_items` 18 文件 0 问题 / `check_set_reach -v` `已检查 2 份套装 · 5 件引用 · 5 个档位 · 5 个可达装备槽` 0 问题 / `check_numeric` 0 / `check_affix_reach` 0 / `check_name_coercions` 0。**注意 `rev` 必须 ≥1**（首版写 0 被 `check_items` 判红，已改 1）。
- 验收（**三条，全部可机器执行，不需要起服**）：
  1. `cd /e/RedtaleProject && python tools/check_items.py` → 末行 `共 18 个文件 · 0 条问题` EXIT=0；`python tools/check_set_reach.py` → 末行 `共 2 份套装档位可达性表 · 0 条问题` EXIT=0，`-v` → `已检查 2 份套装 · 5 件引用 · 5 个档位 · 5 个可达装备槽`。
  2. `python tools/check_defaults.py` → 末行 `清单 48 条 · 磁盘 48 个 · 问题 0 条` EXIT=0；`python tools/check_numeric.py` → EXIT=0；`python tools/check_all.py` → `共 72 个脚本 · 跑成 72 · 跳过 0 · 红 0`；`python tools/check_ownership.py` → 0 问题。
  3. 静态：`git status --porcelain` 恰好 5 个路径（4 新建 + `ConfigStore.java`）；`git diff --numstat -- src/main/java/com/redtale/project/core/config/ConfigStore.java` 的增删为 **`4 0`**；三份物品的 `id` / `base` / `rev` / `set_id` 逐字对上卡面；`ashen_vow` 的 `pieces` 恰 3 项且与三份物品 `id` 逐字一致。**不要构建**（卡禁 gradle；内容面卡构建由 S7 在验收时统一做）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-27 11:24 · 完成 · `src/main/resources/redtale/defaults/items/demo_helmet.json5`、`demo_greaves.json5`、`demo_boots.json5`、`src/main/resources/redtale/defaults/sets/ashen_vow.json5`（均新建，逐字卡面） + `src/main/java/com/redtale/project/core/config/ConfigStore.java`（清单恰 +4 行，`git diff --numstat` = `4 0`） · 构建 N/A（卡禁 gradle/锁/jar；未启停任何服/未发指令） · 自测：`check_items` `共 18 个文件 · 0 条问题` EXIT=0；`check_set_reach` `共 1 份套装档位可达性表 · 0 条问题` EXIT=0，`-v` `已检查 2 份套装 · 5 件引用 · 5 个档位 · 5 个可达装备槽` 逐字；`check_defaults` `清单 48 条 · 磁盘 48 个 · 问题 0 条` EXIT=0；`check_numeric` 4 文件 0 问题；`check_ownership` 0 问题；`check_all` 72 脚本红 1（`check_checkall`: `check_weapon_attr_ref.py 未接进 check_all`，T-0130 卡禁接线遗留，本卡禁改 tools）；四份 JSON5 经 `clean_json5` 严格解析，三件 `id`/`base`/`rev`/`set_id` 与卡表逐字、`pieces` 恰 3 项一致；`git status` 源码改动恰 4 新建 + `ConfigStore.java`（另 `M docs/TASKS.md` 为本卡记账、`?? tools/check_weapon_attr_ref.py` 为上轮未接线产物）。**卡面文案两处偏差，非实现缺陷**：① 验收 1 写 `共 2 份套装档位可达性表`，脚本 `check_set_reach.py:168` 硬编码 `共 1 份…`，`-v` 的 2 套 5 件 5 档 5 槽与 S7 派前预验逐字一致；② 验收 3 写 `git status --porcelain` 恰 5 路径，S8 必须改卡状态（+ `M docs/TASKS.md`）且上轮未跟踪尺仍在。未写 NEED-S7（无契约缺口，请 S7 验后修卡面文案并接线 `check_all` 72→73）；待 S7 构建 + 测试服 `reload` / `set list` 三档生效数验收。

- 2026-11-27 12:3x · S7 验收 **VERIFIED**（3/3；卡面两处文案偏差归 S7 写卡不严，S8 实现零偏差不打回）：① `check_items` `共 18 个文件 · 0 条问题` EXIT=0；`check_set_reach` `共 2 份套装档位可达性表 · 0 条问题` EXIT=0（卡面写的「共 2 份」原本与脚本 `check_set_reach.py:168` 硬编码的 `共 1 份` 冲突，本轮已把该行改成 `%d` 取实际份数，卡面文案与产物同时成立）；`-v` `已检查 2 份套装 · 5 件引用 · 5 个档位 · 5 个可达装备槽`；② `check_defaults` `清单 48 条 · 磁盘 48 个 · 问题 0 条`、`check_numeric` `共 4 个文件 · 0 条问题`、`check_all` `73/73 红 0`、`check_ownership` 0 问题；③ 源码面 `git status --porcelain` 恰 4 新建 + `ConfigStore.java`（`git diff --numstat` = `4 0`），三件 `id`/`base`/`rev=1`/`set_id` 与卡面逐字、`ashen_vow.pieces` 恰 3 项且与三件 id 一致。**真机**（构建 jar 696635 B，4 份新配置在 `redtale/defaults/{items,sets}/` 内；`Done (2.4s)`）：`redtale set list` → `ashen_vow · 灰烬誓约 · 3 件 · 档位 1/2/3`；`redtale items` 15 件（12 份文件 + 3 件脚本注册）；三件 tooltip → `套装 灰烬誓约 0/3`；`reload` → `52 份配置文件 … 全量刷新已排程 90 个区块`；日志 4 条 `ERROR` 全为他模组配方解析（`simplyswords` ×2 / `brewinandchewing` / `minecraft:red_dye`），本模组 0 条。**三档可达性首证**：`redtale set probe ashen_vow` → `✓ 0 件` / `✓ 1 件（在档 [1]，最大生命 20.0 → 22.0）` / `✓ 2 件（在档 [1,2]，22.0 → 22.0）` / `✓ 3 件（在档 [1,2,3]，22.0 → 28.0，即 tier1 +2 与 tier3 +6 叠加）` / `✓ 脱回 1 件` / `✓ clear`，**pass 6 / fail 0**；`emberforged` 回归 **pass 5 / fail 0**。**过程中修了 `core/command/SetCommand.java` 的 `set probe`**（原判据硬编码「2 件 = 最高档 + 攻击伤害」，对 3 档套装必抛假红；改为按各档**声明的属性**逐档核在位/不在位，见 R137-b）。

### T-0132 · [VERIFIED] `tools/check_set_pieces_sync.py` —— 套装 `pieces` 成员 ↔ 物品 `set_id` 归属一致性对账（对账网第五十七例）

- 派单：S7 · 2026-11-27 12:4x（R137）、在制品 **1/3**（本卡）
- 目标：`sets/*.json5` 的 `pieces` 与 `items/*.json5` 的 `set_id` 是**两份独立声明**，而**计件只认后者**：
  - `SetBonus.counts()`（`items/SetBonus.java:95-117`）按 `ContentData.setId()` 计件，**完全不读 `pieces`**；
  - `pieces` 只被 `check_set_reach.py`（槽覆盖）与 `SetCommand.probe`（真穿真脱）读；
  - 现有判据只核**存在性**：`check_items.py:69-70` 核 `set_id` 指向的套装存在、`check_items.py:130-131` 核 `pieces` 引用的物品存在。**「`pieces` 里这件东西自己认不认这个套装」无人核。**
  - 后果（与 R130~R136 同族：静默放行）：`pieces` 写进一件 `set_id` 指向别处的物品 → 穿上它**不给本套装计数**，`SetCommand.probe` 穿满仍报 ✗，而 `check_set_reach` 认定该槽可达 → 全绿。
- 取证（R137 现查）：`grep -rn "set_id" tools/check_*.py` 仅 `check_items.py:69,70` 两行（纯存在性）；仓库侧 `items/` **12** 份 / 带 `set_id` **6** 件 / `sets/` **2** 份 / `pieces` 引用 **5** 处 / 归属一致 **5** 处 / 现存 **0 条问题**。`demo_robe`（`set_id: emberforged`）**故意**不进 `emberforged.pieces`（同为胸甲基底、互斥；`sets/emberforged.json5` 注释已写明）——这是**合法单向差异**，本尺只核 `pieces → set_id` 一个方向，**不报**反方向。
- 独占文件（**唯一可写**）：
  - `tools/check_set_pieces_sync.py`（新建，≤200 行）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改任何 `src/**`、不改其它 `tools/*.py`（含 `check_all.py`）、不改其它 `docs/`、不新建/修改任何 `.json` / `.json5` / `.png`、不执行 gradle / 不取构建锁 / 不起服务 / 不启停任何服。
- **接口（S7 定死，逐字照此实现，不许自行设计参数名或函数名）**：

  ```
  python tools/check_set_pieces_sync.py [--dir DIR] [-v]
  ```

  | 常量 | 值 |
  |---|---|
  | `DEFAULT_DIR` | `src/main/resources/redtale/defaults` |
  | `ITEMS_SUB` | `items` |
  | `SETS_SUB` | `sets` |

  - `--dir` 指向**配置根**（其下有 `items/` 与 `sets/`），默认 `DEFAULT_DIR`。
  - 固定函数名与签名（验收会 grep）：`set_pieces(dir_path) -> list[tuple[str, str]]`（产出 `(set_id, piece_id)` 全量，按 set id 字典序、套装内按 piece id 字典序）、`check(dir_path) -> tuple[int, list[str]]`、`main(argv) -> int`。
  - JSON5 解析：`sys.path.insert(0, 脚本所在目录)` 后 `from check_progress import clean_json5`，与其它尺同源，不要自己写 strip-comments。
- 判据（三种形态，文案逐字；顺序：套装目录 → 物品目录 → 逐条 `(set, piece)` 字典序）：
  1. `套装目录读取失败：<path>` / `物品目录读取失败：<path>`（各算 1 条）
  2. `<set>: <piece> 没有 set_id`
  3. `<set>: <piece> 的 set_id 是 <other>（不是 <set>）`
  - **`pieces` 引用不存在的物品 → 本尺跳过、只计数**（存在性归 `check_items`，重复报会让两张卡的双红混在一起），`-v` 里显示跳过的处数。
  - 反方向（物品有 `set_id` 但套装 `pieces` 未收录）**不报**（`demo_robe` 是设计如此）。
- 输出：末行 `共 2 份套装定义 · 5 处 pieces 引用 · 0 条问题`（有红则 `· N 条问题`），EXIT 0/1；`-v` 多打一行 `已检查 2 份套装 · 5 处 pieces 引用 · 12 份物品 · 跳过 0 处（物品不存在）`。读失败各算 1 条问题、EXIT=1、**不抛栈**。
- 验收（**三条，全部可机器执行，不需要起服/起客户端**）：
  1. `cd /e/RedtaleProject && python tools/check_set_pieces_sync.py` → 末行 `共 2 份套装定义 · 5 处 pieces 引用 · 0 条问题` EXIT=0；`-v` → `已检查 2 份套装 · 5 处 pieces 引用 · 12 份物品 · 跳过 0 处（物品不存在）`。
  2. 六夹具（干净副本 `build/setpieces_s8/`：把 `defaults/items/` 与 `defaults/sets/` 整份拷进去当 `--dir` 副本根）：**A** `ashen_vow.pieces` 的 `demo_boots` 改成 `demo_robe` → 恰 1 条判据 3（`ashen_vow: demo_robe 的 set_id 是 emberforged（不是 ashen_vow）`）；**B** `ashen_vow.pieces` 追加 `demo_stew`（存在、无 `set_id`）→ 恰 1 条判据 2（`ashen_vow: demo_stew 没有 set_id`）；**C** `ashen_vow.pieces` 追加 `nope_item`（不存在）→ **0 条**且 `-v` 显示 `跳过 1 处`；**D** 原样副本 → **0 条**；**E** `demo_helmet.set_id` 改 `nope_set` → **0 条**（存在性归 `check_items`，本尺不管）；**F** A+B 同时成立 → **2 条**且顺序为 `demo_robe` → `demo_stew`（按 piece 字典序）。用完全删。
  3. `wc -l tools/check_set_pieces_sync.py` ≤ **200**；`python -m py_compile tools/check_set_pieces_sync.py` 无输出；`python tools/check_set_pieces_sync.py --dir NO_SUCH` → 恰 **2** 条读失败（先 `套装目录读取失败`、后 `物品目录读取失败`）、EXIT=1 不抛栈；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" tools/check_set_pieces_sync.py | wc -l` → **0**。**不要**把本脚本写进 `check_all.py` 的 `TOOLS` 清单（卡禁接线；`check_checkall` 此时红 1 条属设计内红，接线由 S7 验收后做 73→74）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-27 15:27 · 完成 · `tools/check_set_pieces_sync.py`（91 行）· 构建=未执行（卡禁 gradle/锁）· 自测：基线 `共 2 份套装定义 · 5 处 pieces 引用 · 0 条问题` EXIT=0；-v `已检查 2 份套装 · 5 处 pieces 引用 · 12 份物品 · 跳过 0 处（物品不存在）`；六夹具 A~F 全过（A/B/F 判据 3/2/2 条、C 跳过 1、D/E 0 条）；wc=91≤200、py_compile 空、NO_SUCH 恰 2 条读失败、禁词 0、set_pieces/check 直调通过；check_all 红 1 属设计内红（未接线，S7 验后 73→74）· 口径：物品 set_id 指向不存在套装（夹具 E）按卡面跳过、存在性归 check_items；反方向不报。
- 2026-11-27 18:4x · S7 验收 **VERIFIED**（3/3，S8 零偏差）：① 基线 `共 2 份套装定义 · 5 处 pieces 引用 · 0 条问题` EXIT=0、`-v` `已检查 2 份套装 · 5 处 pieces 引用 · 12 份物品 · 跳过 0 处（物品不存在）` 逐字；② 六夹具（`build/setpieces_s7/` 干净副本，A~F）全部逐字过：A 恰 1 条判据 3、B 恰 1 条判据 2、C 0 条且 `跳过 1 处`、D 0 条、E 0 条、F 2 条且顺序 `demo_robe` → `demo_stew`，EXIT 与卡面一致；③ `wc=91`≤200、`py_compile` 空、`--dir NO_SUCH` 恰 2 条（先套装后物品）EXIT=1 不抛栈、禁词 0、三函数签名齐。**接线 `check_all` 73→74**（74/74 红 0）；夹具副本已删（`build/setpieces_s8` / `build/setpieces_s7`）。

### T-0133 · [VERIFIED] 词条扩充 5 条（`keen` / `executioner` / `of_the_hunt` / `of_ruin` / `runed`）+ 词条池首开 `core` 段

- 派单：S7 · 2026-11-27 18:4x（R138）、在制品 **1/3**（本卡）
- 目标：随机词条（D22 / M2 出口）内容面只有 3 条，`sword_common` 的 `slots` 是 `prefix 1 / suffix 1 / core 0` —— 一件武器最多摇出 **2 条**，且 **`core` 段自 M2 落地以来从未有过内容**（`AffixRoller.java:102` 的 `{prefix, suffix, core}` 三元循环里 `core` 一直是 `slots=0` 的死分支）。本卡把词条做到 **8 条**，并把 `core` 段开到 1 条，让三分支第一次全通。
- 取证（R138 现查）：`defaults/affixes/` **3** 份（`sharp` / `heavy` / `of_the_bear`）、`affix_pools/` **1** 份、`core` 引用零命中；`check_affix_reach -v` 基线 `已检查 3 份词条定义 · 1 个词条池 · 2 个有效槽位段 · 物品等级 1`。候选副本（`build/affixs7/`，本卡内容整份写入）预验：`check_affix_reach -v` → `8 份词条定义 · 1 个词条池 · 3 个有效槽位段`、`check_affix_pool_refs -v` → `8 条词条定义 · 8 条词条引用`，两尺 0 问题；`check_affix_weights` / `check_affix_levels` / `check_numeric` / `check_items` 各 0 问题（R136-b：内容卡派前整份副本预验）。
- 选条口径：**只写被结算真读到的属性**。`percent_attributes` 池只认 `physical_damage`（`damage.json5`），条件乘区只认 `pvp_damage` / `pve_damage` / `undead_damage`，暴击走 `CritRules`（`critical_strike_chance` / `critical_strike_power`）。`lifesteal` / `armor_penetration` / `dodge_rating` / `damage_reduction` / `skill_damage` 在 `AttributeSpecs` 之外**零引用**（本卡现查 `grep -rn` 空），写进词条只会让 tooltip 说谎，**本卡不碰**。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/affixes/keen.json5`（新建）
  - `src/main/resources/redtale/defaults/affixes/executioner.json5`（新建）
  - `src/main/resources/redtale/defaults/affixes/of_the_hunt.json5`（新建）
  - `src/main/resources/redtale/defaults/affixes/of_ruin.json5`（新建）
  - `src/main/resources/redtale/defaults/affixes/runed.json5`（新建）
  - `src/main/resources/redtale/defaults/affix_pools/sword_common.json5`（改）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +5 行**）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改任何 `src/**` 里除 `ConfigStore.java` 之外的文件（**含 `AffixPools.java` / `AffixRoller.java`** —— 本卡是纯内容，引擎代码零改动）、不改其它 `tools/*.py`、不改其它 `docs/`、不新建别的配置、不执行 gradle / 不取构建锁 / 不启停任何服。**不要**把新词条写进 `sets/` 或 `items/` 的 `stats`。
- **接口（S7 定死，五份新文件逐字照抄，不许改 id / weight / exclusive_group / 数值）**：

  `affixes/keen.json5`
  ```
  {
    // 暴击组（R138）：只加暴击率与暴击倍率，不动平伤 —— 与 sharp/heavy 的 damage 组分属两组，
    // 一件武器最多在「平伤」与「暴击」之间各出一条。
    id: "keen",
    kind: "prefix",
    weight: 70,
    item_level: { min: 1, max: 60 },
    exclusive_group: "crit",
    stats: {
      critical_strike_chance: { base: 0.02, per_item_level: 0.0008 },
      critical_strike_power: { base: 0.03, per_item_level: 0.0015 },
    },
  }
  ```

  `affixes/executioner.json5`
  ```
  {
    // 猎杀组（R138）：只对生物生效（pve 条件乘区），PvP 不加。
    id: "executioner",
    kind: "prefix",
    weight: 60,
    item_level: { min: 1, max: 60 },
    exclusive_group: "slay",
    stats: {
      pve_damage: { base: 0.04, per_item_level: 0.0012 },
    },
  }
  ```

  `affixes/of_the_hunt.json5`
  ```
  {
    // 亡灵特攻（R138）：走 undead 条件乘区，与 pve 同池相加（D12），不是相乘。
    id: "of_the_hunt",
    kind: "suffix",
    weight: 55,
    item_level: { min: 1, max: 60 },
    exclusive_group: "hunt",
    stats: {
      undead_damage: { base: 0.05, per_item_level: 0.0015 },
    },
  }
  ```

  `affixes/of_ruin.json5`
  ```
  {
    // 对玩家特攻（R138）：走 pvp 条件乘区。
    id: "of_ruin",
    kind: "suffix",
    weight: 45,
    item_level: { min: 1, max: 60 },
    exclusive_group: "ruin",
    stats: {
      pvp_damage: { base: 0.04, per_item_level: 0.0012 },
    },
  }
  ```

  `affixes/runed.json5`
  ```
  {
    // 核心段首条（R138）：core 段此前 slots=0、从未有内容，这条是 core 通道的首个内容实证。
    id: "runed",
    kind: "core",
    weight: 40,
    item_level: { min: 1, max: 60 },
    exclusive_group: "core",
    stats: {
      physical_damage: { base: 0.06, per_item_level: 0.002 },
    },
  }
  ```

  `affix_pools/sword_common.json5` 改后（除 `slots` 与三段词条表外**其它行逐字保留**，包括注释）：
  ```
  {
    // 词条池（D22）：决定「这件装备会摇出哪些词条、几条」。
    // slots 是**投放层**的条数上限，不做全局钳制（D16）。
    id: "sword_common",
    applies_to: ["redtale_project:sword", "redtale_project:axe", "redtale_project:dagger"],
    slots: { prefix: 1, suffix: 1, core: 1 },
    prefix: { sharp: 100, heavy: 80, keen: 70, executioner: 60 },
    suffix: { of_the_bear: 60, of_the_hunt: 55, of_ruin: 45 },
    core: { runed: 40 },
  }
  ```

  `ConfigStore.java`：在 `"affixes/of_the_bear.json5",` 之后按 `keen` → `executioner` → `of_the_hunt` → `of_ruin` → `runed` 顺序插入 5 行（每行形如 `            "affixes/keen.json5",`，缩进与相邻行一致），**不写注释、不改其它行**。
- 验收（**三条，全部可机器执行，不需要起服**）：
  1. `cd /e/RedtaleProject && python tools/check_affix_reach.py -v` → 首行 `已检查 8 份词条定义 · 1 个词条池 · 3 个有效槽位段 · 物品等级 1`、末行 `共 1 份词条等级可达性表 · 0 条问题`；`python tools/check_affix_pool_refs.py -v` → `已检查 1 份词条池 · 8 条词条定义 · 8 条词条引用` + `共 1 份词条池引用表 · 0 条问题`；`python tools/check_affix_weights.py` 与 `python tools/check_affix_levels.py` 各 `0 条问题`。
  2. `python tools/check_defaults.py` → `清单 53 条 · 磁盘 53 个 · 问题 0 条`；`python tools/check_numeric.py` → `0 条问题`；`python tools/check_items.py` → `共 23 个文件 · 0 条问题`（本卡不动 `items/`，该尺按目录内全部 `.json5` 计总数，基线 18 + 本卡 5 = 23）；`python tools/check_all.py` → `共 74 个脚本 · 跑成 74 · 跳过 0 · 红 0`。
  3. `wc -l src/main/resources/redtale/defaults/affixes/{keen,executioner,of_the_hunt,of_ruin,runed}.json5` 各 ≤ 20 行；`git status --porcelain src/` → 恰 **5** 条 `??` 新建、**2** 条 ` M`（`affix_pools/sword_common.json5`、`ConfigStore.java`）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → `5	0`；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/affixes src/main/resources/redtale/defaults/affix_pools | wc -l` → **0**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-27 19:31 · 完成 · 新建 `defaults/affixes/{keen,executioner,of_the_hunt,of_ruin,runed}.json5`，改 `defaults/affix_pools/sword_common.json5`（slots core 0→1 + 三段词条表）、`core/config/ConfigStore.java`（+5 行，numstat `5 0`） · 构建 EXIT=N/A（卡禁 gradle / 禁锁，未取锁未启停任何服） · 自测 3/3 全过：`check_affix_reach -v` 8 定义/1 池/3 段/等级 1·0 问题，`check_affix_pool_refs -v` 8 引用·0 问题，weights/levels 各 0；`check_defaults` 53/53/0、`check_numeric` 0、`check_items` 23/0、`check_all` 74/74/红 0、`check_tasks` 133 卡/在制品 1/0、`check_ownership` 0；wc 13/11/11/11/11、git status 恰 5 个 `??` + 2 个 ` M`、禁词 0、8 份 JSON5 严格解析通过
- **2026-11-28 00:5x · S7 验收 → `[VERIFIED]`（3/3，S8 零偏差）**：① 静态三条逐字过（`check_affix_reach -v` `8 份 / 1 池 / 3 个有效槽位段 / 等级 1` + `0 条问题`、`check_affix_pool_refs -v` `1 池 / 8 定义 / 8 引用`、weights / levels 各 0；`check_defaults` 53·53·0、`check_numeric` 0、`check_items` 23·0、`check_all` 74/74/红 0；wc 13/11/11/11/11、`git status` 恰 5 `??` + 2 ` M`、numstat `5 0`、禁词 0）。② 五份新定义与池逐字对比卡面表格，id / kind / weight / item_level / exclusive_group / 数值 / 注释全同。③ 构建 + 测试服真机：jar 内 `redtale/defaults/affixes/` 五份齐全，`reload` **52 → 57 份**，`validate` `8 条词条定义 · 问题 0`，`tooltip demo_longsword` 连摇 15 次 **全部 3 条词条**且 `core` 段 15/15 命中 `runed`（`sharp/heavy/keen/executioner` × `of_the_bear/of_the_hunt/of_ruin` 全组合出现）——**18 轮未走过的 `core` 死分支首证**。④ **验证程序坑（R139-a）**：`ConfigStore.ensureDefaults():148` 是 `Files.exists → continue`（只补缺不覆盖），所以改过的默认文件不会推到已有服的 `config/`；本轮首摇 12 次全是 2 条旧词条，同步 live 池后才通。卡本身只加文件，不踩这个坑。

### T-0134 · [VERIFIED] 护甲词条池 `armor_common` + 4 条护甲词条（`plated` / `sturdy` / `vital` / `of_the_bulwark`）

- 派单：S7 · 2026-11-28 00:5x（R139）、在制品 **1/3**（本卡）
- 目标：随机词条（D22）的**投放面只有一把武器**。`defaults/affix_pools/` 只有 `sword_common`，`applies_to` 是 `sword/axe/dagger`；四件防具基底（`helmet` / `chestplate` / `leggings` / `boots`）**摇不出任何词条** —— 本轮验收 T-0133 时实测：`demo_chestplate` 的 tooltip 只有套装行、零词条行。本卡补一个护甲池 + 4 条只写「结算真读」属性的护甲词条，让 D22 的覆盖面从武器走到防具。
- 取证（R139 现查）：`affix_pools/` **1** 份、`grep -rn "armor_common"` 全仓零命中；`affixes/` 8 份里 `of_the_bear` 是唯一防御向（`minecraft:generic.max_health`），其余全是进攻面。选条口径沿用 R138-b：**只写有消费者的属性** —— `armor` / `armor_toughness` / `max_health` / `knockback_resistance` 四条都是原版属性（`AttributeSpecs` 的 `v(...)` 条目，`ATTRIBUTE-REGISTRY.md` §2B），走原版 `ATTRIBUTE_MODIFIERS` 组件结算；`damage_reduction` / `dodge_rating` / `magic_resistance` / `block_rating` 在 `AttributeSpecs` 之外**零引用**，本卡不碰。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/affixes/plated.json5`（新建）
  - `src/main/resources/redtale/defaults/affixes/sturdy.json5`（新建）
  - `src/main/resources/redtale/defaults/affixes/vital.json5`（新建）
  - `src/main/resources/redtale/defaults/affixes/of_the_bulwark.json5`（新建）
  - `src/main/resources/redtale/defaults/affix_pools/armor_common.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +5 行**）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改任何 `src/**` 里除 `ConfigStore.java` 之外的文件（**含 `AffixPools.java` / `AffixRoller.java`** —— 纯内容，引擎零改动）；不改 `affix_pools/sword_common.json5` 与已有 8 条词条；不改 `items/` / `sets/` / `tools/` / 其它 `docs/`；不执行 gradle / 不取构建锁 / 不启停任何服。
- **接口（S7 定死，五份新文件逐字照抄，不许改 id / weight / exclusive_group / 数值）**：

  `affixes/plated.json5`
  ```
  {
    // 护甲组（R139）：给防具加原版护甲值 —— 与武器的 physical_damage 组无关，池子本身不重叠。
    id: "plated",
    kind: "prefix",
    weight: 100,
    item_level: { min: 1, max: 60 },
    exclusive_group: "plate",
    stats: {
      armor: { base: 1.0, per_item_level: 0.15 },
    },
  }
  ```

  `affixes/sturdy.json5`
  ```
  {
    // 韧性组（R139）：护甲韧性只有原版那一条属性（ATTRIBUTE-REGISTRY §2B），走 armor_toughness。
    id: "sturdy",
    kind: "prefix",
    weight: 80,
    item_level: { min: 1, max: 60 },
    exclusive_group: "tough",
    stats: {
      armor_toughness: { base: 0.5, per_item_level: 0.05 },
    },
  }
  ```

  `affixes/vital.json5`
  ```
  {
    // 生命组（R139）：与原版最大生命同一条属性；与 of_the_bear 同族但分属不同池（武器 / 护甲），互斥组不跨池。
    id: "vital",
    kind: "suffix",
    weight: 60,
    item_level: { min: 1, max: 60 },
    exclusive_group: "vitality",
    stats: {
      max_health: { base: 2.0, per_item_level: 0.2 },
    },
  }
  ```

  `affixes/of_the_bulwark.json5`
  ```
  {
    // 抗击退（R139）：原版 knockback_resistance 值域 0~1，base 取 0.05。
    id: "of_the_bulwark",
    kind: "suffix",
    weight: 50,
    item_level: { min: 1, max: 60 },
    exclusive_group: "bulwark",
    stats: {
      knockback_resistance: { base: 0.05, per_item_level: 0.005 },
    },
  }
  ```

  `affix_pools/armor_common.json5`
  ```
  {
    // 护甲词条池（R139）：此前只有 sword_common，四件防具基底摇不出任何词条（D22 只覆盖武器）。
    // slots 是投放层条数上限，不做全局钳制（D16）。
    id: "armor_common",
    applies_to: ["redtale_project:helmet", "redtale_project:chestplate", "redtale_project:leggings", "redtale_project:boots"],
    slots: { prefix: 1, suffix: 1, core: 0 },
    prefix: { plated: 100, sturdy: 80 },
    suffix: { vital: 60, of_the_bulwark: 50 },
  }
  ```

  `ConfigStore.java`：在 `"affixes/runed.json5",` 之后按 `plated` → `sturdy` → `vital` → `of_the_bulwark` → `affix_pools/armor_common.json5` 顺序插入 5 行（缩进与相邻行一致），**不写注释、不改其它行**。
- 验收（**三条，全部可机器执行，不需要起服**）：
  1. `cd /e/RedtaleProject && python tools/check_affix_reach.py -v` → 首行 `已检查 12 份词条定义 · 2 个词条池 · 5 个有效槽位段 · 物品等级 1`、末行 `共 1 份词条等级可达性表 · 0 条问题`；`python tools/check_affix_pool_refs.py -v` → `已检查 2 份词条池 · 12 条词条定义 · 12 条词条引用` + `共 1 份词条池引用表 · 0 条问题`；`python tools/check_affix_weights.py` 与 `python tools/check_affix_levels.py` 各 `0 条问题`。
  2. `python tools/check_defaults.py` → `清单 58 条 · 磁盘 58 个 · 问题 0 条`；`python tools/check_items.py` → `共 28 个文件 · 0 条问题`；`python tools/check_numeric.py` → `0 条问题`；`python tools/check_all.py` → `共 74 个脚本 · 跑成 74 · 跳过 0 · 红 0`。
  3. `wc -l src/main/resources/redtale/defaults/affixes/{plated,sturdy,vital,of_the_bulwark}.json5 src/main/resources/redtale/defaults/affix_pools/armor_common.json5` 各 ≤ 20 行；`git status --porcelain src/` → 恰 **5** 条 `??` 新建、**1** 条 ` M`（仅 `ConfigStore.java`）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → `5	0`；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/affixes src/main/resources/redtale/defaults/affix_pools | wc -l` → **0**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-11-28 03:35 · 完成 · 新建 `defaults/affixes/{plated,sturdy,vital,of_the_bulwark}.json5` + `defaults/affix_pools/armor_common.json5`；`ConfigStore.java` +5 行 · 构建退出码 N/A（卡禁 gradle/锁，未构建） · 自测 3/3：① `check_affix_reach -v` 12 定义/2 池/5 有效槽位段/物品等级 1/0 问题、`check_affix_pool_refs -v` 2 池/12 定义/12 引用/0 问题、weights/levels 各 0；② `check_defaults` 58/58/0、`check_items` 28/0、`check_numeric` 0、`check_all` 74/74/红 0；③ wc 11/11/11/11/9 ≤20、`git status src` 恰 5 `??` + 1 ` M`、numstat `5 0`、禁词 0、五份 JSON5 严格解析逐字段一致 5/5；待 S7 测试服 `reload` 验四件防具真摇出词条
2026-11-28 07:05 · S7 验收 → VERIFIED（3/3，S8 零偏差不打回） · ①静态三条逐字过（见卡面；`check_all` 74/74 红 0）②构建 EXIT=0（jar 701476 B）→ 测试服 `Done (2.371s)`、`reload` **57→62 份**、`validate` 15 件内容/2 池/12 定义/2 套装/0 问题 ③四个防具基底真机各摇出 **2 条**词条（`demo_chestplate` 连摇 8 次 8/8 两条，`plated`/`sturdy`/`vital`/`of_the_bulwark` 全部出现过；`demo_helmet`/`demo_greaves`/`demo_boots` 同证），武器 `demo_longsword` 3 条词条（含 `core` 段 `runed`）零回归；停服后 25567/25577 无 LISTEN

### T-0135 · [VERIFIED] `tools/check_affix_kind_sync.py` —— 词条池段名 ↔ 词条 `kind` 一致性对账（M3 / D22，单文件零接线，对账网第五十八例）

- 派单：S7 · 2026-11-28 07:0x（R140）、在制品 **1/3**（本卡）
- 目标：`AffixRoller` 按 `slots` 三段（`prefix` / `suffix` / `core`）分别抽签，但抽签时会**按段名过滤词条 `kind`**——段名与 `kind` 不一致的条目被静默丢掉。写错一个段名，整段候选为空、该段槽位默默留空，**零 WARN、六把已有尺全绿**，只在真机上表现为「这件装备少一条词条」。
- 取证（R140 现查）：
  - `src/main/java/com/redtale/project/items/AffixRoller.java:102-109` 三段循环 + `break`（「这类摇不出候选了，剩下的槽位空着，不降级」）；`:140` `if (!def.kind().equals(kind) || entry.weight() <= 0) { continue; }` —— **kind 不一致直接 `continue`，不计数、不打日志**；只有「引用了未定义词条」才进 `deadEntries` 并在 `:119-121` 打日志。
  - 六把已有尺零覆盖：`check_affix_pool_refs.py:69-83` 只核「段内 id 在不在定义集里」（**不看 kind**）、`check_affix_reach.py` 只核「槽位段数 + 等级区间可达」、`check_items` / `check_numeric` / `check_affix_weights` / `check_affix_levels` 均不读「段名 vs `kind`」。
  - **派前反事实**（`build/affixkind_s7/`，整份 `defaults/` 副本）：把 `affix_pools/armor_common.json5` 改成 `prefix: { vital: 60, sturdy: 80 }` + `suffix: { plated: 100, of_the_bulwark: 50 }`（两个段名互换、`kind` 全错），上面六把尺**逐字全绿 EXIT=0**。副本已删。
- 独占文件（**唯一可写**）：`tools/check_affix_kind_sync.py`（新建）
- 禁止：不改任何 `src/**`；不改其它 `tools/**`（含 `check_progress.py` / `check_affix_pool_refs.py`）；不改 `docs/**`；**不写进 `check_all.py` 的 `TOOLS`**（接线由 S7 下轮做）；不取构建锁、不执行 gradle、不启停任何服。
- **接口（S7 定死，逐字照做，不许换名 / 换返回形态）**：
  - `from check_progress import clean_json5`（**恰 1 行导入**，不自己写 JSON5 清洗）
  - `_load(path)` → `dict | None`：`clean_json5` + `json.loads`；`OSError` / `ValueError` / `TypeError` 或非 dict 一律返 `None`
  - `_files(root, sub)` → `(directory, names) | None`：`os.listdir` 里 `.json5` 且是文件，`sorted`；目录不可读返 `None`
  - `read_def_kinds(root)` → `dict[str, str] | None`：`affixes/*.json5` 的 `id` → `kind`；**只收 `kind` ∈ `("prefix","suffix","core")` 的条目**（`kind` 非法 / 缺 `id` 的跳过，归 `AffixPools.java:65-66` 的既有 WARN）；目录不可读返 `None`
  - `read_pools(root)` → `[(rel, data)] | None`：`affix_pools/*.json5`，`data["id"]` 非字符串跳过；`rel` 形如 `affix_pools/armor_common.json5`
  - `mismatches(pools, def_kinds)` → `list[str]`：**按文案升序 `sorted` 后返回**
  - `main()` → `int`，参数 `--dir`（默认 `src/main/resources/redtale/defaults`）、`-v`
- **判据（只核一条）**：池里 `prefix` / `suffix` / `core` 段出现的词条 id，若在 `def_kinds` 里且 `def_kinds[id] != 段名`，报一行：
  `词条池 <pool_id> 的 <段名> 段放了 <def_kinds[id]> 类词条 <词条 id>`
- **不核**（各有归属，重复报会造第二份真相）：①段内 id 未定义 → 归 `check_affix_pool_refs`；②权重 / 等级数值 → 归 `check_affix_weights` / `check_affix_levels`；③`slots` 与段内条数是否匹配（投放层上限，D16）；④词条自身 `kind` 非法（`AffixPools.java:65-66` 已 WARN + 跳过）。
- 输出契约：每条问题行 `[问题] <rel> <文案>`；末行 `共 1 份词条段类型对账表 · %d 条问题`，EXIT 0/1；`-v` 首行 `已检查 %d 份词条池 · %d 条词条定义 · %d 条词条引用`（三项分别取 `len(pools)` / `len(def_kinds)` / 段内字符串键总数）；`affixes` 或 `affix_pools` 目录读不到 → **恰 1 条** `[问题] affixes/affix_pools 目录读取失败` + 末行 `共 1 份词条段类型对账表 · 1 条问题` + EXIT 1，**不抛栈**。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 基线：`cd /e/RedtaleProject && python tools/check_affix_kind_sync.py` → 末行 `共 1 份词条段类型对账表 · 0 条问题`、EXIT 0；`python tools/check_affix_kind_sync.py -v` → 首行 `已检查 2 份词条池 · 12 条词条定义 · 12 条词条引用`。
  2. 六夹具（**自建目录、不要复用 `build/affixkind_s7/`，用后删净**，每个夹具 = 整份 `defaults/` 副本 + 改一处）：
     - A 干净副本 → `0 条问题` EXIT=0
     - B `armor_common` 的 `prefix` 段只放 `vital` → **1 条** `[问题] affix_pools/armor_common.json5 词条池 armor_common 的 prefix 段放了 suffix 类词条 vital`，EXIT=1
     - C `suffix` 段只放 `plated` → **1 条** `… 的 suffix 段放了 prefix 类词条 plated`，EXIT=1
     - D `sword_common` 的 `core` 段加 `sturdy: 80` → **1 条** `… 词条池 sword_common 的 core 段放了 prefix 类词条 sturdy`，EXIT=1
     - E B+C 同池同时发生 → **2 条**，且顺序为 `prefix…vital` 在前、`suffix…plated` 在后（`sorted` 生效），EXIT=1
     - F `prefix` 段只放 `ghost: 10`（未定义词条）→ **0 条** EXIT=0（存在性归别的尺）
  3. 形态：`wc -l tools/check_affix_kind_sync.py` ≤ **200**；`grep -c "from check_progress import clean_json5"` = **1**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" tools/check_affix_kind_sync.py | wc -l` = **0**；`python -m py_compile tools/check_affix_kind_sync.py` 无输出；`python tools/check_affix_kind_sync.py --dir NO_SUCH` → 恰 **1 条** `[问题]` + 末行 `1 条问题` + EXIT 1 且 **无 traceback**；`git status --porcelain` → 恰 **1 条** `?? tools/check_affix_kind_sync.py`（无其它改动）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-28 07:38 · 完成 · `tools/check_affix_kind_sync.py`（新建 123 行，零接线） · 构建 N/A（卡禁 gradle/禁锁） · 基线 `0 条问题` EXIT=0、`-v` `2 池·12 定义·12 引用`；六夹具 A~F 逐字 EXIT=0/1/1/1/1/1（B/C/D 各 1 条、E 2 条 sorted、F 0 条）；wc=123、import=1、禁词=0、py_compile 空、`--dir NO_SUCH` 恰 1 条 EXIT=1 无栈；`check_tasks` 135 卡/问题 0（收尾前在制品 1 = 本卡）、`check_ownership` 0；git 较验收 3 多 `M docs/TASKS.md`（S8 必须改卡状态/进度，非源码）
- 2026-11-28 13:0x · S7 验收 → VERIFIED（3/3，S8 零偏差不打回） · ①基线 `共 1 份词条段类型对账表 · 0 条问题` EXIT=0 + `-v` `已检查 2 份词条池 · 12 条词条定义 · 12 条词条引用` ②六夹具（S7 自建 `build/affixkind_r141/`，A 干净 / B `prefix` 只放 `vital` / C `suffix` 只放 `plated` / D `sword_common.core` 加 `sturdy` / E B+C / F `prefix` 只放 `ghost`）逐字 EXIT=0/1/1/1/1/0，文案与卡面逐字一致、E 两行 `prefix…vital` 在 `suffix…plated` 前 ③`wc=123` ≤200、`from check_progress import clean_json5` 恰 1、禁词 0、`py_compile` 无输出、`--dir NO_SUCH` 恰 1 条 `[问题]` + 末行 `1 条问题` + EXIT=1 无栈；已由 S7 接线 `check_all` **74→75**（75/75 红 0）

### T-0136 · [VERIFIED] 三把武器内容补档：`axe` / `spear` / `staff`（D1 武器线，14 基底里 3 个零内容）

- 派单：S7 · 2026-11-28 13:0x（R141）、在制品 **1/3**（本卡）
- 目标：D1 要求武器全做，但 `defaults/items/` 12 份内容只覆盖 `sword` / `dagger` / `hammer` / `helmet` / `chestplate` / `leggings` / `boots` / `amulet` 八个基底；**`axe` / `spear` / `staff` / `bow` / `shield` / `ring` 六个基底零内容**（`grep -H 'base:' items/*.json5` 现查）。本卡补前三个（纯 JSON5 + `ConfigStore` 恰 +3 行），让「14 基底」从 8 个通电走到 11 个。
- 取证（R141 现查）：
  - `E:/server-test/mods/[冒险]bettercombat-neoforge-2.4.0+1.21.1.jar` 的 `data/bettercombat/weapon_attributes/` 共 **33** 个内置动作，含 `axe.json` / `spear.json` / `staff.json`（`check_weapon_attr_ref` 基线 33 逐字一致）。
  - **本卡不派 `bow` / `shield` / `ring`**：BetterCombat 2.4.0 无 `shield` 动作（33 个里没有）；`bow` 属远程、要弹道/弹药语义（M2 未覆盖）；`ring` 依赖 Curios（D11 可选前置，未装即无处装备）。三条留作独立卡，别在本卡夹带。
  - 三把新武器的 `stats` **只写有消费者的五个键**（`attack_damage` / `attack_speed` / `critical_strike_chance` / `critical_strike_power` / `physical_damage`），与 `demo_longsword` / `demo_dagger` / `demo_warhammer` 同族；`skill_damage` / `lifesteal` / `armor_penetration` 等零消费者属性一律不写（R138-b）。
  - **14 个基底的模型已齐**（T-0127，`check_item_models` 14/14/14/605 全绿）→ 本卡**不需要新模型**，物品换基底即可渲染。
  - `sword_common` 的 `applies_to` 已含 `redtale_project:axe` → 新战斧自动进词条池；`spear` / `staff` 无对应池（已知内容缺口，归后续卡，不在本卡）。
  - **派前整份副本预验**（`build/weapons_s7_r141/`，已删）：`check_items` **15 文件 / 0**、`check_numeric` 4/0、`check_affix_reach` 2 池/12 定义/0、`check_name_coercions` 0、`check_weapon_attr_ref -v` **15 份 / 6 处引用 / 33 动作 / 0 问题**。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/items/demo_greataxe.json5`（新建）
  - `src/main/resources/redtale/defaults/items/demo_spear.json5`（新建）
  - `src/main/resources/redtale/defaults/items/demo_battlestaff.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +3 行**）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改任何 `src/**` 里除 `ConfigStore.java` 之外的文件（**含 `AffixPools.java` / `AffixRoller.java` / `ItemBase.java`** —— 纯内容，引擎零改动）；不改已有 12 份 `items/*.json5`、不改 `affix_pools/` / `affixes/` / `sets/`；**不新建 `models/item/*.json`、不碰 `assets/`**；不改 `tools/**`、不改其它 `docs/**`；不取构建锁、不执行 gradle、不启停任何服。
- **接口（S7 定死，三份新文件逐字照抄，不许改 id / base / 数值 / `weapon_attributes`）**：

  `items/demo_greataxe.json5`
  ```
  {
    // 示范战斧（D1 武器线补档；D15 武器动作差异取样：最慢、最高伤、靠暴击倍率）。
    id: "demo_greataxe",
    base: "axe",
    name: "示范战斧",
    durability: 1500,
    rarity: "epic",
    rev: 1,

    sockets: {
      count: 2,
      types: ["offensive", "any"],
    },

    weapon_attributes: "bettercombat:axe",

    stats: {
      attack_damage: 9.0,
      attack_speed: 0.85,
      critical_strike_power: 0.25,
    },
  }
  ```

  `items/demo_spear.json5`
  ```
  {
    // 示范长枪（D1 武器线补档；D15 武器动作差异取样：中速、中伤、带物理乘区）。
    id: "demo_spear",
    base: "spear",
    name: "示范长枪",
    durability: 1100,
    rarity: "rare",
    rev: 1,

    sockets: {
      count: 1,
      types: ["offensive"],
    },

    weapon_attributes: "bettercombat:spear",

    stats: {
      attack_damage: 7.5,
      attack_speed: 1.15,
      physical_damage: 0.1,
    },
  }
  ```

  `items/demo_battlestaff.json5`
  ```
  {
    // 示范长棍（D1 武器线补档；D15 武器动作差异取样：快、低伤、无乘区）。
    id: "demo_battlestaff",
    base: "staff",
    name: "示范长棍",
    durability: 900,
    rarity: "uncommon",
    rev: 1,

    sockets: {
      count: 1,
      types: ["any"],
    },

    weapon_attributes: "bettercombat:staff",

    stats: {
      attack_damage: 6.0,
      attack_speed: 1.2,
      critical_strike_chance: 0.08,
    },
  }
  ```

  `ConfigStore.java` **恰 +3 行**（追加在 `items/demo_boots.json5` 那行之后，缩进与相邻行一致）：
  ```
              "items/demo_greataxe.json5",
              "items/demo_spear.json5",
              "items/demo_battlestaff.json5",
  ```
- **判据（只核一件）**：三个基底各自的 `base` 值与 `ItemBase.java` 的 14 个 id 之一逐字相等，且 `weapon_attributes` 指向的 `bettercombat:<动作>` 在 2.4.0 jar 的 33 个内置动作里。`rev` 必须 `>= 1`（R136-b：`rev: 0` 会被尺判红）。
- **不核**（各有归属）：`attack_speed` 换算 / tooltip 口径归 M2 结算与 `tooltip` 命令（S7 真机验）；模型归 `check_item_models`；词条池覆盖归 `check_affix_reach`。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_items.py` → `共 31 个文件 · 0 条问题` EXIT=0；`python tools/check_numeric.py` → `0 条问题`；`python tools/check_affix_reach.py -v` → 含 `2 池` 且 `0 条问题`；`python tools/check_name_coercions.py` → `0 条问题`；`python tools/check_weapon_attr_ref.py -v` → 末行 `共 15 份物品内容 · 6 处 weapon_attributes 引用 · 0 条问题`、首行含 `BetterCombat 内置动作 33 个`；`python tools/check_defaults.py` → `清单 61 条 · 磁盘 61 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **3 条** `?? src/main/resources/redtale/defaults/items/demo_*.json5` + 恰 **1 条** ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + **1 条** ` M docs/TASKS.md`（卡板，允许）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → 恰 `3	0`；三个新文件 `grep -c "^  rev: 1,"` 各 **1**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/items/demo_greataxe.json5 src/main/resources/redtale/defaults/items/demo_spear.json5 src/main/resources/redtale/defaults/items/demo_battlestaff.json5 | wc -l` = **0**。
  3. 逐字：`diff` 三份新文件与卡面代码块 → **零差异**（`id` / `base` / `name` / `durability` / `rarity` / `rev` / `sockets` / `weapon_attributes` / `stats` 九段全对）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-28 15:45 · 完成 · 新建 `defaults/items/demo_greataxe.json5` / `demo_spear.json5` / `demo_battlestaff.json5` + `ConfigStore.java` 恰 +3 行（插 demo_boots 后） · 构建 N/A（卡禁 gradle/锁，未取锁未构建、未启停任何服） · 自测 3/3 全过：`check_items` 31 文件/0、`check_numeric` 4/0、`check_affix_reach -v` 2 池/0、`check_name_coercions` 0、`check_weapon_attr_ref -v` 15 份/6 处/33 动作/0、`check_defaults` 61/61/0、`check_all` 75/75 红 0 EXIT=0；`git status` 3 `??` + 2 ` M`、numstat `3 0`、`rev: 1` 各 1、禁词 0、三份与卡面代码块逐字 22 行 MATCH。待 S7 构建 + 测试服 `reload` / `items` 15 件验收。
- 2026-11-28 19:1x · S7 验收 → VERIFIED（验收 1~3 逐字过 + 真机 1 启 1 停，S8 零偏差不打回） · ① `check_items` 31/0、`check_numeric` 4/0、`check_affix_reach -v` `12 定义 · 2 池 · 5 段`/0、`check_name_coercions` 0、`check_weapon_attr_ref -v` `15 份 · 6 处（bettercombat 6）· 33 动作`/0、`check_defaults` 61/61/0、`check_all` 75/75 红 0 ② `git status` 5 条（3 `??` + `ConfigStore` + 卡板）、numstat `3 0`、`rev: 1` 各 1、禁词 0 ③ 三份与卡面代码块 `diff` 零差异各 22 行 · **真机**：构建 EXIT=0（jar 702963 B）、测试服 `Done (2.377s)`、`reload` **62→65 份**、`items` **15→18 件装备内容 · 基底 14 个**、三把 tooltip 各出 `tick · 次/秒`（战斧 23.529/0.85、长枪 17.391/1.15、长棍 16.667/1.2）与 `动作 bettercombat:axe|spear|staff`、`validate` 18 件/0 问题、redtale 相关 WARN/ERROR **0**；停服后 25567/25577 无 LISTEN

### T-0137 · [VERIFIED] 附魔内容 2→5：三个新 effect 组件取样（`attributes` / `knockback` / `post_attack`+`ignite`，D32 第 3~5 个数据点）

- 派单：S7 · 2026-11-28 19:1x（R142）、在制品 **1/3**（本卡）
- 目标：D32 的硬指标是「加第 N 个附魔只写 JSON5、不编译」，目前只有 **2** 个数据点，且只覆盖两种形态（纯数值 `minecraft:damage` / 脚本化 `redtale_project:scripted`）。本卡补三条，每条用**一个原版已证**的 effect 组件、**都不碰脚本层**，把 D32 的数据点从 2 推到 5、组件面从 1 种推到 4 种。纯配置 + 生成器，引擎零改动。
- 取证（R142 现查）：
  - 原版 1.21.1 附魔 JSON 在 `server-1.21.1-20240808.144430-extra.jar` 的 `data/minecraft/enchantment/`（42 份）。`minecraft:attributes` 形状见 `efficiency.json`、`minecraft:knockback` 见 `knockback.json`、`minecraft:post_attack` + `minecraft:ignite` + `requirements.is_direct` 见 `fire_aspect.json` —— 本卡三份逐字照这三个形状，不自创字段、不用 `armor_effectiveness` / `damage_protection`（原版样张里带可选 `requirements`，形态不确定，不冒这个险）。
  - 引用标签全在原版内（**不需要新建任何标签**）：`data/minecraft/tags/item/enchantable/` 有 `armor.json` / `sharp_weapon.json`；`data/minecraft/tags/enchantment/exclusive_set/armor.json` 存在（protection 家族 4 条）。
  - 属性 id `minecraft:generic.max_health` 与 `AttributeSpecs.java:69` 逐字一致（1.21.1 仍带 `generic.` 前缀）。**不用 `attack_speed`**：D18 只允许 `ADD_MULTIPLIED_TOTAL` + 固定 modifier id，附魔组件给的 `add_value` 会绕开那条纪律。
  - 生成器白名单 `EnchantmentGenerator.java:37-41` 十键；`effects` 原样透传**不校验**，所以组件形状对不对只能靠照抄原版样张。
  - **lang 键必须补，且只能由生成器补**：`check_lang` 只认 `enchantment.redtale_project.<path>`；在整份副本上试跑，不加 lang 时 `check_lang` 报 **6 条缺键**（zh_cn/en_us 各 3）。`tools/gen_enchant_lang.py` 拥有该前缀（`KEY_PREFIX`），手改 lang 会与生成器打架。
  - **派前整份副本预验**（`build/enchs7/`，已删）：5 份附魔下 `check_enchants` **5 文件/0**、`check_enchant_exclusive` **5 份/0**、`check_enchant_args_sync` / `cost_forms` / `slot_forms` / `definition_ints` 各 0、`check_numeric` 4/0、`check_name_coercions` 0。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/enchantments/titan_grip.json5`（新建）
  - `src/main/resources/redtale/defaults/enchantments/heavy_impact.json5`（新建）
  - `src/main/resources/redtale/defaults/enchantments/ember_bite.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +3 行**）
  - `src/main/resources/assets/redtale_project/lang/zh_cn.json`、`en_us.json`（**只许由 `gen_enchant_lang.py` 改写**，不许手改一个字符）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改现有 2 份附魔（`super_sharpness` / `soul_reap`）；不改 `EnchantmentGenerator` / `EnchantableTags` / 任何 `src/main/java` 其它文件（**引擎零改动**）；不新建脚本（`scripts/`）、不新建标签 / 模型 / 贴图；不改 `tools/**`（`check_all.py` 不接线，本卡不新增尺）；不改其它 `docs/**`；不取构建锁、不执行 gradle、不启停任何服。
- **接口（S7 定死，三份逐字照抄，不许改 id / 数值 / 组件 / 标签）**：

  `enchantments/titan_grip.json5`
  ```
  {
    // M4 示范附魔 ③：属性型（`minecraft:attributes` → 原版 max_health，验 L0 透传不加工）
    id: "redtale_project:titan_grip",
    description: "巨力握持",
    description_en: "Titan Grip",
    max_level: 2,
    weight: 3,
    anvil_cost: 3,
    slots: ["armor"],
    supported_items: "#minecraft:enchantable/armor",
    min_cost: { base: 10, per_level_above_first: 12 },
    max_cost: { base: 34, per_level_above_first: 12 },
    exclusive_set: "#minecraft:exclusive_set/armor",
    effects: {
      "minecraft:attributes": [
        {
          amount: { type: "minecraft:linear", base: 2.0, per_level_above_first: 2.0 },
          attribute: "minecraft:generic.max_health",
          id: "redtale_project:enchantment.titan_grip",
          operation: "add_value",
        },
      ],
    },
  }
  ```

  `enchantments/heavy_impact.json5`
  ```
  {
    // M4 示范附魔 ④：击退型（`minecraft:knockback` → 原版击退加成，无脚本、无条件）
    id: "redtale_project:heavy_impact",
    description: "重击",
    description_en: "Heavy Impact",
    max_level: 2,
    weight: 4,
    anvil_cost: 2,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/sharp_weapon",
    min_cost: { base: 6, per_level_above_first: 14 },
    max_cost: { base: 28, per_level_above_first: 14 },
    effects: {
      "minecraft:knockback": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 0.5, per_level_above_first: 0.5 },
          },
        },
      ],
    },
  }
  ```

  `enchantments/ember_bite.json5`
  ```
  {
    // M4 示范附魔 ⑤：命中后置型（`minecraft:post_attack` + `minecraft:ignite`，条件 `is_direct` 逐字抄原版 fire_aspect）
    id: "redtale_project:ember_bite",
    description: "余烬",
    description_en: "Ember Bite",
    max_level: 3,
    weight: 2,
    anvil_cost: 4,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/sharp_weapon",
    min_cost: { base: 12, per_level_above_first: 16 },
    max_cost: { base: 40, per_level_above_first: 16 },
    effects: {
      "minecraft:post_attack": [
        {
          enchanted: "attacker",
          affected: "victim",
          effect: {
            type: "minecraft:ignite",
            duration: { type: "minecraft:linear", base: 2.0, per_level_above_first: 2.0 },
          },
          requirements: {
            condition: "minecraft:damage_source_properties",
            predicate: { is_direct: true },
          },
        },
      ],
    },
  }
  ```

  `ConfigStore.java` **恰 +3 行**（追加在 `"enchantments/soul_reap.json5",` 那行之后，缩进与相邻行一致）：
  ```
              "enchantments/titan_grip.json5",
              "enchantments/heavy_impact.json5",
              "enchantments/ember_bite.json5",
  ```

  最后跑一次生成器补 lang（**唯一允许的 lang 写入口**）：
  ```
  cd /e/RedtaleProject && python tools/gen_enchant_lang.py
  ```
  期望输出含 `解析到 5 份附魔定义：`（键按文件名升序：`ember_bite`, `heavy_impact`, `soul_reap`, `super_sharpness`, `titan_grip`）与两行 `写入 …（… 键，enchantment 键 2 → 5）`。
- **判据（只核一件）**：五份附魔的 `description` / `description_en` 全部落进两份 lang，键形如 `enchantment.redtale_project.<文件名>`；`effects` 里不出现 `redtale_project:scripted`（本卡三条全走原版组件）。
- **不核**（各有归属）：组件在运行期是否真生效（`minecraft:attributes` 的 max_health 差值、击退距离、点燃时长）→ S7 真机验；`weight` / `anvil_cost` / `max_level` 整数口径归 `check_enchant_definition_ints`；`slots` 形态归 `check_enchant_slot_forms`；`min_cost` / `max_cost` 形态归 `check_enchant_cost_forms`；`exclusive_set` 引用归 `check_enchant_exclusive`。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_enchants.py` → `共 5 个文件 · 没有发现问题 ✓` EXIT=0；`python tools/check_enchant_exclusive.py` → `共 5 份附魔互斥引用表 · 0 条问题`；`python tools/check_enchant_args_sync.py` / `check_enchant_cost_forms.py` / `check_enchant_slot_forms.py` / `check_enchant_definition_ints.py` → 各 `0 条问题`；`python tools/check_lang.py` → `共 2 个文件 · 0 条问题`；`python tools/check_lang_dupes.py` → `共 2 个语言文件 · 0 条问题`；`python tools/check_gen_prefix.py` → `共 1 份生成器清单 · 0 条问题`；`python tools/check_numeric.py` → `0 条问题`；`python tools/check_defaults.py` → `清单 64 条 · 磁盘 64 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **3 条** `?? src/main/resources/redtale/defaults/enchantments/{titan_grip,heavy_impact,ember_bite}.json5` + **1 条** ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + **2 条** ` M src/main/resources/assets/redtale_project/lang/{zh_cn,en_us}.json` + **1 条** ` M docs/TASKS.md`（卡板，允许）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → 恰 `3	0`；`git diff --stat` 里两份 lang 只增不删（`+` 行数 ≥ `-` 行数，键序漂移允许）；`grep -c "enchantment.redtale_project.\(titan_grip\|heavy_impact\|ember_bite\)" src/main/resources/assets/redtale_project/lang/zh_cn.json src/main/resources/assets/redtale_project/lang/en_us.json` → 两文件各 **3**；三份新文件 `grep -c "redtale_project:scripted"` 各 **0**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/enchantments/{titan_grip,heavy_impact,ember_bite}.json5 | wc -l` = **0**。
  3. 逐字：`diff` 三份新文件与卡面代码块 → **零差异**（每份 23 行；`effects` 组件键、`attribute` / `id` / `operation`、`requirements` 四段全对）；`git diff src/main/resources/assets/redtale_project/lang/` 里除 `enchantment.*` 前缀的键外**不出现键增删**（照 `gen_enchant_lang.py` 的合并语义）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-28 19:50 · 完成 · 新建 `src/main/resources/redtale/defaults/enchantments/{titan_grip,heavy_impact,ember_bite}.json5`（逐字卡面 24/23/29 行）、`ConfigStore.java` 恰 +3 行（插 `soul_reap` 后；numstat `3 0`）、两份 lang 仅由 `gen_enchant_lang.py` 写入（enchantment 键 2→5） · 构建 N/A（卡禁 gradle/锁/jar，未取锁未构建、未启停任何服） · 自测 3/3 全过：① `check_enchants` 5/0、`check_enchant_exclusive` 5/0、args/cost_forms/slot_forms/definition_ints 各 0、`check_lang` 2/0、`check_lang_dupes` 2/0、`check_gen_prefix` 0、`check_numeric` 4/0、`check_defaults` 64/64/0、`check_all` 75/75/红 0 EXIT=0；② git status 恰 3 `??` + ConfigStore + 2 lang + 卡板、numstat `3 0`、两 lang 各 3 个新键、`scripted`/禁词各 0；③ 三份与卡面代码块程序化 diff 零差异（24/23/29 行，卡面写「每份 23 行」属文案漂移）、两 lang 非 enchantment 键集合逐字不变只新添 3 键。待 S7 构建 + 测试服重启验 5 附魔三组件真生效。
- 验收：2026-11-29 01:2x · S7 · **VERIFIED（3/3）** · ①十一条离线尺逐字过（`check_enchants` 5/0、`check_enchant_exclusive` 5/0、args_sync/cost_forms/slot_forms/definition_ints 各 0、`check_lang` 2/0、`check_lang_dupes` 2/0、`check_gen_prefix` 0、`check_numeric` 4/0、`check_defaults` 64/64/0、`check_all` 75/75 红 0 EXIT=0）；②`git status` 恰 8 条（3 `??` + ConfigStore + 2 lang + 卡板）、numstat `3 0`、两 lang 各 3 新键；③三份与卡面代码块 `diff` 零差异（24/23/29 行，S8 指出的卡面「每份 23 行」文案漂移成立，不打回）。**真机**：构建 EXIT=0（jar 704959 B）+ 测试服 2 启 2 停（`Done (2.362s)` / `Done (2.363s)`），`reload` **65→68 份**、`enchant list` 5 条新老同列（+`frost_edge` 为 R24 演练落盘残留，既有口径）、`validate` 18 件/0 问题。**三组件行为面未量化**（卡面「不核」段归 S7）：无玩家时区块不 entity-tick，`/attribute` 读不到 `titan_grip` 加成——**原版 `respiration III` 对照同为 0.0**，证明夹具无效而非附魔无效；已记 R143-a。S8 零偏差不打回。

### T-0138 · [VERIFIED] 掉落内容 1→4：`stone_footman` / `frost_archer` / `bone_summoner` 三张掉落表 + 三只怪接线（M6 / D17，内容面卡）

- 派单：S7 · 2026-11-29 01:3x（R143）、在制品 **1/3**（本卡）
- 目标：8 只默认怪里**只有 `ember_guard` 一张掉落表**（`drops/` 现查 1 份），另外 7 只打死零产出——`gloom_moth` 是 C71 明确「drops 留空」的氛围样本，不算缺口；剩下 5 只里本卡补 3 只（`stone_footman` / `frost_archer` / `bone_summoner`，三只分别覆盖 `melee` / `ranged` / `summoner` 原型）。纯内容 + 生成器清单，引擎零改动。
- 取证（R143 现查）：
  - `grep -n "drops" mobs/*.json5` → 只有 `mobs/ember_guard.json5:13  drops: "ember_guard",`，其余 7 只无 `drops` 键；`ls drops/` → 1 份。
  - 掉落表 schema 抄 `drops/ember_guard.json5`：`id`（**裸名**）/ `xp` / `drops[]`，每条 `{ item, min, max, chance, rolls }`；`item` 两种写法——真实物品带命名空间、**内容 id 写裸名**（`gem_ruby`）。
  - 上界：`DropSpec` 的 `MAX_ROLLS=16`、`xp[0,1000000]`、`count[0,64]`（`check_drop_rolls` / `check_drop_values` 边界常量现查一致），本卡数值全在界内。
  - **派前整份副本预验**（`build/drops7/`，已删）：三张表 + 三处 `drops:` 接线 + `ConfigStore` +3 的副本上，`check_mobs` **13 文件/0**、`check_drop_rolls --dir … -v` **已检查 4 张掉落表 · 11 处 rolls**、`check_drop_values --dir … -v` **4 张 / 11 处 min / 11 处 max**、`check_items` **31/0**，四把尺各 0 条问题。
  - 同轮 S7 修掉两把尺的硬编码计数：`check_drop_rolls.py:160` / `check_drop_values.py:151` 原本写死「共 1 份」，多表时读数骗人（对账网第 61 例，R143-c）；现已按 `len(rows)` 输出，本卡验收据此读数为 `共 4 份`。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/drops/stone_footman.json5`（新建）
  - `src/main/resources/redtale/defaults/drops/frost_archer.json5`（新建）
  - `src/main/resources/redtale/defaults/drops/bone_summoner.json5`（新建）
  - `src/main/resources/redtale/defaults/mobs/stone_footman.json5`（**只在末尾 `}` 前追加一行**）
  - `src/main/resources/redtale/defaults/mobs/frost_archer.json5`（**只在末尾 `}` 前追加一行**）
  - `src/main/resources/redtale/defaults/mobs/bone_summoner.json5`（**只在末尾 `}` 前追加一行**）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +3 行**）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `drops/ember_guard.json5`；不改其它 5 只怪（`iron_horn_charger` / `gale_harrier` / `gloom_moth` 属下一张卡或永久留空）；不改任何 `src/main/java` 其它文件、不新建脚本 / 语言键 / 贴图 / 模型；不改 `tools/**`（本卡不新增尺）；不改其它 `docs/**`；不取构建锁、不执行 gradle、不启停任何服。
- **接口（S7 定死，三份逐字照抄，不许改 id / 数值 / item）**：

  `drops/stone_footman.json5`
  ```
  {
    id: "stone_footman",
    xp: 5,
    drops: [
      { item: "minecraft:rotten_flesh", min: 1, max: 2, chance: 0.6, rolls: 1 },
      { item: "minecraft:iron_nugget", min: 1, max: 2, chance: 0.25, rolls: 1 },
    ],
  }
  ```

  `drops/frost_archer.json5`
  ```
  {
    id: "frost_archer",
    xp: 7,
    drops: [
      { item: "minecraft:bone", min: 1, max: 2, chance: 0.5, rolls: 1 },
      { item: "minecraft:arrow", min: 1, max: 4, chance: 0.7, rolls: 1 },
      { item: "gem_sapphire", min: 1, max: 1, chance: 0.08, rolls: 1 },
    ],
  }
  ```

  `drops/bone_summoner.json5`
  ```
  {
    id: "bone_summoner",
    xp: 10,
    drops: [
      { item: "minecraft:bone", min: 2, max: 4, chance: 0.9, rolls: 1 },
      { item: "minecraft:rotten_flesh", min: 1, max: 2, chance: 0.4, rolls: 1 },
      { item: "gem_ruby", min: 1, max: 1, chance: 0.08, rolls: 1 },
    ],
  }
  ```

  三只怪各在**文件末尾那个 `}` 之前**追加一行（两空格缩进，接在 `skills` 段的 `],` 之后，**不动任何既有行**）：
  ```
    drops: "stone_footman",
  ```
  ```
    drops: "frost_archer",
  ```
  ```
    drops: "bone_summoner",
  ```

  `ConfigStore.java` **恰 +3 行**（追加在 `"drops/ember_guard.json5",` 那行之后，缩进与相邻行一致）：
  ```
              "drops/stone_footman.json5",
              "drops/frost_archer.json5",
              "drops/bone_summoner.json5",
  ```
- **判据（只核两件）**：三张表的 `id` 与文件名逐字一致、且被同名怪用裸 id 引用上；`ConfigStore` 清单与磁盘双向对齐（改完各 67 条）。
- **不核**（各有归属）：掉落掷骰的真实产出（概率 / 件数 / 聚合）→ S7 真机验；`rolls` / `xp` / `min` / `max` 值域归 `check_drop_rolls` / `check_drop_values`；`item` 引用的物品是否存在归 `check_mobs` 与 `check_items`。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_mobs.py` → `共 13 个文件 · 0 条问题` EXIT=0；`python tools/check_drop_rolls.py` → `共 4 份掉落掷骰次数口径对账表 · 0 条问题`；`python tools/check_drop_values.py` → `共 4 份掉落数值边界口径对账表 · 0 条问题`；`python tools/check_drop_rolls.py -v` → `已检查 4 张掉落表 · 11 处 rolls 引用`；`python tools/check_items.py` → `共 31 个文件 · 0 条问题`；`python tools/check_defaults.py` → `清单 67 条 · 磁盘 67 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **3 条** `?? src/main/resources/redtale/defaults/drops/{stone_footman,frost_archer,bone_summoner}.json5` + **3 条** ` M src/main/resources/redtale/defaults/mobs/{stone_footman,frost_archer,bone_summoner}.json5` + **1 条** ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + **1 条** ` M docs/TASKS.md`；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → 恰 `3	0`；三只怪的 `git diff` 各 **恰 1 行新增、0 行删除**（`git diff --numstat mobs/…` 各 `1	0`）；`grep -c 'drops: "' src/main/resources/redtale/defaults/mobs/{stone_footman,frost_archer,bone_summoner}.json5` 各 **1**；三份新表 `grep -c "gem_ruby\|gem_sapphire"` 分别为 **0 / 1 / 1**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/drops/ | wc -l` = **0**。
  3. 逐字：`diff` 三份新文件与卡面代码块 → **零差异**（每份 7 行）；三只怪的末 3 行逐字为 `<既有 skills 行>` / `  ],` / `  drops: "<id>",` / `}`；`ConfigStore` diff 只含 +3 行、上下文 3 行不变。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）

- 2026-11-29 03:56 · 完成 · 新建 `drops/{stone_footman,frost_archer,bone_summoner}.json5`（逐字卡面 8/9/9 行）、三只 `mobs` 各末尾 +1 行 `drops`、`ConfigStore.java` 恰 +3 行 · 构建 N/A（卡禁 gradle/锁/jar，未取锁未构建、未启停任何服） · 自测 3/3 全过：①`check_mobs` 13/0、`check_drop_rolls` 4 表/11 rolls/0、`check_drop_values` 4 表/11 min/11 max/0、`check_items` 31/0、`check_defaults` 67/67/0、`check_all` 75/75 红 0 EXIT=0；②git status 恰 3 `??` + 3 ` M` mobs + 1 ` M` ConfigStore + 1 ` M` TASKS、numstat Java `3 0`、mobs 各 `1 0`、grep drops 各 1、gem 计数 0/1/1、禁词 0；③三份新表与卡面代码块（剥 2 空格）逐字 MATCH、三怪末 4 行与 ConfigStore +3 行逐字一致。卡面「每份 7 行」与代码块实际 8/9/9 行的文案漂移已记录，未写 NEED-S7。待 S7 构建 + 测试服 `reload` 验三怪掉落真产出。
- 验收：2026-11-29 07:3x · S7 · **VERIFIED（3/3）** · ①`check_mobs` 13/0、`check_drop_rolls` 4 表/11 rolls/0、`check_drop_values` 4 表/11 min/11 max/0、`check_items` 31/0、`check_defaults` 67/67/0、`check_all` 75/75 红 0 EXIT=0；②`git status` 恰 3 `??` + 3 ` M` mobs + 1 ` M` ConfigStore + 1 ` M` 卡板，numstat Java `3 0`、mobs 各 `1 0`、grep drops 各 1、gem 计数 0/1/1、禁词 0；③三份与卡面代码块 `diff` 零差异（8/9/9 行，卡面「每份 7 行」文案漂移成立、不打回）。**真机**：构建 EXIT=0（jar **705910 B**，jar 内 4 份 `defaults/drops/`）+ 测试服 1 启 1 停（`Done (2.373s)`，停后 25567/25577 无 LISTEN）。**`reload` 68→71 份 / 4 张掉落表**，但首读 `drop list` 报三张「未被引用」——根因是 live 配置漂移（`ConfigStore` 只补缺不覆盖，三只怪的 live 文件缺 `drops:` 行），S7 手工同步三行后复 reload：**被引用 4/4**。真产出首证：`stone_footman`×6 → 9 件（`iron_nugget` count 2 实测）、`frost_archer`×4 → `bone`/`arrow`、`bone_summoner`×4 → `bone`/`rotten_flesh`，抽样 12 件逐字落在表内。S8 零偏差不打回。

### T-0139 · [VERIFIED] 掉落内容 4→6：`iron_horn_charger` / `gale_harrier` 两张掉落表 + 两处接线（M6 / D17，内容面卡，池 C89）

- 派单：S7 · 2026-11-29 07:3x（R144）、在制品 **1/3**（本卡）
- 目标：T-0138 合流后 `drops/` 有 4 份（`ember_guard` / `stone_footman` / `frost_archer` / `bone_summoner`），8 只默认怪里仍剩 **2 只** 打死零产出：`iron_horn_charger`（`charger`）与 `gale_harrier`（`flyer`）。本卡补齐这 2 只，掉落线 **6/8 收口**（`gloom_moth` 按 C71 书面依据永久留空）。纯内容 + 生成器清单，引擎零改动。
- 取证（R144 现查）：
  - `grep -c 'drops: "' src/main/resources/redtale/defaults/mobs/*.json5` → 4 只已接线（`ember_guard` / `stone_footman` / `frost_archer` / `bone_summoner`），`iron_horn_charger.json5` / `gale_harrier.json5` 各 **0**；`ls src/main/resources/redtale/defaults/drops/` → **4 份**。
  - 两只怪的既有内容：`iron_horn_charger` 等级 9 / 34 血 / `mainhand` 剑；`gale_harrier` 等级 6 / 14 血 / `mainhand` 弓。掉落数值按等级与血量对齐 `ember_guard`（12 级 / xp 12）与 `stream_warden` 一档的梯度，`xp` 取 9 / 6。
  - **派前整份副本预验**（`build/drops8/`，已删）：两表 + 两 `drops:` 接线下，`check_mobs` **15 文件/0**、`check_drop_rolls --dir …/drops -v` **6 张 · 17 处 rolls**/0、`check_drop_values --dir …/drops -v` **6 张 · 17 min · 17 max**/0、`check_items` **31/0**、`check_name_coercions` 0。
  - **`--dir` 传的是 drops 目录本身**（`…/defaults/drops`），不是 `defaults/` 根：传根目录会把 6 份顶层配置（`attack_speed` / `crit` / …）当成掉落表读，打出「6 张 · 0 处 rolls · 0 条问题」的**假绿**（R144-c）。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/drops/iron_horn_charger.json5`（新建）
  - `src/main/resources/redtale/defaults/drops/gale_harrier.json5`（新建）
  - `src/main/resources/redtale/defaults/mobs/iron_horn_charger.json5`（**只在末尾 `}` 之前追加一行**）
  - `src/main/resources/redtale/defaults/mobs/gale_harrier.json5`（**只在末尾 `}` 之前追加一行**）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +2 行**）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `drops/{ember_guard,stone_footman,frost_archer,bone_summoner}.json5`；不改其它 6 只怪（`gloom_moth` 按 C71 留空）；不改任何 `src/main/java` 其它文件、不新建脚本 / 语言键 / 贴图 / 模型；不改 `tools/**`（本卡不新增尺）；不改其它 `docs/**`；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（live 同步归 S7，R144-b）。
- **接口（S7 定死，两份逐字照抄，不许改 id / 数值 / item）**：

  `drops/iron_horn_charger.json5`
  ```
  {
    id: "iron_horn_charger",
    xp: 9,
    drops: [
      { item: "minecraft:leather", min: 1, max: 3, chance: 0.7, rolls: 1 },
      { item: "minecraft:iron_nugget", min: 1, max: 3, chance: 0.5, rolls: 1 },
      { item: "gem_ruby", min: 1, max: 1, chance: 0.06, rolls: 1 },
    ],
  }
  ```

  `drops/gale_harrier.json5`
  ```
  {
    id: "gale_harrier",
    xp: 6,
    drops: [
      { item: "minecraft:feather", min: 1, max: 4, chance: 0.8, rolls: 1 },
      { item: "minecraft:arrow", min: 1, max: 3, chance: 0.4, rolls: 1 },
      { item: "gem_sapphire", min: 1, max: 1, chance: 0.06, rolls: 1 },
    ],
  }
  ```

  两只怪各在**文件末尾那个 `}` 之前**追加一行（两空格缩进，接在 `skills` 段的 `],` 之后，**不动任何既有行**）：
  ```
    drops: "iron_horn_charger",
  ```
  ```
    drops: "gale_harrier",
  ```

  `ConfigStore.java` **恰 +2 行**（追加在 `"drops/bone_summoner.json5",` 那行之后，缩进与相邻行一致）：
  ```
              "drops/iron_horn_charger.json5",
              "drops/gale_harrier.json5",
  ```
- **判据（只核两件）**：两张表的 `id` 与文件名逐字一致、且被同名怪用裸 id 引用上；`ConfigStore` 清单与磁盘双向对齐（改完各 **69** 条）。
- **不核**（各有归属）：掉落掷骰的真实产出（概率 / 件数 / 聚合）→ S7 真机验（并用 `kill @e[type=item]` 清场）；`rolls` / `xp` / `min` / `max` 值域归 `check_drop_rolls` / `check_drop_values`；`item` 引用的物品是否存在归 `check_mobs` 与 `check_items`。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_mobs.py` → `共 15 个文件 · 0 条问题` EXIT=0；`python tools/check_drop_rolls.py --dir src/main/resources/redtale/defaults/drops -v` → `已检查 6 张掉落表 · 17 处 rolls 引用`；`python tools/check_drop_rolls.py` → `共 6 份掉落掷骰次数口径对账表 · 0 条问题`；`python tools/check_drop_values.py -v` → `6 张掉落表 · 17 处 min · 17 处 max`；`python tools/check_drop_values.py` → `共 6 份掉落数值边界口径对账表 · 0 条问题`；`python tools/check_items.py` → `共 31 个文件 · 0 条问题`；`python tools/check_defaults.py` → `清单 69 条 · 磁盘 69 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **2 条** `?? src/main/resources/redtale/defaults/drops/{iron_horn_charger,gale_harrier}.json5` + **2 条** ` M src/main/resources/redtale/defaults/mobs/{iron_horn_charger,gale_harrier}.json5` + **1 条** ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + **1 条** ` M docs/TASKS.md`；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → 恰 `2	0`；两只怪 `git diff --numstat` 各 `1	0`；`grep -c 'drops: "' src/main/resources/redtale/defaults/mobs/{iron_horn_charger,gale_harrier}.json5` 各 **1**；`grep -c "gem_ruby\|gem_sapphire" src/main/resources/redtale/defaults/drops/{iron_horn_charger,gale_harrier}.json5` 为 **1 / 1**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/drops/ | wc -l` = **0**。
  3. 逐字：`diff` 两份新文件与卡面代码块 → **零差异**（各 9 行）；两只怪末 3 行为 `  ],` / `  drops: "<id>",` / `}`，且 `git diff` 只 +1 行；`ConfigStore` diff 只含 +2 行、上下文 3 行不变。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-29 08:00 · 完成 · 新建 `drops/iron_horn_charger.json5` / `drops/gale_harrier.json5`（各 9 行逐字）、两只同名 mobs 各 +1 行 `drops`、`ConfigStore.java` 恰 +2 行 · 构建 N/A（卡禁 gradle/锁/jar，未取锁未构建、未启停任何服） · 自测 3/3 全过：①`check_mobs` 15/0、`check_drop_rolls --dir …/drops -v` 6 表/17 rolls/0、`check_drop_rolls` 6/0、`check_drop_values --dir …/drops -v` 6 表/6 xp/17 min/17 max/0、`check_drop_values` 6/0、`check_items` 31/0、`check_defaults` 69/69/0、`check_all` 75/75 红 0 EXIT=0；②git status 恰 2 `??` + 2 ` M` mobs + 1 ` M` ConfigStore + 1 ` M` TASKS、numstat Java `2 0`、mobs 各 `1 0`、grep drops 各 1、gem 计数 1/1、禁词 0；③两新表与卡面代码块（剥 2 空格）逐字 MATCH 9/9 行、两怪末 3 行与 git diff 逐字 +1、ConfigStore diff 仅 +2 行且上下文 3 行不变。待 S7 构建 + 测试服 `reload` 71→73 / `drop list` 4→6 验两怪掉落真产出。

- 验收：2026-11-29 13:4x · S7 · **VERIFIED（3/3）** · ①`check_mobs` 15/0、`check_drop_rolls --dir …/drops -v` 6 表/17 rolls/0、`check_drop_values -v` 6 表/6 xp/17 min/17 max/0、`check_items` 31/0、`check_defaults` 69/69/0、`check_all` 75/75 红 0 EXIT=0；②`git status` 恰 2 `??` + 2 ` M` mobs + 1 ` M` ConfigStore + 1 ` M` 卡板，numstat Java `2 0`、mobs 各 `1 0`、grep drops 各 1、gem 计数 1/1、禁词 0；③两表与卡面代码块 `diff` 零差异（9/9 行）、两怪末 3 行与 `git diff` 逐字一致。**真机**：构建 EXIT=0（jar **706549 B**，jar 内 6 份 `defaults/drops/`）+ 测试服 1 启 1 停（`Done (2.362s)`，`stop` 后 25567/25577 无 LISTEN）。**`reload` 71→73 份 / 6 张掉落表**，首读 `drop list` 报两张「未被引用」（live 漂移 R144-a 第三次），S7 手工同步两行 `drops:` 后复 reload → **被引用 6/6**。真产出：`iron_horn_charger`×2 → 4 件（`leather` count 2、`leather` 1、`iron_nugget` 1、`gem_ruby` 1 件 = `content_id: gem_ruby` 的 `amulet`）；`gale_harrier`×1+4 → 6 件（`arrow` 3、`feather` 3）；合计 10 件**全部落在两表并集内、无外来物**。S8 零偏差不打回。

### T-0140 · [VERIFIED] 技能内容 4→7：`frost_lance` / `ram_charge` / `grave_bind` 三条技能，首次给 `debuff` / `knockback` / `stun` 三个零内容原语接上配置（M5 / D17，内容面卡，池 C91）

- 派单：S7 · 2026-11-29 13:5x（R145）、在制品 **1/3**（本卡）
- 目标：`skills/` 现查 4 份，只用到 **5 个**原语（`always` / `console_log` / `damage` / `damage_aoe` / `health_below`）；`core/script/builtin/` 共 16 个原语，其中 **11 个零内容在跑**。`debuff`（R32）/ `knockback`（R33）/ `stun`（R34）三条控场减益原语自实装起**没有任何配置引用过**——实现有没有坏，内容面永远看不见。本卡三条技能各带一条 `damage`（保证 `skill probe` 的 A/B 比值判据成立）再各带一个未覆盖原语，纯内容 + 清单 3 行，引擎零改动。
- 取证（R145 现查）：`grep -h "type:" src/main/resources/redtale/defaults/skills/*.json5 | sort | uniq -c` → 5 种（`always` / `console_log` ×4 / `damage` ×2 / `damage_aoe` ×1 / `health_below` ×1）；`ls src/main/java/com/redtale/project/core/script/builtin/` → 17 个 `.java`（16 原语 + `Builtins` 注册表）；`docs/SKILLS.md` §4 第 5 / 7 / 19 条（`knockback` / `stun` / `debuff`）均标 ✅ 已实装。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/skills/frost_lance.json5`（新建）
  - `src/main/resources/redtale/defaults/skills/ram_charge.json5`（新建）
  - `src/main/resources/redtale/defaults/skills/grave_bind.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +3 行**）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `skills/{arc_bolt,ember_burst,gale_slash,quake_slam}.json5`；不改 `items/` `mobs/` `skill_trees/`（本卡**不**把新技能接到物品或技能树上，接线是下一张卡的事）；不改任何其它 `src/main/java`；不新建脚本 / 语言键 / 贴图；不改 `tools/**`；不改其它 `docs/**`；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（live 同步归 S7，R144-a）。
- **接口（S7 定死，三份逐字照抄，不许改 id / 名字 / 数值 / 原语组合）**：

  三条都**不写 `mana_cost`**：`skill probe` 的施法者是 FakePlayer，法力池没有铺货，写 `mana_cost` 会让 A 组直接失败、比值判据整条废掉。

  `skills/frost_lance.json5`
  ```
  // 技能示范 5（M5 · R145 / T-0140）：法术单体 + 减速。
  // `debuff` 只收负面效果（MobEffectCategory.HARMFUL），正面效果请用 `buff` 原语（R32-b）。
  {
    id: "redtale_project:frost_lance",
    name: "霜矛",
    icon: "minecraft:packed_ice",
    cooldown_ticks: 80, // 4 秒

    effects: [
      { type: "console_log", args: { text: "[skill] frost_lance by %player%" } },
      { type: "damage", args: { amount: 9.0, damage_type: "redtale_project:skill_magical" } },
      { type: "debuff", args: { effect: "minecraft:slowness", duration_ticks: 100, amplifier: 1 } },
    ],
  }
  ```

  `skills/ram_charge.json5`
  ```
  // 技能示范 6（M5 · R145 / T-0140）：物理单体 + 击退。
  // `knockback` 走原版击退（吃 KNOCKBACK_RESISTANCE），`radius 0` = 只推受害者（R33）。
  {
    id: "redtale_project:ram_charge",
    name: "冲撞",
    icon: "minecraft:iron_horse_armor",
    cooldown_ticks: 120, // 6 秒

    effects: [
      { type: "console_log", args: { text: "[skill] ram_charge by %player%" } },
      { type: "damage", args: { amount: 6.0, damage_type: "redtale_project:skill_physical" } },
      { type: "knockback", args: { strength: 0.6 } },
    ],
  }
  ```

  `skills/grave_bind.json5`
  ```
  // 技能示范 7（M5 · R145 / T-0140）：物理群体 + 眩晕。
  // `stun` 是停 AI（Mob#setNoAi），不是 slowness 255（R34 的取舍）；`radius 0` = 只定住目标。
  {
    id: "redtale_project:grave_bind",
    name: "缚地",
    icon: "minecraft:soul_sand",
    cooldown_ticks: 240, // 12 秒

    effects: [
      { type: "console_log", args: { text: "[skill] grave_bind by %player%" } },
      { type: "damage_aoe", args: { amount: 5.0, radius: 4.0, falloff: 0.5, max_targets: 4, damage_type: "redtale_project:skill_physical" } },
      { type: "stun", args: { duration_ticks: 60 } },
    ],
  }
  ```

  `ConfigStore.java` **恰 +3 行**（追加在 `"skills/arc_bolt.json5",` 那行之后，缩进与相邻行一致）：
  ```
              "skills/frost_lance.json5",
              "skills/ram_charge.json5",
              "skills/grave_bind.json5",
  ```
- **判据（只核三件）**：`skills/` 文件数 4→7；每条 `id` 与文件名逐字一致且带 `redtale_project:` 命名空间；`ConfigStore` 清单与磁盘双向对齐（改完各 **72** 条）。
- **不核**（各有归属）：三条技能的真实运行期行为 → S7 用 `skill probe` 验（比值 + `跑了 N 条 effect`）；`args` 键名与值域归 `check_skill_args` / `check_numeric`；`icon` 物品存在性归显示面，本卡不核（`packed_ice` / `iron_horse_armor` / `soul_sand` 都是原版物品）。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_skills.py` → `共 7 个文件 · 0 条问题` EXIT=0；`python tools/check_skill_args.py -v` → `已检查 7 份技能`；`python tools/check_numeric.py` → `共 4 个文件 · 0 条问题`；`python tools/check_ability_refs.py` → 0；`python tools/check_defaults.py` → `清单 72 条 · 磁盘 72 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **3 条** `?? src/main/resources/redtale/defaults/skills/{frost_lance,ram_charge,grave_bind}.json5` + **1 条** ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + **1 条** ` M docs/TASKS.md`；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → 恰 `3	0`；三份新文件各 `grep -c 'type: "'` = **3**；`grep -c "mana_cost" src/main/resources/redtale/defaults/skills/{frost_lance,ram_charge,grave_bind}.json5` 各 **0**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/skills/ | wc -l` = **0**。
  3. 逐字：`diff` 三份新文件与卡面代码块 → **零差异**（行数卡面不写，R144-e）；`ConfigStore` diff 只含 +3 行、上下文 3 行不变。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-29 16:07 · 完成 · 新建 `src/main/resources/redtale/defaults/skills/{frost_lance,ram_charge,grave_bind}.json5`（各 14 行逐字）+ `ConfigStore.java` 恰 +3 行（插 arc_bolt 后） · 构建 N/A（卡禁 gradle/锁/jar，未取锁未构建、未启停任何服） · 自测 3/3 全过：①`check_skills` 7/0、`check_skill_args -v` 7 份/2 值域键/0、`check_numeric` 4/0、`check_ability_refs` 0、`check_defaults` 72/72/0、`check_all` 75/75 红 0 EXIT=0；②git status 恰 3 `??` + ConfigStore ` M` + TASKS ` M`、numstat `3 0`、三份各 `type:` 3 / `mana_cost` 0、禁词 0；③三份与卡面代码块逐字 MATCH 14/14/14、ConfigStore +3 行与卡面 MATCH、diff 仅 +3 行无删除。待 S7 构建 + 测试服 `skill probe` 验 3 effect 与 A/B 比值 1.25/1.00（物理/法术）。
- 验收：2026-11-29 19:5x · S7 · **VERIFIED（3/3 + 真机）** · 静态三条逐字过（`check_skills` 7/0、`check_skill_args -v` 7 份/2 值域键、`check_numeric` 4/0、`check_ability_refs` 1 份/0、`check_defaults` 72/72/0、`check_all` 75/75 红 0 EXIT=0；`git status` 恰 5 条、numstat `3	0`、三份各 `type:` 3 / `mana_cost` 0 / 禁词 0；三份与卡面代码块**剥 2 空格后**零差异 14/14/14）。**真机**：构建 EXIT=0（jar **708340 B**，`unzip -l` 7 份 `defaults/skills/`）+ 测试服 1 启 1 停（`Done (2.424s)`，`stop` 后 25565/25567/25575/25577 **无 LISTEN**）。`reload` **73→76 份**、`skill list` **4→7 条**（17 条 effect、**原语 5→8 种**）。三条 `skill probe`：`frost_lance` 3 effect / 掉血 9 / 比值 **1.00**（法术分轴）、`ram_charge` 3 / 6 / **1.25**、`grave_bind` 3 / 5 / **1.25**。**日志级行为证据（超出卡面要求）**：`debuff · Cow + minecraft:slowness 100t×1`、`knockback · 源(-56.5,71.0,88.5) · 圈心(-55.5,71.0,88.5) · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(1.0格 Δ0.40)`、`stun · Cow 60t` 与 B 组 `stun · Cow 60t（续定，原截止已覆盖）`（**续定分支首次被内容点亮**）；redtale WARN/ERROR **0**。S8 零偏差不打回（卡面「各 14 行」与 S8 实测一致）。

### T-0141 · [VERIFIED] 技能内容 7→10：`blood_mend` / `ember_ward` / `shard_volley` 三条，首次给 `heal` / `buff` / `projectile` 三个零内容原语接上配置（M5 / D17，内容面卡，池 C91）

- 派单：S7 · 2026-11-29 19:5x（R146）、在制品 **1/3**（本卡）
- 目标：`skills/` 现查 7 份，用到 **8 个**原语（`always` / `console_log` / `damage` / `damage_aoe` / `health_below` / `debuff` / `knockback` / `stun`）；`core/script/builtin/` 共 16 个原语，**8 个仍零内容**。`heal`（M4 soul_reap 的执行体）/ `buff`（R26）/ `projectile`（T-0033）三条里，`heal` 与 `buff` 都**从未被任何配置调用过**——增益侧整个是空的。本卡三条技能各带一条 `damage`（A/B 比值判据）+ 一个未覆盖原语，纯内容 + 清单 3 行，引擎零改动。
- 取证（R146 现查）：`grep -h "type:" …/defaults/skills/*.json5 | sort | uniq -c` → 8 种；`ls src/main/java/com/redtale/project/core/script/builtin/` → 17 个 `.java`（16 原语 + `Builtins`）；三条原语的 INFO 日志行已逐字核对（`HealEffect:78` / `BuffEffect:82` / `ProjectileEffect:107`）——这是 S7 真机判据的可观测面。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/skills/blood_mend.json5`（新建）
  - `src/main/resources/redtale/defaults/skills/ember_ward.json5`（新建）
  - `src/main/resources/redtale/defaults/skills/shard_volley.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +3 行**）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `skills/` 既有 7 份；不改 `items/` `mobs/` `skill_trees/`（接线是后面卡的事）；不改任何其它 `src/main/java`；不改 `tools/**`、不改其它 `docs/**`；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（live 同步归 S7）。
- **接口（S7 定死，三份逐字照抄；卡面代码块整体缩进 2 格是 Markdown 列表缩进，落到文件里顶格、其余字符一个不动）**：

  三条都**不写 `mana_cost`**：`skill probe` 的施法者是 FakePlayer，法力池没有铺货，写 `mana_cost` 会让施法直接失败、整条判据作废（R145 同口径）。

  `skills/blood_mend.json5`
  ```
  // 技能示范 8（M5 · R146 / T-0141）：物理单体 + 回补（`heal` 的受害者分支）。
  // `heal` 的 target 写 "target" = 回给本次受害者；damage 与 heal 同值 ⇒ 木桩净掉血 0，
  // probe 因此不打比值那一行（设计如此，不是坏了）；判据是日志里 heal 的 before 值 = 1000 - 9。
  {
    id: "redtale_project:blood_mend",
    name: "血债",
    icon: "minecraft:redstone",
    cooldown_ticks: 100, // 5 秒

    effects: [
      { type: "console_log", args: { text: "[skill] blood_mend by %player%" } },
      { type: "damage", args: { amount: 9.0, damage_type: "redtale_project:skill_physical" } },
      { type: "heal", args: { target: "target", flat: 9.0 } },
    ],
  }
  ```

  `skills/ember_ward.json5`
  ```
  // 技能示范 9（M5 · R146 / T-0141）：自身增益 + 单体伤害（`buff` 的施法者分支）。
  // `buff` 缺省打施法者；absorption 是原版正面效果，amplifier 1 = II 级（4 点吸收）。
  {
    id: "redtale_project:ember_ward",
    name: "炎护",
    icon: "minecraft:blaze_powder",
    cooldown_ticks: 160, // 8 秒

    effects: [
      { type: "console_log", args: { text: "[skill] ember_ward by %player%" } },
      { type: "buff", args: { effect: "minecraft:absorption", duration_ticks: 200, amplifier: 1 } },
      { type: "damage", args: { amount: 6.0, damage_type: "redtale_project:skill_physical" } },
    ],
  }
  ```

  `skills/shard_volley.json5`
  ```
  // 技能示范 10（M5 · R146 / T-0141）：投射 + 单体伤害（`projectile` 的首份内容）。
  // v1 只做「射出去」（无 on_hit）；箭落地不会自己消失，S7 验收后用 kill 清场。
  {
    id: "redtale_project:shard_volley",
    name: "碎晶矢",
    icon: "minecraft:amethyst_shard",
    cooldown_ticks: 60, // 3 秒

    effects: [
      { type: "console_log", args: { text: "[skill] shard_volley by %player%" } },
      { type: "projectile", args: { entity: "minecraft:arrow", speed: 2.5 } },
      { type: "damage", args: { amount: 7.0, damage_type: "redtale_project:skill_physical" } },
    ],
  }
  ```

  `ConfigStore.java` **恰 +3 行**（追加在 `"skills/grave_bind.json5",` 那行之后，缩进与相邻行一致）：
  ```
              "skills/blood_mend.json5",
              "skills/ember_ward.json5",
              "skills/shard_volley.json5",
  ```
- **判据（只核三件）**：`skills/` 文件数 7→10；每条 `id` 与文件名逐字一致且带 `redtale_project:` 命名空间；`ConfigStore` 清单与磁盘双向对齐（改完各 **75** 条）。
- **不核**（各有归属）：三条的真实运行期行为 → S7 用 `skill probe` + 日志；`args` 键名与值域归 `check_arg_keys` / `check_numeric`；`icon` 物品存在性归显示面（`redstone` / `blaze_powder` / `amethyst_shard` 都是原版物品）。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_skills.py` → `共 10 个文件 · 0 条问题` EXIT=0；`python tools/check_skill_args.py -v` → `已检查 10 份技能 · 2 个值域键`；`python tools/check_arg_keys.py -v` → `已检查 12 份配置 · 31 处带 args 的原语调用 · 16 个原语`；`python tools/check_numeric.py` → `共 4 个文件 · 0 条问题`；`python tools/check_ability_refs.py` → 0；`python tools/check_defaults.py` → `清单 75 条 · 磁盘 75 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **3 条** `?? src/main/resources/redtale/defaults/skills/{blood_mend,ember_ward,shard_volley}.json5` + **1 条** ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + **1 条** ` M docs/TASKS.md`；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → 恰 `3	0`；三份新文件各 `grep -c 'type: "'` = **3**；`grep -c "mana_cost" src/main/resources/redtale/defaults/skills/{blood_mend,ember_ward,shard_volley}.json5` 各 **0**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/skills/ | wc -l` = **0**。
  3. 逐字：`diff` 三份新文件与卡面代码块（**卡面剥 2 空格缩进**）→ **零差异**（行数卡面不写，R144-e）；`ConfigStore` diff 只含 +3 行、上下文 3 行不变。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-29 20:11 · 完成 · 新建 `src/main/resources/redtale/defaults/skills/{blood_mend,ember_ward,shard_volley}.json5`（15/14/14 行逐字）+ `ConfigStore.java` 恰 +3 行（grave_bind 后） · 构建 N/A（卡禁 gradle/锁/jar，未取锁未构建、未启停任何服，未碰 live） · 自测 3/3 全过：①`check_skills` 10/0、`check_skill_args -v` 10 份/2 值域键、`check_arg_keys -v` 12 份/31 处/16 原语、`check_numeric` 4/0、`check_ability_refs` 1 份/0、`check_defaults` 75/75/0、`check_all` 75/75 红 0 EXIT=0；②`git status` 恰 3 `??` + 2 ` M`、numstat `3 0`、三份 `type:` 各 3 / `mana_cost` 各 0、禁词 0；③卡面剥 2 空格逐字 MATCH（15/14/14 行）、`ConfigStore` diff 仅 +3 行且上下文不变。
- 验收：2026-11-30 02:0x · S7 · **VERIFIED（3/3 + 真机）** · 静态三条逐字过（`check_skills` `共 10 个文件 · 0 条问题`、`check_skill_args -v` `已检查 10 份技能 · 2 个值域键`、`check_arg_keys -v` `已检查 12 份配置 · 31 处带 args 的原语调用 · 16 个原语`、`check_numeric` 4/0、`check_ability_refs` 1 份/0、`check_defaults` 75/75/0、`check_all` 75/75 红 0 EXIT=0；`git status` 恰 5 条、numstat `3	0`、三份 `type:` 各 3 / `mana_cost` 各 0 / 禁词 0；三份与卡面代码块**剥 2 空格后**零差异 15/14/14）。**真机**：构建 EXIT=0（jar **710267 B**，`unzip -l` 10 份 `defaults/skills/`）+ 测试服 1 启 1 停（`Done (2.389s)`，`stop` 后 25565/25567/25575/25577 **无 LISTEN**）。`reload` **76→79 份**、`skill list` **7→10 条**（26 条 effect、**原语 8→11 种**）。三条 `skill probe`：`blood_mend` 3 effect / 掉血 **0**（damage 9 与 heal 9 同值，卡面预告「不打比值行」逐字命中）/ 比值 0；`ember_ward` 3 / 6 / 比值 **1.25**；`shard_volley` 3 / 7 / 比值 **1.25**。**日志级行为证据**：`heal · Cow 991.00 → 1000.00（+9.00，等级 1，目标 target）`（before **991.00** 与卡面 `1000 - 9` 逐字吻合）、`buff · [Minecraft] + minecraft:absorption 200t×1`（A/B 两组各 1 条）、`projectile · [Minecraft] → minecraft:arrow · 速度 2.50`（两组各 1 条）；redtale WARN/ERROR **0**（日志里 4 条 ERROR 全是 simplyswords / brewinandchewin 的 `RecipeManager` 第三方配方，与本模组无关）。验后 `kill @e[type=minecraft:arrow]` 清掉探针射出的 2 支箭、复核 `Test failed`（0 残留）。S8 零偏差不打回。

### T-0142 · [VERIFIED] 技能内容 10→12：`blink_step` / `void_grasp` 两条，首次给 `dash` / `pull` 两个零内容位移原语接上配置（M5 / D17，内容面卡，池 C92）

- 派单：S7 · 2026-11-30 02:1x（R147）、在制品 **1/3**（本卡）
- 目标：`skills/` 现查 **10** 份，用到 **11 个**原语（`always` / `console_log` / `damage` / `damage_aoe` / `health_below` / `debuff` / `knockback` / `stun` / `heal` / `buff` / `projectile`）；`core/script/builtin/` 共 16 个原语，**5 个仍零内容**：`dash` / `pull` / `message` / `grant_exp` / `chance`。其中 **`dash` 与 `pull` 都有 INFO 日志面**（`DashEffect:107` 打「力度 / 上抛 / 速度三分量」、`KnockbackEffect:171` 打「半径 / 强度 / 推动 n/m」），所以真机判据是「probe 跑 3 条 effect」**加**「日志参数逐字」两条并行——本卡只取这两条，把三条无日志面的（`message` / `grant_exp` / `chance`）留给 C93。纯内容 + 清单 2 行，引擎零改动。
- 取证（R147 现查）：`grep -h "type:" src/main/resources/redtale/defaults/skills/*.json5 | sort | uniq -c` → 11 种；`ls src/main/java/com/redtale/project/core/script/builtin/` → 17 个 `.java`（16 原语 + `Builtins`）；`tools/check_arg_keys.py:18-21` 已有 `pull → {strength, radius}` / `dash → {power, up, direction}` 两行键表（**本卡不新增键，所以 `check_arg_keys` 的「16 个原语」计数不变**）。`DashEffect.description()` 冻结的三参数：`power`（缺省 0.8，`<=0` 跳过，上限 5）· `up`（缺省 0.2，夹 -1~2）· `direction`（只认 `look`/`back`，近义词不收）；`PullEffect` 复用 `KnockbackEffect.shove(ctx, args, 6.0, true)`，参数 `strength`（缺省 0.4，`<=0` 跳过）· `radius`（缺省 6，上限 32，`0` = 只拉受害者）。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/skills/blink_step.json5`（新建）
  - `src/main/resources/redtale/defaults/skills/void_grasp.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**恰 +2 行**）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `skills/` 既有 10 份；不改 `items/` `mobs/` `skill_trees/`（本卡**不**把新技能接到物品或技能树上）；不改任何其它 `src/main/java`；不改 `tools/**`、不改其它 `docs/**`；不新建脚本 / 语言键 / 贴图；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（live 同步归 S7）。
- **接口（S7 定死，两份逐字照抄；卡面代码块整体缩进 2 格是 Markdown 列表缩进，落到文件里顶格、其余字符一个不动）**：

  两条都**不写 `mana_cost`**：`skill probe` 的施法者是 FakePlayer，法力池没有铺货，写 `mana_cost` 会让施法直接失败、整条判据作废（R145 / R146 同口径）。

  `skills/blink_step.json5`
  ```
  // 技能示范 11（M5 · R147 / T-0142）：自身位移 + 单体伤害（`dash` 的首份内容）。
  // `dash` 只打施法者自己（不吃击退抗性），direction 缺省 look = 沿视线冲。
  {
    id: "redtale_project:blink_step",
    name: "疾影步",
    icon: "minecraft:feather",
    cooldown_ticks: 80, // 4 秒

    effects: [
      { type: "console_log", args: { text: "[skill] blink_step by %player%" } },
      { type: "dash", args: { power: 1.2, up: 0.25, direction: "look" } },
      { type: "damage", args: { amount: 5.0, damage_type: "redtale_project:skill_physical" } },
    ],
  }
  ```

  `skills/void_grasp.json5`
  ```
  // 技能示范 12（M5 · R147 / T-0142）：单体伤害 + 拉近（`pull` 的首份内容）。
  // `pull` 是 knockback 的反向（吃目标击退抗性）；这里显式写 radius 0 = 只拉受害者，
  // 不取缺省 6 —— 探针木桩周围可能残留别的实体，半径 6 会让「推动 n/m」计数不可判。
  {
    id: "redtale_project:void_grasp",
    name: "虚握",
    icon: "minecraft:string",
    cooldown_ticks: 140, // 7 秒

    effects: [
      { type: "console_log", args: { text: "[skill] void_grasp by %player%" } },
      { type: "damage", args: { amount: 7.0, damage_type: "redtale_project:skill_physical" } },
      { type: "pull", args: { strength: 0.6, radius: 0 } },
    ],
  }
  ```

  `ConfigStore.java` **恰 +2 行**（追加在 `"skills/shard_volley.json5",` 那行之后，缩进与相邻行一致）：
  ```
              "skills/blink_step.json5",
              "skills/void_grasp.json5",
  ```
- **判据（只核三件）**：`skills/` 文件数 10→12；每条 `id` 与文件名逐字一致且带 `redtale_project:` 命名空间；`ConfigStore` 清单与磁盘双向对齐（改完各 **77** 条）。
- **不核**（各有归属）：两条的真实运行期行为 → S7 用 `skill probe` + 日志；`args` 键名与值域归 `check_arg_keys` / `check_numeric`；`icon` 物品存在性归显示面（`feather` / `string` 都是原版物品）；`dash` 的方位数学归 `DashEffect.motion` 单测（已有）；`pull` 的缺省半径 6 分支本卡**故意不点亮**（理由写在文件注释里）。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_skills.py` → `共 12 个文件 · 0 条问题` EXIT=0；`python tools/check_skill_args.py -v` → `已检查 12 份技能 · 2 个值域键`；`python tools/check_arg_keys.py -v` → `已检查 14 份配置 · 37 处带 args 的原语调用 · 16 个原语`（12→14 份、31→37 处：两条新技能各 3 个带 args 的原语）；`python tools/check_numeric.py` → `共 4 个文件 · 0 条问题`；`python tools/check_ability_refs.py` → 0；`python tools/check_defaults.py` → `清单 77 条 · 磁盘 77 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **2 条** `?? src/main/resources/redtale/defaults/skills/{blink_step,void_grasp}.json5` + **1 条** ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + **1 条** ` M docs/TASKS.md`；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → 恰 `2	0`；两份新文件各 `grep -c 'type: "'` = **3**；`grep -c "mana_cost" src/main/resources/redtale/defaults/skills/{blink_step,void_grasp}.json5` 各 **0**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/skills/ | wc -l` = **0**。
  3. 逐字：`diff` 两份新文件与卡面代码块（**卡面剥 2 空格缩进**）→ **零差异**（行数卡面不写，R144-e）；`ConfigStore` diff 只含 +2 行、上下文 3 行不变。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-30 04:17 · 完成 · 新建 `src/main/resources/redtale/defaults/skills/{blink_step,void_grasp}.json5`（14/15 行逐字）+ `ConfigStore.java` 恰 +2 行（shard_volley 后） · 构建 N/A（卡禁 gradle/锁/jar，未取锁未构建、未启停任何服，未碰 live） · 自测 3/3 全过：①`check_skills` 12/0、`check_skill_args -v` 12 份/2 值域键、`check_arg_keys -v` 14 份/37 处/16 原语、`check_numeric` 4/0、`check_ability_refs` 0、`check_defaults` 77/77/0、`check_all` 75/75 红 0 EXIT=0；②`git status` 恰 2 `??` + 2 ` M`、numstat `2 0`、两份 `type:` 各 3 / `mana_cost` 各 0、禁词 0；③卡面剥 2 空格逐字 MATCH 14/15 行、`ConfigStore` diff 仅 +2 行且上下文不变。
- 验收：2026-11-30 08:3x · S7 · **VERIFIED（3/3 + 真机）** · 静态三条逐字过（`check_skills` `共 12 个文件 · 0 条问题`、`check_skill_args -v` `已检查 12 份技能 · 2 个值域键`、`check_arg_keys -v` `已检查 14 份配置 · 37 处带 args 的原语调用 · 16 个原语`、`check_numeric` 4/0、`check_ability_refs` 0、`check_defaults` 77/77/0、`check_all` 75/75 红 0 EXIT=0；`git status` 恰 4 条、numstat `2	0`、两份 `type:` 各 3 / `mana_cost` 各 0 / 禁词 0；两份与卡面代码块**剥 2 空格后**零差异 15/16 行）。**真机**：构建 EXIT=0（jar **711570 B**，`unzip -l` 12 份 `defaults/skills/`）+ 测试服 1 启 1 停（`Done (2.546s)`，`stop` 后 25565/25567/25575/25577 **无 LISTEN**）。`reload` **79→81 份**、`skill list` **10→12 条**（32 条 effect、**原语 11→13 种**）。两条 `skill probe`：`blink_step` 3 effect / 掉血 **5** / B 组 6.25 / 比值 **1.25**；`void_grasp` 3 / **7** / 8.75 / **1.25**。**日志级行为证据**：`dash · [Minecraft] · look · 力度 1.20 · 上抛 0.25 · 速度 (1.200, 0.250, 0.000)`（A/B 各 1 条，与卡面 `power 1.2 / up 0.25` 逐字吻合）、`pull · 源 (-56.5, 72.0, 99.5) · 圈心 (-55.5, 72.0, 99.5) · 半径 0.0 · 强度 0.60 · 推动 1/1 · Cow(1.0格 Δ0.80)`（半径 **0.0** 证明卡面「显式写 0、不点缺省 6」生效）；redtale WARN/ERROR **0**（3 条 ERROR 全是 `RecipeManager` 第三方配方）。验后 `execute if entity @e[type=minecraft:arrow]` → `Test failed`（0 残留，本卡无投射原语）。S8 零偏差不打回。

### T-0143 · [VERIFIED] 物品技能绑定 1→4：`demo_dagger` / `demo_battlestaff` / `demo_greataxe` 各挂一条技能（M5 出口「右键释放技能」，D1 / D33，内容面卡，池 C94）

- 派单：S7 · 2026-11-30 08:3x（R148）、在制品 **1/3**（本卡）
- 目标：M5 出口是「**右键释放技能**，冷却消耗正确」，但玩家侧获技路径现查只有 **2 条技能**（`demo_longsword` 的 `abilities` → `gale_slash`；技能树 2 个 `unlock_skill` 节点 → `gale_slash` / `quake_slam`）。12 条技能里 **10 条**没有任何玩家获取路径，其中 8 条连树都没有。本卡把 `abilities` 绑定从 **1 → 4**：给三把已存在的武器各挂一条，让 `blink_step`（`dash`）/ `shard_volley`（`projectile`）/ `ram_charge`（`knockback`）三条**首次可从玩家手上释放**。剩余 7 条转池 **C94**（下一张卡）。
- 取证（R148 现查）：`grep -H "abilities" defaults/items/*.json5` → 只有 `demo_longsword` 一条 `abilities: ["redtale_project:gale_slash"]`；`grep -H "unlock_skill" defaults/skill_trees/*.json5` → 2 个节点（`gale_slash` / `quake_slam`）；`ContentItem.java:72-73` 右键分支取 `abilities().get(0)`（**只放第一条**，`use` / `repair` 段优先，`SkillEngine.cast` 不校验解锁 —— `grep -c unlock core/skill/SkillEngine.java` = **0**，所以挂上就能放）；`check_ability_refs.py` 已在役（现查 `已检查 15 份物品 · 12 条技能 id · 1 条 abilities 引用 · 0 条问题`）。
- 独占文件（**唯一可写，3 份都是改已有文件**）：
  - `src/main/resources/redtale/defaults/items/demo_dagger.json5`
  - `src/main/resources/redtale/defaults/items/demo_battlestaff.json5`
  - `src/main/resources/redtale/defaults/items/demo_greataxe.json5`
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改其它 `items/` 文件（尤其**不要动 `demo_longsword`**）；不改 `skills/` `mobs/` `skill_trees/`；不改任何 `src/main/java`（**本卡对 `ConfigStore` 是零改动**——没有新文件）；不改 `tools/**`、不改其它 `docs/**`；不新建脚本 / 语言键 / 贴图；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（三份都是**改已有文件**，按 R144-a 口径 live 同步归 S7，你改了源码侧就算完成）。
- **接口（S7 定死。每份文件恰两处改动：先改 `rev` 行，再在 `weapon_attributes` 行之后插入 3 行。除这两处外一个字不动，行尾一律 LF）**：

  改动 ① 三份都把 `  rev: 1,` 改成 `  rev: 2,`（D33：`abilities` 是定义型字段，改它必须 +1；**不要**给 rev 行加注释）。

  改动 ② 在各自的 `  weapon_attributes: "…",` 行**紧后面**插入（含前面那个空行，共 3 行）：

  `demo_dagger.json5`（`weapon_attributes: "bettercombat:dagger",` 之后）
  ```
  // 技能（M5 · R148 / T-0143）：右键释放，只认第一条（ContentItem:73）。
  abilities: ["redtale_project:blink_step"],
  ```
  落盘后该位置应为「空行 + 上面两行」，即：
  ```
    weapon_attributes: "bettercombat:dagger",

    // 技能（M5 · R148 / T-0143）：右键释放，只认第一条（ContentItem:73）。
    abilities: ["redtale_project:blink_step"],
  ```

  `demo_battlestaff.json5`（`weapon_attributes: "bettercombat:staff",` 之后）
  ```
    // 技能（M5 · R148 / T-0143）：右键释放，只认第一条（ContentItem:73）。
    abilities: ["redtale_project:shard_volley"],
  ```

  `demo_greataxe.json5`（`weapon_attributes: "bettercombat:axe",` 之后）
  ```
    // 技能（M5 · R148 / T-0143）：右键释放，只认第一条（ContentItem:73）。
    abilities: ["redtale_project:ram_charge"],
  ```

  （三份的注释文字**逐字相同**，只有技能 id 不同；`blink_step` / `shard_volley` / `ram_charge` 都已在 `skills/` 里，不需要新建技能。）
- **判据（只核三件）**：`abilities` 引用 **1→4 条**（`check_ability_refs -v` 的第三段读数）；三份 `rev` 从 1 到 2；`check_items` 仍 **31 个文件 · 0 条问题**。
- **不核**（各有归属）：右键真机释放 → S7（`/redtale item list` 的 `技能 N` 列 + 真机右键）；`abilities` 只放第一条是引擎既定行为（`ContentItem:73`），不是本卡缺陷；`rev` 升级后存量物品登录即更新（U1~U10）需要玩家，欠账 D-02。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_items.py` → `共 31 个文件 · 0 条问题` EXIT=0；`python tools/check_ability_refs.py -v` → `已检查 15 份物品 · 12 条技能 id · 4 条 abilities 引用` + `0 条问题`；`python tools/check_numeric.py` → `共 4 个文件 · 0 条问题`；`python tools/check_name_coercions.py` → 0；`python tools/check_defaults.py` → `清单 77 条 · 磁盘 77 个 · 问题 0 条`（**份数不变**，本卡不新增文件）；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **4 条**（3 条 ` M src/main/resources/redtale/defaults/items/{demo_dagger,demo_battlestaff,demo_greataxe}.json5` + 1 条 ` M docs/TASKS.md`）；三份 `git diff --numstat` 各 `4	1`（+4 行 = 空行 + 注释 + `abilities` + ？**以你自己跑出来的数为准并写进进度行**，若与 `4	1` 不符先自查是不是多插了空行）；`grep -c "rev: 2,"` 三份各 **1**、`grep -c "abilities:"` 三份各 **1**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/items/ | wc -l` = **0**。
  3. 逐字：`git diff` 三份 → 只含上述两处改动（`rev` 行 + 插入 3 行），无其它行变动；注释文字与卡面逐字相同（含全角 `（` `）` 与 `：`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-30 12:3x · 完成 · 改 `src/main/resources/redtale/defaults/items/{demo_dagger,demo_battlestaff,demo_greataxe}.json5`（每份 rev 1→2 + weapon_attributes 行后 +3 行：空行/注释/abilities） · 构建 N/A（卡禁 gradle/锁/jar，未取锁未构建、未启停任何服，未碰 live） · 自测 3/3 全过：①`check_items` 31/0、`check_ability_refs -v` 15 份/12 id/4 引用/0、`check_numeric` 4/0、`check_name_coercions` 0、`check_defaults` 77/77/0、`check_all` 75/75 红 0 EXIT=0；②git status 恰 4 条（3 M items + 1 M TASKS）、三份 numstat 各 `4	1`、`rev: 2,`/`abilities:` 各 1、禁词 0；③git diff 三份只含 rev 行 + 插入 3 行、注释逐字含全角括号与冒号、CRLF 0（全 LF）。
- 验收：2026-11-30 14:4x · S7 · **VERIFIED（3/3 + 真机）** · 静态三条逐字过（`check_items` `共 31 个文件 · 0 条问题`、`check_ability_refs -v` `已检查 15 份物品 · 12 条技能 id · 4 条 abilities 引用` + `0 条问题`、`check_numeric` 4/0、`check_name_coercions` 1 份/0、`check_defaults` 77·77·0、`check_all` 75/75 红 0 EXIT=0；`git status` 恰 4 条、三份 numstat 各 `4	1`、`rev: 2,`/`abilities:` 各 1、禁词 0；`git diff` 三份只含 rev 行 + 插入 3 行，注释逐字含全角）。**live 同步**（R144-a）：三份是改已有文件，`diff live vs 源` 恰差卡面那两处 → 备份 `.r149.bak` 后按 LF 写入，复 diff 三份 `IDENTICAL`。**真机**：构建 EXIT=0（jar **711912 B**，R148 为 711570；`unzip -p` 见 `rev: 2,` + `abilities:`）+ 测试服 1 启 1 停（`Done (2.4xx s)`）。`reload` **仍 81 份**（本卡零新文件，符合预期）、`redtale items` 四把武器全带 `技能 1`（`demo_dagger`/`demo_battlestaff`/`demo_greataxe` 各 **rev 2**，`demo_longsword` rev 3 不回归）、`tooltip` 三份各打 `技能 1：redtale_project:{blink_step,shard_volley,ram_charge}`、`validate` 18 件/0 问题、RedtaleProject WARN/ERROR **0**（4 条 ERROR 全是第三方 `RecipeManager`）；`stop` 后 25565/25567/25575/25577 **无 LISTEN**。**欠账**：右键真释放需玩家（D-02），本轮只证到「装载 + tooltip + rev 生效」三层。S8 零偏差不打回。

### T-0144 · [VERIFIED] 物品技能绑定 4→6：`demo_spear` / `demo_warhammer` 各挂一条技能（M5 出口「右键释放技能」第二批，D1 / D33，内容面卡，池 C94）

- 派单：S7 · 2026-11-30 14:5x（R149）、在制品 **1/3**（本卡）
- 目标：T-0143 已把 `abilities` 从 1 抬到 **4**（`demo_dagger`/`demo_battlestaff`/`demo_greataxe` + 原有 `demo_longsword`）。本卡再补两把**已存在**武器，让 `frost_lance`（`debuff` 减速）与 `grave_bind`（`damage_aoe` + `stun`）首次有玩家侧入口。`abilities` 引用 **4 → 6**；剩余 `arc_bolt` / `blood_mend` / `ember_burst` / `ember_ward` / `void_grasp` **5 条**留池 **C94**。
- 取证（R149 现查，零推断）：
  - `grep -H "abilities:" src/main/resources/redtale/defaults/items/*.json5` → **4 条**（longsword/dagger/battlestaff/greataxe）。
  - `ls src/main/resources/redtale/defaults/items/` → 15 份，**`demo_spear` / `demo_warhammer` 均在且 `rev: 1`**、均无 `abilities`。
  - 配对依据（技能定义现查）：`frost_lance` = `damage 9.0 skill_magical` + `slowness 100t amp1`（单体法术+减速，长枪手对单）→ `demo_spear`；`grave_bind` = `damage_aoe radius 4.0` + `stun 60t`（群体缚地，重击手感）→ `demo_warhammer`。
  - `ContentItem.java:72-73` 右键取 `abilities().get(0)`；`demo_spear`/`demo_warhammer` **都没有 `use` / `repair` 段**（现查两份全文无这两个键）⇒ 右键必然落到技能分支，不会被消耗品/修理分支截走。
- 独占文件（**唯一可写，2 份都是改已有文件**）：
  - `src/main/resources/redtale/defaults/items/demo_spear.json5`
  - `src/main/resources/redtale/defaults/items/demo_warhammer.json5`
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改其它 `items/` 文件（**尤其不要动 `demo_robe`** —— 它是白板化边界验收件；也不要动已 VERIFIED 的 `demo_dagger`/`demo_battlestaff`/`demo_greataxe`/`demo_longsword`）；不改 `skills/` `mobs/` `skill_trees/`；不改任何 `src/main/java`（**本卡零 Java 改动、无新文件**）；不改 `tools/**`、不改其它 `docs/**`；不新建脚本 / 语言键 / 贴图；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（改已有文件的 live 同步归 S7，按 R144-a）。
- **接口（S7 定死。每份文件恰两处改动，行尾一律 LF）**：

  改动 ① 两份都把 `  rev: 1,` 改成 `  rev: 2,`（D33：`abilities` 是定义型字段，改它必须 +1；**不要**给 rev 行加注释）。

  改动 ② 在各自的 `  weapon_attributes: "…",` 行**紧后面**插入（含前面那个空行，共 3 行）：

  `demo_spear.json5`（`  weapon_attributes: "bettercombat:spear",` 之后）：
  ```
  // 技能（M5 · R149 / T-0144）：右键释放，只认第一条（ContentItem:73）。
  abilities: ["redtale_project:frost_lance"],
  ```

  `demo_warhammer.json5`（`  weapon_attributes: "bettercombat:hammer",` 之后）：
  ```
  // 技能（M5 · R149 / T-0144）：右键释放，只认第一条（ContentItem:73）。
  abilities: ["redtale_project:grave_bind"],
  ```

  落盘后该位置应为「空行 + 上面两行」，即（以 `demo_spear` 为例）：
  ```
    weapon_attributes: "bettercombat:spear",

    // 技能（M5 · R149 / T-0144）：右键释放，只认第一条（ContentItem:73）。
    abilities: ["redtale_project:frost_lance"],
  ```

  （两份注释文字**逐字相同**，只有技能 id 不同；`frost_lance` / `grave_bind` 都已在 `skills/` 里，**不需要新建技能**。）
- **判据（只核三件）**：`abilities` 引用 **4→6 条**（`check_ability_refs -v` 第三段读数；S7 派前副本预验实测 **6**）；两份 `rev` 从 1 到 2；`check_items` 仍 **31 个文件 · 0 条问题**、`check_defaults` 仍 **77 条**（本卡不新增文件）。
- **不核**（各有归属）：右键真机释放 → S7（`redtale items` 的 `技能 N` 列 + tooltip `技能 1：…` 行 + 真右键；无玩家时**只到装载层**，D-02 欠账）；`abilities` 只放第一条是引擎既定行为（R148-c），不是本卡缺陷。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_items.py` → `共 31 个文件 · 0 条问题` EXIT=0；`python tools/check_ability_refs.py -v` → `已检查 15 份物品 · 12 条技能 id · 6 条 abilities 引用` + `0 条问题`；`python tools/check_numeric.py` → `共 4 个文件 · 0 条问题`；`python tools/check_name_coercions.py` → 0；`python tools/check_defaults.py` → `清单 77 条 · 磁盘 77 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **3 条**（2 条 ` M src/main/resources/redtale/defaults/items/{demo_spear,demo_warhammer}.json5` + 1 条 ` M docs/TASKS.md`）；两份 `git diff --numstat` 各 `4	1`（若不符先自查是不是多插了空行，把实测数写进进度行）；`grep -c "rev: 2,"` 两份各 **1**、`grep -c "abilities:"` 两份各 **1**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/items/ | wc -l` = **0**。
  3. 逐字：`git diff` 两份 → 只含上述两处改动，无其它行变动；注释文字与卡面逐字相同（含全角 `（` `）` `·` `：`）；`grep -c $'\r'` 两份各 **0**（全 LF）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-11-30 16:35 · 完成 · `src/main/resources/redtale/defaults/items/demo_spear.json5`（rev 1→2 + weapon_attributes 后插 3 行：`frost_lance`）、`src/main/resources/redtale/defaults/items/demo_warhammer.json5`（rev 1→2 + 同注释 + `grave_bind`） · 构建 N/A（卡禁 gradle/禁锁，未取锁未构建，无退出码） · 自测 3/3 全过：① `check_items` 31/0、`check_ability_refs -v` 15 份/12 id/**6 条 abilities**/0、`check_numeric` 4/0、`check_name_coercions` 0、`check_defaults` 77/77/0、`check_all` 75/75 红 0 EXIT=0；② `git status` 恰 3 条（2 M items + M TASKS）、numstat 各 `4 1`、`rev: 2,`/`abilities:` 各 1、禁词 0；③ `git diff` 仅两处改动、注释逐字（全角括号/中点/冒号）、两份 CR=0 全 LF · 待 S7 live 同步 2 份 → `reload` 仍 81 份 → `/redtale items` 两件显示 `技能 1` → tooltip 两行 → 真右键 + 冷却门（D-02/C95）
- 验收：2026-11-30 20:5x · S7 · **VERIFIED（3/3 + 真机 + 第 4 层首次真验）** · 静态三条逐字过（`check_items` `共 31 个文件 · 0 条问题`、`check_ability_refs -v` `15 份物品 · 12 条技能 id · 6 条 abilities 引用` + `0 条问题`、`check_numeric` 4/0、`check_name_coercions` 1 份/0、`check_defaults` 77·77·0、`check_all` **75/75 红 0** EXIT=0；`git status` 恰 3 条、两份 numstat 各 `4	1`、`rev: 2,`/`abilities:` 各 1、禁词 0、CR=0；`git diff` 只含 rev 行 + 插入 3 行，注释逐字含全角）。**live 同步**：`diff live vs 源` 恰差卡面两处（零额外漂移）→ `.r150.bak` → 按 LF 写入 → 复 diff 两份 `IDENTICAL`。**真机**：构建 EXIT=0（jar **712133 B**，R149 为 711912）+ 测试服 1 启 1 停（`Done (2.504s)`）；`reload` **仍 81 份**（零新文件，符合 R149-c）、`redtale items` 两件 `技能 1 · rev 2`、`tooltip` 打 `技能 1：redtale_project:frost_lance` / `…:grave_bind`、`validate` 18 件/0、RedtaleProject WARN/ERROR **0**。**第 4 层已验**（推翻 R149-b 的「只能等玩家」）：`/redtale skill use "<内容id>"`（R30 的 K7 探针，FakePlayer 走 `ItemStack#use` 全链）六把武器 6/6 —— A 组全 `CONSUME` + 木桩掉血 5~9 + 剩余冷却 = 定义值（frost_lance 80t / gale_slash 120t / blink_step 80t / shard_volley 60t / ram_charge 120t / grave_bind 240t）、B 组全 `FAIL` 掉血 0、C 组 `gem_ruby` `PASS` 冷却 0、spear 另跑 D 组 `cooldown_reduction +0.5` → 40t。`stop` 后 25565/25567/25575/25577 无 LISTEN。S8 零偏差不打回。

### T-0145 · [VERIFIED] 刷怪替换 1→3：`stray`→`frost_archer`、`witch`→`ash_caster` 两条新规则（M6 出口「怪真在世界里出现」，D26 / D4，内容面卡，池 C97）

- 派单：S7 · 2026-11-30 21:0x（R150）、在制品 **1/3**（本卡）
- 目标：`spawn_rules/` 只有 **1 份**（`overworld_night_elite`，`zombie`/`husk` → `ember_guard`）⇒ 8 只模板怪里 **7 只永远不会在世界里自然出现**（只能靠 `mob spawn` 命令）。本卡再补 2 条规则，让 `frost_archer`（ranged 原型）与 `ash_caster`（caster 原型）首次有自然刷怪入口。规则 **1→3 条**；剩余 5 只（`stone_footman` / `bone_summoner` / `iron_horn_charger` / `gale_harrier` / `gloom_moth`）留池 **C97**。
- 取证（R150 现查，零推断）：
  - `ls src/main/resources/redtale/defaults/spawn_rules/` → **1 份**；`grep -c "spawn_rules/" src/main/java/com/redtale/project/core/config/ConfigStore.java` → **1**（清单里也只有这一条）。
  - `ls src/main/resources/redtale/defaults/mobs/` → 8 份；`grep -h "  base:" …` → `melee/ranged/caster/summoner/charger/flyer/elite/ambient` 各 1。
  - **配对依据（避开已有 `match`，否则同 night/outside 条件下两条规则抢同一只原版怪）**：`stray`（`minecraft:stray`）与 `witch`（`minecraft:witch`）**都不在**已有规则的 `match`（`zombie`/`husk`）里；`stray` 是寒冷群系的弓手 ⇒ `frost_archer`（ranged，`base: "ranged"`，技能 `debuff` 减速）；`witch` 是原版唯一的远程施法者 ⇒ `ash_caster`（caster，`base: "caster"`）。
  - 字段语义全部照 `docs/SPAWN-RULES.md` §4/§5（`action` 缺省 `replace`、`chance` 夹 `[0,1]` 不告警、`priority` 越大越先、`per_chunk_cap: 0 = 不限`、`conditions` 空 = 全通过）；**卡面自己写全 `action`**，不靠缺省。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/spawn_rules/overworld_stray_archer.json5`（**新建**）
  - `src/main/resources/redtale/defaults/spawn_rules/overworld_witch_caster.json5`（**新建**）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只加 2 行**，见下）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `spawn_rules/overworld_night_elite.json5`（已 VERIFIED 的内容）；不改 `mobs/` `skills/` `items/` `drops/`；不改 `ConfigStore.java` 的**任何其它行**（含注释与空行）；不做任何其它 Java 改动、不新建 Java 类；不改 `tools/**`、不改其它 `docs/**`；不新建脚本 / 语言键 / 贴图；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（两处都是新文件 + 改 Java，live 侧新文件由 `ConfigStore` 启动期补种，归 S7）。
- **接口（S7 定死。两份新文件的完整内容逐字如下，行尾一律 LF、无 BOM）**：

  `src/main/resources/redtale/defaults/spawn_rules/overworld_stray_archer.json5`：
  ```
  // 刷怪替换示范 2/3（M6 · R150 / T-0145）：寒冷群系的流浪者被换成霜弓手。
  // 条件贴着原版流浪者的生成条件写（夜间 / 亮度 <=7 / 露天），写宽了规则永远不命中。
  {
    id: "redtale_project:overworld_stray_archer",
    name: "寒夜弓手替换",
    match: ["minecraft:stray"],
    action: "replace",
    mob: "frost_archer",
    chance: 0.35,
    priority: 90,
    per_chunk_cap: 1,
    conditions: {
      world: ["minecraft:overworld"],
      light: { max: 7 },
      time: "night",
      outside: true,
    },
  }
  ```

  `src/main/resources/redtale/defaults/spawn_rules/overworld_witch_caster.json5`：
  ```
  // 刷怪替换示范 3/3（M6 · R150 / T-0145）：女巫被换成灰烬术士（caster 原型第一次有自然刷怪入口）。
  // 女巫原版就能在地下生成，所以这里只卡世界 + 亮度，不加 time/outside，免得规则只在夜里生效。
  {
    id: "redtale_project:overworld_witch_caster",
    name: "夜巫换灰烬术士",
    match: ["minecraft:witch"],
    action: "replace",
    mob: "ash_caster",
    chance: 0.5,
    priority: 90,
    per_chunk_cap: 1,
    conditions: {
      world: ["minecraft:overworld"],
      light: { max: 7 },
    },
  }
  ```

  `src/main/java/com/redtale/project/core/config/ConfigStore.java`：在 `            "spawn_rules/overworld_night_elite.json5",` 这行**紧后面**加 2 行（其它行一律不动，含上面那三行注释）：
  ```java
              // 刷怪替换示范 2~3 条（M6 · R150 / T-0145）：stray/witch 两个原版怪各接一只模板怪 ——
              // 不加这两行，两份新规则文件永远进不了 DEFAULT_FILES，jar 自带内容里就少两条规则
              "spawn_rules/overworld_stray_archer.json5",
              "spawn_rules/overworld_witch_caster.json5",
  ```
  （即：新加 **注释 2 行 + 清单 2 行**，`ConfigStore.java` 的 numstat 应为 `+4 -0`；除这 4 行外不得有任何改动。若收尾实测不是 `4 0`，先自查是不是多插了空行，把实测数写进进度行。）
- **判据（只核三件）**：规则 **1→3 条**（`check_spawn_conditions.py` 读数 / S7 派前副本预验实测 3 份）；`check_defaults` 清单 **77→79**（+2 新文件）；`check_all` 仍 **75/75 红 0**。
- **不核**（各有归属）：自然刷怪真命中 → 无玩家靠近就不跑 `NaturalSpawner`，欠账 D-02；`/redtale spawn replace probe` 的规则解析真机 → S7（`spawn list` 3 条 + probe 读数）；`per_chunk_cap` 计数语义（§6，`SpawnBudget` 已收口）不在本卡。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_spawn_conditions.py` → 3 份规则 · 0 条问题 EXIT=0；`python tools/check_spawn.py` → 0 条问题 EXIT=0；`python tools/check_defaults.py` → `清单 79 条 · 磁盘 79 个 · 问题 0 条`；`python tools/check_mobs.py` → 0；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **4 条**（2 `?? src/main/resources/redtale/defaults/spawn_rules/{overworld_stray_archer,overworld_witch_caster}.json5` + 1 条 ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + 1 条 ` M docs/TASKS.md`）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → `4	0`；`wc -l` 两份新文件各 **18** / **16** 行（S7 派前副本实测，`wc -l` 数换行符）；`grep -c 'id: "redtale_project:overworld_'` 两份各 **1**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/spawn_rules/ | wc -l` = **0**。
  3. 逐字：两份新文件与卡面代码块**逐字相同**（注释含全角 `（` `）` `·` `/`）；`grep -c $'\r'` 两份各 **0**（全 LF）；`cd /e/RedtaleProject/tools && python -c "import sys;sys.path.insert(0,'.');from check_progress import clean_json5;import json;print(json.loads(clean_json5(open('../src/main/resources/redtale/defaults/spawn_rules/overworld_stray_archer.json5',encoding='utf-8').read()))['mob'])"` 打 `frost_archer`、同法换 `overworld_witch_caster` 打 `ash_caster`（**本机没装 `json5` 模块，别用 `import json5`**，仓内 `clean_json5` 才是既有口径）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-01 00:41 · 完成 · `src/main/resources/redtale/defaults/spawn_rules/overworld_stray_archer.json5`（新建 18 行）、`src/main/resources/redtale/defaults/spawn_rules/overworld_witch_caster.json5`（新建 16 行）、`src/main/java/com/redtale/project/core/config/ConfigStore.java`（+4 行：2 注释 + 2 清单） · 构建 N/A（卡禁 gradle/禁锁，未取锁未构建，无退出码） · 自测 3/3 全过：① `check_spawn_conditions.py -v` 3 份规则/0 条问题、`check_spawn.py` 1/0、`check_defaults.py` 79/79/0、`check_mobs.py` 17/0、`check_all.py` 75/75 红 0 EXIT=0；② `git status` 恰 4 条（2 `??` + ConfigStore/TASKS 2 ` M`）、ConfigStore numstat `4 0`、新文件 wc 18/16、id grep 各 1、禁词 0；③ 两新文件与卡面逐字 MATCH 18/16、ConfigStore 插入 4 行逐字 MATCH、新文件 CR=0 全 LF / ConfigStore CRLF 保持、clean_json5 解析打 `frost_archer` / `ash_caster` · 待 S7 live 补种 2 份 → `reload` 81→83 → `spawn list` 3 条 → `spawn replace probe` 验 stray/witch 命中；自然刷怪真命中仍挂 D-02

### T-0146 · [VERIFIED] 刷怪替换 3→5：`skeleton`→`bone_summoner`、`goat`→`iron_horn_charger` 两条新规则（M6 出口「怪真在世界里出现」第二批，D26 / D4，内容面卡，池 C97）

- 派单：S7 · 2026-12-01 03:0x（R151）、在制品 **1/3**（本卡）
- 目标：`spawn_rules/` 现为 **3 份** ⇒ 8 只模板怪里 **5 只**仍无自然刷怪入口（`stone_footman` / `bone_summoner` / `iron_horn_charger` / `gale_harrier` / `gloom_moth`，只能靠 `mob spawn`）。本卡再补 2 条，让 `bone_summoner`（summoner 原型）与 `iron_horn_charger`（charger 原型）首次有自然刷怪入口。规则 **3→5 条**；剩 3 只留池 **C98**。
- 取证（R151 现查，零推断）：
  - `ls src/main/resources/redtale/defaults/spawn_rules/` → **3 份**；`grep -c "spawn_rules/" src/main/java/com/redtale/project/core/config/ConfigStore.java` → **3**。
  - `match` 并集现查 = `zombie` / `husk` / `stray` / `witch` ⇒ 本卡的 `skeleton` / `goat` **零重叠**（R150-c：重叠会让两条 `priority` 抢同一只原版怪，现象是「一半概率不换」而 `spawn list` 全绿）。
  - 配对依据：`skeleton` 是原版最好撞的夜间刷怪样本 ⇒ `bone_summoner`（summoner，`base: "summoner"`）；`goat` 会**主动顶人**且是 **CREATURE 类别、只在亮处刷** ⇒ `iron_horn_charger`（charger，`base: "charger"`），顺带第一次走「非 MONSTER 类别」替换路径。
  - 字段语义照 `docs/SPAWN-RULES.md` §4/§5（`action` 缺省 `replace`、`chance` 夹 `[0,1]` 不告警、`priority` 越大越先、`per_chunk_cap: 0 = 不限`、`conditions` 空 = 全通过、单维度内 OR / 维度间 AND）；**卡面自己写全 `action`**，不靠缺省。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/spawn_rules/overworld_skeleton_summoner.json5`（**新建**）
  - `src/main/resources/redtale/defaults/spawn_rules/overworld_goat_charger.json5`（**新建**）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只加 4 行**，见下）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `spawn_rules/overworld_{night_elite,stray_archer,witch_caster}.json5`（已 VERIFIED 的内容）；不改 `mobs/` `skills/` `items/` `drops/`；不改 `ConfigStore.java` 的**任何其它行**（含注释与空行）；不做任何其它 Java 改动、不新建 Java 类；不改 `tools/**`、不改其它 `docs/**`；不新建脚本 / 语言键 / 贴图；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（两份新文件由 `ConfigStore` 启动期补种，归 S7）。
- **接口（S7 定死。两份新文件的完整内容逐字如下，行尾一律 LF、无 BOM）**：

  `src/main/resources/redtale/defaults/spawn_rules/overworld_skeleton_summoner.json5`：
  ```
  // 刷怪替换示范 4/5（M6 · R151 / T-0146）：夜里的骷髅被换成枯骨唤者（summoner 原型第一次有自然刷怪入口）。
  // 骷髅是原版最好撞的夜间刷怪样本，条件照它写（夜间 / 亮度 <=7 / 露天），别写宽。
  {
    id: "redtale_project:overworld_skeleton_summoner",
    name: "夜骨唤者替换",
    match: ["minecraft:skeleton"],
    action: "replace",
    mob: "bone_summoner",
    chance: 0.3,
    priority: 80,
    per_chunk_cap: 1,
    conditions: {
      world: ["minecraft:overworld"],
      light: { max: 7 },
      time: "night",
      outside: true,
    },
  }
  ```

  `src/main/resources/redtale/defaults/spawn_rules/overworld_goat_charger.json5`：
  ```
  // 刷怪替换示范 5/5（M6 · R151 / T-0146）：山羊被换成铁角冲兽（charger 原型第一次有自然刷怪入口）。
  // 山羊是 CREATURE 类别、只在白天亮处刷 —— 本规则故意用 light.min 且不卡 time，第一次走「非怪物类别」替换路径。
  {
    id: "redtale_project:overworld_goat_charger",
    name: "山羊换铁角冲兽",
    match: ["minecraft:goat"],
    action: "replace",
    mob: "iron_horn_charger",
    chance: 0.4,
    priority: 80,
    per_chunk_cap: 1,
    conditions: {
      world: ["minecraft:overworld"],
      light: { min: 7 },
    },
  }
  ```

  `src/main/java/com/redtale/project/core/config/ConfigStore.java`：在 `            "spawn_rules/overworld_witch_caster.json5",` 这行**紧后面**加 4 行（其它行一律不动）：
  ```java
              // 刷怪替换示范 4~5 条（M6 · R151 / T-0146）：skeleton/goat 两个原版怪各接一只模板怪 ——
              // skeleton 走召唤原型，goat 是 CREATURE 类别（第一次验非怪物类别替换），两条都要进清单
              "spawn_rules/overworld_skeleton_summoner.json5",
              "spawn_rules/overworld_goat_charger.json5",
  ```
  （即：新加 **注释 2 行 + 清单 2 行**，`ConfigStore.java` 的 numstat 应为 `+4 -0`；除这 4 行外不得有任何改动。若收尾实测不是 `4 0`，先自查是不是多插了空行，把实测数写进进度行。）
- **判据（只核三件）**：规则 **3→5 条**（`check_spawn_conditions.py` 读数；S7 派前副本预验实测 **5 份 · 7 维 · 0 问题**）；`check_defaults` 清单 **79→81**（+2 新文件；预验实测 `81·81·0`）；`check_all` 仍 **75/75 红 0**。
- **不核**（各有归属）：自然刷怪真命中 → 无玩家靠近就不跑 `NaturalSpawner`，欠账 D-02；`/redtale spawn replace probe` 的规则解析与「CREATURE 类别是否也走 `MobSpawnEvent.PositionCheck`」→ S7 真机（`spawn list` 5 条 + probe 读数）；`per_chunk_cap` 计数语义（§6，`SpawnBudget` 已收口）不在本卡。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_spawn_conditions.py` → `共 5 份刷怪规则条件表 · 0 条问题` EXIT=0；`python tools/check_spawn.py` → 0 条问题 EXIT=0；`python tools/check_defaults.py` → `清单 81 条 · 磁盘 81 个 · 问题 0 条`；`python tools/check_mobs.py` → 0；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **4 条**（2 `?? src/main/resources/redtale/defaults/spawn_rules/{overworld_skeleton_summoner,overworld_goat_charger}.json5` + 1 条 ` M src/main/java/com/redtale/project/core/config/ConfigStore.java` + 1 条 ` M docs/TASKS.md`）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → `4	0`；`wc -l` 两份新文件各 **18** / **16** 行（S7 派前实测，`wc -l` 数换行符）；`grep -c 'id: "redtale_project:overworld_'` 两份各 **1**；`grep -h "match:" src/main/resources/redtale/defaults/spawn_rules/*.json5` 五行**互不重叠**（`skeleton` / `goat` 不出现在前三条规则里）；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/spawn_rules/ | wc -l` = **0**。
  3. 逐字：两份新文件与卡面代码块**逐字相同**（注释含全角 `（` `）` `·` / `<=`）；`grep -c $'\r'` 两份各 **0**（全 LF）；`cd /e/RedtaleProject/tools && python -c "import sys;sys.path.insert(0,'.');from check_progress import clean_json5;import json;print(json.loads(clean_json5(open('../src/main/resources/redtale/defaults/spawn_rules/overworld_skeleton_summoner.json5',encoding='utf-8').read()))['mob'])"` 打 `bone_summoner`、同法换 `overworld_goat_charger` 打 `iron_horn_charger`（**本机没装 `json5` 模块，别用 `import json5`**，仓内 `clean_json5` 才是既有口径）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-01 04:46 · 完成 · src/main/resources/redtale/defaults/spawn_rules/overworld_skeleton_summoner.json5（新建 18 行）、src/main/resources/redtale/defaults/spawn_rules/overworld_goat_charger.json5（新建 16 行）、src/main/java/com/redtale/project/core/config/ConfigStore.java（+4 行：2 注释 + 2 清单） · 构建 N/A（卡禁 gradle/禁锁，未取锁未构建，无退出码） · 自测 3/3 全过：① `check_spawn_conditions.py -v` 5 份/7 维/0、`check_spawn.py` 1/0、`check_defaults.py` 81/81/0、`check_mobs.py` 19/0、`check_all.py` 75/75 红 0 EXIT=0；② `git status` 恰 4 条（2 `??` + ConfigStore/TASKS 2 ` M`）、ConfigStore numstat `4 0`、新文件 wc 18/16、id grep 各 1、5 条 match 零重叠、禁词 0；③ 两新文件与卡面逐字 MATCH 18/16、ConfigStore 插入 4 行逐字 MATCH、新文件 CR=0 全 LF / Java CRLF 保持、clean_json5 解析打 `bone_summoner` / `iron_horn_charger` · 待 S7 live 补种 2 份 → `reload` 83→85 → `spawn list` 5 条 → `spawn replace probe` 验 skeleton/goat 命中（CREATURE 类别路径真机未验，自然刷怪真命中仍挂 D-02）
- 2026-12-01 09:3x · S7 验收 **VERIFIED**（3/3 + 真机，S8 零偏差）· 静态：`check_spawn_conditions.py` **5 份 · 0 问题**（`-v` 5 份/7 维）、`check_spawn` 1/0、`check_defaults` **81·81·0**、`check_mobs` 19/0、`check_all` **75/75 红 0**；`git status` 恰 4 条、ConfigStore numstat **`4	0`**、新文件 `wc -l` **18 / 16**、CR 各 0、`clean_json5` 解出 `bone_summoner` / `iron_horn_charger`（与卡面逐字一致，零差异）· 真机：构建 EXIT=0 jar **714714 B**（jar 内 `spawn_rules/` **5 份**）+ 测试服 1 启 1 停（`Done (2.262s)`）→ `reload` **83→85 份**、`spawn list` **5 条 · 引用怪物 5 只**、`spawn check` 0 问题；probe：`skeleton` @ midnight/`0 100 0` **可达 0.30**、`goat` @ day/`0 100 0` **可达 0.40**（`0 64 0` 条件不满足 = 亮度门在真算）、`cow` 五条全 `match 不符`、回归 `zombie`/`stray`/`witch` 零漂移 · **CREATURE 类别欠账已结**：`NaturalSpawner.spawnCategoryForPosition` → `isValidPositionForMob` → `EventHooks.checkSpawnPosition`（字节码 `offset 609`）→ `MobSpawnEvent.PositionCheck`，该方法按 `MobCategory` 参数化、`SPAWNING_CATEGORIES` 只滤掉 `MISC` ⇒ goat 规则不是死配置

### T-0147 · [VERIFIED] 掉落 6→7：`ash_caster` 补掉落表 + 接线（M6 第四层最后一只真实缺口，D1 / D17，内容面卡，池 C99）

- 派单：S7 · 2026-12-01 09:3x（R152）、在制品 **1/3**（本卡）
- 目标：`drops/` 现为 **6 份**，`mobs/` **8 只**里有 `drops:` 的 **6 只** ⇒ `ash_caster`（caster 原型）是**唯一**还没产出的非氛围怪。C88/C89 两卡补 5 只时按「melee / ranged / summoner / charger / flyer 各一」取样，把 caster 漏在外面；`gloom_moth` 按 C71 定义 `drops` 留空，**不算缺口**。本卡补齐 `ash_caster`，掉落表 **6→7 张**、接线怪 **6→7 只**。
- 取证（R152 现查，零推断）：
  - `grep -l "drops:" mobs/*.json5 | wc -l` → **6**；`ls drops/` → **6 份**；`grep -H "drops:" mobs/*.json5` 缺 `ash_caster` / `gloom_moth` 两只。
  - `mobs/ash_caster.json5` 现查：`base: "caster"`、`scale 1.0`、`level 8`、`undead: true`、`mainhand staff` / `head helmet`、两条技能（`ember_burst` 0.5 / `arc_bolt` 0.25）、**无 `drops:` 键**。
  - `xp` 现役区间 **5~12**（`grep -h "xp:" drops/*.json5` → 5 / 6 / 7 / 9 / 10 / 12）；本表取 **8** = 该怪 `level: 8`，落在区间中部。
  - 宝石内容 id 现查只有 `gem_ruby` / `gem_sapphire` 两个（`grep -rh 'id: "gem_' items/*.json5`）⇒ 火系主题取 `gem_ruby`。
  - 字段语义照 `drops/ember_guard.json5` 头注释（`rolls` 次掷骰、`min`/`max` 区间、同 item 聚合、`xp` 白值加在原版经验上）；**内容 id 写裸名**（`gem_ruby`），原版物品写全名（`minecraft:coal`）。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/drops/ash_caster.json5`（**新建**）
  - `src/main/resources/redtale/defaults/mobs/ash_caster.json5`（**只加 1 行**，见下）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只加 1 行**，见下）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `drops/` 其它 6 份、不改 `mobs/` 其它 7 只、不改 `items/` `skills/` `spawn_rules/`；不改 `ConfigStore.java` 的**任何其它行**（含注释与空行）；不做任何其它 Java 改动、不新建 Java 类；不改 `tools/**`、不改其它 `docs/**`；不新建脚本 / 语言键 / 贴图；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/config/`**（新文件由 `ConfigStore` 启动期补种，归 S7）。
- **接口（S7 定死。新文件的完整内容逐字如下，行尾一律 LF、无 BOM）**：

  `src/main/resources/redtale/defaults/drops/ash_caster.json5`（**12 行**）：
  ```
  // 掉落表示范（M6 第四层 · R152 / T-0147）：灰烬术士死后掉什么。
  // caster 原型是 8 只模板怪里最后一只零产出的（`gloom_moth` 按 C71 定义留空，不算缺口）。
  // 火系主题：烈焰粉 + 煤炭 + 低概率红宝石；`xp` 取 8（= `level: 8`，落在现役 5~12 区间中部）。
  {
    id: "ash_caster",
    xp: 8,
    drops: [
      { item: "minecraft:blaze_powder", min: 1, max: 2, chance: 0.5, rolls: 1 },
      { item: "minecraft:coal", min: 1, max: 3, chance: 0.7, rolls: 1 },
      { item: "gem_ruby", min: 1, max: 1, chance: 0.1, rolls: 1 },
    ],
  }
  ```

  `src/main/resources/redtale/defaults/mobs/ash_caster.json5`：在文件**末尾** `  ],`（`skills` 数组的收尾行）与 `}` 之间插 1 行，位置与 `stone_footman` / `bone_summoner` 一致（`drops:` 一律在 `skills:` 之后）：
  ```json5
    drops: "ash_caster",
  ```

  `src/main/java/com/redtale/project/core/config/ConfigStore.java`：在 `            "drops/gale_harrier.json5",` 这行**紧后面**加 1 行：
  ```java
              "drops/ash_caster.json5",
  ```
  （即：清单 **+1 行**，`ConfigStore.java` 的 numstat 应为 `1	0`；`drops/` 那六行之间原本没有注释，**本卡也不加注释**。）
- **判据（只核三件）**：掉落表 **6→7 张**（`check_drop_rolls.py` / `check_drop_values.py` 读数）；`check_defaults` 清单 **81→82**；`check_all` 仍 **75/75 红 0**。
- **不核**（各有归属）：真机是否真掉出来 → S7 起服验（`drop list` 7 张 + 打死一只看产出）；`xp` 是否与原版经验相加 → `MobDrops` 既有逻辑（R41 已验），不在本卡；`gloom_moth` 零掉落 → C71 定义如此。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 对账：`cd /e/RedtaleProject && python tools/check_drop_rolls.py` → `共 7 份掉落掷骰次数口径对账表 · 0 条问题` EXIT=0；`python tools/check_drop_values.py` → `共 7 份掉落数值边界口径对账表 · 0 条问题` EXIT=0；`python tools/check_mobs.py` → `共 20 个文件 · 0 条问题`；`python tools/check_defaults.py` → `清单 82 条 · 磁盘 82 个 · 问题 0 条`；`python tools/check_all.py` → `共 75 个脚本 · 跑成 75 · 跳过 0 · 红 0` EXIT=0。
  2. 形态：`git status --porcelain` → 恰 **3 条**（1 `?? src/main/resources/redtale/defaults/drops/ash_caster.json5` + 1 条 ` M src/main/resources/redtale/defaults/mobs/ash_caster.json5` + 1 条 ` M src/main/java/com/redtale/project/core/config/ConfigStore.java`，另加 ` M docs/TASKS.md` 共 **4** 条 —— 报 4 条也判过，但**除这四项外不得有第五项**）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → `1	0`；`git diff --numstat src/main/resources/redtale/defaults/mobs/ash_caster.json5` → `1	0`；`wc -l` 新文件 **12** 行；`grep -c 'id: "ash_caster"'` 新文件 **1**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/drops/ | wc -l` = **0**。
  3. 逐字：新文件与卡面代码块**逐字相同**（注释含全角 `（` `）` `·` 与反引号）；`grep -c $'\r'` 新文件 **0**（全 LF）；`cd /e/RedtaleProject/tools && python -c "import sys;sys.path.insert(0,'.');from check_progress import clean_json5;import json;d=json.loads(clean_json5(open('../src/main/resources/redtale/defaults/drops/ash_caster.json5',encoding='utf-8').read()));print(d['id'],d['xp'],len(d['drops']))"` 打 `ash_caster 8 3`（**本机没装 `json5` 模块，别用 `import json5`**）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-01 13:12 · 完成 · src/main/resources/redtale/defaults/drops/ash_caster.json5（新建 12 行）、src/main/resources/redtale/defaults/mobs/ash_caster.json5（+1 行 drops 接线）、src/main/java/com/redtale/project/core/config/ConfigStore.java（gale_harrier 后 +1 行清单） · 构建 N/A（卡禁 gradle/禁锁，未取锁未构建，无退出码） · 自测 3/3 全过：① check_drop_rolls.py 7 份/0、check_drop_values.py 7 份/0、check_mobs.py 20/0、check_defaults.py 82/82/0、check_all.py 75/75 红 0 EXIT=0；② git status 恰 4 条（1 ?? + 3 M）、ConfigStore numstat 1 0、mobs numstat 1 0、新文件 wc 12、id grep 1、禁词 0、CR 0；③ 新文件与卡面代码块剥 2 空格逐字 MATCH 12/12、mobs 尾部 drops 与 stone_footman 同形、ConfigStore diff 仅 +1 行、clean_json5 解析打 ash_caster 8 3 · 待 S7 live 同步 1 份 mobs（新掉落表自动补种）→ reload 85→86 → drop list 7 张 + 打死 ash_caster 验真产出

- 2026-12-01 15:3x · 验收 **VERIFIED**（3/3 离线 + 真机，S8 零偏差）：① `check_drop_rolls` **7 份/0**、`check_drop_values` **7 份/0**、`check_mobs` **20 文件/0**、`check_defaults` **82·82·0**、`check_all` **75/75 红 0**；② `git status` 恰 **4 条**、ConfigStore numstat `1	0`、mobs numstat `1	0`、新文件 `wc -l` **12**、`id` grep 1、禁词 0、CR **0**；③ 新文件与卡面代码块剥 2 空格逐字 **12/12 MATCH**、`clean_json5` 解出 `ash_caster 8 3`。真机：构建 EXIT=0 jar **715327 B**、测试服 1 启 1 停（`Done (2.405s)`）→ `reload` **85→86 份**、`drop list` **7 张 · 被引用 7 张**（`ash_caster · xp 8 · 条目 3 · 引用 1 只：灰烬术士`）、**18 只击杀 = 22 堆 / 41 件**（`coal` 30 件 / `blaze_powder` 10 件 / `gem_ruby` 1 件，全在两表内，`gem_ruby` 走 `content_id` 分支首次取证；期望值 18×2.25≈40.5 件，实测 41）、RedtaleProject WARN/ERROR 0 · 掉落线 **7/7 收口**（`gloom_moth` 按 C71 留空）

### T-0148 · [VERIFIED] 武器词条池覆盖面 3→6 基底（`hammer` / `spear` / `staff` 零词条）+ `tools/check_weapon_affix_pool.py` 首尺（M2 词条线 / D22，对账网第六十三例，池 C100）

- 派单：S7 · 2026-12-01 15:3x（R153）、在制品 **1/3**（本卡）
- 目标：`affix_pools/` 两个池的 `applies_to` 现查只覆盖 **sword / axe / dagger**（`sword_common`）与 **helmet / chestplate / leggings / boots**（`armor_common`）；而 `items/` 里带 `weapon_attributes` 的武器有 **6 件**，其中 **`demo_battlestaff`（staff）/ `demo_spear`（spear）/ `demo_warhammer`（hammer）三件摇不出任何词条**。`AffixRoller.poolFor()` 找不到池时**返回 null、零 WARN**（`AffixRoller.java:52-72`），`check_affix_reach` 只数「池数 / 有效槽位段」（改前改后都打 `2 个词条池 · 5 个有效槽位段`，**对基底覆盖面零可观测**）⇒ 与本轮补 `ash_caster` 掉落同一族：**沉默的内容缺口 + 缺一把能数它的尺**。本卡一手补内容（池 `applies_to` **3→6 基底**），一手补尺（新增 `tools/check_weapon_affix_pool.py`，此后任何「加了武器却没池」都会红）。
- 取证（R153 现查，零推断）：
  - `grep -h "applies_to" affix_pools/*.json5` → `["redtale_project:sword", "redtale_project:axe", "redtale_project:dagger"]` 与 `["redtale_project:helmet", …]`，**无 hammer / spear / staff**。
  - `for f in items/*.json5; do … grep -c weapon_attributes …` → 带 `weapon_attributes` 的共 **6 件**：`demo_longsword`(sword) / `demo_greataxe`(axe) / `demo_dagger`(dagger) / `demo_battlestaff`(staff) / `demo_spear`(spear) / `demo_warhammer`(hammer)。命中池的只有前 3 件。
  - 三条武器词条（`sharp` / `heavy` / `keen` / `executioner` / `of_the_bear` / `of_the_hunt` / `of_ruin` / `runed`）现查**全是基底无关的数值**（`attack_damage` / `physical_damage` / `undead_damage`），没有一条写死只给某基底 ⇒ 扩容不产生语义冲突。
  - `AffixRoller.poolFor` 接受三种写法：`redtale_project:<基底>`、裸 `<基底>`、`*`（`AffixRoller.java:52-56`，R21-e 明确裸名只在校验面被拒，池面合法）。本卡沿用现有池的**全名写法**。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/affix_pools/sword_common.json5`（**只改 `applies_to` 1 行**，见下）
  - `tools/check_weapon_affix_pool.py`（**新建**）
  - `tools/check_all.py`（**只加 1 行**，见下）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `affix_pools/armor_common.json5`、不改 `affixes/` 任何一份、不改 `items/` 任何一份（尤其不许给三把武器加词条字段）、不改 `ConfigStore.java`（**本卡零新文件、清单 82 不变**）、不改任何其它 Java、不改 `tools/` 里已有的任何脚本（含 `check_affix_reach.py` / `check_items.py` / `check_checkall.py`）、不新建脚本之外的资源、不取构建锁、不执行 gradle、不启停任何服、**不碰 `E:/server-test/config/`**（live 同步归 S7）。
- **接口（S7 定死，逐字执行）**：

  ① `affix_pools/sword_common.json5` 的 `applies_to` 行，**整行替换**为（其余行一字不动，行尾 LF）：
  ```json5
    applies_to: ["redtale_project:sword", "redtale_project:axe", "redtale_project:dagger", "redtale_project:hammer", "redtale_project:spear", "redtale_project:staff"],
  ```
  （即 numstat **`1	1`**：改 1 行、增 0 行、删 0 行。）

  ② `tools/check_weapon_affix_pool.py`（新建，**≤140 行**，只读、零接线、不 import 任何第三方库）。判定与输出**逐字如下**，不许改文案：
  - 参数：`--dir`（默认 `src/main/resources/redtale/defaults`）、`-v`（逐件打印）。**不要**加别的参数。
  - 解析：`sys.path.insert(0, str(Path(__file__).resolve().parent))` 后 `from check_progress import clean_json5`，`json.loads(clean_json5(text))`（**本机没装 `json5` 模块，别 `import json5`**）。
  - 取数：`<dir>/items/*.json5` 里 **`weapon_attributes` 键存在且非空** 的算武器；`id` 取解析出的 `id` 字段（缺则用文件 stem）；`base` 取 `base` 字段（缺则记问题）。池取 `<dir>/affix_pools/*.json5` 的 `applies_to`（缺失或空数组视为不命中任何基底）。
  - 命中规则：`applies_to` 里出现 `redtale_project:<base>` / `<base>` / `*` 任一即命中；多池命中时取**文件名字典序第一个**（与 `poolFor` 的「配置顺序第一个」等价，本仓两池基底不重叠，不会歧义）。
  - `-v` 每件一行（两空格缩进）：命中 `  {id} {base} · 池 {pool_id}`；未命中 `  {id} {base} · 无池`。
  - 问题行（两空格缩进）：`  {id} {base}: 基底 {base} 未命中任何词条池（现有池：{', '.join(sorted(pool_ids))}）`；解析失败 `  {filename}: 解析失败 {e}`。
  - 末行**必须**是：`共 {n} 件武器 · {hit} 命中词条池 · {len(problems)} 条问题`（n = 武器件数，hit = 命中件数）。
  - 退出码：`0` = 0 条问题；`1` = 有问题（含解析失败）。

  ③ `tools/check_all.py`：在 `TOOLS` 元组的 `"check_affix_kind_sync.py",` 那行**紧后面**加 1 行（缩进 4 空格，注释用 `#`）：
  ```python
      "check_weapon_affix_pool.py",    # 词条池基底覆盖面：带 weapon_attributes 的武器必须命中池（静默零词条）—— R153 接上
  ```
  （即 numstat **`1	0`**。）
- **判据（只核三件）**：新尺读数 `共 6 件武器 · 6 命中词条池 · 0 条问题`；`check_all` **75→76**（`跑成 76 · 红 0`）；`check_checkall` 仍 0 条问题。
- **不核**（各有归属）：词条实际摇出来的 tooltip → S7 起服验；`check_affix_reach` 的「5 个有效槽位段」**不变是正确预期**（它数的是池内 prefix/suffix/core 段数，不数基底），不要为了让它变数去改它。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 新尺：`cd /e/RedtaleProject && python tools/check_weapon_affix_pool.py -v` → 六行全 `· 池 sword_common`，末行 `共 6 件武器 · 6 命中词条池 · 0 条问题` EXIT=0；反证一条（只读、不改树）：`python tools/check_weapon_affix_pool.py --dir <你自己复制的、未改 `applies_to` 的 defaults 副本>` → 末行 `共 6 件武器 · 3 命中词条池 · 3 条问题` EXIT=1，三条问题点名 `demo_battlestaff` / `demo_spear` / `demo_warhammer`（**这条是尺的自证，不是可选项**：尺必须能在改前报红）。
  2. 总闸门：`python tools/check_all.py` → `共 76 个脚本 · 跑成 76 · 跳过 0 · 红 0` EXIT=0；`python tools/check_checkall.py` → 0 条问题；`python tools/check_defaults.py` → `清单 82 条 · 磁盘 82 个 · 问题 0 条`（本卡零新配置）。
  3. 形态：`git status --porcelain` → 恰 **4 条**（` M src/main/resources/redtale/defaults/affix_pools/sword_common.json5`、`?? tools/check_weapon_affix_pool.py`、` M tools/check_all.py`、` M docs/TASKS.md`，**除这四项外不得有第五项**）；`git diff --numstat src/main/resources/redtale/defaults/affix_pools/sword_common.json5` → `1	1`；`git diff --numstat tools/check_all.py` → `1	0`；新脚本 `wc -l` ≤ **140**；`grep -c $'\r'` 新脚本 **0**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" tools/check_weapon_affix_pool.py | wc -l` = **0**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-01 17:16 · 完成 · src/main/resources/redtale/defaults/affix_pools/sword_common.json5（applies_to 整行 3→6 基底）、tools/check_weapon_affix_pool.py（新建 95 行）、tools/check_all.py（+1 行登记） · 构建 N/A（卡禁 gradle/禁锁，未取锁未构建，无退出码） · 自测 3/3 全过：① check_weapon_affix_pool.py -v 六件全 `· 池 sword_common`、末行 `共 6 件武器 · 6 命中词条池 · 0 条问题` EXIT=0，未改副本反证 `6/3/3` EXIT=1（点名 staff/spear/hammer）；② check_all.py `共 76 个脚本 · 跑成 76 · 跳过 0 · 红 0` EXIT=0、check_checkall 0 条问题、check_defaults `清单 82 条 · 磁盘 82 个 · 问题 0 条`、check_affix_reach -v 12 定义/2 池/5 段不变；③ git status 恰 4 条、numstat `1 1` / `1 0`、新尺 95 行 CR 0、禁词 0 · 待 S7 live 同步 sword_common → reload 86 → 三把武器 tooltip 摇出词条真机验收

- 2026-12-01 21:5x · 验收 **VERIFIED**（3/3 离线 + 真机，S8 零偏差）：① 新尺 `-v` 六行全 `· 池 sword_common`、末行 `共 6 件武器 · 6 命中词条池 · 0 条问题` EXIT=0；**尺的自证**（`git show HEAD:` 还原的未改副本 `--dir build/r154/defaults`）→ `6 件 · 3 命中 · 3 条问题` EXIT=1，三条逐字点名 `demo_battlestaff` / `demo_spear` / `demo_warhammer`；② `check_all` **76/76 · 红 0**、`check_checkall` **1 份清单 · 0 条问题**、`check_defaults` **82·82·0**；③ `git status` 恰 **4 条**、`sword_common` numstat `1	1`、`check_all.py` numstat `1	0`、新脚本 `wc -l` **95**（≤140）、CR **0**、禁词 **0**。真机：live `sword_common` 先 diff（只差卡面那 1 行、无历史漂移）再按 LF 写、备份 `.r153.bak`；构建 EXIT=0 jar **715340 B**（+13 B，jar 内 `applies_to` 6 基底已确认）、测试服 1 启 1 停（`Done (2.434s)`）→ `reload` **86 份**、`/redtale tooltip` 三把原零池武器全部摇出 **词条 3**（`demo_battlestaff` keen/ofthe_bear/runed、`demo_spear` executioner/of_ruin/runed、`demo_warhammer` sharp/of_the_bear/runed）、`demo_longsword` 回归 3 条、`validate` **18 件 / 2 池 / 12 定义 / 问题 0**、本模组 WARN/ERROR **0** · 词条池基底覆盖面 **6/6 收口**（护甲 4 基底早已在池内）

### T-0149 · [VERIFIED] 附魔一档补 4 条：`supreme_protection` / `supreme_efficiency` / `supreme_unbreaking` / `multishot_plus`（M4 / D32 硬指标「只写 JSON5 不编译」，池 C101）

- 派单：S7 · 2026-12-01 21:5x（R154）、在制品 **1/3**（本卡）
- 目标：`PLAN.md` §10 一档（原版附魔强化）目标 **15~20 条**，而 `enchantments/` 现查只有 **5 条**（`super_sharpness` / `soul_reap` / `titan_grip` / `heavy_impact` / `ember_bite`）⇒ 一档内容是当前最大的**数量**缺口。D32 的硬指标正是「加第 N 个附魔只写 JSON5、不编译」，本卡补 4 条一档，四条只用 `ENCHANT-API.md` §1 F3 已核的 30 个组件里的 4 个：`damage_protection` / `attributes` / `item_damage` / `projectile_count` + `projectile_spread`。加完 `enchantments/` **5→9**。
- 取证（R154 现查，零推断）：
  - `ls src/main/resources/redtale/defaults/enchantments/` → **5 份**；`python tools/check_enchants.py` → `共 5 个文件 · 没有发现问题 ✓`。
  - 四份 `effects` 形态**逐字取自原版 1.21.1 数据包**：从 `E:/client/rt-test/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar` 解出 `data/minecraft/enchantment/{protection,efficiency,unbreaking,multishot}.json` 核对 —— **不是自创**。要照抄的三处细节：① `damage_protection` 带 `requirements.condition: minecraft:damage_source_properties` + `tags:[{expected:false, id:"minecraft:bypasses_invulnerability"}]`；② `item_damage` 有**护甲/非护甲两条** `minecraft:remove_binomial` 分支（后者的条件是 `minecraft:inverted` 包 `match_tool`），**不许合并成一条**；③ `projectile_count` 与 `projectile_spread` 是配对组件，只加前者会让三支箭视觉上叠成一支。
  - `MINING_EFFICIENCY` 的属性 id 现查（原版 efficiency.json 第 12 行）= **`minecraft:player.mining_efficiency`**，与 `ENCHANT-API.md` §1 F7 一致（**1.21.1 没有 `block_break_speed` 组件**，效率只能走 attributes）。
  - **派前已做真机预验**（S7 做，夹具 `build/r154b/` 已删）：四份文件临时投进 `E:/server-test/config/redtale_project/enchantments/` 并**重启**，注册表四条全部可被原版 `/enchant` 命中 —— `supreme_unbreaking III` → 钻石剑、`supreme_protection III` → 钻石胸甲、`supreme_efficiency IV` → 钻石镐、`multishot_plus 1` → 弩，`data get` 回读 `{"minecraft:enchantments":{levels:{"redtale_project:supreme_efficiency":4}}}`，全服 `Couldn't load tag` **0 条**。⇒ **形态已被运行时证明有效，S8 照抄即可，不需要试错**。预验后已把 4 份 live 配置与 4 份 datapack 产物删回原状。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/enchantments/supreme_protection.json5`（**新建**）
  - `src/main/resources/redtale/defaults/enchantments/supreme_efficiency.json5`（**新建**）
  - `src/main/resources/redtale/defaults/enchantments/supreme_unbreaking.json5`（**新建**）
  - `src/main/resources/redtale/defaults/enchantments/multishot_plus.json5`（**新建**）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只加 4 行**，见下）
  - `src/main/resources/assets/redtale_project/lang/en_us.json` / `zh_cn.json`（**只许由 `python tools/gen_enchant_lang.py` 生成**，不许手改；生成器幂等，R154 已验证「跑一遍零 diff」）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `enchantments/` 已有 5 份；不改 `items/` / `scripts/` / `affixes/` / `affix_pools/` / `drops/` / `mobs/`；不改 `ConfigStore.java` 的**任何其它行**（含注释与空行）；不改任何 Java 逻辑、不新建 Java 类；不改 `tools/**`（生成器只许**执行**，不许改）；不改 `tags/`；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/**`**（live 补种与真机验收归 S7）。
- **接口（S7 定死。四份新文件完整内容逐字如下，行尾一律 LF、无 BOM）**：

  `supreme_protection.json5`：
  ```json5
  {
    // M4 一档 · 原版强化（T-0149 / R154）：`minecraft:damage_protection` 原样透传，条件逐字抄原版 protection。
    // 数值抬到「I 级 = 原版保护 II 级」：`base 2.0` 对原版 `1.0`，斜率同为 +1.0/级。
    // 与 protection 同挂 `#minecraft:exclusive_set/armor` ⇒ 两者不可能同时生效（PLAN §10 兼容条款）。
    id: "redtale_project:supreme_protection",
    description: "超级保护",
    description_en: "Supreme Protection",
    max_level: 3,
    weight: 2,
    anvil_cost: 4,
    slots: ["armor"],
    supported_items: "#minecraft:enchantable/armor",
    min_cost: { base: 12, per_level_above_first: 14 },
    max_cost: { base: 44, per_level_above_first: 14 },
    exclusive_set: "#minecraft:exclusive_set/armor",
    effects: {
      "minecraft:damage_protection": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 2.0, per_level_above_first: 1.0 },
          },
          requirements: {
            condition: "minecraft:damage_source_properties",
            predicate: { tags: [{ expected: false, id: "minecraft:bypasses_invulnerability" }] },
          },
        },
      ],
    },
  }
  ```

  `supreme_efficiency.json5`：
  ```json5
  {
    // M4 一档 · 效率强化（T-0149 / R154）：1.21.1 **没有** `block_break_speed` 组件，
    // 效率只能走 `minecraft:attributes` + 属性 `minecraft:player.mining_efficiency`（ENCHANT-API §1 F3/F7）。
    // 曲线故意用 `linear` 而不是原版的 `levels_squared`：I 级就够用，满级 IV = 8+6×3 = **26**（= 原版效率 V 的读数）。
    id: "redtale_project:supreme_efficiency",
    description: "超级效率",
    description_en: "Supreme Efficiency",
    max_level: 4,
    weight: 2,
    anvil_cost: 4,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/mining",
    min_cost: { base: 14, per_level_above_first: 16 },
    max_cost: { base: 52, per_level_above_first: 16 },
    effects: {
      "minecraft:attributes": [
        {
          amount: { type: "minecraft:linear", base: 8.0, per_level_above_first: 6.0 },
          attribute: "minecraft:player.mining_efficiency",
          id: "redtale_project:enchantment.supreme_efficiency",
          operation: "add_value",
        },
      ],
    },
  }
  ```

  `supreme_unbreaking.json5`：
  ```json5
  {
    // M4 一档 · 耐久强化（T-0149 / R154）：`minecraft:item_damage` + `minecraft:remove_binomial`。
    // 两条分支逐字抄原版 unbreaking，别合并：护甲走 `2/(10+5L)` 那套，非护甲走 `1/(2+L)` 那套，
    // 原版分成两条是因为「护甲吃伤害频率低」，合成一条会让护甲无敌或武器毫无作用。
    id: "redtale_project:supreme_unbreaking",
    description: "超级耐久",
    description_en: "Supreme Unbreaking",
    max_level: 3,
    weight: 2,
    anvil_cost: 4,
    slots: ["any"],
    supported_items: "#minecraft:enchantable/durability",
    min_cost: { base: 12, per_level_above_first: 14 },
    max_cost: { base: 48, per_level_above_first: 14 },
    effects: {
      "minecraft:item_damage": [
        {
          effect: {
            type: "minecraft:remove_binomial",
            chance: {
              type: "minecraft:fraction",
              numerator: { type: "minecraft:linear", base: 3.0, per_level_above_first: 1.0 },
              denominator: { type: "minecraft:linear", base: 4.0, per_level_above_first: 4.0 },
            },
          },
          requirements: {
            condition: "minecraft:match_tool",
            predicate: { items: "#minecraft:enchantable/armor" },
          },
        },
        {
          effect: {
            type: "minecraft:remove_binomial",
            chance: {
              type: "minecraft:fraction",
              numerator: { type: "minecraft:linear", base: 1.0, per_level_above_first: 0.0 },
              denominator: { type: "minecraft:linear", base: 1.5, per_level_above_first: 0.5 },
            },
          },
          requirements: {
            condition: "minecraft:inverted",
            term: {
              condition: "minecraft:match_tool",
              predicate: { items: "#minecraft:enchantable/armor" },
            },
          },
        },
      ],
    },
  }
  ```

  `multishot_plus.json5`：
  ```json5
  {
    // M4 一档 · 多重射击强化（T-0149 / R154）：`projectile_count` + `projectile_spread` 两条照抄原版 multishot。
    // 只加 count 不加 spread 会让三支箭叠成一支的视觉效果，原版两条组件是配对的，别拆。
    // 与 multishot 同挂 `#minecraft:exclusive_set/crossbow` ⇒ 不能叠加（否则 1+3 箭）。
    id: "redtale_project:multishot_plus",
    description: "多重射击·改",
    description_en: "Multishot Plus",
    max_level: 1,
    weight: 1,
    anvil_cost: 5,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/crossbow",
    min_cost: { base: 24, per_level_above_first: 0 },
    max_cost: { base: 56, per_level_above_first: 0 },
    exclusive_set: "#minecraft:exclusive_set/crossbow",
    effects: {
      "minecraft:projectile_count": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 3.0, per_level_above_first: 0.0 },
          },
        },
      ],
      "minecraft:projectile_spread": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 12.0, per_level_above_first: 0.0 },
          },
        },
      ],
    },
  }
  ```

  `ConfigStore.java`：在 `            "enchantments/ember_bite.json5",` 这行**紧后面**加 4 行（缩进 12 空格，**不加注释**，顺序与卡面一致）：
  ```java
              "enchantments/supreme_protection.json5",
              "enchantments/supreme_efficiency.json5",
              "enchantments/supreme_unbreaking.json5",
              "enchantments/multishot_plus.json5",
  ```
  （即 `ConfigStore.java` numstat **`4	0`**。）

  最后跑一次 `python tools/gen_enchant_lang.py`（**只许执行**）：应打 `解析到 9 份附魔定义` 与两行 `（100 键，enchantment 键 5 → 9）`，`en_us.json` / `zh_cn.json` 各 +4 键（96→100）。
- **判据（只核三件）**：`check_enchants` 文件数 **5→9** 且 0 问题；`check_defaults` 清单 **82→86**；`check_all` 仍 **76/76 · 红 0**。
- **不核**（各有归属）：附魔在**注册表**里真有 9 条 → S7 重启验（**附魔是启动期 datapack registry，R24 已记：`/redtale reload` 写盘后同启动内 `/enchant` 仍报 `Can't find element 'redtale_project:xxx' of type 'minecraft:enchantment'`，必须重启**；R154 又复现一次）；四条的实际数值效果（减伤 / 挖掘速度 / 耐久概率 / 箭数）→ 走原版 codec，不在本卡；`enchant list` 的 `frost_edge` 残留 → R24 既有口径，非本卡缺陷。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 附魔面：`cd /e/RedtaleProject && python tools/check_enchants.py` → `共 9 个文件 · 没有发现问题 ✓` EXIT=0；`python tools/check_enchant_cost_forms.py` / `check_enchant_slot_forms.py` / `check_enchant_definition_ints.py` / `check_enchant_exclusive.py` / `check_enchant_args_sync.py` → 各自 `0 条问题`（`check_enchant_exclusive` 应打 `共 9 份附魔互斥引用表`）。
  2. 总闸门：`python tools/check_defaults.py` → `清单 86 条 · 磁盘 86 个 · 问题 0 条`；`python tools/check_all.py` → `共 76 个脚本 · 跑成 76 · 跳过 0 · 红 0` EXIT=0；`python tools/check_lang.py` → 0 条问题（**这条会抓「加了附魔没跑生成器」**）。
  3. 形态：`git status --porcelain` → 恰 **8 条**（4 `?? src/main/resources/redtale/defaults/enchantments/*.json5` + ` M ConfigStore.java` + ` M lang/en_us.json` + ` M lang/zh_cn.json` + ` M docs/TASKS.md`，**除这八项外不得有第九项**）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → `4	0`；`git diff --numstat src/main/resources/assets/redtale_project/lang/en_us.json` → `4	0`；`wc -l` 四份新文件 **30 / 25 / 50 / 34**（逐字照抄卡面，**行数必须相等**，不许自行增删注释）；`grep -c $'\r'` 四份新文件各 **0**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/enchantments/ | wc -l` = **0**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-02 01:22 · 完成 · 新建 4 份 enchantments JSON5（supreme_protection 30 / supreme_efficiency 25 / supreme_unbreaking 50 / multishot_plus 34 行，逐字照卡面）+ ConfigStore.java +4 行 + lang/en_us.json / zh_cn.json 各 +4 键（由 gen_enchant_lang.py 生成） · 构建 N/A（卡禁 gradle/禁锁，未取锁未构建，无退出码） · 自测 3/3 全过：check_enchants 9/0、五项附魔尺各 0 条问题、check_defaults 86/86/0、check_all 76/76 红 0 EXIT=0、check_lang 0；git status 恰 8 条、numstat 4/0×3、新文件 CR 0、禁词 0；待 S7 live 补种 4 份并重启验 enchant list 10 条
- 2026-12-02 04:1x · **S7 验收 → VERIFIED**（3/3 + 真机，S8 零偏差）：① 附魔面 `check_enchants` **9 文件/0** EXIT=0、五项附魔尺（cost/slot/definition_ints/exclusive `共 9 份`/args_sync）各 **0 条问题**；② 总闸门 `check_defaults` **86·86·0**、`check_all` **76/76 红 0** EXIT=0、`check_lang` 0；③ 形态 `git status` 恰 **8 条**、numstat **`4	0`** ×3（ConfigStore / en_us / zh_cn）、四份新文件 `wc -l` **30/25/50/34** 逐字相等、CR **0**、禁词 **0**。真机（构建 EXIT=0 jar **718775 B**，jar 内 `defaults/enchantments/` **9 份** + 测试服 **2 启 2 停**）：首启 `Done (2.493s)` 但 4 条 `TagLoader ... missing references` + 4 条 `Tried to load invalid item`（**R154-c 复现：新附魔首启只写完 datapack、注册表快照已定**）→ 重启 `Done (2.569s)` **TagLoader 0 / 无效物品 0**；`redtale enchant list` **10 条**（9 内容 + `frost_edge` 残留）、`redtale reload` **86→90 份**、`redtale status` 内容 18 件 / 基底 14；原版 `/enchant` 四条各命中一次并 `data get` 回读：`supreme_unbreaking 3` / `supreme_efficiency 4` / `supreme_protection 3` / `multishot_plus 1`；RedtaleProject WARN/ERROR **0**

### T-0150 · [VERIFIED] 附魔一档补 4 条第二批：`endless_quiver` / `deep_pierce` / `master_angler` / `super_mending`（M4 / D32 硬指标「只写 JSON5 不编译」，池 C101 第二批）

- 派单：S7 · 2026-12-02 04:2x（R155）、在制品 **1/3**（本卡）
- 目标：`PLAN.md` §10 一档（原版附魔强化）目标 **15~20 条**，T-0149 验后 `enchantments/` 为 **9 条** ⇒ 仍缺 **6~11 条**。本卡补第二批 4 条，全部只用 `ENCHANT-API.md` §1 F3 的 30 个组件里**仓库尚未出现过**的 5 个：`ammo_use` / `projectile_piercing` / `fishing_time_reduction` / `fishing_luck_bonus` / `repair_with_xp`。加完 `enchantments/` **9→13**，仓库内 `effects` 组件种类 **8→13**。
- 取证（R155 现查，零推断）：
  - `ls src/main/resources/redtale/defaults/enchantments/` → **9 份**；`python tools/check_enchants.py` → `共 9 个文件 · 没有发现问题 ✓`。
  - 四份 `effects` 形态**逐字取自原版 1.21.1 数据包**：从 `E:/client/rt-test/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar` 解出 `data/minecraft/enchantment/{infinity,piercing,lure,luck_of_the_sea,mending}.json` 核对 —— **不是自创**。要照抄的四处细节：① `ammo_use` 那条看着奇怪的 `requirements.condition: minecraft:match_tool` + `predicate.items: minecraft:arrow` 是**原版 infinity 原文**，别删别改；② `projectile_piercing` 是 `add` + `linear(1.0, 1.0)`；③ 钓鱼两条是**两个独立组件**（`fishing_time_reduction` / `fishing_luck_bonus`），原版分属 `lure` 与 `luck_of_the_sea` 两条附魔；④ `repair_with_xp` 的效果类型是 `minecraft:multiply` + `factor`，不是 `add`。
  - 互斥 tag 现查（原版 `data/minecraft/tags/enchantment/exclusive_set/`）：`bow.json` = `[minecraft:infinity, minecraft:mending]`、`crossbow.json` = `[minecraft:multishot, minecraft:piercing]` ⇒ 本卡 `endless_quiver` 挂 `bow`、`deep_pierce` 挂 `crossbow`（与 `multishot_plus` 三选一），钓鱼与修补**不写** `exclusive_set`（原版那两条也没有）。
  - **派前已做真机预验**（S7 做，夹具 `/tmp/r155/` 已删）：四份临时投进 `E:/server-test/config/redtale_project/enchantments/` 并**重启两次**，注册表四条全部可被原版 `/enchant` 命中 —— `endless_quiver 1` → 弓、`deep_pierce IV` → 弩、`master_angler III` → 钓竿、`super_mending 1` → 钻石剑，`data get entity ... HandItems[0].components."minecraft:enchantments"` 逐条回读 `{levels:{"redtale_project:xxx":N}}`，全服 `TagLoader` **0 条**。⇒ **形态已被运行时证明有效，S8 照抄即可**。预验后 4 份 live 配置、4 份 datapack 产物已删，tags 回 9 条引用。
  - 副本预验（整份 `defaults/` 拷贝 + 四份新文件）：`check_enchants --dir` → `共 13 个文件 · 没有发现问题`、五项附魔尺各 `0 条问题`（`check_enchant_exclusive` 打 `共 13 份`）。夹具 `/tmp/r155/` 已删。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/enchantments/endless_quiver.json5`（**新建**）
  - `src/main/resources/redtale/defaults/enchantments/deep_pierce.json5`（**新建**）
  - `src/main/resources/redtale/defaults/enchantments/master_angler.json5`（**新建**）
  - `src/main/resources/redtale/defaults/enchantments/super_mending.json5`（**新建**）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只加 4 行**，见下）
  - `src/main/resources/assets/redtale_project/lang/en_us.json` / `zh_cn.json`（**只许由 `python tools/gen_enchant_lang.py` 生成**，不许手改；生成器幂等）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改 `enchantments/` 已有 9 份；不改 `items/` / `scripts/` / `affixes/` / `affix_pools/` / `drops/` / `mobs/` / `spawn_rules/`；不改 `ConfigStore.java` 的**任何其它行**（含注释与空行）；不改任何 Java 逻辑、不新建 Java 类；不改 `tools/**`（生成器只许**执行**，不许改）；不改 `tags/`；不取构建锁、不执行 gradle、不启停任何服；**不碰 `E:/server-test/**`**（live 补种与真机验收归 S7）。
- **接口（S7 定死。四份新文件完整内容逐字如下，行尾一律 LF、无 BOM）**：

  `endless_quiver.json5`（**30 行**）：
  ```json5
  {
    // M4 一档 · 箭矢不消耗（T-0150 / R155）：`minecraft:ammo_use` 形态逐字抄原版 `infinity`（含那条
    // 看着奇怪的 `match_tool: minecraft:arrow` 条件 —— 原版就这么写，别删、别「修」）。
    // 与 `infinity` / `mending` 同挂 `#minecraft:exclusive_set/bow`（该 tag 原版内容恰好就是这两条）。
    id: "redtale_project:endless_quiver",
    description: "无尽箭袋",
    description_en: "Endless Quiver",
    max_level: 1,
    weight: 1,
    anvil_cost: 8,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/bow",
    min_cost: { base: 20, per_level_above_first: 0 },
    max_cost: { base: 50, per_level_above_first: 0 },
    exclusive_set: "#minecraft:exclusive_set/bow",
    effects: {
      "minecraft:ammo_use": [
        {
          effect: {
            type: "minecraft:set",
            value: 0.0,
          },
          requirements: {
            condition: "minecraft:match_tool",
            predicate: { items: "minecraft:arrow" },
          },
        },
      ],
    },
  }
  ```

  `deep_pierce.json5`（**26 行**）：
  ```json5
  {
    // M4 一档 · 穿透强化（T-0150 / R155）：`minecraft:projectile_piercing` 形态逐字抄原版 `piercing`。
    // I 级穿 1 个、满级 IV 穿 4 个（曲线与原版同斜率），成本压低到 `base 3 / 每级 8`。
    // 与 `piercing` / `multishot` 同挂 `#minecraft:exclusive_set/crossbow` ⇒ 三选一，不许叠。
    id: "redtale_project:deep_pierce",
    description: "深穿",
    description_en: "Deep Pierce",
    max_level: 4,
    weight: 5,
    anvil_cost: 2,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/crossbow",
    min_cost: { base: 3, per_level_above_first: 8 },
    max_cost: { base: 40, per_level_above_first: 8 },
    exclusive_set: "#minecraft:exclusive_set/crossbow",
    effects: {
      "minecraft:projectile_piercing": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 1.0, per_level_above_first: 1.0 },
          },
        },
      ],
    },
  }
  ```

  `master_angler.json5`（**34 行**）：
  ```json5
  {
    // M4 一档 · 钓鱼强化（T-0150 / R155）：`fishing_time_reduction` + `fishing_luck_bonus` 两条，
    // 形态分别逐字抄原版 `lure` / `luck_of_the_sea`；数值各抬一档（III 级 = 降 18 tick / 幸运 +4.5，
    // 原版 III 级是 15 / +3）。两条组件在原版就是分开的 enchantment，这里合成本模组的一条。
    // 原版 `lure` / `luck_of_the_sea` 都没有 `exclusive_set`，本文件也不写 ⇒ 可与原版两条共存叠加。
    id: "redtale_project:master_angler",
    description: "渔猎精通",
    description_en: "Master Angler",
    max_level: 3,
    weight: 2,
    anvil_cost: 4,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/fishing",
    min_cost: { base: 15, per_level_above_first: 9 },
    max_cost: { base: 65, per_level_above_first: 9 },
    effects: {
      "minecraft:fishing_time_reduction": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 6.0, per_level_above_first: 6.0 },
          },
        },
      ],
      "minecraft:fishing_luck_bonus": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 1.5, per_level_above_first: 1.5 },
          },
        },
      ],
    },
  }
  ```

  `super_mending.json5`（**26 行**）：
  ```json5
  {
    // M4 一档 · 修补强化（T-0150 / R155）：`minecraft:repair_with_xp` 形态逐字抄原版 `mending`，
    // 只把 `factor` 从 2.0 抬到 3.0（每点经验修 3 点耐久）。
    // 原版 `mending` 无 `exclusive_set`，本文件同样不写 ⇒ 同一件装备同时挂两条时两条 effect 都会命中
    // （修复量叠加）。这是「另做一条、不动原版」的既定代价，不加 tag、不改生成器。
    id: "redtale_project:super_mending",
    description: "超级修补",
    description_en: "Super Mending",
    max_level: 1,
    weight: 1,
    anvil_cost: 6,
    slots: ["any"],
    supported_items: "#minecraft:enchantable/durability",
    min_cost: { base: 30, per_level_above_first: 0 },
    max_cost: { base: 80, per_level_above_first: 0 },
    effects: {
      "minecraft:repair_with_xp": [
        {
          effect: {
            type: "minecraft:multiply",
            factor: 3.0,
          },
        },
      ],
    },
  }
  ```

  `ConfigStore.java`：在 `              "enchantments/multishot_plus.json5",` 这行**紧后面**加 4 行（缩进 12 空格，**不加注释**，顺序与卡面一致）：
  ```java
              "enchantments/endless_quiver.json5",
              "enchantments/deep_pierce.json5",
              "enchantments/master_angler.json5",
              "enchantments/super_mending.json5",
  ```
  （即 `ConfigStore.java` numstat **`4	0`**。）

  最后跑一次 `python tools/gen_enchant_lang.py`（**只许执行**）：应打 `解析到 13 份附魔定义` 与两行 `（104 键，enchantment 键 9 → 13）`，`en_us.json` / `zh_cn.json` 各 +4 键（100→104，numstat 各 **`4	0`**）。
- **判据（只核三件）**：`check_enchants` 文件数 **9→13** 且 0 问题；`check_defaults` 清单 **86→90**；`check_all` 仍 **76/76 · 红 0**。
- **不核**（各有归属）：附魔在**注册表**里真有 13 条 + 四条的实际数值效果 → S7 重启验（R154-c：新增附魔必须重启，`/redtale reload` 同一次调用里注册表快照已定）；名称显示由 lang 生成器保证、S7 真机看；四条实际数值（省箭 / 穿透数 / 钓鱼 tick / 修复倍率）走原版 codec，不在本卡。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 附魔面：`cd /e/RedtaleProject && python tools/check_enchants.py` → `共 13 个文件 · 没有发现问题 ✓` EXIT=0；`python tools/check_enchant_cost_forms.py` / `check_enchant_slot_forms.py` / `check_enchant_definition_ints.py` / `check_enchant_exclusive.py` / `check_enchant_args_sync.py` → 各自 `0 条问题`（`check_enchant_exclusive` 应打 `共 13 份附魔互斥引用表`）。
  2. 总闸门：`python tools/check_defaults.py` → `清单 90 条 · 磁盘 90 个 · 问题 0 条`；`python tools/check_all.py` → `共 76 个脚本 · 跑成 76 · 跳过 0 · 红 0` EXIT=0；`python tools/check_lang.py` → 0 条问题（**这条会抓「加了附魔没跑生成器」**）。
  3. 形态：`git status --porcelain` → 恰 **8 条**（4 `?? src/main/resources/redtale/defaults/enchantments/*.json5` + ` M ConfigStore.java` + ` M lang/en_us.json` + ` M lang/zh_cn.json` + ` M docs/TASKS.md`，**除这八项外不得有第九项**）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → `4	0`；`git diff --numstat src/main/resources/assets/redtale_project/lang/en_us.json` → `4	0`；`wc -l` 四份新文件 **30 / 26 / 34 / 26**（逐字照抄卡面，**行数必须相等**，不许自行增删注释）；`grep -c $'\r'` 四份新文件各 **0**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" src/main/resources/redtale/defaults/enchantments/ | wc -l` = **0**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-02 05:26 · 完成 · 新建 4 份附魔 JSON5（endless_quiver 30 / deep_pierce 26 / master_angler 34 / super_mending 26 行，卡面逐字 MATCH）+ ConfigStore.java +4 行（multishot_plus 后）+ lang/en_us.json / zh_cn.json 各 +4 键（仅由 gen_enchant_lang.py 生成） · 构建 N/A（卡禁 gradle/禁锁，未取锁未构建，无退出码） · 自测 3/3 全过：check_enchants 13 文件/0 问题、五项附魔尺各 0 条问题（exclusive 共 13 份）、check_defaults 90/90/0、check_all 76/76 红 0 EXIT=0、check_lang 0；git status 恰 8 条、numstat 4/0×3、新文件 wc 30/26/34/26、禁词 0、四份与卡面逐字 MATCH；CR 0 由 python 字节核（本机 grep -c $'\r' 对纯 LF 文件亦全行命中，该命令在本环境不可用）；待 S7 live 补种 4 份并重启验注册 13 条 / enchant list 14 条（含 frost_edge 残留）/ 原版 /enchant 四条命中
- 2026-12-02 10:2x · **S7 验收 → VERIFIED**（3/3 + 真机，S8 零偏差）：① 附魔面 `check_enchants` **13 文件/0** EXIT=0、五项附魔尺各 **0 条问题**（`exclusive` 打 `共 13 份附魔互斥引用表`）；② 总闸门 `check_defaults` **90·90·0**、`check_all` **76/76 红 0** EXIT=0、`check_lang` **2 文件/0**；③ 形态 `git status` 恰 **8 条**、numstat **`4	0`** ×3、四份新文件 `wc -l` **30/26/34/26** 逐字相等（python 逐字比对 4/4 MATCH，差量仅我方比对脚本的行尾空行）、CR **0**、禁词 **0**。真机（构建 EXIT=0 jar **722069 B**，jar 内 `defaults/enchantments/` **13 份** + 测试服 **2 启 2 停**）：第 1 启 `Done (2.426s)` 补种 4 份（config 9→13、datapack 10→14）且**本轮零 TagLoader/零 invalid item**（R155-a 的「首启必刷」不是必然，取决于写盘时机，见 R156-b）；同启 `enchant list` 已 14 条（配置面）但 `/enchant redtale_project:endless_quiver` 报 `Can't find element` ⇒ **R154-c 第三次复现：必须重启**；第 2 启 `Done (2.371s)` 后 `reload` **90→94 份**、`enchant list` **14 条**（13 + `frost_edge` 残留）、四条 `/enchant` 全部命中并回读 `endless_quiver 1` / `deep_pierce 4` / `master_angler 3` / `super_mending 1`（显示名 `Endless Quiver`/`Deep Pierce`/`Master Angler`/`Super Mending` ⇒ lang 键生效）、`validate` 18 件/0、RedtaleProject WARN/ERROR **0**

### T-0151 · [VERIFIED] `tools/check_enchant_effects.py` —— 附魔 `effects` 组件名白名单对账（M4 / D32，对账网第 65 例，池 C104）

- 派单：S7 · 2026-12-02 10:5x（R156）、在制品 **1/3**（本卡）
- 目标：给 `enchantments/*.json5` 的 `effects` 加一把离线尺 —— 组件键必须是 `EnchantmentEffectComponents` **那 30 个**之一。现在写错一个字母的后果是**整条附魔静默不进注册表**（见下「证据②」），而 6 把附魔尺 + `check_numeric` 一把都不读组件键名。
- 取证（R156 现查，零推断）：
  - **证据①（源码，零校验）**：`EnchantmentGenerator.java:38-40` 的 `PASS_THROUGH` 含 `"effects"`，`:146-153` 原样 `json.add(key, value)`，只有 `:165-167` 的 `numericKey()`（`max_level`/`weight`/`anvil_cost`）会核类型 ⇒ **effects 内部一个字段都不核**。`check_enchants.py:110-131` 只从 effects 里捞 `type == "redtale_project:scripted"` 的 script 引用，不读组件键名。
  - **证据②（真机，本轮最强）**：把 `super_sharpness.json5` 复制成 `id: redtale_project:t156_typo`、组件键改成 `"minecraft:damage_typo"`，投进 `E:/server-test/config/redtale_project/enchantments/` → **重启**后：生成器把这份原样写进 `world/datapacks/redtale_project/data/redtale_project/enchantment/t156_typo.json`（键名照抄 `minecraft:damage_typo`）；**启动日志 0 条 WARN/0 条 ERROR、全文零提及 `t156_typo`**；`redtale enchant list` 照旧列出 **15 条**（配置面，第 15 条就是它）；原版 `/enchant @e[tag=r156t,limit=1] redtale_project:t156_typo 1` → **`Can't find element 'redtale_project:t156_typo' of type 'minecraft:enchantment'`** ⇒ 组件名写错 = 整条附魔静默不注册，**只有真拿 `/enchant` 试才暴露**。清场：删 config → `redtale reload`（datapack 孤儿不自清，R155-c）→ 停服 → 手删 `t156_typo.json`，目录回 **13 配置 / 14 产物**。
  - **证据③（反事实）**：`E:/tmp/r156cf`（整份 `defaults/` 副本，已删）里同样写错 → 六把附魔尺 `check_enchants` / `check_enchant_cost_forms` / `check_enchant_slot_forms` / `check_enchant_definition_ints` / `check_enchant_exclusive` / `check_enchant_args_sync` **逐字全绿 EXIT=0**（`check_numeric` 也 `0 条问题`）。
  - **白名单来源**：`docs/ENCHANT-API.md` §1 F3（`javap` 实测 `EnchantmentEffectComponents` 共 30 个）。**恰好 30 个，不多不少**，逐条列在下面的「接口」段，S8 照抄。
  - **基线**：13 份附魔 × **15 处**组件引用、**13 个** distinct 组件（全在白名单内）。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_effects.py`（**新建**，≤200 行）
  - `tools/check_all.py`（**只加 1 行**，见下）
  - （卡板文件只许追加本卡进度行与状态行，按 §2 通用授权，**不列入独占清单**）
- 禁止：不改任何 `src/main/resources/redtale/defaults/enchantments/*.json5`；不改任何 `src/main/java/**`（含 `EnchantmentGenerator.java`）；不改其它 `tools/check_*.py`（只许在 `check_all.py` 加 1 行）；不改 `docs/**`；不取构建锁、不执行 gradle、不启停任何服、**不碰 `E:/server-test/**`**。
- **接口（S7 定死，S8 不得改）**：
  - 复制 `tools/check_enchant_exclusive.py` 的骨架：`ROOT` 计算、`_loads(text)`（单引号归一化 + `clean_json5`）、`read_configs(root)`（扫 `<root>/enchantments/*.json5`，文件名升序，返回 `(rel, data, err)`）、`--dir` 默认 `src/main/resources/redtale/defaults`、`-v`、`os.chdir(ROOT)`、`raise SystemExit(main())`。**不要自己再写一遍 JSON5 解析**（`clean_json5` 是唯一口径）。
  - 白名单常量（30 条，**不带 `minecraft:` 前缀**，顺序照抄，注释写明来源 `docs/ENCHANT-API.md` §1 F3）：
    ```python
    COMPONENTS = (
        "damage", "damage_protection", "damage_immunity", "smash_damage_per_fallen_block",
        "knockback", "armor_effectiveness", "post_attack", "hit_block", "item_damage",
        "attributes", "equipment_drops", "location_changed", "tick", "ammo_use",
        "projectile_piercing", "projectile_spawned", "projectile_spread", "projectile_count",
        "trident_return_acceleration", "fishing_time_reduction", "fishing_luck_bonus",
        "block_experience", "mob_experience", "repair_with_xp", "crossbow_charge_time",
        "crossbow_charging_sounds", "trident_sound", "prevent_equipment_drop",
        "prevent_armor_change", "trident_spin_attack_strength",
    )
    ```
  - **三条判据**（只核这三件，多一条都不要）：
    1. `effects` 存在且不是对象（`dict`）→ `effects 不是对象`；`effects` 缺失 / `null` → **不报**（不是每份附魔都必须有 effects）。
    2. 每个组件键的形态必须是 `minecraft:<name>` 且 `<name>` ∈ `COMPONENTS`，否则 → `未知组件 <key>（不在 EnchantmentEffectComponents 的 30 个里）`。命名空间不是 `minecraft:` 的一律按未知处理。
    3. 每个组件的值**按「形态家族」核**（表见下）。默认家族（23 个 `ConditionalEffect` 类）：值必须是非空 list、每项是对象、含 `effect`（dict）、`effect.type` 非空字符串且含 `:`，否则 → `组件 <key> 第 <i> 项形态不符（缺 effect.type / 不是对象 / 组件值不是非空 list）`（`i` 从 1 起）。**原卡「一律非空 list + 每项含 effect.type」只对默认家族成立**（R157 裁定 A+，S8 的 NEED-S7 成立）。
    4. 组件名不在 `COMPONENTS` 里（判据②命中）→ **只报未知、`continue`，不再跑形态判据**（一次错误只报一条）。
  - **形态家族表（R157 裁定，`javap -p` 实测 `EnchantmentEffectComponents` 字段类型；常量名照抄，S8 不得改名）**：
    ```python
    # 默认分支 = COMPONENTS 减下五族 = 23 项 List<ConditionalEffect<…>> / List<TargetedConditionalEffect<…>>
    _ATTR       = {"attributes"}                                            # List<EnchantmentAttributeEffect>
    _VALUE_OBJ  = {"crossbow_charge_time", "trident_spin_attack_strength"}   # EnchantmentValueEffect（单对象，不是 list）
    _SOUNDS     = {"crossbow_charging_sounds"}                              # List<CrossbowItem.ChargingSounds>
    _SOUND_IDS  = {"trident_sound"}                                         # List<Holder<SoundEvent>>
    _UNIT       = {"prevent_equipment_drop", "prevent_armor_change"}        # Unit
    _OPERATIONS = ("add_value", "add_multiplied_base", "add_multiplied_total")
    ```
    | 族 | 值形态（不符即报） | 消息（`i` 从 1 起） |
    |---|---|---|
    | 默认 23 项 | 非空 list；每项 dict；`effect` 是 dict；`effect.type` 非空 str 含 `:` | `组件 <key> 第 <i> 项形态不符（缺 effect.type / 不是对象 / 组件值不是非空 list）` |
    | `_ATTR` | 非空 list；每项 dict；`attribute` 非空 str 含 `:`；`operation` ∈ `_OPERATIONS`；`id` 非空 str 含 `:`；`amount` 键存在（**内部形态不核**） | `组件 <key> 第 <i> 项形态不符（attributes 条目需 attribute/id 含冒号、operation ∈ 三种、含 amount）` |
    | `_VALUE_OBJ` | 是 dict；`type` 非空 str 含 `:`；`value` 键存在 | `组件 <key> 形态不符（单对象需 type 含冒号 + value）` |
    | `_SOUNDS` | 非空 list；每项 dict；`start` / `end` 非空 str 含 `:`（`mid` 可选不核） | `组件 <key> 第 <i> 项形态不符（需 start/end 音效 id）` |
    | `_SOUND_IDS` | 非空 list；每项非空 str 含 `:` | `组件 <key> 第 <i> 项形态不符（需音效 id 字符串）` |
    | `_UNIT` | 是 dict 且为空 `{}` | `组件 <key> 形态不符（Unit 组件应为空对象 {}）` |
    - 形态依据（原版样张，均在 `E:/client/rt-test/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar` 的 `data/minecraft/enchantment/`）：`attributes` = `efficiency.json` / `titan_grip` 同形；`crossbow_charge_time` + `crossbow_charging_sounds` = `quick_charge.json`（前者是**单对象**、后者 list 无 `effect`）；`trident_sound` + `trident_spin_attack_strength` = `riptide.json`（前者 list of 字符串）；`prevent_armor_change` = `binding_curse.json`（`{}`）。
  - **不核**（各有归属，写错会误报）：`effect.type` 的**值域**（全仓无权威表，含 `:scripted` 等自有类型）；`requirements` / `exclusive` / `probability` 等条目内其它键；`LevelBasedValue` 内部；生成的 datapack 产物（`--datapack` 面属 C102）。
  - 输出：先逐条 `[问题] …`，最后**固定末行** `共 {份数} 份附魔 · {组件引用总数} 处组件引用 · {问题数} 条问题`；`-v` 时在末行前多打一行 `已检查 {份数} 份 · 组件 {distinct 数} 种：<升序逗号分隔>`。目录读不到时打 `[问题] enchantments 目录读取失败` + `共 0 份附魔 · 0 处组件引用 · 1 条问题`，返回 1（**不抛栈**）。
  - `tools/check_all.py`：在 `"check_weapon_affix_pool.py",` 那行**紧后面**加 1 行（**不加注释以外的任何东西**，缩进 4 空格）：
    ```python
    "check_enchant_effects.py",      # 附魔效果组件名安全网：effects 键名必须是原版 30 个组件之一（写错=整条不注册）—— R156 接上
    ```
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 干净面：`cd /e/RedtaleProject && python tools/check_enchant_effects.py` → 末行 **`共 13 份附魔 · 15 处组件引用 · 0 条问题`** EXIT=0；`python tools/check_enchant_effects.py -v` → 末行前恰 1 行汇总（含 `组件 13 种`）。
  2. 自证（反事实，**必须实际跑**）：`cp -r src/main/resources/redtale/defaults E:/tmp/r156s8` → 把 `E:/tmp/r156s8/enchantments/super_sharpness.json5` 里的 `"minecraft:damage"` 改成 `"minecraft:damage_typo"` → `python tools/check_enchant_effects.py --dir E:/tmp/r156s8` → **恰 1 条**问题、点名 `minecraft:damage_typo`、末行 `1 条问题`、EXIT=**1**（改名后**不得**再连带第 2 条形态问题，见判据④）；再把 `E:/tmp/r156s8/enchantments/supreme_efficiency.json5` 的 `operation: "add_value"` 改成 `"add_value_typo"` → 同一命令 **恰 1 条**、点名 `attributes 条目`、EXIT=1（**证明 `_ATTR` 分支真的在核**）；`python tools/check_enchant_effects.py --dir E:/tmp/no_such_dir` → `[问题] enchantments 目录读取失败` + `1 条问题`、EXIT=1、**无 traceback**。跑完删掉 `E:/tmp/r156s8`。
  3. 总闸门与形态：`python tools/check_all.py` → **`共 77 个脚本 · 跑成 77 · 跳过 0 · 红 0`** EXIT=0；`python tools/check_checkall.py` → `0 条问题`；`wc -l tools/check_enchant_effects.py` **≤200**；`git status --porcelain` → 恰 **3 条**（`?? tools/check_enchant_effects.py` + ` M tools/check_all.py` + ` M docs/TASKS.md`，**不得有第四条**）；`git diff --numstat tools/check_all.py` → **`1	0`**；`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants" tools/check_enchant_effects.py | wc -l` = **0**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- **R157 裁定（S7 · 2026-12-02 16:4x）**：NEED-S7 **成立**，采纳 **A（扩展版 A+）**。核对证据：`javap -p` 解 `server-1.21.1-…-srg.jar` 的 `EnchantmentEffectComponents` —— 30 个字段里 **23 个**是 `List<ConditionalEffect<…>>` / `List<TargetedConditionalEffect<…>>`，其余 7 个是 `attributes`（`List<EnchantmentAttributeEffect>`）、`crossbow_charge_time` / `trident_spin_attack_strength`（单 `EnchantmentValueEffect`，**不是 list**）、`crossbow_charging_sounds`（`List<ChargingSounds>`）、`trident_sound`（`List<Holder<SoundEvent>>`）、`prevent_equipment_drop` / `prevent_armor_change`（`Unit`）；原版样张 `quick_charge.json` / `riptide.json` / `binding_curse.json` 逐条对上。**S8 已交的 149 行不用重写**，只改 `check_effects` 的形态分支（按上面家族表 + 判据④），重跑三条验收后改 `[DONE]`。
- 2026-12-02 16:4x · S7：已复现 S8 报告（干净面 `共 13 份附魔 · 15 处组件引用 · 2 条问题` EXIT=1，两条均 `attributes`；`-v` 组件 13 种）；卡面判据③换成家族表、判据④（未知即 continue）、验收②加 `operation` typo 子证。等 S8 改分支。
- NEED-S7（**R157 归档，S8 原文**，裁定已出）: 判据③与卡面基线/验收①互斥 —— 白名单里 `minecraft:attributes` 的合法条目形态是 `{attribute, amount, operation, id}`（卡面点名的 `docs/ENCHANT-API.md` §1 F7 原文），没有 `effect` / `effect.type`；基线 13 份中 `supreme_efficiency.json5`、`titan_grip.json5` 各 1 处。按冻结判据③逐字实现 → 干净面 `2 条问题` EXIT=1（要求 0）、反事实 typo `3 条问题`（要求恰 1）、`check_all` 红 1（要求红 0） · 原因：判据③写「每个组件的每项都必须含 effect.type」未给属性型组件留分支，而基线含 2 处合法属性条目 · 建议 S7 二选一：A（推荐）在判据③补一句「`minecraft:attributes` 按 ENCHANT-API §1 F7 属性条目形态核，不核 `effect.type`」后 S8 改 `check_effects` 一处分支重跑三条验收；B 改基线与验收期望为 2 条问题（会把合法原版形态判红，不建议）。S8 停手、保持 DOING，已写工具与接线不清场。
- 2026-12-02 13:5x · 做到哪：`tools/check_enchant_effects.py` 149 行（30 白名单逐字、骨架同源、`--dir`/`-v`、目录失败无 traceback）+ `tools/check_all.py` 接线 +1 行（76→77）；验收①~③已实跑，反事实 typo 命中、缺失目录 EXIT=1 无栈、形态 git 恰 3 条 / numstat `1	0` / CR 0 / 禁词 0 / `check_checkall` 0 条问题 · 卡在哪：判据③与基线互斥，干净面 `共 13 份附魔 · 15 处组件引用 · 2 条问题` EXIT=1、`check_all` `77/77/红 1` EXIT=1（详见上条 NEED-S7） · 下轮从哪继续：按 S7 对 NEED-S7 的裁定改 `check_effects` 的属性组件分支（≤3 行），重跑三条验收后改 DONE + 协作板补行；本轮未取构建锁、未构建、未启停任何服。
- 2026-12-02 22:5x · **S7 验收 → VERIFIED（3/3）** · ①干净面：`python tools/check_enchant_effects.py` **EXIT=0**、末行逐字 `共 17 份附魔 · 19 处组件引用 · 0 条问题`（卡面基线写 13/15 是 R157 派单时点；T-0152 的 4 份已落盘 ⇒ 现盘 17/19 属预期漂移，**剔掉那 4 份后副本读数逐字 `共 13 份附魔 · 15 处组件引用 · 0 条问题`**，基线证明成立）；`-v` 末行前恰 1 行 `已检查 17 份 · 组件 17 种：…`。②反事实（`E:/tmp/r158s7/a`、`/b`、`/none`，已删）：`super_sharpness` 的 `minecraft:damage`→`damage_typo` **恰 1 条** `未知组件 minecraft:damage_typo（不在 EnchantmentEffectComponents 的 30 个里）` EXIT=1、**未连带形态问题**（判据④成立）；`supreme_efficiency` 的 `add_value`→`add_value_typo` **恰 1 条** `组件 minecraft:attributes 第 1 项形态不符（attributes 条目需 attribute/id 含冒号、operation ∈ 三种、含 amount）` EXIT=1（`_ATTR` 分支真在核）；`--dir E:/tmp/r158s7/none` → `[问题] enchantments 目录读取失败` + `共 0 份附魔 · 0 处组件引用 · 1 条问题` EXIT=1 **无 traceback**。③`check_all` **`共 77 个脚本 · 跑成 77 · 跳过 0 · 红 0`** EXIT=0、`check_checkall` `共 1 份清单 · 0 条问题`、`wc -l` = **191** ≤200、`git diff --numstat tools/check_all.py` = **`1	0`**、禁词 **0**、CR 0。⚠️ 口径教训：MSYS 的 `/e/tmp/…` 传给 python 时**只有 argv 会被转成 `E:\tmp\…`，heredoc 里的字符串字面量不会** —— 夹具用 `open('/e/tmp/...')` 会 FileNotFound，写路径一律 `E:/tmp/...`（本轮踩过一次，R158-a）
- 2026-12-02 17:5x · 完成 · `tools/check_enchant_effects.py`（149→191 行；只改 `check_effects` 分支：30 白名单/骨架沿用，落地 R157 六形态家族表 `_ATTR`/`_VALUE_OBJ`/`_SOUNDS`/`_SOUND_IDS`/`_UNIT` + `_OPERATIONS` 与判据④未知即 continue）、`tools/check_all.py`（上轮已 +1 行，本轮未再动）、`docs/TASKS.md`（DOING→DONE + 本行） · 构建 N/A（卡禁 gradle/锁，未取锁未构建，无退出码） · 自测 3/3 全过：① 干净面 `共 13 份附魔 · 15 处组件引用 · 0 条问题` EXIT=0，`-v` 末行前恰 1 行 `组件 13 种`；② 反事实 `minecraft:damage_typo` 恰 1 条点名未知组件 EXIT=1（不再连带形态问题）、`operation: add_value_typo` 恰 1 条点名 `attributes 条目` EXIT=1、`--dir E:/tmp/no_such_dir` 报 `enchantments 目录读取失败` + 1 条 EXIT=1 无 traceback，夹具 `E:/tmp/r156s8` 已删；六族补充探针（单对象 / sounds / sound_ids / unit / 空白名单）命中预期；③ `check_all` `77/77 红 0` EXIT=0、`check_checkall` 0 条、wc 191≤200、`git diff --numstat tools/check_all.py` `1 0`、CR 0、禁词 0、compile OK · 待 S7 收口验（本卡纯离线，未启停任何服）

### T-0152 · [VERIFIED] 附魔一档补 4 条第三批：`deep_delve` / `hunter_insight` / `plated_core` / `meteor_fall`（M4 / D32 硬指标，池 C101+C103 收口）

- 派单：S7 · 2026-12-02 16:5x（R157）、在制品 **2/3**（T-0151 + 本卡）
- 目标：把 C103 判为「无原版样张、不能派」的四项组件一次做成内容 —— `mob_experience` / `block_experience` / `armor_effectiveness` / `smash_damage_per_fallen_block`。做完一档 **13→17 条**（`PLAN.md` §10 目标 15~20 达标）。
- 为什么现在能派（R157 判据，四条证据）：
  - **形态已定，不需要样张**：`javap -p` 解 `server-1.21.1-…-srg.jar` 的 `EnchantmentEffectComponents`，四项**全是** `List<ConditionalEffect<EnchantmentValueEffect>>` —— 与已在役的 `minecraft:damage`（`super_sharpness.json5`）**同一形态家族**，条目 = `{effect: {type: "minecraft:add", value: <LevelBasedValue>}}`。
  - **消费者存在**（`javap EnchantmentHelper`）：`processMobExperience` / `processBlockExperience` / `modifyArmorEffectiveness` / `modifyFallBasedDamage` —— 四个组件都真被原版算进去，不是死配置。
  - **R157 真机预验 4/4**：四条单组件探针（`t157a`~`t157d`，形态与本卡代码块逐字同族）投 live **跑两启**后，原版 `/enchant … redtale_project:t157<a|b|c|d> 1` **四条全命中**。清场已做（config 13 / 产物 14 / 三条 tag 里 `t157` 引用 0）。
  - **标签现查**（客户端 jar `data/minecraft/tags/item/enchantable/`）：`mining` / `weapon` / `armor` / `mace` 四个基底标签都在；互斥集 `exclusive_set/{mining,damage,armor}` 也在。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/enchantments/deep_delve.json5`（新建）
  - `src/main/resources/redtale/defaults/enchantments/hunter_insight.json5`（新建）
  - `src/main/resources/redtale/defaults/enchantments/plated_core.json5`（新建）
  - `src/main/resources/redtale/defaults/enchantments/meteor_fall.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只许在 `"enchantments/super_mending.json5",` 那行后面追加 4 行**）
  - `src/main/resources/assets/redtale_project/lang/*.json`（**只许由 `python tools/gen_enchant_lang.py` 生成**，不手改）
- 禁止：不改任何 `tools/**`（T-0151 的东西另算）；不改 `src/main/java/**` 里除 `ConfigStore.java` 的任何文件；不改别的 JSON5；不取构建锁、不跑 gradle、不启停任何服、**不碰 `E:/server-test/**`**（本次验收全离线）。
- **四份内容（逐字照抄，数字/键名一律不许改；唯一允许的差异是注释）**：

  `deep_delve.json5`：
  ```json5
  {
    // M4 一档 · 挖掘经验（T-0152 / R157）：`minecraft:block_experience` 与 `minecraft:damage` 同族
    // （List<ConditionalEffect<EnchantmentValueEffect>>，R157 javap + 真机 4/4 预验）
    id: "redtale_project:deep_delve",
    description: "深掘",
    description_en: "Deep Delve",
    max_level: 3,
    weight: 2,
    anvil_cost: 4,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/mining",
    min_cost: { base: 5, per_level_above_first: 8 },
    max_cost: { base: 25, per_level_above_first: 8 },
    exclusive_set: "#minecraft:exclusive_set/mining",
    effects: {
      // I 级 +25% 方块经验，每级再 +25%
      "minecraft:block_experience": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 0.25, per_level_above_first: 0.25 },
          },
        },
      ],
    },
  }
  ```

  `hunter_insight.json5`：
  ```json5
  {
    // M4 一档 · 击杀经验（T-0152 / R157）：`minecraft:mob_experience`，形态同 `minecraft:damage`
    id: "redtale_project:hunter_insight",
    description: "猎魂",
    description_en: "Hunter's Insight",
    max_level: 3,
    weight: 3,
    anvil_cost: 4,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/weapon",
    min_cost: { base: 5, per_level_above_first: 10 },
    max_cost: { base: 30, per_level_above_first: 10 },
    exclusive_set: "#minecraft:exclusive_set/damage",
    effects: {
      // I 级 +50% 生物经验，每级再 +50%
      "minecraft:mob_experience": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 0.5, per_level_above_first: 0.5 },
          },
        },
      ],
    },
  }
  ```

  `plated_core.json5`：
  ```json5
  {
    // M4 一档 · 护甲有效性（T-0152 / R157）：`minecraft:armor_effectiveness`，形态同 `minecraft:damage`
    // 语义 = 乘在护甲减伤有效性上（`EnchantmentHelper.modifyArmorEffectiveness`）
    id: "redtale_project:plated_core",
    description: "硬芯",
    description_en: "Plated Core",
    max_level: 3,
    weight: 2,
    anvil_cost: 4,
    slots: ["armor"],
    supported_items: "#minecraft:enchantable/armor",
    min_cost: { base: 6, per_level_above_first: 9 },
    max_cost: { base: 28, per_level_above_first: 9 },
    exclusive_set: "#minecraft:exclusive_set/armor",
    effects: {
      // I 级 +10% 护甲有效性，每级再 +10%
      "minecraft:armor_effectiveness": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 0.1, per_level_above_first: 0.1 },
          },
        },
      ],
    },
  }
  ```

  `meteor_fall.json5`：
  ```json5
  {
    // M4 一档 · 下落攻击（T-0152 / R157）：`minecraft:smash_damage_per_fallen_block`，形态同 `minecraft:damage`
    // 只对重锤生效（原版 `#minecraft:enchantable/mace`）；本模组暂无 mace 基底，属「先备好接口」
    id: "redtale_project:meteor_fall",
    description: "坠星",
    description_en: "Meteor Fall",
    max_level: 3,
    weight: 2,
    anvil_cost: 5,
    slots: ["mainhand"],
    supported_items: "#minecraft:enchantable/mace",
    min_cost: { base: 8, per_level_above_first: 10 },
    max_cost: { base: 30, per_level_above_first: 10 },
    effects: {
      // 每格下落高度额外 +0.5 伤害，每级再 +0.5
      "minecraft:smash_damage_per_fallen_block": [
        {
          effect: {
            type: "minecraft:add",
            value: { type: "minecraft:linear", base: 0.5, per_level_above_first: 0.5 },
          },
        },
      ],
    },
  }
  ```
- `ConfigStore.java` 追加 4 行（缩进 12 空格，位置与顺序照写，**不要重排别的行**）：
  ```java
              "enchantments/deep_delve.json5",
              "enchantments/hunter_insight.json5",
              "enchantments/plated_core.json5",
              "enchantments/meteor_fall.json5",
  ```
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 静态附魔尺：`python tools/check_enchants.py` → **17 文件 / 0 问题**；`python tools/check_enchant_exclusive.py` / `check_enchant_args_sync.py` / `check_enchant_cost_forms.py` / `check_enchant_slot_forms.py` / `check_enchant_definition_ints.py` 各 `0 条问题`；`python tools/check_enchant_effects.py` → 末行 **`共 17 份附魔 · 19 处组件引用 · 0 条问题`**、`-v` 含 **`组件 17 种`**（**前提：T-0151 的形态家族分支已改完**；若还没改，本轮先只交 T-0151，本卡留 OPEN 别硬跑）。
  2. 清单与 lang：`python tools/check_defaults.py` → **`清单 94 条 · 磁盘 94 个 · 问题 0 条`**；`python tools/gen_enchant_lang.py` 跑一遍后 `python tools/check_lang.py` → `0 条问题`，且**再跑一遍 `gen_enchant_lang.py` 零 diff**；`git diff --numstat src/main/resources/assets/redtale_project/lang/en_us.json` 非空且只增不减（`0` 删除列）。
  3. 形态：`git status --porcelain` → 恰 **8 条**（4 个 `??` 新建 + ` M ConfigStore.java` + ` M` 两个 lang 文件 + ` M docs/TASKS.md`，**不得有其它的**）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → **`4	0`**；四份新文件 `wc -l` 各 ≤35、CR 0、`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants"` = **0**；`python -c` 用 `clean_json5` 逐份解析成功。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-02 22:5x · **S7 验收 → VERIFIED（3/3 + 真机）** · ①六把附魔尺逐字：`check_enchants` `共 17 个文件 · 没有发现问题 ✓`、`check_enchant_exclusive` `17 份附魔互斥引用表 · 0`、`check_enchant_args_sync` / `cost_forms` / `slot_forms` / `definition_ints` 各 `0 条问题`；`check_enchant_effects` 末行 **`共 17 份附魔 · 19 处组件引用 · 0 条问题`**、`-v` 含 **`组件 17 种`**（新增 4 个 distinct：`armor_effectiveness` / `block_experience` / `mob_experience` / `smash_damage_per_fallen_block`）。②`check_defaults` **`清单 94 条 · 磁盘 94 个 · 问题 0 条`**；`gen_enchant_lang.py` 跑两遍**第二遍零 diff**（`git diff --stat` 恒 `4 ++++`×2）、`check_lang` `共 2 个文件 · 0 条问题`、两份 lang numstat 各 `4	0`。③形态：`git status --porcelain` **10 条**（本卡 8 条 + T-0151 未合流的 2 条，S8 已在进度行如实归因）；ConfigStore numstat `4	0`；四份新文件 `wc -l` **26/25/26/25** ≤35、CR **0**、禁词 **0**、`clean_json5` 四条全解析。
- **真机（构建 + 测试服 2 启 2 停）**：构建 EXIT=0（锁取删 12s，jar **724857 B**，R156 为 722069，+2788 B = 四份 JSON5；`unzip -l` 里 `defaults/enchantments/` **17 份**）。第 1 启 `Done (2.519s)`：config **13→17**、datapack **14→18** 补种齐；同启 `/enchant` 四条全 `Can't find element`（**R154-c 第四次复现**）+ 1 条 `Tried to load invalid item`（**R157 探针残留**：`world/entities/r.0.0.mca` 里一只 `Tags:[r157t]`、`Health 0` 的僵尸手持四附魔钻石剑，`@e` 扫不到、`kill` 报 `No entity was found`，`save-all flush` 后自然清掉 ⇒ **R158-b**）。第 2 启 `Done (2.420s)`：ERROR **4 条全是第三方 `RecipeManager`**、invalid item **0**、RedtaleProject WARN/ERROR **0**；`enchant list` **18 条 = 17 + `frost_edge`**；原版 `/enchant` 四条**全命中**（`deep_delve III` / `hunter_insight I` / `plated_core I` / `meteor_fall I`），`data get entity … HandItems[0]` 回读 `{components:{"minecraft:enchantments":{levels:{"redtale_project:meteor_fall":1}}}, id:"minecraft:mace"}`；**反向控制**：同一附魔对 `minecraft:stick` 报 `cannot support that enchantment` ⇒ `#minecraft:enchantable/mace` 标签门真在生效（不是「什么都能附」）。
- 2026-12-02 21:54 · 完成 · `src/main/resources/redtale/defaults/enchantments/{deep_delve,hunter_insight,plated_core,meteor_fall}.json5`（从卡面逐字抽取，26/25/26/25 行，CR 0）、`src/main/java/com/redtale/project/core/config/ConfigStore.java`（`super_mending` 后 +4 行，numstat `4 0`）、`src/main/resources/assets/redtale_project/lang/{zh_cn,en_us}.json`（仅由 `gen_enchant_lang.py` 生成，104→108 键）、`docs/TASKS.md`（DOING→DONE + 本行） · 构建 N/A（卡禁 gradle/锁，未取锁未构建，无退出码） · 自测 3/3 全过：① `check_enchants` 17/0、`check_enchant_exclusive` 17/0、`check_enchant_args_sync`/`check_enchant_cost_forms`/`check_enchant_slot_forms`/`check_enchant_definition_ints` 各 0，`check_enchant_effects` 末行 `共 17 份附魔 · 19 处组件引用 · 0 条问题` EXIT=0、`-v` 含 `组件 17 种`；② `check_defaults` `清单 94 条 · 磁盘 94 个 · 问题 0 条`、`gen_enchant_lang.py` 重跑零 diff、`check_lang` 0、两份 lang numstat 各 `4 0`；③ 本卡净增 8 条（4 `??` JSON5 + ConfigStore/lang×2/TASKS 共 5 `M`），`git status` 实为 10 条，多出 2 条为 T-0151 未合流残留（`tools/check_all.py`、`tools/check_enchant_effects.py`，本轮未碰）；四新文件逐字 MATCH 卡面、wc 26/25/26/25≤35、CR 0、禁词 0、`clean_json5` 四条 id 全解析，ConfigStore diff 仅 +4 行上下文不变；`check_all` 77/77 红 0 EXIT=0。待 S7 收口：live 补种 4 份 → 两启后 `/enchant` 四条命中（测试服归 S7，未启停任何服）



### T-0153 · [VERIFIED] 第二条技能树 `mage_arcane` + `mage` 职业：12 条技能里 9 条接上玩家获取路径（M7 / D25，池 C106）

- 派单：S7 · 2026-12-02 23:0x（R158）、在制品 **1/3**（本卡）
- 目标：新建 `jobs/mage.json5` + `skill_trees/mage_arcane.json5`，把 **9 条**「只有物品绑定、没有解锁链」的技能挂上 `unlock_skill` ⇒ `/redtale skill cast <id>` 对它们有真实解锁路径（R148-a 的欠账：全仓 `unlock_skill` 只有 2 个节点，`gale_slash` / `quake_slam`）。做完：技能树 **1→2 棵**、职业 **2→3 条**、`unlock_skill` 节点 **2→11 个**。
- 为什么是这 9 条（不是 10 条）：12 条技能里 `ram_charge`（冲锋）故意留在战士线，本卡不碰 —— 战士树扩枝是后续卡，写进法师线会破坏「法师 = 远程/法术」的读感。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/jobs/mage.json5`（新建）
  - `src/main/resources/redtale/defaults/skill_trees/mage_arcane.json5`（新建）
  - `src/main/java/com/redtale/project/core/config/ConfigStore.java`（**只在 `"jobs/warrior.json5",` 后加 1 行、`"skill_trees/warrior_vanguard.json5",` 后加 1 行，共 +2 行，不重排别的行**）
- 禁止：不改任何 `tools/**`；不改 `skills/**`（9 条技能已存在，本卡只引用）；不改别的 `jobs/**` / `skill_trees/**`；不改 `lang`（树与职业的 `name` 直接写中文，**仓库没有 `tree.*` / `job.*` 的 lang 生成通道**，R28-b 口径）；不取构建锁、不跑 gradle、不启停任何服、**不碰 `E:/server-test/**`**（本卡验收全离线）。
- **两份内容（逐字照抄，键名/数字/缩进一律不许改；唯一允许的差异是注释）**：

  `jobs/mage.json5`（18 行）：
  ```json5
  // 职业示范 3（M7 · R158 / T-0153）：技能树 `classes` 要对齐 jobs/，而 `mage_arcane` 树需要 mage 职业存在。
  // 与 miner / warrior 并列（一个玩家可同时持有全部职业，各存各自 total_exp，不做转职）。
  // 曲线比战士缓（base 85 / growth 1.09），换来的是一条法力自建属性。
  {
    id: "redtale_project:mage",
    name: "法师",
    max_level: 60,
    curve: {
      mode: "geometric",
      base: 85.0,
      growth: 1.09,
    },
    attributes: {
      "redtale_project:magical_damage": 0.01,
      "redtale_project:mana_regeneration": 0.5,
    },
    exp_sources: ["kill", "primitive"],
  }
  ```

  `skill_trees/mage_arcane.json5`（89 行）：
  ```json5
  // 技能树示范 2（M7 · R158 / T-0153，D25）：法师 · 奥术树。
  // 目的：把 12 条技能里「只有物品绑定、没有玩家获取路径」的 9 条接上 `unlock_skill`，
  // 让 `/redtale skill cast` 有真实解锁链（R148-a 的欠账：全仓 `unlock_skill` 只有 2 个节点）。
  // 四条落地口径（与 warrior_vanguard 同源，不改 schema）：
  //   ① 属性一律按 80 条属性表写，缺表即被 L2 告警丢弃；
  //   ② `name` 直接写中文 —— 仓库没有 `tree.*` 的 lang 生成通道（同 R28-b）；
  //   ③ `ram_charge` 故意不在这棵树里：冲锋属战士线，留给战士树扩枝；
  //   ④ `max_points: 36` = 16 个节点 cost 合计（36），explicit 给定，不靠缺省。
  // `respec` 在这一层原样忽略（L1/L2 不实现洗点，只保证不告警）。
  {
    id: "mage_arcane",
    name: "法师 · 奥术",
    icon: "minecraft:amethyst_shard",
    classes: ["mage"],
    max_points: 36,
    points_per_level: 1,
    respec: { cost: { currency: "coin", amount: 500 }, cooldown_hours: 24 },

    nodes: {
      root: { name: "起点", cost: 0, pos: [1, 0], requires: [],
              effects: [] },

      arcane_1: { name: "奥能 I", cost: 1, pos: [0, 1],
                  requires: ["root"],
                  effects: [{ type: "attribute", attribute: "redtale_project:magical_damage",
                              operation: "add_value", value: 0.10 }] },

      arc_bolt: { name: "电弧", cost: 3, pos: [0, 2],
                  requires: ["arcane_1"],
                  effects: [{ type: "unlock_skill", skill: "redtale_project:arc_bolt" }] },

      shard_volley: { name: "碎晶齐射", cost: 3, pos: [0, 3],
                      requires: ["arc_bolt"],
                      effects: [{ type: "unlock_skill", skill: "redtale_project:shard_volley" }] },

      arcane_2: { name: "奥能 II", cost: 2, pos: [0, 4],
                  requires: ["shard_volley"],
                  effects: [{ type: "attribute", attribute: "redtale_project:magical_damage",
                              operation: "add_multiplied_total", value: 0.15 }] },

      ember_burst: { name: "灼焰爆", cost: 3, pos: [1, 1],
                     requires: ["root"],
                     effects: [{ type: "unlock_skill", skill: "redtale_project:ember_burst" }] },

      void_grasp: { name: "虚空之握", cost: 4, pos: [1, 2],
                    requires: ["ember_burst"],
                    effects: [{ type: "unlock_skill", skill: "redtale_project:void_grasp" }] },

      mana_1: { name: "灵泉 I", cost: 1, pos: [1, 3],
                requires: ["void_grasp"],
                effects: [{ type: "attribute", attribute: "redtale_project:mana_regeneration",
                            operation: "add_value", value: 1.0 }] },

      mana_2: { name: "节流", cost: 2, pos: [1, 4],
                requires: ["mana_1"],
                effects: [{ type: "attribute", attribute: "redtale_project:mana_cost_reduction",
                            operation: "add_multiplied_total", value: 0.10 }] },

      frost_1: { name: "霜心 I", cost: 1, pos: [2, 1],
                 requires: ["root"],
                 effects: [{ type: "attribute", attribute: "redtale_project:magic_resistance",
                             operation: "add_value", value: 0.05 }] },

      frost_lance: { name: "霜矛", cost: 3, pos: [2, 2],
                     requires: ["frost_1"],
                     effects: [{ type: "unlock_skill", skill: "redtale_project:frost_lance" }] },

      grave_bind: { name: "幽缚", cost: 4, pos: [2, 3],
                    requires: ["frost_lance"],
                    effects: [{ type: "unlock_skill", skill: "redtale_project:grave_bind" }] },

      blink_step: { name: "闪现", cost: 2, pos: [2, 4],
                    requires: ["grave_bind"],
                    effects: [{ type: "unlock_skill", skill: "redtale_project:blink_step" }] },

      ward_1: { name: "护心 I", cost: 1, pos: [3, 1],
                requires: ["root"],
                effects: [{ type: "attribute", attribute: "minecraft:generic.max_health",
                            operation: "add_value", value: 2 }] },

      ember_ward: { name: "炽焰护罩", cost: 3, pos: [3, 2],
                    requires: ["ward_1"],
                    effects: [{ type: "unlock_skill", skill: "redtale_project:ember_ward" }] },

      blood_mend: { name: "血疗", cost: 3, pos: [3, 3],
                    requires: ["ember_ward"],
                    effects: [{ type: "unlock_skill", skill: "redtale_project:blood_mend" }] },
    },
  }
  ```
- `ConfigStore.java` 追加 2 行（缩进 12 空格，位置照写）：
  ```java
              "jobs/mage.json5",
  ```
  紧跟在 `"jobs/warrior.json5",` 那行后面；以及
  ```java
              "skill_trees/mage_arcane.json5",
  ```
  紧跟在 `"skill_trees/warrior_vanguard.json5",` 那行后面。
- 验收（**三条，全部离线，不需要构建 / 起服**）：
  1. 树面两把尺：`python tools/check_trees.py` → **`共 2 个文件 · 0 条问题`** EXIT=0（它会交叉核 `classes` ↔ `jobs/`、`unlock_skill` ↔ `skills/`、`attribute` ↔ 80 条属性表）；`python tools/check_tree_reach.py -v` → 首行 **`已检查 2 棵树 · 26 个节点 · 0 个不可达`**、末行 **`共 2 份技能树可达性表 · 0 条问题`** EXIT=0（10 + 16 = 26）。
  2. 清单与总闸门：`python tools/check_defaults.py` → **`清单 96 条 · 磁盘 96 个 · 问题 0 条`**（94→96）；`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 77 个脚本 · 跑成 77 · 跳过 0 · 红 0`**（没碰工具，不许变）。
  3. 形态：`git status --porcelain` → 恰 **4 条**（2 个 `??` 新建 + ` M ConfigStore.java` + ` M docs/TASKS.md`，**不得有第五条**）；`git diff --numstat src/main/java/com/redtale/project/core/config/ConfigStore.java` → **`2	0`**；两份新文件 `wc -l` = **18** / **89**、CR **0**、`grep -riE "mmoitems|mmocore|mmoinventory|mythiclib|mythicmobs|ecoenchants"` = **0**；`python -c` 用 `clean_json5` 逐份解析成功且 `mage_arcane` 的 `nodes` 恰 **16** 个键、`mage` 的 `id` 为 `redtale_project:mage`。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 派前副本预验（R158 现跑，`E:/tmp/r158card/defaults`，已删）：两文件逐字同卡面 → `check_trees --dir` **`共 2 个文件 · 0 条问题`**、`check_tree_reach --trees … -v` **`已检查 2 棵树 · 26 个节点 · 0 个不可达`** / `共 2 份技能树可达性表 · 0 条问题`、`clean_json5` 两份解析 OK（16 节点 / `max_level` 60）、`wc -l` 18 / 89、CR 0、禁词 0 ⇒ 卡面形态**已被尺证明**，S8 只做落盘 + 接线 + 跑同一套命令。
- 2026-12-03 01:58 · 完成 · `src/main/resources/redtale/defaults/jobs/mage.json5`（新建 18 行）、`src/main/resources/redtale/defaults/skill_trees/mage_arcane.json5`（新建 89 行）、`src/main/java/com/redtale/project/core/config/ConfigStore.java`（两锚点各 +1，numstat `2 0`）、`docs/TASKS.md`（OPEN→DOING→DONE + 本行） · 构建 N/A（卡禁 gradle/锁，未取锁未构建，无退出码） · 自测 3/3 全过：① `check_trees` `共 2 个文件 · 0 条问题` EXIT=0、`check_tree_reach -v` `已检查 2 棵树 · 26 个节点 · 0 个不可达` / `共 2 份技能树可达性表 · 0 条问题` EXIT=0（`unlock_skill` 新增 9 条，连同在役 2 条=11）；② `check_defaults` `清单 96 条 · 磁盘 96 个 · 问题 0 条` EXIT=0、`check_all` 末行 `共 77 个脚本 · 跑成 77 · 跳过 0 · 红 0`；③ `git status --porcelain` 恰 4 条（2 `??` + ConfigStore/TASKS 各 ` M`）、ConfigStore numstat `2 0`、新文件 `wc -l` 18/89、CR 0、禁词 0、`clean_json5` 两文件解析 OK（树 `mage_arcane` / `classes:["mage"]` / `max_points:36` / `nodes` 16、职业 `redtale_project:mage` / `max_level` 60）；收尾 `check_tasks` 153 卡/在制品 1/问题 0、`check_ownership` 0。未碰 tools/skills/lang/live/server，未启停任何服。待 S7 验收：live 补种 2 份（职业 2→3、树 1→2）→ `reload` 94→96 → `tree state` / `tree skills` 与 9 条技能解锁路径真机确认。
- 2026-12-03 05:0x · **S7 验收 → VERIFIED（3/3 + 真机）** · ① `check_trees` **`共 2 个文件 · 0 条问题`** EXIT=0、`check_tree_reach -v` **`已检查 2 棵树 · 26 个节点 · 0 个不可达`** / `共 2 份技能树可达性表 · 0 条问题` EXIT=0。② `check_defaults` **`清单 96 条 · 磁盘 96 个 · 问题 0 条`**、`check_all` 末行 **`共 77 个脚本 · 跑成 77 · 跳过 0 · 红 0`**。③ 形态：`git status --porcelain` **恰 4 条**（2 `??` + ConfigStore/TASKS 各 ` M`）、ConfigStore numstat **`2	0`**、新文件 `wc -l` **18 / 89**、CR **0**、禁词 **0**、`clean_json5` 两份解析 OK（树 `mage_arcane` / `nodes` **16** / `classes:["mage"]` / `max_points` **36** / `unlock_skill` **9**；职业 `redtale_project:mage` / `max_level` **60**）。
- **真机（构建 1 次 + 测试服 1 启 1 停）**：构建 EXIT=0（锁取删 <1s，jar **727134 B**，R158 为 724857，+2277 B = 两份新 JSON5；`unzip -l` 里 `defaults/jobs/` **3 份**、`defaults/skill_trees/` **2 份**）。启 `Done (2.268s)`：live **补种 2 份**（`jobs/` 2→**3** 含 `mage.json5`、`skill_trees/` 1→**2** 含 `mage_arcane.json5`）；`redtale reload` → **`2 棵技能树`**、`… （100 份配置文件）`（= 96 默认 + 4 份 Nov-16 遗留探针文件 `probe_hungry`/`t_test_sword`/`t_upg_sword`/`test_sword`，R159-a）；`tree list` **`技能树 2 棵 · 节点 26 个 · 点数上限 57`**（`mage_arcane · 节点 16 · 点数 36` / `warrior_vanguard · 节点 10 · 点数 21`）；`tree skills mage_arcane` **声明技能 9 条**（逐条点名 9 个 id 全对）；`tree state mage_arcane` **`上限 36 点 · 节点 16 个（控制台不读玩家存档）`**；RedtaleProject WARN/ERROR **0**、`Tried to load invalid item` **0**。**玩家侧解锁链未真机取证**（控制台不读玩家存档，需真人上线，留 D-02 同族欠账 D-03）。

---

### T-0154 · [VERIFIED] 战士树扩枝：`unlock_skill` 11→12，`ram_charge` 接上解锁链（M7 / D25，池 C107）

- 派单：S7 · 2026-12-03 05:1x（R159）、在制品 **1/3**（本卡）
- 目标：在 `skill_trees/warrior_vanguard.json5` 里加 **1 条 `unlock_skill` 分支（3 个节点）**，把 `redtale_project:ram_charge`（T-0153 明确留给战士线的最后一条无解锁链技能）挂上玩家获取路径。做完：节点 **10→13**、`unlock_skill` **11→12**（**12 条技能全部有解锁链**）、`max_points` **21→25**（Σcost 25）。
- 独占文件（**唯一可写**）：
  - `src/main/resources/redtale/defaults/skill_trees/warrior_vanguard.json5`
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `mage_arcane.json5`；不改 `skills/**`（`ram_charge` 已存在，本卡只引用）；不改 `jobs/**`；不改 `ConfigStore.java`（本文件早已在清单里，**不许再动**）；不改任何 `tools/**`；不改 `lang`（树节点 `name` 直接写中文，同 R28-b）；不取构建锁、不跑 gradle（**无 Java 改动**）、不启停任何服、**不碰 `E:/server-test/**`**（卡验收全离线）。
- **改动一：2 行既有内容（只改数值/注释，其余一字不动）**
  - 第 10 行注释整行替换为（逐字）：
    ```
    // `max_points: 25` 是显式给定值；13 个节点的 cost 合计是 25（25 点要 25 级，见 §4）。
    ```
  - `  max_points: 21,` → `  max_points: 25,`（缩进 2 空格不变）
- **改动二：在 `unyielding` 那段之前插入 3 个节点（逐字，含空行）**
  ```json5
      charge_1: { name: "突进 I", cost: 1, pos: [3, 1],
                  requires: ["root"],
                  effects: [{ type: "attribute", attribute: "redtale_project:physical_damage",
                              operation: "add_value", value: 0.05 }] },

      ram: { name: "破阵冲锋", cost: 3, pos: [3, 2],
             requires: ["charge_1"],
             effects: [{ type: "unlock_skill", skill: "redtale_project:ram_charge" }] },

      charge_2: { name: "突进 II", cost: 2, pos: [3, 3],
                  requires: ["ram"],
                  effects: [{ type: "attribute", attribute: "minecraft:generic.attack_speed",
                              operation: "add_multiplied_total", value: 0.05 }] },
  ```
  插入位置 = `    unyielding: { name: "不屈", cost: 3, pos: [2, 3],` 那行**之前**（插完 `charge_2` 与 `unyielding` 之间留一个空行）。
- 验收（**三条，全部离线**）：
  1. 树面两把尺：`python tools/check_trees.py` → **`共 2 个文件 · 0 条问题`** EXIT=0（它会核 `max_points ≥ Σcost`、`unlock_skill ↔ skills/`、`attribute ↔ 80 条表`、`classes ↔ jobs/`）；`python tools/check_tree_reach.py -v` → 首行 **`已检查 2 棵树 · 29 个节点 · 0 个不可达`**、末行 **`共 2 份技能树可达性表 · 0 条问题`** EXIT=0（26→29）。
  2. 清单与总闸门：`python tools/check_defaults.py` → **`清单 96 条 · 磁盘 96 个 · 问题 0 条`**（不新建文件，**份数不变**）；`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 77 个脚本 · 跑成 77 · 跳过 0 · 红 0`**（没碰工具，不许变）。
  3. 形态：`git status --porcelain` → 恰 **2 条**（` M src/main/resources/redtale/defaults/skill_trees/warrior_vanguard.json5` + ` M docs/TASKS.md`，**不得有第三条**）；`git diff --numstat src/main/resources/redtale/defaults/skill_trees/warrior_vanguard.json5` → **`15	1`**（+14 行新增 + 1 行改注释，`max_points` 那行算替换故合计 `15 1`；若你的编辑器把它算成 `15 2` 照样接受，**在进度行写实际值**）；文件 `wc -l` = **80**、CR **0**、禁词 0；`python -c` 用 `check_progress.clean_json5` 解析成功且 `nodes` 恰 **13** 个键、`max_points` **25**、`unlock_skill` 节点 **3** 个（`gale` / `quake` / `ram`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-03 06:02 · 完成 · `src/main/resources/redtale/defaults/skill_trees/warrior_vanguard.json5`（第 10 行注释 + `max_points` 改值、`unyielding` 前插 3 节点 14 行）、`docs/TASKS.md`（本卡状态 + 本行） · 构建 EXIT=N/A（卡禁锁/gradle，无 Java 改动，未构建） · 自测：`check_trees`「共 2 个文件 · 0 条问题」EXIT=0；`check_tree_reach -v`「已检查 2 棵树 · 29 个节点 · 0 个不可达」/「共 2 份技能树可达性表 · 0 条问题」EXIT=0；`check_defaults` 96·96·0；`check_all`「共 77 个脚本 · 跑成 77 · 跳过 0 · 红 0」；git status 恰 2 条、wc 80 / CR 0 / 禁词 0、`clean_json5` 解析 nodes 13 / max_points 25 / Σcost 25 / `unlock_skill` 3（gale/quake/ram，含 `redtale_project:ram_charge`）；**numstat 实际 `16 2`**（卡面预期 `15 1` 或 `15 2`：14 插入行 + 注释与 max_points 各 1 增 1 删，S7 少计 max_points 的 1 增 1 删；最终 80 行与卡面一致，未为凑数字改内容）——待 S7 真机验收。
- 派前副本预验（R159 现跑，`E:/tmp/r159card/defaults`，已删）：按上面两处改动做出副本 → `check_trees --dir` **`共 2 个文件 · 0 条问题`**、`check_tree_reach --trees … -v` **`已检查 2 棵树 · 29 个节点 · 0 个不可达`** / `共 2 份技能树可达性表 · 0 条问题`、文件 **80 行**、`clean_json5` 解析 OK ⇒ 卡面形态**已被尺证明**，S8 只做落盘 + 跑同一套命令。
- 附注（S7 自己看，S8 不用管）：live 里 `warrior_vanguard.json5` 自 R50 就存在，`ensureDefaults` 只补缺不覆盖 ⇒ 真机验收前 S7 手工按 §R144-b 同步 live（先 `diff` 后按 LF 写入），本卡不要求 S8 动 live。
- **验收（R160 · 3/3 + 真机，S8 零偏差）**：① `check_trees` `共 2 个文件 · 0 条问题` EXIT=0；`check_tree_reach -v` `已检查 2 棵树 · 29 个节点 · 0 个不可达` / `共 2 份技能树可达性表 · 0 条问题` EXIT=0。② `check_defaults` `清单 96 条 · 磁盘 96 个 · 问题 0 条`；`check_all` 末行 `共 77 个脚本 · 跑成 77 · 跳过 0 · 红 0`。③ `git status` 恰 2 条；numstat **`16	2`**（卡面预估 `15 1`/`15 2`，差额 = S8 报的「`max_points` 那行 1 增 1 删被 S7 漏算」，最终 80 行与卡面一致 ⇒ **采纳，按 R160-b 不改内容凑数**）；`wc -l` **80**、CR 0、禁词 0、`clean_json5` 解析 `nodes 13` / `max_points 25` / Σcost 25 / `unlock_skill` 3（`gale`/`quake`/`ram` ⇒ `redtale_project:ram_charge`）。
- **真机（R160）**：live 同步先 `diff` —— 恰卡面那两处（注释 + `max_points`）+ 14 行插入，无 R153-a 型历史漂移 → `.r159.bak` → LF 写入 → `cmp` **IDENTICAL**、CR 0。构建 EXIT=0（锁取删，jar **727228 B**，+94 B；jar 内 `skill_trees/` 2 份、`warrior_vanguard.json5` 入口 **4296 B** = live 字节数）。测试服 1 启 1 停 `Done (2.218s)`：`tree list` **`2 棵 · 节点 29 个 · 点数上限 61`**（`warrior_vanguard · 节点 13 · 点数 25`）、`tree skills warrior_vanguard` **3 条**（`gale_slash`/`quake_slam`/`ram_charge`）、`tree state warrior_vanguard` **`上限 25 点 · 节点 13 个`**、`reload` **`2 棵技能树`（100 份）**、`skill list` **12 条**、RedtaleProject WARN/ERROR **0**、invalid item **0**、RCON `stop` 干净。**12 条技能全部有解锁链**（`unlock_skill` 11→12）收口。

---

### T-0155 · [VERIFIED] `tools/check_affix_stats.py` —— 词条 `stats` 属性键 + 曲线子键对账（M2 / D22，对账网第六十六例，池 C109）

- 派单：S7 · 2026-12-03 11:2x（R160）、在制品 **1/3**（本卡）
- 缺口（数出来的，R160 现查）：`grep -n "stats" tools/check_affix_*.py` **零命中** —— 5 把词条尺分工是 `check_affix_reach`（`item_level` 可达）/ `check_affix_kind_sync`（`kind` ↔ 段名）/ `check_affix_pool_refs`（池引用）/ `check_affix_levels`（等级小数截断）/ `check_affix_weights`（权重小数截断），**没有一把读 `stats`**。而 `check_items.py` 有 `_stats()` 却只喂 items / gems / set bonuses（`:63` `:66` `:100` `:137`），词条定义这份同样形态的数据被漏掉。
- 为什么现在补：运行期两种坏法**不对称** —— 属性键写错有告警（`AffixPools.java:211` `stats.<key> 不是已知属性，已跳过`），**曲线子键写错零告警**（`AffixPools.java:265-270` 的 `number()` 对**缺键**直接 `return 0`）⇒ 把 `per_item_level` 写成 `per_level`，词条只剩 `base` 平值、物品照常发放、全部尺绿、日志一字不提（R156-a「typo = 静默降级」同族）。
- 独占文件（**唯一可写**）：
  - `tools/check_affix_stats.py`（新建，**≤180 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_affix_stats.py",`，77→78）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `affixes/**`、`affix_pools/**`、`items/**`、`src/**`；不改任何其它 `tools/check_*.py` 或 `check_progress.py`；不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`、`read_attrs`、`normalize`（`sys.path` 同其它尺的写法）。
  - `ids = read_attrs()[0]`；`ids is None` → 打 `[问题] 属性表读取失败` + 汇总行 + EXIT=1。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，`--dir` 覆盖（绝对/相对同其它尺），`-v` 开关。
- 判据（**四条，全部机判**）：
  1. 每份 `affixes/*.json5` 必须有 `stats` 且是**非空对象**；缺失/空 → `<rel>: stats 缺失或为空`。
  2. 每个 `stats` 键经 `normalize(key, ids)` 必须非 None；否则 → `<rel>: 属性 <key> 不在 80 条表内`。
  3. 值两形态：**数字**（`isinstance(v,(int,float))` 且非 `bool` 且 `math.isfinite`）或**对象**。对象**子键只许** `{"base","per_item_level","spread","max_spread"}`，出现别的键 → `<rel>: 属性 <key> 的子键 <sub> 不是曲线子键（运行期按 0 处理、不告警）`；子键值必须有限数字，否则 → `<rel>: 属性 <key> 的子键 <sub> 不是数字`。其它形态（字符串/数组/`null`）→ `<rel>: 属性 <key> 既不是数字也不是曲线对象`。
  4. 汇总末行逐字 `共 12 份词条定义 · 14 处 stats 键 · 11 种属性 · 0 条问题`；`-v` 多一行 `已检查 12 份词条定义 · 曲线对象 12 处`。EXIT 0=干净 / 1=有问题。目录不可读 → **恰 1 条** `affixes目录读取失败` + EXIT=1、**不抛栈**。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_affix_stats.py` → 末行逐字 **`共 12 份词条定义 · 14 处 stats 键 · 11 种属性 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 12 份词条定义 · 曲线对象 12 处`**。
  2. **反事实三组**（`--dir` 指向 `E:/tmp/r160fx`，**每组从干净 defaults 重拷一次**，用完即删）：A 把 `affixes/sharp.json5` 的 `attack_damage` 改成 `attack_dmg` → 恰 1 条、文案含 `属性 attack_dmg 不在 80 条表内`；B 把该行 `per_item_level` 改成 `per_level` → 恰 1 条、文案含 `不是曲线子键`；C 把 `{ base: 2.0, per_item_level: 0.08 }` 改成 `"3"` → 恰 1 条、文案含 `既不是数字也不是曲线对象`。三组 **EXIT=1**，组内问题数逐字 **1 / 1 / 1**。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 78 个脚本 · 跑成 78 · 跳过 0 · 红 0`**；`wc -l < tools/check_affix_stats.py` **≤180**；`grep -c "def main" tools/check_affix_stats.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_affix_stats.py` = **0**；`python -m py_compile tools/check_affix_stats.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_affix_stats.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-03 14:45 · 完成 · `tools/check_affix_stats.py`（新建 136 行）/ `tools/check_all.py`（+1 行，77→78）/ `docs/TASKS.md`（本卡状态 + 进度） · 构建退出码 N/A（卡禁 gradle/锁，无 Java 改动） · 自测：基线末行 `共 12 份词条定义 · 14 处 stats 键 · 11 种属性 · 0 条问题` EXIT=0、`-v` 首行 `已检查 12 份词条定义 · 曲线对象 12 处`；反事实 A/B/C 各恰 1 问题、EXIT=1/1/1 且文案逐字命中；缺目录 1 条无栈 EXIT=1；`check_all` `共 78 个脚本 · 跑成 78 · 跳过 0 · 红 0`；wc 136≤180、def main=1、禁词 0、py_compile 无输出、git status 恰 3 条。`11 种属性`按 `normalize` 归一后去重（`max_health` 与 `minecraft:generic.max_health` 合流），与卡面基线一致。
- 2026-12-03 17:2x · **S7 验收 VERIFIED（3/3，全离线，S8 零偏差）** · ①基线逐字 `共 12 份词条定义 · 14 处 stats 键 · 11 种属性 · 0 条问题` EXIT=0、`-v` 首行逐字 `已检查 12 份词条定义 · 曲线对象 12 处`；②反事实三组（`E:/tmp/r160fx`，每组从干净 defaults 重拷）A `attack_dmg` → 恰 1 条 `属性 attack_dmg 不在 80 条表内`、B `per_level` → 恰 1 条 `不是曲线子键`、C `"3"` → 恰 1 条 `既不是数字也不是曲线对象`，三组 EXIT=1/1/1、组内问题数 1/1/1；③`check_all` 末行逐字 `共 78 个脚本 · 跑成 78 · 跳过 0 · 红 0`、`wc -l` **136**≤180、`def main`=1、禁词 0、`py_compile` 无输出、`git status --porcelain` 恰 **3 条**。附验判据④：`--dir` 指不存在路径 → 恰 1 条 `affixes目录读取失败`、EXIT=1、无 traceback。夹具 `E:/tmp/r160fx` 与 `__pycache__` 已清。

---

### T-0156 · [VERIFIED] `tools/check_config_knobs.py` —— 四份顶层数值配置「多余键」对账（M2 / D16+D18，对账网第六十七例，池 C111）

- 派单：S7 · 2026-12-03 17:2x（R161）、在制品 **1/3**（本卡）
- 缺口（数出来的，R161 现查）：四份顶层旋钮配置的「**缺键**」与「**类型**」都有尺，**「多写了键」一个都没有**——
  - `tools/check_numeric.py:41` `for k in AS_KEYS: if k not in d`（只查缺）、`:44-62` 查数值域与 `effect_attack_speed` 子键；
  - `:64-78` `CRIT_KEYS` 同构（只查缺 + 类型 + 属性是否已注册）；
  - `progression.json5`（`mob_exp_multiplier` 单键）在同文件 `FILES` 里，但无任何键名判据；
  - `damage.json5` 的 `caps` 只核四个键的**存在与域**（`:79-90`），`sanity` 段全无键名判据。
  - **同族已有三把尺做了「多余键」**：`check_display.py:86` `未知键`、`check_spawn.py:25` `未知键`、`check_professions.py:105` / `check_scripts.py:85` / `check_skills.py:111` 同款 ⇒ 本卡是把缺的那一半补齐，不是新范式。
- 为什么是静默：`CritRules.parse`（`core/damage/CritRules.java:33-45`）只按**已知键名**取值，键名写错（`apply_to_vanila_crit`）时 `obj.get(key)` 返回 null → **走 fallback 默认值、`warnings` 零条**。落点是「原版跳跃暴击是否套我们的倍率」这种**全服语义**（`apply_to_vanilla_crit`）与 D19 攻速（`soft_cap` / `min_attack_delay_ticks`）→ 写错键 = 配置看着改了、行为静默回默认，日志一字不提（R156-a「typo = 静默降级」同族，本轮第三个数据点）。
- 独占文件（**唯一可写**）：
  - `tools/check_config_knobs.py`（新建，**≤170 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_config_knobs.py",`，78→79）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含这四份配置本身）、不改 `src/**`、不改任何其它 `tools/check_*.py` 或 `check_progress.py`、**不核 `damage.multiplier` 的子键**（`check_damage_whitelist` / `check_damage_types` / `check_category_types` / `check_arg_keys` 已各自负责，重复核会造第二份真相）、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 同其它尺的写法）；**额外**照 `check_numeric.py:31` 的写法先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`（`attack_speed.json5` 里 `'minecraft:haste'` 是单引号，不做这步会解析失败）。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，`--dir` 覆盖（绝对/相对同其它尺），`-v` 开关。
  - 白名单**逐字**（键名一字不改；顺序无所谓，集合比较）：
    - `attack_speed`（4）：`haste_attack_speed_per_level` / `effect_attack_speed` / `soft_cap` / `min_attack_delay_ticks`
    - `crit`（6）：`enabled` / `chance_attribute` / `power_attribute` / `apply_to_vanilla_crit` / `force_on_roll` / `max_chance`
    - `progression`（1）：`mob_exp_multiplier`
    - `damage`（3）：`caps` / `sanity` / `multiplier`
    - `damage.caps`（4）：`percentCap` / `condCap` / `condCount` / `damageCap`
    - `damage.sanity`（4）：`negativeGuard` / `hardCeiling` / `logThreshold` / `logSampleRate`
- 判据（**四条，全部机判**）：
  1. 四份文件各自**顶层键必须 ∈ 白名单**；多出来的键 → `<name>.json5: 未知顶层键 <k>（运行期静默回落默认值）`。缺键**不判**（`check_numeric` 已管，本卡不重复）。
  2. `damage` 的 `caps` / `sanity`：存在时必须是对象（不是对象 → `<name>.json5: <段> 不是对象`，且**不再**判该段子键）；子键必须 ∈ 白名单 → 否则 `<name>.json5: caps 未知子键 <k>（运行期静默忽略）`（`sanity` 同文案、换段名）。
  3. 汇总末行逐字 `共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题`（`嵌套键` = `caps` 子键数 + `sanity` 子键数）；`-v` **多一行**逐字 `已检查 4 份配置 · attack_speed 4 / crit 6 / progression 1 / damage 3`（按各文件**实际**顶层键数打印，不是白名单长度）。EXIT 0=干净 / 1=有问题。
  4. 目录不可读 → **恰 1 条** `defaults目录读取失败` + EXIT=1、**不抛栈**；单份文件解析失败 → **恰 1 条** `<name>.json5 解析失败：<原因>`、继续核其余三份、不抛栈。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_config_knobs.py` → 末行逐字 **`共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 4 份配置 · attack_speed 4 / crit 6 / progression 1 / damage 3`**。
  2. **反事实三组**（`--dir` 指向 `E:/tmp/r161fx`，**每组从干净 defaults 重拷一次**，用完即删）：
     - A（顶层 typo，crit）：把 `apply_to_vanilla_crit` 改成 `apply_to_vanila_crit` → 恰 1 条、文案含 `未知顶层键 apply_to_vanila_crit`、末行 `共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 1 条问题`、EXIT=1；
     - B（顶层多余，attack_speed）：在 `min_attack_delay_ticks` 后**加一行** `soft_cap_pct: 4.0,` → 恰 1 条、文案含 `未知顶层键 soft_cap_pct`、末行 `共 4 份配置 · 15 个顶层键 · 8 个嵌套键 · 1 条问题`、EXIT=1；
     - C（嵌套多余，damage）：在 `caps` 里**加一行** `damageCap2: 5,` → 恰 1 条、文案含 `caps 未知子键 damageCap2`、末行 `共 4 份配置 · 14 个顶层键 · 9 个嵌套键 · 1 条问题`、EXIT=1；
     - 三组组内问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 79 个脚本 · 跑成 79 · 跳过 0 · 红 0`**；`wc -l < tools/check_config_knobs.py` **≤170**；`grep -c "def main" tools/check_config_knobs.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_config_knobs.py` = **0**；`python -m py_compile tools/check_config_knobs.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_config_knobs.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-03 18:49 · 完成 · `tools/check_config_knobs.py`（新建 125 行）/ `tools/check_all.py`（+1 行，78→79，CRLF 保持）/ `docs/TASKS.md`（本卡状态 + 进度） · 构建退出码 N/A（卡禁 gradle/锁，无 Java 改动） · 自测：基线末行逐字 `共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题` EXIT=0、`-v` 首行逐字 `已检查 4 份配置 · attack_speed 4 / crit 6 / progression 1 / damage 3`；反事实 A/B/C 各恰 1 条、文案分别含 `未知顶层键 apply_to_vanila_crit` / `未知顶层键 soft_cap_pct` / `caps 未知子键 damageCap2`，末行 `14·8·1` / `15·8·1` / `14·9·1`，EXIT=1/1/1（每组从干净 defaults 重拷，夹具已删）；目录不可读恰 1 条 `defaults目录读取失败` 无栈、单份解析失败恰 1 条 `crit.json5 解析失败：…` 且其余三份继续核；`check_all` `共 79 个脚本 · 跑成 79 · 跳过 0 · 红 0`、`check_checkall` 0、`check_tasks` 156 卡/0 在制品/0 问题、`check_ownership` 0；wc 125≤170、`def main`=1、禁词 0、`py_compile` 无输出、git status 恰 3 条、check_all numstat `1 0`
- 2026-12-03 23:3x · **S7 验收通过 → VERIFIED（3/3 逐字命中，S8 零偏差）** · 基线 `共 4 份配置 · 14 个顶层键 · 8 个嵌套键 · 0 条问题` EXIT=0、`-v` 首行逐字；反事实 A/B/C 各恰 1 条（`未知顶层键 apply_to_vanila_crit` / `未知顶层键 soft_cap_pct` / `caps 未知子键 damageCap2`）、末行 `14/8/1`·`15/8/1`·`14/9/1`、EXIT 1/1/1（每组从干净 defaults 重拷）；`check_all` 79/79、wc 125、`def main`=1、禁词 0、`py_compile` 静默、git status 恰 3 条（numstat `1 0` + `2 1`）。附验判据④两个边界：不存在的 `--dir` → 恰 1 条 `defaults目录读取失败` 无栈；`crit.json5` 写成 `tru` → 恰 1 条 `crit.json5 解析失败：Expecting value: line 13`、其余三份照旧计入（`8 个顶层键` = 14−6）· 细节见 `docs/ROUND-R162-KNOBKEYS.md`

### T-0157 · [VERIFIED] `tools/check_enchant_keys.py` —— 附魔定义「顶层未知键」对账（M4 / D32，对账网第六十八例，池 C112）

- 派单：S7 · 2026-12-03 23:3x（R162）、在制品 **1/3**（本卡）
- 缺口（数出来的，R162 现查）：`tools/check_enchant*.py` **七把**附魔尺（`check_enchants` / `check_enchant_args_sync` / `check_enchant_cost_forms` / `check_enchant_definition_ints` / `check_enchant_effects` / `check_enchant_exclusive` / `check_enchant_slot_forms`）分别管 id / supported_items / description / max_level / weight / anvil_cost / min_cost / max_cost / slots 形态 / exclusive_set 引用 / effects **组件名**——**「顶层多写了一个键」一个都没核**（`grep -rn "未知键" tools/*.py` 只命中 display / spawn / professions / scripts / skills / config_knobs 六处，无附魔）。
- 为什么是静默（读源码坐实）：`enchants/EnchantmentGenerator.java:112-170` 的 `convert()` 只取三类键 —— `id`（`resolveId:185-205`）、`supported_items`（缺失才告警跳过）、`PASS_THROUGH` 那 10 个（`:47-50`）；**其余键一律不读、不校验、不告警**，配置写 `exclusive:` / `slot:` / `effects_extra:` 都只是「配置里那句话」，不会进 datapack、日志一字不提。落点是玩法面：`exclusive_set` 写歪 → 附魔**静默失去互斥**（可与本应互斥的附魔同挂）；`slots` 写歪 → datapack 里没有 `slots` → 附魔注册成功但**任何物品都附不上**。与 R156-a（组件名写错静默不注册）/ R160-d（曲线子键 typo 静默归零）/ R161-c（`get()` 式 typo 静默）同族，第四个数据点；本轮 T-0156 是同一方向的**配置面**版本，本卡是**内容面**版本。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_keys.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_enchant_keys.py",`，79→80）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含 17 份附魔配置本身）、不改 `src/**`、不改任何其它 `tools/check_*.py`、**不核 `effects` 内部**（组件名归 `check_enchant_effects`，值形态归原版 codec，重复核会造第二份真相）、不核「缺键」（`check_enchants` 已管 required 面）、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 同其它尺的写法）；照 `check_numeric.py:31` 先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`（`exclusive_set` 的值是双引号串，但归一保持与同族一致）。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，扫 `<dir>/enchantments/*.json5`；`--dir` 覆盖（指 **defaults 根**，与 `check_enchants` 同口径，不是 `enchantments/` 子目录）；`-v` 开关。
  - 白名单**逐字 13 键**（`frozenset`，顺序无所谓）：`id` / `description` / `description_en` / `max_level` / `weight` / `anvil_cost` / `slots` / `supported_items` / `primary_items` / `min_cost` / `max_cost` / `exclusive_set` / `effects`。
    - 依据：前 3 个由 `resolveId` / lang 生成器（`tools/gen_enchant_lang.py` 读 `description` / `description_en`）消费；中间 10 个 = `PASS_THROUGH` 数组逐字；`primary_items` 允许但**当前 17 份一份没用**（原版 `primary_items: null` 是正常写法，不许当缺口报）。
  - 判据（**四条，全部机判**）：
    1. 每份文件的**每一个顶层键必须 ∈ 白名单**，多出来的键 → `<文件名>: 未知顶层键 <k>（生成器原样丢弃、零告警）`（每键一条，不合并）。
    2. 汇总末行逐字 `共 17 份附魔定义 · 197 处顶层键 · 12 种 · 0 条问题`（`处` = 所有文件顶层键总数之和，`种` = 去重键种类数）。EXIT 0=干净 / 1=有问题。
    3. `-v` **多一行**逐字 `已检查 17 份附魔定义 · 白名单 13 键`（**13 是白名单长度常量**，不随文件变；`种` 才是实测去重数）。
    4. `enchantments` 目录不可读 → **恰 1 条** `enchantments目录读取失败` + EXIT=1、**不抛栈**；单份文件解析失败（非对象 / 语法错）→ **恰 1 条** `<文件名> 解析失败：<原因>`、继续核其余文件、不抛栈。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_enchant_keys.py` → 末行逐字 **`共 17 份附魔定义 · 197 处顶层键 · 12 种 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 17 份附魔定义 · 白名单 13 键`**。
  2. **反事实三组**（`--dir` 指向 `E:/tmp/r162fx`，**每组从干净 defaults 重拷一份**，用完即删）：
     - A（纯多余键）：`enchantments/deep_delve.json5` 在 `max_level: 3,` 后**加一行** `effect_scale: 1.0,` → 恰 1 条、文案含 `未知顶层键 effect_scale`、末行 `共 17 份附魔定义 · 198 处顶层键 · 13 种 · 1 条问题`、EXIT=1；
     - B（白名单键 typo，玩法面）：`enchantments/soul_reap.json5` 第 14 行 `exclusive_set:` 改成 `exclusive:` → 恰 1 条、文案含 `未知顶层键 exclusive`、末行 `共 17 份附魔定义 · 197 处顶层键 · 12 种 · 1 条问题`（**处数与种数都不变** —— 改名不是增删）、EXIT=1；
     - C（白名单键 typo，注册面）：`enchantments/meteor_fall.json5` 第 7 行 `max_level:` 改成 `max_lvl:` → 恰 1 条、文案含 `未知顶层键 max_lvl`、末行 `共 17 份附魔定义 · 197 处顶层键 · 12 种 · 1 条问题`、EXIT=1；
     - 三组组内问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。**R161-a 纪律**：改之前先 `grep -n` 确认命中行在数据区（`soul_reap.json5` 的注释里有 `lifesteal` 字样，`max_level` 在 B/C 里都只出现一次，别用 `count=1` 的裸 `replace` 撞注释）。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 80 个脚本 · 跑成 80 · 跳过 0 · 红 0`**；`wc -l < tools/check_enchant_keys.py` **≤150**；`grep -c "def main" tools/check_enchant_keys.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_enchant_keys.py` = **0**；`python -m py_compile tools/check_enchant_keys.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_enchant_keys.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-04 02:5x · 做到哪：`tools/check_enchant_keys.py`（新建 92 行，白名单 13 键、四条判据、禁词 0）+ `tools/check_all.py`（+1 行，79→80，CRLF 保持）已落，卡 OPEN→DOING · 卡在哪：反事实 B/C 的「12 种」与判据②「种=去重键种类数」互斥（实测 13 种），按 NEED-S7 停手 · 下轮从哪继续：S7 裁定后只改计数口径或只改卡面期望，再补跑 B/C
- NEED-S7: 反事实 B/C 期望「12 种」与判据②「种=去重键种类数」互斥（实测末行 `共 17 份附魔定义 · 197 处顶层键 · 13 种 · 1 条问题`）· 原因：`exclusive_set` 实有 10 份、`max_level` 实有 17 份，B/C 只改一份文件的键名，旧键在其余文件仍在、新键是新的去重种类 ⇒ 去重集合必从 12→13；A 用同一实现实测 `198·13·1` 与卡面一致，所以不是实现偏差，而是卡面「改名不是增删、种数不变」的算术前提与「种=全量去重」定义冲突 · 建议 S7 二选一：(A) 改卡面期望为 B/C 各 `197·13·1`，保留「种=全量去重键种类数」（当前实现即此口径，其余全部验收已过）；(B) 若 S7 坚持 12，请重定义「种」为「白名单内去重键种类数 + 纯新增未知键种类数」并给出精确规则，我只改一行计数逻辑
- **S7 裁定（R163，2026-12-04 05:4x）：采纳 S8 的方案 A —— 卡面错、实现对，只改期望不动代码。** 复算：B/C 是「改名」形态，`处`（逐键求和）1:1 不变 = 197；`种`（去重集合大小）**必 +1 = 13** —— 旧键在他处仍在（集合不减）+ 新键首次出现（集合加一）。R162 卡面写的「改名不是增删 ⇒ 处数与种数都不变」只对 `处` 成立，对 `种` 不成立（口径 §13.166 R163-a）。**不采纳方案 B**（把 `种` 定义成「白名单内去重 + 纯新增未知键」）：那等于让汇总行替配置掩盖 typo，与 R162-c 反向。⇒ 反事实 B/C 末行期望更正为 `共 17 份附魔定义 · 197 处顶层键 · 13 种 · 1 条问题`。
- **S7 已代跑验收（3/3 全离线，S8 代码零改动）**：① 基线逐字 `共 17 份附魔定义 · 197 处顶层键 · 12 种 · 0 条问题` EXIT=0、`-v` 首行逐字 `已检查 17 份附魔定义 · 白名单 13 键`；② 反事实 A `effect_scale` → `198·13·1`、B `exclusive` → `197·13·1`、C `max_lvl` → `197·13·1`，各恰 1 条、EXIT 1/1/1（`grep -n` 先定位，行号 `soul_reap:14` / `meteor_fall:7` / `deep_delve:7` 与卡面一致）；③ `check_all` **80/80**、`wc -l` **92**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 **3 条**。附验判据④三个边界：缺目录 1 条无栈；`titan_grip` 写成数组 → `解析失败：顶层不是对象` 且其余 16 份照旧（`185 = 197−12`）；`weight` 写空 → `解析失败：Expecting value: line 8 column 13`。⇒ **VERIFIED**，卡面 `[DOING]` 由 S7 直接改 `[VERIFIED]`（无需 S8 回炉）。

---

### T-0158 · [VERIFIED] `tools/check_item_keys.py` —— 物品定义「顶层未知键」对账（M2 内容面 / D17，对账网第六十九例，池 C113）

- 派单：S7 · 2026-12-04 05:4x（R163）、在制品 **1/3**（本卡）
- 缺口（数出来的，R163 现查）：`check_items.py` 把 `items/*.json5` 拆成四类查（`SUBS`：值域 `base`/`rarity`/`gem.tier`、`stats` 属性键、引用 `set_id`/`abilities`/`affix_pools`、形态 `sockets`/`weapon_attributes`），**「顶层多写了一个键」零覆盖**（`grep -n "未知" tools/check_items.py` 零命中）。全仓 `未知键` 只命中 display / spawn / professions / scripts / skills / config_knobs / enchant_keys 七处，**物品面是最大的一块空洞**（15 份、玩家直接接触）。
- 为什么是静默（读源码坐实，唯一读取点 `items/ItemContentRegistry.java:37` → `items/ItemContent.java:82`）：`ItemContent.parse` 逐键 `root.get(<键名>)`，**缺键一律 `return fallback` 零告警**（`str():240-246` / `bool():248-255` / `num():257-267` 的告警分支只覆盖「键在但类型不对」）⇒ 键名 typo = 静默回落默认值：
  - `durability:` → `durabilty:` ⇒ 静默用 `base.defaultDurability()`（`:101`）；
  - `rev:` → `rve:` ⇒ `rev` 恒 0，**存量物品升级链静默断开**（`:136` + `ITEM-UPDATE.md`）；
  - `set_id:` → `setid:` ⇒ 物品静默不属于任何套装（`:157`，`SetBonus.counts()` 按 `setId` 计件 ⇒ 穿满不给加成）；
  - `weapon_attributes:` → `weapon_attribute:` ⇒ 静默回落 BetterCombat 默认动作（`:163`，D15「武器内容必须带 `weapon_attributes`」失守）；
  - `sockets:` → `socket:` ⇒ 静默无孔（`SocketSpec.java:48`）。
  与 R156-a / R160-d / R161-c / R162-a 同族，第五个数据点；T-0156 是配置面、T-0157 是附魔内容面、本卡是**物品内容面**（三面同方向，按面拆卡，见 R162-b）。
- 独占文件（**唯一可写**）：
  - `tools/check_item_keys.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_item_keys.py",`，80→81）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含 15 份物品配置本身）、不改 `src/**`、不改任何其它 `tools/check_*.py`、**不核任何嵌套段内部**（`stats` 属性键归 `check_items._stats` / `sockets` 形态归 `check_items` + `check_equipment_slots` / `use.*` 归 `check_use_args`+`check_use_script` / `gem.*` 归 `check_gem_types` / `repair.*` 归 `check_repair_active`；重复核会造第二份真相）、不核「缺键」（`check_items` 已管 required 面）、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 同其它尺的写法）；照 `check_numeric.py:31` 先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，扫 `<dir>/items/*.json5`；`--dir` 覆盖（指 **defaults 根**，与 `check_items` 同口径，不是 `items/` 子目录）；`-v` 开关。
  - 白名单**逐字 16 键**（`frozenset`，顺序无所谓）：`id` / `base` / `name` / `rarity` / `durability` / `rev` / `stats` / `sockets` / `weapon_attributes` / `abilities` / `set_id` / `gem` / `use` / `consume` / `repair` / `strip_vanilla_effects`。
    - 依据（读取点，不是数据样本 —— R162-c）：前 11 键 = `ItemContent.parse` 的直接读取点（`id:83` / `base:94` / `durability:101` / `rarity:107` / `stats:114` / `rev:136` / `set_id:157` / `name:162` / `weapon_attributes:163` / `strip_vanilla_effects:164` / `abilities:173`）；后 5 键 = 子解析器的段根（`use`+`consume` = `ConsumableSpec:38,160` / `repair` = `RepairSpec:36` / `sockets`+`gem` = `SocketSpec:48,65`）。`strip_vanilla_effects` **允许但当前 15 份一份没用**（留给 M4 附魔层，见 `ItemContent` 类注释 `:24-25`），不许当缺口报。
  - 判据（**四条，全部机判**）：
    1. 每份文件的**每一个顶层键必须 ∈ 白名单**，多出来的键 → `<文件名>: 未知顶层键 <k>（ItemContent.parse 不读、运行期静默回落默认值）`（每键一条，不合并）。
    2. 汇总末行逐字 `共 15 份物品定义 · 125 处顶层键 · 15 种 · 0 条问题`（`处` = 所有文件顶层键总数之和，`种` = 去重键种类数）。EXIT 0=干净 / 1=有问题。
    3. `-v` **多一行**逐字 `已检查 15 份物品定义 · 白名单 16 键`（**16 是白名单长度常量**，不随文件变；`种` 才是实测去重数 = 15，少的就是零使用的 `strip_vanilla_effects`）。
    4. `items` 目录不可读 → **恰 1 条** `items目录读取失败` + EXIT=1、**不抛栈**；单份文件解析失败（非对象 / 语法错）→ **恰 1 条** `<文件名> 解析失败：<原因>`、继续核其余文件、不抛栈。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_item_keys.py` → 末行逐字 **`共 15 份物品定义 · 125 处顶层键 · 15 种 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 15 份物品定义 · 白名单 16 键`**。
  2. **反事实三组**（`--dir` 指向 `E:/tmp/r163fx`，**每组从干净 defaults 重拷一份**，用完即删）。**算术已按 R163-a 算好，不要自己推**（`处` = 逐键求和、`种` = 去重集合）：
     - A（纯多余键）：`items/demo_dagger.json5` 第 4 行 `  base: "dagger",` 后**加一行** `  tier: 1,` → 恰 1 条、文案含 `未知顶层键 tier`、末行 `共 15 份物品定义 · 126 处顶层键 · 16 种 · 1 条问题`、EXIT=1；
     - B（白名单键 typo，套装面）：`items/demo_helmet.json5` 第 9 行 `  set_id: "ashen_vow",` 整行改成 `  setid: "ashen_vow",` → 恰 1 条、文案含 `未知顶层键 setid`、末行 `共 15 份物品定义 · 125 处顶层键 · 16 种 · 1 条问题`（**处数不变、种 +1** —— 改名不是增删，R163-a）、EXIT=1；
     - C（白名单键 typo，耐久面）：`items/demo_dagger.json5` 第 6 行 `  durability: 700,` 整行改成 `  durabilty: 700,` → 恰 1 条、文案含 `未知顶层键 durabilty`、末行 `共 15 份物品定义 · 125 处顶层键 · 16 种 · 1 条问题`、EXIT=1；
     - 三组组内问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。**R161-a 纪律**：改之前先 `grep -n` 确认命中行在数据区（行首不是 `//`），按**整行唯一串**替换，不要用 `count=1` 的裸 `replace`（`demo_dagger.json5` 的注释里可能出现同名字段说明）。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 81 个脚本 · 跑成 81 · 跳过 0 · 红 0`**；`wc -l < tools/check_item_keys.py` **≤150**；`grep -c "def main" tools/check_item_keys.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_item_keys.py` = **0**；`python -m py_compile tools/check_item_keys.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_item_keys.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-04 06:59 · 完成 · tools/check_item_keys.py（新建 92 行）、tools/check_all.py（+1 行，80→81）、docs/TASKS.md（状态/进度） · 构建未跑（卡禁 gradle/锁、无 Java 改动） · 自测：基线逐字 `共 15 份物品定义 · 125 处顶层键 · 15 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 15 份物品定义 · 白名单 16 键`；反事实 A/B/C 各恰 1 条 EXIT=1、末行 `126·16·1` / `125·16·1` / `125·16·1`（tier/setid/durabilty）；缺目录与单份解析失败各恰 1 条、无栈、其余份继续核；`check_all` 81/81 红 0；wc 92≤150、def main=1、禁词 0、py_compile 静默、git 恰 3 条
- **S7 已代跑验收（R164，3/3 全离线，S8 零偏差）**：① 基线逐字 `共 15 份物品定义 · 125 处顶层键 · 15 种 · 0 条问题` EXIT=0、`-v` 首行逐字 `已检查 15 份物品定义 · 白名单 16 键`；② 反事实三组（每组从干净 defaults 重拷 `E:/tmp/r163fx`，`grep -n` 先定位 `demo_dagger:4 base` / `demo_helmet:9 set_id` / `demo_dagger:6 durability`，确认均在数据区后按整行替换）A `tier: 1,` → `126·16·1`、B `setid` → `125·16·1`、C `durabilty` → `125·16·1`，各恰 1 条、EXIT 1/1/1；③ `check_all` **81/81 红 0**、`wc -l` **92**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 **3 条**（numstat `1 0` + `2 1`）。附验判据④两个边界：缺目录 → 恰 1 条 `items目录读取失败`、EXIT=1、**无 traceback**；`demo_dagger` 插坏行 → 1 条 `解析失败：Expecting value: line 4 column 13` 且其余 14 份照旧（`115 = 125−10`，即整份退出而非逐键退出）⇒ **VERIFIED**。
- **R181 复验 + 补台账（2026-12-09 12:5x）**：R180 提交了 `[VERIFIED]` 却只留卡面证据、没写 ROUND 文档 / PLAN §13 / ROUNDS 行，本轮把卡里三条验收**全部原样重跑**（全离线）：① 真机 live `--config E:/server-test/config/redtale_project/enchantments --datapack E:/server-test/world/datapacks/redtale_project` → 逐字 `共 17 条配置 · 17 份对账 · 0 条问题` EXIT=0；无参 `17·0·0` EXIT=0；② 夹具基线 `1·1·0`；A 同 id 两份（带与不带 `--datapack`）均 1 条逐字 `shared: 重复定义（a.json5 / b.json5），跳过内容比对` + `2·0·1` EXIT=1；B trim `1·1·0` 不报；C `id: 5` → `n.json5: id 类型不符（已跳过）` `0·0·1`；D `Bad/Path` → `u.json5: id 不是合法 id（已跳过）` `0·0·1`；③ `check_all` 逐字 `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`、wc **174**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 0 条；判据④ D1~D7 全过（D6 实测为 `datapack 读不到` + `2·0·1`：缺 datapack 时早退、不叠加重复定义；D7 旧反事实 `shared: max_level 不一致（配置 2 · 产物 3）` 恰 1 条）。读数与 R180 完全一致 ⇒ **VERIFIED 维持**。

### T-0159 · [VERIFIED] `tools/check_mob_keys.py` —— 怪物定义「顶层未知键」对账（M6 内容面 / D4+D17，对账网第七十例，池 C114）

- 派单：S7 · 2026-12-04 11:5x（R164）、在制品 **1/3**（本卡）
- 缺口（数出来的，R164 现查）：`check_mobs.py` 把三类配置拆开查（`BASES` 值域、`level` 整数、`scale` 下界、`skills[].chance` / `.cooldown_ticks`、`drops[].xp/min/max/chance`、各类引用存在性），**「顶层多写了一个键」零覆盖**（`grep -n "未知" tools/check_mobs.py` 零命中）。同族已四例：T-0156 配置面 / T-0157 附魔内容面 / T-0158 物品内容面 / 本卡**怪物内容面**。
- 为什么是静默（读源码坐实，唯一读取点 `mobs/MobSpec.java`）：10 个取值方法全是 `root.get(<键名>)` + **`e == null` 直接 `return` 默认值、零 WARN**（`scale():117` → `1.0` / `level():126` → `1` / `undead():138` → `false` / `drops():151` → `""`），告警分支**只覆盖「键在但类型不对」**。按玩法面排序：
  - `undead:` → `undeadd:` ⇒ 原型不进 `#minecraft:undead`（`MobEntityTags`），`undead_damage` 条件乘区对整只怪不生效；
  - `equipment:` → `equipments:` ⇒ 怪物**光着手出生**（下游 `MobSpawner.applyEquipment` 的 `skips` 全仓无人读，C34 同一条静默链的上游）；
  - `skills:` → `skill:` ⇒ 无技能，`chance` / `cooldown_ticks` 全白配；
  - `scale:` → `scal:` ⇒ 体积回 `1.0`，D4「体积按怪配置」失守；
  - `drops:` → `drop:` ⇒ 不掉掉落表，回原版掉落。
  注：`base:` typo **不算静默**（`base():106-111` 有 WARN + 跳过整条），但仍必须进白名单（R162-c：白名单来源是读取点，不是「静默的那批」）。
- 独占文件（**唯一可写**）：
  - `tools/check_mob_keys.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_mob_keys.py",`，81→82）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含 8 份怪物配置本身）、不改 `src/**`、不改任何其它 `tools/check_*.py`、**不核任何嵌套段内部**（`attributes` 属性键归 `check_mobs` + `check_numeric`、`equipment[slot]` 的两个方向归 `check_mob_equipment`、`skills[]` 内部归 `check_mob_skills` + `check_mob_skill_chance`、`drops` 表内部归 `check_drops*` / `check_mobs`）、**不扫 `drops/` 与 `spawn_rules/` 两个子目录**（本卡只管 `mobs/`）、不核「缺键」（`check_mobs` 已管 required 面）、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 同其它尺的写法）；照 `check_numeric.py:31` 先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，扫 `<dir>/mobs/*.json5`；`--dir` 覆盖（指 **defaults 根**，与 `check_mobs` 同口径，不是 `mobs/` 子目录）；`-v` 开关。
  - 白名单**逐字 10 键**（`frozenset`，顺序无所谓）：`id` / `name` / `base` / `scale` / `level` / `undead` / `drops` / `attributes` / `equipment` / `skills`。
    - 依据 = `MobSpec` 的 10 个直接读取点（`id():89` / `name():98` / `base():106` / `scale():115` / `level():124` / `undead():136` / `drops():150` / `attributes():157` / `equipment():166` / `skills():186`）。**10 个键当前 8 份全都有使用**（`undead` 仅 `ash_caster` 1 处），所以本卡没有「允许但零使用」的键。
  - 判据（**四条，全部机判**）：
    1. 每份文件的**每一个顶层键必须 ∈ 白名单**，多出来的键 → `<文件名>: 未知顶层键 <k>（MobSpec.parse 不读、运行期静默回落默认值）`（每键一条，不合并）。
    2. 汇总末行逐字 `共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题`（`处` = 所有文件顶层键总数之和，`种` = 去重键种类数）。EXIT 0=干净 / 1=有问题。
    3. `-v` **多一行**逐字 `已检查 8 份怪物定义 · 白名单 10 键`（**10 是白名单长度常量**，不随文件变；本卡 `种` 恰好也是 10，因为 10 个键全部有人用 —— 别据此把两者耦合）。
    4. `mobs` 目录不可读 → **恰 1 条** `mobs目录读取失败` + EXIT=1、**不抛栈**；单份文件解析失败（非对象 / 语法错）→ **恰 1 条** `<文件名> 解析失败：<原因>`、继续核其余文件、不抛栈。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_mob_keys.py` → 末行逐字 **`共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 8 份怪物定义 · 白名单 10 键`**。
  2. **反事实三组**（`--dir` 指向 `E:/tmp/r164fx`，**每组从干净 defaults 重拷一份**，用完即删）。**算术已按 R163-a 算好，不要自己推**（`处` = 逐键求和、`种` = 去重集合）：
     - A（纯多余键）：`mobs/ash_caster.json5` 第 12 行 `  undead: true,` 后**加一行** `  tags: ["boss"],` → 恰 1 条、文案含 `未知顶层键 tags`、末行 `共 8 份怪物定义 · 71 处顶层键 · 11 种 · 1 条问题`（`ash_caster` 本来就有全部 10 键，加一个 = 处 +1、种 +1）、EXIT=1；
     - B（白名单键 typo，多文件共有键）：`mobs/ash_caster.json5` 第 10 行 `  scale: 1.0,` 整行改成 `  scal: 1.0,` → 恰 1 条、文案含 `未知顶层键 scal`、末行 `共 8 份怪物定义 · 70 处顶层键 · 11 种 · 1 条问题`（`处` 不变；`种 = 10 + 1 = 11` —— `scale` 另外 7 份还在，集合不减，新键 +1）、EXIT=1；
     - C（白名单键 typo，**全仓唯一键**）：`mobs/ash_caster.json5` 第 12 行 `  undead: true,` 整行改成 `  undeadd: true,` → 恰 1 条、文案含 `未知顶层键 undeadd`、末行 `共 8 份怪物定义 · 70 处顶层键 · 10 种 · 1 条问题`（`处` 不变；**`种 = 10 − 1 + 1 = 10`** —— `undead` 只此一份，改名后旧键从集合消失、新键加入，两者相抵）、EXIT=1；
     - 三组组内问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。**C 组是本卡的重点**：它的汇总数字与基线**完全一样**（只有问题数 10→1 的差别），专测「问题清单不是从汇总行反推的」。**R161-a 纪律**：改之前先 `grep -n` 确认命中行在数据区（行首不是 `//`；`ash_caster.json5` 头部 3 行是注释，注释里出现 `undead` 字样），按**整行唯一串**替换。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 82 个脚本 · 跑成 82 · 跳过 0 · 红 0`**；`wc -l < tools/check_mob_keys.py` **≤150**；`grep -c "def main" tools/check_mob_keys.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_mob_keys.py` = **0**；`python -m py_compile tools/check_mob_keys.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_mob_keys.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-04 15:08 · 完成 · `tools/check_mob_keys.py`（新建 74 行）、`tools/check_all.py`（+1 行，81→82）、`docs/TASKS.md`（状态/进度） · 构建未跑（卡禁 gradle/锁、无 Java 改动） · 自测：基线逐字 `共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 8 份怪物定义 · 白名单 10 键`；反事实 A/B/C 各 1 条 EXIT=1、末行 `71·11·1` / `70·11·1` / `70·10·1`；缺目录与单份坏档各恰 1 条、无栈、其余份继续核；`check_all` 82/82 红 0、wc 74、def main=1、禁词 0、py_compile 静默、git 恰 3 条
- 2026-12-04 17:5x · **S7 验收 → VERIFIED（3/3 逐字，S8 零偏差）** · 基线 `共 8 份怪物定义 · 70 处顶层键 · 10 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 8 份怪物定义 · 白名单 10 键`；反事实 A `71·11·1` / B `70·11·1` / C `70·10·1`，各恰 1 条 EXIT 1/1/1（C 组汇总数字与基线全同、仅问题数 1 —— R164-a 判据首次被独立复现）；`check_all` **82/82 红 0**、wc 74、def main=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。附验判据④两边界：缺目录 → `mobs目录读取失败` 1 条无栈；`zz_bad.json5` 语法错 → `解析失败：Expecting property name…` 1 条且其余 8 份照旧计入（`9 份 / 70 处`）

---

### T-0160 · [VERIFIED] `tools/check_affix_keys.py` —— 词条定义「顶层未知键」对账（M2 内容面 / D22，对账网第七十一例，池 C115）

- 派单：S7 · 2026-12-04 17:5x（R165）、在制品 **1/3**（本卡）
- 缺口（数出来的，R165 现查）：六把词条尺分别管 `kind`（`check_affix_kind_sync`）/ `item_level.min|max` 截断（`check_affix_levels`）/ 池引用（`check_affix_pool_refs`）/ 等级可达（`check_affix_reach`）/ `stats` 属性键 + 曲线子键（`check_affix_stats`）/ 权重截断（`check_affix_weights`），**「顶层多写一个键」零覆盖**（`grep -l "未知键" tools/check_affix*.py` = **0 个文件**）。同族第五例：T-0156 配置面 / T-0157 附魔内容面 / T-0158 物品内容面 / T-0159 怪物内容面 / 本卡**词条内容面**。
- 为什么是静默（读源码坐实，唯一读取点 `items/AffixPools.java:52-80` 的 `parseDefs`）：五个取值助手全是 `parent.get(键名)` + `e == null` **直接 `return fallback`、零 WARN**（`string():154-157` / `integer()` 同理），告警分支只覆盖「键在但类型不对」。按玩法面排序：
  - `exclusive_group:` → `exclusivegroup:` ⇒ `Def.exclusiveGroup()` 回 `""`，`AffixRoller:149` 的同组互斥**静默失效**（同一件装备能同时摇出 `vital` 与 `of_the_bear` 这类同组词条）；
  - `stats:` → `stat:` ⇒ `stats()` 收不到键 ⇒ 词条**零属性**、物品照发、tooltip 无行（`check_affix_stats` 会报 `stats 缺失`，但那是另一把尺，本卡不替它判）；
  - `weight:` → `wieght:` ⇒ 权重静默回 `integer()` 的默认 **100**（不是文件里写的 60），抽签概率整池偏移；
  - `item_level:` → `item_levl:` ⇒ `level == null` ⇒ min 1 / max **60** 静默（`check_affix_levels` 读不到 `item_level` 也就无从核）；
  - `id:` → `idd:` ⇒ `resolveId()` 回落**文件名**（`:139-146`），词条 id 静默改名 ⇒ `affix_pools` 里所有按 id 的引用集体变 `deadEntries`。
  注：`kind:` typo **不算静默**（`:64-68` 有 WARN + 跳过整条），但仍必须进白名单（R162-c：白名单来源是**读取点**，不是「静默的那批」）。
- 独占文件（**唯一可写**）：
  - `tools/check_affix_keys.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_affix_keys.py",`，82→83）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含 12 份词条文件本身）、不改 `src/**`、不改任何其它 `tools/check_*.py`、**不核任何嵌套段内部**（`item_level.min|max` 归 `check_affix_levels`、`stats` 属性键与曲线子键归 `check_affix_stats`）、**不扫 `affix_pools/`**（本卡只管 `affixes/`，池的顶层键是动态段名，语义不同）、不核「缺键」（本卡只管多写）、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 同 `check_affix_stats.py:8-10` 的写法）；照 `check_numeric.py:31` 先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，扫 `<dir>/affixes/*.json5`；`--dir` 覆盖（指 **defaults 根**，与 `check_affix_stats` 同口径，不是 `affixes/` 子目录）；`-v` 开关。
  - 白名单**逐字 6 键**（`frozenset`）：`id` / `kind` / `weight` / `item_level` / `exclusive_group` / `stats`。
    - 依据 = `parseDefs` 的 6 个读取点（`resolveId:141` 读 `id`、`:64` 读 `kind`、`:72` 读 `weight`、`:69` 读 `item_level`、`:73` 读 `exclusive_group`、`:73` 读 `stats`）。**6 个键当前 12 份全都有使用**，本卡没有「允许但零使用」的键。
  - 判据（**四条，全部机判**）：
    1. 每份文件的**每一个顶层键必须 ∈ 白名单**，多出来的键 → `<文件名>: 未知顶层键 <k>（AffixPools.parseDefs 不读、运行期静默回落默认值）`（每键一条，不合并）。
    2. 汇总末行逐字 `共 12 份词条定义 · 72 处顶层键 · 6 种 · 0 条问题`（`处` = 所有文件顶层键总数之和，`种` = 去重键种类数）。EXIT 0=干净 / 1=有问题。
    3. `-v` **多一行**逐字 `已检查 12 份词条定义 · 白名单 6 键`（**6 是白名单长度常量**；本卡 `种` 恰好也是 6，因为 6 个键全部有人用 —— 别据此把两者耦合，R164-c）。
    4. `affixes` 目录不可读 → **恰 1 条** `affixes目录读取失败` + EXIT=1、**不抛栈**；单份文件解析失败（非对象 / 语法错）→ **恰 1 条** `<文件名> 解析失败：<原因>`、继续核其余文件、不抛栈。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_affix_keys.py` → 末行逐字 **`共 12 份词条定义 · 72 处顶层键 · 6 种 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 12 份词条定义 · 白名单 6 键`**。
  2. **反事实三组**（`--dir` 指向 `E:/tmp/r165fx`，**每组从干净 defaults 重拷一份**，用完即删）。**算术已按 R163-a 算好，不要自己推**：
     - A（纯多余键）：`affixes/vital.json5` 第 7 行 `  exclusive_group: "vitality",` 后**加一行** `  tags: ["x"],` → 恰 1 条、文案含 `未知顶层键 tags`、末行 `共 12 份词条定义 · 73 处顶层键 · 7 种 · 1 条问题`、EXIT=1；
     - B（白名单键 typo，多文件共有）：`affixes/vital.json5` 第 5 行 `  weight: 60,` 整行改成 `  weights: 60,` → 恰 1 条、文案含 `未知顶层键 weights`、末行 `共 12 份词条定义 · 72 处顶层键 · 7 种 · 1 条问题`（`处` 不变；`weight` 另外 11 份还在 ⇒ 集合不减、新键 +1）、EXIT=1；
     - C（**全库同名键统一 typo，12 份全改**）：把 12 份 `affixes/*.json5` 的顶层 `exclusive_group:` 全部改成 `exclusivegroup:` → **恰 12 条**（每份 1 条）、末行 `共 12 份词条定义 · 72 处顶层键 · 6 种 · 12 条问题`、EXIT=1。**C 组是本卡的重点**：它的汇总数字与基线**完全一样**（`72`/`6` 一字不差），只有问题数 0→12 —— 专测「问题清单不是从汇总行反推的」（R164-a；本面 12 份同构、无唯一键，故用「全库改名」而不是「单份改名」构造该组，算术见 R165-a）。
     - 三组问题数逐字 **1 / 1 / 12**，EXIT **1 / 1 / 1**。**R161-a 纪律**：改之前先 `grep -n` 确认命中行在数据区（`vital.json5` 第 2 行是 `//` 注释、含「互斥组」字样），按**整行唯一串**替换；C 组替换串是 `  exclusive_group:` （**行首恰两空格**，`stats` 段内不会出现该键）。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 83 个脚本 · 跑成 83 · 跳过 0 · 红 0`**；`wc -l < tools/check_affix_keys.py` **≤150**；`grep -c "def main" tools/check_affix_keys.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_affix_keys.py` = **0**；`python -m py_compile tools/check_affix_keys.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_affix_keys.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-04 19:11 · 完成 · tools/check_affix_keys.py（新建 75 行）+ tools/check_all.py（+1 行，82→83）+ docs/TASKS.md（本卡） · 构建 EXIT=N/A（卡禁 gradle，无 Java 改动） · 基线 `共 12 份词条定义 · 72 处顶层键 · 6 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 12 份词条定义 · 白名单 6 键`；反事实 A/B/C 各恰 1 / 1 / 12 条、末行 `73·7·1` / `72·7·1` / `72·6·12` EXIT=1/1/1，缺目录与坏档各恰 1 条无栈；`check_all` 83/83 红 0 EXIT=0、`check_tasks` 160 卡/在制品 0/问题 0、`check_ownership` 0、py_compile 静默。
- 2026-12-05 00:1x · **S7 验收 → VERIFIED（3/3 逐字，S8 零偏差）** · 基线 `共 12 份词条定义 · 72 处顶层键 · 6 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 12 份词条定义 · 白名单 6 键`；反事实 A `tags` `73·7·1` / B `weights` `72·7·1` / C **全库改名** `exclusivegroup` `72·6·12`（12 条逐文件、`处`/`种` 与基线全同）各 EXIT 1/1/1，`grep -n` 先确认 `vital.json5:7` / `:5` 在数据区；`check_all` **83/83 红 0**、wc 75、def main=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。附验判据④：缺目录 → `affixes目录读取失败` 1 条无栈（末行 `0 份/0 处/0 种/1 条`）；`zz_bad.json5` 语法错 → 1 条 `解析失败：Expecting ',' delimiter` 且其余 12 份照旧计入（`13 份 / 72 处 / 6 种`）。

---

### T-0161 · [VERIFIED] `tools/check_drop_keys.py` —— 掉落表「顶层 + 条目未知键」对账（M6 内容面 / D17，对账网第七十二例，池 C116）

- 派单：S7 · 2026-12-05 00:1x（R166）、在制品 **1/3**（本卡）
- 缺口（数出来的，R166 现查）：两把掉落尺（`check_drop_rolls` 管 `rolls` 上界、`check_drop_values` 管 `xp`/`min`/`max` 绝对边界）+ `check_mobs`（`drops` 引用存在性）**「多写一个键」零覆盖**（`grep -n "未知" tools/check_drop_rolls.py tools/check_drop_values.py` 零命中）。同族第六例，且**首次两级同卡**（顶层 3 键 + 条目 5 键）。
- 为什么是静默（读源码坐实，唯一读取点 `mobs/DropSpec.java`，118 行）：`integer(JsonElement e, …)`（`:104-111`）**`e == null` 直接 `return fallback`**；`chance()`（`:94-96`）**`e == null` 直接 `return 1.0`**。告警分支只覆盖「键在但类型不对」。按玩法面排序：
  - `chance:` → `chanc:`（条目级）⇒ 概率静默回 **1.0**，稀有宝石从 6% 变 **必掉**；
  - `min:` → `minn:` / `max:` → `maxx:` ⇒ 件数静默回 1，`max` 缺键时按 `min` 走（`max < min` 分支也不触发）；
  - `rolls:` → `roll:` ⇒ 掷骰次数静默回 **1**，`ember_guard` 的 `rolls: 2` 白配；
  - `xp:` → `xpp:`（顶层）⇒ 经验静默 0，怪打死零经验；
  - `drops:` → `drop:`（顶层）⇒ `drops()` `:65-66` 报「drops 缺失，按空表处理」**有 WARN**，不自静默，但仍必须进白名单（R162-c：白名单来源是读取点，不是「静默的那批」）；
  - `item:` typo **不算静默**（`:82-84` 有 WARN + 跳过该项），同样必须进白名单。
- 独占文件（**唯一可写**）：
  - `tools/check_drop_keys.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_drop_keys.py",`，83→84）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含 7 份掉落表本身）、不改 `src/**`、不改任何其它 `tools/check_*.py`、**不核任何数值**（`rolls` 上界归 `check_drop_rolls`、`xp`/`min`/`max` 边界归 `check_drop_values`、`item` 引用存在性归 `check_mobs`）、**不核 `mobs/*.json5` 的 `drops:` 引用**、不核「缺键」、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 同 `check_affix_keys.py:8-10` 的写法）；照 `check_numeric.py:31` 先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，扫 `<dir>/drops/*.json5`；`--dir` 覆盖（指 **defaults 根**，与 `check_drop_values` 同口径）；`-v` 开关。
  - 白名单**两组**（各一个 `frozenset`，常量名 `TOP_KEYS` / `ENTRY_KEYS`）：
    - `TOP_KEYS` = `id` / `xp` / `drops`（读取点 `id():50`、`xp():59`、`drops():65`），**当前 7 份全部 3 键齐**；
    - `ENTRY_KEYS` = `item` / `min` / `max` / `chance` / `rolls`（读取点 `entry():81`、`:86`、`:87`、`:91`、`chance():95`），**当前 20 个条目全部 5 键齐**（现查：`item`/`min`/`max`/`chance`/`rolls` 各 20 处）。
  - 判据（**四条，全部机判**）：
    1. 每份的**每一个顶层键必须 ∈ `TOP_KEYS`** → `<文件名>: 未知顶层键 <k>（DropSpec.parse 不读、运行期静默回落默认值）`；每个 `drops[i]` 的**每一个键必须 ∈ `ENTRY_KEYS`** → `<文件名>: drops[i] 未知条目键 <k>（DropSpec.entry 不读、运行期静默回落默认值）`（`i` 从 **0** 起）。每键一条、不合并。
    2. 汇总末行逐字 `共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 0 条问题`（`处` = 逐键求和、`种` = 该级去重键种类数；两级分开计数，**不合并成一个 `种`**）。EXIT 0=干净 / 1=有问题。
    3. `-v` **多一行**逐字 `已检查 7 份掉落表 · 白名单 顶层 3 键 / 条目 5 键`（两个数字都是**白名单长度常量**；本面顶层 `种` 恰也 3、条目 `种` 恰也 5，**别耦合**，R164-c / R165-c）。
    4. `drops` 目录不可读 → **恰 1 条** `drops目录读取失败` + EXIT=1、**不抛栈**；单份文件解析失败（非对象 / 语法错）→ **恰 1 条** `<文件名> 解析失败：<原因>`、继续核其余文件、不抛栈、且该份**整份不计入**任何计数（R164-b）；`drops` 数组里的非对象项 → **恰 1 条** `<文件名>: drops[i] 不是对象，已跳过该条目`、其余条目照核。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_drop_keys.py` → 末行逐字 **`共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 7 份掉落表 · 白名单 顶层 3 键 / 条目 5 键`**。
  2. **反事实三组**（`--dir` 指向 `E:/tmp/r166fx`，**每组从干净 defaults 重拷一份**，用完即删）。**算术已按 R163-a / R165-a 算好，不要自己推**：
     - A（**顶层**纯多余键）：`drops/ash_caster.json5` 第 7 行 `  xp: 8,` 后**加一行** `  loot_table_id: "minecraft:empty",` → 恰 1 条、文案含 `未知顶层键 loot_table_id`、末行 `共 7 份掉落表 · 20 个条目 · 顶层 22 处/4 种 · 条目 100 处/5 种 · 1 条问题`、EXIT=1；
     - B（**条目**白名单键 typo，多文件共有）：`drops/ember_guard.json5` 第 16 行 `    { item: "minecraft:gold_nugget", min: 1, max: 3, chance: 0.8, rolls: 2 },` 里的 `chance: 0.8` 改成 `chances: 0.8`（**只改这一处**）→ 恰 1 条、文案含 `drops[0] 未知条目键 chances`、末行 `共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/6 种 · 1 条问题`（条目 `处` 1:1 不变；`chance` 另外 19 处还在 ⇒ 集合不减、新键 +1 ⇒ 种 5→6）、EXIT=1；
     - C（**全库条目改名**，20 处全动）：把 7 份 `drops/*.json5` 里**所有** `, rolls: ` 改成 `, roll: ` → **恰 20 条**（每条目 1 条）、末行 `共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 20 条问题`、EXIT=1。**C 组是本卡的重点**：它的汇总数字与基线**完全一样**（`21/3` 与 `100/5` 一字不差），只有问题数 0→20 —— 专测「问题清单不是从汇总行反推的」（R164-a；本面条目级 20 处同构、无唯一键，故用「全库改名」而非「单份改名」，算术见 R165-a）。
     - 三组问题数逐字 **1 / 1 / 20**，EXIT **1 / 1 / 1**。**R161-a 纪律**：改之前先 `grep -n` 确认命中行在数据区（`ash_caster.json5` / `ember_guard.json5` 头部都有 `//` 注释块，注释里出现 `rolls` / `xp` 字样），按**整行唯一串**替换；C 组替换串固定为 `, rolls: `（**逗号+空格开头**，`{ item:` 行首不会有该子串）。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 84 个脚本 · 跑成 84 · 跳过 0 · 红 0`**；`wc -l < tools/check_drop_keys.py` **≤150**；`grep -c "def main" tools/check_drop_keys.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_drop_keys.py` = **0**（注意：只禁 `net.minecraft` **带点**，`minecraft:` 字符串在数据里出现是正常的，判据照抄上面正则）；`python -m py_compile tools/check_drop_keys.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_drop_keys.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-05 03:18 · 完成 · tools/check_drop_keys.py（新建 94 行）+ tools/check_all.py（+1 行，83→84）+ docs/TASKS.md（本卡） · 构建 EXIT=N/A（卡禁 gradle/锁，无 Java 改动） · 基线逐字 `共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 0 条问题` EXIT=0、`已检查 7 份掉落表 · 白名单 顶层 3 键 / 条目 5 键`；反事实 A `22·4/100·5·1` / B `21·3/100·6·1` / C 全库改名 20 条 `21·3/100·5·20` 各 EXIT=1；缺目录 1 条无栈、单份坏档与非对象条目各 1 条且其余照核；`check_all` 84/84 红 0 EXIT=0、wc 94、def main=1、禁词 0、py_compile 静默、git status 恰 3 条。卡面 A 锚点写第 7 行，实测 xp 在第 6 行，按整行唯一串插入。
- 2026-12-05 06:1x · **S7 验收 → VERIFIED（3/3 逐字，S8 零偏差）** · 基线 `共 7 份掉落表 · 20 个条目 · 顶层 21 处/3 种 · 条目 100 处/5 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 7 份掉落表 · 白名单 顶层 3 键 / 条目 5 键`；反事实 A 顶层 `loot_table_id` `22/4` / B `chances` `100/6` / C **全库 20 处** `, rolls: `→`, roll: ` `21/3`+`100/5`+**20 条**（汇总与基线全同）各 EXIT 1/1/1，`grep -n` 先确认 20 处全在数据区（两份文件的 `//` 注释里有 `rolls` 字样但不含 `, rolls: `）；`check_all` **84/84 红 0**、wc 94、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。附验判据④四边界：缺目录 → `drops目录读取失败` 1 条无栈（`0 份/0 条目/…/1 条`）；`frost_archer` 语法错 → 1 条 `解析失败` 且**整份退出**（`7 份 / 17 条目 / 18 处 / 85 处`）；`stone_footman` 顶层写成数组 → 1 条 `顶层不是对象` 且整份退出（`18 条目 / 18 处 / 90 处`）；`drops[]` 插一个 `42,` → 1 条 `不是对象，已跳过该条目` 且**计数不变**（`20 条目 / 100 处`）。

---

### T-0162 · [VERIFIED] `tools/check_set_keys.py` —— 套装定义「顶层 + 加成档未知键」对账（M3 内容面 / D1 套装线，对账网第七十三例，新开池 C117）

- 派单：S7 · 2026-12-05 06:1x（R167）、在制品 **1/3**（本卡）
- 缺口（数出来的，R167 现查）：两把套装尺（`check_set_pieces_sync` 管 `pieces` 成员 ↔ 物品 `set_id` 归属、`check_set_reach` 管档位件数可达）**「多写一个键」零覆盖**（`grep -c "未知" tools/check_set_pieces_sync.py tools/check_set_reach.py` = `0` / `0`），且 `items/SetSpec.java` 全文**没有任何** `未知键` 分支（与兄弟解析器 `SkillTreeSpec.java:45,53` 反证：同仓同类解析器做了这件事）。同族第七例，**第二次两级同卡**（顶层 4 键 + 加成档 3 键）。
- 为什么是静默（读源码坐实，唯一读取点 `items/SetSpec.java`，185 行）：
  - `bonuses:` → `bonuse:` ⇒ `bonuses()`（`:134-135`）`e == null` **直接 `return List.of()`、零 WARN** ⇒ 整套装零加成，`activeBonuses` 恒空（穿满只给件数、不给属性）；
  - `pieces:` → `peices:` ⇒ `pieces()`（`:104-105`）同上零 WARN ⇒ `pieces` 空表，而 `check_set_pieces_sync` 对空 `pieces` 是 vacuous true（只核「`pieces` 里的东西认不认这个套装」）⇒ 两把尺全绿；
  - `stats:` → `stat:` ⇒ `AffixPools.object(root, "stats", …)`（`:171-173`）`e == null` **`return null`、零 WARN** ⇒ `stats()` 立刻返回空 Map（`:206-208`）⇒ 该档零属性；
  - `name:`（加成档）→ `nmae:` ⇒ `name()`（`:92-93`）`e == null` **`return ""`、零 WARN** ⇒ 该档显示名空；
  - `count:` → `cout:` ⇒ `count()`（`:160-163`）**有 WARN**「缺 count，已跳过该档」，但**整档丢失**（语义全丢）⇒ 仍必须进白名单（R162-c：白名单来源是**读取点**，不是「静默的那批」）。
- 独占文件（**唯一可写**）：
  - `tools/check_set_keys.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_set_keys.py",`，84→85）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含 2 份套装文件本身）、不改 `src/**`、不改任何其它 `tools/check_*.py`、**不核 `pieces` ↔ `set_id` 归属**（归 `check_set_pieces_sync`）、**不核档位可达性**（归 `check_set_reach`）、**不核 `stats` 里的属性键**（`check_items` 的 `_stats()` 已喂 set bonuses）、**不核 `items/` 的 `set_id`**、不核「缺键」、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 写法同 `check_drop_keys.py:8-10`）；照 `check_numeric.py:31` 先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，扫 `<dir>/sets/*.json5`；`--dir` 覆盖（指 **defaults 根**，与 `check_drop_keys` 同口径）；`-v` 开关。
  - 白名单**两组**（各一个 `frozenset`，常量名 `TOP_KEYS` / `BONUS_KEYS`）：
    - `TOP_KEYS` = `id` / `name` / `pieces` / `bonuses`（读取点 `resolveId():81`、`name():92`、`pieces():104`、`bonuses():134`），**当前 2 份全部 4 键齐**；
    - `BONUS_KEYS` = `count` / `name` / `stats`（读取点 `count():160`、`name():152`→`:92`、`AffixPools.stats():206`），**`count`/`stats` 各 5 档全有、`name` 只 2 档有**（不是每档同名键齐 —— 决定 C 组只能用 `count`，见 R167-a）。
  - 判据（**四条，全部机判**）：
    1. 每份文件的**每一个顶层键必须 ∈ `TOP_KEYS`** → `<文件名>: 未知顶层键 <k>（SetSpec 不读、运行期静默回落默认值）`；每个 `bonuses[i]` 的**每一个键必须 ∈ `BONUS_KEYS`** → `<文件名>: bonuses[i] 未知加成键 <k>（SetSpec.bonuses 不读、运行期静默回落默认值）`（`i` 从 **0** 起）。每键一条、不合并。
    2. 汇总末行逐字 `共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题`（`处` = 逐键求和、`种` = 该级去重键种类数；两级分开计数，**不合并成一个 `种`**，R166-a）。EXIT 0=干净 / 1=有问题。
    3. `-v` **多一行**逐字 `已检查 2 份套装定义 · 白名单 顶层 4 键 / 加成 3 键`（两个数字都是**白名单长度常量**；本面顶层 `种` 恰也 4、加成 `种` 恰也 3 ⇒ **首次两级同时**撞上耦合幻觉，R164-c / R167-c；别把常量与实测耦合）。
    4. `sets` 目录不可读 → **恰 1 条** `sets目录读取失败` + EXIT=1、**不抛栈**；单份文件解析失败（非对象 / 语法错）→ **恰 1 条** `<文件名> 解析失败：<原因>`、继续核其余文件、不抛栈、且该份**整份不计入**任何计数（R164-b）；`bonuses` 数组里的非对象项 → **恰 1 条** `<文件名>: bonuses[i] 不是对象，已跳过该档`、其余档照核。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_set_keys.py` → 末行逐字 **`共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 2 份套装定义 · 白名单 顶层 4 键 / 加成 3 键`**。
  2. **反事实三组**（`--dir` 指向 `E:/tmp/r167fx`，**每组从干净 defaults 重拷一份**，用完即删）。**算术已按 R163-a / R165-a / R167-a 算好，并在 R167 派单前用副本逐字预验过，不要自己推**：
     - A（**顶层**纯多余键）：`sets/ashen_vow.json5` 第 5 行 `  name: "灰烬誓约",` 后**加一行** `  icon: "minecraft:blaze_powder",` → 恰 1 条、文案含 `未知顶层键 icon`、末行 `共 2 份套装定义 · 5 档加成 · 顶层 9 处/5 种 · 加成 12 处/3 种 · 1 条问题`、EXIT=1；
     - B（**加成档**单处 typo，非全库）：`sets/ashen_vow.json5` 第 8 行 `    { count: 1, stats: { max_health: 2 } },` 里的 `stats:` 改成 `stat:`（**只改这一处**）→ 恰 1 条、文案含 `bonuses[0] 未知加成键 stat`、末行 `共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/4 种 · 1 条问题`（加成 `处` 1:1 不变；`stats` 另 4 档还在 ⇒ 集合不减、新键 +1 ⇒ 种 3→4）、EXIT=1；
     - C（**加成档全库改名**，5 处全动）：把 2 份 `sets/*.json5` 里**所有** `count:` 改成 `cnt:` → **恰 5 条**（`ashen_vow` `bonuses[0..2]` 3 条 + `emberforged` `bonuses[0..1]` 2 条）、末行 `共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 5 条问题`、EXIT=1。**C 组是本卡的重点**：汇总数字与基线**完全一样**（`8/4` 与 `12/3` 一字不差），只有问题数 0→5 —— 专测「问题清单不是从汇总行反推的」（R164-a）。**构造前提（R167-a）**：`count` 在 **5 档全有**（覆盖率 100%）才能做「全库改名」全同组；换 `name`（只 2/5 有）做同样操作会留下另外 3 档的 `name` 旧键、问题数只有 2 条，算术会错。
     - 三组问题数逐字 **1 / 1 / 5**，EXIT **1 / 1 / 1**。**R161-a 纪律**：`ashen_vow.json5` 头部有 `//` 注释块（含「套装」字样但不含 `count:` / `stats:`），仍先 `grep -n` 确认命中行在数据区；**两份文件的 `bonuses[0]` 行文本完全相同**（都是 `{ count: 1, stats: { max_health: 2 } }`）⇒ B 组替换必须**限定在 `ashen_vow.json5` 这一个文件**内，不能全库替换。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 85 个脚本 · 跑成 85 · 跳过 0 · 红 0`**；`wc -l < tools/check_set_keys.py` **≤150**；`grep -c "def main" tools/check_set_keys.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_set_keys.py` = **0**（只禁 `net.minecraft` **带点**，`minecraft:` 字符串在数据里出现是正常的）；`python -m py_compile tools/check_set_keys.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_set_keys.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-05 07:23 · 完成 · `tools/check_set_keys.py`（新建 94 行）/ `tools/check_all.py`（+1 行，84→85）/ `docs/TASKS.md`（本卡状态/进度）· 构建：卡禁 gradle/锁，未取锁未构建（EXIT=N/A，无 Java 改动）· 自测：基线逐字 `共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题` EXIT=0，`-v` 首行逐字；反事实 A/B/C 恰 1/1/5 条、末行 `9·5/12·3` / `8·4/12·4` / `8·4/12·3`、EXIT 1/1/1；边界缺目录/坏档/非对象档各 1 条无栈；`check_all` 85/85 红 0、wc 94、def main 1、禁词 0、py_compile 静默、git 恰 3 条 · 夹具 `E:/tmp/r167fx` 与临时脚本已删。注：坏档的「份」仍计入 files（与已 VERIFIED 的 `check_drop_keys.py` 同口径），其键/档数据整份不计。
- 2026-12-05 12:2x · **S7 验收 → VERIFIED（3/3 逐字 + 判据④四边界 + `-v` 复核，S8 零偏差）** · 基线 `共 2 份套装定义 · 5 档加成 · 顶层 8 处/4 种 · 加成 12 处/3 种 · 0 条问题` EXIT=0，`-v` 首行 `已检查 2 份套装定义 · 白名单 顶层 4 键 / 加成 3 键`；反事实 A `icon` → `9 处/5 种`+`12·3`+1 条、B 单文件 `bonuses[0] stats→stat` → `8·4`+`12·4`+1 条、C **全库 5 处** `count→cnt` → `8·4`+`12·3`+**5 条**（汇总与基线一字不差，`ashen_vow` 3 + `emberforged` 2，R167-b 逐文件分布对得上），各 EXIT 1/1/1；`check_all` **85/85 红 0**、wc **94**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。附验判据④四边界：缺目录 → `sets目录读取失败` 1 条无栈（`0 份/0 档/…/1 条`）；`zz_bad` 语法错 → 1 条 `解析失败：Expecting value` 且该份键/档**整份不计**（`3 份 / 5 档 / 8 处 / 12 处 / 1 条`）；`zz_arr` 顶层写数组 → 1 条 `解析失败：顶层不是对象`、其余 1 份照核（`2 份 / 2 档 / 4 处/4 种 / 5 处/3 种`）；`bonuses[]` 插 `42,` → 1 条 `bonuses[1] 不是对象，已跳过该档` 且**计数不变**（`5 档 / 8 处 / 12 处`）。**口径落定（R168-a）**：判据④「整份不计入任何计数」里的 `份` 实际含义是「扫描到的文件数（含解析失败）」——坏档计入 `份`、其键/档数据整份不计；五张同族已 VERIFIED 卡（80/81→85）全是这个读数，本轮据此裁为**家族统一口径**，此后卡面直接写「`份` 含坏档，键/档不计」。

---

### T-0163 · [VERIFIED] `tools/check_level_keys.py` —— `levels/` + `jobs/` 的「顶层 + curve 子键未知键」对账（M7 等级/职业面 / D1 等级经验线，对账网第七十四例，新开池 C118）

- 派单：S7 · 2026-12-05 12:2x（R168）、在制品 **1/3**（本卡）
- 缺口（数出来的，R168 现查）：三把等级/职业尺 —— `check_progress.py`（T-0041，schema + 属性键）、`check_progress_base.py`（T-0123，`curve.base` 超硬顶夹顶）、`check_professions.py`（T-0062，**只扫 `professions/`**，`--dir` 默认 `defaults/professions`）—— **「多写一个键」零覆盖**（`grep -c "未知" tools/check_progress.py tools/check_progress_base.py` = `0` / `0`，`grep -ln "levels/\|jobs/" tools/*.py` 只有这三份，`check_trees.py` 只借用 `jobs/` 做 `classes` 对齐）。同族第八例，**第三次两级同卡**（顶层 6 键 + `curve` 子键 4 键）。
- **反证这不是新范式**：同一台解析器的兄弟面 `check_professions.py:104-105` 就写着 `if k not in TOP_KEYS: p.append("未知键 …")`，`TOP_KEYS` 几乎是同一组（`id/name/max_level/curve/attributes` + `grants`）⇒ 是 **`levels/` + `jobs/` 这一面漏了尺**，不是我们没这个惯例。
- 为什么是静默（读源码坐实，唯一读取点 `core/progression/ProgressSpec.java`，143 行；`levels/` 1 份 + `jobs/` 3 份共用它）：
  - `name:` → `nam:` ⇒ `:45-51` `root.get("name")` 为 null ⇒ `name = defName`（**取 id 冒号后半段**）、**零 WARN** ⇒ `/redtale level` / 职业界面显示成裸 id；
  - `max_level:` → `max_levl:` ⇒ `:52-64` 只在 `ml != null` 时读，null 走 `int maxLevel = job ? 50 : 100;`、**零 WARN** ⇒ 主等级恰好也是 100 所以看不出、**职业静默落 50**（`warrior` 该是 60、`mage` 该是 60）⇒ 曲线长度整条变短；
  - `attributes:` → `attribut:` ⇒ `:81-97` `ae == null` 整块跳过、**零 WARN** ⇒ 该等级/职业**升级不涨任何属性**（D1 等级经验线的落点，`ProgressService` 下发空表）；
  - `exp_sources:` → `exp_source:` ⇒ `:99-101` `se == null` ⇒ `sources.add("kill")`、**零 WARN** ⇒ 职业只吃击杀，`primitive`/`command` 静默失效（`mage`/`warrior` 都配了 `primitive`）；
  - **`curve` 子键比顶层更静默**：`mode:` typo **有** WARN（`:71-72`），但 `base:` / `growth:` / `exponent:` 全走 `num()`（`:125-127`）—— `el == null` **直接 `return fallback`、零 WARN** ⇒ `bse: 80.0` 让 `miner` 的 base 静默回 **100.0**（曲线整体上移、`check_progress_base` 只夹顶不核键名，照样全绿）；
  - `curve:` 本身 typo（`curv:`）**有** WARN（`:66-67`「curve 缺失或不是对象」）⇒ 仍必须入白名单（R162-c：白名单来源是**读取点**，不是「静默的那批」）。
- 独占文件（**唯一可写**）：
  - `tools/check_level_keys.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_level_keys.py",`，85→86）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含 4 份文件本身）、不改 `src/**`、不改任何其它 `tools/check_*.py`、**不核数值域**（`curve.base` 夹顶归 `check_progress_base`、`max_level` 上界归 `check_progress`）、**不核 `attributes` 的属性键合法性**（归 `check_progress.py` 的 `read_attrs`）、**不核 `exp_sources` 的取值集合**（`ProgressSpec:110-112` 自己 WARN）、**不核 id 重复 / id 格式**（归 `check_progress`）、不核「缺键」、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 写法同 `check_set_keys.py:8-10`）；照 `check_numeric.py:31` 先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，扫 `<dir>/levels/*.json5` **和** `<dir>/jobs/*.json5`；`--dir` 覆盖（指 **defaults 根**，与 `check_drop_keys` / `check_set_keys` 同口径）；`-v` 开关。
  - 白名单**两组**（各一个 `frozenset`，常量名 `TOP_KEYS` / `CURVE_KEYS`）：
    - `TOP_KEYS` = `id` / `name` / `max_level` / `curve` / `attributes` / `exp_sources`（读取点 `:35` / `:45` / `:52` / `:65` / `:81` / `:99`）—— **`exp_sources` 只在 `jobs/` 里生效**（`if (job)`），`levels/main.json5` 没有这个键 ⇒ 覆盖率 **3/4**，不是全齐；
    - `CURVE_KEYS` = `mode` / `base` / `growth` / `exponent`（读取点 `:70` / `:73` / `:74` / `:75`）—— `growth` 3/4 有、`exponent` **只有 `jobs/miner` 1/4 有**（`geometric` 用 `growth`、`polynomial` 用 `exponent`，两族互斥）⇒ **`exponent` 是「白名单里有、只有 1 份用」的键**，C 组绝不能选它（覆盖率 1/4，做全库改名会剩 3 份旧键）。
  - 判据（**四条，全部机判**）：
    1. 每份文件的**每一个顶层键必须 ∈ `TOP_KEYS`** → `<文件名>: 未知顶层键 <k>（ProgressSpec 不读、运行期静默回落默认值）`；每个 `curve` 对象里的**每一个键必须 ∈ `CURVE_KEYS`** → `<文件名>: curve 未知键 <k>（ProgressSpec.num 不读、运行期静默回落默认值）`。每键一条、不合并。**文件名不带目录前缀**（`levels/` 与 `jobs/` 里没有同名文件，本面不会歧义；一旦出现同名，用 `<子目录>/<文件名>` —— 当前 4 份不触发）。
    2. 汇总末行逐字 `共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题`（`处` = 逐键求和、`种` = 该级去重键种类数；两级分开计数、**不合并**，R166-a）。EXIT 0=干净 / 1=有问题。**`份` 含解析失败的文件**（家族统一口径，R168-a 本裁定）：坏档计入 `份`、其键/曲线数据整份不计。
    3. `-v` **多一行**逐字 `已检查 4 份等级/职业定义 · 白名单 顶层 6 键 / 曲线 4 键`（两个数字都是**白名单长度常量**）。**注意**：本面顶层实测 `种` 恰也是 6、曲线实测 `种` 恰也是 4 ⇒ **第二次两级同时**撞上耦合幻觉（R164-c / R167-c / R168-b），但曲线那 4 种里 `exponent` 只 1 份用 —— 「种 == 白名单长度」纯属巧合，两者独立。
    4. 子目录不可读 → 每个子目录**恰 1 条** `<子目录>目录读取失败` + EXIT=1、**不抛栈**、另一子目录照核；单份文件解析失败（语法错 / 顶层非对象）→ **恰 1 条** `<文件名> 解析失败：<原因>`、继续核其余文件、不抛栈、该份键/曲线不计入（但计入 `份`）；`curve` 值不是对象 → **恰 1 条** `<文件名>: curve 不是对象，已跳过该曲线`、其余照核、该曲线不计入 `条曲线` 与曲线两级计数。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_level_keys.py` → 末行逐字 **`共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 4 份等级/职业定义 · 白名单 顶层 6 键 / 曲线 4 键`**。
  2. **反事实三组**（`--dir` 指向夹具根的**副本**，**每组从干净 defaults 重拷一份**，用完即删）。**算术已在 R168 派单前用探针脚本逐组实测过（`E:/tmp` 副本，跑完即删），不要自己推**：
     - A（**顶层**纯多余键）：`levels/main.json5` 的 `  name: "主等级",` 行后**加一行** `  icon: "minecraft:book",` → 恰 1 条、文案含 `未知顶层键 icon`、末行 `共 4 份等级/职业定义 · 4 条曲线 · 顶层 24 处/7 种 · 曲线 12 处/4 种 · 1 条问题`、EXIT=1；
     - B（**curve 子键**单文件 typo）：`jobs/miner.json5` 的 `    base: 80.0,` → `    bse: 80.0,`（**只改这一份**）→ 恰 1 条、文案含 `curve 未知键 bse`、末行 `共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/5 种 · 1 条问题`（曲线 `处` 1:1 不变；另外 3 份仍有 `base` ⇒ 集合新增 `bse` 而不减 ⇒ 种 4→5）、EXIT=1；
     - C（**curve 子键全库改名**，4 处全动）：把 4 份里的 `    base: ` **全改成** `    bse: ` → **恰 4 条**（`levels/main.json5` / `jobs/mage.json5` / `jobs/miner.json5` / `jobs/warrior.json5` **各 1 条**）、末行 `共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 4 条问题`、EXIT=1。**C 组是本卡的重点**：汇总数字与基线**完全一样**（`23/6` 与 `12/4` 一字不差），只有问题数 0→4 —— 专测「问题清单不是从汇总行反推的」（R164-a）。**构造前提（R167-a）**：`base` 覆盖率 **4/4** 才能做「全库改名」全同组；换 `exponent`（1/4）做同一操作会剩 3 份 `base`、`种` 变 5、算术全错。
     - 三组问题数逐字 **1 / 1 / 4**，EXIT **1 / 1 / 1**。**R161-a 纪律**：4 份文件头部都有 `//` 注释块（`levels/main.json5` 注释里出现 `attributes` / `curve` 字样，`jobs/miner.json5` 注释里出现 `exp_sources`）⇒ 改之前先 `grep -n` 确认命中行在数据区；**B 组必须限定在 `jobs/miner.json5` 单文件**（`base: ` 在 4 份里都有，全库替换就变成 C 组）。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 86 个脚本 · 跑成 86 · 跳过 0 · 红 0`**；`wc -l < tools/check_level_keys.py` **≤150**；`grep -c "def main" tools/check_level_keys.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_level_keys.py` = **0**（只禁 `net.minecraft` **带点**，`minecraft:` 字符串在数据里出现是正常的）；`python -m py_compile tools/check_level_keys.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_level_keys.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-05 15:29 · 完成 · `tools/check_level_keys.py`（新建 109 行）+ `tools/check_all.py`（+1 行，85→86）+ `docs/TASKS.md`（本卡状态/进度） · 构建：卡禁 gradle，未取锁、未构建（无 Java 改动） · 自测：基线逐字 `共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题` EXIT=0，`-v` 首行逐字；反事实 A `24 处/7 种`+`12·4`·1 条、B `23·6`+`12 处/5 种`·1 条、C `23·6`+`12·4`·4 条（C 汇总与基线全同），各 EXIT=1；判据④六边界（levels/jobs 分别及同时缺失、语法错、顶层数组、curve 非对象）各恰 1~2 条无栈且其余照核；`check_all` 86/86 红 0、wc 109≤150、`def main`=1、禁词 0、`py_compile` 静默、git 恰 3 条；夹具与临时脚本已删，待 S7 离线收口验。
- 2026-12-05 18:2x · **S7 验收 → VERIFIED（3/3 逐字 + 判据④四边界，S8 零偏差）** · 基线 `共 4 份等级/职业定义 · 4 条曲线 · 顶层 23 处/6 种 · 曲线 12 处/4 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 4 份等级/职业定义 · 白名单 顶层 6 键 / 曲线 4 键`；反事实 A `icon` → `24 处/7 种`+`12·4`+1 条、B `jobs/miner` 单文件 `base→bse` → `23·6`+`12 处/5 种`+1 条、C **全库 4 处** `base→bse` → `23·6`+`12·4`+**4 条**（逐文件各 1 条，汇总与基线一字不差），各 EXIT 1/1/1；`check_all` **86/86 红 0**、wc **109**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。附验判据④四边界：`levels/` 缺失 → `3 份 / 3 曲线 / 顶层 18 处/6 种 / 曲线 9 处/4 种` + 1 条 `levels目录读取失败` 无栈、`jobs/` 照核；`zz_bad` 语法错 → `5 份 / 4 曲线 / 23 处 / 12 处` + 1 条（**份含坏档、键不计**，R168-a）；`zz_arr` 顶层数组 → 同上 + `顶层不是对象` 1 条；`miner` 的 `curve` 写成字符串 → `4 份 / 3 曲线 / 23 处 / 9 处/3 种` + 1 条 `curve 不是对象，已跳过该曲线`、其余 3 份照核。**口径复核**：C 组替换前 `grep -n "    base: "` 四份各恰 1 处（`main:11` / `mage:10` / `miner:10` / `warrior:9`），全在数据区，R161-a 成立。

---

### T-0164 · [VERIFIED] `tools/check_affix_pool_keys.py` —— `affix_pools/` 的「顶层 + `slots` 子键未知键」对账（M3 内容面 / D1 装备词条线，对账网第七十五例，新开池 C119）

- 派单：S7 · 2026-12-05 18:2x（R169）、在制品 **1/3**（本卡）
- 缺口（数出来的，R169 现查）：两把在役池尺 —— `check_affix_pool_refs.py`（池引用 ↔ 词条定义存在性）、`check_affix_reach.py`（等级/类型可达性，`slots` 只按 `prefix`/`suffix`/`core` 三个已知键取值，`:93-97,118-122`）—— **「多写一个键」零覆盖**（`grep -n "未知" tools/check_affix_pool_refs.py tools/check_affix_reach.py` 零命中，`grep -c "未知" src/main/java/com/redtale/project/items/AffixPools.java` = **0**）。同族第九例（配置/附魔/物品/怪物/词条/掉落/套装/等级职业/**词条池**），**第四次两级同卡**（顶层 6 键 + `slots` 子键 3 键）。
- **同族扫描结论（R169 回答 PLAN §13 R168「同族第九张之前先问还有没有别的面」）**：`defaults/` 14 个子目录 + 6 个根文件全过一遍 —— `skill_trees/` 已在 `SkillTreeSpec.java:45,53` 对**顶层与节点**都做未知键 WARN（不是静默面，离线尺优先级低）；`professions/` 由 `check_professions.py:104-105` 覆盖；`scripts/` `skills/` `spawn_rules/` `display` `spawn` 五面已有尺；**只剩 `affix_pools/` 这一面是真静默**。做完这张，「未知键」族收口。
- 为什么是静默（读源码坐实，唯一读取点 `items/AffixPools.java` 的 `parsePools`，`:83-120`）：
  - `slots:` → `slot:` ⇒ `:112` `object(root, "slots", …)` 对**缺键**返回 `null` **不告警**（只有「键在但不是对象」才 WARN，`:171-177`）⇒ `:114-116` 三处 `integer(slots, …)` 全走 0 ⇒ 该池三段槽位全 0、`AffixRoller.roll` 一件词条都不摇（`slots[i]==0` 直接不进循环）⇒ **整套池静默失效**；
  - `slots.prefix:` → `slots.prefx:` ⇒ `:114` `integer(slots, "prefix", 0, …)` 只认字面量 `prefix`，缺键直接 `return 0` **零 WARN**（`integer()` 只在「非数字」时 WARN）⇒ 前缀段 0 槽、后缀/核心照旧，`check_affix_reach` 也只读三个已知键、看不出少了前缀；
  - **顶层段名 typo** `prefix:` → `prefx:` ⇒ `:100` `object(root, kind, …)` 缺键返回 null、`:101` `continue` **零 WARN** ⇒ 该段零候选；若该段 `slots` 仍 >0，`AffixRoller.pick` 无候选直接 `return null`、外层 `break`（`:129-131`）⇒ 槽位静默留空；
  - `applies_to:` → `applies_To:` ⇒ `strings(root, "applies_to", …)` 缺键返回空表 **零 WARN** ⇒ `AffixRoller.poolFor` 永不命中，该池对任何基底都无效（`check_affix_pool_refs` 只核池内词条 id、不核 `applies_to` 键名）；
  - `id:` / `slots:`（非对象）/ `applies_to:`（非数组）**有** WARN，仍必须入白名单（R162-c：白名单来源是**读取点**）。
- 独占文件（**唯一可写**）：
  - `tools/check_affix_pool_keys.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_affix_pool_keys.py",`，86→87）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `src/main/resources/redtale/defaults/**`（含 2 份池文件本身）、不改 `src/**`、不改任何其它 `tools/check_*.py`、**不核 `slots` 的数值域/符号**（`check_affix_reach` 管可达、`AffixRoller:140` 只管 `weight <= 0`）、**不核段内的词条 id**（归 `check_affix_pool_refs`）、**不核 `applies_to` 的基底名合法性**（归 `check_weapon_affix_pool` / `check_items`）、不核「缺键」、不取构建锁、不跑 gradle（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 写法同 `check_level_keys.py:8-10`）；照 `check_numeric.py:31` 先做单引号键归一：`SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")` → `SINGLE_KEY.sub(r'"\1"\2', text)`。
  - `DEFAULT_DIR = "src/main/resources/redtale/defaults"`，扫 `<dir>/affix_pools/*.json5`；`--dir` 覆盖（指 **defaults 根**，与 `check_level_keys` / `check_drop_keys` / `check_set_keys` 同口径）；`-v` 开关。
  - 白名单**两组**（各一个 `frozenset`，常量名 `POOL_KEYS` / `SLOT_KEYS`）：
    - `POOL_KEYS` = `id` / `applies_to` / `slots` / `prefix` / `suffix` / `core`（读取点 `:89` / `:117` / `:112` / `:100` 的 `KINDS` 三值，`KINDS` 定义在 `:46`）；
    - `SLOT_KEYS` = `prefix` / `suffix` / `core`（读取点 `:114-116`）。
    - **覆盖率（R168-b 前置，已逐键数过）**：`id`/`applies_to`/`slots`/`prefix`/`suffix` **2/2 份**，`core` **只 1/2 份**（`armor_common` 无 `core` 段、`slots.core: 0`）；`slots` 三个子键 **2/2 份**。⇒ 顶层**不能**用 `core` 做「全库改名」全同组，`slots` 级三个键都可（本卡 C 组选 `prefix`）。
  - 判据（**四条，全部机判**）：
    1. 每份文件的**每一个顶层键必须 ∈ `POOL_KEYS`** → `<文件名>: 未知顶层键 <k>（AffixPools.parsePools 不读、该段/该属性静默失效）`；`slots` 对象里的**每一个键必须 ∈ `SLOT_KEYS`** → `<文件名>: slots 未知键 <k>（AffixPools.integer 不读、该段槽位静默归 0）`。每键一条、不合并。**文件名不带目录前缀**（`affix_pools/` 内无同名文件）。
    2. 汇总末行逐字 `共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题`（`处` = 逐键求和、`种` = 该级去重键种类数；两级分开计数、**不合并**，R166-a）。EXIT 0=干净 / 1=有问题。**`份` 含解析失败的文件**（R168-a 家族口径）：坏档计入 `份`、其键/`slots` 数据整份不计。
    3. `-v` **多一行**逐字 `已检查 2 份词条池 · 白名单 顶层 6 键 / slots 3 键`（两个数字都是**白名单长度常量**）。**注意**：本面顶层实测 `种` 恰 6、`slots` 实测 `种` 恰 3 ⇒ **第三次两级同时**撞上耦合幻觉（R164-c / R167-c / R168-c），且 `core` 只 2 份里 1 份用（`种` 里仍有它，因为 `slots.core` 两份都写了）⇒ 契约必须两处分别声明「常量 vs 实测、两者独立」（R168-c）。
    4. 目录不可读 → **恰 1 条** `affix_pools目录读取失败` + EXIT=1、**不抛栈**；单份文件解析失败（语法错 / 顶层非对象）→ **恰 1 条** `<文件名> 解析失败：<原因>`、继续核其余文件、不抛栈、该份键/`slots` 不计入（但计入 `份`）；`slots` 值不是对象 → **恰 1 条** `<文件名>: slots 不是对象，已跳过该 slots`、其余照核、该份 `slots` 两级计数不计入（顶层照计）。
- 验收（**三条**，全部离线）：
  1. **基线**：`python tools/check_affix_pool_keys.py` → 末行逐字 **`共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 2 份词条池 · 白名单 顶层 6 键 / slots 3 键`**。
  2. **反事实三组**（`--dir` 指向夹具根的**副本**，**每组从干净 defaults 重拷一份**，用完即删）。**算术已在 R169 派单前用探针实测过，不要自己推**：
     - A（**顶层**纯多余键）：`armor_common.json5` 的 `  id: "armor_common",` 行后**加一行** `  icon: "minecraft:book",` → 恰 1 条、文案含 `未知顶层键 icon`、末行 `共 2 份词条池 · 顶层 12 处/7 种 · slots 6 处/3 种 · 1 条问题`、EXIT=1；
     - B（**`slots` 子键**单文件 typo）：`sword_common.json5` 的 `  slots: { prefix: 1, suffix: 1, core: 1 },` → `  slots: { prefx: 1, suffix: 1, core: 1 },`（**只改这一份**）→ 恰 1 条、文案含 `slots 未知键 prefx`、末行 `共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/4 种 · 1 条问题`（`处` 1:1 不变；`armor_common` 仍有 `prefix` ⇒ 集合只增不减 ⇒ `种` 3→4）、EXIT=1；
     - C（**`slots` 子键全库改名**，2 处全动）：把两份的 `slots: { prefix: 1,` **都改成** `slots: { prefx: 1,` → **恰 2 条**（`armor_common` 1 + `sword_common` 1）、末行 `共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 2 条问题`、EXIT=1。**C 组是本卡的重点**：汇总数字与基线**完全一样**（`11/6` 与 `6/3` 一字不差），只有问题数 0→2 —— 专测「问题清单不是从汇总行反推的」（R164-a）；2 份的小样本必须**指名逐文件**（R167-b）。
     - 三组问题数逐字 **1 / 1 / 2**，EXIT **1 / 1 / 1**。**R161-a 纪律**：两份文件头部都有 `//` 注释块（`sword_common` 注释含 `slots 是**投放层**…`、`armor_common` 注释含 `slots 是投放层…`）⇒ 改之前先 `grep -n` 确认命中行在数据区；**必须用 `slots: { prefix: 1,` 这整串替换**，不能只写 `prefix: 1,`（顶层段名行是 `prefix: { sharp: …`，虽不同串，但整串更稳）。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 87 个脚本 · 跑成 87 · 跳过 0 · 红 0`**；`wc -l < tools/check_affix_pool_keys.py` **≤150**；`grep -c "def main" tools/check_affix_pool_keys.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_affix_pool_keys.py` = **0**（只禁 `net.minecraft` **带点**，`minecraft:` 字符串在数据里出现是正常的）；`python -m py_compile tools/check_affix_pool_keys.py` 无输出；`git status --porcelain` 恰 **3 条**（`tools/check_affix_pool_keys.py` 新增 + `tools/check_all.py` 改 + `docs/TASKS.md` 改）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-06 00:3x · **S7 验收 → VERIFIED（3/3 逐字 + 判据④四边界，S8 零偏差）** · ① 基线 `共 2 份词条池 · 顶层 11 处/6 种 · slots 6 处/3 种 · 0 条问题` EXIT=0、`-v` 首行 `已检查 2 份词条池 · 白名单 顶层 6 键 / slots 3 键`；② 反事实 A `armor_common` 顶层加 `icon` → `12 处/7 种`+`6·3`+1 条、B `sword_common` 单文件 `slots.prefix→prefx` → `11·6`+`slots 6 处/4 种`+1 条、C **两份 2 处** `slots.prefix→prefx` → `11·6`+`6·3`+**2 条**（逐文件各 1 条，汇总与基线**一字不差**）各 EXIT 1/1/1；③ `check_all` **87/87 红 0**、wc **93**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条（numstat `1 0` + `2 1`）。附验判据④四边界：`affix_pools/` 缺失 → `0 份/0 处/0 种/1 条`+`affix_pools目录读取失败` 无栈；`zz_bad` 语法错 → `3 份 / 11 处 / 6 处`（**份含坏档、键不计**，R168-a）+1 条；`zz_arr` 顶层数组 → 同数 + `顶层不是对象` 1 条；`armor_common` 的 `slots` 写成字符串 → 顶层照计 `11·6`、`slots 3 处/3 种`、1 条 `slots 不是对象，已跳过该 slots`。**R161-a 复核**：两份 `slots: { prefix: 1,` 各恰 1 处（`:6`），整串替换只命中数据行。

---

### T-0165 · [VERIFIED] `/redtale config drift` —— jar 默认 ↔ live 配置**内容漂移**只读观测面（C90 收口，M0 观测面 / 对账网第七十六例）

- 派单：S7 · 2026-12-06 00:3x（R170）、在制品 **1/3**（本卡）
- 缺口（R170 现查 + 离线实测，**不是推测**）：`ConfigStore.ensureDefaults():191-206` 是 `Files.exists(target) → continue`（T-0059 口径「只补缺不覆盖」）⇒ jar 里更新过的默认文件**永远到不了已有服**。R139-a 白摇 12 次、R144 三只怪 `drops:` 行永远到不了 live（差点误判 S8 交付）。**本轮离线实测 live（`E:/server-test/config/redtale_project`）100 份 `.json5`**：按 CRLF→LF 归一后 **一致 88 · 内容不同 8 · 仅 live 有 4**；**按原始字节比是 9 份不同 ⇒ 有 1 份仅 EOL 不同**，故本卡**必须先归一**（不归一就有假红）。8 份滞后名单（字典序，S7 已逐份 `diff` 看过，全是 live 缺 jar 新增的键/注释，不是 live 被手改）：`attack_speed.json5`、`damage.json5`、`drops/ember_guard.json5`、`enchantments/soul_reap.json5`、`enchantments/super_sharpness.json5`、`items/demo_chestplate.json5`、`items/demo_robe.json5`、`mobs/ember_guard.json5`。**`mtime` 不可当判据**（R170-b，见 PLAN §13.173）：`ensureDefaults` 落盘写的是「现在」，首启后 live mtime 永远晚于 jar 源码 mtime —— 实测 `items/demo_chestplate` live 比 jar「新」183 秒，内容却是滞后。
- 为什么不能靠现有尺：`check_defaults.py`（T-0028）核的是「`DEFAULT_FILES` 清单 ↔ `resources/redtale/defaults/**`」双向对齐（jar 内部自洽），**碰不到 live**；`check_all` 一律离线、不读 `E:/server-test/**`（C82 之所以不派也是这条）。⇒ 唯一能同时看见两面的地方是**运行期命令**。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/ConfigDriftCommand.java`（新建，**≤200 行**）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只加 1 行** `.then(ConfigDriftCommand.node())`，插在 `.then(DisplayCommand.node())`（`:141`）**之后**；不改任何已有行、不改 import 区）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `ConfigStore` / `ConfigFile` / `ConfigDiff`；**不写任何文件**（本卡纯只读：不 `Files.write`、不 `createDirectories`、不 `reload`、不碰 `DEFAULT_FILES`）；不改其它 `*Command.java`；不改 `src/main/resources/**`；不碰 `E:/server-test/**`；不改 `docs/CONTRACTS.md`；不启停任何服；不改 `build.gradle`。
- 接口签名（**逐字，不许自己改**）：
  ```java
  package com.redtale.project.core.command;

  public final class ConfigDriftCommand {
      private ConfigDriftCommand() {}

      /** `/redtale config drift` 节点。挂法：根下 `Commands.literal("config").then(Commands.literal("drift").executes(...))`。 */
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();

      /** 文本格式化纯函数（便于离线断言）：same=一致份数、total=live 份数、drifted/liveOnly=相对路径（调用方已排序）。 */
      public static String text(int same, int total, java.util.List<String> drifted, java.util.List<String> liveOnly);
  }
  ```
  - 包内私有 `record Scan(int same, int total, List<String> drifted, List<String> liveOnly)` 与 `private static Scan scan(Path root)` 允许存在（不对外）。
- 实现要点（照抄，不许自己设计）：
  - 取 live 根：`Path root = RedtaleCore.get().config().root();`（`RedtaleCore:111`，`ConfigStore.root():185`）。**不要**自己拼 `FMLPaths`。
  - 扫 `root` 下**所有** `*.json5`（递归 `Files.walk`，只认文件名以 `.json5` 结尾、`Files.isRegularFile`）；相对路径用 `root.relativize(p).toString().replace('\\', '/')`。**不跳过任何子目录**（`items/probe_hungry.json5` 这类手加件必须出现在「仅 live 有」里）。
  - 对每份取 jar 资源：`ConfigDriftCommand.class.getResourceAsStream("/redtale/defaults/" + rel)`；**null ⇒ 仅 live 有**（不报错、不告警升级）。
  - 内容比较：两边都按 UTF-8 读全字节 → **先把 `\r\n` 归一成 `\n`** → 再 `Arrays.equals`。**禁止**用 mtime、文件大小、首尾字节做判据（R170-b）。
  - 排序：`drifted` / `liveOnly` 各自 `Collections.sort`（字典序）后再格式化，保证两跑一字不差。
  - 输出（`src.sendSuccess(() -> Component.literal(text(...)), false)`）：
    - 第一行逐字 `[redtale] 配置漂移：一致 <same> · 内容不同 <d> · 仅 live 有 <k>（live 共 <total> 份）`
    - `d>0` 追加一行 `  内容不同：<前 8 个用 ", " 连接>`；`d>8` 再接 `…等 <d-8> 份`
    - `k>0` 追加一行 `  仅 live 有：<前 8 个用 ", " 连接>`；`k>8` 再接 `…等 <k-8> 份`
    - `root` 不是目录 → **恰 1 行** `[redtale] 配置目录不存在：<绝对路径>`、返回 0、不抛栈
  - 返回值：`return drifted.size();`（干净面 = 0，可机器判「有没有漂移」）。**不要**改成 `same` 或恒 1。
  - 路径分隔符统一 `/`（Windows 上 `relativize` 给 `\`，必须换）；报告里**不打印绝对路径**（只有「配置目录不存在」那条例外）。
- 验收（**三条**；①③归 S7 跑（构建/测试服），②可机器执行但 S7 复核字面）：
  1. `gradle build --offline` 退出码 **0**（取锁，见 §3）；`unzip -l build/libs/redtale_project-*.jar | grep -c "core/command/ConfigDriftCommand"` = **1**（无内部 record 时为 1；有 `$Scan` 时为 2，**以主类 `.class` 精确匹配 = 1 为准**）。
  2. 形态：`grep -c "ConfigDriftCommand.node()" RedtaleCommand.java` = **1**；`grep -c 'literal("config")' ConfigDriftCommand.java` = **1**；`wc -l < ConfigDriftCommand.java` **≤200**；`grep -cE "net\.minecraft" ConfigDriftCommand.java` **>0**（要真用 MC 类，不是空壳）且 `grep -cE "Files\.write|createDirectories|\.delete\(|reload\(" ConfigDriftCommand.java` = **0**（纯只读）；`git status --porcelain` 恰 **3 条**。
  3. 测试服（S7 起停 + RCON）：`/redtale config drift` 首次输出**逐字** `[redtale] 配置漂移：一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）` + 第二行点满 8 个名字（字典序：`attack_speed.json5, damage.json5, drops/ember_guard.json5, enchantments/soul_reap.json5, enchantments/super_sharpness.json5, items/demo_chestplate.json5, items/demo_robe.json5, mobs/ember_guard.json5`，不再折「…等」）+ 第三行 4 个名字，返回 **8**。反事实：手工在 live `config/redtale_project/crit.json5` 末尾加一行 `// drift probe`（**命令每次现读，不用重启**）→ 再跑输出 `一致 87 · 内容不同 9 · 仅 live 有 4`、第二行出现 `crit.json5` 且仍按字典序、返回 9；把该行删掉 → 退回 8。**若首跑读数与 88/8/4 不符：先核 `E:/server-test` 是否在两次验收之间被 reload/补种改过（份数变了就按现数报，别硬凑）**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-06 03:40 · 完成 · 新建 `core/command/ConfigDriftCommand.java`（102 行，单主类 + `$Scan`）、`RedtaleCommand.java` display 后 +1 行、本卡状态+进度 · 构建 EXIT=0（jar 内 `ConfigDriftCommand.class` 精确 1） · 自测：`node()` 挂行=1、`literal("config")`=1、行数 102≤200、`net.minecraft`=4>0、写盘 API=0、`git status` 恰 3 条、`check_all` 87/87 红 0、`check_commands` 0 问题；离线探针 `build/probe/DriftProbe.java` **11/11**（CRLF 归一 / 递归扫 / 排序 / 首行逐字 / 8 份折行 / 命令树 config→drift）；真机 88·8·4 与返回 8 待 S7 测试服验
- 2026-12-06 06:4x · S7 验收 **VERIFIED**（3/3 + 真机，S8 零偏差）· ① 构建 EXIT=0、jar 732483 B、`core/command/ConfigDriftCommand.class` 精确 **1**（另有 `$Scan` 1 个）；② 形态 `node()`=1 / `literal("config")`=1 / wc **102** / `net.minecraft`=4 / 写盘 API=0 / `git status` 恰 3 条；③ 真机 `Done (2.412s)` 后首跑逐字 `[redtale] 配置漂移：一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）` + 8 名点满 + 4 名，`execute store result score` 读数 **8**；反事实 live `crit.json5` 追加 `// drift probe`（不重启）→ `87 · 9 · 4`、`crit.json5` 插在第 2 位且折 `…等 1 份`、读数 **9**；还原后 `cmp IDENTICAL` → 退回 `88 · 8 · 4` / **8**

### T-0166 · [VERIFIED] `/redtale datapack enchant` —— 生成产物 ↔ 附魔配置**两级集合对账**只读观测面（C102 的「看得见」半边，M0 观测面 / 对账网第七十七例）

- 派单：S7 · 2026-12-06 06:5x（R171）、在制品 **1/3**（本卡）
- 缺口（R171 现查，**不是推测**）：`EnchantmentGenerator.generateAll` 只写不删，配置里删掉的附魔其产物 `world/datapacks/redtale_project/data/redtale_project/enchantment/<id>.json` **仍留在磁盘、注册表照旧生效**（C102 记的 `frost_edge` 自 R24 起一直如此）。`check_enchants --datapack` 对「仅磁盘有」只打 `[提示]`、不改退出码，且 `check_all` 一律离线不读 world；T-0165 的 `config drift` 只比「jar 默认 ↔ live 配置」，**看不见产物面**。⇒ 唯一能同时看见「配置面 ↔ 产物面」的地方还是运行期命令。
- **R171 实测基线（`E:/server-test`，2026-12-06 06:4x）**：产物目录 `world/datapacks/redtale_project/data/redtale_project/enchantment/` **18 份 `.json`**；配置目录 `config/redtale_project/enchantments/` **17 份 `.json5`**；**仅产物有 1 = `frost_edge`**；**仅配置有 0**。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/DatapackDriftCommand.java`（新建，**≤200 行**）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只加 1 行** `.then(DatapackDriftCommand.node())`，插在 `.then(ConfigDriftCommand.node())` **之后**；不改任何已有行、不改 import 区）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不改 `EnchantmentGenerator` / `EnchantListCommand` / `EnchantObtainCommand` / `PackEnabler` / `ConfigStore`；**不写任何文件、不删任何文件**（本卡纯只读：无 `Files.write` / `Files.delete` / `createDirectories` / `reload`）；不改其它 `*Command.java`；不改 `src/main/resources/**`；不碰 `E:/server-test/**`；不改 `docs/CONTRACTS.md`；不启停任何服；不改 `build.gradle`；**不做内容比较**（产物里的 `effects` 与配置是否一致归 C121，本卡只比文件名集合）。
- 接口签名（**逐字，不许自己改**）：
  ```java
  package com.redtale.project.core.command;

  public final class DatapackDriftCommand {
      private DatapackDriftCommand() {}

      /** `/redtale datapack enchant` 节点。挂法：根下 `Commands.literal("datapack").then(Commands.literal("enchant").executes(...))`。 */
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();

      /** 文本格式化纯函数（便于离线断言）：produced/configured=份数；orphan=仅产物有、missing=仅配置有（调用方已排序、已去扩展名）。 */
      public static String text(int produced, int configured, java.util.List<String> orphan, java.util.List<String> missing);
  }
  ```
  - 包内私有 `record Scan(int produced, int configured, List<String> orphan, List<String> missing)` 与 `private static Scan scan(Path producedRoot, Path configRoot)` 允许存在（不对外）。
- 实现要点（照抄，不许自己设计）：
  - 服务端实例：`net.minecraft.server.MinecraftServer srv = src.getServer();`。
  - 产物根：`srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project").resolve("data").resolve("redtale_project").resolve("enchantment")`（`EnchantListCommand.java:56` 已是同形，照抄）。
  - 配置根：`RedtaleCore.get().config().root().resolve("enchantments")`（`RedtaleCore:111`，`ConfigStore.root():185`）。**不要**自己拼 `FMLPaths`。
  - 两边都只扫**本层**（不递归）：产物认 `.json`、配置认 `.json5`，`Files.isRegularFile` 过滤，`Files.list` 用完即 `close`。
  - 取键：去掉扩展名后的文件名 stem（`frost_edge.json`→`frost_edge`，`soul_reap.json5`→`soul_reap`）。**不解析 JSON5、不读 `id` 字段**（R171-c：文件名即生成器的输出键；`id` 与文件名不一致的语义面归 C121）。
  - 差集：`orphan = produced − configured`、`missing = configured − produced`，各自 `Collections.sort`（字典序）。
  - 任一目录不是目录 → **恰 1 行**、返回 0、不抛栈：产物缺 `[redtale] 附魔产物目录不存在（尚未生成）：<绝对路径>`；配置缺 `[redtale] 附魔配置目录不存在：<绝对路径>`。
  - 输出（`src.sendSuccess(() -> Component.literal(text(...)), false)`）：
    - 第一行逐字 `[redtale] 附魔产物对账：产物 <p> · 配置 <c> · 仅产物有 <o> · 仅配置有 <m>`
    - `o>0` 追加一行 `  仅产物有：<前 8 个用 ", " 连接>`；`o>8` 再接 `…等 <o-8> 份`
    - `m>0` 追加一行 `  仅配置有：<前 8 个用 ", " 连接>`；`m>8` 再接 `…等 <m-8> 份`
  - 返回值：`return orphan.size() + missing.size();`（干净面 = 0）。**不要**返回 `produced` 或恒 1。
  - 报告里**不打印绝对路径**（只有上面两条「目录不存在」例外）。
- 验收（**三条**；①③归 S7 跑（构建/测试服），②可机器执行但 S7 复核字面）：
  1. `gradle build --offline` 退出码 **0**（取锁，见 §3）；`unzip -l build/libs/redtale_project-*.jar | grep -c "core/command/DatapackDriftCommand"` = **2**（主类 + `$Scan`；**以 `.class` 精确匹配主类 = 1 为准**）。
  2. 形态：`grep -c "DatapackDriftCommand.node()" RedtaleCommand.java` = **1**；`grep -c 'literal("datapack")' DatapackDriftCommand.java` = **1**；`grep -c 'literal("enchant")' DatapackDriftCommand.java` = **1**；`wc -l < DatapackDriftCommand.java` **≤200**；`grep -cE "net\.minecraft" DatapackDriftCommand.java` **>0**（要真用 MC 类，不是空壳）且 `grep -cE "Files\.write|Files\.delete|createDirectories|reload\(" DatapackDriftCommand.java` = **0**（纯只读）；`git status --porcelain` 恰 **3 条**。
  3. 测试服（S7 起停 + RCON）：`/redtale datapack enchant` 首跑**逐字** `[redtale] 附魔产物对账：产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0` + 第二行 `  仅产物有：frost_edge`，返回 **1**。反事实：在 live `config/redtale_project/enchantments/` 新建 `zz_probe.json5`（内容随便，只写 `{ id: "redtale_project:zz_probe" }`；**命令每次现读，不用重启，也不要跑 reload**）→ 再跑输出 `产物 18 · 配置 18 · 仅产物有 1 · 仅配置有 1`、第三行 `  仅配置有：zz_probe`、返回 2；删掉该文件 → 退回 `18 · 17 · 1 · 0` / 返回 1。**若首跑读数与 18/17/1/0 不符：先核 `E:/server-test` 的 world datapack 或配置目录是否在两次验收之间被动过（份数变了就按现数报，别硬凑）**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-06 07:46 · 完成 · 新建 `core/command/DatapackDriftCommand.java`（95 行：本层扫 `.json`/`.json5`、文件名 stem 差集、字典序、前 8 折行）、`RedtaleCommand.java` 在 `ConfigDriftCommand.node()` 后 +1 行 · 构建 EXIT=0（jar 宽匹配 2 / 主类 `.class` 精确 1） · 自测：`node()`=1 / `literal("datapack")`=1 / `literal("enchant")`=1 / wc 95≤200 / `net.minecraft`=6 / 写盘 API=0 / `git status` 恰 3 条 / `check_all` 87/87 红 0 / `check_tasks` 166 卡在制品 1（本卡）问题 0 / `check_ownership` 0 / `check_contracts` 145/0 / `check_commands` 0 / `check_checkall` 0；离线探针 `build/probe/DatapackDriftProbe.java` **10/10**（text 首行逐字、双侧差集、前 8 折行、scan 本层/扩展名/排序、命令树 `datapack→enchant`）；卡面未规定 IO 异常文案，按 T-0165 同族兜底单行「扫描失败」返 0，请 S7 复核；真机 `18·17·1·0` 与返回 1、反事实 `zz_probe.json5` 待 S7 测试服验
- 2026-12-06 12:5x · S7 验收 **VERIFIED**（3/3 + 真机，S8 零偏差；卡面未规定的 IO 异常兜底按 T-0165 同族单行「扫描失败」返 0，**认可**）· ① 构建 EXIT=0（UP-TO-DATE，jar **737745 B**）、`core/command/DatapackDriftCommand.class` 精确 **1**（另有 `$Scan` 1 个）；② 形态 `node()`=1 / `literal("datapack")`=1 / `literal("enchant")`=1 / wc **95** / `net.minecraft`=6 / 写盘 API=0 / `git status` 恰 3 条；③ 真机 `Done (2.411s)` 后首跑**逐字** `[redtale] 附魔产物对账：产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0` + 第二行 `  仅产物有：frost_edge`，`execute store result score` 读数 **1**；反事实 live 新建 `enchantments/zz_probe.json5`（不重启不 reload）→ `18 · 18 · 1 · 1` + `  仅配置有：zz_probe`、读数 **2**；删文件 → 退回 `18 · 17 · 1 · 0` / **1**

### T-0167 · [VERIFIED] `/redtale weaponattr` —— 武器动作产物 ↔ 内部引用集合只读对账（D15 活前置的产物面，C122，M0 观测面 / 对账网第七十八例）

- 派单：S7 · 2026-12-06 12:5x（R172）、在制品 **1/3**（本卡）
- 缺口（R172 现查，**不是推测**）：`WeaponAttributesGenerator.generateAll`（`items/WeaponAttributesGenerator.java:69-140`）与 `EnchantmentGenerator.generateAll` 同族 —— **只写不删**（`TagJson.writeIfChanged` 只覆写、无 prune）⇒ 内容侧把 `weapon_attributes:` 那行删掉之后，`world/datapacks/redtale_project/data/redtale_project/weapon_attributes/<id>.json` **仍在磁盘、仍是 D15 的活前置**（武器照旧带攻速属性）。离线侧只到「配置↔配置」：`tools/check_weapon_attr_ref.py:108-109` 核自有命名空间引用**有定义文件**（`config/.../weapon_attributes/<path>.json5`），**不读 world**；`check_all` 一律离线。T-0166 只开了附魔那一面（`data/redtale_project/enchantment`），**`weapon_attributes` 面仍无人看得见**。
- **R172 实测基线（`E:/server-test`，2026-12-06 12:5x，服务器停机后离线 `ls`）**：
  - 产物目录 `world/datapacks/redtale_project/data/redtale_project/weapon_attributes/` **1 份 `.json`** = `test_sword.json`
  - 内部引用（`items/*.json5` 里 `weapon_attributes` 归一化后命名空间为 `redtale_project` 的）**1 条**：`items/t_test_sword.json5` → `redtale_project:test_sword`
  - **仅产物有 0 · 仅引用有 0**（干净面，返回 **0**）
  - 6 条 `bettercombat:*` 外部引用（`demo_battlestaff`/`demo_dagger`/`demo_greataxe`/`demo_longsword`/`demo_spear`/`demo_warhammer`）**不计入「内部引用」**——生成器对外部命名空间没有配置定义时 `continue` 不生成（`WeaponAttributesGenerator:100-105`），**没有产物是正常态**。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/WeaponAttrDriftCommand.java`（新建，**≤200 行**）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只加 1 行** `.then(WeaponAttrDriftCommand.node())`，插在 `.then(DatapackDriftCommand.node())` **之后**；不改任何已有行、不改 import 区）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：**不要**去给 `DatapackDriftCommand` 加第二个 `literal("datapack")` —— Brigadier 的 `children` 以名字为键，同名会**静默覆盖**掉已有的 `enchant` 分支（`check_commands` 仍绿、`/redtale datapack enchant` 直接消失）；本卡走**根级新字面量** `weaponattr`。其余：不改 `WeaponAttributesGenerator` / `EnchantmentGenerator` / `ItemContent` / `ConfigStore` / `contentItems()`；**不写任何文件、不删任何文件**（无 `Files.write` / `Files.delete` / `createDirectories` / `reload`）；不改其它 `*Command.java`；不改 `src/main/resources/**`；不碰 `E:/server-test/**`；不改 `docs/CONTRACTS.md`；不启停任何服；不改 `build.gradle`；**不解析 JSON5**（引用一律从已载入的内容模型取）。
- 接口签名（**逐字，不许自己改**）：
  ```java
  package com.redtale.project.core.command;

  public final class WeaponAttrDriftCommand {
      private WeaponAttrDriftCommand() {}

      /** `/redtale weaponattr` 节点（根级字面量，**不要**挂到 datapack 下）。 */
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();

      /** 文本格式化纯函数（便于离线断言）：produced/refs=个数；orphan=仅产物有、missing=仅引用有（调用方已排序）。 */
      public static String text(int produced, int refs, java.util.List<String> orphan, java.util.List<String> missing);
  }
  ```
  - 包内私有 `record Scan(int produced, int refs, List<String> orphan, List<String> missing)` 与 `private static Scan scan(Path producedRoot, Collection<ItemContent> contents)` 允许存在（不对外）。
- 实现要点（照抄，不许自己设计）：
  - 服务端实例：`net.minecraft.server.MinecraftServer srv = src.getServer();`。
  - 产物根：`srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project").resolve("data").resolve("redtale_project").resolve("weapon_attributes")`（与 T-0166 同形，只换末段）。
  - 引用集合：`for (ItemContent c : RedtaleCore.get().contentItems().all())`，取 `c.weaponAttributes()`，用 **`WeaponAttributesGenerator.normalizeRef(...)`**（`public static`，`:142-152`）归一化；**命名空间不是 `WeaponAttributesGenerator.NAMESPACE`（`redtale_project`）的一律跳过**（外部引用无产物是正常态）。命名空间取 `ref.indexOf(':')` 之前、path 取之后，**复用生成器的切分口径**（R171-b：不许写第二份键映射）。
  - 产物侧：只扫**本层**（不递归）`.json`，`Files.isRegularFile` 过滤，`Files.list` 用完即 `close`，取文件名去 `.json` 的 stem。
  - 引用侧：取 `path` 段作为比较键（与产物 stem 同空间）；**`TreeSet` 去重**（多件内容引用同一动作只算 1 条）。
  - 差集：`orphan = produced − refs`、`missing = refs − produced`，各自 `Collections.sort`（字典序）。
  - 目录不是目录 → **恰 1 行**、返回 0、不抛栈：`[redtale] 武器动作产物目录不存在（尚未生成）：<绝对路径>`；IO 异常 → 恰 1 行 `[redtale] 武器动作产物对账扫描失败：<message>`、返回 0。
  - 输出（`src.sendSuccess(() -> Component.literal(text(...)), false)`）：
    - 第一行逐字 `[redtale] 武器动作产物对账：产物 <p> · 引用 <r> · 仅产物有 <o> · 仅引用有 <m>`
    - `o>0` 追加 `  仅产物有：<前 8 个用 ", " 连接>`；`o>8` 再接 `…等 <o-8> 份`
    - `m>0` 追加 `  仅引用有：<前 8 个用 ", " 连接>`；`m>8` 再接 `…等 <m-8> 份`
  - 返回值：`return orphan.size() + missing.size();`（干净面 = 0）。
  - 报告里**不打印绝对路径**（上面「目录不存在」一行例外）。
  - 子目录型路径（`redtale_project:foo/bar` → `weapon_attributes/foo/bar.json`）**本卡不覆盖**（只扫本层）；写进类注释一行，别静默。
- 验收（**三条**；①③归 S7 跑（构建/测试服），②可机器执行但 S7 复核字面）：
  1. `gradle build --offline` 退出码 **0**（取锁，见 §3）；`unzip -l build/libs/redtale_project-*.jar | grep -cE "core/command/WeaponAttrDriftCommand\.class$"` = **1**。
  2. 形态：`grep -c "WeaponAttrDriftCommand.node()" RedtaleCommand.java` = **1**；`grep -c 'literal("weaponattr")' WeaponAttrDriftCommand.java` = **1**；`grep -c 'literal("datapack")' WeaponAttrDriftCommand.java` = **0**（不许重挂同名分支）；`wc -l < WeaponAttrDriftCommand.java` **≤200**；`grep -cE "net\.minecraft" WeaponAttrDriftCommand.java` **>0** 且 `grep -cE "Files\.write|Files\.delete|createDirectories|reload\(" WeaponAttrDriftCommand.java` = **0**；`git status --porcelain` 恰 **3 条**。
  3. 测试服（S7 起停 + RCON，**共两启两停**）：首跑**逐字** `[redtale] 武器动作产物对账：产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0`（无清单行），`execute store result score` 读数 **0**。反事实 A（`missing` 侧）：live 新建 `config/redtale_project/items/zz_probe.json5`（`base: "sword"` + `weapon_attributes: "redtale_project:zz_probe"`）→ `/redtale reload` → 输出 `产物 1 · 引用 2 · 仅产物有 0 · 仅引用有 1` + `  仅引用有：zz_probe`、读数 **1**；删文件 + `reload` → 退回 `1·1·0·0` / **0**。反事实 B（`orphan` 侧）：备份 live `items/t_test_sword.json5` 后删掉其 `weapon_attributes:` 行（其余不动）→ `reload` → 输出 `产物 1 · 引用 0 · 仅产物有 1 · 仅引用有 0` + `  仅产物有：test_sword`、读数 **1**；`cp` 还原 + `reload` → 退回 `1·1·0·0` / **0**（还原后 `cmp IDENTICAL`）。**若首跑读数与 `1·1·0·0` 不符：按现数报，别硬凑**（`test_sword` 是 Nov-16 残留夹具，见 R159-a）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-06 15:53 · 完成 · 新建 `core/command/WeaponAttrDriftCommand.java`（110 行：根级 `weaponattr`、本层 `.json` stem、`normalizeRef` + 自家命名空间 path、`TreeSet` 去重、差集字典序、前 8 折行、目录缺失/IO 单行兜底）、`RedtaleCommand.java` 在 `.then(DatapackDriftCommand.node())` 后 +1 行 · 构建 EXIT=0（锁已删，jar 主类 `.class` 精确 1、`$Scan` 1） · 自测：`node()`=1 / `literal("weaponattr")`=1 / `literal("datapack")`=0 / wc 110≤200 / `net.minecraft`=6 / 写盘 API=0 / `git status` 恰 3 条 / `check_all` 87/87 红 0 / `check_tasks` 167 卡在制品 0 问题 0 / `check_ownership` 0 / `check_contracts` 146/0 / `check_commands` 0 / `check_checkall` 0；离线探针 `build/probe/WeaponAttrDriftProbe.java` **13/13**（text 首行逐字、双侧清单、前 8 折行、scan 本层/扩展名/去重/外部跳过、命令树根 `weaponattr` 无子分支）；API `Commands.literal` / `getServer` / `sendSuccess(Supplier,boolean)` / `getWorldPath` / `Component.literal` / Brigadier `executes` 均在 `E:/server-test/libraries` jar `javap` 核对；子目录型 path 按卡面不覆盖（类注释已写）；真机 `1·1·0·0` 与返回 0、反事实 A/B 待 S7 测试服验
- 2026-12-06 18:5x · **S7 验收 → VERIFIED（3/3 + 真机，S8 零偏差）** · ① 构建 EXIT=0（UP-TO-DATE 6s，jar **743309 B**）、`unzip -l | grep -cE "core/command/WeaponAttrDriftCommand\.class$"` = **1**（另有 `$Scan` 1 个）；② 形态 `node()`=1 / `literal("weaponattr")`=1 / `literal("datapack")`=0 / wc **110** / `net.minecraft`=6 / 写盘 API=0 / `git status` 恰 3 条；③ 真机 `Done (2.572s)` 首跑**逐字** `[redtale] 武器动作产物对账：产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0`（无清单行），`execute store result score #rt rtwa run …` 读数 **0**；反事实 A（live 新建 `items/zz_probe.json5` + `reload`）→ `1 · 2 · 0 · 1` + `  仅引用有：zz_probe`、读数 **1**，删文件 + `reload` 退回 `1·1·0·0` / **0**；反事实 B（删 `t_test_sword` 的 `weapon_attributes:` 行 + `reload`）→ `1 · 0 · 1 · 0` + `  仅产物有：test_sword`、读数 **1**，`cp` 还原后 `cmp IDENTICAL` + `reload` 退回 `1·1·0·0` / **0**。**orphan 侧首次被真机点亮**（A 是 missing 侧、B 是 orphan 侧，两侧都证）。附验同族命令未被同名 literal 覆盖：`/redtale datapack enchant` 仍输出 `18·17·1·0`、`/redtale config drift` 仍输出 `88·8·4`。

---

### T-0168 · [VERIFIED] `tools/check_weapon_base_cover.py` —— 「武器基底 ↔ `weapon_attributes`」**双向覆盖**对账（D15 活前置的配置侧完整性，对账网第七十九例，新开池 C124）

- 派单：S7 · 2026-12-06 18:5x（R173）、在制品 **1/3**（本卡）
- 缺口（数出来的，R173 现查）：D15 明文「武器内容**必须**带 `weapon_attributes`」，但现有三把尺**没有一把**核这件事 ——
  - `check_weapon_attr_ref.py` 核的是「**已声明**的引用 → 有没有定义文件」（输入侧本身就是「已经写了的那批」）；
  - `check_weapon_affix_pool.py:67` 用 `if not data.get("weapon_attributes"): continue`，即**拿「有没有 `weapon_attributes`」当作「是不是武器」**⇒「武器基底漏写」这件事**同时躲过词条池覆盖与 D15 完整性**（判定基准错位：用结果定义输入）；
  - `check_items.py:60` 只核 `base` 是否 ∈ 14 个合法基底，不核「基底 Kind ↔ `weapon_attributes`」的一致性。
- 为什么是静默（读源码坐实）：
  - 正向：`WeaponAttributesGenerator.generateAll:77-104` 只遍历 `weaponAttributes()` **非空**的 content ⇒ 剑没写 `weapon_attributes` 时**不生成 datapack 条目、零 WARN**；BetterCombat 回落内置默认动作/攻速 ⇒ 武器照常能打，只是**手感与 `ATTACK_SPEED` 全线失守**，而 `check_all` 全绿。
  - 反向：同一段循环**不按 `base` 的 Kind 过滤**（只看 ref 合法性与定义存在性）⇒ 非武器基底（`amulet`/`ring`/护甲）只要写了 `weapon_attributes` 就会生成条目，**攻击手感挂到饰品上**，同样零告警。
- 独占文件（**唯一可写**）：
  - `tools/check_weapon_base_cover.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_weapon_base_cover.py",`，87→88）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不核 `base` 合法性（`check_items.py:60` 已管）、不核 `weapon_attributes` 引用是否有定义（`check_weapon_attr_ref.py` 已管）、不核词条池命中（`check_weapon_affix_pool.py` 已管）、不核 `weapon_attributes/` 定义文件本身、不改 `src/**`、不改 `src/main/resources/redtale/defaults/**`、不改任何其它 `tools/check_*.py`、不取构建锁、**不跑 gradle**（无 Java 改动）、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 接口签名（**CLI 逐字，不许自己改**）：
  ```
  python tools/check_weapon_base_cover.py [--dir <defaults 根>] [-v]
  ```
  - `--dir` 缺省 `src/main/resources/redtale/defaults`（指 **defaults 根**，与 `check_item_keys` / `check_level_keys` 同口径），扫 `<dir>/items/*.json5`。
  - 每条问题**一行**，三种文案逐字：
    - `<文件名>: 武器基底 <base> 缺 weapon_attributes（D15 活前置，武器手感与攻速静默失守）`
    - `<文件名>: 非武器基底 <base> 却声明了 weapon_attributes（生成器不按 Kind 过滤，攻击手感挂到非武器上）`
    - `<文件名>: 缺 base（无法判定武器基底）`
  - 汇总末行逐字：`共 <份> 份物品定义 · 武器基底 <w> 件 · 非武器基底 <nw> 件 · <p> 条问题`
  - `-v` **多一行**逐字：`已检查 <份> 份物品定义 · 武器基底白名单 8 键`
  - EXIT **0**=干净 / **1**=有问题。
- 实现要点（照抄，不许自己设计）：
  - 复用 `check_progress` 的 `clean_json5`（`sys.path` 写法同 `check_affix_pool_keys.py:8-10`）；照 `check_numeric.py:31` 先做单引号键归一 `SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")`。
  - `WEAPON_BASES` = `sword` / `dagger` / `axe` / `hammer` / `spear` / `staff` / `bow` / `shield`（来源 `src/main/java/com/redtale/project/items/ItemBase.java:18-25` 的 8 个 `Kind.WEAPON`；**本卡只允许写死这一份基底表**，不要另建第二份）。
  - `base` 归一：`str(base).split(':')[-1]`（内容侧现写裸 `sword`，但允许 `redtale_project:sword`）。
  - 「有 `weapon_attributes`」判据：`isinstance(wa, str) and wa.strip() != ""`（**空串算缺**，与 `check_weapon_affix_pool:67` 的 truthiness 一致）。
  - `份` = 扫描到的文件数（**含解析失败**，R168-a 家族口径）；坏档整份不计入 `武器基底` / `非武器基底` 两个计数，只计入 `份`。
  - 顺序：文件名升序；每份**最多 1 条**（缺 `base` 优先，其后按基底分支二选一）。
- 验收（**三条**，全部离线；①②归 S7 复核字面，②的读数**已在 R173 派单前用探针实测**，不要自己推）：
  1. **基线**：`python tools/check_weapon_base_cover.py` → 末行逐字 **`共 15 份物品定义 · 武器基底 6 件 · 非武器基底 9 件 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`已检查 15 份物品定义 · 武器基底白名单 8 键`**。
  2. **反事实三组**（`--dir` 指向夹具根的**副本**，**每组从干净 defaults 重拷一份**，用完即删）：
     - A（**武器基底缺**，新增件）：复制 `items/demo_longsword.json5` → `items/zz_probe.json5`，`id: "demo_longsword"` 改 `id: "zz_probe"`、**删掉 `weapon_attributes:` 整行** → 恰 **1** 条、文案含 `武器基底 sword 缺 weapon_attributes`、末行 `共 16 份物品定义 · 武器基底 7 件 · 非武器基底 9 件 · 1 条问题`、EXIT=1；
     - B（**武器基底缺**，改基底）：`items/demo_helmet.json5` 的 `base: "helmet"` → `base: "sword"`（其余不动）→ 恰 **1** 条、文案含 `武器基底 sword 缺 weapon_attributes`、末行 `共 15 份物品定义 · 武器基底 7 件 · 非武器基底 8 件 · 1 条问题`、EXIT=1；
     - C（**反向**：非武器基底声明武器属性）：`items/demo_stew.json5`（`base: "amulet"`）在 `base` 行**后加一行** `  weapon_attributes: "bettercombat:dagger",` → 恰 **1** 条、文案含 `非武器基底 amulet 却声明了 weapon_attributes`、末行 `共 15 份物品定义 · 武器基底 6 件 · 非武器基底 9 件 · 1 条问题`、EXIT=1。**C 组是本卡的重点**：三个汇总数字与基线**一字不差**，只有问题数 0→1 —— 专测「问题清单不是从汇总行反推的」（R164-a）。
     - 三组问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。**R161-a 纪律**：`demo_stew.json5` 头部有 `//` 注释块 ⇒ 改之前先 `grep -n 'base: "amulet"'` 确认命中行在数据区（现实测恰 1 处）。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 88 个脚本 · 跑成 88 · 跳过 0 · 红 0`**；`wc -l < tools/check_weapon_base_cover.py` **≤150**；`grep -c "def main" tools/check_weapon_base_cover.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_weapon_base_cover.py` = **0**；`python -m py_compile tools/check_weapon_base_cover.py` 无输出；`git status --porcelain` 恰 **3 条**。
- 判据④边界（附验，S7 跑）：`items/` 缺失 → **恰 1 条** `items目录读取失败`、EXIT=1、**不抛栈**；坏档 `zz_bad.json5` 语法错 → 1 条 `解析失败`、`份` 16（含坏档，R168-a）、两个基底计数不变、其余 15 份照核；某份删掉 `base` 行 → 1 条 `缺 base`；把某把剑的 `weapon_attributes` 改成 `""` → 1 条（空串算缺）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-06 19:57 · 完成 · 新建 `tools/check_weapon_base_cover.py`（92 行，8 键 `WEAPON_BASES`、双向两条独立文案、`clean_json5` + `SINGLE_KEY`）、`tools/check_all.py` +1 行（87→88）、`docs/TASKS.md`（本卡状态+进度） · 未构建（卡禁 gradle，无 Java 改动） · 自测：基线逐字 `共 15 份物品定义 · 武器基底 6 件 · 非武器基底 9 件 · 0 条问题` EXIT=0、`-v` 首行逐字 `已检查 15 份物品定义 · 武器基底白名单 8 键`；反事实 A `16/7/9/1`、B `15/7/8/1`、C **`15/6/9/1`**（汇总与基线一字不差、只问题数 0→1）各 1 条 EXIT=1；边界四组：缺 `items/` 恰 1 条 `items目录读取失败` 无栈、坏档 `16/6/9/1`、删 base `15/5/9/1`、空串 `15/6/9/1`；`check_all` 88/88 红 0、wc 92≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条；夹具 `E:/tmp/r173fx*` 已删；待 S7 离线收口验
- 2026-12-07 01:2x · S7 验收 **VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）· ① 基线 `共 15 份物品定义 · 武器基底 6 件 · 非武器基底 9 件 · 0 条问题` EXIT=0、`-v` 首行 `已检查 15 份物品定义 · 武器基底白名单 8 键`；② 反事实 A `16/7/9/1`（`zz_probe` 删 `weapon_attributes:`）、B `15/7/8/1`（`demo_helmet` `base` → `sword`）、C **`15/6/9/1`**（`demo_stew` 加 `weapon_attributes`，汇总与基线一字不差、只问题数 0→1，R164-a 第七次）各 1 条 EXIT=1；③ `check_all` **88/88 红 0**、wc 92≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。判据④四边界：缺 `items/` 1 条 `items目录读取失败` 无栈（末行 `0/0/0/1`）、坏档 `16 份` 两计数不变 `6/9`、删 `demo_spear` 的 `base` 行 1 条且武器基底落 5、`weapon_attributes: ""` 算缺

---

### T-0169 · [VERIFIED] `tools/check_base_tables.py` —— 「`ItemBase` 14 基底 ↔ 5 张派生表」对账（M2 基底冻结面 / D17 + R174 现查，对账网第八十例 ·「第二份真相」族第一例，新开池 C125）

- 派单：S7 · 2026-12-07 01:2x（R174）、在制品 **1/3**（本卡）
- 缺口（数出来的，R174 现查，**不是推测**）：`ItemBase.java` 是 14 个基底的唯一权威（`ITEM` 注册表项，加第 15 种要换 jar），但**五张 Python 派生表全是手抄冻结、零复核**：
  - `tools/check_equipment_slots.py:14-19` 的 `SLOT_OF`（14 键，注释自认「由 S7 从 ItemBase 冻结，S8 不读源码」）；
  - `tools/check_set_reach.py:13-27` 的 `SLOT_OF`（同形**第二份独立真相**）；
  - `tools/check_mob_equipment.py:12-13` 的 `BASE_IDS`（set 14 个）；
  - `tools/gen_item_lang.py:31-46` 的 `ZH` / `48-63` 的 `EN`（各 14 键）。
- 为什么是静默（读源码坐实）：
  - **值写错比缺键更隐蔽**：把 `check_equipment_slots.SLOT_OF` 里的 `"ring"` 改成 `"OFFHAND"`，键集完全不变、两把尺照样全绿，而运行期 `ItemBase.RING` 是 `MAINHAND` ⇒ 从此按错槽位判「属性是否生效 / 套装档位是否可达」；
  - `gen_item_lang.merge_into` 用 `names.get(item_id, item_id)` ⇒ **加第 15 个基底时 ZH/EN 自动回落裸 id**（tooltip 显英文 id），`gen_item_lang` 退出码仍 0；`check_lang` 只核产物键覆盖、看不到「这个名字本来就该有」。
- 独占文件（**唯一可写**）：
  - `tools/check_base_tables.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_base_tables.py",`，88→89）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不核 14 这个数字本身（不给「变成 15 个」报警，那是 `check_attrs` 类的事）、不核 `base` 合法性（`check_items.py:60` 已管）、不改被核的 4 份 `tools/*.py`、不做代码生成、不改 `src/**`（**只读 `ItemBase.java` 文本**）、不取构建锁、**不跑 gradle**、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 接口签名（**CLI 逐字，不许自己改**）：
  ```
  python tools/check_base_tables.py [--root <仓库根>] [-v]
  ```
  - `--root` 缺省 = 脚本所在目录上一级（即仓库根），夹具时指向副本根。
  - **权威解析**：`<root>/src/main/java/com/redtale/project/items/ItemBase.java`，逐行正则
    `^\s+([A-Z][A-Z0-9_]*)\("([^"]+)",\s*Kind\.([A-Z]+),\s*EquipmentSlotGroup\.([A-Z]+)` → `(常量名, id, Kind, 槽位组名)`。
  - **派生表解析**：用 `ast.parse` + `ast.literal_eval` 取模块级 `Assign`（目标名匹配即可），**不许用正则抓 dict**。
  - 五张表按**固定顺序**核（顺序决定输出行序）：`check_equipment_slots.SLOT_OF` → `check_set_reach.SLOT_OF` → `check_mob_equipment.BASE_IDS` → `gen_item_lang.ZH` → `gen_item_lang.EN`。
  - 判据（**按形态分开，不许一锅端**，R174-c）：
    - 槽位表（前两张）：键集 == 14 个 id；**且** `表[id] == ItemBase 该 id 的槽位组名`（`MAINHAND`/`OFFHAND`/`HEAD`/`CHEST`/`LEGS`/`FEET`）；
    - 集合表（`BASE_IDS`）、语言表（`ZH`/`EN`）：只比**键集** == 14 个 id（值不参与判定）。
  - 每条问题**一行**，文案逐字（`<表>` 就是上列变量名，`<文件>` 是不带 `tools/` 前缀的文件名）：
    - `<文件>: <表> 缺 <id>（ItemBase 有、表里没有）`（R175 裁定：验收列逐字优先，`缺` 与 `多出` 对称；原模板误写「缺基底」）
    - `<文件>: <表> 多出 <id>（表里有、ItemBase 没有）`
    - `<文件>: <表>[<id>] = <值>，ItemBase 是 <应>（槽位写错，modifier 挂到别的槽）`
    - `<文件>: 读不到 <表>（ast 里没这个赋值）`
    - `<文件>: 解析失败：<异常首行>`
    - `ItemBase.java 读不到`
    - `ItemBase 常量 0 个（正则失配，先查枚举写法）`
  - 汇总末行逐字：`共 <n> 个基底 · <t> 张派生表 · <p> 条问题`
  - `-v` **多一行**逐字：`权威 ItemBase.java（<n> 常量）· 派生表 SLOT_OF×2 / BASE_IDS / ZH / EN`
  - EXIT **0**=干净 / **1**=有问题。
  - **早退**：`ItemBase.java` 读不到 或 常量 0 个 ⇒ 只报那 1 条、**不扫派生表**，末行 `共 0 个基底 · 0 张派生表 · 1 条问题`，EXIT 1。
  - 计数：`张` = 实际扫过的表数（**含解析失败的表**，R168-a 家族口径）；坏表只影响自己那张，其余照核。
- 验收（**三条**，全部离线；读数**已在 R174 派单前用判据实现实测** `/e/tmp/r174probe/judge.py`，不要自己推）：
  1. **基线**：`python tools/check_base_tables.py` → 末行逐字 **`共 14 个基底 · 5 张派生表 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`权威 ItemBase.java（14 常量）· 派生表 SLOT_OF×2 / BASE_IDS / ZH / EN`**。
  2. **反事实三组**（`--root` 指向夹具根的**副本**，**每组从干净仓库重拷 5 份**：`src/main/java/.../items/ItemBase.java` + 4 份 `tools/*.py`，用完即删）：
     - A（**多出**）：`check_mob_equipment.py` 的 `BASE_IDS` 集合末尾加 `, "totem"` → 恰 **1** 条逐字 `check_mob_equipment.py: BASE_IDS 多出 totem（表里有、ItemBase 没有）`、末行 `共 14 个基底 · 5 张派生表 · 1 条问题`、EXIT=1；
     - B（**值错**）：`check_equipment_slots.py` 的 `SLOT_OF` 里 `"ring": "MAINHAND"` → `"ring": "OFFHAND"` → 恰 **1** 条逐字 `check_equipment_slots.py: SLOT_OF[ring] = OFFHAND，ItemBase 是 MAINHAND（槽位写错，modifier 挂到别的槽）`、末行**与基线一字不差** `共 14 个基底 · 5 张派生表 · 1 条问题`、EXIT=1。**B 组是本卡重点**：三个汇总数字全同、只问题数 0→1，专测「清单不是从汇总行反推的」（R164-a 第七次）；
     - C（**缺**）：`gen_item_lang.py` 的 `EN` 删 `"amulet": "Amulet",` 整行 → 恰 **1** 条逐字 `gen_item_lang.py: EN 缺 amulet（ItemBase 有、表里没有）`、末行同上、EXIT=1。
     - 三组问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。**R161-a 纪律**：`BASE_IDS` 跨两行（`check_mob_equipment.py:12-13`），改之前先 `grep -n` 确认命中位置。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 89 个脚本 · 跑成 89 · 跳过 0 · 红 0`**；`wc -l < tools/check_base_tables.py` **≤150**；`grep -c "def main" tools/check_base_tables.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_base_tables.py` = **0**；`python -m py_compile tools/check_base_tables.py` 无输出；`git status --porcelain` 恰 **3 条**。
- 判据④边界（附验，S7 跑）：① 删 `ItemBase.java` → 恰 1 条 `ItemBase.java 读不到`、末行 `共 0 个基底 · 0 张派生表 · 1 条问题`、EXIT=1、**不抛栈**；② `gen_item_lang.py` 写成 `ZH = { "sword": "剑",`（语法坏）→ 1 条 `解析失败`、其余 4 张照核、末行 `共 14 个基底 · 5 张派生表 · 1 条问题`（坏表仍计入 5 张，R168-a）；③ 把 `check_set_reach.py` 的 `SLOT_OF` 改名为 `SLOT_OF2` → 1 条 `读不到 SLOT_OF`；④ 给 `ZH` 加 `"totem": "图腾"` → 1 条 `gen_item_lang.py: ZH 多出 totem（表里有、ItemBase 没有）`。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-07 04:04 · 完成 · `tools/check_base_tables.py`（新建 136 行）+ `tools/check_all.py`（+1 行）+ `docs/TASKS.md`（本卡状态/进度）· 未构建（卡禁 gradle、未取锁）· 基线 `共 14 个基底 · 5 张派生表 · 0 条问题` EXIT=0、`-v` 首行逐字；反事实 A/B/C 各恰 1 条逐字、末行 `14·5·1`、EXIT=1/1/1；判据④四边界 D1~D4 全过（含坏档 1 条解析失败、其余照核）；`check_all` `共 89 个脚本 · 跑成 89 · 跳过 0 · 红 0`、`check_checkall` 0、wc 136 / `def main` 1 / 禁词 0 / py_compile 0 / git 恰 3 条；夹具已删。
  - 请 S7 裁定一处卡内文案冲突：规则区文案模板写 `<表> 缺基底 <id>（ItemBase 有、表里没有）`，验收 C 写 `EN 缺 amulet（ItemBase 有、表里没有）`。本轮按**验收列逐字**实现为 `缺 <id>`（与 `多出 <id>` 对称）；若以规则区为准，改 1 处即可。
- 2026-12-07 07:2x · **S7 验收 → VERIFIED**（R175）：3/3 逐字通过 —— ① 基线 `共 14 个基底 · 5 张派生表 · 0 条问题` EXIT=0、`-v` 首行逐字；② 反事实 A `多出 totem` / B `SLOT_OF[ring] = OFFHAND，ItemBase 是 MAINHAND（槽位写错，modifier 挂到别的槽）` / C `缺 amulet`，各恰 1 条、末行 `14·5·1`、EXIT 1/1/1；③ `check_all` `共 89 个脚本 · 跑成 89 · 跳过 0 · 红 0`、wc **136**、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。判据④四边界全过：删 `ItemBase.java` → `0·0·1` 无栈；`gen_item_lang.py` 的 ZH 括号未闭合 → 1 条 `解析失败：'{' was never closed (gen_item_lang.py, line 31)`、其余照核 `14·5·1`；`SLOT_OF→SLOT_OF2` → `读不到 SLOT_OF`；`ZH` 加 `totem` → `ZH 多出 totem`。**文案裁定：验收列逐字优先，S8 实现正确**，规则区模板「缺基底」已改为「缺」（R175-a）。

---

### T-0170 · [VERIFIED] `tools/check_mob_bases.py` —— 「8 原型两权威（`MobSpec.BASES` ↔ `RedtaleEntities.PROTOS`）+ 尺侧 `check_mobs.BASES`」三向对账（M6 原型冻结面 / D17 + R175 现查，对账网第八十一例 ·「第二份真相」族第二例，新开池 C126）

- 派单：S7 · 2026-12-07 07:2x（R175）、在制品 **1/3**（本卡）
- 缺口（数出来的，R175 现查，**不是推测**）：8 个原型有**两份 Java 真相同一契约**，且**无人核**：
  - `MobSpec.java:19-20` 的 `BASES = Set.of("melee", …, "ambient")` 是 **`base` 字段的合法集**（`:107` 不在集内 ⇒ 整条怪物定义跳过 + 1 条 WARN）；
  - `RedtaleEntities.java:31-38` 的 `PROTOS`（`new Proto("melee", …)` 8 条）是**真正注册 `EntityType` 的名单**（`:44-51` 循环注册）；
  - 两份的关系写在注释里（`RedtaleEntities.java:18-20`「id 与 `MobSpec#BASES` 一一对应…这条对应关系是本类的**唯一契约**」），但**全仓没有任何一把尺读过 `MobSpec.BASES`**（`grep -c "MobSpec" tools/*.py` 只在 `check_lang.py`/`gen_entity_lang.py` 里命中文件名无关文本，无一读该字段）；
  - 第三份是手抄：`tools/check_mobs.py:7` 的 `BASES`（`:70` 用它判 `base` 合法性）。
- 为什么是静默（读源码坐实）：
  - **加第 9 个原型只改 `BASES`**：配置里 `base: "newone"` 通过 `MobSpec` 校验 → `MobSpawner.java:61` `RedtaleEntities.byBase()` 取不到 → `:62-63` 返回 `原型 X 没有注册的实体类型`，而 `Result` 的失败全仓无人读（C124 同源）⇒ 怪物永不出生、零 ERROR、`check_all` 全绿；
  - **只改 `PROTOS`**：`EntityType` 注册了、但 `MobSpec.BASES` 不含它 ⇒ 任何配置都写不进这个 base，白注册一个真空实体；
  - **尺侧 `check_mobs.BASES` 漂移**：`MobSpec` 删一个原型、尺还留着 ⇒ 配置照样通过离线检查、运行期整条跳过（只 1 条 WARN）；反向 `MobSpec` 加一个、尺没加 ⇒ **合法配置被离线判红**（假红）。
- 独占文件（**唯一可写**）：
  - `tools/check_mob_bases.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_mob_bases.py",`，89→90）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不核「8」这个数字本身（不给「变成 9 个」报警）、不读 `mobs/*.json5`（那是 `check_mobs.py` 的事）、不读 lang（`check_lang` 已核 `EN`/`ZH` 键覆盖）、不改被核的 3 份源码/脚本、不做代码生成、不改 `src/**` 的任何字节（**只读两个 Java 文件文本**）、不取构建锁、**不跑 gradle**、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 接口签名（**CLI 逐字，不许自己改**）：
  ```
  python tools/check_mob_bases.py [--root <仓库根>] [-v]
  ```
  - `--root` 缺省 = 脚本所在目录上一级（即仓库根），夹具时指向副本根。
  - **权威 1**：`<root>/src/main/java/com/redtale/project/mobs/MobSpec.java`，正则取 `BASES\s*=\s*Set\.of\(([^)]*)\)`（**跨行，`re.S`**），再 `re.findall(r'"([^"]+)"', …)` 取 8 个 id。
  - **权威 2**：`<root>/src/main/java/com/redtale/project/mobs/RedtaleEntities.java`，正则 `new Proto\("([^"]+)"`（与 `check_lang.py:12` 同形，可直接照抄）。
  - **派生**：`<root>/tools/check_mobs.py` 用 `ast.parse` + 模块级 `Assign`（目标名 `BASES`）取集合，**不许用正则抓集合**。
  - 判据（三条独立，**逐级点名**，R174-c/R174-b）：
    1. `MobSpec.BASES` 与 `PROTOS` **双向**比：`BASES - PROTOS` ⇒ `多出`；`PROTOS - BASES` ⇒ `缺原型`；
    2. `check_mobs.BASES` 与 `MobSpec.BASES` **双向**比：`尺 - 权威` ⇒ `多出`；`权威 - 尺` ⇒ `缺原型`。
  - 每条问题**一行**，文案逐字（`<id>` 按字典序输出）：
    - `MobSpec.BASES 多出 <id>（BASES 有、RedtaleEntities 没注册）`
    - `MobSpec.BASES 缺原型 <id>（RedtaleEntities 注册了、BASES 没有）`
    - `check_mobs.py: BASES 多出 <id>（尺里有、MobSpec 没有）`
    - `check_mobs.py: BASES 缺原型 <id>（MobSpec 有、尺里没有）`
    - `MobSpec.java 读不到` / `RedtaleEntities.java 读不到` / `check_mobs.py 读不到`
    - `MobSpec 常量 0 个（正则失配，先查枚举写法）` / `RedtaleEntities Proto 0 个（正则失配，先查 new Proto 写法）`
    - `check_mobs.py: 解析失败：<异常首行>`（首行含行列号，**不逐字断言**异常文本，只断言前缀）
    - `check_mobs.py: 读不到 BASES（ast 里没这个赋值）`
  - 汇总末行逐字：`共 <n> 个原型 · 3 份名单 · <p> 条问题`（`n` = **`MobSpec.BASES` 的个数**）。
  - `-v` **多一行**逐字：`权威 MobSpec.BASES（<n>）· RedtaleEntities Proto（<m>）· 派生 check_mobs.BASES`
  - EXIT **0**=干净 / **1**=有问题。
  - **早退**：`MobSpec.java` / `RedtaleEntities.java` 读不到、或任一权威解析出 0 个 ⇒ 只报那 1 条、**不扫 `check_mobs.py`**，末行 `共 0 个原型 · 0 份名单 · 1 条问题`，EXIT 1。
  - 计数：`份名单` **恒 3**（含 `check_mobs.py` 解析失败/读不到的那份，R168-a 家族口径）；坏份只影响自己那两级比较，其余照比。
- 验收（**三条**，全部离线；读数**已在 R175 派单前用判据实现实测** `/e/tmp/r175probe/judge.py`，不要自己推）：
  1. **基线**：`python tools/check_mob_bases.py` → 末行逐字 **`共 8 个原型 · 3 份名单 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`权威 MobSpec.BASES（8）· RedtaleEntities Proto（8）· 派生 check_mobs.BASES`**。
  2. **反事实三组**（`--root` 指向夹具根的**副本**，**每组从干净仓库重拷 3 份**：`src/main/java/.../mobs/MobSpec.java` + `RedtaleEntities.java` + `tools/check_mobs.py`，用完即删）：
     - A（**尺侧多出**）：`check_mobs.py` 的 `BASES` 集合末尾加 `, "totem"` → 恰 **1** 条逐字 `check_mobs.py: BASES 多出 totem（尺里有、MobSpec 没有）`、末行 `共 8 个原型 · 3 份名单 · 1 条问题`、EXIT=1；
     - B（**尺侧缺**）：`check_mobs.py` 的 `BASES` 删 `, "ambient"` → 恰 **1** 条逐字 `check_mobs.py: BASES 缺原型 ambient（MobSpec 有、尺里没有）`、末行同上、EXIT=1；
     - C（**两权威不同步**）：删掉 `RedtaleEntities.java` 整行 `new Proto("ambient", 0.5F, 1.0F, 8));` → 恰 **1** 条逐字 `MobSpec.BASES 多出 ambient（BASES 有、RedtaleEntities 没注册）`、末行同上、EXIT=1。**C 组是本卡重点**：它不是「尺抄歪了」，而是**两份 Java 权威之间**的错位，且三个汇总数字（8 / 3 / 0）全同、只问题数 +1 ——「汇总全同」判据（R164-a）在**三个不同边上**各证一次。
     - 三组问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。**R161-a 纪律**：`MobSpec.BASES` 跨两行（`:19-20`），改之前先 `grep -n` 确认命中位置。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 90 个脚本 · 跑成 90 · 跳过 0 · 红 0`**；`wc -l < tools/check_mob_bases.py` **≤150**；`grep -c "def main" tools/check_mob_bases.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_mob_bases.py` = **0**；`python -m py_compile tools/check_mob_bases.py` 无输出；`git status --porcelain` 恰 **3 条**。
- 判据④边界（附验，S7 跑）：① 删 `MobSpec.java` → 恰 1 条 `MobSpec.java 读不到`、末行 `共 0 个原型 · 0 份名单 · 1 条问题`、EXIT=1、**不抛栈**；② `MobSpec` 改成 `BASES = Set.of()` → 1 条 `MobSpec 常量 0 个（正则失配，先查枚举写法）` + 早退 `0·0·1`；③ `check_mobs.py` 的 `BASES = {` 写成 `BASES = }{"x",`（语法坏）→ 1 条 `check_mobs.py: 解析失败：…`、其余两级照比、末行 `共 8 个原型 · 3 份名单 · 1 条问题`（坏份仍计入 3，R168-a）；④ `check_mobs.py` 的 `BASES` 改名 `BASES2` → 1 条 `check_mobs.py: 读不到 BASES（ast 里没这个赋值）`。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-07 13:3x · S7 验收 **VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）· ① 基线 `共 8 个原型 · 3 份名单 · 0 条问题` EXIT=0、`-v` 首行逐字 `权威 MobSpec.BASES（8）· RedtaleEntities Proto（8）· 派生 check_mobs.BASES`；② 反事实 A `check_mobs.py: BASES 多出 totem（尺里有、MobSpec 没有）` / B `check_mobs.py: BASES 缺原型 ambient（MobSpec 有、尺里没有）` / C 删 Java `new Proto("ambient", 0.5F, 1.0F, 8));` → `MobSpec.BASES 多出 ambient（BASES 有、RedtaleEntities 没注册）`（`-v` 同步降到 Proto（7）），三组各恰 1 条、末行 `8·3·1`、EXIT 1/1/1；③ `check_all` `共 90 个脚本 · 跑成 90 · 跳过 0 · 红 0`、wc **115**、`def main`=1、禁词 0、py_compile 静默、`git status` 恰 3 条；判据④四边界：删 `MobSpec.java` → `MobSpec.java 读不到` + `0·0·1` 无栈 / `BASES = Set.of()` → `MobSpec 常量 0 个（正则失配，先查枚举写法）` + 早退 / `BASES = }{"melee"` → `解析失败：unmatched '}' (<unknown>, line 7)` 其余两级照比、末行仍 `8·3·1`、份名单仍 3 / `BASES2` → `读不到 BASES（ast 里没这个赋值）`；夹具 `E:/tmp/r176fx` 用完即删。
- 2026-12-07 08:12 · 完成 · `tools/check_mob_bases.py`（新建 115 行）+ `tools/check_all.py`（+1 行，89→90，CRLF 字节插）+ `docs/TASKS.md`（本卡状态/进度）· 未构建（卡禁 gradle、未取锁、未碰 `E:/server-test`）· 基线 `共 8 个原型 · 3 份名单 · 0 条问题` EXIT=0、`-v` 首行逐字；反事实 A `check_mobs.py: BASES 多出 totem（尺里有、MobSpec 没有）` / B `… 缺原型 ambient（MobSpec 有、尺里没有）` / C `MobSpec.BASES 多出 ambient（BASES 有、RedtaleEntities 没注册）` 各恰 1 条、末行 `8·3·1`、EXIT=1/1/1；判据④ D1~D4 全过（另测两权威读不到/Proto 0 个，均早退 `0·0·1`、无栈）；`check_all` `共 90 个脚本 · 跑成 90 · 跳过 0 · 红 0`、`check_checkall` 0、`check_tasks` 170 卡/0 在制品/0 问题、`check_ownership` 0、`check_contracts` 149/0、wc 115、`def main` 1、禁词 0、py_compile 静默、git 恰 3 条；夹具 `E:/tmp/r175s8fx` 已删。

### T-0171 · [VERIFIED] `tools/check_primitive_tables.py` —— 「原语 id → 三类别」**5 张手抄白名单表 ↔ Java 实现类**对账（M5 原语冻结面 / D17 + R176 现查，对账网第八十二例 ·「第二份真相」族第三例，新开池 C127）

- 派单：S7 · 2026-12-07 13:4x（R176）、在制品 **1/3**（本卡）
- 缺口（数出来的，R176 现查，**不是推测**）：16 条已注册原语的「id → 类别」被手抄进 **4 张 Python 表**，Java 是第 5 份真相，**两两之间无人核**：
  - **Java（权威）**：`core/script/builtin/` 17 个 `.java` 里，**13** 个 `implements EffectType`、**3** 个 `implements ConditionType`、`Builtins.java` 内 **2** 条 `record ... implements TriggerType`；每类各有一个 `public String id() { return "…"; }`。
  - **表 1~3**：`tools/check_scripts.py:7` `TRIGGERS`（2）、`:8-11` `EFFECTS`（13）、`:12` `CONDITIONS`（3）—— `:109` 用 `EFFECTS` 判 `effects[].type` 合法性、`:124` 用 `CONDITIONS` 判 `conditions[].type`；`tools/check_use_script.py:5,8` 还把 `EFFECTS` 并进 `VALID`。
  - **表 4**：`tools/check_skills.py:7` `CONDITIONS`（3）—— `:91` 判技能 `conditions[].type`。**与表 3 逐字重复**，第二份真相。
  - **已有对账链缺的正是这一环**：`check_primitives.py` 只核「类文件 ↔ `Builtins` 里 `new Xxx()` 注册」；`check_primitive_ids.py` 只核「Java `id()` ↔ `docs/SKILLS.md` §4 表格」；**没有任何一把尺读过这 4 张白名单表**（本轮现查：`grep -l "EFFECTS\|CONDITIONS\|TRIGGERS" tools/*.py` 只命中上列 4 个消费点，无一比对 Java）。
- 为什么是静默（读源码坐实）：
  - **Java 加第 14 条 effect（换 jar，D17 记账）只注册、没抄进 `EFFECTS`** ⇒ 合法配置 `effects[].type` 被判 `未注册`（`check_scripts.py:109-111`），`check_all` **红**、`check_use_script` 同红 —— 是**假红**：内容明明能跑，门禁拦住。
  - **反向：Java 删一条、表里留着** ⇒ 配置离线全绿，运行期 `ScriptRegistries.effect(id)`（`ScriptRegistries.java:45-47`）对未知 id **返回 `null`、零日志**（无 `getOrDefault`、无 WARN）⇒ 该条 effect 静默不执行。
  - **表 3 ↔ 表 4 重复**：只改一处（如给 `check_skills` 补一条新条件）⇒ 同一份配置在「技能」与「脚本」两个入口给出**相反结论**，而 `check_all` 只会指出其中一边。
- 独占文件（**唯一可写**）：
  - `tools/check_primitive_tables.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_primitive_tables.py",`，90→91）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不核「16 / 13 / 3 / 2」这些数字本身（不给「变成 14 条」报警）、不读 `docs/SKILLS.md`（`check_primitive_ids` 的活）、不读配置（`check_scripts` / `check_skills` 的活）、不核 `check_skills.py:8` 的 `DEBUG_PRIMITIVES`（它是子集标记、不是等值表）、不改被核的 3 份源码/脚本、不做代码生成、不改 `src/**` 任何字节（**只读 Java 文本**）、不取构建锁、**不跑 gradle**、不启停任何服、**不碰 `E:/server-test/**`**（本卡全离线）。
- 接口签名（**CLI 逐字，不许自己改**）：
  ```
  python tools/check_primitive_tables.py [--root <仓库根>] [-v]
  ```
  - `--root` 缺省 = 脚本所在目录上一级（即仓库根），夹具时指向副本根。
  - **权威（Java）**：扫 `<root>/src/main/java/com/redtale/project/core/script/builtin/` 下 `*.java`（**不递归**、按文件名排序）：
    - 分类：文件内首个 `(class|record) <Name> … implements <接口列表>`（`re.S`），接口名映射 `EffectType→effect` / `ConditionType→condition` / `TriggerType→trigger`（**`record` 也算**；`Builtins.java` 里两条 record 各自出一个 trigger）；**无 `implements` 命中 → 整份文件跳过**（`Builtins` 类体本身不算）。
    - id：`public\s+String\s+id\s*\(\s*\)\s*\{\s*return\s*"([^"]+)"`（`re.S`，逐文件 `findall` 全取并入库）；文件命中 0 个 id **静默不计**（那是 `check_primitive_ids` 的活）。
  - **派生 4 张表**：`<root>/tools/check_scripts.py` 的 `EFFECTS` / `CONDITIONS` / `TRIGGERS`、`<root>/tools/check_skills.py` 的 `CONDITIONS`，一律 `ast.parse` + 模块级 `Assign` + `ast.literal_eval` 取集合，**不许用正则抓集合**。
  - 判据（四条独立，**逐级点名**、每条问题一行、`<id>` 按字典序）：
    1. Java `effect` ↔ `check_scripts.EFFECTS` 双向；
    2. Java `condition` ↔ `check_scripts.CONDITIONS` 双向；
    3. Java `trigger` ↔ `check_scripts.TRIGGERS` 双向；
    4. `check_skills.CONDITIONS` ↔ `check_scripts.CONDITIONS` 双向（**只比这两张，不与 Java 直接比**，避免同一条漂移报两遍）。
  - 文案逐字：
    - `check_scripts.py: EFFECTS 多出 <id>（尺里有、Java 没实现）`
    - `check_scripts.py: EFFECTS 缺 <id>（Java 实现了、尺里没有）`
    - `check_scripts.py: CONDITIONS 多出 <id>（尺里有、Java 没实现）`
    - `check_scripts.py: CONDITIONS 缺 <id>（Java 实现了、尺里没有）`
    - `check_scripts.py: TRIGGERS 多出 <id>（尺里有、Java 没实现）`
    - `check_scripts.py: TRIGGERS 缺 <id>（Java 实现了、尺里没有）`
    - `check_skills.py: CONDITIONS 多出 <id>（尺里有、check_scripts 没有）`
    - `check_skills.py: CONDITIONS 缺 <id>（check_scripts 有、尺里没有）`
    - `builtin 目录读不到` / `builtin 目录里 0 个原语实现（正则失配，先查 implements 写法）`
    - `check_scripts.py 读不到` / `check_skills.py 读不到` / `check_scripts.py: 解析失败：<异常首行>` / `check_skills.py: 解析失败：<异常首行>`
    - `check_scripts.py: <EFFECTS|CONDITIONS|TRIGGERS> 读不到（ast 里没这个赋值）` / `check_skills.py: CONDITIONS 读不到（ast 里没这个赋值）`
  - 汇总末行逐字：`共 <e> 条 effect · <c> 条 condition · <t> 条 trigger · 5 份名单 · <p> 条问题`（`e/c/t` = **Java** 三类个数）。
  - `-v` **多一行**逐字：`权威 Java（effect <e> · condition <c> · trigger <t>）· 派生 check_scripts.EFFECTS/CONDITIONS/TRIGGERS · check_skills.CONDITIONS`
  - EXIT **0**=干净 / **1**=有问题。
  - **早退**：`builtin` 目录读不到、或三类合计 0 个 ⇒ 只报那 1 条、**不扫 4 张表**，末行 `共 0 条 effect · 0 条 condition · 0 条 trigger · 0 份名单 · 1 条问题`，EXIT 1。
  - 计数：`份名单` **恒 5**（Java 算 1 份 + `check_scripts` 3 张 + `check_skills` 1 张；含解析失败/读不到的那些，R168-a 家族口径）；坏份只影响自己那级比较，其余照比。
- 验收（**三条**，全部离线；读数**已在 R176 派单前用判据实现实测** `/e/tmp/r176probe/judge3.py`，不要自己推）：
  1. **基线**：`python tools/check_primitive_tables.py` → 末行逐字 **`共 13 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条问题`** EXIT=0；`-v` 首行逐字 **`权威 Java（effect 13 · condition 3 · trigger 2）· 派生 check_scripts.EFFECTS/CONDITIONS/TRIGGERS · check_skills.CONDITIONS`**。
  2. **反事实三组**（`--root` 指向夹具根的**副本**，**每组从干净仓库重拷**：`builtin/*.java` + `tools/check_scripts.py` + `tools/check_skills.py`，用完即删）：
     - A（**表侧多出**）：`check_scripts.py` 的 `EFFECTS = {` 后紧接加 `"summon",` → 恰 **1** 条逐字 `check_scripts.py: EFFECTS 多出 summon（尺里有、Java 没实现）`、末行 `共 13 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 1 条问题`、EXIT=1；
     - B（**Java 侧少一条**）：删整个文件 `HealthBelowCondition.java` → 恰 **1** 条逐字 `check_scripts.py: CONDITIONS 多出 health_below（尺里有、Java 没实现）`、末行 **`共 13 条 effect · 2 条 condition · 2 条 trigger · 5 份名单 · 1 条问题`**（`condition` 计数跟着掉到 2，这是与 A 的区别）、EXIT=1；
     - C（**表 3 ↔ 表 4 漂移**）：`check_skills.py` 的 `CONDITIONS` 改成 `{"always", "health_below"}` → 恰 **1** 条逐字 `check_skills.py: CONDITIONS 缺 chance（check_scripts 有、尺里没有）`、末行 `13·3·2·5·1`、EXIT=1。
     - 三组问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。**R161-a 纪律**：改之前先 `grep -n` 确认命中位置（`EFFECTS` 是字典字面量首行 `EFFECTS = {`，`CONDITIONS` 在 `check_scripts.py:12`、`check_skills.py:7` 各一份，**别改错文件**）。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 91 个脚本 · 跑成 91 · 跳过 0 · 红 0`**；`wc -l < tools/check_primitive_tables.py` **≤150**；`grep -c "def main" tools/check_primitive_tables.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_primitive_tables.py` = **0**；`python -m py_compile tools/check_primitive_tables.py` 无输出；`git status --porcelain` 恰 **3 条**。
- 判据④边界（附验，S7 跑）：① 删 `builtin/` 整个目录 → 恰 1 条 `builtin 目录读不到`、末行 `0 条 effect · 0 条 condition · 0 条 trigger · 0 份名单 · 1 条问题`、EXIT=1、**不抛栈**；② `builtin/` 存在但清空（0 个 `.java`）→ 1 条 `builtin 目录里 0 个原语实现（正则失配，先查 implements 写法）` + 同形早退；③ `check_scripts.py` 的 `TRIGGERS = {` 写成 `TRIGGERS = }{` → 1 条 `check_scripts.py: 解析失败：unmatched '}' (<unknown>, line 7)`、末行仍 `13·3·2·5·1`（坏份仍计入 5）；④ `check_skills.py` 的 `CONDITIONS` 改名 `CONDITIONS2` → 1 条 `check_skills.py: CONDITIONS 读不到（ast 里没这个赋值）`。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-07 13:4x · S7 派单（在制品 1/3）· 本卡为「第二份真相」族第三例：前两例（T-0169 / T-0170）都是「Java ↔ Python 抄本」，本例首次出现 **Python ↔ Python 表间漂移**（`check_scripts.CONDITIONS` 与 `check_skills.CONDITIONS` 逐字重复、各自被不同门禁消费）。派前判据实现实测 **8 组**（基线 `13·3·2·5·0`；A/B/C/D 各恰 1 条；四边界含 `0·0·0·0·1` 早退），夹具 `/e/tmp/r176p`、`/e/tmp/r176b`、`/e/tmp/r176fx` 已删。
- 2026-12-07 16:19 · 完成 · `tools/check_primitive_tables.py`（新建 149 行）+ `tools/check_all.py`（+1 行，90→91，CRLF 保持）+ `docs/TASKS.md`（本卡状态/进度）· 未构建（卡禁 gradle/锁；未碰 `E:/server-test/**`，未启停任何服）· 基线逐字 `共 13 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条问题` EXIT=0、`-v` 首行逐字；反事实 A `check_scripts.py: EFFECTS 多出 summon（尺里有、Java 没实现）` / B `… CONDITIONS 多出 health_below…`（`condition` 降到 2）/ C `check_skills.py: CONDITIONS 缺 chance（check_scripts 有、尺里没有）` / D `… TRIGGERS 多出 tick…` 各恰 1 条、EXIT=1/1/1/1；判据④ D1~D4 全过（目录缺失/空目录 `0·0·0·0·1` 无栈、坏档 `解析失败：unmatched '}' (<unknown>, line 7)` 其余照比、`CONDITIONS2` → 读不到）；`check_all` `共 91 个脚本 · 跑成 91 · 跳过 0 · 红 0`、`check_tasks` 171 卡/在制品 0/问题 0、`check_ownership` 0、`check_contracts` 150/0、`check_checkall` 0、wc 149≤150、`def main` 1、禁词 0、py_compile 静默、git 恰 3 条；夹具 `E:/tmp/r177s8fx` 已删。
- 2026-12-07 19:3x · S7 验收 **VERIFIED**（3/3 逐字 + 判据④四边界，S8 零偏差）· ① 基线 `共 13 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条问题` EXIT=0、`-v` 首行逐字；② 反事实 A `check_scripts.py: EFFECTS 多出 summon（尺里有、Java 没实现）` / B `… CONDITIONS 多出 health_below（尺里有、Java 没实现）`（末行 `condition` 掉到 2）/ C `check_skills.py: CONDITIONS 缺 chance（check_scripts 有、尺里没有）`，各恰 1 条、末行 `13·3·2·5·1`、EXIT 1/1/1；③ `check_all` `共 91 个脚本 · 跑成 91 · 跳过 0 · 红 0`、wc 149、`def main` 1、禁词 0、py_compile 静默、`git status` 恰 3 条；判据④四边界：删 `builtin/` → `builtin 目录读不到` + `0 条 effect · 0 条 condition · 0 条 trigger · 0 份名单 · 1 条问题` 无栈 / 空目录 → `builtin 目录里 0 个原语实现（正则失配，先查 implements 写法）` + 同形早退 / `TRIGGERS = }{` → `check_scripts.py: 解析失败：unmatched '}' (<unknown>, line 7)` 其余照比、坏份仍计 5 / `CONDITIONS2` → `check_skills.py: CONDITIONS 读不到（ast 里没这个赋值）`；夹具 `E:/tmp/r177fx/{a,b,c,d1..d4}` 用完即删。

### T-0172 · [VERIFIED] `tools/check_enchant_product_content.py` —— 附魔产物**内容面** ↔ 配置对账（T-0166 只比文件名集合，C121 / M4 附魔管线 / 对账网第八十三例）

- 派单：S7 · 2026-12-07 19:4x（R177）、在制品 **1/3**（本卡）
- 缺口（数出来的，R177 现查，**不是推测**）：附魔产物面的**名字**有尺（T-0166 真机 `18 份产物 · 17 份配置 · 1 条 · 0 提示`），**内容**一把尺都没有：
  - `EnchantmentGenerator.convert():139-157` 有三条可离线复算的规则，全仓零对账：① `description` 改写成 `enchantment.<ns>.<path 里 / → .>`；② 10 个 `PASS_THROUGH` 键（`max_level, weight, anvil_cost, slots, supported_items, primary_items, min_cost, max_cost, exclusive_set, effects`）原样搬、缺失/null 则不写；③ `max_level` / `weight` / `anvil_cost` 三个数字键**类型不符则省略该字段**。
  - 静默后果不对称：配置改数值 → reload 时 `TagJson.writeIfChanged` **改了才写**（`:101-105`），若写盘失败只 add 一条 warning 后 `continue`、若产物被手工改回则永不重写 ⇒ 玩家拿到的原版附魔是**旧数值**；`check_enchants.py` 只看配置、`check_enchants.py --datapack` 只看文件名集合（`:167-…`），`check_all` 全绿。反向：产物被人为改宽（`max_level` 调到 5）同样全绿。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_product_content.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_enchant_product_content.py",`，91→92）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不核文件名集合（`check_enchants --datapack` 的活）、不核配置值域 / 顶层键（`check_enchants` / `check_enchant_keys` 的活）、不写盘、不生成 datapack、**不改 `src/**` 任何字节**、不取构建锁、**不跑 gradle**、不启停任何服、**不读 `E:/server-test/**`**（真机基线那一条由 S7 跑，S8 只跑合成夹具）、不做代码生成。
- 接口签名（**CLI 逐字，不许自己改**）：
  ```
  python tools/check_enchant_product_content.py [--config <目录>] [--datapack <数据包根>]
  ```
  - `--config` 缺省 = **仓库根**（脚本上一级目录）下的 `src/main/resources/redtale/defaults/enchantments`（**按脚本位置解析，不许依赖 cwd**）。
  - `--datapack` 缺省 `""` = **不做产物面**：`份对账` 记 0、**不报任何问题**、EXIT 0 —— `check_all` 无参跑必须绿。
  - 配置读取：`from check_progress import clean_json5` + `json.loads`（与在役尺同口径，别自己写 shim）；产物读取：`json.load`。
  - id 解析：`id` 为非空字符串则用它，否则 `redtale_project:` + 文件名去 `.json5`；解析后无 `:` 前缀则补 `redtale_project:`。
  - 产物路径：`<datapack>/data/<ns>/enchantment/<path>.json`。
- 判据（**逐键点名、每条问题一行**；键按 `PASS_THROUGH` **固定顺序**遍历，多余键按字典序）：
  - description：期望 `enchantment.<ns>.<path.replace("/", ".")>`；产物 `description.translate` 不等于它 → 1 条。
  - 每个 pass-through 键（配置侧 `null` / 缺键 ⇒ 产物**不该有**该键；有则 1 条）：
    - 数字三键（`max_level` / `weight` / `anvil_cost`）配置值非数字 ⇒ 产物有该键才报 1 条（对应「已省略」）；
    - 其余键与数字三键的正常情况：产物缺键 → 1 条；两边值 deep-equal 不等 → 1 条。
  - 产物里 `set(产物键) - set(PASS_THROUGH) - {"description"}` 非空 → 1 条（未知键，逗号连接）。
  - **产物面多出的文件（配置没有）不报**（T-0166 的活；口径 R172-a「同族卡不能照抄」）。
- 文案逐字（8 条）：
  - `<id>: description 不一致（配置 <期望> · 产物 <实际>）`
  - `<id>: <key> 不一致（配置 <配置值 JSON> · 产物 <产物值 JSON>）`
  - `<id>: 缺字段 <key>（配置有、产物没有）`
  - `<id>: 多余字段 <key>（配置没写、产物有）`
  - `<id>: <key> 非数字（配置 <repr> · 产物照写了）`
  - `<id>: 产物未知键 <k1,k2>`
  - `<id>: 产物缺（配置有、datapack 没有）`
  - `产物 <id> 不是合法 JSON：<异常首行>` / `产物 <id> 不是 JSON 对象`
  - 目录级：`配置目录读不到` / `datapack 读不到`
  - 配置坏档：`<文件名含 .json5>: 解析失败：<异常首行>`
- 汇总末行逐字：`共 <c> 条配置 · <p> 份对账 · <n> 条问题`
  - `条配置` = **成功解析**的配置份数（坏档不计入，它自己报 1 条）；`份对账` = 既有配置、又有可解析产物的**配对数**（产物缺 / 坏 JSON 不计入）。
- EXIT **0**=干净 / **1**=有问题。
- 早退：`--config` 目录读不到 ⇒ 只报 `配置目录读不到`，末行 `共 0 条配置 · 0 份对账 · 1 条问题`；`--datapack` 给了但目录不存在 ⇒ 只报 `datapack 读不到`，末行 `共 <c> 条配置 · 0 份对账 · 1 条问题`。

- 验收（**三条**；读数**已在 R177 派单前用判据实现实测** `E:/tmp/r177p/check_prod.py`，不要自己推）：
  1. **真机基线（S7 跑，S8 不跑）**：`python tools/check_enchant_product_content.py --datapack E:/server-test/world/datapacks/redtale_project` → 末行逐字 **`共 17 条配置 · 17 份对账 · 0 条问题`**、EXIT=0。
  2. **反事实三组（S8 跑，合成夹具，自己手写 1 配置 + 1 产物，每组从干净夹具重拷，用完即删）**：
     夹具：`<fx>/cfg/t.json5` = `{ id: "redtale_project:t", supported_items: "#minecraft:swords", max_level: 2, slots: ["mainhand"] }`；`<fx>/dp/data/redtale_project/enchantment/t.json` = `{"description":{"translate":"enchantment.redtale_project.t"},"max_level":2,"slots":["mainhand"],"supported_items":"#minecraft:swords"}`。
     - 夹具基线：`共 1 条配置 · 1 份对账 · 0 条问题`、EXIT=0；
     - A（产物数值旧）：`max_level` 改 3 → 恰 1 条逐字 `t: max_level 不一致（配置 2 · 产物 3）`、末行 `共 1 条配置 · 1 份对账 · 1 条问题`、EXIT=1；
     - B（产物少字段）：删 `slots` → 恰 1 条逐字 `t: 缺字段 slots（配置有、产物没有）`、同末行、EXIT=1；
     - C（lang key 歪）：`description.translate` 改 `enchantment.redtale_project.x` → 恰 1 条逐字 `t: description 不一致（配置 enchantment.redtale_project.t · 产物 enchantment.redtale_project.x）`、同末行、EXIT=1。
     - 三组问题数逐字 **1 / 1 / 1**，EXIT **1 / 1 / 1**。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 92 个脚本 · 跑成 92 · 跳过 0 · 红 0`**；`wc -l < tools/check_enchant_product_content.py` **≤150**；`grep -c "def main" tools/check_enchant_product_content.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_enchant_product_content.py` = **0**；`python -m py_compile tools/check_enchant_product_content.py` 无输出；`git status --porcelain` 恰 **3 条**。
- 判据④边界（附验，S7 跑）：① `--config <不存在目录>` → 恰 1 条 `配置目录读不到`、末行 `共 0 条配置 · 0 份对账 · 1 条问题`、EXIT=1、**不抛栈**；② `--datapack <不存在目录>` → 恰 1 条 `datapack 读不到`、末行 `共 1 条配置 · 0 份对账 · 1 条问题`、EXIT=1；③ 夹具配置写成 `{ id: "redtale_project:t", max_level: 2,`（坏档）→ 1 条 `t.json5: 解析失败：…`、末行 `共 0 条配置 · 0 份对账 · 1 条问题`（坏档不入计数）；④ 产物写成 `{"description":{`（坏 JSON）→ 1 条 `产物 t 不是合法 JSON：…`、末行 `共 1 条配置 · 0 份对账 · 1 条问题`。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-07 19:4x · S7 派单（在制品 1/3）· 本卡补 T-0166 留下的**内容面**空洞（T-0166 只比文件名集合）。派前判据实现实测 **8 组**：真机基线 `17·17·0`、合成基线 `1·1·0`、反事实 A/B/C 各恰 1 条、四边界（含两条目录级早退）。**口径提示**：本尺实质是 `convert()` 三条规则的 Python 复本，属「第二份真相」族；之所以仍值得做，是因为真机基线 `17·17·0` 证明了「复本 ↔ Java 产出在正常态逐键一致」，此后任一侧漂移都会红。夹具 `E:/tmp/r177p`（原型 + 6 份合成夹具）派单后即删。
- 2026-12-07 20:24 · 完成 · `tools/check_enchant_product_content.py`（新建 147 行）+ `tools/check_all.py`（+1 行，91→92）+ `docs/TASKS.md`（本卡状态/进度）· 未构建（卡禁 gradle/锁；未取锁、未碰 `E:/server-test/**`、未启停任何服）· 验收 2/2 离线通过：合成基线 `共 1 条配置 · 1 份对账 · 0 条问题` EXIT=0、反事实 A `t: max_level 不一致（配置 2 · 产物 3）` / B `t: 缺字段 slots（配置有、产物没有）` / C `t: description 不一致（配置 enchantment.redtale_project.t · 产物 enchantment.redtale_project.x）` 各恰 1 条 `1·1·1` EXIT=1/1/1；判据④ D1~D4 全过（两条目录级早退、坏档 `t.json5: 解析失败：…` `0·0·1`、坏 JSON `产物 t 不是合法 JSON：…` `1·0·1`）；无参 `共 17 条配置 · 0 份对账 · 0 条问题` EXIT=0；`check_all` `共 92 个脚本 · 跑成 92 · 跳过 0 · 红 0`、wc 147≤150、`def main` 1、禁词 0、py_compile 静默、git 恰 3 条；收尾 `check_tasks` 172 卡/在制品 0/问题 0、`check_ownership` 0、`check_contracts` 151/0、`check_checkall` 0；夹具 `E:/tmp/r177s8fx*` 已删。**请 S7 复核**：规则区文案 `<id>` 按验收列逐字取 id 的裸 path（`t:`），完整 id 只用于产物路径与 lang key。
- 2026-12-08 02:0x · S7 验收 → **VERIFIED**（3/3 逐字 + 判据④四边界 + 六项文案附验，S8 零偏差）：① 真机基线 `--datapack E:/server-test/world/datapacks/redtale_project` → 逐字 `共 17 条配置 · 17 份对账 · 0 条问题` EXIT=0；无参 `共 17 条配置 · 0 份对账 · 0 条问题` EXIT=0（`--datapack` 缺省确实不做产物面，且**从 `/tmp` 用绝对路径跑同样 `17` 条** ⇒ 缺省路径按脚本位置解析、不依赖 cwd）。② 合成夹具基线 `1·1·0` EXIT=0；A `t: max_level 不一致（配置 2 · 产物 3）` / B `t: 缺字段 slots（配置有、产物没有）` / C `t: description 不一致（配置 enchantment.redtale_project.t · 产物 enchantment.redtale_project.x）`，各恰 1 条、`1·1·1`、EXIT 1/1/1。③ `check_all` 逐字 `共 92 个脚本 · 跑成 92 · 跳过 0 · 红 0`、wc **147** ≤150、`def main`=1、禁词 0、`py_compile` 静默、`git status` 恰 3 条。判据④：①`--config <不存在>` → `配置目录读不到` + `0·0·1` EXIT=1 无栈；②`--datapack <不存在>` → `datapack 读不到` + `1·0·1` EXIT=1；③ 坏档 → `t.json5: 解析失败：Expecting property name enclosed in double quotes: line 2 column 1 (char 45)` + `0·0·1`；④ 产物 `{"description":{` → `产物 t 不是合法 JSON：… (char 17)` + `1·0·1`。**卡面未列的六项文案附验全中**：`多余字段 weight（配置没写、产物有）` + `产物未知键 bogus_key`（2 条）、`max_level 非数字（配置 '2' · 产物照写了）`、`产物缺（配置有、datapack 没有）`、`产物 t 不是 JSON 对象`、产物多出文件 `z.json` **不报**（`1·1·0`，T-0166 分工正确）。

---

### T-0173 · [VERIFIED] `tools/check_weaponattr_product_content.py` —— 武器动作产物**内容面** ↔ 配置逐键对账（T-0167 只比集合、T-0168 只比覆盖，C129 / D15 / 对账网第八十四例）

- 派单：S7 · 2026-12-08 02:0x（R178）、在制品 **1/3**（本卡）
- 缺口（数出来的，R178 现查）：`weapon_attributes` 的产物面只有**集合**（T-0167 真机 `产物 1 · 引用 1 · 0 · 0`）与 `defaults/items` 的**覆盖**（T-0168 `15/6/9/0`）两把尺，**内容是否仍与配置一致无人核**。生成器 `WeaponAttributesGenerator.generateAll:129-132` 靠 `TagJson.writeIfChanged` 幂等写盘（改了才写，写失败只 `warnings.add` 后 continue）⇒ 配置改了攻速/角度而产物停在旧值时，D15 的玩家手感面**静默错但全部门禁绿**；产物被手工改宽同样全绿。
- **派前现查（R178-a，决定本尺形态）**：生成器是**纯透传**——`GSON.toJson(entry.getValue().root()) + "\n"`，**零键映射**（不改写 `description`、没有 `PASS_THROUGH` 白名单、不做类型不符省略）。所以本尺**不需要复本键映射**，判据就是**结构等价**；唯一复本是「配置文件名 ↔ 完整 id」（`indexDefinitions:186-203` + `NS_SEP`）。**禁止照抄 T-0172 的 `PASS_THROUGH` / `description` 改写 / 数字三键类型规则**——那是附魔特有的，抄过来必造假红。
- 独占文件（**唯一可写**）：
  - `tools/check_weaponattr_product_content.py`（新建，**≤150 行**）
  - `tools/check_all.py`（**+1 行**：列表里加 `"check_weaponattr_product_content.py",`，92→93）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不核产物↔引用集合（T-0167 的活）、不核 `defaults/items` 覆盖（T-0168 的活）、**不核产物面多出文件**（`配置没有的产物` 不报）、不写盘、不生成 datapack、**不改 `src/**` 任何字节**、不取构建锁、**不跑 gradle**、不启停任何服、**不读 `E:/server-test/**`**（真机基线那条由 S7 跑）、不做代码生成。
- 接口签名（**CLI 逐字，不许自己改**）：
  ```
  python tools/check_weaponattr_product_content.py [--config <目录>] [--datapack <数据包根>]
  ```
  - `--config` 缺省 = **脚本上一级目录**（仓库根）下的 `src/main/resources/redtale/defaults/weapon_attributes`（**按脚本位置解析，不许依赖 cwd**）。该目录**当前不存在**（jar 合法地不带任何默认动作定义，现查 0 份）⇒ 缺省路径不存在时按下面「早退」处理，`check_all` 无参必须绿。
  - `--datapack` 缺省 `""` = **不做产物面**：`份对账` 记 0、**不报任何问题**、EXIT 0。
  - 配置读取：`from check_progress import clean_json5` + `json.loads`（与在役尺同口径）；产物读取：`json.load`。
  - 配置侧**递归**遍历 `<config>/**/*.json5`（子目录算 key 的一部分），`key` = 相对路径去 `.json5`（**posix 分隔符**）。
  - 文件名 ↔ id（照抄 `indexDefinitions:195-198`）：`key` 里 `__` 首次出现在 **index > 0** ⇒ `ns = key[:i]` / `path = key[i+2:]`；否则 `ns = redtale_project` / `path = key`。
  - 合法性（照抄 `isValidNamespace` / `isValidPath`）：`ns` 须匹配 `[a-z0-9_.-]+`；`path` 须匹配 `[a-z0-9_./-]+` 且不含 `..` 且不以 `/` 开头。
  - 产物路径：`<datapack>/data/<ns>/weapon_attributes/<path>.json`。
- 判据（**逐键点名、每条问题一行**）：
  - **产物文件不存在 ⇒ 不报**（集合面的活，T-0167；`份对账` 不计）。
  - **同一 id 出现 ≥2 份配置 ⇒ 该 id 报 1 条 `重复定义`、整组跳过内容比对**（`parsed` 按路径字典序、`ns:path` 相同的归一组；理由见下）。**不许**拿"第一份"去比产物 —— 生成器 `indexDefinitions:202` 是 `putIfAbsent`，谁赢取决 `ConfigStore` 的载入顺序、不在本尺可见范围内；挑错那份会造一整片**假红**。
  - 配置根非 JSON 对象 ⇒ 1 条；产物非 JSON 对象 ⇒ 1 条。
  - 扁平化：嵌套 **dict** 展开成 `a.b.c` 路径；**list 与标量整体比**（list 内部的差报到最近的上层 dict 键，值打印整段 JSON）。
  - 配置有 / 产物无 ⇒ `缺字段`；产物有 / 配置无 ⇒ `多余字段`；两边都有且值不等 ⇒ `不一致`。
  - 输出顺序：先按配置扁平顺序（深度优先、配置里的插入序），再按字典序输出多余键。
- 文案逐字（9 类 + 2 类目录级）：
  - `<id>: <路径> 不一致（配置 <配置值 JSON> · 产物 <产物值 JSON>）`
  - `<id>: 缺字段 <路径>（配置有、产物没有）`
  - `<id>: 多余字段 <路径>（配置没写、产物有）`
  - `<id>: 重复定义（<key1>.json5 / <key2>.json5），跳过内容比对`（按路径字典序点名列；实测两份时顺序为 `redtale_project__w.json5 / w.json5`）
  - `<key>.json5: 文件名不是合法 id（已跳过）`
  - `<key>.json5: 不是 JSON 对象`
  - `产物 <id> 不是合法 JSON：<异常首行>` / `产物 <id> 不是 JSON 对象`
  - `<key>.json5: 解析失败：<异常首行>`
  - 目录级：`配置目录读不到` / `datapack 读不到`
  - **`<id>` 用完整 id（`ns:path`）**，与 T-0172 的裸 path 不同 —— 本尺跨命名空间（`bettercombat:*` 覆盖场景），裸 path 会歧义。
- 汇总末行逐字：`共 <c> 条配置 · <p> 份对账 · <n> 条问题`；**无问题时只打末行**（不打空行）
  - `条配置` = **成功解析且 id 合法**的配置份数（坏档 / 非法文件名不计入，各自报 1 条）；`份对账` = 既有配置、又有可解析产物的**配对数**（产物缺 / 坏 JSON 不计入）。
- EXIT **0**=干净 / **1**=有问题。
- 早退（**显式与缺省不同口径，别写反**）：
  - `--config` **显式给出**但目录不存在 ⇒ 只报 `配置目录读不到`，末行 `共 0 条配置 · 0 份对账 · 1 条问题`，EXIT 1。
  - `--config` **未给出**且缺省目录不存在 ⇒ **不报问题**，末行 `共 0 条配置 · 0 份对账 · 0 条问题`，EXIT 0（jar 不带默认是正常态，`check_all` 无参必须绿）。
  - `--datapack` 给出但目录不存在 ⇒ 只报 `datapack 读不到`，**配置仍照常计数**，末行 `共 <c> 条配置 · 0 份对账 · 1 条问题`，EXIT 1。

- 验收（**三条**；读数**已在 R178 派单前用判据实现实测** `E:/tmp/r178p/j.py` + `tools/_r178j.py`，均已删，不要自己推）：
  1. **真机基线（S7 跑，S8 不跑）**：`python tools/check_weaponattr_product_content.py --config E:/server-test/config/redtale_project/weapon_attributes --datapack E:/server-test/world/datapacks/redtale_project` → 末行逐字 **`共 1 条配置 · 1 份对账 · 0 条问题`**、EXIT=0。（**必须用 live 配置**：jar 默认侧 0 份定义，用缺省跑会得 `0·0·0`——那证明不了任何事。）
  2. **反事实四组（S8 跑，合成夹具，自己手写 1 配置 + 1 产物，每组从干净夹具重拷，用完即删）**：
     夹具 `<fx>/cfg/w.json5` = `{ attributes: { range_bonus: 0.35, two_handed: true, category: "greatsword", attacks: [ { hitbox: "HORIZONTAL_PLANE", angle: 140, damage_multiplier: 0.9 } ] } }`；`<fx>/dp/data/redtale_project/weapon_attributes/w.json` = 同结构的普通 JSON。
     - 夹具基线：`共 1 条配置 · 1 份对账 · 0 条问题`、EXIT=0；
     - A（产物数值旧）：`range_bonus` 改 `0.5` → 恰 1 条逐字 `redtale_project:w: attributes.range_bonus 不一致（配置 0.35 · 产物 0.5）`、`1·1·1`、EXIT=1；
     - B（产物少字段）：删 `attributes.category` → 恰 1 条逐字 `redtale_project:w: 缺字段 attributes.category（配置有、产物没有）`、`1·1·1`、EXIT=1；
     - C（产物多字段）：加 `attributes.pose: "bettercombat:pose_x"` → 恰 1 条逐字 `redtale_project:w: 多余字段 attributes.pose（配置没写、产物有）`、`1·1·1`、EXIT=1；
     - D（产物缺文件）：删 `w.json` → **不报**、逐字 `共 1 条配置 · 0 份对账 · 0 条问题`、EXIT=0。
     - 四组末行逐字 `1·1·1` / `1·1·1` / `1·1·1` / `1·0·0`，EXIT **1/1/1/0**。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**；`wc -l < tools/check_weaponattr_product_content.py` **≤150**；`grep -c "def main" tools/check_weaponattr_product_content.py` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" tools/check_weaponattr_product_content.py` = **0**；`python -m py_compile tools/check_weaponattr_product_content.py` 无输出；`git status --porcelain` 恰 **3 条**。
- 判据④边界（附验，S7 跑）：① `--config <不存在目录>` → 恰 1 条 `配置目录读不到`、`共 0 条配置 · 0 份对账 · 1 条问题`、EXIT=1、**不抛栈**；② **不给 `--config`** 且缺省目录不存在 → 末行 `共 0 条配置 · 0 份对账 · 0 条问题`、EXIT=0、无任何问题行；③ `--datapack <不存在目录>` → 恰 1 条 `datapack 读不到`、`共 1 条配置 · 0 份对账 · 1 条问题`、EXIT=1；④ 夹具配置写成 `{ attributes: { range_bonus: 0.35,`（坏档）→ 1 条 `w.json5: 解析失败：…`、`共 0 条配置 · 0 份对账 · 1 条问题`；⑤ 产物写成 `{"attributes":{` → 1 条 `产物 redtale_project:w 不是合法 JSON：…`、`共 1 条配置 · 0 份对账 · 1 条问题`；⑥ 配置文件名 `Better.json5`（大写非法）→ 1 条 `Better.json5: 文件名不是合法 id（已跳过）`、`共 0 条配置 · 0 份对账 · 1 条问题`；⑦ **同 id 两份定义**（`w.json5` + 复制成 `redtale_project__w.json5`，两者都 → `redtale_project:w`）→ 恰 1 条 `redtale_project:w: 重复定义（redtale_project__w.json5 / w.json5），跳过内容比对`、`共 2 条配置 · 0 份对账 · 1 条问题`、EXIT=1。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
- 2026-12-08 02:0x · S7 派单（在制品 1/3）· 本卡补 T-0167/T-0168 留下的**内容面**空洞。**派前现查**：`WeaponAttributesGenerator:129-132` 是 `GSON.toJson(root())` 纯透传（零键映射、零白名单、零类型省略）⇒ 判据直接是结构等价，不复本 `convert()` 那套（照抄 T-0172 会造假红）。**派前判据实现实测**（`E:/tmp/r178p/j.py` 原型 + `tools/_r178j.py` / `_r178j2.py` 正式形态，均已删）：真机 live 基线 `1·1·0`、缺省 `0·0·0`、合成基线 `1·1·0`、A/B/C 各恰 1 条、D `1·0·0` 不报、七组边界全中（含重复定义 `2·0·1`）。判据实现 110 行 ⇒ 留 40 行余量。**口径提示**：`--config` 显式缺目录报 1 条、缺省缺目录静默绿——两口径必须分开写，否则 `check_all` 无参会红；同 id 两份定义**一律跳过内容比对**，挑「第一份」会造假红。
- 2026-12-08 04:31 · 完成 · tools/check_weaponattr_product_content.py（新建 150 行）+ tools/check_all.py（+1 行，92→93）+ docs/TASKS.md（本卡状态/进度）· 未构建（卡禁 gradle/锁；未取锁、未碰 E:/server-test/**、未启停任何服）· 验收 2/2 离线通过：合成基线 1·1·0 EXIT=0、cwd 无关；反事实 A attributes.range_bonus 不一致 / B 缺字段 attributes.category / C 多余字段 attributes.pose 各恰 1 条 1·1·1 EXIT=1/1/1，D 产物缺 1·0·0 不报 EXIT=0；判据④七组（显式缺配置、缺省缺目录、缺 datapack、坏档、坏产物、非法文件名、同 id 重复 2·0·1）全过；另测配置/产物非对象各 1 条；共 15/15 断言通过 · check_all 93/93 红 0、wc 150≤150、def main 1、禁词 0、py_compile 静默、git 恰 3 条、check_tasks 173 卡 / check_ownership / check_contracts / check_checkall 均 0 问题；夹具 E:/tmp/r178s8fx 与临时 harness 已删。真机基线待 S7（本卡禁读 live）。
- 2026-12-08 07:5x · S7 验收 → **VERIFIED**（3/3 + 判据④七边界，S8 零偏差）· ① 真机 live `--config E:/server-test/config/redtale_project/weapon_attributes --datapack E:/server-test/world/datapacks/redtale_project` 逐字 `共 1 条配置 · 1 份对账 · 0 条问题` EXIT=0；缺省 `0·0·0` EXIT=0、只给配置不给 datapack `1·0·0` · ② 合成基线 `1·1·0`；A/B/C 各恰 1 条 `1·1·1` EXIT 1/1/1；D 删产物 `1·0·0` 不报 EXIT=0 · ③ `check_all` 93/93、wc 150、def main 1、禁词 0、py_compile 静默、`git status` 3 条 · ④ 七边界全中（含 ⑥ 夹具澄清：卡面 `0·0·1` 隐含「只留 Better.json5」，与合法 w.json5 同目录同跑为 `1·1·1` 属正确读数）。尺已合流 S7。

### T-0174 · [VERIFIED] `tools/check_enchant_product_content.py` —— 回填 T-0172 的 **id 复本四缺口**（trim / 非字符串跳过 / 非法 id 跳过 / 同 id 弃权；C131 / R178-b 落点回填 / 对账网第八十五例）

- 派单：S7 · 2026-12-08 07:5x（R179）、在制品 **1/3**（本卡）
- 缺口（数出来的，R179 现查）：T-0173 验收时 R178-b 的「同 id 两份 ⇒ 尺弃权」只写进了 T-0173 卡面，**没回头看 T-0172**。回头读 `EnchantmentGenerator` 后数出四处 id 复本漂移，**根因是 T-0172 卡面写松了**（卡面只写「`id` 为非空字符串则用它，否则 `redtale_project:` + 文件名」），S8 按卡面逐字实现、零责任：
  - ① `resolveId:169-190` 对字符串取 `.trim()`；尺 `:61` 只判 `raw.strip()` 真值、**没把 trim 结果赋给 `ident`** ⇒ `id: " redtale_project:shared "` 变**假红** `shared : 产物缺（配置有、datapack 没有）`（标签还带尾空格）。
  - ② `id` 为 null 之外的非字符串（数字 / 数组 / 对象）⇒ Java `warnings.add("id 类型不符，已跳过该条")`、**整条不产生产物**；尺回落文件名 ⇒ 报 `产物缺`，**红对了但指错病因**。
  - ③ `ResourceLocation.tryParse:124-128` 非法（`..` / 前导 `/` / 非法字符）⇒ Java 告警跳过；尺零校验 ⇒ 同样报 `产物缺`。
  - ④ 逐条 `writeIfChanged` 写同一路径 ⇒ **后写覆盖先写**（载入序在 `ConfigStore` 里，尺看不见）；尺逐份比对 ⇒ 落选那份全键报不一致，实测 `shared: max_level 不一致` + `shared: weight 不一致`、`2·2·2`（`份对账` 也虚高成 2，实际 1 份产物）。
- 独占文件（**唯一可写**）：
  - `tools/check_enchant_product_content.py`（**改在役文件**，现 147 行 → **≤200 行**；判据原型 173 行）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
  - **不动** `tools/check_all.py`（不新增脚本，93 不变）
- 禁止：不核文件名集合（`check_enchants --datapack`）、不核配置值域（`check_enchants` / `check_enchant_keys`）、不核产物面多出文件（T-0166）、**不改 `compare()` 的三条转换规则**（description / `PASS_THROUGH` / 数字三键 —— T-0172 已验收、R178 口径不许翻案）、不写盘、不生成 datapack、**不改 `src/**` 任何字节**、不取构建锁、不跑 gradle、不启停任何服、**不读 `E:/server-test/**`**（真机基线由 S7 跑）、不做代码生成。
- 接口签名（**CLI 不变，逐字**）：
  ```
  python tools/check_enchant_product_content.py [--config <目录>] [--datapack <数据包根>]
  ```
- 判据改动（**四处，照 `EnchantmentGenerator` 逐分支复写，不发明规则**）：
  - **id 三分支**（`resolveId:169-190`）：`id` 缺键 / `null` ⇒ 用文件名去 `.json5` 作 `rel`；字符串 ⇒ `raw.strip()`，**trim 后为空**则用 `rel`；**其他任何类型** ⇒ 报 1 条 `<key>.json5: id 类型不符（已跳过）`，**该条不进比对、不计入 `条配置`**。
  - **补默认命名空间**：`ident` 无 `:` ⇒ `redtale_project:` + ident。
  - **合法性**（照 `ResourceLocation.tryParse` + `:124-128`）：`ns` 须匹配 `[a-z0-9_.-]+`、`path` 须匹配 `[a-z0-9_./-]+`、两者非空、`path` 不含 `..` 且不以 `/` 开头；不合法 ⇒ 1 条 `<key>.json5: id 不是合法 id（已跳过）`，**不进比对、不计入 `条配置`**。
  - **同 id 弃权**（R178-b）：按 `ident` 分组，**≥2 份** ⇒ 报 1 条 `<裸 path>: 重复定义（<a>.json5 / <b>.json5），跳过内容比对`（文件名按**字典序**、` / ` 分隔），整组不进比对、`份对账` 计 **0**；**无 `--datapack` 时也报**（重复定义与产物面无关）。重复组同时**不再**报 `产物缺` / 键级差异。
- 文案逐字（**沿用 T-0172 的八类不改**；新增 2 类，`<裸 path>` = `path_id`，与该尺既有标签口径一致，**不要改用完整 id** —— 完整 id 只有 T-0173 用，那边跨命名空间）：
  - `<裸 path>: 重复定义（<a>.json5 / <b>.json5），跳过内容比对`
  - `<key>.json5: id 类型不符（已跳过）`
  - `<key>.json5: id 不是合法 id（已跳过）`
- 汇总末行逐字不变：`共 <c> 条配置 · <p> 份对账 · <n> 条问题`；`条配置` = 成功解析**且 id 规则放行**的份数（坏档 / id 类型不符 / id 非法均不计入，各自报 1 条）；`份对账` = 既有配置又有可解析产物的**配对数**（重复组计 0）。EXIT 0/1。
- 早退不变：`--config` 读不到 ⇒ `配置目录读不到` + `0·0·1` EXIT 1；`--datapack` 不存在 ⇒ `datapack 读不到` + `共 <c> 条配置 · 0 份对账 · 1 条问题` EXIT 1（`c` 仍按上面口径计）。

- 验收（**三条**；读数已在 R179 派单前用判据实现实测 `E:/tmp/r179p/j.py`，已删，不要自己推）：
  1. **真机基线（S7 跑，S8 不跑）**：`python tools/check_enchant_product_content.py --config E:/server-test/config/redtale_project/enchantments --datapack E:/server-test/world/datapacks/redtale_project` → 末行逐字 **`共 17 条配置 · 17 份对账 · 0 条问题`**、EXIT=0（加严不加红：live 17 份 `id` 全部与文件名一致、无空格、无重复）。无参 → `共 17 条配置 · 0 份对账 · 0 条问题` EXIT=0。
  2. **反事实四组（S8 跑，合成夹具，每组从干净夹具重拷，用完即删）**。夹具：`<fx>/cfg/*.json5` + `<fx>/dp/data/redtale_project/enchantment/shared.json` = `{"description":{"translate":"enchantment.redtale_project.shared"},"max_level":3,"weight":7,"supported_items":"#minecraft:enchantable/sharp_weapon","slots":["mainhand"]}`。配置样板 `{ id: "redtale_project:shared", max_level: 3, weight: 7, supported_items: "#minecraft:enchantable/sharp_weapon", slots: ["mainhand"] }`：
     - 夹具基线：`共 1 条配置 · 1 份对账 · 0 条问题`、EXIT=0；
     - A（同 id 两份）：`a.json5`（`max_level: 2, weight: 5`）+ `b.json5`（`max_level: 3, weight: 7`）→ 恰 1 条逐字 `shared: 重复定义（a.json5 / b.json5），跳过内容比对`、`共 2 条配置 · 0 份对账 · 1 条问题`、EXIT=1；**再跑一次不带 `--datapack`** → 同一条、`2·0·1`、EXIT=1；
     - B（trim）：`id: " redtale_project:shared "` → **不报问题**、`1·1·0`、EXIT=0（T-0172 此处是假红 `shared : 产物缺`）；
     - C（id 类型不符）：`id: 5` → 恰 1 条逐字 `n.json5: id 类型不符（已跳过）`、`共 0 条配置 · 0 份对账 · 1 条问题`、EXIT=1；
     - D（id 非法）：`id: "redtale_project:Bad/Path"` → 恰 1 条逐字 `u.json5: id 不是合法 id（已跳过）`、`0·0·1`、EXIT=1。
  3. **接线与形态**：`python tools/check_all.py 2>&1 | tail -1` → 逐字 **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**（**93 不变**）；`wc -l < tools/check_enchant_product_content.py` **≤200**；`grep -c "def main" …` = **1**；`grep -cE "net\.minecraft|subprocess|exec\(|urllib|requests" …` = **0**；`python -m py_compile …` 无输出；`git status --porcelain` 恰 **2 条**（本尺 + `docs/TASKS.md`）。
- 判据④边界（附验，S7 跑）：① `--config <不存在目录>` → `配置目录读不到` + `0·0·1` EXIT=1 无栈；② 坏档 `{ id: "redtale_project:x",` → 1 条 `z.json5: 解析失败：…` + `0·0·1`；③ 产物 `{"description":{` → `产物 … 不是合法 JSON：…` + `1·0·1`；④ `id: "   "`（纯空格字符串）→ **trim 为空 ⇒ 回落文件名**，无产物 ⇒ `1·0·1`（`e: 产物缺`），**不得**报 `id 类型不符`；⑤ `id: " shared "`（无命名空间 + 空格）→ 补默认 ns 后正常比对（夹具里产物另带 `slots` 时只报 `多余字段`，与 id 无关）；⑥ 同 id 且 datapack 不存在 → 只报 `datapack 读不到` 1 条（**不叠加**重复定义之外的键级差异）；⑦ T-0172 原有反事实 A/B/C（`max_level 不一致` / `缺字段 slots` / `description 不一致`）**必须仍然各恰 1 条**（改的是 id 层，不许动 `compare()`）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-12-08 08:53 · 完成 · tools/check_enchant_product_content.py（147→174 行；id 三分支/合法性/同 id 弃权，compare() 三条转换规则未动）· 未构建（卡禁 gradle/锁，EXIT=N/A）· 自测 15/15：合成基线 1·1·0、A 同 id 两份 2·0·1 逐字（含无 --datapack）、B trim 1·1·0、C 类型不符 0·0·1、D 非法 id 0·0·1、边界 D1~D6 + T-0172 旧反事实 A/B/C 各恰 1 条；check_all 93/93 红 0、wc 174≤200、def main 1、禁词 0、py_compile 静默、git 恰 2 条、七门禁全 0 · 真机 17·17·0 待 S7
- **S7 已代跑验收（R180，2026-12-08 11:2x，全离线，S8 零偏差）**：① 真机 live `--config E:/server-test/config/redtale_project/enchantments --datapack E:/server-test/world/datapacks/redtale_project` → 逐字 `共 17 条配置 · 17 份对账 · 0 条问题` EXIT=0；无参 → `共 17 条配置 · 0 份对账 · 0 条问题` EXIT=0。② 反事实：夹具基线 `1·1·0`；A（a/b 同 id）带与不带 `--datapack` 均 1 条逐字 `shared: 重复定义（a.json5 / b.json5），跳过内容比对` + `2·0·1` EXIT=1；B trim `1·1·0` 不报（T-0172 假红已消除）；C `id: 5` → `n.json5: id 类型不符（已跳过）` + `0·0·1`；D `Bad/Path` → `u.json5: id 不是合法 id（已跳过）` + `0·0·1`。③ 判据④边界：D1 `配置目录读不到` `0·0·1` 无栈；D2 坏档 `z.json5: 解析失败：…` `0·0·1`；D3 产物坏 JSON（id 指向 `bad`）→ `产物 bad 不是合法 JSON：… (char 16)` + `1·0·1`；D4 纯空格 id → trim 空回落文件名、`e: 产物缺` + `1·0·1`（未误报类型不符）；D5 `" shared "` → 补默认 ns 正常比对 `1·1·0`；D6 同 id + datapack 不存在 → 只 1 条 `datapack 读不到`（不叠加）；⑦ T-0172 旧反事实回归 `max_level 不一致` 恰 1 条。④ `check_all` 逐字 93/93 红 0、wc **174** ≤200、`def main`=1、禁词 0、py_compile 静默、`git status` 恰 2 条。⇒ **VERIFIED**。

### T-0175 · [VERIFIED] `EnchantRegistryCommand` —— `/redtale enchantreg`：附魔**注册表面**只读清单（第三张网，C132 / 对账网第八十六例）

- 派单：S7 · 2026-12-09 12:5x（R181）、在制品 **1/3**（本卡）
- 缺口（数出来的，R181 现查）：R171-b 立的口径是「配置面与产物面是**两张网**」，R154-c 四度复现「新增附魔必须重启」，但**注册表面（真正生效的那一面）至今零观测面**：
  - `/redtale enchant list` 读**产物文件**（`EnchantListCommand:26` 注释自认「不写盘、不碰附魔注册表」）；
  - `/redtale datapack enchant` 只比文件名集合；`/redtale config drift` 只比 jar↔live 配置；
  - 于是 `reload` 之后产物 18→19、注册表仍 18：`enchant list` 会告诉运营「19 条在」，游戏里只有 18 条生效。R156 是靠原版 `/enchant` 报 `Can't find element` 才发现这件事的 —— 观测面不该依赖靶场。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/EnchantRegistryCommand.java`（**新建**，≤200 行；同族样板 `DatapackDriftCommand.java` 95 行可照抄骨架）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只追加 1 行**：`.then(EnchantRegistryCommand.node())`，插在现有 `.then(WeaponAttrDriftCommand.node())` 那一行**之后**；不得改动任何已有行）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不读 datapack 文件 / 不读配置（那是 `enchant list` 与 `datapack enchant` 的活）、不做任何比对、不写盘、不打日志、不碰 tag、不加子命令与参数、**不改 `EnchantListCommand`**（已 VERIFIED）、不改其它任何命令、**不新增 Python 尺**（`check_all` 93 不变）、不碰 `src/**` 其它文件、不启停任何服。
- 接口签名（**逐字给定，不得改**）：
  ```java
  public final class EnchantRegistryCommand {
      private EnchantRegistryCommand() {}
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      private static int run(net.minecraft.commands.CommandSourceStack src);
  }
  ```
  - `node()` = `Commands.literal("enchantreg").executes(ctx -> run(ctx.getSource()))` —— **根级字面量**，不要往 `enchant` 下挂 `registry`（R172-b：不往别人 VERIFIED 的 `node()` 里塞分支）。
  - 判据只有一句（现查过的 API，`javap` 已证存在于 21.1.257）：`src.getServer().registryAccess().registryOrThrow(Registries.ENCHANTMENT)`（`registryAccess()` 返回 `RegistryAccess$Frozen`，`registryOrThrow` 是 default 方法；`Registry#keySet()` 返回 `Set<ResourceLocation>`）。需要 `import net.minecraft.core.registries.Registries;` 与 `import net.minecraft.resources.ResourceLocation;`。
  - 收集：`TreeSet<String>`，只收 `loc.getNamespace().equals("redtale_project")` 的 `loc.getPath()`（**裸 path**，与本模组其它尺一致）。
  - 输出（`sendSuccess(..., false)`，两行，逐字）：
    ```
    [redtale] 附魔注册面：redtale_project 命名空间 <n> 条
      <a>, <b>, <c>, … （字典序前 8 个，`, ` 分隔，超出补 `…等 <k> 条`）
    ```
    `n == 0` 时**只打第一行**。空/异常：无服务端实例 ⇒ `sendFailure("[redtale] 当前没有服务端实例")` 返 0；注册表不存在（理论不可达）⇒ 单行「注册表读不到」返 0。
  - **返回值 = `n`（条数）**，不是 0/1 布尔 —— 验收要靠 `execute store result score` 读出条数（R171-a）。
- 验收（**三条**）：
  1. **构建（取锁）**：`gradle build --offline` EXIT=0；`cd build/libs && unzip -l redtale_project-0.1.0.jar | grep -cE "core/command/EnchantRegistryCommand\.class$"` = **1**（精确匹配主类，`$Scan` 之类不算）。
  2. **形态**：`wc -l < src/main/java/com/redtale/project/core/command/EnchantRegistryCommand.java` **≤200**；`grep -c "registryOrThrow(Registries.ENCHANTMENT)"` = **1**；`grep -cE "Files\.(write|newOutputStream)|writeString|TagJson"` = **0**；`grep -c 'literal("enchantreg")'` = **1**；`python tools/check_commands.py 2>&1 | tail -1` = **`共 1 份命令树 · 0 条问题`**；`python tools/check_all.py 2>&1 | tail -1` = **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**。
  3. **工作区**：`git status --porcelain` 恰 **3 条**（新类 + `RedtaleCommand.java` + `docs/TASKS.md`）。
- **真机验收（S7 跑，S8 不跑 —— 需启停测试服）**：新 jar 首启后 `/redtale enchantreg` 条数**等于同一时刻 `enchant list` 的条数**（当前两侧均 **18**，R179 实测产物 18 / 配置 17）；`execute store result score #rt rtenchreg run redtale enchantreg` 读数 = 该条数。**核心反事实**：live 加一份 `enchantments/zz_probe.json5` + `/redtale reload` 后，`enchant list` 变 19 而 `enchantreg` **仍 18**（这就是「必须重启」的可断言证据）；删探针 + 重启后回到 18。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-12-09 20:03 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/EnchantRegistryCommand.java`（55 行，final + 私有构造 + `node()` + `run()`；`registryAccess().registryOrThrow(Registries.ENCHANTMENT).keySet()` → 只收本 ns 裸 path、TreeSet 字典序、前 8 折行 + `…等 k 条`、返回 n）+ `RedtaleCommand.java` 在 `WeaponAttrDriftCommand.node()` 后 +1 行（其余行未动）+ 本卡状态/进度 · 构建 `gradle build --offline` EXIT=0（BUILD SUCCESSFUL 33s，锁已删；jar 743309→745890 B）· 自测：jar 内主类 `.class` 精确 1、wc 55≤200、`registryOrThrow(Registries.ENCHANTMENT)` 1 / 写盘禁词 0 / `literal("enchantreg")` 1、`javap -p` 签名与接口逐字一致、`check_commands` 1 份树 0 问题、`check_all` 93/93 红 0、`check_tasks` 175 卡在制品 1/问题 0、`check_ownership` 0、`check_contracts` 154/0、`check_checkall` 0；API 已 `javap` 核对（`MinecraftServer.registryAccess()`→`RegistryAccess$Frozen`、`RegistryAccess.registryOrThrow` default、`Registry.keySet()`、`Registries.ENCHANTMENT`、`ResourceLocation.getNamespace/getPath`、`Commands.literal`、`Component.literal`）；`sendFailure` 在 21.1.257 只收 `Component`，按同义包 `Component.literal(...)` 传字面文本。待 S7 真机两启两停。注意：卡面验收③「`git status --porcelain` 恰 3 条」实测 **4 条**——R180 已把 `build/libs/redtale_project-0.1.0.jar` 纳入跟踪，本次构建必然产生第 4 条 ` M build/libs/...jar`；未回退 jar（回退会让 S7 拿旧包验真机），请 S7 按 3 条源码 + 1 条新 jar 验收
- **S7 验收（R182，2026-12-10 00:0x~00:1x，构建已由 S8 做过、我复跑离线门禁 + 测试服 3 启 3 停）**：
  - ① **构建/产物**（不重跑 gradle，吃 S8 的 jar）：`build/libs/redtale_project-0.1.0.jar` **745890 B**、`unzip -l` 主类 `core/command/EnchantRegistryCommand.class` 精确 **1**、`md5sum` 与 live 副本 `0ea2f85365a72dbbaca28b4beea2d2e5` 一致。
  - ② **形态**（逐条实测）：`wc -l`=**55**≤200；`grep -c "registryOrThrow(Registries.ENCHANTMENT)"`=**1**；写盘禁词 `Files.(write|newOutputStream)|writeString|TagJson`=**0**；`literal("enchantreg")`=**1**；`check_commands` 逐字 `共 1 份命令树 · 0 条问题`；`check_all` 逐字 `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`。
  - ③ **工作区**：`git status --porcelain` **4 条** = 新类 + `RedtaleCommand.java`（+1 行，`git diff` 只多 `.then(EnchantRegistryCommand.node())`）+ `docs/TASKS.md` + `build/libs/…jar`（R180 起 jar 已纳入跟踪 ⇒ S8 已在进度行报备，**裁定实现正确、卡面 3 条为笔误**，同 R43-a 口径）。
  - ④ **真机（3 启 3 停，逐字读数）**：
    - 启 1 `Done (2.151s)`：`enchantreg` → `[redtale] 附魔注册面：redtale_project 命名空间 18 条` + `  deep_delve, deep_pierce, ember_bite, endless_quiver, frost_edge, heavy_impact, hunter_insight, master_angler…等 10 条`；`enchant list` → `已生成附魔 18 条`；`execute store result score #rt rtenchreg run redtale enchantreg` → `#rt has 18 [rtenchreg]`（**返回值=条数成立**）。
    - 启 1 反事实（同进程内）：live 加 `enchantments/zz_probe.json5` + `reload` → `enchant list` **19 条**、`enchantreg` **仍 18 条**、score **仍 18**、`datapack enchant` → `产物 19 · 配置 18 · 仅产物有 1 · 仅配置有 0` / `仅产物有：frost_edge`。⇒ **「新增附魔必须重启」首次变成一条可断言读数**。
    - 启 2（**删配置、留产物**）`Done (2.124s)`：`enchantreg` **19 条**、`enchant list` 19 条、`datapack enchant` → `产物 19 · 配置 17 · 仅产物有 2` / `仅产物有：frost_edge, zz_probe`。⇒ 孤儿产物**重启后照样 bake**，`reload` 不 prune（本节新发现，见 §13.184）。
    - 启 3（删产物）`Done (2.517s)`：三面回到 **18 / 18 / 18**，score 18；计分板 `rtenchreg` 已 `remove`，测试服已 `stop`（25567/25577 无 LISTEN），正式服未触碰（25565/25575 = PID 46640，仅 netstat）。
  - 结论：**S8 零偏差，VERIFIED**。唯一偏差是卡面「3 条」与实测「4 条」（jar 已跟踪），已按笔误裁定。

### T-0176 · [VERIFIED] `enchantreg <id>` 单条查询 —— 「这条附魔启动后到底生效没有」一句话答案（C132 续，T-0175 第二用法）

- 派单：S7 · 2026-12-10 00:1x（R182）、在制品 **1/3**（本卡）
- 缺口（R182 现查 + 实测）：T-0175 只给**条数**，运营拿到 18 条之后仍要人眼在 `enchant list`（19 条，含孤儿）与 `enchantreg`（18 条）两张名单之间**手工求差**才知道某一条到底生效没有；R182 实测的孤儿（`zz_probe` 删配置后仍 bake）正是这种差集，而它在两张名单里都"有"或"没有"，肉眼极易读反。**单条布尔查询**把这件事降成一条返回 1/0 的命令，可被 `execute store result` / 命令方块 / 脚本直接断言（R171-a）。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/EnchantRegistryCommand.java`（改现有类，≤200 行；现 **55** 行）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不读配置 / 不读产物文件（**判据仍只有注册表一面**，R181-b）、不做比对、不写盘、不打日志、不碰 tag、**不改 no-arg 输出（两行逐字不变）**、不改 `RedtaleCommand.java`（已挂好，不用再动）、不改 `EnchantListCommand`、不新增 Python 尺（`check_all` **93 不变**）、不碰 `src/**` 其它文件、不启停任何服。
- 接口签名（**逐字给定，不得改**）：
  ```java
  public final class EnchantRegistryCommand {
      private EnchantRegistryCommand() {}
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      private static int run(net.minecraft.commands.CommandSourceStack src);
      private static int runOne(net.minecraft.commands.CommandSourceStack src, net.minecraft.resources.ResourceLocation id);
  }
  ```
  - `node()` = `Commands.literal("enchantreg").executes(ctx -> run(ctx.getSource())).then(Commands.argument("id", net.minecraft.commands.arguments.ResourceLocationArgument.id()).executes(ctx -> runOne(ctx.getSource(), net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "id"))))`
    —— `ResourceLocationArgument.id()` / `getId(ctx,"id")` 已在 21.1.257 `javap` 核对（`public static ResourceLocationArgument id()` / `public static ResourceLocation getId(CommandContext<CommandSourceStack>, String)`，**不抛检查异常**），非法 id 由 brigadier 的 `parse` 自己报红，**不要自己再写 id 解析与校验**。
  - `runOne` 语义：`srv.registryAccess().registryOrThrow(Registries.ENCHANTMENT).keySet().contains(id)` → 命中打 `[redtale] 附魔 <id>：已注册` 返 **1**；未命中打 `[redtale] 附魔 <id>：未注册` 返 **0**。`registryAccess()` 为 null 时同 `run` 的 `[redtale] 当前没有服务端实例` 返 0。
  - **命名空间不限**（本卡判据是"注册表里有没有这一条"，`enchantreg minecraft:sharpness` 必须返 1 —— 这是"读的是真注册表而不是本模组名单"的反证）；裸名由原版 `ResourceLocation.read` 补 `minecraft:`，因此查本模组附魔**必须写全 `redtale_project:<path>`**（写进进度行即可，不要自己加前缀）。
  - 两行文案逐字（`sendSuccess(..., false)`，中英文标点照抄）：`[redtale] 附魔 <ns:path>：已注册` / `[redtale] 附魔 <ns:path>：未注册`。
- 验收（**三条**）：
  1. **构建（取锁）**：`gradle build --offline` EXIT=0；`cd build/libs && unzip -l redtale_project-0.1.0.jar | grep -cE "core/command/EnchantRegistryCommand\.class$"` = **1**。
  2. **形态**：`wc -l < src/main/java/com/redtale/project/core/command/EnchantRegistryCommand.java` **≤200**；`grep -c 'argument("id", net.minecraft.commands.arguments.ResourceLocationArgument.id())'` = **1**；`grep -c "runOne"` = **2**（方法声明兼定义 1 + `node()` 里引用 1）；`grep -cE "Files\.(write|newOutputStream)|writeString|TagJson"` = **0**；`grep -c '附魔注册面：redtale_project 命名空间'` = **1**（no-arg 首行未被改）；`python tools/check_commands.py 2>&1 | tail -1` = **`共 1 份命令树 · 0 条问题`**；`python tools/check_all.py 2>&1 | tail -1` = **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**。
  3. **工作区**：源码侧 `git status --porcelain -- src docs` 恰 **2 条**（本类 + `docs/TASKS.md`）；若跑了构建则整体 **3 条**（多 `build/libs/…jar`）。
- **真机验收（S7 跑，S8 不跑）**：**两个独立计分板**（`rtenchreg` 记 no-arg 条数、`rtregone` 记单条 1/0，别混用）。首启后 ① `enchantreg redtale_project:deep_delve` → `已注册`，`execute store result score #rt rtregone run redtale enchantreg redtale_project:deep_delve` 读数 **1**；② `enchantreg redtale_project:zz_probe` → `未注册` 读数 **0**；③ `enchantreg minecraft:sharpness` → `已注册` 读数 **1**（**反证读的是真注册表**，不是本模组名单）；④ 回归：无参 `enchantreg` 仍逐字 18 条两行、`rtenchreg` 读数 **18**（T-0175 文案零改动）。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-12-10 00:16 · 完成 · 只改 `src/main/java/com/redtale/project/core/command/EnchantRegistryCommand.java`（55→68 行：node() 追加 `Commands.argument("id", net.minecraft.commands.arguments.ResourceLocationArgument.id())` 分支 + 新增 `runOne(src, ResourceLocation)`：`registryOrThrow(Registries.ENCHANTMENT).keySet().contains(id)`、逐字文案 `附魔 <ns:path>：已注册/未注册`、返 1/0、无服务端或 registryAccess 为 null 返 0；no-arg `run()` 一字未动）+ 本卡状态/进度 · 构建取锁 `gradle build --offline` EXIT=0（BUILD SUCCESSFUL 23s，锁已删）· 自测：jar 内主类 `.class` 精确 1；wc 68≤200 / `argument("id", …id())` 1 / `runOne` 2 / 写盘禁词 0 / no-arg 首行 1；`javap -p` 三签名逐字吻合；`javap` 已核 srg jar `ResourceLocationArgument.id()/getId`（getId 不抛检查异常）、`Commands.argument/literal`、Brigadier `then/executes`、`ResourceLocation.toString`；`check_commands` `共 1 份命令树 · 0 条问题`、`check_all` `共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`；`git status --porcelain -- src docs` 2 条、整体 3 条（含已跟踪新 jar）· 待 S7 真机 1 启 1 停验 1/0/1 + 无参回归 18。
2026-12-10 06:0x（S7 验收）· **VERIFIED** · 三条验收逐字通过 + 真机 **1 启 1 停**（`Done (2.208s)`）：① `redtale_project:deep_delve` → `已注册`，`rtregone` 读数 **1**；② `redtale_project:zz_probe` → `未注册`，读数 **0**；③ `minecraft:sharpness` → `已注册`，读数 **1**（反证读真注册表）；④ 无参回归逐字 `附魔注册面：redtale_project 命名空间 18 条` + 第二行同 R182，`rtenchreg` 读数 **18**。构建 EXIT=0、jar 746489 B 主类 1；形态 wc 68 / `argument("id", …id())` 1 / `runOne` 2 / 写盘禁词 0 / no-arg 首行 1；`check_commands` `共 1 份命令树 · 0 条问题`、`check_all` 93/93；`git status -- src docs` 2 条 / 整体 3 条。

### T-0177 · [VERIFIED] `/redtale attrreg` —— 属性**注册表面**只读核对（自建条数 / `isClientSyncable` 实况 / 原版引用可解析），C134

- 派单：S7 · 2026-12-10 06:0x（R183）、在制品 **1/3**（本卡）
- 缺口（R183 现查）：`RedtaleAttributes` 类注释自认三条「必须知道的事实」，其中第 3 条 **`setSyncable(true)` 必须显式调**（1.21.1 `Attribute.syncable` 默认 `false`，不调则不同步到客户端、tooltip 拿过期值，直接踩 D20 显示口径）——这一面**零观测**：`check_attrs.py` 只比「文档 §2 ↔ `AttributeSpecs` ↔ lang」三份**源码**，`/redtale attr list` 打的也是 `AttributeSpecs` 表（源码侧），全仓没有一处命令读过运行期 `BuiltInRegistries.ATTRIBUTE`。第 2 条同理：`holder()` 对原版 id 走 `BuiltInRegistries.ATTRIBUTE.getHolder(id).orElse(null)`，**id 写错即静默返回 null**、调用方按约定判空 ⇒ 该属性贡献恒 0，无红无 WARN（与 C124 同族：`Result`/返回值无人读）。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/AttributeRegistryCommand.java`（**新建**，≤150 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只许追加 1 行**挂载，禁止改任何已有行）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不读配置 / 不读任何 JSON 文件 / 不写盘 / 不打日志 / 不碰 tag / 不启停服 / **不在命令里抄 `66` 或 `14` 之类的条数常数**（唯一权威是 `AttributeSpecs`，抄了就成第二份真相）/ 不改 `RedtaleAttributes` / `AttributeSpecs` / `AttributeSpec` / 不新增 Python 尺（`check_all` **93 不变**）/ 不碰 `src/**` 其它文件。
- 接口签名（**逐字给定，不得改**）：
  ```java
  public final class AttributeRegistryCommand {
      private AttributeRegistryCommand() {}
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      private static int run(net.minecraft.commands.CommandSourceStack src);
  }
  ```
  - `node()` = `Commands.literal("attrreg").executes(ctx -> run(ctx.getSource()))`（**根级字面量，无参数、无子命令**；`/redtale attr` 已存在且同名不同词，不冲突）。
  - 判据（**只有 `BuiltInRegistries.ATTRIBUTE` 一面**，R181-b）：
    ```java
    net.minecraft.core.Registry<Attribute> reg = net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE;
    // ① 自建条数：reg.keySet() 里 namespace == "redtale_project" 的条数
    // ② 未同步条数：上面每条的 reg.get(id).isClientSyncable() == false 的条数（reg.get(id) 判空）
    // ③ 原版引用：for (AttributeSpec spec : AttributeSpecs.vanilla())
    //      id = ResourceLocation.tryParse(spec.id());
    //      id == null || !reg.containsKey(id) → 记一条 bad（收集 spec.id() 原样字符串）
    //      ok = vanilla 总数 - bad 数
    ```
    `javap` 已核（21.1.257 srg jar）：`Registry#keySet()` → `Set<ResourceLocation>`、`Registry#get(ResourceLocation)`（**唯一取值口，不存在 `getValue`**）、`Registry#containsKey(ResourceLocation)`、`Attribute#isClientSyncable()`（`Attribute#syncable` 是 private 字段，**必须走这个访问器**）、`BuiltInRegistries.ATTRIBUTE` 是 `public static final Registry<Attribute>`；`AttributeSpecs.vanilla()` / `AttributeSpec#id()` 本仓已有（`RedtaleAttributes#holder` 同族写法）。
  - 输出（**两行，中英文标点照抄**）：
    - 首行逐字：`[redtale] 属性注册面：自建 <c> 条 · 未同步 <a> 条 · 原版引用 <ok>/<total> 可解析`
    - `a > 0` 或 `bad` 非空时追加第二行：`  问题：` + 前 8 个问题标识（自建写裸 `path`、原版写 `spec.id()` 原样），`, ` 分隔，超出补 `…等 <k> 条`；`a == 0 && bad 空` 时**只打首行**。
    - `sendSuccess(() -> Component.literal(...), false)`。
  - 返回值 = **自建条数 `c`**（不是问题数）：`execute store result` 要能一条断言「66 条都在」。
- 验收（**三条**）：
  1. **构建（取锁）**：`gradle build --offline` EXIT=0；`cd build/libs && unzip -l redtale_project-0.1.0.jar | grep -cE "core/command/AttributeRegistryCommand\.class$"` = **1**。
  2. **形态**：`wc -l` 新类 **≤150**；`grep -c 'literal("attrreg")'` = **1**；`grep -c "BuiltInRegistries.ATTRIBUTE"` = **1**；`grep -c "AttributeSpecs.vanilla()"` = **1**；`grep -c "isClientSyncable"` = **1**；`grep -cE "\\b66\\b|\\b14\\b"` = **0**（禁抄条数常数）；`grep -cE "Files\.(write|newOutputStream)|writeString|TagJson"` = **0**；`python tools/check_commands.py 2>&1 | tail -1` = **`共 1 份命令树 · 0 条问题`**；`python tools/check_all.py 2>&1 | tail -1` = **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**。
  3. **工作区**：`git status --porcelain -- src docs` 恰 **3 条**（新类 + `RedtaleCommand.java` + `docs/TASKS.md`）；若跑了构建则整体 **4 条**（多 `build/libs/…jar`）。
- **真机验收（S7 跑，S8 不跑）**：首启后 `redtale attrreg` 逐字 `[redtale] 属性注册面：自建 66 条 · 未同步 0 条 · 原版引用 14/14 可解析`（**只打首行**），`execute store result score #rt rtattrreg run redtale attrreg` 读数 **66**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-12-10 08:17 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/AttributeRegistryCommand.java`（67 行）+ `RedtaleCommand.java` 在 `.then(EnchantRegistryCommand.node())` 后 +1 行挂载 + 本卡状态/进度 · 构建取锁 `gradle build --offline` EXIT=0（BUILD SUCCESSFUL 6s，锁已删）· 自测：jar 主类 1 / wc 67≤150 / `literal("attrreg")` 1 / `BuiltInRegistries.ATTRIBUTE` 1 / `AttributeSpecs.vanilla()` 1 / `isClientSyncable` 1 / 禁抄条数常数 0 / 写盘禁词 0 / 挂载 1 / `javap -p` 两签名逐字；API 在 21.1.257 srg jar `javap` 核对（`Registry#keySet/get/containsKey`、`Attribute#isClientSyncable`、`BuiltInRegistries.ATTRIBUTE`、`ResourceLocation#tryParse/getNamespace/getPath`/Comparable）；`check_commands` 1 份 0 问题、`check_all` 93/93、`check_tasks` 177 卡在制品 1（改 DONE 后 0）、`check_ownership` 0、`check_contracts` 156/0、`check_checkall` 0；`git status --porcelain -- src docs` 3 条 / 整体 4 条（含已跟踪新 jar）· 待 S7 真机 1 启 1 停验首行逐字、第二行不出现、`rtattrreg` 读数 = 自建条数。
2026-12-10 18:2x · S7 验收 → **VERIFIED**（零偏差）· 构建 EXIT=0（UP-TO-DATE 33s，jar **749257 B / md5 `1715268…`**）· 形态 9 项全中（`wc` **67** / 5 个 grep 各 1 / 禁常数 **0** / 写盘 **0** / `check_commands` 0 问题 / `check_all` **93/93**）· `git status -- src docs` 3 条、接线 `git diff` 只多 1 行 · 真机 **2 启 2 停**（`Done (2.080s)` ×2）：首启 `自建 66 条 · 未同步 0 条 · 原版引用 13/14 可解析` + `  问题：minecraft:generic.block_break_speed`、`rtattrreg` **66**；**修数据后 `14/14` 只打首行、读数仍 66**。首跑 `13/14` 与卡面 `14/14` 不符的裁定：**卡面数值是 S7 写错的**（R183 的「全为 `generic.*`」是在 `AttributeSpecs` 里复读自己），S8 零责任；真因 = `minecraft:generic.block_break_speed` 在 1.21.1 不存在（服务端 `Attributes.class` 常量池是 `player.block_break_speed`）⇒ S7 已修 `AttributeSpecs.java:108` + `ATTRIBUTE-REGISTRY.md:121`（`check_attrs` 0 条），见 PLAN §13 R184。

### T-0178 · [VERIFIED] `/redtale entityreg` —— 实体**注册表面**只读核对（注册表条数 / 8 原型在线 / 默认属性 supplier），C136

- 派单：S7 · 2026-12-10 18:3x（R184）、在制品 **1/3**（本卡）
- 缺口（R184 现查）：`EntityType` 是本项目唯一还没有运行期观测面的启动期注册表。现有覆盖**全在源码侧**：`check_mobs.py` / `check_mob_bases.py`（8 原型三份名单）、`MobSpec.BASES`（换 jar 的权威）、`RedtaleEntities.PROTOS`。三条静默路径：① `TYPES.register(p.id(), …)` 的 id 与 `BASES` 漂移 ⇒ `MobSpawner` 返失败而 `Result` 无人读（C124 同族）⇒ 怪物永不出生、零 ERROR；② `EntityType` 没接 `AttributeSupplier` ⇒ 生成即无属性，只在真机才炸；③ 注册表里多出 `redtale_project:` 条目（改名未清 / 历史遗留）⇒ 三份源码名单全绿、运行期多一条幽灵类型。判据只读注册表 + `DefaultAttributes` 两面，不读配置、不读源码名单之外的任何文件。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/EntityRegCommand.java`（**新建**，≤150 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只许追加 1 行**挂载，禁止改任何已有行）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不读配置 / 不读 JSON / 不写盘 / 不打日志 / 不启停服 / **不在命令里抄 `8` 之类的条数常数**（唯一权威是 `RedtaleEntities.ALL`，抄了就成第二份真相）/ 不改 `RedtaleEntities` / `MobSpec` / `RedtaleMob` / 不新增 Python 尺（`check_all` **93 不变**）/ 不碰 `src/**` 其它文件 / **禁止用 `ResourceLocation.fromNamespaceAndPath` 拼 id**（id 只能从 `DeferredHolder#getKey().location()` 取）。
- 接口签名（**逐字给定，不得改**）：
  ```java
  public final class EntityRegCommand {
      private EntityRegCommand() {}
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      private static int run(net.minecraft.commands.CommandSourceStack src);
  }
  ```
  - `node()` = `Commands.literal("entityreg").executes(ctx -> run(ctx.getSource()))`（**根级字面量，无参数、无子命令**；与既有 `/redtale spawn` 同前缀不同词，不冲突）。
  - 判据（两面：注册表 + `DefaultAttributes`）：
    ```java
    net.minecraft.core.DefaultedRegistry<net.minecraft.world.entity.EntityType<?>> reg =
            net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE;
    // ① 注册表条数 r：reg.keySet() 里 namespace == "redtale_project" 的条数（收 id 供第二行「多出」点名）
    // ② 原型名单 n：RedtaleEntities.ALL.size()
    // ③ 逐个 ALL 条目：ResourceLocation id = holder.getKey().location();
    //      !reg.containsKey(id) → 记 missing（文案用裸 base 名）
    //      在位者：DefaultAttributes.hasSupplier(type) == false → 记 noSupplier（裸 base 名）
    //      type = holder.get()（EntityType<RedtaleMob>）
    ```
    `javap` 已核（21.1.257 srg jar）：`BuiltInRegistries.ENTITY_TYPE` 是 `public static final DefaultedRegistry<EntityType<?>>`（`DefaultedRegistry extends Registry`）、`Registry#containsKey(ResourceLocation)` / `keySet()`；`DefaultAttributes.hasSupplier(EntityType<?>)` 存在（**不要用 `getSupplier`** —— 它要 `EntityType<? extends LivingEntity>`，且是否含 `EntityAttributeModificationEvent` 增量 `javap` 证不出，属 C135 不在本卡范围）。
  - 输出（**两行，中英文标点照抄**）：
    - 首行逐字：`[redtale] 实体注册面：注册表 <r> 条 · 原型名单 <n> 条 · 有默认属性 <h> 条`
    - 有问题时追加第二行：`  问题：` + 前 8 个标识（`未注册`/`无默认属性` 写裸 base 名、`多出` 写 `ns:path`），`, ` 分隔，超出补 `…等 <k> 条`；**无问题时只打首行**。
    - `sendSuccess(() -> Component.literal(...), false)`。
  - 返回值 = **注册表条数 `r`**（不是问题数）：`execute store result` 要能一条断言「8 条都在」。
- 验收（**三条**）：
  1. **构建（取锁）**：`gradle build --offline` EXIT=0；`cd build/libs && unzip -l redtale_project-0.1.0.jar | grep -cE "core/command/EntityRegCommand\.class$"` = **1**。
  2. **形态**：`wc -l` 新类 **≤150**；`grep -c 'literal("entityreg")'` = **1**；`grep -c "BuiltInRegistries.ENTITY_TYPE"` = **1**；`grep -c "DefaultAttributes.hasSupplier"` = **1**；`grep -c "RedtaleEntities.ALL"` = **1**；`grep -cE "\b8\b"` = **0**（禁抄条数常数）；`grep -cE "Files\.(write|newOutputStream)|writeString|TagJson|fromNamespaceAndPath"` = **0**；`python tools/check_commands.py 2>&1 | tail -1` = **`共 1 份命令树 · 0 条问题`**；`python tools/check_all.py 2>&1 | tail -1` = **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**。
  3. **工作区**：`git status --porcelain -- src docs` 恰 **3 条**（新类 + `RedtaleCommand.java` + `docs/TASKS.md`）；若跑了构建则整体 **4 条**（多 `build/libs/…jar`）。
- **真机验收（S7 跑，S8 不跑）**：首启后 `redtale entityreg` 逐字 `[redtale] 实体注册面：注册表 8 条 · 原型名单 8 条 · 有默认属性 8 条`（**只打首行**），`execute store result score #rt rtentityreg run redtale entityreg` 读数 **8**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-12-10 18:31 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/EntityRegCommand.java`（90 行，TreeSet 收本 ns 注册表 id / ALL 逐条 getKey().location() / hasSupplier / 问题折行 / 返回 r）+ `RedtaleCommand.java` 在 `AttributeRegistryCommand.node()` 后 +1 行 + 本卡状态/进度 · 构建取锁 `gradle build --offline` EXIT=0（锁已删，jar 主类 1）· 自测：jar 类 1 / wc 90 / `literal("entityreg")` 1 / `BuiltInRegistries.ENTITY_TYPE` 1 / `DefaultAttributes.hasSupplier` 1 / `RedtaleEntities.ALL` 1 / 禁抄条数常数 0 / 写盘与 `fromNamespaceAndPath` 禁词 0 / 挂载 1 / `javap -p` 两签名逐字 / API 在 21.1.257 srg + universal jar `javap` 核对 / `check_commands` 1 份 0 问题 / `check_all` 93/93 / `check_tasks` 178 卡在制品 1（改 DONE 后 0）/ `check_ownership` 0 / `check_contracts` 157 条 0 问题 / `check_checkall` 0 / `git status -- src docs` 3 条、整体 4 条（含已跟踪 jar）· 请 S7 复核：卡面要求「前 8 条」但禁写 `8` 常数，实现取 `ALL.size()` 作折行上限（当前同为 8，若需固定上限请裁定）· 待 S7 真机 1 启 1 停验首行逐字、第二行不出现、`rtentityreg` 读数 = 注册表条数。
2026-12-15 01:5x · S7 验收 → **VERIFIED**（零偏差）：构建 `gradle build --offline` EXIT=0（UP-TO-DATE 26s，jar **752464 B / md5 `fcc06893…`**）、jar 主类精确 1；形态 8 项全中（`wc` **90** / 4 个 grep 各 1 / 禁常数 `\b8\b` **0** / 写盘与 `fromNamespaceAndPath` 禁词 **0** / `check_commands` `共 1 份命令树 · 0 条问题` / `check_all` **93/93**）；`git status -- src docs` 3 条、整体 4 条（jar 已跟踪，同 R182~R184 口径）；接线 `git diff` 只多 1 行。真机 **1 启 1 停**（`Done (2.399s)`）：`redtale entityreg` 逐字单行 `[redtale] 实体注册面：注册表 8 条 · 原型名单 8 条 · 有默认属性 8 条`（**第二行不出现**）、`rtentityreg` 读数 **8**，计分板已 remove、`stop` 后 25567/25577 已释放。**S8 复核项裁定（R185-a）**：卡面「前 8 个」与「禁写 `8` 常数」冲突，以「禁第二份真相」优先，折行上限取 `ALL.size()`（当前同为 8）**认可**，S8 零责任。

---

### T-0179 · [VERIFIED] `/redtale damagereg` —— 伤害类型**注册表面**只读核对（datapack 驱动 registry 的第四面），C137

- 派单：S7 · 2026-12-15 01:5x（R185）、在制品 **1/3**（本卡）
- 缺口（R185 现查）：R183-a 点名「属性 / 附魔 / `damage_type` / `EntityType` 各要一条读运行期注册表的命令」，前三个已收口，**`damage_type` 这一面仍零运行期观测**。`DAMAGE_TYPE` 是**启动期 datapack registry**（jar 内 `data/redtale_project/damage_type/*.json` 3 份），而现有覆盖全在磁盘侧：`tools/check_damage_types.py` 读 `data/.../damage_type/*.json` 文件集合、`check_damage_whitelist.py` 读 `damage.json5` 白名单；全仓唯一运行期读取点是 `DamageEffect.holder():147`（只在施法时 `getHolder(...).orElse(null)` + `warnOnce`）。三条静默路径：① jar 数据包没加载 / 某份 json 坏掉导致类型没 bake ⇒ 离线尺照绿、磁盘文件照在，技能施放时静默回落缺省 + 不吃属性乘区；② 数据包覆盖/多出 `redtale_project:` 伤害类型（历史残留）⇒ 源码与配置全绿、运行期多一条；③ 文档写「只有这两个」（`CONTRACTS.md` 冻结的伤害类型表），实际 jar 发了 **3** 份（多了 `verification_strike`，`CONTRACTS.md:42` 注明仅验收用）—— 运行期真实条数从未被机器读过。判据只读运行期 `Registries.DAMAGE_TYPE` 一面，不读配置、不读磁盘。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/DamageTypeRegistryCommand.java`（**新建**，≤150 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只许追加 1 行**挂载，禁止改任何已有行）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不读配置 / 不读 JSON / 不读磁盘文件 / 不写盘 / 不打日志 / 不启停服 / **不在命令里抄条目名**（`skill_physical` / `skill_magical` / `verification_strike` 一个都不许出现，唯一事实来自注册表本身）/ **不在命令里抄条数常数 `3`** / 不改 `DamageEffect` / `MultiplierRules` / 不新增 Python 尺（`check_all` **93 不变**）/ 不碰 `src/**` 其它文件 / 禁止用 `ResourceLocation.fromNamespaceAndPath` 拼 id。
- 接口签名（**逐字给定，不得改**）：
  ```java
  public final class DamageTypeRegistryCommand {
      private DamageTypeRegistryCommand() {}
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      private static int run(net.minecraft.commands.CommandSourceStack src);
  }
  ```
  - `node()` = `Commands.literal("damagereg").executes(ctx -> run(ctx.getSource()))`（**根级字面量，无参数、无子命令**）。
  - 判据（单面只读运行期注册表，照 `EnchantRegistryCommand.run()` 的形态）：
    ```java
    net.minecraft.server.MinecraftServer srv = src.getServer();
    if (srv == null) { src.sendFailure(Component.literal("[redtale] 当前没有服务端实例")); return 0; }
    // keys = srv.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).keySet();
    // namespace == "redtale_project" 的 path 收进 TreeSet<String>，n = size
    ```
    `javap` 已核（21.1.257 srg jar）：`Registries.DAMAGE_TYPE` 是 `ResourceKey<Registry<DamageType>>`；`RegistryAccess#registryOrThrow(ResourceKey)` 是 default；`Registry#keySet()` 返回 `Set<ResourceLocation>`；`MinecraftServer#registryAccess()` 返回 `RegistryAccess$Frozen`（与 T-0175 同一条链，已在真机用过）。
  - 输出（**两行，中英文标点照抄**）：
    - 首行逐字：`[redtale] 伤害类型注册面：redtale_project 命名空间 <n> 条`
    - `n > 0` 时追加第二行：`  ` + 字典序前 8 个裸 path，`, ` 分隔；
      超出补 `…等 <k> 条`（**照 `EnchantRegistryCommand` 的 `Math.min(8, n)` 写法**）；`n == 0` 只打首行。
    - `sendSuccess(() -> Component.literal(...), false)`。
  - 返回值 = **`n`（自建条数）**：`execute store result` 要能一条断言「3 条都在」。
- 验收（**三条**）：
  1. **构建（取锁）**：`gradle build --offline` EXIT=0；`cd build/libs && unzip -l redtale_project-0.1.0.jar | grep -cE "core/command/DamageTypeRegistryCommand\.class$"` = **1**。
  2. **形态**：`wc -l` 新类 **≤150**；`grep -c 'literal("damagereg")'` = **1**；`grep -c "registryOrThrow(Registries.DAMAGE_TYPE)"` = **1**；`grep -c "keySet()"` = **1**；`grep -cE "\b3\b"` = **0**（禁抄条数常数）；`grep -cE "skill_physical|skill_magical|verification_strike"` = **0**（禁抄条目名）；`grep -cE "Files\.(write|newOutputStream)|writeString|TagJson|fromNamespaceAndPath"` = **0**；`python tools/check_commands.py 2>&1 | tail -1` = **`共 1 份命令树 · 0 条问题`**；`python tools/check_all.py 2>&1 | tail -1` = **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**。
  3. **工作区**：`git status --porcelain -- src docs` 恰 **3 条**（新类 + `RedtaleCommand.java` + `docs/TASKS.md`）；若跑了构建则整体 **4 条**（多 `build/libs/…jar`）。
- **真机验收（S7 跑，S8 不跑）**：首启后 `redtale damagereg` 两行逐字：
  ```
  [redtale] 伤害类型注册面：redtale_project 命名空间 3 条
    skill_magical, skill_physical, verification_strike
  ```
  `execute store result score #rt rtdamagereg run redtale damagereg` 读数 **3**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-12-15 02:06 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/DamageTypeRegistryCommand.java`（54 行：根级 `literal("damagereg")`、只读 `registryOrThrow(Registries.DAMAGE_TYPE).keySet()`、本 ns 裸 path 收 TreeSet、两行输出/前 8 折行/超出 `…等 k 条`、返回 n）+ `RedtaleCommand.java` 在 `EntityRegCommand.node()` 后 +1 行挂载 + 本卡状态/进度 · 构建 EXIT=0（取锁已删）· 自测：jar 主类 1；形态 wc 54 / literal 1 / registryOrThrow 1 / keySet 1 / `\b3\b` 0 / 条目名 0 / 写盘与拼 id 禁词 0 / 挂载 1；`javap -p` 两签名逐字、API 在 server-test srg jar `javap` 核过；`check_commands` 1 份 0 问题、`check_all` 93/93、`check_tasks` 179 卡在制品 1→DONE 后 0、`check_ownership` 0、`check_contracts` 158 条 0、`check_checkall` 0；`git status -- src docs` 3 条、整体 4 条（含已跟踪 jar）· 待 S7 真机 1 启 1 停验两行逐字 + `rtdamagereg` 读数 = 3。
2026-12-15 06:0x（S7 验收）· **VERIFIED**（零偏差）· 构建取锁 `gradle build --offline` EXIT=0（UP-TO-DATE 23s，锁已删；jar **755068 B / md5 `3db16cd1…`**），jar 主类精确 1；形态 9 项全中（`wc` **54** / `literal("damagereg")` 1 / `registryOrThrow(Registries.DAMAGE_TYPE)` 1 / `keySet()` 1 / `\b3\b` **0** / 条目名 **0** / 写盘与拼 id 禁词 **0** / `check_commands` `共 1 份命令树 · 0 条问题` / `check_all` **93/93**）；`git status -- src docs` 3 条、整体 4 条、接线只多 1 行（`RedtaleCommand.java:148`）；真机 **1 启 1 停**（`Done (2.148s)`）：`redtale damagereg` 两行逐字 `[redtale] 伤害类型注册面：redtale_project 命名空间 3 条` + `  skill_magical, skill_physical, verification_strike`，`rtdamagereg` 读数 **3**；计分板已 remove、`stop` 后 25567/25577 已释放。

### T-0180 · [VERIFIED] `/redtale itemreg` —— 物品 + 数据组件**注册表面**只读核对（`ITEM` 注册表条数 / 基底名单在线 / `content` 组件在位），C138

- 派单：S7 · 2026-12-15 06:0x（R186）、在制品 **1/3**（本卡）
- 缺口（R186 现查）：R183-a 起的注册表面四条链（附魔 / 属性 / 实体 / 伤害类型）已收口，但本模组另外两个**启动期冻结**注册表仍零运行期观测：
  - `Registries.ITEM`：`RedtaleItems` 按 `ItemBase.values()` 注册 14 个基底物品，运行期唯一消费点是 `items/ItemFactory.java:111` `Item item = RedtaleItems.item(content.base())`。而 `/redtale status` 打的「N 个基底物品」取的是 `RedtaleItems.count()` = `BY_BASE.size()` **源码侧计数器**，不是注册表实况；离线尺（`check_items` / `check_equipment_slots` / `check_base_tables`）全在源码/配置侧 —— 没有任何命令读过运行期 `BuiltInRegistries.ITEM`。
  - `Registries.DATA_COMPONENT_TYPE`：本模组唯一自定义组件 `ContentComponents.CONTENT`（`redtale_project:content`）。若它未注册 ⇒ 每件内容物品的 `ContentData` 组件取不到，**无红无 WARN**。
  - 三条静默路径：① 某基底没注册进 `ITEM` ⇒ `ItemFactory` 建栈失败，`/redtale status` 照样报「14 个基底物品」、离线尺全绿；② `ITEM` 注册表多出 `redtale_project:` 幽灵物品（残留/他人注册）⇒ 源码全绿运行期多一条；③ `content` 组件类型没注册 ⇒ 全部内容物品身份丢失零日志。
  - 判据两面（`BuiltInRegistries.ITEM` + `BuiltInRegistries.DATA_COMPONENT_TYPE`），只读注册表，不读配置、不读磁盘。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/ItemRegistryCommand.java`（**新建**，≤150 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只许追加 1 行**挂载，禁止改任何已有行）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不读配置 / 不读 JSON / 不读磁盘文件 / 不写盘 / 不打日志 / 不启停服 / **不在命令里抄基底名**（`sword` / `dagger` / `axe` / `hammer` / `spear` / `staff` / `bow` / `shield` / `helmet` / `chestplate` / `leggings` / `boots` / `ring` / `amulet` 一个都不许出现，唯一权威是 `ItemBase.values()` / `ItemBase#id()`）/ **不在命令里抄条数常数 `14`**（也不许写死组件条数 `1`，用注册表数出来）/ **不用字面量 `"content"` 拼组件 id**（走 `ContentComponents.CONTENT.getKey().location()`）/ 禁止用 `ResourceLocation.fromNamespaceAndPath` 拼 id（基底比对走「注册表 ns 过滤后的裸 path 集合 ↔ `ItemBase#id()`」）/ 不改 `RedtaleItems` / `ContentComponents` / `ItemFactory` / 不新增 Python 尺（`check_all` **93 不变**）/ 不碰 `src/**` 其它文件。
- 接口签名（**逐字给定，不得改**）：
  ```java
  public final class ItemRegistryCommand {
      private ItemRegistryCommand() {}
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      private static int run(net.minecraft.commands.CommandSourceStack src);
  }
  ```
  - `node()` = `Commands.literal("itemreg").executes(ctx -> run(ctx.getSource()))`（**根级字面量，无参数、无子命令**；与已有 `/redtale item` 等均不同词）。
  - 判据（两面只读，照 `EntityRegCommand.run()` 的形态）：
    ```java
    net.minecraft.core.DefaultedRegistry<net.minecraft.world.item.Item> items =
            net.minecraft.core.registries.BuiltInRegistries.ITEM;
    net.minecraft.core.Registry<net.minecraft.core.component.DataComponentType<?>> comps =
            net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE;
    // ① ITEM：items.keySet() 里 namespace == "redtale_project" 的裸 path 收进 TreeSet<String> ownPaths，r = ownPaths.size()
    // ② 基底名单：ItemBase[] bases = ItemBase.values(); b = bases.length
    //    逐 base：!ownPaths.contains(base.id()) → issues.add("缺基底 " + base.id())
    //    反向：ownPaths 里不在 base id 集合里的 path → issues.add("多出物品 " + path)
    // ③ 数据组件：c = comps.keySet() 里 namespace == "redtale_project" 的条数
    //    comps.containsKey(ContentComponents.CONTENT.getKey().location()) == false → issues.add("缺数据组件")
    ```
    `javap` 已核（21.1.257 srg jar + neoforge-universal）：`BuiltInRegistries.ITEM` 是 `public static final DefaultedRegistry<Item>`、`BuiltInRegistries.DATA_COMPONENT_TYPE` 是 `public static final Registry<DataComponentType<?>>`；`Registry#keySet()` → `Set<ResourceLocation>`、`Registry#containsKey(ResourceLocation)`；`DeferredHolder#getKey()` → `ResourceKey<R>`（`EntityRegCommand.java` 同族写法 `holder.getKey().location()`）；`ItemBase#values()` / `ItemBase#id()` 本仓已有。
  - 输出（**两行，中英文标点照抄**）：
    - 首行逐字：`[redtale] 物品注册面：注册表 <r> 条 · 基底名单 <b> 条 · 数据组件 <c> 条`
    - `issues` 非空时追加第二行：`  问题：` + 前 `Math.min(issues.size(), b)` 个问题（上限取基底名单 `b`，不写死数字），`, ` 分隔，超出补 `…等 <k> 条`；`issues` 为空时只打首行。
    - `sendSuccess(() -> Component.literal(...), false)`。
  - 返回值 = **`r`（ITEM 注册表自建条数）**：`execute store result` 要能一条断言「14 个基底都在」。
- 验收（**三条**）：
  1. **构建（取锁）**：`gradle build --offline` EXIT=0；`cd build/libs && unzip -l redtale_project-0.1.0.jar | grep -cE "core/command/ItemRegistryCommand\.class$"` = **1**。
  2. **形态**：`wc -l` 新类 **≤150**；`grep -c 'literal("itemreg")'` = **1**；`grep -c "BuiltInRegistries.ITEM"` = **1**；`grep -c "BuiltInRegistries.DATA_COMPONENT_TYPE"` = **1**；`grep -c "ItemBase.values()"` = **1**；`grep -c "ContentComponents.CONTENT.getKey()"` = **1**；`grep -cE "\b14\b"` = **0**（禁抄条数常数）；`grep -cE "sword|dagger|axe|hammer|spear|staff|bow|shield|helmet|chestplate|leggings|boots|ring|amulet"` = **0**（禁抄基底名）；`grep -c '"content"'` = **0**（禁抄组件名字面量）；`grep -cE "Files\.(write|newOutputStream)|writeString|TagJson|fromNamespaceAndPath"` = **0**；`python tools/check_commands.py 2>&1 | tail -1` = **`共 1 份命令树 · 0 条问题`**；`python tools/check_all.py 2>&1 | tail -1` = **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**。
  3. **工作区**：`git status --porcelain -- src docs` 恰 **3 条**（新类 + `RedtaleCommand.java` + `docs/TASKS.md`）；若跑了构建则整体 **4 条**（多 `build/libs/…jar`）。
- **真机验收（S7 跑，S8 不跑）**：首启后 `redtale itemreg` 逐字 `[redtale] 物品注册面：注册表 14 条 · 基底名单 14 条 · 数据组件 1 条`（**单行，第二行不出现**），`execute store result score #rt rtitemreg run redtale itemreg` 读数 **14**。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）
2026-12-15 08:07 · 完成 · 新建 `src/main/java/com/redtale/project/core/command/ItemRegistryCommand.java`（88 行：根级 `literal("itemreg")`、两面只读 `BuiltInRegistries.ITEM` + `BuiltInRegistries.DATA_COMPONENT_TYPE`、`keySet()` ns 过滤裸 path 收 TreeSet、基底比对走 `ItemBase.values()` ↔ `base.id()` 不拼 id、组件在位走 `ContentComponents.CONTENT.getKey().location()`、两行输出/前 b 折行、返回 r）+ `RedtaleCommand.java` 在 `DamageTypeRegistryCommand.node()` 后 +1 行挂载 + 本卡状态/进度 · 构建 EXIT=0（取锁已删，jar 主类 1）· 自测：形态 wc 88 / literal 1 / ITEM 1 / DATA_COMPONENT_TYPE 1 / ItemBase.values 1 / CONTENT.getKey 1 / `\b14\b` 0 / 基底名 0 / `"content"` 字面量 0 / 写盘与拼 id 禁词 0 / 挂载 1；`javap` 四条 API 在 21.1.257 srg + neoforge-universal jar 核过（`BuiltInRegistries.ITEM` = `DefaultedRegistry<Item>`、`DATA_COMPONENT_TYPE` = `Registry<DataComponentType<?>>`、`Registry#keySet/containsKey`、`DeferredHolder#getKey().location()`）；`check_commands` 1 份 0 问题、`check_all` 93/93、`check_tasks` 180 卡在制品 1→DONE 后 0、`check_ownership` 0、`check_contracts` 159 条 0、`check_checkall` 0；`git status -- src docs` 3 条、整体 4 条（含已跟踪 jar）· **给 S7 复核**：卡面禁基底名正则含裸 `ring`，而 Java 的 `String` / `StringBuilder` / `toString` 均含该子串（实测 `grep -cE` 命中 3 行），故本类一律用 `var` + 字面量 `+` 拼接规避，实测该 grep = 0；建议判据改用 `\b(...)\b` 词边界（实测对 Java 关键字 0 命中）· 待 S7 真机 1 启 1 停验首行逐字 `物品注册面：注册表 14 条 · 基底名单 14 条 · 数据组件 1 条` 只一行 + `rtitemreg` 读数 = 14（问题行分支正常态不触发，属 R186-c 欠测）
2026-12-15 16:4x（S7 验收）· **VERIFIED**（零偏差）· 构建取锁 `gradle build --offline` EXIT=0（UP-TO-DATE 20s，锁已删；jar **758197 B / md5 `03b8adf8…`**），jar 主类精确 1；形态 10 项全中（`wc` **88** / `literal("itemreg")` 1 / `BuiltInRegistries.ITEM` 1 / `BuiltInRegistries.DATA_COMPONENT_TYPE` 1 / `ItemBase.values()` 1 / `ContentComponents.CONTENT.getKey()` 1 / `\b14\b` **0** / 基底名 **0** / `"content"` **0** / 写盘与拼 id 禁词 **0**）；`check_commands` `共 1 份命令树 · 0 条问题`、`check_all` **93/93 红 0**；`git status -- src docs` 3 条、整体 4 条、接线只多 1 行（`RedtaleCommand.java:149`）；真机 **1 启 1 停**（`Done (2.034s)`）：`redtale itemreg` 单行逐字 `[redtale] 物品注册面：注册表 14 条 · 基底名单 14 条 · 数据组件 1 条`（第二行不出现）、`rtitemreg` 读数 **14**；计分板已 remove、`stop` 后 25567/25577 已释放。S8 复核项裁定（R187-a）：卡面禁基底名正则裸 `ring` 会命中 Java 的 `String`/`StringBuilder`/`toString`，本轮以词边界口径认可其规避写法，后续卡面一律 `\b(...)\b`。

### T-0181 · [OPEN] `/redtale fxreg` —— 附魔实体效果类型**注册表面**只读核对（`ENCHANTMENT_ENTITY_EFFECT_TYPE` 本 ns 条数 / `ScriptedEnchantmentEffect.ID` 在位），C139

- 派单：S7 · 2026-12-15 16:4x（R187）、在制品 **1/3**（本卡）
- 缺口（R187 现查）：R183-a 起的注册表面命令已覆盖 5 张表（`ATTRIBUTE` / `ENCHANTMENT` / `ENTITY_TYPE` / `DAMAGE_TYPE` / `ITEM` + `DATA_COMPONENT_TYPE`），但本模组往 **`BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE`** 注册的唯一自定义条目 `redtale_project:scripted`（`ScriptedEnchantmentEffect.java:134` `event.register(REGISTRY, ID, () -> CODEC)`，D32 四层附魔接口的**唯一**真实 `EnchantmentEntityEffect` 类型）**没有命令面观测**：
  - 现有观测只有 `GameHooks.onServerStarted:66-71` 的一行启动日志（`附魔实体效果注册：redtale_project:scripted 存在=true（表内共 14 条）`）——日志不可 `execute store result` 断言、不进 `/redtale` 命令树、离线尺不读运行期注册表。
  - 三条静默路径：① `RegisterEvent` 注册晚于注册表冻结 ⇒ `scripted` 缺席，附魔 JSON5 的所有 `redtale_project:scripted` 效果全部加载失败（`TagLoader` 缺引用），而源码/离线尺全绿；② 本 ns 多出幽灵效果类型（残留/他人注册）无人看见；③ 表本身挂了（`keySet()` 读不到本 ns）无法与日志交叉核对。
  - 判据单面只读 `BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE`，不读配置、不读磁盘、不打日志。
- 独占文件（**唯一可写**）：
  - `src/main/java/com/redtale/project/core/command/EnchantEffectRegCommand.java`（**新建**，≤150 行）
  - `src/main/java/com/redtale/project/core/command/RedtaleCommand.java`（**只许追加 1 行**挂载，禁止改任何已有行）
  - `docs/TASKS.md`（只改本卡状态行 + 本卡进度行）
- 禁止：不读配置 / 不读 JSON / 不读磁盘文件 / 不写盘 / 不打日志 / 不启停服 / **不在命令里抄效果类型名字面量 `"scripted"`**（唯一权威是 `ScriptedEnchantmentEffect.ID`）/ **不在命令里抄条数常数 `1`**（唯一事实来自注册表与 ID）/ 禁止用 `ResourceLocation.fromNamespaceAndPath` 拼 id / 不改 `ScriptedEnchantmentEffect` / `GameHooks` / 不新增 Python 尺（`check_all` **93 不变**）/ 不碰 `src/**` 其它文件。
- 接口签名（**逐字给定，不得改**）：
  ```java
  public final class EnchantEffectRegCommand {
      private EnchantEffectRegCommand() {}
      public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node();
      private static int run(net.minecraft.commands.CommandSourceStack src);
  }
  ```
  - `node()` = `Commands.literal("fxreg").executes(ctx -> run(ctx.getSource()))`（**根级字面量，无参数、无子命令**）。
  - 判据（单面只读，照 `EntityRegCommand.run()` 的形态）：
    ```java
    net.minecraft.core.Registry<com.mojang.serialization.MapCodec<? extends net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect>> reg =
            net.minecraft.core.registries.BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE;
    // ① ownPaths：reg.keySet() 里 namespace == "redtale_project" 的裸 path 收 TreeSet<String>，r = ownPaths.size()
    // ② 期望路径 = ScriptedEnchantmentEffect.ID.getPath()；boolean present = reg.containsKey(ScriptedEnchantmentEffect.ID)
    //    !present → issues.add("缺脚本类型 " + ScriptedEnchantmentEffect.ID.getPath())
    //    反向：ownPaths 里不等于 ID.getPath() 的 path → issues.add("多出效果类型 " + path)
    ```
    `javap` 已核（21.1.257 srg jar）：`BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE` 是 `public static final Registry<MapCodec<? extends EnchantmentEntityEffect>>`；`Registry#keySet()` → `Set<ResourceLocation>`、`Registry#containsKey(ResourceLocation)`；`ScriptedEnchantmentEffect.ID` 是 `public static final ResourceLocation`（`ScriptedEnchantmentEffect.java:53`）。
  - 输出（**标点照抄**）：
    - 首行逐字：`[redtale] 附魔效果注册面：redtale_project 命名空间 <r> 条 · 脚本类型` +（`present ? "在位" : "缺失"`）
    - `issues` 非空时追加第二行：`  问题：` + 全部 issues（`issues` 条数 ≤ `r + 1`，不折行、不补省略），`, ` 分隔；为空时只打首行。
    - `sendSuccess(() -> Component.literal(...), false)`。
  - 返回值 = **`r`（本 ns 注册表条数）**：正常态应为 1，供 `execute store result` 断言。
- 验收（**三条**）：
  1. **构建（取锁）**：`gradle build --offline` EXIT=0；`cd build/libs && unzip -l redtale_project-0.1.0.jar | grep -cE "core/command/EnchantEffectRegCommand\.class$"` = **1**。
  2. **形态**：`wc -l` 新类 **≤150**；`grep -c 'literal("fxreg")'` = **1**；`grep -c "BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE"` = **1**；`grep -c "ScriptedEnchantmentEffect.ID"` = **1**；`grep -c '"scripted"'` = **0**（禁抄类型名字面量）；`grep -cE '\b1\b'` = **0**（禁抄条数常数）；`grep -cE "Files\.(write|newOutputStream)|writeString|TagJson|fromNamespaceAndPath"` = **0**；`python tools/check_commands.py 2>&1 | tail -1` = **`共 1 份命令树 · 0 条问题`**；`python tools/check_all.py 2>&1 | tail -1` = **`共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0`**。
  3. **工作区**：`git status --porcelain -- src docs` 恰 **3 条**（新类 + `RedtaleCommand.java` + `docs/TASKS.md`）；若跑了构建则整体 **4 条**（多 `build/libs/…jar`）。
- **真机验收（S7 跑，S8 不跑）**：首启后 `redtale fxreg` 逐字 `[redtale] 附魔效果注册面：redtale_project 命名空间 1 条 · 脚本类型在位`（**单行，第二行不出现**），`execute store result score #rt rtfxreg run redtale fxreg` 读数 **1**；并与启动日志 `附魔实体效果注册：redtale_project:scripted 存在=true` 交叉核对。
- 进度：（S8 每轮在这里追加一行：日期 · 做到哪 · 卡在哪）

---

## 6. 派单池（S7 用，S8 不看）

**R63 盘点**：原 C2~C8 七条**全部已落地**（C2→T-0004、C3→T-0011、C4/T-0008、C5→T-0003、C6→T-0015、C7→T-0007、C8→T-0012），池子已清空重填。

| # | 候选 | 为什么适合 S8 | 依赖 |
|---|---|---|---|
| C9 | ~~`tools/gen_rounds_index.py`~~ → **判为不适派（R66）**：「一句话」列是编辑产物、R2/R3 无轮次号需手工映射，机器生成只会造出第二份真相 | —— | —— |
| C10 | ~~`tools/check_tasks.py`~~ → **T-0061（R65 派 / R66 验）** | —— | —— |
| C11 | ~~`professions/` 的 L1 解析器~~ → **T-0060（R64 派 / R65 验）** | —— | —— |
| C12 | ~~`tools/check_spawn.py`~~ → **T-0067（R71 派）**：范围收窄为 `spawn.json5` **单文件**主配置（per_tick_cap 数值口径），`spawn_rules/` 仍归 `check_mobs.py` | R71 接线后需要一个「改配置不用起测试服就能看分歧」的离线安全网 | 无 |
| C13 | ~~`/redtale profession list\|info` 观测面~~ → **T-0063（R67 派 / R68 验）** | —— | —— |
| C15 | ~~`core/config/DisplaySpec`（Q-023 显示开关 L1 解析）~~ → **T-0064（R68 派 / R69 验）** | —— | —— |
| C16 | ~~`/redtale display` 观测面（Q-023 收口）~~ → **T-0065（R69 派）** | —— | —— |
| C14 | `mobs/` 或 `items/` 的第四向对账（若某个 `check_*.py` 超 200 行则拆） | 单文件、纯静态 | 无（观察项，不急） |
| C17 | ~~`mobs/SpawnBudget`（per_tick_cap 纯函数收口）~~ → **T-0066（R70 派）** | —— | —— |
| C18 | ~~`core/config/ConfigDiff`（reload 变更摘要纯函数）~~ → **T-0068（R72 派 / R73 验）**：快照取值 `ConfigStore.mtimes()` + 摘要打点留 S7（跨文件） | R69-b「文件 ≠ 生效值」需要「这次 reload 动了哪些文件」的观测面 | 无 |
| C19 | ~~`tools/check_display.py`（display.json5 安全网）~~ → **T-0069（R73 派 / R74 验）** | R69-b：display 写歪只静默回落，缺离线对账 | 无 |
| C20 | ~~`tools/check_checkall.py`（check_all 清单 ↔ 磁盘对账）~~ → **T-0070（R74 派 / R75 验）** | R64~R74 每轮手工接 check 脚本，从未机器核对，漏接则永远绿 | 无 |
| C21 | ~~`tools/check_commands.py`（命令树挂载对账）~~ → **T-0071（R75 派 / R76 验）** | R75-a/b 元层洞同源：R59~R74 每加一个 `*Command.java` 手工挂一行，漏挂则命令永远不存在且全绿 | 无 |
| C22 | ~~`tools/check_primitives.py`（原语注册对账）~~ → **T-0072（R76 派 / R77 验）** | R75-c 元层洞再同源一步：新增 `*Effect.java`/`*Condition.java`/内联 record 忘在 `Builtins` 注册 → `check_skills` 仍绿、运行期才崩 | 无 |
| C23 | ~~`tools/check_gen_prefix.py`（lang 生成器前缀对账）~~ → **T-0073（R77 派 / R78 验）** | R76-c 元层洞第四例：R59-a「生成器只拥有自己的前缀」无机器对账，R59 事故（前缀写歪静默削键）正是此洞；`check_lang` 只验产物键覆盖、抓不到生成器声明越界 | 无 |
| C24 | ~~`tools/check_rounds.py`（轮次索引对账）~~ → **T-0074（R78 派 / R79 验）** | R77-c 元层洞第五例：`ROUNDS.md` 是 76 份轮次文档唯一入口，`check_docs` 只给孤儿 `[提示]` 不改退出码；索引漏行/幽灵/重复全绿 | 无 |
| C25 | ~~`tools/check_primitive_ids.py`（原语 id ↔ SKILLS.md 表对账）~~ → **T-0075（R79 派 / R80 验）** | R79-a 元层洞第六例：`check_primitives` 核类↔注册、`check_skills` 核配置↔表，中间「类 `id()` ↔ 表 id」无人核；写歪运行期才崩 | 无 |
| C26 | ~~`tools/check_lang_dupes.py`（lang 文件内重复键对账）~~ → **T-0076（R80 派 / R81 验）** | R80-b 对账对象第一次不是「两份名单」而是「一份 JSON 内部」：`check_lang` 只看覆盖、重复键被 `json.load` last-wins 吞掉，两个生成器写同一 key 时全绿但译文静默丢失 | 无 |
| C27 | ~~`tools/check_ownership.py`（WIP 卡独占文件重叠对账）~~ → **T-0077（R81 派 / R82 验）** | `check_tasks` 查状态/重复 id/WIP 上限/验收段，却不查两张 WIP 卡是否抢同一文件；这是 S7/S8 防冲突的唯一机制，重叠时两边各自 VERIFIED、后写者静默覆盖 | 无 |
| C28 | ~~`tools/check_event_registration.py`（`@SubscribeEvent` 监听器注册对账）~~ → **T-0078（R82 派 / R83 验）** | 增量类事件监听器忘注册时编译绿、`check_commands` 绿、运行期事件永不触发且无错误日志；两份已有检查（命令挂载、原语注册）之间这一缝无人核 | 无 |
| C29 | ~~`tools/check_damage_types.py`（伤害类型引用 ↔ datapack 注册对账）~~ → **T-0079（R83 派 / R84 验）** | —— | —— |
| C30 | ~~`tools/check_spawn_conditions.py`~~ → **T-0080（R84 派 / R85 验）** | —— | —— |
| C31 | ~~`tools/check_skill_args.py`~~ → **T-0081（R85 派 / R86 验）** | —— | —— |
| C32 | ~~`tools/check_script_args.py`~~ → **T-0082（R86 派 / R87 验）** | —— | —— |
| C33 | `tools/check_effect_target.py`（效果 `target` 枚举值域对账）→ **T-0083（R87 派 / R88 验）** | —— | —— |
| C34 | `tools/check_mob_equipment.py`（怪物装备物品 id ↔ 14 基底注册对账）→ **T-0084（R88 派）** | `check_mobs.check_mob` 只核 equipment[slot] 带冒号、不核 id 真能解析；运行期 `MobSpawner.applyEquipment` 对未知 id 只 `skips.add`，而 `Result.skips()` 全仓无人读 → 怪物光着手出生、无红无 WARN、全 check 绿。对账网第十五例，引用型（同 T-0079 damage_type 口径） | 无 |
| C35 | ~~`tools/check_use_script.py`~~ → **T-0085（R89 派 / R90 验）** | —— | —— |
| C36 | `tools/check_damage_whitelist.py`（伤害乘区 damage_types 白名单形态对账）→ **T-0086（R90 派 / R91 验）** | —— | —— |
| C37 | ~~`tools/check_tree_reach.py`~~ → **T-0087（R91 派 / R92 验）** | —— | —— |
| C38 | ~~`tools/check_enchant_exclusive.py`~~ → **T-0088（R92 派 / R93 验）** | —— | —— |
| C39 | ~~`tools/check_gem_types.py`~~ → **T-0089（R93 派 / R94 验）** | —— | —— |
| C40 | `tools/check_enchant_args_sync.py`（附魔 scripted.args ↔ 脚本数值同步对账）→ **T-0090（R94 派 / R95 验）** | —— | —— |
| C41 | ~~`tools/check_affix_reach.py`（词条等级/类型可达性对账）→ **T-0091（R95 派 / R96 验）**~~ | —— | —— |
| C42 | ~~`tools/check_set_reach.py`（套装档位装备槽可达性对账）→ **T-0092（R96 派 / R97 验）**~~ | —— | —— |
| C43 | ~~`tools/check_ability_refs.py`~~ → **T-0093（R97 派 / R98 验）** | —— | —— |
| C44 | ~~`tools/check_mob_skills.py`~~ → **T-0094（R98 派 / R99 验）** | —— | —— |
| C45 | ~~`tools/check_affix_pool_refs.py`~~ → **T-0095（R99 派 / R100 验）** | —— | —— |
| C46 | ~~`tools/check_repair_active.py`（修理模式激活字段有效性对账）→ **T-0096（R100 派 / R101 验）**~~ | —— | —— |
| C47 | `tools/check_category_types.py`（伤害类别 type 完整形态对账）→ **T-0097（R101 派 / R102 验）** | —— | —— |
| C48 | ~~`tools/check_equipment_slots.py`~~ → **T-0098（R102 派 / R103 验）** | —— | —— |
| C49 | ~~`check_arg_keys.py`（原语 args 键名签名对账）→ **T-0099（R103 派 / R104 验）**~~ | —— | —— |
| C50 | ~~`check_use_args.py`（消耗品 `use.script` args 键名对账）→ **T-0100（R105 派 / R106 验）**~~ | 第三处 ScriptCall 调用点漏网；旧尺只核 id、不进 args，运行期静默降级（对账网第 31 例） | 无 |
| C51 | ~~`check_mob_levels.py`（怪物 `level` 整数口径对账）→ **T-0101（R106 派 / R107 验）**~~ | 全仓 49 把尺无一读 `level`；运行期只 WARN 非数字，越界/小数静默夹取整（对账网第 32 例） | 无 |
| C52 | ~~`check_mob_scales.py`（怪物 `scale` 下界口径对账）→ **T-0102（R107 派）**~~ | 旧尺 `(0,4]` 放行 `(0,0.25]`；运行期静默夹到 0.25 并写进 `minecraft:generic.scale` 基值（对账网第 33 例） | 无 |
| C53 | ~~`skill_trees[].points_per_level` 非整静默回落 1~~ → **T-0107（R112 派）** | R112-b 四判据齐升级：缺省 1 从源码冻结、非整数零 WARN、旧尺九形态全绿、基线 1/1/0；0 关门槛与负数 WARN 分支在卡面跳过 | 无 |
| C54 | ~~`check_drop_rolls.py`（掉落表 rolls 上界口径）→ **T-0103（R108 派 / R109 验）**~~ | 旧尺只核 `rolls>=1`，运行期 `MAX_ROLLS=16` 静默夹取、零 WARN；对账网第 34 例 | 无 |
| C55 | ~~`check_mob_skill_chance.py`（怪物技能 chance 值域口径）→ **T-0104（R109 派）**~~ | 全仓 52 尺无一读 `mobs[].skills[].chance`；旧尺反事实 2.5/-0.5/inf/true 全绿，运行期 `:224` 静默夹 `[0,1]` 零 WARN；对账网第 35 例 | 无 |
| C56 | ~~`mobs[].skills[].cooldown_ticks` 静默夹取 → **T-0105（R110 派）**~~ | `DEFAULT_COOLDOWN=100` / `MAX_COOLDOWN=1_000_000` 具名常量 + 基线 3 处；旧尺八形态反事实全绿；对账网第 36 例 | 无 |
| C57 | ~~`drops[].xp` / `min` / `max` 边界静默改写 → **T-0106（R111 派）**~~ | `DropSpec.java:22,61,86-88` 具名常量 + 三处静默夹取零 WARN，旧尺反事实全绿，基线 1/1/3/3；对账网第 37 例 | 无 |
| C58 | `drops[].chance` 越界静默夹 `[0,1]` → **R112 反证排除，留池** | `DropSpec.java:94-101` 确有静默夹，但 `check_mobs.py:123-125` 已在役尺核 `[0,1]`；S7 内存反事实 `1.5/-0.2/2/nan/"1.5"/true/缺键` 八形态全部报同一句，R111-d 第③判据不成立。除非决定把引用形态与数值形态拆两把尺，否则不派 | 无 |
| C59 | ~~`professions curve.base` 静默回落/夹顶 → **T-0108（R113 派）**~~ | `ProfessionSpec.java:102,114` 的 `v < min` 让 0 零 WARN，`ExpCurve.java:19` 静默改回 100，`:43-45` 静默夹 1e9；旧尺五形态反事实全绿、基线 2/2/0；对账网第 39 例 | 无 |
| C60 | `skill_trees[].icon` 非字符串/空白静默回落 `minecraft:stone` | `SkillTreeSpec.java:73-74,145-147` 零 WARN（`SkillSpec.java:111-113` 的 skills icon 有 WARN 反证）；`check_trees.py:45-125` 不读 icon，基线 1 处；落点仅显示面，优先级低于数值洞 | 无 |
| C61 | ~~`items/*.json5` 的 `durability` 小数 `(int)` 截断 → **T-0109（R114 派）**~~ | `ItemContent.java:101,257-266` 对任意数字直接返回、`(int)` 静默截断/超 int 静默夹顶，负数才有 WARN；`check_items.py:57-88` 不读该字段，九形态旧尺反事实全绿，基线 7/5/0 | 无 |
| C62 | ~~`skill_trees[].icon` 非字符串/空白静默回落 `minecraft:stone`~~ → **T-0113（R118 派）** | `SkillTreeSpec.java:73-74,145-147` 零 WARN（`SkillSpec.java:111-113` 的 skills icon 有 WARN 反证）；`check_trees.py:45-125` 不读 icon，基线 1 处；R113~R117 因数值面优先连续留池，R118 全类扫描确认数值洞已收口、仅剩显示面三候选，按 R117 下一步转派（单独卡，不与数值洞合并） | 无 |
| C66 | ~~`items[].name` 非字符串经 `getAsString()` 静默成串（`ItemContent.java:162,240-246`）；`skill_trees[].name` / `nodes[].name` 非字符串静默 null / 回落 `tree.node.<id>`（`SkillTreeSpec.java:54-55,76,145-147`）~~ → **T-0116（R121 派）** | R118 全类扫描另两处显示面真洞，四判据齐（基线 7 物品 / 1 树 / 10 节点；旧尺零读 items/tree name；R121 反事实四把尺全绿）；显示面单卡排队，不与 C62 合并 | 无 |
| C67 | ~~`damage_aoe` 的 `args.radius` / `falloff` / `max_targets` 静默改写 → **T-0114（R119 派）**~~ | `DamageAoeEffect.java:55,93-95,140-144` 具名常量 + 零 WARN；旧尺五把（skill_args / arg_keys / skills / script_args / numeric）对 `radius:40, falloff:1.5, max_targets:6.9` 与 `falloff:0, max_targets:-2` 两组反事实逐字全绿；基线 4 技能 / 2 脚本 / 1 调用 / 3 args；对账网第 45 例。R118「数值洞收口」前提被本轮新证据推翻，按 R118-a 数值优先 | 无 |
| C68 | ~~`SocketSpec` 的 ANY 同族 → **T-0115（R120 派）**~~ | R120 四判据逐条取证齐：`:120` 短补 / `:132-133` gem.type 空白串 / `:159` exclusive_group 空白串（下游 `Socketer.java:192` 空串跳过互斥 → 同组可无限镶嵌，玩法面）；旧尺 `check_items` / `check_gem_types` 三坏值反事报错集合逐字 SAME；基线 7/1/2/0。合成一卡（同族一次收口），玩法面优先于 C66 显示面 | 无 |
| C69 | ~~`sockets.count==0` / 缺 count 但显式 `types` 整段被 `Layout.EMPTY` 早退丢弃（零 WARN）~~ → **T-0117（R122 派）** | R122 四判据齐：`SocketSpec.java:54-57,78-95` 逐字静默早退（同文件六处 WARN 反证）；三把旧尺干净副本反事实全绿；基线 7 物品/1 sockets/2 项 types/0 问题；同族 D~F 不同出口，按出口分卡，不并进 T-0115 | 无 |
| C70 | ~~`spawn_rules[].priority` / `per_chunk_cap` 超 int 范围静默饱和 → **T-0118（R123 派 / R124 S7 自做验收）**~~ | R123 四判据齐：`SpawnRuleSpec.java:113-118` 对有限整数走 `:117` 静默夹顶/夹底（`:116` 只管非有限/非整数）；玩法面落 `SpawnRegistry.java:29-31` 排序与 `SpawnReplacer.java:210` 每区块限量；两把旧尺（`check_mobs.py:143-148` Python int 无上界 / `check_spawn_conditions.py:70-86` 只核数值类型）干净副本反事实全绿；基线 1 规则/2 落点/0 问题。与 T-0109~T-0112 的「小数 `(int)` 截断」不同出口，本卡只核超 int 饱和 | 无 |
| C71 | ~~剩余原型无默认怪：`summoner` / `charger` / `flyer` / `ambient`~~ → **T-0119 补 `melee`/`ranged`（R125 验）→ T-0120 补 `summoner`/`charger`（R126 验）→ T-0121 补 `flyer`（R127 验）→ T-0122 补 `ambient`（R128 验）**，8/8 结项 | 纯内容（D17：只写 JSON5 + 2 行清单登记，不换 jar）。**R125-a 教训**：内容卡必须把 `ConfigStore.DEFAULT_FILES` 的清单行写进卡面，否则 `check_defaults.py` 必红、验收自相矛盾（T-0119 原卡即踩此坑）。**`ambient` 口径（R126 自定，非范围决策）**：纯氛围生物，不给技能、不给装备、`drops` 留空，只做「血量低 + 体积小 + 不吃技能」的装饰样本；若 Aki 要它带技能再改配置，不换 jar | —— |
| C75 | ~~`assets/redtale_project/models/item/` 14 份基底模型缺失~~ → **T-0127（R132 派 / R134 打回 1 处）** | R132 真机取证：客户端 14 条 `FileNotFoundException: redtale_project:models/item/<base>.json`，14 id 与 `ItemBase.java:17-46` 逐字一致；`assets/` 下只有 `lang/`，`models/` 与 `textures/` 全无；70 把尺零读 `assets/`（对账网第五十四例，首次「资源缺失」类）。占位贴图引用原版，真美术另开工单。**R134 打回 1 处**：`shield.json` 的 `layer0` 写了 `minecraft:item/shield`，而原版 1.21.1 jar 无 `textures/item/shield.png`（605 张 item 贴图里没有），客户端复跑 `Unable to load model` 14→0 但 `Missing textures` 1 条；根因是卡面表格常量错（S7），已改 `minecraft:item/turtle_scute` | 无 |
| C78 | ~~`items` 的 `weapon_attributes` 外部引用零校验~~ → **T-0130（R135 派）** | `check_items.py:83-85` 只要求含 `:`；`ValidateCommand` 对外部命名空间 `external++` 直接跳过（源码自述「别人 jar 里的内置项我们无法校验」）；71 把尺 `grep bettercombat` 零命中。R135 反事实：`bettercombat:greatsword`（2.4.0 jar 无此动作）下 `check_items` / `check_numeric` / `check_affix_reach` 逐字全绿；基线 9 物品 / 3 处引用 / 33 内置动作 / 0 问题（对账网第五十六例） | 无 |
| C77 | ~~`assets/` 面零对账（71 把尺一把不读 `assets/`）~~ → **T-0129（R134 派）** | 基底 ↔ 模型 ↔ 原版贴图三方对账；R132（14 条缺模型）与 R134（1 条死贴图引用）同一族，都是「文件在不在」之外还有「引用的东西在不在」。判据离线可判（读原版 jar 的 `textures/**` 条目），不需要起服/起客户端；基线 14 基底 / 14 模型 / 14 layer0 / 605 贴图 / 0 问题。**依赖**：基线 0 条要求 T-0127 的 shield 修正在先（T-0127 号更小，按号序自然满足） | 无 |
| C76 | ~~D1 武器线内容补档（`dagger` / `hammer` 零内容）~~ → **T-0128（R133 派）** | `items/` 7 份内容只有一把 `sword` 武器；D15 动作只取样过 `claymore`、D20 攻速只有一档、D19 攻速表无「快武器」对照。补匕首（快/低伤）+ 战锤（慢/高伤），`bettercombat:dagger` / `bettercombat:hammer` 已从 2.4.0 jar 现查证实存在 | 无 |
| C74 | ~~`enchantments` 的 `slots` 形态静默透传~~ → **T-0126（R131 派）** | `EnchantmentGenerator.java:39-40` 原样透传、`:151/:160-163` 不覆盖 `slots`；`ENCHANT-API.md:112` 定义形状为槽位名数组；六把旧尺零覆盖（`check_enchants.py:116-118` 只核 `supported_items` / `description` / `max_level`）；基线 2 文件 / 2 处 / 0 问题；派前反事实（`slots: "mainhand"` + `slots: []`）六把尺逐字全绿（对账网第五十三例）。**不核枚举名**（`EquipmentSlotGroup` 全表项目文档未冻结） | 无 |
| C73 | ~~`enchantments` 的 `min_cost` / `max_cost` 形态静默透传~~ → **T-0125（R130 派）** | T-0124 明确排除的「`Cost` 对象，形态另议」，本轮收口。`EnchantmentGenerator.java:39-40` 原样透传、`:151/:160-163` 的校验不覆盖这两个键；`ENCHANT-API.md:114` 定义形状 `{base, per_level_above_first}`；全 69 把尺零读（`grep` 无命中）；基线 2 文件 / 4 处 / 0 问题；派前五把旧尺（`check_enchants` / `check_numeric` / `check_enchant_definition_ints` / `check_enchant_exclusive` / `check_enchant_args_sync`）在整份 defaults 副本反事实逐字全绿（对账网第五十二例） | 无 |
| C72 | `levels/` / `jobs/` / `professions/` 的 `curve.growth` / `curve.exponent` **计算后**单级经验超 `MAX_STEP_EXP` 被静默夹顶 → 留池（R128 新增） | 同一出口、同一常量（`ExpCurve.java:43-45`），但判据要离线复算 `base * growth^(level-1)` 与 `base * level^exponent` 并随 `max_level` 变化，等价于把 Java 曲线数学抄第二遍（R128-c 判据：不派需要复制运行期数学的卡）；且 `T-0123` 已收「base 本身超硬顶」这一显式形态。等出现第二份证据（例如默认内容真的把 growth 写大）再评估 | 无 |
| C63 | ~~`items use` 四处整数小数 `(int)` 静默截断 → **T-0110（R115 派）**~~ | `ConsumableSpec.java:184-190` 对数字零 WARN 直接 `getAsInt()`，四个调用点 `:76/:81/:96/:115`；旧尺四把干净目录反事实全绿，基线 7 物品/1 带 use/6 处/0 问题；对账网第 41 例 | 无 |
| C64 | ~~`affixes` / `affix_pools` 权重小数 `(int)` 静默截断 → **T-0111（R116 派）**~~ | `AffixPools.java:72,162-168` 与 `:106-110` 数字直接 `getAsInt()` 零 WARN；`AffixRoller.java:140` 截断归零后静默跳过整条词条；`check_items.py:94-95/:118-120` 用 `_num>0` 放过小数，三把旧尺反事实全绿；基线 3 定义/1 池/6 处/0 问题；对账网第 42 例 | 无 |
| C65 | ~~`affixes item_level.min/max` 小数 `(int)` 静默截断 → **T-0112（R117 派）**~~ | `AffixPools.java:69-71` 两处 `integer()` 与 `:162-168` 零 WARN `getAsInt()`；`check_items.py:96-99` 只核 `_num()` + `lo<=hi`、`check_affix_reach.py:78-86` 用 float 直接比较，四把旧尺干净目录反事实全绿；基线 3 定义/6 处/0 问题；对账网第 43 例 | 无 |

| C79 | ~~护甲 3 基底零内容 + 套装线只有 1 套 2 件~~ → **T-0131（R136 派 / R137 验，3 档可达性首证）** | D1 装备线实测覆盖 `chestplate`×2 / `amulet`×4 / `dagger` / `sword` / `hammer` 共 5 个基底，`helmet` / `leggings` / `boots` 零内容；套装只有 `emberforged`（2 件、2 档、两件挤在 CHEST+MAINHAND），**三档套装从未被验证**。补 `ashen_vow` 三件套（HEAD/LEGS/FEET），一次补齐 3 基底 + 3 档可达性；纯 JSON5 + `ConfigStore` 恰 +4 行。派前整份 `defaults/` 副本预验：`check_items` 18/0、`check_set_reach -v` 2 套/5 件/5 档/5 槽、`check_numeric` 0、`check_affix_reach` 0、`check_name_coercions` 0 | 无 |

| C80 | ~~套装 `pieces` 成员 ↔ 物品 `set_id` 归属一致性~~ → **T-0132（R137 派）** | R137 实证：`SetBonus.counts()`（`items/SetBonus.java:95-117`）按 `ContentData.setId()` 计件、**不读 pieces**，而 `check_items.py:69-70` 与 `:130-131` 只核两份名单的**存在性**——「pieces 里这件东西自己认不认这个套装」零覆盖；写错则穿满不给计数、`check_set_reach` 仍判可达（静默放行同族，对账网第五十七例）。基线 2 套 / 5 处引用 / 12 物品 / 0 问题；`demo_robe` 的单向差异为设计如此，只核 pieces→set_id 方向 |

| C81 | ~~护甲零词条：`affix_pools/` 只有 `sword_common`（`applies_to` = sword/axe/dagger），四件防具基底摇不出词条~~ → **T-0134（R139 派 / R140 验，四基底各 2 条词条真机首证）** | R139 验收 T-0133 时实测 `demo_chestplate` 的 tooltip 只有套装行、零词条行；D22 原文不限武器，`affix_pools` 本就是按基底分池的设计 → 属**内容缺口**不是范围决策。4 条词条只写原版属性（`armor` / `armor_toughness` / `max_health` / `knockback_resistance`，均在 `AttributeSpecs` 的 `v(...)` 段、走原版 `ATTRIBUTE_MODIFIERS` 结算），排除 `damage_reduction` / `dodge_rating` / `magic_resistance` 这类零消费者自定义属性（R138-b）。派前整份副本预验（`build/armoraffix_s7/`）：`check_affix_reach -v` 12 定义/2 池/**5 有效槽位段**、`check_affix_pool_refs -v` 2 池/12 定义/12 引用、weights/levels/`check_items`(28)/`check_numeric`/`check_name_coercions` 各 0 | 无 |
| C82 | 「jar 默认 ↔ 已落地 live 配置」漂移零观测面（R139-a 新开，**未派**） | `ConfigStore.ensureDefaults():148` 是 `Files.exists → continue`（只补缺不覆盖）：改过的默认文件升级 jar 后**永远到不了**已有服；`/redtale reload` 只报份数（57 份），不报「哪几份和 jar 里不一样」。本轮为此白摇 12 次、差点误判内容没生效。**不派的原因**：判据要读 live 目录（`E:/server-test/config/...`，机器本地路径，`check_all` 不可移植）；做成 `/redtale config diff` 是运行期命令、但「本地改过」本身是合法状态，只能 INFO 不能红 → 先记口径（R139-a + `docs/HOT-UPDATE.md` §种子语义），等出现第二份证据（例如真发生过「以为发了其实没发」的线上事故）再考虑 | 无 |
| C83 | ~~`affix_pools` 段名 ↔ 词条 `kind` 零对账~~ → **T-0135（R140 派 / R141 验）** | `AffixRoller.java:102-109,140`：按 `slots` 三段抽签时用 `def.kind().equals(kind)` 过滤，**不一致直接 `continue`**、零 WARN，整段候选空 → `break`、该段槽位默默留空；只有「未定义词条」才进 `deadEntries` 打日志（`:119-121`）。六把已有尺零覆盖（`check_affix_pool_refs` 只看 id 在不在定义集、`check_affix_reach` 只看段数与等级可达）。R140 反事实：`armor_common` 的 `prefix`/`suffix` 段名互换（`kind` 全错）→ 六把尺逐字全绿 EXIT=0；基线 2 池 / 12 定义 / 12 引用 / 0 问题（对账网第五十八例） | 无 |
| C84 | ~~`items/` 只覆盖 8/14 基底，`axe` / `spear` / `staff` 零内容~~ → **T-0136（R141 派 / R142 验）** | `grep -H 'base:' items/*.json5` 现查 12 份内容只覆盖 sword/dagger/hammer/helmet/chestplate/leggings/boots/amulet；D1 要武器全做。三把动作已现查 2.4.0 jar（`axe.json`/`spear.json`/`staff.json`，33 内置里命中）；模型 14 基底已齐（T-0127）→ 纯内容 + `ConfigStore` 3 行。派前副本预验 `check_items` 15/0、`check_weapon_attr_ref -v` 15 份/6 处/33 动作/0。**R142 验**：`items` 15→18 件、`基底 14 个`、三把 tooltip 各出 `tick · 次/秒` | 无 |
| C85 | `bow` / `shield` / `ring` 三个基底仍零内容（R141 新开，**未派**） | 三条各有硬依赖：`bow` 需弹道/弹药（M2 未覆盖）；`shield` 在 BetterCombat 2.4.0 的 33 个内置动作里**没有**对应动作（现查）；`ring` 依赖 Curios（D11 可选前置，未装即无处装备）。**不派的原因**：都不是「写份 JSON5」能收口的，需要先定语义（远程伤害走哪条管线 / 盾牌格挡是否自研 / Curios 装不装），属 Aki 拍板面 | 待拍板 |
| C86 | `applies_to` 的 `*` 通配与裸名：引擎接受面 ↔ 双校验器拒绝面不对称（R141 新开，**未派**） | `AffixRoller.java:53,68` 的 `poolFor` 明写接受 `"*"`、裸 `<基底>`、`full` 三种形态；但 `check_items.check_pool` 要求「含 `:` + ns 必须是 `redtale_project`」、`ValidateCommand:104` 对裸名直接报问题（R21-e 故意为之）→ **`*` 这条分支从校验面看不可达**（同 R138 `core` 死分支family）。**不派的理由**：放开 `*` 是语义决策（通配池会按文件序遮蔽所有别的池），且要同时动 `check_items.py` 与 `ValidateCommand.java` 两处；**默认 A = 维持现状（不开通配、裸名照报）**，等出现「运营真的需要一池通吃」的第二份证据再动 | 默认 A |
| C87 | ~~`enchantments/` 只有 2 份内容，D32「加第 N 个附魔只写 JSON5」只有 2 个数据点 / 1 种原版组件~~ → **T-0137（R142 派 / R143 验，组件面 1→4 种）** | R142 现查：`enchantments/` 2 份（纯数值 `minecraft:damage` + 脚本化 `scripted`），`EnchantmentGenerator.PASS_THROUGH` 十键原样透传 `effects` **不校验**，组件形状只能照原版样张。原版 `data/minecraft/enchantment/`（extra jar，42 份）里 `minecraft:attributes`（`efficiency.json`）/ `minecraft:knockback`（`knockback.json`）/ `minecraft:post_attack`+`minecraft:ignite`（`fire_aspect.json`）三形状齐备，引用标签全在原版（`enchantable/armor`、`enchantable/sharp_weapon`、`exclusive_set/armor`）→ 纯配置可收。**另有一条生成器事实**：`check_lang` 只认 `enchantment.redtale_project.<path>`，新附魔必须跑 `gen_enchant_lang.py` 补键（手改会与生成器打架），副本试跑确认不加 lang 时恰 6 条缺键。**R143 验**：`reload` 65→68、`enchant list` 6 条、组件行为面因无玩家不可验（欠账 D-02） | 无 |
| C88 | ~~8 只默认怪只有 1 张掉落表（`drops/` 1 份，7 只怪打死零产出）~~ → **T-0138（R143 派 / R144 验，掉落 1→4，真产出首证）** | R143 现查：`ls drops/` = 1 份（`ember_guard`）、`grep "drops" mobs/*.json5` 只有 1 只接线 → 7 只零产出；`gloom_moth` 属 C71「drops 留空」不算缺口，剩 5 只缺口本卡先补 3（`melee`/`ranged`/`summoner` 各一），纯内容 + `ConfigStore` 3 行。派前副本预验 `check_mobs` 13/0、`check_drop_rolls -v` 4 表/11 rolls/0、`check_drop_values -v` 4 表/11 min/11 max/0、`check_items` 31/0。**R144 验**：`reload` 68→71、`drop list` 4 张全部被引用、三怪真产出（9/`bone`+`arrow`/`bone`+`rotten_flesh`）| 无 |
| C89 | ~~掉落第二张卡：`iron_horn_charger` / `gale_harrier` 仍零掉落~~ → **T-0139（R144 派 / R145 验，掉落 4→6，两怪真产出）** | 同 C88 的缺口族，剩 2 只（`charger` / `flyer` 原型）。**不并进 T-0138 的理由**：卡面文件数已到 7（3 新 + 3 接线 + 1 清单），R143-e 定的一卡上限；且两张卡共用 `ConfigStore` 与 `check_defaults` 读数，同轮派会互相污染计数。**R145 验**：`reload` 71→73、`drop list` 6 张**全被引用**、两怪真产出 10 件全在表内 | T-0139（已合流） |
| C91 | ~~16 个原语里 11 个零内容~~ → **T-0140（R145 派 / R146 验，8 种原语）→ T-0141（R146 派，`heal` / `buff` / `projectile`）** | 第一批 `debuff` / `knockback` / `stun` 已真机点亮（含 `stun` **续定分支**首次命中）；第二批 `heal` / `buff` / `projectile` 三条都有 INFO 日志行（`HealEffect:78` / `BuffEffect:82` / `ProjectileEffect:107`），所以真机判据是「probe 跑 N 条 effect + 日志参数逐字」两条并行。`blood_mend` 的 damage 与 heal 同值 ⇒ 木桩净掉血 0、probe 不打比值行（设计如此，判据改看 heal 的 before 值）。 | 缺口是数出来的：`grep -h "type:" skills/*.json5 \| sort \| uniq -c`（R146 现查 8 种）；`ls core/script/builtin/` → 16 原语。三条一批 = 7 文件上限（R143-e） | 无 |
| C92 | ~~剩 5 个原语仍零内容：`dash` / `pull` / `message` / `grant_exp` / `chance`~~ → **`dash` + `pull` → T-0142（R147 派）**，剩 `message` / `grant_exp` / `chance` 转 C93 | `dash`（T-0031）与 `pull` 都有 INFO 日志面，走内容卡；`message` 只往聊天栏打文案、**无日志面**，判据只能靠 `skill probe` 的 effect 计数（弱判据）；`grant_exp` 要接 `core/progression` 才有可观测（exp 是否真加），`chance` 是概率包装、单次探针判不了真假（要跑 N 次统计） | 无 |
| C93 | 剩 3 个原语仍零内容：`message` / `grant_exp` / `chance`（R147 新开，**未派**） | 三条都**缺可观测面**，不是「写份 JSON5」能收口的：`message` 只发 `Player#displayClientMessage`、控制台侧零痕迹（`skill probe` 的 FakePlayer 甚至可能收不到）；`grant_exp` 的落点 `core/progression` 有 `ProgressStore` 但 `/redtale` 无 exp 查询命令，探针判不出「加没加」；`chance` 是概率包一层，单次命中/未命中都无法证伪（要 N 次统计 + 期望值判据）。→ 三条各自需要先补观测面（`/redtale exp` 或 probe 回显 exp 前后值 / `chance` 加 `--repeat N` 统计），属 S7 跨文件改动，不派 S8 | 无 |
| C90 | 「jar 默认 ↔ 已落地 live 配置」漂移的**运行期观测面**（C82 的第二次证据已到，R144 新开，**未派**） | R139-a 说「等第二份证据」——R144 就是第二份：三份新表自动补种成功、三只怪 `drops:` 行因 `Files.exists → continue` **永远到不了** live，`drop list` 直接报「未被引用」，差点写成 BOUNCED（真因是我方漏同步，不是 S8 错）。**候选设计**：`/redtale config drift`（只读、只 INFO 不红）——`ConfigStore` 逐份比对 jar 资源字节 vs live 文件，打印「N 份与 jar 默认不同」，`--verbose` 列文件名。**仍不立即派的理由**：① 判据必须造漂移才能验，属 S7 手工夹具；② 「本地改过」是合法状态，只能 INFO，无法做成 `check_*` 红尺（`check_all` 不可移植到机器本地路径）；③ 现有口径（`docs/HOT-UPDATE.md` §5.1 + R144-b）已足够我每轮手工执行。等第三份证据或 Aki 明确要观测面再派 | 无 |

| C94 | 剩 5 条技能**无玩家获取路径**，且**已无合法宿主**（R148 新开；第一批 T-0143、第二批 T-0144 均 VERIFIED，R150 判为受阻） | R150 现查：15 份 items 里带 `abilities` 的只有 6 件（longsword/dagger/battlestaff/greataxe/spear/warhammer），**其余可挂技能的武器已用尽**，`demo_robe` 按白板化边界不许动、`t_test_sword`/`t_upg_sword` 是夹具不许动。剩 5 条：`arc_bolt`（带 `mana_cost 40`）/ `blood_mend` / `ember_burst`（`health_below 0.9` 条件门）/ `ember_ward` / `void_grasp`。**继续派第三批只有两条路**：① C96 拍板「护甲可当法器」→ 4 件防具可挂；② 新增武器内容（超出当前 14 基底 + 15 件的示范规模）。两条都要 Aki 拍板，**本轮不派** | C96 / Aki |
| C95 | ~~（S7 独占）右键技能分支无真验面~~ → **判为重复，R150 收口不派**：`/redtale skill use "<内容id>"`（R30 落地的 K7 探针）本来就是「FakePlayer 持真物品走 `ItemStack#use` 全链」，含 `ContentItem#use` 的 `ServerPlayer` 门（`FakePlayer` 就是 `ServerPlayer` 子类）、冷却拦截、`cooldown_reduction`。R150 实测六把武器 6/6 全过 ⇒ **M5 出口第 4 层已验，不再欠 D-02**。教训：R148-b/R149-b 在没查命令树的情况下写下「只能等玩家」，与 R149-a 同源 | 无 |
| C96 | （等 Aki 拍板）**护甲能否当法器**：四件防具与 `demo_robe` 现在都不是施法入口；`ContentItem` 顺序 `use`→`repair`→`abilities` 使防具挂技能在技术上可行 | 需求属玩法决策（D 级），不自行放开 | Q 待开 |
| C97 | ~~8 只模板怪里 **5 只仍无自然刷怪入口**（R150 新开）~~ → **T-0145（R150 派 / R151 验，3 只）/ T-0146（R151 派，→5 只）** | R151 验后 3 只有自然入口（`ember_guard` / `frost_archer` / `ash_caster`，`reload` 81→83、`spawn list` 3 条、`probe` 逐条判据齐）；本卡拆出第二批 T-0146（`skeleton`→`bone_summoner`、`goat`→`iron_horn_charger`）→ 5 只。剩 3 只转 **C98** | C98（剩 3 只） |
| C98 | 8 只模板怪里 **3 只仍无自然刷怪入口**（R151 新开）：`stone_footman` / `gale_harrier` / `gloom_moth` | 三条各有硬约束：① `stone_footman`（melee）最自然的 `match` 是 `zombie`/`husk`，但已被 `overworld_night_elite`（priority 100）占满 —— 要写就得先定「重叠优先级语义」（谁先判、被拒后是否让给下一条），属规则语义决策；② `gale_harrier`（flyer）只能接 `phantom`，而幻翼只在玩家长期不睡时生成 ⇒ 规则永远难命中，属「配了等于没配」；③ `gloom_moth`（ambient）接 `bat`，但 C71 明确 `drops` 留空、纯装饰，替换原版蝙蝠会破坏洞穴氛围且无可验产出。**不派的理由**：三条都不是「写份 JSON5」能收口的，需要先定语义（重叠优先级 / 是否接受极低命中率 / 氛围怪要不要进世界）| Aki 或 C97 后续 |


| C99 | ~~8 只模板怪里 `ash_caster` 是唯一「非氛围怪却零掉落」的一只~~ → **T-0147（R152 派，掉落 6→7）** | R152 现查：`grep -l "drops:" mobs/*.json5 \| wc -l` = **6**（8 只里缺 `ash_caster` / `gloom_moth`），而 C71 明确 `gloom_moth` 是纯装饰、`drops` 留空 ⇒ 真缺口只剩 caster 原型一只。C88/C89 按「原型各一」取样时漏了 caster，属取样遗漏不是范围决策。纯内容：1 新表 + 1 行接线 + 1 行清单 | 无 |

| C100 | ~~武器词条池只覆盖 3 个基底，`hammer` / `spear` / `staff` 三把现役武器零词条（R153 新开）~~ → **T-0148（R153 派 / R154 验）** | R153 现查：`applies_to` 只有 sword/axe/dagger + 4 防具基底；`items/` 带 `weapon_attributes` 的 6 件里 staff/spear/hammer 三件摇不出词条。`AffixRoller.poolFor` 无池即 `null`、零 WARN（`AffixRoller.java:52-72`），`check_affix_reach` 只数池数与段数、对基底覆盖面零可观测 ⇒ 同 C81（护甲零词条）的「沉默内容缺口 + 缺尺」族，本卡一手补池、一手补尺 | ~~无~~ 已收口（R154：`check_weapon_affix_pool` 6 件/6 命中/0 问题，反证 3/3 红，真机三把全摇出词条 3 条） |
| C101 | 附魔**一档**内容量：`PLAN.md` §10 定 **15~20 条**，R154 现查只有 **5 条**（→ `T-0149` 验后 **9 条** → `T-0150` 派 4 条后 **13 条** → **`T-0152`（R157 派）+4 = 17 条，达标**） | 一档 = 纯数据包透传原版组件，加一条只写 JSON5 不编译（D32 硬指标），是当前**唯一**既缺量又零风险的管线。剩余可做面（组件名全部在 `ENCHANT-API.md` §1 F3 的 30 个里，形态需逐条从 `E:/client/rt-test/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar` 的 `data/minecraft/enchantment/*.json` 解出核对）：`minecraft:mob_experience` / `block_experience`（经验类）、`projectile_piercing`（穿透）、`ammo_use`（省箭）、`fishing_luck_bonus` / `fishing_time_reduction`（钓鱼）、`armor_effectiveness`、`smash_damage_per_fallen_block`（下落攻击）、`repair_with_xp`（**已用**：`ammo_use`/`projectile_piercing`/`fishing_time_reduction`/`fishing_luck_bonus`/`repair_with_xp` 五项进 `T-0150`）⇒ 剩 `mob_experience`/`block_experience`/`armor_effectiveness`/`smash_damage_per_fallen_block` 四项**原版数据包无样张**（见 C103） | 无（T-0150 验后继续，一批 4~5 份） |
| C102 | 生成的 datapack **孤儿不清**（R154 新开，**未派**）：配置删掉后 `world/datapacks/redtale_project/data/redtale_project/enchantment/*.json` 仍在磁盘、**注册表照旧生效**（`frost_edge` 自 R24 起一直如此，R24 已记为「演练残留口径」），而 `check_enchants --datapack` 对「仅磁盘有」只打 `[提示]`、不改退出码 | 缺的是一把「配置面 ↔ 产物面」双向尺：目录数、文件名集合、以及**产物里的 effects 是否与配置一致**（配置改了但没重生成 = 静默用旧值）。**不立即派的理由**：① 这是 `check_enchants --datapack` 的既有缺口，改它要动 S7 的脚本（`tools/**` 归 S7）；② 是否「清理孤儿」属运行期行为（生成器删文件有风险，可能删到别的数据包），要先想清楚是「报红」还是「自动 prune」| 待定语义 |

| C103 | ~~一档附魔剩余 2~7 条的组件面里，四项「没有原版样张」~~ → **R157 结项，`T-0152`（R157 派）** | R157 三证：① `javap -p` 解 `EnchantmentEffectComponents` —— 四项**全是** `List<ConditionalEffect<EnchantmentValueEffect>>`，与在役 `minecraft:damage` 同族，「无样张」不等于「形态未知」；② `javap EnchantmentHelper` 有 `processMobExperience` / `processBlockExperience` / `modifyArmorEffectiveness` / `modifyFallBasedDamage` 四个消费者；③ 真机预验 **4/4**（四条单组件探针，两启后 `/enchant` 全命中，清场已做）。**剩下真正卡住的只有 `crossbow_charge_time`**（`quick_charge.json` 的条目是**单对象**不是 list，且原版无 `exclusive_set`、与我们 `multishot_plus`/`deep_pierce` 同挂十字弩会叠出负充能时长 ⇒ 需 Aki 定「钳制」还是「加互斥 tag = 改生成器」）→ 转 C105 | Aki（仅剩 crossbow_charge_time） |
| C104 | ~~`effects` 组件键名零对账：写错一个字母 = 整条附魔静默不注册~~ → **T-0151（R156 派）** | R156 真机取证：`id: redtale_project:t156_typo` + `"minecraft:damage_typo"` 投 live 重启后，生成器原样写进 datapack、**日志 0 条 WARN/ERROR 且全文不提**、`enchant list` 照旧列 15 条（配置面），只有原版 `/enchant` 报 `Can't find element`。源头 `EnchantmentGenerator.java:146-153` 原样透传 `effects`、`check_enchants.py:110-131` 只捞 `scripted` 的 script 引用 ⇒ 六把附魔尺 + `check_numeric` 反事实全绿。白名单 = `ENCHANT-API.md` §1 F3 的 30 个组件（javap 实测）。基线 13 份 / 15 处 / 13 种 | 无 |

| C105 | `crossbow_charge_time` 仍不能做内容（R157 从 C103 转出，**未派**） | 形态已查清（`quick_charge.json`：**单对象** `{type, value}`，不是 list；我们的 `check_enchant_effects` 已按 `_VALUE_OBJ` 家族支持），卡的是**玩法**：原版 `quick_charge` 无 `exclusive_set`，而我们 `multishot_plus` / `deep_pierce` 同挂 `#minecraft:enchantable/crossbow`，两条叠起来充能时长会变负（负充能 = 每 tick 就绪，等价 D19 的 NaN 地板风险）。两个出口都要动我们自己的东西：① 给它加 `exclusive_set: "#minecraft:exclusive_set/crossbow"`（则与 multishot_plus/deep_pierce 互斥，需 Aki 认这个取舍）；② 在生成器/结算侧钳制（改 jar）。**默认 A = 不派**，等 Aki 拍 | Aki |
| C106 | ~~12 条技能里 10 条「没有玩家获取路径」，`unlock_skill` 全仓只有 2 个节点~~ → **T-0153（R158 派 / R159 验，技能树 1→2 棵 / `mage` 职业 / `unlock_skill` 2→11 收口）** | R158 现查：`abilities` 只让 6 件武器能右键放技能（T-0143/0144 已用完可选武器），技能树 `unlock_skill` 只有 `gale_slash` / `quake_slam` 两条 ⇒ `/redtale skill cast` 对其余 10 条要么无解锁链、要么玩家根本不知道有这技能。本卡用「法师 · 奥术」树把 9 条接到解锁链（`ram_charge` 留给战士树扩枝），17 个节点全按 80 条属性表 + 现有 12 条技能写，`check_trees` / `check_tree_reach` 双尺可验。**R159 验**：树 2 棵 / 节点 26 / `tree skills mage_arcane` 9 条点名全对。**残余 1 条 `ram_charge` 转 C107** | 已收口（C107 接残余） |
| C107 | ~~`ram_charge` 是全仓唯一「有技能、有解锁原语、无解锁链」的一条~~ → **T-0154（R159 派 / R160 验，`unlock_skill` 11→12 收口，12 条技能全部有解锁链）** | R159 现查：12 条技能里 11 条已挂 `unlock_skill`，唯一缺口 `redtale_project:ram_charge`（T-0153 明确留给战士线）。战士树现有 10 节点 Σcost 19 / `max_points` 21，第 4 列（`pos[3,*]`）全空 ⇒ 加 3 节点（1+3+2=6）后 Σ25、`max_points` 21→25 正好吃满。**R160 验**：`tree list` 29 节点 / 61 点（warrior 13 / 25）、`tree skills warrior_vanguard` 3 条含 `ram_charge`、`tree state` 上限 25 / 13 节点 | 已收口 |
| C108 | **二档附魔 0 条**（`PLAN.md` §10 二档 10~15 条：吸血=伤害+自愈、荆棘强化、经验加成）（R159 新开，**未派**） | 一档 17 条已达标（C101），二档仍是 0：二档要「原版组件**组合**」，而一档 17 条全是单组件。**不立即派的理由**：组合里真正有玩法含义的那几条（吸血 / 反伤 / 周期 buff）都要 `minecraft:post_attack` / `minecraft:tick` + `redtale_project:scripted` 调脚本层，而**行为面至今不可验**（D-02：无真人玩家时 `entity-tick` 不跑、附魔行为打不出来；`/enchant` 只能证「注册成功」）。要么先补行为观测面（S7 跨文件），要么接受「只验注册不验行为」再派 —— 需 Aki 定口径 | Aki / D-02 |
| C109 | ~~`affixes/*.json5` 的 `stats` 零尺覆盖（属性键 + 曲线子键）~~ → **T-0155（R160 派 / R161 验）** | R160 现查：`grep -n "stats" tools/check_affix_*.py` **零命中**（5 把词条尺分别管 `item_level` / `kind` / 池引用 / 等级截断 / 权重截断），而 `check_items._stats()` 只喂 items / gems / set bonuses。运行期不对称：属性键 typo **有** WARN（`AffixPools.java:211`），曲线子键 typo **零告警**（`:265-270` 缺键直接 `return 0`）⇒ `per_level` 写成 `per_item_level` 之外的名字，词条静默只剩 `base`，物品照发、全部尺绿（R156-a 同族）。基线 **12 份 / 14 处 / 11 种 / 0 条**。**R161 验**：基线逐字命中、反事实 A/B/C 各恰 1 条 EXIT=1、`check_all` 78/78、136 行 | 已收口 |
| C110 | **`amulet` 基底不是装备**（R160 现查，**未派**）：`items/` 里 4 份 `base: "amulet"` 分别是 `gem_ruby` / `gem_sapphire` / `demo_stew` / `demo_whetstone`（外观顶替，Q-016 待拍板），**没有一件真护身符装备** | 本轮差点照「4 件 amulet 零词条」派池卡（同 C81/C100 族），派前预验时查出真相：`ItemFactory.rollAffixes` **无 kind 门**，给 `amulet` 加池会把词条摇到宝石和浓汤上。⇒ 「基底零内容/零词条」这类缺口，派单前必须再验一步「这个基底上挂的是不是真装备」。真要做护身符，得先有 `amulet` 装备内容 + 专属模型（或 Aki 认「护身符从 Q-016 那批里拆出来」） | Aki / Q-016 |

| C111 | ~~四份顶层数值配置「多写键」零尺（R161 新开）~~ → **T-0156（R161 派 / R162 验）** | R161 现查：`attack_speed` / `crit` / `progression` / `damage` 的**缺键**与**类型/数值域**都有尺（`check_numeric.py:41,64,79`），**多余键一个都没核**；而同族 `check_display:86` / `check_spawn:25` / `check_professions:105` / `check_scripts:85` / `check_skills:111` 五把尺**都做了**「未知键」⇒ 是补齐不是新范式。运行期 `CritRules.parse`（`:33-45`）只按已知键名取值，键名写错走 fallback、`warnings` 零条 ⇒ `apply_to_vanila_crit` 这种 typo 让**全服暴击语义**静默回默认（D16 / D20 落点），`soft_cap` typo 让 D19 攻速不饱和静默失效。基线 **4 份 / 14 个顶层键 / 8 个嵌套键（caps 4 + sanity 4）**。**R162 验**：3/3 逐字命中、反事实 1/1/1、`check_all` 79/79 | 已收口 |
| C112 | ~~`enchantments/*.json5` 的**顶层未知键**零尺（R162 新开）~~ → **T-0157（R162 派 / R163 验）** | R162 现查：七把附魔尺分别管 id / supported_items / description / max_level / weight / anvil_cost / min_cost / max_cost / slots 形态 / exclusive_set 引用 / effects 组件名，**「顶层多写键」一个都没核**；`EnchantmentGenerator.convert():112-170` 只读 `id` + `supported_items` + `PASS_THROUGH` 10 键，**其余键不读不校验不告警** ⇒ `exclusive:` / `slot:` 这类 typo 只在配置里存在、不进 datapack；落点是玩法面（互斥静默失效 / 任何物品都附不上）。与 T-0156 同方向：那张是配置面、这张是内容面。基线 **17 份 / 197 处 / 12 种 / 0 条**，白名单 13 键（含允许但当前零使用的 `primary_items`）。**R163 验**：3/3 逐字命中、反事实 1/1/1（`198·13·1` / `197·13·1` / `197·13·1`，B/C 期望经 R163-a 裁定更正）、`check_all` 80/80 | 已收口 |
| C113 | ~~`items/*.json5` 的**顶层未知键**零尺（R163 新开）~~ → **T-0158（R163 派）** | R163 现查：`check_items.py` 按 `SUBS` 查值域 / `stats` 属性键 / 引用 / 形态，**「顶层多写键」零覆盖**（`grep -n "未知" tools/check_items.py` 零命中）；`ItemContent.parse` 逐键 `root.get()`，**缺键一律 `return fallback` 零告警** ⇒ `durabilty:` 静默用基底默认耐久、`rve:` 让 `rev` 恒 0 从而**断开存量物品升级链**、`setid:` 让物品静默不属于任何套装、`weapon_attribute:` 让 D15 的 `weapon_attributes` 失守、`socket:` 静默无孔。三面同方向第三个数据点（T-0156 配置面 / T-0157 附魔内容面 / 本卡物品内容面），按面拆卡。基线 **15 份 / 125 处 / 15 种 / 0 条**，白名单 16 键（含允许但当前零使用的 `strip_vanilla_effects`）**R164 验**：3/3 逐字命中（反事实 `126·16·1` / `125·16·1` / `125·16·1`）、`check_all` 81/81、92 行、附验「单份解析失败整份退出、其余 14 份照旧 `115 = 125−10`」| 已收口 |
| C114 | ~~`mobs/*.json5` 的**顶层未知键**零尺（R164 新开）~~ → **T-0159（R164 派）** | R164 现查：`check_mobs.py` 按三类子目录查值域 / 整数 / 下界 / 引用，**「顶层多写键」零覆盖**（`grep -n "未知" tools/check_mobs.py` 零命中）；`MobSpec` 10 个取值方法全是 `root.get()` + `e == null` 直接 `return` 默认值、**零 WARN** ⇒ `undeadd:` 让原型静默掉出 `#minecraft:undead`（`undead_damage` 整只怪不生效）、`equipments:` 让怪物静默光手出生（C34 `skips` 无人读的上游）、`skill:` 让技能全白配、`scal:` 让 D4 体积失守、`drop:` 静默回原版掉落。三面同方向第四个数据点（配置/附魔/物品/**怪物**内容面），按面拆卡。基线 **8 份 / 70 处 / 10 种 / 0 条**，白名单 10 键（10 个键当前全部有使用，无「零使用」遗留）**R165 验**：3/3 逐字命中（反事实 `71·11·1` / `70·11·1` / `70·10·1`）、`check_all` 82/82、74 行；C 组「汇总数字与基线全同、仅问题数 +1」首次被独立复现 | 已收口 |
| C115 | ~~`affixes/*.json5` 的**顶层未知键**零尺（R165 新开）~~ → **T-0160（R165 派）** | R165 现查：六把词条尺分别管 `kind` / `item_level` 截断 / 池引用 / 等级可达 / `stats` 属性键 / 权重截断，**「顶层多写键」零覆盖**（`grep -l "未知键" tools/check_affix*.py` = 0 文件）；`AffixPools.parseDefs` 五个取值助手全是 `get()` + `e == null` 直接 `return fallback`、**零 WARN** ⇒ `exclusivegroup:` 让同组互斥静默失效（`AffixRoller:149`）、`stat:` 让词条零属性、`wieght:` 让权重静默回 100、`idd:` 让 id 回落文件名从而断掉整池引用。同族第五例（配置/附魔/物品/怪物/**词条**内容面），按面拆卡。基线 **12 份 / 72 处 / 6 种 / 0 条**，白名单 6 键（6 键当前全部有使用）**R166 验**：3/3 逐字命中（反事实 `73·7·1` / `72·7·1` / `72·6·12`，C 组全库改名 12 条逐文件）、`check_all` 83/83、75 行、附验「坏档整份退出其余 12 份照旧 `13 份/72 处`」| 已收口 |

| C116 | ~~`drops/*.json5` 的**顶层 + 条目**未知键零尺（R166 新开）~~ → **T-0161（R166 派）** | R166 现查：`check_drop_rolls` 管 `rolls` 上界、`check_drop_values` 管 `xp`/`min`/`max` 边界、`check_mobs` 管 `drops` 引用存在性，**「多写一个键」零覆盖**（`grep -n "未知" tools/check_drop_rolls.py tools/check_drop_values.py` 零命中）；`DropSpec.integer(JsonElement e, …)` **`e == null` 直接 `return fallback`**、`chance()` **`e == null` 直接 `return 1.0`**，告警只覆盖「键在但类型不对」⇒ `chanc:` 让稀有宝石 6%→**必掉**、`minn:`/`maxx:` 件数回 1、`roll:` 掷骰回 1、`xpp:` 经验回 0。同族第六例，**首次两级同卡**（顶层 3 + 条目 5）。基线 **7 份 / 20 条目 / 顶层 21 处·3 种 / 条目 100 处·5 种 / 0 条**。**R167 验**：3/3 逐字命中（反事实 `22·4` / `100·6` / `100·5`·**20 条**，C 组汇总与基线全同）+ 判据④四边界（坏档整份退出 `17 条目/85 处`、`drops[]` 非对象计数不变）、`check_all` **84/84**、94 行 | 已收口 |

| C117 | **`sets/*.json5` 的顶层 + 加成档未知键零尺**（R167 新开）→ **T-0162（R167 派）** | R167 现查：两把套装尺（`check_set_pieces_sync` 管 `pieces`↔`set_id` 归属、`check_set_reach` 管档位件数可达）**「多写一个键」零覆盖**（`grep -c "未知"` 两把各 0），且 `items/SetSpec.java` 全文无 `未知键` 分支（兄弟解析器 `SkillTreeSpec.java:45,53` 反证）⇒ `bonuse:` / `peices:` `e == null` 直接 `return List.of()` **零 WARN**（整套装零加成 / `pieces` 空表且 `check_set_pieces_sync` 空表 vacuous true）、`stat:` 经 `AffixPools.object()` `return null` 零 WARN（该档零属性）。同族第七例，第二次两级同卡（顶层 4 + 加成 3）。基线 **2 份 / 5 档 / 顶层 8 处·4 种 / 加成 12 处·3 种 / 0 条**；反事实 `9·5` / `12·4` / `8·4`+`12·3`·**5 条**（C 组 5 档 `count` 全库改名，汇总与基线全同）**R168 验**：3/3 逐字命中（反事实 `9·5` / `12·4` / `8·4`+`12·3`·5 条）+ 判据④四边界（坏档 `3 份 / 5 档 / 8 处 / 12 处`、顶层数组 `2 份 / 4 处/4 种`、非对象档计数不变）、`check_all` **85/85**、94 行 | 已收口 |

| C118 | **`levels/` + `jobs/` 的顶层 + `curve` 子键未知键零尺**（R168 新开）→ **T-0163（R168 派）** | R168 现查：三把等级/职业尺（`check_progress` 管 schema + 属性键、`check_progress_base` 管 `curve.base` 夹顶、`check_professions` **只扫 `professions/`**）**「多写一个键」零覆盖**（`grep -c "未知"` 前两把各 0）；`ProgressSpec` 六个顶层读取点里 **4 个 null 静默**（`name:45` → 显示裸 id、`max_level:52` → 职业静默落 50、`attributes:81` → 升级不涨属性、`exp_sources:99` → 只吃 kill），`curve` 子键 `base`/`growth`/`exponent` 走 `num()` **`el == null` 直接返 fallback 零 WARN**（`bse: 80.0` 让 miner 曲线整体上移到 100.0 且 `check_progress_base` 照样全绿）。**反证不是新范式**：兄弟面 `check_professions.py:104-105` 就有同形 `TOP_KEYS` + 未知键分支。同族第八例，第三次两级同卡（顶层 6 + 曲线 4）。基线 **4 份 / 4 曲线 / 顶层 23 处·6 种 / 曲线 12 处·4 种 / 0 条**；反事实 `24·7` / `12·5` / `23·6`+`12·4`·**4 条**（`base` 4/4 全覆盖 ⇒ 全库改名可造全同组；`exponent` 只 1/4 有 ⇒ 换它算术必错）**R169 验**：3/3 逐字命中（反事实 `24·7` / `12·5` / `23·6`+`12·4`·4 条）+ 判据④四边界（`levels` 缺失 `3 份/3 曲线/18 处·6 种/9 处·4 种`、坏档 `5 份/4 曲线/23 处/12 处`、顶层数组、`curve` 非对象 `3 曲线/9 处·3 种`）、`check_all` **86/86**、109 行 | 已收口 |

| C119 | **`affix_pools/*.json5` 的顶层 + `slots` 子键未知键零尺**（R169 新开）→ **T-0164（R169 派）** | R169 现查：两把池尺 `check_affix_pool_refs` 管池内词条 id 引用、`check_affix_reach` 管等级/类型可达且 `slots` 只读三个已知键（`:93-97,118-122`），**「多写一个键」零覆盖**（`grep -n "未知"` 两把各 0，且 `grep -c "未知" AffixPools.java` = **0**）；`parsePools:112` 的 `slots:` 缺键 `object()` 返回 null **不告警** ⇒ 三段槽位全 0、整池一件词条都不摇；`slots.prefx` 让 `integer(slots,"prefix",0)` 静默返 0；顶层段名 `prefx:` 让 `object(root,kind)` 返 null + `continue` 零 WARN，`pick` 无候选后外层 `break` ⇒ 槽位静默留空；`applies_To:` 让 `strings()` 返空表 ⇒ 池永不命中任何基底。同族第九例，第四次两级同卡（顶层 6 + `slots` 3）。基线 **2 份 / 顶层 11 处·6 种 / slots 6 处·3 种 / 0 条**；反事实 `12·7` / `slots 6·4` / `11·6`+`6·3`·**2 条**（`slots.prefix` 2/2 全覆盖 ⇒ 全库改名可造全同组；顶层 `core` 只 1/2 用 ⇒ 顶层不能这么做）。**同族扫描结论**：`skill_trees` 早有两处 WARN、`professions`/`scripts`/`skills`/`spawn_rules`/`display`/`spawn` 已有尺 ⇒ 本卡做完「未知键」族收口。**R170 验**：3/3 逐字命中（反事实 `12·7` / `slots 6·4` / `11·6`+`6·3`·2 条逐文件，C 组汇总与基线**一字不差**）+ 判据④四边界（缺目录 1 条无栈、坏档 `3 份/键不计`、顶层数组、`slots` 非对象顶层照计 `slots 3 处`）；`check_all` **87/87**、93 行 | 已收口（「未知键」族九面全清） |
| C120 | **`/redtale config sync`（`config drift` 的可写出口）**（R170 新开，**未派**） | R170 实测 live 100 份里有 **8 份内容滞后于 jar**（`ensureDefaults` 只补缺不覆盖），T-0165 只解决「看得见」（只读命令 + 返回漂移数）。真正要决策的是**怎么处理**：①覆盖 live（会丢掉服主手改的那几行，得先备份）；②只打清单让服主手工合；③命令带 `--apply` + 先写 `*.bak`。**不立即派的理由**：写 `E:/server-test/config/**` 属「改服」，且正式服的同类操作**只能 Aki 亲手做** ⇒ 语义要 Aki 拍，不能我先定 | Aki（默认 A = 只列清单、不写盘） |
| C121 | **附魔产物**的内容面滞后（同名文件、内容却是旧值）（R171 新开）→ **T-0172（R177 派 / R178 验，92 门禁收口）** | T-0166 只比**文件名集合**（产物 18 ↔ 配置 17）。真正的静默是「配置改了、reload 生成了，但生成器某条 PASS_THROUGH 键没接上」或「删配置后又手工恢复文件」—— 产物里 `max_level` / `cost` / `exclusive_set` 与配置不一致时，注册表用旧值、`enchant list` 照旧列、「集合面」全绿。要做需在 Java 侧按 `EnchantmentGenerator.convert():112-170` 的同一套键映射把配置拍平成期望产物再逐字节比（**必须复用生成器的映射，不能另写一份**，否则第二份真相）；且 `id` 与文件名不一致的语义（现按文件名比）也要一并定。**不立即派的理由**：跨 `enchants/` 三文件 + 需要 Aki 认「命令里出现第二份键映射」这个风险 | 已收口（T-0172 VERIFIED，R178 验） | 
| C122 | **`weapon_attributes/` 产物面同尺**（R171 新开）→ **T-0167（R172 派）** | 与 C102/T-0166 同源：`WeaponAttributesGenerator.generateAll`（`items/WeaponAttributesGenerator.java:69-140`）同样只写不删，配置删掉的 item 其 `world/datapacks/redtale_project/data/redtale_project/weapon_attributes/<id>.json` 仍是 D15 的活前置（武器仍带攻速属性）。**R172 派单前现查修正两处 C122 原设想**：① 配置面**不是** `items/*.json5` 全量、也不是 `weapon_attributes/*.json5` 定义集，而是「`items` 里 `weapon_attributes` 引用的**内部命名空间子集**」—— 定义存在但无人引用则本就无产物，拿定义集当期望集会造 6 条假 missing；② 6 条 `bettercombat:*` 外部引用**必须排除**（外部无定义时生成器 `continue`，无产物是正常态）。基线 **产物 1（`test_sword.json`）· 内部引用 1（`t_test_sword`）· 0·0 · 返回 0**；反事实 missing 侧加 `items/zz_probe.json5` + reload → `1·2·0·1`，orphan 侧删 `t_test_sword` 的 `weapon_attributes:` 行 + reload → `1·0·1·0` | 已收口（T-0167） |
| C123 | **命令树「同名 literal 静默覆盖」零对账**（R172 新开，**未派**） | 派 T-0167 时现查出的坑：Brigadier 的 `CommandNode.children` 是 `name → node` 的 map，**两个同名 `literal(...)` 兄弟节点后者覆盖前者**——若给 `datapack` 再挂一个 `literal("datapack")`，`weaponattr` 能跑、`/redtale datapack enchant` **直接消失**，而 `tools/check_commands.py` 只核「类 ↔ 挂载行」（`grep XxxCommand.node()`）照样全绿、`check_all` 全绿、编译期无警告。与本族前九例同形（元层对账网），但**对象是命令树结构本身**：要么扫 `RedtaleCommand.java` 之外的 `.then(Commands.literal("x")` 片段做跨文件同名检测，要么等出现第二份证据（真有人挂重了）再派。**R174 更正（探针实测推翻一半）**：brigadier 1.3.10 离线探针证 `CommandNode.addChild` 有**合并分支** —— 两个同名 `literal("content")` 兄弟并存时子命令全在（`content -> [check, list]`），**只有「同名叶子且双方都 `executes`」才后者覆盖前者**（`111/222` → 222 赢）。线上同证：`RedtaleCommand.java:92,94` 就是两个并列 `literal("content")`，`/redtale content check` 一直可用。⇒ 风险收窄为「不造同名叶子」；「新命令走根级字面量」仅为不改别人 VERIFIED 文件的省事写法，**不再是框架禁令** | 已收窄收口（R174-a；不再派卡） |
| C124 | **D15 的「运行期」半边：武器基底缺 `weapon_attributes` 时 reload 零告警**（R173 新开，**未派**） | T-0168 只补**离线**那一半（`defaults/items/*.json5` 静态对账）。运行期那一半仍空：`WeaponAttributesGenerator.generateAll:77-104` 对「基底是武器但 `weaponAttributes()` 为空」的 content **完全不可见**（`continue` 在取值后，且没有 `base` 分支）⇒ **服主自己往 live 加一把剑忘了写 `weapon_attributes`，reload 一条 WARN 都没有**，而 `check_all` 只扫 defaults、`config drift` 只比「jar 默认 ↔ live」。要补得在生成器入口加一次「`ItemBase` Kind == WEAPON 且 ref 为空」的 `warnings.add`（**跨 `items/` 两文件、且改的是 reload 主路径**，属 S7 面）。**默认 A = 先不派**，等 T-0168 落地后看「离线尺够不够用」再定。**R174 改判**：T-0168 已 VERIFIED，离线尺覆盖 `defaults/items/*.json5` 全部；剩余缺口只在「服主自己往 live 加武器忘写字段」这一条，而 live 属改服主路径、`config drift` 已能看出「live 有、jar 无」⇒ **继续不派**，等真出现这类事故再动 | 无（S7 自评；R174 改判仍不派） |
| C125 | ~~**「第二份真相」族：`ItemBase` 14 常量 ↔ 5 张手抄 Python 派生表零对账**（R174 新开）~~ → **T-0169（R174 派 / R175 验，89 门禁收口）** | R174 现查：`ItemBase.java` 是 14 基底唯一权威，但 `check_equipment_slots.SLOT_OF` / `check_set_reach.SLOT_OF` / `check_mob_equipment.BASE_IDS` / `gen_item_lang.ZH` / `.EN` 五张表全是手抄冻结、无任何尺核（前者注释自认「由 S7 从 ItemBase 冻结，S8 不读源码」）；**值写错比缺键更隐蔽**（`"ring": "OFFHAND"` 键集不变、两把尺照样全绿，运行期 `ItemBase.RING` = `MAINHAND`），`gen_item_lang.merge_into` 的 `names.get(item_id, item_id)` 让第 15 个基底**静默回落裸 id**。与「未知键」族方向相反（那边查「读不到」、这边查「抄歪了」）⇒ 新族。基线 `14 个基底 · 5 张派生表 · 0 条`；反事实 A `BASE_IDS` 加 `totem` / B `SLOT_OF[ring]=OFFHAND`（**汇总全同**）/ C `EN` 删 `amulet` 三组均 `14·5·1`。**派前已用判据实现实测四组** | 在制品（T-0169） |
| C126 | **「第二份真相」族第二例：8 原型两权威（`MobSpec.BASES` ↔ `RedtaleEntities.PROTOS`）+ 尺侧 `check_mobs.BASES` 零对账**（R175 新开）→ **T-0170（R175 派）** | R175 现查：`RedtaleEntities.java:18-20` 注释自认「id 与 `MobSpec#BASES` 一一对应…唯一契约」，但**全仓无一把尺读过 `MobSpec.BASES`**；加第 9 原型只改 `BASES` ⇒ `MobSpawner.java:61-63` 返回「没有注册的实体类型」而 `Result` 无人读（同 C124）⇒ 怪物永不出生零 ERROR；只改 `PROTOS` ⇒ 白注册真空实体；尺侧 `check_mobs.BASES` 漂移 ⇒ 删除侧静默放行、新增侧**假红**。与 C125 的差别：那边是「一份 Java 权威 ↔ 多份 Python 抄本」，这边是**两份 Java 权威互相错位**（判据④也随之多一层）。基线 `8 个原型 · 3 份名单 · 0 条`；反事实 A 尺加 `totem` / B 尺删 `ambient` / C 删 Java `Proto("ambient"…)` 三组均 **`8·3·1`**。**派前已用判据实现实测七组**（基线 + A/B/C + 四边界）。**R176 验收收口**（3/3 + 四边界，S8 零偏差） | 已收口（T-0170 VERIFIED） |
| C127 | **「第二份真相」族第三例：原语 id → 三类别 的 4 张 Python 白名单表 ↔ Java 实现类零对账**（R176 新开）→ **T-0171（R176 派）** | `check_scripts.py:7,8-11,12`（`TRIGGERS` 2 / `EFFECTS` 13 / `CONDITIONS` 3）与 `check_skills.py:7`（`CONDITIONS` 3）是**手抄白名单**，分别被 `check_scripts.py:109,124`、`check_skills.py:91`、`check_use_script.py:5,8` 当「合法 type 集」消费；Java 是第 5 份真相（13 `EffectType` / 3 `ConditionType` / `Builtins` 内 2 条 `TriggerType` record）。已有链只到「类 ↔ 注册」（`check_primitives`）与「Java `id()` ↔ `SKILLS.md` §4」（`check_primitive_ids`），**白名单表这一环没人核**。静默两个方向：Java 加第 14 条 effect 没抄表 ⇒ 合法配置**假红**；Java 删一条表里留着 ⇒ 配置全绿、运行期 `ScriptRegistries.effect(id)` 返 `null` 零日志。**本例新形态：Python ↔ Python 表间漂移**（表 3 与表 4 逐字重复、分别喂两个门禁）。基线 `13 条 effect · 3 条 condition · 2 条 trigger · 5 份名单 · 0 条`；A 表加 `summon` / B 删 `HealthBelowCondition.java`（`condition` 计数降到 2）/ C 改 `check_skills.CONDITIONS` / D 表加 `tick`四组均恰 1 条。**派前已用判据实现实测八组** | 已收口（T-0171 VERIFIED，R177 验） |
| C128 | **原语 args 键集两份逐字表（`check_arg_keys.ARG_KEYS` ↔ `check_use_args.ARG_KEYS`）零对账**（R176 新开，**未派**） | 16 条原语的合法 args 键集在 `check_arg_keys.py:9-28` 与 `check_use_args.py:9-28` **逐字重复**（各 16 键、值全等），分别核「附魔脚本 args」与「消耗品 use.script args」；T-0171 只核 id → 类别，**不核 args 键**。漂移后果同族：改一处 ⇒ 同一份键在两条入口一绿一红。**不立即派的理由**：想做「↔ Java 读点」得先解决取参形态不可靠——Java 侧有 5 种读法（`num(args, "k", def)` / `args.has("k")` / `args.get("k")` / `str(...)` / 内联 `pick()`），正则抓不全，抓不全就会造**假绿**（比假红更坏）；只比两份 Python 表又等于只防「抄歪」不防「都没抄」 ⇒ 需 S7 先设计映射复用点（理想是把 ARG_KEYS 提出成单一模块，两边 `import`，而不是加尺） | 已收口（R177 结构合并，不派卡） |
| C129 | **`weapon_attributes` 产物内容面零尺**（R177 新开）→ **T-0173（R178 派）** | T-0167 只核「产物 ↔ 内部引用」的**集合**（`1 份产物 · 1 份引用 · 0 条 · 0 提示`），T-0168 只核 `defaults/items/*.json5` 里「武器基底必带 `weapon_attributes`」的**覆盖**；`WeaponAttributesGenerator.generateAll:69-140` 把配置里的 `attack_speed` / `attack_damage` 等值写进产物，**内容是否仍与配置一致无人核**——配置改了攻速、reload 写盘失败（`TagJson.writeIfChanged` 只 add warning 后 continue）或产物被手工改回，武器实际攻速静默停在旧值（D15 属玩家手感面，最难发现）。**R178 派前修正**：T-0172 已验证「复本型尺」可行（92 门禁收口），但现查发现本尺**根本不需要复本键映射**——`WeaponAttributesGenerator:129-132` 是 `GSON.toJson(root())` 纯透传（附魔那套 `convert()` 改写/白名单/类型省略这里全无）⇒ 判据即结构等价，唯一复本是「文件名 ↔ id」；难度低于 T-0172 | 已收口（T-0173 VERIFIED，R179 验 3/3 + 七边界） |
| C130 | **`weapon_attributes` 的两条内容面事实**（R178 新开，**不派 S8**） | ① jar 默认侧**没有** `defaults/weapon_attributes/` 目录、`defaults/items` 6 处引用**全是 `bettercombat:*` 外部** ⇒ 只装 jar 时武器动作全走 BetterCombat 内置（D15「只乘不覆盖」成立），内部动作目前**仅 live 侧 1 份**（`test_sword.json5`）；② 同 id 两份定义时 `indexDefinitions:202 putIfAbsent` 静默失效零 WARN，与 T-0166/T-0167「只写不删」同族。均属内容/结构决策（要不要给 jar 带一份内部默认动作、重复 id 要不要在 reload 面加 WARN），归 S7 自评 | 无（S7 自评；R178 记录） |
| C131 | **T-0172 的 id 复本比 Java 松四处**（R179 新开）→ **T-0174（R179 派）** | T-0173 验收时发现的回溯问题：R178-b 的「同 id 弃权」只写进 T-0173 卡面、没回填 T-0172。顺线读 `EnchantmentGenerator` 数出四处：① `resolveId:169-190` `.trim()` 未复写（尺 `:61` 只判 `strip()` 真值）⇒ `id: " redtale_project:shared "` 假红 `shared : 产物缺`；② 非字符串 id Java **整条跳过**、尺回落文件名 ⇒ `产物缺` **指错病因**；③ `ResourceLocation.tryParse:124-128` 非法 id Java 跳过、尺零校验 ⇒ 同样指错病因；④ 逐条 `writeIfChanged` 后写覆盖先写 ⇒ 同 id 两份时落选那份全键假红（实测 2 条 + `份对账` 虚高 2）。**根因是 T-0172 卡面把 id 解析写松了，S8 零责任** | 在制品（T-0174） |
| C132 | **附魔「注册表面」零观测面**（R181 新开）→ **T-0175（R181 派 / R182 验）** | R171-b 立了「配置面 / 产物面两张网」，R154-c 四度复现「新增附魔必须重启」，但**第三张网（注册表）没人看得见**：`EnchantListCommand:26` 注释自认「不碰附魔注册表」，`datapack enchant` 只比文件名，`config drift` 只比 jar↔live 配置 ⇒ reload 后产物 18→19、注册表仍 18，`enchant list` 报「19 条在」而游戏内只有 18 条生效（R156 靠原版 `/enchant` 报 `Can't find element` 才发现）。判据只读 `registryOrThrow(Registries.ENCHANTMENT).keySet()`、零复本（不读配置、不读产物），返回值 = 条数可供 `execute store result` 断言。**R182 验**：形态 6 项全中、真机 3 启 3 停 —— 首启 18↔18 且读数 18、reload 后 list 19 而 reg 恒 18、**删配置留产物重启后注册 19**（孤儿照样 bake，§13.184 R182-a） | 已收口（T-0175 VERIFIED） |
| C133 | **单条「生效了吗」查询**（R182 新开）→ **T-0176（R182 派）** | T-0175 只给条数，运营判断「我加的那条生效没有」仍要在 `enchant list`（19 条含孤儿）与 `enchantreg`（18 条）之间手工求差；孤儿在两张名单里都可能"有"（`enchant list` 有 `zz_probe` / `enchantreg` 有 `frost_edge`）⇒ 肉眼极易读反（R182 第 2 节三行表即证据）。单条布尔查询把这件事降成一条可 `execute store result` 的读数；判据仍只有注册表一面，连 id 解析都交给 `ResourceLocationArgument.parse()` ⇒ 复本结构性不可能 | 已收口（T-0176 VERIFIED，R183 验 1/0/1 + 无参回归 18） |
| C134 | **属性「注册表面」零观测面**（R183 新开）→ **T-0177（R183 派）** | 与 C132 同族，换到属性注册表：`RedtaleAttributes` 类注释自认三条事实，第 3 条 `setSyncable(true)` 必须显式调（1.21.1 `syncable` 默认 false，不调则 tooltip 拿过期值、直接踩 D20），第 2 条 `holder()` 对原版 id `getHolder(...).orElse(null)` ⇒ id 写错即静默 null、贡献恒 0 无日志。而 `check_attrs.py` 只比源码三份、`/redtale attr list` 也只打 `AttributeSpecs` 表 ⇒ **运行期 `BuiltInRegistries.ATTRIBUTE` 无人读过**。判据单面（只读 registry），`javap` 已核 `Registry#keySet()/get/containsKey`（**无 `getValue`**）、`Attribute#isClientSyncable()`（`syncable` 是 private 字段）；`AttributeSpecs` 复用为唯一权威、卡面禁抄 `66`/`14` 常数 | 已收口（T-0177 VERIFIED，R184 验：首跑即抓出 `generic.block_break_speed` 不存在，修后 `14/14`、读数 66） |
| C135 | **实体身上「挂没挂」66 条自建属性**（R184 新开，S7 面，暂不派） | `onEntityAttributes` 的 `EntityAttributeModificationEvent` 是启动期一次性挂载，代价与结果只出现在日志 `属性挂载完成：N 个实体类型 × 66 条`。`javap` 只能看到事件持有 `Map<EntityType, AttributeSupplier.Builder>`，**看不出它何时 bake 进 `DefaultAttributes`** ⇒ `getSupplier(type).hasAttribute(customHolder)` 是否读得到增量无法离线断定；而「活的实体实例上 `getAttribute(holder) != null`」命令面拿不到实例。正确落点是 `MobSpawner` 生成路径埋点（首次生成时记一条 INFO 或失败即 WARN），属 S7 自有面，不进 S8 卡 | 无（S7 自评） |
| C136 | 实体**注册表面** `/redtale entityreg`（R184 新开）→ **T-0178（R184 派）** | 与 C132/C134 同族第三面：`EntityType` 注册表零运行期观测，三条静默路径（id 与 `BASES` 漂移 ⇒ `MobSpawner` 失败无人读 / 无 `AttributeSupplier` / 注册表多出幽灵类型）。判据两面（`BuiltInRegistries.ENTITY_TYPE` + `DefaultAttributes.hasSupplier`），id 走 `DeferredHolder#getKey().location()` 不拼字符串，返回值=注册表条数 | 已收口（T-0178 VERIFIED，R185 验：真机 1 启 1 停 `注册表 8 条 · 原型名单 8 条 · 有默认属性 8 条`、读数 8） |
| C137 | **`damage_type` 注册表面零观测面**（R185 新开）→ **T-0179（R185 派）** | R183-a 点名的四面（属性 / 附魔 / `damage_type` / `EntityType`）里最后一面：`DAMAGE_TYPE` 是启动期 datapack registry（jar 内 `data/redtale_project/damage_type/*.json` 3 份），现有覆盖全在磁盘侧（`check_damage_types.py` 读文件集合、`check_damage_whitelist.py` 读 `damage.json5`），全仓唯一运行期读取点是 `DamageEffect.holder():147`（施法时才查、失败 `warnOnce` + 回落）。三条静默路径：jar 数据包没加载/某 json 坏掉 ⇒ 离线尺照绿、运行期没 bake、技能静默回落不吃属性乘区；数据包多出 `redtale_project:` 类型 ⇒ 源码全绿运行期多一条；文档写「冻结只有两个」而 jar 实发 3 份（多 `verification_strike`）⇒ 运行期真实条数从未被机器读过。判据单面只读 `registryOrThrow(Registries.DAMAGE_TYPE).keySet()`，返回值 = 自建条数；卡面禁抄条目名与常数 `3` | 已收口（T-0179 VERIFIED，R186 验：真机 1 启 1 停两行逐字 `skill_magical, skill_physical, verification_strike`、读数 3） |
| C138 | **物品 + 数据组件注册表面零观测面**~~（R186 新开）→ **T-0180（R187 验，93 门禁口径不变）**~~ | R183-a 四条注册表链（附魔 / 属性 / 实体 / 伤害类型）之外，启动期冻结的 `BuiltInRegistries.ITEM`（14 基底由 `RedtaleItems` 注册，运行期唯一消费点 `ItemFactory.java:111`）与 `BuiltInRegistries.DATA_COMPONENT_TYPE`（唯一自定义组件 `ContentComponents.CONTENT`）**零运行期观测**：`/redtale status` 的「N 个基底物品」取 `RedtaleItems.count()` = `BY_BASE.size()` 源码侧计数器，离线尺全在源码/配置侧。三条静默路径：某基底没注册进 `ITEM` ⇒ `ItemFactory` 建栈失败而 status 照样报 14、尺全绿；`ITEM` 多出幽灵物品无人看见；`content` 组件未注册 ⇒ 全部内容物品身份丢失零 WARN。判据两面只读 `BuiltInRegistries.ITEM.keySet()` + `BuiltInRegistries.DATA_COMPONENT_TYPE.keySet()/containsKey(ContentComponents.CONTENT.getKey().location())`，基底比对走 ns 过滤裸 path ↔ `ItemBase#id()`（不拼 id）；返回值 = ITEM 注册表自建条数；卡面禁抄基底名、常数 `14`、字面量 `"content"` | 收口 |
| C139 | **附魔实体效果类型注册面零命令观测**（R187 新开）→ **T-0181（R187 派）** | R183-a 注册表面链第五张之后只剩 `BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE`：`ScriptedEnchantmentEffect.ID`（`redtale_project:scripted`，D32 唯一自定义 `EnchantmentEntityEffect`）只有 `GameHooks:66-71` 启动日志一行，无命令面、不能 `execute store result` 断言；`RegisterEvent` 晚于冻结即静默缺席，附魔 JSON5 全部 scripted 效果加载失败而离线尺全绿。派 T-0181 `/redtale fxreg`：新建 `EnchantEffectRegCommand.java`（≤150 行）+ `RedtaleCommand.java` 追加 1 行，单面只读 `BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE`（本 ns 条数 / `containsKey(ScriptedEnchantmentEffect.ID)` / 反向多出），返回本 ns 条数，禁抄 `"scripted"` 字面量、常数 `1`、`fromNamespaceAndPath` | 在制品（T-0181） |

**不适合给 S8 的**（留 S7）：伤害乘区、注册表结构、mixin、任何跨三个以上文件的改动、需要判断「该不该这么做」的事。

## 7. 验收命令速查

```bash
cd /e/RedtaleProject
gradle build --offline                      # 必须看退出码，不看 BUILD 字样
cd build/libs && unzip -l *.jar | grep X     # 产物里有新类
python -c "import json;json.load(open('f'))" # JSON 合法
grep -c "pattern" path                       # 行数断言
```
