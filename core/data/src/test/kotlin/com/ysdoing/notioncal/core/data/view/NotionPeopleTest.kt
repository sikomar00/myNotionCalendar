package com.ysdoing.notioncal.core.data.view

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PR 3단계(Phase 13) 사람('나' 넣기·빼기)·장소(현재 위치) 값의 규칙. */
class NotionPeopleTest {
    private fun json(text: String) = Json.parseToJsonElement(text)
    private val me = NotionPerson("u-me", "나영")
    private val people = ViewColumn("p", "담당", "people")
    private val place = ViewColumn("l", "곳", "place")

    @Test
    fun toggleAddsMeAtTheEndAndRemovesMeByIdKeepingOthers() {
        val others = json("""[{"id":"u-1","name":"김"}]""")
        val added = NotionPeople.toggle(others, me)
        assertEquals(listOf("u-1", "u-me"), NotionPeople.of(added).map { it.id })
        assertEquals(listOf("u-1"), NotionPeople.of(NotionPeople.toggle(added, me.copy(name = "바뀐 이름"))).map { it.id }) // ID로 비교한다
        assertEquals(listOf("u-me"), NotionPeople.of(NotionPeople.toggle(JsonNull, me)).map { it.id }) // 비어 있으면 나만
    }

    @Test
    fun candidatesComeFromPeopleValuesOnlyOncePerIdSortedByName() {
        val rows = listOf(
            """{"p":[{"id":"u-2","name":"이"},{"id":"u-1","name":"김"}],"m":["opt-1",{"name":"새 옵션"}]}""",
            """{"p":[{"id":"u-1","name":"김"}],"l":{"lat":37.5,"lon":127.0,"name":"서울"},"d":{"start":"2026-12-01"}}""",
            """{"p":[{"id":"u-3","name":""}]}""", // 이름 없는 사람은 고를 수 없다
            "깨진 글자",
        )
        assertEquals(listOf(NotionPerson("u-1", "김"), NotionPerson("u-2", "이")), NotionPeople.candidates(rows))
    }

    @Test
    fun peopleColumnShowsNamesAndAcceptsOnlyPersonListsUpToTheLimit() {
        assertTrue(people.writable)
        assertEquals("김, 이", people.display(json("""[{"id":"u-1","name":"김"},{"id":"u-2","name":"이"}]""")))
        assertTrue(people.accepts(json("[]")))
        assertTrue(people.accepts(NotionPeople.toJson(listOf(me))))
        assertFalse(people.accepts(JsonNull))
        assertFalse(people.accepts(json("""[{"name":"김"}]"""))) // ID 없음
        assertFalse(people.accepts(NotionPeople.toJson((1..NotionPeople.MAX + 1).map { NotionPerson("u-$it", "$it") }))) // 잘렸을 수 있는 목록은 쓰지 않는다
    }

    @Test
    fun placeShowsNameThenAddressThenCoordinatesAndChecksRange() {
        assertTrue(place.writable)
        assertEquals("서울", place.display(json("""{"lat":37.5,"lon":127.0,"name":"서울","address":"중구"}""")))
        assertEquals("중구", place.display(json("""{"lat":37.5,"lon":127.0,"address":"중구"}""")))
        assertEquals("37.5665, 126.9780", place.display(NotionPlace(37.5665, 126.978).toJson()))
        assertTrue(place.accepts(JsonNull)) // 지우기
        assertTrue(place.accepts(json("""{"lat":-33.9,"lon":151.2}""")))
        assertFalse(place.accepts(json("""{"lat":95.0,"lon":0}""")))
        assertFalse(place.accepts(json("""{"name":"집"}""")))
        assertNull(NotionPlace.of(JsonPrimitive("37.5,127")))
    }

    @Test
    fun peopleAndPlaceStayOutOfNewItemFormsAndHiddenRoles() {
        // 새 항목 양식(위젯 '+')·필터·묶음·차트 역할은 MVP 유형만: 사람·장소는 편집 시트에서만 고친다.
        assertEquals(emptyList<ViewColumn>(), InputForm.editable(listOf(people, place)))
        assertFalse("people" in ViewColumn.ROLE_TYPES)
        assertFalse("place" in ViewColumn.ROLE_TYPES)
    }
}
