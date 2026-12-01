package com.ysdoing.notioncal.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** UX-15·16, AX-12: 공용 시트 틀·배치와 되돌리기 스낵바. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w384dp-h832dp-xxhdpi")
class SheetPartsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theBottomCtaStaysOnScreenWhenTheContentIsLong() {
        var saved = 0
        compose.setContent {
            MaterialTheme {
                Box(Modifier.height(400.dp)) {
                    SheetScaffold(
                        title = { Text("편집") },
                        bottomCta = { BottomCta("저장하기", onClick = { saved++ }) },
                    ) {
                        repeat(40) { Text("줄 $it", Modifier.fillMaxWidth().height(40.dp)) }
                    }
                }
            }
        }
        compose.onNodeWithText("저장하기").assertIsDisplayed().performClick() // 스크롤하지 않아도 보인다
        assertEquals(1, saved)
    }

    @Test
    fun menuItemsLiveBehindTheMoreButtonAndADisabledOneDoesNothing() {
        val picked = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                SheetScaffold(
                    title = { Text("편집") },
                    menu = listOf(
                        SheetMenuItem("노션에서 열기") { picked += "open" },
                        SheetMenuItem("빠른 추가로 저장", enabled = false) { picked += "preset" },
                        SheetMenuItem("지우기", destructive = true) { picked += "trash" },
                    ),
                ) { Text("내용") }
            }
        }
        compose.onNodeWithText("지우기").assertDoesNotExist()
        compose.onNodeWithContentDescription("더보기").performClick()
        compose.onNodeWithText("빠른 추가로 저장").assertIsNotEnabled()
        compose.onNodeWithText("지우기").performClick()
        assertEquals(listOf("trash"), picked)
        compose.onNodeWithText("노션에서 열기").assertDoesNotExist() // 고르면 메뉴가 닫힌다
    }

    @Test
    fun theFrameClosesFromTheScrimAndTheHandleButNotFromInside() {
        var closed = 0
        compose.setContent {
            MaterialTheme {
                SheetFrame(onClose = { closed++ }, modifier = Modifier.testTag("scrim")) {
                    Text("시트 안", Modifier.fillMaxWidth().height(200.dp))
                }
            }
        }
        compose.onNodeWithText("시트 안").performClick()
        assertEquals(0, closed)
        compose.onNodeWithContentDescription("시트 닫기").performSemanticsAction(SemanticsActions.OnClick) // 화면 읽기 프로그램으로 끌개 누르기
        assertEquals(1, closed)
        compose.onNodeWithTag("scrim").performClick()
        assertEquals(2, closed)
    }

    @Test
    fun theUndoSnackbarRunsTheUndoOnlyWhenPressed() {
        var undone = 0
        lateinit var state: UndoState
        compose.setContent {
            MaterialTheme {
                state = rememberUndoState()
                LaunchedEffect(Unit) { state.show("일정을 옮겼어요") { undone++ } }
                UndoSnackbarHost(state)
            }
        }
        compose.onNodeWithText("일정을 옮겼어요").assertIsDisplayed()
        compose.onNodeWithText("되돌리기").performClick()
        compose.waitForIdle()
        assertEquals(1, undone)
        compose.onNodeWithText("일정을 옮겼어요").assertDoesNotExist()
    }

    @Test
    fun theUndoSnackbarGoesAwayByItselfWithoutUndoing() {
        var undone = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MaterialTheme {
                val state = rememberUndoState()
                LaunchedEffect(Unit) { state.show("일정을 휴지통으로 옮겼어요") { undone++ } }
                UndoSnackbarHost(state)
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("일정을 휴지통으로 옮겼어요").assertExists()
        compose.mainClock.advanceTimeBy(UNDO_SHOWN_MS + 1_000)
        compose.onNodeWithText("일정을 휴지통으로 옮겼어요").assertDoesNotExist()
        assertEquals(0, undone)
    }
}
