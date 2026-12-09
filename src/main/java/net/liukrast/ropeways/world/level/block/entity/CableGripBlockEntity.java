package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.IDisplayAssemblyExceptions;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.world.entity.RopewayContraption;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.ropeway.CarrierPlan;
import net.liukrast.ropeways.world.level.ropeway.SubLevelCarriers;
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
        SubLevelCarriers.Backend subLevels = SubLevelCarriers.active();
        if (subLevels != null && subLevels.isInSubLevel(server, worldPosition)) {
            subLevels.attach(server, worldPosition);
            return;
        }
        Assembly assembly = prepare(server, worldPosition);
        if (assembly == null) return;

        if (subLevels != null) {
            List<BlockPos> blocks = new ArrayList<>();
            for (BlockPos local : assembly.contraption().getBlocks().keySet()) blocks.add(local.offset(worldPosition));
            assembly.plan().commit(RopewaySavedData.get(server), subLevels.assemble(server, worldPosition, blocks, assembly.plan()), true);
        } else {
            spawn(server, worldPosition, assembly);
        }
        AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(level, worldPosition);
    }

    public record Assembly(RopewayContraption contraption, CarrierPlan plan) {}

    @Nullable
    public static Assembly prepare(ServerLevel level, BlockPos pos) throws AssemblyException {
        RopewayContraption contraption = new RopewayContraption();
        if (!contraption.assemble(level, pos)) return null;
        if (contraption.getBlocks().isEmpty()) return null;

        List<BlockPos> grips = new ArrayList<>();
        for (StructureBlockInfo info : contraption.getBlocks().values())
            if (info.state().getBlock() instanceof CableGripBlock) grips.add(info.pos());
        grips.sort(Comparator.comparing(p -> !p.equals(BlockPos.ZERO)));
        List<Vec3> worldClamps = new ArrayList<>();
        List<Vec3> localClamps = new ArrayList<>();
        for (BlockPos local : grips) {
            worldClamps.add(clampPoint(local.offset(pos)));
            localClamps.add(clampPoint(local));
        }
        return new Assembly(contraption, CarrierPlan.of(RopewaySavedData.get(level), worldClamps, localClamps, contraption.horizontalRadius()));
    }

    public static RopewayContraptionEntity spawn(ServerLevel level, BlockPos pos, Assembly assembly) {
        RopewayContraption contraption = assembly.contraption();
        CarrierPlan plan = assembly.plan();
        contraption.startMoving(level);
        contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
        RopewayContraptionEntity entity = RopewayContraptionEntity.create(level, contraption, plan.attachments(), plan.heading(),
                plan.primary().nodes(), plan.secondary() == null ? null : plan.secondary().nodes());
        entity.setPos(pos.getX(), pos.getY(), pos.getZ());
        plan.commit(RopewaySavedData.get(level), entity.getUUID(), false);
        level.addFreshEntity(entity);
        return entity;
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
