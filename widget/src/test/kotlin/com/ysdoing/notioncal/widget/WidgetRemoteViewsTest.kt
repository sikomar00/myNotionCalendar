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
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.ysdoing.notioncal.core.data.AppSettings
import com.ysdoing.notioncal.core.data.WidgetConfig
import com.ysdoing.notioncal.core.data.WidgetTheme
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import kotlin.time.Duration.Companion.minutes

/**
 * 실제 RemoteViews 변환. Glance Row·Column 자식이 10개를 넘으면 여기서 예외가 난다(PRD §13).
 * 변환 결과를 View에 적용해 크기 단계별 스크린샷도 남긴다(WS-03).
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w420dp-h900dp-xxhdpi")
class WidgetRemoteViewsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private suspend fun renderView(size: DpSize, state: WidgetUiState): View = renderView(size) { WidgetContent(state) }

    private suspend fun renderView(size: DpSize, content: @Composable () -> Unit): View {
        val remoteViews = GlanceRemoteViews().compose(context, size) { content() }.remoteViews
        // 스크린샷 도구가 Activity에 붙은 View를 요구한다. 제목 표시줄 없는 Activity에 위젯 크기 그대로 붙인다.
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        activity.setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        val density = activity.resources.displayMetrics.density
        val w = (size.width.value * density).toInt()
        val h = (size.height.value * density).toInt()
        val widget = FrameLayout(activity)
        widget.addView(remoteViews.apply(activity, widget))
        val root = FrameLayout(activity)
        root.addView(widget, FrameLayout.LayoutParams(w, h))
        activity.setContentView(root)
        widget.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        widget.layout(0, 0, w, h)
        return widget
    }

    private val small = DpSize(110.dp, 110.dp)
    private val medium = DpSize(280.dp, 299.dp)
    private val large = DpSize(380.dp, 420.dp)
    private val huge = DpSize(411.dp, 800.dp)

    @Test
    // 30번 렌더한다. 전체 병렬 빌드 중에는 1분(기본)을 넘길 때가 있어 넉넉히 둔다.
    fun denseDataTranslatesInEverySizeAndSetting() = runTest(timeout = 3.minutes) {
        val configs = listOf(
            WidgetConfig(1),
            WidgetConfig(1, fontScale = 70),
            WidgetConfig(1, fontScale = 150, maxPerCell = 6),
            WidgetConfig(1, theme = WidgetTheme.DARK, opacity = 0),
            WidgetConfig(1, theme = WidgetTheme.MATERIAL_YOU, opacity = 60),
        )
        for (size in listOf(small, medium, large, huge, DpSize(180.dp, 400.dp), DpSize(400.dp, 180.dp))) {
            for (config in configs) {
                renderView(size, WidgetSamples.state(WidgetSamples.dense, config))
            }
        }
    }

    @Test
    fun denseMonthStaysFarBelowTheBinderLimit() = runTest(timeout = 3.minutes) {
        // 주 타일(2026-11-03)·머리 버튼 모양이 바뀌었다. 주 타일은 View를 늘리지 않아야 한다(칸마다 깔면 Glance View 개수 한도 초과). RemoteViews는 Binder(약 1MB, 프로세스 공용)로 넘어가므로 가장 큰 경우도 여유를 둔다.
        for (size in listOf(large, huge)) {
            val remoteViews = GlanceRemoteViews().compose(context, size) { WidgetContent(WidgetSamples.state(WidgetSamples.dense, WidgetConfig(1, maxPerCell = 6))) }.remoteViews
            val parcel = android.os.Parcel.obtain()
            remoteViews.writeToParcel(parcel, 0)
            val bytes = parcel.dataSize()
            parcel.recycle()
            println("MONTH_PARCEL ${size.width}x${size.height} = $bytes bytes")
            org.junit.Assert.assertTrue("$size RemoteViews $bytes bytes", bytes < 400_000)
        }
    }

    // 6주 42칸 모두에 서로 다른 일정 6개: 크고 칸당 줄이 많은 설정에서도 줄을 줄여 Glance 뷰 한도(500)에 들어와야 한다(넘으면 위젯이 오류 화면).
    private val saturated = (0 until 42).flatMap { d ->
        (0 until 6).map { n -> WidgetSamples.event("s$d-$n", java.time.LocalDate.of(2026, 9, 27).plusDays(d.toLong()).toString(), title = "일정 $d-$n") }
    }

    @Test
    fun aSaturatedMonthStillFitsGlancesViewLimitInEverySetting() = runTest(timeout = 3.minutes) {
        val failures = mutableListOf<String>()
        for (size in listOf(large, huge, DpSize(358.dp, 640.dp))) {
            for (font in listOf(70, 100, 150)) {
                val ids = glanceIdsUsed(renderView(size, WidgetSamples.state(saturated, WidgetConfig(1, fontScale = font, maxPerCell = 6))))
                if (ids > GLANCE_VIEW_ID_BUDGET) failures += "${size.width}x${size.height} font=$font uses $ids view ids"
            }
        }
        org.junit.Assert.assertTrue(failures.joinToString(System.lineSeparator()), failures.isEmpty())
    }

    /**
     * WS-02 실기기 사례(S25 통합 위젯 4×7 = 557×918dp, 글자 140%·촘촘, 기기 글꼴 0.8): 칸 높이로는 6줄이 들어가는데
     * 뷰 한도 때문에 3줄(2개 + "+N")만 그렸다. 일정 하나·날짜 칸 하나에 드는 view id를 줄여 6줄을 그대로 쓴다.
     * 하루 최대 8개, 한 달 72개(그 달 실제 분포를 날짜만 본뜬 것).
     */
    @Test
    fun busyTabbedMonthUsesEveryLaneThatFits() = runTest(timeout = 2.minutes) {
        val counts = mapOf(
            1 to 1, 2 to 3, 3 to 1, 8 to 1, 9 to 3, 10 to 1, 11 to 1, 12 to 2, 13 to 6, 15 to 3, 16 to 1, 17 to 1, 19 to 1, 20 to 7,
            21 to 3, 24 to 1, 26 to 1, 27 to 1, 29 to 3, 31 to 8, 32 to 4, 35 to 7,
        )
        val first = java.time.LocalDate.of(2026, 11, 1)
        val events = counts.flatMap { (day, n) ->
            (1..n).map { WidgetSamples.event("$day-$it", first.plusDays(day - 1L).toString(), title = "일정 제목 $it") }
        }
        val config = WidgetConfig(1, fontScale = 140, lineSpacing = com.ysdoing.notioncal.core.data.LineSpacing.COMPACT)
        val size = DpSize(557.dp, 918.dp)
        val state = WidgetUiState(java.time.YearMonth.of(2026, 11), java.time.LocalDate.of(2026, 12, 1), DayOfWeek.SUNDAY, events, config)
        val raw = WidgetMetrics.of(TabbedWidget.contentSize(size, config, 0.8f), config, 0.8f)
        val weeks = (0 until 6).map { com.ysdoing.notioncal.core.data.calendar.gridStart(state.month, state.weekStart).plusWeeks(it.toLong()) }
        val fitted = fitLanes(weeks, events, raw, MONTH_CHROME_VIEWS)
        org.junit.Assert.assertEquals("칸 높이로 들어가는 줄을 뷰 한도 때문에 깎지 않는다", raw.lanes, fitted.lanes)
        org.junit.Assert.assertEquals(6, fitted.lanes)
        val ids = glanceIdsUsed(renderView(size) { TabbedWidgetContent(config, 0.8f) { WidgetContent(state, systemFontScale = 0.8f, framed = false) } })
        val estimate = viewEstimate(weeks, events, fitted, MONTH_CHROME_VIEWS)
        println("BUSY_TABBED ids=$ids estimate=$estimate lanes=${fitted.lanes}")
        org.junit.Assert.assertTrue("$ids view ids", ids <= GLANCE_VIEW_ID_BUDGET)
        org.junit.Assert.assertTrue("어림($estimate)이 실제($ids)보다 작으면 한도를 넘길 수 있다", estimate >= ids)
    }

    /** 어림은 그리기와 같은 계획을 쓰니 실제보다 작아지면 안 된다(작으면 위젯이 'too many views' 오류 화면이 된다). */
    @Test
    fun viewEstimateNeverUndercountsTheMonth() = runTest(timeout = 3.minutes) {
        for (size in listOf(large, huge, DpSize(358.dp, 640.dp))) {
            for (events in listOf(WidgetSamples.events, WidgetSamples.dense, saturated)) {
                val state = WidgetSamples.state(events, WidgetConfig(1, maxPerCell = 6))
                val weeks = (0 until 6).map { com.ysdoing.notioncal.core.data.calendar.gridStart(state.month, state.weekStart).plusWeeks(it.toLong()) }
                val metrics = fitLanes(weeks, events, WidgetMetrics.of(size, state.config, 1f), MONTH_CHROME_VIEWS)
                val ids = glanceIdsUsed(renderView(size, state))
                val estimate = viewEstimate(weeks, events, metrics, MONTH_CHROME_VIEWS)
                org.junit.Assert.assertTrue("$size ${events.size}개: 어림 $estimate < 실제 $ids", estimate >= ids)
            }
        }
    }

    @Test
    fun screenshotMaterialYou() = runTest {
        renderView(large, WidgetSamples.state(config = WidgetConfig(1, theme = WidgetTheme.MATERIAL_YOU)))
            .captureRoboImage("src/test/screenshots/widget_material_you.png")
    }

    @Test
    fun screenshotSmall() = runTest { renderView(small, WidgetSamples.state()).captureRoboImage("src/test/screenshots/widget_small.png") }

    @Test
    fun screenshotSmallS25() = runTest {
        renderView(DpSize(180.dp, 190.dp), WidgetSamples.state()).captureRoboImage("src/test/screenshots/widget_small_s25.png")
    }

    @Test
    fun screenshotWideShort4x2() = runTest {
        renderView(DpSize(358.dp, 152.dp), WidgetSamples.state()).captureRoboImage("src/test/screenshots/widget_4x2.png")
    }

    @Test
    fun screenshotMedium() = runTest { renderView(medium, WidgetSamples.state()).captureRoboImage("src/test/screenshots/widget_medium.png") }

    @Test
    fun screenshotLarge() = runTest { renderView(large, WidgetSamples.state()).captureRoboImage("src/test/screenshots/widget_large.png") }

    @Test
    fun screenshotLargeDense() = runTest {
        renderView(large, WidgetSamples.state(WidgetSamples.dense)).captureRoboImage("src/test/screenshots/widget_large_dense.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun screenshotDarkFont150() = runTest {
        renderView(large, WidgetSamples.state(config = WidgetConfig(1, fontScale = 150)))
            .captureRoboImage("src/test/screenshots/widget_large_dark_font150.png")
    }

    // WG-09 '달력 + 일정'. 빽빽한 날(8개)·여러 날 일정이 섞여도 모든 크기·설정에서 변환된다(자식 10개 제한).
    private fun splitState(config: WidgetConfig = WidgetConfig(1), events: List<com.ysdoing.notioncal.core.data.CalendarEvent> = WidgetSamples.events) =
        SplitWidget.uiState(WidgetSamples.today, AppSettings(weekStart = DayOfWeek.SUNDAY), config, events)

    @Test
    fun splitTranslatesInEverySizeAndSetting() = runTest(timeout = 3.minutes) {
        val configs = listOf(WidgetConfig(1), WidgetConfig(1, fontScale = 150), WidgetConfig(1, theme = WidgetTheme.MATERIAL_YOU, opacity = 60))
        for (size in listOf(DpSize(250.dp, 110.dp), DpSize(358.dp, 152.dp), DpSize(358.dp, 380.dp), huge)) {
            for (config in configs) renderView(size) { SplitWidgetContent(splitState(config, WidgetSamples.dense + WidgetSamples.events)) }
        }
    }

    /**
     * 매일 쓰는 일정·가계부 위젯: 머리 새로고침이 + 앞, 가계부 요일·날짜는 일·토 색, 오늘은 칠한 네모(종합 진단 2단계).
     * Robolectric은 목록(LazyColumn) 칸을 그리지 않아 일정 목록·습관 위젯 몸통은 이미지로 볼 수 없다.
     */
    @Test
    fun screenshotDailyWidgets() = runTest(timeout = 2.minutes) {
        val wide = DpSize(358.dp, 152.dp)
        renderView(wide) { AgendaWidgetContent(AgendaWidget.uiState(WidgetSamples.today, WidgetConfig(1), WidgetSamples.events), systemFontScale = 1f) }
            .captureRoboImage("src/test/screenshots/agenda_4x2.png")
        renderView(LedgerWidgetTest.LARGE) { LedgerWidgetContent(LedgerWidgetTest.state(), systemFontScale = 1f) }
            .captureRoboImage("src/test/screenshots/ledger_4x4.png")
        // 통합 탭: 탭 줄이 아래(2026-11-08).
        val tabbed = WidgetConfig(1, selectedTab = com.ysdoing.notioncal.core.data.WidgetTab.LEDGER)
        renderView(LedgerWidgetTest.LARGE) {
            TabbedWidgetContent(tabbed, systemFontScale = 1f) { LedgerWidgetContent(LedgerWidgetState(LedgerWidgetTest.board(), tabbed), systemFontScale = 1f, framed = false) }
        }.captureRoboImage("src/test/screenshots/tabbed_ledger_4x4.png")
    }

    @Test
    fun screenshotSplit4x2() = runTest {
        renderView(DpSize(358.dp, 168.dp)) { SplitWidgetContent(splitState(), systemFontScale = 1f) }
            .captureRoboImage("src/test/screenshots/split_4x2.png")
    }

    @Test
    fun screenshotSplit4x4() = runTest {
        renderView(DpSize(358.dp, 380.dp)) { SplitWidgetContent(splitState(), systemFontScale = 1f) }
            .captureRoboImage("src/test/screenshots/split_4x4.png")
    }

    // EX-11: 강조 일정(일정 색 칸 + 대비 글자 + 굵게)을 월 위젯·달력 + 일정 위젯에서 본다. 완료한 일정은 강조하지 않는다.
    private val emphasizedEvents = WidgetSamples.events.map { if (it.pageId in setOf("1", "2", "3", "6")) it.copy(emphasized = true) else it }

    @Test
    fun screenshotEmphasizedMonth() = runTest {
        renderView(large, WidgetSamples.state(emphasizedEvents)).captureRoboImage("src/test/screenshots/widget_large_emphasized.png")
    }

    @Test
    fun screenshotEmphasizedMonthDark() = runTest {
        renderView(large, WidgetSamples.state(emphasizedEvents, WidgetConfig(1, theme = WidgetTheme.DARK)))
            .captureRoboImage("src/test/screenshots/widget_large_emphasized_dark.png")
    }
}
