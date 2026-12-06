"""4.0: «مهلة الإقامة» - the per-prayer gap between adhan and iqama.

Proves the value is real, not just drawn: it is saved, it moves the iqama alarm, and it moves
the countdown card on the prayer screen (both read PrayerPhase, the same path the widgets use).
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


def tree():
    s = adb('shell', 'am', 'instrument', '-w', 'com.example.widgethost/.HierarchyDump')
    return next((x.split('=', 1)[1] for x in s.splitlines()
                 if x.startswith('INSTRUMENTATION_RESULT: hierarchy=')), '<hierarchy/>')


def nodes():
    res = []
    for z in ET.fromstring(tree()).iter('node'):
        b = list(map(int, re.findall(r'\d+', z.get('bounds', '') or '')))
        if len(b) == 4:
            res.append((z.get('text') or '', z.get('content-desc') or '', b))
    return res


def tap(desc=None, text=None, index=0, scroll=0):
    for _ in range(scroll + 1):
        hits = [(t, d, b) for t, d, b in nodes()
                if (desc is not None and d == desc) or (text is not None and t == text)]
        if len(hits) > index:
            b = hits[index][2]
            adb('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
            time.sleep(1.2)
            return True
        if scroll:
            adb('shell', 'input', 'swipe', '540', '1700', '540', '900', '400'); time.sleep(1)
    return False


def shot(name):
    (out / (name + '.png')).write_bytes(subprocess.check_output(['adb', 'exec-out', 'screencap', '-p'], timeout=40))
    (out / (name + '.xml')).write_text(tree())


def prefs(name):
    x = adb('shell', 'cat', f'/data/data/{PKG}/shared_prefs/{name}.xml')
    try:
        return {n.get('name'): n.get('value', n.text) for n in ET.fromstring(x).iter() if n.get('name')}
    except Exception:
        return {}


def epochs():
    d = adb('shell', 'dumpsys', 'alarm', timeout=90)
    (out / 'alarms.txt').write_text(d)
    res = []
    for line in d.splitlines():
        if PKG in line and 'Alarm{' in line:
            res += [int(x) for x in re.findall(r'\b(1[6-9]\d{11})\b', line)]
    return sorted(set(res))


def set_clock(ms):
    lt = datetime.datetime.fromtimestamp(ms / 1000, TZ)
    adb('shell', 'date', lt.strftime('%m%d%H%M%Y.%S')); time.sleep(6)
    return lt.strftime('%H:%M')


def launch():
    adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
    adb('shell', 'am', 'force-stop', PKG)
    adb('shell', 'am', 'start', '-W', '-n', PKG + '/com.example.MainActivity'); time.sleep(9)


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
       '<string name="city_name">برج العرب الجديدة</string><boolean name="use_current_location" value="false"/>'
       '<int name="calculation_method" value="1"/></map>')
# Fajr bell on, iqama reminder on, no early reminder: exactly two alarms, adhan + iqama.
pa = ('<map><boolean name="migrated_v1" value="true"/><boolean name="enabled_0" value="true"/>'
      '<int name="offset_0" value="0"/><boolean name="iqama_0" value="true"/></map>')
for f, v in [('app_prefs', app), ('fajr_prefs', faj), ('prayer_alerts', pa)]:
    adb('shell', f"echo '{v}' > {folder}/{f}.xml; chown $(stat -c %u:%g /data/data/{PKG}) {folder}/{f}.xml; "
                 f"chmod 660 {folder}/{f}.xml; restorecon -R {folder}")

set_clock(int(time.time() * 1000) // 86400000 * 86400000 + 2 * 3600000)  # 02:00, before Fajr
launch()
tap(desc='القائمة', scroll=2); tap(text='الإعدادات', scroll=3); time.sleep(1)
check('iqama gap row opens the screen', tap(text='مهلة الإقامة', scroll=6))
time.sleep(1)
tt = [t for t, d, b in nodes()]
shot('iqama-screen')
check('screen lists the five prayers',
      all(any(p == t for t in tt) for p in ('الفجر', 'الظهر', 'العصر', 'المغرب', 'العشاء')), tt[:20])
check('defaults are the current constant',
      all(any(v in t for t in tt) for v in ('25', '20', '10')), [t for t in tt if 'دقيقة' in t])
check('the note explains 0 and sunrise', any('الشروق' in t for t in tt), [t for t in tt if 'الشروق' in t][:1])

# raise Fajr by two minutes through the UI
check('fajr plus is tappable', tap(desc='زيادة دقيقة', index=0))
tap(desc='زيادة دقيقة', index=0)
time.sleep(1)
shot('iqama-screen-27')
check('the value is saved', prefs('iqama_prefs').get('minutes_0') == '27', prefs('iqama_prefs'))
tt = [t for t, d, b in nodes()]
check('the screen shows 27', any('27' in t for t in tt), [t for t in tt if '27' in t][:3])

# the iqama alarm must sit exactly 27 minutes after the adhan
adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(2)
al = epochs()
pairs = [(a, b) for a in al for b in al if b - a == 27 * 60000]
check('iqama alarm moved to adhan+27', len(pairs) > 0, al)
fajr_adhan = pairs[0][0] if pairs else (al[0] if al else 0)

# the countdown card reads the same value: at adhan+26 it is inside a 27-minute gap
if fajr_adhan:
    set_clock(fajr_adhan + 26 * 60000)
    launch()
    tt = [t for t, d, b in nodes()]
    shot('card-27')
    check('countdown card shows the iqama at adhan+26', any('الإقامة' in t for t in tt), [t for t in tt if 'الإقامة' in t][:3])
    # now shrink the gap below 26 and relaunch: the same moment is no longer an iqama window
    adb('shell', f"sed -i 's/name=\"minutes_0\" value=\"27\"/name=\"minutes_0\" value=\"20\"/' {folder}/iqama_prefs.xml")
    launch()
    tt = [t for t, d, b in nodes()]
    shot('card-20')
    check('card leaves the iqama window at gap 20', not any('الإقامة للفجر' in t for t in tt), [t for t in tt if 'الإقامة' in t][:3])
print('done', flush=True)
