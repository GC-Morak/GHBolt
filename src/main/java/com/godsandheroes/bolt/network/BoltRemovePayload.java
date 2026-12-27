package com.godsandheroes.bolt.network;

import com.godsandheroes.bolt.GhBolt;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public record BoltRemovePayload(UUID owner, String id) implements CustomPacketPayload {
    public static final Type<BoltRemovePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GhBolt.MOD_ID, "remove"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoltRemovePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC,
            BoltRemovePayload::owner,
            ByteBufCodecs.STRING_UTF8,
            BoltRemovePayload::id,
            BoltRemovePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
