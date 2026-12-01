package com.ysdoing.notioncal.widget

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.testing.unit.hasRunCallbackClickAction
import androidx.glance.appwidget.testing.unit.hasStartActivityClickAction
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasClickAction
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasTestTag
import androidx.glance.testing.unit.hasText
import androidx.glance.testing.unit.hasTextEqualTo
import androidx.test.core.app.ApplicationProvider
import com.ysdoing.notioncal.core.data.AppIntents
import com.ysdoing.notioncal.core.data.WidgetConfig
import com.ysdoing.notioncal.core.data.WidgetTab
import com.ysdoing.notioncal.core.data.WidgetTheme
import com.ysdoing.notioncal.core.data.ledger.BudgetRow
import com.ysdoing.notioncal.core.data.ledger.Flow
import com.ysdoing.notioncal.core.data.ledger.LedgerBoard
import com.ysdoing.notioncal.core.data.ledger.LedgerMath
import com.ysdoing.notioncal.core.data.ledger.LedgerRules
import com.ysdoing.notioncal.core.data.ledger.LedgerTx
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * LD-03 가계부 달력 위젯: 4×4 6주 그리드 / 4×2 이번 주 한 줄, 위쪽 요약과 주 예산 줄(LD-04), 금액 숨김(LD-06),
 * WG-11 통합 위젯 💰 탭. RemoteViews 변환으로 Glance 자식 10개 제한을 확인한다.
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w420dp-h900dp-xxhdpi")
class LedgerWidgetTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    companion object {
        val today: LocalDate = LocalDate.of(2026, 10, 21)
        val LARGE = DpSize(358.dp, 380.dp)
        val MEDIUM = DpSize(358.dp, 168.dp)

        private fun tx(id: String, day: Int, amount: Long, flow: Flow = Flow.OUT, planned: Boolean = false) =
            LedgerTx(id, LocalDate.of(2026, 10, day), "12:00", amount, flow, "식비", id, "카드", planned, manual = false, createdAt = 0)

        fun board(): LedgerBoard {
            val rows = listOf(
                tx("a", 19, -12_300), tx("b", 20, -9_800), tx("pay", 17, 2_500_000, Flow.IN), tx("plan", 24, -50_000, planned = true),
            )
            val budgets = listOf(BudgetRow("주", "2026-W43", "전체", 100_000), BudgetRow("월", "2026-10", "전체", 1_000_000))
            val s = LedgerMath.summarize(rows, mapOf("식비" to "생활비"), emptySet(), today, DayOfWeek.SUNDAY, YearMonth.of(2026, 10), budgets, LedgerRules())
            return LedgerBoard(YearMonth.of(2026, 10), today, DayOfWeek.SUNDAY, s, registered = true)
        }

        fun state(config: WidgetConfig = WidgetConfig(1)) = LedgerWidgetState(board(), config)
    }

    @Test
    fun largeShowsSummaryWeekLineAndSixWeeks() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        provideComposable { LedgerWidgetContent(state(), systemFontScale = 1f) }
        onNode(hasTextEqualTo("10월 지출 2.2만")).assertExists()
        onNode(hasTextEqualTo("10/20까지 반영")).assertExists()
        // 위쪽 줄은 가운뎃점 대신 띄워 놓은 세 덩이(DESIGN.md).
        onNode(hasTextEqualTo("예정 5만")).assertExists()
        onNode(hasTextEqualTo("수입 +250만")).assertExists()
        onNode(hasTextEqualTo("예산 92.8만 남음")).assertExists()
        onNode(hasTextEqualTo("이번 주 2.8만 남음 · 4일")).assertExists()
        onAllNodes(hasTestTag("ledgerDay")).assertCountEquals(42)
        onNode(hasContentDescriptionEqualTo("10월 19일, 지출 12,300원")).assertExists()
        onNode(hasContentDescriptionEqualTo("10월 24일, 예정 50,000원")).assertExists()
        onNode(hasTestTag("ledgerTitle")).assert(hasClickAction())
        // 지출은 '-'(파랑), 예정도 '-', 수입은 '+'.
        onNode(hasTextEqualTo("-1.2만")).assertExists()
        onNode(hasTextEqualTo("-5만")).assertExists()
        onNode(hasTextEqualTo("+250만")).assertExists()
        // 4×4(높이 380dp)는 칸에 남는 높이가 모자라 주 합계 줄을 쓰지 않는다(기존 배치를 줄이지 않는다).
        onAllNodes(hasTestTag("ledgerWeekTotal")).assertCountEquals(0)
    }

    /** LD-15 뱅크샐러드식 주 합계 줄: 칸에 남는 높이가 있으면(높이 440dp) 주마다 한 줄을 그린다. 이 달 날짜분만 센다. */
    @Test
    fun tallShowsWeekTotals() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        val tall = DpSize(358.dp, 440.dp)
        setContext(context)
        setAppWidgetSize(tall)
        assertTrue(LedgerMetrics.of(tall, WidgetConfig(1), 1f).weekTotalHeight > 0.dp)
        provideComposable { LedgerWidgetContent(state(), systemFontScale = 1f) }
        onAllNodes(hasTestTag("ledgerWeekTotal")).assertCountEquals(2) // 거래가 있는 두 주만(없는 주는 낭독하지 않는다)
        onNode(hasContentDescriptionEqualTo("주 합계 지출 22,100원, 수입 0원")).assertExists() // 10/18~24
        onNode(hasContentDescriptionEqualTo("주 합계 지출 0원, 수입 2,500,000원")).assertExists() // 10/11~17
        onNode(hasTextEqualTo("-2.2만")).assertExists()
        onAllNodes(hasTextEqualTo("+250만")).assertCountEquals(2) // 17일 칸과 그 주(11~17일) 합계 줄
    }

    /** 금액을 숨기면 주 합계도 ●●●이고 낭독에 금액이 없다(LD-06). */
    @Test
    fun hiddenAmountsHideWeekTotals() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        val tall = DpSize(358.dp, 440.dp)
        setContext(context)
        setAppWidgetSize(tall)
        provideComposable { LedgerWidgetContent(state(WidgetConfig(1, hideAmounts = true)), systemFontScale = 1f) }
        onAllNodes(hasContentDescriptionEqualTo("주 합계")).assertCountEquals(2)
        onAllNodes(hasText("만")).assertCountEquals(0)
    }

    /** 칸에 남는 높이가 없으면 주 합계 줄·두 번째 금액 줄을 쓰지 않고, 쓰더라도 날짜 칸이 글자보다 낮아지지 않는다. */
    @Test
    fun extrasNeverShrinkTheDayCellBelowItsText() {
        val sizes = listOf(LARGE, MEDIUM, DpSize(358.dp, 250.dp), DpSize(358.dp, 520.dp), DpSize(358.dp, 130.dp))
        for (size in sizes) {
            for ((config, system) in listOf(WidgetConfig(1) to 1f, WidgetConfig(1, fontScale = 150) to 2f)) {
                val m = LedgerMetrics.of(size, config, system)
                val amountLines = if (m.twoAmounts) 2 else 1
                val needed = (m.dateFontSp + m.amountFontSp * amountLines) * system * WidgetMetrics.TEXT_BOX
                assertTrue("$size $m", m.dayHeight.value >= needed - 0.5f)
                // 주 합계는 6주 그리드에서만 쓴다(작은 위젯은 앞 주 거래를 읽어 오지 않는다).
                assertTrue("$size $m", m.weekTotalHeight.value == 0f || m.rows == 6)
            }
        }
    }

    /** 6주가 안 들어가면 들어가는 만큼 주를 보이되 이번 주를 맨 아래에 둔다(최근 쓴 돈부터). */
    @Test
    fun mediumShowsRecentWeeksEndingThisWeek() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(MEDIUM)
        val rows = LedgerMetrics.of(MEDIUM, WidgetConfig(1), 1f).rows
        assertTrue(rows in 1..5)
        provideComposable { LedgerWidgetContent(state(), systemFontScale = 1f) }
        onAllNodes(hasTestTag("ledgerDay")).assertCountEquals(rows * 7)
        onNode(hasContentDescriptionEqualTo("10월 24일, 예정 50,000원")).assertExists() // 이번 주 토요일이 마지막 칸
        onNode(hasTextEqualTo("이번 주 2.8만 남음 · 4일")).assertExists()
    }

    /** EX-02 공휴일은 다른 달력 위젯과 같게 날짜 칸이 공휴일 이름을 함께 읽는다(색은 일요일과 같은 빨강). */
    @Test
    fun aHolidayIsNamedOnItsDay() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        provideComposable { LedgerWidgetContent(state().copy(holidays = mapOf(LocalDate.of(2026, 10, 9) to "한글날")), systemFontScale = 1f) }
        onNode(hasContentDescriptionEqualTo("10월 9일, 한글날")).assertExists()
    }

    /** 거래내역 DB를 등록하지 않았으면 '0원'·빈 달력·+ 대신 안내와 💰 탭 버튼(습관 위젯과 같은 모양). */
    @Test
    fun unregisteredLedgerShowsGuidanceInsteadOfAnEmptyCalendar() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        provideComposable { LedgerWidgetContent(LedgerWidgetState(board().copy(registered = false), WidgetConfig(1)), systemFontScale = 1f) }
        onNode(hasTextEqualTo("가계부를 가져오면 지출이 보여요")).assertExists()
        onNode(hasTestTag("ledgerEmpty")).assert(hasStartActivityClickAction(ledgerTabIntent(context)))
        onAllNodes(hasTestTag("ledgerDay")).assertCountEquals(0)
        onAllNodes(hasTestTag("ledgerAdd")).assertCountEquals(0)
    }

    /** LD-07: 머리줄 '+'와 빈 날은 그 날짜로 입력 시트, 그날 항목이 있는 날은 💰 탭의 그 날짜를 연다(위젯은 네트워크 없이 인텐트만). */
    @Test
    fun addButtonAndEmptyDaysOpenInputAndDaysWithMoneyOpenTheLedgerTab() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        provideComposable { LedgerWidgetContent(state(), systemFontScale = 1f) }
        onNode(hasTestTag("ledgerAdd")).assert(hasStartActivityClickAction(ledgerInputIntent(context, today)))
        onNode(hasContentDescriptionEqualTo("10월 24일, 예정 50,000원"))
            .assert(hasStartActivityClickAction(ledgerDayIntent(context, LocalDate.of(2026, 10, 24))))
        onNode(hasContentDescriptionEqualTo("10월 17일, 수입 2,500,000원"))
            .assert(hasStartActivityClickAction(ledgerDayIntent(context, LocalDate.of(2026, 10, 17)))) // 수입만 있는 날도
        onNode(hasContentDescriptionEqualTo("10월 22일"))
            .assert(hasStartActivityClickAction(ledgerInputIntent(context, LocalDate.of(2026, 10, 22))))
        assertEquals(AppIntents.ACTION_LEDGER_INPUT, ledgerInputIntent(context, today).action)
        assertEquals(today.toString(), ledgerInputIntent(context, today).getStringExtra(AppIntents.EXTRA_DATE))
        val day = ledgerDayIntent(context, LocalDate.of(2026, 10, 24))
        assertEquals(listOf(AppIntents.TAB_LEDGER, "2026-10-24"), listOf(day.getStringExtra(AppIntents.EXTRA_TAB), day.getStringExtra(AppIntents.EXTRA_LEDGER_DATE)))
        assertEquals(null, day.getStringExtra(AppIntents.EXTRA_DATE)) // 달력 탭으로 바뀌지 않는다
    }

    @Test
    fun weekRowsFillAvailableHeight() {
        val tall = LedgerMetrics.of(DpSize(358.dp, 240.dp), WidgetConfig(1), 1f)
        val short = LedgerMetrics.of(DpSize(358.dp, 130.dp), WidgetConfig(1), 1f)
        assertTrue("$tall", tall.rows > short.rows)
        assertEquals(1, short.rows)
    }

    /** LD-06: 금액 숨김이면 숫자 대신 ●●●, 주 예산 막대는 남는다. 낭독에도 금액을 읽지 않는다. */
    @Test
    fun hiddenAmountsShowDotsButKeepBar() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        provideComposable { LedgerWidgetContent(state(WidgetConfig(1, hideAmounts = true)), systemFontScale = 1f) }
        onNode(hasTextEqualTo("10월 지출 ●●●")).assertExists()
        onNode(hasTextEqualTo("이번 주 ●●● 남음 · 4일")).assertExists()
        onAllNodes(hasText("만")).assertCountEquals(0)
        onAllNodes(hasText("2,")).assertCountEquals(0)
        onNode(hasTestTag("ledgerBar")).assertExists()
        onNode(hasContentDescriptionEqualTo("10월 19일")).assertExists()
    }

    @Test
    fun tabbedWidgetHasLedgerTab() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        val config = WidgetConfig(1, selectedTab = WidgetTab.LEDGER)
        provideComposable {
            TabbedWidgetContent(config, systemFontScale = 1f) { LedgerWidgetContent(LedgerWidgetState(board(), config), systemFontScale = 1f, framed = false) }
        }
        onNode(hasTestTag("tab_LEDGER")).assertExists()
        onAllNodes(hasTestTag("ledgerDay")).assertCountEquals(42) // 탭 줄을 빼고도 큰 그리드
    }

    @Test
    fun metricsKeepTextInsideRowsAtMaxFont() {
        for (size in listOf(LARGE, MEDIUM)) {
            val m = LedgerMetrics.of(size, WidgetConfig(1, fontScale = 150), systemFontScale = 2f)
            assertTrue(m.toString(), m.dayHeight.value >= (m.dateFontSp + m.amountFontSp) * 2f * WidgetMetrics.TEXT_BOX - 0.5f)
        }
        assertEquals(LedgerWidgetMode.LARGE, ledgerWidgetMode(LARGE))
        assertEquals(LedgerWidgetMode.COMPACT, ledgerWidgetMode(MEDIUM))
    }

    @Test
    fun syncFailureIsWrittenInTheHeaderNotColorOnly() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        provideComposable { LedgerWidgetContent(LedgerWidgetState(board(), WidgetConfig(1), WidgetSync(lastSuccessAt = 1L, failed = true)), systemFontScale = 1f) }
        onNode(hasTestTag("syncError")).assert(hasContentDescriptionEqualTo(context.getString(R.string.widget_sync_error)))
        onNode(hasTextEqualTo(context.getString(R.string.widget_sync_error_short))).assertExists()
        onNode(hasTestTag("ledgerAdd")).assert(hasStartActivityClickAction(ledgerInputIntent(context, today))) // 오류여도 입력 버튼은 그대로
    }

    @Test
    fun noSyncErrorMarkWhenSyncSucceeded() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        provideComposable { LedgerWidgetContent(state(), systemFontScale = 1f) }
        onAllNodes(hasTestTag("syncError")).assertCountEquals(0)
    }

    /** NS-06: 다른 위젯과 같은 자리(+ 앞)에 새로고침. */
    @Test
    fun refreshSitsBeforeAdd() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        setAppWidgetSize(LARGE)
        provideComposable { LedgerWidgetContent(state(), systemFontScale = 1f) }
        onNode(hasTestTag("refresh")).assert(hasRunCallbackClickAction<RefreshAction>(actionParametersOf()))
        onNode(hasTestTag("ledgerAdd")).assertExists()
    }

    private suspend fun render(size: DpSize, content: @Composable () -> Unit) {
        val remoteViews = GlanceRemoteViews().compose(context, size) { content() }.remoteViews
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        val frame = FrameLayout(activity)
        frame.addView(remoteViews.apply(activity, frame))
        frame.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST))
    }

    @Test
    fun translatesToRemoteViews() = runTest(timeout = 3.minutes) {
        val configs = listOf(WidgetConfig(1), WidgetConfig(1, fontScale = 150, theme = WidgetTheme.DARK, opacity = 60, hideAmounts = true))
        for (config in configs) {
            for (size in listOf(LARGE, MEDIUM)) {
                render(size) { LedgerWidgetContent(LedgerWidgetState(board(), config), systemFontScale = 1.3f) }
                val tabbed = config.copy(selectedTab = WidgetTab.LEDGER)
                render(size) {
                    TabbedWidgetContent(tabbed, systemFontScale = 1.3f) { LedgerWidgetContent(LedgerWidgetState(board(), tabbed), systemFontScale = 1.3f, framed = false) }
                }
            }
        }
    }
}
