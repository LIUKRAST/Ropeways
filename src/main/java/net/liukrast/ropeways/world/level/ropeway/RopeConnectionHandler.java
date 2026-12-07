package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.liukrast.ropeways.world.level.block.BullwheelStructuralBlock;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class RopeConnectionHandler {
    public static final double MAX_SPAN = 64;
    public static final double BLOCKS_PER_ROPE = 2;
    private static final double REVERSE_PENALTY = 0.01;

    public record Plan(RopeLinkBehaviour source, RopeLinkBehaviour target, @Nullable RopeLinkBehaviour reverse, double distance) {
        boolean apply(int cost) {
            if (reverse != null && !reverse.reverseChain()) return false;
            int size = source.getPrev() != null || target.getNext() == null ? source.getRopeSize() : target.getRopeSize();
            source.linkTo(target, cost);
            RopeChains.setRopeSize(source.getWorld(), source, size);
            return true;
        }

        public boolean tooLong() {
            return distance > MAX_SPAN;
        }

        public int cost() {
            return Math.max(1, Mth.ceil(distance / BLOCKS_PER_ROPE));
        }

        public Vec3[] ends(BlockGetter level) {
            RopeLinkBehaviour before = link(level, reverse == source ? source.getNext() : source.getPrev());
            RopeLinkBehaviour after = link(level, reverse == target ? target.getPrev() : target.getNext());
            List<RopeNode> window = new ArrayList<>();
            if (before != null) window.add(before.toNode());
            int s = window.size();
            window.add(source.toNode());
            window.add(target.toNode());
            if (after != null) window.add(after.toNode());
            int[] windings = RopeGeometry.windings(window, false);
            RopeGeometry.Wrap from = RopeGeometry.wrap(s > 0 ? window.get(s - 1) : null, window.get(s), window.get(s + 1), windings[s]);
            RopeGeometry.Wrap to = RopeGeometry.wrap(window.get(s), window.get(s + 1), s + 2 < window.size() ? window.get(s + 2) : null, windings[s + 1]);
            return new Vec3[]{from.out(), to.in()};
        }
    }

    public record Attempt(@Nullable Plan plan, @Nullable String message) {
        public boolean cancels() {
            return "rope.cancelled".equals(message);
        }
    }

    private RopeConnectionHandler() {}

    public static boolean isRopeItem(ItemStack stack) {
        return stack.is(RopewaysItems.ROPE.get());
    }

    public static InteractionResult wrench(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos wheel = wheelAt(level, context.getClickedPos());
        RopeLinkBehaviour link = wheel == null ? null : RopeLinkBehaviour.get(level, wheel);
        if (link == null || (link.getPrev() == null && link.getNext() == null)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int size = RopeChains.nextRopeSize(link.getRopeSize());
        RopeChains.setRopeSize(level, link, size);
        Player player = context.getPlayer();
        if (player != null)
            player.displayClientMessage(Ropeways.CONSTANTS.translatable("rope.size", size).withStyle(ChatFormatting.GOLD), true);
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
        if (source == null || link == null) return new Attempt(null, "rope.no_connection");
        List<RopeLinkBehaviour> sourceGroup = RopeChains.train(level, source);
        if (sourceGroup.contains(link)) return new Attempt(null, "rope.cancelled");
        if (!sameDriverAxis(level, source, link)) return new Attempt(null, "rope.bullwheel_axis");
        Plan plan = plan(level, sourceGroup, RopeChains.train(level, link), true);
        if (plan == null) return new Attempt(null, "rope.no_connection");
        if (plan.tooLong()) return new Attempt(plan, "rope.too_long");
        return new Attempt(plan, null);
    }

    public static void use(ServerLevel level, Player player, BlockPos wheel, ItemStack stack) {
        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, wheel);
        if (link == null) return;
        List<RopeLinkBehaviour> group = RopeChains.train(level, link);

        if (player.isShiftKeyDown()) {
            stack.remove(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
            if (removeRope(group, wheel, player.blockPosition()))
                message(player, "rope.removed", ChatFormatting.YELLOW);
            return;
        }

        BlockPos from = stack.get(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
        if (from == null || RopeLinkBehaviour.get(level, from) == null) {
            if (group.stream().noneMatch(RopeConnectionHandler::hasFreeEnd)) {
                stack.remove(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
                message(player, "rope.no_free_end", ChatFormatting.RED);
                return;
            }
            stack.set(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM, wheel);
            message(player, "rope.selected", ChatFormatting.GREEN);
            return;
        }

        Attempt attempt = attempt(level, from, wheel);
        if (attempt.cancels()) {
            stack.remove(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
            message(player, "rope.cancelled", ChatFormatting.GRAY);
            return;
        }
        Plan plan = attempt.plan();
        if (attempt.message() != null || plan == null) {
            message(player, attempt.message() == null ? "rope.no_connection" : attempt.message(), ChatFormatting.RED);
            return;
        }
        int cost = plan.cost();
        if (!player.isCreative() && stack.getCount() < cost) {
            player.displayClientMessage(Ropeways.CONSTANTS.translatable("rope.not_enough", cost).withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!plan.apply(player.isCreative() ? 0 : cost)) {
            message(player, "rope.no_connection", ChatFormatting.RED);
            return;
        }
        stack.remove(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM);
        if (!player.isCreative()) stack.shrink(cost);

        RopeCircuit circuit = RopewaySavedData.get(level).tryForm(level, plan.target().getPos());
        if (circuit != null)
            player.displayClientMessage(Ropeways.CONSTANTS.translatable("rope.circuit_closed",
                    circuit.nodes().size(), Mth.floor(circuit.path().length())).withStyle(ChatFormatting.GOLD), true);
        else
            message(player, "rope.linked", ChatFormatting.GREEN);
    }

    public static void linkTrain(ServerLevel level, BlockPos pos) {
        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, pos);
        if (link == null) return;
        RopeNode node = link.toNode();
        for (Direction direction : Direction.values()) {
            RopeLinkBehaviour other = RopeLinkBehaviour.get(level, pos.relative(direction));
            if (other == null || !RopeGeometry.sameTrain(node, other.toNode())) continue;
            Plan plan = plan(level, List.of(link), List.of(other), false);
            if (plan != null && plan.apply(0)) RopewaySavedData.get(level).tryForm(level, pos);
        }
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

    private static boolean removeRope(List<RopeLinkBehaviour> group, BlockPos clicked, BlockPos dropPos) {
        RopeLinkBehaviour first = group.getFirst(), last = group.getLast();
        boolean canNext = last.getNext() != null;
        boolean canPrev = first.getPrev() != null;
        if (canNext && (!canPrev || last.getPos().distSqr(clicked) <= first.getPos().distSqr(clicked))) {
            last.unlinkNext(dropPos);
            return true;
        }
        if (canPrev) {
            first.unlinkPrev(dropPos);
            return true;
        }
        return false;
    }

    @Nullable
    private static RopeLinkBehaviour link(BlockGetter level, @Nullable BlockPos pos) {
        return pos == null ? null : RopeLinkBehaviour.get(level, pos);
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
}
