package thaumation.stream;

import net.minecraft.util.StringRepresentable;

/** What a Spout has been told to do. */
public enum Sigil implements StringRepresentable {
    DRAW("draw", 0x5FE0D6),
    KEEP("keep", 0xFFC24A),
    WELCOME("welcome", 0xA6DD4F);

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

    public int colour() {
        return colour;
    }
}
