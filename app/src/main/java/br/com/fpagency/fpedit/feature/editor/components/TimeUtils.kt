package br.com.fpagency.fpedit.feature.editor.components

import java.util.Locale

/**
 * Formata um valor de tempo em microssegundos no formato MM:SS (ou HH:MM:SS se >= 1 hora).
 * Exemplo: 18_000_000L -> "00:18"
 */
fun formatUsToTimeString(us: Long): String {
    val totalSeconds = (us.coerceAtLeast(0L) / 1_000_000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}

/**
 * Formata o progresso de tempo no formato "MM:SS / MM:SS".
 * Exemplo: "00:04 / 00:18"
 */
fun formatTimeProgress(currentPositionUs: Long, durationUs: Long): String {
    val currentStr = formatUsToTimeString(currentPositionUs)
    val totalStr = formatUsToTimeString(durationUs)
    return "$currentStr / $totalStr"
}
