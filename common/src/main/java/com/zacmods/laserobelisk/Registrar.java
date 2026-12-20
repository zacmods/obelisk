package com.zacmods.laserobelisk;

import java.util.function.BiFunction;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How the shared code registers things. Fabric registers right away, while NeoForge waits for its
 * registry events, so everything comes back as a Supplier to call once the game has loaded.
 */
public interface Registrar {
	Supplier<SoundEvent> sound(String name, Supplier<SoundEvent> factory);

	Supplier<Block> block(String name, Supplier<Block> factory);

	Supplier<Item> item(String name, Supplier<Item> factory);

	<T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name,
			BiFunction<BlockPos, BlockState, T> factory, Supplier<Block> block);
}
