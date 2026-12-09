package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllSoundEvents;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.world.item.SheaveItem;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveSupportBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public final class SheaveSupportHandler {
    public static final double ATTACH_DEPTH = 0.5;

    public record Attempt(@Nullable String message, Vec3 from, Vec3 to) {
        public boolean valid() {
            return message == null;
        }

        public double length() {
            return from.distanceTo(to);
        }

        public int cost() {
            return SheaveCurveHandler.girderCost(length());
        }

        public boolean affordable(Player player, ItemStack girders) {
            return player.isCreative() || girders.getCount() >= cost();
        }

        @Nullable
        public String problem(Player player, ItemStack girders) {
            if (message != null) return message;
            if (!affordable(player, girders)) return "sheave_support.not_enough";
            return null;
        }
    }

    private SheaveSupportHandler() {}

    public static Vec3 attachPoint(BlockGetter level, BlockPos sheave) {
        return SheaveBlockEntity.centerAt(level, sheave).subtract(SheaveBlockEntity.axisAt(level, sheave).scale(ATTACH_DEPTH));
    }

    public static Vec3 supportPoint(BlockPos support, Vec3 target) {
        Vec3 center = Vec3.atCenterOf(support);
        Vec3 toward = target.subtract(center);
        Direction face = Direction.getNearest(toward.x, toward.y, toward.z);
        return center.add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5));
    }

    @Nullable
    public static BlockPos selection(ItemStack stack) {
        return stack.get(RopewaysDataComponentTypes.SHEAVE_SUPPORT_FROM);
    }

    public static boolean isGirder(ItemStack stack) {
        return AllBlocks.METAL_GIRDER.isIn(stack);
    }

    public static boolean handles(Player player, InteractionHand hand) {
        if (!isGirder(player.getItemInHand(hand))) return false;
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return !(player.getItemInHand(other).getItem() instanceof SheaveItem);
    }

    @Nullable
    public static String checkSource(BlockGetter level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof SheaveBlock)) return "sheave_support.original_missing";
        SheaveSupportBehaviour supports = SheaveSupportBehaviour.get(level, pos);
        if (supports == null) return "sheave_support.original_missing";
        if (!supports.hasRoom()) return "sheave_support.cannot_add_more_connections";
        return null;
    }

    public static Attempt attempt(BlockGetter level, BlockPos sheave, BlockPos support) {
        Vec3 from = attachPoint(level, sheave);
        Vec3 to = supportPoint(support, from);
        String problem = checkSource(level, sheave);
        if (problem == null) problem = checkTarget(level, sheave, support, from, to);
        return new Attempt(problem, from, to);
    }

    @Nullable
    private static String checkTarget(BlockGetter level, BlockPos sheave, BlockPos support, Vec3 from, Vec3 to) {
        BlockState state = level.getBlockState(support);
        if (support.equals(sheave) || state.isAir()) return "sheave_support.invalid_target";
        SheaveSupportBehaviour supports = SheaveSupportBehaviour.get(level, sheave);
        if (supports != null && supports.connectedTo(support)) return "sheave_support.already_connected";
        if (from.distanceTo(to) > RopewaysConfig.maxSupportLength()) return "sheave_support.too_far";
        return null;
    }

    public static boolean use(Level level, Player player, InteractionHand hand, BlockPos clicked) {
        ItemStack stack = player.getItemInHand(hand);
        BlockPos from = selection(stack);
        if (from == null) {
            if (player.isShiftKeyDown() || !(level.getBlockState(clicked).getBlock() instanceof SheaveBlock)) return false;
            select(player, level, clicked, stack);
            return true;
        }
        if (player.isShiftKeyDown() || from.equals(clicked)) {
            clearSelection(player, level, stack);
            return true;
        }
        connect(player, level, from, clicked, stack);
        return true;
    }

    private static void select(Player player, Level level, BlockPos pos, ItemStack stack) {
        String problem = checkSource(level, pos);
        if (problem != null) {
            if (!level.isClientSide) message(player, problem, ChatFormatting.RED);
            AllSoundEvents.DENY.playFrom(player, 1, 1);
            return;
        }
        if (!level.isClientSide) {
            stack.set(RopewaysDataComponentTypes.SHEAVE_SUPPORT_FROM, pos);
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        level.playSound(player, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.75f, 1);
    }

    public static void clearSelection(Player player, Level level, ItemStack stack) {
        if (level.isClientSide) {
            level.playSound(player, player.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.75f, 1);
            return;
        }
        forget(stack);
        player.displayClientMessage(Ropeways.CONSTANTS.translatable("sheave_support.selection_cleared"), true);
    }

    private static void forget(ItemStack stack) {
        stack.remove(RopewaysDataComponentTypes.SHEAVE_SUPPORT_FROM);
        stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
    }

    private static void connect(Player player, Level level, BlockPos sheave, BlockPos support, ItemStack stack) {
        Attempt attempt = attempt(level, sheave, support);
        String problem = attempt.problem(player, stack);
        if (problem != null) {
            if (!level.isClientSide) message(player, problem, ChatFormatting.RED);
            AllSoundEvents.DENY.playFrom(player, 1, 1);
            return;
        }
        if (level.isClientSide) return;
        SheaveSupportBehaviour supports = SheaveSupportBehaviour.get(level, sheave);
        if (supports == null) return;
        int cost = player.isCreative() ? 0 : attempt.cost();
        supports.add(support, cost);
        stack.shrink(cost);
        forget(stack);
        level.playSound(null, sheave, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.75f, 0.8f);
        player.displayClientMessage(Component.empty(), true);
    }

    public static boolean removeOne(Level level, BlockPos sheave, @Nullable Player player, Consumer<ItemStack> sink) {
        SheaveSupportBehaviour supports = SheaveSupportBehaviour.get(level, sheave);
        if (supports == null || supports.supports().isEmpty()) return false;
        if (level.isClientSide) return true;
        supports.removeLast(sink);
        level.playSound(null, sheave, SoundEvents.NETHERITE_BLOCK_BREAK, SoundSource.BLOCKS, 0.75f, 0.8f);
        if (player != null) message(player, "sheave_support.removed", ChatFormatting.WHITE);
        return true;
    }

    public static void message(Player player, String key, ChatFormatting color) {
        player.displayClientMessage(Ropeways.CONSTANTS.translatable(key).withStyle(color), true);
    }
}
