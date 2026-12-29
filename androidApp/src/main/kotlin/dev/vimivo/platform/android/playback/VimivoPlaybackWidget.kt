@file:Suppress("MagicNumber", "TooGenericExceptionCaught")

package dev.vimivo.platform.android.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dev.vimivo.app.R
import java.util.concurrent.Executors

/**
 * Shared base for Vimivo's 4 Apple Liquid Glass Android home screen widgets:
 * 1. [VimivoPlaybackWidget] — 4x2 Cinema Now Playing card (artwork, glowing progress, timestamps, Shuffle/Prev/Play/Next/Repeat)
 * 2. [VimivoCompactWidget] — 4x1 Floating Liquid Glass pill (artwork, title/artist, mini progress, Play-Pause, Next)
 * 3. [VimivoQuickHubWidget] — 4x2 Media Hub & Quick Launch (Now Playing + Music/Videos/Playlists/Search frosted tiles)
 * 4. [VimivoSquareArtWidget] — 2x2 Full-Bleed Album Art tile with glass emblem & floating Play/Pause orb
 */
@Suppress("LongParameterList")
abstract class BaseVimivoWidget(
    private val layoutResId: Int,
    private val artworkCornerDp: Float = 14f,
    private val hasPrevious: Boolean = false,
    private val hasNext: Boolean = false,
    private val hasProgress: Boolean = false,
    private val hasTimeLabels: Boolean = false,
    private val hasShuffleRepeat: Boolean = false,
    private val hasQuickShortcuts: Boolean = false,
) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        connectAndRender(context, manager, appWidgetIds) { pendingResult.finish() }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in VimivoPlaybackWidget.widgetActions) {
            super.onReceive(context, intent)
            return
        }
        val pendingResult = goAsync()
        connect(context, onComplete = { pendingResult.finish() }) { controller ->
            when (intent.action) {
                VimivoPlaybackWidget.ACTION_PLAY_PAUSE -> if (controller.isPlaying) controller.pause() else controller.play()
                VimivoPlaybackWidget.ACTION_NEXT -> controller.seekToNextMediaItem()
                VimivoPlaybackWidget.ACTION_PREVIOUS -> controller.seekToPreviousMediaItem()
                VimivoPlaybackWidget.ACTION_SHUFFLE -> controller.shuffleModeEnabled = !controller.shuffleModeEnabled
                VimivoPlaybackWidget.ACTION_REPEAT -> {
                    controller.repeatMode = when (controller.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                }
            }
            VimivoPlaybackWidget.requestUpdateAll(context)
        }
    }

    private fun connectAndRender(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        onComplete: () -> Unit,
    ) {
        connect(context, onComplete = onComplete) { controller ->
            val media = controller.currentMediaItem
            val snapshot = WidgetSnapshot(
                title = media?.mediaMetadata?.title?.toString()
                    ?: context.getString(R.string.widget_nothing_playing),
                artist = media?.mediaMetadata?.artist?.toString()
                    ?: media?.mediaMetadata?.subtitle?.toString()
                    ?: context.getString(R.string.app_name),
                isPlaying = controller.isPlaying,
                position = controller.currentPosition,
                duration = controller.duration,
                shuffle = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
            )
            val artUri = media?.mediaMetadata?.artworkUri ?: media?.localConfiguration?.uri

            applyViews(context, manager, ids, snapshot, null)
            if (artUri != null) {
                artworkExecutor.execute {
                    val raw = runCatching {
                        VimivoNotificationBitmapLoader.loadArtworkBitmap(context, artUri)
                    }.getOrNull()
                    val rounded = raw?.let { cropRoundedBitmap(it, context, artworkCornerDp) }
                    if (rounded != null) {
                        applyViews(context, manager, ids, snapshot, rounded)
                    }
                }
            }
        }
    }

    private fun applyViews(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        snapshot: WidgetSnapshot,
        artwork: Bitmap?,
    ) {
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, layoutResId).apply {
                setTextViewText(R.id.widget_title, snapshot.title)
                setTextViewText(R.id.widget_artist, snapshot.artist)
                if (artwork != null) {
                    setImageViewBitmap(R.id.widget_artwork, artwork)
                } else {
                    setImageViewResource(R.id.widget_artwork, R.drawable.ic_launcher_foreground)
                }
                setImageViewResource(
                    R.id.widget_play_pause,
                    if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                )
                setContentDescription(
                    R.id.widget_play_pause,
                    context.getString(if (snapshot.isPlaying) R.string.pause else R.string.play),
                )
                setOnClickPendingIntent(
                    R.id.widget_play_pause,
                    actionIntent(context, this@BaseVimivoWidget::class.java, VimivoPlaybackWidget.ACTION_PLAY_PAUSE),
                )
                bindOptionalControls(context, snapshot)
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context))
            }
            manager.updateAppWidget(id, views)
        }
    }

    private fun RemoteViews.bindOptionalControls(context: Context, snapshot: WidgetSnapshot) {
        if (hasPrevious) {
            setOnClickPendingIntent(
                R.id.widget_previous,
                actionIntent(context, this@BaseVimivoWidget::class.java, VimivoPlaybackWidget.ACTION_PREVIOUS),
            )
        }
        if (hasNext) {
            setOnClickPendingIntent(
                R.id.widget_next,
                actionIntent(context, this@BaseVimivoWidget::class.java, VimivoPlaybackWidget.ACTION_NEXT),
            )
        }
        if (hasProgress) {
            setProgressBar(
                R.id.widget_progress,
                WIDGET_PROGRESS_MAX,
                widgetProgress(snapshot.position, snapshot.duration),
                false,
            )
        }
        if (hasTimeLabels) {
            setTextViewText(R.id.widget_time_elapsed, formatWidgetClock(snapshot.position))
            setTextViewText(
                R.id.widget_time_total,
                if (snapshot.duration > 0) formatWidgetClock(snapshot.duration) else "—",
            )
        }
        if (hasShuffleRepeat) {
            setImageViewResource(
                R.id.widget_shuffle,
                if (snapshot.shuffle) R.drawable.ic_widget_shuffle_active else R.drawable.ic_widget_shuffle,
            )
            setImageViewResource(
                R.id.widget_repeat,
                when (snapshot.repeatMode) {
                    Player.REPEAT_MODE_ONE -> R.drawable.ic_widget_repeat_one
                    Player.REPEAT_MODE_ALL -> R.drawable.ic_widget_repeat_active
                    else -> R.drawable.ic_widget_repeat
                },
            )
            setOnClickPendingIntent(
                R.id.widget_shuffle,
                actionIntent(context, this@BaseVimivoWidget::class.java, VimivoPlaybackWidget.ACTION_SHUFFLE),
            )
            setOnClickPendingIntent(
                R.id.widget_repeat,
                actionIntent(context, this@BaseVimivoWidget::class.java, VimivoPlaybackWidget.ACTION_REPEAT),
            )
        }
        if (hasQuickShortcuts) {
            setOnClickPendingIntent(R.id.widget_shortcut_music, routeIntent(context, ROUTE_MUSIC, 101))
            setOnClickPendingIntent(R.id.widget_shortcut_videos, routeIntent(context, ROUTE_VIDEOS, 102))
            setOnClickPendingIntent(R.id.widget_shortcut_playlists, routeIntent(context, ROUTE_PLAYLISTS, 103))
            setOnClickPendingIntent(R.id.widget_shortcut_search, routeIntent(context, ROUTE_SEARCH, 104))
        }
    }

    private fun connect(context: Context, onComplete: () -> Unit = {}, block: (MediaController) -> Unit) {
        val token = SessionToken(context, ComponentName(context, VimivoPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                try {
                    val controller = runCatching(future::get).getOrNull() ?: return@addListener
                    try {
                        block(controller)
                    } finally {
                        controller.release()
                    }
                } finally {
                    onComplete()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private data class WidgetSnapshot(
        val title: String,
        val artist: String,
        val isPlaying: Boolean,
        val position: Long,
        val duration: Long,
        val shuffle: Boolean,
        val repeatMode: Int,
    )

    companion object {
        private const val WIDGET_PROGRESS_MAX = 1_000
        private const val ART_TARGET_PX = 256
        const val EXTRA_WIDGET_ROUTE = "dev.vimivo.widget.ROUTE"
        const val ROUTE_MUSIC = "music"
        const val ROUTE_VIDEOS = "videos"
        const val ROUTE_PLAYLISTS = "playlists"
        const val ROUTE_SEARCH = "search"
        private val artworkExecutor = Executors.newSingleThreadExecutor()

        private fun actionIntent(context: Context, target: Class<out AppWidgetProvider>, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                (target.name + action).hashCode(),
                Intent(context, target).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        private fun launchIntent(context: Context): PendingIntent {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?: Intent(Intent.ACTION_MAIN).setPackage(context.packageName)
            return PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun routeIntent(context: Context, route: String, requestCode: Int): PendingIntent {
            val intent = (
                context.packageManager.getLaunchIntentForPackage(context.packageName)
                    ?: Intent(Intent.ACTION_MAIN).setPackage(context.packageName)
                ).apply {
                putExtra(EXTRA_WIDGET_ROUTE, route)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun cropRoundedBitmap(source: Bitmap, context: Context, cornerDp: Float): Bitmap {
            val size = minOf(source.width, source.height).coerceAtMost(ART_TARGET_PX).coerceAtLeast(64)
            val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val radiusPx = cornerDp * context.resources.displayMetrics.density
            val rectF = RectF(0f, 0f, size.toFloat(), size.toFloat())
            canvas.drawRoundRect(rectF, radiusPx, radiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

            val minSide = minOf(source.width, source.height)
            val left = (source.width - minSide) / 2
            val top = (source.height - minSide) / 2
            val srcRect = Rect(left, top, left + minSide, top + minSide)
            canvas.drawBitmap(source, srcRect, Rect(0, 0, size, size), paint)
            return output
        }
    }
}

/** 4x2 Cinema Now Playing Card Widget (Liquid Glass + 5-button transport + timestamps). */
class VimivoPlaybackWidget : BaseVimivoWidget(
    layoutResId = R.layout.widget_playback,
    artworkCornerDp = 14f,
    hasPrevious = true,
    hasNext = true,
    hasProgress = true,
    hasTimeLabels = true,
    hasShuffleRepeat = true,
) {
    companion object {
        const val ACTION_PLAY_PAUSE = "dev.vimivo.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "dev.vimivo.widget.NEXT"
        const val ACTION_PREVIOUS = "dev.vimivo.widget.PREVIOUS"
        const val ACTION_SHUFFLE = "dev.vimivo.widget.SHUFFLE"
        const val ACTION_REPEAT = "dev.vimivo.widget.REPEAT"
        val widgetActions = setOf(ACTION_PLAY_PAUSE, ACTION_NEXT, ACTION_PREVIOUS, ACTION_SHUFFLE, ACTION_REPEAT)

        private val allWidgetClasses: List<Class<out AppWidgetProvider>> = listOf(
            VimivoPlaybackWidget::class.java,
            VimivoCompactWidget::class.java,
            VimivoQuickHubWidget::class.java,
            VimivoSquareArtWidget::class.java,
        )

        fun requestUpdate(context: Context) = requestUpdateAll(context)

        fun requestUpdateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            allWidgetClasses.forEach { clazz ->
                val ids = manager.getAppWidgetIds(ComponentName(context, clazz))
                if (ids.isNotEmpty()) {
                    context.sendBroadcast(
                        Intent(context, clazz)
                            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                    )
                }
            }
        }
    }
}

/** 4x1 Compact Liquid Glass Pill Widget. */
class VimivoCompactWidget : BaseVimivoWidget(
    layoutResId = R.layout.widget_compact,
    artworkCornerDp = 22f,
    hasNext = true,
    hasProgress = true,
)

/** 4x2 Media Hub & Quick Launch Widget (Now Playing + Music/Videos/Playlists/Search). */
class VimivoQuickHubWidget : BaseVimivoWidget(
    layoutResId = R.layout.widget_quick_hub,
    artworkCornerDp = 14f,
    hasNext = true,
    hasQuickShortcuts = true,
)

/** 2x2 Square Album Art Tile Widget. */
class VimivoSquareArtWidget : BaseVimivoWidget(
    layoutResId = R.layout.widget_square_art,
    artworkCornerDp = 26f,
)

internal fun widgetProgress(positionMillis: Long, durationMillis: Long): Int {
    if (positionMillis <= 0 || durationMillis <= 0) return 0
    return ((positionMillis.coerceAtMost(durationMillis) * 1_000L) / durationMillis).toInt()
}

internal fun formatWidgetClock(millis: Long): String {
    val total = (millis.coerceAtLeast(0L) / 1_000L).toInt()
    val hours = total / 3_600
    val minutes = (total % 3_600) / 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}
