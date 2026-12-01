package com.ysdoing.notioncal.feature.quicksheet

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.ysdoing.notioncal.core.data.view.NotionPeople
import com.ysdoing.notioncal.core.data.view.NotionPerson
import com.ysdoing.notioncal.core.data.view.NotionPlace
import com.ysdoing.notioncal.core.data.view.ViewBoard
import com.ysdoing.notioncal.core.data.view.ViewColumn
import com.ysdoing.notioncal.core.data.view.ViewRow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** PR 3단계(Phase 13): 편집 시트에서 사람 속성에 '나'를 넣고 빼고, 장소는 값이 받아져 있을 때만 고친다. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PeoplePlacePropsTest {
    @get:Rule
    val compose = createComposeRule()

    private val title = ViewColumn("t", "이름", "title")
    private val owner = ViewColumn("pp", "담당", "people")
    private val where = ViewColumn("pl", "곳", "place")
    private val columns = listOf(title, owner, where)
    private val board = ViewBoard("v1", "할 일", "table", columns.map { it.name }, emptyList(), 1, null, columns)
    private val me = NotionPerson("u-me", "나영")
    private val kim = NotionPerson("u-1", "김")

    private fun row(typed: Map<String, JsonElement>) = ViewRow("p1", "", listOf("첫째", "김", "서울"), typed = typed)

    private val saved = mutableListOf<Map<String, JsonElement>>()

    private fun show(row: ViewRow, me: NotionPerson?) {
        compose.setContent {
            MaterialTheme {
                ViewRowEditor(board, row, ViewRowActions(onSave = { saved += it; true }, onTrash = {}, onOpen = {}, onClose = {}, me = me))
            }
        }
    }

    private val loaded = mapOf<String, JsonElement>(
        "t" to JsonPrimitive("첫째"),
        "pp" to NotionPeople.toJson(listOf(kim)),
        "pl" to NotionPlace(37.5, 127.0, "서울").toJson(),
    )

    @Test
    fun theMeChipAddsMeAndSavingSendsTheWholeList() {
        show(row(loaded), me)
        compose.onNodeWithText("김").assertExists() // 다른 사람은 보이기만 한다
        compose.onNodeWithTag("peopleMe_pp").performScrollTo().performClick()
        compose.onNodeWithText("저장하기").performClick()
        compose.waitForIdle()
        assertEquals(listOf("u-1", "u-me"), NotionPeople.of(saved.single()["pp"]).map { it.id })
        assertEquals(setOf("pp"), saved.single().keys) // 장소는 그대로라 보내지 않는다
    }

    @Test
    fun withoutMeTheSheetSaysWhereToPickIt() {
        show(row(loaded), me = null)
        compose.onNodeWithText("노션의 나", substring = true).performScrollTo().assertExists()
    }

    @Test
    fun clearingThePlaceSendsNull() {
        show(row(loaded), me)
        compose.onNodeWithText("서울").assertExists()
        compose.onNodeWithText("지우기").performScrollTo().performClick()
        compose.onNodeWithText("저장하기").performClick()
        compose.waitForIdle()
        assertEquals(JsonNull, saved.single()["pl"])
    }

    @Test
    fun rowsSyncedBeforeThisFeatureOrWithManyPeopleAreLocked() {
        // 값이 행에 없으면(이 기능 전에 받은 행) 빈 값으로 보여 덮어쓰게 되므로 다음 동기화까지 잠근다. 25명이면 잘렸을 수 있다.
        val old = rowProps(board, row(mapOf("t" to JsonPrimitive("첫째"))))
        assertTrue(old[1] is RowProp.Locked && old[2] is RowProp.Locked)
        val crowd = NotionPeople.toJson((1..NotionPeople.MAX).map { NotionPerson("u-$it", "$it") })
        assertTrue(rowProps(board, row(loaded + ("pp" to crowd)))[1] is RowProp.Locked)
        val fresh = rowProps(board, row(loaded))
        assertTrue(fresh[1] is RowProp.Editable && fresh[2] is RowProp.Editable)
        val empty = rowProps(board, row(loaded + ("pp" to NotionPeople.toJson(emptyList())) + ("pl" to JsonNull)))
        assertTrue(empty[1] is RowProp.Editable && empty[2] is RowProp.Editable) // 받아 둔 빈 값은 고칠 수 있다
    }
}
