package com.godsandheroes.bolt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

public final class BoltMesh {
    private BoltMesh() {
    }

    public static void drawLightningQuad(VertexConsumer buffer, PoseStack.Pose pose, Vec3 start, Vec3 end, float width,
            float r, float g, float b, float a, float maxJitter, Random rand) {
        double distance = start.distanceTo(end);
        double jitter = Math.min(maxJitter, distance * 0.3);
        int segments = 4;
        Vec3 prev = start;
        for (int j = 1; j <= segments; j++) {
            float pct = (float) j / segments;
            Vec3 next = start.lerp(end, pct);
            if (j < segments && jitter > 0.001) {
                next = next.add((rand.nextDouble() - 0.5) * jitter, (rand.nextDouble() - 0.5) * jitter,
                        (rand.nextDouble() - 0.5) * jitter);
            }
            Vec3 lineDir = next.subtract(prev);
            if (lineDir.lengthSqr() < 1.0E-8) {
                prev = next;
                continue;
            }
            lineDir = lineDir.normalize();
            Vec3 side1 = lineDir.cross(new Vec3(0, 1, 0));
            if (side1.lengthSqr() < 0.01) {
                side1 = lineDir.cross(new Vec3(1, 0, 0));
            }
            side1 = side1.normalize().scale(width);
            Vec3 side2 = lineDir.cross(side1).normalize().scale(width);

            Vec3 p1 = prev.add(side1).add(side2);
            Vec3 p2 = prev.subtract(side1).add(side2);
            Vec3 p3 = prev.subtract(side1).subtract(side2);
            Vec3 p4 = prev.add(side1).subtract(side2);
            Vec3 n1 = next.add(side1).add(side2);
            Vec3 n2 = next.subtract(side1).add(side2);
            Vec3 n3 = next.subtract(side1).subtract(side2);
            Vec3 n4 = next.add(side1).subtract(side2);

            quad(buffer, pose, p1, p2, n2, n1, r, g, b, a);
            quad(buffer, pose, p2, p3, n3, n2, r, g, b, a);
            quad(buffer, pose, p3, p4, n4, n3, r, g, b, a);
            quad(buffer, pose, p4, p1, n1, n4, r, g, b, a);
            prev = next;
        }
    }

    public static void drawSegment(VertexConsumer buffer, PoseStack.Pose pose, Vec3 start, Vec3 end, float thickness,
            float glowR, float glowG, float glowB, float glowA, float coreR, float coreG, float coreB, float coreA,
            float jitter, long seed) {
        Random random = new Random(seed);
        drawLightningQuad(buffer, pose, start, end, thickness, glowR, glowG, glowB, glowA, jitter, random);
        random.setSeed(seed);
        drawLightningQuad(buffer, pose, start, end, thickness * 0.33f, coreR, coreG, coreB, coreA, jitter, random);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
            float r, float g, float bCol, float alpha) {
        buffer.addVertex(pose, (float) a.x, (float) a.y, (float) a.z).setColor(r, g, bCol, alpha);
        buffer.addVertex(pose, (float) b.x, (float) b.y, (float) b.z).setColor(r, g, bCol, alpha);
        buffer.addVertex(pose, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, bCol, alpha);
        buffer.addVertex(pose, (float) d.x, (float) d.y, (float) d.z).setColor(r, g, bCol, alpha);
    }
}
