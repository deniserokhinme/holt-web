package dev.erokhin.holt.web.util

import android.view.KeyEvent

/** The remote's OK, and the keys that act as it (Enter on a keyboard or a phone remote app). */
val OK_KEYS: Set<Int> = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)

fun isOkKey(code: Int): Boolean = code in OK_KEYS
