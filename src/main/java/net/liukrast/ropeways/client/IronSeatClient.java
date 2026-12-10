package net.liukrast.ropeways.client;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.liukrast.ropeways.network.protocol.IronSeatSitPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public final class IronSeatClient {
    private static final int RELEASE_TICKS = 5;
    private static final int REQUEST_COOLDOWN = 10;
    private static final int LEFT_RIDE_COOLDOWN = 40;

    private static boolean armed = true;
    private static long lastCollision = Long.MIN_VALUE / 2;
    private static long lastRequest = Long.MIN_VALUE / 2;
    private static int lastRide = -1;
    private static long lastRideContact = Long.MIN_VALUE / 2;

    private IronSeatClient() {}

    public static void tick() {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        long now = player.level().getGameTime();
        if (player.getVehicle() instanceof AbstractContraptionEntity ride) {
            armed = false;
            lastRide = ride.getId();
            lastRideContact = now;
        } else if (!armed && now - lastCollision > RELEASE_TICKS) armed = true;
    }

    public static void collide(Player player, BlockPos seat, AbstractContraptionEntity contraption) {
        if (player != Minecraft.getInstance().player) return;
        long now = player.level().getGameTime();
        lastCollision = now;
        if (contraption.getId() == lastRide && now - lastRideContact <= LEFT_RIDE_COOLDOWN) {
            lastRideContact = now;
            return;
        }
        if (!armed || player.isPassenger() || player.isShiftKeyDown() || player.isSpectator()) return;
        if (now - lastRequest < REQUEST_COOLDOWN) return;
        lastRequest = now;
        PacketDistributor.sendToServer(new IronSeatSitPayload(contraption.getId(), seat));
    }
}
