package thaumationdev;

import thaumation.client.Storms;

/** The script's way to switch the mod's drawing between test modes. */
final class StormHooks {
    private StormHooks() {
    }

    static void set(String key, String value) {
        switch (key) {
            case "draw" -> {
                Storms.setEnabled(value.equals("gpu"));
                Naive.mode = Naive.Mode.valueOf(value.toUpperCase(java.util.Locale.ROOT));
            }
            case "run" -> Storms.setRunning(Boolean.parseBoolean(value));
            case "broken" -> Storms.setBroken(Boolean.parseBoolean(value));
            default -> throw new IllegalArgumentException("unknown setting " + key + "=" + value);
        }
    }

    static String describe() {
        return Storms.describe();
    }
}
