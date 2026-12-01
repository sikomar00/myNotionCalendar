package com.ysdoing.notioncal.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ysdoing.notioncal.core.data.LineSpacing
import com.ysdoing.notioncal.core.data.WidgetConfig
import com.ysdoing.notioncal.core.data.calendar.PlacedEvent
import com.ysdoing.notioncal.core.data.calendar.WeekLayoutResult
import kotlin.math.floor

/** WS-03 크기 단계: 작음(점만) / 중간·큼(칸 높이만큼 제목, 넘치면 +N). 중간은 머리줄이 낮다. */
enum class WidgetMode { SMALL, MEDIUM, LARGE }

fun widgetMode(size: DpSize): WidgetMode = when {
    size.width < 200.dp || size.height < 200.dp -> WidgetMode.SMALL
    size.width >= 300.dp && size.height >= 300.dp -> WidgetMode.LARGE
    else -> WidgetMode.MEDIUM
}

/**
 * Phase 12a 보기 위젯의 캘린더처럼 머리·줄이 따로 있는 곳이 격자에 내주는 면: 폭 [width](주차 열 포함)·높이 [height](요일 줄 포함)에 [weeks]주를 그린다.
 * [maxMode]는 크기 단계 상한이다(2×2는 점만 그리는 [WidgetMode.SMALL]). [days]는 한 줄의 칸 수(3일 위젯은 3).
 * [startMode]가 있으면 위젯 크기 대신 그 단계에서 시작한다(3일 위젯은 주 한 줄이 높아 4×2에서도 제목을 그린다). 넘치면 그대로 한 단계씩 내린다.
 */
data class GridArea(
    val width: Dp,
    val height: Dp,
    val weeks: Int = 6,
    val maxMode: WidgetMode = WidgetMode.LARGE,
    val days: Int = 7,
    val startMode: WidgetMode? = null,
)

/**
 * 위젯 크기·설정에서 계산한 치수. Glance에는 임의 위치 지정이 없어 막대 폭을 칸 폭의 배수로 그린다.
 *
 * 글자 크기(…Sp)는 Glance에 그대로 넘기는 sp 값이다. 위젯은 줄 높이를 dp로 고정하므로, 기기 글꼴 크기가
 * [MAX_SYSTEM_TEXT_SCALE]를 넘으면 그 이상 커지지 않게 sp를 줄여 넘긴다(S25-06: 글꼴 최대에서 날짜·요일이 잘림).
 * 위젯 글자를 더 키우려면 위젯 설정의 글자 배율(최대 150%)을 쓴다. 앱 화면은 기기 글꼴을 끝까지 따른다.
 */
data class WidgetMetrics(
    val mode: WidgetMode,
    val headerHeight: Dp,
    val weekdayHeight: Dp,
    val cellWidth: Dp,
    val weekHeight: Dp,
    val dateLabelHeight: Dp,
    val laneHeight: Dp,
    /** 일정 글자가 실제로 차지하는 높이(줄 간격 여백 제외). WS-05 넘침 판정에 쓴다. */
    val chipTextHeight: Dp,
    /** 칸당 일정 줄 수(마지막 줄은 넘칠 때 +N 자리). 1이면 날짜마다 "첫 일정 + N"을 한 줄에 그린다. */
    val lanes: Int,
    val chipFontSp: Float,
    val dateFontSp: Float,
    val headerFontSp: Float,
    val weekdayFontSp: Float,
    /** 작음 단계에서 점을 그릴 공간이 있는지. */
    val showDots: Boolean,
    /** 실제로 그려지는 글자 배율(기기 글꼴, 상한 [MAX_SYSTEM_TEXT_SCALE]). 글자 폭에 맞춰 넣을지 정할 때 쓴다. */
    val textScale: Float = 1f,
    /** M6 주차 열 폭(0이면 없음). 날짜 칸의 0.8배, 작음 단계에서는 그리지 않는다. [cellWidth]는 이만큼 줄어든 폭이다. */
    val weekNumberWidth: Dp = 0.dp,
    val weekNumberFontSp: Float = 0f,
    /** 한 줄의 칸 수(월·주 7, 3일 위젯 3). [cellWidth]는 이 칸 수로 나눈 폭이다. */
    val days: Int = 7,
) {
    /** WS-05: 날짜 줄과 일정 한 줄이 주 높이에 들어가지 않는다(글자가 칸을 넘친다). */
    val overflows: Boolean get() = mode != WidgetMode.SMALL && dateLabelHeight + chipTextHeight > weekHeight + 0.5.dp

    companion object {
        val PADDING = 6.dp
        private val HEADER_HEIGHT = 34.dp

        /** A11Y-02: 큼은 머리 버튼이 48×48dp가 되도록 머리줄을 48dp로. */
        private val LARGE_HEADER_HEIGHT = 48.dp
        private val WEEKDAY_HEIGHT = 16.dp
        private val SMALL_HEADER_HEIGHT = 24.dp
        private val SMALL_WEEKDAY_HEIGHT = 11.dp
        private val DOT_SPACE = 6.dp
        private const val MIN_DOT_DATE_FONT = 6.5f
        const val MAX_LANES = 6
        private const val WEEK_NUMBER_RATIO = 0.8f

        /** 위젯 글자가 기기 글꼴 크기를 따라 커지는 상한. */
        const val MAX_SYSTEM_TEXT_SCALE = 1.3f

        /** 한글 글꼴의 실제 줄 높이(글자 크기 대비). 1.3으로는 S25에서 아랫부분이 잘렸다. */
        internal const val LINE = 1.45f
        private const val WEEKDAY_LINE = 1.35f

        /**
         * 글자 칸(TextView)이 실제로 차지하는 높이(글자 크기 대비). S25 실측: 날짜 숫자 칸이 글꼴 0.8에서 14.5dp/8.8dp,
         * 2.0에서 23.2dp/14.3dp. 이보다 줄이 낮으면 날짜·요일 위아래가 잘렸다.
         */
        internal const val TEXT_BOX = 1.65f

        /** 작음(2×2, 4×2)의 날짜 줄. 높이가 모자라 글자 위아래 여백만 잘리는 수준(1.3)까지 줄인다. */
        private const val SMALL_DATE_LINE = 1.3f

        /**
         * [systemFontScale]은 기기 글꼴 크기. sp 글자가 실제로 차지하는 높이를 dp로 어림해 줄이 잘리지 않게 한다.
         *
         * WS-05: 글자 배율 = 위젯 글자 배율 × 기기 글꼴 크기(상한 [MAX_SYSTEM_TEXT_SCALE]). 이 배율로 크기 단계(큼·중간)에서
         * 날짜 줄과 일정 한 줄이 주 높이에 들어가지 않으면 한 단계 작은 레이아웃으로 바꿔 다시 계산한다(큼 → 중간 → 작음).
         * 작음은 줄 높이를 고정하고 글자를 줄이므로 넘치지 않는다.
         */
        fun of(size: DpSize, config: WidgetConfig, systemFontScale: Float, showWeekNumbers: Boolean = false, grid: GridArea? = null): WidgetMetrics {
            var mode = (grid?.startMode ?: widgetMode(size)).let { if (grid != null && it > grid.maxMode) grid.maxMode else it }
            while (true) {
                val metrics = compute(size, config, systemFontScale, mode, showWeekNumbers, grid)
                if (mode == WidgetMode.SMALL || !metrics.overflows) return metrics
                mode = if (mode == WidgetMode.LARGE) WidgetMode.MEDIUM else WidgetMode.SMALL
            }
        }

        private fun compute(size: DpSize, config: WidgetConfig, systemFontScale: Float, mode: WidgetMode, showWeekNumbers: Boolean, grid: GridArea?): WidgetMetrics {
            val scale = config.fontScale / 100f
            val small = mode == WidgetMode.SMALL
            // 실제로 그려지는 배율과, 그 배율이 되도록 sp에 곱할 값.
            val textScale = minOf(systemFontScale, MAX_SYSTEM_TEXT_SCALE)
            val spFactor = textScale / systemFontScale
            val chipFont = 10f * scale
            val spacing = when (config.lineSpacing) {
                LineSpacing.COMPACT -> 1.15f
                LineSpacing.NORMAL -> 1.35f
                LineSpacing.WIDE -> 1.6f
            }
            fun lineHeight(fontSp: Float, line: Float = LINE) = (fontSp * textScale * line).dp
            // 큰·중간: 글자에 맞춰 머리줄·요일 줄을 키운다. 작음(2×2, 4×2): 높이가 모자라 줄은 고정하고 글자를 줄인다.
            val headerFont = if (small) minOf(13f, (SMALL_HEADER_HEIGHT - 4.dp).value / LINE / textScale) else 15f
            val weekdayFont = if (small) minOf(8f, SMALL_WEEKDAY_HEIGHT.value / WEEKDAY_LINE / textScale) else 10f
            val header = if (small) SMALL_HEADER_HEIGHT else maxOf(if (mode == WidgetMode.LARGE) LARGE_HEADER_HEIGHT else HEADER_HEIGHT, lineHeight(headerFont) + 4.dp)
            val weekday = if (small) SMALL_WEEKDAY_HEIGHT else maxOf(WEEKDAY_HEIGHT, lineHeight(weekdayFont, TEXT_BOX))
            val contentWidth = grid?.width ?: (size.width - PADDING * 2)
            // 주차 열은 날짜 칸의 0.8배(분할 위젯과 같은 비율). 폭만 줄이므로 주 높이·일정 줄 수는 달라지지 않는다.
            val days = grid?.days ?: 7
            val weekNumberWidth = if (showWeekNumbers && !small) contentWidth * (WEEK_NUMBER_RATIO / (days + WEEK_NUMBER_RATIO)) else 0.dp
            val weekHeight = grid?.let { (it.height - weekday) / it.weeks } ?: ((size.height - PADDING * 2 - header - weekday) / 6)
            // 작음(2×2, 4×2)은 주 한 줄 높이가 10~18dp까지 줄어든다. 점 자리를 먼저 남기고 날짜 숫자를 맞춘다.
            // 그래도 숫자가 너무 작아지면(6.5sp 미만) 점을 포기하고 숫자만 겹치지 않게 그린다.
            val wantedDateFont = (if (small) 9f else 11f) * scale
            val dateLine = if (small) SMALL_DATE_LINE else TEXT_BOX
            fun fontFor(height: Dp) = (height - 2.dp).value / dateLine / textScale
            val withDots = fontFor(weekHeight - DOT_SPACE)
            val showDots = !small || withDots >= MIN_DOT_DATE_FONT
            val dateFont = when {
                !small -> wantedDateFont
                showDots -> minOf(wantedDateFont, withDots)
                else -> minOf(wantedDateFont, fontFor(weekHeight).coerceAtLeast(5f))
            }
            val dateLabel = lineHeight(dateFont, dateLine) + 2.dp
            // 줄 간격 설정은 글자 높이 위에 더하는 여백으로 쓴다(촘촘하게 해도 글자는 잘리지 않음).
            val lane = lineHeight(chipFont) + (chipFont * textScale * (spacing - 1.15f)).dp + 1.dp
            val fit = floor((weekHeight - dateLabel) / lane).toInt().coerceIn(1, MAX_LANES)
            // WS-02: 칸 높이에 들어가는 만큼 쓰고, 칸당 일정 줄 수를 정했으면 그 수를 넘지 않는다(크기 단계와 무관).
            val lanes = if (config.maxPerCell > 0) minOf(fit, config.maxPerCell) else fit
            return WidgetMetrics(
                mode = mode,
                headerHeight = header,
                weekdayHeight = weekday,
                cellWidth = (contentWidth - weekNumberWidth) / days,
                weekHeight = weekHeight,
                dateLabelHeight = dateLabel,
                laneHeight = lane,
                chipTextHeight = lineHeight(chipFont),
                lanes = lanes,
                chipFontSp = chipFont * spFactor,
                dateFontSp = dateFont * spFactor,
                headerFontSp = headerFont * spFactor,
                weekdayFontSp = weekdayFont * spFactor,
                showDots = small && showDots,
                textScale = textScale,
                weekNumberWidth = weekNumberWidth,
                weekNumberFontSp = dateFont * 0.8f * spFactor,
                days = days,
            )
        }
    }
}

/** 레인 한 줄을 이루는 셀. 일정 막대, +N, 빈칸 중 하나. 연속 빈칸은 하나로 합쳐 셀 수를 칸 수(7 또는 3) 이하로 유지한다. */
data class LaneSegment(val startCol: Int, val span: Int, val placed: PlacedEvent?, val hiddenCount: Int)

fun laneSegments(result: WeekLayoutResult, lane: Int): List<LaneSegment> {
    val segments = mutableListOf<LaneSegment>()
    var col = 0
    while (col < result.hiddenCount.size) {
        val placed = result.placed.firstOrNull { it.lane == lane && it.startCol == col }
        when {
            placed != null -> {
                segments += LaneSegment(col, placed.span, placed, 0)
                col += placed.span
            }
            result.hiddenCount[col] > 0 && result.overflowLane[col] == lane -> {
                segments += LaneSegment(col, 1, null, result.hiddenCount[col])
                col++
            }
            else -> {
                val last = segments.lastOrNull()
                if (last != null && last.placed == null && last.hiddenCount == 0) {
                    segments[segments.lastIndex] = last.copy(span = last.span + 1)
                } else {
                    segments += LaneSegment(col, 1, null, 0)
                }
                col++
            }
        }
    }
    return segments
}

/** 레인 한 줄에서 실제로 그릴 것들. 그리기([WeekContent])와 뷰 수 어림([weekViews])이 같은 계획을 쓴다. */
data class LanePlan(
    /** 레인 Row의 시작 여백(주차 열 폭 제외). 첫 항목이 펼친 칩이면 점 앞 여백 2dp가 여기로 온다. */
    val startPadding: Dp,
    val items: List<LaneItem>,
) {
    /** Glance가 이 줄(Row 포함)에 쓰는 view id 수. */
    val viewIds: Int get() = 1 + items.sumOf { it.viewIds }
}

/**
 * 레인 Row의 직접 자식. [viewIds]는 Glance 1.2가 쓰는 view id 수(Robolectric 실측), [children]은 Row 자식 수(Glance Row는 10개까지만 그린다).
 * 너비는 그대로 그린다(펼친 칩의 점 앞 여백은 앞 항목 너비에 이미 더해 있다).
 */
sealed interface LaneItem {
    val width: Dp
    val viewIds: Int
    val children: Int

    data class Gap(override val width: Dp) : LaneItem {
        override val viewIds get() = 1
        override val children get() = 1
    }

    data class More(val count: Int, override val width: Dp) : LaneItem {
        override val viewIds get() = 1
        override val children get() = 1
    }

    /** 여러 날 막대(바깥 여백 Box + 색 Box + 글자). */
    data class Bar(val placed: PlacedEvent, override val width: Dp) : LaneItem {
        override val viewIds get() = 3
        override val children get() = 1
    }

    /**
     * 하루 일정. [flat]이면 감싸는 Row 없이 점과 글자를 레인 Row에 바로 둔다(view id 2개, 감싸면 3개).
     * 펼친 칩의 [width]는 점 앞 여백 2dp를 뺀 값이다(그 여백은 앞 항목이나 줄 시작 여백이 맡는다).
     */
    data class Chip(val placed: PlacedEvent, override val width: Dp, val flat: Boolean) : LaneItem {
        override val viewIds get() = if (flat) 2 else 3
        override val children get() = if (flat) 2 else 1
    }

    companion object {
        /** 펼친 칩의 점 앞 여백(감싼 칩의 Row 시작 여백과 같다). */
        val CHIP_LEAD = 2.dp
        const val MAX_ROW_CHILDREN = 10
    }
}

/** 그려야 하는 레인 수: 일정이나 +N이 있는 가장 아래 줄까지. 그 아래 빈 줄은 Row를 만들지 않는다(view id 절약). */
fun usedLanes(result: WeekLayoutResult, lanes: Int): Int =
    maxOf(result.placed.maxOfOrNull { it.lane + 1 } ?: 0, result.overflowLane.maxOrNull()?.plus(1) ?: 0).coerceAtMost(lanes)

/**
 * WS-02: Glance 위젯 하나는 view id 500개까지라 일정 하나에 드는 수를 줄여야 칸 높이만큼 줄을 쓸 수 있다.
 * - 줄 끝의 빈칸은 그리지 않는다.
 * - 하루 일정은 감싸는 Row 없이 점·글자를 바로 둔다(3 → 2). 줄 자식이 10개를 넘으면 뒤쪽 칩부터 다시 감싼다.
 *   막대 바로 뒤의 칩과 강조 칩은 감싼다(점 앞 여백을 막대 폭에 더하면 막대가 옆 칸으로 넘친다, 강조 칸은 글자 폭에 맞춘 칸이다).
 */
fun lanePlan(result: WeekLayoutResult, lane: Int, cellWidth: Dp): LanePlan {
    val segments = laneSegments(result, lane).dropLastWhile { it.placed == null && it.hiddenCount == 0 }
    val flat = BooleanArray(segments.size) { i ->
        val placed = segments[i].placed ?: return@BooleanArray false
        !placed.event.isMultiDay && !placed.event.showsEmphasis && segments.getOrNull(i - 1)?.placed?.event?.isMultiDay != true
    }
    var children = segments.indices.sumOf { if (flat[it]) 2 else 1 }
    var i = segments.lastIndex
    while (children > LaneItem.MAX_ROW_CHILDREN && i >= 0) {
        if (flat[i]) {
            flat[i] = false
            children--
        }
        i--
    }
    var startPadding = 0.dp
    val items = mutableListOf<LaneItem>()
    segments.forEachIndexed { index, segment ->
        val width = cellWidth * segment.span
        val placed = segment.placed
        if (flat[index]) {
            if (items.isEmpty()) {
                startPadding += LaneItem.CHIP_LEAD
            } else {
                items[items.lastIndex] = items.last().widened(LaneItem.CHIP_LEAD)
            }
        }
        items += when {
            placed == null && segment.hiddenCount > 0 -> LaneItem.More(segment.hiddenCount, width)
            placed == null -> LaneItem.Gap(width)
            placed.event.isMultiDay -> LaneItem.Bar(placed, width)
            flat[index] -> LaneItem.Chip(placed, width - LaneItem.CHIP_LEAD, flat = true)
            else -> LaneItem.Chip(placed, width, flat = false)
        }
    }
    return LanePlan(startPadding, items)
}

private fun LaneItem.widened(by: Dp): LaneItem = when (this) {
    is LaneItem.Gap -> copy(width = width + by)
    is LaneItem.More -> copy(width = width + by)
    is LaneItem.Bar -> copy(width = width + by)
    is LaneItem.Chip -> copy(width = width + by)
}
