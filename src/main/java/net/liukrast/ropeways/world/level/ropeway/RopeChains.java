package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.SheaveCurveBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public final class RopeChains {
    public static final int MAX_TRAIN = 64;
    public static final int[] ROPE_SIZES = {3, 4, 5, 6};
    public static final int DEFAULT_ROPE_SIZE = ROPE_SIZES[0];

    private RopeChains() {}

    @Nullable
    private static RopeLinkBehaviour link(BlockGetter level, @Nullable BlockPos pos) {
        return pos == null ? null : RopeLinkBehaviour.get(level, pos);
    }

    public static List<RopeLinkBehaviour> train(BlockGetter level, RopeLinkBehaviour link) {
        Deque<RopeLinkBehaviour> train = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        train.add(link);
        seen.add(link.getPos());
        RopeLinkBehaviour current = link;
        while (train.size() < MAX_TRAIN) {
            RopeLinkBehaviour prev = link(level, current.getPrev());
            if (prev == null || !seen.add(prev.getPos()) || !RopeGeometry.sameTrain(prev.toNode(), current.toNode())) break;
            train.addFirst(prev);
            current = prev;
        }
        current = link;
        while (train.size() < MAX_TRAIN) {
            RopeLinkBehaviour next = link(level, current.getNext());
            if (next == null || !seen.add(next.getPos()) || !RopeGeometry.sameTrain(current.toNode(), next.toNode())) break;
            train.addLast(next);
            current = next;
        }
        return new ArrayList<>(train);
    }

    private record Window(List<RopeNode> nodes, int[] windings, int index) {}

    @Nullable private static Level cachedLevel;
    private static long cachedTime = Long.MIN_VALUE;
    private static final Map<BlockPos, Window> CACHE = new HashMap<>();

    public static void invalidate() {
        cachedLevel = null;
    }

    @Nullable
    public static RopeGeometry.Wrap wrap(BlockGetter level, @Nullable RopeLinkBehaviour link) {
        if (link == null || (link.getPrev() == null && link.getNext() == null)) return null;
        Window window = window(level, link);
        List<RopeNode> nodes = window.nodes();
        int index = window.index();
        RopeNode prev = index > 0 ? nodes.get(index - 1) : null;
        RopeNode next = index + 1 < nodes.size() ? nodes.get(index + 1) : null;
        if (prev == null && next == null) return null;
        return RopeGeometry.wrap(prev, nodes.get(index), next, window.windings()[index]);
    }

    private static Window window(BlockGetter level, RopeLinkBehaviour link) {
        if (level instanceof Level world && world.isClientSide) {
            if (world != cachedLevel || world.getGameTime() != cachedTime) {
                CACHE.clear();
                cachedLevel = world;
                cachedTime = world.getGameTime();
            }
            return CACHE.computeIfAbsent(link.getPos(), pos -> buildWindow(level, link));
        }
        return buildWindow(level, link);
    }

    private static boolean detached(BlockGetter level) {
        return level instanceof Level world && world.isClientSide;
    }

    @Nullable
    public static RopeNode detachedNext(BlockGetter level, RopeLinkBehaviour link) {
        return detached(level) && link.getNext() != null && link(level, link.getNext()) == null ? link.getNextNode() : null;
    }

    @Nullable
    public static RopeNode detachedPrev(BlockGetter level, RopeLinkBehaviour link) {
        return detached(level) && link.getPrev() != null && link(level, link.getPrev()) == null ? link.getPrevNode() : null;
    }

    @Nullable
    public static RopeGeometry.Wrap detachedNextWrap(BlockGetter level, RopeLinkBehaviour link) {
        if (detachedNext(level, link) == null) return null;
        Window window = window(level, link);
        int i = window.index() + 1;
        if (i >= window.nodes().size()) return null;
        return RopeGeometry.wrap(window.nodes().get(i - 1), window.nodes().get(i), null, window.windings()[i]);
    }

    @Nullable
    public static RopeGeometry.Wrap detachedPrevWrap(BlockGetter level, RopeLinkBehaviour link) {
        if (detachedPrev(level, link) == null) return null;
        Window window = window(level, link);
        int i = window.index() - 1;
        if (i < 0) return null;
        return RopeGeometry.wrap(null, window.nodes().get(i), window.nodes().get(i + 1), window.windings()[i]);
    }

    private static Window buildWindow(BlockGetter level, RopeLinkBehaviour link) {
        Deque<RopeNode> nodes = new ArrayDeque<>();
        RopeNode self = link.toNode();
        nodes.add(self);
        Set<BlockPos> seen = new HashSet<>();
        seen.add(link.getPos());
        RopeLinkBehaviour current = link;
        RopeNode currentNode = self;
        while (nodes.size() < RopewaysConfig.maxWheels()) {
            RopeLinkBehaviour prev = link(level, current.getPrev());
            if (prev == null) {
                RopeNode ghost = detachedPrev(level, current);
                if (ghost != null) nodes.addFirst(ghost);
                break;
            }
            boolean fresh = seen.add(prev.getPos());
            List<RopeNode> inner = between(level, prev, current);
            for (int i = inner.size() - 1; i >= 0; i--) nodes.addFirst(inner.get(i));
            RopeNode node = prev.toNode();
            nodes.addFirst(node);
            boolean go = fresh && (!inner.isEmpty() || RopeGeometry.sameTrain(node, currentNode) || node.driver() || currentNode.driver());
            current = prev;
            currentNode = node;
            if (!go) break;
        }
        int index = nodes.size() - 1;
        current = link;
        currentNode = self;
        while (nodes.size() < RopewaysConfig.maxWheels() * 2) {
            RopeLinkBehaviour next = link(level, current.getNext());
            if (next == null) {
                RopeNode ghost = detachedNext(level, current);
                if (ghost != null) nodes.addLast(ghost);
                break;
            }
            boolean fresh = seen.add(next.getPos());
            List<RopeNode> inner = between(level, current, next);
            nodes.addAll(inner);
            RopeNode node = next.toNode();
            nodes.addLast(node);
            boolean go = fresh && (!inner.isEmpty() || RopeGeometry.sameTrain(currentNode, node) || node.driver() || currentNode.driver());
            current = next;
            currentNode = node;
            if (!go) break;
        }
        List<RopeNode> list = new ArrayList<>(nodes);
        return new Window(list, RopeGeometry.windings(list, false), index);
    }

    public static List<RopeNode> between(BlockGetter level, RopeLinkBehaviour from, RopeLinkBehaviour to) {
        List<RopeNode> curve = SheaveCurveBehaviour.between(level, from.getPos(), to.getPos());
        if (!curve.isEmpty() || from.printers().isEmpty() || !to.getPos().equals(from.getNext())) return curve;
        return PrinterPlacement.nodes(from.toNode().center(), to.toNode().center(), from.printers(), from.getSlack());
    }

    @Nullable
    public static RopeNode before(BlockGetter level, RopeLinkBehaviour link) {
        RopeLinkBehaviour prev = link(level, link.getPrev());
        if (prev == null) return null;
        List<RopeNode> inner = between(level, prev, link);
        return inner.isEmpty() ? prev.toNode() : inner.getLast();
    }

    @Nullable
    public static RopeNode after(BlockGetter level, RopeLinkBehaviour link) {
        RopeLinkBehaviour next = link(level, link.getNext());
        if (next == null) return null;
        List<RopeNode> inner = between(level, link, next);
        return inner.isEmpty() ? next.toNode() : inner.getFirst();
    }

    public static List<RopeGeometry.Wrap> innerWraps(BlockGetter level, RopeLinkBehaviour link) {
        RopeLinkBehaviour next = link(level, link.getNext());
        if (next == null) return List.of();
        List<RopeNode> inner = between(level, link, next);
        if (inner.isEmpty()) return List.of();
        Window window = window(level, link);
        List<RopeNode> nodes = window.nodes();
        List<RopeGeometry.Wrap> wraps = new ArrayList<>(inner.size());
        for (int i = window.index() + 1; i <= window.index() + inner.size() && i + 1 < nodes.size(); i++)
            wraps.add(RopeGeometry.wrap(nodes.get(i - 1), nodes.get(i), nodes.get(i + 1), window.windings()[i]));
        return wraps;
    }

    public static List<RopeLinkBehaviour> chain(BlockGetter level, RopeLinkBehaviour link) {
        BlockPos start = chainStart(level, link);
        RopeLinkBehaviour first = start == null ? link : link(level, start);
        List<RopeLinkBehaviour> chain = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        RopeLinkBehaviour current = first;
        while (current != null && seen.add(current.getPos()) && seen.size() <= RopewaysConfig.maxWheels()) {
            chain.add(current);
            current = link(level, current.getNext());
        }
        return chain;
    }

    public static void setRopeSize(BlockGetter level, RopeLinkBehaviour link, int size) {
        for (RopeLinkBehaviour member : chain(level, link)) member.setRopeSize(size);
    }

    public static void setSlack(BlockGetter level, RopeLinkBehaviour link, int slack) {
        for (RopeLinkBehaviour member : chain(level, link)) member.setSlack(slack);
    }

    public static int nextRopeSize(int size) {
        for (int i = 0; i < ROPE_SIZES.length; i++)
            if (ROPE_SIZES[i] == size) return ROPE_SIZES[(i + 1) % ROPE_SIZES.length];
        return DEFAULT_ROPE_SIZE;
    }

    @Nullable
    public static BlockPos chainStart(BlockGetter level, RopeLinkBehaviour link) {
        Set<BlockPos> seen = new HashSet<>();
        RopeLinkBehaviour current = link;
        while (current.getPrev() != null) {
            if (!seen.add(current.getPos()) || seen.size() > RopewaysConfig.maxWheels()) return null;
            current = link(level, current.getPrev());
            if (current == null) return null;
        }
        return current.getPos();
    }
}
