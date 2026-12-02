package net.liukrast.ropeways.network.protocol;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.block.IronSeatBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record IronSeatSitPayload(int contraptionId, BlockPos seat) implements CustomPacketPayload {
    public static final Type<IronSeatSitPayload> TYPE = new Type<>(Ropeways.CONSTANTS.id("iron_seat_sit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, IronSeatSitPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, IronSeatSitPayload::contraptionId,
            BlockPos.STREAM_CODEC, IronSeatSitPayload::seat,
            IronSeatSitPayload::new);

    private static final double MAX_DISTANCE_SQR = 4 * 4;

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(IronSeatSitPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isSpectator() || player.isPassenger()) return;
        Entity entity = player.level().getEntity(payload.contraptionId);
        if (!(entity instanceof AbstractContraptionEntity carrier)) return;
        Contraption contraption = carrier.getContraption();
        if (contraption == null) return;
        int index = contraption.getSeats().indexOf(payload.seat);
        if (index == -1) return;
        StructureBlockInfo info = contraption.getBlocks().get(payload.seat);
        if (info == null || !(info.state().getBlock() instanceof IronSeatBlock)) return;
        Vec3 seat = carrier.toGlobalVector(Vec3.atCenterOf(payload.seat), 1);
        if (player.position().distanceToSqr(seat) > MAX_DISTANCE_SQR) return;
        for (Entity passenger : carrier.getPassengers())
            if (passenger instanceof Player && payload.seat.equals(contraption.getSeatOf(passenger.getUUID()))) return;
        carrier.addSittingPassenger(player, index);
    }
}
