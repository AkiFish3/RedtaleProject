package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code shield} 原语：给活体挂一层吸收盾（SKILLS §4 第 17 条，效果包预制线第 2 条）。
 *
 * <p>只挂原版吸收效果，盾的扣减与到点回收全交给原版效果生命周期，
 * 本类不改写吸收值、不结算伤害。
 *
 * <p>参数：{@code target}（缺省 caster，可写 target = 本次受害者）· {@code amount}
 * （缺省 4 点，1 心 = 2 点，{@code <=0} 或非有限跳过，上限 80）· {@code duration_ticks}
 * （缺省 200，{@code <=0} 跳过，上限 72000）。告警按文案去重只打一次。
 */
public final class ShieldEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");

    /** 吸收上限：80 点 = 20 心。 */
    private static final double MAX_AMOUNT = 80.0D;

    /** 原版吸收效果每级 4 点。 */
    private static final double POINTS_PER_LEVEL = 4.0D;

    /** 等级偏移上限（20 心 ÷ 4 点 − 1）。 */
    private static final int MAX_AMPLIFIER = 19;

    /** 时长上限：与 debuff 同顶。 */
    private static final int MAX_DURATION = 72000;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override
    public String id() {
        return "shield";
    }

    @Override
    public String description() {
        return "args.target：caster（缺省）| target；args.amount：吸收点数（缺省 4，1 心 = 2 点，<=0 跳过，上限 80）；"
                + "args.duration_ticks：时长 tick（缺省 200，1~72000）";
    }

    @Override
    public void run(ScriptContext ctx, JsonObject args) {
        Entity picked = pick(ctx, args);
        if (!(picked instanceof LivingEntity who) || !who.isAlive()) {
            warnOnce("shield 没有可用目标");
            return;
        }
        double amount = 4.0D;
        if (args.has("amount")) {
            try {
                amount = args.get("amount").getAsDouble();
            } catch (RuntimeException e) {
                warnOnce("shield 的 amount 不是数字，按缺省 4 处理");
                amount = 4.0D;
            }
        }
        if (amount <= 0.0D || !Double.isFinite(amount)) {
            warnOnce("shield 的 amount <= 0 或非有限，已跳过");
            return;
        }
        if (amount > MAX_AMOUNT) {
            warnOnce("shield 的 amount 超过上限 80，已按 80 处理");
            amount = MAX_AMOUNT;
        }
        int ticks = intOf(args, "duration_ticks", 200);
        if (ticks <= 0) {
            warnOnce("shield 的 duration_ticks <= 0，已跳过");
            return;
        }
        if (ticks > MAX_DURATION) {
            warnOnce("shield 的 duration_ticks 超过上限 72000，已按 72000 处理");
            ticks = MAX_DURATION;
        }
        // 取上档不取下档：原版每级 4 点，6 点落在 2 级（8 点），宁可多给不留半格。
        int amplifier = Math.min(MAX_AMPLIFIER, Math.max(0, (int) Math.ceil(amount / POINTS_PER_LEVEL) - 1));
        who.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks, amplifier));
        LOG.info("[script] shield · {} +{}t×{}（{}）", who.getName().getString(), ticks, amplifier, amount);
    }

    /** 与 {@link BuffEffect#run} 同口径：显式 target 打受害者，其余一律回落施法者。 */
    private static Entity pick(ScriptContext ctx, JsonObject args) {
        String which = "caster";
        if (args.has("target")) {
            try {
                which = args.get("target").getAsString();
            } catch (RuntimeException e) {
                warnOnce("shield 的 args.target 不是字符串，按缺省 caster 处理");
                which = "caster";
            }
        }
        if ("target".equals(which)) {
            Entity victim = ctx.target();
            if (victim != null) {
                return victim;
            }
        }
        if (ctx.hasPlayer()) {
            return ctx.player();
        }
        // 生物施法者（附魔挂在怪物武器上时）：ScriptedEnchantmentEffect 把 item.owner() 放这里
        Object attacker = ctx.vars().get("attacker");
        return attacker instanceof Entity e ? e : null;
    }

    private static int intOf(JsonObject args, String key, int def) {
        if (!args.has(key)) {
            return def;
        }
        try {
            return args.get(key).getAsInt();
        } catch (RuntimeException e) {
            warnOnce("shield 的 " + key + " 不是整数，按缺省 " + def + " 处理");
            return def;
        }
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) {
            LOG.warn(message);
        }
    }
}
