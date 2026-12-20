# QVRLite security

This page explains how QVRLite keeps recording private, in plain terms.

## What QVRLite protects against

- **Anything leaving the phone.** QVRLite has no internet permission. It cannot send anything anywhere.
- **Other apps starting a recording.** Home-screen icons and widgets carry a secret key, so other apps cannot trigger QVRLite to record.
- **Someone opening the app.** An optional PIN lock protects the app. The PIN is stored only as a PBKDF2-HMAC-SHA256 hash (120,000 rounds, random salt).
- **Leaks through the system.** Screens that show recordings are hidden from screenshots and the recent-apps preview.

Recordings are saved as ordinary video files in the folder you choose. For encrypted recordings, use QVR Pro.

## Permissions

Camera, microphone, notifications, recording while the screen is off, quick settings tile and Do Not Disturb (optional). No internet, no location, no adverts and no tracking.

## Check the APK matches this code

Every release is checked automatically: the **Verify release** workflow builds QVRLite from this source and compares every file inside the published APK with its own build. The only files allowed to differ are the signature files, which only the original signing key can make. You can run the same check yourself with `.github/verify_apk.py`.

## Reporting a problem

If you find a security problem, please email **hello@torusapps.com** with "QVRLite security" in the subject, rather than opening a public issue. Reports are read by the developer, and confirmed issues are fixed and credited (with your permission) on torusapps.com.
