package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.lwjgl.opengl.GL33C;

/**
 * The bytes of one finished vertex: every attribute an entity shader may ask for, always written.
 * Iris adds the last three to the game's entity format while a shader pack is on.
 */
final class Layout {
    static final int STRIDE = 56;
    static final String[] VARYINGS = {
            "outPos", "outColor", "outUv", "outOverlay", "outLight", "outNormal", "outIds", "outMid", "outTangent"};

    private Layout() {
    }

    private static int offset(String attribute) {
        return switch (attribute) {
            case "Position" -> 0;
            case "Color" -> 12;
            case "UV0" -> 16;
            case "UV1" -> 24;
            case "UV2" -> 28;
            case "Normal" -> 32;
            case "iris_Entity" -> 36;
            case "mc_midTexCoord" -> 44;
            case "at_tangent" -> 52;
            default -> -1;
        };
    }

    /** Points the bound vertex array at a buffer of finished vertices, as the shader's own format wants them. */
    static void attach(VertexFormat format, int buffer) {
        GlStateManager._glBindBuffer(GL33C.GL_ARRAY_BUFFER, buffer);
        int index = 0;
        for (VertexFormatElement element : format.getElements()) {
            int offset = offset(format.getElementName(element));
            if (offset >= 0) {
                GlStateManager._enableVertexAttribArray(index);
                element.setupBufferState(index, offset, STRIDE);
            }
            index++;
        }
    }
}
