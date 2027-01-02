package thaumation.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** One moving part, made once and then drawn in any place. Everything is made of quads that face outwards. */
final class EngineMesh {
    private static final int STRIDE = 8;
    /** The share of the texture that one tile of sixteen takes up. */
    private static final float TILE = 0.25F;

    private final float[] data;
    private final int[] colours;

    private EngineMesh(Maker maker) {
        data = new float[maker.data.size()];
        for (int i = 0; i < data.length; i++) {
            data[i] = maker.data.get(i);
        }
        colours = maker.colours.stream().mapToInt(Integer::intValue).toArray();
    }

    int quads() {
        return colours.length;
    }

    /** Draws it in its own colours. */
    void draw(Matrix4f pose, VertexConsumer out, int light) {
        draw(pose, out, 0, light);
    }

    /** Draws it in one colour, or in its own colours for 0. */
    void draw(Matrix4f m, VertexConsumer out, int colour, int light) {
        float scale = 1 / Mth.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
        for (int i = 0, vertex = 0; i < data.length; i += STRIDE, vertex++) {
            float x = data[i];
            float y = data[i + 1];
            float z = data[i + 2];
            float nx = data[i + 3] * scale;
            float ny = data[i + 4] * scale;
            float nz = data[i + 5] * scale;
            out.addVertex(
                    m.m00() * x + m.m10() * y + m.m20() * z + m.m30(),
                    m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                    m.m02() * x + m.m12() * y + m.m22() * z + m.m32(),
                    colour == 0 ? colours[vertex >> 2] : colour, data[i + 6], data[i + 7], OverlayTexture.NO_OVERLAY, light,
                    m.m00() * nx + m.m10() * ny + m.m20() * nz,
                    m.m01() * nx + m.m11() * ny + m.m21() * nz,
                    m.m02() * nx + m.m12() * ny + m.m22() * nz);
        }
    }

    /** Draws something that shines: no side of it is darker than another. */
    void shine(Matrix4f m, VertexConsumer out, int colour) {
        for (int i = 0; i < data.length; i += STRIDE) {
            float x = data[i];
            float y = data[i + 1];
            float z = data[i + 2];
            out.addVertex(
                    m.m00() * x + m.m10() * y + m.m20() * z + m.m30(),
                    m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                    m.m02() * x + m.m12() * y + m.m22() * z + m.m32(),
                    colour, data[i + 6], data[i + 7], OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, 0, 1, 0);
        }
    }

    static final class Maker {
        private final List<Float> data = new ArrayList<>();
        private final List<Integer> colours = new ArrayList<>();
        private final Vector3f[] corner = new Vector3f[4];
        private final Vector3f[] normal = new Vector3f[4];
        private int colour = -1;
        private float u0 = 0;
        private float v0 = 0;
        private float width = TILE;
        private float height = TILE;

        EngineMesh make() {
            return new EngineMesh(this);
        }

        Maker colour(int rgb) {
            colour = 0xFF000000 | rgb;
            return this;
        }

        /** The tile of the texture to paint with, and how many tiles wide it is. */
        Maker tile(int x, int y, int wide) {
            u0 = x * TILE;
            v0 = y * TILE;
            width = wide * TILE;
            height = TILE;
            return this;
        }

        /** A piece of the texture, measured in tiles. */
        Maker patch(float x, float y, float wide, float high) {
            u0 = x * TILE;
            v0 = y * TILE;
            width = wide * TILE;
            height = high * TILE;
            return this;
        }

        /** Puts a corner in place. The four corners go around the quad, either way. */
        private void corner(int i, Vector3f at, Vector3f out, float u, float v) {
            corner[i] = at;
            normal[i] = out;
            us[i] = u;
            vs[i] = v;
        }

        private final float[] us = new float[4];
        private final float[] vs = new float[4];

        private void quad() {
            Vector3f across = new Vector3f(corner[2]).sub(corner[0]);
            Vector3f face = new Vector3f(corner[3]).sub(corner[1]);
            across.cross(face);
            Vector3f out = new Vector3f(normal[0]).add(normal[1]).add(normal[2]).add(normal[3]);
            boolean flip = across.dot(out) < 0;
            for (int k = 0; k < 4; k++) {
                int i = flip ? 3 - k : k;
                Vector3f n = new Vector3f(normal[i]).normalize();
                for (float value : new float[] {corner[i].x, corner[i].y, corner[i].z, n.x, n.y, n.z,
                        u0 + us[i] * width, v0 + vs[i] * height}) {
                    data.add(value);
                }
            }
            colours.add(colour);
        }

        Maker quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f out) {
            corner(0, a, out, 0, 0);
            corner(1, b, out, 1, 0);
            corner(2, c, out, 1, 1);
            corner(3, d, out, 0, 1);
            quad();
            return this;
        }

        /** With a way out of its own for each corner, so that it looks bent. */
        Maker round(Vector3f[] at, Vector3f[] out) {
            corner(0, at[0], out[0], 0, 0);
            corner(1, at[1], out[1], 1, 0);
            corner(2, at[2], out[2], 1, 1);
            corner(3, at[3], out[3], 0, 1);
            quad();
            return this;
        }

        Maker box(float w, float h, float d, float x, float y, float z) {
            for (int axis = 0; axis < 3; axis++) {
                for (int side = -1; side <= 1; side += 2) {
                    Vector3f[] at = new Vector3f[4];
                    for (int i = 0; i < 4; i++) {
                        float p = i == 1 || i == 2 ? 0.5F : -0.5F;
                        float q = i > 1 ? 0.5F : -0.5F;
                        float s = side * 0.5F;
                        at[i] = new Vector3f(x + w * (axis == 0 ? s : p), y + h * (axis == 1 ? s : axis == 0 ? p : q), z + d * (axis == 2 ? s : q));
                    }
                    quad(at[0], at[1], at[2], at[3], new Vector3f(axis == 0 ? side : 0, axis == 1 ? side : 0, axis == 2 ? side : 0));
                }
            }
            return this;
        }

        /** A round bar along the given axis ('y' or 'z'), from one end to the other, with flat ends if asked. */
        Maker bar(char axis, float r0, float r1, float from, float to, float x, float y, float z, int sides, boolean ends) {
            for (int i = 0; i < sides; i++) {
                Vector3f a = ring(axis, i, sides);
                Vector3f b = ring(axis, i + 1, sides);
                Vector3f along = axis == 'y' ? new Vector3f(0, 1, 0) : new Vector3f(0, 0, 1);
                Vector3f at = new Vector3f(x, y, z);
                corner(0, place(a, r0, along, from, at), a, (float) i / sides, 1);
                corner(1, place(b, r0, along, from, at), b, (i + 1F) / sides, 1);
                corner(2, place(b, r1, along, to, at), b, (i + 1F) / sides, 0);
                corner(3, place(a, r1, along, to, at), a, (float) i / sides, 0);
                quad();
                if (ends && i % 2 == 0) {
                    Vector3f c = ring(axis, i + 2, sides);
                    for (int end = 0; end < 2; end++) {
                        float r = end == 0 ? r0 : r1;
                        float h = end == 0 ? from : to;
                        quad(place(a, r, along, h, at), place(b, r, along, h, at), place(c, r, along, h, at),
                                place(a, 0, along, h, at), new Vector3f(along).mul(end == 0 ? -1 : 1));
                    }
                }
            }
            return this;
        }

        private static Vector3f ring(char axis, int i, int sides) {
            float angle = Mth.TWO_PI * i / sides;
            return axis == 'y' ? new Vector3f(Mth.cos(angle), 0, Mth.sin(angle)) : new Vector3f(Mth.cos(angle), Mth.sin(angle), 0);
        }

        private static Vector3f place(Vector3f out, float r, Vector3f along, float far, Vector3f at) {
            return new Vector3f(out).mul(r).add(along.x * far, along.y * far, along.z * far).add(at);
        }

        /** A wire along the points. The side hint keeps its faces from twisting. */
        Maker wire(List<Vector3f> points, float r, int sides, Vector3f hint) {
            List<Vector3f[]> rings = new ArrayList<>();
            for (int i = 0; i < points.size(); i++) {
                Vector3f along = new Vector3f(points.get(Math.min(i + 1, points.size() - 1))).sub(points.get(Math.max(i - 1, 0))).normalize();
                Vector3f p = new Vector3f(along).cross(hint).normalize();
                Vector3f q = new Vector3f(along).cross(p).normalize();
                Vector3f[] ring = new Vector3f[sides];
                for (int k = 0; k < sides; k++) {
                    float angle = Mth.TWO_PI * k / sides;
                    ring[k] = new Vector3f(p).mul(Mth.cos(angle)).add(new Vector3f(q).mul(Mth.sin(angle)));
                }
                rings.add(ring);
            }
            for (int i = 0; i + 1 < points.size(); i++) {
                for (int k = 0; k < sides; k++) {
                    Vector3f[] here = rings.get(i);
                    Vector3f[] next = rings.get(i + 1);
                    int l = (k + 1) % sides;
                    corner(0, new Vector3f(here[k]).mul(r).add(points.get(i)), here[k], (float) k / sides, 0);
                    corner(1, new Vector3f(here[l]).mul(r).add(points.get(i)), here[l], (k + 1F) / sides, 0);
                    corner(2, new Vector3f(next[l]).mul(r).add(points.get(i + 1)), next[l], (k + 1F) / sides, 1);
                    corner(3, new Vector3f(next[k]).mul(r).add(points.get(i + 1)), next[k], (float) k / sides, 1);
                    quad();
                }
            }
            return this;
        }

        /** A ring around the z axis. */
        Maker hoop(float radius, float r, int steps, int sides) {
            for (int i = 0; i < steps; i++) {
                for (int k = 0; k < sides; k++) {
                    for (int c = 0; c < 4; c++) {
                        int s = i + (c == 1 || c == 2 ? 1 : 0);
                        int t = k + (c > 1 ? 1 : 0);
                        float a = Mth.TWO_PI * s / steps;
                        float b = Mth.TWO_PI * t / sides;
                        Vector3f out = new Vector3f(Mth.cos(a) * Mth.cos(b), Mth.sin(a) * Mth.cos(b), Mth.sin(b));
                        corner(c, new Vector3f(Mth.cos(a) * radius, Mth.sin(a) * radius, 0).add(new Vector3f(out).mul(r)), out,
                                s - i, (float) t / sides);
                    }
                    quad();
                }
            }
            return this;
        }

        /** A wheel around the z axis, with square teeth. */
        Maker gear(float radius, float w, int teeth, int sides) {
            hoop(radius, w / 2, Math.max(8, teeth), sides);
            for (int i = 0; i < teeth; i++) {
                float a = Mth.TWO_PI * i / teeth;
                stud(a, radius + w * 0.7F, w * 0.6F, w * 0.8F);
            }
            return this;
        }

        /** A small block on a ring, at an angle. Its inner face is hidden, so it is left out. */
        Maker stud(float angle, float radius, float size, float deep) {
            Vector3f out = new Vector3f(Mth.cos(angle), Mth.sin(angle), 0);
            Vector3f side = new Vector3f(-out.y, out.x, 0);
            Vector3f z = new Vector3f(0, 0, 1);
            Vector3f[] to = {out, side, new Vector3f(side).negate(), z, new Vector3f(z).negate()};
            for (Vector3f face : to) {
                Vector3f p = face.z != 0 ? out : z;
                Vector3f q = face == out || face.z != 0 ? side : out;
                Vector3f[] at = new Vector3f[4];
                for (int i = 0; i < 4; i++) {
                    Vector3f v = new Vector3f(face).add(new Vector3f(p).mul(i == 1 || i == 2 ? 1 : -1)).add(new Vector3f(q).mul(i > 1 ? 1 : -1));
                    float o = v.dot(out) * size / 2;
                    float s = v.dot(side) * size / 2;
                    at[i] = new Vector3f(out).mul(radius + o).add(new Vector3f(side).mul(s)).add(0, 0, v.z * deep / 2);
                }
                quad(at[0], at[1], at[2], at[3], face);
            }
            return this;
        }

        /** A bent sheet: the points by row, drawn on one side, or on both with the normals turned for the back. */
        Maker sheet(Vector3f[][] points, boolean bothSides) {
            int rows = points.length - 1;
            int columns = points[0].length - 1;
            for (int j = 0; j < rows; j++) {
                for (int i = 0; i < columns; i++) {
                    Vector3f a = points[j][i];
                    Vector3f b = points[j][i + 1];
                    Vector3f c = points[j + 1][i + 1];
                    Vector3f d = points[j + 1][i];
                    Vector3f out = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b)).normalize();
                    for (int side = 0; side < (bothSides ? 2 : 1); side++) {
                        Vector3f n = side == 0 ? out : new Vector3f(out).negate();
                        corner(0, a, n, (float) i / columns, (float) j / rows);
                        corner(1, b, n, (i + 1F) / columns, (float) j / rows);
                        corner(2, c, n, (i + 1F) / columns, (j + 1F) / rows);
                        corner(3, d, n, (float) i / columns, (j + 1F) / rows);
                        quad();
                    }
                }
            }
            return this;
        }
    }
}
