package com.stoneplague.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue PART_SHADING = B
            .comment("Her parçaya (kafa, kol, bacak...) hafif farklı ton ve yukarıdan aşağı koyulaşma ver; parçalar ayrı taş bloklar gibi görünür.")
            .define("partShading", true);

    public static final ModConfigSpec.BooleanValue HEARTBEAT = B
            .comment("Taş canlı yaklaşınca kalp atışı sesi.")
            .define("heartbeat", true);

    public static final ModConfigSpec.BooleanValue SCREEN_DARKENING = B
            .comment("Taş canlı yakındayken ekran kenarlarında kararma.")
            .define("screenDarkening", true);

    public static final ModConfigSpec.BooleanValue CAMERA_SHAKE = B
            .comment("Taş canlı çok yakındayken hafif kamera titremesi.")
            .define("cameraShake", true);

    public static final ModConfigSpec.IntValue PRESENCE_RANGE = B
            .comment("Kalp atışı ve ekran efektlerinin başladığı mesafe (blok).")
            .defineInRange("presenceRange", 16, 4, 48);

    public static final ModConfigSpec SPEC = B.build();

    private ClientConfig() {}
}
