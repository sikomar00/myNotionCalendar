package com.ysdoing.notioncal.widget

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.glance.GlanceId

/**
 * PRD-v2 §2 '위젯 즉시 동작 → 다시 그림'(0.5초, p95) 측정 로그. 동작을 받은 [started]부터 누른 위젯을 다시 그릴 때까지(로컬 쓰기 + Glance 갱신)다.
 * 실사용 중 `adb logcat -s NotionCalWidget`의 '즉시 동작' 줄을 모아 p95를 본다. 습관 위젯(HabitToggleAction)은 같은 모양의 줄을 따로 남긴다.
 */
internal suspend fun updateAfterAction(context: Context, glanceId: GlanceId, action: String, started: Long) {
    WidgetKinds.update(context, glanceId)
    Log.d(GlanceWidgetRefresher.TAG, "즉시 동작 $action 반영: ${SystemClock.elapsedRealtime() - started}ms")
}
