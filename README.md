# Pokémon FireRed × DEX-OS v5.2 — Samsung Galaxy S24 Ultra Theme Pack

All-in-one Pokémon FireRed & Gen 1 Kanto customization suite built specifically for the **Samsung Galaxy S24 Ultra** (QHD+ `1440 × 3120`, One UI 6.1 / One UI 7, Android 15).

## Download Latest All-in-One APK (`v5.2-DexOS-MegaX` • Build #20)

- **Latest Release Page:** [v5.2-DexOS-MegaX (Build #20)](https://github.com/Light742/pokemon-firered-s24u-theme/releases/latest)
- **Direct Latest APK:** [Download `Pokemon_FireRed_S24Ultra_AllInOne.apk`](https://github.com/Light742/pokemon-firered-s24u-theme/releases/latest/download/Pokemon_FireRed_S24Ultra_AllInOne.apk)
- **Live OTA Update Feed:** [`update.json`](https://raw.githubusercontent.com/Light742/pokemon-firered-s24u-theme/main/update.json)

> Once installed, the app automatically checks this repository's `update.json` for newer releases, verifies the APK's SHA-256 checksum, and prompts users to download & install updates seamlessly in place!

---

## What's Inside the Single APK

1. **1-Tap QHD+ AMOLED Wallpapers:** Charizard Volcanic Sky Lock Screen + Obsidian Embossed Poké Ball Home Screen (`1440 × 3120`).
2. **23+ Frameless Transparent HD Gen 1 App Icons** *(auto-registered Android Icon Pack for Samsung Good Lock → Theme Park)*:
   - Core Samsung/Android apps + custom Gen 1 logos for **Facebook (Squirtle)**, **YouTube (Charizard)**, **Messenger (Pikachu)**, **ChatGPT (Alakazam)**, **Gemini (Mew)**, and **GCash (Meowth)**.
3. **Cute Peeking Charmander Status Bar Battery Replacement:** Live horizontal battery overlay replacing Samsung's top-right status bar battery pill with real-time `X / Y / Size / Cover Mask / Bar Color` calibration controls.
4. **8 Modern HD Gen 1 Pokémon Quick Panel Tiles:** Charmander (Flashlight), Magnemite (Wi-Fi), Pikachu (Bluetooth), Pidgeot (Flight Mode), Snorlax (Power Save), Abra (Location), Jigglypuff (Sound/Vibrate), and Poliwhirl (Auto-Rotate).
5. **Modern `DEX-OS v5.2 Pro` Pokédex Messenger & Pokédex Contacts (`v4.4`):**
   - **Real S24 Ultra Conversation Sync & Live Delivery Statuses:** Manifest-registered `SmsStatusReceiver` + durable sent-SMS store + `Telephony.Sms` `THREAD_ID` sync + live `ContentObserver` updates + automatic mark-as-read on open, with live bubble statuses (`⏳ SENDING...` → `✓ SENT` → `✓✓ DELIVERED` / `✕ FAILED • TAP TO RETRY`).
   - **Real Contact Photos First + Editable Real-Person Quick Contacts:** Displays each contact's real default phone photo (falling back to Pokémon Trainer portraits only when no photo exists), and auto-populates the top Quick Contacts bar strictly with real saved people (filtering out banks, digital banks, e-wallets, telecoms & shortcodes) with in-app **`✎ EDIT`** customization!
   - **01 `DEX INBOX` & 02 `DEX CHAT`:** Real contact avatars, live search, Holo-Cyan bubbles, and interactive `⚡ DEX` Holographic Stat Cards.
   - **03 `🔥 CHARIZARD` (Charizard Archive):** All 8 evolution & ultimate forms (`Charmander` → `Charmeleon` → `Charizard` → `Shiny` → `Mega X` → `Mega Y` → `Gigantamax` → `Terastallized`), **20 real uncropped Pokémon TCG card scans (1996–2024)** with exact years & collector descriptions, and **real authentic Gen I–IX game sprites**!
   - **04 `⚡ PARTY` (6-Slot VIP Speed-Dial):** Pin 6 real S24 favorite contacts paired with Gen 1 partner icons for instant 1-tap Call, Chat, or Edit.
   - **05 `📕 POKÉDEX` (Exclusive Pokémon FireRed Pokédex):** Complete Kanto `#001–#151` Pokémon FireRed database with **real official HD artwork for every single Pokémon**, **authentic GBA FireRed/LeafGreen pixel sprites**, FireRed descriptions, **`🔥 FR EXCLUSIVE`** filter, habitats, live 6-stat bars, catch locations, and 1-tap **Share to DEX Chat**!
   - **06 `TRAINER ID` & `DEX CONTACTS`:** Editable Trainer Name, real SMS stats (Received / Sent / Chats / Carrier), **Dual-SIM Outgoing SIM Picker**, **Auto SMS Signature**, Default SMS App, and OTA Update checker.
6. **Built-In `FireRed Home` Launcher (`v5.0-DexOS-Neon` — Optional & Reversible!):**
   - **Cinematic Neon-Cyan Poké Ball Video Swipe Transition:** Custom 48-frame reference-video scrubber (`pba_00..47.jpg`, trimmed cleanly with zero baked clock/dock frames, only `+719 KB`) — swipe UP plays forward (silk ribbon sweep → neon rim trace → god-rays → pulsing plasma core!), swipe DOWN/Back plays smoothly **in reverse** back to the crisp FireRed wallpaper!
   - **Vertical App List + Rotating Poké Ball Wheel:** All installed S24 apps (auto-themed with all 24 custom FireRed icons!) paired with a spinning 3D FireRed Poké Ball wheel & A–Z scrubber over a translucent neon scrim.
   - **60-Frame Evolution Runner + Glowing Red Poké Ball Release (`v5.1-DexOS-MegaX`):** Full **15-frame transparent animations** for each stage, evenly split across **25% each of the total app-list scroll length**: `0–25%` **Charmander** → `25–50%` **Charmeleon** → `50–75%` **Charizard** → `75–100%` **Mega Charizard X** (blue flames!), with a 4-segment color-coded arc! Crossing any 25% boundary lights the Pokémon silhouette in glowing Poké Ball red under a light beam + shockwave ring and materializes the next Pokémon from a glowing red silhouette into full HD color!
7. **Built-In Over-The-Air Auto-Updater:** Checks `update.json` automatically, verifies SHA-256 integrity, and updates seamlessly in place.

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
