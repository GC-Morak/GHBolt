package com.godsandheroes.bolt.command;

import com.godsandheroes.bolt.effect.BoltEffect;
import com.godsandheroes.bolt.effect.BoltSavedData;
import com.godsandheroes.bolt.effect.BoltShape;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

final class BoltSuggestions {
    private static final List<String> SHAPES = List.of("border", "follow", "aura", "beam", "dome", "cube");
    private static final List<String> EXAMPLE_IDS = List.of("parede", "rastro", "aura", "raio", "domo", "cubo");
    private static final List<String> SELECTORS = List.of("@s", "@p", "@a", "@e", "@r");
    private static final List<String> COLORS = List.of("#FACB33", "#FFFFFF", "#21c45a", "#c8f7c0", "#ff7a1a", "#4fc3f7");
    private static final List<String> COORDS = List.of("~", "~1", "0");

    private BoltSuggestions() {
    }

    static CompletableFuture<Suggestions> createIds(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(EXAMPLE_IDS, builder);
    }

    static CompletableFuture<Suggestions> existingIds(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        Set<String> ids = new LinkedHashSet<>();
        for (BoltEffect effect : BoltSavedData.get().all()) {
            ids.add(effect.id);
        }
        return SharedSuggestionProvider.suggest(ids, builder);
    }

    static CompletableFuture<Suggestions> createArgs(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        return suggestArgs(context.getSource(), builder, null, true);
    }

    static CompletableFuture<Suggestions> setArgs(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        String id = context.getArgument("id", String.class);
        BoltShape shape = null;
        List<BoltEffect> matches = BoltSavedData.get().findById(id);
        if (matches.size() == 1) {
            shape = matches.get(0).shape;
        }
        return suggestArgs(context.getSource(), builder, shape, false);
    }

    private static CompletableFuture<Suggestions> suggestArgs(CommandSourceStack source, SuggestionsBuilder builder,
            BoltShape knownShape, boolean creating) {
        String remaining = builder.getRemaining();
        int lastSpace = remaining.lastIndexOf(' ');
        String current = lastSpace < 0 ? remaining : remaining.substring(lastSpace + 1);
        List<String> completed = tokenize(lastSpace < 0 ? "" : remaining.substring(0, lastSpace));
        SuggestionsBuilder currentBuilder = builder.createOffset(builder.getStart() + remaining.length() - current.length());

        List<String> suggestions = creating
                ? createSuggestions(source, completed, knownShape)
                : optionSuggestions(source, completed, knownShape, false);
        return SharedSuggestionProvider.suggest(suggestions, currentBuilder);
    }

    private static List<String> createSuggestions(CommandSourceStack source, List<String> completed, BoltShape ignored) {
        if (completed.isEmpty()) {
            return SHAPES;
        }
        BoltShape shape = BoltShape.byName(completed.get(0).toLowerCase(Locale.ROOT));
        if (shape == null) {
            return SHAPES;
        }
        if (!shapeArgsComplete(shape, completed)) {
            return shapeValueSuggestions(source, shape, completed);
        }
        int optionStart = shapeArgCount(shape, completed);
        return optionSuggestions(source, completed.subList(optionStart, completed.size()), shape, true);
    }

    private static boolean shapeArgsComplete(BoltShape shape, List<String> completed) {
        return switch (shape) {
            case BORDER -> completed.size() >= 3;
            case FOLLOW, AURA, DOME -> completed.size() >= 2;
            case CUBE -> cubeComplete(completed);
            case BEAM -> beamComplete(completed);
        };
    }

    private static int shapeArgCount(BoltShape shape, List<String> completed) {
        return switch (shape) {
            case BORDER -> 3;
            case FOLLOW, AURA, DOME -> 2;
            case CUBE -> cubeArgCount(completed);
            case BEAM -> beamArgCount(completed);
        };
    }

    private static boolean cubeComplete(List<String> completed) {
        if (completed.size() < 2) {
            return false;
        }
        if (looksLikeCoord(completed.get(1))) {
            return completed.size() >= 4;
        }
        return true;
    }

    private static int cubeArgCount(List<String> completed) {
        if (completed.size() >= 2 && looksLikeCoord(completed.get(1))) {
            return Math.min(completed.size(), 4);
        }
        return Math.min(completed.size(), 2);
    }

    private static List<String> cubeTargetSuggestions(CommandSourceStack source, List<String> completed) {
        if (completed.size() == 1) {
            List<String> suggestions = new ArrayList<>(entitySuggestions(source));
            suggestions.addAll(COORDS);
            return suggestions;
        }
        return COORDS;
    }

    private static boolean beamComplete(List<String> completed) {
        int afterFrom = consumeEndpoint(completed, 1);
        if (afterFrom < 0) {
            return false;
        }
        return consumeEndpoint(completed, afterFrom) >= 0;
    }

    private static int beamArgCount(List<String> completed) {
        int afterFrom = consumeEndpoint(completed, 1);
        if (afterFrom < 0) {
            return completed.size();
        }
        int afterTo = consumeEndpoint(completed, afterFrom);
        return afterTo < 0 ? completed.size() : afterTo;
    }

    private static int consumeEndpoint(List<String> tokens, int index) {
        if (index >= tokens.size()) {
            return -1;
        }
        if (looksLikeCoord(tokens.get(index))) {
            return index + 2 < tokens.size() ? index + 3 : -1;
        }
        return index + 1;
    }

    private static List<String> shapeValueSuggestions(CommandSourceStack source, BoltShape shape, List<String> completed) {
        return switch (shape) {
            case BORDER -> {
                if (completed.size() == 1) {
                    yield List.of("chunks", "blocks");
                }
                if ("blocks".equalsIgnoreCase(completed.get(1))) {
                    yield List.of("8", "16", "32");
                }
                yield List.of("1", "2", "4");
            }
            case FOLLOW, AURA, DOME -> entitySuggestions(source);
            case CUBE -> cubeTargetSuggestions(source, completed);
            case BEAM -> beamEndpointSuggestions(source, completed);
        };
    }

    private static List<String> beamEndpointSuggestions(CommandSourceStack source, List<String> completed) {
        int index = 1;
        int fromEnd = endpointLength(completed, index);
        if (completed.size() < index + fromEnd) {
            return endpointPartSuggestions(source, completed, index);
        }
        int toStart = index + fromEnd;
        int toEnd = endpointLength(completed, toStart);
        if (completed.size() < toStart + toEnd) {
            return endpointPartSuggestions(source, completed, toStart);
        }
        return List.of();
    }

    private static int endpointLength(List<String> tokens, int index) {
        if (index >= tokens.size()) {
            return 1;
        }
        return looksLikeCoord(tokens.get(index)) ? 3 : 1;
    }

    private static List<String> endpointPartSuggestions(CommandSourceStack source, List<String> completed, int start) {
        if (completed.size() == start) {
            List<String> suggestions = new ArrayList<>(entitySuggestions(source));
            suggestions.addAll(COORDS);
            return suggestions;
        }
        return COORDS;
    }

    private static List<String> optionSuggestions(CommandSourceStack source, List<String> completed, BoltShape shape,
            boolean creating) {
        if (shape == null) {
            return List.of();
        }
        if (completed.size() >= 2
                && completed.get(completed.size() - 2).equalsIgnoreCase("anchor")
                && completed.get(completed.size() - 1).equalsIgnoreCase("entity")) {
            return entitySuggestions(source);
        }
        if (awaitingValue(completed)) {
            return valueSuggestions(source, completed.get(completed.size() - 1).toLowerCase(Locale.ROOT), shape);
        }
        if (awaitingOffset(completed)) {
            return COORDS;
        }
        Set<String> used = usedOptions(completed);
        List<String> options = new ArrayList<>();
        addIfUnused(options, used, "color");
        addIfUnused(options, used, "core");
        addIfUnused(options, used, "thickness");
        addIfUnused(options, used, "opacity");
        addIfUnused(options, used, "jitter");
        addIfUnused(options, used, "update_rate");
        addIfUnused(options, used, "duration");
        addIfUnused(options, used, "fade_in");
        addIfUnused(options, used, "fade_out");
        addIfUnused(options, used, "owner");
        if (shape != BoltShape.BEAM) {
            addIfUnused(options, used, "strands");
        }
        if (shape == BoltShape.BORDER) {
            if (creating) {
                addIfUnused(options, used, "anchor");
            }
            addIfUnused(options, used, "layers");
            addIfUnused(options, used, "follow_y");
        }
        if (shape == BoltShape.FOLLOW) {
            addIfUnused(options, used, "lifetime");
            addIfUnused(options, used, "min_speed");
        }
        if (shape == BoltShape.DOME) {
            addIfUnused(options, used, "radius");
            addIfUnused(options, used, "radius_end");
            addIfUnused(options, used, "grow");
            addIfUnused(options, used, "layers");
        }
        if (shape == BoltShape.CUBE) {
            addIfUnused(options, used, "radius");
            if (creating) {
                addIfUnused(options, used, "anchor");
            }
        }
        if (shape == BoltShape.BEAM) {
            addIfUnused(options, used, "from_offset");
            addIfUnused(options, used, "to_offset");
        }
        return options;
    }

    private static boolean awaitingValue(List<String> completed) {
        if (completed.isEmpty()) {
            return false;
        }
        String last = completed.get(completed.size() - 1).toLowerCase(Locale.ROOT);
        return switch (last) {
            case "color", "core", "thickness", "opacity", "jitter", "update_rate", "duration", "fade_in", "fade_out",
                    "owner", "anchor", "layers", "radius", "radius_end", "grow", "strands", "follow_y", "lifetime",
                    "min_speed" -> true;
            default -> false;
        };
    }

    private static boolean awaitingOffset(List<String> completed) {
        int from = lastIndexOf(completed, "from_offset");
        int to = lastIndexOf(completed, "to_offset");
        int start = Math.max(from, to);
        if (start < 0) {
            return false;
        }
        int values = completed.size() - start - 1;
        return values < 3;
    }

    private static List<String> valueSuggestions(CommandSourceStack source, String option, BoltShape shape) {
        return switch (option) {
            case "color", "core" -> COLORS;
            case "thickness" -> List.of("0.02", "0.04", "0.08");
            case "opacity" -> List.of("0.5", "0.8", "1.0");
            case "jitter" -> List.of("0.1", "0.2", "0.4");
            case "update_rate" -> List.of("1", "2", "4");
            case "duration" -> List.of("0", "40", "80", "200");
            case "fade_in", "fade_out" -> List.of("0", "10", "15", "20");
            case "owner" -> entitySuggestions(source);
            case "anchor" -> shape == BoltShape.CUBE ? List.of("chunk", "block", "entity") : List.of("chunk", "entity");
            case "layers" -> List.of("1", "3", "5", "8");
            case "radius" -> shape == BoltShape.CUBE ? List.of("0.25", "0.5", "1", "2", "4", "8") : List.of("2", "4", "8", "12");
            case "radius_end" -> List.of("2", "8", "12", "16");
            case "grow" -> List.of("20", "40", "80");
            case "strands" -> shape == BoltShape.FOLLOW ? List.of("3", "5", "7", "12") : List.of("1", "2", "3", "5");
            case "follow_y" -> List.of("true", "false");
            case "lifetime" -> List.of("8", "10", "12", "20");
            case "min_speed" -> List.of("0.05", "0.08", "0.2");
            default -> List.of();
        };
    }

    private static Set<String> usedOptions(List<String> completed) {
        Set<String> used = new LinkedHashSet<>();
        for (int i = 0; i < completed.size(); i++) {
            String token = completed.get(i).toLowerCase(Locale.ROOT);
            used.add(token);
            if (token.equals("anchor") && i + 1 < completed.size() && completed.get(i + 1).equalsIgnoreCase("entity")) {
                i += 2;
            } else if (token.equals("from_offset") || token.equals("to_offset")) {
                i += 3;
            } else if (isOptionName(token)) {
                i++;
            }
        }
        return used;
    }

    private static boolean isOptionName(String token) {
        return switch (token) {
            case "color", "core", "thickness", "opacity", "jitter", "update_rate", "duration", "fade_in", "fade_out",
                    "owner", "anchor", "layers", "radius", "radius_end", "grow", "strands", "follow_y", "lifetime",
                    "min_speed", "from_offset", "to_offset" -> true;
            default -> false;
        };
    }

    private static void addIfUnused(List<String> options, Set<String> used, String option) {
        if (!used.contains(option)) {
            options.add(option);
        }
    }

    private static List<String> entitySuggestions(CommandSourceStack source) {
        List<String> suggestions = new ArrayList<>(SELECTORS);
        suggestions.addAll(source.getOnlinePlayerNames());
        return suggestions;
    }

    private static int lastIndexOf(List<String> tokens, String value) {
        for (int i = tokens.size() - 1; i >= 0; i--) {
            if (tokens.get(i).equalsIgnoreCase(value)) {
                return i;
            }
        }
        return -1;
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
}
