package net.liukrast.ropeways.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.liukrast.ropeways.world.level.structure.LocalStructureData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureTemplate.class)
public class StructureTemplateMixin {
    @WrapOperation(method = "fillFromWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/BlockEntity;saveWithId(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag ropeways$saveLocal(BlockEntity blockEntity, HolderLookup.Provider registries, Operation<CompoundTag> original) {
        return LocalStructureData.toLocal(blockEntity, original.call(blockEntity, registries));
    }

    @WrapOperation(method = "placeInWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/BlockEntity;loadWithComponents(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)V"))
    private void ropeways$loadLocal(BlockEntity blockEntity, CompoundTag tag, HolderLookup.Provider registries, Operation<Void> original, @Local(argsOnly = true) StructurePlaceSettings settings) {
        original.call(blockEntity, LocalStructureData.toWorld(blockEntity, tag, settings.getMirror(), settings.getRotation()), registries);
    }
}
