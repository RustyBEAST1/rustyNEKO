package com.rustyneko.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.widget.RemoteViews
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.rustyneko.app.MainActivity
import com.rustyneko.app.R
import com.rustyneko.app.data.artwork.BetterPosterRepository
import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.data.local.dao.AiringScheduleDao
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.domain.model.TrackingStatus
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class WidgetKind {
    WATCHING,
    EPISODE_PROGRESS,
    NEXT_AIRING,
    ROTATING_POSTER,
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun libraryDao(): LibraryDao
    fun animeDao(): AnimeDao
    fun airingScheduleDao(): AiringScheduleDao
    fun betterPosterRepository(): BetterPosterRepository
}

object WidgetUpdateHelper {

    const val EXTRA_ANIME_ID = "extra_widget_anime_id"

    suspend fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        kind: WidgetKind,
    ) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        val libraryDao = entryPoint.libraryDao()
        val animeDao = entryPoint.animeDao()
        val airingDao = entryPoint.airingScheduleDao()
        val posterRepo = entryPoint.betterPosterRepository()

        val allEntries = libraryDao.getAll()
        val watching = allEntries
            .filter { it.status == TrackingStatus.WATCHING }
            .sortedByDescending { it.updatedAt }

        val views = RemoteViews(context.packageName, R.layout.widget_anime_card)

        when (kind) {
            WidgetKind.WATCHING -> {
                val entry = watching.firstOrNull() ?: allEntries.maxByOrNull { it.updatedAt }
                val anime = entry?.let { animeDao.getById(it.animeId) }
                if (entry != null && anime != null) {
                    val total = entry.totalEpisodes ?: anime.episodeCount
                    val epLabel = if (total != null && total > 0) {
                        "Episode ${entry.currentEpisode} / $total"
                    } else {
                        "Episode ${entry.currentEpisode}"
                    }
                    bindAnimeCard(
                        context = context,
                        views = views,
                        appWidgetId = appWidgetId,
                        badge = "CURRENTLY WATCHING",
                        title = anime.title,
                        subtitle = epLabel,
                        anime = anime,
                        posterRepo = posterRepo,
                        progressPercent = null,
                    )
                } else {
                    bindEmpty(context, views, appWidgetId, "CURRENTLY WATCHING", "No active anime yet")
                }
            }

            WidgetKind.EPISODE_PROGRESS -> {
                val entry = watching.firstOrNull() ?: allEntries.maxByOrNull { it.updatedAt }
                val anime = entry?.let { animeDao.getById(it.animeId) }
                if (entry != null && anime != null) {
                    val total = (entry.totalEpisodes ?: anime.episodeCount)?.takeIf { it > 0 }
                    val percent = if (total != null) {
                        ((entry.currentEpisode.toFloat() / total.toFloat()) * 100f).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    val totalWatched = allEntries.sumOf { it.currentEpisode.coerceAtLeast(0) }
                    val subtitle = if (total != null) {
                        "Ep ${entry.currentEpisode}/$total ($percent%) • $totalWatched total eps"
                    } else {
                        "Ep ${entry.currentEpisode} • $totalWatched total eps"
                    }
                    bindAnimeCard(
                        context = context,
                        views = views,
                        appWidgetId = appWidgetId,
                        badge = "EPISODE PROGRESS",
                        title = anime.title,
                        subtitle = subtitle,
                        anime = anime,
                        posterRepo = posterRepo,
                        progressPercent = if (total != null) percent else null,
                    )
                } else {
                    bindEmpty(context, views, appWidgetId, "EPISODE PROGRESS", "Track an anime to see progress")
                }
            }

            WidgetKind.NEXT_AIRING -> {
                val nowSec = System.currentTimeMillis() / 1000L
                val upcoming = airingDao.getRange(nowSec, nowSec + 7L * 24L * 3600L)
                val watchingAnimeIds = watching.map { it.animeId }.toSet()
                val next = upcoming.firstOrNull { it.animeId in watchingAnimeIds } ?: upcoming.firstOrNull()
                if (next != null) {
                    val localAnime = animeDao.getById(next.animeId)
                    val timeLabel = DateTimeFormatter.ofPattern("EEE HH:mm")
                        .withZone(ZoneId.systemDefault())
                        .format(Instant.ofEpochSecond(next.airingAt))
                    val title = localAnime?.title ?: "Anime #${next.animeId}"
                    bindAnimeCard(
                        context = context,
                        views = views,
                        appWidgetId = appWidgetId,
                        badge = "NEXT AIRING",
                        title = title,
                        subtitle = "Ep ${next.episode} • $timeLabel",
                        anime = localAnime,
                        posterRepo = posterRepo,
                        progressPercent = null,
                    )
                } else {
                    bindEmpty(context, views, appWidgetId, "NEXT AIRING", "Open Calendar to refresh schedule")
                }
            }

            WidgetKind.ROTATING_POSTER -> {
                val pool = (watching + allEntries.filter { it.isFavourite } + allEntries)
                    .distinctBy { it.animeId }
                if (pool.isNotEmpty()) {
                    val index = ((System.currentTimeMillis() / 1_800_000L) + appWidgetId).toInt().mod(pool.size)
                    val entry = pool[index]
                    val anime = animeDao.getById(entry.animeId)
                    if (anime != null) {
                        bindAnimeCard(
                            context = context,
                            views = views,
                            appWidgetId = appWidgetId,
                            badge = "SPOTLIGHT",
                            title = anime.title,
                            subtitle = anime.genres.take(2).joinToString(" • ").ifBlank { entry.status.name },
                            anime = anime,
                            posterRepo = posterRepo,
                            progressPercent = null,
                        )
                    } else {
                        bindEmpty(context, views, appWidgetId, "SPOTLIGHT", "Add anime to your library")
                    }
                } else {
                    bindEmpty(context, views, appWidgetId, "SPOTLIGHT", "Add anime to your library")
                }
            }
        }

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private suspend fun bindAnimeCard(
        context: Context,
        views: RemoteViews,
        appWidgetId: Int,
        badge: String,
        title: String,
        subtitle: String,
        anime: AnimeEntity?,
        posterRepo: BetterPosterRepository,
        progressPercent: Int?,
    ) {
        views.setTextViewText(R.id.widget_badge, badge)
        views.setTextViewText(R.id.widget_title, title)
        views.setTextViewText(R.id.widget_subtitle, subtitle)

        if (progressPercent != null) {
            views.setViewVisibility(R.id.widget_progress, View.VISIBLE)
            views.setProgressBar(R.id.widget_progress, 100, progressPercent, false)
        } else {
            views.setViewVisibility(R.id.widget_progress, View.GONE)
        }

        val bitmap = if (anime != null) {
            loadBetterPosterBitmap(context, anime.id, posterRepo) ?: createTitlePlaceholderBitmap(title)
        } else {
            createTitlePlaceholderBitmap(title)
        }
        views.setImageViewBitmap(R.id.widget_poster, bitmap)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (anime != null) {
                putExtra(EXTRA_ANIME_ID, anime.id)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
    }

    private fun bindEmpty(
        context: Context,
        views: RemoteViews,
        appWidgetId: Int,
        badge: String,
        message: String,
    ) {
        views.setTextViewText(R.id.widget_badge, badge)
        views.setTextViewText(R.id.widget_title, "rustyNEKO")
        views.setTextViewText(R.id.widget_subtitle, message)
        views.setViewVisibility(R.id.widget_progress, View.GONE)
        views.setImageViewBitmap(R.id.widget_poster, createTitlePlaceholderBitmap("rustyNEKO"))

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
    }

    private suspend fun loadBetterPosterBitmap(
        context: Context,
        animeId: Long,
        posterRepo: BetterPosterRepository,
    ): Bitmap? {
        val resolution = runCatching { posterRepo.resolvePosterById(animeId) }.getOrNull() ?: return null
        val url = BetterPosterUrl.sanitized(resolution.posterUrl) ?: return null
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(192, 276)
            .allowHardware(false)
            .build()
        val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
        val drawable = (result as? SuccessResult)?.drawable
        return (drawable as? BitmapDrawable)?.bitmap
    }

    internal fun createTitlePlaceholderBitmap(title: String): Bitmap {
        val width = 192
        val height = 276
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                width.toFloat(),
                height.toFloat(),
                intArrayOf(0xFF1E222D.toInt(), 0xFF12141B.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 20f, 20f, bgPaint)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEAECEF.toInt()
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val safeTitle = title.ifBlank { "rustyNEKO" }
        val layout = StaticLayout.Builder
            .obtain(safeTitle, 0, safeTitle.length, textPaint, width - 28)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(4)
            .build()

        canvas.save()
        val dy = ((height - layout.height) / 2f).coerceAtLeast(16f)
        canvas.translate(14f, dy)
        layout.draw(canvas)
        canvas.restore()

        return bitmap
    }
}
