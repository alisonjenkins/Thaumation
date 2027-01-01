package visstormdev;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL33C;
import visstorm.block.StormBlockEntity;

/** Draws the storm's items the plain way, one item renderer call each, to compare speed and looks. */
final class Naive {
    enum Mode {
        /** Nothing is drawn. */
        OFF,
        /** The mod draws. */
        GPU,
        /** Every item in a rough copy of the storm, worked out on the processor; for speed. */
        NAIVE,
        /** Every item exactly where the graphics card last put it; for comparing pictures. */
        TWIN
    }

    private static final BlockPos STORM = new BlockPos(0, -60, 0);
    private static final float LARGEST = .6F;

    static Mode mode = Mode.GPU;

    private static final Map<Integer, Vector3f[]> BOXES = new HashMap<>();

    private Naive() {
    }

    @SubscribeEvent
    static void draw(RenderLevelStageEvent event) throws ReflectiveOperationException {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || mode == Mode.OFF || mode == Mode.GPU) {
            return;
        }
        Level level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockEntity(STORM) instanceof StormBlockEntity storm)) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(STORM.getX() + .5 - camera.x, STORM.getY() - camera.y, STORM.getZ() + .5 - camera.z);
        if (mode == Mode.TWIN) {
            twins(storm, level, pose, buffers);
        } else {
            BOXES.clear();
            rough(storm, level, pose, buffers);
        }
        buffers.endBatch();
        pose.popPose();
    }

    private static void rough(StormBlockEntity storm, Level level, PoseStack pose, MultiBufferSource buffers) {
        double t = System.nanoTime() / 1e9;
        int light = LevelRenderer.getLightColor(level, STORM.above());
        storm.shown().forEach((id, stack) -> {
            RandomSource random = RandomSource.create(id * 7919L);
            double h = random.nextDouble();
            double a = random.nextDouble() * Math.PI * 2 - t * .42 + h * 4.4;
            double r = (1.9 + (.35 * h + h * h) * 12) * .5 * (.6 + .5 * random.nextDouble());
            pose.pushPose();
            pose.translate(Math.cos(a) * r, .6 + h * 8, Math.sin(a) * r);
            pose.mulPose(Axis.YP.rotation((float) (t * .7 + id)));
            item(stack, light, pose, buffers, level);
            pose.popPose();
        });
    }

    private static void twins(StormBlockEntity storm, Level level, PoseStack pose, MultiBufferSource buffers)
            throws ReflectiveOperationException {
        Object view = ((Map<?, ?>) read(Class.forName("visstorm.client.Storms"), null, "VIEWS")).get(storm);
        float[] motion = new float[(int) read(view.getClass(), view, "kindSlots") * 8];
        Object buffer = read(view.getClass(), view, "motion");
        GL33C.glBindBuffer(GL33C.GL_COPY_READ_BUFFER, (int) read(buffer.getClass(), buffer, "id"));
        GL33C.glGetBufferSubData(GL33C.GL_COPY_READ_BUFFER, 0, motion);
        GL33C.glBindBuffer(GL33C.GL_COPY_READ_BUFFER, 0);
        for (Object shown : ((Map<?, ?>) read(view.getClass(), view, "byId")).values()) {
            Object kind = read(shown.getClass(), shown, "kind");
            ItemStack stack = (ItemStack) read(shown.getClass(), shown, "stack");
            int index = (int) read(kind.getClass(), kind, "index");
            int at = index * 8;
            Vector3f[] box = BOXES.computeIfAbsent(index, k -> box(stack, level));
            Vector3f size = box[1].sub(box[0], new Vector3f());
            float fit = Math.min(1, LARGEST / Math.max(size.x, Math.max(size.y, size.z)));
            pose.pushPose();
            pose.translate(motion[at], motion[at + 1], motion[at + 2]);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(motion[at + 5], motion[at + 4])));
            float scale = motion[at + 3] * fit;
            pose.scale(scale, scale, scale);
            pose.translate(-(box[0].x + box[1].x) / 2, -(box[0].y + box[1].y) / 2, -(box[0].z + box[1].z) / 2);
            ItemStack plain = stack.copy();
            plain.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
            item(plain, (int) motion[at + 6] | (int) motion[at + 7] << 16, pose, buffers, level);
            pose.popPose();
        }
    }

    private static void item(ItemStack stack, int light, PoseStack pose, MultiBufferSource buffers, Level level) {
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GROUND, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
    }

    private static Object read(Class<?> type, Object from, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(from);
    }

    private static Vector3f[] box(ItemStack stack, Level level) {
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        VertexConsumer measure = new VertexConsumer() {
            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                Vector3f p = new Vector3f(x, y, z);
                min.min(p);
                max.max(p);
                return this;
            }

            @Override
            public VertexConsumer setColor(int r, int g, int b, int a) {
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                return this;
            }
        };
        ItemStack plain = stack.copy();
        plain.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        item(plain, 0, new PoseStack(), type -> measure, level);
        return new Vector3f[] {min, max};
    }
}
