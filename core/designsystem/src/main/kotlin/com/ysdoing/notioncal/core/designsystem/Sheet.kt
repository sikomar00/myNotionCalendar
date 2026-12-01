package com.ysdoing.notioncal.core.designsystem

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 위젯 위에 뜨는 시트(투명 액티비티)의 공용 틀(UX-15, AX-12). 일정·보기 행·보기 새 항목·보기 고르기·가계부 시트가 같이 쓴다.
 * - 바깥(scrim)을 누르거나, 끌개를 아래로 밀거나, 뒤로 가면 [onClose]. 닫을지는 부르는 쪽이 정한다(ED-04 '변경을 버릴까요?').
 * - 뒤로 가기는 예측형이다: 뒤로 밀어 보는 동안 시트가 조금 작아지고, 손을 떼면 닫고 취소하면 되돌아온다.
 * - 아래 여백은 내비게이션 바와 키보드 중 큰 쪽 하나만 준다(둘을 겹쳐 더하지 않는다). 시트는 상태 바 아래까지만 커진다.
 * 앱 안의 시트(날짜 시트·필터)는 Material `ModalBottomSheet`가 같은 끌개·밀어 닫기·예측형 뒤로 가기를 준다. 내용 배치는 둘 다 [SheetScaffold].
 * [modifier]는 바깥 영역(scrim)에 붙는다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetFrame(onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val back = remember { Animatable(0f) }
    var sheetHeight by remember { mutableIntStateOf(0) }
    val closeLabel = stringResource(R.string.sheet_close)
    PredictiveBackHandler { progress ->
        try {
            progress.collect { back.snapTo(it.progress) }
            onClose()
        } catch (e: CancellationException) {
            throw e
        } finally {
            // 닫기를 취소했거나 '변경을 버릴까요?'가 막았으면 제자리로.
            scope.launch { back.animateTo(0f) }
        }
    }
    Box(
        modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 24.dp)
                .fillMaxWidth()
                .onSizeChanged { sheetHeight = it.height }
                .graphicsLayer {
                    val p = back.value
                    val scale = 1f - SHEET_BACK_SCALE * p
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    translationY = drag.value
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }, // 시트 안 터치는 닫지 않음
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            tonalElevation = 6.dp,
        ) {
            Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))) {
                // 끌개: 폭 전체가 끄는 자리(48dp 높이). 시트 높이의 1/4 넘게 밀거나 빠르게 밀면 닫는다.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .testTag("sheetHandle")
                        // 화면 읽기 프로그램: 끌개를 두 번 눌러 닫는다(밀어 닫기를 못 쓰는 사람).
                        .semantics(mergeDescendants = true) {
                            contentDescription = closeLabel
                            onClick(label = closeLabel) { onClose(); true }
                        }
                        .draggable(
                            state = rememberDraggableState { delta -> scope.launch { drag.snapTo((drag.value + delta).coerceAtLeast(0f)) } },
                            orientation = Orientation.Vertical,
                            onDragStopped = { velocity ->
                                if (drag.value > sheetHeight * DISMISS_FRACTION || velocity > DISMISS_VELOCITY) onClose()
                                drag.animateTo(0f)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) { BottomSheetDefaults.DragHandle() }
                content()
            }
        }
    }
}

private const val SHEET_BACK_SCALE = 0.1f
private const val DISMISS_FRACTION = 0.25f
private const val DISMISS_VELOCITY = 2000f

/** 시트 위쪽 더보기(⋮) 메뉴 한 줄. [destructive]면 error 색(UX-08). */
class SheetMenuItem(val label: String, val destructive: Boolean = false, val enabled: Boolean = true, val onClick: () -> Unit)

/**
 * 추가·편집 시트의 공용 배치(UX-15). 위에서부터 머리줄(뒤로·제목·더보기 메뉴), 스크롤하는 내용, 아래 고정 주 버튼([bottomCta]).
 * 주 버튼은 내용이 길어도 스크롤에 밀려 사라지지 않고, 키보드가 열리면 그 위에 붙는다(틀이 키보드 여백을 준다).
 * 위험·보조 동작(노션에서 열기·휴지통)은 [menu]로 위쪽 더보기 메뉴에 둔다.
 * [fillHeight]: 시트 높이가 정해져 있으면(앱의 날짜 시트) 내용이 짧아도 주 버튼을 맨 아래에 붙인다. 내용 높이에 맞는 시트(위젯 시트)는 false.
 */
@Composable
fun SheetScaffold(
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    menu: List<SheetMenuItem> = emptyList(),
    bottomCta: (@Composable () -> Unit)? = null,
    fillHeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null || navigationIcon != null || menu.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = if (navigationIcon != null) 8.dp else 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navigationIcon?.invoke()
                Box(Modifier.weight(1f)) { title?.invoke() }
                if (menu.isNotEmpty()) SheetMenu(menu)
            }
        }
        Column(
            Modifier
                .weight(1f, fill = fillHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = if (bottomCta == null) 16.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
        if (bottomCta != null) {
            Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp)) { bottomCta() }
        }
    }
}

@Composable
private fun SheetMenu(items: List<SheetMenuItem>) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("sheetMenu")) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.sheet_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(item.label, color = if (item.destructive && item.enabled) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified)
                    },
                    onClick = {
                        open = false
                        item.onClick()
                    },
                    enabled = item.enabled,
                )
            }
        }
    }
}

/** 시트·화면 아래에 고정하는 주 동작 버튼(UX-15, TDS BottomCTA). 폭 전체, 52dp 이상. */
@Composable
fun BottomCta(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(text, style = MaterialTheme.typography.titleSmall)
    }
}
