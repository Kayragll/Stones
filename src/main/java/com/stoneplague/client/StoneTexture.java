package com.stoneplague.client;

import com.stoneplague.StonePlague;
import net.minecraft.resources.ResourceLocation;

public final class StoneTexture {
    private StoneTexture() {}

    /** 32x32 taş deseninin 4x4 döşenmiş hali (128x128). */
    public static final ResourceLocation ATLAS = StonePlague.id("textures/entity/stone.png");
    /** Atlas'taki tek desen karosunun boyutu. */
    public static final int TILE_SIZE = 32;
}
