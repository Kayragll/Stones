package com.stoneplague.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.stoneplague.StonePlague;
import com.stoneplague.network.BlinkRequestPayload;
import com.stoneplague.network.BlinkSyncPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Göz kırpma göstergesi (sol alt köşe), göz kapağı efekti ve göz kırpma tuşu. */
@EventBusSubscriber(modid = StonePlague.MODID, value = Dist.CLIENT)
public final class BlinkHud {
    private BlinkHud() {}

    public static final ResourceLocation EYE = StonePlague.id("textures/gui/eye.png");

    public static final KeyMapping BLINK_KEY = new KeyMapping("key.stoneplague.blink",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.stoneplague");

    /** Gösterge görünürlüğü (yumuşak belirme/kaybolma). */
    private static float shown, shownO;

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (BLINK_KEY.consumeClick()) {
            if (mc.player != null && mc.getConnection() != null) PacketDistributor.sendToServer(new BlinkRequestPayload());
        }
        shownO = shown;
        boolean active = mc.player != null && (BlinkSyncPayload.latest.dryness() > 0 || remainingBlink(mc, 0) > 0);
        shown += ((active ? 1F : 0F) - shown) * 0.2F;
    }

    /** Kalan kırpma süresi (tick, kesirli). */
    private static float remainingBlink(Minecraft mc, float partial) {
        BlinkSyncPayload p = BlinkSyncPayload.latest;
        if (p.blinkTicks() <= 0 || mc.player == null) return 0;
        float elapsed = mc.player.tickCount - BlinkSyncPayload.receivedAtTick + partial;
        return p.blinkTicks() - elapsed;
    }

    /** Göz kapakları: ekranın üstünden ve altından kapanan siyah perdeler. */
    public static void renderEyelids(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        float pt = delta.getGameTimeDeltaPartialTick(false);
        float remaining = remainingBlink(mc, pt);
        int total = Math.max(1, BlinkSyncPayload.latest.blinkTicks());
        if (remaining <= 0) return;
        float elapsed = total - remaining;
        // 2 tick'te kapan, kapalı kal, son 2 tick'te açıl
        float closed = Mth.clamp(Math.min(elapsed / 2F, remaining / 2F), 0F, 1F);
        int w = g.guiWidth(), h = g.guiHeight();
        int lid = Math.round(h / 2F * closed) + (closed >= 1F ? 1 : 0);
        g.fill(0, 0, w, lid, 0xFF050505);
        g.fill(0, h - lid, w, h, 0xFF050505);
    }

    /** Sol alt köşede göz simgesi + kuruluk çubuğu. */
    public static void renderIndicator(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        float pt = delta.getGameTimeDeltaPartialTick(false);
        float vis = Mth.lerp(pt, shownO, shown);
        if (vis < 0.03F) return;

        BlinkSyncPayload p = BlinkSyncPayload.latest;
        float dry = Mth.clamp(p.dryness() / (float) p.max(), 0F, 1F);
        boolean blinking = remainingBlink(mc, pt) > 0;
        int frame = blinking ? 2 : (dry > 0.8F ? 1 : 0);

        int x = 6, y = g.guiHeight() - 22;
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, vis);
        g.blit(EYE, x, y, frame * 16, 0, 16, 16, 48, 16);
        g.setColor(1, 1, 1, 1);

        // Çubuk: yeşil -> sarı -> kırmızı, sona doğru yanıp söner
        int bx = x + 19, by = y + 6, bw = 40, bh = 4;
        int a = (int) (vis * 200) << 24;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, a | 0x101010);
        int fillW = Math.round(bw * dry);
        int rgb = barColor(dry);
        if (dry > 0.85F && (mc.player.tickCount / 3) % 2 == 0) rgb = 0xFFFFFF;
        if (fillW > 0) g.fill(bx, by, bx + fillW, by + bh, ((int) (vis * 255) << 24) | rgb);
        if (dry > 0.6F) {
            g.drawString(mc.font, BLINK_KEY.getTranslatedKeyMessage(), bx + bw + 4, by - 2,
                    ((int) (vis * 255) << 24) | 0xDDDDDD, true);
        }
        RenderSystem.disableBlend();
    }

    private static int barColor(float t) {
        int r, gg;
        if (t < 0.5F) { r = (int) (90 + 330 * t); gg = 200; }
        else { r = 255; gg = (int) (200 * (1 - (t - 0.5F) * 2)); }
        return (Math.min(255, r) << 16) | (Math.max(0, gg) << 8) | 40;
    }
}
