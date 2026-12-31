package com.xiaoxin.cike.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.xiaoxin.cike.MainActivity
import com.xiaoxin.cike.R

class CikeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val progress = sp.getString(KEY_PROGRESS, "0 / 40") ?: "0 / 40"
        val word = sp.getString(KEY_WORD, "serendipity") ?: "serendipity"
        val meaning = sp.getString(KEY_MEANING, "意外之喜 · 缘分") ?: "意外之喜 · 缘分"

        val pi = PendingIntent.getActivity(
            context, 2001,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_cike).apply {
                setTextViewText(R.id.widget_progress, progress)
                setTextViewText(R.id.widget_word, word)
                setTextViewText(R.id.widget_meaning, meaning)
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }

    companion object {
        private const val PREFS = "cike_widget_cache"
        private const val KEY_PROGRESS = "progress"
        private const val KEY_WORD = "word"
        private const val KEY_MEANING = "meaning"

        fun pushUpdate(context: Context, progressText: String, word: String, meaning: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PROGRESS, progressText)
                .putString(KEY_WORD, word)
                .putString(KEY_MEANING, meaning)
                .apply()
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, CikeWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, CikeWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
