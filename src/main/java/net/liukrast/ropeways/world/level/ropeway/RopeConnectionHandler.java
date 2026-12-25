package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.AllSoundEvents;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.liukrast.ropeways.world.level.block.BullwheelStructuralBlock;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class RopeConnectionHandler {
    private static final double REVERSE_PENALTY = 0.01;

    public record Plan(RopeLinkBehaviour source, RopeLinkBehaviour target, @Nullable RopeLinkBehaviour reverse, double distance) {
        boolean apply(int cost) {
            if (reverse != null && !reverse.reverseChain()) return false;
            int size = source.getPrev() != null || target.getNext() == null ? source.getRopeSize() : target.getRopeSize();
            int slack = source.getPrev() != null || target.getNext() == null ? source.getSlack() : target.getSlack();
            source.linkTo(target, cost);
            RopeChains.setRopeSize(source.getWorld(), source, size);
            RopeChains.setSlack(source.getWorld(), source, slack);
            return true;
        }

        public boolean tooLong() {
            return distance > RopewaysConfig.maxCableSpan();
        }

        public int cost() {
            return Math.max(1, Mth.ceil(distance / RopewaysConfig.blocksPerCable()));
        }

        public Vec3[] ends(BlockGetter level) {
            RopeNode before = reverse == source ? RopeChains.after(level, source) : RopeChains.before(level, source);
            RopeNode after = reverse == target ? RopeChains.before(level, target) : RopeChains.after(level, target);
            List<RopeNode> window = new ArrayList<>();
            if (before != null) window.add(before);
            int s = window.size();
            window.add(source.toNode());
            window.add(target.toNode());
            if (after != null) window.add(after);
            int[] windings = RopeGeometry.windings(window, false);
            RopeGeometry.Wrap from = RopeGeometry.wrap(s > 0 ? window.get(s - 1) : null, window.get(s), window.get(s + 1), windings[s]);
            RopeGeometry.Wrap to = RopeGeometry.wrap(window.get(s), window.get(s + 1), s + 2 < window.size() ? window.get(s + 2) : null, windings[s + 1]);
            return new Vec3[]{from.out(), to.in()};
        }
    }

    public record Attempt(@Nullable Plan plan, @Nullable String message) {
        public boolean cancels() {
            return "cable.selection_cleared".equals(message);
        }
    }

    private RopeConnectionHandler() {}

    public static boolean isCableItem(ItemStack stack) {
        return stack.is(RopewaysItems.CABLE.get());
    }

    public static InteractionResult wrench(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos wheel = wheelAt(level, context.getClickedPos());
        RopeLinkBehaviour link = wheel == null ? null : RopeLinkBehaviour.get(level, wheel);
        if (link == null || (link.getPrev() == null && link.getNext() == null)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        cycleSize(level, link, context.getPlayer());
        return InteractionResult.SUCCESS;
    }

    public static void cycleSize(Level level, RopeLinkBehaviour link, @Nullable Player player) {
        int size = RopeChains.nextRopeSize(link.getRopeSize());
        RopeChains.setRopeSize(level, link, size);
    }

    public static InteractionResult sneakWrench(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos wheel = wheelAt(level, context.getClickedPos());
        RopeLinkBehaviour link = wheel == null ? null : RopeLinkBehaviour.get(level, wheel);
        if (link == null) return InteractionResult.PASS;
        List<RopeLinkBehaviour> group = RopeChains.train(level, link);
        if (group.getFirst().getPrev() == null && group.getLast().getNext() == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        Consumer<ItemStack> sink = player == null
                ? stack -> Block.popResource(level, wheel, stack)
                : stack -> player.getInventory().placeItemBackInInventory(stack);
        if (removeRope(group, wheel, sink)) {
            level.playSound(null, wheel, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1, 0.8f);
            if (player != null) message(player, "cable.removed", ChatFormatting.WHITE);
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    public static BlockPos wheelAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BullwheelStructuralBlock structural && structural.stillValid(level, pos, state, false))
            pos = BullwheelStructuralBlock.getMaster(level, pos, state);
        return RopeLinkBehaviour.get(level, pos) == null ? null : pos;
    }

    public static Attempt attempt(Level level, BlockPos from, BlockPos wheel) {
        RopeLinkBehaviour source = RopeLinkBehaviour.get(level, from);
        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, wheel);
        if (source == null || link == null) return new Attempt(null, "cable.no_connection");
        List<RopeLinkBehaviour> sourceGroup = RopeChains.train(level, source);
        if (sourceGroup.contains(link)) return new Attempt(null, "cable.selection_cleared");
        if (!sameDriverAxis(level, source, link)) return new Attempt(null, "cable.bullwheel_axis");
        Plan plan = plan(level, sourceGroup, RopeChains.train(level, link), true);
        if (plan == null) return new Attempt(null, "cable.no_connection");
        String misaligned = misaligned(plan);
        if (misaligned != null) return new Attempt(plan, misaligned);
        if (plan.tooLong()) return new Attempt(plan, "cable.too_far");
        return new Attempt(plan, null);
    }

    public static void use(ServerLevel level, Player player, BlockPos wheel, ItemStack stack) {
        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, wheel);
        if (link == null) return;
        List<RopeLinkBehaviour> group = RopeChains.train(level, link);

        if (player.isShiftKeyDown()) {
            if (stack.has(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM)) clearSelection(level, player, stack);
            return;
        }

        BlockPos from = stack.get(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
        if (from == null) {
            if (group.stream().noneMatch(RopeConnectionHandler::hasFreeEnd)) {
                deny(player, "cable.cannot_add_more_connections");
                return;
            }
            stack.set(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM, wheel);
            level.playSound(null, wheel, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.75f, 1);
            return;
        }
        if (RopeLinkBehaviour.get(level, from) == null) {
            deny(player, "cable.original_missing");
            return;
        }

        Attempt attempt = attempt(level, from, wheel);
        if (attempt.cancels()) {
            clearSelection(level, player, stack);
            return;
        }
        Plan plan = attempt.plan();
        if (attempt.message() != null || plan == null) {
            deny(player, attempt.message() == null ? "cable.no_connection" : attempt.message());
            return;
        }
        int cost = plan.cost();
        if (!player.isCreative() && stack.getCount() < cost) {
            deny(player, "cable.not_enough");
            return;
        }
        if (!plan.apply(player.isCreative() ? 0 : cost)) {
            deny(player, "cable.no_connection");
            return;
        }
        stack.remove(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
        if (!player.isCreative()) stack.shrink(cost);
        level.playSound(null, wheel, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1, 0.8f);

        RopeCircuit circuit = RopewaySavedData.get(level).tryForm(level, plan.target().getPos());
        if (circuit != null)
            player.displayClientMessage(Ropeways.CONSTANTS.translatable("cable.circuit_closed",
                    circuit.nodes().size(), Mth.floor(circuit.path().length())).withStyle(ChatFormatting.GOLD), true);
        else
            player.displayClientMessage(Component.empty(), true);
    }

    public static void clearSelection(Level level, Player player, ItemStack stack) {
        if (level.isClientSide) return;
        stack.remove(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.75f, 1);
        message(player, "cable.selection_cleared", ChatFormatting.WHITE);
    }

    public static boolean canLinkDirectly(BlockGetter level, RopeLinkBehaviour source, RopeLinkBehaviour target) {
        return plan(level, List.of(source), List.of(target), true) != null;
    }

    public static boolean linkDirectly(ServerLevel level, RopeLinkBehaviour source, RopeLinkBehaviour target) {
        Plan plan = plan(level, List.of(source), List.of(target), true);
        if (plan == null || !plan.apply(0)) return false;
        RopewaySavedData.get(level).tryForm(level, target.getPos());
        return true;
    }

    @Nullable
    private static Plan plan(BlockGetter level, List<RopeLinkBehaviour> from, List<RopeLinkBehaviour> to, boolean allowLoop) {
        Plan best = null;
        double bestScore = Double.MAX_VALUE;
        for (RopeLinkBehaviour a : from) {
            if (!hasFreeEnd(a)) continue;
            BlockPos chainA = RopeChains.chainStart(level, a);
            for (RopeLinkBehaviour b : to) {
                if (!hasFreeEnd(b)) continue;
                BlockPos chainB = RopeChains.chainStart(level, b);
                boolean sameChain = chainA != null && chainA.equals(chainB);
                if (sameChain && !allowLoop) continue;
                double distance = Math.sqrt(a.getPos().distSqr(b.getPos()));

                Plan[] options = {
                        a.getNext() == null && b.getPrev() == null ? new Plan(a, b, null, distance) : null,
                        b.getNext() == null && a.getPrev() == null ? new Plan(b, a, null, distance) : null,
                        !sameChain && a.getNext() == null && b.getNext() == null ? new Plan(a, b, b, distance) : null,
                        !sameChain && a.getPrev() == null && b.getPrev() == null ? new Plan(a, b, a, distance) : null
                };
                for (Plan option : options) {
                    if (option == null) continue;
                    double score = distance + (option.reverse() == null ? 0 : REVERSE_PENALTY);
                    if (score < bestScore) {
                        bestScore = score;
                        best = option;
                    }
                }
            }
        }
        return best;
    }

    private static boolean removeRope(List<RopeLinkBehaviour> group, BlockPos clicked, Consumer<ItemStack> sink) {
        RopeLinkBehaviour first = group.getFirst(), last = group.getLast();
        boolean canNext = last.getNext() != null;
        boolean canPrev = first.getPrev() != null;
        if (canNext && (!canPrev || last.getPos().distSqr(clicked) <= first.getPos().distSqr(clicked))) {
            last.unlinkNext(sink);
            return true;
        }
        if (canPrev) {
            first.unlinkPrev(sink);
            return true;
        }
        return false;
    }

    @Nullable
    private static String misaligned(Plan plan) {
        RopeNode a = plan.source().toNode(), b = plan.target().toNode();
        if (!a.driver() && !b.driver()) return null;
        Vec3 axis = a.driver() ? a.axis() : b.axis();
        if (Math.abs(axis.dot(b.center().subtract(a.center()))) < 1e-3) return null;
        String kind = a.driver() && b.driver() ? "bullwheel" : "sheave";
        return Math.abs(axis.y) > 0.5 ? "cable." + kind + "_height" : "cable." + kind + "_aligned";
    }

    private static boolean sameDriverAxis(BlockGetter level, RopeLinkBehaviour a, RopeLinkBehaviour b) {
        Vec3 axisA = driverAxis(level, a);
        Vec3 axisB = driverAxis(level, b);
        return axisA == null || axisB == null || Math.abs(axisA.dot(axisB)) > 0.999;
    }

    @Nullable
    private static Vec3 driverAxis(BlockGetter level, RopeLinkBehaviour link) {
        for (RopeLinkBehaviour member : RopeChains.chain(level, link)) {
            RopeNode node = member.toNode();
            if (node.driver()) return node.axis();
        }
        return null;
    }

    private static boolean hasFreeEnd(RopeLinkBehaviour link) {
        return link.getPrev() == null || link.getNext() == null;
    }

    private static void message(Player player, String key, ChatFormatting color) {
        player.displayClientMessage(Ropeways.CONSTANTS.translatable(key).withStyle(color), true);
    }

    private static void deny(Player player, String key) {
        message(player, key, ChatFormatting.RED);
        AllSoundEvents.DENY.playFrom(player, 1, 1);
    }
}
