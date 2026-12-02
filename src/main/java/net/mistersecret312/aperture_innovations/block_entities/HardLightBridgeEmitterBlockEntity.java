package net.mistersecret312.aperture_innovations.block_entities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZone;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZones;
import net.mistersecret312.aperture_innovations.data.portal.raycast.*;
import net.mistersecret312.aperture_innovations.init.BlockEntityInit;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class HardLightBridgeEmitterBlockEntity extends BlockEntity
{
	public List<UUID> bridgeSegments = new ArrayList<>();

	public HardLightBridgeEmitterBlockEntity(BlockPos pos, BlockState blockState)
	{
		super(BlockEntityInit.HARD_LIGHT_BRIDGE_EMITTER.get(), pos, blockState);
	}

	public static void tick(Level level, BlockPos pos, BlockState blockState,
							HardLightBridgeEmitterBlockEntity bridge)
	{
		PortalRayResult result = PortalRaycaster.raycast(level,
				pos.relative(Direction.NORTH).getCenter(), Vec3.atLowerCornerOf(Direction.NORTH.getNormal()),
				64, null);

		List<Segment> segments = result.segments();
		if(segments.size() != bridge.bridgeSegments.size())
		{
			bridge.destroyBridge();
			bridge.createBridge(pos, Direction.NORTH);
		}

		for(int i = 0; i < bridge.bridgeSegments.size(); i++)
		{
			CollisionZone zone = CollisionZones.get(bridge.bridgeSegments.get(i));
			Segment segment = segments.get(i);

			AABB aabb = new AABB(segment.start(), segment.end()).inflate(0.5, 0.025, 0.5);
			if(zone != null && !zone.box().equals(aabb))
			{
				bridge.destroyBridge();
				bridge.createBridge(pos, Direction.NORTH);
			}
		}
	}

	public void createBridge(BlockPos pos, Direction direction)
	{
		PortalRayResult result = PortalRaycaster.raycast(level,
				pos.relative(direction).getCenter(), Vec3.atLowerCornerOf(direction.getNormal()),
				64, null);

		List<Segment> segments = result.segments();
		for(Segment segment : segments)
		{
			CollisionZone zone = CollisionZone.add(segment.dimension(), new AABB(segment.start(), segment.end()).inflate(0.5, 0.025, 0.5))
						 .doesSuffocate(false).rayTraces(false);
			bridgeSegments.add(zone.id());
			CollisionZones.put(zone);
		}
	}

	public void destroyBridge()
	{
		for(UUID uuid : bridgeSegments)
			CollisionZones.remove(uuid);

		bridgeSegments.clear();
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		super.loadAdditional(tag, registries);

		bridgeSegments.clear();
		ListTag segments = tag.getList("bridge_segments", Tag.TAG_STRING);
		for(Tag segment : segments)
			bridgeSegments.add(UUID.fromString(segment.getAsString()));
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		ListTag segments = new ListTag();
		for(UUID uuid : bridgeSegments)
			segments.add(StringTag.valueOf(uuid.toString()));
		tag.put("bridge_segments", segments);

		super.saveAdditional(tag, registries);
	}
}
