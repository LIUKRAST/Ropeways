package net.liukrast.ropeways.compat.aeronautics;

import com.mojang.logging.LogUtils;
import dev.simulated_team.simulated.registrate.SimulatedRegistrate;
import dev.simulated_team.simulated.registrate.simulated_tab.CreativeTabItemTransforms;
import net.liukrast.compat.Compat;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysCreativeModeTabs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import java.lang.reflect.Field;
import java.util.Map;

@Compat("aeronautics")
public class AeronauticsCompat {
    private static final ResourceLocation SECTION = Ropeways.CONSTANTS.id("ropeways");

    public AeronauticsCompat(IEventBus bus) {
        RopewaysCreativeModeTabs.forEachEntry((item, shown) -> {
            SimulatedRegistrate.TAB_ITEMS.add(() -> item.get().asItem());
            SimulatedRegistrate.ITEM_TO_SECTION.put(item.getId(), SECTION);
        });
        bus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(AeronauticsCompat::hideVariants));
    }

    @SuppressWarnings("unchecked")
    private static void hideVariants() {
        try {
            Field field = CreativeTabItemTransforms.class.getDeclaredField("ITEM_VISIBILITY");
            field.setAccessible(true);
            Map<Item, CreativeTabItemTransforms.VisibilityType> visibility = (Map<Item, CreativeTabItemTransforms.VisibilityType>) field.get(null);
            RopewaysCreativeModeTabs.forEachEntry((item, shown) -> {
                if (!shown) visibility.put(item.get().asItem(), CreativeTabItemTransforms.VisibilityType.SEARCH_ONLY);
            });
        } catch (ReflectiveOperationException | ClassCastException e) {
            LogUtils.getLogger().warn("Could not hide the other colors of Ropeways blocks in the Aeronautics tab", e);
        }
    }
}
