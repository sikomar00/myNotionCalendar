package com.ysdoing.notioncal.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until

/** 측정 대상 앱. benchmarkRelease 빌드는 release와 같은 ID를 쓴다(사용자가 토큰·DB를 직접 등록해 둔 상태). */
const val TARGET_PACKAGE = "com.ysdoing.notioncal"

private const val WAIT_MS = 10_000L
private const val SWITCH_WAIT_MS = 3_000L
private const val STALE_RETRIES = 3

/** 한 번 밀기의 단계 수(단계당 약 5ms): 손으로 빠르게 넘기는 정도. */
private const val SWIPE_STEPS = 20

/** 월 그리드의 날짜 칸이 보일 때까지 기다린다(설명: "10월 14일, 일정 3개"). */
fun MacrobenchmarkScope.waitForMonthGrid() {
    if (!device.wait(Until.hasObject(By.descContains("일, 일정")), SWITCH_WAIT_MS)) {
        // 앱은 마지막 보기(주·3일·목록)를 기억한다. 월 그리드가 없으면 보기 전환 줄의 '월'을 눌러 돌린다.
        device.findObject(By.text("월").pkg(TARGET_PACKAGE))?.click()
    }
    check(device.wait(Until.hasObject(By.descContains("일, 일정")), WAIT_MS)) { "월 그리드가 뜨지 않았습니다" }
}

/**
 * 월을 [times]번 넘긴다. 왼쪽으로 밀면 다음 달. 날짜 칸이 있는 높이에서 화면을 가로로 민다:
 * `By.scrollable`은 보기 전환 줄 같은 다른 스크롤 요소를 먼저 잡아 보기를 바꿔 버릴 수 있다(2026-12-01 Profile 생성에서 '목록'으로 바뀜).
 */
fun MacrobenchmarkScope.swipeMonths(times: Int, direction: Direction) {
    repeat(times) {
        val y = gridRowY() ?: return
        val left = device.displayWidth / 8
        val right = device.displayWidth - left
        if (direction == Direction.LEFT) device.swipe(right, y, left, y, SWIPE_STEPS) else device.swipe(left, y, right, y, SWIPE_STEPS)
        device.waitForIdle()
    }
}

/** 날짜 칸 한 줄의 세로 위치. 찾은 직후 그리드가 다시 그려지면(동기화로 일정 수가 바뀜) 객체가 무효가 되니 몇 번 다시 찾는다. */
private fun MacrobenchmarkScope.gridRowY(): Int? {
    repeat(STALE_RETRIES) {
        try {
            return device.findObject(By.descContains("일, 일정"))?.visibleBounds?.centerY()
        } catch (_: StaleObjectException) {
            device.waitForIdle()
        }
    }
    return null
}

/** 날짜 칸 하나를 누른다. 무효가 된 객체는 다시 찾는다([gridRowY]와 같은 까닭). */
private fun MacrobenchmarkScope.clickDayCell(): Boolean {
    repeat(STALE_RETRIES) {
        try {
            val cell = device.findObject(By.descContains("일, 일정")) ?: return false
            cell.click()
            return true
        } catch (_: StaleObjectException) {
            device.waitForIdle()
        }
    }
    return false
}

/** 오늘 칸을 눌러 날짜 시트를 열고 닫는다(MV-04 경로). */
fun MacrobenchmarkScope.openAndCloseDaySheet() {
    if (!clickDayCell()) return
    device.wait(Until.hasObject(By.text("추가").pkg(TARGET_PACKAGE)), 3_000)
    device.pressBack()
    device.waitForIdle()
}
