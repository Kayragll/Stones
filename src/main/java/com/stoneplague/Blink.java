package com.stoneplague;

import com.stoneplague.network.BlinkSyncPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Göz kırpma: yakında taş canlı varken gözler kurur; dolunca oyuncu otomatik göz kırpar.
 * Kırpma sırasında oyuncu hiçbir şey göremez -> taş canlılar hareket edebilir.
 * Oyuncu tuşla istediği an kırpıp sayacı sıfırlayabilir.
 */
public final class Blink {
    private Blink() {}

    /** Kaydedilmeyen oyuncu durumu. */
    public static final class State {
        public int dryness;
        public int blinkTicks;
        boolean near;
        int lastSentDryness = -1;
        int lastSentBlink = -1;
    }

    public static boolean isBlinking(Player player) {
        return player.getData(StonePlague.BLINK_STATE).blinkTicks > 0;
    }

    public static void tick(ServerPlayer player) {
        State b = player.getData(StonePlague.BLINK_STATE);
        int interval = Config.BLINK_INTERVAL.get();
        if (b.blinkTicks > 0) b.blinkTicks--;

        if (interval <= 0 || player.isSpectator() || !player.isAlive()) {
            b.dryness = 0;
        } else {
            if (player.tickCount % 10 == 0) {
                double r = Config.BLINK_SENSE_RANGE.get();
                b.near = !player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(r),
                        m -> Petrification.isPetrified(m) && m.distanceToSqr(player) <= r * r).isEmpty();
            }
            if (b.near) {
                if (b.blinkTicks == 0 && ++b.dryness >= interval) blink(player);
            } else {
                b.dryness = Math.max(0, b.dryness - 4);
            }
        }
        sync(player, b, false);
    }

    /** Göz kırp (otomatik ya da tuşla). */
    public static void blink(ServerPlayer player) {
        State b = player.getData(StonePlague.BLINK_STATE);
        if (b.blinkTicks > 0) return;
        b.blinkTicks = Config.BLINK_DURATION.get();
        b.dryness = 0;
        sync(player, b, true);
    }

    private static void sync(ServerPlayer player, State b, boolean force) {
        boolean blinkChanged = (b.blinkTicks > 0 ? 1 : 0) != b.lastSentBlink;
        boolean dryChanged = Math.abs(b.dryness - b.lastSentDryness) >= 4 || (b.dryness == 0) != (b.lastSentDryness == 0);
        if (player.connection == null || !player.connection.hasChannel(BlinkSyncPayload.TYPE)) return;
        if (force || blinkChanged || dryChanged) {
            b.lastSentBlink = b.blinkTicks > 0 ? 1 : 0;
            b.lastSentDryness = b.dryness;
            PacketDistributor.sendToPlayer(player,
                    new BlinkSyncPayload(b.dryness, Math.max(1, Config.BLINK_INTERVAL.get()), b.blinkTicks));
        }
    }
}
