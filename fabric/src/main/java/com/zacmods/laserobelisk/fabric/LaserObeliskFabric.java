package com.zacmods.laserobelisk.fabric;

import java.util.function.BiFunction;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;

import com.zacmods.laserobelisk.LaserObelisk;
import com.zacmods.laserobelisk.Registrar;
import com.zacmods.laserobelisk.block.ModBlocks;

/** Starts the mod on Fabric. */
public class LaserObeliskFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		LaserObelisk.init(FabricLoader.getInstance().getConfigDir(), new FabricRegistrar());
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(tab -> tab.accept(ModBlocks.LASER_OBELISK_ITEM.get()));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(tab -> tab.accept(ModBlocks.LASER_OBELISK_ITEM.get()));
	}

	private static final class FabricRegistrar implements Registrar {
		private static <R, T extends R> Supplier<T> register(Registry<R> registry, String name, T value) {
			T registered = Registry.register(registry, LaserObelisk.id(name), value);
			return () -> registered;
		}

		@Override
		public Supplier<SoundEvent> sound(String name, Supplier<SoundEvent> factory) {
			return register(BuiltInRegistries.SOUND_EVENT, name, factory.get());
		}

		@Override
		public Supplier<Block> block(String name, Supplier<Block> factory) {
			return register(BuiltInRegistries.BLOCK, name, factory.get());
		}

		@Override
		public Supplier<Item> item(String name, Supplier<Item> factory) {
			return register(BuiltInRegistries.ITEM, name, factory.get());
		}

		@Override
		public <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name,
				BiFunction<BlockPos, BlockState, T> factory, Supplier<Block> block) {
			BlockEntityType<T> type = FabricBlockEntityTypeBuilder.<T>create(factory::apply, block.get()).build();
			return register(BuiltInRegistries.BLOCK_ENTITY_TYPE, name, type);
		}
	}
}
