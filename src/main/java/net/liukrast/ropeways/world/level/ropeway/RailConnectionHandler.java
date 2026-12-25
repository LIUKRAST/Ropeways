package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllSoundEvents;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.world.level.block.entity.RailLinkBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;

public final class RailConnectionHandler {
    public record Attempt(List<BlockPos> nodes, int link, @Nullable String message) {
        public boolean cancels() {
            return "rail.selection_cleared".equals(message);
        }

        public int cost() {
            return RailConnectionHandler.cost(nodes.get(link), nodes.get(link + 1));
        }

        public RailCurve curve(Level level) {
            List<Vec3> points = new ArrayList<>();
            Vec3[] tangents = new Vec3[nodes.size()];
            for (int i = 0; i < nodes.size(); i++) {
                points.add(RailLinkBehaviour.railPoint(level, nodes.get(i)));
                tangents[i] = RailLinkBehaviour.tangent(level, nodes.get(i));
            }
            return RailCurve.through(points, tangents);
        }
    }

    private RailConnectionHandler() {}

    public static Item item() {
        return AllBlocks.GANTRY_SHAFT.asItem();
    }

    public static boolean isRailItem(ItemStack stack) {
        return stack.is(item());
    }

    @Nullable
    public static BlockPos selection(ItemStack stack) {
        return isRailItem(stack) ? stack.get(RopewaysDataComponentTypes.TRANSFER_RAIL_FROM) : null;
    }

    public static int cost(BlockPos from, BlockPos to) {
        return Math.max(1, Mth.ceil(Math.sqrt(from.distSqr(to))));
    }

    public static Attempt attempt(Level level, BlockPos from, BlockPos to) {
        RailLinkBehaviour source = RailLinkBehaviour.get(level, from), target = RailLinkBehaviour.get(level, to);
        if (source == null || target == null) return new Attempt(List.of(), 0, "rail.original_missing");
        if (source == target) return new Attempt(List.of(), 0, "rail.selection_cleared");
        List<BlockPos> nodes = new ArrayList<>(side(level, source));
        int link = nodes.size() - 1;
        nodes.addAll(side(level, target).reversed());
        return new Attempt(nodes, link, problem(level, source, target, nodes, link));
    }

    @Nullable
    private static String problem(Level level, RailLinkBehaviour source, RailLinkBehaviour target, List<BlockPos> nodes, int link) {
        if (!source.hasFreeEnd() || !target.hasFreeEnd()) return "rail.cannot_add_more_connections";
        if (source.linkedTo(target.getPos())) return "rail.already_connected";
        if (new HashSet<>(nodes).size() < nodes.size()) return "rail.loop";
        if (Math.sqrt(source.getPos().distSqr(target.getPos())) > RopewaysConfig.maxRailSpan()) return "rail.too_far";
        if (nodes.size() > RopewaysConfig.maxRailWheels() + 2) return "rail.too_many";
        for (int i = link; i <= link + 1; i++) {
            Vec3 before = i == 0 ? null : RailLinkBehaviour.railPoint(level, nodes.get(i - 1));
            Vec3 after = i == nodes.size() - 1 ? null : RailLinkBehaviour.railPoint(level, nodes.get(i + 1));
            if (RailCurve.turnsBack(before, RailLinkBehaviour.railPoint(level, nodes.get(i)), after, RailLinkBehaviour.tangent(level, nodes.get(i))))
                return "rail.wrong_facing";
        }
        return null;
    }

    private static List<BlockPos> side(Level level, RailLinkBehaviour end) {
        if (end.gate()) return List.of(end.getPos());
        List<BlockPos> nodes = RailLinkBehaviour.sections(level, end.getPos()).getFirst();
        if (nodes.isEmpty()) return List.of(end.getPos());
        return nodes.getLast().equals(end.getPos()) ? nodes : nodes.reversed();
    }

    public static boolean connect(Level level, BlockPos from, BlockPos to, int cost) {
        RailLinkBehaviour source = RailLinkBehaviour.get(level, from), target = RailLinkBehaviour.get(level, to);
        if (source == null || target == null) return false;
        if (source.getNext() == null && target.getPrev() == null) source.linkTo(target, cost);
        else if (target.getNext() == null && source.getPrev() == null) target.linkTo(source, cost);
        else {
            if (!target.reverseChain()) return false;
            if (source.getNext() == null && target.getPrev() == null) source.linkTo(target, cost);
            else if (target.getNext() == null && source.getPrev() == null) target.linkTo(source, cost);
            else return false;
        }
        return true;
    }

    public static boolean use(Level level, Player player, BlockPos pos, ItemStack stack) {
        if (!isRailItem(stack)) return false;
        BlockPos from = selection(stack);
        RailLinkBehaviour link = RailLinkBehaviour.get(level, pos);
        if (player.isShiftKeyDown()) {
            if (from == null) return false;
            clearSelection(level, player, stack);
            return true;
        }
        if (link == null) return from != null;
        if (level.isClientSide) return true;
        if (from == null) {
            if (!link.hasFreeEnd()) {
                deny(player, "rail.cannot_add_more_connections");
                return true;
            }
            stack.set(RopewaysDataComponentTypes.TRANSFER_RAIL_FROM, pos);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.75f, 1);
            return true;
        }
        Attempt attempt = attempt(level, from, pos);
        if (attempt.cancels()) {
            clearSelection(level, player, stack);
            return true;
        }
        if (attempt.message() != null) {
            deny(player, attempt.message());
            return true;
        }
        int cost = attempt.cost();
        if (!player.isCreative() && stack.getCount() < cost) {
            deny(player, "rail.not_enough");
            return true;
        }
        if (!connect(level, from, pos, player.isCreative() ? 0 : cost)) {
            deny(player, "rail.cannot_add_more_connections");
            return true;
        }
        stack.remove(RopewaysDataComponentTypes.TRANSFER_RAIL_FROM);
        if (!player.isCreative()) stack.shrink(cost);
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1, 0.8f);
        player.displayClientMessage(Component.empty(), true);
        return true;
    }

    public static void clearSelection(Level level, Player player, ItemStack stack) {
        if (level.isClientSide) return;
        stack.remove(RopewaysDataComponentTypes.TRANSFER_RAIL_FROM);
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.75f, 1);
        message(player, "rail.selection_cleared", ChatFormatting.WHITE);
    }

    public static InteractionResult sneakWrench(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        RailLinkBehaviour link = RailLinkBehaviour.get(level, pos);
        if (link == null || link.getNext() == null && link.getPrev() == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        Consumer<ItemStack> sink = player == null
                ? stack -> Block.popResource(level, pos, stack)
                : stack -> player.getInventory().placeItemBackInInventory(stack);
        if (link.getNext() != null) link.unlinkNext(sink);
        else link.unlinkPrev(sink);
        level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1, 0.8f);
        if (player != null) message(player, "rail.removed", ChatFormatting.WHITE);
        return InteractionResult.SUCCESS;
    }

    private static void message(Player player, String key, ChatFormatting color) {
        player.displayClientMessage(Ropeways.CONSTANTS.translatable(key).withStyle(color), true);
    }

    private static void deny(Player player, String key) {
        message(player, key, ChatFormatting.RED);
        AllSoundEvents.DENY.playFrom(player, 1, 1);
    }
}
