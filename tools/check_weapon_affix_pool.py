"""武器词条池基底覆盖面尺（T-0148 / R153）：带 weapon_attributes 的武器必须命中至少一个池。

AffixRoller.poolFor() 找不到池时返回 null、零 WARN，武器静默零词条；
check_affix_reach 只数池内段数、不数基底。本尺只读 defaults，不接线、不启服。
用法：
    python tools/check_weapon_affix_pool.py [--dir <defaults目录>] [-v]
退出码：0 = 0 条问题；1 = 有问题（含解析失败）。
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from check_progress import clean_json5  # noqa: E402

DEFAULT_DIR = "src/main/resources/redtale/defaults"


def _load(path: Path):
    return json.loads(clean_json5(path.read_text(encoding="utf-8")))


def _pools(directory: Path, problems: list[str]) -> list[tuple[str, set[str]]]:
    """按文件名字典序返回 (池 id, applies_to 集合)，与 poolFor 的配置顺序等价。"""
    found = []
    for path in sorted((directory / "affix_pools").glob("*.json5")):
        try:
            data = _load(path)
        except Exception as ex:
            problems.append("  %s: 解析失败 %s" % (path.name, ex))
            continue
        applies = data.get("applies_to") or []
        if not isinstance(applies, list):
            applies = []
        found.append((data.get("id") or path.stem, {str(x) for x in applies}))
    return found


def _hit(base: str, pool_list: list[tuple[str, set[str]]]) -> str | None:
    for pool_id, applies in pool_list:
        if "*" in applies or base in applies or "redtale_project:" + base in applies:
            return pool_id
    return None


def main() -> int:
    parser = argparse.ArgumentParser(description="武器词条池基底覆盖面尺")
    parser.add_argument("--dir", default=DEFAULT_DIR)
    parser.add_argument("-v", action="store_true", help="逐件打印命中情况")
    args = parser.parse_args()

    directory = Path(args.dir)
    problems: list[str] = []
    pool_list = _pools(directory, problems)
    pool_ids = ", ".join(sorted(pool_id for pool_id, _ in pool_list))
    total = hit_count = 0

    for path in sorted((directory / "items").glob("*.json5")):
        try:
            data = _load(path)
        except Exception as ex:
            problems.append("  %s: 解析失败 %s" % (path.name, ex))
            continue
        if not data.get("weapon_attributes"):
            continue
        total += 1
        item_id = data.get("id") or path.stem
        base = data.get("base")
        if not base:
            problems.append("  %s %s: 缺 base 字段" % (item_id, path.stem))
            continue
        base = str(base)
        pool_id = _hit(base, pool_list)
        if args.v:
            print("  %s %s · 池 %s" % (item_id, base, pool_id) if pool_id
                  else "  %s %s · 无池" % (item_id, base))
        if pool_id:
            hit_count += 1
        else:
            problems.append(
                "  %s %s: 基底 %s 未命中任何词条池（现有池：%s）"
                % (item_id, base, base, pool_ids)
            )

    for problem in problems:
        print(problem)
    print("共 %d 件武器 · %d 命中词条池 · %d 条问题" % (total, hit_count, len(problems)))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
