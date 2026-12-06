"""4.0 repro: does the pre-adhan reminder ('تنبيه قبل الأذان', 10 min) actually post?

Day 1 (same day the alarm is armed) and day 2 (after the app rescheduled it) are tested
separately. The scheduler arms the early alarm at adhan-10min and the receiver drops the
notification when its EXTRA_AT is not in the future, so a stale or late target time makes
the alarm fire with no notification and no log line.

Signals per day:
  alarm gone from dumpsys + notification present  => posted
  alarm gone from dumpsys + no notification       => fired and suppressed (bug)
  alarm still armed                               => did not fire (inconclusive)
"""
import subprocess, time, pathlib, json, re, datetime, xml.etree.ElementTree as ET

out = pathlib.Path('evidence'); out.mkdir(exist_ok=True)
checks = []
PKG = 'com.wathakker.app'
TZ = datetime.timezone(datetime.timedelta(hours=2))


def adb(*a, timeout=60):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=timeout)
    return (r.stdout + r.stderr).decode(errors='replace')


def check(n, ok, detail=''):
    checks.append(dict(name=n, passed=bool(ok), detail=str(detail)[:600]))
    (out / 'checks.json').write_text(json.dumps(checks, ensure_ascii=False, indent=2))
    print('CHECK', n, bool(ok), str(detail)[:200], flush=True)


def epochs(dump):
    eps = []
    for line in dump.splitlines():
        if PKG in line and 'Alarm{' in line:
            eps += [int(x) for x in re.findall(r'\b(1[6-9]\d{11})\b', line)]
    return sorted(set(eps))


def dump_alarms(tag):
    s = adb('shell', 'dumpsys', 'alarm', timeout=90)
    (out / (tag + '-alarms.txt')).write_text(s)
    return s


def set_clock(ms):
    lt = datetime.datetime.fromtimestamp(ms / 1000, TZ)
    adb('shell', 'date', lt.strftime('%m%d%H%M%Y.%S')); time.sleep(6)
    return lt.strftime('%Y-%m-%d %H:%M')


def launch():
    adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-W', '-n', PKG + '/com.example.MainActivity')
    time.sleep(8)


def devnow():
    return int(adb('shell', 'date', '+%s').strip().splitlines()[-1]) * 1000


def pair_now(tag, tries=3):
    """the (early, adhan) pair armed for the next prayer, 10 min apart"""
    for attempt in range(tries):
        now = devnow()
        name = tag if attempt == 0 else '%s-retry%d' % (tag, attempt)
        fut = [e for e in epochs(dump_alarms(name)) if e > now + 30000]
        for i in range(len(fut) - 1):
            if abs((fut[i + 1] - fut[i]) - 600000) < 61000:
                return fut[i], fut[i + 1]
        if attempt < tries - 1:
            (out / (name + '-nopair-logcat.txt')).write_text(adb('shell', 'logcat', '-d', '-t', '500'))
            adb('shell', 'screencap', '-p', '/sdcard/%s-nopair.png' % name)
            adb('pull', '/sdcard/%s-nopair.png' % name, str(out / (name + '-nopair.png')))
            launch()
            time.sleep(10)
    return None


def notif_early():
    d = adb('shell', 'dumpsys', 'notification', timeout=90)
    (out / 'notifications.txt').write_text(d)
    # the dump redacts text, so the early notification is identified by its id: 400 + prayer(2) + KIND_EARLY(3) * 10
    return ('pkg=%s user=UserHandle{0} id=432 ' % PKG) in d


adb('wait-for-device'); adb('root'); time.sleep(3); adb('wait-for-device')
check('install app', 'Success' in adb('install', '-r', '-g', 'app-debug.apk'))
check('install host', 'Success' in adb('install', '-r', '-g', 'widgethost.apk'))
adb('shell', 'wm', 'size', '1080x2400'); adb('shell', 'wm', 'density', '420')
adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1')
adb('shell', 'settings', 'put', 'global', 'auto_time', '0')
adb('shell', 'settings', 'put', 'global', 'auto_time_zone', '0')
adb('shell', 'setprop', 'persist.sys.timezone', 'Africa/Cairo')
adb('shell', 'cmd', 'alarm', 'set-timezone', 'Africa/Cairo')
adb('shell', 'cmd', 'uimode', 'night', 'yes')
adb('shell', 'pm', 'clear', PKG)
for perm in ['POST_NOTIFICATIONS', 'ACCESS_COARSE_LOCATION', 'ACCESS_FINE_LOCATION']:
    adb('shell', 'pm', 'grant', PKG, 'android.permission.' + perm)
folder = f'/data/data/{PKG}/shared_prefs'
adb('shell', 'mkdir', '-p', folder)
app = ('<map><string name="language">ar</string><string name="digits_style">latin</string>'
       '<string name="app_font">app</string><float name="font_scale" value="1.0"/>'
       '<string name="theme_mode">dark</string><boolean name="onboarding_done" value="true"/>'
       '<boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/></map>')
faj = ('<map><float name="latitude" value="30.88525"/><float name="longitude" value="29.57721"/>'
       '<string name="city_name">برج العرب الجديدة</string><string name="city_name_ar">برج العرب الجديدة</string>'
       '<boolean name="use_current_location" value="false"/><int name="calculation_method" value="1"/></map>')
# Dhuhr bell on, 10-min pre-adhan reminder, iqama reminder off so only the pair is armed.
pa = ('<map><boolean name="migrated_v1" value="true"/><boolean name="enabled_2" value="true"/>'
      '<int name="offset_2" value="10"/><boolean name="iqama_2" value="false"/></map>')
for f, v in [('app_prefs', app), ('fajr_prefs', faj), ('prayer_alerts', pa)]:
    adb('shell', f"echo '{v}' > {folder}/{f}.xml; chown $(stat -c %u:%g /data/data/{PKG}) {folder}/{f}.xml; "
                 f"chmod 660 {folder}/{f}.xml; restorecon -R {folder}")

# ---------- day 1 ----------
set_clock(int(time.time() * 1000) // 86400000 * 86400000 + 8 * 3600000)  # 09:00 today, before Dhuhr
launch()
time.sleep(10)
p1 = pair_now('day1')
check('day1 early+adhan pair armed 10 min apart', p1 is not None, str(p1))
if p1:
    e1, a1 = p1
    check('day1 early is adhan-10min', abs(e1 - (a1 - 600000)) < 61000,
          'early=%s adhan=%s' % (e1, a1))
    set_clock(e1 - 90000)
    time.sleep(100)
    crash = adb('shell', 'logcat', '-d', '-b', 'crash', '-t', '200')
    (out / 'day1-crash.txt').write_text(crash)
    log = adb('shell', 'logcat', '-d', '-t', '600')
    (out / 'day1-logcat.txt').write_text(log)
    check('day1 no MissingFormatArgumentException crash', 'MissingFormatArgumentException' not in crash + log,
          [l for l in (crash + log).splitlines() if 'MissingFormat' in l][:2])
    check('day1 pre-adhan notification posted', notif_early(),
          'early notification record id=432 present: %s' % notif_early())
    check('day1 early alarm consumed', not any(abs(e - e1) < 61000 for e in epochs(dump_alarms('day1-after'))))

# ---------- day 2 ----------
day2 = (int(time.time() * 1000) // 86400000 + 1) * 86400000 + 8 * 3600000
set_clock(day2)
launch()
time.sleep(10)
p2 = pair_now('day2')
check('day2 early+adhan pair armed 10 min apart', p2 is not None, str(p2))
if p2:
    e2, a2 = p2
    set_clock(e2 - 90000)
    time.sleep(100)
    posted2 = notif_early()
    armed2 = any(abs(e - e2) < 61000 for e in epochs(dump_alarms('day2-after')))
    check('day2 pre-adhan notification posted', posted2,
          'posted=%s alarm_still_armed=%s' % (posted2, armed2))
    check('day2 early alarm consumed', not armed2, 'armed=%s' % armed2)
print('done', flush=True)
