package com.ysdoing.notioncal.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ysdoing.notioncal.DEFAULT_TABS
import com.ysdoing.notioncal.HomeTab
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 전체 › 화면 › 하단 탭: 켜고 끄기, 순서 바꾸기, 기본으로. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w384dp-h832dp-xxhdpi")
class HomeTabsEditorTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun hideMoveAndReset() {
        var saved: List<HomeTab> = DEFAULT_TABS
        compose.setContent {
            var tabs by remember { mutableStateOf(DEFAULT_TABS) }
            MaterialTheme {
                Column {
                    HomeTabsEditor(tabs, onChange = { tabs = it; saved = it }, onReset = { tabs = DEFAULT_TABS; saved = DEFAULT_TABS })
                }
            }
        }
        // 맨 위 탭이 시작 화면, '전체'는 끌 수 없다.
        compose.onNodeWithText("시작 화면").assertExists()
        compose.onNodeWithTag("show_ALL").assertIsNotEnabled()
        compose.onNodeWithTag("up_CALENDAR").assertIsNotEnabled()

        compose.onNodeWithContentDescription("오늘 앞으로").performClick()
        assertEquals(listOf(HomeTab.TODAY, HomeTab.CALENDAR, HomeTab.RECORDS, HomeTab.ALL), saved)

        compose.onNodeWithTag("show_RECORDS").performClick()
        assertEquals(listOf(HomeTab.TODAY, HomeTab.CALENDAR, HomeTab.ALL), saved)

        // 숨긴 탭은 아래에 남아 다시 켤 수 있다('전체' 앞에 붙음).
        compose.onNodeWithTag("show_RECORDS").performClick()
        assertEquals(listOf(HomeTab.TODAY, HomeTab.CALENDAR, HomeTab.RECORDS, HomeTab.ALL), saved)

        compose.onNodeWithTag("homeTabsReset").performClick()
        assertEquals(DEFAULT_TABS, saved)
        compose.onNodeWithTag("homeTabsReset").assertDoesNotExist()
    }
}
