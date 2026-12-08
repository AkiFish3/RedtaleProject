"""附魔产物内容面对账：配置 JSON5 ↔ 生成物 JSON（T-0172）。
只复算 EnchantmentGenerator.convert() 的三条规则：description / PASS_THROUGH / 数字键省略。
不核文件名集合、配置值域、产物面多出文件；--datapack 缺省空 = 不做产物面。退出码 0=干净 1=有问题。"""
from __future__ import annotations
import argparse
import json
import os
import re
import sys

from check_progress import clean_json5

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_CONFIG = os.path.join(ROOT, "src", "main", "resources", "redtale", "defaults", "enchantments")
PASS_THROUGH = ("max_level", "weight", "anvil_cost", "slots", "supported_items",
                "primary_items", "min_cost", "max_cost", "exclusive_set", "effects")
NUMERIC_KEYS = ("max_level", "weight", "anvil_cost")
NS_RE = re.compile(r"^[a-z0-9_.-]+$")
PATH_RE = re.compile(r"^[a-z0-9_./-]+$")


def _utf8_stdout():
    try: sys.stdout.reconfigure(encoding="utf-8")
    except Exception: pass


def _first_line(ex):
    return str(ex).splitlines()[0]


def _j(value):
    return json.dumps(value, ensure_ascii=False)


def _number(value):
    return isinstance(value, (int, float)) and not isinstance(value, bool)


def _valid_id(ns, path_id):
    """照 ResourceLocation.tryParse + EnchantmentGenerator:124-128。"""
    return (bool(NS_RE.match(ns)) and bool(PATH_RE.match(path_id))
            and ".." not in path_id and not path_id.startswith("/"))


def _equal(a, b):
    if isinstance(a, bool) != isinstance(b, bool):
        return False
    if isinstance(a, dict) and isinstance(b, dict):
        return a.keys() == b.keys() and all(_equal(a[k], b[k]) for k in a)
    if isinstance(a, list) and isinstance(b, list):
        return len(a) == len(b) and all(_equal(x, y) for x, y in zip(a, b))
    return a == b


def load_configs(folder):
    """返回 (id, (ns, path, data)|None, 错误行, 文件名) 列表；坏档 / id 不放行不计配置份数。"""
    entries = []
    for name in sorted(os.listdir(folder)):
        if not name.endswith(".json5"):
            continue
        try:
            with open(os.path.join(folder, name), "r", encoding="utf-8", errors="replace") as f:
                data = json.loads(clean_json5(f.read()))
            if not isinstance(data, dict):
                raise ValueError("配置不是 JSON 对象")
        except Exception as ex:
            entries.append((None, None, name + ": 解析失败：" + _first_line(ex), name))
            continue
        raw = data.get("id")
        if raw is None:
            ident = name[:-6]
        elif isinstance(raw, str):
            ident = raw.strip() or name[:-6]
        else:
            entries.append((None, None, name + ": id 类型不符（已跳过）", name))
            continue
        if ":" not in ident:
            ident = "redtale_project:" + ident
        ns, _, path_id = ident.partition(":")
        if not _valid_id(ns, path_id):
            entries.append((None, None, name + ": id 不是合法 id（已跳过）", name))
            continue
        entries.append((ident, (ns, path_id, data), None, name))
    return entries


def compare(ident, info, datapack, problems):
    """比一份配置与对应产物；返回是否形成一对（配置有 + 产物可解析）。"""
    ns, path_id, data = info
    label = path_id  # 文案用裸 path；完整 id 只用于定位产物与拼 lang key
    prod_path = os.path.join(datapack, "data", ns, "enchantment", *path_id.split("/")) + ".json"
    try:
        with open(prod_path, "r", encoding="utf-8") as f:
            prod = json.load(f)
    except FileNotFoundError:
        problems.append(label + ": 产物缺（配置有、datapack 没有）")
        return False
    except Exception as ex:
        problems.append("产物 " + label + " 不是合法 JSON：" + _first_line(ex))
        return False
    if not isinstance(prod, dict):
        problems.append("产物 " + label + " 不是 JSON 对象")
        return False

    expected = "enchantment." + ns + "." + path_id.replace("/", ".")
    desc = prod.get("description")
    actual = desc.get("translate") if isinstance(desc, dict) else None
    shown = actual if isinstance(actual, str) else _j(actual)
    if actual != expected:
        problems.append(label + ": description 不一致（配置 " + expected + " · 产物 " + shown + "）")

    for key in PASS_THROUGH:
        present = key in data and data[key] is not None
        if key in NUMERIC_KEYS and present and not _number(data[key]):
            if key in prod:
                problems.append(label + ": " + key + " 非数字（配置 " + repr(data[key]) + " · 产物照写了）")
            continue
        if not present:
            if key in prod:
                problems.append(label + ": 多余字段 " + key + "（配置没写、产物有）")
            continue
        if key not in prod:
            problems.append(label + ": 缺字段 " + key + "（配置有、产物没有）")
        elif not _equal(data[key], prod[key]):
            problems.append(label + ": " + key + " 不一致（配置 " + _j(data[key]) + " · 产物 " + _j(prod[key]) + "）")

    unknown = sorted(set(prod) - set(PASS_THROUGH) - {"description"})
    if unknown:
        problems.append(label + ": 产物未知键 " + ",".join(unknown))
    return True


def main(argv=None):
    _utf8_stdout()
    ap = argparse.ArgumentParser()
    ap.add_argument("--config", default=DEFAULT_CONFIG)
    ap.add_argument("--datapack", default="")
    args = ap.parse_args(argv)

    problems, paired, configs = [], 0, 0
    if not os.path.isdir(args.config):
        print("配置目录读不到")
        print("共 0 条配置 · 0 份对账 · 1 条问题")
        return 1

    entries = load_configs(args.config)
    configs = sum(1 for _ident, info, _err, _name in entries if info is not None)
    if args.datapack and not os.path.isdir(args.datapack):
        print("datapack 读不到")
        print("共 %d 条配置 · 0 份对账 · 1 条问题" % configs)
        return 1
    groups = {}
    for ident, info, _err, name in entries:
        if info is not None:
            groups.setdefault(ident, []).append((info, name))
    repeated = {ident for ident, members in groups.items() if len(members) > 1}
    for ident in sorted(repeated):
        members = groups[ident]
        names = " / ".join(sorted(name for _info, name in members))
        problems.append(members[0][0][1] + ": 重复定义（" + names + "），跳过内容比对")
    for ident, info, err, _name in entries:
        if err:
            problems.append(err)
        elif args.datapack and ident not in repeated and compare(ident, info, args.datapack, problems):
            paired += 1

    if problems:
        print("\n".join(problems))
    print("共 %d 条配置 · %d 份对账 · %d 条问题" % (configs, paired, len(problems)))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
