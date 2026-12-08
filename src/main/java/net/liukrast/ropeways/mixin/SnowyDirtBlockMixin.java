package net.liukrast.ropeways.mixin;

import net.liukrast.ropeways.world.level.block.PisteMarkerBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SnowyDirtBlock.class)
public class SnowyDirtBlockMixin {
    @Inject(method = "isSnowySetting", at = @At("HEAD"), cancellable = true)
    private static void ropeways$snowyUnderPisteMarker(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (state.getBlock() instanceof PisteMarkerBlock && state.getValue(PisteMarkerBlock.SNOW) > 0) cir.setReturnValue(true);
    }
}
