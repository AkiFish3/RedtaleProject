# GUI 方案 · 原版箱子界面（D30 修订，2026-12-21 03:40 Aki 拍板）

一句话：**用原版箱子界面做 GUI** —— 服务端 `ChestMenu` 子类配原版 `MenuType.GENERIC_9xN`，客户端零代码、零新前置、无 owo 依赖。以后不够用再考虑 owo 版。

## 1. 决策

- 底座：原版箱子 Screen（`ChestScreen`，1~6 行 × 9 槽）；服务端 `com.redtale.project.ui.ChestMenuBase extends ChestMenu`。
- 前置：无新前置，不装 owo，D11 白名单不动。
- 客户端：零客户端代码（原版按 `MenuType` 自动开 `ChestScreen`，槽位同步走 `broadcastChanges`）。
- 原 owo 方案搁置；箱子表达不了的控件（滑动条、复选框、自定义贴图、非 9 列布局）再议。
- 法力条 HUD 不走箱子，走原版 action bar / boss bar（另行决定）。

## 2. 已核的 1.21.1 API（javap，server-srg.jar）

- `public ChestMenu(MenuType<?>, int syncId, Inventory, Container, int rows)`
- `MenuType.GENERIC_9x1` 到 `GENERIC_9x6` 均为 public static
- 可 override：`clicked(int, int, ClickType, Player)`、`quickMoveStack(Player, int)`、`stillValid(Player)`
- 打开：`ServerPlayer#openMenu(MenuProvider)`；`net.minecraft.world.SimpleMenuProvider(MenuConstructor, Component)`

## 3. 底座 API（ChestMenuBase，T-0184）

```java
public final class ChestMenuBase extends ChestMenu {
    private ChestMenuBase(int syncId, Inventory playerInv, SimpleContainer container, int rows,
                          BiConsumer<ServerPlayer, Integer> onClick);
    public static void open(ServerPlayer player, Component title, int rows,
                            List<ItemStack> buttons, BiConsumer<ServerPlayer, Integer> onClick);
    @Override public void clicked(int slotId, int button, ClickType clickType, Player player);
    @Override public ItemStack quickMoveStack(Player player, int index);
    @Override public boolean stillValid(Player player);
}
```

## 4. 行为

1. `rows` 夹到 1~6；`MenuType` 按 rows 取 `GENERIC_9x1` 到 `GENERIC_9x6`。
2. `open()` 建 `SimpleContainer(rows * 9)` 写入 `buttons`（`i < rows * 9`），用 `SimpleMenuProvider` 打开。
3. 只读：`clicked` 不调 super；仅当 `ServerPlayer` 且 `0 <= slotId < rows * 9` 且 `ClickType.PICKUP` 且 `button == 0` 时回调 `onClick.accept(sp, slotId)`。
4. `stillValid` 返回 true（走远不关窗）；`quickMoveStack` 返回 `ItemStack.EMPTY`。

## 5. 菜单清单

| 顺序 | 界面 | 说明 | 状态 |
|---|---|---|---|
| 底座 | `ChestMenuBase` | 只读箱子菜单底座 | T-0184 VERIFIED（R195） |
| 0 | `/redtale uitest` 演示 | 3 行箱子 + 4 按钮（A/B/C/关闭），验证能开、能点、能截；控制台非玩家返 0 | T-0187 已派（R197），T-0185 预留编号作废 |
| 1 | 属性面板 | 6 行分页列 66 条自建属性当前值 | 待排 |
| 2 | 技能树 | 节点 = 槽位，点击加点 / 查看，状态行反馈 | 待排 |
| 3 | 物品 / 孔位面板 | 孔位、词条、套装概览 | 待排 |
| 4 | 法力条 HUD | 原版 action bar / boss bar，非箱子 | 待定 |

## 6. 验收

按 `docs/UI-CLIENT-TEST.md`：真机客户端 F2 截帧存 `docs/art/ui/`，必须含失败态（无权限、空槽点击、越界页码）。

## 7. 已知限制

- 固定 9 列 × 1~6 行，最多 54 格；不能自定义背景贴图，画不出滑动条与复选框。
- 交互全靠点击槽位；长文本靠 item lore / 悬浮 tooltip。
- `/redtale` 根节点当前 OP-only（Q-027 待拍板）；普通玩家入口（右键物品 / 低权限命令）定了再接。
