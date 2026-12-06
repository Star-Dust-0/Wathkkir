"""Widget "on tap" picker audit, in an isolated emulator only.
No release, no real device, no host account changes. Evidence is saved per checkpoint.
"""
import subprocess,time,pathlib,json,re,xml.etree.ElementTree as ET

out=pathlib.Path('evidence');out.mkdir(exist_ok=True)
checks=[]
pkg='com.wathakker.app'
TAP=('فتح التطبيق','فتح المتتبع','تحديث العرض')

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
def prefs(name='fajr_prefs'):
 x=adb('shell','cat',f'/data/data/{pkg}/shared_prefs/{name}.xml')
 try:return {n.get('name'):n.get('value',n.text) for n in ET.fromstring(x).iter() if n.get('name')}
 except Exception:return {}
def seed(app,fajr):
 folder=f'/data/data/{pkg}/shared_prefs';adb('shell','mkdir','-p',folder)
 for file,value in (('app_prefs',app),('fajr_prefs',fajr)):
  adb('shell',f"echo '{value}' > {folder}/{file}.xml; chown $(stat -c %u:%g /data/data/{pkg}) {folder}/{file}.xml; chmod 660 {folder}/{file}.xml; restorecon -R {folder}")
def config():
 adb('shell','am','force-stop',pkg)
 adb('shell','am','start','-W','-n',pkg+'/com.example.widget.WidgetConfigActivity','--ei','appWidgetId','1','--ez','debugOneUi','true','--ez','debugRefresh','true')
 time.sleep(2)

adb('wait-for-device');adb('root');time.sleep(3);adb('wait-for-device')
adb('shell','wm','size','1080x2400');adb('shell','wm','density','420')
adb('shell','settings','put','global','hide_error_dialogs','1')
adb('shell','cmd','uimode','night','yes')
adb('shell','cmd','alarm','set-timezone','Africa/Cairo');adb('shell','date','120500002026.00')
check('app installed','Success' in adb('install','-r','-g','app-debug.apk'))
check('hierarchy host installed','Success' in adb('install','-r','-g','widgethost.apk'))
adb('shell','pm','clear',pkg);time.sleep(2)
seed('<map><string name="language">ar</string><boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/></map>',
     '<map><float name="latitude" value="30.5877"/><float name="longitude" value="31.5020"/><string name="city_name">الزقازيق، مصر</string><boolean name="use_current_location" value="false"/><int name="calculation_method" value="1"/></map>')

config();shot('tap-1-initial')
t=''.join([z.get('text','') for z in ET.fromstring(tree()).iter('node')])
check('the picker shows the three tap options',all(x in t for x in TAP),t[:300])
check('tracker option selected',tap(TAP[1]));shot('tap-2-tracker')
check('refresh option selected',tap(TAP[2]));shot('tap-3-refresh')
check('open option selected again',tap(TAP[0]));shot('tap-4-open')
check('tracker chosen for the save',tap(TAP[1]))
check('apply pressed',tap('تطبيق'));time.sleep(3)
p=prefs();shot('tap-5-applied')
check('the chosen tap action is saved per widget',p.get('widget_tap_1')=='tracker',json.dumps(p,ensure_ascii=False)[:300])
config();shot('tap-6-reopen')
p=prefs()
check('the saved tap action survives a reopen',p.get('widget_tap_1')=='tracker')
(out/'final-logcat.txt').write_text(adb('logcat','-d'))
print('checks',len(checks),'fails',sum(not c['passed'] for c in checks))
assert all(c['passed'] for c in checks)
