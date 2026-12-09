package net.liukrast.ropeways.client;

import com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer;
import net.createmod.catnip.outliner.Outliner;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class RopePlacementPreview {
    private static final int VALID = 0x95CD41;
    private static final int INVALID = 0xEA5C2B;
    private static final Object LINE = new Object();
    private static final Object SOURCE = new Object();

    private RopePlacementPreview() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.screen != null) return;
        ItemStack stack = heldRope(player);
        BlockPos from = stack == null ? null : stack.get(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
        if (from == null) return;
        if (RopeLinkBehaviour.get(level, from) == null) {
            status(player, Ropeways.CONSTANTS.translatable("cable.original_missing").withStyle(ChatFormatting.RED));
            return;
        }

        Outliner.getInstance().showAABB(SOURCE, bounds(level, from)).colored(VALID).lineWidth(1 / 16f);

        HitResult hit = mc.hitResult;
        BlockPos wheel = hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
                ? RopeConnectionHandler.wheelAt(level, blockHit.getBlockPos()) : null;
        if (wheel == null) {
            Vec3 start = Vec3.atCenterOf(from);
            Vec3 end = hit == null || hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
            boolean tooLong = end != null && start.distanceTo(end) > RopewaysConfig.maxCableSpan();
            if (end != null) line(start, end, tooLong ? INVALID : VALID);
            if (tooLong) status(player, Ropeways.CONSTANTS.translatable("cable.too_far").withStyle(ChatFormatting.RED));
            else secondPoint(player);
            return;
        }

        RopeConnectionHandler.Attempt attempt = RopeConnectionHandler.attempt(level, from, wheel);
        if (attempt.cancels()) {
            secondPoint(player);
            return;
        }
        RopeConnectionHandler.Plan plan = attempt.plan();
        if (plan == null) {
            status(player, Ropeways.CONSTANTS.translatable(attempt.message()).withStyle(ChatFormatting.RED));
            return;
        }
        Vec3[] ends = plan.ends(level);
        int cost = plan.cost();
        boolean enough = player.isCreative() || stack.getCount() >= cost;
        boolean valid = attempt.message() == null && enough;
        line(ends[0], ends[1], valid ? VALID : INVALID);

        if (!player.isCreative() && (attempt.message() == null || !enough))
            BlueprintOverlayRenderer.displayChainRequirements(RopewaysItems.CABLE.get(), cost, enough);

        if (attempt.message() != null)
            status(player, Ropeways.CONSTANTS.translatable(attempt.message()).withStyle(ChatFormatting.RED));
        else if (!enough)
            status(player, Ropeways.CONSTANTS.translatable("cable.not_enough").withStyle(ChatFormatting.RED));
        else
            status(player, Ropeways.CONSTANTS.translatable("cable.valid_connection").withStyle(ChatFormatting.GREEN));
    }

    private static AABB bounds(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BullwheelBlock) return BullwheelBlock.wheelBounds(pos, state);
        return new AABB(pos);
    }

    @Nullable
    private static ItemStack heldRope(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (RopeConnectionHandler.isCableItem(stack)) return stack;
        }
        return null;
    }

    private static void line(Vec3 start, Vec3 end, int color) {
        Outliner.getInstance().showLine(LINE, start, end).colored(color).lineWidth(1 / 8f).disableLineNormals();
    }

    private static void secondPoint(LocalPlayer player) {
        status(player, Ropeways.CONSTANTS.translatable("cable.second_point").withStyle(ChatFormatting.WHITE));
    }

    private static void status(LocalPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }
}
