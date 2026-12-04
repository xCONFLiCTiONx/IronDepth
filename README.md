# IronDepth (`xFalloutBunker`)

**IronDepth** is an original Android subterranean bunker builder and survival simulation game built natively in **Kotlin + Jetpack Compose** with a custom 60fps hardware-accelerated 2.5D cutaway renderer, original painted room & character artwork, and zero microtransactions or telemetry.

## Features

- **2.5D Subterranean Cutaway & Custom Art**
  - Original painted 2.5D room interiors (*Blast Gate, Turbine Bay, Hydro-Purifier, Aero-Farm, Bunk Quarters, Med-Bay, Isotope Lab, Forge Workshop, Comms Array, Atmo-Scrubber, Cargo Vault, Geo-Reactor*) and scorched canyon wasteland backdrop with dynamic weather (*Amber Dusk, Ash Drift, Rad Squall, Starlight*).
  - Full-body painted character sprites with directional movement, walk animations, ground shadows, leadership rank insignia, and elevator transit between floors.
  - Responsive tactical HUD designed for `384 × 832` portrait and `832 × 384` landscape displays.

- **Core Survival Economy & Expansion**
  - Balance **Power (kW)**, **Water (L)**, **Food (Rations)**, and **Oxygen (O₂)** alongside **Scrap**, **Alloy**, **Tech-Parts**, **Med-Gel**, and **Rad-Flush**.
  - Build up to 9 subterranean floors deep, excavate mineral bedrock, upgrade rooms (Levels 1–3), and automatically **merge up to 3 adjacent matching rooms** into high-output mega-modules.

- **Citadel Command Hierarchy & Self-Sustaining Operations**
  - Appoint a **Director (Boss)**, **Deputy Director (Assistant)**, and **5 Department Chiefs** (*Energy, Hydro, Aero-Farms, Atmo & Medical, Defense & Forge*).
  - With **Autonomous Operations** enabled, your leadership chain automatically harvests production, admits wanderers into open stations, heals injured crew, claims level-ups, and repairs damaged rooms.

- **Tactical Defense & All-Hands Emergency Response**
  - Random threats (*Thermal Fires, Tunnel Crawlers, Surface Raiders, Arc Surges*) enforce a minimum **5-minute real-time randomized cooldown** between incidents.
  - When an incident occurs, **all available crew automatically respond** and split evenly across multiple endangered rooms, then return to their stations once secured.
  - Rooms track **Structural Integrity** and auto-repair for free over time (or can be repaired instantly with Scrap).

- **`V.A.L.O.R.S` Crew Progression, Crafting & Wasteland Expeditions**
  - 6-stat system (**V**itality, **A**gility, **L**ogic, **O**ptics, **R**esolve, **S**avvy), one-tap **Level Up All** & **Heal All** in the Crew Manager, weapon/outfit equipping, Forge crafting, permanent Tech Directives, rotating objectives, and free 4-card Supply Crates.
  - Dispatch scouts into the Wasteland with live encounter logs to recover Scrap, Alloy, Tech-Parts, and rare gear.

- **Offline Progression (Zero Background Drain)**
  - No background services or battery drain — closing the app pauses cleanly and calculates capped offline progression from elapsed timestamps when you return, with optional away-only auto-accept and auto-collect toggles in Settings.

## Controls

| Gesture / Action | Effect |
| --- | --- |
| **Drag background** | Pan around the subterranean bunker |
| **Pinch** | Zoom in / out smoothly |
| **Hold survivor (~180ms) & drag** | Reassign survivor to another room, or drag left into the Wasteland to explore |
| **Tap survivor** | Claim pending level-up or open that survivor in the Crew Manager |
| **Tap room** | Harvest ready production badge or open the Room Inspector (Rush, Repair, Upgrade, Assign, Demolish) |
| **Tap wanderer at Blast Gate** | Admit into the bunker |
| **Tap bedrock boulder** | Excavate tile for Scrap |

## Architecture

- **Language & UI**: Kotlin, Jetpack Compose (Material 3), hardware-accelerated Compose `Canvas`
- **Package**: `com.xfalloutbunker.irondepth`
- **Minimum / Target SDK**: Android 8.0 (API 26) / Android 15 (API 35)
- **Persistence**: Atomic local JSON save via `kotlinx.serialization` ([SaveManager.kt](app/src/main/java/com/xfalloutbunker/irondepth/data/SaveManager.kt))
- **Audio**: Procedural synthesized SFX via Android `AudioTrack` ([SoundEngine.kt](app/src/main/java/com/xfalloutbunker/irondepth/engine/SoundEngine.kt))

```text
app/src/main/java/com/xfalloutbunker/irondepth/
├── MainActivity.kt               # Edge-to-edge activity, lifecycle save/resume
├── GameScreen.kt                 # Root screen, 60fps simulation loop & modal routing
├── data/
│   ├── GameModels.kt             # Rooms, Survivors, Hierarchy, Gear, Expeditions, BunkerState
│   ├── GameCatalog.kt            # Room catalog, recipes, tech tree, starter bunker
│   └── SaveManager.kt            # Atomic JSON persistence & timestamp offline progression
├── engine/
│   ├── BunkerEngine.kt           # Real-time economy, pathfinding, leadership, combat, crafting
│   └── SoundEngine.kt            # Procedural synth SFX
└── ui/
    ├── theme/Theme.kt            # Dark Gray + Warm Amber-Orange design system
    ├── renderer/                 # BunkerAssetCache + 60fps 2.5D BunkerCanvas
    ├── hud/                      # TopResourceHud & BottomActionDock
    └── panels/                   # Build, Command Hierarchy, Crew Manager, Room Inspector, Wasteland, Forge/Tech, Missions/Crates, Settings
```

## Building & Installing

Requires **JDK 17+** (or Android Studio JBR) and **Android SDK** (API 35) configured in `local.properties` (gitignored).

Build the Release APK (default configuration):

```powershell
.\.build.ps1
```

Build, install, and launch directly on a connected Android device/emulator via `adb`:

```powershell
.\.build.ps1 -Run
```

Optional flags:
- `-Configuration Release | Debug` (defaults to `Release`)
- `-Install` — installs the built APK with `adb install -r`
- `-Launch` — launches `com.xfalloutbunker.irondepth/.MainActivity`
- `-Run` — shorthand for `-Install -Launch`
- `-Device <serial>` — target a specific `adb` device serial

Output APK: `app\build\outputs\apk\release\app-release.apk`

## Privacy

IronDepth runs 100% offline with zero accounts, zero analytics, zero telemetry, and zero external network calls. All save data stays locally on your device.
