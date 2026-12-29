package com.yiqiu.shirohaquiz.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.Rule
import com.yiqiu.shirohaquiz.security.TestKeystoreRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CloudRestoreJvmTest {
    @get:Rule val keystore = TestKeystoreRule()

    @Test fun webBackupAcceptsAutoNumbersAndExplicitLabelsButRejectsInvalidNumbers() {
        fun preview(number: String) = QuizRepository.previewBackupBytes(
            """{"kind":"shiroha_quiz_web_full_backup","schemaVersion":1,
                "banks":[{"id":"math","name":"数学","questions":[
                    {"id":"q","number":$number,"question":"根据图（12）填空","type":"SHORT","answer":["二"]},
                    {"id":"r","number":"01-A","question":"写出理由","type":"SHORT","answer":["示例"]}
                ]}]}""".toByteArray()
        )
        assertEquals(1, preview("12").bankCount)
        for (invalid in listOf("true", "1.5", "{}", "[]")) {
            assertThrows(IllegalArgumentException::class.java) { preview(invalid) }
        }
    }

    @Test fun isolatedCloudRestoreSafetyCases() {
        assertEquals(15, QuizRepositoryCloudRestoreSafetyTest(RuntimeEnvironment.getApplication()).runAll())
    }

    @Test fun completeJsonLargerThanImageEntryLimitIsAccepted() {
        val bytes = ("{\"schemaVersion\":3,\"banks\":[]}" + " ".repeat(21 * 1024 * 1024)).toByteArray()
        assertEquals(0, QuizRepository.previewBackupBytes(bytes).bankCount)
    }
}
