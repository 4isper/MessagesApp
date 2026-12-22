# MessagesApp

An SMS/MMS app for Android built as the next app in the Contacts ecosystem: everything stays on the phone. The manifest has **no `INTERNET` permission** — SMS travels through the carrier's SMS channel, MMS is downloaded by the system telephony service over the carrier's MMS APN, and conversations live in the system Telephony provider, not in an app-private database. Kotlin and Jetpack Compose, the same brand and design tokens as Contacts, one codebase for phones, foldables and tablets.

The app is a full default SMS handler: it receives `SMS_DELIVER` and MMS `WAP_PUSH_DELIVER`, writes incoming and outgoing messages to the system provider, sends SMS through `SmsManager`, downloads MMS through the system `MmsService`, shows notifications and answers `SENDTO` from other apps (for example, the "Message" action in Contacts).

The UI mirrors the current Contacts design system: conversation rows are cards on `surfaceContainerLow`, the home top bar is a Material 3 search field with Settings and an overflow menu, choices open bottom sheets, and Settings uses section cards with 40 dp icon rows and value sheets. Like Contacts, the app ships 249 languages (English plus 248 translations), with a searchable in-app language picker and the system per-app language page on Android 13+.

## Status

Current build (v0.1.0): conversation list, archive and blocking, chat with drafts, message actions, SIM selection and delivery reports, sending, receiving (SMS and MMS), rich notifications, settings, home screen widget, app shortcuts, default SMS role request, adaptive layout.

- **Conversation list** — threads from `content://mms-sms/conversations` shown as cards, last message, time, unread badges, search across names, numbers and message text in the top-bar search field (expands with a back arrow), single-initial avatars from contacts (photo or initial). The top bar collapses while the list scrolls down and slides back on scroll up (enter-always, like Contacts); in search mode it stays pinned. Each card has an overflow menu to archive, block the number or delete the thread; long-press opens the same menu with a light haptic tick. Archive and blocked numbers live in the top-bar overflow menu. Cards can also be swiped: from the start to archive and from the end to delete by default, with the action, highlight icon and accent colour configured per edge in Settings → Swipe actions (archive, delete, block number, mark as read, mark as unread, call, pin, mute notifications or no action; the picker shows a two-frame gesture preview). In the archive the archive swipe returns the conversation to the main list. A saved draft replaces the last message snippet with «Draft: …» in accent colour, and row times follow the system 12/24-hour setting.
- **Archive** — archived conversations are hidden from the main list and shown on a separate screen; a new incoming SMS returns the conversation to the main list. Deleting from the archive uses the same undo window as the main list.
- **Blocked numbers** — blocking hides the conversation and silences notifications; blocked messages stay in the provider and come back after unblocking. Numbers are matched by digits, so formatting and the `+7`/`8` prefix don't matter.
- **Chat** — SMS and MMS messages of a thread, day headers with the weekday for older dates, incoming/outgoing bubbles that hug their content up to 420 dp, delivery status (sending / sent / failed / not delivered), and a composer bar whose background covers the keyboard and navigation insets so list content never bleeds underneath. Auto-scroll only follows the bottom when you were already there or sent the message yourself; while reading older messages a **scroll to latest** button appears for new arrivals. Timestamps follow the system 12/24-hour setting. Loading shows bubble skeletons; opening the chat marks the thread read and cancels its notification. Above the input a live SMS counter shows the part count and how many characters remain in the last part, switching from GSM-7 (160/153) to Unicode UCS-2 (70/67) when needed. The chat text size (small / default / large) is selected in Settings. MMS bubbles show the subject, joined text parts and attachments rendered straight from the Telephony provider without any network — images as previews, other files as named chips — whether the MMS was downloaded by this app or by another SMS app.
- **Drafts** — the composer text is saved per thread (or per address for a chat without a thread yet) as you type, restored when the chat is reopened, and cleared after a successful send; the conversation list marks rows with a saved draft («Draft: …»).
- **Message actions** — long-press a bubble (with a haptic tick) for **Retry** (failed messages), **Copy**, **Share**, **Select text** (system selection with copy/select all), **Details** (address, SIM, time, type, status) and **Delete**. Links, email addresses and phone numbers in the text are underlined and tappable (opened by external system apps, no `INTERNET` needed) without breaking long-press. A failed message turns into an error-coloured bubble with a «Not sent · Retry» label, taps to resend through the same provider row, and a snackbar with **Retry** appears when the asynchronous send result fails; a synchronous SmsManager rejection removes the never-sent row so the text stays a single draft instead of duplicating as a bubble.
- **Undo** — deleting a conversation is delayed by a 4-second undo window: the row hides at once, a snackbar offers **Undo**, and the provider is cleaned only when the window closes. Archiving and blocking also offer **Undo** in the snackbar; destructive confirmations give a medium haptic tick.
- **Header actions** — the title shows the contact name with the phone number as a subtitle (so multi-number contacts are unambiguous), call in the dialer, open the contact card, or add an unknown number to contacts. In group threads incoming bubbles are labelled with the sender's contact name (or number). A brand-new empty chat focuses the composer and opens the keyboard once.
- **Sending** — the message is written to the provider as `outbox` first (so it appears immediately as "sending"), then handed to `SmsManager`; `SmsSentReceiver` moves it to `sent` or `failed`.
- **SIM selection** — with several active SIMs a chip above the composer opens a bottom sheet to pick the SIM for the conversation; the choice is remembered per conversation, and conversations without their own choice use the default SIM from Settings (or the system default). Requires `READ_PHONE_STATE`: without it, messages go through the default SIM and the chip stays hidden.
- **Delivery reports** — every SMS is sent with a delivery report request; a delivered message shows a double check, a failed report shows "Not delivered" in red. The Telephony provider doesn't store reports, so they live in app-private preferences; retrying a message clears its old report. Multipart failure wins over success of another part.
- **Receiving** — `SmsDeliverReceiver` (default SMS app only) reassembles multipart SMS, stores them in `inbox` and posts a notification per thread; a chat that is open on screen is not notified and is marked read automatically; messages from blocked numbers are stored silently.
- **MMS receiving** — `MmsReceiver` decodes the WAP push (`M-Notification.ind`) and asks the system `MmsService` to download the PDU (`SmsManager.downloadMultimediaMessage`), so the network is opened only by the telephony process over the carrier's MMS APN — the app itself still has no `INTERNET` permission. The downloaded `M-Retrieve.conf` is parsed by the vendored AOSP MMS PDU codec (`data/.../mmslib`, Apache 2.0), saved into the Telephony provider (message row, addresses, text parts inline and binary parts in the provider's `app_parts`), then treated like an incoming message: the thread returns from the archive and a notification is posted unless the sender is blocked or matches the spam rules (checked before the download, too). Temporary PDU files live in app storage and are shared with the phone process through a `FileProvider`. Expired notifications are dropped; `MMS_ERROR_RETRY` is retried up to three times via an alarm.
- **Notifications** — `MessagingStyle` with the conversation history, inline **Reply** (sends the SMS without opening the app and refreshes the notification), **Mark as read**, **Call** (opens the dialer with the number) and **Block** (silently blocks the sender) actions; tapping opens the chat. The unread reminder interval is configurable in Settings (off, 1, 5, 15 or 30 minutes), and failed SMS trigger a "Message not sent" notification with Retry when their chat is closed. When **Hide notification previews** is on, notification previews and OTP actions are hidden — the shade shows only "New message / Content hidden"; this switch is separate from **Hide content in app switcher** (`FLAG_SECURE`), which blocks screenshots and hides content in the app switcher.
- **Settings** — Contacts-style section cards: theme (system / light / dark) in a bottom sheet, dynamic wallpaper colors on or off (Android 12+), language (opens the language picker), swipe actions (opens the per-edge picker with a two-frame gesture preview, mirrored for RTL), incoming notifications on or off (turning them off removes the shown notifications and incoming SMS are still stored silently), a link to the system notification settings, default SIM for conversations without their own choice (with several SIMs, picked in a bottom sheet), and the app version with the privacy note. Stored in app-private preferences; the theme is applied immediately, including the system bar icons.
- **Languages** — 249 languages (English plus 248 translations, the same set as Contacts), `locales_config.xml` and `android:localeConfig` put the app on the Android 13+ per-app language page. Settings → Language opens a searchable picker: system language first, then every language sorted by its name in the current UI language with the native name as the subtitle. The choice is mirrored to `LocaleManager` on Android 13+ and applied through a context wrapper on older versions — for the activity, the widget, notifications and launcher shortcuts. RTL layouts are fully mirrored (Arabic, Hebrew, Persian, Urdu and others) and phone numbers are bidi-isolated so the leading `+` stays on the left.
- **New conversations** — from `SENDTO sms:`/`smsto:` intents (with an optional `sms_body` prefill), from **Share text** (`ACTION_SEND text/plain`), from the notification tap, or from the FAB bottom sheet; the provider creates the thread on the first send.
- **Home screen widget** — Jetpack Glance widget in the Contacts style: title bar (hidden on short widgets), rounded rows with an initial avatar, title, last message snippet, time and unread badge; tapping a row opens that chat. The widget follows the app theme (light/dark) and language, has generated previews on Android 15+, and is added from Settings → Add widget or from the system widget picker. Adding or reconfiguring a widget opens a picker that pins one conversation to that widget instance (or keeps the recent list), and unread rows offer a quick **Mark as read** action. When the app lock is on, the widget and dynamic launcher shortcuts hide their content behind a lock message. It refreshes on incoming SMS, reading, archive, block, delete and sends, and a `JobScheduler` content trigger re-reads the provider when messages change outside the app. Empty state and a no-SMS-permission state are included.
- **App shortcuts** — static launcher shortcuts **New message** (opens the new-message sheet) and **Archive**, plus up to three dynamic chat shortcuts (unread conversations first) that open the conversation directly; updated as the conversation list changes.
- **Permissions and role** — rationale screen for SMS / contacts / notifications, a banner with the system role dialog when the app is not the default SMS app, re-checks on resume.
- **Adaptive layout** — list-detail panes from medium width (foldables, tablets), Material You dynamic color with the Contacts teal/amber brand as fallback, light and dark themes, RTL support. On wide windows the chat top bar and composer align to the same reading column as the messages, and archive, blocked numbers, settings and the language picker constrain their lists to it.
- **Conversation tools** — pin chats to the top, mute notifications per chat (silent channel), mark the last message unread again (menu, swipe action and chat overflow) and multi-select chats for batch archive, mark-read or delete with undo. Blocked words hide matching incoming SMS silently; they are managed in Settings → Blocked words.
- **Spam folder** — local spam rules (unknown senders, keywords, number masks like `900` or `+7999*`) quietly move matching incoming SMS into Settings → Spam without notifications; the Spam screen lists them with **Not spam** and **Block** actions, and the rules screen edits the switch, keyword list and mask list. Everything runs on-device and applies to new incoming messages.
- **Search** — the list search also finds message text across all conversations (SMS and MMS subjects/text parts) after a short debounce, showing highlighted snippets in a Messages section that open the chat scrolled to the matched message; hits are capped at 50 newest matches. The chat top bar has its own search: match counter, previous/next arrows, highlighted matches and a scroll-to-match jump. Long threads render a window of the latest messages with a "Show earlier messages" button that keeps the reading position.
- **Quick replies and scheduled SMS** — ready-made replies are managed in Settings → Quick replies and inserted from the composer's reply button; the composer can also schedule the current draft (in 1, 3 or 24 hours, or on any custom date and time picked with date and time dialogs) via an alarm, with a scheduled-message strip above the composer that shows the time and allows cancelling. Settings → Scheduled messages lists the whole queue with cancellation, plus a battery optimisation hint and a shortcut to the system app settings in case an OEM delays alarms. Pending scheduled messages are stored locally, survive restarts and are restored after reboot, app update or a force-stop; if the carrier/radio rejects a send the message is kept and retried every minute instead of being lost. SMS with a verification code show a "Copy code" chip (and a Copy code notification action); the new-message sheet accepts several comma-separated recipients for a one-shot broadcast that lands in each recipient's own thread.
- **Chat extras** — forward a message to another conversation (loads it into that chat's draft; forwarding to a group thread addresses every participant), copy the number from the chat menu, retry all failed SMS from the chat overflow menu, batch-select messages to copy, share or delete, and unread chats get a reminder notification at the configured interval (muted chats are skipped).
- **Export, import and security** — Settings → Export conversations writes all SMS and MMS (address, subject/text body, timestamp, direction, read state, `mms` flag, MMS attachment metadata) as a JSON file through the system file picker (no network) and can optionally encrypt it with a password (AES-256-GCM, key derived with PBKDF2-HMAC-SHA256); importing asks for that password when the file is encrypted. Settings → Import conversations restores messages from the app's own JSON export or from an SMS Backup & Restore XML file, skipping duplicates so importing the same file twice is safe. Settings → Security adds a 4-digit PIN app lock with an auto-lock timeout (immediately / 1 / 5 minutes after leaving the app), change PIN, optional biometric unlock on devices with enrolled fingerprints/face (PIN stays the trust anchor and is always available as fallback), a separate switch that hides notification previews and OTP actions, and a switch that sets `FLAG_SECURE` to hide content in the app switcher and block screenshots.
- **Roadmap** — MMS sending (attachment picker and compression, composing `M-Send.req`, handing it to the same system `MmsService` so the app still never touches the network) and release preparation (LICENSE, signing, baseline profile, CI gates, accessibility/RTL pass).

## Architecture

Multi-module Clean Architecture with a build-enforced dependency rule — `:domain` (pure Kotlin) ← `:data` (android-library) ← `:app`:

```
MessagesApp/
├── domain/   # models, repository ports, use cases, conversation search (+ JVM tests)
├── data/     # Telephony provider reader/writer, MMS PDU codec (mmslib/) and system MmsService download/persistence, contacts lookup, SmsManager sender, SIM list, drafts, archive/block, delivery reports, settings, repositories
└── app/      # presentation/, di/, ui/
    ├── presentation/   # conversations/, chat/, archive/, blocked/, settings/, navigation/, incoming/, intent/, shortcuts/, widget/, common/
    ├── di/             # Metro dependency graph (AppGraph, UseCaseProviders)
    └── ui/             # design system: theme tokens + components + adaptive helpers
```

- **DI — Metro** (compile-time, no KSP/KAPT), the same choice as Contacts.
- **Navigation — Navigation 3** (`NavDisplay` + `NavBackStack`) with the Material adaptive `ListDetailSceneStrategy` and shared slide/fade transitions.
- **Design system** — the same theme tokens and shared components as Contacts: `AppMenu` (rounded `surfaceContainerHigh` dropdown, destructive items in `error`), `AppBottomSheet` (choice and input sheets), `BrandIcons`/`BrandIcon`, `ConfirmDialog` with `danger`, `ListSkeleton` for loading lists, `SettingsSection` cards with 40 dp icon circles, and the M3 search-field top bar.
- **State** — single `UiState` + sealed `Loadable<T>` per screen, `StateFlow` from ViewModels, `ContentObserver` flows in `:data` so the UI updates as soon as the provider changes.
- **Data** — `content://mms-sms/conversations?simple=true` for threads, `content://sms` and `content://mms` for messages (including `mms/<id>/addr` and `mms/<id>/part`), `PhoneLookup` for contact names and photos (no contact copies). Sending and receiving write to the provider as the default SMS app. The MMS PDU codec is vendored from AOSP Messaging `mmslib` (Apache 2.0) with the package renamed and a fix in `PduComposer` (`Message-Size` is written as a plain Long-integer, matching `PduParser`); MMS downloads are delegated to the system `MmsService` through `SmsManager.downloadMultimediaMessage`, while the app keeps all temporary request state in private storage.
- **Static analysis** — Detekt + ktlint on every module (`detekt`, `ktlintCheck`), and `checkArchitecture` that fails the build on an import crossing a module boundary.
- **Tests** — JVM tests on every module: `:domain` use cases (including PIN hashing/change, backup JSON/import/encryption, SMS segmentation, spam filtering, schedule time and reminder options), `:data` on Robolectric with a fake `ContentProvider` (provider reader/writer, MMS notification/retrieve PDU codec, MMS request queue/retries, MMS persistence into `mms`/`addr`/`part` and its rollback, MMS text parts and attachments, import with dedupe, MMS search/export, multipart intake, send/delivery receivers, repositories, scheduled/security/spam/settings stores, contact lookup, SIM list, `ContentObserver` flow), `:app` formatting, chat timeline, ViewModel tests with fake repositories (`ChatViewModelTest`, `SettingsViewModelTest`, `SpamViewModelTest`, scheduled/spam/notification/start-action/widget-config tests), Compose UI tests for swipe actions, search results/top bar, selection mode and the composer SMS counter, component `@Preview`s, language catalog and Robolectric locale smoke tests (every shipped locale renders its own strings, the language wrapper honours the stored choice and the system per-app locale).

## Stack

Versions below are a snapshot; the source of truth is `gradle/libs.versions.toml`.

| Library | Version |
|---|---|
| Kotlin / AGP / Gradle | 2.5.0 / 9.5.3 / 9.9.x |
| Compose BOM / compileSdk / minSdk | 2026.12.00 / 37.1 / 29 |
| Metro DI | 1.6.1 |
| Navigation3 / Adaptive | 1.2.2 / 1.4.0-alpha03 |
| Glance (appwidget + material3) | 1.2.0 |
| Coil / kotlinx.serialization / coroutines | 3.7.0 / 1.13.0 / 1.11.0 |
| Detekt / ktlint-gradle | 2.0.0-alpha.8 / 15.0.1 |

## Permissions

No `INTERNET`, no `ACCESS_NETWORK_STATE` — the app cannot open a socket at all.

| Permission | Why |
|---|---|
| `READ_SMS` | read threads and messages from the Telephony provider |
| `SEND_SMS` | send SMS through `SmsManager` |
| `RECEIVE_SMS` | receive `SMS_DELIVER` as the default SMS app |
| `RECEIVE_MMS` | receive the WAP push for an incoming MMS and hand its download to the system `MmsService` |
| `READ_CONTACTS` | resolve names and photos for numbers; optional |
| `READ_PHONE_STATE` | list active SIM cards for per-conversation SIM selection; optional |
| `POST_NOTIFICATIONS` | incoming message notifications on Android 13+ |
| `VIBRATE` | notification vibration |
| `RECEIVE_BOOT_COMPLETED` | restore scheduled SMS alarms and re-schedule the widget content trigger after reboot (persisted jobs cannot watch content URIs) |

Telephony hardware is optional (`android.hardware.telephony`, `required=false`).

## Build & verify

Requires JDK 21 toolchain and the Android SDK for `compileSdk` 37.

```bash
./gradlew :app:assembleDebug                     # debug APK
./gradlew test                                   # unit tests: domain + data + app
./gradlew detekt ktlintCheck                     # static analysis, all modules
./gradlew checkArchitecture                      # module boundaries, by imports
./gradlew :app:lintDebug                         # Android lint (MissingTranslation is an error)
```

Manual check on an emulator (default SMS app, permissions via adb). Scheduled SMS alarms are restored on boot and package update via `ScheduledSendBootReceiver`; biometrics use AndroidX Biometric with the system prompt and a "Use PIN" fallback:

```bash
adb install -r -t app/build/outputs/apk/debug/MessagesApp-debug-*.apk
adb shell cmd role add-role-holder android.app.role.SMS com.m4isper.messagesapp
for p in READ_SMS SEND_SMS RECEIVE_SMS RECEIVE_MMS READ_CONTACTS READ_PHONE_STATE POST_NOTIFICATIONS; do
  adb shell pm grant com.m4isper.messagesapp android.permission.$p
done
adb emu sms send +79990001122 "Incoming SMS"    # incoming message -> provider + notification
```

The emulator has no carrier MMSC/APN, so an MMS download handed to the system `MmsService` ends with `MMS_ERROR_CONFIGURATION_ERROR` (result code 7) — enough to verify the WAP-push → `MmsService` → result `PendingIntent` chain without a real carrier. Successful MMS parsing and persistence are covered by the `:data` Robolectric tests.

## License

Apache 2.0 — see [LICENSE](LICENSE) (to be added).
