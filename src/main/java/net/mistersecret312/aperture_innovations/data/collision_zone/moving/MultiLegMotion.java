package net.mistersecret312.aperture_innovations.data.collision_zone.moving;

import net.minecraft.world.phys.Vec3;

import java.util.List;

record MultiLegMotion(List<Leg> legs) implements ZoneMotion
{
    public record Leg(Vec3 delta, int travelTicks, int dwellTicks) {}

    @Override
    public Vec3 offsetAt(int tick)
    {
        if(legs.isEmpty())
            return Vec3.ZERO;

        int n = legs.size();
        int totalSteps = n * 2;
		int remainingTick = Math.max(0, tick);

        int cycleDuration = 0;
        for(Leg leg : legs)
            cycleDuration += Math.max(1, leg.travelTicks) + Math.max(0, leg.dwellTicks);

        cycleDuration *= 2;
        if(cycleDuration <= 0) return Vec3.ZERO;

        int t = Math.floorMod(remainingTick, cycleDuration);

        Vec3 baseOffset = Vec3.ZERO;
        for(int i = 0; i < totalSteps; i++)
        {
            boolean forward = i < n;
            Leg leg = forward ? legs.get(i) : legs.get((totalSteps - 1) - i);
            Vec3 stepDelta = forward ? leg.delta : leg.delta.scale(-1.0);
            int travel = Math.max(1, leg.travelTicks);
            int dwell = Math.max(0, leg.dwellTicks);
            int stepTotal = travel + dwell;

            if(t < stepTotal)
            {
                if(t < travel)
                {
                    double progress = (double) t / travel;
                    return baseOffset.add(stepDelta.scale(progress));
                }
                return baseOffset.add(stepDelta);
            }

            baseOffset = baseOffset.add(stepDelta);
            t -= stepTotal;
		}

        return baseOffset;
    }
}
