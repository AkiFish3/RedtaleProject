package com.redtale.project.core.command;

import com.redtale.project.items.ContentComponents;
import com.redtale.project.items.ItemBase;
import net.minecraft.commands.Commands;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.TreeSet;

/**
 * 物品与数据组件注册面只读观测（T-0180 / C138）：注册表自建条数、基底名单在线、组件在位。
 *
 * <p>只读物品注册表与数据组件注册表两面；不读配置、不写盘、不打日志。
 * 基底比对走名字空间过滤后的裸路径集合对 {@code ItemBase#id()}，条数与折行上限均取名单自身，
 * 避免写死常数造成第二份真相。
 */
public final class ItemRegistryCommand {

    private ItemRegistryCommand() {}

    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node() {
        return Commands.literal("itemreg").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(net.minecraft.commands.CommandSourceStack src) {
        DefaultedRegistry<Item> items = BuiltInRegistries.ITEM;
        Registry<DataComponentType<?>> comps = BuiltInRegistries.DATA_COMPONENT_TYPE;

        var ownPaths = new TreeSet<Object>();
        for (ResourceLocation id : items.keySet()) {
            if ("redtale_project".equals(id.getNamespace())) {
                ownPaths.add(id.getPath());
            }
        }
        int r = ownPaths.size();

        ItemBase[] bases = ItemBase.values();
        int b = bases.length;
        var issues = new ArrayList<Object>();
        var expected = new HashSet<Object>();
        for (ItemBase base : bases) {
            expected.add(base.id());
            if (!ownPaths.contains(base.id())) {
                issues.add("缺基底 " + base.id());
            }
        }
        for (Object path : ownPaths) {
            if (!expected.contains(path)) {
                issues.add("多出物品 " + path);
            }
        }

        int c = 0;
        for (ResourceLocation id : comps.keySet()) {
            if ("redtale_project".equals(id.getNamespace())) {
                c++;
            }
        }
        if (!comps.containsKey(ContentComponents.CONTENT.getKey().location())) {
            issues.add("缺数据组件");
        }

        var first = "[redtale] 物品注册面：注册表 " + r + " 条 · 基底名单 " + b + " 条 · 数据组件 " + c + " 条";
        src.sendSuccess(() -> Component.literal(first), false);

        if (!issues.isEmpty()) {
            int shown = Math.min(issues.size(), b);
            var line = "  问题：";
            for (int i = 0; i < shown; i++) {
                line += (i == 0 ? "" : ", ") + issues.get(i);
            }
            if (issues.size() > shown) {
                line += "…等 " + (issues.size() - shown) + " 条";
            }
            var text = line;
            src.sendSuccess(() -> Component.literal(text), false);
        }
        return r;
    }
}
