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
 * {@code aura} 原语：以施法者为中心持续 {@code duration_ticks}，每 {@code interval_ticks} 对 {@code radius} 内全部存活敌对生物
 * 逐个结算一次白值伤害（SKILLS §4 第 14 条，C144 第 10 条）。只给白值走 DamageLayer 乘区（D12），不生成实体、
 * 不挂状态效果、不新起线程；周期调度在 Engine 侧 {@link #tick()} 每 tick 扫在册表（同 DamageOverTimeEffect.tick() 同法）。
 */
public final class AuraEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final double DEFAULT_RADIUS = 4.0D, MAX_RADIUS = 32.0D, HARD_CAP = 1.0e9D;
    private static final int DEFAULT_DURATION = 100, DEFAULT_INTERVAL = 20, MAX_DURATION = 72000, MAX_INTERVAL = 1200;
    private static final String DEFAULT_TYPE = DamageEffect.DEFAULT_TYPE;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Entry> PENDING = new ConcurrentHashMap<>();

    /** 在册条目：同一施法者再次释放覆盖旧条目（不叠加）。 */
    private static final class Entry {
        final LivingEntity caster; final DamageSource source; final double radius, damage; final int interval; long next; final long end;
        Entry(LivingEntity caster, DamageSource source, double radius, double damage, int interval, long next, long end) {
            this.caster = caster; this.source = source; this.radius = radius; this.damage = damage;
            this.interval = interval; this.next = next; this.end = end;
        }
    }

    @Override public String id() { return "aura"; }

    @Override public String description() {
        return "args.radius：范围半径（缺省 4，0<radius≤32，超了夹 32）；args.damage：每次结算白值（必填，只给白值，倍率由伤害乘区统一乘）；"
                + "args.duration_ticks：持续 tick（缺省 100，夹 1~72000）；args.interval_ticks：结算间隔 tick（缺省 20，夹 1~1200）；"
                + "args.damage_type：缺省 redtale_project:skill_physical（必须是 redtale_project:* 类型）";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity raw = DamageEffect.caster(ctx);
        if (!(raw instanceof LivingEntity caster) || !caster.isAlive()) {
            warnOnce("aura 没有可用施法者（需要玩家或生物施法者），已跳过");
            return;
        }
        JsonObject a = args != null ? args : new JsonObject();
        double radius = radiusOf(a);
        if (radius <= 0.0D) { return; }
        double damage = damageOf(a);
        if (damage <= 0.0D) { return; }
        int duration = intOf(a, "duration_ticks", DEFAULT_DURATION, MAX_DURATION);
        int interval = intOf(a, "interval_ticks", DEFAULT_INTERVAL, MAX_INTERVAL);
        DamageSource source = source(caster.level(), ctx, a);
        if (source == null) { warnOnce("aura 找不到 redtale_project 伤害类型（数据包没加载？），已跳过"); return; }
        long now = caster.level().getGameTime();
        PENDING.put(caster.getUUID(), new Entry(caster, source, radius, damage, interval, now + interval, now + duration));
        LOG.info("[script] aura · {} 开始：半径 {} · 每 {}t 结算 {} · 持续 {}t", caster.getName().getString(),
                String.format("%.2f", radius), interval, String.format("%.2f", damage), duration);
    }

    /** 每 tick 由 GameHooks 调用：空表直返；施法者失效/超时注销；到点对范围内目标逐个结算并推进 next。 */
    public static void tick() {
        if (PENDING.isEmpty()) { return; }
        Iterator<Map.Entry<UUID, Entry>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            LivingEntity caster = e.caster;
            if (caster.isRemoved() || !caster.isAlive()) { it.remove(); continue; }
            long now = caster.level().getGameTime();
            if (now > e.end) { it.remove(); continue; }
            if (now < e.next) { continue; }
            for (LivingEntity target : caster.level().getEntitiesOfClass(LivingEntity.class,
                    caster.getBoundingBox().inflate(e.radius), t -> t != caster && t.isAlive())) {
                boolean hurt = target.hurt(e.source, (float) e.damage);
                LOG.info("[script] aura · {} → {} · 伤害 {} · {}", caster.getName().getString(),
                        target.getName().getString(), String.format("%.2f", e.damage),
                        hurt ? "已结算" : "被原版拦下（无敌帧/免疫/创造）");
            }
            e.next += e.interval;
        }
    }

    /** 缺键 → 缺省；<=0 / 非有限 / 非数字 → warnOnce + 返回 0（调用方跳过）；>32 夹 32（不告警）。 */
    private static double radiusOf(JsonObject args) {
        if (!args.has("radius") || args.get("radius").isJsonNull()) { return DEFAULT_RADIUS; }
        try {
            double v = args.get("radius").getAsDouble();
            if (Double.isFinite(v) && v > 0.0D) { return Math.min(v, MAX_RADIUS); }
        } catch (RuntimeException e) { /* 非数字按越界处理 */ }
        warnOnce("aura 的 args.radius 必须是 0<radius≤32 的有限数字，已跳过");
        return 0.0D;
    }

    /** 必填白值：缺失 / <=0 / 非数字 / 非有限 → warnOnce + 返回 0（调用方跳过）；>1e9 硬顶并 LOG.warn 一条。 */
    private static double damageOf(JsonObject args) {
        if (!args.has("damage") || args.get("damage").isJsonNull()) { warnOnce("aura 的 args.damage 必填（白值伤害），已跳过"); return 0.0D; }
        double v;
        try { v = args.get("damage").getAsDouble(); }
        catch (RuntimeException e) { warnOnce("aura 的 args.damage 不是数字，已跳过"); return 0.0D; }
        if (!Double.isFinite(v) || v <= 0.0D) { warnOnce("aura 的 args.damage 必须是有限正数，已跳过"); return 0.0D; }
        if (v > HARD_CAP) { LOG.warn("aura 白值 {} 超过硬顶 {}，按硬顶结算（D16 异常保护）", v, HARD_CAP); return HARD_CAP; }
        return v;
    }

    /** 缺键 → 缺省；<=0 / 非数字 → warnOnce 按缺省；>max 夹到 max（不告警）。 */
    private static int intOf(JsonObject args, String key, int def, int max) {
        if (!args.has(key) || args.get(key).isJsonNull()) { return def; }
        int v;
        try { v = args.get(key).getAsInt(); } catch (RuntimeException e) { v = 0; }
        if (v <= 0) { warnOnce("aura 的 args." + key + " <= 0 或不是数字，已按缺省 " + def + " 处理"); v = def; }
        return Math.min(v, max);
    }

    /** 造 redtale_project:* 的伤害源（同 ExecuteEffect/BeamEffect 口径，不复用其 private 成员）；找不到注册表返回 null。 */
    private static DamageSource source(Level level, ScriptContext ctx, JsonObject args) {
        String typeId = DEFAULT_TYPE;
        if (args.has("damage_type")) {
            try {
                String raw = args.get("damage_type").getAsString().trim();
                if (raw.contains(":")) { typeId = raw; } else { warnOnce("aura 的 args.damage_type 不含命名空间，已回缺省 " + DEFAULT_TYPE); }
            } catch (RuntimeException e) { warnOnce("aura 的 args.damage_type 不是字符串，已回缺省 " + DEFAULT_TYPE); }
        }
        if (!typeId.startsWith("redtale_project:")) { warnOnce("aura 的 args.damage_type 必须是 redtale_project:*，已回缺省 " + DEFAULT_TYPE); typeId = DEFAULT_TYPE; }
        Holder<DamageType> holder = holder(level, typeId);
        if (holder == null && !DEFAULT_TYPE.equals(typeId)) { warnOnce("aura 的伤害类型 " + typeId + " 不在注册表里，已回缺省 " + DEFAULT_TYPE); holder = holder(level, DEFAULT_TYPE); }
        if (holder == null) { return null; }
        Entity caster = ctx.hasPlayer() ? ctx.player() : (ctx.vars().get("attacker") instanceof Entity e ? e : null);
        return caster == null ? new DamageSource(holder) : new DamageSource(holder, caster, caster);
    }

    private static Holder<DamageType> holder(Level level, String id) {
        try {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            return rl == null ? null : level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolder(ResourceKey.create(Registries.DAMAGE_TYPE, rl)).orElse(null);
        } catch (RuntimeException e) { return null; }
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
