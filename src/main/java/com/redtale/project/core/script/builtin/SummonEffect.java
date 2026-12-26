package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code summon} 原语：在施法者脚底半径 1.5 的环上均匀生成 {@code count} 只 {@code entity}，
 * 可选归属施法者（{@code inherit_owner}）与限时消失（{@code lifetime_ticks}）（SKILLS §4 第 22 条，C144 第 11 条）。
 * 不挂状态效果、不新起线程；到点消失走 {@link #tick()} 每 tick 扫在册表（同 AuraEffect.tick() 同法）。
 */
public final class SummonEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final int DEFAULT_COUNT = 1, MAX_COUNT = 16, MAX_LIFETIME = 72000;
    private static final double RING_RADIUS = 1.5D;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Entry> PENDING = new ConcurrentHashMap<>();

    /** 在册条目：同一 UUID 覆盖（不重复入册）。 */
    private static final class Entry {
        final Entity entity; final long end;
        Entry(Entity entity, long end) { this.entity = entity; this.end = end; }
    }

    @Override public String id() { return "summon"; }

    @Override public String description() {
        return "args.entity：实体类型 id（必填，如 minecraft:cow）；args.count：生成数量（缺省 1，夹 1~16）；"
                + "args.lifetime_ticks：存活 tick（缺省 0=永久，夹 0~72000，到点消失）；"
                + "args.inherit_owner：是否归属施法者并持久化（缺省 true，仅布尔 false 算 false）";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity raw = DamageEffect.caster(ctx);
        if (!(raw instanceof LivingEntity caster) || !caster.isAlive()) {
            warnOnce("summon 没有可用施法者（需要玩家或生物施法者），已跳过");
            return;
        }
        JsonObject a = args != null ? args : new JsonObject();
        ResourceLocation rl = entityOf(a);
        if (rl == null) { return; }
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
            warnOnce("summon 的 args.entity 不是已注册的实体类型（" + rl + "），已跳过");
            return;
        }
        int count = countOf(a);
        int lifetime = lifetimeOf(a);
        boolean inheritOwner = inheritOwnerOf(a);
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(rl);
        long now = caster.level().getGameTime();
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            Entity e = type.create(caster.level());
            if (e == null) { warnOnce("summon 造不出实体（" + rl + "），已跳过"); continue; }
            double angle = 2.0D * Math.PI * i / count;
            double x = caster.getX() + RING_RADIUS * Math.cos(angle);
            double z = caster.getZ() + RING_RADIUS * Math.sin(angle);
            double y = caster.getY();
            e.moveTo(x, y, z, caster.getYRot(), 0.0F);
            if (inheritOwner) {
                if (e instanceof TamableAnimal ta) { ta.setOwnerUUID(caster.getUUID()); }
                if (e instanceof Mob mob) { mob.setPersistenceRequired(); }
            }
            if (!caster.level().addFreshEntity(e)) {
                warnOnce("summon 的 addFreshEntity 返回 false（生成被世界拒绝：" + rl + "），已跳过该只");
                continue;
            }
            spawned++;
            if (lifetime > 0) { PENDING.put(e.getUUID(), new Entry(e, now + lifetime)); }
        }
        LOG.info("[script] summon · {} · 召唤 {} ×{} · 位置 ({}, {}, {}) · {}", caster.getName().getString(),
                rl, spawned, caster.getX(), caster.getY(), caster.getZ(),
                lifetime > 0 ? "存活 " + lifetime + "t" : "永久");
    }

    /** 每 tick 由 GameHooks 调用：空表直返；实体已移除注销；到点 discard + 注销 + INFO；未到点继续。 */
    public static void tick() {
        if (PENDING.isEmpty()) { return; }
        Iterator<Map.Entry<UUID, Entry>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            if (e.entity.isRemoved()) { it.remove(); continue; }
            if (e.entity.level().getGameTime() > e.end) {
                e.entity.discard();
                it.remove();
                LOG.info("[script] summon · {} · 到点消失", e.entity.getName().getString());
            }
        }
    }

    /** 必填 entity：缺失 / 非字符串 / 不可解析 → warnOnce + 返回 null（调用方跳过，不设缺省）。 */
    private static ResourceLocation entityOf(JsonObject args) {
        if (!args.has("entity") || args.get("entity").isJsonNull()) {
            warnOnce("summon 的 args.entity 必填（实体类型 id），已跳过");
            return null;
        }
        String raw;
        try { raw = args.get("entity").getAsString().trim(); }
        catch (RuntimeException e) { warnOnce("summon 的 args.entity 不是字符串，已跳过"); return null; }
        ResourceLocation rl = ResourceLocation.tryParse(raw);
        if (rl == null) { warnOnce("summon 的 args.entity 不是合法资源位置（" + raw + "），已跳过"); return null; }
        return rl;
    }

    /** 缺键 → 缺省 1；<=0 / 非数字 → warnOnce 按缺省 1；>16 夹 16（不告警）。 */
    private static int countOf(JsonObject args) {
        if (!args.has("count") || args.get("count").isJsonNull()) { return DEFAULT_COUNT; }
        int v;
        try { v = args.get("count").getAsInt(); } catch (RuntimeException e) { v = 0; }
        if (v <= 0) { warnOnce("summon 的 args.count <= 0 或不是数字，已按缺省 1 处理"); v = DEFAULT_COUNT; }
        return Math.min(v, MAX_COUNT);
    }

    /** 缺键 → 缺省 0（永久）；<0 / 非数字 → warnOnce 按缺省 0；>72000 夹 72000（不告警）。 */
    private static int lifetimeOf(JsonObject args) {
        if (!args.has("lifetime_ticks") || args.get("lifetime_ticks").isJsonNull()) { return 0; }
        int v;
        try { v = args.get("lifetime_ticks").getAsInt(); } catch (RuntimeException e) { v = -1; }
        if (v < 0) { warnOnce("summon 的 args.lifetime_ticks < 0 或不是数字，已按缺省 0（永久）处理"); v = 0; }
        return Math.min(v, MAX_LIFETIME);
    }

    /** 缺省 true；仅 JSON 布尔 false 算 false。 */
    private static boolean inheritOwnerOf(JsonObject args) {
        if (!args.has("inherit_owner") || args.get("inherit_owner").isJsonNull()) { return true; }
        try {
            return !(args.get("inherit_owner").isJsonPrimitive()
                    && args.get("inherit_owner").getAsJsonPrimitive().isBoolean()
                    && !args.get("inherit_owner").getAsBoolean());
        } catch (RuntimeException e) { return true; }
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
