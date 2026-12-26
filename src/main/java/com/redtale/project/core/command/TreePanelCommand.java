package com.redtale.project.core.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import com.redtale.project.core.RedtaleCore;
import com.redtale.project.core.progression.SkillTreeSpec;
import com.redtale.project.core.progression.TreePoints;
import com.redtale.project.core.progression.TreeService;
import com.redtale.project.ui.ChestMenuBase;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * /redtale treepanel <tree> —— 技能树面板（C142 GUI 线第 2 页，D30 修订）。
 *
 * <p>原版箱子 6 行 54 槽，一棵树一页：节点 = 槽位（pos [col,row]），槽 53 固定「关闭」。
 * 槽位名 = 节点中文名、lore = 状态行；点击已点节点只查看，未点节点走 {@link TreeService#take}。
 * 只读展示 + 点单；不改属性、不发物品、不落额外持久化。
 */
public final class TreePanelCommand {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int ROWS = 6;
    private static final int SLOTS = ROWS * 9;
    private static final int CLOSE_SLOT = 53;

    private TreePanelCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("treepanel")
                .then(Commands.argument("tree", StringArgumentType.string())
                        .executes(ctx -> run(ctx.getSource(), StringArgumentType.getString(ctx, "tree"))));
    }

    private static Item iconOf(SkillTreeSpec.Definition def) {
        String raw = def.icon();
        if (raw != null) {
            ResourceLocation rl = ResourceLocation.tryParse(raw);
            if (rl != null) {
                Item it = BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
                if (it != null) return it;
            }
        }
        return Items.STONE;
    }

    private static String statusLine(SkillTreeSpec.Definition def, List<String> selected, String nodeId,
                                     int level, TreePoints.Status st, int cost) {
        if (selected.contains(nodeId)) return "已点亮 · cost " + cost;
        if (st == TreePoints.Status.OK) return "可点亮 · cost " + cost;
        if (st == TreePoints.Status.MISSING_PREREQ) {
            return "不可点亮 · 缺前置 " + String.join(",", TreePoints.missingPrereqs(def, selected, nodeId));
        }
        if (st == TreePoints.Status.NO_POINTS) return "不可点亮 · 点数不足";
        return "不可点亮 · " + st.name().toLowerCase();
    }

    private static int run(CommandSourceStack source, String rawTree) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("[redtale] treepanel 需要玩家上下文"));
            return 0;
        }
        SkillTreeSpec.Definition def = TreeService.resolve(rawTree);
        if (def == null) {
            source.sendFailure(Component.literal("[redtale] 没有技能树 " + rawTree.trim()
                    + "（现有 " + RedtaleCore.get().skillTrees().sortedIds() + "）"));
            return 0;
        }
        LOG.info("[treepanel] {} 打开技能树 · {} · {} 个节点", player.getName().getString(),
                def.id(), def.nodes().size());
        openPanel(player, def, true);
        return 1;
    }

    private static void openPanel(ServerPlayer player, SkillTreeSpec.Definition def, boolean logOpen) {
        List<String> selected = TreeService.selected(player, def);
        int level = TreeService.levelOf(player);
        Item icon = iconOf(def);
        List<ItemStack> buttons = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) buttons.add(new ItemStack(Items.AIR));
        Map<Integer, SkillTreeSpec.Node> slotToNode = new LinkedHashMap<>();
        for (SkillTreeSpec.Node node : def.nodes().values()) {
            int[] pos = node.pos();
            int col = pos == null || pos.length < 2 ? -1 : pos[0];
            int row = pos == null || pos.length < 2 ? -1 : pos[1];
            if (col < 0 || col > 8 || row < 0 || row > ROWS - 1) {
                LOG.info("[treepanel] 节点 {} 的 pos 越界（{}），已跳过", node.id(), pos == null ? "null" : col + "," + row);
                continue;
            }
            int slot = row * 9 + col;
            if (slot == CLOSE_SLOT) {
                LOG.info("[treepanel] 节点 {} 的 pos 落在关闭槽（53），已跳过", node.id());
                continue;
            }
            TreePoints.Status st = TreePoints.canTake(def, selected, node.id(), level);
            ItemStack stack = new ItemStack(icon);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(node.name()));
            stack.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.literal(statusLine(def, selected, node.id(), level, st, node.cost())))));
            buttons.set(slot, stack);
            slotToNode.put(slot, node);
        }
        ItemStack close = new ItemStack(Items.BARRIER);
        close.set(DataComponents.CUSTOM_NAME, Component.literal("关闭"));
        buttons.set(CLOSE_SLOT, close);
        ChestMenuBase.open(player, Component.literal("赤物语 · 技能树 · " + def.name()), ROWS, buttons, (sp, slot) -> {
            if (slot == CLOSE_SLOT) {
                sp.closeContainer();
                return;
            }
            SkillTreeSpec.Node node = slotToNode.get(slot);
            if (node == null) return;
            if (TreeService.selected(sp, def).contains(node.id())) {
                sp.sendSystemMessage(Component.literal("[tree] " + node.name() + " · 已点亮 · cost "
                        + node.cost() + "（点已点节点只查看，不重复扣点）"));
            } else {
                TreeService.Result r = TreeService.take(sp, def.id(), node.id());
                if (r.ok()) {
                    int available = TreePoints.state(def, TreeService.selected(sp, def),
                            TreeService.levelOf(sp)).available();
                    LOG.info("[treepanel] {} 点亮 {} / {}（剩余 {} 点）", sp.getName().getString(),
                            def.id(), node.id(), available);
                    sp.sendSystemMessage(Component.literal("[tree] " + node.name() + " 点亮成功 · 剩余 "
                            + available + " 点"));
                } else {
                    sp.sendSystemMessage(Component.literal("[tree] " + node.name() + " 未点亮 · "
                            + r.status().name().toLowerCase() + " · " + r.detailText()));
                }
            }
            openPanel(sp, def, false);
        });
    }
}
