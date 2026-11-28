"""The installer's advice: which backdrop a TV gets, and what stops an install.  python -m unittest discover tests"""
import importlib.util
import os
import unittest

spec = importlib.util.spec_from_file_location(
    "lamma_tool", os.path.join(os.path.dirname(__file__), "..", "tools", "lamma.py"))
tool = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tool)


def tv(**over):
    facts = {"is_tv": True, "sdk": 30, "android": "11", "ram_mb": 2000, "low_ram_flag": False,
             "fire_tv": False, "data_free_mb": 3000}
    facts.update(over)
    return facts


class Recommend(unittest.TestCase):
    def test_small_tv_gets_the_still_backdrop(self):
        self.assertEqual("still", tool.recommend(tv(ram_mb=1024))["backdrop"])
        self.assertEqual("still", tool.recommend(tv(ram_mb=1500))["backdrop"])

    def test_low_ram_flag_wins_over_the_number(self):
        self.assertEqual("still", tool.recommend(tv(ram_mb=3000, low_ram_flag=True))["backdrop"])

    def test_two_gigabytes_moves_with_a_caution(self):
        advice = tool.recommend(tv(ram_mb=1900))
        self.assertEqual("live", advice["backdrop"])
        self.assertIn("switch to still", advice["notes"][0])

    def test_plenty_of_memory_moves_without_one(self):
        advice = tool.recommend(tv(ram_mb=3800))
        self.assertEqual("live", advice["backdrop"])
        self.assertIn("comfortable", advice["notes"][0])

    def test_the_threshold_matches_the_app(self):
        java = open(os.path.join(os.path.dirname(__file__), "..", "launcher", "app", "src", "main", "java", "tv",
                                 "lamma", "Lamma.java"), encoding="utf-8").read()
        self.assertIn("LIVE_BACKDROP_MIN_BYTES = %d_%03dL * 1024 * 1024" % divmod(tool.LIVE_MIN_MB, 1000), java)

    def test_old_android_and_non_tv_block_the_install(self):
        self.assertTrue(tool.recommend(tv(sdk=25, android="7.1"))["blockers"])
        self.assertTrue(tool.recommend(tv(is_tv=False))["blockers"])
        self.assertFalse(tool.recommend(tv())["blockers"])

    def test_fire_tv_and_full_storage_are_noted(self):
        notes = " ".join(tool.recommend(tv(fire_tv=True, data_free_mb=200))["notes"])
        self.assertIn("Fire TV", notes)
        self.assertIn("storage", notes)


class Candidates(unittest.TestCase):
    def test_a_mi_box_s_finds_the_list_for_its_android_first(self):
        box = {"device": "oneday", "model": "MIBOX4", "brand": "Xiaomi"}
        on9 = tool.candidates(dict(box, sdk=28))
        self.assertEqual("xiaomi-mi-box-s", on9[0]["folder"])
        self.assertIn("codename oneday", on9[0]["why"])
        self.assertIn("debloat.txt", on9[0]["lists"])
        # The same box on other firmware has other lists; all are offered, the matching Android first.
        self.assertIn("xiaomi-mi-box-s-android12", [c["folder"] for c in on9])
        self.assertEqual("xiaomi-mi-box-s-android12", tool.candidates(dict(box, sdk=31))[0]["folder"])

    def test_the_second_generation_box_is_told_apart(self):
        found = tool.candidates({"device": "jaws", "model": "MiTV-AFKR0", "brand": "Xiaomi"})
        self.assertEqual("xiaomi-mi-box-s-2nd-gen", found[0]["folder"])

    def test_an_unknown_tv_finds_nothing_rather_than_a_guess(self):
        self.assertEqual([], tool.candidates({"device": "emulator_x86_arm", "model": "AOSP TV on x86", "brand": "google"}))
        self.assertEqual([], tool.candidates({"device": "", "model": "", "brand": "Xiaomi"}))


class Finding(unittest.TestCase):
    def test_the_tvs_time_zone_suggests_the_country_and_its_capital(self):
        self.assertEqual({"country": "IQ", "city": "baghdad"}, tool.place_for("Asia/Baghdad"))
        self.assertEqual({"country": "KW", "city": "kuwait"}, tool.place_for(" Asia/Kuwait "))
        self.assertIsNone(tool.place_for("Europe/London"))
        self.assertIsNone(tool.place_for(""))

    def test_every_suggested_city_is_one_the_app_knows(self):
        java = open(os.path.join(os.path.dirname(__file__), "..", "launcher", "app", "src", "main", "java", "tv",
                                 "lamma", "core", "Cities.java"), encoding="utf-8").read()
        for zone, (country, city) in tool.ZONES.items():
            self.assertIn('new City("%s", "%s"' % (country, city), java, zone)
        self.assertEqual(sorted(tool.COUNTRIES), sorted(c for c, _ in tool.ZONES.values()))

    def test_neighbours_are_the_rest_of_the_same_network(self):
        others = tool.neighbours("192.168.0.105")
        self.assertEqual(253, len(others))
        self.assertIn("192.168.0.1", others)
        self.assertIn("192.168.0.254", others)
        self.assertNotIn("192.168.0.105", others)

    def test_scan_reports_only_addresses_that_answer(self):
        import socket
        server = socket.socket()
        server.bind(("127.0.0.1", 0))
        server.listen(1)
        port = server.getsockname()[1]
        try:
            self.assertEqual(["127.0.0.1"], tool.scan(["127.0.0.1"], port=port))
        finally:
            server.close()
        self.assertEqual([], tool.scan(["127.0.0.1"], port=port, timeout=0.3))



class ThemeTest(unittest.TestCase):
    def test_one_theme_holds_every_country_and_the_seasons(self):
        import json, tempfile
        out = tool.build_theme(os.path.join(tempfile.mkdtemp(), "t"))
        names = set(os.listdir(os.path.join(out, "wallpapers")))
        config = json.load(open(os.path.join(out, "config.json"), encoding="utf-8"))
        self.assertTrue(config["wallpaper"])
        expected = {"ramadan.jpg", "eid.jpg", "newyear.jpg"}
        for country in tool.COUNTRIES:
            for mood in ("morning", "evening", "night"):
                name = "%s-%s.jpg" % (country.lower(), mood)
                expected.add(name)
                # Each picture is in its own time-of-day group, so the launcher's own code picks by the hour.
                self.assertIn(name, config["wallpaper_moods"][mood])
        # A country's national-day set rides along under its own name, in the same time-of-day groups; the
        # launcher holds it back until the day (LammaSeason.forCountry). Only the UAE has one so far.
        for mood in ("morning", "evening", "night"):
            name = "ae-national-%s.jpg" % mood
            expected.add(name)
            self.assertIn(name, config["wallpaper_moods"][mood])
        self.assertEqual(expected, names)
        # Seasonal pictures are in no time-of-day group, so ordinary days never show them.
        listed = {n for group in config["wallpaper_moods"].values() for n in group}
        self.assertEqual(expected - {"ramadan.jpg", "eid.jpg", "newyear.jpg"}, listed)


class Refusing(unittest.TestCase):
    """A TV Lamma would make worse is refused before anything is installed."""

    def refused(self, **over):
        facts = dict(cpu_cores=4, ram_available_mb=400)
        facts.update(over)
        return " ".join(tool.recommend(tv(**facts))["blockers"])

    def test_a_healthy_tv_is_not_refused(self):
        advice = tool.recommend(tv(cpu_cores=4, ram_available_mb=400))
        self.assertEqual([], advice["blockers"])
        self.assertEqual("ok", advice["verdict"])

    def test_the_real_tcl_that_ran_lamma_well_is_not_refused(self):
        # TCL C06: 917 MB, low-memory flag, four cores, 754 MB of storage and 356 MB of memory free.
        self.assertEqual("", self.refused(ram_mb=917, low_ram_flag=True, data_free_mb=754, ram_available_mb=356))

    def test_too_little_memory_is_refused(self):
        self.assertIn("memory", self.refused(ram_mb=480))
        self.assertEqual("refused", tool.recommend(tv(ram_mb=480))["verdict"])

    def test_one_core_is_refused(self):
        self.assertIn("core", self.refused(cpu_cores=1))

    def test_a_full_tv_is_refused(self):
        self.assertIn("storage", self.refused(data_free_mb=90))

    def test_a_tv_out_of_memory_right_now_is_refused_and_told_to_restart(self):
        self.assertIn("Restart the TV", self.refused(ram_available_mb=60))

    def test_a_number_the_tv_did_not_give_refuses_nothing(self):
        self.assertEqual([], tool.recommend(tv(ram_mb=2000, cpu_cores=0, data_free_mb=None,
                                               ram_available_mb=None))["blockers"])


class Judging(unittest.TestCase):
    """After an install: is what is on the TV good enough to leave there?"""

    def test_what_the_tcl_measured_passes(self):
        self.assertEqual([], tool.judge({"home_start_ms": [964, 980, 946], "ram_available_mb": 319}))

    def test_a_slow_home_fails_on_the_median_not_one_slow_start(self):
        self.assertEqual([], tool.judge({"home_start_ms": [9000, 900, 950]}))
        self.assertIn("too slow", " ".join(tool.judge({"home_start_ms": [6100, 5900, 7000]})))

    def test_a_crash_a_missing_app_or_one_that_will_not_open_fails(self):
        self.assertTrue(tool.judge({"crashed": [tool.PACKAGE]}))
        self.assertTrue(tool.judge({"missing": [tool.GAMES_PACKAGE]}))
        self.assertTrue(tool.judge({"did_not_open": [tool.PACKAGE]}))

    def test_no_memory_left_fails(self):
        self.assertTrue(tool.judge({"home_start_ms": [900], "ram_available_mb": 30}))

    def test_home_must_really_be_lamma_when_it_was_meant_to_be(self):
        self.assertEqual([], tool.judge({"home_expected": True, "home_button_opens": tool.HOME_ACTIVITY}))
        self.assertTrue(tool.judge({"home_expected": True, "home_button_opens": "com.google.android.tvlauncher"}))
        self.assertTrue(tool.judge({"home_expected": True}))


class Comparing(unittest.TestCase):
    """`undo` says the TV is as it was only when it is."""

    BEFORE = {"packages": ["package:a", "package:b"], "disabled": ["package:b"], "home": "a/.Main"}

    def test_the_same_tv_has_no_differences(self):
        self.assertEqual({}, tool.differences(self.BEFORE, dict(self.BEFORE)))

    def test_lammas_own_apps_are_not_a_difference(self):
        after = dict(self.BEFORE, packages=self.BEFORE["packages"] + ["package:" + tool.PACKAGE])
        self.assertEqual({}, tool.differences(self.BEFORE, after))

    def test_a_home_screen_left_disabled_is_found(self):
        after = dict(self.BEFORE, disabled=["package:a", "package:b"], home="")
        found = tool.differences(self.BEFORE, after)
        self.assertEqual(["package:a"], found["disabled_added"])
        self.assertEqual("a/.Main", found["home"]["was"])

    def test_an_app_that_went_missing_is_found(self):
        self.assertEqual(["package:b"], tool.differences(self.BEFORE, dict(self.BEFORE, packages=["package:a"]))
                         ["packages_missing"])


class Wiring(unittest.TestCase):
    def test_every_helper_main_calls_exists(self):
        # `home --set` once called a helper that an edit elsewhere had deleted, and nothing noticed until a
        # run on a TV: every name main() calls must be defined in the module.
        import ast
        source = open(tool.__file__, encoding="utf-8").read()
        tree = ast.parse(source)
        defined = {n.name for n in tree.body if isinstance(n, (ast.FunctionDef, ast.ClassDef))}
        main = next(n for n in tree.body if isinstance(n, ast.FunctionDef) and n.name == "main")
        # Helpers main() defines for itself count too.
        defined |= {n.name for n in ast.walk(main) if isinstance(n, ast.FunctionDef)}
        called = {n.func.id for n in ast.walk(main) if isinstance(n, ast.Call) and isinstance(n.func, ast.Name)}
        ours = {name for name in called if name[0].islower() and not hasattr(__builtins__, name)
                and name not in dir(__import__("builtins"))}
        self.assertEqual(set(), ours - defined)


if __name__ == "__main__":
    unittest.main()
