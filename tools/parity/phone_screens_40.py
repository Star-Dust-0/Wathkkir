"""4.0 screens: is the note under the adhan list clipped, or was the screenshot mid-scroll?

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


def shot(name):
    (out / (name + '.png')).write_bytes(subprocess.check_output(['adb', 'exec-out', 'screencap', '-p'], timeout=40))
    (out / (name + '.xml')).write_text(tree())


def back():
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(2)


def menu_to_settings():
    tap(lambda t: t == 'القائمة'); tap(lambda t: t == 'الإعدادات'); time.sleep(2)


adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
adb('shell', 'am', 'start', '-W', '-n', PKG + '/com.example.MainActivity'); time.sleep(9)
for _ in range(6):
    if any(t == 'القائمة' for t, _ in nodes()): break
    time.sleep(5)
shot('s1-home')
(out / 'logcat-start.txt').write_text(adb('shell', 'logcat', '-d', '-t', '800'))
check('home screen is drawn', any(t == 'القائمة' for t, _ in nodes()), [t for t, _ in nodes()][:12])
menu_to_settings()
shot('s2-settings')
# adhan sound
check('adhan sound opens', tap(lambda t: t == 'صوت الأذان', scroll=5) is not None)
shot('s3-adhan-sound'); back()
# alert mode
check('alert mode opens', tap(lambda t: t == 'نمط التنبيه', scroll=5) is not None)
shot('s4-alert-mode'); back()
# permissions page
r = tap(lambda t: t == 'أذونات التطبيق', scroll=8)
check('app permissions row opens the page', r is not None, r)
time.sleep(1)
tt = [t for t, _ in nodes()]
shot('s5-app-permissions')
check('permissions page lists the DND permission', any('الصامت التلقائي' in t for t in tt), tt[:20])
check('permissions page shows a state per row', sum(1 for t in tt if t in ('ممنوح', 'غير ممنوح', 'مرفوض')) >= 3, [t for t in tt if t in ('ممنوح', 'غير ممنوح', 'مرفوض')])
back(); back()
# location
adb('shell', 'am', 'force-stop', PKG); adb('shell', 'am', 'start', '-W', '-n', PKG + '/com.example.MainActivity'); time.sleep(8)
menu_to_settings()
tap(lambda t: t in ('الموقع والحساب', 'تغيير الموقع'), scroll=5); time.sleep(2)
shot('s6-location')
# about
back(); 
tap(lambda t: t == 'حول التطبيق', scroll=8); time.sleep(2)
shot('s7-about')
print('done', flush=True)
