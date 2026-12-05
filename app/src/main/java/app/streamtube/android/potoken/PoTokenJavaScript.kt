package app.streamtube.android.potoken

import android.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Helpers that translate the payloads returned by YouTube's BotGuard endpoints into JavaScript
 * snippets. Ported from NewPipe's `JavaScriptUtil.kt` (GPL-3.0-or-later), using kotlinx
 * serialization and Android's Base64 instead of nanojson and okio.
 */
class PoTokenException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Thrown when the system WebView is too old or otherwise unable to run BotGuard. */
class BadWebViewException(message: String, cause: Throwable? = null) : Exception(message, cause)

private val json = Json { ignoreUnknownKeys = true; isLenient = true }

/**
 * Parses the raw challenge data obtained from the Create endpoint and returns an object that can
 * be embedded in a JavaScript snippet.
 */
fun parseChallengeData(rawChallengeData: String): String {
    val scrambled = json.parseToJsonElement(rawChallengeData).jsonArray
    val challengeData = if (scrambled.size > 1 && scrambled[1].isStringValue()) {
        val descrambled = descramble(scrambled[1].jsonPrimitive.content)
        json.parseToJsonElement(descrambled).jsonArray
    } else {
        scrambled[0].jsonArray
    }

    fun stringAt(index: Int): String? =
        (challengeData.getOrNull(index) as? JsonPrimitive)?.takeIf { it.isString }?.content

    fun stringInArrayAt(index: Int): String? =
        (challengeData.getOrNull(index) as? JsonArray)
            ?.firstOrNull { it is JsonPrimitive && it.isString }
            ?.jsonPrimitive
            ?.content

    val parsed = buildJsonObject {
        put("messageId", stringAt(0))
        putJsonObject("interpreterJavascript") {
            put(
                "privateDoNotAccessOrElseSafeScriptWrappedValue",
                stringInArrayAt(1),
            )
            put(
                "privateDoNotAccessOrElseTrustedResourceUrlWrappedValue",
                stringInArrayAt(2),
            )
        }
        put("interpreterHash", stringAt(3))
        put("program", stringAt(4))
        put("globalName", stringAt(5))
        put("clientExperimentsStateBlob", stringAt(7))
    }

    return parsed.toString()
}

/**
 * Parses the raw integrity token data obtained from the GenerateIT endpoint into a JavaScript
 * `Uint8Array` and the token's lifetime in seconds.
 */
fun parseIntegrityTokenData(rawIntegrityTokenData: String): Pair<String, Long> {
    val integrityTokenData = json.parseToJsonElement(rawIntegrityTokenData).jsonArray
    val token = integrityTokenData[0].jsonPrimitive.content
    val expiresInSeconds = (integrityTokenData.getOrNull(1) as? JsonPrimitive)
        ?.content
        ?.toLongOrNull()
        ?: DEFAULT_TOKEN_LIFETIME_SECONDS
    return base64ToU8(token) to expiresInSeconds
}

/** Converts a string to a JavaScript `Uint8Array` literal. */
fun stringToU8(identifier: String): String = newUint8Array(identifier.toByteArray())

/**
 * Converts the comma separated byte list produced by JavaScript's `Uint8Array` string form into
 * the URL-safe base64 representation YouTube expects for poTokens.
 */
fun u8ToBase64(poToken: String): String {
    val bytes = poToken.split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .map { it.toByte() }
        .toByteArray()
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP)
}

/** Descrambles the challenge: base64 decode, then add 97 to each byte. */
private fun descramble(scrambledChallenge: String): String =
    base64ToBytes(scrambledChallenge)
        .map { (it + 97).toByte() }
        .toByteArray()
        .decodeToString()

/** Decodes a YouTube base64 value into a JavaScript `Uint8Array` literal. */
private fun base64ToU8(base64: String): String = newUint8Array(base64ToBytes(base64))

private fun newUint8Array(contents: ByteArray): String =
    "new Uint8Array([" + contents.joinToString(separator = ",") { it.toUByte().toString() } + "])"

private fun base64ToBytes(base64: String): ByteArray {
    val normalized = base64
        .replace('-', '+')
        .replace('_', '/')
        .replace('.', '=')
        .trimEnd('=')
    return try {
        Base64.decode(normalized, Base64.NO_WRAP or Base64.NO_PADDING)
    } catch (e: IllegalArgumentException) {
        throw PoTokenException("Cannot base64 decode", e)
    }
}

private fun kotlinx.serialization.json.JsonElement.isStringValue(): Boolean =
    this is JsonPrimitive && isString

private const val DEFAULT_TOKEN_LIFETIME_SECONDS = 3600L
