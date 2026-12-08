package net.liukrast.ropeways.world.item;

import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class CableItem extends Item {
    public CableItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return stack.has(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM) || super.isFoil(stack);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !stack.has(RopewaysDataComponentTypes.ROPE_CONNECTING_FROM))
            return super.use(level, player, hand);
        RopeConnectionHandler.clearSelection(level, player, stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
