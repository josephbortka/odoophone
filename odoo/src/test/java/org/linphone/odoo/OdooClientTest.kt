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

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** [OdooClient] against canned answers of an Odoo database, shaped like the real ones. */
class OdooClientTest {
    /** Answers by "model/method", and the requests that were made. */
    private class FakeOdoo(private val answers: Map<String, String>) : OdooTransport {
        val requests = ArrayList<Pair<String, JSONObject>>()

        override fun invoke(model: String, method: String, body: JSONObject): String {
            requests.add("$model/$method" to body)
            return answers["$model/$method"] ?: throw OdooException("No access to $model")
        }
    }

    private val voipConfig = """
        {"voipConfig": {
            "outboundCallerId": "+13175550164",
            "mainNumber": "+13175550174",
            "outboundNumbers": [],
            "sharedOutboundNumbers": [
                {"number": "+13175550164", "formatted": "+1 317-555-0164", "destinationType": "call_group"},
                {"number": "+13175550170", "formatted": "+1 317-555-0170", "destinationType": "call_flow"}
            ]},
         "settings": {}}
    """
    private val user = """[{"id": 2, "company_id": [1, "Main Company"], "company_ids": [1, 13, 14]}]"""
    private val phoneNumbers = """
        [{"id": 6, "did_number": "+13175550164", "destination_ref": "voip.call.group,1", "x_studio_company_id": [14, "Acme Handyman"]},
         {"id": 4, "did_number": "+13175550170", "destination_ref": "voip.call.flow,1", "x_studio_company_id": [13, "Committee to Elect Joe Smith"]}]
    """
    private val companies = """
        [{"id": 13, "primary_color": "#0F2A44", "secondary_color": "#0E7C99"},
         {"id": 14, "primary_color": false, "secondary_color": "#8A6500"},
         {"id": 1, "primary_color": false, "secondary_color": false}]
    """

    private fun odoo(vararg extra: Pair<String, String>) = FakeOdoo(
        mapOf(
            "res.users/get_current_voip_config" to voipConfig,
            "res.users/context_get" to """{"uid": 2, "lang": "en_US"}""",
            "res.users/read" to user,
            "voip.did.number/search_read" to phoneNumbers,
            "voip.call.group/read" to """[{"id": 1, "display_name": "Acme line"}]""",
            "voip.call.flow/read" to """[{"id": 1, "display_name": "Campaign flow"}]""",
            "res.company/read" to companies
        ) + extra
    )

    @Test
    fun `numbers come with their line, company, color and the default mark`() {
        val numbers = OdooClient(odoo()).fetchNumbers()

        assertEquals(listOf("+13175550164", "+13175550170"), numbers.map { it.number })
        val (acme, campaign) = numbers
        assertEquals("Acme line", acme.lineName)
        assertEquals(14, acme.companyId)
        assertEquals("Acme Handyman", acme.companyName)
        assertTrue(acme.isDefault)
        assertEquals("Committee to Elect Joe Smith", campaign.companyName)
        assertEquals("#0F2A44", campaign.companyColor)
        assertFalse(campaign.isDefault)
    }

    @Test
    fun `a company without primary color uses its secondary color`() {
        val acme = OdooClient(odoo()).fetchNumbers().first()
        assertEquals("#8A6500", acme.companyColor)
    }

    @Test
    fun `numbers still load for a user who cannot read the phone number records`() {
        val numbers = OdooClient(FakeOdoo(mapOf("res.users/get_current_voip_config" to voipConfig))).fetchNumbers()

        assertEquals(2, numbers.size)
        assertEquals("", numbers.first().companyName)
        assertEquals(0, numbers.first().companyId)
    }

    @Test
    fun `the default company is the one of the user, with its color if it has one`() {
        assertEquals(OdooCompany(1, "Main Company", ""), OdooClient(odoo()).fetchDefaultCompany())
    }

    private fun event(conversationId: String, dialed: String) = JSONObject()
        .put("id", 1)
        .put("payload", JSONObject().put("conversation_id", conversationId).put("dialed_extension", dialed).put("status", "Ringing"))

    @Test
    fun `the dialed number of an incoming call is the one of its conversation`() {
        val events = JSONArray()
            .put(event("1700000001.101", "13175550164"))
            .put(event("1700000002.102", "13175550170"))
        val client = OdooClient(odoo("voip.phone.service.event/search_read" to events.toString()))

        assertEquals("13175550170", client.fetchDialedNumber("1700000002.102"))
        assertNull(client.fetchDialedNumber("1700000009.1"))
    }

    @Test
    fun `an event payload read as text works too`() {
        val events = JSONArray().put(
            JSONObject().put("id", 1).put("payload", """{"conversation_id": "42.1", "dialed_extension": "13175550164"}""")
        )
        val client = OdooClient(odoo("voip.phone.service.event/search_read" to events.toString()))

        assertEquals("13175550164", client.fetchDialedNumber("42.1"))
    }

    @Test
    fun `only one event is asked for, the one of this call`() {
        val fake = odoo("voip.phone.service.event/search_read" to "[]")
        OdooClient(fake).fetchDialedNumber("42.1")

        val request = fake.requests.single().second
        assertEquals(
            """[["event_type","=","call_created"],["payload","ilike","42.1"]]""",
            request.getJSONArray("domain").toString()
        )
        assertEquals(1, request.getInt("limit"))
        assertEquals("""["payload"]""", request.getJSONArray("fields").toString())
    }

    @Test
    fun `an event of another call that Odoo returned anyway is not used`() {
        val events = JSONArray().put(event("142.10", "13175550170"))
        val client = OdooClient(odoo("voip.phone.service.event/search_read" to events.toString()))

        assertNull(client.fetchDialedNumber("42.1"))
    }
}
