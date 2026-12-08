package com.skray9403.spacetravellink.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.skray9403.spacetravellink.MainActivity
import com.skray9403.spacetravellink.R
import com.skray9403.spacetravellink.protocol.ConnectionStatus
import com.skray9403.spacetravellink.protocol.DeviceProfile
import com.skray9403.spacetravellink.protocol.DeviceUiState
import com.skray9403.spacetravellink.protocol.SpaceTravelRepository

/**
 * Purely event-driven Material 3 Home-Screen Battery Widget (updatePeriodMillis=0, zero polling).
 */
class SpaceTravelWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val state = SpaceTravelRepository.getInstance(context).state.value
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context, state))
        }
    }

    companion object {
        fun updateAllWidgets(context: Context, state: DeviceUiState) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val component = ComponentName(context, SpaceTravelWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val views = buildRemoteViews(context, state)
            for (id in ids) {
                manager.updateAppWidget(id, views)
            }
        }

        private fun buildRemoteViews(context: Context, state: DeviceUiState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_spacetravel)
            val isJbl = state.activeProfile == DeviceProfile.JBL_TUNE_520BT
            val connected = state.connectionStatus == ConnectionStatus.CONNECTED ||
                state.connectionStatus == ConnectionStatus.DEMO

            views.setTextViewText(
                R.id.widget_device_name,
                if (isJbl) "JBL Tune 520BT" else "Space Travel 2",
            )

            val badgeText = when {
                !connected -> "Disconnected"
                isJbl -> if (state.jblVoiceAwareLevel > 0) "VoiceAware" else "Connected"
                else -> state.ancMode.label
            }
            views.setTextViewText(R.id.widget_status_badge, badgeText)

            if (isJbl) {
                views.setViewVisibility(R.id.widget_earbuds_row, View.GONE)
                views.setViewVisibility(R.id.widget_headset_box, View.VISIBLE)
                val pct = state.battery.headsetPercent
                views.setTextViewText(R.id.widget_headset_pct, pct?.let { "$it%" } ?: "—")
                views.setProgressBar(R.id.widget_headset_bar, 100, pct ?: 0, false)
            } else {
                views.setViewVisibility(R.id.widget_earbuds_row, View.VISIBLE)
                views.setViewVisibility(R.id.widget_headset_box, View.GONE)
                val left = state.battery.leftPercent
                val right = state.battery.rightPercent
                views.setTextViewText(R.id.widget_left_pct, left?.let { "$it%" } ?: "—")
                views.setProgressBar(R.id.widget_left_bar, 100, left ?: 0, false)
                views.setTextViewText(R.id.widget_right_pct, right?.let { "$it%" } ?: "—")
                views.setProgressBar(R.id.widget_right_bar, 100, right ?: 0, false)
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                101,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            return views
        }
    }
}
