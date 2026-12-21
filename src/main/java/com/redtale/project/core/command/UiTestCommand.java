package com.redtale.project.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.redtale.project.ui.ChestMenuBase;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * /redtale uitest —— 原版箱子界面演示命令（D30 修订，C142 续）。
 *
 * <p>开 3 行箱子（27 槽），槽 0~3 放 4 个按钮；点 0/1/2 回执、点 3 关窗、点空槽也回执。
 * 开窗只调已 VERIFIED 的箱子菜单底座一个入口；控制台/RCON 无玩家上下文返 0。
 */
public final class UiTestCommand {

    private UiTestCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("uitest").executes(ctx -> run(ctx.getSource()));
    }

    private static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static int run(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("[redtale] uitest 需要玩家上下文"));
            return 0;
        }
        List<ItemStack> buttons = new ArrayList<>();
        buttons.add(named(Items.DIAMOND_SWORD, "测试按钮 A"));
        buttons.add(named(Items.GOLDEN_APPLE, "测试按钮 B"));
        buttons.add(named(Items.EMERALD, "测试按钮 C"));
        buttons.add(named(Items.BARRIER, "关闭"));
        ChestMenuBase.open(player, Component.literal("赤物语 UI 测试"), 3, buttons, (sp, slot) -> {
            if (slot >= 0 && slot <= 2) {
                sp.sendSystemMessage(Component.literal("[uitest] 点击按钮 " + slot));
            } else if (slot == 3) {
                sp.closeContainer();
            } else {
                sp.sendSystemMessage(Component.literal("[uitest] 空槽 " + slot));
            }
        });
        return 1;
    }
}
