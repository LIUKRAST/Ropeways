package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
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

    @Nullable
    public static RopeGeometry.Wrap wrap(BlockGetter level, @Nullable RopeLinkBehaviour link) {
        if (link == null || (link.getPrev() == null && link.getNext() == null)) return null;
        List<RopeLinkBehaviour> train = train(level, link);
        RopeLinkBehaviour before = link(level, train.getFirst().getPrev());
        RopeLinkBehaviour after = link(level, train.getLast().getNext());

        List<RopeNode> window = new ArrayList<>();
        if (before != null) window.add(before.toNode());
        int index = window.size() + train.indexOf(link);
        for (RopeLinkBehaviour member : train) window.add(member.toNode());
        if (after != null) window.add(after.toNode());

        int[] windings = RopeGeometry.windings(window, false);
        RopeNode prev = index > 0 ? window.get(index - 1) : null;
        RopeNode next = index + 1 < window.size() ? window.get(index + 1) : null;
        if (prev == null && next == null) return null;
        return RopeGeometry.wrap(prev, window.get(index), next, windings[index]);
    }

    public static List<RopeLinkBehaviour> chain(BlockGetter level, RopeLinkBehaviour link) {
        BlockPos start = chainStart(level, link);
        RopeLinkBehaviour first = start == null ? link : link(level, start);
        List<RopeLinkBehaviour> chain = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        RopeLinkBehaviour current = first;
        while (current != null && seen.add(current.getPos()) && seen.size() <= RopewaySavedData.MAX_NODES) {
            chain.add(current);
            current = link(level, current.getNext());
        }
        return chain;
    }

    public static void setRopeSize(BlockGetter level, RopeLinkBehaviour link, int size) {
        for (RopeLinkBehaviour member : chain(level, link)) member.setRopeSize(size);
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
            if (!seen.add(current.getPos()) || seen.size() > RopewaySavedData.MAX_NODES) return null;
            current = link(level, current.getPrev());
            if (current == null) return null;
        }
        return current.getPos();
    }
}
