package com.zacmods.laserobelisk.block;

import java.util.function.Supplier;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import com.zacmods.laserobelisk.LaserObelisk;
import com.zacmods.laserobelisk.Registrar;

public final class ModBlocks {
	public static Supplier<Block> LASER_OBELISK;
	public static Supplier<Item> LASER_OBELISK_ITEM;

	private ModBlocks() {
	}

	public static void register(Registrar registrar) {
		LASER_OBELISK = registrar.block("laser_obelisk", () -> new ObeliskBlock(BlockBehaviour.Properties.of()
				.mapColor(MapColor.COLOR_BLACK)
				.strength(8.0f, 1200.0f) // Blast resistance like obsidian, so creepers can't knock it over.
				.requiresCorrectToolForDrops()
				.sound(SoundType.NETHERITE_BLOCK)
				.noOcclusion()
				.pushReaction(PushReaction.BLOCK)
				.lightLevel(ModBlocks::lightLevel)));

		LASER_OBELISK_ITEM = registrar.item("laser_obelisk", () -> new BlockItem(LASER_OBELISK.get(),
				new Item.Properties()));
	}

	/** The crystal glows faintly while idle and brightly while charging a shot. */
	private static int lightLevel(BlockState state) {
		if (state.getValue(ObeliskBlock.HALF) != DoubleBlockHalf.UPPER) return 0;
		return state.getValue(ObeliskBlock.LIT) ? 15 : 6;
	}
}
