package net.liukrast.ropeways.client.ponder;

import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class RopewaysPonderPlugin implements PonderPlugin {
    @Override
    public @NotNull String getModId() {
        return Ropeways.CONSTANTS.getModId();
    }

    @Override
    public void registerScenes(@NotNull PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(bullwheels())
                .addStoryBoard("bullwheel", BullwheelScenes::rotation, AllCreatePonderTags.KINETIC_RELAYS)
                .addStoryBoard("sheave", SheaveScenes::guiding, AllCreatePonderTags.KINETIC_RELAYS);
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(RopewaysBlocks.SHEAVE.get().asItem())
                .addStoryBoard("sheave", SheaveScenes::guiding, AllCreatePonderTags.KINETIC_RELAYS);
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(cableGrips())
                .addStoryBoard("cable_grip", CableGripScenes::carrying);
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(RopewaysBlocks.CABLE_CAR_PRINTER.get().asItem())
                .addStoryBoard("cable_car_printer", CableCarPrinterScenes::printing);
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(RopewaysBlocks.SNOW_CANNON.get().asItem(), RopewaysBlocks.SNOW_CANNON_TURRET.get().asItem())
                .addStoryBoard("snow_cannon", SnowCannonScenes::snowCannon);
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(RopewaysBlocks.CABLE_OBSERVER.get().asItem())
                .addStoryBoard("cable_car_printer", CableObserverScenes::observing, AllCreatePonderTags.REDSTONE);
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(RopewaysBlocks.CABLE_SIGNAL_LINK.get().asItem())
                .addStoryBoard("cable_signal_link", CableSignalLinkScenes::signalling, AllCreatePonderTags.REDSTONE);
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(RopewaysBlocks.CABLE_SWITCH.get().asItem())
                .addStoryBoard("cable_switch", TransferRailScenes::switching, AllCreatePonderTags.REDSTONE)
                .addStoryBoard("cable_switch_lines", TransferRailScenes::changingCable)
                .addStoryBoard("transfer_wheel", TransferRailScenes::holding, AllCreatePonderTags.KINETIC_APPLIANCES);
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey)
                .forComponents(RopewaysBlocks.TRANSFER_WHEEL.get().asItem())
                .addStoryBoard("transfer_wheel", TransferRailScenes::holding, AllCreatePonderTags.KINETIC_APPLIANCES)
                .addStoryBoard("cable_switch", TransferRailScenes::switching, AllCreatePonderTags.REDSTONE)
                .addStoryBoard("cable_switch_lines", TransferRailScenes::changingCable);
    }

    @Override
    public void registerTags(@NotNull PonderTagRegistrationHelper<ResourceLocation> helper) {
        var tags = helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey).addToTag(AllCreatePonderTags.KINETIC_RELAYS);
        bullwheels().forEach(tags::add);
        tags.add(RopewaysBlocks.SHEAVE.get().asItem());
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey).addToTag(AllCreatePonderTags.REDSTONE)
                .add(RopewaysBlocks.CABLE_OBSERVER.get().asItem())
                .add(RopewaysBlocks.CABLE_SIGNAL_LINK.get().asItem())
                .add(RopewaysBlocks.CABLE_SWITCH.get().asItem());
        helper.<Item>withKeyFunction(BuiltInRegistries.ITEM::getKey).addToTag(AllCreatePonderTags.KINETIC_APPLIANCES)
                .add(RopewaysBlocks.TRANSFER_WHEEL.get().asItem());
    }

    private static List<Item> cableGrips() {
        return RopewaysBlocks.CABLE_GRIPS.values().stream().map(block -> block.get().asItem()).toList();
    }

    private static List<Item> bullwheels() {
        return RopewaysBlocks.BULLWHEELS.values().stream().map(block -> block.get().asItem()).toList();
    }
}
