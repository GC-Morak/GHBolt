package com.godsandheroes.bolt.network;

import com.godsandheroes.bolt.GhBolt;
import com.godsandheroes.bolt.effect.BoltEffect;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record BoltSyncPayload(BoltEffect effect) implements CustomPacketPayload {
    public static final Type<BoltSyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GhBolt.MOD_ID, "sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoltSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> payload.effect.write(buf),
            buf -> new BoltSyncPayload(BoltEffect.read(buf))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
