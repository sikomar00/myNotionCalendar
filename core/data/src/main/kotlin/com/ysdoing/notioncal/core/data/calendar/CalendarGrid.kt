package com.ysdoing.notioncal.core.data.calendar

import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.CalendarEvent
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields

// 앱 월 화면과 위젯이 같은 그리드·표시 규칙을 쓰도록 :core:data에 둔다(위젯은 :feature 모듈에 의존할 수 없음).

/** MV-01: 항상 6주. 첫 칸은 주 시작 요일에 맞춘다. */
fun gridStart(month: YearMonth, weekStart: DayOfWeek): LocalDate =
    month.atDay(1).with(TemporalAdjusters.previousOrSame(weekStart))

const val GRID_DAYS = 42L

/** 그 주 첫날 기준 주차. 주 시작 요일 설정을 따르고, 1월 1일이 든 주가 1주차다(2026년 10월 일요일 시작 = 40~45주). */
fun weekNumber(weekFirstDay: LocalDate, weekStart: DayOfWeek): Int =
    weekFirstDay.get(WeekFields.of(weekStart, 1).weekOfWeekBasedYear())

private val chipTimeFormat = DateTimeFormatter.ofPattern("H:mm")

/** 시간 일정은 시작 시각을 앞에 붙인다(예: "9:00 회의"). 이전 주에서 이어진 막대에는 붙이지 않는다. */
fun chipLabel(event: CalendarEvent, continuesBefore: Boolean): String {
    val start = event.startTime
    val label = if (event.isAllDay || start == null || continuesBefore) event.title else "${start.atZone(APP_ZONE).format(chipTimeFormat)} ${titleWithoutStartTime(event)}"
    // A11Y-03: 완료는 취소선에 더해 체크 표시를 붙인다(색·흐림만으로 구분하지 않음).
    return if (event.done) "$DONE_MARK$label" else label
}

// "1400 AICA", "14:00 회의", "9:30~10:00 운동": 앞 시각(범위 끝 포함)과 그 뒤 공백. 숫자에 바로 이어진 숫자("14000원")는 시각으로 보지 않는다.
private val leadingTime = Regex("""^\s*(\d{1,2}):?(\d{2})(?!\d)(?:\s*[-~–]\s*\d{1,2}:?\d{2}(?!\d))?\s*""")

/**
 * AX-10: 노션 제목 앞에 시작 시각을 적어 둔 시간 일정("1400 AICA")은 그 시각이 일정 시작과 같을 때 제목에서 뺀다.
 * 시각을 따로 보여 주는 곳(칩 앞 시각, 주 보기 블록, 목록 오른쪽 시각)에서 같은 시각이 두 번 나오지 않게 한다.
 * 종일 일정, 시작과 다른 시각, 빼고 나면 빈 제목은 그대로 둔다.
 */
fun titleWithoutStartTime(event: CalendarEvent): String {
    val start = event.startTime ?: return event.title
    if (event.isAllDay) return event.title
    val match = leadingTime.find(event.title) ?: return event.title
    val local = start.atZone(APP_ZONE).toLocalTime()
    if (match.groupValues[1].toInt() != local.hour || match.groupValues[2].toInt() != local.minute) return event.title
    return event.title.substring(match.range.last + 1).ifBlank { event.title }
}

/** 완료 일정 앞에 붙이는 표시(A11Y-03). */
const val DONE_MARK = "✓"
