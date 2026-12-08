package net.liukrast.ropeways.client;

import com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.catnip.data.Pair;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.mixin.BlueprintOverlayRendererAccessor;
import net.liukrast.ropeways.world.item.SheaveItem;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurveHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class SheaveCurvePreview {
    private static final int VALID = 0x95CD41;
    private static final int INVALID = 0xEA5C2B;
    private static final Object SOURCE = new Object();
    private static final Object TARGET = new Object();

    private record Segment(int index) {}

    private record Wheel(int index) {}

    private SheaveCurvePreview() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.screen != null) return;
        InteractionHand hand = heldSheave(player);
        if (hand == null) return;
        ItemStack stack = player.getItemInHand(hand);
        BlockPos from = SheaveCurveHandler.selection(stack);
        if (from == null) return;
        String sourceProblem = SheaveCurveHandler.checkSource(level, from);
        if (sourceProblem != null) {
            status(player, Ropeways.CONSTANTS.translatable(sourceProblem).withStyle(ChatFormatting.RED));
            return;
        }

        Outliner.getInstance().showAABB(SOURCE, new AABB(from)).colored(VALID).lineWidth(1 / 16f);

        BlockPos targetPos;
        BlockState state;
        BlockPos existing = existingTarget(mc, player, from);
        if (existing != null) {
            targetPos = existing;
            state = level.getBlockState(existing);
        } else {
            BlockPlaceContext context = target(mc, player, hand, stack);
            state = context == null ? null : ((SheaveBlock) ((SheaveItem) stack.getItem()).getBlock()).getStateForPlacement(context);
            targetPos = context == null ? null : context.getClickedPos();
        }
        if (targetPos == null || state == null) {
            status(player, Ropeways.CONSTANTS.translatable("sheave_curve.second_point").withStyle(ChatFormatting.WHITE));
            return;
        }

        SheaveCurveHandler.Attempt attempt = SheaveCurveHandler.attempt(level, from, targetPos, state);
        boolean enough = attempt.affordable(player, stack);
        ItemStack girders = SheaveCurveHandler.girders(player, stack);
        boolean enoughGirders = attempt.girdersAffordable(player, girders);
        boolean valid = attempt.valid() && enough && enoughGirders;
        int color = valid ? VALID : INVALID;
        List<Vec3> path = attempt.path();
        for (int i = 1; i < path.size(); i++)
            Outliner.getInstance().showLine(new Segment(i), path.get(i - 1), path.get(i)).colored(color).lineWidth(1 / 8f).disableLineNormals();
        for (int i = 1; i < path.size() - 1; i++)
            Outliner.getInstance().showAABB(new Wheel(i), new AABB(path.get(i), path.get(i)).inflate(0.2)).colored(color).lineWidth(1 / 16f);
        Outliner.getInstance().showAABB(TARGET, new AABB(targetPos)).colored(color).lineWidth(1 / 16f);
        if (attempt.valid() && !player.isCreative()) {
            BlueprintOverlayRenderer.displayChainRequirements(stack.getItem(), attempt.cost() + (attempt.placing() ? 1 : 0), enough);
            if (!girders.isEmpty()) requireGirders(girders, attempt.girderCost(), enoughGirders);
        }
        String problem = attempt.problem(player, stack);
        if (problem != null)
            status(player, Ropeways.CONSTANTS.translatable(problem).withStyle(ChatFormatting.RED));
        else
            status(player, Ropeways.CONSTANTS.translatable("sheave_curve.valid_connection").withStyle(ChatFormatting.GREEN));
    }

    @Nullable
    private static BlockPos existingTarget(Minecraft mc, LocalPlayer player, BlockPos from) {
        if (player.isShiftKeyDown()) return null;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        if (pos.equals(from) || !(player.level().getBlockState(pos).getBlock() instanceof SheaveBlock)) return null;
        return pos;
    }

    @Nullable
    private static BlockPlaceContext target(Minecraft mc, LocalPlayer player, InteractionHand hand, ItemStack stack) {
        if (player.isShiftKeyDown()) return null;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        if (player.level().getBlockState(hit.getBlockPos()).getBlock() instanceof SheaveBlock) return null;
        BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, hit);
        return context.canPlace() ? context : null;
    }

    private static void requireGirders(ItemStack girders, int count, boolean fulfilled) {
        List<Pair<ItemStack, Boolean>> ingredients = BlueprintOverlayRendererAccessor.ropeways$ingredients();
        while (count > 0) {
            ingredients.add(Pair.of(girders.copyWithCount(Math.min(64, count)), fulfilled));
            count -= 64;
        }
    }

    private static void status(LocalPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    @Nullable
    private static InteractionHand heldSheave(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values())
            if (player.getItemInHand(hand).getItem() instanceof SheaveItem) return hand;
        return null;
    }
}
