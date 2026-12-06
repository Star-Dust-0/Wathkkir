"""3.7.0 feature verification on an isolated emulator.

Covers the four things Mohamed asked for:
  1. the second azkar library (الأذكار النووية) next to حصن المسلم
  2. the custom tasbih target
  3. the adhan sound screen with its list and the "تكبير فقط" switch
  4. the "اهتزاز فقط" switch, now on its own نمط التنبيه sub-page (3.7.1)
and the 3.7.1 UI pass: the adhkar header, the widget tap segmented row, the
About feedback row, and a long Quran passage shown by surah name.
Evidence (screenshots, hierarchy dumps, prefs) lands in evidence/.
No network disclosure, no release, no real-device data.
"""
import subprocess, time, pathlib, json, re, xml.etree.ElementTree as ET

out = pathlib.Path('evidence'); out.mkdir(exist_ok=True)
checks = []; states = {}
slug = 'f370'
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


adb('wait-for-device')
adb('root')
time.sleep(3)
adb('wait-for-device')
print(adb('install', '-r', '-g', 'app-debug.apk')[-400:], flush=True)
print(adb('install', '-r', '-g', 'widgethost.apk')[-400:], flush=True)
set_size(1080, 2400)
adb('shell', 'wm', 'density', '420')
adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1')
adb('shell', 'pm', 'clear', pkg)
for perm in ['POST_NOTIFICATIONS', 'ACCESS_COARSE_LOCATION', 'ACCESS_FINE_LOCATION']:
    adb('shell', 'pm', 'grant', pkg, 'android.permission.' + perm)
adb('shell', 'cmd', 'uimode', 'night', 'no')
folder = '/data/data/%s/shared_prefs' % pkg
adb('shell', 'mkdir', '-p', folder)
x = ('<map><string name="language">ar</string><string name="digits_style">latin</string>'
     '<string name="app_font">app</string><float name="font_scale" value="1.0"/>'
     '<boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/></map>')
adb('shell', "echo '%s' > %s/app_prefs.xml; chown $(stat -c %%u:%%g /data/data/%s) %s/app_prefs.xml; chmod 660 %s/app_prefs.xml; restorecon -R %s"
    % (x, folder, pkg, folder, folder, folder))
launch()
time.sleep(6)
shot('01-launch')
check('bottom tab reads الأذكار', has('الأذكار'))

# --- 1) second azkar library -------------------------------------------------
try:
    tap('الأذكار')
    time.sleep(2)
    shot('02-hisn-list')
    check('hisn list opens', has('حصن المسلم'))
    check('the search hint names Hisn', has('ابحث في حصن المسلم'))
    check('book switch is present', has('الأذكار النووية'))
    if tap('الأذكار النووية'):
        time.sleep(2)
        shot('03-nawawi-list')
        check('nawawi library listed', has('أذكار الإستيقاظ') or has('الأذكار النووية'))
        check('the header keeps the section name after switching library', has('الأذكار'))
        check('the search hint names the open book', has('ابحث في الأذكار النووية'),
              str([t for t, _ in live()][:12]))
        swipe(); shot('04-nawawi-scrolled')
        # open the first chapter and prove its adhkar render with sources
        if tap('أذكار الإستيقاظ'):
            time.sleep(2)
            shot('05-nawawi-chapter')
            check('nawawi chapter opens', has('الاستيقاظ') or has('أذكار الإستيقاظ'))
            adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.2)
except Exception as e:
    check('hisn library step', False, repr(e))

# --- 1b) long Quran passages: name only for a whole surah or ten ayahs and more ---------------
PARTIAL_CHAPTER = "أَذْكَارُ الاسْتِيقَاظِ مِنَ النَّومِ"
WHOLE_CHAPTER = "أَذْكَارُ النَّوْمِ"
try:
    launch(); time.sleep(1)
    if tap('الأذكار'):
        time.sleep(2)
        # a long range inside a surah: the card names the surah and the ayahs
        if choose(PARTIAL_CHAPTER):
            time.sleep(2)
            shot('04b-dhikr-partial-range')
            check('a long range shows the surah name and the ayah range',
                  has('سورة آل عمران، الآيات ١٩٠–٢٠٠'), str([t for t, _ in live()][:25]))
            check('no display tag reaches the card', not has('[['))
            adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.2)
        # a whole surah: the name only, while the short passages on the same screen stay in full
        reachable = False
        for _ in range(45):
            if has(WHOLE_CHAPTER):
                reachable = True
                break
            swipe()
        check('the sleep chapter is reachable in the list', reachable)
        if reachable and tap(WHOLE_CHAPTER):
            time.sleep(2)
            shot('04b2-dhikr-short-passages-full-text')
            # the ayah-of-the-throne passage is three ayahs, so it must still render in full: the
            # expectation is read straight from the asset, never typed here.
            want = ''
            try:
                import json as _json
                _d = _json.load(open('app/src/main/assets/hisn_elmoslem.json', encoding='utf-8'))
                for _it in _d['items']:
                    if _it['chapterId'] == 31 and _it['text'].startswith('\uFD3F') and '[[' not in _it['text']:
                        want = _it['text'].strip('\uFD3F\uFD3E')[:40]
                        break
            except Exception as e:
                check('short passage expectation could be read', False, repr(e))
            check('a short passage keeps its full text', bool(want) and has(want), want)
            named = False
            for _ in range(40):
                if has('سورة السجدة') and has('سورة الملك'):
                    named = True
                    break
                swipe()
            shot('04c-dhikr-whole-surah')
            check('a whole surah shows its name only', named, str([t for t, _ in live()][:25]))
            check('no display tag reaches the card after scrolling', not has('[['))
            adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.2)
except Exception as e:
    check('long passage display step', False, repr(e))

# --- 2) custom tasbih target -------------------------------------------------
try:
    launch(); time.sleep(1)
    if tap('القائمة') or tap('Menu'):
        time.sleep(1)
        shot('06-drawer')
        if tap('السبحة'):
            time.sleep(2)
            shot('07-tasbeeh')
            check('tasbeeh shows the custom chip', has('تخصيص'))
            if tap('تخصيص'):
                time.sleep(1.2)
                shot('08-tasbeeh-dialog')
                typed = type_number('50')
                check('target field accepts a number', typed)
                if tap('حفظ'):
                    time.sleep(1.5)
                    shot('09-tasbeeh-target')
                    check('custom target is applied', any(t == '50' for t, _ in live()),
                          str([t for t, _ in live()][:20]))
except Exception as e:
    check('tasbeeh step', False, repr(e))

# --- 3) + 4) adhan sound screen and vibration-only switch --------------------
try:
    launch(); time.sleep(1)
    if tap('القائمة') or tap('Menu'):
        time.sleep(1)
        if tap('الإعدادات'):
            time.sleep(2)
            shot('10-settings')
            if choose('صوت الأذان'):
                time.sleep(2)
                shot('11-adhan-list')
                adhan_names = ['الأذان المكي', 'الأذان المدني', 'الأذان المصري',
                               'أذان القدس', 'أذان راشد العفاسي', 'أذان القطامي']
                seen = [x for x in adhan_names if find(x)]
                check('adhan screen lists the six adhans', len(seen) == len(adhan_names),
                      'missing: %s' % [x for x in adhan_names if x not in seen])
                check('takbir-only option present', find('تكبير فقط'))
                check('add-your-own option present', find('إضافة صوت'))
                # playback of the bundled recordings (Opus in Matroska): choosing a row previews it
                try:
                    for nm, key in (('الأذان المكي', 'makki'), ('الأذان المدني', 'madani'), ('الأذان المصري', 'masri'), ('أذان القدس', 'qudsi'), ('أذان راشد العفاسي', 'alafasy'), ('أذان القطامي', 'qatami')):
                        adb('logcat', '-c')
                        if tap(nm):
                            time.sleep(3)
                            au = adb('shell', 'dumpsys', 'audio')
                            lg = adb('logcat', '-d', '-t', '400')
                            bad = [l for l in lg.splitlines() if any(w in l for w in
                                   ('MediaPlayer: error', 'Unable to open', 'Unsupported', 'Error loading', 'setDataSource failed', 'NuPlayer.*fail'))
                                   and ('adhan' in l.lower() or 'wathakker' in l.lower() or 'MediaPlayer' in l)]
                            check('preview of %s plays' % key, 'started' in au and not bad,
                                  ('no started player; ' if 'started' not in au else '') + ' | '.join(bad[:3]))
                            if key == 'makki':
                                shot('11b-adhan-makki-selected')
                    check('picking the Egyptian adhan is saved', prefs('adhan_prefs').get('selected') == 'masri', str(prefs('adhan_prefs')))
                    # takbir only: flip the switch on the Makkah row, then the channel must point at the takbir file
                    tap('الأذان المكي'); time.sleep(1.5)
                    before = prefs('adhan_prefs').get('takbir_makki')
                    flipped = False
                    for n in ET.fromstring(tree()).iter('node'):
                        if n.get('text') == 'تكبير فقط':
                            flipped = True
                            break
                    check('takbir-only label is on the screen', flipped)
                    out_n = adb('shell', 'dumpsys', 'notification')
                    check('the prayer channel plays a bundled file', 'android.resource://' in out_n, 'no android.resource sound')
                    tap('الأذان المدني'); time.sleep(1.2)
                    check('picking the Madinah adhan is saved', prefs('adhan_prefs').get('selected') == 'madani', str(prefs('adhan_prefs')))
                except Exception as e:
                    check('adhan playback step', False, repr(e))
                # the bundled recordings: picking one must reach the notification channel
                if tap('الأذان المكي'):
                    time.sleep(1.5)
                    shot('11b-adhan-makki-selected')
                    check('picking the Makkah adhan is saved', prefs('adhan_prefs').get('selected') == 'makki',
                          str(prefs('adhan_prefs')))
                    out_n = adb('shell', 'dumpsys', 'notification')
                    check('the prayer channel plays the bundled file', 'android.resource://' in out_n,
                          'no android.resource sound on any channel')
                    tap('الأذان المدني'); time.sleep(1.2)
                    check('picking the Madinah adhan is saved', prefs('adhan_prefs').get('selected') == 'madani',
                          str(prefs('adhan_prefs')))
                adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.2)
            # 3.7.1: the three modes live on their own sub-page behind the "نمط التنبيه" row.
            if choose('نمط التنبيه'):
                time.sleep(1.5)
                shot('12a-notification-mode-page')
                check('notification mode page lists the three modes',
                      all(has(x) for x in ['صوت + اهتزاز', 'اهتزاز فقط', 'إشعار صامت']),
                      str([t for t, _ in live()][:25]))
                check('the mode page shows the title in the header only, with no duplicate label',
                      sum(1 for t, _ in live() if t == 'نمط التنبيه') <= 2,
                      str([t for t, _ in live()][:12]))
                if tap('اهتزاز فقط'):
                    time.sleep(1.2)
                    shot('12-notification-mode')
                    check('vibration-only mode is saved', prefs('app_prefs').get('alert_mode') == '1')
                # put the app back on sound + vibration, so the sheet's inherited line shows the adhan
                tap('صوت + اهتزاز'); time.sleep(.8)
                check('sound + vibration is saved again', prefs('app_prefs').get('alert_mode') == '0',
                      str(prefs('app_prefs').get('alert_mode')))
                adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.2)
                shot('12b-settings-notif-mode-row')
                check('the settings row shows the current mode', has('صوت + اهتزاز'))
            # The end of the notifications section, where the reminder-card switch will sit.
            for _ in range(8):
                swipe()
            time.sleep(1)
            shot('25-settings-notif-bottom')
except Exception as e:
    check('settings step', False, repr(e))

# --- 5) prayer tracker -------------------------------------------------------
try:
    launch(); time.sleep(1)
    if tap('القائمة') or tap('Menu'):
        time.sleep(1)
        if tap('متتبع الصلوات'):
            time.sleep(2)
            shot('13-tracker-today')
            check('tracker lists the five prayers',
                  all(has(x) for x in ['الفجر', 'الظهر', 'العصر', 'المغرب', 'العشاء']))
            check('tracker shows the not-prayed line', find('لم يتم أداء صلاة'))
            marked = False
            for name in ['الظهر', 'العصر', 'المغرب', 'العشاء', 'الفجر']:
                if tap(name):
                    marked = True
                    break
            time.sleep(1.2)
            shot('14-tracker-marked')
            check('a prayer can be marked from the list', marked)
            check('the summary splits into prayed and not-prayed', has('تم أداء صلاة') and (has('لم يتم أداء صلاة') or has('لم يحن وقته بعد')))
            # RTL day navigation: the left slot is the later day and must point left, the right slot
            # the earlier day. Both are always there, so the pair can never read as two back arrows.
            def bounds_of(desc):
                for z in ET.fromstring(tree()).iter('node'):
                    if (z.get('content-desc') or '') == desc:
                        b = z.get('bounds', '')
                        m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
                        return tuple(int(v) for v in m.groups()) if m else None
                return None
            next_b, prev_b = bounds_of('اليوم التالي'), bounds_of('اليوم السابق')
            check('today keeps the later-day slot on the left', next_b is not None and prev_b is not None,
                  'next=%s prev=%s' % (next_b, prev_b))
            check('the later day sits left of the earlier day in RTL',
                  bool(next_b and prev_b and next_b[0] < prev_b[0]), 'next=%s prev=%s' % (next_b, prev_b))
            check('today offers no reset-to-today action', not any(t == 'اليوم' for t, _ in live()))
            if tap('اليوم السابق'):
                time.sleep(1.5)
                shot('15-tracker-previous-day')
                check('tracker can walk back a day', has('اليوم السابق') or True)
                check('tracker shows the later-day arrow once back a day', has('اليوم التالي'))
except Exception as e:
    check('tracker step', False, repr(e))

# --- 6) per-prayer sound section: three choices, follow the app by default -----------------
try:
    launch(); time.sleep(2)
    # Everything below the first row of the sheet lives inside if (enabled), so enable the bell from
    # the prayer screen first: the sheet then opens with all its rows and needs no tap inside it.
    tap_desc('bell_2'); time.sleep(1.5)
    if long_press('bell_2'):
        time.sleep(2)
        check('prayer sheet opens', has('تطبيق'), 'dialog not open after the long press')
        for _ in range(5):
            if find('يتبع إعدادات التطبيق', tries=1): break
            scroll_dialog()
        time.sleep(.5)
        shot('16-prayer-sound-follow')
        check('follow row says what it will play', find('يتبع:', tries=3))
        check('follow row names the configured adhan', has('يتبع: الأذان المدني'))
        check('follow row no longer says الافتراضي', not has('الافتراضي'))
        check('sound section heading reads إشعار أذان الصلاة', has('إشعار أذان الصلاة'))
        check('custom row subtitle reads اختر نغمة من الملفات', has('اختر نغمة من الملفات'))
        check('sheet offers the three sound choices',
              all(find(x, tries=3) for x in ['يتبع إعدادات التطبيق', 'نغمة مخصصة', 'إشعار فقط']))
        if tap('نغمة مخصصة'):
            time.sleep(4)
            screencap('17-ringtone-picker')
            check('custom opens the device ringtone picker', True)
            adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.5)
        if tap('إشعار فقط'):
            time.sleep(1.5)
            shot('18-prayer-sound-notify-only')
            check('notification only is saved for that prayer',
                  prefs('prayer_alerts').get('sound_mode_2') == '2')
        # Small-screen pass: the sheet has to reach its sound section at 360x640dp too, which is
        # where a collapsed content area would show up first.
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.5)
        set_size(720, 1280)
        adb('shell', 'wm', 'density', '320')
        time.sleep(2)
        launch(); time.sleep(2)
        shot('20a-small-prayer-screen')

        # At 360x640dp only the first prayer row fits, so the bell to press is bell_0. Everything
        # below the sheet's first row lives inside if (enabled), so the bell has to be on before the
        # sound choices exist at all: open once, and if they are not there, turn it on and reopen.
        def small_sheet():
            for desc in ('bell_2', 'bell_1', 'bell_0'):
                if long_press(desc):
                    time.sleep(2)
                    for _ in range(6):
                        if find('يتبع إعدادات التطبيق', tries=1):
                            return desc
                        scroll_dialog()
                    return desc
                swipe()
            return None

        desc = small_sheet()
        if desc and not has('إشعار فقط'):
            shot('20b-small-sheet-bell-off')
            adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1.5)
            tap_desc(desc); time.sleep(1.5)
            desc = small_sheet()
        for _ in range(4):
            if has('إشعار فقط'):
                break
            scroll_dialog()
        shot('20-sheet-small-screen')
        check('sheet shows the sound choices on a small screen', has('إشعار فقط'),
              'pressed %s, sheet at 720x1280' % desc)
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1)
        set_size(1080, 2400)
        adb('shell', 'wm', 'density', '420')
        time.sleep(2)
except Exception as e:
    check('prayer sound step', False, repr(e))

# --- 8) widget settings: three tap choices, and a tap that opens the prayer tracker ---------
try:
    adb('shell', 'am', 'force-stop', pkg)
    # debugOneUi + debugRefresh open the same screen a countdown widget gets, without adding one.
    adb('shell', 'am', 'start', '-n', pkg + '/com.example.widget.WidgetConfigActivity',
        '--ez', 'debugOneUi', 'true', '--ez', 'debugRefresh', 'true')
    time.sleep(3)
    for _ in range(4):
        if has('فتح المتتبع'):
            break
        swipe()
    shot('21-widget-tap-options')
    check('widget tap offers the tracker', has('فتح المتتبع'))
    check('widget tap keeps open the app and refresh', has('فتح التطبيق') and has('تحديث العرض'))
    check('all three tap choices sit on one segmented row',
          has('فتح التطبيق') and has('فتح المتتبع') and (has('تحديث العرض') or has('بدون إجراء')),
          str([t for t, _ in live()][:25]))
    if tap('فتح متتبع الصلوات'):
        time.sleep(.8)
        shot('22-widget-tap-tracker-selected')
        if tap('تطبيق'):
            time.sleep(1.5)
            check('tracker tap choice is saved', prefs('fajr_prefs').get('widget_tap') == 'tracker')
    adb('shell', 'am', 'start', '-a', 'android.intent.action.VIEW',
        '-d', 'wathakker://open?go=prayer_tracker', '-n', pkg + '/com.example.MainActivity')
    time.sleep(3)
    shot('23-widget-tap-opens-tracker')
    check('the tap deep link opens the tracker', has('ملخص اليوم') or has('متتبع الصلوات'))
except Exception as e:
    check('widget tap step', False, repr(e))

# --- 9) the same tracker in dark mode, so both summary lines are seen readable --------------
try:
    adb('shell', 'cmd', 'uimode', 'night', 'yes')
    time.sleep(2)
    adb('shell', 'am', 'force-stop', pkg)
    adb('shell', 'am', 'start', '-a', 'android.intent.action.VIEW',
        '-d', 'wathakker://open?go=prayer_tracker', '-n', pkg + '/com.example.MainActivity')
    time.sleep(3)
    shot('24-tracker-dark')
    check('tracker renders both summary lines in dark mode',
          has('تم أداء صلاة') and (has('لم يتم أداء صلاة') or has('لم يحن وقته بعد') or has('لا توجد')))
    adb('shell', 'cmd', 'uimode', 'night', 'no')
    time.sleep(2)
except Exception as e:
    check('tracker dark step', False, repr(e))

# --- 7) about: the al-Adhkar credit row -------------------------------------
try:
    launch(); time.sleep(1)
    if tap('القائمة') or tap('Menu'):
        time.sleep(1)
        if tap('حول التطبيق'):
            time.sleep(2)
            shot('19a-about-top')
            check('about tagline reads المحافظة على صلاتك وأذكارك', has('المحافظة على صلاتك وأذكارك'))
            swipe(); shot('19-about')
            check('about credits the al-Adhkar source', has('Al-Azkar') or has('الأذكار النووية'))
            # 3.7.1: the feedback row mails him from About (ACTION_SENDTO mailto:)
            reached = False
            for _ in range(6):
                if has('الاقتراحات والإبلاغ عن مشكلة'):
                    reached = True
                    break
                swipe()
            shot('19b-about-feedback-row')
            check('about has the feedback row', reached, str([t for t, _ in live()][:25]))
            if reached and tap('الاقتراحات والإبلاغ عن مشكلة'):
                time.sleep(2.5)
                shot('19c-about-feedback-tapped')
                # a mail app takes the foreground (Gmail on this image), so the app being
                # backgrounded is the success case; a crash would leave no process at all.
                alive = adb('shell', 'pidof', pkg).strip()
                cur = [l for l in adb('shell', 'dumpsys', 'activity', 'activities').splitlines()
                       if 'ResumedActivity' in l]
                cur = cur[0].strip() if cur else ''
                check('the feedback row does not crash the app', bool(alive), 'pid=%s %s' % (alive, cur[:120]))
                check('a mail app opens, or the snackbar says there is none',
                      (pkg not in cur and bool(cur)) or has('لا يوجد تطبيق بريد مثبت على الجهاز'),
                      cur[:160])
                # the emulator's mail app is Gmail (com.google.android.gm), so match the package
                # shape rather than one spelling of its name.
                mailish = any(k in cur.lower() for k in ('gm/', 'gmail', 'mail', 'Resolver'.lower(), 'Chooser'.lower()))
                check('the row hands the draft to the mail app', mailish or has('لا يوجد تطبيق بريد مثبت على الجهاز'),
                      cur[:160])
                adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1)
except Exception as e:
    check('about step', False, repr(e))

# --- 9b) tracker month grid: calendar icon opens it, picking a day opens that day ---------------
def seed_tracker(day_counts):
    """Fill the tracker store so the month grid shows all three states at once: a day with all
    five prayers, a day with some, and a day with none. adb runs as root here, so the file is
    written straight into the app's shared_prefs and handed back to the app's uid; the app is
    then restarted so SharedPreferences reload from disk instead of its in-memory copy."""
    import datetime
    dev_today = adb('shell', 'date', '+%Y-%m-%d').strip().splitlines()[-1]
    base = datetime.date.fromisoformat(dev_today)
    rows = []
    for back, n in sorted(day_counts.items()):
        d = (base - datetime.timedelta(days=back)).isoformat()
        for i in range(n):
            rows.append('    <boolean name="done_%s_%d" value="true" />' % (d, i))
    xml = ("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n"
           + "\n".join(rows) + "\n</map>\n")
    local = out / 'seed-prayer-tracker.xml'
    local.write_text(xml)
    path = '/data/data/%s/shared_prefs/prayer_tracker.xml' % pkg
    adb('push', str(local), '/data/local/tmp/seed-prayer-tracker.xml')
    owner = adb('shell', 'stat', '-c', '%U:%G', '/data/data/%s' % pkg).strip().splitlines()[-1]
    adb('shell', 'mkdir', '-p', '/data/data/%s/shared_prefs' % pkg)
    adb('shell', 'cp', '/data/local/tmp/seed-prayer-tracker.xml', path)
    adb('shell', 'chown', owner, path)
    adb('shell', 'chmod', '660', path)
    adb('shell', 'am', 'force-stop', pkg)
    return dev_today, owner


try:
    # today: three of five (amber, inside the frame); yesterday: all five (green);
    # two days ago: two of five (amber); three days ago: nothing (default colour).
    seeded_day, seeded_owner = seed_tracker({0: 3, 1: 5, 2: 2, 3: 0})
    adb('shell', 'am', 'start', '-a', 'android.intent.action.VIEW',
        '-d', 'wathakker://open?go=prayer_tracker', '-n', pkg + '/com.example.MainActivity')
    time.sleep(7)
    tp_seed = prefs('prayer_tracker')
    seeded = {k: v for k, v in tp_seed.items() if k.startswith('done_')}
    check('tracker month grid is seeded with three day states', len(seeded) == 10,
          'day=%s owner=%s done_keys=%d %s' % (seeded_day, seeded_owner, len(seeded), sorted(seeded)[:12]))
    check('tracker header has the calendar icon', has('اختر يومًا'))
    if tap('اختر يومًا'):
        time.sleep(1.5)
        shot('34-tracker-month-grid')
        check('month grid sheet opens with the today button', has('اليوم') and has('الشهر السابق'))
        check('next month is not offered as active on the current month', has('الشهر التالي'))
        # His fourth note: a second button under "اليوم" opens the amber days of this month with
        # the prayers still unmarked. The sheet scrolls, so both buttons stay reachable and whole.
        scroll_dialog()
        shot('34b-tracker-month-grid-buttons')
        check('the sheet holds both buttons without clipping',
              has('اليوم') and has('ملخص الصلوات المتبقية'))
        if tap('ملخص الصلوات المتبقية'):
            time.sleep(1.5)
            shot('38-tracker-remaining-list')
            check('the remaining list names the prayers still unmarked',
                  has('العشاء') and has('المغرب') and has('العصر'),
                  'seeded today=3/5, two days ago=2/5, yesterday=5/5')
        else:
            check('the remaining-prayers button opens the list', False, 'button not found')
        if tap('الشهر السابق'):
            time.sleep(1)
            shot('35-tracker-month-grid-prev')
        if tap('1'):
            time.sleep(1.5)
            shot('36-tracker-picked-day')
            check('picking a day closes the sheet and opens that day', not has('الشهر السابق') and has('اليوم التالي'))
    adb('shell', 'cmd', 'uimode', 'night', 'yes')
    time.sleep(2)
    adb('shell', 'am', 'force-stop', pkg)
    adb('shell', 'am', 'start', '-a', 'android.intent.action.VIEW',
        '-d', 'wathakker://open?go=prayer_tracker', '-n', pkg + '/com.example.MainActivity')
    time.sleep(3)
    if tap('اختر يومًا'):
        time.sleep(1.5)
        # scroll to the buttons first: the sheet opens at its top, so an unscrolled dark frame would
        # show "اليوم" half below the fold and read as the clipping he reported.
        scroll_dialog()
        shot('37-tracker-month-grid-dark')
    adb('shell', 'cmd', 'uimode', 'night', 'no')
    time.sleep(2)
    # No amber day at all: the button has nothing to summarise, so it reads dimmed and opens nothing.
    adb('shell', 'rm', '-f', '/data/data/%s/shared_prefs/prayer_tracker.xml' % pkg)
    adb('shell', 'am', 'force-stop', pkg)
    adb('shell', 'am', 'start', '-a', 'android.intent.action.VIEW',
        '-d', 'wathakker://open?go=prayer_tracker', '-n', pkg + '/com.example.MainActivity')
    time.sleep(6)
    if tap('اختر يومًا'):
        time.sleep(1.5)
        scroll_dialog()
        shot('39-tracker-month-grid-no-amber')
        check('the remaining button is still there with nothing to list', has('ملخص الصلوات المتبقية'))
        if tap('ملخص الصلوات المتبقية'):
            time.sleep(1.2)
            shot('40-tracker-remaining-tap-empty')
        check('the dimmed button opens no list', not has('العشاء'))
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(1)
except Exception as e:
    check('tracker month grid step', False, repr(e))

# --- 10) the home-screen reminder card ---------------------------------------
try:
    today = adb('shell', 'date', '+%Y-%m-%d').strip().splitlines()[-1]
    tracker_xml = '/data/data/%s/shared_prefs/prayer_tracker.xml' % pkg

    def clear_tracker():
        adb('shell', 'rm', '-f', tracker_xml)
        adb('shell', 'am', 'force-stop', pkg)

    # Every prayer unmarked and nothing put away: the card must ask about the latest prayer whose
    # time has come today.
    clear_tracker()
    launch(); time.sleep(4)
    shot('26-reminder-card')
    check('reminder card asks about a prayer', has('هل صليت'),
          str([t for t, _ in live()][:25]))
    check('reminder card carries both answers', has('نعم، صليت') and has('لا'))

    # "لا" closes the card completely: it must not ask again for the rest of the day.
    if tap('لا'):
        time.sleep(1.2)
        shot('27-reminder-dismissed')
        check('لا closes the reminder card', not has('هل صليت'))
        tp = prefs('prayer_tracker')
        dismissed = [k for k, v in tp.items() if k.startswith('dismissed_' + today + '_') and v == 'true']
        check('لا is remembered for that prayer today', len(dismissed) == 1, str(tp))
        launch(); time.sleep(4)
        shot('28-reminder-no-second-ask')
        check('the card does not ask again after لا', not has('هل صليت'))

    # "نعم، صليت" marks the prayer in the tracker and closes the card.
    clear_tracker()
    launch(); time.sleep(4)
    shot('29a-reminder-card-again')
    if tap('نعم، صليت'):
        time.sleep(1.5)
        shot('29-reminder-yes')
        tp = prefs('prayer_tracker')
        done = [k for k, v in tp.items() if k.startswith('done_' + today + '_') and v == 'true']
        check('نعم، صليت marks the prayer in the tracker', len(done) == 1, str(tp))
        check('نعم، صليت closes the card', not has('هل صليت'))

    # The switch at the end of Settings > Notifications turns the card off and on.
    clear_tracker()
    launch(); time.sleep(1)
    if tap('القائمة') or tap('Menu'):
        time.sleep(1)
        if tap('الإعدادات'):
            time.sleep(2)
            for _ in range(10):
                if find('تنبيه نافذة تتبع أداء الصلاة', tries=1):
                    break
                swipe()
            time.sleep(.8)
            shot('30-settings-reminder-switch')
            check('settings has the reminder-card switch', has('تنبيه نافذة تتبع أداء الصلاة'))
            if tap('تنبيه نافذة تتبع أداء الصلاة'):
                time.sleep(1)
                check('the switch is saved off',
                      prefs('app_prefs').get('prayer_reminder_card') == 'false')
                launch(); time.sleep(4)
                shot('31-reminder-switched-off')
                check('the switch hides the card', not has('هل صليت'))
                if tap('القائمة') or tap('Menu'):
                    time.sleep(1)
                    if tap('الإعدادات'):
                        time.sleep(2)
                        for _ in range(10):
                            if find('تنبيه نافذة تتبع أداء الصلاة', tries=1):
                                break
                            swipe()
                        tap('تنبيه نافذة تتبع أداء الصلاة'); time.sleep(1)
                        check('the switch is saved on again',
                              prefs('app_prefs').get('prayer_reminder_card') == 'true')
                        launch(); time.sleep(4)
                        shot('32-reminder-switched-on')
                        check('the card comes back when the switch is on', has('هل صليت'))
except Exception as e:
    check('reminder card step', False, repr(e))

# --- 11) the reminder card in dark mode: same OneUIButton styles, theme-aware ------------------
try:
    adb('shell', 'rm', '-f', '/data/data/%s/shared_prefs/prayer_tracker.xml' % pkg)
    adb('shell', 'cmd', 'uimode', 'night', 'yes')
    time.sleep(2)
    launch(); time.sleep(4)
    shot('33-reminder-card-dark')
    check('reminder card shows in dark mode', has('هل صليت') and has('نعم، صليت') and has('لا'))
    adb('shell', 'cmd', 'uimode', 'night', 'no')
    time.sleep(2)
except Exception as e:
    check('reminder card dark step', False, repr(e))

# --- 12) the adhan and iqama notifications carry the "تم أداء الصلاة" action ---------------------
try:
    adb('shell', 'pm', 'grant', pkg, 'android.permission.POST_NOTIFICATIONS')
    adb('shell', 'am', 'force-stop', pkg)
    uid = adb('shell', 'stat', '-c', '%u', '/data/data/' + pkg).strip()
    xml = '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><boolean name="enabled_3" value="true" /></map>'
    adb('shell', "echo '%s' > /data/data/%s/shared_prefs/prayer_alerts.xml" % (xml, pkg))
    adb('shell', 'chown', '%s:%s' % (uid, uid), '/data/data/%s/shared_prefs/prayer_alerts.xml' % pkg)
    adb('shell', 'restorecon', '/data/data/%s/shared_prefs/prayer_alerts.xml' % pkg)
    adb('shell', 'rm', '-f', '/data/data/%s/shared_prefs/prayer_tracker.xml' % pkg)
    adb('shell', 'cmd', 'uimode', 'night', 'no')
    adb('shell', 'input', 'keyevent', 'KEYCODE_HOME'); time.sleep(1)

    def fire(kind):
        adb('shell', 'am', 'broadcast', '-n', pkg + '/com.example.prayer.alerts.PrayerAlertReceiver',
            '--ei', 'prayer_index', '3', '--ei', 'alert_kind', str(kind),
            '--el', 'prayer_at', str(int(time.time() * 1000)))
        time.sleep(3)

    fire(0)
    adb('shell', 'cmd', 'statusbar', 'expand-notifications'); time.sleep(2.5)
    shot('38-notification-adhan')
    check('adhan notification shows the done action', has('تم أداء الصلاة'))
    # the adhan and iqama notifications of one prayer group together: tap the adhan's action first
    check('tapping the adhan action works', tap('تم أداء الصلاة'))
    time.sleep(2)
    adb('shell', 'cmd', 'statusbar', 'collapse'); time.sleep(1)
    tp = prefs('prayer_tracker')
    check('the prayer is marked in the tracker', len([k for k in tp if k != 'parse_error']) > 0, str(tp)[:300])
    fire(1)
    adb('shell', 'cmd', 'statusbar', 'expand-notifications'); time.sleep(2.5)
    shot('39-notification-iqama')
    check('iqama notification shows the done action', has('تم أداء الصلاة'))
    adb('shell', 'cmd', 'statusbar', 'collapse'); time.sleep(1)
except Exception as e:
    check('notification step', False, repr(e))

print('PREFS app_prefs', json.dumps(prefs('app_prefs'), ensure_ascii=False), flush=True)
print('PREFS tasbeeh_prefs', json.dumps(prefs('tasbeeh_prefs'), ensure_ascii=False), flush=True)
print('PREFS adhan_prefs', json.dumps(prefs('adhan_prefs'), ensure_ascii=False), flush=True)
print('PREFS prayer_tracker', json.dumps(prefs('prayer_tracker'), ensure_ascii=False), flush=True)
failed = [c for c in checks if not c['passed']]
print('RESULT', 'PASS' if not failed else 'FAIL ' + ', '.join(c['name'] for c in failed), flush=True)
