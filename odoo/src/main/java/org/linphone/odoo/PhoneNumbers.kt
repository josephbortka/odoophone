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

/** Comparing phone numbers that are written in different ways: "+1 317-555-0164", "13175550164", "(317) 555-0164". */
internal object PhoneNumbers {
    /** Digits of [username] if it looks like an outside phone number of at least [minDigits] digits, else null. */
    fun dialable(username: String?, minDigits: Int): String? {
        val cleaned = username.orEmpty().filterNot { it in " -().".toCharArray() }
        if (!Regex("^\\+?\\d+$").matches(cleaned)) return null
        val digits = cleaned.trimStart('+')
        return if (digits.length >= minDigits) digits else null
    }

    /** Whether [a] and [b] are the same number, with or without country code. */
    fun sameNumber(a: String, b: String): Boolean {
        val da = a.filter(Char::isDigit)
        val db = b.filter(Char::isDigit)
        return da.isNotEmpty() && (da == db || (da.length >= 10 && db.length >= 10 && da.takeLast(10) == db.takeLast(10)))
    }

    /** Whether [number] appears in [haystack], e.g. a SIP header or a dialed extension. */
    fun containsNumber(haystack: String, number: String): Boolean {
        val digits = number.filter(Char::isDigit)
        if (digits.length < 7) return false
        return haystack.filter(Char::isDigit).contains(digits.takeLast(10))
    }
}
