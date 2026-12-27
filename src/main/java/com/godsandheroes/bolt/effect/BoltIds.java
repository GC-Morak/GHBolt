package com.godsandheroes.bolt.effect;

import java.util.UUID;
import java.util.regex.Pattern;

public final class BoltIds {
    public static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_./-]{1,64}");
    public static final UUID CONSOLE_OWNER = new UUID(0L, 0L);

    private BoltIds() {
    }

    public static boolean isValid(String id) {
        return id != null && ID_PATTERN.matcher(id).matches();
    }

    public static String key(UUID owner, String id) {
        return owner + "/" + id;
    }
}
