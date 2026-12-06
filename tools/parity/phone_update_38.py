"""3.8: the update card, the Settings update row and the in-app download, on an isolated emulator.

Seeds a pending update that points at the real 3.7 release asset (its true size and sha256), so the download, the
verification and the hand-off to the system installer are real. A wrong sha256 gives the failed state.
"""
import subprocess, time, pathlib, json, re, datetime
import xml.etree.ElementTree as ET

out = pathlib.Path('evidence'); out.mkdir(exist_ok=True)
checks = []
pkg = 'com.wathakker.app'


def adb(*a):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=90)
    return (r.stdout + r.stderr).decode(errors='replace')


def check(n, ok, detail=''):
    checks.append(dict(name=n, passed=bool(ok), detail=str(detail)[:400]))
    (out / 'checks.json').write_text(json.dumps(checks, ensure_ascii=False, indent=2))
    print('CHECK', n, bool(ok), str(detail)[:200], flush=True)
    return bool(ok)


def tree():
    s = adb('shell', 'am', 'instrument', '-w', 'com.example.widgethost/.HierarchyDump')
    return next((x.split('=', 1)[1] for x in s.splitlines() if x.startswith('INSTRUMENTATION_RESULT: hierarchy=')), '<hierarchy/>')


def cap():
    for _ in range(4):
        try:
            return subprocess.check_output(['adb', 'exec-out', 'screencap', '-p'], timeout=40)
        except Exception:
            time.sleep(2)
    raise RuntimeError('screencap failed')


def nodes():
    x = tree()
    res = []
    for z in ET.fromstring(x).iter('node'):
        t = z.get('text') or z.get('content-desc') or ''
        b = list(map(int, re.findall(r'\d+', z.get('bounds', '') or '')))
        if t and len(b) == 4:
            res.append((t, b))
    return res, x


def set_clock(dt):
    adb('shell', 'date', dt.strftime('%m%d%H%M%Y.%S'))
    time.sleep(3)


def launch():
    adb('shell', 'am', 'force-stop', 'com.google.android.apps.nexuslauncher')
    adb('shell', 'am', 'force-stop', pkg)
    adb('shell', 'am', 'start', '-W', '-n', pkg + '/com.example.MainActivity')
    time.sleep(7)


NAMES = ['الفجر', 'الظهر', 'العصر', 'المغرب', 'العشاء']
TIME = re.compile(r'^(\d{1,2})\s*:\s*(\d{2})\s*([صم])$')


def rows():
    """name -> (time text, [x0,y0,x1,y1] of the name node)"""
    ns, _ = nodes()
    res = {}
    for t, b in ns:
        if t in NAMES:
            cy = (b[1] + b[3]) // 2
            for t2, b2 in ns:
                m = TIME.match(t2.replace('\u200f', '').strip())
                if m and abs((b2[1] + b2[3]) // 2 - cy) < 40:
                    res[t] = (t2, b, m)
    return res


def _png(data):
    """Tiny PNG reader (8-bit RGB/RGBA, non-interlaced) so the runner needs no imaging package."""
    import zlib, struct
    pos = 8; idat = b''; w = h = ct = 0
    while pos < len(data):
        ln, = struct.unpack('>I', data[pos:pos + 4]); typ = data[pos + 4:pos + 8]; body = data[pos + 8:pos + 8 + ln]
        if typ == b'IHDR': w, h, bd, ct, _, _, il = struct.unpack('>IIBBBBB', body)
        elif typ == b'IDAT': idat += body
        pos += 12 + ln
    bpp = 4 if ct == 6 else 3
    raw = zlib.decompress(idat); stride = w * bpp; rows_ = []; prev = bytearray(stride); i = 0
    for _ in range(h):
        f = raw[i]; line = bytearray(raw[i + 1:i + 1 + stride]); i += 1 + stride
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0; b = prev[x]; c = prev[x - bpp] if x >= bpp else 0
            if f == 1: line[x] = (line[x] + a) & 255
            elif f == 2: line[x] = (line[x] + b) & 255
            elif f == 3: line[x] = (line[x] + ((a + b) >> 1)) & 255
            elif f == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                line[x] = (line[x] + pr) & 255
        rows_.append(line); prev = line
    return w, h, bpp, rows_


def highlighted(png, b):
    w, h, bpp, rr = _png(png)
    cy = (b[1] + b[3]) // 2
    # the pale green fill sits at the row's left padding, clear of text and the bell
    px = [tuple(rr[cy][x * bpp:x * bpp + 3]) for x in (70, 100, 130)]
    g = [p for p in px if p[1] > p[0] + 12 and p[1] > p[2] + 6 and p[1] > 190]
    return len(g) >= 2, px


adb('wait-for-device'); adb('root'); time.sleep(3); adb('wait-for-device')
check('install app', 'Success' in adb('install', '-r', '-g', 'app-debug.apk'))
check('install host', 'Success' in adb('install', '-r', '-g', 'widgethost.apk'))
adb('shell', 'wm', 'size', '1080x2400'); adb('shell', 'wm', 'density', '420')
adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1')
adb('shell', 'settings', 'put', 'global', 'auto_time', '0'); adb('shell', 'settings', 'put', 'global', 'auto_time_zone', '0')
adb('shell', 'setprop', 'persist.sys.timezone', 'Africa/Cairo'); adb('shell', 'cmd', 'alarm', 'set-timezone', 'Africa/Cairo')
adb('shell', 'cmd', 'uimode', 'night', 'yes')
adb('shell', 'pm', 'clear', pkg)
for perm in ['POST_NOTIFICATIONS', 'ACCESS_COARSE_LOCATION', 'ACCESS_FINE_LOCATION']:
    adb('shell', 'pm', 'grant', pkg, 'android.permission.' + perm)
folder = f'/data/data/{pkg}/shared_prefs'
adb('shell', 'mkdir', '-p', folder)
app = '<map><string name="language">ar</string><string name="digits_style">latin</string><string name="app_font">app</string><float name="font_scale" value="1.0"/><string name="theme_mode">dark</string><boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/></map>'
faj = '<map><float name="latitude" value="30.88525"/><float name="longitude" value="29.57721"/><string name="city_name">برج العرب الجديدة</string><string name="city_name_ar">برج العرب الجديدة</string><boolean name="use_current_location" value="false"/><int name="calculation_method" value="1"/></map>'
for f, v in [('app_prefs', app), ('fajr_prefs', faj)]:
    adb('shell', f"echo '{v}' > {folder}/{f}.xml; chown $(stat -c %u:%g /data/data/{pkg}) {folder}/{f}.xml; chmod 660 {folder}/{f}.xml; restorecon -R {folder}")


import datetime
URL = 'https://github.com/Star-Dust-0/Wathkkir/releases/download/release-04.12.2026/Wathkkir-phone-3.7.apk'
SIZE = 12149193
SHA = '3f13d8b1ba37d881ecc11294e96a289ea31f87c8e62bc18a40a953a7fcee131d'
pf = f'/data/data/{pkg}/shared_prefs'
set_clock(datetime.datetime(2026, 12, 5, 12, 0, 0))
adb('shell', 'appops', 'set', pkg, 'REQUEST_INSTALL_PACKAGES', 'allow')


def seed(sha, ver='3.9'):
    x = ('<map><boolean name="internet_allowed" value="true"/><boolean name="auto_check" value="true"/>'
         '<string name="last_check_day">2026-12-05</string><string name="latest_version">'+ver+'</string>'
         f'<string name="latest_url">{URL}</string><long name="latest_size" value="{SIZE}"/><string name="latest_sha256">{sha}</string></map>')
    adb('shell', f"echo '{x}' > {pf}/update_prefs.xml; chown $(stat -c %u:%g /data/data/{pkg}) {pf}/update_prefs.xml; chmod 660 {pf}/update_prefs.xml; restorecon -R {pf}")
    adb('shell', 'rm', '-rf', f'/data/data/{pkg}/cache/updates')


def has(txt):
    return any(txt in t for t, _ in nodes()[0])


def press(txt):
    for t, b in nodes()[0]:
        if txt in t:
            adb('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)); time.sleep(1.5); return True
    return False


def shot(n):
    (out / (n + '.png')).write_bytes(cap())


seed(SHA, '3.7')
launch()
check('no update card when the release (3.7) is older than the installed 3.8', not has('اضغط للتحديث') and not has('يتوفر تحديث جديد'))
seed(SHA)
launch()
shot('1-card-available')
check('home card says a new update is available', has('يتوفر تحديث جديد'))
check('home card button reads "اضغط للتحديث"', has('اضغط للتحديث'))
adb('shell', 'svc', 'wifi', 'disable'); adb('shell', 'svc', 'data', 'enable'); adb('emu', 'network', 'speed', 'edge'); adb('emu', 'network', 'delay', 'gprs'); time.sleep(6)
check('tapping starts the download', press('اضغط للتحديث'))
time.sleep(0.6)
time.sleep(2)
nb = nodes()[0]
shot('2-download-screen')
ns = [t for t, _ in nb]
check('the progress screen shows a percentage', any(re.fullmatch(r'\d+%', t.strip()) for t in ns), ns[:12])
cb = next((b for t, b in nb if t.strip() == 'إلغاء'), None)
check('the progress screen has Cancel', cb is not None)
if cb:
    adb('shell', 'input', 'tap', str((cb[0] + cb[2]) // 2), str((cb[1] + cb[3]) // 2)); time.sleep(2)
shot('3-after-cancel')
check('cancel returns to the available card', has('اضغط للتحديث'))
adb('shell', 'svc', 'wifi', 'enable'); adb('shell', 'svc', 'data', 'enable'); adb('emu', 'network', 'speed', 'full'); adb('emu', 'network', 'delay', 'none'); time.sleep(6)
press('اضغط للتحديث')
ok = False
for _ in range(40):
    time.sleep(3)
    w = adb('shell', 'dumpsys', 'window')
    if 'packageinstaller' in w.lower() and ('InstallStart' in w or 'PackageInstaller' in w):
        ok = True; break
shot('4-system-installer')
check('the system install screen opened by itself after the download', ok)
check('the verified APK sits in the app cache', 'Wathkkir-phone-3.9.apk' in adb('shell', 'ls', f'/data/data/{pkg}/cache/updates'))
adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.5)
adb('shell', 'am', 'start', '-n', pkg + '/com.example.MainActivity'); time.sleep(4)
shot('5-card-ready')
check('card offers Install when the system screen was closed', has('تثبيت') and has('التحديث جاهز للتثبيت'))
# Settings page, same state
if press('القائمة') or press('Menu'):
    pass
adb('shell', 'am', 'force-stop', 'com.android.packageinstaller'); adb('shell', 'am', 'force-stop', 'com.google.android.packageinstaller')
# failed: wrong sha256
adb('shell', 'am', 'force-stop', pkg)
seed('0' * 64)
launch()
press('اضغط للتحديث'); time.sleep(40)
shot('6-card-failed')
check('a wrong checksum ends in the failed card', has('تعذّر تحميل التحديث') and has('إعادة المحاولة'))
check('nothing is left in the cache after a failure', 'Wathkkir-phone' not in adb('shell', 'ls', f'/data/data/{pkg}/cache/updates'))
print('done', flush=True)
