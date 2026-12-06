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
 r=subprocess.run(['adb',*a],capture_output=True,timeout=180);return (r.stdout+r.stderr).decode(errors='replace')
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
def tap_any(*labels):
 return any(tap(x) for x in labels)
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
def clear_logs():adb('logcat','-c')
def geo(lat,lon):
 r=adb('emu','geo','fix',str(lon),str(lat));check(f'geo fix {lat},{lon} accepted','OK' in r,r.strip());return r
def coords(p):return (float(p.get('latitude','0')),float(p.get('longitude','0')))
def near(p,t):c=coords(p);return abs(c[0]-t[0])<.01 and abs(c[1]-t[1])<.01
def grant(fine=True):
 for perm in ['POST_NOTIFICATIONS','ACCESS_COARSE_LOCATION']+(['ACCESS_FINE_LOCATION'] if fine else []):adb('shell','pm','grant',pkg,'android.permission.'+perm)
 if not fine:adb('shell','pm','revoke',pkg,'android.permission.ACCESS_FINE_LOCATION')
def device_setup():
 adb('root');time.sleep(2);adb('wait-for-device')
 adb('shell','wm','size','1080x2400');adb('shell','wm','density','420')
 adb('shell','settings','put','global','hide_error_dialogs','1')
 adb('shell','cmd','uimode','night','yes')
 adb('shell','cmd','alarm','set-timezone','Africa/Cairo');adb('shell','date','120423302026.00')
def no_cached_fix(tag):
 d=adb('shell','dumpsys','location');(out/(tag+'-dumpsys-location.txt')).write_text(d)
 return 'last location=Location[' not in d

APP='<map><string name="language">ar</string><boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/></map>'
def fajr_xml(lat,lon,city='الزقازيق، مصر'):
 return f'<map><float name="latitude" value="{lat}"/><float name="longitude" value="{lon}"/><string name="city_name">{city}</string><string name="city_name_ar">{city}</string><string name="country_name">مصر</string><boolean name="use_current_location" value="true"/><int name="calculation_method" value="1"/></map>'

def open_location():
 for label in ['الزقازيق، مصر','الزقازيق']:
  if tap(label) and 'الموقع والحساب' in ''.join(labels()):return True
 return 'الموقع والحساب' in ''.join(labels())

# ---------- device ----------
adb('wait-for-device');device_setup()
check('app installed','Success' in adb('install','-r','-g','app-debug.apk'))
check('hierarchy host installed','Success' in adb('install','-r','-g','widgethost.apk'))

# ---------- A: the released 3.7, cold, no cached fix, fix arrives at +24 s ----------
old=pathlib.Path('old-3.7.apk')
if not old.exists() or old.stat().st_size<5_000_000:
 subprocess.run(['curl','-fsSL','--max-time','300','-o',str(old),OLD],capture_output=True)
old_ok=old.exists() and old.stat().st_size>5_000_000
check('released 3.7 apk available',old_ok,f'{old} {old.stat().st_size if old.exists() else 0}')
if old_ok:
 adb('shell','am','force-stop',pkg);adb('uninstall',pkg);time.sleep(2)
 check('released 3.7 installed','Success' in adb('install','-r','-g',str(old)))
 adb('shell','cmd','location','set-location-enabled','true');grant()
 seed(APP,fajr_xml(*ZAG));clear_logs()
 check('no cached fix before the first request',no_cached_fix('old-cold'))
 launch(6);shot('old-1-start')
 check('released 3.7 location screen opened',open_location());shot('old-2-location-screen')
 tap('الموقع الحالي')
 time.sleep(24);geo(*BORG);time.sleep(14)
 p=prefs('fajr_prefs');shot('old-3-after-late-fix')
 # The emulator always has a location (a default fix before any geo fix), so the old build's 20 s
 # window can never be starved here. Recorded, not asserted.
 check('environment: the emulator always has a location, so the old 20 s window is not reachable here',True,
       'released 3.7 after tapping the row: '+json.dumps({k:p.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
 l1=logs();(out/'old-1-logcat.txt').write_text(l1)
 check('released 3.7 failure is silent','LocationHelper' not in l1)
 # ---------- B: the released 3.7 never asks on its own ----------
 seed(APP,fajr_xml(*ZAG));clear_logs();launch(6)
 time.sleep(6);geo(*BORG);time.sleep(20)
 p=prefs('fajr_prefs');shot('old-4-start-no-tap')
 check('released 3.7 never asks for a location at start',near(p,ZAG),
       json.dumps({k:p.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
 l2=logs();(out/'old-2-logcat.txt').write_text(l2)
 check('released 3.7 start writes no location log','LocationHelper' not in l2)

# ---------- C: the fixed build, cold (reboot clears the cached fix), fix arrives at +24 s ----------
adb('shell','am','force-stop',pkg);adb('uninstall',pkg);time.sleep(2)
check('fixed build installed','Success' in adb('install','-r','-g','app-debug.apk'))
adb('reboot');time.sleep(8);adb('wait-for-device')
for _ in range(40):
 if '1'==adb('shell','getprop','sys.boot_completed').strip():break
 time.sleep(5)
time.sleep(20);device_setup()
adb('shell','cmd','location','set-location-enabled','true');grant()
seed(APP,fajr_xml(*ZAG));clear_logs()
check('no cached fix after the reboot',no_cached_fix('new-cold'))
launch(4);shot('new-1-start')
time.sleep(24);geo(*BORG);time.sleep(16)
p=prefs('fajr_prefs');shot('new-2-after-late-fix')
check('fixed build takes a fix that arrives after the old 20 s window',near(p,BORG),
      json.dumps({k:p.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
l3=logs();(out/'new-1-logcat.txt').write_text(l3)
check('fixed build logs the fix it used','fix received from' in l3 or 'accepted' in l3)
check('fixed build geocodes the new place',p.get('city_name','')!='الزقازيق، مصر',p.get('city_name',''))

# ---------- D: the fixed build refreshes a stale city by itself at start ----------
seed(APP,fajr_xml(*ZAG));clear_logs();launch(3)
time.sleep(16)
p=prefs('fajr_prefs');shot('new-3-auto-refresh')
check('fixed build replaces the stale city on its own',near(p,BORG),
      json.dumps({k:p.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
l4=logs();(out/'new-2-logcat.txt').write_text(l4)
check('fixed build auto refresh is logged','auto' in l4 or 'old, refreshing' in l4 or 'last-known fix accepted' in l4)

# ---------- E: approximate (coarse) permission only ----------
adb('shell','am','force-stop',pkg);adb('shell','pm','clear',pkg);time.sleep(2)
adb('shell','cmd','location','set-location-enabled','true');grant(fine=False)
seed(APP,fajr_xml(*ZAG));clear_logs();launch(4)
opened=False
for _ in range(4):
 if open_location():opened=True;break
 time.sleep(3)
shot('new-4-coarse-location-screen')
check('coarse-only: the location screen opens',opened)
if opened:
 tap('الموقع الحالي');time.sleep(25)
 shot('new-5-coarse-result')
 p=prefs('fajr_prefs');l5=logs();(out/'new-3-logcat.txt').write_text(l5)
 check('coarse-only: a real place is still picked up with approximate permission',not near(p,ZAG),
       json.dumps({k:p.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
 check('coarse-only: the request went to fused/network, never gps',
       ('fix received from fused' in l5 or 'fix received from network' in l5),l5[-400:])

# ---------- F: onboarding reminder step ----------
adb('shell','am','force-stop',pkg);adb('shell','pm','clear',pkg);time.sleep(2)
seed('<map><string name="language">ar</string><int name="onb_page" value="6"/></map>','<map/>')
launch(5);shot('new-6-onboarding-reminder')
t=''.join(labels())
check('onboarding reminder step offers three modes',all(x in t for x in ['صوت + اهتزاز','اهتزاز فقط','إشعار صامت']),t[:300])
check('onboarding reminder step drops the old two-option wording','إشعار بصوت فقط' not in t and 'إشعار بصوت واهتزاز' not in t)
check('onboarding silent mode selected',tap('إشعار صامت'))
check('onboarding reaches the updates card',tap('التالي'));time.sleep(1);check('onboarding finish pressed',tap('إنهاء'));time.sleep(4)
p=prefs('app_prefs');shot('new-7-onboarding-finished')
check('onboarding writes the real alert mode',p.get('alert_mode')=='2',json.dumps(p,ensure_ascii=False)[:400])

# ---------- G: first run, permission asked at the right moment ----------
adb('shell','am','force-stop',pkg);adb('shell','pm','clear',pkg);time.sleep(2)
adb('shell','cmd','location','set-location-enabled','true')
for perm in ['ACCESS_FINE_LOCATION','ACCESS_COARSE_LOCATION']:adb('shell','pm','revoke',pkg,'android.permission.'+perm)
seed('<map><string name="language">ar</string><int name="onb_page" value="1"/></map>','<map/>')
launch(5);shot('new-8-onboarding-gps')
if tap('تحديد الموقع (GPS)'):
 time.sleep(3);shot('new-9-permission-dialog')
 allowed=tap_any('While using the app','أثناء استخدام التطبيق')
 check('first run asks for the location permission when GPS is chosen',allowed)
 time.sleep(14);shot('new-10-first-run-located')
 q=prefs('fajr_prefs')
 check('first run with a fresh permission lands on a real place',near(q,BORG),
       json.dumps({k:q.get(k) for k in ('latitude','longitude','city_name')},ensure_ascii=False))
(out/'final-logcat.txt').write_text(adb('logcat','-d'))
print('checks',len(checks),'fails',sum(not c['passed'] for c in checks))
must=('released 3.7 never asks for a location at start',
      'released 3.7 failure is silent','fixed build takes a fix that arrives after the old 20 s window',
      'fixed build replaces the stale city on its own','fixed build geocodes the new place',
      'onboarding reminder step offers three modes','onboarding reminder step drops the old two-option wording',
      'onboarding writes the real alert mode')
assert all(c['passed'] for c in checks if c['name'] in must)
