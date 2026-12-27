package com.godsandheroes.bolt.client;

import com.godsandheroes.bolt.effect.BoltEffect;
import com.godsandheroes.bolt.effect.BoltShape;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class FollowTrailStore {
    private static final Map<String, Trail> TRAILS = new ConcurrentHashMap<>();

    private FollowTrailStore() {
    }

    public static void ensure(BoltEffect effect) {
        if (effect.shape == BoltShape.FOLLOW) {
            TRAILS.computeIfAbsent(effect.key(), key -> new Trail());
        }
    }

    public static void remove(String key) {
        TRAILS.remove(key);
    }

    public static void clear() {
        TRAILS.clear();
    }

    public static List<Snapshot> snapshots(String key) {
        Trail trail = TRAILS.get(key);
        return trail == null ? List.of() : List.copyOf(trail.snapshots);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }
        long now = mc.level.getGameTime();
        for (BoltClientEffects.ClientBolt bolt : BoltClientEffects.all()) {
            BoltEffect effect = bolt.effect;
            if (effect.shape != BoltShape.FOLLOW || effect.entityId == null) {
                continue;
            }
            Trail trail = TRAILS.computeIfAbsent(effect.key(), key -> new Trail());
            Entity entity = mc.level.getEntity(effect.entityId);
            if (entity == null) {
                continue;
            }
            Vec3 pos = entity.position();
            boolean teleported = trail.lastPos != null && pos.distanceTo(trail.lastPos) > 2.0;
            double motion = entity.getDeltaMovement().length();
            if (teleported && trail.lastPos != null) {
                recordTeleport(trail, entity, trail.lastPos, pos, now);
            }
            trail.lastPos = pos;
            if (motion > effect.minSpeed || teleported || effect.minSpeed <= 0f) {
                trail.snapshots.addFirst(Snapshot.of(entity, now));
            }
            trail.snapshots.removeIf(snapshot -> now - snapshot.timestamp > effect.lifetime);
            while (trail.snapshots.size() > effect.lifetime + 5) {
                trail.snapshots.removeLast();
            }
        }
    }

    private static void recordTeleport(Trail trail, Entity entity, Vec3 from, Vec3 to, long time) {
        double distance = from.distanceTo(to);
        int steps = Math.min(16, Math.max(2, (int) Math.ceil(distance / 1.25)));
        for (int i = 0; i < steps; i++) {
            double t = (double) i / steps;
            trail.snapshots.addFirst(new Snapshot(
                    from.lerp(to, t),
                    entity.getYRot(),
                    entity.isCrouching(),
                    entity.isSwimming(),
                    entity instanceof net.minecraft.world.entity.LivingEntity living && living.isFallFlying(),
                    time));
        }
    }

    private static final class Trail {
        private final LinkedList<Snapshot> snapshots = new LinkedList<>();
        private Vec3 lastPos;
    }

    public record Snapshot(Vec3 pos, float yRot, boolean crouching, boolean swimming, boolean fallFlying, long timestamp) {
        static Snapshot of(Entity entity, long time) {
            boolean fallFlying = entity instanceof net.minecraft.world.entity.LivingEntity living && living.isFallFlying();
            return new Snapshot(entity.position(), entity.getYRot(), entity.isCrouching(), entity.isSwimming(), fallFlying, time);
        }

        public double verticalOffset(double heightPercent) {
            double height = 1.8;
            if (swimming || fallFlying) {
                height = 0.6;
            } else if (crouching) {
                height = 1.5;
            }
            return height * heightPercent;
        }
    }
}
