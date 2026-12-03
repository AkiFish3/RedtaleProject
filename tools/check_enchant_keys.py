"""附魔定义顶层未知键对账（T-0157）：只读，--dir 覆盖，退出码 0=干净 1=有问题。"""
import argparse
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from check_progress import clean_json5  # noqa: E402

DEFAULT_DIR = "src/main/resources/redtale/defaults"
SUBDIR = "enchantments"
# 读取点冻结：id/description/description_en 由 resolveId 与 lang 生成器消费，其余 10 键 = PASS_THROUGH
TOP_KEYS = frozenset((
    "id", "description", "description_en", "max_level", "weight", "anvil_cost",
    "slots", "supported_items", "primary_items", "min_cost", "max_cost",
    "exclusive_set", "effects",
))
# 照 check_numeric.py:31 先归一单引号键，与同族尺保持同一口径
SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")


def _utf8_stdout():
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass


def read_defs(root):
    """返回 [(文件名, data|None, reason)]；enchantments 目录不可读返回 None。"""
    sub = os.path.join(root, SUBDIR)
    try:
        names = os.listdir(sub)
    except OSError:
        return None
    rows = []
    for name in sorted(n for n in names if n.endswith(".json5")):
        data, reason = None, ""
        try:
            with open(os.path.join(sub, name), "r", encoding="utf-8", errors="replace") as fh:
                text = fh.read()
            data = json.loads(clean_json5(SINGLE_KEY.sub(r'"\1"\2', text)))
            if not isinstance(data, dict):
                raise ValueError("顶层不是对象")
        except Exception as ex:
            reason = str(ex) or ex.__class__.__name__
            data = None
        rows.append((name, data, reason))
    return rows


def main():
    _utf8_stdout()
    parser = argparse.ArgumentParser(description="附魔定义顶层未知键对账")
    parser.add_argument("--dir", default=DEFAULT_DIR)
    parser.add_argument("-v", action="store_true")
    args = parser.parse_args()
    os.chdir(ROOT)

    rows = read_defs(os.path.abspath(args.dir))
    failures = []
    if rows is None:
        failures.append("enchantments目录读取失败")
        rows = []

    seen = set()
    total = 0
    problems = []
    for name, data, reason in rows:
        if data is None:
            problems.append("%s 解析失败：%s" % (name, reason))
            continue
        total += len(data)
        for key in data:
            seen.add(key)
            if key not in TOP_KEYS:
                problems.append("%s: 未知顶层键 %s（生成器原样丢弃、零告警）" % (name, key))

    if args.v:
        print("已检查 %d 份附魔定义 · 白名单 %d 键" % (len(rows), len(TOP_KEYS)))
    problems = failures + problems
    for message in problems:
        print("[问题] " + message)
    print("共 %d 份附魔定义 · %d 处顶层键 · %d 种 · %d 条问题"
          % (len(rows), total, len(seen), len(problems)))
    return 1 if problems else 0


if __name__ == "__main__":
    raise SystemExit(main())
