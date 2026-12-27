# Apple TV Lite

Lightweight Android TV launcher (`id.b860h.launcher`) built without Gradle (javac + d8 + aapt2 + apksigner), targeting Android 6.0+ (API 23).

## Screenshots

### Home

![Home](screenshots/home.png)

### Semua Aplikasi

![Semua Aplikasi](screenshots/all-apps.png)

## Features

- Custom Home launcher with glass (blurred wallpaper) UI for the dock, grid panel, and header buttons
- Home dock with up to 6 selected streaming apps, official TV banners, and D-pad/mouse wheel navigation
- All Apps grid with larger icons, mouse-wheel scrolling, and edit mode (pencil icon) to choose Home apps
- Dark glass dock bar, power/shutdown dialog, RAM donut chart (`sisa/total GB`), Wi-Fi status, clear-RAM button
- HD wallpaper slideshow with crossfade (10 built-in 1920x1080 wallpapers)
- App context menu (long-press OK / right-click / touch hold): Open, App info, Force stop, Clear cache, Uninstall
- Trash button clears background apps and app caches (`am kill-all` + `pm trim-caches`)
- Optional root features via SuperSU: Shutdown (`reboot -p`), Reboot (`reboot`), and boot receiver that keeps ADB TCP port 5555 open

## Install

```
adb install -r apple-tv-lite.apk
```

Then press Home and choose **Apple TV Lite** as default Home.

- Prebuilt APK: [apple-tv-lite.apk](apple-tv-lite.apk)
- Tested on B860H V2.1 and HG680-P (Android 6.0.1, armeabi-v7a)

## Build

Requires JDK 17, Android SDK platform android-23, and build-tools 34.0.0. Adjust paths in `build.sh` or set `WORK`/`SDK`/`JDK` environment accordingly.

```
bash build.sh
```

Output: `apple-tv-lite.apk`.
