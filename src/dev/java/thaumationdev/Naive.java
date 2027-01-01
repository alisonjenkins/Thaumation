package thaumationdev;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL33C;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.client.Storms;

/**
 * Stands in for the storm's renderer and can draw the items the plain way, one item renderer call each, to compare
 * speed and looks.
 */
final class Naive implements BlockEntityRenderer<EddyHeartBlockEntity> {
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

    private static final float LARGEST = .6F;

    static Mode mode = Mode.GPU;

    /** How often the game has asked for a storm, and how often the pack took shadows of entities. */
    static int asked;
    static int shadowsWanted;

    private static final Map<Integer, Vector3f[]> BOXES = new HashMap<>();

    private static final MultiBufferSource.BufferSource DIRECT = direct();

    /** A glint is written together with the item it covers, so it needs a buffer of its own. */
    private static MultiBufferSource.BufferSource direct() {
        SequencedMap<RenderType, ByteBufferBuilder> own = new LinkedHashMap<>();
        for (RenderType type : List.of(Sheets.translucentItemSheet(), Sheets.translucentCullBlockSheet(), RenderType.glint(),
                RenderType.glintTranslucent(), RenderType.entityGlint(), RenderType.entityGlintDirect())) {
            own.put(type, new ByteBufferBuilder(type.bufferSize()));
        }
        return MultiBufferSource.immediateWithBuffers(own, new ByteBufferBuilder(1 << 16));
    }

    private final BlockEntityRenderer<EddyHeartBlockEntity> real = real();

    @SuppressWarnings("unchecked")
    private static BlockEntityRenderer<EddyHeartBlockEntity> real() {
        try {
            var constructor = Class.forName("thaumation.client.StormRenderer").getDeclaredConstructor();
            constructor.setAccessible(true);
            return (BlockEntityRenderer<EddyHeartBlockEntity>) constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void render(EddyHeartBlockEntity storm, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        boolean shadow = ShaderPacks.shadowPass();
        if (!shadow) {
            asked++;
        }
        if (mode == Mode.OFF || mode == Mode.GPU || shadow) {
            real.render(storm, partialTick, pose, buffers, light, overlay);
            return;
        }
        pose.pushPose();
        pose.translate(.5, 0, .5);
        if (mode == Mode.TWIN) {
            // Iris treats what is drawn through "buffers" as part of the block; these should look as dropped items do.
            twins(storm, storm.getLevel(), pose, DIRECT);
            DIRECT.endBatch();
        } else {
            BOXES.clear();
            rough(storm, storm.getLevel(), pose, buffers);
        }
        pose.popPose();
    }

    /** The storm casts its shadows from this event, so for a fair picture the plain items do too. */
    static void castShadows(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS
                || !ShaderPacks.shadowPass() || !ShaderPacks.entityShadows()) {
            return;
        }
        shadowsWanted++;
        if (mode != Mode.TWIN && mode != Mode.NAIVE) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        ShaderPacks.outsideTerrain(() -> {
            for (EddyHeartBlockEntity storm : List.copyOf(storms().keySet())) {
                PoseStack pose = new PoseStack();
                pose.mulPose(event.getModelViewMatrix());
                Vec3 from = Vec3.atBottomCenterOf(storm.getBlockPos()).subtract(camera);
                pose.translate(from.x, from.y, from.z);
                if (mode == Mode.TWIN) {
                    twins(storm, storm.getLevel(), pose, DIRECT);
                } else {
                    BOXES.clear();
                    rough(storm, storm.getLevel(), pose, DIRECT);
                }
                DIRECT.endBatch();
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static Map<EddyHeartBlockEntity, Object> storms() {
        return (Map<EddyHeartBlockEntity, Object>) read(Storms.class, null, "VIEWS");
    }

    @Override
    public boolean shouldRenderOffScreen(EddyHeartBlockEntity storm) {
        return real.shouldRenderOffScreen(storm);
    }

    @Override
    public int getViewDistance() {
        return real.getViewDistance();
    }

    @Override
    public AABB getRenderBoundingBox(EddyHeartBlockEntity storm) {
        return real.getRenderBoundingBox(storm);
    }

    private static void rough(EddyHeartBlockEntity storm, Level level, PoseStack pose, MultiBufferSource buffers) {
        double t = System.nanoTime() / 1e9;
        int light = LevelRenderer.getLightColor(level, storm.getBlockPos().above());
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

    private static void twins(EddyHeartBlockEntity storm, Level level, PoseStack pose, MultiBufferSource buffers) {
        Object view = storms().get(storm);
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
            item(stack, (int) motion[at + 6] | (int) motion[at + 7] << 16, pose, buffers, level);
            pose.popPose();
        }
    }

    private static void item(ItemStack stack, int light, PoseStack pose, MultiBufferSource buffers, Level level) {
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GROUND, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
    }

    private static Object read(Class<?> type, Object from, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(from);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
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
