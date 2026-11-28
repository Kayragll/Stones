package com.stoneplague.network;

import com.stoneplague.StonePlague;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sunucu -> istemci: bir canlının taşlaşma durumunu bildirir (texture için). */
public record PetrifiedSyncPayload(int entityId, boolean petrified) implements CustomPacketPayload {
    public static final Type<PetrifiedSyncPayload> TYPE = new Type<>(StonePlague.id("petrified_sync"));

    public static final StreamCodec<ByteBuf, PetrifiedSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PetrifiedSyncPayload::entityId,
            ByteBufCodecs.BOOL, PetrifiedSyncPayload::petrified,
            PetrifiedSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PetrifiedSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Entity entity = context.player().level().getEntity(payload.entityId());
            if (entity != null) {
                entity.setData(StonePlague.PETRIFIED, payload.petrified());
            }
        });
    }
}
