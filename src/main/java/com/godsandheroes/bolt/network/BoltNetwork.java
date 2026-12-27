package com.godsandheroes.bolt.network;

import com.godsandheroes.bolt.effect.BoltEffect;
import com.godsandheroes.bolt.effect.BoltSavedData;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class BoltNetwork {
    private BoltNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(BoltSyncPayload.TYPE, BoltSyncPayload.STREAM_CODEC);
        registrar.playToClient(BoltRemovePayload.TYPE, BoltRemovePayload.STREAM_CODEC);
        registrar.playToClient(BoltClearPayload.TYPE, BoltClearPayload.STREAM_CODEC);
    }

    public static void syncToDimension(BoltEffect effect) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        BoltSyncPayload payload = new BoltSyncPayload(effect);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level().dimension().identifier().equals(effect.dimension)) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    public static void removeFromDimension(BoltEffect effect) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        BoltRemovePayload payload = new BoltRemovePayload(effect.owner, effect.id);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level().dimension().identifier().equals(effect.dimension)) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    public static void sendVisibleTo(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, BoltClearPayload.clearAll());
        for (BoltEffect effect : BoltSavedData.get().inDimension(player.level().dimension().identifier())) {
            PacketDistributor.sendToPlayer(player, new BoltSyncPayload(effect));
        }
    }
}
