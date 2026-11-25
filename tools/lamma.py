#!/usr/bin/env python3
"""Lamma TV's installer helper. It talks to one TV over adb and never changes it without being asked.

    python tools/lamma.py find                                    look for TVs on this network (port 5555 open)
    python tools/lamma.py devices
    python tools/lamma.py check   [-s SERIAL]                     read-only: what TV is this, what can it take?
    python tools/lamma.py install [-s SERIAL] --apk FILE [--games FILE] [--country IQ --city basra] [--host IP]
    python tools/lamma.py config  [-s SERIAL] [--country .. --city ..] [--method JAFARI] [--offsets 0,0,0,2,0]
                                  [--hijri -1|0|1] [--backdrop auto|live|still] [--host IP]   set, or just report
    python tools/lamma.py adhan   [-s SERIAL] --file adhan.mp3     copy the owner's own recording of the call to prayer
    python tools/lamma.py home    [-s SERIAL] --set --host IP [--apk FILE] [--stock PKG|none]   make Lamma the Home screen
    python tools/lamma.py home    [-s SERIAL] --restore           put the TV's own Home screen back
    python tools/lamma.py clean   [-s SERIAL]                     read-only: which tested cleanup list fits this TV?
    python tools/lamma.py report  [-s SERIAL]                     read-only: what is on the TV now, and how to undo it
    python tools/lamma.py theme   [--host IP[:PORT]]              build the backdrop theme (all countries), and push it

`home --set` does not switch Home itself. It hands the job to CleanYourTV's own launcher/build-and-install.sh,
unchanged, with SKIP_BUILD=1 and the ready-made APK: that script knows the stock launchers, the chooser and
set-up-wizard cases, starts the new launcher before it disables the old one, and rolls back if Home does not
end up where it should. Lamma only records what Home was and which stock launcher the script disabled (in
~/.lamma-tv/), so `home --restore` can enable it again and give it Home back, with the same two commands
the script's own rollback uses.

`check` prints JSON with the TV's facts and a recommended backdrop: "live" (the moving skyline) for a TV with
memory to spare, "still" for a small one. `install` never touches the Home setting; `home --set` records the
current Home first (in ~/.lamma-tv/) so `home --restore` can put it back.

`install` puts the launcher on the TV and, with --games, the games app beside it. With --host it also
pushes the backdrop theme (all countries; the launcher shows the chosen one's). `config` does the same for a
TV that already has Lamma. --method is a calculation convention (auto, MWL, UMM_AL_QURA, EGYPT, GULF, KUWAIT,
QATAR, DUBAI, JORDAN, JAFARI); --offsets adds minutes to Fajr, Dhuhr, Asr, Maghrib and Isha to match the local
mosque; --hijri moves the Hijri day when the moon was sighted a day off the Umm al-Qura table.

`adhan` copies a recording the owner chose into the launcher's own folder on the TV. Lamma ships none.

`theme` puts every country's three pictures (iq-morning.jpg, iq-evening.jpg, iq-night.jpg, ...) and the three
seasonal ones (Ramadan, Eid, New Year) into one folder under ~/.lamma-tv/, and with --host hands that folder to
CleanYourTV's own cleanup/tools/theme.sh, which is the tested way onto the TV. Without --host it only builds
the folder. The launcher shows the chosen country's pictures, so changing the country on the TV itself changes
the backdrop.

`clean` changes nothing either: it looks through cleanup/examples (CleanYourTV's tested lists) for this TV's
model, saves the TV's package list under ~/.lamma-tv/, and says how the tested lists treat each package. The
disabling itself is done with CleanYourTV's own scripts in cleanup/tools, which carry its safety checks.

adb is taken from --adb, then $ADB, then $ANDROID_HOME/platform-tools, then PATH.
"""
import argparse
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import threading
import time

PACKAGE = "com.gathin.tvhome"
HOME_ACTIVITY = PACKAGE + "/.MainActivity"
RECEIVER = PACKAGE + "/tv.lamma.LammaConfig"
MIN_SDK = 26
# The app's own rule for "auto" (Lamma.LIVE_BACKDROP_MIN_BYTES); kept equal so the advice matches what it does.
LIVE_MIN_MB = 1600
# Above this a TV has clear room for the moving backdrop; between the two it works but is worth watching.
COMFORT_MB = 2500
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
EXAMPLES = os.path.join(ROOT, "cleanup", "examples")
# The TV's own time zone says where the family lives; the capital is the first guess for the city.
ZONES = {
    "Asia/Baghdad": ("IQ", "baghdad"), "Asia/Dubai": ("AE", "abudhabi"), "Asia/Muscat": ("OM", "muscat"),
    "Asia/Riyadh": ("SA", "riyadh"), "Asia/Amman": ("JO", "amman"), "Asia/Beirut": ("LB", "beirut"),
    "Asia/Damascus": ("SY", "damascus"), "Asia/Bahrain": ("BH", "manama"), "Asia/Qatar": ("QA", "doha"),
    "Asia/Kuwait": ("KW", "kuwait"),
}
COUNTRIES = ["IQ", "AE", "OM", "SA", "JO", "LB", "SY", "BH", "QA", "KW"]


def find_adb(explicit):
    candidates = [explicit, os.environ.get("ADB")]
    for root in (os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT"),
                 os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk")):
        if root:
            candidates.append(os.path.join(root, "platform-tools", "adb.exe" if os.name == "nt" else "adb"))
    candidates.append(shutil.which("adb"))
    for c in candidates:
        if c and os.path.isfile(c):
            return c
    sys.exit("adb was not found. Install Android platform-tools, or pass --adb PATH.")


class Tv:
    def __init__(self, adb, serial):
        self.adb = adb
        self.serial = serial

    def run(self, *args, check=True):
        cmd = [self.adb] + (["-s", self.serial] if self.serial else []) + list(args)
        p = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if check and p.returncode != 0:
            sys.exit("adb failed: " + " ".join(args) + "\n" + (p.stderr or p.stdout).strip())
        return p.stdout.replace("\r", "")

    def shell(self, command, check=True):
        return self.run("shell", command, check=check).strip()

    def prop(self, name):
        return self.shell("getprop " + name, check=False)


def place_for(zone):
    """The country and city to suggest for a TV in this time zone, or None when it is not one of Lamma's ten."""
    found = ZONES.get((zone or "").strip())
    return {"country": found[0], "city": found[1]} if found else None


def local_networks():
    """This computer's own IPv4 addresses on home-style networks, e.g. ['192.168.0.105']."""
    found = []
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            found.append(info[4][0])
    except OSError:
        pass
    try:
        # The address this computer would use to reach the wider network; nothing is sent.
        probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        probe.connect(("192.0.2.1", 9))
        found.append(probe.getsockname()[0])
        probe.close()
    except OSError:
        pass
    private = [a for a in dict.fromkeys(found)
               if a.startswith("192.168.") or a.startswith("10.") or re.match(r"172\.(1[6-9]|2\d|3[01])\.", a)]
    return private


def neighbours(address):
    """The other 253 addresses that share this one's first three numbers."""
    head, _, last = address.rpartition(".")
    return [head + "." + str(n) for n in range(1, 255) if str(n) != last]


def scan(addresses, port=5555, timeout=0.4):
    """Which of these addresses accept a connection on the port. Only knocks; sends nothing."""
    answered = []
    lock = threading.Lock()

    def knock(address):
        try:
            with socket.create_connection((address, port), timeout=timeout):
                with lock:
                    answered.append(address)
        except OSError:
            pass

    threads = [threading.Thread(target=knock, args=(a,), daemon=True) for a in addresses]
    for t in threads:
        t.start()
    for t in threads:
        t.join(timeout + 1)
    return sorted(answered, key=lambda a: [int(x) for x in a.split(".")])


def recommend(facts):
    """The backdrop this TV should start with, the reasons, and anything that stops an install."""
    blockers, notes = [], []
    ram = facts.get("ram_mb") or 0
    if not facts.get("is_tv"):
        blockers.append("This device does not report itself as Android TV or Google TV (no leanback feature).")
    if (facts.get("sdk") or 0) < MIN_SDK:
        blockers.append("Android %s is older than Android 8.0, the oldest Lamma supports." % facts.get("android"))
    if facts.get("fire_tv"):
        notes.append("Fire TV: Lamma can be installed and opened as an app, but Amazon does not let another app "
                     "become the Home screen.")
    if facts.get("low_ram_flag") or ram < LIVE_MIN_MB:
        backdrop = "still"
        notes.append("%d MB of memory%s: the still backdrop keeps Home light." % (
            ram, " and the system marks itself low-memory" if facts.get("low_ram_flag") else ""))
    elif ram < COMFORT_MB:
        backdrop = "live"
        notes.append("%d MB of memory: enough for the moving backdrop. If Home ever feels slow, switch to still "
                     "in Lamma's settings." % ram)
    else:
        backdrop = "live"
        notes.append("%d MB of memory: comfortable for the moving backdrop." % ram)
    if (facts.get("data_free_mb") or 10 ** 6) < 200:
        notes.append("Only %d MB of storage free; the TV itself will be slow until some is cleared." %
                     facts["data_free_mb"])
    return {"backdrop": backdrop, "blockers": blockers, "notes": notes}


def words(text):
    return set(re.findall(r"[a-z0-9]+(?:-[a-z0-9]+)*", text.lower()))


def candidates(facts, examples=EXAMPLES):
    """Folders of tested lists that name this TV's codename or model, best match first.

    A list's first lines say which unit it was tested on ("model MIBOX4 ... codename oneday"). The codename
    (ro.product.device) is the strongest sign; the model name alone is weaker, and the brand alone is nothing.
    """
    device = (facts.get("device") or "").lower()
    model = (facts.get("model") or "").lower()
    generic = {"", "tv", "box", "android", "generic", "smart", "smarttv", "atv", "google", "aosp"}
    found = []
    if not os.path.isdir(examples):
        return found
    for folder in sorted(os.listdir(examples)):
        path = os.path.join(examples, folder)
        if not os.path.isdir(path):
            continue
        head = ""
        lists = sorted(f for f in os.listdir(path) if f.startswith("debloat") and f.endswith(".txt"))
        for name in lists[:1] + ["tv.json"]:
            try:
                with open(os.path.join(path, name), encoding="utf-8", errors="replace") as f:
                    head += " " + " ".join(f.read(2500).splitlines()[:14])
            except OSError:
                pass
        seen = words(head)
        score = 0
        why = []
        if device not in generic and device in seen:
            score += 3
            why.append("codename " + device)
        if model not in generic and (model in seen or model in head.lower()):
            score += 2
            why.append("model " + facts.get("model"))
        sdk = facts.get("sdk") or 0
        if score and sdk and re.search(r"sdk %d(?!\d)" % sdk, head.lower()):
            # Several firmwares of one box have lists of their own; the one tested on this Android comes first.
            score += 1
            why.append("Android SDK %d" % sdk)
        if score:
            found.append({"folder": folder, "score": score, "why": ", ".join(why), "lists": lists})
    found.sort(key=lambda c: (-c["score"], c["folder"]))
    return found


def gather(tv):
    # A TV that has not allowed this computer answers nothing at all. Say that, instead of reading empty
    # answers as "too old" or "not a TV".
    if not tv.shell("getprop ro.build.version.sdk", check=False).strip().isdigit():
        sys.exit("The TV did not answer. Is it still on the network, and did you choose Allow on the "
                 "debugging prompt on its screen? (`adb devices` shows `unauthorized` or `offline` when not.)")
    meminfo = tv.shell("cat /proc/meminfo", check=False)
    total = re.search(r"MemTotal:\s+(\d+)", meminfo)
    available = re.search(r"MemAvailable:\s+(\d+)", meminfo)
    features = tv.shell("pm list features", check=False)
    df = tv.shell("df -k /data", check=False).splitlines()
    free = None
    if len(df) >= 2:
        cols = df[-1].split()
        if len(cols) >= 4 and cols[3].isdigit():
            free = int(cols[3]) // 1024
    home = tv.shell("cmd package resolve-activity --brief -c android.intent.category.HOME "
                    "-a android.intent.action.MAIN", check=False).splitlines()
    size = re.search(r"(\d+)x(\d+)", tv.shell("wm size", check=False))
    packages = tv.shell("pm list packages", check=False)
    sdk = tv.prop("ro.build.version.sdk")
    brand = tv.prop("ro.product.brand")
    facts = {
        "brand": brand,
        "timezone": tv.prop("persist.sys.timezone"),
        "model": tv.prop("ro.product.model"),
        "device": tv.prop("ro.product.device"),
        "android": tv.prop("ro.build.version.release"),
        "sdk": int(sdk) if sdk.isdigit() else 0,
        "ram_mb": int(total.group(1)) // 1024 if total else 0,
        "ram_available_mb": int(available.group(1)) // 1024 if available else None,
        "low_ram_flag": tv.prop("ro.config.low_ram") == "true",
        "cpu_cores": len(re.findall(r"^processor\s*:", tv.shell("cat /proc/cpuinfo", check=False), re.M)),
        "abi": tv.prop("ro.product.cpu.abi"),
        "screen": size.group(0) if size else "",
        "data_free_mb": free,
        "is_tv": "android.software.leanback" in features or "android.hardware.type.television" in features,
        "fire_tv": brand.lower() == "amazon" or "amazon.hardware.fire_tv" in features,
        "home_now": home[-1].strip() if home else "",
        "lamma_installed": ("package:" + PACKAGE) in packages.split(),
        "emulator": tv.prop("ro.kernel.qemu") == "1" or "emulator" in tv.prop("ro.build.characteristics"),
    }
    facts["suggested_place"] = place_for(facts["timezone"])
    facts["recommendation"] = recommend(facts)
    return facts


METHODS = ["auto", "MWL", "UMM_AL_QURA", "EGYPT", "GULF", "KUWAIT", "QATAR", "DUBAI", "JORDAN", "JAFARI"]
GAMES_PACKAGE = "tv.lamma.games"


def push_theme(host, out=None):
    """Builds the theme and hands it to CleanYourTV's own theme.sh, which checks every file arrived."""
    folder = build_theme(out)
    pushed = subprocess.run(["bash", "tools/theme.sh", folder], cwd=os.path.join(ROOT, "cleanup"),
                            env=dict(os.environ, TV_HOST=host), capture_output=True, text=True,
                            encoding="utf-8", errors="replace")
    return {"theme_folder": folder, "pushed": pushed.returncode == 0,
            "theme_sh": ((pushed.stdout + pushed.stderr).strip().splitlines() or [""])[-1],
            "undo": "cd cleanup && TV_HOST=%s bash tools/theme.sh --reset" % host}


def set_language(tv, language):
    """Home's own language, whatever the TV is set to (Android 13 and later; older TVs follow the system)."""
    if not language:
        return None
    locales = "" if language == "system" else language
    out = tv.shell('cmd locale set-app-locales %s --user 0 --locales "%s"' % (PACKAGE, locales), check=False)
    now = tv.shell("cmd locale get-app-locales %s --user 0" % PACKAGE, check=False).strip()
    return {"asked": language, "tv_says": now or out.strip()}


def configure(tv, country, city, backdrop, method=None, offsets=None, hijri=None):
    extras = ""
    if method:
        extras += " --es method " + method
    if offsets:
        if not re.fullmatch(r"-?\d{1,2}(,-?\d{1,2}){4}", offsets):
            sys.exit("--offsets takes five whole minutes, Fajr to Isha, like 0,0,0,2,0")
        extras += " --es offsets " + offsets
    if hijri is not None:
        extras += " --es hijri " + str(hijri)
    if country:
        extras += " --es country " + country
    if city:
        extras += " --es city " + city
    if backdrop:
        extras += " --es backdrop " + backdrop
    out = tv.shell("am broadcast -a tv.lamma.CONFIG -n " + RECEIVER + extras)
    data = re.search(r'data="([^"]*)"', out)
    if not data:
        sys.exit("Lamma did not answer the set-up call:\n" + out)
    return dict(pair.split("=", 1) for pair in data.group(1).split() if "=" in pair)


def build_theme(out=None, themes=None):
    """The folder CleanYourTV's theme tool takes: config.json and wallpapers/, with every country's three
    pictures (iq-morning.jpg ...) and the seasonal ones. The launcher shows the chosen country's, so changing
    the country on the TV changes the backdrop without another push."""
    themes = themes or os.path.join(ROOT, "themes")
    out = out or os.path.join(os.path.expanduser("~"), ".lamma-tv", "theme")
    shutil.rmtree(out, ignore_errors=True)
    os.makedirs(os.path.join(out, "wallpapers"))
    moods = {"morning": [], "evening": [], "night": []}
    config = None
    for country in COUNTRIES:
        source = os.path.join(themes, country.lower())
        if not os.path.isfile(os.path.join(source, "config.json")):
            continue
        with open(os.path.join(source, "config.json"), encoding="utf-8") as f:
            config = config or json.load(f)
        for mood in moods:
            picture = os.path.join(source, "wallpapers", mood + ".jpg")
            if os.path.isfile(picture):
                name = "%s-%s.jpg" % (country.lower(), mood)
                shutil.copy2(picture, os.path.join(out, "wallpapers", name))
                moods[mood].append(name)
    if config is None:
        raise SystemExit("No backdrop themes in " + themes)
    seasons = os.path.join(themes, "seasons")
    for name in sorted(os.listdir(seasons)) if os.path.isdir(seasons) else []:
        if name.lower().endswith((".jpg", ".jpeg", ".png", ".webp")):
            shutil.copy2(os.path.join(seasons, name), os.path.join(out, "wallpapers", name))
    config["wallpaper_moods"] = moods
    with open(os.path.join(out, "config.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(config, f, indent=2)
    return out


def handover(host, apk, stock=None):
    """Runs CleanYourTV's build-and-install.sh, as it is, on a ready-made APK. Returns (ok, output)."""
    # The script expects its tools one folder up, which is how CleanYourTV is laid out; cleanup/ is that
    # layout without the launcher, so a copy of the script is staged there with the APK where it looks.
    stage = os.path.join(ROOT, "cleanup", "launcher")
    shutil.rmtree(stage, ignore_errors=True)
    release = os.path.join(stage, "app", "build", "outputs", "apk", "release")
    os.makedirs(release)
    shutil.copy2(os.path.join(ROOT, "launcher", "build-and-install.sh"), stage)
    shutil.copy2(os.path.join(ROOT, "launcher", "app", "build.gradle"), os.path.join(stage, "app"))
    shutil.copy2(apk, os.path.join(release, "app-release.apk"))
    env = dict(os.environ, TV_HOST=host, SKIP_BUILD="1")
    if stock:
        env["STOCK_LAUNCHER"] = stock
    run = subprocess.run(["bash", "launcher/build-and-install.sh"], cwd=os.path.join(ROOT, "cleanup"), env=env,
                         capture_output=True, text=True, encoding="utf-8", errors="replace")
    shutil.rmtree(stage, ignore_errors=True)
    return run.returncode == 0, (run.stdout + run.stderr).strip()


def record_path(tv):
    # Named after the TV itself, not its address: another TV can turn up at the same address later, and
    # its Home must not be restored from this one's record.
    serial = tv.shell("getprop ro.serialno", check=False).strip() or tv.serial or tv.run("get-serialno").strip()
    model = tv.shell("getprop ro.product.model", check=False).strip()
    folder = os.path.join(os.path.expanduser("~"), ".lamma-tv")
    os.makedirs(folder, exist_ok=True)
    return os.path.join(folder, re.sub(r"[^A-Za-z0-9_.-]", "_", "home-%s-%s" % (model, serial)) + ".json")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("command", choices=["find", "devices", "check", "install", "config", "home", "clean",
                                            "report", "theme", "adhan"])
    parser.add_argument("--games", help="install: the games app's APK, installed beside the launcher")
    parser.add_argument("--language", choices=["ar", "en", "system"],
                        help="install/config: Home's language; install uses Arabic unless told otherwise")
    parser.add_argument("--method", choices=METHODS)
    parser.add_argument("--offsets", help="minutes added to Fajr,Dhuhr,Asr,Maghrib,Isha, like 0,0,0,2,0")
    parser.add_argument("--hijri", type=int, choices=[-1, 0, 1])
    parser.add_argument("--file", help="adhan: the recording to copy to the TV")
    parser.add_argument("--host", help="theme: the TV's address, to push the theme with cleanup/tools/theme.sh")
    parser.add_argument("--out", help="theme: where to build the folder (default ~/.lamma-tv/theme-<country>)")
    parser.add_argument("-s", "--serial")
    parser.add_argument("--adb")
    parser.add_argument("--apk")
    parser.add_argument("--country", choices=COUNTRIES)
    parser.add_argument("--city")
    parser.add_argument("--backdrop", choices=["auto", "live", "still"])
    parser.add_argument("--stock", help="home --set: the stock launcher to disable, or none (default: the script finds it)")
    parser.add_argument("--set", action="store_true")
    parser.add_argument("--restore", action="store_true")
    args = parser.parse_args()
    if args.command == "find":
        # No adb needed: this only looks for the port a TV opens when network debugging is on.
        mine = local_networks()
        found = []
        for address in mine:
            found += [a for a in scan(neighbours(address)) if a not in found]
        print(json.dumps({
            "this_computer": mine,
            "port_5555_open": found,
            "next": ("adb connect <address>:5555, then `check` it; the TV shows an Allow prompt the first time."
                     if found else
                     "Nothing answered. Is network debugging on, and are the TV and this computer on the same "
                     "Wi-Fi? Newer TVs use 'Wireless debugging' on another port, shown on the TV's own screen."),
        }, ensure_ascii=False, indent=2))
        return
    if args.command == "theme":
        if args.host:
            report = push_theme(args.host, args.out)
        else:
            report = {"theme_folder": build_theme(args.out)}
            report["next"] = "cd cleanup && TV_HOST=<address> bash tools/theme.sh " + report["theme_folder"]
        report["pictures"] = len(os.listdir(os.path.join(report["theme_folder"], "wallpapers")))
        print(json.dumps(report, ensure_ascii=False, indent=2))
        return
    tv = Tv(find_adb(args.adb), args.serial)

    if args.command == "devices":
        print(tv.run("devices", "-l").strip())
    elif args.command == "check":
        print(json.dumps(gather(tv), ensure_ascii=False, indent=2))
    elif args.command == "install":
        if not args.apk or not os.path.isfile(args.apk):
            sys.exit("Pass --apk with the Lamma APK file.")
        facts = gather(tv)
        if facts["recommendation"]["blockers"]:
            sys.exit("Not installing:\n- " + "\n- ".join(facts["recommendation"]["blockers"]))
        if args.games and not os.path.isfile(args.games):
            sys.exit("--games is not a file: " + args.games)
        print("launcher:", tv.run("install", "-r", args.apk).strip().splitlines()[-1])
        if args.games:
            # The games are an app of their own; Home shows their tiles and reads the week's tea maker from it.
            print("games:", tv.run("install", "-r", args.games).strip().splitlines()[-1])
        # A fresh install has never run, and a stopped app gets no broadcasts; open it once.
        tv.shell("am start -n " + HOME_ACTIVITY, check=False)
        time.sleep(3)
        report = configure(tv, args.country, args.city, args.backdrop or "auto", args.method, args.offsets, args.hijri)
        # A new TV is usually set to English, and Lamma is an Arabic home screen first.
        report["language"] = set_language(tv, args.language or "ar")
        if args.host:
            report["theme"] = push_theme(args.host)
        print(json.dumps(report, ensure_ascii=False))
    elif args.command == "config":
        report = configure(tv, args.country, args.city, args.backdrop, args.method, args.offsets, args.hijri)
        if args.language:
            report["language"] = set_language(tv, args.language)
        if args.host:
            report["theme"] = push_theme(args.host)
        print(json.dumps(report, ensure_ascii=False))
    elif args.command == "adhan":
        if not args.file or not os.path.isfile(args.file):
            sys.exit("Pass --file with the recording (mp3, ogg, m4a or wav). Lamma ships none: use one you may use.")
        ext = os.path.splitext(args.file)[1].lower()
        if ext not in (".mp3", ".ogg", ".m4a", ".wav"):
            sys.exit("The recording must be mp3, ogg, m4a or wav.")
        folder = "/sdcard/Android/data/%s/files" % PACKAGE
        tv.shell("mkdir -p " + folder, check=False)
        tv.shell("rm -f %s/adhan.mp3 %s/adhan.ogg %s/adhan.m4a %s/adhan.wav" % ((folder,) * 4), check=False)
        tv.run("push", args.file, folder + "/adhan" + ext)
        report = configure(tv, None, None, None)
        # The launcher itself says whether it can see the recording; adb's own output is not proof.
        report["copied"] = report.get("adhan") == "file"
        print(json.dumps(report, ensure_ascii=False))
    elif args.command == "clean":
        facts = gather(tv)
        folder = os.path.join(os.path.expanduser("~"), ".lamma-tv")
        os.makedirs(folder, exist_ok=True)
        saved = os.path.join(folder, re.sub(r"[^A-Za-z0-9_.-]", "_", tv.serial or "tv") + "-packages.txt")
        with open(saved, "w", encoding="utf-8", newline="\n") as f:
            f.write(tv.shell("pm list packages") + "\n")
        report = {"tv": "%s %s (%s), Android %s" % (facts["brand"], facts["model"], facts["device"], facts["android"]),
                  "tested_lists": candidates(facts), "packages_saved_to": saved}
        table = saved.replace("-packages.txt", "-match.txt")
        match = subprocess.run([sys.executable, "-I", os.path.join(ROOT, "cleanup", "tools", "match.py"), saved],
                               capture_output=True, text=True, encoding="utf-8", errors="replace")
        if match.returncode == 0:
            with open(table, "w", encoding="utf-8", newline="\n") as f:
                f.write(match.stdout)
            report["how_tested_lists_treat_each_package"] = table
        else:
            report["match_error"] = (match.stderr or match.stdout).strip()[:300]
        if not report["tested_lists"]:
            report["advice"] = ("No tested list names this TV. Do not disable anything from another model's list; "
                                "at most, use the match table to discuss single packages with the owner.")
        else:
            report["advice"] = ("Read the top folder's list and README in cleanup/examples before proposing anything. "
                                "Apply with cleanup/tools/disable.sh and undo with cleanup/tools/restore.sh, "
                                "following cleanup/AGENTS.md.")
        print(json.dumps(report, ensure_ascii=False, indent=2))
    elif args.command == "report":
        facts = gather(tv)
        disabled = [l[len("package:"):] for l in tv.shell("pm list packages -d", check=False).split()
                    if l.startswith("package:")]
        record = record_path(tv)
        before = None
        if os.path.exists(record):
            with open(record, encoding="utf-8") as f:
                before = json.load(f).get("home_before")
        cleanup_records = []
        folder = os.path.join(os.path.expanduser("~"), ".cleanyourtv")
        if os.path.isdir(folder):
            cleanup_records = sorted(f for f in os.listdir(folder) if f.startswith("recovery-"))
        report = {
            "tv": "%s %s, Android %s, %d MB" % (facts["brand"], facts["model"], facts["android"], facts["ram_mb"]),
            "lamma_installed": facts["lamma_installed"],
            "lamma": configure(tv, None, None, None) if facts["lamma_installed"] else None,
            "home_now": facts["home_now"],
            "home_before_lamma": before,
            "lamma_is_home": facts["home_now"].startswith(PACKAGE),
            "packages_disabled_now": len(disabled),
            "cleanup_records_on_this_computer": cleanup_records,
            "undo": {
                "home": "python tools/lamma.py home --restore" if before else "Home was not changed by this tool.",
                "cleanup": "cd cleanup && TV_HOST=<ip> tools/restore.sh <the list you applied>",
                "lamma": "adb uninstall " + PACKAGE + " (after restoring Home)",
            },
        }
        print(json.dumps(report, ensure_ascii=False, indent=2))
    elif args.command == "home":
        path = record_path(tv)
        if args.set == args.restore:
            sys.exit("Pass exactly one of --set or --restore.")
        if args.set:
            apk = args.apk or os.path.join(ROOT, "dist", "lamma-home.apk")
            if not args.host:
                sys.exit("home --set needs --host <TV address>: CleanYourTV's install script does the switch.")
            if not os.path.isfile(apk):
                sys.exit("No launcher APK at %s; pass --apk or run tools/release.sh." % apk)
            current = gather(tv)["home_now"]
            record = {}
            if os.path.exists(path):
                with open(path, encoding="utf-8") as f:
                    record = json.load(f)
            if not current.startswith(PACKAGE):
                # Written before anything changes, so there is a way back even if the run is cut short.
                record.update({"home_before": current, "saved_at": time.strftime("%Y-%m-%d %H:%M:%S")})
                with open(path, "w", encoding="utf-8") as f:
                    json.dump(record, f)
            ok, out = handover(args.host, apk, args.stock)
            stock = re.search(r"^Stock launcher: (\S+)", out, re.M)
            if stock and stock.group(1) != "none":
                record["stock_disabled"] = stock.group(1)
                with open(path, "w", encoding="utf-8") as f:
                    json.dump(record, f)
            print(out)
            if ok:
                # Android writes "this app is disabled" and "this is Home" to storage a little after it says
                # Success. A TV restarted or unplugged within seconds came back with its old Home screen (seen
                # on a virtual TV), so ask for the write and give it time before reporting.
                tv.shell("sync", check=False)
                time.sleep(15)
            print(json.dumps({"switched": ok, "home_before": record.get("home_before"),
                              "stock_disabled": record.get("stock_disabled"), "record": path,
                              "note": "Do not restart or unplug the TV for half a minute after this.",
                              "home_now": gather(tv)["home_now"]}, ensure_ascii=False))
            if not ok:
                sys.exit(1)
        else:
            if not os.path.exists(path):
                sys.exit("No record of the Home screen from before Lamma for this TV (" + path + ").")
            with open(path, encoding="utf-8") as f:
                record = json.load(f)
            stock = record.get("stock_disabled")
            before = record.get("home_before", "")
            if stock:
                # The same two commands as the rollback in CleanYourTV's build-and-install.sh.
                print(tv.shell("pm enable --user 0 " + stock, check=False).strip())
                print(tv.shell("cmd package set-home-activity --user 0 $(cmd package resolve-activity --brief "
                               "-a android.intent.action.MAIN -c android.intent.category.HOME %s | tail -n 1)"
                               % stock, check=False).strip())
            elif before and "/" in before:
                print(tv.shell("cmd package set-home-activity --user 0 " + before, check=False).strip())
            now = gather(tv)["home_now"]
            back = bool(stock and now.startswith(stock)) or (not stock and now == before)
            print(json.dumps({"restored": back, "home_now": now, "expected": stock or before}, ensure_ascii=False))
            if not back:
                sys.exit(1)


if __name__ == "__main__":
    main()
