package com.ysdoing.notioncal

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.ysdoing.notioncal.core.designsystem.ListRow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import com.ysdoing.notioncal.core.data.RecordSection
import com.ysdoing.notioncal.core.designsystem.NotionIcons

/**
 * AX-01 하단 탭: 📅 달력(첫 화면) · 🏠 오늘(AX-11 오늘 허브) · 🗂 기록(습관·가계부) · ☰ 전체(설정·도움말).
 * 서랍은 없앴고 설정으로 가는 길은 '전체' 탭 하나다.
 */
enum class HomeTab { CALENDAR, TODAY, RECORDS, ALL }

/** 위젯·바로가기가 여는 곳(탭 + 기록 칸). */
enum class HomeTarget(val tab: HomeTab, val section: RecordSection?) {
    CALENDAR(HomeTab.CALENDAR, null),
    HABIT(HomeTab.RECORDS, RecordSection.HABIT),
    LEDGER(HomeTab.RECORDS, RecordSection.LEDGER),
}

/** AX-07 + 버튼 메뉴의 항목. */
enum class AddKind { EVENT, LEDGER, HABIT, NOTION_ITEM }

/** 메뉴 순서: 지금 탭에 맞는 항목이 맨 위, 나머지는 기본 순서. 등록한 노션 보기가 없으면 '노션 항목'은 뺀다. */
fun addMenuOrder(tab: HomeTab, section: RecordSection, hasViews: Boolean): List<AddKind> {
    val first = when (tab) {
        HomeTab.CALENDAR, HomeTab.TODAY -> AddKind.EVENT
        HomeTab.RECORDS -> if (section == RecordSection.LEDGER) AddKind.LEDGER else AddKind.HABIT
        HomeTab.ALL -> AddKind.EVENT
    }
    return (listOf(first) + AddKind.entries.filterNot { it == first }).filter { hasViews || it != AddKind.NOTION_ITEM }
}

/**
 * 하단 탭으로 달력·기록·전체를 오간다. 탭마다 저장 상태를 따로 두어(SaveableStateHolder) 기록 탭에 다녀와도 달력의
 * 보던 달·보기가 그대로다. 아래 시스템 막대 인셋은 탭 막대가 맡고, 안쪽 화면의 Scaffold는 남은 인셋만 쓴다(consumeWindowInsets).
 * + 버튼 메뉴(AX-07)는 모든 탭에 같고, 내용을 아래로 밀면 숨고 위로 밀면 보인다(AX-10).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeTabs(
    tab: HomeTab,
    onTabChange: (HomeTab) -> Unit,
    section: RecordSection,
    calendar: @Composable () -> Unit,
    today: @Composable () -> Unit = {},
    records: @Composable (RecordSection) -> Unit,
    all: @Composable () -> Unit,
    hasViews: Boolean = false,
    onAdd: (AddKind) -> Unit = {},
) {
    val holder = rememberSaveableStateHolder()
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var fabVisible by remember { mutableStateOf(true) }
    val fabScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -FAB_SCROLL_SLOP) fabVisible = false else if (available.y > FAB_SCROLL_SLOP) fabVisible = true
                return Offset.Zero
            }
        }
    }
    // 열린 + 메뉴는 뒤로 가기로 먼저 닫는다. 기록·전체 탭에서 뒤로 가면 앱을 닫지 않고 시작 탭(달력)으로 간다(Material 하단 탭 규칙).
    BackHandler(enabled = tab != HomeTab.CALENDAR && !menuOpen) { onTabChange(HomeTab.CALENDAR) }
    BackHandler(enabled = menuOpen) { menuOpen = false }
    Scaffold(
        bottomBar = {
            NavigationBar {
                TabItem(HomeTab.CALENDAR, tab, Icons.Outlined.DateRange, R.string.tab_calendar, "tabCalendar", onTabChange)
                TabItem(HomeTab.TODAY, tab, Icons.Outlined.Home, R.string.tab_today, "tabToday", onTabChange)
                TabItem(HomeTab.RECORDS, tab, Icons.Outlined.CheckCircle, R.string.tab_records, "tabRecords", onTabChange)
                TabItem(HomeTab.ALL, tab, Icons.Outlined.Menu, R.string.tab_all, "tabAll", onTabChange)
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            // AX-08: 탭을 바꾸면 겹쳐 사라지고 나타난다(표준 모션의 효과 속도, 애니메이션 배율 0이면 바로 바뀜).
            val motion = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.nestedScroll(fabScroll),
                transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
                label = "homeTab",
            ) { shown ->
                when (shown) {
                    HomeTab.CALENDAR -> holder.SaveableStateProvider(shown.name) { calendar() }
                    HomeTab.TODAY -> holder.SaveableStateProvider(shown.name) { today() }
                    // 습관·가계부도 칸마다 저장 상태를 따로 둔다(가계부에서 보던 달이 습관에 다녀와도 그대로).
                    HomeTab.RECORDS -> holder.SaveableStateProvider("${shown.name}_${section.name}") { records(section) }
                    HomeTab.ALL -> holder.SaveableStateProvider(shown.name) { all() }
                }
            }
            AddMenu(
                items = addMenuOrder(tab, section, hasViews),
                open = menuOpen,
                visible = fabVisible,
                onOpenChange = { menuOpen = it },
                onPick = { kind ->
                    menuOpen = false
                    onAdd(kind)
                },
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItem(
    item: HomeTab,
    selected: HomeTab,
    icon: ImageVector,
    label: Int,
    tag: String,
    onTabChange: (HomeTab) -> Unit,
) {
    NavigationBarItem(
        selected = selected == item,
        onClick = { onTabChange(item) },
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(stringResource(label)) },
        modifier = Modifier.testTag(tag),
    )
}

/** AX-07 + 버튼 메뉴(M3 Expressive FAB 메뉴). 누르면 + 가 × 로 바뀌며 항목이 펼쳐진다. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddMenu(
    items: List<AddKind>,
    open: Boolean,
    visible: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onPick: (AddKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.add_menu)
    val openState = stringResource(if (open) R.string.add_menu_open else R.string.add_menu_closed)
    FloatingActionButtonMenu(
        expanded = open,
        modifier = modifier,
        button = {
            ToggleFloatingActionButton(
                checked = open,
                onCheckedChange = onOpenChange,
                modifier = Modifier
                    .semantics {
                        traversalIndex = -1f
                        contentDescription = label
                        stateDescription = openState
                    }
                    .testTag("addFab")
                    .animateFloatingActionButton(visible = visible || open, alignment = Alignment.BottomEnd),
            ) {
                Icon(
                    if (checkedProgress > 0.5f) Icons.Outlined.Close else Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.animateIcon({ checkedProgress }),
                )
            }
        },
    ) {
        items.forEach { kind ->
            FloatingActionButtonMenuItem(
                onClick = { onPick(kind) },
                text = { Text(stringResource(kind.label())) },
                icon = { Icon(kind.icon(), contentDescription = null) },
                modifier = Modifier.testTag("add_${kind.name}"),
            )
        }
    }
}

private fun AddKind.label(): Int = when (this) {
    AddKind.EVENT -> R.string.add_event
    AddKind.LEDGER -> R.string.add_ledger
    AddKind.HABIT -> R.string.add_habit
    AddKind.NOTION_ITEM -> R.string.add_notion_item
}

private fun AddKind.icon(): ImageVector = when (this) {
    AddKind.EVENT -> Icons.Outlined.DateRange
    AddKind.LEDGER -> NotionIcons.Wallet
    AddKind.HABIT -> Icons.Outlined.CheckCircle
    AddKind.NOTION_ITEM -> Icons.AutoMirrored.Outlined.List
}

/**
 * AX-01 기록 탭 위쪽의 연결형 버튼 묶음(습관 | 가계부). 고른 칸은 기억한다(부르는 쪽이 저장).
 * 위쪽 막대의 제목 자리에 들어간다.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecordSwitcher(section: RecordSection, onSelect: (RecordSection) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.testTag("recordSwitcher"), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        ToggleButton(
            checked = section == RecordSection.HABIT,
            onCheckedChange = { onSelect(RecordSection.HABIT) },
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            modifier = Modifier.testTag("recordHabit"),
        ) { Text(stringResource(R.string.tab_habit)) }
        ToggleButton(
            checked = section == RecordSection.LEDGER,
            onCheckedChange = { onSelect(RecordSection.LEDGER) },
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            modifier = Modifier.testTag("recordLedger"),
        ) { Text(stringResource(R.string.tab_ledger)) }
    }
}

/** AX-07 '노션 항목': 등록한 보기가 둘 이상이면 어느 보기에 추가할지 고른다(하나면 바로 연다). */
@Composable
fun ViewPickDialog(views: List<AddableView>, onPick: (AddableView) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_pick_view)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                views.forEach { view -> ListRow(title = view.name, onClick = { onPick(view) }) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_pick_cancel)) } },
    )
}

/** 손떨림 정도의 스크롤로는 + 버튼을 숨기거나 보이지 않는다(px). */
private const val FAB_SCROLL_SLOP = 4f
