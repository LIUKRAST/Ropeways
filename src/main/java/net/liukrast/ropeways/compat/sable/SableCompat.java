package net.liukrast.ropeways.compat.sable;

import dev.ryanhcode.sable.platform.SableEventPlatform;
import net.liukrast.compat.Compat;
import net.liukrast.ropeways.world.level.ropeway.SubLevelCarriers;
import net.neoforged.neoforge.common.NeoForge;

@Compat("sable")
public class SableCompat {
    public SableCompat() {
        SubLevelCarriers.register(SableCarriers.BACKEND);
        SableEventPlatform.INSTANCE.onSubLevelContainerReady(SableCarriers::onContainerReady);
        SableEventPlatform.INSTANCE.onPhysicsTick(SableCarriers::physicsTick);
        NeoForge.EVENT_BUS.addListener(SableCarriers::onLevelUnload);
    }
}
