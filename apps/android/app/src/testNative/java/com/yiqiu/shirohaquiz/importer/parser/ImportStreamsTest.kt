package com.yiqiu.shirohaquiz.importer.parser

import java.nio.charset.Charset
import org.junit.Assert.*
import org.junit.Test

class ImportStreamsTest {
    @Test fun textDecodePreservesJsonAndHandlesLegacyFiles() {
        val json = """{"question":"全角Ａ，中文：例题"}"""
        for (charset in listOf(Charsets.UTF_8, Charset.forName("GB18030"))) {
            assertEquals(json, readImportText(true) { json.byteInputStream(charset) })
        }
        assertEquals("1. 例题", readImportText(false) { "\uFEFF1． 例题".byteInputStream() })
    }

    @Test fun actualBytesAreCheckedEvenWithoutReportedSize() {
        assertEquals(3, LimitedImportStream("abc".byteInputStream(), 3).readBytes().size)
        assertThrows(IllegalArgumentException::class.java) {
            LimitedImportStream("abcd".byteInputStream(), 3).readBytes()
        }
    }
}
