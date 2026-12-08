package net.liukrast.ropeways.network.protocol;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

public record SnowCannonPlacedPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<SnowCannonPlacedPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("snow_cannon_placed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SnowCannonPlacedPayload> STREAM_CODEC = BlockPos.STREAM_CODEC
            .map(SnowCannonPlacedPayload::new, SnowCannonPlacedPayload::pos).cast();

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
