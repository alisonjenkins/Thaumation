package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL33C;

/** The programs and captured items that all storms share. */
final class Gpu {
    private final Arena arena = new Arena();
    private final Program mover = new Program("motion", new String[] {"seed", "life"}, new String[] {"place", "facing"});
    private final Program shaper = new Program("shape",
            new String[] {"pos", "color", "uv", "mid", "normal", "tangent", "kind", "glow", "ids"}, Layout.VARYINGS);
    private final Program weaver = new Program("stream", new String[] {"centre", "along", "across", "spot"}, Layout.VARYINGS);
    private int captured;
    private int capturedVersion = -1;

    Arena arena() {
        return arena;
    }

    Program mover() {
        return mover;
    }

    /** Winds ribbons of light around the paths of streams. */
    Program weaver() {
        return weaver;
    }

    Program shaper() {
        return shaper;
    }

    /** Binds a vertex array that reads all captured vertices. */
    void bindCaptured() {
        if (capturedVersion == arena.buffer().version()) {
            GlStateManager._glBindVertexArray(captured);
            return;
        }
        capturedVersion = arena.buffer().version();
        captured = freshArray(captured);
        attachCaptured(arena.buffer().id());
    }

    /** Makes and binds a vertex array, in place of an old one unless that is 0. */
    static int freshArray(int old) {
        if (old != 0) {
            GlStateManager._glDeleteVertexArrays(old);
        }
        int array = GlStateManager._glGenVertexArrays();
        GlStateManager._glBindVertexArray(array);
        return array;
    }

    /** Points the bound vertex array at captured vertices, in the order of {@link Capture#INTS}. */
    private static void attachCaptured(int buffer) {
        GlStateManager._glBindBuffer(GL33C.GL_ARRAY_BUFFER, buffer);
        int stride = Arena.VERTEX_BYTES;
        GL33C.glVertexAttribPointer(0, 3, GL33C.GL_FLOAT, false, stride, 0);
        GL33C.glVertexAttribIPointer(1, 1, GL33C.GL_UNSIGNED_INT, stride, 12);
        GL33C.glVertexAttribPointer(2, 2, GL33C.GL_FLOAT, false, stride, 16);
        GL33C.glVertexAttribPointer(3, 2, GL33C.GL_FLOAT, false, stride, 24);
        GL33C.glVertexAttribPointer(4, 4, GL33C.GL_BYTE, true, stride, 32);
        GL33C.glVertexAttribPointer(5, 4, GL33C.GL_BYTE, true, stride, 36);
        GL33C.glVertexAttribIPointer(6, 1, GL33C.GL_UNSIGNED_INT, stride, 40);
        GL33C.glVertexAttribIPointer(7, 1, GL33C.GL_UNSIGNED_INT, stride, 44);
        GL33C.glVertexAttribIPointer(8, 2, GL33C.GL_UNSIGNED_INT, stride, 48);
        for (int i = 0; i < 9; i++) {
            GL33C.glEnableVertexAttribArray(i);
        }
    }
}
