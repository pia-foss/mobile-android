package com.kape.vpnconnect.provider

import android.content.Context
import com.kape.contracts.TunnelTraffic
import com.kape.ui.R
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.Locale

class UsageProviderImplTest {
    private val context: Context =
        mockk {
            every { getString(any(), *anyVararg()) } answers { format(firstArg(), (args[1] as Array<*>).single() as Float) }
        }
    private val defaultLocale = Locale.getDefault()
    private lateinit var provider: UsageProviderImpl

    @BeforeEach
    fun setUp() {
        // The SI counter formats with the default locale.
        Locale.setDefault(Locale.US)
        provider = UsageProviderImpl(context)
    }

    @AfterEach
    fun tearDown() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun `starts at zero`() {
        assertEquals(TunnelTraffic.ZERO, provider.tunnelTraffic.value)
        assertEquals("0 B", provider.download.value)
        assertEquals("0 B", provider.upload.value)
        assertEquals(format(R.string.volume_byte, 0f), provider.widgetDownload.value)
        assertEquals(format(R.string.volume_byte, 0f), provider.widgetUpload.value)
        assertEquals(format(R.string.bits_per_second, 0f), provider.widgetDownloadSpeed.value)
        assertEquals(format(R.string.bits_per_second, 0f), provider.widgetUploadSpeed.value)
    }

    @Test
    fun `byteCount - publishes received bytes as download and sent bytes as upload`() {
        provider.byteCount(tx = 1_500, rx = 2_500_000)

        assertEquals(TunnelTraffic(sent = 1_500, received = 2_500_000), provider.tunnelTraffic.value)
        assertEquals("2.5 MB", provider.download.value)
        assertEquals("1.5 kB", provider.upload.value)
        // The widget counts half the bytes, in binary units for volume and bits for speed.
        assertEquals(format(R.string.volume_mbyte, 1_250_000 / 1_048_576f), provider.widgetDownload.value)
        assertEquals(format(R.string.volume_byte, 750f), provider.widgetUpload.value)
        assertEquals(format(R.string.mbits_per_second, 10f), provider.widgetDownloadSpeed.value)
        assertEquals(format(R.string.kbits_per_second, 6f), provider.widgetUploadSpeed.value)
    }

    @Test
    fun `byteCount - SI units at their boundaries`() {
        val expected =
            mapOf(
                5L to "5 B",
                999L to "999 B",
                1_000L to "1.0 kB",
                999_949L to "999.9 kB",
                999_950L to "1.0 MB",
                999_949_999L to "999.9 MB",
                999_950_000L to "1.0 GB",
                1_500_000_000L to "1.5 GB",
                999_950_000_000L to "1.0 TB",
                999_950_000_000_000L to "1.0 PB",
                999_950_000_000_000_000L to "1.0 EB",
                2_000_000_000_000L to "2.0 TB",
                3_000_000_000_000_000L to "3.0 PB",
                Long.MAX_VALUE to "9.2 EB",
                -5L to "-5 B",
                -1_500L to "-1.5 kB",
                Long.MIN_VALUE to "-9.2 EB",
            )

        expected.forEach { (bytes, text) ->
            provider.byteCount(tx = bytes, rx = bytes)
            assertEquals(text, provider.download.value, "download for $bytes")
            assertEquals(text, provider.upload.value, "upload for $bytes")
        }
    }

    @Test
    fun `byteCount - widget units at their boundaries`() {
        val expected =
            mapOf(
                2_046L to format(R.string.volume_byte, 1_023f),
                4_096L to format(R.string.volume_kbyte, 2f),
                3L * 1_073_741_824 to format(R.string.volume_gbyte, 1.5f),
                // Gigabytes are the largest unit.
                4L * 1_099_511_627_776 to format(R.string.volume_gbyte, 2_048f),
            )

        expected.forEach { (bytes, text) ->
            provider.byteCount(tx = bytes, rx = bytes)
            assertEquals(text, provider.widgetDownload.value, "download for $bytes")
            assertEquals(text, provider.widgetUpload.value, "upload for $bytes")
        }
    }

    @Test
    fun `byteCount - widget speed units at their boundaries`() {
        val expected =
            mapOf(
                248L to format(R.string.bits_per_second, 992f),
                250L to format(R.string.kbits_per_second, 1f),
                1_000_000_000L to format(R.string.gbits_per_second, 4f),
                // Gigabits are the largest unit.
                500_000_000_000_000L to format(R.string.gbits_per_second, 2_000_000f),
            )

        expected.forEach { (bytes, text) ->
            provider.byteCount(tx = bytes, rx = bytes)
            assertEquals(text, provider.widgetDownloadSpeed.value, "download for $bytes")
            assertEquals(text, provider.widgetUploadSpeed.value, "upload for $bytes")
        }
    }

    @Test
    fun `reset - goes back to zero`() {
        provider.byteCount(tx = 1_500, rx = 2_500_000)

        provider.reset()

        assertEquals(TunnelTraffic.ZERO, provider.tunnelTraffic.value)
        assertEquals("0 B", provider.download.value)
        assertEquals("0 B", provider.upload.value)
        assertEquals(format(R.string.volume_byte, 0f), provider.widgetDownload.value)
        assertEquals(format(R.string.volume_byte, 0f), provider.widgetUpload.value)
        assertEquals(format(R.string.bits_per_second, 0f), provider.widgetDownloadSpeed.value)
        assertEquals(format(R.string.bits_per_second, 0f), provider.widgetUploadSpeed.value)
    }

    private fun format(
        resId: Int,
        value: Float,
    ) = "$resId:$value"
}