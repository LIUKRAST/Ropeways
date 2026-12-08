package net.liukrast.ropeways.network.protocol;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonTurretBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record SnowCannonTargetPayload(BlockPos cannon, BlockPos target) implements CustomPacketPayload {
    public static final Type<SnowCannonTargetPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("snow_cannon_target"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SnowCannonTargetPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SnowCannonTargetPayload::cannon,
            BlockPos.STREAM_CODEC, SnowCannonTargetPayload::target,
            SnowCannonTargetPayload::new);

    private static final double MAX_DISTANCE_SQR = 8 * 8;

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SnowCannonTargetPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) return;
        if (!player.level().isLoaded(payload.cannon)) return;
        if (player.position().distanceToSqr(Vec3.atCenterOf(payload.cannon)) > MAX_DISTANCE_SQR) return;
        if (!SnowCannonTurretBlockEntity.inRange(payload.cannon, payload.target)) return;
        if (player.level().getBlockEntity(payload.cannon) instanceof SnowCannonTurretBlockEntity cannon)
            cannon.setTarget(payload.target);
    }
}
