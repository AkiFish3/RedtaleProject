package com.redtale.project.core.command;

import com.redtale.project.core.attr.AttributeSpec;
import com.redtale.project.core.attr.AttributeSpecs;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** `/redtale attrreg` —— 属性注册表面只读核对（T-0177）。 */
public final class AttributeRegistryCommand {
    private AttributeRegistryCommand() {}

    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node() {
        return Commands.literal("attrreg").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(net.minecraft.commands.CommandSourceStack src) {
        Registry<Attribute> reg = BuiltInRegistries.ATTRIBUTE;
        TreeSet<ResourceLocation> custom = new TreeSet<>();
        for (ResourceLocation id : reg.keySet()) {
            if ("redtale_project".equals(id.getNamespace())) custom.add(id);
        }

        List<String> issues = new ArrayList<>();
        int unsynced = 0;
        for (ResourceLocation id : custom) {
            Attribute attr = reg.get(id);
            if (attr == null || attr.isClientSyncable()) continue;
            unsynced++;
            issues.add(id.getPath());
        }

        List<AttributeSpec> vanilla = AttributeSpecs.vanilla();
        int bad = 0;
        for (AttributeSpec spec : vanilla) {
            ResourceLocation id = ResourceLocation.tryParse(spec.id());
            if (id == null || !reg.containsKey(id)) {
                bad++;
                issues.add(spec.id());
            }
        }

        int total = vanilla.size();
        StringBuilder sb = new StringBuilder("[redtale] 属性注册面：自建 ")
                .append(custom.size()).append(" 条 · 未同步 ").append(unsynced)
                .append(" 条 · 原版引用 ").append(total - bad).append('/').append(total)
                .append(" 可解析");
        if (!issues.isEmpty()) {
            sb.append("\n  问题：");
            int shown = Math.min(8, issues.size());
            for (int i = 0; i < shown; i++) {
                if (i > 0) sb.append(", ");
                sb.append(issues.get(i));
            }
            if (issues.size() > shown) sb.append("…等 ").append(issues.size() - shown).append(" 条");
        }
        src.sendSuccess(() -> Component.literal(sb.toString()), false);
        return custom.size();
    }
}
