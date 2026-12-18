package com.redtale.project.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.redtale.project.core.attr.RedtaleAttributes;
import com.redtale.project.mobs.RedtaleEntities;
import com.redtale.project.mobs.RedtaleMob;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.List;

/**
 * 属性挂载面只读观测：逐原型 × 逐条自建属性核对默认属性表上是否真的挂着。
 *
 * <p>注册表里有条目不等于实体身上有实例；本命令只读最终 supplier 视图，不读配置、不读磁盘、
 * 不写盘、不打日志。条数与原型数全部取自两份权威名单，不写死。
 */
public final class AttributeAttachCommand {

    private AttributeAttachCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("attrattach").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack src) {
        List<String> customIds = RedtaleAttributes.customIds();
        var prototypes = RedtaleEntities.ALL.values();
        int types = prototypes.size();
        int per = customIds.size();
        List<String> issues = new ArrayList<>();
        int attached = 0;

        for (DeferredHolder<EntityType<?>, EntityType<RedtaleMob>> holder : prototypes) {
            EntityType<RedtaleMob> type = holder.get();
            ResourceLocation id = holder.getKey().location();
            if (!DefaultAttributes.hasSupplier(type)) {
                issues.add("无默认属性 " + id.getPath());
                continue;
            }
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
                issues.add("缺属性 " + id.getPath() + "（" + missing + "）");
            }
        }

        int total = types * per;
        int shown = Math.min(issues.size(), types);
        StringBuilder first = new StringBuilder("[redtale] 属性挂载面：原型 ")
                .append(types).append(" 条 · 自建属性 ").append(per)
                .append(" 条 · 已挂 ").append(attached).append("/").append(total).append(" 处");
        src.sendSuccess(() -> Component.literal(first.toString()), false);

        if (!issues.isEmpty()) {
            StringBuilder second = new StringBuilder("  问题：");
            for (int i = 0; i < shown; i++) {
                if (i > 0) {
                    second.append(", ");
                }
                second.append(issues.get(i));
            }
            if (issues.size() > shown) {
                second.append("…等 ").append(issues.size() - shown).append(" 条");
            }
            src.sendSuccess(() -> Component.literal(second.toString()), false);
        }
        return attached;
    }
}
