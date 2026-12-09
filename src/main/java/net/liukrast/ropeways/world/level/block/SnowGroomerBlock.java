package net.liukrast.ropeways.world.level.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.contraptions.actors.AttachedActorBlock;
import com.simibubi.create.foundation.block.IBE;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class SnowGroomerBlock extends AttachedActorBlock implements IBE<SnowGroomerBlockEntity> {
    public static final MapCodec<SnowGroomerBlock> CODEC = simpleCodec(SnowGroomerBlock::new);

    public SnowGroomerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public boolean canSurvive(@NotNull BlockState state, @NotNull LevelReader level, @NotNull BlockPos pos) {
        return true;
    }

    @Override
    public Class<SnowGroomerBlockEntity> getBlockEntityClass() {
        return SnowGroomerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SnowGroomerBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.SNOW_GROOMER.get();
    }
}
