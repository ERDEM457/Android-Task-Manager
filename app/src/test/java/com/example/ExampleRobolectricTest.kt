package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Görev İzleyici", appName)
    }

    @Test
    fun `main screen displays telemetry cards and switches to system tab`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cpu_telemetry_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ram_telemetry_card").assertIsDisplayed()
        composeRule.onNodeWithTag("search_input").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_system").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("system_info_list").assertIsDisplayed()
    }
}
