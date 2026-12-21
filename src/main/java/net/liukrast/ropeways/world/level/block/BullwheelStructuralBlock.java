package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.liukrast.blocknet.api.BlockNetBlock;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class BullwheelStructuralBlock extends DirectionalBlock implements IWrenchable, IProxyHoveringInformation, BlockNetBlock {
    @Override
    public BlockPos getSettingsPos(LevelReader level, BlockPos pos, BlockState state) {
        return getMaster(level, pos, state);
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        return getMaster(level, pos, state);
    }

    public static final MapCodec<BullwheelStructuralBlock> CODEC = simpleCodec(BullwheelStructuralBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;

    public BullwheelStructuralBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(AXIS, Direction.Axis.Y));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACING, AXIS));
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return BullwheelBlock.shape(state.getValue(AXIS));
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
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        InteractionResult result = RopeConnectionHandler.sneakWrench(context);
        if (result != InteractionResult.PASS) return result;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context.getPlayer() != null && stillValid(level, pos, state, false)) {
            BlockPos master = getMaster(level, pos, state);
            BlockState masterState = level.getBlockState(master);
            if (masterState.getBlock() instanceof IWrenchable wrenchable)
                return wrenchable.onSneakWrenched(masterState, new UseOnContext(context.getPlayer(), context.getHand(),
                        new BlockHitResult(context.getClickLocation(), context.getClickedFace(), master, context.isInside())));
        }
        return IWrenchable.super.onSneakWrenched(state, context);
    }

    @Override
    public @NotNull ItemStack getCloneItemStack(@NotNull BlockState state, @NotNull HitResult target, @NotNull LevelReader level, @NotNull BlockPos pos, @NotNull Player player) {
        BlockPos master = getMaster(level, pos, state);
        return level.getBlockState(master).getCloneItemStack(target, level, pos, player);
    }

    @Override
    protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (!stillValid(level, pos, state, false)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        BlockPos master = getMaster(level, pos, state);
        return level.getBlockState(master).useItemOn(stack, level, player, hand, hit.withPosition(master));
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

    @Override
    public boolean addLandingEffects(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull BlockState sameState, @NotNull LivingEntity entity, int numberOfParticles) {
        if (!stillValid(level, pos, state, false)) return false;
        BlockState master = level.getBlockState(getMaster(level, pos, state));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, master), entity.getX(), entity.getY(), entity.getZ(),
                numberOfParticles, 0, 0, 0, 0.15);
        return true;
    }

    @Override
    public boolean addRunningEffects(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Entity entity) {
        if (!stillValid(level, pos, state, false)) return false;
        BlockState master = level.getBlockState(getMaster(level, pos, state));
        Vec3 motion = entity.getDeltaMovement();
        double width = entity.getBbWidth();
        level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, master),
                entity.getX() + (level.random.nextDouble() - 0.5) * width, entity.getY() + 0.1,
                entity.getZ() + (level.random.nextDouble() - 0.5) * width, motion.x * -4, 1.5, motion.z * -4);
        return true;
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
        Direction.Axis axis = state.getValue(AXIS);
        if (direction.getAxis() == axis) return false;
        BlockPos target = pos.relative(direction);
        BlockState targetState = level.getBlockState(target);
        if (!directlyAdjacent && targetState.is(this) && targetState.getValue(AXIS) == axis
                && stillValid(level, target, targetState, true)) return true;
        return targetState.getBlock() instanceof BullwheelBlock
                && targetState.getValue(BullwheelBlock.AXIS) == axis;
    }

    @Override
    protected @NotNull MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }
}
