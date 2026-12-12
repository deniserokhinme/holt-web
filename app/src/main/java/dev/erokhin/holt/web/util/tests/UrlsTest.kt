package dev.erokhin.holt.web.util.tests

import dev.erokhin.holt.web.util.hostOf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UrlsTest {
    @Test
    fun theHostOfAnAddress() {
        assertEquals("www.example.com", hostOf("https://www.example.com/a/b?c=d#e"))
        assertEquals("localhost", hostOf("http://localhost:8080/"))
    }

    @Test
    fun textWithoutAHostStaysAsItIs() {
        assertEquals("not an address", hostOf("not an address"))
        assertEquals("about:config", hostOf("about:config"))
    }
}
