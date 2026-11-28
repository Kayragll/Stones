package com.stoneplague.network;

import com.stoneplague.Blink;
import com.stoneplague.StonePlague;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** İstemci -> sunucu: oyuncu göz kırpma tuşuna bastı. */
public record BlinkRequestPayload() implements CustomPacketPayload {
    public static final Type<BlinkRequestPayload> TYPE = new Type<>(StonePlague.id("blink_request"));
    public static final StreamCodec<ByteBuf, BlinkRequestPayload> STREAM_CODEC = StreamCodec.unit(new BlinkRequestPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BlinkRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp) Blink.blink(sp);
        });
    }
}
