package com.ysdoing.notioncal.feature.today

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.CalendarEvent
import com.ysdoing.notioncal.core.data.db.HabitEntity
import com.ysdoing.notioncal.core.data.dday.Dday
import com.ysdoing.notioncal.core.data.dday.DdayMath
import com.ysdoing.notioncal.core.data.dday.DdayMode
import com.ysdoing.notioncal.core.data.habit.HabitStats
import com.ysdoing.notioncal.core.data.habit.HabitSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** AX-11 오늘 탭: 오늘 일정(완료 체크), 오늘 습관 체크, 오늘·이번 주 지출, 가까운 디데이. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w384dp-h832dp-xxhdpi")
class TodayScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 1)

    private fun event(id: String, title: String, time: LocalTime? = null, done: Boolean = false) = CalendarEvent(
        pageId = id, dataSourceId = "ds", title = title, startDate = today, endDate = null,
        startTime = time?.let { today.atTime(it).atZone(APP_ZONE).toInstant() }, endTime = null,
        isAllDay = time == null, done = done, colorHex = "#0B6E99", sourceColorHex = "#0B6E99", url = "",
    )

    private fun habit(id: String, name: String, done: Boolean) = HabitSummary(
        HabitEntity(id, "hds", name, "💧", 7, true, null, null),
        HabitStats.status(if (done) setOf(today) else emptySet(), today, DayOfWeek.MONDAY, 7, null),
    )

    private val full = TodayState(
        today = today,
        events = listOf(event("e1", "회의", LocalTime.of(14, 0)), event("e2", "보고서", done = true)),
        habits = listOf(habit("h1", "물 마시기", done = false), habit("h2", "운동", done = true)),
        money = TodayMoney(todaySpend = 12_000, weekSpend = 85_000, weekBudget = 100_000),
        ddays = listOf(Dday("d1", "시험", today.plusDays(12), null, DdayMode.DOWN, 7, null, DdayMath.label(today.plusDays(12), null, today, DdayMode.DOWN))),
    )

    @Test
    fun everySectionShowsWhatIsDueToday() {
        val toggled = mutableListOf<Pair<String, Boolean>>()
        val habits = mutableListOf<String>()
        var ledger = 0
        compose.setContent {
            MaterialTheme {
                TodayScreen(full, TodayActions(onOpenLedger = { ledger++ }), onToggleEvent = { e, d -> toggled += e.pageId to d }, onToggleHabit = { habits += it })
            }
        }
        compose.onNodeWithText("12월 1일 화요일").assertExists()
        compose.onNodeWithText("1/2 끝냄").assertExists()
        compose.onNodeWithContentDescription("회의 완료 표시").performClick()
        assertEquals(listOf("e1" to true), toggled)

        compose.onNodeWithTag("todayHabit_h1").performClick()
        assertEquals(listOf("h1"), habits)

        compose.onNodeWithText("12,000원").assertExists()
        compose.onNodeWithText("주 예산 100,000원 · 15,000원 남았어요").assertExists()
        compose.onNodeWithTag("todayMoneyHeader").performClick()
        assertEquals(1, ledger)

        compose.onNodeWithText("D-12").assertExists()
        // 습관·가계부가 모두 있으면 '더하면 보여요' 안내는 없다.
        compose.onNodeWithTag("todayMore").assertDoesNotExist()
    }

    @Test
    fun unregisteredKindsAreLeftOutWithOneHint() {
        var opened = 0
        compose.setContent {
            MaterialTheme {
                TodayScreen(TodayState(today = today), TodayActions(onOpenDatabaseSettings = { opened++ }), onToggleEvent = { _, _ -> }, onToggleHabit = {})
            }
        }
        compose.onNodeWithText("오늘은 일정이 없어요. + 버튼으로 바로 더할 수 있어요.").assertExists()
        compose.onNodeWithText("오늘 습관").assertDoesNotExist()
        compose.onNodeWithText("지출").assertDoesNotExist()
        compose.onNodeWithTag("todayMore").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun allDayComesFirstThenByTime() {
        val order = todayOrder(listOf(event("a", "오후", LocalTime.of(15, 0)), event("b", "종일"), event("c", "아침", LocalTime.of(8, 0))))
        assertEquals(listOf("b", "c", "a"), order.map { it.pageId })
        assertEquals("12,000원", won(12_000))
    }
}
