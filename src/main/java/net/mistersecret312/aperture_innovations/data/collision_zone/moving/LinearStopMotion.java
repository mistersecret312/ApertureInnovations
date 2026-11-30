package net.mistersecret312.aperture_innovations.data.collision_zone.moving;

import net.minecraft.world.phys.Vec3;

record LinearStopMotion(Vec3 offset, int travelTicks, int stopTicks) implements ZoneMotion
{
    @Override
    public Vec3 offsetAt(int tick)
    {
        int travel = Math.max(1, travelTicks);
        int dwell = Math.max(0, stopTicks);
        int halfCycle = travel + dwell;
        int fullCycle = halfCycle * 2;
        int pos = Math.floorMod(tick, fullCycle);

        if(pos < travel)
        {
            double t = (double) pos / travel;
            return offset.scale(t);
        }
        if(pos < halfCycle)
            return offset;

        int retPos = pos - halfCycle;
        if(retPos < travel)
        {
            double t = 1.0 - ((double) retPos / travel);
            return offset.scale(t);
        }
        return Vec3.ZERO;
    }
}