"""Smoke-verify the signed phone release APK on an emulator.

The APK's own manifest is the source of truth for package/version metadata.
The test then confirms that the installed package reports the same metadata,
opens the prayer screen, and verifies the alert sheet on both Friday and a
regular weekday using deterministic emulator dates. It also locates bell_2
by scrolling when the control is outside the current viewport.
"""
import datetime
import glob
import json
import os
import pathlib
import re
import shutil
import subprocess
import time
import xml.etree.ElementTree as ET

out = pathlib.Path("evidence")
out.mkdir(exist_ok=True)
checks = []


def adb(*args, timeout=50):
    result = subprocess.run(
        ["adb", *args], capture_output=True, timeout=timeout
    )
    return (result.stdout + result.stderr).decode(errors="replace")


def check(name, passed, detail=""):
    item = {
        "name": name,
        "passed": bool(passed),
        "detail": str(detail)[:600],
    }
    checks.append(item)
    (out / "checks.json").write_text(
        json.dumps(checks, ensure_ascii=False, indent=2)
    )
    print(name, bool(passed), str(detail)[:300], flush=True)
    return bool(passed)


def shot(name):
    (out / (name + ".png")).write_bytes(
        subprocess.check_output(
            ["adb", "exec-out", "screencap", "-p"], timeout=25
        )
    )


def tree():
    adb("shell", "uiautomator", "dump", "/sdcard/w.xml", timeout=40)
    return adb("shell", "cat", "/sdcard/w.xml")


def find(desc):
    xml = tree()
    try:
        nodes = ET.fromstring(xml).iter("node")
        for node in nodes:
            if node.get("content-desc") == desc or node.get("text") == desc:
                return node
    except ET.ParseError:
        pass
    return None


def find_with_scroll(desc, max_swipes=10):
    """Find a UI node, scrolling down the page between attempts."""
    for attempt in range(max_swipes + 1):
        node = find(desc)
        if node is not None:
            print(
                f"Found {desc!r} after {attempt} scroll(s)",
                flush=True,
            )
            return node

        if attempt < max_swipes:
            # Swipe upward to reveal content farther down the scrollable view.
            adb(
                "shell", "input", "swipe",
                "540", "2050", "540", "700", "450",
            )
            time.sleep(0.8)

    return None


def tap_node(node):
    x0, y0, x1, y1 = map(int, re.findall(r"\d+", node.get("bounds", "")))
    adb("shell", "input", "tap", str((x0 + x1) // 2), str((y0 + y1) // 2))
    time.sleep(1.2)
    return True


def longpress_node(node):
    x0, y0, x1, y1 = map(int, re.findall(r"\d+", node.get("bounds", "")))
    adb(
        "shell", "input", "swipe",
        str((x0 + x1) // 2), str((y0 + y1) // 2),
        str((x0 + x1) // 2), str((y0 + y1) // 2), "1400",
    )
    time.sleep(2)
    return True


def set_emulator_clock(year, month, day, hour, minute):
    """Disable network time and set a deterministic Cairo-local emulator date."""
    adb("shell", "settings", "put", "global", "auto_time", "0")
    adb("shell", "settings", "put", "global", "auto_time_zone", "0")
    adb("shell", "setprop", "persist.sys.timezone", "Africa/Cairo")
    adb("shell", "cmd", "alarm", "set-timezone", "Africa/Cairo")
    target = datetime.datetime(year, month, day, hour, minute, 0)
    adb("shell", "date", target.strftime("%m%d%H%M%Y.%S"))
    time.sleep(3)
    observed_weekday = adb("shell", "date", "+%u").strip().splitlines()
    observed_clock = adb("shell", "date", "+%Y%m%d%H%M").strip().splitlines()
    weekday = observed_weekday[-1].strip() if observed_weekday else ""
    clock = observed_clock[-1].strip() if observed_clock else ""
    expected_weekday = str(target.isoweekday())
    expected_clock = target.strftime("%Y%m%d%H%M")
    passed = weekday == expected_weekday and clock == expected_clock
    return passed, (
        f"expected={expected_weekday} {expected_clock}; "
        f"observed={weekday or '<empty>'} {clock or '<empty>'}; "
        f"date_weekday={observed_weekday}; date_clock={observed_clock}"
    )


def locate_aapt():
    """Find aapt from PATH or the Android SDK build-tools installation."""
    from_path = shutil.which("aapt")
    if from_path:
        return from_path

    sdk_roots = [
        os.environ.get("ANDROID_SDK_ROOT"),
        os.environ.get("ANDROID_HOME"),
        "/usr/local/lib/android/sdk",
        str(pathlib.Path.home() / "Android" / "Sdk"),
    ]
    candidates = []
    for root in filter(None, sdk_roots):
        candidates.extend(
            pathlib.Path(root).glob("build-tools/*/aapt")
        )
    existing = [path for path in candidates if path.is_file()]
    if not existing:
        raise FileNotFoundError(
            "Could not find aapt in PATH or Android SDK build-tools"
        )
    return str(sorted(existing, key=lambda path: path.parent.name)[-1])


def read_apk_metadata(apk_path):
    aapt = locate_aapt()
    output = subprocess.check_output(
        [aapt, "dump", "badging", str(apk_path)],
        text=True,
        stderr=subprocess.STDOUT,
        timeout=30,
    )
    package_match = re.search(
        r"^package: name='([^']+)' versionCode='([^']+)' "
        r"versionName='([^']*)'",
        output,
        re.MULTILINE,
    )
    if not package_match:
        raise RuntimeError("Unable to read package/version metadata from APK")
    return {
        "package": package_match.group(1),
        "version_code": package_match.group(2),
        "version_name": package_match.group(3),
    }


apk_files = sorted(glob.glob("Wathkkir-phone-*.apk"))
check("release artifact present", len(apk_files) == 1, str(apk_files))

if len(apk_files) == 1:
    apk = pathlib.Path(apk_files[0])
    try:
        metadata = read_apk_metadata(apk)
        (out / "apk-metadata.json").write_text(
            json.dumps(metadata, ensure_ascii=False, indent=2)
        )
        check(
            "APK manifest metadata readable",
            bool(metadata["package"] and metadata["version_code"]
                 and metadata["version_name"]),
            metadata,
        )
    except Exception as exc:
        metadata = None
        check("APK manifest metadata readable", False, repr(exc))

    if metadata:
        PKG = metadata["package"]
        adb("wait-for-device")
        adb("root")
        time.sleep(3)
        adb("wait-for-device")

        install_output = adb(
            "install", "-r", "-g", str(apk), timeout=120
        )
        check("install signed release", "Success" in install_output, install_output)

        dump = adb("shell", "pm", "dump", PKG, timeout=60)
        (out / "package-dump.txt").write_text(dump)
        installed_name = re.search(r"versionName=([^\s]+)", dump)
        installed_code = re.search(r"versionCode=(\d+)", dump)

        actual_name = installed_name.group(1) if installed_name else None
        actual_code = installed_code.group(1) if installed_code else None

        check(
            "installed versionName matches APK",
            actual_name == metadata["version_name"],
            f"APK={metadata['version_name']}; installed={actual_name}",
        )
        check(
            "installed versionCode matches APK",
            actual_code == metadata["version_code"],
            f"APK={metadata['version_code']}; installed={actual_code}",
        )

        adb("shell", "wm", "size", "1080x2400")
        adb("shell", "wm", "density", "420")
        adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
        adb("shell", "setprop", "persist.sys.timezone", "Africa/Cairo")
        time.sleep(1)

        for permission in [
            "POST_NOTIFICATIONS",
            "ACCESS_COARSE_LOCATION",
            "ACCESS_FINE_LOCATION",
        ]:
            adb("shell", "pm", "grant", PKG, "android.permission." + permission)

        adb("shell", "cmd", "uimode", "night", "no")
        folder = f"/data/data/{PKG}/shared_prefs"
        adb("shell", "mkdir", "-p", folder)
        prefs = (
            '<map><string name="language">ar</string>'
            '<string name="digits_style">latin</string>'
            '<string name="app_font">app</string>'
            '<float name="font_scale" value="1.0"/>'
            '<string name="theme_mode">light</string>'
            '<boolean name="onboarding_done" value="true"/>'
            '<boolean name="perm_flow_done" value="true"/>'
            '<boolean name="perm_dnd_asked" value="true"/></map>'
        )
        adb(
            "shell",
            f"echo '{prefs}' > {folder}/app_prefs.xml; "
            f"chown $(stat -c %u:%g /data/data/{PKG}) "
            f"{folder}/app_prefs.xml; "
            f"chmod 660 {folder}/app_prefs.xml; "
            f"restorecon -R {folder}",
        )

        friday_clock_ok, friday_clock_detail = set_emulator_clock(
            2026, 12, 25, 11, 0
        )
        check("emulator clock set to Friday", friday_clock_ok, friday_clock_detail)

        adb("shell", "am", "force-stop", "com.google.android.apps.nexuslauncher")
        adb("shell", "am", "force-stop", PKG)
        adb(
            "shell", "am", "start", "-W", "-n",
            PKG + "/com.example.MainActivity", timeout=60,
        )
        time.sleep(9)

        close_button = find("Close app")
        if close_button is not None:
            tap_node(close_button)

        shot("release-prayer")
        prayer_xml = tree()
        (out / "release-prayer.xml").write_text(prayer_xml)
        check(
            "prayer screen renders",
            "مواعيد الصلاة" in prayer_xml or "الفجر" in prayer_xml,
            str(len(prayer_xml)),
        )

        bell = find_with_scroll("bell_2")
        check(
            "bell_2 found after scrolling",
            bell is not None,
            "searched initial viewport and up to 10 downward-content scrolls",
        )

        if bell is not None:
            # Enable the alert once, then inspect its sheet under two controlled dates.
            tap_node(bell)
            bell = find_with_scroll("bell_2", max_swipes=4)
            if bell is not None:
                longpress_node(bell)
                friday_sheet_xml = tree()
                (out / "release-friday-sheet.xml").write_text(friday_sheet_xml)
                shot("release-friday-sheet")
                check(
                    "Friday sheet title is Jumu'a",
                    "الجمعة" in friday_sheet_xml,
                    "الجمعة" if "الجمعة" in friday_sheet_xml else friday_sheet_xml[:200],
                )
                check(
                    "Friday sheet hides iqama row",
                    "تنبيه الإقامة" not in friday_sheet_xml,
                    "iqama row absent" if "تنبيه الإقامة" not in friday_sheet_xml
                    else "unexpected iqama row present",
                )
                check(
                    "Friday sheet keeps pre-adhan row",
                    "تنبيه قبل الأذان" in friday_sheet_xml,
                )
                adb("shell", "input", "keyevent", "KEYCODE_BACK")
                time.sleep(1.5)

                saturday_clock_ok, saturday_clock_detail = set_emulator_clock(
                    2026, 12, 26, 11, 0
                )
                check(
                    "emulator clock set to Saturday",
                    saturday_clock_ok,
                    saturday_clock_detail,
                )
                adb("shell", "am", "force-stop", PKG)
                adb(
                    "shell", "am", "start", "-W", "-n",
                    PKG + "/com.example.MainActivity", timeout=60,
                )
                time.sleep(9)
                weekday_bell = find_with_scroll("bell_2")
                check(
                    "bell_2 available on weekday",
                    weekday_bell is not None,
                    "searched initial viewport and up to 10 downward-content scrolls",
                )
                if weekday_bell is not None:
                    longpress_node(weekday_bell)
                    weekday_sheet_xml = tree()
                    (out / "release-weekday-sheet.xml").write_text(weekday_sheet_xml)
                    shot("release-weekday-sheet")
                    check(
                        "weekday sheet title is Dhuhr",
                        "الظهر" in weekday_sheet_xml,
                        "الظهر" if "الظهر" in weekday_sheet_xml
                        else weekday_sheet_xml[:200],
                    )
                    check(
                        "weekday sheet shows iqama row",
                        "تنبيه الإقامة" in weekday_sheet_xml,
                        "iqama row present" if "تنبيه الإقامة" in weekday_sheet_xml
                        else "iqama row missing",
                    )
            else:
                check("bell_2 remains available after enabling", False)
else:
    check("APK manifest metadata readable", False, "Expected exactly one phone APK")

print("done", flush=True)
assert all(item["passed"] for item in checks), (
    "Smoke assertions failed; see evidence/checks.json"
)
