package com.redtale.project.core.script.builtin;

import com.google.gson.JsonObject;
import com.redtale.project.core.script.EffectType;
import com.redtale.project.core.script.ScriptContext;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code cleanse} 原语：清掉活身上的负面状态效果（SKILLS §4 第 18 条，效果包预制线第 3 条）。
 *
 * <p>只清有害类别的活动效果，正面与中性效果一律不动；
 * 不整批清光（会连增益一起清）。
 *
 * <p>参数：{@code target}（缺省 caster，可写 target = 本次受害者）· {@code max_count}
 * （缺省 0 = 全清，负数/非整数按 0，上限 32）。告警按文案去重只打一次。
 */
public final class CleanseEffect implements EffectType {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject/Script");

    /** 单次最多清除条数。 */
    private static final int MAX_COUNT = 32;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override
    public String id() {
        return "cleanse";
    }

    @Override
    public String description() {
        return "args.target：caster（缺省）| target；args.max_count：最多清几条负面效果（缺省 0 = 全清，上限 32）";
    }

    @Override
    public void run(ScriptContext ctx, JsonObject args) {
        Entity picked = pick(ctx, args);
        if (!(picked instanceof LivingEntity who) || !who.isAlive()) {
            warnOnce("cleanse 没有可用目标");
            return;
        }
        int maxCount = 0;
        if (args.has("max_count")) {
            try {
                maxCount = args.get("max_count").getAsInt();
            } catch (RuntimeException e) {
                warnOnce("cleanse 的 max_count 不是整数，按缺省 0（全清）处理");
                maxCount = 0;
            }
        }
        if (maxCount < 0) {
            warnOnce("cleanse 的 max_count 为负，按缺省 0（全清）处理");
            maxCount = 0;
        }
        if (maxCount > MAX_COUNT) {
            warnOnce("cleanse 的 max_count 超过上限 32，已按 32 处理");
            maxCount = MAX_COUNT;
        }
        List<Holder<MobEffect>> harmful = new ArrayList<>();
        for (MobEffectInstance inst : who.getActiveEffects()) {
            if (inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                harmful.add(inst.getEffect());
            }
        }
        if (maxCount > 0 && harmful.size() > maxCount) {
            harmful = new ArrayList<>(harmful.subList(0, maxCount));
        }
        int removed = 0;
        for (Holder<MobEffect> holder : harmful) {
            if (who.removeEffect(holder)) {
                removed++;
            }
        }
        LOG.info("[script] cleanse · {} 未清除（{} 条 HARMFUL 活动效果，max_count={}）",
                who.getName().getString(), removed, maxCount);
    }

    /** 与 {@link BuffEffect#run} 同口径：显式 target 打受害者，其余一律回落施法者。 */
    private static Entity pick(ScriptContext ctx, JsonObject args) {
        String which = "caster";
        if (args.has("target")) {
            try {
                which = args.get("target").getAsString();
            } catch (RuntimeException e) {
                warnOnce("cleanse 的 args.target 不是字符串，按缺省 caster 处理");
                which = "caster";
            }
        }
        if ("target".equals(which)) {
            Entity victim = ctx.target();
            if (victim != null) {
                return victim;
            }
        }
        if (ctx.hasPlayer()) {
            return ctx.player();
        }
        // 生物施法者（附魔挂在怪物武器上时）：ScriptedEnchantmentEffect 把 item.owner() 放这里
        Object attacker = ctx.vars().get("attacker");
        return attacker instanceof Entity e ? e : null;
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) {
            LOG.warn(message);
        }
    }
}
