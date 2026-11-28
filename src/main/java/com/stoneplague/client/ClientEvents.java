package com.stoneplague.client;

import com.stoneplague.StonePlague;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = StonePlague.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void guiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, StonePlague.id("stone_vignette"), StoneAtmosphere::renderVignette);
        event.registerAbove(StonePlague.id("stone_vignette"), StonePlague.id("eyelids"), BlinkHud::renderEyelids);
        event.registerAboveAll(StonePlague.id("blink_indicator"), BlinkHud::renderIndicator);
    }

    @SubscribeEvent
    public static void keyMappings(RegisterKeyMappingsEvent event) {
        event.register(BlinkHud.BLINK_KEY);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(StonePlague.STONE_STATUE.get(), StoneStatueRenderer::new);
    }
}
