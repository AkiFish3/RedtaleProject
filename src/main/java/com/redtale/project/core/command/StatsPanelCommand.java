package com.redtale.project.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.redtale.project.core.attr.AttributeBreakdown;
import com.redtale.project.core.attr.AttributeGroup;
import com.redtale.project.core.attr.AttributeSpec;
import com.redtale.project.core.attr.AttributeSpecs;
import com.redtale.project.core.attr.RedtaleAttributes;
import com.redtale.project.ui.ChestMenuBase;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * /redtale stats [melee|defense|spell|gather|general] —— 属性面板（C142 GUI 线，D30 修订）。
 *
 * <p>按 {@link AttributeGroup} 分页：每槽一条属性（{@link AttributeSpecs#ALL} 原序，
 * 预留项不上面板），槽位名即中文名、lore 即当前值；槽 26 固定「关闭」。
 * 只读展示：不结算、不改属性、不发物品。控制台/RCON 无玩家上下文返 0。
 */
public final class StatsPanelCommand {

    private static final Logger LOG = LogUtils.getLogger();

    private StatsPanelCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("stats")
                .executes(ctx -> run(ctx.getSource(), AttributeGroup.MELEE))
                .then(Commands.literal("melee").executes(ctx -> run(ctx.getSource(), AttributeGroup.MELEE)))
                .then(Commands.literal("defense").executes(ctx -> run(ctx.getSource(), AttributeGroup.DEFENSE)))
                .then(Commands.literal("spell").executes(ctx -> run(ctx.getSource(), AttributeGroup.SPELL)))
                .then(Commands.literal("gather").executes(ctx -> run(ctx.getSource(), AttributeGroup.GATHER)))
                .then(Commands.literal("general").executes(ctx -> run(ctx.getSource(), AttributeGroup.GENERAL)));
    }

    private static Item iconOf(AttributeGroup group) {
        return switch (group) {
            case MELEE -> Items.IRON_SWORD;
            case DEFENSE -> Items.IRON_CHESTPLATE;
            case SPELL -> Items.AMETHYST_SHARD;
            case GATHER -> Items.IRON_PICKAXE;
            case GENERAL -> Items.EXPERIENCE_BOTTLE;
            default -> Items.BARRIER;
        };
    }

    private static int run(CommandSourceStack source, AttributeGroup group) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("[redtale] stats 需要玩家上下文"));
            return 0;
        }
        List<AttributeSpec> specs = new ArrayList<>();
        List<AttributeBreakdown> bds = new ArrayList<>();
        List<String> lores = new ArrayList<>();
        for (AttributeSpec spec : AttributeSpecs.ALL) {
            if (spec.group() == group && !spec.reserved()) {
                specs.add(spec);
                Holder<Attribute> holder = RedtaleAttributes.holder(spec);
                AttributeBreakdown b = holder == null ? null : AttributeBreakdown.of(player, holder, spec);
                bds.add(b);
                lores.add(holder == null ? "未注册"
                        : b == null ? "该实体无此属性"
                        : "当前 " + AttributeBreakdown.num(b.value()) + "（" + b.entries().size() + " 层）");
            }
        }
        int n = specs.size();
        List<ItemStack> buttons = new ArrayList<>();
        Item icon = iconOf(group);
        for (int i = 0; i < n; i++) {
            ItemStack stack = new ItemStack(icon);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(specs.get(i).zh()));
            stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(lores.get(i)))));
            buttons.add(stack);
        }
        ItemStack close = new ItemStack(Items.BARRIER);
        close.set(DataComponents.CUSTOM_NAME, Component.literal("关闭"));
        while (buttons.size() < 26) {
            buttons.add(new ItemStack(Items.AIR));
        }
        buttons.add(close);
        ChestMenuBase.open(player, Component.literal("赤物语 · 属性 · " + group.zh()), 3, buttons, (sp, slot) -> {
            if (slot >= 0 && slot < n) {
                AttributeSpec spec = specs.get(slot);
                AttributeBreakdown b = bds.get(slot);
                sp.sendSystemMessage(Component.literal("[stats] " + spec.zh() + " = "
                        + (b == null ? lores.get(slot) : AttributeBreakdown.num(b.value()))));
            } else if (slot == 26) {
                sp.closeContainer();
            }
        });
        LOG.info("[stats] {} 打开属性面板 · {} · {} 条", player.getName().getString(), group.name(), n);
        return 1;
    }
}
