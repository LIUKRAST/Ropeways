package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.block.WrenchableDirectionalBlock;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.entity.CableSignalLinkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public class CableSignalLinkBlock extends WrenchableDirectionalBlock implements IBE<CableSignalLinkBlockEntity> {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty RECEIVER = BooleanProperty.create("receiver");
    private static final double[][] BOXES = {{1, 0, 1, 15, 3, 15}, {3, 3, 3, 7, 4, 7}, {9, 3, 3, 13, 4, 7}};
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            VoxelShape shape = Shapes.empty();
            for (double[] box : BOXES) {
                Vec3 a = toWorld(facing, new Vec3(box[0] / 16, box[1] / 16, box[2] / 16));
                Vec3 b = toWorld(facing, new Vec3(box[3] / 16, box[4] / 16, box[5] / 16));
                shape = Shapes.or(shape, Shapes.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z), Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z)));
            }
            SHAPES.put(facing, shape.optimize());
        }
    }

    public CableSignalLinkBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWERED, false).setValue(RECEIVER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED, RECEIVER);
        super.createBlockStateDefinition(builder);
    }

    public static Vec3 toWorld(Direction facing, Vec3 model) {
        Vec3 c = model.subtract(.5, .5, .5);
        Vec3 world = switch (facing) {
            case UP -> c;
            case DOWN -> new Vec3(c.x, -c.y, -c.z);
            default -> Vec3.atLowerCornerOf(facing.getClockWise().getNormal()).scale(c.x)
                    .add(Vec3.atLowerCornerOf(facing.getNormal()).scale(c.y))
                    .add(0, c.z, 0);
        };
        return world.add(.5, .5, .5);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    public BlockState getRotatedBlockState(BlockState originalState, Direction targetedFace) {
        return originalState;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.getBlockState(pos.relative(state.getValue(FACING).getOpposite())).canBeReplaced();
    }

    @Override
    protected void neighborChanged(@NotNull BlockState state, Level level, @NotNull BlockPos pos, @NotNull Block block, @NotNull BlockPos fromPos, boolean isMoving) {
        if (level.isClientSide) return;
        if (fromPos.equals(pos.relative(state.getValue(FACING).getOpposite())) && !canSurvive(state, level, pos)) {
            level.destroyBlock(pos, true);
            return;
        }
        if (!level.getBlockTicks().willTickThisTick(pos, this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        updateTransmittedSignal(state, level, pos);
    }

    @Override
    protected void onPlace(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, BlockState oldState, boolean isMoving) {
        if (state.getBlock() == oldState.getBlock() || isMoving) return;
        updateTransmittedSignal(state, level, pos);
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    public void updateTransmittedSignal(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide || state.getValue(RECEIVER)) return;
        int power = inputPower(level, state, pos);
        withBlockEntityDo(level, pos, be -> be.transmit(power));
    }

    private static int inputPower(Level level, BlockState state, BlockPos pos) {
        int power = 0;
        Direction attached = state.getValue(FACING).getOpposite();
        for (Direction direction : Direction.values()) {
            power = Math.max(level.getSignal(pos.relative(direction), direction), power);
            if (direction != attached) power = Math.max(level.getSignal(pos.relative(direction), Direction.UP), power);
        }
        return power;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return state.getValue(POWERED) && state.getValue(RECEIVER);
    }

    @Override
    protected int getDirectSignal(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull Direction side) {
        return side == state.getValue(FACING) ? getSignal(state, level, pos, side) : 0;
    }

    @Override
    protected int getSignal(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull Direction side) {
        if (!state.getValue(RECEIVER)) return 0;
        return getBlockEntityOptional(level, pos).map(CableSignalLinkBlockEntity::received).orElse(0);
    }

    @Override
    public boolean canConnectRedstone(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @Nullable Direction side) {
        return side != null;
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, Player player, @NotNull BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        return toggleMode(state, level, pos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return toggleMode(state, context.getLevel(), context.getClickedPos());
    }

    private InteractionResult toggleMode(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockState next = state.cycle(RECEIVER).setValue(POWERED, false);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        withBlockEntityDo(level, pos, be -> be.modeChanged());
        level.scheduleTick(pos, this, 1);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected @NotNull VoxelShape getShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(@NotNull BlockState state, @NotNull PathComputationType type) {
        return false;
    }

    @Override
    public Class<CableSignalLinkBlockEntity> getBlockEntityClass() {
        return CableSignalLinkBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CableSignalLinkBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.CABLE_SIGNAL_LINK.get();
    }
}
