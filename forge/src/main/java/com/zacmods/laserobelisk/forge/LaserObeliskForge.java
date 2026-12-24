package com.zacmods.laserobelisk.forge;

import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.DeferredRegister;

import com.zacmods.laserobelisk.LaserObelisk;
import com.zacmods.laserobelisk.Registrar;
import com.zacmods.laserobelisk.block.ModBlocks;

/** Starts the mod on Forge. */
@Mod(LaserObelisk.MOD_ID)
public final class LaserObeliskForge {
	public LaserObeliskForge(FMLJavaModLoadingContext context) {
		LaserObelisk.init(FMLPaths.CONFIGDIR.get(), new ForgeRegistrar(context.getModBusGroup()));
		BuildCreativeModeTabContentsEvent.getBus(context.getModBusGroup()).addListener(LaserObeliskForge::addToCreativeTabs);
	}

	private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS || event.getTabKey() == CreativeModeTabs.COMBAT) {
			event.accept(ModBlocks.LASER_OBELISK_ITEM.get());
		}
	}

	private static final class ForgeRegistrar implements Registrar {
		private final DeferredRegister<SoundEvent> sounds = DeferredRegister.create(Registries.SOUND_EVENT, LaserObelisk.MOD_ID);
		private final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, LaserObelisk.MOD_ID);
		private final DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, LaserObelisk.MOD_ID);
		private final DeferredRegister<BlockEntityType<?>> blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LaserObelisk.MOD_ID);

		private ForgeRegistrar(BusGroup modBus) {
			sounds.register(modBus);
			blocks.register(modBus);
			items.register(modBus);
			blockEntities.register(modBus);
		}

		@Override
		public Supplier<SoundEvent> sound(String name, Supplier<SoundEvent> factory) {
			return sounds.register(name, factory);
		}

		@Override
		public Supplier<Block> block(String name, Supplier<Block> factory) {
			return blocks.register(name, factory);
		}

		@Override
		public Supplier<Item> item(String name, Supplier<Item> factory) {
			return items.register(name, factory);
		}

		@Override
		public <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name,
				BiFunction<BlockPos, BlockState, T> factory, Supplier<Block> block) {
			// Forge opens up the constructor that takes a set of blocks.
			return blockEntities.register(name, () -> new BlockEntityType<T>(factory::apply, Set.of(block.get())));
		}
	}
}
