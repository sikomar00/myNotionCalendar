package com.ysdoing.notioncal.onboarding

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ysdoing.notioncal.core.sync.ConnectionResult
import com.ysdoing.notioncal.core.sync.SharedDatabase
import com.ysdoing.notioncal.settings.ConnectionUi
import com.ysdoing.notioncal.settings.SharedListUi
import com.ysdoing.notioncal.widget.WidgetGallery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** AX-06 처음 설정 3단계: 연결 → 데이터베이스 → 위젯. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w384dp-h832dp-xxhdpi")
class OnboardingTest {
    @get:Rule
    val compose = createComposeRule()

    private val keys = mutableListOf<String>()
    private val picked = mutableListOf<String>()
    private val pinned = mutableListOf<String>()
    private var finished = 0

    private fun show(
        start: Int = 0,
        clip: String? = null,
        tokenSaved: Boolean = false,
        added: AddedSoFar = AddedSoFar(),
        connectResult: ConnectionResult = ConnectionResult.Connected("내 연결"),
    ) {
        compose.setContent {
            var step by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(start) }
            var connection by androidx.compose.runtime.remember { mutableStateOf<ConnectionUi>(ConnectionUi.Idle) }
            MaterialTheme {
                OnboardingContent(
                    step = step,
                    onStep = { step = it },
                    tokenSaved = tokenSaved,
                    connection = connection,
                    onConnect = { key ->
                        if (!looksLikeNotionKey(key)) {
                            false
                        } else {
                            keys += key
                            connection = ConnectionUi.Done(connectResult)
                            true
                        }
                    },
                    onOpenIntegrations = {},
                    readClipboard = { clip },
                    shared = SharedListUi(databases = listOf(SharedDatabase("db1", "ds1", "할 일", registered = false))),
                    added = added,
                    onLoadShared = {},
                    onPickDatabase = { picked += it.databaseId },
                    onAddByLink = {},
                    canPin = true,
                    onPin = { pinned += it.key },
                    showBattery = true,
                    onOpenBattery = {},
                    onFinish = { finished++ },
                )
            }
        }
    }

    @Test
    fun pastingACopiedKeyConnectsAndMovesToTheDatabaseStep() {
        show(clip = "  ntn_abcdefghijklmnopqrstuvwxyz  ")
        compose.onNodeWithTag("onboardingCta").assertIsNotEnabled()
        compose.onNodeWithTag("pasteKey").performClick()
        assertEquals(1, keys.size)
        compose.onNodeWithText("연결됨: 내 연결").assertExists()
        // 연결되면 잠깐 뒤 ②로 넘어간다(탭 하나 줄이기).
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("보여 줄 데이터베이스를 골라요").assertExists()
    }

    @Test
    fun somethingThatIsNotAKeyIsNotSaved() {
        show(clip = "안녕하세요 https://notion.so")
        compose.onNodeWithTag("pasteKey").performClick()
        assertTrue(keys.isEmpty())
        compose.onNodeWithTag("notKey").assertExists()
    }

    @Test
    fun theDatabaseStepNeedsSomethingAddedBeforeNext() {
        show(start = 1)
        compose.onNodeWithTag("onboardingCta").assertIsNotEnabled()
        compose.onNodeWithText("할 일").performClick()
        assertEquals(listOf("db1"), picked)
    }

    @Test
    fun theWidgetStepPinsAndFinishes() {
        show(start = 2, added = AddedSoFar(databases = listOf("할 일")))
        compose.onNodeWithTag("pin_month").performClick()
        assertEquals(listOf("month"), pinned)
        compose.onNodeWithTag("onboardingBattery").assertExists()
        compose.onNodeWithTag("onboardingCta").assertIsEnabled().performClick()
        assertEquals(1, finished)
    }

    @Test
    fun laterLeavesFromAnyStep() {
        show(start = 1)
        compose.onNodeWithTag("onboardingLater").performClick()
        assertEquals(1, finished)
    }

    @Test
    fun keyShape() {
        assertTrue(looksLikeNotionKey("ntn_123456789012345678901"))
        assertTrue(looksLikeNotionKey("secret_abcdefghijklmnopqrs"))
        assertFalse(looksLikeNotionKey("ntn_short"))
        assertFalse(looksLikeNotionKey("ntn_abc defghijklmnopqrstuv"))
        assertFalse(looksLikeNotionKey("https://www.notion.so/abc"))
        assertFalse(looksLikeNotionKey(null))
        assertTrue(WidgetGallery.entries.isNotEmpty())
    }
}
