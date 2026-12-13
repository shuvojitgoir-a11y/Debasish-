package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ApiKeyStorage
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.util.ActionExecutor
import com.example.util.DgAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
        assertEquals("DG", appName)
    }

    @Test
    fun `actionExecutor recognizes DG AI kya kar rahi ho`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val executor = ActionExecutor(context)
        var backCalled = false

        val result = executor.matchAndExecute("DG AI, क्या कर रही हो?", onNavigateBack = { backCalled = true })
        assertNotNull(result)
        assertEquals(DgAction.AssistantGreeting, result?.action)
        assertTrue(result?.spokenResponse?.contains("नमस्ते") == true)
    }

    @Test
    fun `actionExecutor recognizes abhi kitne baj rahe hain`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val executor = ActionExecutor(context)

        val result = executor.matchAndExecute("अभी कितने बज रहे हैं?", onNavigateBack = {})
        assertNotNull(result)
        assertEquals(DgAction.CheckTime, result?.action)
        assertTrue(result?.spokenResponse?.contains("बज रहे हैं") == true)
    }

    @Test
    fun `actionExecutor recognizes YouTube kholo`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val executor = ActionExecutor(context)

        val result = executor.matchAndExecute("YouTube खोलो", onNavigateBack = {})
        assertNotNull(result)
        assertEquals(DgAction.OpenYouTube, result?.action)
    }

    @Test
    fun `actionExecutor recognizes Back jao`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val executor = ActionExecutor(context)
        var backCalled = false

        val result = executor.matchAndExecute("Back जाओ", onNavigateBack = { backCalled = true })
        assertNotNull(result)
        assertEquals(DgAction.NavigateBack, result?.action)
        assertTrue(backCalled)
    }

    @Test
    fun `viewModel toggles assistant and lockscreen states`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(application)

        viewModel.setAssistantEnabled(true)
        assertTrue(viewModel.isAssistantEnabled.value)

        viewModel.setLockScreenEnabled(true)
        assertTrue(viewModel.isLockScreenEnabled.value)
        viewModel.setLockScreenEnabled(false)
    }

    @Test
    fun `viewModel navigates to profile screen and back`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(application)

        assertEquals(Screen.Home, viewModel.currentScreen.value)

        viewModel.navigateTo(Screen.Profile)
        assertEquals(Screen.Profile, viewModel.currentScreen.value)

        viewModel.navigateBack()
        assertEquals(Screen.Home, viewModel.currentScreen.value)
    }

    @Test
    fun `apiKeyStorage saves and retrieves custom key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ApiKeyStorage(context)

        storage.saveCustomApiKey("test-key-12345")
        assertEquals("test-key-12345", storage.getApiKey())
        assertTrue(storage.isConfigured())

        storage.clearCustomApiKey()
    }

    @Test
    fun `download methods execute gracefully`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(application)

        // Verify calling download with default values does not crash
        viewModel.downloadVoiceResult(application)
        viewModel.downloadAssistantResponse(application)
        viewModel.downloadVideoResult(application)
    }
}
