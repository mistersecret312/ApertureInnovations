package net.mistersecret312.aperture_innovations.data.collision_zone.moving;

import net.minecraft.world.phys.Vec3;

record SineMotion(Vec3 amplitude, int periodTicks) implements ZoneMotion
{
    @Override
    public Vec3 offsetAt(int tick)
    {
        if(periodTicks <= 0)
            return Vec3.ZERO;

        double s = Math.sin((2.0 * Math.PI * tick) / periodTicks);
        return amplitude.scale(s);
    }
}