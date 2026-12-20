# QVRLite 1.0.6-beta1

## Languages (from this version)

All on-screen text is in `app/src/main/res/values/strings.xml` (English), with
translations in `values-zh-rCN` (Simplified Chinese), `values-de` (German),
`values-es` (Spanish), `values-fr` (French), `values-pt` (Portuguese, Brazilian
wording), `values-ru` (Russian) and `values-hi` (Hindi). Code reads it through
`Str.t(R.string.name)` or `Str.f(R.string.name, args)`, never as text in the
code. The app follows the phone's language, or the choice in Settings > Theme
settings > Language (Automatic, then each language in its own name); Android 13
and later also list it under the phone's own per-app language setting
(`res/xml/locales_config.xml`). To add a language, copy `values/strings.xml` to
`values-<language>/strings.xml`, translate the text only, keep every name and
every `%1$s` placeholder, then add the language tag and its own-language name to
`Str.LANGUAGES` / `Str.LANGUAGE_NAMES` and the tag to `locales_config.xml`.


Created for Jon Jackson on 20 November 2026 from the supplied QVR 2.4.0 source.

Package: `uk.co.qvr.lite` · versionCode: `7` · minimum Android: `10` (API 29) · target API: `37`.

QVRLite installs alongside QVR. Its settings, private storage, recording provider and default shared folders are separate. There is no automatic import from QVR. Both apps use the supplied original qvr-modern signing identity; changing the package makes this a separate app.

## Install and first use

1. Install `release/QVRLite.apk`. Keep QVR installed if you wish.
2. Open QVRLite. Start a test recording and allow camera/microphone access when asked. Notification alerts are optional.
3. In Settings, choose a camera and use Make A New Shortcut or the front/rear widget rows to create recording icons.
4. Tap a recording icon to start; tap it again to stop and save. The main screen also provides recording controls and a timer.
5. Open Recordings for thumbnails, duration, playback, selection, bulk export and bulk deletion.

New recordings start in private app storage, matching the screenshot. Export important recordings before uninstalling QVRLite or clearing its data. Shared recordings, if enabled, use DCIM/QVRLite or Music/QVRLite; dashcam uses a separate Dashcam subfolder.

## Confirmed removal choices

All 18 recommended answers were accepted. Flashlight is removed everywhere: main screen, recording engine, notification actions, widgets, shortcuts, startup callbacks and help. No torch-enabling path remains; cameras explicitly keep their flash off where supported.

Removed: start/stop vibration and its permission; app-generated start/stop sounds; live camera preview; editable notification title; geotagging and location permissions; manual video bitrate; manual white balance; manual exposure compensation; the wide-lens workaround switch; the repeat-fix switch; the four preset shortcut rows in Settings; and the flashlight widget row.

Replacements: automatic bitrate; automatic white balance; zero manual exposure compensation; fixed QVRLite recording-status notification; automatic exposed physical-lens handling; and automatic file-size checking when a size limit is enabled. Night vision remains available and can apply its existing low-light compensation when enabled. Camera1 retains its internal camera surface, which it needs to record; no live preview is displayed.

Retained: pause/resume, camera APIs, per-icon camera/lens choices, custom icons and shortcuts, dynamic shortcut management, front/rear widgets, DND, autofocus, noise reduction, stabilisation, timer, file naming, storage choice, orientation, resolution, frame rate, video encoder, audio controls, zoom, colour effects, night vision, recording limits, repeat recording, dashcam retention, PIN, themes, offline help, photo/audio capture, recovery and recordings management.

## Recording shutdown reliability

Camera2 capture requests and the camera device close before the encoder is stopped/reset, preventing camera input from continuing during video finalisation. Legacy Camera1 and audio-only teardown retain their API-specific ordering. This hardening was added after a native Android media-service crash during pause/resume testing; see TEST_REPORT.md and verification/.

## Starting defaults

- 1920 × 1080 requested, 30 fps, H.264, microphone on.
- Automatic video bitrate and white balance; zero manual exposure compensation.
- Timer on; recording-complete alert off.
- Private storage on; in-app recordings list visible; PIN initially off.
- File-size limit on at 300 MB; automatic early check around 95% of that limit.
- Repeat on, no total clip-count limit; time limit off; dashcam off.
- Camera2, automatic default rear camera, 1× zoom, automatic orientation, system theme.
- Other optional switches off, including stabilisation, DND, pause/resume notification buttons and night vision.

The supplied screenshot is only 96 pixels wide. The clearly visible switch states were used; existing source defaults were used where the image was unclear, as authorised in answer 18A. Android controls permission and notification availability.

## Recovery contents

- `project/QVRLite/`: full source, assets, build scripts and tests.
- `signing/`: original PKCS#12, JKS, certificates, alias details and password file. Keep this archive private.
- `toolchain/sdk/build-tools/37.0.0/`: complete supplied build tools.
- `toolchain/sdk/platforms/android-37.2/`: complete supplied platform including android.jar.
- `toolchain/jdk/` and ECJ compiler: bundled Linux x86_64 build runtime.
- `tools/rebuild_offline.py`: one-command offline signed rebuild and host tests.
- `tools/validate_all.py`: offline build, product checks and certificate/alignment verification.
- `verification/`: results from this build. Read TEST_REPORT.md for the exact execution limits.

Python 3 and a compatible Linux/glibc host are required. Android Studio and Gradle downloads are unnecessary for the supported offline build route. The optional icon artwork test uses Pillow. Gradle files are supplied but its distribution/plugin cache is not bundled. Emulator/system images used for validation are not required to rebuild the app and are not included.

## Build

From the extracted recovery folder:

```bash
python3 tools/rebuild_offline.py
python3 tools/validate_all.py
```

The rebuilt APK is `project/QVRLite/build-sdk/QVRLite.apk`. `tools/rebuild_offline.py` restores executable permissions lost by ZIP extractors. Increase both build-script and Gradle versions for future releases, preserve package and signing identity, and update the expected APK filename in scripts when changing the version.

## Testing limits

No finite test suite guarantees zero defects. Camera availability, manufacturer restrictions, background process limits and launcher animations require checks on the target physical phone. Android camera/microphone indicators and foreground-service requirements still apply. A phone can enforce its own camera sound policy. Repeat clips may have short gaps; the existing recorder closes and reopens each file.
