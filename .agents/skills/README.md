# Verified Agent Skills for RTConfig (Minecraft 1.8.9 + Forge + NanoVG + Java 8)

All skills in `.agents/skills/` were verified directly against their original GitHub repositories, licenses, and contents. No Minecraft mods, Java libraries, or modern 1.20+/1.21+ implementations were added to the mod codebase, and the existing NanoVG rendering pipeline is preserved untouched.

## Installed Skills Inventory

| Skill Folder | Origin Repository | License | Target Version / Runtime | Primary Value for RTConfig (1.8.9 NanoVG) |
| :--- | :--- | :--- | :--- | :--- |
| `minecraft-mod-developer` | `https://github.com/Moonoo-MW/Auto-Mod-Minecraft` | MIT | Version-agnostic (detects project loader first) | Repository-first contract, HUD/GUI layout caching, particle caps, camera restore, honest build verification |
| `mc-mod-dev-1.12.2` | `https://github.com/mcyudream/mc-mod-dev-1.12.2` | CC-BY-SA-4.0 | Legacy Forge 1.12.2 (`stable_39`) | Legacy GL fixed-function rules, Buffer rewind, `@SideOnly` server safety, LWJGL2/3 splits, Mixin refmap pitfalls |
| `minecraft-skins` | `https://github.com/MopicMP/minecraft-dev-skills` | MIT | Minecraft Java 1.8+ skins (`64x64`, `64x32`) | Classic vs Slim pixel detection rules, raw alpha handling, exact UV coordinates for `RTConfigSkinManager` |
| `java-diagnostics` | `https://github.com/github/awesome-copilot` | MIT | JVM (covers JDK 8+) | Profiling CPU/GC pauses, DirectByteBuffer/Native Memory leak triage (`MemoryUtil`, `STBImage`), thread dumps |
| `java-debugging` | `https://github.com/github/awesome-copilot` | MIT | JVM (explicitly notes JDK 8 JDWP differences) | Loopback JDWP debugging, `jdb`, IntelliJ attach, Gradle debugging, stack-trace root-cause analysis |
| `alibaba-java-coding-guidelines-en` | `https://github.com/Castlebin/alibaba-java-coding-guidelines-en` | Apache-2.0 | Java 8 | Concurrency/executor hygiene, collection sizing, exception handling, OOM avoidance |
| `imgui-ui-ux-engineering` | `https://github.com/muhosekerci/imgui-ui-ux-engineering` | MIT | Immediate-mode UI (authored for Dear ImGui C++17) | Immediate-mode state ownership, zero-allocation frame rendering, DPI/font scaling, clip & hitbox alignment for NanoVG |
| `shader-dev` | `https://github.com/MiniMax-AI/skills` | MIT | GLSL ES 3.00 / ShaderToy | GLSL particle cycling/brightness budgets (`< 5.0`), post-processing blur/bloom, FBM noise, 2D SDF math |
| `glsl-liquid-glass` | `https://github.com/Playful-Design/liquid-glass-skill` | MIT | GLSL ES 3.00 / ShaderToy | Liquid Glass & Frosted Glass optical math (Fresnel edge luminance, rounded pill SDF, bevel opacity) |

## 1.8.9 Compatibility Guardrails

- **MCP Mappings (`mc-mod-dev-1.12.2`)**: RTConfig 1.8.9 uses MCP `stable_22` (`WorldRenderer`, `setUnlocalizedName`, `net.minecraft.client.renderer.GlStateManager`), NOT 1.12.2 `stable_39` (`BufferBuilder`, `setTranslationKey`, `ForgeRegistries`) or Cleanroom.
- **Shaders (`shader-dev`, `glsl-liquid-glass`)**: Templates use ShaderToy `#version 300 es` (`in`/`out`, `texture()`, `iResolution`, `iTime`). When porting into Minecraft 1.8.9 / OptiFine-safe GL2 pipelines, convert to OpenGL 2.1 / GLSL `#version 120` (`attribute`/`varying`, `texture2D()`, `gl_FragColor`) or approximate edges cleanly in NanoVG.
- **Skins (`minecraft-skins`)**: UV layout and Classic/Slim pixel math apply directly to 1.8.9 (`64x64` was introduced in 1.8). Ignore the Node 18+ `fetch`/`FormData` Mojang upload snippets.
- **Immediate-Mode UI (`imgui-ui-ux-engineering`)**: Reuse immediate-mode layout, clipping, font, and frame-performance rules; ignore C++17 / `ImGui::*` code and C++ build gates.
- **Java 8 Tools (`java-diagnostics`, `java-debugging`, `alibaba-java-coding-guidelines-en`)**: On JDK 8, use `-XX:+PrintGCDetails` instead of JDK 9+ `-Xlog:gc*`, and ignore server/MySQL rules in Alibaba guidelines.

## Inspected but Excluded Repositories

- `https://github.com/Jahrome907/minecraft-agent-skills` (MIT): Targets MC 1.20.1 / 1.21.x / 26.x (`neoforge.mods.toml`, `DeferredRegister`, SDL3, Java 17–25) — incompatible with 1.8.9 Forge.
- `https://github.com/chouzz/minecraft-mod-dev` (No explicit license): Targets 1.20.5–1.21.x NeoForge/Fabric (`DataComponentType`, `runData`).
- `https://github.com/itsfizys/minecraft-dev-guide` (No explicit license): Targets Paper 1.20+ and 1.20.1+ Core Shaders (`assets/minecraft/shaders/core/`).
- `https://github.com/devallibus/shaderbase-skills` (No explicit license): Coupled to WebGL ShaderBase runtime.
- `https://github.com/gokayfem/shader-skills` (MIT): High-quality procedural GLSL (`shader-art-coding`), but tightly coupled to its own WebGL2/WebGPU library rather than standalone GLSL technique sheets.
