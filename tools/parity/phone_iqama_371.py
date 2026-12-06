"""3.7.1: the current prayer stays highlighted in the prayer list while its iqama countdown runs.

Seeds Burj al Arab al Jadidah, reads the five prayer times off the list, then for each prayer sets the
emulator clock a few minutes after its time (inside the iqama window), relaunches and checks that
the countdown shows the iqama label AND that the prayer's own row carries the green current-prayer fill.
Also checks the minutes after the iqama window, where the next prayer must be the highlighted one.
Evidence (screenshots, hierarchy dumps) lands in evidence/. Isolated emulator only.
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
adb('shell', 'wm', 'size', '1080x3400'); adb('shell', 'wm', 'density', '420')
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

# Friday is skipped: Dhuhr has no iqama. 2026-12-05 is a Saturday.
base = datetime.datetime(2026, 12, 5, 4, 0, 0)
set_clock(base)
launch()
r = rows()
check('five prayer rows read', len(r) == 5, list(r.keys()))
(out / 'baseline.png').write_bytes(cap())
IQ = {'الفجر': 25, 'الظهر': 20, 'العصر': 20, 'المغرب': 10, 'العشاء': 20}
order = NAMES
for i, name in enumerate(order):
    if name not in r:
        check(name + ' row present', False); continue
    m = r[name][2]
    h, mi, ap = int(m.group(1)), int(m.group(2)), m.group(3)
    if ap == 'م' and h < 12: h += 12
    if ap == 'ص' and h == 12: h = 0
    t0 = base.replace(hour=h, minute=mi, second=0)
    # inside the iqama window: 4 minutes after the adhan time
    set_clock(t0 + datetime.timedelta(minutes=4, seconds=20))
    launch()
    png = cap(); (out / f'iqama-{i}-{name}.png').write_bytes(png)
    ns, x = nodes(); (out / f'iqama-{i}-{name}.xml').write_text(x)
    label = any('الإقامة' in t for t, _ in ns)
    check(name + ': iqama countdown is showing', label)
    rr = rows()
    ok, px = highlighted(png, rr[name][1]) if name in rr else (False, [])
    check(name + ': its own row is highlighted during iqama', ok, px)
    others = [highlighted(png, rr[n][1])[0] for n in order if n != name and n in rr]
    check(name + ': no other prayer row is highlighted', not any(others))
    # after the iqama window the highlight must move on to the next prayer, as before
    set_clock(t0 + datetime.timedelta(minutes=IQ[name] + 2))
    launch()
    png2 = cap(); (out / f'after-{i}-{name}.png').write_bytes(png2)
    rr = rows()
    nxt = order[i + 1] if i + 1 < len(order) else None
    if i == 0:
        check(name + ': after iqama the next entry is the sunrise row, not Dhuhr', any('الشروق' in t for t, _ in nodes()[0]) and not (nxt in rr and highlighted(png2, rr[nxt][1])[0]))
    elif nxt and nxt in rr:
        check(name + ': after iqama the next prayer (' + nxt + ') is highlighted', highlighted(png2, rr[nxt][1])[0])
    check(name + ': after iqama this row is no longer highlighted', not highlighted(png2, rr[name][1])[0] if name in rr else False)
print('done', flush=True)
