package net.liukrast.ropeways.world.level.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveFacing;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveSize;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurveHandler;
import net.liukrast.ropeways.world.level.ropeway.SheaveSupportHandler;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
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
import java.util.function.Consumer;

public class SheaveBlock extends Block implements IBE<SheaveBlockEntity>, IWrenchable {
    public static final MapCodec<SheaveBlock> CODEC = simpleCodec(SheaveBlock::new);

    public static final EnumProperty<SheaveFacing> FACING = EnumProperty.create("facing", SheaveFacing.class);
    public static final EnumProperty<SheaveSize> SIZE = EnumProperty.create("size", SheaveSize.class);
    public static final BooleanProperty FREE = BooleanProperty.create("free");
    private static final int SLICES = 4;

    private static final Map<SheaveSize, Map<SheaveFacing, VoxelShape>> SHAPES = Util.make(new EnumMap<>(SheaveSize.class), map -> {
        for (SheaveSize size : SheaveSize.values()) {
            Map<SheaveFacing, VoxelShape> shapes = new EnumMap<>(SheaveFacing.class);
            for (SheaveFacing facing : SheaveFacing.values())
                shapes.put(facing, Shapes.or(box(size.base, facing), box(size.head, facing)));
            map.put(size, shapes);
        }
    });

    public SheaveBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, SheaveFacing.NORTH).setValue(SIZE, SheaveSize.SMALL).setValue(FREE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACING, SIZE, FREE));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        SheaveFacing facing = SheaveFacing.of(face);
        if (face.getAxis().isHorizontal() && context.getPlayer() != null) {
            SheaveFacing aimed = SheaveFacing.horizontal(context.getRotation());
            if (aimed.vector().dot(Vec3.atLowerCornerOf(face.getNormal())) > 0.5) facing = aimed;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected @NotNull BlockState rotate(@NotNull BlockState state, @NotNull Rotation rotation) {
        return state.setValue(FACING, state.getValue(FACING).rotate(rotation));
    }

    @Override
    protected @NotNull BlockState mirror(@NotNull BlockState state, @NotNull Mirror mirror) {
        return state.setValue(FACING, state.getValue(FACING).mirror(mirror));
    }

    public static VoxelShape shape(SheaveSize size, SheaveFacing facing) {
        return SHAPES.get(size).get(facing);
    }

    @Override
    protected @NotNull VoxelShape getShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        VoxelShape shape = SHAPES.get(state.getValue(SIZE)).get(state.getValue(FACING));
        if (!state.getValue(FREE) || !(level.getBlockEntity(pos) instanceof SheaveBlockEntity be)) return shape;
        Vec3 offset = be.getOffset();
        return offset.lengthSqr() < 1e-8 ? shape : shape.move(offset.x, offset.y, offset.z);
    }

    private static VoxelShape box(AABB box, SheaveFacing facing) {
        if (facing.isVertical()) {
            Vec3 a = rotateVertical(new Vec3(box.minX, box.minY, box.minZ), facing);
            Vec3 b = rotateVertical(new Vec3(box.maxX, box.maxY, box.maxZ), facing);
            return Block.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
                    Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
        }
        double angle = Math.toRadians(facing.yRot() - 180);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        VoxelShape shape = Shapes.empty();
        for (int i = 0; i < SLICES; i++) {
            for (int j = 0; j < SLICES; j++) {
                double x0 = box.minX + box.getXsize() * i / SLICES, x1 = box.minX + box.getXsize() * (i + 1) / SLICES;
                double z0 = box.minZ + box.getZsize() * j / SLICES, z1 = box.minZ + box.getZsize() * (j + 1) / SLICES;
                double minX = 16, minZ = 16, maxX = 0, maxZ = 0;
                for (double x : new double[]{x0, x1})
                    for (double z : new double[]{z0, z1}) {
                        double rx = 8 + (x - 8) * cos - (z - 8) * sin;
                        double rz = 8 + (x - 8) * sin + (z - 8) * cos;
                        minX = Math.min(minX, rx);
                        maxX = Math.max(maxX, rx);
                        minZ = Math.min(minZ, rz);
                        maxZ = Math.max(maxZ, rz);
                    }
                minX = Math.max(0, minX);
                minZ = Math.max(0, minZ);
                maxX = Math.min(16, maxX);
                maxZ = Math.min(16, maxZ);
                if (maxX - minX < 1e-3 || maxZ - minZ < 1e-3) continue;
                shape = Shapes.or(shape, Block.box(minX, box.minY, minZ, maxX, box.maxY, maxZ));
            }
        }
        return shape.optimize();
    }

    private static Vec3 rotateVertical(Vec3 p, SheaveFacing facing) {
        return facing == SheaveFacing.UP ? new Vec3(p.x, 16 - p.z, p.y) : new Vec3(p.x, p.z, 16 - p.y);
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel server)) return;
        SheaveCurveHandler.connect(server, pos, stack, placer);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return RopeConnectionHandler.wrench(context);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        Consumer<ItemStack> sink = player == null
                ? stack -> Block.popResource(level, context.getClickedPos(), stack)
                : stack -> player.getInventory().placeItemBackInInventory(stack);
        if (SheaveSupportHandler.removeOne(level, context.getClickedPos(), player, sink)) return InteractionResult.sidedSuccess(level.isClientSide);
        InteractionResult result = RopeConnectionHandler.sneakWrench(context);
        return result != InteractionResult.PASS ? result : IWrenchable.super.onSneakWrenched(state, context);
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
    protected @NotNull MapCodec<? extends Block> codec() {
        return CODEC;
    }
}
