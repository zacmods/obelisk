// Laser Obelisk (Bedrock) checks: node bedrock/tests/test.mjs
//  1. The built packs: the block's shapes and geometry come from the Java models; recipe, name and settings line up.
//  2. The script, in a mock world: targeting, charging, firing, cooldown, redstone, line of sight, breaking.
import assert from "node:assert/strict";
import { readFileSync, writeFileSync, mkdtempSync, rmSync, existsSync } from "node:fs";
import { execFileSync } from "node:child_process";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const here = fileURLToPath(new URL(".", import.meta.url));
const bedrock = join(here, "..");
const json = (p) => JSON.parse(readFileSync(p, "utf8"));
let passed = 0;
async function test(name, fn) {
  await fn();
  passed++;
  console.log(`ok - ${name}`);
}

// ------------------------------------------------------------------ 1. the packs

const out = mkdtempSync(join(tmpdir(), "obelisk-"));
execFileSync("python3", [join(bedrock, "build_packs.py"), out], { stdio: "ignore" });
const BP = join(out, "Laser Obelisk BP");
const RP = join(out, "Laser Obelisk RP");

await test("the models are the Java models box for box, with each face on the right texture", () => {
  for (const [java, bedrockGeo] of [["laser_obelisk_lower", "laser_obelisk_lower"], ["laser_obelisk_upper", "laser_obelisk_upper"]]) {
    const model = json(join(bedrock, "java", "models", "block", `${java}.json`));
    const cubes = json(join(RP, "models", "blocks", `${bedrockGeo}.geo.json`))["minecraft:geometry"][0].bones[0].cubes;
    assert.equal(cubes.length, model.elements.length);
    model.elements.forEach((el, i) => {
      const c = cubes[i];
      assert.deepEqual(c.size, [el.to[0] - el.from[0], el.to[1] - el.from[1], el.to[2] - el.from[2]]);
      assert.deepEqual([8 - c.origin[0] - c.size[0], c.origin[1], c.origin[2] + 8], el.from, "mirrored X back to Java");
      const want = { "#stone": undefined, "#trim": "trim", "#crystal": "crystal" };
      for (const face of Object.values(el.faces)) {
        const used = Object.values(c.uv).map((f) => f.material_instance);
        assert.ok(used.includes(want[face.texture]));
      }
      assert.equal(Object.keys(c.uv).length, Object.keys(el.faces).length);
    });
  }
});

await test("the block: two parts, Java's shapes as collision boxes, iron-pickaxe tier, immovable, light 6 / 15 when lit", () => {
  const blk = json(join(BP, "blocks", "laser_obelisk.json"))["minecraft:block"];
  assert.equal(blk.description.traits["minecraft:multi_block"].parts, 2);
  const [lower, upper, lit] = blk.permutations;
  assert.equal(lower.components["minecraft:collision_box"].length, 3);
  assert.deepEqual(lower.components["minecraft:collision_box"][0], { origin: [-7, 0, -7], size: [14, 3, 14] });
  assert.deepEqual(upper.components["minecraft:collision_box"][2], { origin: [-2, 12, -2], size: [4, 3, 4] });
  for (const b of [...lower.components["minecraft:collision_box"], ...upper.components["minecraft:collision_box"]]) {
    assert.ok(b.origin[0] >= -8 && b.origin[0] + b.size[0] <= 8 && b.origin[1] >= 0 && b.origin[1] + b.size[1] <= 24);
  }
  assert.ok(lower.components["minecraft:tick"], "the lower half ticks");
  assert.equal(upper.components["minecraft:light_emission"], 6);
  assert.equal(lit.components["minecraft:light_emission"], 15);
  assert.equal(lit.components["minecraft:material_instances"].crystal.texture, "laser_obelisk_crystal_lit");
  assert.equal(blk.components["minecraft:destructible_by_mining"].seconds_to_destroy, 8);
  assert.equal(blk.components["minecraft:destructible_by_explosion"].explosion_resistance, 1200);
  assert.equal(blk.components["minecraft:movable"].movement_type, "immovable");
  assert.ok(blk.components["minecraft:redstone_consumer"]);
  const textures = json(join(RP, "textures", "terrain_texture.json")).texture_data;
  for (const m of [...Object.values(blk.components["minecraft:material_instances"]), ...Object.values(lit.components["minecraft:material_instances"])]) {
    assert.ok(textures[m.texture], m.texture);
    assert.ok(existsSync(join(RP, textures[m.texture].textures + ".png")));
  }
});

await test("the item, recipe, name and settings", () => {
  const item = json(join(BP, "items", "laser_obelisk.json"))["minecraft:item"].components;
  assert.deepEqual(item["minecraft:block_placer"], { block: "laser_obelisk:laser_obelisk", replace_block_item: true });
  const recipe = json(join(BP, "recipes", "laser_obelisk.json"))["minecraft:recipe_shaped"];
  assert.deepEqual(recipe.pattern, [" D ", "ORO", "OOO"]);
  assert.deepEqual(recipe.key, { D: { item: "minecraft:diamond" }, R: { item: "minecraft:redstone_block" }, O: { item: "minecraft:obsidian" } });
  assert.match(readFileSync(join(RP, "texts", "en_US.lang"), "utf8"), /^tile\.laser_obelisk:laser_obelisk\.name=Laser Obelisk$/m);
  const settings = json(join(BP, "manifest.json")).settings.filter((s) => s.name);
  const script = readFileSync(join(bedrock, "scripts", "main.js"), "utf8");
  for (const s of settings) assert.ok(script.includes(`"${s.name}"`), s.name);
  assert.deepEqual(Object.fromEntries(settings.map((s) => [s.name.split(":")[1], s.default])), {
    range: 24, damage: 100, charge_ticks: 20, cooldown_ticks: 30, spare_named_mobs: true, shoot_through_glass: true,
  });
  for (const p of ["beam", "beam_core", "charge"]) assert.ok(existsSync(join(RP, "particles", `${p}.json`)));
});

// ------------------------------------------------------------------ 2. the script

const work = mkdtempSync(join(tmpdir(), "obelisk-script-"));
const mockUrl = pathToFileURL(join(here, "mock-server.js")).href;
writeFileSync(join(work, "package.json"), '{"type":"module"}');
writeFileSync(join(work, "main.js"), readFileSync(join(bedrock, "scripts", "main.js"), "utf8").replaceAll('"@minecraft/server"', JSON.stringify(mockUrl)));
const mock = await import(mockUrl);
const O = await import(pathToFileURL(join(work, "main.js")).href);
const ID = "laser_obelisk:laser_obelisk";

function build(x = 0, y = 64, z = 0) {
  mock.setBlock(x, y, z, ID, { "minecraft:multi_block_part": 0, "laser_obelisk:lit": 0 });
  mock.setBlock(x, y + 1, z, ID, { "minecraft:multi_block_part": 1, "laser_obelisk:lit": 0 });
}
const lit = () => mock.blockData(0, 65, 0)?.states["laser_obelisk:lit"];
function fresh(settings = {}) {
  mock.reset();
  O.useSettings(settings);
  build();
  mock.step(60); // past any cooldown left over in the obelisk's memory
}

await test("a zombie walks into range: the crystal lights and charges for 1 second, then the beam hits it for 100", () => {
  fresh();
  const z = mock.zombie(10.5, 64, 0.5);
  mock.step(5); // it scans every 5 ticks
  assert.equal(lit(), 1, "charging");
  assert.ok(mock.sounds.some((s) => s.id === "mob.warden.sonic_charge" && s.pitch === 1.6));
  assert.equal(z.hurt.length, 0);
  mock.step(20);
  assert.equal(z.hurt.length, 1);
  assert.deepEqual(z.hurt[0], { amount: 100, cause: "override" });
  assert.equal(lit(), 0, "back to idle");
  assert.ok(mock.sounds.some((s) => s.id === "mob.warden.sonic_boom" && s.pitch === 1.9));
  assert.ok(mock.sounds.some((s) => s.id === "random.fizz"));
  const beam = mock.particles.find((p) => p.id === "laser_obelisk:beam");
  assert.ok(Math.abs(beam.vars["variable.len"] - 9.6) < 0.5, `beam ${beam.vars["variable.len"]}`);
  assert.ok(beam.vars["variable.dir"].x > 0.9, "pointing at it");
  assert.ok(mock.particles.filter((p) => p.id === "minecraft:electric_spark_particle").length >= 19, "sparks while charging");
});

await test("after firing it rests 1.5 seconds before the next one, then takes the nearest", () => {
  fresh();
  const far = mock.zombie(15.5, 64, 0.5, { health: 1000 }); // tough enough to survive a shot
  mock.step(25);
  assert.equal(far.hurt.length, 1);
  const near = mock.zombie(6.5, 64, 0.5);
  mock.step(29);
  assert.equal(lit(), 0, "still cooling down");
  mock.step(6);
  assert.equal(lit(), 1);
  mock.step(20);
  assert.equal(near.hurt.length, 1, "nearest first");
  assert.equal(far.hurt.length, 1, "the far one waits its turn");
});

await test("it ignores mobs out of range (24), players and animals, and spares named mobs", () => {
  fresh();
  const far = mock.zombie(30.5, 64, 0.5);
  const named = mock.zombie(5.5, 64, 0.5, { nameTag: "Steve Jr." });
  new mock.Mob("minecraft:cow", { x: 3.5, y: 64, z: 0.5 }, { families: ["animal"] });
  new mock.Mob("minecraft:player", { x: 4.5, y: 64, z: 0.5 }, { families: ["player", "monster"] });
  mock.step(40);
  assert.equal(lit(), 0);
  assert.equal(far.hurt.length + named.hurt.length, 0);
});

await test("the settings: a longer range, and named mobs fair game", () => {
  fresh({ range: 40, spareNamedMobs: false });
  const far = mock.zombie(30.5, 64, 0.5, { nameTag: "Far" });
  mock.step(30);
  assert.equal(far.hurt.length, 1);
});

await test("walls block it; glass doesn't (unless that setting is off)", () => {
  fresh();
  for (let y = 60; y < 72; y++) for (let z = -5; z <= 5; z++) mock.setBlock(4, y, z, "minecraft:stone");
  const z1 = mock.zombie(8.5, 64, 0.5);
  mock.step(40);
  assert.equal(z1.hurt.length, 0, "behind stone");
  for (let y = 60; y < 72; y++) for (let z = -5; z <= 5; z++) mock.setBlock(4, y, z, "minecraft:glass");
  mock.step(30);
  assert.equal(z1.hurt.length, 1, "through glass");

  fresh({ shootThroughGlass: false });
  for (let y = 60; y < 72; y++) for (let z = -5; z <= 5; z++) mock.setBlock(4, y, z, "minecraft:glass");
  const z2 = mock.zombie(8.5, 64, 0.5);
  mock.step(40);
  assert.equal(z2.hurt.length, 0);
});

await test("tall grass and flowers don't block the beam", () => {
  fresh();
  for (let x = 1; x < 8; x++) mock.setBlock(x, 64, 0, "minecraft:short_grass");
  const z = mock.zombie(8.5, 64, 0.5);
  mock.step(30);
  assert.equal(z.hurt.length, 1);
});

await test("a redstone signal switches it off, and cuts off a charge already started", () => {
  fresh();
  mock.setPower(0, 64, 0, 15);
  const z = mock.zombie(8.5, 64, 0.5);
  mock.step(40);
  assert.equal(z.hurt.length, 0);
  assert.equal(lit(), 0);
  mock.setPower(0, 64, 0, 0);
  mock.step(6);
  assert.equal(lit(), 1, "on again");
  mock.setPower(0, 65, 0, 7); // a signal into the top half counts too
  mock.step(1);
  assert.equal(lit(), 0, "charge cancelled");
  mock.step(30);
  assert.equal(z.hurt.length, 0);
});

await test("a target that ducks out of sight mid-charge gets away", () => {
  fresh();
  const z = mock.zombie(8.5, 64, 0.5);
  mock.step(6);
  assert.equal(lit(), 1);
  for (let y = 60; y < 72; y++) for (let zz = -5; zz <= 5; zz++) mock.setBlock(4, y, zz, "minecraft:stone");
  mock.step(1);
  assert.equal(lit(), 0);
  mock.step(30);
  assert.equal(z.hurt.length, 0);
});

const breakBlock = (y, part, tool, mode = "Survival") => {
  const player = { getGameMode: () => mode };
  mock.setBlock(0, y, 0, "minecraft:air");
  mock.world.afterEvents.playerBreakBlock.fire({
    block: mock.blockAt(0, y, 0),
    brokenBlockPermutation: { type: { id: ID }, getState: (n) => (n === "minecraft:multi_block_part" ? part : 0) },
    itemStackBeforeBreak: tool,
    player,
  });
};

await test("breaking it: an iron pickaxe or better gets it back (once, from either half); anything less gets nothing", () => {
  for (const [y, part] of [[64, 0], [65, 1]]) {
    for (const [tool, drops] of [[mock.pickaxe("iron"), 1], [mock.pickaxe("diamond"), 1], [mock.pickaxe("netherite"), 1], [mock.pickaxe("stone"), 0], [undefined, 0]]) {
      mock.reset();
      build();
      breakBlock(y, part, tool);
      assert.equal(mock.dropped.length, drops, `${tool?.typeId ?? "hand"} on part ${part}`);
      if (drops) assert.deepEqual(mock.dropped[0].location, { x: 0.5, y: 64.5, z: 0.5 });
      assert.equal(mock.blockData(0, 64, 0), undefined, "lower gone");
      assert.equal(mock.blockData(0, 65, 0), undefined, "upper gone");
    }
  }
  mock.reset();
  build();
  breakBlock(64, 0, mock.pickaxe("netherite"), "Creative");
  assert.equal(mock.dropped.length, 0, "nothing in creative");
});

await test("placing needs room for the top half", () => {
  const place = (aboveType) => {
    mock.reset();
    if (aboveType) mock.setBlock(0, 65, 0, aboveType);
    const ev = { block: mock.blockAt(0, 64, 0), cancel: false };
    mock.components["laser_obelisk:obelisk"].beforeOnPlayerPlace(ev);
    return ev.cancel;
  };
  assert.equal(place(undefined), false, "air above: fine");
  assert.equal(place("minecraft:short_grass"), false, "grass above: fine");
  assert.equal(place("minecraft:stone"), true, "stone above: no");
});

await test("settings are read from the pack settings when the world loads", () => {
  Object.assign(mock.settings, { "laser_obelisk:range": 50, "laser_obelisk:spare_named_mobs": false });
  const s = O.readSettings();
  assert.equal(s.range, 50);
  assert.equal(s.spareNamedMobs, false);
  assert.equal(s.damage, 100, "unset ones keep the Java defaults");
  mock.settings["laser_obelisk:range"] = 500;
  assert.equal(O.readSettings().range, 64, "clamped like Java's config");
});

rmSync(out, { recursive: true, force: true });
rmSync(work, { recursive: true, force: true });
console.log(`\n${passed} checks passed`);
