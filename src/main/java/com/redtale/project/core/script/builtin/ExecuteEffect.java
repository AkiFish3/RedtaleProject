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

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code execute} 原语：目标当前血量比例 ≤ threshold 时结算一次白值伤害（SKILLS §4 第 4 条，C144 第 5 条）。
 * 只给白值走 DamageLayer 乘区（D12），不读等级、不做持续伤害、不新起线程。
 */
public final class ExecuteEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final double HARD_CAP = 1.0e9D;
    private static final double DEFAULT_THRESHOLD = 0.2D;
    private static final String DEFAULT_TYPE = DamageEffect.DEFAULT_TYPE;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override public String id() { return "execute"; }

    @Override public String description() {
        return "args.threshold：目标血量比例阈值（缺省 0.2，0<threshold≤1）；args.amount：白值（必填，只给白值，倍率由伤害乘区统一乘）；"
                + "args.damage_type：缺省 redtale_project:skill_physical（必须是 redtale_project:* 类型）";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity picked = ctx.target();
        if (!(picked instanceof LivingEntity who) || !who.isAlive()) {
            warnOnce("execute 没有可用目标（需要 target 上下文：技能释放 / 命中实体），已跳过");
            return;
        }
        double threshold = thresholdOf(args);
        double amount = amountOf(args);
        if (amount <= 0.0D) {
            warnOnce("execute 的 args.amount 缺失或 <= 0，已跳过（本原语不会自己编数值）");
            return;
        }
        if (amount > HARD_CAP) {
            LOG.warn("execute 白值 {} 超过硬顶 {}，按硬顶结算（D16 异常保护）", amount, HARD_CAP);
            amount = HARD_CAP;
        }
        double max = who.getMaxHealth();
        double ratio = max <= 0.0D ? 0.0D : who.getHealth() / max;
        if (ratio > threshold) {
            LOG.info("[script] execute · {} 血量 {}/{} 高于阈值 {}，未触发", who.getName().getString(),
                    String.format("%.2f", who.getHealth()), String.format("%.2f", max), String.format("%.2f", threshold));
            return;
        }
        DamageSource source = source(who.level(), ctx, args);
        if (source == null) {
            warnOnce("execute 找不到 redtale_project 伤害类型（数据包没加载？），已跳过");
            return;
        }
        boolean hurt = who.hurt(source, (float) amount);
        LOG.info("[script] execute · {} {}/{} ≤ {}，{}", who.getName().getString(),
                String.format("%.2f", who.getHealth()), String.format("%.2f", max), String.format("%.2f", threshold),
                hurt ? "已结算" : "被原版拦下（无敌帧/免疫/创造）");
    }

    private static double thresholdOf(JsonObject args) {
        if (!args.has("threshold")) { return DEFAULT_THRESHOLD; }
        try {
            double v = args.get("threshold").getAsDouble();
            if (Double.isFinite(v) && v > 0.0D && v <= 1.0D) { return v; }
        } catch (RuntimeException e) { /* 非数字按越界处理 */ }
        warnOnce("execute 的 args.threshold 必须 0<threshold≤1，已按缺省 " + DEFAULT_THRESHOLD + " 处理");
        return DEFAULT_THRESHOLD;
    }

    private static double amountOf(JsonObject args) {
        if (!args.has("amount")) { return 0.0D; }
        try {
            double v = args.get("amount").getAsDouble();
            return Double.isFinite(v) && v > 0.0D ? v : 0.0D;
        } catch (RuntimeException e) {
            warnOnce("execute 的 args.amount 不是数字，已跳过");
            return 0.0D;
        }
    }

    /** 造 redtale_project:* 的伤害源（同 DamageEffect 口径，不复用其 private 成员）；找不到注册表返回 null。 */
    private static DamageSource source(Level level, ScriptContext ctx, JsonObject args) {
        String typeId = DEFAULT_TYPE;
        if (args.has("damage_type")) {
            try {
                String raw = args.get("damage_type").getAsString().trim();
                if (raw.contains(":")) { typeId = raw; }
                else { warnOnce("execute 的 args.damage_type 不含命名空间，已回缺省 " + DEFAULT_TYPE); }
            } catch (RuntimeException e) {
                warnOnce("execute 的 args.damage_type 不是字符串，已回缺省 " + DEFAULT_TYPE);
            }
        }
        if (!typeId.startsWith("redtale_project:")) {
            warnOnce("execute 的 args.damage_type 必须是 redtale_project:*，已回缺省 " + DEFAULT_TYPE);
            typeId = DEFAULT_TYPE;
        }
        Holder<DamageType> holder = holder(level, typeId);
        if (holder == null && !DEFAULT_TYPE.equals(typeId)) {
            warnOnce("execute 的伤害类型 " + typeId + " 不在注册表里，已回缺省 " + DEFAULT_TYPE);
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
