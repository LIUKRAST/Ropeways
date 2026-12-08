package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.ropeways.world.level.block.SnowCannonBlock;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SnowCannonRenderer extends SmartBlockEntityRenderer<SnowCannonBlockEntity> {
    public SnowCannonRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(SnowCannonBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(SnowCannonBlock.FACING);
        VertexConsumer consumer = buffer.getBuffer(RenderType.cutoutMipped());
        int lightBehind = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(facing.getOpposite()));
        int lightInFront = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(facing));

        KineticBlockEntityRenderer.standardKineticRotationTransform(
                CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, facing.getOpposite()), be, lightBehind)
                .renderInto(ms, consumer);
        KineticBlockEntityRenderer.kineticRotationTransform(
                CachedBuffers.partialFacing(AllPartialModels.ENCASED_FAN_INNER, state, facing.getOpposite()), be, facing.getAxis(), fanAngle(be), lightInFront)
                .renderInto(ms, consumer);
    }

    private static float fanAngle(SnowCannonBlockEntity be) {
        float speed = be.getSpeed() * 5;
        if (speed > 0) speed = Mth.clamp(speed, 80, 64 * 20);
        if (speed < 0) speed = Mth.clamp(speed, -64 * 20, -80);
        float time = AnimationTickHolder.getRenderTime(be.getLevel());
        return (time * speed * 3 / 10f) % 360 * Mth.DEG_TO_RAD;
    }
}
