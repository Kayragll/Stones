package com.stoneplague.client;

import com.stoneplague.StonePlague;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = StonePlague.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void guiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, StonePlague.id("stone_vignette"), StoneAtmosphere::renderVignette);
    }


    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(StonePlague.STONE_STATUE.get(), StoneStatueRenderer::new);
        event.registerEntityRenderer(StonePlague.GLOOM_STATUE.get(), GloomRenderer::new);
        event.registerEntityRenderer(StonePlague.PETRIFIED_GOLEM.get(), PetrifiedGolemRenderer::new);
    }
}
