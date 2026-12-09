package net.liukrast.ropeways.compat.sable;

import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity.Attachment;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

final class SubLevelCarrier {
    final UUID id;
    final List<Attachment> attachments;
    float initialHeading;
    float yaw;
    @Nullable List<RopeNode> nodes;
    @Nullable GenericConstraintHandle handle;
    @Nullable Boolean forceLoaded;
    double swingAngle = Double.NaN;
    double swingDamping = Double.NaN;
    double swingStiffness = Double.NaN;

    SubLevelCarrier(UUID id, List<Attachment> attachments, float initialHeading, float yaw) {
        this.id = id;
        this.attachments = List.copyOf(attachments);
        this.initialHeading = initialHeading;
        this.yaw = yaw;
    }

    Vec3 localClamp() {
        Vec3 sum = Vec3.ZERO;
        for (Attachment attachment : attachments) sum = sum.add(attachment.clamp());
        return sum.scale(1d / attachments.size());
    }

    Set<ConstraintJointAxis> swingAxes() {
        if (attachments.size() < 2) return EnumSet.of(ConstraintJointAxis.ANGULAR_X, ConstraintJointAxis.ANGULAR_Z);
        Vec3 span = attachments.get(1).clamp().subtract(attachments.getFirst().clamp());
        return EnumSet.of(Math.abs(span.x) >= Math.abs(span.z) ? ConstraintJointAxis.ANGULAR_X : ConstraintJointAxis.ANGULAR_Z);
    }

    void dropHandle() {
        if (handle != null && handle.isValid()) handle.remove();
        handle = null;
    }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (Attachment attachment : attachments) list.add(attachment.write());
        tag.put("Attachments", list);
        tag.putFloat("InitialHeading", initialHeading);
        return tag;
    }

    @Nullable
    static SubLevelCarrier read(UUID id, CompoundTag tag) {
        List<Attachment> attachments = new ArrayList<>();
        for (Tag t : tag.getList("Attachments", Tag.TAG_COMPOUND)) attachments.add(Attachment.read((CompoundTag) t));
        if (attachments.isEmpty()) return null;
        return new SubLevelCarrier(id, attachments, tag.getFloat("InitialHeading"), 0);
    }
}
