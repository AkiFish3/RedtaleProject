# 轮次文档索引（R63 建，`check_docs.py` 的孤儿判据）

> 为什么有这份文件：`docs/ROUND-R*.md` 写到现在 60 份，除了 `PLAN.md` §13 那张大表以外**没有任何入口**。
> R62 做 `docs/REALPLAYER-WINDOW.md` 时就是因为「29 条挂账散在 20 多个小节里，靠人肉记忆必漏」——
> 同一件事在轮次文档上又发生了一遍。本文件是它们的唯一入口。
>
> **维护规则**：每轮收尾**新加一份 `ROUND-*` 就必须在上表追加一行**（一行就够：轮次 · 一句话 · 路径）。
> 不做的话 `check_docs.py` 会给一条 `[提示] 未被任何文档引用的孤儿：docs/ROUND-....md`——
> 提示不计问题数、不影响退出码，但它是「这份文档以后没人找得到」的唯一信号。
>
> 表格按轮次号排序；早期两份标题里没写轮次号（`ROUND-M1-ATTR` / `ROUND-M3`）按时间顺序补成 R2 / R3。
> 口径与决策记在 `PLAN.md` §13（每轮四~六条），本表只做导航，不承载结论。

| 轮次 | 一句话 | 文件 |
|---|---|---|
| R1 | M0 地基（2026-11-15） | `docs/ROUND-M0.md` |
| R2 | M1-ATTR · 80 条属性注册 + 来源拆解（2026-11-15 19:54–20:10） | `docs/ROUND-M1-ATTR.md` |
| R3 | M3 · 数值核心 + 声明式攻速 + 第一个 mixin | `docs/ROUND-M3.md` |
| R4 | M1 收尾：L2 伤害乘区（2026-11-15 21:55~22:05） | `docs/ROUND-M4-DAMAGE.md` |
| R5 | M2 第一步：内容数据组件 + 14 基底物品 + 白板化 + tooltip | `docs/ROUND-R5-ITEMS.md` |
| R6 | M2 第二步：条件乘区（pve / pvp / undead） | `docs/ROUND-R6-COND.md` |
| R7 | 验收 T-0001 + 打通武器动作链路 | `docs/ROUND-R7-WEAPON.md` |
| R8 | 数据包自动启用（R7 遗留闭合）+ 验收 T-0002 | `docs/ROUND-R8-PACK.md` |
| R9 | 近战暴击入口（M2） | `docs/ROUND-R9-CRIT.md` |
| R11 | 词条 roll 落地（D22 第二层）+ 验收 T-0004 | `docs/ROUND-R11-AFFIX.md` |
| R12 | 物品更新落地（D33 的 `ensure` + 三个刷新点） | `docs/ROUND-R12-UPGRADE.md` |
| R14 | D33 第 ④ 个刷新点（reload 后分帧全量刷新） | `docs/ROUND-R14-SWEEP.md` |
| R15 | 消耗品右键生效（D23 第二层）+ 验收 T-0008 | `docs/ROUND-R15-CONSUME.md` |
| R16 | 修理结算上线（D23 第二半）+ 验收 T-0009 / T-0010 | `docs/ROUND-R16-REPAIR.md` |
| R17 | 2026-11-16 12:31-12:45 · 验收 T-0011 + D33 惰性兜底 ⑤（结算路径） | `docs/ROUND-R17-LAZY.md` |
| R18 | 2026-11-16 13:39-14:0x · 验收 T-0012 + M3 第 3 步（`ContentData` 容器扩容 / schema 1→2） | `docs/ROUND-R18-SCHEMA.md` |
| R19 | M3 第 4 步：镶嵌 / 取出结算 + 孔位接线 | `docs/ROUND-R19-SOCKET.md` |
| R20 | M3 第 6 步：套装件数统计 + 属性下发 | `docs/ROUND-R20-SET.md` |
| R21 | M4 开工：`redtale_project:scripted` 注册成功 + L1→L0 生成接线 | `docs/ROUND-R21-M4.md` |
| R22 | M4 第二块：`post_attack` → 脚本层真跑通（V9/V10）+ V8 数值对账 | `docs/ROUND-R22-M4B.md` |
| R23 | M4 第三块：基底附魔归属（内容武器终于吃得上附魔）+ 空互斥 tag 收口 | `docs/ROUND-R23-TAGS.md` |
| R24 | `soul_reap` 真回血（M4 V9 落地）+ V11 硬指标演练 | `docs/ROUND-R24-HEAL.md` |
| R25 | M5 开工：技能 schema + 24 条原语 + 派 T-0021 | `docs/ROUND-R25-SKILLS.md` |
| R26 | 2026-11-17 05:22–06:10 · T-0019 验收（含测试服）+ 派 T-0022 + 伤害类别池落地 | `docs/ROUND-R26-CATEGORY.md` |
| R27 | 2026-11-17 06:29-07:05 · M4 收尾（V4 可获取性 tag）+ M5-A 第一条原语 | `docs/ROUND-R27-OBTAIN.md` |
| R28 | M5-A 第 1 步：技能快照层 + 验收 T-0021 | `docs/ROUND-R28-SKILLREG.md` |
| R29 | M5-A 引擎（`SkillEngine` + `/redtale skill`） | `docs/ROUND-R29-SKILLENGINE.md` |
| R30 | M5-B 物品绑定技能 + 冷却减免（2026-11-17 10:31-10:47） | `docs/ROUND-R30-M5B.md` |
| R31 | 验收 T-0025 + `/redtale skill info` + 派 T-0027 | `docs/ROUND-R31-SKILLINFO.md` |
| R32 | 验收 T-0026（`buff`）+ M5-C 放量（`damage_aoe` / `debuff`） | `docs/ROUND-R32-PRIMITIVES.md` |
| R33 | 2026-11-17 · 验收 T-0027 + M5-C 控场前两条（`knockback` / `pull`） | `docs/ROUND-R33-SHUFFLE.md` |
| R34 | `stun` 原语（M5-C 控件第 3 条）+ 验收 T-0028 + 派 T-0030 | `docs/ROUND-R34-STUN.md` |
| R35 | M5 收口第一步：法力进引擎（`mana_cost` + 三条属性 + 六组探针） | `docs/ROUND-R35-MANA.md` |
| R36 | 验收 T-0030 + M6 第二层（`MobRegistry` 快照） | `docs/ROUND-R36-MOBREG.md` |
| R37 | 验收 T-0031（`dash`）+ 8 个模板 EntityType（M6 第三步第 1 小步） | `docs/ROUND-R37-DASH.md` |
| R38 | 验收 T-0032（`/redtale mob check`）+ `MobSpawner` + `/redtale mob spawn`（M6 第三步第 2 小步） | `docs/ROUND-R38-SPAWN.md` |
| R39 | 2026-11-17 · 验收 T-0033 + M6 第三步配套（`#minecraft:undead`）+ D14 资源重载补漏 | `docs/ROUND-R39-UNDEAD.md` |
| R40 | 2026-11-18 · 验收 T-0034/T-0035 + 怪物技能释放（M6 第三步第 3 小步） | `docs/ROUND-R40-MOBCAST.md` |
| R41 | M6 第四层：掉落接线（`MobSpec.drops` → `DropSpec` → `DropRoll` → 地上的物品） | `docs/ROUND-R41-DROPS.md` |
| R42 | 验收 T-0037 + M7 契约定稿 + D26 钩子核验 | `docs/ROUND-R42-PROGRESSION.md` |
| R43 | 2026-11-18 09:18-09:35 · 验收 T-0038 + M7 第三层存档落地 | `docs/ROUND-R43-PROGRESS.md` |
| R44 | 验收 T-0039 + M7 第二层快照（ProgressRegistry / ProgressRules） | `docs/ROUND-R44-PROGRESSION.md` |
| R45 | 2026-11-18 11:43-12:1x · 验收 T-0040 + M7 L4（`ProgressService`）+ 派 T-0041 | `docs/ROUND-R45-LEVELCMD.md` |
| R46 | 验收 T-0041 + M7 L5 `grant_exp` + D26 schema 定稿 | `docs/ROUND-R46-EXP.md` |
| R47 | 2026-11-18 · 验收 T-0042 + M6 第二层刷怪快照（D26） | `docs/ROUND-R47-SPAWNREG.md` |
| R48 | M6 第三层：自然刷怪替换（`SpawnReplacer`） | `docs/ROUND-R48-SPAWNREPLACE.md` |
| R49 | 2026-11-18 · 验收 T-0044 + `/redtale level info` 的「当前」段 + 派 T-0045 | `docs/ROUND-R49-LEVELNOW.md` |
| R50 | M7 技能树 L2 快照层 + 验收 T-0045 | `docs/ROUND-R50-TREE.md` |
| R51 | 2026-11-18 18:59-19:2x · 验收 T-0046 + 存档 v2（技能树分树持久化）+ 派 T-0047 | `docs/ROUND-R51-STORE.md` |
| R52 | 验收 T-0047 + `spawn.json5` 开关持久化（M6 收口）+ 派 T-0048 | `docs/ROUND-R52-SPAWNTOGGLE.md` |
| R53 | 验收 T-0048 + M7 L5 `TreeService`（技能树第一次真正影响面板） | `docs/ROUND-R53-TREESERVICE.md` |
| R54 | 等级 → 技能点（M7 出口）+ 验收 T-0049 | `docs/ROUND-R54-POINTS.md` |
| R55 | 2026-11-18 23:4x-00:2x · 验收 T-0050 + `per_tick_cap` 落盘（M6 最后一个挂账收口） | `docs/ROUND-R55-CAP.md` |
| R56 | 验收 T-0051（`check_items`）+ `tree info` 补「当前等级能拿多少点」+ 派 T-0052 | `docs/ROUND-R56-TREEINFO.md` |
| R57 | 验收 T-0052 + `unlock_skill` 接服务层（M7 出口闭环） | `docs/ROUND-R57-UNLOCK.md` |
| R58 | 验收 T-0053 + `tree skills <tree>` 观测面 + 派 T-0054 | `docs/ROUND-R58-SKILLS.md` |
| R59 | 验收 T-0054 + 修 `gen_attr_lang.py` 的破坏性覆写 + 对账总入口 | `docs/ROUND-R59-LANG.md` |
| R60 | 验收 T-0055 + `check_deps.py`（依赖面 / 命名面）+ 派 T-0056 | `docs/ROUND-R60-DEPS.md` |
| R61 | 验收 T-0056（`check_attrs.py`）+ 接线 `check_all`（10→11）+ 派 T-0057 | `docs/ROUND-R61-ATTRS.md` |
| R62 | 验收 `check_numeric` + 契约面立项 + 真人窗口清单 | `docs/ROUND-R62-NUMERIC.md` |
| R63 | 验收 `check_contracts` + 文档面收口（索引 / 路径 / 提示清零） | `docs/ROUND-R63-DOCS.md` |
| R64 | 验收 `check_docs` + 接线 `check_all`（13→14）+ D24 专业契约 + 派 T-0060 | `docs/ROUND-R64-PROFSPEC.md` |
| R65 | 验收 T-0060（`ProfessionSpec`）+ D24 L2 `ProfessionRegistry` + 两份默认件 + 派 T-0061 | `docs/ROUND-R65-PROFREG.md` |
| R66 | 验收 T-0061（`check_tasks.py`）+ 接线 14→15 + 派 T-0062 + D24 L3+L4（存档 v3 / 三事件 / 属性下发 / `exp profession`） | `docs/ROUND-R66-PROFESS.md` |
| R67 | 验收 T-0062（`check_professions.py`）+ 接线 15→16 + 派 T-0063（`/redtale profession list\|info`）+ 真人窗口 F 组（专业 P1~P5） | `docs/ROUND-R67-PROFFIX.md` |
| R68 | 验收 T-0063（`/redtale profession list\|info`，D24 L5 收口）+ 派 T-0064（`DisplaySpec`，Q-023 默认 A 的 L1） | `docs/ROUND-R68-PROFFIX-VERIFY.md` |
| R69 | 验收 T-0064（`DisplaySpec`）+ Q-023 L2 落地（`display.json5` / DPS 行 / 属性明细行）+ 派 T-0065（`/redtale display`） | `docs/ROUND-R69-DISPLAY.md` |
| R70 | 验收 T-0065（`/redtale display`，Q-023 收口）+ 派 T-0066（`SpawnBudget` 纯函数收口 per_tick_cap 双份真相）+ CONTRACTS §4.41 登记显示观测面 | `docs/ROUND-R70-DISPLAY.md` |
| R71 | 补完中断轮：验收 T-0066（`SpawnBudget`）+ 接两处委托 + 测试服验两路径语义（命令守卫 vs 配置回落）+ 派 T-0067（`check_spawn.py`） | `docs/ROUND-R71-BUDGET.md` |
| R72 | 验收 T-0067（`check_spawn.py`）+ 接线 `check_all` 16→17 + 派 T-0068（`ConfigDiff` 纯函数） | `docs/ROUND-R72-CHECKSPAWN.md` |
| R73 | 验收 T-0068（`ConfigDiff` 纯函数）+ 接过接线（`ConfigStore.mtimes()` + reload 变更摘要，测试服验四形态）+ 派 T-0069（`check_display.py`） | `docs/ROUND-R73-RELOADDIFF.md` |
| R74 | 验收 T-0069（`check_display.py`）+ 接线 `check_all` 17→18 + 派 T-0070（`check_checkall.py`，清单安全网） | `docs/ROUND-R74-CHECKLIST.md` |
| R75 | 验收 T-0070（`check_checkall.py`）+ 接线 `check_all` 18→19 + 派 T-0071（`check_commands.py`，命令树挂载对账） | `docs/ROUND-R75-COMMANDTREE.md` |
| R76 | 验收 T-0071（`check_commands.py`）+ 接线 `check_all` 19→20 + 派 T-0072（原语注册对账）+ 修 `SKILLS.md` projectile 表漂移 | `docs/ROUND-R76-REGISTRY.md` |
| R77 | 验收 T-0072（`check_primitives.py`）+ 接线 `check_all` 20→21 + 派 T-0073（lang 生成器前缀对账） | `docs/ROUND-R77-PREFIX.md` |
| R78 | 验收 T-0073 + 接线 `check_all` 21→22 + 派 T-0074（轮次索引对账） | `docs/ROUND-R78-INDEX.md` |
| R79 | 验收 T-0074 + 接线 `check_all` 22→23 + 派 T-0075（原语 id ↔ 原语表对账） | `docs/ROUND-R79-PRIMID.md` |
| R80 | 验收 T-0075 + 接线 `check_all` 23→24 + 派 T-0076（lang 文件内重复键对账） | `docs/ROUND-R80-LANGDUP.md` |
| R81 | 验收 T-0076 + 接线 `check_all` 24→25 + 派 T-0077（在制品卡独占文件重叠对账） | `docs/ROUND-R81-OWNERSHIP.md` |
| R82 | 验收 T-0077 + 接线 `check_all` 25→26 + 派 T-0078（事件监听器注册对账） | `docs/ROUND-R82-EVENTREG.md` |
| R83 | 验收 T-0078 + 接线 `check_all` 26→27 + 派 T-0079（伤害类型引用 ↔ 注册对账） | `docs/ROUND-R83-DAMAGETYPE.md` |
| R84 | 验收 T-0079 + 接线 `check_all` 27→28 + 派 T-0080（刷怪规则 conditions 六维值域对账） | `docs/ROUND-R84-SPAWNCOND.md` |
| R85 | 验收 T-0080 + 接线 `check_all` 28→29 + 派 T-0081（技能 conditions args 值域对账） | `docs/ROUND-R85-SKILLARGS.md` |
| R86 | 验收 T-0081 + 接线 `check_all` 29→30 + 派 T-0082（脚本 conditions args 值域对账） | `docs/ROUND-R86-SCRIPTARGS.md` |
| R87 | 验收 T-0082 + 接线 `check_all` 30→31 + 派 T-0083（效果 target 枚举值域对账） | `docs/ROUND-R87-EFFECTTARGET.md` |
| R88 | 验收 T-0083 + 接线 `check_all` 31→32 + 派 T-0084（怪物装备物品 id ↔ 14 基底对账） | `docs/ROUND-R88-MOBEQUIP.md` |
| R89 | 验收 T-0084 + 接线 `check_all` 32→33 + 派 T-0085（消耗品 use.script 原语 id 对账） | `docs/ROUND-R89-USESCRIPT.md` |
| R90 | 验收 T-0085 + 接线 `check_all` 33→34 + 派 T-0086（伤害乘区 damage_types 白名单形态对账） | `docs/ROUND-R90-DMGWHITELIST.md` |
| R91 | 验收 T-0086 + 接线 `check_all` 34→35 + 派 T-0087（技能树 requires 可达性对账） | `docs/ROUND-R91-TREEREACH.md` |
| R92 | 验收 T-0087 + 接线 `check_all` 35→36 + 派 T-0088（附魔 exclusive_set 引用形态对账） | `docs/ROUND-R92-ENCHEXCLUSIVE.md` |
| R93 | 验收 T-0088 + 接线 `check_all` 36→37 + 派 T-0089（宝石类型孔位可达性对账） | `docs/ROUND-R93-GEMTYPES.md` |
| R94 | 验收 T-0089 + 接线 `check_all` 37→38 + 派 T-0090（附魔脚本参数同步对账） | `docs/ROUND-R94-ENCHARGSYNC.md` |
| R95 | 验收 T-0090 + 接线 `check_all` 38→39 + 派 T-0091（词条等级可达性对账） | `docs/ROUND-R95-AFFIXREACH.md` |
| R96 | 验收 T-0091 + 接线 `check_all` 39→40 + 派 T-0092（套装档位装备槽可达性对账） | `docs/ROUND-R96-SETREACH.md` |
| R97 | 验收 T-0092 + 接线 `check_all` 40→41 + 派 T-0093（物品绑定技能完整 id 引用对账） | `docs/ROUND-R97-ABILITYREFS.md` |
| R98 | 验收 T-0093 + 接线 `check_all` 41→42 + 派 T-0094（怪物绑定技能完整 id 引用对账） | `docs/ROUND-R98-MOBSKILLS.md` |
| R99 | 验收 T-0094 + 接线 `check_all` 42→43 + 派 T-0095（词条池词条 id 完整字符串引用对账） | `docs/ROUND-R99-AFFIXPOOLREF.md` |
| R100 | 验收 T-0095 + 接线 `check_all` 43→44 + 派 T-0096（修理模式激活字段有效性对账） | `docs/ROUND-R100-REPAIRACTIVE.md` |
| R101 | 验收 T-0096 + 接线 `check_all` 44→45 + 派 T-0097（伤害类别 type 完整形态对账） | `docs/ROUND-R101-CATEGORYTYPE.md` |
| R102 | 验收 T-0097 + 接线 `check_all` 45→46 + 派 T-0098（怪物装备槽位 ↔ 基底槽位对账） | `docs/ROUND-R102-EQSLOT.md` |
| R103 | 验收 T-0098 + 接线 `check_all` 46→47 + 派 T-0099（原语 args 键名签名对账） | `docs/ROUND-R103-ARGKEYS.md` |
| R104 | 验收 T-0099 + 接线 `check_all` 47→48 + 全类排除后不派卡（内容面盘点） | `docs/ROUND-R104-ARGKEYS.md` |
| R105 | 无卡可验守 48 + 派 T-0100（消耗品 use.script args 键名）+ 冻结 6 原型字段 | `docs/ROUND-R105-USEARGS.md` |
| R106 | 验收 T-0100 + 接线 `check_all` 48→49 + 派 T-0101（怪物 level 整数口径） | `docs/ROUND-R106-MOBLEVEL.md` |
| R107 | 验收 T-0101 + 接线 `check_all` 49→50 + 派 T-0102（怪物 scale 下界口径） | `docs/ROUND-R107-MOBSCALE.md` |
| R108 | 验收 T-0102 + 接线 `check_all` 50→51 + 派 T-0103（掉落表 rolls 上界口径） | `docs/ROUND-R108-DROPROLLS.md` |
| R109 | 验收 T-0103 + 接线 `check_all` 51→52 + 派 T-0104（怪物技能 chance 值域口径） | `docs/ROUND-R109-MOBSKILLCHANCE.md` |
| R110 | 验收 T-0104 + 接线 `check_all` 52→53 + 派 T-0105（怪物技能 cooldown_ticks 值域口径） | `docs/ROUND-R110-MOBCOOLDOWN.md` |
| R111 | 验收 T-0105 + 接线 `check_all` 53→54 + 派 T-0106（掉落表 xp/min/max 边界口径） | `docs/ROUND-R111-DROPVALUES.md` |
| R112 | 验收 T-0106 + 接线 `check_all` 54→55 + 派 T-0107（技能树 points_per_level 整数形态） | `docs/ROUND-R112-TREEPOINT.md` |
| R113 | 验收 T-0107 + 接线 `check_all` 55→56 + 派 T-0108（专业曲线 base 静默改写/夹顶） | `docs/ROUND-R113-PROFBASE.md` |
| R114 | 验收 T-0108 + 接线 `check_all` 56→57 + 派 T-0109（物品耐久 `(int)` 静默截断/夹顶） | `docs/ROUND-R114-DURABILITY.md` |
| R115 | 验收 T-0109 + 接线 `check_all` 57→58 + 派 T-0110（消耗品 use 整数静默截断） | `docs/ROUND-R115-USEINTS.md` |
| R116 | 验收 T-0110 + 接线 `check_all` 58→59 + 派 T-0111（词条权重整数静默截断） | `docs/ROUND-R116-AFFIXWEIGHT.md` |
| R117 | 验收 T-0111 + 接线 `check_all` 59→60 + 派 T-0112（词条 item_level 整数形态对账） | `docs/ROUND-R117-AFFIXLEVEL.md` |
| R118 | 验收 T-0112 + 接线 `check_all` 60→61 + 派 T-0113（技能树 icon 静默回落） | `docs/ROUND-R118-TREEICON.md` |
| R119 | 验收 T-0113 + 接线 `check_all` 61→62 + 派 T-0114（范围伤害 args 静默改写） | `docs/ROUND-R119-AOEARGS.md` |
| R120 | 验收 T-0114 + 接线 `check_all` 62→63 + 派 T-0115（宝石/孔位静默回落族） | `docs/ROUND-R120-SOCKETFALLBACK.md` |
| R121 | 验收 T-0115 + 接线 `check_all` 63→64 + 派 T-0116（名称字段静默改写） | `docs/ROUND-R121-NAMECOERCION.md` |
| R122 | 验收 T-0116 + 接线 `check_all` 64→65 + 派 T-0117（孔位整段丢弃静默早退） | `docs/ROUND-R122-SOCKETDISCARD.md` |
| R123 | 验收 T-0117 + 接线 `check_all` 65→66 + 派 T-0118（刷怪大整数静默饱和） | `docs/ROUND-R123-SPAWNINTSAT.md` |
| R124 | 回收 T-0118 自做并验收（刷怪整数静默饱和）+ 接线 `check_all` 66→67 + 派 T-0119（`melee`/`ranged` 两只默认怪） | `docs/ROUND-R124-SPAWNINTSAT-SELFDO.md` |
| R125 | 回收 T-0119 自做并验收（`melee`/`ranged` 两只默认怪）+ 真机 4 只 + 派 T-0120（`summoner`/`charger`） | `docs/ROUND-R125-MOBPAIR.md` |
| R126 | 验收 T-0120（`summoner`/`charger` 两只默认怪）+ 真机 6 只 + 派 T-0121（`flyer` 原型） | `docs/ROUND-R126-MOBFLYER.md` |
| R127 | 验收 T-0121（`flyer` 原型）+ 真机 7 只 7 原型 + 派 T-0122（`ambient` 原型，8/8 最后一格） | `docs/ROUND-R127-MOBAMBIENT.md` |
| R128 | 验收 T-0122（`ambient` 原型，M6 内容面 8/8）+ 真机 8 只 8 原型 + 派 T-0123（进度曲线 `curve.base` 超硬顶） | `docs/ROUND-R128-PROGRESSBASE.md` |
| R129 | 验收 T-0123（进度曲线 `curve.base` 超硬顶）+ 接线 `check_all` 67→68 + 派 T-0124（附魔 `weight`/`anvil_cost` 非整数透传） | `docs/ROUND-R129-ENCHANTINTS.md` |
| R130 | 验收 T-0124（附魔 `weight`/`anvil_cost` 非整数透传）+ 接线 `check_all` 68→69 + 派 T-0125（附魔 `min_cost`/`max_cost` 形态透传） | `docs/ROUND-R130-ENCHANTCOST.md` |
| R131 | 验收 T-0125（附魔 `min_cost`/`max_cost` 形态）+ 接线 `check_all` 69→70 + 派 T-0126（附魔 `slots` 形态透传） | `docs/ROUND-R131-SLOTFORM.md` |
| R132 | 客户端真机尝试（`rt-test` 独立 gameDir 跑通 NeoForge 21.1.257）+ 发现 14 基底零模型（紫黑格）+ 派 T-0127（补 14 份 `models/item`） | `docs/ROUND-R132-CLIENT.md` |
| R133 | 验收 T-0126（附魔 `slots` 形态透传）+ 接线 `check_all` 70→71 + 派 T-0128（D1 武器线补档：匕首 / 战锤两把内容） | `docs/ROUND-R133-SLOTFORM-VERIFY.md` |
| R134 | 验收 T-0127（14 基底模型，打回 1 处 `shield` 死贴图引用）+ 派 T-0129（`assets/` 面首尺：基底 ↔ 模型 ↔ 原版贴图）+ **误杀正式服事故与恢复**（PID 27448） | `docs/ROUND-R134-PRODMODEL.md` |
| R135 | 验收 T-0127（14 基底模型，离线等价判据过 + 欠账 D-01）+ 验收 T-0128（两把武器，真机 12 件装备 / 48 份配置）+ 派 T-0130（`weapon_attributes` 外部引用尺） | `docs/ROUND-R135-MODELVERIFY.md` |
| R136 | 验收 T-0129（资源面首尺：基底 ↔ 模型 ↔ 原版贴图）+ 接线 `check_all` 71→72 + 派 T-0131（护甲三件套 + `ashen_vow`）+ **D-01 销账**（客户端 `Unable to load model` / `Missing textures` 双 0）+ M6 代码面完成度纠偏 | `docs/ROUND-R136-ITEMMODELS-VERIFY.md` |
| R137 | 验收 T-0130（`weapon_attributes` 外部引用尺，接线 `check_all` 72→73）+ 验收 T-0131（护甲三件套，**三档套装首证** pass 6/0）+ 修 `set probe` 假红（判据按声明推导）+ 派 T-0132（`pieces` ↔ `set_id` 归属尺） | `docs/ROUND-R137-SETPROBE.md` |
| R138 | 验收 T-0132（套装 `pieces` ↔ 物品 `set_id` 归属尺，接线 `check_all` 73→74）+ 派 T-0133（词条 3→8 条 + `sword_common` 首开 `core` 段，点亮 18 轮未走过的死分支）+ 新开 Q-025（护甲 tooltip 属性行） | `docs/ROUND-R138-PIECESSYNC.md` |
| R139 | 验收 T-0133（词条 3→8 + `core` 段首开，**18 轮死分支首证**：15/15 命中 `runed`）+ 挖出「默认配置只补缺不覆盖」验证坑（R139-a）+ 派 T-0134（护甲词条池 `armor_common`） | `docs/ROUND-R139-AFFIXVERIFY.md` |
| R140 | 验收 T-0134（护甲词条池 `armor_common`：`reload` 57→62、四个防具基底各摇出 **2 条**词条、武器池零回归）+ 派 T-0135（词条池段名 ↔ 词条 `kind` 一致性尺，对账网第五十八例：`AffixRoller.java:140` 静默 `continue`、六把尺反事实全绿） | `docs/ROUND-R140-AFFIXARMOR.md` |
| R141 | 验收 T-0135（词条池段名 ↔ 词条 `kind` 尺，六夹具逐字、接线 `check_all` 74→75）+ 派 T-0136（武器线三基底 `axe`/`spear`/`staff` 补档；派前现查 2.4.0 jar 33 个动作、证伪 `shield` 无动作可挂 → 池 C85 待拍板） | `docs/ROUND-R141-KINDSYNC.md` |
| R142 | 验收 T-0136（三把武器 `axe`/`spear`/`staff`：`reload` 62→65、`items` 15→18、**攻速三档 0.85/1.15/1.2 首次同时落地**、基底 11/14）+ 派 T-0137（附魔 2→5，三个原版 effect 组件取样；派前发现 `check_lang` 需 `gen_enchant_lang.py` 补键 = lang 前缀唯一拥有者） | `docs/ROUND-R142-ENCHANT5.md` |
| R143 | 验收 T-0137（附魔 2→5，组件面 1→4 种；真机 `reload` 65→68、`enchant list` 6 条）+ 两条真发现（附魔启动期 baked registry / 无玩家不 entity-tick 致装备附魔行为不可验，欠账 D-02）+ 修两把掉落尺硬编码「共 1 份」（对账网第 61 例）+ 派 T-0138（掉落内容 1→4） | `docs/ROUND-R143-DROPS.md` |
| R144 | 验收 T-0138（掉落 1→4：`reload` 68→71、`drop list` 4 张全被引用、三怪真产出首证 9/`bone`+`arrow`/`bone`+`rotten_flesh`）+ **撞上 live 配置漂移第二次致误判**（`ensureDefaults` 只补缺不覆盖，三只怪 `drops:` 行未到 live → 「未被引用」；手工同步后 4/4）+ 发现 `check_drop_*` 的 `--dir` 传根目录出假绿 + 派 T-0139（掉落 4→6） | `docs/ROUND-R144-DROPSLIVE.md` |
| R145 | 验收 T-0139（掉落 4→6 收口：`reload` 71→73、`drop list` 6 张全被引用、两怪真产出 10 件全在表内）+ live 同步第二坑（Python `write_text` 把 LF 写成 CRLF，`diff` 退化成全文件不等）+ 派 T-0140（技能 4→7，首次给 `debuff` / `knockback` / `stun` 接配置） | `docs/ROUND-R145-DROPSSIX.md` |
| R146 | 验收 T-0140（技能 4→7：`reload` 73→**76**、`skill list` **7 条 · 原语 5→8 种**、三条 probe 逐字 3 effect / 1.00·1.25·1.25）+ **三个减益原语首次真机点亮**（`debuff` slowness 100t×1 / `knockback` 推动 1/1 Δ0.40 / `stun` 60t，B 组命中**续定分支**）+ 三条真发现（probe id 必须加引号 / 木桩状态不可观测只能读日志 / A-B 两组即二态分支探针）+ 派 T-0141（技能 7→10，`heal`/`buff`/`projectile`） | `docs/ROUND-R146-SKILLPRIM.md` |
| R147 | 验收 T-0141（技能 7→10：`reload` 76→**79**、`skill list` **10 条 · 原语 8→11 种**、三条 probe 逐字 3 effect / 0·1.25·1.25）+ **`heal` / `buff` / `projectile` 首次真机点亮**（`heal` Cow 991.00→1000.00 / `absorption 200t×1` / `arrow 速度 2.50`）+ 三条口径（本模组 ERROR 按前缀数，日志里 4 条是第三方 `RecipeManager` 噪声 / `check_arg_keys` 的份数含 `scripts/`，卡面首版算错靠派前副本抓出 / 比值行缺失是设计不是回归）+ 派 T-0142（技能 10→12，`dash`/`pull`；剩 `message`/`grant_exp`/`chance` 缺日志面转池 C93 归 S7） | `docs/ROUND-R147-SKILLBUFF.md` |
| R148 | 验收 T-0142（技能 10→12：`reload` 79→**81**、`skill list` **12 条 · 原语 11→13 种**、两条 probe 逐字 3 effect / 5·7 / 1.25·1.25）+ **`dash` / `pull` 首次真机点亮**（`力度 1.20 · 上抛 0.25 · 速度 (1.200, 0.250, 0.000)` / `半径 0.0 · 强度 0.60 · 推动 1/1`）+ 三条口径（获技路径要连数一起数：12 条技能只剩 2 条玩家可达 / `SkillEngine.cast` 无准入门 / `abilities` 只取第一条且 `use`→`repair` 优先）+ 派 T-0143（物品技能绑定 1→4，剩 7 条转池 C94） | `docs/ROUND-R148-SKILLBIND.md` |
| R149 | 验收 T-0143（物品技能绑定 1→4：`reload` 仍 **81 份**、`redtale items` 四把武器全带 `技能 1`、tooltip 各打 `技能 1：…`、三把 `rev 2` 零回归；live 同步三份先 `diff` 后按 LF 写入、复 diff `IDENTICAL`）+ 两条口径（**`/redtale item list` 不存在，真名 `items`**；无玩家时 `abilities` 只证「装载三层」，第 4 层真右键挂 D-02）+ 派 T-0144（4→6：`demo_spear`→`frost_lance`、`demo_warhammer`→`grave_bind`；`demo_robe` 明确不碰） | `docs/ROUND-R149-ABILITY.md` |
| R150 | 验收 T-0144（物品技能绑定 4→6：`reload` 仍 **81 份**、两件 `技能 1 · rev 2`、tooltip `技能 1：…`）+ **R149-b 被推翻：`/redtale skill use` 六把武器 6/6 验穿右键第 4 层**（A 组 CONSUME + 掉血 + 冷却 = 定义值 / B 组 FAIL / C 组 `gem_ruby` PASS 冷却 0 / D 组减免 50%），`C95` 判为重复收口 + `C94` 判为受阻（可挂技能的武器已用尽）+ 派 T-0145（刷怪 1→3：`stray`→`frost_archer`、`witch`→`ash_caster`，7 只模板怪无自然刷怪入口）+ 四条口径 | `docs/ROUND-R150-ABILITY4.md` |
| R151 | 验收 T-0145（刷怪 1→3：`reload` **81→83 份**、`spawn list` **3 条 · 引用怪物 3 只**、`spawn check` 引用完整；probe 三态齐 —— `stray` @ midnight/`0 100 0` **可达 0.35**、`witch` 白天 **可达 0.50**、`cow` 三条全 `match 不符`）+ **修 `check_spawn_conditions.py` 汇总行硬编码「共 1 份」**（对账网第 62 例：`-v` 报 3 份、汇总行报 1 份，同输出自相矛盾；全仓 47 处同型多为聚合表，只修矛盾处）+ 两条命令面口径（`spawn replace probe` 必须带 `pos`，漏了报 `Unknown or incomplete command`；probe 是 dry-run，判据要「目标可达 + 无关不符」双向）+ 派 T-0146（刷怪 3→5：`skeleton`→`bone_summoner`、`goat`→`iron_horn_charger`，后者首次走 CREATURE 类别路径；剩 3 只转池 C98） | `docs/ROUND-R151-SPAWN3.md` |
| R152 | 验收 T-0146（刷怪 3→5：`reload` **83→85 份**、`spawn list` **5 条 · 引用怪物 5 只**；probe —— `skeleton` midnight/`0 100 0` **可达 0.30**、`goat` day/`0 64 0` 条件不满足 → `0 100 0` **可达 0.40**、`cow` 五条全 `match 不符`、`zombie`/`stray`/`witch` 回归零漂移）+ **结掉 CREATURE 类别欠账**（`javap` 解 `neoforge-21.1.257-server.jar`：`spawnCategoryForPosition` → `isValidPositionForMob` → `EventHooks.checkSpawnPosition` → `MobSpawnEvent.PositionCheck`，类别无关 ⇒ goat 规则不是死配置）+ 两条口径（「剩几只」只认全量点名 —— C88/C89 按原型取样漏了 `ash_caster`；回归老规则要按该规则自己的亮度门挑坐标）+ 派 T-0147（掉落 6→7：`ash_caster` 补表 + 接线 1 行 + 清单 1 行，新开池 C99） | `docs/ROUND-R152-SPAWN5.md` |
| R153 | 验收 T-0147（掉落 6→7 收口：`reload` **85→86 份**、`drop list` **7 张 · 被引用 7 张**；`ash_caster` 真产出 **18 只 → 22 堆 / 41 件**，期望 40.5、`gem_ruby` 走 `content_id` 组件分支首次取证）+ 三条环境口径（live 里藏 R39 遗留注释漂移，diff 多出来的行先归因再判 / 一次 `cp` 反向覆盖 `build/libs` 新 jar，备份不许写 build / 清场顺序反了会伪造 item 基线）+ 派 T-0148（武器词条池 `applies_to` 3→6 基底 + 新建 `check_weapon_affix_pool.py` 首尺，卡内自带「改前必报 3 条」自证） | `docs/ROUND-R153-DROP7.md` |
| R154 | 验收 T-0148（词条池基底 6/6 收口：`check_weapon_affix_pool -v` 六件全 `· 池 sword_common`、**尺的自证** 未改副本报 `3 命中 / 3 问题` EXIT=1、`check_all` **76/76**；真机三把原零池武器 `tooltip` 全部摇出 `词条 3`）+ **派前真机预验** 四条新附魔（`damage_protection`/`item_damage`/`projectile_count`/`attributes` 形态照抄原版数据包，重启后 `/enchant` 四条全部命中）+ **复现 R21-c：新增附魔必须重启**（两次 `/reload` 都报 `TagLoader ... missing references`，重启后 0 条）+ 派 T-0149（附魔一档 5→9，新开池 C101/C102） | `docs/ROUND-R154-AFFIX6.md` |
| R155 | 验收 T-0149（附魔一档 **5→9 收口**：静态 9 文件/0 + `check_defaults` 86 + `check_all` 76/76；真机 **2 启 2 停** —— 首启 4 条 `TagLoader` 缺引用 + 4 条 invalid item、重启后 0 条，`enchant list` **10 条 = 9 + `frost_edge` 残留**、`reload` **86→90 份**、原版 `/enchant` 四条全命中并 `data get` 回读）+ **定性「首启两类错是 R154-c 的完整形态」**（补种/生成在注册表快照之后 ⇒ 判失败前先数重启次数；存档面还留着 R154 预验的 4 件带新附魔物品）+ 派前真机预验四条新组件面（`ammo_use`/`projectile_piercing`/`fishing_*`/`repair_with_xp`，重启后 4/4 命中，清场按「双盘 + reload 重写 tags」回 9 引用）+ 派 T-0150（一档 **9→13**，新开池 C103） | `docs/ROUND-R155-ENCH9.md` |
| R156 | 验收 T-0150（附魔一档 **9→13 收口**：静态 `check_enchants` **13 文件/0** + `check_defaults` 90 + `check_all` 76/76 + 四份新文件逐字 4/4；真机 **2 启 2 停** —— 第 1 启补种 4 份且**零 TagLoader / 零 invalid item**、同启 `/enchant` 仍报 `Can't find element`，第 2 启 `reload` **90→94 份**、`enchant list` **14 条**、原版 `/enchant` 四条全命中并 `data get` 回读）+ **真机新证据：组件名写错 = 整条附魔静默不注册**（`t156_typo` + `minecraft:damage_typo`：生成器照抄进 datapack、日志零提示、`enchant list` 照列 15 条，只有 `/enchant` 报 `Can't find element`；六把附魔尺反事实全绿）+ **修正 R155-a 的强表述**（「首启必刷两类错」不是必然，能断言的只有「必须重启」）+ 派 T-0151（`effects` 组件名白名单尺，白名单 = 30 个 `EnchantmentEffectComponents`，`check_all` 76→77，新开池 C104） | `docs/ROUND-R156-ENCH13.md` |
| R157 | 裁 S8 的 NEED-S7（T-0151 判据③ → **形态家族表**：`javap` 解出 30 组件分五族，23 项 list+effect / `attributes` / 2 项单对象 / 音效 list / `Unit` `{}`）+ **C103 结项**（四项「无样张」组件真机探针 **4/4** 命中，两启语义复证）+ 派 T-0152（附魔 **13→17**） | `docs/ROUND-R157-ENCHFAMILY.md` |
| R158 | 验收 T-0151（`effects` 家族尺落地：干净面 **19 处/17 种/0 条**，基线漂移按「剔掉 T-0152 四份后读数 13/15/0」子集复判；反事实三组 `damage_typo` 恰 1 条 / `add_value_typo` 恰 1 条 / 缺目录无栈，`check_all` **77/77**）+ 验收 T-0152（附魔一档 **13→17 收口**：六把附魔尺 + `check_defaults` **94·94·0** + lang 幂等；真机 **2 启 2 停** —— 第 1 启 `/enchant` 四条全 `Can't find element`（R154-c 第四次）、第 2 启 `enchant list` **18 条**、四条全命中并 `data get` 回读、**反向控制** `stick` 被拒证标签门生效）+ **真发现：探针残留实体「死而未被移除」**（`Health 0` 僵尸不进 `@e`、`kill` 报 `No entity was found`，`save-all flush` 清掉；定位靠解压 `entities/r.0.0.mca`）+ 派 T-0153（技能树 **1→2 棵** / `mage` 职业 / `unlock_skill` **2→11**，新开池 C106） | `docs/ROUND-R158-ENCH17.md` |
| R159 | 验收 T-0153（技能树 **1→2 棵** / `mage` 职业 / `unlock_skill` 2→11：离线双尺 2 文件/0 · 26 节点/0 不可达 + `check_defaults` 96·96·0 + `check_all` 77/77；真机 **1 启 1 停** `Done (2.268s)`，live 补种 2 份 → `tree list` **2 棵 · 26 节点 · 57 点**、`tree skills mage_arcane` **9 条点名全对**、`tree state` 上限 36/16 节点；**欠账 D-03 玩家侧解锁链需真人**）+ **口径纠偏 R159-a**（`reload` 份数 = 默认条数 + live 残留 4 份，100 不是 96）+ 派 T-0154（战士树扩枝，`unlock_skill` **11→12** 收尾 `ram_charge`，新开池 C107/C108） | `docs/ROUND-R159-TREE2.md` |
| R160 | 验收 T-0154（`unlock_skill` **11→12** 收口：离线 `check_trees` 2 文件/0 · `check_tree_reach` **29 节点**/0 + `check_defaults` 96·96·0 + `check_all` 77/77；真机 **1 启 1 停** `Done (2.218s)` —— live 先 `diff` 后 LF 同步（`.r159.bak`、`cmp IDENTICAL`）、jar **727228 B**、`tree list` **2 棵 · 29 节点 · 61 点**、`tree skills warrior_vanguard` **3 条含 `ram_charge`**、`tree state` 25 点/13 节点、WARN·ERROR 0，**12 条技能全部有解锁链**）+ **派单前否掉一张坏卡**（按「4 件 `base: amulet` 零词条」拟派第三池，预验查出那 4 件是 `gem_ruby`/`gem_sapphire`/`demo_stew`/`demo_whetstone` 的外观顶替、仓里无真护身符装备，且 `ItemFactory.rollAffixes` 无 kind 门 ⇒ 词条会摇到宝石和浓汤上，转池 C110）+ 派 T-0155（`tools/` 下新建 `check_affix_stats.py` 词条 `stats` 属性键 + 曲线子键首尺，基线 **12 份 / 14 处 / 11 种 / 0 条**，`check_all` 77→78；缺口 = 曲线子键 typo 零告警，R156-a 同族）+ 四条口径 §13.163 | `docs/ROUND-R160-TREE3.md` |
| R161 | 验收 T-0155（词条 `stats` 尺上线：基线逐字 `12 份 / 14 处 / 11 种 / 0 条` EXIT=0，反事实 A/B/C 各恰 1 条 EXIT=1/1/1、`per_level` 与 `"3"` 两种形态逐字命中，`check_all` **78/78**、136 行、`git status` 恰 3 条；全离线，未构建未起服）+ **R161-a 夹具打偏**（`str.replace(count=1)` 命中 `sharp.json5` 第 3 行注释里的示例 token ⇒ 尺报 0 条，误以为尺失灵；定位口径改为「先 `grep -n` 确认命中在数据区」）+ **数出方向性盲区**（四份顶层配置「缺键/类型/子键」都有尺、「顶层多余键」零覆盖，而同族 display/spawn/professions/scripts/skills 五把都做了；`CritRules.parse` 键名 typo 走 fallback 零告警 ⇒ 全服暴击语义/D19 攻速静默回默认）+ 派 T-0156（`tools/` 下新建 `check_config_knobs.py`，白名单 attack_speed 4 / crit 6 / progression 1 / damage 3 + caps 4 + sanity 4，基线 `4 份 / 14 顶层 / 8 嵌套 / 0 条`，`check_all` 78→79，新开池 C111） | `docs/ROUND-R161-KNOBKEYS.md` |
| R162 | 验收 T-0156（四份顶层配置「多余键」尺上线：基线逐字 `4 份 / 14 顶层 / 8 嵌套 / 0 条` EXIT=0、`-v` 首行逐字；反事实 A `apply_to_vanila_crit` / B `soft_cap_pct` / C `caps 未知子键 damageCap2` 各恰 1 条 `14/8/1`·`15/8/1`·`14/9/1`、EXIT 1/1/1；`check_all` **79/79**、125 行、`git status` 恰 3 条；附验「单份解析失败其余三份继续核」`8 个顶层键 = 14−6`）+ **数出内容面同方向盲区**（七把附魔尺管 id/supported_items/description/max_level/weight/anvil_cost/min_cost/max_cost/slots 形态/exclusive_set 引用/effects 组件名，唯独「顶层多写键」零覆盖；`EnchantmentGenerator.convert()` 只读 `id`+`supported_items`+`PASS_THROUGH` 10 键，其余**原样丢弃零告警** ⇒ `exclusive:` typo = 互斥静默失效、`slot:` typo = 附魔任何物品都附不上）+ 派 T-0157（`tools/` 下新建 `check_enchant_keys.py`，白名单逐字 13 键含「允许但零使用」的 `primary_items`，基线 `17 份 / 197 处 / 12 种 / 0 条`，`check_all` 79→80，新开池 C112）+ 三条口径 §13.165 | `docs/ROUND-R162-KNOBKEYS.md` |
| R163 | **裁 S8 的 NEED-S7**（T-0157 反事实 B/C 卡面写 `12 种`、实测 `13 种` ⇒ 复算证 S8 对：「改名不是增删」只对 `处`（逐键求和）成立，`种`（去重集合）必 +1；采纳方案 A 只改卡面期望、否掉「白名单内去重 + 纯新增」的改口径方案）+ 验收 T-0157（附魔定义「顶层未知键」尺上线：基线逐字 `17 份 / 197 处 / 12 种 / 0 条` EXIT=0、`-v` 首行 `白名单 13 键`；反事实 A `effect_scale` `198·13·1` / B `exclusive` `197·13·1` / C `max_lvl` `197·13·1`，各恰 1 条 EXIT 1/1/1；`check_all` **80/80**、92 行、`git status` 恰 3 条；附验缺目录无栈 + `titan_grip` 写成数组时其余 16 份照旧 `185 = 197−12`；全离线未构建未起服）+ **数出物品内容面同方向盲区**（`check_items` 按 SUBS 查值域/`stats`/引用/形态，唯独「顶层多写键」零覆盖；`ItemContent.parse` 缺键 `return fallback` 零告警 ⇒ `rve:` 让 `rev` 恒 0 断开升级链、`durabilty:` 用基底默认耐久、`setid:` 套装静默失效、`weapon_attribute:` D15 失守、`socket:` 静默无孔）+ 派 T-0158（`tools/` 下新建 `check_item_keys.py`，白名单逐字 16 键含「允许但零使用」的 `strip_vanilla_effects`，基线 `15 份 / 125 处 / 15 种 / 0 条`，反事实 `126·16·1`/`125·16·1`/`125·16·1`，`check_all` 80→81，新开池 C113）+ 三条口径 §13.166 | `docs/ROUND-R163-ENCHANTKEYS.md` |
| R164 | 验收 T-0158（物品定义「顶层未知键」尺上线：基线逐字 `15 份 / 125 处 / 15 种 / 0 条` EXIT=0、`-v` 首行 `白名单 16 键`；反事实 A `tier` `126·16·1` / B `setid` `125·16·1` / C `durabilty` `125·16·1`，各恰 1 条 EXIT 1/1/1，`grep -n` 先定位 `demo_dagger:4/6`、`demo_helmet:9` 均在数据区；`check_all` **81/81**、92 行、`git status` 恰 3 条；附验 `115 = 125−10` 证「整份退出而非逐键退出」；全离线未构建未起服）+ **数出怪物内容面同方向盲区**（`check_mobs` 按三类子目录查值域/整数/下界/引用，唯独「顶层多写键」零覆盖；`MobSpec` 10 个取值方法 `e == null` 一律 `return` 默认值零 WARN ⇒ `undeadd:` 让原型掉出 `#minecraft:undead`、`equipments:` 让怪物光手出生、`skill:` 技能全白配、`scal:` D4 体积失守、`drop:` 回原版掉落）+ 派 T-0159（`tools/` 下新建 `check_mob_keys.py`，白名单逐字 10 键、10 键全部有使用，基线 `8 份 / 70 处 / 10 种 / 0 条`，反事实 `71·11·1` / `70·11·1` / **`70·10·1`**，`check_all` 81→82，新开池 C114）+ 三条口径 §13.167 | `docs/ROUND-R164-MOBKEYS.md` |
| R165 | 验收 T-0159（怪物定义「顶层未知键」尺上线：基线逐字 `8 份 / 70 处 / 10 种 / 0 条` EXIT=0、`-v` 首行 `白名单 10 键`；反事实 A `tags` `71·11·1` / B `scal` `70·11·1` / C `undeadd` **`70·10·1`**，各恰 1 条 EXIT 1/1/1 —— **R164-a「汇总数字全同」判据首次独立复现**；`check_all` **82/82**、74 行、`git status` 恰 3 条；附验缺目录无栈 + 坏档 `9 份 / 70 处` 其余照核）+ **数出词条内容面同方向盲区**（六把词条尺管 kind / 等级截断 / 池引用 / 可达 / `stats` 内键 / 权重截断，唯独「顶层多写键」零覆盖；`AffixPools.parseDefs` 五个取值助手 `get()` + `e == null` 直接 `return fallback` 零 WARN ⇒ `exclusivegroup:` 同组互斥静默失效、`stat:` 词条零属性、`wieght:` 权重静默回 100、`idd:` id 回落文件名断掉整池引用）+ 派 T-0160（`tools/` 下新建 `check_affix_keys.py`，白名单逐字 6 键、6 键 12 份全部有使用，基线 `12 份 / 72 处 / 6 种 / 0 条`，反事实 `73·7·1` / `72·7·1` / **`72·6·12`**，`check_all` 82→83，新开池 C115）+ 三条口径 §13.168（全同组按面同构度选形态：同构面用「全库改名」而非「单份改名」/ 派单前量同构度三件事 / 词条面第二次耦合幻觉） | `docs/ROUND-R165-AFFIXKEYS.md` |
| R166 | 验收 T-0160（词条定义「顶层未知键」尺上线：基线逐字 `12 份 / 72 处 / 6 种 / 0 条` EXIT=0、`-v` 首行 `白名单 6 键`；反事实 A `tags` `73·7·1` / B `weights` `72·7·1` / C **全库改名** `exclusivegroup` `72·6·12`（12 条逐文件、`处`/`种` 与基线全同）各 EXIT 1/1/1；`check_all` **83/83**、75 行、`git status` 恰 3 条；附验缺目录 1 条无栈 + 坏档整份退出其余 12 份照旧 `13 份/72 处`；全离线未构建未起服）+ **数出掉落表两级未知键盲区**（`check_drop_rolls` 管 `rolls` 上界 / `check_drop_values` 管 `xp`·`min`·`max` 边界 / `check_mobs` 管引用存在性，唯独「多写键」零覆盖；`DropSpec.integer()` **`e == null` 直接 `return fallback`**、`chance()` **`e == null` 直接 `return 1.0`** ⇒ `chanc:` 让稀有宝石 6%→**必掉**、`roll:` 掷骰回 1、`xpp:` 经验回 0）+ 派 T-0161（`tools/` 下新建 `check_drop_keys.py`，**首次两级同卡**：`TOP_KEYS` 3 + `ENTRY_KEYS` 5，基线 `7 份 / 20 条目 / 顶层 21 处·3 种 / 条目 100 处·5 种 / 0 条`，反事实 `22·4` / `100·6` / **`100·5`·20 条**，`check_all` 83→84，新开池 C116）+ 三条口径 §13.169 | `docs/ROUND-R166-DROPKEYS.md` |
| R167 | 验收 T-0161（掉落表**两级**键尺上线：基线逐字 `7 份 / 20 条目 / 顶层 21 处·3 种 / 条目 100 处·5 种 / 0 条` EXIT=0、`-v` 首行 `白名单 顶层 3 键 / 条目 5 键`；反事实 A 顶层 `loot_table_id` `22·4` / B `chances` `100·6` / C **全库 20 处** `, rolls: `→`, roll: ` `21·3`+`100·5`+**20 条**（汇总与基线一字不差）各 EXIT 1/1/1；`check_all` **84/84**、94 行、`git status` 恰 3 条；判据④四边界 —— 缺目录 1 条无栈 / 坏档**整份退出** `17 条目·85 处` / 顶层非对象 `18·90` / `drops[]` 非对象**计数不变**；全离线未构建未起服）+ **数出套装内容面同方向盲区**（两把套装尺只管 `pieces`↔`set_id` 与档位可达，`grep -c "未知"` 各 0；`SetSpec` 是全仓**唯一**没有「未知键」分支的 L1 解析器，兄弟 `SkillTreeSpec:45,53` 反证 ⇒ `bonuse:`/`peices:` `e == null` 直接 `return List.of()` 零 WARN、`stat:` 经 `AffixPools.object()` `return null`、`peices:` 空表还让 `check_set_pieces_sync` **vacuous true**）+ 派 T-0162（`tools/` 下新建 `check_set_keys.py`，第二次两级同卡：`TOP_KEYS` 4 + `BONUS_KEYS` 3，基线 `2 份 / 5 档 / 顶层 8 处·4 种 / 加成 12 处·3 种 / 0 条`，反事实 `9·5` / `12·4` / **`8·4`+`12·3`·5 条**；**派前已用副本逐组预验四组读数**，`check_all` 84→85，新开池 C117）+ 三条口径 §13.170（R167-a 全同组能构造在哪一级取决于**逐键覆盖率**、R167-b 小样本要指名逐文件分布、R167-c 两级同时耦合幻觉） | `docs/ROUND-R167-SETKEYS.md` |
| R168 | 验收 T-0162（套装定义**两级**键尺上线：基线逐字 `2 份 / 5 档 / 顶层 8 处·4 种 / 加成 12 处·3 种 / 0 条` EXIT=0、`-v` 首行 `白名单 顶层 4 键 / 加成 3 键`；反事实 A `icon` `9·5` / B 单文件 `stats→stat` `8·4`+`12·4` / C **全库 5 处** `count→cnt` `8·4`+`12·3`+**5 条**（`ashen_vow` 3 + `emberforged` 2，汇总与基线一字不差）各 EXIT 1/1/1；`check_all` **85/85**、94 行、`git status` 恰 3 条；判据④四边界 —— 缺目录 1 条无栈 / 坏档 `3 份·5 档·8 处·12 处` / 顶层数组 `2 份·4 处/4 种` / 非对象档**计数不变**；全离线未构建未起服）+ **裁家族口径 R168-a**（判据④的「整份不计入任何计数」与实测冲突：`份` 含坏档、键/档不计；五张同族已 VERIFIED 卡同一读数，S8 主动标注正确）+ **数出等级/职业面同方向盲区**（三把尺 `check_progress` 管 schema+属性键 / `check_progress_base` 只夹 `curve.base` 顶 / `check_professions` **只扫 `professions/`**，`grep -c "未知"` 前两把各 0；`ProgressSpec` 六个顶层读取点里 4 个 null 静默 —— `name:` 显示裸 id、`max_level:` 职业静默落 50、`attributes:` 升级不涨属性、`exp_sources:` 只吃 kill，`curve` 子键 `base/growth/exponent` 走 `num()` `el == null` 直返 fallback 零 WARN ⇒ `bse: 80.0` 让 miner 曲线上移到 100.0 且 `check_progress_base` 照样全绿；反证 `check_professions:104-105` 已有同形未知键分支）+ 派 T-0163（`tools/` 下新建 `check_level_keys.py`，第三次两级同卡：`TOP_KEYS` 6 + `CURVE_KEYS` 4，基线 `4 份 / 4 曲线 / 顶层 23 处·6 种 / 曲线 12 处·4 种 / 0 条`，反事实 `24·7` / `12·5` / **`23·6`+`12·4`·4 条**；**派前探针逐组实测**，`check_all` 85→86，新开池 C118）+ 两条口径 §13.171（R168-a `份` 含坏档 / R168-b 耦合幻觉第二次两级同时且 `exponent` 1/4 证明「种==白名单长度」是巧合） | `docs/ROUND-R168-LEVELKEYS.md` |
| R169 | 验收 T-0163（等级/职业**两级**键尺上线：基线逐字 `4 份 / 4 曲线 / 顶层 23 处·6 种 / 曲线 12 处·4 种 / 0 条` EXIT=0、`-v` 首行 `白名单 顶层 6 键 / 曲线 4 键`；反事实 A `icon` `24·7` / B `miner` 单文件 `base→bse` `12 处/5 种` / C **全库 4 处** `23·6`+`12·4`+**4 条**（逐文件各 1 条、汇总与基线一字不差）各 EXIT 1/1/1；`check_all` **86/86**、109 行、`git status` 恰 3 条；判据④四边界 —— `levels` 缺失 `3 份/3 曲线`、坏档 `5 份·份含键不计`、顶层数组、`curve` 非对象 `9 处·3 种`；全离线未构建未起服）+ **同族「未知键」面普查**（14 子目录 + 6 根文件逐面核三件事，结论：`skill_trees` 早有两处 WARN 不算缺口，真静默只剩 `affix_pools/`）+ 派 T-0164（`tools/` 下新建 `check_affix_pool_keys.py`，第四次两级同卡：`POOL_KEYS` 6 + `SLOT_KEYS` 3，基线 `2 份 / 顶层 11 处·6 种 / slots 6 处·3 种 / 0 条`，反事实 `12·7` / `slots 6·4` / **`11·6`+`6·3`·2 条**；`check_all` 86→87，新开池 C119）+ 三条口径 §13.172（R169-a 收口前先面普查 / R169-b 同卡两级覆盖率可不同、C 组只选 100% 的那级 / R169-c 有 WARN 仍入白名单要分开写） | `docs/ROUND-R169-POOLKEYS.md` |
| R170 | 验收 T-0164（词条池**两级**键尺上线：基线逐字 `2 份 / 顶层 11 处·6 种 / slots 6 处·3 种 / 0 条` EXIT=0、`-v` 首行 `白名单 顶层 6 键 / slots 3 键`；反事实 A 顶层 `icon` `12·7` / B 单文件 `slots.prefix→prefx` `slots 6·4` / C **两份 2 处** `11·6`+`6·3`+**2 条**（逐文件各 1 条、汇总与基线**一字不差**）各 EXIT 1/1/1；`check_all` **87/87**、93 行、`git status` 恰 3 条；判据④四边界 —— 缺目录 1 条无栈 / 坏档 `3 份·键不计` / 顶层数组 / `slots` 非对象顶层照计 `slots 3 处`；全离线未构建未起服）+ **「未知键」族九面收口**（十张卡 / 八把内容面尺 + 一把配置面尺 / `check_all` 78→87 / 14+6 面无静默）+ **实测 live↔jar 默认漂移 8 份**（100 份归一后 88·8·4，raw 9 ⇒ 1 份纯 EOL；8 份滞后全是 live 缺 jar 新增键/注释；`ensureDefaults` 只补缺不覆盖；**mtime 判据被证伪** —— `demo_chestplate` live 晚 183 秒却滞后）+ 派 T-0165（新建 `core/command/ConfigDriftCommand.java` 纯只读 + `RedtaleCommand.java` 挂 1 行，`/redtale config drift` 现读现比、返回漂移份数，真机期望 `88·8·4`） + 三条口径 §13.173（R170-a 只认内容 / R170-b 先归一 / R170-c 收口要报清单） | `docs/ROUND-R170-POOLKEYS.md` |
| R171 | 验收 T-0165（`/redtale config drift` **真机收口**：构建 EXIT=0、jar 732483 B、主类精确 1；形态 6 项全中 —— `node()`=1 / `literal("config")`=1 / wc **102** / `net.minecraft`=4 / 写盘 API=0 / `git status` 恰 3 条；真机 `Done (2.412s)` 后首跑**逐字** `[redtale] 配置漂移：一致 88 · 内容不同 8 · 仅 live 有 4（live 共 100 份）` + 8 名点满字典序 + 4 名，**返回值经 `execute store result score` 读出 = 8**；反事实 live `crit.json5` 追加 `// drift probe`（不重启）→ `87 · 9 · 4`、`crit.json5` 恰插第 2 位、折 `…等 1 份`、读数 **9**，`cp` 还原 `cmp IDENTICAL` → 退回 `88 · 8 · 4` / **8**）+ **数出产物面缺口**（`EnchantmentGenerator.generateAll` 只写不删 ⇒ 配置删除后产物仍生效；`check_enchants --datapack` 只 `[提示]`、`check_all` 离线不读 world、`config drift` 只比 jar↔live 配置 ⇒ 产物面**无人看得见**；实测产物 **18** ↔ 配置 **17**、仅产物有 **1** = `frost_edge`）+ 派 T-0166（新建 `core/command/DatapackDriftCommand.java` 纯只读 + `RedtaleCommand.java` 挂 1 行，`/redtale datapack enchant` 只比文件名 stem、返回 `orphan+missing`，真机期望 `18·17·1·0` / 返回 1；反事实 `zz_probe.json5` → `18·18·1·1` / 返回 2）+ 三条口径 §13.174（R171-a 返回码数字化 `execute store result` / R171-b 配置面与产物面是两张网 / R171-c 「文件名即输出键」冻结须写明划出面） | `docs/ROUND-R171-CONFIGDRIFT.md` |
| R172 | 验收 T-0166（`/redtale datapack enchant` **真机收口**：构建 EXIT=0、jar 737745 B、主类精确 1；形态 6 项全中 —— `node()`=1 / `literal("datapack")`=1 / `literal("enchant")`=1 / wc **95** / `net.minecraft`=6 / 写盘 API=0 / `git status` 恰 3 条；真机 `Done (2.411s)` 后首跑**逐字** `[redtale] 附魔产物对账：产物 18 · 配置 17 · 仅产物有 1 · 仅配置有 0` + `  仅产物有：frost_edge`，**返回值经 `execute store result score` 读出 = 1**；反事实 live 新建 `enchantments/zz_probe.json5`（不重启不 reload）→ `18 · 18 · 1 · 1` + `  仅配置有：zz_probe`、读数 **2**，删文件退回 `18 · 17 · 1 · 0` / **1** —— `missing` 侧首次被真机点亮）+ **派 T-0167**（新建 `core/command/WeaponAttrDriftCommand.java` 纯只读 + `RedtaleCommand.java` 挂 1 行，`/redtale weaponattr` 对账「武器动作产物 ↔ 内部引用」，真机期望 `1·1·0·0` / 返回 0；反事实 `1·2·0·1` / `1·0·1·0`）+ **派单前现查推翻 C122 两条原设想**（期望集不是 items 全量也不是定义集，而是「引用里内部命名空间的 path 子集」；6 条 `bettercombat:*` 外部引用的「无产物」是**正常态**，`WeaponAttributesGenerator:100-105` 直接 `continue`，算进去必造 6 条假 `missing`）+ **新发现命令树同名 literal 静默覆盖**（Brigadier `children` 以名字为键，第二个 `literal("datapack")` 会覆盖掉 `enchant` 分支，而 `check_commands`/`check_all`/编译期全绿 ⇒ 新命令走根级字面量，新开池 **C123**）+ 三条口径 §13.175（R172-a 同族照抄只能抄形态不能抄期望集 / R172-b 不往 VERIFIED 的 `node()` 里塞同名 literal / R172-c 「正常态无产物」要从期望集剔出） | `docs/ROUND-R172-DATAPACKDRIFT.md` |
| R173 | 验收 T-0167（`/redtale weaponattr` **真机收口**：构建 EXIT=0、jar 743309 B、主类精确 1；形态 6 项全中 —— `node()`=1 / `literal("weaponattr")`=1 / `literal("datapack")`=0 / wc **110** / `net.minecraft`=6 / 写盘 API=0 / `git status` 3 条；真机 `Done (2.572s)` 首跑逐字 `产物 1 · 引用 1 · 仅产物有 0 · 仅引用有 0` + 返回 **0**，反事实 A `1·2·0·1`/1、B `1·0·1·0`/1 均还原 —— **`orphan` 侧首次点亮**）+ 派 T-0168（`tools/` 下新建 `check_weapon_base_cover.py`：武器基底 ↔ `weapon_attributes` **双向**覆盖尺，基线 `15/6/9/0`、反事实 `16/7/9/1`/`15/7/8/1`/`15/6/9/1`，`check_all` 87→88） | `docs/ROUND-R173-WEAPONBASE.md` |
| R174 | 验收 T-0168（武器基底 ↔ `weapon_attributes` **双向覆盖**尺上线：基线逐字 `共 15 份物品定义 · 武器基底 6 件 · 非武器基底 9 件 · 0 条问题` EXIT=0、`-v` 首行 `武器基底白名单 8 键`；反事实 A `16/7/9/1`、B `15/7/8/1`、C **`15/6/9/1`**（汇总与基线一字不差、只问题数 0→1）各 EXIT 1/1/1；`check_all` **88/88**、92 行、`git status` 3 条；判据④四边界 —— 缺 `items/` 1 条无栈 / 坏档 `16 份` 两计数不变 / 删 `base` 武器基底落 5 / 空串算缺；全离线未构建未起服）+ **离线探针推翻 R172-b 的 Brigadier 前提**（brigadier 1.3.10 + guava 32.1.2 跑 20 行：两个同名 `literal("content")` 兄弟 → `content -> [check, list]` **合并、子命令全在**；只有同名叶子双方 `executes` 才后者覆盖 `111/222`→222；线上同证 `RedtaleCommand.java:92,94`）⇒ **C123 收窄**为「不造同名叶子」、原口径降级为省事写法 + **数出「第二份真相」族第一例**（`ItemBase` 14 常量 vs `check_equipment_slots.SLOT_OF` / `check_set_reach.SLOT_OF` / `check_mob_equipment.BASE_IDS` / `gen_item_lang.ZH`·`.EN` 五张手抄表零对账；值写错比缺键隐蔽、`names.get(id,id)` 让第 15 个基底静默回落裸 id）+ 派 T-0169（`tools/` 下新建 `check_base_tables.py`，`ast` 解析 5 张表 + 正则读 ItemBase，槽位表比键集+值、其余只比键集，基线 `14 个基底 · 5 张派生表 · 0 条`，反事实三组均 `14·5·1`，`check_all` 88→89，新开池 C125）+ 三条口径 §13.177 | `docs/ROUND-R174-BASETABLES.md` |
| R175 | 验收 T-0169（`ItemBase` 14 基底 ↔ 5 张手抄派生表 **「第二份真相」族第一例**尺上线：基线逐字 `共 14 个基底 · 5 张派生表 · 0 条问题` EXIT=0、`-v` 首行逐字；反事实 A `多出 totem` / B `SLOT_OF[ring] = OFFHAND，ItemBase 是 MAINHAND（槽位写错，modifier 挂到别的槽）` / C `缺 amulet` 各恰 1 条、末行 `14·5·1`、EXIT 1/1/1；`check_all` **89/89 红 0**、wc 136；判据④四边界全过，含「`ZH = {` 加一行其实不坏语法」的反坑）+ **裁 S8 的文案冲突**（规则区「缺基底」vs 验收「缺」→ 以验收列为准，模板改 1 处，R175-a）+ **派 T-0170**（8 原型两 Java 权威 `MobSpec.BASES` ↔ `RedtaleEntities.PROTOS` + 尺侧 `check_mobs.BASES` 三向对账，派前判据实测七组，三组反事实均 `8·3·1`）。文档 `docs/ROUND-R175-MOBBASES.md` |
| R176 | 验收 T-0170（8 原型两 Java 权威 `MobSpec.BASES` ↔ `RedtaleEntities.PROTOS` + 尺侧 `check_mobs.BASES` 三向对账**上线**：基线逐字 `共 8 个原型 · 3 份名单 · 0 条问题` EXIT=0、`-v` 首行逐字；反事实 A `BASES 多出 totem` / B `BASES 缺原型 ambient` / C 删 Java `Proto("ambient"…)` → `MobSpec.BASES 多出 ambient（BASES 有、RedtaleEntities 没注册）`（`-v` 降到 `Proto（7）`）各恰 1 条、末行 `8·3·1`、EXIT 1/1/1；`check_all` **90/90 红 0**、wc **115**；判据④四边界含 `0·0·1` 早退 / 坏档仍 `8·3·1` 份名单 3）+ **数出「第二份真相」族第三例**（16 条原语的「id → 类别」被手抄进 4 张白名单表 —— `check_scripts.py:7,8-11,12` 与 `check_skills.py:7`，其中表 3 与表 4 **逐字重复**却分别喂两个门禁；已有链只到「类↔注册」「Java id↔SKILLS §4」，白名单表无人核；假红挡生产 / 假绿让 `ScriptRegistries.effect(id)` 返 `null` 零日志）+ 派 T-0171（`tools/` 下新建 `check_primitive_tables.py`，Java 类正则 + 4 表 ast，判据**分层** Java↔表1~3、表4↔表2，末行 `13·3·2·5·0`，反事实 A/B/C/D 各恰 1 条，`check_all` 90→91，新开池 C127）+ **新形态：Python ↔ Python 表间漂移**+ 三条口径 §13.179（R176-a 表间漂移必须指定谁跟谁比 / R176-b 假红与假绿分开记账 / R176-c 「逐字重复」不等于「一致」） | `docs/ROUND-R176-PRIMTABLES.md` |
