package com.stoneplague.client;

import com.stoneplague.StonePlague;
import net.minecraft.resources.ResourceLocation;

public final class StoneTexture {
    /** Bütün taş canlıların modeline yapıştırılan tek texture. Değiştirmek için bu png'yi değiştir. */
    public static final ResourceLocation LOCATION = StonePlague.id("textures/entity/stone.png");

    private StoneTexture() {}
}
