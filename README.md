<div align="center">

<p>
  <a href="README.md"><img src="https://img.shields.io/badge/EN-English-f8fafc?style=flat-square&logoColor=090a0d" alt="English" /></a>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/RU-%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-181b22?style=flat-square" alt="Русский" /></a>
</p>

<img src=".github/assets/rtc_logo_transparent.png" alt="RTConfig RTC Logo" width="84" />

<h1>RTConfig</h1>

<p><strong>Monochrome dark UI, HUD suite &amp; GLSL 1.20 upscaler for Minecraft 1.8.9 (Forge)</strong></p>

<p>
  <a href="../../releases"><img src="https://img.shields.io/badge/Release-v0.2.2--alpha250-111319?style=flat-square" alt="Release v0.2.2-alpha250" /></a>
  <a href="https://files.minecraftforge.net"><img src="https://img.shields.io/badge/Forge-11.15.1-111319?style=flat-square" alt="Forge 11.15.1" /></a>
  <a href="https://adoptium.net"><img src="https://img.shields.io/badge/Java-8%20%7C%2021-111319?style=flat-square" alt="Java 8 | 21" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-LGPL--3.0-111319?style=flat-square" alt="LGPL-3.0" /></a>
</p>

<p>
  <a href="#interface">Interface</a> ·
  <a href="#upscaler">Upscaler</a> ·
  <a href="#features">Features</a> ·
  <a href="#themes">Themes</a> ·
  <a href="#storage">Storage</a> ·
  <a href="#installation">Install</a> ·
  <a href="#build">Build</a>
</p>

<img src=".github/assets/banner.jpg" alt="RTConfig Monochrome Banner" width="100%" />

<br /><br />

<img src=".github/assets/specs.svg" alt="RTConfig Specifications" width="100%" />

</div>

<hr />

<h2 id="interface">Monochrome Dark Interface</h2>

<p>RTConfig defaults to the redesigned <strong>Dark</strong> monochrome theme: obsidian translucent glass panels, crisp white hairline dividers, subtle white glowing borders on active elements, and the official white geometric <strong>RTC</strong> emblem.</p>

<ul>
  <li><strong>Main Menu:</strong> Centered white <code>RTC</code> logo and title, bottom row of 5 square icon buttons with white hover glow and floating tooltips, bottom-left language switcher (<code>EN / RU</code>), and bottom-right account switcher pill.</li>
  <li><strong>Loading Screen:</strong> Obsidian background with centered <code>RTC</code> emblem, white-filled pill progress bar with outer glow, percentage counter, and a bottom tip line.</li>
  <li><strong>Config &amp; Themes:</strong> Minimalist sidebar with the <code>RTC</code> logo and glowing active pill, <code>Current Theme</code> preview card with reset button, 3-column theme grid, 9 accent swatches, and a <code>Menu Opacity</code> slider (<code>25%–100%</code>).</li>
  <li><strong>Multiplayer &amp; Singleplayer:</strong> Borderless floating row cards over a dimmed backdrop, header icon and title, top-right <code>+ Add Server</code> / <code>+ Create World</code> button, always-visible reorder chevrons, crisp white signal bars and player count, plus a floating left vertical action dock (Join, Edit, Delete, Refresh) when opening Multiplayer in-game.</li>
  <li><strong>Controls &amp; Options:</strong> White-filled rounded sliders with circular thumbs and bordered pill switches across menus.</li>
</ul>

<hr />

<h2 id="upscaler">Temporal Upscaler &amp; Frame Gen ×2</h2>

<p>Built into <strong>Optimizer → Upscaler</strong>. Works in normal gameplay without shaders using strict <strong>GLSL 1.20</strong> for both Desktop OpenGL and Android MojoLauncher / GL4ES.</p>

<div align="center">
  <img src=".github/assets/upscaler_preview.jpg" alt="Illustration: softer lower-resolution frame on the left vs sharpened upscaled frame on the right" width="100%" />
  <p><sub>Illustration of softer lower-resolution input (left) versus sharpened output (right).</sub></p>
</div>

| Preset | Internal Scale | Notes |
| :--- | :---: | :--- |
| **Native AA** | `100%` | Temporal smoothing, FXAA and sharpening at native resolution |
| **Ultra Quality** | `80%` | Minimal softness with a modest GPU load drop |
| **Quality** *(default)* | `67%` | Balanced sharpness and performance |
| **Balanced** | `58%` | Stronger speedup on 1080p+ and mobile GPUs |
| **Performance** | `50%` | Maximum fill-rate savings |
| **Custom** | `40%–100%` | Manual render scale slider |

- **Image pipeline:** Camera-reprojected temporal accumulation with 3×3 `Ghost Guard`, lightweight `FXAA`, and adaptive `CAS/RCAS` sharpening.
- **Upscale HUD** *(enabled by default)*: Renders the in-game HUD and NanoVG widgets into a matching low-res buffer with stencil support while keeping `ScaledResolution` native, then runs one shared `FXAA + CAS` pass. Menus stay at 100% native resolution.
- **Frame Gen ×2:** Alternates real world frames with motion-warped intermediate frames and skips synthesis on fast turns, teleports, or open screens (`Motion Reset`). HUD stays live and unwarped.
- **Controls &amp; compatibility:** Press **Alt + U** to toggle the upscaler in-game. `Profiler HUD` shows the active scale and `Real → Out FPS`. Automatically steps aside when OptiFine shaders are active.

<hr />

<h2 id="features">What's Included</h2>

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>HUD &amp; Gameplay</h3>
      <ul>
        <li><strong>Counters:</strong> FPS, CPS, Ping, Coordinates (with Nether), Speed, Session Timer</li>
        <li><strong>Combat &amp; Gear:</strong> Keystrokes (WASD, LMB/RMB, Space), Armor &amp; Potion Status</li>
        <li><strong>Utilities:</strong> Toggle Sprint/Sneak, BedWars Resources, FastBuy, Hit Delay Fix, MouseTweaks</li>
        <li><strong>QOL:</strong> Auto-GG, ChatMacros, Escape-menu Reconnect &amp; Auto-Reconnect</li>
        <li><strong>HUD Editor:</strong> Drag-and-drop NanoVG layout editor with snap grid and per-card styles</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>Menus, Tools &amp; Visuals</h3>
      <ul>
        <li><strong>Architecture:</strong> NanoVG for HUD, Elementa for menus, responsive layout scaling</li>
        <li><strong>Network &amp; Versions:</strong> Built-in <strong>Proxy Manager</strong> and <strong>Version Manager</strong> (up to 26.3)</li>
        <li><strong>Main Menu:</strong> Layout editor, 360° panorama, image/GIF wallpapers, account switcher</li>
        <li><strong>Editors:</strong> Crosshair editor (up to 16 frames), Skin &amp; Cape Manager, Custom Cursor</li>
        <li><strong>Interface:</strong> Restyled Inventory, Chat (1000 lines, timestamps, copy), Tab, Scoreboard</li>
        <li><strong>Visuals &amp; Perf:</strong> Smooth Zoom, FreeLook 360°, Motion Blur, Profiler HUD, culling, RAM cleanup</li>
      </ul>
    </td>
  </tr>
</table>

<p>Navigation: <strong>All</strong> tab, <code>1–4</code> and <code>Ctrl+Tab</code> switching, <code>/</code> instant search with inline clear (<code>×</code>), isolated <code>.json</code> profiles (duplicate, open folder, two-click delete), full <strong>EN / RU</strong> localization.</p>

<hr />

<h2 id="themes">Themes</h2>

<div align="center">
  <img src=".github/assets/themes.svg" alt="All 13 built-in RTConfig themes" width="100%" />
</div>

<p>Includes the default monochrome <strong>Dark</strong> theme plus Light, Purple, Blue, Red, Green, and other presets, custom accent swatches, menu opacity control, blur settings, and global Cyrillic fonts.</p>

<hr />

<h2 id="storage">Storage &amp; Migration</h2>

<p>Configs, profiles, wallpapers, skins, and saved assets are stored in <code>.minecraft/RTConfig/</code>. On first launch with an existing <code>OneConfig/</code> folder, RTConfig automatically migrates your data without deleting the original folder.</p>

<hr />

<h2 id="installation">Installation &amp; Build</h2>

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Install</h3>
      <ol>
        <li>Download <code>RTConfig-1.8.9-forge-0.2.2-alpha250-full.jar</code> from <a href="../../releases"><strong>Releases</strong></a>.</li>
        <li>Put the JAR in <code>.minecraft/mods</code>.</li>
        <li>Launch <strong>Minecraft 1.8.9 (Forge 11.15.1)</strong>.</li>
        <li>Press <strong>Right Shift</strong> or run <code>/rtconfig</code> in chat.</li>
      </ol>
    </td>
    <td width="50%" valign="top">
      <h3 id="build">Build from Source</h3>
      <p>Requires <strong>JDK 21</strong> (Gradle), <strong>JDK 8</strong> (1.8.9 target), and <strong>Git</strong>. Builds offline from Essential/Vigilance outages using local compile-only API stubs.</p>
<pre><code>git clone https://github.com/RAKONAGIBATOR69/RTConfig.git
cd RTConfig/RTConfig
./gradlew build189 --no-daemon</code></pre>
      <p><sub>Output: <code>build/libs/RTConfig-1.8.9-forge-0.2.2-alpha250-full.jar</code></sub></p>
    </td>
  </tr>
</table>

<br />

<div align="center">
  <a href="LICENSE">
    <img src=".github/assets/footer.svg" alt="RTConfig · LGPL-3.0" width="100%" />
  </a>
</div>
