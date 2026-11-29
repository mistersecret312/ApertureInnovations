package net.mistersecret312.aperture_innovations.data.collision_zone;

import net.minecraft.world.phys.AABB;

public final class OscillatingZoneExample
{
    private static final double AMPLITUDE = 2.0;
    private static final double PERIOD_TICKS = 80.0;

    private final AABB baseBox;
    private CollisionZone currentZone;
    private int tickCount;

    public OscillatingZoneExample(AABB baseBox)
    {
        this.baseBox = baseBox;
        this.currentZone = CollisionZone.add(baseBox).suffocates(false);
        CollisionZones.addZone(this.currentZone);
    }

    public void tick()
    {
        tickCount++;
        double phase = (2.0 * Math.PI * tickCount) / (PERIOD_TICKS * 10);
        double offsetY = Math.sin(phase) * AMPLITUDE;

        AABB nextBox = baseBox.move(0.0, offsetY, 0.0);
        CollisionZone nextZone = currentZone.movedTo(nextBox);

        CollisionZones.replace(currentZone, nextZone);
        currentZone = nextZone;
    }

    public CollisionZone zone()
    {
        return currentZone;
    }
}