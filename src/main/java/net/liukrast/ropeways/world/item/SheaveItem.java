package net.liukrast.ropeways.world.item;

import com.simibubi.create.AllSoundEvents;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurveHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class SheaveItem extends BlockItem {
    public SheaveItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return stack.has(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM) || super.isFoil(stack);
    }

    @Override
    public @NotNull InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        ItemStack stack = context.getItemInHand();
        if (player == null) return super.useOn(context);
        if (player.isShiftKeyDown()) {
            if (!stack.has(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM)) return super.useOn(context);
            SheaveCurveHandler.clearSelection(player, level, stack);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!(level.getBlockState(context.getClickedPos()).getBlock() instanceof SheaveBlock))
            return super.useOn(context);
        BlockPos from = SheaveCurveHandler.selection(stack);
        if (from != null && !from.equals(context.getClickedPos()))
            SheaveCurveHandler.connectExisting(player, level, context.getClickedPos(), stack);
        else
            SheaveCurveHandler.select(player, level, context.getClickedPos(), stack);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public @NotNull InteractionResult place(BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        BlockPos from = SheaveCurveHandler.selection(stack);
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (from != null) {
            BlockState state = getPlacementState(context);
            if (state == null) return InteractionResult.FAIL;
            SheaveCurveHandler.Attempt attempt = SheaveCurveHandler.attempt(level, from, context.getClickedPos(), state);
            String problem = attempt.message();
            if (problem == null && player != null && !attempt.affordable(player, stack)) problem = "sheave_curve.not_enough";
            if (problem != null) {
                if (player != null) {
                    if (!level.isClientSide) SheaveCurveHandler.message(player, problem, ChatFormatting.RED);
                    AllSoundEvents.DENY.playFrom(player, 1, 1);
                }
                return InteractionResult.FAIL;
            }
        }
        InteractionResult result = super.place(context);
        if (result.consumesAction() && from != null) stack.remove(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM);
        return result;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !stack.has(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM))
            return super.use(level, player, hand);
        SheaveCurveHandler.clearSelection(player, level, stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
