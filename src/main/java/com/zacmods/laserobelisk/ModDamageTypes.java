package com.zacmods.laserobelisk;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

/**
 * The laser's damage type is defined in data/laser_obelisk/damage_type/laser.json.
 */
public final class ModDamageTypes {
	public static final ResourceKey<DamageType> LASER = ResourceKey.create(Registries.DAMAGE_TYPE, LaserObelisk.id("laser"));

	private ModDamageTypes() {
	}

	public static DamageSource laser(Level level) {
		return new DamageSource(
				level.registryAccess()
						.lookupOrThrow(Registries.DAMAGE_TYPE)
						.get(LASER.identifier())
						.orElseThrow());
	}
}
