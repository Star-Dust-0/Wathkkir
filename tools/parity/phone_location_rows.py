"""4.0 repro: every row of the location card must open its own action.

Row 1 'الموقع الحالي' -> GPS, row 2 'اختر الدولة والمدينة' -> the city picker,
row 3 (city name) -> the city picker too, its pencil -> the inline custom-name editor.
Currently row 2 only flips the radio and opens nothing.
"""
import subprocess, time, pathlib, json, re, xml.etree.ElementTree as ET

out = pathlib.Path('evidence'); out.mkdir(exist_ok=True)
checks = []
PKG = 'com.wathakker.app'
CITY = 'برج العرب الجديدة'


def adb(*a, timeout=60):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=timeout)
    return (r.stdout + r.stderr).decode(errors='replace')


def check(n, ok, detail=''):
    checks.append(dict(name=n, passed=bool(ok), detail=str(detail)[:700]))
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
            res.append((t, b, z.get('class', '')))
    return res


def texts():
    return [t for t, _, _ in nodes() if t]


def tap(pred, tries=6, scroll=False):
    for _ in range(tries):
        for t, b, _ in nodes():
            if pred(t):
                adb('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
                time.sleep(2)
                return t
        if scroll:
            adb('shell', 'input', 'swipe', '540', '1700', '540', '900', '400'); time.sleep(1)
        else:
            break
    return None


def shot(name):
    (out / (name + '.png')).write_bytes(subprocess.check_output(['adb', 'exec-out', 'screencap', '-p'], timeout=40))
    (out / (name + '.xml')).write_text(tree())


def has_search():
    return any('بحث عن مدينة' in t for t in texts())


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
faj = (f'<map><float name="latitude" value="30.88525"/><float name="longitude" value="29.57721"/>'
       f'<string name="city_name">{CITY}</string><string name="city_name_ar">{CITY}</string>'
       '<boolean name="use_current_location" value="false"/><int name="calculation_method" value="1"/></map>')
for f, v in [('app_prefs', app), ('fajr_prefs', faj)]:
    adb('shell', f"echo '{v}' > {folder}/{f}.xml; chown $(stat -c %u:%g /data/data/{PKG}) {folder}/{f}.xml; "
                 f"chmod 660 {folder}/{f}.xml; restorecon -R {folder}")

adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
adb('shell', 'am', 'start', '-W', '-n', PKG + '/com.example.MainActivity'); time.sleep(9)

# reach the screen: tap the city name on the prayer tab, else drawer > settings > first row
opened = tap(lambda t: t == CITY)
if not opened:
    tap(lambda t: t == 'القائمة')
    tap(lambda t: t == 'الإعدادات')
    tap(lambda t: t == 'تغيير الموقع', scroll=True)
time.sleep(2)
t_all = texts()
check('location screen opened', 'الموقع والحساب' in t_all, t_all[:25])
shot('loc-0-screen')

# --- row 2: choose country and city ---
tapped = tap(lambda t: t == 'اختر الدولة والمدينة')
time.sleep(2)
t2 = texts()
shot('loc-1-row2')
check('row2 tapped', tapped is not None, tapped)
check('row2 opens the city picker', has_search(), 'search field present=%s texts=%s' % (has_search(), t2[:25]))
adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(2)

# --- row 3: the city value row ---
tapped3 = tap(lambda t: CITY in t and t != 'اختر الدولة والمدينة')
time.sleep(2)
t3 = texts()
shot('loc-2-row3')
check('row3 opens the city picker', has_search(), 'search field present=%s texts=%s' % (has_search(), t3[:25]))
adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(2)

# --- pencil: inline custom name editor ---
tap(lambda t: t == 'تعديل اسم المدينة')
time.sleep(2)
t4 = nodes()
edit = any(c.endswith('EditText') for _, _, c in t4)
shot('loc-3-pencil')
check('pencil opens the inline name editor', edit, [c for _, _, c in t4 if 'Edit' in c][:3])
print('done', flush=True)
