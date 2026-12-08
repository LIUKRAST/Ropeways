package net.liukrast.ropeways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.liukrast.ropeways.world.level.block.PisteMarkerBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

public class PisteMarkerOutline {
    private PisteMarkerOutline() {}

    public static void render(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BlockPos pos = event.getTarget().getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof PisteMarkerBlock) || !state.getValue(PisteMarkerBlock.HEAD) || PisteMarkerBlock.isCardinal(state)) return;
        if (!mc.level.getWorldBorder().isWithinBounds(pos)) return;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack ms = event.getPoseStack();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        ms.pushPose();
        ms.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        VirtualSheaveInteraction.drawShape(ms, lines, PisteMarkerBlock.STICK);
        ms.rotateAround(Axis.YP.rotationDegrees(PisteMarkerBlock.panelDegrees(state)), 0.5f, 0.5f, 0.5f);
        VirtualSheaveInteraction.drawShape(ms, lines, PisteMarkerBlock.PANEL);
        ms.popPose();
        event.setCanceled(true);
    }
}
