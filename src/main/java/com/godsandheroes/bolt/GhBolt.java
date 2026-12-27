package com.godsandheroes.bolt;

import com.godsandheroes.bolt.network.BoltNetwork;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(GhBolt.MOD_ID)
public class GhBolt {
    public static final String MOD_ID = "gh_bolt";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GhBolt(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, BoltConfig.SERVER_SPEC);
        modEventBus.addListener(BoltNetwork::register);
        LOGGER.info("GH Bolt initialized");
    }
}
