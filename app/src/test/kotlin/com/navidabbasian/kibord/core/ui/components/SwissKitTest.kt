package com.navidabbasian.kibord.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwissKitTest {

    @Test
    fun stripEmoji_removesEmojiAndTidiesSpaces() {
        assertEquals("هستیم", "هستیم 💜".stripEmoji())
        assertEquals("۴ تا ۸ نفر", "👥 ۴ تا ۸ نفر".stripEmoji())
        assertEquals("بریم بازی!", "بریم بازی! 🎮".stripEmoji())
        assertEquals("تنظیمات", "تنظیمات ⚙️".stripEmoji())
        assertEquals("سلام خوبی؟", "سلام ❤️ خوبی؟".stripEmoji())
    }

    @Test
    fun stripEmoji_removesWholeZwjSequence() {
        assertEquals("", "👨‍👩‍👧‍👦".stripEmoji())
    }

    @Test
    fun stripEmoji_keepsPlainTextAndTextGlyphsUntouched() {
        val plain = listOf("کلمه‌ی نفوذی", "۱۲۳", "✓ تایید", "★ ویژه", "▼", "  فاصله‌ها  ")
        plain.forEach { assertEquals(it, it.stripEmoji()) }
    }

    @Test
    fun hasEmoji_detectsOnlyRealEmoji() {
        assertTrue("🏆".hasEmoji())
        assertTrue("⭐".hasEmoji())
        assertTrue("⚙️".hasEmoji())
        assertFalse("سلام".hasEmoji())
        assertFalse("✓".hasEmoji())
        assertFalse("".hasEmoji())
    }
}
