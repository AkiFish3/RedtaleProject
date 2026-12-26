package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code fx} 原语：在施法者位置播粒子 + 音效，纯客户端表现，不带任何数值
 * （SKILLS §4 第 24 条，C144 第 13 条）。
 * 不结算伤害、不挂状态效果、不生成实体、不新起线程、不写世界。
 */
public final class FxEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final int DEFAULT_COUNT = 8, MIN_COUNT = 1, MAX_COUNT = 64;
    private static final double SPREAD = 0.25D;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override public String id() { return "fx"; }

    @Override public String description() {
        return "args.particle：粒子类型 id（可选，如 minecraft:flame）；args.sound：音效 id（可选，如 minecraft:entity.blaze.shoot）；"
                + "args.count：粒子数量（缺省 8，夹 1~64）；particle 与 sound 至少给一个，否则 warnOnce 跳过";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity raw = DamageEffect.caster(ctx);
        if (!(raw instanceof LivingEntity caster) || !caster.isAlive()) {
            warnOnce("fx 没有可用施法者（需要玩家或生物施法者），已跳过");
            return;
        }
        JsonObject a = args != null ? args : new JsonObject();
        String particleRaw = stringOf(a, "particle");
        String soundRaw = stringOf(a, "sound");
        if (particleRaw == null && soundRaw == null) {
            warnOnce("fx 至少需要 args.particle 或 args.sound 之一，已跳过");
            return;
        }
        int count = countOf(a);
        double x = caster.getX(), y = caster.getY() + caster.getEyeHeight() * 0.5D, z = caster.getZ();
        String particleShown = "—";
        if (particleRaw != null) {
            particleShown = runParticle(caster, particleRaw, count, x, y, z);
        }
        String soundShown = "—";
        if (soundRaw != null) {
            soundShown = runSound(caster, soundRaw, x, y, z);
        }
        LOG.info("[script] fx · {} · 粒子 {} ×{} · 音效 {}", caster.getName().getString(),
                particleShown, particleShown.equals("—") ? 0 : count, soundShown);
    }

    /** 解析并发送粒子；返回用于日志的粒子 id，未命中返回 "—"。 */
    private static String runParticle(LivingEntity caster, String raw, int count, double x, double y, double z) {
        ResourceLocation rl = ResourceLocation.tryParse(raw);
        if (rl == null) {
            warnOnce("fx 的 args.particle 不是合法 id：" + raw);
            return "—";
        }
        Optional<ParticleType<?>> found = BuiltInRegistries.PARTICLE_TYPE.getOptional(rl);
        if (found.isEmpty()) {
            warnOnce("fx 找不到粒子类型：" + rl);
            return "—";
        }
        ParticleType<?> pt = found.get();
        if (!(pt instanceof ParticleOptions po)) {
            warnOnce("fx 的粒子类型 " + rl + " 需要额外参数（v1 不支持），已忽略粒子");
            return "—";
        }
        if (caster.level() instanceof ServerLevel sl) {
            sl.sendParticles(po, x, y, z, count, SPREAD, SPREAD, SPREAD, 0.0D);
        }
        return rl.toString();
    }

    /** 解析并播放音效；返回用于日志的音效 id，未命中返回 "—"。 */
    private static String runSound(LivingEntity caster, String raw, double x, double y, double z) {
        ResourceLocation rl = ResourceLocation.tryParse(raw);
        if (rl == null) {
            warnOnce("fx 的 args.sound 不是合法 id：" + raw);
            return "—";
        }
        Optional<Holder.Reference<SoundEvent>> found = BuiltInRegistries.SOUND_EVENT.getHolder(rl);
        if (found.isEmpty()) {
            warnOnce("fx 找不到音效：" + rl);
            return "—";
        }
        caster.level().playSound(null, x, y, z, found.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        return rl.toString();
    }

    /** 可选字符串：缺键/null 返回 null（未给）；非字符串 warnOnce 并返回 null。 */
    private static String stringOf(JsonObject args, String key) {
        if (!args.has(key) || args.get(key).isJsonNull()) { return null; }
        try {
            if (args.get(key).isJsonPrimitive() && args.get(key).getAsJsonPrimitive().isString()) {
                String v = args.get(key).getAsString().trim();
                return v.isEmpty() ? null : v;
            }
        } catch (RuntimeException ignored) { /* 落到下方告警 */ }
        warnOnce("fx 的 args." + key + " 不是字符串，已按未给处理");
        return null;
    }

    /** 缺键 → 缺省 8；<=0 / 非数字 → warnOnce 按缺省 8；>64 夹 64（不告警）。 */
    private static int countOf(JsonObject args) {
        if (!args.has("count") || args.get("count").isJsonNull()) { return DEFAULT_COUNT; }
        int v;
        try { v = args.get("count").getAsInt(); } catch (RuntimeException e) { v = 0; }
        if (v <= 0) { warnOnce("fx 的 args.count <= 0 或不是数字，已按缺省 8 处理"); v = DEFAULT_COUNT; }
        return Math.max(MIN_COUNT, Math.min(v, MAX_COUNT));
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
