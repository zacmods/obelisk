package com.zacmods.laserobelisk;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;

import net.fabricmc.api.ModInitializer;

import com.zacmods.laserobelisk.block.ModBlockEntities;
import com.zacmods.laserobelisk.block.ModBlocks;

/**
 * Laser Obelisk: a two-block-tall laser tower that vaporizes hostile mobs in range.
 */
public class LaserObelisk implements ModInitializer {
	public static final String MOD_ID = "laser_obelisk";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ObeliskConfig.load();
		ModSounds.initialize();
		ModBlocks.initialize();
		ModBlockEntities.initialize();
		LOGGER.info("Laser Obelisk charged and ready (range {} blocks).", ObeliskConfig.get().range);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
