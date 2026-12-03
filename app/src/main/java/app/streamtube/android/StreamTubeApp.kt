package app.streamtube.android

import android.app.Application
import app.streamtube.android.data.AppContainer

class StreamTubeApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
