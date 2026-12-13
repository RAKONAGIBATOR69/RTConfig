<div align="center">

![RTConfig Banner](.github/assets/banner.png)

# RTConfig
### Config, HUD & Quality-of-Life Suite for Minecraft 1.8.9 (Forge)

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-7928CA?style=for-the-badge&logo=minecraft&logoColor=white)](https://minecraft.net)
[![Forge](https://img.shields.io/badge/Forge-1.8.9--11.15.1-6b21a8?style=for-the-badge)](https://files.minecraftforge.net)
[![Release](https://img.shields.io/badge/Release-v0.2.2--alpha245-8b5cf6?style=for-the-badge)](../../releases)
[![Java](https://img.shields.io/badge/Java-8%20%7C%2021-9333ea?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net)

All-in-one configuration dashboard, HUD modules, visuals, inventory QoL, menu customization, advanced performance/shader compatibility, terminal-style smart chat autocomplete, auto-reconnect, and automated configuration backups for Minecraft 1.8.9 Forge.

[Installation](#installation) • [Features](#features) • [Themes](#themes) • [Building](#building-from-source)

---

</div>

## Features

- **HUD Modules**: FPS, CPS, Ping, Coordinates (with facing & Nether coords), Speed (`b/s` / `km/h`), Session Timer, Potion Status, and BedWars Resources.
- **Custom Menus & Loading Screen**:
  - Customizable Main Menu with minimalist hero font selector (`Serif`, `Sharp`, `Pixel`, `Clean`), draggable/resizable buttons, 360° panorama, built-in presets (including Light Lapis/Emerald and Paradise Island), custom wallpapers, Account Switcher (IAS), and optional button visibility toggles.
  - Restyled vanilla menus (Singleplayer, Multiplayer, Options, Pause, Controls, Mods) with proper text wrapping and sliders.
- **Interface & Font**:
  - Modern **Mojangles** font option (1.13–1.21 style) supporting both Russian (`А–Я`, `Ё`) and English characters.
  - Animated Chat & Tab, Chat Peek, Custom Scoreboard, layout editor (`Edit HUD`), and **Smart Chat (Terminal-Style Autocomplete with inline ghost completion and server/player suggestions)**.
- **Visuals & Shader Compatibility**:
  - Pixel-art & animated Crosshair editor (`15x15` to `120x120`), Custom Inventory & Container styling with animated slot hover borders, Custom Hit Color, Smooth FOV Zoom, FreeLook 360°, Time & Weather Changer, Block & Entity Reach Overlays, Kill Effects, Motion Blur, Viewmodel, Chunk Animator, CustomSkinLoader, and robust **OptiFine Shader / GL program safety checks**.
- **Performance, Server Micro-Stutter Fix & Ping Optimization**:
  - Low-Spec Performance mode, TCP NoDelay client ping optimization, server micro-stutter packet queue stabilization, entity/particle culling, and unfocused FPS limiter.
- **Gameplay, Fast Buy & Reconnect QoL**:
  - **Hold-LMB Fixed-Count FastBuy** (charges a fixed purchase batch based on hold duration with live charge bar & `×N` badge) alongside continuous Hold Bind mode, Hit Delay Fix (1.8.9), MouseTweaks, ChatMacros, Auto-GG keybind, Chat Mention Highlight, Screenshot Gallery, **Auto-Reconnect with customizable delay slider and disconnect status UI**, **Automatic Exit Config Backups** rotating snapshots in `OneConfig/backups/`, and built-in Mini-Games (Tetris, Ping-Pong, Flappy Bird, Snake).
- **Profiles & Localization**:
  - Isolated per-profile `.json` configs with cloning and instant switching.
  - Full English and Russian (`EN / RU`) interface translation.

---

## Themes

Built-in presets (plus custom color picker & Full RGB / Transparent / Paradise Island modes):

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
| **Light Redstone** | Rose quartz |
| **Light Lapis** | Frost sapphire |
| **Light Amethyst** | Pearl violet |
| **Light Emerald** | Mint crystal |
| **Paradise Island** | White & Gold |

---

## Installation

1. Download the latest JAR (`RTConfig-1.8.9-forge-0.2.2-alpha245-full.jar`) from **[Releases](../../releases)**.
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
build/libs/RTConfig-1.8.9-forge-0.2.2-alpha245-full.jar
```

---

## License

RTConfig is licensed under the GNU Lesser General Public License v3 (LGPL-3.0). See [LICENSE](RTConfig/LICENSE) for details.
