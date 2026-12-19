package net.liukrast.ropeways.client.gui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.liukrast.blocknet.api.client.BlockNetIcon;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.state.properties.GripStyle;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

public record GripStyleIcon(GripStyle style) implements BlockNetIcon {
    @Override
    public void render(GuiGraphics graphics, Context context) {
        BlockState state = RopewaysBlocks.CABLE_GRIPS.get(DyeColor.WHITE).get().defaultBlockState().setValue(CableGripBlock.STYLE, style);
        float spin = context.hovered() || context.selected() ? (Util.getMillis() % 3600) / 10f : 0;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(context.centerX(), context.centerY(), 150);
        float scale = 10 * context.scale();
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(30));
        pose.mulPose(Axis.YP.rotationDegrees(225 + spin));
        pose.translate(-0.5f, -0.5f, -0.5f);
        Lighting.setupFor3DItems();
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        var buffer = graphics.bufferSource().getBuffer(RenderType.cutout());
        for (var part : new RopewaysPartialModels.Dyed[]{RopewaysPartialModels.CABLE_GRIP_ARM.get(style), RopewaysPartialModels.CABLE_GRIP_CLAMP.get(style)})
            renderer.renderModel(pose.last(), buffer, state, part.get(DyeColor.WHITE).get(), 1, 1, 1,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        graphics.flush();
        pose.popPose();
    }
}
