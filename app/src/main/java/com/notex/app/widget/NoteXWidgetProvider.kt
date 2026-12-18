package com.notex.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.notex.app.MainActivity
import com.notex.app.NoteXApplication
import com.notex.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NoteXWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, NoteXWidgetProvider::class.java))
            updateAll(context, mgr, ids)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.notex.app.ACTION_WIDGET_REFRESH"

        fun notifyRefresh(context: Context) {
            context.sendBroadcast(Intent(context, NoteXWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            })
        }

        private fun updateAll(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                val app = context.applicationContext as NoteXApplication
                val notes = app.database.noteDao().getAllOnce()
                    .filter { it.deletedAt == null && !it.hidden }
                    .sortedWith(compareByDescending<com.notex.app.data.NoteEntity> { it.pinned }.thenByDescending { it.updatedAt })
                    .take(3)
                val pendingTasks = app.database.taskDao().getAllOnce()
                    .filter { it.deletedAt == null && !it.done }
                    .take(2)

                val lines = mutableListOf<String>()
                notes.forEach { n ->
                    val prefix = if (n.pinned) "📌 " else "• "
                    lines.add(prefix + (n.title.ifBlank { n.plainTextPreview.ifBlank { "Untitled" } }))
                }
                pendingTasks.forEach { t ->
                    lines.add("☐ ${t.title}")
                }
                val summary = if (lines.isEmpty()) "Tap + Note or + Task to capture instantly" else lines.joinToString("\n")

                val newNoteIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("quick_action", "new_note")
                }
                val newTaskIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("quick_action", "new_task")
                }
                val openAppIntent = Intent(context, MainActivity::class.java)

                val piNote = PendingIntent.getActivity(context, 101, newNoteIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val piTask = PendingIntent.getActivity(context, 102, newTaskIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val piApp = PendingIntent.getActivity(context, 103, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

                for (id in ids) {
                    val views = RemoteViews(context.packageName, R.layout.widget_notex).apply {
                        setTextViewText(R.id.widget_summary, summary)
                        setOnClickPendingIntent(R.id.widget_btn_new_note, piNote)
                        setOnClickPendingIntent(R.id.widget_btn_new_task, piTask)
                        setOnClickPendingIntent(R.id.widget_summary, piApp)
                    }
                    mgr.updateAppWidget(id, views)
                }
            }
        }
    }
}
