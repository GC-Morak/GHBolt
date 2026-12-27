package com.godsandheroes.bolt.command;

import com.godsandheroes.bolt.BoltConfig;
import com.godsandheroes.bolt.effect.BoltEffect;
import com.godsandheroes.bolt.effect.BoltEndpoint;
import com.godsandheroes.bolt.effect.BoltIds;
import com.godsandheroes.bolt.effect.BoltSavedData;
import com.godsandheroes.bolt.effect.BoltShape;
import com.godsandheroes.bolt.network.BoltNetwork;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class BoltCommands {
    private static final SimpleCommandExceptionType ERROR_PERMISSION = new SimpleCommandExceptionType(
            Component.translatable("commands.gh_bolt.error.permission"));

    private BoltCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bolt")
                .requires(BoltCommands::canSeeRoot)
                .then(Commands.literal("create")
                        .then(Commands.argument("id", StringArgumentType.string())
                                .suggests(BoltSuggestions::createIds)
                                .then(Commands.argument("args", StringArgumentType.greedyString())
                                        .suggests(BoltSuggestions::createArgs)
                                        .executes(BoltCommands::create))))
                .then(Commands.literal("set")
                        .then(Commands.argument("id", StringArgumentType.string())
                                .suggests(BoltSuggestions::existingIds)
                                .then(Commands.argument("args", StringArgumentType.greedyString())
                                        .suggests(BoltSuggestions::setArgs)
                                        .executes(BoltCommands::set))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("id", StringArgumentType.string())
                                .suggests(BoltSuggestions::existingIds)
                                .executes(ctx -> remove(ctx, null))
                                .then(Commands.literal("owner")
                                        .then(Commands.argument("owner", EntityArgument.entity())
                                                .executes(ctx -> remove(ctx, EntityArgument.getEntity(ctx, "owner")))))))
                .then(Commands.literal("clear")
                        .executes(ctx -> clear(ctx, null))
                        .then(Commands.argument("owner", EntityArgument.entity())
                                .executes(ctx -> clear(ctx, EntityArgument.getEntity(ctx, "owner")))))
                .then(Commands.literal("list")
                        .executes(ctx -> list(ctx, null))
                        .then(Commands.argument("id", StringArgumentType.string())
                                .suggests(BoltSuggestions::existingIds)
                                .executes(ctx -> list(ctx, StringArgumentType.getString(ctx, "id"))))));
    }

    private static boolean canSeeRoot(CommandSourceStack source) {
        if (isPrivileged(source)) {
            return true;
        }
        return source.getPlayer() != null && BoltConfig.SERVER.allowPlayerCommands.get();
    }

    private static boolean isPrivileged(CommandSourceStack source) {
        if (source.getEntity() == null) {
            return true;
        }
        return Commands.LEVEL_GAMEMASTERS.check(source.permissions());
    }

    private static int create(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        requireCreatePermission(source);
        String id = StringArgumentType.getString(context, "id");
        if (!BoltIds.isValid(id)) {
            return fail(source, "commands.gh_bolt.error.invalid_id");
        }

        List<String> tokens = tokenize(StringArgumentType.getString(context, "args"));
        if (tokens.isEmpty()) {
            return fail(source, "commands.gh_bolt.error.invalid_shape");
        }

        BoltShape shape = BoltShape.byName(tokens.get(0).toLowerCase(Locale.ROOT));
        if (shape == null) {
            return fail(source, "commands.gh_bolt.error.invalid_shape");
        }

        BoltEffect effect = defaults(source, id, shape);
        int index = 1;
        try {
            index = parseShapeArgs(source, effect, tokens, index);
            UUID explicitOwner = parseOptions(source, effect, tokens, index, true);
            if (explicitOwner != null) {
                effect.owner = explicitOwner;
            }
        } catch (ParseFailure failure) {
            source.sendFailure(failure.component);
            return 0;
        }

        if (!isPrivileged(source) && source.getPlayer() != null) {
            UUID self = source.getPlayer().getUUID();
            if (!self.equals(effect.owner) || (effect.entityId != null && !self.equals(effect.entityId))) {
                return fail(source, "commands.gh_bolt.error.player_self");
            }
        }

        if (effect.shape == BoltShape.DOME) {
            if (!effect.radiusEndSpecified) {
                effect.radiusEnd = effect.domeRadius;
            }
            if (effect.grow < 0) {
                effect.grow = effect.duration > 0 ? effect.duration : 40;
            }
        }

        if (!validateLimits(source, effect)) {
            return 0;
        }

        BoltSavedData store = BoltSavedData.get();
        if (store.get(effect.owner, effect.id) != null) {
            source.sendFailure(Component.translatable("commands.gh_bolt.error.exists", effect.id));
            return 0;
        }
        if (store.countOwnedBy(effect.owner) >= BoltConfig.SERVER.maxEffectsPerPlayer.get()) {
            return fail(source, "commands.gh_bolt.error.limit_player");
        }
        if (store.count() >= BoltConfig.SERVER.maxEffectsPerLevel.get()) {
            return fail(source, "commands.gh_bolt.error.limit_level");
        }

        store.put(effect);
        BoltNetwork.syncToDimension(effect);
        source.sendSuccess(() -> Component.translatable("commands.gh_bolt.created", effect.id), true);
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        requireCreatePermission(source);
        String id = StringArgumentType.getString(context, "id");
        List<String> tokens = tokenize(StringArgumentType.getString(context, "args"));
        BoltEffect effect;
        float previousDomeRadius;
        float previousRadiusEnd;
        try {
            effect = resolveEffect(source, id, tokens);
            previousDomeRadius = effect.domeRadius;
            previousRadiusEnd = effect.radiusEnd;
            parseOptions(source, effect, stripOwner(tokens), 0, false);
        } catch (ParseFailure failure) {
            source.sendFailure(failure.component);
            return 0;
        }
        if (effect.shape == BoltShape.DOME && effect.radiusSpecified && !effect.radiusEndSpecified
                && previousDomeRadius == previousRadiusEnd) {
            effect.radiusEnd = effect.domeRadius;
        }
        if (!validateLimits(source, effect)) {
            return 0;
        }
        BoltNetwork.syncToDimension(effect);
        source.sendSuccess(() -> Component.translatable("commands.gh_bolt.set", effect.id), true);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> context, Entity ownerEntity) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        requireCreatePermission(source);
        String id = StringArgumentType.getString(context, "id");
        BoltEffect effect;
        try {
            if (ownerEntity != null) {
                if (!isPrivileged(source)) {
                    throw ERROR_PERMISSION.create();
                }
                effect = BoltSavedData.get().get(ownerEntity.getUUID(), id);
                if (effect == null) {
                    source.sendFailure(Component.translatable("commands.gh_bolt.error.missing", id));
                    return 0;
                }
            } else {
                effect = resolveEffect(source, id, List.of());
            }
        } catch (ParseFailure failure) {
            source.sendFailure(failure.component);
            return 0;
        }
        beginFade(effect);
        source.sendSuccess(() -> Component.translatable("commands.gh_bolt.removed", id), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context, Entity ownerEntity) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        requireCreatePermission(source);
        UUID owner;
        if (ownerEntity != null) {
            if (!isPrivileged(source) && (source.getPlayer() == null || !source.getPlayer().getUUID().equals(ownerEntity.getUUID()))) {
                throw ERROR_PERMISSION.create();
            }
            owner = ownerEntity.getUUID();
        } else {
            owner = executorOwner(source);
        }
        int count = 0;
        for (BoltEffect effect : BoltSavedData.get().ownedBy(owner)) {
            beginFade(effect);
            count++;
        }
        int cleared = count;
        source.sendSuccess(() -> Component.translatable("commands.gh_bolt.cleared", cleared), true);
        return cleared;
    }

    private static int list(CommandContext<CommandSourceStack> context, String id) {
        CommandSourceStack source = context.getSource();
        List<BoltEffect> effects = new ArrayList<>();
        boolean privileged = isPrivileged(source);
        UUID self = source.getPlayer() != null ? source.getPlayer().getUUID() : null;
        for (BoltEffect effect : BoltSavedData.get().all()) {
            if (id != null && !effect.id.equals(id)) {
                continue;
            }
            if (!privileged && (self == null || !self.equals(effect.owner))) {
                continue;
            }
            effects.add(effect);
        }
        if (effects.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.gh_bolt.list.empty"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.gh_bolt.list.header", effects.size()), false);
        long gameTime = source.getLevel().getGameTime();
        for (BoltEffect effect : effects) {
            String remaining = effect.duration <= 0
                    ? Component.translatable("commands.gh_bolt.remaining.infinite").getString()
                    : Component.translatable("commands.gh_bolt.remaining.ticks", effect.remainingTicks(gameTime)).getString();
            source.sendSuccess(() -> Component.translatable(
                    "commands.gh_bolt.list.entry",
                    effect.id,
                    effect.shape.commandName(),
                    effect.owner.toString(),
                    effect.dimension.toString(),
                    remaining), false);
        }
        return effects.size();
    }

    public static void beginFade(BoltEffect effect) {
        if (effect.fadeOutStart >= 0L) {
            return;
        }
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        long now = server != null ? server.overworld().getGameTime() : 0L;
        ServerLevel level = server != null ? findLevel(server, effect) : null;
        if (level != null) {
            now = level.getGameTime();
        }
        if (effect.fadeOut <= 0) {
            BoltSavedData.get().remove(effect.owner, effect.id);
            BoltNetwork.removeFromDimension(effect);
            return;
        }
        effect.fadeOutStart = now;
        BoltNetwork.removeFromDimension(effect);
    }

    private static ServerLevel findLevel(net.minecraft.server.MinecraftServer server, BoltEffect effect) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().identifier().equals(effect.dimension)) {
                return level;
            }
        }
        return null;
    }

    private static void requireCreatePermission(CommandSourceStack source) throws CommandSyntaxException {
        if (!canSeeRoot(source)) {
            throw ERROR_PERMISSION.create();
        }
    }

    private static BoltEffect defaults(CommandSourceStack source, String id, BoltShape shape) {
        BoltEffect effect = new BoltEffect();
        effect.id = id;
        effect.owner = executorOwner(source);
        effect.dimension = source.getLevel().dimension().identifier();
        effect.shape = shape;
        effect.color = BoltEffect.parseHex(BoltConfig.SERVER.defaultColor.get(), 0xFACB33);
        effect.core = 0xFFFFFF;
        effect.thickness = BoltConfig.SERVER.defaultThickness.get().floatValue();
        effect.opacity = 0.8f;
        effect.jitter = BoltConfig.SERVER.defaultJitter.get().floatValue();
        effect.updateRate = BoltConfig.SERVER.defaultUpdateRate.get();
        effect.duration = 0;
        effect.fadeIn = 15;
        effect.fadeOut = 15;
        effect.seed = ThreadLocalRandom.current().nextLong();
        effect.createdAt = source.getLevel().getGameTime();
        Vec3 pos = source.getPosition();
        effect.originX = pos.x;
        effect.originY = pos.y;
        effect.originZ = pos.z;
        ChunkPos chunk = ChunkPos.containing(net.minecraft.core.BlockPos.containing(pos));
        effect.chunkX = chunk.x();
        effect.chunkZ = chunk.z();
        if (source.getEntity() != null) {
            effect.entityId = source.getEntity().getUUID();
        }
        if (shape == BoltShape.FOLLOW) {
            effect.strands = 7;
        } else if (shape == BoltShape.AURA) {
            effect.strands = 2;
        } else if (shape == BoltShape.BORDER) {
            effect.strands = 2;
            effect.layers = 5;
        } else if (shape == BoltShape.DOME) {
            effect.strands = 3;
            effect.layers = 5;
            effect.domeRadius = 2f;
            effect.radiusEnd = 2f;
            effect.grow = -1;
        } else if (shape == BoltShape.CUBE) {
            effect.strands = 2;
            effect.cubeRadius = 4f;
            effect.anchor = "entity";
        }
        return effect;
    }

    private static int parseShapeArgs(CommandSourceStack source, BoltEffect effect, List<String> tokens, int index) throws ParseFailure {
        return switch (effect.shape) {
            case BORDER -> parseBorder(source, effect, tokens, index);
            case FOLLOW, AURA, DOME -> parseEntityShape(source, effect, tokens, index);
            case CUBE -> parseCube(source, effect, tokens, index);
            case BEAM -> parseBeam(source, effect, tokens, index);
        };
    }

    private static int parseBorder(CommandSourceStack source, BoltEffect effect, List<String> tokens, int index) throws ParseFailure {
        if (index >= tokens.size()) {
            throw failParse("commands.gh_bolt.error.invalid_shape");
        }
        String mode = tokens.get(index++).toLowerCase(Locale.ROOT);
        if (!mode.equals("chunks") && !mode.equals("blocks")) {
            throw failParse("commands.gh_bolt.error.invalid_shape");
        }
        if (index >= tokens.size()) {
            throw failParse("commands.gh_bolt.error.invalid_shape");
        }
        effect.borderMode = mode;
        effect.radius = parseInt(tokens.get(index++), "radius");
        effect.anchor = "chunk";
        return index;
    }

    private static int parseCube(CommandSourceStack source, BoltEffect effect, List<String> tokens, int index) throws ParseFailure {
        if (index >= tokens.size()) {
            throw failParse("commands.gh_bolt.error.invalid_shape");
        }
        if (looksLikeCoord(tokens.get(index))) {
            if (index + 2 >= tokens.size()) {
                throw failParse("commands.gh_bolt.error.invalid_shape");
            }
            Vec3 pos = parseCoords(source, tokens.get(index), tokens.get(index + 1), tokens.get(index + 2));
            effect.originX = pos.x;
            effect.originY = pos.y;
            effect.originZ = pos.z;
            ChunkPos chunk = ChunkPos.containing(net.minecraft.core.BlockPos.containing(pos));
            effect.chunkX = chunk.x();
            effect.chunkZ = chunk.z();
            effect.entityId = null;
            effect.anchor = "block";
            return index + 3;
        }
        Entity entity = resolveEntityToken(source, tokens.get(index));
        effect.entityId = entity.getUUID();
        effect.originX = entity.getX();
        effect.originY = entity.getY();
        effect.originZ = entity.getZ();
        ChunkPos chunk = entity.chunkPosition();
        effect.chunkX = chunk.x();
        effect.chunkZ = chunk.z();
        effect.anchor = "entity";
        return index + 1;
    }

    private static int parseEntityShape(CommandSourceStack source, BoltEffect effect, List<String> tokens, int index) throws ParseFailure {
        if (index >= tokens.size()) {
            throw failParse("commands.gh_bolt.error.invalid_shape");
        }
        Entity entity = resolveEntityToken(source, tokens.get(index++));
        effect.entityId = entity.getUUID();
        return index;
    }

    private static int parseBeam(CommandSourceStack source, BoltEffect effect, List<String> tokens, int index) throws ParseFailure {
        ParseIndex from = parseEndpoint(source, tokens, index);
        ParseIndex to = parseEndpoint(source, tokens, from.index);
        effect.from = from.endpoint;
        effect.to = to.endpoint;
        return to.index;
    }

    private static ParseIndex parseEndpoint(CommandSourceStack source, List<String> tokens, int index) throws ParseFailure {
        if (index >= tokens.size()) {
            throw failParse("commands.gh_bolt.error.invalid_shape");
        }
        if (looksLikeCoord(tokens.get(index))) {
            if (index + 2 >= tokens.size()) {
                throw failParse("commands.gh_bolt.error.invalid_shape");
            }
            Vec3 pos = parseCoords(source, tokens.get(index), tokens.get(index + 1), tokens.get(index + 2));
            return new ParseIndex(BoltEndpoint.ofPosition(pos), index + 3);
        }
        Entity entity = resolveEntityToken(source, tokens.get(index));
        return new ParseIndex(BoltEndpoint.ofEntity(entity.getUUID(), Vec3.ZERO), index + 1);
    }

    private static UUID parseOptions(CommandSourceStack source, BoltEffect effect, List<String> tokens, int index, boolean creating) throws ParseFailure {
        UUID owner = null;
        while (index < tokens.size()) {
            String option = tokens.get(index++).toLowerCase(Locale.ROOT);
            switch (option) {
                case "color" -> effect.color = parseColor(require(tokens, index++));
                case "core" -> effect.core = parseColor(require(tokens, index++));
                case "thickness" -> effect.thickness = parseFloat(require(tokens, index++), "thickness");
                case "opacity" -> effect.opacity = parseFloat(require(tokens, index++), "opacity");
                case "jitter" -> effect.jitter = parseFloat(require(tokens, index++), "jitter");
                case "update_rate" -> effect.updateRate = parseInt(require(tokens, index++), "update_rate");
                case "duration" -> effect.duration = parseInt(require(tokens, index++), "duration");
                case "fade_in" -> effect.fadeIn = parseInt(require(tokens, index++), "fade_in");
                case "fade_out" -> effect.fadeOut = parseInt(require(tokens, index++), "fade_out");
                case "owner" -> {
                    Entity entity = resolveEntityToken(source, require(tokens, index++));
                    owner = entity.getUUID();
                    effect.owner = owner;
                }
                case "anchor" -> {
                    if (!creating || (effect.shape != BoltShape.BORDER && effect.shape != BoltShape.CUBE)) {
                        throw failOption(option);
                    }
                    String anchor = require(tokens, index++).toLowerCase(Locale.ROOT);
                    if (anchor.equals("chunk")) {
                        effect.anchor = "chunk";
                        if (effect.shape == BoltShape.CUBE) {
                            effect.entityId = null;
                        }
                    } else if (anchor.equals("block") && effect.shape == BoltShape.CUBE) {
                        effect.anchor = "block";
                        effect.entityId = null;
                    } else if (anchor.equals("entity")) {
                        effect.anchor = "entity";
                        Entity entity = resolveEntityToken(source, require(tokens, index++));
                        effect.entityId = entity.getUUID();
                    } else {
                        throw failOption("anchor");
                    }
                }
                case "layers" -> {
                    if (effect.shape != BoltShape.BORDER && effect.shape != BoltShape.DOME) {
                        throw failOption(option);
                    }
                    effect.layers = parseInt(require(tokens, index++), "layers");
                }
                case "radius" -> {
                    if (effect.shape == BoltShape.CUBE) {
                        effect.cubeRadius = parseFloat(require(tokens, index++), "radius");
                    } else if (effect.shape == BoltShape.DOME) {
                        effect.domeRadius = parseFloat(require(tokens, index++), "radius");
                        effect.radiusSpecified = true;
                    } else {
                        throw failOption(option);
                    }
                }
                case "radius_end" -> {
                    if (effect.shape != BoltShape.DOME) {
                        throw failOption(option);
                    }
                    effect.radiusEnd = parseFloat(require(tokens, index++), "radius_end");
                    effect.radiusEndSpecified = true;
                }
                case "grow" -> {
                    if (effect.shape != BoltShape.DOME) {
                        throw failOption(option);
                    }
                    effect.grow = parseInt(require(tokens, index++), "grow");
                }
                case "strands" -> {
                    if (effect.shape == BoltShape.BEAM) {
                        throw failOption(option);
                    }
                    effect.strands = parseInt(require(tokens, index++), "strands");
                }
                case "follow_y" -> {
                    if (effect.shape != BoltShape.BORDER) {
                        throw failOption(option);
                    }
                    effect.followY = parseBoolean(require(tokens, index++));
                }
                case "lifetime" -> {
                    if (effect.shape != BoltShape.FOLLOW) {
                        throw failOption(option);
                    }
                    effect.lifetime = parseInt(require(tokens, index++), "lifetime");
                }
                case "min_speed" -> {
                    if (effect.shape != BoltShape.FOLLOW) {
                        throw failOption(option);
                    }
                    effect.minSpeed = parseFloat(require(tokens, index++), "min_speed");
                }
                case "from_offset" -> {
                    if (effect.shape != BoltShape.BEAM || effect.from == null) {
                        throw failOption(option);
                    }
                    effect.from = effect.from.withOffset(parseOffset(tokens, index));
                    index += 3;
                }
                case "to_offset" -> {
                    if (effect.shape != BoltShape.BEAM || effect.to == null) {
                        throw failOption(option);
                    }
                    effect.to = effect.to.withOffset(parseOffset(tokens, index));
                    index += 3;
                }
                default -> throw failOption(option);
            }
        }
        return owner;
    }

    private static boolean validateLimits(CommandSourceStack source, BoltEffect effect) {
        if (effect.thickness < 0.005f || effect.thickness > 0.25f) {
            fail(source, "commands.gh_bolt.error.limit_value", "thickness");
            return false;
        }
        if (effect.jitter < 0f || effect.jitter > 1f) {
            fail(source, "commands.gh_bolt.error.limit_value", "jitter");
            return false;
        }
        if (effect.opacity < 0f || effect.opacity > 1f) {
            fail(source, "commands.gh_bolt.error.limit_value", "opacity");
            return false;
        }
        if (effect.updateRate < 1 || effect.updateRate > 20) {
            fail(source, "commands.gh_bolt.error.limit_value", "update_rate");
            return false;
        }
        if (effect.duration < 0 || effect.fadeIn < 0 || effect.fadeOut < 0) {
            fail(source, "commands.gh_bolt.error.limit_value", "duration");
            return false;
        }
        if (effect.shape == BoltShape.BORDER) {
            if ("chunks".equals(effect.borderMode) && (effect.radius < 0 || effect.radius > 8)) {
                fail(source, "commands.gh_bolt.error.limit_value", "radius");
                return false;
            }
            if ("blocks".equals(effect.borderMode) && (effect.radius < 1 || effect.radius > 128)) {
                fail(source, "commands.gh_bolt.error.limit_value", "radius");
                return false;
            }
            if (effect.layers < 1 || effect.layers > 16 || effect.strands < 1 || effect.strands > 8) {
                fail(source, "commands.gh_bolt.error.limit_value", "layers/strands");
                return false;
            }
        }
        if (effect.shape == BoltShape.FOLLOW && (effect.strands < 1 || effect.strands > 32 || effect.lifetime < 1 || effect.lifetime > 200)) {
            fail(source, "commands.gh_bolt.error.limit_value", "follow");
            return false;
        }
        if (effect.shape == BoltShape.AURA && (effect.strands < 1 || effect.strands > 16)) {
            fail(source, "commands.gh_bolt.error.limit_value", "strands");
            return false;
        }
        if (effect.shape == BoltShape.DOME) {
            if (effect.domeRadius < 0.5f || effect.domeRadius > 64f || effect.radiusEnd < 0.5f || effect.radiusEnd > 64f) {
                fail(source, "commands.gh_bolt.error.limit_value", "radius");
                return false;
            }
            if (effect.grow < 0 || effect.grow > 1200) {
                fail(source, "commands.gh_bolt.error.limit_value", "grow");
                return false;
            }
            if (effect.layers < 1 || effect.layers > 16 || effect.strands < 1 || effect.strands > 8) {
                fail(source, "commands.gh_bolt.error.limit_value", "layers/strands");
                return false;
            }
        }
        if (effect.shape == BoltShape.CUBE) {
            if (effect.cubeRadius < 0.1f || effect.cubeRadius > 64f) {
                fail(source, "commands.gh_bolt.error.limit_value", "radius");
                return false;
            }
            if (effect.strands < 1 || effect.strands > 8) {
                fail(source, "commands.gh_bolt.error.limit_value", "strands");
                return false;
            }
        }
        return true;
    }

    private static BoltEffect resolveEffect(CommandSourceStack source, String id, List<String> tokens) throws ParseFailure {
        UUID owner = null;
        for (int i = 0; i < tokens.size() - 1; i++) {
            if (tokens.get(i).equalsIgnoreCase("owner")) {
                owner = resolveEntityToken(source, tokens.get(i + 1)).getUUID();
            }
        }
        if (owner != null) {
            BoltEffect effect = BoltSavedData.get().get(owner, id);
            if (effect == null) {
                throw new ParseFailure(Component.translatable("commands.gh_bolt.error.missing", id));
            }
            return effect;
        }
        UUID executor = executorOwner(source);
        BoltEffect own = BoltSavedData.get().get(executor, id);
        if (own != null) {
            return own;
        }
        if (isPrivileged(source)) {
            List<BoltEffect> matches = BoltSavedData.get().findById(id);
            if (matches.size() == 1) {
                return matches.get(0);
            }
            if (matches.size() > 1) {
                throw new ParseFailure(Component.translatable("commands.gh_bolt.error.ambiguous", id));
            }
        }
        throw new ParseFailure(Component.translatable("commands.gh_bolt.error.missing", id));
    }

    private static List<String> stripOwner(List<String> tokens) {
        List<String> stripped = new ArrayList<>();
        for (int i = 0; i < tokens.size(); i++) {
            if (tokens.get(i).equalsIgnoreCase("owner") && i + 1 < tokens.size()) {
                i++;
                continue;
            }
            stripped.add(tokens.get(i));
        }
        return stripped;
    }

    private static UUID executorOwner(CommandSourceStack source) {
        Entity entity = source.getEntity();
        return entity != null ? entity.getUUID() : BoltIds.CONSOLE_OWNER;
    }

    private static Entity resolveEntityToken(CommandSourceStack source, String token) throws ParseFailure {
        try {
            if (token.startsWith("@")) {
                var selector = new net.minecraft.commands.arguments.selector.EntitySelectorParser(
                        new com.mojang.brigadier.StringReader(token), true).parse();
                return selector.findSingleEntity(source);
            }
            ServerPlayer player = source.getServer().getPlayerList().getPlayer(token);
            if (player != null) {
                return player;
            }
            try {
                UUID uuid = UUID.fromString(token);
                Entity entity = source.getLevel().getEntity(uuid);
                if (entity != null) {
                    return entity;
                }
            } catch (IllegalArgumentException ignored) {
            }
            throw failParse("commands.gh_bolt.error.no_entity");
        } catch (CommandSyntaxException e) {
            throw new ParseFailure(Component.translatable("commands.gh_bolt.error.no_entity"));
        }
    }

    private static Vec3 parseCoords(CommandSourceStack source, String x, String y, String z) throws ParseFailure {
        try {
            com.mojang.brigadier.StringReader reader = new com.mojang.brigadier.StringReader(x + " " + y + " " + z);
            return net.minecraft.commands.arguments.coordinates.Vec3Argument.vec3(false).parse(reader).getPosition(source);
        } catch (CommandSyntaxException e) {
            throw failParse("commands.gh_bolt.error.invalid_shape");
        }
    }

    private static Vec3 parseOffset(List<String> tokens, int index) throws ParseFailure {
        if (index + 2 >= tokens.size()) {
            throw failOption("offset");
        }
        return new Vec3(parseDouble(tokens.get(index)), parseDouble(tokens.get(index + 1)), parseDouble(tokens.get(index + 2)));
    }

    private static boolean looksLikeCoord(String token) {
        if (token.isEmpty()) {
            return false;
        }
        char c = token.charAt(0);
        return c == '~' || c == '^' || c == '-' || c == '+' || Character.isDigit(c) || c == '.';
    }

    private static List<String> tokenize(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isWhitespace(c)) {
                if (!current.isEmpty()) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }
        if (!current.isEmpty()) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    private static String require(List<String> tokens, int index) throws ParseFailure {
        if (index >= tokens.size()) {
            throw failParse("commands.gh_bolt.error.invalid_option");
        }
        return tokens.get(index);
    }

    private static int parseColor(String value) throws ParseFailure {
        if (!BoltEffect.isHex(value)) {
            throw new ParseFailure(Component.translatable("commands.gh_bolt.error.invalid_color"));
        }
        return BoltEffect.parseHex(value, 0xFFFFFF);
    }

    private static int parseInt(String value, String name) throws ParseFailure {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw failOption(name);
        }
    }

    private static float parseFloat(String value, String name) throws ParseFailure {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            throw failOption(name);
        }
    }

    private static double parseDouble(String value) throws ParseFailure {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw failOption("offset");
        }
    }

    private static boolean parseBoolean(String value) throws ParseFailure {
        if (value.equalsIgnoreCase("true")) {
            return true;
        }
        if (value.equalsIgnoreCase("false")) {
            return false;
        }
        throw failOption("follow_y");
    }

    private static int fail(CommandSourceStack source, String key) {
        source.sendFailure(Component.translatable(key));
        return 0;
    }

    private static int fail(CommandSourceStack source, String key, String arg) {
        source.sendFailure(Component.translatable(key, arg));
        return 0;
    }

    private static ParseFailure failParse(String key) {
        return new ParseFailure(Component.translatable(key));
    }

    private static ParseFailure failOption(String option) {
        return new ParseFailure(Component.translatable("commands.gh_bolt.error.invalid_option", option));
    }

    private record ParseIndex(BoltEndpoint endpoint, int index) {
    }

    private static final class ParseFailure extends Exception {
        private final Component component;

        private ParseFailure(Component component) {
            this.component = component;
        }
    }
}
