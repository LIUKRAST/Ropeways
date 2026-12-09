package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.content.contraptions.AssemblyException;
import net.liukrast.ropeways.RopewaysConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;

public final class SubLevelCarriers {
    public interface Backend {
        boolean isInSubLevel(Level level, BlockPos pos);

        boolean detach(ServerLevel level, BlockPos pos);

        void attach(ServerLevel level, BlockPos grip) throws AssemblyException;

        UUID assemble(ServerLevel level, BlockPos anchor, Collection<BlockPos> blocks, CarrierPlan plan);
    }

    @Nullable private static Backend backend;

    private SubLevelCarriers() {}

    public static void register(Backend backend) {
        SubLevelCarriers.backend = backend;
    }

    @Nullable
    public static Backend backend() {
        return backend;
    }

    @Nullable
    public static Backend active() {
        return backend != null && RopewaysConfig.subLevelCarriers() ? backend : null;
    }
}
