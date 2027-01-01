package thaumation.client;

import com.mojang.blaze3d.platform.GlStateManager;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.opengl.GL33C;

/** A vertex shader whose output goes to a buffer and never to the screen. */
final class Program {
    private final int id;
    private final Map<String, Integer> uniforms = new HashMap<>();

    Program(String name, String[] attributes, String[] varyings) {
        int shader = GL33C.glCreateShader(GL33C.GL_VERTEX_SHADER);
        GL33C.glShaderSource(shader, source(name));
        GL33C.glCompileShader(shader);
        if (GL33C.glGetShaderi(shader, GL33C.GL_COMPILE_STATUS) == 0) {
            String log = GL33C.glGetShaderInfoLog(shader);
            GL33C.glDeleteShader(shader);
            throw new IllegalStateException("could not compile " + name + ": " + log);
        }
        id = GL33C.glCreateProgram();
        GL33C.glAttachShader(id, shader);
        for (int i = 0; i < attributes.length; i++) {
            GL33C.glBindAttribLocation(id, i, attributes[i]);
        }
        GL33C.glTransformFeedbackVaryings(id, varyings, GL33C.GL_INTERLEAVED_ATTRIBS);
        GL33C.glLinkProgram(id);
        GL33C.glDeleteShader(shader);
        if (GL33C.glGetProgrami(id, GL33C.GL_LINK_STATUS) == 0) {
            String log = GL33C.glGetProgramInfoLog(id);
            GL33C.glDeleteProgram(id);
            throw new IllegalStateException("could not link " + name + ": " + log);
        }
    }

    private static String source(String name) {
        String path = "/assets/thaumation/gpu/" + name + ".vsh";
        try (InputStream in = Program.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("could not read " + path, e);
        }
    }

    void use() {
        GlStateManager._glUseProgram(id);
    }

    int uniform(String name) {
        return uniforms.computeIfAbsent(name, n -> GL33C.glGetUniformLocation(id, n));
    }

    void set(String name, float value) {
        GL33C.glUniform1f(uniform(name), value);
    }
}
