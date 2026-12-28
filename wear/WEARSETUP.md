# Wear OS Companion App Setup

## Prerequisites

- Wear OS 3.0+ watch (API 30+)
- Phone and watch paired via the Wear OS app
- ADB debugging enabled on the watch

## Enabling ADB on Your Watch

1. Open **Settings > System > About** on your watch
2. Tap **Build number** 7 times to enable Developer Options
3. Go back to **Settings > Developer options**
4. Enable **ADB debugging**
5. Enable **Debug over Wi-Fi** (note the IP address shown)

## Installing the Watch App

Build the APK:
```bash
./gradlew :wear:assembleDebug
```

Connect to the watch via ADB:
```bash
adb connect <watch-ip>:5555
```

Accept the pairing prompt on the watch, then install:
```bash
adb -s <watch-ip>:5555 install wear/build/outputs/apk/debug/wear-debug.apk
```

## Settings Sync

The watch app receives its Radarr, Sonarr, and Bazarr server settings automatically from the phone app via the Wearable Data Layer API. No manual configuration is needed on the watch.

1. Install the phone app with `./gradlew :app:installDebug`
2. Open the phone app and configure your Radarr, Sonarr, and/or Bazarr server URL and API key
3. Settings sync to the watch automatically

If the watch shows "Waiting for phone", re-save your settings on the phone to trigger a sync.

## Usage

1. Open **Media Manager** on your watch
2. Select **Movie** or **TV Show**
3. Speak your search query via voice input
4. Pick from the top 3 results
5. Select a quality profile and root folder
6. Tap **Add** to send it to Radarr/Sonarr

The watch remembers the last successful quality profile and root folder for each media type. Later searches can add with those saved defaults in one tap, or use **Customize** to change them. If Bazarr is configured, the home screen also shows the current missing-subtitle count.
