package com.zacmods.laserobelisk;

import java.util.function.Supplier;

import net.minecraft.sounds.SoundEvent;

/**
 * The obelisk's own sound events. Their audio is defined in assets/laser_obelisk/sounds.json,
 * which re-pitches vanilla sound files, so the mod ships no audio of its own.
 */
public final class ModSounds {
	public static Supplier<SoundEvent> OBELISK_CHARGE;
	public static Supplier<SoundEvent> OBELISK_FIRE;
	public static Supplier<SoundEvent> OBELISK_SIZZLE;

	private ModSounds() {
	}

	static void register(Registrar registrar) {
		OBELISK_CHARGE = sound(registrar, "block.obelisk.charge");
		OBELISK_FIRE = sound(registrar, "block.obelisk.fire");
		OBELISK_SIZZLE = sound(registrar, "block.obelisk.sizzle");
	}

	private static Supplier<SoundEvent> sound(Registrar registrar, String name) {
		return registrar.sound(name, () -> SoundEvent.createVariableRangeEvent(LaserObelisk.id(name)));
	}
}
