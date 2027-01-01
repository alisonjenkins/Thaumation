package thaumation.client;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.lwjgl.opengl.GL33C;
import thaumation.Thaumation;
import thaumation.storage.ItemKey;

/** The captured vertices of every kind of item that any storm shows, each kept once. */
final class Arena {
    static final int VERTEX_BYTES = Capture.INTS * 4;

    private final Map<ItemKey, Kind> kinds = new HashMap<>();
    private final GpuBuffer buffer = new GpuBuffer(GL33C.GL_STATIC_DRAW);
    private int vertices;
    private int generation;

    /** Changes when every {@link Kind} handed out before has become invalid. */
    int generation() {
        return generation;
    }

    int kinds() {
        return kinds.size();
    }

    int vertices() {
        return vertices;
    }

    GpuBuffer buffer() {
        return buffer;
    }

    Kind kind(ItemStack stack, Level level) {
        ItemKey key = ItemKey.of(stack);
        Kind known = kinds.get(key);
        if (known == null) {
            known = add(stack, kinds.size(), level);
            kinds.put(key, known);
        }
        return known;
    }

    private Kind add(ItemStack stack, int index, Level level) {
        Map<RenderType, IntArrayList> layers;
        try {
            layers = Capture.item(stack, index, level);
        } catch (RuntimeException e) {
            Thaumation.LOG.warn("Storms cannot show {}: its model failed to draw", stack.getItem(), e);
            return new Kind(index, List.of());
        }
        if (layers.isEmpty()) {
            Thaumation.LOG.info("Storms cannot show {}: it draws nothing in the entity vertex format", stack.getItem());
        }
        List<Kind.Part> parts = new ArrayList<>();
        layers.forEach((layer, data) -> {
            int count = data.size() / Capture.INTS;
            buffer.reserve((long) (vertices + count) * VERTEX_BYTES, true);
            buffer.write((long) vertices * VERTEX_BYTES, data.toIntArray());
            parts.add(new Kind.Part(layer, vertices, count));
            vertices += count;
        });
        return new Kind(index, parts);
    }

    /** Forgets everything; storms notice by {@link #generation} and ask again. */
    void clear() {
        kinds.clear();
        buffer.free();
        vertices = 0;
        generation++;
    }
}
