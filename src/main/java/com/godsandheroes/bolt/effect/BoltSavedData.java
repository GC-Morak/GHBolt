package com.godsandheroes.bolt.effect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory store. Effects do not persist across server restarts in 1.0.0.
 */
public final class BoltSavedData {
    private static final BoltSavedData INSTANCE = new BoltSavedData();
    private final Map<String, BoltEffect> effects = new ConcurrentHashMap<>();

    private BoltSavedData() {
    }

    public static BoltSavedData get() {
        return INSTANCE;
    }

    public static void clearAll() {
        INSTANCE.effects.clear();
    }

    public BoltEffect get(UUID owner, String id) {
        return effects.get(BoltIds.key(owner, id));
    }

    public List<BoltEffect> findById(String id) {
        List<BoltEffect> found = new ArrayList<>();
        for (BoltEffect effect : effects.values()) {
            if (effect.id.equals(id)) {
                found.add(effect);
            }
        }
        return found;
    }

    public void put(BoltEffect effect) {
        effects.put(effect.key(), effect);
    }

    public BoltEffect remove(UUID owner, String id) {
        return effects.remove(BoltIds.key(owner, id));
    }

    public Collection<BoltEffect> all() {
        return effects.values();
    }

    public int count() {
        return effects.size();
    }

    public int countOwnedBy(UUID owner) {
        int count = 0;
        for (BoltEffect effect : effects.values()) {
            if (owner.equals(effect.owner)) {
                count++;
            }
        }
        return count;
    }

    public List<BoltEffect> ownedBy(UUID owner) {
        List<BoltEffect> list = new ArrayList<>();
        for (BoltEffect effect : effects.values()) {
            if (owner.equals(effect.owner)) {
                list.add(effect);
            }
        }
        return list;
    }

    public List<BoltEffect> inDimension(net.minecraft.resources.Identifier dimension) {
        List<BoltEffect> list = new ArrayList<>();
        for (BoltEffect effect : effects.values()) {
            if (dimension.equals(effect.dimension)) {
                list.add(effect);
            }
        }
        return list;
    }
}
