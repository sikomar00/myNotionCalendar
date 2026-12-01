package com.ysdoing.notioncal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 하단 탭 보이기·순서 고치기의 규칙. */
class HomeTabsModelTest {
    private val c = HomeTab.CALENDAR
    private val t = HomeTab.TODAY
    private val r = HomeTab.RECORDS
    private val a = HomeTab.ALL

    @Test
    fun savedTabsAreCleanedUp() {
        assertEquals(DEFAULT_TABS, visibleTabs(null))
        assertEquals(listOf(t, c, a), visibleTabs(listOf("TODAY", "CALENDAR", "ALL")))
        // 모르는 이름·중복은 빼고, '전체'가 없으면 끝에 붙인다.
        assertEquals(listOf(r, a), visibleTabs(listOf("RECORDS", "OLD_TAB", "RECORDS")))
        // '전체'만 남으면 달력을 앞에 둔다.
        assertEquals(listOf(c, a), visibleTabs(listOf("ALL")))
        // '전체'를 앞에 둘 수도 있다(사용자가 고른 순서).
        assertEquals(listOf(a, t), visibleTabs(listOf("ALL", "TODAY")))
    }

    @Test
    fun allAndTheLastOtherTabCannotBeHidden() {
        assertFalse(canHide(DEFAULT_TABS, a))
        assertTrue(canHide(DEFAULT_TABS, c))
        assertFalse(canHide(listOf(t, a), t))
        assertEquals(listOf(t, a), toggleTab(listOf(t, a), t, on = false))
        assertEquals(listOf(c, r, a), toggleTab(DEFAULT_TABS, t, on = false))
    }

    @Test
    fun turningATabOnPutsItBeforeAll() {
        assertEquals(listOf(c, r, t, a), toggleTab(listOf(c, r, a), t, on = true))
        assertEquals(listOf(a, t, c), toggleTab(listOf(a, t), c, on = true))
    }

    @Test
    fun movingSwapsWithTheNeighbourAndStopsAtTheEnds() {
        assertEquals(listOf(t, c, r, a), moveTab(DEFAULT_TABS, t, -1))
        assertEquals(listOf(c, t, a, r), moveTab(DEFAULT_TABS, r, 1))
        assertEquals(DEFAULT_TABS, moveTab(DEFAULT_TABS, c, -1))
        assertEquals(DEFAULT_TABS, moveTab(DEFAULT_TABS, a, 1))
    }
}
