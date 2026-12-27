package com.redtale.project.core;

import com.redtale.project.core.attr.AttackSpeedRules;
import com.redtale.project.core.config.ConfigDiff;
import com.redtale.project.core.config.ConfigFile;
import com.redtale.project.core.config.ConfigStore;
import com.redtale.project.core.config.DisplaySpec;
import com.redtale.project.core.damage.DamageTrace;
import com.redtale.project.core.math.DamageRules;
import com.redtale.project.core.script.ScriptContext;
import com.redtale.project.core.script.ScriptEngine;
import com.redtale.project.core.script.ScriptRegistries;
import com.redtale.project.core.script.builtin.Builtins;
import com.redtale.project.items.WeaponAttributesGenerator;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 运行期单例：持有三张原语注册表、配置目录与脚本执行器。
 *
 * <p>原语注册表在构造期一次性建好（启动期冻结），之后 reload 只换**数据**
 * （脚本列表），不动注册表 —— 这正是 PLAN §9 的热更新边界。
 */
public final class RedtaleCore {

    private static final Logger LOG = LoggerFactory.getLogger("RedtaleProject");

    private static final RedtaleCore INSTANCE = new RedtaleCore();

    private final ScriptRegistries registries = new ScriptRegistries();
    private final ConfigStore config;
    private final ScriptEngine engine;

    private boolean active;
    private String lastError = "";
    private List<String> lastErrorLines = List.of();

    /** 攻速来源表（D18）。volatile：mixin 在游戏线程读，reload 在命令线程写。 */
    private volatile AttackSpeedRules attackSpeedRules = AttackSpeedRules.DEFAULT;
    /** 伤害闸门 + 异常保护（D16）。 */
    private volatile DamageRules damageRules = DamageRules.DEFAULT;
    /** 近战暴击入口（M2）。 */
    private volatile com.redtale.project.core.damage.CritRules critRules =
            com.redtale.project.core.damage.CritRules.DEFAULT;
    /** 全部内容定义（M2：装备）。不可变快照，reload 整份换掉。 */
    private volatile com.redtale.project.items.ItemContentRegistry contentItems =
            com.redtale.project.items.ItemContentRegistry.EMPTY;
    /** 词条定义（D22，R11）：{@code affixes/*.json5} 的解析结果。 */
    private volatile java.util.Map<String, com.redtale.project.items.AffixPools.Def> affixDefs = java.util.Map.of();
    /** 词条池（D22，R11）：{@code affix_pools/*.json5} 的解析结果。 */
    private volatile java.util.Map<String, com.redtale.project.items.AffixPools.Pool> affixPools = java.util.Map.of();
    /** 套装定义（M3，{@code sets/*.json5}）。与内容分开存：套装是「玩家穿了一组」的派生态，不是物品属性。 */
    private volatile java.util.Map<String, com.redtale.project.items.SetSpec.Definition> sets = java.util.Map.of();
    /** 技能定义（M5-A，{@code skills/*.json5}）。快照整份换掉；执行在 SkillEngine（冷却表 T-0022 落地后接）。 */
    private volatile com.redtale.project.core.skill.SkillRegistry skills = com.redtale.project.core.skill.SkillRegistry.EMPTY;
    /** 怪物定义（M6 第二层，{@code mobs/*.json5}）。只到「快照」为止：EntityType 注册与刷怪替换在后面几步。 */
    private volatile com.redtale.project.mobs.MobRegistry mobs = com.redtale.project.mobs.MobRegistry.EMPTY;
    /** 掉落表（M6 第四层，{@code drops/*.json5}）。与物品/技能同样存裸 map：id 是裸名，不带命名空间。 */
    private volatile java.util.Map<String, com.redtale.project.mobs.DropSpec.Definition> drops = java.util.Map.of();
    /** 刷怪规则快照（D26 / M6 第二层，{@code spawn_rules/*.json5}）。已按 priority 降序 + id 升序排好。 */
    private volatile com.redtale.project.mobs.SpawnRegistry spawnRules = com.redtale.project.mobs.SpawnRegistry.EMPTY;
    /** 等级 / 职业快照（M7 第二层，{@code levels/*.json5} + {@code jobs/*.json5}）。属性键已过 80 条表校验并归一。 */
    private volatile com.redtale.project.core.progression.ProgressRegistry progress =
            com.redtale.project.core.progression.ProgressRegistry.EMPTY;
    /** 经验面全局规则（M7，{@code progression.json5}）。 */
    private volatile com.redtale.project.core.progression.ProgressRules progressRules =
            com.redtale.project.core.progression.ProgressRules.DEFAULT;
    /**
     * 技能树快照（M7 · D25 第二层，{@code skill_trees/*.json5}）。
     * classes 已对齐 {@code jobs/}、{@code unlock_skill} 已对齐 {@code skills/}、属性键已归一成全名。
     * L3 的点数判定与下发只读这一份，不要自己再解析一遍（R36-a / R47-b）。
     */
    private volatile com.redtale.project.core.progression.SkillTreeRegistry skillTrees =
            com.redtale.project.core.progression.SkillTreeRegistry.EMPTY;
    /**
     * 专业快照（D24 第二层，{@code professions/*.json5}）。属性键已过 80 条表校验并归一，
     * 与 {@code jobs/} 的 id 重叠已告警。L3 的存档与事件只读这一份，不要再解析一遍。
     */
    private volatile com.redtale.project.core.progression.ProfessionRegistry professions =
            com.redtale.project.core.progression.ProfessionRegistry.EMPTY;
    /** 技能执行器（M5-A）：持有冷却表。**跨 reload 存活**（reload 清冷却 = 免费刷技能）。 */
    private final com.redtale.project.core.skill.SkillEngine skillEngine = new com.redtale.project.core.skill.SkillEngine();
    /**
     * 显示口径（D20 / Q-023 默认 A，{@code display.json5}）。
     * 只被 tooltip 读：DPS 行 / 属性明细行开不开。**不参与结算**（D20「显示与结算同一个 settle」）。
     */
    private volatile DisplaySpec.Settings display = DisplaySpec.DEFAULT;
    /** tooltip 文案模板（C143 / Q-025，{@code tooltip.json5}）。只被 tooltip 读，不参与结算。 */
    private volatile com.redtale.project.core.config.TooltipSpec.Form tooltip = com.redtale.project.core.config.TooltipSpec.DEFAULT;
    /** 最近一次 reload 的非致命告警（配置写歪了但被默认值兜住）。 */
    private volatile List<String> configWarnings = List.of();
    /** 最近一次成功 reload 时的配置快照；只用于跨 reload 变更摘要，不参与结算。 */
    private volatile java.util.Map<String, Long> lastConfigMtimes = java.util.Map.of();

    private RedtaleCore() {
        Builtins.registerAll(registries);
        this.config = new ConfigStore(FMLPaths.CONFIGDIR.get());
        this.engine = new ScriptEngine(registries, LOG);
    }

    public static RedtaleCore get() {
        return INSTANCE;
    }

    public ScriptRegistries registries() {
        return registries;
    }

    public ConfigStore config() {
        return config;
    }

    public ScriptEngine engine() {
        return engine;
    }

    /** 攻速来源表（D18）。mixin 与 {@code /redtale attr} 读同一份。 */
    public AttackSpeedRules attackSpeedRules() {
        return attackSpeedRules;
    }

    /** 伤害闸门 + 异常保护（D16）。 */
    public DamageRules damageRules() {
        return damageRules;
    }

    /** 近战暴击入口（M2）：{@code crit.json5} 的解析结果。 */
    public com.redtale.project.core.damage.CritRules critRules() {
        return critRules;
    }

    /** 全部内容定义（M2 装备）。 */
    public com.redtale.project.items.ItemContentRegistry contentItems() {
        return contentItems;
    }

    /** 词条定义表（D22）。为空 = 没配词条，装备不带词条。 */
    public java.util.Map<String, com.redtale.project.items.AffixPools.Def> affixDefs() {
        return affixDefs;
    }

    /** 词条池（D22）。{@code applies_to} 命中基底才会被 roll。 */
    /** 套装定义（M3）。reload 整份换掉；件数结算见 {@code items.SetBonus}。 */
    public java.util.Map<String, com.redtale.project.items.SetSpec.Definition> sets() {
        return sets;
    }

    public java.util.Map<String, com.redtale.project.items.AffixPools.Pool> affixPools() {
        return affixPools;
    }

    /** 技能执行器（M5-A）：{@code /redtale skill cast} 与 M6 怪物 AI 共用同一个冷却表。 */
    public com.redtale.project.core.skill.SkillEngine skillEngine() {
        return skillEngine;
    }

    /** 技能定义（M5-A）。为空 = 没有技能内容，命令与怪物 AI 都拿不到东西。 */
    public com.redtale.project.core.skill.SkillRegistry skills() {
        return skills;
    }

    /** 怪物定义（M6）。为空 = 没有怪物内容；刷怪替换未接，现阶段只有命令与校验读它。 */
    public com.redtale.project.mobs.MobRegistry mobs() {
        return mobs;
    }

    /** 掉落表（M6 第四层）。键是 {@code drops/*.json5} 里的裸 {@code id}（不补命名空间）。 */
    public java.util.Map<String, com.redtale.project.mobs.DropSpec.Definition> drops() {
        return drops;
    }

    /** 刷怪规则快照（D26 / M6 第二层）。执行层 L3 只读这一份，不要自己再解析一遍配置。 */
    public com.redtale.project.mobs.SpawnRegistry spawnRules() {
        return spawnRules;
    }

    /** 等级 / 职业快照（M7 第二层）。属性键已归一成全名，命令与服务层只读这一份。 */
    public com.redtale.project.core.progression.ProgressRegistry progress() {
        return progress;
    }

    /** 经验面全局规则（M7）。 */
    public com.redtale.project.core.progression.ProgressRules progressRules() {
        return progressRules;
    }

    /** 技能树快照（D25 / M7 第二层）。为空 = 没有技能树内容，`/redtale tree` 与 L3 判定都无内容可做。 */
    public com.redtale.project.core.progression.SkillTreeRegistry skillTrees() {
        return skillTrees;
    }

    /** 专业快照（D24 第二层）。属性键已归一成全名；为空 = 没有专业内容，L3/L4 都无内容可做。 */
    public com.redtale.project.core.progression.ProfessionRegistry professions() {
        return professions;
    }

    /** 显示口径（D20 / Q-023 默认 A）。tooltip 唯一的开关来源；空文件时是 {@code DisplaySpec.DEFAULT}。 */
    public DisplaySpec.Settings display() {
        return display;
    }

    /** tooltip 文案模板（C143 / Q-025）。缺文件时是 {@code TooltipSpec.DEFAULT}；热更新走 reload。 */
    public com.redtale.project.core.config.TooltipSpec.Form tooltip() {
        return tooltip;
    }

    /** 最近一次 reload 的非致命告警。 */
    public List<String> configWarnings() {
        return configWarnings;
    }

    /** 供事件钩子调用：按 trigger 分发脚本。 */
    public void fire(String triggerId, ScriptContext ctx) {
        if (!active) {
            return;
        }
        engine.fire(triggerId, ctx);
    }

    /**
     * 重载全部配置。
     *
     * <p>两种失败分开处理：
     * <ul>
     *   <li><b>文件语法错误</b> —— 读取阶段就中断，整个 reload 不生效，上一份配置继续跑。</li>
     *   <li><b>单条脚本语义错误</b>（未知 trigger/effect、缺字段…）—— 只跳过那一条，
     *       其余照常生效，错误一次性全报。</li>
     * </ul>
     * 线上改配置写漏一个逗号不该让整套脚本停摆，也不该静默。
     */
    public ReloadResult reload() {
        return reload(false);
    }

    /**
     * 同上。
     *
     * @param allowResourceReload 只有「管理员显式敲 {@code /redtale reload}」才传 {@code true}：
     *        改写出来的资源级内容（tag / 附魔 JSON / 武器动作）必须靠 {@code reloadResources} 才会进内存，
     *        而包早就选中 → 旧逻辑直接返回不重载（R39 实测的 D14 漏点）。
     *        开服起步那次不传，避免启动期白白多加载一遍数据包。
     */
    public ReloadResult reload(boolean allowResourceReload) {
        try {
            config.ensureDefaults();
            List<ConfigFile> all = config.loadAll();

            // 数值规则先解析（D16/D18）：语法错误已在 loadAll 阶段整体回滚，
            // 这里只处理「字段写歪」这类可由默认值兜住的问题 —— 记告警，不中断。
            List<String> warnings = new ArrayList<>();
            attackSpeedRules = AttackSpeedRules.parse(find(all, "attack_speed.json5"), warnings);
            damageRules = DamageRules.parse(find(all, "damage.json5"), warnings);
            critRules = com.redtale.project.core.damage.CritRules.parse(find(all, "crit.json5"), warnings);
            // 显示口径（D20 / Q-023 默认 A）：纯开关，解析完就冻着，tooltip 每帧读这份快照
            display = DisplaySpec.parse(all, warnings);
            // tooltip 文案模板（C143）：纯解析，与 display 同批；缺文件即全默认
            tooltip = com.redtale.project.core.config.TooltipSpec.parse(all, warnings);
            // 占位符写歪了在 reload 期报一次（渲染每帧跑，热路径不告警）
            com.redtale.project.core.config.TooltipSpec.validate(tooltip, warnings);
            contentItems = com.redtale.project.items.ItemContentRegistry.load(all, warnings);
            // 词条（D22）：定义与池都走同一份配置列表，解析失败只告警不中断（R1-a）
            affixDefs = com.redtale.project.items.AffixPools.parseDefs(all, warnings);
            affixPools = com.redtale.project.items.AffixPools.parsePools(all, warnings);
            // 套装（M3）：同样是纯解析，失败只告警；下发在 SetBonus（件数变化时重算）
            sets = com.redtale.project.items.SetSpec.parseAll(all, warnings);
            // 技能（M5-A）：解析层不校验原语是否存在（那需要启动期注册表），交给执行期与 /redtale validate
            skills = com.redtale.project.core.skill.SkillRegistry.load(all, warnings);
            // 怪物（M6）：解析层不校验「装备 id / 技能 id 是否存在」—— 那要等快照与内容都就位，
            // 交给执行期与 /redtale mob check（S8 卡 T-0032）
            mobs = com.redtale.project.mobs.MobRegistry.load(all, warnings);
            // 刷怪规则（D26 / M6 第二层）：必须排在 mobs 之后 —— 交叉校验要查「mob 是否存在」。
            // 悬空引用只告警不删规则（SPAWN-RULES §9），执行层 L3 见悬空直接不拦（§8 红线 5）
            spawnRules = com.redtale.project.mobs.SpawnRegistry.load(all, mobs, warnings);
            // 刷怪替换开关（M6 收口，R53）：运行期状态落盘在 spawn.json5 —— 不接这一行，
            // `replace off` 重启后自动回到「开」，运营以为关了其实没关。
            com.redtale.project.mobs.SpawnSettings spawnSettings =
                    com.redtale.project.mobs.SpawnSettings.parse(find(all, "spawn.json5"), warnings);
            com.redtale.project.mobs.SpawnReplacer.get().applySettings(spawnSettings);
            LOG.info("刷怪替换：{}（{}）", spawnSettings.describe(), spawnSettings.replaceEnabled()
                    ? "自然刷怪命中规则时替换为自建怪"
                    : "只观测不拦截（spawn replace on 可开）");
            // 掉落表（M6 第四层）：纯解析，id 存在性 / 物品存在性归 mob check 与掉落事件（本层不判）
            drops = com.redtale.project.mobs.DropSpec.parse(all, warnings);
            // 等级 / 职业（M7 第二层）：解析层不认属性表，这一层做 80 条校验 + 键归一，
            // 坏键丢弃并告警（PROGRESSION §8 红线 3）。累加与下发在 L4，不在这里。
            progress = com.redtale.project.core.progression.ProgressRegistry.load(all, warnings);
            // 专业（D24 第二层）：**必须排在 progress 之后** —— id 重叠检查要拿 jobs/ 的现成事实比对。
            // 属性键在这一层归一成全名（同 SkillTreeRegistry，否则 L4 下发时裸 path 会被补成 minecraft:）
            professions = com.redtale.project.core.progression.ProfessionRegistry.load(all, progress, warnings);
            progressRules = com.redtale.project.core.progression.ProgressRules.parse(find(all, "progression.json5"), warnings);
            // 技能树（D25 / M7 第二层）：**必须排在 progress 与 skills 之后** —— classes 要对齐 jobs/、
            // unlock_skill 要对齐 skills/，两者任一还是 EMPTY 时每棵树都会被判悬空（R47-a 的同一纪律）。
            skillTrees = com.redtale.project.core.progression.SkillTreeRegistry.load(all, progress, skills, warnings);
            net.minecraft.server.MinecraftServer srv = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            int written = 0;
            if (srv != null) { written += WeaponAttributesGenerator.generateAll(srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project"), all, contentItems.all(), warnings); } else { LOG.warn("weapon_attributes 生成跳过：当前没有服务端实例"); }
            // M4 / D32 的 L1→L0：把 enchantments/*.json5 写成真·原版 Enchantment JSON。
            // 与 weapon_attributes 同一个数据包根，靠 PackEnabler 一次选中一次重载。
            if (srv != null) { written += com.redtale.project.enchants.EnchantmentGenerator.generateAll(srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project"), all, warnings); } else { LOG.warn("enchantments 生成跳过：当前没有服务端实例"); }
            // R23：14 基底不在原版 #minecraft:enchantable/* 里 → /enchant 报 cannot support（R22 实测）。
            // 这里往原版 tag 里**追加**（replace:false），并给缺失的自家 exclusive_set tag 补空文件。
            if (srv != null) { written += com.redtale.project.enchants.EnchantableTags.generateAll(srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project"), all, warnings); } else { LOG.warn("enchantable tag 生成跳过：当前没有服务端实例"); }
            // R27 / T-0020：不写这三条原版可获取性 tag，附魔台刷不出、村民不卖、战利品不掉（V4 卡在这）
            if (srv != null) { written += com.redtale.project.enchants.EnchantObtainTags.generateAll(srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project"), all, warnings); } else { LOG.warn("obtain tag 生成跳过：当前没有服务端实例"); }
            // R39 / M6：配置里 undead:true 的原型追加进 #minecraft:undead —— undead_damage 条件乘区只看这张 tag，
            // 自建 EntityType 不在原版 tag 里就永远吃不到（现象是「伤害不涨」，无报错）。
            if (srv != null) { written += com.redtale.project.mobs.MobEntityTags.generateAll(srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("redtale_project"), mobs.all(), warnings); } else { LOG.warn("mob undead tag 生成跳过：当前没有服务端实例"); }
            // R8-1：写出来的包必须被选中 + 重载才会进注册表，否则要等重启（R7 实测）
            if (srv != null) { LOG.info("生成数据包状态：{}（本次写出 {} 个文件）", com.redtale.project.core.datapack.PackEnabler.ensureEnabled(srv, "redtale_project", warnings, allowResourceReload && written > 0), written); }
            configWarnings = List.copyOf(warnings);
            // 观测数据跟着配置一起换代：上一份规则的命中率不该算进这一份
            DamageTrace.reset();
            com.redtale.project.core.damage.CritLayer.reset();
            for (String w : warnings) {
                LOG.warn("配置告警：{}", w);
            }

            // 套装跟着配置换代：在线玩家的件数签名要作废并重算（否则改 sets/ 后不生效）
            if (srv != null) {
                for (net.minecraft.server.level.ServerPlayer p : srv.getPlayerList().getPlayers()) {
                    com.redtale.project.items.SetBonus.clear(p);
                    com.redtale.project.items.SetBonus.apply(p);
                }
            }
            // 等级/职业跟着配置换代：曲线与按级属性立即生效，在线玩家重算（total_exp 不动，PROGRESSION §7）
            if (srv != null) {
                LOG.info("进度重算：{} 名在线玩家", com.redtale.project.core.progression.ProgressService.applyAll(srv));
            }

            ScriptEngine.Outcome outcome = engine.load(ConfigStore.ofDirectory(all, "scripts"));
            config.writeReadme(registries);
            active = true;
            // C143 / R219：文案模板换代后推给在线客户端 ——
            // 不然「改文件 + reload 即刻生效」在真机上不成立（客户端没有服务器 config/）
            com.redtale.project.core.net.TooltipSync.broadcast(srv);
            com.redtale.project.core.net.ContentSync.broadcast(srv);

            String tail = warnings.isEmpty() ? "" : "，" + warnings.size() + " 条告警";
            if (outcome.clean()) {
                lastError = "";
                lastErrorLines = List.of();
                LOG.info("配置重载完成：{} 条脚本，{} 个文件，{} 件装备内容，{}，{} 张掉落表，{}，{}，{}，{}，{}。攻速：{}",
                        outcome.loaded(), all.size(), contentItems.size(), skills.describe(),
                        drops.size(), mobs.describe(), spawnRules.describe(), progress.describe(),
                        skillTrees.describe(), professions.describe(), attackSpeedRules.describe());
                // D14 变更摘要：与上次成功 reload 的快照差分。只在显式 reload 打印——
                // 启动期首快照为空会得到全 added 的噪声；成功后无论哪条路径都推进快照。
                java.util.Map<String, Long> snapshot = config.mtimes();
                ConfigDiff.Report diff = ConfigDiff.between(lastConfigMtimes, snapshot);
                if (allowResourceReload) {
                    LOG.info("配置变更：{}", ConfigDiff.describe(diff));
                }
                lastConfigMtimes = snapshot;
                return new ReloadResult(true,
                        "已载入 " + outcome.loaded() + " 条脚本 + " + contentItems.size()
                                + " 件装备内容 + " + skills.size() + " 条技能 + " + mobs.size()
                                + " 只怪物 + " + drops.size() + " 张掉落表 + " + spawnRules.size() + " 条刷怪规则"
                                + " + " + progress.size()
                                + " 条等级定义 + " + skillTrees.size() + " 棵技能树"
                                + " + " + professions.size() + " 个专业"
                                + "（" + all.size() + " 份配置文件）" + tail,
                        List.of());
            }

            lastErrorLines = outcome.errors();
            lastError = "有 " + outcome.errors().size() + " 处错误被跳过";
            LOG.error("脚本配置有 {} 处错误，已跳过（仍生效 {} 条）：\n{}",
                    outcome.errors().size(), outcome.loaded(), String.join("\n", outcome.errors()));
            return new ReloadResult(false,
                    "已载入 " + outcome.loaded() + " 条脚本，另有 " + outcome.errors().size()
                            + " 处错误被跳过" + tail,
                    lastErrorLines);
        } catch (ConfigStore.ConfigException e) {
            lastError = String.valueOf(e.getMessage());
            lastErrorLines = List.of(lastError);
            LOG.error("配置文件解析失败（当前仍在用上一份配置）：{}", lastError);
            return new ReloadResult(false, "配置文件解析失败" + (active ? "（仍在使用上一份配置）" : "（没有可用配置）"),
                    lastErrorLines);
        } catch (Exception e) {
            lastError = String.valueOf(e.getMessage());
            lastErrorLines = List.of(lastError);
            LOG.error("配置重载失败", e);
            return new ReloadResult(false, "配置重载失败：" + lastError, lastErrorLines);
        }
    }

    public boolean ready() {
        return active;
    }

    /** 按相对路径取一份配置（{@code attack_speed.json5} 这类单文件配置用）；没有则返回 null。 */
    private static com.google.gson.JsonObject find(List<ConfigFile> all, String path) {
        for (ConfigFile file : all) {
            if (file.path().equalsIgnoreCase(path)) {
                return file.root();
            }
        }
        return null;
    }

    public String lastError() {
        return lastError;
    }

    public List<String> lastErrorLines() {
        return lastErrorLines;
    }

    public record ReloadResult(boolean ok, String summary, List<String> errors) {
    }
}
