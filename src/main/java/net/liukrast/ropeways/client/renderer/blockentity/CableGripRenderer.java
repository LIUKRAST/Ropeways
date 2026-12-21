package net.liukrast.ropeways.client.renderer.blockentity;

import net.liukrast.ropeways.world.level.block.state.properties.GripStyle;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.CableGripPose;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import net.liukrast.ropeways.world.level.ropeway.SubLevelCarriers;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
public class CableGripRenderer extends SafeBlockEntityRenderer<CableGripBlockEntity> {
    private static final int MODEL_FORWARD = 1;
    private static final float PIVOT_X = 0.5f, PIVOT_Y = 11 / 16f, PIVOT_Z = 0.5f;
    private static final float HEAD_X = 5 / 16f, HEAD_Y = 14 / 16f, NEIGHBOUR_SCALE = 1 + 1 / 32f;
    private static final float HUGE_HEAD_X = 6 / 16f, HUGE_HEAD_Y = 12.5f / 16f;

    public CableGripRenderer(BlockEntityRendererProvider.Context ignored) {}

    @Override
    protected void renderSafe(CableGripBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        SuperByteBuffer arm = CachedBuffers.partial(RopewaysPartialModels.gripArm(be.getBlockState()), be.getBlockState());
        SuperByteBuffer jaw = CachedBuffers.partial(RopewaysPartialModels.gripClamp(be.getBlockState()), be.getBlockState());
        boolean flipped = flipped(be.getBlockState());
        pose(arm, jaw, subLevelPose(be, partialTicks), flipped);
        separate(jaw, be.getBlockState(), be.getBlockPos());
        arm.light(light).renderInto(ms, vc);
        jaw.light(light).renderInto(ms, vc);
    }

    private static boolean flipped(BlockState state) {
        return state.hasProperty(CableGripBlock.FLIPPED) && state.getValue(CableGripBlock.FLIPPED);
    }

    private static void pose(SuperByteBuffer arm, SuperByteBuffer jaw, @Nullable CableGripPose pose, boolean flipped) {
        if (pose != null) {
            arm.rotateAround(pose.arm(), PIVOT_X, PIVOT_Y, PIVOT_Z);
            jaw.rotateAround(pose.jaw(), PIVOT_X, PIVOT_Y, PIVOT_Z);
        }
        if (flipped) {
            arm.rotateCentered((float) Math.PI, Direction.UP);
            jaw.rotateCentered((float) Math.PI, Direction.UP);
        }
    }

    private static void separate(SuperByteBuffer jaw, BlockState state, BlockPos pos) {
        if (!state.hasProperty(CableGripBlock.STYLE)) return;
        GripStyle style = state.getValue(CableGripBlock.STYLE);
        if (style == GripStyle.STANDARD || ((pos.getX() + pos.getY() + pos.getZ()) & 1) == 0) return;
        float x = style == GripStyle.HUGE ? HUGE_HEAD_X : HEAD_X, y = style == GripStyle.HUGE ? HUGE_HEAD_Y : HEAD_Y;
        jaw.translate(x, y, 0).scale(NEIGHBOUR_SCALE, NEIGHBOUR_SCALE, 1).translate(-x, -y, 0);
    }

    @Nullable
    private static CableGripPose subLevelPose(CableGripBlockEntity be, float pt) {
        Vec3 rope = be.ropeDirection(pt), heading = be.ropeHeading(pt);
        SubLevelCarriers.Backend backend = SubLevelCarriers.backend();
        if (rope == null || heading == null || backend == null || be.getLevel() == null) return null;
        Quaternionf orientation = backend.orientation(be.getLevel(), be.getBlockPos(), pt);
        if (orientation != null) {
            Quaternionf inverse = new Quaternionf(orientation).conjugate();
            rope = rotate(inverse, rope);
            heading = rotate(inverse, heading);
        }
        return CableGripPose.of(rope, heading);
    }

    private static Vec3 rotate(Quaternionf q, Vec3 v) {
        Vector3f r = q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z));
        return new Vec3(r.x, r.y, r.z);
    }

    public static void renderInContraption(MovementContext context, VirtualRenderWorld renderWorld, ContraptionMatrices matrices, MultiBufferSource buffer) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        int light = LevelRenderer.getLightColor(renderWorld, context.localPos);
        var pt = AnimationTickHolder.getPartialTicks();

        SuperByteBuffer arm = CachedBuffers.partial(RopewaysPartialModels.gripArm(context.state), context.state);
        SuperByteBuffer jaw = CachedBuffers.partial(RopewaysPartialModels.gripClamp(context.state), context.state);
        arm.transform(matrices.getModel());
        jaw.transform(matrices.getModel());
        boolean flipped = flipped(context.state);
        pose(arm, jaw, ropePose(context, pt), flipped);
        separate(jaw, context.state, context.localPos);

        arm.light(light).useLevelLight(context.world, matrices.getWorld()).renderInto(matrices.getViewProjection(), vc);
        jaw.light(light).useLevelLight(context.world, matrices.getWorld()).renderInto(matrices.getViewProjection(), vc);
    }

    @Nullable
    private static CableGripPose ropePose(MovementContext context, float pt) {
        if (!(context.contraption.entity instanceof RopewayContraptionEntity carrier)) return null;
        Vec3 world = carrier.getRopeDirection(context.localPos, pt);
        if (world == null) return null;
        return CableGripPose.of(carrier.reverseRotation(world, pt), carrier.getLocalHeading(pt));
    }
}
