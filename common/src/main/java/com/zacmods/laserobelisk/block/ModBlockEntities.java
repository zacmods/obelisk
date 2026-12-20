package com.zacmods.laserobelisk.block;

import java.util.function.Supplier;

import net.minecraft.world.level.block.entity.BlockEntityType;

import com.zacmods.laserobelisk.Registrar;

public final class ModBlockEntities {
	public static Supplier<BlockEntityType<ObeliskBlockEntity>> OBELISK;

	private ModBlockEntities() {
	}

	public static void register(Registrar registrar) {
		OBELISK = registrar.blockEntity("laser_obelisk", ObeliskBlockEntity::new, ModBlocks.LASER_OBELISK);
	}
}
