"""词条 stats 属性键 + 曲线子键对账（T-0155）：只读，--dir 覆盖，退出码 0=干净 1=有问题。"""
import argparse
import json
import math
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from check_progress import clean_json5, normalize, read_attrs  # noqa: E402

DEFAULT_DIR = "src/main/resources/redtale/defaults"
CURVE_KEYS = frozenset(("base", "per_item_level", "spread", "max_spread"))


def _utf8_stdout():
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass


def read_defs(dir_path):
    """返回 [(相对路径, data|None)]；目录不可读返回 None。"""
    affix_dir = os.path.join(dir_path, "affixes")
    try:
        names = sorted(
            name for name in os.listdir(affix_dir)
            if name.endswith(".json5") and os.path.isfile(os.path.join(affix_dir, name))
        )
    except OSError:
        return None
    rows = []
    for name in names:
        rel = "affixes/" + name
        try:
            with open(os.path.join(affix_dir, name), "r", encoding="utf-8", errors="replace") as fh:
                data = json.loads(clean_json5(fh.read()))
            if not isinstance(data, dict):
                raise ValueError("顶层不是对象")
        except (OSError, ValueError, TypeError):
            data = None
        rows.append((rel, data))
    return rows


def _is_number(value):
    return not isinstance(value, bool) and isinstance(value, (int, float)) and math.isfinite(value)


def check_def(rel, data, ids, problems):
    """核对一份词条定义，返回 (stats 键数, 属性集合, 曲线对象数)。"""
    stats = data.get("stats") if isinstance(data, dict) else None
    if not isinstance(stats, dict) or not stats:
        problems.append(rel + ": stats 缺失或为空")
        return 0, set(), 0

    key_count = 0
    curves = 0
    attrs = set()
    for key, value in stats.items():
        key_count += 1
        normalized = normalize(str(key), ids)
        if normalized is None:
            problems.append(rel + ": 属性 " + str(key) + " 不在 80 条表内")
        else:
            attrs.add(normalized)

        if _is_number(value):
            continue
        if not isinstance(value, dict):
            problems.append(rel + ": 属性 " + str(key) + " 既不是数字也不是曲线对象")
            continue

        curves += 1
        for sub, sub_value in value.items():
            if sub not in CURVE_KEYS:
                problems.append(
                    rel + ": 属性 " + str(key) + " 的子键 " + str(sub)
                    + " 不是曲线子键（运行期按 0 处理、不告警）"
                )
                continue
            if not _is_number(sub_value):
                problems.append(
                    rel + ": 属性 " + str(key) + " 的子键 " + str(sub) + " 不是数字"
                )
    return key_count, attrs, curves


def main():
    _utf8_stdout()
    parser = argparse.ArgumentParser(description="词条 stats 属性键 + 曲线子键对账")
    parser.add_argument("--dir", default=DEFAULT_DIR)
    parser.add_argument("-v", action="store_true")
    args = parser.parse_args()
    os.chdir(ROOT)

    root = os.path.abspath(args.dir)
    rows = read_defs(root)
    ids, _attr_path = read_attrs()
    failures = []
    if rows is None:
        failures.append("affixes目录读取失败")
        rows = []
    if ids is None:
        failures.append("属性表读取失败")

    key_count = 0
    curves = 0
    attrs = set()
    problems = []
    if rows is not None and ids is not None:
        for rel, data in rows:
            if data is None:
                problems.append(rel + ": JSON5 解析失败")
                continue
            count, found, curve_count = check_def(rel, data, ids, problems)
            key_count += count
            curves += curve_count
            attrs |= found

    if args.v:
        print("已检查 %d 份词条定义 · 曲线对象 %d 处" % (len(rows), curves))

    problems = failures + problems
    for message in problems:
        print("[问题] " + message)
    print(
        "共 %d 份词条定义 · %d 处 stats 键 · %d 种属性 · %d 条问题"
        % (len(rows), key_count, len(attrs), len(problems))
    )
    return 1 if problems else 0


if __name__ == "__main__":
    raise SystemExit(main())
