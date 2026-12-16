package vn.lobie.universemusic

import android.app.Application
import vn.lobie.universemusic.core.cache.CoilImageLoader
import vn.lobie.universemusic.core.managers.NotificationManager
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader

class Universe : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()

        NotificationManager.init(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return CoilImageLoader.get(context)
    }
}