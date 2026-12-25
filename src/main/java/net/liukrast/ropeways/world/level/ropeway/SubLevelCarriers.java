package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.content.contraptions.AssemblyException;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.Collection;
import java.util.UUID;

public final class SubLevelCarriers {
    public interface Backend {
        boolean isInSubLevel(Level level, BlockPos pos);

        boolean disassemble(ServerLevel level, BlockPos pos, @Nullable Player player);

        void attach(ServerLevel level, BlockPos grip) throws AssemblyException;

        UUID assemble(ServerLevel level, BlockPos anchor, Collection<BlockPos> blocks, CarrierPlan plan);

        @Nullable
        Quaternionf orientation(Level level, BlockPos pos, float partialTicks);

        boolean canTransfer(ServerLevel level, UUID carrier);

        void transfer(ServerLevel level, UUID carrier, UUID line, double u);

        Vec3 toWorld(Level level, Vec3 point);

        @Nullable
        UUID carrierCircuit(Level level, BlockPos pos);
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
}
