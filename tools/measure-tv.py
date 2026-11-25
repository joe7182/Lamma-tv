#!/usr/bin/env python3
"""Measures Lamma on one TV (or virtual TV) over adb and prints JSON. It installs and changes nothing.

    python tools/measure-tv.py -s SERIAL [--adb PATH]

What it measures: the TV's own memory and cores; how long Home takes to open cold (three runs); the memory
Home and the games app hold; how smoothly Home draws while the remote moves along the app row; how much
processor Home takes while it just sits there.

A virtual TV runs on the computer's processor, so its timings are faster than a real TV of the same size.
Read them against each other (small against large, still against moving), not as what a real TV will do.
"""
import argparse
import json
import os
import re
import subprocess
import sys
import time

HOME = "com.gathin.tvhome"
GAMES = "tv.lamma.games"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("-s", "--serial", required=True)
    parser.add_argument("--adb", default=os.environ.get("ADB", "adb"))
    args = parser.parse_args()

    def sh(command, timeout=60):
        out = subprocess.run([args.adb, "-s", args.serial, "shell", command], capture_output=True, text=True,
                             encoding="utf-8", errors="replace", timeout=timeout)
        return out.stdout

    def pss_mb(package):
        m = re.search(r"TOTAL PSS:\s+(\d+)", sh("dumpsys meminfo " + package)) or \
            re.search(r"TOTAL\s+(\d+)", sh("dumpsys meminfo " + package))
        return round(int(m.group(1)) / 1024, 1) if m else None

    def frames(package):
        text = sh("dumpsys gfxinfo " + package)
        total = re.search(r"Total frames rendered: (\d+)", text)
        janky = re.search(r"Janky frames: (\d+) \(([\d.]+)%\)", text)
        p = {k: int(v) for k, v in re.findall(r"(\d+)th percentile: (\d+)ms", text)}
        return {"frames": int(total.group(1)) if total else 0,
                "janky_percent": float(janky.group(2)) if janky else None,
                "p50_ms": p.get("50"), "p90_ms": p.get("90"), "p95_ms": p.get("95"), "p99_ms": p.get("99")}

    mem = dict(re.findall(r"(MemTotal|MemAvailable):\s+(\d+)", sh("cat /proc/meminfo")))
    report = {
        "tv": {"model": sh("getprop ro.product.model").strip(), "android": sh("getprop ro.build.version.release").strip(),
               "ram_mb": int(mem.get("MemTotal", 0)) // 1024, "ram_free_mb": int(mem.get("MemAvailable", 0)) // 1024,
               "cores": int(sh("nproc").strip() or 0), "screen": sh("wm size").strip().split(": ")[-1],
               "low_ram_flag": sh("getprop ro.config.low_ram").strip() == "true"},
    }

    # Home, cold, three times.
    starts = []
    for _ in range(3):
        # -S stops the app and starts it in one step. When Lamma is the Home screen, stopping it separately lets
        # the system restart it at once, and the start being timed is then no longer a cold one.
        out = sh("am start -S -W -n %s/.MainActivity" % HOME)
        m = re.search(r"TotalTime: (\d+)", out)
        if m:
            starts.append(int(m.group(1)))
        time.sleep(4)
    report["home_cold_start_ms"] = starts
    time.sleep(3)
    report["home_memory_mb"] = pss_mb(HOME)

    # Moving along the app row.
    sh("dumpsys gfxinfo %s reset" % HOME)
    for key in ["DPAD_RIGHT"] * 6 + ["DPAD_LEFT"] * 6 + ["DPAD_RIGHT"] * 6 + ["DPAD_LEFT"] * 6:
        sh("input keyevent " + key)
        time.sleep(0.15)
    time.sleep(1)
    report["home_moving_along_the_row"] = frames(HOME)

    # Sitting still for ten seconds.
    top = sh("top -b -n 1 -d 10 -o %CPU,ARGS 2>/dev/null | grep -m1 " + HOME, timeout=40)
    report["home_idle_cpu_percent_of_one_core"] = float(top.split()[0]) if top.strip() else None

    # The games lobby, if the games app is there.
    if GAMES in sh("pm list packages " + GAMES):
        out = sh("am start -S -W -n %s/%s.Domino" % (GAMES, GAMES))
        m = re.search(r"TotalTime: (\d+)", out)
        report["games_cold_start_ms"] = int(m.group(1)) if m else None
        time.sleep(4)
        report["games_memory_mb"] = pss_mb(GAMES)
        sh("input keyevent HOME")
    mem = dict(re.findall(r"(MemTotal|MemAvailable):\s+(\d+)", sh("cat /proc/meminfo")))
    report["tv"]["ram_free_after_mb"] = int(mem.get("MemAvailable", 0)) // 1024
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    sys.exit(main())
