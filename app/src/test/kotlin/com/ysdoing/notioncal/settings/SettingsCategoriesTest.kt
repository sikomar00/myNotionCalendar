package com.ysdoing.notioncal.settings

import com.ysdoing.notioncal.core.data.SettingsTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11f ST-02·03·05: 날씨는 표시, 디데이는 데이터베이스(2026-11-03 결정). 첫 카테고리는 바로가기 인자 > 토큰 없음이면 연결 >
 * (토큰은 있는데 DB가 없으면 데이터베이스) > 마지막으로 본 카테고리. 문제 배지는 조건이 있는 카테고리에만 붙는다.
 */
class SettingsCategoriesTest {
    private val ok = SettingsFacts(tokenSaved = true, connectionFailed = false, schemaProblem = false, remindersBlocked = false, syncProblem = null)

    @Test
    fun everyCategoryHasItsOwnItemsInTheOrderTheyAreDeclared() {
        SettingsTab.entries.forEach { tab -> assertTrue("$tab 항목이 없다", itemsOf(tab).isNotEmpty()) }
        assertEquals(SettingsItem.entries.toList(), SettingsTab.entries.flatMap(::itemsOf)) // 카테고리 순서로 모아도 전체가 그대로(항목이 어느 한 곳에 몰리지 않는다)
    }

    @Test
    fun weatherIsUnderDisplayAndDdayUnderDatabases() {
        assertEquals(SettingsTab.DISPLAY, SettingsItem.WEATHER.tab)
        assertEquals(SettingsTab.DATABASE, SettingsItem.DDAY.tab)
        assertEquals(SettingsTab.CONNECTION, SettingsItem.TOKEN.tab)
        assertEquals(SettingsTab.NOTIFICATIONS, SettingsItem.REMINDERS.tab)
        assertEquals(SettingsTab.NOTIFICATIONS, SettingsItem.SYNC_INTERVAL.tab) // 알림·동기화 한 페이지
        assertEquals(SettingsTab.ABOUT, SettingsItem.DIAGNOSTICS.tab)
    }

    @Test
    fun cardGroupsCoverEveryItemOnceInOrder() {
        // 토스·카카오식 카드 묶음(2026-12-01): 카드를 이어 붙이면 그 카테고리 항목이 순서대로 한 번씩 나온다.
        SettingsTab.entries.forEach { tab -> assertEquals("$tab", itemsOf(tab), pageGroups(tab).flatMap { it.items }) }
        val display = pageGroups(SettingsTab.DISPLAY)
        assertEquals(4, display.size) // 달력·색·날씨·하단 탭
        assertEquals(listOf(SettingsItem.WEEK_START, SettingsItem.HIDE_DONE, SettingsItem.HOLIDAYS, SettingsItem.WEEK_NUMBERS), display.first().items)
        assertEquals(2, pageGroups(SettingsTab.NOTIFICATIONS).size) // 알림, 동기화 두 카드
        // 스스로 카드를 그리는 항목(그릴 것이 없으면 카드도 없음)은 묶음에 혼자 있다.
        SettingsTab.entries.flatMap(::pageGroups).filter { !it.framed }.forEach { assertEquals(1, it.items.size) }
        assertFalse(pageGroups(SettingsTab.DATABASE).single { SettingsItem.DEFAULT_DATABASE in it.items }.framed)
    }

    @Test
    fun theStartTabPrefersTheShortcutThenAMissingTokenThenNoDatabasesThenTheLastOne() {
        assertEquals(SettingsTab.NOTIFICATIONS, settingsStartTab(SettingsTab.NOTIFICATIONS, tokenSaved = false, hasSources = false, last = SettingsTab.ABOUT))
        assertEquals(SettingsTab.CONNECTION, settingsStartTab(null, tokenSaved = false, hasSources = true, last = SettingsTab.NOTIFICATIONS))
        assertEquals(SettingsTab.DATABASE, settingsStartTab(null, tokenSaved = true, hasSources = false, last = SettingsTab.ABOUT)) // 토큰은 있는데 DB가 없다
        assertEquals(SettingsTab.NOTIFICATIONS, settingsStartTab(null, tokenSaved = true, hasSources = true, last = SettingsTab.NOTIFICATIONS))
        assertEquals(SettingsTab.CONNECTION, settingsStartTab(null, tokenSaved = true, hasSources = true, last = null)) // 첫 실행
    }

    @Test
    fun badgesFollowTheirConditions() {
        assertEquals(emptySet<SettingsTab>(), settingsBadges(ok))
        assertEquals(setOf(SettingsTab.CONNECTION), settingsBadges(ok.copy(tokenSaved = false)))
        assertEquals(setOf(SettingsTab.CONNECTION), settingsBadges(ok.copy(connectionFailed = true)))
        assertEquals(setOf(SettingsTab.CONNECTION), settingsBadges(ok.copy(syncProblem = SyncProblem.AUTH))) // 월 화면 인증 배너와 같은 근거
        assertEquals(setOf(SettingsTab.DATABASE), settingsBadges(ok.copy(schemaProblem = true)))
        assertEquals(setOf(SettingsTab.DATABASE), settingsBadges(ok.copy(syncProblem = SyncProblem.NOT_SHARED)))
        assertEquals(setOf(SettingsTab.NOTIFICATIONS), settingsBadges(ok.copy(syncProblem = SyncProblem.OTHER))) // 동기화는 알림·동기화 페이지
        assertEquals(setOf(SettingsTab.NOTIFICATIONS), settingsBadges(ok.copy(remindersBlocked = true)))
        assertEquals(emptySet<SettingsTab>(), settingsBadges(ok.copy(tokenSaved = null))) // 아직 모르면 붙이지 않는다
        assertEquals(
            setOf(SettingsTab.CONNECTION, SettingsTab.DATABASE, SettingsTab.NOTIFICATIONS),
            settingsBadges(SettingsFacts(tokenSaved = false, connectionFailed = true, schemaProblem = true, remindersBlocked = true, syncProblem = null)),
        )
    }

    @Test
    fun theLatestSyncResultMapsToAProblemKind() {
        assertEquals(null, syncProblemOf(null))
        assertEquals(null, syncProblemOf("OK" to null))
        assertEquals(SyncProblem.AUTH, syncProblemOf("ERROR" to "Unauthorized"))
        assertEquals(SyncProblem.NOT_SHARED, syncProblemOf("ERROR" to "NotShared"))
        assertEquals(SyncProblem.OTHER, syncProblemOf("ERROR" to "Network"))
        assertEquals(SyncProblem.OTHER, syncProblemOf("ERROR" to null))
    }
}
