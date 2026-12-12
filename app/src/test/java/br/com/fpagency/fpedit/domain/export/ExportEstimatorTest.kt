package br.com.fpagency.fpedit.domain.export

import org.junit.Assert.assertEquals
import org.junit.Test

class ExportEstimatorTest {

    @Test
    fun `calculateSizeBytes calculates correct size for 10 Mbps and 10 seconds`() {
        // 10 Mbps, 10 seconds (10_000_000 microseconds)
        val bitrateMbps = 10
        val durationUs = 10_000_000L

        val bytes = ExportEstimator.calculateSizeBytes(bitrateMbps, durationUs)

        // 10 Mbps * 10s = 100 Mb = 12.5 MB = 12,500,000 bytes
        assertEquals(12_500_000L, bytes)
    }

    @Test
    fun `calculateSizeBytes calculates correct size for 50 Mbps and 60 seconds`() {
        val bitrateMbps = 50
        val durationUs = 60_000_000L

        val bytes = ExportEstimator.calculateSizeBytes(bitrateMbps, durationUs)

        // 50 Mbps * 60s = 3000 Mb = 375 MB = 375,000,000 bytes
        assertEquals(375_000_000L, bytes)
    }

    @Test
    fun `calculateSizeBytes returns zero when bitrate or duration is zero`() {
        assertEquals(0L, ExportEstimator.calculateSizeBytes(0, 10_000_000L))
        assertEquals(0L, ExportEstimator.calculateSizeBytes(10, 0L))
    }

    @Test
    fun `formatSizeBytes handles zero and negative bytes`() {
        assertEquals("0 MB", ExportEstimator.formatSizeBytes(0L))
        assertEquals("0 MB", ExportEstimator.formatSizeBytes(-500L))
    }

    @Test
    fun `formatSizeBytes formats sizes in MB correctly`() {
        // Less than 1 MB (e.g., 500 KB ~ 0.48 MB -> formatted as "0.5 MB")
        val smallBytes = 500_000L
        assertEquals("0.5 MB", ExportEstimator.formatSizeBytes(smallBytes))

        // 12,500,000 bytes ~ 11.92 MB -> formatted as "12 MB"
        val mediumBytes = 12_500_000L
        assertEquals("12 MB", ExportEstimator.formatSizeBytes(mediumBytes))

        // 100 MB = 100 * 1024 * 1024 = 104,857,600 bytes
        val hundredMbBytes = 104_857_600L
        assertEquals("100 MB", ExportEstimator.formatSizeBytes(hundredMbBytes))
    }

    @Test
    fun `formatSizeBytes formats sizes in GB correctly`() {
        // 1.5 GB = 1.5 * 1024 * 1024 * 1024 = 1,610,612,736 bytes
        val oneAndHalfGbBytes = (1.5 * 1024 * 1024 * 1024).toLong()
        assertEquals("1.5 GB", ExportEstimator.formatSizeBytes(oneAndHalfGbBytes))

        // 2.0 GB = 2.0 * 1024 * 1024 * 1024 = 2,147,483,648 bytes
        val twoGbBytes = (2.0 * 1024 * 1024 * 1024).toLong()
        assertEquals("2.0 GB", ExportEstimator.formatSizeBytes(twoGbBytes))
    }
}
