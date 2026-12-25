package com.redtale.project.core.script.builtin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code teleport} 原语：沿施法者视线 raycast 取落点，落点三检通过后把施法者自己传送过去（SKILLS §4 第 10 条，C144 第 7 条）。
 * 只传施法者自己（不是 ctx.target()）；落点不可站立时 warnOnce 不传送、不找替代落点；不新起线程、不挂原版状态效果。
 */
public final class TeleportEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final double DEFAULT_DISTANCE = 8.0D;
    private static final double MAX_DISTANCE = 64.0D;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override public String id() { return "teleport"; }

    @Override public String description() {
        return "args.distance：沿视线 raycast 的距离（缺省 8.0，>0，上限 64）；"
                + "args.require_line_of_sight：是否 raycast 取落点（缺省 true，仅 JSON 布尔 false 算 false）";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity raw = DamageEffect.caster(ctx);
        if (!(raw instanceof LivingEntity caster) || !caster.isAlive()) {
            warnOnce("teleport 没有可用施法者（需要玩家或生物施法者），已跳过");
            return;
        }
        double distance = distanceOf(args);
        if (distance <= 0.0D) { return; }
        boolean requireLos = requireLineOfSight(args);
        Level level = caster.level();
        Vec3 from = caster.getEyePosition();
        Vec3 to = from.add(caster.getLookAngle().scale(distance));
        BlockPos cand;
        if (requireLos) {
            BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            cand = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().relative(hit.getDirection()) : feetAt(caster, to);
        } else {
            cand = feetAt(caster, to);
        }
        if (!standable(level, cand)) {
            warnOnce("teleport 落点不可站立（" + cand.getX() + ", " + cand.getY() + ", " + cand.getZ() + "），未传送");
            return;
        }
        double x = cand.getX() + 0.5D;
        double y = cand.getY();
        double z = cand.getZ() + 0.5D;
        caster.teleportTo(x, y, z);
        LOG.info("[script] teleport · {} → ({}, {}, {}) · 距离 {}", caster.getName().getString(), x, y, z,
                String.format("%.2f", new Vec3(x, y, z).distanceTo(from)));
    }

    /** distance 缺省 8.0；<=0 / 非有限 / 非数字 → warnOnce 返回 0（调用方跳过）；>64 夹到 64。 */
    private static double distanceOf(JsonObject args) {
        if (!args.has("distance")) { return DEFAULT_DISTANCE; }
        double v;
        try {
            v = args.get("distance").getAsDouble();
        } catch (RuntimeException e) {
            warnOnce("teleport 的 args.distance 不是数字，已跳过（不会自己编数值）");
            return 0.0D;
        }
        if (!Double.isFinite(v) || v <= 0.0D) {
            warnOnce("teleport 的 args.distance 必须 > 0 且有限，已跳过（不会自己编数值）");
            return 0.0D;
        }
        return Math.min(v, MAX_DISTANCE);
    }

    /** 视线终点换算成脚底格：to 是眼高，减去 eyeHeight 才是落点脚格（R208 实测修正：直接用 BlockPos.containing(to) 恒落 feet+1 必挂三检）。 */
    private static BlockPos feetAt(LivingEntity caster, Vec3 to) {
        return BlockPos.containing(to.x, to.y - caster.getEyeHeight(), to.z);
    }

    /** 只有 JSON 布尔 false 才算 false，其它值（含缺失 / 字符串 / 数字 / null）一律 true。 */
    private static boolean requireLineOfSight(JsonObject args) {
        JsonElement el = args.get("require_line_of_sight");
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) {
            return el.getAsBoolean();
        }
        return true;
    }

    /** 落点三检：脚格空碰撞 + 头顶格空碰撞 + 下方格上表面实心。 */
    private static boolean standable(Level level, BlockPos cand) {
        if (!level.getBlockState(cand).getCollisionShape(level, cand).isEmpty()) { return false; }
        BlockPos head = cand.above();
        if (!level.getBlockState(head).getCollisionShape(level, head).isEmpty()) { return false; }
        BlockPos below = cand.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
