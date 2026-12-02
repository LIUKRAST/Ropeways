package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.DyedBlock;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public class BullwheelRenderer extends SafeBlockEntityRenderer<BullwheelBlockEntity> {

    public BullwheelRenderer(BlockEntityRendererProvider.Context ignored) {}

    @Override
    protected void renderSafe(BullwheelBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null) return;

        BlockState state = be.getBlockState();
        if(!(state.getBlock() instanceof DyedBlock dyed)) return;

        Direction.Axis axis = state.getValue(BullwheelBlock.AXIS);
        KineticBlockEntityRenderer.renderRotatingKineticBlock(be, KineticBlockEntityRenderer.shaft(axis), ms,
                buffer.getBuffer(RenderType.solid()), light);

        ms.pushPose();
        switch (axis) {
            case X -> ms.rotateAround(Axis.ZP.rotationDegrees(-90), 0.5f, 0.5f, 0.5f);
            case Z -> ms.rotateAround(Axis.XP.rotationDegrees(90), 0.5f, 0.5f, 0.5f);
            default -> {}
        }

        ms.rotateAround(Axis.YP.rotation(KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), axis)), 0.5f, 0, 0.5f);
        CachedBuffers.partial(RopewaysPartialModels.BULLWHEEL_ROTATING.get(dyed.getColor()), state).light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        ms.popPose();

        RopeRenderer.render(be.getLevel(), be.getBlockPos(), be.link, partialTicks, ms, buffer);
    }

    @Override
    public boolean shouldRenderOffScreen(@NotNull BullwheelBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
