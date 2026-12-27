package com.godsandheroes.bolt;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public final class BoltConfig {
    public static final class Server {
        public final ModConfigSpec.BooleanValue allowPlayerCommands;
        public final ModConfigSpec.IntValue maxEffectsPerPlayer;
        public final ModConfigSpec.IntValue maxEffectsPerLevel;
        public final ModConfigSpec.ConfigValue<String> defaultColor;
        public final ModConfigSpec.DoubleValue defaultThickness;
        public final ModConfigSpec.DoubleValue defaultJitter;
        public final ModConfigSpec.IntValue defaultUpdateRate;

        Server(ModConfigSpec.Builder builder) {
            builder.push("bolt");
            allowPlayerCommands = builder
                    .comment("Allow non-operator players to create bolt effects on themselves")
                    .define("allow_player_commands", false);
            maxEffectsPerPlayer = builder
                    .comment("Maximum bolt effects per owner")
                    .defineInRange("max_effects_per_player", 16, 1, 64);
            maxEffectsPerLevel = builder
                    .comment("Maximum bolt effects per world")
                    .defineInRange("max_effects_per_level", 64, 1, 256);
            defaultColor = builder
                    .comment("Default glow color when a command omits color")
                    .define("default_color", "#FACB33");
            defaultThickness = builder
                    .comment("Default glow thickness")
                    .defineInRange("default_thickness", 0.03, 0.005, 0.25);
            defaultJitter = builder
                    .comment("Default lightning jitter")
                    .defineInRange("default_jitter", 0.15, 0.0, 1.0);
            defaultUpdateRate = builder
                    .comment("Default ticks between jitter pattern changes")
                    .defineInRange("default_update_rate", 5, 1, 20);
            builder.pop();
        }
    }

    public static final ModConfigSpec SERVER_SPEC;
    public static final Server SERVER;

    static {
        Pair<Server, ModConfigSpec> specPair = new ModConfigSpec.Builder().configure(Server::new);
        SERVER_SPEC = specPair.getRight();
        SERVER = specPair.getLeft();
    }

    private BoltConfig() {
    }
}
