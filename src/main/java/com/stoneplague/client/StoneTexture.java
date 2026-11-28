package com.stoneplague.client;

import com.stoneplague.StonePlague;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

public final class StoneTexture {
    private StoneTexture() {}

    public static ClientConfig.StoneStyle style() {
        try {
            return ClientConfig.STYLE.get();
        } catch (IllegalStateException notLoadedYet) {
            return ClientConfig.StoneStyle.COBBLE;
        }
    }

    /** Seçili stilin atlas texture'ı (desen karosunun 4x4 döşenmiş hali). */
    public static ResourceLocation atlas() {
        return StonePlague.id("textures/entity/stone_" + style().name().toLowerCase(Locale.ROOT) + ".png");
    }
}
