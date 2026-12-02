package net.liukrast.ropeways.world.level.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;

public class BullwheelStructuralBlock extends DirectionalBlock implements IWrenchable {
    public static final MapCodec<BullwheelStructuralBlock> CODEC = simpleCodec(BullwheelStructuralBlock::new);

    public BullwheelStructuralBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACING));
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public @NotNull PushReaction getPistonPushReaction(@NotNull BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return RopeConnectionHandler.wrench(context);
    }

    @Override
    public @NotNull ItemStack getCloneItemStack(@NotNull BlockState state, @NotNull HitResult target, @NotNull LevelReader level, @NotNull BlockPos pos, @NotNull Player player) {
        BlockPos master = getMaster(level, pos, state);
        return level.getBlockState(master).getCloneItemStack(target, level, pos, player);
    }

    @Override
    protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (!stillValid(level, pos, state, false)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return level.getBlockState(getMaster(level, pos, state)).useItemOn(stack, level, player, hand, hit);
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        if (stillValid(level, pos, state, false)) level.destroyBlock(getMaster(level, pos, state), true);
    }

    @Override
    public @NotNull BlockState playerWillDestroy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull Player player) {
        if (stillValid(level, pos, state, false)) {
            BlockPos master = getMaster(level, pos, state);
            level.destroyBlockProgress(master.hashCode(), master, -1);
            if (!level.isClientSide() && player.isCreative()) level.destroyBlock(master, false);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction, @NotNull BlockState neighborState, @NotNull LevelAccessor level, @NotNull BlockPos pos, @NotNull BlockPos neighborPos) {
        if (!stillValid(level, pos, state, false) && level instanceof Level l && !l.isClientSide
                && !l.getBlockTicks().hasScheduledTick(pos, this))
            l.scheduleTick(pos, this, 1);
        return state;
    }

    @Override
    protected void tick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        if (!stillValid(level, pos, state, false)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    public static BlockPos getMaster(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos target = pos.relative(state.getValue(FACING));
        BlockState targetState = level.getBlockState(target);
        if (targetState.getBlock() instanceof BullwheelStructuralBlock) return getMaster(level, target, targetState);
        return target;
    }

    public boolean stillValid(BlockGetter level, BlockPos pos, BlockState state, boolean directlyAdjacent) {
        if (!state.is(this)) return false;
        Direction direction = state.getValue(FACING);
        BlockPos target = pos.relative(direction);
        BlockState targetState = level.getBlockState(target);
        if (!directlyAdjacent && stillValid(level, target, targetState, true)) return true;
        return targetState.getBlock() instanceof BullwheelBlock
                && targetState.getValue(BullwheelBlock.AXIS) != direction.getAxis();
    }

    @Override
    protected @NotNull MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }
}
