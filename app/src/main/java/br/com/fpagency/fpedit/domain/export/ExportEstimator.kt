package br.com.fpagency.fpedit.domain.export

import java.util.Locale

object ExportEstimator {
    fun calculateSizeBytes(bitrateMbps: Int, durationUs: Long): Long {
        return ((bitrateMbps * 1_000_000L * (durationUs / 1_000_000.0)) / 8.0).toLong()
    }

    fun formatSizeBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        val gb = mb / 1024.0
        return if (gb >= 1.0) {
            String.format(Locale.US, "%.1f GB", gb)
        } else {
            if (mb < 1.0) {
                String.format(Locale.US, "%.1f MB", mb)
            } else {
                String.format(Locale.US, "%.0f MB", mb)
            }
        }
    }
}
