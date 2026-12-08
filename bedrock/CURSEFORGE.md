# Laser Obelisk (Bedrock)

A two-block-tall laser tower that charges up and vaporizes hostile mobs that come within range. Keep a clear perimeter around your base, farm or build site.

This is the Bedrock version of the Laser Obelisk mod for Java Edition, with the same model, numbers and behavior.

## How it works

- Every quarter of a second, the obelisk looks for the **nearest hostile mob** within **24 blocks** that it can see.
- When it finds one, its crystal lights up and **charges for 1 second**, then a laser beam hits the mob for **100 damage**, which ignores armor. That vaporizes almost anything.
- It then cools down for **1.5 seconds** before the next shot.
- The charge is cancelled if the target gets away: out of range, behind a wall, or dead.

It never targets players, animals or villagers, and **mobs with a name tag are spared**. The beam passes through **glass** and glass panes, and through grass, flowers and torches, but not through solid walls.

**Redstone switches it off.** A redstone signal into either half (a lever, a button, a powered block or redstone dust) stops it from firing, and cancels a charge in progress.

## Crafting

| | | |
|---|---|---|
| | Diamond | |
| Obsidian | Block of Redstone | Obsidian |
| Obsidian | Obsidian | Obsidian |

## Placing and mining

- The obelisk is two blocks tall, so it needs an empty space above where you place it.
- Breaking either half removes the whole obelisk.
- Mine it with an **iron pickaxe or better** to get it back. Anything less destroys it.
- It's as tough as obsidian against explosions, pistons can't move it, and its crystal gives off a little light (full light while charging).

## Settings

Select the Laser Obelisk behavior pack in your world's settings and open its settings. Changes take effect the next time the world loads.

| Setting | Default |
|---|---|
| Range | 24 blocks (1 to 64) |
| Damage per shot | 100 |
| Charge time | 20 ticks (1 second) |
| Cooldown after firing | 30 ticks (1.5 seconds) |
| Spare mobs with a name tag | On |
| Shoot through glass | On |

## Requirements

Minecraft Bedrock 1.26.60 or newer. No experimental toggles needed. Install the .mcaddon and turn on the Laser Obelisk behavior pack for your world; its resource pack comes along with it.

## Differences from the Java version

- **Settings:** set in the pack's settings instead of a config file. The Java config's lists of extra mobs to target or ignore aren't available.
- **Damage:** a mob killed by the laser shows Bedrock's usual death message, since Bedrock add-ons can't add their own.

By ZacMods. MIT license.
