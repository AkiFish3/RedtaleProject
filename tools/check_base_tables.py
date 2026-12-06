#!/usr/bin/env python3
"""ItemBase 14 基底 ↔ 5 张手抄 Python 派生表对账（T-0169）：只读静态扫描，0=干净 1=有问题。"""
from __future__ import annotations

import argparse
import ast
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ITEMBASE_REL = "src/main/java/com/redtale/project/items/ItemBase.java"
CONST_RE = re.compile(r'^\s+([A-Z][A-Z0-9_]*)\("([^"]+)",\s*Kind\.([A-Z]+),\s*EquipmentSlotGroup\.([A-Z]+)')
# (文件, 表, 形态)：slot=键集+槽位值，keys=只比键集
TABLES = (
    ("check_equipment_slots.py", "SLOT_OF", "slot"),
    ("check_set_reach.py", "SLOT_OF", "slot"),
    ("check_mob_equipment.py", "BASE_IDS", "keys"),
    ("gen_item_lang.py", "ZH", "keys"),
    ("gen_item_lang.py", "EN", "keys"),
)
MISSING = object()


def first_line(exc: Exception) -> str:
    text = str(exc)
    return text.splitlines()[0] if text else exc.__class__.__name__


def authority(root: str):
    path = os.path.join(root, *ITEMBASE_REL.split("/"))
    try:
        with open(path, "r", encoding="utf-8", errors="replace") as fh:
            lines = fh.read().splitlines()
    except OSError:
        return None, ["ItemBase.java 读不到"]
    found = {}
    for line in lines:
        m = CONST_RE.match(line)
        if m:
            found.setdefault(m.group(2), (m.group(1), m.group(3), m.group(4)))
    if not found:
        return None, ["ItemBase 常量 0 个（正则失配，先查枚举写法）"]
    return found, []


def load_module(root: str, name: str):
    path = os.path.join(root, "tools", name)
    try:
        with open(path, "r", encoding="utf-8", errors="replace") as fh:
            return ast.parse(fh.read(), filename=path), None
    except Exception as exc:
        return None, first_line(exc)


def find_assign(tree: ast.Module, table: str):
    """模块级 Assign，目标名命中即可；不用正则抓 dict。"""
    for node in tree.body:
        if not isinstance(node, ast.Assign):
            continue
        if any(isinstance(t, ast.Name) and t.id == table for t in node.targets):
            return ast.literal_eval(node.value)
    return MISSING


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=ROOT)
    ap.add_argument("-v", action="store_true")
    opts = ap.parse_args()
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass

    auth, problems = authority(opts.root)
    if auth is None:
        if opts.v:
            print("权威 ItemBase.java（0 常量）· 派生表 SLOT_OF×2 / BASE_IDS / ZH / EN")
        for msg in problems:
            print(msg)
        print("共 0 个基底 · 0 张派生表 · 1 条问题")
        return 1

    ids = list(auth)
    cache, failed = {}, set()
    scanned = 0
    for name, table, kind in TABLES:
        scanned += 1
        if name in failed:
            continue
        if name not in cache:
            cache[name] = load_module(opts.root, name)
        tree, err = cache[name]
        if err is not None:
            failed.add(name)
            problems.append(f"{name}: 解析失败：{err}")
            continue
        try:
            value = find_assign(tree, table)
        except Exception as exc:
            problems.append(f"{name}: 解析失败：{first_line(exc)}")
            continue
        if value is MISSING:
            problems.append(f"{name}: 读不到 {table}（ast 里没这个赋值）")
            continue
        is_map = isinstance(value, dict)
        if kind == "slot" and not is_map:
            problems.append(f"{name}: 解析失败：{table} 不是字典")
            continue
        if kind == "keys" and not (is_map or isinstance(value, (set, list, tuple))):
            problems.append(f"{name}: 解析失败：{table} 不是字典/集合")
            continue
        keys = set(value.keys()) if is_map else set(value)
        for item_id in ids:
            if item_id not in keys:
                problems.append(f"{name}: {table} 缺 {item_id}（ItemBase 有、表里没有）")
            elif kind == "slot" and str(value[item_id]) != auth[item_id][2]:
                problems.append(
                    f"{name}: {table}[{item_id}] = {value[item_id]}，ItemBase 是 {auth[item_id][2]}"
                    "（槽位写错，modifier 挂到别的槽）"
                )
        for item_id in sorted(keys, key=str):
            if item_id not in auth:
                problems.append(f"{name}: {table} 多出 {item_id}（表里有、ItemBase 没有）")

    if opts.v:
        print(f"权威 ItemBase.java（{len(ids)} 常量）· 派生表 SLOT_OF×2 / BASE_IDS / ZH / EN")
    for msg in problems:
        print(msg)
    print(f"共 {len(ids)} 个基底 · {scanned} 张派生表 · {len(problems)} 条问题")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
