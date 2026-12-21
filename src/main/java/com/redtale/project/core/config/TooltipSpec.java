package com.redtale.project.core.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** tooltip 文案模板（Q-025）的 L1 纯解析：零 MC、零 IO、零日志。 */
public final class TooltipSpec {
    /** 定位用的相对路径，精确等于这个串才算本文件。 */
    public static final String PATH = "tooltip.json5";

    public record Form(boolean showArmorStats, String damage, String speed, String dps, String breakdown,
                       String affixes, String abilities, String sockets, String gem, String set,
                       String action, String stat, String source) {}

    private static final String[] KEYS = {
        "damage", "speed", "dps", "breakdown", "affixes", "abilities",
        "sockets", "gem", "set", "action", "stat"
    };

    private static final String[] DEFAULTS = {
        "≈ {value} /次{percent}",
        "攻速 {delay} tick · {per_second} 次/秒{held_note}",
        "DPS ≈ {dps}（假想目标 {target}，不含护甲/暴击）",
        "属性 {count} 项：{list}",
        "词条 {count}：{list}",
        "技能 {count}：{list}",
        "孔位 {count}：{list}",
        "宝石 {type} · T{tier}{group}",
        "套装 {name} {worn}/{total}{active}{missing}",
        "动作 {preset}",
        "{name} {value}"
    };

    public static final Form DEFAULT = form(true, DEFAULTS.clone(), "");

    private TooltipSpec() {}

    /** 从整批配置里挑出 PATH 那一个解析；configs 为 null / 无该文件 → DEFAULT 且零告警。 */
    public static Form parse(java.util.List<ConfigFile> configs, java.util.List<String> warnings) {
        if (configs == null) return DEFAULT;
        for (ConfigFile f : configs) {
            if (f == null || !PATH.equals(f.path())) continue;
            JsonObject root = f.root();
            if (root == null || !root.isJsonObject()) {
                warn(warnings, PATH + "：根节点不是对象，已用默认值");
                return form(true, DEFAULTS.clone(), PATH);
            }
            boolean show = true;
            JsonElement se = root.get("show_armor_stats");
            if (se != null && !se.isJsonNull()) {
                if (se.isJsonPrimitive() && se.getAsJsonPrimitive().isBoolean()) show = se.getAsBoolean();
                else warn(warnings, PATH + "：show_armor_stats 不是布尔值（已用 true）");
            }
            String[] vals = DEFAULTS.clone();
            JsonElement fe = root.get("formats");
            if (fe != null && !fe.isJsonNull()) {
                if (fe.isJsonObject()) formats(fe.getAsJsonObject(), vals, warnings);
                else warn(warnings, PATH + "：formats 不是对象，已全用默认模板");
            }
            for (String k : root.keySet())
                if (!k.equals("show_armor_stats") && !k.equals("formats"))
                    warn(warnings, PATH + "：未知键 " + k + "（已忽略）");
            return form(show, vals, PATH);
        }
        return DEFAULT;
    }

    private static void formats(JsonObject obj, String[] vals, java.util.List<String> w) {
        for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
            String k = e.getKey();
            int idx = -1;
            for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(k)) { idx = i; break; }
            if (idx < 0) { warn(w, PATH + "：formats 未知键 " + k + "（已忽略）"); continue; }
            JsonElement el = e.getValue();
            if (el == null || !el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
                warn(w, PATH + "：formats." + k + " 不是字符串（已用默认）");
                continue;
            }
            vals[idx] = el.getAsString();
        }
    }

    private static Form form(boolean show, String[] v, String source) {
        return new Form(show, v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], source);
    }

    /** 单趟替换 {key}；缺键原样保留、按 key 告警一次；value 内含占位符不再二次展开。 */
    public static String render(String template, java.util.Map<String, String> values,
                                java.util.List<String> warnings) {
        if (template == null) return "";
        Map<String, String> v = values == null ? Map.of() : values;
        Set<String> missing = new LinkedHashSet<>();
        StringBuilder out = new StringBuilder(template.length());
        int i = 0;
        while (i < template.length()) {
            int open = template.indexOf('{', i);
            if (open < 0) { out.append(template, i, template.length()); break; }
            out.append(template, i, open);
            int close = template.indexOf('}', open + 1);
            if (close < 0) { out.append(template, open, template.length()); break; }
            String key = template.substring(open + 1, close);
            if (v.containsKey(key) && v.get(key) != null) out.append(v.get(key));
            else {
                out.append(template, open, close + 1);
                missing.add(key);
            }
            i = close + 1;
        }
        for (String k : missing) warn(warnings, "tooltip 占位符缺值：{" + k + "}");
        return out.toString();
    }

    private static void warn(java.util.List<String> w, String msg) { if (w != null) w.add(msg); }
}
