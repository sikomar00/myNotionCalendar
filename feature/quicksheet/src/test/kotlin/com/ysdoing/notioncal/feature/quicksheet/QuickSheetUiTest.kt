package com.ysdoing.notioncal.feature.quicksheet

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.captureRoboImage
import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.CalendarEvent
import com.ysdoing.notioncal.core.data.ColorOption
import com.ysdoing.notioncal.core.data.EditableEvent
import com.ysdoing.notioncal.core.data.EventChange
import com.ysdoing.notioncal.core.data.ExtraProp
import com.ysdoing.notioncal.core.data.PropValue
import com.ysdoing.notioncal.core.data.db.DataSourceEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** WI-01·02·03·05 퀵 시트 화면: 입력 → 쓰기 요청 값, 바뀐 필드만 저장, 체크 토글. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class QuickSheetUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val source = DataSourceEntity(
        dataSourceId = "ds", databaseId = "db", name = "Calendar", colorHex = "#0B6E99", titlePropId = "title",
        datePropId = "d", donePropId = "done", doneType = "CHECKBOX", doneOption = null, undoneOption = null,
        colorPropId = "c", sortPropId = null,
    )
    private val day = LocalDate.of(2026, 10, 13)

    private fun event(id: String, title: String, done: Boolean = false, time: String? = null) = CalendarEvent(
        pageId = id, dataSourceId = "ds", title = title, startDate = day, endDate = null,
        startTime = time?.let(Instant::parse), endTime = time?.let { Instant.parse(it).plusSeconds(3600) },
        isAllDay = time == null, done = done, colorHex = "#0B6E99", sourceColorHex = "#0B6E99",
        url = "https://www.notion.so/$id", pending = id == "p2",
    )

    @Test
    fun addFormSubmitsTitleDateAndDefaultSource() {
        var added: List<Any?>? = null
        compose.setContent {
            MaterialTheme {
                AddForm(day, listOf(source), "ds", autoFocus = false, onAdd = { added = listOf(it.title, it.date, it.time, it.dataSourceId) })
            }
        }
        compose.onNodeWithText("제목").performTextInput("영어 스터디")
        compose.onNodeWithText("추가").performClick()
        assertEquals(listOf("영어 스터디", day, null, "ds"), added)
    }

    @Test
    fun quickInputFillsDateTimeAndTitle() {
        // WI-07: '내일 3시 회의' → 다음 날 15:00~16:00, 제목은 '회의'.
        var added: NewEvent? = null
        compose.setContent {
            MaterialTheme { AddForm(day, listOf(source), "ds", autoFocus = false, onAdd = { added = it }, today = day) }
        }
        compose.onNodeWithText("제목").performTextInput("내일 3시 회의")
        compose.onNodeWithText("제목: 회의").assertExists() // 해석 미리보기
        compose.onNodeWithText("추가").performClick()
        assertEquals(NewEvent("회의", day.plusDays(1), TimeRange(LocalTime.of(15, 0), LocalTime.of(16, 0)), "ds"), added)
    }

    @Test
    fun quickInputRangeBecomesMultiDayEvent() {
        var added: NewEvent? = null
        compose.setContent {
            MaterialTheme { AddForm(day, listOf(source), "ds", autoFocus = false, onAdd = { added = it }, today = day) }
        }
        compose.onNodeWithText("제목").performTextInput("20일~22일 출장")
        compose.onNodeWithText("추가").performClick()
        assertEquals(NewEvent("출장", LocalDate.of(2026, 10, 20), null, "ds", endDate = LocalDate.of(2026, 10, 22)), added)
        assertEquals("2026-10-22", dateValueOf(added!!.date, null, added!!.endDate).endDate)
    }

    @Test
    fun plainTitleKeepsChosenDay() {
        var added: NewEvent? = null
        compose.setContent {
            MaterialTheme { AddForm(day, listOf(source), "ds", autoFocus = false, onAdd = { added = it }, today = day) }
        }
        compose.onNodeWithText("제목").performTextInput("장보기")
        compose.onNodeWithText("추가").performClick()
        assertEquals(NewEvent("장보기", day, null, "ds"), added)
    }

    /** 제목에 노션 언급(@)이 있으면 경고하고, 제목을 건드리지 않고 저장하면 제목은 보내지 않는다(언급 유지). */
    @Test
    fun mentionTitleWarnsAndIsKeptWhenUntouched() {
        var saved: EventChange? = null
        val item = EditableEvent(event("p1", "@공유 안 된 페이지 DS6PJS"), null, emptyList(), "Calendar", titleHasMention = true)
        compose.setContent { MaterialTheme { EventEditorForm(item, onSave = { saved = it }, onDelete = {}) } }
        compose.onNodeWithText("노션 페이지 언급(@)이 든 제목이에요. 제목을 바꾸면 언급이 일반 글자로 바뀌어요.").assertExists()
        compose.onNodeWithText("완료").performClick()
        compose.onNodeWithText("저장하기").performClick()
        assertEquals(EventChange(done = true), saved)
    }

    /** DD-01: 편집 시트에서 바로 디데이로 고정·해제(저장 버튼과 따로). */
    @Test
    fun editorPinsDday() {
        val item = EditableEvent(event("p1", "영어 스터디"), null, emptyList(), "Calendar")
        val changes = mutableListOf<Boolean>()
        var pinned by mutableStateOf(false)
        compose.setContent { MaterialTheme { EventEditorForm(item, onSave = {}, onDelete = {}, pinned = pinned, onPinChange = { changes += it; pinned = it }) } }
        compose.onNodeWithText("디데이로 고정").performClick()
        compose.onNodeWithText("디데이 고정됨").performClick()
        assertEquals(listOf(true, false), changes)
    }

    @Test
    fun editorSendsOnlyChangedFields() {
        var saved: EventChange? = null
        val item = EditableEvent(event("p1", "영어 스터디"), "opt-learn", listOf(ColorOption("opt-learn", "Learn", "blue")), "Calendar")
        compose.setContent { MaterialTheme { EventEditorForm(item, onSave = { saved = it }, onDelete = {}) } }

        compose.onNodeWithText("영어 스터디").performTextReplacement("영어 회화")
        compose.onNodeWithText("저장하기").performClick()

        assertEquals(EventChange(title = "영어 회화"), saved)
    }

    private val extraItem = EditableEvent(
        event("p1", "회의"), null, emptyList(), "Calendar",
        extraProps = listOf(
            ExtraProp("pRi", "Pri.", "select", listOf(ColorOption("o1", "1st", "red"), ColorOption("o2", "2nd", "blue"))),
            ExtraProp("tAg", "Tags", "multi_select", listOf(ColorOption("t1", "집", "blue"), ColorOption("t2", "회사", "green"))),
            ExtraProp("cOs", "Cost", "number"),
            ExtraProp("uRl", "URL", "url"),
        ),
        extraValues = mapOf("pRi" to PropValue(optionIds = listOf("o1")), "tAg" to PropValue(optionIds = listOf("t1"))),
    )

    @Test
    fun editorSendsOnlyChangedExtraProps() {
        // EX-07: 바꾼 속성만 저장한다. 안 건드린 Tags·URL은 보내지 않는다.
        var saved: EventChange? = null
        compose.setContent { MaterialTheme { EventEditorForm(extraItem, onSave = { saved = it }, onDelete = {}) } }
        compose.onNodeWithText("2nd").performClick()
        compose.onNodeWithText("Cost").assertExists()
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("12.5") // 0: 제목, 1: Cost, 2: URL
        compose.onNodeWithText("저장하기").performClick()
        assertEquals(
            EventChange(props = mapOf("pRi" to PropValue(optionIds = listOf("o2")), "cOs" to PropValue(number = 12.5))),
            saved,
        )
    }

    @Test
    fun editorMultiSelectAndClearSelect() {
        var saved: EventChange? = null
        compose.setContent { MaterialTheme { EventEditorForm(extraItem, onSave = { saved = it }, onDelete = {}) } }
        compose.onNodeWithText("회사").performClick() // 추가
        compose.onNodeWithText("1st").performClick() // select는 다시 누르면 비운다
        compose.onNodeWithText("저장하기").performClick()
        assertEquals(PropValue(optionIds = listOf("t1", "t2")), saved!!.props!!["tAg"])
        assertEquals(PropValue(optionIds = emptyList()), saved!!.props!!["pRi"])
    }

    @Test
    fun screenshotEditorWithExtraProps() {
        compose.setContent { MaterialTheme { Surface { EventEditorForm(extraItem, onSave = {}, onDelete = {}) } } }
        compose.onRoot().captureRoboImage("src/test/screenshots/quicksheet_edit_extra.png")
    }

    @Test
    fun editorDoneToggleOnly() {
        var saved: EventChange? = null
        val item = EditableEvent(event("p1", "영어 스터디"), null, emptyList(), "Calendar")
        compose.setContent { MaterialTheme { EventEditorForm(item, onSave = { saved = it }, onDelete = {}) } }
        compose.onNodeWithText("완료").performClick() // 줄 전체가 토글이라 글자를 눌러도 체크된다
        compose.onNodeWithText("저장하기").performClick()
        assertEquals(true, saved!!.done)
        assertNull(saved!!.title)
        assertNull(saved!!.date)
    }

    @Test
    fun dayListToggle() {
        var toggled: Pair<String, Boolean>? = null
        compose.setContent {
            MaterialTheme { DayList(listOf(event("p1", "영어 스터디")), onToggle = { e, d -> toggled = e.pageId to d }, onOpen = {}) }
        }
        compose.onNodeWithContentDescription("영어 스터디 완료 표시").performClick()
        assertEquals("p1" to true, toggled)
    }

    @Test
    fun collapsedAddFormShowsOnlyTheTitleRowUntilTheFieldIsTouched() {
        // 날짜 시트: 보기가 먼저라 추가는 제목 줄 하나. 제목 칸을 누르면 날짜·시간·반복 칩이 펴진다.
        compose.setContent {
            MaterialTheme { AddForm(day, listOf(source), "ds", autoFocus = false, onAdd = {}, onAddRepeated = {}, collapsed = true) }
        }
        compose.onNodeWithText("반복 안 함").assertDoesNotExist()
        compose.onNodeWithText("제목").performClick()
        compose.onNodeWithText("반복 안 함").assertExists()
    }

    @Test
    fun dayListShowsOnlyTheStartWhenTheEventEndsWhenItStarts() {
        // 끝 시간이 시작과 같은 일정은 '10:00–10:00'이 아니라 '10:00'만 보인다(시간 범위는 그대로).
        val zero = event("p1", "알림", time = "2026-10-13T01:00:00Z").let { it.copy(endTime = it.startTime) }
        val hour = event("p3", "회의", time = "2026-10-13T02:00:00Z")
        compose.setContent { MaterialTheme { DayList(listOf(zero, hour), onToggle = { _, _ -> }, onOpen = {}) } }
        compose.onNodeWithText("10:00").assertExists()
        compose.onNodeWithText("10:00–10:00").assertDoesNotExist()
        compose.onNodeWithText("11:00–12:00").assertExists()
    }

    // --- Phase 11b 부록 A 회귀 시험

    @Test
    fun addFormKeepsItsTitleLabelWhileTyping() {
        // A-9: placeholder만 쓰면 입력하는 순간 무슨 칸인지 사라진다. 보이는 label이 남아야 한다.
        compose.setContent { MaterialTheme { AddForm(day, listOf(source), "ds", autoFocus = false, onAdd = {}) } }
        compose.onNodeWithText("제목").performTextInput("회의")
        compose.onNodeWithText("제목").assertExists()
    }

    @Test
    fun dayListHasNoScrollOfItsOwn() {
        // A-10: 시트가 이미 스크롤하므로 목록 안에서 다시 스크롤하지 않는다. 일정이 많아도 모두 목록에 있다.
        val many = (1..30).map { event("p$it", "일정 $it") }
        compose.setContent { MaterialTheme { DayList(many, onToggle = { _, _ -> }, onOpen = {}) } }
        compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
        compose.onNodeWithText("일정 30").assertExists()
    }

    @Test
    fun numberAndUrlFieldsAreNamedByTheirLabel() {
        // A-11: 속성 이름이 입력칸의 label이어야 낭독이 칸과 이어진다(따로 쓴 글자는 입력칸이 아니다).
        var saved: EventChange? = null
        compose.setContent { MaterialTheme { EventEditorForm(extraItem, onSave = { saved = it }, onDelete = {}) } }
        compose.onNodeWithText("Cost").performTextInput("5")
        compose.onNodeWithText("URL").performTextInput("https://a.example")
        compose.onNodeWithText("저장하기").performClick()
        assertEquals(setOf("cOs", "uRl"), saved!!.props!!.keys)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    fun editorButtonsAreAllReachableAtTheLargestFont() {
        // A-7·UX-04·UX-15: 저장은 아래 고정 폭 전체 버튼, 열기·지우기는 더보기 메뉴. 글꼴 2.0에서도 셋 다 닿는다.
        val item = EditableEvent(event("p1", "영어 스터디"), null, emptyList(), "Calendar")
        compose.setContent { MaterialTheme { EventEditorForm(item, onSave = {}, onDelete = {}) } }
        compose.onNodeWithText("저장하기").assertIsDisplayed()
        compose.onNodeWithTag("sheetMenu").performClick()
        listOf("노션에서 열기", "지우기").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun addFormSurvivesProcessRecreation() {
        // PF-06: 활동 유지 안 함·프로세스 회수 뒤에도 입력 중인 제목과 시간이 남는다.
        var added: List<Any?>? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MaterialTheme {
                AddForm(day, listOf(source), "ds", autoFocus = false, onAdd = { added = listOf(it.title, it.date, it.time, it.dataSourceId) })
            }
        }
        compose.onNodeWithText("제목").performTextInput("영어 스터디")
        compose.onNode(isToggleable() and hasText("종일")).performClick()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("추가").performClick()
        assertEquals(listOf("영어 스터디", day, TimeRange(LocalTime.of(9, 0), LocalTime.of(10, 0)), "ds"), added)
    }

    @Test
    fun editorKeepsTurnedOffTimeAfterRecreation() {
        // 원래 시간 일정에서 시간을 끈 상태가 복원 뒤 원래 시간으로 되돌아가면 안 된다.
        var saved: EventChange? = null
        val item = EditableEvent(event("p1", "회의", time = "2026-10-13T01:00:00Z"), null, emptyList(), "Calendar")
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MaterialTheme { EventEditorForm(item, onSave = { saved = it }, onDelete = {}) } }
        compose.onNode(isToggleable() and hasText("종일")).performClick()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("저장하기").performClick()
        assertEquals(dateValueOf(day, null), saved!!.date)
    }

    @Test
    fun timeRangeSaverRoundTrip() {
        val range = TimeRange(LocalTime.of(15, 0), LocalTime.of(16, 30))
        val scope = androidx.compose.runtime.saveable.SaverScope { true }
        with(TimeRangeSaver) {
            assertEquals(range, restore(scope.save(range)!!))
            assertNull(restore(scope.save(null)!!))
        }
    }

    @Test
    fun dateValueUsesSeoulTime() {
        val v = dateValueOf(day, TimeRange(LocalTime.of(15, 0), LocalTime.of(16, 30)))
        assertEquals(day.atTime(15, 0).atZone(APP_ZONE).toInstant().toEpochMilli(), v.startTime)
        assertEquals(90 * 60_000L, v.endTime!! - v.startTime!!)
        // 종료가 시작보다 이르면 자정을 넘겨 다음 날 끝난다(23:00–01:00은 2시간). 같으면 1시간으로 맞춘다.
        val overnight = dateValueOf(day, TimeRange(LocalTime.of(23, 0), LocalTime.of(1, 0)))
        assertEquals(2 * 3_600_000L, overnight.endTime!! - overnight.startTime!!)
        assertEquals(day.plusDays(1).toString(), overnight.endDate)
        val same = dateValueOf(day, TimeRange(LocalTime.of(15, 0), LocalTime.of(15, 0)))
        assertEquals(3_600_000L, same.endTime!! - same.startTime!!)
        assertEquals("2026-10-13", dateValueOf(day, null).startDate)
        assertNull(dateValueOf(day, null).startTime)
    }

    @Test
    fun screenshotDaySheet() {
        compose.setContent {
            MaterialTheme {
                Surface {
                    Column {
                        AddForm(day, listOf(source), "ds", autoFocus = false, onAdd = {}, collapsed = true)
                        DayList(
                            listOf(event("p1", "영어 스터디"), event("p2", "회의", time = "2026-10-13T01:00:00Z"), event("p3", "운동", done = true)),
                            onToggle = { _, _ -> },
                            onOpen = {},
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/quicksheet_day.png")
    }

    @Test
    fun screenshotEditor() {
        val item = EditableEvent(
            event("p1", "영어 스터디", time = "2026-10-13T06:00:00Z"),
            "opt-learn",
            listOf(ColorOption("opt-event", "Event", "yellow"), ColorOption("opt-learn", "Learn", "blue"), ColorOption("opt-habit", "Habit", "red")),
            "Calendar",
        )
        compose.setContent { MaterialTheme { Surface { EventEditorForm(item, onSave = {}, onDelete = {}) } } }
        compose.onRoot().captureRoboImage("src/test/screenshots/quicksheet_edit.png")
    }
}
