package com.stoneplague.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.stoneplague.StonePlague;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Taş texture'ını her modelin kendi texture boyutunda döşer.
 * Böylece 64x32'lik bir inek modelinde desen gerilmez; pikseller vanilla ile aynı yoğunlukta, kare kalır.
 */
public final class StoneTexture {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Orijinal texture -> boyutu (w << 16 | h) */
    private static final Map<ResourceLocation, Integer> SIZE_CACHE = new HashMap<>();
    /** "stil_wxh" -> kayıtlı dinamik texture */
    private static final Map<String, ResourceLocation> TILED_CACHE = new HashMap<>();

    private StoneTexture() {}

    public static ResourceLocation baseTexture(ClientConfig.StoneStyle style) {
        return StonePlague.id("textures/entity/stone_" + style.name().toLowerCase(Locale.ROOT) + ".png");
    }

    private static ClientConfig.StoneStyle style() {
        try {
            return ClientConfig.STYLE.get();
        } catch (IllegalStateException notLoadedYet) {
            return ClientConfig.StoneStyle.STATUE;
        }
    }

    /** Render thread'de çağrılır: orijinal texture yerine kullanılacak taş texture'ını döner. */
    public static ResourceLocation forOriginal(ResourceLocation original) {
        ClientConfig.StoneStyle style = style();
        int size = SIZE_CACHE.computeIfAbsent(original, StoneTexture::readSize);
        int w = size >>> 16, h = size & 0xFFFF;
        String key = style.name() + "_" + w + "x" + h;
        ResourceLocation cached = TILED_CACHE.get(key);
        if (cached != null) return cached;
        ResourceLocation result = createTiled(style, w, h, key);
        TILED_CACHE.put(key, result);
        return result;
    }

    private static ResourceLocation createTiled(ClientConfig.StoneStyle style, int w, int h, String key) {
        ResourceLocation base = baseTexture(style);
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(base);
        if (res.isEmpty()) return base;
        try (InputStream in = res.get().open(); NativeImage tile = NativeImage.read(in)) {
            if (tile.getWidth() == w && tile.getHeight() == h) return base;
            NativeImage out = new NativeImage(w, h, false);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    out.setPixelRGBA(x, y, tile.getPixelRGBA(x % tile.getWidth(), y % tile.getHeight()));
                }
            }
            ResourceLocation id = StonePlague.id("dynamic/stone_" + key.toLowerCase(Locale.ROOT));
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(out));
            return id;
        } catch (Exception e) {
            LOGGER.warn("Taş texture'ı oluşturulamadı ({}), varsayılan kullanılıyor", key, e);
            return base;
        }
    }

    /** PNG başlığından genişlik/yüksekliği okur (tüm görüntüyü çözmeden). */
    private static int readSize(ResourceLocation texture) {
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (res.isPresent()) {
            try (InputStream in = res.get().open()) {
                byte[] header = in.readNBytes(24);
                if (header.length == 24 && header[12] == 'I' && header[13] == 'H' && header[14] == 'D' && header[15] == 'R') {
                    int w = ((header[16] & 0xFF) << 24) | ((header[17] & 0xFF) << 16) | ((header[18] & 0xFF) << 8) | (header[19] & 0xFF);
                    int h = ((header[20] & 0xFF) << 24) | ((header[21] & 0xFF) << 16) | ((header[22] & 0xFF) << 8) | (header[23] & 0xFF);
                    if (w > 0 && h > 0 && w <= 4096 && h <= 4096) return (w << 16) | h;
                }
            } catch (Exception ignored) {
            }
        }
        return (64 << 16) | 64;
    }

    /** Kaynak paketleri yeniden yüklenince önbelleği temizle. */
    public static void clearCache() {
        SIZE_CACHE.clear();
        TILED_CACHE.values().forEach(id -> {
            if (id.getPath().startsWith("dynamic/")) Minecraft.getInstance().getTextureManager().release(id);
        });
        TILED_CACHE.clear();
    }
}
