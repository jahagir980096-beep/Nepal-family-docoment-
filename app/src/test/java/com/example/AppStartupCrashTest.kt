package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SecurityPreferences
import com.example.util.NepaliStrings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppStartupCrashTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            SecurityPreferences(context).clearAllPreferences()
        }
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 8_000L) {
        try {
            composeRule.waitUntil(timeoutMillis = timeoutMs) {
                composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (t: Throwable) {
            val tree = runCatching { composeRule.onRoot().printToString() }.getOrElse { "unavailable: ${it.message}" }
            throw AssertionError("Timed out waiting for tag '$tag'. Semantics tree:\n$tree", t)
        }
    }

    private fun waitForText(text: String, timeoutMs: Long = 8_000L) {
        try {
            composeRule.waitUntil(timeoutMillis = timeoutMs) {
                composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (t: Throwable) {
            val tree = runCatching { composeRule.onRoot().printToString() }.getOrElse { "unavailable: ${it.message}" }
            throw AssertionError("Timed out waiting for text '$text'. Semantics tree:\n$tree", t)
        }
    }

    @Test
    fun `fresh launch guest flow opens all tabs and document card view without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            SecurityPreferences(context).clearAllPreferences()
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForTag("offline_privacy_disclaimer_banner")
            composeRule.onNodeWithTag("offline_privacy_disclaimer_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("continue_as_guest_button")
                .performScrollTo()
                .performClick()

            waitForTag("guest_demo_banner")
            composeRule.onNodeWithTag("guest_demo_banner").assertExists()

            // Family tab
            composeRule.onNodeWithTag("nav_tab_family").performClick()
            waitForText("Ramesh Shrestha")

            // Documents tab & open Citizenship ID Card
            composeRule.onNodeWithTag("nav_tab_documents").performClick()
            waitForText("27-01-74-09821")
            composeRule.onNodeWithText("27-01-74-09821").performClick()

            // DocumentCardViewScreen renders Zebra Barcode & Bottom QR cleanly
            waitForTag("id_zebra_barcode_card")
            composeRule.onNodeWithTag("id_zebra_barcode_card").assertExists()
            waitForTag("bottom_document_qr_card")
            composeRule.onNodeWithTag("bottom_document_qr_card").assertExists()

            // Open Editor & verify it renders, then press system back
            composeRule.onNodeWithTag("card_view_edit_button").performClick()
            waitForTag("doc_number_input")
            composeRule.onNodeWithTag("doc_number_input").assertExists()

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `fresh launch bottom tabs Settings and Lock work without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            SecurityPreferences(context).clearAllPreferences()
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("continue_as_guest_button")
            composeRule.onNodeWithTag("continue_as_guest_button")
                .performScrollTo()
                .performClick()

            waitForTag("guest_demo_banner")

            composeRule.onNodeWithTag("nav_tab_family").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_tab_documents").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_tab_settings").performClick()
            waitForTag("settings_guest_banner")
            composeRule.onNodeWithTag("settings_guest_banner").assertExists()

            composeRule.onNodeWithTag("nav_tab_home").performClick()
            waitForTag("lock_vault_button")
            composeRule.onNodeWithTag("lock_vault_button").performClick()
            waitForTag("create_account_submit_button")
            composeRule.onNodeWithTag("create_account_submit_button").assertExists()
        }
    }

    @Test
    fun `returning user launch with PIN biometric and Nepali language unlocks cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPreferences(context)
        runBlocking {
            prefs.clearAllPreferences()
            prefs.saveAccountAndPin("Samir Ahamad", "9800000000", "2580", 0, "Sunsari")
            prefs.setBiometricEnabled(true)
            prefs.setLanguage("ne")
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("pin_dots_row")
            composeRule.onNodeWithTag("pin_dots_row").assertExists()

            // Wrong PIN attempt (exercises intruder attempt logging path safely)
            repeat(4) {
                composeRule.onNodeWithTag("pin_key_1").performScrollTo().performClick()
            }
            // Wait for PBKDF2 PIN check to finish and clear pinInput before entering correct PIN
            waitForText(NepaliStrings.wrongPin)

            // Correct PIN
            composeRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
            composeRule.onNodeWithTag("pin_key_5").performScrollTo().performClick()
            composeRule.onNodeWithTag("pin_key_8").performScrollTo().performClick()
            composeRule.onNodeWithTag("pin_key_0").performScrollTo().performClick()

            // Unlocked Nepali Dashboard & Settings
            waitForTag("lock_vault_button")
            composeRule.onNodeWithTag("lock_vault_button").assertExists()
            composeRule.onNodeWithTag("nav_tab_settings").performClick()
            waitForTag("biometric_lock_switch")
            composeRule.onNodeWithTag("biometric_lock_switch").assertExists()
        }
    }

    @Test
    fun `guest mode system back on tabs returns to home and bank category cards open cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            SecurityPreferences(context).clearAllPreferences()
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForTag("continue_as_guest_button")
            composeRule.onNodeWithTag("continue_as_guest_button")
                .performScrollTo()
                .performClick()

            waitForTag("guest_demo_banner")

            // Navigate to Family and press Back -> should return to Home (NOT finish activity)
            composeRule.onNodeWithTag("nav_tab_family").performClick()
            waitForText("Ramesh Shrestha")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForTag("guest_demo_banner")

            // Navigate to Settings and press Back -> should return to Home
            composeRule.onNodeWithTag("nav_tab_settings").performClick()
            waitForTag("settings_guest_banner")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForTag("guest_demo_banner")

            // Open Bank category & open sample bank account card
            composeRule.onNode(hasScrollAction())
                .performScrollToNode(hasTestTag("category_tile_bank"))
            composeRule.onNodeWithTag("category_tile_bank").performClick()
            waitForText("NIC Asia Bank")
            composeRule.onNodeWithText("NIC Asia Bank").performClick()
            waitForTag("bottom_document_qr_card")
            composeRule.onNodeWithTag("bottom_document_qr_card").assertExists()

            // Back from Bank Card -> Bank Category List -> Home
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForText("NIC Asia Bank")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForTag("guest_demo_banner")
        }
    }

    @Test
    fun `guest mode passport category and card view render cleanly without crash`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            SecurityPreferences(context).clearAllPreferences()
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForTag("continue_as_guest_button")
            composeRule.onNodeWithTag("continue_as_guest_button")
                .performScrollTo()
                .performClick()

            waitForTag("guest_demo_banner")

            composeRule.onNode(hasScrollAction())
                .performScrollToNode(hasTestTag("category_tile_passport"))
            composeRule.onNodeWithTag("category_tile_passport").performClick()
            waitForText("PA1492817")
            composeRule.onNodeWithText("PA1492817").performClick()

            waitForTag("id_zebra_barcode_card")
            composeRule.onNodeWithTag("id_zebra_barcode_card").assertExists()
            waitForTag("bottom_document_qr_card")
            composeRule.onNodeWithTag("bottom_document_qr_card").assertExists()

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForText("PA1492817")
        }
    }

    @Test
    fun `main activity extends AppCompatActivity and biometric helper unwraps ContextWrapper`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            SecurityPreferences(context).clearAllPreferences()
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForTag("offline_privacy_disclaimer_banner")
            scenario.onActivity { activity ->
                org.junit.Assert.assertTrue(
                    "MainActivity must extend AppCompatActivity for BiometricPrompt compatibility",
                    activity is androidx.appcompat.app.AppCompatActivity
                )
                val wrapped = android.content.ContextWrapper(android.content.ContextWrapper(activity))
                org.junit.Assert.assertSame(
                    activity,
                    com.example.security.BiometricHelper.findFragmentActivity(wrapped)
                )
            }
        }
    }

    @Test
    fun `opening citizenship category and card then pressing back returns to list and home without finishing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            SecurityPreferences(context).clearAllPreferences()
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitForTag("continue_as_guest_button")
            composeRule.onNodeWithTag("continue_as_guest_button")
                .performScrollTo()
                .performClick()

            waitForTag("guest_demo_banner")

            composeRule.onNode(hasScrollAction())
                .performScrollToNode(hasTestTag("category_tile_citizenship"))
            composeRule.onNodeWithTag("category_tile_citizenship").performClick()
            waitForText("27-01-74-09821")

            composeRule.onNodeWithText("27-01-74-09821").performClick()
            waitForTag("id_zebra_barcode_card")
            waitForTag("bottom_document_qr_card")

            // Back from Citizenship Card -> Citizenship Category List (activity must stay alive!)
            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
                org.junit.Assert.assertFalse("Back from Citizenship card must not finish activity", activity.isFinishing)
            }
            waitForText("27-01-74-09821")

            // Back from Citizenship Category List -> Home Dashboard (activity must stay alive!)
            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
                org.junit.Assert.assertFalse("Back from Citizenship list must not finish activity", activity.isFinishing)
            }
            waitForTag("guest_demo_banner")
        }
    }
}
