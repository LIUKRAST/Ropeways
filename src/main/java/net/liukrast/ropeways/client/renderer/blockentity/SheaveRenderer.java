package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveFacing;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveSize;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

@OnlyIn(Dist.CLIENT)
public class SheaveRenderer extends SafeBlockEntityRenderer<SheaveBlockEntity> {

    public SheaveRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(SheaveBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null) return;

        BlockState state = be.getBlockState();
        SheaveFacing facing = state.getValue(SheaveBlock.FACING);
        SheaveSize size = state.getValue(SheaveBlock.SIZE);
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());
        float wobble = Mth.sin(be.getWobble(partialTicks) * 20f) * 0.05f;

        ms.pushPose();
        orient(ms, facing);
        if (facing.isDiagonal()) render(base(size), state, ms, solid, light);
        ms.translate(0, wobble, 0);
        render(head(size), state, ms, solid, light);
        ms.popPose();

        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        for (Map.Entry<BlockPos, SheaveCurve.Shape> entry : be.curves.owned().entrySet()) {
            SheaveCurve.Shape shape = entry.getValue();
            for (int i = 0; i < shape.centers().size(); i++) {
                Vec3 center = shape.centers().get(i);
                Vec3 axis = shape.axes().get(i);
                int virtualLight = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(center));
                ms.pushPose();
                ms.translate(center.x - origin.x - 0.5, center.y - origin.y - 0.5, center.z - origin.z - 0.5);
                ms.rotateAround(Axis.YP.rotationDegrees(180 - (float) Math.toDegrees(Math.atan2(-axis.x, axis.z))), 0.5f, 0.5f, 0.5f);
                render(base(size), state, ms, solid, virtualLight);
                ms.translate(0, Mth.sin(be.getVirtualWobble(entry.getKey(), i, partialTicks) * 20f) * 0.05f, 0);
                render(head(size), state, ms, solid, virtualLight);
                ms.popPose();
            }
        }

        RopeRenderer.render(be.getLevel(), be.getBlockPos(), be.link, partialTicks, ms, buffer);
    }

    private static void orient(PoseStack ms, SheaveFacing facing) {
        if (facing.isVertical()) {
            ms.rotateAround(Axis.YP.rotationDegrees(-90), 0.5f, 0.5f, 0.5f);
            ms.rotateAround(Axis.XP.rotationDegrees(facing == SheaveFacing.UP ? 90 : -90), 0.5f, 0.5f, 0.5f);
            return;
        }
        ms.rotateAround(Axis.YP.rotationDegrees(180 - facing.yRot()), 0.5f, 0.5f, 0.5f);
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
        return 128;
    }
}
