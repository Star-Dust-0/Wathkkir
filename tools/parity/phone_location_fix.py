"""Location fix + onboarding reminder-mode audit, in an isolated emulator only.
No release, no real device, no host account changes. Evidence, including failed setup,
is saved per checkpoint under evidence/.
"""
import subprocess,time,pathlib,json,re,xml.etree.ElementTree as ET

out=pathlib.Path('evidence');out.mkdir(exist_ok=True)
checks=[]
pkg='com.wathakker.app'
OLD='https://github.com/Star-Dust-0/Wathkkir/releases/download/release-04.12.2026/Wathkkir-phone-3.7.apk'
ZAG=(30.5877,31.5020)   # lat, lon: Zagazig, the coordinates the user is stuck on
BORG=(30.8619,29.5845)  # lat, lon: Borg El Arab, the fake fix we inject

def adb(*a):
 r=subprocess.run(['adb',*a],capture_output=True,timeout=120);return (r.stdout+r.stderr).decode(errors='replace')
def check(n,ok,detail=''):
 checks.append(dict(name=n,passed=bool(ok),detail=detail));(out/'checks.json').write_text(json.dumps(checks,ensure_ascii=False,indent=2));print(n,ok,detail,flush=True);return bool(ok)
def tree():
 s=adb('shell','am','instrument','-w','com.example.widgethost/.HierarchyDump');return next((x.split('=',1)[1] for x in s.splitlines() if x.startswith('INSTRUMENTATION_RESULT: hierarchy=')),'<hierarchy/>')
def shot(n):
 (out/(n+'.xml')).write_text(tree());(out/(n+'.png')).write_bytes(subprocess.check_output(['adb','exec-out','screencap','-p'],timeout=40));print('shot',n,flush=True)
def rect(n):return list(map(int,re.findall(r'\d+',n.get('bounds',''))))
def touch(n):
 b=rect(n)
 if len(b)!=4 or b[0]>=b[2] or b[1]>=b[3]:return False
 adb('shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(.8);return True
def tap(label):
 try:root=ET.fromstring(tree())
 except Exception:return False
 parents={c:p for p in root.iter() for c in p}
 for n in root.iter('node'):
  if label not in [n.get('text'),n.get('content-desc')]:continue
  t=n
  while t.get('clickable')!='true' and t in parents:t=parents[t]
  if t.get('clickable')=='true' and t.get('enabled')=='true' and touch(n):return True
 return False
def labels():
 try:return [z.get('text','') or z.get('content-desc','') for z in ET.fromstring(tree()).iter('node')]
 except Exception:return []
def prefs(name):
 x=adb('shell','cat',f'/data/data/{pkg}/shared_prefs/{name}.xml')
 try:return {n.get('name'):n.get('value',n.text) for n in ET.fromstring(x).iter() if n.get('name')}
 except Exception:return {}
def seed(app,fajr):
 folder=f'/data/data/{pkg}/shared_prefs';adb('shell','mkdir','-p',folder)
 for file,value in (('app_prefs',app),('fajr_prefs',fajr)):
  adb('shell',f"echo '{value}' > {folder}/{file}.xml; chown $(stat -c %u:%g /data/data/{pkg}) {folder}/{file}.xml; chmod 660 {folder}/{file}.xml; restorecon -R {folder}")
def launch(wait=5):
 adb('shell','am','force-stop',pkg);adb('shell','am','start','-W','-n',pkg+'/com.example.MainActivity');time.sleep(wait)
def logs():
 return adb('logcat','-d','-s','LocationHelper:*','FajrViewModel:*','NotifPrefs:*','AndroidRuntime:E')
def geo(lat,lon):
 r=adb('emu','geo','fix',str(lon),str(lat));check(f'geo fix {lat},{lon} accepted','OK' in r,r.strip());return r
def coords(p):return (float(p.get('latitude','0')),float(p.get('longitude','0')))
def near(p,t):c=coords(p);return abs(c[0]-t[0])<.01 and abs(c[1]-t[1])<.01
def grant(fine=True):
 for perm in ['POST_NOTIFICATIONS','ACCESS_COARSE_LOCATION']+(['ACCESS_FINE_LOCATION'] if fine else []):adb('shell','pm','grant',pkg,'android.permission.'+perm)
 if not fine:adb('shell','pm','revoke',pkg,'android.permission.ACCESS_FINE_LOCATION')

APP='<map><string name="language">ar</string><boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/></map>'
def fajr_xml(lat,lon,city='الزقازيق، مصر',fix_ms=None):
 extra=f'<long name="last_location_fix_ms" value="{fix_ms}"/>' if fix_ms else ''
 return f'<map><float name="latitude" value="{lat}"/><float name="longitude" value="{lon}"/><string name="city_name">{city}</string><string name="city_name_ar">{city}</string><string name="country_name">مصر</string><boolean name="use_current_location" value="true"/><int name="calculation_method" value="1"/>{extra}</map>'

# ---------- device ----------
adb('wait-for-device');adb('root');time.sleep(3);adb('wait-for-device')
adb('shell','wm','size','1080x2400');adb('shell','wm','density','420')
adb('shell','settings','put','global','hide_error_dialogs','1')
adb('shell','cmd','uimode','night','yes')
adb('shell','cmd','alarm','set-timezone','Africa/Cairo');adb('shell','date','120422502026.00')
check('app installed','Success' in adb('install','-r','-g','app-debug.apk'))
check('hierarchy host installed','Success' in adb('install','-r','-g','widgethost.apk'))

# ---------- 1+2: the released 3.7 keeps the old city ----------
old=pathlib.Path('old-3.7.apk')
if not old.exists() or old.stat().st_size<5_000_000:
 subprocess.run(['curl','-fsSL','--max-time','300','-o',str(old),OLD],capture_output=True)
if check('released 3.7 apk available',old.exists() and old.stat().st_size>5_000_000,f'{old} {old.stat().st_size if old.exists() else 0}'):
 adb('shell','am','force-stop',pkg);adb('uninstall',pkg);time.sleep(2)
 check('released 3.7 installed','Success' in adb('install','-r','-g',str(old)))
 adb('shell','cmd','location','set-location-enabled','true');grant()
 seed(APP,fajr_xml(*ZAG));launch(6)
 shot('old-1-start')
 geo(*BORG);time.sleep(20)
 p=prefs('fajr_prefs');shot('old-2-after-fix-no-tap')
 check('released 3.7 never asks for a location at start',near(p,ZAG) and not near(p,BORG),
       json.dumps({k:p.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
 l1=logs();(out/'old-1-logcat.txt').write_text(l1)
 check('released 3.7 logs nothing about the failed fix','LocationHelper' not in l1)
 # tap the location row: the old single-shot gets 20 s, the fix arrives at 24 s
 if tap('الزقازيق، مصر'):
  time.sleep(1);shot('old-3-location-screen')
  check('released 3.7 current-location row tapped',tap('الموقع الحالي'))
  time.sleep(24);geo(*BORG);time.sleep(14)
  p=prefs('fajr_prefs');shot('old-4-after-late-fix')
  check('released 3.7 drops a fix that arrives after its 20 s window',near(p,ZAG),
        json.dumps({k:p.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
  l2=logs();(out/'old-2-logcat.txt').write_text(l2)
  check('released 3.7 failure is silent','LocationHelper' not in l2)

# ---------- 3: the fixed build refreshes by itself ----------
adb('shell','am','force-stop',pkg);adb('uninstall',pkg);time.sleep(2)
check('fixed build installed','Success' in adb('install','-r','-g','app-debug.apk'))
adb('shell','cmd','location','set-location-enabled','true');grant()
seed(APP,fajr_xml(*ZAG));launch(2)
time.sleep(18)
p=prefs('fajr_prefs');shot('new-1-auto-refresh')
check('fixed build replaces the stale city on its own',near(p,BORG),
      json.dumps({k:p.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
check('fixed build geocodes the new place',p.get('city_name','')!='الزقازيق، مصر',p.get('city_name',''))
l3=logs();(out/'new-1-logcat.txt').write_text(l3)
check('fixed build logs the fix it used','LocationHelper' in l3 and 'accepted' in l3)

# ---------- 4: approximate (coarse) permission only ----------
adb('shell','am','force-stop',pkg);adb('shell','pm','clear',pkg);time.sleep(2)
adb('shell','cmd','location','set-location-enabled','true');grant(fine=False)
seed(APP,fajr_xml(*ZAG));launch(3)
if tap('الزقازيق، مصر'):
 shot('new-2-coarse-location-screen')
 time.sleep(95)  # two 45 s attempts, then the error
 shot('new-3-coarse-error')
 l4=logs();(out/'new-2-logcat.txt').write_text(l4)
 check('coarse-only: the app says it could not get a fix','تعذّر تحديد موقعك' in ''.join(labels()),l4[-400:])
 check('coarse-only: a retry is offered','جرّب تاني' in ''.join(labels()))
 check('coarse-only: coordinates are kept, not invented',near(prefs('fajr_prefs'),ZAG))
 check('coarse-only: the request never claims the fine permission','location denied for gps' not in l4)

# ---------- 5: onboarding reminder step ----------
adb('shell','am','force-stop',pkg);adb('shell','pm','clear',pkg);time.sleep(2)
seed('<map><string name="language">ar</string><int name="onb_page" value="6"/></map>','<map/>')
launch(5);shot('new-4-onboarding-reminder')
t=''.join(labels())
check('onboarding reminder step offers three modes',
      all(x in t for x in ['صوت + اهتزاز','اهتزاز فقط','إشعار صامت']),t[:300])
check('onboarding reminder step drops the old two-option wording',
      'إشعار بصوت فقط' not in t and 'إشعار بصوت واهتزاز' not in t)
check('onboarding silent mode selected',tap('إشعار صامت'))
check('onboarding finish pressed',tap('إنهاء'));time.sleep(4)
p=prefs('app_prefs');shot('new-5-onboarding-finished')
check('onboarding writes the real alert mode',p.get('alert_mode')=='2',json.dumps(p,ensure_ascii=False)[:400])

# ---------- 6: first run, permission asked at the right moment ----------
adb('shell','am','force-stop',pkg);adb('shell','pm','clear',pkg);time.sleep(2)
adb('shell','cmd','location','set-location-enabled','true')
for perm in ['ACCESS_FINE_LOCATION','ACCESS_COARSE_LOCATION']:adb('shell','pm','revoke',pkg,'android.permission.'+perm)
seed('<map><string name="language">ar</string><int name="onb_page" value="1"/></map>','<map/>')
launch(5);shot('new-6-onboarding-gps')
if tap('تحديد الموقع (GPS)'):
 time.sleep(3);shot('new-7-permission-dialog')
 allowed=any(tap(x) for x in ['While using the app','أثناء استخدام التطبيق'])
 check('first run asks for the location permission when GPS is chosen',allowed)
 time.sleep(12);shot('new-8-first-run-located')
 q=prefs('fajr_prefs')
 check('first run with a fresh permission lands on a real place',q.get('latitude') is not None and near(q,BORG),
       json.dumps({k:q.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
(out/'final-logcat.txt').write_text(adb('logcat','-d'))
print('checks',len(checks),'fails',sum(not c['passed'] for c in checks))
assert all(c['passed'] for c in checks if c['name'].split(':')[0] in ('released 3.7 never asks for a location at start','released 3.7 drops a fix that arrives after its 20 s window','released 3.7 failure is silent','fixed build replaces the stale city on its own','fixed build geocodes the new place','onboarding reminder step offers three modes','onboarding reminder step drops the old two-option wording','onboarding writes the real alert mode'))
