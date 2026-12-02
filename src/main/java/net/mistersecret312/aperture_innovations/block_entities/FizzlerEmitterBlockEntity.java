package net.mistersecret312.aperture_innovations.block_entities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZone;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZones;
import net.mistersecret312.aperture_innovations.data.portal.PortalLink;
import net.mistersecret312.aperture_innovations.data.portal.raycast.PortalRayResult;
import net.mistersecret312.aperture_innovations.data.portal.raycast.PortalRaycaster;
import net.mistersecret312.aperture_innovations.data.portal.raycast.Segment;
import net.mistersecret312.aperture_innovations.entities.IFizzle;
import net.mistersecret312.aperture_innovations.init.BlockEntityInit;
import net.mistersecret312.aperture_innovations.items.PortalGunItem;
import net.mistersecret312.aperture_innovations.utilities.PortalUtilities;
import software.bernie.geckolib.animatable.GeoItem;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FizzlerEmitterBlockEntity extends BlockEntity
{
	public UUID fieldBox = UUID.randomUUID();

	public FizzlerEmitterBlockEntity(BlockPos pos, BlockState blockState)
	{
		super(BlockEntityInit.FIZZLER_EMITTER.get(), pos, blockState);
	}

	public static void tick(Level level, BlockPos pos, BlockState blockState,
							FizzlerEmitterBlockEntity fizzler)
	{

	}

	public void createField(BlockPos pos, Direction direction)
	{
		if(getLevel() == null)
			return;

		CollisionZone zone = CollisionZone.add(getLevel().dimension(),
												  new AABB(pos.relative(direction)).inflate(-0.49, 1, 1).move(0, 0, -1))
									 .isSolid(true).affectsCollision(false).doesSuffocate(false).rayTraces(true)
									 .withTrigger((entity, triggerZone) ->
										 {
											 if(entity instanceof IFizzle fizzle)
											 {
												 if(fizzle.getFizzlingTick() == -1)
													 fizzle.fizzle();
											 }
											 else if(entity instanceof Player player)
											 {
												 for(ItemStack stack : player.getInventory().items)
												 {
													 if(stack.getItem() instanceof PortalGunItem portalGun)
													 {
														 PortalLink link = PortalUtilities.getPortalLinks(entity.level()).get(portalGun.getUUID(stack, false));
														 if(link != null && (link.getPrimaryPortal().isOpen() || link.getSecondaryPortal().isOpen()))
														 {
															 link.reset(entity.level());
															 portalGun.setLastShotPortal(stack, -1);
															 portalGun.triggerAnim(player, GeoItem.getOrAssignId(stack, (ServerLevel) level), "main", "reset");
														 }
													 }
												 }
											 }
										 });
		fieldBox = zone.id();
		CollisionZones.put(zone);
	}

	public void destroyField()
	{
		CollisionZones.remove(fieldBox);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		super.loadAdditional(tag, registries);

		this.fieldBox = UUID.fromString(tag.getString("field_uuid"));
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		tag.putString("field_uuid", fieldBox.toString());

		super.saveAdditional(tag, registries);
	}
}
