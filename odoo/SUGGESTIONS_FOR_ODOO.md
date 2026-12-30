# Suggestions for Odoo

OdooPhone works today, but several of its parts are workarounds for things Odoo's phone
service does not offer to outside apps. This page lists what would let this app, and any other
phone app, integrate in a simpler and more stable way. It is offered as friendly input from a
user of the service, not as a complaint.

Everything here is what was observed from the outside on Odoo 20 (online edition) in December
2026. Some of it may already exist under a name we did not find.

## Summary

| # | Suggestion | What it would replace in this app |
| --- | --- | --- |
| 1 | A company field on phone numbers | A custom field every user has to create by hand |
| 2 | The dialed number in the incoming call itself | A lookup in an event log, with a wait while the phone rings |
| 3 | A documented way to list a user's numbers | A call to an internal method |
| 4 | A documented way to choose the outgoing number | An undocumented SIP header |
| 5 | Call details readable by the user the call is for | A lookup only administrators can do |
| 6 | Push wake-ups for other phone apps | A permanent background connection |
| 7 | A narrower API key for phone apps | A key with all the rights of its user |
| 8 | A per-number label | Naming numbers after whatever they ring |

## Database structure

### 1. A company field on phone numbers

A phone number (`voip.did.number`) has no link to a company. Yet numbers are the most visibly
"per company" thing in a multi-company database: each brand, branch or organization has its own.

**Suggestion:** a standard `company_id` many2one to `res.company` on `voip.did.number`, shown
on the phone number form.

**Today:** each user creates a custom field (`x_studio_company_id`) by hand, and the app has to
be told its name. With a standard field, a number's name, logo and colors would work with no
setup at all.

### 8. A per-number label

A number has no name of its own. The app falls back to the name of the call flow, group, queue
or user it rings, which often is not what a person would call that line.

**Suggestion:** an optional `name` or `label` on `voip.did.number` ("Front desk", "Campaign
office"), returned wherever numbers are listed.

## Incoming calls

### 2. The dialed number in the incoming call itself

When a call rings on a phone app, the SIP INVITE carries the caller's number and an
`X-Odoo-Conversation-Id`, but not which of the user's numbers was dialed. A user with several
numbers cannot tell which line is ringing.

**Suggestion:** add the dialed number to the INVITE, in a header such as `X-Odoo-Dialed-Number`
(or the standard `Diversion` / `History-Info`). Ideally also the id of the phone number record.

**Today:** the app asks Odoo's API for the "call created" event of that conversation
(`voip.phone.service.event`) and reads `dialed_extension` from its payload. That costs a
network request while the phone is ringing, a wait of up to 1.5 seconds, and depends on an
internal log's format. One header would remove all of it, and would work for any SIP phone.

### 5. Call details readable by the user the call is for

The event log above is, as far as tested, readable by administrators only. An ordinary employee
therefore gets no line name on incoming calls.

**Suggestion:** if suggestion 2 is not possible, a method any phone user may call that returns
the details of *their own* current call by conversation id (dialed number, direction, caller).

### 6. Push wake-ups for other phone apps

Odoo's phone service sends a push wake-up for each incoming call (visible in the event log as
`odoo_call_push_notification`), but only Odoo's own mobile app receives it. Other apps must hold
a connection open all the time, which costs battery and is fragile when Android puts the phone
to sleep.

**Suggestion:** honor the push parameters a SIP app registers with (RFC 8599, which Linphone
sends), or document how a third-party app can register for wake-ups.

## API

### 3. A documented way to list a user's numbers

The app gets the numbers a user may call from, and their default, from
`res.users.get_current_voip_config`. It works, but it is the web client's internal method: its
name and the shape of its answer can change in any release.

**Suggestion:** a documented, stable method that returns, for the current user, each number
with its record id, formatted form, company, label and whether it is the default.

### 4. A documented way to choose the outgoing number

The outgoing number is chosen with the SIP header `X-Wazo-Selected-Caller-ID`, found by
observing Odoo's own phone widget. It is named after the underlying telephony engine rather than
after Odoo, and is not documented.

**Suggestion:** document it as supported, or add an Odoo-named header that stays the same if
the engine underneath changes. Rejecting a number the user may not use with a clear SIP error
would also help apps explain a failed call.

### 7. A narrower API key for phone apps

An API key carries every right of its user. A phone app needs to read a handful of things: the
user's numbers, their companies' names, logos and colors. Storing an all-powerful key on a
phone, often an administrator's, is more risk than the feature needs.

**Suggestion:** a read-only "phone" scope for API keys, covering only what a phone app reads.
Even better, let the provisioning QR code that already sets up the SIP account carry the
database address and such a limited key, so that setting up a phone is one scan.

## One more thing: names

There is no public page saying how community projects may use the name "Odoo". A short
statement of what is welcome (for example "X for Odoo", with an "unofficial" notice) would let
community authors do the right thing without guessing. This project will gladly follow it.
