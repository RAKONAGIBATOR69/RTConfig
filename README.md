<div align="center">

![RTConfig Banner](.github/assets/banner.png)

# RTConfig
### Minimalist, High-Performance Config & HUD Suite for Minecraft 1.8.9 (Forge)

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-7928CA?style=for-the-badge&logo=minecraft&logoColor=white)](https://minecraft.net)
[![Forge](https://img.shields.io/badge/Forge-1.8.9--11.15.1-6b21a8?style=for-the-badge)](https://files.minecraftforge.net)
[![Release](https://img.shields.io/badge/Release-v0.2.2--alpha235-8b5cf6?style=for-the-badge)](../../releases)
[![Java](https://img.shields.io/badge/Java-8%20%7C%2021-9333ea?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net)

An elegant, lightweight, and robust configuration library featuring customizable HUD overlays, isolated profiles, unified button theming, and crash-proof pack switching.

[Download Release (.jar)](#installation) • [Key Features](#key-features) • [Theme Presets](#theme-presets) • [Building from Source](#building-from-source)

---

</div>

## Key Features

- **Inventory HUD & Potion Alignment**: Active potion status cards are safely offset to the left of the inventory GUI, preventing overlaps with armor, crafting grids, and hotbar slots.
- **Crash Prevention & Rendering Safety**:
  - Protected `NanoVG` and `ScissorHelper` scissor stack with strict LIFO matrix restoration.
  - Deferred resource pack and shader switching executed outside the NanoVG rendering loop.
  - Complete elimination of client crashes when switching or exiting shader and resource pack tabs.
- **Clean Minimalist Design**:
  - Removed heavy outer dark frames, background vignettes, and window drop shadows.
  - Redesigned, compact style settings block without visual clutter.
- **Advanced Theme Presets**:
  - **Full RGB**: Dynamic continuous spectral rainbow wave applied across interface accents and borders.
  - **Fully Transparent**: Ultra-clean glass panels with crisp borders for maximum screen visibility and high FPS.
  - **Dark Purple**: The signature RTConfig deep violet neon aesthetic.
- **Unified Button Settings**:
  - Single-color button palette with dedicated color customization.
  - Button resolution scaling: `Compact`, `Standard`, `Wide`.
  - Adjustable button corner radius: `4px`, `7px`, and `Pill` (full rounding).
- **Isolated Profile Management**:
  - Complete configuration isolation between profiles with zero cross-profile leakage.
  - Atomic disk persistence using safe `.tmp` file operations to prevent data corruption.
  - Explicit **Save Now** action and option to choose between a clean profile or cloning the active configuration.
- **Bilingual Interface**: Full built-in English and Russian localization.

---

## Theme Presets

| Preset | Description |
| :--- | :--- |
| **Dark Purple (RT)** | Signature deep violet neon theme with soft ambient glow |
| **Full RGB** | Continuous smooth spectral rainbow wave across borders and highlights |
| **Fully Transparent** | Crystal-clear border glass panels without background opacity for PvP clarity |
| **Cyber Neon** | Vibrant cyberpunk palette with cyan and purple contrasts |
| **Crimson Dark** | Deep ruby and charcoal minimalism |
| **Minimalist Slate** | Clean matte graphite layout with neutral accents |

---

## Installation

1. Download the latest compiled mod JAR (`RTConfig-1.8.9-forge-0.2.2-alpha235-full.jar`) from the **[Releases](../../releases)** page.
2. Place the `.jar` file into your `.minecraft/mods` directory.
3. Launch Minecraft 1.8.9 with **Forge 11.15.1** installed.
4. Press **Right Shift** in-game or run `/rtconfig` in chat to open the configuration dashboard.

---

## Building from Source

### Requirements
- **JDK 21** (required to run Gradle 8.7 build tool)
- **JDK 8** (target compilation runtime for Minecraft 1.8.9)
- Git

### Build Command
```bash
# Clone the repository
git clone https://github.com/RAKONAGIBATOR69/RTConfig.git
cd RTConfig

# Build the 1.8.9 Forge mod JAR
./gradlew build189 --no-daemon
```

The compiled mod JAR will be located in the `build/libs/` directory:
```
build/libs/RTConfig-1.8.9-forge-0.2.2-alpha235-full.jar
```

---

## CI / CD & Release Automation

This repository includes preconfigured GitHub Actions workflows:
- `.github/workflows/build.yml`: Verifies multi-version compilation on every push and pull request.
- `.github/workflows/release.yml`: Automatically builds and publishes a GitHub Release with the compiled `.jar` attached whenever a release tag (e.g. `v0.2.2-alpha235`) is pushed or manually triggered via Actions.

---

## License

RTConfig is licensed under the GNU Lesser General Public License v3 (LGPL-3.0). See the [LICENSE](LICENSE) file for more information.
