package com.stoneplague.network;

import com.stoneplague.StonePlague;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sunucu -> istemci: göz kuruluğu ve kırpma durumu (gösterge için). */
public record BlinkSyncPayload(int dryness, int max, int blinkTicks) implements CustomPacketPayload {
    public static final Type<BlinkSyncPayload> TYPE = new Type<>(StonePlague.id("blink_sync"));

    public static final StreamCodec<ByteBuf, BlinkSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BlinkSyncPayload::dryness,
            ByteBufCodecs.VAR_INT, BlinkSyncPayload::max,
            ByteBufCodecs.VAR_INT, BlinkSyncPayload::blinkTicks,
            BlinkSyncPayload::new);

    /** İstemcide son alınan değerler (sadece istemci okur). */
    public static volatile BlinkSyncPayload latest = new BlinkSyncPayload(0, 1, 0);
    public static volatile long receivedAtTick;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BlinkSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            latest = payload;
            receivedAtTick = context.player().tickCount;
        });
    }
}
