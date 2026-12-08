package net.liukrast.ropeways;

import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;
import com.simibubi.create.content.contraptions.render.ContraptionVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import net.createmod.ponder.foundation.PonderIndex;
import net.liukrast.ropeways.client.BullwheelStructureClientExtensions;
import net.liukrast.ropeways.client.ClientRopeways;
import net.liukrast.ropeways.client.IronSeatClient;
import net.liukrast.ropeways.client.RopePlacementPreview;
import net.liukrast.ropeways.client.SheaveCurvePreview;
import net.liukrast.ropeways.client.ponder.RopewaysPonderPlugin;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysEntityTypes;
import net.liukrast.ropeways.registry.RopewaysPartialModels;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "ropeways", dist = Dist.CLIENT)
public class RopewaysClient {
    public RopewaysClient(IEventBus bus) {
        bus.register(this);
        bus.addListener(RopewaysBlockEntityTypes::registerRenderers);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::clientTick);
        RopewaysPartialModels.init();
        PonderIndex.addPlugin(new RopewaysPonderPlugin());
    }

    private void clientTick(ClientTickEvent.Post event) {
        ClientRopeways.tick();
        RopePlacementPreview.tick();
        SheaveCurvePreview.tick();
        IronSeatClient.tick();
    }

    @SubscribeEvent
    private void fmlClientSetup(FMLClientSetupEvent event) {
        SimpleEntityVisualizer.builder(RopewaysEntityTypes.ROPEWAY_CONTRAPTION.get())
                .factory(ContraptionVisual::new)
                .skipVanillaRender(entity -> false)
                .apply();
    }

    @SubscribeEvent
    private void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerBlock(new BullwheelStructureClientExtensions(), RopewaysBlocks.BULLWHEEL_STRUCTURE.get());
    }

    @SubscribeEvent
    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RopewaysEntityTypes.ROPEWAY_CONTRAPTION.get(), ContraptionEntityRenderer::new);
    }
}
