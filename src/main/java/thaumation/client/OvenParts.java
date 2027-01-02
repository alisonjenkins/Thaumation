package thaumation.client;

import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** The shape of an Oven, with its mouth to the north and the middle of its floor at nought. */
final class OvenParts {
    static final float MOUTH_FLOOR = 0.98F;
    static final float EMBERS = 2.72F;
    private static final int STONE = 2;
    private static final int CLAY = 1;
    private static final float EDGE = 1.5F;
    private static final float PLINTH = 0.89F;
    private static final float RIM = 0.97F;
    private static final float DOME = 1.36F;
    private static final float DOME_FOOT = 0.96F;
    private static final float DOME_RISE = 1.12F;
    private static final int COLUMNS = 40;
    private static final int ROWS = 12;
    private static final float ARCH = 0.46F;
    private static final float ARCH_MIDDLE = 1.4F;
    private static final float MOUTH_FRONT = -1.43F;
    private static final float MOUTH_BACK = -0.5F;
    /** Half a brick of the dome beyond the mouth, so that no corner of one reaches into it. The stones hide the gap. */
    private static final float CLEAR = 0.57F;
    /** So far that from above nobody sees in behind them. */
    private static final float STONE_DEEP = 0.5F;
    private static final int CURVE = 10;

    /** All that only the light of the place falls on. */
    static final EngineMesh BODY = body();
    /** Inside the mouth, from bright at the back to dark at the front. */
    static final EngineMesh THROAT = throat();
    static final EngineMesh FIRE = new EngineMesh.Maker().tile(1, 1, 1).quad(at(-ARCH, ARCH_MIDDLE + ARCH, MOUTH_BACK), at(ARCH, ARCH_MIDDLE + ARCH, MOUTH_BACK),
            at(ARCH, MOUTH_FLOOR, MOUTH_BACK), at(-ARCH, MOUTH_FLOOR, MOUTH_BACK), at(0, 0, -1)).make();
    /** What is seen down the chimney. */
    static final EngineMesh SHAFT = new EngineMesh.Maker().tile(2, 1, 1).quad(at(-0.25F, EMBERS, -0.25F), at(0.25F, EMBERS, -0.25F),
            at(0.25F, EMBERS, 0.25F), at(-0.25F, EMBERS, 0.25F), at(0, 1, 0)).make();

    private OvenParts() {
    }

    private static Vector3f at(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    private static EngineMesh body() {
        EngineMesh.Maker out = new EngineMesh.Maker();
        plinth(out);
        dome(out);
        chimney(out);
        stones(out);
        return out.make();
    }

    private static void plinth(EngineMesh.Maker out) {
        for (int turn = 0; turn < 4; turn++) {
            float angle = turn * Mth.HALF_PI;
            Vector3f face = at(0, 0, -1).rotateY(angle);
            for (int i = -1; i <= 1; i++) {
                out.colour(0xFFFFFF).patch(STONE, 1 - PLINTH, 1, PLINTH).quad(at(i - 0.5F, PLINTH, -EDGE).rotateY(angle), at(i + 0.5F, PLINTH, -EDGE).rotateY(angle),
                        at(i + 0.5F, 0, -EDGE).rotateY(angle), at(i - 0.5F, 0, -EDGE).rotateY(angle), face);
                out.colour(EngineParts.BRASS).patch(0, 0, 1, RIM - PLINTH).quad(at(i - 0.5F, RIM, -EDGE).rotateY(angle), at(i + 0.5F, RIM, -EDGE).rotateY(angle),
                        at(i + 0.5F, PLINTH, -EDGE).rotateY(angle), at(i - 0.5F, PLINTH, -EDGE).rotateY(angle), face);
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                flat(out.colour(EngineParts.BRASS).tile(0, 0, 1), x, RIM, z, 1);
                flat(out.colour(0xFFFFFF).tile(STONE, 0, 1), x, 0, z, -1);
            }
        }
    }

    private static void flat(EngineMesh.Maker out, int x, float y, int z, int up) {
        out.quad(at(x - 0.5F, y, z - 0.5F), at(x + 0.5F, y, z - 0.5F), at(x + 0.5F, y, z + 0.5F), at(x - 0.5F, y, z + 0.5F), at(0, up, 0));
    }

    private static void dome(EngineMesh.Maker out) {
        out.colour(0xFFFFFF);
        Vector3f[][] points = new Vector3f[ROWS + 1][COLUMNS + 1];
        for (int row = 0; row <= ROWS; row++) {
            float up = Mth.HALF_PI * row / ROWS;
            for (int i = 0; i <= COLUMNS; i++) {
                float around = Mth.TWO_PI * (i + 0.5F) / COLUMNS;
                points[row][i] = at(Mth.sin(around) * Mth.cos(up), Mth.sin(up), -Mth.cos(around) * Mth.cos(up));
            }
        }
        for (int row = 0; row < ROWS; row++) {
            for (int i = 0; i < COLUMNS; i++) {
                Vector3f[] normals = {points[row + 1][i], points[row + 1][i + 1], points[row][i + 1], points[row][i]};
                Vector3f[] corners = new Vector3f[4];
                Vector3f middle = new Vector3f();
                for (int k = 0; k < 4; k++) {
                    corners[k] = at(normals[k].x * DOME, DOME_FOOT + normals[k].y * DOME * DOME_RISE, normals[k].z * DOME);
                    middle.add(new Vector3f(corners[k]).div(4));
                }
                if (middle.z < 0 && Mth.length(middle.x, Math.max(0, middle.y - ARCH_MIDDLE)) < CLEAR) {
                    continue;
                }
                out.patch(CLAY + i % 4 / 4F, (ROWS - 1 - row) % 4 / 4F, 0.25F, 0.25F).round(corners, normals);
            }
        }
        loop(out.colour(EngineParts.BRASS).tile(0, 0, 1), 1.345F, 0.045F, 1.16F, true);
    }

    private static void chimney(EngineMesh.Maker out) {
        out.colour(0xFFFFFF).patch(3, 0, 1, 0.6F).bar('y', 0.44F, 0.34F, 2.3F, 2.9F, 0, 0, 0, 16, false);
        for (int i = 0; i < 16; i++) {
            float a = Mth.TWO_PI * i / 16;
            float b = Mth.TWO_PI * (i + 1) / 16;
            out.patch(3, 0, 0.25F, 0.2F).quad(at(Mth.cos(a) * 0.33F, 2.9F, Mth.sin(a) * 0.33F), at(Mth.cos(b) * 0.33F, 2.9F, Mth.sin(b) * 0.33F),
                    at(Mth.cos(b) * 0.33F, EMBERS - 0.02F, Mth.sin(b) * 0.33F), at(Mth.cos(a) * 0.33F, EMBERS - 0.02F, Mth.sin(a) * 0.33F),
                    at(-Mth.cos(a), 0, -Mth.sin(a)));
        }
        loop(out.colour(EngineParts.BRASS).tile(0, 0, 1), 0.35F, 0.05F, 2.9F, false);
    }

    /** A brass hoop that lies flat, and may leave the mouth free. */
    private static void loop(EngineMesh.Maker out, float radius, float r, float y, boolean open) {
        int steps = radius > 1 ? 40 : 16;
        for (int i = 0; i < steps; i++) {
            float a = Mth.TWO_PI * i / steps;
            float b = Mth.TWO_PI * (i + 1) / steps;
            if (open && Math.abs(Mth.sin((a + b) / 2)) * radius < CLEAR && Mth.cos((a + b) / 2) > 0) {
                continue;
            }
            for (int k = 0; k < 4; k++) {
                Vector3f[] corners = new Vector3f[4];
                Vector3f[] normals = new Vector3f[4];
                for (int c = 0; c < 4; c++) {
                    float round = c == 1 || c == 2 ? b : a;
                    float over = Mth.HALF_PI * (k + (c > 1 ? 1 : 0));
                    normals[c] = at(Mth.sin(round) * Mth.cos(over), Mth.sin(over), -Mth.cos(round) * Mth.cos(over));
                    corners[c] = at(Mth.sin(round) * radius, y, -Mth.cos(round) * radius).add(new Vector3f(normals[c]).mul(r));
                }
                out.round(corners, normals);
            }
        }
    }

    /** Nine stones over the mouth, and two beside it on either side. */
    private static void stones(EngineMesh.Maker out) {
        out.colour(0xFFFFFF);
        for (int i = 0; i <= 8; i++) {
            stone(out, i, true, i / 8F * Mth.PI, Mth.cos(i / 8F * Mth.PI) * CLEAR, ARCH_MIDDLE + Mth.sin(i / 8F * Mth.PI) * CLEAR);
        }
        for (int side = -1; side <= 1; side += 2) {
            stone(out, side + 2, false, 0, side * CLEAR, 1.06F);
            stone(out, side + 4, false, 0, side * CLEAR, 1.25F);
        }
    }

    private static void stone(EngineMesh.Maker out, int which, boolean wedge, float turn, float x, float y) {
        Vector3f middle = at(x, y, -1.45F + STONE_DEEP / 2);
        out.patch(STONE + (which % 2 == 0 ? 0 : 0.25F), 0.25F * (which % 4), 0.3F, 0.2F);
        for (int axis = 0; axis < 3; axis++) {
            for (int side = -1; side <= 1; side += 2) {
                Vector3f[] corner = new Vector3f[4];
                for (int i = 0; i < 4; i++) {
                    float p = i == 1 || i == 2 ? 0.5F : -0.5F;
                    float q = i > 1 ? -0.5F : 0.5F;
                    float s = side * 0.5F;
                    float wide = 0.26F * (axis == 0 ? s : p);
                    float high = 0.2F * (wedge ? 1.08F * (1 + wide / CLEAR) : 1);
                    corner[i] = at(wide, high * (axis == 1 ? s : q), STONE_DEEP * (axis == 2 ? s : axis == 0 ? p : q)).rotateZ(turn).add(middle);
                }
                out.quad(corner[0], corner[1], corner[2], corner[3], at(axis == 0 ? side : 0, axis == 1 ? side : 0, axis == 2 ? side : 0).rotateZ(turn));
            }
        }
    }

    private static EngineMesh throat() {
        EngineMesh.Maker out = new EngineMesh.Maker().tile(0, 1, 1);
        Vector3f[] arch = new Vector3f[CURVE + 3];
        arch[0] = at(ARCH, MOUTH_FLOOR, 0);
        arch[CURVE + 2] = at(-ARCH, MOUTH_FLOOR, 0);
        for (int i = 0; i <= CURVE; i++) {
            float a = Mth.PI * i / CURVE;
            arch[i + 1] = at(Mth.cos(a) * ARCH, ARCH_MIDDLE + Mth.sin(a) * ARCH, 0);
        }
        for (int i = 0; i < arch.length; i++) {
            Vector3f a = arch[i];
            Vector3f b = arch[(i + 1) % arch.length];
            Vector3f in = at(0, ARCH_MIDDLE - 0.1F, 0).sub(new Vector3f(a).add(b).mul(0.5F));
            out.quad(at(a.x, a.y, MOUTH_BACK), at(b.x, b.y, MOUTH_BACK), at(b.x, b.y, MOUTH_FRONT), at(a.x, a.y, MOUTH_FRONT), in);
        }
        return out.make();
    }
}
