package net.liukrast.ropeways.mixin;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorMovementBehaviour;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SlidingDoorMovementBehaviour.class)
public class SlidingDoorMovementBehaviourMixin {
    @Inject(method = "shouldOpen", at = @At("HEAD"), cancellable = true)
    private void ropeways$openWhenStopped(MovementContext context, CallbackInfoReturnable<Boolean> cir) {
        if (context.contraption.entity instanceof RopewayContraptionEntity entity)
            cir.setReturnValue(!context.disabled && entity.isStoppedOnRope());
    }
}
