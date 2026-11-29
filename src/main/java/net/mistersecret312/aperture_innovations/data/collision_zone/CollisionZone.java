package net.mistersecret312.aperture_innovations.data.collision_zone;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

import java.util.function.BiConsumer;

public record CollisionZone(AABB prevBox, AABB box,
                            boolean solid, boolean suffocates, boolean affectCollision,
                            BiConsumer<Entity, CollisionZone> trigger) {

    public static CollisionZone add(AABB box)
    {
        return new CollisionZone(null, box, true, true,true,null);
    }

    public static CollisionZone remove(AABB box)
    {
        return new CollisionZone(null, box, false, true, true,null);
    }

    public CollisionZone withTrigger(BiConsumer<Entity, CollisionZone> trigger)
    {
        return new CollisionZone(prevBox, box, solid, suffocates, affectCollision, trigger);
    }

    public CollisionZone isSolid(boolean solid)
    {
        return new CollisionZone(prevBox, box, solid, suffocates, affectCollision, trigger);
    }

    public CollisionZone suffocates(boolean suffocates)
    {
        return new CollisionZone(prevBox, box, solid, suffocates, affectCollision, trigger);
    }

    public CollisionZone affectsCollision(boolean affectCollision)
    {
        return new CollisionZone(prevBox, box, solid, suffocates, affectCollision, trigger);
    }

    public CollisionZone movedTo(AABB nextBox)
    {
        return new CollisionZone(this.box, nextBox, this.solid, this.suffocates, this.affectCollision, this.trigger);
    }

    public AABB sweptBox()
    {
        return prevBox.equals(box) ? box : prevBox.minmax(box);
    }

    public AABB lerpedBox(float partialTick)
    {
        if (prevBox.equals(box) || partialTick >= 1.0f)
            return box;

		return new AABB(prevBox.minX + (box.minX - prevBox.minX) * (double) partialTick,
                prevBox.minY + (box.minY - prevBox.minY) * (double) partialTick,
                prevBox.minZ + (box.minZ - prevBox.minZ) * (double) partialTick,
                prevBox.maxX + (box.maxX - prevBox.maxX) * (double) partialTick,
                prevBox.maxY + (box.maxY - prevBox.maxY) * (double) partialTick,
                prevBox.maxZ + (box.maxZ - prevBox.maxZ) * (double) partialTick);
    }
}