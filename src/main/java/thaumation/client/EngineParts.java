package thaumation.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** The Engine's moving parts, for one distance: 0 up close, 2 from afar. */
final class EngineParts {
    static final float[] LENGTHS = {0.48F, 0.42F, 0.42F, 0.36F};
    static final int STEEL_HOOP = 1;
    private static final int BRASS = 0xEBB04E;
    private static final int OLD_BRASS = 0xA97C43;
    private static final int LEAF = 0xF2BE5C;
    private static final int STEEL = 0x8F9AA0;
    private static final float[][] PLATES = {{0.11F, 0.34F, 0.31F}, {0.31F, 0.33F, 0.23F}, {0.22F, 0.2F, 0.012F}};
    /** How far a plate's edges curl back. */
    private static final float BEND = 0.42F;
    private static final float[][] STUDS = {{4, 0xA97C43}, {6, 0xEBB04E}, {8, 0xA97C43}};
    private static final EngineParts[] BY_DISTANCE = {new EngineParts(0), new EngineParts(1), new EngineParts(2)};

    final EngineMesh limb;
    final EngineMesh joint;
    /** Lower plate, upper plate and tip, without glass. */
    final EngineMesh[] plates = new EngineMesh[3];
    /** The glass of the lower and upper plates. */
    final EngineMesh[] glass = new EngineMesh[2];
    final EngineMesh[] hoops = new EngineMesh[EngineMotion.HOOPS];
    final EngineMesh table;
    final EngineMesh runes;
    final EngineMesh bigWheel;
    final EngineMesh smallWheel;
    final EngineMesh ball;
    final EngineMesh essence;
    final EngineMesh jar;

    private EngineParts(int far) {
        int round = far == 0 ? 8 : 6;
        EngineMesh.Maker limb = metal(OLD_BRASS).bar('z', 0.06F, 0.06F, -0.1F, 0.1F, 0, 0, 0, round, true).colour(BRASS);
        for (int side = -1; side <= 1; side += 2) {
            limb.box(0.045F, LENGTHS[0], 0.03F, 0, LENGTHS[0] / 2, side * 0.055F);
        }
        if (far == 0) {
            limb.colour(STEEL).bar('y', 0.022F, 0.022F, 0.02F, LENGTHS[0] * 0.85F, 0, 0, 0, 6, false);
        }
        this.limb = limb.make();
        joint = metal(OLD_BRASS).bar('z', 0.042F, 0.042F, -0.075F, 0.075F, 0, 0, 0, round, true).make();
        for (int i = 0; i < 3; i++) {
            plates[i] = frame(i, far);
        }
        for (int i = 0; i < 2; i++) {
            glass[i] = new EngineMesh.Maker().tile(1, 0, 1).sheet(rows(i, far == 0 ? 5 : 3, far == 0 ? 4 : 2), false).make();
        }
        for (int i = 0; i < hoops.length; i++) {
            EngineMesh.Maker hoop = metal(i == STEEL_HOOP ? STEEL : BRASS).hoop(1, 0.045F, far == 0 ? 24 : far == 1 ? 16 : 10, far == 0 ? 4 : 3);
            if (far < 2) {
                hoop.colour((int) STUDS[i][1]);
                for (int s = 0; s < STUDS[i][0]; s++) {
                    hoop.stud(Mth.TWO_PI * s / STUDS[i][0], 1.06F, 0.12F, 0.16F);
                }
            }
            hoops[i] = hoop.make();
        }
        table = far == 2 ? metal(BRASS).hoop(0.43F, 0.035F, 12, 3).make() : metal(BRASS).gear(0.43F, 0.07F, 22, 4).make();
        EngineMesh.Maker runes = new EngineMesh.Maker();
        int segments = far == 2 ? 12 : 24;
        for (int i = 0; i < segments; i++) {
            float a = Mth.TWO_PI * i / segments;
            float b = Mth.TWO_PI * (i + 1) / segments;
            runes.tile(i % 4, 1, 1).quad(around(b, 0.69F, 0.895F), around(a, 0.69F, 0.895F), around(a, 0.72F, 0.77F), around(b, 0.72F, 0.77F),
                    around((a + b) / 2, 1, 0));
        }
        this.runes = runes.make();
        bigWheel = metal(BRASS).gear(0.13F, 0.045F, 9, 4).bar('z', 0.04F, 0.04F, -0.02F, 0.03F, 0, 0, 0, 6, true)
                .box(0.24F, 0.025F, 0.02F, 0, 0, 0).box(0.025F, 0.24F, 0.02F, 0, 0, 0).make();
        smallWheel = metal(STEEL).gear(0.09F, 0.04F, 7, 4).box(0.16F, 0.025F, 0.02F, 0, 0, 0).box(0.025F, 0.16F, 0.02F, 0, 0, 0).make();
        ball = metal(BRASS).box(0.016F, 0.16F, 0.016F, 0, -0.08F, 0)
                .bar('y', 0.022F, 0.046F, -0.22F, -0.18F, 0, 0, 0, 8, true).bar('y', 0.046F, 0.022F, -0.18F, -0.14F, 0, 0, 0, 8, true).make();
        essence = new EngineMesh.Maker().tile(2, 0, 1).bar('y', 0.115F, 0.115F, 0, 1, 0, 0, 0, 8, true).make();
        jar = new EngineMesh.Maker().tile(1, 0, 1).bar('y', 0.14F, 0.14F, 0, 1, 0, 0, 0, 8, false).make();
    }

    static EngineParts at(double blocks) {
        return BY_DISTANCE[blocks < 20 ? 0 : blocks < 40 ? 1 : 2];
    }

    boolean plain() {
        return this == BY_DISTANCE[2];
    }

    boolean close() {
        return this == BY_DISTANCE[0];
    }

    private static EngineMesh.Maker metal(int colour) {
        return new EngineMesh.Maker().tile(0, 0, 1).colour(colour);
    }

    private static Vector3f around(float angle, float radius, float y) {
        return new Vector3f(Mth.cos(angle) * radius, y, Mth.sin(angle) * radius);
    }

    private static float width(int plate, float v) {
        float[] w = PLATES[plate];
        return (1 - v) * (1 - v) * w[0] + 2 * v * (1 - v) * w[1] + v * v * w[2];
    }

    /** A place on a plate: u from -1 to 1 across it, v from 0 to 1 up it. */
    private static Vector3f point(int plate, float u, float v) {
        float across = u * width(plate, v);
        return new Vector3f(-BEND * across * across, v * LENGTHS[plate + 1], across);
    }

    private static Vector3f[][] rows(int plate, int rows, int columns) {
        Vector3f[][] out = new Vector3f[rows + 1][columns + 1];
        for (int j = 0; j <= rows; j++) {
            for (int i = 0; i <= columns; i++) {
                out[j][i] = point(plate, 2F * i / columns - 1, (float) j / rows);
            }
        }
        return out;
    }

    private static EngineMesh frame(int plate, int far) {
        boolean tip = plate == 2;
        int steps = far == 0 ? 5 : far == 1 ? 3 : 2;
        List<Vector3f> edge = new ArrayList<>();
        for (int i = 0; i <= steps; i++) {
            edge.add(point(plate, -1, (float) i / steps));
        }
        for (int i = tip ? steps - 1 : steps; i >= 0; i--) {
            edge.add(point(plate, 1, (float) i / steps));
        }
        if (plate > 0) {
            edge.add(edge.getFirst());
        }
        Vector3f face = new Vector3f(1, 0, 0);
        EngineMesh.Maker out = metal(BRASS).wire(edge, 0.027F, far == 0 ? 4 : 3, face);
        if (tip) {
            out.colour(LEAF).sheet(rows(plate, steps, 2), true);
        }
        if (far == 0) {
            out.colour(OLD_BRASS);
            for (int side = tip ? 0 : -1; side <= (tip ? 0 : 1); side += 2) {
                List<Vector3f> rib = new ArrayList<>();
                for (int i = 0; i <= 4; i++) {
                    float v = i / 4F;
                    rib.add(point(plate, side * Mth.sin(v * Mth.PI) * 0.62F, v));
                }
                out.wire(rib, 0.016F, 3, face);
            }
        }
        return out.make();
    }
}
