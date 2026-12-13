# TCL Home (TCL-Launcher)

Minimalist, fast **Android TV** home launcher built in pure Java (zero external dependencies) with a **Cinema / tvOS-inspired** interface, designed for TCL Android TVs.

## Features

- **tvOS Cinema Interface**:
  - Minimalist header with clock, date, live weather (Open-Meteo), and a floating glass control capsule (`HDMI`, `Painel`, `Ajustes`).
  - Dynamic ambient backdrop glow with smooth color cross-fade matching the focused app and 4 selectable themes (`Obsidian`, `Midnight`, `AMOLED`, `Aurora`).
  - Editorial Hero Spotlight with category badge, title, and description.
  - Top Shelf Favorites rail with larger cards, specular glass sheen, colored drop shadows, and reveal-on-focus labels.
  - Clean 5-column All Apps grid with async background app loading for smooth D-pad navigation.
- **Remote-First Controls**:
  - `OK` to launch, hold `OK` (or press `MENU`) on any app to pin/unpin, reorder favorites, hide apps, or open app details.
  - `BACK` jumps smoothly back to the top / first favorite.
  - `SETTINGS` remote key opens Android TV settings directly.
- **Quick Panel (`Painel`)**:
  - Live network status (Wi-Fi / Ethernet + local IP).
  - One-click RAM cleanup showing available MB.
  - Automatic solar backlight control (TCL PQ SDK with Android system brightness fallback) based on local sunrise/sunset.
  - Theme switcher, restore hidden apps, and manual app list reload.

## Requirements

- **JDK 11+** (e.g., Eclipse Adoptium JDK 17)
- **Android SDK** (`build-tools` 34.0.0+ and `android-34/android.jar`), either in `%LOCALAPPDATA%\Android\Sdk` or copied locally into the project root
- **ADB** (`platform-tools/adb.exe`) for deployment over LAN

## Build & Deploy

```powershell
# Compile and sign build\TCLHome.apk (auto-generates debug.keystore if missing)
.\build.ps1

# Build, install on TV over ADB, grant WRITE_SETTINGS, and open launcher
.\deploy.ps1 -TvIp "10.0.0.97:5555"

# Restore the stock Google TV launcher
.\restore-google-tv.ps1 -TvIp "10.0.0.97:5555"
```
