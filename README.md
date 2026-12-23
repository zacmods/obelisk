# Laser Obelisk (Fabric, NeoForge and Forge, Minecraft 26.4)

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

The mod has to be compiled once to produce the `.jar` file. There are two ways.

### Option A: let GitHub build it (no software to install)

1. Create a new repository on GitHub and upload everything in this folder, including the hidden `.github` folder.
2. Open the repository's **Actions** tab. The "build" workflow runs automatically. If it doesn't, click **Run workflow**.
3. When it finishes (green check), open the run and download the **laser-obelisk-jar** (Fabric), **laser-obelisk-neoforge-jar** or **laser-obelisk-forge-jar** artifact. The mod jar is inside.

### Option B: build on your computer

1. Install **Java 25** (JDK). For example, the Microsoft Build of OpenJDK 25 or Eclipse Temurin 25.
2. Open a terminal in this folder and run:
   - Windows: `gradlew.bat build`
   - macOS/Linux: `./gradlew build`
3. The Fabric jar appears in `fabric/build/libs/`, the NeoForge jar in `neoforge/build/libs/` and the Forge jar in `forge/build/libs/`. Use the ones *without* `-sources` in their names.

To try it in a test copy of the game straight from the project, run `gradlew :fabric:runClient`, `gradlew :neoforge:runClient` or `gradlew :forge:runClient` (with `./gradlew` on macOS/Linux).

## Playing with it

In the CurseForge app, make a profile for **26.4** and put the matching jar in its `mods` folder:

- **Fabric:** use `laser-obelisk-1.0.0+26.4.jar` and add **Fabric API**.
- **NeoForge:** use `laser-obelisk-neoforge-1.0.0+26.4.jar`. It needs NeoForge 26.4.0.34-beta or newer and no other mods.
- **Forge:** use `laser-obelisk-forge-1.0.0+26.4.jar`. It needs Forge 67 (build 67.0.8 or newer) and no other mods.

## Publishing on CurseForge

1. Use `icon.png` from `common/src/main/resources/assets/laser_obelisk/` as the project logo.
2. Upload each jar as its own file with the game version **26.4**. Set the mod loader to **Fabric** for one, with **Fabric API** as a *required* dependency, and to **NeoForge** for the other, with no dependencies. Upload the Forge jar the same way with the mod loader set to **Forge**, with no dependencies.
3. Say that the mod is needed on both the **client and server**. Players joining a server also need it for the model and textures.
4. Fill in the description (you can reuse the top of this README) and set the license to MIT, which this project ships with.

## Project layout

```
common/src/main/java/com/zacmods/laserobelisk/   shared by all mod loaders
  LaserObelisk.java             setup, called by each loader's entrypoint
  Registrar.java                what each loader provides to register things
  ObeliskConfig.java            config file
  ModSounds.java, ModDamageTypes.java
  block/ObeliskBlock.java       two-block-tall block, placement and breaking
  block/ObeliskBlockEntity.java targeting, charge-up, laser, damage
common/src/main/resources/
  assets/laser_obelisk/         models, textures, sounds, English text
  data/laser_obelisk/           recipe, loot table, damage type
fabric/                         Fabric entrypoint, fabric.mod.json and build
neoforge/                       NeoForge entrypoint, neoforge.mods.toml and build
forge/                          Forge entrypoint, mods.toml and build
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

When the next Minecraft version comes out, first copy `main` to a branch named after the current version (for example `26.4`), then update `main` to the new version. Players on older versions can keep using the older files on CurseForge.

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
