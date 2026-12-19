package net.liukrast.ropeways.mixin.compat.sable;

import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import dev.ryanhcode.sable.api.block.BlockSubLevelCustomCenterOfMass;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CableGripBlock.class)
public abstract class CableGripBlockMixin implements BlockSubLevelCollisionShape, BlockSubLevelCustomCenterOfMass {
    @Unique
    private static final Vector3dc ropeways$CENTER = new Vector3d(0.5, 0.5, 0.5);

    @Override
    public VoxelShape getSubLevelCollisionShape(BlockGetter blockGetter, BlockState state) {
        return Shapes.empty();
    }

    @Override
    public Vector3dc getCenterOfMass(BlockGetter level, BlockState state) {
        return ropeways$CENTER;
    }
}
