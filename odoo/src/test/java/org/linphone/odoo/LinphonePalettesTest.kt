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

import org.junit.Assert.assertEquals
import org.junit.Test

class LinphonePalettesTest {
    @Test
    fun `Odoo's purple gives plum`() {
        assertEquals("plum", LinphonePalettes.nearestTo(OdooTheme.ODOO_PURPLE))
    }

    @Test
    fun `a color gets the palette nearest in hue`() {
        assertEquals("mineral_blue", LinphonePalettes.nearestTo(0x0F2A44)) // navy
        assertEquals("orange", LinphonePalettes.nearestTo(0xFF5E00)) // Linphone's own orange
        assertEquals("mint", LinphonePalettes.nearestTo(0x2E8B57)) // sea green
        assertEquals("honey", LinphonePalettes.nearestTo(0xF5B800)) // gold
    }

    @Test
    fun `hues wrap around, a red just under 360 degrees is next to coral`() {
        assertEquals("coral", LinphonePalettes.nearestTo(0xFF0010)) // 356 degrees, coral is at 5
    }

    @Test
    fun `grays and near blacks give the neutral palette`() {
        assertEquals("titanium", LinphonePalettes.nearestTo(0x2B2B2B)) // charcoal
        assertEquals("titanium", LinphonePalettes.nearestTo(0xAEAFAF)) // light gray
        assertEquals("titanium", LinphonePalettes.nearestTo(0x000000))
        assertEquals("titanium", LinphonePalettes.nearestTo(0x1A0505)) // too dark to tell its hue
    }

    @Test
    fun `the alpha channel is ignored`() {
        assertEquals(LinphonePalettes.nearestTo(0x0F2A44), LinphonePalettes.nearestTo(0xFF0F2A44.toInt()))
    }
}
