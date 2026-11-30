package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public class SheaveRenderer extends SafeBlockEntityRenderer<SheaveBlockEntity> {

    public SheaveRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(SheaveBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null) return;

        BlockState state = be.getBlockState();
        var facing = state.getValue(SheaveBlock.FACING);
        ms.pushPose();
        PartialModel model = switch (state.getValue(SheaveBlock.SIZE)) {
            case SMALL -> RopewaysPartialModels.SHEAVE_HEAD_SMALL;
            case MEDIUM -> RopewaysPartialModels.SHEAVE_HEAD_MEDIUM;
            case LARGE -> RopewaysPartialModels.SHEAVE_HEAD;
        };
        SuperByteBuffer head = CachedBuffers.partial(model, state);
        ms.rotateAround(Axis.YP.rotationDegrees(180-facing.toYRot()), 0.5f, 0.5f, 0.5f);
        if(facing.getAxis().isVertical())
            ms.rotateAround(Axis.XP.rotationDegrees(facing == Direction.UP ? 90 : -90), 0.5f, 0.5f, 0.5f);
        ms.translate(0, Mth.sin(be.getWobble(partialTicks) * 20f)*0.05f, 0);
        head.light(light).renderInto(ms, buffer.getBuffer(RenderType.solid()));
        ms.popPose();

        RopeRenderer.render(be.getLevel(), be.getBlockPos(), be.link, partialTicks, ms, buffer);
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
