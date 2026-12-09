package com.zacmods.laserobelisk.block;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;

import com.zacmods.laserobelisk.LaserObelisk;

public final class ModBlockEntities {
	public static final BlockEntityType<ObeliskBlockEntity> OBELISK = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			LaserObelisk.id("laser_obelisk"),
			FabricBlockEntityTypeBuilder.<ObeliskBlockEntity>create(ObeliskBlockEntity::new, ModBlocks.LASER_OBELISK).build()
	);

	private ModBlockEntities() {
	}

	public static void initialize() {
		// Loads the class so the block entity type is registered.
	}
}
