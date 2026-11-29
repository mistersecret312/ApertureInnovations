package net.mistersecret312.aperture_innovations.data.collision_zone;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class CollisionZones {
    private static final List<CollisionZone> ZONES = new CopyOnWriteArrayList<>();

    private CollisionZones() {}

    public static void addZone(CollisionZone zone)
    {
        ZONES.add(zone);
    }

    public static void clear()
    {
        ZONES.clear();
    }

    public static void replace(CollisionZone oldZone, CollisionZone newZone)
    {
        int idx = ZONES.indexOf(oldZone);
        if (idx >= 0)
            ZONES.set(idx, newZone);
         else ZONES.add(newZone);
    }

    public static List<CollisionZone> all()
    {
        return ZONES;
    }
}