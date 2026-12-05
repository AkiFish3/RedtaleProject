"""等级/职业定义顶层 + curve 子键未知键对账（T-0163）：只读，--dir 指 defaults 根，退出码 0=干净 1=有问题。"""
import argparse
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from check_progress import clean_json5  # noqa: E402

DEFAULT_DIR = "src/main/resources/redtale/defaults"
SUBDIRS = ("levels", "jobs")
TOP_KEYS = frozenset((
    "id", "name", "max_level", "curve", "attributes", "exp_sources",
))
CURVE_KEYS = frozenset((
    "mode", "base", "growth", "exponent",
))
SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")


def _utf8_stdout():
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass


def _label(sub, name, dupes):
    return "%s/%s" % (sub, name) if dupes.get(name, 0) > 1 else name


def collect(root):
    """扫 <root>/levels/*.json5 与 <root>/jobs/*.json5。
    返回 (份数, 曲线数, 顶层处/种, 曲线处/种, 问题列表)；份数含解析失败的文件。"""
    dupes = {}
    for sub in SUBDIRS:
        try:
            for name in os.listdir(os.path.join(root, sub)):
                if name.endswith(".json5"):
                    dupes[name] = dupes.get(name, 0) + 1
        except Exception:
            pass
    files, curves = 0, 0
    top_total, curve_total = 0, 0
    top_seen, curve_seen, issues = set(), set(), []
    for sub in SUBDIRS:
        try:
            names = sorted(os.listdir(os.path.join(root, sub)))
        except Exception:
            issues.append("%s目录读取失败" % sub)
            continue
        for name in names:
            if not name.endswith(".json5"):
                continue
            full = os.path.join(root, sub, name)
            if not os.path.isfile(full):
                continue
            label = _label(sub, name, dupes)
            files += 1
            try:
                with open(full, "r", encoding="utf-8", errors="replace") as f:
                    text = f.read()
                data = json.loads(clean_json5(SINGLE_KEY.sub(r'"\1"\2', text)))
            except Exception as ex:
                issues.append("%s 解析失败：%s" % (label, ex))
                continue
            if not isinstance(data, dict):
                issues.append("%s 解析失败：顶层不是对象" % label)
                continue
            for key in data:
                top_total += 1
                top_seen.add(key)
                if key not in TOP_KEYS:
                    issues.append("%s: 未知顶层键 %s（ProgressSpec 不读、运行期静默回落默认值）" % (label, key))
            obj = data.get("curve")
            if not isinstance(obj, dict):
                if "curve" in data:
                    issues.append("%s: curve 不是对象，已跳过该曲线" % label)
                continue
            curves += 1
            for key in obj:
                curve_total += 1
                curve_seen.add(key)
                if key not in CURVE_KEYS:
                    issues.append("%s: curve 未知键 %s（ProgressSpec.num 不读、运行期静默回落默认值）" % (label, key))
    return files, curves, top_total, curve_total, top_seen, curve_seen, issues


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=DEFAULT_DIR, help="defaults 根目录（不是 levels/ 或 jobs/ 子目录）")
    ap.add_argument("-v", action="store_true")
    args = ap.parse_args()
    _utf8_stdout()
    files, curves, top_total, curve_total, top_seen, curve_seen, issues = collect(args.dir)
    if args.v:
        print("已检查 %d 份等级/职业定义 · 白名单 顶层 %d 键 / 曲线 %d 键" % (
            files, len(TOP_KEYS), len(CURVE_KEYS)))
    for issue in issues:
        print(issue)
    print("共 %d 份等级/职业定义 · %d 条曲线 · 顶层 %d 处/%d 种 · 曲线 %d 处/%d 种 · %d 条问题" % (
        files, curves, top_total, len(top_seen), curve_total, len(curve_seen), len(issues)))
    return 1 if issues else 0


if __name__ == "__main__":
    sys.exit(main())
