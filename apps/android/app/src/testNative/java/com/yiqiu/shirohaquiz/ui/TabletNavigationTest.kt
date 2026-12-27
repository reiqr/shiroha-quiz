package com.yiqiu.shirohaquiz.ui

import android.content.Context
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.QuizRepository as quiz
import com.yiqiu.shirohaquiz.state.TabletNavigation.*
import com.yiqiu.shirohaquiz.ui.app.useSideNavigation
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TabletNavigationTest {
    @After fun cleanup() = quiz.resetForTesting()

    @Test fun autoFollowsCurrentWindowAndManualSideFallsBackWhenTooSmall() {
        assertTrue(AUTO.useSideNavigation(720.dp, 480.dp))
        assertFalse(AUTO.useSideNavigation(719.dp, 480.dp))
        assertFalse(AUTO.useSideNavigation(800.dp, 800.dp))
        assertFalse(AUTO.useSideNavigation(800.dp, 1280.dp))
        assertTrue(SIDE.useSideNavigation(800.dp, 1280.dp))
        assertTrue(SIDE.useSideNavigation(600.dp, 480.dp))
        assertFalse(SIDE.useSideNavigation(599.dp, 480.dp))
        assertFalse(SIDE.useSideNavigation(1280.dp, 479.dp))
        assertFalse(AUTO.useSideNavigation(1280.dp, 479.dp))
        assertFalse(BOTTOM.useSideNavigation(1280.dp, 800.dp))
    }

    @Test fun legacyDefaultAndOptInAreDistinguishedFromExplicitNewChoices() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE)
        fun reload() {
            quiz.resetForTesting()
            quiz.init(context)
        }
        reload()
        assertEquals(AUTO, quiz.tabletNavigation)
        prefs.edit().putBoolean("tablet_side_navigation_enabled", false).apply()
        reload()
        assertEquals(AUTO, quiz.tabletNavigation)
        prefs.edit().putBoolean("tablet_side_navigation_enabled", true).apply()
        reload()
        assertEquals(SIDE, quiz.tabletNavigation)
        for (mode in listOf(BOTTOM, SIDE, AUTO)) {
            quiz.setTabletNavigation(context, mode)
            quiz.setCardAnimationEnabled(context, !quiz.cardAnimationEnabled)
            reload()
            assertEquals(mode, quiz.tabletNavigation)
        }
    }
}
