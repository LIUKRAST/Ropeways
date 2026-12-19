package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import org.apache.commons.lang3.tuple.Pair;

public class CableFrequencyBehaviour extends LinkBehaviour {
    public CableFrequencyBehaviour(SmartBlockEntity be, Pair<ValueBoxTransform, ValueBoxTransform> slots) {
        super(be, slots);
    }

    public Frequency first() {
        return getNetworkKey().getFirst();
    }

    public Frequency last() {
        return getNetworkKey().getSecond();
    }

    @Override
    public void initialize() {}

    @Override
    public void unload() {}

    @Override
    public boolean isAlive() {
        return false;
    }

    @Override
    public boolean isListening() {
        return false;
    }

    @Override
    public int getTransmittedStrength() {
        return 0;
    }

    @Override
    public void setReceivedStrength(int networkPower) {}
}
