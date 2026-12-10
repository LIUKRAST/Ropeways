package net.liukrast.ropeways.world.level.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.contraptions.actors.AttachedActorBlock;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;

import java.util.function.Predicate;

public class SnowGroomerBlock extends AttachedActorBlock implements IBE<SnowGroomerBlockEntity> {
    public static final MapCodec<SnowGroomerBlock> CODEC = simpleCodec(SnowGroomerBlock::new);
    private static final int PLACEMENT_HELPER = PlacementHelpers.register(new PlacementHelper());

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
    protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        IPlacementHelper helper = PlacementHelpers.get(PLACEMENT_HELPER);
        if (player.isShiftKeyDown() || !helper.matchesItem(stack) || !(stack.getItem() instanceof BlockItem item))
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        PlacementOffset offset = helper.getOffset(player, level, state, pos, hit);
        if (!offset.isSuccessful()) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        ItemInteractionResult result = offset.placeInWorld(level, item, player, hand, hit);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SnowGroomerBlockEntity source
                && level.getBlockEntity(offset.getBlockPos()) instanceof SnowGroomerBlockEntity placed)
            placed.setBladeHeight(source.getBladeHeight());
        return result;
    }

    @Override
    public Class<SnowGroomerBlockEntity> getBlockEntityClass() {
        return SnowGroomerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SnowGroomerBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.SNOW_GROOMER.get();
    }

    private static class PlacementHelper implements IPlacementHelper {
        private static final int ROW = 16;

        @Override
        public @NotNull Predicate<ItemStack> getItemPredicate() {
            return stack -> stack.is(RopewaysBlocks.SNOW_GROOMER.get().asItem());
        }

        @Override
        public @NotNull Predicate<BlockState> getStatePredicate() {
            return state -> state.getBlock() instanceof SnowGroomerBlock;
        }

        @Override
        public @NotNull PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult ray) {
            Direction facing = state.getValue(FACING);
            for (Direction side : IPlacementHelper.orderedByDistanceExceptAxis(pos, ray.getLocation(), facing.getAxis(), Direction.Axis.Y)) {
                BlockPos next = pos.relative(side);
                for (int i = 0; i < ROW; i++) {
                    BlockState there = level.getBlockState(next);
                    if (!(there.getBlock() instanceof SnowGroomerBlock) || there.getValue(FACING) != facing) break;
                    next = next.relative(side);
                }
                if (level.getBlockState(next).canBeReplaced())
                    return PlacementOffset.success(next, placed -> placed.setValue(FACING, facing));
            }
            return PlacementOffset.fail();
        }
    }
}
