package com.ysdoing.notioncal.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ysdoing.notioncal.core.data.SettingsTab
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** AX-03 '전체' 탭: 카테고리 6개(알림·동기화는 한 줄)가 목록 줄이고, 위젯 줄은 스크롤 없이 보이며, 문제 있는 줄은 '문제 있음'으로 읽힌다. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w384dp-h832dp-xxhdpi")
class AllScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<SettingsTab>()

    private fun show(facts: SettingsFacts = SettingsFacts(true, false, false, false, null), sources: Int = 2) {
        compose.setContent {
            MaterialTheme {
                AllScreen(AllSummary(facts, sources, remindersEnabled = false, syncIntervalMinutes = 30), onOpen = { opened += it })
            }
        }
    }

    @Test
    fun everyCategoryIsARowAndTheWidgetRowNeedsNoScroll() {
        show()
        ALL_ROWS.forEach { compose.onNodeWithTag("all_${it.id}").assertExists() }
        assertEquals(SettingsTab.entries.toSet(), ALL_ROWS.toSet())
        compose.onNodeWithTag("all_widgets").assertIsDisplayed()
        compose.onNodeWithText("2개 쓰는 중").assertExists()
        compose.onNodeWithText("일정 알림 꺼짐 · 30분마다 맞춰요").assertExists()
        compose.onNodeWithTag("all_widgets").performClick()
        compose.onNodeWithTag("all_about").performClick()
        assertEquals(listOf(SettingsTab.WIDGETS, SettingsTab.ABOUT), opened)
    }

    @Test
    fun rowsThatNeedAttentionSaySo() {
        show(SettingsFacts(tokenSaved = true, connectionFailed = false, schemaProblem = false, remindersBlocked = true, syncProblem = SyncProblem.OTHER))
        compose.onNodeWithTag("all_notifications").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "문제 있음"))
        compose.onNodeWithTag("all_display").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        compose.onNodeWithText("마지막으로 맞추지 못했어요").assertExists() // 둘 다면 동기화 실패를 먼저 말한다
    }

    @Test
    fun blockedRemindersAloneAreTheNotificationRowsProblem() {
        show(SettingsFacts(tokenSaved = true, connectionFailed = false, schemaProblem = false, remindersBlocked = true, syncProblem = null))
        compose.onNodeWithTag("all_notifications").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "문제 있음"))
        compose.onNodeWithText("알림 권한을 확인해 주세요").assertExists()
    }

    @Test
    fun noTokenAsksToConnect() {
        show(SettingsFacts(tokenSaved = false, connectionFailed = false, schemaProblem = false, remindersBlocked = false, syncProblem = null), sources = 0)
        compose.onNodeWithText("노션 연결 키를 넣어 주세요").assertExists()
        compose.onNodeWithText("추가한 데이터베이스가 없어요").assertExists()
    }
}
