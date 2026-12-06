package com.redtale.project.core.command;

import com.redtale.project.core.RedtaleCore;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/** `/redtale datapack enchant` —— 生成产物 ↔ 附魔配置文件名集合只读对账（T-0166）。 */
public final class DatapackDriftCommand {
    private DatapackDriftCommand() {}

    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node() {
        return Commands.literal("datapack").then(Commands.literal("enchant").executes(ctx -> run(ctx.getSource())));
    }

    private static int run(CommandSourceStack src) {
        MinecraftServer srv = src.getServer();
        Path producedRoot = srv.getWorldPath(LevelResource.DATAPACK_DIR)
                .resolve("redtale_project").resolve("data").resolve("redtale_project").resolve("enchantment");
        Path configRoot = RedtaleCore.get().config().root().resolve("enchantments");
        if (!Files.isDirectory(producedRoot)) {
            src.sendSuccess(() -> Component.literal("[redtale] 附魔产物目录不存在（尚未生成）：" + producedRoot.toAbsolutePath()), false);
            return 0;
        }
        if (!Files.isDirectory(configRoot)) {
            src.sendSuccess(() -> Component.literal("[redtale] 附魔配置目录不存在：" + configRoot.toAbsolutePath()), false);
            return 0;
        }
        Scan scan;
        try {
            scan = scan(producedRoot, configRoot);
        } catch (IOException e) {
            src.sendSuccess(() -> Component.literal("[redtale] 附魔产物对账扫描失败：" + e.getMessage()), false);
            return 0;
        }
        src.sendSuccess(() -> Component.literal(text(scan.produced(), scan.configured(), scan.orphan(), scan.missing())), false);
        return scan.orphan().size() + scan.missing().size();
    }

    /** 文本格式化纯函数（调用方已排序、已去扩展名）。 */
    public static String text(int produced, int configured, java.util.List<String> orphan, java.util.List<String> missing) {
        StringBuilder sb = new StringBuilder("[redtale] 附魔产物对账：产物 ").append(produced)
                .append(" · 配置 ").append(configured)
                .append(" · 仅产物有 ").append(orphan.size())
                .append(" · 仅配置有 ").append(missing.size());
        appendList(sb, "  仅产物有：", orphan);
        appendList(sb, "  仅配置有：", missing);
        return sb.toString();
    }

    private static void appendList(StringBuilder sb, String label, List<String> names) {
        if (names.isEmpty()) return;
        sb.append('\n').append(label);
        int shown = Math.min(8, names.size());
        for (int i = 0; i < shown; i++) sb.append(i == 0 ? "" : ", ").append(names.get(i));
        if (names.size() > shown) sb.append("…等 ").append(names.size() - shown).append(" 份");
    }

    private record Scan(int produced, int configured, List<String> orphan, List<String> missing) {}

    private static Scan scan(Path producedRoot, Path configRoot) throws IOException {
        List<String> produced = names(producedRoot, ".json");
        List<String> configured = names(configRoot, ".json5");
        List<String> orphan = new ArrayList<>(produced);
        orphan.removeAll(configured);
        List<String> missing = new ArrayList<>(configured);
        missing.removeAll(produced);
        Collections.sort(orphan);
        Collections.sort(missing);
        return new Scan(produced.size(), configured.size(), orphan, missing);
    }

    private static List<String> names(Path root, String ext) throws IOException {
        List<String> out = new ArrayList<>();
        try (Stream<Path> stream = Files.list(root)) {
            for (Path p : (Iterable<Path>) stream::iterator) {
                if (!Files.isRegularFile(p)) continue;
                String name = p.getFileName().toString();
                if (!name.endsWith(ext)) continue;
                out.add(name.substring(0, name.length() - ext.length()));
            }
        }
        return out;
    }
}
