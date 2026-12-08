package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class RopeLinkBehaviour extends BlockEntityBehaviour {
    public static final BehaviourType<RopeLinkBehaviour> TYPE = new BehaviourType<>("rope_link");

    private final Supplier<RopeNode> nodeFactory;
    @Nullable private BlockPos next;
    @Nullable private BlockPos prev;
    private int nextCost;
    private int ropeSize = RopeChains.DEFAULT_ROPE_SIZE;

    public RopeLinkBehaviour(SmartBlockEntity be, Supplier<RopeNode> nodeFactory) {
        super(be);
        this.nodeFactory = nodeFactory;
    }

    @Nullable
    public static RopeLinkBehaviour get(BlockGetter level, BlockPos pos) {
        return BlockEntityBehaviour.get(level, pos, TYPE);
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    public RopeNode toNode() {
        return nodeFactory.get();
    }

    @Nullable public BlockPos getNext() { return next; }
    @Nullable public BlockPos getPrev() { return prev; }
    public int getRopeSize() { return ropeSize; }

    public void setRopeSize(int ropeSize) {
        if (this.ropeSize == ropeSize) return;
        this.ropeSize = ropeSize;
        blockEntity.notifyUpdate();
    }

    public void linkTo(RopeLinkBehaviour target, int cost) {
        next = target.getPos();
        nextCost = cost;
        target.prev = getPos();
        blockEntity.notifyUpdate();
        target.blockEntity.notifyUpdate();
        refreshCurves(getPos(), target.getPos());
    }

    private void refreshCurves(BlockPos a, BlockPos b) {
        if (!(getWorld() instanceof ServerLevel level)) return;
        SheaveCurveBehaviour.refresh(level, a);
        SheaveCurveBehaviour.refresh(level, b);
    }

    public void unlinkNext(BlockPos dropPos) {
        Level level = getWorld();
        if (next == null || level == null) return;
        RopeLinkBehaviour target = get(level, next);
        if (target != null && getPos().equals(target.prev)) {
            target.prev = null;
            target.blockEntity.notifyUpdate();
        }
        dissolve();
        if (target != null) target.dissolve();
        SheaveCurveBehaviour.disconnect(level, getPos(), next, dropPos);
        dropRope(level, dropPos, nextCost);
        BlockPos former = next;
        next = null;
        nextCost = 0;
        blockEntity.notifyUpdate();
        refreshCurves(getPos(), former);
    }

    public void unlinkPrev(BlockPos dropPos) {
        Level level = getWorld();
        if (prev == null || level == null) return;
        RopeLinkBehaviour source = get(level, prev);
        prev = null;
        if (source != null) source.unlinkNext(dropPos);
        else dissolve();
        blockEntity.notifyUpdate();
    }

    public boolean reverseChain() {
        Level level = getWorld();
        if (level == null) return false;
        BlockPos start = RopeChains.chainStart(level, this);
        if (start == null) return false;
        List<RopeLinkBehaviour> chain = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos pos = start; pos != null; ) {
            RopeLinkBehaviour link = get(level, pos);
            if (link == null || !seen.add(pos) || seen.size() > RopewaySavedData.MAX_NODES) return false;
            chain.add(link);
            pos = link.next;
        }
        int[] costs = new int[chain.size()];
        for (int i = 0; i < chain.size(); i++) costs[i] = chain.get(i).nextCost;
        for (int i = 0; i < chain.size(); i++) {
            RopeLinkBehaviour link = chain.get(i);
            BlockPos oldPrev = link.prev;
            link.prev = link.next;
            link.next = oldPrev;
            link.nextCost = i > 0 ? costs[i - 1] : 0;
            link.blockEntity.notifyUpdate();
        }
        return true;
    }

    private void dissolve() {
        if (getWorld() instanceof ServerLevel level) RopewaySavedData.get(level).dissolveAt(getPos());
    }

    private static void dropRope(Level level, BlockPos pos, int count) {
        if (level.isClientSide || count <= 0) return;
        Block.popResource(level, pos, new ItemStack(RopewaysItems.ROPE.get(), count));
    }

    @Override
    public void destroy() {
        super.destroy();
        unlinkNext(getPos());
        unlinkPrev(getPos());
        dissolve();
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(nbt, registries, clientPacket);
        if (next != null) nbt.put("RopeNext", NbtUtils.writeBlockPos(next));
        if (prev != null) nbt.put("RopePrev", NbtUtils.writeBlockPos(prev));
        nbt.putInt("RopeCost", nextCost);
        nbt.putInt("RopeSize", ropeSize);
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(nbt, registries, clientPacket);
        next = NbtUtils.readBlockPos(nbt, "RopeNext").orElse(null);
        prev = NbtUtils.readBlockPos(nbt, "RopePrev").orElse(null);
        nextCost = nbt.getInt("RopeCost");
        ropeSize = nbt.contains("RopeSize") ? nbt.getInt("RopeSize") : RopeChains.DEFAULT_ROPE_SIZE;
    }
}
