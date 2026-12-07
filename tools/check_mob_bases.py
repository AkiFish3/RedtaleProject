"""怪物原型三向对账：MobSpec.BASES ↔ RedtaleEntities.PROTOS ↔ check_mobs.BASES（T-0170）。
只读三份名单，不读 mobs/*.json5；退出码 0=干净 1=有问题。"""
from __future__ import annotations
import argparse
import ast
import os
import re
import sys

SPEC_RE = re.compile(r"BASES\s*=\s*Set\.of\(([^)]*)\)", re.S)
STR_RE = re.compile(r'"([^"]+)"')
PROTO_RE = re.compile(r'new Proto\("([^"]+)"')
SPEC_REL = os.path.join("src", "main", "java", "com", "redtale", "project", "mobs", "MobSpec.java")
ENT_REL = os.path.join("src", "main", "java", "com", "redtale", "project", "mobs", "RedtaleEntities.java")
RULER_REL = os.path.join("tools", "check_mobs.py")


def read_text(path: str):
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        return f.read()


def parse_spec(text: str) -> list[str]:
    m = SPEC_RE.search(text)
    return STR_RE.findall(m.group(1)) if m else []


def parse_protos(text: str) -> list[str]:
    return PROTO_RE.findall(text)


def parse_ruler(path: str) -> tuple[set | None, str | None]:
    """返回 (集合, 错误行)；错误时集合 None。"""
    try:
        text = read_text(path)
    except OSError:
        return None, "check_mobs.py 读不到"
    try:
        tree = ast.parse(text)
    except Exception as ex:
        return None, "check_mobs.py: 解析失败：" + str(ex).splitlines()[0]
    for node in tree.body:
        if not isinstance(node, ast.Assign):
            continue
        if not any(isinstance(t, ast.Name) and t.id == "BASES" for t in node.targets):
            continue
        try:
            value = ast.literal_eval(node.value)
        except Exception as ex:
            return None, "check_mobs.py: 解析失败：" + str(ex).splitlines()[0]
        if isinstance(value, (set, frozenset, list, tuple)):
            return set(value), None
        return None, "check_mobs.py: 解析失败：BASES 不是集合字面量"
    return None, "check_mobs.py: 读不到 BASES（ast 里没这个赋值）"


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="怪物原型三向对账")
    ap.add_argument("--root", default=os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    ap.add_argument("-v", action="store_true")
    args = ap.parse_args(argv)
    root = os.path.abspath(args.root)

    try:
        spec_text = read_text(os.path.join(root, SPEC_REL))
    except OSError:
        print("MobSpec.java 读不到")
        print("共 0 个原型 · 0 份名单 · 1 条问题")
        return 1
    bases = parse_spec(spec_text)
    if not bases:
        print("MobSpec 常量 0 个（正则失配，先查枚举写法）")
        print("共 0 个原型 · 0 份名单 · 1 条问题")
        return 1

    try:
        ent_text = read_text(os.path.join(root, ENT_REL))
    except OSError:
        print("RedtaleEntities.java 读不到")
        print("共 0 个原型 · 0 份名单 · 1 条问题")
        return 1
    protos = parse_protos(ent_text)
    if not protos:
        print("RedtaleEntities Proto 0 个（正则失配，先查 new Proto 写法）")
        print("共 0 个原型 · 0 份名单 · 1 条问题")
        return 1

    if args.v:
        print("权威 MobSpec.BASES（%d）· RedtaleEntities Proto（%d）· 派生 check_mobs.BASES"
              % (len(bases), len(protos)))

    probs = []
    base_set, proto_set = set(bases), set(protos)
    for ident in sorted(base_set - proto_set):
        probs.append("MobSpec.BASES 多出 %s（BASES 有、RedtaleEntities 没注册）" % ident)
    for ident in sorted(proto_set - base_set):
        probs.append("MobSpec.BASES 缺原型 %s（RedtaleEntities 注册了、BASES 没有）" % ident)

    ruler, err = parse_ruler(os.path.join(root, RULER_REL))
    if err:
        probs.append(err)
    else:
        for ident in sorted(ruler - base_set):
            probs.append("check_mobs.py: BASES 多出 %s（尺里有、MobSpec 没有）" % ident)
        for ident in sorted(base_set - ruler):
            probs.append("check_mobs.py: BASES 缺原型 %s（MobSpec 有、尺里没有）" % ident)

    for line in probs:
        print(line)
    print("共 %d 个原型 · 3 份名单 · %d 条问题" % (len(bases), len(probs)))
    return 1 if probs else 0


if __name__ == "__main__":
    sys.exit(main())
