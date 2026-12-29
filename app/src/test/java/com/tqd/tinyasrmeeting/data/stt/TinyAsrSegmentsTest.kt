package com.tqd.tinyasrmeeting.data.stt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TinyAsrSegmentsTest {

    @Test
    fun groupsTinyparParagraphBreaksAndJoinFlags() {
        val words = listOf(
            NativeWord("Hôm", 0.1f, 0.3f, false),
            NativeWord("nay", 0.3f, 0.5f, false),
            NativeWord("chốt", 0.5f, 0.8f, false),
            NativeWord("CRM", 0.8f, 1.1f, false),
            NativeWord(".", 1.1f, 1.2f, true),
            NativeWord("\n\n", 1.2f, 1.2f, true),
            NativeWord("Anh", 1.5f, 1.7f, false),
            NativeWord("Minh", 1.7f, 2.0f, false),
            NativeWord("phụ", 2.0f, 2.2f, false),
            NativeWord("trách", 2.2f, 2.5f, false),
            NativeWord(".", 2.5f, 2.6f, true)
        )

        val segments = TinyAsrEngine.buildSegments(words)
        assertEquals(2, segments.size)
        assertEquals("Hôm nay chốt CRM.", segments[0].text)
        assertEquals(0.1f, segments[0].startSec, 0.01f)
        assertEquals("Anh Minh phụ trách.", segments[1].text)
        assertTrue(segments[1].startSec >= segments[0].endSec)
    }
}
