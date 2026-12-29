package com.secretwars.countdown

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews

/**
 * Native Android home-screen widget provider for Avengers: Secret Wars Countdown.
 *
 * Handles:
 * - Immediate calculation and rendering when placed or updated
 * - Responsive resizing (Compact / Standard / Expanded)
 * - Reboot, app update, date/time, and timezone changes
 * - Tap-to-refresh for exact second update
 */
class SecretWarsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
        WidgetUpdateScheduler.scheduleNextMinuteUpdate(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingleWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdateScheduler.scheduleNextMinuteUpdate(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdateScheduler.cancelUpdates(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TICK_UPDATE,
            ACTION_TAP_REFRESH,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, SecretWarsWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    updateAllWidgets(context, manager, ids)
                    val snapshot = CountdownCalculator.calculate()
                    if (!snapshot.isFinished) {
                        WidgetUpdateScheduler.scheduleNextMinuteUpdate(context)
                    } else {
                        WidgetUpdateScheduler.cancelUpdates(context)
                    }
                }
            }
        }
    }

    private fun updateAllWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = CountdownCalculator.calculate()
        for (appWidgetId in appWidgetIds) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            updateSingleWidget(context, appWidgetManager, appWidgetId, options, snapshot)
        }
    }

    private fun updateSingleWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        options: Bundle,
        snapshot: CountdownCalculator.CountdownSnapshot = CountdownCalculator.calculate()
    ) {
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)
            .coerceAtLeast(180)
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
            .coerceAtLeast(70)

        val sizeClass = WidgetSizeClass.fromDp(widthDp, heightDp)
        val dm = context.resources.displayMetrics

        // Render at high sharpness capped to stay safely within RemoteViews Binder transaction limits
        val targetWidthPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, widthDp.toFloat(), dm
        ).toInt().coerceIn(480, 1080)

        val targetHeightPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, heightDp.toFloat(), dm
        ).toInt().coerceIn(200, 560)

        val bitmap = WidgetRenderer.render(
            context = context,
            snapshot = snapshot,
            widthPx = targetWidthPx,
            heightPx = targetHeightPx,
            sizeClass = sizeClass
        )

        val views = RemoteViews(context.packageName, R.layout.widget_secret_wars)
        views.setImageViewBitmap(R.id.widget_image, bitmap)

        // Accessible content description for TalkBack
        val description = if (snapshot.isFinished) {
            "Avengers Secret Wars countdown: ${CountdownCalculator.FINISHED_MESSAGE}"
        } else {
            "Avengers Secret Wars countdown: ${snapshot.months} months, ${snapshot.days} days, " +
                "${snapshot.hours} hours, ${snapshot.minutes} minutes, ${snapshot.seconds} seconds remaining. " +
                "Tap to refresh."
        }
        views.setContentDescription(R.id.widget_image, description)

        // Tap widget to refresh immediately to the exact current second
        val refreshIntent = Intent(context, SecretWarsWidgetProvider::class.java).apply {
            action = ACTION_TAP_REFRESH
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val refreshPending = PendingIntent.getBroadcast(
            context,
            appWidgetId,
            refreshIntent,
            pendingFlags
        )
        views.setOnClickPendingIntent(R.id.widget_root, refreshPending)

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    companion object {
        const val ACTION_TICK_UPDATE = "com.secretwars.countdown.ACTION_TICK_UPDATE"
        const val ACTION_TAP_REFRESH = "com.secretwars.countdown.ACTION_TAP_REFRESH"
    }
}
