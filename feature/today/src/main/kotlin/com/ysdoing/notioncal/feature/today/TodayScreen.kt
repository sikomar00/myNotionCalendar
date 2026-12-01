package com.ysdoing.notioncal.feature.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ysdoing.notioncal.core.data.CalendarEvent
import com.ysdoing.notioncal.core.data.dday.Dday
import com.ysdoing.notioncal.core.data.habit.HabitSummary
import com.ysdoing.notioncal.feature.quicksheet.DayList
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** 오늘 탭에서 다른 화면으로 가는 길. */
class TodayActions(
    val onOpenEvent: (CalendarEvent) -> Unit = {},
    val onOpenCalendar: () -> Unit = {},
    val onOpenHabits: () -> Unit = {},
    val onOpenLedger: () -> Unit = {},
    val onOpenDdays: () -> Unit = {},
    val onOpenDatabaseSettings: () -> Unit = {},
)

@Composable
fun TodayRoute(
    actions: TodayActions,
    statusLine: @Composable () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val blocked by viewModel.habitBlocked.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    TodayScreen(
        state = state,
        actions = actions,
        onToggleEvent = viewModel::setDone,
        onToggleHabit = viewModel::toggleHabit,
        habitBlocked = blocked,
        onHabitBlockedShown = viewModel::dismissHabitBlocked,
        statusLine = statusLine,
    )
}

private val dateTitle = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)

/** AX-11 오늘 허브. 카드는 일정 → 습관 → 지출 → 디데이 순이고 등록하지 않은 종류의 카드는 그리지 않는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayState?,
    actions: TodayActions,
    onToggleEvent: (CalendarEvent, Boolean) -> Unit,
    onToggleHabit: (String) -> Unit,
    habitBlocked: Boolean = false,
    onHabitBlockedShown: () -> Unit = {},
    statusLine: @Composable () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    val blockedText = stringResource(R.string.today_habit_blocked)
    LaunchedEffect(habitBlocked) {
        if (habitBlocked) {
            onHabitBlockedShown()
            snackbar.showSnackbar(blockedText)
        }
    }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(stringResource(R.string.today_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            if (state != null) {
                                val day = state.today
                                Text(
                                    "${day.format(dateTitle)} ${day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.KOREAN)}",
                                    modifier = Modifier.padding(start = 10.dp, bottom = 2.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                )
                statusLine()
            }
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 72.dp)) },
    ) { padding ->
        if (state == null) return@Scaffold
        // 아래 96dp: 탭 공용 + 버튼(56dp+여백 16dp)이 마지막 줄을 가리지 않게 넉넉히(AX-10).
        LazyColumn(
            Modifier.padding(padding).fillMaxSize().testTag("todayList"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "events") { EventsCard(state.events, actions, onToggleEvent) }
            if (state.habits.isNotEmpty()) item(key = "habits") { HabitsCard(state, actions.onOpenHabits, onToggleHabit) }
            state.money?.let { money -> item(key = "money") { MoneyCard(money, actions.onOpenLedger) } }
            if (state.ddays.isNotEmpty()) item(key = "ddays") { DdayCard(state.ddays, actions.onOpenDdays) }
            if (state.habits.isEmpty() || state.money == null) {
                item(key = "more") {
                    TextButton(onClick = actions.onOpenDatabaseSettings, modifier = Modifier.testTag("todayMore")) {
                        Text(stringResource(R.string.today_more_sources))
                    }
                }
            }
        }
    }
}

/** 카드 머리: 제목 · 요약(오른쪽). 머리를 누르면 그 기능의 전체 화면으로 간다. */
@Composable
private fun CardHeader(title: String, summary: String?, onClick: () -> Unit, tag: String) {
    val description = stringResource(R.string.today_open_section, title)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = listOfNotNull(title, summary, description).joinToString(", ") }
            .padding(horizontal = 16.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (summary != null) Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(" ›", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EventsCard(events: List<CalendarEvent>, actions: TodayActions, onToggle: (CalendarEvent, Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    ElevatedCard(Modifier.fillMaxWidth()) {
        val summary = if (events.isEmpty()) null else stringResource(R.string.today_events_done, events.count { it.done }, events.size)
        CardHeader(stringResource(R.string.today_events), summary, actions.onOpenCalendar, "todayEventsHeader")
        if (events.isEmpty()) {
            Text(
                stringResource(R.string.today_events_empty),
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            DayList(
                events = events,
                onToggle = { event, done ->
                    // UX-14: 완료는 확인, 완료 풀기는 끔 햅틱.
                    haptic.performHapticFeedback(if (done) HapticFeedbackType.Confirm else HapticFeedbackType.ToggleOff)
                    onToggle(event, done)
                },
                onOpen = actions.onOpenEvent,
                modifier = Modifier.padding(start = 4.dp, end = 16.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun HabitsCard(state: TodayState, onOpen: () -> Unit, onToggle: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    ElevatedCard(Modifier.fillMaxWidth()) {
        CardHeader(stringResource(R.string.today_habits), stringResource(R.string.today_habits_done, state.doneHabits, state.habits.size), onOpen, "todayHabitsHeader")
        Column(Modifier.padding(bottom = 8.dp)) {
            state.habits.forEach { summary -> HabitLine(summary) { done ->
                haptic.performHapticFeedback(if (done) HapticFeedbackType.Confirm else HapticFeedbackType.ToggleOff)
                onToggle(summary.habit.pageId)
            } }
        }
    }
}

@Composable
private fun HabitLine(summary: HabitSummary, onToggle: (Boolean) -> Unit) {
    val habit = summary.habit
    val done = summary.status.doneToday
    val name = listOfNotNull(habit.emoji?.takeIf { it.isNotBlank() }, habit.name).joinToString(" ")
    val label = stringResource(R.string.today_habit_check, habit.name)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Checkbox) { onToggle(!done) }
            .semantics { contentDescription = label }.padding(start = 4.dp, end = 16.dp).testTag("todayHabit_${habit.pageId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = done, onCheckedChange = null, modifier = Modifier.padding(horizontal = 12.dp))
        Text(
            name,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            stringResource(R.string.today_habit_week, summary.status.weekCount, summary.status.weekTarget),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun won(amount: Long): String = "%,d원".format(amount)

@Composable
private fun MoneyCard(money: TodayMoney, onOpen: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        CardHeader(stringResource(R.string.today_money), null, onOpen, "todayMoneyHeader")
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MoneyLine(stringResource(R.string.today_money_today), won(money.todaySpend), "todaySpend")
            MoneyLine(stringResource(R.string.today_money_week), won(money.weekSpend), "weekSpend")
            money.weekBudget?.takeIf { it > 0 }?.let { budget ->
                val left = budget - money.weekSpend
                LinearProgressIndicator(
                    progress = { (money.weekSpend.toFloat() / budget).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = if (left < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
                Text(
                    if (left >= 0) stringResource(R.string.today_money_left, won(budget), won(left)) else stringResource(R.string.today_money_over, won(budget), won(-left)),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (left < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("weekBudget"),
                )
            }
        }
    }
}

@Composable
private fun MoneyLine(label: String, value: String, tag: String) {
    Row(Modifier.fillMaxWidth().testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DdayCard(ddays: List<Dday>, onOpen: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        CardHeader(stringResource(R.string.today_ddays), null, onOpen, "todayDdaysHeader")
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ddays.forEach { dday ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(dday.title.orEmpty(), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        dday.label?.main.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
