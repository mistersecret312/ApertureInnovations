package net.mistersecret312.aperture_innovations.data.portal.raycast;

import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

public record EntityRaycastOptions(EntityHitMode mode, @Nullable Predicate<Entity> predicate)
{
    public static final EntityRaycastOptions NONE = new EntityRaycastOptions(EntityHitMode.NONE, null);

    public static EntityRaycastOptions blocking(Predicate<Entity> predicate)
    {
        return new EntityRaycastOptions(EntityHitMode.BLOCKING, predicate);
    }

    public static EntityRaycastOptions passThrough(Predicate<Entity> predicate)
    {
        return new EntityRaycastOptions(EntityHitMode.PASS_THROUGH, predicate);
    }

    public boolean matches(Entity entity)
    {
        if (mode == EntityHitMode.NONE || entity == null || !entity.isAlive() || entity.noPhysics)
            return false;

        return predicate == null || predicate.test(entity);
    }
}