package com.ysdoing.notioncal.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ysdoing.notioncal.BuildConfig
import com.ysdoing.notioncal.R
import com.ysdoing.notioncal.core.data.AppSettings
import com.ysdoing.notioncal.core.data.SettingsTab
import com.ysdoing.notioncal.core.data.SourceKind
import com.ysdoing.notioncal.core.data.sourceKind
import com.ysdoing.notioncal.core.designsystem.ListRadioRow
import com.ysdoing.notioncal.core.designsystem.ListRow
import com.ysdoing.notioncal.core.designsystem.ListSwitchRow
import com.ysdoing.notioncal.core.designsystem.SettingsGroup
import com.ysdoing.notioncal.core.designsystem.SettingsInset
import com.ysdoing.notioncal.visibleTabs
import com.ysdoing.notioncal.widget.AllWidgets
import com.ysdoing.notioncal.widget.PlacedWidget
import com.ysdoing.notioncal.widget.WidgetGallery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek

/**
 * 설정 화면이 카테고리 페이지에 넘기는 것. 대화상자는 화면(SettingsRoute)이 갖고 여기서는 열어 달라고만 한다.
 * [tokenInput]은 탭을 바꿔도 쓰던 토큰 입력이 사라지지 않게 화면이 들고 있다(remember만 쓴다: 토큰은 저장 상태(Bundle)에 남기지 않는다).
 */
internal class SettingsActions(
    val onAddDatabase: () -> Unit,
    val onAddView: () -> Unit,
    val onOpenRecipes: () -> Unit,
    val onOpenDiagnostics: () -> Unit,
    val onOpenDday: () -> Unit,
    val onChooseProps: (String) -> Unit,
    val onChooseColor: (String) -> Unit,
    val onDelete: (String) -> Unit,
    val tokenInput: MutableState<String>,
    /** 등록한 DB의 속성 매핑 다시 고르기(databaseId, dataSourceId) — 스키마 경고의 '다시 연결'과 같은 화면. */
    val onReconnect: (String, String) -> Unit = { _, _ -> },
    /** AX-06 처음 설정 안내를 다시 연다. */
    val onStartOnboarding: () -> Unit = {},
)

/**
 * 페이지의 카드 한 장(토스·카카오 설정식 묶음, 2026-12-01): 제목·항목·카드 아래 설명.
 * [framed]가 false인 항목은 스스로 카드를 그린다(그릴 것이 없으면 카드도 없다: 기본 DB, 또는 시험이 직접 그리는 목록).
 */
internal data class PageGroup(
    @StringRes val title: Int?,
    val items: List<SettingsItem>,
    @StringRes val footer: Int? = null,
    val framed: Boolean = true,
)

/** 카테고리 페이지의 카드 묶음. 모든 항목이 정확히 한 번, [itemsOf] 순서대로 나온다(SettingsCategoriesTest). */
internal fun pageGroups(tab: SettingsTab): List<PageGroup> = when (tab) {
    SettingsTab.CONNECTION -> listOf(
        PageGroup(null, listOf(SettingsItem.TOKEN)),
        PageGroup(R.string.settings_section_me, listOf(SettingsItem.NOTION_ME), footer = R.string.settings_me_note),
    )
    SettingsTab.DATABASE -> listOf(
        PageGroup(null, listOf(SettingsItem.DATABASES), framed = false),
        PageGroup(null, listOf(SettingsItem.DEFAULT_DATABASE), framed = false),
        PageGroup(R.string.settings_section_dday, listOf(SettingsItem.DDAY), footer = R.string.settings_dday_note),
    )
    SettingsTab.DISPLAY -> listOf(
        PageGroup(
            R.string.settings_section_calendar,
            listOf(SettingsItem.WEEK_START, SettingsItem.HIDE_DONE, SettingsItem.HOLIDAYS, SettingsItem.WEEK_NUMBERS),
        ),
        PageGroup(R.string.settings_section_color, listOf(SettingsItem.DYNAMIC_COLOR)),
        PageGroup(R.string.settings_section_weather, listOf(SettingsItem.WEATHER)),
        PageGroup(R.string.settings_home_tabs, listOf(SettingsItem.HOME_TABS), footer = R.string.settings_home_tabs_note),
    )
    SettingsTab.NOTIFICATIONS -> listOf(
        PageGroup(R.string.settings_section_reminders, listOf(SettingsItem.REMINDERS)),
        PageGroup(R.string.settings_section_sync, listOf(SettingsItem.SYNC_INTERVAL), footer = R.string.settings_sync_interval_note),
    )
    SettingsTab.ABOUT -> listOf(
        PageGroup(R.string.settings_section_help, listOf(SettingsItem.DIAGNOSTICS, SettingsItem.ONBOARDING)),
        PageGroup(R.string.settings_section_app, listOf(SettingsItem.APP_VERSION)),
    )
    SettingsTab.WIDGETS -> listOf(
        PageGroup(R.string.settings_section_widget_gallery, listOf(SettingsItem.WIDGET_GALLERY)),
        PageGroup(null, listOf(SettingsItem.WIDGET_LIST), framed = false),
    )
}

/** 카테고리 하나의 페이지: 회색 바탕 위 카드 묶음, 카테고리마다 따로 스크롤한다(ST-01). */
@Composable
internal fun SettingsPage(tab: SettingsTab, viewModel: SettingsViewModel, actions: SettingsActions) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        pageGroups(tab).forEach { group ->
            if (group.framed) {
                SettingsGroup(title = group.title?.let { stringResource(it) }, footer = group.footer?.let { stringResource(it) }) {
                    group.items.forEach { SettingItem(it, viewModel, actions) }
                }
            } else {
                group.items.forEach { SettingItem(it, viewModel, actions) }
            }
        }
    }
}

@Composable
private fun SettingItem(item: SettingsItem, viewModel: SettingsViewModel, actions: SettingsActions) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    when (item) {
        SettingsItem.TOKEN -> TokenItem(viewModel, actions)
        SettingsItem.NOTION_ME -> NotionMeItem(settings.notionMe, viewModel::peopleCandidates, viewModel::setNotionMe)
        SettingsItem.DATABASES -> DatabasesItem(viewModel, actions)
        SettingsItem.DEFAULT_DATABASE -> DefaultDatabaseItem(settings.defaultDataSourceId, viewModel)
        SettingsItem.DDAY -> ListRow(stringResource(R.string.settings_open_dday), onClick = actions.onOpenDday)
        SettingsItem.WEEK_START -> WeekStartItem(settings.weekStart, viewModel)
        SettingsItem.HIDE_DONE ->
            ListSwitchRow(stringResource(R.string.settings_hide_done), settings.hideDone, supporting = stringResource(R.string.settings_hide_done_off), onChange = viewModel::setHideDone)
        SettingsItem.HOLIDAYS -> HolidaySetting(settings.showHolidays, onChange = viewModel::setShowHolidays)
        SettingsItem.WEEK_NUMBERS ->
            ListSwitchRow(stringResource(R.string.settings_week_numbers), settings.showWeekNumbers, supporting = stringResource(R.string.settings_week_numbers_note), onChange = viewModel::setShowWeekNumbers)
        SettingsItem.DYNAMIC_COLOR ->
            ListSwitchRow(stringResource(R.string.settings_dynamic_color), settings.dynamicColor, supporting = stringResource(R.string.settings_dynamic_color_note), onChange = viewModel::setDynamicColor)
        SettingsItem.WEATHER -> WeatherItem(settings, viewModel)
        SettingsItem.HOME_TABS -> HomeTabsEditor(visibleTabs(settings.homeTabs), onChange = viewModel::setHomeTabs, onReset = { viewModel.setHomeTabs(null) })
        SettingsItem.REMINDERS -> RemindersItem(settings, viewModel)
        SettingsItem.SYNC_INTERVAL -> SyncIntervalItem(settings.syncIntervalMinutes, viewModel)
        SettingsItem.DIAGNOSTICS ->
            ListRow(stringResource(R.string.settings_open_diagnostics), supporting = stringResource(R.string.settings_diagnostics_note), onClick = actions.onOpenDiagnostics)
        SettingsItem.ONBOARDING -> ListRow(stringResource(R.string.settings_onboarding_again), onClick = actions.onStartOnboarding)
        SettingsItem.APP_VERSION -> ListRow(
            stringResource(R.string.settings_app_version_label),
            trailing = { Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
        SettingsItem.WIDGET_GALLERY -> WidgetGalleryItem()
        SettingsItem.WIDGET_LIST -> WidgetListItem(actions.onOpenRecipes)
    }
}

@Composable
private fun TokenItem(viewModel: SettingsViewModel, actions: SettingsActions) {
    val tokenSaved by viewModel.tokenSaved.collectAsStateWithLifecycle()
    val connection by viewModel.connectionState.collectAsStateWithLifecycle()
    // 페이지 제목이 이미 '노션 연결'이라 같은 카드 제목은 두지 않는다.
    Column(Modifier.padding(horizontal = SettingsInset, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TokenSection(tokenSaved, connection, actions.tokenInput, onSave = viewModel::saveToken, onTest = viewModel::test)
    }
}

@Composable
private fun WeekStartItem(weekStart: DayOfWeek, viewModel: SettingsViewModel) {
    ListRow(stringResource(R.string.settings_week_start), trailing = {
        SingleChoiceSegmentedButtonRow {
            listOf(DayOfWeek.SUNDAY to R.string.settings_sunday, DayOfWeek.MONDAY to R.string.settings_monday).forEachIndexed { index, (day, label) ->
                SegmentedButton(
                    selected = weekStart == day,
                    onClick = { viewModel.setWeekStart(day) },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                    icon = {},
                ) { Text(stringResource(label), maxLines = 1) }
            }
        }
    })
}

@Composable
private fun WeatherItem(settings: AppSettings, viewModel: SettingsViewModel) {
    val weatherStatus by viewModel.weatherStatus.collectAsStateWithLifecycle()
    WeatherSection(
        settings,
        weatherStatus,
        WeatherSettingsActions(
            onEnable = viewModel::setWeatherEnabled,
            onMode = viewModel::setWeatherMode,
            onSearch = viewModel::searchRegions,
            onPickRegion = viewModel::pickRegion,
            onLocation = viewModel::useLocation,
            onMonthCells = viewModel::setWeatherMonthCells,
        ),
    )
}

@Composable
private fun RemindersItem(settings: AppSettings, viewModel: SettingsViewModel) {
    val exactAlarm by viewModel.exactAlarm.collectAsStateWithLifecycle()
    ReminderSection(
        enabled = settings.remindersEnabled,
        rules = settings.reminderRules,
        exactAllowed = exactAlarm,
        onEnable = viewModel::setRemindersEnabled,
        onRulesChange = viewModel::setReminderRules,
    )
}

@Composable
private fun SyncIntervalItem(minutes: Int, viewModel: SettingsViewModel) {
    Column(Modifier.padding(horizontal = SettingsInset, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.settings_sync_interval), style = MaterialTheme.typography.bodyLarge)
        SyncIntervalButtons(minutes, viewModel)
    }
}

@Composable
private fun SyncIntervalButtons(minutes: Int, viewModel: SettingsViewModel) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        AppSettings.SYNC_INTERVALS.forEachIndexed { index, interval ->
            SegmentedButton(
                selected = minutes == interval,
                onClick = { viewModel.setSyncInterval(interval) },
                shape = SegmentedButtonDefaults.itemShape(index, AppSettings.SYNC_INTERVALS.size),
                icon = {},
            ) { Text(stringResource(R.string.settings_minutes, interval), maxLines = 1) }
        }
    }
}

/** 노션 DB 목록(종류별 소제목 아래 카드, 짝 DB는 카드 하나)과 DB·보기 추가 버튼. */
@Composable
private fun DatabasesItem(viewModel: SettingsViewModel, actions: SettingsActions) {
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val groups = remember(sources) { groupSources(sources) }
    DatabasesContent(groups, viewModel::setEnabled, actions)
}

/**
 * [DatabasesItem]의 그림(시험이 직접 그린다). 카드 하나에 종류별 소제목과 DB 줄, 맨 아래 추가·보기 줄.
 * 켜고 끄기는 [onToggle](대표 DB id, 켬)로 보낸다.
 */
@Composable
internal fun DatabasesContent(groups: List<SourceGroup>, onToggle: (String, Boolean) -> Unit, actions: SettingsActions) {
    SettingsGroup(title = stringResource(R.string.settings_section_databases), footer = stringResource(R.string.settings_databases_note)) {
        if (groups.isEmpty()) {
            Text(
                stringResource(R.string.settings_no_databases),
                Modifier.padding(horizontal = SettingsInset, vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        groups.groupBy { it.kind }.forEach { (kind, inKind) ->
            Text(
                stringResource(kind.label()),
                Modifier.padding(start = SettingsInset, end = SettingsInset, top = 12.dp, bottom = 2.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            inKind.forEachIndexed { index, group ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = SettingsInset), color = MaterialTheme.colorScheme.outlineVariant)
                val id = group.main.dataSourceId
                SourceCard(
                    group,
                    SourceCardActions(
                        onToggle = { onToggle(id, it) },
                        onChooseProps = { actions.onChooseProps(id) },
                        onChooseColor = { actions.onChooseColor(id) },
                        onDelete = { actions.onDelete(id) },
                        onReconnect = { actions.onReconnect(group.main.databaseId, id) }.takeIf { group.canReconnect() },
                    ),
                )
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = SettingsInset, vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        ListRow(
            stringResource(R.string.settings_add_database),
            leading = { Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            onClick = actions.onAddDatabase,
        )
        ListRow(
            stringResource(R.string.settings_add_view),
            leading = { Icon(Icons.AutoMirrored.Outlined.List, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            onClick = actions.onAddView,
        )
    }
}

private fun SourceGroupKind.label(): Int = when (this) {
    SourceGroupKind.CALENDAR -> R.string.settings_group_calendar
    SourceGroupKind.HABIT -> R.string.settings_group_habit
    SourceGroupKind.LEDGER -> R.string.settings_group_ledger
}

/** WI-02 퀵 추가 기본 DB는 일정 DB 중에서만 고른다(습관 기록은 습관 화면에서 만든다). 고를 DB가 둘 미만이면 그리지 않는다. */
@Composable
private fun DefaultDatabaseItem(defaultId: String?, viewModel: SettingsViewModel) {
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val enabled = sources.filter { it.enabled && it.sourceKind == SourceKind.CALENDAR }
    if (enabled.size <= 1) return
    val current = defaultId?.takeIf { id -> enabled.any { it.dataSourceId == id } } ?: enabled.first().dataSourceId
    SettingsGroup(title = stringResource(R.string.settings_default_database)) {
        enabled.forEach { source -> ListRadioRow(source.name, source.dataSourceId == current) { viewModel.setDefaultDataSource(source.dataSourceId) } }
    }
}

/** AX-09 위젯 갤러리: 미리보기를 보고 바로 홈 화면에 놓는다. */
@Composable
private fun WidgetGalleryItem() {
    val context = LocalContext.current
    WidgetGalleryRow(inset = SettingsInset, onPin = { WidgetGallery.pin(context, it) })
}

/** 설정의 '위젯' 목록: 홈 화면에 놓인 위젯을 읽어(설정에 돌아올 때마다 다시) 보여 주고 누르면 그 위젯의 설정을 연다. */
@Composable
private fun WidgetListItem(onOpenRecipes: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var widgets by remember { mutableStateOf<List<PlacedWidget>?>(null) }
    LifecycleResumeEffect(Unit) {
        val job = scope.launch { widgets = withContext(Dispatchers.Default) { AllWidgets.placed(context) } }
        onPauseOrDispose { job.cancel() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        WidgetListContent(widgets) { context.startActivity(AllWidgets.configIntent(context, it)) }
        // Phase 11h RC-01: 소스·속성만 고르면 위젯이 완성돼 홈 화면에 놓이는 흐름. 읽는 동안에도 누를 수 있다.
        SettingsGroup {
            ListRow(
                stringResource(R.string.settings_widgets_recipes),
                leading = { Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                onClick = onOpenRecipes,
            )
        }
    }
}

/** [WidgetListItem]의 그림. [widgets]가 null이면 읽는 중이라 카드 제목만 그린다. */
@Composable
internal fun WidgetListContent(widgets: List<PlacedWidget>?, onOpen: (Int) -> Unit) {
    SettingsGroup(
        title = stringResource(R.string.settings_section_widgets),
        footer = if (widgets.isNullOrEmpty()) null else stringResource(R.string.settings_widgets_note),
    ) {
        if (widgets == null) return@SettingsGroup
        if (widgets.isEmpty()) {
            Text(
                stringResource(R.string.settings_widgets_empty),
                Modifier.padding(horizontal = SettingsInset, vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        widgets.forEach { widget ->
            val description = stringResource(R.string.settings_widget_open, listOf(widget.kindLabel, widget.summary).filter { it.isNotBlank() }.joinToString(", "))
            ListRow(
                widget.kindLabel,
                modifier = Modifier.semantics { contentDescription = description },
                supporting = widget.summary.takeIf { it.isNotBlank() },
                onClick = { onOpen(widget.appWidgetId) },
            )
        }
    }
}
