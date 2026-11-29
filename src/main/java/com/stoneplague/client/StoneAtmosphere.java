package com.stoneplague.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stoneplague.Petrification;
import com.stoneplague.StonePlague;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.List;

/**
 * Taş canlı veya Taş Kalbi yakındayken ekran kenarları kararır.
 * Hepsi yalnızca bu oyuncunun istemcisinde çalışır.
 */
@EventBusSubscriber(modid = StonePlague.MODID, value = Dist.CLIENT)
public final class StoneAtmosphere {
    private StoneAtmosphere() {}

    public static final ResourceLocation VIGNETTE = StonePlague.id("textures/misc/stone_vignette.png");

    /** 0 = yakında taş canlı yok, 1 = burnunun dibinde. Yumuşatılmış. */
    private static float presence, presenceO;

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        presenceO = presence;
        if (player == null || mc.level == null || mc.isPaused()) return;

        float target = 0;
        if (!player.isSpectator() && player.isAlive()) {
            double range = ClientConfig.PRESENCE_RANGE.get();
            List<Mob> stones = mc.level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range),
                    Petrification::isPetrified);
            double nearest = Double.MAX_VALUE;
            for (Mob m : stones) nearest = Math.min(nearest, m.distanceTo(player));
            if (nearest <= range) {
                // 2 blok ve altı = tam yoğunluk
                target = (float) Mth.clamp(1.0 - (nearest - 2.0) / (range - 2.0), 0.0, 1.0);
            }
            // Taş Kalbi'ne yaklaştıkça da (28 blok içinde) kararma.
            for (net.minecraft.core.BlockPos h : com.stoneplague.block.StoneHeartBlockEntity.CLIENT_HEARTS) {
                double d = Math.sqrt(h.distToCenterSqr(player.position()));
                if (d < 28) target = Math.max(target, (float) Mth.clamp(1.0 - (d - 3.0) / 25.0, 0.0, 1.0));
            }
        }
        presence += (target - presence) * (target > presence ? 0.15F : 0.05F);
    }

    /** Ekran kenarı kararması (GUI katmanı, ClientEvents'te kaydedilir). */
    public static void renderVignette(GuiGraphics graphics, DeltaTracker delta) {
        if (!ClientConfig.SCREEN_DARKENING.get()) return;
        float pt = delta.getGameTimeDeltaPartialTick(false);
        float p = Mth.lerp(pt, presenceO, presence);
        float alpha = Mth.clamp(p * 0.8F, 0, 0.9F);
        if (alpha < 0.01F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        graphics.setColor(1, 1, 1, alpha);
        graphics.blit(VIGNETTE, 0, 0, w, h, 0, 0, 256, 256, 256, 256);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
