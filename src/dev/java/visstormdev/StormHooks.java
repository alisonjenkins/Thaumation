package visstormdev;

/** The script's way to switch the mod's drawing between test modes. */
final class StormHooks {
    private StormHooks() {
    }

    static void set(String key, String value) {
        throw new IllegalArgumentException("unknown setting " + key + "=" + value);
    }

    static String describe() {
        return "nothing drawn yet";
    }
}
