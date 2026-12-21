package net.liukrast.ropeways.compat.deployer;

import net.liukrast.compat.Compat;
import net.liukrast.ropeways.world.level.block.entity.CableSignalLinkBlockEntity;

@Compat("deployer")
public class DeployerCompat {
    public DeployerCompat() {
        CableSignalLinkBlockEntity.panelSupport(DeployerCableSignalSupport::new);
    }
}
