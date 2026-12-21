"""Thin NeoForge 21.1.257 client launcher for the rt-test game dir.

Mirrors what HMCL does: build classpath from the version json, substitute the
placeholders, exec java. No launcher GUI, no auth (offline server).
"""
import json
import os
import platform
import subprocess
import sys

import os as _os
MC = _os.environ.get("RETTALE_MC", r"E:\client\赤物语N客户端-0.0.1\.minecraft")
GAME = _os.environ.get("RETTALE_GAME", r"E:\client\rt-test")
VER = _os.environ.get("RETTALE_VER", "1.21.1-NeoForge")
JAVA = _os.environ.get("RETTALE_JAVA", r"C:\Program Files\Java\jdk-21\bin\java.exe")
SERVER = sys.argv[1] if len(sys.argv) > 1 else "127.0.0.1:25567"

d = json.load(open(os.path.join(MC, "versions", VER, VER + ".json"), encoding="utf-8"))


FEATS = {"has_custom_resolution": True, "has_quick_plays_support": False,
         "is_quick_play_multiplayer": False, "is_demo_user": False,
         "is_quick_play_singleplayer": False, "is_quick_play_realms": False}


def rules_allow(rules):
    if not rules:
        return True
    allowed = False
    for r in rules:
        os_ = r.get("os") or {}
        feats = r.get("features") or {}
        match = True
        if "name" in os_ and os_["name"] not in ("windows", platform.system().lower()):
            match = False
        if "arch" in os_:
            match = match and (os_["arch"] == "x86_64" or platform.machine().lower() in ("amd64", "x86_64"))
        for k, v in feats.items():
            match = match and (FEATS.get(k) == v)
        if match:
            allowed = r.get("action") == "allow"
    return allowed


lib_dir = os.path.join(MC, "libraries")
cp = []
for l in d["libraries"]:
    if not rules_allow(l.get("rules")):
        continue
    art = (l.get("downloads") or {}).get("artifact") or {}
    path = art.get("path")
    if not path:
        g, a, v = l["name"].split(":")[:3]
        path = "/".join(g.split(".")) + "/%s/%s/%s-%s.jar" % (a, v, a, v)
    full = os.path.join(lib_dir, path.replace("/", os.sep))
    if os.path.exists(full):
        cp.append(full)
    else:
        print("[warn] missing library: " + path, flush=True)
cp.append(os.path.join(MC, "versions", VER, VER + ".jar"))

natives = os.path.join(MC, "versions", VER, "natives-windows-x86_64")
subs = {
    "natives_directory": natives,
    "library_directory": lib_dir,
    "classpath": ";".join(cp),
    "classpath_separator": ";",
    "launcher_name": "rt-test",
    "launcher_version": "1",
    "version_name": VER,
    "primary_jar_name": VER + ".jar",
    "auth_player_name": "AkiTest",
    "auth_uuid": "00000000000000000000000000000000",
    "auth_access_token": "0",
    "clientid": "0",
    "auth_xuid": "0",
    "user_type": "legacy",
    "version_type": "release",
    "game_directory": GAME,
    "assets_root": os.path.join(MC, "assets"),
    "assets_index_name": "17",
    "resolution_width": "1280",
    "resolution_height": "720",
    "quickPlayPath": os.path.join(GAME, "quickplay.log"),
}


def sub(v):
    if isinstance(v, str):
        for k, val in subs.items():
            v = v.replace("${%s}" % k, str(val))
        return v
    return v


cmd = [JAVA, "-Xms1G", "-Xmx3G"]
for a in d["arguments"]["jvm"]:
    if isinstance(a, str):
        cmd.append(sub(a))
    elif rules_allow(a.get("rules")):
        cmd.extend(sub(x) for x in a["value"])
cmd.append(d["mainClass"])
for a in d["arguments"]["game"]:
    if isinstance(a, str):
        cmd.append(sub(a))
    elif rules_allow(a.get("rules")):
        cmd.extend(sub(x) for x in a["value"])
if SERVER:
    cmd.extend(["--quickPlayMultiplayer", SERVER])

print("[cmd] " + " ".join(cmd[:6]) + " ... (" + str(len(cp)) + " cp entries)", flush=True)
os.makedirs(GAME, exist_ok=True)
sys.exit(subprocess.call(cmd, cwd=GAME))
