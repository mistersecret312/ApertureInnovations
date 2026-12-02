package net.mistersecret312.aperture_innovations.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.mistersecret312.aperture_innovations.block_entities.HardLightBridgeEmitterBlockEntity;
import net.mistersecret312.aperture_innovations.block_entities.VitalApparatusVentBlockEntity;
import net.mistersecret312.aperture_innovations.init.BlockEntityInit;
import org.jetbrains.annotations.Nullable;

public class HardLightBridgeEmitterBlock extends BaseEntityBlock
{
	public static final MapCodec<HardLightBridgeEmitterBlock> CODEC = simpleCodec(HardLightBridgeEmitterBlock::new);

	public HardLightBridgeEmitterBlock(Properties properties)
	{
		super(properties);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
	{
		BlockEntity blockEntity = level.getBlockEntity(pos);
		if(blockEntity instanceof HardLightBridgeEmitterBlockEntity bridge)
			bridge.createBridge(pos, Direction.NORTH);
	}

	@Override
	public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest,
									   FluidState fluid)
	{
		BlockEntity blockEntity = level.getBlockEntity(pos);
		if(blockEntity instanceof HardLightBridgeEmitterBlockEntity bridge)
			bridge.destroyBridge();

		return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec()
	{
		return CODEC;
	}

	@Override
	public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType)
	{
		return createTickerHelper(blockEntityType, BlockEntityInit.HARD_LIGHT_BRIDGE_EMITTER.get(), HardLightBridgeEmitterBlockEntity::tick);
	}

	@SuppressWarnings("unchecked")
	@Nullable
	protected static <E extends BlockEntity, A extends BlockEntity> BlockEntityTicker<A> createTickerHelper(BlockEntityType<A> typeA, BlockEntityType<E> typeB, BlockEntityTicker<? super E> ticker) {
		return typeB == typeA ? (BlockEntityTicker<A>)ticker : null;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos blockPos, BlockState blockState)
	{
		return BlockEntityInit.HARD_LIGHT_BRIDGE_EMITTER.get().create(blockPos, blockState);
	}
}
