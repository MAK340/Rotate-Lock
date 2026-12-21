# Rotate Lock

A lock screen for the **Anbernic RG Rotate** (Android 12) that shows what the stock one can't:

- Big clock, date and battery
- Notification cards (tap one, or select it and press **A**, to unlock and open it)
- Music card with album art and previous / play-pause / next (works with Mochy Music and any app with a media session)
- An on/off switch: turn it off and you're back to Anbernic's clock lock screen

Built for the 720×720 screen and the Rotate's buttons.

<p align="center"><img src="docs/demo.gif" width="400" alt="Rotate Lock: browsing console-inspired presets with the controller, the settings tabs, then the full-screen player and lock screen"></p>

| Lock screen | Full-screen player |
|---|---|
| ![Lock screen with the cover-left music card](docs/screenshots/01-lock-screen.png) | ![Full-screen music player with the Minimize button](docs/screenshots/02-music-player.png) |

| Themes (hover to preview) | Music card options | Look (blur) |
|---|---|---|
| ![Themes tab previewing the PSP preset](docs/screenshots/03-themes.png) | ![Music tab with card style, song title and cover size](docs/screenshots/04-music-card.png) | ![Look tab with background blur settings](docs/screenshots/05-look.png) |

## Install

1. Download **RotateLock.apk** from [Releases](../../releases/tag/latest) and install it.
2. Open **Rotate Lock** and grant:
   - **Notification access**, for notifications and music
   - **Display over other apps**, so it can appear when the screen turns off
   - **Keep running**, so the Rotate's app cleaner doesn't switch it off (see below)
3. Turn on **Lock screen** on the Home tab.

Leave Android's own *Settings → Security → Screen lock* on **Swipe** (the default). Rotate Lock sits on top of it and removes it when you unlock. If you set a PIN, unlocking asks for it.

**Stock clock stays until you open the app?** The Rotate force-stops apps a while after locking. Allow **Keep running** on the Home tab. If anything else goes wrong, **Share a problem report** there copies a short log you can send (no notifications, music or app names).

Older versions stay available under [Releases](../../releases).

## The app

Opening **Rotate Lock** gives you one screen built like a handheld frontend: an animated backdrop in your theme's colors, tabs along the top, a live preview of your lock screen on the left, and big rounded tiles on the right. Navigation makes little blip sounds (turn them off on the Home tab).

| Input | In the app |
|---|---|
| **L1** / **R1** | Switch tabs (Home, Themes, Look, Clock, Layout, Music, Extras) |
| D-pad up/down | Move between tiles |
| D-pad left/right | Change the selected setting |
| **A** | Select / open a picker |
| **B** | Back to Home, or exit |
| **X** | Show the music player in the preview |
| **Y** | Full-screen preview |

- **Home:** lock screen on/off, skip-on-lid, sounds, permission status
- **Themes:** 34 presets in a carousel with thumbnails, each with its own animation, layout and clock. Moods: Midnight, Aurora, Ocean, Sunset, Paper, Neon, Sakura, Matcha, Mocha, Candy, Gold, Terminal, Vaporwave, Cocoon. Console-inspired: PSP, PS Vita, PS1, PS2, PS3, Game Boy, GBA, DS, 3DS, Famicom, SNES, N64, GameCube, Wii, Switch, Genesis, Dreamcast, Xbox 360, Virtual Boy, Steam Deck. Hovering a preset previews it; **A** applies it. Save your own looks (long-press or **SELECT** to delete), share/import them as a short `RL1:` code, and pick a night look.
- **Look:** background (gradient, solid or your image, with adjustable blur), 17 animations (flowing colors, particles, stars, waves, scrolling grid, synth grid, code rain, bokeh, snow, petals, scanlines, pixels, aurora, bubbles, spiral, ripples, confetti), colors, card opacity, corner roundness, 9 fonts (including Nunito), text size, your own message line
- **Clock:** digital, stacked, analog, small, or **your own images** (face + hour/minute/second hands, same format as Anbernic's custom clock; set the face to None to show only the hands over your background); font, size, 12/24-hour, seconds
- **Layout:** 8 arrangements (stacked, split, centered, clock at bottom, sidebar, minimal, dashboard, top bar); quick launch and the hint are pinned to the bottom so they never get pushed off screen; notifications as cards, compact list or app icons; what's shown; hide specific apps
- **Music:** card styles (cover left, classic, minimal), centered or left song title, cover size, album-art tint, progress bar with seeking, art background, full-screen player with a **Minimize** button (or Y / B), quick-launch apps
- **Extras:** next calendar event, weather (Open-Meteo, no account needed), battery details, charging info and bedside clock, unlock animation and vibration

## Controls

| Input | Action |
|---|---|
| Swipe up / **A** / **START** | Unlock |
| D-pad | Move between notifications and music buttons |
| **A** on a selected item | Open it / press the button |
| **B** | Deselect |
| **X** or **SELECT** | Play / pause |
| **L1** / **R1** | Previous / next track |
| **L2** / **R2** | Back / forward 10 seconds |
| **Y** | Full-screen music player on/off |

## Opening the Rotate

Closing the Rotate makes its firmware press the power button, so Android's lock screen (and Rotate Lock on top of it) comes up right away. Opening it again makes the firmware dismiss Android's lock screen. With **"Skip it when opening the lid"** on (the default), Rotate Lock follows that and gets out of the way, so opening the Rotate takes you straight back to where you were; the power button still shows Rotate Lock. Turn it off to always see Rotate Lock.

## How it works

A small foreground service watches for the screen turning off and opens a `showWhenLocked` activity on top of Android's lock screen. A `NotificationListenerService` supplies the notifications and the active `MediaSession`. Unlocking calls `requestDismissKeyguard`, so Android's own security stays in charge. Nothing is modified on the system, and no root is needed.

## Credits

The [Nunito](https://github.com/googlefonts/nunito) font is by Vernon Adams, Cyreal and Jacques Le Bailly, licensed under the SIL Open Font License 1.1 (see `OFL.txt`).
