# LarpTubeCivilization

Paper **1.21.1+** Minecraft plugin for a 100-Player Civilization Event.

## Features
- **Factions** (`Ice`, `Sun`, `Nature`) with custom colors, symbols, tab/chat prefixes, and auto-balance on join
- **Live Scoreboard & BossBar** with separate **Phase** and **Grace Period** timers
- **Phase Queue** to create, delete, jump to, or queue custom phases in-game
- **Territory Borders** (per-faction Minecraft WorldBorders) that can auto-drop when Grace ends
- **Spawn Area Selection** via wooden axe wand (`/faction wand`), `pos1`/`pos2`, or radius
- **Faction Leader Role** (+10 extra hearts, 3D gold crown particles, `★` badge — no wallhack glow)
- **Airdrops** (up to 50 configurable per faction, dropped 100–200 blocks away or between teammates)
- **One Life Mode** (death kick + rejoin lock until disabled or revived)
- **Mob Spawner Toggle** (`/event spawners on|off`)
- **Faction Chat** (`/fchat` and `/global`)

## Commands
- `/event`: `start`, `pause`, `resume`, `next`, `stop`, `grace`, `phase`, `queue`, `airdrop`, `spawners`, `lock`, `borders`, `bossbar`, `onelife`, `revive`, `reload`
- `/faction`: `list`, `assign`, `balance`, `friendlyfire`, `setleader`, `removeleader`, `seticon`, `wand`, `setspawn`, `setborder`, `tp`, `tphere`, `tpall`
- **All players:** `/fchat [message]`, `/global`

## Build
Requires **Java 21** and **Maven**:
```bash
mvn clean package
```
Output JAR: `target/LarpTubeCivilization-1.0.0.jar`
