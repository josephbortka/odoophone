# OdooPhone

A secured, open source phone app for [Odoo](https://www.odoo.com/app/voip), based on
[Linphone](https://linphone.org) for Android. It is made for people who handle several phone
numbers from one Odoo user account.

This folder is the whole difference from Linphone: a self-contained Gradle module, plus a few
one-line hooks in Linphone's own code, listed [below](#hooks-in-linphones-own-code).

## Why it was built

Odoo's phone service lets one user answer and call from several numbers. One person may run
a handyman business, chair a campaign committee and manage a youth soccer league, each set up
as a company in Odoo with its own number, all on one account. Odoo sets Linphone up as the phone
app for that account, and Linphone, like any general phone app, knows nothing about those
numbers:

- When you **call out**, it cannot ask which number to call from. Every call leaves from the
  account's default number, so a customer of the business sees the campaign's number.
- When a call **comes in**, it shows who is calling but not which of your numbers they
  dialed, so you don't know which organization to answer as.

OdooPhone closes that gap and changes nothing else. Calling, encryption, contacts and
everything else are Linphone's, and stay up to date with it.

## What it adds

- **Outgoing calls**: before an outside call is placed, a "Choose number for this call" dialog
  (like the dual-SIM one of the Android dialer) asks which company number to call from.
- **All calls**: a banner on the call screen, with the company's logo and in its color, and
  the call notification show which company number the call is on, e.g. "To Committee to Elect Joe Smith".
  The banner is laid over Linphone's call screen by this module (`OdooCallBanner`) rather than
  written into one of Linphone's own text lines: Odoo's provisioning hides the address line
  (`hide_sip_addresses=1`), and this way no call layout is modified.
- **Names, logos and colors**: each number is shown with the name and the logo of its company,
  both read from Odoo, and the app takes the colors of a company of your choice.

- **Dial pad tones**: every key beeps while typing a number, also when typing fast.
- **Its own identity**: the name OdooPhone, its own icon and its own app ID, so it is a
  separate app from Linphone.

Both the question before a call and the company line can be switched off under
*Settings › Odoo*.

Written against Odoo 20 (Odoo Phone Service) and the development branch of Linphone Android
(6.3.0-alpha).

## How to set it up

### 1. In Odoo: link each phone number to a company (recommended)

Out of the box, Odoo does not record which company a phone number belongs to. Add that link
once, as a custom field on phone numbers:

1. Create a custom field on the model **Phone number** (`voip.did.number`):
   type **Many2one**, related model **Company** (`res.company`), technical name
   **`x_studio_company_id`**. Use Studio on the phone numbers list, or
   *Settings › Technical › Fields* in developer mode.
2. Open each phone number and set its company. A branch works as well as a top-level company,
   which is the simple way to give several brands of one legal entity their own name and logo.
3. Give each of these companies a logo (*Settings › Companies*) and, for the color scheme,
   document colors (*Settings › Configure Document Layout*, fields `primary_color` and
   `secondary_color`).

The technical name matters: it is the one the app reads (`OdooClient.COMPANY_FIELD`). If you
name the field differently, change that constant.

Without this field the app still works, with less to show: each number is named after the call
flow, call group, queue or user it rings, and has no logo.

#### Letting an AI assistant do step 1

The steps above are a few minutes of clicking through Odoo's settings. An assistant that can
operate your browser, such as Claude in Chrome, can do them for you while you watch. Sign in to
your Odoo database as an administrator in that browser first, then give the assistant this,
with your own values in place of the three in angle brackets:

```text
In my Odoo database at <https://mycompany.odoo.com>, where I am signed in as an
administrator, please set up the company link for phone numbers. Ask me before saving
anything you are unsure about, and do not change or delete anything else.

1. Turn on developer mode (Settings, then "Activate the developer mode" at the bottom).
2. Go to Settings > Technical > Database Structure > Fields. Check whether the model
   "voip.did.number" already has a field named "x_studio_company_id". If it does, skip
   to step 4.
3. Create a field on the model "voip.did.number" with exactly these values:
   - Field Name: x_studio_company_id   (the app reads this exact name)
   - Field Label: Company
   - Field Type: many2one
   - Related Model: res.company
   Leave everything else as it is, and save.
4. Open the Phone app's list of phone numbers (the records of "voip.did.number") and set
   the new Company field on each number as follows:
   <+1 317 555 0164 = Acme Handyman>
   <+1 317 555 0170 = Committee to Elect Joe Smith>
   <+1 317 555 0182 = Riverside Youth Soccer League>
   If the field is not on the form, add it with Studio or tell me and stop.
5. For each of those companies, open Settings > Companies and tell me whether it has a logo,
   and open the document layout settings and tell me its primary and secondary colors.
   Do not change them, only report.
6. Finish with a list of what you created and what you changed.
```

It does not ask the assistant to create the API key: a key is a password, so make that one
yourself in the next step and type it into the phone yourself.

### 2. In Odoo: create an API key

*My Profile › Account Security › New API Key*. If Odoo asks for a scope, pick the general API
one (RPC). The key acts with the rights of its user, who needs read access to the phone
configuration and to the companies.

### 3. On the phone

1. Install the app and add your Odoo Phone SIP account as you would in Linphone (Odoo shows a
   Linphone provisioning QR code in the user's phone settings).
2. In the app, open *Settings › Odoo*, enter the address of the Odoo database
   and the API key, and tap **Save and load numbers**. The numbers appear with their names
   and logos. Tap a number to give it another name on this phone only.

From then on, calling an outside number asks which number to call from. "Remember this choice"
stops asking for that destination; **Forget remembered choices** in the settings resets it.
Calls to internal extensions (fewer than 7 digits) never ask.

### 4. Receiving calls while the app is closed

The app has no push notifications for Odoo's phone service. Like Linphone with any SIP account
that is not Linphone's own, it stays connected through a small background service, which
Android shows as a permanent notification, and it starts again when the phone restarts
(`keep_service_alive=1` and `auto_start=1`, which Odoo's provisioning sets). That is why calls
ring with the app closed and the screen off.

Android can still stop that service to save battery, mostly after the phone has been idle for
hours. To make that unlikely, exempt the app from battery optimization: *Android Settings ›
Apps › (this app) › App battery usage › Unrestricted*. Do not swipe away its permanent
notification channel either.

## What the app reads from Odoo

All of it is read-only, through the JSON-2 API (`POST /json/2/<model>/<method>`, API key as
bearer token), in `OdooClient.kt`.

| Model | Call | Fields used | For |
| --- | --- | --- | --- |
| `res.users` | `get_current_voip_config` | `voipConfig.outboundNumbers`, `sharedOutboundNumbers` (each: `number`, `formatted`, `destinationType`), `outboundCallerId`, `mainNumber` | The numbers this user may call from and the current default. Same call as Odoo's web softphone. |
| `voip.did.number` | `search_read`, `state = active` | `did_number`, `destination_ref`, `x_studio_company_id` | Line name and company of each number. |
| the model in `destination_ref` (`voip.call.flow`, `voip.call.group`, ...) | `read` | `display_name` | The line name. |
| `res.users` | `context_get`, `read` | `uid`, `company_id`, `company_ids` | The user's default company, for the color scheme, and the right to read all of the user's companies, not only the current one. |
| `voip.phone.service.event` | `search_read` | `payload` | Incoming calls: which number was dialed, see below. |
| `res.company` | `read` | `logo`, `primary_color`, `secondary_color` | Logo and brand color of the companies set on the numbers. |

### Phone numbers: `voip.did.number`

| Field | Type | Meaning |
| --- | --- | --- |
| `did_number` | text | The number in E.164 form, `+13175550100`. This is the key everything is matched on, never the record id. |
| `state` | selection | Only `active` numbers are used. |
| `destination_ref` | reference | What the number rings, as `"model,id"`, e.g. `voip.call.flow,2`. Its display name is the **line name**. |
| `is_default_outgoing_number` | boolean | The database-wide default outgoing number. Not read directly: the default comes from `get_current_voip_config`. |
| `x_studio_company_id` | many2one to `res.company` | **Custom field, see the setup above.** The company or branch the number belongs to. Source of the name and of the logo. |
| `x_studio_parent_company_id` | many2one to `res.company` | Optional custom field (the root of the company above, for grouping lists in Odoo). Not used by the app. |

### How a number gets its name, logo and color

| | First choice | Then | Last resort |
| --- | --- | --- | --- |
| **Name** (`OdooStore.displayNameFor`) | The name typed on the phone | The company (`x_studio_company_id`), then the line name | The destination type ("Call flow", "Queue", ...) |
| **Logo** (`OdooClient.fetchCompanyLogos`) | The logo of the company (`x_studio_company_id`) | | The initial of the name |
| **Color** (`OdooClient.fetchCompanyColors`) | The company's `primary_color` | Its `secondary_color` | Odoo's purple |

### Color scheme

The app is Odoo's purple until an Odoo database is connected. After that it follows the brand
color of one company, chosen under *Odoo › Color scheme*:

| Choice | Colors |
| --- | --- |
| Default company (default) | The default company of the user in Odoo (`res.users.company_id`), usually the main company |
| A company | That company, one line per company that has a phone number |
| Odoo default colors | Odoo's purple |

During a call, the call screen takes the colors of the company the call is on instead: the
company of the number picked for an outgoing call, or of the number that was dialed for an
incoming call (`OdooTheme.callPalette`). If that company is unknown or has no colors, the call
screen looks like the rest of the app.

Linphone cannot take an arbitrary color: it has ten built-in palettes. So Linphone's screens
get the palette whose hue is nearest to the brand color, and "titanium" for grays and near
blacks (`LinphonePalettes.nearestTo`). Odoo's purple gives "plum". What this module draws
itself, the *Odoo* screen and the number rows, uses the exact color.
Linphone's own color setting (*Settings › User interface*) has no effect in this fork.

Linphone only rereads its palette inside its own settings screen. So that a change made on the
*Odoo* screen or coming from Odoo shows, the module watches Linphone's screens and recreates
the one that comes back to the front with an outdated palette (`OdooTheme.ScreenWatcher`,
an `ActivityLifecycleCallbacks`). It registers itself from the palette hook below the first
time Linphone asks for its palette, so this needs no hook of its own.

## How a call uses it

| What | How |
| --- | --- |
| Selecting the caller ID | The chosen number is sent to Odoo's PBX in an `X-Wazo-Selected-Caller-ID: <number>` header on the INVITE, as Odoo's web softphone does. Nothing is changed in Odoo: the database default stays what it is. |
| Line of an outgoing call | The header above. |
| Line of an incoming call | The dialed number is searched in the INVITE headers listed in `OdooCallerId.INCOMING_HEADERS`, should the PBX send it one day, then asked to Odoo, see "Incoming calls: which number was dialed". |

The numbers, names and logos are cached on the phone, so placing a call never waits for Odoo.
They are reloaded in the background on any call once older than an hour, and every time the
settings screen is opened. A change made in Odoo therefore shows up on its own, at the latest on
the second call after it. The API key is stored in encrypted preferences.

### Incoming calls: which number was dialed

Odoo's PBX rings the phone without saying which of the company numbers the caller dialed: the
call only carries the caller's number and an `X-Odoo-Conversation-Id` header. Odoo knows,
though. It logs the PBX's events in `voip.phone.service.event`, and the `payload` of the events
of a call holds that conversation id and the dialed number:

```json
{"conversation_id": "1700000002.102", "dialed_extension": "13175550164", "status": "Ringing", ...}
```

The first events of a call are written about a second before the phone rings. So when a call
comes in, the app asks Odoo for one event only: the newest "call created" event whose payload contains
the call's conversation id. Odoo does the filtering, so nothing about other calls reaches the
phone. The app checks the conversation id of what it gets, and
matches its `dialed_extension` to a company number (`OdooClient.fetchDialedNumber`).

The ringing call waits for that answer for at most 1.5 seconds (`OdooCallerId.dialedNumber`),
so that the company is in the notification and on the call screen from the first ring. If Odoo
takes longer, the call rings without it and the banner appears as soon as the answer is there.

The API key's user needs read access to that model, which administrators of the Phone app
have. Without it the calls still ring, only without the company.

## Files

| File | Role |
| --- | --- |
| `OdooCallerId.kt` | What Linphone calls around a call. Call interception, SIP header, line lookup. |
| `OdooCallBanner.kt` | The "From/To company" banner on Linphone's call screen. |
| `OdooSettingsEntry.kt` | The "Odoo" row added to Linphone's settings screen. |
| `OdooCompany.kt` | A company of the Odoo database, as far as the color scheme needs it. |
| `LinphonePalettes.kt` | Which of Linphone's built-in palettes is nearest to a color. |
| `DialPadTones.kt` | The beep of each dial pad key while typing a number. |
| `PhoneNumbers.kt` | Comparing phone numbers written in different ways. |
| `SUGGESTIONS_FOR_ODOO.md` | What Odoo could offer so that this app needs fewer workarounds. |
| `check-hooks.sh` | Checks that the fork only differs from upstream at the hooks listed below. |
| `OdooTheme.kt` | Color scheme: brand color of the chosen company, nearest Linphone palette. |
| `OdooClient.kt` | Odoo JSON-2 API. Everything that depends on Odoo's data model. |
| `OdooStore.kt` | Settings and cache. |
| `OdooNumber.kt` | A company number. |
| `CallerIdPickerActivity.kt` | The "Choose number for this call" dialog. |
| `OdooSettingsActivity.kt` | The settings screen. |

## Hooks in Linphone's own code

This is the complete list. `git diff upstream/master -- . ':!odoo'` shows them all; each is marked with
an `Odoo` comment.

| File | Change |
| --- | --- |
| `settings.gradle.kts` | `include(":odoo")` |
| `app/build.gradle.kts` | `implementation(project(":odoo"))`; `packageName = "com.oliverpmorton.odoophone"`, the app's own ID, so it is a separate app from Linphone; and `useDifferentPackageNameForDebugBuild = true` so test builds (ID ending in `.debug`) install next to the release build |
| `core/CoreContext.kt`, `startCall()` | `OdooCallerId.intercept(...)` before the call, `OdooCallerId.applyTo(params)` once the params exist |
| `notifications/NotificationsManager.kt`, `createCallNotification()` | `setContentText(OdooCallerId.lineFor(...))`: the company line under the caller's name, in place of Android's "Incoming call" / "Ongoing call". Unchanged when the company is unknown. |
| `ui/main/settings/fragment/SettingsFragment.kt` | `OdooSettingsEntry.addAbove(binding.advancedSettings)`: the "Odoo" row. Linphone's layout file is not modified, the row is built in code and styled after the "Advanced settings" row. |
| `core/CorePreferences.kt`, `themeMainColor` | `OdooTheme.linphonePalette(context) ?:` in front of the stored value: the color scheme. Also what starts the screen watcher, which redraws screens on a color change and puts the company banner on the call screen. |
| `ui/call/CallActivity.kt`, `getTheme()` | `OdooTheme.callPalette(...) ?:` in front of the theme preference: the call screen's colors |
| `ui/main/history/model/NumpadModel.kt` | `startPlayingDtmf()` and `stopPlayingDtmf()`: outside of a call, `DialPadTones` plays the key tones, so that every key beeps when typing fast. Two lines |
| `README.md` | Replaced by the fork's front page. Linphone's own is kept as `README.linphone.md`: after an update that changes Linphone's README, take their version into that file |
| `app/google-services.json` | Removed. It is the configuration of Linphone's own Firebase project, which only serves Linphone's app ID; with another ID the build fails on it. Without the file Linphone's build turns Firebase push off by itself. To redo after an update brings it back: `git rm app/google-services.json` |
| `res/values/strings.xml` | The welcome screen's texts, English only: `welcome_page_subtitle` ("to &appName;", so it reads "Welcome to OdooPhone") `welcome_page_1_message` (what the app is and who it is for) and `welcome_page_3_message` (open source, built on Linphone). Other languages keep Linphone's texts |
| `res/values*/strings.xml` (14 files) | `<!ENTITY appName "OdooPhone">`: the app's name. Linphone defines it once per language file and every text uses it. To redo after a conflict: `sed -i 's/<!ENTITY appName "Linphone">/<!ENTITY appName "OdooPhone">/' app/src/main/res/values*/strings.xml` |
| `AndroidManifest.xml` | `android:icon` and `android:roundIcon` point to the module's logo, to tell the fork from the store app |

## Following upstream

The integration lives on the `odoophone` branch, on top of Linphone's `master`. Linphone's
repository is the remote named `upstream` (add it once in a fresh clone):

    git remote add upstream https://gitlab.linphone.org/BC/public/linphone-android.git
    git fetch upstream
    git rebase upstream/master

Conflicts can only happen on the few lines above. If upstream moved one of them, re-add the
hook where the code went. `odoo/build.gradle.kts` repeats `compileSdk` and the Java version of
`:app`: keep them in sync.

Then check that the fork still only differs from Linphone where the table above says:

    odoo/check-hooks.sh

It fails if a file of Linphone was changed that is not a known hook, or if a hook was lost in
a conflict, which would otherwise silently switch a feature off.

What can break on the Odoo side is `get_current_voip_config`, the `X-Wazo-Selected-Caller-ID`
header and the `voip.phone.service.event` log: all three belong to Odoo's phone module and are
not a documented public API. The settings screen shows Odoo's error message when loading fails.

What Odoo could change to make these dependencies go away is in
[SUGGESTIONS_FOR_ODOO.md](SUGGESTIONS_FOR_ODOO.md).

Three things are attached to Linphone's screens from outside and cannot fail at build time, so
look at them after an update: the *Odoo* row in the settings, the company banner on the call
screen, and the app changing color when another color scheme is chosen.

## Tests

    ./gradlew :odoo:testDebugUnitTest

They cover what does not need a phone: matching phone numbers written in different ways
(`PhoneNumbersTest`), choosing a palette for a color (`LinphonePalettesTest`), saving and
reading back numbers and companies (`OdooNumberTest`), which tone belongs to which dial pad
key (`DialPadTonesTest`), and reading Odoo's answers, including a
user without access to the phone configuration and the lookup of the dialed number
(`OdooClientTest`, against canned answers given through `OdooTransport`).

## Licence and names

Linphone is free software under the GNU GPL version 3 (or later), and so is this fork. Linphone's
code is copyright Belledonne Communications SARL and keeps its notices. The files of this
module are copyright Joseph Bortka and carry the same licence. The project contains no code of
Odoo. In short: whoever receives the app must be able to get its complete source code under the same
licence. The Linphone SDK the app links to has its own licence terms, see Belledonne
Communications' site.

"Linphone" is a trademark of Belledonne Communications and "Odoo" a trademark of Odoo S.A.
This project is not affiliated with, endorsed or supported by either of them.

## Build

Needs JDK 21 and the Android SDK (`sdk.dir` in `local.properties`).

    ./gradlew :app:assembleDebug
