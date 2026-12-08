"""Builds the Laser Obelisk Bedrock add-on (behavior pack + resource pack) as Laser-Obelisk.mcaddon.

Usage: python3 bedrock/build_packs.py <output_dir>

Everything visual comes from the Java mod's assets, kept in bedrock/java/ (copied from the 1.0.0 jar): the block
models become Bedrock block geometry box for box, with the same textures, and the recipe and name carry over.
"""
import json
import os
import shutil
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
JAVA = os.path.join(HERE, "java")
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "build")
NS = "laser_obelisk"
ID = f"{NS}:laser_obelisk"
BP = os.path.join(OUT, "Laser Obelisk BP")
RP = os.path.join(OUT, "Laser Obelisk RP")

VERSION = "1.0.0"
MIN_ENGINE = "1.26.60"
# Keep these the same in every release, or worlds lose the packs.
BP_UUID, BP_DATA_UUID, BP_SCRIPT_UUID = "7c19b9d2-dde3-4fbf-9dc3-f2cbb030186b", "aa442a8c-534f-444c-9a2f-06a2a58ebf59", "530d8aa3-ed59-46c8-962d-dc5927423d64"
RP_UUID, RP_DATA_UUID = "a9939504-ef14-4723-b94b-4acbc378aaa9", "3077b5f1-b713-4f85-bf2e-6ddab89e158f"
SERVER_API = "2.11.0"


def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


for d in (BP, RP):
    shutil.rmtree(d, ignore_errors=True)
lang_java = json.load(open(os.path.join(JAVA, "lang", "en_us.json")))
NAME = lang_java["block.laser_obelisk.laser_obelisk"]

# ================================================================== geometry from the Java block models
TEXTURE_OF = {"#stone": "*", "#trim": "trim", "#crystal": "crystal"}  # Java texture variable -> material instance
# Java's default UVs for a face, from the element's corners (as Minecraft computes them when a model gives none).
def java_uv(face, f, t):
    return {
        "down": (f[0], 16 - t[2], t[0], 16 - f[2]),
        "up": (f[0], f[2], t[0], t[2]),
        "north": (16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]),
        "south": (f[0], 16 - t[1], t[0], 16 - f[1]),
        "west": (f[2], 16 - t[1], t[2], 16 - f[1]),
        "east": (16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]),
    }[face]


# Bedrock block geometry mirrors X relative to Java models (as Blockbench converts them): Java x -> Bedrock 8 - x,
# so Java's east face is Bedrock's west. (The obelisk is symmetric, but this keeps it exact.)
BEDROCK_FACE = {"north": "north", "south": "south", "east": "west", "west": "east", "up": "up", "down": "down"}


def geometry(model_name, identifier):
    model = json.load(open(os.path.join(JAVA, "models", "block", f"{model_name}.json")))
    cubes = []
    for el in model["elements"]:
        f, t = el["from"], el["to"]
        uv = {}
        for face, spec in el["faces"].items():
            u0, v0, u1, v1 = spec.get("uv") or java_uv(face, f, t)
            entry = {"uv": [u0, v0], "uv_size": [u1 - u0, v1 - v0]}
            instance = TEXTURE_OF[spec["texture"]]
            if instance != "*":
                entry["material_instance"] = instance
            uv[BEDROCK_FACE[face]] = entry
        cubes.append({"origin": [8 - t[0], f[1], f[2] - 8], "size": [t[0] - f[0], t[1] - f[1], t[2] - f[2]], "uv": uv})
    return {"format_version": "1.16.0", "minecraft:geometry": [{
        "description": {"identifier": identifier, "texture_width": 16, "texture_height": 16,
                        "visible_bounds_width": 2, "visible_bounds_height": 2.5, "visible_bounds_offset": [0, 0.75, 0]},
        "bones": [{"name": "obelisk", "pivot": [0, 0, 0], "cubes": cubes}]}]}


w(os.path.join(RP, "models", "blocks", "laser_obelisk_lower.geo.json"), geometry("laser_obelisk_lower", f"geometry.{NS}.lower"))
w(os.path.join(RP, "models", "blocks", "laser_obelisk_upper.geo.json"), geometry("laser_obelisk_upper", f"geometry.{NS}.upper"))
# The lit upper model is the same shape with the lit crystal texture and full light: the block's lit permutation.


# Collision and selection shapes: ObeliskBlock's LOWER_SHAPE and UPPER_SHAPE (boxes in pixels).
def boxes(spec):
    return [{"origin": [x0 - 8, y0, z0 - 8], "size": [x1 - x0, y1 - y0, z1 - z0]} for x0, y0, z0, x1, y1, z1 in spec]


LOWER_SHAPE = [(1, 0, 1, 15, 3, 15), (2, 3, 2, 14, 5, 14), (4, 5, 4, 12, 16, 12)]
UPPER_SHAPE = [(4.5, 0, 4.5, 11.5, 8, 11.5), (5, 8, 5, 11, 12, 11), (6, 12, 6, 10, 15, 10)]


def bounds(spec):
    x0 = min(b[0] for b in spec); y0 = min(b[1] for b in spec); z0 = min(b[2] for b in spec)
    x1 = max(b[3] for b in spec); y1 = max(b[4] for b in spec); z1 = max(b[5] for b in spec)
    return {"origin": [x0 - 8, y0, z0 - 8], "size": [x1 - x0, y1 - y0, z1 - z0]}


# ================================================================== behavior pack
def materials(crystal_texture, crystal_glows):
    crystal = {"texture": crystal_texture, "render_method": "opaque"}
    if crystal_glows:
        crystal.update({"ambient_occlusion": 0, "face_dimming": False})  # glows: no shading
    return {
        "*": {"texture": f"{NS}_stone", "render_method": "opaque"},
        "trim": {"texture": f"{NS}_trim", "render_method": "opaque"},
        "crystal": crystal,
    }


PART = "q.block_state('minecraft:multi_block_part')"
w(os.path.join(BP, "blocks", "laser_obelisk.json"), {
    "format_version": "1.26.60",
    "minecraft:block": {
        "description": {
            "identifier": ID,
            "menu_category": {"category": "none"},  # the item below stands in for it
            "states": {f"{NS}:lit": {"values": {"min": 0, "max": 1}}},  # 1 while charging
            # Two blocks tall, placed and broken together like a door: part 0 is the lower half, part 1 the upper.
            "traits": {"minecraft:multi_block": {"enabled_states": ["minecraft:multi_block_part"], "direction": "up", "parts": 2}},
        },
        "components": {
            f"{NS}:obelisk": {},
            "minecraft:display_name": f"tile.{ID}.name",
            # Java: strength 8 / 1200, needs an iron pickaxe, can't be pushed, netherite sounds, no occlusion.
            "minecraft:destructible_by_mining": {"seconds_to_destroy": 8},
            "minecraft:destructible_by_explosion": {"explosion_resistance": 1200},
            "minecraft:tags": ["minecraft:is_pickaxe_item_destructible", "minecraft:iron_tier_destructible"],
            "minecraft:movable": {"movement_type": "immovable"},
            "minecraft:sound": {"sound": "netherite"},
            "minecraft:map_color": "#191919",
            "minecraft:light_dampening": 0,
            "minecraft:redstone_consumer": {"min_power": 1},
            # The script drops the obelisk (only for an iron pickaxe or better), so neither half has its own loot.
            "minecraft:loot": "loot_tables/empty.json",
            "minecraft:material_instances": materials(f"{NS}_crystal", False),
        },
        "permutations": [
            {"condition": f"{PART} == 0", "components": {
                "minecraft:geometry": f"geometry.{NS}.lower",
                "minecraft:collision_box": boxes(LOWER_SHAPE),
                "minecraft:selection_box": bounds(LOWER_SHAPE),
                "minecraft:tick": {"interval_range": [1, 1], "looping": True},
            }},
            {"condition": f"{PART} == 1", "components": {
                "minecraft:geometry": f"geometry.{NS}.upper",
                "minecraft:collision_box": boxes(UPPER_SHAPE),
                "minecraft:selection_box": bounds(UPPER_SHAPE),
                "minecraft:light_emission": 6,
            }},
            {"condition": f"{PART} == 1 && q.block_state('{NS}:lit') == 1", "components": {
                "minecraft:light_emission": 15,
                "minecraft:material_instances": materials(f"{NS}_crystal_lit", True),
            }},
        ],
    },
})
w(os.path.join(BP, "items", "laser_obelisk.json"), {
    "format_version": "1.26.60",
    "minecraft:item": {
        "description": {"identifier": ID, "menu_category": {"category": "items", "group": "minecraft:itemGroup.name.redstone"}},
        "components": {
            "minecraft:icon": {"textures": {"default": NS}},
            "minecraft:display_name": {"value": f"tile.{ID}.name"},
            "minecraft:block_placer": {"block": ID, "replace_block_item": True},
            "minecraft:max_stack_size": 64,
        },
    },
})
java_recipe = json.load(open(os.path.join(JAVA, "recipe.json")))
w(os.path.join(BP, "recipes", "laser_obelisk.json"), {"format_version": "1.20.10", "minecraft:recipe_shaped": {
    "description": {"identifier": ID}, "tags": ["crafting_table"], "pattern": java_recipe["pattern"],
    "key": {k: {"item": v} for k, v in java_recipe["key"].items()},
    "unlock": [{"item": "minecraft:redstone_block"}, {"item": "minecraft:obsidian"}],
    "result": {"item": ID}}})
os.makedirs(os.path.join(BP, "scripts"), exist_ok=True)
shutil.copy(os.path.join(HERE, "scripts", "main.js"), os.path.join(BP, "scripts", "main.js"))
shutil.copy(os.path.join(JAVA, "icon.png"), os.path.join(BP, "pack_icon.png"))
w(os.path.join(BP, "manifest.json"), {
    "format_version": 3,
    "header": {"name": "Laser Obelisk", "description": "A two-block laser tower that vaporizes hostile mobs in range. By ZacMods.",
               "uuid": BP_UUID, "version": VERSION, "min_engine_version": MIN_ENGINE},
    "modules": [{"type": "data", "uuid": BP_DATA_UUID, "version": VERSION},
                {"type": "script", "language": "javascript", "uuid": BP_SCRIPT_UUID, "version": VERSION, "entry": "scripts/main.js"}],
    "dependencies": [{"uuid": RP_UUID, "version": VERSION}, {"module_name": "@minecraft/server", "version": SERVER_API}],
    "metadata": {"authors": ["ZacMods"], "license": "MIT"},
    # The Java mod's config file, as world settings (Behavior Packs > Laser Obelisk > settings). Read when the world loads.
    "settings": [
        {"type": "label", "text": "Laser Obelisk settings for this world. They take effect the next time the world loads."},
        {"type": "slider", "name": f"{NS}:range", "text": "Range (blocks)", "min": 1, "max": 64, "step": 1, "default": 24},
        {"type": "slider", "name": f"{NS}:damage", "text": "Damage per shot (100 vaporizes nearly anything)", "min": 5, "max": 100, "step": 5, "default": 100},
        {"type": "slider", "name": f"{NS}:charge_ticks", "text": "Charge time (ticks, 20 = 1 second)", "min": 1, "max": 100, "step": 1, "default": 20},
        {"type": "slider", "name": f"{NS}:cooldown_ticks", "text": "Cooldown after firing (ticks)", "min": 0, "max": 200, "step": 5, "default": 30},
        {"type": "toggle", "name": f"{NS}:spare_named_mobs", "text": "Spare mobs with a name tag", "default": True},
        {"type": "toggle", "name": f"{NS}:shoot_through_glass", "text": "Shoot through glass", "default": True},
    ],
})

# ================================================================== resource pack
TEX = os.path.join(JAVA, "textures")
os.makedirs(os.path.join(RP, "textures", "blocks"), exist_ok=True)
os.makedirs(os.path.join(RP, "textures", "items"), exist_ok=True)
terrain = {}
for name in ("obelisk_stone", "obelisk_trim", "obelisk_crystal", "obelisk_crystal_lit"):
    shutil.copy(os.path.join(TEX, "block", f"{name}.png"), os.path.join(RP, "textures", "blocks", f"{NS}_{name}.png"))
    terrain[f"{NS}_{name.replace('obelisk_', '')}"] = {"textures": f"textures/blocks/{NS}_{name}"}
w(os.path.join(RP, "textures", "terrain_texture.json"), {"resource_pack_name": NS, "texture_name": "atlas.terrain", "padding": 8, "num_mip_levels": 4, "texture_data": terrain})
shutil.copy(os.path.join(TEX, "item", "laser_obelisk.png"), os.path.join(RP, "textures", "items", f"{NS}.png"))
w(os.path.join(RP, "textures", "item_texture.json"), {"resource_pack_name": NS, "texture_name": "atlas.items",
                                                     "texture_data": {NS: {"textures": f"textures/items/{NS}"}}})


def dust(identifier, color, size, per_block, spread):
    """Red dust laid along the beam: the emitter is placed at the start, v.dir and v.len say where the beam goes."""
    return {"format_version": "1.10.0", "particle_effect": {
        "description": {"identifier": identifier, "basic_render_parameters": {"material": "particles_alpha", "texture": "textures/particle/particles"}},
        "components": {
            "minecraft:emitter_rate_instant": {"num_particles": f"math.ceil(v.len * {per_block})"},
            "minecraft:emitter_lifetime_once": {"active_time": 0.05},
            "minecraft:emitter_shape_point": {"offset": [
                f"v.dir.x * v.len * v.particle_random_1 + math.random(-{spread}, {spread})",
                f"v.dir.y * v.len * v.particle_random_1 + math.random(-{spread}, {spread})",
                f"v.dir.z * v.len * v.particle_random_1 + math.random(-{spread}, {spread})"]},
            "minecraft:particle_lifetime_expression": {"max_lifetime": "0.6 + v.particle_random_2 * 0.4"},
            "minecraft:particle_appearance_billboard": {
                "size": [size, size], "facing_camera_mode": "lookat_xyz",
                "uv": {"texture_width": 128, "texture_height": 128, "uv": [0, 0], "uv_size": [1, 1], "flipbook": {
                    "base_UV": [56, 0], "size_UV": [8, 8], "step_UV": [-8, 0], "frames_per_second": 8, "max_frame": 8, "stretch_to_lifetime": True}}},
            "minecraft:particle_appearance_tinting": {"color": color},
        }}}


# Java: outer dust #FF2A14 at 1.4 every 0.25 blocks, a pale core #FFE6D2 at 0.7 every 0.5 blocks.
w(os.path.join(RP, "particles", "beam.json"), dust(f"{NS}:beam", [1.0, 0.165, 0.078, 1.0], 0.14, 4, 0.02))
w(os.path.join(RP, "particles", "beam_core.json"), dust(f"{NS}:beam_core", [1.0, 0.902, 0.824, 1.0], 0.07, 2, 0))
charge = dust(f"{NS}:charge", [1.0, 0.165, 0.078, 1.0], 0.12, 1, 0.12)
charge["particle_effect"]["components"]["minecraft:emitter_rate_instant"] = {"num_particles": 2}
charge["particle_effect"]["components"]["minecraft:emitter_shape_point"] = {"offset": ["math.random(-0.12, 0.12)", "math.random(-0.12, 0.12)", "math.random(-0.12, 0.12)"]}
w(os.path.join(RP, "particles", "charge.json"), charge)

os.makedirs(os.path.join(RP, "texts"), exist_ok=True)
with open(os.path.join(RP, "texts", "en_US.lang"), "w") as f:
    f.write(f"tile.{ID}.name={NAME}\nitem.{ID}.name={NAME}\n")
w(os.path.join(RP, "texts", "languages.json"), ["en_US"])
shutil.copy(os.path.join(JAVA, "icon.png"), os.path.join(RP, "pack_icon.png"))
w(os.path.join(RP, "manifest.json"), {
    "format_version": 2,
    "header": {"name": "Laser Obelisk (Resources)", "description": "Models, textures and beam effects for Laser Obelisk. By ZacMods.",
               "uuid": RP_UUID, "version": [1, 0, 0], "min_engine_version": [1, 26, 60]},
    "modules": [{"type": "resources", "uuid": RP_DATA_UUID, "version": [1, 0, 0]}],
    "metadata": {"authors": ["ZacMods"], "license": "MIT"}})

addon = os.path.join(OUT, "Laser-Obelisk.mcaddon")
with zipfile.ZipFile(addon, "w", zipfile.ZIP_DEFLATED) as z:
    for pack in (BP, RP):
        for root, _, names in os.walk(pack):
            for n in sorted(names):
                full = os.path.join(root, n)
                z.write(full, os.path.relpath(full, OUT))
print(f"built {addon}")
