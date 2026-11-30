package net.mistersecret312.aperture_innovations.data.collision_zone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.mistersecret312.aperture_innovations.data.PortalLinkData;
import net.mistersecret312.aperture_innovations.data.portal.PortalLink;
import net.mistersecret312.aperture_innovations.entities.IFizzle;
import net.mistersecret312.aperture_innovations.items.PortalGunItem;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CollisionZones {
    private static final Map<UUID, CollisionZone> ZONES = new ConcurrentHashMap<>();

    private CollisionZones() {}

    public static UUID put(CollisionZone zone)
    {
        ZONES.put(zone.id(), zone);
        return zone.id();
    }

    public static void replace(CollisionZone updatedZone)
    {
        ZONES.put(updatedZone.id(), updatedZone);
    }

    @Nullable
    public static CollisionZone get(UUID id)
    {
        return id == null ? null : ZONES.get(id);
    }

    @Nullable
    public static CollisionZone remove(UUID id)
    {
        return id == null ? null : ZONES.remove(id);
    }

    public static void clearDimension(ResourceKey<Level> dimension)
    {
        ZONES.values().removeIf(z -> z.dimension().equals(dimension));
    }

    public static void clear()
    {
        ZONES.clear();
    }

    public static Collection<CollisionZone> all()
    {
        if(ZONES.isEmpty())
        {
            CollisionZone zone = new CollisionZone(UUID.randomUUID(), Level.OVERWORLD, new AABB(BlockPos.ZERO).inflate(1, 1, 0),
                    true, false, false, true,
                    (entity, triggerZone) ->
                        {
                            if(entity instanceof IFizzle fizzle)
                            {
                                if(fizzle.getFizzlingTick() == -1)
                                    fizzle.fizzle();
                            }
                            else if(entity instanceof Player player)
                            {
                                for(ItemStack stack : player.getInventory().items)
                                {
                                    Item item = stack.getItem();
                                    if(item instanceof PortalGunItem gunItem)
                                    {
                                        UUID uuid = gunItem.getUUID(stack, false);
                                        if(uuid != null)
                                        {
                                            PortalLink link = PortalLinkData.get(player.level()).getLink(uuid);
                                            if(link.getPrimaryPortal().isOpen() || link.getSecondaryPortal().isOpen())
                                            {
                                                link.reset(player.level());
                                                gunItem.setLastShotPortal(stack, -1);
                                                gunItem.triggerAnim(player,
                                                        GeoItem.getOrAssignId(stack, (ServerLevel) player.level()),
                                                        "main", "reset");
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    null);
            ZONES.put(zone.id(), zone);
        }
        return ZONES.values();
    }

    public static Map<UUID, CollisionZone> map()
    {
        return ZONES;
    }
}