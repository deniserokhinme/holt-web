package dev.erokhin.holt.web.data.tests

import dev.erokhin.holt.web.data.KeyMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyMapDefaultsTest {
    @Test fun encodedBindingsReadBackTheSame() {
        assertEquals(KeyMap.DEFAULTS, KeyMap.decode(KeyMap.encode(KeyMap.DEFAULTS)))
    }

    @Test fun theControllerIsPartOfTheDefaults() {
        assertTrue(KeyMap.DEFAULTS.entries.containsAll(KeyMap.GAMEPAD_DEFAULTS.entries))
    }
}
