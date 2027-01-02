package thaumation.stream;

import net.minecraft.network.chat.Component;

/** Why a Spout stands still. */
public enum Wait {
    /** It does not wait for anything that somebody has to do. */
    NOTHING(""),
    NO_SIGIL("spout.no_sigil"),
    UNNAMED("spout.unnamed"),
    UNJOINED("spout.unjoined"),
    NO_WAY("spout.no_way"),
    NO_TARGET("spout.no_target"),
    FORBIDDEN("spout.forbidden"),
    FULL("spout.full"),
    STORM_KINDS("eddy.full_kinds"),
    STORM_AMOUNT("eddy.full_amount"),
    LACKS("spout.lacks"),
    HIDDEN("spout.hidden"),
    CLASH("spout.clash"),
    /** The storm holds nothing that it was told to send. That may be just as it should be. */
    NONE("spout.none"),
    BURNS("spout.burns"),
    ASLEEP("eddy.asleep"),
    NEEDS_GYRE("spout.needs_gyre"),
    PROMISED("spout.promised"),
    UNTAUGHT("spout.untaught"),
    /** Something has been brought here, and nothing has come back for a long while. */
    SILENT("spout.silent");

    private final String key;

    Wait(String key) {
        this.key = key;
    }

    /** Whether somebody has to do something before it goes on. */
    public boolean calls() {
        return this != NOTHING && this != NONE;
    }

    public Component message() {
        return Component.translatable("message.thaumation." + key);
    }
}
