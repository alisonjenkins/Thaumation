package visstorm.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import visstorm.VisStorm;

/** What storms need to know about Iris. Without Iris there is never a pack. */
final class ShaderPack {
    private static final ByteBufferBuilder SCRATCH = new ByteBufferBuilder(1024);
    private static MethodHandle shadowPass;
    private static MethodHandle itemIds;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            shadowPass = lookup.findVirtual(api, "isRenderingShadowPass", MethodType.methodType(boolean.class)).bindTo(iris)
                    .asType(MethodType.methodType(boolean.class));
            Class<?> settings = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
            Object current = settings.getField("INSTANCE").get(null);
            itemIds = lookup.unreflect(settings.getMethod("getItemIds")).bindTo(current)
                    .asType(MethodType.methodType(Object.class));
        } catch (ClassNotFoundException e) {
            VisStorm.LOG.debug("No Iris", e);
        } catch (Throwable e) {
            VisStorm.LOG.warn("This Iris is unknown; storms may need a resource reload after changing shader packs", e);
        }
    }

    private ShaderPack() {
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
