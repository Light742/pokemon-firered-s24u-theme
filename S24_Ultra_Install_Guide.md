# Pokémon FireRed Theme Pack — Samsung Galaxy S24 Ultra Guide

Welcome to your custom **Pokémon FireRed All-in-One Theme Pack**, crafted specifically for the **Samsung Galaxy S24 Ultra** (QHD+ `1440 × 3120` AMOLED display & One UI).

## Fastest Way: Install the Single All-in-One APK (`Pokemon_FireRed_S24Ultra_AllInOne.apk`)

You only need **ONE file** on your phone: **`Pokemon_FireRed_S24Ultra_AllInOne.apk`** (`v5.8-DexOS-QuickPanel`, Build #26, signed Android 15 APK).

1. Transfer **`Pokemon_FireRed_S24Ultra_AllInOne.apk`** to your Galaxy S24 Ultra (Quick Share, USB-C, or Google Drive) and tap it in **My Files** to install *(enable "Install unknown apps" for My Files if prompted)*.
2. Open **`FireRed Theme Setup`** from your Apps screen and tap **`⚡ APPLY FULL FIRERED THEME NOW`**:
   - **Wallpapers (100% Automatic):** Instantly sets both the **Charizard Volcanic Sky Lock Screen** and **Obsidian Poké Ball Home Screen** (`1440×3120`) in one tap.
   - **Cute Peeking Charmander Status Bar Battery (Replaces Default Top-Right Pill!):** Uses Android's official Status Bar Accessibility Overlay (the exact same system API as Google Play "Emoji Battery" apps, with `canRetrieveWindowContent="false"` so it never reads screen content and lets all swipes pass straight through!):
     1. In `FireRed Theme Setup` → **Step 3**, tap **`1. UNLOCK RESTRICTED`** → tap **⋮ (top-right 3 dots)** in App Info → **Allow restricted settings** *(1-time Android 14/15 requirement for sideloaded APKs)*.
     2. Tap **`2. ENABLE STATUS BAR`** → **Installed apps** → **Charmander Status Bar Battery** → toggle **ON**!
     3. Use the built-in live **`◀ ▶ ▲ ▼ SIZE- SIZE+`** buttons, **`COVER STOCK PILL: ON/OFF`**, and **`BAR: FIRERED GOLD / HP GREEN`** right inside Step 3 to fine-tune Charmander's exact pixel alignment over your top-right battery pill in real time! *(You can also optionally hide Samsung's stock battery icon in Good Lock → QuickStar → Visibility of Indicator Icons → Battery Icon OFF and toggle `COVER STOCK PILL: OFF` for pure floating transparency.)*
   - **All 23+ Gen 1 System & Popular App Icons (Auto-Registered Icon Pack):** Tap **`OPEN SAMSUNG THEME PARK`** → **Icon → Create New → Iconpack → `PokéComm FireRed` → Save → Apply**. Includes full Samsung S24 Ultra core apps **PLUS** custom Gen 1 Pokémon logos for **Facebook (Squirtle)**, **YouTube (Charizard)**, **Messenger (Pikachu)**, **ChatGPT (Alakazam)**, **Gemini (Mew)**, and **GCash (Meowth)**!
   - **8 Modern HD Gen 1 Pokémon Quick Panel Tiles:** Registered natively as Android 15 Quick Settings tiles! Tap any Pokémon inside **Step 4** of `FireRed Theme Setup` (or swipe down Quick Panel → tap **✏️ Edit** → drag all 8 in!):
     - **Charmander** → Flashlight *(direct 1-tap ON/OFF!)*
     - **Magnemite** → Wi-Fi / Internet Panel
     - **Pikachu** → Bluetooth
     - **Pidgeot** → Flight Mode *(HM02 Fly)*
     - **Snorlax** → Power Saving *(Rest)*
     - **Abra** → Location / GPS *(Teleport)*
     - **Jigglypuff** → Sound / Vibrate *(direct 1-tap toggle!)*
     - **Poliwhirl** → Auto-Rotate *(Hypnosis Swirl)*
     - *Quick Panel FireRed Colors (Theme Park → Quick Panel):* Panel BG `#140E14`, Cards `#261820`, Active Tile `#D92B2B`, Sliders `#FFB703`, Glow `#FF6B1A`.
   - **Modern Pokédex Messenger & Contacts (`DEX-OS v5.2 Pro` — Real S24 Dual-SIM SMS + Upgraded Utility Tabs!):**
     - **`01 | DEX INBOX`:** Brushed crimson Pokédex header, live search bar, modern HD circular Kanto Trainer avatars (`Red`, `Prof. Oak`, `Misty`, `Rival Blue`) with glowing online status rings, crimson unread pills, and 1-tap `KANTO` ↔ `S24 SMS` switching.
     - **`02 | DEX CHAT`:** Quick-switch trainer strip at top, inline circular avatars, glowing Holo-Cyan outgoing bubbles with **live S24-style SMS delivery statuses** (`⏳ SENDING...` → `✓ SENT` → `✓✓ DELIVERED`, or `✕ FAILED (carrier reason) • TAP TO RETRY`), Dual-SIM routing, inline `SEND_SMS` permission prompt, interactive **`⚡ DEX`** Holographic Gen 1 Stat Cards, and `"Transmit message..."` composer with Poké Ball send button.
     - **`03 | DEX SCANNER (OTP Vault & Spam Shield)`:** Compact animated cyan reticle HUD + live inbox scanner for **1-tap OTP extraction/copy** (GCash, banks, logins) and **Team Rocket Spam/Phishing Shield** flagging suspicious links & scam messages.
     - **`04 | VIP PARTY (6-Slot Speed Dial)`:** Pin up to **6 real S24 VIP contacts** paired with Gen 1 partner icons (`Charizard`, `Pikachu`, `Squirtle`, `Alakazam`, `Mew`, `Meowth`) for instant 1-tap `📞` Call, `💬` Chat, or `✎` Edit.
     - **`05 | FIELD RADAR (Live GPS Share & Quick Dispatch)`:** Tactical Kanto radar HUD with **`◎ LOCK MY GPS`** (real S24 GPS coordinates), **`📤 SEND LOCATION`** (texts a clickable Google Maps link directly to any contact), and 4 one-tap **Quick Dispatch SMS templates**!
     - **`06 | TRAINER ID (Profile, Real Stats & SIM Controls)`:** Editable Trainer Name, real S24 SMS stats (Received / Sent / Chats / Carrier), **Dual-SIM Outgoing SIM Picker**, **Auto SMS Signature** toggle/editor, Audio/Text Reveal, Default SMS App, Check OTA Updates, & FireRed Theme Setup jump, plus dedicated **`Pokédex Contacts`** launcher!
   - **DEX-OS Over-The-Air Auto-Updater (Built-in!):**
     - Automatically checks your hosted **`update.json`** feed whenever users open `FireRed Theme Setup` or `Pokédex Messenger` (12-hour cooldown + instant manual **`CHECK NOW`** button).
     - When you publish a higher `versionCode`, users receive both an **Android Update Notification** and an **in-app Update Request Dialog** with release notes, live download progress, automatic **SHA-256 checksum verification**, and 1-tap launch into Samsung's native Package Installer (preserving all their data & settings!).
     - **How to Publish Updates to Your Users:**
       1. Host `Pokemon_FireRed_S24Ultra_AllInOne.apk` (e.g., in a **GitHub Release**) and update `"apkUrl"` inside the auto-generated **`update.json`** to point to that direct `.apk` download link.
       2. Host `update.json` on **GitHub Raw**, **GitHub Pages**, or any HTTPS URL.
       3. Either paste that `update.json` URL in **Step 6 → `SET FEED URL`** (or put it into `DexAutoUpdater.DEFAULT_UPDATE_JSON_URL` and rebuild before sharing with friends so it works out of the box!).
   - **Optional Raw Export:** Tap **`EXPORT TO GALLERY`** anytime inside the app to save all 24 raw transparent PNGs + 3 wallpapers directly to `Pictures/PokemonFireRed/`.

> **Note on Samsung One UI Security:** On an unrooted Galaxy S24 Ultra, Android/One UI does not allow any third-party APK to silently modify stock launcher icons or switch the Default SMS app without your confirmation. The All-in-One APK automates everything Android permits (wallpapers + native live battery widget + auto-registered Icon Pack + direct deep-launch into Theme Park and Default SMS chooser).

---

## What's Inside the Project Folder / Backup ZIP

| Folder / File | Contents | Specs |
| :--- | :--- | :--- |
| `Pokemon_FireRed_S24Ultra_AllInOne.apk` | **Single All-in-One Installer APK** (Setup Hub + Icon Pack + Wallpapers + Live Charmander Battery Widget + PokéComm GBA SMS App) | `2.79 MB`, Signed Android 15 (v2/v3) |
| `icons/` | **18 frameless transparent PNGs** (`01_phone.png` – `17_battery.png` + `17b_battery_kwgt_blank.png`) | `512 × 512 px`, 32-bit transparent PNG |
| `wallpapers/S24U_LockScreen_Charizard_1440x3120.png` | Charizard Volcanic Sky Lock Screen | `1440 × 3120 px` (exact 19.5:9 S24 Ultra QHD+) |
| `wallpapers/S24U_HomeScreen_FireRed_AMOLED_1440x3120.png` | Dark Obsidian Embossed Poké Ball Home Screen | `1440 × 3120 px` (AMOLED battery-friendly) |
| `wallpapers/S24U_ChatBG_PalletTown_GBA_1440x3120.png` | Bonus GBA Pallet Town Pixel-Art Chat Wallpaper | `1440 × 3120 px` PNG |
| `Theme_Preview.png` & `PokeComm_App_Preview.png` | Icon pack + PokéComm GBA Messaging App previews | High-res PNG |

### Included 17 App Icons
1. `01_phone.png` — **Phone** (Crimson & Gold Pokégear Handset)
2. `02_messages.png` — **Messages** (Flame Crest & Poké Ball Seal Bubble)
3. `03_camera.png` — **Camera** (Pokédex Sapphire Lens Camera)
4. `04_gallery.png` — **Gallery** (Volcanic Sunset Polaroids + Poké Ball Pin)
5. `05_settings.png` — **Settings** (Obsidian & Gold Poké Ball Gear)
6. `06_clock.png` — **Clock** (Ornate FireRed Poké Ball Pocket Watch)
7. `07_calendar.png` — **Calendar** (Kanto Flame Flip Desk Calendar)
8. `08_my_files.png` — **My Files** (Trainer's Crimson Adventure Satchel)
9. `09_browser.png` — **Browser / Samsung Internet / Chrome** (Kanto Globe & Poké Ball Orbit)
10. `10_play_store.png` — **Play Store** (Poké Mart Bag with Ruby Play Gem)
11. `11_calculator.png` — **Calculator** (Pokédex Handheld Mini Calc)
12. `12_contacts.png` — **Contacts** (Classic Kanto Red Pokédex)
13. `13_samsung_notes.png` — **Samsung Notes** (Trainer Journal + Glowing S-Pen)
14. `14_weather.png` — **Weather** (Flaming Sun & Sunset Cumulus Cloud)
15. `15_music.png` — **Music** (FireRed Poké Ball Over-Ear Headphones)
16. `16_maps.png` — **Maps** (Folded Kanto Town Map + 3D Poké Ball Pin)
17. `17_battery.png` — **Battery / Device Care (Custom)** (Charmander holding a horizontal FireRed battery with level bars & `100%` readout)
18. `17b_battery_kwgt_blank.png` — **Charmander Battery — KWGT Live Widget Edition** (blank dark-glass display window for live battery bar + dynamic `%` overlay)

---

## Step 1: Transfer the Pack to Your Galaxy S24 Ultra

1. Copy **`Pokemon_FireRed_S24Ultra_ThemePack.zip`** (or the extracted `icons/` and `wallpapers/` folders) to your phone using **Quick Share**, **USB-C**, or **Google Drive**.
2. If you transferred the `.zip`, open Samsung **My Files**, tap the `.zip` file, and tap **Extract** so the PNG images appear in your **Gallery** app (recommended destination: `Pictures/PokemonFireRed/`).

---

## Step 2: Set the Wallpapers

1. Open **Gallery** and navigate to the `wallpapers` album.
2. Open **`S24U_LockScreen_Charizard_1440x3120.png`** → tap **⋮ (More)** → **Set as wallpaper** → **Lock screen**.
   - *Tip:* Use a clean bold white or pale-gold One UI lock screen clock in the upper dark sky area so Charizard remains unobstructed.
3. Open **`S24U_HomeScreen_FireRed_AMOLED_1440x3120.png`** → tap **⋮ (More)** → **Set as wallpaper** → **Home screen**.
   - *Tip:* Turn **off** "Dim wallpaper when Dark mode is on" under *Settings → Wallpaper and style* to preserve the deep crimson ember glow.

---

## Step 3: Apply the Frameless Icons Using Samsung Good Lock (Theme Park)

This uses Samsung's official, free **Good Lock** suite — no third-party launcher required!

1. Open the **Galaxy Store** and install **Good Lock** (by Good Lock Labs).
2. Open **Good Lock**, scroll to the **Make up** tab, and install **Theme Park**.
3. Open **Theme Park** → tap the **Icon** tab at the bottom → tap **Create New**.
4. **Keep Icons Frameless (Important!):**
   - Tap the **Shape** option and leave it on the default/no-tray look, and make sure **Icon color** / **Tray color** stays **off** (or set tray transparency to **0%**) so your transparent cutouts float cleanly without a white box behind them.
5. **Assign Your 17 Custom PNG Icons:**
   - Tap the **⋮ (three dots)** in the top-right corner → select **Change icons**.
   - Tap each app (e.g., **Phone**, **Messages**, **Camera**, **Samsung Notes**, **Device Care / Battery**, etc.) → tap **Gallery** → choose the matching PNG from `icons/`.
   - *Tip for `17_battery.png` (Charmander Battery):* Assign it to **Device Care** (enable *Settings → Device care → ⋮ → Show on Apps screen* if it's hidden), a battery monitor app (like AccuBattery / Battery Guru), or drop it straight into a custom **KWGT** home-screen battery widget alongside a live `%` readout!
   - Crop box tip: zoom out slightly so the full icon sits comfortably inside the preview frame, then tap **Done**.
6. Once all 17 icons are assigned, tap the **Save (↓)** icon in the top-right corner, name it **`Pokémon FireRed`**, then tap it in the Theme Park list and hit **Apply**!

---

## Bonus One UI Polish Tips for S24 Ultra

- **Home Screen Grid:** In *Good Lock → Home Up → Home Screen*, try a **4×6** or **5×6** grid with **Hide app icon labels** turned on for an ultra-clean collector's showcase look.
- **Quick Panel & Keyboard Colors:** In *Theme Park → Quick Panel* and *Keyboard*, match your FireRed palette:
  - **Primary Accent (Fiery Crimson):** `#D92B2B`
  - **Highlight / Active Toggle (Ember Gold):** `#FFB703`
  - **Secondary Warm Accent (Flame Orange):** `#FF6B1A`
  - **AMOLED Surface Background (Obsidian):** `#120E12`
- **Alternative Launchers:** If you prefer **Nova Launcher**, **Lawnchair**, or **Niagara Launcher**, simply long-press any icon on your home screen → **Edit** → tap the icon thumbnail → **Gallery apps** → select the transparent PNG directly!

---

## Step 4 (Optional): Build a Live Dynamic Charmander Battery Widget with KWGT

Use **`17b_battery_kwgt_blank.png`** to make Charmander display your **real-time S24 Ultra battery level and percentage** right on your Home Screen!

1. Install **KWGT Kustom Widget Maker** from the Play Store and add a **2×2** (or **1×1**) KWGT widget to your Home Screen.
2. Tap the blank widget to open KWGT → tap **+** → **Image** → pick **`17b_battery_kwgt_blank.png`** and scale it to fill the widget.
3. **Add the Live Horizontal Charge Bar:**
   - Tap **+** → **Progress** → set **Progress** to **Battery**, **Style** to **Linear**, **Mode** to **Split Progress** (e.g. `5` or `10` sections for segmented bars!), and **Direction** to **Left to Right**.
   - Position and size the progress bar right inside Charmander's dark glass battery window.
   - Set **Color → Fg Color** to a dynamic FireRed formula (turns red when low, flame-orange when mid, ember-gold when full!):
     ```
     $if(bi(level)<=20, #D92B2B, bi(level)<=50, #FF6B1A, #FFB703)$
     ```
   - Set **Bg Color** to `#25FFFFFF` (subtle dark slot track).
4. **Add the Live Battery Percentage Text:**
   - Tap **+** → **Text** → set the formula to:
     ```
     $bi(level)$%
     ```
   - Use a bold sans-serif font in crisp white (`#FFFFFF`), add a subtle dark **FX → Drop Shadow** or **Stroke** (`#1A1418`), and center it directly over the progress bar inside the battery window.
5. **Tap Action (Optional):** Under the widget's **Touch** tab, set **Single Tap → Launch App → Device Care** (or Battery Settings), then tap **Save**!

---

## Step 5: Install PokéComm FireRed (GBA Nostalgia Messaging App)

Your pack includes **`app/PokeComm_FireRed_S24Ultra.apk`** — a custom-built, signed Android 15 SMS messaging app inspired by **2004 GBA Pokémon FireRed**!

### How to Install on Galaxy S24 Ultra
1. Open Samsung **My Files** and navigate to the extracted `app/` folder.
2. Tap **`PokeComm_FireRed_S24Ultra.apk`**.
3. If prompted, tap **Settings** → allow **"Install unknown apps"** for **My Files**, then go back and tap **Install**.
4. *(If Google Play Protect shows a standard "Unrecognized app" prompt for custom sideloaded APKs, tap **More details → Install anyway**.)*

### Using PokéComm FireRed
- **Try Immediately (Kanto Demo Mode):** Opens right into the **PC Mailbox** with Prof. Oak, Rival Blue, Charmander, Mom, and Pikachu — send messages to trigger nostalgic FireRed dialogue replies, typewriter reveal, and classic GBA pulse-wave sound effects!
- **Link Your Real Galaxy S24 Ultra SMS:** Tap the **`MY S24 SMS`** tab → tap **`GRANT SMS ACCESS`** to read your real conversations & contacts, and optionally tap **`SET DEFAULT SMS`** to handle all incoming/outgoing SMS natively.
- **Customize Nostalgia (`OPT` button):**
  - **GBA SOUND FX:** `ON` / `OFF` (menu "ding!", text ticks, Mail Sent triad, Poké Center receive chime)
  - **TEXT SPEED:** `INSTANT` / `FAST (GBA)` / `CLASSIC (GBA)` typewriter reveal
  - **DIALOG FRAME:** `FIRERED CLASSIC` (navy/crimson jewels), `CHARIZARD GOLD`, or `SILPH OLED DARK`
  - **CHAT SCENE:** `PALLET TOWN GBA` (16-bit overworld backdrop), `OLED KANTO DARK`, or `CLASSIC CREAM`
- **GBA Quick-Reply Commands:** Tap **`CMD`** in the chat header for instant nostalgic battle-menu phrases (`"I choose you!"`, `"Let's battle!"`, `"On my way!"`, `"Smell ya later!"`).
