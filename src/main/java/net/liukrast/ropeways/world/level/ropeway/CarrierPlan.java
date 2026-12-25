package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.content.contraptions.AssemblyException;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity.Attachment;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public record CarrierPlan(List<Attachment> attachments, RopeCircuit primary, @Nullable RopeCircuit secondary, double heading, double radius) {

    public static CarrierPlan of(RopewaySavedData data, List<Vec3> worldClamps, List<Vec3> localClamps, double radius) throws AssemblyException {
        if (worldClamps.size() > 2) throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.too_many_grips"));
        if (worldClamps.isEmpty()) throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.no_rope"));

        List<Attachment> attachments = new ArrayList<>();
        Set<UUID> used = new HashSet<>();
        Vec3 heading = null;
        for (int i = 0; i < worldClamps.size(); i++) {
            RopewaySavedData.RopeHit hit = data.findRope(worldClamps.get(i), RopewaysConfig.gripReach(), used);
            if (hit == null) throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.no_rope"));
            used.add(hit.circuit().id());
            attachments.add(new Attachment(hit.circuit().id(), hit.circuit().uAt(hit.s()), localClamps.get(i)));
            if (heading == null) heading = hit.circuit().path().heading(hit.s());
        }

        RopeCircuit primary = data.circuit(attachments.getFirst().circuit());
        RopeCircuit secondary = attachments.size() > 1 ? data.circuit(attachments.get(1).circuit()) : null;
        if (primary == null) throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.no_rope"));
        if (secondary != null) {
            double a = primary.path().cycle(), b = secondary.path().cycle();
            if (Math.abs(a - b) / Math.max(a, b) > RopewaysConfig.doubleCableMismatch())
                throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.ropes_not_parallel"));
            if (secondary.linkedTo() != null && !secondary.linkedTo().equals(primary.id())
                    || primary.linkedTo() != null)
                throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.ropes_not_parallel"));
            for (UUID other : secondary.carriers().keySet())
                if (primary.carrier(other) == null)
                    throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.ropes_not_parallel"));
        } else if (primary.linkedTo() != null) {
            throw new AssemblyException(Ropeways.CONSTANTS.translatable("assembly.second_rope"));
        }

        for (int i = 0; i < attachments.size(); i++) {
            RopeCircuit circuit = i == 0 ? primary : secondary;
            Component error = circuit.checkPlacement(attachments.get(i).u(), radius);
            if (error != null) throw new AssemblyException(error);
        }

        return new CarrierPlan(List.copyOf(attachments), primary, secondary,
                heading == null ? 0 : RopewayContraptionEntity.headingDegrees(heading), radius);
    }

    public void commit(RopewaySavedData data, UUID carrier, boolean subLevel) {
        for (int i = 0; i < attachments.size(); i++) {
            RopeCircuit circuit = i == 0 ? primary : secondary;
            circuit.addCarrier(carrier, attachments.get(i).u(), radius);
            if (subLevel) circuit.markSubLevel(carrier);
        }
        if (secondary != null) secondary.setLinkedTo(primary.id());
        data.spreadEvenly(primary);
    }

    public static void release(RopewaySavedData data, UUID carrier, List<Attachment> attachments) {
        TransferRail rail = attachments.isEmpty() ? null : data.rail(attachments.getFirst().circuit());
        if (rail != null) {
            rail.removeCabin(data, carrier);
            return;
        }
        for (Attachment attachment : attachments) {
            RopeCircuit circuit = data.circuit(attachment.circuit());
            if (circuit != null) circuit.removeCarrier(carrier);
        }
        RopeCircuit primary = attachments.isEmpty() ? null : data.circuit(attachments.getFirst().circuit());
        if (primary != null) data.spreadEvenly(primary);
        data.setDirty();
    }
}
