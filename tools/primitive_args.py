"""16 条已注册原语的合法 args 键集（S7 冻结的唯一一份，R177 从两份逐字抄本合并）。

消费方：check_arg_keys.py（附魔脚本 args）/ check_use_args.py（消耗品 use.script args）。
本模块**不是** `check_*.py`，不进 check_all 清单；改键集只改这里一处。
"""
from __future__ import annotations

ARG_KEYS = {
    "message": frozenset({"text"}),
    "console_log": frozenset({"text"}),
    "heal": frozenset({"target", "ratio", "per_level", "flat"}),
    "damage": frozenset({"amount", "damage_type", "radius"}),
    "damage_aoe": frozenset({"amount", "radius", "falloff", "max_targets", "damage_type"}),
    "buff": frozenset({"target", "effect", "amplifier", "duration_ticks"}),
    "debuff": frozenset({"target", "effect", "amplifier", "duration_ticks"}),
    "knockback": frozenset({"strength", "radius"}),
    "pull": frozenset({"strength", "radius"}),
    "stun": frozenset({"target", "radius", "duration_ticks"}),
    "dash": frozenset({"power", "up", "direction"}),
    "projectile": frozenset({"entity", "speed", "on_hit"}),
    "grant_exp": frozenset({"amount", "target"}),
    "always": frozenset(),
    "health_below": frozenset({"ratio"}),
    "chance": frozenset({"chance"}),
}
