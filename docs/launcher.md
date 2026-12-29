# The launcher

[Back to the README](../README.md#the-launcher)

A small native home screen for Android TV: **about 609 KB**, plain Java, built for TVs with 1 GB of RAM.
No blur, no video, no background services. This page has the details the
README leaves out: settings, languages, remote keys and building it yourself. Every key a theme can
set is in [`themes/README.md`](../themes/README.md#keys), and the opt-in switches with their
screenshots are in [`docs/switches.md`](switches.md).

**This fork and the network.** Upstream's launcher has no network permission; this fork's has `INTERNET`
(and `REQUEST_INSTALL_PACKAGES`) for two things only. Updates: the latest GitHub Release of
`adoftgggg/cleanyourtv`, checked at most once a day while Home is on screen, its APK verified against
the Release's SHA-256 and this fork's signing certificate before Android's installer opens (`Ota.java`).
Weather: `api.open-meteo.com`, and `geocoding-api.open-meteo.com` for the city search, only once a city
is set and only while Home is on screen (`HomeWeather.java`). Nothing else is contacted, and there is no
analytics or telemetry.

## Which TVs

The **TV** needs Android 8.0 (API 26) or newer: `minSdk` is a compile-time floor in
[`launcher/app/build.gradle`](../launcher/app/build.gradle), and the install script asks the TV for
`ro.build.version.sdk` before it builds, so an older set is told both numbers instead of failing at
`pm install` (see [Troubleshooting](TROUBLESHOOTING.md) for what is left on such a set).

## Build it yourself

It needs JDK 17 and Android SDK platform 34. On macOS: `brew install openjdk@17 android-commandlinetools`
and `sdkmanager "platforms;android-34" "build-tools;34.0.0"`. On Linux the install script finds
`~/Android/Sdk` and the `java` on your PATH.

The build reads three project properties. The first is `launcherApplicationId`
([`launcher/app/build.gradle`](../launcher/app/build.gradle)), and answers `com.gathin.tvhome` when it is
not passed. It exists because some firmware only accepts a package name it allowlists as Home, so those
sets are built under another id - `com.ts.launcher` on China-market Xiaomi, `com.coocaa.tvhome` on a
Coocaa. `launcher/build-and-install.sh` builds and installs the default id, and takes another one itself:
`LAUNCHER_APPLICATION_ID=com.ts.launcher launcher/build-and-install.sh` (the PowerShell twin's
`-LauncherApplicationId`) builds the APK under it and addresses it in the steps after - the start check,
the Home handover, the accessibility grants - instead of the default. It is opt-in with no detection: the
allowlist is a property of the installed launcher, so nothing tells a China set from a global one
beforehand. The classes do not follow the id, so the component reads
`com.ts.launcher/com.gathin.tvhome.MainActivity`, and the scripts spell the class out when the two names
differ. Building outside the script still works: `./gradlew assembleRelease -PlauncherApplicationId=<id>`
leaves the APK in `launcher/app/build/outputs/apk/release/app-release.apk`. The
[device notes](devices/) and [Troubleshooting](TROUBLESHOOTING.md) name the id each such set wants.

The second is `bootListing`, `false` unless passed. `BOOT_LISTING=1 launcher/build-and-install.sh` (the
PowerShell twin's `-BootListing`) builds the launcher's do-nothing `BOOT_COMPLETED` receiver enabled, so
Hisense's Launch Management lists the launcher and it can be switched on there. Hisense `songshan` sets on
Android 11 need it for the remote's helpers to bind after a restart; see [Troubleshooting](TROUBLESHOOTING.md).

The third is `launcherProcessName`, which defaults to `launcherApplicationId`. Its one use is Xiaomi
MFTP0 (Android 9): the firmware's standby handler force-stops every process whose name has no colon, so
`-PlauncherProcessName=:home` runs the launcher in a private `:home` process that survives standby
(#1434). On that set it is combined with the China-market id:
`./gradlew assembleRelease -PlauncherApplicationId=com.ts.launcher -PlauncherProcessName=:home`; the
[redmi-mitv-mftp0 note](../examples/redmi-mitv-mftp0/debloat.txt) has the details. The build scripts do
not pass it.

## Configure

[`config.xml`](../launcher/app/src/main/res/values/config.xml) sets:

- the dock order, hidden apps and the Live TV package;
- columns (tiles shrink from 5 up) and rows under the dock;
- an optional VPN app for the network pill;
- `reduced_motion`, for TVs whose GPU cannot keep up.

Themes set the same keys plus a background colour and a wallpaper.

## Launcher settings and the default home

Click **Settings** for the TV's own settings. Hold OK on it for its menu:

- **Launcher settings**. With `launcher_settings_button` a click opens those instead, and the menu
  leaves the row out.
- **Native settings**, where the TV ships a settings app of its own beside Android's - Xiaomi China,
  TCL/FFALCON and Fire OS are in `settings_fallback_components` - because that app holds pages
  Android's has no row for, such as Xiaomi's Account & Security with the ADB switch.
- **Module cards**, with `module_cards`.
- **Edit dock**, with `dock_row`.
- **Reorder apps**: OK picks an app up, the arrows move it, Back places it, and Back again finishes.
  With `tile_menu` (on by default since 3.3), holding OK on a tile offers **Move**, which picks that app up straight away.
- **Restart…** while `HomeKeyService` runs, which opens the system power menu (a launcher may not
  restart the TV itself).

**The tile menu.** With `tile_menu` (on by default since 3.3), holding OK on a tile - or pressing the
remote's Menu key - opens a small menu: **Add to dock** on a tile outside the dock, **Replace with
another app** on one already in it (both with `dock_row`), then **Move**, **Remove from Home** (with the
app library) and **App info** where the firmware has that page. Add to dock asks for a dock place and
swaps the app into it; Replace asks for the app instead, and the two swap places. Back goes a step back,
and from the first step it leaves the menu. An empty dock place has no menu.

**Edit dock** (the Settings menu row, with `dock_row`) starts the same mode from the other end: focus begins
on the dock, OK on a place dims the other places, and focus moves on to the grid, where OK on any tile swaps
that app into the chosen place and ends the mode. Arrows move focus as usual, and an app under OK is never
opened while the mode is on. Back goes one step back - from choosing the app to choosing the place, then out
of the mode - and leaving the mode is where the new order is saved, so Back twice is a way out without a swap.

The launcher's own page has two panes: on the left its title, the version, the update button and what the focused row
does; on the right the rows, each with its current value at the far end, in two groups. The update button says
**Install 3.6.2**, in solid blue, when a newer version is known: OK downloads it, verifies it and opens Android's
installer. Otherwise it says **Check for updates**. Opening the page checks the latest Release too. Updates
are automatic, with nothing to switch on: when Home first shows after a start, then at most once a day, the latest
Release is checked; a verified update opens the installer over Home, never over an app, and needs one OK. Top to bottom:

- **Home**
  - **Reorder apps**, only with `launcher_settings_button` (on by default in this fork), the same as the menu's.
  - **Weather**: Off, or a city typed with the remote's keyboard and picked from the matches. The current
    temperature and sky then show above the date, from Open-Meteo, refreshed at most every 30 minutes while
    Home is on screen. Off clears the city and hides the line.
  - **Appearance**: **Dark** (the default), **Light** or **Auto**, for every launcher screen. Auto is light
    from sunrise to sunset, computed offline for the weather city (else `latitude` and `longitude` in
    `config.xml`, else 07:00 to 18:30); the row says when it changes next ("Auto · light until 17:00"), and
    Home rebuilds itself in the other colours when the sun rises or sets.
  - **Night mode** on or off: Home is dimmed by `night_dim` percent between `night_start_hour` and
    `night_end_hour` (`config.xml`, 22 to 7 and 40% as shipped). On by default (`night_mode`).
- **System**
  - **Open on start**, only with `open_on_start_choice`: Off, or an app that opens instead of Home the
    first time Home comes up after the TV starts. Once per boot, so Home and Back still reach the launcher.
  - **Reset my choices** goes back to the theme's appearance, night mode and open-on-start. The
    weather city and the order of the apps stay.

This fork fixes Home's layout in `config.xml` and offers no row to change it: four apps per row, no grid
rows under the dock, no band around the dock (`dock_band`), animations on and advanced effects off, no wallpaper, clocks in 24-hour time (`clock_format`). Choices an
older version saved on the TV for those are dropped at start (`FixedLayout`). A theme's `config.json` can
still set them.

**The seasons.** Beside the clock Home shows the season, or the day's event: a lit Christmas tree in a snowy forest, carved
pumpkins, a chocolate rabbit among painted eggs, the Eiffel Tower under fireworks (`season_scene` in [`themes/README.md`](../themes/README.md)
lists them all). Each is a picture, one for the day and one for the night, that never moves; its ground runs on under the clock,
where a veil keeps the words readable. Over it snow crystals, petals, leaves or foil fall, turning as they go, butterflies and bats
fly, fireworks burst, candles burn and bulbs sparkle, some thirty steps a second, until nobody has touched the remote for ten
minutes. The scene changes by itself at midnight, and between its day and night pictures with the appearance. The greeting names
the day too. Every scene was made for this launcher; the scripts that make them are in
[`launcher/seasons`](../launcher/seasons/CREDITS.md).

**The clock.** Between the top buttons and the dock, the time in large figures, with the greeting over it and the
weather and the date under it. The focused tile alone says which app it is: no name and no second picture repeat it.
With Hebrew, `cinematic_home`, `top_menu`, `single_row`, `show_stats`, `game_day`, a race calendar, a Shamsi or lunar date,
`date_below_clock`, `rows_below_dock` or `dock_title` off, the header stays small, as in the original launcher.

**The light.** The whole screen is bathed in the focused app's colour:
three pools of neighbouring hues that run into each other from side to side and melt into the background towards the
bottom, with no shape or edge (`LightField`). They stay deep in dark and pale in light behind the words, so the text
reads on any app's colour. The pools drift slowly round while Home is on screen; they wait while somebody is moving
about, and stop after ten minutes without a key.

From one app to the next the colours glide, and one soft white light passes over the logo on the focused tile, the very
same for every app, always from the top left to the bottom right (`TileLight`). Only the logo takes it, lighting up and
spilling a little over its edges: `LogoLight` works out the tile's background from its edges, and what differs from it is
the logo. A tile that is a picture, with no logo to tell apart, gets none. It goes out softly as
soon as the focus moves on.

Apps switch parts of themselves on and off, Netflix at each boot, and Android announces that like an update. Home only
rebuilds its tiles when an app really came, went or changed version (`AppAdapter.installed`), and then in place.

**The focused tile** rises: it grows and casts a soft shadow of its app's colour, with a fine white edge instead of a
frame, while the other tiles go a little darker (`glass_style` `lift`; `halo`, `rim` and `glass` keep the frame).

Going down, each row takes the dock's place in turn; dots at the right edge say
which row this is, with a chevron where more rows lie.

**The top bar.** Beside Wi-Fi, a round button opens Launcher settings and, last, a gear the TV's own settings.
Only one of the three shows its name: the one with focus, else Wi-Fi; moving along them, the focused one widens
to its name while the others fold to their icon.

**Light and dark.** When Auto turns Home light or dark, or another appearance is picked in Launcher settings,
Home fades into the new background colour and the rebuilt Home fades in from it, instead of a cut. A box without a
clock battery that was unplugged starts at an old date until the network gives the time, a few seconds after Home: in
Auto, Home then stands as it did last time, ready for the remote at once, and changes appearance when the time has come
and no key has been pressed for three seconds. During the TV's first minute the season's scene stands still, and the key
helper (`InputKeyService`) starts filtering after a minute and a half: both leave the start to the remote.

**The greeting.** In French, English and Hebrew each part of the day has several greetings ("Bonjour",
"Belle journée", "Coucou"...; `greetings_morning`, `_afternoon`, `_evening`, `_night`), one drawn on each
return to Home. Christmas Eve and New Year's Eve evenings, Christmas Day and New Year's Day have their own.
With two names joined by " & " ("Ann & Bob"), they come in a random order too; a TV in French shows "et" for the "&".
The date beside the clock shows the year (`date_format_year`).

**The family's names and own days.** The names the greeting is for, birthdays, a wedding anniversary or a day of
every month go in `celebrations.txt` in the theme folder on the TV, never in this repository (they are real people's). One per line, the date, then
`|` or a tab, then the greeting Home shows that day instead of the usual one:

```
14/03 | Happy birthday Ann
07/09 | Happy wedding anniversary, Ann & Bob
12    | Happy monthly anniversary, Ann & Bob
names | Ann & Bob
```

A date without a month is that day of every month. A yearly day wins over Christmas and New Year; a monthly one
gives way to them. The shell may not write into `Android/data` on Android 11 and later, so write the file through
the launcher: `adb push celebrations.txt /data/local/tmp/c.txt`, then
`adb shell "content write --uri content://com.gathin.tvhome.theme/celebrations.txt < /data/local/tmp/c.txt"`.
It is read again on every return to Home.

**The weather line** names the place, then the day's low and high: "5°  Fog · Paris · 2°/9°". From 18:00 it gives
tomorrow's instead: "... · Tomorrow 3°/10°, rain". It is never cut: when all of it does not fit beside the buttons, it
gets a little smaller, then leaves out what matters least. The same Open-Meteo request brings both, at most every
30 minutes while Home is on screen.

**Change the default home:** Launcher settings and the optional Default-home tile
(`show_home_settings_shortcut`) open Android's home picker. Choose the original launcher to stop using
CleanYourTV as Home, or CleanYourTV to return. The original launcher must be enabled; if the install
script disabled it, run the [restore script](../README.md#restoring-your-tv) first. Some TVs provide no
home picker.

## Languages

English, German, Danish, Spanish, Latin American Spanish, Catalan, French, Russian, Serbian (Latin), Slovenian, Polish, Czech, Italian, Portuguese,
Turkish, Arabic, Hebrew, Simplified Chinese, Traditional Chinese (Taiwan), Thai, Finnish, Vietnamese,
Bangla, Indonesian, Norwegian Bokmål, Swedish, Dutch, Uzbek (Latin), Ukrainian, Japanese, Korean, Asturian, Hungarian, Greek and Slovak. The launcher follows the TV's language. Android 13+ can set it for the launcher
alone: `tools/tv.py 'cmd locale set-app-locales com.gathin.tvhome --locales ca'`.

Hebrew mirrors the layout:

- menu buttons on the left, date and clock on the right with the greeting above;
- dock and app rows starting on the right, with matching remote navigation;
- the input selector's icons and labels on the right;
- dates with the month prefix ב (for example, 19 באוקטובר).

| ![Hebrew Home: the buttons on the left, the greeting, clock and date on the right](hebrew-home.png) | ![Dock and grid: both rows start on the right](hebrew-apps.png) |
|---|---|
| ![The Inputs menu: source names and icons on the right, what is not connected on the left](hebrew-inputs.png) | ![The Clock screensaver, the date under the time, right of centre](hebrew-screensaver.png) |

The Clock screensaver right-aligns its date and time. Russian covers every screen, including race
weekends, festival greetings and the Shamsi date. Other languages keep their original layouts.

## Module cards

Any TV app can declare its own tile (label, caption, glow). The launcher asks you once per app, keeps it
hidden by default, and remembers the answer for that app's signing key and card name. Hold OK on Settings
and choose Module cards to change your mind. How to make one: [`docs/modules.md`](modules.md); the
contract: [`docs/specs/card.md`](specs/card.md). Ready-made ones are in [`addons/`](../addons/), and
[cleanyour.tv/addons](https://cleanyour.tv/addons) shows the themes, switches and add-ons together.

## Clock screensaver

Pick "Clock" in the TV's screensaver settings, or over ADB:

```bash
tools/tv.py 'settings put secure screensaver_components com.gathin.tvhome/.ClockDream; settings put secure screensaver_enabled 1'
```

## Remote keys

- An optional accessibility service keeps the remote's **Input** button working on Google TV
  (`INPUT_KEY_SERVICE=1` at install).
- It can bring back other buttons only the stock launcher answered, such as the **YouTube** button
  (`app_keys` and `input_key_keycodes`, in config.xml or a theme; `HOME_KEY_SERVICE=1` reads `app_keys` too).
- A `hold:` prefix on an `app_keys` entry gives that button a second app: a normal press opens the
  unprefixed app, holding for half a second opens the hold one (by keycode or `hold:scan:...`). An entry can
  name an activity (`package/.Activity`), such as an add-on's quick bar, instead of the app's launcher entry.
  A `front:` prefix sets what a tap opens while that button's own app is already in front. It needs
  `HomeKeyService` bound (`HOME_KEY_SERVICE=1`); `InputKeyService` follows it then.
- In place of an app, an `app_keys` entry can name an action: `back`, `home`, `recents`, `mute`, `sleep`
  (standby, Android 9 and later), `screensaver`, `settings`, `wifi`, `library` (Home with the App library
  open, for a remote's Apps button; needs `app_library`), `ignore` (the button does nothing) or `notifications`
  (the system's notification panel: the Google TV dashboard with its audio output and Wi-Fi tiles), so a spare
  colour button can mute the TV or, held, put it in standby. `action:<intent action>` starts that intent
  action, for a vendor screen that closes itself unless opened by it, such as TCL's picture panel
  (`action:android.settings.DISPLAY_SETTINGS`).
- `HOME_KEY_SERVICE=1` also fixes sticks whose Home key sends ALL_APPS, and opens Settings from the remote's
  **gear** button, even one Android does not map (scancodes or keycodes in config.xml).
- With `settings_key_panel` the gear opens a [small quick settings panel](quick-settings-panel.jpg)
  over Home or any app: TV settings, Display, Network, Apps and Launcher settings.

The full `app_keys` format is in the [`themes/README.md` keys table](../themes/README.md#keys).

## Navigation and artwork

Up and Down move one row. The top buttons never fall through to tiles, and Down from them returns to the
dock tile you came from. The last focused app is remembered, and installing or removing an app refreshes
the tiles while Home is open. App banners load at xhdpi or better, so low-density TV UIs do not downsample
them before the focus zoom.
