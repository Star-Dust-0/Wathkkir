# Release steps (phone)

How a phone build is produced, checked and published. Building does not publish: every step here
only produces an APK artifact, and publishing is a separate decision by the owner.

## Branches

- `main` holds the code of the last published release.
- `release/<version>` is where a new version is prepared (now `release/4.0`, `versionName "4.0.1"`,
  `versionCode 92`). Fixes and the CI scripts for that version land here first.
- `hotfix/<version>` is cut from `main` to fix a released version.

## Adhan recordings are not in git

The 12 approved adhan files are deliberately kept out of this public repository. They sit on a
draft release tagged `adhan-assets-3.7`, asset `adhan-3.7-approved.zip`, as `adhan_<name>.mkv`.
Both phone workflows download that asset and unpack it into `app/src/main/res/raw` before building.
If the asset is missing the build fails on purpose, so a release can never ship without the
recordings. To restore it, re-extract the 12 files from the published 3.7 APK and upload them as
the same asset on a draft release with that tag.

## Check before building

Actions -> **Manual feature verification** (`feature-verify.yml`) -> Run workflow, input `script` =
a script name under `tools/parity` without `.py` (for example `phone_features_370`). It runs the
phone unit tests, builds the debug APK and the hierarchy-dump host, drives the app on an emulator
and keeps the screenshots as evidence. Read `checks.json` in the artifact: a green run can still
contain failed checks.

## Build the signed APK

1. Push the version branch.
2. Actions -> **Build signed phone release** (`release-phone.yml`) -> Run workflow, ref the version
   branch.
3. The job runs the unit tests, builds the release APK and signs it with the release keystore from
   repository secrets: `WATHKKIR_KEYSTORE_BASE64`, `WATHKKIR_STORE_PASSWORD`,
   `WATHKKIR_KEY_PASSWORD`, with the legacy `MORPHE_*` secrets as fallback. It is the same
   certificate 3.7 was signed with (CN=Morphe), so the APK installs over it.
4. Download the `signed-phone-release` artifact: `Wathkkir-phone-<version>.apk`. The workflow does
   not create a GitHub release.

## Publishing

Publishing means a GitHub release plus merging the version branch into `main`. Both need the
owner's go-ahead.

4.0 is published as tag `release-06.12.2026`, release title **Release 06.12.2026**, dated
2026-12-06, with the signed `Wathkkir-phone-4.0.apk` and `Wathkkir-watch-1.3.0.apk` attached.
The release body starts with the Arabic section «ما الجديد في الإصدار 4.0» and then the English
section «Whats new is Version 4.0», both carrying the same points in the same order (below).

## Changelog published with 4.0.1

### ما الجديد في الإصدار 4.0.1

**الإصلاحات**

- **تذكير ما قبل الأذان**: النص أصبح «اقتربت صلاة المغرب» بدل «تقترب المغرب (بعد 10 دقيقة)»، والعدّاد أصبح حيًّا داخل الإشعار يتحدّث كل دقيقة بدل رقم مجمّد، والنغمة أصبحت نغمة إشعار عادية بدل صوت الأذان.
- **نغمة إشعار الإقامة**: نغمة إشعار عادية على قناة مستقلة بدل صوت الأذان.
- **إشعار «تعذّر ضبط المنبّه الدقيق»**: أصبح على قناة إشعارات مستقلة بنغمة إشعار عادية.
- **ظهور إشعار الإقامة ووضع عدم الإزعاج مفعّل**: إشعارا الأذان والإقامة يخترقان وضع عدم الإزعاج عند منح التطبيق صلاحية الوصول، فتظهر الإقامة والهاتف صامت.
- **الصامت التلقائي أثناء الصلاة**: يقفل نفسه أوتوماتيك بعد 10 دقايق من الإقامة، ولا يمسّ وضعًا اختاره المستخدم بنفسه، ويعمل بشكل صحيح بعد إعادة تشغيل الجهاز.
- **طلب صلاحية عدم الإزعاج على Honor وHuawei**: لم تعد تظهر شاشة سوداء؛ التطبيق يتحقق من كل صفحة قبل فتحها وينتقل إلى البديل المناسب.
- **اتجاه النص في الإشعارات**: كل إشعارات التطبيق تظهر باتجاه من اليمين عندما تكون لغة التطبيق عربي، حتى لو كانت لغة الهاتف إنجليزية.

**التحسينات**

- **سطر توضيحي تحت «صامت تلقائي أثناء الصلاة»**: «يقفل أوتوماتيك بعد 10 دقايق من الإقامة»، وسطر يوضح أن إشعار الإقامة لا يظهر أثناء الصمت إذا لم تُمنح الصلاحية.

### Whats new in Version 4.0.1

**Fixes**

- **Pre-adhan reminder**: the text now reads "اقتربت صلاة المغرب" instead of "تقترب المغرب (بعد 10 دقيقة)", the countdown is live inside the notification and ticks every minute instead of a frozen number, and it rings a notification tone instead of the adhan recording.
- **Iqama notification tone**: a notification tone on its own channel instead of the adhan recording.
- **"Exact alarm could not be set" notification**: now on its own notices channel with a notification tone.
- **Iqama notification while Do Not Disturb is on**: the adhan and iqama notifications break through Do Not Disturb when the app has the access, so the iqama shows while the phone is silent.
- **Auto silence during prayer**: switches itself off 10 minutes after the iqama, never touches a mode the user chose by hand, and still ends correctly after a reboot.
- **Asking for the Do Not Disturb access on Honor and Huawei**: no more black screen; every page is checked before it opens and the app moves to the next one.
- **Text direction in notifications**: every app notification lays out right to left when the app language is Arabic, even when the phone language is English.

**Improvements**

- **A line under "Auto silence during prayer"**: "Turns off by itself 10 minutes after the iqama", plus a line saying the iqama notification will not show while the phone is silent without the access.

### تطبيق الساعة 1.3.0

لا تغيير في تطبيق الساعة في هذا الإصدار: نفس نسخة 1.3.0 المرفقة مع 4.0.

### Watch app 1.3.0

The watch app is unchanged in this release: the same 1.3.0 shipped with 4.0.

## Changelog published with 4.0

### ما الجديد في الإصدار 4.0

**الإضافات**

- **مهلة الإقامة لكل صلاة**: حدّد الفاصل بين الأذان والإقامة لكل صلاة على حدة من الإعدادات ← «الموقع والمواقيت» ← «مهلة الإقامة»، من 0 إلى 60 دقيقة. القيمة صفر تعني «بدون إقامة» لهذه الصلاة. الشروق ليس له إقامة، والجمعة بلا إقامة للظهر كما كان.
- **صفحة «أذونات التطبيق»**: صفحة واحدة تجمع الأذونات التي يحتاجها التطبيق وحالتها، بشرح مختصر لكل واحدة، وتُفتح من الإعدادات.

**التحسينات**

- **نافذة تنبيه الصلاة أوضح**: الجرس أصبح بجوار اسم الصلاة في عنوان النافذة، ونص الصف الأول أصبح «إشعار صوت الأذان»، وزر النغمة في نفس عمود المفاتيح لتناسق الصفوف.
- **هيدر «الموقع والمواقيت»** في الإعدادات بدل «الموقع».
- **مساحة أسفل الشاشات**: حافة سفلية أوسع وحجز مساحة لشريط التنقل، فلم يعد آخر عنصر يلتصق بالحافة.
- **علامة الاختيار في صوت الأذان**: علامة الصح للصوت المختار أصبحت خضراء لتمييزها، وبقية الاختيارات في التطبيق كما كانت.

**الإصلاحات**

- **تنبيه ما قبل الأذان**: كان لا يصل في بعض الحالات. أُصلح السبب، وأصبح يصل في نفس اليوم وفي الأيام التالية بعد إعادة الجدولة.
- **«اختر الدولة والمدينة»**: الصف أصبح يفتح قائمة المدن كما ينبغي.
- **«الصامت التلقائي أثناء الصلاة»**: أصبح يعمل بعد إصلاح إذن الوصول، ويشرح سبب الإذن قبل فتحه، ويُطلب في أول تشغيل.

### Whats new is Version 4.0

**New**

- **Iqama gap for each prayer**: set the time between the adhan and the iqama for each prayer separately, from Settings → Location and times → Iqama gap, 0 to 60 minutes. Zero means no iqama for that prayer. Sunrise has no iqama, and Friday Dhuhr stays without one.
- **App permissions page**: one page listing every permission the app asks for, with its state and a short explanation, opened from Settings.

**Improvements**

- **A clearer prayer alert sheet**: the bell now sits beside the prayer name in the sheet header, the first row reads "Adhan sound notification", and the tone button lines up with the switches.
- **"Location and times" header** in Settings instead of "Location".
- **Bottom spacing**: a wider bottom inset and a reserved navigation slot, so the last item no longer touches the edge.
- **Selection mark in the adhan sound list**: the check mark for the chosen sound is green; every other selection in the app is unchanged.

**Fixes**

- **Pre-adhan reminder**: it could fail to arrive. The cause is fixed; it now arrives on the same day and on later days after rescheduling.
- **"Choose country and city"**: the row now opens the city list as it should.
- **"Auto silent during prayer"**: now works after fixing the access permission, explains the reason before asking, and is requested on first launch.

## The watch app

The watch app is a second module (`:wear`) and ships as its own APK on the same release. It is
built by **Build signed watch release** (`release-watch.yml`), which runs the watch unit tests,
builds `:wear:assembleRelease -PwithWear`, signs it with the same `MORPHE` certificate and uploads
the `signed-watch-release` artifact as `Wathkkir-watch-<version>.apk`. It is never built from the
phone workflow.

The phone and the watch talk over the Wear OS Data Layer, path `/wathakker/location`, with the
keys `lat`, `lon`, `city`, `h24`, `lang`, `ts` and, since 4.0, `iqama` (the per-prayer iqama gap as
`"25,0,20,20,10,20"`, Fajr to Isha, `0` meaning no iqama). The extra key is additive: an older
watch ignores it, and a watch that does not receive it falls back to the same defaults
(25/20/20/10/20) instead of losing the countdown. `IqamaSync.parse` is the pure part and is covered
by `IqamaSyncTest` in `:wear:testDebugUnitTest`.

### Watch app 1.3.0

**New**

- **Iqama gap follows the phone**: the watch countdown now uses the same per-prayer iqama gap set in the phone app; the values arrive with the location sync over the Data Layer.

**Improvements**

- **Safe defaults**: when the values are not there yet (an older phone or a first sync), the watch keeps working with 25/20/20/10/20 instead of losing the countdown.

### تطبيق الساعة 1.3.0

- **مهلة الإقامة تتبع الموبايل**: عدّاد الإقامة على الساعة أصبح يستخدم نفس مهلة الإقامة المضبوطة لكل صلاة في الموبايل، والقيم تصل مع مزامنة الموقع عبر الـData Layer.
- **قيم افتراضية آمنة**: إذا لم تصل القيم (موبايل بإصدار أقدم أو أول مزامنة) تعمل الساعة بالقيم 25/20/20/10/20 بدل أن يتعطل العدّاد.
