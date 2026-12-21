# Rups Launcher

A minimalist Android home-screen launcher built with Kotlin and Jetpack Compose.

## Features (v0.9)

- **Car mode** (formerly the dashboard): a big, glanceable second screen with glucose (value and trend; tap it to open the Libre app), navigation, media controls and quick stats. Open it from the long-press menu or assign it to any swipe (down, left, right). Tapping the glucose value opens the Libre app
- **Media thumbnail**, per-card dashboard switches, and hold-a-widget on home for Move up / Move down / Remove
- **Folder sorts** by most recent or most used, and a Folder popup settings (list or grid, columns, text size, opacity, dim), separately for the home screen and the drawer
- **Search extras** (calculator, unit and currency conversion, contacts, phone settings screens) and a **theme maker** (accent colour, font)
- **Focus mode** (hide chosen apps by hand or on a schedule), **automatic backups** into a folder, and **release notes** ("What's new") on the update banner
- **Car mode automation**: open on a chosen Bluetooth device or when charging, priority-only do-not-disturb while driving, and a Call card of contact buttons (all optional settings)
- **Setup guide**: a first-run walkthrough (home app, notification access, update permission, calendar), reopenable from Settings
- **Turn arrow**: the navigation card shows the maneuver picture from the Maps notification when it can be read
- **Quick launch apps** card in car mode: big buttons for the apps you choose
- **Remember car mode**: car mode stays up when you come back from another app (and after a restart), unless turned off
- **Car mode swipes**: swipe actions inside car mode (default: down closes, left/right skip tracks), and no header or close button
- **Car mode volume card**: media volume with big − / + buttons, a slider that follows the volume keys and an optional mute button; optionally the ringtone volume too
- **Car mode scroll back**: car mode can return to the top by itself after being left scrolled down (3–60 seconds, Settings → Car mode → Screen)
- **Parked car card**: remembers where you parked (the last position seen while car mode was open when your car's Bluetooth disconnects) with a walking route back and a "Park here now" button; needs the location permission, used only while the launcher is on screen
- **Agenda**: the next few calendar events under the clock on the home screen and as a car-mode card (count and all-day events in Settings → Home → Agenda); tap an event to open it
- **Mindful launch**: pick apps (Settings → Focus mode → Mindful launch) that show a pause screen before they open, with a wait of 0 to 30 seconds and an optional daily limit (strict keeps the app closed once the limit is reached)
- **Navigate shortcuts**: when no route is active, car mode shows a button per saved place plus Maps (add as many places as you like in Settings → Car mode)
- **Car mode extras**: hourly weather and quick-settings shortcuts; cards can be reordered (settings or hold a card), hidden, and auto-stack into two columns; the screen can stay on
- **Car mode quick settings**: Lock phone and Quick panel tiles next to torch, internet, Bluetooth, sound and display
- **Car mode clock and recent apps**: two more optional cards, a big clock and your most recently used apps as tiles
- **Half-width cards**: tap 1/½ per card in Settings → Car mode (or hold a card) so two cards share a row, e.g. clock and glucose side by side
- **Half-width cards scale properly**: every car-mode card adapts when set to half width (smaller media art and buttons, volume label above its slider, quick-settings tiles three to a row, app and call tiles two to a row, weather hours on two lines, battery / weather / storage as a list, smaller notification text and card padding)
- **Half-width cards fill the gaps**: car-mode cards are packed into a grid (two columns on a phone, four on a wide screen) using their real heights, so a short card never leaves empty space beside a tall one; wide cards line up with each other
- **Launch animation** (optional) and **settings search**; the drawer and dashboard buttons can also live in folders and the drawer
- **Settings redesign**: a front page of categories (Home screen, Appearance, Gestures, App drawer, Dashboard & glucose, Notifications & media, Apps & widgets, Backup & updates), each with grouped cards
- **Backgrounds and buttons**: adjustable background opacity for the drawer and dashboard, and "App drawer" / "Dashboard" buttons you can add to the favourites list
- **Swipe gestures**: swipe up, down, left and right can each open the drawer, search, the notification shade, the dashboard or any app, with a short label showing what the swipe will do
- **Attached drawer** (optional): the drawer slides up beneath the home screen as one tall page
- **Auto-update**: checks for new builds while the launcher is on screen (interval is a setting: 1 min to once a day, default 3 h), downloads them on Wi-Fi, and shows an "Install" banner on home; installs through Android's installer (you confirm). Needs "Install unknown apps" allowed once, and the GitHub token while the repo is private
- **Player buttons**: the media card shows the player's own extra buttons, such as Spotify's add to liked songs
- **Double tap**: double-tap empty home-screen space to open the drawer, search, the notification shade, car mode or any app (off by default)
- **Gestures**: double tap, triple tap and hold on empty home space (and double / triple tap in car mode), plus every swipe, can run: drawer, search, notification shade, car mode, home menu, launcher settings, flashlight, any app, or (through a minimal accessibility service, no events and no screen content) lock phone, recent apps, quick settings, power menu and screenshot. One gesture must always stay on Home menu or Launcher settings so settings can never become unreachable
- **Diagnostics**: Settings → Backup & updates shows a small crash and gesture log (never settings values, logins or notifications) with copy and share buttons
- **More gesture actions**: camera, phone dialer and a do-not-disturb toggle; swipes now work on a full, scrolling home page too
- **Per-app tweaks**: long-press an app in the drawer to rename it (shown everywhere) or hide it from search only
- **Setup guide**: an optional first step restores a backup on a new phone
- **Tests**: CI runs unit tests (gesture rules, glucose formatting) and a report-only lint
- **Profiles** (Settings → Profiles): contexts such as work, night or driving, each with its own favourites, apps hidden for a while, parts of the home screen switched off and optionally car mode. They switch on by a time window, charging or a Bluetooth device, or by hand (home menu, or the Switch profile gesture); editing favourites while one is on changes that profile's list
- **Drawer order**: sort apps A–Z, Z–A, most used or recently used; folders get their own order and can sit at the top, bottom or mixed in
- **Most used window**: choose what "most used" counts: all time, the last 7, 30 or 90 days, or fading (recent launches count more); applies to the drawer order and every most-used spot
- **Search ranking**: the drawer learns which app you pick for each text you type and shows the most picked ones first (can be switched off or forgotten)
- **Notifications on home**: choose where they sit (above or below the media player, below the widgets, or under the favourites), a card, compact or plain style, how many show and the panel opacity
- **Profile gestures and car layout**: a profile can have its own swipes, taps and hold (home and car mode) and its own car-mode cards and quick-launch apps; edits made while it is on go to the profile
- **Media gestures**: next / previous track, play / pause and skip ±15 s are available for every gesture, on the home screen and in car mode
- **Most used apps**: every recent-apps spot (home row, drawer row, car-mode card) can show the apps opened last or the ones opened most, or both at once (one row each, the most-used row skipping apps already shown above); in landscape the two home rows sit side by side when they fit (a switch under Settings → Home)
- **Accessibility**: settings rows are announced as switches, radio choices and buttons; symbol-only controls (back, move up / down, volume − / +, mute, media transport, search) have spoken labels
- **Swipe feedback**: the home screen leans after your finger during a configured swipe, ticks when it counts, and the dashboard slides in from the side you swiped
- **Glucose on home**: FreeStyle Libre value, trend and age under the clock, via a LibreLinkUp follower account (display only; greyed out when older than 10 min)
- **Navigation card**: the Google Maps / Waze next-turn notification shown on home

- **Pinned shortcuts**: "Add to home screen" from Chrome (and other apps) lands in the drawer, and can be favourited, foldered or removed. Needs Rups to be the default home app.

- Home-screen folders open as a see-through popup (Settings → "Open folders as a popup"; off = expand in place)
- Pull the drawer down from the top of its list to close it: reliable from the first touch, no need to scroll first

## Features (v0.7)

- Backup and restore of favourites, folders, hidden apps and settings (Settings → Backup)
- The drawer follows your finger when you swipe up (and down to close)
- Notifications on the home card open when tapped (including Android 14+) and swipe away
- Swipe left / right on the home screen to open apps of your choice
- Two columns in landscape, press feedback and haptics on rows, notification badges in the drawer
- Optional: dark text on light wallpapers; typing on a hardware keyboard starts a search

## Features (v0.6)

- Next calendar event and weather in the home header (both optional, off by default)
- **Recent apps row**: optional icon row at the bottom of home, up to 10 apps, optionally split over two rows
- **Scroll as one page**: optional setting (Settings → Home) so the clock, media, widgets and favourites scroll together
- **Favourites as icons or a grid**, **media player settings** (art, buttons, seek bar, size, opacity), and a **Launcher settings button** for home or the drawer
- **Car mode media card** options (art, artist, extras, seek bar) and a "Settings for this card" entry when you hold a car-mode card
- **Car mode notifications card** (tap to open, ✕ to clear), and card shortcuts that open settings scrolled to the right group
- **More header control** (item order, 12/24-hour time, date styles, text size and weight), an **icon grid for the app drawer**, and a fixed-width seek-bar time
- **Full screen mode**: hide the status bar, or the status and navigation bars, while the launcher is showing (Settings → Appearance)
- **Backups restore places, contacts and logins**: places, addresses and call contacts are included by default; logins when you set a backup password once (kept encrypted on the phone, used by every backup, automatic ones too). **Camera cut-out and extra top padding** for full screen mode
- **Search button styles**: round, pill with a label, or a bar along the bottom; position, size and background are adjustable
- **Header layout**: stacked, details beside the time, or one compact wrapping row; toggle date/battery and set the time size (Settings → Home)
- App shortcuts ("New message", …) at the top of an app's long-press menu
- Home-screen widgets (long-press the home screen → Add widget)
- Web search from the drawer when nothing matches, and a row of recent apps at the top of the drawer
- Work-profile apps in the drawer (💼, badged icons), with pause/resume in Settings
- In-app update check against GitHub releases (CI publishes every build as a pre-release)

## Features (v0.5)

- Search button on the home screen opens the app drawer with the search field focused and the keyboard up
- Folders are pinned to the top of the drawer; a "New folder" row and an "Add apps" picker make filling them quick
- Left-aligned list with app icons, battery % in the header, text shadows; folders expand in place. Settings → Layout switches to a right-aligned, large-text look
- Faster alphabet scroller: reacts instantly on touch, with pre-loaded icons

## Features (v0.3)

- Swipe down in the app drawer (from the top of the list) to close it
- Folders in the drawer and in favourites: long-press an app → Add to folder…; tap a folder to open it; rename, delete, or favourite a folder with a long-press

## Features (v0.2)

- Settings (long-press empty space on the home screen): clock/notification/media toggles, left or right alignment, favourites text size
- Drag-to-reorder favourites (long-press a favourite → Reorder)
- Hide apps from the drawer (long-press → Hide app); unhide in Settings
- Swipe down on home: notification shade, search, or nothing
- ADW/Nova-compatible icon packs for drawer icons
- Haptic, magnifying alphabet scrubber

- Right-aligned favourites list, large text, one-handed friendly
- Swipe up for the A–Z app drawer with a draggable alphabet scrubber
- Instant search (IME "Search" launches the top match)
- Long-press menu: add/remove favourite, app info, uninstall
- Notification list and per-app badge counts (via `NotificationListenerService`)
- Media widget with play/pause/skip for the active media session
- Live app list: installs/uninstalls are picked up via `LauncherApps.Callback`

## Build

CI builds on every push. Only pushes to `main` publish an installable update, and only when the release
signing key is configured; other branches just prove that the code builds (a debug APK is attached to the run).

**One-time signing setup.** Updates install over each other only when every build is signed with the same private
key, and that key must never be committed. Create it once and store it as repository secrets:

```
keytool -genkeypair -v -keystore release.keystore -alias rups -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.keystore      # paste into the secret RELEASE_KEYSTORE_BASE64
```

Secrets to add (Settings → Secrets and variables → Actions): `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`,
`RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`. Keep a second copy of the keystore somewhere safe: lose it and every
installed copy has to be uninstalled before the next build can be installed. Builds signed with an older key (the
former public debug key) cannot be updated in place; uninstall once, then install the first release-signed build.
Download it from the latest "Build APK" run (artifact `rups-launcher-apk`) or from the build-N pre-release.

Locally, with Android Studio or the Android SDK installed:

```
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk   # signed with your local debug key
```

Then press Home and choose **Rups Launcher** as the default home app. For notifications and
media, tap "Enable notification access" on the home screen and grant access.

## Layout

| Path | Responsibility |
| --- | --- |
| `data/AppRepository` | Installed apps, launch/uninstall/app-info, icon loading |
| `data/LauncherPrefs` | Favourites persistence |
| `notifications/` | Listener service and the `NotificationStore` bridge to the UI |
| `LauncherViewModel` | UI state: favourites, drawer open/closed |
| `ui/` | `HomeScreen`, `AppDrawer` (with scrubber), theme |

## Privacy, permissions and trust

This section describes current behaviour. It documents; it changes nothing.

### What leaves the device

There is **no telemetry and no analytics** of any kind: no crash reporter, no tracking IDs, no third-party SDKs that phone home. The only network traffic is the optional features below, each off until you switch it on (the update check excepted, see below).

| Feature | Host | What is sent |
| --- | --- | --- |
| Weather (optional) | `geocoding-api.open-meteo.com`, `api.open-meteo.com` | The city name you typed (geocoding), then the resulting latitude / longitude (forecast) |
| Currency conversion in search | `api.frankfurter.app` | A rate lookup for the currencies you typed |
| Update check and download | `api.github.com` (release list and assets) | A request for the repository's releases. An optional GitHub personal access token (set in Settings) is sent as the auth header only to GitHub |
| Glucose (opt-in) | `libreview.io` (LibreLinkUp) | Your LibreLinkUp follower login, to fetch the current value and trend |
| Web search from the drawer | your browser / search engine | Only when you tap the web-search entry; the query is handed to the browser |

### Permissions

Every permission below is either requested at runtime when you switch on the feature that needs it, or is a special access you grant by hand in Android settings. Nothing is used until then.

| Permission / access | Used for | How it is gated |
| --- | --- | --- |
| `READ_CALENDAR` | Agenda (next events on home and in car mode) | Runtime prompt when Agenda is switched on |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Parked-car and speed cards | Runtime prompt; read only while the launcher is on screen |
| `CALL_PHONE` | Call card buttons in car mode | Runtime prompt when you use a call button |
| `SYSTEM_ALERT_WINDOW` (display over other apps) | Starting car mode from the background | Special access, granted by hand in Android settings; optional |
| `BLUETOOTH`, `BLUETOOTH_CONNECT` | Open car mode / switch profile on a chosen Bluetooth device, parked-car detection | Runtime prompt (Android 12+) when you pick a device |
| `ACCESS_NOTIFICATION_POLICY` | Priority-only do-not-disturb while driving, DND gesture | Special access, granted by hand; optional |
| Notification listener | Notifications card, badges, media controls, navigation card | Special access, granted by hand ("Enable notification access") |
| Accessibility service | Lock phone, recent apps, quick settings, power menu, screenshot gestures only. No events are read and no screen content is accessed | Off until you enable it in Android accessibility settings; optional |
| `REQUEST_INSTALL_PACKAGES` | Installing launcher updates | "Install unknown apps" is allowed once by hand; Android still asks you to confirm each install |
| `REQUEST_DELETE_PACKAGES` | Uninstall from the long-press menu | Android confirms each uninstall |
| `QUERY_ALL_PACKAGES` | A launcher has to list every installed app | Manifest-level; no data is sent anywhere |
| `INTERNET`, `ACCESS_NETWORK_STATE` | The network features above; skipping big downloads on mobile data | Manifest-level |
| `EXPAND_STATUS_BAR` | Opening the notification shade from a gesture | Manifest-level |

### Self-update trust

Updates are downloaded from the **GitHub release assets** of this repository and installed through Android's package installer, which you confirm. Android only accepts an update signed by the **same signing key** as the installed app, so a file from anywhere else, or one signed with another key, is rejected by the installer. The trust therefore rests on two things: control of this GitHub repository's releases and of the release signing key (see Build). Who may merge to `main` and who may run the publish job are GitHub repository settings (branch protection, environment gating) that belong to the repository owner; this README does not change them.

### Backups

Backups are written to a **folder you choose** (Android's storage access framework), including the automatic ones. By default, saved places, call contacts and Bluetooth device addresses are stored **unencrypted** in the backup file. They are encrypted only if you set a **backup password**. Keep backup folders somewhere you trust, or set a password.

### LibreLinkUp credentials

The LibreLinkUp login is stored on the device, encrypted with an Android Keystore key (AES-GCM). It is excluded from Android's own backups. It is included in the launcher's own backup file only when a backup password is set (then it is encrypted with it). Whether to keep this on the device at all is an open owner decision; this is the current behaviour.
