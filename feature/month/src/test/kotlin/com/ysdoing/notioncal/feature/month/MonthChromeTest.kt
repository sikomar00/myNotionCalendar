package com.ysdoing.notioncal.feature.month

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.test.core.app.ApplicationProvider
import com.ysdoing.notioncal.core.data.calendar.CalendarView
import com.ysdoing.notioncal.feature.quicksheet.QuickSheetStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** MV-11·AX-02: 상단바(필터·검색·오늘)와 한 번에 바꾸는 보기 전환, 회전 뒤에도 새 일정 시트가 남는지(SheetSaver). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h760dp-xxhdpi")
class MonthChromeTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun text(id: Int) = context.getString(id)

    private val selected = mutableListOf<CalendarView>()

    @Test
    fun viewSwitcherChangesTheViewInOneTap() {
        compose.setContent {
            MaterialTheme { CalendarViewSwitcher(view = CalendarView.MONTH, onSelect = { selected += it }) }
        }
        compose.onNodeWithText(text(R.string.view_month)).assertIsOn()
        compose.onNodeWithText(text(R.string.view_week)).assertIsOff().performClick()
        compose.onNodeWithText(text(R.string.view_three_day)).performClick()
        compose.onNodeWithText(text(R.string.view_agenda)).performClick()
        assertEquals(listOf(CalendarView.WEEK, CalendarView.THREE_DAY, CalendarView.AGENDA), selected)
    }

    private val taps = mutableListOf<String>()

    private fun showTopBar(pickable: Boolean = true, filterActive: Boolean = false) {
        compose.setContent {
            MaterialTheme {
                MonthTopBar(
                    title = "2026년 11월", pickable = pickable, filterActive = filterActive, today = LocalDate.of(2026, 11, 2),
                    onPickMonth = { taps += "pick" }, onFilter = { taps += "filter" }, onSearch = { taps += "search" }, onToday = { taps += "today" },
                )
            }
        }
    }

    @Test
    fun topBarButtonsCallBack() {
        showTopBar()
        compose.onNodeWithText("2026년 11월").performClick()
        compose.onNodeWithContentDescription(text(R.string.filter_title)).performClick()
        compose.onNodeWithContentDescription(text(R.string.search_title)).performClick()
        compose.onNodeWithContentDescription(text(R.string.month_today)).performClick()
        assertEquals(listOf("pick", "filter", "search", "today"), taps)
        compose.onNodeWithText("2").assertExists() // 오늘 아이콘 안의 날짜 숫자
    }

    @Test
    fun titleIsNotPickableOutsideMonthView() {
        showTopBar(pickable = false)
        compose.onNodeWithText("2026년 11월").performClick()
        assertEquals(emptyList<String>(), taps)
    }

    @Test
    fun filterButtonTellsWhenFilterHidesEvents() {
        showTopBar(filterActive = true)
        compose.onNodeWithContentDescription(text(R.string.filter_active)).assertExists()
    }

    private val scope = SaverScope { true }
    private fun roundTrip(start: QuickSheetStart?): QuickSheetStart? = with(SheetSaver) { restore(scope.save(start)!!) }

    @Test
    fun sheetStartsSurviveRotation() {
        val date = LocalDate.of(2026, 11, 2)
        assertEquals(QuickSheetStart.Add(date), roundTrip(QuickSheetStart.Add(date)))
        assertEquals(QuickSheetStart.Day(date), roundTrip(QuickSheetStart.Day(date)))
        assertEquals(QuickSheetStart.Edit("page-1"), roundTrip(QuickSheetStart.Edit("page-1")))
        assertNull(roundTrip(null))
    }
}
