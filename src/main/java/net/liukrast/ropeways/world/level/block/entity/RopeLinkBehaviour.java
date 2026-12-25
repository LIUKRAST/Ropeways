package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.world.level.ropeway.CubicChunks;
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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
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
    @Nullable private RopeNode nextNode;
    @Nullable private RopeNode prevNode;
    private int nextCost;
    private int slack;
    private int ropeSize = RopeChains.DEFAULT_ROPE_SIZE;
    private final Map<BlockPos, Direction.Axis> printers = new LinkedHashMap<>();

    public RopeLinkBehaviour(SmartBlockEntity be, Supplier<RopeNode> nodeFactory) {
        super(be);
        this.nodeFactory = nodeFactory;
        setLazyTickRate(20);
    }

    @Nullable
    public static RopeLinkBehaviour get(BlockGetter level, BlockPos pos) {
        CubicChunks.load(level, pos);
        return BlockEntityBehaviour.get(level, pos, TYPE);
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    public RopeNode toNode() {
        return nodeFactory.get().withSlack(slack);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (next != null && getWorld() instanceof ServerLevel level) RopewaySavedData.get(level).queueForm(getPos());
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!(getWorld() instanceof ServerLevel level)) return;
        RopewaySavedData.get(level).ropeSize(getPos(), ropeSize);
        RopeNode freshNext = loadedNode(level, next);
        RopeNode freshPrev = loadedNode(level, prev);
        boolean changed = false;
        if (freshNext != null && !freshNext.equals(nextNode)) {
            nextNode = freshNext;
            changed = true;
        }
        if (freshPrev != null && !freshPrev.equals(prevNode)) {
            prevNode = freshPrev;
            changed = true;
        }
        if (changed) RopeSync.update(blockEntity);
    }

    @Nullable
    private static RopeNode loadedNode(Level level, @Nullable BlockPos pos) {
        if (pos == null || !level.isLoaded(pos)) return null;
        RopeLinkBehaviour link = get(level, pos);
        return link == null ? null : link.toNode();
    }

    private void forgetFailedForm(@Nullable BlockPos other) {
        if (!(getWorld() instanceof ServerLevel level)) return;
        RopewaySavedData data = RopewaySavedData.get(level);
        data.forgetFailedForm(getPos());
        if (other != null) data.forgetFailedForm(other);
    }

    public Map<BlockPos, Direction.Axis> printers() {
        return Collections.unmodifiableMap(printers);
    }

    public void attachPrinter(BlockPos pos, Direction.Axis axis) {
        if (axis == printers.put(pos.immutable(), axis)) return;
        if (getWorld() != null && getWorld().isClientSide) RopeChains.invalidate();
        RopeSync.update(blockEntity);
    }

    public void detachPrinter(BlockPos pos) {
        if (printers.remove(pos) == null) return;
        RopeSync.update(blockEntity);
    }

    @Nullable public BlockPos getNext() { return next; }
    @Nullable public BlockPos getPrev() { return prev; }
    @Nullable public RopeNode getNextNode() { return next == null ? null : nextNode; }
    @Nullable public RopeNode getPrevNode() { return prev == null ? null : prevNode; }
    public int getRopeSize() { return ropeSize; }

    public void setRopeSize(int ropeSize) {
        if (this.ropeSize == ropeSize) return;
        this.ropeSize = ropeSize;
        if (getWorld() instanceof ServerLevel level) RopewaySavedData.get(level).ropeSize(getPos(), ropeSize);
        RopeSync.update(blockEntity);
    }

    public int getSlack() {
        return slack;
    }

    public void setSlack(int slack) {
        if (this.slack == slack) return;
        this.slack = slack;
        RopeSync.update(blockEntity);
    }

    public void linkTo(RopeLinkBehaviour target, int cost) {
        if (!target.getPos().equals(next)) printers.clear();
        next = target.getPos();
        nextNode = target.toNode();
        nextCost = cost;
        target.prev = getPos();
        target.prevNode = toNode();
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
            target.prevNode = null;
            RopeSync.update(target.blockEntity);
        }
        dissolve();
        if (target != null) target.dissolve();
        SheaveCurveBehaviour.disconnect(level, getPos(), next, sink);
        if (!level.isClientSide && nextCost > 0) sink.accept(new ItemStack(RopewaysItems.CABLE.get(), nextCost));
        BlockPos former = next;
        forgetFailedForm(former);
        next = null;
        nextNode = null;
        printers.clear();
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
        prevNode = null;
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
        List<Map<BlockPos, Direction.Axis>> owned = new ArrayList<>();
        for (int i = 0; i < chain.size(); i++) {
            costs[i] = chain.get(i).nextCost;
            owned.add(new LinkedHashMap<>(chain.get(i).printers));
        }
        for (int i = 0; i < chain.size(); i++) {
            RopeLinkBehaviour link = chain.get(i);
            BlockPos oldPrev = link.prev;
            RopeNode oldPrevNode = link.prevNode;
            link.prev = link.next;
            link.next = oldPrev;
            link.prevNode = link.nextNode;
            link.nextNode = oldPrevNode;
            link.nextCost = i > 0 ? costs[i - 1] : 0;
            link.printers.clear();
            if (i > 0) link.printers.putAll(owned.get(i - 1));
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
        if (next != null && nextNode != null) nbt.put("RopeNextNode", nextNode.write());
        if (prev != null && prevNode != null) nbt.put("RopePrevNode", prevNode.write());
        nbt.putInt("RopeCost", nextCost);
        nbt.putInt("RopeSize", ropeSize);
        if (slack > 0) nbt.putInt("RopeSlack", slack);
        ListTag list = new ListTag();
        printers.forEach((pos, axis) -> {
            CompoundTag tag = new CompoundTag();
            tag.put("Pos", NbtUtils.writeBlockPos(pos));
            tag.putString("Axis", axis.getSerializedName());
            list.add(tag);
        });
        if (!list.isEmpty()) nbt.put("RopePrinters", list);
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(nbt, registries, clientPacket);
        next = NbtUtils.readBlockPos(nbt, "RopeNext").orElse(null);
        prev = NbtUtils.readBlockPos(nbt, "RopePrev").orElse(null);
        nextNode = nbt.contains("RopeNextNode", Tag.TAG_COMPOUND) ? RopeNode.read(nbt.getCompound("RopeNextNode")) : null;
        prevNode = nbt.contains("RopePrevNode", Tag.TAG_COMPOUND) ? RopeNode.read(nbt.getCompound("RopePrevNode")) : null;
        if (getWorld() != null && getWorld().isClientSide) RopeChains.invalidate();
        nextCost = nbt.getInt("RopeCost");
        ropeSize = nbt.contains("RopeSize") ? nbt.getInt("RopeSize") : RopeChains.DEFAULT_ROPE_SIZE;
        slack = Math.clamp(nbt.getInt("RopeSlack"), 0, RopeNode.MAX_SLACK);
        printers.clear();
        for (Tag t : nbt.getList("RopePrinters", Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) t;
            Direction.Axis axis = Direction.Axis.byName(tag.getString("Axis"));
            NbtUtils.readBlockPos(tag, "Pos").ifPresent(pos -> printers.put(pos, axis == null ? Direction.Axis.X : axis));
        }
    }

    @Override
    public void mapPositions(CompoundTag tag, PositionMapper mapper) {
        mapper.pos(tag, "RopeNext");
        mapper.pos(tag, "RopePrev");
        tag.remove("RopeNextNode");
        tag.remove("RopePrevNode");
        for (Tag t : tag.getList("RopePrinters", Tag.TAG_COMPOUND)) {
            CompoundTag printer = (CompoundTag) t;
            mapper.pos(printer, "Pos");
            Direction.Axis axis = Direction.Axis.byName(printer.getString("Axis"));
            if (axis == null) continue;
            Vec3 mapped = mapper.direction(Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, axis).getNormal()));
            printer.putString("Axis", Direction.getNearest(mapped.x, mapped.y, mapped.z).getAxis().getSerializedName());
        }
    }
}
