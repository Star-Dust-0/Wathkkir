"""3.7.1 hotfix verification: update check (welcome card + Settings), and the worldwide city search.
Evidence in evidence/. No release, no real-device data; the update check itself is never allowed to reach the network here
unless the script presses Allow, and then only api.github.com is asked for the latest release.
"""
import subprocess, time, pathlib, json, re, xml.etree.ElementTree as ET

out = pathlib.Path('evidence'); out.mkdir(exist_ok=True)
checks = []; states = {}
slug = 'h371'
pkg = 'com.wathakker.app'


def adb(*a):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=90)
    return (r.stdout + r.stderr).decode(errors='replace')


def check(n, ok, detail=''):
    checks.append(dict(name=n, passed=bool(ok), detail=detail))
    (out / 'checks.json').write_text(json.dumps(checks, ensure_ascii=False, indent=2))
    print('CHECK', n, bool(ok), detail, flush=True)
    return bool(ok)


def tree():
    s = adb('shell', 'am', 'instrument', '-w', 'com.example.widgethost/.HierarchyDump')
    return next((x.split('=', 1)[1] for x in s.splitlines() if x.startswith('INSTRUMENTATION_RESULT: hierarchy=')), '<hierarchy/>')


def _cap():
    """adb exec-out screencap occasionally fails with 255 on a loaded emulator; retry it."""
    last = None
    for _ in range(4):
        try:
            return subprocess.check_output(['adb', 'exec-out', 'screencap', '-p'], timeout=40)
        except Exception as e:
            last = e
            time.sleep(2)
    raise last


def shot(n):
    x = tree()
    (out / (slug + '-' + n + '.xml')).write_text(x)
    (out / (slug + '-' + n + '.png')).write_bytes(_cap())
    states[n] = [(z.get('text', ''), z.get('content-desc', '')) for z in ET.fromstring(x).iter('node') if z.get('text') or z.get('content-desc')]
    (out / 'states.json').write_text(json.dumps(states, ensure_ascii=False, indent=2))
    print('SHOT', n, [t for t, _ in states[n]][:40], flush=True)


def texts():
    return [t for t, d in states.get('__live', [])]


def live():
    root = ET.fromstring(tree())
    states['__live'] = [(z.get('text', ''), z.get('content-desc', '')) for z in root.iter('node') if z.get('text') or z.get('content-desc')]
    return states['__live']


def has(label):
    return any(label in (t or d) for t, d in live())


def rect(n):
    return list(map(int, re.findall(r'\d+', n.get('bounds', ''))))


def touch(n):
    b = rect(n)
    if len(b) != 4 or b[0] >= b[2] or b[1] >= b[3] or b[3] > 2340:
        return False
    adb('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
    time.sleep(.9)
    return True


def tap(label):
    root = ET.fromstring(tree())
    parents = {c: p for p in root.iter() for c in p}
    for n in root.iter('node'):
        if label not in [n.get('text'), n.get('content-desc')]:
            continue
        t = n
        while t.get('clickable') != 'true' and t in parents:
            t = parents[t]
        if t.get('clickable') == 'true' and t.get('enabled') == 'true' and touch(n):
            return True
    return False


def tap_desc(desc):
    root = ET.fromstring(tree())
    for n in root.iter('node'):
        if n.get('content-desc') == desc and touch(n):
            return True
    return False


def long_press(desc):
    root = ET.fromstring(tree())
    for n in root.iter('node'):
        if n.get('content-desc') != desc:
            continue
        b = rect(n)
        if len(b) == 4 and b[0] < b[2] and b[1] < b[3]:
            cx, cy = str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)
            adb('shell', 'input', 'swipe', cx, cy, cx, cy, '900')
            time.sleep(.8)
            return True
    return False


def screencap(n):
    """Screenshot without a hierarchy dump, for screens owned by another app (the system picker)."""
    (out / (slug + '-' + n + '.png')).write_bytes(_cap())
    print('CAP', n, flush=True)


def toggle_first_switch():
    root = ET.fromstring(tree())
    for n in root.iter('node'):
        if n.get('checkable') == 'true' or n.get('class', '').endswith('Switch'):
            if touch(n):
                return True
    return False


def scroll_dialog():
    """Scroll the open sheet itself. A swipe over the scrim dismisses it, and the sheet can be
    taller than the screen, so swipe inside the last scrollable node in the hierarchy (the sheet
    is drawn after the screen behind it)."""
    root = ET.fromstring(tree())
    boxes = []
    for n in root.iter('node'):
        if n.get('scrollable') == 'true':
            b = rect(n)
            if len(b) == 4 and b[0] < b[2] and b[1] < b[3]:
                boxes.append(b)
    if boxes:
        b = boxes[-1]
        cx = (b[0] + b[2]) // 2
        y0, y1 = b[3] - 80, b[1] + 100
        if y0 > y1 + 60:
            adb('shell', 'input', 'swipe', str(cx), str(y0), str(cx), str(y1), '500')
            time.sleep(.9)
            return True
    adb('shell', 'input', 'swipe', '540', '1500', '540', '800', '500')
    time.sleep(.9)
    return False


_SCREEN = []


def set_size(w, h):
    """wm size changes the screen the gestures have to aim at, so the cache is dropped with it."""
    adb('shell', 'wm', 'size', '%dx%d' % (w, h))
    _SCREEN[:] = [w, h]


def screen_size():
    if not _SCREEN:
        out = adb('shell', 'wm', 'size')
        m = re.search(r'Override size: (\d+)x(\d+)', out) or re.search(r'(\d+)x(\d+)', out)
        _SCREEN[:] = [int(m.group(1)), int(m.group(2))] if m else [1080, 2400]
    return _SCREEN[0], _SCREEN[1]


def swipe(up=True):
    # Gestures were hard-coded to 1080x2400, so once wm size shrank the screen a swipe started
    # below the bottom edge and did nothing: the small-screen pass could not scroll at all.
    w, h = screen_size()
    x = str(w // 2)
    a, b = (int(h * .72), int(h * .30)) if up else (int(h * .30), int(h * .72))
    adb('shell', 'input', 'swipe', x, str(a), x, str(b), '350')
    time.sleep(.7)


def find(label, tries=5):
    for _ in range(tries):
        if has(label):
            return True
        swipe()
    return False


def choose(label, tries=6):
    for _ in range(tries):
        if tap(label):
            return True
        swipe()
    return False


def launch():
    adb('shell', 'am', 'force-stop', pkg)
    adb('shell', 'am', 'start', '-W', '-n', pkg + '/com.example.MainActivity')
    # The emulator occasionally throws a "<app> isn't responding" dialog over everything (it did on
    # the 05:44 run). Clear it and retry until the app is the resumed activity.
    for _ in range(10):
        time.sleep(3)
        cur = [l for l in adb('shell', 'dumpsys', 'activity', 'activities').splitlines() if 'mResumedActivity' in l]
        if cur and pkg in cur[0]:
            time.sleep(1)
            return True
        tap('Wait') or tap('Close app')
        adb('shell', 'am', 'start', '-n', pkg + '/com.example.MainActivity')
    return False


def prefs(name='app_prefs'):
    x = adb('shell', 'cat', '/data/data/%s/shared_prefs/%s.xml' % (pkg, name))
    try:
        return {n.get('name'): n.get('value', n.text) for n in ET.fromstring(x).iter() if n.get('name')}
    except Exception:
        return {'parse_error': x}


def type_number(value):
    nodes = [n for n in ET.fromstring(tree()).iter('node') if n.get('class') == 'android.widget.EditText']
    if not nodes or not touch(nodes[0]):
        return False
    adb('shell', 'input', 'keyevent', 'KEYCODE_MOVE_END')
    for _ in range(6):
        adb('shell', 'input', 'keyevent', 'KEYCODE_DEL')
    adb('shell', 'input', 'text', value)
    time.sleep(.6)
    return True



adb('wait-for-device'); adb('root'); time.sleep(3); adb('wait-for-device')
print(adb('install', '-r', '-g', 'app-debug.apk')[-200:], flush=True)
print(adb('install', '-r', '-g', 'widgethost.apk')[-200:], flush=True)
set_size(1080, 2400); adb('shell', 'wm', 'density', '420')
adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1')
folder = '/data/data/%s/shared_prefs' % pkg


def seed(files):
    adb('shell', 'pm', 'clear', pkg)
    for perm in ['POST_NOTIFICATIONS', 'ACCESS_COARSE_LOCATION', 'ACCESS_FINE_LOCATION']:
        adb('shell', 'pm', 'grant', pkg, 'android.permission.' + perm)
    adb('shell', 'mkdir', '-p', folder)
    for name, v in files.items():
        adb('shell', "echo '%s' > %s/%s.xml; chown $(stat -c %%u:%%g /data/data/%s) %s/%s.xml; chmod 660 %s/%s.xml; restorecon -R %s"
            % (v, folder, name, pkg, folder, name, folder, name, folder))


def app_prefs(theme, extra=''):
    return ('<map><string name="language">ar</string><string name="digits_style">latin</string><string name="app_font">app</string>'
            '<float name="font_scale" value="1.0"/><string name="theme_mode">%s</string>%s</map>' % (theme, extra))


DONE = '<boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/>'
CAIRO = ('<map><float name="latitude" value="30.0444"/><float name="longitude" value="31.2357"/><string name="city_name">القاهرة</string>'
         '<string name="city_name_ar">القاهرة</string><boolean name="use_current_location" value="false"/><int name="calculation_method" value="1"/></map>')

for theme in ['light', 'dark']:
    adb('shell', 'cmd', 'uimode', 'night', 'yes' if theme == 'dark' else 'no')
    # --- 1) welcome flow: the new last card ---------------------------------------------------
    try:
        seed({'app_prefs': app_prefs(theme, '<int name="onb_page" value="7"/>'), 'fajr_prefs': CAIRO})
        launch(); time.sleep(2)
        shot(theme + '-01-onboarding-updates')
        check(theme + ': welcome card shows Allow and Not now', has('السماح') and has('ليس الآن'))
        check(theme + ': welcome card shows the caption',
              has('الإنترنت مطلوبة للبحث عن التحديثات فقط، ويمكنك تغيير ذلك لاحقًا من الإعدادات.'))
        check(theme + ': nothing allowed before the user answers', prefs('update_prefs').get('internet_allowed') in (None, 'false'),
              str(prefs('update_prefs')))
        check(theme + ': Not now taps', tap('ليس الآن'))
        time.sleep(3)
        check(theme + ': Not now leaves internet off', prefs('update_prefs').get('internet_allowed') == 'false', str(prefs('update_prefs')))
    except Exception as e:
        check(theme + ' welcome step', False, repr(e))
    # --- 2) Settings > Updates ----------------------------------------------------------------
    try:
        seed({'app_prefs': app_prefs(theme, DONE), 'fajr_prefs': CAIRO})
        launch(); time.sleep(1)
        ok = (tap('القائمة') or tap('Menu')) and tap('الإعدادات')
        check(theme + ': settings opens', ok)
        time.sleep(2)
        check(theme + ': Updates section is at the end', find('البحث التلقائي عن التحديثات', 12))
        shot(theme + '-02-settings-updates-off')
        check(theme + ': check row asks to allow first', has('اسمح بالاتصال بالإنترنت أولًا'))
        check(theme + ': no connection yet', prefs('update_prefs').get('internet_allowed') in (None, 'false'))
        check(theme + ': Allow in settings', tap('السماح'))
        time.sleep(1.5)
        check(theme + ': allowed is saved', prefs('update_prefs').get('internet_allowed') == 'true', str(prefs('update_prefs')))
        shot(theme + '-03-settings-updates-allowed')
        check(theme + ': Check button tapped', tap('بحث'))
        time.sleep(9)
        shot(theme + '-04-settings-updates-result')
        res = [t for t, _ in live() if 'الإصدار' in t or 'أحدث' in t or 'تعذّر' in t or 'يتوفر' in t]
        check(theme + ': the check ends with a result line', bool(res), str(res))
        print('UPDATE RESULT', res, prefs('update_prefs'), flush=True)
    except Exception as e:
        check(theme + ' settings step', False, repr(e))

# --- 3) city search ---------------------------------------------------------------------------
adb('shell', 'cmd', 'uimode', 'night', 'no')
try:
    seed({'app_prefs': app_prefs('light', DONE), 'fajr_prefs': CAIRO})
    launch(); time.sleep(1)
    ok = (tap('القائمة') or tap('Menu')) and tap('الإعدادات') and choose('تغيير الموقع')
    check('location screen opens', ok)
    time.sleep(1.5)
    check('manual city row opens the list', tap('Cairo') or tap('القاهرة'))
    time.sleep(2)
    shot('05-city-dialog')
    for q, expect in [('Burj', 'برج العرب'), ('Sao Paulo', 'البرازيل'), ('Osaka', 'اليابان'), ('Springfield', 'الولايات المتحدة')]:
        nodes_ = [n for n in ET.fromstring(tree()).iter('node') if n.get('class') == 'android.widget.EditText']
        if nodes_ and touch(nodes_[0]):
            adb('shell', 'input', 'keyevent', 'KEYCODE_MOVE_END')
            for _ in range(24):
                adb('shell', 'input', 'keyevent', 'KEYCODE_DEL')
            adb('shell', 'input', 'text', q.replace(' ', '%s'))
            time.sleep(2.5)
            shot('06-city-' + q.replace(' ', '-'))
            check('search ' + q, any(expect in t for t, _ in live()), str([t for t, _ in live()][:12]))
    # pick the first Burj result and check the saved coordinates
    nodes_ = [n for n in ET.fromstring(tree()).iter('node') if n.get('class') == 'android.widget.EditText']
    if nodes_ and touch(nodes_[0]):
        for _ in range(24):
            adb('shell', 'input', 'keyevent', 'KEYCODE_DEL')
        adb('shell', 'input', 'text', 'Burj%sal%sArab%sal')
        time.sleep(2.5)
        check('Burj al Arab al Jadidah is listed', has('برج العرب الجديدة'))
        if tap('برج العرب الجديدة'):
            time.sleep(2)
            fp = prefs('fajr_prefs')
            shot('07-city-picked')
            check('picked city is saved with its coordinates', abs(float(fp.get('latitude', '0')) - 30.885) < .01 and abs(float(fp.get('longitude', '0')) - 29.577) < .01, str(fp))
except Exception as e:
    check('city step', False, repr(e))
print('done', flush=True)
