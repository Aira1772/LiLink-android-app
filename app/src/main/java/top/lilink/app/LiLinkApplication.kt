package top.lilink.app

import android.app.Application
import top.lilink.app.core.reminder.RevealNotifier
import top.lilink.app.core.reminder.RevealSyncScheduler

class LiLinkApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // The channel must exist before the first notification, and the periodic fallback must be
        // registered even if the launcher activity never runs in this process (boot, worker).
        RevealNotifier.ensureChannel(this)
        RevealSyncScheduler.ensureScheduled(this)
    }
}
