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

import android.media.ToneGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DialPadTonesTest {
    @Test
    fun `each digit has its own tone`() {
        assertEquals(ToneGenerator.TONE_DTMF_0, DialPadTones.toneOf('0'))
        assertEquals(ToneGenerator.TONE_DTMF_5, DialPadTones.toneOf('5'))
        assertEquals(ToneGenerator.TONE_DTMF_9, DialPadTones.toneOf('9'))
        assertEquals(10, ('0'..'9').map { DialPadTones.toneOf(it) }.toSet().size)
    }

    @Test
    fun `star and hash have tones, other keys have none`() {
        assertEquals(ToneGenerator.TONE_DTMF_S, DialPadTones.toneOf('*'))
        assertEquals(ToneGenerator.TONE_DTMF_P, DialPadTones.toneOf('#'))
        assertNull(DialPadTones.toneOf('+'))
        assertNull(DialPadTones.toneOf('a'))
    }
}
