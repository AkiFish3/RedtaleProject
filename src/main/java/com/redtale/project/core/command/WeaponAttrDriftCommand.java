package com.redtale.project.core.command;

import com.redtale.project.core.RedtaleCore;
import com.redtale.project.items.ItemContent;
import com.redtale.project.items.WeaponAttributesGenerator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * `/redtale weaponattr` —— 武器动作产物 ↔ 内容侧内部引用集合只读对账（T-0167，C122）。
 *
 * <p>产物只扫本层 `.json`。子目录型 path（`redtale_project:foo/bar` → `.../foo/bar.json`）本卡不覆盖。
 * 外部命名空间（`bettercombat:*` 等）不计入内部引用：生成器对无定义的外部引用直接跳过，没有产物是正常态。
 */
public final class WeaponAttrDriftCommand {
    private WeaponAttrDriftCommand() {}

    /** `/redtale weaponattr` 节点（根级字面量，不挂到 datapack 下）。 */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node() {
        return Commands.literal("weaponattr").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack src) {
        MinecraftServer srv = src.getServer();
        Path producedRoot = srv.getWorldPath(LevelResource.DATAPACK_DIR)
                .resolve("redtale_project").resolve("data").resolve("redtale_project").resolve("weapon_attributes");
        if (!Files.isDirectory(producedRoot)) {
            src.sendSuccess(() -> Component.literal("[redtale] 武器动作产物目录不存在（尚未生成）：" + producedRoot.toAbsolutePath()), false);
            return 0;
        }
        Scan scan;
        try {
            scan = scan(producedRoot, RedtaleCore.get().contentItems().all());
        } catch (IOException e) {
            src.sendSuccess(() -> Component.literal("[redtale] 武器动作产物对账扫描失败：" + e.getMessage()), false);
            return 0;
        }
        src.sendSuccess(() -> Component.literal(text(scan.produced(), scan.refs(), scan.orphan(), scan.missing())), false);
        return scan.orphan().size() + scan.missing().size();
    }

    /** 文本格式化纯函数（produced/refs=个数；orphan/missing 调用方已排序）。 */
    public static String text(int produced, int refs, java.util.List<String> orphan, java.util.List<String> missing) {
        StringBuilder sb = new StringBuilder("[redtale] 武器动作产物对账：产物 ").append(produced)
                .append(" · 引用 ").append(refs)
                .append(" · 仅产物有 ").append(orphan.size())
                .append(" · 仅引用有 ").append(missing.size());
        appendList(sb, "  仅产物有：", orphan);
        appendList(sb, "  仅引用有：", missing);
        return sb.toString();
    }

    private static void appendList(StringBuilder sb, String label, List<String> names) {
        if (names.isEmpty()) return;
        sb.append('\n').append(label);
        int shown = Math.min(8, names.size());
        for (int i = 0; i < shown; i++) sb.append(i == 0 ? "" : ", ").append(names.get(i));
        if (names.size() > shown) sb.append("…等 ").append(names.size() - shown).append(" 份");
    }

    private record Scan(int produced, int refs, List<String> orphan, List<String> missing) {}

    private static Scan scan(Path producedRoot, Collection<ItemContent> contents) throws IOException {
        List<String> produced = names(producedRoot);
        TreeSet<String> refs = new TreeSet<>();
        for (ItemContent c : contents) {
            String ref = WeaponAttributesGenerator.normalizeRef(c.weaponAttributes());
            if (ref.isEmpty()) continue;
            int i = ref.indexOf(':');
            String ns = i < 0 ? WeaponAttributesGenerator.NAMESPACE : ref.substring(0, i);
            if (!ns.equals(WeaponAttributesGenerator.NAMESPACE)) continue;
            String path = i < 0 ? ref : ref.substring(i + 1);
            if (path.isEmpty()) continue;
            refs.add(path);
        }
        List<String> orphan = new ArrayList<>(produced);
        orphan.removeAll(refs);
        List<String> missing = new ArrayList<>(refs);
        missing.removeAll(produced);
        Collections.sort(orphan);
        Collections.sort(missing);
        return new Scan(produced.size(), refs.size(), orphan, missing);
    }

    private static List<String> names(Path root) throws IOException {
        List<String> out = new ArrayList<>();
        try (Stream<Path> stream = Files.list(root)) {
            for (Path p : (Iterable<Path>) stream::iterator) {
                if (!Files.isRegularFile(p)) continue;
                String name = p.getFileName().toString();
                if (!name.endsWith(".json")) continue;
                out.add(name.substring(0, name.length() - ".json".length()));
            }
        }
        return out;
    }
}
