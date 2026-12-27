package com.godsandheroes.bolt.network;

import com.godsandheroes.bolt.GhBolt;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public record BoltClearPayload(boolean all, UUID owner) implements CustomPacketPayload {
    public static final Type<BoltClearPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GhBolt.MOD_ID, "clear"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoltClearPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBoolean(payload.all);
                if (!payload.all) {
                    UUIDUtil.STREAM_CODEC.encode(buf, payload.owner);
                }
            },
            buf -> {
                boolean all = buf.readBoolean();
                UUID owner = all ? BoltClearPayload.none() : UUIDUtil.STREAM_CODEC.decode(buf);
                return new BoltClearPayload(all, owner);
            }
    );

    public static BoltClearPayload clearAll() {
        return new BoltClearPayload(true, none());
    }

    public static BoltClearPayload clearOwner(UUID owner) {
        return new BoltClearPayload(false, owner);
    }

    private static UUID none() {
        return new UUID(0L, 0L);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
