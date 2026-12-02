"""附魔 effects 组件名白名单对账（T-0151）：只读，退出码 0=干净 1=有问题。"""
from __future__ import annotations

import argparse
import json
import os
import sys

from check_progress import clean_json5

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_DIR = "src/main/resources/redtale/defaults"

# 来源：docs/ENCHANT-API.md §1 F3（javap 实测 EnchantmentEffectComponents 共 30 个，顺序照抄）
COMPONENTS = (
    "damage", "damage_protection", "damage_immunity", "smash_damage_per_fallen_block",
    "knockback", "armor_effectiveness", "post_attack", "hit_block", "item_damage",
    "attributes", "equipment_drops", "location_changed", "tick", "ammo_use",
    "projectile_piercing", "projectile_spawned", "projectile_spread", "projectile_count",
    "trident_return_acceleration", "fishing_time_reduction", "fishing_luck_bonus",
    "block_experience", "mob_experience", "repair_with_xp", "crossbow_charge_time",
    "crossbow_charging_sounds", "trident_sound", "prevent_equipment_drop",
    "prevent_armor_change", "trident_spin_attack_strength",
)


def _loads(text: str):
    """单引号字面量归一化后交 clean_json5（沿用既有对账脚本口径）。"""
    out, i, n = [], 0, len(text)
    while i < n:
        c = text[i]
        if c == "/" and i + 1 < n and text[i + 1] == "/":
            j = text.find("\n", i)
            j = n if j < 0 else j
            out.append(text[i:j])
            i = j
            continue
        if c == '"':
            j = i + 1
            while j < n and text[j] != '"':
                j += 2 if text[j] == "\\" else 1
            j = min(j + 1, n)
            out.append(text[i:j])
            i = j
            continue
        if c == "'":
            j, buf = i + 1, []
            while j < n and text[j] != "'":
                if text[j] == "\\" and j + 1 < n:
                    buf.append(text[j + 1] if text[j + 1] == "'" else text[j:j + 2])
                    j += 2
                    continue
                buf.append('\\"' if text[j] == '"' else text[j])
                j += 1
            out.append('"' + "".join(buf) + '"')
            i = min(j + 1, n)
            continue
        out.append(c)
        i += 1
    return json.loads(clean_json5("".join(out)))


def read_configs(root: str) -> list[tuple[str, object, str | None]] | None:
    """扫 <root>/enchantments/*.json5（文件名升序），返回 (rel, data, err)。"""
    folder = os.path.join(root, "enchantments")
    if not os.path.isdir(folder):
        return None
    try:
        names = sorted(n for n in os.listdir(folder) if n.endswith(".json5"))
    except Exception:
        return None
    rows: list[tuple[str, object, str | None]] = []
    for name in names:
        rel = "enchantments/" + name
        try:
            with open(os.path.join(folder, name), "r", encoding="utf-8", errors="replace") as fh:
                data = _loads(fh.read())
        except Exception as exc:
            rows.append((rel, None, "配置解析失败：" + str(exc)))
            continue
        if not isinstance(data, dict):
            rows.append((rel, None, "顶层非对象"))
            continue
        rows.append((rel, data, None))
    return rows


def check_effects(effects: object) -> list[str]:
    """判据①-④：effects 是对象 / 组件名白名单 / 按形态家族核值 / 未知只报一条。"""
    _ATTR = {"attributes"}
    _VALUE_OBJ = {"crossbow_charge_time", "trident_spin_attack_strength"}
    _SOUNDS = {"crossbow_charging_sounds"}
    _SOUND_IDS = {"trident_sound"}
    _UNIT = {"prevent_equipment_drop", "prevent_armor_change"}
    _OPERATIONS = ("add_value", "add_multiplied_base", "add_multiplied_total")

    def _id(value: object) -> bool:
        return isinstance(value, str) and bool(value.strip()) and ":" in value

    if effects is None:
        return []
    if not isinstance(effects, dict):
        return ["effects 不是对象"]
    bad: list[str] = []
    for key, value in effects.items():
        ns, sep, name = str(key).partition(":")
        if not sep or ns != "minecraft" or name not in COMPONENTS:
            bad.append(f"未知组件 {key}（不在 EnchantmentEffectComponents 的 30 个里）")
            continue
        if name in _ATTR:
            if not isinstance(value, list) or not value:
                bad.append(f"组件 {key} 第 1 项形态不符（attributes 条目需 attribute/id 含冒号、operation ∈ 三种、含 amount）")
                continue
            for i, item in enumerate(value, 1):
                if not isinstance(item, dict) or not _id(item.get("attribute")) or not _id(item.get("id")) \
                        or item.get("operation") not in _OPERATIONS or "amount" not in item:
                    bad.append(f"组件 {key} 第 {i} 项形态不符（attributes 条目需 attribute/id 含冒号、operation ∈ 三种、含 amount）")
            continue
        if name in _VALUE_OBJ:
            if not isinstance(value, dict) or not _id(value.get("type")) or "value" not in value:
                bad.append(f"组件 {key} 形态不符（单对象需 type 含冒号 + value）")
            continue
        if name in _SOUNDS:
            if not isinstance(value, list) or not value:
                bad.append(f"组件 {key} 第 1 项形态不符（需 start/end 音效 id）")
                continue
            for i, item in enumerate(value, 1):
                if not isinstance(item, dict) or not _id(item.get("start")) or not _id(item.get("end")):
                    bad.append(f"组件 {key} 第 {i} 项形态不符（需 start/end 音效 id）")
            continue
        if name in _SOUND_IDS:
            if not isinstance(value, list) or not value:
                bad.append(f"组件 {key} 第 1 项形态不符（需音效 id 字符串）")
                continue
            for i, item in enumerate(value, 1):
                if not _id(item):
                    bad.append(f"组件 {key} 第 {i} 项形态不符（需音效 id 字符串）")
            continue
        if name in _UNIT:
            if value != {}:
                bad.append(f"组件 {key} 形态不符（Unit 组件应为空对象 {{}}）")
            continue
        if not isinstance(value, list) or not value:
            bad.append(f"组件 {key} 第 1 项形态不符（缺 effect.type / 不是对象 / 组件值不是非空 list）")
            continue
        for i, item in enumerate(value, 1):
            effect = item.get("effect") if isinstance(item, dict) else None
            kind = effect.get("type") if isinstance(effect, dict) else None
            if not _id(kind):
                bad.append(f"组件 {key} 第 {i} 项形态不符（缺 effect.type / 不是对象 / 组件值不是非空 list）")
    return bad


def main() -> int:
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass
    ap = argparse.ArgumentParser(description="附魔效果组件名安全网")
    ap.add_argument("--dir", default=DEFAULT_DIR)
    ap.add_argument("-v", action="store_true")
    a = ap.parse_args()
    os.chdir(ROOT)
    configs = read_configs(a.dir)
    if configs is None:
        print("[问题] enchantments 目录读取失败")
        print("共 0 份附魔 · 0 处组件引用 · 1 条问题")
        return 1
    problems: list[str] = []
    refs = 0
    seen: set[str] = set()
    for rel, data, err in configs:
        if err is not None:
            problems.append(f"{rel} 配置读取失败：{err}")
            continue
        effects = data.get("effects")
        if isinstance(effects, dict):
            refs += len(effects)
            seen.update(str(k) for k in effects)
        for msg in check_effects(effects):
            problems.append(f"{rel} {msg}")
    if a.v:
        print(f"已检查 {len(configs)} 份 · 组件 {len(seen)} 种：{','.join(sorted(seen))}")
    for msg in problems:
        print("[问题] " + msg)
    print(f"共 {len(configs)} 份附魔 · {refs} 处组件引用 · {len(problems)} 条问题")
    return 1 if problems else 0


if __name__ == "__main__":
    raise SystemExit(main())
