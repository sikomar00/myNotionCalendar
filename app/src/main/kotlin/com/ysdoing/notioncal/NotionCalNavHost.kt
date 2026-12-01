package com.ysdoing.notioncal

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.RecordSection
import com.ysdoing.notioncal.feature.ledger.ledgerInputIntent
import com.ysdoing.notioncal.quickadd.QuickAdd
import com.ysdoing.notioncal.settings.AllRoute
import com.ysdoing.notioncal.status.AppStatus
import com.ysdoing.notioncal.status.StatusActions
import com.ysdoing.notioncal.onboarding.OnboardingRoute
import com.ysdoing.notioncal.feature.today.TodayActions
import com.ysdoing.notioncal.feature.today.TodayRoute
import com.ysdoing.notioncal.quickadd.eventEditIntent
import com.ysdoing.notioncal.widget.viewAddIntent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ysdoing.notioncal.core.data.AppFailure
import com.ysdoing.notioncal.core.data.SettingsTab
import com.ysdoing.notioncal.feature.dday.DdayRoute
import com.ysdoing.notioncal.feature.diagnostics.DiagnosticsRoute
import com.ysdoing.notioncal.feature.habit.HabitRoute
import com.ysdoing.notioncal.feature.ledger.LedgerRoute
import com.ysdoing.notioncal.feature.month.MonthRoute
import com.ysdoing.notioncal.feature.month.SearchRoute
import com.ysdoing.notioncal.feature.viewer.ViewerRoute
import com.ysdoing.notioncal.settings.AddDatabaseRoute
import com.ysdoing.notioncal.settings.AddViewRoute
import com.ysdoing.notioncal.settings.RecipeRoute
import com.ysdoing.notioncal.settings.SettingsRoute
import com.ysdoing.notioncal.settings.settingsRoute
import java.time.LocalDate

private object Routes {
    const val MONTH = "month"
    /** ST-04 설정. `?tab=<id>`가 있으면 그 카테고리로 연다(없으면 첫 카테고리 규칙). */
    const val SETTINGS = "settings?tab={tab}"
    const val ADD_DATABASE = "settings/add"
    const val ADD_VIEW = "settings/add-view"

    /** Phase 11h RC-01 레시피로 새 위젯 만들기. */
    const val RECIPES = "settings/recipes"

    /** NS-09 다시 연결: 그 DB의 링크(ID)와 data source를 미리 채운다. */
    const val ONBOARDING = "onboarding"
    const val PICK = "settings/pick/{db}/{ds}"
    fun pick(databaseId: String, dataSourceId: String) = "settings/pick/$databaseId/$dataSourceId"
    const val RECONNECT = "settings/add/{db}/{ds}"
    fun reconnect(databaseId: String, dataSourceId: String) = "settings/add/$databaseId/$dataSourceId"
    const val DIAGNOSTICS = "diagnostics"
    const val SEARCH = "search"
    const val DDAY = "settings/dday"

    /** VR-02 뷰어('더 보기' 전체 화면). */
    const val VIEWER = "view/{viewId}"
    fun viewer(viewId: String) = "view/$viewId"
}

/**
 * [openDate]: 위젯에서 누른 날짜. 설정 화면에 있었더라도 월 화면으로 돌아와 그 날짜를 연다.
 * [safeMode]: 앞선 실행이 연달아 첫 화면 전에 끝났다. 월 화면 대신 진단 화면으로 시작한다(PF-10).
 * [failure]: 실행 중 DB를 열지 못하면 진단 화면으로 보낸다(PF-10).
 * [openTab]: 위젯에서 연 탭·칸(습관 위젯 → 기록 탭의 습관).
 * [openLedgerDate]: 가계부 위젯에서 누른 항목 있는 날. 가계부 칸이 그 날을 고른다(탭·칸은 [openTab]이 바꾼다).
 */
@Composable
fun NotionCalNavHost(
    openDate: LocalDate?,
    onOpenDateHandled: () -> Unit,
    safeMode: Boolean,
    failure: AppFailure?,
    openTab: HomeTarget? = null,
    onOpenTabHandled: () -> Unit = {},
    openLedgerDate: LocalDate? = null,
    onOpenLedgerDateHandled: () -> Unit = {},
    openDday: Boolean = false,
    onOpenDdayHandled: () -> Unit = {},
    openView: String? = null,
    onOpenViewHandled: () -> Unit = {},
) {
    val nav = rememberNavController()
    val home: HomeViewModel = hiltViewModel()
    val section by home.recordSection.collectAsStateWithLifecycle()
    val views by home.views.collectAsStateWithLifecycle()
    // 하단 탭: 사용자가 고른 보이기·순서(읽기 전에는 null이라 탭 틀을 그리지 않는다). 고른 탭이 없으면 첫 탭(시작 화면).
    val tabs by home.tabs.collectAsStateWithLifecycle()
    var chosenTab by rememberSaveable { mutableStateOf<HomeTab?>(null) }
    val tab = chosenTab ?: tabs?.first() ?: HomeTab.CALENDAR
    // 위젯 날짜를 누르면 달력 탭에서 그 날짜를 연다.
    LaunchedEffect(openDate) {
        if (openDate != null) chosenTab = HomeTab.CALENDAR
    }
    LaunchedEffect(openTab) {
        if (openTab != null) {
            chosenTab = openTab.tab
            openTab.section?.let(home::setRecordSection)
            nav.popBackStack(Routes.MONTH, inclusive = false)
            onOpenTabHandled()
        }
    }
    // MV-10: 검색 결과를 누르면 월 화면으로 돌아와 그 날짜를 연다(위젯 날짜와 같은 길).
    var searchDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    LaunchedEffect(openDate) {
        if (openDate != null) nav.popBackStack(Routes.MONTH, inclusive = false)
    }
    LaunchedEffect(openDday) {
        if (openDday) {
            nav.navigate(Routes.DDAY) { launchSingleTop = true }
            onOpenDdayHandled()
        }
    }
    LaunchedEffect(openView) {
        if (openView != null) {
            nav.navigate(Routes.viewer(openView)) { launchSingleTop = true }
            onOpenViewHandled()
        }
    }
    LaunchedEffect(failure) {
        if (failure != null && nav.currentDestination?.route != Routes.DIAGNOSTICS) {
            nav.navigate(Routes.DIAGNOSTICS) { launchSingleTop = true }
        }
    }
    NavHost(navController = nav, startDestination = if (safeMode) Routes.DIAGNOSTICS else Routes.MONTH) {
        composable(Routes.MONTH) {
            // 하단 탭 설정을 읽기 전에는 그리지 않는다(기본 달력을 잠깐 보였다가 다른 시작 탭으로 바뀌지 않게, DataStore라 바로 온다).
            if (tabs == null) return@composable
            val context = LocalContext.current
            val status = StatusActions(
                onOpenConnection = { nav.navigate(settingsRoute(SettingsTab.CONNECTION)) { launchSingleTop = true } },
                onOpenDatabase = { nav.navigate(settingsRoute(SettingsTab.DATABASE)) { launchSingleTop = true } },
                onOpenSettings = { nav.navigate(settingsRoute()) { launchSingleTop = true } },
                onReconnect = { db, ds -> nav.navigate(Routes.reconnect(db, ds)) { launchSingleTop = true } },
                onStartOnboarding = { nav.navigate(Routes.ONBOARDING) { launchSingleTop = true } },
            )
            // AX-06: 처음 실행(데이터베이스가 없고 온보딩을 끝내지 않음)이면 처음 설정을 한 번 연다.
            var onboardingChecked by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (!onboardingChecked) {
                    onboardingChecked = true
                    if (home.shouldOnboard()) nav.navigate(Routes.ONBOARDING) { launchSingleTop = true }
                }
            }
            // 기록·오늘 탭의 '데이터베이스 추가'는 설정 목록을 거치지 않고 추가 화면(노션 목록 고르기)으로 바로 간다.
            val openDatabase = { nav.navigate(Routes.ADD_DATABASE) { launchSingleTop = true } }
            var addEvent by rememberSaveable { mutableStateOf(false) }
            var pickingView by rememberSaveable { mutableStateOf(false) }
            val switcher: @Composable () -> Unit = { RecordSwitcher(section, onSelect = home::setRecordSection) }
            HomeTabs(
                tab = tab,
                onTabChange = { chosenTab = it },
                section = section,
                tabs = tabs ?: DEFAULT_TABS,
                hasViews = views.isNotEmpty(),
                onAdd = { kind ->
                    when (kind) {
                        // 달력 탭이면 앱 안 날짜 시트로(보고 있는 날), 다른 탭이면 위젯과 같은 빠른 추가 시트(오늘).
                        AddKind.EVENT -> if (tab == HomeTab.CALENDAR) addEvent = true else context.startActivity(QuickAdd.intent(context))
                        AddKind.LEDGER -> context.startActivity(ledgerInputIntent(context, LocalDate.now(APP_ZONE)))
                        AddKind.HABIT -> {
                            home.setRecordSection(RecordSection.HABIT)
                            chosenTab = HomeTab.RECORDS
                        }
                        AddKind.NOTION_ITEM -> views.singleOrNull()?.let { context.startActivity(viewAddIntent(context, it.viewId)) } ?: run { pickingView = true }
                    }
                },
                calendar = {
                    MonthRoute(
                        openDate = openDate ?: searchDate,
                        onOpenDateHandled = {
                            if (openDate != null) onOpenDateHandled() else searchDate = null
                        },
                        onOpenSearch = { nav.navigate(Routes.SEARCH) { launchSingleTop = true } },
                        addRequested = addEvent,
                        onAddHandled = { addEvent = false },
                        statusLine = { trailing -> AppStatus(status, trailing = trailing) },
                    )
                },
                today = {
                    TodayRoute(
                        actions = TodayActions(
                            onOpenEvent = { event -> context.startActivity(eventEditIntent(context, event.pageId, LocalDate.now(APP_ZONE))) },
                            onOpenCalendar = { chosenTab = HomeTab.CALENDAR },
                            onOpenHabits = {
                                home.setRecordSection(RecordSection.HABIT)
                                chosenTab = HomeTab.RECORDS
                            },
                            onOpenLedger = {
                                home.setRecordSection(RecordSection.LEDGER)
                                chosenTab = HomeTab.RECORDS
                            },
                            onOpenDdays = { nav.navigate(Routes.DDAY) { launchSingleTop = true } },
                            onOpenDatabaseSettings = openDatabase,
                        ),
                        statusLine = { AppStatus(status) },
                    )
                },
                records = { shown ->
                    when (shown) {
                        RecordSection.HABIT -> HabitRoute(
                            onOpenSettings = status.onOpenSettings,
                            onOpenDatabaseSettings = openDatabase,
                            titleSlot = switcher,
                            statusLine = { AppStatus(status) },
                        )
                        RecordSection.LEDGER -> LedgerRoute(
                            onOpenSettings = status.onOpenSettings,
                            onOpenDatabaseSettings = openDatabase,
                            openDate = openLedgerDate,
                            onOpenDateHandled = onOpenLedgerDateHandled,
                            titleSlot = switcher,
                            statusLine = { AppStatus(status) },
                        )
                    }
                },
                all = {
                    AllRoute(
                        onOpen = { category -> nav.navigate(settingsRoute(category)) { launchSingleTop = true } },
                        statusLine = { AppStatus(status) },
                    )
                },
            )
            if (pickingView) {
                ViewPickDialog(
                    views = views,
                    onPick = { view ->
                        pickingView = false
                        context.startActivity(viewAddIntent(context, view.viewId))
                    },
                    onDismiss = { pickingView = false },
                )
            }
        }
        composable(Routes.SEARCH) {
            SearchRoute(
                onBack = { nav.popBackStack() },
                onPick = { event ->
                    searchDate = event.startDate
                    nav.popBackStack(Routes.MONTH, inclusive = false)
                },
            )
        }
        composable(Routes.SETTINGS, arguments = listOf(navArgument("tab") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
            SettingsRoute(
                startTab = SettingsTab.fromId(entry.arguments?.getString("tab")),
                onBack = { nav.popBackStack() },
                onAddDatabase = { nav.navigate(Routes.ADD_DATABASE) },
                onAddView = { nav.navigate(Routes.ADD_VIEW) },
                onOpenRecipes = { nav.navigate(Routes.RECIPES) },
                onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) { launchSingleTop = true } },
                onOpenDday = { nav.navigate(Routes.DDAY) { launchSingleTop = true } },
                onReconnect = { db, ds -> nav.navigate(Routes.reconnect(db, ds)) { launchSingleTop = true } },
                onStartOnboarding = { nav.navigate(Routes.ONBOARDING) { launchSingleTop = true } },
            )
        }
        composable(Routes.VIEWER) {
            ViewerRoute(onBack = { nav.popBackStack() })
        }
        composable(Routes.DDAY) {
            DdayRoute(onBack = { nav.popBackStack() })
        }
        composable(Routes.ADD_VIEW) {
            AddViewRoute(onBack = { nav.popBackStack() })
        }
        composable(Routes.RECIPES) {
            RecipeRoute(onBack = { nav.popBackStack() }, onAddView = { nav.navigate(Routes.ADD_VIEW) })
        }
        composable(Routes.ADD_DATABASE) {
            AddDatabaseRoute(onDone = { nav.popBackStack() })
        }
        composable(Routes.ONBOARDING) {
            OnboardingRoute(
                onPickDatabase = { database -> nav.navigate(Routes.pick(database.databaseId, database.dataSourceId)) { launchSingleTop = true } },
                onAddByLink = { nav.navigate(Routes.ADD_DATABASE) { launchSingleTop = true } },
                onDone = { if (!nav.popBackStack(Routes.MONTH, inclusive = false)) nav.navigate(Routes.MONTH) { popUpTo(nav.graph.id) { inclusive = true } } },
            )
        }
        composable(Routes.PICK) { entry ->
            val db = entry.arguments?.getString("db")
            val ds = entry.arguments?.getString("ds")
            AddDatabaseRoute(onDone = { nav.popBackStack() }, preselect = if (db != null && ds != null) db to ds else null)
        }
        composable(Routes.RECONNECT) { entry ->
            val db = entry.arguments?.getString("db")
            val ds = entry.arguments?.getString("ds")
            AddDatabaseRoute(onDone = { nav.popBackStack() }, reconnect = if (db != null && ds != null) db to ds else null)
        }
        composable(Routes.DIAGNOSTICS) {
            val canGoBack = nav.previousBackStackEntry != null
            DiagnosticsRoute(
                onBack = if (canGoBack) ({ nav.popBackStack() }) else null,
                onContinue = {
                    nav.navigate(Routes.MONTH) {
                        popUpTo(nav.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}
