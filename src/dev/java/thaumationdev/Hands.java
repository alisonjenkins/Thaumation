package thaumationdev;

import com.leclowndu93150.thaumaturge.api.capability.PlayerResearch;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.IResearchStage;
import com.leclowndu93150.thaumaturge.client.screen.research.EntryDetailScreen;
import com.leclowndu93150.thaumaturge.client.screen.research.ThaumonomiconBrowserScreen;
import com.leclowndu93150.thaumaturge.content.research.note.ResearchNoteData;
import java.util.Comparator;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import thaumation.block.EddyHeartBlockEntity;

/** What a player does with mouse and keyboard, sent the way the real client sends it. */
final class Hands {
    private final Minecraft mc = Minecraft.getInstance();
    private Holder<IResearchEntry> reading;

    /** Right-click the top of a block with the held item; if the block ignores it, use the item itself. */
    void use(BlockPos pos) {
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atBottomCenterOf(pos).add(0, 1, 0), Direction.UP, pos, false));
    }

    void hit(BlockPos pos) {
        mc.gameMode.startDestroyBlock(pos, Direction.UP);
        mc.gameMode.stopDestroyBlock();
    }

    void slot(int slot, int button, ClickType type) {
        mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, slot, button, type, mc.player);
    }

    /** Carry one of an item from the player's own slots to a slot of the open screen. */
    void put(int target, String item) {
        for (Slot slot : mc.player.containerMenu.slots) {
            if (slot.container instanceof Inventory && id(slot).equals(item)) {
                int from = slot.index;
                slot(from, 0, ClickType.PICKUP);
                slot(target, 1, ClickType.PICKUP);
                slot(from, 0, ClickType.PICKUP);
                return;
            }
        }
        throw new IllegalStateException("the player has no " + item);
    }

    private static String id(Slot slot) {
        return BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).toString();
    }

    /** From the corner of an item screen, or of the window for any other screen. */
    void point(double x, double y) throws ReflectiveOperationException {
        if (mc.screen instanceof AbstractContainerScreen<?> screen) {
            x += screen.getGuiLeft();
            y += screen.getGuiTop();
        }
        double scale = mc.getWindow().getGuiScale();
        mouse("xpos", x * scale);
        mouse("ypos", y * scale);
    }

    private void mouse(String axis, double value) throws ReflectiveOperationException {
        Field field = MouseHandler.class.getDeclaredField(axis);
        field.setAccessible(true);
        field.setDouble(mc.mouseHandler, value);
    }

    /** Goes the way of a real press, so that other mods hear of it too. */
    void click(int button) throws ReflectiveOperationException {
        Method press = MouseHandler.class.getDeclaredMethod("onPress", long.class, int.class, int.class, int.class);
        press.setAccessible(true);
        press.invoke(mc.mouseHandler, mc.getWindow().getWindow(), button, GLFW.GLFW_PRESS, 0);
        press.invoke(mc.mouseHandler, mc.getWindow().getWindow(), button, GLFW.GLFW_RELEASE, 0);
    }

    void press(String name) throws ReflectiveOperationException {
        // "-1" is also part of "-10", so the shortest name that fits is the one that is meant.
        AbstractWidget button = mc.screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                .filter(b -> b.visible && b.active && b.getMessage().getString().contains(name))
                .min(Comparator.comparingInt(b -> b.getMessage().getString().length()))
                .orElseThrow(() -> new IllegalStateException("no button " + name + " on " + mc.screen));
        double scale = mc.getWindow().getGuiScale();
        mouse("xpos", (button.getX() + button.getWidth() / 2.0) * scale);
        mouse("ypos", (button.getY() + button.getHeight() / 2.0) * scale);
        click(0);
    }

    void key(int key) {
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, 0, GLFW.GLFW_PRESS, 0);
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, 0, GLFW.GLFW_RELEASE, 0);
    }

    void type(String text) {
        text.chars().forEach(c -> mc.screen.charTyped((char) c, 0));
    }

    void book(String category) throws ReflectiveOperationException {
        Field shown = ThaumonomiconBrowserScreen.class.getDeclaredField("persistedCategoryId");
        shown.setAccessible(true);
        shown.set(null, ResourceLocation.parse(category));
        mc.setScreen(new ThaumonomiconBrowserScreen());
    }

    /** Press an entry in the tree, so that the book itself decides whether it may be opened. */
    void entry(String name) throws ReflectiveOperationException {
        ResourceLocation id = ResourceLocation.parse(name);
        reading = mc.level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).getHolder(id).orElseThrow();
        book(reading.value().category().unwrapKey().orElseThrow().location().toString());
        Field entries = ThaumonomiconBrowserScreen.class.getDeclaredField("allEntries");
        entries.setAccessible(true);
        Field under = ThaumonomiconBrowserScreen.class.getDeclaredField("currentHighlight");
        under.setAccessible(true);
        for (Object node : (List<?>) entries.get(mc.screen)) {
            Field nodeId = node.getClass().getDeclaredField("id");
            nodeId.setAccessible(true);
            if (id.equals(nodeId.get(node))) {
                under.set(mc.screen, node);
                mc.screen.mouseClicked(mc.screen.width / 2.0, mc.screen.height / 2.0, 0);
            }
        }
        if (!(mc.screen instanceof EntryDetailScreen)) throw new IllegalStateException("the book does not open " + name);
    }

    /** Press the button that finishes a stage; the book only offers it once everything asked for is there. */
    void finishStage() throws ReflectiveOperationException {
        var stage = EntryDetailScreen.class.getDeclaredMethod("displayedStageIndex");
        stage.setAccessible(true);
        var offered = EntryDetailScreen.class.getDeclaredMethod("hitStageComplete", double.class, double.class, IResearchStage.class);
        offered.setAccessible(true);
        IResearchStage shown = reading.value().stages().get((int) stage.invoke(mc.screen));
        for (int y = 0; y < mc.screen.height; y += 4) {
            for (int x = 0; x < mc.screen.width; x += 4) {
                if ((boolean) offered.invoke(mc.screen, (double) x, (double) y, shown)) {
                    point(x, y);
                    click(0);
                    return;
                }
            }
        }
        throw new IllegalStateException("the book does not offer to finish this stage");
    }

    /** As if the player had solved the puzzle of a theory. */
    static void solve(MinecraftServer server, String entry, int theory) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        PlayerResearch research = PlayerResearchAccess.of(player);
        research.learn(ResearchNoteData.learnKey(ResourceLocation.parse(entry), theory));
        research.queueSync(player);
    }

    /**
     * Null when what the server holds is as described, otherwise what it holds instead.
     * On someone else's server (null here) it sees what the client was told.
     */
    String differs(@Nullable MinecraftServer server, String[] a) {
        Player player = server == null ? mc.player : server.getPlayerList().getPlayers().get(0);
        Level level = server == null ? mc.level : server.overworld();
        String found = switch (a[0]) {
            // x y z kinds amount
            case "storm" -> level.getBlockEntity(pos(a, 1)) instanceof EddyHeartBlockEntity storm
                    ? storm.contents().vault().kinds() + " " + storm.contents().vault().total() : "no storm";
            // x y z KINDS ITEMS
            case "limits" -> level.getBlockEntity(pos(a, 1)) instanceof EddyHeartBlockEntity storm
                    ? storm.limits().kinds() + " " + storm.limits().items() : "no storm";
            // x y z block
            case "block" -> BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos(a, 1)).getBlock()).toString();
            // x y z item count, in a container
            case "items" -> String.valueOf(((Container) level.getBlockEntity(pos(a, 1))).countItem(BuiltInRegistries.ITEM.get(ResourceLocation.parse(a[4]))));
            // item count
            case "has" -> String.valueOf(player.getInventory().countItem(BuiltInRegistries.ITEM.get(ResourceLocation.parse(a[1]))));
            // x y z count: how much the storm there is having made
            case "jobs" -> String.valueOf(Makings.count(mc.getSingleplayerServer().overworld(), pos(a, 1)));
            // x y z true|false
            case "same" -> String.valueOf(Breezes.same(level, pos(a, 1)));
            // x y z item
            case "pedestal" -> {
                var item = ItemStack.parseOptional(level.registryAccess(), level.getBlockEntity(pos(a, 1)).saveWithoutMetadata(level.registryAccess()).getCompound("Item"));
                yield BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
            }
            // entry stage|complete
            case "research" -> {
                var research = PlayerResearchAccess.of(player);
                ResourceLocation id = ResourceLocation.parse(a[1]);
                yield research.hasCompleted(id) ? "complete" : String.valueOf(research.stageOf(id));
            }
            // simple class name, or none
            case "screen" -> mc.screen == null ? "none" : mc.screen.getClass().getSimpleName();
            default -> throw new IllegalArgumentException("unknown expectation " + a[0]);
        };
        int described = switch (a[0]) {
            case "storm", "limits", "block", "pedestal", "same", "jobs" -> 4;
            case "has", "research" -> 2;
            default -> 1;
        };
        String wanted = String.join(" ", Arrays.copyOfRange(a, described, a.length));
        return found.equals(wanted) ? null : found;
    }

    static BlockPos pos(String[] a, int from) {
        return new BlockPos(Integer.parseInt(a[from]), Integer.parseInt(a[from + 1]), Integer.parseInt(a[from + 2]));
    }
}
