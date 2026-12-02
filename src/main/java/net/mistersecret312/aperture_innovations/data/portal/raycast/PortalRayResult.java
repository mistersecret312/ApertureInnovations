package net.mistersecret312.aperture_innovations.data.portal.raycast;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZone;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public record PortalRayResult(List<Segment> segments,
		@Nullable BlockHitResult finalBlockHit, @Nullable CollisionZone finalZoneHit,
		@Nullable Entity finalEntityHit, List<Entity> hitEntities,
		@Nullable Vec3 finalHitPos, HitKind finalKind, double totalDistance) {}