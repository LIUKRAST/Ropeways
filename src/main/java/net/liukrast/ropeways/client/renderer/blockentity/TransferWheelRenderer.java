package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.entity.TransferWheelBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class TransferWheelRenderer extends SafeBlockEntityRenderer<TransferWheelBlockEntity> {
    private static final float SCALE = 1.6f;

    public TransferWheelRenderer(BlockEntityRendererProvider.Context ignored) {}

    @Override
    protected void renderSafe(TransferWheelBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction.Axis axis = state.getValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS);
        KineticBlockEntityRenderer.renderRotatingKineticBlock(be, KineticBlockEntityRenderer.shaft(axis), ms, buffer.getBuffer(RenderType.solid()), light);
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        if (axis == Direction.Axis.X) ms.mulPose(Axis.YP.rotationDegrees(90));
        ms.mulPose(Axis.ZP.rotation(KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), axis)));
        ms.scale(SCALE, SCALE, 1);
        ms.translate(-0.5, -0.5, -0.5);
        CachedBuffers.partial(RopewaysPartialModels.SHEAVE_HEAD_SMALL, state).light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        ms.popPose();
    }
}
