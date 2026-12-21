#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""wiki_inbox.py —— 自动队列向「待拍板」页面写条目的唯一入口。

设计原则
--------
1. 优先走 wiki 的 HTTP 写入口 `POST /api/inbox`（服务端持锁、去重、原子落盘），
   这就是「用编辑的方式」——不自己拼文件、不抢写。
2. wiki 没开时退化为直接写 `data/pages/decisions.md`，格式一模一样，
   用 lock 文件串行化；下一次 wiki 起来照样能看到。
   **任何情况下都不启动 wiki**（会话里起的进程会被回收，这是已知坑）。
3. 写不进去就退化为在 stderr 打一行 `INBOX SKIP`，绝不抛异常拖垮队列。

用法
----
    python wiki_inbox.py add --queue S2 --title "标题" \
        --question "要我定什么" \
        --option "A|方案 A 的说明" --option "B|方案 B 的说明" \
        --default "不拍板就按 B 走" --link mobs

    python wiki_inbox.py list [--open] [--queue S2] [--json]
    python wiki_inbox.py resolve <KEY> --note "按 A 走" [--by S2]
    python wiki_inbox.py health
"""
import argparse
import json
import os
import re
import socket
import sys
import time
import urllib.request
import urllib.error

WIKI_DIR = os.environ.get("REDTALE_WIKI_DIR", r"E:\server-wiki")
BASE = os.environ.get("REDTALE_WIKI", "http://127.0.0.1:8080")
PAGE = os.path.join(WIKI_DIR, "data", "pages", "decisions.md")
TOKEN_FILE = os.path.join(WIKI_DIR, "data", "inbox_token")
LOCK_FILE = os.path.join(WIKI_DIR, "data", ".inbox.lock")
PENDING_HEAD = "\n## 待处理"
DONE_HEAD = "\n## 已定"
EMPTY_MARK = "（暂无）"
KEY_RE = re.compile(r"<!--\s*inbox:key=([^\s>]+)\s*-->")


def token():
    t = os.environ.get("REDTALE_INBOX_TOKEN", "").strip()
    if t:
        return t
    try:
        with open(TOKEN_FILE, "r", encoding="utf-8") as f:
            return f.read().strip()
    except OSError:
        return ""


def _http(path, payload=None, timeout=4.0):
    url = BASE.rstrip("/") + path
    data = None
    headers = {"X-Inbox-Token": token()}
    if payload is not None:
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json; charset=utf-8"
    req = urllib.request.Request(url, data=data, headers=headers,
                                 method="POST" if data else "GET")
    # 本机开了 HTTP_PROXY（127.0.0.1:58360），不去掉的话访问 127.0.0.1 会被代理拦成 502
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    with opener.open(req, timeout=timeout) as r:
        return json.loads(r.read().decode("utf-8"))


# ------------------------------------------------------------------ 本地兜底

class FileLock:
    def __init__(self, path, timeout=8.0):
        self.path = path
        self.timeout = timeout
        self.fd = None

    def __enter__(self):
        end = time.time() + self.timeout
        while True:
            try:
                self.fd = os.open(self.path, os.O_CREAT | os.O_EXCL | os.O_WRONLY)
                os.write(self.fd, str(os.getpid()).encode())
                return self
            except FileExistsError:
                # 超过 60 秒的锁视为残留
                try:
                    if time.time() - os.path.getmtime(self.path) > 60:
                        os.remove(self.path)
                        continue
                except OSError:
                    pass
                if time.time() > end:
                    raise TimeoutError("拿不到 inbox 锁：" + self.path)
                time.sleep(0.15)

    def __exit__(self, *exc):
        try:
            if self.fd is not None:
                os.close(self.fd)
        finally:
            try:
                os.remove(self.path)
            except OSError:
                pass


def _sections(raw):
    i1, i2 = raw.find(PENDING_HEAD), raw.find(DONE_HEAD)
    if i1 < 0 or i2 < 0 or i2 < i1:
        return None
    return raw[:i1], raw[i1:i2], raw[i2:]


def _drop_mark(s):
    return re.sub(r"(?m)^" + EMPTY_MARK + r"[ \t]*\n?", "", s)


def _write(path, text):
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    os.replace(tmp, path)


def file_add(item):
    with FileLock(LOCK_FILE):
        with open(PAGE, "r", encoding="utf-8") as f:
            raw = f.read()
        key = item["key"]
        if key in KEY_RE.findall(raw):
            return "dup", key
        parts = _sections(raw)
        if not parts:
            return "bad-page", key
        pre, pending, done = parts
        lines = ["", "### %s · %s" % (key, item["title"]),
                 "- 队列：%s" % item["queue"],
                 "- 时间：%s" % item["time"]]
        if item.get("question"):
            lines.append("- 问题：" + item["question"])
        opts = [o for o in item.get("options") or [] if o]
        if opts:
            lines.append("- 选项：" + " ／ ".join(opts))
        lines.append("- 默认：" + (item.get("default") or "不拍板就什么都不做"))
        if item.get("links"):
            lines.append("- 相关：" + " ".join("[[%s]]" % l for l in item["links"]))
        lines.append("- 拍板：_待填_")
        lines.append("<!-- inbox:key=%s -->" % key)
        pending = _drop_mark(pending).rstrip("\n") + "\n" + "\n".join(lines) + "\n"
        _write(PAGE, pre + pending + "\n" + done.lstrip("\n"))
    return "ok", key


def file_resolve(key, note, by=""):
    with FileLock(LOCK_FILE):
        with open(PAGE, "r", encoding="utf-8") as f:
            raw = f.read()
        pat = (r"(?ms)^### [^\n]*\n(?:(?!^### |^## ).*\n)*?"
               + re.escape("<!-- inbox:key=%s -->" % key) + r"[^\n]*\n")
        m = re.search(pat, raw)
        if not m:
            return "missing"
        block = m.group(0)
        raw = raw[:m.start()] + raw[m.end():]
        if "- 拍板：_待填_" in block:
            block = block.replace("- 拍板：_待填_", "- 拍板：" + note, 1)
        else:
            block = block.rstrip("\n") + "\n- 拍板：" + note + "\n"
        arch = "- 归档：%s%s\n" % (time.strftime("%Y-%m-%d %H:%M"),
                                  (" · " + by) if by else "")
        block = block.rstrip("\n") + "\n"
        i = block.find("<!-- inbox:key=")
        block = (block[:i] + arch + block[i:]) if i >= 0 else (block + arch)
        parts = _sections(raw)
        if not parts:
            return "bad-page"
        pre, pending, done = parts
        _write(PAGE, pre + pending.rstrip("\n") + "\n\n"
               + _drop_mark(done).rstrip("\n") + "\n\n" + block)
    return "ok"


def file_items():
    try:
        with open(PAGE, "r", encoding="utf-8") as f:
            raw = f.read()
    except OSError:
        return []
    parts = _sections(raw)
    if not parts:
        return []
    out = []
    for section, status in ((parts[1], "open"), (parts[2], "done")):
        for chunk in re.split(r"(?m)^### ", section)[1:]:
            chunk = chunk.rstrip()
            if not chunk:
                continue
            lines = chunk.split("\n")
            fields = {}
            for ln in lines[1:]:
                m = re.match(r"-\s*([^：:]{1,6})[：:]\s*(.*)$", ln)
                if m:
                    fields[m.group(1).strip()] = m.group(2).strip()
            km = KEY_RE.search(chunk)
            out.append({
                "status": status, "title": lines[0].strip(),
                "key": km.group(1) if km else "",
                "queue": fields.get("队列", ""), "time": fields.get("时间", ""),
                "question": fields.get("问题", ""), "options": fields.get("选项", ""),
                "default": fields.get("默认", ""), "decision": fields.get("拍板", ""),
            })
    return out


# ------------------------------------------------------------------ 命令

def wiki_alive():
    try:
        s = socket.create_connection(("127.0.0.1", 8080), timeout=1.2)
        s.close()
        return True
    except OSError:
        return False


def make_key(queue):
    tag = re.sub(r"[^A-Za-z0-9]+", "", (queue or "Q").split("·")[0]) or "Q"
    return "%s-%s" % (tag, time.strftime("%Y%m%d-%H%M%S"))


def cmd_add(a):
    queue = a.queue.strip()
    opts = []
    for raw in a.option or []:
        opts.append(raw.replace("|", " ").strip())
    item = {
        "queue": queue,
        "title": a.title.strip(),
        "question": (a.question or "").strip(),
        "options": opts,
        "default": (a.default or "").strip(),
        "links": a.link or [],
        "key": a.key or make_key(queue),
        "time": time.strftime("%Y-%m-%d %H:%M"),
    }
    if wiki_alive():
        try:
            r = _http("/api/inbox", dict(item, action="add"))
            if r.get("ok"):
                print("INBOX OK %s src=api %s" % (r.get("key") or item["key"], r.get("msg") or ""))
                return 0
            print("INBOX ERR api: %s" % r.get("msg"), file=sys.stderr)
        except Exception as e:
            print("INBOX ERR api: %s" % e, file=sys.stderr)
    status, key = file_add(item)
    if status == "ok":
        print("INBOX OK %s src=file（wiki 未运行，已直接落盘）" % key)
        return 0
    if status == "dup":
        print("INBOX DUP %s" % key)
        return 0
    print("INBOX SKIP 无法写入：%s" % status, file=sys.stderr)
    return 1


def cmd_list(a):
    items = None
    if wiki_alive():
        try:
            r = _http("/api/inbox")
            if r.get("ok"):
                items = r["open"] + r["done"]
        except Exception:
            items = None
    if items is None:
        items = file_items()
    if a.queue:
        items = [i for i in items if a.queue in (i.get("queue") or "")]
    if a.open:
        items = [i for i in items if i["status"] == "open"]
    if a.json:
        print(json.dumps(items, ensure_ascii=False, indent=2))
        return 0
    if not items:
        print("INBOX EMPTY")
        return 0
    for i in items:
        flag = "待" if i["status"] == "open" else "定"
        print("[%s] %s | %s | %s | %s" % (flag, i["key"], i.get("queue", ""),
                                          i["title"], i.get("decision", "")))
    return 0


def cmd_resolve(a):
    note = a.note.strip()
    if wiki_alive():
        try:
            r = _http("/api/inbox", {"action": "resolve", "key": a.key,
                                     "note": note, "by": a.by or ""})
            if r.get("ok"):
                print("INBOX RESOLVED %s src=api" % a.key)
                return 0
            print("INBOX ERR api: %s" % r.get("msg"), file=sys.stderr)
        except Exception as e:
            print("INBOX ERR api: %s" % e, file=sys.stderr)
    st = file_resolve(a.key, note, a.by or "")
    if st == "ok":
        print("INBOX RESOLVED %s src=file" % a.key)
        return 0
    print("INBOX SKIP resolve: %s" % st, file=sys.stderr)
    return 1


def cmd_health(a):
    alive = wiki_alive()
    print("wiki=%s base=%s page=%s token=%s" % (
        "up" if alive else "down", BASE,
        "ok" if os.path.isfile(PAGE) else "missing",
        "ok" if token() else "missing"))
    return 0 if alive else 1


def main():
    p = argparse.ArgumentParser(description="向 wiki「待拍板」页面写条目")
    sub = p.add_subparsers(dest="cmd", required=True)

    a = sub.add_parser("add")
    a.add_argument("--queue", required=True, help="S1/S2/S3/S4/S5 或带名字")
    a.add_argument("--title", required=True)
    a.add_argument("--question", default="")
    a.add_argument("--option", action="append", help="格式 A|说明，可多次")
    a.add_argument("--default", default="")
    a.add_argument("--link", action="append", help="站内页面 slug，可多次")
    a.add_argument("--key", default="")
    a.set_defaults(func=cmd_add)

    l = sub.add_parser("list")
    l.add_argument("--open", action="store_true")
    l.add_argument("--queue", default="")
    l.add_argument("--json", action="store_true")
    l.set_defaults(func=cmd_list)

    r = sub.add_parser("resolve")
    r.add_argument("key")
    r.add_argument("--note", required=True)
    r.add_argument("--by", default="")
    r.set_defaults(func=cmd_resolve)

    h = sub.add_parser("health")
    h.set_defaults(func=cmd_health)

    args = p.parse_args()
    sys.exit(args.func(args))


if __name__ == "__main__":
    main()
