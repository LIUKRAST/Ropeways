package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.world.level.ropeway.CubicChunks;
import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.world.level.block.CableSwitchBlock;
import net.liukrast.ropeways.world.level.ropeway.RailConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.structure.PositionMapper;
import net.liukrast.ropeways.world.level.structure.StructurePositions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public class RailLinkBehaviour extends BlockEntityBehaviour implements StructurePositions {
    public static final BehaviourType<RailLinkBehaviour> TYPE = new BehaviourType<>("rail_link");

    private final boolean gate;
    @Nullable private BlockPos next;
    @Nullable private BlockPos prev;
    private int nextCost;

    public RailLinkBehaviour(SmartBlockEntity be, boolean gate) {
        super(be);
        this.gate = gate;
        setLazyTickRate(20);
    }

    @Nullable
    public static RailLinkBehaviour get(BlockGetter level, @Nullable BlockPos pos) {
        if (pos == null) return null;
        CubicChunks.load(level, pos);
        return BlockEntityBehaviour.get(level, pos, TYPE);
    }

    public static boolean isGate(BlockGetter level, BlockPos pos) {
        RailLinkBehaviour link = get(level, pos);
        return link != null && link.gate;
    }

    public static Vec3 railPoint(BlockGetter level, BlockPos pos) {
        return isGate(level, pos) ? Vec3.atCenterOf(pos) : TransferWheelBlockEntity.railPoint(pos);
    }

    @Nullable
    public static Vec3 tangent(BlockGetter level, BlockPos pos) {
        return tangent(level.getBlockState(pos));
    }

    @Nullable
    public static Vec3 tangent(BlockState state) {
        if (state.hasProperty(CableSwitchBlock.AXIS)) return Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, state.getValue(CableSwitchBlock.AXIS)).getNormal());
        if (!state.hasProperty(HorizontalAxisKineticBlock.HORIZONTAL_AXIS)) return null;
        return state.getValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS) == Direction.Axis.X ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
    }

    public static List<List<BlockPos>> sections(BlockGetter level, BlockPos pos) {
        RailLinkBehaviour link = get(level, pos);
        if (link == null) return List.of();
        if (!link.gate) return List.of(forward(level, link.sectionStart(level)));
        List<List<BlockPos>> sections = new ArrayList<>();
        if (link.prev != null) sections.add(forward(level, link.sectionStart(level)));
        if (link.next != null) sections.add(forward(level, link));
        return sections;
    }

    private RailLinkBehaviour sectionStart(BlockGetter level) {
        RailLinkBehaviour current = this;
        int limit = RopewaysConfig.maxRailWheels() + 2;
        for (int i = 0; i < limit; i++) {
            RailLinkBehaviour before = get(level, current.prev);
            if (before == null) break;
            current = before;
            if (current.gate) break;
        }
        return current;
    }

    private static List<BlockPos> forward(BlockGetter level, RailLinkBehaviour start) {
        int limit = RopewaysConfig.maxRailWheels() + 2;
        List<BlockPos> nodes = new ArrayList<>();
        nodes.add(start.getPos());
        RailLinkBehaviour current = start;
        while (current.next != null && nodes.size() <= limit) {
            current = get(level, current.next);
            if (current == null || nodes.contains(current.getPos())) return List.of();
            nodes.add(current.getPos());
            if (current.gate) break;
        }
        return nodes;
    }

    public boolean reverseChain() {
        Level level = getWorld();
        if (level == null) return false;
        Set<BlockPos> seen = new HashSet<>();
        RailLinkBehaviour start = this;
        while (start.prev != null) {
            RailLinkBehaviour before = get(level, start.prev);
            if (before == null || !seen.add(before.getPos()) || before == this) return false;
            start = before;
        }
        List<RailLinkBehaviour> chain = new ArrayList<>();
        for (RailLinkBehaviour link = start; link != null; link = get(level, link.next)) {
            if (link.next != null && get(level, link.next) == null) return false;
            chain.add(link);
        }
        int[] costs = chain.stream().mapToInt(link -> link.nextCost).toArray();
        for (int i = 0; i < chain.size(); i++) {
            RailLinkBehaviour link = chain.get(i);
            BlockPos before = link.prev;
            link.prev = link.next;
            link.next = before;
            link.nextCost = i > 0 ? costs[i - 1] : 0;
            RopeSync.update(link.blockEntity);
        }
        return true;
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    public boolean gate() { return gate; }
    @Nullable public BlockPos getNext() { return next; }
    @Nullable public BlockPos getPrev() { return prev; }
    public boolean hasFreeEnd() { return next == null || prev == null; }
    public boolean linkedTo(BlockPos pos) { return pos.equals(next) || pos.equals(prev); }

    public void linkTo(RailLinkBehaviour target, int cost) {
        next = target.getPos();
        nextCost = cost;
        target.prev = getPos();
        RopeSync.update(blockEntity);
        RopeSync.update(target.blockEntity);
        if (getWorld() instanceof ServerLevel level) RopewaySavedData.get(level).refreshRail(level, getPos());
    }

    public void unlinkNext() {
        unlinkNext(stack -> Block.popResource(Objects.requireNonNull(getWorld()), getPos(), stack));
    }

    public void unlinkPrev(Consumer<ItemStack> sink) {
        RailLinkBehaviour source = getWorld() == null ? null : get(getWorld(), prev);
        if (source != null && getPos().equals(source.next)) source.unlinkNext(sink);
        else if (prev != null) {
            prev = null;
            RopeSync.update(blockEntity);
        }
    }

    public void unlinkNext(Consumer<ItemStack> sink) {
        Level level = getWorld();
        if (level == null || next == null) return;
        RailLinkBehaviour target = get(level, next);
        next = null;
        if (nextCost > 0 && !level.isClientSide) sink.accept(new ItemStack(RailConnectionHandler.item(), nextCost));
        nextCost = 0;
        RopeSync.update(blockEntity);
        if (target != null && getPos().equals(target.prev)) {
            target.prev = null;
            RopeSync.update(target.blockEntity);
        }
        if (!(level instanceof ServerLevel server)) return;
        RopewaySavedData.get(server).refreshRail(server, getPos());
        if (target != null) RopewaySavedData.get(server).refreshRail(server, target.getPos());
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!(getWorld() instanceof ServerLevel level) || next == null || !gate && prev != null) return;
        RopewaySavedData data = RopewaySavedData.get(level);
        if (!data.hasRail(getPos(), next) && level.isLoaded(next)) data.refreshRail(level, getPos());
    }

    @Override
    public void destroy() {
        super.destroy();
        unlinkNext();
        unlinkPrev(stack -> Block.popResource(Objects.requireNonNull(getWorld()), getPos(), stack));
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(nbt, registries, clientPacket);
        if (next != null) nbt.put("RailNext", NbtUtils.writeBlockPos(next));
        if (prev != null) nbt.put("RailPrev", NbtUtils.writeBlockPos(prev));
        nbt.putInt("RailCost", nextCost);
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(nbt, registries, clientPacket);
        next = NbtUtils.readBlockPos(nbt, "RailNext").orElse(null);
        prev = NbtUtils.readBlockPos(nbt, "RailPrev").orElse(null);
        nextCost = nbt.getInt("RailCost");
    }

    @Override
    public void mapPositions(CompoundTag tag, PositionMapper mapper) {
        mapper.pos(tag, "RailNext");
        mapper.pos(tag, "RailPrev");
    }
}
