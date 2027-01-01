package ch.cluf.armarium

import android.app.Application

class ArmariumApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.get(this)
    }
}
