package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.item.SheaveItem;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.BullwheelStructuralBlock;
import net.liukrast.ropeways.world.level.block.IronSeatBlock;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class RopewaysBlocks {
    private static final DeferredRegister.Blocks REGISTER = DeferredRegister.createBlocks(Ropeways.CONSTANTS.getModId());
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Ropeways.CONSTANTS.getModId());

    public static final DeferredBlock<SheaveBlock> SHEAVE = REGISTER.register("sheave", () -> new SheaveBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));

    public static final DeferredBlock<BullwheelStructuralBlock> BULLWHEEL_STRUCTURE = REGISTER.register("bullwheel_structure", () -> new BullwheelStructuralBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_SPRUCE_WOOD).noOcclusion().noLootTable()));

    public static final DeferredBlock<CableCarControlsBlock> CABLE_CAR_CONTROLS = REGISTER.register("cable_car_controls", () -> new CableCarControlsBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().strength(1.5f)));

    public static final Map<DyeColor, DeferredBlock<BullwheelBlock>> BULLWHEELS = dyed(col -> REGISTER.register(col.getSerializedName() + "_bullwheel", () -> new BullwheelBlock(col, BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion())));
    public static final Map<DyeColor, DeferredBlock<CableGripBlock>> CABLE_GRIPS = dyed(col -> REGISTER.register(col.getSerializedName() + "_cable_grip", () -> new CableGripBlock(col, BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion())));
    public static final Map<DyeColor, DeferredBlock<IronSeatBlock>> IRON_SEATS = dyed(col -> REGISTER.register(col.getSerializedName() + "_iron_seat", () -> new IronSeatBlock(col, BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK))));

    static {
        ITEMS.register("sheave", () -> new SheaveItem(SHEAVE.get(), new Item.Properties()));
        ITEMS.register("cable_car_controls", () -> new BlockItem(CABLE_CAR_CONTROLS.get(), new Item.Properties()));
        dyed(col -> ITEMS.register(col.getSerializedName() + "_bullwheel", () -> new BlockItem(BULLWHEELS.get(col).get(), new Item.Properties())));
        dyed(col -> ITEMS.register(col.getSerializedName() + "_cable_grip", () -> new BlockItem(CABLE_GRIPS.get(col).get(), new Item.Properties())));
        dyed(col -> ITEMS.register(col.getSerializedName() + "_iron_seat", () -> new BlockItem(IRON_SEATS.get(col).get(), new Item.Properties())));
    }

    private static <T> Map<DyeColor, T> dyed(Function<DyeColor, T> fun) {
        return Arrays.stream(DyeColor.values()).collect(Collectors.toMap(Function.identity(), fun, (a, b) -> a, () -> new EnumMap<>(DyeColor.class)));
    }

    private RopewaysBlocks() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
        ITEMS.register(bus);
    }
}
