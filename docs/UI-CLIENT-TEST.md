# 真机客户端 UI 实测规程（S7 维护）

> 目的：**每个玩家能看见的界面都必须真机跑一遍、F2 截图、记可用性结论**。
> 不能拿 RCON 控制台输出代替玩家视角——R192 已经抓到一条只有真机才暴露的事实（见 §3）。

## 1. 启动与接线（一次完整巡检）

> 路径口径（2026-12-29 R229 补）：下表中的 `E:/server-test`、`E:/client/rt-test` 为 srv 机原路径；dev 机（本机无 `E:` 盘）分别对应 `D:/minecraft/Redtale/04_Server/server-test`、`D:/minecraft/client/rt-test`，R216 起各节已用 dev 路径。测试服端口 `25567/25577`，客户端启动 `python scripts/launch.py 127.0.0.1:25567`。

| 步 | 命令 / 动作 | 备注 |
|---|---|---|
| 1 | 测试服 `E:/server-test`：`java -Xms2G -Xmx4G ... @libraries/net/neoforged/neoforge/21.1.257/win_args.txt nogui > console-r<NNN>-ui.log 2>&1`（后台） | 看重定向日志的 `Done (`；4 条 RecipeManager ERROR 是他模噪声 |
| 2 | 客户端模组对齐：`E:/client/rt-test/mods/` 必须有 `E:/server-test/mods/` 的**全部** jar（除本模组自己用最新构建），外加 `[前置]SimplyTooltips-neoforge-0.1.5.jar`（取自 `E:/client/赤物语N客户端-0.0.1/.minecraft/mods/`） | 缺 BetterCombat/GlitchCore → 登录即断（通道不匹配）；缺 simplytooltips → 客户端 ModLoadingCrash |
| 3 | 客户端 jar 同步：`cp E:/RedtaleProject/build/libs/redtale_project-0.1.0.jar E:/client/rt-test/mods/`，核对 md5 | 旧 jar 会读到旧内容 |
| 4 | 启动客户端：`cd E:/client/rt-test && python launch.py 127.0.0.1:25567 > client_r<NNN>.log 2>&1`（后台） | `launch.py` 带 `--quickPlayMultiplayer`，自动进服；`--username AkiTest` |
| 5 | 等 `console-r<NNN>-ui.log` 出现 `AkiTest joined the game` | 约 60~90s（title → 资源重载 → 登录） |
| 6 | RCON 发物品：`python tools/rcon.py --server E:/server-test "execute as AkiTest run redtale give demo_longsword"` | `give` 需要玩家上下文；控制台直跑会 `give 需要玩家上下文`。RCON 源权限 4，`execute as` 不改权限 |
| 7 | 注入输入 / 截图（§2） | |
| 8 | 收尾：客户端 **按 PID** `taskkill //PID <pid> //F`（`-Xms1G` 那个 java）；`rcon deop AkiTest`（如果 op 过）；`rcon stop`；确认 `25567/25577` 已释放、正式服 `25565/25575`（PID 46640）未动 | **绝不按映像名杀 java** |

## 2. 输入注入（RDP 会话锁定时的可用办法）

本机 1920x1080 桌面存在（`GetSystemMetrics` 正常），但会话处于锁屏态：`SetForegroundWindow` 返回 **0**，`keybd_event`/`mouse_event` 送不到 GLFW。**改向客户端窗口 PostMessage** 成功（GLFW 3.3.3 的 windowProc 直接更新 `window->keys[]` / `virtualCursorPos`，Minecraft 每 tick 轮询 `glfwGetKey`）：

```python
# 找窗口：EnumWindows 里标题含 "Minecraft NeoForge" 且含 "多人游戏" 的那个（进服后标题会带服务器类型）
h = hwnd
def key(vk, scan, hold=0.07):          # 例：T=0x54/0x14  E=0x45/0x12  Enter=0x0D/0x1C  F2=0x71/0x3C
    lp = (scan << 16) | 1
    u.PostMessageW(h, 0x100, vk, lp); time.sleep(hold); u.PostMessageW(h, 0x101, vk, lp | 0xC0000000)
def typ(text):                          # 文字（聊天栏）走 WM_CHAR
    for ch in text:
        u.PostMessageW(h, 0x102, ord(ch), 1); time.sleep(0.02)
def move(x, y):                         # 鼠标（客户端坐标）走 WM_MOUSEMOVE
    u.PostMessageW(h, 0x200, 0, ((y & 0xFFFF) << 16) | (x & 0xFFFF))
```

- 发聊天命令：`T` → 等 0.45s → `typ("/redtale ...")` → `Enter`。
- 背包悬停：`E`（VK 0x45）打开背包 → `move()` 到槽位中心（1280x720 窗口、GUI scale 3：创造背包快捷栏第 1 格约 `(410, 515)`，相邻 +43px）。
- 截图：**发 `F2`（0x71）**，游戏自己把帧缓冲存进 `E:/client/rt-test/screenshots/YYYY-MM-DD_HH.mm.ss.png`（1280x720）。**不要用桌面 BitBlt**（锁屏态抓到全黑）。
- 已知副作用：创造背包截图里 tooltip 靠近屏幕下沿时，底部几行会被屏幕裁掉（`01`/`03`/`04` 的孔位/套装行）。

## 3. 实测记录

### R191（03:10~03:20）物品 tooltip
- 5 件内容 tooltip 真机渲染：`docs/art/ui/01~05`；HUD `00`。
- 结论：tooltip 文本与服务端 `/redtale tooltip` 同一段 `ContentTooltip` 逻辑，数值同源；图标仍是原版占位贴图（D10 真美术未开工）。
- 未验：客户端目录无 `config/redtale_project/display.json5`，tooltip 走默认口径（DPS 关）；「客户端自己 `client.json5` 切 DPS/属性明细」没有真机证据。

### R192（03:32~03:36）聊天栏命令面
- **真机发现**：普通（非 OP）玩家在聊天栏输入 `/redtale items` → 客户端报「未知或不完整的命令。位于第 1 个字符：/」（`docs/art/ui/13_chat_nonop_unknown.png`）。根因：`RedtaleCommand.register` 根节点 `.requires(src -> src.hasPermission(2))`，命令树对非 OP 不下发；RCON 源权限 4 所以控制台一直正常。→ **语义要定**：`/redtale` 继续 OP-only（管理面），还是要给玩家一个低权限子入口（如 `/redtale tree` / 属性查看）？现状 = 玩家完全打不开 `/redtale`。
- `op AkiTest` 后实测可用并截图：`/redtale items`（06）、`display`（07）、`attr`（08）、`attr "redtale_project:physical_damage"`（09）、`socket list`（10）、`tree list`（11）、`tree state "mage_arcane"`（12）、`give`（见 12 同屏）。全部有输出、无红字。
- 参数形态：`attr <id>` / `tree state <id>` / `tree info <id>` 的 id 走 `StringArgumentType.string()`，带引号或直接写 `redtale_project:physical_damage` 均可；`tree state` 必须带树 id，缺参报红（R192 已见，实测 `/redtale tree state mage_arcane` 大白字无输出/红字 → 需引号 `"mage_arcane"`）。
- `give` 发放后快捷栏出现新剑（占位贴图为铁剑）。

## 4. 现有界面清单 & 待测清单

**已存在**：物品 tooltip（已测）；聊天栏 `/redtale *` 文本输出（OP，已测 8 条）；原版容器界面（未测，非本模组内容）。

**尚无代码**（`grep -rlE "extends Screen|openScreen|GuiGraphics|RenderGuiEvent|RegisterGuiLayers" src/main/java` 命中 **0 个文件**；`neoforge.mods.toml` 无 owo 依赖）：D30 的技能树界面、属性面板、物品编辑界面、法力条 HUD。落地后必须按本规程实测并补截图（空态 / 正常态 / 加点成功 / 加点失败 / 重载后状态）。

## R216（2026-12-27 03:1x）属性面板 `/redtale stats [melee|defense|spell|gather|general]`（T-0201）

- 环境：测试服 `D:/minecraft/Redtale/04_Server/server-test` 25567/25577（jar md5 `7b5e0df0cbe3706cef478e8cc4267906`）+ 真机客户端 `D:/minecraft/client/rt-test`（`scripts/launch.py 127.0.0.1:25567`，1280x720，玩家 `AkiTest`）；输入走 `PostMessage`（T / WM_CHAR / Enter / Esc / F2），鼠标点击走 `WM_MOUSEMOVE` + `WM_LBUTTONDOWN/UP`（GUI scale 3：槽 i 中心 = (424+54*col, 189+54*row)）。
- 一次性客户端设置：`options.txt` 改 `onboardAccessibility:false`（否则首次启动卡在「Welcome to Minecraft! Accessibility」向导、quickPlay 不进服）、`tutorialStep:none`、`joinedFirstServer:true`、`guiScale:3`（坐标固定）。
- 截图（`docs/art/ui/`）：
  - `stats-panel-noop.png`（**失败态**）：`deop AkiTest` 后 `/redtale stats` → 原版红字 `Unknown or incomplete command, see below for error` + `redtale stats<--[HERE]`（根 `requires(hasPermission(2))`，Q-027 一致）。
  - `stats-panel.png`（**正常态**）：`op AkiTest` 后 `/redtale stats` → 3 行箱子，标题 `赤物语 · 属性 · 近战与物理`，槽 0~11 铁剑 12 条，槽 26 屏障「关闭」，槽 12~25 空。
  - `stats-panel-hover.png`：悬停槽 0 → tooltip `攻击伤害 / 当前 12（1 层）` + 原版属性描述；证明 `ItemLore` 生效、`AttributeBreakdown.num` 与 `entries().size()` 口径一致。
  - `stats-panel-click.png`：点槽 0 → 聊天回执 `[stats] 攻击伤害 = 12`（面板未关）。
  - `stats-panel-closed.png`：点槽 26 → `sp.closeContainer()` 面板关闭，回到世界。
  - `stats-panel-spell.png`：`/redtale stats spell` → 标题 `赤物语 · 属性 · 法术与资源`，槽 0~17 紫水晶碎片 18 条（本轮未单独截 spell 组点槽回执；点槽回执证据为 `stats-panel-click.png` 的 MELEE 组 `[stats] 攻击伤害 = 12`，R228 证据核查纠错）。
- 控制台/RCON 失败态：`redtale stats`、`redtale stats spell` → `[redtale] stats 需要玩家上下文`（return 0，无开窗、无 NPE）。
- 五组条数（服务端 latest.log 行 265/268/269/270/271，`[stats] AkiTest 打开属性面板 · …`）：MELEE 12 / SPELL 18 / GATHER 10 / GENERAL 6 / DEFENSE 18，与卡面现值一致；`reserved()` 16 条均未上车。
- 收尾：客户端 WM_CLOSE 退出、RCON `stop` rc=0、25567/25577 端口释放。
- 已知痕迹：截图聊天栏残留「Saved screenshot as …」系统行与先前非 OP 红字（同会话历史消息，非缺陷）；客户端语言为英文（原版失败态显示英文原文）。

## R217（2026-12-27 05:2x~05:4x）技能树面板 `/redtale treepanel <tree>`（T-0202）

- 环境：测试服 `D:/minecraft/Redtale/04_Server/server-test` 25567/25577（jar md5 `1a11e74f9ea5cbfbf1249dc56d575d0a`）+ 真机客户端 `D:/minecraft/client/rt-test`（`scripts/launch.py 127.0.0.1:25567`，1280x720，guiScale 3，玩家 `AkiTest`）；输入 `PostMessage`（T / WM_CHAR / Enter / F2），点击 `WM_MOUSEMOVE` + `WM_LBUTTONDOWN/UP`。
- **槽位坐标（本轮逐像素重测，R216 旧值作废）**：6 行箱子槽 0 中心 `(424, 106)`，列 +54、行 +54；关闭槽 53 = `(856, 376)`。R216 的 `y=189` 实际是 row1 中心，用它点击会「点了没反应」。
- 截图（`docs/art/ui/`）：
  - `treepanel-noop.png`（**失败态**）：`deop AkiTest` 后 `/redtale treepanel "warrior_vanguard"` → 原版红字 `Unknown or incomplete command` + `redtale treepanel "warrior_vanguard"<--[HERE]`。
  - `treepanel.png`（**正常态**）：OP 后开面板 → 6 行箱子，标题 `赤物语 · 技能树 · 战士 · 先锋`；13 个铁斧节点落 row0 槽 1、row1 槽 9~12、row2 槽 18~21、row3 槽 27~30；槽 53 屏障「关闭」。
  - `treepanel-hover-root.png`：悬停槽 1 → `起点 / 可点亮 · cost 0`（lore 行后接原版斧 `When in Main Hand` 描述，属原版物品组件，非本模组内容）。
  - `treepanel-click-root.png` / `treepanel-click-atk1.png` / `treepanel-click-atk2.png` / `treepanel-click-gale-nopoints.png`：连点 root → 迅捷 I → 迅捷 II → 疾风斩 四次成功（聊天 `[tree] <名> 点亮成功 · 剩余 N 点`；服务端 `[treepanel] … 剩余 25|24|22|19 点`）。
  - `treepanel-state.png`：聊天栏 `/redtale tree state "warrior_vanguard"` 与面板同屏（辅证）。
  - `treepanel-hover-gale.png`：`疾风斩 / 已点亮 · cost 3`；`treepanel-hover-heavy2.png`：`重击 II / 不可点亮 · 缺前置 heavy_1`。
  - `treepanel-click-taken.png`：点已点节点 → `[tree] 迅捷 I · 已点亮 · cost 1（点已点节点只查看，不重复扣点）`。
  - `treepanel-click-heavy2-prereq.png`：点未满足前置节点 → `[tree] 重击 II 未点亮 · missing_prereq · heavy_1`。
  - `treepanel-closed.png`：点槽 53 → 面板关闭回世界。
  - `treepanel-badtree.png`（**失败态**）：关窗后 `/redtale treepanel "nope"` → 红字 `[redtale] 没有技能树 nope（现有 [mage_arcane, warrior_vanguard]）`，不开窗。
- 控制台/RCON 失败态：`redtale treepanel warrior_vanguard` → `[redtale] treepanel 需要玩家上下文`（return 0）；`redtale treepanel`（无参）→ `Unknown or incomplete command`。
- 服务端证据（`latest.log`）：行 386 打开（`13 个节点`）、行 388/392/396/400 四次点亮（剩余 25/24/22/19）；`TreeService` 同秒行 387/391/395/399 `技能树：AkiTest 点 …（已点 N 个，modifier M 条）`。
- 收尾：客户端 WM_CLOSE、RCON `stop` rc=0、25567/25577 释放。
- 未验半边：右键/Shift 点击（`ChestMenuBase` 只放行 `PICKUP+button0`）；`mage_arcane` 树未逐一点（同一套槽映射）。

## R218（2026-12-27 07:2x 真机 / 09:4x S7 复核）孔位面板 `/redtale socket`（T-0203）

- 环境：测试服 `D:/minecraft/Redtale/04_Server/server-test`（jar md5 `46f70d89…`，`bak_r217` 旧 jar 在 mods 目录）+ 真机客户端 `D:/minecraft/client/rt-test`（1280x720，guiScale 3，玩家 `AkiTest`）。
- 截图（`docs/art/ui/socket-panel*.png`，7 张）：
  - `socket-panel-noop.png`（**失败态**）：`deop AkiTest` 后 `/redtale socket` → 原版红字 `Unknown or incomplete command, see below for error` + `redtale socket<--[HERE]`。
  - `socket-panel-empty-hand.png`（**失败态**）：`op` + 清空背包后 `/redtale socket` → 红字 `[redtale] 主手没有物品`，不开窗。
  - `socket-panel-no-sockets.png`（**失败态**）：主手 `demo_boots`（灰烬战靴，无 sockets 段）→ 红字 `[redtale] 主手物品没有孔位`，不开窗。
  - `socket-panel-normal.png`（正常态）：主手 `demo_longsword`（示范长剑）→ 6 行箱子标题 `赤物语 · 孔位 · 示范长剑`，槽 0/1 铁粒（孔位）、槽 53 屏障 `关闭`；latest.log 行 299 `[socket] AkiTest 打开孔位面板 · demo_longsword · 2 个孔位`。
  - `socket-panel-hover-slot0.png`：悬停槽 0 tooltip。
  - `socket-panel-click-slot0.png`：点槽 0 → 聊天 `[socket] 孔位 1 · offensive · 空 · 可镶嵌`（面板未关）。
  - `socket-panel-closed.png`：点槽 53 → 面板关闭回世界。
- 控制台/RCON 失败态：`redtale socket` → `[redtale] socket 需要玩家上下文`（return 0，不开窗）。
- 服务端证据（`latest.log`）：行 266 deop / 269 op / 275 发 `demo_boots` / 278 换主手 / 289 清包 / 292 发 `demo_longsword` / 295 换主手 / 299 打开面板（2 个孔位）。
- **S7 复核结论**：形态 + 门禁 + 真编译 + 截图/日志三方通过 → VERIFIED（R218）；**本轮未重跑真机**，S8 07:25 停服留痕缺失已挂账（PLAN §13.217 R218-d）。
- 未验半边：多孔位物品的槽 1 点击、已镶嵌（宝石）态渲染（`demo_longsword` 两孔皆空）；`socket` 只读展示，镶嵌写入下一张卡。

## R219（2026-12-28 05:2x~05:3x）tooltip 文案模板（T-0204，C143 / Q-025）

- 环境：测试服 `D:/minecraft/Redtale/04_Server/server-test` 25567/25577（jar md5 `2fa498174b73b6f220910dee0c7ebcaf`）+ 真机客户端 `D:/minecraft/client/rt-test`（1280x720，guiScale 3，玩家 `AkiTest`，创造模式）；驱动 `_tmp_r219_e2e.py`（RCON give/op/deop + `PostMessage` T/WM_CHAR/Enter/E/F2 + 悬停创造背包 hotbar 槽 0 `(410,515)`）。
- 截图（`docs/art/ui/`，7 张）：
  - `tooltip-armor.png`（正常态·护甲）：`demo_chestplate` → 原版 `When on Body: +20 Armor …` 之后出现本模组属性行 `护甲 +20` / `护甲韧性 +4.55` / `最大生命 +6.2`，再接 `词条 2：sturdy · vital`。
  - `tooltip-weapon.png`（正常态·武器回归）：`demo_longsword` → `≈ 12.721 /次（physical_damage +26.2%）` / `攻速 11.338 tick · 1.764 次/秒` / `词条 3：sharp · of_the_hunt · runed` / `技能 1：redtale_project:gale_slash` / `动作 bettercombat:claymore`（**无 `孔位` / `套装` 两行 → T-0205**）。
  - `tooltip-armor-reload.png`（热重载生效）：live `tooltip.json5` 改 `stat: "{name} = {value}"` + `/redtale reload` → 真机变 `护甲韧性 = +4.55` / `最大生命 = +6.2` / `护甲 = +20`。
  - `tooltip-weapon-reload.png`（热重载生效）：同时改 `damage: "伤害 {value}{percent} [R219]"` → `伤害 12.721 (physical_damage +26.2%) [R219]`。
  - `tooltip-weapon-emptysockets.png`（空串隐藏行）：`sockets: ""` + reload → 武器 `孔位` 行不显示（该行在真机本就不出，见 T-0205）。
  - `tooltip-weapon-badplaceholder.png`（未知占位符）：`damage: "伤害 {valuex}{percent}"` → 服务端 `WARN 配置告警：tooltip.json5：formats.damage 含未知占位符 {valuex}（原样显示）`（latest.log 05:34:42）并计入 reload 回执 `1 条告警`。
  - `tooltip-noop-reload.png`（**失败态**）：`deop AkiTest` 后 `/redtale reload` → 原版红字 `Unknown or incomplete command, see below for error` + `redtale reload<--[HERE]`。
- 真机首证（已修）：① 第一版客户端 `content == null` ⇒ 护甲属性行零输出；② 客户端无服务端配置 ⇒ 不接 `TooltipSync` 时热重载改文案真机不变。
- 收尾：live `tooltip.json5` 还原 + reload；客户端 WM_CLOSE、RCON `stop` rc=0、25567/25577 无 LISTEN。
- 未验半边：`孔位` / `套装` / `宝石` 三行真机不显示（T-0205）；`show_armor_stats: false` 关闭态未截图。

## R220（2026-12-28 07:2x~07:5x）tooltip 内容视图同步（T-0205，C143 续）

- **环境**：测试服 `D:/minecraft/Redtale/04_Server/server-test` 25567/25577（jar md5 `d66dd1e887e6bbddeb618059a29a884b`，旧 bak_r219b）+ 真机客户端 `D:/minecraft/client/rt-test`（1280x720，guiScale 3，玩家 AkiTest），F2 自动化 `_tmp_r220_e2e.py`。
- **截图（`docs/art/ui/`，4 张）**：
  - `tooltip-content-weapon-sockets.png`（正常态·武器）：`demo_longsword` 悬停 → `孔位 2：[offensive] 空 · [any] 空` / `套装 炽锻 1/2 · 生效 1 档`（R219 时这三行一行不出）。
  - `tooltip-content-armor-set.png`（正常态·护甲）：`demo_chestplate` → 属性行照旧 + `套装 炽锻 1/2 · 生效 1 档`（无 `（定义缺失）` 误报）。
  - `tooltip-content-gem-row.png`（正常态·宝石）：`gem_ruby` → `宝石 offensive · T1 · 组 ruby`。
  - `tooltip-content-weapon-set-reload.png`（热重载）：live `sets/emberforged.json5` 改名 `炽锻 → 炽锻R220` + `/redtale reload` → 真机 tooltip 即时变 `套装 炽锻R220 1/2 · 生效 1 档`。
- **首证缺陷（已修，第二轮复测）**：第一版真机套装行显示 `（定义缺失）` 且无 `生效 N 档` —— 客户端 `RedtaleCore.get().sets()` 恒空；修法 = 缺失判据改同步来的 `setName` 为空、生效档数用同步来的各档件数对 worn 计数。
- **收尾**：live sets 文件还原 + reload；RCON `stop` rc=0、25567/25577 无 LISTEN；客户端 WM_CLOSE。

## R221（2026-12-28 09:2x）tooltip `show_armor_stats: false` 关闭态补验（T-0204 遗留半边，零代码改动）

- **环境**：测试服 `D:/minecraft/Redtale/04_Server/server-test` 25567/25577（jar md5 `d66dd1e887e6bbddeb618059a29a884b`，未换 jar）+ 真机客户端 `D:/minecraft/client/rt-test`（1280x720，guiScale 3，玩家 AkiTest），驱动 `_tmp_r221_e2e.py`；live `tooltip.json5` 每次改动前存原文、finally 字节还原 + reload。
- **截图（`docs/art/ui/`，4 张）**：
  - `tooltip-armorstats-armor-off.png`（关闭态）：live `show_armor_stats: false` + `/redtale reload` → `demo_chestplate` 只剩原版 `When on Body` + `词条 2：sturdy · vital` + `套装 炽锻 1/2 · 生效 1 档`，本模组 3 行属性（护甲韧性/护甲/最大生命）不显示。
  - `tooltip-armorstats-weapon-off-regression.png`（回归）：同开关下 `demo_longsword` 全部行照旧（伤害/攻速/词条/技能/孔位/套装/动作）→ 开关不影响武器。
  - `tooltip-armorstats-armor-badvalue.png`（失败态）：`show_armor_stats: "yes"` + reload → 服务端 latest.log 行 283 `WARN 配置告警：tooltip.json5：show_armor_stats 不是布尔值（已用 true）`，真机属性行出现（回缺省 true）。
  - `tooltip-armorstats-armor-on.png`（还原态）：原文还原 + reload → `护甲韧性 +4.55` / `护甲 +20` / `最大生命 +6.2` 即时回来。
- **收尾**：live 配置 `cmp` 字节一致；客户端 WM_CLOSE；RCON `stop`（latest.log 行 316 `Stopping server`）、25567/25577 无 LISTEN。
- **结论**：T-0204 的 `show_armor_stats:false` 未验半边清零；C143 三段（T-0185/T-0204/T-0205）验收证据齐全。

## R222（2026-12-28 11:2x）孔位面板补验：多孔位槽 1 点击 + 已镶嵌态 + 右键忽略（T-0203 遗留半边，零代码改动）

- **环境**：测试服 `D:/minecraft/Redtale/04_Server/server-test` 25567/25577（jar md5 `d66dd1e887e6bbddeb618059a29a884b`，未换 jar）+ 真机客户端 `D:/minecraft/client/rt-test`（1280x720，guiScale 3，玩家 AkiTest），驱动 `_tmp_r222_e2e.py` / `_tmp_r222b.py`；收尾已 RCON `stop`（latest.log 行 303 `Stopping server`）、25567/25577 无 LISTEN、客户端 WM_CLOSE。
- **截图（`docs/art/ui/socket-r222-*.png`，9 张）**：
  - `socket-r222-multi-empty.png`（正常态·空孔多孔位）：`demo_longsword` 两孔皆空 → 槽 0/1 均为铁粒，槽 53 屏障，标题 `赤物语 · 孔位 · 示范长剑`；latest.log 行 271 打开 `demo_longsword · 2 个孔位`。
  - `socket-r222-slot1-click.png`：点槽 1 → 聊天 `[socket] 孔位 2 · any · 空 · 可镶嵌`（面板不关）。
  - `socket-r222-slot0-click.png`：点槽 0 → 聊天 `[socket] 孔位 1 · offensive · 空 · 可镶嵌`。
  - `socket-r222-rightclick.png`（失败态·右键忽略）：右键槽 0 → 无新回执、面板不关（`ChestMenuBase.clicked` 只放行 PICKUP+button0）；服务端日志无新增。
  - `socket-r222-gemmed.png`（已镶嵌态）：`/redtale socket insert 0 gem_ruby` 后重开 → 槽 0 绿宝石（已镶嵌）、槽 1 铁粒（空）；latest.log 行 276 打开面板。
  - `socket-r222-gemmed-click0.png` / `socket-r222-gemmed-click1.png`：点槽 0 / 槽 1 回执（截图中聊天被面板遮挡，全文见下两张）。
  - `socket-r222-chat-gemmed.png`：点槽 0 后关面板 → 聊天 `[socket] 孔位 1 · offensive · 已镶嵌 · 赤红宝石`。
  - `socket-r222-chat-slot1.png`：点槽 1 后关面板 → 聊天 `[socket] 孔位 2 · any · 空 · 可镶嵌`（与上一行同屏）。
- **服务端证据**：`redtale socket list` → `demo_longsword 孔位 2 · 已镶 1` / `[0] offensive → gem_ruby` / `[1] any → 空`；latest.log 行 258 加入 / 271、276、291、292 打开面板 / 303 `Stopping server`。
- **收尾**：`redtale socket extract 0` 取回宝石 + `clear AkiTest`；客户端 WM_CLOSE；RCON `stop` rc=0；25567/25577 无 LISTEN。
- **结论**：T-0203 未验半边（多孔位槽 1 点击、已镶嵌态渲染）清零。


## R223（2026-12-28 17:3x）玩家施法者路径补验（原语 11 条，零代码改动）

- **环境**：测试服 `D:/minecraft/Redtale/04_Server/server-test` 25567/25577（jar md5 `d66dd1e887e6bbddeb618059a29a884b`，未换）+ 真机客户端 `D:/minecraft/client/rt-test`；驱动 `_tmp_r223_e2e.py`（R223 主轮）/ `_tmp_r223b_e2e.py`（dot + weaken 二次）。
- **截图（`docs/art/ui/r223-*.png`，12 张）**：`r223-tp.png`（开阔传送落 (2.5,111,10.5)）/ `r223-tp-wall.png`（石墙未传送 WARN）/ `r223-leap.png`（前冲 z 2.5→4.09）/ `r223-beam.png`（未命中）/ `r223-aura.png`（牛血 10→4）/ `r223-summon.png`（cow ×2）/ `r223-trap.png`（布置）/ `r223-dot.png`（WARN 无目标）/ `r223-fx.png` / `r223-shield.png` / `r223-weaken.png` / `r223-cleanse.png`。
- **失败态**：`r223-tp-wall.png`（落点三检拦下）、`r223-beam.png`（射程内未命中）、`r223-dot.png`（无 target 上下文）三张为失败态留证。
- **结论**：11/12 通过；`beam` / `damage_over_time` 玩家瞄准分支真机 null（原因未定，见 PLAN §13.222 R223-b）；收尾 RCON `stop` + 客户端 WM_CLOSE + 25567/25577 无 LISTEN。


## R224（2026-12-28 19:2x）玩家瞄准分支补验（beam / damage_over_time，零代码改动）

- **环境**：测试服 25567/25577（jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未换）+ 真机客户端 `D:/minecraft/client/rt-test`；驱动 `_tmp_r224_e2e.py`。
- **截图（`docs/art/ui/r224-beam-hit.png`，1 张）**：pitch 10 时 beam 命中，聊天栏可见 `[script] beam · AkiTest → Cow · 距离 2.59 · 伤害 3.00 · 已结算`。
- **失败态**：pitch 0 的 `beam 未命中` 与 `damage_over_time 没有可用目标` 两条为失败态，证据在 `logs/latest.log` 行 275 / 331（同轮 A/D 对照），未单独截图（聊天栏已被下一条指令覆盖）。
- **结论**：R223-b 的 null 是眼高几何（眼 112.62 vs 牛顶 112.4），不是代码缺陷；玩家瞄准必须带俯角 `pitch ≥ 10`。收尾 RCON `stop` + 客户端 WM_CLOSE + 25567/25577 无 LISTEN。


## R225（2026-12-28 21:2x）fx 粒子/音效客户端观感补验（零代码改动）

- **环境**：测试服 25567/25577（jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未换）+ 真机客户端 `D:/minecraft/client/rt-test`；驱动 `_tmp_r225_e2e.py`；探针 `skills/r225_fx_probe`（flame ×64 + blaze.shoot）/ `r225_fx_badparticle` / `r225_fx_dust` / `r225_fx_none` / `r225_dot_fast`。
- **截图（`docs/art/ui/r225-fx-flame.png`、`r225-fx-flame2.png`、`r225-dot-fast.png`，3 张）**：`flame2` 逐像素扫描（R>170 · G>60 · B<90 · R−B>90）**6384 px** bbox (932,566)-(1023,719)，施法者体位火焰粒子特写可见；`flame` 首拍 0 px（时机偏晚，留档）。聊天栏回执 `[redtale] 释放 redtale_project:r225_fx_probe：跑了 1 条 effect`。
- **失败态**：坏粒子 id / dust 带参 / 空参三条 WARN（latest.log 行 285 / 287 / 289），均未单独截图（聊天栏已被后续指令覆盖，日志留证）；`r225-dot-fast.png` 为高频 DoT 十跳后收尾帧。
- **结论**：`fx` 粒子客户端可见性实证通过；音效半边以服务端 `playSound` 日志（行 283/284/286/288 `音效 …`）为机器可验上限，客户端可闻性留 Aki 试听。收尾 RCON `stop`（行 320）+ 客户端 WM_CLOSE + 25567/25577 无 LISTEN。


## R226（2026-12-29 01:2x）非 OP 只读命令面复核（零代码改动）

- **环境**：测试服 25567/25577（jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未换）+ 真机客户端 `D:/minecraft/client/rt-test`；驱动 `_tmp_r226c_e2e.py`。
- **首轮假象（留档，已推翻）**：01:23 那一跑以为「非 OP 下 `/redtale status`、`/redtale content list` 可执行」——**错**。`ops.json` 开局就带 `AkiTest` level 4（ops 跨重启持久化），「没跑 op」不等于非 OP；两张 `r226-readonly-*.png` 实为 OP 态输出。
- **真非 OP 三态（`deop AkiTest` → `ops.json` 回读只剩 `['akitest']`）**：
  - `/redtale status` → 原版红字 `Unknown or incomplete command, see below for error` + `redtale status<--[HERE]`（`docs/art/ui/r226-noop-status.png`）；
  - `/redtale content list` → 同红字 `redtale content list<--[HERE]`（`r226-noop-content-list.png`）；
  - `/redtale reload` → 同红字 `redtale reload<--[HERE]`（`r226-noop-reload.png`）。
- **结论**：`/redtale` 全树 OP-only 成立（根 `requires(hasPermission(2))`，`RedtaleCommand.java:49`），与 R216/R217 一致；首轮「权限粒度不一致」作废。
- **收尾**：`op AkiTest` 还原 → `ops.json` 回读 `['akitest','AkiTest']`（与开局一致）；RCON `stop` + 客户端 WM_CLOSE + 25567/25577 无 LISTEN + 无 java 残留。

## R230（2026-12-29 07:5x）`/redtale uitest` 演示面板补验（T-0187 挂账，规则 10 闭环；零代码改动）

- **环境**：测试服 25567/25577（jar md5 `d66dd1e887e6bbddeb618059a29a884b` 未换，三方 build/libs↔server-test/mods↔client/rt-test/mods 一致）+ 真机客户端 `D:/minecraft/client/rt-test`（1280x720 / guiScale 3 / `AkiTest`）；驱动 `_tmp_r230_e2e.py`；3 行箱子槽中心 = `(424+54*col, 189+54*row)`（与 R216 同）。
- **背景**：T-0187 于 R200 以 javac 替代证据验 VERIFIED，卡面明写「给下一轮 S7 真机 F2 截图验收铺路」，但 R216~R229 未落真机 F2 证据 ⇒ 本轮清挂账。
- **成功态 F2（`docs/art/ui/`）**：
  - `uitest-r230-open.png`：`/redtale uitest` 开 3 行箱子，标题 `赤物语 UI 测试`，槽 0 钻石剑 / 1 金苹果 / 2 绿宝石 / 3 屏障，槽 4~26 空。
  - `uitest-r230-hover.png`：悬停槽 0 → `测试按钮 A` tooltip。
  - `uitest-r230-click0.png`：点槽 0 → 聊天 `[uitest] 点击按钮 0`（面板不关）。
  - `uitest-r230-emptyslot4.png`：点空槽 4 → 聊天 `[uitest] 空槽 4`。
  - `uitest-r230-closed.png`：点槽 3 → `sp.closeContainer()` 关窗回世界。
- **失败态（规则 10 必覆盖）**：
  - `uitest-r230-noop.png`：`deop AkiTest` 后（`ops.json` 回读 `['akitest']`）聊天栏打 `/redtale uitest` → 原版红字 `Unknown or incomplete command, see below for error` + `redtale uitest<--[HERE]`；逐像素扫描（R>150 · G<100 · B<100 · R−G>80 · R−B>80，聊天栏 y≥480）**7533 px**，bbox `(9,549)-(812,602)`；五张成功态/关窗态红字均 **0 px**。
  - 控制台/RCON 非玩家源：`redtale uitest` → `[redtale] uitest 需要玩家上下文`（07:58:01，无开窗、无 NPE），与卡面 `sendFailure` 返 0 一致。
- **结论**：T-0187 的 `ChestMenuBase.open` 接线、四按钮 `DataComponents.CUSTOM_NAME`、点击/空槽/关窗回调、根级 OP-only 权限在真机全通；`UiTestCommand` 不发服务端 LOG（回执仅 `sendSystemMessage`），故 `latest.log` 无 `[uitest]` 行属预期，非缺陷。
- **收尾**：`op AkiTest` 还原 `ops.json` = `['akitest','AkiTest']`（与开局一致）；RCON `stop`（latest.log:274）+ 客户端 WM_CLOSE + 25567/25577 无 LISTEN + 无 java 残留。
