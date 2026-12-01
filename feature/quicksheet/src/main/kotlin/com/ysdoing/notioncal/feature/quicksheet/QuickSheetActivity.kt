package com.ysdoing.notioncal.feature.quicksheet

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.AppIntents
import com.ysdoing.notioncal.core.data.SettingsRepository
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import com.ysdoing.notioncal.core.designsystem.rememberDiscardGuard
import com.ysdoing.notioncal.core.designsystem.NotionCalTheme
import com.ysdoing.notioncal.core.designsystem.SheetFrame

/**
 * 위젯 위에 뜨는 반투명 퀵 시트(WI-01·02·05). 앱 화면을 열지 않고 추가·체크·편집한다.
 * 바깥(어두운 부분)을 누르면 닫힌다. 키보드는 매니페스트(stateVisible)와 포커스 요청으로 바로 뜬다.
 */
@AndroidEntryPoint
class QuickSheetActivity : ComponentActivity() {
    @Inject
    lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        val openedAt = SystemClock.elapsedRealtime()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val start = startFrom(intent.getStringExtra(AppIntents.EXTRA_MODE), intent.getStringExtra(AppIntents.EXTRA_DATE), intent.getStringExtra(AppIntents.EXTRA_PAGE_ID))
        setContent {
            val dynamicColor by remember { settings.settings.map { it.dynamicColor } }.collectAsStateWithLifecycle(false)
            NotionCalTheme(dynamicColor) {
                // ED-04: 고치거나 적다 만 내용이 있으면 바깥 누르기·뒤로 가기로 닫기 전에 '변경을 버릴까요?'를 묻는다.
                val guard = rememberDiscardGuard(onClose = ::finish)
                val requestClose = { if (guard.mayClose()) finish() }
                SheetFrame(onClose = requestClose) {
                    QuickSheetContent(
                        start = start,
                        viewModel = hiltViewModel(),
                        onFinished = { finish() },
                        onDirtyChange = { guard.dirty = it },
                    )
                }
                // WI-01 지표(탭 → 시트 0.5초): 첫 프레임까지 걸린 시간을 남긴다.
                LaunchedEffect(Unit) { Log.d(TAG, "퀵 시트 표시: ${SystemClock.elapsedRealtime() - openedAt}ms") }
            }
        }
    }

    companion object {
        const val TAG = "NotionCalQuickSheet"

        fun startFrom(mode: String?, date: String?, pageId: String?): QuickSheetStart {
            val day = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now(APP_ZONE)
            return when {
                mode == AppIntents.MODE_EDIT && pageId != null -> QuickSheetStart.Edit(pageId)
                mode == AppIntents.MODE_ADD -> QuickSheetStart.Add(day)
                else -> QuickSheetStart.Day(day)
            }
        }
    }
}
