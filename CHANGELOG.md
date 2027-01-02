## [Watch 2.1.6] — 2027-01-02 (Hotfix: full-screen adhan on Wear OS 5+)

### إصلاح عاجل في 2.1.6 (تطبيق الساعة)

**تطبيق الساعة (Wear OS 2.1.6) — استعادة تنبيه الأذان بملء الشاشة**
- **استعادة الشاشة الكاملة على Wear OS 5+ (API 34+)**: لم يعد إطلاق `AdhanActivity` (ولا تسجيل نية ملء الشاشة) مشروطًا بـ `canUseFullScreenIntent()`، التي تعيد `false` افتراضيًا للتطبيقات المثبّتة يدويًا على الساعات الحديثة، وهي سبب ظهور أذان 2.1.5 كإشعار عادي مع زر «فتح التطبيق». عند اختيار «تنبيه إشعار بملء الشاشة» تُسجَّل نية ملء الشاشة دائمًا ويُحاول فتح الشاشة مباشرة.
- **تشغيل `Adhan.fire()` فورًا داخل `AdhanReceiver.onReceive()`**: بدلًا من تنفيذها على منفّذ الإضافات كما في 2.1.5، حتى يبقى إطلاق الشاشة داخل نافذة إرسال منبّه `AlarmManager`؛ ويظل جدولة الأذان التالي وتحديث الإضافات والبلاطة وحدود الإقامة في الخلفية عبر `goAsync()`.
- **تنبيه صوتي/اهتزازي احتياطي بلا ازدواج ولا صمت**: تُسجَّل `AdhanActivity` وقت التنبيه عند فتحها، وإذا لم تُفتح خلال ١.٥ ثانية على API 34+ عند رفض إذن ملء الشاشة يُرقّى الإشعار نفسه (المعرّف `7000 + id`) إلى قناة الصوت/الاهتزاز. فإذا نجح فتح الشاشة يبقى كل شيء صامتًا هناك ويرنّ مرة واحدة فقط، وإذا حجبه النظام لا يبقى الأذان صامتًا.
- **صف إذن «التنبيه بملء الشاشة» في إعدادات الساعة**: يظهر في صفحة الأذونات على API 34+ فقط وعند وجود شاشة النظام المخصصة، ويعرض «مسموح»/«غير مسموح» ويفتحها عند الضغط، ويتحدث تلقائيًا عند العودة من إعدادات النظام.
- **اختبارات وحدة لسياسة التنبيه**: `channelFor` لكل تركيبة صوت/اهتزاز، وقناة البدء لنمطي التنبيه، وحارس التنبيه الاحتياطي (يُتخطى عندما تُفتح الشاشة، ويُستحق عندما لا تُفتح).

### Watch 2.1.6 Hotfix

**Watch App (Wear OS 2.1.6) — Full-Screen Adhan Restored**
- **Full-screen alert restored on Wear OS 5+ (API 34+)**: launching `AdhanActivity` and attaching the full-screen intent no longer depend on `canUseFullScreenIntent()`, which reports `false` by default for sideloaded APKs on current watches and is what made the 2.1.5 alert arrive as a plain notification with "Open app". With "Full-screen notification alert" selected, the intent is always attached and the screen is opened directly.
- **`Adhan.fire()` runs immediately inside `AdhanReceiver.onReceive()`** instead of on the complication executor as in 2.1.5, so the launch stays inside the `AlarmManager` broadcast's dispatch window. Next-alarm scheduling, complication and tile refresh and the iqama boundary alarm still run in the background through `goAsync()`.
- **Audible fallback with no double alert and no silence**: `AdhanActivity` records the alert time when it opens. If it has not opened within 1.5 s on API 34+ while the full-screen permission is denied, the same notification (`7000 + id`) is upgraded to the sound/vibration channel. When the screen does open, the activity is the only thing that rings; when the system blocks it, the alert is never silent.
- **New "Full-screen alerts" permission row** in Wear Settings, on API 34+ devices that expose the system screen only, showing Allowed / Not allowed and opening that screen on tap, refreshed automatically on return.
- **Unit tests for the alert policy**: `channelFor` for all four switch pairs, the initial channel for both alert styles, and the fallback guard (skipped when the activity opened, due when it did not).

---

## [Phone 4.2.6 / Watch 2.1.5] — 2026-12-27 (Reliability, Alerts & Wear Complication Fix)

### ما الجديد في الإصدار 4.2.6 (الهاتف) و 2.1.5 (الساعة)

**تطبيق الساعة (Wear OS 2.1.5) — إصلاح تعليق الإضافات (Complications) واستقرار المزامنة**
- **إصلاح تعليق الإضافة عند «الفجر 00:00»**: اعتماد نظام هجين يجمع بين جدول `ComplicationDataTimeline` متعدد الفترات ومنبّه حدود خفيف (`ComplicationBoundaryReceiver`) يُضبط بعد ثانيتين من أقرب انتقال للصلاة أو الإقامة أو منتصف الليل — فقط أثناء تفعيل الإضافات — مع إعادة استخدام `PendingIntent` واحد، وإلغاء حسابات الفلك للإضافات النصية (التاريخ الهجري والميلادي)، وإزالة كتلة مكررة ميتة، وخفض فترة الأمان إلى ساعة واحدة (`3600` ثانية)، وتشغيل `onComplicationRequest` خارج الخيط الرئيسي.
- **موثوقية الأذان والمنطقة الزمنية والقبلة**: إضافة قناة صوتية احتياطية لأذان الساعة على Android 14+ عند رفض إذن ملء الشاشة، ومعالجة أحداث تغيير التاريخ واللغة والمنطقة الزمنية (`ACTION_DATE_CHANGED`/`ACTION_LOCALE_CHANGED`)، وإصلاح `SimpleDateFormat` وكاش التواريخ عند تغير المنطقة الزمنية، ودعم انتقال اليوم الثالث في أيام التوقيت الصيفي (23 ساعة) وإقامة العشاء المتأخرة العابرة لمنتصف الليل، وتصحيح انحراف البوصلة المغناطيسي (`GeomagneticField`)، واختيار أحدث عنصر مزامنة من الهاتف حسب الطابع الزمني، وإصلاح تحديث `WearUpdater` على الخيط الرئيسي.

**تطبيق الهاتف (4.2.6) — استقرار التنبيهات والبطارية والأداء**
- **إصلاح تنبيهات الصلوات والفجر (لا صوت مزدوج ولا منبّه صامت)**: فصل قناة التنبيه بملء الشاشة (`ALERT_CHANNEL + "_fs"`) الصامتة عن القناة الصوتية لمنع ازدواج الصوت والاهتزاز، وإضافة قناة صوتية احتياطية لمنبّه الفجر على Android 14+ عند عدم منح إذن ملء الشاشة (`canUseFullScreenIntent()`).
- **إصلاح تهيئة DataStore والسباقات عند الإقلاع والإنذار**: منع تعليم `FajrPreferences` كمُحمَّلة عند فشل القراءة، وتأجيل ترحيل `PrayerAlertStore` حتى اكتمال التحميل، وانتظار `awaitLoaded()` في `BootRecovery` و`PrayerAlertActivity` و`FajrAlarmActivity` و`MainActivity` قبل القراءة أو المزامنة.
- **البطارية وسلاسة الواجهة**: ربط عدّاد شاشة المواقيت (1 Hz) بدورة `repeatOnLifecycle(RESUMED)` لإيقافه في الخلفية، ونقل مزامنة الساعة وتحديثات الويدجيت وجدولة المنبهات والترميز الجغرافي إلى خيوط `IO`/المنفّذ المخصص، وإصلاح إلغاء مهلة الـ GPS الخاصة بكل طلب على حدة، وتحديث `QiblaScreen` بـ `rememberUpdatedState` و`collectAsStateWithLifecycle`.
- **دقة الويدجيتس والمنبهات والمنطقة الزمنية**: تحديث المنطقة الزمنية ديناميكيًا في `DateFormats`، وتصحيح بصمة `HomeWidgets` عند تغير الخلفية أو وقت الإقامة، واستعادة منبّه الحدود للويدجيتس الساكنة وتصفير الـ dedup عند الإقلاع/تغير الوقت، وتنسيق جدولة أيام البيض باللغة المختارة في `HijriEvents`، وعزل معرّفات إشعارات الأذكار (`10_000 + id`) عن إشعارات الصلوات، وجدولة الأذكار الافتراضية تلقائيًا عند التثبيت الجديد، وإرسال تحديثات حالة المحدِّث (`UpdateChecker`/`UpdateFlow`) على الخيط الرئيسي، والتحقق من منح `AudioFocus` قبل حفظ مقبضه.

### What's New in Phone 4.2.6 & Watch 2.1.5

**Watch App (Wear OS 2.1.5) — Complication "Fajr 00:00" Fix & Sync Hardening**
- **Fixed complications getting stuck at "Fajr 00:00"**: paired the multi-entry `ComplicationDataTimeline` with a lightweight, deduplicated `ComplicationBoundaryReceiver` armed 2 seconds after the earliest prayer/iqama/midnight transition — only while complications are active — with single `PendingIntent` reuse, zero astronomy for date-only kinds, removal of a dead duplicate block, a 1-hour (`3600`s) safety-net interval, and off-main-thread `onComplicationRequest` execution.
- **Adhan, timezone, DST & Qibla reliability**: added an audible/vibrating fallback channel on Android 14+ when full-screen intent is denied, handled `ACTION_DATE_CHANGED`/`ACTION_LOCALE_CHANGED` in `BootReceiver`, synced `SimpleDateFormat` & date cache keys to the live `TimeZone`, handled 23-hour DST `dayAfterTomorrow` rollover and midnight-crossing Isha iqama, applied `GeomagneticField` declination in `QiblaPage`, selected the newest synced `DataItem` by timestamp, and dispatched `WearUpdater` state updates on the main thread.

**Phone App (4.2.6) — Alerts, Battery & Stability Fixes**
- **Fixed prayer & Fajr alarms (no double audio, no silent fallback)**: split a silent full-screen notification channel (`ALERT_CHANNEL + "_fs"`) to prevent overlapping notification + activity audio/vibration, and added an audible fallback channel in `FajrAlarmReceiver` when `canUseFullScreenIntent()` is false on Android 14+.
- **Eliminated DataStore cold-start & migration races**: guarded `FajrPreferences.isHydrated`, deferred `PrayerAlertStore.migrate()` until hydrated, and awaited `awaitLoaded()` in `BootRecovery`, `PrayerAlertActivity`, `FajrAlarmActivity`, and `MainActivity`.
- **Battery & UI responsiveness**: scoped the 1 Hz prayer screen ticker to `repeatOnLifecycle(RESUMED)`, offloaded Wear sync, widget refreshes, startup scheduling, and city Geocoder lookups off the main thread, scoped `LocationManagerHelper` timeout cancellation per request, and fixed `QiblaScreen` stale state & synchronous preference reads.
- **Widget, timezone, events & updater reliability**: synced `DateFormats` with live `TimeZone`, fixed `HomeWidgets` render signatures for wallpaper/iqama/slot changes and `LockWidgets` static-widget boundary scheduling + boot/time dedup reset, wired White Days + active app locale into `HijriEvents`, namespaced Dhikr notification IDs (`10_000 + id`) away from prayer IDs, scheduled starter dhikrs on fresh DB seed, dispatched `UpdateChecker`/`UpdateFlow` Compose state writes onto the main thread, and checked `AUDIOFOCUS_REQUEST_GRANTED` in `RingtoneHelper`.

---

## [Phone 4.2.2 / Watch 2.1.1] — 2026-12-22 (Hotfix)

- Preserve the Expo Arabic bitmap countdown while throttling minute pulses according to screen interactivity and exact-alarm availability.
- Fix widget preference migration, startup snapshot races, and bitmap preview serialization.
- Remove main-thread receiver work, reduce prayer-screen recomposition/allocation churn, and cap sequential location acquisition.
- Close the Wear OS 24-hour timeline tail, reuse precomputed prayer-day slots, and render monochrome low-power Ambient Mode screens.

## [Phone 4.2.1 / Watch 2.1.0] — 2026-12-21 (Widget Hotfix)

### إصلاح عاجل في 4.2.1 (الهاتف)
- **استعادة خط Expo Arabic وصيغة «ساعات ودقائق» بلا ثوانٍ في الويدجيتس**: قصر استخدام الـ `Chronometer` الأصلي على **نافذة الإقامة فقط** (كما كان قبل 4.2.0)، لأن لانشر النظام يتجاهل الخط المخصّص داخل `RemoteViews` ويفرض صيغة الثواني `H:MM:SS`. يُرسَم الوقت المتبقي بين الصلوات الآن بخط **Expo Arabic** الأصلي داخل الصورة بلا ثوانٍ.
- **الحفاظ على توفير البطارية دون إيقاظ Doze**: إعادة نبضة التحديث الدقيق غير الموقظة (`AlarmManager.RTC` وليس `RTC_WAKEUP`) أثناء إضاءة الشاشة فقط، وتجميعها دون إيقاظ المعالج عند إطفاء الشاشة، مع الإبقاء الكامل على `goAsync()` و`widgetExecutor` وتقليص استهلاك الذاكرة والبحث الثنائي وبقية تحسينات 4.2.0.

### Hotfix in 4.2.1 (Phone)
- **Restored Expo Arabic font & minute-only countdown on widgets**: scoped the native `Chronometer` overlay back to the **iqama window only** (as before 4.2.0), since system launchers ignore custom fonts inside `RemoteViews` and force `H:MM:SS` seconds. Between prayers, remaining time is now rendered directly in the bitmap using the real **Expo Arabic** typeface with no seconds.
- **Battery-friendly updates without Doze wakeups**: restored the non-wakeup `AlarmManager.RTC` minute tick (exact while screen is interactive, non-wakeup batched when screen is off), keeping `goAsync()`, `widgetExecutor`, reduced bitmap memory, binary search text fitting, and all other 4.2.0 improvements.

---

## [Phone 4.2.0 / Watch 2.1.0] — 2026-12-21 (3-Phase Modernization & Hardening)

### ما الجديد في الإصدار 4.2.0 (الهاتف) و 2.1.0 (الساعة)

**المرحلة الأولى — البطارية والأداء والذاكرة**
- **تقليل استهلاك البطارية في الويدجيتس**: إزالة منبهات الويدجيت كل دقيقة واستبدالها بمنبهات حدود الصلاة ومنتصف الليل و`updatePeriodMillis="1800000"`، وتحويل عمليات التحديث إلى `goAsync()` مع `widgetExecutor` مشترك، وتحسين `fitSizeBounds` بالبحث الثنائي، وإزالة `saveLayer`/`BlurMaskFilter` من `OneUIWidget`، وتحرير الصور النقطية (Bitmaps) فور الإرسال مع `ComponentCallbacks2` لتقليص الكاش و`RGB_565` للخلفيات.
- **عزل إعادة التركيب وتسريع البحث والتخزين**: عزل عدّاد الصلاة القادمة (`NextPrayerCountdownLeaf`) بتردد 1 Hz، واستبدال `cities.tsv` بقاعدة SQLite FTS4 مدمجة (`assets/cities.db`) مع بحث غير متزامن، واستيراد حصن المسلم عبر `JsonReader` المتدفق مع ترقية Room v9→10، وضبط `HazeInputScale.Auto` مع `isBlurEnabled()`، واعتماد `collectAsStateWithLifecycle()` في جميع الشاشات، و`prepareAsync()` مع `AudioFocusRequest`، وتحديث استشعار القبلة وتجميع استعلامات Room داخل `withTransaction`.

**المرحلة الثانية — الأمان والتوافق والجودة**
- **توافق Google Play والأذونات**: رفع `minSdk` للهاتف إلى `24`، وإزالة `USE_EXACT_ALARM` من الهاتف، وإزالة `startActivity()` من الخلفية في المستقبلات مع حراس API 34+ لـ `canUseFullScreenIntent()`.
- **تحديث آمن وأحداث محمية**: التحقق الصارم من SHA-256 وتوقيع الـ APK وتقييد نطاقات التحميل في المحدِّث، وتأمين مستقبلات `LockWidgets` (`exported="false"`) وتنقية إجراءات `BootReceiver` وحصر إضافات الاختبار في الساعة خلف `BuildConfig.DEBUG`.
- **دقة الحساب واستقرار الإشعارات**: حماية `PrayerTimesCalculator` عند خطوط العرض العليا والقيم `NaN` ودعم المنطقة الزمنية الصريحة، وتحديث ترقيم الإصدارات إلى `4.2.0` (`104200`) للهاتف و`2.1.0` (`202100`) للساعة، وتفعيل `abortOnError = true` لـ Lint في `:wear` مع ترقية `fragment` إلى `1.8.5` ومعالجة جميع أخطاء Lint بالكامل.

**المرحلة الثالثة — البنية الحديثة وميزات Android وWear OS الأصلية**
- **وحدة `:core-prayer` المشتركة**: فصل حسابات المواقيت (`CalculationMethod` و`PrayerTimesCalculator` واختبارات التثبيت) في وحدة Kotlin نقية مشتركة بين `:app` و`:wear`.
- **موارد Android XML واللغة لكل تطبيق**: ترحيل جميع النصوص (431 مفتاحًا) والجموع (7 صيغ CLDR كاملة) عبر 11 لغة إلى `res/values-*/{strings,plurals}.xml` مع `locales_config.xml` و`AppCompatDelegate.setApplicationLocales()` و`BidiFormatter` وحذف `L10nTables.kt`.
- **تقليص الحجم والأداء**: استبدال جميع استدعاءات `resources.getIdentifier()` في الويدجيتس بمراجع `R.*` ثابتة، وحذف 12 دالة قديمة ميتة من `WidgetUpdater`، وتفعيل `isShrinkResources = true` مع `res/raw/keep.xml` لملفات الأذان، وتقليص قواعد ProGuard، وإزالة 6 ملفات خطوط مكررة من `assets/`.
- **واجهات أندرويد الحديثة والتخزين**: استبدال عجلة الوقت المخصصة بـ Material 3 `TimePicker`/`TimeInput`، وإضافة مفتاح ألوان النظام الديناميكية (Material You) على Android 12+ في الإعدادات، وترحيل `FajrPreferences` إلى **Jetpack DataStore** مع قائمة ترحيل صريحة (`keysToMigrate`) وترقية الإحداثيات من `Float` إلى `Double` دون المساس بمفاتيح الويدجيت أو التعديلات.
- **تحديث تطبيق الساعة 2.1.0 (Wear OS)**: ترقية الإضافات (Complications) إلى `ComplicationDataTimeline` على مدار 24 ساعة وإلغاء مستقبلات المنبهات القديمة (`ComplicationBoundaryReceiver`/`ComplicationTickReceiver`)، وإضافة جدول زمني متعدد العناصر (`TimelineBuilders.Timeline`) في البلاطة (Tile)، والترقية إلى **Wear Compose Material 3 (1.5.0)** مع `AppScaffold` و`ScreenScaffold` و`TransformingLazyColumn` و`HorizontalPagerScaffold` و`HorizontalPageIndicator` و`SwipeDismissableNavHost` و`SwitchButton` و`RadioButton`.

### What's New in Phone 4.2.0 & Watch 2.1.0

**Phase 1 — Battery, Performance & Memory**
- **Widget battery & rendering**: removed per-minute widget alarms in favor of prayer/midnight boundary alarms and `updatePeriodMillis="1800000"`, moved updates to `goAsync()` with a shared `widgetExecutor`, switched `fitSizeBounds` to binary search, removed `OneUIWidget` `saveLayer`/`BlurMaskFilter`, recycled bitmaps after IPC, added `ComponentCallbacks2` cache trimming and `RGB_565` blobs.
- **Compose isolation, FTS4 search & async I/O**: isolated the 1 Hz countdown (`NextPrayerCountdownLeaf`), replaced `cities.tsv` with pre-packaged SQLite FTS4 (`assets/cities.db`) + async search, streamed `HisnImporter` via `JsonReader` with Room v9→10 migration, enabled `HazeInputScale.Auto` + `isBlurEnabled()`, switched all flows to `collectAsStateWithLifecycle()`, adopted `prepareAsync()` + `AudioFocusRequest`, optimized Qibla sensors, and wrapped Room aggregates in `withTransaction`.

**Phase 2 — Security, Compliance & Reliability**
- **Play compliance & permissions**: raised `:app` `minSdk` to `24`, removed `USE_EXACT_ALARM` from phone, eliminated background `startActivity()` calls from receivers, and added API 34+ `canUseFullScreenIntent()` guards.
- **Hardened updater & exported surface**: enforced fail-closed SHA-256 + APK signature verification and strict GitHub download host allowlist, set `exported="false"` on all 8 `LockWidgets` receivers and Wear `CirclesActivity`, allowlisted Wear `BootReceiver` actions, and gated Wear debug intent extras behind `BuildConfig.DEBUG`.
- **Calculation accuracy & lint hygiene**: added polar/NaN guards and explicit `TimeZone` overload in `PrayerTimesCalculator`, bumped versions to Phone `4.2.0` (`104200`) and Watch `2.1.0` (`202100`), enabled `abortOnError = true` for Wear lint with `fragment:1.8.5`, and cleared all `:app` and `:wear` lint errors.

**Phase 3 — Native Architecture & Modernization**
- **Shared `:core-prayer` module**: extracted `CalculationMethod`, `PrayerTimesCalculator`, and pin tests into a pure Kotlin JVM module shared by `:app` and `:wear`.
- **Android XML i18n & Per-App Language API**: migrated 431 strings and 7 CLDR plurals across all 11 locales into `res/values-*/{strings,plurals}.xml` with `locales_config.xml`, `AppCompatDelegate.setApplicationLocales()`, and `BidiFormatter`, deleting `L10nTables.kt`.
- **Shrinking & deduplication**: replaced dynamic `resources.getIdentifier()` widget lookups with compile-time `R.*` refs, removed 12 dead legacy `WidgetUpdater` methods, enabled `isShrinkResources = true` (protecting CI-injected `adhan_*` via `res/raw/keep.xml`), narrowed ProGuard rules, and removed 6 duplicate TTF font assets.
- **Modern Phone UI & Jetpack DataStore**: replaced custom `LazyColumn` wheel with Material 3 `TimePicker`/`TimeInput`, exposed the API 31+ Material You Dynamic Color toggle in Settings, and migrated `FajrPreferences` to **Jetpack DataStore** with explicit `keysToMigrate` allowlist and `Float`→`Double` coordinate migration.
- **Watch App 2.1.0 (Wear OS)**: migrated complications to 24h `ComplicationDataTimeline` (removing `ComplicationBoundaryReceiver`/`ComplicationTickReceiver`), added multi-entry `TimelineBuilders.Timeline` to `PrayerTileService`, and upgraded the Watch UI to **Wear Compose Material 3 (1.5.0)** (`AppScaffold`, `ScreenScaffold`, `TransformingLazyColumn`, `HorizontalPagerScaffold`, `HorizontalPageIndicator`, `SwipeDismissableNavHost`, `SwitchButton`, `RadioButton`).

---

## [Phone 4.1.2 / Watch 2.0.1] — 2026-12-12 (Audit & Hardening)

### إصلاحات دورة التحقق الشاملة (4.1.2 للهاتف و 2.0.1 للساعة)
- **قنوات الإشعارات الصامتة عند الترقية (`NotifPrefs`)**: إضافة معرّف قناة جديد (`v2`) للقنوات الصامتة والاهتزاز فقط حتى تحصل الأجهزة المرقّاة من 4.0.1 على قنوات صامتة حقيقية وتُحذف القنوات القديمة الصاخبة تلقائيًا.
- **العشاء بعد منتصف الليل وتداخل DND (`PrayerAlertScheduler` / `PrayerAlertReceiver` / `PrayerAlertStore`)**: منع حذف أذان العشاء الذي يقع بعد منتصف الليل عند `DATE_CHANGED`، وإزالة نافذة الثواني العمياء (`2s`)، ومنع إلغاء DND صلاة أحدث بواسطة منبه صلاة سابقة، واحترام وضع «اهتزاز فقط» في شاشة التنبيه الكامل، وتوجيه النقر على إشعار الفجر والتنبيه الكامل لإعادة فتح شاشة التنبيه مباشرة.
- **الويدجيتس والواجهة والمزامنة**: استخدام `setExact(RTC)` غير الموقظ عند إطفاء الشاشة لمنع تجمّد العدّاد بعد القفل القصير مع الحفاظ على توفير البطارية، وتحميل `AppHaptics` عند الإقلاع وفي البوصلة، وتوحيد لون اليوم الحالي في تقويم متتبع الصلوات، وحفظ الإعداد الافتراضي للويدجيت عند الرجوع، وإزالة قفزة الحركة عند إغلاق القائمة الجانبية، ودفع التغييرات للساعة فورًا من `FajrViewModel` و`IqamaMinutes`.
- **تطبيق الساعة 2.0.1**: تحديث التاريخ الهجري في البلاطة (Tile) عند منتصف الليل بالضبط، ومنع تجمّد العدّاد عند `0:00:00`، وتحديث البلاطة فورًا عند تغيير الثيم أو اللغة أو الموقع، وتوحيد حفظ `wear_prefs` ذريًا، وتفعيل نظام 24 ساعة في شاشة الأذان عند الاستيقاظ البارد.

### Comprehensive Verification Hardening (Phone 4.1.2 & Watch 2.0.1)
- **Upgraded silent/vibrate-only channels**: salted silent channel IDs (`v2`) so upgraded devices get clean null-sound channels and old noisy variants are automatically deleted.
- **Post-midnight Isha, DND & full-screen alerts**: preserved post-midnight Isha across `DATE_CHANGED`, removed 2s blind cancellation window, guarded `KIND_DND_OFF` by owning prayer, respected `MODE_VIBRATE_ONLY` in `PrayerAlertActivity`, and added `setContentIntent` to reopen full-screen alarm activities.
- **Widgets, UI & Watch sync**: switched screen-off widget pulse to non-wakeup `setExact(RTC)` to prevent stale countdowns on quick unlock, loaded `AppHaptics` on startup and Qibla, aligned today's cell color in `PrayerTrackerScreen`, persisted default tap on new-widget Back, removed `OneUIDrawer` predictive-back snap-back glitch, and triggered immediate `WearSync.push` on calculation/iqama changes.
- **Watch 2.0.1**: capped Tile freshness at local midnight for Hijri date rollover, lowered min freshness floor to 2s, refreshed Tile on Watch settings/theme/language changes, made `LocationSync.save` atomic, and loaded `Prayer.h24` in `AdhanActivity`.

---

## [Phone 4.1.1 / Watch 2.0.0] — 2026-12-11 (Hotfix)

### إصلاح عاجل في 4.1.1
- **إصلاح أزرار الشريط السفلي (Bottom Bar)**: إصلاح مقارنة التبويب المحدد عبر `route` وتثبيت قائمة التبويبات حسب اللغة (`remember(L10n.lang)`).
- **إصلاح الويدجيتس بالكامل**: تعطيل `isShrinkResources` الذي كان يحذف تخطيطات الويدجيتس المحمَّلة ديناميكيًا عبر `resources.getIdentifier(...)`.

### Hotfix in 4.1.1
- **Bottom bar navigation fix**: match tapped tab by `route` instead of `indexOf(tab)` on freshly allocated lambda instances, and memoize tab/drawer lists by `L10n.lang`.
- **Widgets fix**: disabled `isShrinkResources` which stripped dynamically-loaded widget layouts resolved via `resources.getIdentifier(...)`.

---

## [Phone 4.1.0 / Watch 2.0.0] — 2026-12-11

### ما الجديد في الإصدار 4.1.0 (الهاتف) و 2.0.0 (الساعة)

**تنبيهات الصلوات ووضع عدم الإزعاج (DND)**
- **إصلاح بقاء الهاتف في وضع عدم الإزعاج**: إصلاح جدولة منبه إنهاء الصمت التلقائي (`KIND_DND_OFF`) عند صدور إشعار الإقامة، أو عند ضبط مهلة الإقامة على `0` دقيقة، أو عند عبور العشاء منتصف الليل؛ مع منع الكتابة فوق وضع DND السابق للمستخدم، وحفظ الحالة بشكل متزامن (`commit`)، واستعادة الصمت فورًا عند تعطيل الخيار أو الضغط على «تم أداء الصلاة»، وتحديث حالة إذن DND فور العودة من إعدادات النظام.
- **إصلاح الوضع الصامت والاهتزاز فقط**: استدعاء `setSound(null, null)` صراحة على قنوات الإشعارات الصامتة والاهتزاز فقط لمنع صدور نغمة النظام الافتراضية.
- **شاشة التنبيه الكامل ومنبه الفجر**: تسجيل `PrayerAlertActivity` في الـ Manifest، ومنع تداخل صوت الإشعار مع المنبه، واحترام مدة الرنين المحددة (`maxDurationMinutes`)، وإبقاء الشاشة مضاءة على Android 8.1+، وإلغاء الإشعار فور الإغلاق.
- **استعادة المنبهات**: إعادة جدولة المناسبات الهجرية وتذكيرات الأذكار بعد إعادة التشغيل وتغيير التاريخ أو أذونات المنبهات الدقيقة، مع حماية ضد التنبيهات المكررة.

**البطارية والويدجيتس وبوصلة القبلة**
- **خفض استهلاك البطارية في الويدجيتس**: إيقاف الاستيقاظ الدقيقي الصارم أثناء إطفاء الشاشة، واستبدال كاش اليوم الواحد بكاش 3 أيام، وتخزين خطوط ويدجيت القفل مؤقتًا، وتخزين نتيجة `wallblur` على أندرويد 13+، وضبط `updatePeriodMillis="0"`، وقصر تحديث FaceWidget على أجهزة Samsung، وإصلاح النقر في ويدجيت التسبيح.
- **بوصلة القبلة والموقع**: إيقاف المستشعرات وحلقة الرسم في الخلفية (`ON_PAUSE`)، وإصلاح مؤشر تطابق القبلة على أجهزة `TYPE_ROTATION_VECTOR`، وتحسين دقة التقاط GPS دون إلغاء مبكر.

**ميزات أندرويد الأصلية وPredictive Back والواجهة**
- **Predictive Back Animations**: دعم حركة الرجوع التفاعلية في القائمة الجانبية (`OneUIDrawer`) وخطوات الإعداد الأولي (`Onboarding`) وتحسين الرجوع عند تعديل الويدجيتس.
- **تحسينات الواجهة والأداء**: تحديث عناوين الشريط السفلي والقائمة الجانبية وإعدادات الويدجيت فور تغيير اللغة، وإصلاح زر الرجوع وإمكانية الوصول في المسبحة، ومنع اعتبار صلوات اليوم المستقبلية فائتة في متتبع الصلوات، وإصلاح أيقونات ولون الحذف في القوائم، وتحسين تباين شريط التنقل وأداء التمويه الزجاجي (`Haze`) وتقليص حجم الحزمة (`isShrinkResources`).

**تطبيق الساعة 2.0.0 (Wear OS)**
- **مزامنة إعدادات الحساب كاملة**: مزامنة طريقة الحساب، ومذهب العصر، وقواعد خطوط العرض العالية، وتعديل الدقائق لكل صلاة، وتعديل التاريخ الهجري من الهاتف، مع زر «مزامنة الآن» الفوري وتحديث البلاطة تلقائيًا.
- **توفير البطارية وإصلاحات الساعة**: إلغاء الاستطلاع كل 5 دقائق للإضافات والاعتماد على منبهات حدود الصلاة الدقيقة (بما فيها `NextTimeComplication`)، وتحسين تردد البلاطة الذكي لـ `DynamicInstant`، وإصلاح لغة إشعار الأذان ومنع الاهتزاز المزدوج.

---

### What's New in Version 4.1.0 (Phone) & 2.0.0 (Watch)

**Prayer Alerts & Auto-DND**
- **Reliable Auto-DND restoration**: fixed `KIND_DND_OFF` being cancelled and pushed to tomorrow after Iqama fires, when Iqama gap is `0`, or across midnight; preserved original DND filter across duplicate calls; synchronous `commit()`; permission check before clearing state; `ON_RESUME` DND permission refresh in `PrayerAlertDialog`; immediate DND restore when disabling Auto-DND or tapping "Prayed".
- **Silent & Vibrate-Only channels**: explicitly sets `setSound(null, null)` so silent/vibrate-only channels never play the default notification sound.
- **Full-screen alerts & Fajr alarm**: declared `PrayerAlertActivity` in `AndroidManifest.xml`, eliminated double audio on Fajr alarm, honored `maxDurationMinutes`, added `FLAG_KEEP_SCREEN_ON` on API 27+, fixed MediaPlayer leak, and cancelled notification on dismiss.
- **Boot & exact-alarm recovery**: reschedules Hijri events and dhikr reminders on boot, date change, and exact-alarm permission changes, with 2s jitter protection and exception-safe `goAsync()`.

**Battery, Widgets & Qibla**
- **Widget battery optimizations**: batches minute ticks when screen is off, 3-day `timesCached`, cached LockWidget typefaces, cached `wallblur` fallback on Android 13+, `updatePeriodMillis="0"` on lock widgets, Samsung-only FaceWidget updates, and fixed Lock-screen Tasbeeh tap-to-increment.
- **Qibla & Location**: pauses 50Hz sensors and frame loop on `ON_PAUSE`, fixes green alignment on `TYPE_ROTATION_VECTOR` devices, respects `AppHaptics.enabled`, and fixes GPS `requestFix` race/timeout/coarse-fix abort.

**Native Android, Predictive Back & UI**
- **Predictive Back Animations**: added interactive `PredictiveBackHandler` to `OneUIDrawer` and `Onboarding`, and preserved predictive back-to-home when editing existing widgets.
- **Live language & UI polish**: live language updates for bottom tabs, drawer, and widget config; fixed `TasbeehScreen` back button & semantics, `PrayerTrackerScreen` future prayers of today, `OneUIMenuItem` icons & destructive styling, navigation bar contrast, `OneUIBottomBar` blur downsampling, and `isShrinkResources = true`.

**Watch App 2.0.0 (Wear OS)**
- **Full calculation sync**: syncs calculation method, Asr juristic choice, high-latitude rule, per-prayer minute adjustments, and Hijri offset from the phone, with forced manual "Sync now" and automatic Tile refresh.
- **Watch battery & polish**: removed 5-minute complication polling (`UPDATE_PERIOD_SECONDS = 0`) in favor of exact boundary alarms (including `NextTimeComplication`), optimized `PrayerTileService` freshness for `DynamicInstant`, fixed cold-wake Adhan locale, and removed double vibration.

---

## [Phone 4.0.1 / Watch 1.3.0] — 2026-12-06
- See [docs/RELEASE.md](docs/RELEASE.md) for the full 4.0.1 and 4.0 release history.
