package com.godsandheroes.bolt.client;

import com.godsandheroes.bolt.GhBolt;
import com.godsandheroes.bolt.network.BoltClearPayload;
import com.godsandheroes.bolt.network.BoltRemovePayload;
import com.godsandheroes.bolt.network.BoltSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = GhBolt.MOD_ID, value = Dist.CLIENT)
public final class BoltClientEvents {
    private BoltClientEvents() {
    }

    @SubscribeEvent
    public static void registerClientPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(BoltSyncPayload.TYPE, BoltClientEvents::handleSync);
        event.register(BoltRemovePayload.TYPE, BoltClientEvents::handleRemove);
        event.register(BoltClearPayload.TYPE, BoltClientEvents::handleClear);
    }

    private static void handleSync(BoltSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> BoltClientEffects.put(payload.effect()));
    }

    private static void handleRemove(BoltRemovePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> BoltClientEffects.startFade(payload.owner(), payload.id()));
    }

    private static void handleClear(BoltClearPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (payload.all()) {
                BoltClientEffects.clearAll();
            } else {
                BoltClientEffects.clearOwner(payload.owner());
            }
        });
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            BoltClientEffects.clearAll();
            return;
        }
        BoltClientEffects.discardOtherDimensions(mc.level.dimension().identifier());
        FollowTrailStore.tick();
        BoltClientEffects.tickCleanup(mc.level.getGameTime());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        BoltClientEffects.clearAll();
    }

    @SubscribeEvent
    public static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || BoltClientEffects.all().isEmpty()) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        event.getSubmitNodeCollector().submitCustomGeometry(
                event.getPoseStack(),
                BoltRenderer.renderType(),
                (pose, buffer) -> BoltRenderer.renderAll(pose, buffer, camera, partialTick)
        );
    }
}
