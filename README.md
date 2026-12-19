# Handy Screenshot

A minimal screenshot editor for the Galaxy Z Fold8. Open the app (for example from a
One Hand Operation+ gesture) and it captures the screen straight away, then opens the editor:

- Crop handles are always on, so you can crop right away.
- **Draw** opens pen, straight line, arrow and text, with 8 base colours and undo.
- **Save** writes to `Pictures/Screenshots` (PNG or JPG) and closes.
- **Share** opens the Android share sheet and closes the editor.
- **✕** or back copies the result to the clipboard, or deletes it (you pick which in Settings).

The layout adapts: the cover screen and inner portrait use a bottom bar, and inner landscape
moves the buttons to a rail on the right.

## Requirements

Android 11 or later. Built for the Galaxy Z Fold8.

## How capture works

`CaptureActivity` is the launcher activity. It uses `Theme.NoDisplay`, so it never draws, and
asks `ShotService` (an accessibility service) to call `AccessibilityService.takeScreenshot`
(Android 11+). Unlike screen recording (MediaProjection), this doesn't ask "Start recording?"
on every capture. The bitmap is handed to `EditorActivity` in memory.

## Build and install

Open the folder in Android Studio and run the `app` configuration, or:

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Releases and updates

Every push to `main` builds a signed APK and publishes it as a
[GitHub release](https://github.com/gi4c0/handy-screenshot/releases). The app looks for a newer
release when the editor opens (at most once an hour until it finds one). If there is one, **Update** appears in the
top corner. It asks first, then downloads the APK and opens Android's installer.

An update only installs over a build signed with the same key, so builds made on your own
computer can't be updated from a release, or the other way round.

The workflow needs two repository secrets: `KEYSTORE_BASE64` (a PKCS12 keystore with the key
alias `handy-screenshot`) and `KEYSTORE_PASSWORD`.

## One-time setup on the phone

1. **App info › ⋮ › Allow restricted settings.** Android blocks accessibility for apps
   installed outside the Play Store until you allow this.
2. **Settings › Accessibility › Installed apps › Handy Screenshot capture:** turn it on.
3. **One Hand Operation+:** set a gesture to *Open app › Handy Screenshot*.

If the service is off, opening the app shows these steps instead of capturing.

## Tuning

- `ShotService.CAPTURE_DELAY_MS` (250 ms) is how long the app waits for the gesture animation
  to clear before capturing. Raise it if the gesture trail shows up in screenshots.
- Android allows one accessibility screenshot per second.

## License

[PolyForm Noncommercial 1.0.0](LICENSE): free for personal and other noncommercial use. Commercial use needs my permission; ask via [GitHub](https://github.com/gi4c0).

## Credits

The settings gear icon is from [Lucide](https://lucide.dev) ([ISC licence](https://lucide.dev/license)).
