#!/bin/sh
#
# Copyright (c) 2026 Joseph Bortka.
#
# This file is part of OdooPhone, a fork of linphone-android
# (see https://www.linphone.org).
#
# This program is free software: you can redistribute it and/or modify
# it under the terms of the GNU General Public License as published by
# the Free Software Foundation, either version 3 of the License, or
# (at your option) any later version.
#
# This program is distributed in the hope that it will be useful,
# but WITHOUT ANY WARRANTY; without even the implied warranty of
# MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
# GNU General Public License for more details.
#
# You should have received a copy of the GNU General Public License
# along with this program. If not, see <http://www.gnu.org/licenses/>.
#
# Checks that this fork only differs from upstream Linphone where odoo/README.md says it does.
#
#   odoo/check-hooks.sh [upstream ref, default upstream/master or origin/master]
#
# Run it from the repository root after rebasing on a new Linphone version. It fails if
# - a file of Linphone was changed that is not a known hook (an edit that crept in), or
# - a known hook is gone (lost in a conflict), which would silently switch a feature off.

# Linphone's repository is the remote "upstream" in a fork on GitHub, "origin" in a plain clone of it.
if [ -n "$1" ]; then
    upstream=$1
elif git rev-parse -q --verify upstream/master >/dev/null; then
    upstream=upstream/master
else
    upstream=origin/master
fi

# Linphone's own files this fork edits, each with the text its hook must contain.
hooks='
settings.gradle.kts|include(":odoo")
app/build.gradle.kts|project(":odoo")
app/src/main/AndroidManifest.xml|@drawable/odoo_ic_launcher
app/src/main/java/org/linphone/core/CoreContext.kt|OdooCallerId.intercept
app/src/main/java/org/linphone/core/CoreContext.kt|OdooCallerId.applyTo
app/src/main/java/org/linphone/core/CorePreferences.kt|OdooTheme.linphonePalette
app/src/main/java/org/linphone/notifications/NotificationsManager.kt|OdooCallerId.lineFor
app/src/main/java/org/linphone/ui/call/CallActivity.kt|OdooTheme.callPalette
app/src/main/java/org/linphone/ui/main/settings/fragment/SettingsFragment.kt|OdooSettingsEntry.addAbove
app/src/main/java/org/linphone/ui/main/history/model/NumpadModel.kt|DialPadTones.play
'
# The app's name, one line in each language file.
name_files='app/src/main/res/values*/strings.xml'

status=0

for file in $(git diff --name-only "$upstream" -- . ':!odoo'); do
    case "$file" in
        app/src/main/res/values*/strings.xml) continue ;;
        app/google-services.json) continue ;; # removed, checked below
        README.md|README.linphone.md) continue ;; # the fork's front page; Linphone's README, renamed
    esac
    if ! echo "$hooks" | grep -q "^$file|"; then
        echo "Not a known hook: $file differs from $upstream"
        status=1
    fi
done

echo "$hooks" | while IFS='|' read -r file text; do
    [ -z "$file" ] && continue
    if ! grep -qF "$text" "$file"; then
        echo "Hook lost: $file no longer contains $text"
        exit 1
    fi
done || status=1

# Linphone's own Firebase project: it cannot serve an app with another ID, and the build fails on it.
if [ -e app/google-services.json ]; then
    echo "app/google-services.json is back: remove it (git rm), it belongs to Linphone's app ID"
    status=1
fi

if ! grep -q 'name="welcome_page_1_message">.*Odoo' app/src/main/res/values/strings.xml; then
    echo "Welcome screen text lost in app/src/main/res/values/strings.xml"
    status=1
fi

for file in $name_files; do
    if grep -q '<!ENTITY appName "Linphone">' "$file"; then
        echo "App name not set in $file"
        status=1
    fi
done

[ $status -eq 0 ] && echo "Hooks OK: Linphone differs from $upstream only where expected."
exit $status
