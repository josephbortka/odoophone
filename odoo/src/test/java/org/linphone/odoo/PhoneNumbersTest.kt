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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {
    @Test
    fun `an outside number is dialable whatever its punctuation`() {
        assertEquals("13175550100", PhoneNumbers.dialable("+13175550100", 7))
        assertEquals("3175550100", PhoneNumbers.dialable("(317) 555-0100", 7))
    }

    @Test
    fun `extensions, SIP usernames and nothing are not dialable`() {
        assertNull(PhoneNumbers.dialable("1000", 7))
        assertNull(PhoneNumbers.dialable("odoo-admin-example-c-2", 7))
        assertNull(PhoneNumbers.dialable(null, 7))
    }

    @Test
    fun `the same number matches with or without country code`() {
        assertTrue(PhoneNumbers.sameNumber("+13175550164", "3175550164"))
        assertTrue(PhoneNumbers.sameNumber("+1 317-555-0164", "13175550164"))
        assertFalse(PhoneNumbers.sameNumber("+13175550164", "+13175550170"))
        assertFalse(PhoneNumbers.sameNumber("", ""))
    }

    @Test
    fun `a number is found in a SIP header or a dialed extension`() {
        assertTrue(PhoneNumbers.containsNumber("13175550164", "+13175550164"))
        assertTrue(PhoneNumbers.containsNumber("<sip:+13175550164@sip.example.com>;reason=unconditional", "+13175550164"))
        assertFalse(PhoneNumbers.containsNumber("sip:odoo-admin-example-c-2@192.0.2.1", "+13175550164"))
    }

    @Test
    fun `a short number is never searched, it would match by accident`() {
        assertFalse(PhoneNumbers.containsNumber("sip:1000@192.0.2.1000", "1000"))
    }
}
