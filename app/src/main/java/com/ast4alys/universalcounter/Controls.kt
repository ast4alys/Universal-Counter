package com.ast4alys.universalcounter

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate

enum class NotificationStatus {
    OFF,
    ENABLED,
    PERMISSION_REQUIRED,
    APP_BLOCKED,
    CHANNEL_BLOCKED,
}

object Controls {
    const val PREFS_NAME = "controls"
    const val KEY_ENABLED = "enabled"
    const val CHANNEL_ID = "quick_count"
    const val EXTRA_ROUTE = "open_route"
    const val ROUTE_TODAY = "today"
    const val ROUTE_NEW_COUNTER = "new_counter"

    private const val NOTIFICATION_ID = 17
    private const val REQUEST_TODAY = 100
    private const val REQUEST_NEW_COUNTER = 101

    private val refreshLock = Mutex()

    /** Computes how many complete counter rows (1..3) fit in the launcher's allocated height. */
    fun widgetMaxRows(availableHeightDp: Int): Int = when {
        availableHeightDp >= 206 -> 3
        availableHeightDp >= 152 -> 2
        else -> 1
    }

    /** Formats today's widget row summary line, e.g. "3 units · ৳30.00". */
    fun widgetRowSummary(units: Long, spentMinor: Long): String {
        val amount = "৳" + BigDecimal.valueOf(spentMinor, 2).toPlainString()
        return "${unitsLabel(units)} · $amount"
    }

    private fun incrementIntent(c: Context, id: Long): PendingIntent {
        val intent = Intent(c, TapReceiver::class.java)
            .setData("counter://increment/$id".toUri())
        return PendingIntent.getBroadcast(c, id.toInt(), intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun openAppIntent(c: Context, route: String, requestCode: Int): PendingIntent {
        val intent = Intent(c, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_ROUTE, route)
        return PendingIntent.getActivity(
            c,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun isEnabledPreference(c: Context): Boolean =
        c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun ensureChannel(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Counter buttons", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    /** Computes effective notification control status combining preference, permission, and channel state. */
    fun notificationStatus(c: Context): NotificationStatus {
        if (!isEnabledPreference(c)) return NotificationStatus.OFF
        if (Build.VERSION.SDK_INT >= 33 &&
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return NotificationStatus.PERMISSION_REQUIRED
        }
        val nmCompat = NotificationManagerCompat.from(c)
        if (!nmCompat.areNotificationsEnabled()) return NotificationStatus.APP_BLOCKED
        val nm = c.getSystemService(NotificationManager::class.java)
        val channel = nm?.getNotificationChannel(CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
            return NotificationStatus.CHANNEL_BLOCKED
        }
        return NotificationStatus.ENABLED
    }

    fun cancelNotification(c: Context) {
        NotificationManagerCompat.from(c).cancel(NOTIFICATION_ID)
    }

    private fun buildWidgetViews(
        c: Context,
        rows: List<Counter>,
        maxRows: Int,
        todayIntent: PendingIntent,
        newCounterIntent: PendingIntent,
    ): RemoteViews {
        val views = RemoteViews(c.packageName, R.layout.counter_widget)
        views.setOnClickPendingIntent(R.id.widget_header, todayIntent)

        val rowConfigs = listOf(
            Triple(R.id.row_1, R.id.row_1_name to R.id.row_1_summary, R.id.row_1_add),
            Triple(R.id.row_2, R.id.row_2_name to R.id.row_2_summary, R.id.row_2_add),
            Triple(R.id.row_3, R.id.row_3_name to R.id.row_3_summary, R.id.row_3_add),
        )

        if (rows.isEmpty()) {
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            views.setOnClickPendingIntent(R.id.widget_empty, newCounterIntent)
            rowConfigs.forEach { (containerId, _, _) ->
                views.setViewVisibility(containerId, View.GONE)
            }
            return views
        }

        views.setViewVisibility(R.id.widget_empty, View.GONE)
        val visibleRows = rows.take(maxRows.coerceIn(1, 3))
        rowConfigs.forEachIndexed { index, (containerId, textIds, addId) ->
            val counter = visibleRows.getOrNull(index)
            if (counter == null) {
                views.setViewVisibility(containerId, View.GONE)
            } else {
                val (nameId, summaryId) = textIds
                views.setViewVisibility(containerId, View.VISIBLE)
                views.setTextViewText(nameId, counter.name)
                views.setTextViewText(summaryId, widgetRowSummary(counter.units, counter.spent))
                views.setContentDescription(addId, "Add one ${counter.name}")
                views.setOnClickPendingIntent(addId, incrementIntent(c, counter.id))
            }
        }
        return views
    }

    private fun allocatedHeightDp(c: Context, options: Bundle): Int {
        val isPortrait = c.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        val primary = if (isPortrait) {
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        } else {
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        }
        return if (primary > 0) primary else options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
    }

    @SuppressLint("MissingPermission")
    suspend fun refresh(c: Context) = refreshLock.withLock {
        val appContext = c.applicationContext
        val today = LocalDate.now()
        val rows = (appContext as CounterApp).ledger.read(today, today, 1, today).counters.take(3)
        val todayIntent = openAppIntent(appContext, ROUTE_TODAY, REQUEST_TODAY)
        val newCounterIntent = openAppIntent(appContext, ROUTE_NEW_COUNTER, REQUEST_NEW_COUNTER)

        // Always update every placed widget instance according to its own allocated height.
        val widgetManager = AppWidgetManager.getInstance(appContext)
        val widgetIds = widgetManager.getAppWidgetIds(ComponentName(appContext, CounterWidget::class.java))
        widgetIds.forEach { widgetId ->
            val options = widgetManager.getAppWidgetOptions(widgetId)
            val maxRows = widgetMaxRows(allocatedHeightDp(appContext, options))
            val views = buildWidgetViews(appContext, rows, maxRows, todayIntent, newCounterIntent)
            widgetManager.updateAppWidget(widgetId, views)
        }

        // Notification controls: respect preference, permissions, channel importance, and active membership.
        if (rows.isEmpty() || !isEnabledPreference(appContext)) {
            cancelNotification(appContext)
            return@withLock
        }

        ensureChannel(appContext)
        if (notificationStatus(appContext) != NotificationStatus.ENABLED) {
            cancelNotification(appContext)
            return@withLock
        }

        val note = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_count)
            .setContentTitle("Universal Counter")
            .setContentText("Expand to record one unit.")
            .setContentIntent(todayIntent)
            .setOnlyAlertOnce(true)
        rows.forEach { counter ->
            note.addAction(R.drawable.ic_count, "+1 ${counter.name}", incrementIntent(appContext, counter.id))
        }
        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, note.build())
    }
}

private fun BroadcastReceiver.shortWork(block: suspend () -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } finally {
            result.finish()
        }
    }
}

class CounterWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, manager: AppWidgetManager, ids: IntArray) {
        shortWork { Controls.refresh(c.applicationContext) }
    }

    override fun onAppWidgetOptionsChanged(
        c: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        shortWork { Controls.refresh(c.applicationContext) }
    }

    override fun onReceive(c: Context, intent: Intent) {
        super.onReceive(c, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> shortWork { Controls.refresh(c.applicationContext) }
        }
    }
}

class TapReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return
        val day = LocalDate.now()
        shortWork {
            val inserted = (c.applicationContext as CounterApp).ledger.increment(id, day)
            // Always refresh every widget after commit (and clear stale actions if archived).
            Controls.refresh(c.applicationContext)
            if (inserted != null) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(c, "One unit recorded", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
