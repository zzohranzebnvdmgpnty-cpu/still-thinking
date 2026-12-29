# ZOS phone

A phone that runs in the browser. Open `index.html`; there is nothing to build.

- Home screen laid out on a Z-shaped ribbon, with four wallpapers, dark mode and four case colours
- 13 built-in apps and 12 free apps in the Z Store
- The Z Store's Microsoft and Linux tabs link to the Microsoft Store and Flathub websites
- Notes, photos, tasks and settings are kept in the browser's local storage

To add an app, call `add(id, name, colour, icon, description, builtIn, run)` in `index.html`. `run` gets the element to draw in and may return a cleanup function.
