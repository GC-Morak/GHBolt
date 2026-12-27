package com.godsandheroes.bolt.client;

import com.godsandheroes.bolt.effect.BoltEffect;
import com.godsandheroes.bolt.effect.BoltIds;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BoltClientEffects {
    private static final Map<String, ClientBolt> EFFECTS = new ConcurrentHashMap<>();

    private BoltClientEffects() {
    }

    public static void put(BoltEffect effect) {
        EFFECTS.put(effect.key(), new ClientBolt(effect));
        FollowTrailStore.ensure(effect);
    }

    public static void startFade(UUID owner, String id) {
        ClientBolt bolt = EFFECTS.get(BoltIds.key(owner, id));
        if (bolt == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level != null ? mc.level.getGameTime() : 0L;
        if (bolt.effect.fadeOut <= 0) {
            EFFECTS.remove(bolt.effect.key());
            FollowTrailStore.remove(bolt.effect.key());
            return;
        }
        bolt.effect.fadeOutStart = now;
    }

    public static void clearAll() {
        EFFECTS.clear();
        FollowTrailStore.clear();
    }

    public static void clearOwner(UUID owner) {
        EFFECTS.entrySet().removeIf(entry -> {
            boolean match = owner.equals(entry.getValue().effect.owner);
            if (match) {
                FollowTrailStore.remove(entry.getKey());
            }
            return match;
        });
    }

    public static void discardOtherDimensions(Identifier dimension) {
        EFFECTS.entrySet().removeIf(entry -> {
            boolean other = !dimension.equals(entry.getValue().effect.dimension);
            if (other) {
                FollowTrailStore.remove(entry.getKey());
            }
            return other;
        });
    }

    public static Collection<ClientBolt> all() {
        return EFFECTS.values();
    }

    public static void tickCleanup(long gameTime) {
        EFFECTS.entrySet().removeIf(entry -> {
            BoltEffect effect = entry.getValue().effect;
            if (effect.fadeOutStart >= 0L && gameTime - effect.fadeOutStart >= effect.fadeOut) {
                FollowTrailStore.remove(entry.getKey());
                return true;
            }
            return false;
        });
    }

    public static final class ClientBolt {
        public final BoltEffect effect;

        public ClientBolt(BoltEffect effect) {
            this.effect = effect;
        }
    }
}
