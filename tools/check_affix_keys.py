"""词条定义顶层未知键对账（T-0160）：只读，--dir 指 defaults 根，退出码 0=干净 1=有问题。"""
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
    "id", "kind", "weight", "item_level", "exclusive_group", "stats",
))
SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")


def _utf8_stdout():
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass


def collect(root):
    """扫 <root>/affixes/*.json5；返回 (文件数, 顶层键总数, 键种集合, 问题列表)。"""
    folder = os.path.join(root, "affixes")
    files, total, seen, issues = 0, 0, set(), []
    try:
        names = sorted(os.listdir(folder))
    except Exception:
        return 0, 0, set(), ["affixes目录读取失败"]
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
            total += 1
            seen.add(key)
            if key not in TOP_KEYS:
                issues.append("%s: 未知顶层键 %s（AffixPools.parseDefs 不读、运行期静默回落默认值）" % (name, key))
    return files, total, seen, issues


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=DEFAULT_DIR, help="defaults 根目录（不是 affixes/ 子目录）")
    ap.add_argument("-v", action="store_true")
    args = ap.parse_args()
    _utf8_stdout()
    files, total, seen, issues = collect(args.dir)
    if args.v:
        print("已检查 %d 份词条定义 · 白名单 %d 键" % (files, len(TOP_KEYS)))
    for issue in issues:
        print(issue)
    print("共 %d 份词条定义 · %d 处顶层键 · %d 种 · %d 条问题" % (files, total, len(seen), len(issues)))
    return 1 if issues else 0


if __name__ == "__main__":
    sys.exit(main())
