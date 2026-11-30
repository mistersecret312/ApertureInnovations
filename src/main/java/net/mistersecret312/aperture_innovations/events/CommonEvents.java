package net.mistersecret312.aperture_innovations.events;

import com.mojang.datafixers.util.Pair;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mistersecret312.aperture_innovations.ApertureInnovations;
import net.mistersecret312.aperture_innovations.block_entities.AntlineBlockEntity;
import net.mistersecret312.aperture_innovations.block_entities.AntlineOutputBlockEntity;
import net.mistersecret312.aperture_innovations.block_entities.AntlineTimerBlockEntity;
import net.mistersecret312.aperture_innovations.block_entities.VitalApparatusVentBlockEntity;
import net.mistersecret312.aperture_innovations.block_entities.multiblock.MasterBlockEntity;
import net.mistersecret312.aperture_innovations.blocks.AntlineOutputBlock;
import net.mistersecret312.aperture_innovations.blocks.AntlineTimerBlock;
import net.mistersecret312.aperture_innovations.blocks.multiblock.DummyBlock;
import net.mistersecret312.aperture_innovations.capabilities.ApertureCapability;
import net.mistersecret312.aperture_innovations.capabilities.ApertureEnergy;
import net.mistersecret312.aperture_innovations.capabilities.HoldEntityCapability;
import net.mistersecret312.aperture_innovations.config.LongFallBootsConfig;
import net.mistersecret312.aperture_innovations.data.collision_zone.moving.MovingZone;
import net.mistersecret312.aperture_innovations.data.collision_zone.moving.MovingZones;
import net.mistersecret312.aperture_innovations.init.*;
import net.mistersecret312.aperture_innovations.items.LongFallBootsItem;
import net.mistersecret312.aperture_innovations.items.PortalGunItem;
import net.mistersecret312.aperture_innovations.neo_events.AntlineActivateEvent;
import net.mistersecret312.aperture_innovations.network.*;
import net.mistersecret312.aperture_innovations.data.portal.PortalLink;
import net.mistersecret312.aperture_innovations.data.PortalLinkData;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZone;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZones;
import net.mistersecret312.aperture_innovations.utilities.PortalUtilities;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.*;

@EventBusSubscriber(modid = ApertureInnovations.MODID, bus = EventBusSubscriber.Bus.GAME)
public class CommonEvents
{

	@SubscribeEvent
	public static void levelTick(LevelTickEvent.Pre event)
	{
		Level level = event.getLevel();

		MovingZones.tickAll();

		if(level instanceof ServerLevel)
		{
			PortalLinkData data = PortalLinkData.get(level);
			for(Map.Entry<UUID, PortalLink> entry : data.portalLinks.entrySet())
			{
				PortalLink link = entry.getValue();
				for(int i = 0; i < 2; i++)
				{
					boolean isPrimary = i == 0;
					Vec3 portalPos = isPrimary ? link.getPrimaryPortal().getPosition() : link.getSecondaryPortal().getPosition();

					if(portalPos == null)
						continue;

					ResourceKey<Level> portalDim = isPrimary ? link.getPrimaryPortal().getDimension() : link.getSecondaryPortal()
																											.getDimension();
					if(!portalDim.equals(event.getLevel().dimension()) || !level.isLoaded(BlockPos.containing(portalPos)))
						continue;

					float xRot = isPrimary ? link.getPrimaryPortal().getXRotation() : link.getSecondaryPortal()
																						  .getXRotation();
					float yRot = isPrimary ? link.getPrimaryPortal().getYRotation() : link.getSecondaryPortal().getYRotation();

					Direction direction = Direction.fromYRot(yRot);
					if(xRot == -90)
						direction = Direction.UP;
					if(xRot == 90)
						direction = Direction.DOWN;

					if(!link.checkForValidity(level, portalPos, xRot, yRot, direction, link.linkID, isPrimary))
					{
						if(isPrimary)
							link.resetPrimary(level);
						else link.resetSecondary(level);
					}

					if(link.isOpen())
					{
						PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level,
								new ChunkPos(BlockPos.containing(portalPos)),
								new ClientboundPortalAmbientSoundPacket(link.linkID, isPrimary, false));
					}
				}

			}
		}
	}

	@SubscribeEvent
	public static void onLevelTickPost(LevelTickEvent.Post event)
	{
		Level level = event.getLevel();
		Collection<MovingZone> zones = MovingZones.all();
		if(zones.isEmpty())
			return;

		boolean clientSide = level.isClientSide();
		for(MovingZone zone : zones)
		{
			if (!zone.zone().affectCollision() || !zone.zone().solid())
				continue;

			AABB prev = zone.zone().prevBox();
			AABB curr = zone.zone().box();

			double dx = curr.minX - prev.minX;
			double dy = curr.maxY - prev.maxY;
			double dz = curr.minZ - prev.minZ;

			if (Math.abs(dx) <= 0 && Math.abs(dy) <= 0 && Math.abs(dz) <= 0)
				continue;

			double minX = Math.min(prev.minX, curr.minX);
			double minZ = Math.min(prev.minZ, curr.minZ);
			double maxX = Math.max(prev.maxX, curr.maxX);
			double maxZ = Math.max(prev.maxZ, curr.maxZ);

			AABB riderQuery = new AABB(minX-0.05, Math.min(prev.maxY, curr.maxY), minZ-0.05,
					maxX + 0.05, Math.max(prev.maxY, curr.maxY) + 0.15, maxZ+0.05);

			List<Entity> candidates = level.getEntities(null, riderQuery);
			for(Entity entity : candidates)
			{
				if(entity.noPhysics)
					continue;

				boolean isLocalPlayer = entity instanceof LocalPlayer;
				if(clientSide != isLocalPlayer)
					continue;

				AABB eBox = entity.getBoundingBox();
				boolean horizontallyOver = eBox.maxX > minX - 0.10 && eBox.minX < maxX + 0.10 && eBox.maxZ > minZ - 0.10 && eBox.minZ < maxZ + 0.10;
				if(!horizontallyOver)
					continue;

				boolean onTop = dy > 0.0 ? (eBox.minY >= prev.maxY - 0.15 && eBox.minY <= curr.maxY + 0.08 && eBox.maxY > prev.maxY) : (Math.abs(
						eBox.minY - prev.maxY) <= 0.15);
				if(!onTop)
					continue;

				double moveY = dy > 0.0 ? (curr.maxY - eBox.minY) : Math.max(dy, curr.maxY - eBox.minY);

				entity.move(MoverType.PISTON, new Vec3(4*dx, moveY, 4*dz));
				entity.setOnGround(true);
				entity.fallDistance = 0.0f;

				Vec3 vel = entity.getDeltaMovement();
				if(dy > 0.0)
				{
					double liftVel = entity instanceof ItemEntity ? (dy / 0.98) + 0.04 : dy;
					entity.setDeltaMovement(vel.x, Math.max(vel.y, liftVel), vel.z);
				}
				else if(vel.y < 0.0)
				{
					entity.setDeltaMovement(vel.x, vel.y, vel.z);
				}
			}
		}
	}

	@SubscribeEvent
	public static void playerJoin(PlayerEvent.PlayerLoggedInEvent event)
	{
		Player player = event.getEntity();
		if(player instanceof ServerPlayer serverPlayer)
		{
			PortalLinkData data = PortalLinkData.get(serverPlayer.level());
			data.portalLinks.forEach((uuid, link) -> {
				for(int i = 0; i < 2; i++)
				{
					boolean isPrimary = i == 0;
					if(isPrimary)
						PacketDistributor.sendToPlayer(serverPlayer, new ClientBoundPortalSyncPacket(uuid, true,
								link.getPrimaryPortal(), link.variantKey));
					else
						PacketDistributor.sendToPlayer(serverPlayer, new ClientBoundPortalSyncPacket(uuid, false,
								link.getSecondaryPortal(), link.variantKey));
				}
			});
		}
	}

	@SubscribeEvent
	public static void playerLeft(PlayerEvent.PlayerLoggedOutEvent event)
	{
		if(event.getEntity() instanceof ServerPlayer player)
			PacketDistributor.sendToPlayer(player, new ClientboundClearPortalCachePacket());
	}

	@SubscribeEvent
	public static void entityInteract(PlayerInteractEvent.EntityInteract event)
	{
		Entity entity = event.getTarget();
		Player player = event.getEntity();

		Level level = player.level();
		if(!level.isClientSide())
		{
			ItemStack main = player.getMainHandItem();
			ItemStack off = player.getOffhandItem();
			boolean hasMultiTool = main.is(ItemInit.MULTI_TOOL.get()) || off.is(ItemInit.MULTI_TOOL.get());
			if(!hasMultiTool) return;

			PacketDistributor.sendToPlayer((ServerPlayer) player, new ClientboundOpenMutliToolEntityScreenPacket(entity.getId(), main.is(ItemInit.MULTI_TOOL.get())));
		}
	}

	@SubscribeEvent
	public static void playerFall(EntityInvulnerabilityCheckEvent event)
	{
		Entity entity = event.getEntity();
		if(entity instanceof LivingEntity living)
		{
			for(ItemStack stack : living.getArmorSlots())
			{
				if((event.getSource().equals(entity.damageSources().fall()) || event.getSource().equals(entity.damageSources().flyIntoWall()))
						   && stack.getItem() instanceof LongFallBootsItem)
				{
					if(!living.level().isClientSide())
					{
						@Nullable IEnergyStorage cap = stack.getCapability(Capabilities.EnergyStorage.ITEM);
						if(cap != null && cap instanceof ApertureEnergy energy)
						{
							if(LongFallBootsConfig.long_fall_boots_use_energy.get())
							{
								long toExtract = LongFallBootsConfig.fall_energy_consumption.get();
								long extracted = energy.extractLongEnergy(toExtract, false);
								if(extracted < toExtract)
									return;
							}
						}
					}
					ServerLevel level = (ServerLevel) living.level();
					level.playSound(null, living.blockPosition(), SoundInit.LONG_FALL_BOOTS_LAND.get(),
							SoundSource.PLAYERS, 0.05f, 1F);
					event.setInvulnerable(true);
					return;
				}
			}
		}
	}

	@SubscribeEvent
	public static void playerDied(LivingDeathEvent event)
	{
		LivingEntity living = event.getEntity();
		Level level = living.level();
		if(living instanceof ServerPlayer player)
		{
			Pair<UUID, Boolean> closestPortal = PortalUtilities.getClosestPortal(player);
			UUID linkID = closestPortal.getFirst();
			if(linkID == null)
				return;
			boolean isPrimary = closestPortal.getSecond();

			Vec3 portalPos = PortalUtilities.getPortalPos(level, linkID, isPrimary);
			if(portalPos == null)
				return;

			boolean onWall = PortalUtilities.isPortalOnWall(level, linkID, isPrimary);
			boolean onCeiling = PortalUtilities.isPortalOnCeiling(level, linkID, isPrimary);

			double distance = portalPos.distanceTo(player.position());
			if(distance > 16)
				return;

			AdvancementInit.NEAR_PORTAL_DEATH.get().trigger(player, distance, !onWall && !onCeiling);
		}
	}

	@SubscribeEvent
	public static void totemDeath(LivingUseTotemEvent event)
	{
		LivingEntity living = event.getEntity();
		Level level = living.level();
		if(living instanceof ServerPlayer player)
		{
			Pair<UUID, Boolean> closestPortal = PortalUtilities.getClosestPortal(player);
			UUID linkID = closestPortal.getFirst();
			if(linkID == null)
				return;

			boolean isPrimary = closestPortal.getSecond();

			Vec3 portalPos = PortalUtilities.getPortalPos(level, linkID, isPrimary);
			if(portalPos == null)
				return;

			boolean onWall = PortalUtilities.isPortalOnWall(level, linkID, isPrimary);
			boolean onCeiling = PortalUtilities.isPortalOnCeiling(level, linkID, isPrimary);

			long distance = (long) portalPos.distanceTo(player.position());
			if(distance > 16)
				return;

			AdvancementInit.NEAR_PORTAL_DEATH.get().trigger(player, distance, !onWall && !onCeiling);
		}
	}

	@SubscribeEvent
	public static void livingTick(EntityTickEvent.Pre event)
	{
		Entity entity = event.getEntity();
		Level level = entity.level();

		ApertureCapability aperture = entity.getData(AttachmentTypeInit.APERTURE.get());
		aperture.tick(level, entity);
		HoldEntityCapability holdEntity = entity.getData(AttachmentTypeInit.HOLD_ENTITY.get());
		holdEntity.tick(level, entity);
	}

	@SubscribeEvent
	public static void itemToss(ItemTossEvent event)
	{
		if(event.getEntity().getItem().getItem() instanceof PortalGunItem)
		{
			event.getEntity().setThrower(event.getPlayer());
		}
	}

	@SubscribeEvent
	public static void antlineActivate(AntlineActivateEvent event)
	{
		Level level = event.getLevel();
		BlockPos antlinePos = event.getAntlinePos();
		BlockPos activatedBlockPos = event.getActivatedBlockPos();
		int signal = event.getSignal();

		AntlineBlockEntity antline = (AntlineBlockEntity) level.getBlockEntity(antlinePos);
		if(antline == null)
			return;

		BlockState activatedBlockState = level.getBlockState(activatedBlockPos);

		if(activatedBlockState.getBlock() instanceof DummyBlock dummyBlock)
		{
			MasterBlockEntity master = dummyBlock.getMaster(level, activatedBlockPos);
			if(master instanceof VitalApparatusVentBlockEntity vent)
			{
				vent.toggleHatch(signal != 0);

				if(signal != 0)
				{
					vent.fizzleTrackedEntity(level);
				}
			}
		}

		if(activatedBlockState.getBlock() instanceof AntlineOutputBlock)
		{
			activatedBlockState = activatedBlockState.setValue(AntlineOutputBlock.ACTIVE, signal != 0);
			BlockEntity blockEntity = level.getBlockEntity(activatedBlockPos);
			if(blockEntity instanceof AntlineOutputBlockEntity output)
				output.signal = signal;

			level.setBlock(activatedBlockPos, activatedBlockState, 16 | 2);
			BlockPos relativePos = activatedBlockPos.relative(activatedBlockState.getValue(AntlineOutputBlock.NORMAL).getOpposite());
			level.updateNeighborsAt(relativePos, activatedBlockState.getBlock());
		}

		if(activatedBlockState.getBlock() instanceof AntlineTimerBlock)
		{
			if(signal == 0)
				return;
			if(activatedBlockState.getValue(AntlineTimerBlock.ACTIVE))
				return;

			activatedBlockState = activatedBlockState.setValue(AntlineTimerBlock.ACTIVE, true);
			BlockEntity blockEntity = level.getBlockEntity(activatedBlockPos);
			if(blockEntity instanceof AntlineTimerBlockEntity output)
			{
				output.signal = signal;
				output.time = output.maxTime;
				output.soundTime = 20;
			}

			level.setBlock(activatedBlockPos, activatedBlockState, 16 | 2);
			BlockPos relativePos = activatedBlockPos.relative(activatedBlockState.getValue(AntlineTimerBlock.NORMAL).getOpposite());
			level.updateNeighborsAt(relativePos, activatedBlockState.getBlock());
		}

	}
}
