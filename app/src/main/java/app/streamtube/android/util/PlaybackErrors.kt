package app.streamtube.android.util

import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException

private const val BOT_CHECK_MESSAGE =
    "YouTube is asking this network to sign in. That is a temporary IP block, not an app error. " +
        "Turn off any VPN or proxy, switch between Wi-Fi and mobile data, or wait a while, " +
        "then retry."

/**
 * Turns extractor failures into something a user can act on. YouTube's bot check is tied to the
 * network address, so retrying the same request immediately usually keeps the block alive.
 */
fun playbackErrorMessage(error: Throwable?, fallback: String): String {
    if (error == null) return fallback
    val raw = error.message.orEmpty()
    return if (
        error is SignInConfirmNotBotException ||
        raw.contains("LOGIN_REQUIRED", ignoreCase = true) ||
        raw.contains("not a bot", ignoreCase = true)
    ) {
        BOT_CHECK_MESSAGE
    } else {
        raw.ifBlank { fallback }
    }
}
