package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** {@code weaken} 原语：挂一条限时 transient 属性 modifier（SKILLS §4 第 21 条，效果包预制第 4 条）。
 * 同目标同 id 覆盖不叠加；不挂原版药水效果、不碰伤害管线；到点移除归 T-0191。
 * 参数：target（缺省 target 受害者，可写 caster）· attribute（必填）· operation · amount（必填，负数=压低）· duration_ticks（缺省 200，1~72000）。 */
public final class WeakenEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");
    private static final int MAX_DURATION = 72000;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Entry> PENDING = new ConcurrentHashMap<>();
    private record Entry(LivingEntity who, Holder<Attribute> holder, ResourceLocation modId, long until) {}

    @Override public String id() { return "weaken"; }

    @Override public String description() {
        return "args.target：target（缺省，本次受害者）| caster；args.attribute：属性 id（必填，如 minecraft:movement_speed）；"
                + "args.operation：addition（缺省）/ multiply_base / multiply_total；args.amount：数值（必填，负数 = 压低）；"
                + "args.duration_ticks：时长 tick（缺省 200，1~72000）（到点移除归 T-0191）";
    }

    @Override public void run(ScriptContext ctx, JsonObject args) {
        Entity picked = pick(ctx, args);
        if (!(picked instanceof LivingEntity who) || !who.isAlive()) { warnOnce("weaken 没有可用目标"); return; }
        String raw = attrId(args);
        if (raw == null) { warnOnce("weaken 的 attribute 不是字符串，已跳过"); return; }
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) { warnOnce("weaken 的 attribute 不是合法 id：" + raw); return; }
        Holder<Attribute> holder = BuiltInRegistries.ATTRIBUTE.getHolder(id).orElse(null);
        if (holder == null) { warnOnce("weaken 找不到属性：" + id); return; }
        AttributeModifier.Operation op = operationOf(args);
        if (!args.has("amount")) { warnOnce("weaken 缺 amount 参数"); return; }
        double amount;
        try { amount = args.get("amount").getAsDouble(); }
        catch (RuntimeException e) { warnOnce("weaken 的 amount 不是数字，已跳过"); return; }
        if (amount == 0.0D) { warnOnce("weaken 的 amount 为 0，已跳过"); return; }
        int ticks = intOf(args, "duration_ticks", 200);
        if (ticks <= 0) { warnOnce("weaken 的 duration_ticks <= 0，已跳过"); return; }
        if (ticks > MAX_DURATION) {
            warnOnce("weaken 的 duration_ticks 超过上限 72000，已按 72000 处理");
            ticks = MAX_DURATION;
        }
        AttributeInstance inst = who.getAttribute(holder);
        if (inst == null) { warnOnce("weaken 目标没有该属性：" + id); return; }
        ResourceLocation modId = ResourceLocation.fromNamespaceAndPath("redtale_project",
                "skill/weaken/" + who.getId());
        inst.removeModifier(modId);
        inst.addTransientModifier(new AttributeModifier(modId, amount, op));
        PENDING.put(who.getUUID(), new Entry(who, holder, modId, who.level().getGameTime() + ticks));
        LOG.info("[script] weaken · {} 属性 {} {}（{}）{}t", who.getName().getString(), id, amount, op, ticks);
    }

    public static void tick() {
        if (PENDING.isEmpty()) { return; }
        Iterator<Map.Entry<UUID, Entry>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            LivingEntity who = e.who();
            if (who.isRemoved() || !who.isAlive()) { it.remove(); continue; }
            if (who.level().getGameTime() < e.until()) { continue; }
            it.remove();
            AttributeInstance a = who.getAttribute(e.holder());
            if (a != null) { a.removeModifier(e.modId()); }
            LOG.info("[script] weaken 到点恢复 · {} 属性 {}", who.getName().getString(),
                    e.holder().unwrapKey().map(k -> k.location().toString()).orElse("?"));
        }
    }

    /** 与 DebuffEffect#pick 同口径：缺省受害者，显式 caster 才打施法者，null 回落 caster。 */
    private static Entity pick(ScriptContext ctx, JsonObject args) {
        String which = "target";
        if (args.has("target")) {
            try { which = args.get("target").getAsString(); }
            catch (RuntimeException e) { warnOnce("weaken 的 args.target 不是字符串，按缺省 target 处理"); which = "target"; }
        }
        if (!"caster".equals(which)) {
            Entity victim = ctx.target();
            if (victim != null) { return victim; }
        }
        if (ctx.hasPlayer()) { return ctx.player(); }
        Object attacker = ctx.vars().get("attacker");
        return attacker instanceof Entity e ? e : null;
    }

    private static String attrId(JsonObject args) {
        if (!args.has("attribute") || !args.get("attribute").isJsonPrimitive()
                || !args.getAsJsonPrimitive("attribute").isString()) { return null; }
        String s = args.get("attribute").getAsString().trim();
        return s.isEmpty() ? null : s;
    }

    private static AttributeModifier.Operation operationOf(JsonObject args) {
        String raw = "addition";
        if (args.has("operation")) {
            try { raw = args.get("operation").getAsString(); }
            catch (RuntimeException e) { warnOnce("weaken 的 operation 不是字符串，按缺省 addition 处理"); raw = "addition"; }
        }
        return switch (raw) {
            case "multiply_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case "multiply_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            case "addition" -> AttributeModifier.Operation.ADD_VALUE;
            default -> {
                warnOnce("weaken 的 operation 只能是 addition / multiply_base / multiply_total，按缺省 addition 处理");
                yield AttributeModifier.Operation.ADD_VALUE;
            }
        };
    }

    private static int intOf(JsonObject args, String key, int def) {
        if (!args.has(key)) { return def; }
        try { return args.get(key).getAsInt(); }
        catch (RuntimeException e) { warnOnce("weaken 的 duration_ticks 不是整数，按缺省 200 处理"); return def; }
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) { LOG.warn(message); }
    }
}
