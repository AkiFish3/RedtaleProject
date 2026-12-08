"""weapon_attributes 产物内容面对账：配置 JSON5 ↔ 生成物 JSON（T-0173）。
生成器 GSON.toJson(root()) 纯透传，判据为结构等价；不核集合/覆盖/产物多出文件。
退出码 0=干净 1=有问题。"""
from __future__ import annotations
import argparse
import json
import os
import re
import sys

from check_progress import clean_json5

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_CONFIG = os.path.join(ROOT, "src", "main", "resources", "redtale", "defaults", "weapon_attributes")
NS_RE = re.compile(r"^[a-z0-9_.-]+$")
PATH_RE = re.compile(r"^[a-z0-9_./-]+$")


def _utf8_stdout():
    try: sys.stdout.reconfigure(encoding="utf-8")
    except Exception: pass


def _first_line(ex):
    return str(ex).splitlines()[0]


def _j(value):
    return json.dumps(value, ensure_ascii=False)


def _equal(a, b):
    if isinstance(a, bool) != isinstance(b, bool):
        return False
    if isinstance(a, dict) and isinstance(b, dict):
        return a.keys() == b.keys() and all(_equal(a[k], b[k]) for k in a)
    if isinstance(a, list) and isinstance(b, list):
        return len(a) == len(b) and all(_equal(x, y) for x, y in zip(a, b))
    return a == b


def _flatten(obj, prefix=""):
    """嵌套 dict 展开成 a.b；list 与标量整体当叶子。"""
    out = {}
    for k, v in obj.items():
        path = prefix + "." + k if prefix else k
        if isinstance(v, dict):
            out.update(_flatten(v, path))
        else:
            out[path] = v
    return out


def _ident(key):
    i = key.find("__")
    ns, path = (key[:i], key[i + 2:]) if i > 0 else ("redtale_project", key)
    if not NS_RE.fullmatch(ns) or not PATH_RE.fullmatch(path) or ".." in path or path.startswith("/"):
        return None
    return ns + ":" + path, ns, path


def _load_configs(folder):
    """返回 (条目, 错误行)；条目 = (key, id, ns, path, data)。"""
    entries, errors = [], []
    for dirpath, dirs, files in os.walk(folder):
        dirs.sort()
        for name in sorted(files):
            if not name.endswith(".json5"):
                continue
            full = os.path.join(dirpath, name)
            key = os.path.relpath(full, folder).replace("\\", "/")[:-6]
            try:
                with open(full, "r", encoding="utf-8", errors="replace") as f:
                    data = json.loads(clean_json5(f.read()))
            except Exception as ex:
                errors.append(key + ".json5: 解析失败：" + _first_line(ex))
                continue
            if not isinstance(data, dict):
                errors.append(key + ".json5: 不是 JSON 对象")
                continue
            ident = _ident(key)
            if ident is None:
                errors.append(key + ".json5: 文件名不是合法 id（已跳过）")
                continue
            entries.append((key, ident[0], ident[1], ident[2], data))
    return entries, errors


def _compare(ident, ns, path, data, datapack, problems):
    prod_path = os.path.join(datapack, "data", ns, "weapon_attributes", *path.split("/")) + ".json"
    try:
        with open(prod_path, "r", encoding="utf-8") as f:
            prod = json.load(f)
    except FileNotFoundError:
        return False  # 集合面归 T-0167
    except Exception as ex:
        problems.append("产物 " + ident + " 不是合法 JSON：" + _first_line(ex))
        return False
    if not isinstance(prod, dict):
        problems.append("产物 " + ident + " 不是 JSON 对象")
        return False
    expected, actual = _flatten(data), _flatten(prod)
    for k, v in expected.items():
        if k not in actual:
            problems.append(ident + ": 缺字段 " + k + "（配置有、产物没有）")
        elif not _equal(v, actual[k]):
            problems.append(ident + ": " + k + " 不一致（配置 " + _j(v) + " · 产物 " + _j(actual[k]) + "）")
    for k in sorted(set(actual) - set(expected)):
        problems.append(ident + ": 多余字段 " + k + "（配置没写、产物有）")
    return True


def main(argv=None):
    _utf8_stdout()
    ap = argparse.ArgumentParser()
    ap.add_argument("--config")
    ap.add_argument("--datapack", default="")
    args = ap.parse_args(argv)
    explicit = args.config is not None
    config_dir = args.config if explicit else DEFAULT_CONFIG
    if not os.path.isdir(config_dir):
        print("配置目录读不到" if explicit else "共 0 条配置 · 0 份对账 · 0 条问题")
        if explicit:
            print("共 0 条配置 · 0 份对账 · 1 条问题")
        return 1 if explicit else 0
    entries, problems = _load_configs(config_dir)
    configs, paired = len(entries), 0
    if args.datapack and not os.path.isdir(args.datapack):
        problems.insert(0, "datapack 读不到")
    else:
        groups = {}
        for key, ident, ns, path, data in sorted(entries, key=lambda e: e[0]):
            groups.setdefault(ident, []).append((key, ns, path, data))
        for ident, group in groups.items():
            if len(group) > 1:
                names = " / ".join(g[0] + ".json5" for g in group)
                problems.append(ident + ": 重复定义（" + names + "），跳过内容比对")
                continue
            if args.datapack:
                _key, ns, path, data = group[0]
                if _compare(ident, ns, path, data, args.datapack, problems):
                    paired += 1
    if problems:
        print("\n".join(problems))
    print("共 %d 条配置 · %d 份对账 · %d 条问题" % (configs, paired, len(problems)))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
