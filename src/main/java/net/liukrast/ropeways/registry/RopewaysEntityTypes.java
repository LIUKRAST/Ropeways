package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RopewaysEntityTypes {
    private static final DeferredRegister<EntityType<?>> REGISTER = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, Ropeways.CONSTANTS.getModId());

    public static final DeferredHolder<EntityType<?>, EntityType<RopewayContraptionEntity>> ROPEWAY_CONTRAPTION = REGISTER.register("ropeway_contraption", () -> EntityType.Builder.<RopewayContraptionEntity>of(RopewayContraptionEntity::new, MobCategory.MISC)
            .sized(1, 1)
            .clientTrackingRange(16)
            .updateInterval(3)
            .fireImmune()
            .build(Ropeways.CONSTANTS.id("ropeway_contraption").toString()));

    private RopewaysEntityTypes() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }
}
