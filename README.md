<p align="center">
  <img src="assets/ReadmeAnimation.gif" alt="Dungeonbound Battle Animation" width="600" />
</p>

# ⚔️ Dungeonbound: The Filipino Labyrinth

> *Explore the maze. Fight the creatures of Philippine folklore. Learn their stories.*

**🎮 Genre:** Dungeon crawler &nbsp;|&nbsp; **💻 Built with:** Java (libGDX) &nbsp;|&nbsp; **👤 Mode:** Single-player, offline\
**📚 Course:** OOP 101 &nbsp;|&nbsp; **👥 Team:** NPC (Team 4, CS-2103)

---

## About

**Dungeonbound** is a single-player Java dungeon crawler built with **libGDX**. Players explore a five-stage dungeon, battle creatures inspired by Philippine folklore, unlock entries in the in-game Bestiary/Wiki, and survive returning reinforcements from earlier stages.

There are plenty of dungeon and fantasy games, but few are built around Filipino culture and mythology. This project aims to be both a fun challenge and a way to introduce Filipino mythical creatures to players.

---

## Who It's For

- **Casual gamers & fantasy fans** — A five-stage dungeon adventure with exploration, real-time combat, animated doors, and escalating enemy encounters.
- **Students & cultural enthusiasts** — An in-game Bestiary/Wiki and lore pages in English and Tagalog that introduce Filipino mythical creatures.

---

## Features

**🌐 Language Selection & Accounts** Choose between **Tagalog** and **English**, and log in or sign up so your Bestiary/Wiki unlocks and settings are saved per user.

**🗺️ Folklore Dungeon** A tutorial encounter introduces the **Tiyanak**. The main dungeon then progresses through four boss chambers with wall/floor collision, floor traps, and interactive animated doors:

1. **Aswang** — first chamber
2. **Manananggal** — upper hall
3. **Kapre** — large lower chamber
4. **Tikbalang** — final chamber

**👹 Folklore Enemies & Reinforcements** Each creature has its own walk, attack, and death animations, plus an alert warning window (`!`) before chasing and attacking. Defeated enemies in earlier stages return as hostile reinforcements in later chambers.

**📖 Game Wiki (Bestiary)** Defeating a creature unlocks its card in the Bestiary so you can read its lore and stats.

| Card | Creature |
| --- | --- |
| 001 | Tiyanak |
| 002 | Berberoka |
| 003 | Balbal |
| 004 | Amalanhig |
| 005 | Aswang |
| 006 | Manananggal |
| 007 | Kapre |
| 008 | Tikbalang |

> The numbers are printed on the card art, so the Bestiary follows the printed order.

**🖼️ Bestiary Atlas** Editable card and animation art is stored in `assets/wiki-src/`. The runtime loads the packed atlas under `assets/wiki/` (`wiki.atlas` and associated pages).

---

## How the Game Flows

```
Language Select / Title Screen
      │
      ▼
Start Menu (Play / Wiki / Settings / Exit)
      │
      ▼
Loading Screen ──► Tutorial (Tiyanak) ──► Main Dungeon (Aswang …)
      │
      ▼
Battle Enemies ──► Unlock Wiki Entries ──► Open Doors (E)
      │
      ▼
Clear Stage ──► Next Chamber (+ returning reinforcements)
      │
      ▼
All Bosses Cleared?
   │              │
  lose           win
   │              │
   ▼              ▼
Game Over (R)   Dungeon Cleared (R)
```

---

## 🚀 How to Run the Game

### System Requirements

- **Java Development Kit (JDK):** Version 17 or higher (Java 21/26 supported)
- **Operating System:** Windows, macOS, or Linux

### Quick Start

Clone the repository and run the desktop application using the included Gradle wrapper:

```bash
# 1. Clone the repository
git clone [https://github.com/neonekiii/OOP101-FinalProject-CS2103-Team04.git](https://github.com/neonekiii/OOP101-FinalProject-CS2103-Team04.git)
cd OOP101-FinalProject-CS2103-Team04

# 2. Run the game
# On Windows (PowerShell / Command Prompt):
.\gradlew.bat :lwjgl3:run

# On macOS / Linux:
./gradlew :lwjgl3:run
```

### Controls (Mga Kontrol sa Laro)

| Action | Keyboard | Mouse |
| --- | --- | --- |
| **Movement (Galaw)** | `W`, `A`, `S`, `D` or `Arrow Keys` | — |
| **Attack (Atake)** | `SPACE` (Sword swing) | — |
| **Open Door (Buksan ang Pinto)** | `E` | — |
| **Zoom In / Out** | `+` / `-` | Mouse Wheel |
| **Pause / Menu** | `ESC` | In-game buttons |
| **Restart (after Win / Game Over)** | `R` | — |
| **Fullscreen Toggle** | `F11` | Settings menu |

---

## Project Structure

```
OOP101-FinalProject-CS2103-Team04/
├── assets/
│   ├── audio/              # BGM, SFX, ambience
│   ├── fonts/              # Shared .ttf fonts
│   ├── map/                # Active tilemap (map.json, tiles, DoorAnimation)
│   ├── player/             # Player walk/sword strips + portrait
│   ├── enemies/            # Boss atlas + small/
│   ├── items/              # Consumables and weapons
│   ├── projectiles/        # fireball.png, etc.
│   ├── ui/                 # Menus, frames, story/, hud/
│   ├── title/              # Title-screen art
│   ├── wiki/               # Packed bestiary atlas (runtime)
│   ├── wiki-src/           # Editable bestiary card and animation art
│   └── _legacy/            # Old map.png / map_walkable (not used by active map)
├── core/src/main/java/com/dungeonbound/game/
│   ├── DungeonBound.java   # Application entry point
│   ├── assets/             # Shared asset loading and disposal
│   ├── screens/            # Menu, loading, gameplay, pause, and wiki screens
│   ├── entities/           # Player, projectiles, and enemy types
│   ├── ai/                 # Enemy behavior and movement patterns
│   ├── world/              # Map, doors, collision, and stage configuration
│   ├── ui/                 # HUD, inventory, controls, and interface components
│   ├── story/              # Dialogue, quests, tutorial, and bestiary progress
│   └── audio/              # Music and sound management
├── lwjgl3/                 # Desktop launcher
├── gradle/
├── build.gradle
├── settings.gradle
├── gradle.properties
├── ReadmeAnimation.gif
└── README.md
```

---

## OOP Concepts

| Concept | Where it applies |
| --- | --- |
| **Classes & Objects** | Core types such as `DungeonBound`, `GameScreen`, `Player`, `WikiCreature`, `AudioManager`, and `Ui`, along with runtime enemy, door, and tile instances. |
| **Encapsulation** | Player health, enemy stats, cooldowns, user preferences, and wiki unlock progress are accessed through dedicated methods rather than exposed fields. |
| **Inheritance & Polymorphism** | Screens implement the libGDX `Screen` interface or extend `ScreenAdapter` (`TitleScreen`, `StartMenuScreen`, `LoadingScreen`, `GameScreen`, `PauseMenuScreen`, `WikiMenuScreen`). Shared enemy behavior is expressed through `Enemy` and `RenderableActor`. |
| **Abstraction** | `AudioManager`, `Ui`, `GameAssets`, `DungeonMap`, `CollisionSystem`, and `StageConfig` present higher-level APIs over resource loading, collision, and stage setup. |
| **Separation of Concerns** | Source code is organized into packages by responsibility: `screens`, `entities`, `ai`, `world`, `ui`, `story`, `audio`, and `assets`. |
| **Exception Handling** | Missing or invalid resources, preference parsing failures, and errors during screen transitions are handled without terminating the application unexpectedly. |
| **Collections** | Lists, maps, and sets store map layers, tiles, doors, active enemies, reinforcements, and cached animations. |

---
## 🎬 Monster Showcase

Meet the mythical creatures featured in Dungeonbound! Each monster has its own 5-second animated video showcasing creatures inspired by Philippine folklore.

\<table>   \<tr>     \<td align="center">       \<b>001 – Balbal\</b>\<br>       \<video src="assets/monsters/1_balbal.mp4" width="100%" autoplay loop muted playsinline>\</video>     \</td>     \<td align="center">       \<b>002 – Berberoka\</b>\<br>       \<video src="assets/monsters/2_berberoka.mp4" width="100%" autoplay loop muted playsinline>\</video>     \</td>     \<td align="center">       \<b>003 – Amalanhig\</b>\<br>       \<video src="assets/monsters/3_amalanhig.mp4" width="100%" autoplay loop muted playsinline>\</video>     \</td>     \<td align="center">       \<b>004 – Aswang\</b>\<br>       \<video src="assets/monsters/4_aswang.mp4" width="100%" autoplay loop muted playsinline>\</video>     \</td>   \</tr>   \<tr>     \<td align="center">       \<b>005 – Manananggal\</b>\<br>       \<video src="assets/monsters/5_manananggal.mp4" width="100%" autoplay loop muted playsinline>\</video>     \</td>     \<td align="center">       \<b>006 – Kapre\</b>\<br>       \<video src="assets/monsters/6_kapre.mp4" width="100%" autoplay loop muted playsinline>\</video>     \</td>     \<td align="center">       \<b>007 – Tikbalang\</b>\<br>       \<video src="assets/monsters/7_tikbalang.mp4" width="100%" autoplay loop muted playsinline>\</video>     \</td>     \<td align="center">       \<b>008 – Additional Monster\</b>\<br>       \<video src="assets/monsters/8_additional_monster.mp4" width="100%" autoplay loop muted playsinline>\</video>     \</td>   \</tr> \</table>

---

## Team NPC

| Photo | Member | Role |
| :---: | --- | --- |
| <img src="assets/Charmaine.jpe" width="120" alt="Charmaine T. Argona" /> | **Charmaine T. Argona** ([@eniaxen](https://github.com/eniaxen)) | Character Designer, Repository Manager, Programmer, Documentor |
| <img src="assets/Dhymple.jpe" width="120" alt="Dhymple Norshe F. Carandang" /> | **Dhymple Norshe F. Carandang** ([@ajax1114](https://github.com/ajax1114)) | Enemy Designer, 2D Background Artist, Programmer, Documentor |
| <img src="assets/Phoebe.jpe" width="120" alt="Phoebe Leonides M. Dolor" /> | **Phoebe Leonides M. Dolor** ([@neonekiii](https://github.com/neonekiii)) | GUI & Item Designer, Programmer, Documentor |

---

## 🛡️ Intellectual Property & Assets Notice

All original pixel art, character animations, folklore monster cards, UI layouts, and audio design in this repository were created specifically for **DungeonBound** (OOP101 Final Project, CS2103 Team 04).

- **GUI, Item Designs, Wiki Cards & Sound Effects:** Created and owned by **Phoebe Leonides M. Dolor** ([@neonekiii](https://github.com/neonekiii)).
- **Character Designs:** Created and owned by **Charmaine T. Argona** ([@eniaxen](https://github.com/eniaxen)).
- **Enemy Designs & 2D Backgrounds:** Created and owned by **Dhymple Norshe F. Carandang** ([@ajax1114](https://github.com/ajax1114)).

> **Notice:** All rights reserved. Unauthorized reproduction, extraction, redistribution, or reuse of these creative assets in other academic submissions or third-party projects without explicit permission from the authors is strictly prohibited.
