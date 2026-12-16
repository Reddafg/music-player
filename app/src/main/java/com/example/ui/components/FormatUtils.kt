package com.example.ui.components

import kotlin.math.roundToLong

fun formatDuration(durationMs: Long): String {
    val totalSec = durationMs.coerceAtLeast(0L) / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L

    val sb = StringBuilder(8)
    if (hours > 0L) {
        sb.append(hours).append(':')
        if (minutes < 10L) sb.append('0')
        sb.append(minutes).append(':')
    } else {
        sb.append(minutes).append(':')
    }
    if (seconds < 10L) sb.append('0')
    sb.append(seconds)
    return sb.toString()
}

fun formatFileSize(bytes: Long, unknownLabel: String = "Unknown"): String {
    if (bytes <= 0L) return unknownLabel
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        val tenths = (mb * 10.0).roundToLong()
        val whole = tenths / 10L
        val frac = tenths % 10L
        StringBuilder(10).append(whole).append('.').append(frac).append(" MB").toString()
    } else {
        val kb = (bytes / 1024.0).roundToLong()
        StringBuilder(8).append(kb).append(" KB").toString()
    }
}
