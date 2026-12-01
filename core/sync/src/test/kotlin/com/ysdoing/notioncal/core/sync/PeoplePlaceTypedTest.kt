package com.ysdoing.notioncal.core.sync

import com.ysdoing.notioncal.core.data.view.ViewColumn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** PR 3단계: 동기화가 사람·장소 값을 행(typed)에 담는 모양. 편집 시트와 쓰기 큐가 이 모양을 읽는다. */
class PeoplePlaceTypedTest {
    private fun obj(text: String) = Json.parseToJsonElement(text).jsonObject

    @Test
    fun peopleKeepIdsAndNames() {
        val column = ViewColumn("p", "담당", "people")
        assertEquals(
            Json.parseToJsonElement("""[{"id":"u1","name":"김"},{"id":"u2","name":""}]"""),
            typedValue(column, obj("""{"type":"people","people":[{"object":"user","id":"u1","name":"김"},{"object":"user","id":"u2"}]}""")),
        )
        assertEquals(Json.parseToJsonElement("[]"), typedValue(column, obj("""{"type":"people","people":[]}""")))
    }

    @Test
    fun placeKeepsCoordinatesNameAndAddressOrIsEmpty() {
        val column = ViewColumn("l", "곳", "place")
        assertEquals(
            Json.parseToJsonElement("""{"lat":37.5,"lon":127.0,"name":"서울"}"""),
            typedValue(column, obj("""{"type":"place","place":{"lat":37.5,"lon":127.0,"name":"서울"}}""")),
        )
        assertEquals(JsonNull, typedValue(column, obj("""{"type":"place","place":null}""")))
    }
}
