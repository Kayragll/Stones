package com.stoneplague.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue PART_SHADING = B
            .comment("Her parçaya (kafa, kol, bacak...) hafif farklı ton ve yukarıdan aşağı koyulaşma ver; parçalar ayrı taş bloklar gibi görünür.")
            .define("partShading", true);

    public static final ModConfigSpec.BooleanValue SCREEN_DARKENING = B
            .comment("Taş canlı yakındayken ekran kenarlarında kararma.")
            .define("screenDarkening", true);

    public static final ModConfigSpec.IntValue PRESENCE_RANGE = B
            .comment("Ekran kararmasının başladığı mesafe (blok).")
            .defineInRange("presenceRange", 16, 4, 48);

    public static final ModConfigSpec SPEC = B.build();

    private ClientConfig() {}
}
