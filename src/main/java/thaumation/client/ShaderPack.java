package thaumation.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import thaumation.Thaumation;

/** What the drawing needs to know about Iris. Without Iris there is never a pack. */
final class ShaderPack {
    private static final ByteBufferBuilder SCRATCH = new ByteBufferBuilder(1024);
    private static MethodHandle inUse;
    private static MethodHandle shadowPass;
    private static MethodHandle itemIds;
    private static MethodHandle pipeline;
    private static MethodHandle overridePhase;
    private static Object noPhase;
    private static Field shadowDirectives;
    private static MethodHandle entityShadows;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            inUse = lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris)
                    .asType(MethodType.methodType(boolean.class));
            shadowPass = lookup.findVirtual(api, "isRenderingShadowPass", MethodType.methodType(boolean.class)).bindTo(iris)
                    .asType(MethodType.methodType(boolean.class));
            Class<?> settings = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
            Object current = settings.getField("INSTANCE").get(null);
            itemIds = lookup.unreflect(settings.getMethod("getItemIds")).bindTo(current)
                    .asType(MethodType.methodType(Object.class));
            findShadowSettings(lookup);
        } catch (ClassNotFoundException e) {
            Thaumation.LOG.debug("No Iris", e);
        } catch (Throwable e) {
            Thaumation.LOG.warn("This Iris is unknown; storms may need a resource reload after changing shader packs", e);
        }
    }

    private ShaderPack() {
    }

    private static void findShadowSettings(MethodHandles.Lookup lookup) throws Throwable {
        String iris = "net.irisshaders.iris.";
        Object manager = Class.forName(iris + "Iris").getMethod("getPipelineManager").invoke(null);
        MethodHandle current = lookup.unreflect(manager.getClass().getMethod("getPipelineNullable")).bindTo(manager)
                .asType(MethodType.methodType(Object.class));
        Class<?> phase = Class.forName(iris + "pipeline.WorldRenderingPhase");
        MethodHandle override = lookup.unreflect(Class.forName(iris + "pipeline.WorldRenderingPipeline")
                .getMethod("setOverridePhase", phase)).asType(MethodType.methodType(void.class, Object.class, Object.class));
        Field directives = Class.forName(iris + "pipeline.IrisRenderingPipeline").getDeclaredField("shadowDirectives");
        directives.setAccessible(true);
        MethodHandle entities = lookup.unreflect(directives.getType().getMethod("shouldRenderEntities"))
                .asType(MethodType.methodType(boolean.class, Object.class));
        noPhase = phase.getField("NONE").get(null);
        overridePhase = override;
        shadowDirectives = directives;
        entityShadows = entities;
        pipeline = current;
    }

    /** Whether the pack wants shadows of entities, such as dropped items. Only for use in the shadow pass. */
    static boolean entityShadows() {
        try {
            return pipeline != null
                    && (boolean) entityShadows.invokeExact(shadowDirectives.get((Object) pipeline.invokeExact()));
        } catch (Throwable e) {
            throw new IllegalStateException("asking Iris whether entities have shadows", e);
        }
    }

    /** Iris picks programs by what the game is drawing; while terrain is drawn, entity shaders would get the wrong ones. */
    static void outsideTerrain(Runnable draw) {
        setOverridePhase(noPhase);
        try {
            draw.run();
        } finally {
            setOverridePhase(null);
        }
    }

    private static void setOverridePhase(Object phase) {
        try {
            overridePhase.invokeExact((Object) pipeline.invokeExact(), phase);
        } catch (Throwable e) {
            throw new IllegalStateException("telling Iris what is being drawn", e);
        }
    }

    static boolean inUse() {
        try {
            return inUse != null && (boolean) inUse.invokeExact();
        } catch (Throwable e) {
            throw new IllegalStateException("asking Iris for the shader pack", e);
        }
    }

    static boolean shadowPass() {
        try {
            return shadowPass != null && (boolean) shadowPass.invokeExact();
        } catch (Throwable e) {
            throw new IllegalStateException("asking Iris for the shadow pass", e);
        }
    }

    /** An object that is replaced whenever the numbers that packs give to items may have changed. */
    static Object identity() {
        try {
            return itemIds == null ? null : (Object) itemIds.invokeExact();
        } catch (Throwable e) {
            throw new IllegalStateException("asking Iris for the item ids", e);
        }
    }

    /**
     * The numbers by which the pack knows the item being drawn now: three shorts, for entity, block entity and item.
     * Iris writes them into any entity vertex, so one is built and read back.
     */
    static long ids() {
        BufferBuilder builder = new BufferBuilder(SCRATCH, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        for (int i = 0; i < 4; i++) {
            builder.addVertex(0, 0, 0, -1, 0, 0, 0, 0, 0, 1, 0);
        }
        try (MeshData mesh = builder.buildOrThrow()) {
            VertexFormat format = mesh.drawState().format();
            for (VertexFormatElement element : format.getElements()) {
                if (format.getElementName(element).equals("iris_Entity")) {
                    int at = format.getOffset(element);
                    return mesh.vertexBuffer().getInt(at) & 0xFFFFFFFFL
                            | (mesh.vertexBuffer().getShort(at + 4) & 0xFFFFL) << 32;
                }
            }
            return 0;
        }
    }
}
