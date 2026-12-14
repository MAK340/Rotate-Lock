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

Open **Rotate Lock → Customize look…**. It's built for the D-pad, with a live preview on the left:

- **D-pad up/down** moves between settings, **left/right** changes the value, **A** opens pickers
- **Presets:** Midnight, Aurora, Ember, Ocean, Paper, Silver, Mono, Neon
- **Background:** gradient (4 directions), solid color, or your own image; album art can fill the background while music plays
- **Colors:** text, accent, cards, card opacity, corner roundness
- **Clock:** digital, stacked, analog or small; 6 fonts, size, 12/24-hour, seconds, accent-colored
- **Layout:** stacked, split (clock left, notifications right) or centered; center/left alignment
- **Notifications:** cards, compact list or app icons with counts; max count; hide text; hide specific apps
- **Show/hide:** date, battery, music card, notifications, unlock hint

## Controls

| Input | Action |
|---|---|
| Swipe up / **A** / **START** | Unlock |
| D-pad | Move between notifications and music buttons |
| **A** on a selected item | Open it / press the button |
| **B** | Deselect |
| **X** or **SELECT** | Play / pause |
| **L1** / **R1** | Previous / next track |

## Opening the Rotate

Closing the Rotate puts it to sleep *without* Android's lock screen, and opening it goes straight back to where you were. With **"Skip it when opening the Rotate"** on (the default), Rotate Lock only appears once Android's own lock screen has engaged, which happens with the power button or a screen timeout, never with the lid. Turn it off to see Rotate Lock every time the screen turns off.

## How it works

A small foreground service watches for the screen turning off and opens a `showWhenLocked` activity on top of Android's lock screen. A `NotificationListenerService` supplies the notifications and the active `MediaSession`. Unlocking calls `requestDismissKeyguard`, so Android's own security stays in charge. Nothing is modified on the system, and no root is needed.
