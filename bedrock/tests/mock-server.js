// A small imitation of @minecraft/server: blocks in a map (air elsewhere), mobs, and the events the obelisk uses.
export const GameMode = { Survival: "Survival", Creative: "Creative" };
export const EntityDamageCause = { override: "override" };
export const LiquidType = { Water: "Water" };
export const sounds = [];
export const particles = [];
export const dropped = [];

export class MolangVariableMap {
  constructor() { this.values = {}; }
  setVector3(k, v) { this.values[k] = { ...v }; }
  setFloat(k, v) { this.values[k] = v; }
}

export class ItemStack {
  constructor(typeId, amount = 1, tags = []) { this.typeId = typeId; this.amount = amount; this.tags = tags; }
  hasTag(t) { return this.tags.includes(t); }
}
export const pickaxe = (tier) => new ItemStack(`minecraft:${tier}_pickaxe`, 1, ["minecraft:is_pickaxe", `minecraft:${tier}_tier`]);

// ------------------------------------------------------------------ blocks
const blocks = new Map(); // "x,y,z" -> { typeId, states, power }
const key = (x, y, z) => `${x},${y},${z}`;
export function setBlock(x, y, z, typeId, states = {}, power = 0) {
  if (typeId === "minecraft:air") blocks.delete(key(x, y, z));
  else blocks.set(key(x, y, z), { typeId, states: { ...states }, power });
}
export function blockData(x, y, z) { return blocks.get(key(x, y, z)); }
export function setPower(x, y, z, power) { const b = blocks.get(key(x, y, z)); if (b) b.power = power; }
export function reset() {
  blocks.clear();
  sounds.length = 0;
  particles.length = 0;
  dropped.length = 0;
  for (const e of entities) e.isValid = false;
  entities.length = 0;
}

class Permutation {
  constructor(typeId, states) { this.type = { id: typeId }; this.states = { ...states }; }
  getState(n) { return this.states[n]; }
  withState(n, v) { return new Permutation(this.type.id, { ...this.states, [n]: v }); }
}

const PASSABLE = /grass|torch|flower|button/;
class Block {
  constructor(x, y, z) { this.location = { x, y, z }; this.dimension = dimension; }
  get data() { const { x, y, z } = this.location; return blocks.get(key(x, y, z)); }
  get typeId() { return this.data?.typeId ?? "minecraft:air"; }
  get isAir() { return !this.data; }
  get isLiquid() { return /water|lava/.test(this.typeId); }
  get permutation() { return new Permutation(this.typeId, this.data?.states ?? {}); }
  setPermutation(p) { const { x, y, z } = this.location; setBlock(x, y, z, p.type.id, p.states, this.data?.power ?? 0); }
  setType(t) { const { x, y, z } = this.location; setBlock(x, y, z, t); }
  above() { const { x, y, z } = this.location; return new Block(x, y + 1, z); }
  below() { const { x, y, z } = this.location; return new Block(x, y - 1, z); }
  getRedstonePower() { return this.data ? this.data.power : undefined; }
  canBeDestroyedByLiquidSpread() { return PASSABLE.test(this.typeId); }
}

// ------------------------------------------------------------------ entities
const entities = [];
export class Mob {
  constructor(typeId, location, { families = [], height = 1.95, nameTag = "", health = 20 } = {}) {
    Object.assign(this, { typeId, location: { ...location }, families, height, nameTag, isValid: true, dimension, health, hurt: [] });
    entities.push(this);
  }
  getHeadLocation() { return { x: this.location.x, y: this.location.y + this.height * 0.9, z: this.location.z }; }
  matches({ families = [] }) { return families.every((f) => this.families.includes(f)); }
  getComponent(id) { const self = this; return id === "minecraft:health" ? { get currentValue() { return self.health; } } : undefined; }
  applyDamage(amount, opts) { this.hurt.push({ amount, ...opts }); this.health -= amount; if (this.health <= 0) this.isValid = false; return true; }
}
export const zombie = (x, y, z, opts) => new Mob("minecraft:zombie", { x, y, z }, { families: ["monster", "undead", "zombie"], ...opts });

export const dimension = {
  id: "minecraft:overworld",
  getBlock({ x, y, z }) { return new Block(Math.floor(x), Math.floor(y), Math.floor(z)); },
  getBlockFromRay(from, dir, { maxDistance }) {
    // Blocks with collision stop the ray; the obelisk's own shape is a thin column.
    for (let t = 0; t <= maxDistance; t += 0.02) {
      const p = { x: from.x + dir.x * t, y: from.y + dir.y * t, z: from.z + dir.z * t };
      const b = new Block(Math.floor(p.x), Math.floor(p.y), Math.floor(p.z));
      if (b.isAir || PASSABLE.test(b.typeId)) continue;
      if (b.typeId === "laser_obelisk:laser_obelisk") {
        const fx = p.x - b.location.x, fz = p.z - b.location.z;
        if (Math.abs(fx - 0.5) > 0.25 || Math.abs(fz - 0.5) > 0.25) continue;
      }
      return { block: b, faceLocation: { x: p.x - b.location.x, y: p.y - b.location.y, z: p.z - b.location.z } };
    }
    return undefined;
  },
  getEntities({ location, maxDistance, families = [] }) {
    return entities.filter((e) => e.isValid && families.every((f) => e.families.includes(f)) &&
      Math.hypot(e.location.x - location.x, e.location.y - location.y, e.location.z - location.z) <= maxDistance);
  },
  playSound(id, location, opts) { sounds.push({ id, location, ...opts }); },
  spawnParticle(id, location, vars) { particles.push({ id, location, vars: vars?.values }); },
  spawnItem(stack, location) { dropped.push({ stack, location }); },
};

// ------------------------------------------------------------------ world and events
export const settings = {};
function signal() {
  const hs = [];
  return { subscribe: (h) => hs.push(h), fire: (e) => hs.forEach((h) => h(e)) };
}
export const world = {
  getPackSettings: () => ({ ...settings }),
  afterEvents: { playerBreakBlock: signal(), worldLoad: signal() },
};
export const components = {};
export const system = {
  currentTick: 0,
  beforeEvents: {
    startup: {
      subscribe: (h) => h({ blockComponentRegistry: { registerCustomComponent: (name, c) => { components[name] = c; } } }),
    },
  },
};

/** The game ticking every placed obelisk (lower halves tick) n times. */
export function step(n = 1) {
  for (let i = 0; i < n; i++) {
    system.currentTick++;
    for (const [k, b] of [...blocks]) {
      if (b.typeId === "laser_obelisk:laser_obelisk" && b.states["minecraft:multi_block_part"] === 0) {
        const [x, y, z] = k.split(",").map(Number);
        components["laser_obelisk:obelisk"].onTick({ block: new Block(x, y, z), dimension });
      }
    }
  }
}
export const blockAt = (x, y, z) => new Block(x, y, z);
