package com.yiqiu.shirohaquiz.state

import android.content.ContextWrapper
import android.content.SharedPreferences
import com.yiqiu.shirohaquiz.R
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONException
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class StartupRestoreTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val prefs get() = app.getSharedPreferences("shiroha_quiz_native", 0)

    @Before @After fun reset() {
        QuizRepository.resetForTesting()
        prefs.edit().clear().commit()
        app.getSharedPreferences("startup_appearance", 0).edit().clear().commit()
    }

    @Test fun malformedCollectionDoesNotTriggerMigrationOrPreventRetry() {
        val banks = """[{"id":"kept","name":"原题库","questions":[]}]"""
        prefs.edit().putString("banks", banks).putString("wrong_book", "[").commit()
        assertThrows(JSONException::class.java) { QuizRepository.init(app) }
        assertEquals(banks, prefs.getString("banks", null))
        assertEquals("[", prefs.getString("wrong_book", null))
        assertFalse(prefs.contains("question_id_integrity_migration_version"))
        prefs.edit().putString("wrong_book", "[]").commit()
        QuizRepository.init(app)
        assertEquals("kept", QuizRepository.banks.single().id)
    }

    @Test fun upgradeRespectsOptOutThenReadsAppearanceBeforeOpeningBanks() {
        prefs.edit().putBoolean("startup_splash_enabled", false)
            .putBoolean("dark_theme_enabled", true).commit()
        QuizRepository.init(app) { show, dark ->
            assertFalse(show)
            assertEquals(true, dark)
        }
        QuizRepository.setStartupSplashEnabled(app, true)
        QuizRepository.setAppearance(system = true)
        QuizRepository.resetForTesting()
        var appearanceRead = false
        val context = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                if (name == "shiroha_quiz_native") assertTrue(appearanceRead)
                return super.getSharedPreferences(name, mode)
            }
        }
        QuizRepository.init(context) { show, dark ->
            assertTrue(show)
            assertNull(dark)
            appearanceRead = true
        }
        assertTrue(appearanceRead)
    }

    @Test fun systemLaunchUsesTransparentIconAndPlainBackground() {
        val theme = app.resources.newTheme()
        theme.applyStyle(R.style.Theme_ShirohaQuiz_NativeStarting, true)
        val value = android.util.TypedValue()
        assertTrue(theme.resolveAttribute(androidx.core.splashscreen.R.attr.windowSplashScreenAnimatedIcon, value, true))
        assertEquals(R.drawable.splash_blank, value.resourceId)
        assertTrue(theme.resolveAttribute(android.R.attr.windowBackground, value, true))
        assertEquals(R.color.native_startup_background, value.resourceId)
    }

    @Test fun overlappingStartsRestoreOnceAndBothSeeLoadedData() {
        val context = app
        prefs.edit().putBoolean("shiroha_mode_enabled", false)
            .putString("banks", """[{"id":"b","name":"练习","questions":[]}]""").commit()
        val pool = Executors.newFixedThreadPool(2)
        val restores = AtomicInteger()
        val start = CountDownLatch(2)
        try {
            val results = List(2) {
                pool.submit<String> {
                    start.countDown()
                    check(start.await(5, TimeUnit.SECONDS))
                    QuizRepository.init(context) { splash, _ ->
                        assertFalse(splash)
                        restores.incrementAndGet()
                    }
                    QuizRepository.banks.single().id
                }
            }
            results.forEach { assertEquals("b", it.get(15, TimeUnit.SECONDS)) }
            assertEquals(1, restores.get())
        } finally {
            pool.shutdownNow()
        }
    }
}
