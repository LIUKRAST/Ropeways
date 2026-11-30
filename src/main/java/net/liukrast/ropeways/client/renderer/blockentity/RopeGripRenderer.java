package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.entity.RopeGripBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Quaternionf;

@OnlyIn(Dist.CLIENT)
public class RopeGripRenderer extends SafeBlockEntityRenderer<RopeGripBlockEntity> {

    public RopeGripRenderer(BlockEntityRendererProvider.Context ignored) {}

    @Override
    protected void renderSafe(RopeGripBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        VertexConsumer vc = buffer.getBuffer(RenderType.solid());
        CachedBuffers.partial(RopewaysPartialModels.ROPE_GRIP_ARM, be.getBlockState()).light(light).renderInto(ms, vc);
        CachedBuffers.partial(RopewaysPartialModels.ROPE_GRIP_JAW, be.getBlockState()).light(light).renderInto(ms, vc);
    }

    public static void renderInContraption(MovementContext context, VirtualRenderWorld renderWorld, ContraptionMatrices matrices, MultiBufferSource buffer) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        int light = LevelRenderer.getLightColor(renderWorld, context.localPos);
        var pt = AnimationTickHolder.getPartialTicks();

        SuperByteBuffer arm = CachedBuffers.partial(RopewaysPartialModels.ROPE_GRIP_ARM, context.state);
        SuperByteBuffer jaw = CachedBuffers.partial(RopewaysPartialModels.ROPE_GRIP_JAW, context.state);

        if(context.contraption.entity instanceof RopewayContraptionEntity carrier) {
            Vec3 world = carrier.getRopeDirection(context.localPos, pt);
            if (world != null) {
                // rope direction in the contraption's own frame: the carrier's yaw is already applied by the matrices
                Vec3 rope = carrier.reverseRotation(world, pt);
                // a rope is a line, not an arrow: keep it on the +Z side the models are drawn along
                if (rope.z < 0) rope = rope.scale(-1);
                double rise = Mth.clamp(rope.y, -1, 1);
                double run = Math.sqrt(1 - rise * rise);
                float yaw = (float) Math.atan2(rope.x, rope.z);
                float pitch = (float) -Math.atan2(rise, run);

                Quaternionf yawRot = Axis.YP.rotation(yaw);
                // the arm only turns around Y, the jaw also tilts around X about the rope it clamps
                arm.rotateAround(yawRot, 0.5f, 0, 0.5f);
                jaw.rotateAround(new Quaternionf(yawRot).mul(Axis.XP.rotation(pitch)), 0.5f, 1f, 0.5f);
                //TODO: Get rope thickness
            }
        }

        arm.light(light).useLevelLight(context.world, matrices.getWorld()).renderInto(matrices.getViewProjection(), vc);
        jaw.light(light).useLevelLight(context.world, matrices.getWorld()).renderInto(matrices.getViewProjection(), vc);
    }
}
