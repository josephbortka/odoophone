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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OdooNumberTest {
    private val campaign = OdooNumber(
        number = "+13175550170",
        formatted = "+1 317-555-0170",
        destinationType = "call_flow",
        lineName = "Joe Smith campaign",
        companyId = 13,
        companyName = "Committee to Elect Joe Smith",
        companyColor = "#0F2A44",
        isDefault = true
    )

    @Test
    fun `numbers survive being saved and read back`() {
        val other = campaign.copy(number = "+13175550164", companyId = 0, companyName = "", companyColor = "", isDefault = false)
        val saved = OdooNumber.listToJson(listOf(campaign, other))
        assertEquals(listOf(campaign, other), OdooNumber.listFromJson(saved))
    }

    @Test
    fun `nothing saved, or something unreadable, is an empty list`() {
        assertTrue(OdooNumber.listFromJson(null).isEmpty())
        assertTrue(OdooNumber.listFromJson("not json").isEmpty())
    }

    @Test
    fun `a company survives being saved and read back`() {
        val company = OdooCompany(13, "Committee to Elect Joe Smith", "#0F2A44")
        assertEquals(company, OdooCompany.fromJson(company.toJson()))
        assertNull(OdooCompany.fromJson(null))
    }
}
