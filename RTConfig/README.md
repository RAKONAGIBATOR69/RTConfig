<div align="center">

![RTConfig Banner](.github/assets/banner.png)

# RTConfig
### Config, HUD & Quality-of-Life Suite for Minecraft 1.8.9 (Forge)

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-7928CA?style=for-the-badge&logo=minecraft&logoColor=white)](https://minecraft.net)
[![Forge](https://img.shields.io/badge/Forge-1.8.9--11.15.1-6b21a8?style=for-the-badge)](https://files.minecraftforge.net)
[![Release](https://img.shields.io/badge/Release-v0.2.2--alpha246-8b5cf6?style=for-the-badge)](../../releases)
[![Java](https://img.shields.io/badge/Java-8%20%7C%2021-9333ea?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net)

All-in-one configuration dashboard, HUD modules (Keystrokes, Armor Status, Toggle Sprint/Sneak, FPS, CPS), adaptive wallpaper multi-glow, OpenGL screenshot gallery, custom menu and inventory backgrounds, shop-only FastBuy, and performance optimizations for Minecraft 1.8.9 Forge.

[Installation](#installation) • [Features](#features) • [Themes](#themes) • [Building](#building-from-source)

---

</div>

## Features

- **HUD Modules**: FPS, CPS, Ping, Coordinates (with facing & Nether coords), Speed (`b/s` / `km/h`), Session Timer, Potion Status, BedWars Resources, **Keystrokes (WASD, Mouse Clicks with CPS, Spacebar)**, **Armor Status (Durability % / uses / bar & held item)**, and **Toggle Sprint / Toggle Sneak**.
- **Custom Menus & Wallpaper Glow**:
  - Customizable Main Menu with hero font selector (`Serif`, `Sharp`, `Pixel`, `Clean`), draggable/resizable buttons, 360° panorama, built-in presets, custom image/GIF wallpapers with **adaptive wallpaper multi-glow for Hero Crystal and buttons**, and Account Switcher (IAS).
  - Restyled vanilla menus (Singleplayer, Multiplayer, Options, Pause, Controls, Mods) with proper text wrapping and glass theme rendering fixes.
- **Screenshot Gallery & Background Pickers**:
  - In-game OpenGL screenshot gallery with async loading, zoom (`1.0x..5.0x`), pan, and clipboard copy.
  - Native file picker supporting PNG, JPG, GIF, BMP, and TGA for both main menu wallpapers and custom inventory backgrounds.
- **Interface & Font**:
  - Global vector typography engine applying custom fonts across Minecraft and OneConfig menus.
  - Animated Chat & Tab, Chat Peek, Custom Scoreboard, layout editor (`Edit HUD`), and Smart Chat Autocomplete.
- **Visuals & Shader Compatibility**:
  - Pixel-art & animated Crosshair editor, Custom Inventory styling, Custom Hit Color, Smooth FOV Zoom, FreeLook 360°, Time & Weather Changer, Block & Entity Reach Overlays, Kill Effects, Motion Blur, Viewmodel, Chunk Animator, CustomSkinLoader, and OptiFine shader safety checks.
- **Performance & Gameplay QoL**:
  - Shop-only BedWars FastBuy with customizable key/mouse binds (e.g. `LMB`, `ALT+LMB`, `Shift+LMB`), Continuous Hold & Charge Batch modes, Hit Delay Fix (1.8.9), MouseTweaks, ChatMacros, Auto-GG keybind, Chat Mention Highlight, Auto-Reconnect with delay slider, Automatic Exit Config Backups, and built-in Mini-Games.
- **Profiles & Localization**:
  - Isolated per-profile `.json` configs with instant switching and full English / Russian (`EN / RU`) translation.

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

1. Download the latest JAR (`RTConfig-1.8.9-forge-0.2.2-alpha246-full.jar`) from **[Releases](../../releases)**.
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
build/libs/RTConfig-1.8.9-forge-0.2.2-alpha246-full.jar
```

---

## License

RTConfig is licensed under the GNU Lesser General Public License v3 (LGPL-3.0). See [LICENSE](RTConfig/LICENSE) for details.
