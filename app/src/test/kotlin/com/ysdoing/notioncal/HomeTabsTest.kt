package com.ysdoing.notioncal

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import com.ysdoing.notioncal.core.data.RecordSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** AX-01 하단 탭(달력·기록·전체), 기록 탭의 습관·가계부 전환, AX-07 + 버튼 메뉴. */
@RunWith(RobolectricTestRunner::class)
class HomeTabsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val added = mutableListOf<AddKind>()

    private fun show(hasViews: Boolean = true, tabs: List<HomeTab> = DEFAULT_TABS) {
        compose.setContent {
            var tab by rememberSaveable { mutableStateOf(tabs.first()) }
            var section by rememberSaveable { mutableStateOf(RecordSection.HABIT) }
            MaterialTheme {
                HomeTabs(
                    tab = tab,
                    onTabChange = { tab = it },
                    section = section,
                    tabs = tabs,
                    hasViews = hasViews,
                    onAdd = { added += it },
                    calendar = {
                        var month by rememberSaveable { mutableIntStateOf(10) }
                        Button(onClick = { month++ }) { Text("${month}월") }
                    },
                    records = { shown ->
                        RecordSwitcher(shown, onSelect = { section = it })
                        Text(if (shown == RecordSection.HABIT) "습관 화면" else "가계부 화면")
                    },
                    today = { Text("오늘 화면") },
                    all = { Text("전체 화면") },
                )
            }
        }
    }

    @Test
    fun calendarStateSurvivesTabSwitch() {
        show()
        compose.onNodeWithText("10월").performClick()
        compose.onNodeWithText("11월").assertExists()

        compose.onNodeWithTag("tabRecords").performClick()
        compose.onNodeWithText("습관 화면").assertExists()
        compose.onNodeWithText("11월").assertDoesNotExist()

        compose.onNodeWithTag("tabToday").performClick()
        compose.onNodeWithText("오늘 화면").assertExists()

        compose.onNodeWithTag("tabAll").performClick()
        compose.onNodeWithText("전체 화면").assertExists()

        compose.onNodeWithTag("tabCalendar").performClick()
        compose.onNodeWithText("11월").assertExists()
    }

    @Test
    fun recordsSwitchBetweenHabitAndLedgerWithOneTap() {
        show()
        compose.onNodeWithTag("tabRecords").performClick()
        compose.onNodeWithTag("recordLedger").performClick()
        compose.onNodeWithText("가계부 화면").assertExists()
        compose.onNodeWithTag("recordHabit").performClick()
        compose.onNodeWithText("습관 화면").assertExists()
    }

    @Test
    fun backFromRecordsOrAllReturnsToTheCalendarTabFirst() {
        // Material 하단 탭: 시작 탭이 아니면 뒤로가기는 앱을 닫지 않고 시작 탭(달력)으로 간다.
        show()
        compose.onNodeWithTag("tabAll").performClick()
        compose.onNodeWithText("전체 화면").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("10월").assertExists()
        assertFalse(compose.activity.isFinishing)

        // 달력 탭에서는 뒤로가기를 가로채지 않는다(앱의 원래 동작대로 닫힌다).
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertTrue(compose.activity.isFinishing)
    }

    @Test
    fun theAddMenuIsOnEveryTabAndBackClosesItFirst() {
        show()
        compose.onNodeWithTag("add_EVENT").assertIsNotDisplayed()
        compose.onNodeWithTag("addFab").performClick()
        compose.onNodeWithTag("add_NOTION_ITEM").assertIsDisplayed()
        // 열린 메뉴는 뒤로 가기로 먼저 닫힌다(앱을 닫지 않는다).
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertFalse(compose.activity.isFinishing)
        compose.onNodeWithTag("add_EVENT").assertIsNotDisplayed()

        compose.onNodeWithTag("tabRecords").performClick()
        compose.onNodeWithTag("addFab").performClick()
        compose.onNodeWithTag("add_LEDGER").performClick()
        assertEquals(listOf(AddKind.LEDGER), added)
    }

    @Test
    fun theCurrentTabsItemComesFirstAndNotionItemNeedsAView() {
        assertEquals(AddKind.EVENT, addMenuOrder(HomeTab.CALENDAR, RecordSection.HABIT, hasViews = true).first())
        assertEquals(AddKind.EVENT, addMenuOrder(HomeTab.TODAY, RecordSection.LEDGER, hasViews = true).first())
        assertEquals(AddKind.HABIT, addMenuOrder(HomeTab.RECORDS, RecordSection.HABIT, hasViews = true).first())
        assertEquals(AddKind.LEDGER, addMenuOrder(HomeTab.RECORDS, RecordSection.LEDGER, hasViews = true).first())
        assertEquals(4, addMenuOrder(HomeTab.ALL, RecordSection.HABIT, hasViews = true).toSet().size)
        assertFalse(AddKind.NOTION_ITEM in addMenuOrder(HomeTab.CALENDAR, RecordSection.HABIT, hasViews = false))
    }

    @Test
    fun theUsersTabsAndOrderAreShownAndBackGoesToTheFirstTab() {
        // 오늘을 맨 앞에, 기록은 숨김: 시작 화면은 오늘이고 뒤로 가기도 오늘로 간다.
        show(tabs = listOf(HomeTab.TODAY, HomeTab.CALENDAR, HomeTab.ALL))
        compose.onNodeWithText("오늘 화면").assertExists()
        compose.onNodeWithTag("tabRecords").assertDoesNotExist()
        compose.onNodeWithTag("tabCalendar").performClick()
        compose.onNodeWithText("10월").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("오늘 화면").assertExists()
        assertFalse(compose.activity.isFinishing)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertTrue(compose.activity.isFinishing)
    }
}
