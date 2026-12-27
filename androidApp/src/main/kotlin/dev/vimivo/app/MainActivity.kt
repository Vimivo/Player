@file:Suppress("ImportOrdering")

package dev.vimivo.app

import android.os.Bundle
import android.os.Build
import android.app.PictureInPictureParams
import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dev.vimivo.platform.android.library.ui.ExternalOpenRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.vimivo.platform.android.library.AndroidThumbnailRepository
import dev.vimivo.platform.android.library.MediaPermissionPolicy
import dev.vimivo.platform.android.library.ui.VimivoAndroidApp
import dev.vimivo.platform.android.playback.PlaybackController
import dev.vimivo.platform.android.library.LibraryViewModel
import dev.vimivo.platform.android.library.externalAudioQuery
import dev.vimivo.domain.repository.MediaRepository
import dev.vimivo.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val playbackController: PlaybackController by inject()
    private val mediaRepository: MediaRepository by inject()
    private val settingsRepository: SettingsRepository by inject()
    private val thumbnailRepository: AndroidThumbnailRepository by inject()
    private val permissionPolicy: MediaPermissionPolicy by inject()
    private val libraryViewModel: LibraryViewModel by viewModel()
    private val folderSiblings by lazy { AndroidFolderSiblings(applicationContext) }
    private var videoPlayerActive = false
    private var videoPlaying = false
    private var videoAspectRatio: Rational = Rational(16, 9)
    private var externalOpen by mutableStateOf<ExternalOpenRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VimivoAndroidApp(
                playbackController,
                thumbnailRepository,
                permissionPolicy,
                onVideoPlayerState = { active, playing ->
                    videoPlayerActive = active
                    videoPlaying = playing
                    updatePictureInPictureParams()
                },
                enterPictureInPicture = ::enterVideoPictureInPicture,
                externalOpen = externalOpen,
            )
        }
        // A recreated activity must not replay the file it was originally launched with.
        if (savedInstanceState == null) handleExternalIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        // The private vault never stays open while the app is out of sight.
        libraryViewModel.lockVault()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
    }

    private fun handleExternalIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> openExternalMedia(intent)
            MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH -> playFromSearch(intent)
        }
    }

    private fun playFromSearch(intent: Intent) {
        lifecycleScope.launch {
            val query = externalAudioQuery(
                intent.getStringExtra(SearchManager.QUERY).orEmpty(),
                settingsRepository.settings.first().hiddenFolders,
            )
            mediaRepository.page(query).fold(
                onSuccess = { page ->
                    if (page.items.isEmpty()) {
                        Toast.makeText(this@MainActivity, R.string.no_matching_songs, Toast.LENGTH_SHORT).show()
                    } else {
                        playbackController.playQueue(page.items)
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Could not search the local library", error)
                    Toast.makeText(this@MainActivity, R.string.media_search_unavailable, Toast.LENGTH_SHORT).show()
                },
            )
        }
    }

    private fun openExternalMedia(intent: Intent?) {
        val data = intent?.data ?: return
        lifecycleScope.launch {
            val displayName = withContext(Dispatchers.IO) { displayName(data) }
            val mimeType = intent.type ?: contentResolver.getType(data)
            val request = ExternalMediaRequest.parse(intent.action, data.toString(), mimeType, displayName)
                ?: return@launch
            // Like desktop: the opened file, then the rest of its folder ("Up Next"), in natural order.
            val queue = withContext(Dispatchers.IO) { folderSiblings.queueFor(request.media) }
            playbackController.playQueue(queue.items, queue.startIndex)
            externalOpen = ExternalOpenRequest(System.nanoTime(), request.media.kind)
        }
    }

    private fun displayName(uri: Uri): String? = if (uri.scheme != "content") {
        uri.lastPathSegment
    } else {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.onFailure { error -> Log.w(TAG, "Could not read the opened file's name", error) }.getOrNull()
    }

    override fun onUserLeaveHint() {
        if (videoPlayerActive && videoPlaying) enterVideoPictureInPicture()
        super.onUserLeaveHint()
    }

    private fun buildPictureInPictureParams(): PictureInPictureParams {
        val videoSize = playbackController.controller.value?.videoSize
        if (videoSize != null && videoSize.width > 0 && videoSize.height > 0) {
            val ratio = videoSize.width.toFloat() / videoSize.height.toFloat()
            // Android PiP requires aspect ratio between 1:2.39 and 2.39:1.
            videoAspectRatio = if (ratio in 0.42f..2.39f) {
                Rational(videoSize.width, videoSize.height)
            } else {
                Rational(16, 9)
            }
        }
        val builder = PictureInPictureParams.Builder().setAspectRatio(videoAspectRatio)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(videoPlayerActive && videoPlaying)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updatePictureInPictureParams() {
        if (!packageManager.hasSystemFeature("android.software.picture_in_picture")) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { setPictureInPictureParams(buildPictureInPictureParams()) }
        }
    }

    private fun enterVideoPictureInPicture() {
        if (!packageManager.hasSystemFeature("android.software.picture_in_picture")) return
        enterPictureInPictureMode(buildPictureInPictureParams())
    }

    private companion object {
        const val TAG = "VimivoMainActivity"
    }
}
