<div align="center">

<img src=".github/assets/rtc_logo.png" alt="RTConfig Logo" width="136" />

# RTConfig

**Config, HUD & Visual Suite for Minecraft 1.8.9 (Forge)**

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-7928CA?style=for-the-badge&logo=minecraft&logoColor=white)](https://minecraft.net)
[![Forge](https://img.shields.io/badge/Forge-11.15.1-6b21a8?style=for-the-badge)](https://files.minecraftforge.net)
[![Release](https://img.shields.io/badge/Release-v0.2.2--alpha248-8b5cf6?style=for-the-badge)](../../releases)
[![Java](https://img.shields.io/badge/Java-8%20%7C%2021-9333ea?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net)

[Features](#features) · [Themes](#themes) · [Installation](#installation) · [Building](#building-from-source)

<br />

<img src=".github/assets/banner.png" alt="RTConfig Banner" width="100%" />

</div>

<br />

**RTConfig** brings a unified configuration dashboard, customizable HUD modules, restyled menus, container themes, and gameplay utilities to **Minecraft 1.8.9 Forge** — with isolated per-profile `.json` configs and full **EN / RU** localization.

---

## Features

| Category | Included Modules |
| :--- | :--- |
| **HUD & Gameplay** | **FPS**, **CPS**, **Ping**, **Coordinates** (facing & Nether), **Speed** (`b/s` · `km/h`), **Session Timer**, **Potion Status**, **Keystrokes** (`WASD` · `LMB/RMB` · `Space`), **Armor Status**, **Toggle Sprint / Sneak**, **BedWars Resources**, shop-only **FastBuy** with custom binds, **Hit Delay Fix**, **MouseTweaks**, **Auto-GG**, **ChatMacros**, **Auto-Reconnect** |
| **Menus & Interface** | **All Tab**, `1–4` & `Ctrl+Tab` navigation, inline-clear search (`×`), live module counters & empty-state recovery, **Back / ON-OFF / confirm-reset** module headers, profile **Duplicate / Open Folder / 2-click Delete**, **Custom Main Menu** (`Serif`, `Sharp`, `Clean` typography, `360°` panorama, custom image/GIF wallpapers with adaptive multi-glow, Account Switcher), restyled vanilla & multiplayer menus, **Global Vector Font** with Cyrillic support, animated **Chat & Tab**, **Scoreboard**, **Edit HUD** |
| **Visuals & Media** | **Custom Inventory & Container** presets with custom wallpapers, **Crosshair** grid editor, **OpenGL Screenshot Gallery** (async load, zoom, pan, clipboard copy), **Skin & Cape Manager**, **Smooth Zoom**, **FreeLook 360°**, **Motion Blur**, **Viewmodel**, **Time & Weather**, **Kill Effects**, **Chunk Animator**, OptiFine shader compatibility |

---

## Themes

Built-in presets with custom accent tint, **Full RGB**, **Transparent**, and per-profile button **Glow** modes (`Enchant` · `Soft` · `None`):

| Preset | Style | Preset | Style |
| :--- | :--- | :--- | :--- |
| **Redstone** | Ruby glow *(default)* | **Light Redstone** | Rose quartz |
| **Bedrock** | Dark slate | **Light Lapis** | Frost sapphire |
| **Lapis** | Blue frost | **Light Amethyst** | Pearl violet |
| **Amethyst** | Crystal dusk | **Light Emerald** | Mint crystal |
| **Emerald** | Jade glow | **White** | Quartz light |
| **RGB** | Chroma wave | **Glass** | Frosted UI |
| **Paradise Island** | White & Gold | | |

---

## Installation

1. Download **`RTConfig-1.8.9-forge-0.2.2-alpha248-full.jar`** from **[Releases](../../releases)**.
2. Drop it into your `.minecraft/mods` folder.
3. Launch **Minecraft 1.8.9 (Forge 11.15.1)**.
4. Press **Right Shift** or run `/rtconfig` in chat.

---

## Building from Source

Requires **JDK 21** (Gradle runtime), **JDK 8** (1.8.9 target), and **Git**.

```bash
git clone https://github.com/RAKONAGIBATOR69/RTConfig.git
cd RTConfig/RTConfig
./gradlew build189 --no-daemon
```

Output JAR: `build/libs/RTConfig-1.8.9-forge-0.2.2-alpha248-full.jar`

---

## License

Licensed under the **GNU Lesser General Public License v3.0 (LGPL-3.0)** — see [LICENSE](RTConfig/LICENSE).
