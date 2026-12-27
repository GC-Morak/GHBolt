package com.godsandheroes.bolt.server;

import com.godsandheroes.bolt.GhBolt;
import com.godsandheroes.bolt.command.BoltCommands;
import com.godsandheroes.bolt.effect.BoltEffect;
import com.godsandheroes.bolt.effect.BoltSavedData;
import com.godsandheroes.bolt.network.BoltNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@EventBusSubscriber(modid = GhBolt.MOD_ID)
public final class BoltEvents {
    private BoltEvents() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        BoltCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BoltNetwork.sendVisibleTo(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BoltNetwork.sendVisibleTo(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BoltNetwork.sendVisibleTo(player);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        long now;
        List<BoltEffect> snapshot = new ArrayList<>(BoltSavedData.get().all());
        for (BoltEffect effect : snapshot) {
            ServerLevel level = findLevel(event.getServer(), effect);
            if (level == null) {
                continue;
            }
            now = level.getGameTime();
            if (effect.fadeOutStart >= 0L) {
                if (now - effect.fadeOutStart >= effect.fadeOut) {
                    BoltSavedData.get().remove(effect.owner, effect.id);
                }
                continue;
            }
            if (effect.duration > 0 && now - effect.createdAt >= effect.duration) {
                BoltCommands.beginFade(effect);
                continue;
            }
            if (shouldDropForMissingEntity(level, effect)) {
                BoltCommands.beginFade(effect);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        dropAttached(event.getEntity());
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        dropAttached(event.getEntity());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        BoltSavedData.clearAll();
    }

    private static void dropAttached(Entity entity) {
        UUID uuid = entity.getUUID();
        for (BoltEffect effect : new ArrayList<>(BoltSavedData.get().all())) {
            if (effect.attachedTo(uuid) && effect.fadeOutStart < 0L) {
                BoltCommands.beginFade(effect);
            }
        }
    }

    private static boolean shouldDropForMissingEntity(ServerLevel level, BoltEffect effect) {
        if (effect.entityId != null && (effect.shape == com.godsandheroes.bolt.effect.BoltShape.FOLLOW
                || effect.shape == com.godsandheroes.bolt.effect.BoltShape.AURA
                || effect.shape == com.godsandheroes.bolt.effect.BoltShape.DOME
                || (effect.shape == com.godsandheroes.bolt.effect.BoltShape.CUBE && "entity".equals(effect.anchor))
                || (effect.shape == com.godsandheroes.bolt.effect.BoltShape.BORDER && "entity".equals(effect.anchor)))) {
            Entity entity = level.getEntity(effect.entityId);
            if (entity == null || !entity.isAlive() || entity.isRemoved()) {
                Entity anywhere = findEntity(level, effect.entityId);
                return anywhere == null || !anywhere.isAlive();
            }
        }
        if (effect.shape == com.godsandheroes.bolt.effect.BoltShape.BEAM) {
            if (missingEndpoint(level, effect.from) || missingEndpoint(level, effect.to)) {
                return true;
            }
        }
        return false;
    }

    private static boolean missingEndpoint(ServerLevel level, com.godsandheroes.bolt.effect.BoltEndpoint endpoint) {
        if (endpoint == null || !endpoint.entity) {
            return false;
        }
        Entity entity = findEntity(level, endpoint.entityId);
        return entity == null || !entity.isAlive();
    }

    private static Entity findEntity(ServerLevel level, UUID uuid) {
        Entity entity = level.getEntity(uuid);
        if (entity != null) {
            return entity;
        }
        return level.getServer().getPlayerList().getPlayer(uuid);
    }

    private static ServerLevel findLevel(net.minecraft.server.MinecraftServer server, BoltEffect effect) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().identifier().equals(effect.dimension)) {
                return level;
            }
        }
        return null;
    }
}
