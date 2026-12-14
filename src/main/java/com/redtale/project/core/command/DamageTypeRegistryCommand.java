package com.redtale.project.core.command;

import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

import java.util.Set;
import java.util.TreeSet;

/** `/redtale damagereg` —— 伤害类型注册表面（启动期 datapack registry）只读清单（T-0179）。 */
public final class DamageTypeRegistryCommand {
    private DamageTypeRegistryCommand() {}

    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node() {
        return Commands.literal("damagereg").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(net.minecraft.commands.CommandSourceStack src) {
        MinecraftServer srv = src.getServer();
        if (srv == null) {
            src.sendFailure(Component.literal("[redtale] 当前没有服务端实例"));
            return 0;
        }
        Set<ResourceLocation> keys;
        try {
            keys = srv.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).keySet();
        } catch (RuntimeException e) {
            src.sendSuccess(() -> Component.literal("[redtale] 伤害类型注册表读不到"), false);
            return 0;
        }
        TreeSet<String> paths = new TreeSet<>();
        for (ResourceLocation loc : keys) {
            if ("redtale_project".equals(loc.getNamespace())) paths.add(loc.getPath());
        }
        int n = paths.size();
        StringBuilder sb = new StringBuilder("[redtale] 伤害类型注册面：redtale_project 命名空间 ")
                .append(n).append(" 条");
        if (n > 0) {
            sb.append("\n  ");
            int shown = Math.min(8, n);
            int i = 0;
            for (String path : paths) {
                if (i >= shown) break;
                sb.append(i == 0 ? "" : ", ").append(path);
                i++;
            }
            if (n > shown) sb.append("…等 ").append(n - shown).append(" 条");
        }
        src.sendSuccess(() -> Component.literal(sb.toString()), false);
        return n;
    }
}
