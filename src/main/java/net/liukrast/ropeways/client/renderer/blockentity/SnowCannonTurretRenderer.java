package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonTurretBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SnowCannonTurretRenderer extends SmartBlockEntityRenderer<SnowCannonTurretBlockEntity> {
    private static final Vec3 HEAD_CENTER = new Vec3(.5, .5, .5);

    public SnowCannonTurretRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(SnowCannonTurretBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        BlockState state = be.getBlockState();
        float yaw = be.yaw.getValue(partialTicks);
        float pitch = be.pitch.getValue(partialTicks);
        Vec3 pivot = SnowCannonTurretBlockEntity.HEAD_PIVOT;

        KineticBlockEntityRenderer.renderRotatingBuffer(be, CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, Direction.DOWN),
                ms, buffer.getBuffer(RenderType.solid()), light);

        VertexConsumer consumer = buffer.getBuffer(RenderType.cutoutMipped());

        CachedBuffers.partial(RopewaysPartialModels.SNOW_CANNON_TURRET_SWIVEL, state)
                .rotateCentered(Axis.YP.rotationDegrees(yaw))
                .light(light)
                .renderInto(ms, consumer);

        CachedBuffers.partial(RopewaysPartialModels.SNOW_CANNON_TURRET_HEAD, state)
                .translate(pivot.x, pivot.y, pivot.z)
                .rotate(Axis.YP.rotationDegrees(yaw))
                .rotate(Axis.XP.rotationDegrees(pitch))
                .translate(-HEAD_CENTER.x, -HEAD_CENTER.y, -HEAD_CENTER.z)
                .light(light)
                .renderInto(ms, consumer);
    }
}
