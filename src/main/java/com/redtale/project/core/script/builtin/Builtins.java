package com.redtale.project.core.script.builtin;

import com.redtale.project.core.script.ScriptRegistries;
import com.redtale.project.core.script.TriggerType;

/**
 * 内置原语统一登记处。M0 只放最小集，M1 起按 PLAN §7 的 24 条原语清单补齐。
 */
public final class Builtins {

    private Builtins() {
    }

    public static void registerAll(ScriptRegistries registries) {
        // effects
        registries.register(new MessageEffect());
        registries.register(new ConsoleEffect());
        // M4 的 soul_reap 执行体（R24）：附魔 post_attack → scripted → 本原语
        registries.register(new HealEffect());
        // M5-A 第一条直伤原语（R27）：只给白值，倍率由 DamageLayer 乘（SKILLS §5 红线 1）
        registries.register(new DamageEffect());
        // M5-C 增益类第一条（T-0026）：给目标挂原版状态效果
        registries.register(new BuffEffect());
        // M5-C 直伤第 2 条（R32）：范围白值伤害，圈心 = 受害者脚下（无目标则施法者脚下）
        registries.register(new DamageAoeEffect());
        // M5-C 减益第 1 条（R32）：只吃 HARMFUL 分类的效果，缺省打在受害者身上
        registries.register(new DebuffEffect());
        // M5-C 减益第 2 条（T-0186）：点燃，只延长着火 tick 不结算伤害
        registries.register(new IgniteEffect());
        // M5-C 增益类第 3 条（T-0188）：吸收盾，只挂原版吸收效果不改写吸收值
        registries.register(new ShieldEffect());
        // M5-C 增益类第 4 条（T-0189）：清负面效果，只清 HARMFUL 不动增益
        registries.register(new CleanseEffect());
        // M5-C 减益属性第 4 条（T-0190）：限时属性 modifier，不挂 MobEffect
        registries.register(new WeakenEffect());
        // M5-C 直伤第 4 条（T-0192）：目标血量比例 ≤ threshold 时结算一次白值伤害
        registries.register(new ExecuteEffect());
        // M5-C 直伤第 3 条（T-0193）：按 interval_ticks 周期结算白值伤害，持续 duration_ticks
        registries.register(new DamageOverTimeEffect());
        // M5-C 位移第 1 条（T-0194）：沿视线 raycast 取落点，三检通过后传送施法者自己
        registries.register(new TeleportEffect());
        // M5-C 位移第 2 条（T-0195）：沿视线水平分量前冲 + 上抛，一次性速度冲量
        registries.register(new LeapEffect());
        // M5-C 投射第 2 条（T-0196）：从眼睛沿视线 raycast，命中最近存活实体结算白值伤害
        registries.register(new BeamEffect());
        // M5-C 投射第 3 条（T-0197）：以施法者为中心周期对范围内目标结算白值伤害
        registries.register(new AuraEffect());
        // M5-C 召唤第 1 条（T-0198）：在施法者周围按 count 生成实体，支持归属与限时消失
        registries.register(new SummonEffect());
        // M5-C 召唤第 2 条（T-0199）：脚下放不可见 Marker，踩入触发或到点消失
        registries.register(new TrapEffect());
        // M5-C 表现第 1 条（T-0200）：纯客户端粒子 + 音效，不结算任何数值
        registries.register(new FxEffect());
        // M5-C 控场第 1/2 条（R33）：推离 / 拉向，共用 KnockbackEffect.shove 一份位移实现
        registries.register(new KnockbackEffect());
        registries.register(new PullEffect());
        // M5-C 控场第 3 条（R34）：停 AI 定住（不用 slowness 255，会被速度修正抵消）
        registries.register(new StunEffect());
        // M5-C 位移第 2 条（T-0031）：施法者自己冲出去，不吃击退抗性
        registries.register(new DashEffect());
        // M5-C 投射第 1 条（T-0033）：沿视线射出投射物，只做「射出去」，on_hit 未支持
        registries.register(new ProjectileEffect());
        // M7 L5（R46）：第三条经验来源 primitive —— 技能/附魔脚本给玩家发经验，走同一个 award
        registries.register(new GrantExpEffect());

        // conditions
        registries.register(new AlwaysCondition());
        registries.register(new HealthBelowCondition());
        registries.register(new ChanceCondition());

        // triggers
        registries.register(new ManualTrigger());
        registries.register(new PlayerJoinTrigger());
    }

    /** /redtale fire 与调试用；不接游戏事件。 */
    public record ManualTrigger() implements TriggerType {

        @Override
        public String id() {
            return "manual";
        }

        @Override
        public String description() {
            return "只能由 /redtale fire <脚本id> 触发，用于冒烟测试";
        }

        @Override
        public boolean requiresPlayer() {
            return false;
        }
    }

    /** 玩家登录。M0 的验收触发点。 */
    public record PlayerJoinTrigger() implements TriggerType {

        @Override
        public String id() {
            return "player_join";
        }

        @Override
        public String description() {
            return "玩家进入服务器时触发，带玩家上下文";
        }

        @Override
        public boolean requiresPlayer() {
            return true;
        }
    }
}
