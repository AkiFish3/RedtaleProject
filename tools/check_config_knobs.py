"""四份顶层数值配置「多余键」对账（T-0156）：只读，--dir 覆盖，退出码 0=干净 1=有问题。"""
import argparse
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from check_progress import clean_json5  # noqa: E402

DEFAULT_DIR = "src/main/resources/redtale/defaults"
FILES = ("attack_speed", "crit", "progression", "damage")
TOP_KEYS = {
    "attack_speed": frozenset(("haste_attack_speed_per_level", "effect_attack_speed",
                               "soft_cap", "min_attack_delay_ticks")),
    "crit": frozenset(("enabled", "chance_attribute", "power_attribute",
                       "apply_to_vanilla_crit", "force_on_roll", "max_chance")),
    "progression": frozenset(("mob_exp_multiplier",)),
    "damage": frozenset(("caps", "sanity", "multiplier")),
}
CAP_KEYS = frozenset(("percentCap", "condCap", "condCount", "damageCap"))
SANITY_KEYS = frozenset(("negativeGuard", "hardCeiling", "logThreshold", "logSampleRate"))
# 照 check_numeric.py:31 先归一单引号键（attack_speed 里 'minecraft:haste'）
SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")


def _utf8_stdout():
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass


def read_configs(root):
    """返回 [(name, data|None, reason)]；目录不可读返回 None。"""
    try:
        os.listdir(root)
    except OSError:
        return None
    rows = []
    for name in FILES:
        path = os.path.join(root, name + ".json5")
        data, reason = None, ""
        try:
            with open(path, "r", encoding="utf-8", errors="replace") as fh:
                text = fh.read()
            data = json.loads(clean_json5(SINGLE_KEY.sub(r'"\1"\2', text)))
            if not isinstance(data, dict):
                raise ValueError("顶层不是对象")
        except Exception as ex:
            reason = str(ex) or ex.__class__.__name__
            data = None
        rows.append((name, data, reason))
    return rows


def check_top(name, data, problems):
    """顶层只查多写；缺键/类型/数值域归 check_numeric，本尺不重复。"""
    for key in data:
        if key not in TOP_KEYS[name]:
            problems.append("%s.json5: 未知顶层键 %s（运行期静默回落默认值）" % (name, key))
    return len(data)


def check_nested(name, data, problems):
    """damage.caps / damage.sanity 只查多写；非对象直接报、不再判子键。"""
    if name != "damage":
        return 0
    total = 0
    for section, allowed in (("caps", CAP_KEYS), ("sanity", SANITY_KEYS)):
        if section not in data:
            continue
        value = data[section]
        if not isinstance(value, dict):
            problems.append("%s.json5: %s 不是对象" % (name, section))
            continue
        for key in value:
            if key not in allowed:
                problems.append("%s.json5: %s 未知子键 %s（运行期静默忽略）"
                                % (name, section, key))
        total += len(value)
    return total


def main():
    _utf8_stdout()
    parser = argparse.ArgumentParser(description="四份顶层数值配置多余键对账")
    parser.add_argument("--dir", default=DEFAULT_DIR)
    parser.add_argument("-v", action="store_true")
    args = parser.parse_args()
    os.chdir(ROOT)

    rows = read_configs(os.path.abspath(args.dir))
    failures = []
    if rows is None:
        failures.append("defaults目录读取失败")
        rows = []

    top_total = 0
    nested_total = 0
    problems = []
    counts = []
    for name, data, reason in rows:
        counts.append("%s %d" % (name, len(data) if isinstance(data, dict) else 0))
        if data is None:
            problems.append("%s.json5 解析失败：%s" % (name, reason))
            continue
        top_total += check_top(name, data, problems)
        nested_total += check_nested(name, data, problems)

    if args.v:
        detail = " / ".join(counts) if counts else "attack_speed 0 / crit 0 / progression 0 / damage 0"
        print("已检查 %d 份配置 · %s" % (len(rows), detail))

    problems = failures + problems
    for message in problems:
        print("[问题] " + message)
    print("共 %d 份配置 · %d 个顶层键 · %d 个嵌套键 · %d 条问题"
          % (len(rows), top_total, nested_total, len(problems)))
    return 1 if problems else 0


if __name__ == "__main__":
    raise SystemExit(main())
