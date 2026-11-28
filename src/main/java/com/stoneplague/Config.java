package com.stoneplague;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue NATURAL_SPAWN_CHANCE = B
            .comment("Doğal spawn olan bir canlının taşlaşmış olarak doğma ihtimali (0.0 - 1.0).")
            .defineInRange("naturalSpawnChance", 0.02, 0.0, 1.0);
    public static final ModConfigSpec.IntValue NATURAL_SPAWN_NEARBY_CAP = B
            .comment("64 blok içinde bu kadar taş canlı varsa yenisi doğal olarak doğmaz (bulaşma yine devam eder).")
            .defineInRange("naturalSpawnNearbyCap", 8, 0, 1000);
    public static final ModConfigSpec.DoubleValue HUNT_RANGE = B
            .comment("Taş canlıların avlarını arayacağı mesafe (blok).")
            .defineInRange("huntRange", 24.0, 4.0, 128.0);
    public static final ModConfigSpec.DoubleValue MOVE_SPEED = B
            .comment("Bakılmadığında hareket hızı (blok/saniye), her taş canlı için aynı.",
                    "Referans: oyuncu yürüme ~4.3, koşma ~5.6.")
            .defineInRange("moveSpeed", 7.0, 0.5, 40.0);
    public static final ModConfigSpec.DoubleValue SWIM_SPEED_FACTOR = B
            .comment("Su canlılarının hızı = moveSpeed x bu değer.")
            .defineInRange("swimSpeedFactor", 0.8, 0.1, 5.0);
    public static final ModConfigSpec.DoubleValue OBSERVE_HALF_ANGLE = B
            .comment("Oyuncunun bakış yönünden kaç derecelik açıya kadar olan taş canlılar 'görülmüş' sayılır.",
                    "Ekranın biraz dışını da kapsaması için 60 önerilir.")
            .defineInRange("observeHalfAngle", 60.0, 10.0, 90.0);
    public static final ModConfigSpec.DoubleValue OBSERVE_RANGE = B
            .comment("Oyuncunun taş canlıları dondurabileceği maksimum mesafe (blok).")
            .defineInRange("observeRange", 96.0, 8.0, 256.0);
    public static final ModConfigSpec.BooleanValue BLINDNESS_BREAKS_GAZE = B
            .comment("Körlük/Karanlık efekti olan oyuncular taş canlıları donduramaz.")
            .define("blindnessBreaksGaze", true);
    public static final ModConfigSpec.BooleanValue PETRIFY_PLAYERS = B
            .comment("Taş canlı oyuncuya dokunursa oyuncu ölüp taş heykele dönüşür.")
            .define("petrifyPlayers", true);
    public static final ModConfigSpec.DoubleValue PICKAXE_DAMAGE_MULTIPLIER = B
            .comment("Kazma ile verilen hasar çarpanı.")
            .defineInRange("pickaxeDamageMultiplier", 2.0, 0.1, 100.0);


    // ---- Karanlık & ışık ----
    public static final ModConfigSpec.IntValue MIN_LIGHT_TO_SEE = B
            .comment("Bir taş canlının görülebilmesi için bulunduğu yerdeki minimum ışık seviyesi (0-15).",
                    "Ay ışıklı açık gece = 4, meşale yanı = 13-14. Bunun altındaki karanlıkta taş canlılar bakılsa bile hareket eder.")
            .defineInRange("minLightToSee", 5, 0, 15);
    public static final ModConfigSpec.DoubleValue HAND_LIGHT_RADIUS = B
            .comment("Elinde meşale/fener gibi ışık saçan bir blok tutan oyuncu bu mesafe içini karanlıkta da görür (blok).")
            .defineInRange("handLightRadius", 7.0, 0.0, 32.0);
    public static final ModConfigSpec.BooleanValue EXTINGUISH_LIGHTS = B
            .comment("Taş canlılar kimse bakmazken yakındaki meşale, fener, mum ve kamp ateşlerini söndürür (mobGriefing kuralına da uyar).")
            .define("extinguishLights", true);
    public static final ModConfigSpec.IntValue EXTINGUISH_RADIUS = B
            .comment("Söndürmek için ışık arama mesafesi (blok).")
            .defineInRange("extinguishRadius", 6, 1, 16);

    // ---- Göz kırpma ----
    public static final ModConfigSpec.IntValue BLINK_INTERVAL = B
            .comment("Yakında taş canlı varken gözler bu kadar tick'te kurur ve oyuncu otomatik göz kırpar (20 tick = 1 sn). 0 = kapalı.")
            .defineInRange("blinkInterval", 200, 0, 12000);
    public static final ModConfigSpec.IntValue BLINK_DURATION = B
            .comment("Göz kırpma süresi (tick). Bu sürede oyuncu hiçbir şey göremez.")
            .defineInRange("blinkDuration", 6, 1, 40);
    public static final ModConfigSpec.DoubleValue BLINK_SENSE_RANGE = B
            .comment("Gözlerin kurumaya başlaması için taş canlının ne kadar yakında olması gerektiği (blok).")
            .defineInRange("blinkSenseRange", 24.0, 4.0, 128.0);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
