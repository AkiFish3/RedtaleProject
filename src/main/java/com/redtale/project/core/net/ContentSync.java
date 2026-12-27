package com.redtale.project.core.net;

import com.redtale.project.core.RedtaleCore;
import com.redtale.project.items.ItemContent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 内容视图（孔位 / 套装 / 宝石）的服务端 → 客户端同步（C143 / T-0205）。
 *
 * <p>与 {@link TooltipSync} 同因：tooltip 在客户端渲染，而客户端没有服务端
 * {@code config/redtale_project/} ⇒ {@code RedtaleCore.get().contentItems()} 恒空，
 * 「孔位 / 套装 / 宝石」三行 gate 在 {@code content != null} 上，真机一行不出（R219）。
 *
 * <p>口径：只推**显示用**的定义面（孔类型布局、套装名与件数、宝石类型/阶/互斥组），
 * 不推数值、不推结算规则（D20 不受影响）。登录一次 + reload 末尾一次。
 */
public final class ContentSync {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("redtale_project", "content_view");

    /** 客户端最近一次收到的视图表；null = 还没收到（服务端命令面走本地配置回落）。 */
    private static volatile Map<String, Row> client;

    private ContentSync() {
    }

    /** 一条内容的显示面。{@code setId} 为空 = 不属于任何套装；{@code setBonusCounts} = 套装各档件数。 */
    public record Row(String contentId, String setId, List<String> socketTypes, String setName, int setPieces,
                      List<Integer> setBonusCounts, String gemType, int gemTier, String gemGroup) {
        public Row {
            socketTypes = List.copyOf(socketTypes);
            setBonusCounts = List.copyOf(setBonusCounts);
        }
    }

    /** 取一条内容的显示面：已收到同步表 → 查表；否则（服务端/单机）现查本地配置。 */
    public static Row view(String contentId) {
        if (contentId == null) {
            return null;
        }
        Map<String, Row> c = client;
        if (c != null) {
            return c.get(contentId);
        }
        RedtaleCore core = RedtaleCore.get();
        ItemContent content = core.contentItems().get(contentId);
        return content == null ? null : rowOf(core, content);
    }

    private static Row rowOf(RedtaleCore core, ItemContent c) {
        String setId = c.setId() == null ? "" : c.setId();
        var set = setId.isEmpty() ? null : core.sets().get(setId);
        var gem = c.gem();
        return new Row(c.id(), setId, c.sockets().types(),
                set == null ? "" : set.name(), set == null ? 0 : set.pieces().size(),
                set == null ? List.of() : set.bonuses().stream().map(com.redtale.project.items.SetSpec.Bonus::count)
                        .distinct().sorted().toList(),
                gem == null ? "" : gem.type(), gem == null ? 0 : gem.tier(),
                gem == null || gem.exclusiveGroup() == null ? "" : gem.exclusiveGroup());
    }

    /** 现算整张视图表（每次推送时重建，不缓存旧快照）。 */
    public static List<Row> buildRows() {
        RedtaleCore core = RedtaleCore.get();
        List<Row> out = new ArrayList<>();
        for (ItemContent c : core.contentItems().all()) {
            out.add(rowOf(core, c));
        }
        return out;
    }

    private static Map<String, Row> index(List<Row> rows) {
        Map<String, Row> m = new HashMap<>(rows.size() * 2);
        for (Row r : rows) {
            m.put(r.contentId(), r);
        }
        return m;
    }

    public record Payload(List<Row> rows) implements CustomPacketPayload {

        public static final Type<Payload> TYPE = new Type<>(ID);

        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.rows().size());
                    for (Row r : p.rows()) {
                        buf.writeUtf(r.contentId());
                        buf.writeUtf(r.setId());
                        buf.writeVarInt(r.socketTypes().size());
                        for (String s : r.socketTypes()) {
                            buf.writeUtf(s);
                        }
                        buf.writeUtf(r.setName());
                        buf.writeVarInt(r.setPieces());
                        buf.writeVarInt(r.setBonusCounts().size());
                        for (int c : r.setBonusCounts()) {
                            buf.writeVarInt(c);
                        }
                        buf.writeUtf(r.gemType());
                        buf.writeVarInt(r.gemTier());
                        buf.writeUtf(r.gemGroup());
                    }
                },
                buf -> {
                    int n = buf.readVarInt();
                    List<Row> rows = new ArrayList<>(Math.max(0, Math.min(n, 4096)));
                    for (int i = 0; i < n; i++) {
                        String id = buf.readUtf();
                        String setId = buf.readUtf();
                        int sc = buf.readVarInt();
                        List<String> types = new ArrayList<>(Math.max(0, Math.min(sc, 64)));
                        for (int k = 0; k < sc; k++) {
                            types.add(buf.readUtf());
                        }
                        String setName = buf.readUtf();
                        int setPieces = buf.readVarInt();
                        int bc = buf.readVarInt();
                        List<Integer> bonusCounts = new ArrayList<>(Math.max(0, Math.min(bc, 32)));
                        for (int k = 0; k < bc; k++) {
                            bonusCounts.add(buf.readVarInt());
                        }
                        String gemType = buf.readUtf();
                        int gemTier = buf.readVarInt();
                        String gemGroup = buf.readUtf();
                        rows.add(new Row(id, setId, types, setName, setPieces, bonusCounts, gemType, gemTier,
                                gemGroup));
                    }
                    return new Payload(rows);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** mod bus：注册单向（服务端 → 客户端）通道。 */
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Payload.TYPE, Payload.CODEC,
                (payload, context) -> context.enqueueWork(() -> client = index(payload.rows())));
    }

    /** 登录时推一次。 */
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, new Payload(buildRows()));
        }
    }

    /** reload 之后推给所有在线玩家（与 TooltipSync.broadcast 同点调用）。 */
    public static void broadcast(MinecraftServer server) {
        if (server == null) {
            return;
        }
        Payload payload = new Payload(buildRows());
        client = index(payload.rows());
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(sp, payload);
        }
    }
}
