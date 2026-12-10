package net.liukrast.ropeways.client;

import net.liukrast.ropeways.registry.RopewaysSoundEvents;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

public final class RopewayAmbience {
    private static final double CABLE_RANGE = 24;
    private static final float RIDING_VOLUME = 0.25f;
    private static final float MIN_ROPE_SPEED = 0.01f;

    private static final Map<BlockPos, BullwheelSound> BULLWHEELS = new HashMap<>();
    private static CableSound cable;
    private static float cableTarget;
    private static float cablePitch = 1;

    private RopewayAmbience() {}

    public static void bullwheel(BullwheelBlockEntity be) {
        if (be.getLevel() != Minecraft.getInstance().level || Math.abs(be.getSpeed()) < 1e-3f) return;
        BullwheelSound sound = BULLWHEELS.get(be.getBlockPos());
        var manager = Minecraft.getInstance().getSoundManager();
        if (sound != null && !sound.isStopped() && manager.isActive(sound)) return;
        if (sound != null) manager.stop(sound);
        sound = new BullwheelSound(be.getBlockPos());
        BULLWHEELS.put(be.getBlockPos(), sound);
        manager.play(sound);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        ClientLevel level = mc.level;
        BULLWHEELS.values().removeIf(SoundInstanceState::done);
        if (player == null || level == null || mc.isPaused()) {
            cableTarget = 0;
            return;
        }
        float target = 0, speed = 0;
        for (ClientRopeways.ClientCircuit circuit : ClientRopeways.circuits()) {
            float v = Math.abs(circuit.speed());
            if (v < MIN_ROPE_SPEED) continue;
            for (BlockPos pos : circuit.nodes()) {
                double d2 = player.distanceToSqr(Vec3.atCenterOf(pos));
                if (d2 > CABLE_RANGE * CABLE_RANGE) continue;
                if (!(level.getBlockEntity(pos) instanceof SheaveBlockEntity)) continue;
                float near = (float) (1 - Math.sqrt(d2) / CABLE_RANGE);
                near *= near;
                if (near > target) {
                    target = near;
                    speed = v;
                }
            }
        }
        if (player.getVehicle() instanceof RopewayContraptionEntity ride && moving(ride) && target < RIDING_VOLUME) {
            target = RIDING_VOLUME;
            speed = Math.max(speed, 0.2f);
        }
        cableTarget = target;
        if (target > 0) cablePitch = 0.85f + 0.3f * Mth.clamp(speed, 0, 1);
        var manager = mc.getSoundManager();
        if (target > 0 && (cable == null || cable.isStopped() || !manager.isActive(cable))) {
            if (cable != null) manager.stop(cable);
            cable = new CableSound();
            manager.play(cable);
        }
    }

    private static boolean moving(RopewayContraptionEntity ride) {
        if (ride.getRopeAttachments().isEmpty()) return false;
        ClientRopeways.ClientCircuit circuit = ClientRopeways.circuit(ride.getRopeAttachments().getFirst().circuit());
        return circuit != null && Math.abs(circuit.speed()) >= MIN_ROPE_SPEED;
    }

    private interface SoundInstanceState {
        boolean done();
    }

    private static final class BullwheelSound extends AbstractTickableSoundInstance implements SoundInstanceState {
        private final BlockPos pos;
        private float fade;

        BullwheelSound(BlockPos pos) {
            super(RopewaysSoundEvents.BULLWHEEL_LOOP.get(), SoundSource.BLOCKS, RandomSource.create());
            this.pos = pos;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01f;
            this.x = pos.getX() + 0.5;
            this.y = pos.getY() + 0.5;
            this.z = pos.getZ() + 0.5;
        }

        @Override
        public void tick() {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null || !(level.getBlockEntity(pos) instanceof BullwheelBlockEntity be) || be.isRemoved()) {
                stop();
                return;
            }
            float rpm = Math.abs(be.getSpeed());
            fade = Mth.clamp(fade + (rpm < 1e-3f ? -0.1f : 0.1f), 0, 1);
            if (fade <= 0) {
                stop();
                return;
            }
            volume = Math.max(0.01f, 0.7f * fade);
            pitch = 0.7f + 0.6f * Mth.clamp(rpm / 128f, 0, 1);
        }

        @Override
        public boolean done() {
            return isStopped();
        }
    }

    private static final class CableSound extends AbstractTickableSoundInstance {
        CableSound() {
            super(RopewaysSoundEvents.CABLE_LOOP.get(), SoundSource.AMBIENT, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 0.01f;
            this.pitch = cablePitch;
        }

        @Override
        public void tick() {
            volume += (cableTarget - volume) * 0.1f;
            pitch += (cablePitch - pitch) * 0.1f;
            if (cableTarget <= 0 && volume < 0.01f) {
                stop();
                return;
            }
            volume = Math.max(volume, 0.01f);
        }
    }
}
