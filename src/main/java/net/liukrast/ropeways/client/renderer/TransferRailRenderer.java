package net.liukrast.ropeways.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.liukrast.ropeways.RopewaysClientConfig;
import net.liukrast.ropeways.client.ClientRopeways;
import net.liukrast.ropeways.world.level.block.entity.TransferWheelBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

public final class TransferRailRenderer {
    private static final RenderType TYPE = RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("create", "textures/block/gantry_shaft.png"));
    private static final double STEP = 0.25;
    private static final double HALF = 2 / 16d;
    private static final float SIDE = 4 / 16f;
    private static final float FACE = 6 / 16f;
    private static final float MARGIN = 1 / 16f;

    private record Drive(double s, double angle) {}

    private TransferRailRenderer() {}

    public static void render(RenderLevelStageEvent event) {
        Level level = Minecraft.getInstance().level;
        if (level == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || ClientRopeways.rails().isEmpty()) return;
        Vec3 camera = event.getCamera().getPosition();
        double range = Mth.square((double) RopewaysClientConfig.cableViewDistance());
        MultiBufferSource.BufferSource buffer = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = buffer.getBuffer(TYPE);
        PoseStack ms = event.getPoseStack();
        for (ClientRopeways.ClientRail rail : ClientRopeways.rails()) {
            RopePath path = rail.path();
            if (path.point(0).distanceToSqr(camera) > range && path.point(path.length()).distanceToSqr(camera) > range) continue;
            draw(path, path.length(), drives(level, rail.nodes(), rail.nodeS()), camera, ms, vc, at -> level.isLoaded(at) ? LevelRenderer.getLightColor(level, at) : -1);
        }
        buffer.endBatch(TYPE);
    }

    public static void draw(LevelAccessor level, RopePath path, List<BlockPos> nodes, List<Double> nodeS, double to, PoseStack ms, MultiBufferSource buffer, int light) {
        draw(path, to, drives(level, nodes, nodeS), Vec3.ZERO, ms, buffer.getBuffer(TYPE), at -> light);
    }

    private static List<Drive> drives(LevelAccessor level, List<BlockPos> nodes, List<Double> nodeS) {
        List<Drive> drives = new ArrayList<>();
        float time = AnimationTickHolder.getRenderTime(level);
        for (int i = 0; i < nodes.size(); i++)
            if (level.getBlockEntity(nodes.get(i)) instanceof TransferWheelBlockEntity wheel)
                drives.add(new Drive(nodeS.get(i), Math.toRadians(time * Math.abs(wheel.getSpeed()) * 0.3 % 360)));
        return drives;
    }

    private static double angle(List<Drive> drives, double s) {
        double angle = 0, best = Double.MAX_VALUE;
        for (Drive drive : drives) {
            double distance = Math.abs(drive.s - s);
            if (distance >= best) continue;
            best = distance;
            angle = drive.angle;
        }
        return angle;
    }

    private static void draw(RopePath path, double to, List<Drive> drives, Vec3 camera, PoseStack ms, VertexConsumer vc, ToIntFunction<BlockPos> light) {
        int steps = Math.max(1, Mth.ceil(to / STEP));
        for (int i = 0; i < steps; i++) {
            double from = to * i / steps, until = to * (i + 1) / steps, middle = (from + until) / 2;
            int color = light.applyAsInt(BlockPos.containing(path.point(middle)));
            if (color < 0) continue;
            double angle = angle(drives, middle);
            segment(vc, ms, ring(path, from, angle, camera), ring(path, until, angle, camera), color, (float) (from - Math.floor(from)), (float) (until - from));
        }
    }

    private static Vec3[] ring(RopePath path, double s, double angle, Vec3 camera) {
        Vec3 along = path.point(s + STEP / 2).subtract(path.point(s - STEP / 2)).normalize();
        Vec3 across = along.cross(new Vec3(0, 1, 0));
        across = across.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : across.normalize();
        Vec3 up = across.cross(along).normalize();
        double cos = Math.cos(angle) * HALF, sin = Math.sin(angle) * HALF;
        Vec3 a = across.scale(cos).add(up.scale(sin)), b = up.scale(cos).subtract(across.scale(sin));
        Vec3 center = path.point(s).subtract(camera);
        return new Vec3[]{center.add(a).add(b), center.subtract(a).add(b), center.subtract(a).subtract(b), center.add(a).subtract(b)};
    }

    private static void segment(VertexConsumer vc, PoseStack ms, Vec3[] from, Vec3[] to, int light, float v, float length) {
        for (int k = 0; k < 4; k++) {
            int n = (k + 1) % 4;
            float u = k % 2 * FACE + MARGIN;
            Vec3 normal = from[k].add(from[n]).subtract(from[(k + 2) % 4]).subtract(from[(k + 3) % 4]).normalize();
            vertex(vc, ms, from[k], u, v, normal, light);
            vertex(vc, ms, from[n], u + SIDE, v, normal, light);
            vertex(vc, ms, to[n], u + SIDE, v + length, normal, light);
            vertex(vc, ms, to[k], u, v + length, normal, light);
        }
    }

    private static void vertex(VertexConsumer vc, PoseStack ms, Vec3 p, float u, float v, Vec3 n, int light) {
        PoseStack.Pose pose = ms.last();
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
