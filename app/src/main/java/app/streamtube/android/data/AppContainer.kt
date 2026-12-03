@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.streamtube.android.data

import android.content.Context
import androidx.media3.common.util.UnstableApi
import app.streamtube.android.player.PlayerController
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloader = NewPipeDownloader(okHttp)

    init {
        NewPipe.init(downloader)
    }

    val innerTube = InnerTubeClient(okHttp)
    val rss = RssClient(okHttp)
    val repository = YouTubeRepository(innerTube, rss)
    val sponsorBlock = SponsorBlockClient(okHttp)
    val deArrow = DeArrowClient(okHttp)
    val ryd = RydClient(okHttp)
    val googleAuth = GoogleAuthManager(appContext)
    val accountClient = YouTubeAccountClient(okHttp)
    val localStore = LocalStore(appContext)
    val settingsStore = SettingsStore(appContext)
    val player = PlayerController(appContext)
}
