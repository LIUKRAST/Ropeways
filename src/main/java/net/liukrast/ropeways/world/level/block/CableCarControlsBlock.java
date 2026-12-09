package net.liukrast.ropeways.world.level.block;

import net.liukrast.ropeways.RopewaysConfig;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllShapes;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.entity.CableCarControlsBlockEntity;
import net.liukrast.ropeways.world.level.block.state.properties.ControlsMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;


public class CableCarControlsBlock extends HorizontalDirectionalBlock implements IBE<CableCarControlsBlockEntity>, IWrenchable {
    public static final MapCodec<CableCarControlsBlock> CODEC = simpleCodec(CableCarControlsBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public CableCarControlsBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACING, POWERED));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected @NotNull VoxelShape getShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return AllShapes.CONTRAPTION_CONTROLS.get(state.getValue(FACING));
    }

    @Override
    protected @NotNull VoxelShape getCollisionShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return AllShapes.CONTRAPTION_CONTROLS_COLLISION.get(state.getValue(FACING));
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hit) {
        ControlsMode mode = mode(level, pos);
        boolean powered = state.getValue(POWERED);
        if (mode == ControlsMode.BUTTON && powered) return InteractionResult.sidedSuccess(level.isClientSide);
        if (!level.isClientSide) {
            setPowered(level, pos, state, !powered);
            playClick(level, pos, !powered, mode);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private ControlsMode mode(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CableCarControlsBlockEntity be ? be.mode() : ControlsMode.BUTTON;
    }

    @Override
    protected void onPlace(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            updateNeighbours(level, pos, state);
            if (state.getValue(POWERED)) level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        if (!state.getValue(POWERED)) return;
        if (mode(level, pos) == ControlsMode.LEVER) {
            withBlockEntityDo(level, pos, CableCarControlsBlockEntity::signalChanged);
            return;
        }
        if (level.getGameTime() < releaseTime(level, pos)) {
            level.scheduleTick(pos, this, (int) (releaseTime(level, pos) - level.getGameTime()));
            return;
        }
        setPowered(level, pos, state, false);
        playClick(level, pos, false, ControlsMode.BUTTON);
    }

    private long releaseTime(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CableCarControlsBlockEntity be ? be.releaseTime() : 0;
    }

    public void modeChanged(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(this) && state.getValue(POWERED) && mode(level, pos) == ControlsMode.BUTTON) {
            withBlockEntityDo(level, pos, be -> be.setReleaseTime(level.getGameTime() + RopewaysConfig.controlsPulse()));
            level.scheduleTick(pos, this, RopewaysConfig.controlsPulse());
        }
    }

    private void setPowered(Level level, BlockPos pos, BlockState state, boolean powered) {
        BlockState next = state.setValue(POWERED, powered);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        updateNeighbours(level, pos, next);
        if (powered && mode(level, pos) == ControlsMode.BUTTON) {
            withBlockEntityDo(level, pos, be -> be.setReleaseTime(level.getGameTime() + RopewaysConfig.controlsPulse()));
            level.scheduleTick(pos, this, RopewaysConfig.controlsPulse());
        }
        withBlockEntityDo(level, pos, CableCarControlsBlockEntity::signalChanged);
    }

    private void updateNeighbours(Level level, BlockPos pos, BlockState state) {
        level.updateNeighborsAt(pos, this);
        level.updateNeighborsAt(pos.relative(state.getValue(FACING).getOpposite()), this);
    }

    @Override
    protected boolean isSignalSource(@NotNull BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull Direction direction) {
        return state.getValue(POWERED) && state.getValue(FACING) == direction ? 15 : 0;
    }

    public static void playClick(Level level, BlockPos pos, boolean on, ControlsMode mode) {
        if (mode == ControlsMode.LEVER)
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, on ? 0.6f : 0.5f);
        else
            level.playSound(null, pos, on ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.3f, on ? 0.6f : 0.5f);
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        boolean replaced = !state.is(newState.getBlock());
        IBE.onRemove(state, level, pos, newState);
        if (replaced && !movedByPiston && state.getValue(POWERED)) updateNeighbours(level, pos, state);
    }

    @Override
    public Class<CableCarControlsBlockEntity> getBlockEntityClass() {
        return CableCarControlsBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CableCarControlsBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.CABLE_CAR_CONTROLS.get();
    }

    @Override
    protected @NotNull MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }
}
