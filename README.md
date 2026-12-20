<p align="center"><img src="screens/qvrlite-icon.svg" width="96" height="96" alt="QVRLite icon"></p>

<h1 align="center">QVRLite</h1>

<p align="center"><b>A lighter QVR that installs alongside it.</b><br>A free Android app, in beta. No adverts, no tracking, no internet access.</p>

<p align="center"><a href="https://torusapps.com/qvrlite/"><b>Download QVRLite APK</b></a> &nbsp;·&nbsp; <a href="https://torusapps.com/apps/">All Torus apps</a> &nbsp;·&nbsp; <a href="https://torusapps.com/qvrlite/privacy/">Privacy policy</a></p>

<p align="center"><img src="screens/qvrlite-1.webp" width="220" alt="QVRLite screen 1"> <img src="screens/qvrlite-2.webp" width="220" alt="QVRLite screen 2"> <img src="screens/qvrlite-3.webp" width="220" alt="QVRLite screen 3"></p>

## Open source

QVRLite is free and open source under the [GNU GPL version 3](LICENSE), with the additional terms in [NOTICE](NOTICE). Anyone can read the code, check what it does and build it themselves.

- **Source code:** the [`QVRLite/`](QVRLite/) folder.
- **How it is secured:** [SECURITY.md](SECURITY.md) explains what it protects against and how.
- **Every release is checked:** the [Verify release](../../actions/workflows/verify.yml) workflow builds QVRLite from this code and confirms the published APK matches it file for file (apart from its signature).
- **Forks are welcome,** but they must keep the credit "Based on QVRLite by Jonathan Jackson – torusapps.com" in their About screen, use their own name and icon, and stay under GPL-3.0.
- **Questions and ideas:** [Torus Apps community](https://github.com/CustomGPTer/torus-community/discussions).

### Build it yourself

Linux or WSL, Python 3, JDK 21, Android SDK Platform 37.2 and Build Tools 37.0.0:

```
cd QVRLite
export ANDROID_HOME=/path/to/android-sdk
python3 scripts/build_sdk.py
python3 ../.github/verify_apk.py QVRLite.apk build-sdk/aligned.apk
```

The last line compares your build with an APK downloaded from torusapps.com or the Releases page.

## About QVRLite

QVRLite is a smaller, simpler version of QVR. It installs as a separate app, with its own settings and recordings.

### Recording

- **One-tap icons and widgets:** Start and stop from the home screen.
- **Camera and lens:** Back, front or a chosen lens.
- **Pause and resume:** From the main screen or the notification.
- **Quality and sound:** Resolution, frame rate and audio settings.

### Long recordings

- **Limits and repeat:** A 300 MB file limit and repeat recording are on from the start.
- **Dashcam mode:** Keeps the newest clips and removes the oldest.

### Your recordings

- **Private by default:** New recordings stay inside QVRLite, out of the gallery.
- **Recordings list:** Previews and lengths, with export and bulk delete.
- **PIN lock:** Protects settings and recordings.

## A simple Kimcy929 Quick Video Recorder alternative

Looking for **Quick Video Recorder by Kimcy929**? QVRLite is a free, simple **quick video recorder** and **background video recorder** for Android in the same spirit: one-tap recording icons, recording with the screen off (a screen-off, hidden video recorder that starts without opening the app) and dashcam mode. Kimcy929's app was last updated in 2021 and its Exodus Privacy report lists an advert kit and two trackers. QVRLite has none, has no internet access, and keeps recordings private by default. For more settings, see [QVR](https://torusapps.com/qvr/).

QVRLite is an independent app. It is not made by, or connected with, Kimcy929.

> **Please read before you download:** Some uses of QVRLite can break the law. [What the law says](https://torusapps.com/law/#qvrlite).

## Download the QVRLite APK

- **Official download:** [torusapps.com/qvrlite](https://torusapps.com/qvrlite/), where you confirm you have read the note above before the APK downloads.
- **Needs:** Android 10 or later. **Works on:** phones, tablets, foldables.
- **Updates:** the free [Torus Apps](https://torusapps.com/torusapps/) app installs every Torus app and keeps them up to date.

## Privacy

| Adverts | Trackers | Internet access |
| :---: | :---: | :---: |
| None | None | No |

Full details: [privacy policy](https://torusapps.com/qvrlite/privacy/) and [terms of use](https://torusapps.com/qvrlite/terms/).

---

QVRLite is developed by Jonathan Jackson, is open source under GPL-3.0, and is one of the free Android apps at [Torus Apps](https://torusapps.com/), all with no adverts and no tracking. Questions: [hello@torusapps.com](mailto:hello@torusapps.com).

If it's useful to you, you can [buy me a coffee](https://torusapps.com/coffee?from=github). Even one helps, and nothing is ever locked.
