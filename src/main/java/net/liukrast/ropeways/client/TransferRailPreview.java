package net.liukrast.ropeways.client;

import com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer;
import net.createmod.catnip.outliner.Outliner;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.world.level.block.entity.RailLinkBehaviour;
import net.liukrast.ropeways.world.level.ropeway.RailConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RailCurve;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class TransferRailPreview {
    private static final int VALID = 0x95CD41;
    private static final int INVALID = 0xEA5C2B;
    private static final Object SOURCE = new Object();

    private record Line(int index) {}

    private TransferRailPreview() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = mc.player.getItemInHand(hand);
            BlockPos from = RailConnectionHandler.selection(stack);
            if (from == null) continue;
            show(mc.player, mc.level, stack, from, mc.hitResult);
            return;
        }
    }

    private static void show(LocalPlayer player, ClientLevel level, ItemStack stack, BlockPos from, HitResult hit) {
        if (RailLinkBehaviour.get(level, from) == null) {
            status(player, "rail.original_missing", ChatFormatting.RED);
            return;
        }
        Outliner.getInstance().showAABB(SOURCE, new AABB(from)).colored(VALID).lineWidth(1 / 16f);
        BlockPos to = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block.getBlockPos() : null;
        if (to == null || RailLinkBehaviour.get(level, to) == null) {
            Vec3 start = RailLinkBehaviour.railPoint(level, from);
            Vec3 end = hit == null || hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
            boolean tooLong = end != null && start.distanceTo(end) > RopewaysConfig.maxRailSpan();
            if (end != null) line(0, start, end, !tooLong);
            status(player, tooLong ? "rail.too_far" : "rail.second_point", tooLong ? ChatFormatting.RED : ChatFormatting.WHITE);
            return;
        }
        RailConnectionHandler.Attempt attempt = RailConnectionHandler.attempt(level, from, to);
        if (attempt.cancels()) {
            status(player, "rail.second_point", ChatFormatting.WHITE);
            return;
        }
        if (attempt.nodes().isEmpty()) {
            status(player, attempt.message(), ChatFormatting.RED);
            return;
        }
        int cost = attempt.cost();
        boolean enough = player.isCreative() || stack.getCount() >= cost, valid = attempt.message() == null && enough;
        RailCurve curve = attempt.curve(level);
        RopePath path = RopePath.open(curve.points());
        double start = curve.nodeS()[attempt.link()], length = curve.nodeS()[attempt.link() + 1] - start;
        int steps = Math.max(1, Mth.ceil(length * 2));
        for (int i = 0; i < steps; i++) line(i, path.point(start + length * i / steps), path.point(start + length * (i + 1) / steps), valid);
        if (!player.isCreative() && attempt.message() == null) BlueprintOverlayRenderer.displayChainRequirements(RailConnectionHandler.item(), cost, enough);
        if (valid) status(player, "rail.valid_connection", ChatFormatting.GREEN);
        else status(player, attempt.message() == null ? "rail.not_enough" : attempt.message(), ChatFormatting.RED);
    }

    private static void line(int index, Vec3 start, Vec3 end, boolean valid) {
        Outliner.getInstance().showLine(new Line(index), start, end).colored(valid ? VALID : INVALID).lineWidth(1 / 8f).disableLineNormals();
    }

    private static void status(LocalPlayer player, String key, ChatFormatting color) {
        player.displayClientMessage(Ropeways.CONSTANTS.translatable(key).withStyle(color), true);
    }
}
