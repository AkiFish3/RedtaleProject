"""武器基底 ↔ weapon_attributes 双向覆盖对账（T-0168）：只读，--dir 指 defaults 根，退出码 0=干净 1=有问题。"""
import argparse
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from check_progress import clean_json5  # noqa: E402

DEFAULT_DIR = "src/main/resources/redtale/defaults"
SUBDIR = "items"
# ItemBase.java:18-25 的 8 个 Kind.WEAPON（全仓只允许这一份）
WEAPON_BASES = frozenset((
    "sword", "dagger", "axe", "hammer", "spear", "staff", "bow", "shield",
))
SINGLE_KEY = re.compile(r"'([^'\n]+)'(\s*:)")


def _utf8_stdout():
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass


def load(path):
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        text = f.read()
    return json.loads(clean_json5(SINGLE_KEY.sub(r'"\1"\2', text)))


def collect(root):
    """扫 <root>/items/*.json5。返回 (份, 武器件, 非武器件, 问题列表)。
    份含解析失败；坏档整份不计入两个基底计数；每份最多 1 条。"""
    try:
        names = sorted(os.listdir(os.path.join(root, SUBDIR)))
    except Exception:
        return 0, 0, 0, ["items目录读取失败"]
    files, weapon, nonweapon, issues = 0, 0, 0, []
    for name in names:
        if not name.endswith(".json5"):
            continue
        full = os.path.join(root, SUBDIR, name)
        if not os.path.isfile(full):
            continue
        files += 1
        try:
            data = load(full)
        except Exception as ex:
            issues.append("%s 解析失败：%s" % (name, ex))
            continue
        if not isinstance(data, dict):
            issues.append("%s 解析失败：顶层不是对象" % name)
            continue
        base = data.get("base")
        if base is None:
            issues.append("%s: 缺 base（无法判定武器基底）" % name)
            continue
        base = str(base).split(':')[-1]
        wa = data.get("weapon_attributes")
        has_wa = isinstance(wa, str) and wa.strip() != ""
        if base in WEAPON_BASES:
            weapon += 1
            if not has_wa:
                issues.append("%s: 武器基底 %s 缺 weapon_attributes（D15 活前置，武器手感与攻速静默失守）" % (name, base))
        else:
            nonweapon += 1
            if has_wa:
                issues.append("%s: 非武器基底 %s 却声明了 weapon_attributes（生成器不按 Kind 过滤，攻击手感挂到非武器上）" % (name, base))
    return files, weapon, nonweapon, issues


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default=DEFAULT_DIR, help="defaults 根目录（不是 items/ 子目录）")
    ap.add_argument("-v", action="store_true")
    args = ap.parse_args()
    _utf8_stdout()
    files, weapon, nonweapon, issues = collect(args.dir)
    if args.v:
        print("已检查 %d 份物品定义 · 武器基底白名单 %d 键" % (files, len(WEAPON_BASES)))
    for issue in issues:
        print(issue)
    print("共 %d 份物品定义 · 武器基底 %d 件 · 非武器基底 %d 件 · %d 条问题" % (
        files, weapon, nonweapon, len(issues)))
    return 1 if issues else 0


if __name__ == "__main__":
    sys.exit(main())
