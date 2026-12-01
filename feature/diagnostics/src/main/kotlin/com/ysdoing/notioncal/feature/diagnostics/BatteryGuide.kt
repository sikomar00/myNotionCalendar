package com.ysdoing.notioncal.feature.diagnostics

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.Icons
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ysdoing.notioncal.core.data.IoDispatcher
import com.ysdoing.notioncal.core.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** S25-03: 배터리 최적화 예외가 아니면 월 화면 위에 띄우는 안내 카드. 닫으면 다시 띄우지 않는다. */
@HiltViewModel
class BatteryGuideViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val settings: SettingsRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    private val reader = SystemStatusReader(context)
    private val power = MutableStateFlow<PowerStatus?>(null)

    val visible: StateFlow<Boolean> = combine(settings.settings, power) { s, p ->
        !s.batteryGuideDismissed && p != null && !p.ignoringOptimizations
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** 설정 화면에서 돌아올 때마다 다시 확인한다. */
    fun refresh() {
        viewModelScope.launch { power.value = withContext(io) { runCatching { reader.power() }.getOrNull() } }
    }

    fun dismiss() {
        viewModelScope.launch { settings.dismissBatteryGuide() }
    }
}

@Composable
fun BatteryGuideCard(viewModel: BatteryGuideViewModel = hiltViewModel()) {
    val visible by viewModel.visible.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    if (visible) {
        BatteryGuideContent(
            onOpenSettings = { context.openBatteryOptimization() },
            onDismiss = viewModel::dismiss,
        )
    }
}

/**
 * AX-05: 한 줄 안내(예전 세 줄 카드는 월 화면 높이의 약 20%를 늘 차지했다). 글이 길어지면 줄바꿈되고 버튼은 오른쪽에 남는다.
 * 닫기(×)는 다시 띄우지 않는다.
 */
@Composable
fun BatteryGuideContent(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.battery_guide_title), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.battery_guide_open)) }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.battery_guide_dismiss))
            }
        }
    }
}

private fun Context.openBatteryOptimization() {
    runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
