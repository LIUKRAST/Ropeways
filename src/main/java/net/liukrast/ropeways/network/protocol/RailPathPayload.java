package net.liukrast.ropeways.network.protocol;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public record RailPathPayload(UUID id, List<BlockPos> nodes, List<Double> nodeS, List<Vec3> points) implements CustomPacketPayload {
    public static final Type<RailPathPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("rail_path"));

    private static final StreamCodec<FriendlyByteBuf, Vec3> POINT_CODEC = StreamCodec.of(FriendlyByteBuf::writeVec3, FriendlyByteBuf::readVec3);

    public static final StreamCodec<FriendlyByteBuf, RailPathPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, p.id);
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, p.nodes);
                ByteBufCodecs.DOUBLE.apply(ByteBufCodecs.list()).encode(buf, p.nodeS);
                POINT_CODEC.apply(ByteBufCodecs.list()).encode(buf, p.points);
            },
            buf -> new RailPathPayload(UUIDUtil.STREAM_CODEC.decode(buf), BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    ByteBufCodecs.DOUBLE.apply(ByteBufCodecs.list()).decode(buf), POINT_CODEC.apply(ByteBufCodecs.list()).decode(buf)));

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
