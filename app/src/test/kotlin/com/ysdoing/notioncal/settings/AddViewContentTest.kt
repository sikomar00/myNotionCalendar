package com.ysdoing.notioncal.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.ysdoing.notioncal.core.sync.SharedDatabase
import com.ysdoing.notioncal.core.sync.ViewListResult
import com.ysdoing.notioncal.core.sync.ViewOption
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** VW-04 노션 보기 추가: 목록에서 고르기가 먼저(링크는 '또는'), 고르면 목록을 접고 그 DB의 보기를 보여 준다. */
@RunWith(RobolectricTestRunner::class)
class AddViewContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val books = SharedDatabase("db-books", "ds-books", "Books", registered = false)
    private val calls = mutableListOf<String>()
    private val actions = AddViewActions(
        onPick = { calls += "pick:${it.databaseId}" },
        onClear = { calls += "clear" },
        onRegister = { ds, view -> calls += "register:$ds:${view.viewId}" },
    )

    private fun show(ui: AddViewUi) {
        compose.setContent { MaterialTheme { AddViewContent(ui, registered = emptyList(), actions = actions) } }
    }

    @Test
    fun theSharedListComesFirstAndPickingLoadsThatDatabase() {
        show(AddViewUi(shared = SharedListUi(databases = listOf(books))))
        compose.onNodeWithText("노션에서 고르기").assertExists()
        compose.onNodeWithText("또는 링크 붙여넣기").performScrollTo().assertExists()
        compose.onNodeWithText("Books").performScrollTo().performClick()
        assertEquals(listOf("pick:db-books"), calls)
    }

    @Test
    fun aDatabaseAlreadyRegisteredAsASourceCanStillGiveItsViews() {
        // 일정·습관·가계부로 등록한 DB도 노션 보기는 따로 놓을 수 있다('등록됨'으로 막지 않는다).
        show(AddViewUi(shared = SharedListUi(databases = listOf(books.copy(registered = true)))))
        compose.onNodeWithText("등록됨").assertDoesNotExist()
        compose.onNodeWithText("Books").performScrollTo().performClick()
        assertEquals(listOf("pick:db-books"), calls)
    }

    @Test
    fun aLoadedDatabaseFoldsTheListAndOffersAnotherPick() {
        val views = ViewListResult.Ok("ds-books", "Books", listOf(ViewOption("v1", "읽는 중", "board", registered = false)))
        show(AddViewUi(result = views, shared = SharedListUi(databases = listOf(books))))
        compose.onNodeWithText("노션에서 고르기").assertDoesNotExist()
        compose.onNodeWithText("데이터베이스 링크").assertDoesNotExist()
        compose.onNodeWithText("등록하기").performClick()
        compose.onNodeWithTag("addViewOther").performClick()
        assertEquals(listOf("register:ds-books:v1", "clear"), calls)
    }
}
