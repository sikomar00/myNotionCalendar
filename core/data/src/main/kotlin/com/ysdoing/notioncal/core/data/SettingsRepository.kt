package com.ysdoing.notioncal.core.data

import com.ysdoing.notioncal.core.data.view.NotionPerson
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.ysdoing.notioncal.core.data.calendar.CalendarView
import com.ysdoing.notioncal.core.data.calendar.CalendarZoom
import com.ysdoing.notioncal.core.data.calendar.EventFilter
import com.ysdoing.notioncal.core.data.recipe.PendingRecipe
import com.ysdoing.notioncal.core.data.recipe.PendingRecipes
import com.ysdoing.notioncal.core.data.reminders.ReminderRules
import com.ysdoing.notioncal.core.data.weather.WeatherLocationMode
import com.ysdoing.notioncal.core.data.weather.WeatherPlace
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class AppSettings(
    /** MV-01 주 시작 요일. PRD §15 기본값 일요일. */
    val weekStart: DayOfWeek = DayOfWeek.SUNDAY,
    /** MV-05 완료 항목 숨김. 기본은 취소선으로 표시(PRD §15). */
    val hideDone: Boolean = false,
    /** NS-06 주기 동기화 간격(15·30·60분). 기본 30분(2026-11-02 사용자 결정, PRD §15). */
    val syncIntervalMinutes: Int = AppSettings.DEFAULT_SYNC_INTERVAL,
    /** WI-02 퀵 추가 기본 DB. null이면 첫 번째로 켠 DB. */
    val defaultDataSourceId: String? = null,
    /** S25-03 첫 실행 절전 안내 카드를 닫았는지. */
    val batteryGuideDismissed: Boolean = false,
    /** MV-06 마지막으로 본 보기. */
    val calendarView: CalendarView = CalendarView.MONTH,
    /** MV-08 두 손가락 확대 배율(%), 70~150. */
    val zoomPercent: Int = CalendarZoom.DEFAULT,
    /** MV-09 앱에서만 숨길 DB. */
    val hiddenSourceIds: Set<String> = emptySet(),
    /** MV-09 앱에서만 숨길 색 기준 값("dsId/optionId"). */
    val hiddenOptionKeys: Set<String> = emptySet(),
    /** S25-10 Material You(배경화면 색) 사용. 기본 끔. */
    val dynamicColor: Boolean = false,
    /** 앱 월 화면 왼쪽 주차 열(주 시작 요일 설정을 따른 주 번호). 기본 끔. */
    val showWeekNumbers: Boolean = false,
    /** EX-02 공휴일 표시(폰의 공휴일 캘린더, READ_CALENDAR). 권한을 받으면 켠다. */
    val showHolidays: Boolean = false,
    /** EX-02 공휴일을 마지막으로 읽어 온 시각(epoch ms). 앱 열기 때 하루 한 번 다시 읽는다. */
    val holidaysRefreshedAt: Long = 0,
    /** EX-01 알림 켬(알림 권한을 받으면 켠다). */
    val remindersEnabled: Boolean = false,
    /** EX-01 알림 규칙(전체 공통). */
    val reminderRules: ReminderRules = ReminderRules(),
    /** EX-01 마지막으로 처리한 알림 시각(epoch ms). 이 시각 이후 알림만 보낸다. */
    val remindersHandledUntil: Long = 0,
    /** WG-08 위젯 미리보기를 올린 앱 버전(versionCode). 시스템 호출 제한 때문에 버전마다 한 번만 올린다. */
    val widgetPreviewsVersion: Int = 0,
    /** 마지막으로 본 앱 설치·업데이트 시각(PackageInfo.lastUpdateTime). 바뀌면 다음 동기화가 전체 범위를 다시 받는다. */
    val seenAppUpdateAt: Long = 0,
    /** DD-01 노션에서 휴지통으로 가 고정을 푼 디데이 제목들(디데이 화면 안내, 닫으면 비움). */
    val ddayRemovedNotice: Set<String> = emptySet(),
    /** WX-01 날씨 켬. 켜면 예보를 받아 날짜 옆에 붙인다. */
    val weatherEnabled: Boolean = false,
    /** WX-02 위치 방식. 기본은 지역 직접 선택(권한 없음). */
    val weatherLocationMode: WeatherLocationMode = WeatherLocationMode.REGION,
    /** WX-02 예보 위치(소수 둘째 자리). 고르기 전에는 null. */
    val weatherPlace: WeatherPlace? = null,
    /** WX-03 월 보기에서 예보가 있는 모든 칸에 아이콘(기본은 오늘 칸만). */
    val weatherMonthCellIcons: Boolean = false,
    /** ST-05 설정에서 마지막으로 본 카테고리. 아직 없으면 null(첫 실행은 연결). */
    val lastSettingsTab: SettingsTab? = null,
    /** AX-01 기록 탭에서 마지막으로 본 칸(습관·가계부). */
    val recordSection: RecordSection = RecordSection.HABIT,
    /** AX-06 처음 설정(온보딩)을 끝냈거나 '나중에'로 넘겼다. 다시 띄우지 않는다. */
    val onboardingDone: Boolean = false,
    /** 하단 탭: 보이는 탭 이름을 순서대로(앱의 `HomeTab` 이름). null이면 기본(달력·오늘·기록·전체). 앱이 고르고 확인한다. */
    val homeTabs: List<String>? = null,
    /** PR 3단계 '노션의 나': 사람 속성에 넣고 뺄 사람. 노션 연결 키로는 알 수 없어 설정에서 한 번 고른다. 고르기 전에는 null. */
    val notionMe: NotionPerson? = null,
) {
    val filter: EventFilter get() = EventFilter(hiddenSourceIds, hiddenOptionKeys, hideDone)

    companion object {
        val SYNC_INTERVALS = listOf(15, 30, 60)
        /** 2026-11-02 사용자 결정: 주기 동기화는 30분(배터리와 최신성의 균형). 사용자가 고른 값이 있으면 그대로 둔다. */
        const val DEFAULT_SYNC_INTERVAL = 30
    }
}

/** AX-01 기록 탭의 두 칸. 위쪽 연결형 버튼 묶음으로 바꿔 본다. */
enum class RecordSection { HABIT, LEDGER }

@Singleton
class SettingsRepository @Inject constructor(
    @SettingsStore private val dataStore: DataStore<Preferences>,
    private val widgetRefresher: WidgetRefresher,
) {
    val settings: Flow<AppSettings> = dataStore.data
        .map { prefs ->
            AppSettings(
                weekStart = prefs[WEEK_START]?.let { runCatching { DayOfWeek.valueOf(it) }.getOrNull() } ?: DayOfWeek.SUNDAY,
                hideDone = prefs[HIDE_DONE] ?: false,
                syncIntervalMinutes = prefs[SYNC_INTERVAL]?.takeIf { it in AppSettings.SYNC_INTERVALS } ?: AppSettings.DEFAULT_SYNC_INTERVAL,
                defaultDataSourceId = prefs[DEFAULT_SOURCE],
                batteryGuideDismissed = prefs[BATTERY_GUIDE_DISMISSED] ?: false,
                zoomPercent = (prefs[ZOOM_PERCENT] ?: CalendarZoom.DEFAULT).coerceIn(CalendarZoom.MIN, CalendarZoom.MAX),
                hiddenSourceIds = prefs[HIDDEN_SOURCES].orEmpty(),
                dynamicColor = prefs[DYNAMIC_COLOR] ?: false,
                showWeekNumbers = prefs[SHOW_WEEK_NUMBERS] ?: false,
                showHolidays = prefs[SHOW_HOLIDAYS] ?: false,
                holidaysRefreshedAt = prefs[HOLIDAYS_REFRESHED_AT] ?: 0,
                lastSettingsTab = SettingsTab.fromId(prefs[SETTINGS_TAB]),
                remindersEnabled = prefs[REMINDERS_ENABLED] ?: false,
                reminderRules = ReminderRules(
                    timedMinutes = prefs[TIMED_REMINDERS]?.let { saved ->
                        ReminderRules.normalize(saved.split(',').mapNotNull { it.trim().toIntOrNull() })
                    } ?: listOf(ReminderRules.DEFAULT_TIMED_MINUTES),
                    allDayMinuteOfDay = (prefs[ALL_DAY_REMINDER_MINUTE] ?: ReminderRules.DEFAULT_ALL_DAY_MINUTE).coerceIn(0, 24 * 60 - 1),
                    allDayDayBefore = prefs[ALL_DAY_REMINDER_DAY_BEFORE] ?: false,
                ),
                remindersHandledUntil = prefs[REMINDERS_HANDLED_UNTIL] ?: 0,
                widgetPreviewsVersion = prefs[WIDGET_PREVIEWS_VERSION] ?: 0,
                seenAppUpdateAt = prefs[SEEN_APP_UPDATE_AT] ?: 0,
                hiddenOptionKeys = prefs[HIDDEN_OPTIONS].orEmpty(),
                calendarView = prefs[CALENDAR_VIEW]?.let { runCatching { CalendarView.valueOf(it) }.getOrNull() } ?: CalendarView.MONTH,
                ddayRemovedNotice = prefs[DDAY_REMOVED_NOTICE].orEmpty(),
                weatherEnabled = prefs[WEATHER_ENABLED] ?: false,
                weatherLocationMode = prefs[WEATHER_LOCATION_MODE]?.let { runCatching { WeatherLocationMode.valueOf(it) }.getOrNull() }
                    ?: WeatherLocationMode.REGION,
                weatherPlace = run {
                    val lat = prefs[WEATHER_LAT]
                    val lon = prefs[WEATHER_LON]
                    if (lat == null || lon == null) null else WeatherPlace(prefs[WEATHER_PLACE_NAME].orEmpty(), lat, lon)
                },
                weatherMonthCellIcons = prefs[WEATHER_MONTH_CELL_ICONS] ?: false,
                recordSection = prefs[RECORD_SECTION]?.let { runCatching { RecordSection.valueOf(it) }.getOrNull() } ?: RecordSection.HABIT,
                onboardingDone = prefs[ONBOARDING_DONE] ?: false,
                homeTabs = prefs[HOME_TABS]?.split(',')?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() },
                notionMe = prefs[NOTION_ME_ID]?.takeIf { it.isNotBlank() }?.let { NotionPerson(it, prefs[NOTION_ME_NAME].orEmpty()) },
            )
        }
        .distinctUntilChanged()

    suspend fun setWeekStart(day: DayOfWeek) {
        dataStore.edit { it[WEEK_START] = day.name }
        widgetRefresher.requestUpdate()
    }

    suspend fun setHideDone(hide: Boolean) {
        dataStore.edit { it[HIDE_DONE] = hide }
        widgetRefresher.requestUpdate()
    }

    suspend fun setSyncInterval(minutes: Int) {
        dataStore.edit { it[SYNC_INTERVAL] = minutes }
    }

    suspend fun setDefaultDataSource(id: String?) {
        dataStore.edit { if (id == null) it.remove(DEFAULT_SOURCE) else it[DEFAULT_SOURCE] = id }
    }

    suspend fun dismissBatteryGuide() {
        dataStore.edit { it[BATTERY_GUIDE_DISMISSED] = true }
    }

    suspend fun setCalendarView(view: CalendarView) {
        dataStore.edit { it[CALENDAR_VIEW] = view.name }
    }

    suspend fun setZoomPercent(percent: Int) {
        dataStore.edit { it[ZOOM_PERCENT] = percent.coerceIn(CalendarZoom.MIN, CalendarZoom.MAX) }
    }

    /** MV-09 필터를 한 번에 저장한다. 완료 숨김은 설정 화면(MV-05)과 같은 값이다. */
    suspend fun setFilter(filter: EventFilter) {
        dataStore.edit {
            it[HIDDEN_SOURCES] = filter.hiddenSourceIds
            it[HIDDEN_OPTIONS] = filter.hiddenOptionKeys
            it[HIDE_DONE] = filter.hideDone
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR] = enabled }
    }

    suspend fun setShowWeekNumbers(show: Boolean) {
        dataStore.edit { it[SHOW_WEEK_NUMBERS] = show }
    }

    suspend fun setShowHolidays(show: Boolean) {
        dataStore.edit { it[SHOW_HOLIDAYS] = show }
        widgetRefresher.requestUpdate()
    }

    suspend fun setHolidaysRefreshedAt(at: Long) {
        dataStore.edit { it[HOLIDAYS_REFRESHED_AT] = at }
    }

    /** EX-01 알림 켜기·끄기. 켤 때 [now]부터 처리한 것으로 둬서 지난 알림을 몰아 보내지 않는다. */
    suspend fun setRemindersEnabled(enabled: Boolean, now: Long) {
        dataStore.edit {
            if (enabled && it[REMINDERS_ENABLED] != true) it[REMINDERS_HANDLED_UNTIL] = now
            it[REMINDERS_ENABLED] = enabled
        }
    }

    suspend fun setReminderRules(rules: ReminderRules) {
        dataStore.edit {
            it[TIMED_REMINDERS] = ReminderRules.normalize(rules.timedMinutes).joinToString(",")
            it[ALL_DAY_REMINDER_MINUTE] = rules.allDayMinuteOfDay.coerceIn(0, 24 * 60 - 1)
            it[ALL_DAY_REMINDER_DAY_BEFORE] = rules.allDayDayBefore
        }
    }

    suspend fun setRemindersHandledUntil(at: Long) {
        dataStore.edit { it[REMINDERS_HANDLED_UNTIL] = at }
    }

    /** Phase 11h: 핀(홈 화면에 놓기)을 요청한 레시피 구성을 위젯 번호가 정해질 때까지 보관한다. */
    suspend fun setPendingRecipe(pending: PendingRecipe) {
        dataStore.edit { it[PENDING_RECIPE] = PendingRecipes.encode(pending) }
    }

    /** 대기 레시피를 지우지 않고 읽는다(설정 화면이 시작 구성을 보려고. 화면이 다시 만들어져도 같은 구성이 보인다). */
    suspend fun pendingRecipe(): PendingRecipe? = PendingRecipes.decode(dataStore.data.first()[PENDING_RECIPE])

    /** 대기 레시피를 꺼내며 지운다(한 번의 갱신이라 핀 콜백과 설정 화면 중 먼저 온 쪽만 갖는다). 없거나 깨졌으면 null. */
    suspend fun takePendingRecipe(): PendingRecipe? {
        var taken: PendingRecipe? = null
        dataStore.edit { prefs ->
            taken = PendingRecipes.decode(prefs[PENDING_RECIPE])
            prefs.remove(PENDING_RECIPE)
        }
        return taken
    }

    /**
     * 위젯의 넘긴 달·사흘을 마지막으로 오늘로 되돌린 날(서울). 처음이면 null.
     * 자정 알람이 오지 않는 경우(폰이 꺼진 채 자정, 시계를 손으로 넘김)에도 다음 방송에서 날짜가 바뀐 것을 알아채려고 쓴다.
     * 위젯이 다시 받을 값이 아니라 [AppSettings]에 두지 않는다.
     */
    suspend fun widgetOffsetsDay(): LocalDate? = dataStore.data.first()[WIDGET_OFFSETS_DAY]?.let(LocalDate::ofEpochDay)

    /** 되돌리기에 성공한 뒤에만 적는다(실패하면 다음 방송에서 다시 시도한다). */
    suspend fun setWidgetOffsetsDay(day: LocalDate) {
        dataStore.edit { it[WIDGET_OFFSETS_DAY] = day.toEpochDay() }
    }

    suspend fun setLastSettingsTab(tab: SettingsTab) {
        dataStore.edit { it[SETTINGS_TAB] = tab.id }
    }

    suspend fun setRecordSection(section: RecordSection) {
        dataStore.edit { it[RECORD_SECTION] = section.name }
    }

    /** 하단 탭 순서·보이기. null이면 기본으로 되돌린다. */
    suspend fun setHomeTabs(tabs: List<String>?) {
        dataStore.edit { if (tabs == null) it.remove(HOME_TABS) else it[HOME_TABS] = tabs.joinToString(",") }
    }

    /** PR 3단계 '노션의 나'를 정하거나(사람) 지운다(null). */
    suspend fun setNotionMe(person: NotionPerson?) {
        dataStore.edit {
            if (person == null) {
                it.remove(NOTION_ME_ID)
                it.remove(NOTION_ME_NAME)
            } else {
                it[NOTION_ME_ID] = person.id
                it[NOTION_ME_NAME] = person.name
            }
        }
    }

    suspend fun setOnboardingDone() {
        dataStore.edit { it[ONBOARDING_DONE] = true }
    }

    suspend fun setWidgetPreviewsVersion(version: Int) {
        dataStore.edit { it[WIDGET_PREVIEWS_VERSION] = version }
    }

    suspend fun setSeenAppUpdateAt(at: Long) {
        dataStore.edit { it[SEEN_APP_UPDATE_AT] = at }
    }

    /** DD-01 노션에서 지워져 고정을 푼 디데이를 안내에 더한다. */
    suspend fun addDdayRemovedNotice(titles: Collection<String>) {
        if (titles.isEmpty()) return
        dataStore.edit { it[DDAY_REMOVED_NOTICE] = it[DDAY_REMOVED_NOTICE].orEmpty() + titles }
    }

    suspend fun clearDdayRemovedNotice() {
        dataStore.edit { it.remove(DDAY_REMOVED_NOTICE) }
    }

    suspend fun setWeatherEnabled(enabled: Boolean) {
        dataStore.edit { it[WEATHER_ENABLED] = enabled }
        widgetRefresher.requestUpdate()
    }

    suspend fun setWeatherLocationMode(mode: WeatherLocationMode) {
        dataStore.edit { it[WEATHER_LOCATION_MODE] = mode.name }
    }

    /** WX-02: 좌표는 소수 둘째 자리(약 1km)로 줄여 저장한다. */
    suspend fun setWeatherPlace(place: WeatherPlace) {
        val rounded = place.rounded()
        dataStore.edit {
            it[WEATHER_PLACE_NAME] = rounded.name
            it[WEATHER_LAT] = rounded.lat
            it[WEATHER_LON] = rounded.lon
        }
    }

    suspend fun setWeatherMonthCellIcons(show: Boolean) {
        dataStore.edit { it[WEATHER_MONTH_CELL_ICONS] = show }
    }

    private companion object {
        val WEEK_START = stringPreferencesKey("week_start")
        val NOTION_ME_ID = stringPreferencesKey("notion_me_id")
        val NOTION_ME_NAME = stringPreferencesKey("notion_me_name")
        val HIDE_DONE = booleanPreferencesKey("hide_done")
        val SYNC_INTERVAL = intPreferencesKey("sync_interval_minutes")
        val DEFAULT_SOURCE = stringPreferencesKey("default_data_source")
        val BATTERY_GUIDE_DISMISSED = booleanPreferencesKey("battery_guide_dismissed")
        val CALENDAR_VIEW = stringPreferencesKey("calendar_view")
        val ZOOM_PERCENT = intPreferencesKey("zoom_percent")
        val HIDDEN_SOURCES = stringSetPreferencesKey("hidden_source_ids")
        val HIDDEN_OPTIONS = stringSetPreferencesKey("hidden_option_keys")
        // 2026-10-16 앱 정체성(노션 문서 색)을 기본으로 하면서 키를 바꿨다. 예전 키(dynamic_color, 기본 켬)의 값은 읽지 않는다.
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_v2")
        val SHOW_WEEK_NUMBERS = booleanPreferencesKey("show_week_numbers")
        val SHOW_HOLIDAYS = booleanPreferencesKey("show_holidays")
        val HOLIDAYS_REFRESHED_AT = longPreferencesKey("holidays_refreshed_at")
        val SETTINGS_TAB = stringPreferencesKey("settings_tab")
        val RECORD_SECTION = stringPreferencesKey("record_section")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val HOME_TABS = stringPreferencesKey("home_tabs")
        val PENDING_RECIPE = stringPreferencesKey("pending_recipe")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val TIMED_REMINDERS = stringPreferencesKey("timed_reminder_minutes")
        val ALL_DAY_REMINDER_MINUTE = intPreferencesKey("all_day_reminder_minute")
        val ALL_DAY_REMINDER_DAY_BEFORE = booleanPreferencesKey("all_day_reminder_day_before")
        val REMINDERS_HANDLED_UNTIL = longPreferencesKey("reminders_handled_until")
        val WIDGET_PREVIEWS_VERSION = intPreferencesKey("widget_previews_version")
        val WIDGET_OFFSETS_DAY = longPreferencesKey("widget_offsets_day")
        val SEEN_APP_UPDATE_AT = longPreferencesKey("seen_app_update_at")
        val DDAY_REMOVED_NOTICE = stringSetPreferencesKey("dday_removed_notice")
        val WEATHER_ENABLED = booleanPreferencesKey("weather_enabled")
        val WEATHER_LOCATION_MODE = stringPreferencesKey("weather_location_mode")
        val WEATHER_PLACE_NAME = stringPreferencesKey("weather_place_name")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_MONTH_CELL_ICONS = booleanPreferencesKey("weather_month_cell_icons")
    }
}
