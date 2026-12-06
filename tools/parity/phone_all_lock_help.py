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
def touch(n,min_y=70):
 b=rect(n)
 if len(b)!=4 or b[0]>=b[2] or b[1]>=b[3] or b[1]<min_y or b[3]>2340:return False
 adb('shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(.7);return True
def tap(label,min_y=70):
 root=ET.fromstring(tree());parents={c:p for p in root.iter() for c in p}
 for n in root.iter('node'):
  if label not in [n.get('text'),n.get('content-desc')]:continue
  t=n
  while t.get('clickable')!='true' and t in parents:t=parents[t]
  if t.get('clickable')=='true' and t.get('enabled')=='true' and touch(n,min_y):return True
 return False
def swipe(up=True):adb('shell','input','swipe','540','1760' if up else '680','540','680' if up else '1760','350');time.sleep(1.2)
def choose(label):
 for _ in range(5):
  if tap(label,320):return True
  swipe()
 return False
def launch():
 adb('shell','am','force-stop','com.google.android.apps.nexuslauncher');tap('Close app');adb('shell','am','force-stop',pkg);adb('shell','am','start','-W','-n',pkg+'/com.example.MainActivity');time.sleep(3)
 if tap('Close app'):
  adb('shell','am','start','-W','-n',pkg+'/com.example.MainActivity');time.sleep(2)
def azkar():
 launch();return tap('Azkar' if lang=='en' else 'التذكيرات')
def route(label):
 launch();return tap('Menu' if lang=='en' else 'القائمة') and tap(label)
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
for name,pkg in [('original','com.wathakker.app'),('comparison','com.wathakker.app.compare')]:
 for lang in ['en']:
  slug=name+'-'+lang;adb('shell','pm','clear',pkg)
  for perm in ['POST_NOTIFICATIONS','ACCESS_COARSE_LOCATION','ACCESS_FINE_LOCATION']:adb('shell','pm','grant',pkg,'android.permission.'+perm)
  adb('shell','cmd','uimode','night','yes' if lang=='ar' else 'no');folder=f'/data/data/{pkg}/shared_prefs';adb('shell','mkdir','-p',folder)
  x=f'<map><string name="language">{lang}</string><string name="digits_style">latin</string><string name="app_font">app</string><float name="font_scale" value="1.0"/><boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/></map>'
  adb('shell',f"echo '{x}' > {folder}/app_prefs.xml; chown $(stat -c %u:%g /data/data/{pkg}) {folder}/app_prefs.xml; chmod 660 {folder}/app_prefs.xml; restorecon -R {folder}")
  launch();time.sleep(8)
  choices=[['ar', 'العربية', {'Settings': 'الإعدادات', 'Menu': 'القائمة', 'Language': 'اللغة', 'Cancel': 'إلغاء', 'LockWidgets': 'ويدجت شاشة القفل', 'Close': 'إغلاق'}], ['en', 'English', {'Settings': 'Settings', 'Menu': 'Menu', 'Language': 'Language', 'Cancel': 'Cancel', 'LockWidgets': 'Lock screen widgets', 'Close': 'Close'}], ['fr', 'Français', {'Settings': 'Paramètres', 'Menu': 'Menu', 'Language': 'Langue', 'Cancel': 'Annuler', 'LockWidgets': "Widgets d'écran de verrouillage", 'Close': 'Fermer'}], ['de', 'Deutsch', {'Settings': 'Einstellungen', 'Menu': 'Menü', 'Language': 'Sprache', 'Cancel': 'Abbrechen', 'LockWidgets': 'Sperrbildschirm-Widgets', 'Close': 'Schließen'}], ['es', 'Español', {'Settings': 'Ajustes', 'Menu': 'Menú', 'Language': 'Idioma', 'Cancel': 'Cancelar', 'LockWidgets': 'Widgets de pantalla de bloqueo', 'Close': 'Cerrar'}], ['it', 'Italiano', {'Settings': 'Impostazioni', 'Menu': 'Menu', 'Language': 'Lingua', 'Cancel': 'Annulla', 'LockWidgets': 'Widget della schermata di blocco', 'Close': 'Chiudi'}], ['tr', 'Türkçe', {'Settings': 'Ayarlar', 'Menu': 'Menü', 'Language': 'Dil', 'Cancel': 'İptal', 'LockWidgets': "Kilit ekranı widget'ları", 'Close': 'Kapat'}], ['ur', 'اردو', {'Settings': 'ترتیبات', 'Menu': 'مینو', 'Language': 'زبان', 'Cancel': 'منسوخ', 'LockWidgets': 'لاک اسکرین ویجٹس', 'Close': 'بند کریں'}], ['id', 'Indonesia', {'Settings': 'Pengaturan', 'Menu': 'Menu', 'Language': 'Bahasa', 'Cancel': 'Batal', 'LockWidgets': 'Widget layar kunci', 'Close': 'Tutup'}], ['ru', 'Русский', {'Settings': 'Настройки', 'Menu': 'Меню', 'Language': 'Язык', 'Cancel': 'Отмена', 'LockWidgets': 'Виджеты экрана блокировки', 'Close': 'Закрыть'}], ['pt', 'Português', {'Settings': 'Configurações', 'Menu': 'Menu', 'Language': 'Idioma', 'Cancel': 'Cancelar', 'LockWidgets': 'Widgets da tela de bloqueio', 'Close': 'Fechar'}]]
  for idx,(code,native,labels) in enumerate(choices):
   if code not in ['ar','ur']:continue
   adb('shell','am','force-stop',pkg)
   x='<map><string name="language">en</string><string name="digits_style">latin</string><string name="app_font">app</string><float name="font_scale" value="1.0"/><boolean name="onboarding_done" value="true"/><boolean name="perm_flow_done" value="true"/><boolean name="perm_dnd_asked" value="true"/></map>'
   adb('shell',f"echo '{x}' > {folder}/app_prefs.xml; chown $(stat -c %u:%g /data/data/{pkg}) {folder}/app_prefs.xml; chmod 660 {folder}/app_prefs.xml; restorecon -R {folder}")
   slug=name+'-'+code
   # Seed the target language only as fixture; this batch tests help routes, not language selection.
   adb('shell','am','force-stop',pkg)
   x=x.replace('>en</string>','>'+code+'</string>')
   adb('shell',f"echo '{x}' > {folder}/app_prefs.xml; chown $(stat -c %u:%g /data/data/{pkg}) {folder}/app_prefs.xml; chmod 660 {folder}/app_prefs.xml; restorecon -R {folder}")
   launch();shot('home-before-menu');menu=tap(labels['Menu']);shot('menu-before-settings');settings=menu and tap(labels['Settings']);check('settings route',settings);assert settings, 'Settings route failed, inspect captures'
   # Settings opens near the last remembered scroll; reset to absolute top first.
   for _ in range(5):swipe(False)
   # Avoid tapping a title while its list is still moving beneath the fixed header.
   time.sleep(2);shot('settings-before-help')
   opened=False
   for attempt in range(3):
    choose(labels['LockWidgets']);time.sleep(1)
    if labels['Close'] in [n.get('text') for n in ET.fromstring(tree()).iter('node')]:opened=True;break
    adb('shell','input','keyevent','KEYCODE_BACK');time.sleep(1)
    launch();tap(labels['Menu']);tap(labels['Settings']);time.sleep(2)
    for _ in range(3):swipe(False)
    time.sleep(2)
   check('lock row reachable',opened);assert opened, 'Help route failed, inspect captures'
   time.sleep(.6);shot('lock-help')
   texts=[n.get('text','') for n in ET.fromstring(tree()).iter('node')]
   check('help Close visible',labels['Close'] in texts)
   check('no obsolete branding',all('Wathakker' not in t for t in texts))
   check('help close',tap(labels['Close']))
   check('language picker',choose(labels['Language']))
   for _ in range(3):adb('shell','input','swipe','540','1800','540','1000','400');time.sleep(.5)
   shot('language-lower');tap(labels['Cancel'])
  (out/(slug+'-log.txt')).write_text(adb('logcat','-d'))
pairs=[]
for n,a in states.items():
 other='comparison-'+n[len('original-'):]
 if n.startswith('original-') and other in states:pairs.append(dict(scene=n[len('original-'):],same_tokens=a==states[other],original=a,comparison=states[other]))
(out/'semantic-comparison.json').write_text(json.dumps(pairs,ensure_ascii=False,indent=2));print('failures',sum(not x['passed'] for x in checks),'checks',len(checks))

assert all(x["passed"] for x in checks), "See checks.json"
