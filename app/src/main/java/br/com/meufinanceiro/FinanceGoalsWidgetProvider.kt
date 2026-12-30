package br.com.meufinanceiro

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray

class FinanceGoalsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) {
        updateWidget(context, manager, appWidgetId)
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, FinanceGoalsWidgetProvider::class.java))
            ids.forEach { updateWidget(context, manager, it) }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val data = context.getSharedPreferences(FinanceWidgetProvider.PREFS, Context.MODE_PRIVATE)
            val options = manager.getAppWidgetOptions(widgetId)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110)
            val layout = if (minWidth >= 220) R.layout.widget_goals_wide else R.layout.widget_goals_compact
            val views = RemoteViews(context.packageName, layout)
            val raw = data.getString("progress_goals", "[]").orEmpty()
            val goals = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
            for (index in 0 until 4) {
                val prefix = "goal_item_${index + 1}"
                val itemId = context.resources.getIdentifier(prefix, "id", context.packageName)
                val nameId = context.resources.getIdentifier("goal_name_${index + 1}", "id", context.packageName)
                val percentId = context.resources.getIdentifier("goal_percent_${index + 1}", "id", context.packageName)
                val barId = context.resources.getIdentifier("goal_bar_${index + 1}", "id", context.packageName)
                if (itemId == 0 || nameId == 0 || percentId == 0 || barId == 0) continue
                if (index < goals.length()) {
                    val goal = goals.optJSONObject(index)
                    val emoji = goal?.optString("emoji").orEmpty()
                    val title = goal?.optString("title").orEmpty()
                    val saved = goal?.optString("saved").orEmpty()
                    val target = goal?.optString("target").orEmpty()
                    val percent = (goal?.optInt("percent", 0) ?: 0).coerceIn(0, 100)
                    views.setViewVisibility(itemId, android.view.View.VISIBLE)
                    views.setTextViewText(nameId, (emoji + " " + title).trim())
                    views.setTextViewText(percentId, "$percent% concluído")
                    views.setProgressBar(barId, 100, percent, false)
                } else {
                    views.setViewVisibility(itemId, android.view.View.INVISIBLE)
                }
            }
            if (goals.length() == 0) {
                val itemId = context.resources.getIdentifier("goal_item_1", "id", context.packageName)
                val nameId = context.resources.getIdentifier("goal_name_1", "id", context.packageName)
                val percentId = context.resources.getIdentifier("goal_percent_1", "id", context.packageName)
                val barId = context.resources.getIdentifier("goal_bar_1", "id", context.packageName)
                views.setViewVisibility(itemId, android.view.View.VISIBLE)
                views.setTextViewText(nameId, "Crie uma meta")
                views.setTextViewText(percentId, "no aplicativo")
                views.setProgressBar(barId, 100, 0, false)
            }
            val launch = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(context, 2000 + widgetId, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_goals_root, pending)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
