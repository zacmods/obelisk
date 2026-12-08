// Laser Obelisk for Bedrock: a two-block-tall tower that charges up and vaporizes hostile mobs in range.
// Ported from ObeliskBlockEntity.java. Each obelisk's lower half ticks every game tick (a block custom component):
//
//   idle --(every 5 ticks: nearest monster in sight)--> charging (crystal lit, 1 s)
//   charging --(target lost, out of sight, or a redstone signal)--> idle
//   charging --(done)--> fire (beam, 100 damage) --> cooldown (1.5 s) --> idle
//
// The two halves are one block with Bedrock's multi_block trait (part 0 = lower, part 1 = upper), so they are
// placed and broken together like a door.
import { world, system, ItemStack, GameMode, EntityDamageCause, MolangVariableMap, LiquidType } from "@minecraft/server";

export const ID = "laser_obelisk:laser_obelisk";
const PART = "minecraft:multi_block_part";
const LIT = "laser_obelisk:lit";

/** The Java mod's config, with the same defaults. The world owner changes them in the pack's settings. */
export const DEFAULTS = {
  range: 24,
  damage: 100,
  chargeTicks: 20,
  cooldownTicks: 30,
  scanIntervalTicks: 5,
  spareNamedMobs: true,
  shootThroughGlass: true,
};

export function readSettings() {
  /** @type {Record<string, unknown>} */
  let s = {};
  try {
    s = world.getPackSettings();
  } catch {}
  const num = (v, min, max, fallback) => (typeof v === "number" && Number.isFinite(v) ? Math.min(max, Math.max(min, v)) : fallback);
  const bool = (v, fallback) => (typeof v === "boolean" ? v : fallback);
  return {
    range: num(s["laser_obelisk:range"], 1, 64, DEFAULTS.range),
    damage: num(s["laser_obelisk:damage"], 0, 1000, DEFAULTS.damage),
    chargeTicks: Math.round(num(s["laser_obelisk:charge_ticks"], 1, 200, DEFAULTS.chargeTicks)),
    cooldownTicks: Math.round(num(s["laser_obelisk:cooldown_ticks"], 0, 200, DEFAULTS.cooldownTicks)),
    scanIntervalTicks: DEFAULTS.scanIntervalTicks,
    spareNamedMobs: bool(s["laser_obelisk:spare_named_mobs"], DEFAULTS.spareNamedMobs),
    shootThroughGlass: bool(s["laser_obelisk:shoot_through_glass"], DEFAULTS.shootThroughGlass),
  };
}

let settings = { ...DEFAULTS };

// ------------------------------------------------------------------ obelisk state (not saved, as in Java)

/** @type {Map<string, {target: any, chargeLeft: number, cooldownLeft: number, scanOffset: number}>} */
const obelisks = new Map();
const keyOf = (dim, l) => `${dim.id}|${l.x},${l.y},${l.z}`;

function stateFor(block) {
  const key = keyOf(block.dimension, block.location);
  let s = obelisks.get(key);
  if (!s) {
    const { x, y, z } = block.location;
    // Java: Math.floorMod(pos.hashCode(), 20), so obelisks built together don't all scan on the same tick.
    s = { target: undefined, chargeLeft: 0, cooldownLeft: 0, scanOffset: (((x * 31 + y) * 31 + z) % 20 + 20) % 20 };
    obelisks.set(key, s);
  }
  return s;
}

// ------------------------------------------------------------------ geometry helpers
const add = (a, b) => ({ x: a.x + b.x, y: a.y + b.y, z: a.z + b.z });
const sub = (a, b) => ({ x: a.x - b.x, y: a.y - b.y, z: a.z - b.z });
const scale = (a, s) => ({ x: a.x * s, y: a.y * s, z: a.z * s });
const length = (a) => Math.hypot(a.x, a.y, a.z);
const normalize = (a) => {
  const l = length(a);
  return l > 1e-9 ? scale(a, 1 / l) : { x: 0, y: 0, z: 0 };
};

/** The crystal: 1.84 blocks above the lower half's floor, in the middle. */
export function crystalPos(lower) {
  return { x: lower.location.x + 0.5, y: lower.location.y + 1.84, z: lower.location.z + 0.5 };
}

/** Where the beam starts: just outside the crystal, toward the target. */
function beamStart(crystal, to) {
  const d = sub(to, crystal);
  return length(d) < 1e-3 ? crystal : add(crystal, scale(normalize(d), 0.45));
}

/** The middle of a mob (Java aims at the bounding box center): halfway between its feet and its eyes, a bit up. */
function aimPoint(entity) {
  const feet = entity.location;
  const head = entity.getHeadLocation();
  return { x: (feet.x + head.x) / 2, y: feet.y + (head.y - feet.y) * 0.56, z: (feet.z + head.z) / 2 };
}

const GLASS = /glass/; // glass blocks, stained and tinted glass, and panes

/**
 * Is there nothing solid between the crystal and this point? Plants, torches and other non-solid blocks don't
 * stop the beam; glass doesn't either if the setting allows (Java's VISUAL clip). The obelisk itself is ignored.
 */
export function clearShot(dim, crystal, to) {
  let from = beamStart(crystal, to);
  for (let guard = 0; guard < 64; guard++) {
    const d = sub(to, from);
    const dist = length(d);
    if (dist < 1e-3) return true;
    const dir = normalize(d);
    let hit;
    try {
      hit = dim.getBlockFromRay(from, dir, { maxDistance: dist, includeLiquidBlocks: false, includePassableBlocks: false });
    } catch {
      return false;
    }
    if (!hit) return true;
    const passThrough = hit.block.typeId === ID || (settings.shootThroughGlass && GLASS.test(hit.block.typeId));
    if (!passThrough) return false;
    // Carry on from where the ray leaves that block.
    const b = hit.block.location;
    let p = add(b, hit.faceLocation);
    let steps = 0;
    while (steps++ < 40 && Math.floor(p.x) === b.x && Math.floor(p.y) === b.y && Math.floor(p.z) === b.z) p = add(p, scale(dir, 0.05));
    if (length(sub(p, from)) >= dist) return true;
    from = p;
  }
  return false;
}

function canSee(dim, crystal, entity) {
  return clearShot(dim, crystal, aimPoint(entity)) || clearShot(dim, crystal, entity.getHeadLocation());
}

/** Java's isValidTarget: alive, here, not a player, in range, not spared for its name, and a monster. */
export function isValidTarget(dim, crystal, e) {
  try {
    if (!e?.isValid || e.dimension.id !== dim.id || e.typeId === "minecraft:player") return false;
    const health = e.getComponent("minecraft:health");
    if (health && health.currentValue <= 0) return false;
    if (length(sub(e.location, crystal)) > settings.range) return false;
    if (settings.spareNamedMobs && e.nameTag) return false;
    return e.matches({ families: ["monster"] });
  } catch {
    return false;
  }
}

function findTarget(dim, crystal) {
  let candidates = [];
  try {
    candidates = dim.getEntities({ location: crystal, maxDistance: settings.range + 2, families: ["monster"] });
  } catch {}
  candidates = candidates.filter((e) => isValidTarget(dim, crystal, e));
  candidates.sort((a, b) => length(sub(a.location, crystal)) - length(sub(b.location, crystal)));
  return candidates.find((e) => canSee(dim, crystal, e));
}

// ------------------------------------------------------------------ the tick

function isPart(block, part) {
  try {
    return block?.typeId === ID && block.permutation.getState(PART) === part;
  } catch {
    return false;
  }
}

function setLit(upper, lit) {
  try {
    const value = lit ? 1 : 0;
    if (isPart(upper, 1) && upper.permutation.getState(LIT) !== value) upper.setPermutation(upper.permutation.withState(LIT, value));
  } catch {}
}

function powered(block) {
  try {
    return (block.getRedstonePower() ?? 0) > 0;
  } catch {
    return false;
  }
}

/** One game tick of an obelisk (its lower half). */
export function tickObelisk(lower) {
  if (!isPart(lower, 0)) return;
  const upper = lower.above();
  if (!isPart(upper, 1)) return;
  const dim = lower.dimension;
  const s = stateFor(lower);
  if (s.cooldownLeft > 0) {
    s.cooldownLeft--;
    return;
  }
  const signal = powered(lower) || powered(upper);
  const crystal = crystalPos(lower);

  if (s.target) {
    if (signal || !isValidTarget(dim, crystal, s.target) || !canSee(dim, crystal, s.target)) {
      cancelCharge(s, upper);
      return;
    }
    s.chargeLeft--;
    showChargeEffects(dim, crystal);
    if (s.chargeLeft <= 0) fire(s, dim, lower, upper, crystal);
    return;
  }

  if (signal || (system.currentTick + s.scanOffset) % settings.scanIntervalTicks !== 0) return;
  const target = findTarget(dim, crystal);
  if (target) {
    s.target = target;
    s.chargeLeft = settings.chargeTicks;
    setLit(upper, true);
    sound(dim, "mob.warden.sonic_charge", upper.location, 1, 1.6, 0.7);
  }
}

function cancelCharge(s, upper) {
  s.target = undefined;
  s.chargeLeft = 0;
  setLit(upper, false);
}

function fire(s, dim, lower, upper, crystal) {
  const target = s.target;
  const aim = aimPoint(target);
  drawBeam(dim, beamStart(crystal, aim), aim);
  sound(dim, "mob.warden.sonic_boom", upper.location, 1.2, 1.9, 0.8);
  sound(dim, "random.fizz", aim, 1, 0.8, 1);
  particle(dim, "minecraft:lava_particle", aim);
  particle(dim, "minecraft:lava_particle", add(aim, { x: 0.15, y: 0.1, z: -0.1 }));
  particle(dim, "minecraft:basic_smoke_particle", aim);
  particle(dim, "minecraft:electric_spark_particle", aim);
  try {
    // Java's laser damage ignores armor; "override" is Bedrock's damage that armor doesn't reduce.
    target.applyDamage(settings.damage, { cause: EntityDamageCause.override });
  } catch {}
  s.target = undefined;
  s.chargeLeft = 0;
  s.cooldownLeft = settings.cooldownTicks;
  setLit(upper, false);
}

// ------------------------------------------------------------------ effects

function sound(dim, id, location, volume, pitch, scaleVolume = 1) {
  try {
    dim.playSound(id, location, { volume: volume * scaleVolume, pitch });
  } catch {}
}

function particle(dim, id, location, vars) {
  try {
    dim.spawnParticle(id, location, vars);
  } catch {}
}

function showChargeEffects(dim, crystal) {
  particle(dim, "minecraft:electric_spark_particle", crystal);
  particle(dim, "laser_obelisk:charge", crystal);
}

/** The beam: one particle effect that lays red dust (and a pale core) along the line. */
function drawBeam(dim, from, to) {
  const d = sub(to, from);
  const len = length(d);
  if (len < 0.001) return;
  const vars = new MolangVariableMap();
  vars.setVector3("variable.dir", normalize(d));
  vars.setFloat("variable.len", len);
  particle(dim, "laser_obelisk:beam", from, vars);
  particle(dim, "laser_obelisk:beam_core", from, vars);
}

// ------------------------------------------------------------------ placing and breaking

const IRON_OR_BETTER = ["minecraft:iron_tier", "minecraft:diamond_tier", "minecraft:netherite_tier"];

/** Like Java's needs_iron_tool: only an iron, diamond or netherite pickaxe gets the obelisk back. */
export function dropsFor(tool) {
  if (!tool) return false;
  try {
    return tool.hasTag("minecraft:is_pickaxe") && IRON_OR_BETTER.some((t) => tool.hasTag(t));
  } catch {
    return false;
  }
}

/** Is this spot free for the top half? (Air, or something a block replaces, like grass.) */
function roomFor(block) {
  if (!block) return false;
  if (block.isAir) return true;
  try {
    return block.typeId !== ID && !block.isLiquid && block.canBeDestroyedByLiquidSpread(LiquidType.Water);
  } catch {
    return false;
  }
}

system.beforeEvents.startup.subscribe(({ blockComponentRegistry }) => {
  blockComponentRegistry.registerCustomComponent("laser_obelisk:obelisk", {
    onTick({ block }) {
      tickObelisk(block);
    },
    beforeOnPlayerPlace(event) {
      // Two blocks tall: needs room above (and to be below the build limit).
      const above = event.block.above();
      if (!roomFor(above)) event.cancel = true;
    },
  });
});

world.afterEvents.playerBreakBlock.subscribe(({ block, brokenBlockPermutation, itemStackBeforeBreak, player }) => {
  if (brokenBlockPermutation.type.id !== ID) return;
  const part = brokenBlockPermutation.getState(PART);
  const lowerLoc = part === 0 ? block.location : { ...block.location, y: block.location.y - 1 };
  const otherLoc = part === 0 ? { ...block.location, y: block.location.y + 1 } : lowerLoc;
  const dim = block.dimension;
  obelisks.delete(keyOf(dim, lowerLoc));
  // Both halves go together (the game normally does this; this makes sure).
  try {
    const other = dim.getBlock(otherLoc);
    if (other?.typeId === ID) other.setType("minecraft:air");
  } catch {}
  let creative = false;
  try {
    creative = player.getGameMode() === GameMode.Creative;
  } catch {}
  if (!creative && dropsFor(itemStackBeforeBreak)) {
    dim.spawnItem(new ItemStack(ID, 1), { x: lowerLoc.x + 0.5, y: lowerLoc.y + 0.5, z: lowerLoc.z + 0.5 });
  }
});

world.afterEvents.worldLoad.subscribe(() => {
  settings = readSettings();
});

/** For tests: use these settings. */
export function useSettings(s) {
  settings = { ...DEFAULTS, ...s };
}
