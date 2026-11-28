package com.stoneplague.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    public enum StoneStyle { CLASSIC, STATUE, MOSSY }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<StoneStyle> STYLE = B
            .comment("Taş canlıların görünümü: CLASSIC (klasik taş), STATUE (yıpranmış heykel taşı), MOSSY (yosunlu taş)")
            .defineEnum("stoneStyle", StoneStyle.STATUE);

    public static final ModConfigSpec SPEC = B.build();

    private ClientConfig() {}
}
