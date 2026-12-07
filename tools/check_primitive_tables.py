"""原语 id → 三类别 5 份名单对账（T-0171）：Java 实现 ↔ 4 张手抄 Python 表。
只读源码/脚本，不读配置；退出码 0=干净 1=有问题。"""
from __future__ import annotations
import argparse
import ast
import os
import re
import sys

BUILTIN_REL = os.path.join("src", "main", "java", "com", "redtale", "project", "core", "script", "builtin")
TYPE_RE = re.compile(r"\b(?:class|record)\s+\w+[^;{]*?\bimplements\s+([A-Za-z0-9_.,\s]+)", re.S)
ID_RE = re.compile(r'public\s+String\s+id\s*\(\s*\)\s*\{\s*return\s*"([^"]+)"', re.S)
KIND_OF = {"EffectType": "effect", "ConditionType": "condition", "TriggerType": "trigger"}
KINDS = ("effect", "condition", "trigger")
SCRIPT_VARS = ("EFFECTS", "CONDITIONS", "TRIGGERS")


def read_text(path: str) -> str:
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        return f.read()


def java_ids(root: str):
    """返回 ({类别: id 集合}, 错误行或 None)。无 implements 的文件整份跳过。"""
    try:
        files = sorted(f for f in os.listdir(os.path.join(root, BUILTIN_REL)) if f.endswith(".java"))
    except OSError:
        return None, "builtin 目录读不到"
    found = {kind: set() for kind in KINDS}
    for name in files:
        try:
            text = read_text(os.path.join(root, BUILTIN_REL, name))
        except OSError:
            continue
        m = TYPE_RE.search(text)
        if not m:
            continue
        kinds = [KIND_OF[t.strip()] for t in m.group(1).split(",") if t.strip() in KIND_OF]
        for ident in ID_RE.findall(text):
            for kind in kinds:
                found[kind].add(ident)
    if not any(found.values()):
        return None, "builtin 目录里 0 个原语实现（正则失配，先查 implements 写法）"
    return found, None


def py_module(path: str, filename: str):
    """整文件读/解析失败只报一条；成功返回 (ast 树, None)。"""
    try:
        text = read_text(path)
    except OSError:
        return None, filename + " 读不到"
    try:
        return ast.parse(text), None
    except Exception as ex:
        return None, filename + ": 解析失败：" + str(ex).splitlines()[0]


def py_table(tree, filename: str, var: str):
    """模块级 Assign + literal_eval；禁用正则抓集合。"""
    for node in tree.body:
        if not isinstance(node, ast.Assign):
            continue
        if not any(isinstance(t, ast.Name) and t.id == var for t in node.targets):
            continue
        try:
            value = ast.literal_eval(node.value)
        except Exception as ex:
            return None, filename + ": 解析失败：" + str(ex).splitlines()[0]
        if isinstance(value, (set, frozenset, list, tuple)):
            return set(value), None
        return None, filename + ": 解析失败：" + var + " 不是集合字面量"
    return None, filename + ": " + var + " 读不到（ast 里没这个赋值）"


def read_tables(tree, filename: str, vars_: tuple[str, ...]):
    tables, probs = {}, []
    for var in vars_:
        value, err = py_table(tree, filename, var)
        tables[var] = value
        if err:
            probs.append(err)
    return tables, probs


def diff(probs, left, right, filename: str, var: str, lhs: str, rhs: str, l_note: str, r_note: str):
    for ident in sorted(left - right):
        probs.append("%s: %s 多出 %s（%s）" % (filename, var, ident, l_note))
    for ident in sorted(right - left):
        probs.append("%s: %s 缺 %s（%s）" % (filename, var, ident, r_note))


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="原语白名单表五份对账")
    ap.add_argument("--root", default=os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    ap.add_argument("-v", action="store_true")
    args = ap.parse_args(argv)
    root = os.path.abspath(args.root)

    java, err = java_ids(root)
    if err:
        print(err)
        print("共 0 条 effect · 0 条 condition · 0 条 trigger · 0 份名单 · 1 条问题")
        return 1

    if args.v:
        print("权威 Java（effect %d · condition %d · trigger %d）· 派生 check_scripts.EFFECTS/CONDITIONS/TRIGGERS · check_skills.CONDITIONS"
              % tuple(len(java[k]) for k in KINDS))

    probs = []
    scripts, err = py_module(os.path.join(root, "tools", "check_scripts.py"), "check_scripts.py")
    script_tables = {}
    if err:
        probs.append(err)
        script_tables = {var: None for var in SCRIPT_VARS}
    else:
        script_tables, errs = read_tables(scripts, "check_scripts.py", SCRIPT_VARS)
        probs.extend(errs)

    skills, err = py_module(os.path.join(root, "tools", "check_skills.py"), "check_skills.py")
    skill_tables = {}
    if err:
        probs.append(err)
        skill_tables = {"CONDITIONS": None}
    else:
        skill_tables, errs = read_tables(skills, "check_skills.py", ("CONDITIONS",))
        probs.extend(errs)

    for kind, var in (("effect", "EFFECTS"), ("condition", "CONDITIONS"), ("trigger", "TRIGGERS")):
        table = script_tables.get(var)
        if table is None:
            continue
        diff(probs, table, java[kind], "check_scripts.py", var, "尺", "Java",
             "尺里有、Java 没实现", "Java 实现了、尺里没有")

    if script_tables.get("CONDITIONS") is not None and skill_tables.get("CONDITIONS") is not None:
        diff(probs, skill_tables["CONDITIONS"], script_tables["CONDITIONS"],
             "check_skills.py", "CONDITIONS", "尺", "check_scripts",
             "尺里有、check_scripts 没有", "check_scripts 有、尺里没有")

    for line in probs:
        print(line)
    print("共 %d 条 effect · %d 条 condition · %d 条 trigger · 5 份名单 · %d 条问题"
          % (len(java["effect"]), len(java["condition"]), len(java["trigger"]), len(probs)))
    return 1 if probs else 0


if __name__ == "__main__":
    sys.exit(main())
