# R156 · 验 T-0150（附魔一档 9→13 收口）+ 真机定性「组件名写错 = 整条附魔静默不注册」+ 派 T-0151（effects 组件名白名单尺）

- 日期：2026-12-02 10:2x~10:5x
- 里程碑：**M4 附魔一档 13 条收口**（D32 数据点：`effects` 组件种类 **8→13**，仓库内 **13 distinct / 15 处引用**）
- 卡板：T-0150 `[DONE]` → **`[VERIFIED]`**；派 **T-0151**（在制品 1/3）

## 1. 静态验收（三条，逐字）

| 项 | 读数 |
|---|---|
| `check_enchants.py` | `共 13 个文件 · 没有发现问题 ✓` EXIT=0 |
| `check_enchant_cost_forms.py` | `共 1 份附魔代价字段口径对账表 · 0 条问题` |
| `check_enchant_slot_forms.py` | `共 1 份附魔槽位字段口径对账表 · 0 条问题` |
| `check_enchant_definition_ints.py` | `共 1 份附魔定义整数字段口径对账表 · 0 条问题` |
| `check_enchant_exclusive.py` | `共 13 份附魔互斥引用表 · 0 条问题` |
| `check_enchant_args_sync.py` | `共 1 份附魔脚本参数对账表 · 0 条问题` |
| `check_defaults.py` | `清单 90 条 · 磁盘 90 个 · 问题 0 条` |
| `check_all.py` | `共 76 个脚本 · 跑成 76 · 跳过 0 · 红 0` EXIT=0 |
| `check_lang.py` | `共 2 个文件 · 0 条问题` |

形态：`git status --porcelain` 恰 **8 条**；numstat **`4	0`** 三处（ConfigStore / en_us / zh_cn）；四份新文件 `wc -l` **30 / 26 / 34 / 26**；python 逐字比对 4/4 MATCH（与卡面代码块唯一差量是我方比对脚本的尾行空行）；CR 0；禁词 0。

## 2. 真机（构建 + 测试服 2 启 2 停）

- 构建 `gradle build --offline` EXIT=0（锁取删 23s），jar **722069 B**（R155 为 718775，+3294 B = 四份 JSON5）；`unzip -l` 确认 `redtale/defaults/enchantments/` **13 份**。
- live 部署：`mods/redtale_project-0.1.0.jar` → `.r155.bak`；覆盖后 `stat` **722069** 命中。
- **第 1 启** `Done (2.426s)`：`ConfigStore` 补种 4 份（config **9→13**）、生成器写 datapack（**10→14**），**TagLoader 0 条 / invalid item 0 条**（与 R155-a 的「首启必刷」不同，见 §3）。
  - 同启 `redtale enchant list` 已经 **14 条**（**配置面**，不代表注册表）；
  - 同启原版 `/enchant @e[tag=r156probe] redtale_project:endless_quiver 1` → **`Can't find element 'redtale_project:endless_quiver' of type 'minecraft:enchantment'`** ⇒ **R154-c 第三次复现：必须重启**。
- **第 2 启** `Done (2.371s)`：TagLoader 0 / invalid item 0 / RedtaleProject WARN·ERROR 0。
  - `redtale reload` → **94 份**（R155 为 90，+4 = 四份新默认文件）；
  - `redtale enchant list` → **14 条 = 13 内容 + `frost_edge` 残留**；
  - `redtale status` → 内容 18 件 / 基底 14 / 属性 80；
  - `redtale validate` → 18 件 / 问题 0。
- **原版 `/enchant` 四条各命中一次，`data get` 回读**：

| 附魔 | 物品 | 回读组件 |
|---|---|---|
| `redtale_project:endless_quiver` | 弓 | `{levels: {"redtale_project:endless_quiver": 1}}` |
| `redtale_project:deep_pierce` | 弩 | `{levels: {"redtale_project:deep_pierce": 4}}` |
| `redtale_project:master_angler` | 钓竿 | `{levels: {"redtale_project:master_angler": 3}}` |
| `redtale_project:super_mending` | 钻石剑 | `{levels: {"redtale_project:super_mending": 1}}` |

显示名为 `Endless Quiver` / `Deep Pierce` / `Master Angler` / `Super Mending` ⇒ `gen_enchant_lang.py` 的 104 键生效。

## 3. 真发现 ①：首启「两类错」不是必然（R156-b，修正 R155-a 的强表述）

T-0150 的第 1 启**零** `TagLoader`、**零** invalid item，而 R155 的第 1 启各有 4 条。差别在补种/生成与 tags 重写的先后（同一份代码，取决于落盘时机）。**能成立的强断言只有一条：新增附魔必须重启**（第 1 启 `/enchant` 必报 `Can't find element`）；「首启必刷两类错」不能当判据用。判据统一为「**重启后 `/enchant` 命中**」。

## 4. 真发现 ②：组件名写错 = 整条附魔静默不注册（R156-a，本轮最重要）

把 `super_sharpness.json5` 复制成 `id: redtale_project:t156_typo`、组件键改成 `"minecraft:damage_typo"`，投进 live 并重启：

| 观测面 | 读数 |
|---|---|
| 生成器产物 | `world/datapacks/.../enchantment/t156_typo.json` **照写**，键名原样 `minecraft:damage_typo` |
| 启动日志 | **0 条 WARN / 0 条 ERROR**，全文 **零提及** `t156_typo` |
| `redtale enchant list` | 照旧列出 **15 条**（配置面第 15 条就是它，组件列打 `minecraft:damage_typo`） |
| 原版 `/enchant` | **`Can't find element 'redtale_project:t156_typo' of type 'minecraft:enchantment'`** |

⇒ **写错一个字母 = 整条附魔不进注册表，且没有任何日志线索**。源头：`EnchantmentGenerator.java:146-153` 原样透传 `effects`（只核 `max_level`/`weight`/`anvil_cost` 的数字形态），`check_enchants.py:110-131` 只从 effects 里捞 `scripted` 的 script 引用。

反事实：整份 `defaults/` 副本里同样写错 → 六把附魔尺（`check_enchants` / `cost_forms` / `slot_forms` / `definition_ints` / `exclusive` / `args_sync`）**逐字全绿 EXIT=0**，`check_numeric` 也 `0 条问题`。

## 5. 清场（R156-c 三步）

删 `config/.../enchantments/t156_typo.json5` → `redtale reload`（打 `94 份`，datapack 仍 15 份 ⇒ 孤儿不自清）→ 停服 → 手删 `world/datapacks/.../enchantment/t156_typo.json` ⇒ 目录回 **13 配置 / 14 产物**（14 = 13 + `frost_edge` 残留）。探针僵尸 `r156probe` / `r156p1` / `r156t` 全部 kill，`stop` 后 25567/25577 无 LISTEN。

## 6. 派 T-0151（`effects` 组件名白名单尺）

- 缺口：6 把附魔尺 + `check_numeric` 全不读组件键名（反事实已证），而写错的后果是整条静默不注册（§4 真机已证）。
- 接口冻结：白名单 = `docs/ENCHANT-API.md` §1 F3 的 **30 个** `EnchantmentEffectComponents`（javap 实测）；三条判据（`effects` 是对象 / 键名 ∈ 白名单 / 组件值是非空 list 且每项含 `effect.type`）；`effect.type` **值域不核**（无权威表）。
- 基线：13 份 / **15 处** / **13 种**；新尺读数写死 `共 13 份附魔 · 15 处组件引用 · 0 条问题`，`check_all` **76→77**。
- 卡内自带尺自证：注入 `damage_typo` 副本必报 **恰 1 条** EXIT=1；`--dir` 指向不存在目录打 `目录读取失败` + `1 条问题`、不抛栈。

## 7. 口径（§13.159）

| 编号 | 一句话 |
|---|---|
| R156-a | **组件名写错 = 整条附魔静默不注册**：生成器照抄进 datapack、日志零提示、`enchant list`（配置面）照旧列出，只有原版 `/enchant` 报 `Can't find element`。判「附魔在不在」只有 `/enchant` 一条真判据。 |
| R156-b | **「首启必刷两类错」不是必然，能断言的只有「必须重启」**：R155 首启 8 条、R156 首启 0 条，差别在补种/生成与 tags 重写的时机。判据写「重启后 `/enchant` 命中」，不写「首启有没有报错」。 |
| R156-c | **临时验件清场三步**：删 config → `redtale reload`（重建 datapack 与 tags）→ 停服后手删 datapack 孤儿。`reload` 不会删产物（本轮 15 份保持不动即是证据）。 |
| R156-d | **判「有没有校验」先读源码的透传分支**：`PASS_THROUGH` + `numericKey()` 两句就说明 `effects` 内部零校验；再拿反事实（写错 → 六把尺全绿）+ 真机（`/enchant` 不认）双向坐实，才算「洞」不是「感觉」。 |

## 8. 环境

| 项 | 状态 |
|---|---|
| 构建 | 1 次（锁取删 23s），jar 722069 B |
| 测试服 | **2 启 2 停**（验 T-0150 两启；另用 1 启验 R156-a 的真机反事实，共 **3 启 3 停**） |
| 正式服 | **未触碰**（25565~25579 全程无 LISTEN） |
| 备份 | live jar `.r155.bak` |
| 夹具 | `E:/tmp/r156cf`（反事实副本）、live `t156_typo.json5`、datapack `t156_typo.json` 全部已删 |
| 探针 | `r156probe` / `r156p1` / `r156t` 三只僵尸已 kill，掉落物已清 |
| 门禁 | 七门禁全 0（check_all 76/76、tasks **151** 在制品 1、contracts **132**、docs、rounds/ownership/checkall） |
