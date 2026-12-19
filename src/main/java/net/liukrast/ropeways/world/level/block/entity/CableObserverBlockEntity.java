package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.CableObserverBlock;
import net.liukrast.ropeways.world.level.ropeway.CableTunnel;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class CableObserverBlockEntity extends SmartBlockEntity {
    private static final int INTERVAL = 20;
    private static final double REACH = 2;
    private static final double WINDOW = 0.5;
    private static final int MIN_PULSE = 4;

    private final CableTunnel tunnel = new CableTunnel(this::setChanged);
    @Nullable private UUID line;
    private double lineS = -1;
    private int timer = INTERVAL;
    private int hold;

    public CableObserverBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_OBSERVER.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        RopewaySavedData data = RopewaySavedData.get(server);
        RopeCircuit circuit = line == null ? null : data.circuit(line);
        if (++timer >= INTERVAL || circuit == null && line != null) {
            timer = 0;
            circuit = tunnel.locate(server, data, worldPosition, getBlockState().getValue(CableObserverBlock.AXIS));
            lineS = circuit == null ? -1 : circuit.path().closest(Vec3.atCenterOf(worldPosition), REACH);
            line = circuit == null || lineS < 0 ? null : circuit.id();
            if (line == null) circuit = null;
        }
        if (circuit != null && gripInside(circuit)) hold = MIN_PULSE;
        else if (hold > 0) hold--;
        update(circuit != null, hold > 0);
    }

    private boolean gripInside(RopeCircuit circuit) {
        for (Map.Entry<UUID, RopeCircuit.Carrier> entry : circuit.carriers().entrySet()) {
            if (circuit.isReserved(entry.getKey())) continue;
            if (circuit.passing(entry.getValue(), lineS, WINDOW)) return true;
        }
        return false;
    }

    private void update(boolean active, boolean powered) {
        BlockState state = getBlockState();
        if (level == null || !state.hasProperty(CableObserverBlock.ACTIVE)) return;
        powered &= active;
        if (state.getValue(CableObserverBlock.ACTIVE) == active && state.getValue(CableObserverBlock.POWERED) == powered) return;
        level.setBlock(worldPosition, state.setValue(CableObserverBlock.ACTIVE, active).setValue(CableObserverBlock.POWERED, powered), Block.UPDATE_ALL);
    }

    @Override
    public void destroy() {
        super.destroy();
        if (level instanceof ServerLevel server) tunnel.detach(server, RopewaySavedData.get(server), worldPosition);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!clientPacket) tunnel.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!clientPacket) tunnel.read(tag);
    }
}
