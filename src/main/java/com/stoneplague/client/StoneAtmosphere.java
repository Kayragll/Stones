package com.stoneplague.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stoneplague.Petrification;
import com.stoneplague.StonePlague;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.List;

/**
 * Taş canlı yakındayken atmosfer: kalp atışı, ekran kenarı kararması, kamera titremesi.
 * Hepsi yalnızca bu oyuncunun istemcisinde çalışır.
 */
@EventBusSubscriber(modid = StonePlague.MODID, value = Dist.CLIENT)
public final class StoneAtmosphere {
    private StoneAtmosphere() {}

    public static final ResourceLocation VIGNETTE = StonePlague.id("textures/misc/stone_vignette.png");
    private static final RandomSource RANDOM = RandomSource.create();

    /** 0 = yakında taş canlı yok, 1 = burnunun dibinde. Yumuşatılmış. */
    private static float presence, presenceO;
    /** Kalp atışında kısa süreli kararma darbesi. */
    private static float pulse, pulseO;
    private static int ticksToBeat;

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        presenceO = presence;
        pulseO = pulse;
        pulse *= 0.82F;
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
            // Taş Kalbi'ne yaklaştıkça da (28 blok içinde) kalp atışı ve kararma.
            for (net.minecraft.core.BlockPos h : com.stoneplague.block.StoneHeartBlockEntity.CLIENT_HEARTS) {
                double d = Math.sqrt(h.distToCenterSqr(player.position()));
                if (d < 28) target = Math.max(target, (float) Mth.clamp(1.0 - (d - 3.0) / 25.0, 0.0, 1.0));
            }
        }
        presence += (target - presence) * (target > presence ? 0.15F : 0.05F);

        if (presence > 0.02F && ClientConfig.HEARTBEAT.get()) {
            if (--ticksToBeat <= 0) {
                float p = presence;
                // uzakta ~70 nabız, dipte ~150 nabız
                ticksToBeat = Math.round(Mth.lerp(p, 17, 8));
                mc.getSoundManager().play(new SimpleSoundInstance(StonePlague.HEARTBEAT.get().getLocation(),
                        SoundSource.HOSTILE, 0.25F + 0.75F * p, 0.92F + 0.16F * p, RANDOM, false, 0,
                        SoundInstance.Attenuation.NONE, 0, 0, 0, true));
                pulse = Math.max(pulse, p);
            }
        } else {
            ticksToBeat = 0;
        }
    }

    /** Ekran kenarı kararması (GUI katmanı, ClientEvents'te kaydedilir). */
    public static void renderVignette(GuiGraphics graphics, DeltaTracker delta) {
        if (!ClientConfig.SCREEN_DARKENING.get()) return;
        float pt = delta.getGameTimeDeltaPartialTick(false);
        float p = Mth.lerp(pt, presenceO, presence);
        float beat = Mth.lerp(pt, pulseO, pulse);
        float alpha = Mth.clamp(p * 0.75F + beat * 0.18F, 0, 0.92F);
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

    /** Çok yakındayken hafif titreme. */
    @SubscribeEvent
    public static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!ClientConfig.CAMERA_SHAKE.get()) return;
        float p = Mth.lerp((float) event.getPartialTick(), presenceO, presence);
        float strength = Mth.clamp((p - 0.55F) / 0.45F, 0, 1);
        if (strength <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float t = (mc.player.tickCount + (float) event.getPartialTick()) * 0.9F;
        float amp = strength * strength * 0.9F; // derece
        event.setYaw(event.getYaw() + amp * (Mth.sin(t * 2.3F) * 0.6F + Mth.sin(t * 5.1F) * 0.4F));
        event.setPitch(event.getPitch() + amp * (Mth.sin(t * 2.9F + 1.3F) * 0.6F + Mth.sin(t * 6.7F) * 0.4F));
        event.setRoll(event.getRoll() + amp * 0.8F * Mth.sin(t * 1.7F + 0.5F));
    }
}
