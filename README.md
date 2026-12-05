# GLOW RUN

**GLOW RUN** is an Android 3D action-runner project built around a fast-moving runner experience, combat encounters, collectible items, and a cinematic sci-fi world.

> **Best baseline: Build #10**  
> Commit: `baa9a0d72ea307fcb4d215737ac8816f98866b77`  
> Platform: Android · Graphics: OpenGL ES 3.0 · Status: Development

## Visual Preview — Divine Dimension

![GLOW RUN — Divine Dimension, Build 10](docs/images/glow-run-divine-dimension-build10.webp)

This in-game screenshot shows the **Divine Dimension** environment with the AI Pilot active in combat. The visible HUD includes HP, armor, shield status, lock-on and critical indicators, an invincibility timer, falling-debris event notification, distance and score counters, currency and gem counters, FPS, and mobile gameplay controls.

The scene highlights the project's luminous purple environment, bright track, glowing structures, energy effects, and mobile-first HUD layout.

## Current Baseline Features

The Build #10 baseline includes:

- Android gameplay designed primarily for phone screens.
- OpenGL ES 3.0 rendering.
- 3D runner environment and a forward-running track.
- Mobile touch controls for lane movement and vertical actions.
- AI Pilot / combat assistance indicators.
- Combat HUD with health, armor, shield, lock-on, and status indicators.
- Collectible currency and upgrade-item counters.
- In-game pause and background-music toggle controls.
- Persistent game settings supported by the Room database migration in Build #10.

Feature availability can vary by game mode and current implementation. The screenshot above documents one live gameplay scene; it is not a claim that every planned feature has shipped.

## Technology

- **Platform:** Android
- **Language / build system:** Kotlin and Gradle (Kotlin DSL)
- **Graphics API:** OpenGL ES 3.0
- **3D asset direction:** GLB / glTF 2.0
- **Local persistence:** Room database
- **CI:** GitHub Actions Android APK workflow

## Build #10 — Best Baseline

Build #10 is the current reference version for future development.

- Build run: [GitHub Actions — Build #10](https://github.com/hediherdiawan/GLOW-RUN/actions/runs/47488960274)
- Baseline commit: [baa9a0d](https://github.com/hediherdiawan/GLOW-RUN/commit/baa9a0d72ea307fcb4d215737ac8816f98866b77)
- Build result: successful Android debug APK build.
- Notable changes in this build: background-music (BGM) toggle and Room database migration to version 2 for persistent audio settings and updated default world configuration.

Build #10 is the project's best-known baseline, not a claim of a final production release. New work should be developed in a separate branch and checked against this baseline before merging.

## Build Locally

Requirements:

- JDK 21
- Android SDK and the required Android SDK packages
- Git

On macOS / Linux:

```bash
git clone https://github.com/hediherdiawan/GLOW-RUN.git
cd GLOW-RUN
chmod +x gradlew
./gradlew assembleDebug
```

On Windows PowerShell:

```powershell
git clone https://github.com/hediherdiawan/GLOW-RUN.git
cd GLOW-RUN
.\\gradlew.bat assembleDebug
```

The debug APK is normally generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

You can also open the **Actions** tab and inspect the Android APK workflow for build results and downloadable artifacts.

## Development Roadmap

The following items are planned for future iterations and should not be considered shipped in Build #10:

- Curved, turning, spiral, elevated, and branching 3D tracks.
- More solid and varied 3D obstacles with matching collision shapes.
- Smooth GLB-based enemies with clear silhouettes, PBR materials, and animation.
- Large original boss characters, including a giant mecha and a divine-themed humanoid boss.
- More varied combat encounters, boss arenas, and stage environments.
- Further OpenGL ES 3.0 lighting, shadow, bloom, and performance improvements.
- Mobile performance tuning across a wider range of Android devices.

## Project Status and Contributions

GLOW RUN is actively evolving. Please check the current source, issues, and Actions runs before relying on a feature or build. Keep changes isolated in feature branches, preserve the Build #10 baseline, and verify Android compilation and gameplay behavior before merging.

Contributions, bug reports, and improvement ideas are welcome. Please open an issue or pull request with a clear description of the proposed change and the devices or build configurations tested.

## License

The original source code and original project materials in this repository that are owned by, or are authorized for licensing by, the copyright holder are released under the **MIT License**. See the [LICENSE](LICENSE) file.

The MIT License does **not** relicense third-party components or materials. Bundled fonts, external libraries, and any third-party models, images, audio, or other assets remain subject to their respective owners' licenses and terms. Check the applicable terms before reusing those materials. No trademark rights are granted to use the GLOW RUN name, logo, or other branding.

