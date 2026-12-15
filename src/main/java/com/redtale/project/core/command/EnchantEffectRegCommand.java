package com.redtale.project.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.MapCodec;
import com.redtale.project.enchants.ScriptedEnchantmentEffect;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * `/redtale fxreg` —— 附魔实体效果类型注册表面只读观测（R187 派单）。
 *
 * <p>只读 BuiltInRegistries 里本模组关心的一张注册表：收本命名空间的裸 path，核对脚本类型 id 是否在位，
 * 并报告多出的效果类型。不读配置、不读磁盘、不写盘、不打日志；条数与期望 id 只从注册表与公开常量取，
 * 不写死，避免第二份真相。
 */
public final class EnchantEffectRegCommand {

    private EnchantEffectRegCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("fxreg").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack src) {
        Registry<MapCodec<? extends EnchantmentEntityEffect>> reg =
                BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE;
        ResourceLocation effectId = ScriptedEnchantmentEffect.ID;
        String expectedPath = effectId.getPath();

        TreeSet<String> ownPaths = new TreeSet<>();
        for (ResourceLocation loc : reg.keySet()) {
            if ("redtale_project".equals(loc.getNamespace())) {
                ownPaths.add(loc.getPath());
            }
        }
        int r = ownPaths.size();

        List<String> issues = new ArrayList<>();
        boolean present = reg.containsKey(effectId);
        if (!present) {
            issues.add("缺脚本类型 " + expectedPath);
        }
        for (String path : ownPaths) {
            if (!expectedPath.equals(path)) {
                issues.add("多出效果类型 " + path);
            }
        }

        String first = "[redtale] 附魔效果注册面：redtale_project 命名空间 "
                + r + " 条 · 脚本类型" + (present ? "在位" : "缺失");
        src.sendSuccess(() -> Component.literal(first), false);

        if (!issues.isEmpty()) {
            src.sendSuccess(() -> Component.literal("  问题：" + String.join(", ", issues)), false);
        }
        return r;
    }
}
