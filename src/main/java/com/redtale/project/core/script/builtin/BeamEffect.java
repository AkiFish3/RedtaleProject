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
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code beam} 原语：从施法者眼睛沿视线做一次纯 raycast，命中路径上最近的存活实体结算一次白值伤害
 * （SKILLS §4 第 13 条，C144 第 9 条）。不生成实体、不挂状态效果、不新起线程、不穿透、不穿墙。
 */
public final class BeamEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final double DEFAULT_RANGE = 12.0D;
    private static final double MAX_RANGE = 64.0D;
    private static final double HARD_CAP = 1.0e9D;
    private static final String DEFAULT_TYPE = DamageEffect.DEFAULT_TYPE;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override public String id() { return "beam"; }

    @Override public String description() {
        return "args.range：射程（缺省 12，0<range≤64）；args.damage：白值伤害（必填，只给白值，倍率由伤害乘区统一乘）；"
                + "args.damage_type：缺省 redtale_project:skill_physical（必须是 redtale_project:* 类型）";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity raw = DamageEffect.caster(ctx);
        if (!(raw instanceof LivingEntity caster) || !caster.isAlive()) {
            warnOnce("beam 没有可用施法者（需要玩家或生物施法者），已跳过");
            return;
        }
        JsonObject a = args != null ? args : new JsonObject();
        double range = rangeOf(a);
        if (range <= 0.0D) { return; }
        double damage = damageOf(a);
        if (damage <= 0.0D) { return; }
        Level level = caster.level();
        Vec3 from = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        Vec3 to = from.add(look.scale(range));
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 end = block.getType() == HitResult.Type.BLOCK ? block.getLocation() : to;
        AABB box = caster.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(caster, from, end, box,
                e -> e instanceof LivingEntity && e != caster && e.isAlive(), range * range);
        LivingEntity target = hit != null && hit.getEntity() instanceof LivingEntity t ? t : null;
        if (target == null) {
            LOG.info("[script] beam · {} · 未命中（射程 {}）", caster.getName().getString(), String.format("%.2f", range));
            return;
        }
        DamageSource source = source(level, ctx, a);
        if (source == null) {
            warnOnce("beam 找不到 redtale_project 伤害类型（数据包没加载？），已跳过");
            return;
        }
        boolean hurt = target.hurt(source, (float) damage);
        LOG.info("[script] beam · {} → {} · 距离 {} · 伤害 {} · {}", caster.getName().getString(),
                target.getName().getString(), String.format("%.2f", from.distanceTo(hit.getLocation())),
                String.format("%.2f", damage), hurt ? "已结算" : "被原版拦下（无敌帧/免疫/创造）");
    }

    /** 缺键 → 缺省；<=0 / 非有限 / 非数字 → warnOnce + 返回 0（调用方跳过）；>64 夹 64（不告警）。 */
    private static double rangeOf(JsonObject args) {
        if (!args.has("range") || args.get("range").isJsonNull()) { return DEFAULT_RANGE; }
        try {
            double v = args.get("range").getAsDouble();
            if (Double.isFinite(v) && v > 0.0D) { return Math.min(v, MAX_RANGE); }
        } catch (RuntimeException e) { /* 非数字按越界处理 */ }
        warnOnce("beam 的 args.range 必须是 0<range≤64 的有限数字，已跳过");
        return 0.0D;
    }

    /** 必填白值：缺失 / <=0 / 非数字 / 非有限 → warnOnce + 返回 0（调用方跳过）；>1e9 硬顶并 LOG.warn 一条。 */
    private static double damageOf(JsonObject args) {
        if (!args.has("damage") || args.get("damage").isJsonNull()) {
            warnOnce("beam 的 args.damage 必填（白值伤害），已跳过");
            return 0.0D;
        }
        try {
            double v = args.get("damage").getAsDouble();
            if (!Double.isFinite(v) || v <= 0.0D) {
                warnOnce("beam 的 args.damage 必须是有限正数，已跳过");
                return 0.0D;
            }
            if (v > HARD_CAP) {
                LOG.warn("beam 白值 {} 超过硬顶 {}，按硬顶结算（D16 异常保护）", v, HARD_CAP);
                return HARD_CAP;
            }
            return v;
        } catch (RuntimeException e) {
            warnOnce("beam 的 args.damage 不是数字，已跳过");
            return 0.0D;
        }
    }

    /** 造 redtale_project:* 的伤害源（同 ExecuteEffect.source 口径，不复用其 private 成员）；找不到注册表返回 null。 */
    private static DamageSource source(Level level, ScriptContext ctx, JsonObject args) {
        String typeId = DEFAULT_TYPE;
        if (args.has("damage_type")) {
            try {
                String raw = args.get("damage_type").getAsString().trim();
                if (raw.contains(":")) { typeId = raw; }
                else { warnOnce("beam 的 args.damage_type 不含命名空间，已回缺省 " + DEFAULT_TYPE); }
            } catch (RuntimeException e) {
                warnOnce("beam 的 args.damage_type 不是字符串，已回缺省 " + DEFAULT_TYPE);
            }
        }
        if (!typeId.startsWith("redtale_project:")) {
            warnOnce("beam 的 args.damage_type 必须是 redtale_project:*，已回缺省 " + DEFAULT_TYPE);
            typeId = DEFAULT_TYPE;
        }
        Holder<DamageType> holder = holder(level, typeId);
        if (holder == null && !DEFAULT_TYPE.equals(typeId)) {
            warnOnce("beam 的伤害类型 " + typeId + " 不在注册表里，已回缺省 " + DEFAULT_TYPE);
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
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
