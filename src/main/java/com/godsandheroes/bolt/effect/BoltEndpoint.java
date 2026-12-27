package com.godsandheroes.bolt.effect;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public final class BoltEndpoint {
    public final boolean entity;
    public final UUID entityId;
    public final Vec3 position;
    public final Vec3 offset;

    private BoltEndpoint(boolean entity, UUID entityId, Vec3 position, Vec3 offset) {
        this.entity = entity;
        this.entityId = entityId;
        this.position = position;
        this.offset = offset;
    }

    public static BoltEndpoint ofEntity(UUID entityId, Vec3 offset) {
        return new BoltEndpoint(true, entityId, Vec3.ZERO, offset);
    }

    public static BoltEndpoint ofPosition(Vec3 position) {
        return new BoltEndpoint(false, new UUID(0L, 0L), position, Vec3.ZERO);
    }

    public BoltEndpoint withOffset(Vec3 offset) {
        if (!entity) {
            return this;
        }
        return ofEntity(entityId, offset);
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(entity);
        if (entity) {
            UUIDUtil.STREAM_CODEC.encode(buf, entityId);
            Vec3.STREAM_CODEC.encode(buf, offset);
        } else {
            Vec3.STREAM_CODEC.encode(buf, position);
        }
    }

    public static BoltEndpoint read(RegistryFriendlyByteBuf buf) {
        boolean entity = buf.readBoolean();
        if (entity) {
            UUID id = UUIDUtil.STREAM_CODEC.decode(buf);
            Vec3 offset = Vec3.STREAM_CODEC.decode(buf);
            return ofEntity(id, offset);
        }
        return ofPosition(Vec3.STREAM_CODEC.decode(buf));
    }
}
