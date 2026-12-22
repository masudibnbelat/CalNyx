package com.calnyx.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Critical journeys for the Baseline Profile: cold startup to
// the calculator, then a short calculation on the keypad (the
// path every key press takes). Run on a connected phone:
//     ./gradlew :app:generateBaselineProfile
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startup() = baselineProfileRule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = true,
        profileBlock = {
            startActivityAndWait()
            device.wait(Until.hasObject(By.text("7")), WAIT_MS)
        }
    )

    @Test
    fun keypadJourney() = baselineProfileRule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = false,
        profileBlock = {
            startActivityAndWait()
            device.wait(Until.hasObject(By.text("7")), WAIT_MS)
            // 78 + 9 = , then clear - display, keypad and the
            // evaluator all run, nothing is saved.
            listOf("7", "8", "+", "9", "=", "AC").forEach { label ->
                device.findObject(By.text(label))?.click()
                device.waitForIdle()
            }
        }
    )

    private companion object {
        const val TARGET_PACKAGE = "com.calnyx.app"
        const val WAIT_MS = 5_000L
    }
}
