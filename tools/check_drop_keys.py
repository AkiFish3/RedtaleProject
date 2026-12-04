"""掉落表顶层 + 条目未知键对账（T-0161）：只读，--dir 指 defaults 根，退出码 0=干净 1=有问题。"""
import argparse
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from check_progress import clean_json5  # noqa: E402

DEFAULT_DIR = "src/main/resources/redtale/defaults"
TOP_KEYS = frozenset((
    "id", "xp", "drops",
))
ENTRY_KEYS = frozenset((
    "item", "min", "max", "chance", "rolls",
))
SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")


def _utf8_stdout():
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass


def collect(root):
    """扫 <root>/drops/*.json5；返回 (表数, 条目数, 顶层处/种, 条目处/种, 问题列表)。"""
    folder = os.path.join(root, "drops")
    files, entries = 0, 0
    top_total, entry_total = 0, 0
    top_seen, entry_seen, issues = set(), set(), []
    try:
        names = sorted(os.listdir(folder))
    except Exception:
        return 0, 0, 0, 0, set(), set(), ["drops目录读取失败"]
    for name in names:
        if not name.endswith(".json5"):
            continue
        full = os.path.join(folder, name)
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
            if key not in TOP_KEYS:
                issues.append("%s: 未知顶层键 %s（DropSpec.parse 不读、运行期静默回落默认值）" % (name, key))
        rows = data.get("drops")
        if not isinstance(rows, list):
            continue
        for i, row in enumerate(rows):
            if not isinstance(row, dict):
                issues.append("%s: drops[%d] 不是对象，已跳过该条目" % (name, i))
                continue
            entries += 1
            for key in row:
                entry_total += 1
                entry_seen.add(key)
                if key not in ENTRY_KEYS:
                    issues.append("%s: drops[%d] 未知条目键 %s（DropSpec.entry 不读、运行期静默回落默认值）" % (name, i, key))
    return files, entries, top_total, entry_total, top_seen, entry_seen, issues


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=DEFAULT_DIR, help="defaults 根目录（不是 drops/ 子目录）")
    ap.add_argument("-v", action="store_true")
    args = ap.parse_args()
    _utf8_stdout()
    files, entries, top_total, entry_total, top_seen, entry_seen, issues = collect(args.dir)
    if args.v:
        print("已检查 %d 份掉落表 · 白名单 顶层 %d 键 / 条目 %d 键" % (files, len(TOP_KEYS), len(ENTRY_KEYS)))
    for issue in issues:
        print(issue)
    print("共 %d 份掉落表 · %d 个条目 · 顶层 %d 处/%d 种 · 条目 %d 处/%d 种 · %d 条问题" % (
        files, entries, top_total, len(top_seen), entry_total, len(entry_seen), len(issues)))
    return 1 if issues else 0


if __name__ == "__main__":
    sys.exit(main())
