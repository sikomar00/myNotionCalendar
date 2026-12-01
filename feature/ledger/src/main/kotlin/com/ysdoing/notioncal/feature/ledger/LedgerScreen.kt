package com.ysdoing.notioncal.feature.ledger

import androidx.compose.material3.Button
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.ysdoing.notioncal.core.data.ledger.DuplicateGroup
import com.ysdoing.notioncal.core.data.ledger.LedgerBoard
import com.ysdoing.notioncal.core.data.ledger.LedgerTx
import com.ysdoing.notioncal.core.data.ledger.MoneyFormat
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * 💰 탭(LD-03~10): 이번 달 요약·주 예산 줄·월 그리드, 중복·확인 필요·정리 대상 카드.
 * 날짜를 누르면 그리드 아래에 그 날 거래 목록을 보이고, '거래 추가'·'이 날 추가'는 LD-07 입력 시트를 연다.
 */
@Composable
fun LedgerRoute(
    onOpenSettings: () -> Unit,
    /** 가계부를 아직 등록하지 않았을 때 '설정에서 등록' 버튼이 여는 설정(데이터베이스 카테고리). 기본은 [onOpenSettings]와 같다. */
    onOpenDatabaseSettings: () -> Unit = onOpenSettings,
    /** 가계부 위젯에서 누른 날. 그 달로 옮겨 그 날을 고른 뒤 [onOpenDateHandled]를 부른다. */
    openDate: LocalDate? = null,
    onOpenDateHandled: () -> Unit = {},
    /** AX-01 기록 탭: 제목 자리에 습관·가계부 전환 버튼 묶음을 넣는다. 없으면 '가계부' 제목. */
    titleSlot: (@Composable () -> Unit)? = null,
    /** AX-04 위쪽 상태 줄(앱이 넣는다). */
    statusLine: @Composable () -> Unit = {},
    viewModel: LedgerViewModel = hiltViewModel(),
) {
    val board by viewModel.board.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val openInput: (LocalDate) -> Unit = { date -> context.startActivity(ledgerInputIntent(context, date)) }
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    LedgerScreen(
        board = board,
        openDate = openDate,
        actions = LedgerActions(
            onOpenSettings = onOpenSettings,
            onOpenDatabaseSettings = onOpenDatabaseSettings,
            onShiftMonth = viewModel::shiftMonth,
            onResolve = viewModel::resolveDuplicates,
            onKeepBoth = viewModel::keepBoth,
            onDelete = viewModel::trash,
            onConvert = viewModel::convertPlanned,
            onAdd = openInput,
            onOpenDateHandled = onOpenDateHandled,
        ),
        titleSlot = titleSlot,
        statusLine = statusLine,
    )
}

/** 화면 동작 묶음(테스트에서 바꿔 끼운다). */
data class LedgerActions(
    val onOpenSettings: () -> Unit = {},
    val onOpenDatabaseSettings: () -> Unit = onOpenSettings,
    val onShiftMonth: (Long) -> Unit = {},
    val onResolve: (DuplicateGroup) -> Unit = {},
    val onKeepBoth: (DuplicateGroup) -> Unit = {},
    val onDelete: (String) -> Unit = {},
    val onConvert: (String) -> Unit = {},
    val onAdd: ((LocalDate) -> Unit)? = null,
    val onOpenDateHandled: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(
    board: LedgerBoard?,
    actions: LedgerActions,
    openDate: LocalDate? = null,
    titleSlot: (@Composable () -> Unit)? = null,
    statusLine: @Composable () -> Unit = {},
) {
    // 등록 전이면 고를 날이 없으므로 위젯 날짜를 남겨 두지 않는다(나중에 등록했을 때 갑자기 옛 날로 뛰지 않게).
    LaunchedEffect(openDate, board?.registered) {
        if (openDate != null && board?.registered == false) actions.onOpenDateHandled()
    }
    Scaffold(
        topBar = {
            Column {
                // 거래 추가는 탭 공용 + 버튼 메뉴의 '지출/수입'과 날짜 목록의 '이 날 추가'(AX-07 추가 경로 하나).
                TopAppBar(
                    title = {
                        if (titleSlot != null) {
                            titleSlot()
                        } else {
                            Text(stringResource(R.string.ledger_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        }
                    },
                )
                statusLine()
            }
        },
    ) { padding ->
        when {
            board == null -> Unit
            !board.registered -> EmptyLedger(actions.onOpenDatabaseSettings, Modifier.padding(padding))
            else -> {
                // 고른 날(처음은 오늘). 달을 바꾸면 그 달 안에 오늘이 있을 때만 오늘을 고른다.
                var selected by rememberSaveable(board.month) { mutableStateOf(board.today.takeIf { YearMonth.from(it) == board.month }) }
                val listState = rememberLazyListState()
                val scope = rememberCoroutineScope()
                val s = board.summary
                val gridIndex = 3 + (if (s.noSpendDays != null) 1 else 0) + listOf(s.duplicates, s.needsReview, s.matchedManual).count { it.isNotEmpty() }
                // 위젯에서 연 날: 보는 달이 다르면 먼저 그 달로 옮기고(새 board가 오면 다시 돈다), 같으면 고르고 목록이 보이게 올린다.
                LaunchedEffect(openDate, board.month) {
                    val date = openDate ?: return@LaunchedEffect
                    val target = YearMonth.from(date)
                    if (board.month != target) {
                        actions.onShiftMonth(board.month.until(target, ChronoUnit.MONTHS))
                        return@LaunchedEffect
                    }
                    selected = date
                    // 처리했다고 알리면 openDate가 비면서 이 효과가 취소되므로, 올리기를 먼저 끝낸다.
                    listState.scrollToItem(gridIndex)
                    actions.onOpenDateHandled()
                }
                LazyColumn(
                    Modifier.padding(padding).fillMaxSize().testTag("ledgerList"),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 80.dp), // 탭 공용 + 버튼이 마지막 줄을 가리지 않게(AX-10)
                ) {
                    item { MonthNav(board.month, actions.onShiftMonth) }
                    item { Summary(board) }
                    item { WeekBudget(board) }
                    s.noSpendDays?.let { days -> item { NoSpend(board.month, days.size) } }
                    if (s.duplicates.isNotEmpty()) item { Duplicates(s.duplicates, actions) }
                    if (s.needsReview.isNotEmpty()) item { Review(s.needsReview, actions) }
                    if (s.matchedManual.isNotEmpty()) item { Matched(s.matchedManual.map { it.first }, actions) }
                    item {
                        MonthGrid(board, selected) { date ->
                            selected = date
                            // 그리드를 화면 위로 올려 아래의 날짜 목록이 보이게 한다.
                            scope.launch { listState.animateScrollToItem(gridIndex) }
                        }
                    }
                    selected?.let { date -> item { DayEntries(date, s.entries[date].orEmpty(), actions.onAdd) } }
                }
            }
        }
    }
}

@Composable
private fun EmptyLedger(onOpenSettings: () -> Unit, modifier: Modifier) {
    // 빈 화면 가운데에 모아 둔다(위에 붙으면 아래가 통째로 비어 보인다). 버튼은 데이터베이스 추가 화면으로 바로 간다.
    Column(
        modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.ledger_empty_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(stringResource(R.string.ledger_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Button(onClick = onOpenSettings) { Text(stringResource(R.string.ledger_open_settings)) }
    }
}

@Composable
private fun MonthNav(month: YearMonth, onShift: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onShift(-1) }) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(R.string.ledger_prev))
        }
        Text(
            stringResource(R.string.ledger_month, month.year, month.monthValue),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = { onShift(1) }) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(R.string.ledger_next))
        }
    }
}

/**
 * LD-03 위쪽: 이번 달 지출(크게)과 '10/8까지 반영', 지출 아래 수입 한 줄, 그 아래 두 칸(예정·월 예산). 칸은 라벨 위·값 아래로 나눠
 * 가운뎃점으로 잇지 않는다(DESIGN.md). 예산을 넘으면 라벨이 '월 예산 초과'로 바뀌고 경고색(색만으로 구분하지 않음).
 */
@Composable
private fun Summary(board: LedgerBoard) {
    val s = board.summary
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("ledgerSummary")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.ledger_month_spend, board.month.monthValue),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                s.asOf?.let { stringResource(R.string.ledger_as_of, it.monthValue, it.dayOfMonth) } ?: stringResource(R.string.ledger_as_of_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("ledgerAsOf"),
            )
        }
        Text(MoneyFormat.full(s.monthSpend), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        // 뱅크샐러드처럼 지출 아래에 수입을 한 줄 더 둔다(수입은 초록 '+').
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.ledger_month_income, board.month.monthValue),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(MoneyFormat.signed(s.monthIncome, full = true), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = incomeColor())
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Stat(stringResource(R.string.ledger_stat_planned), MoneyFormat.short(s.monthPlanned), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            val remaining = s.monthRemaining
            when {
                remaining == null -> Stat(stringResource(R.string.ledger_stat_budget), stringResource(R.string.ledger_stat_none), MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                remaining >= 0 -> Stat(stringResource(R.string.ledger_stat_left), MoneyFormat.short(remaining), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                else -> Stat(stringResource(R.string.ledger_stat_over), MoneyFormat.short(-remaining), MaterialTheme.colorScheme.error, Modifier.weight(1f))
            }
        }
    }
}

/** 요약 한 칸: 흑연 라벨 위, 값 아래. 낭독은 '예정 5만'처럼 한 번에. */
@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clearAndSetSemantics { contentDescription = "$label $value" }) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = color)
    }
}

/** LD-04 주 예산 줄: '이번 주 8.2만 남음 · 3일' + 막대. 넘으면 경고색과 '초과' 글자(색만으로 구분하지 않음). */
@Composable
private fun WeekBudget(board: LedgerBoard) {
    val s = board.summary
    val budget = s.weekBudget
    val remaining = s.weekRemaining
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("ledgerWeek")) {
        val over = remaining != null && remaining < 0
        Text(
            when {
                remaining == null -> stringResource(R.string.ledger_week_spend, MoneyFormat.short(s.weekSpend))
                over -> stringResource(R.string.ledger_week_over, MoneyFormat.short(-remaining), s.weekDaysLeft)
                else -> stringResource(R.string.ledger_week_left, MoneyFormat.short(remaining), s.weekDaysLeft)
            },
            style = MaterialTheme.typography.titleSmall,
            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        if (budget != null && budget > 0 && remaining != null) {
            Spacer(Modifier.height(6.dp))
            // 위젯 막대와 같은 모양: 둥근 트랙 위에 쓴 만큼 채운다(Material 진행 막대의 틈·끝 점 없이).
            val used = ((budget - remaining).toFloat() / budget).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.outlineVariant)) {
                Box(
                    Modifier.fillMaxWidth(used).fillMaxHeight().clip(RoundedCornerShape(3.dp))
                        .background(if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

/** LD-15 '10월 무지출 총 N일'. 이 달 거래를 알 수 없으면(noSpendDays가 null) 호출하지 않는다. */
@Composable
private fun NoSpend(month: YearMonth, count: Int) {
    val title = stringResource(R.string.ledger_no_spend, month.monthValue)
    val days = stringResource(R.string.ledger_no_spend_days, count)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("ledgerNoSpend")
            .clearAndSetSemantics { contentDescription = "$title $days" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant))
        Text(title, modifier = Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
        Text(days, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun IssueCard(title: String, note: String, tag: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag(tag)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun TxLine(tx: LedgerTx) {
    Text(
        stringResource(R.string.ledger_row, tx.date.monthValue, tx.date.dayOfMonth, tx.title.ifBlank { stringResource(R.string.ledger_untitled) }, MoneyFormat.full(abs(tx.amount))),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** LD-08 '중복 N건': 확인하면 먼저 만든 행만 남기거나, 실제 거래 두 건이면 둘 다 유지. 자동 삭제는 하지 않는다. */
@Composable
private fun Duplicates(groups: List<DuplicateGroup>, actions: LedgerActions) {
    IssueCard(stringResource(R.string.ledger_duplicates, groups.sumOf { it.extra.size }), stringResource(R.string.ledger_duplicates_note), "ledgerDuplicates") {
        groups.forEach { group ->
            Column(Modifier.padding(top = 8.dp)) {
                TxLine(group.keep)
                Row {
                    // 나중 행들이 노션 휴지통으로 가므로 삭제와 같게 확인을 받는다.
                    TrashButton(stringResource(R.string.ledger_keep_first), stringResource(R.string.ledger_keep_first_confirm_body, group.extra.size), danger = false) {
                        actions.onResolve(group)
                    }
                    TextButton(onClick = { actions.onKeepBoth(group) }) { Text(stringResource(R.string.ledger_keep_both)) }
                }
            }
        }
    }
}

/** LD-09 '확인 필요': 반영 기준일이 지난 예정. 한 번 탭으로 삭제 또는 실제로 전환. */
@Composable
private fun Review(rows: List<LedgerTx>, actions: LedgerActions) {
    IssueCard(stringResource(R.string.ledger_review, rows.size), stringResource(R.string.ledger_review_note), "ledgerReview") {
        rows.forEach { tx ->
            Column(Modifier.padding(top = 8.dp)) {
                TxLine(tx)
                Row {
                    DeleteButton(tx, actions.onDelete)
                    TextButton(onClick = { actions.onConvert(tx.pageId) }) { Text(stringResource(R.string.ledger_convert)) }
                }
            }
        }
    }
}

@Composable
private fun DeleteButton(tx: LedgerTx, onDelete: (String) -> Unit) =
    TrashButton(stringResource(R.string.ledger_delete), stringResource(R.string.ledger_delete_confirm_body)) { onDelete(tx.pageId) }

/**
 * 노션 휴지통으로 보내는 버튼. 한 번 눌러 바로 사라지지 않게 확인을 받는다. 확인 문구·색은 일정 편집과 같다(빨간 '삭제', A-13).
 * [danger]가 false면 버튼 글자는 기본색이다('먼저 만든 것만 남기기'처럼 정리가 주된 뜻일 때).
 */
@Composable
private fun TrashButton(label: String, body: String, danger: Boolean = true, onConfirm: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { asking = true }) {
        Text(label, color = if (danger) MaterialTheme.colorScheme.error else Color.Unspecified)
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.ledger_delete_confirm_title)) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    onConfirm()
                }) { Text(stringResource(R.string.ledger_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.ledger_cancel)) } },
        )
    }
}

/** LD-10 '정리 대상': 같은 거래가 들어와 합계에서 뺀 앱입력 행. 삭제로 정리한다. */
@Composable
private fun Matched(rows: List<LedgerTx>, actions: LedgerActions) {
    IssueCard(stringResource(R.string.ledger_matched, rows.size), stringResource(R.string.ledger_matched_note), "ledgerMatched") {
        rows.forEach { tx ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TxLine(tx) }
                DeleteButton(tx, actions.onDelete)
            }
        }
    }
}
