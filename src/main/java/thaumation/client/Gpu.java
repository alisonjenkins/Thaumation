package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferUploader;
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

    /**
     * Lets go of the mod's vertex array. The game draws on with the array it bound last, and ours have no index buffer:
     * a draw with one of them crashes the driver.
     */
    static void releaseArray() {
        GlStateManager._glBindVertexArray(0);
        BufferUploader.invalidate();
    }

    /**
     * Puts the state back after a transform feedback pass. Without the flush, a Ryzen's own graphics (Mesa 26.3) loses
     * the game's next draw.
     */
    static void endCapture() {
        GL33C.glBindBufferBase(GL33C.GL_TRANSFORM_FEEDBACK_BUFFER, 0, 0);
        GL33C.glBindTexture(GL33C.GL_TEXTURE_BUFFER, 0);
        GL33C.glDisable(GL33C.GL_RASTERIZER_DISCARD);
        releaseArray();
        GL33C.glFlush();
    }

    /** Whether a draw with the present state mixes with what is there. Buffers of whole numbers never do. */
    static boolean blends() {
        int target = GL33C.glGetInteger(GL33C.GL_DRAW_BUFFER0);
        if (!GL33C.glIsEnabledi(GL33C.GL_BLEND, 0) || target < GL33C.GL_COLOR_ATTACHMENT0) {
            return false;
        }
        int type = GL33C.glGetFramebufferAttachmentParameteri(GL33C.GL_DRAW_FRAMEBUFFER, target,
                GL33C.GL_FRAMEBUFFER_ATTACHMENT_COMPONENT_TYPE);
        return type != GL33C.GL_INT && type != GL33C.GL_UNSIGNED_INT;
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
