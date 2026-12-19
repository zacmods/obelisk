# Laser Obelisk (Fabric, Minecraft 26.4)

By **ZacMods**

A two-block-tall laser obelisk. Put it where you're building and it keeps the area clear:

1. Every quarter second it looks for the nearest hostile mob within **24 blocks** that it can actually see.
2. It **charges for 1 second**: the crystal glows and crackles, and you hear a rising whine.
3. It **fires a red laser** (a particle beam with a white-hot core) that does 100 damage. That's enough to one-shot every normal hostile mob.
4. It cools down for 1.5 seconds and then picks its next target.

It never targets players, pets or passive mobs, and by default it spares mobs with a name tag. The laser goes through glass, so it can defend a base from behind windows. Walls and terrain block it.

**To switch it off,** give it a redstone signal (a lever on or next to it). Turn the signal off and it powers back up.

### Recipe

```
 . D .      D = Diamond
 O R O      R = Block of Redstone
 O O O      O = Obsidian
```

Mine it with an iron pickaxe or better. It's as blast-proof as obsidian, so creepers can't knock it over, and pistons can't move it.

### Settings

On first launch the mod creates `config/laser_obelisk.json`. Edit it and restart:

| Setting | Default | What it does |
|---|---|---|
| `range` | 24.0 | Targeting radius in blocks (max 64) |
| `damage` | 100.0 | Damage per shot. It ignores armor. |
| `chargeTicks` | 20 | Charge-up time (20 ticks = 1 second) |
| `cooldownTicks` | 30 | Pause after each shot |
| `scanIntervalTicks` | 5 | How often an idle obelisk looks for targets |
| `spareNamedMobs` | true | Leave name-tagged mobs alone |
| `shootThroughGlass` | true | Laser passes through glass and see-through blocks |
| `ignoredMobs` | [] | e.g. `["minecraft:enderman"]` |
| `extraTargets` | [] | Non-hostile mobs to shoot anyway, e.g. `["minecraft:wolf"]` |

Mobs the obelisk kills drop their normal loot but no XP. Like vanilla, rare "killed by player" drops and XP only come from player kills.

---

## Building the .jar

The mod has to be compiled once to produce the `.jar` file that Modrinth and the Modrinth App use. There are two ways.

### Option A: let GitHub build it (no software to install)

1. Create a new repository on GitHub and upload everything in this folder, including the hidden `.github` folder.
2. Open the repository's **Actions** tab. The "build" workflow runs automatically. If it doesn't, click **Run workflow**.
3. When it finishes (green check), open the run and download the **laser-obelisk-jar** artifact. Inside is `laser-obelisk-1.0.0+26.4.jar`.

### Option B: build on your computer

1. Install **Java 25** (JDK). For example, the Microsoft Build of OpenJDK 25 or Eclipse Temurin 25.
2. Open a terminal in this folder and run:
   - Windows: `gradlew.bat build`
   - macOS/Linux: `./gradlew build`
3. The jar appears in `build/libs/`. Use the one *without* `-sources` in its name.

To try it in a test copy of the game straight from the project, run `gradlew runClient` (or `./gradlew runClient`).

## Playing with it

In the Modrinth App, make a **Fabric** profile for **26.4**, add **Fabric API** from Modrinth, then drag the jar into the profile's Mods list.

## Publishing on Modrinth

1. On modrinth.com: **Create a project** → type **Mod**. Upload `icon.png` from `src/main/resources/assets/laser_obelisk/`.
2. **Versions → Create version**: upload the jar. Set loader to **Fabric** and game version to **26.4**. Add **Fabric API** as a *required* dependency.
3. Set environment to **Client and server**. It must be installed on servers; players joining a server also need it for the model and textures.
4. Fill in the description (you can reuse the top of this README), pick a license (this project ships with MIT), and submit for review.

## Project layout

```
src/main/java/com/zacmods/laserobelisk/
  LaserObelisk.java          mod entrypoint
  ObeliskConfig.java           config file
  ModSounds.java, ModDamageTypes.java
  block/ObeliskBlock.java       two-block-tall block, placement and breaking
  block/ObeliskBlockEntity.java targeting, charge-up, laser, damage
src/main/resources/
  assets/laser_obelisk/     models, textures, sounds, English text
  data/laser_obelisk/       recipe, loot table, damage type
```

## Minecraft versions

Each jar works with one Minecraft version (and that version's hotfixes, like 26.4.1). The jar name ends in the version it's for.

| Minecraft | Branch | Jar name ends in |
|---|---|---|
| 26.4 | `main` | `+26.4.jar` |
| 26.3 | `26.3` | `+26.3.jar` |
| 26.2 | `26.2` | `+26.2.jar` |
| 26.1, 26.1.1, 26.1.2 | `26.1` | `+26.1.jar` |

To build an older version, run the build on its branch (Actions tab → pick the branch), or check it out and run `./gradlew build`.

When the next Minecraft version comes out, first copy `main` to a branch named after the current version (for example `26.4`), then update `main` to the new version. Players on older versions can keep using the older files on CurseForge/Modrinth.

---

## Bedrock Edition

Laser Obelisk also comes as a Bedrock Edition add-on. Its source is in `bedrock/`; the Java mod above is in the rest of this repository.

### Getting the Bedrock add-on

GitHub tests and builds the add-on on every push. Open the latest run under **Actions** and download **laser-obelisk-mcaddon** from its *Artifacts*. Or build it yourself (needs Python 3):

```
python3 bedrock/build_packs.py build
```

That writes `build/Laser-Obelisk.mcaddon`. Open it on the device that runs Minecraft, then turn on the **Laser Obelisk** behavior pack for a world. It needs Bedrock 1.26.60 or newer, and no experimental toggles.

### How the Bedrock version is made

- **The block:** one block with Bedrock's `multi_block` trait. Part 0 is the lower half and part 1 the upper half, so they're placed and broken together like a door. A `lit` state switches the crystal texture and light (6, or 15 while charging).
- **Shape and model:** the collision shapes are the Java block's shapes, box for box. The models are converted from the Java block models, with each face on the same texture.
- **The script:** `bedrock/scripts/main.js` is a port of `ObeliskBlockEntity`. The lower half ticks every game tick (a block custom component), scans for the nearest monster in sight every 5 ticks, charges, fires and cools down with the Java numbers.
- **Redstone:** comes in through the block's `redstone_consumer` component.
- **Drops:** the script drops the obelisk when it's mined with an iron pickaxe or better.
- **Settings:** the Java config file's settings (range, damage, charge time, cooldown, spare named mobs, shoot through glass) are the pack's settings.

| Path | What it is |
|---|---|
| `bedrock/scripts/main.js` | The obelisk's behavior |
| `bedrock/build_packs.py` | Builds both packs from `bedrock/java/` |
| `bedrock/java/` | The Java mod's models, textures, recipe, names and icon |
| `bedrock/tests/` | Checks of the packs and the script in a mock world: `node bedrock/tests/test.mjs` |
| `bedrock/CURSEFORGE.md` | The CurseForge page text |

## License

MIT, see `LICENSE`.
