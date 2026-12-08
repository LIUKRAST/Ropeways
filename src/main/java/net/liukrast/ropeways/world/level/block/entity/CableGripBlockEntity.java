package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.Ropeways;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.IDisplayAssemblyExceptions;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.world.entity.RopewayContraption;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class CableGripBlockEntity extends SmartBlockEntity implements IDisplayAssemblyExceptions, IHaveGoggleInformation {
    public static final double REACH = 1.25;
    public static final double MAX_DOUBLE_ROPE_MISMATCH = 0.02;

    private boolean assembleNextTick;
    @Nullable private Player assembler;
    protected AssemblyException lastException;

    public CableGripBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_GRIP.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public static final Vec3 CLAMP_OFFSET = new Vec3(0.5, 9 / 16d, 0.5);

    public static Vec3 clampPoint(BlockPos gripPos) {
        return Vec3.atLowerCornerOf(gripPos).add(CLAMP_OFFSET);
    }

    public void queueAssembly(@Nullable Player player) {
        assembleNextTick = true;
        assembler = player;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || !assembleNextTick) return;
        assembleNextTick = false;
        try {
            lastException = null;
            tryAssemble();
        } catch (AssemblyException e) {
            lastException = e;
            if (assembler != null) assembler.displayClientMessage(e.component, true);
        }
        assembler = null;
        sendData();
    }

    private void tryAssemble() throws AssemblyException {
        if (!(level instanceof ServerLevel server)) return;
        RopewaySavedData data = RopewaySavedData.get(server);

        RopewayContraption contraption = new RopewayContraption();
        if (!contraption.assemble(level, worldPosition)) return;
        if (contraption.getBlocks().isEmpty()) return;

        List<BlockPos> grips = new ArrayList<>();
        for (StructureBlockInfo info : contraption.getBlocks().values())
            if(info.state().getBlock() instanceof CableGripBlock) grips.add(info.pos());
        grips.sort(Comparator.comparing(p -> !p.equals(BlockPos.ZERO)));
        if (grips.size() > 2) throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.too_many_grips"));

        List<RopewayContraptionEntity.Attachment> attachments = new ArrayList<>();
        Set<UUID> used = new HashSet<>();
        Vec3 heading = null;
        for (BlockPos local : grips) {
            BlockPos world = local.offset(worldPosition);
            RopewaySavedData.RopeHit hit = data.findRope(clampPoint(world), REACH, used);
            if (hit == null) throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.no_rope"));
            used.add(hit.circuit().id());
            Vec3 clamp = Vec3.atLowerCornerOf(local).add(CLAMP_OFFSET);
            attachments.add(new RopewayContraptionEntity.Attachment(hit.circuit().id(), hit.circuit().uAt(hit.s()), clamp));
            if (heading == null) heading = hit.circuit().path().heading(hit.s());
        }

        RopeCircuit primary = data.circuit(attachments.getFirst().circuit());
        RopeCircuit secondary = attachments.size() > 1 ? data.circuit(attachments.get(1).circuit()) : null;
        if (primary == null) return;
        if (secondary != null) {
            double a = primary.path().cycle(), b = secondary.path().cycle();
            if (Math.abs(a - b) / Math.max(a, b) > MAX_DOUBLE_ROPE_MISMATCH)
                throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.ropes_not_parallel"));
            if (secondary.linkedTo() != null && !secondary.linkedTo().equals(primary.id())
                    || primary.linkedTo() != null)
                throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.ropes_not_parallel"));
            for (UUID other : secondary.carriers().keySet())
                if (primary.carrier(other) == null)
                    throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.ropes_not_parallel"));
        } else if (primary.linkedTo() != null) {
            throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.second_rope"));
        }

        double radius = contraption.horizontalRadius();
        for (int i = 0; i < attachments.size(); i++) {
            RopeCircuit circuit = i == 0 ? primary : secondary;
            Component error = circuit.checkPlacement(attachments.get(i).u(), radius);
            if (error != null) throw new AssemblyException(error);
        }

        contraption.startMoving(level);
        contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
        RopewayContraptionEntity entity = RopewayContraptionEntity.create(level, contraption, attachments,
                heading == null ? 0 : RopewayContraptionEntity.headingDegrees(heading), primary.nodes(), secondary == null ? null : secondary.nodes());
        entity.setPos(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        for (int i = 0; i < attachments.size(); i++) {
            RopeCircuit circuit = i == 0 ? primary : secondary;
            circuit.addCarrier(entity.getUUID(), attachments.get(i).u(), radius);
        }
        if (secondary != null) secondary.setLinkedTo(primary.id());
        data.spreadEvenly(primary);

        AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(level, worldPosition);
        level.addFreshEntity(entity);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return addExceptionToTooltip(tooltip);
    }

    @Override
    public AssemblyException getLastAssemblyException() {
        return lastException;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        AssemblyException.write(tag, registries, lastException);
        super.write(tag, registries, clientPacket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        lastException = AssemblyException.read(tag, registries);
        super.read(tag, registries, clientPacket);
    }
}
