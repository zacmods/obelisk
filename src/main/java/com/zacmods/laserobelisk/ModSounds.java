package com.zacmods.laserobelisk;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * The obelisk's own sound events. Their audio is defined in assets/laser_obelisk/sounds.json,
 * which re-pitches vanilla sound files, so the mod ships no audio of its own.
 */
public final class ModSounds {
	public static final SoundEvent OBELISK_CHARGE = register("block.obelisk.charge");
	public static final SoundEvent OBELISK_FIRE = register("block.obelisk.fire");
	public static final SoundEvent OBELISK_SIZZLE = register("block.obelisk.sizzle");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = LaserObelisk.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void initialize() {
		// Loads the class so the static fields above are registered.
	}
}
