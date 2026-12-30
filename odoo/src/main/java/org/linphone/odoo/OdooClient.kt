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

import android.util.Base64
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

/**
 * Minimal client for Odoo's JSON-2 API (POST /json/2/<model>/<method>, API key as bearer token).
 * Everything the module knows about Odoo's data model lives in this file, see README.md.
 */
class OdooClient(private val transport: OdooTransport) {
    constructor(baseUrl: String, apiKey: String) : this(OdooHttp(baseUrl, apiKey))

    companion object {
        private const val TAG = "OdooCallerId"

        /**
         * Custom many2one field to res.company on voip.did.number: the company (or branch) a
         * phone number belongs to. Odoo has no such field out of the box, see README.md.
         */
        const val COMPANY_FIELD = "x_studio_company_id"
    }

    /** Without this context Odoo only gives access to the user's current company. */
    private val allCompaniesContext: JSONObject by lazy {
        JSONObject().put("allowed_company_ids", user.getJSONArray("company_ids"))
    }

    /** What Odoo's phone number record (voip.did.number) says about a number. */
    private class Line(val lineName: String, val companyId: Int, val companyName: String, val companyColor: String)

    /** Blocking. Returns the numbers the current user may call from, as Odoo's own softphone sees them. */
    fun fetchNumbers(): List<OdooNumber> {
        val config = JSONObject(call("res.users", "get_current_voip_config", JSONObject()))
            .getJSONObject("voipConfig")
        val defaultNumber = config.optString("outboundCallerId").ifEmpty { config.optString("mainNumber") }

        val lines = try {
            fetchLines()
        } catch (e: Exception) {
            // Needs read access on the phone configuration, names are a nice-to-have
            Log.w(TAG, "Failed to read the phone number records: ${e.message}")
            emptyMap()
        }

        val result = LinkedHashMap<String, OdooNumber>()
        for ((key, personal) in listOf("outboundNumbers" to true, "sharedOutboundNumbers" to false)) {
            val array = config.optJSONArray(key) ?: continue
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val number = o.optString("number")
                if (number.isEmpty() || result.containsKey(number)) continue
                val line = lines[number]
                result[number] = OdooNumber(
                    number = number,
                    formatted = o.optString("formatted").ifEmpty { number },
                    destinationType = if (personal) "personal" else o.optString("destinationType", "shared"),
                    lineName = line?.lineName.orEmpty(),
                    companyId = line?.companyId ?: 0,
                    companyName = line?.companyName.orEmpty(),
                    companyColor = line?.companyColor.orEmpty(),
                    isDefault = number == defaultNumber
                )
            }
        }
        return result.values.toList()
    }

    /**
     * Blocking. Number -> logo (image file bytes) of the company set on the number in Odoo
     * ([COMPANY_FIELD]). Numbers without a company, or whose company has no logo, get none.
     */
    fun fetchCompanyLogos(numbers: List<OdooNumber>): Map<String, ByteArray> {
        val companyIds = numbers.map { it.companyId }.filter { it != 0 }.toSet()
        if (companyIds.isEmpty()) return emptyMap()

        val companies = JSONArray(
            call(
                "res.company",
                "read",
                JSONObject()
                    .put("ids", JSONArray(companyIds))
                    .put("fields", JSONArray().put("logo"))
                    .put("context", allCompaniesContext)
            )
        )
        val logoOfCompany = HashMap<Int, ByteArray>()
        for (i in 0 until companies.length()) {
            val company = companies.getJSONObject(i)
            val logo = binaryContent(company.opt("logo")) ?: continue
            try {
                logoOfCompany[company.getInt("id")] = Base64.decode(logo, Base64.DEFAULT)
            } catch (e: IllegalArgumentException) {
                // Not an image we can use
            }
        }
        return numbers.mapNotNull { number -> logoOfCompany[number.companyId]?.let { number.number to it } }.toMap()
    }

    /** Number -> its line name and company, from the active phone number records. */
    private fun fetchLines(): Map<String, Line> {
        val records = try {
            searchActiveNumbers("did_number", "destination_ref", COMPANY_FIELD)
        } catch (e: OdooException) {
            // This database doesn't have the company field
            searchActiveNumbers("did_number", "destination_ref")
        }

        val destinations = HashMap<String, String>() // number -> "model,id"
        val companies = HashMap<String, Pair<Int, String>>() // number -> company id and name
        for (i in 0 until records.length()) {
            val record = records.getJSONObject(i)
            val number = record.optString("did_number")
            val destination = record.optString("destination_ref")
            if (destination.contains(',')) destinations[number] = destination
            // A many2one is read as [id, "name"], or false when empty
            record.optJSONArray(COMPANY_FIELD)?.let { companies[number] = it.getInt(0) to it.optString(1) }
        }

        // Display name of the call flow, call group, queue or user each number rings
        val displayNames = HashMap<String, String>() // "model,id" -> display name
        for ((model, modelDestinations) in destinations.values.toSet().groupBy { it.substringBefore(',') }) {
            val ids = JSONArray()
            modelDestinations.forEach { ids.put(it.substringAfter(',').toInt()) }
            try {
                val destinationRecords = JSONArray(
                    call(model, "read", JSONObject().put("ids", ids).put("fields", JSONArray().put("display_name")))
                )
                for (i in 0 until destinationRecords.length()) {
                    val o = destinationRecords.getJSONObject(i)
                    displayNames["$model,${o.getInt("id")}"] = o.optString("display_name")
                }
            } catch (e: Exception) {
                // Skip what this user can't read
            }
        }

        val colors = try {
            fetchCompanyColors(companies.values.map { it.first }.toSet())
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read the company colors: ${e.message}")
            emptyMap()
        }

        return (destinations.keys + companies.keys).associateWith { number ->
            Line(
                lineName = displayNames[destinations[number]].orEmpty(),
                companyId = companies[number]?.first ?: 0,
                companyName = companies[number]?.second.orEmpty(),
                companyColor = colors[companies[number]?.first].orEmpty()
            )
        }
    }

    /** Company id -> its brand color as "#RRGGBB": the primary color of its documents, else the secondary one. */
    private fun fetchCompanyColors(companyIds: Set<Int>): Map<Int, String> {
        if (companyIds.isEmpty()) return emptyMap()
        val companies = JSONArray(
            call(
                "res.company",
                "read",
                JSONObject()
                    .put("ids", JSONArray(companyIds))
                    .put("fields", JSONArray().put("primary_color").put("secondary_color"))
                    .put("context", allCompaniesContext)
            )
        )
        val colors = HashMap<Int, String>()
        for (i in 0 until companies.length()) {
            val company = companies.getJSONObject(i)
            // An empty char field is read as false
            val color = listOf("primary_color", "secondary_color")
                .map { company.optString(it) }
                .firstOrNull { it.startsWith("#") } ?: continue
            colors[company.getInt("id")] = color
        }
        return colors
    }

    private fun searchActiveNumbers(vararg fields: String): JSONArray = JSONArray(
        call(
            "voip.did.number",
            "search_read",
            JSONObject()
                .put("domain", JSONArray().put(JSONArray().put("state").put("=").put("active")))
                .put("fields", JSONArray(fields))
        )
    )

    /** Ids of all the companies the owner of the API key has access to. */
    /**
     * The number an incoming call was dialed on, as digits (e.g. "13175550164"), or null if Odoo
     * does not know it (yet). [conversationId] is the `X-Odoo-Conversation-Id` header of the call.
     *
     * The call itself does not carry the dialed number. Odoo's log of PBX events does, in the
     * `dialed_extension` of the events of that conversation, the first of which are written
     * about a second before the phone rings.
     *
     * Odoo does the filtering: only one event is asked for, a "call created" one whose payload
     * contains [conversationId], so nothing about other calls reaches the phone. The answer is
     * checked again here, as "contains" could in theory match another field of the payload.
     */
    fun fetchDialedNumber(conversationId: String): String? {
        val events = JSONArray(
            call(
                "voip.phone.service.event",
                "search_read",
                JSONObject()
                    .put(
                        "domain",
                        JSONArray()
                            .put(JSONArray().put("event_type").put("=").put("call_created"))
                            .put(JSONArray().put("payload").put("ilike").put(conversationId))
                    )
                    .put("fields", JSONArray().put("payload"))
                    .put("order", "id desc")
                    .put("limit", 1)
            )
        )
        for (i in 0 until events.length()) {
            // A json field is read as an object, or as its text on older versions
            val payload = events.getJSONObject(i).opt("payload").let {
                it as? JSONObject ?: (it as? String)?.let { text -> JSONObject(text) }
            } ?: continue
            if (payload.optString("conversation_id") != conversationId) continue
            val dialed = payload.optString("dialed_extension")
            if (dialed.isNotEmpty()) return dialed
        }
        return null
    }

    /** The record of the user the API key belongs to: `company_id` (default company) and `company_ids`. */
    private val user: JSONObject by lazy {
        val userId = JSONObject(call("res.users", "context_get", JSONObject())).getInt("uid")
        val fields = JSONArray().put("company_id").put("company_ids")
        JSONArray(call("res.users", "read", JSONObject().put("ids", JSONArray().put(userId)).put("fields", fields)))
            .getJSONObject(0)
    }

    /** The default company of the user in Odoo, the one the app takes its colors from unless told otherwise. */
    fun fetchDefaultCompany(): OdooCompany {
        // A many2one is read as [id, display name]
        val company = user.getJSONArray("company_id")
        val id = company.getInt(0)
        return OdooCompany(id, company.optString(1), fetchCompanyColors(setOf(id))[id].orEmpty())
    }

    /**
     * Base64 content of a binary field as read through the API: a plain string on older Odoo
     * versions, an object with a "content" key on newer ones, false when empty.
     */
    private fun binaryContent(value: Any?): String? = when (value) {
        is String -> value
        is JSONObject -> value.optString("content")
        else -> null
    }?.ifEmpty { null }

    private fun call(model: String, method: String, body: JSONObject): String = transport(model, method, body)
}

/** Calls a method of a model of an Odoo database and returns the answer as text. Throws [OdooException] if Odoo refuses. */
typealias OdooTransport = (model: String, method: String, body: JSONObject) -> String

/** Odoo's JSON-2 API over HTTPS: `POST <address>/json/2/<model>/<method>`, with the API key as bearer token. */
internal class OdooHttp(baseUrl: String, private val apiKey: String) : OdooTransport {
    private val base = baseUrl.trim().trimEnd('/')

    override fun invoke(model: String, method: String, body: JSONObject): String {
        val connection = URL("$base/json/2/$model/$method").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "bearer $apiKey")
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(body.toString().toByteArray()) }

            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = try {
                    JSONObject(text).optString("message")
                } catch (e: Exception) {
                    ""
                }
                throw OdooException(message.ifEmpty { "HTTP $code" })
            }
            return text
        } finally {
            connection.disconnect()
        }
    }
}

class OdooException(message: String) : Exception(message)
