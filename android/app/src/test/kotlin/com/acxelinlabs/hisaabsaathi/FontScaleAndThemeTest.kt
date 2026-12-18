package com.acxelinlabs.hisaabsaathi

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelinlabs.hisaabsaathi.core.Detail
import com.acxelinlabs.hisaabsaathi.core.Entry
import com.acxelinlabs.hisaabsaathi.core.EntryType
import com.acxelinlabs.hisaabsaathi.core.ExpenseCategory
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.data.Settings
import com.acxelinlabs.hisaabsaathi.ui.AppViewModel
import com.acxelinlabs.hisaabsaathi.ui.Capture
import com.acxelinlabs.hisaabsaathi.ui.HisaabTheme
import com.acxelinlabs.hisaabsaathi.ui.HomeScreen
import com.acxelinlabs.hisaabsaathi.ui.LedgerScreen
import com.acxelinlabs.hisaabsaathi.ui.MainActivity
import com.acxelinlabs.hisaabsaathi.ui.SettingsScreen
import com.acxelinlabs.hisaabsaathi.ui.SummaryScreen
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Verifies the Warm Forest Dark Theme, 1.5x system font-scale legibility (especially Tamil),
 * one-tap "Same as yesterday", contractor "Mark paid", and Ledger filter chips.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, qualifiers = "w360dp-h780dp-xxhdpi")
class FontScaleAndThemeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun repeatWorkAndMarkPaidLogic() {
        val app = rule.activity.application as TestApp
        val vm = AppViewModel(app)
        val today = LocalDate.now().toEpochDay()
        val yesterdayWork = Entry(
            id = 1, epochDay = today - 1, createdAtMs = 100L,
            type = EntryType.WORK, amountPaise = 60_000L, hours = 8.0,
            detail = Detail.withContractor("", "Raju"),
        )
        val todayAdvance = Entry(
            id = 2, epochDay = today, createdAtMs = 200L,
            type = EntryType.ADVANCE, amountPaise = 20_000L,
            detail = Detail.withContractor("", "Raju"),
        )
        // Today has no work entry yet: yesterday's work is suggested.
        assertEquals(yesterdayWork, vm.repeatWorkSuggestion(listOf(yesterdayWork, todayAdvance), today))

        // Once today has a work entry, the suggestion disappears.
        val todayWork = yesterdayWork.copy(id = 3, epochDay = today)
        assertNull(vm.repeatWorkSuggestion(listOf(yesterdayWork, todayWork), today))

        // Tapping "Same as yesterday" opens ReviewScreen pre-filled for today.
        vm.startRepeatWork(yesterdayWork)
        val repeatReview = vm.capture.value as? Capture.Review
        assertNotNull(repeatReview)
        assertEquals(EntryType.WORK, repeatReview!!.drafts.single().type)
        assertEquals(60_000L, repeatReview.drafts.single().amountPaise)
        assertEquals(0, repeatReview.drafts.single().dayOffset)
        vm.dismiss()

        // Tapping "Mark paid" on a contractor opens ReviewScreen pre-filled with PAYMENT for owed balance.
        vm.startMarkPaid("Raju", 40_000L)
        val paidReview = vm.capture.value as? Capture.Review
        assertNotNull(paidReview)
        assertEquals(EntryType.PAYMENT, paidReview!!.drafts.single().type)
        assertEquals(40_000L, paidReview.drafts.single().amountPaise)
        assertEquals("Raju", Detail.decode(paidReview.drafts.single().detail).contractor)
        vm.dismiss()
    }

    @Test fun darkThemeAndFontScale150Screens() {
        val app = rule.activity.application as TestApp
        val vm = AppViewModel(app)
        val today = LocalDate.now().toEpochDay()
        runBlocking {
            app.ledger.eraseAll()
            app.ledger.add(
                listOf(
                    Entry(
                        epochDay = today - 1, createdAtMs = 1_000L, type = EntryType.WORK,
                        amountPaise = 65_000L, hours = 8.0, detail = Detail.withContractor("", "राजू"),
                    ),
                    Entry(
                        epochDay = today, createdAtMs = 2_000L, type = EntryType.ADVANCE,
                        amountPaise = 20_000L, detail = Detail.withContractor("", "राजू"),
                    ),
                    Entry(
                        epochDay = today, createdAtMs = 3_000L, type = EntryType.EXPENSE,
                        amountPaise = 9_000L, category = ExpenseCategory.FOOD, detail = "सब्ज़ी",
                    ),
                ),
            )
        }
        // Let entries flow propagate.
        val deadline = System.currentTimeMillis() + 5_000
        while (vm.entries.value.size < 3 && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        val settingsHi = Settings(lang = Lang.HI, onboarded = true, share = true, shareNoticed = true, wifiPromptSeen = true)
        val settingsTa = settingsHi.copy(lang = Lang.TA)

        // 1. Dark Home (Hindi) with "Same as yesterday" pill
        rule.runOnUiThread {
            rule.activity.setContent {
                HisaabTheme(Lang.HI, darkTheme = true) {
                    HomeScreen(vm, settingsHi, Strings(Lang.HI), Capture.Idle, onMic = {}, onScan = {}, onType = {})
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText(Strings(Lang.HI).sameAsYesterday, substring = true).assertExists()
        rule.onRoot().captureRoboImage("build/screens/50-home-dark.png")

        // 2. Dark Summary (Hindi) with contractor card + Mark paid button (select Month so yesterday is always included even on Mondays)
        rule.runOnUiThread {
            rule.activity.setContent {
                HisaabTheme(Lang.HI, darkTheme = true) {
                    SummaryScreen(vm, settingsHi, Strings(Lang.HI))
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText(Strings(Lang.HI).periodName(com.acxelinlabs.hisaabsaathi.core.QueryPeriod.MONTH)).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(Strings(Lang.HI).markPaid).assertExists()
        rule.onRoot().captureRoboImage("build/screens/51-summary-dark.png")

        // 3. Dark Settings (Hindi) with About HisaabSaathi card
        rule.runOnUiThread {
            rule.activity.setContent {
                HisaabTheme(Lang.HI, darkTheme = true) {
                    SettingsScreen(vm, settingsHi, Strings(Lang.HI), onBack = {})
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screens/52-settings-dark.png")
        rule.onNodeWithText("info@acxelinlabs.com").performScrollTo().assertExists()
        rule.onNodeWithText("acxelinlabs.com").assertExists()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screens/56-settings-about.png")

        // 4. Tamil Home at 1.5x system font scale
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.5f)) {
                    HisaabTheme(Lang.TA, darkTheme = false) {
                        HomeScreen(vm, settingsTa, Strings(Lang.TA), Capture.Idle, onMic = {}, onScan = {}, onType = {})
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screens/53-home-ta-150.png")

        // 5. Tamil Summary at 1.5x system font scale
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.5f)) {
                    HisaabTheme(Lang.TA, darkTheme = false) {
                        SummaryScreen(vm, settingsTa, Strings(Lang.TA))
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText(Strings(Lang.TA).periodName(com.acxelinlabs.hisaabsaathi.core.QueryPeriod.MONTH)).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(Strings(Lang.TA).markPaid).assertExists()
        rule.onRoot().captureRoboImage("build/screens/54-summary-ta-150.png")

        // 6. Ledger with filter chips at 1.5x font scale + interactive filter check
        val sHi = Strings(Lang.HI)
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.5f)) {
                    HisaabTheme(Lang.HI, darkTheme = false) {
                        LedgerScreen(vm, sHi)
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText(sHi.filterAll).assertExists()
        rule.onAllNodesWithText("राजू").onFirst().performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screens/55-ledger-filters-150.png")
    }
}
