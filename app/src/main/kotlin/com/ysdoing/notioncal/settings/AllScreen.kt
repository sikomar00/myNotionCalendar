package com.ysdoing.notioncal.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ysdoing.notioncal.BuildConfig
import com.ysdoing.notioncal.R
import com.ysdoing.notioncal.core.data.SettingsTab
import com.ysdoing.notioncal.core.designsystem.ListRow
import com.ysdoing.notioncal.reminders.notificationPermissionGranted

/** AX-03 '전체' 탭의 줄 순서(위젯이 스크롤 없이 첫 화면에 보이게 셋째 줄). ST-01의 카테고리가 목록 줄이 된다. */
internal val ALL_ROWS = listOf(
    SettingsTab.CONNECTION,
    SettingsTab.DATABASE,
    SettingsTab.WIDGETS,
    SettingsTab.DISPLAY,
    SettingsTab.NOTIFICATIONS,
    SettingsTab.ABOUT,
)

/** 각 줄의 보조 글에 쓰는 값. */
internal data class AllSummary(
    val facts: SettingsFacts,
    val enabledSources: Int,
    val remindersEnabled: Boolean,
    val syncIntervalMinutes: Int,
)

/**
 * AX-03 '전체' 탭: 연결 상태·데이터베이스·위젯·화면·알림·동기화·도움말을 목록 줄(아이콘·제목·설명·화살표)로.
 * 누르면 그 설정 한 묶음을 연다. 손볼 것이 있는 줄(ST-03)은 아이콘에 점, 설명이 문제를 말하고 '문제 있음'으로 읽힌다.
 */
@Composable
fun AllRoute(onOpen: (SettingsTab) -> Unit, statusLine: @Composable () -> Unit = {}, viewModel: SettingsViewModel = hiltViewModel()) {
    val tokenSaved by viewModel.tokenSaved.collectAsStateWithLifecycle()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val exactAlarm by viewModel.exactAlarm.collectAsStateWithLifecycle()
    val schemaProblem by viewModel.schemaProblem.collectAsStateWithLifecycle()
    val syncProblem by viewModel.syncProblem.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // 권한·시스템 알림·정확한 알람은 시스템 설정에서 바꾸고 돌아올 때 달라지니 다시 보일 때마다 새로 본다.
    var notificationsOk by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        viewModel.refreshExactAlarm()
        notificationsOk = notificationPermissionGranted(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    val summary = AllSummary(
        facts = SettingsFacts(
            tokenSaved = tokenSaved,
            connectionFailed = false, // 연결 확인 결과는 설정 화면 안에서만 보인다.
            schemaProblem = schemaProblem,
            remindersBlocked = settings.remindersEnabled && (!exactAlarm || !notificationsOk),
            syncProblem = syncProblem,
        ),
        enabledSources = sources.count { it.enabled },
        remindersEnabled = settings.remindersEnabled,
        syncIntervalMinutes = settings.syncIntervalMinutes,
    )
    AllScreen(summary, onOpen, statusLine)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AllScreen(summary: AllSummary, onOpen: (SettingsTab) -> Unit, statusLine: @Composable () -> Unit = {}) {
    val badges = settingsBadges(summary.facts)
    val problem = stringResource(R.string.settings_tab_problem)
    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text(stringResource(R.string.all_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) })
                statusLine()
            }
        },
    ) { padding ->
        // 아래 80dp: 탭 공용 + 버튼이 마지막 줄을 가리지 않게(AX-10).
        LazyColumn(Modifier.padding(padding).fillMaxSize().testTag("allList"), contentPadding = PaddingValues(bottom = 80.dp)) {
            items(ALL_ROWS, key = { it.id }) { tab ->
                val bad = tab in badges
                ListRow(
                    title = stringResource(tab.label()),
                    supporting = supportingText(tab, summary, bad),
                    leading = { BadgedBox(badge = { if (bad) Badge() }) { Icon(tab.icon(), contentDescription = null) } },
                    onClick = { onOpen(tab) },
                    modifier = Modifier.testTag("all_${tab.id}").semantics { if (bad) stateDescription = problem },
                )
            }
        }
    }
}

@Composable
private fun supportingText(tab: SettingsTab, s: AllSummary, bad: Boolean): String = when (tab) {
    SettingsTab.CONNECTION -> stringResource(
        when {
            s.facts.tokenSaved == false -> R.string.all_connection_none
            bad -> R.string.all_connection_problem
            else -> R.string.all_connection_ok
        },
    )
    SettingsTab.DATABASE -> when {
        bad -> stringResource(R.string.all_databases_problem)
        s.enabledSources == 0 -> stringResource(R.string.all_databases_none)
        else -> stringResource(R.string.all_databases_count, s.enabledSources)
    }
    SettingsTab.WIDGETS -> stringResource(R.string.all_widgets)
    SettingsTab.DISPLAY -> stringResource(R.string.all_display)
    // 알림·동기화 한 줄: 문제가 있으면 그 문제(동기화 실패가 먼저), 아니면 '일정 알림 꺼짐 · 30분마다 맞춰요'.
    SettingsTab.NOTIFICATIONS -> when {
        bad && s.facts.syncProblem == SyncProblem.OTHER -> stringResource(R.string.all_sync_problem)
        bad -> stringResource(R.string.all_notifications_blocked)
        else -> stringResource(
            R.string.all_notifications_sync,
            stringResource(if (s.remindersEnabled) R.string.all_notifications_on else R.string.all_notifications_off),
            stringResource(R.string.all_sync_interval, s.syncIntervalMinutes),
        )
    }
    SettingsTab.ABOUT -> stringResource(R.string.all_about, BuildConfig.VERSION_NAME)
}
