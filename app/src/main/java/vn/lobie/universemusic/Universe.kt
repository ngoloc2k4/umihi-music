package vn.lobie.universemusic

import android.app.Application
import vn.lobie.universemusic.core.DiagnosticLog
import vn.lobie.universemusic.core.DiagnosticLogServer
import vn.lobie.universemusic.core.cache.CoilImageLoader
import vn.lobie.universemusic.core.managers.NotificationManager
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader

class Universe : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()

        DiagnosticLog.initialize(this)
        DiagnosticLogServer.initialize(this)
        NotificationManager.init(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return CoilImageLoader.get(context)
    }
}