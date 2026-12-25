package net.liukrast.ropeways;

import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.api.stress.BlockStressValues;
import net.liukrast.constants.Constants;
import net.liukrast.ropeways.commands.RopewaysCommands;
import net.liukrast.ropeways.client.ClientRopeways;
import net.liukrast.ropeways.datagen.RopewaysBlockModelProvider;
import net.liukrast.ropeways.datagen.RopewaysBlockStateProvider;
import net.liukrast.ropeways.datagen.RopewaysItemModelProvider;
import net.liukrast.ropeways.datagen.RopewaysLanguageProvider;
import net.liukrast.ropeways.datagen.RopewaysRecipeProvider;
import net.liukrast.ropeways.datagen.loot.RopewaysBlockLootProvider;
import net.liukrast.ropeways.datagen.tags.RopewaysBlockTagsProvider;
import net.liukrast.ropeways.client.SnowCannonTargetHandler;
import net.liukrast.ropeways.network.protocol.IronSeatSitPayload;
import net.liukrast.ropeways.network.protocol.SnowCannonPlacedPayload;
import net.liukrast.ropeways.network.protocol.SnowCannonTargetPayload;
import net.liukrast.ropeways.network.protocol.VirtualSheaveActionPayload;
import net.liukrast.ropeways.network.protocol.RailPathPayload;
import net.liukrast.ropeways.network.protocol.RailSyncPayload;
import net.liukrast.ropeways.network.protocol.RopeCircuitPathPayload;
import net.liukrast.ropeways.network.protocol.RopeCircuitSyncPayload;
import net.liukrast.ropeways.registry.*;
import net.liukrast.ropeways.world.entity.IronSeatInteractionBehaviour;
import net.liukrast.ropeways.world.entity.CableCarControlsMovementBehaviour;
import net.liukrast.ropeways.world.entity.CableCarControlsMovingInteraction;
import net.liukrast.ropeways.world.level.ropeway.ContraptionLinkPulses;
import net.liukrast.ropeways.world.entity.CableGripMovementBehaviour;
import net.liukrast.ropeways.world.entity.SnowGroomerMovementBehaviour;
import net.liukrast.ropeways.world.level.ropeway.RailConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.ropeway.SheaveSupportHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.Set;

@Mod("ropeways")
public class Ropeways {
    public static final Constants CONSTANTS = Constants.of("ropeways");

    public Ropeways(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, RopewaysConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, RopewaysClientConfig.SPEC);
        RopewaysBlocks.register(bus);
        RopewaysItems.register(bus);
        RopewaysDataComponentTypes.register(bus);
        RopewaysBlockEntityTypes.register(bus);
        RopewaysEntityTypes.register(bus);
        RopewaysContraptionTypes.register(bus);
        RopewaysCreativeModeTabs.register(bus);
        RopewaysParticleTypes.register(bus);
        RopewaysSoundEvents.register(bus);
        bus.register(this);
        NeoForge.EVENT_BUS.addListener(this::levelTick);
        NeoForge.EVENT_BUS.addListener(this::rightClickBlock);
        NeoForge.EVENT_BUS.addListener(this::rightClickItem);
        NeoForge.EVENT_BUS.addListener(RopewaysCommands::register);
    }

    @SubscribeEvent
    private void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar(Ropeways.CONSTANTS.getModId())
                .playToClient(RopeCircuitSyncPayload.TYPE, RopeCircuitSyncPayload.STREAM_CODEC,
                        (payload, context) -> ClientRopeways.handle(payload))
                .playToClient(RailPathPayload.TYPE, RailPathPayload.STREAM_CODEC,
                        (payload, context) -> ClientRopeways.handle(payload))
                .playToClient(RailSyncPayload.TYPE, RailSyncPayload.STREAM_CODEC,
                        (payload, context) -> ClientRopeways.handle(payload))
                .playToClient(RopeCircuitPathPayload.TYPE, RopeCircuitPathPayload.STREAM_CODEC,
                        (payload, context) -> ClientRopeways.handle(payload))
                .playToServer(IronSeatSitPayload.TYPE, IronSeatSitPayload.STREAM_CODEC, IronSeatSitPayload::handle)
                .playToServer(VirtualSheaveActionPayload.TYPE, VirtualSheaveActionPayload.STREAM_CODEC, VirtualSheaveActionPayload::handle)
                .playToServer(SnowCannonTargetPayload.TYPE, SnowCannonTargetPayload.STREAM_CODEC, SnowCannonTargetPayload::handle)
                .playToClient(SnowCannonPlacedPayload.TYPE, SnowCannonPlacedPayload.STREAM_CODEC,
                        (payload, context) -> SnowCannonTargetHandler.flush(payload.pos()));
    }

    @SubscribeEvent
    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, RopewaysBlockEntityTypes.SNOW_CANNON_TURRET.get(), (be, side) -> be.getFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, RopewaysBlockEntityTypes.SNOW_CANNON.get(), (be, side) -> be.getFluidHandler());
    }

    @SubscribeEvent
    private void fmlCommonSetup(FMLCommonSetupEvent event) {
        RopewaysBlocks.BULLWHEELS.forEach((k, v) -> BlockStressValues.IMPACTS.register(v.get(), RopewaysConfig::bullwheelStress));
        RopewaysBlocks.CABLE_GRIPS.forEach((k, v) -> MovementBehaviour.REGISTRY.register(v.get(), new CableGripMovementBehaviour()));
        RopewaysBlocks.IRON_SEATS.forEach((k, v) -> MovingInteractionBehaviour.REGISTRY.register(v.get(), new IronSeatInteractionBehaviour()));
        MovingInteractionBehaviour.REGISTRY.register(RopewaysBlocks.CABLE_CAR_CONTROLS.get(), new CableCarControlsMovingInteraction());
        MovementBehaviour.REGISTRY.register(RopewaysBlocks.CABLE_CAR_CONTROLS.get(), new CableCarControlsMovementBehaviour());
        MovementBehaviour.REGISTRY.register(RopewaysBlocks.SNOW_GROOMER.get(), new SnowGroomerMovementBehaviour());
        BlockStressValues.IMPACTS.register(RopewaysBlocks.SNOW_CANNON_TURRET.get(), RopewaysConfig::snowCannonTurretStress);
        BlockStressValues.IMPACTS.register(RopewaysBlocks.TRANSFER_WHEEL.get(), RopewaysConfig::transferWheelStress);
        BlockStressValues.IMPACTS.register(RopewaysBlocks.SNOW_CANNON.get(), RopewaysConfig::snowCannonStress);
    }

    @SubscribeEvent
    private void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper helper = event.getExistingFileHelper();
        generator.addProvider(event.includeClient(), new RopewaysLanguageProvider(output));
        generator.addProvider(event.includeClient(), new RopewaysBlockModelProvider(output, helper));
        generator.addProvider(event.includeClient(), new RopewaysBlockStateProvider(output, helper));
        generator.addProvider(event.includeClient(), new RopewaysItemModelProvider(output, helper));
        generator.addProvider(event.includeServer(), new RopewaysRecipeProvider(output, event.getLookupProvider()));
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(RopewaysBlockLootProvider::new, LootContextParamSets.BLOCK)),
                event.getLookupProvider()));
        generator.addProvider(event.includeServer(), new RopewaysBlockTagsProvider(output, event.getLookupProvider(), helper));
    }

    private void levelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        RopewaySavedData.get(level).tick(level);
        ContraptionLinkPulses.tick(level);
    }

    private void rightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.isShiftKeyDown() && RailConnectionHandler.selection(event.getItemStack()) != null) {
            RailConnectionHandler.clearSelection(event.getLevel(), player, event.getItemStack());
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (!player.isShiftKeyDown() || !SheaveSupportHandler.handles(player, event.getHand())) return;
        if (SheaveSupportHandler.selection(event.getItemStack()) == null) return;
        SheaveSupportHandler.clearSelection(player, event.getLevel(), event.getItemStack());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private void rightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (SheaveSupportHandler.handles(event.getEntity(), event.getHand())) {
            if (!SheaveSupportHandler.use(event.getLevel(), event.getEntity(), event.getHand(), event.getPos())) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (RailConnectionHandler.use(event.getLevel(), event.getEntity(), event.getPos(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (!RopeConnectionHandler.isCableItem(event.getItemStack())) return;
        BlockPos wheel = RopeConnectionHandler.wheelAt(event.getLevel(), event.getPos());
        if (wheel == null) return;
        if (event.getLevel() instanceof ServerLevel level)
            RopeConnectionHandler.use(level, event.getEntity(), wheel, event.getItemStack());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
