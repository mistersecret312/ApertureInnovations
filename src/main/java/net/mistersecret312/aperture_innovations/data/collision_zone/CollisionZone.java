package net.mistersecret312.aperture_innovations.data.collision_zone;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.UUID;
import java.util.function.BiConsumer;

public record CollisionZone(UUID id, ResourceKey<Level> dimension, AABB prevBox, AABB box,
       boolean solid, boolean suffocates, boolean affectCollision, boolean rayTraces,
       BiConsumer<Entity, CollisionZone> trigger, BiConsumer<Entity, CollisionZone> rayHitTrigger)
{
    public CollisionZone(UUID id, ResourceKey<Level> dimension, AABB box,
           boolean solid, boolean suffocates, boolean affectCollision, boolean rayTraces,
           BiConsumer<Entity, CollisionZone> trigger, BiConsumer<Entity, CollisionZone> rayHitTrigger)
    {
        this(id, dimension, box, box, solid, suffocates, affectCollision, rayTraces, trigger, rayHitTrigger);
    }

    public static CollisionZone add(ResourceKey<Level> dimension, AABB box)
    {
        return new CollisionZone(UUID.randomUUID(), dimension, box, box,  true,true, true, true, null, null);
    }

    public static CollisionZone remove(ResourceKey<Level> dimension, AABB box)
    {
        return new CollisionZone(UUID.randomUUID(), dimension, box, box, false, false, true,false, null, null);
    }

    public CollisionZone movedTo(AABB nextBox)
    {
        return new CollisionZone(id, dimension, box, nextBox, solid, suffocates, affectCollision, rayTraces, trigger, rayHitTrigger);
    }

    public CollisionZone isSolid(boolean solid)
    {
        return new CollisionZone(id, dimension, prevBox, box, solid, suffocates, affectCollision, rayTraces, trigger, rayHitTrigger);
    }

    public CollisionZone doesSuffocate(boolean suffocates)
    {
        return new CollisionZone(id, dimension, prevBox, box, solid, suffocates,  affectCollision, rayTraces, trigger, rayHitTrigger);
    }

    public CollisionZone affectsCollision(boolean affectCollision)
    {
        return new CollisionZone(id, dimension, prevBox, box, solid, suffocates, affectCollision, rayTraces, trigger, rayHitTrigger);
    }

    public CollisionZone rayTraces(boolean rayTraces)
    {
        return new CollisionZone(id, dimension, prevBox, box, solid, suffocates, affectCollision, rayTraces, trigger, rayHitTrigger);
    }

    public CollisionZone withTrigger(BiConsumer<Entity, CollisionZone> trigger)
    {
        return new CollisionZone(id, dimension, prevBox, box, solid, suffocates, affectCollision, rayTraces, trigger, rayHitTrigger);
    }

    public AABB sweptBox()
    {
        return prevBox.equals(box) ? box : prevBox.minmax(box);
    }

    public AABB lerpedBox(float partialTick)
    {
        if (prevBox.equals(box) || partialTick >= 1.0f)
            return box;

		return new AABB(
                prevBox.minX + (box.minX - prevBox.minX) * (double) partialTick,
                prevBox.minY + (box.minY - prevBox.minY) * (double) partialTick,
                prevBox.minZ + (box.minZ - prevBox.minZ) * (double) partialTick,
                prevBox.maxX + (box.maxX - prevBox.maxX) * (double) partialTick,
                prevBox.maxY + (box.maxY - prevBox.maxY) * (double) partialTick,
                prevBox.maxZ + (box.maxZ - prevBox.maxZ) * (double) partialTick);
    }
}