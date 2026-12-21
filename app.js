/* Wathkkir landing — language switch, theme switch, feature stage, gallery, lightbox, reveal */
(function () {
  'use strict';

  var EN = {
    'brand': 'Wathkkir',
    'nav.features': 'Features',
    'nav.screens': 'Screens',
    'nav.watch': 'Watch',
    'nav.faq': 'FAQ',
    'nav.download': 'Download',

    'hero.eyebrow': 'Open-source Android app \u00b7 Version 4.2.1',
    'hero.title': 'Wathkkir',
    'hero.tag': 'Your prayers and your remembrance, through your day and your night.',
    'hero.sub': 'Accurate prayer times for where you are, adhan and iqama alerts for each prayer on its own, a Qibla compass, and an adhkar library with a prayer tracker. Fully Arabic-first, in eleven languages.',
    'hero.cta1': 'Download version 4.2.1',
    'hero.cta2': 'Code on GitHub',
    'hero.chip1': 'Open source',
    'hero.chip2': 'Phone and watch',
    'hero.chip3': '11 languages',
    'hero.chip4': 'Full RTL',
    'alt.hero': 'The prayer times screen in Wathkkir',

    'stat1': 'certified calculation methods',
    'stat2': 'adhan sounds',
    'stat3': 'interface languages',
    'stat4': 'phone and watch',

    'how.eyebrow': 'Getting started',
    'how.title': 'Three steps, then your prayer is on time',
    'how.s1t': 'Install the app',
    'how.s1d': 'Download the APK from the releases page and allow installing from outside the store.',
    'how.s2t': 'Set your location',
    'how.s2d': 'Automatic GPS, or pick your country and city, then the calculation method and juristic choice.',
    'how.s3t': 'Wathkkir keeps pace',
    'how.s3d': 'A bell for each prayer, an iqama reminder, and a compass that points to the Kaaba.',

    'feat.eyebrow': 'Features',
    'feat.title': 'Every tool your day needs',
    'feat.sub': 'Select any feature to preview its real screen straight from the app, not a mock-up.',

    'f1.t': 'Prayer times, calculated precisely',
    'f1.d': 'Eight certified calculation methods: Egyptian General Authority, Umm al-Qura, Muslim World League, ISNA, University of Karachi, Kuwait, Qatar, Dubai. Choose the Asr juristic method (Shafi\u2019i or Hanafi), high-latitude rules, and adjust any prayer by minutes.',
    'alt.f1': 'Prayer times',
    'f2.t': 'An alert for each prayer, on its own',
    'f2.d': 'An independent bell for every prayer, one-minute timing (at the adhan or before it), iqama reminders with per-prayer delays, and a separate sound per prayer from six built-in adhan voices or a tone from your device.',
    'alt.f2': 'Alert settings',
    'f3.t': 'Quiet between the adhan and the iqama',
    'f3.d': 'Do-Not-Disturb switches itself on between the adhan and the iqama, then everything returns as it was. Each prayer keeps its own settings panel.',
    'alt.f3': 'Alert times',
    'f4.t': 'A Qibla compass that follows your hand',
    'f4.d': 'A graduated dial that turns smoothly with the phone, a large degree readout with the direction name, a Kaaba marker that turns green within three degrees, and magnetic-declination correction for true north.',
    'alt.f4': 'Qibla compass',
    'f5.t': 'A complete adhkar library',
    'f5.d': 'Hisn al-Muslim in full, chapter by chapter, alongside the complete al-Adhkar al-Nawawiyya with its references, plus search, favourites, custom adhkar and daily streak statistics.',
    'alt.f5': 'Adhkar library',
    'f6.t': 'A tasbeeh counter with a target',
    'f6.d': 'Pick the count you are counting to, from 1 to 10,000. The app keeps your progress after it closes.',
    'alt.f6': 'Tasbeeh',
    'f7.t': 'A prayer tracker',
    'f7.d': 'Record what you prayed each day, move back through earlier days, and open the month grid from the calendar icon. The \u201cPrayed\u201d button in the notification records it directly.',
    'alt.f7': 'Prayer tracker',
    'f8.t': 'A Hijri date converter',
    'f8.d': 'One box with a switch between directions, Gregorian to Hijri or the reverse, following the Umm al-Qura calendar and showing the weekday.',
    'alt.f8': 'Date converter',

    'gal.eyebrow': 'Screens',
    'gal.title': 'See the app before you install it',
    'gal.sub': 'Pick a section, then tap any screen to enlarge it.',
    'tab.all': 'All',
    'tab.prayer': 'Prayer times',
    'tab.alerts': 'Alerts',
    'tab.adhkar': 'Adhkar',
    'tab.qibla': 'Qibla',
    'tab.settings': 'Settings',
    'tab.watch': 'Watch',

    'cap.prayer': 'Today\u2019s times and the next prayer',
    'cap.month': 'Month grid',
    'cap.reminders': 'The \u201cHave you prayed?\u201d card',
    'cap.converter': 'Date converter',
    'cap.alerts': 'Alert style',
    'cap.timepicker': 'Alert times',
    'cap.adhan': 'Adhan sounds',
    'cap.fajr': 'Fajr alarm',
    'cap.psound': 'A sound for each prayer',
    'cap.notif': '\u201cPrayed\u201d button in the notification',
    'cap.adhkar': 'Hisn al-Muslim',
    'cap.nawawi': 'al-Adhkar al-Nawawiyya',
    'cap.surah': 'A long surah with its name',
    'cap.tasbeeh': 'Tasbeeh target',
    'cap.qibla': 'Qibla compass',
    'cap.menu': 'One UI style menus',
    'cap.dialog': 'Dialogs',
    'cap.language': 'First run: language',
    'cap.calc': 'Calculation method',
    'cap.about': 'Suggestions in \u201cAbout the app\u201d',
    'cap.wtile': 'Watch tile',
    'cap.wmain': 'Main screen',
    'cap.wcount': 'Countdown complication',
    'cap.wqibla': 'Qibla on the wrist',
    'cap.wthemes': 'Theme colours',
    'cap.wfriday': 'Friday prayer times',

    'watch.eyebrow': 'Watch app',
    'watch.title': 'The times, on your wrist',
    'watch.sub': 'A separate app for Wear OS 3 and newer, syncing your location with the watch.',
    'watch.b1': 'The next prayer with the time remaining, plus the Hijri and Gregorian dates.',
    'watch.b2': 'A tile with a progress arc showing the run of time to the next prayer.',
    'watch.b3': 'Watch-face complications: a countdown, the next prayer time, either date or both.',
    'watch.b4': 'An adhan alert on the watch, a Qibla compass, and theme colours.',
    'watch.size': 'The watch file is 4.5 MB, separate from the phone file.',
    'alt.w1': 'Watch main screen',
    'alt.w2': 'Watch tile',
    'alt.w3': 'Countdown complication',

    'open.eyebrow': 'Open source',
    'open.title': 'The code is open, the review is open',
    'open.sub': 'Wathkkir is published openly on GitHub. Read the code, follow the releases, or build your own copy.',
    'open.cta': 'Open the repository',

    'langs.eyebrow': 'Languages',
    'langs.title': 'Eleven languages, an Arabic-first interface',
    'langs.sub': 'The app is designed right-to-left first, and the direction flips with the language.',

    'dl.eyebrow': 'Download',
    'dl.title': 'Version 4.2.1',
    'dl.published': 'Published 21 December 2026',
    'dl.phone': 'Phone app',
    'dl.phoneSize': '15.9 MB \u00b7 Android',
    'dl.watch': 'Watch app',
    'dl.watchSize': '4.5 MB \u00b7 Wear OS 3+',
    'dl.get': 'Download',
    'dl.installTitle': 'Before you install',
    'dl.installText': 'The app is not on Google Play, so you install it straight from the APK. Android asks once to allow installs from this source, then the file installs normally.',
    'dl.allReleases': 'All releases and notes on GitHub',

    'faq.eyebrow': 'FAQ',
    'faq.title': 'Frequently asked',
    'faq.q1': 'Is the app free?',
    'faq.a1': 'Yes. Wathkkir is open source, with every file published on GitHub.',
    'faq.q2': 'How do I install an APK?',
    'faq.a2': 'Download the file and open it from your file manager. Android asks once to allow installs from this source, then you tap install.',
    'faq.q3': 'What is the difference between the phone and watch files?',
    'faq.a3': 'Each release ships two separate files: one for the phone, one for Wear OS 3 and newer watches. The watch syncs your location from the phone.',
    'faq.q4': 'How do I choose a calculation method?',
    'faq.a4': 'Settings, then Location and times: pick one of eight certified methods, choose the Asr juristic method (Shafi\u2019i or Hanafi), and adjust any prayer by minutes.',
    'faq.q5': 'How do I follow updates?',
    'faq.a5': 'Every release is published with detailed notes on the GitHub releases page, with the phone and watch files attached.',

    'foot.tag': 'Your prayers and your remembrance, through your day and your night',
    'foot.releases': 'Releases',
    'foot.license': 'Open source',
    'foot.credit': 'City data from GeoNames under CC BY 4.0 \u00b7 Built by Mohamed Elnaggar'
  };

  var AR_DIGITS = '٠١٢٣٤٥٦٧٨٩';
  var arText = new Map();
  var numOrig = new Map();
  var current = 'ar';
  var activeFeatureIndex = 0;

  function toLatin(s) {
    return s.replace(/[٠-٩]/g, function (d) { return String(AR_DIGITS.indexOf(d)); });
  }
  function toArabic(s) {
    return s.replace(/[0-9]/g, function (d) { return AR_DIGITS[+d]; });
  }
  function pad2(n) {
    var s = n < 10 ? '0' + n : String(n);
    return current === 'en' ? s : toArabic(s);
  }

  /* Language */
  function initLang() {
    document.querySelectorAll('[data-i18n]').forEach(function (el) {
      arText.set(el, el.textContent);
    });
    document.querySelectorAll('.num').forEach(function (el) {
      numOrig.set(el, el.textContent);
    });

    var saved = null;
    try { saved = localStorage.getItem('wathkkir-lang'); } catch (e) {}
    var q = new URLSearchParams(location.search).get('lang');
    var start = (q === 'en' || q === 'ar') ? q : (saved === 'en' || saved === 'ar' ? saved : 'ar');
    setLang(start, true);

    var langBtn = document.getElementById('langBtn');
    if (langBtn) langBtn.addEventListener('click', function () {
      setLang(current === 'ar' ? 'en' : 'ar', false);
    });
  }

  function setLang(lang, initial) {
    current = lang;
    var en = lang === 'en';

    document.documentElement.lang = lang;
    document.documentElement.dir = en ? 'ltr' : 'rtl';

    document.querySelectorAll('[data-i18n]').forEach(function (el) {
      var key = el.getAttribute('data-i18n');
      var value = en ? EN[key] : arText.get(el);
      if (value != null) el.textContent = value;
    });

    document.querySelectorAll('[data-i18n-attr]').forEach(function (el) {
      var spec = el.getAttribute('data-i18n-attr');
      var idx = spec.indexOf(':');
      var attr = spec.slice(0, idx), key = spec.slice(idx + 1);
      if (!el.dataset['orig' + attr]) el.dataset['orig' + attr] = el.getAttribute(attr) || '';
      if (en && EN[key]) el.setAttribute(attr, EN[key]);
      else el.setAttribute(attr, el.dataset['orig' + attr]);
    });

    document.querySelectorAll('.num').forEach(function (el) {
      var orig = numOrig.get(el);
      if (orig == null) return;
      el.textContent = en ? toLatin(orig) : orig;
    });

    updateStageCounter();
    var stageImg = document.getElementById('stageImg');
    if (stageImg && stageItems[activeFeatureIndex]) {
      var h3 = stageItems[activeFeatureIndex].querySelector('h3');
      if (h3) stageImg.alt = h3.textContent;
    }

    var themeBtn = document.getElementById('themeBtn');
    if (themeBtn) {
      var tLabel = en ? 'Toggle theme' : 'تبديل المظهر';
      themeBtn.setAttribute('aria-label', tLabel);
      themeBtn.setAttribute('title', tLabel);
    }
    var stagePrev = document.getElementById('stagePrev');
    var stageNext = document.getElementById('stageNext');
    if (stagePrev) stagePrev.setAttribute('aria-label', en ? 'Previous feature' : 'الميزة السابقة');
    if (stageNext) stageNext.setAttribute('aria-label', en ? 'Next feature' : 'الميزة التالية');

    document.title = en
      ? 'Wathkkir \u2014 Prayer times and adhkar'
      : 'وذكّر — مواقيت الصلاة والأذكار';

    var desc = document.querySelector('meta[name="description"]');
    if (desc) desc.setAttribute('content', en
      ? 'Wathkkir: an open-source Android app for prayer times and adhkar. Accurate times with eight calculation methods, per-prayer adhan and iqama alerts, a Qibla compass and an adhkar library. Phone and watch.'
      : 'وذكّر: تطبيق أندرويد مفتوح المصدر لمواقيت الصلاة والأذكار. مواقيت دقيقة بثماني طرق حساب، تنبيهات أذان وإقامة لكل صلاة، بوصلة قبلة، ومكتبة أذكار. هاتف وساعة.');

    var langBtn = document.getElementById('langBtn');
    if (langBtn) {
      langBtn.textContent = en ? 'ع' : 'EN';
      langBtn.setAttribute('aria-label', en ? 'التبديل إلى العربية' : 'Switch to English');
    }

    try { localStorage.setItem('wathkkir-lang', lang); } catch (e) {}

    if (!initial) {
      var url = new URL(location.href);
      if (en) url.searchParams.set('lang', 'en');
      else url.searchParams.delete('lang');
      history.replaceState(null, '', url.toString());
    }

    var lb = document.getElementById('lightbox');
    if (lb && lb.open) lb.close();
  }

  /* Theme (Dark Sanctuary / Warm Alabaster) */
  function initTheme() {
    var saved = null;
    try { saved = localStorage.getItem('wathkkir-theme'); } catch (e) {}
    applyTheme(saved === 'light' ? 'light' : 'dark');

    var btn = document.getElementById('themeBtn');
    if (btn) btn.addEventListener('click', function () {
      var next = document.documentElement.getAttribute('data-theme') === 'light' ? 'dark' : 'light';
      applyTheme(next);
      try { localStorage.setItem('wathkkir-theme', next); } catch (e) {}
    });
  }

  function applyTheme(theme) {
    document.documentElement.setAttribute('data-theme', theme);
    var sun = document.getElementById('themeIconSun');
    var moon = document.getElementById('themeIconMoon');
    if (sun && moon) {
      sun.hidden = theme === 'light';
      moon.hidden = theme !== 'light';
    }
    var meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', theme === 'light' ? '#F7F5F0' : '#090C0E');
  }

  /* Mobile Nav */
  function initMobileNav() {
    var btn = document.getElementById('menuBtn');
    var drawer = document.getElementById('mobileNav');
    if (!btn || !drawer) return;

    function close() {
      drawer.classList.remove('is-open');
      btn.setAttribute('aria-expanded', 'false');
    }

    btn.addEventListener('click', function () {
      var open = drawer.classList.toggle('is-open');
      btn.setAttribute('aria-expanded', open ? 'true' : 'false');
    });

    drawer.querySelectorAll('a').forEach(function (a) {
      a.addEventListener('click', close);
    });
  }

  /* Interactive Feature Stage */
  var stageItems = [];
  function updateStageCounter() {
    var counter = document.getElementById('stageCounter');
    if (counter && stageItems.length) {
      counter.textContent = pad2(activeFeatureIndex + 1) + ' / ' + pad2(stageItems.length);
    }
  }

  function initFeatureStage() {
    stageItems = Array.prototype.slice.call(document.querySelectorAll('#featureNav .feat-item'));
    var stageImg = document.getElementById('stageImg');
    var prevBtn = document.getElementById('stagePrev');
    var nextBtn = document.getElementById('stageNext');
    if (!stageItems.length || !stageImg) return;

    var swapTimer = null;

    function activate(idx) {
      idx = (idx + stageItems.length) % stageItems.length;
      activeFeatureIndex = idx;

      stageItems.forEach(function (item, i) {
        var on = i === idx;
        item.classList.toggle('is-active', on);
        item.setAttribute('aria-selected', on ? 'true' : 'false');
      });

      var active = stageItems[idx];
      var src = active.getAttribute('data-shot');
      var titleEl = active.querySelector('h3');

      if (src && stageImg.getAttribute('src') !== src) {
        clearTimeout(swapTimer);
        stageImg.classList.add('is-swapping');
        swapTimer = setTimeout(function () {
          stageImg.src = src;
          stageImg.alt = titleEl ? titleEl.textContent : '';
          stageImg.classList.remove('is-swapping');
        }, 140);
      }

      updateStageCounter();
    }

    stageItems.forEach(function (item, i) {
      item.addEventListener('click', function () {
        activate(i);
      });
    });

    if (prevBtn) prevBtn.addEventListener('click', function () { activate(activeFeatureIndex - 1); });
    if (nextBtn) nextBtn.addEventListener('click', function () { activate(activeFeatureIndex + 1); });

    updateStageCounter();
  }

  /* Gallery Filter */
  function initGallery() {
    var tabs = Array.prototype.slice.call(document.querySelectorAll('.tab'));
    var shots = Array.prototype.slice.call(document.querySelectorAll('.shot'));
    tabs.forEach(function (tab) {
      tab.addEventListener('click', function () {
        var cat = tab.getAttribute('data-cat');
        tabs.forEach(function (t) {
          var on = t === tab;
          t.classList.toggle('is-on', on);
          t.setAttribute('aria-selected', on ? 'true' : 'false');
        });
        shots.forEach(function (s) {
          var show = cat === 'all' || s.getAttribute('data-cat') === cat;
          s.classList.toggle('hide', !show);
        });
      });
    });
  }

  /* Pro Lightbox with Prev / Next & Keyboard Support */
  function initLightbox() {
    var dlg = document.getElementById('lightbox');
    var img = document.getElementById('lbImg');
    var cap = document.getElementById('lbCap');
    var close = document.getElementById('lbClose');
    var prev = document.getElementById('lbPrev');
    var next = document.getElementById('lbNext');
    if (!dlg || !img) return;

    var visibleShots = [];
    var currentIndex = 0;

    function showAt(idx) {
      if (!visibleShots.length) return;
      currentIndex = (idx + visibleShots.length) % visibleShots.length;
      var shot = visibleShots[currentIndex];
      var src = shot.getAttribute('data-full');
      var label = shot.querySelector('span');
      img.src = src;
      img.alt = label ? label.textContent : '';
      img.classList.toggle('is-watch', shot.getAttribute('data-cat') === 'watch');
      cap.textContent = label ? label.textContent : '';
    }

    document.querySelectorAll('.shot').forEach(function (shot) {
      shot.addEventListener('click', function () {
        visibleShots = Array.prototype.slice.call(document.querySelectorAll('.shot:not(.hide)'));
        var idx = visibleShots.indexOf(shot);
        showAt(idx >= 0 ? idx : 0);
        if (typeof dlg.showModal === 'function') dlg.showModal();
        else dlg.setAttribute('open', '');
      });
    });

    if (prev) prev.addEventListener('click', function () { showAt(currentIndex - 1); });
    if (next) next.addEventListener('click', function () { showAt(currentIndex + 1); });
    if (close) close.addEventListener('click', function () { dlg.close(); });

    dlg.addEventListener('click', function (e) {
      if (e.target === dlg) dlg.close();
    });

    document.addEventListener('keydown', function (e) {
      if (!dlg.open) return;
      if (e.key === 'ArrowRight') showAt(current === 'ar' ? currentIndex - 1 : currentIndex + 1);
      else if (e.key === 'ArrowLeft') showAt(current === 'ar' ? currentIndex + 1 : currentIndex - 1);
    });
  }

  /* Reveal on Scroll */
  var revealEls = [];
  function checkReveal() {
    var vh = window.innerHeight || 800;
    for (var i = revealEls.length - 1; i >= 0; i--) {
      var el = revealEls[i];
      if (el.getBoundingClientRect().top < vh * 0.94) {
        el.classList.add('in');
        revealEls.splice(i, 1);
      }
    }
  }
  function initReveal() {
    document.documentElement.classList.add('js');
    revealEls = Array.prototype.slice.call(document.querySelectorAll('.reveal'));
    checkReveal();
    window.addEventListener('scroll', checkReveal, { passive: true });
    window.addEventListener('resize', checkReveal);
    setTimeout(checkReveal, 300);
  }

  /* Scroll Chrome */
  function initScroll() {
    var bar = document.getElementById('progress');
    var nav = document.getElementById('nav');
    function onScroll() {
      var h = document.documentElement;
      var max = h.scrollHeight - h.clientHeight;
      var pct = max > 0 ? (h.scrollTop / max) * 100 : 0;
      if (bar) bar.style.width = pct.toFixed(2) + '%';
      if (nav) nav.classList.toggle('solid', h.scrollTop > 16);
    }
    window.addEventListener('scroll', onScroll, { passive: true });
    onScroll();
  }

  function applyReleaseData(data) {
    if (!data || !data.phone || !data.phone.version) return;
    var pv = data.phone.version;
    var pm = data.phone.sizeMb || '13.7';
    var arValues = {
      'hero.eyebrow': 'Open-source Android app \u00b7 Version 4.2.1' + pv,
      'hero.cta1': 'Download version 4.2.1' + pv,
      'dl.title': 'Version 4.2.1' + pv,
      'dl.published': data.publishedAr || '',
      'dl.phoneSize': pm + ' ميجابايت · أندرويد'
    };
    EN['hero.eyebrow'] = 'Open-source Android app \u00b7 Version ' + pv;
    EN['hero.cta1'] = 'Download version ' + pv;
    EN['dl.title'] = 'Version ' + pv;
    if (data.publishedEn) EN['dl.published'] = data.publishedEn;
    EN['dl.phoneSize'] = pm + ' MB \u00b7 Android';

    if (data.watch && data.watch.sizeMb) {
      var wm = data.watch.sizeMb;
      arValues['dl.watchSize'] = wm + ' ميجابايت · Wear OS 3+';
      arValues['watch.size'] = 'ملف الساعة ' + wm + ' ميجابايت، منفصل عن ملف الهاتف.';
      EN['dl.watchSize'] = wm + ' MB \u00b7 Wear OS 3+';
      EN['watch.size'] = 'The watch file is ' + wm + ' MB, separate from the phone file.';
    }

    Object.keys(arValues).forEach(function (key) {
      if (!arValues[key]) return;
      document.querySelectorAll('[data-i18n="' + key + '"]').forEach(function (el) {
        arText.set(el, arValues[key]);
        el.textContent = current === 'en' ? EN[key] : arValues[key];
      });
    });

    var tagEl = document.getElementById('releaseTag');
    if (tagEl && data.tag) tagEl.textContent = data.tag;
    var dlPhone = document.getElementById('dlPhone');
    if (dlPhone) {
      if (data.phone.url) dlPhone.href = data.phone.url;
      var pb = dlPhone.querySelector('b');
      if (pb && data.phone.name) pb.textContent = data.phone.name;
    }
    var dlWatch = document.getElementById('dlWatch');
    if (dlWatch && data.watch) {
      if (data.watch.url) dlWatch.href = data.watch.url;
      var wb = dlWatch.querySelector('b');
      if (wb && data.watch.name) wb.textContent = data.watch.name;
    }
    var relLink = document.getElementById('allReleasesLink');
    if (relLink && data.releaseUrl) relLink.href = data.releaseUrl;
  }

  function formatGithubRelease(rel) {
    if (!rel || !rel.assets) return null;
    var phone = rel.assets.find(function (a) { return /^Wathkkir-phone-.+\.apk$/.test(a.name); });
    if (!phone) return null;
    var watch = rel.assets.find(function (a) { return /^Wathkkir-watch-.+\.apk$/.test(a.name); });
    var pv = phone.name.replace(/^Wathkkir-phone-/, '').replace(/\.apk$/, '');
    var dt = new Date(rel.published_at || rel.created_at || Date.now());
    var arM = ['يناير','فبراير','مارس','أبريل','مايو','يونيو','يوليو','أغسطس','سبتمبر','أكتوبر','نوفمبر','ديسمبر'];
    var enM = ['January','February','March','April','May','June','July','August','September','October','November','December'];
    return {
      tag: rel.tag_name,
      releaseUrl: rel.html_url,
      publishedAr: 'نُشر في ' + dt.getUTCDate() + ' ' + arM[dt.getUTCMonth()] + ' ' + dt.getUTCFullYear(),
      publishedEn: 'Published ' + dt.getUTCDate() + ' ' + enM[dt.getUTCMonth()] + ' ' + dt.getUTCFullYear(),
      phone: { version: pv, name: phone.name, url: phone.browser_download_url, sizeMb: (phone.size / 1000000).toFixed(1) },
      watch: watch ? {
        version: watch.name.replace(/^Wathkkir-watch-/, '').replace(/\.apk$/, ''),
        name: watch.name, url: watch.browser_download_url, sizeMb: (watch.size / 1000000).toFixed(1)
      } : null
    };
  }

  function syncLatestRelease() {
    if (typeof fetch !== 'function') return;
    fetch('release.json', { cache: 'no-store' })
      .then(function (r) { return r.ok ? r.json() : Promise.reject(); })
      .then(applyReleaseData)
      .catch(function () {
        return fetch('https://api.github.com/repos/Star-Dust-0/Wathkkir/releases/latest')
          .then(function (r) { return r.ok ? r.json() : null; })
          .then(function (rel) { var d = formatGithubRelease(rel); if (d) applyReleaseData(d); })
          .catch(function () {});
      });
  }

  function boot() {
    initTheme();
    initLang();
    syncLatestRelease();
    initMobileNav();
    initFeatureStage();
    initGallery();
    initLightbox();
    initReveal();
    initScroll();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', boot);
  } else {
    boot();
  }
})();
