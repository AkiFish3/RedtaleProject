package com.redtale.project.ui;

import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * 原版箱子界面的服务端只读底座：点击只回调，不移动物品。
 */
public final class ChestMenuBase extends ChestMenu {
    private static final MenuType<?>[] TYPES = {
            MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3,
            MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6
    };

    private final int menuSlots;
    private final BiConsumer<ServerPlayer, Integer> onClick;

    private ChestMenuBase(int syncId, Inventory playerInv, SimpleContainer container, int rows,
                          BiConsumer<ServerPlayer, Integer> onClick) {
        super(TYPES[clamp(rows) - 1], syncId, playerInv, container, clamp(rows));
        this.menuSlots = clamp(rows) * 9;
        this.onClick = onClick;
    }

    private static int clamp(int rows) {
        return Math.min(6, Math.max(1, rows));
    }

    public static void open(ServerPlayer player, Component title, int rows,
                            List<ItemStack> buttons, BiConsumer<ServerPlayer, Integer> onClick) {
        int r = clamp(rows);
        SimpleContainer container = new SimpleContainer(r * 9);
        for (int i = 0; i < buttons.size() && i < r * 9; i++) {
            container.setItem(i, buttons.get(i));
        }
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (syncId, inv, p) -> new ChestMenuBase(syncId, inv, container, r, onClick), title));
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (player instanceof ServerPlayer sp && slotId >= 0 && slotId < menuSlots
                && clickType == ClickType.PICKUP && button == 0 && onClick != null) {
            onClick.accept(sp, slotId);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
