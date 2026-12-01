package com.ysdoing.notioncal.onboarding

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ysdoing.notioncal.R
import com.ysdoing.notioncal.core.designsystem.BottomCta
import com.ysdoing.notioncal.core.designsystem.NotionIcons
import com.ysdoing.notioncal.core.sync.ConnectionResult
import com.ysdoing.notioncal.core.sync.SharedDatabase
import com.ysdoing.notioncal.feature.diagnostics.BatteryGuideViewModel
import com.ysdoing.notioncal.settings.ConnectionUi
import com.ysdoing.notioncal.settings.SharedDatabaseList
import com.ysdoing.notioncal.settings.SharedListUi
import com.ysdoing.notioncal.settings.WidgetGalleryRow
import com.ysdoing.notioncal.settings.text
import com.ysdoing.notioncal.widget.WidgetGallery
import kotlinx.coroutines.delay

/** 노션 통합(연결 키) 만들기 페이지. */
private const val NOTION_INTEGRATIONS_URL = "https://www.notion.so/profile/integrations"

/** 마지막 단계(0부터). */
private const val LAST_STEP = 2

/**
 * AX-06 처음 설정: 한 화면에 한 단계, 주 동작은 아래 고정 버튼. 어느 단계에서든 '나중에'로 나갈 수 있다.
 * [onPickDatabase]는 ②에서 고른 데이터베이스를 등록 화면(종류 추정·확인)으로 연다.
 */
@Composable
fun OnboardingRoute(
    onPickDatabase: (SharedDatabase) -> Unit,
    onAddByLink: () -> Unit,
    onDone: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
    battery: BatteryGuideViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val tokenSaved by viewModel.tokenSaved.collectAsStateWithLifecycle()
    val connection by viewModel.connectionState.collectAsStateWithLifecycle()
    val shared by viewModel.shared.collectAsStateWithLifecycle()
    val added by viewModel.added.collectAsStateWithLifecycle()
    val batteryVisible by battery.visible.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }
    LifecycleResumeEffect(step) {
        // 등록 화면·시스템 설정에서 돌아오면 목록('등록됨')과 배터리 상태를 새로 본다.
        if (step == 1 && tokenSaved == true) viewModel.loadShared()
        if (step == LAST_STEP) battery.refresh()
        onPauseOrDispose { }
    }
    val finish = {
        viewModel.finish()
        onDone()
    }
    OnboardingContent(
        step = step,
        onStep = { step = it },
        tokenSaved = tokenSaved,
        connection = connection,
        onConnect = viewModel::connect,
        onOpenIntegrations = {
            context.startActivity(Intent(Intent.ACTION_VIEW, NOTION_INTEGRATIONS_URL.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        },
        readClipboard = { context.readClipText() },
        shared = shared,
        added = added,
        onLoadShared = viewModel::loadShared,
        onPickDatabase = onPickDatabase,
        onAddByLink = onAddByLink,
        canPin = WidgetGallery.canPin(context),
        onPin = { WidgetGallery.pin(context, it) },
        showBattery = batteryVisible,
        onOpenBattery = { battery.openSettings(context) },
        onFinish = finish,
    )
}

/** 사용자가 '붙여 넣기'를 눌렀을 때만 클립보드를 읽는다(읽은 글은 저장 전 모양만 확인하고 남기지 않는다). */
private fun Context.readClipText(): String? {
    val clipboard = getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(this)?.toString()
}

/** [OnboardingRoute]의 그림(시험이 직접 그린다). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnboardingContent(
    step: Int,
    onStep: (Int) -> Unit,
    tokenSaved: Boolean?,
    connection: ConnectionUi,
    onConnect: (String) -> Boolean,
    onOpenIntegrations: () -> Unit,
    readClipboard: () -> String?,
    shared: SharedListUi,
    added: AddedSoFar,
    onLoadShared: () -> Unit,
    onPickDatabase: (SharedDatabase) -> Unit,
    onAddByLink: () -> Unit,
    canPin: Boolean,
    onPin: (WidgetGallery.Entry) -> Unit,
    showBattery: Boolean,
    onOpenBattery: () -> Unit,
    onFinish: () -> Unit,
) {
    BackHandler(enabled = step > 0) { onStep(step - 1) }
    val connected = (connection as? ConnectionUi.Done)?.result is ConnectionResult.Connected
    // ① 방금 연결에 성공하면 잠깐 결과를 보인 뒤 ②로 넘어간다(탭 하나 줄이기).
    LaunchedEffect(connected) {
        if (connected && step == 0) {
            delay(800)
            onStep(1)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.onboarding_step, step + 1, LAST_STEP + 1)) },
                navigationIcon = {
                    if (step > 0) {
                        IconButton(onClick = { onStep(step - 1) }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                        }
                    }
                },
                actions = { TextButton(onClick = onFinish, modifier = Modifier.testTag("onboardingLater")) { Text(stringResource(R.string.onboarding_later)) } },
            )
        },
        bottomBar = {
            Surface(Modifier.fillMaxWidth()) {
                val (label, enabled) = when (step) {
                    0 -> R.string.onboarding_next to (connected || tokenSaved == true)
                    1 -> R.string.onboarding_next to added.any
                    else -> R.string.onboarding_finish to true
                }
                BottomCta(
                    text = stringResource(label),
                    onClick = { if (step < LAST_STEP) onStep(step + 1) else onFinish() },
                    enabled = enabled,
                    modifier = Modifier.navigationBarsPadding().imePadding().padding(16.dp).testTag("onboardingCta"),
                )
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                0 -> ConnectStep(tokenSaved, connection, onConnect, onOpenIntegrations, readClipboard)
                1 -> DatabaseStep(shared, added, onLoadShared, onPickDatabase, onAddByLink)
                else -> WidgetStep(canPin, onPin, showBattery, onOpenBattery)
            }
        }
    }
}

@Composable
private fun StepTitle(title: Int, body: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** ① 노션 연결: 통합 페이지 열기 → 복사한 키 붙여 넣기(또는 직접 입력) → 바로 연결 확인. */
@Composable
private fun ConnectStep(
    tokenSaved: Boolean?,
    connection: ConnectionUi,
    onConnect: (String) -> Boolean,
    onOpenIntegrations: () -> Unit,
    readClipboard: () -> String?,
) {
    StepTitle(R.string.onboarding_connect_title, R.string.onboarding_connect_body)
    OutlinedButton(onClick = onOpenIntegrations, modifier = Modifier.fillMaxWidth()) {
        Icon(NotionIcons.Link, contentDescription = null)
        Text(stringResource(R.string.onboarding_open_integrations), Modifier.padding(start = 8.dp))
    }
    val testing = connection is ConnectionUi.Testing
    var notKey by remember { mutableStateOf(false) }
    FilledTonalButton(
        onClick = { notKey = !onConnect(readClipboard().orEmpty()) },
        enabled = !testing,
        modifier = Modifier.fillMaxWidth().testTag("pasteKey"),
    ) {
        Text(stringResource(R.string.onboarding_paste_key))
    }
    // 키는 저장 상태(Bundle)에 남기지 않도록 remember만 쓴다. 표시는 늘 가린다.
    var manual by remember { mutableStateOf("") }
    OutlinedTextField(
        value = manual,
        onValueChange = {
            manual = it
            notKey = false
        },
        modifier = Modifier.fillMaxWidth().testTag("manualKey"),
        label = { Text(stringResource(R.string.onboarding_manual_key)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = {
            TextButton(onClick = {
                notKey = !onConnect(manual)
                if (!notKey) manual = ""
            }, enabled = manual.isNotBlank() && !testing) { Text(stringResource(R.string.onboarding_connect)) }
        },
    )
    if (notKey) Text(stringResource(R.string.onboarding_not_a_key), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("notKey"))
    when (connection) {
        ConnectionUi.Idle -> if (tokenSaved == true) Text(stringResource(R.string.onboarding_already_connected), color = MaterialTheme.colorScheme.primary)
        ConnectionUi.Testing -> {
            Text(stringResource(R.string.settings_testing))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        is ConnectionUi.Done -> when (val result = connection.result) {
            is ConnectionResult.Connected -> Text(
                result.botName?.let { stringResource(R.string.settings_connected, it) } ?: stringResource(R.string.settings_connected_unnamed),
                color = MaterialTheme.colorScheme.primary,
            )
            is ConnectionResult.Failed -> Text(result.error.text(), color = MaterialTheme.colorScheme.error)
        }
    }
}

/** ② 데이터베이스 고르기: 공유된 목록(검색) → 등록 화면(종류 추정·확인). 노션 보기도 같은 화면에서 더한다. */
@Composable
private fun DatabaseStep(
    shared: SharedListUi,
    added: AddedSoFar,
    onLoadShared: () -> Unit,
    onPickDatabase: (SharedDatabase) -> Unit,
    onAddByLink: () -> Unit,
) {
    LaunchedEffect(Unit) { if (shared.databases == null && !shared.loading) onLoadShared() }
    StepTitle(R.string.onboarding_database_title, R.string.onboarding_database_body)
    if (added.any) {
        Text(
            stringResource(R.string.onboarding_added, (added.databases + added.views).joinToString(", ")),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("addedSoFar"),
        )
    }
    SharedDatabaseList(shared, onPick = onPickDatabase, onRetry = onLoadShared)
    TextButton(onClick = onAddByLink) { Text(stringResource(R.string.onboarding_add_by_link)) }
}

/** ③ 위젯 놓기: 미리보기 갤러리와 '홈 화면에 놓기'. 배터리 최적화 안내는 여기서 한 번만(AX-05). */
@Composable
private fun WidgetStep(canPin: Boolean, onPin: (WidgetGallery.Entry) -> Unit, showBattery: Boolean, onOpenBattery: () -> Unit) {
    StepTitle(R.string.onboarding_widget_title, R.string.onboarding_widget_body)
    WidgetGalleryRow(canPin = canPin, onPin = onPin)
    if (showBattery) {
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("onboardingBattery")) {
            Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.onboarding_battery), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenBattery) { Text(stringResource(R.string.onboarding_battery_open)) }
            }
        }
    }
}
