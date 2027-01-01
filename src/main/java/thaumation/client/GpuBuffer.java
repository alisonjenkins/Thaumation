package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL33C;

/** A buffer that grows and keeps count of the graphics memory the mod holds. */
final class GpuBuffer {
    private static long total;

    private final int usage;
    private int id;
    private int texture;
    private long size;
    private int version;

    GpuBuffer(int usage) {
        this.usage = usage;
    }

    /** Bytes of graphics memory in all the mod's buffers. */
    static long total() {
        return total;
    }

    int id() {
        return id;
    }

    /** Changes with every new buffer object; the id cannot tell, as the driver hands out old ids again. */
    int version() {
        return version;
    }

    /** Makes room for {@code bytes}. Old contents are copied if {@code keep}, else lost. True if the buffer object changed. */
    boolean reserve(long bytes, boolean keep) {
        if (bytes <= size) {
            return false;
        }
        long bigger = Math.max(bytes, size + size / 2);
        int fresh = GlStateManager._glGenBuffers();
        GlStateManager._glBindBuffer(GL33C.GL_COPY_WRITE_BUFFER, fresh);
        GL33C.glBufferData(GL33C.GL_COPY_WRITE_BUFFER, bigger, usage);
        if (keep && id != 0) {
            GlStateManager._glBindBuffer(GL33C.GL_COPY_READ_BUFFER, id);
            GL33C.glCopyBufferSubData(GL33C.GL_COPY_READ_BUFFER, GL33C.GL_COPY_WRITE_BUFFER, 0, 0, size);
            GlStateManager._glBindBuffer(GL33C.GL_COPY_READ_BUFFER, 0);
        }
        GlStateManager._glBindBuffer(GL33C.GL_COPY_WRITE_BUFFER, 0);
        free();
        id = fresh;
        size = bigger;
        version++;
        total += size;
        return true;
    }

    void write(long offset, int[] data) {
        GlStateManager._glBindBuffer(GL33C.GL_COPY_WRITE_BUFFER, id);
        GL33C.glBufferSubData(GL33C.GL_COPY_WRITE_BUFFER, offset, data);
        GlStateManager._glBindBuffer(GL33C.GL_COPY_WRITE_BUFFER, 0);
    }

    void write(long offset, float[] data) {
        GlStateManager._glBindBuffer(GL33C.GL_COPY_WRITE_BUFFER, id);
        GL33C.glBufferSubData(GL33C.GL_COPY_WRITE_BUFFER, offset, data);
        GlStateManager._glBindBuffer(GL33C.GL_COPY_WRITE_BUFFER, 0);
    }

    /** Binds the buffer as a texture that shaders read with texelFetch, on the active unit. */
    void bindTexture(int format) {
        boolean fresh = texture == 0;
        if (fresh) {
            texture = GL33C.glGenTextures();
        }
        GL33C.glBindTexture(GL33C.GL_TEXTURE_BUFFER, texture);
        if (fresh) {
            GL33C.glTexBuffer(GL33C.GL_TEXTURE_BUFFER, format, id);
        }
    }

    void free() {
        if (texture != 0) {
            GL33C.glDeleteTextures(texture);
            texture = 0;
        }
        if (id != 0) {
            GlStateManager._glDeleteBuffers(id);
            id = 0;
            total -= size;
            size = 0;
        }
    }
}
