package net.liukrast.ropeways.mixin.compat.sable;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.liukrast.ropeways.compat.sable.SableSnowGroomer;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SnowGroomerBlockEntity.class)
public abstract class SnowGroomerBlockEntityMixin implements BlockEntitySubLevelActor {
    @Override
    public void sable$tick(ServerSubLevel subLevel) {
        SableSnowGroomer.tick((SnowGroomerBlockEntity) (Object) this, subLevel);
    }
}
