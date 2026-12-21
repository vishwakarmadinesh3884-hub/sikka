package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.core.JarvisUiState
import com.example.data.system.DeviceControlManager
import com.example.model.DeviceActionType
import com.example.model.FutureFocusArea
import com.example.model.ZodiacSign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `zodiac sign and future focus catalogs are complete`() {
        assertEquals(13, ZodiacSign.entries.size)
        assertTrue(ZodiacSign.entries.all { it.displayName.isNotBlank() && it.hindiName.isNotBlank() && it.symbol.isNotBlank() })
        assertEquals(6, FutureFocusArea.entries.size)
        assertTrue(FutureFocusArea.entries.all { it.displayName.isNotBlank() && it.shortBadge.isNotBlank() })
    }

    @Test
    fun `jarvis ui state initializes future oracle fields cleanly`() {
        val state = JarvisUiState()
        assertFalse(state.isGeneratingFuture)
        assertNull(state.futureError)
        assertNull(state.latestFutureReport)
    }

    @Test
    fun `device control manager matches instant torch and volume commands`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = DeviceControlManager(context)
        try {
            val steps = manager.matchInstantCommands("टॉर्च ऑन करो और आवाज़ बढ़ाओ")
            assertNotNull(steps)
            val actions = steps!!.map { it.action }
            assertTrue(DeviceActionType.TORCH_ON in actions)
            assertTrue(DeviceActionType.VOLUME_UP in actions)
        } finally {
            manager.release()
        }
    }
}
