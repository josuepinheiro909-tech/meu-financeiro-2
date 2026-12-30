package br.com.meufinanceiro

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
            views.setTextViewText(R.id.widget_balance, data.getString("balance", "R$ 0,00"))
            views.setTextViewText(R.id.widget_income, data.getString("income", "R$ 0,00"))
            views.setTextViewText(R.id.widget_expenses, data.getString("expenses", "R$ 0,00"))
            views.setTextViewText(R.id.widget_goal_name, data.getString("goal_name", "Nenhuma meta"))
            views.setTextViewText(R.id.widget_goal_progress, data.getString("goal_progress", "Crie uma meta no aplicativo"))
            views.setProgressBar(R.id.widget_goal_bar, 100, data.getInt("goal_percent", 0).coerceIn(0, 100), false)

            val launch = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context, widgetId, launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
