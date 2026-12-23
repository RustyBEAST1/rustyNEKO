package com.rustyneko.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

abstract class BaseRustyNekoWidgetProvider(
    private val kind: WidgetKind,
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for (widgetId in appWidgetIds) {
                    runCatching {
                        WidgetUpdateHelper.updateWidget(context, appWidgetManager, widgetId, kind)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class WatchingWidgetProvider : BaseRustyNekoWidgetProvider(WidgetKind.WATCHING)

class EpisodeProgressWidgetProvider : BaseRustyNekoWidgetProvider(WidgetKind.EPISODE_PROGRESS)

class NextAiringWidgetProvider : BaseRustyNekoWidgetProvider(WidgetKind.NEXT_AIRING)

class PosterWidgetProvider : BaseRustyNekoWidgetProvider(WidgetKind.ROTATING_POSTER)
