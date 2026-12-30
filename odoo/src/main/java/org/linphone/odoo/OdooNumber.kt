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

/** One company phone number (DID) as known by Odoo. */
data class OdooNumber(
    /** E.164, e.g. +13175550100. */
    val number: String,
    /** Localized display form, e.g. +1 317-555-0100. */
    val formatted: String,
    /** What the number rings in Odoo: personal, call_group, queue, ivr or call_flow. */
    val destinationType: String,
    /**
     * Display name of the call flow, call group, queue or user the number rings in Odoo,
     * e.g. "Joe Smith campaign". This is what tells the lines apart. May be empty.
     */
    val lineName: String,
    /** Id of the company (res.company) set on the number in Odoo, 0 if none. */
    val companyId: Int,
    /** Name of that company, e.g. "Committee to Elect Joe Smith". Empty if none. */
    val companyName: String,
    /** Brand color of that company as "#RRGGBB" (its primary_color, else secondary_color). Empty if none. */
    val companyColor: String,
    /** The one the PBX uses when no caller ID is selected. */
    val isDefault: Boolean
) {
    fun toJson(): JSONObject = JSONObject()
        .put("number", number)
        .put("formatted", formatted)
        .put("destinationType", destinationType)
        .put("lineName", lineName)
        .put("companyId", companyId)
        .put("companyName", companyName)
        .put("companyColor", companyColor)
        .put("isDefault", isDefault)

    companion object {
        fun fromJson(o: JSONObject) = OdooNumber(
            o.optString("number"),
            o.optString("formatted"),
            o.optString("destinationType"),
            o.optString("lineName"),
            o.optInt("companyId"),
            o.optString("companyName"),
            o.optString("companyColor"),
            o.optBoolean("isDefault")
        )

        fun listToJson(list: List<OdooNumber>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(json: String?): List<OdooNumber> {
            if (json.isNullOrEmpty()) return emptyList()
            return try {
                val array = JSONArray(json)
                (0 until array.length()).map { fromJson(array.getJSONObject(it)) }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}
