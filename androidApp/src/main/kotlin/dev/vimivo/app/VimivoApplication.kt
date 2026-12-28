package dev.vimivo.app

import android.app.Application
import android.content.ComponentCallbacks2
import dev.vimivo.platform.android.di.androidModule
import dev.vimivo.platform.android.library.AndroidThumbnailRepository
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class VimivoApplication : Application() {
    private val thumbnails by inject<AndroidThumbnailRepository>()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) thumbnails.clear()
    }

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@VimivoApplication)
            modules(androidModule)
        }
    }
}
