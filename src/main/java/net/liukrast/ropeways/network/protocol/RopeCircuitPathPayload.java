package net.liukrast.ropeways.network.protocol;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public record RopeCircuitPathPayload(UUID id, List<RopeNode> nodes, int ropeSize) implements CustomPacketPayload {
    public static final Type<RopeCircuitPathPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("circuit_path"));

    private static final StreamCodec<FriendlyByteBuf, RopeNode> NODE_CODEC = StreamCodec.of(
            (buf, node) -> {
                buf.writeBlockPos(node.pos());
                buf.writeVec3(node.center());
                buf.writeVec3(node.axis());
                buf.writeDouble(node.radius());
                buf.writeFloat(node.speedFactor());
                buf.writeBoolean(node.driver());
                buf.writeVarInt(node.sides());
                buf.writeDouble(node.cornerRadius());
                buf.writeBoolean(node.virtual());
                buf.writeByte(node.side() == null ? -1 : node.side().get3DDataValue());
                buf.writeByte(node.slack());
            },
            buf -> new RopeNode(buf.readBlockPos(), buf.readVec3(), buf.readVec3(), buf.readDouble(), buf.readFloat(), buf.readBoolean(),
                    buf.readVarInt(), buf.readDouble(), buf.readBoolean(), side(buf.readByte()), buf.readByte()));

    public static final StreamCodec<FriendlyByteBuf, RopeCircuitPathPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, p.id);
                NODE_CODEC.apply(ByteBufCodecs.list()).encode(buf, p.nodes);
                buf.writeVarInt(p.ropeSize);
            },
            buf -> new RopeCircuitPathPayload(UUIDUtil.STREAM_CODEC.decode(buf), NODE_CODEC.apply(ByteBufCodecs.list()).decode(buf), buf.readVarInt()));

    private static Direction side(byte value) {
        return value < 0 ? null : Direction.from3DDataValue(value);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
