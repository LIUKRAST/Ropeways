package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelSupportBehaviour;

public class CableSignalPanelSupport extends FactoryPanelSupportBehaviour implements CableSignalLinkBlockEntity.PanelInput {
    public CableSignalPanelSupport(CableSignalLinkBlockEntity be) {
        super(be, be::receiving, () -> be.received() > 0, () -> {});
    }

    @Override
    public int panelPower() {
        Boolean powered = shouldBePoweredTristate();
        return powered == null ? -1 : powered ? 15 : 0;
    }
}
