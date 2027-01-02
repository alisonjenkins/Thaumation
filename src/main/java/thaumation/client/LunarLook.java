package thaumation.client;

import com.leclowndu93150.thaumaturge.api.client.golems.GolemPartRenderHook;
import com.leclowndu93150.thaumaturge.api.client.golems.GolemPartRenderView;
import com.leclowndu93150.thaumaturge.api.client.golems.RegisterGolemPartRenderHooksEvent;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemPartModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;
import thaumation.Thaumation;
import thaumation.golem.LunarHead;
import thaumation.golem.Pace;

/** Lunar Minds, as a golem's head and as a block. The brass and glass that stand still are in their models. */
final class LunarLook implements GolemPartRenderHook, BlockEntityRenderer<BlockEntity> {
    private static final float PIXEL = 1 / 16F;
    /** The top of a golem's head above the place its head is drawn from. */
    private static final float HEAD_TOP = 5 * PIXEL;
    private static final float DESK_FOOT = 3 * PIXEL;
    private static final double HEAD_REACH = 0.75;

    private LunarLook() {
    }

    static void register(IEventBus bus) {
        LunarLook look = new LunarLook();
        bus.addListener((RegisterGolemPartRenderHooksEvent event) -> event.register(id("models/mesh/golem_head_lunar.ttmesh"), look));
        // By name: the block is only there with ComputerCraft, and so is the class that makes it.
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(id("lunar_mind"))
                .ifPresent(type -> event.registerBlockEntityRenderer(type, context -> look)));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> Clockwork.forget());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, path);
    }

    @Override
    public void decoratePiece(String piece, GolemPartRenderView golem, PoseStack pose, MultiBufferSource buffers, GolemPartModel.LimbSide side) {
        if (!piece.equals("foot")) {
            return;
        }
        Mob wearer = wearer(pose);
        pose.pushPose();
        pose.translate(0, HEAD_TOP, 0);
        pose.scale(PIXEL, PIXEL, PIXEL);
        Clockwork.draw(pose.last().pose(), buffers,
                wearer == null ? Clockwork.anyAngle() : Clockwork.angle(wearer, wearer.getData(LunarHead.PACE.get())), golem.lightCoords());
        pose.popPose();
    }

    /** Thaumaturge does not say which golem it draws, so this looks for the one that stands there. Null for a golem on an item. */
    private static Mob wearer(PoseStack pose) {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null) {
            return null;
        }
        Vector3f here = pose.last().pose().getTranslation(new Vector3f());
        Vec3 head = game.gameRenderer.getMainCamera().getPosition().add(here.x, here.y, here.z);
        return game.level.getEntitiesOfClass(Mob.class, AABB.ofSize(head, HEAD_REACH * 2, HEAD_REACH * 2, HEAD_REACH * 2),
                        mob -> mob instanceof IGolemAPI other && LunarHead.isWornBy(other)).stream()
                .min(Comparator.comparingDouble((Entity mob) -> mob.getEyePosition().distanceToSqr(head))).orElse(null);
    }

    @Override
    public void render(BlockEntity desk, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = desk.getBlockState();
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        pose.pushPose();
        pose.translate(0.5F, DESK_FOOT, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        pose.scale(2 * PIXEL, 2 * PIXEL, 2 * PIXEL);
        Clockwork.draw(pose.last().pose(), buffers, Clockwork.angle(desk, pace(state)), light);
        pose.popPose();
    }

    /** ComputerCraft's computers show what they do in their block state. */
    private static Pace pace(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals("state")) {
                return switch (state.getValue(property).toString()) {
                    case "on" -> Pace.FAST;
                    case "blinking" -> Pace.SLOW;
                    default -> Pace.STILL;
                };
            }
        }
        return Pace.SLOW;
    }
}
