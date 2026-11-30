package net.mistersecret312.aperture_innovations.mixin;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZone;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZones;
import net.mistersecret312.aperture_innovations.utilities.PortalUtilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Mixin(CollisionGetter.class)
public interface CollisionMixin
{
	@Inject(method = "getBlockCollisions", at = @At("RETURN"), cancellable = true)
	default void stopCollision(Entity entity, AABB collisionBox, CallbackInfoReturnable<Iterable<VoxelShape>> cir)
	{
		Iterable<VoxelShape> shapes = cir.getReturnValue();
		List<VoxelShape> list = new ArrayList<>();
		shapes.forEach(list::add);
		boolean modified = false;

		if (entity != null && entity.level() != null)
		{
			Level level = entity.level();
			Pair<UUID, Boolean> portal = PortalUtilities.getClosestPortal(entity);
			UUID uuid = portal.getFirst();
			boolean isPrimary = portal.getSecond();

			if (uuid != null)
			{
				boolean isOpen = PortalUtilities.isPortalOpen(level, uuid);
				Vec3 portalPos = PortalUtilities.getPortalPos(level, uuid, isPrimary);
				Vec2 rotation = PortalUtilities.getPortalRotation(level, uuid, isPrimary);

				AABB portalBox = PortalUtilities.getPortalBoundingBox(portalPos, rotation.x, rotation.y);
				AABB teleportBox = PortalUtilities.getPortalTeleportBox(portalPos, rotation.x, rotation.y);
				AABB floorBox = PortalUtilities.getPortalFloorBox(portalPos, rotation.x, rotation.y)
											   .inflate(0d, 0.01d, 0d);

				Direction direction = PortalUtilities.getPortalDirection(level, uuid, isPrimary);

				Vec3 logicPos = teleportBox.getCenter();
				logicPos = logicPos.add(direction.getOpposite().getStepX() * entity.getBbWidth() / 2f,
						direction.getOpposite().getStepY() * entity.getBbHeight() / 1.25f,
						direction.getOpposite().getStepZ() * entity.getBbWidth() / 2f);

				Vec3 currentPos = entity.position().add(0, entity.getBbHeight() / 2f, 0);
				Vec3 offsetFromPortal = currentPos.subtract(logicPos);
				double dotProduct = offsetFromPortal.dot(new Vec3(direction.step()));

				if (collisionBox.intersects(floorBox) && isOpen)
				{
					list.add(Shapes.create(floorBox));
					modified = true;
				}

				List<VoxelShape> readdVoxels = PortalUtilities.getPortalVoxels(level, uuid, isPrimary,
						portalPos, rotation.x, rotation.y);

				if (list.removeIf(shape -> !shape.isEmpty() && shape.bounds().intersects(portalBox) && isOpen && dotProduct > 0))
					modified = true;

				for (VoxelShape voxel : readdVoxels)
				{
					if (voxel.isEmpty() || !isOpen)
						continue;

					for (AABB aabb : voxel.toAabbs())
					{
						if (aabb.intersects(collisionBox))
						{
							list.add(voxel);
							modified = true;
							break;
						}
					}
				}
			}
		}

		Collection<CollisionZone> zones = CollisionZones.all();
		if (!zones.isEmpty())
		{
			List<VoxelShape> addedShapes = null;
			List<AABB> removedBoxes = null;

			for(CollisionZone zone : zones)
			{
				if(entity == null || !zone.dimension().equals(entity.level().dimension()))
					continue;
				if (!zone.affectCollision() || !zone.box().intersects(collisionBox))
					continue;

				if (zone.solid())
				{
					if (addedShapes == null)
						addedShapes = new ArrayList<>();

					addedShapes.add(Shapes.create(zone.box()));
				}
				else
				{
					if (removedBoxes == null)
						removedBoxes = new ArrayList<>();

					removedBoxes.add(zone.box());
				}
			}

			if (addedShapes != null || removedBoxes != null)
			{
				if (removedBoxes != null)
				{
					final List<AABB> removals = removedBoxes;
					if (list.removeIf(shape -> {
						if (shape.isEmpty())
							return false;

						AABB bounds = shape.bounds();
						for(AABB removal : removals)
							if(bounds.intersects(removal))
								return true;

						return false;
					})) modified = true;
				}

				if (addedShapes != null)
				{
					list.addAll(addedShapes);
					modified = true;
				}
			}
		}

		if (modified)
			cir.setReturnValue(list);
	}
}
