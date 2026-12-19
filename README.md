# Pokémon FireRed × DEX-OS v5.2 — Samsung Galaxy S24 Ultra Theme Pack

All-in-one Pokémon FireRed & Gen 1 Kanto customization suite built specifically for the **Samsung Galaxy S24 Ultra** (QHD+ `1440 × 3120`, One UI 6.1 / One UI 7, Android 15).

## Download Latest All-in-One APK

- **Latest Release APK:** [Download `Pokemon_FireRed_S24Ultra_AllInOne.apk`](https://github.com/Light742/pokemon-firered-s24u-theme/releases/latest/download/Pokemon_FireRed_S24Ultra_AllInOne.apk)
- **Live OTA Update Feed:** [`update.json`](https://raw.githubusercontent.com/Light742/pokemon-firered-s24u-theme/main/update.json)

> Once installed, the app automatically checks this repository's `update.json` for newer releases, verifies the APK's SHA-256 checksum, and prompts users to download & install updates seamlessly in place!

---

## What's Inside the Single APK

1. **1-Tap QHD+ AMOLED Wallpapers:** Charizard Volcanic Sky Lock Screen + Obsidian Embossed Poké Ball Home Screen (`1440 × 3120`).
2. **23+ Frameless Transparent HD Gen 1 App Icons** *(auto-registered Android Icon Pack for Samsung Good Lock → Theme Park)*:
   - Core Samsung/Android apps + custom Gen 1 logos for **Facebook (Squirtle)**, **YouTube (Charizard)**, **Messenger (Pikachu)**, **ChatGPT (Alakazam)**, **Gemini (Mew)**, and **GCash (Meowth)**.
3. **Cute Peeking Charmander Status Bar Battery Replacement:** Live horizontal battery overlay replacing Samsung's top-right status bar battery pill with real-time `X / Y / Size / Cover Mask / Bar Color` calibration controls.
4. **8 Modern HD Gen 1 Pokémon Quick Panel Tiles:** Charmander (Flashlight), Magnemite (Wi-Fi), Pikachu (Bluetooth), Pidgeot (Flight Mode), Snorlax (Power Save), Abra (Location), Jigglypuff (Sound/Vibrate), and Poliwhirl (Auto-Rotate).
5. **Modern `DEX-OS v5.2` Pokédex Messenger & Pokédex Contacts:** Real S24 Ultra SMS + Kanto Demo mode across all 6 screens (`01 DEX Inbox`, `02 DEX Chat` w/ Holographic Stat Cards, `03 Live AR DEX Scanner`, `04 6-Mon Party Roster`, `05 Kanto Field Radar Map`, `06 Trainer ID Card` + `Pokédex Contacts`).
6. **Built-In Over-The-Air Auto-Updater:** Checks `update.json` automatically, verifies SHA-256 integrity, and updates seamlessly in place.

---

## Visual Previews

### Core Icons & Wallpapers
![Theme Preview](Theme_Preview.png)

### Gen 1 Social, AI & Wallet Icons
![Custom Gen 1 Icons](Gen1_Custom_Apps_Preview.png)

### Cute Peeking Charmander Top-Right Status Bar Battery
![Charmander Status Bar Battery](StatusBar_Charmander_Preview.png)

### Modern HD Gen 1 Quick Panel Tiles
![Quick Panel Tiles](QuickPanel_Gen1_Preview.png)

---

## Publishing Future Over-The-Air Updates to Users

1. Bump `android:versionCode` (e.g. `9` → `10`) and `android:versionName` in `pokecomm-app/AndroidManifest.xml`.
2. Run `.\scripts\publish_release.ps1 -ReleaseNotes "• Added new icons!"` — it compiles & signs the APK with your local keystore, updates `update.json` with the new `versionCode` and exact `sha256`, pushes `main`, and publishes a new GitHub Release automatically!
3. Everyone running the app will automatically receive the update prompt on launch (or via **Check Now**)!

See [`S24_Ultra_Install_Guide.md`](S24_Ultra_Install_Guide.md) for full S24 Ultra installation & Good Lock Theme Park instructions.
