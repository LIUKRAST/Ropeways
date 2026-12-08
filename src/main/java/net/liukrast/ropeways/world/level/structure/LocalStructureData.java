package net.liukrast.ropeways.world.level.structure;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class LocalStructureData {
    public static final String MARKER = "LocalPositions";

    private LocalStructureData() {}

    public static CompoundTag toLocal(BlockEntity blockEntity, CompoundTag tag) {
        List<StructurePositions> parts = parts(blockEntity);
        if (parts.isEmpty()) return tag;
        BlockPos self = blockEntity.getBlockPos();
        Vec3 center = Vec3.atCenterOf(self);
        PositionMapper mapper = new PositionMapper() {
            @Override
            public BlockPos pos(BlockPos pos) {
                return pos.subtract(self);
            }

            @Override
            public Vec3 point(Vec3 point) {
                return point.subtract(center);
            }

            @Override
            public Vec3 direction(Vec3 direction) {
                return direction;
            }
        };
        for (StructurePositions part : parts) part.mapPositions(tag, mapper);
        tag.putBoolean(MARKER, true);
        return tag;
    }

    public static CompoundTag toWorld(BlockEntity blockEntity, CompoundTag tag, Mirror mirror, Rotation rotation) {
        if (!tag.getBoolean(MARKER)) return tag;
        List<StructurePositions> parts = parts(blockEntity);
        if (parts.isEmpty()) return tag;
        CompoundTag copy = tag.copy();
        BlockPos self = blockEntity.getBlockPos();
        Vec3 center = Vec3.atCenterOf(self);
        PositionMapper mapper = new PositionMapper() {
            @Override
            public BlockPos pos(BlockPos pos) {
                Vec3 turned = turn(Vec3.atLowerCornerOf(pos), mirror, rotation);
                return self.offset((int) Math.round(turned.x), (int) Math.round(turned.y), (int) Math.round(turned.z));
            }

            @Override
            public Vec3 point(Vec3 point) {
                return center.add(turn(point, mirror, rotation));
            }

            @Override
            public Vec3 direction(Vec3 direction) {
                return turn(direction, mirror, rotation);
            }
        };
        for (StructurePositions part : parts) part.mapPositions(copy, mapper);
        return copy;
    }

    private static Vec3 turn(Vec3 v, Mirror mirror, Rotation rotation) {
        double x = v.x, z = v.z;
        switch (mirror) {
            case LEFT_RIGHT -> z = -z;
            case FRONT_BACK -> x = -x;
            default -> {}
        }
        return switch (rotation) {
            case COUNTERCLOCKWISE_90 -> new Vec3(z, v.y, -x);
            case CLOCKWISE_90 -> new Vec3(-z, v.y, x);
            case CLOCKWISE_180 -> new Vec3(-x, v.y, -z);
            default -> new Vec3(x, v.y, z);
        };
    }

    private static List<StructurePositions> parts(BlockEntity blockEntity) {
        List<StructurePositions> parts = new ArrayList<>();
        if (blockEntity instanceof StructurePositions own) parts.add(own);
        if (blockEntity instanceof SmartBlockEntity smart)
            smart.getAllBehaviours().forEach(behaviour -> {
                if (behaviour instanceof StructurePositions part) parts.add(part);
            });
        return parts;
    }
}
