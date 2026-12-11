package com.ysdoing.notioncal.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 위젯 리시버 공통 동작(검증 메모 12): 놓이거나 다시 그려질 때 자정 알람을 보장하고(WG-03), 지운 위젯의 설정을 지우고,
 * 마지막 위젯이 사라지면 자정 알람을 끈다.
 */
abstract class NotionCalWidgetReceiverBase : GlanceAppWidgetReceiver() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        DayChangeScheduler.scheduleNext(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        // GlanceAppWidgetReceiver가 이 브로드캐스트에서 이미 goAsync()를 불렀으면 null이 온다(위젯을 지울 때 NPE로 죽었다, 2026-10-20 실기기).
        // 그때는 Glance가 잡은 비동기 결과가 프로세스를 붙잡고 있으므로 설정 지우기만 띄운다.
        val pending: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetDependencies.from(context).widgetConfigs().delete(appWidgetIds.toList())
                ViewStaleness.schedule(context)
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // 다른 종류의 위젯이 남아 있으면 자정 알람을 유지한다.
        if (!AllWidgets.anyPlaced(context)) DayChangeScheduler.cancel(context)
    }
}

/** HB-03 습관 위젯. */
class HabitWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = HabitWidget()
}

/** LD-03 가계부 달력 위젯. */
class LedgerWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = LedgerWidget()
}

/** DD-03 디데이 1×1(위젯 선택 목록에 따로 보이도록 리시버를 나눈다. 그리는 코드는 [DdayWidget] 하나). */
class DdaySmallWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = DdayWidget()
}

/** DD-04 디데이 2×1. */
class DdayWideWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = DdayWidget()
}

/** DD-05 디데이 목록. */
class DdayListWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = DdayListWidget()
}

/** VW-03 노션 보기 위젯. */
class ViewWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = ViewWidget()
}

/** Phase 11d 노션 위젯(보기 하나·탭·섹션). */
class LayoutWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = LayoutWidget()
}

/** M5a 책 갤러리 위젯(표지 + 읽은 비율). */
class BookWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = BookWidget()
}

/** WG-11 통합 탭 위젯(📅 일정 · ✅ 습관 · 💰 가계부). */
class TabbedWidgetReceiver : NotionCalWidgetReceiverBase() {
    override val glanceAppWidget: GlanceAppWidget = TabbedWidget()
}
