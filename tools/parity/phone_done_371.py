"""3.7.1: the quick action "تم أداء الصلاة" on the adhan and iqama notifications marks the right prayer in the tracker.

Posts each notification through the app's own receiver (isolated rooted emulator), presses the real action in the shade and
reads the tracker store, then opens the tracker for a screenshot. The bell numbers (Fajr 0, Shuruq 1, Dhuhr 2 ... Isha 5) differ from the
tracker's five slots, which is what used to lose Isha and mark the wrong prayer.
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
base = datetime.datetime(2026, 12, 5, 12, 0, 0)
set_clock(base)
ALERT = {'الفجر': 0, 'الظهر': 2, 'العصر': 3, 'المغرب': 4, 'العشاء': 5}
TRACK = {'الفجر': 0, 'الظهر': 1, 'العصر': 2, 'المغرب': 3, 'العشاء': 4}
pf = f'/data/data/{pkg}/shared_prefs'
DONE = 'تم أداء الصلاة'


def tap_text(label):
    ns, _ = nodes()
    for t, b in ns:
        if t == label:
            adb('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)); time.sleep(1.5); return True
    return False


def tracker_done():
    x = adb('shell', 'cat', pf + '/prayer_tracker.xml')
    return sorted(m for m in re.findall(r'name="done_2026-12-05_(\d)" value="true"', x))


alerts = '<map>' + ''.join(f'<boolean name="enabled_{i}" value="true"/><boolean name="iqama_{i}" value="true"/>' for i in range(6)) + '<boolean name="migrated_v1" value="true"/></map>'
adb('shell', f"echo '{alerts}' > {pf}/prayer_alerts.xml; chown $(stat -c %u:%g /data/data/{pkg}) {pf}/prayer_alerts.xml; chmod 660 {pf}/prayer_alerts.xml; restorecon -R {pf}")
launch()
for kind, kname in [(1, 'iqama'), (0, 'adhan')]:
    for name, a in ALERT.items():
        adb('shell', 'am', 'force-stop', pkg)
        adb('shell', 'rm', '-f', pf + '/prayer_tracker.xml')
        adb('shell', 'cmd', 'notification', 'cancel_all') if False else None
        adb('shell', 'am', 'broadcast', '-n', pkg + '/com.example.prayer.alerts.PrayerAlertReceiver', '--ei', 'prayer_index', str(a), '--ei', 'alert_kind', str(kind), '--el', 'prayer_at', '0')
        time.sleep(3)
        adb('shell', 'cmd', 'statusbar', 'expand-notifications'); time.sleep(2)
        png = cap(); (out / f'{kname}-{name}-shade.png').write_bytes(png)
        got = tap_text(DONE)
        check(f'{kname} {name}: the notification carries "{DONE}"', got)
        time.sleep(1)
        check(f'{kname} {name}: exactly its own tracker slot is marked', tracker_done() == [str(TRACK[name])], tracker_done())
        adb('shell', 'cmd', 'statusbar', 'collapse'); time.sleep(1)
        ns, _ = nodes()
        check(f'{kname} {name}: the notification is gone after the press', not any(t == DONE for t, _ in ns))
        if kname == 'iqama':
            launch(); time.sleep(1)
            if tap_text('القائمة') and tap_text('متتبع الصلوات'):
                time.sleep(2); (out / f'{kname}-{name}-tracker.png').write_bytes(cap())
            adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
# Shuruq has nothing to track, so its notification must not offer the button
adb('shell', 'am', 'force-stop', pkg)
adb('shell', 'am', 'broadcast', '-n', pkg + '/com.example.prayer.alerts.PrayerAlertReceiver', '--ei', 'prayer_index', '1', '--ei', 'alert_kind', '0', '--el', 'prayer_at', '0')
time.sleep(3)
adb('shell', 'cmd', 'statusbar', 'expand-notifications'); time.sleep(2)
ns, _ = nodes(); (out / 'shuruq-shade.png').write_bytes(cap())
check('shuruq notification has no done button', not any(t == DONE for t, _ in ns))
print('done', flush=True)
