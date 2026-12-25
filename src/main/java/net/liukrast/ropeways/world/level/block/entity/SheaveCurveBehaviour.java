package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.world.level.ropeway.CubicChunks;
import net.liukrast.ropeways.RopewaysConfig;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.createmod.catnip.data.WorldAttached;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurveHandler;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import net.liukrast.ropeways.world.level.structure.PositionMapper;
import net.liukrast.ropeways.world.level.structure.StructurePositions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;

public class SheaveCurveBehaviour extends BlockEntityBehaviour implements StructurePositions {
    public static final BehaviourType<SheaveCurveBehaviour> TYPE = new BehaviourType<>("sheave_curve");
    public static final WorldAttached<Set<BlockPos>> CLIENT_CONTROLLERS = new WorldAttached<>(level -> new HashSet<>());

    private final Map<BlockPos, SheaveCurve.Shape> owned = new LinkedHashMap<>();
    private final Map<BlockPos, Integer> costs = new HashMap<>();
    private final Map<BlockPos, Integer> girders = new HashMap<>();
    private final Set<BlockPos> incoming = new LinkedHashSet<>();

    public SheaveCurveBehaviour(SmartBlockEntity be) {
        super(be);
    }

    @Nullable
    public static SheaveCurveBehaviour get(BlockGetter level, BlockPos pos) {
        CubicChunks.load(level, pos);
        return BlockEntityBehaviour.get(level, pos, TYPE);
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    public Map<BlockPos, SheaveCurve.Shape> owned() {
        return Collections.unmodifiableMap(owned);
    }

    public boolean hasRoom() {
        return owned.size() + incoming.size() < RopewaysConfig.curvesPerSheave();
    }

    public boolean connectedTo(BlockPos pos) {
        return owned.containsKey(pos) || incoming.contains(pos);
    }

    public boolean supported(BlockPos partner) {
        return girders.containsKey(partner);
    }

    public void connect(SheaveCurveBehaviour target, SheaveCurve.Shape shape, int cost) {
        connect(target, shape, cost, false, 0);
    }

    @Override
    public void initialize() {
        super.initialize();
        track();
    }

    @Override
    public void unload() {
        super.unload();
        Level level = getWorld();
        if (level != null && level.isClientSide) CLIENT_CONTROLLERS.get(level).remove(getPos());
    }

    private void track() {
        Level level = getWorld();
        if (level == null || !level.isClientSide) return;
        if (owned.isEmpty()) CLIENT_CONTROLLERS.get(level).remove(getPos());
        else CLIENT_CONTROLLERS.get(level).add(getPos());
    }

    public void connect(SheaveCurveBehaviour target, SheaveCurve.Shape shape, int cost, boolean girder, int girderCost) {
        owned.put(target.getPos(), shape);
        costs.put(target.getPos(), cost);
        if (girder) girders.put(target.getPos(), girderCost);
        else girders.remove(target.getPos());
        target.incoming.add(getPos());
        track();
        RopeSync.update(blockEntity);
        RopeSync.update(target.blockEntity);
    }

    @Nullable
    private RopeNode controllerNode() {
        RopeLinkBehaviour link = blockEntity.getBehaviour(RopeLinkBehaviour.TYPE);
        return link == null ? null : link.toNode();
    }

    public static List<RopeNode> between(BlockGetter level, BlockPos from, BlockPos to) {
        List<RopeNode> nodes = owned(get(level, from), to, false);
        return nodes != null ? nodes : Objects.requireNonNullElse(owned(get(level, to), from, true), List.of());
    }

    @Nullable
    private static List<RopeNode> owned(@Nullable SheaveCurveBehaviour curves, BlockPos partner, boolean reversed) {
        if (curves == null) return null;
        SheaveCurve.Shape shape = curves.owned.get(partner);
        RopeNode controller = shape == null ? null : curves.controllerNode();
        return controller == null ? null : shape.nodes(controller, reversed);
    }

    public static void refresh(Level level, BlockPos pos) {
        SheaveCurveBehaviour curves = get(level, pos);
        if (curves == null) return;
        for (BlockPos partner : new ArrayList<>(curves.owned.keySet())) curves.recompute(level, partner);
        for (BlockPos source : new ArrayList<>(curves.incoming)) {
            SheaveCurveBehaviour controller = get(level, source);
            if (controller != null) controller.recompute(level, pos);
        }
    }

    private void recompute(Level level, BlockPos partner) {
        SheaveCurve.Shape old = owned.get(partner);
        BlockState from = level.getBlockState(getPos()), to = level.getBlockState(partner);
        if (old == null || !(from.getBlock() instanceof SheaveBlock) || !(to.getBlock() instanceof SheaveBlock)) return;
        SheaveCurve.Result result = SheaveCurve.compute(SheaveBlockEntity.centerAt(level, getPos()), SheaveBlockEntity.axisAt(level, getPos()), from.getValue(SheaveBlock.SIZE).ropeRadius(),
                SheaveBlockEntity.centerAt(level, partner), SheaveBlockEntity.axisAt(level, partner), to.getValue(SheaveBlock.SIZE).ropeRadius(),
                SheaveCurveHandler.neighbour(level, getPos(), partner), SheaveCurveHandler.neighbour(level, partner, getPos()));
        if (result.shape() == null || result.shape().centers().size() != old.centers().size() || result.shape().equals(old)) return;
        owned.put(partner, result.shape());
        RopeSync.update(blockEntity);
    }

    public static void disconnect(Level level, BlockPos a, BlockPos b, BlockPos dropPos) {
        disconnect(level, a, b, stack -> Block.popResource(level, dropPos, stack));
    }

    public static void disconnect(Level level, BlockPos a, BlockPos b, Consumer<ItemStack> sink) {
        SheaveCurveBehaviour first = get(level, a), second = get(level, b);
        int[] refund = new int[2];
        if (first != null) first.forget(b, refund);
        if (second != null) second.forget(a, refund);
        if (level.isClientSide) return;
        drop(sink, new ItemStack(RopewaysBlocks.SHEAVE.get()), refund[0]);
        drop(sink, AllBlocks.METAL_GIRDER.asStack(), refund[1]);
    }

    private static void drop(Consumer<ItemStack> sink, ItemStack item, int count) {
        while (count > 0) {
            int amount = Math.min(count, item.getMaxStackSize());
            sink.accept(item.copyWithCount(amount));
            count -= amount;
        }
    }

    private void forget(BlockPos partner, int[] refund) {
        boolean changed = owned.remove(partner) != null | incoming.remove(partner);
        refund[0] += Objects.requireNonNullElse(costs.remove(partner), 0);
        refund[1] += Objects.requireNonNullElse(girders.remove(partner), 0);
        if (changed) RopeSync.update(blockEntity);
        track();
    }

    @Override
    public void destroy() {
        super.destroy();
        Level level = getWorld();
        Set<BlockPos> partners = new LinkedHashSet<>(owned.keySet());
        partners.addAll(incoming);
        if (level != null)
            for (BlockPos partner : partners) disconnect(level, getPos(), partner, getPos());
        owned.clear();
        costs.clear();
        girders.clear();
        incoming.clear();
        track();
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(nbt, registries, clientPacket);
        ListTag curves = new ListTag();
        owned.forEach((partner, shape) -> {
            CompoundTag tag = new CompoundTag();
            tag.put("Partner", NbtUtils.writeBlockPos(partner));
            tag.putInt("Cost", costs.getOrDefault(partner, 0));
            if (girders.containsKey(partner)) {
                tag.putBoolean("Girder", true);
                tag.putInt("GirderCost", girders.get(partner));
            }
            ListTag points = new ListTag();
            for (int i = 0; i < shape.centers().size(); i++) {
                Vec3 c = shape.centers().get(i), a = shape.axes().get(i);
                CompoundTag point = new CompoundTag();
                point.putDouble("CX", c.x);
                point.putDouble("CY", c.y);
                point.putDouble("CZ", c.z);
                point.putDouble("AX", a.x);
                point.putDouble("AY", a.y);
                point.putDouble("AZ", a.z);
                points.add(point);
            }
            tag.put("Points", points);
            curves.add(tag);
        });
        nbt.put("SheaveCurves", curves);
        ListTag sources = new ListTag();
        for (BlockPos pos : incoming) sources.add(NbtUtils.writeBlockPos(pos));
        nbt.put("SheaveCurveSourcePositions", sources);
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(nbt, registries, clientPacket);
        owned.clear();
        costs.clear();
        girders.clear();
        incoming.clear();
        for (Tag t : nbt.getList("SheaveCurves", Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) t;
            BlockPos partner = NbtUtils.readBlockPos(tag, "Partner").orElse(null);
            if (partner == null) continue;
            List<Vec3> centers = new ArrayList<>(), axes = new ArrayList<>();
            for (Tag p : tag.getList("Points", Tag.TAG_COMPOUND)) {
                CompoundTag point = (CompoundTag) p;
                centers.add(new Vec3(point.getDouble("CX"), point.getDouble("CY"), point.getDouble("CZ")));
                axes.add(new Vec3(point.getDouble("AX"), point.getDouble("AY"), point.getDouble("AZ")));
            }
            owned.put(partner, new SheaveCurve.Shape(List.copyOf(centers), List.copyOf(axes)));
            costs.put(partner, tag.getInt("Cost"));
            if (tag.getBoolean("Girder")) girders.put(partner, tag.getInt("GirderCost"));
        }
        for (Tag t : nbt.getList("SheaveCurveSources", Tag.TAG_LONG))
            incoming.add(BlockPos.of(((LongTag) t).getAsLong()));
        for (Tag t : nbt.getList("SheaveCurveSourcePositions", Tag.TAG_INT_ARRAY))
            if (((IntArrayTag) t).size() == 3) incoming.add(posOf((IntArrayTag) t));
        track();
    }

    private static BlockPos posOf(IntArrayTag tag) {
        return new BlockPos(tag.get(0).getAsInt(), tag.get(1).getAsInt(), tag.get(2).getAsInt());
    }

    @Override
    public void mapPositions(CompoundTag tag, PositionMapper mapper) {
        for (Tag t : tag.getList("SheaveCurves", Tag.TAG_COMPOUND)) {
            CompoundTag curve = (CompoundTag) t;
            mapper.pos(curve, "Partner");
            for (Tag p : curve.getList("Points", Tag.TAG_COMPOUND)) {
                mapper.point((CompoundTag) p, "CX", "CY", "CZ");
                mapper.direction((CompoundTag) p, "AX", "AY", "AZ");
            }
        }
        ListTag sources = tag.getList("SheaveCurveSources", Tag.TAG_LONG);
        for (int i = 0; i < sources.size(); i++)
            sources.set(i, LongTag.valueOf(mapper.pos(((LongTag) sources.get(i)).getAsLong())));
        ListTag positions = tag.getList("SheaveCurveSourcePositions", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < positions.size(); i++)
            if (((IntArrayTag) positions.get(i)).size() == 3) positions.set(i, NbtUtils.writeBlockPos(mapper.pos(posOf((IntArrayTag) positions.get(i)))));
    }
}
