package app.streamtube.android.ui.settings

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.streamtube.android.R
import app.streamtube.android.data.YouTubeCookies
import kotlinx.coroutines.delay

/**
 * In-app sign-in for YouTube.
 *
 * Opens the normal Google sign-in page in a WebView. When the user is done, the WebView's cookie
 * jar (which also holds the HttpOnly `SID`/`SAPISID` pair a browser page can never read from
 * JavaScript) is copied into [YouTubeCookieStore], so playback requests carry the account instead
 * of guest traffic.
 */
@Composable
fun YouTubeLoginDialog(
    saveCookies: (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var signedIn by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(signedIn) {
        if (signedIn) {
            delay(900)
            onDismiss()
        }
    }

    fun collect(): Boolean {
        val collected = readYouTubeCookies() ?: return false
        if (!saveCookies(collected)) return false
        failed = false
        signedIn = true
        return true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.youtube_login_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { if (!signedIn) collect() },
                        enabled = !signedIn,
                    ) {
                        Text(stringResource(R.string.youtube_login_finish))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }

                Text(
                    text = stringResource(
                        when {
                            signedIn -> R.string.youtube_login_success
                            failed -> R.string.youtube_login_failed
                            else -> R.string.youtube_login_waiting
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )

                if (loading && !signedIn) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                Box(modifier = Modifier.weight(1f)) {
                    SignInWebView(
                        onLoadingChanged = { loading = it },
                        onPageLoaded = {
                            if (!signedIn) collect()
                        },
                    )
                }
            }
        }
    }
}

/** Simple ad-blocking JavaScript for YouTube sign-in page. */
private const val AD_BLOCKING_JS =
    """
        (function() {
            // Hide Google sidebar ads
            const selectors = [
                '.gads',
                '[data-google-query-id]',
                '.sponsored',
                '#categories',
                'ins.adsbygoogle',
                '.html5-ads',
                'div[id^="google_"]',
                'div[class*="ads"]'
            ];
            selectors.forEach(sel => {
                const elements = document.querySelectorAll(sel);
                elements.forEach(el => {
                    el.style.display = 'none';
                    el.style.visibility = 'hidden';
                });
            });
            // Hide YouTube sidebar recommendations that look like ads
            const recSelectors = [
                '.ytd-compact-video-renderer',
                '.ytd-rich-item-renderer'
            ];
            recSelectors.forEach(sel => {
                const elements = document.querySelectorAll(sel);
                elements.forEach(el => {
                    el.style.display = 'none';
                });
            });
        })();
    """;

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SignInWebView(
    onLoadingChanged: (Boolean) -> Unit,
    onPageLoaded: () -> Unit,
) {
    val currentOnLoading by rememberUpdatedState(onLoadingChanged)
    val currentOnPageLoaded by rememberUpdatedState(onPageLoaded)
    var webView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                loadUrl("about:blank")
                stopLoading()
                destroy()
            }
            webView = null
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply web@ {
                val webSettings = settings
                webSettings.javaScriptEnabled = true
                webSettings.domStorageEnabled = true
                webSettings.databaseEnabled = true
                // Google refuses to render sign-in for the "wv" WebView user agent in some
                // regions. Presenting the installed Chrome version without that marker keeps
                // the session usable without changing the browser engine.
                webSettings.userAgentString = webSettings.userAgentString
                    .orEmpty()
                    .replace("; wv", "")
                    .replace(" Version/4.0", "")

                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(this@web, true)
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        currentOnLoading(newProgress < 100)
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        currentOnLoading(false)
                        if (url?.startsWith("http") == true) {
                            // Cookie writes can land a moment after the page reports finished.
                            view.postDelayed({ currentOnPageLoaded() }, 600)
                            // Inject ad-blocking script after page load
                            webView?.loadUrl("javascript:$AD_BLOCKING_JS")
                        }
                    }
                }

                loadUrl(SIGN_IN_URL)
                webView = this
            }
        },
        update = { webView = it },
    )
}

/** Merges the YouTube cookies of the WebView jar, including HttpOnly ones. */
private fun readYouTubeCookies(): String? {
    val manager = CookieManager.getInstance()
    val merged = LinkedHashMap<String, String>()
    for (url in COOKIE_URLS) {
        val raw = manager.getCookie(url) ?: continue
        raw.split(';').forEach { part ->
            val index = part.indexOf('=')
            if (index <= 0) return@forEach
            val name = part.substring(0, index).trim()
            val value = part.substring(index + 1).trim()
            if (name.isNotEmpty() && value.isNotEmpty()) merged.putIfAbsent(name, value)
        }
    }
    if (merged.isEmpty()) return null
    val cookies = merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    CookieManager.getInstance().flush()
    return cookies.takeIf { YouTubeCookies.sapisidHash(it) != null }
}

private const val SIGN_IN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube" +
        "&continue=https%3A%2F%2Fwww.youtube.com%2F"

private val COOKIE_URLS = listOf("https://www.youtube.com", "https://m.youtube.com")
