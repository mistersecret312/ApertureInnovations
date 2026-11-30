package net.mistersecret312.aperture_innovations.data.collision_zone.moving;

import net.minecraft.world.phys.Vec3;

import java.util.List;

public interface ZoneMotion
{
    Vec3 offsetAt(int tick);
}