# OdooPhone

An unofficial, open source Android phone app for [Odoo's phone service](https://www.odoo.com/app/voip),
based on [Linphone](https://linphone.org). It is made for people who handle several phone
numbers from one Odoo user account.

> Not affiliated with, endorsed or supported by Odoo S.A. or Belledonne Communications.
> It contains no code of Odoo.

## What it does

One person may run a handyman business, chair a campaign committee and manage a youth soccer
league, each with its own phone number on one Odoo account. Odoo sets Linphone up as the phone
app, and Linphone does not know about those numbers. OdooPhone is Linphone plus these things:

- **Calling out:** it asks which of your numbers to call from, the way a dual-SIM phone asks
  which SIM to use. It can remember the choice per contact.
- **During any call:** it shows which of your numbers the call is on, with the organization's
  name, logo and color, so you know whom to answer as.
- **Look:** the app takes the colors of the organization you choose, and has its own name and
  icon.
- **Dial pad:** every key beeps when you type a number quickly.

Everything else (calling, encryption, contacts, messages) is Linphone, unchanged.

## What you need

- An Odoo database with the **Phone** app on Odoo's own phone service. Built and tested on
  Odoo 20 (online edition).
- An Android phone, version 9 or later.
- An Odoo user who may create an **API key**. For the app to name the number an incoming call
  was dialed on, that user currently has to be an administrator, see
  [Known limits](#known-limits).

## Install

There is no app store listing. Either:

- download the APK from the [Releases page](https://github.com/josephbortka/odoophone/releases)
  and open it on the phone (Android asks once to allow installing from your browser or file
  manager); or
- build it yourself, see [Build](#build).

OdooPhone is a separate app with its own app ID (`com.oliverpmorton.odoophone`). If Linphone
is also on the phone, the two sit side by side and neither replaces the other. You do not need
Linphone installed.

Releases are named after the Linphone version they are built on, followed by `-odooN`. The
current one, `6.3.0-alpha-odoo1`, is built on Linphone's development branch, so it is marked
as a pre-release.

## Set up

About ten minutes, once. The full guide, with the reasons for each step, is in
[odoo/README.md](odoo/README.md#how-to-set-it-up).

1. **In Odoo, link each phone number to its organization.** Odoo does not record this by
   itself: add one custom field named `x_studio_company_id` on phone numbers and fill it in.
   The guide has a ready-made prompt to let an AI browser assistant do this for you.
   You can skip this step; numbers are then shown without name, logo and color.
2. **In Odoo, create an API key:** *My Profile › Account Security › New API Key*.
3. **On the phone, add your phone account:** open OdooPhone and scan the Linphone QR code
   that Odoo shows in your user's phone settings.
4. **On the phone, connect to Odoo:** *Settings › Odoo*, enter your database address
   (like `https://mycompany.odoo.com`) and the API key, then tap **Save and load numbers**.
5. **Let it run in the background:** *Android Settings › Apps › OdooPhone › App battery usage ›
   Unrestricted*. Without this, Android may stop the app after some hours and calls stop
   ringing.

Then call an outside number: the app asks which number to call from.

## Known limits

- **Administrator key for incoming calls.** Odoo does not tell the phone which number an
  incoming call was dialed on. The app looks it up in a log that, as far as tested, only
  administrators can read. With another user everything works except that incoming calls do
  not show the organization.
- **No push notifications.** The app stays connected through a background service, shown as a
  permanent notification. See step 5 above.
- **It relies on parts of Odoo that are not a public interface**, so an Odoo update can break a
  feature until the app is updated. Which parts: [odoo/README.md](odoo/README.md#what-the-app-reads-from-odoo).
- **The API key has all the rights of its user.** It is stored encrypted on the phone and only
  sent to your own Odoo database.
- **English only** for what OdooPhone adds. Tested on one phone model and one database.

Most of these limits come from what Odoo offers to outside apps today. What would lift them is
written up in [Suggestions for Odoo](odoo/SUGGESTIONS_FOR_ODOO.md).

## If something does not work

- *No "Odoo" entry in the settings, or no question when calling:* you may have opened Linphone
  instead of OdooPhone, or *Ask which number to call from* is switched off in *Settings › Odoo*.
- *Numbers do not load:* the settings screen shows Odoo's own error message. Check the address
  (with `https://`) and make a fresh API key.
- *Numbers show without names or logos:* step 1 was skipped, or the field has another name.
- *Calls do not ring after the phone was idle:* step 5.
- A problem with calling itself, audio, contacts or messages is most likely Linphone's:
  check whether it also happens in Linphone before reporting it here.

## Build

Needs JDK 21 and the Android SDK, with its path as `sdk.dir` in a `local.properties` file.

    ./gradlew :app:assembleDebug

The APK is in `app/build/outputs/apk/debug/`. Tests: `./gradlew :odoo:testDebugUnitTest`.

## How it stays up to date with Linphone

All of OdooPhone is in the [`odoo/`](odoo/) folder, plus a handful of one-line hooks in
Linphone's code, listed in [odoo/README.md](odoo/README.md#hooks-in-linphones-own-code). A new
Linphone version is a rebase, and `odoo/check-hooks.sh` checks that nothing was lost.
Linphone's own README is kept as [README.linphone.md](README.linphone.md).

## Licence and names

GNU General Public License, version 3 or later, like Linphone: see [LICENSE.txt](LICENSE.txt).
Linphone's code is copyright Belledonne Communications SARL; the `odoo/` folder is copyright
Joseph Bortka.

"Odoo" is a trademark of Odoo S.A. and "Linphone" a trademark of Belledonne Communications.
They are used here only to say what this app works with and what it is built from.
