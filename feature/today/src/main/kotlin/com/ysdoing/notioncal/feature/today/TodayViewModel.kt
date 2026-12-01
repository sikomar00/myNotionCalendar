package com.ysdoing.notioncal.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ysdoing.notioncal.core.data.AppHealth
import com.ysdoing.notioncal.core.data.CalendarEvent
import com.ysdoing.notioncal.core.data.EventRepository
import com.ysdoing.notioncal.core.data.EventWriter
import com.ysdoing.notioncal.core.data.SettingsRepository
import com.ysdoing.notioncal.core.data.dday.Dday
import com.ysdoing.notioncal.core.data.dday.DdayRepository
import com.ysdoing.notioncal.core.data.habit.HabitRepository
import com.ysdoing.notioncal.core.data.habit.HabitSummary
import com.ysdoing.notioncal.core.data.habit.ToggleResult
import com.ysdoing.notioncal.core.data.ledger.LedgerBoard
import com.ysdoing.notioncal.core.data.ledger.LedgerRepository
import com.ysdoing.notioncal.core.data.observeToday
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** 가계부를 등록했을 때 오늘 탭이 보이는 돈: 오늘 지출, 이번 주 지출, 이번 주 예산(없으면 null). */
data class TodayMoney(val todaySpend: Long, val weekSpend: Long, val weekBudget: Long?)

/** AX-11 오늘 탭이 그리는 것. 등록하지 않은 종류(습관·가계부)는 null/빈 목록이라 그 칸을 그리지 않는다. */
data class TodayState(
    val today: LocalDate,
    val events: List<CalendarEvent> = emptyList(),
    val habits: List<HabitSummary> = emptyList(),
    val money: TodayMoney? = null,
    /** 가까운 디데이(고정한 것 중 보이는 것, 가까운 순 최대 [MAX_DDAYS]개). */
    val ddays: List<Dday> = emptyList(),
) {
    val doneHabits: Int get() = habits.count { it.status.doneToday }
}

const val MAX_DDAYS = 3

/** 오늘 일정 순서: 종일 먼저, 그다음 시작 시각 순(같으면 제목). */
internal fun todayOrder(events: List<CalendarEvent>): List<CalendarEvent> =
    events.sortedWith(compareBy<CalendarEvent>({ !it.isAllDay && it.startTime != null }, { it.startTime }, { it.title }))

internal fun moneyOf(board: LedgerBoard): TodayMoney? {
    if (!board.registered) return null
    val summary = board.summary
    return TodayMoney(summary.days[board.today]?.spend ?: 0, summary.weekSpend, summary.weekBudget)
}

/**
 * AX-11 오늘 허브: 오늘 일정(완료 체크), 오늘 습관 체크, 오늘·이번 주 지출, 가까운 디데이.
 * Room만 읽고, 완료는 [EventWriter], 습관 체크는 [HabitRepository](둘 다 아웃박스)로 보낸다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val events: EventRepository,
    private val writer: EventWriter,
    private val habits: HabitRepository,
    private val ledger: LedgerRepository,
    private val ddays: DdayRepository,
    private val settings: SettingsRepository,
    private val health: AppHealth,
    clock: Clock,
) : ViewModel() {
    private val today = MutableStateFlow(habits.today())

    init {
        // 켜 둔 채 자정을 넘기면 새 날로.
        viewModelScope.launch { observeToday(clock).collect { today.value = it } }
    }

    /** null이면 아직 읽는 중. */
    val state: StateFlow<TodayState?> = today.flatMapLatest { day ->
        combine(
            events.observeRange(day, day),
            settings.settings,
            habits.observeBoard(day),
            ledger.observeBoard(YearMonth.from(day), day),
            ddays.observeVisible(day),
        ) { list, s, habitBoard, ledgerBoard, pinned ->
            // 달력의 숨긴 데이터베이스·속성 값은 따르되, 완료를 숨기는 설정은 따르지 않는다(체크하면 줄이 사라지지 않게).
            val shown = s.filter.copy(hideDone = false).apply(list.filter { it.occursOn(day) })
            TodayState(
                today = day,
                events = todayOrder(shown),
                habits = habitBoard.habits,
                money = moneyOf(ledgerBoard),
                ddays = pinned.take(MAX_DDAYS),
            )
        }
    }.flowOn(Dispatchers.Default)
        .catch { error -> health.report(error) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _habitBlocked = MutableStateFlow(false)

    /** 습관 연결 속성이 고장 나 체크를 막았다(안내 한 번). */
    val habitBlocked: StateFlow<Boolean> = _habitBlocked.asStateFlow()

    fun onResume() {
        today.value = habits.today()
    }

    fun setDone(event: CalendarEvent, done: Boolean) {
        viewModelScope.launch { writer.setDone(event.pageId, done) }
    }

    fun toggleHabit(habitId: String) {
        val day = today.value
        viewModelScope.launch {
            if (habits.toggle(habitId, day) == ToggleResult.BLOCKED) _habitBlocked.value = true
        }
    }

    fun dismissHabitBlocked() {
        _habitBlocked.value = false
    }
}
