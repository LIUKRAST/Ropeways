package net.liukrast.ropeways.client.renderer.blockentity;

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

@OnlyIn(Dist.CLIENT)
public class CableGripRenderer extends SafeBlockEntityRenderer<CableGripBlockEntity> {
    private static final int MODEL_FORWARD = 1;
    private static final float PIVOT_X = 0.5f, PIVOT_Y = 11 / 16f, PIVOT_Z = 0.5f;

    public CableGripRenderer(BlockEntityRendererProvider.Context ignored) {}

    @Override
    protected void renderSafe(CableGripBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        CachedBuffers.partial(RopewaysPartialModels.CABLE_GRIP_ARM.get(be.getBlockState()), be.getBlockState()).light(light).renderInto(ms, vc);
        CachedBuffers.partial(RopewaysPartialModels.CABLE_GRIP_JAW.get(be.getBlockState()), be.getBlockState()).light(light).renderInto(ms, vc);
    }

    public static void renderInContraption(MovementContext context, VirtualRenderWorld renderWorld, ContraptionMatrices matrices, MultiBufferSource buffer) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        int light = LevelRenderer.getLightColor(renderWorld, context.localPos);
        var pt = AnimationTickHolder.getPartialTicks();

        SuperByteBuffer arm = CachedBuffers.partial(RopewaysPartialModels.CABLE_GRIP_ARM.get(context.state), context.state);
        SuperByteBuffer jaw = CachedBuffers.partial(RopewaysPartialModels.CABLE_GRIP_JAW.get(context.state), context.state);
        arm.transform(matrices.getModel());
        jaw.transform(matrices.getModel());

        CableGripPose pose = ropePose(context, pt);
        if (pose != null) {
            arm.rotateAround(pose.arm(), PIVOT_X, PIVOT_Y, PIVOT_Z);
            jaw.rotateAround(pose.jaw(), PIVOT_X, PIVOT_Y, PIVOT_Z);
        }

        arm.light(light).useLevelLight(context.world, matrices.getWorld()).renderInto(matrices.getViewProjection(), vc);
        jaw.light(light).useLevelLight(context.world, matrices.getWorld()).renderInto(matrices.getViewProjection(), vc);
    }

    @Nullable
    private static CableGripPose ropePose(MovementContext context, float pt) {
        if (!(context.contraption.entity instanceof RopewayContraptionEntity carrier)) return null;
        Vec3 world = carrier.getRopeDirection(context.localPos, pt);
        if (world == null) return null;
        Vec3 rope = carrier.reverseRotation(world, pt).scale(MODEL_FORWARD);
        Vec3 heading = carrier.getLocalHeading(pt).scale(MODEL_FORWARD);
        return CableGripPose.of(rope, heading);
    }
}
