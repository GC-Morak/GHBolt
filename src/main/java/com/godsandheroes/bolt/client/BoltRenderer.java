package com.godsandheroes.bolt.client;

import com.godsandheroes.bolt.effect.BoltEffect;
import com.godsandheroes.bolt.effect.BoltEndpoint;
import com.godsandheroes.bolt.effect.BoltShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

public final class BoltRenderer {
    private static final RenderType BOLT_QUADS = RenderType.create(
            "gh_bolt_quads",
            RenderSetup.builder(net.minecraft.client.renderer.RenderPipelines.DEBUG_QUADS)
                    .sortOnUpload()
                    .bufferSize(RenderType.BIG_BUFFER_SIZE)
                    .createRenderSetup()
    );

    private BoltRenderer() {
    }

    public static RenderType renderType() {
        return BOLT_QUADS;
    }

    public static void renderAll(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long gameTime = mc.level.getGameTime();
        for (BoltClientEffects.ClientBolt bolt : BoltClientEffects.all()) {
            BoltEffect effect = bolt.effect;
            if (!mc.level.dimension().identifier().equals(effect.dimension)) {
                continue;
            }
            float expansion = expansion(effect, gameTime, partialTick);
            if (expansion <= 0.001f) {
                continue;
            }
            switch (effect.shape) {
                case BORDER -> renderBorder(pose, buffer, camera, partialTick, gameTime, effect, expansion);
                case FOLLOW -> renderFollow(pose, buffer, camera, partialTick, gameTime, effect, expansion);
                case AURA -> renderAura(pose, buffer, camera, partialTick, gameTime, effect, expansion);
                case BEAM -> renderBeam(pose, buffer, camera, partialTick, gameTime, effect, expansion);
                case DOME -> renderDome(pose, buffer, camera, partialTick, gameTime, effect, expansion);
                case CUBE -> renderCube(pose, buffer, camera, partialTick, gameTime, effect, expansion);
            }
        }
    }

    private static void renderBorder(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float partialTick,
            long gameTime, BoltEffect effect, float expansion) {
        Minecraft mc = Minecraft.getInstance();
        Entity anchor = effect.entityId != null ? mc.level.getEntity(effect.entityId) : null;
        if ("entity".equals(effect.anchor) && anchor == null) {
            return;
        }

        double minX;
        double maxX;
        double minZ;
        double maxZ;
        double anchorY = effect.originY;
        if ("entity".equals(effect.anchor) && anchor != null) {
            Vec3 pos = anchor.getPosition(partialTick);
            if ("chunks".equals(effect.borderMode)) {
                int chunkX = anchor.blockPosition().getX() >> 4;
                int chunkZ = anchor.blockPosition().getZ() >> 4;
                minX = (chunkX - effect.radius) * 16.0;
                minZ = (chunkZ - effect.radius) * 16.0;
                maxX = (chunkX + effect.radius + 1) * 16.0;
                maxZ = (chunkZ + effect.radius + 1) * 16.0;
            } else {
                minX = pos.x - effect.radius;
                maxX = pos.x + effect.radius;
                minZ = pos.z - effect.radius;
                maxZ = pos.z + effect.radius;
            }
            anchorY = pos.y;
        } else if ("chunks".equals(effect.borderMode)) {
            minX = (effect.chunkX - effect.radius) * 16.0;
            minZ = (effect.chunkZ - effect.radius) * 16.0;
            maxX = (effect.chunkX + effect.radius + 1) * 16.0;
            maxZ = (effect.chunkZ + effect.radius + 1) * 16.0;
            if (effect.followY && anchor != null) {
                anchorY = anchor.getPosition(partialTick).y;
            }
        } else {
            minX = effect.originX - effect.radius;
            maxX = effect.originX + effect.radius;
            minZ = effect.originZ - effect.radius;
            maxZ = effect.originZ + effect.radius;
            if (effect.followY && anchor != null) {
                anchorY = anchor.getPosition(partialTick).y;
            }
        }

        float[] glow = rgb(effect.color);
        float[] core = rgb(effect.core);
        double progress = (gameTime + partialTick) * 0.015;
        int layers = Math.max(1, effect.layers);
        int strands = Math.max(1, effect.strands);
        double[] heights = heights(anchorY, layers);
        Random random = new Random();
        long updateRate = Math.max(1, effect.updateRate);

        Vec3 chestRelative = null;
        if (expansion < 1.0f && anchor != null) {
            chestRelative = anchor.getPosition(partialTick).add(0.0, 1.0, 0.0).subtract(camera);
        }

        for (int L = 0; L < layers; L++) {
            double targetY = heights[L];
            double pOffset = L * 0.17;
            double levelProgress = (L % 2 == 0) ? (progress + pOffset) : (-progress + pOffset);
            for (int strand = 0; strand < strands; strand++) {
                long seedBase = (gameTime / updateRate) * 100L + L * 1000L + strand * 5000L + effect.seed;
                Vec3[] pts = new Vec3[25];
                double phase = strand * 0.5;
                double sinePhase = strand * Math.PI;
                for (int i = 0; i <= 24; i++) {
                    double pct = i / 24.0;
                    double p = levelProgress + phase + pct * 0.25;
                    double heightOffset = Math.sin(p * Math.PI * 6.0 + sinePhase) * 0.8;
                    Vec3 nominal = getPerimeterPos(p, minX, maxX, minZ, maxZ, targetY + heightOffset);
                    random.setSeed(seedBase + i * 31L);
                    pts[i] = nominal.add(
                            (random.nextDouble() - 0.5) * 0.4,
                            (random.nextDouble() - 0.5) * 0.4,
                            (random.nextDouble() - 0.5) * 0.4
                    ).subtract(camera);
                }

                if (chestRelative != null) {
                    Random offsetRand = new Random(seedBase + L * 1000L + 777L);
                    Vec3 boltStart = chestRelative.add(
                            (offsetRand.nextDouble() - 0.5) * 0.8,
                            offsetRand.nextDouble() * 2.0 - 1.0,
                            (offsetRand.nextDouble() - 0.5) * 0.8
                    );
                    Vec3 endPoint = boltStart.lerp(pts[0], expansion);
                    Vec3 prev = boltStart;
                    Random jitterRand = new Random(seedBase + L * 1000L + 888L);
                    for (int s = 1; s <= 12; s++) {
                        float pct = s / 12.0f;
                        Vec3 next = boltStart.lerp(endPoint, pct);
                        if (s < 12) {
                            next = next.add(
                                    (jitterRand.nextDouble() - 0.5) * 1.0,
                                    (jitterRand.nextDouble() - 0.5) * 1.0,
                                    (jitterRand.nextDouble() - 0.5) * 1.0
                            );
                        }
                        BoltMesh.drawSegment(buffer, pose, prev, next, effect.thickness,
                                glow[0], glow[1], glow[2], expansion * effect.opacity,
                                core[0], core[1], core[2], expansion * 0.9f,
                                effect.jitter, seedBase + 9999L + s);
                        prev = next;
                    }
                }

                float borderAlpha = expansion * effect.opacity;
                float coreAlpha = expansion * 0.9f;
                for (int i = 0; i < 24; i++) {
                    BoltMesh.drawSegment(buffer, pose, pts[i], pts[i + 1], effect.thickness,
                            glow[0], glow[1], glow[2], borderAlpha,
                            core[0], core[1], core[2], coreAlpha,
                            effect.jitter, seedBase + i);
                }
            }
        }
    }

    private static void renderFollow(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float partialTick,
            long gameTime, BoltEffect effect, float expansion) {
        Minecraft mc = Minecraft.getInstance();
        if (effect.entityId == null) {
            return;
        }
        Entity entity = mc.level.getEntity(effect.entityId);
        if (entity == null) {
            return;
        }
        List<FollowTrailStore.Snapshot> snapshots = FollowTrailStore.snapshots(effect.key());
        if (snapshots.size() < 2) {
            return;
        }
        float[] glow = rgb(effect.color);
        float[] core = rgb(effect.core);
        Vec3 playerPos = entity.getPosition(partialTick);
        float playerYaw = entity.getViewYRot(partialTick);
        int strands = Math.max(1, effect.strands);
        Random random = new Random();

        for (int s = 0; s < strands; s++) {
            random.setSeed(s * 98765L + effect.seed);
            double heightPercent = strands > 1 ? (double) s / (strands - 1) : 0.5;
            double xOff = (random.nextDouble() - 0.5) * 0.7;
            double zOff = (random.nextDouble() - 0.5) * 0.7;
            double yP = verticalOffset(entity, heightPercent);

            FollowTrailStore.Snapshot prev = snapshots.get(1);
            float radP = -playerYaw * ((float) Math.PI / 180F);
            float rad1 = -prev.yRot() * ((float) Math.PI / 180F);
            Vec3 start = playerPos.add(new Vec3(0, yP, 0).yRot(radP)).subtract(camera);
            Vec3 end = prev.pos().add(new Vec3(xOff, prev.verticalOffset(heightPercent), zOff).yRot(rad1)).subtract(camera);
            long seed = (gameTime / Math.max(1, effect.updateRate)) * 100L + s + effect.seed;
            BoltMesh.drawSegment(buffer, pose, start, end, effect.thickness,
                    glow[0], glow[1], glow[2], expansion * effect.opacity,
                    core[0], core[1], core[2], expansion * 0.9f,
                    effect.jitter, seed);

            for (int i = 1; i < snapshots.size() - 1; i++) {
                FollowTrailStore.Snapshot p1 = snapshots.get(i);
                FollowTrailStore.Snapshot p2 = snapshots.get(i + 1);
                float alpha = 1.0f - ((float) (gameTime - p1.timestamp()) / Math.max(1, effect.lifetime));
                if (alpha <= 0.1f) {
                    continue;
                }
                float radA = -p1.yRot() * ((float) Math.PI / 180F);
                float radB = -p2.yRot() * ((float) Math.PI / 180F);
                Vec3 a = p1.pos().add(new Vec3(xOff, p1.verticalOffset(heightPercent), zOff).yRot(radA)).subtract(camera);
                Vec3 b = p2.pos().add(new Vec3(xOff, p2.verticalOffset(heightPercent), zOff).yRot(radB)).subtract(camera);
                long segmentSeed = p1.timestamp() * 31 + p2.timestamp() + s + effect.seed;
                BoltMesh.drawSegment(buffer, pose, a, b, effect.thickness,
                        glow[0], glow[1], glow[2], expansion * effect.opacity * alpha,
                        core[0], core[1], core[2], expansion * 0.9f * alpha,
                        effect.jitter, segmentSeed);
            }
        }
    }

    private static void renderAura(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float partialTick,
            long gameTime, BoltEffect effect, float expansion) {
        Minecraft mc = Minecraft.getInstance();
        if (effect.entityId == null) {
            return;
        }
        Entity entity = mc.level.getEntity(effect.entityId);
        if (entity == null) {
            return;
        }
        Vec3 playerPos = entity.getPosition(partialTick);
        float playerYaw = entity.getViewYRot(partialTick);
        float[] glow = rgb(effect.color);
        float[] core = rgb(effect.core);
        float baseThickness = effect.thickness * 0.5f;
        int updateRate = Math.max(1, effect.updateRate);
        Random random = new Random();
        for (int s = 0; s < Math.max(1, effect.strands); s++) {
            long seed = (gameTime / updateRate) * 100L + s + effect.seed;
            random.setSeed(seed);
            double dx = (random.nextDouble() - 0.5) * 0.6;
            double dy = random.nextDouble() * 1.8;
            double dz = (random.nextDouble() - 0.5) * 0.6;
            float rad = -playerYaw * ((float) Math.PI / 180F);
            Vec3 startOffset = new Vec3(dx, dy, dz).yRot(rad);
            Vec3 start = playerPos.add(startOffset).subtract(camera);
            double elen = 0.1 + random.nextDouble() * 0.2;
            Vec3 endOffset = startOffset.add(
                    (random.nextDouble() - 0.5) * elen,
                    (random.nextDouble() - 0.5) * elen,
                    (random.nextDouble() - 0.5) * elen
            );
            Vec3 end = playerPos.add(endOffset).subtract(camera);
            BoltMesh.drawSegment(buffer, pose, start, end, baseThickness,
                    glow[0], glow[1], glow[2], expansion * effect.opacity,
                    core[0], core[1], core[2], expansion * 0.9f,
                    effect.jitter, seed);
        }
    }

    private static void renderBeam(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float partialTick,
            long gameTime, BoltEffect effect, float expansion) {
        Vec3 from = resolveEndpoint(effect.from, partialTick);
        Vec3 to = resolveEndpoint(effect.to, partialTick);
        if (from == null || to == null) {
            return;
        }
        float alpha = expansion;
        if (effect.duration > 0) {
            long age = gameTime - effect.createdAt;
            long remaining = effect.duration - age;
            if (remaining <= 8) {
                alpha *= Math.max(0.15f, remaining / 8.0f);
            }
        }
        float[] glow = rgb(effect.color);
        float[] core = rgb(effect.core);
        long seed = (gameTime / Math.max(1, effect.updateRate)) * 100L + effect.seed;
        BoltMesh.drawSegment(buffer, pose, from.subtract(camera), to.subtract(camera), effect.thickness,
                glow[0], glow[1], glow[2], alpha * effect.opacity,
                core[0], core[1], core[2], alpha * 0.9f,
                effect.jitter, seed);
    }

    private static void renderDome(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float partialTick,
            long gameTime, BoltEffect effect, float expansion) {
        Minecraft mc = Minecraft.getInstance();
        if (effect.entityId == null) {
            return;
        }
        Entity entity = mc.level.getEntity(effect.entityId);
        if (entity == null) {
            return;
        }

        Vec3 center = entity.getPosition(partialTick);
        float radius = currentDomeRadius(effect, gameTime, partialTick);
        float[] glow = rgb(effect.color);
        float[] core = rgb(effect.core);
        double progress = (gameTime + partialTick) * 0.015;
        int layers = Math.max(1, effect.layers);
        int strands = Math.max(1, effect.strands);
        int points = 28;
        long updateRate = Math.max(1, effect.updateRate);
        Random random = new Random();

        for (int L = 0; L < layers; L++) {
            double t = layers == 1 ? 0.0 : (double) L / (layers - 1);
            double phi = t * (Math.PI * 0.48);
            double ringRadius = Math.max(0.15, radius * Math.cos(phi));
            double ringY = center.y + radius * Math.sin(phi);
            double pOffset = L * 0.17;
            double levelProgress = (L % 2 == 0) ? (progress + pOffset) : (-progress + pOffset);

            for (int strand = 0; strand < strands; strand++) {
                long seedBase = (gameTime / updateRate) * 100L + L * 1000L + strand * 5000L + effect.seed;
                Vec3[] pts = new Vec3[points + 1];
                double phase = strand * (1.0 / strands);
                double sinePhase = strand * Math.PI;
                for (int i = 0; i <= points; i++) {
                    double pct = (double) i / points;
                    double p = levelProgress + phase + pct;
                    double angle = p * Math.PI * 2.0;
                    double heightOffset = Math.sin(p * Math.PI * 6.0 + sinePhase) * 0.35;
                    Vec3 nominal = new Vec3(
                            center.x + Math.cos(angle) * ringRadius,
                            ringY + heightOffset,
                            center.z + Math.sin(angle) * ringRadius
                    );
                    random.setSeed(seedBase + i * 31L);
                    pts[i] = nominal.add(
                            (random.nextDouble() - 0.5) * 0.25,
                            (random.nextDouble() - 0.5) * 0.25,
                            (random.nextDouble() - 0.5) * 0.25
                    ).subtract(camera);
                }
                float alpha = expansion * effect.opacity;
                float coreAlpha = expansion * 0.9f;
                for (int i = 0; i < points; i++) {
                    BoltMesh.drawSegment(buffer, pose, pts[i], pts[i + 1], effect.thickness,
                            glow[0], glow[1], glow[2], alpha,
                            core[0], core[1], core[2], coreAlpha,
                            effect.jitter, seedBase + i);
                }
            }
        }

        int meridians = Math.max(4, strands * 2);
        for (int m = 0; m < meridians; m++) {
            long seedBase = (gameTime / updateRate) * 100L + 20000L + m * 700L + effect.seed;
            double baseAngle = (m / (double) meridians) * Math.PI * 2.0 + progress * ((m % 2 == 0) ? 1.0 : -1.0);
            Vec3 prev = null;
            int arcPoints = 10;
            for (int i = 0; i <= arcPoints; i++) {
                double t = (double) i / arcPoints;
                double phi = t * (Math.PI * 0.48);
                double ringRadius = radius * Math.cos(phi);
                Vec3 nominal = new Vec3(
                        center.x + Math.cos(baseAngle) * ringRadius,
                        center.y + radius * Math.sin(phi),
                        center.z + Math.sin(baseAngle) * ringRadius
                );
                random.setSeed(seedBase + i * 17L);
                Vec3 point = nominal.add(
                        (random.nextDouble() - 0.5) * 0.2,
                        (random.nextDouble() - 0.5) * 0.2,
                        (random.nextDouble() - 0.5) * 0.2
                ).subtract(camera);
                if (prev != null) {
                    BoltMesh.drawSegment(buffer, pose, prev, point, effect.thickness * 0.85f,
                            glow[0], glow[1], glow[2], expansion * effect.opacity * 0.85f,
                            core[0], core[1], core[2], expansion * 0.8f,
                            effect.jitter, seedBase + i);
                }
                prev = point;
            }
        }
    }

    private static void renderCube(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float partialTick,
            long gameTime, BoltEffect effect, float expansion) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 origin;
        if ("entity".equals(effect.anchor)) {
            if (effect.entityId == null) {
                return;
            }
            Entity entity = mc.level.getEntity(effect.entityId);
            if (entity == null) {
                return;
            }
            origin = entity.getPosition(partialTick);
        } else if ("chunk".equals(effect.anchor)) {
            origin = new Vec3(effect.chunkX * 16.0 + 8.0, effect.originY, effect.chunkZ * 16.0 + 8.0);
        } else {
            origin = new Vec3(effect.originX, effect.originY, effect.originZ);
        }

        double radius = Math.max(0.1, effect.cubeRadius);
        double minX = origin.x - radius;
        double maxX = origin.x + radius;
        double minY = origin.y;
        double maxY = origin.y + radius * 2.0;
        double minZ = origin.z - radius;
        double maxZ = origin.z + radius;
        float[] glow = rgb(effect.color);
        float[] core = rgb(effect.core);
        int strands = Math.max(1, effect.strands);
        int points = Math.max(4, (int) Math.round(radius * 2.0));
        long updateRate = Math.max(1, effect.updateRate);
        Random random = new Random();

        Vec3[][] edges = new Vec3[][]{
                {new Vec3(minX, minY, minZ), new Vec3(maxX, minY, minZ)},
                {new Vec3(maxX, minY, minZ), new Vec3(maxX, minY, maxZ)},
                {new Vec3(maxX, minY, maxZ), new Vec3(minX, minY, maxZ)},
                {new Vec3(minX, minY, maxZ), new Vec3(minX, minY, minZ)},
                {new Vec3(minX, maxY, minZ), new Vec3(maxX, maxY, minZ)},
                {new Vec3(maxX, maxY, minZ), new Vec3(maxX, maxY, maxZ)},
                {new Vec3(maxX, maxY, maxZ), new Vec3(minX, maxY, maxZ)},
                {new Vec3(minX, maxY, maxZ), new Vec3(minX, maxY, minZ)},
                {new Vec3(minX, minY, minZ), new Vec3(minX, maxY, minZ)},
                {new Vec3(maxX, minY, minZ), new Vec3(maxX, maxY, minZ)},
                {new Vec3(maxX, minY, maxZ), new Vec3(maxX, maxY, maxZ)},
                {new Vec3(minX, minY, maxZ), new Vec3(minX, maxY, maxZ)}
        };

        for (int edge = 0; edge < edges.length; edge++) {
            Vec3 from = edges[edge][0];
            Vec3 to = edges[edge][1];
            Vec3 dir = to.subtract(from);
            Vec3 side = dir.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1.0E-6) {
                side = dir.cross(new Vec3(1, 0, 0));
            }
            side = side.normalize();
            for (int strand = 0; strand < strands; strand++) {
                long seedBase = (gameTime / updateRate) * 100L + edge * 1000L + strand * 5000L + effect.seed;
                double scale = Math.min(1.0, radius);
                double strandOffset = strands == 1 ? 0.0 : ((strand / (double) (strands - 1)) - 0.5) * 0.18 * scale;
                Vec3[] pts = new Vec3[points + 1];
                for (int i = 0; i <= points; i++) {
                    double pct = (double) i / points;
                    Vec3 nominal = from.lerp(to, pct).add(side.scale(strandOffset));
                    random.setSeed(seedBase + i * 31L);
                    double jitter = (i == 0 || i == points ? 0.08 : 0.22) * scale;
                    pts[i] = nominal.add(
                            (random.nextDouble() - 0.5) * jitter,
                            (random.nextDouble() - 0.5) * jitter,
                            (random.nextDouble() - 0.5) * jitter
                    ).subtract(camera);
                }
                float alpha = expansion * effect.opacity;
                float coreAlpha = expansion * 0.9f;
                for (int i = 0; i < points; i++) {
                    BoltMesh.drawSegment(buffer, pose, pts[i], pts[i + 1], effect.thickness,
                            glow[0], glow[1], glow[2], alpha,
                            core[0], core[1], core[2], coreAlpha,
                            effect.jitter, seedBase + i);
                }
            }
        }
    }

    private static float currentDomeRadius(BoltEffect effect, long gameTime, float partialTick) {
        int grow = Math.max(0, effect.grow);
        if (grow <= 0 || effect.domeRadius == effect.radiusEnd) {
            return effect.radiusEnd;
        }
        double age = (gameTime - effect.createdAt) + partialTick;
        double t = Math.min(1.0, Math.max(0.0, age / grow));
        return (float) (effect.domeRadius + (effect.radiusEnd - effect.domeRadius) * t);
    }

    private static Vec3 resolveEndpoint(BoltEndpoint endpoint, float partialTick) {
        if (endpoint == null) {
            return null;
        }
        if (!endpoint.entity) {
            return endpoint.position;
        }
        Minecraft mc = Minecraft.getInstance();
        Entity entity = mc.level.getEntity(endpoint.entityId);
        if (entity == null) {
            return null;
        }
        return entity.getPosition(partialTick).add(endpoint.offset);
    }

    private static float expansion(BoltEffect effect, long gameTime, float partialTick) {
        if (effect.fadeOutStart >= 0L) {
            if (effect.fadeOut <= 0) {
                return 0f;
            }
            double age = (gameTime - effect.fadeOutStart) + partialTick;
            return (float) Math.max(0.0, 1.0 - age / effect.fadeOut);
        }
        if (effect.fadeIn <= 0) {
            return 1f;
        }
        double age = (gameTime - effect.createdAt) + partialTick;
        return (float) Math.min(1.0, Math.max(0.0, age / effect.fadeIn));
    }

    private static double[] heights(double playerY, int layers) {
        if (layers == 5) {
            return new double[]{playerY - 2.5, playerY, playerY + 2.5, playerY + 5.0, playerY + 7.5};
        }
        double[] heights = new double[layers];
        if (layers == 1) {
            heights[0] = playerY;
            return heights;
        }
        for (int i = 0; i < layers; i++) {
            double t = (double) i / (layers - 1);
            heights[i] = (playerY - 2.5) + t * 10.0;
        }
        return heights;
    }

    private static Vec3 getPerimeterPos(double progress, double minX, double maxX, double minZ, double maxZ, double y) {
        progress = progress - Math.floor(progress);
        if (progress < 0) {
            progress += 1.0;
        }
        double w = maxX - minX;
        double h = maxZ - minZ;
        double dist = progress * (2.0 * w + 2.0 * h);
        if (dist < w) {
            return new Vec3(minX + dist, y, minZ);
        } else if (dist < w + h) {
            return new Vec3(maxX, y, minZ + (dist - w));
        } else if (dist < 2.0 * w + h) {
            return new Vec3(maxX - (dist - (w + h)), y, maxZ);
        } else {
            return new Vec3(minX, y, maxZ - (dist - (2.0 * w + h)));
        }
    }

    private static double verticalOffset(Entity entity, double heightPercent) {
        double height = 1.8;
        if (entity.isSwimming() || (entity instanceof LivingEntity living && living.isFallFlying())) {
            height = 0.6;
        } else if (entity.isCrouching()) {
            height = 1.5;
        }
        return height * heightPercent;
    }

    private static float[] rgb(int color) {
        return new float[]{
                ((color >> 16) & 0xFF) / 255f,
                ((color >> 8) & 0xFF) / 255f,
                (color & 0xFF) / 255f
        };
    }
}
