package net.liukrast.ropeways.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.PisteMarkerBlock;
import net.liukrast.ropeways.world.level.block.entity.PisteMarkerBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class PisteMarkerRenderer extends SafeBlockEntityRenderer<PisteMarkerBlockEntity> {
    private static final float TEXT_SCALE = 1 / 24f;

    private final Font font;

    public PisteMarkerRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    protected void renderSafe(PisteMarkerBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!be.isHead() || !(state.getBlock() instanceof PisteMarkerBlock block)) return;
        float degrees = PisteMarkerBlock.panelDegrees(state);

        CachedBuffers.partial(RopewaysPartialModels.PISTE_MARKER_PANEL.get(block.getColor()), state)
                .rotateCentered(Axis.YP.rotationDegrees(degrees))
                .light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));

        String text = String.valueOf(be.getNumber());
        ms.pushPose();
        ms.translate(.5, PisteMarkerBlock.NUMBER_CENTER_Y, .5);
        ms.mulPose(Axis.YP.rotationDegrees(degrees));
        ms.translate(0, 0, PisteMarkerBlock.PANEL_FRONT - .5 + .001);
        ms.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
        font.drawInBatch(text, -(font.width(text) - 1) / 2f, -3.5f, 0xFFFFFFFF, false,
                ms.last().pose(), buffer, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        ms.popPose();
    }
}
