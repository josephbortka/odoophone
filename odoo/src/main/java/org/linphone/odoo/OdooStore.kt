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

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import kotlin.concurrent.thread
import org.json.JSONObject

/** Settings and cached Odoo data. The API key is kept in encrypted preferences. */
class OdooStore private constructor(context: Context) {
    companion object {
        private const val TAG = "OdooCallerId"
        private const val STALE_AFTER_MS = 60 * 60 * 1000L

        const val COLOR_SCHEME_DEFAULT_COMPANY = "default_company"
        const val COLOR_SCHEME_ODOO = "odoo"

        @Volatile
        private var instance: OdooStore? = null

        fun get(context: Context): OdooStore = instance ?: synchronized(this) {
            instance ?: OdooStore(context.applicationContext).also { instance = it }
        }
    }

    private val prefs: SharedPreferences = try {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context,
            "odoo_caller_id",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        Log.w(TAG, "Encrypted preferences unavailable, using private ones", e)
        context.getSharedPreferences("odoo_caller_id_plain", Context.MODE_PRIVATE)
    }

    private val logosDir = File(context.filesDir, "odoo_company_logos")

    @Volatile
    private var refreshing = false

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", true)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()

    var showLine: Boolean
        get() = prefs.getBoolean("show_line", true)
        set(value) = prefs.edit().putBoolean("show_line", value).apply()

    var baseUrl: String
        get() = prefs.getString("base_url", "").orEmpty()
        set(value) = prefs.edit().putString("base_url", value.trim()).apply()

    var apiKey: String
        get() = prefs.getString("api_key", "").orEmpty()
        set(value) = prefs.edit().putString("api_key", value.trim()).apply()

    /**
     * Whose colors the app takes: [COLOR_SCHEME_DEFAULT_COMPANY] (the user's default company in
     * Odoo), [COLOR_SCHEME_ODOO] (Odoo's purple) or the id of a company of [numbers].
     */
    var colorScheme: String
        get() = prefs.getString("color_scheme", COLOR_SCHEME_DEFAULT_COMPANY) ?: COLOR_SCHEME_DEFAULT_COMPANY
        set(value) {
            prefs.edit().putString("color_scheme", value).apply()
            revision++
        }

    /** Calls to numbers shorter than this are internal extensions: never ask. */
    val minDigits: Int
        get() = prefs.getInt("min_digits", 7)

    val isConfigured: Boolean
        get() = baseUrl.isNotEmpty() && apiKey.isNotEmpty()

    var numbers: List<OdooNumber>
        get() = cachedNumbers
            ?: OdooNumber.listFromJson(prefs.getString("numbers", null)).also { cachedNumbers = it }
        private set(value) {
            prefs.edit()
                .putString("numbers", OdooNumber.listToJson(value))
                .putLong("fetched_at", System.currentTimeMillis())
                .apply()
            cachedNumbers = value
            revision++
        }

    /** [numbers] in memory: they are read on every call and every screen, and the preferences are encrypted. */
    @Volatile
    private var cachedNumbers: List<OdooNumber>? = null

    /**
     * Goes up each time something the colors depend on changes ([colorScheme], [numbers],
     * [defaultCompany]), so [OdooTheme] can keep its result instead of reading all three again.
     */
    @Volatile
    var revision = 0
        private set

    /** The user's default company in Odoo, null until it has been loaded. */
    var defaultCompany: OdooCompany?
        get() = OdooCompany.fromJson(prefs.getString("default_company", null))
        private set(value) {
            prefs.edit().putString("default_company", value?.toJson()).apply()
            revision++
        }

    /** Blocking: the number an incoming call was dialed on, see [OdooClient.fetchDialedNumber]. Throws on failure. */
    fun fetchDialedNumber(conversationId: String): String? = OdooClient(baseUrl, apiKey).fetchDialedNumber(conversationId)

    /** Blocking: loads the numbers, their company logos and the default company from Odoo and caches them. Throws on failure. */
    fun refresh(): List<OdooNumber> {
        val client = OdooClient(baseUrl, apiKey)
        val fetched = client.fetchNumbers()
        numbers = fetched
        try {
            defaultCompany = client.fetchDefaultCompany()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load the default company from Odoo: ${e.message}")
        }
        try {
            saveCompanyLogos(client.fetchCompanyLogos(fetched))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load company logos from Odoo: ${e.message}")
        }
        return fetched
    }

    /** Logo of the company [number] belongs to, null if Odoo has none for it. */
    fun companyLogoFor(number: OdooNumber): Bitmap? {
        val file = companyLogoFile(number.number)
        return if (file.exists()) BitmapFactory.decodeFile(file.path) else null
    }

    private fun saveCompanyLogos(logos: Map<String, ByteArray>) {
        logosDir.mkdirs()
        logosDir.listFiles()?.forEach { it.delete() }
        for ((number, image) in logos) {
            companyLogoFile(number).writeBytes(image)
        }
    }

    private fun companyLogoFile(number: String) = File(logosDir, number.filter(Char::isDigit))

    fun refreshIfStale() {
        if (!isConfigured || refreshing) return
        if (System.currentTimeMillis() - prefs.getLong("fetched_at", 0) < STALE_AFTER_MS) return
        refreshing = true
        thread(name = "OdooRefresh") {
            try {
                refresh()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to refresh numbers from Odoo: ${e.message}")
            } finally {
                refreshing = false
            }
        }
    }

    // Names given by the user on this phone, they win over the ones from Odoo

    fun customName(number: String): String? = map("custom_names").optString(number).ifEmpty { null }

    /** An empty [name] goes back to the name from Odoo. */
    fun setCustomName(number: String, name: String) = putInMap("custom_names", number, name.trim())

    /** The name from Odoo for [number]: its company, else its line name. May be empty. */
    fun odooNameFor(number: OdooNumber): String = number.companyName.ifEmpty { number.lineName }

    /**
     * The name to show for [number], e.g. "Committee to Elect Joe Smith". Never empty.
     * In order: the user's own name, the company, the line name, the destination type.
     */
    fun displayNameFor(context: Context, number: OdooNumber): String =
        customName(number.number) ?: odooNameFor(number).ifEmpty {
            context.getString(
                when (number.destinationType) {
                    "personal" -> R.string.odoo_kind_personal
                    "call_group" -> R.string.odoo_kind_call_group
                    "queue" -> R.string.odoo_kind_queue
                    "ivr" -> R.string.odoo_kind_ivr
                    "call_flow" -> R.string.odoo_kind_call_flow
                    else -> R.string.odoo_kind_shared
                }
            )
        }

    // "Remember this choice", per called number

    fun rememberedFor(destination: String): String? = map("remembered").optString(destination).ifEmpty { null }

    fun remember(destination: String, number: String) = putInMap("remembered", destination, number)

    fun forgetAll() = prefs.edit().remove("remembered").apply()

    private fun map(key: String): JSONObject = try {
        JSONObject(prefs.getString(key, "{}") ?: "{}")
    } catch (e: Exception) {
        JSONObject()
    }

    private fun putInMap(key: String, name: String, value: String) {
        val map = map(key)
        if (value.isEmpty()) map.remove(name) else map.put(name, value)
        prefs.edit().putString(key, map.toString()).apply()
    }
}
