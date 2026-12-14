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

The Rotate's firmware unlocks the device by itself when you open it. With **"Skip it when the system unlocks by itself"** on (the default), Rotate Lock follows that and gets out of the way, so you only see it when you wake the device with the power button. Turn that option off to see it every time.

## How it works

A small foreground service watches for the screen turning off and opens a `showWhenLocked` activity on top of Android's lock screen. A `NotificationListenerService` supplies the notifications and the active `MediaSession`. Unlocking calls `requestDismissKeyguard`, so Android's own security stays in charge. Nothing is modified on the system, and no root is needed.
