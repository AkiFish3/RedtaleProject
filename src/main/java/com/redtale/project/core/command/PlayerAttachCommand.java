package com.redtale.project.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.redtale.project.core.attr.RedtaleAttributes;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * 玩家属性挂载面只读观测：核对玩家默认属性表上是否真的挂着全部自建属性。
 *
 * <p>只查玩家一种类型；条数取自权威名单，不写死。不读配置、不读磁盘、不写盘、不打日志。
 */
public final class PlayerAttachCommand {

    private PlayerAttachCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("playerattach").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack src) {
        List<String> customIds = RedtaleAttributes.customIds();
        int per = customIds.size();
        EntityType<Player> type = EntityType.PLAYER;
        List<String> issues = new ArrayList<>();
        int attached = 0;

        if (!DefaultAttributes.hasSupplier(type)) {
            issues.add("无默认属性 玩家");
        } else {
            AttributeSupplier sup = DefaultAttributes.getSupplier(type);
            int missing = 0;
            for (String path : customIds) {
                Holder<Attribute> h = RedtaleAttributes.custom(path);
                if (h == null || !sup.hasAttribute(h)) {
                    missing++;
                } else {
                    attached++;
                }
            }
            if (missing > 0) {
                issues.add("缺属性 " + missing + " 条");
            }
        }

        StringBuilder first = new StringBuilder("[redtale] 玩家属性挂载面：自建属性 ")
                .append(per).append(" 条 · 已挂 ").append(attached).append("/").append(per).append(" 处");
        src.sendSuccess(() -> Component.literal(first.toString()), false);

        if (!issues.isEmpty()) {
            StringBuilder second = new StringBuilder("  问题：");
            for (int i = 0; i < issues.size(); i++) {
                if (i > 0) {
                    second.append(", ");
                }
                second.append(issues.get(i));
            }
            src.sendSuccess(() -> Component.literal(second.toString()), false);
        }
        return attached;
    }
}
