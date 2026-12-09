package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.AllBlocks;
import net.liukrast.ropeways.RopewaysConfig;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.world.level.structure.PositionMapper;
import net.liukrast.ropeways.world.level.structure.StructurePositions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class SheaveSupportBehaviour extends BlockEntityBehaviour implements StructurePositions {
    public static final BehaviourType<SheaveSupportBehaviour> TYPE = new BehaviourType<>("sheave_support");

    public record Support(BlockPos pos, int girderCost) {}

    private final List<Support> supports = new ArrayList<>();

    public SheaveSupportBehaviour(SmartBlockEntity be) {
        super(be);
        setLazyTickRate(20);
    }

    @Nullable
    public static SheaveSupportBehaviour get(BlockGetter level, BlockPos pos) {
        return BlockEntityBehaviour.get(level, pos, TYPE);
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    public List<Support> supports() {
        return Collections.unmodifiableList(supports);
    }

    public boolean hasRoom() {
        return supports.size() < RopewaysConfig.supportsPerSheave();
    }

    public boolean connectedTo(BlockPos pos) {
        for (Support support : supports) if (support.pos().equals(pos)) return true;
        return false;
    }

    public void add(BlockPos pos, int girderCost) {
        supports.add(new Support(pos.immutable(), girderCost));
        RopeSync.update(blockEntity);
    }

    public boolean removeLast(Consumer<ItemStack> sink) {
        if (supports.isEmpty()) return false;
        refund(supports.removeLast(), sink);
        RopeSync.update(blockEntity);
        return true;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        Level level = getWorld();
        if (level == null || level.isClientSide || supports.isEmpty()) return;
        boolean changed = false;
        for (int i = supports.size() - 1; i >= 0; i--) {
            Support support = supports.get(i);
            if (!level.isLoaded(support.pos()) || !level.getBlockState(support.pos()).isAir()) continue;
            supports.remove(i);
            refund(support, stack -> Block.popResource(level, support.pos(), stack));
            changed = true;
        }
        if (changed) RopeSync.update(blockEntity);
    }

    @Override
    public void destroy() {
        super.destroy();
        Level level = getWorld();
        if (level != null && !level.isClientSide)
            for (Support support : supports) refund(support, stack -> Block.popResource(level, getPos(), stack));
        supports.clear();
    }

    private void refund(Support support, Consumer<ItemStack> sink) {
        Level level = getWorld();
        if (level == null || level.isClientSide) return;
        ItemStack girder = AllBlocks.METAL_GIRDER.asStack();
        int count = support.girderCost();
        while (count > 0) {
            int amount = Math.min(count, girder.getMaxStackSize());
            sink.accept(girder.copyWithCount(amount));
            count -= amount;
        }
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(nbt, registries, clientPacket);
        if (supports.isEmpty()) return;
        ListTag list = new ListTag();
        for (Support support : supports) {
            CompoundTag tag = new CompoundTag();
            tag.put("Pos", NbtUtils.writeBlockPos(support.pos()));
            tag.putInt("GirderCost", support.girderCost());
            list.add(tag);
        }
        nbt.put("Supports", list);
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(nbt, registries, clientPacket);
        supports.clear();
        for (Tag t : nbt.getList("Supports", Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) t;
            NbtUtils.readBlockPos(tag, "Pos").ifPresent(pos -> {
                if (!pos.equals(getPos()) && !connectedTo(pos)) supports.add(new Support(pos, Math.max(0, tag.getInt("GirderCost"))));
            });
        }
    }

    @Override
    public void mapPositions(CompoundTag tag, PositionMapper mapper) {
        for (Tag t : tag.getList("Supports", Tag.TAG_COMPOUND)) mapper.pos((CompoundTag) t, "Pos");
    }
}
