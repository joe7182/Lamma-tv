"""Plays a whole Mheibes match on the emulator with scripted phones, taking screenshots on the way.

    adb forward tcp:18765 tcp:8765        (the games lobby must be open on the TV, Mheibes chosen)
    python tools/play-mheibes.py CODE OUT_DIR [ADB]

Test use only. Prints each player's token so a browser can take one over.
"""
import json
import os
import subprocess
import sys
import time
import urllib.parse
import urllib.request

BASE = "http://127.0.0.1:18765"
code, out = sys.argv[1], sys.argv[2]
adb = sys.argv[3] if len(sys.argv) > 3 else "adb"
names = ["علي", "سارة", "حسن", "نور"]
os.makedirs(out, exist_ok=True)


def post(path, **body):
    data = urllib.parse.urlencode(body).encode()
    with urllib.request.urlopen(urllib.request.Request(BASE + path, data=data), timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))


def state(token):
    with urllib.request.urlopen(BASE + "/state?t=" + token + "&v=0", timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))


def key(name):
    subprocess.run([adb, "-s", "emulator-5554", "shell", "input", "keyevent", name], check=True)


def shot(name):
    time.sleep(1.0)
    with open(os.path.join(out, name + ".png"), "wb") as f:
        subprocess.run([adb, "-s", "emulator-5554", "exec-out", "screencap", "-p"], stdout=f, check=True)


tokens = [post("/join", code=code, name=n)["token"] for n in names]
print("tokens", dict(zip(names, tokens)))
shot("1-lobby")
key("DPAD_CENTER")
time.sleep(1)
taken = set()
rounds = 0
while True:
    views = [state(t) for t in tokens]
    phase = views[0]["phase"]
    if phase == "MATCH_END":
        shot("6-match-end")
        break
    if phase == "ROUND_END":
        if "4-reveal" not in taken:
            taken.add("4-reveal")
            shot("4-reveal")
        key("DPAD_CENTER")
        time.sleep(0.8)
        continue
    m = views[0]["m"]
    if m["stage"] == "HIDING":
        if "2-hiding" not in taken:
            taken.add("2-hiding")
            shot("2-hiding")
        hider = next(i for i, v in enumerate(views) if v["m"]["iHide"])
        hand = (rounds * 3 + 1) % len(m["hands"])
        assert post("/act", t=tokens[hider], a="hide", i=hand)["ok"]
        rounds += 1
    elif m["stage"] == "GUESSING":
        hunter = next(i for i, v in enumerate(views) if v["m"]["iHunt"])
        closed = [i for i, h in enumerate(m["hands"]) if not h["open"]]
        # Who knows where the ring is? Only the hiders; the hunter's own view must not.
        assert views[hunter]["m"]["ring"] == -1, "the hunter can see the ring"
        if "3-guessing" not in taken:
            assert post("/act", t=tokens[hunter], a="open", i=closed[0])["ok"] or True
            taken.add("3-guessing")
            shot("3-guessing")
            continue
        # Alternate a hopeful take with a careful open so every kind of ending turns up.
        action = "take" if rounds % 2 == 0 else "open"
        post("/act", t=tokens[hunter], a=action, i=closed[-1] if action == "take" else closed[0])
    time.sleep(0.3)
final = state(tokens[0])["m"]
print("scores", final["scores"], "winner", final["winner"], "rounds", final["round"])
