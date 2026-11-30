package net.liukrast.ropeways.world.level.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveSize;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public class SheaveBlock extends DirectionalBlock implements IBE<SheaveBlockEntity>, IWrenchable {
    public static final MapCodec<SheaveBlock> CODEC = simpleCodec(SheaveBlock::new);

    public static final EnumProperty<SheaveSize> SIZE = EnumProperty.create("size", SheaveSize.class);

    private static final Map<SheaveSize, Map<Direction, VoxelShape>> SHAPES = Util.make(new EnumMap<>(SheaveSize.class), map -> {
        for (SheaveSize size : SheaveSize.values()) {
            Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
            for (Direction facing : Direction.values())
                shapes.put(facing, Shapes.or(box(size.base, facing), box(size.head, facing)));
            map.put(size, shapes);
        }
    });

    public SheaveBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(SIZE, SheaveSize.SMALL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACING, SIZE));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected @NotNull VoxelShape getShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPES.get(state.getValue(SIZE)).get(state.getValue(FACING));
    }

    private static VoxelShape box(AABB box, Direction facing) {
        Vec3 a = rotate(new Vec3(box.minX, box.minY, box.minZ), facing);
        Vec3 b = rotate(new Vec3(box.maxX, box.maxY, box.maxZ), facing);
        return Block.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
                Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }

    private static Vec3 rotate(Vec3 p, Direction facing) {
        return switch (facing) {
            case NORTH -> p;
            case SOUTH -> new Vec3(16 - p.x, p.y, 16 - p.z);
            case EAST -> new Vec3(16 - p.z, p.y, p.x);
            case WEST -> new Vec3(p.z, p.y, 16 - p.x);
            case UP -> new Vec3(p.x, 16 - p.z, p.y);
            case DOWN -> new Vec3(p.x, p.z, 16 - p.y);
        };
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server) RopeConnectionHandler.linkTrain(server, pos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return RopeConnectionHandler.wrench(context);
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<SheaveBlockEntity> getBlockEntityClass() {
        return SheaveBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SheaveBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.SHEAVE.get();
    }

    @Override
    protected @NotNull MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }
}
