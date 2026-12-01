package com.ysdoing.notioncal.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ysdoing.notioncal.core.data.view.NotionPerson
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** PR 3단계 '노션의 나': 후보에서 한 번 고르고, 고른 사람이 후보에서 사라져도 보이며, 고르지 않기로 되돌린다. */
@RunWith(RobolectricTestRunner::class)
class NotionMeDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private val kim = NotionPerson("u-1", "김")
    private val lee = NotionPerson("u-2", "이")
    private val picks = mutableListOf<NotionPerson?>()

    private fun show(me: NotionPerson?, candidates: List<NotionPerson>?) {
        compose.setContent { MaterialTheme { NotionMeDialog(me, candidates, onPick = { picks += it }, onDismiss = {}) } }
    }

    @Test
    fun pickingACandidateSavesIt() {
        show(me = null, candidates = listOf(kim, lee))
        compose.onNodeWithText("고르지 않기").assertDoesNotExist()
        compose.onNodeWithText("이").performClick()
        assertEquals(listOf<NotionPerson?>(lee), picks)
    }

    @Test
    fun theCurrentPickStaysVisibleAndCanBeCleared() {
        val gone = NotionPerson("u-9", "나영")
        show(me = gone, candidates = listOf(kim))
        compose.onNodeWithText("나영").assertIsSelected()
        compose.onNodeWithText("고르지 않기").performClick()
        assertEquals(listOf<NotionPerson?>(null), picks)
    }

    @Test
    fun loadingAndEmptyStatesExplainThemselves() {
        show(me = null, candidates = emptyList())
        compose.onNodeWithText("Read user information", substring = true).assertExists()
    }
}
