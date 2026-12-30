package br.com.meufinanceiro

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

class FinanceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, manager, it) }
    }

    companion object {
        const val PREFS = "finance_widget_data"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, FinanceWidgetProvider::class.java))
            ids.forEach { updateWidget(context, manager, it) }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val data = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.widget_finance)
            val mode = data.getString("widget_mode_label", "Necessário por dia").orEmpty()
            val isProgress = mode == "Progresso da meta"
            views.setTextViewText(R.id.widget_mode, mode.uppercase())
            views.setTextViewText(R.id.widget_goal_name, data.getString("widget_goal_name", "Nenhuma meta"))
            views.setTextViewText(R.id.widget_goal_value, data.getString("widget_goal_value", "Escolha uma meta no aplicativo"))
            views.setViewVisibility(R.id.widget_goal_bar, if (isProgress) View.VISIBLE else View.GONE)
            views.setProgressBar(R.id.widget_goal_bar, 100, data.getInt("widget_goal_percent", 0).coerceIn(0, 100), false)

            val launch = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(context, widgetId, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
