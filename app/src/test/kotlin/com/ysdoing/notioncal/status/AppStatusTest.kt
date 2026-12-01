package com.ysdoing.notioncal.status

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performClick
import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.db.ConflictEntity
import com.ysdoing.notioncal.settings.SyncProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

/** AX-04 상태 줄·안내 하나·동기화 시트. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w384dp-h832dp-xxhdpi")
class AppStatusTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 1)
    private val at = today.atTime(LocalTime.of(9, 30)).atZone(APP_ZONE).toInstant().toEpochMilli()
    private val issue = ConflictEntity(pageId = "p", title = "회의", field = "DATE", localValue = "1일", remoteValue = "2일", kind = "CONFLICT", at = at)

    @Test
    fun bannersFollowThePriorityOrder() {
        val all = AppStatusState(
            problem = SyncProblem.AUTH, hasSources = false, writeIssues = listOf(issue),
            schemaAlerts = listOf(SchemaAlert("ds", "db", "일정", emptyList())),
        )
        assertEquals(StatusBanner.AUTH, pickBanner(all, batteryGuide = true))
        assertEquals(StatusBanner.NOT_SHARED, pickBanner(all.copy(problem = SyncProblem.NOT_SHARED), true))
        assertEquals(StatusBanner.WRITE_ISSUES, pickBanner(all.copy(problem = SyncProblem.OTHER), true))
        assertEquals(StatusBanner.SCHEMA, pickBanner(all.copy(problem = null, writeIssues = emptyList()), true))
        assertEquals(StatusBanner.ONBOARDING, pickBanner(AppStatusState(hasSources = false), true))
        assertEquals(StatusBanner.BATTERY, pickBanner(AppStatusState(), true))
        assertNull(pickBanner(AppStatusState(), false))
    }

    @Test
    fun theLineSaysWhenItLastSyncedAndWhatIsWaiting() {
        var opened = 0
        compose.setContent {
            MaterialTheme {
                AppStatusContent(
                    state = AppStatusState(lastSuccessAt = at, pendingWrites = 2, writeIssues = listOf(issue)),
                    today = today,
                    banner = StatusBanner.WRITE_ISSUES,
                    actions = StatusActions(),
                    onOpenSheet = { opened++ },
                )
            }
        }
        compose.onNodeWithText("09:30에 맞췄어요 · 보낼 2개").assertExists()
        compose.onAllNodesWithTag("statusBanner").assertCountEquals(1) // 안내는 한 번에 하나
        compose.onNodeWithTag("statusLine").performClick()
        compose.onNodeWithText("확인하기").performClick()
        assertEquals(2, opened)
    }

    @Test
    fun theSyncSheetListsDatabasesAndIssues() {
        var synced = 0
        var acked = 0
        compose.setContent {
            MaterialTheme {
                SyncSheetContent(
                    state = AppStatusState(
                        lastSuccessAt = at,
                        writeIssues = listOf(issue),
                        sources = listOf(SourceSyncTime("일정", at), SourceSyncTime("습관", null)),
                    ),
                    today = today,
                    onSyncNow = { synced++ },
                    onAcknowledgeIssues = { acked++ },
                )
            }
        }
        compose.onNodeWithText("일정").assertExists()
        compose.onNodeWithText("아직 안 맞췄어요").assertExists()
        compose.onNodeWithText("확인했어요").performClick()
        compose.onNodeWithText("지금 맞추기").performClick()
        assertEquals(1, synced)
        assertEquals(1, acked)
    }

    @Test
    fun syncNowIsOffWhileSyncing() {
        compose.setContent {
            MaterialTheme { SyncSheetContent(AppStatusState(syncing = true), today, onSyncNow = {}, onAcknowledgeIssues = {}) }
        }
        compose.onAllNodesWithText("노션과 맞추는 중…").assertCountEquals(2) // 지금 상태 + 아래 버튼
        compose.onNode(hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun anOlderSyncShowsTheDate() {
        assertEquals("11/30 09:30", syncTimeText(at - 24 * 3_600_000L, today))
        assertEquals("09:30", syncTimeText(at, today))
    }

    @Test
    fun theBatteryBannerOnlyShowsWhenSyncIsActuallyLate() {
        // AX-05: 주기 60분이면 2시간 15분이 지나야 늦은 것이다. 한 번도 성공하지 않았거나 맞추는 중이면 늦은 게 아니다.
        val state = AppStatusState(lastSuccessAt = at, syncIntervalMinutes = 60)
        assertEquals(false, syncLate(state, at + 134 * 60_000L))
        assertEquals(true, syncLate(state, at + 136 * 60_000L))
        assertEquals(false, syncLate(state.copy(syncing = true), at + 300 * 60_000L))
        assertEquals(false, syncLate(state.copy(lastSuccessAt = null), at + 300 * 60_000L))
    }
}
