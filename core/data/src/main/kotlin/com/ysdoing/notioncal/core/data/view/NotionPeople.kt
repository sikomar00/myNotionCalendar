package com.ysdoing.notioncal.core.data.view

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import java.util.Locale

/** 노션 사람 한 명(사람 속성 값, 설정의 '노션의 나'). */
@Serializable
data class NotionPerson(val id: String, val name: String)

/**
 * PR 3단계 사람 속성 값. 보기 행(typed)에는 `[{"id":…,"name":…}]`로 둔다. 노션 연결 키(내부 통합)로는 '나'가 누구인지 알 수 없어
 * 설정에서 한 번 고른 사람([NotionPerson])을 넣고 뺀다.
 */
object NotionPeople {
    /** 노션 페이지 응답이 사람 속성에 담아 주는 최대 수. 이만큼 있으면 잘렸을 수 있어 고치지 않는다(나머지가 지워진다). */
    const val MAX = 25

    fun personOf(item: JsonElement): NotionPerson? {
        val obj = item as? JsonObject ?: return null
        val id = (obj["id"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        return NotionPerson(id, (obj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty())
    }

    fun of(value: JsonElement?): List<NotionPerson> = (value as? JsonArray).orEmpty().mapNotNull(::personOf)

    fun toJson(people: List<NotionPerson>): JsonArray = JsonArray(people.map { buildJsonObject { put("id", it.id); put("name", it.name) } })

    /** [person]이 들어 있으면 빼고, 없으면 끝에 넣는다(노션 ID로 비교). */
    fun toggle(value: JsonElement?, person: NotionPerson): JsonArray {
        val people = of(value)
        return toJson(if (people.any { it.id == person.id }) people.filterNot { it.id == person.id } else people + person)
    }

    /**
     * 보기 행 값(typed JSON 글자들)에 나온 사람들. 설정에서 '노션의 나'를 고르는 후보다. 이름이 있는 사람만, 이름순·ID로 한 번씩.
     * 사람 값은 `{"id","name"}` 목록이라 그 모양만 센다(다중 선택 새 옵션은 이름만, 장소는 위도가 있다).
     */
    fun candidates(typedRows: List<String>): List<NotionPerson> {
        val seen = LinkedHashMap<String, NotionPerson>()
        typedRows.forEach { text ->
            ViewJson.typed(text).values.forEach { value ->
                (value as? JsonArray)?.forEach { item ->
                    val obj = item as? JsonObject
                    if (obj != null && obj.size == 2 && "name" in obj) personOf(obj)?.takeIf { it.name.isNotBlank() }?.let { seen.putIfAbsent(it.id, it) }
                }
            }
        }
        return seen.values.sortedBy { it.name.lowercase(Locale.ROOT) }
    }
}

/** PR 3단계 장소 속성 값. 보기 행(typed)에는 `{"lat":…,"lon":…,"name":…,"address":…}`로 둔다. 노션은 위도·경도를 꼭 받는다(주소 검색 없음). */
data class NotionPlace(val lat: Double, val lon: Double, val name: String? = null, val address: String? = null) {
    /** 보이는 글자: 이름, 없으면 주소, 둘 다 없으면 위도·경도(소수 넷째 자리). 동기화 칸 글자와 같다. */
    fun label(): String = name?.takeIf { it.isNotBlank() } ?: address?.takeIf { it.isNotBlank() } ?: coordinates()

    fun coordinates(): String = String.format(Locale.ROOT, "%.4f, %.4f", lat, lon)

    fun toJson(): JsonObject = buildJsonObject {
        put("lat", lat)
        put("lon", lon)
        name?.let { put("name", it) }
        address?.let { put("address", it) }
    }

    companion object {
        /** 위도 −90~90, 경도 −180~180인 값만 장소로 읽는다. 아니면 null. */
        fun of(value: JsonElement?): NotionPlace? {
            val obj = value as? JsonObject ?: return null
            val lat = (obj["lat"] as? JsonPrimitive)?.doubleOrNull ?: return null
            val lon = (obj["lon"] as? JsonPrimitive)?.doubleOrNull ?: return null
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
            return NotionPlace(lat, lon, (obj["name"] as? JsonPrimitive)?.contentOrNull, (obj["address"] as? JsonPrimitive)?.contentOrNull)
        }
    }
}
