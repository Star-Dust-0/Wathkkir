package com.example.ui.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.LocaleListCompat
import androidx.core.text.BidiFormatter
import com.example.R
import java.util.Locale

/** Supported UI languages. Azkar/Hisn content stays Arabic; this translates UI chrome only. */
enum class Lang(val code: String, val nativeName: String, val rtl: Boolean) {
    AR("ar", "العربية", true),
    EN("en", "English", false),
    FR("fr", "Français", false),
    DE("de", "Deutsch", false),
    ES("es", "Español", false),
    IT("it", "Italiano", false),
    TR("tr", "Türkçe", false),
    UR("ur", "اردو", true),
    ID("id", "Indonesia", false),
    RU("ru", "Русский", false),
    PT("pt", "Português", false);

    companion object {
        fun fromCode(code: String?): Lang = when (code?.lowercase(Locale.ROOT)) {
            "in", "id" -> ID
            else -> entries.firstOrNull { it.code == code } ?: AR
        }
    }
}

/** String keys backed directly by Android string resources (values-<lang>/strings.xml). */
enum class S(@StringRes val resId: Int) {
    PrayerTab(R.string.s_prayer_tab),
    AzkarTab(R.string.s_azkar_tab),
    HisnTab(R.string.s_hisn_tab),
    FajrTab(R.string.s_fajr_tab),
    TasbeehTab(R.string.s_tasbeeh_tab),
    Favorites(R.string.s_favorites),
    Reminders(R.string.s_reminders),
    Stats(R.string.s_stats),
    Tags(R.string.s_tags),
    Settings(R.string.s_settings),
    About(R.string.s_about),
    More(R.string.s_more),
    Menu(R.string.s_menu),
    AddDhikr(R.string.s_add_dhikr),
    SearchAzkar(R.string.s_search_azkar),
    All(R.string.s_all),
    NoAzkar(R.string.s_no_azkar),
    NoAzkarUnderTag(R.string.s_no_azkar_under_tag),
    NoResultsQuery(R.string.s_no_results_query),
    Options(R.string.s_options),
    EditDhikrTags(R.string.s_edit_dhikr_tags),
    ReminderTimes(R.string.s_reminder_times),
    Delete(R.string.s_delete),
    NoActiveReminders(R.string.s_no_active_reminders),
    Today(R.string.s_today),
    ThisWeek(R.string.s_this_week),
    DayStreak(R.string.s_day_streak),
    CurrentReminder(R.string.s_current_reminder),
    NextReminder(R.string.s_next_reminder),
    NoActiveAzkar(R.string.s_no_active_azkar),
    Shortcuts(R.string.s_shortcuts),
    TasbeehCounter(R.string.s_tasbeeh_counter),
    HisnSubtitle(R.string.s_hisn_subtitle),
    FavSubtitle(R.string.s_fav_subtitle),
    ReadDone(R.string.s_read_done),
    TotalSuffix(R.string.s_total_suffix),
    NoReadsYet(R.string.s_no_reads_yet),
    DhikrIdFmt(R.string.s_dhikr_id_fmt),
    Periods(R.string.s_periods),
    Week(R.string.s_week),
    Month(R.string.s_month),
    KeepGoing(R.string.s_keep_going),
    TotalReads(R.string.s_total_reads),
    SinceStart(R.string.s_since_start),
    RecentReads(R.string.s_recent_reads),
    RemindersSubtitle(R.string.s_reminders_subtitle),
    StatsSubtitle(R.string.s_stats_subtitle),
    TagsSubtitle(R.string.s_tags_subtitle),
    FajrAlarm(R.string.s_fajr_alarm),
    ByLocation(R.string.s_by_location),
    SettingsSubtitle(R.string.s_settings_subtitle),
    AboutSubtitle(R.string.s_about_subtitle),
    DeleteTag(R.string.s_delete_tag),
    DeleteTagMsg(R.string.s_delete_tag_msg),
    AddTag(R.string.s_add_tag),
    NoTags(R.string.s_no_tags),
    Edit(R.string.s_edit),
    NewTag(R.string.s_new_tag),
    EditTag(R.string.s_edit_tag),
    TagName(R.string.s_tag_name),
    Color(R.string.s_color),
    TasbeehaFmt(R.string.s_tasbeeha_fmt),
    TapToCount(R.string.s_tap_to_count),
    ResetCounter(R.string.s_reset_counter),
    ActiveOfTotalFmt(R.string.s_active_of_total_fmt),
    NoReminders(R.string.s_no_reminders),
    NoFavorites(R.string.s_no_favorites),
    Light(R.string.s_light),
    Dark(R.string.s_dark),
    SystemAuto(R.string.s_system_auto),
    LockWidgets(R.string.s_lock_widgets),
    LockWidgetsToast(R.string.s_lock_widgets_toast),
    OpenEditor(R.string.s_open_editor),
    Close(R.string.s_close),
    LockWidgetsDesc(R.string.s_lock_widgets_desc),
    LockWidgetsSteps(R.string.s_lock_widgets_steps),
    LockWidgetsHint(R.string.s_lock_widgets_hint),
    ChangeLocation(R.string.s_change_location),
    LocationSubtitle(R.string.s_location_subtitle),
    FajrAlarmSubtitle(R.string.s_fajr_alarm_subtitle),
    LockScreenSection(R.string.s_lock_screen_section),
    LockWidgetsRowSub(R.string.s_lock_widgets_row_sub),
    Notifications(R.string.s_notifications),
    NotifSound(R.string.s_notif_sound),
    Default(R.string.s_default),
    Vibration(R.string.s_vibration),
    Appearance(R.string.s_appearance),
    AppFont(R.string.s_app_font),
    Language(R.string.s_language),
    NewDhikr(R.string.s_new_dhikr),
    EditDhikr(R.string.s_edit_dhikr),
    TitleLabel(R.string.s_title_label),
    DhikrText(R.string.s_dhikr_text),
    Cancel(R.string.s_cancel),
    Add(R.string.s_add),
    AddReminderTime(R.string.s_add_reminder_time),
    RepeatReminder(R.string.s_repeat_reminder),
    ReminderTime(R.string.s_reminder_time),
    Save(R.string.s_save),
    Apply(R.string.s_apply),
    ChaptersFmt(R.string.s_chapters_fmt),
    SearchHisn(R.string.s_search_hisn),
    SearchNawawi(R.string.s_search_nawawi),
    NoFavChapters(R.string.s_no_fav_chapters),
    NoResults(R.string.s_no_results),
    ReadTodaySuffix(R.string.s_read_today_suffix),
    AddToMyAzkar(R.string.s_add_to_my_azkar),
    AddedToMyAzkar(R.string.s_added_to_my_azkar),
    Done(R.string.s_done),
    Tagline(R.string.s_tagline),
    Version(R.string.s_version),
    Developer(R.string.s_developer),
    DevName(R.string.s_dev_name),
    HisnCredit(R.string.s_hisn_credit),
    InstinctCredit(R.string.s_instinct_credit),
    Dua(R.string.s_dua),
    Font(R.string.s_font),
    FontLight(R.string.s_font_light),
    FontBold(R.string.s_font_bold),
    FontSystem(R.string.s_font_system),
    FontCairo(R.string.s_font_cairo),
    FontNaskh(R.string.s_font_naskh),
    FontAmiri(R.string.s_font_amiri),
    EditCityName(R.string.s_edit_city_name),
    ResetCityNameAuto(R.string.s_reset_city_name_auto),
    FontRuqaa(R.string.s_font_ruqaa),
    Back(R.string.s_back),
    LocCalcTitle(R.string.s_loc_calc_title),
    LocCalcSubtitle(R.string.s_loc_calc_subtitle),
    LocSection(R.string.s_loc_section),
    CalcSection(R.string.s_calc_section),
    AsrJuristic(R.string.s_asr_juristic),
    AsrShafii(R.string.s_asr_shafii),
    AsrHanafi(R.string.s_asr_hanafi),
    HighLatRule(R.string.s_high_lat_rule),
    HighLatNone(R.string.s_high_lat_none),
    HighLatMiddle(R.string.s_high_lat_middle),
    HighLatSeventh(R.string.s_high_lat_seventh),
    HighLatAngle(R.string.s_high_lat_angle),
    AdjSection(R.string.s_adj_section),
    AdjNote(R.string.s_adj_note),
    AdjHijri(R.string.s_adj_hijri),
    AdjMinShort(R.string.s_adj_min_short),
    AdjDayShort(R.string.s_adj_day_short),
    WidgetTapTitle(R.string.s_widget_tap_title),
    WidgetTapOpenApp(R.string.s_widget_tap_open_app),
    WidgetTapNothing(R.string.s_widget_tap_nothing),
    WidgetTapRefresh(R.string.s_widget_tap_refresh),
    WidgetTapTracker(R.string.s_widget_tap_tracker),
    PrayerFajr(R.string.s_prayer_fajr),
    PrayerShuruq(R.string.s_prayer_shuruq),
    PrayerDhuhr(R.string.s_prayer_dhuhr),
    PrayerJumuah(R.string.s_prayer_jumuah),
    PrayerAsr(R.string.s_prayer_asr),
    PrayerMaghrib(R.string.s_prayer_maghrib),
    PrayerIsha(R.string.s_prayer_isha),
    PrayerTimes(R.string.s_prayer_times),
    NextPrayer(R.string.s_next_prayer),
    AmMarker(R.string.s_am_marker),
    PmMarker(R.string.s_pm_marker),
    PickCountryCity(R.string.s_pick_country_city),
    SearchCityHint(R.string.s_search_city_hint),
    NoSearchResults(R.string.s_no_search_results),
    FajrPrayer(R.string.s_fajr_prayer),
    FajrNow(R.string.s_fajr_now),
    Snooze(R.string.s_snooze),
    StopAlarm(R.string.s_stop_alarm),
    ChooseSnooze(R.string.s_choose_snooze),
    MinutesShortFmt(R.string.s_minutes_short_fmt),
    ColorWhite(R.string.s_color_white),
    Auto(R.string.s_auto),
    ColorBlack(R.string.s_color_black),
    BgGlass(R.string.s_bg_glass),
    BgWallBlur(R.string.s_bg_wall_blur),
    ColorGray(R.string.s_color_gray),
    ColorBlue(R.string.s_color_blue),
    ColorGreen(R.string.s_color_green),
    ColorPurple(R.string.s_color_purple),
    ColorAmber(R.string.s_color_amber),
    ColorBlueDark(R.string.s_color_blue_dark),
    ColorYellow(R.string.s_color_yellow),
    ColorTurquoise(R.string.s_color_turquoise),
    WidgetAccent(R.string.s_widget_accent),
    ColorGreenDark(R.string.s_color_green_dark),
    WidgetSettings(R.string.s_widget_settings),
    BarColor(R.string.s_bar_color),
    BgColor(R.string.s_bg_color),
    WidgetPattern(R.string.s_widget_pattern),
    NoPattern(R.string.s_no_pattern),
    PickRingtone(R.string.s_pick_ringtone),
    LocationMethod(R.string.s_location_method),
    CurrentLocation(R.string.s_current_location),
    AutoUpdateFajr(R.string.s_auto_update_fajr),
    PickCitySub(R.string.s_pick_city_sub),
    CurrentCity(R.string.s_current_city),
    CustomLocationNameHint(R.string.s_custom_location_name_hint),
    ChangeCity(R.string.s_change_city),
    NoLocPermission(R.string.s_no_loc_permission),
    GpsOff(R.string.s_gps_off),
    CalcMethod(R.string.s_calc_method),
    SelectedCalcMethod(R.string.s_selected_calc_method),
    Change(R.string.s_change),
    UpdatingTime(R.string.s_updating_time),
    UpdateFajrNow(R.string.s_update_fajr_now),
    AlarmToneSection(R.string.s_alarm_tone_section),
    SelectedTone(R.string.s_selected_tone),
    SystemTones(R.string.s_system_tones),
    AudioFile(R.string.s_audio_file),
    ExtraSettings(R.string.s_extra_settings),
    VibrateDuringAlarm(R.string.s_vibrate_during_alarm),
    NextFajrAt(R.string.s_next_fajr_at),
    AlarmOnDesc(R.string.s_alarm_on_desc),
    AlarmOffDesc(R.string.s_alarm_off_desc),
    PickCalcMethod(R.string.s_pick_calc_method),
    NotifReminder(R.string.s_notif_reminder),
    NotifReadDone(R.string.s_notif_read_done),
    NotifRemindLater(R.string.s_notif_remind_later),
    NotifOpenApp(R.string.s_notif_open_app),
    NotifChannelAzkar(R.string.s_notif_channel_azkar),
    NotifChannelFajr(R.string.s_notif_channel_fajr),
    TodayAt(R.string.s_today_at),
    TomorrowAt(R.string.s_tomorrow_at),
    DefaultAlarmTone(R.string.s_default_alarm_tone),
    QiblaTitle(R.string.s_qibla_title),
    QiblaNorthFmt(R.string.s_qibla_north_fmt),
    QiblaSetLocation(R.string.s_qibla_set_location),
    QiblaNoSensor(R.string.s_qibla_no_sensor),
    QiblaCalibrate(R.string.s_qibla_calibrate),
    QiblaAligned(R.string.s_qibla_aligned),
    QiblaCityFmt(R.string.s_qibla_city_fmt),
    DirN(R.string.s_dir_n),
    DirNE(R.string.s_dir_ne),
    DirE(R.string.s_dir_e),
    DirSE(R.string.s_dir_se),
    DirS(R.string.s_dir_s),
    DirSW(R.string.s_dir_sw),
    DirW(R.string.s_dir_w),
    DirNW(R.string.s_dir_nw),
    CalendarTab(R.string.s_calendar_tab),
    CalEvents(R.string.s_cal_events),
    CalNoEvents(R.string.s_cal_no_events),
    CalMonthEvents(R.string.s_cal_month_events),
    CalReminderOn(R.string.s_cal_reminder_on),
    CalReminderOff(R.string.s_cal_reminder_off),
    WdSun(R.string.s_wd_sun),
    WdMon(R.string.s_wd_mon),
    WdTue(R.string.s_wd_tue),
    WdWed(R.string.s_wd_wed),
    WdThu(R.string.s_wd_thu),
    WdFri(R.string.s_wd_fri),
    WdSat(R.string.s_wd_sat),
    AutoDnd(R.string.s_auto_dnd),
    AutoDndSub(R.string.s_auto_dnd_sub),
    OptTimesTitle(R.string.s_opt_times_title),
    OptTimesSub(R.string.s_opt_times_sub),
    Imsak(R.string.s_imsak),
    Duha(R.string.s_duha),
    Midnight(R.string.s_midnight),
    Qiyam(R.string.s_qiyam),
    HijriConvTitle(R.string.s_hijri_conv_title),
    HijriConvSub(R.string.s_hijri_conv_sub),
    GregToHijri(R.string.s_greg_to_hijri),
    HijriToGreg(R.string.s_hijri_to_greg),
    DayLabel(R.string.s_day_label),
    MonthLabel(R.string.s_month_label),
    YearLabel(R.string.s_year_label),
    AlertTiming(R.string.s_alert_timing),
    AtAdhanTime(R.string.s_at_adhan_time),
    AtAdhanRow(R.string.s_at_adhan_row),
    AtAdhanRowSub(R.string.s_at_adhan_row_sub),
    BeforeAdhanRow(R.string.s_before_adhan_row),
    BeforeAdhanHelper(R.string.s_before_adhan_helper),
    MinBeforeFmt(R.string.s_min_before_fmt),
    AdhanReminder(R.string.s_adhan_reminder),
    IqamaReminder(R.string.s_iqama_reminder),
    IqamaReminderSub(R.string.s_iqama_reminder_sub),
    PrayerNowFmt(R.string.s_prayer_now_fmt),
    PrayerApproachingFmt(R.string.s_prayer_approaching_fmt),
    ShuruqNow(R.string.s_shuruq_now),
    ShuruqApproaching(R.string.s_shuruq_approaching),
    BgFrosted(R.string.s_bg_frosted),
    NeedsFilesPerm(R.string.s_needs_files_perm),
    PermLocTitle(R.string.s_perm_loc_title),
    PermLocBody(R.string.s_perm_loc_body),
    PermFilesTitle(R.string.s_perm_files_title),
    PermFilesBody(R.string.s_perm_files_body),
    PermAllow(R.string.s_perm_allow),
    PermNotNow(R.string.s_perm_not_now),
    PermOpenSettings(R.string.s_perm_open_settings),
    IqamaNowFmt(R.string.s_iqama_now_fmt),
    SharedAlertSettings(R.string.s_shared_alert_settings),
    FajrAlarmOn(R.string.s_fajr_alarm_on),
    AlarmEnabledSub(R.string.s_alarm_enabled_sub),
    AlarmDisabledSub(R.string.s_alarm_disabled_sub),
    AlarmVolume(R.string.s_alarm_volume),
    SnoozeDuration(R.string.s_snooze_duration),
    AlertMode(R.string.s_alert_mode),
    AlertModeNotif(R.string.s_alert_mode_notif),
    AlertModeAlarm(R.string.s_alert_mode_alarm),
    AdhanAlertType(R.string.s_adhan_alert_type),
    AlertTypeNotification(R.string.s_alert_type_notification),
    AlertTypeFullScreen(R.string.s_alert_type_full_screen),
    ExactAlarmDeniedTitle(R.string.s_exact_alarm_denied_title),
    ExactAlarmDeniedBody(R.string.s_exact_alarm_denied_body),
    HisnLibraryNawawi(R.string.s_hisn_library_nawawi),
    TasbeehCustomTarget(R.string.s_tasbeeh_custom_target),
    TasbeehTargetTitle(R.string.s_tasbeeh_target_title),
    TasbeehTargetHint(R.string.s_tasbeeh_target_hint),
    TasbeehTargetRange(R.string.s_tasbeeh_target_range),
    AdhanSoundTitle(R.string.s_adhan_sound_title),
    AdhanSoundNote(R.string.s_adhan_sound_note),
    AdhanDefaultBadge(R.string.s_adhan_default_badge),
    AdhanTakbirOnly(R.string.s_adhan_takbir_only),
    AdhanAddCustom(R.string.s_adhan_add_custom),
    AdhanCustomSub(R.string.s_adhan_custom_sub),
    AdhanCustomTitle(R.string.s_adhan_custom_title),
    AdhanNotBundled(R.string.s_adhan_not_bundled),
    AdhanPreview(R.string.s_adhan_preview),
    AdhanMakki(R.string.s_adhan_makki),
    AdhanMadani(R.string.s_adhan_madani),
    AdhanMasri(R.string.s_adhan_masri),
    AdhanQudsi(R.string.s_adhan_qudsi),
    AdhanAlafasy(R.string.s_adhan_alafasy),
    AdhanQatami(R.string.s_adhan_qatami),
    VibrationOnly(R.string.s_vibration_only),
    VibrationOnlySub(R.string.s_vibration_only_sub),
    PrayerTrackerTitle(R.string.s_prayer_tracker_title),
    PrayerTrackerToday(R.string.s_prayer_tracker_today),
    PrayerTrackerPrevDay(R.string.s_prayer_tracker_prev_day),
    PrayerTrackerNextDay(R.string.s_prayer_tracker_next_day),
    PrayerTrackerDone(R.string.s_prayer_tracker_done),
    PrayerDone(R.string.s_prayer_done),
    PrayerTrackerNotYet(R.string.s_prayer_tracker_not_yet),
    PrayerTrackerSummary(R.string.s_prayer_tracker_summary),
    PrayerTrackerAllDone(R.string.s_prayer_tracker_all_done),
    PrayerTrackerNoPrayers(R.string.s_prayer_tracker_no_prayers),
    PrayerTrackerDoneLine(R.string.s_prayer_tracker_done_line),
    PrayerTrackerMissedLine(R.string.s_prayer_tracker_missed_line),
    PrayerTrackerNothingDue(R.string.s_prayer_tracker_nothing_due),
    PrayerTrackerRemaining(R.string.s_prayer_tracker_remaining),
    PrayerSoundTitle(R.string.s_prayer_sound_title),
    PrayerSoundFollow(R.string.s_prayer_sound_follow),
    PrayerSoundFollowNow(R.string.s_prayer_sound_follow_now),
    PrayerSoundCustom(R.string.s_prayer_sound_custom),
    PrayerSoundPick(R.string.s_prayer_sound_pick),
    PrayerSoundChange(R.string.s_prayer_sound_change),
    PrayerSoundNotifyOnly(R.string.s_prayer_sound_notify_only),
    PrayerSoundNotifyOnlySub(R.string.s_prayer_sound_notify_only_sub),
    PrayerSoundSilent(R.string.s_prayer_sound_silent),
    PrayerSoundCustomApp(R.string.s_prayer_sound_custom_app),
    PrayerSoundTakbir(R.string.s_prayer_sound_takbir),
    NotifModeTitle(R.string.s_notif_mode_title),
    NotifModeSound(R.string.s_notif_mode_sound),
    NotifModeVibrate(R.string.s_notif_mode_vibrate),
    NotifModeSilent(R.string.s_notif_mode_silent),
    ReminderAskTitle(R.string.s_reminder_ask_title),
    ReminderAskSub(R.string.s_reminder_ask_sub),
    ReminderYes(R.string.s_reminder_yes),
    ReminderNo(R.string.s_reminder_no),
    ReminderSettingTitle(R.string.s_reminder_setting_title),
    ReminderSettingSummary(R.string.s_reminder_setting_summary),
    TrackerPickDay(R.string.s_tracker_pick_day),
    TrackerPrevMonth(R.string.s_tracker_prev_month),
    TrackerNextMonth(R.string.s_tracker_next_month),
    AdhkarTab(R.string.s_adhkar_tab),
    NawawiTitle(R.string.s_nawawi_title),
    NawawiCredit(R.string.s_nawawi_credit),
    FeedbackTitle(R.string.s_feedback_title),
    FeedbackSubject(R.string.s_feedback_subject),
    FeedbackBodyFmt(R.string.s_feedback_body_fmt),
    FeedbackNoMail(R.string.s_feedback_no_mail),
    LocationFixFailed(R.string.s_location_fix_failed),
    LocationRetry(R.string.s_location_retry),
    PrayerApproachingLateFmt(R.string.s_prayer_approaching_late_fmt),
    PrayerSoundToneVibrate(R.string.s_prayer_sound_tone_vibrate),
    PrayerSoundToneVibrateSub(R.string.s_prayer_sound_tone_vibrate_sub),
    PrayerSoundVibrateOnly(R.string.s_prayer_sound_vibrate_only),
    PrayerSoundVibrateOnlySub(R.string.s_prayer_sound_vibrate_only_sub),
    PrayerSoundSilentRow(R.string.s_prayer_sound_silent_row),
    PrayerSoundSilentRowSub(R.string.s_prayer_sound_silent_row_sub),
    PrayerSoundToneChip(R.string.s_prayer_sound_tone_chip),
    PrayerSoundToneChipFmt(R.string.s_prayer_sound_tone_chip_fmt),
    PrayerSoundFollowDetailFmt(R.string.s_prayer_sound_follow_detail_fmt),
    PrayerSoundFollowVibOnly(R.string.s_prayer_sound_follow_vib_only),
    PrayerSoundFollowSilent(R.string.s_prayer_sound_follow_silent),
    PermDndTitle(R.string.s_perm_dnd_title),
    PermDndBody(R.string.s_perm_dnd_body),
    AutoDndNeedsPerm(R.string.s_auto_dnd_needs_perm),
    AutoDndOffSub(R.string.s_auto_dnd_off_sub),
    AutoDndNoPermNotify(R.string.s_auto_dnd_no_perm_notify),
    DndPermRowTitle(R.string.s_dnd_perm_row_title),
    AppPermsTitle(R.string.s_app_perms_title),
    AppPermsSection(R.string.s_app_perms_section),
    AppPermsNote(R.string.s_app_perms_note),
    PermStateGranted(R.string.s_perm_state_granted),
    PermStateNotGranted(R.string.s_perm_state_not_granted),
    PermStateDenied(R.string.s_perm_state_denied),
    PermNotifTitle(R.string.s_perm_notif_title),
    PermNotifWhy(R.string.s_perm_notif_why),
    PermAlarmTitle(R.string.s_perm_alarm_title),
    PermAlarmWhy(R.string.s_perm_alarm_why),
    PermFsiTitle(R.string.s_perm_fsi_title),
    PermFsiWhy(R.string.s_perm_fsi_why),
    PermInstallTitle(R.string.s_perm_install_title),
    PermInstallWhy(R.string.s_perm_install_why),
    AppPermsRowSummary(R.string.s_app_perms_row_summary),
    LocSettingsSection(R.string.s_loc_settings_section),
    IqamaGraceTitle(R.string.s_iqama_grace_title),
    IqamaGraceSub(R.string.s_iqama_grace_sub),
    IqamaGraceNote(R.string.s_iqama_grace_note),
    IqamaNone(R.string.s_iqama_none),
    IqamaMinutesFmt(R.string.s_iqama_minutes_fmt),
    IqamaMore(R.string.s_iqama_more),
    IqamaLess(R.string.s_iqama_less),
    PermDndWhy(R.string.s_perm_dnd_why),
    PermLocWhy(R.string.s_perm_loc_why),
    DynamicColorTitle(R.string.s_dynamic_color_title),
    DynamicColorSub(R.string.s_dynamic_color_sub)
}

object L10n {
    private const val PREFS = "app_prefs"
    private const val KEY = "language"
    private const val RLE = 0x202B.toChar()
    private const val PDF = 0x202C.toChar()

    private val _lang = mutableStateOf(Lang.AR)
    val lang: Lang get() = _lang.value
    val isRtl: Boolean get() = _lang.value.rtl

    @Volatile private var appContext: Context? = null
    @Volatile private var cachedLang: Lang? = null
    @Volatile private var cachedContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val appLocales = try {
            AppCompatDelegate.getApplicationLocales()
        } catch (_: Throwable) {
            LocaleListCompat.getEmptyLocaleList()
        }
        val selected = if (!appLocales.isEmpty) {
            val lang = Lang.fromCode(appLocales[0]?.language)
            if (prefs.getString(KEY, null) != lang.code) {
                prefs.edit().putString(KEY, lang.code).apply()
            }
            lang
        } else {
            Lang.fromCode(prefs.getString(KEY, "ar"))
        }
        _lang.value = selected
        cachedLang = null
        cachedContext = null
    }

    fun set(context: Context, lang: Lang) {
        appContext = context.applicationContext
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang.code).apply()
        _lang.value = lang
        cachedLang = null
        cachedContext = null
        val applyLocale = Runnable {
            try {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang.code))
            } catch (_: Throwable) {}
        }
        if (Looper.myLooper() == Looper.getMainLooper()) applyLocale.run()
        else Handler(Looper.getMainLooper()).post(applyLocale)
    }

    private fun localizedContext(): Context? {
        val base = appContext ?: return null
        val l = _lang.value
        val existing = cachedContext
        if (existing != null && cachedLang == l) return existing
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(Locale.forLanguageTag(l.code))
        val created = base.createConfigurationContext(cfg)
        cachedLang = l
        cachedContext = created
        return created
    }

    /**
     * 4.0.1 (his report): with the app in Arabic on an English phone, the notification text laid out
     * left-to-right («إقامة المغرب الآن» came out wrong). Arabic notification text is isolated with
     * RLE...PDF, so the paragraph direction follows the APP language and never the device language.
     */
    fun rtl(text: CharSequence): CharSequence {
        if (_lang.value != Lang.AR) return text
        val s = text.toString()
        return if (s.startsWith(RLE) && s.endsWith(PDF)) s else "$RLE$s$PDF"
    }

    fun bidiWrap(text: String): String =
        BidiFormatter.getInstance(_lang.value.rtl).unicodeWrap(text)

    fun t(key: S): String = localizedContext()?.getString(key.resId) ?: key.name

    private fun plural(resId: Int, n: Int, fallback: String): String =
        try {
            localizedContext()?.resources?.getQuantityString(resId, n, n) ?: fallback
        } catch (_: Throwable) {
            fallback
        }

    fun azkarCount(n: Int): String = plural(R.plurals.azkar_count, n, "$n")
    fun readsCount(n: Int): String = plural(R.plurals.reads_count, n, "$n")
    fun daysCount(n: Int): String = plural(R.plurals.days_count, n, "$n")
    fun remindersCount(n: Int): String = plural(R.plurals.reminders_count, n, "$n")
    fun tagsCount(n: Int): String = plural(R.plurals.tags_count, n, "$n")
    fun tasbeehCount(n: Int): String = plural(R.plurals.tasbeeh_count, n, "$n")
    fun minutesCount(n: Int): String = plural(R.plurals.minutes_count, n, "$n")
}
