package com.navidabbasian.kibord.core

import com.navidabbasian.kibord.core.util.formatMillisAsClock
import com.navidabbasian.kibord.core.util.toPersianDigits
import org.junit.Assert.assertEquals
import org.junit.Test

class PersianFormatTest {
    @Test fun digitsAreConverted() {
        assertEquals("۰۱۲۳۴۵۶۷۸۹", "0123456789".toPersianDigits())
        assertEquals("۴۲", 42.toPersianDigits())
        assertEquals("۱۲۳۴۵۶۷۸۹۰", 1234567890L.toPersianDigits())
    }

    @Test fun nonDigitsAreKept() {
        assertEquals("امتیاز: ۷", "امتیاز: 7".toPersianDigits())
    }

    @Test fun clockFormatsMinutesAndSeconds() {
        assertEquals("۱:۰۵", formatMillisAsClock(65_000))
        assertEquals("۰:۰۰", formatMillisAsClock(0))
        assertEquals("۱۰:۰۰", formatMillisAsClock(600_000))
    }

    @Test fun clockClampsNegative() {
        assertEquals("۰:۰۰", formatMillisAsClock(-5_000))
    }
}
