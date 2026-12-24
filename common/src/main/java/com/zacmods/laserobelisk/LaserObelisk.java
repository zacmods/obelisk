package com.zacmods.laserobelisk;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.ResourceLocation;

import com.zacmods.laserobelisk.block.ModBlockEntities;
import com.zacmods.laserobelisk.block.ModBlocks;

/**
 * Laser Obelisk: a two-block-tall laser tower that vaporizes hostile mobs in range.
 * Each mod loader's entrypoint calls {@link #init}.
 */
public final class LaserObelisk {
	public static final String MOD_ID = "laser_obelisk";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private LaserObelisk() {
	}

	public static void init(Path configDir, Registrar registrar) {
		ObeliskConfig.load(configDir);
		ModSounds.register(registrar);
		ModBlocks.register(registrar);
		ModBlockEntities.register(registrar);
		LOGGER.info("Laser Obelisk charged and ready (range {} blocks).", ObeliskConfig.get().range);
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
