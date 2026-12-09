package net.liukrast.ropeways.client;

import com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer;
import net.createmod.catnip.outliner.Outliner;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.ropeway.SheaveSupportHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

public final class SheaveSupportPreview {
    private static final int VALID = 0x95CD41;
    private static final int INVALID = 0xEA5C2B;
    private static final Object SOURCE = new Object();
    private static final Object TARGET = new Object();
    private static final Object ARM = new Object();

    private SheaveSupportPreview() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.screen != null) return;
        InteractionHand hand = heldGirders(player);
        if (hand == null) return;
        ItemStack stack = player.getItemInHand(hand);
        BlockPos from = SheaveSupportHandler.selection(stack);
        if (from == null) return;
        String sourceProblem = SheaveSupportHandler.checkSource(level, from);
        if (sourceProblem != null) {
            status(player, Ropeways.CONSTANTS.translatable(sourceProblem).withStyle(ChatFormatting.RED));
            return;
        }

        Outliner.getInstance().showAABB(SOURCE, new AABB(from)).colored(VALID).lineWidth(1 / 16f);

        BlockPos target = target(mc, player, from);
        if (target == null) {
            status(player, Ropeways.CONSTANTS.translatable("sheave_support.second_point").withStyle(ChatFormatting.WHITE));
            return;
        }

        SheaveSupportHandler.Attempt attempt = SheaveSupportHandler.attempt(level, from, target);
        boolean enough = attempt.affordable(player, stack);
        int color = attempt.valid() && enough ? VALID : INVALID;
        Outliner.getInstance().showLine(ARM, attempt.from(), attempt.to()).colored(color).lineWidth(1 / 4f).disableLineNormals();
        Outliner.getInstance().showAABB(TARGET, new AABB(target)).colored(color).lineWidth(1 / 16f);
        if (attempt.valid() && !player.isCreative())
            BlueprintOverlayRenderer.displayChainRequirements(stack.getItem(), attempt.cost(), enough);
        String problem = attempt.problem(player, stack);
        if (problem != null)
            status(player, Ropeways.CONSTANTS.translatable(problem).withStyle(ChatFormatting.RED));
        else
            status(player, Ropeways.CONSTANTS.translatable("sheave_support.valid_connection").withStyle(ChatFormatting.GREEN));
    }

    @Nullable
    private static BlockPos target(Minecraft mc, LocalPlayer player, BlockPos from) {
        if (player.isShiftKeyDown()) return null;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        return pos.equals(from) ? null : pos;
    }

    private static void status(LocalPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    @Nullable
    private static InteractionHand heldGirders(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values())
            if (SheaveSupportHandler.handles(player, hand) && SheaveSupportHandler.selection(player.getItemInHand(hand)) != null) return hand;
        return null;
    }
}
