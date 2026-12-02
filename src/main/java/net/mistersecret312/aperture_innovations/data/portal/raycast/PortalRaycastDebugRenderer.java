package net.mistersecret312.aperture_innovations.data.portal.raycast;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mistersecret312.aperture_innovations.ApertureInnovations;
import net.mistersecret312.aperture_innovations.utilities.PortalUtilities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;

@EventBusSubscriber(modid = ApertureInnovations.MODID, value = Dist.CLIENT)
public final class PortalRaycastDebugRenderer {

    private static final double RANGE = 64.0;
    private static final float MARKER_HALF_EXTENT = 0.08f;

    private PortalRaycastDebugRenderer() {}

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event)
    {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)
            return;
        if(true)
            return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null)
            return;

        ResourceKey<Level> currentDim = level.dimension();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        Vec3 eyePos = player.getEyePosition(partialTick);
        Vec3 lookDir = player.getViewVector(partialTick);

        PortalRayResult result = PortalRaycaster.raycast(level,
                eyePos, lookDir, RANGE, player, new EntityRaycastOptions(EntityHitMode.NONE, entity -> true));

        List<Segment> segments = result.segments();
        if (segments.isEmpty())
            return;

        Vec3 cameraPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer lines = bufferSource.getBuffer(RenderType.lines());

        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y-0.05, -cameraPos.z);

		for(Segment seg : segments)
		{
			if(!seg.dimension().equals(currentDim))
                continue;

			boolean traversedPortal = seg.exitPortal() != null;
			float[] segColor = traversedPortal ? new float[]{0.85f, 0.92f, 1.0f, 1.0f} : colorForHitKind(result.finalKind());

			drawLine(poseStack, lines, seg.start(), seg.end(), segColor[0], segColor[1], segColor[2], segColor[3]);

			if(seg.exitPortal() != null)
			{
				drawCross(poseStack, lines, seg.exitPortal().entryWorldPos(), 0.06f, 0.3f, 0.8f, 1.0f, 1.0f);
				if(seg.exitPortal().targetDimension().equals(currentDim))
					drawCross(poseStack, lines, seg.exitPortal().exitWorldPos(), 0.06f, 0.3f, 1.0f, 0.8f, 1.0f);
			}
		}

        Segment lastSeg = segments.getLast();
        Vec3 endPos = result.finalHitPos();
        if (endPos != null && lastSeg.dimension().equals(currentDim)) {
            float[] c = colorForHitKind(result.finalKind());
            AABB markerBox = new AABB(
                    endPos.x - MARKER_HALF_EXTENT,
                    endPos.y - MARKER_HALF_EXTENT,
                    endPos.z - MARKER_HALF_EXTENT,
                    endPos.x + MARKER_HALF_EXTENT,
                    endPos.y + MARKER_HALF_EXTENT,
                    endPos.z + MARKER_HALF_EXTENT
            );
            LevelRenderer.renderLineBox(poseStack, lines, markerBox, c[0], c[1], c[2], c[3]);
            drawCross(poseStack, lines, endPos, MARKER_HALF_EXTENT * 1.5f, c[0], c[1], c[2], c[3]);

            if (result.finalKind() == HitKind.BLOCK && result.finalBlockHit() != null)
            {
                Direction normalDir = result.finalBlockHit().getDirection();
                Vec3 normalEnd = endPos.add(Vec3.atLowerCornerOf(normalDir.getNormal()).scale(0.25));
                drawLine(poseStack, lines, endPos, normalEnd, c[0], c[1], c[2], c[3]);
            }
        }

        poseStack.popPose();

        RenderSystem.lineWidth(2.0f);
        bufferSource.endBatch(RenderType.lines());
        RenderSystem.lineWidth(1.0f);
    }

    private static float[] colorForHitKind(HitKind kind)
    {
        return switch (kind) {
            case BLOCK -> new float[]{0.2f, 1.0f, 0.3f, 1.0f};
            case COLLISION_ZONE -> new float[]{0.1f, 0.9f, 1.0f, 1.0f};
            case ENTITY -> new float[]{1.0f, 0.25f, 0.9f, 1.0f};
            case MISS -> new float[]{1.0f, 0.85f, 0.1f, 1.0f};
            case MAX_SEGMENTS -> new float[]{1.0f, 0.2f, 0.25f, 1.0f};
        };
    }

    private static void drawLine(PoseStack poseStack, VertexConsumer consumer,
            Vec3 a, Vec3 b,
            float r, float g, float bl, float alpha)
    {
        Matrix4f mat = poseStack.last().pose();
        Vec3 diff = b.subtract(a);
        double len = diff.length();
        float nx = len > 0 ? (float) (diff.x / len) : 0.0f;
        float ny = len > 0 ? (float) (diff.y / len) : 1.0f;
        float nz = len > 0 ? (float) (diff.z / len) : 0.0f;

        consumer.addVertex(mat, (float) a.x, (float) a.y, (float) a.z)
                .setColor(r, g, bl, alpha)
                .setNormal(poseStack.last(), nx, ny, nz);
        consumer.addVertex(mat, (float) b.x, (float) b.y, (float) b.z)
                .setColor(r, g, bl, alpha)
                .setNormal(poseStack.last(), nx, ny, nz);
    }

    private static void drawCross(PoseStack poseStack, VertexConsumer consumer,
            Vec3 center, float radius,
            float r, float g, float bl, float alpha)
    {
        drawLine(poseStack, consumer, center.add(-radius, 0, 0), center.add(radius, 0, 0), r, g, bl, alpha);
        drawLine(poseStack, consumer, center.add(0, -radius, 0), center.add(0, radius, 0), r, g, bl, alpha);
        drawLine(poseStack, consumer, center.add(0, 0, -radius), center.add(0, 0, radius), r, g, bl, alpha);
    }
}