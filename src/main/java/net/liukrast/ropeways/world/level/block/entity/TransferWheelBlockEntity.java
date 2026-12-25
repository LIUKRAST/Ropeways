package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class TransferWheelBlockEntity extends KineticBlockEntity {
    public static final double WHEEL_RADIUS = 0.5;
    private static final int HOLD = 3;

    private int occupied;
    private boolean signalled;

    public TransferWheelBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.TRANSFER_WHEEL.get(), pos, state);
    }

    public static Vec3 railPoint(BlockPos pos) {
        return Vec3.atCenterOf(pos);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new RailLinkBehaviour(this, false));
    }

    public float railSpeed() {
        return (float) (Math.abs(getSpeed()) * Math.PI * 2 * WHEEL_RADIUS / 1200);
    }

    public void occupy() {
        occupied = HOLD;
    }

    public boolean occupied() {
        return signalled;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        boolean now = occupied > 0;
        if (now) occupied--;
        if (now == signalled) return;
        signalled = now;
        setChanged();
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!clientPacket) tag.putBoolean("Occupied", signalled);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!clientPacket) signalled = tag.getBoolean("Occupied");
    }
}
