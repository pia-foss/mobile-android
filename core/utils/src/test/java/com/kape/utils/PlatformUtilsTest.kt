package com.kape.utils

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class PlatformUtilsTest {
    private fun platformUtils(modeType: Int): PlatformUtils {
        val uiModeManager = mockk<UiModeManager> { every { currentModeType } returns modeType }
        val context = mockk<Context> { every { getSystemService(Context.UI_MODE_SERVICE) } returns uiModeManager }
        return PlatformUtils(context)
    }

    @Test
    fun `is tv in television ui mode`() {
        assertTrue(platformUtils(Configuration.UI_MODE_TYPE_TELEVISION).isTv())
    }

    @Test
    fun `is not tv in other ui modes`() {
        assertFalse(platformUtils(Configuration.UI_MODE_TYPE_NORMAL).isTv())
        assertFalse(platformUtils(Configuration.UI_MODE_TYPE_DESK).isTv())
    }
}