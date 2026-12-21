package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code ignite} 原语：给目标点火（SKILLS §4 第 20 条，效果包预制线第 1 条）。
 *
 * <p>只延长原版着火时长，不结算任何伤害 —— 火焰伤害由原版着火 tick 自行处理。
 * 缺省目标是本次受害者（与 debuff 同口径），显式 {@code caster} 才打施法者。
 *
 * <p>参数：{@code target}（缺省 target，可写 caster）· {@code seconds}（缺省 4，
 * 整数/小数均可，{@code <=0} 或非有限跳过，上限 3600 秒）。告警按文案去重只打一次。
 */
public final class IgniteEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");

    private static final double MAX_SECONDS = 3600.0D;

    private static final double TICKS_PER_SECOND = 20.0D;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override
    public String id() {
        return "ignite";
    }

    @Override
    public String description() {
        return "args.target：target（缺省，本次受害者）| caster；args.seconds：着火秒数（缺省 4，整数/小数均可，<=0 跳过，上限 3600）";
    }

    @Override
    public void run(ScriptContext ctx, JsonObject args) {
        Entity who = pick(ctx, args);
        if (who == null || !who.isAlive()) {
            warnOnce("ignite 没有可用目标");
            return;
        }
        double seconds = 4.0D;
        if (args.has("seconds")) {
            try {
                seconds = args.get("seconds").getAsDouble();
            } catch (RuntimeException e) {
                warnOnce("ignite 的 seconds 不是数字，按缺省 4 处理");
                seconds = 4.0D;
            }
        }
        if (seconds <= 0.0D || !Double.isFinite(seconds)) {
            warnOnce("ignite 的 seconds <= 0 或非有限，已跳过");
            return;
        }
        if (seconds > MAX_SECONDS) {
            seconds = MAX_SECONDS;
            warnOnce("ignite 的 seconds 超过上限 3600，已按 3600 处理");
        }
        int ticks = Math.max(1, (int) Math.floor(seconds * TICKS_PER_SECOND));
        who.igniteForTicks(ticks);
        LOG.info("[script] ignite · {} +{}t（{}s）", who.getName().getString(), ticks, seconds);
    }

    /** 目标：缺省受害者（{@code target}），显式 {@code caster} 才打施法者；与 debuff 同口径。 */
    private static Entity pick(ScriptContext ctx, JsonObject args) {
        String which = "target";
        if (args.has("target")) {
            try {
                which = args.get("target").getAsString();
            } catch (RuntimeException e) {
                warnOnce("ignite 的 args.target 不是字符串，按缺省 target 处理");
            }
        }
        if (!"caster".equals(which)) {
            Entity victim = ctx.target();
            if (victim != null) {
                return victim;
            }
        }
        if (ctx.hasPlayer()) {
            return ctx.player();
        }
        Object attacker = ctx.vars().get("attacker");
        return attacker instanceof Entity e ? e : null;
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) {
            LOG.warn(message);
        }
    }
}
