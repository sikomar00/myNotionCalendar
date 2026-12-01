package com.ysdoing.notioncal.core.designsystem

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.withTimeoutOrNull

/** 되돌리기를 보여 주는 시간(UX-16). 쓰기 쪽이 실제로 보내기까지 기다리는 시간보다 짧아야 한다(EventWriter.TRASH_UNDO_WINDOW_MS). */
const val UNDO_SHOWN_MS = 4_000L

/** 화면의 되돌리기 하나(UX-16). 새로 [show]하면 앞의 것은 사라진다(되돌릴 수 있는 것은 마지막 하나). */
@Stable
class UndoState internal constructor() {
    internal var pending by mutableStateOf<Pending?>(null)

    fun show(message: String, onUndo: () -> Unit) {
        pending = Pending(message, onUndo)
    }

    internal class Pending(val message: String, val onUndo: () -> Unit)
}

@Composable
fun rememberUndoState(): UndoState = remember { UndoState() }

/**
 * [UndoState]를 '…했어요 · 되돌리기' 스낵바로 [UNDO_SHOWN_MS] 동안 띄운다. Scaffold의 snackbarHost 자리에 둔다.
 * 스낵바의 기본 시간(짧게 4초·길게 10초)은 접근성 설정에 따라 늘어나 쓰기가 먼저 나갈 수 있어 시간을 직접 잰다.
 */
@Composable
fun UndoSnackbarHost(state: UndoState, modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    val label = stringResource(R.string.undo)
    val pending = state.pending
    LaunchedEffect(pending) {
        pending ?: return@LaunchedEffect
        val result = withTimeoutOrNull(UNDO_SHOWN_MS) {
            host.showSnackbar(pending.message, actionLabel = label, duration = SnackbarDuration.Indefinite)
        }
        if (result == SnackbarResult.ActionPerformed) pending.onUndo()
        if (state.pending === pending) state.pending = null
    }
    SnackbarHost(host, modifier)
}
