package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.SnowGroomerBlock;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SnowGroomerRenderer extends SmartBlockEntityRenderer<SnowGroomerBlockEntity> {
    private static final float PIVOT_Y = 6 / 16f;
    private static final float PIVOT_Z = 14 / 16f;
    private static final float TIP_Y = 5 - 10;
    private static final float TIP_Z = -1 - 13;
    private static final float TIP_RADIUS = Mth.sqrt(TIP_Y * TIP_Y + TIP_Z * TIP_Z);
    private static final float TIP_PHASE = (float) Math.atan2(-TIP_Y, -TIP_Z);

    public SnowGroomerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(SnowGroomerBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof SnowGroomerBlock)) return;

        CachedBuffers.partial(RopewaysPartialModels.SNOW_GROOMER_HEAD, state)
                .rotateCentered(Axis.YP.rotationDegrees(-(state.getValue(SnowGroomerBlock.FACING).toYRot() + 180)))
                .translate(0, PIVOT_Y, PIVOT_Z)
                .rotate(Axis.XP.rotation(headAngle(be.getBladeHeight()) - headAngle(0)))
                .translate(0, -PIVOT_Y, -PIVOT_Z)
                .light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
    }

    private static float headAngle(int bladeHeight) {
        float tipHeight = bladeHeight * 2 - PIVOT_Y * 16;
        return TIP_PHASE + (float) Math.asin(Mth.clamp(tipHeight / TIP_RADIUS, -1, 1));
    }
}
