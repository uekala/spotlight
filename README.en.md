<p align="center">
  <img src="docs/logo/spotlight-logo-512.png" alt="Spotlight logo: a screen with a small window and a colourful glowing edge" width="144">
</p>

<h1 align="center">Spotlight</h1>

<p align="center"><b>Picture in picture for your TV or projector – and the lights in the room join in.</b></p>

<p align="center"><a href="README.md">Deutsch</a> · English</p>

![Projector image with a small window at the top right, the ceiling lamp glows in the colour of the picture, next to it the phone app](docs/bilder/so-sieht-es-aus.png)

Spotlight is an app for Google TV, Android TV and Fire TV. Your TV app keeps running full size, and on top
of it sits a small window with Home Assistant, Jellyfin, YouTube, a camera or any web page. If you like,
Spotlight also colours the lamps in the room to match the picture (Ambilight). You control everything from
your phone: with the companion remote app, in the browser or from Home Assistant.

It was made for projectors with their own system (such as VIDAA, Tizen or webOS): the streaming stick sits
on the HDMI input.

The app follows the system language: German on a German device, English everywhere else. On Android 13 and
newer you can also pick the language per app (Settings → Apps → Spotlight → Language). Commands and values
of the control API stay the same in every language, so automations keep working.

_The package ID `de.uekala.bildfenster` comes from the app's early days and stays so updates work without
reinstalling._

The [German README](README.md) has more detail on every topic below.

## Features

**Window**
- Four modes: **picture in picture** (window in a corner), **subtle** (small, see-through, dimmed – for glancing at during a movie), **full screen** (only the window, e.g. Jellyfin) and **off** (the TV as usual)
- **Subtle by itself** while the Jellyfin app runs; `/peek` shows it normally for a moment
- Four corners, sizes from small (30 %) to extra large (65 %) in 16:9 or free in percent, opacity up to fully opaque
- Several sources to switch between, plus any link on demand: web pages, **YouTube videos and playlists** (next, previous, pause) and **Home Assistant cameras** (`camera.doorbell`)
- **Favorites**: save size, corner, source and mode under a name and bring them back with one tap
- Hides itself after a while if you want (`seconds=30`), e.g. for the doorbell
- In picture in picture the remote keeps controlling the TV app; in full screen it controls the window
- **Notes on screen**: a short text on top of everything, e.g. "Washing machine done" from Home Assistant
- **Sleep timer**: after 30, 60 or 90 minutes Ambilight and window switch off, and Home Assistant can turn off the projector too

**Only what you need**
- Home Assistant, Ambilight, site tweaks (Waipu), Tailscale and updates are **features you switch on** (settings page → "Features", or `/feature?value=ambilight:on`). New installs start with just the window and the update check

**Ambilight**
- Colours Home Assistant lamps to match the picture, optionally **left and right separately**
- Three styles: `ruhig` (calm, movies), `normal`, `dynamisch` (dynamic, music and sports); maximum brightness adjustable
- **Slow lamps**: lamps that flicker on fast changes (such as Zigbee strips) always follow at the calm pace
- Restores the lights to how they were when switched off
- **Window adapts to the movie**: in dark scenes the small window dims by itself so it doesn't dazzle
- **Ambilight preview** in the phone app: see what Ambilight sees and which colour each lamp group gets

**Control**
- **Phone app** as a remote, with **Share → Send to Spotlight** from YouTube and the browser, and a quick settings tile
- **Setup wizard** on first start and a **QR code** on the TV that opens the settings page on your phone
- **Settings page** in the browser on a phone or PC – no typing with the remote
- **Home Assistant**: every command over HTTP, state as a sensor
- On the go and at a friend's place via **Tailscale**

**By itself**
- **Updates without a PC**: Spotlight fetches new versions from the GitHub releases, shows what's new and installs them, automatically if you want
- **Show at power-on**: right after switching on, in full screen, as picture in picture or as last time

## Quick start

1. On the stick, enable developer options and debugging (Settings → About → press "Build" seven times).
2. Download `spotlight-X.Y.Z.apk` from the [latest release](../../releases/latest) and install it with `adb`:
   ```
   adb connect IP-OF-THE-STICK:5555
   adb install -r spotlight-X.Y.Z.apk
   adb shell appops set de.uekala.bildfenster SYSTEM_ALERT_WINDOW allow
   adb shell appops set de.uekala.bildfenster PROJECT_MEDIA allow
   adb shell appops set de.uekala.bildfenster REQUEST_INSTALL_PACKAGES allow
   adb shell appops set de.uekala.bildfenster GET_USAGE_STATS allow
   adb shell settings put secure attentive_timeout -1
   adb shell am start -n de.uekala.bildfenster/de.uekala.spotlight.MainActivity
   ```
   On Android TV 11 and newer with **wireless debugging** the port changes instead of `5555`; then send every
   command with `adb -s IP:PORT …`. The line before the start stops the TV from switching itself off in the
   middle of a movie. `tools/installieren.sh` (or `installieren.ps1` on Windows) does all of this in one go.
3. On first start a **setup wizard** guides you through four short steps with the remote: overlay permission,
   sources (templates for YouTube, Home Assistant, Jellyfin or your own page), which features you want, and a
   token that protects control on your home network. At the end it shows a QR code: scan it with your phone
   and the settings page opens with the token already filled in. There, **Connect the phone app to this TV**
   sets up the phone app with one tap.
4. From then on, new versions need no PC and no `adb` (see [Updates](#updates)).

## Phone app

Next to the app for the stick there is a small **phone app** (Android, folder `handy/`). It controls Spotlight
through the same interface as Home Assistant and the settings page: mode, source, open a link, video
controls, repeat, press a button in the window, show a note, size, corner, Ambilight, favorites and what
appears at power-on.

- **Share**: in YouTube, the browser or another app tap "Share" and choose **Send to Spotlight**.
- **At home and on the go**: under "Connection" enter the Wi-Fi address (or tap **Search on Wi-Fi**) and the
  Tailscale address of the stick (`100.…`). The app uses whichever answers.
- **Quick tile**: add the **Picture in picture** tile in the phone's quick settings.
- **Updates**: the stick fetches the new phone app from GitHub, the phone saves it to Downloads; tap it to install.

Install: download `spotlight-handy-X.Y.Z.apk` from the release onto the phone and open it.

## Updates

Spotlight checks the GitHub releases of this repository. Under **Updates** on the settings page (or with
`/update?value=check`) it shows what's new; **Install now** (or `install`) downloads and installs. The TV asks
once on the first update; after that Spotlight installs updates by itself, and fully automatically while the
window is hidden if you tick that box. If installing fails, run
`adb shell appops set de.uekala.bildfenster REQUEST_INSTALL_PACKAGES allow` once.

## Home Assistant

`configuration.yaml`:

```yaml
rest_command:
  spotlight:
    url: "http://192.168.178.50:8765/{{ befehl }}?value={{ wert | default('') | urlencode }}&seconds={{ sekunden | default('') }}"
    headers:
      authorization: "Bearer YOUR_TOKEN"
```

The values stay German in every language (they are part of the API):

| Command | Value | Effect |
|---|---|---|
| `show`, `hide`, `toggle` | – | show or hide the window |
| `mode` | `bild im bild`, `dezent`, `vollbild`, `aus` (also `pip`, `full`, `off`); empty or `toggle` cycles | mode |
| `source` | name or number of the source | switch source and show |
| `next` | – | next source |
| `url` | address with `http://` or `https://`, YouTube link (playlists too) or camera (`camera.doorbell`) | show any page, not saved |
| `corner` | `oben rechts`, `unten rechts`, `unten links`, `oben links` (top right, bottom right, bottom left, top left) | corner |
| `size` | `klein` (30 %), `mittel` (40 %), `groß` (50 %), `sehr groß` (65 %), `größer`, `kleiner` or `40x45` (width x height in %) | size |
| `opacity` | `20` to `100` | opacity in % |
| `reload` | – | reload the page |
| `ambilight` | `on`, `off` or `toggle` | colour the lights to match the picture |
| `ambilight_source` | `auto`, `fenster` (window), `hintergrund` (background) | what Ambilight analyses |
| `ambilight_style` | `ruhig`, `normal`, `dynamisch` | how lively the lights follow |
| `ambilight_brightness` | `5` to `100` | maximum brightness in % |
| `ambilight_auto` | `on`, `off`, `toggle` or `neu` | Ambilight turns on by itself while a movie app is in front and off again 20 seconds later. `neu` re-evaluates the app in front without changing the switch (e.g. when the projector turns on) |
| `ambilight_auto_apps` | `film` or `alle` | which apps this applies to: only the movie apps listed under “Subtle” (default) or every app except home screen and settings. If another app's picture stays black for 30 seconds (copy protection), the lights go back to how they were |
| `ambilight_hold` | `on`, `off` or `toggle` | put Ambilight on hold (e.g. while the movie is paused): no colours are sent, the lights are yours or Home Assistant's meanwhile. `off` resumes and sends the movie colour again right away. `/status` reports `ambilight_hold` |
| `window_adapt` | `on`, `off` or `toggle` | window adapts to the movie: darker in dark scenes (default on, works while Ambilight runs, not in full screen) |
| `subtle_bar` | `on`, `off` or `toggle` | subtle with letterboxed movies: the window sits in the bottom black bar instead of on the picture (default on, works while Ambilight runs) |
| `subtle_flat_apps` | package names, separated by commas | next to these apps (e.g. `com.google.android.youtube.tv`) the subtle window is a flat strip at the very bottom; empty = never (default) |
| `ambilight_preview` | – | what Ambilight sees right now, as JSON (small picture, window position, film brightness, last colour per lamp group) |
| `favorite`, `favorite_save`, `favorite_delete` | name | show, save or delete a favorite |
| `source_save` | source name | save the page in the window as this source's address |
| `repeat` | `on`, `off` or `toggle` | loop videos in the window |
| `video` | `next`, `previous`, `pause`, `play`, `forward`, `rewind` | video in the window |
| `zoom` | `kleiner`, `größer`, `normal`, `anpassen` (fit) or `25` to `200` | page size in the window, remembered per host |
| `click` | label of a button | press a button on the page in the window |
| `notify` | text (up to 200 characters) | note at the top of the screen, also with the window off |
| `sleep` | minutes (1 to 600) or `aus` | sleep timer; sends the event `spotlight_sleep` to Home Assistant |
| `start_mode` | `aus`, `bild im bild`, `dezent`, `vollbild`, `zuletzt` | what appears after power-on |
| `feature` | e.g. `ambilight:on`, `updates:off` | switch features |
| `update` | `check` or `install` | look for or install a new version |
| `status`, `diagnose` | – | state and diagnostics as JSON |

`show`, `toggle`, `source`, `next`, `url`, `mode` and `favorite` also take `seconds` (1 to 86400): afterwards
the window hides itself. A successful command returns `{"ok":true}`; otherwise status 400 and the reason,
e.g. `{"ok":false,"fehler":"quelle unbekannt"}` (reasons are in German).

Without a token every device on your home network can control the window. Set one, especially if a signed-in
page such as Home Assistant runs in the window.

## Ambilight

Switch on the **Ambilight** feature, then on the settings page enter the Home Assistant address, a long-lived
access token (Profile → Security) and the light(s). Spotlight analyses the picture (window or background,
whichever is larger) and sends colours to Home Assistant. Copy-protected video (Netflix, Waipu) and the TV's
own YouTube app don't hand out their picture; the lights then stay as they are. If the TV asks about screen
capture every time, run `adb shell appops set de.uekala.bildfenster PROJECT_MEDIA allow` once.

## License

Spotlight is free software under the [GNU General Public License v3.0](LICENSE).
