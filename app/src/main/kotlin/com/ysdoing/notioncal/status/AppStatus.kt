package com.ysdoing.notioncal.status

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ysdoing.notioncal.R
import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.SchemaIssue
import com.ysdoing.notioncal.core.data.db.ConflictEntity
import com.ysdoing.notioncal.core.designsystem.BottomCta
import com.ysdoing.notioncal.core.designsystem.ListRow
import com.ysdoing.notioncal.core.designsystem.SheetScaffold
import com.ysdoing.notioncal.core.designsystem.StatusLine
import com.ysdoing.notioncal.core.designsystem.StatusTone
import com.ysdoing.notioncal.feature.diagnostics.BatteryGuideContent
import com.ysdoing.notioncal.feature.diagnostics.BatteryGuideViewModel
import java.time.LocalDate

/** 안내 버튼이 여는 곳. ST-04: 인증 오류는 연결, 공유 안 됨은 데이터베이스, 첫 안내는 처음 설정(온보딩). */
data class StatusActions(
    val onOpenConnection: () -> Unit = {},
    val onOpenDatabase: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onReconnect: (databaseId: String, dataSourceId: String) -> Unit = { _, _ -> },
    /** AX-06 처음 설정(온보딩)을 다시 연다. 데이터베이스가 하나도 없을 때의 안내가 쓴다. */
    val onStartOnboarding: () -> Unit = onOpenSettings,
)

/**
 * AX-04 모든 탭 위쪽의 상태 줄 + 안내 하나. 줄을 누르면 동기화 시트(지금 맞추기, 데이터베이스별 시각, 못 보낸 항목)를 연다.
 * PF-05: 인증·공유 오류여도 화면 내용은 그대로 두고 안내만 띄운다. [trailing]은 줄 오른쪽 끝(달력은 오늘 날씨).
 */
@Composable
fun AppStatus(
    actions: StatusActions,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    viewModel: StatusViewModel = hiltViewModel(),
    battery: BatteryGuideViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val batteryVisible by battery.visible.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        battery.refresh()
        onPauseOrDispose { }
    }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    AppStatusContent(
        state = state,
        today = LocalDate.now(APP_ZONE),
        // AX-05: 첫 화면 상시 배너 없음. 최적화 중이고 동기화가 실제로 늦을 때만 띄운다(처음 안내는 온보딩 끝에 한 번).
        banner = pickBanner(state, batteryVisible && syncLate(state, System.currentTimeMillis())),
        actions = actions,
        onOpenSheet = { sheetOpen = true },
        onAcknowledgeSchema = viewModel::acknowledgeSchema,
        onOpenBatterySettings = { battery.openSettings(context) },
        onDismissBattery = battery::dismiss,
        trailing = trailing,
    )
    if (sheetOpen) {
        SyncSheet(
            state = state,
            today = LocalDate.now(APP_ZONE),
            onSyncNow = viewModel::syncNow,
            onAcknowledgeIssues = viewModel::acknowledgeIssues,
            onResolveUncertain = viewModel::resolveUncertainCreate,
            onDismiss = { sheetOpen = false },
        )
    }
}

@Composable
fun AppStatusContent(
    state: AppStatusState,
    today: LocalDate,
    banner: StatusBanner?,
    actions: StatusActions,
    onOpenSheet: () -> Unit,
    onAcknowledgeSchema: (String) -> Unit = {},
    onOpenBatterySettings: () -> Unit = {},
    onDismissBattery: () -> Unit = {},
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    // AX-08: 안내가 생기고 사라질 때 아래 내용이 툭 밀리지 않게 높이를 부드럽게 바꾼다.
    Column(Modifier.fillMaxWidth().animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
        StatusLine(
            text = statusText(state, today),
            tone = when (statusKind(state)) {
                StatusKind.CONNECTION_PROBLEM -> StatusTone.ERROR
                StatusKind.FAILED, StatusKind.PENDING -> StatusTone.ATTENTION
                else -> StatusTone.NEUTRAL
            },
            onClick = onOpenSheet,
            trailing = trailing,
            modifier = Modifier.testTag("statusLine"),
        )
        when (banner) {
            null -> Unit
            StatusBanner.AUTH -> BannerCard(stringResource(R.string.status_banner_auth), error = true, stringResource(R.string.status_banner_open), actions.onOpenConnection)
            StatusBanner.NOT_SHARED -> BannerCard(stringResource(R.string.status_banner_not_shared), error = true, stringResource(R.string.status_banner_open), actions.onOpenDatabase)
            StatusBanner.WRITE_ISSUES -> {
                val rejected = state.writeIssues.count { it.kind == "REJECTED" }
                BannerCard(
                    stringResource(R.string.status_write_issues, rejected, state.writeIssues.size - rejected),
                    error = false,
                    stringResource(R.string.status_write_issues_show),
                    onOpenSheet,
                )
            }
            StatusBanner.SCHEMA -> SchemaCard(state.schemaAlerts.first(), actions.onReconnect, onAcknowledgeSchema)
            StatusBanner.ONBOARDING -> BannerCard(stringResource(R.string.status_onboarding), error = false, stringResource(R.string.status_banner_start), actions.onStartOnboarding)
            StatusBanner.BATTERY -> BatteryGuideContent(onOpenSettings = onOpenBatterySettings, onDismiss = onDismissBattery)
        }
    }
}

@Composable
private fun statusText(state: AppStatusState, today: LocalDate): String {
    val last = state.lastSuccessAt?.let { syncTimeText(it, today) }
    return when (statusKind(state)) {
        StatusKind.SYNCING -> stringResource(R.string.status_syncing)
        StatusKind.CONNECTION_PROBLEM -> stringResource(R.string.status_connection_problem)
        StatusKind.FAILED -> if (last != null) stringResource(R.string.status_failed_since, last) else stringResource(R.string.status_failed)
        StatusKind.PENDING -> if (last != null) {
            stringResource(R.string.status_pending_since, last, state.pendingWrites)
        } else {
            stringResource(R.string.status_pending, state.pendingWrites)
        }
        StatusKind.SYNCED -> stringResource(R.string.status_synced, last.orEmpty())
        StatusKind.NEVER -> stringResource(R.string.status_never)
    }
}

/** 한 줄 안내 카드(글 + 오른쪽 동작 하나). 문제는 error 면, 그 밖은 강조 면. */
@Composable
private fun BannerCard(text: String, error: Boolean, actionLabel: String, onAction: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).testTag("statusBanner"),
        color = if (error) scheme.errorContainer else scheme.secondaryContainer,
        contentColor = if (error) scheme.onErrorContainer else scheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** NS-09: 매핑한 속성이 사라지거나 바뀌었을 때. 제목·날짜가 없으면 그 데이터베이스는 동기화를 멈추고 '속성 연결'로 다시 고르게 한다. */
@Composable
private fun SchemaCard(alert: SchemaAlert, onReconnect: (String, String) -> Unit, onAcknowledge: (String) -> Unit) {
    val blocked = alert.issues.any { it.blocksSync }
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).testTag("statusBanner"),
        color = if (blocked) scheme.errorContainer else scheme.secondaryContainer,
        contentColor = if (blocked) scheme.onErrorContainer else scheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 10.dp)) {
            alert.issues.forEach { issue ->
                Text(schemaMessage(alert.name, issue), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 12.dp))
            }
            Row(Modifier.align(Alignment.End)) {
                if (alert.issues.any { it.kind != SchemaIssue.RENAMED }) {
                    TextButton(onClick = { onReconnect(alert.databaseId, alert.dataSourceId) }) { Text(stringResource(R.string.schema_reconnect)) }
                }
                TextButton(onClick = { onAcknowledge(alert.dataSourceId) }) { Text(stringResource(R.string.schema_ack)) }
            }
        }
    }
}

@Composable
private fun schemaMessage(dbName: String, issue: SchemaIssue): String {
    val role = stringResource(
        when (issue.role) {
            SchemaIssue.TITLE -> R.string.schema_role_title
            SchemaIssue.DATE -> R.string.schema_role_date
            SchemaIssue.DONE -> R.string.schema_role_done
            SchemaIssue.COLOR -> R.string.schema_role_color
            else -> R.string.schema_role_sort
        },
    )
    val prop = issue.oldName?.let { "'$it'" } ?: role
    return when {
        issue.kind == SchemaIssue.RENAMED -> stringResource(R.string.schema_renamed, dbName, issue.oldName.orEmpty(), issue.newName.orEmpty())
        issue.blocksSync && issue.kind == SchemaIssue.MISSING -> stringResource(R.string.schema_missing_required, dbName, role, prop)
        issue.blocksSync -> stringResource(R.string.schema_type_required, dbName, role, prop)
        issue.kind == SchemaIssue.MISSING -> stringResource(R.string.schema_missing_optional, dbName, role, prop)
        else -> stringResource(R.string.schema_type_optional, dbName, role, prop)
    }
}

/** AX-04 동기화 시트: 지금 상태, 노션에 보낼 변경, 데이터베이스별 마지막으로 맞춘 시각, 노션에 보낸 결과(못 보낸 항목). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncSheet(
    state: AppStatusState,
    today: LocalDate,
    onSyncNow: () -> Unit,
    onAcknowledgeIssues: () -> Unit,
    onResolveUncertain: (ConflictEntity, Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        SyncSheetContent(state, today, onSyncNow, onAcknowledgeIssues, onResolveUncertain)
    }
}

@Composable
fun SyncSheetContent(state: AppStatusState, today: LocalDate, onSyncNow: () -> Unit, onAcknowledgeIssues: () -> Unit, onResolveUncertain: (ConflictEntity, Boolean) -> Unit = { _, _ -> }) {
    SheetScaffold(
        title = { Text(stringResource(R.string.status_sheet_title), style = MaterialTheme.typography.titleLarge) },
        bottomCta = {
            BottomCta(
                text = stringResource(if (state.syncing) R.string.status_syncing else R.string.status_sync_now),
                onClick = onSyncNow,
                enabled = !state.syncing,
            )
        },
    ) {
        Text(statusText(state, today), style = MaterialTheme.typography.bodyLarge)
        if (state.pendingWrites > 0) {
            Text(stringResource(R.string.status_pending_note, state.pendingWrites), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.writeIssues.isNotEmpty()) {
            SheetSection(stringResource(R.string.status_issues_title))
            state.writeIssues.take(MAX_ISSUES).forEach { issue ->
                Text(
                    "• ${issue.title.ifBlank { stringResource(R.string.status_issue_untitled) }}: ${issueText(issue)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (issue.kind == "CREATE_UNCERTAIN") {
                    TextButton(onClick = { onResolveUncertain(issue, false) }) { Text(stringResource(R.string.status_create_exists)) }
                    TextButton(onClick = { onResolveUncertain(issue, true) }) { Text(stringResource(R.string.status_create_retry)) }
                }
            }
            TextButton(onClick = onAcknowledgeIssues, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.status_issues_ack)) }
        }
        if (state.sources.isNotEmpty()) {
            SheetSection(stringResource(R.string.status_sources_title))
            Column {
                state.sources.forEachIndexed { i, source ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListRow(
                        title = source.name,
                        trailing = {
                            Text(
                                source.lastSyncAt?.let { syncTimeText(it, today) } ?: stringResource(R.string.status_source_never),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetSection(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun issueText(issue: ConflictEntity): String = when (issue.kind) {
    "CREATE_UNCERTAIN" -> stringResource(R.string.status_create_uncertain)
    "REJECTED" -> stringResource(R.string.status_issue_rejected)
    "REMOTE_DELETED" -> stringResource(R.string.status_issue_remote_deleted)
    else -> stringResource(R.string.status_issue_conflict, issue.localValue.orEmpty(), issue.remoteValue.orEmpty())
}

private const val MAX_ISSUES = 20
