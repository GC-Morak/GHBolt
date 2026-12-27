package com.godsandheroes.bolt.effect;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public final class BoltEffect {
    public String id;
    public UUID owner;
    public Identifier dimension;
    public BoltShape shape;
    public int color;
    public int core;
    public float thickness;
    public float opacity;
    public float jitter;
    public int updateRate;
    public int duration;
    public int fadeIn;
    public int fadeOut;
    public long seed;
    public long createdAt;
    public long fadeOutStart = -1L;

    public String borderMode = "chunks";
    public int radius = 2;
    public String anchor = "chunk";
    public UUID entityId;
    public int layers = 5;
    public int strands = 2;
    public boolean followY = true;
    public int chunkX;
    public int chunkZ;
    public double originX;
    public double originY;
    public double originZ;

    public int lifetime = 10;
    public float minSpeed = 0.08f;

    public BoltEndpoint from;
    public BoltEndpoint to;

    public float domeRadius = 2f;
    public float radiusEnd = 2f;
    public float cubeRadius = 4f;
    public int grow = -1;
    public boolean radiusSpecified;
    public boolean radiusEndSpecified;

    public String key() {
        return BoltIds.key(owner, id);
    }

    public boolean attachedTo(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        if (entityId != null && entityId.equals(uuid) && (shape == BoltShape.FOLLOW || shape == BoltShape.AURA
                || shape == BoltShape.DOME
                || (shape == BoltShape.CUBE && "entity".equals(anchor))
                || (shape == BoltShape.BORDER && "entity".equals(anchor)))) {
            return true;
        }
        if (shape == BoltShape.BEAM) {
            return (from != null && from.entity && uuid.equals(from.entityId))
                    || (to != null && to.entity && uuid.equals(to.entityId));
        }
        return shape == BoltShape.BORDER && entityId != null && entityId.equals(uuid);
    }

    public int remainingTicks(long gameTime) {
        if (duration <= 0) {
            return -1;
        }
        long age = gameTime - createdAt;
        return (int) Math.max(0, duration - age);
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(id);
        UUIDUtil.STREAM_CODEC.encode(buf, owner);
        Identifier.STREAM_CODEC.encode(buf, dimension);
        buf.writeUtf(shape.commandName());
        buf.writeInt(color);
        buf.writeInt(core);
        buf.writeFloat(thickness);
        buf.writeFloat(opacity);
        buf.writeFloat(jitter);
        buf.writeVarInt(updateRate);
        buf.writeVarInt(duration);
        buf.writeVarInt(fadeIn);
        buf.writeVarInt(fadeOut);
        buf.writeLong(seed);
        buf.writeLong(createdAt);
        buf.writeLong(fadeOutStart);
        buf.writeUtf(borderMode);
        buf.writeVarInt(radius);
        buf.writeUtf(anchor);
        buf.writeBoolean(entityId != null);
        if (entityId != null) {
            UUIDUtil.STREAM_CODEC.encode(buf, entityId);
        }
        buf.writeVarInt(layers);
        buf.writeVarInt(strands);
        buf.writeBoolean(followY);
        buf.writeInt(chunkX);
        buf.writeInt(chunkZ);
        buf.writeDouble(originX);
        buf.writeDouble(originY);
        buf.writeDouble(originZ);
        buf.writeVarInt(lifetime);
        buf.writeFloat(minSpeed);
        buf.writeBoolean(from != null);
        if (from != null) {
            from.write(buf);
        }
        buf.writeBoolean(to != null);
        if (to != null) {
            to.write(buf);
        }
        buf.writeFloat(domeRadius);
        buf.writeFloat(radiusEnd);
        buf.writeFloat(cubeRadius);
        buf.writeVarInt(grow);
    }

    public static BoltEffect read(RegistryFriendlyByteBuf buf) {
        BoltEffect effect = new BoltEffect();
        effect.id = buf.readUtf();
        effect.owner = UUIDUtil.STREAM_CODEC.decode(buf);
        effect.dimension = Identifier.STREAM_CODEC.decode(buf);
        effect.shape = BoltShape.byName(buf.readUtf());
        effect.color = buf.readInt();
        effect.core = buf.readInt();
        effect.thickness = buf.readFloat();
        effect.opacity = buf.readFloat();
        effect.jitter = buf.readFloat();
        effect.updateRate = buf.readVarInt();
        effect.duration = buf.readVarInt();
        effect.fadeIn = buf.readVarInt();
        effect.fadeOut = buf.readVarInt();
        effect.seed = buf.readLong();
        effect.createdAt = buf.readLong();
        effect.fadeOutStart = buf.readLong();
        effect.borderMode = buf.readUtf();
        effect.radius = buf.readVarInt();
        effect.anchor = buf.readUtf();
        if (buf.readBoolean()) {
            effect.entityId = UUIDUtil.STREAM_CODEC.decode(buf);
        }
        effect.layers = buf.readVarInt();
        effect.strands = buf.readVarInt();
        effect.followY = buf.readBoolean();
        effect.chunkX = buf.readInt();
        effect.chunkZ = buf.readInt();
        effect.originX = buf.readDouble();
        effect.originY = buf.readDouble();
        effect.originZ = buf.readDouble();
        effect.lifetime = buf.readVarInt();
        effect.minSpeed = buf.readFloat();
        if (buf.readBoolean()) {
            effect.from = BoltEndpoint.read(buf);
        }
        if (buf.readBoolean()) {
            effect.to = BoltEndpoint.read(buf);
        }
        effect.domeRadius = buf.readFloat();
        effect.radiusEnd = buf.readFloat();
        effect.cubeRadius = buf.readFloat();
        effect.grow = buf.readVarInt();
        return effect;
    }

    public BoltEffect copy() {
        BoltEffect copy = new BoltEffect();
        copy.id = id;
        copy.owner = owner;
        copy.dimension = dimension;
        copy.shape = shape;
        copy.color = color;
        copy.core = core;
        copy.thickness = thickness;
        copy.opacity = opacity;
        copy.jitter = jitter;
        copy.updateRate = updateRate;
        copy.duration = duration;
        copy.fadeIn = fadeIn;
        copy.fadeOut = fadeOut;
        copy.seed = seed;
        copy.createdAt = createdAt;
        copy.fadeOutStart = fadeOutStart;
        copy.borderMode = borderMode;
        copy.radius = radius;
        copy.anchor = anchor;
        copy.entityId = entityId;
        copy.layers = layers;
        copy.strands = strands;
        copy.followY = followY;
        copy.chunkX = chunkX;
        copy.chunkZ = chunkZ;
        copy.originX = originX;
        copy.originY = originY;
        copy.originZ = originZ;
        copy.lifetime = lifetime;
        copy.minSpeed = minSpeed;
        copy.from = from;
        copy.to = to;
        copy.domeRadius = domeRadius;
        copy.radiusEnd = radiusEnd;
        copy.cubeRadius = cubeRadius;
        copy.grow = grow;
        copy.radiusSpecified = radiusSpecified;
        copy.radiusEndSpecified = radiusEndSpecified;
        return copy;
    }

    public static int parseHex(String hex, int fallback) {
        try {
            String cleaned = hex.startsWith("#") ? hex.substring(1) : hex;
            if (cleaned.length() != 6) {
                return fallback;
            }
            return Integer.parseInt(cleaned, 16);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    public static boolean isHex(String hex) {
        if (hex == null) {
            return false;
        }
        String cleaned = hex.startsWith("#") ? hex.substring(1) : hex;
        if (cleaned.length() != 6) {
            return false;
        }
        try {
            Integer.parseInt(cleaned, 16);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static String toHex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }

    public Vec3 origin() {
        return new Vec3(originX, originY, originZ);
    }
}
