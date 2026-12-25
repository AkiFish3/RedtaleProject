package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code damage_over_time} 原语：对目标按 {@code interval_ticks} 周期结算 {@code amount} 白值伤害，持续 {@code duration_ticks}
 * （SKILLS §4 第 3 条，C144 第 6 条）。只给白值走 DamageLayer 乘区（D12），不吃暴击；周期调度在 Engine 侧
 * {@link #tick()} 每 tick 扫在册表（同 WeakenEffect.tick() 同法），不新起线程、不挂原版状态效果。
 */
public final class DamageOverTimeEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final double HARD_CAP = 1.0e9D;
    private static final int DEFAULT_DURATION = 100;
    private static final int DEFAULT_INTERVAL = 20;
    private static final int MAX_INTERVAL = 1200;
    private static final String DEFAULT_TYPE = DamageEffect.DEFAULT_TYPE;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Entry> PENDING = new ConcurrentHashMap<>();

    /** 在册条目：同一目标再次释放覆盖旧条目（不叠加）。 */
    private static final class Entry {
        final LivingEntity who; final DamageSource source; final double amount; final int interval;
        long next; final long end;
        Entry(LivingEntity who, DamageSource source, double amount, int interval, long next, long end) {
            this.who = who; this.source = source; this.amount = amount; this.interval = interval; this.next = next; this.end = end;
        }
    }

    @Override public String id() { return "damage_over_time"; }

    @Override public String description() {
        return "args.amount：每跳白值（必填，只给白值，倍率由伤害乘区统一乘）；args.duration_ticks：持续 tick（缺省 100）；"
                + "args.interval_ticks：结算间隔 tick（缺省 20，上限 1200）；args.damage_type：缺省 redtale_project:skill_physical（必须是 redtale_project:* 类型）";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity picked = ctx.target();
        if (!(picked instanceof LivingEntity who) || !who.isAlive()) {
            warnOnce("damage_over_time 没有可用目标（需要 target 上下文：技能释放 / 命中实体），已跳过");
            return;
        }
        double amount = amountOf(args);
        if (amount <= 0.0D) { warnOnce("damage_over_time 的 args.amount 缺失或 <= 0，已跳过（本原语不会自己编数值）"); return; }
        if (amount > HARD_CAP) { LOG.warn("damage_over_time 白值 {} 超过硬顶 {}，按硬顶结算（D16 异常保护）", amount, HARD_CAP); amount = HARD_CAP; }
        int duration = intOf(args, "duration_ticks", DEFAULT_DURATION);
        if (duration <= 0) { warnOnce("damage_over_time 的 args.duration_ticks <= 0 或不是数字，已按缺省 " + DEFAULT_DURATION + " 处理"); duration = DEFAULT_DURATION; }
        int interval = intOf(args, "interval_ticks", DEFAULT_INTERVAL);
        if (interval <= 0) { warnOnce("damage_over_time 的 args.interval_ticks <= 0 或不是数字，已按缺省 " + DEFAULT_INTERVAL + " 处理"); interval = DEFAULT_INTERVAL; }
        if (interval > MAX_INTERVAL) { warnOnce("damage_over_time 的 args.interval_ticks 超过上限 " + MAX_INTERVAL + "，已按 " + MAX_INTERVAL + " 处理"); interval = MAX_INTERVAL; }
        DamageSource source = source(who.level(), ctx, args);
        if (source == null) { warnOnce("damage_over_time 找不到 redtale_project 伤害类型（数据包没加载？），已跳过"); return; }
        long now = who.level().getGameTime();
        PENDING.put(who.getUUID(), new Entry(who, source, amount, interval, now + interval, now + duration));
        LOG.info("[script] damage_over_time · {} 开始：每 {}t 结算 {}，持续 {}t", who.getName().getString(), interval, amount, duration);
    }

    /** 每 tick 由 GameHooks 调用：空表直返；失效/超时注销；到点结算并推进 next。 */
    public static void tick() {
        if (PENDING.isEmpty()) { return; }
        Iterator<Map.Entry<UUID, Entry>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            LivingEntity who = e.who;
            if (who.isRemoved() || !who.isAlive()) { it.remove(); continue; }
            long now = who.level().getGameTime();
            if (now > e.end) { it.remove(); continue; }
            if (now < e.next) { continue; }
            boolean hurt = who.hurt(e.source, (float) e.amount);
            e.next += e.interval;
            LOG.info("[script] damage_over_time · {} {}/{} 结算 {}（{}）", who.getName().getString(),
                    String.format("%.2f", who.getHealth()), String.format("%.2f", who.getMaxHealth()),
                    String.format("%.2f", e.amount), hurt ? "已结算" : "被原版拦下（无敌帧/免疫/创造）");
        }
    }

    private static double amountOf(JsonObject args) {
        if (!args.has("amount")) { return 0.0D; }
        try {
            double v = args.get("amount").getAsDouble();
            return Double.isFinite(v) && v > 0.0D ? v : 0.0D;
        } catch (RuntimeException e) { warnOnce("damage_over_time 的 args.amount 不是数字，已跳过"); return 0.0D; }
    }

    private static int intOf(JsonObject args, String key, int def) {
        if (!args.has(key)) { return def; }
        try { return args.get(key).getAsInt(); } catch (RuntimeException e) { return def; }
    }

    /** 造 redtale_project:* 的伤害源（同 ExecuteEffect 口径，不复用其 private 成员）；找不到注册表返回 null。 */
    private static DamageSource source(Level level, ScriptContext ctx, JsonObject args) {
        String typeId = DEFAULT_TYPE;
        if (args.has("damage_type")) {
            try {
                String raw = args.get("damage_type").getAsString().trim();
                if (raw.contains(":")) { typeId = raw; }
                else { warnOnce("damage_over_time 的 args.damage_type 不含命名空间，已回缺省 " + DEFAULT_TYPE); }
            } catch (RuntimeException e) { warnOnce("damage_over_time 的 args.damage_type 不是字符串，已回缺省 " + DEFAULT_TYPE); }
        }
        if (!typeId.startsWith("redtale_project:")) {
            warnOnce("damage_over_time 的 args.damage_type 必须是 redtale_project:*，已回缺省 " + DEFAULT_TYPE);
            typeId = DEFAULT_TYPE;
        }
        Holder<DamageType> holder = holder(level, typeId);
        if (holder == null && !DEFAULT_TYPE.equals(typeId)) {
            warnOnce("damage_over_time 的伤害类型 " + typeId + " 不在注册表里，已回缺省 " + DEFAULT_TYPE);
            holder = holder(level, DEFAULT_TYPE);
        }
        if (holder == null) { return null; }
        Entity caster = ctx.hasPlayer() ? ctx.player()
                : (ctx.vars().get("attacker") instanceof Entity e ? e : null);
        return caster == null ? new DamageSource(holder) : new DamageSource(holder, caster, caster);
    }

    private static Holder<DamageType> holder(Level level, String id) {
        try {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null) { return null; }
            return level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolder(ResourceKey.create(Registries.DAMAGE_TYPE, rl)).orElse(null);
        } catch (RuntimeException e) { return null; }
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
