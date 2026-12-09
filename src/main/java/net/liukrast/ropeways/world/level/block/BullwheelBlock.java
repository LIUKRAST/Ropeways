package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.data.Iterate;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class BullwheelBlock extends RotatedPillarKineticBlock implements IBE<BullwheelBlockEntity>, DyedBlock {
    public static final EnumProperty<BullwheelSize> SIZE = EnumProperty.create("size", BullwheelSize.class);

    public static final VoxelShape SHAPE_X = box(3, 0, 0, 13, 16, 16);
    public static final VoxelShape SHAPE_Y = box(0, 3, 0, 16, 13, 16);
    public static final VoxelShape SHAPE_Z = box(0, 0, 3, 16, 16, 13);

    private final DyeColor color;

    public BullwheelBlock(DyeColor color, Properties properties) {
        super(properties);
        this.color = color;
        registerDefaultState(defaultBlockState().setValue(SIZE, BullwheelSize.SMALL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(SIZE));
    }

    public static VoxelShape shape(Axis axis) {
        return switch (axis) {
            case X -> SHAPE_X;
            case Y -> SHAPE_Y;
            case Z -> SHAPE_Z;
        };
    }

    public static AABB wheelBounds(BlockPos pos, BlockState state) {
        Axis axis = state.getValue(AXIS);
        double radius = state.getValue(SIZE).radius;
        double half = 5 / 16d;
        return new AABB(pos).deflate(0.5).inflate(
                axis == Axis.X ? half : radius,
                axis == Axis.Y ? half : radius,
                axis == Axis.Z ? half : radius);
    }

    @Override
    public DyeColor getColor() {
        return color;
    }

    @Override
    public Block getColoredBlock(DyeColor color) {
        return RopewaysBlocks.BULLWHEELS.get(color).get();
    }

    @Override
    public DyeColor defaultColor() {
        return DyeColor.WHITE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        DyeColor color = DyeColor.getColor(stack);
        if(color != null) {
            if(!level.isClientSide)
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1.1f - level.random.nextFloat() * .2f);
            applyDye(state, level, pos, color);
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state.getValue(AXIS));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (newState.getBlock() instanceof BullwheelBlock && !state.is(newState.getBlock())) {
            level.removeBlockEntity(pos);
            return;
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        BlockPos pos = context.getClickedPos();
        Axis axis = state.getValue(AXIS);
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                for (int z = -1; z <= 1; z++) {
                    if (axis.choose(x, y, z) != 0 || (x == 0 && y == 0 && z == 0)) continue;
                    if (!context.getLevel().getBlockState(pos.offset(x, y, z)).canBeReplaced()) return null;
                }
        return state;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!placeStructure(level, pos, state, false)) level.destroyBlock(pos, true);
    }

    public static boolean placeStructure(Level level, BlockPos pos, BlockState state, boolean skipBlocked) {
        Axis axis = state.getValue(AXIS);
        boolean complete = true;
        for (Direction side : Iterate.directions) {
            if (side.getAxis() == axis) continue;
            for (boolean secondary : Iterate.falseAndTrue) {
                Direction targetSide = secondary ? side.getClockWise(axis) : side;
                BlockPos structurePos = (secondary ? pos.relative(side) : pos).relative(targetSide);
                BlockState occupied = level.getBlockState(structurePos);
                BlockState required = RopewaysBlocks.BULLWHEEL_STRUCTURE.get().defaultBlockState()
                        .setValue(BullwheelStructuralBlock.FACING, targetSide.getOpposite())
                        .setValue(BullwheelStructuralBlock.AXIS, axis);
                if (occupied == required) continue;
                if (!occupied.canBeReplaced()) {
                    if (!skipBlocked) return false;
                    complete = false;
                    continue;
                }
                level.setBlockAndUpdate(structurePos, required);
            }
        }
        return complete;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return RopeConnectionHandler.wrench(context);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        InteractionResult result = RopeConnectionHandler.sneakWrench(context);
        return result != InteractionResult.PASS ? result : super.onSneakWrenched(state, context);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public Class<BullwheelBlockEntity> getBlockEntityClass() {
        return BullwheelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BullwheelBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.BULLWHEEL.get();
    }
}
