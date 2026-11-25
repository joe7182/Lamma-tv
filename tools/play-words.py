"""Plays charades or the proverb quiz on the emulator with scripted phones, taking screenshots on the way.

    adb forward tcp:18765 tcp:8765        (the games lobby must be open on the TV, on the game to play)
    python tools/play-words.py charades|proverbs CODE OUT_DIR [ADB] [PLAYERS]

Test use only. It also checks what must stay secret: the word reaches only the actor's phone, and the right
ending reaches no phone before the answers are in.
"""
import json
import os
import subprocess
import sys
import time
import urllib.parse
import urllib.request

BASE = "http://127.0.0.1:18765"
game, code, out = sys.argv[1], sys.argv[2], sys.argv[3]
adb = sys.argv[4] if len(sys.argv) > 4 else "adb"
count = int(sys.argv[5]) if len(sys.argv) > 5 else 4
names = ["علي", "سارة", "حسن", "نور", "زينب", "مصطفى"][:count]
os.makedirs(out, exist_ok=True)
taken = set()


def post(path, **body):
    data = urllib.parse.urlencode(body).encode()
    with urllib.request.urlopen(urllib.request.Request(BASE + path, data=data), timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))


def state(token):
    with urllib.request.urlopen(BASE + "/state?t=" + token + "&v=0", timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))


def key(name):
    subprocess.run([adb, "-s", "emulator-5554", "shell", "input", "keyevent", name], check=True)


def shot(name, once=True):
    if once and name in taken:
        return
    taken.add(name)
    time.sleep(1.0)
    with open(os.path.join(out, name + ".png"), "wb") as f:
        subprocess.run([adb, "-s", "emulator-5554", "exec-out", "screencap", "-p"], stdout=f, check=True)


tokens = [post("/join", code=code, name=n)["token"] for n in names]
print("tokens", dict(zip(names, tokens)))
shot("1-lobby")
key("DPAD_CENTER")
time.sleep(1)
turns = 0
while True:
    views = [state(t) for t in tokens]
    phase = views[0]["phase"]
    assert phase != "LOBBY", "the game did not start"
    if phase == "MATCH_END":
        shot("6-match-end")
        break
    if phase == "ROUND_END":
        shot("4-round-end")
        key("DPAD_CENTER")
        time.sleep(0.8)
        continue
    if game == "charades":
        c = views[0]["c"]
        actor = next(i for i, v in enumerate(views) if v["c"]["iAct"])
        if c["stage"] == "READY":
            assert all(v["c"]["word"] == "" for v in views), "a word before the turn began"
            shot("2-ready")
            assert post("/act", t=tokens[actor], a="begin", i=0)["ok"]
            continue
        # Only the actor's phone may hold the word.
        word = views[actor]["c"]["word"]
        assert word, "the actor has no word"
        assert all(v["c"]["word"] == "" for i, v in enumerate(views) if i != actor), "someone else sees the word"
        other = (actor + 1) % count
        assert not post("/act", t=tokens[other], a="got", i=0)["ok"], "someone else scored for the actor"
        shot("3-acting")
        # A few words got, one skipped, then the last turn is left to the clock.
        for step in range(3 + turns % 3):
            post("/act", t=tokens[actor], a="skip" if step == 1 else "got", i=0)
            time.sleep(0.2)
        turns += 1
        # A turn ends only when its minute does, so a whole match takes as many minutes as it has turns.
        print("turn", turns, "of", c["turns"], "- waiting for the clock")
        while state(tokens[0])["phase"] == "PLAYING":
            time.sleep(2)
    else:
        q = views[0]["q"]
        assert all(v["q"]["right"] == -1 and v["q"]["meaning"] == "" for v in views), "the answer leaked"
        assert len(q["options"]) == 4
        shot("2-asking")
        n = q["n"]
        if n == 2:
            # Nobody answers: the clock must reveal it.
            print("waiting for the clock on proverb 2")
            while state(tokens[0])["phase"] == "PLAYING":
                time.sleep(2)
            continue
        for i, t in enumerate(tokens):
            assert post("/act", t=t, a="answer", i=(n + i) % 4)["ok"]
            assert not post("/act", t=t, a="answer", i=0)["ok"] or i == count - 1, "a second answer was taken"
            time.sleep(0.3 * i)
        after = [state(t) for t in tokens]
        assert after[0]["phase"] != "PLAYING", "all answered but no reveal"
        right = after[0]["q"]["right"]
        for i, v in enumerate(after):
            assert (v["q"]["gained"] > 0) == (v["q"]["mine"] == right), "points do not match the answer"
        print("proverb", n, q["start"], "->", after[0]["q"]["options"][right], [v["q"]["score"] for v in after])
final = [state(t) for t in tokens]
print("final", json.dumps(final[0].get("c") or final[0].get("q"), ensure_ascii=False))
print("ok")
