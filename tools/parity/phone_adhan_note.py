"""4.0: is the note under the adhan list clipped, or was the screenshot mid-scroll?

Opens صوت الأذان, scrolls to the very end, screenshots it and measures the note text
against the screen: it must sit fully inside the width and above the bottom bar.
Also captures the current selected-row badge for the before/after of the green change.
"""
import subprocess, time, pathlib, json, re, xml.etree.ElementTree as ET

out = pathlib.Path('evidence'); out.mkdir(exist_ok=True)
checks = []
PKG = 'com.wathakker.app'
W, H = 1080, 2400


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
        t = z.get('text') or z.get('content-desc') or ''
        b = list(map(int, re.findall(r'\d+', z.get('bounds', '') or '')))
        if len(b) == 4:
            res.append((t, b))
    return res


def tap(pred, scroll=0):
    for _ in range(scroll + 1):
        for t, b in nodes():
            if pred(t):
                adb('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
                time.sleep(2)
                return t
        if scroll:
            adb('shell', 'input', 'swipe', '540', '1700', '540', '900', '400'); time.sleep(1)
    return None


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
for f, v in [('app_prefs', app), ('fajr_prefs', faj)]:
    adb('shell', f"echo '{v}' > {folder}/{f}.xml; chown $(stat -c %u:%g /data/data/{PKG}) {folder}/{f}.xml; "
                 f"chmod 660 {folder}/{f}.xml; restorecon -R {folder}")

adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
adb('shell', 'am', 'start', '-W', '-n', PKG + '/com.example.MainActivity'); time.sleep(9)
tap(lambda t: t == 'القائمة')
tap(lambda t: t == 'الإعدادات')
opened = tap(lambda t: t == 'صوت الأذان', scroll=4)
time.sleep(2)
t_all = [t for t, _ in nodes()]
check('adhan sound screen opened', opened is not None, opened)
(out / '0-adhan-top.png').write_bytes(subprocess.check_output(['adb', 'exec-out', 'screencap', '-p'], timeout=40))
for _ in range(3):
    adb('shell', 'input', 'swipe', '540', '1900', '540', '700', '300'); time.sleep(1)
time.sleep(1)
ns = nodes()
(out / '1-adhan-end.png').write_bytes(subprocess.check_output(['adb', 'exec-out', 'screencap', '-p'], timeout=40))
(out / '1-adhan-end.xml').write_text(tree())
note = [(t, b) for t, b in ns if 'اختر الأذان' in t]
check('note text found', bool(note), str(note[:1]))
if note:
    t, b = note[0]
    inside = b[0] >= 0 and b[2] <= W
    above_bar = b[3] <= H - 90
    check('note inside the screen width', inside, 'bounds=%s screen_width=%d' % (b, W))
    check('note above the bottom bar', above_bar, 'bottom=%d limit=%d' % (b[3], H - 90))
    check('note not clipped by the fade', b[3] <= H - 60, 'bottom=%d' % b[3])
print('done', flush=True)
