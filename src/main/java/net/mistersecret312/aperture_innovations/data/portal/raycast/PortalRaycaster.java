package net.mistersecret312.aperture_innovations.data.portal.raycast;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZone;
import net.mistersecret312.aperture_innovations.data.collision_zone.CollisionZones;
import net.mistersecret312.aperture_innovations.data.portal.ClientPortalLink;
import net.mistersecret312.aperture_innovations.data.portal.Portal;
import net.mistersecret312.aperture_innovations.data.portal.raycast.*;
import net.mistersecret312.aperture_innovations.init.TagInit;
import net.mistersecret312.aperture_innovations.utilities.CoordUtil;
import net.mistersecret312.aperture_innovations.utilities.PortalUtilities;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class PortalRaycaster
{
    public static final int DEFAULT_MAX_SEGMENTS = 8;
    private static final double PORTAL_HALF_WIDTH = 0.55;
    private static final double PORTAL_MIN_Y = -1.05;
    private static final double PORTAL_MAX_Y = 1.05;

    private PortalRaycaster() {}

    public static PortalRayResult raycast(Level startLevel, Vec3 startPos, Vec3 direction,
                                          double maxRange, @Nullable Entity sourceEntity)
    {
        return raycast(startLevel, startPos, direction, maxRange, DEFAULT_MAX_SEGMENTS,
                sourceEntity, EntityRaycastOptions.NONE);
    }

    public static PortalRayResult raycast(Level startLevel, Vec3 startPos, Vec3 direction,
                                          double maxRange, @Nullable Entity sourceEntity,
                                          EntityRaycastOptions entityOptions)
    {
        return raycast(startLevel, startPos, direction, maxRange, DEFAULT_MAX_SEGMENTS,
                sourceEntity, entityOptions);
    }

    public static PortalRayResult raycast(Level startLevel, Vec3 startPos, Vec3 direction,
                                          double maxRange, int maxSegments, @Nullable Entity sourceEntity,
                                          EntityRaycastOptions entityOptions)
    {
        List<Segment> segments = new ArrayList<>();
        Set<Entity> allHitEntities = new LinkedHashSet<>();

        Level currentLevel = startLevel;
        Vec3 currentStart = startPos;
        Vec3 currentDir = direction.normalize();
        double remainingRange = Math.max(0.0, maxRange);
        double totalDistance = 0.0;
        Portal justExitedPortal = null;

        for (int step = 0; step < maxSegments && remainingRange > 0; step++)
        {
            ResourceKey<Level> currentDim = currentLevel.dimension();
            Vec3 maxSegmentEnd = currentStart.add(currentDir.scale(remainingRange));

            ClipContext context = new ClipContext(currentStart, maxSegmentEnd,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, sourceEntity == null ? CollisionContext.empty() : CollisionContext.of(sourceEntity))
            {
                @Override
                public VoxelShape getBlockShape(BlockState state, BlockGetter blockGetter, BlockPos pos)
                {
                    if (state.is(TagInit.Blocks.SHOOT_THROUGH))
                        return Shapes.empty();
                    return super.getBlockShape(state, blockGetter, pos);
                }
            };

            BlockHitResult blockHit = currentLevel.clip(context);
            Vec3 bestPos = blockHit.getType() == HitResult.Type.MISS ? maxSegmentEnd : blockHit.getLocation();
            double bestDistSqr = currentStart.distanceToSqr(bestPos);

            HitKind hitKind = blockHit.getType() == HitResult.Type.MISS ? HitKind.MISS : HitKind.BLOCK;
            BlockHitResult winningBlockHit = blockHit.getType() == HitResult.Type.MISS ? null : blockHit;
            CollisionZone winningZone = null;
            Entity winningEntity = null;

            Collection<CollisionZone> zones = CollisionZones.all();
            if (!zones.isEmpty())
            {
                for (CollisionZone zone : zones)
                {
                    if (!zone.dimension().equals(currentDim) || !zone.rayTraces() || !zone.solid())
                        continue;

                    Optional<Vec3> zoneHit = zone.box().clip(currentStart, bestPos);
                    if (zoneHit.isPresent())
                    {
                        double dSqr = currentStart.distanceToSqr(zoneHit.get());
                        if (dSqr < bestDistSqr)
                        {
                            bestDistSqr = dSqr;
                            bestPos = zoneHit.get();
                            hitKind = HitKind.COLLISION_ZONE;
                            winningBlockHit = null;
                            winningZone = zone;
                        }
                    }
                }
            }

            PortalCandidate winningPortal = null;
            Collection<ClientPortalLink> links = PortalUtilities.getPortalLinks().values();
            if (!links.isEmpty())
            {
                for (ClientPortalLink link : links)
                {
                    if (!link.isOpen())
                        continue;

                    PortalCandidate primaryHit = checkPortalHit(link, true,
                            link.getPrimaryPortal(), link.getSecondaryPortal(), justExitedPortal,
                            currentDim, currentStart, bestPos, bestDistSqr);

                    if (primaryHit != null && primaryHit.distSqr <= bestDistSqr + 1.0e-5)
                    {
                        bestDistSqr = primaryHit.distSqr;
                        bestPos = primaryHit.hitWorldPos;
                        winningPortal = primaryHit;
                    }

                    PortalCandidate secondaryHit = checkPortalHit(link, false,
                            link.getSecondaryPortal(), link.getPrimaryPortal(), justExitedPortal,
                            currentDim, currentStart, bestPos, bestDistSqr);

                    if (secondaryHit != null && secondaryHit.distSqr <= bestDistSqr + 1.0e-5)
                    {
                        bestDistSqr = secondaryHit.distSqr;
                        bestPos = secondaryHit.hitWorldPos;
                        winningPortal = secondaryHit;
                    }
                }
            }

            List<Entity> segmentEntities = Collections.emptyList();
            if (entityOptions != null && entityOptions.mode() != EntityHitMode.NONE)
            {
                AABB queryBox = new AABB(currentStart, bestPos).inflate(0.5);
                List<Entity> candidates = currentLevel.getEntities(sourceEntity, queryBox, entityOptions::matches);

                if (!candidates.isEmpty())
                {
                    if (entityOptions.mode() == EntityHitMode.BLOCKING)
                    {
                        for (Entity candidate : candidates)
                        {
                            AABB box = candidate.getBoundingBox().inflate(candidate.getPickRadius());
                            Optional<Vec3> hitPoint = box.clip(currentStart, bestPos);
                            if (hitPoint.isPresent())
                            {
                                double dSqr = currentStart.distanceToSqr(hitPoint.get());
                                if (dSqr < bestDistSqr)
                                {
                                    bestDistSqr = dSqr;
                                    bestPos = hitPoint.get();
                                    winningPortal = null;
                                    winningBlockHit = null;
                                    winningZone = null;
                                    winningEntity = candidate;
                                    hitKind = HitKind.ENTITY;
                                }
                            }
                        }
                        if (winningEntity != null)
                        {
                            segmentEntities = List.of(winningEntity);
                            allHitEntities.add(winningEntity);
                        }
                    }
                    else if (entityOptions.mode() == EntityHitMode.PASS_THROUGH)
                    {
                        List<Entity> passed = new ArrayList<>();
                        for (Entity candidate : candidates)
                        {
                            AABB box = candidate.getBoundingBox().inflate(candidate.getPickRadius());
                            if (box.clip(currentStart, bestPos).isPresent())
                            {
                                passed.add(candidate);
                                allHitEntities.add(candidate);
                            }
                        }
                        if (!passed.isEmpty())
                        {
                            segmentEntities = List.copyOf(passed);
                        }
                    }
                }
            }

            double segLen = currentStart.distanceTo(bestPos);
            if (segLen < 1.0e-4 && step > 0)
            {
                segments.add(new Segment(currentDim, currentStart, bestPos, currentDir, segmentEntities, null));
                return new PortalRayResult(segments, winningBlockHit, winningZone, winningEntity,
                        List.copyOf(allHitEntities), bestPos, hitKind, totalDistance);
            }

            totalDistance += segLen;
            remainingRange -= segLen;

            if (winningPortal != null)
            {
                Level nextLevel = resolveLevel(currentLevel, winningPortal.exitPortal.getDimension());
                if (nextLevel == null)
                {
                    segments.add(new Segment(currentDim, currentStart, bestPos, currentDir, segmentEntities, null));
                    return new PortalRayResult(segments, null, null, null,
                            List.copyOf(allHitEntities), bestPos, HitKind.MISS, totalDistance);
                }

                Vec3 localDir = CoordUtil.toPortalCoords(winningPortal.entryPortal, currentDir);
                Vec3 exitDir = CoordUtil.fromPortalCoords(winningPortal.exitPortal, localDir, true).normalize();

                Vec3 localExitPos = new Vec3(0.15, winningPortal.hitLocalPos.y, winningPortal.hitLocalPos.z);
                Vec3 exitStart = CoordUtil.fromPortalCoords(winningPortal.exitPortal, localExitPos, false)
                                          .add(winningPortal.exitPortal.getPosition());

                PortalTransition transition = new PortalTransition(winningPortal.link.linkID, winningPortal.isPrimary,
                        bestPos, exitStart, exitDir, nextLevel.dimension());

                segments.add(new Segment(currentDim, currentStart, bestPos, currentDir, segmentEntities, transition));

                currentLevel = nextLevel;
                currentStart = exitStart;
                currentDir = exitDir;
                justExitedPortal = winningPortal.exitPortal;
                continue;
            }

            segments.add(new Segment(currentDim, currentStart, bestPos, currentDir, segmentEntities, null));
            return new PortalRayResult(segments, winningBlockHit, winningZone, winningEntity,
                    List.copyOf(allHitEntities), bestPos, hitKind, totalDistance);
        }

        Vec3 lastEnd = segments.isEmpty() ? currentStart : segments.getLast().end();
        return new PortalRayResult(segments, null, null, null,
                List.copyOf(allHitEntities), lastEnd, HitKind.MAX_SEGMENTS, totalDistance);
    }

    @Nullable
    private static PortalCandidate checkPortalHit(ClientPortalLink link, boolean isPrimary,
                                                  Portal entryPortal, Portal exitPortal,
                                                  @Nullable Portal justExitedPortal,
                                                  ResourceKey<Level> currentDim,
                                                  Vec3 segStart, Vec3 segEnd, double currentBestDistSqr)
    {
        if (entryPortal == null || exitPortal == null || !entryPortal.isInWorld() || !exitPortal.isInWorld())
            return null;

        if (entryPortal == justExitedPortal)
            return null;

        if (!currentDim.equals(entryPortal.getDimension()))
            return null;

        Vec3 portalPos = entryPortal.getPosition();
        if (portalPos == null)
            return null;

        Vec3 localStart = CoordUtil.toPortalCoords(entryPortal, segStart.subtract(portalPos));
        Vec3 localEnd = CoordUtil.toPortalCoords(entryPortal, segEnd.subtract(portalPos));

        double x0 = localStart.x();
        double x1 = localEnd.x();

        if (x0 <= 1.0e-4 || x1 > 1.0e-4)
            return null;

        double denom = x1 - x0;
        if (denom >= -1.0e-6)
            return null;

        double t = Math.clamp(-x0 / denom, 0.0, 1.0);
        if (t < 0.0 || t > 1.0)
            return null;

        double hitY = localStart.y() + (localEnd.y() - localStart.y()) * t;
        double hitZ = localStart.z() + (localEnd.z() - localStart.z()) * t;

        if (hitY < PORTAL_MIN_Y || hitY > PORTAL_MAX_Y || Math.abs(hitZ) > PORTAL_HALF_WIDTH)
            return null;

        Vec3 hitWorldPos = segStart.lerp(segEnd, t);
        Vec3 hitLocalPos = new Vec3(0, hitY, hitZ);
        double distSqr = segStart.distanceToSqr(hitWorldPos);

        if (distSqr > currentBestDistSqr + 1.0e-5)
            return null;

        return new PortalCandidate(link, isPrimary, entryPortal, exitPortal, hitWorldPos, hitLocalPos, distSqr);
    }

    @Nullable
    private static Level resolveLevel(Level currentLevel, ResourceKey<Level> targetDim)
    {
        if (currentLevel.dimension().equals(targetDim))
            return currentLevel;

        MinecraftServer server = currentLevel.getServer();
        return server != null ? server.getLevel(targetDim) : null;
    }

    private record PortalCandidate(ClientPortalLink link, boolean isPrimary,
                                   Portal entryPortal, Portal exitPortal, Vec3 hitWorldPos, Vec3 hitLocalPos, double distSqr) {}
}