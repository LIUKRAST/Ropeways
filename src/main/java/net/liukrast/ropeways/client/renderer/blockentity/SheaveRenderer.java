package net.liukrast.ropeways.client.renderer.blockentity;

import net.liukrast.ropeways.RopewaysClientConfig;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveSupportBehaviour;
import net.liukrast.ropeways.world.level.ropeway.SheaveSupportHandler;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveFacing;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveSize;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import net.liukrast.ropeways.client.VirtualSheaveInteraction;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;


import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public class SheaveRenderer extends SafeBlockEntityRenderer<SheaveBlockEntity> {
    private static final double OFFSET = 0.5 + 4 / 16.0;
    private static final double HALF_HEIGHT = 5 / 16.0;
    private static final double TILE = 0.5;
    private static final int SAMPLES = 16;
    private static final RandomSource QUAD_RANDOM = RandomSource.create(42);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    public SheaveRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(SheaveBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null) return;

        BlockState state = be.getBlockState();
        SheaveFacing facing = state.getValue(SheaveBlock.FACING);
        SheaveSize size = state.getValue(SheaveBlock.SIZE);
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());
        float wobble = Mth.sin(be.getWobble(partialTicks) * 20f) * 0.05f;

        Vec3 offset = be.getOffset();
        ms.pushPose();
        ms.translate(offset.x, offset.y, offset.z);
        orient(ms, facing, be.yawDegrees());
        if (facing.isDiagonal() || state.getValue(SheaveBlock.FREE)) render(base(size), state, ms, solid, light);
        ms.translate(0, wobble, 0);
        render(head(size), state, ms, solid, light);
        ms.popPose();

        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        for (Map.Entry<BlockPos, SheaveCurve.Shape> entry : be.curves.owned().entrySet()) {
            SheaveCurve.Shape shape = entry.getValue();
            int crack = VirtualSheaveInteraction.crack(be.getBlockPos(), entry.getKey());
            for (int i = 0; i < shape.centers().size(); i++) {
                Vec3 center = shape.centers().get(i);
                Vec3 axis = shape.axes().get(i);
                int virtualLight = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(center));
                ms.pushPose();
                ms.translate(center.x - origin.x - 0.5, center.y - origin.y - 0.5, center.z - origin.z - 0.5);
                ms.rotateAround(Axis.YP.rotationDegrees(VirtualSheaveInteraction.yaw(axis)), 0.5f, 0.5f, 0.5f);
                render(base(size), state, ms, solid, virtualLight);
                if (crack >= 0) render(base(size), state, ms, crumbling(buffer, ms, crack), virtualLight);
                ms.translate(0, Mth.sin(be.getVirtualWobble(entry.getKey(), i, partialTicks) * 20f) * 0.05f, 0);
                render(head(size), state, ms, solid, virtualLight);
                if (crack >= 0) render(head(size), state, ms, crumbling(buffer, ms, crack), virtualLight);
                ms.popPose();
            }
            if (be.curves.supported(entry.getKey()))
                renderGirder(be, state, entry.getKey(), shape, origin, ms, solid);
        }

        for (SheaveSupportBehaviour.Support support : be.supports.supports())
            renderArm(be, support.pos(), origin, ms, solid);

        RopeRenderer.render(be.getLevel(), be.getBlockPos(), be.link, partialTicks, ms, buffer);
    }

    private static void renderGirder(SheaveBlockEntity be, BlockState state, BlockPos partner, SheaveCurve.Shape shape, Vec3 origin, PoseStack ms, VertexConsumer consumer) {
        List<Vec3> points = new ArrayList<>();
        List<Vec3> axes = new ArrayList<>();
        Vec3 firstAxis = be.axis();
        points.add(behind(be.center(), firstAxis));
        axes.add(firstAxis);
        for (int i = 0; i < shape.centers().size(); i++) {
            points.add(behind(shape.centers().get(i), shape.axes().get(i)));
            axes.add(shape.axes().get(i));
        }
        BlockState partnerState = be.getLevel().getBlockState(partner);
        if (partnerState.getBlock() instanceof SheaveBlock) {
            Vec3 axis = SheaveBlockEntity.axisAt(be.getLevel(), partner);
            if (axis.dot(axes.getLast()) > 0) {
                points.add(behind(SheaveBlockEntity.centerAt(be.getLevel(), partner), axis));
                axes.add(axis);
            }
        }
        if (points.size() < 2) return;
        renderBeam(be, smooth(points, axes), origin, ms, consumer);
    }

    private static void renderArm(SheaveBlockEntity be, BlockPos support, Vec3 origin, PoseStack ms, VertexConsumer consumer) {
        Vec3 to = be.center().subtract(be.axis().scale(SheaveSupportHandler.ATTACH_DEPTH));
        Vec3 from = SheaveSupportHandler.supportPoint(support, to);
        double length = from.distanceTo(to);
        if (length < 1e-3) return;
        int tiles = Math.max(1, (int) Math.round(length / TILE));
        List<Vec3> line = new ArrayList<>(tiles + 1);
        for (int i = 0; i <= tiles; i++) line.add(from.lerp(to, (double) i / tiles));
        renderBeam(be, line, origin, ms, consumer);
    }

    private static void renderBeam(SheaveBlockEntity be, List<Vec3> line, Vec3 origin, PoseStack ms, VertexConsumer consumer) {
        Frame[] frames = frames(line);
        List<BakedQuad> top = quads(AllPartialModels.GIRDER_SEGMENT_TOP);
        List<BakedQuad> middle = quads(AllPartialModels.GIRDER_SEGMENT_MIDDLE);
        List<BakedQuad> bottom = quads(AllPartialModels.GIRDER_SEGMENT_BOTTOM);
        PoseStack.Pose pose = ms.last();
        for (int i = 1; i < line.size(); i++) {
            Frame from = frames[i - 1], to = frames[i];
            int light = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(from.point().add(to.point()).scale(0.5)));
            bend(top, from, to, HALF_HEIGHT, origin, pose, consumer, light);
            bend(middle, from, to, 0, origin, pose, consumer, light);
            bend(bottom, from, to, -HALF_HEIGHT, origin, pose, consumer, light);
        }
    }

    private record Frame(Vec3 point, Vec3 side, Vec3 up, Vec3 forward) {}

    private static Frame[] frames(List<Vec3> line) {
        int last = line.size() - 1;
        Frame[] frames = new Frame[line.size()];
        for (int i = 0; i <= last; i++) {
            Vec3 forward = line.get(Math.min(i + 1, last)).subtract(line.get(Math.max(i - 1, 0))).normalize();
            Vec3 up = UP.subtract(forward.scale(UP.dot(forward)));
            up = up.lengthSqr() < 1e-8 ? new Vec3(1, 0, 0) : up.normalize();
            frames[i] = new Frame(line.get(i), up.cross(forward), up, forward);
        }
        return frames;
    }

    private static List<BakedQuad> quads(PartialModel model) {
        BakedModel baked = model.get();
        List<BakedQuad> quads = new ArrayList<>(baked.getQuads(null, null, QUAD_RANDOM, ModelData.EMPTY, null));
        for (Direction direction : Direction.values())
            quads.addAll(baked.getQuads(null, direction, QUAD_RANDOM, ModelData.EMPTY, null));
        return quads;
    }

    private static void bend(List<BakedQuad> quads, Frame from, Frame to, double height, Vec3 origin, PoseStack.Pose pose, VertexConsumer consumer, int light) {
        int stride = DefaultVertexFormat.BLOCK.getVertexSize() / 4;
        for (BakedQuad quad : quads) {
            int[] data = quad.getVertices();
            for (int v = 0; v < 4; v++) {
                int o = v * stride;
                float x = Float.intBitsToFloat(data[o]), y = Float.intBitsToFloat(data[o + 1]), z = Float.intBitsToFloat(data[o + 2]);
                int color = data[o + 3];
                float u = Float.intBitsToFloat(data[o + 4]), w = Float.intBitsToFloat(data[o + 5]);
                int normal = data[o + 7];
                double t = Mth.clamp(z / TILE, 0, 1);
                Vec3 side = from.side().lerp(to.side(), t);
                Vec3 up = from.up().lerp(to.up(), t);
                Vec3 forward = from.forward().lerp(to.forward(), t);
                Vec3 position = from.point().lerp(to.point(), t).add(side.scale(x)).add(up.scale(y + height)).subtract(origin);
                Vec3 n = side.scale((byte) normal / 127f).add(up.scale((byte) (normal >> 8) / 127f)).add(forward.scale((byte) (normal >> 16) / 127f)).normalize();
                float shade = quad.isShade() ? diffuse(n) : 1;
                consumer.addVertex(pose, (float) position.x, (float) position.y, (float) position.z)
                        .setColor((color & 255) / 255f * shade, ((color >> 8) & 255) / 255f * shade, ((color >> 16) & 255) / 255f * shade, 1)
                        .setUv(u, w)
                        .setLight(light)
                        .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
            }
        }
    }

    private static float diffuse(Vec3 n) {
        return (float) Math.min(n.x * n.x * 0.6 + n.y * n.y * (n.y > 0 ? 1 : 0.5) + n.z * n.z * 0.8, 1);
    }

    private static Vec3 behind(Vec3 center, Vec3 axis) {
        return center.subtract(new Vec3(axis.x, 0, axis.z).normalize().scale(OFFSET));
    }

    private static List<Vec3> smooth(List<Vec3> points, List<Vec3> axes) {
        int last = points.size() - 1;
        Vec3[] tangents = new Vec3[points.size()];
        tangents[0] = endTangent(points.get(0), points.get(1), axes.get(0));
        tangents[last] = endTangent(points.get(last - 1), points.get(last), axes.get(last));
        for (int i = 1; i < last; i++) tangents[i] = points.get(i + 1).subtract(points.get(i - 1)).scale(0.5);

        List<Vec3> samples = new ArrayList<>();
        List<Double> lengths = new ArrayList<>();
        samples.add(points.get(0));
        lengths.add(0.0);
        for (int i = 0; i < last; i++)
            for (int j = 1; j <= SAMPLES; j++) {
                Vec3 point = hermite(points.get(i), tangents[i], points.get(i + 1), tangents[i + 1], (double) j / SAMPLES);
                lengths.add(lengths.getLast() + point.distanceTo(samples.getLast()));
                samples.add(point);
            }

        double total = lengths.getLast();
        int tiles = Math.max(1, (int) Math.round(total / TILE));
        List<Vec3> line = new ArrayList<>(tiles + 1);
        int k = 1;
        for (int t = 0; t <= tiles; t++) {
            double target = total * t / tiles;
            while (k < samples.size() - 1 && lengths.get(k) < target) k++;
            double span = lengths.get(k) - lengths.get(k - 1);
            double f = span < 1e-9 ? 0 : Mth.clamp((target - lengths.get(k - 1)) / span, 0, 1);
            line.add(samples.get(k - 1).lerp(samples.get(k), f));
        }
        return line;
    }

    private static Vec3 endTangent(Vec3 from, Vec3 to, Vec3 axis) {
        Vec3 chord = to.subtract(from);
        Vec3 direction = SheaveCurve.ropeDirection(axis);
        if (direction.lengthSqr() < 1e-8) return chord;
        if (direction.dot(chord) < 0) direction = direction.reverse();
        return direction.scale(Math.hypot(chord.x, chord.z)).add(0, chord.y, 0);
    }

    private static Vec3 hermite(Vec3 p0, Vec3 m0, Vec3 p1, Vec3 m1, double t) {
        double t2 = t * t, t3 = t2 * t;
        return p0.scale(2 * t3 - 3 * t2 + 1).add(m0.scale(t3 - 2 * t2 + t)).add(p1.scale(-2 * t3 + 3 * t2)).add(m1.scale(t3 - t2));
    }

    private static VertexConsumer crumbling(MultiBufferSource buffer, PoseStack ms, int stage) {
        return new SheetedDecalTextureGenerator(buffer.getBuffer(ModelBakery.DESTROY_TYPES.get(stage)), ms.last(), 1);
    }

    private static void orient(PoseStack ms, SheaveFacing facing, float yaw) {
        if (facing.isVertical()) {
            ms.rotateAround(Axis.YP.rotationDegrees(-90), 0.5f, 0.5f, 0.5f);
            ms.rotateAround(Axis.XP.rotationDegrees(facing == SheaveFacing.UP ? 90 : -90), 0.5f, 0.5f, 0.5f);
            return;
        }
        ms.rotateAround(Axis.YP.rotationDegrees(180 - yaw), 0.5f, 0.5f, 0.5f);
    }

    private static void render(PartialModel model, BlockState state, PoseStack ms, VertexConsumer consumer, int light) {
        CachedBuffers.partial(model, state).light(light).renderInto(ms, consumer);
    }

    private static PartialModel head(SheaveSize size) {
        return switch (size) {
            case SMALL -> RopewaysPartialModels.SHEAVE_HEAD_SMALL;
            case MEDIUM -> RopewaysPartialModels.SHEAVE_HEAD_MEDIUM;
            case LARGE -> RopewaysPartialModels.SHEAVE_HEAD;
        };
    }

    private static PartialModel base(SheaveSize size) {
        return switch (size) {
            case SMALL -> RopewaysPartialModels.SHEAVE_BASE_SMALL;
            case MEDIUM -> RopewaysPartialModels.SHEAVE_BASE_MEDIUM;
            case LARGE -> RopewaysPartialModels.SHEAVE_BASE;
        };
    }

    @Override
    public boolean shouldRenderOffScreen(@NotNull SheaveBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return RopewaysClientConfig.cableViewDistance();
    }

    @Override
    public boolean shouldRender(@NotNull SheaveBlockEntity be, @NotNull Vec3 camera) {
        return RopeRenderer.inRange(be, be.link, camera);
    }
}
