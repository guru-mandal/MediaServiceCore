package com.liskovsoft.youtubeapi.next.v2

import com.liskovsoft.youtubeapi.next.v2.gen.wholeCount
import org.junit.Assert.assertEquals
import org.junit.Test

/** MEETUBE(exact counts): the whole view count read from /next's long text. */
class WholeCountTest {
    @Test
    fun readsTheWholeNumberOnly() {
        assertEquals(738123, wholeCount("738,123 views", "738K views"))
        assertEquals(1234567, wholeCount("1.234.567 Aufrufe", "1,2 Mio. Aufrufe"))
        assertEquals(1234567, wholeCount("1\u00A0234\u00A0567 vues", "1,2 M de vues"))
        assertEquals(1234567, wholeCount("12,34,567 views", "12 lakh views"))
        assertEquals(42, wholeCount("42 views", "42"))
        assertEquals(-1, wholeCount("738K views", "738K views"))
        assertEquals(-1, wholeCount("738K views", null))
        assertEquals(-1, wholeCount("1.2 million views", null))
        assertEquals(-1, wholeCount("No views", null))
        assertEquals(-1, wholeCount(null, "738K views"))
    }
}
