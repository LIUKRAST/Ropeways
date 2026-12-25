package net.liukrast.ropeways;

import net.liukrast.ropeways.client.TransferRailPreview;
import net.liukrast.ropeways.client.renderer.TransferRailRenderer;
import net.liukrast.ropeways.client.PrinterPreview;
import net.liukrast.ropeways.client.SnowCannonTargetHandler;
import net.liukrast.ropeways.client.particle.SnowShotParticle;
import net.liukrast.ropeways.registry.RopewaysParticleTypes;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.liukrast.ropeways.client.VirtualSheaveInteraction;
import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;
import com.simibubi.create.content.contraptions.render.ContraptionVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.liukrast.ropeways.client.BullwheelStructureClientExtensions;
import net.liukrast.ropeways.client.ClientRopeways;
import net.liukrast.ropeways.client.IronSeatClient;
import net.liukrast.ropeways.client.RopewayAmbience;
import net.liukrast.ropeways.client.renderer.blockentity.RopeRenderer;
import net.liukrast.ropeways.client.PisteMarkerOutline;
import net.liukrast.ropeways.client.RopePlacementPreview;
import net.liukrast.ropeways.client.SheaveCurvePreview;
import net.liukrast.ropeways.client.SheaveSupportPreview;
import net.liukrast.ropeways.client.ponder.RopewaysPonderPlugin;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysEntityTypes;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.liukrast.blocknet.api.client.BlockNetIcon;
import net.liukrast.blocknet.api.client.RegisterBlockNetVisualsEvent;
import net.liukrast.ropeways.client.gui.ConfirmMenu;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.liukrast.ropeways.client.gui.GripStyleIcon;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.block.state.properties.GripStyle;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

@Mod(value = "ropeways", dist = Dist.CLIENT)
public class RopewaysClient {
    public RopewaysClient(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.register(this);
        bus.addListener(RopewaysBlockEntityTypes::registerRenderers);
        bus.addListener(RopewaysClient::registerBlockNetVisuals);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::clientTick);
        NeoForge.EVENT_BUS.addListener(VirtualSheaveInteraction::onClickInput);
        NeoForge.EVENT_BUS.addListener(VirtualSheaveInteraction::renderOutline);
        NeoForge.EVENT_BUS.addListener(VirtualSheaveInteraction::renderDiagonalOutline);
        NeoForge.EVENT_BUS.addListener(PisteMarkerOutline::render);
        NeoForge.EVENT_BUS.addListener(RopeRenderer::renderUnloaded);
        NeoForge.EVENT_BUS.addListener(TransferRailRenderer::render);
        NeoForge.EVENT_BUS.addListener(SnowCannonTargetHandler::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(SnowCannonTargetHandler::onLeftClickBlock);
        RopewaysPartialModels.init();
        PonderIndex.addPlugin(new RopewaysPonderPlugin());
    }

    private static void registerBlockNetVisuals(RegisterBlockNetVisualsEvent event) {
        event.registerIcon(CableGripBlockEntity.SETTINGS, BlockNetIcon.item(() -> RopewaysBlocks.CABLE_GRIPS.get(DyeColor.WHITE).get()));
        event.registerEnumIcons(GripStyle.class, GripStyleIcon::new);
        event.registerMenu(RopewaysBlockEntityTypes.CABLE_GRIP.get(), (grip, settings) -> new ConfirmMenu());
        event.registerIcon(BullwheelBlockEntity.SETTINGS, BlockNetIcon.item(() -> RopewaysBlocks.BULLWHEELS.get(DyeColor.WHITE).get()));
        event.registerMenu(RopewaysBlockEntityTypes.BULLWHEEL.get(), (wheel, settings) -> new ConfirmMenu());
    }

    private void clientTick(ClientTickEvent.Post event) {
        ClientRopeways.tick();
        PrinterPreview.tick();
        RopePlacementPreview.tick();
        TransferRailPreview.tick();
        SheaveCurvePreview.tick();
        SheaveSupportPreview.tick();
        IronSeatClient.tick();
        RopewayAmbience.tick();
        VirtualSheaveInteraction.tick();
        SnowCannonTargetHandler.tick();
    }

    @SubscribeEvent
    private void fmlClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(RopewaysClient::registerTooltips);
        SimpleEntityVisualizer.builder(RopewaysEntityTypes.ROPEWAY_CONTRAPTION.get())
                .factory(ContraptionVisual::new)
                .skipVanillaRender(entity -> false)
                .apply();
    }

    private static void registerTooltips() {
        tooltip(RopewaysBlocks.CABLE_CAR_CONTROLS.get().asItem(), null);
        tooltip(RopewaysBlocks.SNOW_GROOMER.get().asItem(), null);
        RopewaysBlocks.IRON_SEATS.values().forEach(block -> tooltip(block.get().asItem(), "block.ropeways.iron_seat"));
    }

    private static void tooltip(Item item, @Nullable String key) {
        if (key != null) ItemDescription.useKey(item, key);
        TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE));
    }

    @SubscribeEvent
    private void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerBlock(new BullwheelStructureClientExtensions(), RopewaysBlocks.BULLWHEEL_STRUCTURE.get());
    }

    @SubscribeEvent
    private void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(RopewaysParticleTypes.SNOW_SHOT.get(), SnowShotParticle.Provider::new);
    }

    @SubscribeEvent
    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RopewaysEntityTypes.ROPEWAY_CONTRAPTION.get(), ContraptionEntityRenderer::new);
    }
}
