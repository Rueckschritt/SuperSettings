# SuperSettings

*[Deutsche Version weiter unten](#deutsch)*

Fine-tune your Minecraft world from an in-game menu: mob spawning, monsters, players, time and weather. Pick a difficulty mode or change every slider yourself. Settings are saved per world.

Fabric mod for Minecraft **26.2, 26.3 and 26.4**. Work in progress (stage 1 of 3).

## Features

- **Modes:** Super Easy, Easy, Normal (plain Minecraft), Hard, Super Hard, Chaos. Change anything and the mode becomes "Custom".
- **Your own presets:** save, load and delete. They are JSON files in `config/supersettings/presets`.
- **Monsters & Animals:** mob caps, limits per chunk, every naturally spawning mob on/off and 0–500 %, monster health, damage and speed, creeper explosions (normal / no block damage / off), endermen, monsters by day.
- **Player:** maximum hearts, hunger, regeneration, keep inventory, XP multiplier, respawn protection, fall, fire, drowning and freeze damage.
- **World & Time:** length of day and night, stop time, weather, random tick speed, fire spread, mob griefing.
- **Create New World:** the most important settings (mode, hearts, keep inventory, monsters, day length) are right on the first page; *More settings…* opens the full menu. Everything applies from the moment the world is generated. *Re-Create* copies the settings of the old world.
- Search, explanations for every setting, changed values in gold, one-click reset.

## Usage

Press **J** (configurable), use the button in the pause menu or type `/supersettings`. With [Mod Menu](https://modrinth.com/mod/modmenu) (optional) there is also a button in the mod list.

| Command | |
|---|---|
| `/supersettings` | open the menu |
| `/supersettings get <name>` | show a value |
| `/supersettings set <name> <value>` | change a value, e.g. `set mob.creeper 0` |
| `/supersettings preset <name>` | apply a mode or your own preset |
| `/supersettings savepreset <name>`, `deletepreset <name>` | manage your own presets |
| `/supersettings reset [name]` | back to default |

Only the host or operators can change settings. Everybody else can look at them.

## Installation

Install [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api), then put the jar for your Minecraft version into the `mods` folder. In multiplayer, the server **and** all players need the same version. If versions do not match, you get a clear message and the menu stays closed.

## Good to know

- Game rules such as "keep inventory" are the normal Minecraft game rules. `/gamerule` and the menu always show the same value.
- The mob cap works like in Minecraft: groups can exceed it slightly, and it scales with the number of loaded chunks.
- Minecraft limits health to 1024 points per mob. Monster speed does not affect the ender dragon, ghasts and phantoms.
- **Before removing the mod**, run `/supersettings reset` once. Otherwise changed game rules, hearts, monster health and the length of the day stay in the world.

## Building

```
./gradlew build -Pmc=26.3             # or 26.2, 26.4
./gradlew runGameTest -Pmc=26.3       # server tests
./gradlew runClientGameTest -Pmc=26.3 # real client with screenshots (-Pmodmenu: with Mod Menu)
```

Requires JDK 25. License: [MIT](LICENSE).

---

## Deutsch

Stell deine Minecraft-Welt in einem Menü im Spiel ein: Spawnen, Monster, Spieler, Zeit und Wetter. Wähl einen Schwierigkeits-Modus oder stell jeden Regler selbst ein. Die Einstellungen werden pro Welt gespeichert.

Fabric-Mod für Minecraft **26.2, 26.3 und 26.4**. Noch in Arbeit (Etappe 1 von 3).

### Funktionen

- **Modi:** Super Easy, Easy, Normal (Minecraft wie immer), Hard, Super Hard, Chaos. Sobald du etwas änderst, heißt der Modus „Custom“.
- **Eigene Presets:** speichern, laden, löschen. Sie liegen als JSON-Dateien in `config/supersettings/presets`.
- **Monster & Tiere:** Spawn-Caps, Grenzen pro Chunk, jeder natürlich spawnende Mob an/aus und 0–500 %, Leben, Schaden und Tempo der Monster, Creeper-Explosionen (normal / kein Blockschaden / aus), Endermen, Monster am Tag.
- **Spieler:** maximale Herzen, Hunger, Regeneration, Inventar behalten, XP-Multiplikator, Respawn-Schutz, Fall-, Feuer-, Ertrinkungs- und Frostschaden.
- **Welt & Zeit:** Länge von Tag und Nacht, Zeit anhalten, Wetter, Random-Tick-Speed, Feuerausbreitung, Mob-Griefing.
- **Neue Welt erstellen:** Die wichtigsten Einstellungen (Modus, Herzen, Inventar behalten, Monster, Tageslänge) stehen direkt auf der ersten Seite; *Mehr Einstellungen…* öffnet das ganze Menü. Alles gilt schon beim Erzeugen der Welt. *Neu erstellen* übernimmt die Einstellungen der alten Welt.
- Suche, Erklärung zu jeder Einstellung, geänderte Werte in Gold, Zurücksetzen mit einem Klick.

### Bedienung

Taste **J** (änderbar), Knopf im Pausenmenü oder `/supersettings`. Mit [Mod Menu](https://modrinth.com/mod/modmenu) (freiwillig) gibt es auch einen Knopf in der Mod-Liste. Die Befehle stehen oben in der Tabelle.

Ändern dürfen nur Host und OPs, ansehen dürfen alle.

### Installation

[Fabric Loader](https://fabricmc.net/use/) und [Fabric API](https://modrinth.com/mod/fabric-api) installieren, dann die Jar für deine Minecraft-Version in den Ordner `mods` legen. Im Mehrspieler brauchen der Server **und** alle Spieler dieselbe Version. Passen die Versionen nicht zusammen, kommt eine klare Meldung und das Menü bleibt zu.

### Gut zu wissen

- Spielregeln wie „Inventar behalten“ sind die normalen Minecraft-Spielregeln. `/gamerule` und das Menü zeigen immer denselben Wert.
- Der Spawn-Cap arbeitet wie in Minecraft: Gruppen können ihn leicht überschreiten, und er richtet sich nach der Zahl der geladenen Chunks.
- Minecraft erlaubt höchstens 1024 Lebenspunkte pro Mob. Das Monster-Tempo wirkt nicht auf Enderdrache, Ghasts und Phantome.
- **Bevor du die Mod entfernst**, einmal `/supersettings reset` eingeben. Sonst bleiben geänderte Spielregeln, Herzen, Monster-Leben und die Tageslänge in der Welt.
