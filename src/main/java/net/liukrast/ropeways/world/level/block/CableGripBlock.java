package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.SubLevelCarriers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class CableGripBlock extends Block implements IBE<CableGripBlockEntity>, IWrenchable, DyedBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 5, 10, 2, 11),
            Block.box(1, 0, 6, 3, 9, 10),
            Block.box(3, 2, 7.5, 9, 7, 8.5),
            Block.box(4, 7, 4, 6, 10, 12),
            Block.box(3, 8, 5, 7, 11, 11),
            Block.box(1, 10, 5, 9, 12, 11),
            Block.box(0, 12, 3, 4, 16, 13));

    private final DyeColor color;

    public CableGripBlock(DyeColor color, Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWERED, false));
        this.color = color;
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(POWERED));
    }

    @Override
    protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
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
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        SubLevelCarriers.Backend subLevels = SubLevelCarriers.backend();
        if (subLevels != null && level instanceof ServerLevel server && subLevels.detach(server, pos)) return InteractionResult.SUCCESS;
        withBlockEntityDo(level, pos, be -> be.queueAssembly(player));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void neighborChanged(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Block block, @NotNull BlockPos fromPos, boolean movedByPiston) {
        if (level.isClientSide) return;
        boolean powered = level.hasNeighborSignal(pos);
        if (powered == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        if (powered) withBlockEntityDo(level, pos, be -> be.queueAssembly(null));
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<CableGripBlockEntity> getBlockEntityClass() {
        return CableGripBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CableGripBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.CABLE_GRIP.get();
    }

    @Override
    public DyeColor getColor() {
        return color;
    }

    @Override
    public Block getColoredBlock(DyeColor color) {
        return RopewaysBlocks.CABLE_GRIPS.get(color).get();
    }

    @Override
    public DyeColor defaultColor() {
        return DyeColor.WHITE;
    }
}
