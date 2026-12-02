package net.liukrast.ropeways.world.level.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;

@Deprecated(forRemoval = true)
public final class DyeableBlock {
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    public static final DyeColor DEFAULT_COLOR = DyeColor.RED;

    private DyeableBlock() {}

    public static ItemInteractionResult tryDye(ItemStack stack, Level level, BlockPos pos, Player player) {
        if (!(stack.getItem() instanceof DyeItem dye)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(COLOR)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (state.getValue(COLOR) == dye.getDyeColor()) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;

        level.setBlock(pos, state.setValue(COLOR, dye.getDyeColor()), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        stack.consume(1, player);
        return ItemInteractionResult.SUCCESS;
    }

    public static ItemStack coloredStack(ItemLike block, BlockState state) {
        ItemStack stack = new ItemStack(block);
        DyeColor color = state.hasProperty(COLOR) ? state.getValue(COLOR) : DEFAULT_COLOR;
        if (color != DEFAULT_COLOR)
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(COLOR, color));
        return stack;
    }

    public static DyeColor getColor(ItemStack stack) {
        BlockItemStateProperties props = stack.get(DataComponents.BLOCK_STATE);
        DyeColor color = props == null ? null : props.get(COLOR);
        return color == null ? DEFAULT_COLOR : color;
    }
}
