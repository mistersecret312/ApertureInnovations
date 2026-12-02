package net.mistersecret312.aperture_innovations.data.portal.raycast;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public record Segment(ResourceKey<Level> dimension, Vec3 start, Vec3 end,
                      Vec3 direction, List<Entity> segmentHitEntities,
					  @Nullable PortalTransition exitPortal) {}