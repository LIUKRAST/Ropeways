package net.liukrast.ropeways.network.protocol;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public record RopeCircuitSyncPayload(UUID id, List<BlockPos> nodes, double phase, double phaseDelta, double travel,
                                     float speed, long gameTime) implements CustomPacketPayload {
    public static final Type<RopeCircuitSyncPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("circuit_sync"));

    public static final StreamCodec<FriendlyByteBuf, RopeCircuitSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, p.id);
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, p.nodes);
                buf.writeDouble(p.phase);
                buf.writeDouble(p.phaseDelta);
                buf.writeDouble(p.travel);
                buf.writeFloat(p.speed);
                buf.writeLong(p.gameTime);
            },
            buf -> new RopeCircuitSyncPayload(
                    UUIDUtil.STREAM_CODEC.decode(buf),
                    BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readLong())
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
