<div align="center">

![RTConfig Banner](.github/assets/banner.png)

# RTConfig
### Config, HUD & Quality-of-Life Suite for Minecraft 1.8.9 (Forge)

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-7928CA?style=for-the-badge&logo=minecraft&logoColor=white)](https://minecraft.net)
[![Forge](https://img.shields.io/badge/Forge-1.8.9--11.15.1-6b21a8?style=for-the-badge)](https://files.minecraftforge.net)
[![Release](https://img.shields.io/badge/Release-v0.2.2--alpha244-8b5cf6?style=for-the-badge)](../../releases)
[![Java](https://img.shields.io/badge/Java-8%20%7C%2021-9333ea?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net)

All-in-one configuration dashboard, HUD modules, RTConfig Performance Engine & Live Profiler, Hotbar/Hearts/XP Bar customizer, inventory QoL, menu customization, and advanced performance/shader compatibility for Minecraft 1.8.9 Forge.

[Installation](#installation) • [Features](#features) • [Themes](#themes) • [Building](#building-from-source)

---

</div>

## Features

- **RTConfig Performance Engine & Profiler**: Live Profiler HUD (`FPS`, `1% Low`, `Frame Time`, `CPU/GPU Load`, `Chunk Updates`), Smart Boost, Tile Culling, Chunk Throttle, and OptiFine Sync.
- **HUD Modules & Customizer**: FPS, CPS, Ping, Coordinates, Speed, Session Timer, and dedicated Hotbar styles (Vanilla, Liquid Glass, Frosted, RGB), Amethyst/Terrarian Hearts & XP Bar themes.
- **Custom Menus & Loading Screen**:
  - Customizable Main Menu with draggable/resizable buttons, 360° panorama, built-in presets, custom wallpapers, Account Switcher, and optional button visibility toggles.
  - Overhauled Multiplayer list with 32x32 server icons, clean double-glass border, and themed scrollbar arrows.
  - Themed Singleplayer & Multiplayer world-loading screen with crystal spinner and progress bar.
- **Interface & Font**:
  - Modern **Mojangles** font option (1.13–1.21 style) supporting both Russian and English characters.
  - Animated Chat & Tab, Chat Peek, Custom Scoreboard, and layout editor (`Edit HUD`).
- **Visuals & Shader Compatibility**:
  - Pixel-art Crosshair editor, Custom Inventory & Container styling with animated slot hover borders, Custom Hit Color, Smooth FOV Zoom, FreeLook 360°, Time & Weather Changer, and robust OptiFine compatibility.
- **Profiles & Localization**:
  - Isolated per-profile `.json` configs and complete English / Russian (`EN / RU`) interface translation with concise 1-2 word labels.

---

## Themes

Built-in presets (plus custom color picker & Full RGB / Transparent modes):

| Preset | Style |
| :--- | :--- |
| **Redstone** | Ruby glow (default) |
| **Bedrock** | Dark slate |
| **Lapis** | Blue frost |
| **Amethyst** | Crystal dusk |
| **Emerald** | Jade glow |
| **White** | Quartz light |
| **RGB** | Chroma wave |
| **Glass** | Frosted UI |

---

## Installation

1. Download the latest JAR (`RTConfig-1.8.9-forge-0.2.2-alpha244-full.jar`) from **[Releases](../../releases)**.
2. Put it into your `.minecraft/mods` folder.
3. Launch Minecraft **1.8.9** with **Forge 11.15.1**.
4. Press **Right Shift** or type `/rtconfig` in chat to open the menu.

---

## Building from Source

### Requirements
- **JDK 21** (Gradle runtime)
- **JDK 8** (1.8.9 Forge target)
- Git

### Build Command
```bash
git clone https://github.com/RAKONAGIBATOR69/RTConfig.git
cd RTConfig

./gradlew build189 --no-daemon
```

Output JAR:
```
build/libs/RTConfig-1.8.9-forge-0.2.2-alpha244-full.jar
```

---

## License

RTConfig is licensed under the GNU Lesser General Public License v3 (LGPL-3.0). See [LICENSE](LICENSE) for details.
