package com.moltrax.personalnoteapp.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.moltrax.personalnoteapp.MainActivity
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RootNavigationUiTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test fun rootsShowLocalFeatures_andDetailHidesChrome() {
        val labels = listOf("Notes", "Calendar", "Focus", "Settings", "Tasks")
        labels.forEach { label ->
            compose.onNodeWithContentDescription(label).performClick()
            compose.onNodeWithContentDescription("Notes").assertIsDisplayed()
        }
        compose.onNodeWithContentDescription("New task").performClick()
        compose.onNodeWithText("Save").assertIsDisplayed()
        compose.onNodeWithContentDescription("Notes").assertDoesNotExist()
    }

    @Test fun calendarShortSwipeReturnsAndFullSwipeAdvances() {
        compose.onNodeWithContentDescription("Calendar").performClick()
        val now = YearMonth.now()
        fun label(month: YearMonth) = "${month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${month.year}"
        val grid = compose.onNodeWithTag("calendar-month-grid")
        compose.onNodeWithText(label(now)).assertIsDisplayed()
        grid.performTouchInput {
            swipe(center, Offset(center.x - width * 0.10f, center.y), durationMillis = 180)
        }
        compose.onNodeWithText(label(now)).assertIsDisplayed()
        grid.performTouchInput {
            swipe(Offset(width * 0.8f, center.y), Offset(width * 0.2f, center.y), durationMillis = 300)
        }
        compose.onNodeWithText(label(now.plusMonths(1))).assertIsDisplayed()
        grid.performTouchInput {
            swipe(Offset(width * 0.2f, center.y), Offset(width * 0.8f, center.y), durationMillis = 300)
        }
        compose.onNodeWithText(label(now)).assertIsDisplayed()
    }
}
