package com.stoneplague.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    /** tileSize: atlas'taki tek desen karosunun boyutu (atlas = 4x4 karo). */
    public enum StoneStyle {
        COBBLE(32), MOSSY(32), STATUE(64), CLASSIC(64);

        public final int tileSize;

        StoneStyle(int tileSize) {
            this.tileSize = tileSize;
        }
    }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<StoneStyle> STYLE = B
            .comment("Taş canlıların görünümü: COBBLE (taş), MOSSY (yosunlu taş), STATUE (yıpranmış heykel), CLASSIC (kabartmalı taş)")
            .defineEnum("stoneStyle", StoneStyle.COBBLE);

    public static final ModConfigSpec.BooleanValue PART_SHADING = B
            .comment("Her parçaya (kafa, kol, bacak...) hafif farklı ton ve yukarıdan aşağı koyulaşma ver; parçalar ayrı taş bloklar gibi görünür.")
            .define("partShading", true);

    public static final ModConfigSpec SPEC = B.build();

    private ClientConfig() {}
}
