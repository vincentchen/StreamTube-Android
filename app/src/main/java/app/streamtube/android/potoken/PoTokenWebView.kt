package app.streamtube.android.potoken

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap

/**
 * Runs YouTube's BotGuard VM in an offscreen WebView and uses the resulting integrity token to
 * mint poTokens. Ported from NewPipe's `PoTokenWebView.kt` (GPL-3.0-or-later), rewritten with
 * coroutines and OkHttp.
 */
@SuppressLint("SetJavaScriptEnabled")
class PoTokenWebView private constructor(
    context: Context,
    private val http: OkHttpClient,
    private val ready: CompletableDeferred<PoTokenWebView>,
) : PoTokenGenerator {

    private val webView = WebView(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val pendingTokens = ConcurrentHashMap<String, CompletableDeferred<String>>()

    @Volatile
    private var expiresAtMillis: Long = 0L

    @Volatile
    private var closed = false

    init {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        // minSdk is 26, so the platform setting is always available.
        @Suppress("DEPRECATION")
        settings.safeBrowsingEnabled = false
        settings.userAgentString = USER_AGENT
        // The page only contains JavaScript, every HTTP request is made through OkHttp.
        settings.blockNetworkLoads = true

        webView.addJavascriptInterface(this, JS_INTERFACE)
        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                if (message.message().contains("Uncaught")) {
                    // Everything that can fail is wrapped in try/catch, so an uncaught error
                    // usually means the WebView's JavaScript engine is too old.
                    val details = "\"${message.message()}\", source: ${message.sourceId()} " +
                        "(${message.lineNumber()})"
                    fail(BadWebViewException(details))
                }
                return super.onConsoleMessage(message)
            }
        }

        loadHtmlAndObtainBotguard(context)
    }

    private fun loadHtmlAndObtainBotguard(context: Context) {
        scope.launch {
            try {
                val html = withContext(Dispatchers.IO) {
                    context.assets.open("po_token.html").bufferedReader().use { it.readText() }
                }
                webView.loadDataWithBaseURL(
                    BASE_URL,
                    html.replaceFirst(
                        "</script>",
                        // Calls downloadAndRunBotguard() once the page has loaded.
                        "\n$JS_INTERFACE.downloadAndRunBotguard()</script>",
                    ),
                    "text/html",
                    "utf-8",
                    null,
                )
            } catch (t: Throwable) {
                fail(t)
            }
        }
    }

    /** Called from the page after it has loaded. Runs on the WebView's JavaScript bridge thread. */
    @JavascriptInterface
    fun downloadAndRunBotguard() {
        scope.launch(Dispatchers.IO) {
            try {
                val challenge = postJson(CREATE_URL, createRequestData())
                val parsedChallenge = parseChallengeData(challenge)
                withContext(Dispatchers.Main) {
                    webView.evaluateJavascript(
                        """try {
                            data = $parsedChallenge
                            runBotGuard(data).then(function (result) {
                                this.webPoSignalOutput = result.webPoSignalOutput
                                $JS_INTERFACE.onRunBotguardResult(result.botguardResponse)
                            }, function (error) {
                                $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                            })
                        } catch (error) {
                            $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                        }""",
                        null,
                    )
                }
            } catch (t: Throwable) {
                fail(t)
            }
        }
    }

    @JavascriptInterface
    fun onJsInitializationError(error: String) {
        fail(PoTokenException("BotGuard initialization failed: $error"))
    }

    /** Called from the page once BotGuard produced a snapshot. Runs on the bridge thread. */
    @JavascriptInterface
    fun onRunBotguardResult(botguardResponse: String) {
        scope.launch(Dispatchers.IO) {
            try {
                val response = postJson(GENERATE_IT_URL, generateIntegrityTokenRequestData(botguardResponse))
                val (integrityToken, expiresInSeconds) = parseIntegrityTokenData(response)
                val lifetimeSeconds = (expiresInSeconds - EXPIRY_MARGIN_SECONDS).coerceAtLeast(60L)
                expiresAtMillis = System.currentTimeMillis() + lifetimeSeconds * 1000L
                withContext(Dispatchers.Main) {
                    webView.evaluateJavascript("this.integrityToken = $integrityToken") {
                        if (!ready.isCompleted) ready.complete(this@PoTokenWebView)
                    }
                }
            } catch (t: Throwable) {
                fail(t)
            }
        }
    }

    override suspend fun generatePoToken(identifier: String): String {
        if (closed) throw PoTokenException("WebView is already closed")
        val deferred = CompletableDeferred<String>()
        pendingTokens[identifier] = deferred
        try {
            // The JS uses block-scoped locals, so concurrent identifier requests cannot collide.
            val jsIdentifier = JsonPrimitive(identifier).toString()
            withContext(Dispatchers.Main) {
                webView.evaluateJavascript(
                    """try {
                        poTokenU8 = obtainPoToken(webPoSignalOutput, integrityToken, ${stringToU8(identifier)})
                        poTokenU8String = ""
                        for (i = 0; i < poTokenU8.length; i++) {
                            if (i != 0) poTokenU8String += ","
                            poTokenU8String += poTokenU8[i]
                        }
                        $JS_INTERFACE.onObtainPoTokenResult($jsIdentifier, poTokenU8String)
                    } catch (error) {
                        $JS_INTERFACE.onObtainPoTokenError($jsIdentifier, error + "\n" + error.stack)
                    }""",
                    null,
                )
            }
            return withTimeout(TOKEN_TIMEOUT_MS) { deferred.await() }
        } finally {
            pendingTokens.remove(identifier)
        }
    }

    @JavascriptInterface
    fun onObtainPoTokenError(identifier: String, error: String) {
        pendingTokens.remove(identifier)?.completeExceptionally(
            PoTokenException("Could not generate poToken: $error"),
        )
    }

    @JavascriptInterface
    fun onObtainPoTokenResult(identifier: String, poTokenU8: String) {
        val poToken = try {
            u8ToBase64(poTokenU8)
        } catch (t: Throwable) {
            pendingTokens.remove(identifier)?.completeExceptionally(t)
            return
        }
        pendingTokens.remove(identifier)?.complete(poToken)
    }

    override fun isExpired(): Boolean = System.currentTimeMillis() > expiresAtMillis

    override fun close() {
        if (closed) return
        closed = true
        pendingTokens.values.forEach { it.cancel() }
        pendingTokens.clear()
        scope.cancel()

        val cleanup = Runnable {
            webView.clearHistory()
            // Clears RAM and disk cache, which is global to all WebViews.
            webView.clearCache(true)
            webView.loadUrl("about:blank")
            webView.onPause()
            webView.removeAllViews()
            webView.destroy()
        }
        // Always post, so a WebView is never destroyed from inside one of its own callbacks.
        Handler(Looper.getMainLooper()).post(cleanup)
    }

    private fun fail(error: Throwable) {
        if (!ready.isCompleted) ready.completeExceptionally(error)
        pendingTokens.values.forEach { it.completeExceptionally(error) }
        pendingTokens.clear()
        close()
    }

    private fun postJson(url: String, body: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json+protobuf")
            .header("x-goog-api-key", GOOGLE_API_KEY)
            .header("x-user-agent", "grpc-web-javascript/0.1")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        http.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw PoTokenException("BotGuard request failed with HTTP ${response.code}")
            }
            return responseBody
        }
    }

    companion object {
        private val TAG = PoTokenWebView::class.simpleName
        private const val BASE_URL = "https://www.youtube.com"
        private const val CREATE_URL = "https://www.youtube.com/api/jnn/v1/Create"
        private const val GENERATE_IT_URL = "https://www.youtube.com/api/jnn/v1/GenerateIT"

        // Public API key used by BotGuard; same value NewPipe uses.
        private const val GOOGLE_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw" // NOSONAR
        private const val REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"

        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.3"

        private const val JS_INTERFACE = "PoTokenWebView"
        private const val EXPIRY_MARGIN_SECONDS = 600L
        private const val INIT_TIMEOUT_MS = 20_000L
        private const val TOKEN_TIMEOUT_MS = 10_000L

        private val JSON_MEDIA_TYPE = "application/json+protobuf".toMediaType()

        private fun createRequestData(): String =
            buildJsonArray { add(JsonPrimitive(REQUEST_KEY)) }.toString()

        private fun generateIntegrityTokenRequestData(botguardResponse: String): String =
            buildJsonArray {
                add(JsonPrimitive(REQUEST_KEY))
                add(JsonPrimitive(botguardResponse))
            }.toString()

        /**
         * Creates and initializes a generator. Must be called from a background thread, since it
         * blocks until BotGuard has finished initializing.
         */
        suspend fun create(context: Context, http: OkHttpClient): PoTokenWebView =
            withContext(Dispatchers.Main) {
                val ready = CompletableDeferred<PoTokenWebView>()
                val view = try {
                    PoTokenWebView(context.applicationContext, http, ready)
                } catch (t: Throwable) {
                    throw BadWebViewException("Could not create WebView: ${t.message}", t)
                }
                try {
                    withTimeout(INIT_TIMEOUT_MS) { ready.await() }
                } catch (t: Throwable) {
                    if (t is BadWebViewException) throw t
                    view.close()
                    throw if (t is kotlinx.coroutines.TimeoutCancellationException) {
                        PoTokenException("Timed out while initializing BotGuard", t)
                    } else {
                        t
                    }
                }
            }
    }
}
