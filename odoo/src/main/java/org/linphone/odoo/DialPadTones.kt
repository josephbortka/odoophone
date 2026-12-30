/*
 * Copyright (c) 2026 Joseph Bortka.
 *
 * This file is part of OdooPhone, a fork of linphone-android
 * (see https://www.linphone.org).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package org.linphone.odoo

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log

/**
 * The beep of each key of the dial pad while typing a number, outside of a call.
 *
 * Linphone asks its calling library for these tones, and the library opens a new sound output
 * for each key: that takes about a quarter of a second and the output then lingers for a
 * second, so at normal typing speed only the first key of a burst is heard. Android's own tone
 * generator, which phone dialers use, keeps one output and answers at once.
 *
 * Tones during a call are not handled here: those are sent to the other side by the library.
 */
object DialPadTones {
    private const val TAG = "OdooCallerId"

    /** Long enough to be heard on a quick tap, short enough not to overlap the next key. */
    private const val TONE_MS = 120

    /** Out of 100. Android's dialer plays its key tones at this level. */
    private const val VOLUME = 80

    private val generator: ToneGenerator? by lazy {
        try {
            ToneGenerator(AudioManager.STREAM_DTMF, VOLUME)
        } catch (e: RuntimeException) {
            Log.w(TAG, "No tone generator, leaving the dial pad tones to Linphone", e)
            null
        }
    }

    /** Whether this plays the dial pad's tones. If not, Linphone's own way is to be used. */
    val available: Boolean
        get() = generator != null

    /** Plays the tone of [key] ('0' to '9', '*', '#'). False if it was not played. */
    fun play(key: Char): Boolean {
        val tone = toneOf(key) ?: return false
        return generator?.startTone(tone, TONE_MS) ?: false
    }

    /** Android's tone for a key of the dial pad, null if the key has none. */
    internal fun toneOf(key: Char): Int? = when (key) {
        in '0'..'9' -> ToneGenerator.TONE_DTMF_0 + (key - '0')
        '*' -> ToneGenerator.TONE_DTMF_S
        '#' -> ToneGenerator.TONE_DTMF_P
        else -> null
    }
}
