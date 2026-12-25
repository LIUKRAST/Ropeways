package net.liukrast.ropeways.registry;

import net.liukrast.ropeways.client.renderer.blockentity.TransferWheelRenderer;
import net.liukrast.ropeways.world.level.block.entity.TransferWheelBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.CableSwitchBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.client.renderer.blockentity.BullwheelRenderer;
import net.liukrast.ropeways.client.renderer.blockentity.CableGripRenderer;
import net.liukrast.ropeways.client.renderer.blockentity.PisteMarkerRenderer;
import net.liukrast.ropeways.client.renderer.blockentity.SnowCannonTurretRenderer;
import net.liukrast.ropeways.client.renderer.blockentity.SnowCannonRenderer;
import net.liukrast.ropeways.client.renderer.blockentity.SnowGroomerRenderer;
import net.liukrast.ropeways.client.renderer.blockentity.SheaveRenderer;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.CableCarControlsBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.CableCarPrinterBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.CableObserverBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.CableSignalLinkBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonTurretBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.PisteMarkerBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@SuppressWarnings("DataFlowIssue")
public class RopewaysBlockEntityTypes {
    private static final DeferredRegister<BlockEntityType<?>> REGISTER = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Ropeways.CONSTANTS.getModId());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SheaveBlockEntity>> SHEAVE = REGISTER.register("sheave", () -> BlockEntityType.Builder.of(SheaveBlockEntity::new, RopewaysBlocks.SHEAVE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BullwheelBlockEntity>> BULLWHEEL = REGISTER.register("bullwheel", () -> BlockEntityType.Builder.of(BullwheelBlockEntity::new, RopewaysBlocks.BULLWHEELS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableGripBlockEntity>> CABLE_GRIP = REGISTER.register("cable_grip", () -> BlockEntityType.Builder.of(CableGripBlockEntity::new, RopewaysBlocks.CABLE_GRIPS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PisteMarkerBlockEntity>> PISTE_MARKER = REGISTER.register("piste_marker", () -> BlockEntityType.Builder.of(PisteMarkerBlockEntity::new, RopewaysBlocks.PISTE_MARKERS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableCarControlsBlockEntity>> CABLE_CAR_CONTROLS = REGISTER.register("cable_car_controls", () -> BlockEntityType.Builder.of(CableCarControlsBlockEntity::new, RopewaysBlocks.CABLE_CAR_CONTROLS.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableCarPrinterBlockEntity>> CABLE_CAR_PRINTER = REGISTER.register("cable_car_printer", () -> BlockEntityType.Builder.of(CableCarPrinterBlockEntity::new, RopewaysBlocks.CABLE_CAR_PRINTER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableObserverBlockEntity>> CABLE_OBSERVER = REGISTER.register("cable_observer", () -> BlockEntityType.Builder.of(CableObserverBlockEntity::new, RopewaysBlocks.CABLE_OBSERVER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableSwitchBlockEntity>> CABLE_SWITCH = REGISTER.register("cable_switch", () -> BlockEntityType.Builder.of(CableSwitchBlockEntity::new, RopewaysBlocks.CABLE_SWITCH.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TransferWheelBlockEntity>> TRANSFER_WHEEL = REGISTER.register("transfer_wheel", () -> BlockEntityType.Builder.of(TransferWheelBlockEntity::new, RopewaysBlocks.TRANSFER_WHEEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableSignalLinkBlockEntity>> CABLE_SIGNAL_LINK = REGISTER.register("cable_signal_link", () -> BlockEntityType.Builder.of(CableSignalLinkBlockEntity::new, RopewaysBlocks.CABLE_SIGNAL_LINK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SnowGroomerBlockEntity>> SNOW_GROOMER = REGISTER.register("snow_groomer", () -> BlockEntityType.Builder.of(SnowGroomerBlockEntity::new, RopewaysBlocks.SNOW_GROOMER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SnowCannonTurretBlockEntity>> SNOW_CANNON_TURRET = REGISTER.register("snow_cannon_turret", () -> BlockEntityType.Builder.of(SnowCannonTurretBlockEntity::new, RopewaysBlocks.SNOW_CANNON_TURRET.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SnowCannonBlockEntity>> SNOW_CANNON = REGISTER.register("snow_cannon", () -> BlockEntityType.Builder.of(SnowCannonBlockEntity::new, RopewaysBlocks.SNOW_CANNON.get()).build(null));

    private RopewaysBlockEntityTypes() {}

    public static void register(IEventBus bus) {
        REGISTER.register(bus);
    }

    @OnlyIn(Dist.CLIENT)
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SHEAVE.get(), SheaveRenderer::new);
        event.registerBlockEntityRenderer(BULLWHEEL.get(), BullwheelRenderer::new);
        event.registerBlockEntityRenderer(CABLE_GRIP.get(), CableGripRenderer::new);
        event.registerBlockEntityRenderer(PISTE_MARKER.get(), PisteMarkerRenderer::new);
        event.registerBlockEntityRenderer(CABLE_CAR_CONTROLS.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CABLE_CAR_PRINTER.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CABLE_SIGNAL_LINK.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(TRANSFER_WHEEL.get(), TransferWheelRenderer::new);
        event.registerBlockEntityRenderer(SNOW_GROOMER.get(), SnowGroomerRenderer::new);
        event.registerBlockEntityRenderer(SNOW_CANNON.get(), SnowCannonRenderer::new);
        event.registerBlockEntityRenderer(SNOW_CANNON_TURRET.get(), SnowCannonTurretRenderer::new);
    }
}
