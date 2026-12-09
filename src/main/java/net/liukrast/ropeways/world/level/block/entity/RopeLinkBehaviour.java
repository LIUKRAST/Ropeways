package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.RopewaysConfig;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.registry.RopewaysItems;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.structure.PositionMapper;
import net.liukrast.ropeways.world.level.structure.StructurePositions;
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
import java.util.function.Consumer;
import java.util.Set;
import java.util.function.Supplier;

public class RopeLinkBehaviour extends BlockEntityBehaviour implements StructurePositions {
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

    @Override
    public void initialize() {
        super.initialize();
        if (next != null && getWorld() instanceof ServerLevel level) RopewaySavedData.get(level).queueForm(getPos());
    }

    private void forgetFailedForm(@Nullable BlockPos other) {
        if (!(getWorld() instanceof ServerLevel level)) return;
        RopewaySavedData data = RopewaySavedData.get(level);
        data.forgetFailedForm(getPos());
        if (other != null) data.forgetFailedForm(other);
    }

    @Nullable public BlockPos getNext() { return next; }
    @Nullable public BlockPos getPrev() { return prev; }
    public int getRopeSize() { return ropeSize; }

    public void setRopeSize(int ropeSize) {
        if (this.ropeSize == ropeSize) return;
        this.ropeSize = ropeSize;
        RopeSync.update(blockEntity);
    }

    public void linkTo(RopeLinkBehaviour target, int cost) {
        next = target.getPos();
        nextCost = cost;
        target.prev = getPos();
        if (getWorld() != null && getWorld().isClientSide) RopeChains.invalidate();
        forgetFailedForm(target.getPos());
        RopeSync.update(blockEntity);
        RopeSync.update(target.blockEntity);
        refreshCurves(getPos(), target.getPos());
    }

    private void refreshCurves(BlockPos a, BlockPos b) {
        if (!(getWorld() instanceof ServerLevel level)) return;
        SheaveCurveBehaviour.refresh(level, a);
        SheaveCurveBehaviour.refresh(level, b);
    }

    public void unlinkNext(BlockPos dropPos) {
        Level level = getWorld();
        if (level != null) unlinkNext(stack -> Block.popResource(level, dropPos, stack));
    }

    public void unlinkNext(Consumer<ItemStack> sink) {
        Level level = getWorld();
        if (next == null || level == null) return;
        RopeLinkBehaviour target = get(level, next);
        if (target != null && getPos().equals(target.prev)) {
            target.prev = null;
            RopeSync.update(target.blockEntity);
        }
        dissolve();
        if (target != null) target.dissolve();
        SheaveCurveBehaviour.disconnect(level, getPos(), next, sink);
        if (!level.isClientSide && nextCost > 0) sink.accept(new ItemStack(RopewaysItems.CABLE.get(), nextCost));
        BlockPos former = next;
        forgetFailedForm(former);
        next = null;
        nextCost = 0;
        RopeSync.update(blockEntity);
        refreshCurves(getPos(), former);
    }

    public void unlinkPrev(BlockPos dropPos) {
        Level level = getWorld();
        if (level != null) unlinkPrev(stack -> Block.popResource(level, dropPos, stack));
    }

    public void unlinkPrev(Consumer<ItemStack> sink) {
        Level level = getWorld();
        if (prev == null || level == null) return;
        RopeLinkBehaviour source = get(level, prev);
        prev = null;
        if (source != null) source.unlinkNext(sink);
        else dissolve();
        RopeSync.update(blockEntity);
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
            if (link == null || !seen.add(pos) || seen.size() > RopewaysConfig.maxWheels()) return false;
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
            RopeSync.update(link.blockEntity);
        }
        return true;
    }

    private void dissolve() {
        if (getWorld() instanceof ServerLevel level) RopewaySavedData.get(level).dissolveAt(level, getPos());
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
        if (getWorld() != null && getWorld().isClientSide) RopeChains.invalidate();
        nextCost = nbt.getInt("RopeCost");
        ropeSize = nbt.contains("RopeSize") ? nbt.getInt("RopeSize") : RopeChains.DEFAULT_ROPE_SIZE;
    }

    @Override
    public void mapPositions(CompoundTag tag, PositionMapper mapper) {
        mapper.pos(tag, "RopeNext");
        mapper.pos(tag, "RopePrev");
    }
}
