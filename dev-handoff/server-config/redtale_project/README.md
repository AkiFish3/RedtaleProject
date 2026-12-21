# redtale_project 配置说明

> 本文件由模组在每次 `/redtale reload` 时生成，手改会被覆盖。

## 目录结构

| 路径 | 内容 | 可否热重载 |
|---|---|---|
| `scripts/*.json5` | 脚本：trigger + conditions + effects | 可以 |
| `items/*.json5` | 装备内容：基底 + 属性数值 + 耐久 + 武器动作（白板化 D21） | 可以 |
| `attack_speed.json5` | 攻速来源表（急迫每级、效果映射、饱和点、tick 地板） | 可以 |
| `damage.json5` | 伤害闸门 + 异常保护 + L2 乘区白名单（默认全关 / 只乘 `redtale_project:*`） | 可以 |
| 其它子目录 | 按里程碑逐步加入（items / sets / enchants / mobs / progression） | 可以 |

文件名以 `_` 开头的文件会被跳过。语法是 JSON5：允许注释、单引号、未加引号的键、尾逗号。

## 脚本文件格式

```json5
{
  // 方式一：一个文件一条脚本
  id: 'greeting',
  trigger: 'player_join',
  cooldown_ticks: 0,
  conditions: [ { type: 'always' } ],
  effects: [ { type: 'message', args: { text: '你好 %player%' } } ],
}
```

也可以写成 `{ scripts: [ {...}, {...} ] }` 把一个文件装多条。

## trigger 原语

| id | 说明 | 需要玩家 |
|---|---|---|
| `manual` | 只能由 /redtale fire <脚本id> 触发，用于冒烟测试 | 否 |
| `player_join` | 玩家进入服务器时触发，带玩家上下文 | 是 |

## effect 原语

| id | 参数 |
|---|---|
| `message` | args.text：聊天栏文本，支持 %player% 占位符；无玩家上下文时静默跳过 |
| `console_log` | args.text：写一行服务端日志，支持 %player% 占位符 |
| `heal` | args.target：caster（缺省）| target；args.ratio：按最大生命的比例；args.per_level：每级追加比例（等级取 enchant_level）；args.flat：固定点数 |
| `damage` | args.amount：白值（必填，只给白值，倍率由伤害乘区统一乘）；args.damage_type：缺省 redtale_project:skill_physical（法术请显式写 skill_magical）；args.radius：不支持，>0 会被忽略 |
| `buff` | args.target：caster（缺省）| target；args.effect：原版效果 id（必填，如 minecraft:speed）；args.amplifier：等级偏移（0 = I 级，0~255）；args.duration_ticks：时长 tick（缺省 200，1~72000） |
| `damage_aoe` | args.amount：白值（必填，只给白值）；args.radius：半径（缺省 4，上限 32）；args.falloff：边缘衰减（缺省 0.5 = 边缘打一半，0 = 不衰减）；args.max_targets：最多命中几个（缺省 0 = 不限，按距离由近到远）；args.damage_type：缺省 redtale_project:skill_physical（法术请写 skill_magical）；圈心 = 有受害者在受害者脚下，否则在施法者脚下 |
| `debuff` | args.target：target（缺省，本次受害者）| caster；args.effect：原版**负面**效果 id（必填，如 minecraft:slowness）；args.amplifier：等级偏移（0 = I 级，0~255）；args.duration_ticks：时长 tick（缺省 200，1~72000） |
| `knockback` | args.strength：击退强度（缺省 0.4，原版平砍量，<=0 跳过）；args.radius：半径（缺省 0 = 只推受害者，>0 推圈心内所有活体，上限 32）；方向 = 施法者 → 目标，走原版 knockback（吃击退抗性） |
| `pull` | args.strength：拉扯强度（缺省 0.4，<=0 跳过）；args.radius：半径（缺省 6 = 把圈心内活体拽向施法者，上限 32；0 = 只拉受害者）；方向 = 目标 → 施法者，走原版 knockback（吃击退抗性） |
| `stun` | args.target：target（缺省，本次受害者）| caster；args.radius：范围（缺省 0 = 只定住目标，上限 32）；args.duration_ticks：定住时长 tick（缺省 60，1~1200）。停 AI：不移动 / 不攻击 / 不施法 |
| `dash` | args.power：冲刺力度（缺省 0.8，<=0 告警跳过，上限 5）；args.up：垂直分量（缺省 0.2，夹到 -1~2）；args.direction：look（缺省，沿视线）| back（视线反向）；位移只打施法者自己，不吃击退抗性 |
| `projectile` | args.entity：投射物实体 id（缺省 minecraft:arrow）；args.speed：初速（缺省 2.0，<=0 告警跳过，夹到 5）；沿施法者视线射出（三维归一，含 y）；on_hit 未支持（M5-C v1），读到即忽略 |
| `grant_exp` | args.amount：经验点数（必填）；args.target：caster（缺省）| target —— 只对玩家生效，来源记为 primitive |

## condition 原语

| id | 参数 |
|---|---|
| `always` | 无参数，恒为 true |
| `health_below` | args.ratio：0~1 的生命比例阈值，缺省 0.5 |
| `chance` | args.chance：0~1 的通过概率，缺省 1.0 |

## 命令

| 命令 | 作用 |
|---|---|
| `/redtale reload` | 重读全部 JSON5，校验通过才生效 |
| `/redtale status` | 当前载入的脚本数、最近一次错误 |
| `/redtale list` | 列出已载入脚本（id / trigger / 来源文件） |
| `/redtale fire <id>` | 手动跑一条脚本，用于冒烟测试 |
| `/redtale attr <属性> [目标]` | 属性的来源拆解（D18 验收项） |
| `/redtale speed` | 攻速规则 + mixin 注入状态 + 样例换算 |
| `/redtale damage` | 伤害乘区规则 + 最近 8 次真实结算（谁被乘、乘了多少） |
| `/redtale damage probe` | 用 `settle()` 演算给定进场值/百分比 |
| `/redtale damage check <类型>` | 查一个伤害类型会不会被我们乘 |
| `/redtale items` | 列出已载入的装备内容（基底 / 属性数 / 耐久） |
| `/redtale give <内容id> [数量]` | 按内容 id 发放物品（身份在组件里，不在物品 id 里） |
| `/redtale tooltip [内容id]` | 打印一件物品的 D20 数值行（服务端可验，不用客户端） |
