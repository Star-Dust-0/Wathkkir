# Changelog — سجل التغييرات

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
