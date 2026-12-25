package net.liukrast.ropeways.network.protocol;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public record RailSyncPayload(UUID id, List<CabinSync> cabins) implements CustomPacketPayload {
    public static final Type<RailSyncPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("rail_sync"));

    public record CabinSync(UUID id, double s, double v) {
        static final StreamCodec<FriendlyByteBuf, CabinSync> STREAM_CODEC = StreamCodec.of(
                (buf, c) -> {
                    UUIDUtil.STREAM_CODEC.encode(buf, c.id);
                    buf.writeDouble(c.s);
                    buf.writeDouble(c.v);
                },
                buf -> new CabinSync(UUIDUtil.STREAM_CODEC.decode(buf), buf.readDouble(), buf.readDouble()));
    }

    public static final StreamCodec<FriendlyByteBuf, RailSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, p.id);
                CabinSync.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, p.cabins);
            },
            buf -> new RailSyncPayload(UUIDUtil.STREAM_CODEC.decode(buf), CabinSync.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf)));

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
