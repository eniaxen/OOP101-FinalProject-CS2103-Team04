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
🎬 App Preview

<a href="https://www.youtube.com/watch?v=QGUouiCEbAc">
<img src="https://img.youtube.com/vi/QGUouiCEbAc/maxresdefault.jpg"
alt="App Preview Video"
width="100%">
</a>

Click the preview to watch the video.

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
│   ├── items/              # Item icons (foods, potions, weapons)
│   │   └── consumables/    # Eat/drink animation strips + timing.txt
│   ├── projectiles/        # fireball.png, etc.
│   ├── ui/                 # Menus, frames, story/, hud/
│   ├── title/              # Title-screen art
│   ├── wiki/               # Packed bestiary atlas (runtime)
│   ├── wiki-src/           # Editable bestiary card and animation art
│   └── _legacy/            # Old map.png / map_walkable (not used by active map)
│
├── core/src/main/java/com/dungeonbound/game/
│   ├── DungeonBound.java   # Application entry point
│   ├── assets/             # Shared asset loading and disposal
│   ├── screens/            # Menu, loading, gameplay, pause, and wiki screens
│   ├── entities/           # Player, projectiles, and enemy types
│   ├── ai/                 # Enemy behavior and movement patterns
│   ├── world/              # Map, doors, collision, and stage configuration
│   ├── ui/                 # Inventory, QuestPanel, ShopView, PlayerHud, controls
│   ├── story/              # QuestState, StoryDirector, StoryIcons, dialogue, tutorial
│   └── audio/              # Music and sound management
│
├── lwjgl3/                 # Desktop launcher
├── gradle/
├── build.gradle
├── settings.gradle
├── gradle.properties
├── ReadmeAnimation.gif
└── README.md

```

## UML / Architecture Diagram

This architecture diagram was generated from [GitDiagram](https://gitdiagram.com/eniaxen/oop101-finalproject-cs2103-team04) for the **Dungeonbound** repository (`OOP101-FinalProject-CS2103-Team04`), illustrating the relationships across the launcher, screens, gameplay entities, persistence, story/bestiary, and UI modules[cite: 3].

<details open>
  <summary>View the UML / Architecture Diagram</summary>
  <p align="center">
    <img src="UML DIAGRAM/diagram.png" alt="Dungeonbound UML and Architecture Diagram" width="750" />
  </p>
</details>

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

Meet the mythical creatures featured in Dungeonbound! Each monster has its own animated preview showcasing creatures inspired by Philippine folklore.

<table>
  <tr>
    <td align="center"><b>001 – Tiyanak</b><br><img src="assets/monster_gifs/monster_gifs/8_additional_monster.gif" width="180"></td>
    <td align="center"><b>002 – Amalanhig</b><br><img src="assets/monster_gifs/monster_gifs/Amalanhig_Reference_Style.gif" width="180"></td>
    <td align="center"><b>003 – Balbal</b><br><img src="assets/monster_gifs/monster_gifs/1_balbal.gif" width="180"></td>
    <td align="center"><b>004 – Berberoka</b><br><img src="assets/monster_gifs/monster_gifs/Berberoka_Reference_Style.gif" width="180"></td>
  </tr>
  <tr>
    <td align="center"><b>005 – Aswang</b><br><img src="assets/monster_gifs/monster_gifs/4_aswang.gif" width="180"></td>
    <td align="center"><b>006 – Manananggal</b><br><img src="assets/monster_gifs/monster_gifs/5_manananggal.gif" width="180"></td>
    <td align="center"><b>007 – Kapre</b><br><img src="assets/monster_gifs/monster_gifs/6_kapre.gif" width="180"></td>
    <td align="center"><b>008 – Tikbalang</b><br><img src="assets/monster_gifs/monster_gifs/7_tikbalang.gif" width="180"></td>
  </tr>
</table>

<hr />

<h2>📸 Sample Screenshots and Highlights</h2>

<p>Captured from the desktop build of Dungeonbound.</p>

<div align="center">
  <h3>Start</h3>
  <p>Click start before entering the labyrinth.</p>
  <p align="center">
    <img src="assets/For Readme/58c4017f-a496-43b4-84db-a484ecfca143.jpg" alt="Language Selection Screen" width="600" />
  </p>

  <h3>Account Login &amp; Sign Up</h3>
  <p>Log in or create an account to save your Bestiary unlocks and personal settings.</p>
  <p align="center">
    <img src="assets/For Readme/d37d561c-cd30-492a-91b6-b6b386da23f8.jpg" alt="Account Login Screen" width="600" />
  </p>

  <h3>Title &amp; Start Menu</h3>
  <p>Start your adventure, browse the Bestiary Wiki, adjust settings, or exit the game.</p>
  <p align="center">
    <img src="assets/For Readme/31b20acb-ff7f-462b-8733-0d5362d2891f.jpg" alt="Title and Start Menu" width="600" />
  </p>

  <h3>Tutorial &amp; Loading Screen</h3>
  <p>Transition screen displayed while loading dungeon maps, creatures, and audio assets.</p>
  <p align="center">
    <img src="assets/For Readme/1a8049e8-36bf-4d43-abdc-7af585845f45.jpg" alt="Tutorial and Story Dialogue" width="600" />
  </p>

  <h3>Dungeon Exploration &amp; Boss Defeat — Manananggal Card Unlock</h3>
  <p>Defeating the Manananggal reveals and unlocks its official folklore card, adding the creature to your Bestiary.</p>
  <p align="center">
    <img src="assets/For Readme/459b2669-0822-4946-bcf7-4970884c6a5f.jpg" alt="Dungeon Exploration and Combat" width="600" />
  </p>

  <h3>Wiki Menu (Bestiary)</h3>
  <p>Browse unlocked Philippine folklore creature cards to read their stories, origins.</p>
  <p align="center">
    <img src="assets/For Readme/393e6095-d833-47ab-a3b1-3f9f50c11033.jpg" alt="Boss Chamber Encounter" width="600" />
    <img src="assets/For Readme/a28cbe74-2a32-4755-ae50-b68623c74e87.jpg" alt="In-Game Bestiary Wiki" width="600" />
     <img src="assets/For Readme/6b172ed4-e616-41b7-8579-c847c5195d42.jpg" alt="Settings and Controls" width="600" />
  </p>

</div>

## Team NPC

| Photo | Member | Role |
| :---: | --- | --- |
| <img src="assets/Charmaine.jpe" width="120" alt="Charmaine T. Argona" /> | **Charmaine T. Argona** ([@eniaxen](https://github.com/eniaxen)) | Character Designer, Repository Manager, Programmer, Documentor |
| <img src="assets/Dhymple.jpe" width="120" alt="Dhymple Norshe F. Carandang" /> | **Dhymple Norshe F. Carandang** ([@ajax1114](https://github.com/ajax1114)) | Enemy Designer, 2D Background Artist, Programmer, Documentor |
| <img src="assets/Phoebe.jpe" width="120" alt="Phoebe Leonides M. Dolor" /> | **Phoebe Leonides M. Dolor** ([@neonekiii](https://github.com/neonekiii)) | GUI & Item Designer, Programmer, Documentor |

---

<h2>🙏 Acknowledgments</h2>

<p>We would like to express our sincere gratitude to the following people and tools that made <strong>Dungeonbound: The Filipino Labyrinth</strong> possible:</p>

<ul>
  <li><strong>Ma'am Fatima</strong> — Our OOP 101 instructor, for her continuous guidance, patience, feedback, and encouragement throughout the development of this final project.</li>
  <li><strong>AI Development Assistants (ChatGPT &amp; Claude)</strong> — Used as supplementary tools for debugging, code refactoring, architectural brainstorming, and documentation refinement during development.</li>
  <li><strong>libGDX Framework</strong> — For providing the open-source Java game development framework powering the game.</li>
</ul>

<hr />

<h2>📚 References</h2>

<p>The creature lore, descriptions, and cultural context featured in the in-game Bestiary/Wiki were researched using the following Philippine folklore sources:</p>

<ul>
  <li><strong>The Aswang Project — Tiyanak:</strong> <a href="https://www.aswangproject.com/tiyanak/">https://www.aswangproject.com/tiyanak/</a></li>
  <li><strong>The Aswang Project — Aswang:</strong> <a href="https://www.aswangproject.com/the-aswang-complex/">https://www.aswangproject.com/the-aswang-complex/</a></li>
  <li><strong>The Aswang Project — Manananggal:</strong> <a href="https://www.aswangproject.com/manananggal-wakwak/">https://www.aswangproject.com/manananggal-wakwak/</a></li>
  <li><strong>The Aswang Project — Kapre:</strong> <a href="https://www.aswangproject.com/kapre/">https://www.aswangproject.com/kapre/</a></li>
  <li><strong>The Aswang Project — Tikbalang:</strong> <a href="https://www.aswangproject.com/tikbalang/">https://www.aswangproject.com/tikbalang/</a></li>
  <li><strong>The Aswang Project — Balbal:</strong> <a href="https://www.aswangproject.com/philippine-ghouls/">https://www.aswangproject.com/philippine-ghouls/</a></li>
  <li><strong>The Aswang Project — Amalanhig:</strong> <a href="https://www.aswangproject.com/maranhig/">https://www.aswangproject.com/maranhig/</a></li>
  <li><strong>The Aswang Project — Philippine Mythology Reference:</strong> <a href="https://www.aswangproject.com/philippine-mythology-deities-creatures-heroes/">https://www.aswangproject.com/philippine-mythology-deities-creatures-heroes/</a></li>
  <li><strong>The Aswang Project — Creatures &amp; Spirits:</strong> <a href="https://www.aswangproject.com/creatures/">https://www.aswangproject.com/creatures/</a></li>
  <li><strong>Berberoka — Wikipedia:</strong> <a href="https://en.wikipedia.org/wiki/Berberoka">https://en.wikipedia.org/wiki/Berberoka</a></li>
  <li><strong>Berberoka — Old Belief:</strong> <a href="https://oldbelief.com/filipino/berberoka/">https://oldbelief.com/filipino/berberoka/</a></li>
  <li><strong>Berberoka — Mythlok:</strong> <a href="https://mythlok.com/beings/berberoka/">https://mythlok.com/beings/berberoka/</a></li>
  <li><strong>Berberoka — Filipino Folklore Source (FilipiKnow):</strong> <a href="https://filipiknow.net/top-10-terrifying-philippine-mythical-creatures/">https://filipiknow.net/top-10-terrifying-philippine-mythical-creatures/</a></li>
</ul>

## 🛡️ Intellectual Property & Assets Notice

All original pixel art, character animations, folklore monster cards, UI layouts, and audio design in this repository were created specifically for **DungeonBound** (OOP101 Final Project, CS2103 Team 04).

- **GUI, Item Designs, Wiki Cards & Sound Effects:** Created and owned by **Phoebe Leonides M. Dolor** ([@neonekiii](https://github.com/neonekiii)).
- **Character Designs:** Created and owned by **Charmaine T. Argona** ([@eniaxen](https://github.com/eniaxen)).
- **Enemy Designs & 2D Backgrounds:** Created and owned by **Dhymple Norshe F. Carandang** ([@ajax1114](https://github.com/ajax1114)).

> **Notice:** All rights reserved. Unauthorized reproduction, extraction, redistribution, or reuse of these creative assets in other academic submissions or third-party projects without explicit permission from the authors is strictly prohibited.
