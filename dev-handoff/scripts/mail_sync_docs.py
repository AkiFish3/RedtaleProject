"""把 srv 侧的长期文档与 Wiki 镜像进中转仓（赤物语 srv 侧）。

仓库根 = D:\\redtale-ops\\_mailbox

    docs/    长期文档镜像（规划、规则、研究、流水账、旧账号对话记录、前史摘要）
    wiki/    Wiki 只读镜像（页面全量 + app.py + style.css + README）

设计取舍
- 只镜像，不编辑：真正的编辑仍然在 E:\\server-wiki 与 D:\\redtale-ops 里做，
  仓库里的这两棵树是**产物**，下次同步整体覆盖。手工改仓库里的副本会在下一轮被冲掉。
- 不镜像 secrets：`data/mc.json`（RCON 口令）、`data/inbox_token`、`data/users.json`
  （玩家名 + UUID）一律不进仓库；构建时用它们的字面值做一次全量扫描，命中就删文件并报警。
- `wiki/tools/cloudflared.exe`（53 MB）、`vendor/`（bcrypt 轮子）、`*.bak*`、`__pycache__` 全部跳过。
- 体量：docs 约 3 MB、wiki 约 4 MB，首次提交后页面内容稳定（模组页无时间戳），
  日常增量只有几百字节。

子命令
    build        只重建 docs/ 与 wiki/，不动 git
    scan         只做敏感串扫描（读仓库现有内容）
    push [说明]  提交并推送 docs/ 与 wiki/
    sync         等价于 build + scan + push（默认）

任何一步失败都打印 `SKIP <原因>` 并以 0 退出：队列是周期任务，链路暂时不通
不该让整轮报错，下一轮会重试。
"""
import json
import os
import re
import shutil
import subprocess
import sys
from datetime import datetime

REPO = r"D:\redtale-ops\_mailbox"
OPS = r"D:\redtale-ops"
WIKI = r"E:\server-wiki"

DOCS = os.path.join(REPO, "docs")
WIKIDIR = os.path.join(REPO, "wiki")

# 源文件 → 目标相对路径（保留原名，文档内部的互相引用才不会被改坏）
DOC_MAP = [
    ("_srv_PLAN.md", "docs/_srv_PLAN.md"),
    ("_srv_PLAN_NEXT.md", "docs/_srv_PLAN_NEXT.md"),
    ("_srv_BACKLOG.md", "docs/_srv_BACKLOG.md"),
    ("_srv_REQUESTS.md", "docs/_srv_REQUESTS.md"),
    ("_srv_RULES.md", "docs/_srv_RULES.md"),
    ("_srv_LESSONS.md", "docs/_srv_LESSONS.md"),
    ("_srv_META_LOG.md", "docs/_srv_META_LOG.md"),
    ("_srv_RESEARCH.md", "docs/_srv_RESEARCH.md"),
    ("_srv_INBOX.md", "docs/_srv_INBOX.md"),
    ("_srv_QUEUE_BOARD.md", "docs/_srv_QUEUE_BOARD.md"),
    ("_srv_S5_NOTES.md", "docs/_srv_S5_NOTES.md"),
    ("_srv_S5_REQUESTS.md", "docs/_srv_S5_REQUESTS.md"),
    ("_srv_S5_WIKI.md", "docs/_srv_S5_WIKI.md"),
    ("_srv_MAIL/对话记录.md", "docs/mail/对话记录-srv侧.md"),
    # RedtaleProject 接口契约（2026-11-17 加）：dev 侧要替 S7 做文档复核，必须能读到「冻结了什么」。
    # 只镜像契约与口径类，不镜像 docs/ROUND-*.md（每轮流水，体量随轮次线性增长）。
    # 源在 E: 盘，用绝对路径；见 build_docs 里的 os.path.isabs 分支。
    (r"E:\RedtaleProject\PLAN.md", "docs/redtale/PLAN.md"),
    (r"E:\RedtaleProject\docs\CONTRACTS.md", "docs/redtale/CONTRACTS.md"),
    (r"E:\RedtaleProject\docs\DAMAGE-PIPELINE.md", "docs/redtale/DAMAGE-PIPELINE.md"),
    (r"E:\RedtaleProject\docs\ATTRIBUTE-REGISTRY.md", "docs/redtale/ATTRIBUTE-REGISTRY.md"),
    (r"E:\RedtaleProject\docs\ITEM-UPDATE.md", "docs/redtale/ITEM-UPDATE.md"),
    (r"E:\RedtaleProject\docs\ENCHANT-API.md", "docs/redtale/ENCHANT-API.md"),
    (r"E:\RedtaleProject\docs\SKILLS.md", "docs/redtale/SKILLS.md"),
    (r"E:\RedtaleProject\docs\TASKS.md", "docs/redtale/TASKS.md"),
]

SKIP_DIRS = {"tools", "vendor", "__pycache__", "logs", "data"}


def run(args, cwd=REPO, timeout=180, check=False):
    env = dict(os.environ)
    env["GIT_TERMINAL_PROMPT"] = "0"
    try:
        r = subprocess.run(["git"] + args, cwd=cwd, capture_output=True,
                           text=True, encoding="utf-8", errors="replace",
                           env=env, timeout=timeout)
    except FileNotFoundError:
        return 127, "", "git 未安装"
    except subprocess.TimeoutExpired:
        return 124, "", "git 超时"
    if check and r.returncode != 0:
        raise SystemExit("git %s 失败: %s" % (" ".join(args), (r.stderr or "").strip()[:300]))
    return r.returncode, r.stdout or "", r.stderr or ""


def is_junk(name):
    return (name.startswith(".") or ".bak" in name or name.endswith("~")
            or name in SKIP_DIRS)


def read_text(path):
    with open(path, encoding="utf-8", errors="replace") as f:
        return f.read()


def copy_file(src, dst):
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copyfile(src, dst)
    return os.path.getsize(dst)


def known_secrets():
    """从 srv 侧配置里取真实口令字面值，用于构建后的自检与就地打码。"""
    out = []
    mc = os.path.join(WIKI, "data", "mc.json")
    if os.path.exists(mc):
        try:
            d = json.loads(read_text(mc))
            v = d.get("rcon_password")
            if isinstance(v, str) and v.strip():
                out.append(v.strip())
        except Exception:
            pass
    tok = os.path.join(WIKI, "data", "inbox_token")
    if os.path.exists(tok):
        t = read_text(tok).strip()
        if t:
            out.append(t)
    return out


def build_docs():
    os.makedirs(DOCS, exist_ok=True)
    total, missing = 0, []
    for src, rel in DOC_MAP:
        # 绝对路径原样用（RedtaleProject 在 E: 盘，不在 OPS 下）；其余相对 OPS
        s = src if os.path.isabs(src) else os.path.join(OPS, src)
        if not os.path.exists(s):
            missing.append(src)
            continue
        total += copy_file(s, os.path.join(REPO, rel))
    print("DOCS %d 个文件 / %.1f MB" % (len(DOC_MAP) - len(missing), total / 1048576.0))
    if missing:
        print("SKIP 源文件缺失: %s" % ", ".join(missing))
    # 「进行中」与「长期文档」节奏不同，单独生成；失败不阻断本函数（同步文档比它重要）
    try:
        import gen_progress
        gen_progress.main_once()
        print("PROGRESS docs/redtale/PROGRESS-srv.md 已重建")
    except Exception as e:                                    # noqa: BLE001
        print("SKIP 进展页生成失败: %s" % e)
    return total


def build_wiki():
    if not os.path.isdir(WIKI):
        print("SKIP Wiki 目录不存在: %s" % WIKI)
        return 0
    total, n = 0, 0
    # 站点本体
    for name in ("app.py", "README.md", "mcaccounts.py", "mcauth.py", "social.py",
                 "wiki_service.pyw"):
        s = os.path.join(WIKI, name)
        if os.path.exists(s):
            total += copy_file(s, os.path.join(WIKIDIR, name))
            n += 1
    for name in ("style.css",):
        s = os.path.join(WIKI, "static", name)
        if os.path.exists(s):
            total += copy_file(s, os.path.join(WIKIDIR, "static", name))
            n += 1
    # 页面全量
    pages_src = os.path.join(WIKI, "data", "pages")
    pages_dst = os.path.join(WIKIDIR, "pages")
    if os.path.isdir(pages_src):
        os.makedirs(pages_dst, exist_ok=True)
        live = set()
        for name in sorted(os.listdir(pages_src)):
            if not name.endswith(".md") or is_junk(name):
                continue
            live.add(name)
            total += copy_file(os.path.join(pages_src, name),
                               os.path.join(pages_dst, name))
            n += 1
        # 源里已删除的页面，镜像里也删掉，避免堆积幽灵页
        for name in os.listdir(pages_dst):
            if name not in live:
                os.remove(os.path.join(pages_dst, name))
    print("WIKI %d 个文件 / %.1f MB（页面 %d）" % (
        n, total / 1048576.0, len(os.listdir(pages_dst)) if os.path.isdir(pages_dst) else 0))
    write_wiki_manifest()
    return total


def write_wiki_manifest():
    pages_dst = os.path.join(WIKIDIR, "pages")
    if not os.path.isdir(pages_dst):
        return
    names = sorted(os.listdir(pages_dst))
    hand = [x for x in names if not x.startswith("mod-")]
    mods = [x for x in names if x.startswith("mod-")]
    lines = [
        "# Wiki 镜像说明",
        "",
        "> 本目录是 `E:\\server-wiki` 的**只读镜像**，由 `D:\\redtale-ops\\mail_sync_docs.py` 生成。",
        "> 要改内容请改服务器上那份（或在 Wiki 网页里改），不要改这里——下一轮同步会整体覆盖。",
        "",
        "同步时间：%s" % datetime.now().strftime("%Y-%m-%d %H:%M"),
        "",
        "## 体量",
        "",
        "| 项 | 数量 |",
        "|---|---|",
        "| 手写页面 | %d |" % len(hand),
        "| 模组页面（自动生成） | %d |" % len(mods),
        "| 合计 | %d |" % len(names),
        "",
        "## 手写页面",
        "",
    ]
    for x in hand:
        lines.append("- `%s`" % x[:-3])
    lines += [
        "",
        "## 模组页面",
        "",
        "`pages/mod-*.md` 由 S5 队列从模组 jar 自动生成（含 `mod-<id>-1201.md` 这类旧服存档页），",
        "内容稳定、不带你我手写的判断，所以整棵一起镜像、不做二次整理。",
        "",
        "## 未镜像的内容",
        "",
        "| 路径 | 原因 |",
        "|---|---|",
        "| `data/mc.json` | 含 RCON 口令与账号库路径 |",
        "| `data/users.json` | 含玩家名与 UUID |",
        "| `data/inbox_token` | 收件箱写入口令 |",
        "| `data/tunnel_url.txt` | 临时公网地址，每次重启都变 |",
        "| `tools/cloudflared.exe` | 53 MB 二进制 |",
        "| `vendor/` | bcrypt 轮子，可用 pip 重装 |",
        "",
        "## 怎么在本机跑起来",
        "",
        "1. 装 Python 3.9+，`pip install bcrypt`（或把 `vendor\\bcrypt` 拷回去）",
        "2. 在 `data\\` 里补 `mc.json`（`easyauth_db` 指向 EasyAuth 的 SQLite）",
        "3. `python app.py`，浏览器开 <http://127.0.0.1:8080>",
        "",
        "登录靠 EasyAuth 账号库；没有那一份库就只能是游客视图（可读、不能留言）。",
    ]
    with open(os.path.join(WIKIDIR, "MANIFEST.md"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")


TEXT_EXT = (".md", ".py", ".css", ".json", ".txt", ".pyw")


def redact_tree(root, secrets):
    """把口令字面值就地替换成 ***，返回被打码的文件列表。

    镜像里最典型的来源是 `mcauth.py` 里写死的 rcon 默认值——源码本身该改，
    但在改之前镜像不能把口令带进仓库。
    """
    touched = []
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if not is_junk(d)]
        for name in filenames:
            if is_junk(name) or not name.endswith(TEXT_EXT):
                continue
            p = os.path.join(dirpath, name)
            text = read_text(p)
            hit = [s for s in secrets if s and s in text]
            if not hit:
                continue
            for s in hit:
                text = text.replace(s, "***")
            with open(p, "w", encoding="utf-8", newline="\n") as f:
                f.write(text)
            touched.append(os.path.relpath(p, root))
    return touched


def scan(root, secrets):
    """扫真实口令字面值 + 常见凭据关键字。返回命中列表。"""
    pats = [re.compile(r"(?i)\b(rcon[_-]?password|api[_-]?key|secret[_-]?key|access[_-]?token)\b"
                       r"\s*[:=]\s*\S+")]
    hits = []
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if not is_junk(d)]
        for name in filenames:
            if is_junk(name) or not name.endswith((".md", ".py", ".css", ".json", ".txt")):
                continue
            p = os.path.join(dirpath, name)
            try:
                text = read_text(p)
            except Exception:
                continue
            for s in secrets:
                if s and s in text:
                    hits.append((p, "口令字面值命中"))
            for pat in pats:
                for line in text.splitlines():
                    if "***" in line:        # 已打码的占位符不算命中
                        continue
                    m = pat.search(line)
                    if m:
                        hits.append((p, "凭据关键字: %s" % m.group(0)[:40]))
                        break
    return hits


def cmd_build():
    build_docs()
    build_wiki()
    secrets = known_secrets()
    for sub in ("docs", "wiki"):
        touched = redact_tree(os.path.join(REPO, sub), secrets)
        for rel in touched:
            print("REDACT %s/%s" % (sub, rel))
    return 0


def cmd_scan():
    # 只扫即将提交的 docs/ 与 wiki/ 子树。mail/inbox/ 是 S3 信箱域，
    # 里面 dev 规则包示例会带 `access_token=SECRET` 这类占位串，会误伤整轮推送。
    secrets = known_secrets()
    hits = scan(os.path.join(REPO, "docs"), secrets)
    hits += scan(os.path.join(REPO, "wiki"), secrets)
    if not hits:
        print("SCAN clean")
        return 0
    for p, why in hits[:20]:
        print("SCAN HIT %s  (%s)" % (os.path.relpath(p, REPO), why))
    print("SCAN %d 处命中，已中止。确认后人工处理再推。" % len(hits))
    return 1


def cmd_push(msg=None):
    # 1) 有未提交变更则先提交
    code, out, _ = run(["status", "--porcelain", "--", "docs", "wiki"])
    if out.strip():
        changed = len(out.strip().splitlines())
        run(["add", "-A", "--", "docs", "wiki"])
        stamp = datetime.now().strftime("%Y-%m-%d %H:%M")
        message = "docs: %s（%s，%d 个文件）" % (msg or "同步规划与 Wiki 镜像", stamp, changed)
        code, out, err = run(["commit", "-m", message])
        if code != 0:
            print("FAIL 提交失败: %s" % (err.strip()[:200] or out.strip()[:200]))
            return 0
    # 2) 无远端则只留本地提交
    _, rem, _ = run(["remote", "-v"])
    if not rem.strip():
        print("OK 已提交（无远端，未推送）")
        return 0
    # 3) 只要有领先提交就推送（覆盖「上次提交成功但推送失败」的悬空态）
    code, out, _ = run(["rev-list", "--count", "@{u}..HEAD"])
    ahead = out.strip() if (code == 0 and out.strip().isdigit()) else "0"
    if ahead == "0":
        print("PUSH nothing（无领先提交）")
        return 0
    code, out, err = run(["push", "origin", "HEAD"], timeout=300)
    if code != 0:
        print("SKIP 推送失败（下轮重试）: %s" % err.strip()[:200])
        return 0
    print("PUSH OK")
    return 0


def main(argv):
    if not os.path.isdir(os.path.join(REPO, ".git")):
        print("SKIP 仓库未初始化: %s" % REPO)
        return 0
    cmd = argv[1] if len(argv) > 1 else "sync"
    if cmd == "build":
        return cmd_build()
    if cmd == "scan":
        return cmd_scan()
    if cmd == "push":
        return cmd_push(" ".join(argv[2:]).strip() or None)
    if cmd == "sync":
        cmd_build()
        if cmd_scan() != 0:
            return 0
        return cmd_push(" ".join(argv[2:]).strip() or None)
    print("用法: mail_sync_docs.py [build|scan|push [说明]|sync [说明]]")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
