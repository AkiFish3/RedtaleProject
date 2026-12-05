package com.redtale.project.core.command;

import com.redtale.project.core.RedtaleCore;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;

/** `/redtale config drift` —— jar 默认 ↔ live 配置内容漂移只读观测面（T-0165 / C90）。 */
public final class ConfigDriftCommand {
    private static final String DEFAULTS = "/redtale/defaults/";

    private ConfigDriftCommand() {}

    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node() {
        return Commands.literal("config").then(Commands.literal("drift").executes(ctx -> run(ctx.getSource())));
    }

    private static int run(CommandSourceStack src) {
        Path root = RedtaleCore.get().config().root();
        if (!Files.isDirectory(root)) {
            src.sendSuccess(() -> Component.literal("[redtale] 配置目录不存在：" + root.toAbsolutePath()), false);
            return 0;
        }
        Scan scan;
        try {
            scan = scan(root);
        } catch (IOException e) {
            src.sendSuccess(() -> Component.literal("[redtale] 配置漂移扫描失败：" + e.getMessage()), false);
            return 0;
        }
        src.sendSuccess(() -> Component.literal(text(scan.same(), scan.total(), scan.drifted(), scan.liveOnly())), false);
        return scan.drifted().size();
    }

    /** 文本格式化纯函数（路径已由调用方排序；最多列 8 个，超出折行）。 */
    public static String text(int same, int total, List<String> drifted, List<String> liveOnly) {
        StringBuilder sb = new StringBuilder("[redtale] 配置漂移：一致 ").append(same)
                .append(" · 内容不同 ").append(drifted.size())
                .append(" · 仅 live 有 ").append(liveOnly.size())
                .append("（live 共 ").append(total).append(" 份）");
        appendList(sb, "  内容不同：", drifted);
        appendList(sb, "  仅 live 有：", liveOnly);
        return sb.toString();
    }

    private static void appendList(StringBuilder sb, String label, List<String> paths) {
        if (paths.isEmpty()) return;
        sb.append('\n').append(label);
        int shown = Math.min(8, paths.size());
        for (int i = 0; i < shown; i++) sb.append(i == 0 ? "" : ", ").append(paths.get(i));
        if (paths.size() > shown) sb.append("…等 ").append(paths.size() - shown).append(" 份");
    }

    private record Scan(int same, int total, List<String> drifted, List<String> liveOnly) {}

    private static Scan scan(Path root) throws IOException {
        List<String> drifted = new ArrayList<>();
        List<String> liveOnly = new ArrayList<>();
        int same = 0;
        int total = 0;
        try (Stream<Path> walk = Files.walk(root)) {
            Iterator<Path> it = walk.iterator();
            while (it.hasNext()) {
                Path p = it.next();
                if (!Files.isRegularFile(p) || !p.getFileName().toString().endsWith(".json5")) continue;
                String rel = root.relativize(p).toString().replace('\\', '/');
                total++;
                try (InputStream in = ConfigDriftCommand.class.getResourceAsStream(DEFAULTS + rel)) {
                    if (in == null) {
                        liveOnly.add(rel);
                        continue;
                    }
                    byte[] live = normalize(Files.readAllBytes(p));
                    byte[] jar = normalize(in.readAllBytes());
                    if (Arrays.equals(live, jar)) same++;
                    else drifted.add(rel);
                }
            }
        }
        Collections.sort(drifted);
        Collections.sort(liveOnly);
        return new Scan(same, total, drifted, liveOnly);
    }

    /** 仅把 CRLF 折成 LF；mtime / 大小一律不读（R170-a / R170-b）。 */
    private static byte[] normalize(byte[] raw) {
        return new String(raw, StandardCharsets.UTF_8)
                .replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8);
    }
}
