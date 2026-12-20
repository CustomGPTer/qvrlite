# QVRLite 1.0.1-beta1 (versionCode 2)

Fixes
- Widget and icon starts that cannot record (camera/microphone permission missing, recovery running, no camera) now show "QVRLite could not start" and close cleanly instead of ending the app. The service enters the foreground briefly as a permission-free short service before stopping.
- Recordings deleted outside QVRLite (for example in Gallery) are dropped from the Recordings list automatically. Dashcam retention no longer stops when an old clip is already gone.
- Home-screen icons now carry a private per-install launch key. QuickStartActivity ignores launches without it, so other apps cannot start or stop recordings. Icons pinned by 1.0.0 are updated with the key automatically.
- Photo mode lets focus and exposure settle for about one second before taking the photo.
- The main screen reads the version from the installed app.
- scripts/test_lite_product.py falls back to the system javap, so it runs from the source zip alone. The APK is now build-sdk/QVRLite.apk (no version in the file name).

Removed
- Recording reminders. Any reminder alarm left by 1.0.0 is cancelled on first start and its notification channel removed.

TorusApps.com
- 2.5-second animated opening screen on a fresh open (skipped while a recording is running or on rotation). Recording icons and widgets start recording without it.
- Android 12+ start-up screen shows the icon on the app's own light or dark background.
- Settings > About QVRLite: Website and Check for updates (torusapps.com/qvrlite/), More apps (torusapps.com), Privacy policy (torusapps.com/privacy/), Email (hello@torusapps.com), version and © 2026 Jonathan Jackson. The main screen's More list has More apps. QVRLite still has no internet permission; links open in the browser.
