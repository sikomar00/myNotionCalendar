package com.ysdoing.notioncal.core.data.calendar

import com.ysdoing.notioncal.core.data.CalendarEvent
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 한 주 안에 놓인 일정 막대. [startCol]~[startCol]+[span]-1 칸, [lane]번째 줄. */
data class PlacedEvent(
    val event: CalendarEvent,
    val startCol: Int,
    val span: Int,
    val lane: Int,
    /** 막대가 이전 주에서 이어지는지·다음 주로 이어지는지(모서리 표시용). */
    val continuesBefore: Boolean,
    val continuesAfter: Boolean,
)

data class WeekLayoutResult(
    val placed: List<PlacedEvent>,
    /** 요일 칸별로 표시하지 못한 일정 수(+N). */
    val hiddenCount: IntArray,
    /** 칸별로 +N을 그릴 줄 번호. 숨긴 일정이 없으면 -1. */
    val overflowLane: IntArray,
)

/**
 * MV-02 주 단위 배치. WS-02: 칸의 여백만큼 보여 주고, 넘칠 때만 +N.
 * 1. 칸마다 쓸 수 있는 줄 수를 정한다. 그 칸의 일정이 [maxLanes]개 이하면 [maxLanes]줄을 모두 쓰고,
 *    넘치면 마지막 줄을 +N 자리로 비운다. 그래서 자리가 남는 칸에는 +N이 붙지 않는다.
 * 2. 여러 날 일정을 먼저 시작일 → 긴 순서로, 하루 일정은 받은 순서(DB·정렬 키·시간)대로 가장 낮은 빈 줄에 놓는다.
 *    여러 날 막대는 걸친 칸 전부에서 같은 줄이 비면 한 막대로 놓고, 아니면 칸마다 빈 줄을 찾아 여러 토막으로 나눈다.
 *    자리가 없는 칸에서만 빠지고(+N에 셈) 나머지 칸에는 그려진다. 일정이 화면에서 빠지거나 겹치는 경우가 없다.
 *
 * [days]는 한 줄의 칸 수다. 월·위젯은 7, 시간표 보기(MV-06)의 종일 줄은 7 또는 3이다.
 */
object WeekLayout {
    fun layout(weekStart: LocalDate, events: List<CalendarEvent>, maxLanes: Int, days: Int = 7): WeekLayoutResult {
        val last = days - 1
        val weekEnd = weekStart.plusDays(last.toLong())
        val inWeek = events.filter { !it.startDate.isAfter(weekEnd) && !it.lastDate.isBefore(weekStart) }
        val ordered = inWeek.filter { it.isMultiDay }
            .sortedWith(compareBy<CalendarEvent> { it.startDate }.thenByDescending { ChronoUnit.DAYS.between(it.startDate, it.lastDate) }) +
            inWeek.filterNot { it.isMultiDay }

        val lanes = maxLanes.coerceAtLeast(1)
        fun startOf(event: CalendarEvent) = maxOf(0, ChronoUnit.DAYS.between(weekStart, event.startDate).toInt())
        fun endOf(event: CalendarEvent) = minOf(last, ChronoUnit.DAYS.between(weekStart, event.lastDate).toInt())
        val total = IntArray(days)
        ordered.forEach { event -> (startOf(event)..endOf(event)).forEach { total[it]++ } }
        val capacity = IntArray(days) { col -> if (total[col] > lanes) lanes - 1 else lanes }

        val occupied = Array(lanes) { BooleanArray(days) }
        fun free(lane: Int, col: Int) = lane < capacity[col] && !occupied[lane][col]
        val hidden = IntArray(days)
        val placed = mutableListOf<PlacedEvent>()
        for (event in ordered) {
            val start = startOf(event)
            val end = endOf(event)
            // 걸친 칸 전부에서 같은 줄이 비면 한 막대로, 아니면 칸마다 빈 줄을 따라 토막을 낸다.
            val whole = (0 until lanes).firstOrNull { lane -> (start..end).all { free(lane, it) } }
            val pieces = if (whole != null) listOf(Triple(start, end, whole)) else splitIntoPieces(start, end, lanes, ::free)
            pieces.forEach { (from, to, lane) ->
                (from..to).forEach { occupied[lane][it] = true }
                placed += PlacedEvent(
                    event = event,
                    startCol = from,
                    span = to - from + 1,
                    lane = lane,
                    continuesBefore = from > start || event.startDate.isBefore(weekStart),
                    continuesAfter = to < end || event.lastDate.isAfter(weekEnd),
                )
            }
            (start..end).filter { col -> pieces.none { col in it.first..it.second } }.forEach { hidden[it]++ }
        }
        val overflowLane = IntArray(days) { col -> if (hidden[col] > 0) capacity[col] else -1 }
        return WeekLayoutResult(placed, hidden, overflowLane)
    }

    /** 칸마다 가장 낮은 빈 줄을 찾아, 같은 줄이 이어지는 칸끼리 한 토막(시작 칸, 끝 칸, 줄)으로 묶는다. 빈 줄이 없는 칸은 건너뛴다. */
    private fun splitIntoPieces(start: Int, end: Int, lanes: Int, free: (Int, Int) -> Boolean): List<Triple<Int, Int, Int>> {
        val pieces = mutableListOf<Triple<Int, Int, Int>>()
        var col = start
        while (col <= end) {
            val lane = (0 until lanes).firstOrNull { free(it, col) }
            if (lane == null) {
                col++
                continue
            }
            var to = col
            while (to + 1 <= end && free(lane, to + 1)) to++
            pieces += Triple(col, to, lane)
            col = to + 1
        }
        return pieces
    }
}
