package com.redtale.project.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import com.redtale.project.core.RedtaleCore;
import com.redtale.project.items.ContentComponents;
import com.redtale.project.items.ContentData;
import com.redtale.project.items.ItemContent;
import com.redtale.project.items.SocketSpec;
import com.redtale.project.items.Socketer;
import com.redtale.project.ui.ChestMenuBase;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * /redtale socket —— 孔位面板（C142 GUI 线第 3 页，D30 修订）。
 *
 * <p>原版箱子 6 行 54 槽，一页展示**主手物品**的孔位清单：孔位槽 = 已镶嵌 / 空 · 可镶嵌，
 * 槽 53 固定「关闭」。只读展示 + 点单回执；不镶嵌、不改组件、不发物品、不结算。
 */
public final class SocketPanelCommand {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int ROWS = 6;
    private static final int SLOTS = ROWS * 9;
    private static final int CLOSE_SLOT = 53;

    private SocketPanelCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("socket").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("[redtale] socket 需要玩家上下文"));
            return 0;
        }
        ItemStack main = player.getMainHandItem();
        if (main.isEmpty()) {
            source.sendFailure(Component.literal("[redtale] 主手没有物品"));
            return 0;
        }
        ContentData data = main.get(ContentComponents.CONTENT.get());
        ItemContent content = data == null ? null : RedtaleCore.get().contentItems().get(data.contentId());
        SocketSpec.Layout layout = content == null ? null : content.sockets();
        if (data == null || content == null || layout == null || layout.count() <= 0) {
            source.sendFailure(Component.literal("[redtale] 主手物品没有孔位"));
            return 0;
        }
        // 孔序对齐只补不清：多出来的宝石继续生效，面板按整张孔序展示。
        List<String> sockets = Socketer.aligned(data.sockets(), layout.count());
        int n = Math.min(sockets.size(), CLOSE_SLOT);
        if (sockets.size() > CLOSE_SLOT) {
            LOG.info("[socket] {} 孔位超过 53，已截断（{}）", player.getName().getString(), sockets.size());
        }
        LOG.info("[socket] {} 打开孔位面板 · {} · {} 个孔位", player.getName().getString(), data.contentId(), n);
        openPanel(player, main.getHoverName().getString(), sockets, layout.types(), n);
        return 1;
    }

    private static String gemName(String gemId) {
        ItemContent gem = RedtaleCore.get().contentItems().get(gemId);
        String name = gem == null ? null : gem.name();
        return name == null || name.isBlank() ? gemId : name;
    }

    private static boolean filled(String gemId) {
        return gemId != null && !gemId.isBlank();
    }

    private static ItemStack socketStack(String type, int index, String gemId) {
        boolean has = filled(gemId);
        ItemStack stack = new ItemStack(has ? Items.EMERALD : Items.IRON_NUGGET);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("[" + type + "] 孔位 " + (index + 1)));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal(has ? "已镶嵌 · " + gemName(gemId) : "空 · 可镶嵌"))));
        return stack;
    }

    private static void openPanel(ServerPlayer player, String itemName, List<String> sockets,
                                  List<String> types, int n) {
        List<ItemStack> buttons = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            buttons.add(new ItemStack(Items.AIR));
        }
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String rawType = i < types.size() ? types.get(i) : null;
            String type = rawType == null || rawType.isBlank() ? "any" : rawType;
            String gem = sockets.get(i);
            buttons.set(i, socketStack(type, i, gem));
            lines.add("孔位 " + (i + 1) + " · " + type + " · "
                    + (filled(gem) ? "已镶嵌 · " + gemName(gem) : "空 · 可镶嵌"));
        }
        ItemStack close = new ItemStack(Items.BARRIER);
        close.set(DataComponents.CUSTOM_NAME, Component.literal("关闭"));
        buttons.set(CLOSE_SLOT, close);
        ChestMenuBase.open(player, Component.literal("赤物语 · 孔位 · " + itemName), ROWS, buttons, (sp, slot) -> {
            if (slot == CLOSE_SLOT) {
                sp.closeContainer();
                return;
            }
            if (slot < 0 || slot >= n) return;
            sp.sendSystemMessage(Component.literal("[socket] " + lines.get(slot)));
        });
    }
}
