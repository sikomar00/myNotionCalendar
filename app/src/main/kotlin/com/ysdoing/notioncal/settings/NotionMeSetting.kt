package com.ysdoing.notioncal.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ysdoing.notioncal.R
import com.ysdoing.notioncal.core.data.view.NotionPerson
import com.ysdoing.notioncal.core.designsystem.ListRadioRow
import com.ysdoing.notioncal.core.designsystem.ListRow

/**
 * PR 3단계 '노션의 나'(설정 › 노션 연결). 노션 연결 키(내부 통합)로는 '나'가 누구인지 알 수 없어 한 번 고른다.
 * 줄을 누르면 후보(받아 둔 보기 행의 사람 + 권한이 있으면 워크스페이스 사람)를 읽어 고르게 한다. 고르면 바로 저장하고 닫는다.
 */
@Composable
internal fun NotionMeItem(me: NotionPerson?, loadCandidates: suspend () -> List<NotionPerson>, onPick: (NotionPerson?) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    ListRow(
        me?.name?.ifBlank { null } ?: stringResource(R.string.settings_me_none),
        modifier = Modifier.testTag("notionMe"),
        onClick = { picking = true },
    )
    if (picking) {
        val candidates by produceState<List<NotionPerson>?>(null) { value = loadCandidates() }
        NotionMeDialog(
            me = me,
            candidates = candidates,
            onPick = {
                onPick(it)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

/** [candidates]가 null이면 읽는 중이다. 지금 고른 사람이 후보에 없어도(행이 지워짐 등) 맨 위에 남겨 고른 것을 보인다. */
@Composable
internal fun NotionMeDialog(me: NotionPerson?, candidates: List<NotionPerson>?, onPick: (NotionPerson?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_me_pick_title)) },
        text = {
            when {
                candidates == null -> Column {
                    Text(stringResource(R.string.settings_me_loading), style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(Modifier.padding(top = 12.dp))
                }
                candidates.isEmpty() && me == null ->
                    Text(stringResource(R.string.settings_me_empty), style = MaterialTheme.typography.bodyMedium)
                else -> {
                    val shown = if (me != null && candidates.none { it.id == me.id }) listOf(me) + candidates else candidates
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        shown.forEach { person ->
                            ListRadioRow(person.name.ifBlank { person.id.take(8) }, selected = person.id == me?.id) { onPick(person) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
        dismissButton = if (me != null) ({ TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.settings_me_clear)) } }) else null,
    )
}
