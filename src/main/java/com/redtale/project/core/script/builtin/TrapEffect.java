package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code trap} 原语：在施法者脚下落一个不可见 {@link Marker}，{@code trigger_radius} 内有非施法者存活实体进入
 * 即触发并消失；{@code duration_ticks} 到点自动消失（SKILLS §4 第 23 条，C144 第 12 条）。
 * 不结算伤害、不挂状态效果、不新起线程；到点/触发走 {@link #tick()} 每 tick 扫在册表（同 SummonEffect.tick() 同法）。
 */
public final class TrapEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final double DEFAULT_RADIUS = 2.0D, MAX_RADIUS = 16.0D, DEFAULT_TRIGGER = 1.5D;
    private static final int DEFAULT_DURATION = 200, MAX_DURATION = 72000;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Entry> PENDING = new ConcurrentHashMap<>();

    /** 在册条目：同一 Marker UUID 覆盖（不重复入册）。 */
    private static final class Entry {
        final Marker marker; final LivingEntity caster; final double radius, triggerRadius; final long end;
        Entry(Marker marker, LivingEntity caster, double radius, double triggerRadius, long end) {
            this.marker = marker; this.caster = caster; this.radius = radius; this.triggerRadius = triggerRadius; this.end = end;
        }
    }

    @Override public String id() { return "trap"; }

    @Override public String description() {
        return "args.radius：布置半径（缺省 2.0，0<radius≤16，越界 warnOnce 跳过）；"
                + "args.trigger_radius：触发半径（缺省 1.5，<=0/非有限/非数字 warnOnce 按缺省，>radius 夹到 radius）；"
                + "args.duration_ticks：持续 tick（缺省 200，<=0/非数字 warnOnce 按缺省，夹 1~72000，到点消失）；"
                + "args.on_trigger：触发子原语序列（v1 未支持，出现则 warnOnce 忽略）";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity raw = DamageEffect.caster(ctx);
        if (!(raw instanceof LivingEntity caster) || !caster.isAlive()) {
            warnOnce("trap 没有可用施法者（需要玩家或生物施法者），已跳过");
            return;
        }
        JsonObject a = args != null ? args : new JsonObject();
        double radius = radiusOf(a);
        if (radius <= 0.0D) { return; }
        double triggerRadius = triggerRadiusOf(a, radius);
        int duration = durationOf(a);
        if (a.has("on_trigger") && !a.get("on_trigger").isJsonNull()) {
            warnOnce("trap 的 args.on_trigger 未支持（M5-C v1），已忽略");
        }
        Marker marker = new Marker(EntityType.MARKER, caster.level());
        marker.moveTo(caster.getX(), caster.getY(), caster.getZ(), 0.0F, 0.0F);
        if (!caster.level().addFreshEntity(marker)) {
            warnOnce("trap 的 addFreshEntity 返回 false（标记生成被世界拒绝），已跳过");
            return;
        }
        long now = caster.level().getGameTime();
        PENDING.put(marker.getUUID(), new Entry(marker, caster, radius, triggerRadius, now + duration));
        LOG.info("[script] trap · {} 布置：位置 ({}, {}, {}) · 触发半径 {} · 持续 {}t", caster.getName().getString(),
                caster.getX(), caster.getY(), caster.getZ(),
                String.format(Locale.ROOT, "%.2f", triggerRadius), duration);
    }

    /** 每 tick 由 GameHooks 调用：空表直返；Marker 已移除注销；到点 discard + INFO；否则扫 trigger_radius 内最近非施法者存活实体 → 触发。 */
    public static void tick() {
        if (PENDING.isEmpty()) { return; }
        Iterator<Map.Entry<UUID, Entry>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            if (e.marker.isRemoved()) { it.remove(); continue; }
            if (e.marker.level().getGameTime() > e.end) {
                e.marker.discard();
                it.remove();
                LOG.info("[script] trap · {} 到期消失", e.caster.getName().getString());
                continue;
            }
            List<LivingEntity> hits = e.marker.level().getEntitiesOfClass(LivingEntity.class,
                    e.marker.getBoundingBox().inflate(e.triggerRadius),
                    x -> x != e.caster && x.isAlive());
            if (hits.isEmpty()) { continue; }
            LivingEntity near = null;
            for (LivingEntity h : hits) {
                if (near == null || h.distanceToSqr(e.marker) < near.distanceToSqr(e.marker)) { near = h; }
            }
            e.marker.discard();
            it.remove();
            LOG.info("[script] trap · {} 触发 · 目标 {}", e.caster.getName().getString(), near.getName().getString());
        }
    }

    /** 缺键 → 缺省 2.0；<=0 / 非有限 / 非数字 → warnOnce + 返回 0（调用方跳过）；>16 夹 16（不告警）。 */
    private static double radiusOf(JsonObject args) {
        if (!args.has("radius") || args.get("radius").isJsonNull()) { return DEFAULT_RADIUS; }
        try {
            double v = args.get("radius").getAsDouble();
            if (Double.isFinite(v) && v > 0.0D) { return Math.min(v, MAX_RADIUS); }
        } catch (RuntimeException ex) { /* 非数字按越界处理 */ }
        warnOnce("trap 的 args.radius 必须是 0<radius≤16 的有限数字，已跳过");
        return 0.0D;
    }

    /** 缺键 → 缺省 1.5；<=0 / 非有限 / 非数字 → warnOnce 按缺省 1.5；>radius 夹到 radius（不告警）。 */
    private static double triggerRadiusOf(JsonObject args, double radius) {
        double v = DEFAULT_TRIGGER;
        if (args.has("trigger_radius") && !args.get("trigger_radius").isJsonNull()) {
            try {
                double parsed = args.get("trigger_radius").getAsDouble();
                if (Double.isFinite(parsed) && parsed > 0.0D) { v = parsed; }
                else { warnOnce("trap 的 args.trigger_radius 必须 >0 且有限，已按缺省 1.5 处理"); }
            } catch (RuntimeException ex) {
                warnOnce("trap 的 args.trigger_radius 必须 >0 且有限，已按缺省 1.5 处理");
            }
        }
        return Math.min(v, radius);
    }

    /** 缺键 → 缺省 200；<=0 / 非数字 → warnOnce 按缺省 200；>72000 夹 72000（不告警）。 */
    private static int durationOf(JsonObject args) {
        if (!args.has("duration_ticks") || args.get("duration_ticks").isJsonNull()) { return DEFAULT_DURATION; }
        int v;
        try { v = args.get("duration_ticks").getAsInt(); } catch (RuntimeException ex) { v = 0; }
        if (v <= 0) { warnOnce("trap 的 args.duration_ticks <= 0 或不是数字，已按缺省 200 处理"); v = DEFAULT_DURATION; }
        return Math.min(v, MAX_DURATION);
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
