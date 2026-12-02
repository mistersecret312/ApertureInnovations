package net.mistersecret312.aperture_innovations.data.portal.raycast;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public record PortalTransition(UUID linkId, boolean enteredPrimary,
      Vec3 entryWorldPos, Vec3 exitWorldPos, Vec3 exitDirection, ResourceKey<Level> targetDimension) {}