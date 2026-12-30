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
import android.content.Intent
import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import org.linphone.core.Address
import org.linphone.core.Call
import org.linphone.core.CallParams

/**
 * The only class Linphone's own code talks to. See README.md for the hooks.
 *
 * Outgoing: [intercept] holds the call back while the user picks one of the company numbers,
 * then [applyTo] adds the SIP header Odoo's PBX reads the selected caller ID from.
 * Both ways: [describe] tells which company number a call is on.
 */
object OdooCallerId {
    private const val TAG = "OdooCallerId"

    /** Same header as Odoo's web softphone sends. */
    const val HEADER = "X-Wazo-Selected-Caller-ID"

    /** Where the dialed number may be found in an incoming INVITE, most specific first. */
    private val INCOMING_HEADERS = arrayOf(
        "X-Odoo-Called-Number",
        "X-Odoo-Did-Number",
        "X-Wazo-Incall-Exten",
        "X-Wazo-Called-Number",
        "P-Called-Party-ID",
        "Diversion",
        "History-Info",
        "To"
    )

    /** Header of Odoo's incoming calls: the id of the call in Odoo's PBX event log. */
    private const val CONVERSATION_HEADER = "X-Odoo-Conversation-Id"

    /** How long a ringing call may wait for Odoo to say which number was dialed. */
    private const val LOOKUP_WAIT_MS = 1500L
    private const val LOOKUP_ATTEMPTS = 4
    private const val LOOKUP_RETRY_MS = 700L

    /** Conversation id -> dialed number, of the latest incoming calls. */
    private val dialedNumbers = ConcurrentHashMap<String, String>()
    private val lookups = ConcurrentHashMap<String, Future<String?>>()
    private val lookupThreads = Executors.newCachedThreadPool()

    private var pendingProceed: (() -> Unit)? = null
    private var pendingDestination: String? = null
    private var selectedNumber: String? = null
    private var resolved = false

    /** Stands in [numberOfLatestCall] for the default outgoing number, used when none was picked. */
    private const val DEFAULT_NUMBER = "default"

    /** Company number the latest call is on, null if unknown. The call screen takes its colors from it. */
    @Volatile
    private var numberOfLatestCall: String? = null

    @Volatile
    private var latestCallIsIncoming = false

    /**
     * Call first thing when placing a call. Returns true if the call must wait: the picker is
     * shown and [proceed] is invoked (on the main thread) once a number is chosen, which must
     * place the same call again. Returns false if the call can go on right away.
     */
    @JvmStatic
    fun intercept(context: Context, destination: Address, proceed: () -> Unit): Boolean {
        synchronized(this) {
            if (resolved) {
                // Second pass, the number was just picked
                resolved = false
                return false
            }
            if (pendingProceed != null) return noPicker("already open for another call")
            selectedNumber = null
        }

        try {
            val store = OdooStore.get(context)
            if (!store.enabled) return noPicker("turned off in the settings")
            if (!store.isConfigured) return noPicker("no Odoo address or API key")

            val digits = PhoneNumbers.dialable(destination.username, store.minDigits)
                ?: return noPicker("[${destination.username}] is not an outside phone number")
            store.refreshIfStale()

            val numbers = store.numbers
            if (numbers.size < 2) return noPicker("${numbers.size} number(s) to choose from")
            if (numbers.any { PhoneNumbers.sameNumber(it.number, digits) }) return noPicker("calling one of our own numbers")

            val remembered = store.rememberedFor(digits)
            if (remembered != null && numbers.any { it.number == remembered }) {
                synchronized(this) { selectedNumber = remembered }
                return noPicker("$remembered is remembered for this destination")
            }

            synchronized(this) {
                pendingProceed = proceed
                pendingDestination = digits
            }
            context.startActivity(
                Intent(context, CallerIdPickerActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(CallerIdPickerActivity.EXTRA_DESTINATION, destination.username)
            )
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Caller ID selection failed, calling with the default number", e)
            synchronized(this) {
                pendingProceed = null
                pendingDestination = null
            }
            return false
        }
    }

    /** Call once the call params exist: adds the selected caller ID to the INVITE, if any. */
    @JvmStatic
    fun applyTo(params: CallParams) {
        val number = synchronized(this) { selectedNumber.also { selectedNumber = null } }
        numberOfLatestCall = number ?: DEFAULT_NUMBER
        latestCallIsIncoming = false
        OdooCallBanner.refresh()
        if (number == null) return
        params.addCustomHeader(HEADER, number)
        Log.i(TAG, "Calling with caller ID $number")
    }

    /**
     * "From <company>" for an outgoing call, "To <company>" for an incoming one: the company
     * number [call] is on. Null if unknown or the feature is off.
     */
    @JvmStatic
    fun lineFor(context: Context, call: Call): String? {
        try {
            val store = OdooStore.get(context)
            store.refreshIfStale()
            val number = numberOf(store, call)
            if (call.dir == Call.Dir.Incoming) {
                numberOfLatestCall = number?.number
                latestCallIsIncoming = true
                OdooCallBanner.refresh()
            }
            if (number == null || !store.showLine) return null
            return lineText(context, store, number, call.dir == Call.Dir.Incoming)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to find the line of a call", e)
            return null
        }
    }

    /** The line of the latest call as text, see [lineFor], and its company number. Null if unknown or the feature is off. */
    internal fun lineOfLatestCall(context: Context): Pair<String, OdooNumber>? {
        val store = OdooStore.get(context)
        if (!store.showLine) return null
        val number = numberOfLatestCall(store) ?: return null
        return lineText(context, store, number, latestCallIsIncoming) to number
    }

    private fun lineText(context: Context, store: OdooStore, number: OdooNumber, incoming: Boolean): String {
        val label = if (incoming) R.string.odoo_line_incoming else R.string.odoo_line_outgoing
        return context.getString(label, store.displayNameFor(context, number))
    }

    /** The company number of the latest call, null if unknown. */
    internal fun numberOfLatestCall(store: OdooStore): OdooNumber? {
        val latest = numberOfLatestCall ?: return null
        return store.numbers.find { if (latest == DEFAULT_NUMBER) it.isDefault else it.number == latest }
    }

    /** The company number [call] is on: the one picked for an outgoing call, the one dialed for an incoming call. */
    private fun numberOf(store: OdooStore, call: Call): OdooNumber? {
        val numbers = store.numbers
        if (numbers.isEmpty()) return null

        if (call.dir == Call.Dir.Outgoing) {
            // Without the header the PBX uses the default number
            val used = call.params.getCustomHeader(HEADER)
            return numbers.find { if (used == null) it.isDefault else it.number == used }
        }

        // The simple case: the PBX says which number was dialed in one of these headers
        for (header in INCOMING_HEADERS) {
            val value = call.getToHeader(header) ?: call.remoteParams?.getCustomHeader(header) ?: continue
            Log.i(TAG, "Incoming call header $header: $value")
            return numbers.find { PhoneNumbers.containsNumber(value, it.number) } ?: continue
        }
        // Odoo's PBX does not, but Odoo knows, see [dialedNumber]
        val conversationId = call.remoteParams?.getCustomHeader(CONVERSATION_HEADER)
        if (!conversationId.isNullOrEmpty() && store.isConfigured) {
            val dialed = dialedNumber(store, conversationId)
            if (dialed != null) return numbers.find { PhoneNumbers.containsNumber(dialed, it.number) }
        }

        val to = call.toAddress.username.orEmpty()
        Log.i(TAG, "Incoming call to [$to]: no company number found in its headers")
        return numbers.find { PhoneNumbers.containsNumber(to, it.number) }
    }

    internal fun hasPending(): Boolean = synchronized(this) { pendingProceed != null }

    /** Picker result, null [number] if dismissed: the call is then dropped. */
    internal fun onPicked(context: Context, number: String?, remember: Boolean) {
        val proceed: (() -> Unit)?
        val destination: String?
        synchronized(this) {
            proceed = pendingProceed
            destination = pendingDestination
            pendingProceed = null
            pendingDestination = null
            if (proceed == null || number == null) return
            selectedNumber = number
            resolved = true
        }
        if (remember && destination != null && number != null) {
            OdooStore.get(context).remember(destination, number)
        }
        proceed?.invoke()
    }

    /**
     * The number the incoming call of [conversationId] was dialed on, asked to Odoo.
     *
     * The first time, this waits for Odoo's answer for at most [LOOKUP_WAIT_MS], so the company
     * is there when the call starts ringing, and returns null if it takes longer. The lookup
     * then goes on in the background and updates the call screen when it is done.
     */
    private fun dialedNumber(store: OdooStore, conversationId: String): String? {
        dialedNumbers[conversationId]?.let { return it }
        val lookup = lookups.computeIfAbsent(conversationId) {
            lookupThreads.submit<String?> { lookUpDialedNumber(store, conversationId) }
        }
        return try {
            lookup.get(LOOKUP_WAIT_MS, TimeUnit.MILLISECONDS)
        } catch (e: Exception) {
            null
        }
    }

    /** Blocking: asks Odoo, a few times as its events of the call may not be written yet. */
    private fun lookUpDialedNumber(store: OdooStore, conversationId: String): String? {
        try {
            for (attempt in 1..LOOKUP_ATTEMPTS) {
                val dialed = store.fetchDialedNumber(conversationId)
                if (dialed != null) {
                    Log.i(TAG, "Incoming call $conversationId was dialed on $dialed")
                    if (dialedNumbers.size > 50) dialedNumbers.clear()
                    dialedNumbers[conversationId] = dialed
                    // For the call screen, in case the call started ringing before this answer
                    numberOfLatestCall = store.numbers.find { PhoneNumbers.containsNumber(dialed, it.number) }?.number
                    latestCallIsIncoming = true
                    OdooCallBanner.refresh()
                    return dialed
                }
                Thread.sleep(LOOKUP_RETRY_MS)
            }
            Log.i(TAG, "Incoming call $conversationId: Odoo has no dialed number for it")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to ask Odoo which number call $conversationId was dialed on: ${e.message}")
        } finally {
            lookups.remove(conversationId)
        }
        return null
    }

    /** Says in the log why a call goes out without asking for the number. Always false, for [intercept]. */
    private fun noPicker(reason: String): Boolean {
        Log.i(TAG, "No number picker: $reason")
        return false
    }
}
