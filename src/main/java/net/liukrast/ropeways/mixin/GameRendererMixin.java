package net.liukrast.ropeways.mixin;

import net.liukrast.ropeways.client.VirtualSheaveInteraction;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "pick(F)V", at = @At("TAIL"))
    private void ropeways$pickVirtualSheaves(float partialTicks, CallbackInfo ci) {
        VirtualSheaveInteraction.pick();
    }
}
