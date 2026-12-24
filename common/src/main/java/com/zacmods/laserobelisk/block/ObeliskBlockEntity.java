package com.zacmods.laserobelisk.block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.zacmods.laserobelisk.ModDamageTypes;
import com.zacmods.laserobelisk.ModSounds;
import com.zacmods.laserobelisk.ObeliskConfig;

/**
 * The obelisk's brain. Each server tick it either counts down a cooldown, charges a shot at a
 * locked target, or (every few ticks) looks for the nearest hostile mob it can see.
 *
 * <p>Nothing here needs saving: if the chunk unloads mid-charge, the obelisk simply re-acquires
 * a target when it loads again.
 */
public class ObeliskBlockEntity extends BlockEntity {
	/** Outer beam colour: hot red. */
	private static final DustParticleOptions BEAM_OUTER = new DustParticleOptions(new Vector3f(1.0f, 0.165f, 0.078f), 1.4f);
	/** Inner beam colour: nearly white, so the beam reads as a laser rather than a red smear. */
	private static final DustParticleOptions BEAM_CORE = new DustParticleOptions(new Vector3f(1.0f, 0.902f, 0.824f), 0.7f);
	private static final double BEAM_STEP = 0.25;

	private LivingEntity target;
	private int chargeTicksLeft;
	private int cooldownTicksLeft;
	private final int scanOffset;

	public ObeliskBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.OBELISK.get(), pos, state);
		// Spread scans across ticks so many obelisks don't all search on the same tick.
		this.scanOffset = Math.floorMod(pos.hashCode(), 20);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ObeliskBlockEntity obelisk) {
		if (!(level instanceof ServerLevel serverLevel)) return;
		if (state.getValue(ObeliskBlock.HALF) != DoubleBlockHalf.LOWER) return;
		obelisk.tick(serverLevel, pos);
	}

	private void tick(ServerLevel level, BlockPos pos) {
		ObeliskConfig config = ObeliskConfig.get();

		if (cooldownTicksLeft > 0) {
			cooldownTicksLeft--;
			return;
		}

		// A redstone signal to either half switches the obelisk off.
		boolean disabled = level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.above());

		if (target != null) {
			if (disabled || !isValidTarget(level, target, config) || !canSee(level, target, config)) {
				cancelCharge(level, pos);
				return;
			}

			chargeTicksLeft--;
			showChargeEffects(level);

			if (chargeTicksLeft <= 0) {
				fire(level, pos, target, config);
			}

			return;
		}

		if (disabled) return;
		if ((level.getGameTime() + scanOffset) % config.scanIntervalTicks != 0) return;

		LivingEntity found = findTarget(level, config);

		if (found != null) {
			target = found;
			chargeTicksLeft = config.chargeTicks;
			setCrystalLit(level, pos, true);
			level.playSound(null, pos.above(), ModSounds.OBELISK_CHARGE.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
		}
	}

	// ---------------------------------------------------------------------------------------------
	// Targeting
	// ---------------------------------------------------------------------------------------------

	/** Where the beam comes from: the crystal near the top of the upper half. */
	private Vec3 crystalPos() {
		BlockPos pos = getBlockPos();
		return new Vec3(pos.getX() + 0.5, pos.getY() + 1.84, pos.getZ() + 0.5);
	}

	private LivingEntity findTarget(ServerLevel level, ObeliskConfig config) {
		Vec3 origin = crystalPos();
		AABB searchBox = new AABB(origin, origin).inflate(config.range);

		List<LivingEntity> candidates = new ArrayList<>(level.getEntitiesOfClass(
				LivingEntity.class,
				searchBox,
				entity -> isValidTarget(level, entity, config)
		));

		candidates.sort(Comparator.comparingDouble((LivingEntity entity) -> entity.distanceToSqr(origin)));

		for (LivingEntity candidate : candidates) {
			if (canSee(level, candidate, config)) {
				return candidate;
			}
		}

		return null;
	}

	private boolean isValidTarget(ServerLevel level, LivingEntity entity, ObeliskConfig config) {
		if (!entity.isAlive() || entity.isRemoved() || entity.level() != level) return false;
		if (entity instanceof Player) return false;
		if (entity.distanceToSqr(crystalPos()) > config.range * config.range) return false;

		String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();

		if (config.ignoredMobs.contains(id)) return false;
		if (config.spareNamedMobs && entity.hasCustomName()) return false;

		return entity instanceof Enemy || config.extraTargets.contains(id);
	}

	/** True if there is a clear line from the crystal to the mob's body or eyes. */
	private boolean canSee(ServerLevel level, LivingEntity entity, ObeliskConfig config) {
		return hasClearShot(level, entity, aimPoint(entity), config)
				|| hasClearShot(level, entity, entity.getEyePosition(), config);
	}

	private boolean hasClearShot(ServerLevel level, LivingEntity entity, Vec3 to, ObeliskConfig config) {
		Vec3 from = beamStart(to);
		ClipContext.Block mode = config.shootThroughGlass ? ClipContext.Block.VISUAL : ClipContext.Block.COLLIDER;
		HitResult hit = level.clip(new ClipContext(from, to, mode, ClipContext.Fluid.NONE, entity));
		return hit.getType() == HitResult.Type.MISS;
	}

	/** Starts the ray just outside the obelisk's own crystal so it doesn't hit itself. */
	private Vec3 beamStart(Vec3 to) {
		Vec3 origin = crystalPos();
		Vec3 direction = to.subtract(origin);

		if (direction.lengthSqr() < 1.0E-6) return origin;
		return origin.add(direction.normalize().scale(0.45));
	}

	private static Vec3 aimPoint(LivingEntity entity) {
		return entity.getBoundingBox().getCenter();
	}

	// ---------------------------------------------------------------------------------------------
	// Charging and firing
	// ---------------------------------------------------------------------------------------------

	private void showChargeEffects(ServerLevel level) {
		Vec3 crystal = crystalPos();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, crystal.x, crystal.y, crystal.z, 2, 0.18, 0.18, 0.18, 0.05);
		level.sendParticles(BEAM_OUTER, crystal.x, crystal.y, crystal.z, 2, 0.12, 0.12, 0.12, 0.0);
	}

	private void fire(ServerLevel level, BlockPos pos, LivingEntity victim, ObeliskConfig config) {
		Vec3 hitPoint = aimPoint(victim);
		drawBeam(level, beamStart(hitPoint), hitPoint);

		level.playSound(null, pos.above(), ModSounds.OBELISK_FIRE.get(), SoundSource.BLOCKS, 1.2f, 1.0f);
		level.playSound(null, hitPoint.x, hitPoint.y, hitPoint.z, ModSounds.OBELISK_SIZZLE.get(), SoundSource.HOSTILE, 1.0f, 1.0f);

		level.sendParticles(ParticleTypes.LAVA, hitPoint.x, hitPoint.y, hitPoint.z, 4, 0.2, 0.2, 0.2, 0.0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, hitPoint.x, hitPoint.y, hitPoint.z, 8, 0.25, 0.3, 0.25, 0.02);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hitPoint.x, hitPoint.y, hitPoint.z, 12, 0.3, 0.3, 0.3, 0.3);

		victim.hurt(ModDamageTypes.laser(level), config.damage);

		target = null;
		chargeTicksLeft = 0;
		cooldownTicksLeft = config.cooldownTicks;
		setCrystalLit(level, pos, false);
	}

	/** Draws the laser as a dense line of dust particles with a bright core. */
	private static void drawBeam(ServerLevel level, Vec3 from, Vec3 to) {
		Vec3 delta = to.subtract(from);
		double length = delta.length();
		if (length < 1.0E-3) return;

		Vec3 step = delta.scale(BEAM_STEP / length);
		int steps = (int) Math.ceil(length / BEAM_STEP);
		Vec3 point = from;

		for (int i = 0; i <= steps; i++) {
			level.sendParticles(BEAM_OUTER, point.x, point.y, point.z, 1, 0.02, 0.02, 0.02, 0.0);
			if (i % 2 == 0) {
				level.sendParticles(BEAM_CORE, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
			point = point.add(step);
		}
	}

	private void cancelCharge(ServerLevel level, BlockPos pos) {
		target = null;
		chargeTicksLeft = 0;
		setCrystalLit(level, pos, false);
	}

	private static void setCrystalLit(ServerLevel level, BlockPos pos, boolean lit) {
		BlockPos upper = pos.above();
		BlockState upperState = level.getBlockState(upper);

		if (upperState.getBlock() instanceof ObeliskBlock
				&& upperState.getValue(ObeliskBlock.HALF) == DoubleBlockHalf.UPPER
				&& upperState.getValue(ObeliskBlock.LIT) != lit) {
			level.setBlock(upper, upperState.setValue(ObeliskBlock.LIT, lit), Block.UPDATE_ALL);
		}
	}
}
