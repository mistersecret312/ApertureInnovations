package net.mistersecret312.aperture_innovations.data.collision_zone.moving;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MovingZones
{
    private static final Map<UUID, MovingZone> MOVING_ZONES = new ConcurrentHashMap<>();

    private MovingZones() {}

    public static MovingZone add(ResourceKey<Level> dimension, AABB originBox, ZoneMotion motion)
    {
        return add(UUID.randomUUID(), dimension, originBox, motion, true, true, true, true);
    }

    public static MovingZone add(UUID id, ResourceKey<Level> dimension, AABB originBox, ZoneMotion motion, boolean solid, boolean suffocates, boolean affectCollision, boolean rayTraces)
    {
        MovingZone moving = new MovingZone(id, dimension, originBox, motion, solid, suffocates, affectCollision, rayTraces);
        MOVING_ZONES.put(id, moving);
        return moving;
    }

    @Nullable
    public static MovingZone get(UUID id)
    {
        return id == null ? null : MOVING_ZONES.get(id);
    }

    public static void tickDimension(ResourceKey<Level> dimension)
    {
        for (MovingZone moving : all())
        {
            if (moving.dimension().equals(dimension))
                moving.tick();
        }
    }

    public static void tickAll()
    {
        for (MovingZone moving : all())
            moving.tick();
    }

    @Nullable
    public static MovingZone remove(UUID id)
    {
        if (id == null)
            return null;

        MovingZone removed = MOVING_ZONES.remove(id);
        if (removed != null)
            removed.remove();

        return removed;
    }

    public static void clearDimension(ResourceKey<Level> dimension)
    {
        MOVING_ZONES.values().removeIf(moving -> {
            if (moving.dimension().equals(dimension))
            {
                moving.remove();
                return true;
            }
            return false;
        });
    }

    public static void clear()
    {
        for (MovingZone moving : MOVING_ZONES.values())
            moving.remove();
        MOVING_ZONES.clear();
    }

    public static Collection<MovingZone> all() {
        return MOVING_ZONES.values();
    }

    public static Map<UUID, MovingZone> map() {
        return MOVING_ZONES;
    }
}