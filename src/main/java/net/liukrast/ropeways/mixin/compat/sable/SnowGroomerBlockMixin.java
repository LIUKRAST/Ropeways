package net.liukrast.ropeways.mixin.compat.sable;

import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import net.liukrast.ropeways.world.level.block.SnowGroomerBlock;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SnowGroomerBlock.class)
public abstract class SnowGroomerBlockMixin implements BlockSubLevelCollisionShape {
    @Override
    public VoxelShape getSubLevelCollisionShape(BlockGetter blockGetter, BlockState state) {
        return Shapes.empty();
    }
}
