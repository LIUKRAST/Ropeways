package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.placement.PoleHelper;
import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.entity.PisteMarkerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

public class PisteMarkerBlock extends Block implements IBE<PisteMarkerBlockEntity>, IWrenchable, DyedBlock {
    public static final BooleanProperty HEAD = BooleanProperty.create("head");
    public static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;
    public static final IntegerProperty SNOW = IntegerProperty.create("snow", 0, SnowLayerBlock.MAX_HEIGHT);

    public static final double PANEL_CENTER_Y = 9 / 16d;
    public static final double PANEL_FRONT = 10 / 16d;
    public static final double NUMBER_CENTER_Y = 10 / 16d;

    public static final VoxelShape STICK = Block.box(7, 0, 7, 9, 16, 9);
    public static final VoxelShape PANEL = Block.box(3, 4, 9, 13, 14, 10);
    private static final VoxelShape[] HEAD_SHAPES = new VoxelShape[16];
    private static final VoxelShape[][] OUTLINES = new VoxelShape[17][SnowLayerBlock.MAX_HEIGHT + 1];
    private static final VoxelShape[][] COLLISIONS = new VoxelShape[17][SnowLayerBlock.MAX_HEIGHT + 1];

    static {
        for (int rotation = 0; rotation < 16; rotation++) {
            double angle = -Math.toRadians(RotationSegment.convertToDegrees(rotation));
            double sin = Math.sin(angle), cos = Math.cos(angle);
            VoxelShape shape = STICK;
            for (int i = 0; i < 10; i++) {
                double t = i - 4.5, depth = 1.5;
                double x = 8 + t * cos + depth * sin;
                double z = 8 - t * sin + depth * cos;
                shape = Shapes.or(shape, Block.box(x - .5, 4, z - .5, x + .5, 14, z + .5));
            }
            HEAD_SHAPES[rotation] = shape.optimize();
        }
        for (int part = 0; part <= 16; part++) {
            VoxelShape base = part == 16 ? STICK : HEAD_SHAPES[part];
            for (int layers = 0; layers <= SnowLayerBlock.MAX_HEIGHT; layers++) {
                OUTLINES[part][layers] = layers == 0 ? base : Shapes.or(base, Block.box(0, 0, 0, 16, layers * 2, 16));
                COLLISIONS[part][layers] = layers <= 1 ? base : Shapes.or(base, Block.box(0, 0, 0, 16, (layers - 1) * 2, 16));
            }
        }
    }

    private static final int PLACEMENT_HELPER = PlacementHelpers.register(new PlacementHelper());

    private final DyeColor color;

    public PisteMarkerBlock(DyeColor color, Properties properties) {
        super(properties);
        this.color = color;
        registerDefaultState(defaultBlockState().setValue(HEAD, true).setValue(ROTATION, 0).setValue(SNOW, 0));
    }

    public static float panelDegrees(BlockState state) {
        return -RotationSegment.convertToDegrees(state.getValue(ROTATION));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(HEAD, ROTATION, SNOW));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        boolean head = !(context.getLevel().getBlockState(context.getClickedPos().above()).getBlock() instanceof PisteMarkerBlock);
        return defaultBlockState()
                .setValue(HEAD, head)
                .setValue(SNOW, replacedSnow(context.getLevel().getBlockState(context.getClickedPos())))
                .setValue(ROTATION, RotationSegment.convertToSegment(context.getRotation() + 180));
    }

    @Override
    protected @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction, @NotNull BlockState neighborState, @NotNull LevelAccessor level, @NotNull BlockPos pos, @NotNull BlockPos neighborPos) {
        if (direction == Direction.DOWN && state.getValue(SNOW) > 0 && !snowCanSurvive(level, pos)) return state.setValue(SNOW, 0);
        if (direction != Direction.UP) return state;
        return state.setValue(HEAD, !(neighborState.getBlock() instanceof PisteMarkerBlock));
    }

    private static int part(BlockState state) {
        return state.getValue(HEAD) ? state.getValue(ROTATION) : 16;
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return OUTLINES[part(state)][state.getValue(SNOW)];
    }

    @Override
    protected @NotNull VoxelShape getCollisionShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return COLLISIONS[part(state)][state.getValue(SNOW)];
    }

    public static int replacedSnow(BlockState replaced) {
        return replaced.is(Blocks.SNOW) ? replaced.getValue(SnowLayerBlock.LAYERS) : 0;
    }

    private static boolean snowCanSurvive(LevelReader level, BlockPos pos) {
        return Blocks.SNOW.defaultBlockState().canSurvive(level, pos);
    }

    @Override
    protected boolean isRandomlyTicking(@NotNull BlockState state) {
        return state.getValue(SNOW) > 0;
    }

    @Override
    protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        if (state.getValue(SNOW) > 0 && level.getBrightness(LightLayer.BLOCK, pos) > 11)
            level.setBlockAndUpdate(pos, state.setValue(SNOW, 0));
    }

    @Override
    public void handlePrecipitation(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, Biome.@NotNull Precipitation precipitation) {
        if (precipitation != Biome.Precipitation.SNOW) return;
        int limit = Math.min(level.getGameRules().getInt(GameRules.RULE_SNOW_ACCUMULATION_HEIGHT), SnowLayerBlock.MAX_HEIGHT);
        BlockPos bottom = pos;
        while (level.getBlockState(bottom.below()).getBlock() instanceof PisteMarkerBlock) bottom = bottom.below();
        BlockState target = level.getBlockState(bottom);
        if (target.getValue(SNOW) >= limit || level.getBrightness(LightLayer.BLOCK, bottom) >= 10 || !snowCanSurvive(level, bottom)) return;
        level.setBlockAndUpdate(bottom, target.setValue(SNOW, target.getValue(SNOW) + 1));
    }

    @Override
    public boolean onDestroyedByPlayer(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, boolean willHarvest, @NotNull FluidState fluid) {
        boolean removed = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        int layers = state.getValue(SNOW);
        if (removed && layers > 0 && level.getBlockState(pos).isAir())
            level.setBlockAndUpdate(pos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
        return removed;
    }

    @Override
    public @NotNull SoundType getSoundType(@NotNull BlockState state, @NotNull LevelReader level, @NotNull BlockPos pos, @Nullable Entity entity) {
        return state.getValue(SNOW) > 0 ? SoundType.SNOW : super.getSoundType(state, level, pos, entity);
    }

    @Override
    protected @NotNull BlockState rotate(@NotNull BlockState state, @NotNull Rotation rotation) {
        return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 16));
    }

    @Override
    protected @NotNull BlockState mirror(@NotNull BlockState state, @NotNull Mirror mirror) {
        return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 16));
    }

    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return state.getValue(HEAD) ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        boolean stays = newState.getBlock() instanceof PisteMarkerBlock;
        if (!state.getValue(HEAD) || stays && newState.getValue(HEAD)) {
            super.onRemove(state, level, pos, newState, movedByPiston);
            return;
        }
        int number = level.getBlockEntity(pos) instanceof PisteMarkerBlockEntity be ? be.getNumber() : 0;
        if (stays) {
            level.removeBlockEntity(pos);
            if (level.getBlockEntity(pos.above()) instanceof PisteMarkerBlockEntity above) above.setNumber(number);
        } else {
            IBE.onRemove(state, level, pos, newState);
            if (!movedByPiston) promoteBelow(state, level, pos.below(), number);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static void promoteBelow(BlockState removed, Level level, BlockPos below, int number) {
        BlockState state = level.getBlockState(below);
        if (!(state.getBlock() instanceof PisteMarkerBlock) || state.getValue(HEAD)) return;
        level.setBlock(below, state.setValue(HEAD, true).setValue(ROTATION, removed.getValue(ROTATION)), Block.UPDATE_ALL);
        if (level.getBlockEntity(below) instanceof PisteMarkerBlockEntity be) be.setNumber(number);
    }

    @Override
    protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        IPlacementHelper helper = PlacementHelpers.get(PLACEMENT_HELPER);
        if (helper.matchesItem(stack) && stack.getItem() instanceof BlockItem item)
            return helper.getOffset(player, level, state, pos, hit).placeInWorld(level, item, player, hand, hit);
        if (stack.is(Items.SNOW)) return addSnow(stack, state, level, pos, player);
        DyeColor color = DyeColor.getColor(stack);
        if (color == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide)
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1.1f - level.random.nextFloat() * .2f);
        applyDye(state, level, pos, color);
        return ItemInteractionResult.SUCCESS;
    }

    private static ItemInteractionResult addSnow(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        int layers = state.getValue(SNOW);
        if (layers >= SnowLayerBlock.MAX_HEIGHT || !snowCanSurvive(level, pos)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        level.setBlockAndUpdate(pos, state.setValue(SNOW, layers + 1));
        SoundType sound = SoundType.SNOW;
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * .8f);
        if (!player.isCreative()) stack.shrink(1);
        return ItemInteractionResult.SUCCESS;
    }

    public static double[] panelOffset(BlockState state, double depth) {
        double angle = Math.toRadians(panelDegrees(state));
        return new double[]{.5 + depth * Math.sin(angle), .5 + depth * Math.cos(angle)};
    }

    public static boolean isCardinal(BlockState state) {
        return state.getValue(ROTATION) % 4 == 0;
    }

    @Override
    public Class<PisteMarkerBlockEntity> getBlockEntityClass() {
        return PisteMarkerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PisteMarkerBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.PISTE_MARKER.get();
    }

    @Override
    public DyeColor getColor() {
        return color;
    }

    @Override
    public Block getColoredBlock(DyeColor color) {
        return RopewaysBlocks.PISTE_MARKERS.get(color).get();
    }

    @Override
    public DyeColor defaultColor() {
        return DyeColor.RED;
    }

    private static class PlacementHelper extends PoleHelper<Integer> {
        private PlacementHelper() {
            super(state -> state.getBlock() instanceof PisteMarkerBlock, state -> Direction.Axis.Y, ROTATION);
        }

        @Override
        public @NotNull Predicate<ItemStack> getItemPredicate() {
            return stack -> stack.getItem() instanceof BlockItem item && item.getBlock() instanceof PisteMarkerBlock;
        }

        @Override
        public @NotNull PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult ray) {
            PlacementOffset offset = super.getOffset(player, level, state, pos, ray);
            if (!offset.isSuccessful()) return offset;
            boolean head = !(level.getBlockState(offset.getBlockPos().above()).getBlock() instanceof PisteMarkerBlock);
            int snow = replacedSnow(level.getBlockState(offset.getBlockPos()));
            return offset.withTransform(offset.getTransform().andThen(placed -> placed.setValue(HEAD, head).setValue(SNOW, snow)));
        }
    }
}
