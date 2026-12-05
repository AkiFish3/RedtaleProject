"""词条池定义顶层 + slots 子键未知键对账（T-0164）：只读，--dir 指 defaults 根，退出码 0=干净 1=有问题。"""
import argparse
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from check_progress import clean_json5  # noqa: E402

DEFAULT_DIR = "src/main/resources/redtale/defaults"
SUBDIR = "affix_pools"
POOL_KEYS = frozenset((
    "id", "applies_to", "slots", "prefix", "suffix", "core",
))
SLOT_KEYS = frozenset((
    "prefix", "suffix", "core",
))
SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")


def _utf8_stdout():
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass


def collect(root):
    """扫 <root>/affix_pools/*.json5。
    返回 (份数, 顶层处/种, slots 处/种, 问题列表)；份数含解析失败的文件。"""
    try:
        names = sorted(os.listdir(os.path.join(root, SUBDIR)))
    except Exception:
        return 0, 0, 0, set(), set(), ["%s目录读取失败" % SUBDIR]
    files = 0
    top_total, slot_total = 0, 0
    top_seen, slot_seen, issues = set(), set(), []
    for name in names:
        if not name.endswith(".json5"):
            continue
        full = os.path.join(root, SUBDIR, name)
        if not os.path.isfile(full):
            continue
        files += 1
        try:
            with open(full, "r", encoding="utf-8", errors="replace") as f:
                text = f.read()
            data = json.loads(clean_json5(SINGLE_KEY.sub(r'"\1"\2', text)))
        except Exception as ex:
            issues.append("%s 解析失败：%s" % (name, ex))
            continue
        if not isinstance(data, dict):
            issues.append("%s 解析失败：顶层不是对象" % name)
            continue
        for key in data:
            top_total += 1
            top_seen.add(key)
            if key not in POOL_KEYS:
                issues.append("%s: 未知顶层键 %s（AffixPools.parsePools 不读、该段/该属性静默失效）" % (name, key))
        slots = data.get("slots")
        if not isinstance(slots, dict):
            if "slots" in data:
                issues.append("%s: slots 不是对象，已跳过该 slots" % name)
            continue
        for key in slots:
            slot_total += 1
            slot_seen.add(key)
            if key not in SLOT_KEYS:
                issues.append("%s: slots 未知键 %s（AffixPools.integer 不读、该段槽位静默归 0）" % (name, key))
    return files, top_total, slot_total, top_seen, slot_seen, issues


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=DEFAULT_DIR, help="defaults 根目录（不是 affix_pools/ 子目录）")
    ap.add_argument("-v", action="store_true")
    args = ap.parse_args()
    _utf8_stdout()
    files, top_total, slot_total, top_seen, slot_seen, issues = collect(args.dir)
    if args.v:
        print("已检查 %d 份词条池 · 白名单 顶层 %d 键 / slots %d 键" % (
            files, len(POOL_KEYS), len(SLOT_KEYS)))
    for issue in issues:
        print(issue)
    print("共 %d 份词条池 · 顶层 %d 处/%d 种 · slots %d 处/%d 种 · %d 条问题" % (
        files, top_total, len(top_seen), slot_total, len(slot_seen), len(issues)))
    return 1 if issues else 0


if __name__ == "__main__":
    sys.exit(main())
