# tooltip 配置（tooltip.json5）设计

2026-12-21 Aki 拍板（Q-025 关闭）：护甲/饰品 tooltip 补属性行；文案改成 JSON5 文件可编辑，热重载。

## 1. 文件位置

`config/redtale_project/tooltip.json5`（与 `display.json5` 同目录）。

## 2. 分工

- `display.json5`：开关 `show_dps` / `show_attribute_breakdown` / `assume_target`。
- `tooltip.json5`：文案模板 + `show_armor_stats`。不重复放开关。

## 3. schema

```json5
{
  show_armor_stats: true,
  formats: {
    damage:    "≈ {value} /次{percent}",
    speed:     "攻速 {delay} tick · {per_second} 次/秒{held_note}",
    dps:       "DPS ≈ {dps}（假想目标 {target}，不含护甲/暴击）",
    breakdown: "属性 {count} 项：{list}",
    affixes:   "词条 {count}：{list}",
    abilities: "技能 {count}：{list}",
    sockets:   "孔位 {count}：{list}",
    gem:       "宝石 {type} · T{tier}{group}",
    set:       "套装 {name} {worn}/{total}{active}{missing}",
    action:    "动作 {preset}",
    stat:      "{name} {value}"
  }
}
```

规则：
- 缺文件或缺键：用默认模板（上表）。
- 模板写空串：不显示该行。
- `formats` 未知键：告警并忽略。
- 未知占位符 `{xxx}`：原样保留并告警。
- `show_armor_stats` 缺省 true。

## 4. 占位符

| 行 | 占位符 | 值 |
|---|---|---|
| damage | value, percent | 单次伤害；百分比明细（含括号，无则空串） |
| speed | delay, per_second, held_note | tick；次/秒；未持有提示（持有则空串） |
| dps | dps, target | 每秒伤害；assume_target |
| breakdown | count, list | 属性项数；明细 |
| affixes | count, list | 词条数；id 列表 |
| abilities | count, list | 技能数；id 列表 |
| sockets | count, list | 孔数；孔位列表 |
| gem | type, tier, group | 类型；T 档；组后缀（无则空串） |
| set | name, worn, total, active, missing | 套装名；已穿；总数；生效档后缀；缺失后缀 |
| action | preset | weapon_attributes id |
| stat | name, value | 属性中文名；带符号数值 |

## 5. L1 解析器接口（T-0185，S8）

新建类：包 `com.redtale.project.core.config`，类名 `TooltipSpec`（新建，卡 T-0185）。
纯解析：零 MC import、零 IO、零日志。

```java
public final class TooltipSpec {
    public static final String PATH = "tooltip.json5";
    public record Form(boolean showArmorStats, String damage, String speed, String dps, String breakdown,
                       String affixes, String abilities, String sockets, String gem, String set,
                       String action, String stat, String source) {}
    public static final Form DEFAULT = ...;
    public static Form parse(java.util.List<ConfigFile> configs, java.util.List<String> warnings);
    public static String render(String template, java.util.Map<String, String> values);
}
```

`render`：把 `{key}` 替换为 `values.get(key)`；缺键原样保留。

## 6. 护甲属性行（Q-025 改 B）

`show_armor_stats=true` 时，护甲与饰品按 `stat` 模板逐条列属性 modifier（`name` 中文名，`value` 走 `StatFormat.signed`）；武器保持 D20 原有行。

## 7. 接线（下一张，S7）

`RedtaleCore` 读 `TooltipSpec.parse`；`ContentTooltip.lines` 用模板渲染；`/redtale reload` 生效。

## 8. 客户端同步（R219 / T-0204 落地）

- tooltip 在**客户端**渲染（`ItemTooltipHook`），而模板来自服务端配置 ⇒ 必须有服务端→客户端通道，否则客户端永远用 `DEFAULT`（改文件 + reload 真机不变）。
- `core/net/TooltipSync.java`：单向 payload `redtale_project:tooltip_form`（13 个字段 = `Form` 全量），登录时推一次 + 每次 `RedtaleCore.reload` 末尾广播；客户端存 `volatile Form client`，`ContentTooltip` 读 `TooltipSync.form()`（client 优先，缺省回落本地）。
- 同理，客户端没有 `config/redtale_project/` ⇒ `contentItems()` 在客户端恒空；凡依赖 `ItemContent` 的 tooltip 行（`孔位` / `套装` / `宝石`）需要内容视图同步（T-0205）。护甲属性行不依赖 content：判据是 `ItemStack#getItem() instanceof ArmorItem` 的装备槽。
