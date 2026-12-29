# ZOS phone

A phone that runs in the browser. Open `index.html`; there is nothing to build.

- A 3D phone body you can turn over, with working power, volume and torch, in four metal colours
- Home screen laid out on a Z-shaped ribbon, with four wallpapers and dark mode
- Home screens that slide, 14 built-in apps, and a Z Store with 18 free ZOS apps plus about 80 website apps
- A live camera, where the page is allowed to use one
- Notes, photos, tasks and settings are kept in the browser's local storage

To add an app, call `add(id, name, colour, icon, description, builtIn, run)` in `index.html`. `run` gets the element to draw in and may return a cleanup function.

## ZOS Home for Android

`android/ZOS-Home.apk` is an Android home screen (Android 7 and up) built around the same `index.html`. It lists the Android apps on the phone, opens them, and shows websites inside ZOS. Hold an app's icon for its Android settings page.

Run `android/build.sh` to rebuild it. The signing key is created on the first build and is not in git; keep it, because Android only accepts updates signed with the same key.
