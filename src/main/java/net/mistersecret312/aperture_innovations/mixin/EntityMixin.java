package net.mistersecret312.aperture_innovations.mixin;

import com.mojang.datafixers.util.Pair;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.mistersecret312.aperture_innovations.capabilities.ApertureCapability;
import net.mistersecret312.aperture_innovations.data.portal.Portal;
import net.mistersecret312.aperture_innovations.data.portal.PortalLink;
import net.mistersecret312.aperture_innovations.init.AttachmentTypeInit;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZone;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZones;
import net.mistersecret312.aperture_innovations.network.ClientboundEntityPortalLerpPacket;
import net.mistersecret312.aperture_innovations.utilities.CoordUtil;
import net.mistersecret312.aperture_innovations.utilities.LaunchUtil;
import net.mistersecret312.aperture_innovations.utilities.PortalUtilities;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Mixin(Entity.class)
public abstract class EntityMixin
{
	@Shadow public abstract boolean onGround();

	@Shadow public abstract Vec3 getDeltaMovement();

	@Shadow public abstract AABB getBoundingBox();

	@Shadow private Level level;

	@Shadow public abstract Level level();

	@Unique
	public boolean isHandlingPortalMove = false;

	@Unique
	private Vec3 lastClientMovement = null;


	@Inject(method = "isInWall", at = @At("HEAD"), cancellable = true)
	public void noSuffocation(CallbackInfoReturnable<Boolean> cir)
	{
		Entity entity = (Entity) (Object) this;
		AABB entityBox = entity.getBoundingBox();

		Pair<UUID, Boolean> pair = PortalUtilities.getClosestPortal(entity);
		UUID id = pair.getFirst();
		boolean isPrimary = pair.getSecond();
		if (id != null)
		{
			Vec3 portalPos = PortalUtilities.getPortalPos(entity.level(), id, isPrimary);
			Vec2 portalRot = PortalUtilities.getPortalRotation(entity.level(), id, isPrimary);

			AABB box = PortalUtilities.getPortalBoundingBox(portalPos, portalRot.x, portalRot.y);
			if (box.intersects(entityBox))
				cir.setReturnValue(false);
		}

		if (entity.noPhysics)
			return;


		Collection<CollisionZone> zones = CollisionZones.all();
		if (!zones.isEmpty())
		{
			for(CollisionZone zone : zones)
			{
				if(!zone.dimension().equals(entity.level().dimension()) || !zone.affectCollision())
					continue;

				if(zone.box().intersects(entityBox))
				{
					cir.setReturnValue(zone.suffocates());
					return;
				}
			}
		}
	}

	@Inject(method = "move", at = @At("HEAD"))
	private void onMoveTriggerZones(MoverType type, Vec3 movement, CallbackInfo ci)
	{
		if (this.level == null || this.level.isClientSide())
			return;

		Collection<CollisionZone> zones = CollisionZones.all();
		if (zones.isEmpty())
			return;

		AABB startBox = this.getBoundingBox();
		AABB sweptBox = movement.lengthSqr() == 0.0
								? startBox
								: startBox.minmax(startBox.move(movement));

		Entity self = (Entity) (Object) this;
		for(CollisionZone zone : zones)
		{
			if(!zone.dimension().equals(level().dimension()))
				continue;

			if(zone.trigger() != null && sweptBox.intersects(zone.box()))
				zone.trigger().accept(self, zone);
		}
	}

	@Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"))
	private void pushOutOfCollisionZones(double x, double y, double z, CallbackInfo ci)
	{
		Entity self = (Entity) (Object) this;
		if (self.noPhysics)
			return;

		Collection<CollisionZone> zones = CollisionZones.all();
		if (zones.isEmpty())
			return;

		AABB box = self.getBoundingBox();
		for(CollisionZone zone : zones)
		{
			if(!zone.dimension().equals(level().dimension()) || !zone.affectCollision() || !zone.solid())
				continue;

			if(zone.box().intersects(box))
			{
				AABB zBox = zone.box();
				double dx = (box.getCenter().x < zBox.getCenter().x) ? (zBox.minX - box.maxX) : (zBox.maxX - box.minX);
				double dz = (box.getCenter().z < zBox.getCenter().z) ? (zBox.minZ - box.maxZ) : (zBox.maxZ - box.minZ);

				if(Math.abs(dx) < Math.abs(dz))
					self.setPos(self.getX() + dx, self.getY(), self.getZ());
				else self.setPos(self.getX(), self.getY(), self.getZ() + dz);
				box = self.getBoundingBox();
			}
		}
	}

	@Inject(method = "move", at = @At("HEAD"), cancellable = true)
	private void tryingBetteR(MoverType type, Vec3 movement, CallbackInfo ci)
	{
		Entity entity = (Entity) (Object) this;
		if (entity.level().isClientSide())
			return;

		if (isHandlingPortalMove)
			return;

		if (type == MoverType.PLAYER)
			lastClientMovement = movement;

		ServerLevel serverLevel = (ServerLevel) entity.level();
		ApertureCapability aperture = entity.getData(AttachmentTypeInit.APERTURE);
		if (aperture == null)
			return;

		if (aperture.ignorePortalsTime > 0)
		{
			aperture.ignorePortalsTime--;
			return;
		}

		PortalLink closestLink = null;
		boolean isPrimaryPortal = true;
		double earliestT = 1.0;

		for (PortalLink link : PortalUtilities.getPortalLinks(serverLevel).values())
		{
			if (!link.isOpen())
				continue;

			double tPrimary = link.getPortalIntersectionFraction(entity, aperture, movement, true);
			if (tPrimary >= 0.0 && tPrimary < earliestT)
			{
				earliestT = tPrimary;
				closestLink = link;
				isPrimaryPortal = true;
			}

			double tSecondary = link.getPortalIntersectionFraction(entity, aperture, movement, false);
			if (tSecondary >= 0.0 && tSecondary < earliestT)
			{
				earliestT = tSecondary;
				closestLink = link;
				isPrimaryPortal = false;
			}
		}

		if (closestLink != null)
		{
			Vec3 entryVelocity = movement;
			if (entity instanceof ServerPlayer && type == MoverType.SELF && lastClientMovement != null)
				entryVelocity = new Vec3(movement.x(), LaunchUtil.nextStep(entity, lastClientMovement.y()), movement.z());

			isHandlingPortalMove = true;
			try
			{
				Vec3 firstPartMovement = movement.scale(earliestT);
				if (firstPartMovement.lengthSqr() > 0)
					entity.move(type, firstPartMovement);

				if (closestLink.executeSubTickTeleport(entity, serverLevel, isPrimaryPortal, earliestT, movement, entryVelocity, type))
				{
					double remainingT = 1.0 - earliestT;
					if (remainingT > 0)
						entity.move(type, entity.getDeltaMovement().scale(remainingT));

					ci.cancel();
				}
			} finally {
				isHandlingPortalMove = false;
			}
		}
	}
}
