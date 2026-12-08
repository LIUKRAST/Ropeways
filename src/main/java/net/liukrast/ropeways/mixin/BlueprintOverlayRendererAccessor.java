package net.liukrast.ropeways.mixin;

import com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer;
import net.createmod.catnip.data.Pair;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(BlueprintOverlayRenderer.class)
public interface BlueprintOverlayRendererAccessor {
    @Accessor(value = "ingredients", remap = false)
    static List<Pair<ItemStack, Boolean>> ropeways$ingredients() {
        throw new AssertionError();
    }
}
