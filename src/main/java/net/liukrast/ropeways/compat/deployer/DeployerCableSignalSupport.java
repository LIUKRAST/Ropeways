package net.liukrast.ropeways.compat.deployer;

import net.liukrast.deployer.lib.logistics.board.connection.AbstractPanelSupportBehaviour;
import net.liukrast.deployer.lib.logistics.board.connection.PanelConnectionBuilder;
import net.liukrast.deployer.lib.registry.DeployerPanelConnections;
import net.liukrast.ropeways.world.level.block.entity.CableSignalLinkBlockEntity;
import net.minecraft.util.Mth;

import java.util.List;

public class DeployerCableSignalSupport extends AbstractPanelSupportBehaviour implements CableSignalLinkBlockEntity.PanelInput {
    public DeployerCableSignalSupport(CableSignalLinkBlockEntity be) {
        super(be, be::receiving, () -> {});
    }

    private CableSignalLinkBlockEntity link() {
        return (CableSignalLinkBlockEntity) blockEntity;
    }

    @Override
    public void addConnections(PanelConnectionBuilder builder) {
        builder.registerInput(DeployerPanelConnections.REDSTONE)
                .registerInput(DeployerPanelConnections.NUMBERS)
                .registerOutput(DeployerPanelConnections.REDSTONE, () -> link().received() > 0)
                .registerOutput(DeployerPanelConnections.NUMBERS, () -> (float) link().received());
    }

    @Override
    public int panelPower() {
        List<Boolean> redstone = getAllValues(DeployerPanelConnections.REDSTONE.get());
        List<Float> numbers = getAllValues(DeployerPanelConnections.NUMBERS.get());
        if (redstone == null || numbers == null) return -1;
        int power = redstone.contains(true) ? 15 : 0;
        for (Float number : numbers)
            if (number != null) power = Math.max(power, Mth.clamp(Math.round(number), 0, 15));
        return power;
    }
}
