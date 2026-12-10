package com.moltrax.personalnoteapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.moltrax.personalnoteapp.ui.components.DhCheck
import com.moltrax.personalnoteapp.ui.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MotionControlsUiTest {
    @get:Rule val compose = createComposeRule()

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
