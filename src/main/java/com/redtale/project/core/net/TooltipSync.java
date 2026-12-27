package com.redtale.project.core.net;

import com.redtale.project.core.RedtaleCore;
import com.redtale.project.core.config.TooltipSpec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * tooltip 文案模板的服务端 → 客户端同步（C143 / Q-025）。
 *
 * <p>为什么必须有这条通道：tooltip 是**客户端**渲染的（{@code ItemTooltipHook} 在客户端事件里跑），
 * 而模板来自服务端 {@code config/redtale_project/tooltip.json5} —— 客户端没有这份配置
 * （玩家机器上不会有服务器 config/），所以不同步的话客户端永远用 {@link TooltipSpec#DEFAULT}，
 * 「改文件 + reload 立刻生效」在真机上一行都不会变（R219 真机首证）。
 *
 * <p>口径：
 * <ul>
 *   <li>只在**登录**与**每次 reload 之后**各推一次，不做定时同步（配置不会自己变）。</li>
 *   <li>客户端只存「最近一次收到的 Form」，缺省（还没收到）时回落 {@link RedtaleCore#tooltip()}。</li>
 *   <li>不传数值、不传结算规则：这里只搬文案模板，D20「显示与结算同源」不受影响。</li>
 * </ul>
 */
public final class TooltipSync {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("redtale_project", "tooltip_form");

    /** 客户端最近一次收到的模板；null = 还没收到（单机/命令面回落本地配置）。 */
    private static volatile TooltipSpec.Form client;

    private TooltipSync() {
    }

    /** 工具条渲染该用哪份模板：客户端优先用同步来的，服务端用本地配置。 */
    public static TooltipSpec.Form form() {
        TooltipSpec.Form c = client;
        return c != null ? c : RedtaleCore.get().tooltip();
    }

    public record Payload(String source, boolean showArmorStats, String damage, String speed, String dps,
                          String breakdown, String affixes, String abilities, String sockets, String gem,
                          String set, String action, String stat) implements CustomPacketPayload {

        public static final Type<Payload> TYPE = new Type<>(ID);

        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeUtf(p.source() == null ? "" : p.source());
                    buf.writeBoolean(p.showArmorStats());
                    buf.writeUtf(p.damage());
                    buf.writeUtf(p.speed());
                    buf.writeUtf(p.dps());
                    buf.writeUtf(p.breakdown());
                    buf.writeUtf(p.affixes());
                    buf.writeUtf(p.abilities());
                    buf.writeUtf(p.sockets());
                    buf.writeUtf(p.gem());
                    buf.writeUtf(p.set());
                    buf.writeUtf(p.action());
                    buf.writeUtf(p.stat());
                },
                buf -> new Payload(buf.readUtf(), buf.readBoolean(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
                        buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
                        buf.readUtf(), buf.readUtf()));

        public static Payload of(TooltipSpec.Form f) {
            return new Payload(f.source(), f.showArmorStats(), f.damage(), f.speed(), f.dps(), f.breakdown(),
                    f.affixes(), f.abilities(), f.sockets(), f.gem(), f.set(), f.action(), f.stat());
        }

        public TooltipSpec.Form toForm() {
            return new TooltipSpec.Form(showArmorStats, damage, speed, dps, breakdown, affixes, abilities, sockets,
                    gem, set, action, stat, source);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** mod bus：注册单向（服务端 → 客户端）通道。 */
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Payload.TYPE, Payload.CODEC,
                (payload, context) -> context.enqueueWork(() -> client = payload.toForm()));
    }

    /** 登录时推一次（客户端此刻才知道服务端模板长什么样）。 */
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, Payload.of(RedtaleCore.get().tooltip()));
        }
    }

    /** reload 之后推给所有在线玩家 —— 这就是「改文件即刻生效」的最后一公里。 */
    public static void broadcast(MinecraftServer server) {
        if (server == null) {
            return;
        }
        Payload payload = Payload.of(RedtaleCore.get().tooltip());
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(sp, payload);
        }
    }
}
