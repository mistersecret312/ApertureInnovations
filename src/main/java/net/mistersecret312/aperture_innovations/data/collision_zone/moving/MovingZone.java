package net.mistersecret312.aperture_innovations.data.collision_zone.moving;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZone;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZones;

import java.util.UUID;

public final class MovingZone
{
    private final UUID id;
    private final ResourceKey<Level> dimension;
    private final AABB originBox;
    private final ZoneMotion motion;
    private CollisionZone zone;
    private int ticks;

    public MovingZone(UUID id, ResourceKey<Level> dimension, AABB originBox, ZoneMotion motion, boolean solid, boolean suffocates, boolean affectCollision, boolean rayTraces)
    {
        this.id = id;
        this.dimension = dimension;
        this.originBox = originBox;
        this.motion = motion;
        this.zone = new CollisionZone(id, dimension, originBox, originBox, solid, suffocates, affectCollision, rayTraces, null, null);
        CollisionZones.put(this.zone);
    }

    public void tick()
    {
        ticks++;
        Vec3 offset = motion.offsetAt(ticks);
        AABB nextBox = originBox.move(offset);
        CollisionZone updated = zone.movedTo(nextBox);
        CollisionZones.replace(updated);
        zone = updated;
    }

    public void remove()
    {
        CollisionZones.remove(id);
    }

    public UUID id()
    {
        return id;
    }

    public ResourceKey<Level> dimension()
    {
        return dimension;
    }

    public CollisionZone zone()
    {
        return zone;
    }

    public AABB originBox()
    {
        return originBox;
    }

    public ZoneMotion motion()
    {
        return motion;
    }
}