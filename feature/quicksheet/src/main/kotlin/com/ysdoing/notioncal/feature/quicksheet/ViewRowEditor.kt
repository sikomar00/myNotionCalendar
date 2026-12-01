package com.ysdoing.notioncal.feature.quicksheet

import com.ysdoing.notioncal.core.data.view.NotionPerson
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.ysdoing.notioncal.core.designsystem.BottomCta
import com.ysdoing.notioncal.core.designsystem.SheetMenuItem
import com.ysdoing.notioncal.core.designsystem.SheetScaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ysdoing.notioncal.core.data.view.ViewAction
import com.ysdoing.notioncal.core.data.view.ViewBoard
import com.ysdoing.notioncal.core.data.view.ViewJson
import com.ysdoing.notioncal.core.data.view.ViewRow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement

/** 편집 중인 값(속성 ID → 값)을 프로세스가 죽었다 살아나도 남게 JSON 글자로 저장한다(PF-06). 값이 작아 복원 때 풀어도 부담이 없다. */
private val EditsSaver = Saver<Map<String, JsonElement>, String>(save = { ViewJson.encodeTyped(it) }, restore = { ViewJson.typed(it) })

/**
 * 편집 시트가 바깥에 맡기는 일 묶음: 저장(성공 여부)·휴지통·노션에서 열기·닫기. 노션 쓰기는 호출한 쪽이 쓰기 큐로 보낸다.
 * [actions]는 이 보기의 액션 버튼(Phase 12c IX-07, 위젯 설정에서 읽어 온 것)이고 [onAction]이 그 행에 적용한 결과(모두 적용됐으면 true)를 돌려준다.
 */
class ViewRowActions(
    val onSave: suspend (Map<String, JsonElement>) -> Boolean,
    val onTrash: suspend () -> Unit,
    val onOpen: (String) -> Unit,
    val onClose: () -> Unit,
    val actions: List<ViewAction> = emptyList(),
    val onAction: suspend (ViewAction) -> Boolean = { false },
    /** PR 3단계 '노션의 나'(설정 › 노션 연결에서 고른 사람). 사람 속성에 넣고 뺀다. 고르기 전에는 null. */
    val me: NotionPerson? = null,
)

/**
 * Phase 11b ED-01~05 보기 행 편집 시트의 내용. 보기의 표시 속성을 순서대로 유형별 편집기(읽기 전용은 잠금)로 보이고,
 * 저장은 바뀐 속성만 [ViewRowActions.onSave]로 넘긴다(성공이면 [ViewRowActions.onClose]).
 * 휴지통은 확인한 뒤 [ViewRowActions.onTrash], 열기는 [ViewRowActions.onOpen]에 행 주소를 준다.
 * 저장 안 한 변경이 생기고 사라지는 것은 [onDirtyChange]로 알린다(닫기 확인용, ED-04).
 * 바뀐 것은 시트를 연 때의 값과 견준다: 연 뒤 동기화로 행이 바뀌어도 건드리지 않은 칸은 바뀐 것이 아니다.
 */
@Composable
fun ViewRowEditor(
    board: ViewBoard,
    row: ViewRow,
    actions: ViewRowActions,
    modifier: Modifier = Modifier,
    onDirtyChange: (Boolean) -> Unit = {},
    bottomInset: Dp = 0.dp,
) {
    val props = rowProps(board, row)
    val columns = props.filterIsInstance<RowProp.Editable>().map { it.column }
    val initial = remember(row.pageId) { row.typed }
    var edits by rememberSaveable(row.pageId, stateSaver = EditsSaver) { mutableStateOf(row.typed) }
    var invalid by rememberSaveable(row.pageId) { mutableStateOf(emptyList<String>()) }
    val dirty = changedValues(columns, initial, edits).isNotEmpty()
    LaunchedEffect(dirty) { onDirtyChange(dirty) }

    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) } // 다시 만들어진 뒤 '저장 중'으로 남지 않게 저장하지 않는다
    var failure by rememberSaveable { mutableIntStateOf(0) } // 실패 문구의 문자열 자원(0이면 없음)
    var confirmTrash by rememberSaveable { mutableStateOf(false) }
    val canSave = dirty && invalid.isEmpty()
    // UX-15: 저장은 아래 고정 주 버튼, 노션에서 열기·지우기는 더보기 메뉴(지우기는 error 색, 확인 대화상자를 거친다).
    val openLabel = stringResource(R.string.qs_open_in_notion)
    val deleteLabel = stringResource(R.string.qs_delete)
    val menu = buildList {
        if (row.url.isNotBlank()) add(SheetMenuItem(openLabel) { actions.onOpen(row.url) })
        add(SheetMenuItem(deleteLabel, destructive = true) { confirmTrash = true })
    }
    SheetScaffold(
        modifier = modifier.padding(bottom = bottomInset),
        title = {
            Text(rowTitle(board, row).ifBlank { stringResource(R.string.vre_untitled) }, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        menu = menu,
        bottomCta = {
            BottomCta(
                stringResource(R.string.qs_save),
                onClick = {
                    scope.launch {
                        saving = true
                        failure = 0
                        val saved = actions.onSave(changedValues(columns, initial, edits))
                        saving = false
                        if (saved) actions.onClose() else failure = R.string.vre_save_failed
                    }
                },
                enabled = canSave && !saving,
            )
        },
    ) {
        props.forEach { prop ->
            when (prop) {
                is RowProp.Editable -> key(prop.column.id) {
                    val id = prop.column.id
                    PropField(
                        prop.column, edits[id],
                        onChange = { value -> edits = if (value == null) edits - id else edits + (id to value) },
                        onInvalid = { bad -> invalid = if (bad) (invalid - id) + id else invalid - id },
                        me = actions.me,
                    )
                }
                is RowProp.Locked -> LockedProp(prop)
            }
        }
        if (failure != 0) Text(stringResource(failure), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        ActionButtons(dirty, saving, actions, onBusy = { saving = it }, onFailure = { failure = it })
    }
    if (confirmTrash) {
        AlertDialog(
            onDismissRequest = { confirmTrash = false },
            title = { Text(stringResource(R.string.qs_delete_confirm_title)) },
            text = { Text(stringResource(R.string.qs_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmTrash = false
                    scope.launch {
                        actions.onTrash()
                        actions.onClose()
                    }
                }) { Text(stringResource(R.string.qs_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmTrash = false }) { Text(stringResource(R.string.qs_cancel)) } },
        )
    }
}

/**
 * IX-07 액션 버튼: 내용 맨 아래 한 줄. 고친 값이 저장 전이면([dirty]) 액션이 그 값을 덮어 버리니 막고 이유를 알린다.
 * 보기 행 지우기는 위젯 체크처럼 되돌리기 줄을 띄울 자리가 없어(시트가 곧 닫힌다) 확인 대화상자를 그대로 둔다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionButtons(dirty: Boolean, saving: Boolean, actions: ViewRowActions, onBusy: (Boolean) -> Unit, onFailure: (Int) -> Unit) {
    if (actions.actions.isEmpty()) return
    val scope = rememberCoroutineScope()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.actions.forEach { action ->
            OutlinedButton(
                onClick = {
                    scope.launch {
                        onBusy(true)
                        onFailure(0)
                        val applied = actions.onAction(action)
                        onBusy(false)
                        if (applied) actions.onClose() else onFailure(R.string.vre_action_failed)
                    }
                },
                enabled = !dirty && !saving,
            ) { Text(action.name) }
        }
    }
    if (dirty) Text(stringResource(R.string.vre_action_dirty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** 시트 머리에 쓸 행 제목: 제목 속성의 표시 글자(제목 속성이 보기에 없으면 첫 칸). */
private fun rowTitle(board: ViewBoard, row: ViewRow): String {
    val index = board.columns.indexOfFirst { name -> board.columnInfo.firstOrNull { it.name == name }?.type == "title" }.takeIf { it >= 0 } ?: 0
    return row.cells.getOrNull(index).orEmpty()
}
