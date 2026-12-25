package com.ahhhhhchiu.craftcompanion.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.ahhhhhchiu.craftcompanion.R
import com.ahhhhhchiu.craftcompanion.data.local.SettingsStore
import com.ahhhhhchiu.craftcompanion.ui.capture.QuickCaptureActivity
import com.ahhhhhchiu.craftcompanion.ui.theme.AppIconManager

class QuickCaptureWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateWidget(context, appWidgetManager, appWidgetId, null)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        optionsOverride: Bundle?
    ) {
        val pendingIntent = buildLaunchPendingIntent(context, appWidgetId)

        val remoteViews = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val viewMapping = mapOf(
                SizeF(56f, 56f) to createViews(context, R.layout.widget_quick_capture_compact, pendingIntent),
                SizeF(130f, 56f) to createViews(context, R.layout.widget_quick_capture_bar, pendingIntent),
                SizeF(250f, 56f) to createViews(context, R.layout.widget_quick_capture_wide, pendingIntent),
                SizeF(130f, 130f) to createViews(context, R.layout.widget_quick_capture_square, pendingIntent)
            )
            RemoteViews(viewMapping)
        } else {
            val options = optionsOverride ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 140)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
            val layoutRes = when {
                minWidthDp < COMPACT_WIDTH_THRESHOLD_DP -> R.layout.widget_quick_capture_compact
                minHeightDp >= SQUARE_HEIGHT_THRESHOLD_DP -> R.layout.widget_quick_capture_square
                minWidthDp >= WIDE_WIDTH_THRESHOLD_DP -> R.layout.widget_quick_capture_wide
                else -> R.layout.widget_quick_capture_bar
            }
            createViews(context, layoutRes, pendingIntent)
        }

        appWidgetManager.updateAppWidget(appWidgetId, remoteViews)
    }

    private fun buildLaunchPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, QuickCaptureActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NO_ANIMATION
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createViews(
        context: Context,
        layoutRes: Int,
        pendingIntent: PendingIntent
    ): RemoteViews {
        val spec = AppIconManager.specFor(SettingsStore.getWidgetLogoStyle(context))
        return RemoteViews(context.packageName, layoutRes).apply {
            setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            setImageViewResource(R.id.widget_brand_mark, spec.widgetMarkRes)
            when (layoutRes) {
                R.layout.widget_quick_capture_wide -> {
                    setImageViewResource(R.id.widget_brand_watermark, spec.watermarkWideRes)
                }
                R.layout.widget_quick_capture_square -> {
                    setImageViewResource(R.id.widget_brand_watermark, spec.watermarkCardRes)
                }
            }
        }
    }

    companion object {
        private const val COMPACT_WIDTH_THRESHOLD_DP = 105
        private const val SQUARE_HEIGHT_THRESHOLD_DP = 110
        private const val WIDE_WIDTH_THRESHOLD_DP = 240

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, QuickCaptureWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val intent = Intent(context, QuickCaptureWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}
