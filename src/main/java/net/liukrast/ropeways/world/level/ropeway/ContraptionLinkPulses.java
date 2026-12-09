package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.RopewaysConfig;
import com.simibubi.create.Create;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.createmod.catnip.data.Couple;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.liukrast.ropeways.world.level.block.state.properties.ControlsMode;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class ContraptionLinkPulses {
    private static final Map<Level, List<Pulse>> PULSES = new WeakHashMap<>();
    private static final int HOLD_TICKS = 3;

    private ContraptionLinkPulses() {}

    private static final class Pulse implements IRedstoneLinkable {
        private final AbstractContraptionEntity entity;
        private final BlockPos localPos;
        private BlockPos location;
        private final Couple<Frequency> key;
        private int ticks = RopewaysConfig.controlsPulse();

        private Pulse(AbstractContraptionEntity entity, BlockPos localPos, BlockPos location, Couple<Frequency> key) {
            this.entity = entity;
            this.localPos = localPos;
            this.location = location;
            this.key = key;
        }

        @Override
        public int getTransmittedStrength() {
            return isAlive() ? 15 : 0;
        }

        @Override
        public void setReceivedStrength(int power) {}

        @Override
        public boolean isListening() {
            return false;
        }

        @Override
        public boolean isAlive() {
            return ticks > 0;
        }

        @Override
        public Couple<Frequency> getNetworkKey() {
            return key;
        }

        @Override
        public BlockPos getLocation() {
            return location;
        }
    }

    public static void press(ServerLevel level, AbstractContraptionEntity entity, BlockPos localPos, BlockPos location, @Nullable CompoundTag nbt) {
        signal(level, entity, localPos, location, nbt, RopewaysConfig.controlsPulse());
    }

    public static void hold(ServerLevel level, AbstractContraptionEntity entity, BlockPos localPos, BlockPos location, @Nullable CompoundTag nbt) {
        signal(level, entity, localPos, location, nbt, HOLD_TICKS);
    }

    private static void signal(ServerLevel level, AbstractContraptionEntity entity, BlockPos localPos, BlockPos location, @Nullable CompoundTag nbt, int ticks) {
        Couple<Frequency> key = frequencies(level, nbt);
        List<Pulse> pulses = PULSES.computeIfAbsent(level, l -> new ArrayList<>());
        for (Pulse pulse : pulses) {
            if (pulse.entity == entity && pulse.localPos.equals(localPos) && pulse.key.equals(key)) {
                pulse.ticks = Math.max(pulse.ticks, ticks);
                pulse.location = location;
                return;
            }
        }
        Pulse pulse = new Pulse(entity, localPos, location, key);
        pulse.ticks = ticks;
        pulses.add(pulse);
        Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, pulse);
    }

    public static void tick(ServerLevel level) {
        List<Pulse> pulses = PULSES.get(level);
        if (pulses == null || pulses.isEmpty()) return;
        for (Iterator<Pulse> iterator = pulses.iterator(); iterator.hasNext(); ) {
            Pulse pulse = iterator.next();
            if (--pulse.ticks > 0) continue;
            iterator.remove();
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, pulse);
            release(level, pulse, pulses);
        }
    }

    private static void release(ServerLevel level, Pulse pulse, List<Pulse> remaining) {
        for (Pulse other : remaining)
            if (other.entity == pulse.entity && other.localPos.equals(pulse.localPos)) return;
        AbstractContraptionEntity entity = pulse.entity;
        if (!entity.isAlive() || entity.getContraption() == null) return;
        StructureBlockInfo info = entity.getContraption().getBlocks().get(pulse.localPos);
        if (info == null || !(info.state().getBlock() instanceof CableCarControlsBlock) || !info.state().getValue(CableCarControlsBlock.POWERED)) return;
        if (ControlsMode.of(info.nbt()) == ControlsMode.LEVER) return;
        entity.setBlock(pulse.localPos, new StructureBlockInfo(info.pos(), info.state().setValue(CableCarControlsBlock.POWERED, false), info.nbt()));
        CableCarControlsBlock.playClick(level, BlockPos.containing(entity.toGlobalVector(Vec3.atCenterOf(pulse.localPos), 1)), false, ControlsMode.BUTTON);
    }

    private static Couple<Frequency> frequencies(ServerLevel level, @Nullable CompoundTag nbt) {
        if (nbt == null) return Couple.create(Frequency.EMPTY, Frequency.EMPTY);
        return Couple.create(
                Frequency.of(ItemStack.parseOptional(level.registryAccess(), nbt.getCompound("FrequencyFirst"))),
                Frequency.of(ItemStack.parseOptional(level.registryAccess(), nbt.getCompound("FrequencyLast"))));
    }
}
