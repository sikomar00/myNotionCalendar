package com.ysdoing.notioncal.feature.month

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.ysdoing.notioncal.core.designsystem.rememberDiscardGuard
import com.ysdoing.notioncal.core.designsystem.rememberGuardedSheetState
import com.ysdoing.notioncal.feature.quicksheet.QuickSheetContent
import com.ysdoing.notioncal.feature.quicksheet.QuickSheetStart

/**
 * MV-04 날짜 시트: 그날 목록에서 체크·편집·추가. 위젯 퀵 시트와 같은 [QuickSheetContent]를 쓴다.
 * 앱 안에서는 날짜를 훑어보는 경우가 많아 키보드를 자동으로 띄우지 않는다. 다만 새 일정(+ 버튼)은 바로 입력하므로 띄운다.
 * ED-04: 고치거나 적다 만 내용이 있으면 아래로 밀기·바깥 누르기·뒤로 가기 어느 쪽으로 닫아도 '변경을 버릴까요?'를 먼저 묻는다(보기 행 시트와 같다).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DaySheet(start: QuickSheetStart, onDismiss: () -> Unit, onTrashedUndo: ((undo: () -> Unit) -> Unit)? = null) {
    // 실기기에서 마지막 일정이 화면 아래(내비게이션 바 밑)에 걸렸다.
    // 1) 시트를 연 직후에는 그날 일정이 아직 로드되지 않아, 시트가 짧은 높이로 자리를 잡고 내용이 길어져도 올라오지
    //    않았다. → 높이를 화면의 85%로 고정해 처음부터 그 높이로 열고, 넘치는 일정은 시트 안에서 스크롤한다.
    // 2) 시트 창은 내비게이션 바 높이를 첫 프레임에 0으로 받는다. → 메인 창에서 읽은 값을 스크롤 내용 맨 아래 여백으로 준다.
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val guard = rememberDiscardGuard(onClose = onDismiss)
    ModalBottomSheet(
        onDismissRequest = { if (guard.mayClose()) onDismiss() },
        sheetState = rememberGuardedSheetState(guard),
        contentWindowInsets = { WindowInsets(0) },
    ) {
        QuickSheetContent(
            start = start,
            viewModel = hiltViewModel(key = "day-sheet"),
            onFinished = onDismiss,
            autoFocus = start is QuickSheetStart.Add,
            // 키보드 여백(imePadding)에 내비게이션 바 높이가 들어 있어, 키보드가 열리면 따로 더하지 않는다.
            bottomInset = if (WindowInsets.isImeVisible) 0.dp else navBottom,
            // UX-15: 키보드가 열리면 내용이 줄어 아래 고정 버튼이 키보드 위에 붙는다.
            modifier = Modifier.fillMaxHeight(SHEET_HEIGHT).imePadding(),
            fillHeight = true,
            onDirtyChange = { guard.dirty = it },
            onTrashedUndo = onTrashedUndo,
        )
    }
}

private const val SHEET_HEIGHT = 0.85f
