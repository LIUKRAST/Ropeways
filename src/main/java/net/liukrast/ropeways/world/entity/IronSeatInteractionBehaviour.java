package net.liukrast.ropeways.world.entity;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.actors.seat.SeatInteractionBehaviour;
import net.liukrast.ropeways.client.IronSeatClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Like Create's seats, but players are picked up too. Contraption collisions of players are only computed by their
 * own client, so the client asks the server to seat it ({@link net.liukrast.ropeways.network.protocol.IronSeatSitPayload}).
 */
public class IronSeatInteractionBehaviour extends SeatInteractionBehaviour {
    @Override
    public void handleEntityCollision(Entity entity, BlockPos localPos, AbstractContraptionEntity contraptionEntity) {
        if (entity instanceof Player player) {
            if (player.level().isClientSide) IronSeatClient.collide(player, localPos, contraptionEntity);
            return;
        }
        super.handleEntityCollision(entity, localPos, contraptionEntity);
    }
}
