package app.streamtube.android.util

import java.util.Locale
import kotlin.math.abs

fun parseDuration(text: String?): Long {
    if (text.isNullOrBlank()) return 0
    val clean = text.trim()
    if (clean.equals("LIVE", ignoreCase = true)) return 0
    val parts = clean.split(":").mapNotNull { it.trim().toLongOrNull() }
    if (parts.isEmpty()) return 0
    return when (parts.size) {
        1 -> parts[0]
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> 0
    }
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return ""
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun formatCount(count: Long?): String {
    if (count == null || count < 0) return ""
    return when {
        count >= 1_000_000_000 -> trim(count / 1_000_000_000.0) + "B"
        count >= 1_000_000 -> trim(count / 1_000_000.0) + "M"
        count >= 1_000 -> trim(count / 1_000.0) + "K"
        else -> count.toString()
    }
}

private fun trim(value: Double): String {
    val rounded = String.format(Locale.US, "%.1f", value)
    return if (rounded.endsWith(".0")) rounded.dropLast(2) else rounded
}

fun formatViews(views: Long?): String {
    if (views == null || views <= 0) return ""
    return formatCount(views) + " views"
}

fun formatSpeed(speed: Float): String {
    val rounded = (speed * 100).toInt() / 100f
    return if (abs(rounded - rounded.toInt()) < 0.01f) {
        "${rounded.toInt()}x"
    } else {
        String.format(Locale.US, "%.2fx", rounded)
    }
}

fun relativeTime(epochMs: Long): String {
    if (epochMs <= 0) return ""
    val diff = (System.currentTimeMillis() - epochMs).coerceAtLeast(0)
    val minutes = diff / 60_000
    val hours = diff / 3_600_000
    val days = diff / 86_400_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        hours < 24 -> "$hours hr ago"
        days < 7 -> "$days days ago"
        days < 30 -> "${days / 7} weeks ago"
        days < 365 -> "${days / 30} months ago"
        else -> "${days / 365} years ago"
    }
}

fun videoIdFromUrl(url: String): String? {
    return Regex("(?:v=|/shorts/|youtu\\.be/|/embed/)([A-Za-z0-9_-]{11})")
        .find(url)
        ?.groupValues
        ?.getOrNull(1)
}

fun channelIdFromUrl(url: String): String? {
    return Regex("(?:channel/|/c/|/user/|@)([A-Za-z0-9_-]{3,})")
        .find(url)
        ?.groupValues
        ?.getOrNull(1)
}
