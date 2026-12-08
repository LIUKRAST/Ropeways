package net.liukrast.ropeways.mixin.compat.sable;

import dev.ryanhcode.sable.Sable;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SnowCannonBlockEntity.class)
public abstract class SnowCannonBlockEntityMixin {
    @Inject(method = "toWorld", at = @At("HEAD"), cancellable = true)
    private void ropeways$projectOutOfSubLevel(Vec3 local, CallbackInfoReturnable<Vec3> cir) {
        Level level = ((SnowCannonBlockEntity) (Object) this).getLevel();
        if (level != null) cir.setReturnValue(Sable.HELPER.projectOutOfSubLevel(level, local));
    }
}
