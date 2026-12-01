package com.ysdoing.notioncal.feature.quicksheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ysdoing.notioncal.core.data.EditableEvent
import com.ysdoing.notioncal.core.designsystem.SheetScaffold
import com.ysdoing.notioncal.core.designsystem.UndoBar
import com.ysdoing.notioncal.core.designsystem.rememberDiscardGuard
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** 퀵 시트가 처음 보여줄 화면. */
sealed interface QuickSheetStart {
    /** WI-01 날짜 탭: 그날 목록 + 추가 입력칸. */
    data class Day(val date: LocalDate) : QuickSheetStart

    /** WI-02 + 버튼: 추가 입력칸만. */
    data class Add(val date: LocalDate) : QuickSheetStart

    /** WI-05 일정 탭: 편집. */
    data class Edit(val pageId: String) : QuickSheetStart
}

/**
 * 퀵 시트 본문. 위젯에서 여는 반투명 Activity와 앱의 날짜 시트(MV-04)가 같이 쓴다. 배치는 공용 [SheetScaffold](UX-15).
 * [onFinished]: 추가·편집·삭제를 마친 뒤(추가 모드·편집 모드에서 시트를 닫을 때) 부른다.
 */
@Composable
fun QuickSheetContent(
    start: QuickSheetStart,
    viewModel: QuickSheetViewModel,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    /** 시트 맨 아래 여백(시트 창이 내비게이션 바 높이를 모를 때, 앱의 날짜 시트). */
    bottomInset: Dp = 0.dp,
    /** 시트 높이가 정해져 있는지(앱의 날짜 시트). 그러면 편집의 저장 버튼을 맨 아래에 붙인다. */
    fillHeight: Boolean = false,
    /** ED-04: 편집·추가 중 저장하지 않은 내용이 있는지. 시트를 닫기 전에 '변경을 버릴까요?'를 묻는 데 쓴다. */
    onDirtyChange: (Boolean) -> Unit = {},
    /**
     * UX-16: 편집으로 연 시트에서 지워 시트가 닫힐 때 되돌리기를 시트 밖(달력 스낵바)에 맡긴다. null이면(위젯 시트) 시트 안에
     * 되돌리기 줄을 4초 보이고 닫는다. 날짜 목록에서 연 일정은 어느 쪽이든 목록 위 줄로 보인다.
     */
    onTrashedUndo: ((undo: () -> Unit) -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    // 날짜 모드에서 일정을 누르면 같은 시트 안에서 편집으로 넘어가고, 뒤로 가면 목록으로 돌아온다.
    var editing by rememberSaveable { mutableStateOf((start as? QuickSheetStart.Edit)?.pageId) }
    // ED-04: 시트 안에서 편집을 떠날 때(뒤로 화살표, 적다 만 추가를 두고 다른 일정 열기)도 고친 내용이 있으면 먼저 묻는다.
    var pendingLeave by remember { mutableStateOf<(() -> Unit)?>(null) }
    val leaveGuard = rememberDiscardGuard(onClose = { pendingLeave?.invoke(); pendingLeave = null })
    val reportDirty: (Boolean) -> Unit = { leaveGuard.dirty = it; onDirtyChange(it) }
    val leave = { action: () -> Unit ->
        pendingLeave = action
        if (leaveGuard.mayClose()) { action(); pendingLeave = null }
    }
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val defaultSource by viewModel.defaultSourceId.collectAsStateWithLifecycle()
    val sheetModifier = modifier.padding(bottom = bottomInset)

    val pageId = editing
    if (pageId != null) {
        // 읽는 중(null)과 일정이 없음(Found(null))을 가른다: 없으면 안내와 닫기를 보인다(빈 시트만 남지 않게).
        val lookup by remember(pageId) { viewModel.observeEvent(pageId).map(::Found) }.collectAsState(null)
        val current = lookup?.item
        val pinnedIds by viewModel.pinnedDdays.collectAsStateWithLifecycle()
        val back = { if (start is QuickSheetStart.Edit) onFinished() else editing = null }
        val backIcon: (@Composable () -> Unit)? = if (start !is QuickSheetStart.Edit) {
            {
                IconButton(onClick = { leave { editing = null } }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.qs_back))
                }
            }
        } else {
            null
        }
        // 직접 지우는 중에는 일정이 먼저 사라져도 '찾을 수 없음'을 띄우지 않는다(시트가 곧 닫히거나 되돌린다).
        var trashing by remember(pageId) { mutableStateOf(false) }
        // 위젯 시트(편집으로 연 시트)에서 지운 뒤 시트 안에 보이는 되돌리기.
        var trashedHere by remember(pageId) { mutableStateOf<TrashUndo?>(null) }
        LaunchedEffect(current != null) { if (current != null && trashedHere == null) trashing = false }
        val undoHere = trashedHere
        when {
            undoHere != null -> SheetScaffold(sheetModifier) {
                UndoBar(stringResource(R.string.qs_trashed), onUndo = {
                    viewModel.undoTrash(undoHere)
                    trashedHere = null
                })
                LaunchedEffect(undoHere) {
                    delay(QuickSheetViewModel.UNDO_SHOWN_MS)
                    onFinished()
                }
            }
            current != null -> EventEditorForm(
                item = current,
                onSave = { change ->
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm) // UX-14
                    viewModel.save(pageId, change, onSaved = back)
                },
                onDelete = {
                    trashing = true
                    viewModel.trash(pageId) { undo ->
                        when {
                            undo == null || start !is QuickSheetStart.Edit -> back()
                            onTrashedUndo != null -> {
                                back()
                                onTrashedUndo { viewModel.undoTrash(undo) }
                            }
                            else -> trashedHere = undo
                        }
                    }
                },
                pinned = viewModel.isDdayPinned(pageId, pinnedIds),
                onPinChange = { viewModel.setDdayPinned(pageId, it) },
                onDirtyChange = reportDirty,
                navigationIcon = backIcon,
                fillHeight = fillHeight,
                modifier = sheetModifier,
            )
            lookup != null && !trashing -> SheetScaffold(
                sheetModifier,
                title = { Text(stringResource(R.string.qs_edit_title), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = backIcon,
            ) {
                Text(stringResource(R.string.qs_event_missing), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = back) { Text(stringResource(R.string.qs_close)) }
            }
            else -> Unit
        }
        return
    }
    when (start) {
        is QuickSheetStart.Add -> SheetScaffold(
            sheetModifier,
            title = { Text(stringResource(R.string.qs_add_title), style = MaterialTheme.typography.titleLarge) },
        ) {
            // 빠른 추가는 입력칸 옆 '추가'(키보드 완료와 같다)로 연속 입력한다: 아래 고정 버튼 대신 입력 줄 안에 둔다.
            AddForm(
                start.date, sources, defaultSource, autoFocus = autoFocus,
                onAdd = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm) // UX-14
                    viewModel.add(it, onAdded = onFinished)
                },
                onAddRepeated = { viewModel.addAll(it, onAdded = onFinished) },
                onDirtyChange = reportDirty,
            )
        }
        is QuickSheetStart.Day -> {
            LaunchedEffect(start.date) { viewModel.showDay(start.date) }
            // 지금 연 날짜의 값만 쓴다(다른 날을 열면 첫 화면에 직전 날의 값이 남아 있다).
            val events = viewModel.dayEvents.collectAsStateWithLifecycle().value.on(start.date, emptyList())
            val holiday = viewModel.dayHoliday.collectAsStateWithLifecycle().value.on(start.date, null)
            val weather = viewModel.dayWeather.collectAsStateWithLifecycle().value.on(start.date, DayWeather())
            SheetScaffold(
                sheetModifier,
                // 공휴일 이름은 날짜 옆에 따로(일요일 빨강), 가운뎃점으로 잇지 않는다.
                title = {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(dayTitle(start.date), style = MaterialTheme.typography.titleLarge)
                        holiday?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error) }
                    }
                },
            ) {
                if (!weather.isEmpty) DayWeatherStrip(weather)
                AddForm(
                    start.date, sources, defaultSource, autoFocus = autoFocus,
                    onAdd = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm) // UX-14
                        viewModel.add(it)
                    },
                    onAddRepeated = { viewModel.addAll(it) },
                    onDirtyChange = reportDirty,
                    // 날짜 시트는 그날 일정을 보는 곳이 먼저다: 추가는 제목 한 줄로 접어 두고 누르면 칩을 편다.
                    collapsed = true,
                )
                HorizontalDivider()
                // UX-16: 목록에서 연 일정을 지우고 돌아오면 목록 위에 되돌리기 줄.
                viewModel.trashed.collectAsStateWithLifecycle().value?.let { undo ->
                    UndoBar(stringResource(R.string.qs_trashed), onUndo = { viewModel.undoTrash(undo) })
                }
                DayList(
                    events = events,
                    onToggle = { event, done ->
                        // UX-14: 완료는 확인, 완료 풀기는 끔 햅틱.
                        haptic.performHapticFeedback(if (done) HapticFeedbackType.Confirm else HapticFeedbackType.ToggleOff)
                        viewModel.setDone(event.pageId, done)
                    },
                    onOpen = { event -> leave { editing = event.pageId } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        is QuickSheetStart.Edit -> Unit // 위에서 처리
    }
}

/** 편집할 일정을 찾아본 결과([item]이 null이면 없음). 찾는 중(아직 결과 없음)과 가르려고 감싼다. */
private data class Found(val item: EditableEvent?)
