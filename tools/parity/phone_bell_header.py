"""4.0: the bell icon moved out of the «عند الأذان» row into the sheet header, beside the prayer name.

Opens the Dhuhr (العصر) bell sheet with a long press and screenshots it.
"""
import subprocess, time, pathlib, json, re, xml.etree.ElementTree as ET

out = pathlib.Path('evidence'); out.mkdir(exist_ok=True)
checks = []
PKG = 'com.wathakker.app'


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


def find(desc=None, text=None):
    for t, d, b in nodes():
        if desc is not None and d == desc:
            return b
        if text is not None and t == text:
            return b
    return None


def shot(name):
    # Dump the hierarchy first: it is the slow call, so the pixels are taken once the sheet is
    # certainly on screen (an early screencap caught the home screen while the sheet was animating in).
    (out / (name + '.xml')).write_text(tree())
    (out / (name + '.png')).write_bytes(subprocess.check_output(['adb', 'exec-out', 'screencap', '-p'], timeout=40))


adb('wait-for-device'); adb('root'); time.sleep(3); adb('wait-for-device')
check('install app', 'Success' in adb('install', '-r', '-g', 'app-debug.apk'))
check('install host', 'Success' in adb('install', '-r', '-g', 'widgethost.apk'))
adb('shell', 'wm', 'size', '1080x2400'); adb('shell', 'wm', 'density', '420')
adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1')
adb('shell', 'setprop', 'persist.sys.timezone', 'Africa/Cairo')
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
pa = ('<map><boolean name="migrated_v1" value="true"/><boolean name="enabled_2" value="true"/>'
      '<int name="offset_2" value="10"/><boolean name="iqama_2" value="false"/></map>')
for f, v in [('app_prefs', app), ('fajr_prefs', faj), ('prayer_alerts', pa)]:
    adb('shell', f"echo '{v}' > {folder}/{f}.xml; chown $(stat -c %u:%g /data/data/{PKG}) {folder}/{f}.xml; "
                 f"chmod 660 {folder}/{f}.xml; restorecon -R {folder}")

adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
adb('shell', 'am', 'start', '-W', '-n', PKG + '/com.example.MainActivity'); time.sleep(9)
for _ in range(6):
    if find(text='القائمة') or find(desc='القائمة'):
        break
    time.sleep(5)
shot('home')

# Dhuhr bell (bell_2); scroll the prayer list until it is on screen
b = find(desc='bell_2')
for _ in range(3):
    if b:
        break
    adb('shell', 'input', 'swipe', '540', '1700', '540', '1200', '400'); time.sleep(1)
    b = find(desc='bell_2')
check('dhuhr bell found', b is not None, b)
if b:
    cx, cy = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    adb('shell', 'input', 'swipe', str(cx), str(cy), str(cx), str(cy), '900')
    # wait until the sheet really is on screen before capturing it
    for _ in range(8):
        if any(t in ('الفجر', 'الظهر', 'العصر', 'المغرب', 'العشاء') for t, d, b in nodes()):
            break
        time.sleep(1)
    time.sleep(1)
    shot('sheet')
    tt = [t for t, d, _ in nodes()]
    check('sheet opened on a prayer', any(t in ('الفجر', 'الشروق', 'الظهر', 'العصر', 'المغرب', 'العشاء') for t in tt), tt[:14])
    check('the at-adhan row is still there', any('إشعار صوت الأذان' in t for t in tt), [t for t in tt if t][:14])
print('done', flush=True)
