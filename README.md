# Messages

**A private SMS/MMS app for Android — no `INTERNET` permission, everything stays on the phone.**

[![CI](https://github.com/4isper/MessagesApp/actions/workflows/ci.yml/badge.svg)](https://github.com/4isper/MessagesApp/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![minSdk](https://img.shields.io/badge/minSdk-29-brightgreen.svg)](https://developer.android.com)
[![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com)

Messages is a full-featured default SMS/MMS handler built as a sibling of Contacts: same brand, same design tokens, same attention to privacy. Conversations live in the system Telephony provider, SMS goes through `SmsManager`, and MMS is composed, parsed and downloaded with the system telephony service — the app itself cannot open a network connection.

Kotlin and Jetpack Compose, one codebase for phones, foldables and tablets.

---

## Highlights

- **Private by design** — no `INTERNET` permission, no analytics, no ads, no cloud. `allowBackup="false"` and backup rules exclude every app-private file.
- **Works offline** — MMS attachments are read, rendered, played and exported straight from the Telephony provider.
- **Complete SMS/MMS** — multipart SMS, group MMS, SMIL slideshows, delivery and read reports, automatic retries, scheduled messages.
- **Contacts design system** — Material 3 with dynamic color, a teal/amber brand fallback, AMOLED black, an accent picker and 249 languages with full RTL.
- **Built for every screen** — list-detail adaptive layout, a Glance home-screen widget, app shortcuts, a Quick Settings tile and hardware-keyboard shortcuts for tablets and DeX.

---

## Features

### Messaging

- **Chat** — incoming/outgoing bubbles with day headers, delivery status, timestamps that follow the system 12/24-hour setting, and a composer that sits above the keyboard. New messages only auto-scroll when you are already at the bottom; otherwise a scroll-to-latest button appears. Opening a chat marks it read and cancels its notification.
- **SMS counter** — live part count and remaining characters, switching from GSM-7 (160/153) to UCS-2 (70/67) when needed.
- **MMS** — subject, text parts and attachments (photos as previews, files as chips) rendered offline. Incoming SMIL presentations open in a full-screen **Slides** viewer with captions, durations, auto-advance and manual navigation.
- **Attachments** — photos via the system picker (multiple selection), any file, a contact as an RFC 2426 vCard, the camera and voice notes. Drag and drop files from other apps or the desktop onto a chat. Limits: 10 attachments, 1 MB total; outgoing photos are re-encoded to JPEG (Economy 960 px, Standard 1280 px, High 1920 px).
- **Media viewer** — full-screen pinch-zoom photo viewer, inline audio player, share and save to gallery, all offline.
- **Drafts** — saved per thread as you type, restored on reopen, cleared after sending and shown as «Draft: …» in the list.
- **Message actions** — long-press for Reply (quoted bubble), Copy, Copy code (for OTP messages, also a chip and a notification action), Share, Forward, Star, Pin, Select text, Details and Delete.
- **Links and numbers** — URLs, emails and phone numbers are tappable and open in external apps; the app still needs no `INTERNET`.
- **Retry and auto-retry** — failed SMS/MMS turn into «Not sent · Retry» bubbles; a background alarm retries up to three times (1, 5 and 30 minutes) on the original SIM without duplicating the message.
- **SIM selection and reports** — pick the SIM per conversation; delivery reports show a double check or «Not delivered»; MMS delivery and read reports show **Delivered** / **Read**.
- **Signature** — optional text (up to 100 characters) appended to outgoing SMS and MMS; auto-replies and retries stay unsigned.
- **Quick replies** — templates with categories, search and a `{name}` variable; relevant templates are suggested as chips based on the last incoming message.
- **Scheduled messages** — send an SMS or MMS later (1 h, 3 h, 24 h or a custom date), with daily, weekday, custom-day, weekly, monthly and yearly repeats. A queue screen lets you edit text, attachments, time and SIM; messages survive restarts and reboots.
- **Conversation tools** — pin, mute (1 h / 8 h / 1 day / until re-enabled), mark unread, multi-select for batch archive, mark-read or delete, and mark the whole list read.
- **Broadcast** — the new-message sheet accepts several comma-separated recipients.

### Organizing chats

- **Conversation list** — cards with avatar, last message, time and unread badge; the top bar collapses on scroll and pins in search. Overflow and long-press menus; swipe actions are configurable per edge (archive, delete, block, read/unread, call, pin, mute or none) with a gesture preview.
- **Search** — across contact names, numbers and message text, with highlighted snippets that open the chat at the matched message. Operators work in English and Russian: `from:`/`от:`, `has:attachment`/`есть:вложение`, `has:photo`/`есть:фото`, `is:unread`/`непрочитанные`, `is:starred`/`избранные`, `folder:`/`папка:`, `after:`/`после:`, `before:`/`до:`. Up to 10 saved filters. In-chat search has a match counter and next/previous jumps.
- **Smart filters** — All, Unread, Contacts, Codes & services, Transactions, with unread counts for the current result.
- **Archive** — separate screen with its own search, selection and batch actions; new incoming messages return the chat to the main list. **Archive rules** auto-archive matching incoming SMS/MMS silently.
- **Chat folders** — up to 12 folders with chips, unread counts and a management screen (create, rename, reorder, delete).
- **Starred and pinned messages** — dedicated Starred list, pinned-message banner above the timeline (up to 20 pins).
- **Spam and blocked numbers** — local spam rules (unknown senders, keywords, masks like `900` or `+7999*`) move matching SMS to Settings → Spam with **Not spam** and **Block** actions; blocked numbers are matched by digits and come back after unblocking.
- **Snoozed chats** — leave the list until the alarm fires (1 h, 8 h, tomorrow 9:00 or a week) and return with their unread badge.
- **Locked chats** — hide a chat behind the app PIN or biometrics; locked chats disappear from the list, widget, shortcuts, search and notifications.
- **Trash** — deleted chats are snapshotted for 30 days and can be restored with all local settings; **Empty trash** is available.
- **Local chat look** — custom name, note and one of eight avatar colors, stored only on the device.
- **New conversations** — from `SENDTO sms:`/`smsto:` intents, shared text, the notification, the FAB sheet or the contacts picker.

### Notifications and automation

- **Rich notifications** — `MessagingStyle` with conversation history, inline **Reply**, **Mark as read**, **Remind later** (configurable 1/5/15/30 minutes), **Call** and **Block**; contact avatars, bubble metadata, launcher badges and Direct Share shortcuts.
- **Per-chat alerts** — own notification channel, sound, vibration, hidden text, auto-reply toggle and mute; temporary mutes expire automatically.
- **Per-SIM tones** — notification sound and vibration per SIM when several are active.
- **Hide previews** — global «Hide notification previews», per-chat «Hide text in notifications», and `FLAG_SECURE` to hide content in the app switcher and block screenshots.
- **Quiet hours** — daily window (default 22:00–08:00, overnight supported), optional separate weekend window, and «Skip pinned and starred chats».
- **Auto-reply** — schedule window, one reply per sender per 6 hours, at most 20 a day, sent from the receiving SIM; optional contacts-only filter, per-chat text and per-chat opt-out.
- **Forwarding rules** — match by sender mask and/or keyword and forward SMS and MMS (including recompressed attachments) to a target number, with a SIM choice and enable switch.
- **Reminders** — «Remind me to reply» (1 h, 3 h, tomorrow 10:00) and unread reminders.

### Privacy and data

- **App lock** — 4-digit PIN with auto-lock timeout (immediately, 1 or 5 minutes), optional biometric unlock with PIN fallback.
- **Export** — all or selected chats to JSON (with a `preferences` block carrying settings, templates, rules, folders and per-chat styles), SMS Backup & Restore XML, plain TXT or a self-contained HTML page with embedded photos. Optional AES-256-GCM encryption (PBKDF2-HMAC-SHA256) for JSON/XML; **Export settings only** writes just the preferences.
- **Import** — the app's own JSON (including MMS parts) or an SMS Backup & Restore XML, with duplicate skipping.
- **Automatic backup** — off / daily / weekly / monthly into a SAF folder, keeps the five newest copies, optional password, health card and «Restore latest copy».
- **Retention** — keep messages forever, 30, 90 or 365 days; auto-delete OTP messages after 24 hours.
- **Storage** — usage totals, per-chat breakdown, **Delete MMS attachments**, **Delete all messages**, and **Compress MMS photos** (manual or automatic for photos older than 30 days).
- **Media & files** — every MMS photo, audio clip and file from all chats, with type and period filters, search, thumbnail grid, multi-select share and batch save to gallery.
- **Cleanup** — orphaned local chat data is pruned automatically for threads that no longer exist.

### Look, feel and accessibility

- **Theme** — system / light / dark, Material You dynamic color on Android 12+, teal/amber brand fallback, five accent colors, and **AMOLED black** in dark mode.
- **Languages** — 249 languages (English + 248 translations), searchable in-app picker, Android 13+ per-app language page, fully mirrored RTL layouts and bidi-isolated phone numbers.
- **Adaptive layout** — list-detail panes from medium width; chat bar and composer align to the reading column on wide windows.
- **Hardware keyboard** — Ctrl/⌘+F search, Ctrl/⌘+N new message, Ctrl/⌘+Enter send, Esc to dismiss sheets, leave selection, exit search or go back. Shortcuts are dispatched before Compose focus and ignored while the app is locked.
- **Accessibility** — TalkBack labels for icon controls, switch/radio rows and the PIN field; selection state announced; live-region errors; layouts hold up at 200% font scale.
- **Predictive back** — gesture previews for chat → list and settings sub-screens.
- **Widget** — Glance widget in the Contacts style: rows with avatars, unread badges, **New message**, **Mark all read**, pin one conversation per widget, generated previews on Android 15+, and lock-screen protection when app lock is on.
- **Shortcuts and tile** — static **New message**, **Archive** and **Starred** shortcuts plus up to three dynamic chat shortcuts; a **New message** Quick Settings tile.
- **Print** — offline transcript to the system print dialog (or PDF), and **Share as text**.

---

## Architecture

Multi-module Clean Architecture with a build-enforced dependency rule: `:domain` (pure Kotlin) ← `:data` (Android library) ← `:app`.

```
MessagesApp/
├── domain/            # models, repository ports, use cases, conversation search (+ JVM tests)
├── data/              # Telephony provider, MMS PDU codec (mmslib/), composer, send/download persistence,
│                      # contacts lookup, SmsManager sender, SIM list, drafts, archive/block, settings, repositories
├── baselineprofile/   # com.android.test: BaselineProfileRule generator (not shipped)
└── app/               # presentation/, di/, ui/
    ├── presentation/  # conversations, chat, archive, blocked, settings, navigation, incoming, intent, shortcuts, widget
    ├── di/            # Metro dependency graph (AppGraph, UseCaseProviders)
    └── ui/            # design system: theme tokens, components, adaptive helpers
```

- **DI — Metro** (compile-time, no KSP/KAPT), the same choice as Contacts.
- **Navigation — Navigation 3** (`NavDisplay` + `NavBackStack`) with the Material adaptive `ListDetailSceneStrategy`.
- **State** — one `UiState` with a sealed `Loadable<T>` per screen, `StateFlow` from ViewModels, and `ContentObserver` flows in `:data` so the UI reacts to provider changes immediately.
- **Data** — threads from `content://mms-sms/conversations?simple=true`, messages from `content://sms` and `content://mms` (including `mms/<id>/addr` and `mms/<id>/part`), contact names and photos from `PhoneLookup` (no contact copies).
- **MMS** — PDU codec vendored from AOSP Messaging `mmslib` (Apache 2.0, see [NOTICE](NOTICE)) with the package renamed and a `PduComposer` fix (`Message-Size` written as a plain Long-integer). Sending and downloading are delegated to the system `MmsService` through `SmsManager.sendMultimediaMessage` / `downloadMultimediaMessage`; the app keeps a temporary outbox row, the PDU file and retry state in private storage and reconciles them in `MmsSentReceiver`.
- **Quality gates** — Detekt + ktlint on every module and a `checkArchitecture` task that fails the build on a module boundary import.
- **Tests** — JVM tests on every module: `:domain` use cases, `:data` Robolectric tests with a fake `ContentProvider` (provider I/O, MMS codec, PDU fuzzing, persistence, import/export, backup rotation), `:app` ViewModel and Compose UI tests (chat, settings, folders, forwarding, export, trash, media, hardware shortcuts), locale smoke tests for every shipped language, and `@Preview`s. On-device instrumented tests in `:app` (`androidTest`) drive the real Telephony provider and preferences: archive, batch archive and delete undo return conversations on screen, a new incoming SMS from an unknown number appears at the top of the list; the tests grant the SMS role and permissions themselves.
- **Baseline profile** — committed `baseline-prof.txt` and `startup-prof.txt` cover cold start into the conversation list and opening/scrolling a chat; embedded into the release APK as `assets/dexopt/baseline.prof`.

---

## Tech stack

Versions are a snapshot; the source of truth is `gradle/libs.versions.toml`.

| Library | Version |
|---|---|
| Kotlin / AGP / Gradle | 2.5.0 / 9.5.3 / 9.9.x |
| Compose BOM / compileSdk / minSdk | 2026.12.00 / 37.1 / 29 |
| Metro DI | 1.6.1 |
| Navigation 3 / Adaptive | 1.2.2 / 1.4.0-alpha03 |
| Glance (appwidget + material3) | 1.2.0 |
| Coil / kotlinx.serialization / coroutines | 3.7.0 / 1.13.0 / 1.11.0 |
| Detekt / ktlint-gradle | 2.0.0-alpha.8 / 15.0.1 |
| Baseline Profile / Macrobenchmark / UiAutomator | 1.5.0 / 1.5.0 / 2.4.1 |

---

## Permissions

No `INTERNET` and no `ACCESS_NETWORK_STATE` — the app cannot open a socket at all. App-private data never leaves the device: `android:allowBackup="false"`, and `data_extraction_rules.xml` plus `backup_rules.xml` exclude every backup domain (drafts, templates, scheduled messages, blocked numbers and words, spam rules, reports, PIN verifier).

| Permission | Why |
|---|---|
| `READ_SMS` | read threads and messages from the Telephony provider |
| `SEND_SMS` | send SMS through `SmsManager`, hand outgoing MMS to the system `MmsService` |
| `RECEIVE_SMS` | receive `SMS_DELIVER` as the default SMS app |
| `RECEIVE_MMS` | receive the WAP push and download result for incoming MMS |
| `READ_CONTACTS` | resolve names and photos for numbers; optional |
| `READ_PHONE_STATE` | list active SIMs for per-conversation SIM selection; optional |
| `POST_NOTIFICATIONS` | incoming message notifications on Android 13+ |
| `VIBRATE` | notification vibration |
| `RECEIVE_BOOT_COMPLETED` | restore scheduled-message and auto-backup alarms and the widget content trigger after reboot |

Telephony hardware is optional (`android.hardware.telephony`, `required=false`).

**Sideloading note.** Android 13+ treats `READ_SMS`, `SEND_SMS`, `RECEIVE_SMS` and `RECEIVE_MMS` as restricted permissions for apps installed outside a trusted store. After installing an APK via `adb`, a browser or a messenger, open the app info page and enable **⋮ → Allow restricted settings** once. The app detects sideloaded installs and shows a three-step card on the permission gate. Installs from Google Play, OEM stores and preinstalled system apps are exempt; third-party stores (RuStore, APKPure, F-Droid, Amazon Appstore) count as sideloading unless the device ships them as trusted installers.

---

## Build and verify

Requires JDK 21 and the Android SDK for `compileSdk` 37.

```bash
./gradlew :app:assembleDebug                     # debug APK
./gradlew test                                   # unit tests: domain + data + app
./gradlew :app:connectedDebugAndroidTest         # instrumented tests on a connected device/emulator
./gradlew detekt ktlintCheck                     # static analysis, all modules
./gradlew checkArchitecture                      # module boundaries, by imports
./gradlew :app:lintDebug                         # Android lint (MissingTranslation is an error)
./gradlew :app:assembleRelease                   # minified release APK with baseline profile
```

Longer PDU fuzzing run:

```bash
./gradlew :data:testDebugUnitTest --tests "*MmsPduFuzzTest" -Dmms.fuzz.iterations=50000
```

Regenerate the baseline profile (needs a running API 33+ device or emulator; the generator grants the SMS role and permissions itself, so seed a long conversation first):

```bash
for i in $(seq 1 60); do adb emu sms send +79990000042 "Baseline profile message #$i"; sleep 0.12; done
./gradlew :app:generateReleaseBaselineProfile
```

CI (`.github/workflows/ci.yml`) runs `test`, `detekt`, `ktlintCheck`, `checkArchitecture` and `:app:lintDebug` on JDK 21 for every push to `main`/`dev` and every pull request, and uploads test, detekt and lint reports on failure.

### Manual check on an emulator

```bash
adb install -r -t app/build/outputs/apk/debug/MessagesApp-debug-*.apk
adb shell cmd role add-role-holder android.app.role.SMS com.m4isper.messagesapp
for p in READ_SMS SEND_SMS RECEIVE_SMS RECEIVE_MMS READ_CONTACTS READ_PHONE_STATE POST_NOTIFICATIONS; do
  adb shell pm grant com.m4isper.messagesapp android.permission.$p
done
adb emu sms send +79990001122 "Incoming SMS"    # incoming message → provider + notification
```

The emulator has no carrier MMSC/APN, so MMS handed to the system `MmsService` ends with an `MMS_ERROR_*` result code — enough to verify the WAP-push / outgoing PDU → `MmsService` → result `PendingIntent` chain. PDU parsing, composition, attachment compression and persistence are covered by `:data` Robolectric tests.

---

## Roadmap

- Release signing and store preparation
- Final RTL pass and TalkBack polish

---

## Support

No ads, no account, no telemetry — the manifest has no `INTERNET` permission, so there is nothing to monetize inside the binary. If the app saves you time:

- **[Boosty](https://boosty.to/4isper)** — a one-time donation or a monthly subscription.
- **[DonationAlerts](https://www.donationalerts.com/r/4isper)** — a one-time tip by card, no account needed.

Donations are voluntary and buy nothing: the app stays free and the source stays under Apache 2.0.

---

## License

Apache License 2.0 — see [LICENSE](LICENSE). Third-party attributions are in [NOTICE](NOTICE): the vendored AOSP MMS PDU codec in `data/src/main/java/com/m4isper/messagesapp/data/mmslib` is Copyright (C) 2007-2008 Esmertec AG and The Android Open Source Project and keeps its original Apache 2.0 headers.
