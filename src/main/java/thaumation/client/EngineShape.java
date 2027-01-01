package thaumation.client;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;

/**
 * The shapes an Engine unfolds into. Arms are in degrees from upright, leaning outwards: limb, lower plate, upper
 * plate, tip, and the twist of the plates. Hoops are radius, height, tilt, second tilt and turning speed.
 */
enum EngineShape {
    FOLDED(0x8D7F62, new float[] {50, 0, -35, -70, 0}, new float[] {50, 0, -35, -70, 0}, 1.5F, 0.13F,
            new float[][] {{0.3F, 1.5F, 90, 0, 0.3F}, {0.3F, 1.5F, 90, 0, 0.3F}, {0.3F, 1.5F, 90, 0, 0.3F}}, 0, 0, 0, 1.5F),
    FABRICO(0xF0BD55, new float[] {20, 8, -40, -140, 0}, new float[] {60, -62, -80, -178, 0}, 2.56F, 0.15F,
            new float[][] {{0.34F, 2.56F, 0, 0, 0.9F}, {0.26F, 2.56F, 90, 0, -0.9F}, {0.2F, 2.56F, 45, 0, 1.2F}}, 0.1F, 0, 0, 1.66F),
    PERDITIO(0xB3A2C4, new float[] {30, -42, 38, -18, 88}, new float[] {4, 28, -40, 18, 88}, 1.62F, 0.25F,
            new float[][] {{0.3F, 1.62F, 60, 0, -3}, {0.34F, 1.62F, 0, 60, 3.4F}, {0.26F, 1.62F, 30, 30, -4}}, -2.6F, 1, 0, 1.62F),
    AQUA(0x45D2FF, new float[] {-19, 1, 47, 130, 0}, new float[] {-18, 0, 38, 112, 0}, 2.42F, 0.24F,
            new float[][] {{0.3F, 2.16F, 90, 0, 0.4F}, {0.46F, 1.3F, 90, 0, -0.4F}, {0.36F, 1.1F, 90, 0, 0.4F}}, 0.16F, 0, 1, 2.42F),
    INSTRUMENTUM(0x6A7CFF, new float[] {-25, 42, 86, 2, 12}, new float[] {-25, 42, 86, 2, 12}, 2.02F, 0.17F,
            new float[][] {{0.62F, 2.02F, 90, 0, 2.5F}, {0.45F, 2.1F, 90, 0, -2}, {0.3F, 2.2F, 90, 0, 2.5F}}, 3, 0.5F, 0, 2.38F);

    final int colour;
    private final float[] even;
    private final float[] odd;
    final float orbHeight;
    final float orbSize;
    final float[][] hoops;
    final float spin;
    final float spikes;
    final float ripples;
    final float itemHeight;

    EngineShape(int colour, float[] even, float[] odd, float orbHeight, float orbSize, float[][] hoops, float spin, float spikes,
            float ripples, float itemHeight) {
        this.colour = colour;
        this.even = even;
        this.odd = odd;
        this.orbHeight = orbHeight;
        this.orbSize = orbSize;
        this.hoops = hoops;
        this.spin = spin;
        this.spikes = spikes;
        this.ripples = ripples;
        this.itemHeight = itemHeight;
    }

    float[] arm(int arm) {
        return arm % 2 == 0 ? even : odd;
    }

    /** What the arms add to their angles while it works. The phase is that of one arm. */
    void beat(float phase, float time, int arm, float strength, float[] out) {
        switch (this) {
            case FABRICO -> {
                float strike = (float) Math.pow(Math.max(0, Math.sin(time * 1.6F + arm * 2.1F)), 4) * strength;
                out[1] = -5 * strike;
                out[2] = -14 * strike;
                out[3] = -22 * strike;
            }
            case PERDITIO -> out[3] = (float) Math.sin(phase * 3) * 10 * strength;
            case AQUA -> {
                out[2] = (float) Math.sin(phase * 0.8F) * 5 * strength;
                out[3] = (float) Math.sin(phase * 0.8F - 0.8F) * 10 * strength;
            }
            case INSTRUMENTUM -> out[3] = (float) Math.sin(phase) * 3 * strength;
            case FOLDED -> {
            }
        }
    }

    /** An essentia that has no shape of its own leaves the Engine folded around it. */
    static EngineShape of(@Nullable Holder<IAspect> aspect) {
        if (aspect == null) {
            return FOLDED;
        }
        return aspect.is(TTAspects.FABRICO) ? FABRICO
                : aspect.is(TTAspects.PERDITIO) ? PERDITIO
                : aspect.is(TTAspects.AQUA) ? AQUA
                : aspect.is(TTAspects.INSTRUMENTUM) ? INSTRUMENTUM
                : FOLDED;
    }
}
