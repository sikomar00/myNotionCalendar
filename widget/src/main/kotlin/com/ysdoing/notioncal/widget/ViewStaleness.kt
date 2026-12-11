package com.ysdoing.notioncal.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 다음 오래됨 경계에 위젯을 다시 그린다. 알람은 기기를 깨우지 않는다. */
internal object ViewStaleness {
    private const val ACTION = "com.ysdoing.notioncal.widget.action.VIEW_STALE"
    private val mutex = Mutex()
    val ticks = MutableStateFlow(0L)

    internal fun nextDeadline(syncTimes: List<Long>, now: Long): Long? = syncTimes
        .asSequence().filter { it > 0 && it <= Long.MAX_VALUE - STALE_MILLIS - 1 }
        .map { it + STALE_MILLIS + 1 }.filter { it > now }.minOrNull()

    suspend fun schedule(context: Context) = mutex.withLock {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return@withLock
        val manager = AppWidgetManager.getInstance(context)
        val placed = listOf(ViewWidgetReceiver::class.java, LayoutWidgetReceiver::class.java, BookWidgetReceiver::class.java)
            .any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
        val intent = pendingIntent(context)
        if (!placed) {
            alarms.cancel(intent)
            return@withLock
        }
        val snapshots = WidgetDependencies.from(context).views().observeRegistered().first()
        val deadline = nextDeadline(snapshots.map { it.syncedAt }, System.currentTimeMillis())
        if (deadline == null) alarms.cancel(intent) else alarms.setWindow(AlarmManager.RTC, deadline, 10 * 60_000L, intent)
    }

    fun refresh() { ticks.value = ticks.value + 1 }

    private fun pendingIntent(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, ViewStalenessReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun handles(action: String?) = action == ACTION
}

class ViewStalenessReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!ViewStaleness.handles(intent.action)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ViewStaleness.refresh()
                AllWidgets.updateAll(context)
                ViewStaleness.schedule(context)
            } finally {
                pending.finish()
            }
        }
    }
}
