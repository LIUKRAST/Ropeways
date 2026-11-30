package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.item.RopeItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RopewaysItems {
    private static final DeferredRegister.Items REGISTER = DeferredRegister.createItems(Ropeways.CONSTANTS.getModId());

    public static final DeferredItem<RopeItem> ROPE = REGISTER.register("rope", () -> new RopeItem(new Item.Properties()));

    private RopewaysItems() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }
}
