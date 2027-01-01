package thaumation.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import javax.annotation.Nullable;
import org.joml.Vector3f;

/** The line that a stream of light follows between two places: it sways a little, and falls into a Spout from above. */
final class StreamCurve {
    private static final float SWAY = 0.3F;
    private static final float DROP = 0.7F;
    /** How far before a Spout the fall into it begins. */
    private static final float BEFORE = 0.6F;
    private static final float STEPS = 4;
    private static final int FEWEST = 20;

    final Vector3f[] at;
    /** Which way it goes at each point, and a direction across it that turns as little as possible. */
    final Vector3f[] along;
    final Vector3f[] across;
    final float[] far;

    StreamCurve(Vector3f a, boolean dropsToA, Vector3f b, boolean dropsToB) {
        this(a, dropsToA, null, b, dropsToB, null);
    }

    /** {@code outOfA} and {@code outOfB} are the ways it has to leave each end, or null where any will do. */
    StreamCurve(Vector3f a, boolean dropsToA, @Nullable Vector3f outOfA, Vector3f b, boolean dropsToB, @Nullable Vector3f outOfB) {
        List<Vector3f> through = through(a, dropsToA, b, dropsToB);
        Vector3f up = new Vector3f(0, 1, 0);
        Vector3f firstWay = dropsToA ? up : outOfA;
        Vector3f lastWay = dropsToB ? up : outOfB;
        int steps = Math.max(FEWEST, Mth.ceil(a.distance(b) * STEPS));
        at = new Vector3f[steps + 1];
        along = new Vector3f[steps + 1];
        across = new Vector3f[steps + 1];
        far = new float[steps + 1];
        for (int i = 0; i <= steps; i++) {
            at[i] = point(through, firstWay, lastWay, (float) i / steps * (through.size() - 1));
            far[i] = i == 0 ? 0 : far[i - 1] + at[i].distance(at[i - 1]);
        }
        for (int i = 0; i <= steps; i++) {
            along[i] = new Vector3f(at[Math.min(steps, i + 1)]).sub(at[Math.max(0, i - 1)]).normalize();
            Vector3f side = i > 0 ? new Vector3f(across[i - 1]) : Math.abs(along[0].y) > 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            across[i] = side.sub(new Vector3f(along[i]).mul(side.dot(along[i]))).normalize();
        }
    }

    private static List<Vector3f> through(Vector3f a, boolean dropsToA, Vector3f b, boolean dropsToB) {
        List<Vector3f> through = new ArrayList<>();
        through.add(a);
        Vector3f from = dropsToA ? above(a, b) : a;
        Vector3f to = dropsToB ? above(b, a) : b;
        if (dropsToA) {
            through.add(from);
        }
        Vector3f way = new Vector3f(to).sub(from);
        float length = way.length();
        if (length > 1.5F) {
            float sway = Math.min(SWAY, length * 0.06F);
            Vector3f side = new Vector3f(-way.z, 0, way.x);
            side = side.lengthSquared() < 1e-4F ? new Vector3f(sway, 0, 0) : side.normalize(sway);
            through.add(new Vector3f(from).lerp(to, 0.33F).add(side).add(0, sway * 0.8F, 0));
            through.add(new Vector3f(from).lerp(to, 0.67F).sub(side).add(0, sway * 0.5F, 0));
        }
        if (dropsToB) {
            through.add(to);
        }
        through.add(b);
        return through;
    }

    private static Vector3f above(Vector3f spout, Vector3f other) {
        Vector3f back = new Vector3f(other.x - spout.x, 0, other.z - spout.z);
        float length = back.length();
        return back.mul(Math.min(BEFORE, length / 3) / Math.max(1e-3F, length)).add(spout).add(0, DROP, 0);
    }

    private static Vector3f point(List<Vector3f> through, @Nullable Vector3f outOfA, @Nullable Vector3f outOfB, float t) {
        int last = through.size() - 1;
        int i = Math.min((int) t, last - 1);
        float f = t - i;
        Vector3f p1 = through.get(i);
        Vector3f p2 = through.get(i + 1);
        Vector3f p0 = i > 0 ? through.get(i - 1) : new Vector3f(p1).mul(2).sub(p2);
        Vector3f p3 = i + 1 < last ? through.get(i + 2) : new Vector3f(p2).mul(2).sub(p1);
        // Uneven gaps would make an even spline loop, so the slope at each point is limited by the shorter side.
        Vector3f slope1 = i == 0 && outOfA != null ? new Vector3f(outOfA) : slope(p0, p1, p2);
        Vector3f slope2 = i + 1 == last && outOfB != null ? new Vector3f(outOfB).negate() : slope(p1, p2, p3);
        float gap = p1.distance(p2);
        float f2 = f * f;
        float f3 = f2 * f;
        return new Vector3f(p1).mul(2 * f3 - 3 * f2 + 1).add(slope1.mul((f3 - 2 * f2 + f) * gap))
                .add(new Vector3f(p2).mul(3 * f2 - 2 * f3)).add(slope2.mul((f3 - f2) * gap));
    }

    private static Vector3f slope(Vector3f before, Vector3f at, Vector3f after) {
        Vector3f in = new Vector3f(at).sub(before);
        Vector3f out = new Vector3f(after).sub(at);
        float a = Math.max(1e-3F, in.length());
        float b = Math.max(1e-3F, out.length());
        Vector3f slope = in.mul(b / (a * (a + b))).add(out.mul(a / (b * (a + b))));
        return slope.length() > 1 ? slope.normalize() : slope;
    }

    float length() {
        return far[far.length - 1];
    }

    /** Finds the place at a part of the way, from 0 to 1. */
    void find(float part, Vector3f place, Vector3f direction, Vector3f side) {
        float goal = Mth.clamp(part, 0, 1) * length();
        int i = 0;
        int high = far.length - 1;
        while (high - i > 1) {
            int middle = (i + high) / 2;
            if (far[middle] <= goal) {
                i = middle;
            } else {
                high = middle;
            }
        }
        float f = (goal - far[i]) / Math.max(1e-5F, far[high] - far[i]);
        at[i].lerp(at[high], f, place);
        along[i].lerp(along[high], f, direction).normalize();
        across[i].lerp(across[high], f, side).normalize();
    }
}
