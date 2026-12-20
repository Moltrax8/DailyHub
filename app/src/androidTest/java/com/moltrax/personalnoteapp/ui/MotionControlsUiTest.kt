package com.moltrax.personalnoteapp.ui

import android.app.Activity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.moltrax.personalnoteapp.ui.components.DhCheck
import com.moltrax.personalnoteapp.ui.theme.AppTheme
import com.moltrax.personalnoteapp.ui.theme.DhThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MotionControlsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun systemBarIconsFollowTheSelectedThemeWithoutRestarting() {
        val theme = mutableStateOf(DhThemeMode.LIGHT)
        lateinit var view: android.view.View
        compose.setContent {
            AppTheme(theme.value) { view = LocalView.current }
        }
        fun assertLightBars(expected: Boolean) = compose.runOnIdle {
            val controller = WindowCompat.getInsetsController((view.context as Activity).window, view)
            assertEquals(expected, controller.isAppearanceLightStatusBars)
            assertEquals(expected, controller.isAppearanceLightNavigationBars)
        }
        assertLightBars(true)
        compose.runOnIdle { theme.value = DhThemeMode.DARK }
        assertLightBars(false)
        compose.runOnIdle { theme.value = DhThemeMode.LIGHT }
        assertLightBars(true)
    }

    @Test fun checkboxRetargetsAndKeepsAnAccessibleTouchArea() {
        compose.setContent {
            AppTheme {
                var checked by remember { mutableStateOf(false) }
                DhCheck(checked, { checked = !checked }, contentDescription = "Review")
            }
        }
        val check = compose.onNodeWithContentDescription("Review")
        val bounds = check.getUnclippedBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= 47.9f && (bounds.bottom - bounds.top).value >= 47.9f)
        compose.mainClock.autoAdvance = false
        check.assertIsOff().performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        check.assertIsOn().performClick()
        compose.mainClock.advanceTimeBy(48)
        check.assertIsOff()
    }
}
