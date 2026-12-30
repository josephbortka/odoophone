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

import org.json.JSONObject

/** A company of the Odoo database (`res.company`), as far as the color scheme needs it. */
data class OdooCompany(
    /** Id of the `res.company` record. */
    val id: Int,
    /** Name of the company, e.g. "Committee to Elect Joe Smith". */
    val name: String,
    /** Brand color as "#RRGGBB" (its primary_color, else secondary_color). Empty if none. */
    val color: String
) {
    fun toJson(): String = JSONObject().put("id", id).put("name", name).put("color", color).toString()

    companion object {
        fun fromJson(json: String?): OdooCompany? = try {
            if (json.isNullOrEmpty()) null else JSONObject(json).let {
                OdooCompany(it.getInt("id"), it.optString("name"), it.optString("color"))
            }
        } catch (e: Exception) {
            null
        }
    }
}
