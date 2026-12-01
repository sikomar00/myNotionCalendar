package com.ysdoing.notioncal.feature.quicksheet

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.quickinput.QuickInputParser
import com.ysdoing.notioncal.core.data.CalendarEvent
import com.ysdoing.notioncal.core.data.DateValue
import com.ysdoing.notioncal.core.data.EditableEvent
import com.ysdoing.notioncal.core.data.EventChange
import com.ysdoing.notioncal.core.designsystem.ReportDirty
import com.ysdoing.notioncal.core.data.PropValue
import com.ysdoing.notioncal.core.data.NotionColors
import com.ysdoing.notioncal.core.data.SelectValue
import com.ysdoing.notioncal.core.data.db.DataSourceEntity
import com.ysdoing.notioncal.core.designsystem.BottomCta
import com.ysdoing.notioncal.core.designsystem.CheckboxRow
import com.ysdoing.notioncal.core.designsystem.SheetMenuItem
import com.ysdoing.notioncal.core.designsystem.SheetScaffold
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import com.ysdoing.notioncal.core.data.calendar.Recurrence
import com.ysdoing.notioncal.core.data.calendar.RepeatRule

internal val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
internal val dateFormat = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)

/**
 * WI-02 추가 폼: 제목(자동 포커스·키보드), 날짜, 시간(선택), DB.
 * Enter(완료)나 추가 버튼으로 저장한다. 저장하면 입력칸을 비워 연속으로 넣을 수 있다.
 */
@Composable
fun AddForm(
    initialDate: LocalDate,
    sources: List<DataSourceEntity>,
    defaultSourceId: String?,
    onAdd: (NewEvent) -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    /** WI-07 '내일'·'다음 주 월요일'의 기준일. */
    today: LocalDate = LocalDate.now(APP_ZONE),
    /** NS-10 반복 일정 여러 개 추가. null이면 '반복' 칩을 보이지 않는다. */
    onAddRepeated: ((List<NewEvent>) -> Unit)? = null,
    /** ED-04: 적다 만 제목이 있는지(시트를 닫기 전에 '변경을 버릴까요?'를 묻는다). */
    onDirtyChange: (Boolean) -> Unit = {},
    /**
     * 날짜 시트처럼 '보기'가 먼저인 곳: 제목 줄 하나만 두고 날짜·시간·반복·DB 칩은 제목 칸을 처음 누를 때 편다
     * (펴면 시트를 닫을 때까지 그대로 — 칩을 누르느라 포커스가 옮겨가도 접히지 않는다).
     */
    collapsed: Boolean = false,
) {
    var title by rememberSaveable { mutableStateOf("") }
    ReportDirty(title.isNotBlank(), onDirtyChange)
    var date by rememberSaveable(initialDate) { mutableStateOf(initialDate) }
    var time by rememberSaveable(stateSaver = TimeRangeSaver) { mutableStateOf<TimeRange?>(null) }
    // 칩을 직접 바꾸면 그 값이 빠른 입력 해석보다 앞선다.
    var dateTouched by rememberSaveable(initialDate) { mutableStateOf(false) }
    var timeTouched by rememberSaveable { mutableStateOf(false) }
    var sourceId by rememberSaveable(defaultSourceId) { mutableStateOf(defaultSourceId) }
    var repeat by rememberSaveable(stateSaver = RepeatSaver) { mutableStateOf<RepeatRule?>(null) }
    var confirming by remember { mutableStateOf<List<NewEvent>?>(null) }
    var expanded by rememberSaveable { mutableStateOf(!collapsed) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val windowInfo = LocalWindowInfo.current
    // WI-01: 시트가 뜨면 바로 키보드. 창이 포커스를 얻기 전에 요청하면 무시되므로(실기기 확인) 창 포커스를 기다린다.
    LaunchedEffect(autoFocus) {
        if (!autoFocus) return@LaunchedEffect
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        focus.requestFocus()
        keyboard?.show()
    }

    if (sources.isEmpty()) {
        Text(stringResource(R.string.qs_no_database), modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error)
        return
    }
    // WI-07: '내일 3시 회의' → 날짜·시간은 칩으로, 남은 글자는 제목으로.
    val parsed = remember(title, today) { QuickInputParser.parse(title, today) }
    val shownDate = parsed.date?.takeUnless { dateTouched } ?: date
    val shownEnd = parsed.endDate?.takeUnless { dateTouched }
    val shownTime = parsed.start?.takeUnless { timeTouched }?.let { s -> TimeRange(s, parsed.end ?: s.plusHours(1)) } ?: time
    val submit = {
        val target = sourceId ?: sources.first().dataSourceId
        if (title.isNotBlank()) {
            val cleanTitle = parsed.title.takeIf { parsed.hasSchedule && it.isNotBlank() } ?: title.trim()
            val rule = repeat
            if (rule != null && onAddRepeated != null) {
                // NS-10: 날짜를 펼쳐 만들기 전에 개수·미리보기를 확인받는다. 기간 일정은 길이를 유지한다.
                val span = Recurrence.spanDays(shownDate, shownEnd)
                confirming = Recurrence.expand(shownDate, rule).map { day ->
                    NewEvent(cleanTitle, day, shownTime, target, shownEnd?.let { day.plusDays(span) })
                }
            } else {
                onAdd(NewEvent(cleanTitle, shownDate, shownTime, target, shownEnd))
                title = ""
                dateTouched = false
                timeTouched = false
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged { if (it.isFocused) expanded = true },
                label = { Text(stringResource(R.string.qs_title_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Button(onClick = submit, enabled = title.isNotBlank()) { Text(stringResource(R.string.qs_add)) }
        }
        if (parsed.hasSchedule && parsed.title.isNotBlank()) {
            Text(
                stringResource(R.string.qs_parsed_title, parsed.title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (expanded) {
            // 1줄: 언제(날짜·시간·반복). 글꼴을 키워도 잘리지 않게 넘치면 다음 줄로 내린다.
            ChipFlow {
                DateChip(shownDate, shownEnd) {
                    date = it
                    dateTouched = true
                }
                TimeChip(shownTime, nextDayLabel = shownEnd == null) {
                    time = it
                    timeTouched = true
                }
                if (onAddRepeated != null) RepeatChip(repeat, shownDate) { repeat = it }
            }
            // 2줄: 어디에(DB). DB가 많아도 화면 밖으로 밀려 잘리지 않게 가로로 스크롤한다.
            if (sources.size > 1) {
                ChipScrollRow {
                    sources.forEach { s ->
                        FilterChip(selected = s.dataSourceId == (sourceId ?: sources.first().dataSourceId), onClick = { sourceId = s.dataSourceId }, label = {
                            Text(s.name, maxLines = 1)
                        })
                    }
                }
            }
        }
    }
    confirming?.let { events ->
        RepeatConfirmDialog(
            events = events,
            onConfirm = {
                onAddRepeated?.invoke(events)
                confirming = null
                repeat = null
                title = ""
                dateTouched = false
                timeTouched = false
            },
            onDismiss = { confirming = null },
        )
    }
}

/** WI-01·03: 그날 일정 목록. 체크박스로 완료, 행을 누르면 편집. */
@Composable
fun DayList(
    events: List<CalendarEvent>,
    onToggle: (CalendarEvent, Boolean) -> Unit,
    onOpen: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (events.isEmpty()) {
        Text(
            stringResource(R.string.qs_empty),
            modifier.padding(vertical = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    // 시트 전체가 스크롤하므로 목록은 따로 스크롤하지 않는다(UX-09, A-10).
    Column(modifier) {
        events.forEach { event ->
            val toggleLabel = stringResource(R.string.qs_toggle_done, event.title)
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(event) }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = event.done,
                    onCheckedChange = { onToggle(event, it) },
                    modifier = Modifier.semantics { contentDescription = toggleLabel },
                )
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color(NotionColors.argb(event.colorHex))))
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    // EX-11 강조 일정(예: 우선순위 '1st')은 제목을 일정 색 칸에 대비되는 굵은 글자로.
                    val emphasized = event.showsEmphasis
                    Text(
                        event.title,
                        modifier = if (emphasized) {
                            Modifier.clip(RoundedCornerShape(4.dp))
                                .background(Color(NotionColors.argb(event.colorHex)))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        } else {
                            Modifier
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (event.done) TextDecoration.LineThrough else null,
                        fontWeight = if (emphasized) FontWeight.Bold else null,
                        color = when {
                            emphasized -> Color(NotionColors.onColor(event.colorHex))
                            event.done -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(timeText(event), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (event.pending) Text(stringResource(R.string.qs_pending), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun timeText(event: CalendarEvent): String {
    val start = event.startTime ?: return stringResource(R.string.qs_all_day)
    val from = start.atZone(APP_ZONE).format(timeFormat)
    // 끝이 시작과 같은 시각이면(노션에서 끝 시간을 시작과 똑같이 둔 일정) '07:00–07:00' 대신 시작만 쓴다.
    val to = event.endTime?.takeIf { it != start }?.atZone(APP_ZONE)?.format(timeFormat)
    return if (to != null) "$from–$to" else from
}

/**
 * WI-05: 편집한 시작일·시간을 저장용 값으로 바꾼다. 기간 일정은 종일이든 시간 일정이든 날 수를 유지한다
 * (예: 22:00~다음 날 02:00 일정을 옮겨도 다음 날 02:00에 끝난다).
 */
internal fun editedDateValue(event: CalendarEvent, date: LocalDate, time: TimeRange?): DateValue {
    val span = event.endDate?.let { ChronoUnit.DAYS.between(event.startDate, it) } ?: 0
    return dateValueOf(date, time, date.plusDays(span))
}

/**
 * WI-05 편집 시트: 제목·날짜·시간·완료·색 기준 select, 설정에서 고른 추가 속성(EX-07). 아래 고정 '저장하기',
 * 더보기 메뉴에 노션에서 열기·지우기(휴지통). 바뀐 필드만 저장한다.
 */
@Composable
fun EventEditorForm(
    item: EditableEvent,
    onSave: (EventChange) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    /** DD-01 디데이로 고정했는지. null이면 고정 줄을 숨긴다. 누르면 바로 고정·해제한다(저장과 따로). */
    pinned: Boolean? = null,
    onPinChange: (Boolean) -> Unit = {},
    /** ED-04: 저장하지 않은 변경이 있는지(시트를 닫기 전에 '변경을 버릴까요?'를 묻는다). */
    onDirtyChange: (Boolean) -> Unit = {},
    /** 시트 머리줄 왼쪽(날짜 목록에서 열었을 때 뒤로 화살표). */
    navigationIcon: (@Composable () -> Unit)? = null,
    /** 시트 높이가 정해져 있으면(앱의 날짜 시트) 저장 버튼을 시트 맨 아래에 붙인다. */
    fillHeight: Boolean = false,
) {
    val event = item.event
    val context = LocalContext.current
    val originalTime = event.startTime?.let { s ->
        TimeRange(s.atZone(APP_ZONE).toLocalTime(), (event.endTime ?: s.plusSeconds(3600)).atZone(APP_ZONE).toLocalTime())
    }
    var title by rememberSaveable(event.pageId) { mutableStateOf(event.title) }
    var date by rememberSaveable(event.pageId) { mutableStateOf(event.startDate) }
    var time by rememberSaveable(event.pageId, stateSaver = TimeRangeSaver) { mutableStateOf(originalTime) }
    var done by rememberSaveable(event.pageId) { mutableStateOf(event.done) }
    var optionId by rememberSaveable(event.pageId) { mutableStateOf(item.colorOptionId) }
    var propEdits by rememberSaveable(event.pageId, stateSaver = PropEditsSaver) { mutableStateOf(emptyMap<String, PropValue>()) }
    // 저장 버튼이 보낼 변경. 비어 있지 않으면 저장하지 않은 변경이 있는 것이다.
    val change = EventChange(
        title = title.trim().takeIf { it != event.title.trim() && it.isNotBlank() }, // 노션 제목 끝의 공백은 고친 것이 아니다
        date = if (date != event.startDate || time != originalTime) editedDateValue(event, date, time) else null,
        done = done.takeIf { it != event.done },
        select = SelectValue(optionId).takeIf { optionId != item.colorOptionId },
        props = propEdits.filter { (id, value) -> value != (item.extraValues[id] ?: PropValue()) }.takeIf { it.isNotEmpty() },
    )
    ReportDirty(change != EventChange(), onDirtyChange)

    // UX-15: 저장은 아래 고정 주 버튼, 노션에서 열기·지우기는 위쪽 더보기 메뉴(지우기는 error 색).
    // 지우기는 확인을 묻지 않는다: 바로 지우고 4초 동안 되돌리기를 준다(UX-16).
    val openLabel = stringResource(R.string.qs_open_in_notion)
    val deleteLabel = stringResource(R.string.qs_delete)
    val menu = buildList {
        if (event.url.isNotBlank()) {
            add(SheetMenuItem(openLabel) {
                context.startActivity(Intent(Intent.ACTION_VIEW, event.url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
        }
        add(SheetMenuItem(deleteLabel, destructive = true, onClick = onDelete))
    }
    SheetScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.qs_edit_title), style = MaterialTheme.typography.titleLarge) },
        navigationIcon = navigationIcon,
        menu = menu,
        fillHeight = fillHeight,
        bottomCta = { BottomCta(stringResource(R.string.qs_save), onClick = { onSave(change) }) },
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.qs_title_hint)) },
            singleLine = true,
            // 제목에 노션 언급(@)이 있으면, 바꿔 저장할 때 언급이 글자로 바뀐다고 알린다(제목을 그대로 두면 언급은 유지).
            supportingText = if (item.titleHasMention) {
                { Text(stringResource(R.string.qs_title_mention_warning)) }
            } else {
                null
            },
            isError = item.titleHasMention && title.trim() != event.title,
        )
        ChipFlow {
            DateChip(date) { date = it }
            // 원래 하루짜리이거나 밤을 넘기는(다음 날 끝) 일정만: 날 수를 지키는 editedDateValue에서 그때만 '다음 날'이 맞다.
            TimeChip(time, nextDayLabel = event.endDate?.isAfter(event.startDate.plusDays(1)) != true) { time = it }
        }
        CheckboxRow(stringResource(R.string.qs_done), done) { done = it } // 글자도 눌리고 줄이 48dp 이상(A-4)
        if (item.colorOptions.isNotEmpty()) {
            // 추가 속성(예: Pri.)처럼 색 기준 속성(예: Ctgr)도 이름을 붙인다.
            item.colorPropName?.let { name ->
                Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ChipScrollRow {
                item.colorOptions.forEach { option ->
                    FilterChip(
                        selected = option.id == optionId,
                        onClick = { optionId = if (optionId == option.id) null else option.id },
                        label = { Text(option.name) },
                        leadingIcon = {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(NotionColors.argb(NotionColors.hexFor(option.color) ?: "#787774"))))
                        },
                    )
                }
            }
        }
        item.extraProps.forEach { prop ->
            ExtraPropEditor(
                prop = prop,
                value = propEdits[prop.id] ?: item.extraValues[prop.id] ?: PropValue(),
                onChange = { propEdits = propEdits + (prop.id to it) },
                key = "${event.pageId}/${prop.id}",
            )
        }
        if (pinned != null) {
            FilterChip(
                selected = pinned,
                onClick = { onPinChange(!pinned) },
                label = { Text(stringResource(if (pinned) R.string.qs_dday_pinned else R.string.qs_dday_pin)) },
                modifier = Modifier.testTag("ddayPin"),
            )
        }
    }
}

