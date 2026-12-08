# Laser Obelisk

A two-block-tall laser obelisk that charges up and vaporizes hostile mobs that come within range, keeping a clear perimeter around your base or build site.

Laser Obelisk is a Fabric mod for Java Edition 26.3, published on CurseForge, and a Bedrock Edition add-on. This repository holds the **Bedrock add-on**. The Java mod's source isn't in it yet; `bedrock/java/` holds the Java mod's art, models, recipe and names, copied from the 1.0.0 release, which the Bedrock build is made from.

## Getting the Bedrock add-on

GitHub tests and builds the add-on on every push. Open the latest run under **Actions** and download **laser-obelisk-mcaddon** from its *Artifacts*. Or build it yourself (needs Python 3):

```
python3 bedrock/build_packs.py build
```

That writes `build/Laser-Obelisk.mcaddon`. Open it on the device that runs Minecraft, then turn on the **Laser Obelisk** behavior pack for a world. It needs Bedrock 1.26.60 or newer, and no experimental toggles.

## How the Bedrock version is made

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
