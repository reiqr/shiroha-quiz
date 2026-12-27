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

    @Test fun restoreKeepsTextAndOptionImagesAndPreservesTheOriginalAttempt() {
        val first = "data:image/png;base64,QUJD"
        val second = "data:image/jpeg;base64,RA=="
        val banks = """[{"id":"b","name":"练习","questions":[
            {"id":"q","question":"选择（B）或（A）？","answer":["A"],"options":[
                {"key":"A","text":"普通文字"},
                {"key":"B","text":"![原图]($first)","images":[]},
                {"key":"C","text":"示意图","images":[{"src":"$first"},"$second"],"dataUrl":"$first"},
                {"key":"D","text":"其他","images":["broken"]}
            ]}
        ]}]"""
        val records = """[{"id":"r","bankId":"b","questionResults":[{"question":{
            "id":"q","question":"旧题(A)","answer":["A"],
            "options":{"A":{"text":"原选项","dataUri":"$second"},"B":"文字"}
        },"userAnswer":["A"]}]}]"""
        prefs.edit().putString("banks", banks).putString("study_records", records).commit()
        QuizRepository.init(app)

        val current = QuizRepository.banks.single().questions.single()
        assertEquals("选择（B）或？", current.question)
        assertEquals(listOf(
            "普通文字", "![原图]($first)", "示意图 ![选项图]($first) ![选项图]($second)",
            "其他 [选项图片无效，请重新添加]"
        ), current.options.map { it.text })
        val snapshot = QuizRepository.studyRecords.single().questionResults.single().question
        assertEquals("旧题", snapshot.question)
        assertEquals("原选项 ![选项图]($second)", snapshot.options.single { it.key == "A" }.text)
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
