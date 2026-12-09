package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveCurveBehaviour;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllSoundEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class SheaveCurveHandler {
    public record Attempt(@Nullable SheaveCurve.Shape shape, @Nullable String message, List<Vec3> path, boolean placing) {
        public boolean valid() {
            return shape != null && message == null;
        }

        public int cost() {
            return shape == null ? 0 : shape.centers().size();
        }

        public boolean affordable(Player player, ItemStack stack) {
            return player.isCreative() || stack.getCount() >= cost() + (placing ? 1 : 0);
        }

        public int girderCost() {
            double length = 0;
            for (int i = 1; i < path.size(); i++) length += path.get(i).distanceTo(path.get(i - 1));
            return SheaveCurveHandler.girderCost(length);
        }

        public boolean girdersAffordable(Player player, ItemStack girders) {
            return girders.isEmpty() || player.isCreative() || girders.getCount() >= girderCost();
        }

        @Nullable
        public String problem(Player player, ItemStack stack) {
            if (message != null) return message;
            if (!affordable(player, stack)) return "sheave_curve.not_enough";
            if (!girdersAffordable(player, girders(player, stack))) return "sheave_curve.not_enough_girders";
            return null;
        }
    }

    public static int girderCost(double length) {
        return Math.max(2, ((int) (length * 2) + 1) / 2 * 2);
    }

    public static ItemStack girders(Player player, ItemStack sheaves) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held != sheaves && AllBlocks.METAL_GIRDER.isIn(held)) return held;
        }
        return ItemStack.EMPTY;
    }

    private SheaveCurveHandler() {}

    @Nullable
    public static BlockPos selection(ItemStack stack) {
        return stack.get(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM);
    }

    @Nullable
    public static String checkSource(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SheaveBlock)) return "sheave_curve.original_missing";
        if (state.getValue(SheaveBlock.FACING).isVertical()) return "sheave_curve.vertical";
        SheaveCurveBehaviour curves = SheaveCurveBehaviour.get(level, pos);
        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, pos);
        if (curves == null || link == null) return "sheave_curve.original_missing";
        if (!curves.hasRoom() || (link.getPrev() != null && link.getNext() != null)) return "sheave_curve.cannot_add_more_connections";
        return null;
    }

    public static Attempt attempt(BlockGetter level, BlockPos from, BlockPos to, BlockState toState) {
        Vec3 a = SheaveBlockEntity.centerAt(level, from), b = SheaveBlockEntity.centerAt(level, to);
        List<Vec3> straight = List.of(a, b);
        boolean placing = RopeLinkBehaviour.get(level, to) == null;
        String problem = checkSource(level, from);
        if (problem == null) problem = checkTarget(level, from, to, toState);
        if (problem != null) return new Attempt(null, problem, straight, placing);

        BlockState fromState = level.getBlockState(from);
        Vec3 axisB = level.getBlockEntity(to) instanceof SheaveBlockEntity target ? target.axis() : toState.getValue(SheaveBlock.FACING).vector();
        SheaveCurve.Result result = SheaveCurve.compute(a, SheaveBlockEntity.axisAt(level, from), fromState.getValue(SheaveBlock.SIZE).ropeRadius(),
                b, axisB, toState.getValue(SheaveBlock.SIZE).ropeRadius(),
                neighbour(level, from, to), neighbour(level, to, from));
        if (result.shape() == null) return new Attempt(null, result.problem() == null ? "sheave_curve.too_sharp" : result.problem().key, straight, placing);
        List<Vec3> path = new ArrayList<>();
        path.add(a);
        path.addAll(result.shape().centers());
        path.add(b);
        return new Attempt(result.shape(), null, path, placing);
    }

    @Nullable
    public static SheaveCurve.Neighbour neighbour(BlockGetter level, BlockPos pos, BlockPos partner) {
        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, pos);
        if (link == null) return null;
        BlockPos other;
        if (partner.equals(link.getPrev())) other = link.getNext();
        else if (partner.equals(link.getNext())) other = link.getPrev();
        else other = link.getPrev() != null ? link.getPrev() : link.getNext();
        RopeLinkBehaviour otherLink = other == null ? null : RopeLinkBehaviour.get(level, other);
        if (otherLink == null) return null;
        SheaveCurveBehaviour curves = SheaveCurveBehaviour.get(level, pos);
        return new SheaveCurve.Neighbour(otherLink.toNode().center(), curves != null && curves.connectedTo(other));
    }

    @Nullable
    private static String checkTarget(BlockGetter level, BlockPos from, BlockPos to, BlockState toState) {
        if (from.equals(to) || !(toState.getBlock() instanceof SheaveBlock)) return "sheave_curve.invalid_target";
        if (toState.getValue(SheaveBlock.FACING).isVertical()) return "sheave_curve.vertical";
        RopeLinkBehaviour targetLink = RopeLinkBehaviour.get(level, to);
        if (targetLink == null) return null;
        SheaveCurveBehaviour targetCurves = SheaveCurveBehaviour.get(level, to);
        RopeLinkBehaviour sourceLink = RopeLinkBehaviour.get(level, from);
        if (targetCurves == null || sourceLink == null) return "sheave_curve.invalid_target";
        if (from.equals(targetLink.getPrev()) || from.equals(targetLink.getNext()) || targetCurves.connectedTo(from))
            return "sheave_curve.already_connected";
        if (!targetCurves.hasRoom() || (targetLink.getPrev() != null && targetLink.getNext() != null))
            return "sheave_curve.target_full";
        if (!RopeConnectionHandler.canLinkDirectly(level, sourceLink, targetLink)) return "sheave_curve.no_connection";
        return null;
    }

    public static void select(Player player, Level level, BlockPos pos, ItemStack stack) {
        if (pos.equals(selection(stack))) {
            clearSelection(player, level, stack);
            return;
        }
        String problem = checkSource(level, pos);
        if (problem != null) {
            if (!level.isClientSide) message(player, problem, ChatFormatting.RED);
            AllSoundEvents.DENY.playFrom(player, 1, 1);
            return;
        }
        if (!level.isClientSide) stack.set(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM, pos);
        level.playSound(player, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.75f, 1);
    }

    public static void clearSelection(Player player, Level level, ItemStack stack) {
        if (level.isClientSide) {
            level.playSound(player, player.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.75f, 1);
            return;
        }
        stack.remove(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM);
        player.displayClientMessage(Ropeways.CONSTANTS.translatable("sheave_curve.selection_cleared"), true);
    }

    public static void connect(ServerLevel level, BlockPos placed, ItemStack stack, @Nullable LivingEntity placer) {
        BlockPos from = selection(stack);
        if (from == null) return;
        Attempt attempt = attempt(level, from, placed, level.getBlockState(placed));
        SheaveCurveBehaviour source = SheaveCurveBehaviour.get(level, from);
        SheaveCurveBehaviour target = SheaveCurveBehaviour.get(level, placed);
        RopeLinkBehaviour sourceLink = RopeLinkBehaviour.get(level, from);
        RopeLinkBehaviour targetLink = RopeLinkBehaviour.get(level, placed);
        if (!attempt.valid() || source == null || target == null || sourceLink == null || targetLink == null) return;
        boolean free = placer instanceof Player player && player.isCreative();
        int cost = free ? 0 : Math.min(attempt.cost(), Math.max(0, stack.getCount() - 1));
        ItemStack girders = placer instanceof Player player ? girders(player, stack) : ItemStack.EMPTY;
        int girderCost = free || girders.isEmpty() ? 0 : Math.min(attempt.girderCost(), girders.getCount());
        source.connect(target, attempt.shape(), cost, !girders.isEmpty(), girderCost);
        stack.shrink(cost);
        girders.shrink(girderCost);
        RopeConnectionHandler.linkDirectly(level, sourceLink, targetLink);
        if (placer instanceof Player player) player.displayClientMessage(Component.empty(), true);
    }

    public static void connectExisting(Player player, Level level, BlockPos to, ItemStack stack) {
        BlockPos from = selection(stack);
        if (from == null) return;
        Attempt attempt = attempt(level, from, to, level.getBlockState(to));
        String problem = attempt.problem(player, stack);
        if (problem != null) {
            if (!level.isClientSide) message(player, problem, ChatFormatting.RED);
            AllSoundEvents.DENY.playFrom(player, 1, 1);
            return;
        }
        if (!(level instanceof ServerLevel server)) return;
        SheaveCurveBehaviour source = SheaveCurveBehaviour.get(level, from);
        SheaveCurveBehaviour target = SheaveCurveBehaviour.get(level, to);
        RopeLinkBehaviour sourceLink = RopeLinkBehaviour.get(level, from);
        RopeLinkBehaviour targetLink = RopeLinkBehaviour.get(level, to);
        if (source == null || target == null || sourceLink == null || targetLink == null || attempt.shape() == null) return;
        int cost = player.isCreative() ? 0 : attempt.cost();
        ItemStack girders = girders(player, stack);
        int girderCost = player.isCreative() || girders.isEmpty() ? 0 : attempt.girderCost();
        source.connect(target, attempt.shape(), cost, !girders.isEmpty(), girderCost);
        if (!RopeConnectionHandler.linkDirectly(server, sourceLink, targetLink)) {
            SheaveCurveBehaviour.disconnect(level, from, to, to);
            message(player, "sheave_curve.no_connection", ChatFormatting.RED);
            return;
        }
        stack.shrink(cost);
        girders.shrink(girderCost);
        stack.remove(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM);
        SoundType sound = level.getBlockState(to).getSoundType(level, to, player);
        level.playSound(null, to, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
        player.displayClientMessage(Component.empty(), true);
    }

    public static void message(Player player, String key, ChatFormatting color) {
        player.displayClientMessage(Ropeways.CONSTANTS.translatable(key).withStyle(color), true);
    }
}
