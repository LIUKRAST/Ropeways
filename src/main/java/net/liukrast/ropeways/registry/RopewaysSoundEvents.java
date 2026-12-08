package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RopewaysSoundEvents {
    private static final DeferredRegister<SoundEvent> REGISTER = DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, Ropeways.CONSTANTS.getModId());

    public static final DeferredHolder<SoundEvent, SoundEvent> SNOW_CANNON_SHOOT = REGISTER.register("block.snow_cannon.shoot",
            () -> SoundEvent.createVariableRangeEvent(Ropeways.CONSTANTS.id("block.snow_cannon.shoot")));

    private RopewaysSoundEvents() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }
}
