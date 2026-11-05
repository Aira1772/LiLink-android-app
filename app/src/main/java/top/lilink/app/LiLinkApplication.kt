package top.lilink.app

import android.app.Application

class LiLinkApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
