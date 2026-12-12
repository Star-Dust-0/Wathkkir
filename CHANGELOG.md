# Changelog — سجل التغييرات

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
