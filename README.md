<div align="center">

![RTConfig Banner](.github/assets/banner.png)

# RTConfig
### Config, HUD & Quality-of-Life Suite for Minecraft 1.8.9 (Forge)

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-7928CA?style=for-the-badge&logo=minecraft&logoColor=white)](https://minecraft.net)
[![Forge](https://img.shields.io/badge/Forge-1.8.9--11.15.1-6b21a8?style=for-the-badge)](https://files.minecraftforge.net)
[![Release](https://img.shields.io/badge/Release-v0.2.2--alpha241-8b5cf6?style=for-the-badge)](../../releases)
[![Java](https://img.shields.io/badge/Java-8%20%7C%2021-9333ea?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net)

All-in-one configuration dashboard, HUD modules, visuals, inventory QoL, menu customization, and advanced performance/shader compatibility for Minecraft 1.8.9 Forge.

[Installation](#installation) • [Features](#features) • [Themes](#themes) • [Building](#building-from-source)

---

</div>

## Features

- **HUD Modules**: FPS, CPS, Ping, Coordinates (with facing & Nether coords), Speed (`b/s` / `km/h`), Session Timer, Potion Status, and BedWars Resources.
- **Custom Menus & Loading Screen**:
  - Customizable Main Menu with draggable/resizable buttons, 360° panorama, built-in presets, custom PNG/JPG/GIF wallpapers, Account Switcher (IAS), and optional button visibility toggles.
  - Restyled vanilla menus (Singleplayer, Multiplayer, Options, Pause, Controls, Mods) with proper text wrapping and sliders.
- **Interface & Font**:
  - Modern **Mojangles** font option (1.13–1.21 style) supporting both Russian (`А–Я`, `Ё`) and English characters.
  - Animated Chat & Tab, Chat Peek, Custom Scoreboard, and layout editor (`Edit HUD`) for moving and scaling Chat, Tab, F3, Scoreboard, BossBar, and Hotbar.
- **Visuals & Shader Compatibility**:
  - Pixel-art & animated Crosshair editor (`15x15` to `120x120`), Custom Inventory & Container styling with animated slot hover borders, Custom Hit Color, Smooth FOV Zoom, FreeLook 360°, Time & Weather Changer, Block & Entity Reach Overlays, Kill Effects, Motion Blur, Viewmodel, Chunk Animator, CustomSkinLoader, and robust **OptiFine Shader / GL program safety checks**.
- **Performance, Server Micro-Stutter Fix & Ping Optimization**:
  - Low-Spec Performance mode, TCP NoDelay client ping optimization, server micro-stutter packet queue stabilization, entity/particle culling, and unfocused FPS limiter.
- **Gameplay & PvP QoL**:
  - BedWars Fast Buy with block count cap, Hit Delay Fix (1.8.9), MouseTweaks, ChatMacros, Auto-GG keybind, Chat Mention Highlight, Screenshot Gallery, and built-in Mini-Games (Tetris, Ping-Pong, Flappy Bird, Snake).
- **Profiles & Localization**:
  - Isolated per-profile `.json` configs with cloning and instant switching.
  - Full English and Russian (`EN / RU`) interface translation.

---

## Themes

Built-in presets (plus custom color picker & Full RGB / Transparent modes):

| Preset | Style |
| :--- | :--- |
| **Crimson Nocturne** | Deep obsidian & ruby accent (default) |
| **Obsidian Mono** | Crisp slate & frost monochrome |
| **Azure Cobalt** | Midnight sapphire blue |
| **Velvet Amethyst** | Violet dusk & plum |
| **Jade Emerald** | Forest pine & emerald |
| **Alabaster Light** | Clean studio daylight |
| **Prismatic RGB** | Animated spectrum accents & borders |
| **Crystal Glass** | Frosted translucent panels |

---

## Installation

1. Download the latest JAR (`RTConfig-1.8.9-forge-0.2.2-alpha241-full.jar`) from **[Releases](../../releases)**.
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
cd RTConfig/RTConfig

./gradlew build189 --no-daemon
```

Output JAR:
```
build/libs/RTConfig-1.8.9-forge-0.2.2-alpha241-full.jar
```

---

## License

RTConfig is licensed under the GNU Lesser General Public License v3 (LGPL-3.0). See [LICENSE](RTConfig/LICENSE) for details.
