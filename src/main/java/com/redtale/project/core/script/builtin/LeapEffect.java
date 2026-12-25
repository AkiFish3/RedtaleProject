package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code leap} 原语：给施法者自己一次性速度冲量——沿视线水平分量乘 forward、垂直分量 up
 * （SKILLS §4 第 11 条，C144 第 8 条）。同 DashEffect 同法 setDeltaMovement + hurtMarked，
 * 不走 knockback、不吃击退抗性、不挂原版状态效果、不新起线程。
 */
public final class LeapEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final double DEFAULT_UP = 0.5D;
    private static final double DEFAULT_FORWARD = 0.3D;
    private static final double MAX_UP = 2.0D;
    private static final double MAX_FORWARD = 5.0D;
    private static final double EPS = 1.0e-4D;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override public String id() { return "leap"; }

    @Override public String description() {
        return "args.up：垂直分量（缺省 0.5，夹到 0~2）；"
                + "args.forward：沿视线水平方向的冲量（缺省 0.3，夹到 0~5）；只打施法者自己";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity raw = DamageEffect.caster(ctx);
        if (!(raw instanceof LivingEntity caster) || !caster.isAlive()) {
            warnOnce("leap 没有可用施法者（需要玩家或生物施法者），已跳过");
            return;
        }
        JsonObject a = args != null ? args : new JsonObject();
        double up = clamp(read(a, "up", DEFAULT_UP), 0.0D, MAX_UP);
        double forward = clamp(read(a, "forward", DEFAULT_FORWARD), 0.0D, MAX_FORWARD);
        Vec3 look = caster.getLookAngle();
        double h = Math.hypot(look.x, look.z);
        double hx = h >= EPS ? look.x / h : 1.0D;
        double hz = h >= EPS ? look.z / h : 0.0D;
        double vx = hx * forward;
        double vz = hz * forward;
        caster.setDeltaMovement(vx, up, vz);
        caster.hurtMarked = true;
        LOG.info("[script] leap · {} · 上抛 {} · 前冲 {} · 速度 ({}, {}, {})",
                caster.getName().getString(),
                String.format("%.2f", up), String.format("%.2f", forward),
                String.format("%.3f", vx), String.format("%.3f", up), String.format("%.3f", vz));
    }

    /** 缺键 / null → 缺省；非数字 / 非有限 → warnOnce + 缺省；负数与 0 原样返回（夹取在调用方，夹取本身不告警）。 */
    private static double read(JsonObject args, String key, double def) {
        if (!args.has(key) || args.get(key).isJsonNull()) { return def; }
        try {
            double v = args.get(key).getAsDouble();
            if (Double.isFinite(v)) { return v; }
        } catch (RuntimeException e) {
            // 非数字按缺省（D16）
        }
        warnOnce("leap 的 args." + key + " 不是有限数字，按缺省 " + def + " 处理");
        return def;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
