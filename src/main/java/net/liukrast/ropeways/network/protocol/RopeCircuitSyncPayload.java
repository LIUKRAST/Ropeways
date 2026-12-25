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
                                     float speed, boolean jammed, long gameTime, double odometer, double glideStart, double glideLength,
                                     List<CarrierSync> carriers) implements CustomPacketPayload {
    public static final Type<RopeCircuitSyncPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("circuit_sync"));

    public record CarrierSync(UUID id, double from, double shift, double slip, boolean reserved) {
        static final StreamCodec<FriendlyByteBuf, CarrierSync> STREAM_CODEC = StreamCodec.of(
                (buf, c) -> {
                    UUIDUtil.STREAM_CODEC.encode(buf, c.id);
                    buf.writeDouble(c.from);
                    buf.writeDouble(c.shift);
                    buf.writeDouble(c.slip);
                    buf.writeBoolean(c.reserved);
                },
                buf -> new CarrierSync(UUIDUtil.STREAM_CODEC.decode(buf), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readBoolean()));
    }

    public static final StreamCodec<FriendlyByteBuf, RopeCircuitSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, p.id);
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, p.nodes);
                buf.writeDouble(p.phase);
                buf.writeDouble(p.phaseDelta);
                buf.writeDouble(p.travel);
                buf.writeFloat(p.speed);
                buf.writeBoolean(p.jammed);
                buf.writeLong(p.gameTime);
                buf.writeDouble(p.odometer);
                buf.writeDouble(p.glideStart);
                buf.writeDouble(p.glideLength);
                CarrierSync.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, p.carriers);
            },
            buf -> new RopeCircuitSyncPayload(
                    UUIDUtil.STREAM_CODEC.decode(buf),
                    BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readBoolean(), buf.readLong(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    CarrierSync.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf))
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
