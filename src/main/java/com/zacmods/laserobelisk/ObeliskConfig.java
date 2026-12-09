package com.zacmods.laserobelisk;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Settings stored in {@code config/laser_obelisk.json}. The file is created with
 * defaults on first launch; edit it and restart the game (or server) to apply changes.
 */
public final class ObeliskConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static ObeliskConfig instance = new ObeliskConfig();

	/** How far (in blocks, measured from the crystal) the obelisk can see and shoot. */
	public double range = 24.0;

	/** Laser damage per shot. Most hostile mobs have 20-40 health, so the default is a one-shot kill. */
	public float damage = 100.0f;

	/** Ticks spent charging before each shot (20 ticks = 1 second). */
	public int chargeTicks = 20;

	/** Ticks to wait after firing before the obelisk can start charging again. */
	public int cooldownTicks = 30;

	/** How often (in ticks) an idle obelisk looks for new targets. */
	public int scanIntervalTicks = 5;

	/** If true, mobs that have been given a name tag are left alone. */
	public boolean spareNamedMobs = true;

	/** If true, the laser passes through glass and other see-through blocks. */
	public boolean shootThroughGlass = true;

	/** Entity IDs that will never be targeted, for example "minecraft:enderman". */
	public List<String> ignoredMobs = new ArrayList<>();

	/** Extra entity IDs to target even though they are not normally hostile, for example "minecraft:wolf". */
	public List<String> extraTargets = new ArrayList<>();

	public static ObeliskConfig get() {
		return instance;
	}

	static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(LaserObelisk.MOD_ID + ".json");

		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				ObeliskConfig loaded = GSON.fromJson(reader, ObeliskConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			} catch (Exception e) {
				LaserObelisk.LOGGER.error("Could not read {}, using default settings", path, e);
			}
		}

		instance.sanitize();
		save(path);
	}

	private void sanitize() {
		range = Math.clamp(range, 1.0, 64.0);
		damage = Math.max(0.0f, damage);
		chargeTicks = Math.max(1, chargeTicks);
		cooldownTicks = Math.max(0, cooldownTicks);
		scanIntervalTicks = Math.max(1, scanIntervalTicks);
		if (ignoredMobs == null) ignoredMobs = new ArrayList<>();
		if (extraTargets == null) extraTargets = new ArrayList<>();
	}

	private static void save(Path path) {
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(instance, writer);
			}
		} catch (IOException e) {
			LaserObelisk.LOGGER.error("Could not write {}", path, e);
		}
	}
}
