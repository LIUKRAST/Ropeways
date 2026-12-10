package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.registry.RopewaysSoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RollerSounds {
    private static final double RANGE = 32;

    private RollerSounds() {}

    public static void play(ServerLevel level, RopeCircuit circuit) {
        if (circuit.carriers().isEmpty() || circuit.speed() == 0 || level.players().isEmpty()) return;
        RopePath path = circuit.path();
        if (!path.isValid()) return;
        List<RopeNode> nodes = circuit.nodes();
        List<Integer> near = new ArrayList<>();
        for (int i = 0; i < nodes.size(); i++) {
            RopeNode node = nodes.get(i);
            if (node.driver() || node.radius() <= 0 || node.sides() > 0) continue;
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(node.center()) > RANGE * RANGE) continue;
                near.add(i);
                break;
            }
        }
        if (near.isEmpty()) return;
        double cycle = path.cycle();
        for (var entry : circuit.carriers().entrySet()) {
            UUID id = entry.getKey();
            if (circuit.isReserved(id)) continue;
            double now = circuit.sOf(entry.getValue()), before = circuit.sOf(entry.getValue(), -1);
            double moved = now - before;
            if (moved > cycle / 2) moved -= cycle;
            if (moved < -cycle / 2) moved += cycle;
            if (moved == 0) continue;
            for (int i : near) {
                double s = path.nodeS(i);
                double ahead = moved > 0 ? frac((s - before) / cycle) * cycle : frac((before - s) / cycle) * cycle;
                if (ahead <= 0 || ahead > Math.abs(moved)) continue;
                Vec3 at = path.point(s);
                float pitch = 0.9f + level.random.nextFloat() * 0.2f;
                level.playSound(null, at.x, at.y, at.z, RopewaysSoundEvents.SHEAVE_ROLLER.get(), SoundSource.BLOCKS, 0.8f, pitch);
            }
        }
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
