package thaumation.stream;

import net.minecraft.util.StringRepresentable;

/** What a Spout has been told to do. */
public enum Sigil implements StringRepresentable {
    DRAW("draw", 0x5FE0D6),
    KEEP("keep", 0xFFC24A),
    WELCOME("welcome", 0xA6DD4F),
    OFFER("offer", 0xC48CFF),
    MAKE("make", 0xFF7A52);

    public static final StringRepresentable.EnumCodec<Sigil> CODEC = StringRepresentable.fromEnum(Sigil::values);

    private final String name;
    private final int colour;

    Sigil(String name, int colour) {
        this.name = name;
        this.colour = colour;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** Whether it brings things out of the storm. */
    boolean brings() {
        return this == KEEP || this == WELCOME;
    }

    /** Whether an Eddy is too weak to understand it. */
    boolean needsGyre() {
        return this == OFFER || this == MAKE;
    }

    public int colour() {
        return colour;
    }
}
