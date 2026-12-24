package com.zacmods.laserobelisk.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A two-block-tall obelisk. The lower half holds the block entity that does the targeting;
 * the upper half carries the crystal, which lights up while a shot is charging.
 */
public class ObeliskBlock extends BaseEntityBlock {
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	/** Block flags: 1 (neighbor update) + 2 (send to clients) + 32 (no drops). */
	private static final int REMOVE_WITHOUT_DROPS = 35;
	/** Level event that shows block-breaking particles and plays the break sound. */
	private static final int BREAK_PARTICLES_EVENT = 2001;

	private static final VoxelShape LOWER_SHAPE = Shapes.or(
			Block.box(1, 0, 1, 15, 3, 15),   // plinth
			Block.box(2, 3, 2, 14, 5, 14),   // step
			Block.box(4, 5, 4, 12, 16, 12)   // shaft
	);
	private static final VoxelShape UPPER_SHAPE = Shapes.or(
			Block.box(4.5, 0, 4.5, 11.5, 8, 11.5), // shaft
			Block.box(5, 8, 5, 11, 12, 11),        // neck
			Block.box(6, 12, 6, 10, 15, 10)        // crystal housing
	);

	// Before 26.3 every block declares a codec.
	public static final MapCodec<ObeliskBlock> CODEC = simpleCodec(ObeliskBlock::new);

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	public ObeliskBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState()
				.setValue(HALF, DoubleBlockHalf.LOWER)
				.setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HALF, LIT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_SHAPE : UPPER_SHAPE;
	}

	/** In this version a block with a block entity is invisible unless it asks to be drawn with its model. */
	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	// ---------------------------------------------------------------------------------------------
	// Placing and breaking the two halves together (same approach vanilla doors use)
	// ---------------------------------------------------------------------------------------------

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		Level level = context.getLevel();

		if (pos.getY() < level.getMaxY() && level.getBlockState(pos.above()).canBeReplaced(context)) {
			return defaultBlockState();
		}

		return null; // No room for the top half.
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack itemStack) {
		super.setPlacedBy(level, pos, state, by, itemStack);
		level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess scheduledTickAccess,
			BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		DoubleBlockHalf half = state.getValue(HALF);
		boolean neighborIsOtherHalf = direction.getAxis() == Direction.Axis.Y
				&& (half == DoubleBlockHalf.LOWER) == (direction == Direction.UP);

		if (neighborIsOtherHalf) {
			// If the matching half disappeared, this half goes too (the lower half drops the item).
			if (neighborState.is(this) && neighborState.getValue(HALF) != half) {
				return state;
			}

			return Blocks.AIR.defaultBlockState();
		}

		return super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		// Breaking the top half in creative or without the right tool would otherwise make the bottom half drop an item.
		if (!level.isClientSide() && (player.isCreative() || !player.hasCorrectToolForDrops(state)) && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			BlockPos below = pos.below();
			BlockState belowState = level.getBlockState(below);

			if (belowState.is(this) && belowState.getValue(HALF) == DoubleBlockHalf.LOWER) {
				level.setBlock(below, Blocks.AIR.defaultBlockState(), REMOVE_WITHOUT_DROPS);
				level.levelEvent(player, BREAK_PARTICLES_EVENT, below, Block.getId(belowState));
			}
		}

		return super.playerWillDestroy(level, pos, state, player);
	}

	// ---------------------------------------------------------------------------------------------
	// Block entity (lower half only)
	// ---------------------------------------------------------------------------------------------

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new ObeliskBlockEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || state.getValue(HALF) != DoubleBlockHalf.LOWER) {
			return null; // All targeting and damage happen on the server.
		}

		return createTickerHelper(type, ModBlockEntities.OBELISK.get(), ObeliskBlockEntity::serverTick);
	}
}
