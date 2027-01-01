package thaumation.client;

import java.util.List;
import net.minecraft.client.renderer.RenderType;

/** One kind of item in the {@link Arena}. */
record Kind(int index, List<Part> parts) {
    /** The vertices of a kind that are drawn with one render type. */
    record Part(RenderType layer, int first, int count) {
    }
}
