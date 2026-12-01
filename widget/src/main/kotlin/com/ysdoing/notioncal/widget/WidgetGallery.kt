package com.ysdoing.notioncal.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/**
 * AX-09·AX-06 앱 안 위젯 갤러리: 위젯 종류마다 이름·설명·미리보기 그림, 그리고 '홈 화면에 놓기'(`requestPinAppWidget`).
 * 런처 위젯 선택기와 같은 이름·설명·그림을 쓴다(매니페스트의 label·위젯 정보의 description·previewImage).
 */
object WidgetGallery {
    class Entry(
        val key: String,
        val receiver: Class<*>,
        @StringRes val label: Int,
        @StringRes val description: Int,
        @DrawableRes val preview: Int,
    )

    /** 자주 쓰는 순서(달력 → 습관·가계부 → 노션 보기 → 디데이). */
    val entries: List<Entry> = listOf(
        Entry("month", NotionCalWidgetReceiver::class.java, R.string.widget_label, R.string.widget_description, R.drawable.widget_preview_month),
        Entry("agenda", AgendaWidgetReceiver::class.java, R.string.agenda_widget_label, R.string.agenda_widget_description, R.drawable.widget_preview_agenda),
        Entry("three_day", ThreeDayWidgetReceiver::class.java, R.string.three_day_widget_label, R.string.three_day_widget_description, R.drawable.widget_preview_three_day),
        Entry("split", SplitWidgetReceiver::class.java, R.string.split_widget_label, R.string.split_widget_description, R.drawable.widget_preview_split),
        Entry("tabbed", TabbedWidgetReceiver::class.java, R.string.tabbed_widget_label, R.string.tabbed_widget_description, R.drawable.widget_preview_tabbed),
        Entry("habit", HabitWidgetReceiver::class.java, R.string.habit_widget_label, R.string.habit_widget_description, R.drawable.widget_preview_habit),
        Entry("ledger", LedgerWidgetReceiver::class.java, R.string.ledger_widget_label, R.string.ledger_widget_description, R.drawable.widget_preview_ledger),
        Entry("view", ViewWidgetReceiver::class.java, R.string.view_widget_label, R.string.view_widget_description, R.drawable.widget_preview_view),
        Entry("layout", LayoutWidgetReceiver::class.java, R.string.layout_widget_label, R.string.layout_widget_description, R.drawable.widget_preview_layout),
        Entry("book", BookWidgetReceiver::class.java, R.string.book_widget_label, R.string.book_widget_description, R.drawable.widget_preview_book),
        Entry("dday_small", DdaySmallWidgetReceiver::class.java, R.string.dday_small_widget_label, R.string.dday_small_widget_description, R.drawable.widget_preview_dday_small),
        Entry("dday_wide", DdayWideWidgetReceiver::class.java, R.string.dday_wide_widget_label, R.string.dday_wide_widget_description, R.drawable.widget_preview_dday_wide),
        Entry("dday_list", DdayListWidgetReceiver::class.java, R.string.dday_list_widget_label, R.string.dday_list_widget_description, R.drawable.widget_preview_dday_list),
    )

    /** 런처가 '홈 화면에 놓기'를 지원하는지. 지원하지 않으면 홈 화면을 길게 눌러 놓으라고 안내한다. */
    fun canPin(context: Context): Boolean = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /** 런처에 위젯을 놓아 달라고 요청한다. 놓을 자리·크기는 런처가 묻는다. 요청을 받지 않으면 false. */
    fun pin(context: Context, entry: Entry): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(ComponentName(context, entry.receiver), null, null)
    }
}
