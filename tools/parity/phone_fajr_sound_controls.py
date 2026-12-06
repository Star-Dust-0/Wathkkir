"""Original/recovered stateful phone UI audit in an isolated emulator only.
No network disclosure, release, real-device data mutation, or host account changes.
Evidence, including failed setup, is saved per checkpoint. Counts are not parity.
"""
import subprocess,time,pathlib,json,re,sqlite3,xml.etree.ElementTree as ET
out=pathlib.Path('evidence');out.mkdir(exist_ok=True);checks=[];states={};databases={}
def adb(*a):
 r=subprocess.run(['adb',*a],capture_output=True,timeout=50);return (r.stdout+r.stderr).decode(errors='replace')
def check(n,ok,detail=''):
 checks.append(dict(name=slug+' '+n,passed=bool(ok),detail=detail));(out/'checks.json').write_text(json.dumps(checks,ensure_ascii=False,indent=2));print(slug,n,ok,detail,flush=True);return bool(ok)
def tree():
 s=adb('shell','am','instrument','-w','com.example.widgethost/.HierarchyDump');return next((x.split('=',1)[1] for x in s.splitlines() if x.startswith('INSTRUMENTATION_RESULT: hierarchy=')),'<hierarchy/>')
def shot(n):
 n=slug+'-'+n;x=tree();(out/(n+'.xml')).write_text(x);(out/(n+'.png')).write_bytes(subprocess.check_output(['adb','exec-out','screencap','-p'],timeout=25));states[n]=[(z.get('text',''),z.get('content-desc',''),z.get('checked',''),z.get('enabled','')) for z in ET.fromstring(x).iter('node') if z.get('text') or z.get('content-desc')];(out/'states.json').write_text(json.dumps(states,ensure_ascii=False,indent=2))
def rect(n):return list(map(int,re.findall(r'\d+',n.get('bounds',''))))
def touch(n):
 b=rect(n)
 if len(b)!=4 or b[0]>=b[2] or b[1]>=b[3] or b[1]<70 or b[3]>2340:return False
 adb('shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(.7);return True
def tap(label):
 root=ET.fromstring(tree());parents={c:p for p in root.iter() for c in p}
 for n in root.iter('node'):
  if label not in [n.get('text'),n.get('content-desc')]:continue
  t=n
  while t.get('clickable')!='true' and t in parents:t=parents[t]
  if t.get('clickable')=='true' and t.get('enabled')=='true' and touch(n):return True
 return False
def swipe(up=True):adb('shell','input','swipe','540','1760' if up else '680','540','680' if up else '1760','350');time.sleep(.6)
def choose(label):
 for _ in range(5):
  if tap(label):return True
  swipe()
 return False
def launch():
 adb('shell','am','force-stop','com.google.android.apps.nexuslauncher');tap('Close app');adb('shell','am','force-stop',pkg);adb('shell','am','start','-W','-n',pkg+'/com.example.MainActivity');time.sleep(3)
 if tap('Close app'):
  adb('shell','am','start','-W','-n',pkg+'/com.example.MainActivity');time.sleep(2)
def azkar():
 launch();return tap('Azkar' if lang=='en' else 'التذكيرات')
def route(label):
 # Wait out menu transitions and verify destination content, not the clicked label.
 for attempt in range(3):
  launch();time.sleep(1.5)
  if not tap('Menu' if lang=='en' else 'القائمة'):continue
  time.sleep(2)
  if not tap(label):continue
  time.sleep(2)
  texts=[n.get('text','') for n in ET.fromstring(tree()).iter('node')]
  expected=['Alarm tone','نغمة المنبه']
  if any(x in texts for x in expected):return True
  shot('route-destination-miss-'+str(attempt))
 return False
def field(index,value):
 nodes=[n for n in ET.fromstring(tree()).iter('node') if n.get('class')=='android.widget.EditText']
 if index>=len(nodes) or not touch(nodes[index]):return False
 adb('shell','input','keyevent','KEYCODE_MOVE_END');adb('shell','input','keyevent',*(['KEYCODE_DEL']*max(1,len(nodes[index].get('text','')))));adb('shell','input','text',value);time.sleep(.5);return True
def hide_keyboard():
 s=adb('shell','dumpsys','input_method')
 if 'mInputShown=true' in s or 'mIsInputViewShown=true' in s:adb('shell','input','keyevent','KEYCODE_BACK');time.sleep(.5)
def prefs():
 x=adb('shell','cat',f'/data/data/{pkg}/shared_prefs/app_prefs.xml')
 try:return {n.get('name'):n.get('value',n.text) for n in ET.fromstring(x).iter() if n.get('name')}
 except:return {'parse_error':x}
def db(n):
 # Closing app checkpoints WAL before pull, and makes restart persistence explicit.
 adb('shell','am','force-stop',pkg);folder=out/(slug+'-'+n+'-db');folder.mkdir(exist_ok=True);adb('pull',f'/data/data/{pkg}/databases/.',str(folder));p=folder/'wazakkir_database'
 if not p.exists():check(n+' database available',False);return {}
 try:
  c=sqlite3.connect(p);d={t:c.execute('SELECT * FROM '+t+' ORDER BY 1').fetchall() for t in ['dhikr_table','tag_table','dhikr_tag_cross_ref','dhikr_history']};c.close();databases[slug+'-'+n]=d;(out/'databases.json').write_text(json.dumps(databases,ensure_ascii=False,indent=2));return d
 except Exception as e:check(n+' database readable',False,str(e));return {}
adb('wait-for-device');adb('root');time.sleep(3);adb('wait-for-device');slug='setup'
for a in ['original.apk','comparison.apk','widgethost.apk']:check('install '+a,'Success' in adb('install','-r','-g',a))
adb('shell','wm','size','1080x2400');adb('shell','wm','density','420');adb('shell','settings','put','global','hide_error_dialogs','1')
adb('shell','settings','put','global','auto_time','0');adb('shell','settings','put','global','auto_time_zone','0')
for name,pkg in [('original','com.wathakker.app'),('comparison','com.wathakker.app.compare')]:
 for lang in ['en','ar']:
  slug=name+'-'+lang;adb('shell','pm','clear',pkg)
  for perm in ['POST_NOTIFICATIONS','ACCESS_COARSE_LOCATION','ACCESS_FINE_LOCATION']:adb('shell','pm','grant',pkg,'android.permission.'+perm)
  adb('shell','cmd','uimode','night','yes' if lang=='ar' else 'no');folder=f'/data/data/{pkg}/shared_prefs';adb('shell','mkdir','-p',folder)
  x=f'<map><string name="language">{lang}</string><string name="digits_style">latin</string><string name="app_font">app</string><float name="font_scale" value="1.0"/><boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/></map>'
  adb('shell',f"echo '{x}' > {folder}/app_prefs.xml; chown $(stat -c %u:%g /data/data/{pkg}) {folder}/app_prefs.xml; chmod 660 {folder}/app_prefs.xml; restorecon -R {folder}")
  launch();time.sleep(8)
  adb('shell','date','103112002026.00')
  label='Fajr alarm' if lang=='en' else 'منبه صلاة الفجر'
  assert check('Fajr settings verified destination',route(label)), 'Missing Fajr route'
  def fp(n):
   x=adb('shell','cat',folder+'/fajr_prefs.xml');(out/(slug+'-'+n+'-prefs.xml')).write_text(x)
   try:return {n.get('name'):n.get('value',n.text) for n in ET.fromstring(x).iter() if n.get('name')}
   except:return {}
  def sound_rows():
   # Fresh route keeps the sound card visible and avoids sticky-header swipes.
   return route(label)
  def parent_map(root):return {c:p for p in root.iter() for c in p}
  vibration='Vibrate during alarm' if lang=='en' else 'الاهتزاز أثناء التنبيه'
  assert check('sound verified route',sound_rows()), 'No sound card'
  # Distinguish actual row and separate switch hit targets.
  for mode in ['row','switch']:
   for enabled in [False,True]:
    root=ET.fromstring(tree());parents=parent_map(root);n=next(n for n in root.iter('node') if n.get('text')==vibration)
    if mode=='switch':
     t=n
     while t in parents and t.get('clickable')!='true':t=parents[t]
     target=next((x for x in t.iter('node') if x is not t and x.get('clickable')=='true'),None)
     assert check(mode+' switch target',target is not None), 'Missing switch'
     ok=touch(target)
    else:ok=touch(n)
    check('vibration '+mode+' tap '+str(enabled),ok)
    check('vibration '+mode+' saved '+str(enabled),fp('vibration-'+mode+'-'+str(enabled)).get('is_vibration_enabled')==str(enabled).lower());shot('vibration-'+mode+'-'+str(enabled))
   assert check('vibration '+mode+' reopen route',sound_rows()), 'Reopen failed'
   check('vibration '+mode+' enabled persists',fp('vibration-'+mode+'-reopen').get('is_vibration_enabled')=='true');shot('vibration-'+mode+'-reopen')
  for stage,value in [('minimum',10),('maximum',100),('middle',55)]:
   root=ET.fromstring(tree());nodes=[n for n in root.iter('node') if n.get('class')=='android.widget.SeekBar'];assert check('volume '+stage+' seekbar',len(nodes)==1), 'Seekbar ambiguous'
   x1,y1,x2,y2=rect(nodes[0]);y=(y1+y2)//2;target=(x1+10 if lang=='en' else x2-10) if value==10 else (x2-10 if lang=='en' else x1+10) if value==100 else (x1+x2)//2
   adb('shell','input','swipe',str((x1+x2)//2),str(y),str(target),str(y),'600');time.sleep(.5)
   actual=fp('volume-'+stage+'-gesture').get('alarm_volume','80');check('volume '+stage+' gesture in range',10<=int(actual)<=100,actual)
   expected_volume=actual
   check('volume '+stage+' settled saved',fp('volume-'+stage).get('alarm_volume','80')==actual);shot('volume-'+stage)
  assert check('volume reopen route',sound_rows()), 'Volume reopen failed'
  check('volume middle persists',fp('volume-reopen').get('alarm_volume','80')==expected_volume);shot('volume-reopen')
  # Picker cancellation must not create a chosen ringtone/file preference.
  for kind,title in [('tone','Alarm tone' if lang=='en' else 'نغمة المنبه'),('file','Audio file' if lang=='en' else 'ملف صوتي')]:
   before=fp(kind+'-before');assert check(kind+' picker actual tap',tap(title)), 'Picker tap failed';time.sleep(2);shot(kind+'-picker')
   current=adb('shell','dumpsys','activity','activities');(out/(slug+'-'+kind+'-activity.txt')).write_text(current)
   check(kind+' external picker foreground',('com.google.android.soundpicker/' if kind=='tone' else 'com.google.android.documentsui/') in ''.join(x for x in current.splitlines() if 'topResumedActivity=' in x))
   adb('shell','input','keyevent','KEYCODE_BACK');time.sleep(2);shot(kind+'-cancel')
   after=fp(kind+'-after');check(kind+' cancel ringtone unchanged',all(before.get(k)==after.get(k) for k in ['ringtone_uri','ringtone_title']))
   check(kind+' cancel Fajr foreground',pkg in ''.join(x for x in adb('shell','dumpsys','activity','activities').splitlines() if 'topResumedActivity=' in x))
  (out/(slug+'-log.txt')).write_text(adb('logcat','-d'));adb('shell','am','force-stop',pkg)
pairs=[]
for n,a in states.items():
 other='comparison-'+n[len('original-'):]
 if n.startswith('original-') and other in states:pairs.append(dict(scene=n[len('original-'):],same_tokens=a==states[other],original=a,comparison=states[other]))
(out/'semantic-comparison.json').write_text(json.dumps(pairs,ensure_ascii=False,indent=2));print('failures',sum(not x['passed'] for x in checks),'checks',len(checks))

assert all(x['passed'] for x in checks), 'See checks.json'
