package com.redtale.project.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.redtale.project.mobs.RedtaleEntities;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 实体注册面只读观测（T-0178 / C136）：注册表条数、原型名单在线、默认属性 supplier。
 *
 * <p>只读实体类型注册表与 {@code DefaultAttributes} 两面；
 * 不读配置、不写盘、不打日志。原型条数与问题折行上限同取原型名单这一份权威，
 * 避免写死条数造成第二份真相。
 */
public final class EntityRegCommand {

    private EntityRegCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("entityreg").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack src) {
        DefaultedRegistry<EntityType<?>> reg = BuiltInRegistries.ENTITY_TYPE;

        TreeSet<ResourceLocation> own = new TreeSet<>();
        for (ResourceLocation id : reg.keySet()) {
            if ("redtale_project".equals(id.getNamespace())) {
                own.add(id);
            }
        }

        var prototypes = RedtaleEntities.ALL.values();
        int listSize = prototypes.size();
        List<String> issues = new ArrayList<>();
        Set<ResourceLocation> expected = new HashSet<>();
        int withSupplier = 0;
        for (DeferredHolder<EntityType<?>, ? extends EntityType<?>> holder : prototypes) {
            ResourceLocation id = holder.getKey().location();
            expected.add(id);
            if (!reg.containsKey(id)) {
                issues.add("未注册 " + id.getPath());
            } else if (DefaultAttributes.hasSupplier(reg.get(id))) {
                withSupplier++;
            } else {
                issues.add("无默认属性 " + id.getPath());
            }
        }
        for (ResourceLocation id : own) {
            if (!expected.contains(id)) {
                issues.add("多出 " + id);
            }
        }

        int registered = own.size();
        int shown = Math.min(issues.size(), listSize);
        StringBuilder first = new StringBuilder("[redtale] 实体注册面：注册表 ")
                .append(registered).append(" 条 · 原型名单 ").append(listSize)
                .append(" 条 · 有默认属性 ").append(withSupplier).append(" 条");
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
        return registered;
    }
}
