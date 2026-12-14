# Rotate Lock

A lock screen for the **Anbernic RG Rotate** (Android 12) that shows what the stock one can't:

- Big clock, date and battery
- Notification cards (tap one, or select it and press **A**, to unlock and open it)
- Music card with album art and previous / play-pause / next (works with Mochy Music and any app with a media session)
- An on/off switch: turn it off and you're back to Anbernic's clock lock screen

Built for the 720×720 screen and the Rotate's buttons.

## Install

1. Download **RotateLock.apk** from [Releases](../../releases/tag/latest) and install it.
2. Open **Rotate Lock** and grant:
   - **Notification access**, for notifications and music
   - **Display over other apps**, so it can appear when the screen turns off
3. Turn on **Lock screen on**.

Leave Android's own *Settings → Security → Screen lock* on **Swipe** (the default). Rotate Lock sits on top of it and removes it when you unlock. If you set a PIN, unlocking asks for it.

## Customize

Open **Rotate Lock → Customize look…**. It's built for the D-pad, with a live preview on the left (and a button to preview the music screen):

- **D-pad up/down** moves between settings, **left/right** changes the value, **A** opens pickers
- **Themes:** 8 presets (Midnight, Aurora, Ember, Ocean, Paper, Silver, Mono, Neon), save your own looks, and share/import them as a short `RL1:` code
- **Background:** gradient (4 directions), solid color or your own image; animations (flowing colors, floating particles, twinkling stars)
- **Colors:** text, accent, cards, card opacity, corner roundness
- **Text:** 8 fonts, text size, and your own message line ("If found, call…")
- **Clock:** digital, stacked, analog, small, or **your own images** (face + hour/minute/second hands, same format as Anbernic's custom clock); fonts, size, 12/24-hour, seconds
- **Layout:** stacked, split or centered; notifications as cards, compact list or app icons with counts
- **Music:** card tinted from the album art, progress bar with seeking, tap to open the music app, album art background, and a **full-screen player** (Y, the expand button, or automatically whenever music plays)
- **Quick launch:** up to 4 apps that unlock and open in one press
- **Widgets:** next calendar event, weather (Open-Meteo, no account needed), battery temperature/health
- **Charging:** charging line with time-to-full; optional bedside-clock mode (stays on, dimmed, while plugged in)
- **Unlock:** fade, slide, zoom or none, with a light vibration
- **Night look:** switch to another preset during the hours you pick
- **Show/hide:** date, battery, notifications, notification text, hint; hide specific apps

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

Closing the Rotate puts it to sleep *without* Android's lock screen, and opening it goes straight back to where you were. With **"Skip it when opening the Rotate"** on (the default), Rotate Lock only appears once Android's own lock screen has engaged, which happens with the power button or a screen timeout, never with the lid. Turn it off to see Rotate Lock every time the screen turns off.

## How it works

A small foreground service watches for the screen turning off and opens a `showWhenLocked` activity on top of Android's lock screen. A `NotificationListenerService` supplies the notifications and the active `MediaSession`. Unlocking calls `requestDismissKeyguard`, so Android's own security stays in charge. Nothing is modified on the system, and no root is needed.
