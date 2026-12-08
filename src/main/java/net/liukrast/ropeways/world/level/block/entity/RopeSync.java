package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

public final class RopeSync {
    private RopeSync() {}

    public static void update(SmartBlockEntity be) {
        be.setChanged();
        if (!(be.getLevel() instanceof ServerLevel level)) return;
        Packet<ClientGamePacketListener> packet = be.getUpdatePacket();
        if (packet == null) return;
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(be.getBlockPos()), false))
            player.connection.send(packet);
    }
}
