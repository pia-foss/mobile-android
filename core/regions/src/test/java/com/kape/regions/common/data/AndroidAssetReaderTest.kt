package com.kape.regions.common.data

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream

internal class AndroidAssetReaderTest {
    @Test
    fun `reads the whole asset and closes it`() {
        var closed = false
        val stream =
            object : ByteArrayInputStream("line 1\nline 2".toByteArray()) {
                override fun close() {
                    closed = true
                }
            }
        val context = mockk<Context> { every { assets.open("regions.json") } returns stream }

        assertEquals("line 1\nline 2", AndroidAssetReader(context).read("regions.json"))
        assertTrue(closed)
    }
}